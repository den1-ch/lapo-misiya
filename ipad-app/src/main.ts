/**
 * Точка входу «Лапо-Місія» v3.0 (Цуценя Тося) для iPad Pro 10.5" (iPadOS 17 • 120Hz ProMotion).
 * Етап 1: Child-Proof захист WebKit-жестів та ініціалізація адаптивної сцени 1112×834 pt.
 */

function installChildProofSafariGuards(): void {
  // Блокуємо випадковий мультитач-зум двома дитячими долоньками у Safari 17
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

function bootstrapStageShell(): void {
  installChildProofSafariGuards();
  const root = document.getElementById('ipad-stage');
  if (!root) return;

  root.innerHTML = `
    <div class="screen-root" style="align-items:center;justify-content:center;gap:18px;text-align:center;padding:32px;">
      <img src="icons/apple-touch-icon-167x167.png" width="134" height="134" alt="Цуценя Тося" style="border-radius:32px;box-shadow:0 12px 28px rgba(12,74,110,0.22);" />
      <h1 class="valley-header-title">Лапо-Місія v3.0 • Цуценя Тося</h1>
      <p style="font-size:22px;color:#0C4A6E;margin:0;">120Hz ProMotion iPadOS 17 Каркас готовий (1112 × 834 pt)</p>
    </div>
  `;
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootstrapStageShell);
  } else {
    bootstrapStageShell();
  }
}
