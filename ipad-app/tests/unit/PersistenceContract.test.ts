import { describe, expect, it } from 'vitest';
import { loadMutedPreference, SOUND_MUTE_STORAGE_KEY } from '../../src/audio/AudioPreloadQueue';
import { HOME_MUSIC_STORAGE_KEY, loadHomeMusicPreference, saveHomeMusicPreference } from '../../src/audio/HomeMusicController';
import { CHILD_PROFILE_STORAGE_KEY, ChildProfileStore } from '../../src/data/ChildProfileStore';
import { FAMILY_PORTRAIT_SLOTS, FamilyPhotoStore } from '../../src/data/FamilyPhotoStore';
import { LevelRepository } from '../../src/data/LevelRepository';
import { MEMORY_AUTO_SPEAK_STORAGE_KEY, MemoryPreferences } from '../../src/data/MemoryPreferences';
import { ProgressManager } from '../../src/data/ProgressManager';

const PROGRESS_KEY = 'paw_reading_progress_v3';
const FAMILY_PHOTOS_KEY = 'paw_reading_family_photos_v1';

// Заморожений реалістичний продакшн-знімок користувача з версії v5.12
const GOLDEN_V5_12_PROGRESS = Object.freeze({
  totalStars: 23,
  currentStreak: 4,
  bestStreak: 9,
  unlockedWords: ['ТАТО', 'МАМА', 'БАБА', 'ДІДО', 'КІТ', 'ПЕС', 'МАШИНА'],
  masteredItems: ['БАБА', 'КІТ', 'МА', 'МАМА', 'ТАТО'],
  practiceItems: ['ЇЖАК', 'ПОЇЗД'],
  roundsEnabled: { 1: true, 2: true, 3: false, 4: true, 5: false },
});

const GOLDEN_V5_12_FAMILY_PHOTOS = Object.freeze({
  img_dad: 'data:image/webp;base64,V512_DAD_PORTRAIT_DATA',
  img_mom: 'data:image/jpeg;base64,V512_MOM_PORTRAIT_DATA',
  img_grandma: 'data:image/webp;base64,V512_GRANDMA_PORTRAIT_DATA',
  img_grandpa: 'data:image/jpeg;base64,V512_GRANDPA_PORTRAIT_DATA',
});

function seedV512ProductionLocalStorage(muted: '0' | '1' = '1'): void {
  localStorage.setItem(PROGRESS_KEY, JSON.stringify(GOLDEN_V5_12_PROGRESS));
  localStorage.setItem(FAMILY_PHOTOS_KEY, JSON.stringify(GOLDEN_V5_12_FAMILY_PHOTOS));
  localStorage.setItem(SOUND_MUTE_STORAGE_KEY, muted);
}

describe('Golden-Snapshot контракт зворотної сумісності сховища (v5.12 → актуальна версія)', () => {
  it('без втрат читає всі поля v5.12 із localStorage (прогрес, сімейні фото, mute)', () => {
    seedV512ProductionLocalStorage('1');

    const pm = new ProgressManager();
    expect(pm.getStars()).toBe(23);
    expect(pm.getCurrentStreak()).toBe(4);
    expect(pm.getBestStreak()).toBe(9);
    expect(pm.getUnlockedWordsCount()).toBe(GOLDEN_V5_12_PROGRESS.unlockedWords.length);
    for (const word of GOLDEN_V5_12_PROGRESS.unlockedWords) {
      expect(pm.isWordUnlocked(word)).toBe(true);
    }
    expect(pm.getMasteredItems()).toEqual(GOLDEN_V5_12_PROGRESS.masteredItems);
    expect(pm.getPracticeItems()).toEqual(GOLDEN_V5_12_PROGRESS.practiceItems);
    expect(pm.isRoundEnabled(1)).toBe(true);
    expect(pm.isRoundEnabled(2)).toBe(true);
    expect(pm.isRoundEnabled(3)).toBe(false);
    expect(pm.isRoundEnabled(4)).toBe(true);
    expect(pm.isRoundEnabled(5)).toBe(false);

    const photos = new FamilyPhotoStore();
    for (const slot of FAMILY_PORTRAIT_SLOTS) {
      if (slot.key in GOLDEN_V5_12_FAMILY_PHOTOS) {
        const expected = GOLDEN_V5_12_FAMILY_PHOTOS[slot.key as keyof typeof GOLDEN_V5_12_FAMILY_PHOTOS];
        expect(photos.hasCustomPhoto(slot.key)).toBe(true);
        expect(photos.getPhoto(slot.key)).toBe(expected);
        expect(photos.resolveImageSrc(slot.defaultSvg)).toBe(expected);
      } else {
        // Новий слот (img_brother), якого не було у v5.12, безпечно фолбечиться до стандартного SVG
        expect(photos.hasCustomPhoto(slot.key)).toBe(false);
        expect(photos.getPhoto(slot.key)).toBeNull();
        expect(photos.resolveImageSrc(slot.defaultSvg)).toBe(slot.defaultSvg);
      }
    }

    expect(loadMutedPreference()).toBe(true);
    localStorage.setItem(SOUND_MUTE_STORAGE_KEY, '0');
    expect(loadMutedPreference()).toBe(false);
  });

  it('після addStar() та unlockWordSticker() зберігає назад усі попередні дані без втрат', () => {
    seedV512ProductionLocalStorage('1');

    const pm = new ProgressManager();
    expect(pm.addStar()).toBe(24);
    pm.unlockWordSticker('СОВА');

    const persistedRaw = localStorage.getItem(PROGRESS_KEY);
    expect(persistedRaw).not.toBeNull();
    const persisted = JSON.parse(persistedRaw!);
    expect(persisted.totalStars).toBe(24);
    expect(persisted.currentStreak).toBe(4);
    expect(persisted.bestStreak).toBe(9);
    expect(persisted.unlockedWords).toEqual([...GOLDEN_V5_12_PROGRESS.unlockedWords, 'СОВА']);
    expect(persisted.masteredItems).toEqual(GOLDEN_V5_12_PROGRESS.masteredItems);
    expect(persisted.practiceItems).toEqual(GOLDEN_V5_12_PROGRESS.practiceItems);
    expect(persisted.roundsEnabled).toEqual(GOLDEN_V5_12_PROGRESS.roundsEnabled);

    // Повторне завантаження у новій сесії має повністю зберегти прогрес, сімейні фото й mute
    const reloadedPm = new ProgressManager();
    expect(reloadedPm.getStars()).toBe(24);
    expect(reloadedPm.isWordUnlocked('ТАТО')).toBe(true);
    expect(reloadedPm.isWordUnlocked('СОВА')).toBe(true);
    expect(reloadedPm.isRoundEnabled(3)).toBe(false);

    const reloadedPhotos = new FamilyPhotoStore();
    expect(reloadedPhotos.getPhoto('img_dad')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_dad);
    expect(reloadedPhotos.getPhoto('img_mom')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_mom);
    expect(reloadedPhotos.getPhoto('img_grandma')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_grandma);
    expect(reloadedPhotos.getPhoto('img_grandpa')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_grandpa);
    expect(reloadedPhotos.getPhoto('img_brother')).toBeNull();

    // Збереження нового 5-го портрета img_brother не втрачає жодного з 4 портретів v5.12
    const brotherPhoto = 'data:image/webp;base64,V61_BROTHER_PORTRAIT_DATA';
    expect(reloadedPhotos.setPhoto('img_brother', brotherPhoto)).toBe(true);
    const reloadedAfterBrother = new FamilyPhotoStore();
    expect(reloadedAfterBrother.getPhoto('img_dad')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_dad);
    expect(reloadedAfterBrother.getPhoto('img_mom')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_mom);
    expect(reloadedAfterBrother.getPhoto('img_grandma')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_grandma);
    expect(reloadedAfterBrother.getPhoto('img_grandpa')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_grandpa);
    expect(reloadedAfterBrother.getPhoto('img_brother')).toBe(brotherPhoto);
    expect(reloadedAfterBrother.resolveImageSrc('assets/svg/img_brother.svg')).toBe(brotherPhoto);
    expect(loadMutedPreference()).toBe(true);
  });

  it('зберігає сумісність зі старим знімком без Раунду 5 та узгоджений зі словником LevelRepository', () => {
    localStorage.setItem(
      PROGRESS_KEY,
      JSON.stringify({
        totalStars: 12,
        currentStreak: 2,
        bestStreak: 5,
        unlockedWords: ['ТАТО', 'МАМА', 'КІТ'],
        masteredItems: ['КІТ'],
        practiceItems: [],
        roundsEnabled: { 1: true, 2: false, 3: true, 4: true },
      })
    );

    const pm = new ProgressManager();
    expect(pm.getStars()).toBe(12);
    expect(pm.isRoundEnabled(2)).toBe(false);
    expect(pm.isRoundEnabled(5)).toBe(true);

    const knownWords = new Set(LevelRepository.getAllWordTasks().map((t) => t.targetWord));
    for (const word of GOLDEN_V5_12_PROGRESS.unlockedWords) {
      expect(knownWords.has(word)).toBe(true);
    }
  });

  it('збереження й видалення профілю дитини (paw_reading_child_profile_v1) не зачіпає існуючі ключі v5.12', () => {
    seedV512ProductionLocalStorage('1');

    const childStore = new ChildProfileStore();
    expect(childStore.hasProfile()).toBe(false);
    expect(childStore.saveProfile('МАРІЧКА', 'auto', 'data:image/webp;base64,CHILD_DATA').ok).toBe(true);
    expect(localStorage.getItem(CHILD_PROFILE_STORAGE_KEY)).not.toBeNull();

    // Всі попередні ключі v5.12 залишаються недоторканими
    const pm = new ProgressManager();
    expect(pm.getStars()).toBe(23);
    expect(pm.isWordUnlocked('МАМА')).toBe(true);
    expect(new FamilyPhotoStore().getPhoto('img_dad')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_dad);
    expect(loadMutedPreference()).toBe(true);

    childStore.clearProfile();
    expect(localStorage.getItem(CHILD_PROFILE_STORAGE_KEY)).toBeNull();
    expect(new ProgressManager().getStars()).toBe(23);
    expect(new FamilyPhotoStore().getPhoto('img_mom')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_mom);
    expect(loadMutedPreference()).toBe(true);
  });

  it('налаштування «Пам’ять» (paw_reading_memory_auto_speak_v1) ізольоване й не зачіпає ключі v5.12', () => {
    seedV512ProductionLocalStorage('1');

    const memPrefs = new MemoryPreferences();
    expect(memPrefs.isAutoSpeakOnReveal()).toBe(false);
    memPrefs.setAutoSpeakOnReveal(true);
    expect(localStorage.getItem(MEMORY_AUTO_SPEAK_STORAGE_KEY)).toBe('1');

    // Жоден із продакшн-ключів v5.12 не змінився
    const pm = new ProgressManager();
    expect(pm.getStars()).toBe(23);
    expect(pm.isWordUnlocked('ТАТО')).toBe(true);
    expect(pm.isRoundEnabled(3)).toBe(false);
    expect(new FamilyPhotoStore().getPhoto('img_dad')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_dad);
    expect(loadMutedPreference()).toBe(true);
  });

  it('налаштування фонової музики Долини (paw_reading_home_music_v1) ізольоване й не зачіпає ключі v5.12', () => {
    seedV512ProductionLocalStorage('1');

    expect(loadHomeMusicPreference()).toBe(true);
    saveHomeMusicPreference(false);
    expect(localStorage.getItem(HOME_MUSIC_STORAGE_KEY)).toBe('0');
    expect(loadHomeMusicPreference()).toBe(false);

    const pm = new ProgressManager();
    expect(pm.getStars()).toBe(23);
    expect(pm.isWordUnlocked('МАМА')).toBe(true);
    expect(new FamilyPhotoStore().getPhoto('img_mom')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_mom);
    expect(loadMutedPreference()).toBe(true);
  });

  it('застарілий ключ paw_reading_valley_style_v1 у localStorage не ламає й не стирає збережені дані гравця', () => {
    seedV512ProductionLocalStorage('1');
    localStorage.setItem('paw_reading_valley_style_v1', 'classic');
    saveHomeMusicPreference(false);

    const pm = new ProgressManager();
    expect(pm.getStars()).toBe(23);
    expect(pm.isWordUnlocked('ТАТО')).toBe(true);
    expect(pm.isRoundEnabled(3)).toBe(false);
    expect(new FamilyPhotoStore().getPhoto('img_dad')).toBe(GOLDEN_V5_12_FAMILY_PHOTOS.img_dad);
    expect(loadMutedPreference()).toBe(true);
    expect(loadHomeMusicPreference()).toBe(false);
    expect(localStorage.getItem(PROGRESS_KEY)).not.toBeNull();
  });
});
