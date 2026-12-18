import { beforeEach, describe, expect, it } from 'vitest';
import {
  CHILD_DEFAULT_SVG,
  CHILD_PROFILE_STORAGE_KEY,
  ChildProfileStore,
  CUSTOM_CHILD_WORD_AUDIO_ID,
} from '../../src/data/ChildProfileStore';
import { FamilyPhotoStore } from '../../src/data/FamilyPhotoStore';
import { LevelRepository } from '../../src/data/LevelRepository';
import { ProgressManager } from '../../src/data/ProgressManager';

function createMemoryStorage(options?: { failOnSet?: boolean; withRemove?: boolean }) {
  const map = new Map<string, string>();
  const storage: {
    getItem(k: string): string | null;
    setItem(k: string, v: string): void;
    removeItem?: (k: string) => void;
  } = {
    getItem: (k: string) => (map.has(k) ? map.get(k)! : null),
    setItem: (k: string, v: string) => {
      if (options?.failOnSet) throw new Error('QuotaExceededError');
      map.set(k, v);
    },
  };
  if (options?.withRemove !== false) {
    storage.removeItem = (k: string) => {
      map.delete(k);
    };
  }
  return { storage, map };
}

describe('ChildProfileStore (Рівень 1 — профіль дитини)', () => {
  beforeEach(() => {
    localStorage.clear();
    ChildProfileStore.resetInstanceForTesting();
  });

  it('нормалізує ім’я до UPPERCASE, обрізає пробіли та коректно валідує довжину 2..9', () => {
    expect(ChildProfileStore.normalizeName('  соня  ')).toBe('СОНЯ');
    expect(ChildProfileStore.normalizeName('Марічка')).toBe('МАРІЧКА');
    expect(ChildProfileStore.validateName('').valid).toBe(false);
    expect(ChildProfileStore.validateName('   ').valid).toBe(false);
    expect(ChildProfileStore.validateName('А').valid).toBe(false);
    expect(ChildProfileStore.validateName('ОЛЕКСАНДРА').valid).toBe(false); // 10 літер
    expect(ChildProfileStore.validateName('АНАСТАСІЯ').valid).toBe(true); // 9 літер
    expect(ChildProfileStore.validateName('ЯН').valid).toBe(true); // 2 літери
  });

  it('відхиляє не-українські символи, цифри, пробіли й непідтримувані фонеми (Є, Ф, Щ, Ь, Ю) з точною підказкою', () => {
    expect(ChildProfileStore.validateName('SONIA').valid).toBe(false);
    expect(ChildProfileStore.validateName('СОНЯ 2').valid).toBe(false);
    expect(ChildProfileStore.validateName('МАРІЯ-АННА').valid).toBe(false);

    const fCheck = ChildProfileStore.validateName('СОФІЯ');
    expect(fCheck.valid).toBe(false);
    expect(fCheck.unsupportedLetters).toEqual(['Ф']);
    expect(fCheck.error).toContain('Ф');

    const multiCheck = ChildProfileStore.validateName('ЄВГЕНІЮ');
    expect(multiCheck.valid).toBe(false);
    expect(multiCheck.unsupportedLetters).toEqual(['Є', 'Ю']);
    expect(multiCheck.error).toContain('Є');
    expect(multiCheck.error).toContain('Ю');

    for (const bad of ['ЄВА', 'ЩУКА', 'ОЛЬГА', 'ЮРА']) {
      const res = ChildProfileStore.validateName(bad);
      expect(res.valid).toBe(false);
      expect(res.unsupportedLetters.length).toBeGreaterThan(0);
    }
  });

  it('забороняє дублювати слова, які вже є в базовому словнику LevelRepository', () => {
    for (const word of ['МАМА', 'ТАТО', 'КІТ', 'БРАТИК', 'МАШИНА']) {
      const res = ChildProfileStore.validateName(word);
      expect(res.valid).toBe(false);
      expect(res.error).toContain(word);
    }
  });

  it('генерує коректні динамічні WordTask для 4-літерного СОНЯ (Раунд 2, СО-НЯ) та 7-літерного МАРІЧКА (Раунд 5, МА-РІЧ-КА)', () => {
    const soniaTask = ChildProfileStore.buildWordTaskForName('СОНЯ');
    expect(soniaTask.roundNumber).toBe(2);
    expect(soniaTask.targetWord).toBe('СОНЯ');
    expect(soniaTask.themeId).toBe('family_home');
    expect(soniaTask.revivalAnim).toBe('WARM_HEARTS');
    expect(soniaTask.imageSvg).toBe(CHILD_DEFAULT_SVG);
    expect(soniaTask.wordAudioId).toBe(CUSTOM_CHILD_WORD_AUDIO_ID);
    expect(LevelRepository.isVowel(soniaTask.distractorLetter)).toBe(true);
    expect(soniaTask.targetWord.includes(soniaTask.distractorLetter)).toBe(false);
    expect(ChildProfileStore.isCustomChildTask(soniaTask)).toBe(true);

    const soniaSpans = LevelRepository.computeUkrainianSyllableSpans('СОНЯ');
    expect(soniaSpans.map(([s, e]) => 'СОНЯ'.slice(s, e + 1))).toEqual(['СО', 'НЯ']);
    expect(LevelRepository.computeWordReadingChunks('СОНЯ').map((c) => c.text)).toEqual(['СО', 'НЯ']);

    const marichkaTask = ChildProfileStore.buildWordTaskForName('МАРІЧКА');
    expect(marichkaTask.roundNumber).toBe(5);
    expect(marichkaTask.targetWord).toBe('МАРІЧКА');
    expect(marichkaTask.themeId).toBe('family_home');
    expect(marichkaTask.revivalAnim).toBe('WARM_HEARTS');
    expect(LevelRepository.isVowel(marichkaTask.distractorLetter)).toBe(true);
    expect(marichkaTask.targetWord.includes(marichkaTask.distractorLetter)).toBe(false);

    const marichkaSpans = LevelRepository.computeUkrainianSyllableSpans('МАРІЧКА');
    expect(marichkaSpans.map(([s, e]) => 'МАРІЧКА'.slice(s, e + 1))).toEqual(['МА', 'РІЧ', 'КА']);
    expect(LevelRepository.computeWordReadingChunks('МАРІЧКА').map((c) => c.text)).toEqual(['МА', 'РІ', 'Ч', 'КА']);

    expect(ChildProfileStore.resolveRoundForLength(3)).toBe(1);
    expect(ChildProfileStore.resolveRoundForLength(4)).toBe(2);
    expect(ChildProfileStore.resolveRoundForLength(5)).toBe(4);
    expect(ChildProfileStore.resolveRoundForLength(6)).toBe(5);
    expect(ChildProfileStore.resolveRoundForLength(9)).toBe(5);
    expect(ChildProfileStore.pickDistractorVowel('АОУІИЕЯЇМ')).toBe('О');
  });

  it('зберігає профіль, фото, режим озвучки, інтегрується з каталогом і чисто прибирається', () => {
    const { storage, map } = createMemoryStorage();
    const store = new ChildProfileStore(storage);
    const baseTotal = LevelRepository.getAllWordTasks().length;
    const baseFamily = LevelRepository.getWordsForTheme('family_home').length;
    const baseRound5 = LevelRepository.getWordsForRound(5).length;

    expect(store.hasProfile()).toBe(false);
    expect(store.getWordTask()).toBeNull();
    expect(store.setSpeechMode('syllables')).toBe(false);
    expect(store.setPhoto('data:image/webp;base64,ABC')).toBe(false);

    const saved = store.saveProfile('  марічка ', 'syllables', 'data:image/webp;base64,CHILD_PORTRAIT');
    expect(saved.ok).toBe(true);
    expect(saved.profile?.name).toBe('МАРІЧКА');
    expect(saved.profile?.speechMode).toBe('syllables');
    expect(saved.profile?.photoDataUrl).toBe('data:image/webp;base64,CHILD_PORTRAIT');
    expect(map.has(CHILD_PROFILE_STORAGE_KEY)).toBe(true);

    // Reload from same storage verifies persistence
    const reloaded = new ChildProfileStore(storage);
    expect(reloaded.hasProfile()).toBe(true);
    expect(reloaded.getSpeechMode()).toBe('syllables');
    expect(reloaded.hasCustomPhoto()).toBe(true);
    expect(reloaded.resolveImageSrc(CHILD_DEFAULT_SVG)).toBe('data:image/webp;base64,CHILD_PORTRAIT');

    // Family portrait still resolves via FamilyPhotoStore
    const fam = new FamilyPhotoStore(createMemoryStorage().storage);
    expect(reloaded.resolveImageSrc('assets/svg/img_mom.svg', fam)).toBe('assets/svg/img_mom.svg');

    // Effective catalog includes child task in all, family_home, and round 5
    expect(reloaded.getEffectiveAllWordTasks().length).toBe(baseTotal + 1);
    expect(reloaded.getEffectiveWordsForTheme('family_home').length).toBe(baseFamily + 1);
    expect(reloaded.getEffectiveWordsForTheme('animals').length).toBe(LevelRepository.getWordsForTheme('animals').length);
    expect(reloaded.getEffectiveWordsForRound(5).length).toBe(baseRound5 + 1);
    expect(reloaded.getEffectiveWordsForRound(2).length).toBe(LevelRepository.getWordsForRound(2).length);

    // Progress count includes unlocked child word while active, and excludes once removed
    const pm = new ProgressManager(createMemoryStorage().storage);
    pm.unlockWordSticker('МАМА');
    pm.unlockWordSticker('МАРІЧКА');
    expect(reloaded.countUnlockedInTasks(reloaded.getEffectiveAllWordTasks(), (w) => pm.isWordUnlocked(w))).toBe(2);

    expect(reloaded.setSpeechMode('auto')).toBe(true);
    expect(reloaded.getSpeechMode()).toBe('auto');
    reloaded.resetPhoto();
    expect(reloaded.hasCustomPhoto()).toBe(false);
    expect(reloaded.resolveImageSrc(CHILD_DEFAULT_SVG)).toBe(CHILD_DEFAULT_SVG);

    expect(reloaded.setPhoto('data:image/jpeg;base64,NEW_PHOTO')).toBe(true);
    expect(reloaded.getPhoto()).toBe('data:image/jpeg;base64,NEW_PHOTO');

    reloaded.clearProfile();
    expect(reloaded.hasProfile()).toBe(false);
    expect(map.has(CHILD_PROFILE_STORAGE_KEY)).toBe(false);
    expect(reloaded.getEffectiveAllWordTasks().length).toBe(baseTotal);
    expect(reloaded.countUnlockedInTasks(reloaded.getEffectiveAllWordTasks(), (w) => pm.isWordUnlocked(w))).toBe(1);
  });

  it('безпечно обробляє QuotaExceededError, пошкоджений JSON та сховище без removeItem', () => {
    const failing = createMemoryStorage({ failOnSet: true });
    const failStore = new ChildProfileStore(failing.storage);
    const res = failStore.saveProfile('СОНЯ', 'auto');
    expect(res.ok).toBe(false);
    expect(failStore.hasProfile()).toBe(false);

    const corrupt = createMemoryStorage();
    corrupt.map.set(CHILD_PROFILE_STORAGE_KEY, '{not-json');
    expect(new ChildProfileStore(corrupt.storage).hasProfile()).toBe(false);

    corrupt.map.set(CHILD_PROFILE_STORAGE_KEY, JSON.stringify({ name: 'СОФІЯ', speechMode: 'auto' }));
    expect(new ChildProfileStore(corrupt.storage).hasProfile()).toBe(false);

    const noRemove = createMemoryStorage({ withRemove: false });
    const nrStore = new ChildProfileStore(noRemove.storage);
    expect(nrStore.saveProfile('СОНЯ', 'auto').ok).toBe(true);
    nrStore.clearProfile();
    expect(noRemove.map.get(CHILD_PROFILE_STORAGE_KEY)).toBe('');
  });
});
