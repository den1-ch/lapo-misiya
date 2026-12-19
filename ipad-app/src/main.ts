/**
 * Головна точка входу «Лапо-Місія» (Цуценя Тося) — Web / PWA та Capacitor iOS:
 * - Підключає всі 5 ігрових станцій + Батьківський куточок із математичним шлюзом
 * - Активує 120Hz ProMotion пружини, Safari WebAudio сесію та 100% офлайн Service Worker
 */

import { HomeMusicController } from './audio/HomeMusicController';
import { SoundManager } from './audio/SoundManager';
import { ProgressManager } from './data/ProgressManager';
import { ValleyStylePreferences } from './data/ValleyStylePreferences';
import { startActivityPing } from './engine/ActivityPing';
import { enforceAllowedOrigin } from './engine/DomainGuard';
import { registerTactileMicroClick } from './engine/JuicySpring';
import { DEV_QA } from './ports/buildFlags';
import { QaBridge } from './qa/QaBridge';
import { BalloonPopScreen } from './screens/BalloonPopScreen';
import { MemoryGameScreen } from './screens/MemoryGameScreen';
import { ParentDashboardModal } from './screens/ParentDashboardModal';
import { AppContext, ScreenId, ScreenIdValue, ScreenRouter } from './screens/ScreenRouter';
import { StickerBookScreen } from './screens/StickerBookScreen';
import { StorybookValleyScreen } from './screens/StorybookValleyScreen';
import { SyllableBridgeScreen } from './screens/SyllableBridgeScreen';
import { SyllableTrainScreen } from './screens/SyllableTrainScreen';
import { ValleyHomeScreen } from './screens/ValleyHomeScreen';
import { WordBuilderScreen } from './screens/WordBuilderScreen';
import { BubblePartyOverlay } from './views/BubblePartyOverlay';
import { ConfettiOverlay } from './views/ConfettiOverlay';
import { WelcomeSplashOverlay } from './views/WelcomeSplashOverlay';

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

interface CapacitorGlobal {
  isNativePlatform?: () => boolean;
}

function isCapacitorNative(): boolean {
  if (typeof window === 'undefined') return false;
  const cap = (window as unknown as { Capacitor?: CapacitorGlobal }).Capacitor;
  return Boolean(cap && typeof cap.isNativePlatform === 'function' && cap.isNativePlatform());
}

function showCalmSwUpdateBanner(onReload: () => void): void {
  if (typeof document === 'undefined' || !document.body) return;
  if (document.getElementById('sw-update-banner')) return;

  const banner = document.createElement('div');
  banner.id = 'sw-update-banner';
  banner.setAttribute('role', 'status');
  banner.style.position = 'fixed';
  banner.style.left = '50%';
  banner.style.bottom = '18px';
  banner.style.transform = 'translateX(-50%)';
  banner.style.zIndex = '940';
  banner.style.display = 'inline-flex';
  banner.style.alignItems = 'center';
  banner.style.gap = '10px';
  banner.style.padding = '10px 14px 10px 18px';
  banner.style.borderRadius = '26px';
  banner.style.background = 'rgba(12, 74, 110, 0.96)';
  banner.style.border = '2px solid #7DD3FC';
  banner.style.boxShadow = '0 10px 26px rgba(15, 23, 42, 0.28)';
  banner.style.color = '#FFFFFF';
  banner.style.fontSize = '15px';
  banner.style.fontWeight = '800';
  banner.innerHTML = `
    <span>✨ Доступне оновлення гри</span>
    <button id="btn-sw-apply-update" type="button" style="height:34px;padding:0 14px;border-radius:17px;background:#38BDF8;color:#0C4A6E;font-size:14px;font-weight:900;">Оновити</button>
    <button id="btn-sw-dismiss-update" type="button" aria-label="Сховати" style="width:30px;height:30px;border-radius:15px;background:rgba(255,255,255,0.16);color:#E0F2FE;font-size:14px;">✕</button>
  `;

  const applyBtn = banner.querySelector('#btn-sw-apply-update') as HTMLButtonElement | null;
  const dismissBtn = banner.querySelector('#btn-sw-dismiss-update') as HTMLButtonElement | null;
  if (applyBtn) {
    applyBtn.addEventListener('click', () => {
      banner.remove();
      onReload();
    });
  }
  if (dismissBtn) {
    dismissBtn.addEventListener('click', () => banner.remove());
  }

  document.body.appendChild(banner);
}

function registerOfflineServiceWorker(router: ScreenRouter): void {
  if (typeof window === 'undefined' || !('serviceWorker' in navigator)) return;
  if (isCapacitorNative()) return;

  const isSecureContextForSw =
    window.location.protocol === 'https:' ||
    window.location.hostname === 'localhost' ||
    window.location.hostname === '127.0.0.1';
  if (!isSecureContextForSw) return;

  const hadController = Boolean(navigator.serviceWorker.controller);
  let pendingUpdate = false;
  let isRefreshing = false;

  const triggerReload = (): boolean => {
    if (isRefreshing) return false;
    isRefreshing = true;
    if (typeof window.location.reload === 'function') {
      window.location.reload();
    }
    return true;
  };

  router.setBeforeNavigateHook((nextId: ScreenIdValue): boolean => {
    if (pendingUpdate && nextId === ScreenId.VALLEY) {
      pendingUpdate = false;
      return !triggerReload();
    }
    return true;
  });

  navigator.serviceWorker.addEventListener('controllerchange', () => {
    if (!hadController) return;
    pendingUpdate = true;
    if (router.getCurrentScreenId() === ScreenId.VALLEY) {
      showCalmSwUpdateBanner(() => {
        pendingUpdate = false;
        triggerReload();
      });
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

  const win = window as unknown as { __APP_VERSION__?: string };
  win.__APP_VERSION__ = 'v6.11';
  console.log(
    '%c🐾 Лапо-Місія v6.11 • Цуценя Тося завантажено!',
    'background: #0284C7; color: #FFFFFF; font-size: 14px; font-weight: bold; padding: 4px 10px; border-radius: 6px;'
  );

  const root = document.getElementById('ipad-stage');
  if (!root) return;
  if (!enforceAllowedOrigin(root)) return;

  startActivityPing('v6.11');

  const soundManager = SoundManager.getInstance();
  soundManager.init();
  const homeMusic = HomeMusicController.getInstance(soundManager);
  registerTactileMicroClick(() => {
    soundManager.playEffectPitched('snd_pop', 1.32, 0.14);
  });

  const progressManager = ProgressManager.getInstance();

  const confetti = new ConfettiOverlay();
  const bubbleParty = new BubblePartyOverlay(confetti);
  confetti.mount(document.body);
  bubbleParty.mount(document.body);

  const router = new ScreenRouter(root);
  registerOfflineServiceWorker(router);

  const parentModal = new ParentDashboardModal(soundManager, progressManager, () => {
    router.refreshCurrent();
  });

  if (DEV_QA) {
    const qa = QaBridge.getInstance();
    qa.init(() => router.getCurrentScreenId() || 'valley');
    router.setQaHooks(qa);
    parentModal.setQaHooks(qa);
  }

  const appCtx: AppContext = {
    soundManager,
    homeMusic,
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
  router.register(ScreenId.VALLEY, (ctx) =>
    ValleyStylePreferences.getInstance().isStorybook()
      ? new StorybookValleyScreen(ctx)
      : new ValleyHomeScreen(ctx)
  );
  router.register(ScreenId.BRIDGE, (ctx) => new SyllableBridgeScreen(ctx));
  router.register(ScreenId.BALLOONS, (ctx) => new BalloonPopScreen(ctx));
  router.register(ScreenId.TRAIN, (ctx) => new SyllableTrainScreen(ctx));
  router.register(ScreenId.WORDS, (ctx) => new WordBuilderScreen(ctx));
  router.register(ScreenId.MEMORY, (ctx) => new MemoryGameScreen(ctx));
  router.register(ScreenId.STICKERS, (ctx) => new StickerBookScreen(ctx));

  const showWelcomeSplash = WelcomeSplashOverlay.shouldShow();
  if (showWelcomeSplash) {
    homeMusic.setDeferredUntilSplashClose(true);
  }

  router.navigate(ScreenId.VALLEY);

  if (showWelcomeSplash) {
    const splash = new WelcomeSplashOverlay(() => {
      soundManager.unlockFromUserGesture();
      soundManager.playPop();
      homeMusic.releaseSplashDeferral();
    });
    splash.mount(document.body);
  }
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootstrapApp);
  } else {
    bootstrapApp();
  }
}
