/**
 * Жива телеметрія Safari iPadOS 17 ➔ Mac та Візуальний Репортер Багів у 1 дотик (`🐞 QaBridge`):
 *
 * 1. Автоматично перехоплює будь-які помилки JS (`window.onerror`, `unhandledrejection`),
 *    биті картинки (`404`) та навігаційні кроки («хлібні крихти») і надсилає на Mac (`POST /__qa/log`).
 * 2. У Тест-режимі (вмикається перемикачем у `🔒 Батьківському куточку` або через `?qa=1`)
 *    показує компактну плаваючу кнопку `🐞 Баг`.
 * 3. При натисканні `🐞 Баг`:
 *    - Миттєво робить Retina-знімок усіх живих `<canvas>` + карток/плиток/кнопок/SVG на екрані iPad.
 *    - Дозволяє просто ТОРКНУТИСЯ ПАЛЬЦЕМ проблемного місця на iPad — там малюється яскрава червона мітка 🎯
 *      і записується точний DOM-елемент під пальцем!
 *    - За 1 клік зберігає `screenshot.png`, `report.json` та `SUMMARY.md` у `bug-reports/latest/` на Mac!
 */

import { ProgressManager } from '../data/ProgressManager';
import { JuicySpring } from '../engine/JuicySpring';

export interface QaBreadcrumb {
  ts: string;
  kind: string;
  detail: string;
}

export interface QaHitElementInfo {
  tag: string;
  id: string;
  className: string;
  text: string;
  rect: { x: number; y: number; w: number; h: number };
}

export interface QaReportPayload {
  createdAt: string;
  category: string;
  note: string;
  url: string;
  userAgent: string;
  viewport: { width: number; height: number; dpr: number };
  screenId: string;
  tapPoint: { x: number; y: number } | null;
  hitElement: QaHitElementInfo | null;
  progressSnapshot: {
    stars: number;
    unlockedWords: number;
    roundsEnabled: Record<number, boolean>;
    mastered: string[];
    practice: string[];
  };
  swActive: boolean;
  breadcrumbs: QaBreadcrumb[];
  screenshotDataUrl: string;
}

const QA_MODE_STORAGE_KEY = 'paw_reading_qa_mode_v1';
const QA_PENDING_REPORTS_KEY = 'paw_reading_qa_pending_reports_v1';

const QUICK_CATEGORIES = [
  '👆 Не натискається',
  '🎨 Вигляд / Верстка',
  '🔇 Звук',
  '🐢 Логіка / Зависло',
];

export class QaBridge {
  private static instance: QaBridge | null = null;

  private qaModeEnabled: boolean = false;
  private breadcrumbs: QaBreadcrumb[] = [];
  private getScreenIdFn: () => string = () => 'unknown';
  private floatingBtnEl: HTMLButtonElement | null = null;
  private overlayEl: HTMLDivElement | null = null;
  private toastEl: HTMLDivElement | null = null;

  static getInstance(): QaBridge {
    if (!QaBridge.instance) {
      QaBridge.instance = new QaBridge();
    }
    return QaBridge.instance;
  }

  init(getScreenId: () => string): void {
    this.getScreenIdFn = getScreenId;
    this.qaModeEnabled = this.readInitialQaMode();
    this.installGlobalErrorListeners();
    this.syncFloatingButton();
    this.flushQueuedReports();
  }

  private readInitialQaMode(): boolean {
    try {
      if (typeof window !== 'undefined' && window.location.search && window.location.search.includes('qa=1')) {
        localStorage.setItem(QA_MODE_STORAGE_KEY, '1');
        return true;
      }
      if (typeof localStorage !== 'undefined') {
        return localStorage.getItem(QA_MODE_STORAGE_KEY) === '1';
      }
    } catch {
      // Ігноруємо у режимі обмеженого сховища
    }
    return false;
  }

  isQaModeEnabled(): boolean {
    return this.qaModeEnabled;
  }

  setQaModeEnabled(enabled: boolean): void {
    this.qaModeEnabled = enabled;
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(QA_MODE_STORAGE_KEY, enabled ? '1' : '0');
      }
    } catch {
      // Ігноруємо
    }
    this.syncFloatingButton();
    this.recordBreadcrumb('qa-mode', enabled ? 'enabled' : 'disabled');
  }

  recordBreadcrumb(kind: string, detail: string): void {
    this.breadcrumbs.push({
      ts: new Date().toISOString(),
      kind,
      detail: detail.slice(0, 260),
    });
    if (this.breadcrumbs.length > 60) {
      this.breadcrumbs.shift();
    }
  }

  private installGlobalErrorListeners(): void {
    if (typeof window === 'undefined') return;

    window.addEventListener(
      'error',
      (ev: Event) => {
        const errEv = ev as ErrorEvent;
        if (errEv && errEv.message) {
          const msg = `${errEv.message} (${errEv.filename || ''}:${errEv.lineno || 0})`;
          this.recordBreadcrumb('js-error', msg);
          this.sendTelemetryLog('error', msg);
          return;
        }
        const target = ev.target as HTMLElement | null;
        if (target && target.tagName === 'IMG') {
          const img = target as HTMLImageElement;
          const retries = Number((img.dataset && img.dataset.imgRetry) || '0');
          if (retries < 2 && img.src && !img.src.startsWith('data:')) {
            if (img.dataset) {
              img.dataset.imgRetry = String(retries + 1);
            }
            const base = img.src.split('?')[0];
            setTimeout(() => {
              img.src = `${base}?r=${retries + 1}&t=${Date.now()}`;
            }, 250 * (retries + 1));
            return;
          }
          const msg = `Broken image: ${img.src}`;
          this.recordBreadcrumb('asset-404', msg);
          this.sendTelemetryLog('error', msg);
        }
      },
      true
    );

    window.addEventListener('unhandledrejection', (ev: PromiseRejectionEvent) => {
      const reason = ev && ev.reason ? String(ev.reason) : 'Unhandled Promise rejection';
      this.recordBreadcrumb('promise-error', reason);
      this.sendTelemetryLog('error', reason);
    });
  }

  sendTelemetryLog(level: 'info' | 'warn' | 'error', message: string): void {
    if (typeof fetch === 'undefined') return;
    const body = JSON.stringify({
      ts: new Date().toISOString(),
      level,
      screenId: this.getScreenIdFn(),
      message,
      viewport:
        typeof window !== 'undefined'
          ? `${window.innerWidth}x${window.innerHeight}@${window.devicePixelRatio || 1}x`
          : '',
    });
    fetch('./__qa/log', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body,
    }).catch(() => {});
  }

  private syncFloatingButton(): void {
    if (typeof document === 'undefined' || !document.body) return;

    if (!this.qaModeEnabled) {
      this.floatingBtnEl?.remove();
      this.floatingBtnEl = null;
      return;
    }

    if (this.floatingBtnEl) return;

    const btn = document.createElement('button');
    btn.id = 'btn-qa-bug-floating';
    btn.setAttribute('aria-label', 'Повідомити про проблему');
    btn.style.position = 'fixed';
    btn.style.right = '18px';
    btn.style.bottom = '16px';
    btn.style.zIndex = '950';
    btn.style.height = '48px';
    btn.style.padding = '0 18px';
    btn.style.borderRadius = '24px';
    btn.style.background = 'linear-gradient(180deg, #EF4444 0%, #B91C1C 100%)';
    btn.style.border = '3px solid #FFFFFF';
    btn.style.boxShadow = '0 6px 0 #7F1D1D, 0 12px 24px rgba(127, 29, 29, 0.35)';
    btn.style.color = '#FFFFFF';
    btn.style.fontSize = '18px';
    btn.style.fontWeight = '800';
    btn.style.display = 'inline-flex';
    btn.style.alignItems = 'center';
    btn.style.gap = '6px';
    btn.textContent = '🐞 Баг';

    JuicySpring.attach(btn, true);
    btn.addEventListener('click', () => this.openBugReporter());

    document.body.appendChild(btn);
    this.floatingBtnEl = btn;
  }

  /**
   * Створює композитний знімок екрана iPad (усі видимі `<canvas>` + DOM-картки, кнопки, тексти та SVG)
   * без сторонніх бібліотек, щоб агент бачив точну картину очима користувача!
   */
  captureScreenCanvas(): HTMLCanvasElement {
    const w = Math.max(320, Math.round(window.innerWidth || 1112));
    const h = Math.max(240, Math.round(window.innerHeight || 834));
    const scale = 1; // 1112×834 px — чіткий і швидкий знімок (~150-280 KB PNG)

    const snap = document.createElement('canvas');
    snap.width = w * scale;
    snap.height = h * scale;

    const ctx = snap.getContext('2d');
    if (!ctx) return snap;

    ctx.fillStyle = '#7DD3FC';
    ctx.fillRect(0, 0, w, h);

    // 0. Фонова 16:9 WebP-панорама Казкової Долини малюється ДО Canvas-рівнів (щоб не перекривати Тосю)
    const activeBackdrops = Array.from(document.querySelectorAll('.sb-backdrop-img.is-active')) as HTMLImageElement[];
    for (const bgImg of activeBackdrops) {
      const r = bgImg.getBoundingClientRect();
      if (r.width <= 2 || r.height <= 2 || !bgImg.complete || bgImg.naturalWidth <= 0) continue;
      try {
        ctx.drawImage(bgImg, r.left, r.top, r.width, r.height);
      } catch {
        // Ігноруємо недовантажений фон
      }
    }

    // 1. Копіюємо фонові та ігрові Canvas-шари
    const allCanvases = Array.from(document.querySelectorAll('canvas'));
    for (const c of allCanvases) {
      if (c === snap || c.style.display === 'none') continue;
      const r = c.getBoundingClientRect();
      if (r.width <= 2 || r.height <= 2) continue;
      try {
        ctx.drawImage(c, r.left, r.top, r.width, r.height);
      } catch {
        // Ігноруємо якщо окремий canvas ще порожній
      }
    }

    // 2. Малюємо основні видимі DOM-блоки, кнопки, 3D-плитки Букваря та SVG-іконки поверх фону
    const domTargets = Array.from(
      document.querySelectorAll(
        '.sb-station-pill, .sb-quick-pill, .sb-title-pill, .btn-circle, .hud-pill, .mode-pill, .bukvar-tile, .word-slot, .character-showcase-card, .character-badge-pill, .btn-primary-next, .btn-secondary-replay, .modal-card, #win-syllable-big, #win-formula, #win-word-title, #ipad-stage img'
      )
    ) as HTMLElement[];

    for (const el of domTargets) {
      if (this.floatingBtnEl && (el === this.floatingBtnEl || this.floatingBtnEl.contains(el))) continue;
      if (el.classList.contains('sb-backdrop-img')) continue;
      const style = typeof getComputedStyle === 'function' ? getComputedStyle(el) : null;
      if (style && (style.display === 'none' || style.visibility === 'hidden' || Number(style.opacity) <= 0.03)) {
        continue;
      }
      const r = el.getBoundingClientRect();
      if (r.width <= 2 || r.height <= 2 || r.bottom < 0 || r.top > h) continue;

      if (el.tagName === 'IMG') {
        try {
          ctx.drawImage(el as HTMLImageElement, r.left, r.top, r.width, r.height);
        } catch {
          // Ігноруємо недовантажені img
        }
        continue;
      }

      // Фон та рамка картки/кнопки/плитки
      const bg = style ? style.backgroundColor : '';
      const radius = style ? parseFloat(style.borderRadius || '18') || 18 : 18;
      ctx.save();
      ctx.beginPath();
      if (typeof ctx.roundRect === 'function') {
        ctx.roundRect(r.left, r.top, r.width, r.height, radius);
      } else {
        ctx.rect(r.left, r.top, r.width, r.height);
      }
      if (bg && bg !== 'rgba(0, 0, 0, 0)' && bg !== 'transparent') {
        ctx.fillStyle = bg;
        ctx.fill();
      } else if (el.classList.contains('btn-primary-next')) {
        ctx.fillStyle = '#10B981';
        ctx.fill();
      } else if (el.classList.contains('mode-pill') && el.classList.contains('active')) {
        ctx.fillStyle = '#0284C7';
        ctx.fill();
      } else if (el.classList.contains('bukvar-tile')) {
        ctx.fillStyle = el.classList.contains('vowel') ? '#FB7185' : '#3B82F6';
        ctx.fill();
      } else {
        ctx.fillStyle = 'rgba(255, 255, 255, 0.90)';
        ctx.fill();
      }
      ctx.strokeStyle = 'rgba(255, 255, 255, 0.88)';
      ctx.lineWidth = 2.5;
      ctx.stroke();

      // Короткий прямий текст елемента (тільки якщо елемент не є контейнером із <img>, як-от .character-showcase-card)
      const hasNestedImage =
        el.classList.contains('character-showcase-card') ||
        (typeof el.querySelector === 'function' && Boolean(el.querySelector('img')));
      const labelNode =
        typeof el.querySelector === 'function'
          ? (el.querySelector('.sb-pill-text') ||
              Array.from(el.querySelectorAll('.sb-quick-short, .sb-quick-full')).find(
                (n) => typeof getComputedStyle !== 'function' || getComputedStyle(n).display !== 'none'
              ))
          : null;
      const directText = ((labelNode ? labelNode.textContent : el.textContent) || '').trim();
      if (!hasNestedImage && directText && directText.length <= 28 && el.children.length <= 3) {
        const fontSize = style ? Math.min(44, Math.max(13, parseFloat(style.fontSize || '20') || 20)) : 20;
        ctx.fillStyle = style && style.color ? style.color : '#0C4A6E';
        ctx.font = `800 ${Math.round(fontSize * 0.88)}px ui-rounded, -apple-system, sans-serif`;
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.fillText(directText, r.left + r.width * 0.5, r.top + r.height * 0.52, r.width - 8);
      }
      ctx.restore();
    }

    return snap;
  }

  private renderAnnotatedDataUrl(
    baseSnapshot: HTMLCanvasElement,
    tapPt: { x: number; y: number } | null,
    category: string
  ): string {
    const out = document.createElement('canvas');
    out.width = baseSnapshot.width;
    out.height = baseSnapshot.height;
    const ctx = out.getContext('2d');
    if (!ctx) return '';

    ctx.drawImage(baseSnapshot, 0, 0);

    if (tapPt) {
      ctx.save();
      // Напівпрозорий червоний ореол
      ctx.fillStyle = 'rgba(239, 68, 68, 0.22)';
      ctx.beginPath();
      ctx.arc(tapPt.x, tapPt.y, 44, 0, Math.PI * 2);
      ctx.fill();

      // Чітке подвійне кільце прицілу 🎯
      ctx.strokeStyle = '#FFFFFF';
      ctx.lineWidth = 7;
      ctx.beginPath();
      ctx.arc(tapPt.x, tapPt.y, 34, 0, Math.PI * 2);
      ctx.stroke();

      ctx.strokeStyle = '#EF4444';
      ctx.lineWidth = 4.5;
      ctx.beginPath();
      ctx.arc(tapPt.x, tapPt.y, 34, 0, Math.PI * 2);
      ctx.stroke();

      // Перехрестя в центрі дотику
      ctx.beginPath();
      ctx.moveTo(tapPt.x - 14, tapPt.y);
      ctx.lineTo(tapPt.x + 14, tapPt.y);
      ctx.moveTo(tapPt.x, tapPt.y - 14);
      ctx.lineTo(tapPt.x, tapPt.y + 14);
      ctx.stroke();

      // Підпис координат поруч із точкою дотику
      const badgeText = `🎯 (${Math.round(tapPt.x)}, ${Math.round(tapPt.y)}) • ${category}`;
      ctx.font = '800 15px ui-rounded, -apple-system, sans-serif';
      const tw = Math.min(360, ctx.measureText(badgeText).width + 20);
      const bx = Math.max(10, Math.min(out.width - tw - 10, tapPt.x - tw * 0.5));
      const by = tapPt.y > 90 ? tapPt.y - 68 : tapPt.y + 46;

      ctx.fillStyle = '#B91C1C';
      ctx.fillRect(bx, by, tw, 28);
      ctx.fillStyle = '#FFFFFF';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(badgeText, bx + tw * 0.5, by + 14, tw - 10);
      ctx.restore();
    }

    try {
      return out.toDataURL('image/png');
    } catch {
      return '';
    }
  }

  private inspectElementAtPoint(x: number, y: number): QaHitElementInfo | null {
    if (typeof document.elementFromPoint !== 'function') return null;
    const prevDisplay = this.overlayEl ? this.overlayEl.style.display : '';
    if (this.overlayEl) this.overlayEl.style.display = 'none';
    const el = document.elementFromPoint(x, y) as HTMLElement | null;
    if (this.overlayEl) this.overlayEl.style.display = prevDisplay;
    if (!el) return null;

    const r = el.getBoundingClientRect();
    return {
      tag: el.tagName.toLowerCase(),
      id: el.id || '',
      className: typeof el.className === 'string' ? el.className : '',
      text: (el.textContent || '').trim().slice(0, 80),
      rect: {
        x: Math.round(r.left),
        y: Math.round(r.top),
        w: Math.round(r.width),
        h: Math.round(r.height),
      },
    };
  }

  openBugReporter(): void {
    this.closeBugReporter();

    // Знімаємо чистий кадр та повний розмір вікна ДО появи вікна репортера й клавіатури iPad!
    const baseSnapshot = this.captureScreenCanvas();
    const initialViewport = {
      width: baseSnapshot.width,
      height: baseSnapshot.height,
      dpr: typeof window !== 'undefined' ? window.devicePixelRatio || 2 : 2,
    };

    let tapPoint: { x: number; y: number } | null = null;
    let hitElement: QaHitElementInfo | null = null;
    let selectedCategory = QUICK_CATEGORIES[0];
    let manuallyMovedPanel = false;

    const overlay = document.createElement('div');
    overlay.style.position = 'fixed';
    overlay.style.inset = '0';
    overlay.style.zIndex = '980';
    overlay.style.background = 'rgba(15, 23, 42, 0.18)';
    overlay.style.border = '5px solid #EF4444';
    this.overlayEl = overlay;

    // Візуальний маркер точки дотику 🎯 на екрані iPad
    const marker = document.createElement('div');
    marker.style.position = 'absolute';
    marker.style.width = '68px';
    marker.style.height = '68px';
    marker.style.borderRadius = '34px';
    marker.style.border = '5px solid #EF4444';
    marker.style.boxShadow = '0 0 0 4px #FFFFFF, 0 8px 24px rgba(239,68,68,0.55)';
    marker.style.background = 'rgba(239, 68, 68, 0.22)';
    marker.style.pointerEvents = 'none';
    marker.style.display = 'none';
    marker.style.alignItems = 'center';
    marker.style.justifyContent = 'center';
    marker.style.fontSize = '24px';
    marker.textContent = '🎯';
    overlay.appendChild(marker);

    // Міні-підказка зверху, коли вікно тимчасово сховано для точного кліку
    const miniPickBanner = document.createElement('div');
    miniPickBanner.style.position = 'absolute';
    miniPickBanner.style.left = '50%';
    miniPickBanner.style.top = '14px';
    miniPickBanner.style.transform = 'translateX(-50%)';
    miniPickBanner.style.padding = '8px 18px';
    miniPickBanner.style.borderRadius = '20px';
    miniPickBanner.style.background = '#B91C1C';
    miniPickBanner.style.color = '#FFFFFF';
    miniPickBanner.style.fontSize = '16px';
    miniPickBanner.style.pointerEvents = 'none';
    miniPickBanner.style.display = 'none';
    miniPickBanner.textContent = '🎯 Торкніться проблемного місця на екрані — вікно повернеться автоматично!';
    overlay.appendChild(miniPickBanner);

    // Перетягувана панель керування (можна рухати за шапку ⠿ або згорнути кнопкою 🎯!)
    const panel = document.createElement('div');
    panel.style.position = 'absolute';
    panel.style.left = `${Math.max(12, Math.round((initialViewport.width - Math.min(620, initialViewport.width * 0.92)) * 0.5))}px`;
    panel.style.top = `${Math.max(12, initialViewport.height - 252)}px`;
    panel.style.width = 'min(620px, 92vw)';
    panel.style.background = 'rgba(255, 255, 255, 0.97)';
    panel.style.borderRadius = '26px';
    panel.style.border = '3px solid #FCA5A5';
    panel.style.boxShadow = '0 18px 42px rgba(15, 23, 42, 0.35)';
    panel.style.padding = '12px 18px 16px 18px';
    panel.innerHTML = `
      <div id="qa-drag-bar" style="
        display:flex;align-items:center;justify-content:space-between;gap:10px;
        padding:6px 10px;margin-bottom:8px;border-radius:14px;background:#FEF2F2;
        cursor:grab;touch-action:none;">
        <span style="font-size:15px;color:#991B1B;">⠿ Перетягни це вікно вбік</span>
        <button id="qa-btn-pick-spot" style="height:34px;padding:0 12px;border-radius:17px;background:#FEE2E2;border:2px solid #EF4444;color:#991B1B;font-size:14px;">🎯 Сховати й ткнути місце</button>
      </div>
      <div id="qa-aim-status" style="font-size:16px;color:#B91C1C;margin-bottom:8px;">
        👆 Торкніться екрана поза вікном (або натисніть «🎯 Сховати й ткнути місце»)!
      </div>
      <div id="qa-cats" style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;"></div>
      <input id="qa-note-input" type="text" placeholder="Коротко що не так (необов'язково — можна 🎤 диктуванням)"
        style="width:100%;height:44px;border-radius:15px;border:2px solid #CBD5E1;padding:0 14px;font-size:16px;font-weight:700;color:#0F172A;margin-bottom:10px;" />
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;">
        <button id="qa-btn-cancel" style="height:46px;padding:0 18px;border-radius:23px;background:#F1F5F9;color:#334155;font-size:17px;">Скасувати</button>
        <button id="qa-btn-send" style="height:48px;padding:0 24px;border-radius:24px;background:linear-gradient(180deg,#EF4444,#B91C1C);color:#FFFFFF;font-size:18px;box-shadow:0 5px 0 #7F1D1D;">📤 Надіслати на Mac</button>
      </div>
    `;
    panel.addEventListener('pointerdown', (e) => e.stopPropagation());
    overlay.appendChild(panel);

    const dragBar = panel.querySelector('#qa-drag-bar') as HTMLDivElement;
    const pickSpotBtn = panel.querySelector('#qa-btn-pick-spot') as HTMLButtonElement;
    const statusEl = panel.querySelector('#qa-aim-status') as HTMLElement;
    const catsBox = panel.querySelector('#qa-cats') as HTMLDivElement;
    const noteInput = panel.querySelector('#qa-note-input') as HTMLInputElement;
    const cancelBtn = panel.querySelector('#qa-btn-cancel') as HTMLButtonElement;
    const sendBtn = panel.querySelector('#qa-btn-send') as HTMLButtonElement;

    // Вільне перетягування вікна баг-репорту пальцем за верхню плашку ⠿
    let panelDrag: { pid: number; startX: number; startY: number; origLeft: number; origTop: number } | null = null;
    dragBar.addEventListener('pointerdown', (e: PointerEvent) => {
      if ((e.target as HTMLElement)?.id === 'qa-btn-pick-spot') return;
      e.stopPropagation();
      manuallyMovedPanel = true;
      panelDrag = {
        pid: e.pointerId,
        startX: e.clientX,
        startY: e.clientY,
        origLeft: parseFloat(panel.style.left || '40') || 40,
        origTop: parseFloat(panel.style.top || '40') || 40,
      };
      dragBar.setPointerCapture(e.pointerId);
    });
    dragBar.addEventListener('pointermove', (e: PointerEvent) => {
      if (!panelDrag || e.pointerId !== panelDrag.pid) return;
      const nx = Math.max(6, Math.min((window.innerWidth || 1112) - 120, panelDrag.origLeft + (e.clientX - panelDrag.startX)));
      const ny = Math.max(6, Math.min((window.innerHeight || 834) - 80, panelDrag.origTop + (e.clientY - panelDrag.startY)));
      panel.style.left = `${Math.round(nx)}px`;
      panel.style.top = `${Math.round(ny)}px`;
    });
    const endPanelDrag = (e: PointerEvent): void => {
      if (panelDrag && e.pointerId === panelDrag.pid) panelDrag = null;
    };
    dragBar.addEventListener('pointerup', endPanelDrag);
    dragBar.addEventListener('pointercancel', endPanelDrag);

    // Режим «Сховати вікно й ткнути точне місце» (закриває клавіатуру і відкриває 100% екрана!)
    pickSpotBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      noteInput.blur();
      panel.style.display = 'none';
      miniPickBanner.style.display = 'block';
    });

    const rebuildCategoryPills = (): void => {
      catsBox.innerHTML = '';
      for (const cat of QUICK_CATEGORIES) {
        const active = cat === selectedCategory;
        const cBtn = document.createElement('button');
        cBtn.style.height = '36px';
        cBtn.style.padding = '0 13px';
        cBtn.style.borderRadius = '18px';
        cBtn.style.fontSize = '14px';
        cBtn.style.background = active ? '#FEE2E2' : '#F8FAFC';
        cBtn.style.border = `2px solid ${active ? '#EF4444' : '#CBD5E1'}`;
        cBtn.style.color = active ? '#991B1B' : '#475569';
        cBtn.textContent = cat;
        cBtn.addEventListener('click', () => {
          selectedCategory = cat;
          rebuildCategoryPills();
        });
        catsBox.appendChild(cBtn);
      }
    };
    rebuildCategoryPills();

    // Торкання будь-де по екрану ставить або переставляє приціл 🎯 і повертає вікно, якщо воно було сховане
    overlay.addEventListener('pointerdown', (e: PointerEvent) => {
      const x = Math.round(e.clientX);
      const y = Math.round(e.clientY);
      tapPoint = { x, y };
      hitElement = this.inspectElementAtPoint(x, y);

      marker.style.display = 'flex';
      marker.style.left = `${x - 34}px`;
      marker.style.top = `${y - 34}px`;

      miniPickBanner.style.display = 'none';
      panel.style.display = 'block';

      if (!manuallyMovedPanel) {
        if (y > initialViewport.height * 0.56) {
          panel.style.top = '16px';
        } else {
          panel.style.top = `${Math.max(16, initialViewport.height - 252)}px`;
        }
      }

      const elDesc = hitElement
        ? `<${hitElement.tag}${hitElement.id ? '#' + hitElement.id : ''}> "${hitElement.text.slice(0, 22)}"`
        : '';
      statusEl.textContent = `🎯 Позначено точку (${x}, ${y}) ${elDesc}`;
      statusEl.style.color = '#15803D';
    });

    cancelBtn.addEventListener('click', () => this.closeBugReporter());

    sendBtn.addEventListener('click', () => {
      sendBtn.disabled = true;
      sendBtn.textContent = '⏳ Надсилаю…';
      const payload = this.buildReportPayload(
        baseSnapshot,
        tapPoint,
        hitElement,
        selectedCategory,
        noteInput.value.trim(),
        initialViewport
      );
      this.submitReportPayload(payload).then((sentLive) => {
        this.closeBugReporter();
        this.showToast(
          sentLive
            ? '✅ Баг-репорт збережено на Mac у папці bug-reports/latest/!'
            : '📥 Збережено у чергу iPad (відправиться на Mac при підключенні Wi-Fi сервера)'
        );
      });
    });

    document.body.appendChild(overlay);
  }

  buildReportPayload(
    baseSnapshot: HTMLCanvasElement,
    tapPoint: { x: number; y: number } | null,
    hitElement: QaHitElementInfo | null,
    category: string,
    note: string,
    viewportOverride?: { width: number; height: number; dpr: number }
  ): QaReportPayload {
    const pm = ProgressManager.getInstance();
    const annotatedPng = this.renderAnnotatedDataUrl(baseSnapshot, tapPoint, category);

    return {
      createdAt: new Date().toISOString(),
      category,
      note,
      url: typeof window !== 'undefined' ? window.location.href || '' : '',
      userAgent: typeof navigator !== 'undefined' ? navigator.userAgent || '' : '',
      viewport: viewportOverride || {
        width: typeof window !== 'undefined' ? window.innerWidth || 1112 : 1112,
        height: typeof window !== 'undefined' ? window.innerHeight || 834 : 834,
        dpr: typeof window !== 'undefined' ? window.devicePixelRatio || 2 : 2,
      },
      screenId: this.getScreenIdFn(),
      tapPoint,
      hitElement,
      progressSnapshot: {
        stars: pm.getStars(),
        unlockedWords: pm.getUnlockedWordsCount(),
        roundsEnabled: {
          1: pm.isRoundEnabled(1),
          2: pm.isRoundEnabled(2),
          3: pm.isRoundEnabled(3),
          4: pm.isRoundEnabled(4),
          5: pm.isRoundEnabled(5),
        },
        mastered: pm.getMasteredItems(),
        practice: pm.getPracticeItems(),
      },
      swActive: typeof navigator !== 'undefined' && Boolean(navigator.serviceWorker?.controller),
      breadcrumbs: this.breadcrumbs.slice(),
      screenshotDataUrl: annotatedPng,
    };
  }

  private async submitReportPayload(payload: QaReportPayload): Promise<boolean> {
    try {
      const resp = await fetch('./__qa/report', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
      if (resp.ok) {
        return true;
      }
    } catch {
      // Якщо локальний сервер на Mac зараз вимкнено — кладемо у локальну чергу
    }

    try {
      if (typeof localStorage !== 'undefined') {
        const raw = localStorage.getItem(QA_PENDING_REPORTS_KEY);
        const list: QaReportPayload[] = raw ? JSON.parse(raw) : [];
        list.push(payload);
        if (list.length > 5) list.shift();
        localStorage.setItem(QA_PENDING_REPORTS_KEY, JSON.stringify(list));
      }
    } catch {
      // Ігноруємо переповнення localStorage
    }
    return false;
  }

  private flushQueuedReports(): void {
    try {
      if (typeof localStorage === 'undefined' || typeof fetch === 'undefined') return;
      const raw = localStorage.getItem(QA_PENDING_REPORTS_KEY);
      if (!raw) return;
      const list: QaReportPayload[] = JSON.parse(raw);
      if (!Array.isArray(list) || list.length === 0) return;

      Promise.all(
        list.map((item) =>
          fetch('./__qa/report', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(item),
          })
        )
      )
        .then((results) => {
          if (results.every((r) => r.ok)) {
            localStorage.removeItem(QA_PENDING_REPORTS_KEY);
          }
        })
        .catch(() => {});
    } catch {
      // Ігноруємо
    }
  }

  closeBugReporter(): void {
    this.overlayEl?.remove();
    this.overlayEl = null;
  }

  private showToast(text: string): void {
    this.toastEl?.remove();
    const toast = document.createElement('div');
    toast.style.position = 'fixed';
    toast.style.left = '50%';
    toast.style.top = '20px';
    toast.style.transform = 'translateX(-50%)';
    toast.style.zIndex = '995';
    toast.style.background = '#15803D';
    toast.style.color = '#FFFFFF';
    toast.style.padding = '12px 24px';
    toast.style.borderRadius = '24px';
    toast.style.border = '3px solid #BBF7D0';
    toast.style.boxShadow = '0 12px 28px rgba(21, 128, 61, 0.35)';
    toast.style.fontSize = '18px';
    toast.textContent = text;
    document.body.appendChild(toast);
    this.toastEl = toast;

    setTimeout(() => {
      toast.remove();
      if (this.toastEl === toast) this.toastEl = null;
    }, 3400);
  }
}
