(() => {
  const { score, THRESHOLD, RATE } = globalThis.Gemidao;
  const reference = globalThis.GEMIDAO_REFERENCE;
  const media = HTMLMediaElement.prototype;
  const originalPlay = media.play;
  const originalPause = media.pause;
  const verdicts = new Map();
  const allowedSources = new Set();
  const pendingPlays = new WeakMap();
  async function analyse(source) {
    const bytes = await (await fetch(source)).arrayBuffer();
    const audio = await new OfflineAudioContext(1, 1, RATE).decodeAudioData(bytes);
    if (score(audio.getChannelData(0), reference) >= THRESHOLD) return 'known';
    const again = await (await fetch(source)).arrayBuffer();
    return await globalThis.GemidaoModel.soundsLikeMoan(again) ? 'suspect' : null;
  }

  function cachedVerdict(source) {
    if (!verdicts.has(source)) {
      verdicts.set(source, analyse(source).catch(error => {
        console.warn('[gemdoctor] não consegui analisar:', error);
        verdicts.delete(source);
        return null;
      }));
    }
    return verdicts.get(source);
  }

  function showWarning(element, source, kind) {
    globalThis.GemidaoToast.show({
      kind,
      onPlayAnyway() {
        allowedSources.add(source);
        originalPlay.call(element);
      },
    });
  }

  async function playIfSafe(element, source) {
    const request = {};
    pendingPlays.set(element, request);
    const verdict = await cachedVerdict(source);
    if (pendingPlays.get(element) !== request) {
      throw new DOMException('Pausado durante a análise', 'AbortError');
    }
    if (!verdict) return originalPlay.call(element);
    showWarning(element, source, verdict);
    throw new DOMException('Gemidão bloqueado', 'NotAllowedError');
  }

  media.pause = function () {
    pendingPlays.delete(this);
    return originalPause.call(this);
  };

  media.play = function () {
    const source = this.currentSrc || this.src;
    const needsAnalysis = source.startsWith('blob:') && !allowedSources.has(source);
    return needsAnalysis ? playIfSafe(this, source) : originalPlay.call(this);
  };
})();
