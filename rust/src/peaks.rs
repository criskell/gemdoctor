use std::collections::HashMap;

use crate::spectrum::{Spectrum, FRAME_SIZE, RATE};

const HOP: usize = 256;
const BINS_PER_OCTAVE: f32 = 24.0;
const LOWEST_HZ: f32 = 150.0;
const BINS: usize = 132;
const PEAK_FRAMES: usize = 6;
const PEAK_BINS: usize = 5;
const PEAKS_PER_SECOND: usize = 40;
const FLOOR_DB: f32 = 55.0;
const MIN_GAP: usize = 3;
const MAX_GAP: usize = 110;
const MAX_JUMP: i32 = 48;
const FAN_OUT: usize = 7;
const MAX_SHIFT: i32 = 8;

#[derive(Clone, Copy)]
pub struct Peak {
    pub frame: u32,
    pub bin: u32,
}

#[derive(Clone, Copy)]
struct Triplet {
    ids: [u32; 3],
    frame: f32,
    bin: i32,
    span: f32,
}

fn log_spectrogram(spectrum: &Spectrum, pcm: &[f32]) -> Vec<f32> {
    let positions: Vec<f32> = (0..BINS)
        .map(|b| LOWEST_HZ * 2f32.powf(b as f32 / BINS_PER_OCTAVE) * FRAME_SIZE as f32 / RATE as f32)
        .collect();
    let mut re = [0.0; FRAME_SIZE];
    let mut im = [0.0; FRAME_SIZE];
    let mut out = Vec::new();
    for frame in pcm.windows(FRAME_SIZE).step_by(HOP) {
        spectrum.transform(frame, &mut re, &mut im);
        let magnitude = |k: usize| (re[k] * re[k] + im[k] * im[k]).sqrt();
        out.extend(positions.iter().map(|&position| {
            let low = position as usize;
            let part = position - low as f32;
            let value = magnitude(low) * (1.0 - part) + magnitude(low + 1) * part;
            20.0 * (value + 1e-6).log10()
        }));
    }
    out
}

pub fn find_peaks(spectrum: &Spectrum, pcm: &[f32]) -> Vec<Peak> {
    let grid = log_spectrogram(spectrum, pcm);
    let frames = grid.len() / BINS;
    let loudest = grid.iter().copied().fold(f32::NEG_INFINITY, f32::max);
    let mut found: Vec<(f32, Peak)> = Vec::new();
    for t in 0..frames {
        for b in 0..BINS {
            let value = grid[t * BINS + b];
            if value < loudest - FLOOR_DB {
                continue;
            }
            let times = t.saturating_sub(PEAK_FRAMES)..(t + PEAK_FRAMES + 1).min(frames);
            let is_peak = times.into_iter().all(|u| {
                let bins = b.saturating_sub(PEAK_BINS)..(b + PEAK_BINS + 1).min(BINS);
                bins.into_iter().all(|c| grid[u * BINS + c] <= value)
            });
            if is_peak {
                found.push((value, Peak { frame: t as u32, bin: b as u32 }));
            }
        }
    }
    let per_second = RATE / HOP;
    let mut kept = Vec::new();
    for second in found.chunk_by(|a, b| a.1.frame as usize / per_second == b.1.frame as usize / per_second) {
        let mut strongest = second.to_vec();
        strongest.sort_by(|a, b| b.0.total_cmp(&a.0));
        strongest.truncate(PEAKS_PER_SECOND);
        kept.extend(strongest.iter().map(|&(_, peak)| peak));
    }
    kept.sort_by_key(|peak| (peak.frame, peak.bin));
    kept
}

fn triplets(peaks: &[Peak]) -> impl Iterator<Item = ([i32; 3], Triplet)> + '_ {
    peaks.iter().enumerate().flat_map(move |(i, first)| {
        let near: Vec<usize> = (i + 1..peaks.len())
            .take_while(|&j| (peaks[j].frame - first.frame) as usize <= MAX_GAP)
            .filter(|&j| {
                (peaks[j].frame - first.frame) as usize >= MIN_GAP
                    && (peaks[j].bin as i32 - first.bin as i32).abs() <= MAX_JUMP
            })
            .take(FAN_OUT)
            .collect();
        let mut out = Vec::new();
        for (n, &j) in near.iter().enumerate() {
            for &k in &near[n + 1..] {
                let (second, third) = (peaks[j], peaks[k]);
                if third.frame <= second.frame {
                    continue;
                }
                let span = (third.frame - first.frame) as f32;
                let ratio = (second.frame - first.frame) as f32 / span;
                let shape = [
                    second.bin as i32 - first.bin as i32,
                    third.bin as i32 - first.bin as i32,
                    (ratio * 12.0) as i32,
                ];
                let triplet = Triplet {
                    ids: [i as u32, j as u32, k as u32],
                    frame: first.frame as f32,
                    bin: first.bin as i32,
                    span,
                };
                out.push((shape, triplet));
            }
        }
        out
    })
}

pub fn similarity(query: &[Peak], reference: &[Peak]) -> f32 {
    let mut index: HashMap<[i32; 3], Vec<Triplet>> = HashMap::new();
    for (shape, triplet) in triplets(reference) {
        index.entry(shape).or_default().push(triplet);
    }
    let mut votes: HashMap<(i32, i32, i32), Vec<u32>> = HashMap::new();
    for (shape, found) in triplets(query) {
        for jitter in 0..27 {
            let near = [
                shape[0] + jitter % 3 - 1,
                shape[1] + jitter / 3 % 3 - 1,
                shape[2] + jitter / 9 - 1,
            ];
            for known in index.get(&near).into_iter().flatten() {
                let scale = found.span / known.span;
                let shift = found.bin - known.bin;
                if !(0.84..=1.19).contains(&scale) || shift.abs() > MAX_SHIFT {
                    continue;
                }
                let offset = found.frame - scale * known.frame;
                let key = (shift.div_euclid(2), (scale * 20.0).round() as i32, (offset / 12.0).floor() as i32);
                votes.entry(key).or_default().extend(known.ids);
            }
        }
    }
    let best = votes
        .values_mut()
        .map(|ids| {
            ids.sort_unstable();
            ids.dedup();
            ids.len()
        })
        .max()
        .unwrap_or(0);
    best as f32 / reference.len().max(1) as f32
}
