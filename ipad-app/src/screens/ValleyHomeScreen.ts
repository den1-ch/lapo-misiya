/**
 * Головний екран «Казкова Долина Пригод» v3.1 для iPad Pro 10.5" (iPadOS 17 / Safari WebKit):
 * - Справжня інтерактивна векторна SVG-мапа світу (1120×700 viewBox) з 5 станціями пригод
 * - Цуценя Тося радісно стрибає золотистою стежкою до обраної станції при дотику
 * - Живі анімації: крутиться димок паровозика, похитуються повітряні кульки, хвилька на річці
 * - Атмосфера доби: 🌅 Ранок / ☀️ День (метелики) / 🌙 Затишний вечір (світлячки, сяючі віконця)
 * - Спливаюча картка готовності до гри з кнопкою «▶ Грати!» та швидкий нижній перехід
 */

import { LevelRepository } from '../data/LevelRepository';
import { JuicySpring } from '../engine/JuicySpring';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId, ScreenIdValue } from './ScreenRouter';

interface StationMetadata {
  id: ScreenIdValue;
  key: string;
  order: number;
  title: string;
  icon: string;
  skill: string;
  desc: string;
  speech: string;
  stars: string;
  reward: string;
  accent: string;
  btnLabel: string;
  t: number;
}

interface TodPreset {
  skyTop: string;
  skyMid: string;
  skyBot: string;
  farHillTop: string;
  farHillBot: string;
  midHillTop: string;
  midHillBot: string;
  foreHillTop: string;
  foreHillBot: string;
  riverTop: string;
  riverBot: string;
  pathTop: string;
  pathBot: string;
  sunOpacity: string;
  sunTransform: string;
  sunCore: string;
  moonOpacity: string;
  starsOpacity: string;
  cloudsOpacity: string;
  windowFill: string;
  windowGlowOpacity: string;
  grassGlowOpacity: string;
  riverWarmOpacity: string;
  tintOpacity: string;
  particleMode: 'morning' | 'butterflies' | 'fireflies';
  label: string;
}

const STATIONS: Record<string, StationMetadata> = {
  bridge: {
    id: ScreenId.BRIDGE,
    key: 'bridge',
    order: 0,
    title: 'Місток складів',
    icon: '🌉',
    skill: 'Читання відкритих складів',
    desc: "Допоможи Тосі дібрати правильну дощечку зі складом, щоб червоний пікап весело переїхав річку!",
    speech: 'Ура! Лагодимо місток!',
    stars: '⭐⭐⭐',
    reward: '+2 ⭐',
    accent: '#38BDF8',
    btnLabel: 'Грати!',
    t: 0.02,
  },
  balloons: {
    id: ScreenId.BALLOONS,
    key: 'balloons',
    order: 1,
    title: 'Повітряні кульки',
    icon: '🎈',
    skill: 'Пошук звуків та складів на слух',
    desc: 'Слухай підказку Тосі та лопай яскраву повітряну кульку з потрібним складом у небі!',
    speech: 'Ловімо кульки в небі!',
    stars: '⭐⭐⭐',
    reward: '+2 ⭐',
    accent: '#F43F5E',
    btnLabel: 'Грати!',
    t: 0.27,
  },
  train: {
    id: ScreenId.TRAIN,
    key: 'train',
    order: 2,
    title: 'Складовий потяг',
    icon: '🚂',
    skill: 'Послідовність складів у слові',
    desc: 'Посади склади у правильні вагончики паровозика, щоб він вирушив долиною: ТУ-ТУ!',
    speech: 'Чух-чух! Потяг чекає!',
    stars: '⭐⭐☆',
    reward: '+3 ⭐',
    accent: '#F59E0B',
    btnLabel: 'Грати!',
    t: 0.52,
  },
  words: {
    id: ScreenId.WORDS,
    key: 'words',
    order: 3,
    title: 'Склади слово',
    icon: '🔤',
    skill: 'Перші слова з кубиків (М-А-К)',
    desc: "Перетягуй дерев'яні кубики з літерами на сонячний килимок і склади слово МАК разом із Тосею!",
    speech: 'Складемо слово М-А-К!',
    stars: '⭐⭐⭐',
    reward: '+3 ⭐',
    accent: '#10B981',
    btnLabel: 'Грати!',
    t: 0.76,
  },
  album: {
    id: ScreenId.STICKERS,
    key: 'album',
    order: 4,
    title: 'Альбом друзів',
    icon: '🏡',
    skill: 'Колекція наліпок і нагород',
    desc: 'Завітай у затишний Будиночок Друзів, відкривай нові наліпки за зірочки та прикрашай кімнату!',
    speech: 'Гляньмо наші наліпки!',
    stars: '12 / 15 🐾',
    reward: 'Колекція',
    accent: '#F43F5E',
    btnLabel: 'Відкрити альбом',
    t: 0.98,
  },
};

const TOD_PRESETS: Record<string, TodPreset> = {
  morning: {
    skyTop: '#FDBA74',
    skyMid: '#FDE68A',
    skyBot: '#E0F2FE',
    farHillTop: '#6EE7B7',
    farHillBot: '#34D399',
    midHillTop: '#34D399',
    midHillBot: '#10B981',
    foreHillTop: '#34D399',
    foreHillBot: '#059669',
    riverTop: '#7DD3FC',
    riverBot: '#0284C7',
    pathTop: '#FEF3C7',
    pathBot: '#FBBF24',
    sunOpacity: '1',
    sunTransform: 'translate(185, 135)',
    sunCore: '#FDE047',
    moonOpacity: '0',
    starsOpacity: '0',
    cloudsOpacity: '0.88',
    windowFill: '#FEF9C3',
    windowGlowOpacity: '0.35',
    grassGlowOpacity: '0.12',
    riverWarmOpacity: '0.55',
    tintOpacity: '0',
    particleMode: 'morning',
    label: '🌅 Ранок',
  },
  day: {
    skyTop: '#7DD3FC',
    skyMid: '#BAE6FD',
    skyBot: '#E0F2FE',
    farHillTop: '#6EE7B7',
    farHillBot: '#34D399',
    midHillTop: '#34D399',
    midHillBot: '#10B981',
    foreHillTop: '#28C794',
    foreHillBot: '#059669',
    riverTop: '#38BDF8',
    riverBot: '#0284C7',
    pathTop: '#FEF3C7',
    pathBot: '#FCD34D',
    sunOpacity: '1',
    sunTransform: 'translate(960, 108)',
    sunCore: '#FEF08A',
    moonOpacity: '0',
    starsOpacity: '0',
    cloudsOpacity: '0.94',
    windowFill: '#BAE6FD',
    windowGlowOpacity: '0',
    grassGlowOpacity: '0',
    riverWarmOpacity: '0',
    tintOpacity: '0',
    particleMode: 'butterflies',
    label: '☀️ День',
  },
  evening: {
    skyTop: '#1E3A8A',
    skyMid: '#312E81',
    skyBot: '#3B82F6',
    farHillTop: '#065F46',
    farHillBot: '#064E3B',
    midHillTop: '#047857',
    midHillBot: '#065F46',
    foreHillTop: '#059669',
    foreHillBot: '#064E3B',
    riverTop: '#1D4ED8',
    riverBot: '#1E3A8A',
    pathTop: '#FDE68A',
    pathBot: '#D97706',
    sunOpacity: '0',
    sunTransform: 'translate(960, 180)',
    sunCore: '#F59E0B',
    moonOpacity: '1',
    starsOpacity: '1',
    cloudsOpacity: '0.28',
    windowFill: '#FEF08A',
    windowGlowOpacity: '1',
    grassGlowOpacity: '0.45',
    riverWarmOpacity: '0.85',
    tintOpacity: '0.14',
    particleMode: 'fireflies',
    label: '🌙 Вечір',
  },
};

const BUTTERFLY_COLORS = ['#F43F5E', '#F59E0B', '#FEF3C7', '#38BDF8', '#FB7185'];

export class ValleyHomeScreen implements AppScreen {
  private static sessionTodKey: string | null = null;
  static resetSessionTimeOfDay(): void { ValleyHomeScreen.sessionTodKey = null; }

  private readonly ctx: AppContext;
  private rootEl: HTMLDivElement | null = null;
  private mascot: PuppyMascotCanvas | null = null;
  private launchTimerId: number | null = null;

  private currentTodKey: string = 'day';
  private currentT: number = 0.42;
  private activeStationKey: string | null = null;
  private timAnimFrame: number | null = null;
  private ambientAnimFrame: number | null = null;

  private trailPath: SVGPathElement | null = null;
  private totalTrailLen: number = 0;
  private timGroup: SVGGElement | null = null;
  private timShadow: SVGEllipseElement | null = null;
  private timBubbleText: SVGTextElement | null = null;
  private timBubbleRect: SVGRectElement | null = null;
  private stationCardEl: HTMLElement | null = null;

  // Ambient canvas data
  private ambientCanvas: HTMLCanvasElement | null = null;
  private ambientCtx: CanvasRenderingContext2D | null = null;
  private cw: number = 800;
  private ch: number = 500;
  private butterflies: Array<{ x: number; y: number; vx: number; phase: number; color: string; size: number }> = [];
  private fireflies: Array<{ x: number; y: number; vx: number; vy: number; phase: number; r: number }> = [];
  private celebrationStars: Array<{ x: number; y: number; vx: number; vy: number; life: number; color: string }> = [];

  constructor(ctx: AppContext) {
    this.ctx = ctx;
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    this.rootEl = root;

    const starsCount = this.ctx.progressManager.getStars();
    const unlockedCount = this.ctx.progressManager.getUnlockedWordsCount();
    const totalWords = LevelRepository.getAllWordTasks().length;
    STATIONS.album.stars = `${unlockedCount} / ${totalWords} 🐾`;

    this.currentTodKey = ValleyHomeScreen.sessionTodKey || ValleyHomeScreen.detectAutoTimeOfDay();
    const initialPreset = TOD_PRESETS[this.currentTodKey] || TOD_PRESETS.day;
    const isInitialEvening = this.currentTodKey === 'evening';

    // 1. Контейнер ілюстрованої Долини Пригод (SVG Overworld Map + Ambient Canvas)
    const mapViewport = document.createElement('div');
    mapViewport.className = `valley-map-viewport tod-${this.currentTodKey}`;
    mapViewport.innerHTML = this.getValleySvgMarkup(initialPreset, isInitialEvening);

    this.ambientCanvas = document.createElement('canvas');
    this.ambientCanvas.className = 'valley-ambient-canvas';
    mapViewport.appendChild(this.ambientCanvas);

    // 2. Спливаюча картка станції (Floating Station Card)
    const stationCard = document.createElement('div');
    stationCard.id = 'stationCard';
    stationCard.className = 'valley-floating-card hidden';
    stationCard.innerHTML = `
      <div class="valley-card-header">
        <div style="display:flex;align-items:center;gap:10px;">
          <div id="cardIconBox" class="valley-card-icon-box">🌉</div>
          <div>
            <span id="cardSkillTag" class="valley-card-skill">Читання відкритих складів</span>
            <h3 id="cardTitle" class="valley-card-title">Місток складів</h3>
          </div>
        </div>
        <button id="closeCardBtn" class="valley-card-close" aria-label="Закрити картку">✕</button>
      </div>
      <p id="cardDesc" class="valley-card-desc">
        Допоможи Тосі дібрати правильну дощечку зі складом, щоб червоний пікап переїхав річку!
      </p>
      <div class="valley-card-actions">
        <div class="valley-card-stars-badge">
          <span id="cardStars">⭐⭐⭐</span>
          <span id="cardRewardText" style="margin-left:4px;">+2 ⭐</span>
        </div>
        <button id="playStationBtn" class="valley-card-play-btn">
          <span>▶</span>
          <span id="playBtnLabel">Грати!</span>
        </button>
      </div>
    `;
    mapViewport.appendChild(stationCard);
    this.stationCardEl = stationCard;

    // 3. Нижня панель швидкого переходу (Quick-Jump Bar)
    const quickBar = document.createElement('nav');
    quickBar.className = 'valley-bottom-quickbar';
    quickBar.setAttribute('aria-label', 'Швидкий перехід');
    quickBar.innerHTML = `
      <button data-jump="bridge" class="quick-jump-pill">1. 🌉 Місток складів</button>
      <button data-jump="balloons" class="quick-jump-pill">2. 🎈 Повітряні кульки</button>
      <button data-jump="train" class="quick-jump-pill">3. 🚂 Складовий потяг</button>
      <button data-jump="words" class="quick-jump-pill">4. 🔤 Склади слово</button>
      <button data-jump="album" class="quick-jump-pill">5. 🏡 Альбом друзів</button>
    `;
    mapViewport.appendChild(quickBar);

    root.appendChild(mapViewport);

    // 4. Верхня панель Долини Пригод (Top HUD)
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-parent-lock" class="btn-circle" aria-label="Батьківський куточок" title="Для батьків">
          <img src="assets/svg/ic_parent_gate.svg" width="30" height="30" alt="" />
        </button>
        <button id="btn-hero-tosia" class="mascot-canvas-btn valley-hero-tosia-btn" aria-label="Цуценя Тося"></button>
        <div>
          <h1 id="valley-title" class="valley-header-title${isInitialEvening ? ' evening' : ''}">Лапо-Місія</h1>
          <div id="valley-sub" class="valley-sub-title${isInitialEvening ? ' evening' : ''}">Пригоди з Цуценям Тосею</div>
        </div>
      </div>
      <div class="hud-group">
        <button id="btn-time-of-day" class="hud-pill">${TOD_PRESETS[this.currentTodKey].label}</button>
        <button id="btn-valley-stars" class="hud-pill stars-pill">⭐ <span id="valley-stars-val">${starsCount}</span></button>
      </div>
    `;
    root.appendChild(hud);
    container.appendChild(root);

    // Ініціалізація аватарки Тосі у куточку
    const tosiaBtn = hud.querySelector('#btn-hero-tosia') as HTMLButtonElement;
    this.mascot = new PuppyMascotCanvas(86);
    this.mascot.mount(tosiaBtn);

    // Кешування посилань на елементи SVG для анімацій
    this.trailPath = root.querySelector('#valleyFootpath') as SVGPathElement;
    if (this.trailPath) {
      this.totalTrailLen = this.trailPath.getTotalLength();
    }
    this.timGroup = root.querySelector('#timCharacter') as SVGGElement;
    this.timShadow = root.querySelector('#timShadow') as SVGEllipseElement;
    this.timBubbleRect = root.querySelector('#timBubbleRect') as SVGRectElement;
    this.timBubbleText = root.querySelector('#timBubbleText') as SVGTextElement;
    this.setBubbleText('Куди вирушимо, друже?');

    // Встановлення Тосі на стартову точку стежки
    this.setTimAtPathT(this.currentT, 0);

    // Ініціалізація амбієнтного канвасу
    this.initAmbientCanvas();

    // Застосування початкового часу доби
    this.applyTimeOfDay(this.currentTodKey);

    // Прив'язка подій HUD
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
      this.spawnCelebrationBurst();
    });

    timeBtn.addEventListener('click', () => {
      this.cycleTimeOfDay();
    });

    starsBtn.addEventListener('click', () => {
      this.moveTimToStation('album', false);
    });

    // Прив'язка станцій на SVG-мапі (миттєвий плавний запуск гри при кліку)
    root.querySelectorAll('.station-node').forEach((node) => {
      const el = node as SVGGraphicsElement;
      const key = el.getAttribute('data-station') || el.id.replace('station-', '');
      if (!key || !STATIONS[key]) return;

      let lastTriggerMs = 0;
      const triggerStation = (e?: Event) => {
        if (e) {
          e.preventDefault();
          e.stopPropagation();
        }
        const now = Date.now();
        if (now - lastTriggerMs < 350) return;
        lastTriggerMs = now;

        const st = STATIONS[key];
        if (!st) return;

        this.highlightStation(key);
        this.activeStationKey = key;

        // Соковитий салют часток у центрі станції
        try {
          const rect = el.getBoundingClientRect();
          if (rect.width > 0 && rect.height > 0) {
            this.ctx.confetti.burstAt(
              rect.left + rect.width * 0.5,
              rect.top + rect.height * 0.5,
              ParticleTheme.RAINBOW_STARS,
              28
            );
          }
        } catch (_) {}

        this.setBubbleText(st.speech);

        // Миттєвий запуск обраної гри
        this.launchTarget(st.id);
      };

      el.addEventListener('click', triggerStation);
      el.addEventListener('pointerup', (e: PointerEvent) => {
        if (e.button === 0) {
          triggerStation(e);
        }
      });
      el.addEventListener('keydown', (e: KeyboardEvent) => {
        if (e.key === 'Enter' || e.key === ' ') {
          triggerStation(e);
        }
      });
    });

    // Прив'язка кнопок швидкого переходу
    root.querySelectorAll('.quick-jump-pill').forEach((btn) => {
      const el = btn as HTMLElement;
      const key = el.getAttribute('data-jump') || el.dataset.jump;
      if (!key || !STATIONS[key]) return;
      JuicySpring.attachSubtle(el, true);
      el.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        try {
          if (typeof this.ctx.soundManager.playPop === 'function') {
            this.ctx.soundManager.playPop();
          } else {
            this.ctx.soundManager.playEffect('snd_pop');
          }
        } catch (_) {}
        const st = STATIONS[key];
        if (st) {
          this.highlightStation(key);
          this.activeStationKey = key;
          this.launchTarget(st.id);
        }
      });
    });

    // Прив'язка подій картки локації
    const closeBtn = stationCard.querySelector('#closeCardBtn') as HTMLButtonElement;
    const playBtn = stationCard.querySelector('#playStationBtn') as HTMLButtonElement;
    JuicySpring.attach(playBtn, true);

    closeBtn.addEventListener('click', () => {
      this.hideStationCard();
      this.highlightStation(null);
      this.setBubbleText('Куди вирушимо далі?');
    });

    playBtn.addEventListener('click', (e) => {
      e.preventDefault();
      e.stopPropagation();
      if (!this.activeStationKey) return;
      const st = STATIONS[this.activeStationKey];
      if (st) {
        this.launchTarget(st.id);
      }
    });
  }

  private static detectAutoTimeOfDay(): string {
    const hour = new Date().getHours();
    if (hour >= 6 && hour <= 10) return 'morning';
    if (hour >= 11 && hour <= 17) return 'day';
    return 'evening';
  }

  private cycleTimeOfDay(): void {
    if (this.currentTodKey === 'morning') {
      this.currentTodKey = 'day';
    } else if (this.currentTodKey === 'day') {
      this.currentTodKey = 'evening';
    } else {
      this.currentTodKey = 'morning';
    }
    ValleyHomeScreen.sessionTodKey = this.currentTodKey;
    this.applyTimeOfDay(this.currentTodKey);

    const timeBtn = this.rootEl?.querySelector('#btn-time-of-day') as HTMLElement;
    if (timeBtn) {
      timeBtn.textContent = TOD_PRESETS[this.currentTodKey].label;
    }
    this.mascot?.celebrate(1400);
    this.spawnCelebrationBurst();
  }

  private applyTimeOfDay(key: string): void {
    if (!this.rootEl) return;
    const p = TOD_PRESETS[key] || TOD_PRESETS.day;
    const isEvening = key === 'evening';

    const setAttr = (id: string, attr: string, val: string) => {
      const el = this.rootEl?.querySelector(`#${id}`) as SVGElement | null;
      if (!el) return;
      el.setAttribute(attr, val);
      if (attr === 'stop-color' && el.style) el.style.stopColor = val;
    };

    setAttr('skyStopTop', 'stop-color', p.skyTop);
    setAttr('skyStopMid', 'stop-color', p.skyMid);
    setAttr('skyStopBot', 'stop-color', p.skyBot);

    setAttr('farHillTop', 'stop-color', p.farHillTop);
    setAttr('farHillBot', 'stop-color', p.farHillBot);
    setAttr('midHillTop', 'stop-color', p.midHillTop);
    setAttr('midHillBot', 'stop-color', p.midHillBot);
    setAttr('foreHillTop', 'stop-color', p.foreHillTop);
    setAttr('foreHillBot', 'stop-color', p.foreHillBot);

    setAttr('riverStopTop', 'stop-color', p.riverTop);
    setAttr('riverStopBot', 'stop-color', p.riverBot);
    setAttr('pathStopTop', 'stop-color', p.pathTop);
    setAttr('pathStopBot', 'stop-color', p.pathBot);

    setAttr('sunGroup', 'opacity', isEvening ? '0' : p.sunOpacity);
    setAttr('sunGroup', 'display', isEvening ? 'none' : 'inline');
    setAttr('sunGroup', 'transform', p.sunTransform);
    setAttr('sunCore', 'fill', p.sunCore);

    setAttr('moonGroup', 'opacity', isEvening ? p.moonOpacity : '0');
    setAttr('moonGroup', 'display', isEvening ? 'inline' : 'none');
    setAttr('starsGroup', 'opacity', p.starsOpacity);
    setAttr('cloudsLayer', 'opacity', p.cloudsOpacity);

    setAttr('cottageWinLeft', 'fill', p.windowFill);
    setAttr('cottageWinRight', 'fill', p.windowFill);
    setAttr('atticWindow', 'fill', p.windowFill);
    setAttr('windowGlowLeft', 'opacity', p.windowGlowOpacity);
    setAttr('windowGlowRight', 'opacity', p.windowGlowOpacity);
    setAttr('bridgeLanternGlow', 'opacity', p.windowGlowOpacity);
    setAttr('cottageGrassGlow', 'opacity', p.grassGlowOpacity);
    setAttr('riverWarmShimmer', 'opacity', p.riverWarmOpacity);
    setAttr('ambientTintOverlay', 'opacity', p.tintOpacity);

    // Заголовки у верхній панелі та безшовний фон viewport
    const mapVp = this.rootEl.querySelector('.valley-map-viewport');
    if (mapVp) {
      mapVp.classList.toggle('tod-morning', key === 'morning');
      mapVp.classList.toggle('tod-day', key === 'day');
      mapVp.classList.toggle('tod-evening', isEvening);
    }
    const titleEl = this.rootEl.querySelector('#valley-title') as HTMLElement;
    const subEl = this.rootEl.querySelector('#valley-sub') as HTMLElement;
    if (titleEl) titleEl.classList.toggle('evening', isEvening);
    if (subEl) subEl.classList.toggle('evening', isEvening);
  }

  private setTimAtPathT(t: number, hopHeight: number): void {
    if (!this.trailPath || !this.timGroup || !this.timShadow || this.totalTrailLen <= 0) return;
    const pt = this.trailPath.getPointAtLength(t * this.totalTrailLen);
    const x = pt.x - 42;
    const y = pt.y - 72 - (hopHeight || 0);
    this.timGroup.setAttribute('transform', `translate(${x.toFixed(1)}, ${y.toFixed(1)})`);
    const shadowScale = Math.max(0.65, 1 - (hopHeight || 0) / 55);
    this.timShadow.setAttribute('rx', (22 * shadowScale).toFixed(1));
  }

  private moveTimToStation(stationKey: string, autoLaunch: boolean = false): void {
    const st = STATIONS[stationKey];
    if (!st || !this.trailPath || !this.timGroup || !this.timShadow) return;

    this.activeStationKey = stationKey;
    this.highlightStation(stationKey);

    const targetT = st.t;
    const startT = this.currentT;
    const deltaT = targetT - startT;
    const dist = Math.abs(deltaT);

    if (this.timAnimFrame !== null) {
      cancelAnimationFrame(this.timAnimFrame);
      this.timAnimFrame = null;
    }

    if (dist < 0.015) {
      this.setBubbleText(st.speech);
      if (autoLaunch) {
        this.launchTarget(st.id);
      } else {
        this.openStationCard(stationKey);
      }
      return;
    }

    const hops = Math.max(2, Math.round(dist * 9));
    const durationMs = Math.max(480, Math.min(1350, dist * 1650));
    const startTime = performance.now();
    this.setBubbleText('Біжу стежкою! 🐾');
    this.hideStationCard();

    const step = (now: number) => {
      const elapsed = now - startTime;
      const p = Math.min(1, elapsed / durationMs);
      const eased = p < 0.5 ? 2 * p * p : 1 - Math.pow(-2 * p + 2, 2) / 2;
      this.currentT = startT + deltaT * eased;

      const hopWave = Math.abs(Math.sin(p * Math.PI * hops));
      const hopHeight = hopWave * 18;
      this.setTimAtPathT(this.currentT, hopHeight);

      if (p < 1) {
        this.timAnimFrame = requestAnimationFrame(step);
      } else {
        this.currentT = targetT;
        this.setTimAtPathT(this.currentT, 0);
        this.timAnimFrame = null;
        this.setBubbleText(st.speech);
        if (autoLaunch) {
          this.launchTarget(st.id);
        } else {
          this.openStationCard(stationKey);
        }
      }
    };
    this.timAnimFrame = requestAnimationFrame(step);
  }

  private highlightStation(stationKey: string | null): void {
    if (!this.rootEl) return;
    this.rootEl.querySelectorAll('.station-ring').forEach((ring) => {
      ring.setAttribute('opacity', '0');
    });
    if (stationKey) {
      const ring = this.rootEl.querySelector(`#station-${stationKey} .station-ring`);
      if (ring) ring.setAttribute('opacity', '0.95');
    }
    this.rootEl.querySelectorAll('.quick-jump-pill').forEach((btn) => {
      const el = btn as HTMLElement;
      const isMatch = el.dataset.jump === stationKey;
      el.classList.toggle('active', isMatch);
    });
  }

  private openStationCard(stationKey: string): void {
    const card = this.stationCardEl;
    if (!card) return;
    const st = STATIONS[stationKey];
    if (!st) return;

    const iconBox = card.querySelector('#cardIconBox') as HTMLElement;
    const skillTag = card.querySelector('#cardSkillTag') as HTMLElement;
    const title = card.querySelector('#cardTitle') as HTMLElement;
    const desc = card.querySelector('#cardDesc') as HTMLElement;
    const stars = card.querySelector('#cardStars') as HTMLElement;
    const reward = card.querySelector('#cardRewardText') as HTMLElement;
    const playBtnLabel = card.querySelector('#playBtnLabel') as HTMLElement;

    if (iconBox) iconBox.textContent = st.icon;
    if (skillTag) skillTag.textContent = st.skill;
    if (title) title.textContent = st.title;
    if (desc) desc.textContent = st.desc;
    if (stars) stars.textContent = st.stars;
    if (reward) reward.textContent = st.reward;
    if (playBtnLabel) playBtnLabel.textContent = st.btnLabel;

    card.style.borderColor = st.accent;
    card.classList.remove('hidden');
    JuicySpring.bounceJoyfully(card);
  }

  private hideStationCard(): void {
    if (this.stationCardEl) {
      this.stationCardEl.classList.add('hidden');
    }
  }

  private setBubbleText(text: string): void {
    if (!this.timBubbleText) return;
    this.timBubbleText.textContent = text;
    if (this.timBubbleRect) {
      try {
        const bbox = this.timBubbleText.getBBox();
        const padX = 20;
        const w = Math.max(180, Math.ceil(bbox.width + padX * 2));
        this.timBubbleRect.setAttribute('x', (-w * 0.5).toFixed(1));
        this.timBubbleRect.setAttribute('width', w.toFixed(1));
      } catch (_) {
        const approxW = Math.max(180, Math.ceil(text.length * 8.8 + 40));
        this.timBubbleRect.setAttribute('x', (-approxW * 0.5).toFixed(1));
        this.timBubbleRect.setAttribute('width', approxW.toFixed(1));
      }
    }
  }

  private launchTarget(targetId: ScreenIdValue): void {
    if (this.launchTimerId !== null) return;
    try {
      if (typeof this.ctx.soundManager.playPop === 'function') {
        this.ctx.soundManager.playPop();
      } else {
        this.ctx.soundManager.playEffect('snd_pop');
      }
    } catch (_) {}
    this.mascot?.celebrate(1200);
    this.spawnCelebrationBurst();

    if (this.stationCardEl) {
      JuicySpring.bounceJoyfully(this.stationCardEl);
    }

    this.launchTimerId = window.setTimeout(() => {
      this.launchTimerId = null;
      this.ctx.navigate(targetId);
    }, 90);
  }

  // ==================== Амбієнтний шар: метелики, світлячки та зірочки ====================

  private initAmbientCanvas(): void {
    if (!this.ambientCanvas) return;
    this.ambientCtx = this.ambientCanvas.getContext('2d');
    this.resizeAmbientCanvas();
    window.addEventListener('resize', this.onResize);

    this.butterflies = Array.from({ length: 9 }, (_, i) => ({
      x: (0.14 + i * 0.095) * 800,
      y: (0.32 + (i % 3) * 0.18) * 500,
      vx: (i % 2 === 0 ? 1 : -1) * (0.32 + (i % 3) * 0.12),
      phase: i * 1.3,
      color: BUTTERFLY_COLORS[i % BUTTERFLY_COLORS.length],
      size: 6 + (i % 3) * 1.5,
    }));

    this.fireflies = Array.from({ length: 26 }, () => ({
      x: Math.random() * 800,
      y: (0.28 + Math.random() * 0.65) * 500,
      vx: (Math.random() - 0.5) * 0.35,
      vy: (Math.random() - 0.5) * 0.25,
      phase: Math.random() * Math.PI * 2,
      r: 2.2 + Math.random() * 2.4,
    }));

    this.renderAmbient(performance.now());
  }

  private readonly onResize = (): void => {
    this.resizeAmbientCanvas();
  };

  private resizeAmbientCanvas(): void {
    if (!this.ambientCanvas || !this.ambientCtx) return;
    const rect = this.ambientCanvas.getBoundingClientRect();
    const dpr = window.devicePixelRatio || 1;
    this.cw = Math.max(320, rect.width || window.innerWidth || 1112);
    this.ch = Math.max(200, rect.height || window.innerHeight || 834);
    this.ambientCanvas.width = this.cw * dpr;
    this.ambientCanvas.height = this.ch * dpr;
    this.ambientCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
    const svgEl = this.rootEl?.querySelector('#valleySvg');
    if (svgEl) {
      const vw = window.innerWidth || this.cw;
      const vh = window.innerHeight || this.ch;
      svgEl.setAttribute('viewBox', vw / Math.max(1, vh) < 0.85 ? '85 75 950 550' : '0 0 1120 700');
    }
  }

  private spawnCelebrationBurst(): void {
    for (let i = 0; i < 18; i++) {
      const angle = (Math.PI * 2 * i) / 18;
      const speed = 1.8 + Math.random() * 2.8;
      this.celebrationStars.push({
        x: this.cw * 0.5,
        y: this.ch * 0.45,
        vx: Math.cos(angle) * speed,
        vy: Math.sin(angle) * speed - 1.2,
        life: 1,
        color: BUTTERFLY_COLORS[i % BUTTERFLY_COLORS.length],
      });
    }
  }

  private renderAmbient = (ts: number): void => {
    if (!this.ambientCtx) return;
    const ctx = this.ambientCtx;
    const cw = this.cw;
    const ch = this.ch;
    ctx.clearRect(0, 0, cw, ch);
    const t = ts * 0.001;

    if (this.currentTodKey === 'day' || this.currentTodKey === 'morning') {
      const count = this.currentTodKey === 'day' ? this.butterflies.length : 5;
      for (let i = 0; i < count; i++) {
        const b = this.butterflies[i];
        b.x += b.vx;
        const bobY = b.y + Math.sin(t * 2.4 + b.phase) * 14;
        if (b.x > cw + 24) b.x = -20;
        if (b.x < -24) b.x = cw + 20;

        const wingFlap = Math.abs(Math.sin(t * 9.5 + b.phase));
        ctx.save();
        ctx.translate(b.x, bobY);
        ctx.rotate(b.vx > 0 ? 0.15 : -0.15);
        ctx.fillStyle = b.color;
        ctx.globalAlpha = 0.9;

        ctx.beginPath();
        ctx.ellipse(-b.size * 0.55 * wingFlap, -2, b.size * wingFlap, b.size * 0.75, -0.35, 0, Math.PI * 2);
        ctx.fill();
        ctx.beginPath();
        ctx.ellipse(b.size * 0.55 * wingFlap, -2, b.size * wingFlap, b.size * 0.75, 0.35, 0, Math.PI * 2);
        ctx.fill();

        ctx.fillStyle = '#0C4A6E';
        ctx.fillRect(-1, -b.size * 0.5, 2, b.size);
        ctx.restore();
      }
    } else if (this.currentTodKey === 'evening') {
      for (let i = 0; i < this.fireflies.length; i++) {
        const f = this.fireflies[i];
        f.x += f.vx + Math.sin(t * 1.1 + f.phase) * 0.2;
        f.y += f.vy + Math.cos(t * 0.9 + f.phase) * 0.18;
        if (f.x < 10) f.x = cw - 10;
        if (f.x > cw - 10) f.x = 10;
        if (f.y < ch * 0.22) f.y = ch * 0.88;
        if (f.y > ch * 0.92) f.y = ch * 0.25;

        const glow = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * 3.1 + f.phase));
        const grad = ctx.createRadialGradient(f.x, f.y, 0.5, f.x, f.y, f.r * 4.5);
        grad.addColorStop(0, `rgba(254, 249, 195, ${glow})`);
        grad.addColorStop(0.45, `rgba(250, 204, 21, ${glow * 0.55})`);
        grad.addColorStop(1, 'rgba(245, 158, 11, 0)');

        ctx.fillStyle = grad;
        ctx.beginPath();
        ctx.arc(f.x, f.y, f.r * 4.5, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Зірочки святкування
    for (let i = this.celebrationStars.length - 1; i >= 0; i--) {
      const s = this.celebrationStars[i];
      s.x += s.vx;
      s.y += s.vy;
      s.vy += 0.08;
      s.life -= 0.024;
      if (s.life <= 0) {
        this.celebrationStars.splice(i, 1);
        continue;
      }
      ctx.save();
      ctx.globalAlpha = s.life;
      ctx.fillStyle = s.color;
      ctx.beginPath();
      ctx.arc(s.x, s.y, 5, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }

    this.ambientAnimFrame = requestAnimationFrame(this.renderAmbient);
  };

  destroy(): void {
    if (this.launchTimerId !== null) {
      window.clearTimeout(this.launchTimerId);
      this.launchTimerId = null;
    }
    if (this.timAnimFrame !== null) {
      cancelAnimationFrame(this.timAnimFrame);
      this.timAnimFrame = null;
    }
    if (this.ambientAnimFrame !== null) {
      cancelAnimationFrame(this.ambientAnimFrame);
      this.ambientAnimFrame = null;
    }
    window.removeEventListener('resize', this.onResize);
    this.mascot?.destroy();
    this.mascot = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }

  private getValleySvgMarkup(p: TodPreset, isEvening: boolean): string {
    return `
      <svg id="valleySvg" viewBox="0 0 1120 700" class="valley-svg-map" preserveAspectRatio="xMidYMid meet" aria-label="Ілюстрована карта Казкової Долини Пригод">
        <defs>
          <linearGradient id="skyGrad" x1="0" y1="0" x2="0" y2="1">
            <stop id="skyStopTop" offset="0%" stop-color="${p.skyTop}" />
            <stop id="skyStopMid" offset="55%" stop-color="${p.skyMid}" />
            <stop id="skyStopBot" offset="100%" stop-color="${p.skyBot}" />
          </linearGradient>

          <linearGradient id="farHillGrad" x1="0" y1="0" x2="0" y2="1">
            <stop id="farHillTop" offset="0%" stop-color="${p.farHillTop}" />
            <stop id="farHillBot" offset="100%" stop-color="${p.farHillBot}" />
          </linearGradient>

          <linearGradient id="midHillGrad" x1="0" y1="0" x2="0" y2="1">
            <stop id="midHillTop" offset="0%" stop-color="${p.midHillTop}" />
            <stop id="midHillBot" offset="100%" stop-color="${p.midHillBot}" />
          </linearGradient>

          <linearGradient id="foreValleyGrad" x1="0" y1="0" x2="0" y2="1">
            <stop id="foreHillTop" offset="0%" stop-color="${p.foreHillTop}" />
            <stop id="foreHillBot" offset="100%" stop-color="${p.foreHillBot}" />
          </linearGradient>

          <linearGradient id="riverGrad" x1="0" y1="0" x2="1" y2="1">
            <stop id="riverStopTop" offset="0%" stop-color="${p.riverTop}" />
            <stop id="riverStopBot" offset="100%" stop-color="${p.riverBot}" />
          </linearGradient>

          <linearGradient id="pathGrad" x1="0" y1="0" x2="1" y2="1">
            <stop id="pathStopTop" offset="0%" stop-color="${p.pathTop}" />
            <stop id="pathStopBot" offset="100%" stop-color="${p.pathBot}" />
          </linearGradient>

          <radialGradient id="windowWarmGlow" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stop-color="#FEF08A" stop-opacity="0.95" />
            <stop offset="55%" stop-color="#F59E0B" stop-opacity="0.45" />
            <stop offset="100%" stop-color="#F59E0B" stop-opacity="0" />
          </radialGradient>

          <filter id="softShadow" x="-15%" y="-15%" width="130%" height="135%">
            <feDropShadow dx="0" dy="5" stdDeviation="5" flood-color="#0C4A6E" flood-opacity="0.18" />
          </filter>
        </defs>

        <!-- 1. SKY & CELESTIAL BODIES (розширено поза 1120×700 для безшовної адаптивності) -->
        <rect id="skyRect" x="-1200" y="-1200" width="3520" height="1640" fill="url(#skyGrad)" />

        <!-- Evening Stars Group -->
        <g id="starsGroup" opacity="${p.starsOpacity}" class="sky-transition">
          <circle cx="120" cy="78" r="2.2" fill="#FEF9C3" />
          <circle cx="245" cy="52" r="1.8" fill="#FEF9C3" />
          <circle cx="395" cy="96" r="2.5" fill="#FDE68A" />
          <circle cx="515" cy="48" r="2" fill="#FEF9C3" />
          <circle cx="690" cy="70" r="2.4" fill="#FEF9C3" />
          <circle cx="825" cy="44" r="1.7" fill="#FDE68A" />
          <circle cx="965" cy="82" r="2.6" fill="#FEF9C3" />
          <circle cx="1040" cy="50" r="1.8" fill="#FEF9C3" />
          <path d="M 640 85 L 643 92 L 650 95 L 643 98 L 640 105 L 637 98 L 630 95 L 637 92 Z" fill="#FDE68A" opacity="0.9" />
          <path d="M 185 110 L 187 115 L 192 117 L 187 119 L 185 124 L 183 119 L 178 117 L 183 115 Z" fill="#FDE68A" opacity="0.8" />
        </g>

        <!-- Sun (Morning / Day) -->
        <g id="sunGroup" opacity="${isEvening ? '0' : p.sunOpacity}" display="${isEvening ? 'none' : 'inline'}" transform="${p.sunTransform}">
          <circle cx="0" cy="0" r="64" fill="#FDE68A" opacity="0.32" />
          <circle cx="0" cy="0" r="44" fill="#FBBF24" opacity="0.45" />
          <circle id="sunCore" cx="0" cy="0" r="30" fill="${p.sunCore}" />
        </g>

        <!-- Crescent Moon (Evening) -->
        <g id="moonGroup" opacity="${isEvening ? p.moonOpacity : '0'}" display="${isEvening ? 'inline' : 'none'}" transform="translate(955, 100)">
          <circle cx="0" cy="0" r="52" fill="#FEF08A" opacity="0.18" />
          <path d="M 8 -26 A 28 28 0 1 0 30 16 A 22 22 0 1 1 8 -26 Z" fill="#FEF9C3" />
        </g>

        <!-- Fluffy Storybook-Style Clouds -->
        <g id="cloudsLayer" class="sky-transition" opacity="${p.cloudsOpacity}">
          <g class="cloud-a" transform="translate(120, 88)">
            <path d="M 0 28 Q 2 -2 28 2 Q 42 -16 68 -4 Q 95 -12 106 12 Q 128 14 124 32 Z" fill="#FFFFFF" opacity="0.9" />
          </g>
          <g class="cloud-b" transform="translate(450, 62) scale(0.85)">
            <path d="M 0 28 Q 5 -4 34 2 Q 52 -18 80 -2 Q 108 -8 116 16 Q 134 18 130 32 Z" fill="#FFFFFF" opacity="0.85" />
          </g>
          <g class="cloud-a" transform="translate(745, 96) scale(0.78)">
            <path d="M 0 28 Q 2 -2 28 2 Q 42 -16 68 -4 Q 95 -12 106 12 Q 128 14 124 32 Z" fill="#FFFFFF" opacity="0.82" />
          </g>
        </g>

        <!-- 2. ROLLING HILLS & VALLEY TERRAIN -->
        <path d="M -1200 280 L -20 290 Q 190 190 420 250 T 860 225 Q 1010 205 1140 265 L 2320 260 L 2320 2000 L -1200 2000 Z" fill="url(#farHillGrad)" />

        <g id="distantTrees" opacity="0.85">
          <g transform="translate(390, 212)">
            <rect x="11" y="24" width="6" height="14" rx="2" fill="#92400E" />
            <circle cx="14" cy="16" r="15" fill="#059669" />
            <circle cx="7" cy="21" r="10" fill="#10B981" />
          </g>
          <g transform="translate(725, 195)">
            <rect x="13" y="28" width="6" height="15" rx="2" fill="#92400E" />
            <circle cx="16" cy="18" r="17" fill="#059669" />
            <circle cx="24" cy="23" r="11" fill="#34D399" />
          </g>
          <g transform="translate(990, 225)">
            <rect x="11" y="24" width="6" height="14" rx="2" fill="#92400E" />
            <circle cx="14" cy="16" r="15" fill="#047857" />
          </g>
        </g>

        <path d="M -1200 350 L -20 355 Q 240 265 530 330 T 1140 310 L 2320 315 L 2320 2000 L -1200 2000 Z" fill="url(#midHillGrad)" />
        <path d="M -1200 450 L -20 455 Q 310 390 630 445 T 1140 420 L 2320 430 L 2320 2000 L -1200 2000 Z" fill="url(#foreValleyGrad)" />

        <g stroke="#6EE7B7" stroke-width="3" stroke-linecap="round" opacity="0.55" fill="none">
          <path d="M 95 430 q 4 -9 9 -2 m -4 2 q 3 -11 8 -4" />
          <path d="M 455 470 q 4 -9 9 -2 m -4 2 q 3 -11 8 -4" />
          <path d="M 650 565 q 4 -9 9 -2 m -4 2 q 3 -11 8 -4" />
          <path d="M 995 495 q 4 -9 9 -2 m -4 2 q 3 -11 8 -4" />
          <path d="M 525 360 q 4 -8 8 -2 m -3 2 q 3 -9 7 -3" />
        </g>

        <!-- 3. SPARKLING RIVER -->
        <path d="M 92 252 C 135 320, 245 365, 222 462 C 198 560, 95 620, 68 705"
              fill="none" stroke="#FEF3C7" stroke-width="64" stroke-linecap="round" opacity="0.7" />
        <path d="M 92 252 C 135 320, 245 365, 222 462 C 198 560, 95 620, 68 705"
              fill="none" stroke="url(#riverGrad)" stroke-width="50" stroke-linecap="round" />
        <path id="riverReflection"
              d="M 102 272 C 142 332, 236 374, 216 462 C 194 552, 106 612, 78 690"
              fill="none" stroke="#E0F2FE" stroke-width="5" stroke-linecap="round" class="river-sparkle sky-transition" />
        <path id="riverWarmShimmer"
              d="M 218 448 C 206 520, 152 575, 102 645"
              fill="none" stroke="#FDE68A" stroke-width="7" stroke-linecap="round" stroke-dasharray="10 18" opacity="${p.riverWarmOpacity}" class="sky-transition" />

        <!-- 4. RAILWAY TRACKS -->
        <g id="railwayTrackGroup">
          <path d="M 380 245 Q 565 182 755 238" fill="none" stroke="#92400E" stroke-width="16" stroke-dasharray="6 12" opacity="0.75" />
          <path d="M 376 241 Q 565 178 759 234" fill="none" stroke="#E2E8F0" stroke-width="3" stroke-linecap="round" />
          <path d="M 374 249 Q 565 186 757 242" fill="none" stroke="#CBD5E1" stroke-width="3" stroke-linecap="round" />
        </g>

        <!-- 5. WINDING GOLDEN FOOTPATH -->
        <path id="valleyFootpathBorder"
              d="M 195 515 C 285 495, 315 390, 275 275 C 255 215, 415 245, 565 225 C 705 208, 765 275, 840 335 C 905 388, 735 468, 825 545"
              fill="none" stroke="#D97706" stroke-width="38" stroke-linecap="round" stroke-linejoin="round" opacity="0.32" />
        <path id="valleyFootpath"
              d="M 195 515 C 285 495, 315 390, 275 275 C 255 215, 415 245, 565 225 C 705 208, 765 275, 840 335 C 905 388, 735 468, 825 545"
              fill="none" stroke="url(#pathGrad)" stroke-width="30" stroke-linecap="round" stroke-linejoin="round" />
        <path d="M 195 515 C 285 495, 315 390, 275 275 C 255 215, 415 245, 565 225 C 705 208, 765 275, 840 335 C 905 388, 735 468, 825 545"
              fill="none" stroke="#F59E0B" stroke-width="4" stroke-linecap="round" stroke-dasharray="2 26" opacity="0.45" />

        <!-- Valley Decor -->
        <g id="valleyDecor">
          <g transform="translate(462, 345)">
            <ellipse cx="26" cy="68" rx="24" ry="7" fill="#065F46" opacity="0.25" />
            <rect x="20" y="38" width="12" height="30" rx="4" fill="#92400E" />
            <circle cx="26" cy="24" r="24" fill="#10B981" />
            <circle cx="12" cy="32" r="16" fill="#34D399" />
            <circle cx="40" cy="30" r="17" fill="#059669" />
            <circle cx="18" cy="20" r="3" fill="#F43F5E" />
            <circle cx="33" cy="16" r="3" fill="#F59E0B" />
            <circle cx="28" cy="32" r="3" fill="#F43F5E" />
          </g>
          <g transform="translate(1005, 365)">
            <ellipse cx="24" cy="66" rx="22" ry="6" fill="#065F46" opacity="0.25" />
            <rect x="19" y="36" width="11" height="30" rx="4" fill="#92400E" />
            <circle cx="24" cy="22" r="23" fill="#059669" />
            <circle cx="12" cy="30" r="15" fill="#10B981" />
            <circle cx="36" cy="29" r="15" fill="#34D399" />
          </g>
          <g transform="translate(556, 398)" filter="url(#softShadow)">
            <ellipse cx="16" cy="48" rx="14" ry="5" fill="#065F46" opacity="0.28" />
            <rect x="13" y="8" width="6" height="40" rx="2" fill="#92400E" />
            <polygon points="2,12 32,12 38,18 32,24 2,24" fill="#FEF3C7" stroke="#D97706" stroke-width="2" />
            <polygon points="30,26 4,26 -2,32 4,38 30,38" fill="#FDE68A" stroke="#D97706" stroke-width="2" />
          </g>
          <g fill="#FEF3C7">
            <circle cx="380" cy="495" r="4" /><circle cx="388" cy="503" r="3.5" fill="#F43F5E" />
            <circle cx="628" cy="492" r="4" /><circle cx="640" cy="485" r="3.5" fill="#F59E0B" />
            <circle cx="495" cy="560" r="4.5" /><circle cx="508" cy="568" r="3.5" fill="#F43F5E" />
          </g>
        </g>

        <!-- ==================== 5 ІНТЕРАКТИВНИХ СТАНЦІЙ ==================== -->

        <!-- СТАНЦІЯ 1: МІСТОК СКЛАДІВ -->
        <g id="station-bridge" class="station-node" data-station="bridge" filter="url(#softShadow)" role="button" tabindex="0" aria-label="Місток складів">
          <circle class="station-hitarea" cx="205" cy="500" r="95" fill="#FFFFFF" opacity="0.001" style="pointer-events:all;" />
          <circle class="station-ring pulse-halo" cx="205" cy="500" r="58" fill="none" stroke="#FEF3C7" stroke-width="4" opacity="0" />
          <path d="M 132 500 Q 205 462 278 500 L 278 524 Q 205 488 132 524 Z" fill="#B45309" stroke="#78350F" stroke-width="2.5" />
          <g stroke="#FDE68A" stroke-width="3" opacity="0.65">
            <line x1="152" y1="494" x2="152" y2="516" />
            <line x1="174" y1="487" x2="174" y2="509" />
            <line x1="196" y1="483" x2="196" y2="505" />
            <line x1="218" y1="483" x2="218" y2="505" />
            <line x1="240" y1="488" x2="240" y2="510" />
            <line x1="260" y1="495" x2="260" y2="517" />
          </g>
          <path d="M 136 476 Q 205 440 274 476" fill="none" stroke="#92400E" stroke-width="5" stroke-linecap="round" />
          <line x1="142" y1="475" x2="142" y2="502" stroke="#78350F" stroke-width="4" />
          <line x1="205" y1="458" x2="205" y2="484" stroke="#78350F" stroke-width="4" />
          <line x1="268" y1="475" x2="268" y2="502" stroke="#78350F" stroke-width="4" />

          <circle id="bridgeLanternGlow" cx="268" cy="462" r="28" fill="url(#windowWarmGlow)" opacity="${p.windowGlowOpacity}" class="sky-transition" />
          <rect x="263" y="456" width="10" height="13" rx="3" fill="#FEF08A" stroke="#92400E" stroke-width="2" />

          <!-- Червоний пікап із вантажем МА -->
          <g transform="translate(152, 444)">
            <rect x="6" y="8" width="26" height="20" rx="4" fill="#F59E0B" stroke="#FEF3C7" stroke-width="2" />
            <text x="19" y="22" text-anchor="middle" font-size="13" font-weight="800" fill="#0C4A6E">МА</text>
            <path d="M 2 24 L 40 24 L 40 10 Q 40 4 47 4 L 66 4 Q 74 4 78 16 L 88 18 Q 94 20 94 27 L 94 38 Q 94 42 88 42 L 6 42 Q 0 42 0 36 L 0 27 Q 0 24 2 24 Z"
                  fill="#F43F5E" stroke="#FFFFFF" stroke-width="2" />
            <path d="M 46 9 L 64 9 Q 69 9 72 19 L 46 19 Z" fill="#BAE6FD" />
            <circle cx="91" cy="27" r="4" fill="#FEF08A" />
            <circle cx="22" cy="42" r="10" fill="#1E293B" stroke="#FFFFFF" stroke-width="2" />
            <circle cx="22" cy="42" r="4" fill="#FEF3C7" />
            <circle cx="72" cy="42" r="10" fill="#1E293B" stroke="#FFFFFF" stroke-width="2" />
            <circle cx="72" cy="42" r="4" fill="#FEF3C7" />
          </g>

          <g transform="translate(205, 556)">
            <rect x="-86" y="-18" width="172" height="34" rx="17" fill="#FFFFFF" stroke="#38BDF8" stroke-width="3" />
            <text x="0" y="5" text-anchor="middle" font-size="16" font-weight="800" fill="#0C4A6E">🌉 Місток складів</text>
          </g>
        </g>

        <!-- СТАНЦІЯ 2: ПОВІТРЯНІ КУЛЬКИ -->
        <g id="station-balloons" class="station-node" data-station="balloons" filter="url(#softShadow)" role="button" tabindex="0" aria-label="Повітряні кульки">
          <circle class="station-hitarea" cx="272" cy="235" r="95" fill="#FFFFFF" opacity="0.001" style="pointer-events:all;" />
          <circle class="station-ring pulse-halo" cx="272" cy="235" r="58" fill="none" stroke="#FEF3C7" stroke-width="4" opacity="0" />
          <ellipse cx="272" cy="278" rx="64" ry="22" fill="#6EE7B7" opacity="0.65" />

          <g class="balloon-a">
            <path d="M 236 205 Q 246 242 264 268" fill="none" stroke="#FFFFFF" stroke-width="2" />
            <ellipse cx="234" cy="182" rx="22" ry="26" fill="#F43F5E" stroke="#FFFFFF" stroke-width="2" />
            <ellipse cx="226" cy="172" rx="5" ry="8" fill="#FDA4AF" opacity="0.7" />
            <text x="234" y="188" text-anchor="middle" font-size="14" font-weight="800" fill="#FFFFFF">ЛА</text>
          </g>

          <g class="balloon-b">
            <path d="M 274 188 Q 274 232 272 268" fill="none" stroke="#FFFFFF" stroke-width="2" />
            <ellipse cx="274" cy="160" rx="25" ry="30" fill="#F59E0B" stroke="#FFFFFF" stroke-width="2.5" />
            <ellipse cx="265" cy="148" rx="6" ry="9" fill="#FDE68A" opacity="0.75" />
            <text x="274" y="166" text-anchor="middle" font-size="15" font-weight="800" fill="#0C4A6E">ПО</text>
          </g>

          <g class="balloon-a">
            <path d="M 312 208 Q 298 242 280 268" fill="none" stroke="#FFFFFF" stroke-width="2" />
            <ellipse cx="314" cy="185" rx="21" ry="25" fill="#3B82F6" stroke="#FFFFFF" stroke-width="2" />
            <ellipse cx="307" cy="175" rx="5" ry="8" fill="#BAE6FD" opacity="0.75" />
            <text x="314" y="191" text-anchor="middle" font-size="14" font-weight="800" fill="#FFFFFF">МІ</text>
          </g>

          <rect x="254" y="260" width="36" height="22" rx="6" fill="#D97706" stroke="#FEF3C7" stroke-width="2" />
          <line x1="256" y1="270" x2="288" y2="270" stroke="#92400E" stroke-width="2" />

          <g transform="translate(272, 310)">
            <rect x="-94" y="-18" width="188" height="34" rx="17" fill="#FFFFFF" stroke="#F43F5E" stroke-width="3" />
            <text x="0" y="5" text-anchor="middle" font-size="16" font-weight="800" fill="#0C4A6E">🎈 Повітряні кульки</text>
          </g>
        </g>

        <!-- СТАНЦІЯ 3: СКЛАДОВИЙ ПОТЯГ -->
        <g id="station-train" class="station-node" data-station="train" filter="url(#softShadow)" role="button" tabindex="0" aria-label="Складовий потяг">
          <ellipse class="station-hitarea" cx="565" cy="195" rx="115" ry="78" fill="#FFFFFF" opacity="0.001" style="pointer-events:all;" />
          <circle class="station-ring pulse-halo" cx="565" cy="195" r="62" fill="none" stroke="#FEF3C7" stroke-width="4" opacity="0" />

          <circle class="steam-1" cx="520" cy="132" r="10" fill="#FFFFFF" />
          <circle class="steam-2" cx="524" cy="128" r="13" fill="#FFFFFF" />
          <circle class="steam-3" cx="516" cy="134" r="9" fill="#FFFFFF" />

          <g transform="translate(492, 136)">
            <line x1="88" y1="54" x2="104" y2="54" stroke="#0C4A6E" stroke-width="5" stroke-linecap="round" />
            <rect x="14" y="28" width="44" height="32" rx="8" fill="#3B82F6" stroke="#FFFFFF" stroke-width="2" />
            <rect x="48" y="10" width="38" height="50" rx="7" fill="#F43F5E" stroke="#FFFFFF" stroke-width="2" />
            <path d="M 43 12 L 91 12" stroke="#F59E0B" stroke-width="6" stroke-linecap="round" />
            <rect x="56" y="19" width="22" height="18" rx="4" fill="#FEF3C7" />
            <rect x="22" y="10" width="12" height="20" rx="3" fill="#0C4A6E" />
            <rect x="19" y="7" width="18" height="6" rx="3" fill="#F59E0B" />
            <polygon points="14,46 2,60 14,60" fill="#F59E0B" />
            <circle cx="28" cy="62" r="10" fill="#0C4A6E" stroke="#FEF3C7" stroke-width="2.5" />
            <circle cx="66" cy="62" r="12" fill="#0C4A6E" stroke="#FEF3C7" stroke-width="2.5" />

            <!-- Вагончик ТУ-ТУ -->
            <rect x="100" y="24" width="58" height="36" rx="8" fill="#F59E0B" stroke="#FFFFFF" stroke-width="2" />
            <rect x="108" y="30" width="42" height="22" rx="5" fill="#FEF3C7" />
            <text x="129" y="46" text-anchor="middle" font-size="14" font-weight="800" fill="#0C4A6E">ТУ-ТУ</text>
            <circle cx="115" cy="62" r="9" fill="#0C4A6E" stroke="#FEF3C7" stroke-width="2" />
            <circle cx="143" cy="62" r="9" fill="#0C4A6E" stroke="#FEF3C7" stroke-width="2" />
          </g>

          <g transform="translate(565, 240)">
            <rect x="-92" y="-18" width="184" height="34" rx="17" fill="#FFFFFF" stroke="#F59E0B" stroke-width="3" />
            <text x="0" y="5" text-anchor="middle" font-size="16" font-weight="800" fill="#0C4A6E">🚂 Складовий потяг</text>
          </g>
        </g>

        <!-- СТАНЦІЯ 4: СКЛАДИ СЛОВО -->
        <g id="station-words" class="station-node" data-station="words" filter="url(#softShadow)" role="button" tabindex="0" aria-label="Склади слово">
          <circle class="station-hitarea" cx="845" cy="330" r="95" fill="#FFFFFF" opacity="0.001" style="pointer-events:all;" />
          <circle class="station-ring pulse-halo" cx="845" cy="315" r="58" fill="none" stroke="#FEF3C7" stroke-width="4" opacity="0" />
          <ellipse cx="845" cy="336" rx="76" ry="26" fill="#FEF3C7" stroke="#F59E0B" stroke-width="3" />
          <ellipse cx="845" cy="336" rx="64" ry="19" fill="#FDE68A" />

          <!-- Кубики М - А - К -->
          <g transform="translate(778, 286) rotate(-5)">
            <rect x="0" y="0" width="40" height="40" rx="8" fill="#3B82F6" stroke="#FFFFFF" stroke-width="2.5" />
            <rect x="5" y="5" width="30" height="30" rx="5" fill="#DBEAFE" />
            <text x="20" y="27" text-anchor="middle" font-size="20" font-weight="900" fill="#0C4A6E">М</text>
          </g>
          <g transform="translate(825, 280) rotate(2)">
            <rect x="0" y="0" width="40" height="40" rx="8" fill="#F43F5E" stroke="#FFFFFF" stroke-width="2.5" />
            <rect x="5" y="5" width="30" height="30" rx="5" fill="#FFE4E6" />
            <text x="20" y="27" text-anchor="middle" font-size="20" font-weight="900" fill="#0C4A6E">А</text>
          </g>
          <g transform="translate(872, 287) rotate(6)">
            <rect x="0" y="0" width="40" height="40" rx="8" fill="#10B981" stroke="#FFFFFF" stroke-width="2.5" />
            <rect x="5" y="5" width="30" height="30" rx="5" fill="#D1FAE5" />
            <text x="20" y="27" text-anchor="middle" font-size="20" font-weight="900" fill="#0C4A6E">К</text>
          </g>

          <g transform="translate(924, 304)">
            <line x1="0" y1="10" x2="0" y2="26" stroke="#059669" stroke-width="3" stroke-linecap="round" />
            <circle cx="-5" cy="7" r="6" fill="#F43F5E" />
            <circle cx="5" cy="7" r="6" fill="#F43F5E" />
            <circle cx="0" cy="2" r="6" fill="#FB7185" />
            <circle cx="0" cy="8" r="3.5" fill="#0C4A6E" />
          </g>

          <g transform="translate(845, 378)">
            <rect x="-82" y="-18" width="164" height="34" rx="17" fill="#FFFFFF" stroke="#10B981" stroke-width="3" />
            <text x="0" y="5" text-anchor="middle" font-size="16" font-weight="800" fill="#0C4A6E">🔤 Склади слово</text>
          </g>
        </g>

        <!-- СТАНЦІЯ 5: АЛЬБОМ ДРУЗІВ (Будиночок) -->
        <g id="station-album" class="station-node" data-station="album" filter="url(#softShadow)" role="button" tabindex="0" aria-label="Альбом друзів">
          <circle class="station-hitarea" cx="845" cy="525" r="98" fill="#FFFFFF" opacity="0.001" style="pointer-events:all;" />
          <circle class="station-ring pulse-halo" cx="845" cy="525" r="66" fill="none" stroke="#FEF3C7" stroke-width="4" opacity="0" />
          <ellipse id="cottageGrassGlow" cx="845" cy="568" rx="95" ry="26" fill="#FDE047" opacity="${p.grassGlowOpacity}" class="sky-transition" />

          <!-- Парканчик -->
          <g fill="#FEF3C7" stroke="#D97706" stroke-width="1.5">
            <rect x="744" y="528" width="8" height="24" rx="3" />
            <rect x="758" y="528" width="8" height="24" rx="3" />
            <rect x="772" y="528" width="8" height="24" rx="3" />
            <line x1="742" y1="538" x2="784" y2="538" stroke="#D97706" stroke-width="3" />
          </g>

          <!-- Затишний Будиночок Друзів -->
          <g transform="translate(780, 444)">
            <rect x="96" y="6" width="18" height="34" rx="3" fill="#F59E0B" stroke="#FFFFFF" stroke-width="2" />
            <rect x="16" y="42" width="108" height="72" rx="8" fill="#FEF3C7" stroke="#F59E0B" stroke-width="2.5" />
            <path d="M 4 48 L 70 4 L 136 48 Z" fill="#F43F5E" stroke="#FFFFFF" stroke-width="3" stroke-linejoin="round" />
            <circle cx="70" cy="30" r="10" fill="${p.windowFill}" stroke="#FFFFFF" stroke-width="2.5" id="atticWindow" class="sky-transition" />

            <path d="M 56 114 L 56 76 A 14 14 0 0 1 84 76 L 84 114 Z" fill="#3B82F6" stroke="#FFFFFF" stroke-width="2.5" />
            <circle cx="78" cy="96" r="2.8" fill="#FDE68A" />
            <circle cx="70" cy="82" r="4" fill="#FEF3C7" />
            <circle cx="65" cy="76" r="2" fill="#FEF3C7" />
            <circle cx="70" cy="74" r="2" fill="#FEF3C7" />
            <circle cx="75" cy="76" r="2" fill="#FEF3C7" />

            <circle id="windowGlowLeft" cx="36" cy="76" r="28" fill="url(#windowWarmGlow)" opacity="${p.windowGlowOpacity}" class="sky-transition" />
            <circle id="windowGlowRight" cx="104" cy="76" r="28" fill="url(#windowWarmGlow)" opacity="${p.windowGlowOpacity}" class="sky-transition" />

            <rect id="cottageWinLeft" x="24" y="64" width="24" height="24" rx="5" fill="${p.windowFill}" stroke="#FFFFFF" stroke-width="2.5" class="sky-transition" />
            <line x1="36" y1="64" x2="36" y2="88" stroke="#FFFFFF" stroke-width="2" />
            <line x1="24" y1="76" x2="48" y2="76" stroke="#FFFFFF" stroke-width="2" />

            <rect id="cottageWinRight" x="92" y="64" width="24" height="24" rx="5" fill="${p.windowFill}" stroke="#FFFFFF" stroke-width="2.5" class="sky-transition" />
            <line x1="104" y1="64" x2="104" y2="88" stroke="#FFFFFF" stroke-width="2" />
            <line x1="92" y1="76" x2="116" y2="76" stroke="#FFFFFF" stroke-width="2" />

            <rect x="134" y="88" width="5" height="26" rx="2" fill="#92400E" />
            <path d="M 126 90 L 148 90 A 8 8 0 0 0 148 76 L 126 76 Z" fill="#10B981" stroke="#FFFFFF" stroke-width="2" />
            <text x="136" y="87" text-anchor="middle" font-size="12" font-weight="800" fill="#FEF3C7">★</text>
          </g>

          <g transform="translate(845, 584)">
            <rect x="-86" y="-18" width="172" height="34" rx="17" fill="#FFFFFF" stroke="#F43F5E" stroke-width="3" />
            <text x="0" y="5" text-anchor="middle" font-size="16" font-weight="800" fill="#0C4A6E">🏡 Альбом друзів</text>
          </g>
        </g>

        <!-- ==================== 7. ЦУЦЕНЯ ТОСЯ НА СТЕЖЦІ ==================== -->
        <g id="timCharacter" transform="translate(520, 340)" style="pointer-events: none;" filter="url(#softShadow)">
          <ellipse id="timShadow" cx="42" cy="78" rx="22" ry="7" fill="#064E3B" opacity="0.32" />

          <g id="timHopBody" class="tim-idle-body">
            <!-- Хвостик Тосі -->
            <path class="tim-tail" d="M 32 56 Q 12 46 14 34 Q 20 32 25 40 Q 30 48 36 54 Z" fill="#F59E0B" stroke="#78350F" stroke-width="2" />
            <circle class="tim-tail" cx="15" cy="35" r="4.5" fill="#FEF3C7" />

            <!-- Тулуб (золотисто-карамельний із кремовим животиком) -->
            <rect x="27" y="42" width="30" height="30" rx="14" fill="#FBBF24" stroke="#78350F" stroke-width="2.2" />
            <ellipse cx="43" cy="58" rx="10" ry="11" fill="#FEF3C7" />

            <!-- Небесно-блакитна бандана з соняшником -->
            <path d="M 28 42 Q 42 46 56 42 L 45 54 Z" fill="#38BDF8" stroke="#0369A1" stroke-width="1.8" stroke-linejoin="round" />
            <circle cx="45" cy="48" r="2.8" fill="#FACC15" />
            <circle cx="45" cy="48" r="1.3" fill="#78350F" />

            <!-- Лапки та привітна ручка -->
            <ellipse cx="34" cy="73" rx="7" ry="5" fill="#FEF3C7" stroke="#78350F" stroke-width="2" />
            <ellipse cx="51" cy="73" rx="7" ry="5" fill="#FEF3C7" stroke="#78350F" stroke-width="2" />
            <path d="M 54 48 Q 67 40 65 31" fill="none" stroke="#FBBF24" stroke-width="7" stroke-linecap="round" />
            <circle cx="65" cy="31" r="4.5" fill="#FEF3C7" stroke="#78350F" stroke-width="1.8" />

            <!-- Шоколадні висячі вушка -->
            <path d="M 27 14 Q 11 16 14 35 Q 20 38 25 27 Z" fill="#78350F" stroke="#451A03" stroke-width="2" />
            <path d="M 57 14 Q 73 16 70 35 Q 64 38 59 27 Z" fill="#78350F" stroke="#451A03" stroke-width="2" />

            <!-- Голова, мордочка та очі -->
            <rect x="23" y="10" width="38" height="34" rx="17" fill="#FBBF24" stroke="#78350F" stroke-width="2.2" />
            <ellipse cx="43" cy="20" rx="5" ry="8" fill="#FEF3C7" opacity="0.85" />
            <ellipse cx="44" cy="33" rx="14" ry="9.5" fill="#FEF3C7" />
            <ellipse cx="35" cy="17" rx="3.5" ry="2" fill="#78350F" />
            <ellipse cx="51" cy="17" rx="3.5" ry="2" fill="#78350F" />

            <circle cx="36" cy="24" r="4.2" fill="#FFFFFF" />
            <circle cx="37" cy="24" r="2.4" fill="#1E293B" />
            <circle cx="51" cy="24" r="4.2" fill="#FFFFFF" />
            <circle cx="52" cy="24" r="2.4" fill="#1E293B" />
            <ellipse cx="44" cy="30" rx="4.2" ry="3" fill="#1E293B" />
            <path d="M 39 36 Q 44 40 50 36" fill="none" stroke="#78350F" stroke-width="2.2" stroke-linecap="round" />
          </g>

          <!-- Мовна бульбашка Тосі -->
          <g id="timBubbleGroup" transform="translate(42, -14)">
            <rect id="timBubbleRect" x="-115" y="-23" width="230" height="30" rx="15" fill="#FEF3C7" stroke="#F59E0B" stroke-width="2.5" />
            <polygon points="-6,7 6,7 0,14" fill="#FEF3C7" stroke="#F59E0B" stroke-width="2" />
            <line x1="-5" y1="7" x2="5" y2="7" stroke="#FEF3C7" stroke-width="3" />
            <text id="timBubbleText" x="0" y="-8" text-anchor="middle" dominant-baseline="central" font-size="12.5" font-weight="800" fill="#0C4A6E">Куди вирушимо, друже?</text>
          </g>
        </g>

        <!-- Вечірнє напівпрозоре затемнення -->
        <rect id="ambientTintOverlay" x="-1200" y="-1200" width="3520" height="3400" fill="#1E1B4B" opacity="${p.tintOpacity}" style="pointer-events: none;" class="sky-transition" />
      </svg>
    `;
  }
}
