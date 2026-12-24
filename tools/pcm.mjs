import { execFileSync } from 'node:child_process';
import '../extension/detector.js';

function decode(input, filters = []) {
  const args = ['-v', 'error', ...input, ...filters, '-ac', '1', '-ar', String(Gemidao.RATE), '-f', 'f32le', '-'];
  const raw = execFileSync('ffmpeg', args, { maxBuffer: 1 << 28 });
  return new Float32Array(raw.buffer.slice(raw.byteOffset, raw.byteOffset + raw.length));
}

export const pcm = (file, filters) => decode(['-i', file], filters);
export const synth = source => decode(['-f', 'lavfi', '-i', source]);
