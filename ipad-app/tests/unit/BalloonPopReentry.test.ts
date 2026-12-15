import { afterEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';
import { BalloonPopScreen } from '../../src/screens/BalloonPopScreen';
import { AppContext, ScreenId, ScreenRouter } from '../../src/screens/ScreenRouter';
import { BubblePartyOverlay } from '../../src/views/BubblePartyOverlay';
import { ConfettiOverlay } from '../../src/views/ConfettiOverlay';
import { FOIL_PALETTES, FoilBalloonCanvas, FoilShape } from '../../src/views/FoilBalloonCanvas';
import { PuppyMascotCanvas } from '../../src/views/PuppyMascotCanvas';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => (map.has(k) ? map.get(k)! : null),
    setItem: (k, v) => void map.set(k, v),
  };
}

function stubCanvas2D() {
  const ctx2d = new Proxy(
    {
      setTransform: vi.fn(),
      clearRect: vi.fn(),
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
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx2d as unknown as CanvasRenderingContext2D);
}

function installStalledAudioContext(initialState: 'running' | 'suspended' | 'interrupted', stallResume: boolean) {
  const ctx = {
    state: initialState as string,
    destination: {},
    createBuffer: vi.fn(() => ({ duration: 0.01 }) as AudioBuffer),
    createBufferSource: vi.fn(() => ({
      buffer: null,
      loop: false,
      playbackRate: { value: 1 },
      onended: null as (() => void) | null,
      connect: vi.fn(),
      disconnect: vi.fn(),
      start: vi.fn(),
      stop: vi.fn(),
    })),
    createGain: vi.fn(() => ({ gain: { value: 1 }, connect: vi.fn(), disconnect: vi.fn() })),
    decodeAudioData: vi.fn(async () => ({ duration: 0.35 }) as AudioBuffer),
    resume: vi.fn(() => (stallResume ? new Promise<void>(() => {}) : Promise.resolve().then(() => { ctx.state = 'running'; }))),
    suspend: vi.fn(async () => { ctx.state = 'suspended'; }),
  };
  vi.stubGlobal('AudioContext', vi.fn(function () { return ctx; }));
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (String(url).includes('audio-manifest.json')) {
      return {
        ok: true,
        json: async () => ({
          prompt_balloon: { file: 'assets/audio/prompt_balloon.m4a', durationMs: 3745, isLoop: false, category: 'voice_prompt' },
        }),
      };
    }
    return { ok: true, arrayBuffer: async () => new ArrayBuffer(8) };
  }));
  return ctx;
}

describe('BalloonPopScreen (швидкий вихід/повторний вхід та стабільність Retina Canvas)', () => {
  const cleanupFns: Array<() => void> = [];

  afterEach(() => {
    while (cleanupFns.length > 0) cleanupFns.pop()?.();
    BalloonPopScreen.resetSessionIntro();
    document.body.innerHTML = '';
    vi.useRealTimers();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    Object.defineProperty(document, 'hidden', { configurable: true, value: false });
  });

  function setupApp(audioState: 'running' | 'suspended' | 'interrupted', stallResume: boolean) {
    stubCanvas2D();
    const audioCtx = installStalledAudioContext(audioState, stallResume);
    const origWinAdd = window.addEventListener.bind(window);
    const origDocAdd = document.addEventListener.bind(document);
    vi.spyOn(window, 'addEventListener').mockImplementation((t, fn, o) => {
      origWinAdd(t, fn, o);
      cleanupFns.push(() => window.removeEventListener(t, fn, o));
    });
    vi.spyOn(document, 'addEventListener').mockImplementation((t, fn, o) => {
      origDocAdd(t, fn, o);
      cleanupFns.push(() => document.removeEventListener(t, fn, o));
    });

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const router = new ScreenRouter(stage);
    const soundManager = new SoundManager();
    const progressManager = new ProgressManager(createMemoryStorage());
    const confetti = { burstAt: vi.fn() } as unknown as ConfettiOverlay;
    const bubbleParty = { startParty: vi.fn(), stopParty: vi.fn() } as unknown as BubblePartyOverlay;

    const appCtx: AppContext = {
      soundManager,
      progressManager,
      confetti,
      bubbleParty,
      navigate: (id) => router.navigate(id),
      openParentGate: vi.fn(),
    };
    router.setContext(appCtx);
    router.register(ScreenId.VALLEY, () => ({
      mount: (c) => { c.innerHTML = '<div id="valley-stub"></div>'; },
      destroy: vi.fn(),
    }));
    router.register(ScreenId.BALLOONS, (c) => new BalloonPopScreen(c));

    return { stage, router, soundManager, audioCtx };
  }

  function getVisibleBalloonsCount(stage: HTMLElement): number {
    const btns = Array.from(stage.querySelectorAll('button:not(.mascot-canvas-btn)')).filter((b) =>
      Boolean(b.querySelector('canvas'))
    ) as HTMLElement[];
    return btns.filter((b) => b.style.opacity === '1' && b.style.pointerEvents === 'auto').length;
  }

  it('при швидкому виході (🏠) посеред раунду та миттєвому повторному вході кульки з’являються автоматично без натискання Послухай', async () => {
    vi.useFakeTimers();
    const { stage, router, soundManager } = setupApp('running', false);
    await soundManager.init();
    const playSeqSpy = vi.spyOn(soundManager, 'playSequence');

    // 1-й вхід у Повітряні кульки (включає повний prompt_balloon)
    router.navigate(ScreenId.BALLOONS);
    await vi.advanceTimersByTimeAsync(40);
    expect(playSeqSpy).toHaveBeenCalledTimes(1);
    expect(playSeqSpy.mock.calls[0][0].some((s) => s.clipId === 'prompt_balloon')).toBe(true);
    expect(getVisibleBalloonsCount(stage)).toBe(0);

    // Швидкий вихід через 🏠 посеред раунду -> миттєвий повторний вхід
    (stage.querySelector('#btn-home') as HTMLButtonElement).click();
    expect(router.getCurrentScreenId()).toBe(ScreenId.VALLEY);

    router.navigate(ScreenId.BALLOONS);
    await vi.advanceTimersByTimeAsync(40);
    expect(playSeqSpy).toHaveBeenCalledTimes(2);
    // На повторному вході у тій самій сесії не повторює 3.75с prompt_balloon
    expect(playSeqSpy.mock.calls[1][0].some((s) => s.clipId === 'prompt_balloon')).toBe(false);

    // Через ~1.5с кульки автоматично з'являються без кліку на #btn-listen
    await vi.advanceTimersByTimeAsync(1500);
    expect(getVisibleBalloonsCount(stage)).toBe(3);

    router.navigate(ScreenId.VALLEY);
  });

  it('автоматично запускає кульки через intro-failsafe при suspended/interrupted AudioContext на Safari без кліку по Послухай', async () => {
    vi.useFakeTimers();
    const { stage, router, soundManager, audioCtx } = setupApp('running', false);
    await soundManager.init();

    // 1-й вхід -> швидкий вихід -> Safari переводить контекст у interrupted із завислим resume()
    router.navigate(ScreenId.BALLOONS);
    await vi.advanceTimersByTimeAsync(40);
    (stage.querySelector('#btn-home') as HTMLButtonElement).click();

    audioCtx.state = 'interrupted';
    audioCtx.resume.mockImplementation(() => new Promise<void>(() => {}));

    router.navigate(ScreenId.BALLOONS);
    await vi.advanceTimersByTimeAsync(40);
    expect(getVisibleBalloonsCount(stage)).toBe(0);
    expect(soundManager.isAudioBlocked()).toBe(true);

    // Запобіжний таймер (1600мс) самостійно скидає завислу послідовність і запускає кульки
    await vi.advanceTimersByTimeAsync(1700);
    expect(getVisibleBalloonsCount(stage)).toBe(3);

    router.navigate(ScreenId.VALLEY);
  });

  it('FoilBalloonCanvas і PuppyMascotCanvas не перевиділяють Retina-буфер під час CSS rotate/scale', () => {
    vi.stubGlobal('devicePixelRatio', 2);
    stubCanvas2D();
    const balloon = new FoilBalloonCanvas(212, 258);
    document.body.appendChild(balloon.rootEl);
    const balloonRectSpy = vi.spyOn(balloon.canvas, 'getBoundingClientRect').mockReturnValue({ width: 233, height: 275 } as DOMRect);
    balloon.configure('МА', FoilShape.HEART, FOIL_PALETTES[0]);
    balloonRectSpy.mockReturnValue({ width: 226, height: 269 } as DOMRect);
    balloon.updateStringPhase(1.2);
    expect([balloon.canvas.width, balloon.canvas.height]).toEqual([424, 516]);
    expect(balloonRectSpy).not.toHaveBeenCalled();

    const host = document.createElement('button');
    document.body.appendChild(host);
    const mascot = new PuppyMascotCanvas(108);
    mascot.mount(host);
    Object.defineProperty(mascot.canvas, 'clientWidth', { configurable: true, value: 108 });
    Object.defineProperty(mascot.canvas, 'clientHeight', { configurable: true, value: 108 });
    const mascotRectSpy = vi.spyOn(mascot.canvas, 'getBoundingClientRect').mockReturnValue({ width: 126, height: 91 } as DOMRect);
    mascot.celebrate(500);
    mascot.destroy();
    expect([mascot.canvas.width, mascot.canvas.height]).toEqual([216, 216]);
    expect(mascotRectSpy).not.toHaveBeenCalled();
  });
});
