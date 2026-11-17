/**
 * Головний екран «Казкова Долина Пригод» для iPad Pro 10.5" (1112×834 pt Landscape + Portrait):
 * - Жива панорама з вітряком, хатинкою, Річкою Складів та зміною Ранок / День / Вечір
 * - Інтерактивна Цуценя Тося у верхній панелі (радіє й хвалить при дотику!)
 * - 5 великих дитячих станцій пригод із спільною векторною графікою (shared-assets/svg/)
 */

import { LevelRepository } from '../data/LevelRepository';
import { JuicySpring } from '../engine/JuicySpring';
import { AdventureValleyCanvas, ValleyTimeOfDay } from '../views/AdventureValleyCanvas';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId, ScreenIdValue } from './ScreenRouter';

interface StationCardSpec {
  id: ScreenIdValue;
  colorClass: string;
  iconSvg: string;
  badgeText: string;
  title: string;
  subtitle: string;
}

export class ValleyHomeScreen implements AppScreen {
  private readonly ctx: AppContext;
  private valleyCanvas: AdventureValleyCanvas | null = null;
  private mascot: PuppyMascotCanvas | null = null;
  private launchTimerId: number | null = null;
  private rootEl: HTMLDivElement | null = null;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    this.rootEl = root;

    this.valleyCanvas = new AdventureValleyCanvas();
    this.valleyCanvas.mount(root);

    const starsCount = this.ctx.progressManager.getStars();
    const unlockedCount = this.ctx.progressManager.getUnlockedWordsCount();
    const totalWords = LevelRepository.getAllWordTasks().length;
    const isEvening = this.valleyCanvas.getTimeOfDay() === ValleyTimeOfDay.EVENING;

    // Верхня панель Долини Пригод
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-parent-lock" class="btn-circle" aria-label="Батьківський куточок" title="Для батьків">
          <img src="assets/svg/ic_parent_gate.svg" width="30" height="30" alt="" />
        </button>
        <button id="btn-hero-tosia" class="mascot-canvas-btn" style="width:94px;height:94px;border-radius:47px;" aria-label="Цуценя Тося"></button>
        <div>
          <div style="display:flex;align-items:center;gap:8px;">
            <h1 id="valley-title" class="valley-header-title${isEvening ? ' evening' : ''}">Лапо-Місія</h1>
            <span id="app-version-badge" class="hud-pill" style="font-size:12px;padding:3px 9px;background:#F0FDF4;color:#15803D;border:2px solid #86EFAC;">v3.1 • Тося</span>
          </div>
          <div id="valley-sub" style="font-size:17px;font-weight:700;color:${isEvening ? '#E0F2FE' : '#0369A1'};">Пригоди з Цуценям Тосею</div>
        </div>
      </div>
      <div class="hud-group">
        <button id="btn-time-of-day" class="hud-pill">${this.valleyCanvas.getTimeOfDayLabel()}</button>
        <button id="btn-valley-stars" class="hud-pill stars-pill">⭐ <span id="valley-stars-val">${starsCount}</span></button>
      </div>
    `;
    root.appendChild(hud);

    const tosiaBtn = hud.querySelector('#btn-hero-tosia') as HTMLButtonElement;
    this.mascot = new PuppyMascotCanvas(86);
    this.mascot.mount(tosiaBtn);

    // 5 станцій пригод
    const stationsGrid = document.createElement('main');
    stationsGrid.className = 'valley-stations-grid';

    const stations: StationCardSpec[] = [
      {
        id: ScreenId.BRIDGE,
        colorClass: 'blue',
        iconSvg: 'assets/svg/ic_puppy_pickup.svg',
        badgeText: 'М + А = МА',
        title: 'Місток складів',
        subtitle: 'Перевези літеру через річку!',
      },
      {
        id: ScreenId.BALLOONS,
        colorClass: 'coral',
        iconSvg: 'assets/svg/ic_balloon_coral.svg',
        badgeText: 'Лусни МА!',
        title: 'Повітряні кульки',
        subtitle: 'Слухай Тосю та лови склад!',
      },
      {
        id: ScreenId.TRAIN,
        colorClass: 'emerald',
        iconSvg: 'assets/svg/img_train.svg',
        badgeText: 'РИ + БА',
        title: 'Складовий потяг',
        subtitle: 'Приєднай правильний вагончик!',
      },
      {
        id: ScreenId.WORDS,
        colorClass: 'amber',
        iconSvg: 'assets/svg/img_cat.svg',
        badgeText: 'К • І • Т',
        title: 'Склади слово',
        subtitle: 'Збери слово з 3D-літер Букваря!',
      },
      {
        id: ScreenId.STICKERS,
        colorClass: 'purple',
        iconSvg: 'assets/svg/img_dog.svg',
        badgeText: `🐾 ${unlockedCount} / ${totalWords}`,
        title: 'Альбом друзів',
        subtitle: 'Колекція відкритих слів і звірят!',
      },
    ];

    for (const st of stations) {
      const card = document.createElement('button');
      card.className = `station-card ${st.colorClass}`;
      card.dataset.stationId = st.id;
      card.innerHTML = `
        <div class="station-top-row">
          <div class="station-icon-box">
            <img src="${st.iconSvg}" width="54" height="54" alt="" style="object-fit:contain;" />
          </div>
          <span class="station-badge">${st.badgeText}</span>
        </div>
        <div>
          <div class="station-title">${st.title}</div>
          <div class="station-subtitle" style="margin-top:4px;">${st.subtitle}</div>
        </div>
      `;
      JuicySpring.attachSubtle(card, true);
      card.addEventListener('click', () => this.launchStation(card, st.id));
      stationsGrid.appendChild(card);
    }

    root.appendChild(stationsGrid);
    container.appendChild(root);

    // Тактильні реакції елементів HUD
    const parentBtn = hud.querySelector('#btn-parent-lock') as HTMLButtonElement;
    const timeBtn = hud.querySelector('#btn-time-of-day') as HTMLButtonElement;
    const starsBtn = hud.querySelector('#btn-valley-stars') as HTMLButtonElement;
    const titleEl = hud.querySelector('#valley-title') as HTMLElement;
    const subEl = hud.querySelector('#valley-sub') as HTMLElement;

    JuicySpring.attach(parentBtn, true);
    JuicySpring.attach(tosiaBtn, true);
    JuicySpring.attach(timeBtn, true);
    JuicySpring.attach(starsBtn, true);

    parentBtn.addEventListener('click', () => {
      this.ctx.openParentGate();
    });

    tosiaBtn.addEventListener('click', () => {
      this.ctx.soundManager.playRandomPraise();
      this.mascot?.celebrate(2200);
      JuicySpring.bounceJoyfully(tosiaBtn);
      const rect = tosiaBtn.getBoundingClientRect();
      this.ctx.confetti.burstAt(
        rect.left + rect.width * 0.5,
        rect.top + rect.height * 0.5,
        ParticleTheme.RAINBOW_STARS,
        36
      );
    });

    timeBtn.addEventListener('click', () => {
      if (!this.valleyCanvas) return;
      const nextTod = this.valleyCanvas.cycleTimeOfDay();
      timeBtn.textContent = this.valleyCanvas.getTimeOfDayLabel();
      const eveningNow = nextTod === ValleyTimeOfDay.EVENING;
      titleEl.classList.toggle('evening', eveningNow);
      subEl.style.color = eveningNow ? '#E0F2FE' : '#0369A1';

      this.mascot?.celebrate(1500);
      const rect = timeBtn.getBoundingClientRect();
      this.ctx.confetti.burstAt(
        rect.left + rect.width * 0.5,
        rect.top + rect.height * 0.5,
        eveningNow ? ParticleTheme.RAINBOW_STARS : ParticleTheme.DANDELION_PUFFS,
        28
      );
    });

    starsBtn.addEventListener('click', () => {
      this.launchStation(starsBtn, ScreenId.STICKERS);
    });
  }

  private launchStation(cardEl: HTMLElement, targetId: ScreenIdValue): void {
    if (this.launchTimerId !== null) return;
    JuicySpring.bounceJoyfully(cardEl);
    this.mascot?.celebrate(900);
    this.launchTimerId = window.setTimeout(() => {
      this.launchTimerId = null;
      this.ctx.navigate(targetId);
    }, 115);
  }

  destroy(): void {
    if (this.launchTimerId !== null) {
      window.clearTimeout(this.launchTimerId);
      this.launchTimerId = null;
    }
    this.mascot?.destroy();
    this.mascot = null;
    this.valleyCanvas?.destroy();
    this.valleyCanvas = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
