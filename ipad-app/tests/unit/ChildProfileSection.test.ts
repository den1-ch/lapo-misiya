import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CHILD_DEFAULT_SVG, ChildProfileStore } from '../../src/data/ChildProfileStore';
import { FamilyPhotoStore } from '../../src/data/FamilyPhotoStore';
import { ChildProfileSection } from '../../src/views/ChildProfileSection';

describe('ChildProfileSection (Рівень 3 — секція профілю дитини в Батьківському куточку)', () => {
  beforeEach(() => {
    localStorage.clear();
    document.body.innerHTML = '';
    ChildProfileStore.resetInstanceForTesting();
  });

  it('відображає статус uk-UA TTS, валідує помилки, зберігає, озвучує і прибирає профіль', () => {
    const store = new ChildProfileStore();
    let ttsReady = false;
    let notifyTts: (() => void) | null = null;
    const onChanged = vi.fn();
    const onPlayEffect = vi.fn();
    const onSpeakPreview = vi.fn((_w, _m, done: () => void) => done());

    const section = new ChildProfileSection(store, {
      onChanged,
      onPlayEffect,
      onSpeakPreview,
      isTtsAvailable: () => ttsReady,
      onTtsAvailabilityChanged: (cb) => {
        notifyTts = cb;
        return () => {
          notifyTts = null;
        };
      },
    });

    const el = section.createElement();
    document.body.appendChild(el);

    const input = el.querySelector('#child-profile-name-input') as HTMLInputElement;
    const saveBtn = el.querySelector('#btn-child-save') as HTMLButtonElement;
    const previewBtn = el.querySelector('#btn-child-preview') as HTMLButtonElement;
    const removeBtn = el.querySelector('#btn-child-remove') as HTMLButtonElement;
    const autoBtn = el.querySelector('#btn-speech-auto') as HTMLButtonElement;
    const sylBtn = el.querySelector('#btn-speech-syllables') as HTMLButtonElement;
    const ttsStatus = el.querySelector('#child-tts-status') as HTMLDivElement;
    const status = el.querySelector('#child-profile-status') as HTMLDivElement;

    expect(ttsStatus.textContent).toContain('не знайдено');
    expect(removeBtn.style.display).toBe('none');

    // Оновлення доступності TTS у реальному часі
    ttsReady = true;
    notifyTts?.();
    expect(ttsStatus.textContent).toContain('доступний');

    // Непідтримувана літера Ф показує чітку помилку
    input.value = 'СОФІЯ';
    saveBtn.click();
    expect(status.textContent).toContain('Ф');
    expect(onPlayEffect).toHaveBeenCalledWith('snd_wrong');
    expect(store.hasProfile()).toBe(false);

    // Помилковий preview також показує підказку
    previewBtn.click();
    expect(onSpeakPreview).not.toHaveBeenCalled();

    // Збереження 7-літерного імені МАРІЧКА
    input.value = 'марічка';
    sylBtn.click();
    expect(ttsStatus.textContent).toContain('складове');
    previewBtn.click();
    expect(onSpeakPreview).toHaveBeenCalledWith('МАРІЧКА', 'syllables', expect.any(Function));

    saveBtn.click();
    expect(store.getProfile()?.name).toBe('МАРІЧКА');
    expect(store.getProfile()?.speechMode).toBe('syllables');
    expect(status.textContent).toContain('Раунду 5');
    expect(removeBtn.style.display).not.toBe('none');
    expect(onChanged).toHaveBeenCalled();

    // Перемикання режиму на 'auto' після збереження одразу оновлює store
    autoBtn.click();
    expect(store.getSpeechMode()).toBe('auto');

    // Видалення профілю
    removeBtn.click();
    expect(store.hasProfile()).toBe(false);
    expect(input.value).toBe('');
    expect(removeBtn.style.display).toBe('none');

    section.destroy();
    expect(notifyTts).toBeNull();
  });

  it('підтримує вибір та скидання круглого фото профілю дитини', async () => {
    const store = new ChildProfileStore();
    store.saveProfile('СОНЯ', 'auto');
    const cropSpy = vi
      .spyOn(FamilyPhotoStore, 'cropFileToPortraitDataUrl')
      .mockResolvedValue('data:image/webp;base64,CHILD_AVATAR_DATA');

    const onChanged = vi.fn();
    const section = new ChildProfileSection(store, {
      onChanged,
      onPlayEffect: vi.fn(),
      onSpeakPreview: vi.fn(),
      isTtsAvailable: () => false,
    });

    const el = section.createElement();
    document.body.appendChild(el);

    const fileInput = el.querySelector('#child-photo-input') as HTMLInputElement;
    const avatarImg = el.querySelector('#child-profile-avatar') as HTMLImageElement;
    const resetBtn = el.querySelector('#btn-child-photo-reset') as HTMLButtonElement;

    const fakeFile = new File(['abc'], 'portrait.jpg', { type: 'image/jpeg' });
    Object.defineProperty(fileInput, 'files', { value: [fakeFile], configurable: true });
    fileInput.dispatchEvent(new Event('change'));
    await new Promise((r) => setTimeout(r, 20));

    expect(cropSpy).toHaveBeenCalledWith(fakeFile);
    expect(store.getPhoto()).toBe('data:image/webp;base64,CHILD_AVATAR_DATA');
    expect(avatarImg.src).toContain('data:image/webp;base64,CHILD_AVATAR_DATA');
    expect(resetBtn.style.display).not.toBe('none');

    resetBtn.click();
    expect(store.hasCustomPhoto()).toBe(false);
    expect(avatarImg.getAttribute('src')).toBe(CHILD_DEFAULT_SVG);
    expect(onChanged).toHaveBeenCalled();

    cropSpy.mockRestore();
    section.destroy();
  });
});
