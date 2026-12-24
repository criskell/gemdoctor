(() => {
  const RATE = 16000;
  const FRAME_SIZE = 1024;
  const HOP_SIZE = 512;
  const BANDS = 32;
  const SEGMENT_FRAMES = 46;
  const SEGMENT_STEP = 16;
  const MIN_FRAMES = 30;
  const MAX_SECONDS = 120;
  const DYNAMIC_RANGE_DB = 60;
  const THRESHOLD = 0.6;

  const hann = Float32Array.from({ length: FRAME_SIZE }, (_, i) =>
    0.5 - 0.5 * Math.cos((2 * Math.PI * i) / (FRAME_SIZE - 1)));
  const bandEdges = Array.from({ length: BANDS + 1 }, (_, i) =>
    Math.round((100 * Math.pow(7000 / 100, i / BANDS) * FRAME_SIZE) / RATE));
  const twiddleAngle = i => (-2 * Math.PI * i) / FRAME_SIZE;
  const cos = Float64Array.from({ length: FRAME_SIZE / 2 }, (_, i) => Math.cos(twiddleAngle(i)));
  const sin = Float64Array.from({ length: FRAME_SIZE / 2 }, (_, i) => Math.sin(twiddleAngle(i)));

  function swap(values, i, j) {
    const held = values[i];
    values[i] = values[j];
    values[j] = held;
  }

  function reorderByReversedBits(re, im) {
    for (let i = 1, j = 0; i < FRAME_SIZE; i++) {
      let bit = FRAME_SIZE >> 1;
      for (; j & bit; bit >>= 1) j ^= bit;
      j ^= bit;
      if (i < j) {
        swap(re, i, j);
        swap(im, i, j);
      }
    }
  }

  function fft(re, im) {
    reorderByReversedBits(re, im);
    for (let size = 2; size <= FRAME_SIZE; size <<= 1) {
      const half = size >> 1;
      const stride = FRAME_SIZE / size;
      for (let start = 0; start < FRAME_SIZE; start += size) {
        for (let low = start, w = 0; low < start + half; low++, w += stride) {
          const high = low + half;
          const tr = re[high] * cos[w] - im[high] * sin[w];
          const ti = re[high] * sin[w] + im[high] * cos[w];
          re[high] = re[low] - tr;
          im[high] = im[low] - ti;
          re[low] += tr;
          im[low] += ti;
        }
      }
    }
  }

  function bandDecibels(re, im, band) {
    const first = bandEdges[band];
    const end = Math.max(bandEdges[band + 1], first + 1);
    let energy = 0;
    for (let k = first; k < end; k++) energy += re[k] * re[k] + im[k] * im[k];
    return 10 * Math.log10(energy / (end - first) + 1e-10);
  }

  function fingerprint(pcm) {
    const frames = [];
    const re = new Float64Array(FRAME_SIZE);
    const im = new Float64Array(FRAME_SIZE);
    let loudest = -Infinity;
    for (let start = 0; start + FRAME_SIZE <= pcm.length; start += HOP_SIZE) {
      for (let i = 0; i < FRAME_SIZE; i++) re[i] = pcm[start + i] * hann[i];
      im.fill(0);
      fft(re, im);
      const frame = new Array(BANDS);
      for (let band = 0; band < BANDS; band++) {
        frame[band] = bandDecibels(re, im, band);
        if (frame[band] > loudest) loudest = frame[band];
      }
      frames.push(frame);
    }
    const floor = loudest - DYNAMIC_RANGE_DB;
    return frames.map(frame => frame.map(db => Math.round(Math.max(db, floor) * 10) / 10));
  }

  function removeLoudness(frames) {
    const flat = new Float32Array(frames.length * BANDS);
    frames.forEach((frame, t) => {
      const mean = frame.reduce((sum, db) => sum + db, 0) / BANDS;
      frame.forEach((db, band) => { flat[t * BANDS + band] = db - mean; });
    });
    return flat;
  }

  function removeBandMeans(segment, length) {
    for (let band = 0; band < BANDS; band++) {
      let mean = 0;
      for (let t = 0; t < length; t++) mean += segment[t * BANDS + band] / length;
      for (let t = 0; t < length; t++) segment[t * BANDS + band] -= mean;
    }
  }

  function scaleToUnitNorm(vector) {
    const norm = Math.sqrt(vector.reduce((sum, x) => sum + x * x, 0)) || 1;
    for (let i = 0; i < vector.length; i++) vector[i] /= norm;
  }

  const segmentCache = new WeakMap();

  function segmentsOf(reference, length) {
    const cached = segmentCache.get(reference);
    if (cached?.length === length) return cached.segments;
    const flat = removeLoudness(reference);
    const segments = [];
    for (let start = 0; start + length <= reference.length; start += SEGMENT_STEP) {
      const segment = flat.slice(start * BANDS, (start + length) * BANDS);
      removeBandMeans(segment, length);
      scaleToUnitNorm(segment);
      segments.push(segment);
    }
    segmentCache.set(reference, { length, segments });
    return segments;
  }

  function slidingWindow(target, length) {
    const bandSums = new Float64Array(BANDS);
    let squares = 0;
    const accumulate = (t, sign) => {
      for (let band = 0; band < BANDS; band++) {
        const x = target[t * BANDS + band];
        bandSums[band] += sign * x;
        squares += sign * x * x;
      }
    };
    for (let t = 0; t < length; t++) accumulate(t, 1);
    return {
      energy() {
        let energy = squares;
        for (let band = 0; band < BANDS; band++) energy -= (bandSums[band] * bandSums[band]) / length;
        return energy;
      },
      advance(offset) {
        accumulate(offset, -1);
        accumulate(offset + length, 1);
      },
    };
  }

  function bestSimilarity(segments, target, from) {
    let best = 0;
    for (const segment of segments) {
      let sum = 0;
      for (let i = 0; i < segment.length; i++) sum += segment[i] * target[from + i];
      if (sum > best) best = sum;
    }
    return best;
  }

  function bestMatch(target, segments, length) {
    const lastOffset = target.length / BANDS - length;
    const window = slidingWindow(target, length);
    let best = 0;
    for (let offset = 0; offset <= lastOffset && best < THRESHOLD; offset++) {
      const energy = window.energy();
      if (energy > 1e-6) {
        const norm = Math.sqrt(energy);
        best = Math.max(best, bestSimilarity(segments, target, offset * BANDS) / norm);
      }
      if (offset < lastOffset) window.advance(offset);
    }
    return best;
  }

  function score(pcm, reference) {
    const frames = fingerprint(pcm.subarray(0, RATE * MAX_SECONDS));
    const length = Math.min(SEGMENT_FRAMES, frames.length, reference.length);
    if (length < MIN_FRAMES) return 0;
    return bestMatch(removeLoudness(frames), segmentsOf(reference, length), length);
  }

  globalThis.Gemidao = { RATE, MAX_SECONDS, THRESHOLD, fingerprint, score };
})();
