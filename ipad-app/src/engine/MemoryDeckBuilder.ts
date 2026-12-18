/**
 * Генератор колоди карток для гри «Пам’ять: Слово ↔ Картинка» (Рівень 2 — engine/):
 * - Анти-плутаний фільтр: виключає мінімальні пари (`levenshteinDistance <= 1`, усі 9 пар у словнику)
 *   та 4 синонімічні родини образів (`{КІТ, КИЦЯ, КОТИК}`, `{ПЕС, ПЕСИК}`, `{КАЧКА, ГУСКА}`, `{БИЧОК, КОРОВА}`)
 * - Поважає активні раунди (`ProgressManager.isRoundEnabled`) та підтримує власне ім’я дитини (`ChildProfileStore`)
 * - Пріоритезує свіжі слова поза `recentWords`, але завжди має безпечний фолбек для вузьких пулів
 */

import { ChildProfileStore } from '../data/ChildProfileStore';
import { LevelRepository, WordTask } from '../data/LevelRepository';
import { ProgressManager } from '../data/ProgressManager';

export type MemoryCardKind = 'word' | 'image';
export type MemoryPairCount = 3 | 4;

export interface MemoryCardBlueprint {
  readonly cardId: string;
  readonly pairId: string;
  readonly kind: MemoryCardKind;
  readonly task: WordTask;
}

const IMAGE_SYNONYM_FAMILIES: ReadonlyArray<ReadonlySet<string>> = [
  new Set(['КІТ', 'КИЦЯ', 'КОТИК']),
  new Set(['ПЕС', 'ПЕСИК']),
  new Set(['КАЧКА', 'ГУСКА']),
  new Set(['БИЧОК', 'КОРОВА']),
];

export function levenshteinDistance(a: string, b: string): number {
  if (a === b) return 0;
  const arrA = Array.from(a);
  const arrB = Array.from(b);
  const m = arrA.length;
  const n = arrB.length;
  if (m === 0) return n;
  if (n === 0) return m;

  let prev = new Array<number>(n + 1);
  let curr = new Array<number>(n + 1);
  for (let j = 0; j <= n; j++) prev[j] = j;

  for (let i = 1; i <= m; i++) {
    curr[0] = i;
    for (let j = 1; j <= n; j++) {
      const cost = arrA[i - 1] === arrB[j - 1] ? 0 : 1;
      curr[j] = Math.min(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost);
    }
    const tmp = prev;
    prev = curr;
    curr = tmp;
  }
  return prev[n];
}

export function areSameImageFamily(wordA: string, wordB: string): boolean {
  if (wordA === wordB) return true;
  for (const family of IMAGE_SYNONYM_FAMILIES) {
    if (family.has(wordA) && family.has(wordB)) {
      return true;
    }
  }
  return false;
}

export function areConfusableWords(wordA: string, wordB: string): boolean {
  if (wordA === wordB) return true;
  if (areSameImageFamily(wordA, wordB)) return true;
  return levenshteinDistance(wordA, wordB) <= 1;
}

export function shuffleWithRng<T>(items: readonly T[], rng: () => number = Math.random): T[] {
  const arr = items.slice();
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    const tmp = arr[i];
    arr[i] = arr[j];
    arr[j] = tmp;
  }
  return arr;
}

export function collectActiveWordPool(
  progressManager: Pick<ProgressManager, 'isRoundEnabled'>,
  childProfileStore?: Pick<ChildProfileStore, 'getEffectiveWordsForRound' | 'getEffectiveAllWordTasks'>,
  themeId?: string
): WordTask[] {
  const maxRound = LevelRepository.getRoundCount();
  const pool: WordTask[] = [];
  const seenWords = new Set<string>();

  for (let r = 1; r <= maxRound; r++) {
    if (!progressManager.isRoundEnabled(r)) continue;
    const roundTasks = childProfileStore
      ? childProfileStore.getEffectiveWordsForRound(r)
      : LevelRepository.getWordsForRound(r);
    for (const task of roundTasks) {
      if (themeId && themeId !== 'all' && task.themeId !== themeId) continue;
      if (!seenWords.has(task.targetWord)) {
        seenWords.add(task.targetWord);
        pool.push(task);
      }
    }
  }

  if (pool.length > 0) return pool;

  const fallbackAll = childProfileStore
    ? childProfileStore.getEffectiveAllWordTasks()
    : LevelRepository.getAllWordTasks();
  return fallbackAll.slice();
}

export function selectMemoryPairWords(
  pool: readonly WordTask[],
  pairCount: MemoryPairCount,
  recentWords: readonly string[] = [],
  rng: () => number = Math.random
): WordTask[] {
  const uniquePool: WordTask[] = [];
  const seen = new Set<string>();
  for (const t of pool) {
    if (!seen.has(t.targetWord)) {
      seen.add(t.targetWord);
      uniquePool.push(t);
    }
  }

  const targetCount = Math.min(pairCount, uniquePool.length);
  if (targetCount === 0) return [];

  const recentSet = new Set<string>(recentWords);
  const fresh = shuffleWithRng(uniquePool.filter((t) => !recentSet.has(t.targetWord)), rng);
  const stale = shuffleWithRng(uniquePool.filter((t) => recentSet.has(t.targetWord)), rng);
  const ordered = [...fresh, ...stale];

  const chosen: WordTask[] = [];

  // Прохід 1: суворий анти-плутаний відбір (без мінімальних пар <= 1 та родин образів)
  for (const cand of ordered) {
    if (chosen.length >= targetCount) break;
    if (chosen.every((prev) => !areConfusableWords(prev.targetWord, cand.targetWord))) {
      chosen.push(cand);
    }
  }

  // Прохід 2 (фолбек для дуже вузького пулу): послаблюємо тільки відстань Левенштейна, тримаємо різні образи
  if (chosen.length < targetCount) {
    for (const cand of ordered) {
      if (chosen.length >= targetCount) break;
      if (chosen.some((p) => p.targetWord === cand.targetWord)) continue;
      if (chosen.every((prev) => !areSameImageFamily(prev.targetWord, cand.targetWord))) {
        chosen.push(cand);
      }
    }
  }

  // Прохід 3 (абсолютний фолбек): добираємо будь-які унікальні слова, щоб партія завжди стартувала
  if (chosen.length < targetCount) {
    for (const cand of ordered) {
      if (chosen.length >= targetCount) break;
      if (!chosen.some((p) => p.targetWord === cand.targetWord)) {
        chosen.push(cand);
      }
    }
  }

  return chosen;
}

export function buildMemoryDeck(
  selectedWords: readonly WordTask[],
  rng: () => number = Math.random
): MemoryCardBlueprint[] {
  const cards: MemoryCardBlueprint[] = [];
  for (let i = 0; i < selectedWords.length; i++) {
    const task = selectedWords[i];
    const pairId = task.targetWord;
    cards.push({ cardId: `w_${i}_${pairId}`, pairId, kind: 'word', task });
    cards.push({ cardId: `i_${i}_${pairId}`, pairId, kind: 'image', task });
  }
  return shuffleWithRng(cards, rng);
}
