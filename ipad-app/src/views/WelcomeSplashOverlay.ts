/**
 * Легкий 1-tap вітальний екран «Лапо-Місія» (Рівень 3 — views/):
 * - З'являється при першому відкритті сесії поверх Долини Пригод
 * - Перший дотик по кнопці «▶ Грати!» синхронно розблоковує Safari WebAudio
 *   і миттєво відкриває карту світу без зайвих кроків
 */

import { JuicySpring } from '../engine/JuicySpring';

export const WELCOME_SESSION_KEY = 'paw_welcome_dismissed_v1';

export class WelcomeSplashOverlay {
  private readonly onStart: () => void;
  private rootEl: HTMLDivElement | null = null;
  private closeTimerId: number | null = null;
  private dismissed: boolean = false;

  constructor(onStart: () => void) {
    this.onStart = onStart;
  }

  static shouldShow(): boolean {
    try {
      if (typeof sessionStorage === 'undefined') return true;
      return sessionStorage.getItem(WELCOME_SESSION_KEY) !== '1';
    } catch {
      return true;
    }
  }

  private static markDismissed(): void {
    try {
      if (typeof sessionStorage !== 'undefined') {
        sessionStorage.setItem(WELCOME_SESSION_KEY, '1');
      }
    } catch {
      // Ігноруємо у приватному режимі Safari
    }
  }

  mount(parent: HTMLElement): void {
    if (this.rootEl) return;
    const backdrop = document.createElement('div');
    backdrop.id = 'welcome-splash-overlay';
    backdrop.className = 'welcome-splash-backdrop';
    backdrop.setAttribute('role', 'dialog');
    backdrop.setAttribute('aria-modal', 'true');
    backdrop.setAttribute('aria-label', 'Вітаємо у Лапо-Місії');
    backdrop.innerHTML = `
      <div class="welcome-splash-card">
        <div class="welcome-splash-mascot">
          <img src="assets/svg/ic_puppy_mascot.svg" width="96" height="96" alt="Цуценя Тося" />
        </div>
        <h2 class="welcome-splash-title">Лапо-Місія</h2>
        <p class="welcome-splash-sub">Вчимося читати граючись із Цуценям Тосею!</p>
        <button id="btn-welcome-play" type="button" class="welcome-play-btn">▶ Грати!</button>
      </div>
    `;

    const playBtn = backdrop.querySelector('#btn-welcome-play') as HTMLButtonElement | null;
    const card = backdrop.querySelector('.welcome-splash-card') as HTMLDivElement | null;
    if (playBtn) JuicySpring.attach(playBtn, false);

    const handleStart = (e?: Event): void => {
      if (e) {
        e.preventDefault();
        e.stopPropagation();
      }
      if (this.dismissed) return;
      this.dismissed = true;
      WelcomeSplashOverlay.markDismissed();
      try {
        this.onStart();
      } catch {
        // Не блокуємо вхід у гру при помилці звуку
      }
      backdrop.classList.add('closing');
      this.closeTimerId = window.setTimeout(() => {
        this.closeTimerId = null;
        this.destroy();
      }, 240);
    };

    if (playBtn) playBtn.addEventListener('click', handleStart);
    if (card) card.addEventListener('click', handleStart);
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) handleStart(e);
    });

    parent.appendChild(backdrop);
    this.rootEl = backdrop;
  }

  destroy(): void {
    if (this.closeTimerId !== null) {
      window.clearTimeout(this.closeTimerId);
      this.closeTimerId = null;
    }
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
