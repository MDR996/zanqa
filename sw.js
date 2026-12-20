// Zanqa service worker: works offline, refreshes its copy in the background.
const CACHE = 'batchhub-v3';
const CORE = ['./', './index.html', './manifest.webmanifest', './icon-192.png', './icon-512.png', './icon-180.png'];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(CORE)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', e => {
  e.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k.startsWith('batchhub-') && k !== CACHE).map(k => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', e => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== location.origin) return;
  const key = req.mode === 'navigate' ? './index.html' : req;
  if (req.mode === 'navigate' || /\/(index\.html)?$/.test(url.pathname)) {
    /* page: network first (newest version on every open), cache if offline/slow */
    e.respondWith(caches.open(CACHE).then(async c => {
      const net = fetch(url.pathname.endsWith('/') ? req : req, {cache: 'no-cache'}).then(r => { if (r.ok) c.put('./index.html', r.clone()); return r; });
      const timeout = new Promise(res => setTimeout(res, 5000));
      try { const r = await Promise.race([net, timeout]); if (r) return r; } catch (err) {}
      return (await c.match('./index.html')) || net;
    }));
    return;
  }
  const work = caches.open(CACHE).then(async c => {
    const cached = await c.match(key, {ignoreSearch: true});
    const net = fetch(req, {cache: 'no-cache'})
      .then(r => { if (r.ok) c.put(key, r.clone()); return r; })
      .catch(() => cached);
    return {cached, net};
  });
  e.respondWith(work.then(({cached, net}) => cached || net));
  e.waitUntil(work.then(({net}) => net).catch(() => {}));
});

self.addEventListener('notificationclick', e => {
  e.notification.close();
  const url = (e.notification.data && e.notification.data.url) || './';
  e.waitUntil(self.clients.matchAll({type: 'window', includeUncontrolled: true}).then(list => {
    for (const c of list) { if ('focus' in c) { c.navigate && c.navigate(url).catch(() => {}); return c.focus(); } }
    return self.clients.openWindow(url);
  }));
});
