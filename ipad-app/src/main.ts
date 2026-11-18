/**
 * Головна точка входу «Лапо-Місія» v3.0 (Цуценя Тося) для iPad Pro 10.5" (iPadOS 17):
 * - Підключає всі 5 ігрових станцій + Батьківський куточок із математичним шлюзом
 * - Активує 120Hz ProMotion пружини, Safari WebAudio сесію та 100% офлайн Service Worker
 */

import { SoundManager } from './audio/SoundManager';
import { ProgressManager } from './data/ProgressManager';
import { registerTactileMicroClick } from './engine/JuicySpring';
import { QaBridge } from './qa/QaBridge';
import { BalloonPopScreen } from './screens/BalloonPopScreen';
import { ParentDashboardModal } from './screens/ParentDashboardModal';
import { AppContext, ScreenId, ScreenIdValue, ScreenRouter } from './screens/ScreenRouter';
import { StickerBookScreen } from './screens/StickerBookScreen';
import { SyllableBridgeScreen } from './screens/SyllableBridgeScreen';
import { SyllableTrainScreen } from './screens/SyllableTrainScreen';
import { ValleyHomeScreen } from './screens/ValleyHomeScreen';
import { WordBuilderScreen } from './screens/WordBuilderScreen';
import { BubblePartyOverlay } from './views/BubblePartyOverlay';
import { ConfettiOverlay } from './views/ConfettiOverlay';

function installChildProofSafariGuards(): void {
  // 1. Блокуємо подвійний тап для Smart Zoom у Safari iPadOS 17+ (включно з SVG-картою Долини Пригод!)
  document.addEventListener('dblclick', (e) => e.preventDefault(), { passive: false, capture: true });

  let lastTouchEndMs = 0;
  document.addEventListener(
    'touchend',
    (e) => {
      const now = Date.now();
      const target = e.target as HTMLElement | null;
      const isTextInput = target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA');
      if (!isTextInput && now - lastTouchEndMs <= 340 && e.changedTouches && e.changedTouches.length === 1) {
        // Якщо другий швидкий тап по фону/SVG/карті — блокуємо нативний Safari Double-Tap Zoom
        const interactiveBtn = target && typeof target.closest === 'function'
          ? target.closest('button, a, .bukvar-tile, .word-slot')
          : null;
        if (!interactiveBtn) {
          e.preventDefault();
        }
      }
      lastTouchEndMs = now;
    },
    { passive: false }
  );

  // 2. Блокуємо жести масштабування двома пальцями та контекстне меню
  document.addEventListener('gesturestart', (e) => e.preventDefault(), { passive: false });
  document.addEventListener('gesturechange', (e) => e.preventDefault(), { passive: false });
  document.addEventListener('gestureend', (e) => e.preventDefault(), { passive: false });
  document.addEventListener('contextmenu', (e) => e.preventDefault());
  document.addEventListener(
    'touchmove',
    (e) => {
      if (e.touches.length > 1) {
        e.preventDefault();
      }
    },
    { passive: false }
  );
}

function registerOfflineServiceWorker(): void {
  if (typeof window === 'undefined' || !('serviceWorker' in navigator)) return;
  const isSecureContextForSw =
    window.location.protocol === 'https:' ||
    window.location.hostname === 'localhost' ||
    window.location.hostname === '127.0.0.1';
  if (!isSecureContextForSw) return;

  let isRefreshing = false;
  navigator.serviceWorker.addEventListener('controllerchange', () => {
    if (!isRefreshing) {
      isRefreshing = true;
      window.location.reload();
    }
  });

  const doRegister = (): void => {
    navigator.serviceWorker
      .register('./sw.js')
      .then((reg) => {
        reg.update().catch(() => undefined);
      })
      .catch((err: unknown) => {
        const win = window as unknown as { __tosiaSwError?: string };
        win.__tosiaSwError = err instanceof Error ? err.message : String(err);
      });
  };

  if (document.readyState === 'complete') {
    doRegister();
  } else {
    window.addEventListener('load', doRegister, { once: true });
  }
}

function bootstrapApp(): void {
  installChildProofSafariGuards();
  registerOfflineServiceWorker();

  const win = window as unknown as { __APP_VERSION__?: string };
  win.__APP_VERSION__ = 'v3.14';
  console.log(
    '%c🐾 Лапо-Місія v3.14 • Цуценя Тося завантажено!',
    'background: #0284C7; color: #FFFFFF; font-size: 14px; font-weight: bold; padding: 4px 10px; border-radius: 6px;'
  );

  const soundManager = SoundManager.getInstance();
  soundManager.init();
  registerTactileMicroClick(() => {
    soundManager.playEffectPitched('snd_pop', 1.32, 0.14);
  });

  const progressManager = ProgressManager.getInstance();
  const root = document.getElementById('ipad-stage');
  if (!root) return;

  const confetti = new ConfettiOverlay();
  const bubbleParty = new BubblePartyOverlay(confetti);
  confetti.mount(document.body);
  bubbleParty.mount(document.body);

  const router = new ScreenRouter(root);
  QaBridge.getInstance().init(() => router.getCurrentScreenId() || 'valley');
  const parentModal = new ParentDashboardModal(soundManager, progressManager, () => {
    router.refreshCurrent();
  });

  const appCtx: AppContext = {
    soundManager,
    progressManager,
    confetti,
    bubbleParty,
    navigate(screenId: ScreenIdValue): void {
      router.navigate(screenId);
    },
    openParentGate(): void {
      parentModal.openMathGate();
    },
  };

  router.setContext(appCtx);
  router.register(ScreenId.VALLEY, (ctx) => new ValleyHomeScreen(ctx));
  router.register(ScreenId.BRIDGE, (ctx) => new SyllableBridgeScreen(ctx));
  router.register(ScreenId.BALLOONS, (ctx) => new BalloonPopScreen(ctx));
  router.register(ScreenId.TRAIN, (ctx) => new SyllableTrainScreen(ctx));
  router.register(ScreenId.WORDS, (ctx) => new WordBuilderScreen(ctx));
  router.register(ScreenId.STICKERS, (ctx) => new StickerBookScreen(ctx));

  router.navigate(ScreenId.VALLEY);
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootstrapApp);
  } else {
    bootstrapApp();
  }
}
