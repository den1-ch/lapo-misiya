/**
 * Легкий роутер екранів «Лапо-Місія» (PWA / iPadOS):
 * гарантує миттєві переходи без перезавантаження WebAudio чи PWA-кешу,
 * та автоматично очищає таймери й 120Hz підписки попереднього екрана.
 */

import { HomeMusicController } from '../audio/HomeMusicController';
import { SoundManager } from '../audio/SoundManager';
import { ProgressManager } from '../data/ProgressManager';
import { DEV_QA, DevQaHooks } from '../ports/buildFlags';
import { ConfettiOverlay } from '../views/ConfettiOverlay';
import { BubblePartyOverlay } from '../views/BubblePartyOverlay';

export const ScreenId = {
  VALLEY: 'valley',
  BRIDGE: 'bridge',
  BALLOONS: 'balloons',
  TRAIN: 'train',
  WORDS: 'words',
  MEMORY: 'memory',
  STICKERS: 'stickers',
} as const;

export type ScreenIdValue = (typeof ScreenId)[keyof typeof ScreenId];

export interface AppScreen {
  mount(container: HTMLElement): void;
  destroy(): void;
}

export interface AppContext {
  readonly soundManager: SoundManager;
  readonly homeMusic?: HomeMusicController;
  readonly progressManager: ProgressManager;
  readonly confetti: ConfettiOverlay;
  readonly bubbleParty: BubblePartyOverlay;
  navigate(screenId: ScreenIdValue): void;
  openParentGate(): void;
}

export type ScreenFactory = (ctx: AppContext) => AppScreen;

export class ScreenRouter {
  private readonly root: HTMLElement;
  private readonly factories: Map<ScreenIdValue, ScreenFactory> = new Map();
  private currentScreen: AppScreen | null = null;
  private currentScreenId: ScreenIdValue | null = null;
  private context!: AppContext;
  private qaHooks: DevQaHooks | null = null;
  private beforeNavigateHook: ((nextId: ScreenIdValue) => boolean) | null = null;
  private isRecovering: boolean = false;

  constructor(root: HTMLElement) {
    this.root = root;
  }

  setContext(ctx: AppContext): void {
    this.context = ctx;
  }

  setQaHooks(hooks: DevQaHooks): void {
    this.qaHooks = hooks;
  }

  setBeforeNavigateHook(cb: (nextId: ScreenIdValue) => boolean): void {
    this.beforeNavigateHook = cb;
  }

  register(id: ScreenIdValue, factory: ScreenFactory): void {
    this.factories.set(id, factory);
  }

  has(id: ScreenIdValue): boolean {
    return this.factories.has(id);
  }

  getCurrentScreenId(): ScreenIdValue | null {
    return this.currentScreenId;
  }

  navigate(id: ScreenIdValue): void {
    if (this.beforeNavigateHook && !this.beforeNavigateHook(id)) {
      return;
    }

    const factory = this.factories.get(id);
    if (!factory) return;

    if (this.currentScreen) {
      try {
        this.currentScreen.destroy();
      } catch (err: unknown) {
        console.warn('ScreenRouter: помилка при очищенні попереднього екрана:', err);
      }
      this.currentScreen = null;
    }

    this.context.soundManager.cancelPendingSequences();
    this.context.soundManager.stopLoop();
    if (id !== ScreenId.VALLEY) {
      this.context.homeMusic?.leaveValley(320);
    }
    this.context.bubbleParty.stopParty(false);

    this.root.innerHTML = '';
    this.currentScreenId = id;
    if (DEV_QA && this.qaHooks) {
      this.qaHooks.recordBreadcrumb('navigate', id);
    }

    let nextScreen: AppScreen | null = null;
    try {
      nextScreen = factory(this.context);
      this.currentScreen = nextScreen;
      nextScreen.mount(this.root);
    } catch (err: unknown) {
      console.warn(`ScreenRouter: перехоплено збій екрана "${id}", безпечне відновлення:`, err);
      if (nextScreen) {
        try {
          nextScreen.destroy();
        } catch {
          // Ігноруємо вторинну помилку під час очищення
        }
      }
      this.currentScreen = null;
      this.root.innerHTML = '';
      this.context.soundManager.stopAll();
      this.context.bubbleParty.stopParty(false);

      if (id !== ScreenId.VALLEY && !this.isRecovering && this.factories.has(ScreenId.VALLEY)) {
        this.isRecovering = true;
        try {
          this.navigate(ScreenId.VALLEY);
        } finally {
          this.isRecovering = false;
        }
        return;
      }

      this.currentScreenId = null;
      this.renderFallbackRecoveryCard();
    }
  }

  private renderFallbackRecoveryCard(): void {
    const wrap = document.createElement('div');
    wrap.className = 'modal-backdrop';
    wrap.innerHTML = `
      <div class="modal-card" style="max-width:420px;text-align:center;">
        <div style="font-size:46px;line-height:1;">🐾</div>
        <h2 style="margin:10px 0 6px;font-size:24px;">Тося перезапускає пригоду</h2>
        <p style="margin:0 0 18px;font-size:16px;font-weight:700;color:#475569;">
          Сталася тимчасова помилка відображення. Натисніть кнопку, щоб повернутися до Долини Пригод.
        </p>
        <button id="btn-router-recover" type="button" class="btn-primary-next">🏡 До Долини</button>
      </div>
    `;
    const btn = wrap.querySelector('#btn-router-recover') as HTMLButtonElement | null;
    if (btn) {
      btn.addEventListener('click', () => this.navigate(ScreenId.VALLEY));
    }
    this.root.appendChild(wrap);
  }

  refreshCurrent(): void {
    if (this.currentScreenId) {
      this.navigate(this.currentScreenId);
    }
  }
}
