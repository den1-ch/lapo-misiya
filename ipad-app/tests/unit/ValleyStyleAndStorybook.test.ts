import { afterEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';
import { ParentDashboardModal } from '../../src/screens/ParentDashboardModal';
import { AppContext, ScreenId } from '../../src/screens/ScreenRouter';
import { StorybookValleyScreen } from '../../src/screens/StorybookValleyScreen';
import { StorybookAmbientCanvas } from '../../src/views/StorybookAmbientCanvas';
import { STORYBOOK_STATIONS } from '../../src/views/StorybookValleyScene';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => (map.has(k) ? map.get(k)! : null),
    setItem: (k, v) => void map.set(k, v),
  };
}

function makeCanvas2dStub(): CanvasRenderingContext2D {
  return new Proxy(
    {
      setTransform: vi.fn(),
      clearRect: vi.fn(),
      fillRect: vi.fn(),
      beginPath: vi.fn(),
      arc: vi.fn(),
      ellipse: vi.fn(),
      fill: vi.fn(),
      save: vi.fn(),
      restore: vi.fn(),
      translate: vi.fn(),
      rotate: vi.fn(),
      createLinearGradient: () => ({ addColorStop: () => {} }),
      createRadialGradient: () => ({ addColorStop: () => {} }),
      measureText: (t: string) => ({ width: t.length * 9 }),
    } as Record<string, unknown>,
    {
      get(target, prop: string) {
        if (prop in target) return target[prop];
        return () => {};
      },
    }
  ) as unknown as CanvasRenderingContext2D;
}

function createFakeAppContext(): AppContext {
  const sm = new SoundManager();
  vi.spyOn(sm, 'playPop').mockImplementation(() => {});
  vi.spyOn(sm, 'playEffect').mockImplementation(() => {});
  vi.spyOn(sm, 'playEffectPitched').mockImplementation(() => {});
  vi.spyOn(sm, 'playRandomPraise').mockImplementation(() => {});
  vi.spyOn(sm, 'cancelPendingSequences').mockImplementation(() => {});
  vi.spyOn(sm, 'stopLoop').mockImplementation(() => {});
  const pm = new ProgressManager(createMemoryStorage());
  pm.addStar();
  pm.addStar();
  return {
    soundManager: sm,
    progressManager: pm,
    confetti: { burstAt: vi.fn() } as unknown as AppContext['confetti'],
    bubbleParty: { startParty: vi.fn(), stopParty: vi.fn() } as unknown as AppContext['bubbleParty'],
    navigate: vi.fn(),
    openParentGate: vi.fn(),
  };
}

function solveGateEquation(equation: string): number {
  const mul = equation.match(/(\d+)\s*×\s*(\d+)/);
  if (mul) return Number(mul[1]) * Number(mul[2]);
  const add = equation.match(/(\d+)\s*\+\s*(\d+)/);
  if (add) return Number(add[1]) + Number(add[2]);
  throw new Error(`Нерозпізнане рівняння шлюзу: ${equation}`);
}

describe('ParentDashboardModal без перемикача стилю Долини та ігнорування застарілого ключа', () => {
  afterEach(() => {
    localStorage.clear();
    document.body.innerHTML = '';
    vi.restoreAllMocks();
  });

  it('не рендерить перемикач стилю Долини у Батьківському куточку та безпечно ігнорує старий paw_reading_valley_style_v1', () => {
    localStorage.setItem('paw_reading_valley_style_v1', 'classic');

    const sm = {
      isMuted: vi.fn(() => false),
      setMuted: vi.fn(),
      playEffect: vi.fn(),
      playEffectPitched: vi.fn(),
    } as unknown as SoundManager;
    const pm = new ProgressManager(createMemoryStorage());
    pm.addStar();
    const onChanged = vi.fn();
    const modal = new ParentDashboardModal(sm, pm, onChanged);

    modal.openMathGate();
    const answer = String(solveGateEquation(document.querySelector('#math-equation-display')?.textContent || ''));
    for (const ch of answer) {
      window.dispatchEvent(new KeyboardEvent('keydown', { key: ch }));
    }
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));

    expect(document.querySelector('#sw-status-line')).not.toBeNull();
    expect(document.querySelector('#btn-toggle-valley-style')).toBeNull();
    expect(document.querySelector('#valley-style-mount')).toBeNull();
    expect(pm.getStars()).toBe(1);

    modal.close();
  });
});

describe('StorybookValleyScreen та StorybookAmbientCanvas (6 станцій, 3 пори доби, дедуплікація)', () => {
  afterEach(() => {
    StorybookValleyScreen.resetSessionTimeOfDay();
    vi.useRealTimers();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    document.body.innerHTML = '';
  });

  it('рендерить усі 6 станцій, 6 кнопок quickbar, HUD без версії та підтримує цикл Ранок → День → Вечір із sessionTodKey', () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(makeCanvas2dStub());
    vi.spyOn(Date.prototype, 'getHours').mockReturnValue(21);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const ctx = createFakeAppContext();
    const screen = new StorybookValleyScreen(ctx);
    screen.mount(stage);

    expect(STORYBOOK_STATIONS.length).toBe(6);
    expect(stage.querySelectorAll('.sb-station-hotspot').length).toBe(6);
    expect(stage.querySelectorAll('.sb-quick-pill').length).toBe(6);
    expect(stage.querySelector('#app-version-badge')).toBeNull();
    expect(stage.querySelector('#valley-stars-val')?.textContent).toBe('2');

    // Усі 6 чинних українських підписів наявні
    const textAll = stage.textContent || '';
    for (const label of ['Місток складів', 'Повітряні кульки', 'Складовий потяг', 'Склади слово', 'Пам’ять', 'Альбом друзів']) {
      expect(textAll).toContain(label);
    }

    // Стартовий час доби 21:00 → Вечір
    expect(stage.querySelector('#sb-bg-evening')?.classList.contains('is-active')).toBe(true);
    expect(stage.querySelector('#sb-bg-day')?.classList.contains('is-active')).toBe(false);
    expect(stage.querySelector('#sbMoonGroup')?.getAttribute('display')).toBe('inline');
    expect(stage.querySelector('#sbSunGroup')?.getAttribute('display')).toBe('none');
    expect(stage.querySelector('#sb-tod-label')?.textContent).toBe('Вечір');

    // Вечір → Ранок → День
    const todBtn = stage.querySelector('#btn-time-of-day') as HTMLButtonElement;
    todBtn.click();
    expect(stage.querySelector('#sb-tod-label')?.textContent).toBe('Ранок');
    expect(stage.querySelector('#sb-bg-morning')?.classList.contains('is-active')).toBe(true);
    expect(stage.querySelector('#sbSunGroup')?.getAttribute('display')).toBe('inline');
    expect(stage.querySelector('#sbMoonGroup')?.getAttribute('display')).toBe('none');

    // Перемонтування зберігає sessionTodKey = 'morning'
    screen.destroy();
    const screen2 = new StorybookValleyScreen(ctx);
    screen2.mount(stage);
    expect(stage.querySelector('#sb-tod-label')?.textContent).toBe('Ранок');
    expect(stage.querySelector('#sb-bg-morning')?.classList.contains('is-active')).toBe(true);

    (stage.querySelector('#btn-time-of-day') as HTMLButtonElement).click();
    expect(stage.querySelector('#sb-tod-label')?.textContent).toBe('День');
    expect(stage.querySelector('#sb-bg-day')?.classList.contains('is-active')).toBe(true);

    // onerror на фоновому WebP безпечно ховає зламану іконку
    const dayImg = stage.querySelector('#sb-bg-day') as HTMLImageElement;
    expect(typeof dayImg.onerror).toBe('function');
    dayImg.onerror?.(new Event('error'));
    expect(dayImg.style.display).toBe('none');

    screen2.destroy();
  });

  it('дедуплікує швидкі подвійні кліки по станції та підтримує Тосю, Батьківський шлюз і Зірочки', () => {
    vi.useFakeTimers();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(makeCanvas2dStub());
    vi.spyOn(Date.prototype, 'getHours').mockReturnValue(13);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    const stage = document.createElement('div');
    document.body.appendChild(stage);
    const ctx = createFakeAppContext();
    const screen = new StorybookValleyScreen(ctx);
    screen.mount(stage);

    (stage.querySelector('#btn-parent-lock') as HTMLButtonElement).click();
    expect(ctx.openParentGate).toHaveBeenCalledTimes(1);

    (stage.querySelector('#btn-hero-tosia') as HTMLButtonElement).click();
    expect(ctx.soundManager.playRandomPraise).toHaveBeenCalledTimes(1);

    // Регресія bug-20261218-200133 + bug-20261218-202012: жива Тося на стежці (#sb-valley-doggy) без бульбашки
    const valleyDoggy = stage.querySelector('#sb-valley-doggy') as HTMLButtonElement;
    expect(valleyDoggy).not.toBeNull();
    expect(stage.querySelector('#sb-doggy-bubble')).toBeNull();
    valleyDoggy.click();
    expect(ctx.soundManager.playRandomPraise).toHaveBeenCalledTimes(2);

    // Швидкий подвійний клік по станції «Пам’ять» запускає навігацію лише 1 раз
    const memBtn = stage.querySelector('#sb-station-memory') as HTMLButtonElement;
    memBtn.click();
    memBtn.click();
    vi.advanceTimersByTime(150);
    expect(ctx.navigate).toHaveBeenCalledTimes(1);
    expect(ctx.navigate).toHaveBeenCalledWith(ScreenId.MEMORY);

    // Після паузи клік по зірочках відкриває Альбом друзів
    vi.advanceTimersByTime(400);
    (stage.querySelector('#btn-valley-stars') as HTMLButtonElement).click();
    vi.advanceTimersByTime(150);
    expect(ctx.navigate).toHaveBeenCalledWith(ScreenId.STICKERS);

    screen.destroy();
  });

  it('StorybookAmbientCanvas безпечно працює при ctx === null і чисто відписується у destroy()', () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    vi.stubGlobal('requestAnimationFrame', () => 1);
    vi.stubGlobal('cancelAnimationFrame', () => {});

    const host = document.createElement('div');
    document.body.appendChild(host);
    const ambient = new StorybookAmbientCanvas();
    ambient.mount(host, 'evening');
    ambient.setMode('morning');
    ambient.spawnBurstAt(100, 100);
    ambient.resize();
    ambient.destroy();
    expect(host.querySelector('canvas')).toBeNull();
  });
});
