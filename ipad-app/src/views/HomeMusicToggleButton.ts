/**
 * Завжди видима кнопка керування фоновою музикою Долини Пригод (Рівень 3 — views/):
 * • Використовується в обох версіях Долини (Казковій та Класичній) у верхній панелі HUD
 * • Чітко показує стан ON (яскрава нотка) / OFF (перекреслена нотка) / глобальний Mute
 * • 100% сумісна з Kids Policy (жодних зовнішніх URL, лише локальні `assets/svg/ic_music_*.svg`)
 */

import { HomeMusicController } from '../audio/HomeMusicController';
import { JuicySpring } from '../engine/JuicySpring';

const MUSIC_ON_ICON_PATH = 'assets/svg/ic_music_on.svg';
const MUSIC_OFF_ICON_PATH = 'assets/svg/ic_music_off.svg';

export function buildHomeMusicButtonHtml(variant: 'storybook' | 'classic'): string {
  const cls =
    variant === 'storybook'
      ? 'hud-pill sb-music-pill valley-music-btn'
      : 'hud-pill valley-music-btn';
  return `<button id="btn-valley-music" type="button" class="${cls}" aria-label="Фонова музика: увімкнена" aria-pressed="true" title="Вимкнути або увімкнути музику">
    <img class="valley-music-icon" src="${MUSIC_ON_ICON_PATH}" width="24" height="24" alt="" aria-hidden="true" />
  </button>`;
}

export function bindHomeMusicToggleButton(
  btn: HTMLButtonElement | null,
  controller: HomeMusicController | undefined,
  onAfterToggle?: (isOn: boolean) => void
): () => void {
  if (!btn) return () => {};
  JuicySpring.attach(btn, true);

  const iconEl = btn.querySelector('.valley-music-icon') as HTMLImageElement | null;

  const syncVisual = (): void => {
    const globallyMuted = Boolean(controller && controller.isGloballyMuted());
    const isOn = controller ? controller.isEffectivelyOn() : false;
    btn.classList.toggle('is-music-on', isOn);
    btn.classList.toggle('is-music-off', !isOn);
    btn.classList.toggle('is-global-muted', globallyMuted);
    btn.setAttribute('aria-pressed', isOn ? 'true' : 'false');

    if (globallyMuted) {
      btn.setAttribute('aria-label', 'Звук вимкнено в Батьківському куточку');
      btn.title = 'Звук вимкнено в Батьківському куточку';
    } else if (isOn) {
      btn.setAttribute('aria-label', 'Вимкнути фонову музику');
      btn.title = 'Вимкнути музику';
    } else {
      btn.setAttribute('aria-label', 'Увімкнути фонову музику');
      btn.title = 'Увімкнути музику';
    }

    if (iconEl) {
      iconEl.src = isOn ? MUSIC_ON_ICON_PATH : MUSIC_OFF_ICON_PATH;
    }
  };

  syncVisual();
  const unsubscribe = controller ? controller.onChange(syncVisual) : () => {};

  const onClick = (e: Event): void => {
    e.preventDefault();
    e.stopPropagation();
    if (!controller) return;
    const nextOn = controller.toggleEnabled();
    syncVisual();
    if (onAfterToggle && !controller.isGloballyMuted()) {
      onAfterToggle(nextOn);
    }
  };

  btn.addEventListener('click', onClick);

  return () => {
    btn.removeEventListener('click', onClick);
    unsubscribe();
  };
}
