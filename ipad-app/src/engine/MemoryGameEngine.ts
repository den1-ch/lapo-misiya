/**
 * Ігрове ядро «Пам’ять: Слово ↔ Картинка» (Рівень 2 — engine/):
 * - Чистий state-machine без DOM і таймерів: 6 (3 пари) або 8 (4 пари) карток
 * - Розумний трекінг `firstTry`: не заносить слово в `practiceItems` за перше розвідувальне відкриття,
 *   доки дитина хоча б раз не побачила обидві картки цієї пари
 * - Миттєве закриття попередньої незбіжної пари, якщо дитина торкається іншої закритої картки під час паузи
 * - Зберігає історію `recentWords` у RAM сесії для свіжості наступних партій
 */

import { WordTask } from '../data/LevelRepository';
import {
  buildMemoryDeck,
  MemoryCardBlueprint,
  MemoryCardKind,
  MemoryPairCount,
  selectMemoryPairWords,
} from './MemoryDeckBuilder';

export type MemoryCardState = 'closed' | 'open' | 'matched';

export interface MemoryCardEntity {
  readonly index: number;
  readonly cardId: string;
  readonly pairId: string;
  readonly kind: MemoryCardKind;
  readonly task: WordTask;
  state: MemoryCardState;
}

export type MemoryFlipOutcome =
  | { type: 'ignored' }
  | { type: 'speak_only'; card: MemoryCardEntity }
  | { type: 'first_open'; card: MemoryCardEntity; autoClosedMismatch: [number, number] | null }
  | {
      type: 'match';
      first: MemoryCardEntity;
      second: MemoryCardEntity;
      task: WordTask;
      solvedCleanly: boolean;
      matchedPairs: number;
      totalPairs: number;
      roundComplete: boolean;
    }
  | {
      type: 'mismatch';
      first: MemoryCardEntity;
      second: MemoryCardEntity;
      penalizedWords: string[];
    };

const MAX_RECENT_WORDS = 10;

export class MemoryGameEngine {
  private pairCount: MemoryPairCount;
  private cards: MemoryCardEntity[] = [];
  private openIndices: number[] = [];
  private pendingMismatchIndices: [number, number] | null = null;
  private matchedPairs: number = 0;
  private roundNumber: number = 0;

  // Трекінг бачених карток для справедливого `solvedCleanly` у ProgressManager
  private seenWordCard: Set<string> = new Set();
  private seenImageCard: Set<string> = new Set();
  private hadInformedMistake: Set<string> = new Set();
  private recentWords: string[] = [];

  constructor(initialPairCount: MemoryPairCount = 3) {
    this.pairCount = initialPairCount;
  }

  getPairCount(): MemoryPairCount {
    return this.pairCount;
  }

  getCardCount(): number {
    return this.pairCount * 2;
  }

  setPairCount(count: MemoryPairCount): void {
    this.pairCount = count;
  }

  getRoundNumber(): number {
    return this.roundNumber;
  }

  getMatchedPairs(): number {
    return this.matchedPairs;
  }

  getTotalPairs(): number {
    return Math.floor(this.cards.length / 2);
  }

  isRoundComplete(): boolean {
    const total = this.getTotalPairs();
    return total > 0 && this.matchedPairs >= total;
  }

  getCards(): readonly MemoryCardEntity[] {
    return this.cards;
  }

  getRecentWords(): readonly string[] {
    return this.recentWords;
  }

  getPendingMismatchIndices(): [number, number] | null {
    return this.pendingMismatchIndices ? [this.pendingMismatchIndices[0], this.pendingMismatchIndices[1]] : null;
  }

  startRound(pool: readonly WordTask[], rng: () => number = Math.random): readonly MemoryCardEntity[] {
    const selected = selectMemoryPairWords(pool, this.pairCount, this.recentWords, rng);
    const blueprints: MemoryCardBlueprint[] = buildMemoryDeck(selected, rng);
    return this.loadCustomDeck(blueprints);
  }

  loadCustomDeck(blueprints: readonly MemoryCardBlueprint[]): readonly MemoryCardEntity[] {
    this.roundNumber += 1;
    this.cards = blueprints.map((bp, index) => ({
      index,
      cardId: bp.cardId,
      pairId: bp.pairId,
      kind: bp.kind,
      task: bp.task,
      state: 'closed',
    }));
    this.openIndices = [];
    this.pendingMismatchIndices = null;
    this.matchedPairs = 0;
    this.seenWordCard.clear();
    this.seenImageCard.clear();
    this.hadInformedMistake.clear();

    const uniqueWords = Array.from(new Set(blueprints.map((b) => b.pairId)));
    this.recentWords = [...uniqueWords, ...this.recentWords.filter((w) => !uniqueWords.includes(w))].slice(
      0,
      MAX_RECENT_WORDS
    );

    return this.cards;
  }

  clearPendingMismatch(): [number, number] | null {
    if (!this.pendingMismatchIndices) return null;
    const [i1, i2] = this.pendingMismatchIndices;
    if (this.cards[i1] && this.cards[i1].state === 'open') {
      this.cards[i1].state = 'closed';
    }
    if (this.cards[i2] && this.cards[i2].state === 'open') {
      this.cards[i2].state = 'closed';
    }
    this.pendingMismatchIndices = null;
    this.openIndices = [];
    return [i1, i2];
  }

  tapCard(index: number): MemoryFlipOutcome {
    const card = this.cards[index];
    if (!card) return { type: 'ignored' };

    // Повторний тап по вже знайденій картці тихо озвучує слово
    if (card.state === 'matched') {
      return { type: 'speak_only', card };
    }

    // Якщо є незакрита незбіжна пара:
    // • тап по будь-якій з цих 2 карток ігнорується (вони ще чекають закриття)
    // • тап по ІНШІЙ закритій картці миттєво закриває незбіг і відкриває нову картку без «залипання»!
    let autoClosedMismatch: [number, number] | null = null;
    if (this.pendingMismatchIndices) {
      const [m1, m2] = this.pendingMismatchIndices;
      if (index === m1 || index === m2) {
        return { type: 'ignored' };
      }
      autoClosedMismatch = this.clearPendingMismatch();
    }

    // Повторний тап по єдиній відкритій картці зі словом озвучує її як підказку
    if (card.state === 'open') {
      if (card.kind === 'word') {
        return { type: 'speak_only', card };
      }
      return { type: 'ignored' };
    }

    // Відкриваємо закриту картку
    card.state = 'open';
    this.openIndices.push(index);

    if (this.openIndices.length === 1) {
      this.markSeen(card);
      return { type: 'first_open', card, autoClosedMismatch };
    }

    const firstIdx = this.openIndices[0];
    const secondIdx = this.openIndices[1];
    const first = this.cards[firstIdx];
    const second = this.cards[secondIdx];

    if (first.pairId === second.pairId && first.kind !== second.kind) {
      first.state = 'matched';
      second.state = 'matched';
      this.openIndices = [];
      this.matchedPairs += 1;
      this.markSeen(second);
      const solvedCleanly = !this.hadInformedMistake.has(first.pairId);
      return {
        type: 'match',
        first,
        second,
        task: first.task,
        solvedCleanly,
        matchedPairs: this.matchedPairs,
        totalPairs: this.getTotalPairs(),
        roundComplete: this.isRoundComplete(),
      };
    }

    // Незбіг: фіксуємо «усвідомлену» помилку ТІЛЬКИ якщо дитина вже бачила ОБИДВІ картки відповідної пари
    const penalizedWords: string[] = [];
    if (this.hasSeenBothCards(first.pairId)) {
      this.hadInformedMistake.add(first.pairId);
      penalizedWords.push(first.pairId);
    }
    this.markSeen(second);
    this.pendingMismatchIndices = [firstIdx, secondIdx];

    return {
      type: 'mismatch',
      first,
      second,
      penalizedWords,
    };
  }

  private markSeen(card: MemoryCardEntity): void {
    if (card.kind === 'word') {
      this.seenWordCard.add(card.pairId);
    } else {
      this.seenImageCard.add(card.pairId);
    }
  }

  private hasSeenBothCards(pairId: string): boolean {
    return this.seenWordCard.has(pairId) && this.seenImageCard.has(pairId);
  }
}
