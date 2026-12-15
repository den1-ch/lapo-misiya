import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import vm from 'node:vm';
import { afterEach, describe, expect, it, vi } from 'vitest';

const SW_ABS_PATH = path.resolve(__dirname, '../../public/sw.js');
const SW_SOURCE = fs.readFileSync(SW_ABS_PATH, 'utf8');
const SW_FILE_URL = pathToFileURL(SW_ABS_PATH).href;
const ORIGIN = 'https://read.orbitatomlab.com';
const CACHE_NAME = '__CACHE_VERSION__';

type ListenerFn = (event: unknown) => void;

interface MockResponseOpts {
  status?: number;
  statusText?: string;
  type?: ResponseType;
  redirected?: boolean;
  headers?: Record<string, string>;
}

function normalizeUrl(reqOrUrl: Request | string): string {
  const raw = typeof reqOrUrl === 'string' ? reqOrUrl : reqOrUrl.url;
  return new URL(raw, `${ORIGIN}/sw.js`).href;
}

function stripSearch(urlStr: string): string {
  const u = new URL(urlStr);
  u.search = '';
  u.hash = '';
  return u.href;
}

function makeMockResponse(body: string | null, opts: MockResponseOpts = {}): Response {
  const {
    status = 200,
    statusText = 'OK',
    type = 'basic',
    redirected = false,
    headers = { 'content-type': 'text/html; charset=utf-8' },
  } = opts;

  if (type === 'opaqueredirect' || type === 'opaque' || status === 0) {
    const hdrs = new Headers(headers);
    const opaqueResp = {
      ok: false,
      status: 0,
      statusText: '',
      type,
      redirected,
      headers: hdrs,
      clone: () => makeMockResponse(body, opts),
      arrayBuffer: async () => new ArrayBuffer(0),
      text: async () => '',
      json: async () => ({}),
    };
    return opaqueResp as unknown as Response;
  }

  const resp = new Response(body, { status, statusText, headers });
  Object.defineProperty(resp, 'type', { value: type, configurable: true });
  Object.defineProperty(resp, 'redirected', { value: redirected, configurable: true });
  resp.clone = () => makeMockResponse(body, opts);
  return resp;
}

function makeNavRequest(urlPath: string, method = 'GET'): Request {
  const fullUrl = urlPath.startsWith('http') ? urlPath : new URL(urlPath, ORIGIN).href;
  return { url: fullUrl, method, mode: 'navigate' } as unknown as Request;
}

function makeAssetRequest(urlPath: string, method = 'GET'): Request {
  const fullUrl = urlPath.startsWith('http') ? urlPath : new URL(urlPath, ORIGIN).href;
  return { url: fullUrl, method, mode: 'same-origin' } as unknown as Request;
}

class FakeCache {
  readonly entries = new Map<string, Response>();
  readonly add = vi.fn(async () => {
    throw new Error('Сирий cache.add() заборонений у sw.js (P0 #5)');
  });
  readonly addAll = vi.fn(async () => {
    throw new Error('Сирий cache.addAll() заборонений у sw.js (P0 #5)');
  });
  readonly put = vi.fn(async (reqOrUrl: Request | string, resp: Response) => {
    this.entries.set(normalizeUrl(reqOrUrl), resp);
  });
  readonly match = vi.fn(async (reqOrUrl: Request | string, opts?: { ignoreSearch?: boolean }) => {
    const target = normalizeUrl(reqOrUrl);
    const exact = this.entries.get(target);
    if (exact) return exact.clone();
    if (opts?.ignoreSearch) {
      const targetNoSearch = stripSearch(target);
      for (const [k, v] of this.entries.entries()) {
        if (stripSearch(k) === targetNoSearch) {
          return v.clone();
        }
      }
    }
    return undefined;
  });
}

class FakeCacheStorage {
  readonly stores = new Map<string, FakeCache>();
  readonly open = vi.fn(async (name: string) => {
    let cache = this.stores.get(name);
    if (!cache) {
      cache = new FakeCache();
      this.stores.set(name, cache);
    }
    return cache;
  });
  readonly keys = vi.fn(async () => Array.from(this.stores.keys()));
  readonly delete = vi.fn(async (name: string) => this.stores.delete(name));
}

function createSwHarness(
  fetchImpl: (input: Request | string, init?: RequestInit) => Promise<Response>,
  opts: { disableAbortController?: boolean } = {}
) {
  const listeners = new Map<string, ListenerFn[]>();
  const cacheStorage = new FakeCacheStorage();
  const fetchMock = vi.fn(fetchImpl);
  const skipWaiting = vi.fn(async () => undefined);
  const claim = vi.fn(async () => undefined);

  const swSelf = {
    location: new URL(`${ORIGIN}/sw.js`),
    skipWaiting,
    clients: { claim },
    addEventListener(type: string, fn: ListenerFn) {
      const list = listeners.get(type) ?? [];
      list.push(fn);
      listeners.set(type, list);
    },
  };

  const sandbox: Record<string, unknown> = {
    self: swSelf,
    caches: cacheStorage,
    fetch: fetchMock,
    Request,
    Response,
    Headers,
    URL,
    AbortController: opts.disableAbortController ? undefined : AbortController,
    setTimeout: (...args: Parameters<typeof setTimeout>) => globalThis.setTimeout(...args),
    clearTimeout: (...args: Parameters<typeof clearTimeout>) => globalThis.clearTimeout(...args),
  };

  vm.runInContext(SW_SOURCE, vm.createContext(sandbox), { filename: SW_FILE_URL });

  async function dispatchLifecycle(type: 'install' | 'activate'): Promise<void> {
    const waits: Promise<unknown>[] = [];
    for (const fn of listeners.get(type) ?? []) {
      fn({ waitUntil: (p: Promise<unknown>) => waits.push(p) });
    }
    await Promise.all(waits);
  }

  async function dispatchFetch(request: Request): Promise<{ intercepted: boolean; response?: Response }> {
    let responded: Promise<Response> | Response | undefined;
    for (const fn of listeners.get('fetch') ?? []) {
      fn({
        request,
        respondWith: (p: Promise<Response> | Response) => {
          responded = p;
        },
      });
    }
    if (responded === undefined) {
      return { intercepted: false };
    }
    return { intercepted: true, response: await responded };
  }

  return { cacheStorage, fetchMock, skipWaiting, claim, dispatchLifecycle, dispatchFetch };
}

describe('Service Worker (ipad-app/public/sw.js — P0 #5 Cloudflare 308 та офлайн-аліаси)', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('install санітизує Cloudflare 308 (redirected: true), заповнює URL-аліаси та ігнорує службові файли', async () => {
    const pages: Record<string, { body: string; redirected: boolean; location?: string }> = {
      '/': { body: '<html>GAME_HOME</html>', redirected: false },
      '/index.html': { body: '<html>GAME_HOME</html>', redirected: true, location: '/' },
      '/privacy.html': { body: '<html>PRIVACY_PAGE</html>', redirected: true, location: '/privacy' },
      '/support.html': { body: '<html>SUPPORT_PAGE</html>', redirected: true, location: '/support' },
    };

    const sw = createSwHarness(async (input) => {
      const pathname = new URL(normalizeUrl(input)).pathname;
      if (pathname === '/precache-manifest.json') {
        return makeMockResponse(
          JSON.stringify({
            urls: [
              './',
              './index.html',
              './privacy.html',
              './support.html',
              './assets/app.js',
              './assets/broken-500.js',
              './assets/login-redirect.js',
              './_headers',
              './_redirects',
              './robots.txt',
              './sw.js',
              './precache-manifest.json',
              './tosia-ipad-rootCA.cer',
              './dev.pem',
            ],
          }),
          { headers: { 'content-type': 'application/json' } }
        );
      }
      if (pages[pathname]) {
        const p = pages[pathname];
        const hdrs: Record<string, string> = {
          'content-type': 'text/html; charset=utf-8',
        };
        if (p.redirected) {
          hdrs['content-encoding'] = 'br';
          hdrs['content-length'] = '999';
          hdrs['transfer-encoding'] = 'chunked';
        }
        if (p.location) hdrs.location = p.location;
        return makeMockResponse(p.body, { status: 200, type: 'basic', redirected: p.redirected, headers: hdrs });
      }
      if (pathname === '/assets/app.js') {
        return makeMockResponse('console.log("ok");', { headers: { 'content-type': 'application/javascript' } });
      }
      if (pathname === '/assets/broken-500.js') {
        return makeMockResponse('err', { status: 500, statusText: 'Server Error' });
      }
      if (pathname === '/assets/login-redirect.js') {
        return makeMockResponse(null, { type: 'opaqueredirect', status: 0 });
      }
      return makeMockResponse('not found', { status: 404 });
    });

    await sw.dispatchLifecycle('install');
    expect(sw.skipWaiting).toHaveBeenCalledTimes(1);

    const cache = sw.cacheStorage.stores.get(CACHE_NAME)!;
    expect(cache.add).not.toHaveBeenCalled();
    expect(cache.addAll).not.toHaveBeenCalled();

    // Службові файли Cloudflare та локальні сертифікати ніколи не завантажуються і не кешуються
    const fetchedPaths = sw.fetchMock.mock.calls.map(([req]) => new URL(normalizeUrl(req)).pathname);
    for (const forbidden of ['/_headers', '/_redirects', '/robots.txt', '/sw.js', '/tosia-ipad-rootCA.cer', '/dev.pem']) {
      expect(fetchedPaths).not.toContain(forbidden);
      expect(cache.entries.has(`${ORIGIN}${forbidden}`)).toBe(false);
    }
    expect(cache.entries.has(`${ORIGIN}/assets/broken-500.js`)).toBe(false);
    expect(cache.entries.has(`${ORIGIN}/assets/login-redirect.js`)).toBe(false);

    // Усі 6 HTML-маршрутів у кеші мають redirected === false, status === 200 та очищені заголовки
    const expectedHtml: Array<[string, string]> = [
      ['/', 'GAME_HOME'],
      ['/index.html', 'GAME_HOME'],
      ['/privacy', 'PRIVACY_PAGE'],
      ['/privacy.html', 'PRIVACY_PAGE'],
      ['/support', 'SUPPORT_PAGE'],
      ['/support.html', 'SUPPORT_PAGE'],
    ];
    for (const [route, marker] of expectedHtml) {
      const cached = cache.entries.get(`${ORIGIN}${route}`);
      expect(cached, `Очікувався чистий кеш для ${route}`).toBeDefined();
      expect(cached!.redirected).toBe(false);
      expect(cached!.status).toBe(200);
      expect(cached!.headers.get('content-type')).toContain('text/html');
      expect(cached!.headers.get('location')).toBeNull();
      expect(cached!.headers.get('content-encoding')).toBeNull();
      expect(cached!.headers.get('content-length')).toBeNull();
      expect(cached!.headers.get('transfer-encoding')).toBeNull();
      expect(await cached!.clone().text()).toContain(marker);
    }
  });

  it('install при збої precache-manifest.json санітизує резервні ./ та ./index.html без cache.addAll', async () => {
    const sw = createSwHarness(async (input) => {
      const pathname = new URL(normalizeUrl(input)).pathname;
      if (pathname === '/precache-manifest.json') {
        throw new TypeError('Network offline');
      }
      return makeMockResponse('<html>FALLBACK_HOME</html>', {
        status: 200,
        type: 'basic',
        redirected: pathname === '/index.html',
      });
    });

    await sw.dispatchLifecycle('install');
    const cache = sw.cacheStorage.stores.get(CACHE_NAME)!;
    expect(cache.addAll).not.toHaveBeenCalled();
    expect(cache.entries.get(`${ORIGIN}/`)?.redirected).toBe(false);
    expect(cache.entries.get(`${ORIGIN}/index.html`)?.redirected).toBe(false);
    expect(sw.skipWaiting).toHaveBeenCalledTimes(1);
  });

  it('activate видаляє лише застарілі кеші pawreading-* та викликає clients.claim()', async () => {
    const sw = createSwHarness(async () => makeMockResponse('ok'));
    await sw.cacheStorage.open('pawreading-v4-old123');
    await sw.cacheStorage.open(CACHE_NAME);
    await sw.cacheStorage.open('unrelated-cache');

    await sw.dispatchLifecycle('activate');

    expect(sw.cacheStorage.stores.has('pawreading-v4-old123')).toBe(false);
    expect(sw.cacheStorage.stores.has(CACHE_NAME)).toBe(true);
    expect(sw.cacheStorage.stores.has('unrelated-cache')).toBe(true);
    expect(sw.claim).toHaveBeenCalledTimes(1);
  });

  it('офлайн navigate повертає правильну сторінку для всіх 6 маршрутів + аліас із "/" і страхує legacy redirected кеш', async () => {
    let offline = false;
    const sw = createSwHarness(async (input) => {
      if (offline) throw new TypeError('Offline');
      const pathname = new URL(normalizeUrl(input)).pathname;
      if (pathname === '/precache-manifest.json') {
        return makeMockResponse(JSON.stringify({ urls: ['./', './index.html', './privacy.html', './support.html'] }), {
          headers: { 'content-type': 'application/json' },
        });
      }
      if (pathname === '/privacy.html') return makeMockResponse('<html>PRIVACY_OK</html>', { redirected: true });
      if (pathname === '/support.html') return makeMockResponse('<html>SUPPORT_OK</html>', { redirected: true });
      return makeMockResponse('<html>INDEX_OK</html>', { redirected: pathname === '/index.html' });
    });

    await sw.dispatchLifecycle('install');
    offline = true;

    const routes: Array<[string, string]> = [
      ['/', 'INDEX_OK'],
      ['/index.html', 'INDEX_OK'],
      ['/privacy', 'PRIVACY_OK'],
      ['/privacy.html', 'PRIVACY_OK'],
      ['/privacy/?lang=en', 'PRIVACY_OK'],
      ['/support', 'SUPPORT_OK'],
      ['/support.html', 'SUPPORT_OK'],
      ['/support/', 'SUPPORT_OK'],
      ['/unknown-spa-route', 'INDEX_OK'],
    ];

    for (const [route, expectedMarker] of routes) {
      const res = await sw.dispatchFetch(makeNavRequest(route));
      expect(res.intercepted).toBe(true);
      expect(res.response!.status).toBe(200);
      expect(res.response!.redirected).toBe(false);
      expect(await res.response!.text()).toContain(expectedMarker);
    }

    // Захист у глибину: навіть якщо в кеші вже лежить legacy-відповідь із redirected: true, navigate її санітизує
    const cache = sw.cacheStorage.stores.get(CACHE_NAME)!;
    cache.entries.clear();
    cache.entries.set(`${ORIGIN}/privacy.html`, makeMockResponse('<html>LEGACY_PRIVACY</html>', { redirected: true }));
    cache.entries.set(`${ORIGIN}/index.html`, makeMockResponse('<html>LEGACY_INDEX</html>', { redirected: true }));

    const privRes = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(privRes.response!.redirected).toBe(false);
    expect(await privRes.response!.text()).toContain('LEGACY_PRIVACY');

    const spaFallback = await sw.dispatchFetch(makeNavRequest('/deep-link'));
    expect(spaFallback.response!.redirected).toBe(false);
    expect(await spaFallback.response!.text()).toContain('LEGACY_INDEX');

    // Порожній кеш в офлайні ➔ 503 Offline
    cache.entries.clear();
    const emptyRes = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(emptyRes.response!.status).toBe(503);
  });

  it('пропускає /cdn-cgi/*, /_headers, /_redirects, /robots.txt, POST-запити та чужі origin', async () => {
    const sw = createSwHarness(async () => makeMockResponse('ok'));

    const bypassed: Request[] = [
      makeNavRequest('/cdn-cgi/access/login'),
      makeAssetRequest('/cdn-cgi/rum'),
      makeAssetRequest('/_headers'),
      makeAssetRequest('/_redirects'),
      makeAssetRequest('/robots.txt'),
      makeAssetRequest('/index.html', 'POST'),
      makeNavRequest('https://evil.example.com/index.html'),
    ];

    for (const req of bypassed) {
      const res = await sw.dispatchFetch(req);
      expect(res.intercepted, `Запит ${req.method} ${req.url} не має перехоплюватись`).toBe(false);
    }
    expect(sw.fetchMock).not.toHaveBeenCalled();
  });

  it('AbortController (3500 мс) скасовує завислий fetch і перемикається на кеш; не кешує opaqueredirect та 500', async () => {
    vi.useFakeTimers();
    let mode: 'hang' | 'opaqueredirect' | '500' | '404' | 'nav-redirected' | 'ok' = 'hang';
    let capturedSignal: AbortSignal | undefined;

    const sw = createSwHarness(async (_req, init) => {
      capturedSignal = init?.signal ?? undefined;
      if (mode === 'hang') {
        return new Promise<Response>((_resolve, reject) => {
          capturedSignal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')));
        });
      }
      if (mode === 'opaqueredirect') return makeMockResponse(null, { type: 'opaqueredirect', status: 0 });
      if (mode === '500') return makeMockResponse('Internal Error', { status: 500, statusText: 'Server Error' });
      if (mode === '404') return makeMockResponse('Missing', { status: 404, statusText: 'Not Found' });
      if (mode === 'nav-redirected') return makeMockResponse('<html>CF_LOGIN</html>', { status: 200, redirected: true });
      return makeMockResponse('<html>FRESH_PRIVACY</html>', { status: 200, redirected: false });
    });

    const cache = await sw.cacheStorage.open(CACHE_NAME);
    await cache.put(`${ORIGIN}/privacy`, makeMockResponse('<html>CACHED_PRIVACY</html>'));

    // 1. Таймаут 3500 мс ➔ abort() ➔ фолбек у кеш
    const timeoutPromise = sw.dispatchFetch(makeNavRequest('/privacy'));
    await vi.advanceTimersByTimeAsync(3500);
    const timeoutRes = await timeoutPromise;
    expect(capturedSignal?.aborted).toBe(true);
    expect(timeoutRes.response!.status).toBe(200);
    expect(await timeoutRes.response!.text()).toContain('CACHED_PRIVACY');

    // 2. opaqueredirect (Cloudflare Access) повертається браузеру і не перезаписує кеш
    mode = 'opaqueredirect';
    const opaqueRes = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(opaqueRes.response!.type).toBe('opaqueredirect');
    expect(await cache.entries.get(`${ORIGIN}/privacy`)!.clone().text()).toContain('CACHED_PRIVACY');

    // 3. status 500 не кешується і віддає фолбек із кешу
    mode = '500';
    const err500Res = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(err500Res.response!.status).toBe(200);
    expect(await err500Res.response!.text()).toContain('CACHED_PRIVACY');

    // 4. status 404 та redirected navigate не кешуються
    mode = '404';
    const err404Res = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(err404Res.response!.status).toBe(404);
    mode = 'nav-redirected';
    const redirNavRes = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(redirNavRes.response!.status).toBe(200);
    expect(await cache.entries.get(`${ORIGIN}/privacy`)!.clone().text()).toContain('CACHED_PRIVACY');

    // 5. Успішна свіжа навігація 200 OK оновлює обидва аліаси (/privacy та /privacy.html)
    mode = 'ok';
    const okRes = await sw.dispatchFetch(makeNavRequest('/privacy'));
    expect(await okRes.response!.text()).toContain('FRESH_PRIVACY');
    expect(await cache.entries.get(`${ORIGIN}/privacy`)!.clone().text()).toContain('FRESH_PRIVACY');
    expect(await cache.entries.get(`${ORIGIN}/privacy.html`)!.clone().text()).toContain('FRESH_PRIVACY');
  });

  it('Cache-First обслуговує медіа-асети, санітизує redirected-відповіді та віддає 503 в офлайні', async () => {
    let networkState: 'ok-redirected' | 'offline' = 'ok-redirected';
    const sw = createSwHarness(
      async () => {
        if (networkState === 'offline') throw new TypeError('Offline');
        return makeMockResponse('<svg>TOSIA</svg>', {
          status: 200,
          type: 'basic',
          redirected: true,
          headers: { 'content-type': 'image/svg+xml' },
        });
      },
      { disableAbortController: true }
    );

    // Cache miss ➔ fetch ➔ санітизація й кешування
    const missRes = await sw.dispatchFetch(makeAssetRequest('/assets/svg/img_cat.svg'));
    expect(missRes.response!.status).toBe(200);
    expect(sw.fetchMock).toHaveBeenCalledTimes(1);
    const cache = sw.cacheStorage.stores.get(CACHE_NAME)!;
    expect(cache.entries.get(`${ORIGIN}/assets/svg/img_cat.svg`)?.redirected).toBe(false);

    // Cache hit ➔ без звернення до мережі
    networkState = 'offline';
    const hitRes = await sw.dispatchFetch(makeAssetRequest('/assets/svg/img_cat.svg'));
    expect(hitRes.response!.status).toBe(200);
    expect(await hitRes.response!.text()).toContain('TOSIA');
    expect(sw.fetchMock).toHaveBeenCalledTimes(1);

    // Відсутній у кеші медіа-асет в офлайні ➔ 503 Asset offline
    const offlineAsset = await sw.dispatchFetch(makeAssetRequest('/assets/svg/missing.svg'));
    expect(offlineAsset.response!.status).toBe(503);
  });
});
