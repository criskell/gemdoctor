use core::arch::wasm32::*;
use core::f64::consts::PI;

const RATE: usize = 16000;
const FRAME_SIZE: usize = 1024;
const HOP_SIZE: usize = 512;
const BANDS: usize = 32;
const SEGMENT_FRAMES: usize = 46;
const SEGMENT_STEP: usize = 16;
const MIN_FRAMES: usize = 30;
const MAX_SECONDS: usize = 120;
const DYNAMIC_RANGE_DB: f32 = 60.0;
const THRESHOLD: f32 = 0.6;
const LANES: usize = 4;
const BLOCK: usize = 4 * LANES;

struct Spectrum {
    cos: [f32; FRAME_SIZE / 2],
    sin: [f32; FRAME_SIZE / 2],
    hann: [f32; FRAME_SIZE],
    band_edges: [usize; BANDS + 1],
}

impl Spectrum {
    fn new() -> Self {
        let twiddle = |i: usize| -2.0 * PI * i as f64 / FRAME_SIZE as f64;
        let hann = |i: usize| 0.5 - 0.5 * (2.0 * PI * i as f64 / (FRAME_SIZE - 1) as f64).cos();
        let edge = |i: usize| {
            100.0 * 70f64.powf(i as f64 / BANDS as f64) * FRAME_SIZE as f64 / RATE as f64
        };
        Spectrum {
            cos: core::array::from_fn(|i| twiddle(i).cos() as f32),
            sin: core::array::from_fn(|i| twiddle(i).sin() as f32),
            hann: core::array::from_fn(|i| hann(i) as f32),
            band_edges: core::array::from_fn(|i| edge(i).round() as usize),
        }
    }

    fn fft(&self, re: &mut [f32; FRAME_SIZE], im: &mut [f32; FRAME_SIZE]) {
        reorder_by_reversed_bits(re, im);
        let mut size = 2;
        while size <= FRAME_SIZE {
            let (half, stride) = (size / 2, FRAME_SIZE / size);
            for start in (0..FRAME_SIZE).step_by(size) {
                for k in 0..half {
                    let (low, high, w) = (start + k, start + k + half, k * stride);
                    let tr = re[high] * self.cos[w] - im[high] * self.sin[w];
                    let ti = re[high] * self.sin[w] + im[high] * self.cos[w];
                    re[high] = re[low] - tr;
                    im[high] = im[low] - ti;
                    re[low] += tr;
                    im[low] += ti;
                }
            }
            size <<= 1;
        }
    }

    fn band_decibels(&self, re: &[f32], im: &[f32], band: usize) -> f32 {
        let first = self.band_edges[band];
        let end = self.band_edges[band + 1].max(first + 1);
        let energy: f32 = (first..end).map(|k| re[k] * re[k] + im[k] * im[k]).sum();
        10.0 * (energy / (end - first) as f32 + 1e-10).log10()
    }

    fn fingerprint(&self, pcm: &[f32]) -> Vec<f32> {
        let mut re = [0.0; FRAME_SIZE];
        let mut im = [0.0; FRAME_SIZE];
        let mut decibels = Vec::new();
        for frame in pcm.windows(FRAME_SIZE).step_by(HOP_SIZE) {
            for i in 0..FRAME_SIZE {
                re[i] = frame[i] * self.hann[i];
            }
            im.fill(0.0);
            self.fft(&mut re, &mut im);
            decibels.extend((0..BANDS).map(|band| self.band_decibels(&re, &im, band)));
        }
        let floor = decibels.iter().copied().fold(f32::NEG_INFINITY, f32::max) - DYNAMIC_RANGE_DB;
        decibels.iter_mut().for_each(|db| *db = db.max(floor));
        decibels
    }
}

fn reorder_by_reversed_bits(re: &mut [f32; FRAME_SIZE], im: &mut [f32; FRAME_SIZE]) {
    let mut j = 0;
    for i in 1..FRAME_SIZE {
        let mut bit = FRAME_SIZE >> 1;
        while j & bit != 0 {
            j ^= bit;
            bit >>= 1;
        }
        j ^= bit;
        if i < j {
            re.swap(i, j);
            im.swap(i, j);
        }
    }
}

fn remove_loudness(frames: &mut [f32]) {
    for frame in frames.chunks_exact_mut(BANDS) {
        let mean = frame.iter().sum::<f32>() / BANDS as f32;
        frame.iter_mut().for_each(|db| *db -= mean);
    }
}

fn remove_band_means(segment: &mut [f32], length: usize) {
    for band in 0..BANDS {
        let mean = (0..length).map(|t| segment[t * BANDS + band]).sum::<f32>() / length as f32;
        (0..length).for_each(|t| segment[t * BANDS + band] -= mean);
    }
}

fn scale_to_unit_norm(vector: &mut [f32]) {
    let norm = vector.iter().map(|x| x * x).sum::<f32>().sqrt();
    if norm > 0.0 {
        vector.iter_mut().for_each(|x| *x /= norm);
    }
}

fn segments_of(reference: &[f32], length: usize) -> Vec<Vec<f32>> {
    let mut flat = reference.to_vec();
    remove_loudness(&mut flat);
    let size = length * BANDS;
    (0..=flat.len() / BANDS - length)
        .step_by(SEGMENT_STEP)
        .map(|start| {
            let mut segment = flat[start * BANDS..start * BANDS + size].to_vec();
            remove_band_means(&mut segment, length);
            scale_to_unit_norm(&mut segment);
            segment.resize(size.next_multiple_of(BLOCK), 0.0);
            segment
        })
        .collect()
}

struct SlidingWindow {
    band_sums: [f64; BANDS],
    squares: f64,
    length: usize,
}

impl SlidingWindow {
    fn new(target: &[f32], length: usize) -> Self {
        let mut window = SlidingWindow { band_sums: [0.0; BANDS], squares: 0.0, length };
        (0..length).for_each(|t| window.accumulate(target, t, 1.0));
        window
    }

    fn accumulate(&mut self, target: &[f32], t: usize, sign: f64) {
        for band in 0..BANDS {
            let x = target[t * BANDS + band] as f64;
            self.band_sums[band] += sign * x;
            self.squares += sign * x * x;
        }
    }

    fn energy(&self) -> f64 {
        let mean_energy = self.band_sums.iter().map(|s| s * s).sum::<f64>() / self.length as f64;
        self.squares - mean_energy
    }

    fn advance(&mut self, target: &[f32], offset: usize) {
        self.accumulate(target, offset, -1.0);
        self.accumulate(target, offset + self.length, 1.0);
    }
}

fn load(chunk: &[f32]) -> v128 {
    f32x4(chunk[0], chunk[1], chunk[2], chunk[3])
}

fn dot(a: &[f32], b: &[f32]) -> f32 {
    let mut totals = [f32x4_splat(0.0); BLOCK / LANES];
    for (x, y) in a.chunks_exact(BLOCK).zip(b.chunks_exact(BLOCK)) {
        for ((total, p), q) in totals.iter_mut().zip(x.chunks_exact(LANES)).zip(y.chunks_exact(LANES)) {
            *total = f32x4_add(*total, f32x4_mul(load(p), load(q)));
        }
    }
    let sum = f32x4_add(f32x4_add(totals[0], totals[1]), f32x4_add(totals[2], totals[3]));
    f32x4_extract_lane::<0>(sum)
        + f32x4_extract_lane::<1>(sum)
        + f32x4_extract_lane::<2>(sum)
        + f32x4_extract_lane::<3>(sum)
}

fn best_match(mut target: Vec<f32>, segments: &[Vec<f32>], length: usize) -> f32 {
    let last_offset = target.len() / BANDS - length;
    let size = segments[0].len();
    target.resize(target.len() + size - length * BANDS, 0.0);
    let mut window = SlidingWindow::new(&target, length);
    let mut best = 0f32;
    for offset in 0..=last_offset {
        let energy = window.energy();
        if energy > 1e-6 {
            let norm = energy.sqrt() as f32;
            let slice = &target[offset * BANDS..offset * BANDS + size];
            best = segments.iter().map(|s| dot(s, slice) / norm).fold(best, f32::max);
        }
        if best >= THRESHOLD {
            break;
        }
        if offset < last_offset {
            window.advance(&target, offset);
        }
    }
    best
}

fn similarity(pcm: &[f32], reference: &[f32]) -> f32 {
    let audio = &pcm[..pcm.len().min(RATE * MAX_SECONDS)];
    let mut target = Spectrum::new().fingerprint(audio);
    let length = SEGMENT_FRAMES
        .min(target.len() / BANDS)
        .min(reference.len() / BANDS);
    if length < MIN_FRAMES {
        return 0.0;
    }
    remove_loudness(&mut target);
    best_match(target, &segments_of(reference, length), length)
}

#[no_mangle]
pub extern "C" fn alloc(len: usize) -> *mut f32 {
    Box::into_raw(vec![0f32; len].into_boxed_slice()).cast()
}

#[no_mangle]
pub unsafe extern "C" fn dealloc(ptr: *mut f32, len: usize) {
    drop(Box::from_raw(core::ptr::slice_from_raw_parts_mut(ptr, len)));
}

#[no_mangle]
pub extern "C" fn fingerprint_len(pcm_len: usize) -> usize {
    if pcm_len < FRAME_SIZE {
        return 0;
    }
    ((pcm_len - FRAME_SIZE) / HOP_SIZE + 1) * BANDS
}

#[no_mangle]
pub unsafe extern "C" fn fingerprint(pcm: *const f32, pcm_len: usize, out: *mut f32) {
    let decibels = Spectrum::new().fingerprint(core::slice::from_raw_parts(pcm, pcm_len));
    core::slice::from_raw_parts_mut(out, decibels.len()).copy_from_slice(&decibels);
}

#[no_mangle]
pub unsafe extern "C" fn score(
    pcm: *const f32,
    pcm_len: usize,
    reference: *const f32,
    reference_len: usize,
) -> f32 {
    similarity(
        core::slice::from_raw_parts(pcm, pcm_len),
        core::slice::from_raw_parts(reference, reference_len),
    )
}
