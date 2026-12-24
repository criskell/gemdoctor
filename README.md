# GemDoctor

Português | [English](README.en.md)

Extensão do Chrome que bloqueia o gemidão do zap no WhatsApp Web antes de tocar.

Tudo roda no próprio navegador, em duas camadas:

1. **Impressão digital** (Rust, WebAssembly): reconhece o gemidão clássico.
2. **Modelo** ([EfficientAT mn04](https://github.com/fschmid56/EfficientAT) + classificador próprio): segura o que soa como gemido.

<img src="docs/toast.png" alt="Aviso de gemidão bloqueado" width="500">

## Instalar

1. Abra `chrome://extensions` e ligue o Modo do desenvolvedor.
2. Clique em "Carregar sem compactação" e escolha a pasta `extension`.
3. Recarregue o WhatsApp Web.

## Limites

- O classificador foi treinado com só 7 exemplos de gemido: pode deixar passar gemido ou segurar áudio normal, principalmente grito.
- Se a análise falhar, o áudio toca.

## Desenvolver

```sh
node tools/build-wasm.mjs
node gemidao.mjs arquivo.ogg
node test/run.mjs referencia.ogg
```

Precisa de Node, ffmpeg e Rust com o alvo `wasm32-unknown-unknown`.

### Treinar o modelo

Precisa de Python com `torch`, `torchaudio`, `torchvision` e `onnx`, um clone do [EfficientAT](https://github.com/fschmid56/EfficientAT) e os pesos [`mn04_as`](https://github.com/fschmid56/EfficientAT/releases/tag/v0.0.1).

```sh
python tools/train-model.py --efficientat EfficientAT --weights mn04_as_mAP_432.pt \
  --positives gemidos/ --negatives audios-normais/
```

O modelo publicado usa também dados públicos como exemplos negativos:

```sh
  --nonspeech train.zip --nonspeech-csv train.csv --nonspeech-test-csv test.csv \
  --vocalsound vs_release_44k.zip
```

São o [Nonspeech7k](https://zenodo.org/records/6967442) e o [VocalSound](https://github.com/YuanGongND/vocalsound).

O script grava `extension/ai/gemido.onnx` e o limiar (`--threshold`, padrão 0,76).

A pasta `web` tem uma página para checar arquivos no celular.
