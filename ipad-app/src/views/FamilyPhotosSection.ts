/**
 * Секція «📸 Сімейні фото (ТАТО / МАМА / БАБА / ДІДО)» для Батьківського куточка — Рівень 3 (views/).
 * Доступна виключно за Батьківським шлюзом. Уся обробка відбувається локально на пристрої.
 */

import { FAMILY_PORTRAIT_SLOTS, FamilyPhotoStore, FamilyPortraitKey } from '../data/FamilyPhotoStore';
import { JuicySpring } from '../engine/JuicySpring';

export interface FamilyPhotosSectionCallbacks {
  onChanged: () => void;
  onPlayEffect: (soundId: string) => void;
}

export class FamilyPhotosSection {
  private readonly store: FamilyPhotoStore;
  private readonly callbacks: FamilyPhotosSectionCallbacks;
  private rootEl: HTMLDivElement | null = null;
  private gridEl: HTMLDivElement | null = null;
  private statusEl: HTMLDivElement | null = null;

  constructor(store: FamilyPhotoStore, callbacks: FamilyPhotosSectionCallbacks) {
    this.store = store;
    this.callbacks = callbacks;
  }

  createElement(): HTMLDivElement {
    const section = document.createElement('div');
    section.id = 'family-photos-section';
    section.style.background = '#FFFBEB';
    section.style.border = '2px solid #FDE68A';
    section.style.borderRadius = '22px';
    section.style.padding = '16px 18px';
    section.style.marginBottom = '16px';

    section.innerHTML = `
      <div style="font-size:19px;color:#92400E;margin-bottom:4px;">📸 Сімейні фото (ТАТО / МАМА / БАБА / ДІДО / БРАТИК)</div>
      <div style="font-size:14px;color:#78350F;font-weight:700;line-height:1.4;margin-bottom:12px;">
        Додайте власні фото рідних — вони автоматично обріжуться у круглий портрет із золотою рамкою та збережуться
        <strong>виключно локально на цьому пристрої</strong> (нічого не передається в інтернет).
      </div>
      <div id="family-photos-grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(116px,1fr));gap:10px;"></div>
      <div id="family-photos-status" style="font-size:14px;font-weight:700;margin-top:10px;display:none;"></div>
    `;

    this.rootEl = section;
    this.gridEl = section.querySelector('#family-photos-grid') as HTMLDivElement;
    this.statusEl = section.querySelector('#family-photos-status') as HTMLDivElement;

    this.renderCards();
    return section;
  }

  private setStatus(message: string, isError: boolean): void {
    if (!this.statusEl) return;
    if (!message) {
      this.statusEl.style.display = 'none';
      this.statusEl.textContent = '';
      return;
    }
    this.statusEl.style.display = 'block';
    this.statusEl.style.color = isError ? '#B91C1C' : '#15803D';
    this.statusEl.textContent = message;
  }

  private renderCards(): void {
    if (!this.gridEl) return;
    this.gridEl.innerHTML = '';

    for (const slot of FAMILY_PORTRAIT_SLOTS) {
      const customUrl = this.store.getPhoto(slot.key);
      const isCustom = Boolean(customUrl);
      const previewSrc = customUrl || slot.defaultSvg;

      const card = document.createElement('div');
      card.style.background = '#FFFFFF';
      card.style.border = `2px solid ${isCustom ? '#F59E0B' : '#FDE68A'}`;
      card.style.borderRadius = '18px';
      card.style.padding = '12px 8px';
      card.style.display = 'flex';
      card.style.flexDirection = 'column';
      card.style.alignItems = 'center';
      card.style.gap = '8px';

      card.innerHTML = `
        <img
          src="${previewSrc}"
          width="74"
          height="74"
          alt="${slot.label}"
          class="${isCustom ? 'family-photo-round' : ''}"
          data-family-preview="${slot.key}"
          style="object-fit:contain;display:block;"
        />
        <div style="text-align:center;">
          <div style="font-size:17px;color:#0C4A6E;">${slot.word}</div>
          <div style="font-size:12px;font-weight:700;color:${isCustom ? '#15803D' : '#64748B'};">
            ${isCustom ? '✨ Власне фото' : '🎨 Ілюстрація'}
          </div>
        </div>
        <input type="file" accept="image/*" style="display:none;" data-family-input="${slot.key}" />
        <div style="display:flex;gap:6px;width:100%;justify-content:center;flex-wrap:wrap;">
          <button
            type="button"
            data-family-pick="${slot.key}"
            style="height:36px;padding:0 10px;border-radius:14px;background:#0284C7;color:#FFFFFF;font-size:14px;"
          >📷 ${isCustom ? 'Змінити' : 'Обрати'}</button>
          ${
            isCustom
              ? `<button
                  type="button"
                  data-family-reset="${slot.key}"
                  style="height:36px;padding:0 10px;border-radius:14px;background:#FEE2E2;border:1px solid #FCA5A5;color:#B91C1C;font-size:13px;"
                >↩ Скинути</button>`
              : ''
          }
        </div>
      `;

      const fileInput = card.querySelector(`[data-family-input="${slot.key}"]`) as HTMLInputElement;
      const pickBtn = card.querySelector(`[data-family-pick="${slot.key}"]`) as HTMLButtonElement;
      const resetBtn = card.querySelector(`[data-family-reset="${slot.key}"]`) as HTMLButtonElement | null;

      JuicySpring.attach(pickBtn, true);
      pickBtn.addEventListener('click', () => {
        fileInput.value = '';
        fileInput.click();
      });

      fileInput.addEventListener('change', () => {
        const chosen = fileInput.files && fileInput.files[0];
        if (!chosen) return;
        this.handleFileSelected(slot.key, slot.word, chosen);
      });

      if (resetBtn) {
        JuicySpring.attach(resetBtn, true);
        resetBtn.addEventListener('click', () => {
          this.store.resetPhoto(slot.key);
          this.callbacks.onPlayEffect('snd_pop');
          this.setStatus(`Портрет «${slot.word}» скинуто до стандартної ілюстрації.`, false);
          this.renderCards();
          this.callbacks.onChanged();
        });
      }

      this.gridEl.appendChild(card);
    }
  }

  private async handleFileSelected(key: FamilyPortraitKey, word: string, file: File): Promise<void> {
    try {
      this.setStatus(`Обробка портрета «${word}»…`, false);
      const portraitDataUrl = await FamilyPhotoStore.cropFileToPortraitDataUrl(file);
      const saved = this.store.setPhoto(key, portraitDataUrl);
      if (!saved) {
        this.callbacks.onPlayEffect('snd_wrong');
        this.setStatus('Недостатньо локальної пам’яті браузера для збереження фото.', true);
        return;
      }
      this.callbacks.onPlayEffect('snd_snap');
      this.setStatus(`Фото для слова «${word}» збережено локально на цьому пристрої!`, false);
      this.renderCards();
      this.callbacks.onChanged();
    } catch (err: unknown) {
      this.callbacks.onPlayEffect('snd_wrong');
      const msg = err instanceof Error ? err.message : 'Не вдалося обробити обране фото.';
      this.setStatus(msg, true);
    }
  }
}
