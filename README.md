# GemDoctor

Português | [English](README.en.md)

Extensão do Chrome que bloqueia o gemidão do zap no WhatsApp Web antes de tocar.

A comparação do áudio é feita em Rust (WebAssembly), no próprio navegador.

<img src="docs/toast.png" alt="Aviso de gemidão bloqueado" width="500">

## Instalar

1. Abra `chrome://extensions` e ligue o Modo do desenvolvedor.
2. Clique em "Carregar sem compactação" e escolha a pasta `extension`.
3. Recarregue o WhatsApp Web.

## Limites

- Reconhece só o gemidão de referência.
- Se a análise falhar, o áudio toca.

## Desenvolver

```sh
node tools/build-wasm.mjs
node gemidao.mjs arquivo.ogg
node test/run.mjs referencia.ogg
```

Precisa de Node, ffmpeg e Rust com o alvo `wasm32-unknown-unknown`.

A pasta `web` tem uma página para checar arquivos no celular.
