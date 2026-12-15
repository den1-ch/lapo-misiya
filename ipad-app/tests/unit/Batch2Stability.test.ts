import { afterEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';
import { GameSessionRules } from '../../src/ports/FeedbackPorts';
import { AppContext, ScreenId } from '../../src/screens/ScreenRouter';
import { StickerBookScreen } from '../../src/screens/StickerBookScreen';
import { SyllableBridgeScreen } from '../../src/screens/SyllableBridgeScreen';
import { SyllableTrainScreen } from '../../src/screens/SyllableTrainScreen';
import { WordBuilderScreen } from '../../src/screens/WordBuilderScreen';
import { BubblePartyOverlay } from '../../src/views/BubblePartyOverlay';
import { ConfettiOverlay } from '../../src/views/ConfettiOverlay';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => (map.has(k) ? map.get(k)! : null),
    setItem: (k, v) => void map.set(k, v),
  };
}

function makeCanvas2dStub() {
  return new Proxy(
    {
      setTransform: vi.fn(),
      clearRect: vi.fn(),
      fillRect: vi.fn(),
      createLinearGradient: () => ({ addColorStop: () => {} }),
      createRadialGradient: () => ({ addColorStop: () => {} }),
      measureText: (t: string) => ({ width: t.length * 10 }),
      roundRect: vi.fn(),
    } as Record<string, unknown>,
    {
      get(target, prop: string) {
        if (prop in target) return target[prop];
        return () => {};
      },
    }
  );
}

function installManualRaf() {
  let now = 1000;
  let nextId = 1;
  const pending = new Map<number, (ts: number) => void>();
  vi.spyOn(performance, 'now').mockImplementation(() => now);
  vi.stubGlobal('requestAnimationFrame', (cb: (ts: number) => void) => {
    const id = nextId++;
    pending.set(id, cb);
    return id;
  });
  vi.stubGlobal('cancelAnimationFrame', (id: number) => {
    pending.delete(id);
  });
  return {
    pending,
    stepFrame(dtMs = 16) {
      const batch = Array.from(pending.entries());
      pending.clear();
      now += dtMs;
      for (const [, cb] of batch) cb(now);
    },
    drain(maxFrames = 120) {
      for (let i = 0; i < maxFrames && pending.size > 0; i++) {
        const batch = Array.from(pending.entries());
        pending.clear();
        now += 16;
        for (const [, cb] of batch) cb(now);
      }
    },
    advance(ms: number) {
      now += ms;
    },
  };
}

function createMockAppContext() {
  const soundManager = {
    playEffect: vi.fn(),
    playEffectPitched: vi.fn(),
    playVoice: vi.fn(),
    playSound: vi.fn(),
    playLoop: vi.fn(),
    stopLoop: vi.fn(),
    cancelPendingSequences: vi.fn(),
    pickRandomPraiseId: vi.fn(() => 'snd_praise_1'),
    playSequence: vi.fn((_steps: unknown[], onComplete?: (() => void) | null) => {
      onComplete?.();
    }),
  } as unknown as SoundManager;

  const progressManager = new ProgressManager(createMemoryStorage());
  const confetti = { burstAt: vi.fn(), burst: vi.fn(), burstTheme: vi.fn() } as unknown as ConfettiOverlay;
  const bubbleParty = { startParty: vi.fn(), stopParty: vi.fn() } as unknown as BubblePartyOverlay;

  const ctx: AppContext = {
    soundManager,
    progressManager,
    confetti,
    bubbleParty,
    navigate: vi.fn(),
    openParentGate: vi.fn(),
  };
  return { ctx, soundManager, progressManager, confetti, bubbleParty };
}

describe('Батч 2 стабільності: мультитач, pointercancel, таймери та Canvas-оверлеї (v5.18)', () => {
  const cleanups: Array<() => void> = [];

  afterEach(() => {
    while (cleanups.length > 0) cleanups.pop()?.();
    document.body.innerHTML = '';
    vi.useRealTimers();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('SyllableBridgeScreen: startRound() зупиняє loop і initRafId, setPointerCapture у try/catch, lostpointercapture завершує drag, а win onComplete перевіряє !isDestroyed', () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(
      makeCanvas2dStub() as unknown as CanvasRenderingContext2D
    );
    const raf = installManualRaf();
    const { ctx, soundManager, progressManager, bubbleParty } = createMockAppContext();

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const bridge = new SyllableBridgeScreen(ctx);
    cleanups.push(() => {
      bridge.destroy();
      raf.drain();
    });
    bridge.mount(stage);

    // 1. Раннє перемикання режиму до першого кадру скасовує initRafId і не запускає startRound двічі
    const playSeqSpy = soundManager.playSequence as ReturnType<typeof vi.fn>;
    const stopLoopSpy = soundManager.stopLoop as ReturnType<typeof vi.fn>;
    (stage.querySelector('#pill-mode-2') as HTMLButtonElement).click();
    expect(playSeqSpy).toHaveBeenCalledTimes(1);
    expect(stopLoopSpy).toHaveBeenCalledTimes(1);
    raf.stepFrame();
    expect(playSeqSpy).toHaveBeenCalledTimes(1);

    // 2. setPointerCapture може кинути виняток (Safari/синтетична подія) — drag все одно стартує
    const pickup = stage.querySelector('#pickup-cargo')!.parentElement as HTMLDivElement;
    const playLayer = pickup.parentElement as HTMLDivElement;
    const speech = stage.querySelector('#pickup-speech') as HTMLDivElement;
    vi.spyOn(playLayer, 'getBoundingClientRect').mockReturnValue({ left: 0, top: 0, width: 1112, height: 834 } as DOMRect);
    vi.spyOn(pickup, 'getBoundingClientRect').mockReturnValue({ left: 200, top: 300, width: 210, height: 140 } as DOMRect);
    (playLayer as unknown as { setPointerCapture: (id: number) => void }).setPointerCapture = vi.fn(() => {
      throw new DOMException('InvalidStateError');
    });

    expect(() =>
      playLayer.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 5, clientX: 305, clientY: 370 }))
    ).not.toThrow();
    expect((soundManager.playLoop as ReturnType<typeof vi.fn>)).toHaveBeenCalledTimes(1);
    expect(speech.style.opacity).toBe('1');

    // 3. lostpointercapture коректно завершує drag і глушить активний луп
    const stopsBeforeLost = stopLoopSpy.mock.calls.length;
    playLayer.dispatchEvent(new PointerEvent('lostpointercapture', { pointerId: 5 }));
    expect(stopLoopSpy.mock.calls.length).toBe(stopsBeforeLost + 1);
    expect(speech.style.opacity).toBe('0');

    // 4. Мультитач-перемикання на «1 • Місток» під час активного перетягування зупиняє snd_*_loop
    playLayer.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 6, clientX: 305, clientY: 370 }));
    const stopsBeforeModeSwitch = stopLoopSpy.mock.calls.length;
    (stage.querySelector('#pill-mode-1') as HTMLButtonElement).click();
    expect(stopLoopSpy.mock.calls.length).toBe(stopsBeforeModeSwitch + 1);

    // 5. Якщо екран знищено до завершення win-послідовності — bubbleParty.startParty() не викликається
    while (progressManager.getStars() % 5 !== 4) progressManager.addStar();
    let capturedWinComplete: (() => void) | null = null;
    playSeqSpy.mockImplementation((_steps: unknown[], onComplete?: (() => void) | null) => {
      capturedWinComplete = onComplete || null;
    });
    const internalBridge = bridge as unknown as { activeBranch: number; targetBranch: number; handleBridgeArrival: () => void };
    internalBridge.activeBranch = internalBridge.targetBranch;
    internalBridge.handleBridgeArrival();
    expect(capturedWinComplete).not.toBeNull();

    bridge.destroy();
    capturedWinComplete!();
    expect(bubbleParty.startParty).not.toHaveBeenCalled();
  });

  it('SyllableTrainScreen: pointercancel повертає вагончик без snd_wrong/зчеплення, а win onComplete перевіряє !isDestroyed', () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(
      makeCanvas2dStub() as unknown as CanvasRenderingContext2D
    );
    const raf = installManualRaf();
    const { ctx, soundManager, progressManager, bubbleParty } = createMockAppContext();

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const train = new SyllableTrainScreen(ctx);
    cleanups.push(() => {
      train.destroy();
      raf.drain();
    });
    train.mount(stage);
    raf.stepFrame();

    const internalTrain = train as unknown as {
      wagons: Array<{ el: HTMLDivElement; option: { isCorrect: boolean } }>;
      roundSolved: boolean;
      wrongTries: number;
      completeCoupling: (w: unknown) => void;
    };
    const wrongWagon = internalTrain.wagons.find((w) => !w.option.isCorrect)!;
    const rightWagon = internalTrain.wagons.find((w) => w.option.isCorrect)!;

    // 1. pointercancel на хибному вагончику (без руху!) НЕ зараховує помилку snd_wrong
    wrongWagon.el.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 11, clientX: 200, clientY: 650 }));
    window.dispatchEvent(new PointerEvent('pointercancel', { pointerId: 11, clientX: 200, clientY: 650 }));
    expect(soundManager.playEffect).not.toHaveBeenCalledWith('snd_wrong');
    expect(internalTrain.wrongTries).toBe(0);
    expect(wrongWagon.el.style.transform).toBe('translate3d(0, 0, 0) rotate(0deg) scale(1)');

    // 2. pointercancel на правильному вагончику (без руху!) НЕ запускає зчеплення
    rightWagon.el.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 12, clientX: 400, clientY: 650 }));
    window.dispatchEvent(new PointerEvent('pointercancel', { pointerId: 12, clientX: 400, clientY: 650 }));
    expect(internalTrain.roundSolved).toBe(false);
    expect(soundManager.playEffect).not.toHaveBeenCalledWith('snd_snap');

    // 3. destroy() до завершення win-послідовності блокує запуск bubbleParty.startParty()
    while (progressManager.getStars() % 5 !== 4) progressManager.addStar();
    let capturedWinComplete: (() => void) | null = null;
    (soundManager.playSequence as ReturnType<typeof vi.fn>).mockImplementation(
      (_steps: unknown[], onComplete?: (() => void) | null) => {
        capturedWinComplete = onComplete || null;
      }
    );
    internalTrain.completeCoupling(rightWagon);
    expect(capturedWinComplete).not.toBeNull();

    train.destroy();
    capturedWinComplete!();
    expect(bubbleParty.startParty).not.toHaveBeenCalled();
  });

  it('WordBuilderScreen: обробляє pointercancel, скидає dragState у playWordPrompt(), скасовує initRafId/revival у startWordRound() і чистить таймер літери Ї у destroy()', () => {
    vi.useFakeTimers();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(
      makeCanvas2dStub() as unknown as CanvasRenderingContext2D
    );
    const raf = installManualRaf();
    const { ctx, soundManager } = createMockAppContext();
    const playSeqSpy = soundManager.playSequence as ReturnType<typeof vi.fn>;
    // Реальний SoundManager завершує playSequence асинхронно (після скидання replacingPrompt = false)
    let pendingPromptComplete: (() => void) | null = null;
    playSeqSpy.mockImplementation((_steps: unknown[], onComplete?: (() => void) | null) => {
      pendingPromptComplete = onComplete || null;
    });
    const finishPrompt = () => {
      const cb = pendingPromptComplete;
      pendingPromptComplete = null;
      cb?.();
    };

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const wb = new WordBuilderScreen(ctx);
    cleanups.push(() => {
      wb.destroy();
      raf.drain();
    });
    wb.mount(stage);

    // 1. Ранній вибір раунду до першого кадру скасовує initRafId (без подвійного startWordRound)
    const roundPills = Array.from(stage.querySelectorAll('#round-pills button')) as HTMLButtonElement[];
    expect(roundPills.length).toBeGreaterThanOrEqual(4);
    roundPills[3].click(); // Раунд 4 (містить ЇЖАК / ПОЇЗД)
    expect(playSeqSpy).toHaveBeenCalledTimes(1);
    raf.stepFrame();
    expect(playSeqSpy).toHaveBeenCalledTimes(1);

    const internalWb = wb as unknown as {
      roundTasks: Array<{ targetWord: string; imageSvg: string; wordAudioId: string; revivalAnim: string }>;
      taskIndex: number;
      tiles: Array<{ el: HTMLDivElement; letter: string; used: boolean }>;
      slotEls: HTMLButtonElement[];
      charImgEl: HTMLImageElement;
      filledFlags: boolean[];
      wrongTries: number;
      isPromptPlaying: boolean;
      dragState: { tile: { el: HTMLDivElement; letter: string; used: boolean }; pointerId: number } | null;
      startWordRound: () => void;
      placeTileIntoSlot: (tile: unknown, idx: number) => void;
    };

    // Обираємо слово з літерою 'Ї' у Раунді 4
    const yiIdx = internalWb.roundTasks.findIndex((t) => t.targetWord.includes('Ї'));
    expect(yiIdx).toBeGreaterThanOrEqual(0);
    internalWb.taskIndex = yiIdx;
    internalWb.startWordRound();
    raf.stepFrame();
    finishPrompt();
    expect(internalWb.isPromptPlaying).toBe(false);

    const firstLetter = Array.from(internalWb.roundTasks[yiIdx].targetWord)[0];
    const firstTile = internalWb.tiles.find((t) => t.letter === firstLetter)!;

    // 2. pointercancel на плитці повертає її назад без зарахування спроби/помилки
    firstTile.el.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 21, clientX: 250, clientY: 640 }));
    expect(internalWb.dragState).not.toBeNull();
    window.dispatchEvent(new PointerEvent('pointercancel', { pointerId: 21, clientX: 250, clientY: 640 }));
    expect(internalWb.filledFlags[0]).toBe(false);
    expect(internalWb.wrongTries).toBe(0);
    expect(firstTile.el.style.transform).toBe('translate3d(0, 0, 0) rotate(0deg) scale(1)');

    // 3. Мультитап по «🔊 Послухай» під час перетягування скидає dragState і не дає поставити заблоковану плитку
    firstTile.el.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 22, clientX: 250, clientY: 640 }));
    expect(internalWb.dragState).not.toBeNull();
    (stage.querySelector('#btn-listen') as HTMLButtonElement).click();
    expect(internalWb.dragState).toBeNull();
    expect(internalWb.isPromptPlaying).toBe(true);
    expect(firstTile.el.style.transform).toBe('translate3d(0, 0, 0) rotate(0deg) scale(1)');
    window.dispatchEvent(new PointerEvent('pointerup', { pointerId: 22, clientX: 250, clientY: 640 }));
    expect(internalWb.filledFlags[0]).toBe(false);

    // 4. Захист onUp при isPromptPlaying === true повертає плитку назад без постановки
    internalWb.dragState = {
      tile: firstTile,
      pointerId: 23,
      startX: 250,
      startY: 640,
      lastX: 250,
      lastMs: 1000,
      dx: 0,
      dy: 0,
      tiltDeg: 0,
      movedEnough: false,
    } as unknown as typeof internalWb.dragState;
    window.dispatchEvent(new PointerEvent('pointerup', { pointerId: 23, clientX: 250, clientY: 640 }));
    expect(internalWb.filledFlags[0]).toBe(false);
    expect(firstTile.el.style.transform).toBe('translate3d(0, 0, 0) rotate(0deg) scale(1)');

    // 5. startWordRound() скасовує активну анімацію оживлення charImgEl
    GameSessionRules.playElementRevival(internalWb.charImgEl, 'WARM_HEARTS');
    internalWb.startWordRound();
    finishPrompt();
    vi.advanceTimersByTime(1000);
    expect(internalWb.charImgEl.style.transform).toBe('none');

    // 6. Таймер масштабу літери 'Ї' у playWordSynthesis відстежується й очищається у destroy()
    let capturedSteps: Array<{ clipId: string | null; onStepStart?: () => void }> = [];
    playSeqSpy.mockImplementation((steps: Array<{ clipId: string | null; onStepStart?: () => void }>) => {
      capturedSteps = steps;
    });
    const targetChars = Array.from(internalWb.roundTasks[yiIdx].targetWord);
    const yiSlotIdx = targetChars.indexOf('Ї');
    for (let i = 0; i < targetChars.length; i++) {
      const tile = internalWb.tiles.find((t) => !t.used && t.letter === targetChars[i])!;
      internalWb.placeTileIntoSlot(tile, i);
    }
    const yiStep = capturedSteps.find((s) => s.clipId === 'snd_yi');
    expect(yiStep?.onStepStart).toBeDefined();
    yiStep!.onStepStart!();
    const yiSlotEl = internalWb.slotEls[yiSlotIdx];
    expect(yiSlotEl.style.transform).toBe('scale(1.28)');

    wb.destroy();
    vi.advanceTimersByTime(500);
    // Таймер був очищений у destroy(), тому transform не змінюється на scale(1) після знищення
    expect(yiSlotEl.style.transform).toBe('scale(1.28)');
  });

  it('StickerBookScreen: очищає таймери трясіння заблокованих карток при повторних тапах, зміні вкладок і destroy()', () => {
    vi.useFakeTimers();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(
      makeCanvas2dStub() as unknown as CanvasRenderingContext2D
    );
    const raf = installManualRaf();
    const { ctx, progressManager } = createMockAppContext();
    progressManager.unlockWordSticker('КІТ');

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const stickers = new StickerBookScreen(ctx);
    cleanups.push(() => {
      stickers.destroy();
      raf.drain();
    });
    stickers.mount(stage);

    const cards = Array.from(stage.querySelectorAll('#stickers-grid > button')) as HTMLButtonElement[];
    const lockedCard = cards.find((c) => c.textContent?.includes('🔒'))!;
    const unlockedCard = cards.find((c) => c.textContent?.includes('КІТ'))!;
    const lockedImg = lockedCard.querySelector('.sticker-img') as HTMLElement;
    const unlockedImg = unlockedCard.querySelector('.sticker-img') as HTMLElement;

    // 1. Повторний тап на заблоковану картку очищає попередні 110мс/220мс таймери трясіння
    lockedCard.click();
    expect(lockedImg.style.transform).toBe('translateX(-6px)');
    vi.advanceTimersByTime(80);
    lockedCard.click();
    expect(lockedImg.style.transform).toBe('translateX(-6px)');
    vi.advanceTimersByTime(40); // t=120мс: старий 110мс таймер уже мав би спрацювати, якби не був очищений
    expect(lockedImg.style.transform).toBe('translateX(-6px)');
    vi.advanceTimersByTime(80); // t=200мс (120мс від другого тапу): новий 110мс таймер спрацював
    expect(lockedImg.style.transform).toBe('translateX(6px)');
    vi.advanceTimersByTime(120); // t=320мс: новий 220мс таймер повернув у 0px
    expect(lockedImg.style.transform).toBe('translateX(0px)');

    // 2. destroy() очищає активні таймери трясіння і таймери оживлення розблокованих карток
    lockedCard.click();
    unlockedCard.click();
    expect(lockedImg.style.transform).toBe('translateX(-6px)');
    const unlockedTransformAtClick = unlockedImg.style.transform;
    expect(unlockedTransformAtClick).toBeTruthy();

    stickers.destroy();
    vi.advanceTimersByTime(1000);
    expect(lockedImg.style.transform).toBe('translateX(-6px)');
    expect(unlockedImg.style.transform).toBe(unlockedTransformAtClick);
  });

  it('ConfettiOverlay і BubblePartyOverlay коректно відновлюються та не блокують екран, коли getContext("2d") повертає null', () => {
    const raf = installManualRaf();
    const validCtx = makeCanvas2dStub();
    const getContextSpy = vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);

    // 1. ConfettiOverlay: при ctx === null ховає canvas, скидає unsubscribe і вміє перезапуститися після відновлення
    const confetti = new ConfettiOverlay();
    confetti.mount(document.body);
    confetti.burst();
    expect(confetti.canvas.style.display).toBe('block');

    raf.stepFrame();
    expect(confetti.canvas.style.display).toBe('none');
    expect(raf.pending.size).toBe(0);

    getContextSpy.mockReturnValue(validCtx as unknown as CanvasRenderingContext2D);
    confetti.burst();
    expect(confetti.canvas.style.display).toBe('block');
    raf.stepFrame();
    expect(validCtx.clearRect).toHaveBeenCalled();

    // 2. BubblePartyOverlay: при ctx === null викликає stopParty(true), ховає interactive canvas і викликає onFinished
    getContextSpy.mockReturnValue(null);
    const bubbleParty = new BubblePartyOverlay(confetti);
    bubbleParty.mount(document.body);
    const mockSm = { playSound: vi.fn() } as unknown as SoundManager;
    const onFinished = vi.fn();

    bubbleParty.startBubbleParty(mockSm, onFinished);
    expect(bubbleParty.canvas.style.display).toBe('block');

    raf.stepFrame();
    expect(bubbleParty.canvas.style.display).toBe('none');
    expect(onFinished).toHaveBeenCalledTimes(1);

    // Повторний старт після відновлення 2D-контексту працює коректно і завершується чисто
    getContextSpy.mockReturnValue(validCtx as unknown as CanvasRenderingContext2D);
    const onFinished2 = vi.fn();
    bubbleParty.startBubbleParty(mockSm, onFinished2);
    expect(bubbleParty.canvas.style.display).toBe('block');
    raf.stepFrame();
    expect(validCtx.fillRect).toHaveBeenCalled();
    bubbleParty.stopParty(true);
    expect(bubbleParty.canvas.style.display).toBe('none');
    expect(onFinished2).toHaveBeenCalledTimes(1);
    expect(ScreenId.VALLEY).toBe('valley');
  });
});
