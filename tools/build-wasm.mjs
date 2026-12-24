import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync, copyFileSync } from 'node:fs';

const root = new URL('..', import.meta.url);
execFileSync('cargo', ['build', '--release', '--target', 'wasm32-unknown-unknown'], {
  cwd: new URL('rust/', root), stdio: 'inherit',
  env: { ...process.env, RUSTFLAGS: '-C target-feature=+simd128' },
});
const wasm = readFileSync(new URL('rust/target/wasm32-unknown-unknown/release/gemidao.wasm', root));
const glue = readFileSync(new URL('tools/wasm-glue.js', root), 'utf8').replace('__WASM__', wasm.toString('base64'));
writeFileSync(new URL('extension/detector-wasm.js', root), glue);
copyFileSync(new URL('extension/detector-wasm.js', root), new URL('web/detector-wasm.js', root));
console.log(`wasm: ${(wasm.length / 1024).toFixed(1)} KB`);
