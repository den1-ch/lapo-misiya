/**
 * 100% Offline-First Service Worker для «Лапо-Місія» (PWA, Cloudflare Pages + Safari WebKit):
 * - Під час встановлення завантажує `precache-manifest.json` (код, CSS, SVG, аудіо, іконки)
 *   із виключенням службових файлів Cloudflare Pages (`/_headers`, `/_redirects`, `/robots.txt`)
 * - Пропускає `/cdn-cgi/` та кешує навігацію лише при `fresh.ok && !fresh.redirected && fresh.type === 'basic'`
 * - Використовує `AbortController` таймаут (3.5 с) для Network-First і миттєво перемикається на кеш в офлайні
 */

const CACHE_NAME = '__CACHE_VERSION__';
const NETWORK_TIMEOUT_MS = 3500;
const EXCLUDED_PRECACHE_FILES = new Set([
  '_headers',
  '_redirects',
  'robots.txt',
  'sw.js',
  'precache-manifest.json',
]);

function isExcludedFromPrecache(urlStr) {
  try {
    const clean = String(urlStr || '').split('?', 1)[0].split('#', 1)[0];
    const parts = clean.split('/');
    const base = parts[parts.length - 1] || '';
    return EXCLUDED_PRECACHE_FILES.has(base) || base.endsWith('.cer') || base.endsWith('.pem');
  } catch (_) {
    return false;
  }
}

async function fetchWithTimeout(req, timeoutMs) {
  if (typeof AbortController === 'undefined') {
    return fetch(req);
  }
  const controller = new AbortController();
  const timerId = setTimeout(() => {
    try {
      controller.abort();
    } catch (_) {
      // Ігноруємо помилку скасування
    }
  }, timeoutMs);
  try {
    return await fetch(req, { signal: controller.signal });
  } finally {
    clearTimeout(timerId);
  }
}

async function safeCachePut(cache, key, response) {
  try {
    await cache.put(key, response);
  } catch (_) {
    // Ігноруємо помилки квоти сховища або перерваного читання тіла відповіді
  }
}

self.addEventListener('install', (event) => {
  event.waitUntil(
    (async () => {
      const cache = await caches.open(CACHE_NAME);
      try {
        const resp = await fetchWithTimeout(new Request('./precache-manifest.json', { cache: 'no-cache' }), 6000);
        if (resp && resp.ok && resp.type === 'basic') {
          const manifest = await resp.json();
          const rawUrls = Array.isArray(manifest.urls) ? manifest.urls : ['./', './index.html'];
          const urls = rawUrls.filter((u) => !isExcludedFromPrecache(u));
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
          await cache.addAll(['./', './index.html']).catch(() => undefined);
        }
      } catch (_) {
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
          if (key !== CACHE_NAME && key.startsWith('pawreading-')) {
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

  // Критично для Cloudflare Pages + Zero Trust Access: ніколи не перехоплювати /cdn-cgi/ та службові файли
  if (
    url.pathname.startsWith('/cdn-cgi/') ||
    url.pathname === '/_headers' ||
    url.pathname === '/_redirects' ||
    url.pathname === '/robots.txt'
  ) {
    return;
  }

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
    // Network-First із таймаутом AbortController (3.5 с) та швидким офлайн-фолбеком із кешу
    event.respondWith(
      (async () => {
        try {
          const fresh = await fetchWithTimeout(req, NETWORK_TIMEOUT_MS);
          if (fresh) {
            const canCache =
              req.mode === 'navigate'
                ? fresh.ok && !fresh.redirected && fresh.type === 'basic'
                : fresh.ok && fresh.type === 'basic';
            if (canCache) {
              const cache = await caches.open(CACHE_NAME);
              await safeCachePut(cache, req, fresh.clone());
            }
            if (fresh.ok || fresh.type === 'opaqueredirect' || (fresh.status >= 300 && fresh.status < 500)) {
              return fresh;
            }
          }
        } catch (_) {
          // Мережа недоступна або перевищено таймаут — працюємо з офлайн-кешу
        }
        try {
          const cache = await caches.open(CACHE_NAME);
          const cached = await cache.match(req, { ignoreSearch: true });
          if (cached) return cached;
          if (req.mode === 'navigate') {
            const fallback = (await cache.match('./index.html')) || (await cache.match('/index.html'));
            if (fallback) return fallback;
          }
        } catch (_) {
          // Ігноруємо помилки доступу до Cache Storage
        }
        return new Response('Offline', { status: 503, statusText: 'Offline' });
      })()
    );
    return;
  }

  // Для важких медіа-асетів (SVG, аудіо m4a/wav, png-іконки) — швидкий Cache-First
  event.respondWith(
    (async () => {
      let cache = null;
      try {
        cache = await caches.open(CACHE_NAME);
        const cached = await cache.match(req, { ignoreSearch: true });
        if (cached) {
          return cached;
        }
      } catch (_) {
        // Якщо Cache Storage тимчасово недоступний — йдемо в мережу
      }
      try {
        const fresh = await fetch(req);
        if (cache && fresh && fresh.ok && fresh.type === 'basic') {
          await safeCachePut(cache, req, fresh.clone());
        }
        return fresh;
      } catch (_) {
        return new Response('Asset offline', { status: 503, statusText: 'Asset offline' });
      }
    })()
  );
});
