import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  FAMILY_PORTRAIT_SLOTS,
  FamilyPhotoStorageAdapter,
  FamilyPhotoStore,
} from '../../src/data/FamilyPhotoStore';
import { FamilyPhotosSection } from '../../src/views/FamilyPhotosSection';
import { WELCOME_SESSION_KEY, WelcomeSplashOverlay } from '../../src/views/WelcomeSplashOverlay';

function createMemoryPhotoStorage(throwOnSet = false): FamilyPhotoStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => map.get(k) ?? null,
    setItem: (k, v) => {
      if (throwOnSet) throw new DOMException('QuotaExceededError', 'QuotaExceededError');
      map.set(k, v);
    },
    removeItem: (k) => {
      map.delete(k);
    },
  };
}

function triggerFileSelection(input: HTMLInputElement, files: File[]): void {
  Object.defineProperty(input, 'files', { configurable: true, value: files });
  input.dispatchEvent(new Event('change'));
}

const flushAsync = () => new Promise<void>((resolve) => setTimeout(resolve, 0));

describe('FamilyPhotosSection (Рівень 3 — DOM View)', () => {
  afterEach(() => {
    document.body.innerHTML = '';
    vi.restoreAllMocks();
  });

  it('рендерить 5 слотів портретів та відкриває системний вибір файлу при кліку', () => {
    const store = new FamilyPhotoStore(createMemoryPhotoStorage());
    const callbacks = { onChanged: vi.fn(), onPlayEffect: vi.fn() };
    const section = new FamilyPhotosSection(store, callbacks);
    const root = section.createElement();
    document.body.appendChild(root);

    expect(root.id).toBe('family-photos-section');
    expect(root.textContent).toContain('БРАТИК');
    expect(root.querySelectorAll('[data-family-preview]')).toHaveLength(5);
    for (const slot of FAMILY_PORTRAIT_SLOTS) {
      const img = root.querySelector(`[data-family-preview="${slot.key}"]`) as HTMLImageElement;
      const pickBtn = root.querySelector(`[data-family-pick="${slot.key}"]`) as HTMLButtonElement;
      const resetBtn = root.querySelector(`[data-family-reset="${slot.key}"]`);
      expect(img).not.toBeNull();
      expect(img.getAttribute('src')).toBe(slot.defaultSvg);
      expect(img.classList.contains('family-photo-round')).toBe(false);
      expect(pickBtn.textContent).toContain('Обрати');
      expect(resetBtn).toBeNull();
    }

    const dadInput = root.querySelector('[data-family-input="img_dad"]') as HTMLInputElement;
    const dadPick = root.querySelector('[data-family-pick="img_dad"]') as HTMLButtonElement;
    const clickSpy = vi.spyOn(dadInput, 'click');
    dadPick.click();
    expect(clickSpy).toHaveBeenCalledTimes(1);

    // Порожній change без обраного файлу не змінює стан
    triggerFileSelection(dadInput, []);
    expect(callbacks.onChanged).not.toHaveBeenCalled();
    expect(callbacks.onPlayEffect).not.toHaveBeenCalled();
  });

  it('зберігає обрізане фото, оновлює картку й скидає портрет у 1 клік', async () => {
    const portraitUrl = 'data:image/webp;base64,DAD_MEDALLION';
    vi.spyOn(FamilyPhotoStore, 'cropFileToPortraitDataUrl').mockResolvedValue(portraitUrl);

    const store = new FamilyPhotoStore(createMemoryPhotoStorage());
    const callbacks = { onChanged: vi.fn(), onPlayEffect: vi.fn() };
    const root = new FamilyPhotosSection(store, callbacks).createElement();
    document.body.appendChild(root);

    const dadInput = root.querySelector('[data-family-input="img_dad"]') as HTMLInputElement;
    const imgFile = new File([new Uint8Array([1, 2, 3])], 'dad.jpg', { type: 'image/jpeg' });
    triggerFileSelection(dadInput, [imgFile]);
    await flushAsync();

    expect(store.getPhoto('img_dad')).toBe(portraitUrl);
    expect(callbacks.onPlayEffect).toHaveBeenCalledWith('snd_snap');
    expect(callbacks.onChanged).toHaveBeenCalledTimes(1);

    const status = root.querySelector('#family-photos-status') as HTMLDivElement;
    expect(status.style.display).toBe('block');
    expect(status.textContent).toContain('ТАТО');

    const updatedPreview = root.querySelector('[data-family-preview="img_dad"]') as HTMLImageElement;
    expect(updatedPreview.getAttribute('src')).toBe(portraitUrl);
    expect(updatedPreview.classList.contains('family-photo-round')).toBe(true);

    const resetBtn = root.querySelector('[data-family-reset="img_dad"]') as HTMLButtonElement;
    expect(resetBtn).not.toBeNull();
    resetBtn.click();

    expect(store.getPhoto('img_dad')).toBeNull();
    expect(callbacks.onPlayEffect).toHaveBeenCalledWith('snd_pop');
    expect(callbacks.onChanged).toHaveBeenCalledTimes(2);
    expect(status.textContent).toContain('скинуто');
    expect(root.querySelector('[data-family-reset="img_dad"]')).toBeNull();
  });

  it('показує повідомлення про помилку квоти або невалідного файлу без виклику onChanged', async () => {
    const quotaStore = new FamilyPhotoStore(createMemoryPhotoStorage(true));
    const callbacks = { onChanged: vi.fn(), onPlayEffect: vi.fn() };
    const root = new FamilyPhotosSection(quotaStore, callbacks).createElement();
    document.body.appendChild(root);

    const cropSpy = vi
      .spyOn(FamilyPhotoStore, 'cropFileToPortraitDataUrl')
      .mockResolvedValue('data:image/webp;base64,TOO_BIG');

    const momInput = root.querySelector('[data-family-input="img_mom"]') as HTMLInputElement;
    const imgFile = new File([new Uint8Array([9])], 'mom.png', { type: 'image/png' });
    triggerFileSelection(momInput, [imgFile]);
    await flushAsync();

    const status = root.querySelector('#family-photos-status') as HTMLDivElement;
    expect(callbacks.onPlayEffect).toHaveBeenCalledWith('snd_wrong');
    expect(callbacks.onChanged).not.toHaveBeenCalled();
    expect(status.textContent).toContain('Недостатньо локальної пам’яті');

    // Невалідний файл (Error)
    cropSpy.mockRejectedValueOnce(new Error('Оберіть файл зображення (JPG, PNG або WebP).'));
    triggerFileSelection(momInput, [new File(['x'], 'bad.txt', { type: 'text/plain' })]);
    await flushAsync();
    expect(status.textContent).toContain('Оберіть файл зображення');

    // Невідома помилка (non-Error)
    cropSpy.mockRejectedValueOnce('corrupted');
    triggerFileSelection(momInput, [imgFile]);
    await flushAsync();
    expect(status.textContent).toContain('Не вдалося обробити обране фото');
    expect(callbacks.onChanged).not.toHaveBeenCalled();
  });
});

describe('WelcomeSplashOverlay (Рівень 3 — DOM View)', () => {
  afterEach(() => {
    vi.useRealTimers();
    document.body.innerHTML = '';
    vi.restoreAllMocks();
  });

  it('коректно працює з sessionStorage, mount і захищає 1-tap старт від повторного кліку', () => {
    vi.useFakeTimers();
    expect(WelcomeSplashOverlay.shouldShow()).toBe(true);

    const onStart = vi.fn();
    const overlay = new WelcomeSplashOverlay(onStart);
    overlay.mount(document.body);
    // Повторний mount не створює дубліката
    overlay.mount(document.body);
    expect(document.querySelectorAll('#welcome-splash-overlay')).toHaveLength(1);

    const playBtn = document.querySelector('#btn-welcome-play') as HTMLButtonElement;
    const backdrop = document.querySelector('#welcome-splash-overlay') as HTMLDivElement;
    expect(backdrop.getAttribute('role')).toBe('dialog');

    playBtn.click();
    playBtn.click();
    backdrop.click();

    expect(onStart).toHaveBeenCalledTimes(1);
    expect(sessionStorage.getItem(WELCOME_SESSION_KEY)).toBe('1');
    expect(WelcomeSplashOverlay.shouldShow()).toBe(false);
    expect(backdrop.classList.contains('closing')).toBe(true);
    expect(document.querySelector('#welcome-splash-overlay')).not.toBeNull();

    vi.advanceTimersByTime(240);
    expect(document.querySelector('#welcome-splash-overlay')).toBeNull();
  });

  it('дозволяє старт по кліку на backdrop, витримує помилки onStart/sessionStorage і чисто скасовується у destroy()', () => {
    vi.useFakeTimers();
    const getSpy = vi.spyOn(sessionStorage, 'getItem').mockImplementation(() => {
      throw new Error('Private mode blocked');
    });
    const setSpy = vi.spyOn(sessionStorage, 'setItem').mockImplementation(() => {
      throw new Error('Private mode blocked');
    });
    expect(WelcomeSplashOverlay.shouldShow()).toBe(true);

    const throwingStart = vi.fn(() => {
      throw new Error('Audio unlock failed');
    });
    const overlay = new WelcomeSplashOverlay(throwingStart);
    overlay.mount(document.body);

    const backdrop = document.querySelector('#welcome-splash-overlay') as HTMLDivElement;
    expect(() => backdrop.click()).not.toThrow();
    expect(throwingStart).toHaveBeenCalledTimes(1);
    expect(backdrop.classList.contains('closing')).toBe(true);

    // destroy() до завершення 240ms таймера миттєво прибирає оверлей і чистить таймер
    overlay.destroy();
    expect(document.querySelector('#welcome-splash-overlay')).toBeNull();
    expect(() => overlay.destroy()).not.toThrow();
    vi.advanceTimersByTime(300);

    getSpy.mockRestore();
    setSpy.mockRestore();
  });
});
