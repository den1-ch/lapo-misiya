/**
 * Офлайн-озвучка довільного імені дитини (Рівень 2 — audio/):
 * 1. Режим 'auto' (Пріоритет 1): локальний `uk-UA` голос `window.speechSynthesis` (без англійського акценту!)
 *    із безпечними watchdog-таймерами на старт (~450 мс) і завершення (захист від зависання Safari).
 * 2. Пріоритет 2 (або режим 'syllables'): 100% офлайн-фолбек — плавне складове прочитання через
 *    `LevelRepository.computeWordReadingChunks(word)` студійним голосом Тосі (`Achird` .wav/.m4a).
 * 3. Повністю поважає глобальний `mute` та гарантовано викликає `onComplete` за будь-яких умов.
 */

import { findStudioChildNameAudioId } from '../data/ChildNameAudioCatalog';
import { ChildSpeechMode } from '../data/ChildProfileStore';
import { LevelRepository } from '../data/LevelRepository';

export interface CustomWordStep {
  clipId: string | null;
  pauseAfterMs: number;
  onStepStart?: (() => void) | null;
}

export interface CustomWordSpeechHost {
  isMuted(): boolean;
  playSyllableSteps(
    steps: CustomWordStep[],
    onComplete?: (() => void) | null,
    onCancel?: (() => void) | null
  ): void;
}

export interface SpeechSynthLike {
  getVoices(): SpeechSynthesisVoice[];
  speak(utterance: SpeechSynthesisUtterance): void;
  cancel(): void;
  addEventListener?(type: string, listener: () => void): void;
}

export interface CustomWordSpeechOptions {
  startWatchdogMs?: number;
  getSpeechSynth?: () => SpeechSynthLike | null;
  createUtterance?: (text: string) => SpeechSynthesisUtterance;
}

export const DEFAULT_TTS_START_WATCHDOG_MS = 450;

export function formatWordForNaturalTts(word: string): string {
  const trimmed = (word || '').trim();
  if (!trimmed) return '';
  const chars = Array.from(trimmed);
  return chars[0].toLocaleUpperCase('uk-UA') + chars.slice(1).join('').toLocaleLowerCase('uk-UA');
}

export function isUkrainianVoiceLang(lang: string | undefined | null): boolean {
  if (!lang) return false;
  const normalized = lang.trim().toLowerCase().replace('_', '-');
  return normalized === 'uk' || normalized.startsWith('uk-');
}

export function computeEndWatchdogMs(word: string): number {
  const len = Array.from((word || '').trim()).length;
  return Math.max(2400, len * 480);
}

export class CustomWordSpeechEngine {
  private readonly host: CustomWordSpeechHost;
  private readonly startWatchdogMs: number;
  private readonly getSpeechSynth: () => SpeechSynthLike | null;
  private readonly createUtterance: (text: string) => SpeechSynthesisUtterance;

  private activeToken: number = 0;
  private ttsActive: boolean = false;
  private startTimerId: number | null = null;
  private endTimerId: number | null = null;
  private activeOnCancel: (() => void) | null = null;
  private cachedVoices: SpeechSynthesisVoice[] = [];
  private voicesListenerBound: boolean = false;
  private availabilityListeners: Set<() => void> = new Set();

  constructor(host: CustomWordSpeechHost, options?: CustomWordSpeechOptions) {
    this.host = host;
    this.startWatchdogMs = options?.startWatchdogMs ?? DEFAULT_TTS_START_WATCHDOG_MS;
    this.getSpeechSynth =
      options?.getSpeechSynth ??
      (() => (typeof window !== 'undefined' && 'speechSynthesis' in window ? window.speechSynthesis : null));
    this.createUtterance =
      options?.createUtterance ??
      ((text: string) => new SpeechSynthesisUtterance(text));
    this.refreshVoices();
  }

  private bindVoicesChangedListener(synth: SpeechSynthLike): void {
    if (this.voicesListenerBound) return;
    this.voicesListenerBound = true;
    try {
      if (typeof synth.addEventListener === 'function') {
        synth.addEventListener('voiceschanged', () => {
          this.refreshVoices();
          this.availabilityListeners.forEach((cb) => cb());
        });
      }
    } catch {
      // Старіші версії WebKit можуть не підтримувати addEventListener на speechSynthesis
    }
  }

  refreshVoices(): SpeechSynthesisVoice[] {
    const synth = this.getSpeechSynth();
    if (!synth || typeof synth.getVoices !== 'function') {
      this.cachedVoices = [];
      return this.cachedVoices;
    }
    this.bindVoicesChangedListener(synth);
    try {
      const voices = synth.getVoices();
      if (Array.isArray(voices) && voices.length > 0) {
        this.cachedVoices = voices;
      } else if (Array.isArray(voices)) {
        this.cachedVoices = voices;
      }
    } catch {
      this.cachedVoices = [];
    }
    return this.cachedVoices;
  }

  onAvailabilityChanged(listener: () => void): () => void {
    this.availabilityListeners.add(listener);
    return () => {
      this.availabilityListeners.delete(listener);
    };
  }

  findLocalUkrainianVoice(): SpeechSynthesisVoice | null {
    const voices = this.refreshVoices();
    const ukVoices = voices.filter((v) => v && isUkrainianVoiceLang(v.lang));
    if (ukVoices.length === 0) return null;
    const localVoice = ukVoices.find((v) => v.localService !== false);
    return localVoice || ukVoices[0];
  }

  isLocalUkrainianTtsAvailable(): boolean {
    if (typeof SpeechSynthesisUtterance === 'undefined' && this.createUtterance === undefined) {
      return false;
    }
    return this.findLocalUkrainianVoice() !== null;
  }

  willUseLocalTts(speechMode: ChildSpeechMode): boolean {
    return speechMode === 'auto' && this.isLocalUkrainianTtsAvailable();
  }

  buildSyllableFallbackSteps(word: string): CustomWordStep[] {
    const normalized = (word || '').trim().toLocaleUpperCase('uk-UA');
    const chunks = LevelRepository.computeWordReadingChunks(normalized);
    return chunks.map((chunk, idx) => ({
      clipId: chunk.audioId,
      pauseAfterMs: idx === chunks.length - 1 ? 120 : 85,
      onStepStart: null,
    }));
  }

  private clearTimers(): void {
    if (this.startTimerId !== null) {
      clearTimeout(this.startTimerId);
      this.startTimerId = null;
    }
    if (this.endTimerId !== null) {
      clearTimeout(this.endTimerId);
      this.endTimerId = null;
    }
  }

  stop(): void {
    this.activeToken += 1;
    this.clearTimers();
    const wasActive = this.ttsActive;
    this.ttsActive = false;
    const onCancel = this.activeOnCancel;
    this.activeOnCancel = null;
    if (wasActive) {
      const synth = this.getSpeechSynth();
      try {
        synth?.cancel();
      } catch {
        // Ігноруємо помилку скасування TTS
      }
      if (onCancel) onCancel();
    }
  }

  private speakViaSyllables(
    normalizedWord: string,
    onComplete?: (() => void) | null,
    onCancel?: (() => void) | null
  ): void {
    const steps = this.buildSyllableFallbackSteps(normalizedWord);
    if (steps.length === 0) {
      if (onComplete) onComplete();
      return;
    }
    this.host.playSyllableSteps(steps, onComplete || null, onCancel || null);
  }

  speak(
    word: string,
    speechMode: ChildSpeechMode,
    onComplete?: (() => void) | null,
    onCancel?: (() => void) | null
  ): void {
    this.stop();
    const normalized = (word || '').trim().toLocaleUpperCase('uk-UA');
    if (!normalized || this.host.isMuted()) {
      if (onComplete) onComplete();
      return;
    }

    if (speechMode === 'auto') {
      const studioClipId = findStudioChildNameAudioId(normalized);
      if (studioClipId) {
        this.host.playSyllableSteps(
          [{ clipId: studioClipId, pauseAfterMs: 120, onStepStart: null }],
          onComplete || null,
          onCancel || null
        );
        return;
      }
    }

    const synth = this.getSpeechSynth();
    const ukVoice = speechMode === 'auto' ? this.findLocalUkrainianVoice() : null;
    if (speechMode !== 'auto' || !synth || !ukVoice) {
      this.speakViaSyllables(normalized, onComplete, onCancel);
      return;
    }

    let utterance: SpeechSynthesisUtterance;
    try {
      utterance = this.createUtterance(formatWordForNaturalTts(normalized));
    } catch {
      this.speakViaSyllables(normalized, onComplete, onCancel);
      return;
    }

    const token = ++this.activeToken;
    this.ttsActive = true;
    this.activeOnCancel = onCancel || null;

    let started = false;
    let settled = false;

    const finishSuccess = (): void => {
      if (settled || token !== this.activeToken) return;
      settled = true;
      this.ttsActive = false;
      this.activeOnCancel = null;
      this.clearTimers();
      if (onComplete) onComplete();
    };

    const fallbackToSyllables = (): void => {
      if (settled || token !== this.activeToken) return;
      settled = true;
      this.ttsActive = false;
      this.activeOnCancel = null;
      this.clearTimers();
      try {
        synth.cancel();
      } catch {
        // Ігноруємо
      }
      this.speakViaSyllables(normalized, onComplete, onCancel);
    };

    utterance.voice = ukVoice;
    utterance.lang = ukVoice.lang || 'uk-UA';
    utterance.rate = 0.88;
    utterance.pitch = 1.05;

    utterance.onstart = () => {
      if (settled || token !== this.activeToken) return;
      started = true;
      if (this.startTimerId !== null) {
        clearTimeout(this.startTimerId);
        this.startTimerId = null;
      }
      this.endTimerId = setTimeout(() => {
        try {
          synth.cancel();
        } catch {
          // Ігноруємо
        }
        finishSuccess();
      }, computeEndWatchdogMs(normalized)) as unknown as number;
    };

    utterance.onend = () => finishSuccess();
    utterance.onerror = () => {
      if (settled || token !== this.activeToken) return;
      if (!started) {
        fallbackToSyllables();
      } else {
        finishSuccess();
      }
    };

    this.startTimerId = setTimeout(() => {
      if (!started) {
        fallbackToSyllables();
      }
    }, this.startWatchdogMs) as unknown as number;

    try {
      synth.cancel();
      synth.speak(utterance);
    } catch {
      fallbackToSyllables();
    }
  }
}
