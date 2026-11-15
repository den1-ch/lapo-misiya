/**
 * Головна точка входу «Лапо-Місія» v3.0 (Цуценя Тося) для iPad Pro 10.5" (iPadOS 17).
 */

import { SoundManager } from './audio/SoundManager';
import { ProgressManager } from './data/ProgressManager';
import { JuicySpring, registerTactileMicroClick } from './engine/JuicySpring';
import { BalloonPopScreen } from './screens/BalloonPopScreen';
import { AppContext, AppScreen, ScreenId, ScreenIdValue, ScreenRouter } from './screens/ScreenRouter';
import { SyllableBridgeScreen } from './screens/SyllableBridgeScreen';
import { SyllableTrainScreen } from './screens/SyllableTrainScreen';
import { ValleyHomeScreen } from './screens/ValleyHomeScreen';
import { WordBuilderScreen } from './screens/WordBuilderScreen';
import { BubblePartyOverlay } from './views/BubblePartyOverlay';
import { ConfettiOverlay } from './views/ConfettiOverlay';

function installChildProofSafariGuards(): void {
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

function createComingSoonScreen(title: string, ctx: AppContext): AppScreen {
  let el: HTMLDivElement | null = null;
  return {
    mount(container: HTMLElement): void {
      el = document.createElement('div');
      el.className = 'screen-root';
      el.style.alignItems = 'center';
      el.style.justifyContent = 'center';
      el.style.gap = '20px';
      el.innerHTML = `
        <div class="character-showcase-card">
          <h2 style="margin:0;font-size:32px;">${title}</h2>
          <button id="btn-back-home" class="btn-primary-next">🏠 До Долини Пригод</button>
        </div>
      `;
      container.appendChild(el);
      const backBtn = el.querySelector('#btn-back-home') as HTMLButtonElement;
      JuicySpring.attach(backBtn, true);
      backBtn.addEventListener('click', () => ctx.navigate(ScreenId.VALLEY));
    },
    destroy(): void {
      el?.remove();
      el = null;
    },
  };
}

function bootstrapApp(): void {
  installChildProofSafariGuards();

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

  const appCtx: AppContext = {
    soundManager,
    progressManager,
    confetti,
    bubbleParty,
    navigate(screenId: ScreenIdValue): void {
      router.navigate(screenId);
    },
    openParentGate(): void {
      soundManager.playEffect('snd_pop');
    },
  };

  router.setContext(appCtx);
  router.register(ScreenId.VALLEY, (ctx) => new ValleyHomeScreen(ctx));
  router.register(ScreenId.BRIDGE, (ctx) => new SyllableBridgeScreen(ctx));
  router.register(ScreenId.BALLOONS, (ctx) => new BalloonPopScreen(ctx));
  router.register(ScreenId.TRAIN, (ctx) => new SyllableTrainScreen(ctx));
  router.register(ScreenId.WORDS, (ctx) => new WordBuilderScreen(ctx));
  router.register(ScreenId.STICKERS, (ctx) => createComingSoonScreen('Альбом друзів', ctx));

  router.navigate(ScreenId.VALLEY);
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootstrapApp);
  } else {
    bootstrapApp();
  }
}
