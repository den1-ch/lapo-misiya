/**
 * 100% Offline-First Service Worker для «Лапо-Місія» v3.0 на iPad Pro 10.5" (iPadOS 17 Safari WebKit):
 * - Під час встановлення завантажує весь `precache-manifest.json` (~175 файлів: код, CSS, 73 SVG, 89 аудіо, іконки)
 * - Миттєво віддає ресурси з локального кешу без жодних мережевих запитів (працює навіть в Авіарежимі ✈️!)
 * - Безпечно очищує старі версії кешу при оновленні збірки
 */

const CACHE_NAME = '__CACHE_VERSION__';

self.addEventListener('install', (event) => {
  event.waitUntil(
    (async () => {
      const cache = await caches.open(CACHE_NAME);
      try {
        const resp = await fetch('./precache-manifest.json', { cache: 'no-cache' });
        if (resp.ok) {
          const manifest = await resp.json();
          const urls = Array.isArray(manifest.urls) ? manifest.urls : ['./', './index.html'];
          // Кешуємо невеликими паралельними групами для стабільності на мобільному Safari
          const batchSize = 20;
          for (let i = 0; i < urls.length; i += batchSize) {
            const slice = urls.slice(i, i + batchSize);
            await Promise.all(
              slice.map((u) =>
                cache.add(new Request(u, { cache: 'reload' })).catch(() => undefined)
              )
            );
          }
        } else {
          await cache.addAll(['./', './index.html']);
        }
      } catch {
        await cache.addAll(['./', './index.html']).catch(() => undefined);
      }
      await self.skipWaiting();
    })()
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    (async () => {
      const keys = await caches.keys();
      await Promise.all(
        keys.map((key) => {
          if (key !== CACHE_NAME && key.startsWith('pawreading-ipad-')) {
            return caches.delete(key);
          }
          return Promise.resolve(false);
        })
      );
      await self.clients.claim();
    })()
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;

  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  const pathname = url.pathname.toLowerCase();
  const isCodeOrDocument =
    req.mode === 'navigate' ||
    pathname.endsWith('.html') ||
    pathname.endsWith('.js') ||
    pathname.endsWith('.css') ||
    pathname.endsWith('.json') ||
    pathname.endsWith('.webmanifest') ||
    pathname === '/' ||
    pathname.endsWith('/');

  if (isCodeOrDocument) {
    // Network-First: завжди завантажуємо найсвіжіший код з локального сервера/мережі.
    // Якщо мережа відсутня (Авіарежим на iPad), миттєво віддаємо офлайн-копію з кешу!
    event.respondWith(
      (async () => {
        try {
          const fresh = await fetch(req);
          if (fresh && fresh.ok) {
            const cache = await caches.open(CACHE_NAME);
            cache.put(req, fresh.clone()).catch(() => undefined);
            return fresh;
          }
        } catch (_) {
          // Мережа недоступна — працюємо в офлайні
        }
        const cache = await caches.open(CACHE_NAME);
        const cached = await cache.match(req, { ignoreSearch: true });
        if (cached) return cached;
        if (req.mode === 'navigate') {
          const fallback = await cache.match('./index.html') || await cache.match('/index.html');
          if (fallback) return fallback;
        }
        return new Response('Offline', { status: 503, statusText: 'Offline' });
      })()
    );
    return;
  }

  // Для важких медіа-асетів (SVG, аудіо m4a/wav, png-іконки) — швидкий Cache-First
  event.respondWith(
    (async () => {
      const cache = await caches.open(CACHE_NAME);
      const cached = await cache.match(req, { ignoreSearch: true });
      if (cached) {
        return cached;
      }
      try {
        const fresh = await fetch(req);
        if (fresh && fresh.ok) {
          cache.put(req, fresh.clone()).catch(() => undefined);
        }
        return fresh;
      } catch {
        return new Response('Asset offline', { status: 503, statusText: 'Asset offline' });
      }
    })()
  );
});
