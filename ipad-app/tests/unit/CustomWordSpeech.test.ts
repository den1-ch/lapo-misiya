import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  computeEndWatchdogMs,
  CustomWordSpeechEngine,
  CustomWordStep,
  formatWordForNaturalTts,
  isUkrainianVoiceLang,
  SpeechSynthLike,
} from '../../src/audio/CustomWordSpeechEngine';
import { SoundManager } from '../../src/audio/SoundManager';
import {
  CHILD_NAME_STUDIO_AUDIO,
  findStudioChildNameAudioId,
  hasStudioChildNameAudio,
} from '../../src/data/ChildNameAudioCatalog';
import { ChildProfileStore } from '../../src/data/ChildProfileStore';
import { LevelRepository } from '../../src/data/LevelRepository';
import { computeWordBoardLayout } from '../../src/engine/WordBoardLayout';
import {
  playWordBuilderPrompt,
  playWordBuilderSynthesis,
  playWordBuilderWrongHint,
} from '../../src/engine/WordTaskAudioDirector';

interface MockUtterance {
  text: string;
  lang: string;
  voice: SpeechSynthesisVoice | null;
  rate: number;
  pitch: number;
  onstart: (() => void) | null;
  onend: (() => void) | null;
  onerror: (() => void) | null;
}

function makeVoice(lang: string, name: string, localService: boolean = true): SpeechSynthesisVoice {
  return {
    lang,
    name,
    localService,
    default: false,
    voiceURI: name,
  } as SpeechSynthesisVoice;
}

function createFakeSynth(voices: SpeechSynthesisVoice[]) {
  const spoken: MockUtterance[] = [];
  let cancelCount = 0;
  let currentVoices = voices.slice();
  const listeners = new Map<string, Array<() => void>>();

  const synth: SpeechSynthLike = {
    getVoices: () => currentVoices,
    speak: (utt: SpeechSynthesisUtterance) => {
      spoken.push(utt as unknown as MockUtterance);
    },
    cancel: () => {
      cancelCount += 1;
    },
    addEventListener: (type: string, cb: () => void) => {
      const arr = listeners.get(type) || [];
      arr.push(cb);
      listeners.set(type, arr);
    },
  };

  return {
    synth,
    spoken,
    getCancelCount: () => cancelCount,
    setVoices: (next: SpeechSynthesisVoice[]) => {
      currentVoices = next.slice();
      (listeners.get('voiceschanged') || []).forEach((cb) => cb());
    },
  };
}

function createMockUtterance(text: string): SpeechSynthesisUtterance {
  return {
    text,
    lang: '',
    voice: null,
    rate: 1,
    pitch: 1,
    onstart: null,
    onend: null,
    onerror: null,
  } as unknown as SpeechSynthesisUtterance;
}

describe('CustomWordSpeechEngine (TTS-каскад, watchdog-фолбек, режим syllables, mute)', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('коректно форматує слово у Title Case для TTS та розпізнає мову uk / uk-UA', () => {
    expect(formatWordForNaturalTts('МАРІЧКА')).toBe('Марічка');
    expect(formatWordForNaturalTts('  соня ')).toBe('Соня');
    expect(formatWordForNaturalTts('')).toBe('');
    expect(isUkrainianVoiceLang('uk-UA')).toBe(true);
    expect(isUkrainianVoiceLang('uk_UA')).toBe(true);
    expect(isUkrainianVoiceLang('uk')).toBe(true);
    expect(isUkrainianVoiceLang('en-US')).toBe(false);
    expect(isUkrainianVoiceLang('')).toBe(false);
    expect(computeEndWatchdogMs('СОНЯ')).toBe(2400);
    expect(computeEndWatchdogMs('МАРІЧКА')).toBe(7 * 480);
  });

  it('використовує локальний uk-UA TTS у режимі auto та ігнорує англійські голоси', () => {
    const fake = createFakeSynth([
      makeVoice('en-US', 'Samantha', true),
      makeVoice('uk-UA', 'Lesya', true),
    ]);
    const playedSyllables: CustomWordStep[][] = [];
    const engine = new CustomWordSpeechEngine(
      {
        isMuted: () => false,
        playSyllableSteps: (steps, onComplete) => {
          playedSyllables.push(steps);
          onComplete?.();
        },
      },
      { getSpeechSynth: () => fake.synth, createUtterance: createMockUtterance, startWatchdogMs: 450 }
    );

    expect(engine.isLocalUkrainianTtsAvailable()).toBe(true);
    expect(engine.willUseLocalTts('auto')).toBe(true);
    expect(engine.willUseLocalTts('syllables')).toBe(false);

    const onComplete = vi.fn();
    engine.speak('ОЛЕСЯ', 'auto', onComplete);

    expect(fake.spoken.length).toBe(1);
    expect(fake.spoken[0].text).toBe('Олеся');
    expect(fake.spoken[0].voice?.name).toBe('Lesya');
    expect(playedSyllables.length).toBe(0);

    fake.spoken[0].onstart?.();
    fake.spoken[0].onend?.();
    expect(onComplete).toHaveBeenCalledTimes(1);

    // Пріоритет 0: для імен каталогу (МАРІЧКА тощо) одразу грається студійний кліп Achird
    const onStudio = vi.fn();
    engine.speak('МАРІЧКА', 'auto', onStudio);
    expect(fake.spoken.length).toBe(1);
    expect(playedSyllables.length).toBe(1);
    expect(playedSyllables[0].map((s) => s.clipId)).toEqual(['name_marichka']);
    expect(onStudio).toHaveBeenCalledTimes(1);
    expect(Object.keys(CHILD_NAME_STUDIO_AUDIO).length).toBe(30);
    expect(findStudioChildNameAudioId('марічка')).toBe('name_marichka');
    expect(hasStudioChildNameAudio('МАКСИМ')).toBe(true);
    expect(hasStudioChildNameAudio('ОЛЕСЯ')).toBe(false);
    for (const catalogName of Object.keys(CHILD_NAME_STUDIO_AUDIO)) {
      expect(ChildProfileStore.validateName(catalogName).valid).toBe(true);
    }
  });

  it('переходить на склади Achird при відсутності uk-UA голосу (без англійського акценту)', () => {
    const fake = createFakeSynth([makeVoice('en-US', 'Samantha', true)]);
    const playedSyllables: CustomWordStep[][] = [];
    const engine = new CustomWordSpeechEngine(
      {
        isMuted: () => false,
        playSyllableSteps: (steps, onComplete) => {
          playedSyllables.push(steps);
          onComplete?.();
        },
      },
      { getSpeechSynth: () => fake.synth, createUtterance: createMockUtterance }
    );

    expect(engine.isLocalUkrainianTtsAvailable()).toBe(false);
    expect(engine.willUseLocalTts('auto')).toBe(false);

    const onComplete = vi.fn();
    engine.speak('КІРА', 'auto', onComplete);
    expect(fake.spoken.length).toBe(0);
    expect(playedSyllables.length).toBe(1);
    expect(playedSyllables[0].map((s) => s.clipId)).toEqual(['snd_ki', 'snd_ra']);
    expect(onComplete).toHaveBeenCalledTimes(1);

    // Коли з'являється uk-UA голос на voiceschanged — статус оновлюється
    const listener = vi.fn();
    const unsub = engine.onAvailabilityChanged(listener);
    fake.setVoices([makeVoice('uk-UA', 'Lesya', true)]);
    expect(listener).toHaveBeenCalledTimes(1);
    expect(engine.isLocalUkrainianTtsAvailable()).toBe(true);
    unsub();
  });

  it('спрацьовує start-watchdog (~450 мс) і фолбечить на склади, якщо Safari не запустив TTS', () => {
    const fake = createFakeSynth([makeVoice('uk-UA', 'Lesya', true)]);
    const playedSyllables: CustomWordStep[][] = [];
    const engine = new CustomWordSpeechEngine(
      {
        isMuted: () => false,
        playSyllableSteps: (steps, onComplete) => {
          playedSyllables.push(steps);
          onComplete?.();
        },
      },
      { getSpeechSynth: () => fake.synth, createUtterance: createMockUtterance, startWatchdogMs: 450 }
    );

    const onComplete = vi.fn();
    engine.speak('ДАРИНКА', 'auto', onComplete);
    expect(fake.spoken.length).toBe(1);
    expect(playedSyllables.length).toBe(0);

    vi.advanceTimersByTime(460);
    expect(playedSyllables.length).toBe(1);
    expect(playedSyllables[0].map((s) => s.clipId)).toEqual(['snd_da', 'snd_ry', 'snd_n', 'snd_ka']);
    expect(onComplete).toHaveBeenCalledTimes(1);
  });

  it('спрацьовує end-watchdog і гарантовано викликає onComplete, якщо Safari не надіслав onend', () => {
    const fake = createFakeSynth([makeVoice('uk-UA', 'Lesya', true)]);
    const engine = new CustomWordSpeechEngine(
      {
        isMuted: () => false,
        playSyllableSteps: (_steps, onComplete) => onComplete?.(),
      },
      { getSpeechSynth: () => fake.synth, createUtterance: createMockUtterance, startWatchdogMs: 450 }
    );

    const onComplete = vi.fn();
    engine.speak('КІРА', 'auto', onComplete);
    fake.spoken[0].onstart?.();
    expect(onComplete).not.toHaveBeenCalled();

    vi.advanceTimersByTime(2500);
    expect(onComplete).toHaveBeenCalledTimes(1);
    // Повторний onend після watchdog ігнорується
    fake.spoken[0].onend?.();
    expect(onComplete).toHaveBeenCalledTimes(1);
  });

  it('обробляє режим syllables, onerror, глобальний mute та stop()/onCancel', () => {
    const fake = createFakeSynth([makeVoice('uk-UA', 'Lesya', true)]);
    let muted = false;
    const playedSyllables: CustomWordStep[][] = [];
    const engine = new CustomWordSpeechEngine(
      {
        isMuted: () => muted,
        playSyllableSteps: (steps, onComplete) => {
          playedSyllables.push(steps);
          onComplete?.();
        },
      },
      { getSpeechSynth: () => fake.synth, createUtterance: createMockUtterance, startWatchdogMs: 450 }
    );

    // Режим syllables ігнорує і студійний кліп, і TTS навіть коли uk-UA доступний
    const doneSyl = vi.fn();
    engine.speak('МАРІЧКА', 'syllables', doneSyl);
    expect(fake.spoken.length).toBe(0);
    expect(playedSyllables.length).toBe(1);
    expect(playedSyllables[0].map((s) => s.clipId)).toEqual(['snd_ma', 'snd_ri', 'snd_ch', 'snd_ka']);
    expect(doneSyl).toHaveBeenCalledTimes(1);

    // onerror до старту -> фолбек на склади
    const doneErr = vi.fn();
    engine.speak('КІРА', 'auto', doneErr);
    fake.spoken[0].onerror?.();
    expect(playedSyllables.length).toBe(2);
    expect(doneErr).toHaveBeenCalledTimes(1);

    // stop() під час активного TTS викликає onCancel і зупиняє synth
    const onCancel = vi.fn();
    engine.speak('ОЛЕСЯ', 'auto', vi.fn(), onCancel);
    engine.stop();
    expect(onCancel).toHaveBeenCalledTimes(1);

    // mute -> ні TTS, ні склади не грають, але onComplete гарантовано викликається
    muted = true;
    const doneMuted = vi.fn();
    engine.speak('МАРІЧКА', 'auto', doneMuted);
    expect(fake.spoken.length).toBe(2);
    expect(playedSyllables.length).toBe(2);
    expect(doneMuted).toHaveBeenCalledTimes(1);
  });
});

describe('WordTaskAudioDirector та WordBoardLayout (фінальне святкування без дублювання складів + 7–9 літер)', () => {
  it('не дублює склади у фінальному святкуванні при складовому режимі/фолбеку та промовляє слово при локальному TTS', () => {
    const childTask = ChildProfileStore.buildWordTaskForName('МАРІЧКА');
    const chunks = LevelRepository.computeWordReadingChunks('МАРІЧКА');
    const syllableSteps = chunks.map((c) => SoundManager.step(c.audioId, 180));

    // Випадок 1: складовий режим / фолбек (willUseLocalTts = false) -> speakCustomWord НЕ викликається вдруге!
    const speakSpy1 = vi.fn();
    const seqSpy1 = vi.fn((steps, onComplete) => {
      steps.forEach((s: { onStepStart?: (() => void) | null }) => s.onStepStart?.());
      onComplete?.();
    });
    const fakeSmNoTts = {
      pickRandomPraiseId: () => 'snd_praise',
      willUseLocalTtsForCustomWord: () => false,
      playSequence: seqSpy1,
      speakCustomWord: speakSpy1,
    } as unknown as SoundManager;

    const reveal1 = vi.fn();
    const done1 = vi.fn();
    playWordBuilderSynthesis(fakeSmNoTts, childTask, 'syllables', syllableSteps, reveal1, done1, () => false);
    expect(speakSpy1).not.toHaveBeenCalled();
    expect(seqSpy1).toHaveBeenCalledTimes(1);
    expect(reveal1).toHaveBeenCalledTimes(1);
    expect(done1).toHaveBeenCalledTimes(1);

    // Випадок 2: локальний uk-UA TTS доступний (willUseLocalTts = true) -> склади -> reveal -> speakCustomWord -> tail!
    const speakSpy2 = vi.fn((_w, _m, onComplete) => onComplete?.());
    const seqSpy2 = vi.fn((_steps, onComplete) => onComplete?.());
    const fakeSmWithTts = {
      pickRandomPraiseId: () => 'snd_praise_2',
      willUseLocalTtsForCustomWord: () => true,
      playSequence: seqSpy2,
      speakCustomWord: speakSpy2,
    } as unknown as SoundManager;

    const reveal2 = vi.fn();
    const done2 = vi.fn();
    playWordBuilderSynthesis(fakeSmWithTts, childTask, 'auto', syllableSteps, reveal2, done2, () => false);
    expect(speakSpy2).toHaveBeenCalledTimes(1);
    expect(seqSpy2).toHaveBeenCalledTimes(2);
    expect(reveal2).toHaveBeenCalledTimes(1);
    expect(done2).toHaveBeenCalledTimes(1);

    // Промпт та підказка при помилці
    const promptDone = vi.fn();
    playWordBuilderPrompt(fakeSmWithTts, childTask, 'auto', true, promptDone, () => false);
    expect(promptDone).toHaveBeenCalledTimes(1);
    playWordBuilderWrongHint(fakeSmWithTts, childTask, 'auto', () => false);
    expect(speakSpy2).toHaveBeenCalledTimes(3);
  });

  it('адаптивно вміщує 7–9 літер (8–10 плиток) на iPad 1112×834 і вузькому телефоні 375px без переповнення', () => {
    for (const vw of [1112, 768, 375]) {
      for (const nSlots of [3, 4, 6, 7, 8, 9]) {
        const m = computeWordBoardLayout(vw, nSlots, nSlots + 1);
        const totalSlotsWidth = nSlots * m.slotSize + (nSlots - 1) * m.slotGap;
        expect(totalSlotsWidth).toBeLessThanOrEqual(vw - 20);
        expect(m.slotSize).toBeGreaterThanOrEqual(32);
        expect(m.tileWidth).toBeGreaterThanOrEqual(48);
      }
    }
  });
});
