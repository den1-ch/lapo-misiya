/**
 * Зберігає зірочки, відкриті наклейки в «Альбомі друзів», статистику успішності для батьків
 * та налаштування активних раундів (1..4) у локальному сховищі iPadOS Safari / Capacitor.
 */

export interface PersistedProgress {
  totalStars: number;
  unlockedWords: string[];
  masteredItems: string[];
  practiceItems: string[];
  roundsEnabled: Record<number, boolean>;
}

const STORAGE_KEY = 'paw_reading_progress_v3';

function createDefaultProgress(): PersistedProgress {
  return {
    totalStars: 0,
    unlockedWords: [],
    masteredItems: [],
    practiceItems: [],
    roundsEnabled: { 1: true, 2: true, 3: true, 4: true },
  };
}

export class ProgressManager {
  private static instance: ProgressManager | null = null;
  private state: PersistedProgress = createDefaultProgress();

  constructor() {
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
      if (typeof localStorage === 'undefined') return;
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object') {
        this.state = {
          totalStars: Number(parsed.totalStars) || 0,
          unlockedWords: Array.isArray(parsed.unlockedWords) ? parsed.unlockedWords : [],
          masteredItems: Array.isArray(parsed.masteredItems) ? parsed.masteredItems : [],
          practiceItems: Array.isArray(parsed.practiceItems) ? parsed.practiceItems : [],
          roundsEnabled: {
            1: parsed.roundsEnabled?.[1] !== false,
            2: parsed.roundsEnabled?.[2] !== false,
            3: parsed.roundsEnabled?.[3] !== false,
            4: parsed.roundsEnabled?.[4] !== false,
          },
        };
      }
    } catch {
      this.state = createDefaultProgress();
    }
  }

  private save(): void {
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(this.state));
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

  // ==================== Альбом наклейок (Sticker Book) ====================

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

  // ==================== Статистика для батьків ====================

  recordAttemptResult(itemText: string, solvedFirstTry: boolean): void {
    const masteredSet = new Set<string>(this.state.masteredItems);
    const practiceSet = new Set<string>(this.state.practiceItems);

    if (solvedFirstTry) {
      masteredSet.add(itemText);
      practiceSet.delete(itemText);
    } else if (!masteredSet.has(itemText)) {
      practiceSet.add(itemText);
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

  // ==================== Активні раунди (1..4) ====================

  isRoundEnabled(roundNumber: number): boolean {
    return this.state.roundsEnabled[roundNumber] !== false;
  }

  setRoundEnabled(roundNumber: number, enabled: boolean): boolean {
    if (!enabled) {
      let activeOthers = 0;
      for (let r = 1; r <= 4; r++) {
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
    for (let r = 1; r <= 4; r++) {
      if (this.isRoundEnabled(r)) return r;
    }
    return 1;
  }

  resetAllProgress(): void {
    this.state = createDefaultProgress();
    this.save();
  }
}
