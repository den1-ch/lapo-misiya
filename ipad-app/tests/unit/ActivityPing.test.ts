import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  ACTIVITY_PING_ENDPOINT,
  ACTIVITY_PING_MAX_COUNT,
  ACTIVITY_PING_STORAGE_KEY,
  ACTIVITY_PING_THROTTLE_MS,
  clampPendingOpens,
  createActivityPingController,
  detectActivityMode,
  isActivityPingAllowed,
  readPendingOpens,
  startActivityPing,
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

function setVisibilityState(state: 'visible' | 'hidden'): void {
  Object.defineProperty(document, 'visibilityState', {
    configurable: true,
    get: () => state,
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
        JSON.stringify({ mode: 'web', version: 'v6.5', count: 4 })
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
        body: JSON.stringify({ mode: 'web', version: 'v6.5', count: 3 }),
        keepalive: true,
      });
      expect(readPendingOpens()).toBe(0);
      ctrl.dispose();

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

      const fetchThrow = vi.fn(() => {
        throw new Error('sync throw');
      });
      globalThis.fetch = fetchThrow as unknown as typeof fetch;
      const ctrl2 = createActivityPingController('v6.5', { nowFn: () => 2_000 });
      expect(readPendingOpens()).toBe(2);
      ctrl2.dispose();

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

      // Через ще 30 хв онлайн — відправляє count = 3 та обнуляє pending
      setNavigatorProp('onLine', true);
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(1);
      expect(sendBeacon).toHaveBeenCalledWith(
        ACTIVITY_PING_ENDPOINT,
        JSON.stringify({ mode: 'web', version: 'v6.5', count: 3 })
      );
      expect(readPendingOpens()).toBe(0);

      // Після dispose() події більше не обробляються
      ctrl.dispose();
      ctrl.dispose();
      nowMs += ACTIVITY_PING_THROTTLE_MS;
      document.dispatchEvent(new Event('visibilitychange'));
      expect(sendBeacon).toHaveBeenCalledTimes(1);
    });
  });
});
