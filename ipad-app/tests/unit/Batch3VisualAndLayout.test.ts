import { afterEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';
import { BalloonPopScreen } from '../../src/screens/BalloonPopScreen';
import { AppContext, ScreenId } from '../../src/screens/ScreenRouter';
import { StickerBookScreen } from '../../src/screens/StickerBookScreen';
import { StorybookValleyScreen } from '../../src/screens/StorybookValleyScreen';
import { SyllableBridgeScreen } from '../../src/screens/SyllableBridgeScreen';
import { BalloonSkyCanvas } from '../../src/views/BalloonSkyCanvas';
import { BridgeRiverCanvas } from '../../src/views/BridgeRiverCanvas';
import { HOME_ICON_SVG } from '../../src/views/HudIcons';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => (map.has(k) ? map.get(k)! : null),
    setItem: (k, v) => void map.set(k, v),
  };
}

function makeCanvas2dRecorder() {
  const ops: Array<{ op: string; args: number[] }> = [];
  const ctx = new Proxy(
    {
      setTransform: vi.fn(),
      clearRect: vi.fn(),
      fillRect: vi.fn(),
      beginPath: vi.fn(() => ops.push({ op: 'beginPath', args: [] })),
      moveTo: vi.fn((x: number, y: number) => ops.push({ op: 'moveTo', args: [x, y] })),
      arc: vi.fn((x: number, y: number, r: number, s: number, e: number) => ops.push({ op: 'arc', args: [x, y, r, s, e] })),
      fill: vi.fn(() => ops.push({ op: 'fill', args: [] })),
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
  return { ctx, ops };
}

function createFakeCtx(): AppContext {
  const sm = new SoundManager();
  vi.spyOn(sm, 'playVoice').mockImplementation(() => {});
  vi.spyOn(sm, 'playEffect').mockImplementation(() => {});
  vi.spyOn(sm, 'playEffectPitched').mockImplementation(() => {});
  vi.spyOn(sm, 'playLoop').mockImplementation(() => {});
  vi.spyOn(sm, 'stopLoop').mockImplementation(() => {});
  vi.spyOn(sm, 'playPop').mockImplementation(() => {});
  vi.spyOn(sm, 'playRandomPraise').mockImplementation(() => {});
  vi.spyOn(sm, 'cancelPendingSequences').mockImplementation(() => {});
  vi.spyOn(sm, 'playSequence').mockImplementation((_steps, onDone) => {
    if (onDone) onDone();
  });
  const pm = new ProgressManager(createMemoryStorage());
  return {
    soundManager: sm,
    progressManager: pm,
    confetti: { burstAt: vi.fn() } as unknown as AppContext['confetti'],
    bubbleParty: { startParty: vi.fn(), stopParty: vi.fn() } as unknown as AppContext['bubbleParty'],
    navigate: vi.fn(),
    openParentGate: vi.fn(),
  };
}

describe('Batch 3 (v5.19): візуальні виправлення, геометрія мосту та синхронна іконка Додому', () => {
  afterEach(() => {
    StorybookValleyScreen.resetSessionTimeOfDay();
    BalloonPopScreen.resetSessionIntro();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    document.body.innerHTML = '';
  });

  it('StorybookValleyScreen: вечірній режим одразу вмикає вечірню панораму, ховає сонце, показує місяць і зберігає вибір у сесії', () => {
    const rec = makeCanvas2dRecorder();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(rec.ctx as unknown as CanvasRenderingContext2D);
    vi.spyOn(Date.prototype, 'getHours').mockReturnValue(21);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const valley = new StorybookValleyScreen(createFakeCtx());
    valley.mount(stage);

    expect(stage.querySelector('#sb-bg-evening')?.classList.contains('is-active')).toBe(true);
    expect(stage.querySelector('#sbSunGroup')?.getAttribute('display')).toBe('none');
    expect(stage.querySelector('#sbMoonGroup')?.getAttribute('display')).toBe('inline');
    expect(stage.querySelector('.sb-valley-viewport')?.classList.contains('tod-evening')).toBe(true);
    expect(stage.querySelector('.sb-top-hud')?.classList.contains('tod-evening')).toBe(true);

    // Перемикаємо на 🌅 Ранок і монтуємо повторно — ручний вибір сесії має зберегтися!
    (stage.querySelector('#btn-time-of-day') as HTMLButtonElement).click();
    expect(stage.querySelector('#sb-bg-morning')?.classList.contains('is-active')).toBe(true);
    expect(stage.querySelector('#sbSunGroup')?.getAttribute('display')).toBe('inline');
    expect(stage.querySelector('#sbMoonGroup')?.getAttribute('display')).toBe('none');
    expect(stage.querySelector('.sb-valley-viewport')?.classList.contains('tod-evening')).toBe(false);
    expect(stage.querySelector('.sb-top-hud')?.classList.contains('tod-evening')).toBe(false);

    valley.destroy();
    const valley2 = new StorybookValleyScreen(createFakeCtx());
    valley2.mount(stage);
    expect(stage.querySelector('#btn-time-of-day')?.textContent).toContain('Ранок');
    expect(stage.querySelector('#sbMoonGroup')?.getAttribute('display')).toBe('none');
    expect(stage.querySelector('#sbSunGroup')?.getAttribute('display')).toBe('inline');
    valley2.destroy();
  });

  it('BalloonSkyCanvas: хмарки викликають moveTo перед кожним повним arc без трикутного вирізу', () => {
    const rec = makeCanvas2dRecorder();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(rec.ctx as unknown as CanvasRenderingContext2D);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    const host = document.createElement('div');
    document.body.appendChild(host);
    const sky = new BalloonSkyCanvas();
    Object.defineProperty(sky.canvas, 'clientWidth', { value: 1112, configurable: true });
    Object.defineProperty(sky.canvas, 'clientHeight', { value: 834, configurable: true });
    sky.mount(host);

    // Знаходимо кожну серію з 3 повних arc в одному beginPath (хмарки) і перевіряємо, що перед КОЖНИМ arc був moveTo!
    let cloudPathCount = 0;
    let inPath = false;
    let arcsInPath = 0;
    let prevOp = '';
    for (const entry of rec.ops) {
      if (entry.op === 'beginPath') {
        inPath = true;
        arcsInPath = 0;
      } else if (entry.op === 'fill' && inPath) {
        if (arcsInPath === 3) cloudPathCount += 1;
        inPath = false;
      } else if (entry.op === 'arc' && inPath) {
        arcsInPath += 1;
        if (arcsInPath > 1) {
          expect(prevOp, 'Кожне наступне коло хмарки має починатися з moveTo').toBe('moveTo');
        }
      }
      prevOp = entry.op;
    }
    expect(cloudPathCount).toBe(6);
    sky.destroy();
  });

  it('BridgeRiverCanvas: перша дошка мосту починається праворуч від переднього колеса пікапа в обох режимах', () => {
    const rec = makeCanvas2dRecorder();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(rec.ctx as unknown as CanvasRenderingContext2D);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    const host = document.createElement('div');
    document.body.appendChild(host);
    const river = new BridgeRiverCanvas();
    Object.defineProperty(river.canvas, 'clientWidth', { value: 1112, configurable: true });
    Object.defineProperty(river.canvas, 'clientHeight', { value: 834, configurable: true });
    river.mount(host);

    const startPt = river.getBridgePoint(0, 0, 1112, 834);
    const frontWheelRight = startPt.x - 105 + 140 + 44; // 234.68px

    const mode1FirstPlankLeft = Number(river.canvas.dataset.firstPlankLeft);
    expect(mode1FirstPlankLeft).toBeGreaterThan(frontWheelRight + 50);
    expect(river.getActivePlankIndex(0.05)).toBe(-1);
    expect(river.getActivePlankIndex(BridgeRiverCanvas.BRIDGE_START_T + 0.01)).toBe(0);
    expect(river.getActivePlankIndex(0.98)).toBe(6);

    river.setMode(true, 0);
    river.setProgress(0, 0);
    (river as unknown as { render(): void }).render();
    const mode2FirstPlankLeft = Number(river.canvas.dataset.firstPlankLeft);
    expect(mode2FirstPlankLeft).toBeGreaterThan(frontWheelRight + 50);
    expect(river.getActivePlankIndex(0.98)).toBe(5);
    river.destroy();
  });

  it('HUD #btn-home у BalloonPop, SyllableBridge та StickerBook рендерить синхронний inline SVG без зовнішнього <img>', () => {
    const rec = makeCanvas2dRecorder();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(rec.ctx as unknown as CanvasRenderingContext2D);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    expect(HOME_ICON_SVG).toContain('<svg');
    expect(HOME_ICON_SVG).toContain('btn-home-icon');

    const screens = [
      new BalloonPopScreen(createFakeCtx()),
      new SyllableBridgeScreen(createFakeCtx()),
      new StickerBookScreen(createFakeCtx()),
    ];
    for (const scr of screens) {
      const stage = document.createElement('div');
      document.body.appendChild(stage);
      scr.mount(stage);
      expect(stage.querySelector('#btn-home svg.btn-home-icon')).not.toBeNull();
      expect(stage.querySelector('#btn-home img')).toBeNull();
      if (scr instanceof StickerBookScreen) {
        expect(stage.querySelector('main.stickers-gallery-wrap')).not.toBeNull();
      }
      scr.destroy();
    }
  });
});
