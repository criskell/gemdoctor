import { writeFileSync, copyFileSync } from 'node:fs';
import { pcm } from './pcm.mjs';

const root = new URL('..', import.meta.url);
const peaks = Gemidao.fingerprint(pcm(process.argv[2]));
writeFileSync(new URL('extension/reference.js', root), `globalThis.GEMIDAO_REFERENCE=${JSON.stringify(peaks)};\n`);
for (const f of ['reference.js']) copyFileSync(new URL(`extension/${f}`, root), new URL(`web/${f}`, root));
console.log(`${peaks.length} picos gravados`);
