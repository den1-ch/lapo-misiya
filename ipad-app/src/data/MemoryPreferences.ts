/**
 * Локальне налаштування гри «Пам’ять: Слово ↔ Картинка» (Рівень 1 — data/):
 * - Зберігає опцію «Озвучувати одразу» (для дітей 3 років) під окремим ключем `paw_reading_memory_auto_speak_v1`
 * - Дефолт: `false` (режим «Спершу прочитай сам»: тиша при відкритті, озвучення за тапом на 🔊 та при збігу пари)
 * - Не змінює й не зачіпає існуючий контракт `paw_reading_progress_v3`
 */

import { KeyValueStorageAdapter } from './ProgressManager';

export const MEMORY_AUTO_SPEAK_STORAGE_KEY = 'paw_reading_memory_auto_speak_v1';

export class MemoryPreferences {
  private static instance: MemoryPreferences | null = null;
  private readonly storage: KeyValueStorageAdapter | null;
  private autoSpeakOnReveal: boolean = false;

  constructor(customStorage?: KeyValueStorageAdapter) {
    if (customStorage) {
      this.storage = customStorage;
    } else if (typeof localStorage !== 'undefined') {
      this.storage = localStorage;
    } else {
      this.storage = null;
    }
    this.load();
  }

  static getInstance(): MemoryPreferences {
    if (!MemoryPreferences.instance) {
      MemoryPreferences.instance = new MemoryPreferences();
    }
    return MemoryPreferences.instance;
  }

  static resetInstanceForTesting(): void {
    MemoryPreferences.instance = null;
  }

  private load(): void {
    try {
      if (!this.storage) return;
      this.autoSpeakOnReveal = this.storage.getItem(MEMORY_AUTO_SPEAK_STORAGE_KEY) === '1';
    } catch {
      this.autoSpeakOnReveal = false;
    }
  }

  private save(): void {
    try {
      if (this.storage) {
        this.storage.setItem(MEMORY_AUTO_SPEAK_STORAGE_KEY, this.autoSpeakOnReveal ? '1' : '0');
      }
    } catch {
      // Ігноруємо обмеження Private Mode — налаштування лишається в RAM сесії
    }
  }

  isAutoSpeakOnReveal(): boolean {
    return this.autoSpeakOnReveal;
  }

  setAutoSpeakOnReveal(enabled: boolean): void {
    this.autoSpeakOnReveal = Boolean(enabled);
    this.save();
  }
}
