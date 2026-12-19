/**
 * Локальне налаштування стилю головного екрана «Долина Пригод» (Рівень 1 — data/):
 * - Зберігає вибір оформлення (`classic` | `storybook`) під окремим необов’язковим ключем
 *   `paw_reading_valley_style_v1` (дефолт: `classic` — нуль змін для продакшн-користувачів).
 * - Підтримує швидкий preview-перемикач через query-параметр `?valley=storybook` / `?valley=classic`
 *   за допомогою легкого власного парсера (без `URLSearchParams`, 100% сумісно з WebKit `jsc`).
 * - Повністю ізольований від `paw_reading_progress_v3` та інших продакшн-ключів сховища.
 */

import { KeyValueStorageAdapter } from './ProgressManager';

export const VALLEY_STYLE_STORAGE_KEY = 'paw_reading_valley_style_v1';

export type ValleyStyleMode = 'classic' | 'storybook';

export function parseValleyStyleQuery(search: string): ValleyStyleMode | null {
  if (!search) return null;
  const trimmed = search.charAt(0) === '?' ? search.slice(1) : search;
  if (!trimmed) return null;
  const pairs = trimmed.split('&');
  for (let i = 0; i < pairs.length; i++) {
    const pair = pairs[i];
    if (!pair) continue;
    const eqIdx = pair.indexOf('=');
    const rawKey = eqIdx >= 0 ? pair.slice(0, eqIdx) : pair;
    const rawVal = eqIdx >= 0 ? pair.slice(eqIdx + 1) : '';
    let key = rawKey;
    let val = rawVal;
    try {
      key = decodeURIComponent(rawKey);
      val = decodeURIComponent(rawVal);
    } catch {
      // Використовуємо сирі значення при пошкодженому percent-encoding
    }
    if (key.toLowerCase() === 'valley') {
      const normalized = val.trim().toLowerCase();
      if (normalized === 'storybook') return 'storybook';
      if (normalized === 'classic') return 'classic';
    }
  }
  return null;
}

function readWindowLocationSearch(): string {
  try {
    if (typeof window !== 'undefined' && window.location && typeof window.location.search === 'string') {
      return window.location.search;
    }
  } catch {
    // Безпечний фолбек у середовищах без window.location
  }
  return '';
}

export class ValleyStylePreferences {
  private static instance: ValleyStylePreferences | null = null;
  private readonly storage: KeyValueStorageAdapter | null;
  private savedStyle: ValleyStyleMode = 'classic';
  private sessionQueryOverride: ValleyStyleMode | null = null;

  constructor(customStorage?: KeyValueStorageAdapter, customSearch?: string) {
    if (customStorage) {
      this.storage = customStorage;
    } else if (typeof localStorage !== 'undefined') {
      this.storage = localStorage;
    } else {
      this.storage = null;
    }
    const searchStr = typeof customSearch === 'string' ? customSearch : readWindowLocationSearch();
    this.sessionQueryOverride = parseValleyStyleQuery(searchStr);
    this.load();
  }

  static getInstance(): ValleyStylePreferences {
    if (!ValleyStylePreferences.instance) {
      ValleyStylePreferences.instance = new ValleyStylePreferences();
    }
    return ValleyStylePreferences.instance;
  }

  static resetInstanceForTesting(): void {
    ValleyStylePreferences.instance = null;
  }

  private load(): void {
    try {
      if (!this.storage) return;
      const raw = this.storage.getItem(VALLEY_STYLE_STORAGE_KEY);
      this.savedStyle = raw === 'storybook' ? 'storybook' : 'classic';
    } catch {
      this.savedStyle = 'classic';
    }
  }

  private save(): void {
    try {
      if (this.storage) {
        this.storage.setItem(VALLEY_STYLE_STORAGE_KEY, this.savedStyle);
      }
    } catch {
      // Ігноруємо обмеження Private Mode — вибір зберігається в RAM сесії
    }
  }

  getSavedStyle(): ValleyStyleMode {
    return this.savedStyle;
  }

  getQueryOverride(): ValleyStyleMode | null {
    return this.sessionQueryOverride;
  }

  getEffectiveStyle(): ValleyStyleMode {
    return this.sessionQueryOverride !== null ? this.sessionQueryOverride : this.savedStyle;
  }

  isStorybook(): boolean {
    return this.getEffectiveStyle() === 'storybook';
  }

  setStyle(mode: ValleyStyleMode): void {
    this.savedStyle = mode === 'storybook' ? 'storybook' : 'classic';
    this.sessionQueryOverride = null;
    this.save();
  }
}
