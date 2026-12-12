/**
 * Міні-гра «Складовий потяг» v3.0 для iPad Pro 10.5" (1112×834 pt, 120Hz ProMotion):
 * - Локомотив везе перший склад («РИ-»), а дитина приєднує правильний вагончик другого складу («-БА»)
 * - Підтримує і перетягування з інерційним нахилом (-7°..+7°) та магнітним автозчепленням («Magnetic Coupler»),
 *   і зручний дотик (tap-to-couple) для молодших долоньок
 * - Загадковий силует персонажа зверху розквітає барвами («РИБА!») і відкриває наклейку в «Альбомі друзів»!
 */

import { SoundManager } from '../audio/SoundManager';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { LevelRepository, shuffleArray, SyllableTrainTask, WagonOption } from '../data/LevelRepository';
import { JuicySpring, proMotionLoop } from '../engine/JuicySpring';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { TrainLandscapeCanvas } from '../views/TrainLandscapeCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

interface DraggableWagon {
  el: HTMLDivElement;
  option: WagonOption;
}

export class SyllableTrainScreen implements AppScreen {
  private readonly ctx: AppContext;
  private readonly tasks: SyllableTrainTask[];
  private currentIndex: number = 0;

  private rootEl: HTMLDivElement | null = null;
  private landscape: TrainLandscapeCanvas | null = null;
  private mascot: PuppyMascotCanvas | null = null;

  private charImgEl: HTMLImageElement | null = null;
  private charBadgeEl: HTMLDivElement | null = null;
  private charCardEl: HTMLDivElement | null = null;
  private trainRowEl: HTMLDivElement | null = null;
  private locoBtnEl: HTMLButtonElement | null = null;
  private locoSylEl: HTMLElement | null = null;
  private dropSlotEl: HTMLDivElement | null = null;
  private depotRowEl: HTMLDivElement | null = null;
  private actionRowEl: HTMLDivElement | null = null;
  private starsValEl: HTMLElement | null = null;

  private wagons: DraggableWagon[] = [];
  private roundSolved: boolean = false;
  private solvedFirstTry: boolean = true;
  private wrongTries: number = 0;
  private idleSec: number = 0;
  private hintShown: boolean = false;
  private chugAnimSec: number = 0;
  private steamTimerSec: number = 0;

  private dragState: {
    wagon: DraggableWagon;
    pointerId: number;
    startClientX: number;
    startClientY: number;
    lastClientX: number;
    lastMoveMs: number;
    dx: number;
    dy: number;
    tiltDeg: number;
    movedEnough: boolean;
  } | null = null;

  private unsubscribeLoop: (() => void) | null = null;
  private initRafId: number | null = null;
  private isDestroyed: boolean = false;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
    this.tasks = shuffleArray(LevelRepository.getTrainTasks());
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    this.rootEl = root;

    this.landscape = new TrainLandscapeCanvas();
    this.landscape.mount(root);

    // Верхній HUD
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" class="btn-circle" aria-label="До Долини Пригод">
          <img src="assets/svg/ic_home.svg" width="30" height="30" alt="" />
        </button>
        <div class="hud-pill" style="font-size:21px;">🚂 Складовий потяг</div>
      </div>
      <div class="hud-group">
        <button id="btn-listen" class="hud-pill listen-pill">🔊 Послухай</button>
        <div class="hud-pill stars-pill">⭐ <span id="train-stars">${this.ctx.progressManager.getStars()}</span></div>
      </div>
    `;
    root.appendChild(hud);
    this.starsValEl = hud.querySelector('#train-stars') as HTMLElement;

    // Основна вертикальна компоновка під iPad 1112×834 pt
    const content = document.createElement('div');
    content.style.position = 'relative';
    content.style.zIndex = '18';
    content.style.flex = '1';
    content.style.display = 'flex';
    content.style.flexDirection = 'column';
    content.style.alignItems = 'center';
    content.style.justifyContent = 'space-between';
    content.style.padding = '4px 24px 18px 24px';
    root.appendChild(content);

    // 1. Загадковий силует персонажа зверху
    const charCard = document.createElement('div');
    charCard.className = 'character-showcase-card';
    charCard.style.cursor = 'pointer';
    charCard.style.minWidth = '240px';
    charCard.style.padding = '12px 26px';
    charCard.innerHTML = `
      <img id="train-char-img" class="silhouette-mystery" src="assets/svg/img_fish.svg" width="108" height="108" alt="" style="object-fit:contain;" />
      <div id="train-char-badge" class="character-badge-pill">? ? ?</div>
    `;
    content.appendChild(charCard);
    this.charCardEl = charCard;
    this.charImgEl = charCard.querySelector('#train-char-img') as HTMLImageElement;
    this.charBadgeEl = charCard.querySelector('#train-char-badge') as HTMLDivElement;

    // 2. Залізнична колія на всю ширину екрана (від краю до краю!) + Локомотив впритул до вагончика
    const trackStage = document.createElement('div');
    trackStage.style.position = 'relative';
    trackStage.style.width = '100vw';
    trackStage.style.marginLeft = '-24px';
    trackStage.style.marginRight = '-24px';
    trackStage.style.height = '192px';
    trackStage.style.display = 'flex';
    trackStage.style.alignItems = 'flex-end';
    trackStage.style.justifyContent = 'center';
    trackStage.style.paddingBottom = '18px';

    const trackBar = document.createElement('div');
    trackBar.id = 'train-fullwidth-track';
    trackBar.style.position = 'absolute';
    trackBar.style.left = '0';
    trackBar.style.right = '0';
    trackBar.style.width = '100%';
    trackBar.style.bottom = '8px';
    trackBar.style.height = '28px';
    trackBar.style.backgroundImage = 'url("assets/svg/ic_railway_track.svg")';
    trackBar.style.backgroundRepeat = 'repeat-x';
    trackBar.style.backgroundSize = 'auto 28px';
    trackStage.appendChild(trackBar);

    const trainRow = document.createElement('div');
    trainRow.style.position = 'relative';
    trainRow.style.zIndex = '5';
    trainRow.style.display = 'flex';
    trainRow.style.alignItems = 'flex-end';
    trainRow.style.gap = '0px';
    trainRow.style.willChange = 'transform';

    // Локомотив (перший склад ліворуч) підігнаний впритул до зчіпки та рівень коліс точно на рейках
    const locoBtn = document.createElement('button');
    locoBtn.style.position = 'relative';
    locoBtn.style.width = '204px';
    locoBtn.style.height = '204px';
    locoBtn.style.marginRight = '-34px';
    locoBtn.style.marginBottom = '-20px';
    locoBtn.style.zIndex = '3';
    locoBtn.style.willChange = 'transform';
    locoBtn.innerHTML = `
      <img src="assets/svg/img_train.svg" width="204" height="204" alt="" style="display:block;" />
      <div id="loco-syl-badge" style="
        position:absolute;left:46px;top:76px;min-width:96px;height:58px;padding:0 14px;
        border-radius:18px;background:linear-gradient(180deg,#FEF08A,#FACC15);border:3px solid #FFFFFF;
        box-shadow:0 5px 0 #CA8A04;display:flex;align-items:center;justify-content:center;
        font-size:38px;color:#451A03;">РИ</div>
    `;
    trainRow.appendChild(locoBtn);
    this.locoBtnEl = locoBtn;
    this.locoSylEl = locoBtn.querySelector('#loco-syl-badge') as HTMLElement;

    // Компактна металева зчіпка прямо між кормою локомотива і гаком вагончика
    const coupler = document.createElement('div');
    coupler.style.width = '18px';
    coupler.style.height = '12px';
    coupler.style.marginBottom = '46px';
    coupler.style.zIndex = '2';
    coupler.style.borderRadius = '6px';
    coupler.style.background = '#475569';
    coupler.style.border = '2px solid #94A3B8';
    trainRow.appendChild(coupler);

    // Слот для другого вагончика («?») впритул до зчіпки (240×160px)
    const dropSlot = document.createElement('div');
    dropSlot.style.position = 'relative';
    dropSlot.style.width = '240px';
    dropSlot.style.height = '160px';
    dropSlot.style.marginLeft = '-6px';
    dropSlot.style.zIndex = '3';
    dropSlot.style.borderRadius = '28px';
    dropSlot.style.border = '4px dashed #38BDF8';
    dropSlot.style.background = 'rgba(240, 249, 255, 0.84)';
    dropSlot.style.display = 'flex';
    dropSlot.style.alignItems = 'center';
    dropSlot.style.justifyContent = 'center';
    dropSlot.style.fontSize = '52px';
    dropSlot.style.color = '#0284C7';
    dropSlot.textContent = '?';
    trainRow.appendChild(dropSlot);

    trackStage.appendChild(trainRow);
    content.appendChild(trackStage);
    this.trainRowEl = trainRow;
    this.dropSlotEl = dropSlot;

    // 3. Нижнє депо на 3 вагончики АБО святкові кнопки після зчеплення
    const bottomArea = document.createElement('div');
    bottomArea.style.minHeight = '164px';
    bottomArea.style.display = 'flex';
    bottomArea.style.alignItems = 'center';
    bottomArea.style.justifyContent = 'center';

    const depotRow = document.createElement('div');
    depotRow.style.display = 'flex';
    depotRow.style.alignItems = 'center';
    depotRow.style.justifyContent = 'center';
    depotRow.style.gap = '28px';
    bottomArea.appendChild(depotRow);
    this.depotRowEl = depotRow;

    const actionRow = document.createElement('div');
    actionRow.style.display = 'none';
    actionRow.style.gap = '18px';
    actionRow.innerHTML = `
      <button id="btn-train-replay" class="btn-secondary-replay">🔄 Ще раз</button>
      <button id="btn-train-next" class="btn-primary-next">Далі! 🚀</button>
    `;
    bottomArea.appendChild(actionRow);
    this.actionRowEl = actionRow;

    content.appendChild(bottomArea);

    // Помічник Цуценя Тося в лівому нижньому куточку
    const mascotDock = document.createElement('div');
    mascotDock.className = 'mascot-helper-dock';
    const mascotBtn = document.createElement('button');
    mascotBtn.className = 'mascot-canvas-btn';
    mascotBtn.setAttribute('aria-label', 'Підказка від Тосі');
    mascotDock.appendChild(mascotBtn);
    root.appendChild(mascotDock);

    this.mascot = new PuppyMascotCanvas(108);
    this.mascot.mount(mascotBtn);

    container.appendChild(root);

    // Обробники кнопок
    const homeBtn = hud.querySelector('#btn-home') as HTMLButtonElement;
    const listenBtn = hud.querySelector('#btn-listen') as HTMLButtonElement;
    const replayBtn = actionRow.querySelector('#btn-train-replay') as HTMLButtonElement;
    const nextBtn = actionRow.querySelector('#btn-train-next') as HTMLButtonElement;

    JuicySpring.attachToAll([homeBtn, listenBtn, locoBtn, replayBtn, nextBtn, mascotBtn], true);
    JuicySpring.attachSubtle(charCard, true);

    homeBtn.addEventListener('click', () => this.ctx.navigate(ScreenId.VALLEY));
    listenBtn.addEventListener('click', () => this.playRoundPrompt());
    mascotBtn.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(mascotBtn);
      this.playRoundPrompt();
    });
    charCard.addEventListener('click', () => {
      this.ctx.soundManager.playVoice(this.currentTask().wordAudioId);
      JuicySpring.bounceJoyfully(charCard);
    });
    locoBtn.addEventListener('click', () => {
      this.ctx.soundManager.playVoice(this.currentTask().firstSyllableAudioId);
      this.emitChimneySteam();
    });

    replayBtn.addEventListener('click', () => {
      // Повторюємо цю ж саму вправу зі зчепленням вагончика спочатку!
      this.startRound();
    });
    nextBtn.addEventListener('click', () => {
      this.currentIndex = (this.currentIndex + 1) % this.tasks.length;
      this.startRound();
    });

    this.bindGlobalPointerMoveUp();

    this.unsubscribeLoop = proMotionLoop.subscribe((dt) => {
      this.tick120Hz(dt);
      return true;
    });

    this.initRafId = requestAnimationFrame(() => {
      this.initRafId = null;
      if (this.isDestroyed) return;
      this.startRound();
    });
  }

  private currentTask(): SyllableTrainTask {
    return this.tasks[this.currentIndex % this.tasks.length];
  }

  private renderWagonMarkup(syllable: string): string {
    return `
      <img src="assets/svg/ic_train_wagon.svg" width="240" height="160" alt="" style="display:block;" />
      <div class="wagon-syl-pill" style="
        position:absolute;left:50%;top:44%;transform:translate(-50%,-50%);
        min-width:104px;height:66px;padding:0 18px;border-radius:20px;
        background:#FFFFFF;border:3px solid #BAE6FD;box-shadow:0 4px 0 rgba(12,74,110,0.14);
        display:flex;align-items:center;justify-content:center;font-size:42px;color:#0C4A6E;">${syllable}</div>
    `;
  }

  private startRound(): void {
    const task = this.currentTask();
    this.roundSolved = false;
    this.solvedFirstTry = true;
    this.wrongTries = 0;
    this.idleSec = 0;
    this.hintShown = false;
    this.chugAnimSec = 0;
    this.dragState = null;

    if (this.trainRowEl) {
      this.trainRowEl.style.transform = 'translate3d(0, 0, 0)';
    }
    if (this.charImgEl && this.charBadgeEl) {
      const imgEl = this.charImgEl;
      imgEl.classList.add('silhouette-mystery');
      const resolvedImg = FamilyPhotoStore.getInstance().resolveImageSrc(task.imageSvg);
      imgEl.classList.toggle('family-photo-round', FamilyPhotoStore.isCustomPhotoUrl(resolvedImg));
      const prevSrc = imgEl.dataset ? imgEl.dataset.loadedSrc : '';
      if (prevSrc !== resolvedImg) {
        imgEl.style.visibility = 'hidden';
        imgEl.onload = () => {
          imgEl.style.visibility = 'visible';
        };
        imgEl.onerror = () => {
          if (imgEl.dataset) imgEl.dataset.loadedSrc = '';
          imgEl.style.visibility = 'visible';
        };
        if (imgEl.dataset) imgEl.dataset.loadedSrc = resolvedImg;
        imgEl.src = resolvedImg;
        if (imgEl.complete && imgEl.naturalWidth > 0) {
          imgEl.style.visibility = 'visible';
        }
      } else {
        imgEl.style.visibility = 'visible';
      }
      this.charBadgeEl.textContent = '? ? ?';
      this.charBadgeEl.classList.remove('revealed');
    }
    if (this.locoSylEl) {
      this.locoSylEl.textContent = task.firstSyllable;
    }
    if (this.dropSlotEl) {
      this.dropSlotEl.style.border = '4px dashed #38BDF8';
      this.dropSlotEl.style.background = 'rgba(240, 249, 255, 0.84)';
      this.dropSlotEl.innerHTML = '?';
    }
    if (this.depotRowEl && this.actionRowEl) {
      this.actionRowEl.style.display = 'none';
      this.depotRowEl.style.display = 'flex';
      this.depotRowEl.innerHTML = '';
      this.wagons = [];

      const shuffled = shuffleArray(task.wagonOptions);
      for (const opt of shuffled) {
        const wEl = document.createElement('div');
        wEl.style.position = 'relative';
        wEl.style.width = '240px';
        wEl.style.height = '160px';
        wEl.style.cursor = 'grab';
        wEl.style.touchAction = 'none';
        wEl.style.willChange = 'transform';
        wEl.innerHTML = this.renderWagonMarkup(opt.syllable);

        const dw: DraggableWagon = { el: wEl, option: opt };
        wEl.addEventListener('pointerdown', (e: PointerEvent) => this.onWagonPointerDown(dw, e));
        this.depotRowEl.appendChild(wEl);
        this.wagons.push(dw);
      }
    }

    this.emitChimneySteam();
    this.playRoundPrompt();
  }

  private playRoundPrompt(): void {
    const task = this.currentTask();
    this.mascot?.listen(2200);
    this.ctx.soundManager.playSequence([
      SoundManager.step('prompt_train', 140),
      SoundManager.step(task.wordAudioId, 160),
      SoundManager.step(task.firstSyllableAudioId, 0),
    ]);
  }

  private emitChimneySteam(): void {
    if (!this.locoBtnEl || !this.landscape || !this.rootEl) return;
    const rootRect = this.rootEl.getBoundingClientRect();
    const locoRect = this.locoBtnEl.getBoundingClientRect();
    this.landscape.emitSteamPuff(
      locoRect.left - rootRect.left + locoRect.width * 0.76,
      locoRect.top - rootRect.top + 16
    );
  }

  private onWagonPointerDown(wagon: DraggableWagon, e: PointerEvent): void {
    if (this.roundSolved || this.dragState !== null) return;
    this.idleSec = 0;
    e.preventDefault();

    this.ctx.soundManager.playVoice(wagon.option.audioId);
    wagon.el.style.zIndex = '50';
    wagon.el.style.transition = 'none';

    this.dragState = {
      wagon,
      pointerId: e.pointerId,
      startClientX: e.clientX,
      startClientY: e.clientY,
      lastClientX: e.clientX,
      lastMoveMs: performance.now(),
      dx: 0,
      dy: 0,
      tiltDeg: 0,
      movedEnough: false,
    };
    wagon.el.style.transform = 'translate3d(0px, -8px, 0) scale(1.08)';
  }

  private bindGlobalPointerMoveUp(): void {
    const onMove = (e: PointerEvent): void => {
      if (!this.dragState || e.pointerId !== this.dragState.pointerId || this.roundSolved) return;
      this.idleSec = 0;

      const now = performance.now();
      const dtMs = Math.max(4, now - this.dragState.lastMoveMs);
      const vx = (e.clientX - this.dragState.lastClientX) / dtMs;
      const targetTilt = Math.max(-7, Math.min(7, vx * 7.5));
      this.dragState.tiltDeg = this.dragState.tiltDeg * 0.65 + targetTilt * 0.35;

      this.dragState.lastClientX = e.clientX;
      this.dragState.lastMoveMs = now;
      this.dragState.dx = e.clientX - this.dragState.startClientX;
      this.dragState.dy = e.clientY - this.dragState.startClientY;

      if (Math.hypot(this.dragState.dx, this.dragState.dy) > 10) {
        this.dragState.movedEnough = true;
      }

      const { wagon, dx, dy, tiltDeg } = this.dragState;
      wagon.el.style.transform = `translate3d(${dx.toFixed(1)}px, ${dy.toFixed(1)}px, 0) rotate(${tiltDeg.toFixed(2)}deg) scale(1.10)`;

      // v3.0 Magnetic Coupler: якщо правильний вагончик піднесли ближче ніж на 56pt — магнітно причіплюємо одразу!
      if (this.isNearDropSlot(wagon.el, 56) && wagon.option.isCorrect) {
        this.dragState = null;
        this.completeCoupling(wagon);
      }
    };

    const onUp = (e: PointerEvent): void => {
      if (!this.dragState || e.pointerId !== this.dragState.pointerId) return;
      const state = this.dragState;
      this.dragState = null;

      if (this.roundSolved) return;

      const nearSlot = this.isNearDropSlot(state.wagon.el, 96);
      // Якщо тапнули без перетягування АБО відпустили біля слота — перевіряємо вагончик!
      if (!state.movedEnough || nearSlot) {
        if (state.wagon.option.isCorrect) {
          this.completeCoupling(state.wagon);
          return;
        }
        this.handleWrongWagon(state.wagon);
      } else {
        this.springWagonBack(state.wagon);
      }
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    window.addEventListener('pointercancel', onUp);

    // Зберігаємо зняття слухачів у destroy через обгортку rootEl
    const prevDestroy = this.destroy.bind(this);
    this.destroy = (): void => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      window.removeEventListener('pointercancel', onUp);
      prevDestroy();
    };
  }

  private isNearDropSlot(wagonEl: HTMLElement, thresholdPt: number): boolean {
    if (!this.dropSlotEl) return false;
    const wRect = wagonEl.getBoundingClientRect();
    const sRect = this.dropSlotEl.getBoundingClientRect();
    const dist = Math.hypot(
      wRect.left + wRect.width * 0.5 - (sRect.left + sRect.width * 0.5),
      wRect.top + wRect.height * 0.5 - (sRect.top + sRect.height * 0.5)
    );
    return dist <= thresholdPt;
  }

  private springWagonBack(wagon: DraggableWagon): void {
    wagon.el.style.zIndex = '1';
    wagon.el.style.transition = 'transform 0.28s cubic-bezier(0.34, 1.56, 0.64, 1)';
    wagon.el.style.transform = 'translate3d(0, 0, 0) rotate(0deg) scale(1)';
  }

  private handleWrongWagon(wagon: DraggableWagon): void {
    const task = this.currentTask();
    this.solvedFirstTry = false;
    this.wrongTries += 1;
    this.ctx.soundManager.playEffect('snd_wrong');
    this.mascot?.encourage(1600);
    this.springWagonBack(wagon);

    if (this.wrongTries >= 2) {
      this.activateSmartHint();
    }

    this.ctx.soundManager.playSequence([
      SoundManager.pauseStep(180),
      SoundManager.step(wagon.option.audioId, 150),
      SoundManager.step('prompt_hint', 120),
      SoundManager.step(task.wordAudioId, 0),
    ]);
  }

  private activateSmartHint(): void {
    if (this.hintShown) return;
    this.hintShown = true;
    this.mascot?.pointHint(2600);
    for (const w of this.wagons) {
      if (w.option.isCorrect) {
        const pill = w.el.querySelector('.wagon-syl-pill') as HTMLElement | null;
        if (pill) {
          pill.style.borderColor = '#FACC15';
          pill.style.boxShadow = '0 0 0 6px rgba(250, 204, 21, 0.65), 0 6px 16px rgba(202, 138, 4, 0.45)';
        }
        JuicySpring.bounceJoyfully(w.el);
      }
    }
  }

  private completeCoupling(wagon: DraggableWagon): void {
    const task = this.currentTask();
    this.roundSolved = true;
    this.chugAnimSec = 2.4;

    this.ctx.soundManager.playEffect('snd_snap');
    this.landscape?.boostChug(2.5);
    this.mascot?.celebrate(3000);

    // Встановлюємо вагончик у слот потяга + золоті іскорки зчеплення!
    if (this.dropSlotEl && this.rootEl) {
      this.dropSlotEl.style.border = 'none';
      this.dropSlotEl.style.background = 'transparent';
      this.dropSlotEl.innerHTML = this.renderWagonMarkup(wagon.option.syllable);
      JuicySpring.bounceJoyfully(this.dropSlotEl);

      const sRect = this.dropSlotEl.getBoundingClientRect();
      const rRect = this.rootEl.getBoundingClientRect();
      this.landscape?.triggerCouplerSparks(sRect.left - rRect.left + 6, sRect.top - rRect.top + sRect.height * 0.65);
      this.ctx.confetti.burstAt(
        sRect.left + sRect.width * 0.5,
        sRect.top + sRect.height * 0.5,
        ParticleTheme.RAINBOW_STARS,
        58
      );
    }

    // Розкриваємо загадковий силует персонажа у повному кольорі!
    if (this.charImgEl && this.charBadgeEl && this.charCardEl) {
      this.charImgEl.classList.remove('silhouette-mystery');
      this.charBadgeEl.textContent = `${task.firstSyllable}-${task.secondSyllable} • ${task.fullWord}`;
      this.charBadgeEl.classList.add('revealed');
      JuicySpring.bounceJoyfully(this.charCardEl);
    }

    if (this.depotRowEl && this.actionRowEl) {
      this.depotRowEl.style.display = 'none';
      this.actionRowEl.style.display = 'flex';
    }

    this.ctx.progressManager.unlockWordSticker(task.fullWord);
    this.ctx.progressManager.recordAttemptResult(task.fullWord, this.solvedFirstTry);
    const totalStars = this.ctx.progressManager.addStar();
    if (this.starsValEl) {
      this.starsValEl.textContent = String(totalStars);
    }

    this.playWinSequence(this.ctx.progressManager.isBubblePartyMilestone(totalStars));
  }

  private playWinSequence(launchBubblePartyAfter: boolean): void {
    const task = this.currentTask();
    this.ctx.soundManager.playSequence(
      [
        SoundManager.pauseStep(320),
        SoundManager.step(task.firstSyllableAudioId, 140),
        SoundManager.step(task.secondSyllableAudioId, 190),
        SoundManager.step(task.wordAudioId, 180),
        SoundManager.step('snd_success', 120),
        SoundManager.step(this.ctx.soundManager.pickRandomPraiseId(), 0),
      ],
      () => {
        if (launchBubblePartyAfter) {
          this.ctx.bubbleParty.startParty();
        }
      }
    );
  }

  private tick120Hz(dt: number): void {
    // Плавний ритм «чух-чух» та кольорові хмарки пари під час радості потяга
    if (this.chugAnimSec > 0) {
      this.chugAnimSec = Math.max(0, this.chugAnimSec - dt);
      this.steamTimerSec += dt;
      if (this.steamTimerSec >= 0.22) {
        this.steamTimerSec = 0;
        this.emitChimneySteam();
      }
      if (this.trainRowEl) {
        const bounceY = -Math.abs(Math.sin(this.chugAnimSec * 16)) * 6;
        const shiftX = Math.sin(this.chugAnimSec * 5) * 10;
        this.trainRowEl.style.transform = `translate3d(${shiftX.toFixed(1)}px, ${bounceY.toFixed(1)}px, 0)`;
      }
    }
  }

  destroy(): void {
    this.isDestroyed = true;
    if (this.initRafId !== null) {
      cancelAnimationFrame(this.initRafId);
      this.initRafId = null;
    }
    if (this.unsubscribeLoop) {
      this.unsubscribeLoop();
      this.unsubscribeLoop = null;
    }
    this.mascot?.destroy();
    this.mascot = null;
    this.landscape?.destroy();
    this.landscape = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
