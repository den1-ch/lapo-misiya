/**
 * Локальне сховище профілю дитини («Ім’я та фото дитини в іграх») — Рівень 1 (data/).
 * - 1 профіль на пристрій, 100% офлайн-збереження у localStorage під новим ключем `paw_reading_child_profile_v1`
 * - Не змінює існуючі ключі `paw_reading_progress_v3`, `paw_reading_family_photos_v1`, `paw_reading_muted_v1`
 * - Валідація 2..9 українських літер за фонемами LevelRepository, захист від дублікатів і генерація динамічного WordTask
 */

import { FamilyPhotoStorageAdapter, FamilyPhotoStore } from './FamilyPhotoStore';
import { LevelRepository, WordTask } from './LevelRepository';

export type ChildSpeechMode = 'auto' | 'syllables';

export interface ChildProfile {
  name: string;
  speechMode: ChildSpeechMode;
  photoDataUrl: string | null;
}

export interface ChildNameValidationResult {
  valid: boolean;
  normalized: string;
  error: string | null;
  unsupportedLetters: string[];
}

export interface SaveChildProfileResult {
  ok: boolean;
  error: string | null;
  profile: ChildProfile | null;
}

export const CHILD_PROFILE_STORAGE_KEY = 'paw_reading_child_profile_v1';
export const CHILD_PORTRAIT_KEY = 'img_child';
export const CHILD_DEFAULT_SVG = 'assets/svg/img_child.svg';
export const CUSTOM_CHILD_WORD_AUDIO_ID = '__custom_child_word__';
export const CHILD_NAME_MIN_LENGTH = 2;
export const CHILD_NAME_MAX_LENGTH = 9;

const UKRAINIAN_ALPHABET = new Set<string>(Array.from('АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯ'));
const DISTRACTOR_VOWELS: readonly string[] = ['О', 'А', 'У', 'І', 'И', 'Е', 'Я', 'Ї'];

export class ChildProfileStore {
  private static instance: ChildProfileStore | null = null;
  private readonly storage: FamilyPhotoStorageAdapter | null;
  private profile: ChildProfile | null = null;

  constructor(customStorage?: FamilyPhotoStorageAdapter) {
    if (customStorage) {
      this.storage = customStorage;
    } else if (typeof localStorage !== 'undefined') {
      this.storage = localStorage;
    } else {
      this.storage = null;
    }
    this.load();
  }

  static getInstance(): ChildProfileStore {
    if (!ChildProfileStore.instance) {
      ChildProfileStore.instance = new ChildProfileStore();
    }
    return ChildProfileStore.instance;
  }

  static resetInstanceForTesting(): void {
    ChildProfileStore.instance = null;
  }

  static normalizeName(raw: string): string {
    return typeof raw === 'string' ? raw.trim().toLocaleUpperCase('uk-UA') : '';
  }

  static normalizeSpeechMode(raw: unknown): ChildSpeechMode {
    return raw === 'syllables' ? 'syllables' : 'auto';
  }

  static validateName(raw: string): ChildNameValidationResult {
    const normalized = ChildProfileStore.normalizeName(raw);
    if (!normalized) {
      return {
        valid: false,
        normalized: '',
        error: 'Введіть ім’я дитини (від 2 до 9 українських літер).',
        unsupportedLetters: [],
      };
    }

    const chars = Array.from(normalized);
    for (const ch of chars) {
      if (!UKRAINIAN_ALPHABET.has(ch)) {
        return {
          valid: false,
          normalized,
          error: 'Використовуйте лише українські літери (без цифр, пробілів і знаків).',
          unsupportedLetters: [],
        };
      }
    }

    if (chars.length < CHILD_NAME_MIN_LENGTH) {
      return {
        valid: false,
        normalized,
        error: `Ім’я має містити щонайменше ${CHILD_NAME_MIN_LENGTH} літери.`,
        unsupportedLetters: [],
      };
    }

    if (chars.length > CHILD_NAME_MAX_LENGTH) {
      return {
        valid: false,
        normalized,
        error: `Ім’я має містити не більше ${CHILD_NAME_MAX_LENGTH} літер.`,
        unsupportedLetters: [],
      };
    }

    const unsupported: string[] = [];
    for (const ch of chars) {
      if (!LevelRepository.getPhonemeAudioId(ch) && !unsupported.includes(ch)) {
        unsupported.push(ch);
      }
    }
    if (unsupported.length > 0) {
      const msg =
        unsupported.length === 1
          ? `Літера «${unsupported[0]}» поки не підтримується в озвучці Букваря.`
          : `Літери «${unsupported.join(', ')}» поки не підтримуються в озвучці Букваря.`;
      return {
        valid: false,
        normalized,
        error: msg,
        unsupportedLetters: unsupported,
      };
    }

    const existsInDictionary = LevelRepository.getAllWordTasks().some((w) => w.targetWord === normalized);
    if (existsInDictionary) {
      return {
        valid: false,
        normalized,
        error: `Слово «${normalized}» вже є в основному словнику гри.`,
        unsupportedLetters: [],
      };
    }

    return { valid: true, normalized, error: null, unsupportedLetters: [] };
  }

  static resolveRoundForLength(length: number): number {
    if (length <= 3) return 1;
    if (length === 4) return 2;
    if (length === 5) return 4;
    return 5;
  }

  static pickDistractorVowel(normalizedName: string): string {
    const letters = new Set<string>(Array.from(normalizedName));
    for (const vowel of DISTRACTOR_VOWELS) {
      if (LevelRepository.isVowel(vowel) && !letters.has(vowel)) {
        return vowel;
      }
    }
    return 'О';
  }

  static buildWordTaskForName(normalizedName: string): WordTask {
    const chars = Array.from(normalizedName);
    return {
      roundNumber: ChildProfileStore.resolveRoundForLength(chars.length),
      targetWord: normalizedName,
      distractorLetter: ChildProfileStore.pickDistractorVowel(normalizedName),
      imageSvg: CHILD_DEFAULT_SVG,
      wordAudioId: CUSTOM_CHILD_WORD_AUDIO_ID,
      themeId: 'family_home',
      revivalAnim: 'WARM_HEARTS',
    };
  }

  static isCustomChildTask(task: WordTask | null | undefined): boolean {
    return Boolean(task && task.wordAudioId === CUSTOM_CHILD_WORD_AUDIO_ID);
  }

  static isChildPortraitSrc(srcOrKey: string): boolean {
    if (!srcOrKey) return false;
    return (
      srcOrKey === CHILD_PORTRAIT_KEY ||
      srcOrKey === CHILD_DEFAULT_SVG ||
      /(?:^|\/)img_child(?:\.[a-z0-9]+)?$/i.test(srcOrKey)
    );
  }

  private load(): void {
    this.profile = null;
    try {
      if (!this.storage) return;
      const raw = this.storage.getItem(CHILD_PROFILE_STORAGE_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw);
      if (!parsed || typeof parsed !== 'object') return;
      const check = ChildProfileStore.validateName(String(parsed.name || ''));
      if (!check.valid) return;
      const photo =
        typeof parsed.photoDataUrl === 'string' && FamilyPhotoStore.isCustomPhotoUrl(parsed.photoDataUrl)
          ? parsed.photoDataUrl
          : null;
      this.profile = {
        name: check.normalized,
        speechMode: ChildProfileStore.normalizeSpeechMode(parsed.speechMode),
        photoDataUrl: photo,
      };
    } catch {
      this.profile = null;
    }
  }

  private persist(): boolean {
    try {
      if (!this.storage) return true;
      if (!this.profile) {
        if (typeof this.storage.removeItem === 'function') {
          this.storage.removeItem(CHILD_PROFILE_STORAGE_KEY);
        } else {
          this.storage.setItem(CHILD_PROFILE_STORAGE_KEY, '');
        }
      } else {
        this.storage.setItem(CHILD_PROFILE_STORAGE_KEY, JSON.stringify(this.profile));
      }
      return true;
    } catch {
      return false;
    }
  }

  getProfile(): ChildProfile | null {
    return this.profile ? { ...this.profile } : null;
  }

  hasProfile(): boolean {
    return this.profile !== null;
  }

  getSpeechMode(): ChildSpeechMode {
    return this.profile ? this.profile.speechMode : 'auto';
  }

  getPhoto(): string | null {
    return this.profile?.photoDataUrl || null;
  }

  hasCustomPhoto(): boolean {
    return Boolean(this.profile?.photoDataUrl);
  }

  saveProfile(
    rawName: string,
    speechMode?: ChildSpeechMode,
    photoDataUrl?: string | null
  ): SaveChildProfileResult {
    const check = ChildProfileStore.validateName(rawName);
    if (!check.valid) {
      return { ok: false, error: check.error, profile: this.getProfile() };
    }

    const prev = this.profile;
    let nextPhoto: string | null = prev ? prev.photoDataUrl : null;
    if (photoDataUrl === null) {
      nextPhoto = null;
    } else if (typeof photoDataUrl === 'string') {
      nextPhoto = FamilyPhotoStore.isCustomPhotoUrl(photoDataUrl) ? photoDataUrl : null;
    }

    this.profile = {
      name: check.normalized,
      speechMode: speechMode ? ChildProfileStore.normalizeSpeechMode(speechMode) : this.getSpeechMode(),
      photoDataUrl: nextPhoto,
    };

    if (!this.persist()) {
      this.profile = prev;
      return {
        ok: false,
        error: 'Недостатньо локальної пам’яті браузера для збереження профілю.',
        profile: this.getProfile(),
      };
    }

    return { ok: true, error: null, profile: this.getProfile() };
  }

  setSpeechMode(mode: ChildSpeechMode): boolean {
    if (!this.profile) return false;
    const prev = this.profile;
    this.profile = { ...this.profile, speechMode: ChildProfileStore.normalizeSpeechMode(mode) };
    if (!this.persist()) {
      this.profile = prev;
      return false;
    }
    return true;
  }

  setPhoto(dataUrl: string): boolean {
    if (!this.profile || !FamilyPhotoStore.isCustomPhotoUrl(dataUrl)) {
      return false;
    }
    const prev = this.profile;
    this.profile = { ...this.profile, photoDataUrl: dataUrl };
    if (!this.persist()) {
      this.profile = prev;
      return false;
    }
    return true;
  }

  resetPhoto(): void {
    if (!this.profile || !this.profile.photoDataUrl) return;
    this.profile = { ...this.profile, photoDataUrl: null };
    this.persist();
  }

  clearProfile(): void {
    this.profile = null;
    this.persist();
  }

  getWordTask(): WordTask | null {
    return this.profile ? ChildProfileStore.buildWordTaskForName(this.profile.name) : null;
  }

  resolveImageSrc(defaultSrc: string, familyStore?: FamilyPhotoStore): string {
    if (ChildProfileStore.isChildPortraitSrc(defaultSrc)) {
      return this.profile?.photoDataUrl || CHILD_DEFAULT_SVG;
    }
    const store = familyStore || FamilyPhotoStore.getInstance();
    return store.resolveImageSrc(defaultSrc);
  }

  getEffectiveAllWordTasks(): WordTask[] {
    const base = LevelRepository.getAllWordTasks();
    const childTask = this.getWordTask();
    return childTask ? [...base, childTask] : base;
  }

  getEffectiveWordsForRound(roundNumber: number): WordTask[] {
    const base = LevelRepository.getWordsForRound(roundNumber);
    const childTask = this.getWordTask();
    return childTask && childTask.roundNumber === roundNumber ? [...base, childTask] : base;
  }

  getEffectiveWordsForTheme(themeId: string): WordTask[] {
    const base = LevelRepository.getWordsForTheme(themeId);
    const childTask = this.getWordTask();
    if (childTask && (!themeId || themeId === 'all' || themeId === childTask.themeId)) {
      return [...base, childTask];
    }
    return base;
  }

  countUnlockedInTasks(tasks: readonly WordTask[], isUnlocked: (word: string) => boolean): number {
    let count = 0;
    for (const task of tasks) {
      if (isUnlocked(task.targetWord)) count++;
    }
    return count;
  }
}
