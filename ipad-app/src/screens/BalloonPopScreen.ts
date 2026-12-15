/**
 * Міні-гра «Повітряні кульки» v3.0 для iPad Pro 10.5" (1112×834 pt, 120Hz ProMotion):
 * - 3 просторі смуги польоту глянцевих 3D-фольгованих кульок (Сердечко, Зірочка, Кошеня, Ведмежа, Сонечко)
 * - 5-зіркова шкала прогресу серії у верхньому HUD
 * - Чесна 120Hz dt-фізика плавного підйому з похитуванням та хвилястою ниточкою
 * - Розумна підказка Тосі після 2 помилок або 5.2 сек роздумів
 * - Pixar-ефект лопання «Sparkle Puff & Float Strings» + перехід до наступного завдання
 */

import { SoundManager } from '../audio/SoundManager';
import { BalloonChoice, BalloonTask, LevelRepository, shuffleArray } from '../data/LevelRepository';
import { JuicySpring, proMotionLoop } from '../engine/JuicySpring';
import { BalloonSkyCanvas } from '../views/BalloonSkyCanvas';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { FOIL_PALETTES, FOIL_SHAPES_LIST, FoilBalloonCanvas } from '../views/FoilBalloonCanvas';
import { HOME_ICON_SVG } from '../views/HudIcons';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

interface ActiveBalloonSlot {
  view: FoilBalloonCanvas;
  choice: BalloonChoice;
  laneIndex: number;
  baseX: number;
  y: number;
  speedPtPerSec: number;
  swayPhase: number;
  swayAmp: number;
  wobbleSec: number;
  popped: boolean;
  popAnimSec: number;
}

export class BalloonPopScreen implements AppScreen {
  private static introPromptHeardInSession: boolean = false;
  static resetSessionIntro(): void { BalloonPopScreen.introPromptHeardInSession = false; }

  private readonly ctx: AppContext;
  private readonly tasks: BalloonTask[];
  private currentIndex: number = 0;

  private rootEl: HTMLDivElement | null = null;
  private skyCanvas: BalloonSkyCanvas | null = null;
  private mascot: PuppyMascotCanvas | null = null;
  private playLayerEl: HTMLDivElement | null = null;
  private starsValEl: HTMLElement | null = null;
  private seriesDotsEl: HTMLDivElement | null = null;

  private slots: ActiveBalloonSlot[] = [];
  private roundLocked: boolean = false;
  private flightStarted: boolean = false;
  private replacingPrompt: boolean = false;
  private pendingPostPop: boolean = false;
  private pendingBubbleParty: boolean = false;
  private isFirstRound: boolean = true;
  private solvedFirstTry: boolean = true;
  private wrongTries: number = 0;
  private idleSec: number = 0;
  private smartHintActive: boolean = false;
  private phaseSec: number = 0;

  private unsubscribeLoop: (() => void) | null = null;
  private visibilityHandler: (() => void) | null = null;
  private nextRoundTimerId: number | null = null;
  private introFailsafeTimerId: number | null = null;
  private initRafId: number | null = null;
  private isDestroyed: boolean = false;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
    this.tasks = shuffleArray(LevelRepository.getBalloonTasks());
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    this.rootEl = root;

    this.skyCanvas = new BalloonSkyCanvas();
    this.skyCanvas.mount(root);

    // Верхній HUD із 5-зірковою шкалою серії
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" class="btn-circle" aria-label="До Долини Пригод">
          ${HOME_ICON_SVG}
        </button>
        <div id="series-progress" class="hud-pill" style="gap:6px;padding:0 18px;font-size:24px;" title="До свята бульбашок"></div>
      </div>
      <div class="hud-group">
        <button id="btn-listen" class="hud-pill listen-pill">🔊 Послухай</button>
        <div class="hud-pill stars-pill">⭐ <span id="balloon-stars">${this.ctx.progressManager.getStars()}</span></div>
      </div>
    `;
    root.appendChild(hud);
    this.starsValEl = hud.querySelector('#balloon-stars') as HTMLElement;
    this.seriesDotsEl = hud.querySelector('#series-progress') as HTMLDivElement;
    this.refreshSeriesStarsHud();

    // Ігрова сцена з 3 фольгованими кульками
    const playLayer = document.createElement('div');
    playLayer.style.position = 'absolute';
    playLayer.style.inset = '0';
    playLayer.style.zIndex = '16';
    playLayer.style.overflow = 'hidden';
    root.appendChild(playLayer);
    this.playLayerEl = playLayer;

    // Створюємо 3 перевикористовувані екземпляри FoilBalloonCanvas (0 алокацій між раундами!)
    for (let i = 0; i < 3; i++) {
      const balloonView = new FoilBalloonCanvas(212, 258);
      playLayer.appendChild(balloonView.rootEl);
      const slotIndex = i;
      balloonView.rootEl.addEventListener('pointerdown', (e: PointerEvent) => {
        e.stopPropagation();
        this.onBalloonTapped(slotIndex);
      });
      this.slots.push({
        view: balloonView,
        choice: { text: 'МА', audioId: 'snd_ma', isCorrect: i === 0 },
        laneIndex: i,
        baseX: 200,
        y: 500,
        speedPtPerSec: 68,
        swayPhase: i * 1.9,
        swayAmp: 20,
        wobbleSec: 0,
        popped: false,
        popAnimSec: 0,
      });
    }

    // Кутовий помічник Цуценя Тося
    const mascotDock = document.createElement('div');
    mascotDock.className = 'mascot-helper-dock';
    const mascotBtn = document.createElement('button');
    mascotBtn.className = 'mascot-canvas-btn';
    mascotBtn.setAttribute('aria-label', 'Повторити завдання');
    mascotDock.appendChild(mascotBtn);
    root.appendChild(mascotDock);

    this.mascot = new PuppyMascotCanvas(108);
    this.mascot.mount(mascotBtn);

    container.appendChild(root);

    const homeBtn = hud.querySelector('#btn-home') as HTMLButtonElement;
    const listenBtn = hud.querySelector('#btn-listen') as HTMLButtonElement;
    JuicySpring.attachToAll([homeBtn, listenBtn, mascotBtn], true);

    homeBtn.addEventListener('click', () => this.ctx.navigate(ScreenId.VALLEY));
    listenBtn.addEventListener('click', () => this.playTargetPrompt());
    mascotBtn.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(mascotBtn);
      this.playTargetPrompt();
    });

    this.unsubscribeLoop = proMotionLoop.subscribe((dt) => {
      this.tick120Hz(dt);
      return true;
    });

    this.visibilityHandler = () => {
      if (!document.hidden) {
        if (this.pendingPostPop) this.finishPostPopRound(0);
        else if (!this.flightStarted && this.roundLocked) this.launchBalloonsFlight();
      }
    };
    document.addEventListener('visibilitychange', this.visibilityHandler);

    this.initRafId = requestAnimationFrame(() => {
      this.initRafId = null;
      if (this.isDestroyed) return;
      this.startRound();
    });
  }

  private currentTask(): BalloonTask {
    return this.tasks[this.currentIndex % this.tasks.length];
  }

  private refreshSeriesStarsHud(): void {
    if (!this.seriesDotsEl) return;
    const stars = this.ctx.progressManager.getStars();
    const filled = stars % 5;
    let html = '';
    for (let i = 0; i < 5; i++) {
      const lit = i < filled;
      html += `<span style="opacity:${lit ? '1' : '0.28'};transform:scale(${lit ? '1.08' : '0.92'});display:inline-block;">⭐</span>`;
    }
    this.seriesDotsEl.innerHTML = html;
  }

  private startRound(): void {
    if (!this.playLayerEl) return;
    const task = this.currentTask();
    const shuffledChoices = shuffleArray(task.choices);
    const shuffledShapes = shuffleArray(FOIL_SHAPES_LIST);
    const shuffledPalettes = shuffleArray(FOIL_PALETTES);

    const stageW = this.playLayerEl.clientWidth || window.innerWidth;
    const stageH = this.playLayerEl.clientHeight || window.innerHeight;
    const laneRatios = [0.23, 0.50, 0.77];

    this.roundLocked = true; // Заблоковано для натискання до завершення пояснення!
    this.flightStarted = false;
    this.pendingPostPop = false;
    this.pendingBubbleParty = false;
    this.solvedFirstTry = true;
    this.wrongTries = 0;
    this.idleSec = 0;
    this.smartHintActive = false;

    for (let i = 0; i < 3; i++) {
      const slot = this.slots[i];
      slot.choice = shuffledChoices[i];
      slot.laneIndex = i;
      slot.baseX = stageW * laneRatios[i] - 106;
      // Кульки спочатку сховані внизу за екраном
      slot.y = stageH + 40 + i * 35;
      slot.speedPtPerSec = 60 + Math.random() * 18;
      slot.swayPhase = Math.random() * Math.PI * 2;
      slot.swayAmp = 16 + Math.random() * 9;
      slot.wobbleSec = 0;
      slot.popped = false;
      slot.popAnimSec = 0;

      slot.view.rootEl.style.opacity = '0';
      slot.view.rootEl.style.pointerEvents = 'none';
      slot.view.configure(slot.choice.text, shuffledShapes[i], shuffledPalettes[i]);
    }

    this.playTargetPromptAndLaunch();
  }

  private playTargetPromptAndLaunch(): void {
    const task = this.currentTask();
    const playFullIntro = this.isFirstRound && !BalloonPopScreen.introPromptHeardInSession;
    const steps = playFullIntro
      ? [SoundManager.pauseStep(250), SoundManager.step('prompt_balloon', 320), SoundManager.step(task.targetAudioId, 150)]
      : [SoundManager.pauseStep(220), SoundManager.step(task.targetAudioId, 150)];
    this.mascot?.listen(playFullIntro ? 5200 : 1600);
    this.isFirstRound = false;
    BalloonPopScreen.introPromptHeardInSession = true;
    this.ctx.soundManager.playSequence(steps, () => this.launchBalloonsFlight(), () => this.onIntroCancelled());
    if (!this.isDestroyed && !this.flightStarted) this.armIntroFailsafe(steps);
  }

  private clearIntroFailsafe(): void {
    if (this.introFailsafeTimerId !== null) {
      window.clearTimeout(this.introFailsafeTimerId);
      this.introFailsafeTimerId = null;
    }
  }

  private armIntroFailsafe(steps: Array<{ clipId: string | null; pauseAfterMs: number }>): void {
    this.clearIntroFailsafe();
    const expectedMs = steps.reduce((sum, s) => sum + s.pauseAfterMs + (s.clipId ? this.ctx.soundManager.getDurationMs(s.clipId) : 0), 0);
    const delayMs = this.ctx.soundManager.isAudioBlocked() ? 1600 : Math.max(1800, expectedMs + 1400);
    this.introFailsafeTimerId = window.setTimeout(() => {
      this.introFailsafeTimerId = null;
      if (this.isDestroyed || this.flightStarted) return;
      this.ctx.soundManager.cancelPendingSequences();
      if (!this.flightStarted) this.launchBalloonsFlight();
    }, delayMs);
  }

  private onIntroCancelled(): void {
    if (this.replacingPrompt || this.isDestroyed || this.flightStarted) return;
    this.launchBalloonsFlight();
  }

  private launchBalloonsFlight(): void {
    this.clearIntroFailsafe();
    if (this.isDestroyed || !this.playLayerEl || this.flightStarted) return;
    const stageH = this.playLayerEl.clientHeight || window.innerHeight;

    for (let i = 0; i < 3; i++) {
      const slot = this.slots[i];
      slot.y = stageH * (0.64 + (i % 2) * 0.16) + Math.random() * 30;
      slot.view.rootEl.style.opacity = '1';
      slot.view.rootEl.style.pointerEvents = 'auto';
    }

    this.flightStarted = true;
    this.roundLocked = false;
  }

  private playTargetPrompt(): void {
    if (this.isDestroyed || this.pendingPostPop || (this.flightStarted && this.roundLocked)) return;
    const task = this.currentTask();
    this.mascot?.listen(1800);
    if (!this.flightStarted && this.roundLocked) {
      // Якщо дитина натиснула «Послухай» або Тосю під час вступної фрази — зберігаємо колбек запуску кульок!
      const steps = [SoundManager.step(task.targetAudioId, 150)];
      this.replacingPrompt = true;
      this.ctx.soundManager.playSequence(steps, () => this.launchBalloonsFlight(), () => this.onIntroCancelled());
      this.replacingPrompt = false;
      if (!this.isDestroyed && !this.flightStarted) this.armIntroFailsafe(steps);
    } else {
      this.ctx.soundManager.playVoice(task.targetAudioId);
    }
  }

  private onBalloonTapped(slotIndex: number): void {
    if (this.roundLocked) return;
    const slot = this.slots[slotIndex];
    if (!slot || slot.popped) return;

    this.idleSec = 0;
    const task = this.currentTask();

    if (!slot.choice.isCorrect) {
      // Лагідна реакція на помилку без штрафу: озвучуємо натиснуту кульку і нагадуємо потрібну!
      this.solvedFirstTry = false;
      this.wrongTries += 1;
      slot.wobbleSec = 0.44;
      this.ctx.soundManager.playEffect('snd_wrong');
      this.mascot?.encourage(1600);

      if (this.wrongTries >= 2) {
        this.activateSmartHint();
      }

      this.ctx.soundManager.playSequence([
        SoundManager.pauseStep(180),
        SoundManager.step(slot.choice.audioId, 160),
        SoundManager.step('prompt_hint', 120),
        SoundManager.step(task.targetAudioId, 0),
      ]);
      return;
    }

    // ПРАВИЛЬНА КУЛЬКА! Pixar Sparkle Puff & Float Strings!
    this.roundLocked = true;
    slot.popped = true;
    slot.popAnimSec = 0.001;
    slot.view.rootEl.style.pointerEvents = 'none';

    const rect = slot.view.rootEl.getBoundingClientRect();
    const cx = rect.left + rect.width * 0.5;
    const cy = rect.top + rect.height * 0.42;

    this.ctx.soundManager.playEffect('snd_pop');
    this.skyCanvas?.triggerBalloonPopEffect(cx, cy, slot.view.getPaletteMidColor());
    this.ctx.confetti.burstAt(cx, cy, ParticleTheme.RAINBOW_STARS, 48);
    this.mascot?.celebrate(2400);

    this.ctx.progressManager.recordAttemptResult(task.targetText, this.solvedFirstTry);
    const totalStars = this.ctx.progressManager.addStar();
    if (this.starsValEl) {
      this.starsValEl.textContent = String(totalStars);
    }
    this.refreshSeriesStarsHud();

    const isParty = this.ctx.progressManager.isBubblePartyMilestone(totalStars);
    this.pendingPostPop = true;
    this.pendingBubbleParty = isParty;

    this.ctx.soundManager.playSequence(
      [
        SoundManager.step(task.targetAudioId, 140),
        SoundManager.step('snd_success', 110),
        SoundManager.step(this.ctx.soundManager.pickRandomPraiseId(), 0),
      ],
      () => this.finishPostPopRound(260),
      () => this.onWinCancelled()
    );
  }

  private onWinCancelled(): void {
    if (this.isDestroyed || !this.pendingPostPop) return;
    if (typeof document !== 'undefined' && document.hidden) return;
    if (this.nextRoundTimerId !== null) window.clearTimeout(this.nextRoundTimerId);
    this.nextRoundTimerId = window.setTimeout(() => {
      this.nextRoundTimerId = null;
      this.finishPostPopRound(0);
    }, 0);
  }

  private finishPostPopRound(delayMs: number): void {
    if (this.isDestroyed || !this.pendingPostPop) return;
    this.pendingPostPop = false;
    const isParty = this.pendingBubbleParty;
    this.pendingBubbleParty = false;
    if (isParty) {
      this.ctx.bubbleParty.startParty(() => this.advanceRound());
    } else if (delayMs > 0) {
      this.nextRoundTimerId = window.setTimeout(() => {
        this.nextRoundTimerId = null;
        this.advanceRound();
      }, delayMs);
    } else {
      this.advanceRound();
    }
  }

  private activateSmartHint(): void {
    if (this.smartHintActive) return;
    this.smartHintActive = true;
    this.mascot?.pointHint(2600);
    for (const s of this.slots) {
      if (s.choice.isCorrect) {
        s.view.setHintHalo(true);
      }
    }
  }

  private advanceRound(): void {
    if (this.isDestroyed || !this.playLayerEl) return;
    this.currentIndex = (this.currentIndex + 1) % this.tasks.length;
    this.startRound();
  }

  private tick120Hz(dt: number): void {
    if (!this.playLayerEl) return;
    this.phaseSec += dt;

    const stageW = this.playLayerEl.clientWidth || window.innerWidth;
    const stageH = this.playLayerEl.clientHeight || window.innerHeight;
    const laneRatios = [0.23, 0.50, 0.77];
    const baseScale = stageW < 680 ? Math.max(0.58, Math.min(1, stageW / 680)) : 1;

    for (let i = 0; i < this.slots.length; i++) {
      const slot = this.slots[i];
      slot.baseX = stageW * laneRatios[slot.laneIndex] - 106;

      if (!this.flightStarted) {
        // Поки Тося пояснює завдання, кульки залишаються схованими внизу
        continue;
      }

      if (slot.popped) {
        slot.popAnimSec += dt;
        const p = Math.min(1, slot.popAnimSec / 0.22);
        const scale = baseScale * (1 + 0.48 * p);
        const alpha = 1 - p;
        const x = slot.baseX + Math.sin(slot.swayPhase) * slot.swayAmp;
        slot.view.rootEl.style.opacity = alpha.toFixed(3);
        slot.view.rootEl.style.transform = `translate3d(${x.toFixed(1)}px, ${slot.y.toFixed(1)}px, 0) scale(${scale.toFixed(3)})`;
        continue;
      }

      // Невагомий підйом угору + циклічне повернення знизу, щоб кулька ніколи не зникала назавжди
      slot.y -= slot.speedPtPerSec * dt;
      if (slot.y < -230) {
        slot.y = stageH + 30;
      }

      slot.swayPhase += 1.85 * dt;
      const swayX = Math.sin(slot.swayPhase) * slot.swayAmp * baseScale;
      let wobbleX = 0;
      if (slot.wobbleSec > 0) {
        slot.wobbleSec = Math.max(0, slot.wobbleSec - dt);
        wobbleX = Math.sin(slot.wobbleSec * 38) * 14 * baseScale;
      }

      const tiltDeg = Math.cos(slot.swayPhase) * 4.8;
      let scale = baseScale;
      if (this.smartHintActive && slot.choice.isCorrect) {
        scale = baseScale * (1.11 + Math.sin(this.phaseSec * 5.5) * 0.05);
      }

      const finalX = slot.baseX + swayX + wobbleX;
      slot.view.rootEl.style.transform = `translate3d(${finalX.toFixed(1)}px, ${slot.y.toFixed(1)}px, 0) rotate(${tiltDeg.toFixed(2)}deg) scale(${scale.toFixed(3)})`;
      slot.view.updateStringPhase(slot.swayPhase * 1.7);
    }
  }

  destroy(): void {
    this.isDestroyed = true;
    this.clearIntroFailsafe();
    if (this.initRafId !== null) {
      cancelAnimationFrame(this.initRafId);
      this.initRafId = null;
    }
    if (this.nextRoundTimerId !== null) {
      window.clearTimeout(this.nextRoundTimerId);
      this.nextRoundTimerId = null;
    }
    if (this.unsubscribeLoop) {
      this.unsubscribeLoop();
      this.unsubscribeLoop = null;
    }
    if (this.visibilityHandler) {
      document.removeEventListener('visibilitychange', this.visibilityHandler);
      this.visibilityHandler = null;
    }
    this.mascot?.destroy();
    this.mascot = null;
    this.skyCanvas?.destroy();
    this.skyCanvas = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
