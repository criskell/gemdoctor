const PAGE = 'ai/offscreen.html';

let opening;

async function openOffscreen() {
  if (await chrome.offscreen.hasDocument()) return;
  opening ??= chrome.offscreen.createDocument({
    url: PAGE,
    reasons: ['WORKERS'],
    justification: 'Analisa o áudio no próprio aparelho antes de tocar.',
  }).finally(() => { opening = undefined; });
  await opening;
}

chrome.runtime.onMessage.addListener((message, sender, respond) => {
  if (message.target !== 'background') return false;
  openOffscreen()
    .then(() => chrome.runtime.sendMessage({ target: 'offscreen', audio: message.audio }))
    .then(respond, () => respond(false));
  return true;
});
