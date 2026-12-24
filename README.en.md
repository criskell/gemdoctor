# GemDoctor

[Português](README.md) | English

Chrome extension that blocks the "gemidão do zap" (a Brazilian prank moan audio) on WhatsApp Web before it plays.

Everything runs inside the browser, in two layers:

1. **Fingerprint** (Rust, WebAssembly): recognizes the classic audio.
2. **Model** ([EfficientAT mn04](https://github.com/fschmid56/EfficientAT) + custom classifier): holds anything that sounds like moaning.

<img src="docs/toast.png" alt="Blocked audio warning, in Portuguese" width="500">

The interface is in Portuguese.

## Install

1. Open `chrome://extensions` and turn on Developer mode.
2. Click "Load unpacked" and choose the `extension` folder.
3. Reload WhatsApp Web.

## Limits

- The classifier was trained on only 7 moan examples: it can miss a moan or hold a normal audio, mostly screams.
- If analysis fails, the audio plays.

## Develop

```sh
node tools/build-wasm.mjs
node gemidao.mjs file.ogg
node test/run.mjs reference.ogg
```

Requires Node, ffmpeg and Rust with the `wasm32-unknown-unknown` target.

### Train the model

Requires Python with `torch`, `torchaudio`, `torchvision` and `onnx`, a clone of [EfficientAT](https://github.com/fschmid56/EfficientAT) and the [`mn04_as`](https://github.com/fschmid56/EfficientAT/releases/tag/v0.0.1) weights.

```sh
python tools/train-model.py --efficientat EfficientAT --weights mn04_as.pt \
  --positives moans/ --negatives normal-audio/
```

The script writes `extension/ai/gemido.onnx` and updates the threshold.

The `web` folder has a page to check files on a phone.
