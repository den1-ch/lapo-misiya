import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  FAMILY_PORTRAIT_SLOTS,
  FamilyPhotoStorageAdapter,
  FamilyPhotoStore,
} from '../../src/data/FamilyPhotoStore';
import { LevelRepository, shuffleArray } from '../../src/data/LevelRepository';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';

function createMemoryStorage(initial: Record<string, string> = {}): FamilyPhotoStorageAdapter & {
  data: Map<string, string>;
} {
  const data = new Map<string, string>(Object.entries(initial));
  return {
    data,
    getItem: (key: string) => (data.has(key) ? data.get(key)! : null),
    setItem: (key: string, value: string) => {
      data.set(key, value);
    },
    removeItem: (key: string) => {
      data.delete(key);
    },
  };
}

describe('ProgressManager (Рівень 1 — Data)', () => {
  afterEach(() => {
    localStorage.clear();
  });

  it('рахує зірочки, перевіряє BubbleParty-рубіж і зберігає прогрес між сесіями', () => {
    const store = createMemoryStorage();
    const pm = new ProgressManager(store);

    expect(pm.getStars()).toBe(0);
    expect(pm.isBubblePartyMilestone(0)).toBe(false);
    expect(pm.isBubblePartyMilestone(4)).toBe(false);

    for (let i = 1; i <= 5; i++) {
      expect(pm.addStar()).toBe(i);
    }
    expect(pm.isBubblePartyMilestone(5)).toBe(true);
    expect(pm.isBubblePartyMilestone(10)).toBe(true);

    const reloaded = new ProgressManager(store);
    expect(reloaded.getStars()).toBe(5);
    expect(ProgressManager.getInstance()).toBe(ProgressManager.getInstance());
  });

  it('веде серії безпомилкових відповідей, mastered/practice і тихо скидає серію при помилці', () => {
    const pm = new ProgressManager(createMemoryStorage());

    pm.recordAttemptResult('СОВА', false);
    expect(pm.getPracticeItems()).toEqual(['СОВА']);
    expect(pm.getCurrentStreak()).toBe(0);
    expect(pm.isStreakMilestone()).toBe(false);

    pm.recordAttemptResult('КІТ', true);
    pm.recordAttemptResult('АБЕТКА', true);
    pm.recordAttemptResult('СОВА', true);
    expect(pm.getCurrentStreak()).toBe(3);
    expect(pm.getBestStreak()).toBe(3);
    expect(pm.isStreakMilestone()).toBe(true);
    expect(pm.getPracticeItems()).toEqual([]);
    expect(pm.getMasteredItems()).toEqual(['АБЕТКА', 'КІТ', 'СОВА']);

    // Помилка на вже опанованому слові скидає поточну серію, але не повертає слово у practice
    pm.recordAttemptResult('КІТ', false);
    expect(pm.getCurrentStreak()).toBe(0);
    expect(pm.getBestStreak()).toBe(3);
    expect(pm.getPracticeItems()).toEqual([]);
  });

  it('відкриває наліпки без дублікатів, рахує прогрес тем та захищає останній активний раунд', () => {
    const pm = new ProgressManager(createMemoryStorage());
    const animalsWords = LevelRepository.getWordsForTheme('animals');
    expect(animalsWords.length).toBeGreaterThan(0);

    pm.unlockWordSticker('КІТ');
    pm.unlockWordSticker('КІТ');
    expect(pm.isWordUnlocked('КІТ')).toBe(true);
    expect(pm.getUnlockedWordsCount()).toBe(1);
    expect(pm.isThemeCompleted('animals')).toBe(false);

    for (const w of animalsWords) {
      pm.unlockWordSticker(w.targetWord);
    }
    expect(pm.getUnlockedWordsCountForTheme('animals')).toBe(animalsWords.length);
    expect(pm.isThemeCompleted('animals')).toBe(true);

    const count = LevelRepository.getRoundCount();
    for (let r = 1; r < count; r++) {
      expect(pm.setRoundEnabled(r, false)).toBe(true);
    }
    expect(pm.getFirstEnabledRound()).toBe(count);
    // Останній активний раунд не можна вимкнути
    expect(pm.setRoundEnabled(count, false)).toBe(false);
    expect(pm.isRoundEnabled(count)).toBe(true);

    pm.resetAllProgress();
    expect(pm.getStars()).toBe(0);
    expect(pm.getUnlockedWordsCount()).toBe(0);
    expect(pm.getFirstEnabledRound()).toBe(1);
  });

  it('безпечно відновлюється при битому JSON, пошкоджених полях та QuotaExceededError у save()', () => {
    const broken = createMemoryStorage({ paw_reading_progress_v3: '{broken-json' });
    const pmBroken = new ProgressManager(broken);
    expect(pmBroken.getStars()).toBe(0);
    expect(pmBroken.getFirstEnabledRound()).toBe(1);

    const malformed = createMemoryStorage({
      paw_reading_progress_v3: JSON.stringify({
        totalStars: 'NaN',
        unlockedWords: 'not-array',
        roundsEnabled: { 1: false },
      }),
    });
    const pmMalformed = new ProgressManager(malformed);
    expect(pmMalformed.getStars()).toBe(0);
    expect(pmMalformed.getUnlockedWordsCount()).toBe(0);
    expect(pmMalformed.isRoundEnabled(1)).toBe(false);
    expect(pmMalformed.isRoundEnabled(2)).toBe(true);

    const quotaStorage: KeyValueStorageAdapter = {
      getItem: () => null,
      setItem: () => {
        throw new DOMException('Quota exceeded', 'QuotaExceededError');
      },
    };
    const pmQuota = new ProgressManager(quotaStorage);
    expect(() => pmQuota.addStar()).not.toThrow();
    expect(pmQuota.getStars()).toBe(1);
    expect(pmQuota.setRoundEnabled(1, false)).toBe(true);
    expect(pmQuota.isRoundEnabled(1)).toBe(false);
  });
});

describe('FamilyPhotoStore (Рівень 1 — Data)', () => {
  afterEach(() => {
    localStorage.clear();
  });

  it('зберігає, читає, резолвить і скидає портрети, включно зі сховищем без removeItem', () => {
    expect(FAMILY_PORTRAIT_SLOTS).toHaveLength(5);
    expect(FamilyPhotoStore.isCustomPhotoUrl('data:image/webp;base64,AAAA')).toBe(true);
    expect(FamilyPhotoStore.isCustomPhotoUrl('https://evil.example/a.png')).toBe(false);
    expect(FamilyPhotoStore.extractPortraitKey('img_dad')).toBe('img_dad');
    expect(FamilyPhotoStore.extractPortraitKey('assets/svg/img_mom.svg')).toBe('img_mom');
    expect(FamilyPhotoStore.extractPortraitKey('img_brother')).toBe('img_brother');
    expect(FamilyPhotoStore.extractPortraitKey('assets/svg/img_brother.svg')).toBe('img_brother');
    expect(FamilyPhotoStore.extractPortraitKey('assets/svg/img_cat.svg')).toBeNull();
    expect(FamilyPhotoStore.extractPortraitKey('')).toBeNull();

    const store = createMemoryStorage();
    const photos = new FamilyPhotoStore(store);
    const dadData = 'data:image/webp;base64,DAD_OK';
    const brotherData = 'data:image/webp;base64,BROTHER_OK';

    expect(photos.setPhoto('img_dad', 'https://not-data-url')).toBe(false);
    expect(photos.setPhoto('img_dad', dadData)).toBe(true);
    expect(photos.setPhoto('img_brother', brotherData)).toBe(true);
    expect(photos.hasCustomPhoto('img_dad')).toBe(true);
    expect(photos.hasCustomPhoto('img_brother')).toBe(true);
    expect(photos.getPhoto('img_dad')).toBe(dadData);
    expect(photos.getPhoto('img_brother')).toBe(brotherData);
    expect(photos.resolveImageSrc('assets/svg/img_dad.svg')).toBe(dadData);
    expect(photos.resolveImageSrc('assets/svg/img_brother.svg')).toBe(brotherData);
    expect(photos.resolveImageSrc('assets/svg/img_cat.svg')).toBe('assets/svg/img_cat.svg');

    // Відновлення зі сховища
    const reloaded = new FamilyPhotoStore(store);
    expect(reloaded.getPhoto('img_dad')).toBe(dadData);
    expect(reloaded.getPhoto('img_brother')).toBe(brotherData);

    reloaded.resetPhoto('img_mom'); // no-op
    reloaded.resetPhoto('img_brother');
    expect(reloaded.getPhoto('img_brother')).toBeNull();
    expect(reloaded.resolveImageSrc('assets/svg/img_brother.svg')).toBe('assets/svg/img_brother.svg');
    reloaded.resetPhoto('img_dad');
    expect(reloaded.getPhoto('img_dad')).toBeNull();
    expect(store.data.has('paw_reading_family_photos_v1')).toBe(false);

    // Сховище без removeItem записує '{}' при resetAllPhotos
    const noRemoveMap = new Map<string, string>();
    const minimalStore: FamilyPhotoStorageAdapter = {
      getItem: (k) => noRemoveMap.get(k) ?? null,
      setItem: (k, v) => void noRemoveMap.set(k, v),
    };
    const pMin = new FamilyPhotoStore(minimalStore);
    pMin.setPhoto('img_grandpa', 'data:image/jpeg;base64,GP');
    pMin.resetAllPhotos();
    expect(noRemoveMap.get('paw_reading_family_photos_v1')).toBe('{}');
    expect(FamilyPhotoStore.getInstance()).toBe(FamilyPhotoStore.getInstance());
  });

  it('стійкий до битого JSON та відкочує стан при QuotaExceededError', () => {
    const broken = new FamilyPhotoStore(createMemoryStorage({ paw_reading_family_photos_v1: '{bad' }));
    expect(broken.getPhoto('img_dad')).toBeNull();

    let shouldThrow = false;
    const map = new Map<string, string>();
    const flaky: FamilyPhotoStorageAdapter = {
      getItem: (k) => map.get(k) ?? null,
      setItem: (k, v) => {
        if (shouldThrow) throw new DOMException('QuotaExceededError', 'QuotaExceededError');
        map.set(k, v);
      },
    };
    const store = new FamilyPhotoStore(flaky);
    expect(store.setPhoto('img_mom', 'data:image/webp;base64,OLD')).toBe(true);

    shouldThrow = true;
    expect(store.setPhoto('img_mom', 'data:image/webp;base64,NEW')).toBe(false);
    expect(store.getPhoto('img_mom')).toBe('data:image/webp;base64,OLD');
    expect(store.setPhoto('img_dad', 'data:image/webp;base64,FAIL')).toBe(false);
    expect(store.getPhoto('img_dad')).toBeNull();
  });

  it('виконує клієнтський Canvas-кроп у WebP або JPEG-фолбек і відхиляє не-зображення', async () => {
    const badFile = new File(['hello'], 'notes.txt', { type: 'text/plain' });
    await expect(FamilyPhotoStore.cropFileToPortraitDataUrl(badFile)).rejects.toThrow('Оберіть файл зображення');

    const fakeGrad = { addColorStop: vi.fn() };
    const fakeCtx = {
      clearRect: vi.fn(),
      fillRect: vi.fn(),
      save: vi.fn(),
      restore: vi.fn(),
      beginPath: vi.fn(),
      closePath: vi.fn(),
      arc: vi.fn(),
      clip: vi.fn(),
      stroke: vi.fn(),
      drawImage: vi.fn(),
      createLinearGradient: vi.fn(() => fakeGrad),
      fillStyle: '',
      strokeStyle: '',
      lineWidth: 0,
    };

    const origCreate = document.createElement.bind(document);
    let webpOutput = 'data:image/webp;base64,PORTRAIT';
    let allowCtx = true;
    vi.spyOn(document, 'createElement').mockImplementation(((tag: string) => {
      if (tag === 'canvas') {
        return {
          width: 0,
          height: 0,
          getContext: () => (allowCtx ? fakeCtx : null),
          toDataURL: (mime: string) =>
            mime === 'image/webp' ? webpOutput : 'data:image/jpeg;base64,FALLBACK',
        } as unknown as HTMLCanvasElement;
      }
      return origCreate(tag);
    }) as typeof document.createElement);

    class FakeImage {
      naturalWidth = 200;
      naturalHeight = 360;
      onload: (() => void) | null = null;
      onerror: (() => void) | null = null;
      set src(_v: string) {
        queueMicrotask(() => this.onload?.());
      }
    }
    vi.stubGlobal('Image', FakeImage);

    const imgFile = new File([new Uint8Array([1, 2, 3])], 'dad.jpg', { type: 'image/jpeg' });
    expect(await FamilyPhotoStore.cropFileToPortraitDataUrl(imgFile)).toBe('data:image/webp;base64,PORTRAIT');

    webpOutput = 'data:image/png;base64,NOT_WEBP';
    expect(await FamilyPhotoStore.cropFileToPortraitDataUrl(imgFile)).toBe('data:image/jpeg;base64,FALLBACK');

    allowCtx = false;
    await expect(FamilyPhotoStore.cropFileToPortraitDataUrl(imgFile)).rejects.toThrow('Canvas 2D недоступний');
    vi.unstubAllGlobals();
  });
});

describe('LevelRepository (інваріанти навчальної програми)', () => {
  it('зберігає узгодженість раундів, тем, фонем, кульок, потяга та слів', () => {
    expect(LevelRepository.getRoundCount()).toBe(5);
    expect(LevelRepository.getRoundsMeta()).toHaveLength(5);
    expect(LevelRepository.getThemes()).toHaveLength(4);

    expect(LevelRepository.isVowel('А')).toBe(true);
    expect(LevelRepository.isVowel('Ї')).toBe(true);
    expect(LevelRepository.isVowel('М')).toBe(false);
    expect(LevelRepository.isVowel('')).toBe(false);

    expect(LevelRepository.getPhonemeSoundId('М')).toBe('snd_m');
    expect(LevelRepository.getPhonemeSoundId('?')).toBe('snd_pop');
    expect(LevelRepository.getPhonemeAudioId('?')).toBeNull();
    expect(LevelRepository.getSyllableAudioId('МА')).toBe('snd_ma');
    expect(LevelRepository.getSyllableAudioId('ХЗ')).toBeNull();

    const syllables = LevelRepository.getSyllableTasks();
    expect(syllables.length).toBeGreaterThanOrEqual(16);
    for (const s of syllables) {
      expect(s.resultSyllable).toBe(`${s.consonant}${s.vowel}`);
    }

    for (const b of LevelRepository.getBalloonTasks()) {
      expect(b.choices).toHaveLength(3);
      expect(b.choices.filter((c) => c.isCorrect)).toHaveLength(1);
    }

    for (const t of LevelRepository.getTrainTasks()) {
      expect(t.firstSyllable + t.secondSyllable).toBe(t.fullWord);
      expect(t.wagonOptions).toHaveLength(3);
      expect(t.wagonOptions.filter((w) => w.isCorrect)).toHaveLength(1);
    }

    const allWords = LevelRepository.getAllWordTasks();
    let sumByRounds = 0;
    for (let r = 1; r <= LevelRepository.getRoundCount(); r++) {
      const rw = LevelRepository.getWordsForRound(r);
      expect(rw.length).toBeGreaterThan(0);
      sumByRounds += rw.length;
    }
    expect(sumByRounds).toBe(allWords.length);
    expect(LevelRepository.getWordsForTheme('all')).toHaveLength(allWords.length);

    const pool = LevelRepository.buildShuffledLettersPool(allWords[0]);
    expect(pool).toHaveLength(allWords[0].targetWord.length + 1);
    expect(shuffleArray([1, 2, 3]).sort()).toEqual([1, 2, 3]);
  });

  it('коректно ділить українські слова на складові дуги та чанки озвучення', () => {
    expect(LevelRepository.computeUkrainianSyllableSpans('')).toEqual([]);
    expect(LevelRepository.computeUkrainianSyllableSpans('КІТ')).toEqual([[0, 2]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('МАМА')).toEqual([[0, 1], [2, 3]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ПОЇЗД')).toEqual([[0, 1], [2, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ЇЖАК')).toEqual([[0, 0], [1, 3]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('МАШИНА')).toEqual([[0, 1], [2, 3], [4, 5]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ЯБЛУКО')).toEqual([[0, 0], [1, 3], [4, 5]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('КОТИК')).toEqual([[0, 1], [2, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('КАРТОН')).toEqual([[0, 2], [3, 5]]);
    expect(LevelRepository.computeUkrainianSyllableSpans("ПІР'Я")).toEqual([[0, 3], [4, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans("А'Я")).toEqual([[0, 0], [1, 2]]);

    expect(LevelRepository.computeWordReadingChunks('')).toEqual([]);
    expect(LevelRepository.computeWordReadingChunks('МАЛИНА').map((c) => c.text)).toEqual(['МА', 'ЛИ', 'НА']);
    expect(LevelRepository.computeWordReadingChunks('КІТ').map((c) => c.text)).toEqual(['КІ', 'Т']);
    expect(LevelRepository.computeWordReadingChunks('БАНАН').map((c) => c.text)).toEqual(['БА', 'НА', 'Н']);
    expect(LevelRepository.computeWordReadingChunks('ОСА').map((c) => c.text)).toEqual(['О', 'СА']);
    expect(LevelRepository.computeWordReadingChunks('ПОЇЗД').map((c) => c.text)).toEqual(['ПО', 'Ї', 'З', 'Д']);

    // Нові 11 слів v6.0 (складові дуги + чанки озвучення з новими складами БИ, ЧО, ПУ, ГУ, БІ, ЗЕ, БРА)
    expect(LevelRepository.computeUkrainianSyllableSpans('СОМ')).toEqual([[0, 2]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ПОНІ')).toEqual([[0, 1], [2, 3]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ЛАМА')).toEqual([[0, 1], [2, 3]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ПУМА')).toEqual([[0, 1], [2, 3]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ВОВК')).toEqual([[0, 3]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('БИЧОК')).toEqual([[0, 1], [2, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('КАЧКА')).toEqual([[0, 2], [3, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ГУСКА')).toEqual([[0, 2], [3, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('БІЛКА')).toEqual([[0, 2], [3, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('ЗЕБРА')).toEqual([[0, 1], [2, 4]]);
    expect(LevelRepository.computeUkrainianSyllableSpans('БРАТИК')).toEqual([[0, 2], [3, 5]]);

    expect(LevelRepository.computeWordReadingChunks('СОМ').map((c) => [c.text, c.audioId])).toEqual([
      ['СО', 'snd_so'],
      ['М', 'snd_m'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('ПОНІ').map((c) => [c.text, c.audioId])).toEqual([
      ['ПО', 'snd_po'],
      ['НІ', 'snd_ni'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('ЛАМА').map((c) => [c.text, c.audioId])).toEqual([
      ['ЛА', 'snd_la'],
      ['МА', 'snd_ma'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('ПУМА').map((c) => [c.text, c.audioId])).toEqual([
      ['ПУ', 'snd_pu'],
      ['МА', 'snd_ma'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('ВОВК').map((c) => [c.text, c.audioId])).toEqual([
      ['ВО', 'snd_vo'],
      ['В', 'snd_v'],
      ['К', 'snd_k'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('БИЧОК').map((c) => [c.text, c.audioId])).toEqual([
      ['БИ', 'snd_by'],
      ['ЧО', 'snd_cho'],
      ['К', 'snd_k'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('КАЧКА').map((c) => [c.text, c.audioId])).toEqual([
      ['КА', 'snd_ka'],
      ['Ч', 'snd_ch'],
      ['КА', 'snd_ka'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('ГУСКА').map((c) => [c.text, c.audioId])).toEqual([
      ['ГУ', 'snd_hu'],
      ['С', 'snd_s'],
      ['КА', 'snd_ka'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('БІЛКА').map((c) => [c.text, c.audioId])).toEqual([
      ['БІ', 'snd_bi'],
      ['Л', 'snd_l'],
      ['КА', 'snd_ka'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('ЗЕБРА').map((c) => [c.text, c.audioId])).toEqual([
      ['ЗЕ', 'snd_ze'],
      ['БРА', 'snd_bra'],
    ]);
    expect(LevelRepository.computeWordReadingChunks('БРАТИК').map((c) => [c.text, c.audioId])).toEqual([
      ['БРА', 'snd_bra'],
      ['ТИ', 'snd_ty'],
      ['К', 'snd_k'],
    ]);

    for (const task of LevelRepository.getAllWordTasks()) {
      const chunks = LevelRepository.computeWordReadingChunks(task.targetWord);
      expect(chunks.length).toBeGreaterThan(0);
      for (const ch of chunks) {
        expect(ch.audioId).not.toBe('snd_pop');
      }
    }
  });
});
