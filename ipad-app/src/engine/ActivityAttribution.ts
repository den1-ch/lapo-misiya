/**
 * Анонімна локальна класифікація статусу відвідувача (`new` | `existing`)
 * та джерела першого переходу (`facebook` | `youtube` | `other` | `direct`).
 *
 * Рівень 2 (`engine/`):
 * - Без ID, cookies, міток часу чи передачі сирих URL/токенів (`fbclid`, `utm_*`) на сервер.
 * - Використовує лише булевий прапорець `paw_reading_seen_v1 = '1'` і перевірку наявності
 *   існуючих локальних ключів `paw_reading_*` (read-only) для зворотної сумісності.
 */

export const ACTIVITY_PING_SEEN_STORAGE_KEY = 'paw_reading_seen_v1';
export const ACTIVITY_PING_SESSION_STORAGE_KEY = 'paw_reading_pinged_session_v1';

export type ActivityVisitorType = 'new' | 'existing';
export type ActivityTrafficSource = 'facebook' | 'youtube' | 'other' | 'direct';

const EXISTING_VISITOR_LEGACY_KEYS: readonly string[] = [
  'paw_reading_pending_opens_v1',
  'paw_reading_progress_v3',
  'paw_reading_family_photos_v1',
  'paw_reading_muted_v1',
  'paw_reading_home_music_v1',
  'paw_reading_child_profile_v1',
  'paw_reading_valley_style_v1',
  'paw_reading_memory_auto_speak_v1',
];

const ATTRIBUTION_QUERY_PARAMS: readonly string[] = [
  'src',
  'fbclid',
  'utm_source',
  'utm_medium',
  'utm_campaign',
  'utm_content',
  'utm_term',
];

const FACEBOOK_DOMAINS: readonly string[] = [
  'facebook.com',
  'fb.com',
  'fb.me',
  'messenger.com',
  'm.me',
];

const YOUTUBE_DOMAINS: readonly string[] = [
  'youtube.com',
  'youtu.be',
  'youtube-nocookie.com',
];

export function hasExistingVisitorMarker(): boolean {
  if (typeof localStorage === 'undefined') return false;
  try {
    if (localStorage.getItem(ACTIVITY_PING_SEEN_STORAGE_KEY) !== null) {
      return true;
    }
    for (const key of EXISTING_VISITOR_LEGACY_KEYS) {
      if (localStorage.getItem(key) !== null) {
        return true;
      }
    }
    return false;
  } catch {
    return false;
  }
}

export function markVisitorSeen(): void {
  if (typeof localStorage === 'undefined') return;
  try {
    localStorage.setItem(ACTIVITY_PING_SEEN_STORAGE_KEY, '1');
  } catch {
    // Ігноруємо помилки квоти або приватного режиму
  }
}

export function hasSessionPingMarker(): boolean {
  if (typeof sessionStorage === 'undefined') return false;
  try {
    return sessionStorage.getItem(ACTIVITY_PING_SESSION_STORAGE_KEY) === '1';
  } catch {
    return false;
  }
}

export function markSessionPinged(): void {
  if (typeof sessionStorage === 'undefined') return;
  try {
    sessionStorage.setItem(ACTIVITY_PING_SESSION_STORAGE_KEY, '1');
  } catch {
    // Ігноруємо помилки квоти або приватного режиму
  }
}

function hostMatchesAny(host: string, domains: readonly string[]): boolean {
  for (const domain of domains) {
    if (host === domain || host.endsWith('.' + domain)) {
      return true;
    }
  }
  return false;
}

function classifySourceTag(rawTag: string): ActivityTrafficSource {
  const tag = rawTag.trim().toLowerCase();
  if (
    tag === 'fb' ||
    tag === 'facebook' ||
    tag.startsWith('facebook') ||
    tag.startsWith('fb_') ||
    tag.startsWith('fb-')
  ) {
    return 'facebook';
  }
  if (
    tag === 'yt' ||
    tag === 'youtube' ||
    tag.startsWith('youtube') ||
    tag.startsWith('yt_') ||
    tag.startsWith('yt-')
  ) {
    return 'youtube';
  }
  if (tag === 'direct') {
    return 'direct';
  }
  return 'other';
}

export function detectTrafficSource(
  rawSearch?: string,
  rawReferrer?: string,
  rawCurrentHost?: string
): ActivityTrafficSource {
  const search =
    typeof rawSearch === 'string'
      ? rawSearch
      : typeof window !== 'undefined' && window.location
        ? window.location.search || ''
        : '';

  if (search) {
    try {
      const params = new URLSearchParams(search);
      const explicitTag = (params.get('src') || params.get('utm_source') || '').trim();
      if (explicitTag) {
        return classifySourceTag(explicitTag);
      }
      if (params.has('fbclid')) {
        return 'facebook';
      }
    } catch {
      // Ігноруємо некоректний query string
    }
  }

  const referrer =
    typeof rawReferrer === 'string'
      ? rawReferrer
      : typeof document !== 'undefined'
        ? document.referrer || ''
        : '';

  if (referrer) {
    try {
      const refHost = new URL(referrer).hostname.trim().toLowerCase().replace(/\.$/, '');
      const currentHost = (
        typeof rawCurrentHost === 'string'
          ? rawCurrentHost
          : typeof window !== 'undefined' && window.location
            ? window.location.hostname || ''
            : 'read.orbitatomlab.com'
      )
        .trim()
        .toLowerCase()
        .replace(/\.$/, '');

      if (refHost && refHost !== currentHost) {
        if (hostMatchesAny(refHost, FACEBOOK_DOMAINS)) {
          return 'facebook';
        }
        if (hostMatchesAny(refHost, YOUTUBE_DOMAINS)) {
          return 'youtube';
        }
        return 'other';
      }
    } catch {
      // Ігноруємо некоректний URL реферера
    }
  }

  return 'direct';
}

export function stripAttributionQueryParams(): void {
  if (typeof window === 'undefined' || !window.location || !window.history) return;
  if (typeof window.history.replaceState !== 'function') return;
  const search = window.location.search;
  if (!search) return;

  try {
    const params = new URLSearchParams(search);
    let changed = false;
    for (const key of ATTRIBUTION_QUERY_PARAMS) {
      if (params.has(key)) {
        params.delete(key);
        changed = true;
      }
    }
    if (!changed) return;

    const nextQuery = params.toString();
    const nextUrl =
      (window.location.pathname || '/') +
      (nextQuery ? `?${nextQuery}` : '') +
      (window.location.hash || '');
    window.history.replaceState(null, '', nextUrl);
  } catch {
    // Ігноруємо обмеження history.replaceState
  }
}
