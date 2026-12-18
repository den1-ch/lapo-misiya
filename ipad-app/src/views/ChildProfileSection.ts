/**
 * Секція «⭐ Ім’я дитини в іграх» для Батьківського куточка — Рівень 3 (views/).
 * Доступна виключно за Батьківським шлюзом. Уся обробка й зберігання — 100% офлайн на пристрої.
 */

import { hasStudioChildNameAudio } from '../data/ChildNameAudioCatalog';
import {
  CHILD_DEFAULT_SVG,
  CHILD_NAME_MAX_LENGTH,
  ChildProfileStore,
  ChildSpeechMode,
} from '../data/ChildProfileStore';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { JuicySpring } from '../engine/JuicySpring';

export interface ChildProfileSectionCallbacks {
  onChanged: () => void;
  onPlayEffect: (soundId: string) => void;
  onSpeakPreview: (word: string, mode: ChildSpeechMode, onDone: () => void) => void;
  isTtsAvailable: () => boolean;
  onTtsAvailabilityChanged?: (listener: () => void) => () => void;
}

export class ChildProfileSection {
  private readonly store: ChildProfileStore;
  private readonly callbacks: ChildProfileSectionCallbacks;
  private selectedMode: ChildSpeechMode;
  private draftPhotoDataUrl: string | null;
  private rootEl: HTMLDivElement | null = null;
  private nameInputEl: HTMLInputElement | null = null;
  private avatarImgEl: HTMLImageElement | null = null;
  private photoPickBtn: HTMLButtonElement | null = null;
  private photoResetBtn: HTMLButtonElement | null = null;
  private fileInputEl: HTMLInputElement | null = null;
  private modeAutoBtn: HTMLButtonElement | null = null;
  private modeSyllablesBtn: HTMLButtonElement | null = null;
  private ttsStatusEl: HTMLDivElement | null = null;
  private previewBtn: HTMLButtonElement | null = null;
  private saveBtn: HTMLButtonElement | null = null;
  private removeBtn: HTMLButtonElement | null = null;
  private statusEl: HTMLDivElement | null = null;
  private unsubscribeTts: (() => void) | null = null;

  constructor(store: ChildProfileStore, callbacks: ChildProfileSectionCallbacks) {
    this.store = store;
    this.callbacks = callbacks;
    const existing = store.getProfile();
    this.selectedMode = existing ? existing.speechMode : 'auto';
    this.draftPhotoDataUrl = existing ? existing.photoDataUrl : null;
  }

  createElement(): HTMLDivElement {
    const existing = this.store.getProfile();
    const section = document.createElement('div');
    section.id = 'child-profile-section';
    section.className = 'child-profile-section';

    section.innerHTML = `
      <div class="child-profile-title">⭐ Ім’я дитини в іграх</div>
      <div class="child-profile-desc">
        Додайте ім’я дитини (2–9 українських літер) та за бажанням фото — слово з’явиться у грі
        <strong>«Склади слово»</strong> та в <strong>«Альбомі друзів»</strong>. Зберігається
        <strong>виключно локально на цьому пристрої</strong>.
      </div>
      <div class="child-profile-body">
        <div class="child-profile-avatar-col">
          <img
            id="child-profile-avatar"
            class="child-profile-avatar-img"
            src="${CHILD_DEFAULT_SVG}"
            width="82"
            height="82"
            alt="Аватар дитини"
          />
          <input id="child-photo-input" type="file" accept="image/*" style="display:none;" />
          <button id="btn-child-photo-pick" type="button" class="child-btn-photo">📷 Обрати фото</button>
          <button id="btn-child-photo-reset" type="button" class="child-btn-photo-reset" style="display:none;">↩ Скинути фото</button>
        </div>
        <div class="child-profile-form-col">
          <input
            id="child-profile-name-input"
            class="child-profile-input"
            type="text"
            maxlength="${CHILD_NAME_MAX_LENGTH}"
            autocomplete="off"
            spellcheck="false"
            placeholder="Введіть ім’я (2–9 літер)"
          />
          <div class="child-speech-modes" role="group" aria-label="Режим озвучки імені">
            <button id="btn-speech-auto" type="button" class="child-speech-pill" data-speech-mode="auto">🔊 Голос пристрою</button>
            <button id="btn-speech-syllables" type="button" class="child-speech-pill" data-speech-mode="syllables">🐾 По складах</button>
          </div>
          <div id="child-tts-status" class="child-tts-status"></div>
          <div class="child-profile-actions">
            <button id="btn-child-preview" type="button" class="child-btn-preview">▶ Послухати</button>
            <button id="btn-child-save" type="button" class="child-btn-save">💾 Зберегти</button>
            <button id="btn-child-remove" type="button" class="child-btn-remove" style="display:none;">🗑 Прибрати</button>
          </div>
        </div>
      </div>
      <div id="child-profile-status" class="child-profile-status"></div>
    `;

    this.rootEl = section;
    this.avatarImgEl = section.querySelector('#child-profile-avatar');
    this.fileInputEl = section.querySelector('#child-photo-input');
    this.photoPickBtn = section.querySelector('#btn-child-photo-pick');
    this.photoResetBtn = section.querySelector('#btn-child-photo-reset');
    this.nameInputEl = section.querySelector('#child-profile-name-input');
    this.modeAutoBtn = section.querySelector('#btn-speech-auto');
    this.modeSyllablesBtn = section.querySelector('#btn-speech-syllables');
    this.ttsStatusEl = section.querySelector('#child-tts-status');
    this.previewBtn = section.querySelector('#btn-child-preview');
    this.saveBtn = section.querySelector('#btn-child-save');
    this.removeBtn = section.querySelector('#btn-child-remove');
    this.statusEl = section.querySelector('#child-profile-status');

    if (this.nameInputEl && existing) {
      this.nameInputEl.value = existing.name;
    }

    const buttons = [
      this.photoPickBtn,
      this.photoResetBtn,
      this.modeAutoBtn,
      this.modeSyllablesBtn,
      this.previewBtn,
      this.saveBtn,
      this.removeBtn,
    ].filter((b): b is HTMLButtonElement => Boolean(b));
    JuicySpring.attachToAll(buttons, true);

    this.bindEvents();
    this.refreshView();

    if (this.callbacks.onTtsAvailabilityChanged) {
      this.unsubscribeTts = this.callbacks.onTtsAvailabilityChanged(() => this.refreshTtsStatus());
    }

    return section;
  }

  private bindEvents(): void {
    this.photoPickBtn?.addEventListener('click', () => {
      if (!this.fileInputEl) return;
      this.fileInputEl.value = '';
      this.fileInputEl.click();
    });

    this.fileInputEl?.addEventListener('change', () => {
      const chosen = this.fileInputEl?.files?.[0];
      if (chosen) void this.handlePhotoPicked(chosen);
    });

    this.photoResetBtn?.addEventListener('click', () => {
      this.draftPhotoDataUrl = null;
      if (this.store.hasProfile()) {
        this.store.resetPhoto();
        this.callbacks.onChanged();
      }
      this.callbacks.onPlayEffect('snd_pop');
      this.setStatus('Фото скинуто до стандартного аватара.', false);
      this.refreshView();
    });

    this.modeAutoBtn?.addEventListener('click', () => this.selectSpeechMode('auto'));
    this.modeSyllablesBtn?.addEventListener('click', () => this.selectSpeechMode('syllables'));

    this.previewBtn?.addEventListener('click', () => {
      const check = ChildProfileStore.validateName(this.nameInputEl?.value || '');
      if (!check.valid) {
        this.callbacks.onPlayEffect('snd_wrong');
        this.setStatus(check.error || 'Перевірте введене ім’я.', true);
        return;
      }
      this.setStatus(`Озвучуємо «${check.normalized}»…`, false);
      if (this.previewBtn) this.previewBtn.disabled = true;
      this.callbacks.onSpeakPreview(check.normalized, this.selectedMode, () => {
        if (this.previewBtn) this.previewBtn.disabled = false;
      });
    });

    this.saveBtn?.addEventListener('click', () => this.handleSave());
    this.removeBtn?.addEventListener('click', () => this.handleRemove());
  }

  private selectSpeechMode(mode: ChildSpeechMode): void {
    if (this.selectedMode === mode) return;
    this.selectedMode = mode;
    if (this.store.hasProfile()) {
      this.store.setSpeechMode(mode);
      this.callbacks.onChanged();
    }
    this.callbacks.onPlayEffect('snd_pop');
    this.refreshView();
  }

  private async handlePhotoPicked(file: File): Promise<void> {
    try {
      this.setStatus('Обробка фото профілю…', false);
      const dataUrl = await FamilyPhotoStore.cropFileToPortraitDataUrl(file);
      this.draftPhotoDataUrl = dataUrl;
      if (this.store.hasProfile()) {
        const saved = this.store.setPhoto(dataUrl);
        if (!saved) {
          this.callbacks.onPlayEffect('snd_wrong');
          this.setStatus('Недостатньо локальної пам’яті браузера для збереження фото.', true);
          return;
        }
        this.callbacks.onChanged();
      }
      this.callbacks.onPlayEffect('snd_snap');
      this.setStatus('Фото збережено локально на цьому пристрої!', false);
      this.refreshView();
    } catch (err: unknown) {
      this.callbacks.onPlayEffect('snd_wrong');
      const msg = err instanceof Error ? err.message : 'Не вдалося обробити обране фото.';
      this.setStatus(msg, true);
    }
  }

  private handleSave(): void {
    const raw = this.nameInputEl?.value || '';
    const res = this.store.saveProfile(raw, this.selectedMode, this.draftPhotoDataUrl);
    if (!res.ok || !res.profile) {
      this.callbacks.onPlayEffect('snd_wrong');
      this.setStatus(res.error || 'Не вдалося зберегти ім’я.', true);
      return;
    }
    if (this.nameInputEl) this.nameInputEl.value = res.profile.name;
    this.draftPhotoDataUrl = res.profile.photoDataUrl;
    const round = ChildProfileStore.resolveRoundForLength(Array.from(res.profile.name).length);
    this.callbacks.onPlayEffect('snd_snap');
    this.setStatus(
      `Ім’я «${res.profile.name}» збережено! Додано до Раунду ${round} та «Альбому друзів».`,
      false
    );
    this.refreshView();
    this.callbacks.onChanged();
  }

  private handleRemove(): void {
    this.store.clearProfile();
    this.draftPhotoDataUrl = null;
    this.selectedMode = 'auto';
    if (this.nameInputEl) this.nameInputEl.value = '';
    this.callbacks.onPlayEffect('snd_pop');
    this.setStatus('Профіль дитини прибрано з ігор.', false);
    this.refreshView();
    this.callbacks.onChanged();
  }

  private setStatus(message: string, isError: boolean): void {
    if (!this.statusEl) return;
    if (!message) {
      this.statusEl.className = 'child-profile-status';
      this.statusEl.textContent = '';
      return;
    }
    this.statusEl.className = `child-profile-status visible ${isError ? 'error' : 'ok'}`;
    this.statusEl.textContent = message;
  }

  private refreshTtsStatus(): void {
    if (!this.ttsStatusEl) return;
    const hasUkTts = this.callbacks.isTtsAvailable();
    const hasStudio = hasStudioChildNameAudio(this.nameInputEl?.value || '');
    if (this.selectedMode === 'syllables') {
      this.ttsStatusEl.textContent = '🐾 Обрано складове озвучення голосом Цуценяти Тосі (100% офлайн).';
    } else if (hasStudio) {
      this.ttsStatusEl.textContent = '✨ Доступна студійна озвучка голосом Цуценяти Тосі (100% офлайн)!';
    } else if (hasUkTts) {
      this.ttsStatusEl.textContent = '✅ Локальний український голос (uk-UA) доступний на цьому пристрої.';
    } else {
      this.ttsStatusEl.textContent =
        'ℹ️ Локальний голос uk-UA не знайдено — автоматично озвучуватиметься по складах голосом Тосі.';
    }
  }

  private refreshView(): void {
    const hasProfile = this.store.hasProfile();
    const hasPhoto = Boolean(this.draftPhotoDataUrl);
    if (this.avatarImgEl) {
      this.avatarImgEl.src = this.draftPhotoDataUrl || CHILD_DEFAULT_SVG;
      this.avatarImgEl.classList.toggle('family-photo-round', hasPhoto);
    }
    if (this.photoPickBtn) {
      this.photoPickBtn.textContent = hasPhoto ? '📷 Змінити фото' : '📷 Обрати фото';
    }
    if (this.photoResetBtn) {
      this.photoResetBtn.style.display = hasPhoto ? 'inline-flex' : 'none';
    }
    this.modeAutoBtn?.classList.toggle('active', this.selectedMode === 'auto');
    this.modeSyllablesBtn?.classList.toggle('active', this.selectedMode === 'syllables');
    if (this.removeBtn) {
      this.removeBtn.style.display = hasProfile ? 'inline-flex' : 'none';
    }
    this.refreshTtsStatus();
  }

  destroy(): void {
    if (this.unsubscribeTts) {
      this.unsubscribeTts();
      this.unsubscribeTts = null;
    }
    this.rootEl = null;
  }
}
