use core::f64::consts::PI;

pub const RATE: usize = 16000;
pub const FRAME_SIZE: usize = 1024;

pub struct Spectrum {
    cos: [f32; FRAME_SIZE / 2],
    sin: [f32; FRAME_SIZE / 2],
    hann: [f32; FRAME_SIZE],
}

impl Spectrum {
    pub fn new() -> Self {
        let twiddle = |i: usize| -2.0 * PI * i as f64 / FRAME_SIZE as f64;
        let hann = |i: usize| 0.5 - 0.5 * (2.0 * PI * i as f64 / (FRAME_SIZE - 1) as f64).cos();
        Spectrum {
            cos: core::array::from_fn(|i| twiddle(i).cos() as f32),
            sin: core::array::from_fn(|i| twiddle(i).sin() as f32),
            hann: core::array::from_fn(|i| hann(i) as f32),
        }
    }

    pub fn transform(&self, frame: &[f32], re: &mut [f32; FRAME_SIZE], im: &mut [f32; FRAME_SIZE]) {
        for i in 0..FRAME_SIZE {
            re[i] = frame[i] * self.hann[i];
        }
        im.fill(0.0);
        self.fft(re, im);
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
