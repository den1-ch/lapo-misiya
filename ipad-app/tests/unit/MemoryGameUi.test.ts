import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { ChildProfileStore } from '../../src/data/ChildProfileStore';
import { LevelRepository } from '../../src/data/LevelRepository';
import { MemoryPreferences } from '../../src/data/MemoryPreferences';
import { ProgressManager } from '../../src/data/ProgressManager';
import {
  playMemoryMatchCelebration,
  speakMemoryWordReading,
  speakMemoryWordWhole,
} from '../../src/engine/MemoryAudioDirector';
import { MemoryCardEntity } from '../../src/engine/MemoryGameEngine';
import { MemoryGameScreen } from '../../src/screens/MemoryGameScreen';
import { AppContext, ScreenId } from '../../src/screens/ScreenRouter';
import { MemoryCardView } from '../../src/views/MemoryCardView';
import { MemorySettingsSection } from '../../src/views/MemorySettingsSection';
import {
  buildStorybookHotspotsHtml,
  STORYBOOK_STATIONS,
  STORYBOOK_TOD_THEMES,
} from '../../src/views/StorybookValleyScene';

function makeMockContext(progressManager: ProgressManager, navigateSpy = vi.fn()): AppContext {
  const soundManager = {
    playPop: vi.fn(),
    playVoice: vi.fn(),
    playEffect: vi.fn(),
    playEffectPitched: vi.fn(),
    playSequence: vi.fn((steps: Array<{ onStepStart?: (() => void) | null }>, onComplete?: () => void) => {
      for (const s of steps) {
        s.onStepStart?.();
      }
      onComplete?.();
    }),
    speakCustomWord: vi.fn((_w: string, _m: string, onDone?: () => void) => onDone?.()),
    pickRandomPraiseId: vi.fn(() => 'snd_praise'),
    cancelPendingSequences: vi.fn(),
    stopLoop: vi.fn(),
    stopAll: vi.fn(),
  } as unknown as SoundManager;

  return {
    soundManager,
    progressManager,
    confetti: { burst: vi.fn(), burstTheme: vi.fn(), burstAt: vi.fn() } as unknown as AppContext['confetti'],
    bubbleParty: {
      startParty: vi.fn((cb?: () => void) => cb?.()),
      stopParty: vi.fn(),
    } as unknown as AppContext['bubbleParty'],
    navigate: navigateSpy,
    openParentGate: vi.fn(),
  };
}

describe('Memory Web UI (Рівень 3 + Рівень 4)', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    MemoryPreferences.resetInstanceForTesting();
    ChildProfileStore.resetInstanceForTesting();
    document.body.innerHTML = '<div id="stage"></div>';
  });

  afterEach(() => {
    vi.useRealTimers();
    MemoryPreferences.resetInstanceForTesting();
    ChildProfileStore.resetInstanceForTesting();
    document.body.innerHTML = '';
  });

  it('StorybookValleyScene містить станцію Пам’ять і 3 пори доби без зовнішніх URL (Kids Policy)', () => {
    const hotspotsHtml = buildStorybookHotspotsHtml();
    expect(hotspotsHtml).toContain('id="sb-station-memory"');
    expect(hotspotsHtml).toContain('Пам’ять');
    expect(hotspotsHtml).not.toContain('http://');
    expect(hotspotsHtml).not.toContain('https://');
    const memStation = STORYBOOK_STATIONS.find((s) => s.key === 'memory');
    expect(memStation?.title).toBe('Пам’ять');
    expect(Object.keys(STORYBOOK_TOD_THEMES)).toEqual(['morning', 'day', 'evening']);
  });

  it('MemorySettingsSection перемикає опцію «Озвучувати одразу»', () => {
    const prefs = MemoryPreferences.getInstance();
    const onChanged = vi.fn();
    const onPlayEffect = vi.fn();
    const section = new MemorySettingsSection(prefs, { onChanged, onPlayEffect });
    const el = section.createElement();
    document.body.appendChild(el);

    const btn = el.querySelector('#btn-toggle-memory-autospeak') as HTMLButtonElement;
    expect(btn.textContent).toContain('Спершу читаю сам');

    btn.click();
    expect(prefs.isAutoSpeakOnReveal()).toBe(true);
    expect(btn.textContent).toContain('Озвучувати одразу');
    expect(onPlayEffect).toHaveBeenCalledWith('snd_pop');
    expect(onChanged).toHaveBeenCalledTimes(1);

    btn.click();
    expect(prefs.isAutoSpeakOnReveal()).toBe(false);
  });

  it('MemoryCardView рендерить слово (з Букварними дугами і сусідньою кнопкою 🔊) та картинку', () => {
    const task = LevelRepository.getAllWordTasks()[0];
    const wordEntity: MemoryCardEntity = {
      index: 0,
      cardId: 'w0',
      pairId: task.targetWord,
      kind: 'word',
      task,
      state: 'closed',
    };
    const onCardTap = vi.fn();
    const onSpeakTap = vi.fn();
    const wordView = new MemoryCardView(wordEntity, task.imageSvg, { onCardTap, onSpeakTap });
    document.body.appendChild(wordView.slotEl);

    // Кнопка 🔊 сусідня (не вкладена всередину cardBtn!)
    expect(wordView.speakBtn).not.toBeNull();
    expect(wordView.cardBtn.contains(wordView.speakBtn!)).toBe(false);
    expect(wordView.slotEl.innerHTML).not.toContain('http://');

    wordView.cardBtn.click();
    expect(onCardTap).toHaveBeenCalledWith(0);

    wordView.speakBtn!.click();
    expect(onSpeakTap).toHaveBeenCalledWith(0);

    wordEntity.state = 'open';
    wordView.syncState();
    expect(wordView.slotEl.classList.contains('is-revealed')).toBe(true);
    wordView.highlightCharRange(0, 1);
    wordView.clearHighlight();
    wordView.playMismatchWobble();
    vi.advanceTimersByTime(400);
    wordView.playMatchBounce();

    wordEntity.state = 'matched';
    wordView.syncState();
    expect(wordView.slotEl.classList.contains('is-matched')).toBe(true);
    wordView.destroy();
  });

  it('MemoryGameScreen проводить повну партію: 6|8, озвучка, незбіг, +1 ⭐ за пару, BubbleParty та «Ще раз!»', () => {
    const pm = new ProgressManager();
    // Починаємо з 3 зірочок, щоб на 2-й парі (5-та зірочка) спрацювала BubbleParty!
    pm.addStar();
    pm.addStar();
    pm.addStar();

    const navigate = vi.fn();
    const ctx = makeMockContext(pm, navigate);
    const stage = document.getElementById('stage')!;
    const screen = new MemoryGameScreen(ctx);
    screen.mount(stage);

    expect(ctx.soundManager.playVoice).toHaveBeenCalledWith('prompt_memory');
    const slots = Array.from(stage.querySelectorAll('.memory-card-slot')) as HTMLDivElement[];
    expect(slots).toHaveLength(6);

    const byPair = new Map<string, HTMLDivElement[]>();
    for (const s of slots) {
      const pid = s.dataset.pairId!;
      byPair.set(pid, [...(byPair.get(pid) || []), s]);
    }
    const pairIds = Array.from(byPair.keys());

    // Вмикаємо автоозвучення для покриття гілки autoSpeakOnReveal
    MemoryPreferences.getInstance().setAutoSpeakOnReveal(true);

    // Незбіг
    const word0 = byPair.get(pairIds[0])!.find((el) => el.dataset.cardKind === 'word')!;
    const img1 = byPair.get(pairIds[1])!.find((el) => el.dataset.cardKind === 'image')!;
    (word0.querySelector('.memory-card-btn') as HTMLButtonElement).click();
    vi.advanceTimersByTime(300);
    (img1.querySelector('.memory-card-btn') as HTMLButtonElement).click();
    vi.advanceTimersByTime(300);
    expect(ctx.soundManager.playEffectPitched).toHaveBeenCalledWith('snd_wrong', 1.0, 0.35);
    vi.advanceTimersByTime(1500);

    // Збираємо всі 3 пари
    for (const pid of pairIds) {
      const pair = byPair.get(pid)!;
      const wSlot = pair.find((el) => el.dataset.cardKind === 'word')!;
      const iSlot = pair.find((el) => el.dataset.cardKind === 'image')!;
      (wSlot.querySelector('.memory-card-btn') as HTMLButtonElement).click();
      vi.advanceTimersByTime(260);
      (wSlot.querySelector('.memory-speak-btn') as HTMLButtonElement).click();
      (iSlot.querySelector('.memory-card-btn') as HTMLButtonElement).click();
      vi.advanceTimersByTime(260);
    }

    expect(pm.getStars()).toBe(6);
    expect(ctx.bubbleParty.startParty).toHaveBeenCalledTimes(1);
    expect(stage.querySelector('#memory-win-overlay')?.classList.contains('hidden')).toBe(false);

    // Перевірка кнопки Тосі, перемикача 8 карток, «Ще раз!» і повернення в Долину
    (stage.querySelector('#btn-memory-mascot') as HTMLButtonElement).click();
    (stage.querySelector('#btn-memory-replay') as HTMLButtonElement).click();
    expect(stage.querySelector('#memory-win-overlay')?.classList.contains('hidden')).toBe(true);

    (stage.querySelector('#btn-memory-size-8') as HTMLButtonElement).click();
    expect(stage.querySelectorAll('.memory-card-slot')).toHaveLength(8);
    (stage.querySelector('#btn-memory-size-6') as HTMLButtonElement).click();
    expect(stage.querySelectorAll('.memory-card-slot')).toHaveLength(6);

    (stage.querySelector('#btn-home') as HTMLButtonElement).click();
    expect(navigate).toHaveBeenCalledWith(ScreenId.VALLEY);
    screen.destroy();
  });

  it('MemoryAudioDirector підтримує кастомне ім’я дитини (ChildProfileStore) і звичайні слова', () => {
    const pm = new ProgressManager();
    const ctx = makeMockContext(pm);
    const childStore = ChildProfileStore.getInstance();
    childStore.saveProfile('МАРІЧКА', 'auto', null);
    const customTask = childStore.getEffectiveAllWordTasks().find((t) => ChildProfileStore.isCustomChildTask(t))!;

    speakMemoryWordWhole(ctx.soundManager, customTask, 'auto');
    expect(ctx.soundManager.speakCustomWord).toHaveBeenCalledWith('МАРІЧКА', 'auto');

    const onHi = vi.fn();
    const onClr = vi.fn();
    speakMemoryWordReading(ctx.soundManager, customTask, 'auto', true, onHi, onClr, () => false);
    expect(onHi).toHaveBeenCalledWith(0, 6);
    expect(onClr).toHaveBeenCalled();

    const doneFinal = vi.fn();
    playMemoryMatchCelebration(ctx.soundManager, customTask, 'auto', true, () => false, doneFinal);
    expect(doneFinal).toHaveBeenCalledTimes(1);

    const doneMid = vi.fn();
    playMemoryMatchCelebration(ctx.soundManager, customTask, 'auto', false, () => false, doneMid);
    expect(doneMid).toHaveBeenCalledTimes(1);
  });
});
