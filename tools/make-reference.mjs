import { writeFileSync, copyFileSync } from 'node:fs';
import { pcm } from './pcm.mjs';

const root = new URL('..', import.meta.url);
const frames = Gemidao.fingerprint(pcm(process.argv[2]));
writeFileSync(new URL('extension/reference.js', root), `globalThis.GEMIDAO_REFERENCE=${JSON.stringify(frames)};\n`);
for (const f of ['detector.js', 'reference.js']) copyFileSync(new URL(`extension/${f}`, root), new URL(`web/${f}`, root));
console.log(`${frames.length} quadros gravados`);
