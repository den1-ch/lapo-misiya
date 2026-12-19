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
import { ValleyStyleSettingsSection } from '../../src/views/ValleyStyleSettingsSection';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => (map.has(k) ? map.get(k)! : null),
    setItem: (k, v) => void map.set(k, v),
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
    // Пошкоджений percent-encoding не падає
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

    // Query ?valley=classic тимчасово перекриває збережений storybook у межах сесії
    const previewClassic = new ValleyStylePreferences(store, '?qa=1&valley=classic');
    expect(previewClassic.getSavedStyle()).toBe('storybook');
    expect(previewClassic.getQueryOverride()).toBe('classic');
    expect(previewClassic.getEffectiveStyle()).toBe('classic');
    expect(previewClassic.isStorybook()).toBe(false);

    // Явне перемикання через setStyle скидає session query-оверрайд і одразу застосовує новий вибір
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

    // Ізоляція від продакшн-ключів прогресу та сімейних фото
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
    // До шлюзу перемикача немає в DOM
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
