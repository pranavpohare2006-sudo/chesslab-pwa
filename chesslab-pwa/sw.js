const CACHE_NAME = 'chesslab-pwa-v6';
const SHELL_ASSETS = [
  './',
  './index.html',
  './manifest.webmanifest',
  './css/styles.css',
  './js/chess-engine.js',
  './js/pieces-svg.js',
  './js/starter-data.js',
  './js/storage.js',
  './js/firebase-config.js',
  './js/firebase-sync.js',
  './js/pdf-service.js',
  './js/book-qa.js',
  './js/board-ui.js',
  './js/sound.js',
  './js/views-primary.js',
  './js/views-arena.js',
  './js/views-tools.js',
  './js/app.js',
  './icons/icon-192.png',
  './icons/icon-512.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) =>
      Promise.allSettled(SHELL_ASSETS.map((asset) => cache.add(asset)))
    )
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);

  // Never cache external Firebase/Gemini/CDN API requests
  if (
    url.hostname.includes('googleapis.com') ||
    url.hostname.includes('firebase') ||
    url.hostname.includes('gstatic.com') ||
    url.hostname.includes('jsdelivr.net')
  ) {
    return;
  }

  // Cache-first with background refresh & offline navigation fallback
  if (url.origin === self.location.origin) {
    event.respondWith(
      caches.match(req).then((cached) => {
        const networkFetch = fetch(req)
          .then((res) => {
            if (res && res.status === 200) {
              const copy = res.clone();
              caches.open(CACHE_NAME).then((cache) => cache.put(req, copy));
            }
            return res;
          })
          .catch(() => cached || (req.mode === 'navigate' ? caches.match('./index.html') : new Response('', { status: 504 })));
        return cached || networkFetch;
      })
    );
  }
});
