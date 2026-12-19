/**
 * 100% Offline-First Service Worker для «Лапо-Місія» (PWA, Cloudflare Pages + Safari WebKit):
 * - Під час встановлення завантажує `precache-manifest.json` через `fetchWithTimeout` + `sanitizeResponse`
 *   (усуває `redirected: true` від Cloudflare Pages `308 Permanent Redirect` на `*.html`)
 * - Мапить URL-аліаси (`/` ↔ `/index.html`, `/privacy` ↔ `/privacy.html`, `/support` ↔ `/support.html`)
 *   при кешуванні та офлайн-пошуку, додатково страхуючи `navigate` через `sanitizeResponse`
 * - Виключає службові файли Cloudflare Pages (`/_headers`, `/_redirects`, `/robots.txt`) та `/cdn-cgi/`
 * - Використовує `AbortController` таймаут (3.5 с) для Network-First і миттєво перемикається на кеш в офлайні
 */

const CACHE_NAME = '__CACHE_VERSION__';
const NETWORK_TIMEOUT_MS = 3500;
const PRECACHE_TIMEOUT_MS = 10000;
const EXCLUDED_PRECACHE_FILES = new Set([
  '_headers',
  '_redirects',
  'robots.txt',
  'sw.js',
  'precache-manifest.json',
]);
const STRIPPED_SANITIZE_HEADERS = [
  'location',
  'content-encoding',
  'content-length',
  'transfer-encoding',
];
const NULL_BODY_STATUSES = new Set([204, 205, 304]);
const HTML_ALIAS_MAP = {
  '/': ['/index.html'],
  '/index.html': ['/'],
  '/privacy': ['/privacy.html'],
  '/privacy/': ['/privacy', '/privacy.html'],
  '/privacy.html': ['/privacy'],
  '/support': ['/support.html'],
  '/support/': ['/support', '/support.html'],
  '/support.html': ['/support'],
};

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

function resolveSwUrl(urlStr) {
  return new URL(urlStr, self.location.href).href;
}

function getAliasUrls(reqOrUrl) {
  try {
    const raw = typeof reqOrUrl === 'string' ? reqOrUrl : reqOrUrl.url;
    const url = new URL(raw, self.location.origin);
    const aliases = HTML_ALIAS_MAP[url.pathname.toLowerCase()];
    if (!aliases) return [];
    return aliases.map((p) => new URL(p, self.location.origin).href);
  } catch (_) {
    return [];
  }
}

async function sanitizeResponse(response) {
  if (!response || !response.redirected) {
    return response;
  }
  const headers = new Headers(response.headers);
  for (const name of STRIPPED_SANITIZE_HEADERS) {
    headers.delete(name);
  }
  const status = response.status >= 200 && response.status <= 599 ? response.status : 200;
  const body = NULL_BODY_STATUSES.has(status)
    ? null
    : await response.clone().arrayBuffer();
  return new Response(body, {
    status,
    statusText: response.statusText,
    headers,
  });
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

async function cacheWithAliases(cache, req, cleanResponse) {
  const aliases = getAliasUrls(req);
  await safeCachePut(cache, req, aliases.length > 0 ? cleanResponse.clone() : cleanResponse);
  for (let i = 0; i < aliases.length; i++) {
    const isLast = i === aliases.length - 1;
    await safeCachePut(cache, aliases[i], isLast ? cleanResponse : cleanResponse.clone());
  }
}

async function matchWithAliases(cache, req) {
  const direct = await cache.match(req, { ignoreSearch: true });
  if (direct) return direct;
  for (const aliasUrl of getAliasUrls(req)) {
    const hit = await cache.match(aliasUrl, { ignoreSearch: true });
    if (hit) return hit;
  }
  return undefined;
}

async function precacheUrl(cache, urlStr) {
  try {
    const req = new Request(resolveSwUrl(urlStr), { cache: 'reload' });
    const resp = await fetchWithTimeout(req, PRECACHE_TIMEOUT_MS);
    if (!resp || !resp.ok || resp.type !== 'basic') {
      return;
    }
    const clean = await sanitizeResponse(resp);
    await cacheWithAliases(cache, req, clean);
  } catch (_) {
    // Ігноруємо окремий збій precache, щоб не зірвати встановлення SW
  }
}

self.addEventListener('install', (event) => {
  event.waitUntil(
    (async () => {
      const cache = await caches.open(CACHE_NAME);
      const fallbackUrls = ['./', './index.html'];
      try {
        const manifestReq = new Request(resolveSwUrl('./precache-manifest.json'), { cache: 'no-cache' });
        const resp = await fetchWithTimeout(manifestReq, PRECACHE_TIMEOUT_MS);
        if (resp && resp.ok && resp.type === 'basic') {
          const manifest = await resp.json();
          const rawUrls = Array.isArray(manifest.urls) ? manifest.urls : fallbackUrls;
          const urls = rawUrls.filter((u) => !isExcludedFromPrecache(u));
          // Кешуємо невеликими паралельними групами для стабільності на мобільному Safari
          const batchSize = 20;
          for (let i = 0; i < urls.length; i += batchSize) {
            const slice = urls.slice(i, i + batchSize);
            await Promise.all(slice.map((u) => precacheUrl(cache, u)));
          }
        } else {
          await Promise.all(fallbackUrls.map((u) => precacheUrl(cache, u)));
        }
      } catch (_) {
        await Promise.all(fallbackUrls.map((u) => precacheUrl(cache, u)));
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
    pathname.endsWith('/') ||
    Boolean(HTML_ALIAS_MAP[pathname]);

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
              const toCache = fresh.redirected ? await sanitizeResponse(fresh) : fresh.clone();
              await cacheWithAliases(cache, req, toCache);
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
          const cached = await matchWithAliases(cache, req);
          if (cached) {
            return req.mode === 'navigate' && cached.redirected
              ? await sanitizeResponse(cached)
              : cached;
          }
          if (req.mode === 'navigate') {
            const fallback =
              (await cache.match(resolveSwUrl('./index.html'), { ignoreSearch: true })) ||
              (await cache.match(resolveSwUrl('./'), { ignoreSearch: true }));
            if (fallback) {
              return fallback.redirected ? await sanitizeResponse(fallback) : fallback;
            }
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
          const toCache = fresh.redirected ? await sanitizeResponse(fresh) : fresh.clone();
          await safeCachePut(cache, req, toCache);
        }
        return fresh;
      } catch (_) {
        return new Response('Asset offline', { status: 503, statusText: 'Asset offline' });
      }
    })()
  );
});
