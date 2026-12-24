import '../extension/reference.js';
import { pcm } from '../tools/pcm.mjs';

if (process.env.WASM) await import('../extension/detector-wasm.js');
const ref = pcm(process.argv[2]);
const noise = s => Float32Array.from({ length: 16000 * s }, (_, i) => 0.3 * Math.sin(i * i * 12.9898));
for (const [name, a] of [['gemidão 5 s', ref], ['outro áudio 5 s', noise(5)], ['outro áudio 60 s', noise(60)], ['outro áudio 120 s', noise(120)]]) {
  Gemidao.score(a, GEMIDAO_REFERENCE);
  const t = performance.now();
  for (let i = 0; i < 3; i++) Gemidao.score(a, GEMIDAO_REFERENCE);
  console.log(name.padEnd(20), ((performance.now() - t) / 3).toFixed(0), 'ms');
}
