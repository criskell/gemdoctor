(() => {
  const RATE = 16000;
  const MAX_SECONDS = 120;
  const THRESHOLD = 0.14;
  const MAX_PEAKS_PER_SECOND = 40;

  const bytes = Uint8Array.from(atob('__WASM__'), c => c.charCodeAt(0));
  const wasm = new WebAssembly.Instance(new WebAssembly.Module(bytes)).exports;
  const flatReferences = new WeakMap();
  const floats = (pointer, length) => new Float32Array(wasm.memory.buffer, pointer, length);

  function withBuffers(lengths, use) {
    const pointers = lengths.map(length => wasm.alloc(length));
    try {
      return use(...pointers);
    } finally {
      pointers.forEach((pointer, index) => wasm.dealloc(pointer, lengths[index]));
    }
  }

  function flatten(reference) {
    if (!flatReferences.has(reference)) flatReferences.set(reference, Float32Array.from(reference.flat()));
    return flatReferences.get(reference);
  }

  function score(pcm, reference) {
    const audio = pcm.subarray(0, RATE * MAX_SECONDS);
    const expected = flatten(reference);
    return withBuffers([audio.length, expected.length], (audioPointer, expectedPointer) => {
      floats(audioPointer, audio.length).set(audio);
      floats(expectedPointer, expected.length).set(expected);
      return wasm.score(audioPointer, audio.length, expectedPointer, expected.length);
    });
  }

  function fingerprint(pcm) {
    const size = 2 * MAX_PEAKS_PER_SECOND * Math.ceil(pcm.length / RATE);
    return withBuffers([pcm.length, size], (audioPointer, peaksPointer) => {
      floats(audioPointer, pcm.length).set(pcm);
      const count = wasm.fingerprint(audioPointer, pcm.length, peaksPointer, size);
      const values = floats(peaksPointer, 2 * count);
      return Array.from({ length: count }, (_, i) => [values[2 * i], values[2 * i + 1]]);
    });
  }

  globalThis.Gemidao = { RATE, THRESHOLD, fingerprint, score };
})();
