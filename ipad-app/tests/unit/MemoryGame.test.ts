import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { ChildProfileStore } from '../../src/data/ChildProfileStore';
import { LevelRepository, WordTask } from '../../src/data/LevelRepository';
import { MEMORY_AUTO_SPEAK_STORAGE_KEY, MemoryPreferences } from '../../src/data/MemoryPreferences';
import { ProgressManager } from '../../src/data/ProgressManager';
import {
  areConfusableWords,
  areSameImageFamily,
  buildMemoryDeck,
  collectActiveWordPool,
  levenshteinDistance,
  selectMemoryPairWords,
} from '../../src/engine/MemoryDeckBuilder';
import { MemoryGameEngine } from '../../src/engine/MemoryGameEngine';

function createDeterministicRng(seed: number = 12345): () => number {
  let state = seed >>> 0;
  return () => {
    state = (1664525 * state + 1013904223) >>> 0;
    return state / 0x100000000;
  };
}

function makeTask(word: string, roundNumber: number = 1, themeId: string = 'animals'): WordTask {
  return {
    roundNumber,
    targetWord: word,
    distractorLetter: 'О',
    imageSvg: `assets/svg/img_${word.toLowerCase()}.svg`,
    wordAudioId: `word_${word.toLowerCase()}`,
    themeId,
    revivalAnim: 'BOUNCE_JOY',
  };
}

describe('MemoryPreferences (Рівень 1)', () => {
  beforeEach(() => {
    localStorage.clear();
    MemoryPreferences.resetInstanceForTesting();
  });

  afterEach(() => {
    MemoryPreferences.resetInstanceForTesting();
  });

  it('має дефолт false і зберігає опцію «Озвучувати одразу» у власному ключі', () => {
    const prefs = MemoryPreferences.getInstance();
    expect(prefs.isAutoSpeakOnReveal()).toBe(false);

    prefs.setAutoSpeakOnReveal(true);
    expect(prefs.isAutoSpeakOnReveal()).toBe(true);
    expect(localStorage.getItem(MEMORY_AUTO_SPEAK_STORAGE_KEY)).toBe('1');

    MemoryPreferences.resetInstanceForTesting();
    expect(MemoryPreferences.getInstance().isAutoSpeakOnReveal()).toBe(true);

    MemoryPreferences.getInstance().setAutoSpeakOnReveal(false);
    expect(localStorage.getItem(MEMORY_AUTO_SPEAK_STORAGE_KEY)).toBe('0');
  });

  it('коректно працює з пошкодженим або недоступним storage (Private Mode)', () => {
    const throwingStorage = {
      getItem: () => {
        throw new Error('denied');
      },
      setItem: () => {
        throw new Error('quota');
      },
    };
    const prefs = new MemoryPreferences(throwingStorage);
    expect(prefs.isAutoSpeakOnReveal()).toBe(false);
    expect(() => prefs.setAutoSpeakOnReveal(true)).not.toThrow();
    expect(prefs.isAutoSpeakOnReveal()).toBe(true);
  });
});

describe('MemoryDeckBuilder (Рівень 2 — анти-плутаний фільтр і пул слів)', () => {
  it('обчислює відстань Левенштейна й виявляє всі 9 реальних мінімальних пар та 4 родини образів', () => {
    expect(levenshteinDistance('КІТ', 'КІТ')).toBe(0);
    expect(levenshteinDistance('', 'МАК')).toBe(3);
    expect(levenshteinDistance('МАК', '')).toBe(3);

    const minimalPairs: Array<[string, string]> = [
      ['КІТ', 'КИТ'],
      ['ЛИС', 'ЛІС'],
      ['ЛАПА', 'ЛАМА'],
      ['МАШИНА', 'МАЛИНА'],
      ['ЛІД', 'ЛІС'],
      ['РАК', 'МАК'],
      ['ЛІС', 'НІС'],
      ['МАМА', 'ЛАМА'],
      ['БАБА', 'ЖАБА'],
    ];
    for (const [a, b] of minimalPairs) {
      expect(levenshteinDistance(a, b)).toBe(1);
      expect(areConfusableWords(a, b)).toBe(true);
    }

    const imageFamilies: Array<[string, string]> = [
      ['КІТ', 'КОТИК'],
      ['КІТ', 'КИЦЯ'],
      ['КИЦЯ', 'КОТИК'],
      ['ПЕС', 'ПЕСИК'],
      ['КАЧКА', 'ГУСКА'],
      ['БИЧОК', 'КОРОВА'],
    ];
    for (const [a, b] of imageFamilies) {
      expect(areSameImageFamily(a, b)).toBe(true);
      expect(areConfusableWords(a, b)).toBe(true);
    }

    expect(areConfusableWords('КІТ', 'МАМА')).toBe(false);
    expect(areConfusableWords('СОВА', 'БАНАН')).toBe(false);
  });

  it('ніколи не поєднує плутані слова у партії при достатньому пулі (100 ітерацій)', () => {
    const allWords = LevelRepository.getAllWordTasks();
    const rng = createDeterministicRng(777);

    for (let iter = 0; iter < 100; iter++) {
      const picked = selectMemoryPairWords(allWords, 4, [], rng);
      expect(picked).toHaveLength(4);
      for (let i = 0; i < picked.length; i++) {
        for (let j = i + 1; j < picked.length; j++) {
          expect(areConfusableWords(picked[i].targetWord, picked[j].targetWord)).toBe(false);
        }
      }
    }
  });

  it('пріоритезує свіжі слова поза recentWords та має безпечні фолбеки для вузьких пулів', () => {
    const rng = createDeterministicRng(99);
    const pool = [makeTask('КІТ'), makeTask('СОВА'), makeTask('МОРЕ'), makeTask('БАНАН'), makeTask('ДУБ')];
    const picked = selectMemoryPairWords(pool, 3, ['КІТ', 'СОВА'], rng);
    const words = picked.map((t) => t.targetWord).sort();
    expect(words).toEqual(['БАНАН', 'ДУБ', 'МОРЕ']);

    // Прохід 2 (фолбек): усі пари близькі за Левенштейном, але різні образи
    const closePool = [makeTask('РАК'), makeTask('МАК'), makeTask('ЛАК')];
    expect(selectMemoryPairWords(closePool, 3, [], rng)).toHaveLength(3);

    // Прохід 3 (абсолютний фолбек): одна синонімічна родина образів
    const sameFamilyPool = [makeTask('КІТ'), makeTask('КИЦЯ'), makeTask('КОТИК')];
    expect(selectMemoryPairWords(sameFamilyPool, 3, [], rng)).toHaveLength(3);

    // Порожній пул і дублікати
    expect(selectMemoryPairWords([], 3, [], rng)).toEqual([]);
    expect(selectMemoryPairWords([makeTask('КІТ'), makeTask('КІТ')], 3, [], rng)).toHaveLength(1);
  });

  it('поважає активні раунди ProgressManager, фільтр тем і власне ім’я з ChildProfileStore', () => {
    localStorage.clear();
    const pm = new ProgressManager();
    for (let r = 1; r <= 4; r++) {
      pm.setRoundEnabled(r, false);
    }
    // Активний лише Раунд 5 (6 слів)
    const r5Pool = collectActiveWordPool(pm);
    expect(r5Pool.length).toBe(6);
    expect(r5Pool.every((t) => t.roundNumber === 5)).toBe(true);

    // З темою, де немає слів у Раунді 5, безпечно фолбечить до повного словника
    const emptyThemeFallback = collectActiveWordPool(pm, undefined, 'body_tosia');
    expect(emptyThemeFallback.length).toBe(LevelRepository.getAllWordTasks().length);

    // Із власним ім’ям дитини (2..9 літер) — включається у пул
    const childStore = new ChildProfileStore();
    expect(childStore.saveProfile('МАРІЧКА', 'auto', null).ok).toBe(true);
    const pmAll = new ProgressManager();
    for (let r = 1; r <= 5; r++) pmAll.setRoundEnabled(r, true);
    const withChild = collectActiveWordPool(pmAll, childStore);
    expect(withChild.some((t) => t.targetWord === 'МАРІЧКА')).toBe(true);
  });

  it('buildMemoryDeck створює рівно по 1 картці слова і 1 картці картинки на кожне слово', () => {
    const words = [makeTask('КІТ'), makeTask('МАМА'), makeTask('СОВА')];
    const deck = buildMemoryDeck(words, createDeterministicRng(5));
    expect(deck).toHaveLength(6);
    for (const w of words) {
      const pairCards = deck.filter((c) => c.pairId === w.targetWord);
      expect(pairCards).toHaveLength(2);
      expect(pairCards.map((c) => c.kind).sort()).toEqual(['image', 'word']);
    }
  });
});

describe('MemoryGameEngine (Рівень 2 — state-machine раунду)', () => {
  it('проводить повну партію на 6 карток (3 пари) зі збігом, незбігом і чесним firstTry', () => {
    const engine = new MemoryGameEngine(3);
    expect(engine.getPairCount()).toBe(3);
    expect(engine.getCardCount()).toBe(6);

    const tCat = makeTask('КІТ');
    const tMom = makeTask('МАМА');
    const tOwl = makeTask('СОВА');
    engine.loadCustomDeck([
      { cardId: 'w0', pairId: 'КІТ', kind: 'word', task: tCat },
      { cardId: 'i0', pairId: 'КІТ', kind: 'image', task: tCat },
      { cardId: 'w1', pairId: 'МАМА', kind: 'word', task: tMom },
      { cardId: 'i1', pairId: 'МАМА', kind: 'image', task: tMom },
      { cardId: 'w2', pairId: 'СОВА', kind: 'word', task: tOwl },
      { cardId: 'i2', pairId: 'СОВА', kind: 'image', task: tOwl },
    ]);

    expect(engine.getRoundNumber()).toBe(1);
    expect(engine.getTotalPairs()).toBe(3);
    expect(engine.isRoundComplete()).toBe(false);
    expect(engine.tapCard(99)).toEqual({ type: 'ignored' });

    // 1. Відкриваємо слово «КІТ» (індекс 0)
    const open1 = engine.tapCard(0);
    expect(open1.type).toBe('first_open');

    // Повторний тап по відкритому слову озвучує його без закриття
    const speak1 = engine.tapCard(0);
    expect(speak1.type).toBe('speak_only');

    // 2. Сліпий незбіг: відкриваємо картинку «МАМА» (індекс 3) — НЕ штрафуємо КІТ, бо його картинку ще не бачили!
    const mis1 = engine.tapCard(3);
    expect(mis1.type).toBe('mismatch');
    if (mis1.type === 'mismatch') {
      expect(mis1.penalizedWords).toEqual([]);
    }
    expect(engine.getPendingMismatchIndices()).toEqual([0, 3]);

    // Тап по тих самих незбіжних картках під час паузи ігнорується
    expect(engine.tapCard(0)).toEqual({ type: 'ignored' });
    expect(engine.tapCard(3)).toEqual({ type: 'ignored' });

    // Тап по ІНШІЙ закритій картці (картинка КІТ, індекс 1) миттєво закриває незбіг і відкриває індекс 1!
    const fastOpen = engine.tapCard(1);
    expect(fastOpen.type).toBe('first_open');
    if (fastOpen.type === 'first_open') {
      expect(fastOpen.autoClosedMismatch).toEqual([0, 3]);
    }
    // Повторний тап по відкритій КАРТИНЦІ ігнорується (тексту на ній немає)
    expect(engine.tapCard(1)).toEqual({ type: 'ignored' });

    // Тепер дитина вже бачила ОБИДВІ картки КІТ (0 і 1), але помилково відкриває СОВА (4) -> це усвідомлена помилка!
    const mis2 = engine.tapCard(4);
    expect(mis2.type).toBe('mismatch');
    if (mis2.type === 'mismatch') {
      expect(mis2.penalizedWords).toEqual(['КІТ']);
    }
    expect(engine.clearPendingMismatch()).toEqual([1, 4]);
    expect(engine.clearPendingMismatch()).toBeNull();

    // Збираємо пару КІТ (0 + 1): solvedCleanly === false через попередню усвідомлену помилку
    expect(engine.tapCard(0).type).toBe('first_open');
    const matchCat = engine.tapCard(1);
    expect(matchCat.type).toBe('match');
    if (matchCat.type === 'match') {
      expect(matchCat.solvedCleanly).toBe(false);
      expect(matchCat.matchedPairs).toBe(1);
      expect(matchCat.roundComplete).toBe(false);
    }

    // Повторний тап по знайденій картці озвучує слово
    expect(engine.tapCard(1).type).toBe('speak_only');

    // Збираємо пару МАМА (2 + 3) чисто: solvedCleanly === true
    expect(engine.tapCard(2).type).toBe('first_open');
    const matchMom = engine.tapCard(3);
    expect(matchMom.type).toBe('match');
    if (matchMom.type === 'match') {
      expect(matchMom.solvedCleanly).toBe(true);
      expect(matchMom.matchedPairs).toBe(2);
    }

    // Збираємо останню пару СОВА (4 + 5) -> roundComplete === true
    expect(engine.tapCard(4).type).toBe('first_open');
    const matchOwl = engine.tapCard(5);
    expect(matchOwl.type).toBe('match');
    if (matchOwl.type === 'match') {
      expect(matchOwl.solvedCleanly).toBe(true);
      expect(matchOwl.matchedPairs).toBe(3);
      expect(matchOwl.roundComplete).toBe(true);
    }
    expect(engine.isRoundComplete()).toBe(true);
  });

  it('підтримує перемикання 6 | 8 карток і пам’ятає recentWords між раундами', () => {
    const engine = new MemoryGameEngine(3);
    const pool = LevelRepository.getAllWordTasks();
    const rng = createDeterministicRng(2026);

    const r1 = engine.startRound(pool, rng);
    expect(r1).toHaveLength(6);
    const r1Words = new Set(r1.map((c) => c.pairId));
    expect(engine.getRecentWords().length).toBe(3);

    engine.setPairCount(4);
    expect(engine.getCardCount()).toBe(8);
    const r2 = engine.startRound(pool, rng);
    expect(r2).toHaveLength(8);
    const r2Words = new Set(r2.map((c) => c.pairId));
    for (const w of r2Words) {
      expect(r1Words.has(w)).toBe(false);
    }
    expect(engine.getRecentWords().length).toBe(7);
  });
});
