(() => {
  const RATE = 32000;
  const MAX_SECONDS = 60;
  const MIN_SECONDS = 0.5;
  const TIMEOUT_MS = 6000;
  const pending = new Map();

  addEventListener('message', event => {
    if (event.source !== window || event.data?.type !== 'gemdoctor:answer') return;
    pending.get(event.data.id)?.(event.data.moan);
  });

  function encode(pcm) {
    const samples = Int16Array.from(pcm, value => Math.max(-1, Math.min(1, value)) * 32767);
    const bytes = new Uint8Array(samples.buffer);
    let binary = '';
    for (let i = 0; i < bytes.length; i += 0x8000) binary += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
    return btoa(binary);
  }

  async function soundsLikeMoan(bytes) {
    const audio = await new OfflineAudioContext(1, 1, RATE).decodeAudioData(bytes);
    if (audio.duration < MIN_SECONDS) return false;
    const id = crypto.randomUUID();
    const answer = new Promise(resolve => {
      pending.set(id, resolve);
      setTimeout(resolve, TIMEOUT_MS, false);
    });
    const pcm = audio.getChannelData(0).subarray(0, RATE * MAX_SECONDS);
    postMessage({ type: 'gemdoctor:ask', id, audio: encode(pcm) }, location.origin);
    return answer.finally(() => pending.delete(id));
  }

  globalThis.GemidaoModel = { soundsLikeMoan };
})();
