mod peaks;
mod spectrum;

use peaks::Peak;
use spectrum::Spectrum;

unsafe fn samples<'a>(pointer: *const f32, len: usize) -> &'a [f32] {
    core::slice::from_raw_parts(pointer, len)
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
pub unsafe extern "C" fn fingerprint(pcm: *const f32, pcm_len: usize, out: *mut f32, out_len: usize) -> usize {
    let found = peaks::find_peaks(&Spectrum::new(), samples(pcm, pcm_len));
    let out = core::slice::from_raw_parts_mut(out, out_len);
    for (slot, peak) in out.chunks_exact_mut(2).zip(&found) {
        slot[0] = peak.frame as f32;
        slot[1] = peak.bin as f32;
    }
    found.len().min(out_len / 2)
}

#[no_mangle]
pub unsafe extern "C" fn score(
    pcm: *const f32,
    pcm_len: usize,
    reference: *const f32,
    reference_len: usize,
) -> f32 {
    let query = peaks::find_peaks(&Spectrum::new(), samples(pcm, pcm_len));
    let known: Vec<Peak> = samples(reference, reference_len)
        .chunks_exact(2)
        .map(|pair| Peak { frame: pair[0] as u32, bin: pair[1] as u32 })
        .collect();
    peaks::similarity(&query, &known)
}
