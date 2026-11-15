/**
 * Точка входу «Лапо-Місія» v3.0 (Цуценя Тося) для iPad Pro 10.5" (iPadOS 17 • 120Hz ProMotion).
 * Етап 2: 120Hz фізика JuicySpring, SoundManager (playback сесія), LevelRepository, ProgressManager,
 * 4 фонтани частинок ConfettiOverlay та «Свято бульбашок».
 */

import { SoundManager } from './audio/SoundManager';
import { LevelRepository } from './data/LevelRepository';
import { ProgressManager } from './data/ProgressManager';
import { JuicySpring, registerTactileMicroClick } from './engine/JuicySpring';
import { BubblePartyOverlay } from './views/BubblePartyOverlay';
import { ConfettiOverlay, ParticleTheme } from './views/ConfettiOverlay';

function installChildProofSafariGuards(): void {
  document.addEventListener('gesturestart', (e: Event) => e.preventDefault(), { passive: false });
  document.addEventListener('gesturechange', (e: Event) => e.preventDefault(), { passive: false });
  document.addEventListener('gestureend', (e: Event) => e.preventDefault(), { passive: false });
  document.addEventListener('contextmenu', (e: Event) => e.preventDefault());
  document.addEventListener(
    'touchmove',
    (e: TouchEvent) => {
      if (e.touches.length > 1) {
        e.preventDefault();
      }
    },
    { passive: false }
  );
}

function bootstrapCoreApp(): void {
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

  const totalWords = LevelRepository.getAllWordTasks().length;
  root.innerHTML = `
    <div class="screen-root" style="align-items:center;justify-content:center;gap:18px;text-align:center;padding:32px;">
      <img id="hero-tosia" src="icons/apple-touch-icon-167x167.png" width="134" height="134" alt="Цуценя Тося" style="border-radius:32px;box-shadow:0 12px 28px rgba(12,74,110,0.22);pointer-events:auto;" />
      <h1 class="valley-header-title">Лапо-Місія v3.0 • Цуценя Тося</h1>
      <p style="font-size:22px;margin:0;">⭐ ${progressManager.getStars()} • 🐾 ${progressManager.getUnlockedWordsCount()}/${totalWords} слів</p>
      <button id="btn-test-juicy" class="btn-primary-next">Перевірити 120Hz Зірочки! ✨</button>
    </div>
  `;

  confetti.mount(document.body);
  bubbleParty.mount(document.body);

  const testBtn = document.getElementById('btn-test-juicy');
  JuicySpring.attach(testBtn, true);
  if (testBtn) {
    testBtn.addEventListener('click', () => {
      confetti.burstTheme(ParticleTheme.RAINBOW_STARS);
      soundManager.playRandomPraise();
    });
  }
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootstrapCoreApp);
  } else {
    bootstrapCoreApp();
  }
}
