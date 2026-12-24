(() => {
  try {
    const bytes = Uint8Array.from(atob('__WASM__'), c => c.charCodeAt(0));
    const wasm = new WebAssembly.Instance(new WebAssembly.Module(bytes)).exports;
    const flatReferences = new WeakMap();

    const flatten = reference => {
      if (!flatReferences.has(reference)) flatReferences.set(reference, Float32Array.from(reference.flat()));
      return flatReferences.get(reference);
    };

    const copyToWasm = data => {
      const pointer = wasm.alloc(data.length);
      new Float32Array(wasm.memory.buffer, pointer, data.length).set(data);
      return pointer;
    };

    Gemidao.score = (pcm, reference) => {
      const audio = pcm.subarray(0, Gemidao.RATE * Gemidao.MAX_SECONDS);
      const expected = flatten(reference);
      const audioPointer = copyToWasm(audio);
      const expectedPointer = copyToWasm(expected);
      try {
        return wasm.score(audioPointer, audio.length, expectedPointer, expected.length);
      } finally {
        wasm.dealloc(audioPointer, audio.length);
        wasm.dealloc(expectedPointer, expected.length);
      }
    };
    Gemidao.engine = 'wasm';
  } catch (error) {
    console.warn('[gemdoctor] sem WebAssembly, usando JavaScript:', error);
  }
})();
