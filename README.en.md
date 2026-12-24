# GemDoctor

[Português](README.md) | English

Chrome extension that blocks the "gemidão do zap" (a Brazilian prank moan audio) on WhatsApp Web before it plays.

Audio matching runs in Rust (WebAssembly), inside the browser.

<img src="docs/toast.png" alt="Blocked audio warning, in Portuguese" width="500">

The interface is in Portuguese.

## Install

1. Open `chrome://extensions` and turn on Developer mode.
2. Click "Load unpacked" and choose the `extension` folder.
3. Reload WhatsApp Web.

## Limits

- Only recognizes the reference audio.
- If analysis fails, the audio plays.

## Develop

```sh
node tools/build-wasm.mjs
node gemidao.mjs file.ogg
node test/run.mjs reference.ogg
```

Requires Node, ffmpeg and Rust with the `wasm32-unknown-unknown` target.

The `web` folder has a page to check files on a phone.
