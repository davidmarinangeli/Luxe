// Luxe offline cache: network first for the page (so updates land), cache first for hashed assets.
const CACHE = 'luxe-v3';
// Ninja's product photos for the guides, hotlinked from Ninja's image server and kept once seen (never in the repo).
const PHOTOS = 'luxe-photos';
const PHOTO_HOST = 'assets.sharkninja.com';
self.addEventListener('install', (e) => { self.skipWaiting(); e.waitUntil(caches.open(CACHE).then((c) => c.addAll(['./', './manifest.webmanifest']))); });
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== CACHE && k !== PHOTOS).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  if (new URL(req.url).host === PHOTO_HOST) {
    e.respondWith(caches.open(PHOTOS).then((c) => c.match(req.url).then((hit) => hit || fetch(req).then((r) => { if (r.ok) c.put(req.url, r.clone()); return r; }))));
    return;
  }
  if (new URL(req.url).origin !== location.origin) return;
  if (req.mode === 'navigate') {
    // The app at './' and the site's own pages are separate documents: each keeps its own copy (without its query).
    const page = /\/(gear|privacy|support)\.html$/.exec(new URL(req.url).pathname);
    const key = page ? `.${page[0]}` : './';
    e.respondWith(fetch(req).then((r) => { if (r.ok) { const copy = r.clone(); caches.open(CACHE).then((c) => c.put(key, copy)); } return r; }).catch(() => caches.match(key)));
    return;
  }
  // Safari plays a film only from byte ranges: they are cut from the whole file, kept the first time it is asked for.
  const range = /^bytes=(\d+)-(\d*)$/.exec(req.headers.get('range') || '');
  if (range) { e.respondWith(whole(req.url).then((r) => (r.status === 200 ? part(r, Number(range[1]), range[2]) : r))); return; }
  e.respondWith(whole(req));
});

/** A file of ours, from the cache or kept on its way through. Only complete answers are kept. */
const whole = (req) => caches.match(req).then((hit) => hit || fetch(req).then((r) => {
  if (r.status === 200) { const copy = r.clone(); caches.open(CACHE).then((c) => c.put(req, copy)); }
  return r;
}));

const part = async (r, from, to) => {
  const all = await r.blob();
  const end = Math.min(to ? Number(to) : all.size - 1, all.size - 1);
  if (from > end) return new Response(null, { status: 416, headers: { 'Content-Range': `bytes */${all.size}` } });
  return new Response(all.slice(from, end + 1), { status: 206, headers: {
    'Content-Type': r.headers.get('Content-Type') || '', 'Content-Length': String(end + 1 - from),
    'Content-Range': `bytes ${from}-${end}/${all.size}`, 'Accept-Ranges': 'bytes',
  } });
};
