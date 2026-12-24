self.addEventListener('fetch', event => {
  if (event.request.method !== 'POST' || !new URL(event.request.url).pathname.endsWith('/share')) return;
  event.respondWith((async () => {
    const file = (await event.request.formData()).get('file');
    await (await caches.open('shared')).put('file', new Response(file));
    return Response.redirect('./', 303);
  })());
});
