/**
 * Уніфікований менеджер прогресу (100% паритет iPadOS TypeScript ↔ Android Java):
 * - зірочки та перевірка BubbleParty (кожні 5 зірочок)
 * - серії безпомилкових відповідей (Streaks: салют кожні 3 поспіль, тихе скидання при помилці)
 * - відкриті наліпки в «Альбомі друзів» та прогрес за тематичними колекціями
 * - динамічні активні раунди (1..N) із захистом від вимкнення останнього активного раунду!
 */

import { LevelRepository } from './LevelRepository';

export interface KeyValueStorageAdapter {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
}

export interface PersistedProgress {
  totalStars: number;
  currentStreak: number;
  bestStreak: number;
  unlockedWords: string[];
  masteredItems: string[];
  practiceItems: string[];
  roundsEnabled: Record<number, boolean>;
}

const STORAGE_KEY = 'paw_reading_progress_v3';

function createDefaultRoundsMap(): Record<number, boolean> {
  const map: Record<number, boolean> = {};
  const count = LevelRepository.getRoundCount();
  for (let r = 1; r <= count; r++) {
    map[r] = true;
  }
  return map;
}

function createDefaultProgress(): PersistedProgress {
  return {
    totalStars: 0,
    currentStreak: 0,
    bestStreak: 0,
    unlockedWords: [],
    masteredItems: [],
    practiceItems: [],
    roundsEnabled: createDefaultRoundsMap(),
  };
}

export class ProgressManager {
  private static instance: ProgressManager | null = null;
  private readonly storage: KeyValueStorageAdapter | null;
  private state: PersistedProgress = createDefaultProgress();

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

  static getInstance(): ProgressManager {
    if (!ProgressManager.instance) {
      ProgressManager.instance = new ProgressManager();
    }
    return ProgressManager.instance;
  }

  private load(): void {
    try {
      if (!this.storage) return;
      const raw = this.storage.getItem(STORAGE_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object') {
        const roundsMap = createDefaultRoundsMap();
        const maxRound = LevelRepository.getRoundCount();
        for (let r = 1; r <= maxRound; r++) {
          roundsMap[r] = parsed.roundsEnabled?.[r] !== false;
        }
        this.state = {
          totalStars: Number(parsed.totalStars) || 0,
          currentStreak: Number(parsed.currentStreak) || 0,
          bestStreak: Number(parsed.bestStreak) || 0,
          unlockedWords: Array.isArray(parsed.unlockedWords) ? parsed.unlockedWords : [],
          masteredItems: Array.isArray(parsed.masteredItems) ? parsed.masteredItems : [],
          practiceItems: Array.isArray(parsed.practiceItems) ? parsed.practiceItems : [],
          roundsEnabled: roundsMap,
        };
      }
    } catch {
      this.state = createDefaultProgress();
    }
  }

  private save(): void {
    try {
      if (this.storage) {
        this.storage.setItem(STORAGE_KEY, JSON.stringify(this.state));
      }
    } catch {
      // Ігноруємо обмеження Private Mode — стан залишається в RAM на всю сесію
    }
  }

  getStars(): number {
    return this.state.totalStars;
  }

  addStar(): number {
    this.state.totalStars += 1;
    this.save();
    return this.state.totalStars;
  }

  isBubblePartyMilestone(stars: number): boolean {
    return stars > 0 && stars % 5 === 0;
  }

  // ==================== Серії успіхів (Success Streaks) ====================

  getCurrentStreak(): number {
    return this.state.currentStreak;
  }

  getBestStreak(): number {
    return this.state.bestStreak;
  }

  isStreakMilestone(): boolean {
    return this.state.currentStreak > 0 && this.state.currentStreak % 3 === 0;
  }

  // ==================== Альбом наклейок та Тематичні колекції ====================

  unlockWordSticker(word: string): void {
    if (!this.state.unlockedWords.includes(word)) {
      this.state.unlockedWords.push(word);
      this.save();
    }
  }

  isWordUnlocked(word: string): boolean {
    return this.state.unlockedWords.includes(word);
  }

  getUnlockedWordsCount(): number {
    return this.state.unlockedWords.length;
  }

  getUnlockedWordsCountForTheme(themeId: string): number {
    const themeWords = LevelRepository.getWordsForTheme(themeId);
    let count = 0;
    for (const t of themeWords) {
      if (this.state.unlockedWords.includes(t.targetWord)) count++;
    }
    return count;
  }

  isThemeCompleted(themeId: string): boolean {
    const themeWords = LevelRepository.getWordsForTheme(themeId);
    return themeWords.length > 0 && this.getUnlockedWordsCountForTheme(themeId) === themeWords.length;
  }

  // ==================== Статистика для батьків та Серія ====================

  recordAttemptResult(itemText: string, solvedFirstTry: boolean): void {
    const masteredSet = new Set<string>(this.state.masteredItems);
    const practiceSet = new Set<string>(this.state.practiceItems);

    if (solvedFirstTry) {
      masteredSet.add(itemText);
      practiceSet.delete(itemText);
      this.state.currentStreak += 1;
      if (this.state.currentStreak > this.state.bestStreak) {
        this.state.bestStreak = this.state.currentStreak;
      }
    } else {
      if (!masteredSet.has(itemText)) {
        practiceSet.add(itemText);
      }
      // Тихе скидання серії без штрафу за зірочками чи наліпками
      this.state.currentStreak = 0;
    }

    this.state.masteredItems = Array.from(masteredSet).sort((a, b) => a.localeCompare(b, 'uk'));
    this.state.practiceItems = Array.from(practiceSet).sort((a, b) => a.localeCompare(b, 'uk'));
    this.save();
  }

  getMasteredItems(): string[] {
    return this.state.masteredItems.slice();
  }

  getPracticeItems(): string[] {
    return this.state.practiceItems.slice();
  }

  // ==================== Активні раунди (1..N) ====================

  isRoundEnabled(roundNumber: number): boolean {
    return this.state.roundsEnabled[roundNumber] !== false;
  }

  setRoundEnabled(roundNumber: number, enabled: boolean): boolean {
    const maxRound = LevelRepository.getRoundCount();
    if (!enabled) {
      let activeOthers = 0;
      for (let r = 1; r <= maxRound; r++) {
        if (r !== roundNumber && this.isRoundEnabled(r)) {
          activeOthers++;
        }
      }
      if (activeOthers === 0) {
        return false; // Має залишатися активним хоча б один раунд
      }
    }
    this.state.roundsEnabled[roundNumber] = enabled;
    this.save();
    return true;
  }

  getFirstEnabledRound(): number {
    const maxRound = LevelRepository.getRoundCount();
    for (let r = 1; r <= maxRound; r++) {
      if (this.isRoundEnabled(r)) return r;
    }
    return 1;
  }

  resetAllProgress(): void {
    this.state = createDefaultProgress();
    this.save();
  }
}
