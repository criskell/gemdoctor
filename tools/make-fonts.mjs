import { readFileSync, writeFileSync } from 'node:fs';

const modules = process.argv[2];
const root = new URL('..', import.meta.url);
const fonts = {
  'Anti Gemidao Pixel': '@fontsource/geist-pixel/files/geist-pixel-latin-400-normal.woff2',
  'Anti Gemidao Mono': '@fontsource-variable/geist-mono/files/geist-mono-latin-wght-normal.woff2',
};
const encoded = Object.fromEntries(Object.entries(fonts).map(([family, file]) =>
  [family, readFileSync(`${modules}/${file}`).toString('base64')]));

writeFileSync(new URL('extension/fonts.js', root), `globalThis.GEMIDAO_FONTS=${JSON.stringify(encoded)};\n`);
writeFileSync(new URL('extension/fonts-LICENSE.txt', root),
  ['@fontsource/geist-pixel', '@fontsource-variable/geist-mono']
    .map(font => readFileSync(`${modules}/${font}/LICENSE`, 'utf8')).join('\n'));
