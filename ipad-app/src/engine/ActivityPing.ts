/**
 * Анонімний 1st-party лічильник відкриттів Web / PWA (Рівень 2 — `engine/`):
 * - Активний ВИКЛЮЧНО на продакшн-домені `read.orbitatomlab.com` (не Capacitor, не DEV_QA, не webdriver).
 * - Відправляє лише `{ mode, version, count, visitor, source? }` на same-origin `POST /api/ping`
 *   без cookies, ID, міток часу, сирих URL чи даних прогресу.
 * - Офлайн-буфер у `localStorage` (`paw_reading_pending_opens_v1`): одне ціле число `0..100`.
 * - Ознака попереднього запуску в `localStorage` (`paw_reading_seen_v1`): фіксований прапорець `'1'`.
 * - Дедуплікація перезавантажень сторінки в `sessionStorage` (`paw_reading_pinged_session_v1`): `'1'`.
 * - Ігнорує фонові `prerender` / `hidden` завантаження до реальної видимості вкладки.
 * - Тротлінг `visibilitychange` (`visible`): 30 хвилин у пам'яті вкладки.
 */

import { DEV_QA } from '../ports/buildFlags';
import {
  ACTIVITY_PING_SEEN_STORAGE_KEY,
  ACTIVITY_PING_SESSION_STORAGE_KEY,
  type ActivityTrafficSource,
  type ActivityVisitorType,
  detectTrafficSource,
  hasExistingVisitorMarker,
  hasSessionPingMarker,
  markSessionPinged,
  markVisitorSeen,
  stripAttributionQueryParams,
} from './ActivityAttribution';

export {
  ACTIVITY_PING_SEEN_STORAGE_KEY,
  ACTIVITY_PING_SESSION_STORAGE_KEY,
  type ActivityTrafficSource,
  type ActivityVisitorType,
  detectTrafficSource,
  hasExistingVisitorMarker,
  hasSessionPingMarker,
  markSessionPinged,
  markVisitorSeen,
  stripAttributionQueryParams,
};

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

interface ActivityPingDocumentGlobal {
  visibilityState?: string;
  prerendering?: boolean;
}

export function isDocumentActivelyVisible(): boolean {
  if (typeof document === 'undefined') return false;
  const doc = document as unknown as ActivityPingDocumentGlobal;
  if (doc.prerendering === true) return false;
  if (typeof doc.visibilityState === 'string' && doc.visibilityState !== 'visible') {
    return false;
  }
  return true;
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

function sendActivityPingPayload(
  payloadJson: string,
  countToFlush: number,
  onSuccess?: () => void
): void {
  const nav = typeof navigator !== 'undefined' ? (navigator as unknown as ActivityPingNavGlobal) : null;
  if (nav && typeof nav.sendBeacon === 'function') {
    try {
      if (nav.sendBeacon(ACTIVITY_PING_ENDPOINT, payloadJson) === true) {
        writePendingOpens(0);
        if (onSuccess) onSuccess();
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
            if (onSuccess) onSuccess();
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
  let pendingNewSource: ActivityTrafficSource | null = null;
  let attributionCaptured = false;

  const recordOpen = (explicitNowMs?: number): void => {
    if (disposed || !isActivityPingAllowed(options) || !isDocumentActivelyVisible()) return;
    const nowMs = typeof explicitNowMs === 'number' ? explicitNowMs : nowFn();
    if (lastOpenAtMs !== null && nowMs - lastOpenAtMs < ACTIVITY_PING_THROTTLE_MS) {
      return;
    }
    lastOpenAtMs = nowMs;

    if (!attributionCaptured) {
      attributionCaptured = true;
      if (!hasExistingVisitorMarker()) {
        pendingNewSource = detectTrafficSource();
      }
      stripAttributionQueryParams();
      markVisitorSeen();
      markSessionPinged();
    }

    const visitor: ActivityVisitorType = pendingNewSource !== null ? 'new' : 'existing';
    const sourceForPing = pendingNewSource;

    const count = clampPendingOpens(1 + readPendingOpens());
    const nav = navigator as unknown as ActivityPingNavGlobal;
    if (nav.onLine === false) {
      writePendingOpens(count);
      return;
    }

    const payload: {
      mode: ActivityPingMode;
      version: string;
      count: number;
      visitor: ActivityVisitorType;
      source?: ActivityTrafficSource;
    } = {
      mode: detectActivityMode(),
      version,
      count,
      visitor,
    };
    if (sourceForPing !== null) {
      payload.source = sourceForPing;
    }

    sendActivityPingPayload(JSON.stringify(payload), count, () => {
      if (sourceForPing !== null && pendingNewSource === sourceForPing) {
        pendingNewSource = null;
      }
    });
  };

  const onVisibilityChange = (): void => {
    if (disposed || !isDocumentActivelyVisible()) return;
    recordOpen();
  };

  if (isActivityPingAllowed(options)) {
    if (hasSessionPingMarker()) {
      // Перезавантаження сторінки (F5 / Cmd+R / SW reload) у вже зафіксованій вкладці:
      // не дублюємо візит, але активуємо 30-хв тротлінг для майбутніх повернень.
      attributionCaptured = true;
      lastOpenAtMs = nowFn();
      stripAttributionQueryParams();
    } else {
      recordOpen();
    }
    if (typeof document !== 'undefined' && typeof document.addEventListener === 'function') {
      document.addEventListener('visibilitychange', onVisibilityChange);
      document.addEventListener('prerenderingchange', onVisibilityChange);
    }
  }

  return {
    recordOpen,
    dispose(): void {
      if (disposed) return;
      disposed = true;
      if (typeof document !== 'undefined' && typeof document.removeEventListener === 'function') {
        document.removeEventListener('visibilitychange', onVisibilityChange);
        document.removeEventListener('prerenderingchange', onVisibilityChange);
      }
    },
  };
}

export function startActivityPing(version: string): ActivityPingController {
  return createActivityPingController(version);
}
