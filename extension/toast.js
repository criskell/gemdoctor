(() => {
  const HOST_ID = 'anti-gemidao';
  const STYLES = `
    :host { all: initial; position: fixed; top: 20px; right: 20px; z-index: 2147483647; }
    * { box-sizing: border-box; margin: 0; }
    .toast {
      width: min(440px, calc(100vw - 40px)); overflow: hidden;
      background: #07130f; color: #a9c9bb; border: 1px solid #1f4d3c; border-radius: 2px;
      box-shadow: 0 24px 60px #000a, 0 0 0 6px #030a0799;
      font: 400 14px/1.6 'Anti Gemidao Mono', ui-monospace, monospace; -webkit-font-smoothing: antialiased;
      animation: enter .45s cubic-bezier(.2, .8, .2, 1) both;
    }
    .body { display: flex; gap: 16px; padding: 20px 16px 18px; }
    .icon { flex: none; width: 48px; height: 48px; display: grid; place-items: center; background: #34d399; border-radius: 2px; }
    h2 { color: #fff; font: 400 27px/1.05 'Anti Gemidao Pixel', monospace; letter-spacing: -.02em; }
    p { margin-top: 8px; }
    .actions { display: flex; flex-wrap: wrap; gap: 10px; padding: 0 16px 16px; }
    button {
      padding: 9px 14px; border: 1px solid #1f4d3c; border-radius: 2px; background: none; color: #fff;
      font: 650 13.5px/1.3 'Anti Gemidao Mono', ui-monospace, monospace; cursor: pointer;
      transition: background .2s, border-color .2s, color .2s;
    }
    button:hover { border-color: #5eead4; color: #5eead4; }
    button.primary { background: #34d399; border-color: #34d399; color: #03130c; }
    button.primary:hover { background: #d1fae5; border-color: #d1fae5; color: #03130c; }
    button:focus-visible { outline: 2px solid #5eead4; outline-offset: 3px; }
    kbd { margin-left: 10px; padding: 1px 6px; border: 1px solid #03130c66; border-radius: 2px; font: inherit; font-size: 11.5px; font-weight: 400; }
    @keyframes enter { from { opacity: 0; transform: translateX(32px); } }
    @media (prefers-reduced-motion: reduce) { .toast { animation: none; } }
  `;
  const ICON_COLOR = '#03130c';
  const MUTED_SPEAKER = [
    'M3 9h4l5-4v14l-5-4H3Z',
    'm15.5 9.5 5 5m0-5-5 5',
  ];

  const COPY = {
    known: {
      title: 'É gemidão!',
      text: 'Segurei o áudio antes de tocar. Ninguém ouviu nada.',
      keep: 'Manter bloqueado',
    },
    suspect: {
      title: 'Parece gemido',
      text: 'Não é o gemidão conhecido, mas soa como um. Segurei antes de tocar.',
      keep: 'Não tocar',
    },
  };

  let fontsLoaded = false;
  let dismiss = () => {};

  function loadFonts() {
    if (fontsLoaded) return;
    fontsLoaded = true;
    for (const [family, base64] of Object.entries(globalThis.GEMIDAO_FONTS ?? {})) {
      const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
      const weight = family.endsWith('Mono') ? '100 900' : '400';
      document.fonts.add(new FontFace(family, bytes, { weight }));
    }
  }

  function element(tag, properties = {}, ...children) {
    const node = Object.assign(document.createElement(tag), properties);
    node.append(...children);
    return node;
  }

  function speakerIcon() {
    const namespace = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(namespace, 'svg');
    const attributes = { viewBox: '0 0 24 24', width: 28, height: 28, 'aria-hidden': true };
    Object.entries(attributes).forEach(([name, value]) => svg.setAttribute(name, value));
    MUTED_SPEAKER.forEach((shape, index) => {
      const path = document.createElementNS(namespace, 'path');
      path.setAttribute('d', shape);
      path.setAttribute('fill', index === 0 ? ICON_COLOR : 'none');
      path.setAttribute('stroke', ICON_COLOR);
      path.setAttribute('stroke-width', '2');
      path.setAttribute('stroke-linecap', 'square');
      svg.append(path);
    });
    return svg;
  }

  function show({ kind, onPlayAnyway }) {
    const copy = COPY[kind];
    dismiss();
    loadFonts();

    const host = element('div', { id: HOST_ID });
    const root = host.attachShadow({ mode: 'open' });
    const sheet = new CSSStyleSheet();
    sheet.replaceSync(STYLES);
    root.adoptedStyleSheets = [sheet];

    const closeOnEscape = event => {
      if (event.key !== 'Escape') return;
      event.preventDefault();
      event.stopImmediatePropagation();
      dismiss();
    };
    dismiss = () => {
      removeEventListener('keydown', closeOnEscape, true);
      host.remove();
    };

    const keep = element('button', { type: 'button', className: 'primary', onclick: () => dismiss() },
      copy.keep, element('kbd', { textContent: 'Esc' }));
    const play = element('button', { type: 'button', textContent: 'Tocar mesmo assim' });
    play.onclick = () => {
      dismiss();
      onPlayAnyway();
    };

    const toast = element('div', { className: 'toast' },
      element('div', { className: 'body' },
        element('span', { className: 'icon' }, speakerIcon()),
        element('div', {},
          element('h2', { textContent: copy.title }),
          element('p', { textContent: copy.text }))),
      element('div', { className: 'actions' }, keep, play));
    toast.setAttribute('role', 'alert');

    root.append(toast);
    document.body.append(host);
    addEventListener('keydown', closeOnEscape, true);
  }

  globalThis.GemidaoToast = { show };
})();
