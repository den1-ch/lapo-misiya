/**
 * Легкий роутер екранів «Лапо-Місія» (PWA / iPadOS):
 * гарантує миттєві переходи без перезавантаження WebAudio чи PWA-кешу,
 * та автоматично очищає таймери й 120Hz підписки попереднього екрана.
 */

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
  STICKERS: 'stickers',
} as const;

export type ScreenIdValue = (typeof ScreenId)[keyof typeof ScreenId];

export interface AppScreen {
  mount(container: HTMLElement): void;
  destroy(): void;
}

export interface AppContext {
  readonly soundManager: SoundManager;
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

    this.context.soundManager.cancelPendingSequences();
    this.context.soundManager.stopLoop();
    this.context.bubbleParty.stopParty(false);

    if (this.currentScreen) {
      this.currentScreen.destroy();
      this.currentScreen = null;
    }

    this.root.innerHTML = '';
    this.currentScreenId = id;
    if (DEV_QA && this.qaHooks) {
      this.qaHooks.recordBreadcrumb('navigate', id);
    }
    const nextScreen = factory(this.context);
    this.currentScreen = nextScreen;
    nextScreen.mount(this.root);
  }

  refreshCurrent(): void {
    if (this.currentScreenId) {
      this.navigate(this.currentScreenId);
    }
  }
}
