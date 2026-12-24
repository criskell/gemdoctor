import * as ort from './ort.wasm.min.mjs';

const THRESHOLD = 0.649;
const WINDOW = 160000;
const HOP = 80000;

ort.env.wasm.numThreads = 1;
ort.env.wasm.wasmPaths = chrome.runtime.getURL('ai/');
const session = ort.InferenceSession.create(chrome.runtime.getURL('ai/gemido.onnx'));

function decode(base64) {
  const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
  return Float32Array.from(new Int16Array(bytes.buffer), sample => sample / 32767);
}

function fill(part) {
  const window = new Float32Array(WINDOW);
  for (let i = 0; i < WINDOW; i += part.length) window.set(part.subarray(0, WINDOW - i), i);
  return window;
}

async function isMoan(pcm) {
  const model = await session;
  for (let at = 0; at === 0 || at + HOP < pcm.length; at += HOP) {
    const audio = new ort.Tensor('float32', fill(pcm.subarray(at, at + WINDOW)), [1, WINDOW]);
    const { score } = await model.run({ audio });
    if (score.data[0] > THRESHOLD) return true;
  }
  return false;
}

chrome.runtime.onMessage.addListener((message, sender, respond) => {
  if (message.target !== 'offscreen') return false;
  isMoan(decode(message.audio)).then(respond, error => {
    console.warn('[gemdoctor]', error);
    respond(false);
  });
  return true;
});
