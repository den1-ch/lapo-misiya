/**
 * Анонімний 1st-party лічильник відкриттів Web / PWA (Рівень 2 — `engine/`):
 * - Активний ВИКЛЮЧНО на продакшн-домені `read.orbitatomlab.com` (не Capacitor, не DEV_QA, не webdriver).
 * - Відправляє лише `{ mode, version, count }` на same-origin `POST /api/ping` без cookies, ID чи прогресу.
 * - Офлайн-буфер у `localStorage` (`paw_reading_pending_opens_v1`): одне ціле число `0..100`.
 * - Тротлінг `visibilitychange` (`visible`): 30 хвилин у пам'яті вкладки.
 */

import { DEV_QA } from '../ports/buildFlags';

export const ACTIVITY_PING_ENDPOINT = '/api/ping';
export const ACTIVITY_PING_ALLOWED_HOST = 'read.orbitatomlab.com';
export const ACTIVITY_PING_STORAGE_KEY = 'paw_reading_pending_opens_v1';
export const ACTIVITY_PING_THROTTLE_MS = 30 * 60 * 1000;
export const ACTIVITY_PING_MAX_COUNT = 100;

export type ActivityPingMode = 'pwa' | 'web';

export interface ActivityPingOptions {
  isDevQa?: boolean;
  nowFn?: () => number;
}

export interface ActivityPingController {
  recordOpen(nowMs?: number): void;
  dispose(): void;
}

interface ActivityPingCapGlobal {
  isNativePlatform?: () => boolean;
}

interface ActivityPingNavGlobal {
  onLine?: boolean;
  webdriver?: boolean;
  standalone?: boolean;
  sendBeacon?: (url: string, data?: string) => boolean;
}

export function clampPendingOpens(rawValue: number): number {
  if (!Number.isFinite(rawValue)) return 0;
  return Math.min(ACTIVITY_PING_MAX_COUNT, Math.max(0, Math.trunc(rawValue)));
}

export function readPendingOpens(): number {
  if (typeof localStorage === 'undefined') return 0;
  try {
    const raw = localStorage.getItem(ACTIVITY_PING_STORAGE_KEY);
    if (!raw) return 0;
    const parsed = Number.parseInt(raw, 10);
    return clampPendingOpens(parsed);
  } catch {
    return 0;
  }
}

export function writePendingOpens(count: number): void {
  if (typeof localStorage === 'undefined') return;
  try {
    localStorage.setItem(ACTIVITY_PING_STORAGE_KEY, String(clampPendingOpens(count)));
  } catch {
    // Ігноруємо помилки квоти або недоступного localStorage
  }
}

function isNativeCapacitorRuntime(): boolean {
  if (typeof window === 'undefined') return false;
  const loc = window.location;
  if (loc && typeof loc.protocol === 'string') {
    const proto = loc.protocol.toLowerCase();
    if (proto === 'capacitor:' || proto === 'ionic:') {
      return true;
    }
  }
  const cap = (window as unknown as { Capacitor?: ActivityPingCapGlobal }).Capacitor;
  return Boolean(cap && typeof cap.isNativePlatform === 'function' && cap.isNativePlatform());
}

export function isActivityPingAllowed(options?: ActivityPingOptions): boolean {
  const isDevQa = options && typeof options.isDevQa === 'boolean' ? options.isDevQa : DEV_QA;
  if (isDevQa) return false;
  if (typeof window === 'undefined' || typeof document === 'undefined' || typeof navigator === 'undefined') {
    return false;
  }
  if (isNativeCapacitorRuntime()) return false;

  const nav = navigator as unknown as ActivityPingNavGlobal;
  if (nav.webdriver === true) return false;

  const hostname = window.location && typeof window.location.hostname === 'string'
    ? window.location.hostname.trim().toLowerCase()
    : '';
  return hostname === ACTIVITY_PING_ALLOWED_HOST;
}

export function detectActivityMode(): ActivityPingMode {
  if (typeof navigator !== 'undefined') {
    const nav = navigator as unknown as ActivityPingNavGlobal;
    if (nav.standalone === true) return 'pwa';
  }
  if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
    try {
      if (
        window.matchMedia('(display-mode: standalone)').matches ||
        window.matchMedia('(display-mode: fullscreen)').matches ||
        window.matchMedia('(display-mode: minimal-ui)').matches
      ) {
        return 'pwa';
      }
    } catch {
      // Ігноруємо помилки matchMedia у старих WebKit
    }
  }
  return 'web';
}

function sendActivityPingPayload(payloadJson: string, countToFlush: number): void {
  const nav = typeof navigator !== 'undefined' ? (navigator as unknown as ActivityPingNavGlobal) : null;
  if (nav && typeof nav.sendBeacon === 'function') {
    try {
      if (nav.sendBeacon(ACTIVITY_PING_ENDPOINT, payloadJson) === true) {
        writePendingOpens(0);
        return;
      }
    } catch {
      // Переходимо до фолбеку через fetch
    }
  }

  if (typeof fetch !== 'function') {
    writePendingOpens(countToFlush);
    return;
  }

  try {
    const requestPromise = fetch(ACTIVITY_PING_ENDPOINT, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: payloadJson,
      keepalive: true,
    });
    if (requestPromise && typeof requestPromise.then === 'function') {
      requestPromise
        .then((res) => {
          if (res && res.ok) {
            writePendingOpens(0);
          } else {
            writePendingOpens(countToFlush);
          }
        })
        .catch(() => {
          writePendingOpens(countToFlush);
        });
    } else {
      writePendingOpens(countToFlush);
    }
  } catch {
    writePendingOpens(countToFlush);
  }
}

export function createActivityPingController(
  version: string,
  options?: ActivityPingOptions
): ActivityPingController {
  const nowFn = options && typeof options.nowFn === 'function' ? options.nowFn : () => Date.now();
  let lastOpenAtMs: number | null = null;
  let disposed = false;

  const recordOpen = (explicitNowMs?: number): void => {
    if (disposed || !isActivityPingAllowed(options)) return;
    const nowMs = typeof explicitNowMs === 'number' ? explicitNowMs : nowFn();
    if (lastOpenAtMs !== null && nowMs - lastOpenAtMs < ACTIVITY_PING_THROTTLE_MS) {
      return;
    }
    lastOpenAtMs = nowMs;

    const count = clampPendingOpens(1 + readPendingOpens());
    const nav = navigator as unknown as ActivityPingNavGlobal;
    if (nav.onLine === false) {
      writePendingOpens(count);
      return;
    }

    const body = JSON.stringify({
      mode: detectActivityMode(),
      version,
      count,
    });
    sendActivityPingPayload(body, count);
  };

  const onVisibilityChange = (): void => {
    if (disposed || typeof document === 'undefined') return;
    if (document.visibilityState === 'visible') {
      recordOpen();
    }
  };

  recordOpen();
  if (isActivityPingAllowed(options) && typeof document !== 'undefined' && typeof document.addEventListener === 'function') {
    document.addEventListener('visibilitychange', onVisibilityChange);
  }

  return {
    recordOpen,
    dispose(): void {
      if (disposed) return;
      disposed = true;
      if (typeof document !== 'undefined' && typeof document.removeEventListener === 'function') {
        document.removeEventListener('visibilitychange', onVisibilityChange);
      }
    },
  };
}

export function startActivityPing(version: string): ActivityPingController {
  return createActivityPingController(version);
}
