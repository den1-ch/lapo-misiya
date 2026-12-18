/**
 * Секція налаштувань «Галявина пам’яті» у Батьківському куточку (Рівень 3 — views/):
 * - Перемикач «Озвучувати слово одразу» для дітей 3 років (дефолт: вимкнено, режим «Спершу прочитай сам»)
 * - Винесено в окремий модуль, щоб зберегти ParentDashboardModal.ts у межах ліміту ≤ 500 рядків
 */

import { MemoryPreferences } from '../data/MemoryPreferences';
import { JuicySpring } from '../engine/JuicySpring';

export interface MemorySettingsSectionCallbacks {
  onChanged: () => void;
  onPlayEffect: (soundId: string) => void;
}

export class MemorySettingsSection {
  private readonly prefs: MemoryPreferences;
  private readonly callbacks: MemorySettingsSectionCallbacks;

  constructor(prefs: MemoryPreferences, callbacks: MemorySettingsSectionCallbacks) {
    this.prefs = prefs;
    this.callbacks = callbacks;
  }

  createElement(): HTMLDivElement {
    const wrap = document.createElement('div');
    wrap.className = 'parent-memory-row';
    wrap.innerHTML = `
      <div>
        <div class="parent-memory-title">🃏 Галявина пам’яті: озвучка слова</div>
        <div id="memory-autospeak-subtitle" class="parent-memory-sub"></div>
      </div>
      <button id="btn-toggle-memory-autospeak" type="button" class="parent-memory-btn"></button>
    `;

    const subEl = wrap.querySelector('#memory-autospeak-subtitle') as HTMLDivElement;
    const btnEl = wrap.querySelector('#btn-toggle-memory-autospeak') as HTMLButtonElement;

    const syncUi = (): void => {
      const enabled = this.prefs.isAutoSpeakOnReveal();
      if (enabled) {
        btnEl.textContent = '🔊 Озвучувати одразу';
        btnEl.classList.add('active');
        subEl.textContent = 'Для 3-річок: слово звучить одразу при відкритті картки';
      } else {
        btnEl.textContent = '📖 Спершу читаю сам';
        btnEl.classList.remove('active');
        subEl.textContent = 'За замовчуванням: тиша для читання, звук лише за кнопкою 🔊 та при збігу';
      }
    };

    syncUi();
    JuicySpring.attachSubtle(btnEl, false);
    btnEl.addEventListener('click', () => {
      this.prefs.setAutoSpeakOnReveal(!this.prefs.isAutoSpeakOnReveal());
      this.callbacks.onPlayEffect('snd_pop');
      syncUi();
      this.callbacks.onChanged();
    });

    return wrap;
  }
}
