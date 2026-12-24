#!/usr/bin/env node
import './extension/reference.js';
import { pcm } from './tools/pcm.mjs';

const s = Gemidao.score(pcm(process.argv[2]), GEMIDAO_REFERENCE);
const hit = s >= Gemidao.THRESHOLD;
console.log(`${hit ? 'É CILADA' : 'parece seguro'} (similaridade ${s.toFixed(2)})`);
process.exit(hit ? 1 : 0);
