import { afterEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { FamilyPhotoStore } from '../../src/data/FamilyPhotoStore';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';
import {
  parseValleyStyleQuery,
  VALLEY_STYLE_STORAGE_KEY,
  ValleyStylePreferences,
} from '../../src/data/ValleyStylePreferences';
import { ParentDashboardModal } from '../../src/screens/ParentDashboardModal';
import { AppContext, ScreenId } from '../../src/screens/ScreenRouter';
import { StorybookValleyScreen } from '../../src/screens/StorybookValleyScreen';
import { StorybookAmbientCanvas } from '../../src/views/StorybookAmbientCanvas';
import { STORYBOOK_STATIONS } from '../../src/views/StorybookValleyScene';
import { ValleyStyleSettingsSection } from '../../src/views/ValleyStyleSettingsSection';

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

describe('ValleyStylePreferences (feature flag + ізоляція від paw_reading_progress_v3)', () => {
  afterEach(() => {
    ValleyStylePreferences.resetInstanceForTesting();
    localStorage.clear();
    document.body.innerHTML = '';
    vi.restoreAllMocks();
  });

  it('парсить ?valley=storybook та ?valley=classic власним парсером без URLSearchParams', () => {
    expect(parseValleyStyleQuery('')).toBeNull();
    expect(parseValleyStyleQuery('?')).toBeNull();
    expect(parseValleyStyleQuery('?qa=1&foo=bar')).toBeNull();
    expect(parseValleyStyleQuery('?valley=unknown')).toBeNull();
    expect(parseValleyStyleQuery('?valley=storybook')).toBe('storybook');
    expect(parseValleyStyleQuery('?qa=1&VALLEY=StoryBook&lang=uk')).toBe('storybook');
    expect(parseValleyStyleQuery('?valley=classic')).toBe('classic');
    expect(parseValleyStyleQuery('?a&&valley=%73torybook')).toBe('storybook');
    expect(parseValleyStyleQuery('?valley=%E0%A4%A&valley=classic')).toBe('classic');
  });

  it('за замовчуванням повертає classic, зберігає вибір у paw_reading_valley_style_v1 та підтримує query-оверрайд', () => {
    const store = createMemoryStorage();
    const prefs = new ValleyStylePreferences(store, '');
    expect(prefs.getSavedStyle()).toBe('classic');
    expect(prefs.getEffectiveStyle()).toBe('classic');
    expect(prefs.isStorybook()).toBe(false);
    expect(prefs.getQueryOverride()).toBeNull();

    prefs.setStyle('storybook');
    expect(store.getItem(VALLEY_STYLE_STORAGE_KEY)).toBe('storybook');
    expect(prefs.getSavedStyle()).toBe('storybook');
    expect(prefs.isStorybook()).toBe(true);

    const previewClassic = new ValleyStylePreferences(store, '?qa=1&valley=classic');
    expect(previewClassic.getSavedStyle()).toBe('storybook');
    expect(previewClassic.getQueryOverride()).toBe('classic');
    expect(previewClassic.getEffectiveStyle()).toBe('classic');
    expect(previewClassic.isStorybook()).toBe(false);

    previewClassic.setStyle('storybook');
    expect(previewClassic.getQueryOverride()).toBeNull();
    expect(previewClassic.getEffectiveStyle()).toBe('storybook');

    previewClassic.setStyle('classic');
    expect(store.getItem(VALLEY_STYLE_STORAGE_KEY)).toBe('classic');
    expect(previewClassic.isStorybook()).toBe(false);
  });

  it('безпечно обробляє помилки Private Mode сховища та не зачіпає paw_reading_progress_v3', () => {
    const brokenStorage: KeyValueStorageAdapter = {
      getItem: () => {
        throw new Error('QuotaExceededError');
      },
      setItem: () => {
        throw new Error('QuotaExceededError');
      },
    };
    const safePrefs = new ValleyStylePreferences(brokenStorage, '');
    expect(safePrefs.getEffectiveStyle()).toBe('classic');
    safePrefs.setStyle('storybook');
    expect(safePrefs.getEffectiveStyle()).toBe('storybook');

    const pm = new ProgressManager();
    pm.addStar();
    pm.unlockWordSticker('МАМА');
    const photos = new FamilyPhotoStore();
    photos.setPhoto('img_dad', 'data:image/webp;base64,TEST_DAD');

    const singleton = ValleyStylePreferences.getInstance();
    expect(singleton.getEffectiveStyle()).toBe('classic');
    singleton.setStyle('storybook');
    expect(localStorage.getItem(VALLEY_STYLE_STORAGE_KEY)).toBe('storybook');

    const reloadedPm = new ProgressManager();
    expect(reloadedPm.getStars()).toBe(1);
    expect(reloadedPm.isWordUnlocked('МАМА')).toBe(true);
    expect(new FamilyPhotoStore().getPhoto('img_dad')).toBe('data:image/webp;base64,TEST_DAD');
  });
});

describe('ValleyStyleSettingsSection та перемикач у ParentDashboardModal', () => {
  afterEach(() => {
    ValleyStylePreferences.resetInstanceForTesting();
    localStorage.clear();
    document.body.innerHTML = '';
    vi.restoreAllMocks();
  });

  it('рендерить перемикач у секції, оновлює підпис і викликає onChanged + snd_pop', () => {
    const prefs = new ValleyStylePreferences(createMemoryStorage(), '');
    const onChanged = vi.fn();
    const onPlayEffect = vi.fn();
    const section = new ValleyStyleSettingsSection(prefs, { onChanged, onPlayEffect });
    const el = section.createElement();
    document.body.appendChild(el);

    const btn = el.querySelector('#btn-toggle-valley-style') as HTMLButtonElement;
    const sub = el.querySelector('#valley-style-subtitle') as HTMLDivElement;
    expect(btn.textContent).toContain('Класична');
    expect(sub.textContent).toContain('класична');

    btn.click();
    expect(prefs.isStorybook()).toBe(true);
    expect(btn.textContent).toContain('Казкова');
    expect(btn.classList.contains('active')).toBe(true);
    expect(onPlayEffect).toHaveBeenCalledWith('snd_pop');
    expect(onChanged).toHaveBeenCalledTimes(1);

    btn.click();
    expect(prefs.isStorybook()).toBe(false);
    expect(btn.textContent).toContain('Класична');
    expect(btn.classList.contains('active')).toBe(false);
    expect(onChanged).toHaveBeenCalledTimes(2);
  });

  it('інтегрується у ParentDashboardModal за математичним шлюзом і перемикає стиль без зміни прогресу', () => {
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
    expect(document.querySelector('#btn-toggle-valley-style')).toBeNull();

    const answer = String(solveGateEquation(document.querySelector('#math-equation-display')?.textContent || ''));
    for (const ch of answer) {
      window.dispatchEvent(new KeyboardEvent('keydown', { key: ch }));
    }
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));

    const toggleBtn = document.querySelector('#btn-toggle-valley-style') as HTMLButtonElement;
    expect(toggleBtn).not.toBeNull();
    expect(ValleyStylePreferences.getInstance().isStorybook()).toBe(false);

    toggleBtn.click();
    expect(ValleyStylePreferences.getInstance().isStorybook()).toBe(true);
    expect(onChanged).toHaveBeenCalled();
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

    // Регресія bug-20261218-200133: жива Тося на стежці Долини (#sb-valley-doggy) + бульбашка (#sb-doggy-bubble)
    const valleyDoggy = stage.querySelector('#sb-valley-doggy') as HTMLButtonElement;
    const doggyBubble = stage.querySelector('#sb-doggy-bubble') as HTMLSpanElement;
    expect(valleyDoggy).not.toBeNull();
    expect(doggyBubble).not.toBeNull();
    valleyDoggy.click();
    expect(ctx.soundManager.playRandomPraise).toHaveBeenCalledTimes(2);
    expect(doggyBubble.textContent?.length).toBeGreaterThan(4);

    // Швидкий подвійний клік по станції «Пам’ять» запускає навігацію лише 1 раз і оновлює бульбашку Тосі
    const memBtn = stage.querySelector('#sb-station-memory') as HTMLButtonElement;
    memBtn.click();
    memBtn.click();
    expect(doggyBubble.textContent).toContain('пари');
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
