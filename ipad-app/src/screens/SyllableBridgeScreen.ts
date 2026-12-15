/**
 * Міні-гра «Місток складів» v3.0 для iPad Pro 10.5" (1112×834 pt, 120Hz ProMotion):
 * - Відкритий ретро-пікап Тосі везе синій кубик приголосної через райдужний місток до голосної
 * - Поки палець дитини веде пікап — безшовно тягнеться чистий звук приголосної (`snd_m_loop` тощо)
 * - На фініші звуки зливаються у склад («М» + «А» = «МА!») та відкривають яскраве слово-приклад («МАК!»)
 * - Підтримує 2 режими: «1 • Місток» (прямий шлях) та «2 • Острови» (розвилка з вибором потрібної голосної)
 */

import { SoundManager } from '../audio/SoundManager';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { LevelRepository, SyllableTask } from '../data/LevelRepository';
import { JuicySpring, proMotionLoop } from '../engine/JuicySpring';
import { BridgeRiverCanvas } from '../views/BridgeRiverCanvas';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { HOME_ICON_SVG } from '../views/HudIcons';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

export class SyllableBridgeScreen implements AppScreen {
  private readonly ctx: AppContext;
  private readonly tasks: SyllableTask[];
  private currentIndex: number = 0;
  private twoIslandsMode: boolean = false;
  private targetBranch: number = 0; // 0 = верхній (або єдиний), 1 = нижній острів

  private rootEl: HTMLDivElement | null = null;
  private riverCanvas: BridgeRiverCanvas | null = null;
  private mascot: PuppyMascotCanvas | null = null;

  private pickupEl: HTMLDivElement | null = null;
  private cargoTileEl: HTMLDivElement | null = null;
  private speechBubbleEl: HTMLDivElement | null = null;
  private wheelLeftEl: HTMLImageElement | null = null;
  private wheelRightEl: HTMLImageElement | null = null;
  private unloadedConsonantEl: HTMLButtonElement | null = null;
  private vowelTileTopEl: HTMLButtonElement | null = null;
  private vowelTileBottomEl: HTMLButtonElement | null = null;
  private winCardEl: HTMLDivElement | null = null;
  private starsValEl: HTMLElement | null = null;

  private progress: number = 0;
  private activeBranch: number = 0;
  private wheelDeg: number = 0;
  private lastTruckX: number = 0;
  private exhaustDistAccum: number = 0;
  private lastLitPlankIdx: number = -1;

  private activePointerId: number | null = null;
  private roundCompleted: boolean = false;
  private solvedFirstTry: boolean = true;
  private glideTarget: number | null = null;
  private idleSec: number = 0;
  private hintShownThisRound: boolean = false;

  private unsubscribeLoop: (() => void) | null = null;
  private resizeHandler: (() => void) | null = null;
  private initRafId: number | null = null;
  private isDestroyed: boolean = false;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
    this.tasks = LevelRepository.getSyllableTasks();
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    this.rootEl = root;

    this.riverCanvas = new BridgeRiverCanvas();
    this.riverCanvas.mount(root);

    // Верхній HUD
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" class="btn-circle" aria-label="До Долини Пригод">
          ${HOME_ICON_SVG}
        </button>
        <div class="mode-pills-bar">
          <button id="pill-mode-1" class="mode-pill active">1 • Місток</button>
          <button id="pill-mode-2" class="mode-pill">2 • Острови</button>
        </div>
      </div>
      <div class="hud-group">
        <button id="btn-listen" class="hud-pill listen-pill">🔊 Послухай</button>
        <div class="hud-pill stars-pill">⭐ <span id="bridge-stars">${this.ctx.progressManager.getStars()}</span></div>
      </div>
    `;
    root.appendChild(hud);
    this.starsValEl = hud.querySelector('#bridge-stars') as HTMLElement;

    // Ігровий шар із пікапом та плитками голосних на островах
    const playLayer = document.createElement('div');
    playLayer.style.position = 'absolute';
    playLayer.style.inset = '0';
    playLayer.style.zIndex = '15';
    playLayer.style.pointerEvents = 'auto';
    root.appendChild(playLayer);

    // Плитки голосних на островах + розвантажена приголосна поруч із голосною («[М] [А]»)
    const unloadedCons = document.createElement('button');
    unloadedCons.id = 'island-unloaded-consonant';
    unloadedCons.className = 'bukvar-tile consonant';
    unloadedCons.style.position = 'absolute';
    unloadedCons.style.width = '92px';
    unloadedCons.style.height = '92px';
    unloadedCons.style.fontSize = '46px';
    unloadedCons.style.zIndex = '24';
    unloadedCons.style.display = 'none';
    unloadedCons.addEventListener('click', () => {
      const ph = LevelRepository.getPhonemeAudioId(this.currentTask().consonant);
      if (ph) this.ctx.soundManager.playVoice(ph);
      JuicySpring.bounceJoyfully(unloadedCons);
    });
    playLayer.appendChild(unloadedCons);
    this.unloadedConsonantEl = unloadedCons;

    const vTop = document.createElement('button');
    vTop.className = 'bukvar-tile vowel';
    vTop.style.position = 'absolute';
    vTop.style.width = '92px';
    vTop.style.height = '92px';
    vTop.style.fontSize = '46px';
    vTop.style.zIndex = '24';
    playLayer.appendChild(vTop);
    this.vowelTileTopEl = vTop;

    const vBottom = document.createElement('button');
    vBottom.className = 'bukvar-tile vowel';
    vBottom.style.position = 'absolute';
    vBottom.style.width = '92px';
    vBottom.style.height = '92px';
    vBottom.style.fontSize = '46px';
    vBottom.style.zIndex = '24';
    vBottom.style.display = 'none';
    playLayer.appendChild(vBottom);
    this.vowelTileBottomEl = vBottom;

    // Відкритий ретро-пікап Цуценяти Тосі з обертовими колесами та кубиком приголосної (розширено під кубик 96×96px 48px)
    const pickup = document.createElement('div');
    pickup.style.position = 'absolute';
    pickup.style.width = '210px';
    pickup.style.height = '140px';
    pickup.style.zIndex = '22';
    pickup.style.cursor = 'grab';
    pickup.style.touchAction = 'none';
    pickup.style.willChange = 'transform';
    pickup.innerHTML = `
      <div id="pickup-speech" style="
        position:absolute;left:24px;top:-44px;padding:6px 16px;border-radius:18px;
        background:#FFFFFF;border:3px solid #38BDF8;color:#0C4A6E;font-size:21px;
        box-shadow:0 6px 14px rgba(12,74,110,0.16);opacity:0;transition:opacity 0.16s ease;
        pointer-events:none;white-space:nowrap;">М-м-м…</div>
      <div id="pickup-cargo" class="bukvar-tile consonant" style="
        position:absolute;left:10px;top:0px;width:96px;height:96px;font-size:48px;border-radius:24px;
        pointer-events:none;">М</div>
      <img src="assets/svg/ic_puppy_pickup.svg" width="210" height="126" alt="" style="position:absolute;left:0;bottom:8px;" />
      <img id="wheel-rear" src="assets/svg/ic_car_wheel.svg" width="44" height="44" alt="" style="position:absolute;left:28px;bottom:0;will-change:transform;" />
      <img id="wheel-front" src="assets/svg/ic_car_wheel.svg" width="44" height="44" alt="" style="position:absolute;left:140px;bottom:0;will-change:transform;" />
    `;
    playLayer.appendChild(pickup);
    this.pickupEl = pickup;
    this.cargoTileEl = pickup.querySelector('#pickup-cargo') as HTMLDivElement;
    this.speechBubbleEl = pickup.querySelector('#pickup-speech') as HTMLDivElement;
    this.wheelLeftEl = pickup.querySelector('#wheel-rear') as HTMLImageElement;
    this.wheelRightEl = pickup.querySelector('#wheel-front') as HTMLImageElement;

    // Святкова картка перемоги після злиття складу (адаптивна ширина в responsive.css)
    const winCard = document.createElement('div');
    winCard.className = 'character-showcase-card bridge-win-card';
    winCard.style.display = 'none';
    winCard.innerHTML = `
      <div id="win-syllable-big" class="bridge-win-syllable">МА</div>
      <div id="win-formula" class="bridge-win-formula">«М» + «А» = МА</div>
      <div class="bridge-win-example">
        <img id="win-word-img" src="assets/svg/img_poppy.svg" width="84" height="84" alt="" />
        <div style="text-align:left;">
          <div style="font-size:16px;color:#0284C7;font-weight:700;">як у слові</div>
          <div id="win-word-title" class="bridge-win-word">МАК</div>
        </div>
      </div>
      <div class="game-action-row" style="margin-top:8px;">
        <button id="btn-win-replay" class="btn-secondary-replay">🔄 Ще раз</button>
        <button id="btn-win-next" class="btn-primary-next">Далі! 🚀</button>
      </div>
    `;
    root.appendChild(winCard);
    this.winCardEl = winCard;

    // Живий помічник Цуценя Тося у лівому нижньому куточку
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

    // Прив'язуємо кнопки та жести
    const homeBtn = hud.querySelector('#btn-home') as HTMLButtonElement;
    const pill1 = hud.querySelector('#pill-mode-1') as HTMLButtonElement;
    const pill2 = hud.querySelector('#pill-mode-2') as HTMLButtonElement;
    const listenBtn = hud.querySelector('#btn-listen') as HTMLButtonElement;
    const replayBtn = winCard.querySelector('#btn-win-replay') as HTMLButtonElement;
    const nextBtn = winCard.querySelector('#btn-win-next') as HTMLButtonElement;

    JuicySpring.attachToAll([homeBtn, pill1, pill2, listenBtn, replayBtn, nextBtn, mascotBtn], true);
    JuicySpring.attach(unloadedCons, false);
    JuicySpring.attach(vTop, false);
    JuicySpring.attach(vBottom, false);

    homeBtn.addEventListener('click', () => this.ctx.navigate(ScreenId.VALLEY));
    pill1.addEventListener('click', () => {
      if (!this.twoIslandsMode) return;
      this.twoIslandsMode = false;
      pill1.classList.add('active');
      pill2.classList.remove('active');
      this.startRound();
    });
    pill2.addEventListener('click', () => {
      if (this.twoIslandsMode) return;
      this.twoIslandsMode = true;
      pill2.classList.add('active');
      pill1.classList.remove('active');
      this.startRound();
    });

    listenBtn.addEventListener('click', () => this.playRoundPrompt());
    mascotBtn.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(mascotBtn);
      this.playRoundPrompt();
    });

    vTop.addEventListener('click', () => {
      const task = this.currentTask();
      const aud = !this.twoIslandsMode || this.targetBranch === 0 ? task.soundVowelId : task.distractorAudioId;
      this.ctx.soundManager.playVoice(aud);
      JuicySpring.bounceJoyfully(vTop);
    });

    vBottom.addEventListener('click', () => {
      const task = this.currentTask();
      const aud = this.targetBranch === 1 ? task.soundVowelId : task.distractorAudioId;
      this.ctx.soundManager.playVoice(aud);
      JuicySpring.bounceJoyfully(vBottom);
    });

    replayBtn.addEventListener('click', () => {
      // Повторюємо цю ж саму вправу спочатку, щоб дитина могла провезти літеру ще раз!
      this.startRound();
    });
    nextBtn.addEventListener('click', () => {
      this.currentIndex = (this.currentIndex + 1) % this.tasks.length;
      this.startRound();
    });

    this.bindPointerDragAndCritters(playLayer);

    this.resizeHandler = () => this.layoutSceneElements();
    window.addEventListener('resize', this.resizeHandler);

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

  private currentTask(): SyllableTask {
    return this.tasks[this.currentIndex % this.tasks.length];
  }

  private startRound(): void {
    if (this.initRafId !== null) {
      cancelAnimationFrame(this.initRafId);
      this.initRafId = null;
    }
    this.ctx.soundManager.stopLoop();
    const task = this.currentTask();
    this.roundCompleted = false;
    this.solvedFirstTry = true;
    this.activePointerId = null;
    this.glideTarget = null;
    this.progress = 0;
    this.activeBranch = 0;
    this.lastLitPlankIdx = -1;
    this.exhaustDistAccum = 0;
    this.idleSec = 0;
    this.hintShownThisRound = false;

    this.targetBranch = this.twoIslandsMode ? (Math.random() < 0.5 ? 0 : 1) : 0;
    this.riverCanvas?.setMode(this.twoIslandsMode, this.targetBranch);
    this.riverCanvas?.resetRound(this.targetBranch);

    if (this.winCardEl) {
      this.winCardEl.style.display = 'none';
    }
    if (this.pickupEl) {
      this.pickupEl.style.opacity = '1';
      this.pickupEl.style.pointerEvents = 'auto';
    }
    if (this.cargoTileEl) {
      this.cargoTileEl.textContent = task.consonant;
      this.cargoTileEl.style.display = 'inline-flex';
    }
    if (this.unloadedConsonantEl) {
      this.unloadedConsonantEl.textContent = task.consonant;
      this.unloadedConsonantEl.style.display = 'none';
    }
    if (this.speechBubbleEl) {
      const lower = task.consonant.toLocaleLowerCase('uk-UA');
      this.speechBubbleEl.textContent = `${task.consonant}-${lower}-${lower}…`;
      this.speechBubbleEl.style.opacity = '0';
    }

    if (this.vowelTileTopEl && this.vowelTileBottomEl) {
      this.vowelTileTopEl.style.opacity = '1';
      this.vowelTileBottomEl.style.opacity = '1';
      if (!this.twoIslandsMode) {
        this.vowelTileTopEl.textContent = task.vowel;
        this.vowelTileBottomEl.style.display = 'none';
      } else {
        this.vowelTileBottomEl.style.display = 'inline-flex';
        this.vowelTileTopEl.textContent = this.targetBranch === 0 ? task.vowel : task.distractorVowel;
        this.vowelTileBottomEl.textContent = this.targetBranch === 1 ? task.vowel : task.distractorVowel;
      }
    }

    this.layoutSceneElements();
    this.playRoundPrompt();
  }

  private playRoundPrompt(): void {
    const task = this.currentTask();
    this.mascot?.listen(2200);
    if (this.twoIslandsMode) {
      this.ctx.soundManager.playSequence([
        SoundManager.step('prompt_bridge', 140),
        SoundManager.step(task.soundResultId, 0),
      ]);
    } else {
      const phonemeAud = LevelRepository.getPhonemeAudioId(task.consonant);
      const steps = [SoundManager.step('prompt_bridge', 130)];
      if (phonemeAud) steps.push(SoundManager.step(phonemeAud, 110));
      steps.push(SoundManager.step(task.soundVowelId, 110));
      steps.push(SoundManager.step(task.soundResultId, 0));
      this.ctx.soundManager.playSequence(steps);
    }
  }

  private bindPointerDragAndCritters(playLayer: HTMLElement): void {
    playLayer.addEventListener('pointerdown', (e: PointerEvent) => {
      if (this.roundCompleted || this.activePointerId !== null) return;
      this.idleSec = 0;

      const stageRect = playLayer.getBoundingClientRect();
      const px = e.clientX - stageRect.left;
      const py = e.clientY - stageRect.top;

      // Перевіряємо, чи палець торкнувся пікапа (з великим дитячим запасом 44pt навколо кузова)
      if (this.pickupEl) {
        const truckRect = this.pickupEl.getBoundingClientRect();
        const cx = truckRect.left - stageRect.left + truckRect.width * 0.5;
        const cy = truckRect.top - stageRect.top + truckRect.height * 0.5;
        if (Math.abs(px - cx) <= 118 && Math.abs(py - cy) <= 92) {
          this.activePointerId = e.pointerId;
          this.glideTarget = null;
          try { playLayer.setPointerCapture(e.pointerId); } catch { /* Safari може відхилити capture */ }

          const task = this.currentTask();
          this.ctx.soundManager.cancelPendingSequences();
          this.ctx.soundManager.playLoop(task.soundConsonantLoopId);
          this.mascot?.listen(4000);
          if (this.speechBubbleEl) {
            this.speechBubbleEl.style.opacity = '1';
          }
          return;
        }
      }

      // Інакше перевіряємо інтерактивних жабок / качечок / воду Річки Складів!
      const hit = this.riverCanvas?.handleSceneTap(px, py);
      if (hit === 'frog') {
        this.ctx.soundManager.playEffectPitched('snd_pop', 1.42, 0.72);
        this.ctx.confetti.burstAt(e.clientX, e.clientY, ParticleTheme.WATER_SPLASH, 22);
        this.mascot?.celebrate(1200);
      } else if (hit === 'duck') {
        this.ctx.soundManager.playEffectPitched('snd_pop', 0.92, 0.72);
        this.ctx.confetti.burstAt(e.clientX, e.clientY, ParticleTheme.WATER_SPLASH, 22);
        this.mascot?.celebrate(1200);
      }
    });

    playLayer.addEventListener('pointermove', (e: PointerEvent) => {
      if (this.activePointerId === null || e.pointerId !== this.activePointerId || this.roundCompleted) return;
      this.idleSec = 0;

      const stageRect = playLayer.getBoundingClientRect();
      const px = e.clientX - stageRect.left;
      const py = e.clientY - stageRect.top;
      const dims = this.riverCanvas?.getDimensions() || { width: stageRect.width, height: stageRect.height };

      const startX = dims.width * 0.14;
      const endX = dims.width * 0.79;
      const rawProgress = (px - startX) / Math.max(1, endX - startX);
      // Дозволяємо рух уперед і невелике коригування назад
      const minAllowed = Math.max(0, this.progress - 0.25);
      const nextProgress = Math.max(minAllowed, Math.min(1, rawProgress));

      if (this.twoIslandsMode && nextProgress > 0.16) {
        this.activeBranch = py < dims.height * 0.55 ? 0 : 1;
      }

      this.updateTruckProgress(nextProgress);

      if (this.progress >= 0.88) {
        this.handleBridgeArrival();
      }
    });

    const endDrag = (e: PointerEvent): void => {
      if (this.activePointerId === null || e.pointerId !== this.activePointerId) return;
      this.activePointerId = null;
      this.ctx.soundManager.stopLoop();
      if (this.speechBubbleEl) {
        this.speechBubbleEl.style.opacity = '0';
      }

      if (!this.roundCompleted) {
        // Якщо дотягнули майже до самого берега (>= 0.80) — магнітно доїжджаємо!
        if (this.progress >= 0.80) {
          this.handleBridgeArrival();
        } else {
          this.mascot?.encourage(1400);
        }
      }
    };

    playLayer.addEventListener('pointerup', endDrag);
    playLayer.addEventListener('pointercancel', endDrag);
    playLayer.addEventListener('lostpointercapture', endDrag);
  }

  private updateTruckProgress(nextProgress: number): void {
    this.progress = nextProgress;
    this.riverCanvas?.setProgress(this.progress, this.activeBranch);

    const plankCount = this.twoIslandsMode ? 6 : 7;
    const currentPlank = this.riverCanvas ? this.riverCanvas.getActivePlankIndex(this.progress) : -1;
    if (currentPlank >= 0 && currentPlank > this.lastLitPlankIdx && currentPlank < plankCount) {
      this.lastLitPlankIdx = currentPlank;
      // Дерев'яний ксилофонний стукіт дощечки зі зростанням тону!
      this.ctx.soundManager.playEffectPitched('snd_pop', 0.74 + currentPlank * 0.075, 0.44);
    }

    this.layoutSceneElements();
  }

  private handleBridgeArrival(): void {
    const task = this.currentTask();
    this.activePointerId = null;
    this.ctx.soundManager.stopLoop();
    if (this.speechBubbleEl) {
      this.speechBubbleEl.style.opacity = '0';
    }

    // Якщо у режимі 2 островів приїхали на неправильний острів — лагідно пояснюємо!
    if (this.twoIslandsMode && this.activeBranch !== this.targetBranch) {
      this.solvedFirstTry = false;
      this.ctx.soundManager.playEffect('snd_wrong');
      this.mascot?.pointHint(2400);

      const wrongTile = this.activeBranch === 0 ? this.vowelTileTopEl : this.vowelTileBottomEl;
      if (wrongTile) {
        JuicySpring.bounceJoyfully(wrongTile);
      }

      this.ctx.soundManager.playSequence([
        SoundManager.pauseStep(220),
        SoundManager.step(task.distractorAudioId, 160),
        SoundManager.step('prompt_hint', 130),
        SoundManager.step(task.soundResultId, 0),
      ]);

      // Плавно відкочуємо пікап до розвилки (0.14), щоб дитина повернула на правильний острів
      this.glideTarget = 0.14;
      this.lastLitPlankIdx = 0;
      return;
    }

    // УСПІШНЕ ЗЛИТТЯ СКЛАДУ: вивантажуємо приголосну з кузова пікапа прямо поруч із голосною на острові ([М] [А])!
    this.roundCompleted = true;
    this.glideTarget = 1.0;
    if (this.cargoTileEl) {
      this.cargoTileEl.style.display = 'none';
    }
    if (this.unloadedConsonantEl) {
      this.unloadedConsonantEl.style.display = 'inline-flex';
    }
    this.layoutSceneElements();
    if (this.unloadedConsonantEl) {
      JuicySpring.bounceJoyfully(this.unloadedConsonantEl);
    }

    this.ctx.soundManager.playEffect('snd_snap');
    this.mascot?.celebrate(3200);

    const targetTile =
      !this.twoIslandsMode || this.targetBranch === 0 ? this.vowelTileTopEl : this.vowelTileBottomEl;
    if (targetTile) {
      JuicySpring.bounceJoyfully(targetTile);
      const rect = targetTile.getBoundingClientRect();
      this.ctx.confetti.burstAt(
        rect.left + rect.width * 0.5,
        rect.top + rect.height * 0.5,
        ParticleTheme.RAINBOW_STARS,
        65
      );
    }

    this.ctx.progressManager.recordAttemptResult(task.resultSyllable, this.solvedFirstTry);
    const totalStars = this.ctx.progressManager.addStar();
    if (this.starsValEl) {
      this.starsValEl.textContent = String(totalStars);
    }

    // Показуємо картку-відкриття складу та слова-прикладу
    if (this.winCardEl) {
      const sylEl = this.winCardEl.querySelector('#win-syllable-big') as HTMLElement;
      const formEl = this.winCardEl.querySelector('#win-formula') as HTMLElement;
      const imgEl = this.winCardEl.querySelector('#win-word-img') as HTMLImageElement;
      const wordEl = this.winCardEl.querySelector('#win-word-title') as HTMLElement;

      sylEl.textContent = `${task.resultSyllable}`;
      formEl.textContent = `«${task.consonant}» + «${task.vowel}» = ${task.resultSyllable}`;
      const resolvedImg = FamilyPhotoStore.getInstance().resolveImageSrc(task.exampleImageSvg);
      imgEl.classList.toggle('family-photo-round', FamilyPhotoStore.isCustomPhotoUrl(resolvedImg));
      const prevWinSrc = imgEl.dataset ? imgEl.dataset.loadedSrc : '';
      if (prevWinSrc !== resolvedImg) {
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
      wordEl.textContent = `${task.exampleWord}`;

      this.winCardEl.style.display = 'flex';
      this.winCardEl.style.transform = 'translate(-50%, -50%) scale(1)';
    }

    this.playWinAudioSequence(this.ctx.progressManager.isBubblePartyMilestone(totalStars));
  }

  private playWinAudioSequence(launchBubblePartyAfter: boolean): void {
    const task = this.currentTask();
    this.ctx.soundManager.playSequence(
      [
        SoundManager.pauseStep(260),
        SoundManager.step(task.soundResultId, 220),
        SoundManager.step(task.exampleWordAudioId, 180),
        SoundManager.step('snd_success', 120),
        SoundManager.step(this.ctx.soundManager.pickRandomPraiseId(), 0),
      ],
      () => {
        if (!this.isDestroyed && launchBubblePartyAfter) {
          this.ctx.bubbleParty.startParty();
        }
      }
    );
  }

  private tick120Hz(dt: number): void {
    // Плавне магнітне докочування пікапа після завершення або повернення до розвилки
    if (this.glideTarget !== null) {
      const diff = this.glideTarget - this.progress;
      if (Math.abs(diff) < 0.006) {
        this.progress = this.glideTarget;
        this.glideTarget = null;
      } else {
        this.progress += diff * Math.min(1, dt * 9.5);
      }
      this.riverCanvas?.setProgress(this.progress, this.activeBranch);
      this.layoutSceneElements();
    }

    // Дружня підказка після 5.2 сек бездіяльності на старті
    if (!this.roundCompleted && this.activePointerId === null && this.progress < 0.08) {
      this.idleSec += dt;
      if (this.idleSec >= 5.2 && !this.hintShownThisRound) {
        this.hintShownThisRound = true;
        this.mascot?.pointHint(2600);
        if (this.pickupEl) {
          JuicySpring.bounceJoyfully(this.pickupEl);
        }
      }
    }
  }

  private layoutSceneElements(): void {
    if (!this.riverCanvas || !this.pickupEl || !this.vowelTileTopEl || !this.vowelTileBottomEl) return;
    const { width: w, height: h } = this.riverCanvas.getDimensions();
    if (w <= 10 || h <= 10) return;

    const vw = window.innerWidth || w;
    const sceneScale = vw < 820 ? Math.max(0.56, Math.min(1, vw / 860)) : 1;
    const scaleCss = sceneScale < 1 ? `scale(${sceneScale.toFixed(3)})` : '';
    this.vowelTileTopEl.style.transform = scaleCss;
    this.vowelTileBottomEl.style.transform = scaleCss;
    if (this.unloadedConsonantEl) this.unloadedConsonantEl.style.transform = scaleCss;
    this.pickupEl.style.transform = scaleCss;

    // 1. Обчислюємо координати голосних та розвантаженої приголосної ([М] [А]) на острові
    let targetAnchor = this.riverCanvas.getVowelIslandAnchor(0, w, h);
    if (!this.twoIslandsMode) {
      this.vowelTileTopEl.style.left = `${(targetAnchor.x - 46).toFixed(1)}px`;
      this.vowelTileTopEl.style.top = `${(targetAnchor.y - 46).toFixed(1)}px`;
    } else {
      const topAnchor = this.riverCanvas.getVowelIslandAnchor(0, w, h);
      const botAnchor = this.riverCanvas.getVowelIslandAnchor(1, w, h);
      this.vowelTileTopEl.style.left = `${(topAnchor.x - 46).toFixed(1)}px`;
      this.vowelTileTopEl.style.top = `${(topAnchor.y - 46).toFixed(1)}px`;
      this.vowelTileBottomEl.style.left = `${(botAnchor.x - 46).toFixed(1)}px`;
      this.vowelTileBottomEl.style.top = `${(botAnchor.y - 46).toFixed(1)}px`;
      targetAnchor = this.targetBranch === 0 ? topAnchor : botAnchor;
    }

    if (this.unloadedConsonantEl) {
      this.unloadedConsonantEl.style.left = `${(targetAnchor.x - 46 - 98 * sceneScale).toFixed(1)}px`;
      this.unloadedConsonantEl.style.top = `${(targetAnchor.y - 46).toFixed(1)}px`;
    }

    // 2. Позиціонуємо пікап: під час їзди — на містку; після розвантаження — паркуємо нижче/вище плиток [М][А], щоб НЕ закривати літери!
    const pt = this.riverCanvas.getBridgePoint(this.progress, this.activeBranch, w, h);
    let truckX = pt.x - 105;
    let truckY = pt.y - 104;

    if (this.roundCompleted) {
      truckX = targetAnchor.x - 160;
      if (this.twoIslandsMode && this.targetBranch === 1) {
        truckY = targetAnchor.y - 188;
      } else {
        truckY = targetAnchor.y + 52;
      }
    }

    const dx = pt.x - this.lastTruckX;
    if (this.lastTruckX !== 0 && Math.abs(dx) > 0.05) {
      this.wheelDeg = (this.wheelDeg + dx * 1.85) % 360;
      this.exhaustDistAccum += Math.abs(dx);
      if (this.exhaustDistAccum >= 24 && dx > 0) {
        this.exhaustDistAccum = 0;
        this.riverCanvas.emitExhaustPuff(truckX + 10, truckY + 92);
      }
    }
    this.lastTruckX = pt.x;

    this.pickupEl.style.left = `${truckX.toFixed(1)}px`;
    this.pickupEl.style.top = `${truckY.toFixed(1)}px`;

    if (this.wheelLeftEl && this.wheelRightEl) {
      const rot = `rotate(${this.wheelDeg.toFixed(1)}deg)`;
      this.wheelLeftEl.style.transform = rot;
      this.wheelRightEl.style.transform = rot;
    }

    this.riverCanvas.setFusionAnchors(
      { x: truckX + 58, y: truckY + 48 },
      { x: targetAnchor.x, y: targetAnchor.y }
    );
  }

  destroy(): void {
    this.isDestroyed = true;
    if (this.initRafId !== null) {
      cancelAnimationFrame(this.initRafId);
      this.initRafId = null;
    }
    this.ctx.soundManager.stopLoop();
    if (this.unsubscribeLoop) {
      this.unsubscribeLoop();
      this.unsubscribeLoop = null;
    }
    if (this.resizeHandler) {
      window.removeEventListener('resize', this.resizeHandler);
      this.resizeHandler = null;
    }
    this.mascot?.destroy();
    this.mascot = null;
    this.riverCanvas?.destroy();
    this.riverCanvas = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
