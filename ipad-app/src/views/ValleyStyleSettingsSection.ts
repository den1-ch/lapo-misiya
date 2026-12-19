/**
 * Секція вибору оформлення головного екрана «Долина Пригод» у Батьківському куточку (Рівень 3 — views/):
 * - Дозволяє батькам миттєво перемикати «Класичну» та експериментальну «Казкову» Долину
 * - Розміщується виключно за математичним Батьківським шлюзом і не зачіпає збережений прогрес
 */

import { ValleyStylePreferences } from '../data/ValleyStylePreferences';
import { JuicySpring } from '../engine/JuicySpring';

export interface ValleyStyleSettingsCallbacks {
  onChanged: () => void;
  onPlayEffect: (soundId: string) => void;
}

export class ValleyStyleSettingsSection {
  private readonly prefs: ValleyStylePreferences;
  private readonly callbacks: ValleyStyleSettingsCallbacks;

  constructor(prefs: ValleyStylePreferences, callbacks: ValleyStyleSettingsCallbacks) {
    this.prefs = prefs;
    this.callbacks = callbacks;
  }

  createElement(): HTMLDivElement {
    const wrap = document.createElement('div');
    wrap.className = 'parent-valley-style-row';
    wrap.innerHTML = `
      <div>
        <div class="parent-valley-style-title">🗺️ Стиль «Долини Пригод» (експеримент)</div>
        <div id="valley-style-subtitle" class="parent-valley-style-sub"></div>
      </div>
      <button id="btn-toggle-valley-style" type="button" class="parent-valley-style-btn"></button>
    `;

    const subEl = wrap.querySelector('#valley-style-subtitle') as HTMLDivElement;
    const btnEl = wrap.querySelector('#btn-toggle-valley-style') as HTMLButtonElement;

    const syncUi = (): void => {
      const isStorybook = this.prefs.isStorybook();
      if (isStorybook) {
        btnEl.textContent = '✨ Казкова';
        btnEl.classList.add('active');
        subEl.textContent = 'Нова книжкова ілюстрована панорама з ранку, дня та вечора (прогрес спільний)';
      } else {
        btnEl.textContent = '🎨 Класична';
        btnEl.classList.remove('active');
        subEl.textContent = 'За замовчуванням: класична векторна карта Долини Пригод';
      }
    };

    syncUi();
    JuicySpring.attachSubtle(btnEl, false);
    btnEl.addEventListener('click', () => {
      const next = this.prefs.isStorybook() ? 'classic' : 'storybook';
      this.prefs.setStyle(next);
      this.callbacks.onPlayEffect('snd_pop');
      syncUi();
      this.callbacks.onChanged();
    });

    return wrap;
  }
}
