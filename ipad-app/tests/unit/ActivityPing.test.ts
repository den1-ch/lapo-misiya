import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  ACTIVITY_PING_ENDPOINT,
  ACTIVITY_PING_MAX_COUNT,
  ACTIVITY_PING_SEEN_STORAGE_KEY,
  ACTIVITY_PING_SESSION_STORAGE_KEY,
  ACTIVITY_PING_STORAGE_KEY,
  ACTIVITY_PING_THROTTLE_MS,
  clampPendingOpens,
  createActivityPingController,
  detectActivityMode,
  detectTrafficSource,
  hasExistingVisitorMarker,
  hasSessionPingMarker,
  isActivityPingAllowed,
  isDocumentActivelyVisible,
  markSessionPinged,
  markVisitorSeen,
  readPendingOpens,
  startActivityPing,
  stripAttributionQueryParams,
  writePendingOpens,
} from '../../src/engine/ActivityPing';

type HappyDomWindow = Window & {
  happyDOM?: { setURL(url: string): void };
  Capacitor?: { isNativePlatform?: () => boolean };
};

function setTestUrl(url: string): void {
  const win = window as unknown as HappyDomWindow;
  win.happyDOM?.setURL(url);
}

function setNavigatorProp(prop: string, value: unknown): void {
  Object.defineProperty(navigator, prop, {
    configurable: true,
    writable: true,
    value,
  });
}

function setVisibilityState(state: 'visible' | 'hidden' | 'prerender'): void {
  Object.defineProperty(document, 'visibilityState', {
    configurable: true,
    get: () => state,
  });
}

function setDocumentPrerendering(value: boolean | undefined): void {
  Object.defineProperty(document, 'prerendering', {
    configurable: true,
    get: () => value,
  });
}

function setDocumentReferrer(referrer: string): void {
  Object.defineProperty(document, 'referrer', {
    configurable: true,
    get: () => referrer,
  });
}

describe('ActivityPing (анонімний 1st-party лічильник відкриттів Web / PWA)', () => {
  const originalSendBeacon = (navigator as unknown as { sendBeacon?: unknown }).sendBeacon;
  const originalFetch = globalThis.fetch;
  const originalMatchMedia = window.matchMedia;
  const originalOnLine = navigator.onLine;
  const originalWebdriver = navigator.webdriver;
  const originalStandalone = (navigator as unknown as { standalone?: boolean }).standalone;

  beforeEach(() => {
    setTestUrl('https://read.orbitatomlab.com/');
    delete (window as unknown as HappyDomWindow).Capacitor;
    setNavigatorProp('onLine', true);
    setNavigatorProp('webdriver', false);
    setNavigatorProp('standalone', undefined);
    setNavigatorProp('sendBeacon', undefined);
    setVisibilityState('visible');
    setDocumentPrerendering(false);
    setDocumentReferrer('');
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn(() => ({ matches: false })),
    });
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
  });

  afterEach(() => {
    delete (window as unknown as HappyDomWindow).Capacitor;
    setTestUrl('http://localhost:8080/');
    setNavigatorProp('onLine', originalOnLine);
    setNavigatorProp('webdriver', originalWebdriver);
    setNavigatorProp('standalone', originalStandalone);
    setNavigatorProp('sendBeacon', originalSendBeacon);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: originalMatchMedia,
    });
    globalThis.fetch = originalFetch;
    setVisibilityState('visible');
    setDocumentPrerendering(false);
    setDocumentReferrer('');
    vi.restoreAllMocks();
  });

  describe('clamp / read / write pending buffer', () => {
    it('обмежує значення в межах 0..100 і відхиляє нескінченні числа', () => {
      expect(clampPendingOpens(-5)).toBe(0);
      expect(clampPendingOpens(0)).toBe(0);
      expect(clampPendingOpens(4.9)).toBe(4);
      expect(clampPendingOpens(100)).toBe(100);
      expect(clampPendingOpens(250)).toBe(ACTIVITY_PING_MAX_COUNT);
      expect(clampPendingOpens(Number.NaN)).toBe(0);
      expect(clampPendingOpens(Number.POSITIVE_INFINITY)).toBe(0);
    });

    it('безпечно читає та записує paw_reading_pending_opens_v1 без пошкодження прогресу', () => {
      localStorage.setItem('paw_reading_progress_v3', '{"totalStars":17}');

      expect(readPendingOpens()).toBe(0);
      writePendingOpens(7);
      expect(localStorage.getItem(ACTIVITY_PING_STORAGE_KEY)).toBe('7');
      expect(readPendingOpens()).toBe(7);

      localStorage.setItem(ACTIVITY_PING_STORAGE_KEY, 'not-a-number');
      expect(readPendingOpens()).toBe(0);

      localStorage.setItem(ACTIVITY_PING_STORAGE_KEY, '999');
      expect(readPendingOpens()).toBe(100);

      expect(localStorage.getItem('paw_reading_progress_v3')).toBe('{"totalStars":17}');
    });

    it('поглинає помилки localStorage без console.error', () => {
      vi.spyOn(localStorage, 'getItem').mockImplementation(() => {
        throw new Error('storage denied');
      });
      vi.spyOn(localStorage, 'setItem').mockImplementation(() => {
        throw new Error('quota exceeded');
      });

      expect(readPendingOpens()).toBe(0);
      expect(() => writePendingOpens(5)).not.toThrow();
      expect(console.error).not.toHaveBeenCalled();
    });
  });

  describe('isActivityPingAllowed та detectActivityMode', () => {
    it('дозволяє лише продакшн read.orbitatomlab.com без DEV_QA, Capacitor та webdriver', () => {
      expect(isActivityPingAllowed({ isDevQa: false })).toBe(true);
      expect(isActivityPingAllowed({ isDevQa: true })).toBe(false);

      setTestUrl('http://localhost:8080/');
      expect(isActivityPingAllowed({ isDevQa: false })).toBe(false);

      setTestUrl('https://preview-1.lapo-misiya.pages.dev/');
      expect(isActivityPingAllowed({ isDevQa: false })).toBe(false);

      setTestUrl('https://read.orbitatomlab.com/');
      setNavigatorProp('webdriver', true);
      expect(isActivityPingAllowed({ isDevQa: false })).toBe(false);

      setNavigatorProp('webdriver', false);
      (window as unknown as HappyDomWindow).Capacitor = { isNativePlatform: () => true };
      expect(isActivityPingAllowed({ isDevQa: false })).toBe(false);

      delete (window as unknown as HappyDomWindow).Capacitor;
      setTestUrl('capacitor://localhost/');
      expect(isActivityPingAllowed({ isDevQa: false })).toBe(false);
    });

    it('визначає режим pwa / web через navigator.standalone та matchMedia', () => {
      expect(detectActivityMode()).toBe('web');

      setNavigatorProp('standalone', true);
      expect(detectActivityMode()).toBe('pwa');

      setNavigatorProp('standalone', false);
      Object.defineProperty(window, 'matchMedia', {
        configurable: true,
        writable: true,
        value: vi.fn((query: string) => ({
          matches: query.includes('standalone'),
        })),
      });
      expect(detectActivityMode()).toBe('pwa');

      Object.defineProperty(window, 'matchMedia', {
        configurable: true,
        writable: true,
        value: vi.fn(() => {
          throw new Error('unsupported');
        }),
      });
      expect(detectActivityMode()).toBe('web');
    });
  });

  describe('відправка, офлайн-буфер та тротлінг visibilitychange', () => {
    it('нічого не відправляє на localhost і через startActivityPing', () => {
      setTestUrl('http://localhost:8080/');
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);
      const fetchMock = vi.fn();
      globalThis.fetch = fetchMock as unknown as typeof fetch;

      const ctrl = startActivityPing('v6.5');
      expect(sendBeacon).not.toHaveBeenCalled();
      expect(fetchMock).not.toHaveBeenCalled();
      ctrl.dispose();
    });

    it('відправляє через sendBeacon на холодному старті й обнуляє pending лише при успіху', () => {
      writePendingOpens(3);
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);
      const fetchMock = vi.fn();
      globalThis.fetch = fetchMock as unknown as typeof fetch;

      const ctrl = createActivityPingController('v6.5', { nowFn: () => 1_000 });
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.5', count: 4, visitor: 'existing' })
      );
      expect(fetchMock).not.toHaveBeenCalled();
      expect(readPendingOpens()).toBe(0);
      ctrl.dispose();
    });

    it('переходить на fetch keepalive коли sendBeacon повертає false або кидає виняток', async () => {
      writePendingOpens(2);
      const sendBeacon = vi.fn(() => false);
      setNavigatorProp('sendBeacon', sendBeacon);
      const fetchMock = vi.fn(() => Promise.resolve({ ok: true, status: 204 } as Response));
      globalThis.fetch = fetchMock as unknown as typeof fetch;

      const ctrl = createActivityPingController('v6.5', { nowFn: () => 10_000 });
      await Promise.resolve();
      await Promise.resolve();

      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(fetchMock).toHaveBeenCalledWith(ACTIVITY_PING_ENDPOINT, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ mode: 'web', version: 'v6.5', count: 3, visitor: 'existing' }),
        keepalive: true,
      });
      expect(readPendingOpens()).toBe(0);
      ctrl.dispose();

      sessionStorage.clear();
      writePendingOpens(1);
      setNavigatorProp(
        'sendBeacon',
        vi.fn(() => {
          throw new Error('beacon blocked');
        })
      );
      const failFetch = vi.fn(() => Promise.reject(new Error('network down')));
      globalThis.fetch = failFetch as unknown as typeof fetch;

      const ctrl2 = createActivityPingController('v6.5', { nowFn: () => 20_000 });
      await Promise.resolve();
      await Promise.resolve();
      expect(readPendingOpens()).toBe(2);
      expect(console.error).not.toHaveBeenCalled();
      ctrl2.dispose();
    });

    it('зберігає pending при !res.ok, синхронному throw або відсутності fetch і sendBeacon', async () => {
      const fetchNotOk = vi.fn(() => Promise.resolve({ ok: false, status: 503 } as Response));
      globalThis.fetch = fetchNotOk as unknown as typeof fetch;

      const ctrl1 = createActivityPingController('v6.5', { nowFn: () => 1_000 });
      await Promise.resolve();
      await Promise.resolve();
      expect(readPendingOpens()).toBe(1);
      ctrl1.dispose();

      sessionStorage.clear();
      const fetchThrow = vi.fn(() => {
        throw new Error('sync throw');
      });
      globalThis.fetch = fetchThrow as unknown as typeof fetch;
      const ctrl2 = createActivityPingController('v6.5', { nowFn: () => 2_000 });
      expect(readPendingOpens()).toBe(2);
      ctrl2.dispose();

      sessionStorage.clear();
      globalThis.fetch = undefined as unknown as typeof fetch;
      const ctrl3 = createActivityPingController('v6.5', { nowFn: () => 3_000 });
      expect(readPendingOpens()).toBe(3);
      ctrl3.dispose();
      expect(console.error).not.toHaveBeenCalled();
    });

    it('в офлайні лише накопичує pending без виклику мережі та скидає його коли повертається онлайн', () => {
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);
      const fetchMock = vi.fn();
      globalThis.fetch = fetchMock as unknown as typeof fetch;

      let nowMs = 100_000;
      setNavigatorProp('onLine', false);
      const ctrl = createActivityPingController('v6.5', { nowFn: () => nowMs });

      expect(readPendingOpens()).toBe(1);
      expect(sendBeacon).not.toHaveBeenCalled();
      expect(fetchMock).not.toHaveBeenCalled();

      // Повернення через 5 хв — тротлінг не пропускає
      nowMs += 5 * 60 * 1000;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(readPendingOpens()).toBe(1);

      // Перехід у hidden не збільшує лічильник
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      setVisibilityState('hidden');
      document.dispatchEvent(new Event('visibilitychange'));
      expect(readPendingOpens()).toBe(1);

      // Повернення у visible через 30 хв в офлайні — накопичує pending = 2
      setVisibilityState('visible');
      document.dispatchEvent(new Event('visibilitychange'));
      expect(readPendingOpens()).toBe(2);
      expect(sendBeacon).not.toHaveBeenCalled();

      // Через ще 30 хв онлайн — відправляє count = 3 (збережений new/direct) та обнуляє pending
      setNavigatorProp('onLine', true);
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.5', count: 3, visitor: 'new', source: 'direct' })
      );
      expect(readPendingOpens()).toBe(0);

      // Наступне повернення через 30 хв — вже як existing без source
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(2);
      expect(sendBeacon).toHaveBeenLastCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.5', count: 1, visitor: 'existing' })
      );

      // Після dispose() події більше не обробляються
      ctrl.dispose();
      ctrl.dispose();
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(2);
    });
  });

  describe('диференціація new vs existing та класифікація джерела переходу', () => {
    it('визначає existing через paw_reading_seen_v1 або legacy-ключі без зміни прогресу', () => {
      expect(hasExistingVisitorMarker()).toBe(false);

      localStorage.setItem('paw_reading_progress_v3', '{"totalStars":12}');
      expect(hasExistingVisitorMarker()).toBe(true);

      localStorage.clear();
      markVisitorSeen();
      expect(localStorage.getItem(ACTIVITY_PING_SEEN_STORAGE_KEY)).toBe('1');
      expect(hasExistingVisitorMarker()).toBe(true);
    });

    it('поглинає помилки localStorage у hasExistingVisitorMarker та markVisitorSeen', () => {
      vi.spyOn(localStorage, 'getItem').mockImplementation(() => {
        throw new Error('denied');
      });
      vi.spyOn(localStorage, 'setItem').mockImplementation(() => {
        throw new Error('denied');
      });

      expect(hasExistingVisitorMarker()).toBe(false);
      expect(() => markVisitorSeen()).not.toThrow();
      expect(console.error).not.toHaveBeenCalled();
    });

    it('класифікує джерело за query-мітками, fbclid та document.referrer у 4 категорії', () => {
      expect(detectTrafficSource('?src=fb', '')).toBe('facebook');
      expect(detectTrafficSource('?src=facebook', '')).toBe('facebook');
      expect(detectTrafficSource('?utm_source=facebook_ads', '')).toBe('facebook');
      expect(detectTrafficSource('?src=fb-post', '')).toBe('facebook');
      expect(detectTrafficSource('?fbclid=IwAR_secret_token', '')).toBe('facebook');

      expect(detectTrafficSource('?src=yt', 'https://l.facebook.com/')).toBe('youtube');
      expect(detectTrafficSource('?src=youtube', '')).toBe('youtube');
      expect(detectTrafficSource('?utm_source=yt_shorts', '')).toBe('youtube');

      expect(detectTrafficSource('?src=direct', 'https://google.com/')).toBe('direct');
      expect(detectTrafficSource('?utm_source=telegram', '')).toBe('other');
      expect(detectTrafficSource('?src=blog', '')).toBe('other');

      expect(detectTrafficSource('', 'https://l.facebook.com/l.php?u=test')).toBe('facebook');
      expect(detectTrafficSource('', 'https://m.facebook.com/')).toBe('facebook');
      expect(detectTrafficSource('', 'https://fb.me/lapo')).toBe('facebook');
      expect(detectTrafficSource('', 'https://www.messenger.com/')).toBe('facebook');

      expect(detectTrafficSource('', 'https://www.youtube.com/watch?v=abc')).toBe('youtube');
      expect(detectTrafficSource('', 'https://m.youtube.com/')).toBe('youtube');
      expect(detectTrafficSource('', 'https://youtu.be/abc')).toBe('youtube');

      expect(detectTrafficSource('', 'https://www.google.com/search?q=bukvar')).toBe('other');
      expect(detectTrafficSource('', 'https://orbitatomlab.com/blog')).toBe('other');
      expect(detectTrafficSource('', 'https://t.me/channel')).toBe('other');

      expect(detectTrafficSource('', 'https://read.orbitatomlab.com/privacy', 'read.orbitatomlab.com')).toBe('direct');
      expect(detectTrafficSource('', '')).toBe('direct');
      expect(detectTrafficSource('', 'not-a-valid-url')).toBe('direct');
    });

    it('очищає лише атрибуційні параметри в URL і зберігає інші параметри та hash', () => {
      setTestUrl('https://read.orbitatomlab.com/?lang=uk&src=yt&fbclid=secret123&utm_source=youtube#valley');
      const replaceSpy = vi.spyOn(window.history, 'replaceState');

      stripAttributionQueryParams();
      expect(replaceSpy).toHaveBeenCalledTimes(1);
      expect(replaceSpy).toHaveBeenCalledWith(null, '', '/?lang=uk#valley');

      // Повторний виклик без атрибуційних параметрів не викликає replaceState
      replaceSpy.mockClear();
      stripAttributionQueryParams();
      expect(replaceSpy).not.toHaveBeenCalled();

      // Помилка replaceState безпечно поглинається
      setTestUrl('https://read.orbitatomlab.com/?src=fb');
      replaceSpy.mockImplementation(() => {
        throw new Error('history locked');
      });
      expect(() => stripAttributionQueryParams()).not.toThrow();
    });

    it('для нового користувача відправляє visitor=new + source, чистить URL і далі шле existing', () => {
      setTestUrl('https://read.orbitatomlab.com/?src=yt');
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);

      let nowMs = 5_000;
      const ctrl = createActivityPingController('v6.12', { nowFn: () => nowMs });

      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.12', count: 1, visitor: 'new', source: 'youtube' })
      );
      expect(window.location.search).toBe('');
      expect(localStorage.getItem(ACTIVITY_PING_SEEN_STORAGE_KEY)).toBe('1');

      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(2);
      expect(sendBeacon).toHaveBeenLastCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.12', count: 1, visitor: 'existing' })
      );
      ctrl.dispose();
    });

    it('визначає нового користувача з document.referrer (Facebook) та у режимі PWA', () => {
      setDocumentReferrer('https://l.facebook.com/');
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);

      const ctrl1 = createActivityPingController('v6.12', { nowFn: () => 1_000 });
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.12', count: 1, visitor: 'new', source: 'facebook' })
      );
      ctrl1.dispose();

      // Нова ізольована PWA-установка (чистий localStorage та sessionStorage, standalone=true, без реферера)
      localStorage.clear();
      sessionStorage.clear();
      setDocumentReferrer('');
      setNavigatorProp('standalone', true);
      sendBeacon.mockClear();

      const ctrl2 = createActivityPingController('v6.12', { nowFn: () => 2_000 });
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'pwa', version: 'v6.12', count: 1, visitor: 'new', source: 'direct' })
      );
      ctrl2.dispose();
    });

    it('для існуючого гравця з прогресом відправляє existing без source, але чистить ?fbclid', () => {
      localStorage.setItem('paw_reading_progress_v3', '{"totalStars":25}');
      setTestUrl('https://read.orbitatomlab.com/?fbclid=IwAR_test');
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);

      const ctrl = createActivityPingController('v6.12', { nowFn: () => 1_000 });
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.12', count: 1, visitor: 'existing' })
      );
      expect(window.location.search).toBe('');
      expect(localStorage.getItem('paw_reading_progress_v3')).toBe('{"totalStars":25}');
      ctrl.dispose();
    });

    it('зберігає new/source у памʼяті при невдалому fetch і очищає після успішного повтору', async () => {
      setTestUrl('https://read.orbitatomlab.com/?src=fb');
      const fetchMock = vi
        .fn()
        .mockResolvedValueOnce({ ok: false, status: 503 } as Response)
        .mockResolvedValueOnce({ ok: true, status: 204 } as Response);
      globalThis.fetch = fetchMock as unknown as typeof fetch;

      let nowMs = 10_000;
      const ctrl = createActivityPingController('v6.12', { nowFn: () => nowMs });
      await Promise.resolve();
      await Promise.resolve();

      expect(readPendingOpens()).toBe(1);
      expect(fetchMock).toHaveBeenNthCalledWith(1, ACTIVITY_PING_ENDPOINT, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ mode: 'web', version: 'v6.12', count: 1, visitor: 'new', source: 'facebook' }),
        keepalive: true,
      });

      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      await Promise.resolve();
      await Promise.resolve();

      expect(readPendingOpens()).toBe(0);
      expect(fetchMock).toHaveBeenNthCalledWith(2, ACTIVITY_PING_ENDPOINT, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ mode: 'web', version: 'v6.12', count: 2, visitor: 'new', source: 'facebook' }),
        keepalive: true,
      });
      ctrl.dispose();
    });
  });

  describe('захист від фонового prerender / hidden та page refresh (sessionStorage)', () => {
    it('перевіряє isDocumentActivelyVisible та безпечно працює із sessionStorage при помилках', () => {
      expect(isDocumentActivelyVisible()).toBe(true);

      setVisibilityState('hidden');
      expect(isDocumentActivelyVisible()).toBe(false);

      setVisibilityState('prerender');
      expect(isDocumentActivelyVisible()).toBe(false);

      setVisibilityState('visible');
      setDocumentPrerendering(true);
      expect(isDocumentActivelyVisible()).toBe(false);

      setDocumentPrerendering(false);
      expect(isDocumentActivelyVisible()).toBe(true);

      expect(hasSessionPingMarker()).toBe(false);
      markSessionPinged();
      expect(sessionStorage.getItem(ACTIVITY_PING_SESSION_STORAGE_KEY)).toBe('1');
      expect(hasSessionPingMarker()).toBe(true);

      vi.spyOn(sessionStorage, 'getItem').mockImplementation(() => {
        throw new Error('session denied');
      });
      vi.spyOn(sessionStorage, 'setItem').mockImplementation(() => {
        throw new Error('session quota');
      });
      expect(hasSessionPingMarker()).toBe(false);
      expect(() => markSessionPinged()).not.toThrow();
      expect(console.error).not.toHaveBeenCalled();
    });

    it('ігнорує фоновий prerender / hidden і відправляє 1 new-пінг лише коли вкладка стає видимою', () => {
      setTestUrl('https://read.orbitatomlab.com/?src=yt');
      setDocumentPrerendering(true);
      setVisibilityState('hidden');
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);

      const ctrl = createActivityPingController('v6.14', { nowFn: () => 5_000 });

      // Поки prerender/hidden — жодного пінгу, прапорців або очищення URL
      expect(sendBeacon).not.toHaveBeenCalled();
      expect(localStorage.getItem(ACTIVITY_PING_SEEN_STORAGE_KEY)).toBeNull();
      expect(sessionStorage.getItem(ACTIVITY_PING_SESSION_STORAGE_KEY)).toBeNull();
      expect(window.location.search).toBe('?src=yt');

      // Подія prerenderingchange поки ще hidden — все одно не шле
      setDocumentPrerendering(false);
      document.dispatchEvent(new Event('prerenderingchange'));
      expect(sendBeacon).not.toHaveBeenCalled();

      // Вкладка реально стала видимою -> відправляє рівно 1 new/youtube і ставить маркери
      setVisibilityState('visible');
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.14', count: 1, visitor: 'new', source: 'youtube' })
      );
      expect(window.location.search).toBe('');
      expect(localStorage.getItem(ACTIVITY_PING_SEEN_STORAGE_KEY)).toBe('1');
      expect(sessionStorage.getItem(ACTIVITY_PING_SESSION_STORAGE_KEY)).toBe('1');
      ctrl.dispose();
    });

    it('не дублює візити при page refresh (F5 / Cmd+R), але фіксує повернення через 30 хв і нову вкладку', () => {
      setTestUrl('https://read.orbitatomlab.com/?src=yt');
      const sendBeacon = vi.fn(() => true);
      setNavigatorProp('sendBeacon', sendBeacon);

      let nowMs = 10_000;
      const ctrl1 = createActivityPingController('v6.14', { nowFn: () => nowMs });
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.14', count: 1, visitor: 'new', source: 'youtube' })
      );
      ctrl1.dispose();

      // Симулюємо 2 перезавантаження сторінки (sessionStorage зберігається!)
      nowMs += 5_000;
      const ctrl2 = createActivityPingController('v6.14', { nowFn: () => nowMs });
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(readPendingOpens()).toBe(0);
      ctrl2.dispose();

      nowMs += 10_000;
      setTestUrl('https://read.orbitatomlab.com/?src=yt');
      const ctrl3 = createActivityPingController('v6.14', { nowFn: () => nowMs });
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(window.location.search).toBe('');

      // Коротке перемикання вкладки через 5 хв після refresh — тротлінг блокує
      nowMs += 5 * 60 * 1000;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(1);

      // Повернення у цю ж вкладку через 30 хв — фіксується як existing
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(2);
      expect(sendBeacon).toHaveBeenLastCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.14', count: 1, visitor: 'existing' })
      );
      ctrl3.dispose();

      // Закриття і відкриття нової вкладки (sessionStorage очищено) — новий existing візит
      sessionStorage.clear();
      nowMs += 2_000;
      const ctrl4 = createActivityPingController('v6.14', { nowFn: () => nowMs });
      expect(sendBeacon).toHaveBeenCalledTimes(3);
      expect(sendBeacon).toHaveBeenLastCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.14', count: 1, visitor: 'existing' })
      );
      ctrl4.dispose();
    });
  });
});
