import { existsSync, readdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import '../extension/reference.js';
import { pcm, synth } from '../tools/pcm.mjs';

const ref = process.argv[2];
const noisy = (a, amp) => a.map((v, i) => v + amp * Math.sin(i * i * 12.9898));
const pad = a => { const o = new Float32Array(a.length + 16000 * 8); o.set(a, 16000 * 3 + 137); return noisy(o, 0.01); };

const cases = [
  [true, 'original', pcm(ref)],
  [true, 'volume baixo', pcm(ref, ['-af', 'volume=0.1'])],
  [true, 'com ruído', noisy(pcm(ref), 0.1)],
  [true, 'no meio de outro áudio', pad(pcm(ref))],
  [true, 'só 2,5 s do meio', pcm(ref, ['-ss', '1.3', '-t', '2.5'])],
  [true, 'filtro de telefone', pcm(ref, ['-af', 'highpass=f=300,lowpass=f=3400'])],
  [true, 'mais lento', pcm(ref, ['-af', 'atempo=0.9'])],
  [true, 'mais rápido', pcm(ref, ['-af', 'atempo=1.25'])],
  [true, 'tom 5% abaixo', pcm(ref, ['-af', 'asetrate=48000*0.95,aresample=48000'])],
  [true, 'tom 10% acima', pcm(ref, ['-af', 'asetrate=48000*1.1,aresample=48000'])],
  [true, 'eco', pcm(ref, ['-af', 'aecho=0.8:0.7:60:0.4'])],
  [true, 'distorcido', pcm(ref).map(v => Math.max(-0.15, Math.min(0.15, v)) * 6)],
  [true, 'só 1,5 s', pcm(ref, ['-ss', '2', '-t', '1.5'])],
  [false, 'silêncio', new Float32Array(16000 * 5)],
  [false, 'ruído branco', synth('anoisesrc=d=8:a=0.5')],
  [false, 'ruído rosa', synth('anoisesrc=d=8:color=pink')],
  [false, 'tom puro', synth('sine=f=440:d=8')],
  [false, 'ao contrário', pcm(ref, ['-af', 'areverse'])],
];
const local = new URL('local/', import.meta.url);
if (existsSync(local)) {
  for (const name of readdirSync(local)) cases.push([true, `local/${name}`, pcm(fileURLToPath(new URL(name, local)))]);
}
for (const f of process.argv.slice(3)) cases.push([false, f, pcm(f)]);

let failed = 0;
for (const [want, name, audio] of cases) {
  const s = Gemidao.score(audio, GEMIDAO_REFERENCE);
  const ok = (s >= Gemidao.THRESHOLD) === want;
  failed += !ok;
  console.log(`${ok ? 'ok ' : 'FALHOU'} ${s.toFixed(2)} ${name}`);
}
process.exit(failed ? 1 : 0);
