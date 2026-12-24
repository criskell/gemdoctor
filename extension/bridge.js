addEventListener('message', async event => {
  if (event.source !== window || event.data?.type !== 'gemdoctor:ask') return;
  const { id, audio } = event.data;
  const moan = await chrome.runtime.sendMessage({ target: 'background', audio }).catch(() => false);
  postMessage({ type: 'gemdoctor:answer', id, moan: moan === true }, location.origin);
});
