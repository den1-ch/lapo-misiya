/**
 * Експериментальний головний екран «Казкова Долина Пригод» (storybook, Рівень 4 — screens/):
 * - 3 піксельно-узгоджені широкоформатні 16:9 WebP-ілюстрації (🌅 Ранок / ☀️ День / 🌙 Вечір) на весь екран
 * - Жива анімована Цуценя Тося (`#sb-valley-doggy`) на сонячній стежці в серці Долини з привітною бульбашкою
 * - 6 інтерактивних станцій + нижня 6-кнопкова панель швидкого переходу (2×3 на телефонах) + 120Hz амбієнтний Canvas
 */

import { JuicySpring } from '../engine/JuicySpring';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { StorybookAmbientCanvas } from '../views/StorybookAmbientCanvas';
import {
  buildStorybookHotspotsHtml,
  buildStorybookOverlaySvg,
  buildStorybookQuickbarHtml,
  STORYBOOK_BACKDROP_URLS,
  STORYBOOK_DOGGY_CHEERS,
  STORYBOOK_DOGGY_POS,
  STORYBOOK_STAR_ICON_SVG,
  STORYBOOK_STATIONS,
  STORYBOOK_TOD_THEMES,
  StorybookStationKey,
  StorybookTodKey,
} from '../views/StorybookValleyScene';
import { AppContext, AppScreen, ScreenId, ScreenIdValue } from './ScreenRouter';

const STORYBOOK_SCREEN_MAP: Record<StorybookStationKey, ScreenIdValue> = {
  bridge: ScreenId.BRIDGE,
  balloons: ScreenId.BALLOONS,
  train: ScreenId.TRAIN,
  words: ScreenId.WORDS,
  memory: ScreenId.MEMORY,
  album: ScreenId.STICKERS,
};

export class StorybookValleyScreen implements AppScreen {
  private static sessionTodKey: StorybookTodKey | null = null;
  static resetSessionTimeOfDay(): void {
    StorybookValleyScreen.sessionTodKey = null;
  }

  private readonly ctx: AppContext;
  private rootEl: HTMLDivElement | null = null;
  private mascot: PuppyMascotCanvas | null = null;
  private valleyMascot: PuppyMascotCanvas | null = null;
  private doggyBubbleEl: HTMLSpanElement | null = null;
  private ambient: StorybookAmbientCanvas | null = null;
  private currentTodKey: StorybookTodKey = 'day';
  private launchTimerId: number | null = null;
  private isLaunching: boolean = false;
  private isDestroyed: boolean = false;
  private lastTapMs: number = 0;
  private doggyCheerIdx: number = 0;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
  }

  private static detectAutoTimeOfDay(): StorybookTodKey {
    const hour = new Date().getHours();
    if (hour >= 6 && hour <= 10) return 'morning';
    if (hour >= 11 && hour <= 17) return 'day';
    return 'evening';
  }

  mount(container: HTMLElement): void {
    this.isDestroyed = false;
    this.isLaunching = false;

    const root = document.createElement('div');
    root.className = 'screen-root sb-valley-root';
    this.rootEl = root;

    const starsCount = this.ctx.progressManager.getStars();
    this.currentTodKey = StorybookValleyScreen.sessionTodKey || StorybookValleyScreen.detectAutoTimeOfDay();
    const initialTheme = STORYBOOK_TOD_THEMES[this.currentTodKey] || STORYBOOK_TOD_THEMES.day;

    // 1. Повноекранний контейнер панорами (монтується ДО HUD для коректного порядку в DOM та QaBridge)
    const viewport = document.createElement('div');
    viewport.className = `sb-valley-viewport tod-${this.currentTodKey}`;

    const stageWrap = document.createElement('div');
    stageWrap.className = 'sb-stage-frame';
    stageWrap.innerHTML = `
      <div class="sb-scene-stage" role="region" aria-label="Ілюстрована карта Казкової Долини Пригод">
        <img id="sb-bg-morning" class="sb-backdrop-img${this.currentTodKey === 'morning' ? ' is-active' : ''}" src="${STORYBOOK_BACKDROP_URLS.morning}" loading="eager" decoding="async" draggable="false" alt="" aria-hidden="true" />
        <img id="sb-bg-day" class="sb-backdrop-img${this.currentTodKey === 'day' ? ' is-active' : ''}" src="${STORYBOOK_BACKDROP_URLS.day}" loading="eager" decoding="async" draggable="false" alt="" aria-hidden="true" />
        <img id="sb-bg-evening" class="sb-backdrop-img${this.currentTodKey === 'evening' ? ' is-active' : ''}" src="${STORYBOOK_BACKDROP_URLS.evening}" loading="eager" decoding="async" draggable="false" alt="" aria-hidden="true" />
        ${buildStorybookOverlaySvg(initialTheme)}
        <div class="sb-hotspots-layer">${buildStorybookHotspotsHtml()}</div>
        <button id="sb-valley-doggy" type="button" class="sb-valley-doggy" aria-label="Цуценя Тося на стежці" style="left:${STORYBOOK_DOGGY_POS.leftPct}%;top:${STORYBOOK_DOGGY_POS.topPct}%;">
          <span id="sb-doggy-bubble" class="sb-doggy-bubble">${initialTheme.greeting}</span>
          <span class="sb-doggy-body">
            <span class="sb-doggy-shadow" aria-hidden="true"></span>
            <span id="sb-doggy-canvas-host" class="sb-doggy-canvas-host"></span>
          </span>
        </button>
      </div>
    `;
    viewport.appendChild(stageWrap);

    stageWrap.querySelectorAll('.sb-backdrop-img').forEach((node) => {
      const img = node as HTMLImageElement;
      img.onerror = () => {
        img.style.display = 'none';
      };
    });

    // 120Hz амбієнтний Canvas (метелики, ранковий пилок, вечірні світлячки)
    this.ambient = new StorybookAmbientCanvas();
    this.ambient.mount(viewport, this.currentTodKey);

    // Нижня 6-кнопкова панель швидкого переходу (на телефонах перетворюється на 2×3 сітку)
    const quickBar = document.createElement('nav');
    quickBar.className = 'valley-bottom-quickbar sb-bottom-quickbar';
    quickBar.setAttribute('aria-label', 'Швидкий перехід');
    quickBar.innerHTML = buildStorybookQuickbarHtml();
    viewport.appendChild(quickBar);

    root.appendChild(viewport);

    // 2. Верхній HUD (замок батьків, жива Тося + пігулка «Лапо-Місія», час доби, зірочки)
    const hud = document.createElement('header');
    hud.className = `top-hud sb-top-hud tod-${this.currentTodKey}`;
    hud.innerHTML = `
      <div class="hud-group sb-hud-left">
        <button id="btn-parent-lock" type="button" class="btn-circle sb-hud-lock" aria-label="Батьківський куточок" title="Для батьків">
          <img src="assets/svg/ic_parent_gate.svg" width="28" height="28" alt="" />
        </button>
        <div class="sb-brand-cluster">
          <button id="btn-hero-tosia" type="button" class="mascot-canvas-btn sb-hero-tosia-btn" aria-label="Цуценя Тося"></button>
          <div class="sb-title-pill">
            <h1 id="valley-title" class="sb-header-title">Лапо-Місія</h1>
          </div>
        </div>
      </div>
      <div class="hud-group sb-hud-right">
        <button id="btn-time-of-day" type="button" class="hud-pill sb-tod-pill" aria-label="Змінити пору доби">
          <span id="sb-tod-icon" class="sb-pill-icon" aria-hidden="true">${initialTheme.iconSvg}</span>
          <span id="sb-tod-label">${initialTheme.label}</span>
        </button>
        <button id="btn-valley-stars" type="button" class="hud-pill stars-pill sb-stars-pill" aria-label="Альбом друзів і зірочки">
          <span class="sb-pill-icon" aria-hidden="true">${STORYBOOK_STAR_ICON_SVG}</span>
          <span id="valley-stars-val">${starsCount}</span>
        </button>
      </div>
    `;
    root.appendChild(hud);
    container.appendChild(root);

    // Ініціалізація живої Тосі у верхньому HUD та на сонячній стежці Долини
    const tosiaBtn = hud.querySelector('#btn-hero-tosia') as HTMLButtonElement;
    this.mascot = new PuppyMascotCanvas(74);
    this.mascot.mount(tosiaBtn);

    const doggyBtn = stageWrap.querySelector('#sb-valley-doggy') as HTMLButtonElement;
    const doggyHost = stageWrap.querySelector('#sb-doggy-canvas-host') as HTMLSpanElement;
    this.doggyBubbleEl = stageWrap.querySelector('#sb-doggy-bubble') as HTMLSpanElement;
    this.valleyMascot = new PuppyMascotCanvas(90);
    this.valleyMascot.mount(doggyHost);
    JuicySpring.attachSubtle(doggyHost, true);

    // Прив’язка подій HUD і Тосі на стежці
    const parentBtn = hud.querySelector('#btn-parent-lock') as HTMLButtonElement;
    const timeBtn = hud.querySelector('#btn-time-of-day') as HTMLButtonElement;
    const starsBtn = hud.querySelector('#btn-valley-stars') as HTMLButtonElement;

    JuicySpring.attach(parentBtn, true);
    JuicySpring.attach(tosiaBtn, true);
    JuicySpring.attach(timeBtn, true);
    JuicySpring.attach(starsBtn, true);

    parentBtn.addEventListener('click', () => {
      this.ctx.openParentGate();
    });

    const celebrateTosia = (sourceEl: HTMLElement): void => {
      this.ctx.soundManager.playRandomPraise();
      this.mascot?.celebrate(2200);
      this.valleyMascot?.celebrate(2200);
      JuicySpring.bounceJoyfully(sourceEl === doggyBtn ? doggyHost : tosiaBtn);
      const cheer = STORYBOOK_DOGGY_CHEERS[this.doggyCheerIdx % STORYBOOK_DOGGY_CHEERS.length];
      this.doggyCheerIdx += 1;
      if (this.doggyBubbleEl) this.doggyBubbleEl.textContent = cheer;
      this.burstAroundElement(sourceEl, 32);
    };

    tosiaBtn.addEventListener('click', () => celebrateTosia(tosiaBtn));
    doggyBtn.addEventListener('click', (e) => {
      e.preventDefault();
      e.stopPropagation();
      celebrateTosia(doggyBtn);
    });

    timeBtn.addEventListener('click', () => {
      this.cycleTimeOfDay();
    });

    starsBtn.addEventListener('click', () => {
      this.triggerStation('album', starsBtn);
    });

    // Прив’язка 6 станцій на панорамі (пружина лише на внутрішньому бейджі, щоб не чіпати translate(-50%,-50%))
    stageWrap.querySelectorAll('.sb-station-hotspot').forEach((node) => {
      const btn = node as HTMLButtonElement;
      const key = btn.getAttribute('data-station') as StorybookStationKey | null;
      if (!key || !STORYBOOK_SCREEN_MAP[key]) return;
      const pill = btn.querySelector('.sb-station-pill') as HTMLElement | null;
      if (pill) {
        JuicySpring.attachSubtle(pill, true);
      }
      btn.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        this.triggerStation(key, btn);
      });
    });

    // Прив’язка 6 кнопок нижньої панелі швидкого переходу
    quickBar.querySelectorAll('.sb-quick-pill').forEach((node) => {
      const btn = node as HTMLButtonElement;
      const key = btn.getAttribute('data-jump') as StorybookStationKey | null;
      if (!key || !STORYBOOK_SCREEN_MAP[key]) return;
      JuicySpring.attachSubtle(btn, true);
      btn.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        this.triggerStation(key, btn);
      });
    });

    window.addEventListener('resize', this.onResize);
  }

  private readonly onResize = (): void => {
    this.ambient?.resize();
  };

  private cycleTimeOfDay(): void {
    if (this.currentTodKey === 'morning') {
      this.currentTodKey = 'day';
    } else if (this.currentTodKey === 'day') {
      this.currentTodKey = 'evening';
    } else {
      this.currentTodKey = 'morning';
    }
    StorybookValleyScreen.sessionTodKey = this.currentTodKey;
    this.applyTimeOfDay(this.currentTodKey);

    try {
      if (typeof this.ctx.soundManager.playPop === 'function') {
        this.ctx.soundManager.playPop();
      } else {
        this.ctx.soundManager.playEffect('snd_pop');
      }
    } catch {
      // Безпечне ігнорування помилок WebAudio
    }
    this.mascot?.celebrate(1300);
    this.valleyMascot?.celebrate(1300);
    this.ambient?.spawnBurstAt();
  }

  private applyTimeOfDay(key: StorybookTodKey): void {
    if (!this.rootEl) return;
    const theme = STORYBOOK_TOD_THEMES[key] || STORYBOOK_TOD_THEMES.day;

    const viewport = this.rootEl.querySelector('.sb-valley-viewport');
    const hud = this.rootEl.querySelector('.sb-top-hud');
    for (const target of [viewport, hud]) {
      if (!target) continue;
      target.classList.toggle('tod-morning', key === 'morning');
      target.classList.toggle('tod-day', key === 'day');
      target.classList.toggle('tod-evening', key === 'evening');
    }

    const bgIds: Array<[StorybookTodKey, string]> = [
      ['morning', '#sb-bg-morning'],
      ['day', '#sb-bg-day'],
      ['evening', '#sb-bg-evening'],
    ];
    for (let i = 0; i < bgIds.length; i++) {
      const [bgKey, sel] = bgIds[i];
      const img = this.rootEl.querySelector(sel);
      if (img) img.classList.toggle('is-active', bgKey === key);
    }

    const sunGroup = this.rootEl.querySelector('#sbSunGroup');
    const moonGroup = this.rootEl.querySelector('#sbMoonGroup');
    const starsGroup = this.rootEl.querySelector('#sbStarsGroup');
    const glowGroup = this.rootEl.querySelector('#sbEveningGlowGroup');
    if (sunGroup) sunGroup.setAttribute('display', theme.sunDisplay);
    if (moonGroup) moonGroup.setAttribute('display', theme.moonDisplay);
    if (starsGroup) starsGroup.setAttribute('opacity', theme.starsOpacity);
    if (glowGroup) glowGroup.setAttribute('opacity', theme.eveningGlowOpacity);

    const iconEl = this.rootEl.querySelector('#sb-tod-icon');
    const labelEl = this.rootEl.querySelector('#sb-tod-label');
    if (iconEl) iconEl.innerHTML = theme.iconSvg;
    if (labelEl) labelEl.textContent = theme.label;
    if (this.doggyBubbleEl) this.doggyBubbleEl.textContent = theme.greeting;

    this.ambient?.setMode(key);
  }

  private highlightStation(key: StorybookStationKey): void {
    if (!this.rootEl) return;
    this.rootEl.querySelectorAll('.sb-station-hotspot').forEach((el) => {
      el.classList.toggle('active', el.getAttribute('data-station') === key);
    });
    this.rootEl.querySelectorAll('.sb-quick-pill').forEach((el) => {
      el.classList.toggle('active', el.getAttribute('data-jump') === key);
    });
  }

  private burstAroundElement(el: HTMLElement, count: number): void {
    try {
      const rect = el.getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        const cx = rect.left + rect.width * 0.5;
        const cy = rect.top + rect.height * 0.5;
        this.ctx.confetti.burstAt(cx, cy, ParticleTheme.RAINBOW_STARS, count);
        this.ambient?.spawnBurstAt(cx, cy);
      }
    } catch {
      // Ігноруємо обмеження середовища без layout-геометрії
    }
  }

  private triggerStation(key: StorybookStationKey, sourceEl: HTMLElement): void {
    const now = Date.now();
    if (this.isLaunching || this.isDestroyed || now - this.lastTapMs < 350) return;
    const targetId = STORYBOOK_SCREEN_MAP[key];
    if (!targetId) return;

    this.lastTapMs = now;
    this.isLaunching = true;
    this.highlightStation(key);
    this.burstAroundElement(sourceEl, 26);

    const stationMeta = STORYBOOK_STATIONS.find((s) => s.key === key);
    if (stationMeta && this.doggyBubbleEl) {
      this.doggyBubbleEl.textContent = stationMeta.speech;
    }

    try {
      if (typeof this.ctx.soundManager.playPop === 'function') {
        this.ctx.soundManager.playPop();
      } else {
        this.ctx.soundManager.playEffect('snd_pop');
      }
    } catch {
      // Ігноруємо помилку аудіо
    }
    this.mascot?.celebrate(1200);
    this.valleyMascot?.celebrate(1200);

    this.launchTimerId = window.setTimeout(() => {
      this.launchTimerId = null;
      if (this.isDestroyed) return;
      this.isLaunching = false;
      this.ctx.navigate(targetId);
    }, 90);
  }

  destroy(): void {
    this.isDestroyed = true;
    this.isLaunching = false;
    if (this.launchTimerId !== null) {
      window.clearTimeout(this.launchTimerId);
      this.launchTimerId = null;
    }
    window.removeEventListener('resize', this.onResize);
    this.ambient?.destroy();
    this.ambient = null;
    this.valleyMascot?.destroy();
    this.valleyMascot = null;
    this.doggyBubbleEl = null;
    this.mascot?.destroy();
    this.mascot = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
