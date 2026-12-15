/**
 * Міні-гра «Склади слово» v3.0 для iPad Pro 10.5" (1112×834 pt, 120Hz ProMotion):
 * - 4 раунди зростаючої складності (КІТ/МАК ➔ МАМА/ТАТО ➔ РИБА/СОВА ➔ магічні ЇЖАК/ПОЇЗД/ҐАВА/ЯМА)
 * - 3D-магнітні плитки Букваря (коралово-рожеві голосні та блакитні приголосні) з живим інерційним нахилом (-9°..+9°)
 * - Українські складові дуги Букваря (`SyllableArcsCanvas`) під комірками слова
 * - Пофонемне озвучування й «оживлення» кожного слова з індивідуальною анімацією персонажа!
 */

import { SoundManager, VoiceSequenceStep } from '../audio/SoundManager';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { LevelRepository, shuffleArray, WordTask } from '../data/LevelRepository';
import { JuicySpring, proMotionLoop } from '../engine/JuicySpring';
import { GameSessionRules } from '../ports/FeedbackPorts';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { SyllableArcsCanvas } from '../views/SyllableArcsCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

interface LetterTileItem {
  el: HTMLDivElement;
  letter: string;
  used: boolean;
}

export class WordBuilderScreen implements AppScreen {
  private readonly ctx: AppContext;
  private activeRound: number = 1;
  private roundTasks: WordTask[] = [];
  private taskIndex: number = 0;

  private rootEl: HTMLDivElement | null = null;
  private mascot: PuppyMascotCanvas | null = null;
  private arcsCanvas: SyllableArcsCanvas | null = null;

  private roundPillsBarEl: HTMLDivElement | null = null;
  private charCardEl: HTMLDivElement | null = null;
  private charImgEl: HTMLImageElement | null = null;
  private charBadgeEl: HTMLDivElement | null = null;
  private slotsRowEl: HTMLDivElement | null = null;
  private trayRowEl: HTMLDivElement | null = null;
  private actionRowEl: HTMLDivElement | null = null;
  private starsValEl: HTMLElement | null = null;

  private slotEls: HTMLButtonElement[] = [];
  private filledFlags: boolean[] = [];
  private tiles: LetterTileItem[] = [];

  private roundCompleted: boolean = false;
  private characterRevealed: boolean = false;
  private solvedFirstTry: boolean = true;
  private wrongTries: number = 0;
  private idleSec: number = 0;
  private hintShown: boolean = false;
  private isFirstWordLoad: boolean = true;
  private isPromptPlaying: boolean = false;
  private replacingPrompt: boolean = false;
  private lastTapMs: number = 0;

  private dragState: {
    tile: LetterTileItem;
    pointerId: number;
    startX: number;
    startY: number;
    lastX: number;
    lastMs: number;
    dx: number;
    dy: number;
    tiltDeg: number;
    movedEnough: boolean;
  } | null = null;

  private unsubscribeLoop: (() => void) | null = null;
  private resizeHandler: (() => void) | null = null;
  private initRafId: number | null = null;
  private arcsRafId: number | null = null;
  private pendingTimers: Set<number> = new Set();
  private isDestroyed: boolean = false;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
    this.activeRound = ctx.progressManager.getFirstEnabledRound();
    this.loadRoundPool(this.activeRound);
  }

  private loadRoundPool(roundNum: number): void {
    this.activeRound = roundNum;
    this.roundTasks = shuffleArray(LevelRepository.getWordsForRound(roundNum));
    this.taskIndex = 0;
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    root.style.background = 'linear-gradient(180deg, #BAE6FD 0%, #E0F2FE 48%, #FEF9C3 100%)';
    this.rootEl = root;

    // Верхній HUD із вибором активних раундів 1..4
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" class="btn-circle" aria-label="До Долини Пригод">
          <img src="assets/svg/ic_home.svg" width="30" height="30" alt="" />
        </button>
        <div id="round-pills" class="mode-pills-bar"></div>
      </div>
      <div class="hud-group">
        <button id="btn-listen" class="hud-pill listen-pill">🔊 Послухай</button>
        <div class="hud-pill stars-pill">⭐ <span id="words-stars">${this.ctx.progressManager.getStars()}</span></div>
      </div>
    `;
    root.appendChild(hud);
    this.roundPillsBarEl = hud.querySelector('#round-pills') as HTMLDivElement;
    this.starsValEl = hud.querySelector('#words-stars') as HTMLElement;
    this.renderRoundPills();

    // Центральна сцена Букваря
    const content = document.createElement('div');
    content.className = 'word-content';
    root.appendChild(content);

    // 1. Загадковий силует персонажа
    const charCard = document.createElement('div');
    charCard.className = 'character-showcase-card word-char-card';
    charCard.innerHTML = `
      <img id="word-char-img" class="silhouette-mystery" src="assets/svg/img_cat.svg" width="114" height="114" alt="" style="transition:transform 0.45s cubic-bezier(0.34,1.56,0.64,1);" />
      <div id="word-char-badge" class="character-badge-pill">? ? ?</div>
    `;
    content.appendChild(charCard);
    this.charCardEl = charCard;
    this.charImgEl = charCard.querySelector('#word-char-img') as HTMLImageElement;
    this.charBadgeEl = charCard.querySelector('#word-char-badge') as HTMLDivElement;

    // 2. Комірки слова + українські складові дуги Букваря під ними
    const wordBoard = document.createElement('div');
    wordBoard.className = 'word-board-card';

    const slotsRow = document.createElement('div');
    slotsRow.style.display = 'flex';
    slotsRow.style.alignItems = 'center';
    slotsRow.style.justifyContent = 'center';
    slotsRow.style.gap = '14px';
    wordBoard.appendChild(slotsRow);
    this.slotsRowEl = slotsRow;

    this.arcsCanvas = new SyllableArcsCanvas();
    wordBoard.appendChild(this.arcsCanvas.canvas);
    content.appendChild(wordBoard);

    // 3. Нижня полиця з 3D-магнітними літерами Букваря АБО кнопки «Ще раз / Далі!»
    const bottomArea = document.createElement('div');
    bottomArea.className = 'word-bottom-area';

    const trayRow = document.createElement('div');
    trayRow.style.display = 'flex';
    trayRow.style.alignItems = 'center';
    trayRow.style.justifyContent = 'center';
    trayRow.style.flexWrap = 'wrap';
    trayRow.style.gap = '18px';
    bottomArea.appendChild(trayRow);
    this.trayRowEl = trayRow;

    const actionRow = document.createElement('div');
    actionRow.className = 'game-action-row';
    actionRow.style.display = 'none';
    actionRow.innerHTML = `
      <button id="btn-word-replay" class="btn-secondary-replay">🔄 Ще раз</button>
      <button id="btn-word-next" class="btn-primary-next">Далі! 🚀</button>
    `;
    bottomArea.appendChild(actionRow);
    this.actionRowEl = actionRow;
    content.appendChild(bottomArea);

    // Кутовий помічник Цуценя Тося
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

    const homeBtn = hud.querySelector('#btn-home') as HTMLButtonElement;
    const listenBtn = hud.querySelector('#btn-listen') as HTMLButtonElement;
    const replayBtn = actionRow.querySelector('#btn-word-replay') as HTMLButtonElement;
    const nextBtn = actionRow.querySelector('#btn-word-next') as HTMLButtonElement;

    JuicySpring.attachToAll([homeBtn, listenBtn, replayBtn, nextBtn, mascotBtn], true);
    JuicySpring.attachSubtle(charCard, true);

    homeBtn.addEventListener('click', () => {
      this.roundCompleted = false;
      this.ctx.navigate(ScreenId.VALLEY);
    });
    listenBtn.addEventListener('click', () => this.playWordPrompt());
    mascotBtn.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(mascotBtn);
      this.playWordPrompt();
    });
    charCard.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(charCard);
      if (this.isPromptPlaying) {
        this.playWordPrompt();
      } else {
        this.ctx.soundManager.playVoice(this.currentTask().wordAudioId);
      }
    });
    replayBtn.addEventListener('click', () => {
      // Повторюємо складання цього ж самого слова спочатку!
      this.startWordRound();
    });
    nextBtn.addEventListener('click', () => {
      this.taskIndex = (this.taskIndex + 1) % this.roundTasks.length;
      this.startWordRound();
    });

    this.bindGlobalTilePointers();

    this.resizeHandler = () => this.applyResponsiveBoardSizing();
    window.addEventListener('resize', this.resizeHandler);

    this.initRafId = requestAnimationFrame(() => {
      this.initRafId = null;
      if (this.isDestroyed) return;
      this.startWordRound();
    });
  }

  private renderRoundPills(): void {
    if (!this.roundPillsBarEl) return;
    this.roundPillsBarEl.innerHTML = '';
    for (const meta of LevelRepository.getRoundsMeta()) {
      const r = meta.number;
      if (!this.ctx.progressManager.isRoundEnabled(r)) continue;
      const btn = document.createElement('button');
      btn.className = `mode-pill${r === this.activeRound ? ' active' : ''}`;
      btn.textContent = meta.shortLabel;
      JuicySpring.attach(btn, true);
      btn.addEventListener('click', () => {
        if (this.activeRound === r) return;
        this.loadRoundPool(r);
        this.renderRoundPills();
        this.startWordRound();
      });
      this.roundPillsBarEl.appendChild(btn);
    }
  }

  private currentTask(): WordTask {
    return this.roundTasks[this.taskIndex % this.roundTasks.length];
  }

  private clearPendingTimers(): void { this.pendingTimers.forEach((id) => window.clearTimeout(id)); this.pendingTimers.clear(); }

  private startWordRound(): void {
    if (this.initRafId !== null) { cancelAnimationFrame(this.initRafId); this.initRafId = null; }
    this.clearPendingTimers();
    GameSessionRules.cancelElementRevival(this.charImgEl);
    const task = this.currentTask();
    const chars = Array.from(task.targetWord);

    this.roundCompleted = false;
    this.characterRevealed = false;
    this.solvedFirstTry = true;
    this.wrongTries = 0;
    this.idleSec = 0;
    this.hintShown = false;
    this.dragState = null;

    if (this.charImgEl && this.charBadgeEl) {
      const imgEl = this.charImgEl;
      imgEl.classList.add('silhouette-mystery');
      imgEl.style.transform = 'none';
      // Очищаємо попередню картинку перед зміною src, щоб силует попереднього слова (напр. КОЗА перед ТАТО) ніколи не лишався на екрані (bug-20261124-183629)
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
      this.charBadgeEl.textContent = '? '.repeat(chars.length).trim();
      this.charBadgeEl.classList.remove('revealed');
    }

    // Будуємо комірки слова (адаптивний розмір для 3..6 літер)
    if (this.slotsRowEl) {
      this.slotsRowEl.innerHTML = '';
      this.slotEls = [];
      this.filledFlags = chars.map(() => false);

      chars.forEach((expectedChar, idx) => {
        const slotBtn = document.createElement('button');
        slotBtn.className = 'word-slot';
        slotBtn.textContent = '_';
        slotBtn.addEventListener('click', () => {
          if (this.isPromptPlaying) return;
          if (this.filledFlags[idx]) {
            const chunks = LevelRepository.computeWordReadingChunks(task.targetWord);
            const hitChunk = chunks.find((c) => idx >= c.startIdx && idx <= c.endIdx);
            const chunkFilled =
              hitChunk !== undefined &&
              Array.from({ length: hitChunk.endIdx - hitChunk.startIdx + 1 }, (_, off) => hitChunk.startIdx + off).every(
                (k) => this.filledFlags[k]
              );
            if (hitChunk && chunkFilled) {
              this.ctx.soundManager.playVoice(hitChunk.audioId);
              for (let k = hitChunk.startIdx; k <= hitChunk.endIdx; k++) {
                if (this.slotEls[k]) JuicySpring.bounceJoyfully(this.slotEls[k]);
              }
            } else {
              const ph = LevelRepository.getPhonemeAudioId(expectedChar);
              if (ph) this.ctx.soundManager.playVoice(ph);
              JuicySpring.bounceJoyfully(slotBtn);
            }
          }
        });
        this.slotsRowEl!.appendChild(slotBtn);
        this.slotEls.push(slotBtn);
      });
    }

    // Будуємо 3D-магнітні літери Букваря в лотку
    if (this.trayRowEl && this.actionRowEl) {
      this.actionRowEl.style.display = 'none';
      this.trayRowEl.style.display = 'flex';
      this.trayRowEl.innerHTML = '';
      this.tiles = [];

      const pool = LevelRepository.buildShuffledLettersPool(task);
      for (const ch of pool) {
        const isVowel = LevelRepository.isVowel(ch);
        const tileEl = document.createElement('div');
        tileEl.className = `bukvar-tile ${isVowel ? 'vowel' : 'consonant'}`;
        tileEl.style.cursor = 'grab';
        tileEl.textContent = ch;

        const item: LetterTileItem = { el: tileEl, letter: ch, used: false };
        tileEl.addEventListener('pointerdown', (e: PointerEvent) => this.onTilePointerDown(item, e));
        this.trayRowEl.appendChild(tileEl);
        this.tiles.push(item);
      }
    }

    this.applyResponsiveBoardSizing(false);

    if (this.arcsRafId !== null) {
      cancelAnimationFrame(this.arcsRafId);
    }
    this.arcsRafId = requestAnimationFrame(() => {
      this.arcsRafId = null;
      if (this.isDestroyed) return;
      this.arcsCanvas?.configureWord(task.targetWord, this.slotEls);
    });

    this.playWordPrompt();
  }

  private applyResponsiveBoardSizing(rerenderArcs: boolean = true): void {
    const vw = window.innerWidth || 1112;
    const nSlots = Math.max(1, this.slotEls.length);
    const nTiles = Math.max(1, this.tiles.length);
    const slotGap = vw < 520 ? 6 : nSlots >= 6 ? 10 : 14;
    const baseSlot = nSlots >= 6 ? 80 : nSlots === 5 ? 90 : 98;
    const maxFitSlot = Math.floor((vw - 56 - slotGap * (nSlots - 1)) / nSlots);
    const slotSize = Math.max(44, Math.min(baseSlot, maxFitSlot));
    const slotFont = Math.round(slotSize * 0.46);

    if (this.slotsRowEl) this.slotsRowEl.style.gap = `${slotGap}px`;
    for (const s of this.slotEls) {
      s.style.width = `${slotSize}px`;
      s.style.height = `${slotSize + 4}px`;
      s.style.fontSize = `${slotFont}px`;
    }

    const tileGap = vw < 520 ? 8 : nTiles >= 7 ? 10 : 14;
    const baseTileW = nTiles >= 7 ? 84 : nTiles === 6 ? 94 : 102;
    const colsPerRow = vw < 520 ? Math.min(nTiles, 4) : nTiles;
    const maxFitTile = Math.floor((vw - 44 - tileGap * (colsPerRow - 1)) / colsPerRow);
    const tileW = Math.max(54, Math.min(baseTileW, maxFitTile));
    const tileH = Math.round(tileW * 1.07);
    const tileFont = Math.round(tileW * 0.46);

    if (this.trayRowEl) this.trayRowEl.style.gap = `${tileGap}px`;
    for (const t of this.tiles) {
      t.el.style.width = `${tileW}px`;
      t.el.style.height = `${tileH}px`;
      t.el.style.fontSize = `${tileFont}px`;
    }
    if (rerenderArcs) this.arcsCanvas?.render();
  }

  private unlockPromptTiles(): void {
    if (this.replacingPrompt || this.isDestroyed || !this.isPromptPlaying) return;
    this.isPromptPlaying = false;
    if (!this.roundCompleted) this.setTilesInteractive(true);
  }

  private playWordPrompt(): void {
    const task = this.currentTask();
    if (this.roundCompleted) {
      this.mascot?.listen(1600);
      this.ctx.soundManager.playVoice(task.wordAudioId);
      return;
    }
    if (this.dragState) { this.springTileBack(this.dragState.tile); this.dragState = null; }
    const steps = this.isFirstWordLoad
      ? [SoundManager.pauseStep(250), SoundManager.step('prompt_word', 360), SoundManager.step(task.wordAudioId, 150)]
      : [SoundManager.pauseStep(220), SoundManager.step(task.wordAudioId, 150)];
    this.mascot?.listen(this.isFirstWordLoad ? 5200 : 1600);
    this.isFirstWordLoad = false;
    this.replacingPrompt = true;
    this.isPromptPlaying = true;
    this.setTilesInteractive(false);
    this.ctx.soundManager.playSequence(steps, () => this.unlockPromptTiles(), () => this.unlockPromptTiles());
    this.replacingPrompt = false;
  }

  private setTilesInteractive(enabled: boolean): void {
    for (const t of this.tiles) {
      if (!t.used) {
        t.el.style.pointerEvents = enabled ? 'auto' : 'none';
        t.el.style.opacity = enabled ? '1' : '0.65';
      }
    }
  }

  private onTilePointerDown(tile: LetterTileItem, e: PointerEvent): void {
    if (this.roundCompleted || this.isPromptPlaying || tile.used || this.dragState !== null) return;
    this.idleSec = 0;
    e.preventDefault();

    const ph = LevelRepository.getPhonemeAudioId(tile.letter);
    if (ph) {
      this.ctx.soundManager.playVoice(ph);
    }

    tile.el.style.zIndex = '60';
    tile.el.style.transition = 'none';
    tile.el.style.transform = 'translate3d(0px, -10px, 0) scale(1.12)';

    this.dragState = {
      tile,
      pointerId: e.pointerId,
      startX: e.clientX,
      startY: e.clientY,
      lastX: e.clientX,
      lastMs: performance.now(),
      dx: 0,
      dy: 0,
      tiltDeg: 0,
      movedEnough: false,
    };
  }

  private bindGlobalTilePointers(): void {
    const onMove = (e: PointerEvent): void => {
      if (!this.dragState || e.pointerId !== this.dragState.pointerId || this.roundCompleted) return;
      this.idleSec = 0;

      const now = performance.now();
      const dtMs = Math.max(4, now - this.dragState.lastMs);
      const vx = (e.clientX - this.dragState.lastX) / dtMs;
      const targetTilt = Math.max(-9, Math.min(9, vx * 8.5));
      this.dragState.tiltDeg = this.dragState.tiltDeg * 0.62 + targetTilt * 0.38;

      this.dragState.lastX = e.clientX;
      this.dragState.lastMs = now;
      this.dragState.dx = e.clientX - this.dragState.startX;
      this.dragState.dy = e.clientY - this.dragState.startY;

      if (Math.hypot(this.dragState.dx, this.dragState.dy) > 10) {
        this.dragState.movedEnough = true;
      }

      const { tile, dx, dy, tiltDeg } = this.dragState;
      tile.el.style.transform = `translate3d(${dx.toFixed(1)}px, ${dy.toFixed(1)}px, 0) rotate(${tiltDeg.toFixed(2)}deg) scale(1.14)`;
    };

    const onUp = (e: PointerEvent): void => {
      if (!this.dragState || e.pointerId !== this.dragState.pointerId) return;
      const state = this.dragState;
      this.dragState = null;

      if (this.roundCompleted || state.tile.used) return;
      if (e.type === 'pointercancel' || this.isPromptPlaying) { this.springTileBack(state.tile); return; }

      const chars = Array.from(this.currentTask().targetWord);

      if (!state.movedEnough) {
        const now = performance.now();
        // Анти-спам: відкидаємо хаотичні кліки частіше ніж раз на 340мс
        if (now - this.lastTapMs < 340) {
          this.springTileBack(state.tile);
          return;
        }
        this.lastTapMs = now;

        // Режим зручного натискання: перевіряємо першу вільну комірку зліва направо!
        const nextEmptyIdx = this.filledFlags.findIndex((f) => !f);
        if (nextEmptyIdx !== -1 && chars[nextEmptyIdx] === state.tile.letter) {
          this.placeTileIntoSlot(state.tile, nextEmptyIdx);
          return;
        }
        this.handleWrongTileAttempt(state.tile);
        return;
      }

      // Режим перетягування: шукаємо найближчу незаповнену комірку в радіусі 76pt
      const tRect = state.tile.el.getBoundingClientRect();
      const tcx = tRect.left + tRect.width * 0.5;
      const tcy = tRect.top + tRect.height * 0.5;

      let bestIdx = -1;
      let bestDist = 78;
      for (let i = 0; i < this.slotEls.length; i++) {
        if (this.filledFlags[i]) continue;
        const sRect = this.slotEls[i].getBoundingClientRect();
        const dist = Math.hypot(tcx - (sRect.left + sRect.width * 0.5), tcy - (sRect.top + sRect.height * 0.5));
        if (dist < bestDist) {
          bestDist = dist;
          bestIdx = i;
        }
      }

      if (bestIdx !== -1) {
        if (chars[bestIdx] === state.tile.letter) {
          this.placeTileIntoSlot(state.tile, bestIdx);
          return;
        }
        this.handleWrongTileAttempt(state.tile);
      } else {
        this.springTileBack(state.tile);
      }
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    window.addEventListener('pointercancel', onUp);

    const prevDestroy = this.destroy.bind(this);
    this.destroy = (): void => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      window.removeEventListener('pointercancel', onUp);
      prevDestroy();
    };
  }

  private springTileBack(tile: LetterTileItem): void {
    tile.el.style.zIndex = '1';
    tile.el.style.transition = 'transform 0.28s cubic-bezier(0.34, 1.56, 0.64, 1)';
    tile.el.style.transform = 'translate3d(0, 0, 0) rotate(0deg) scale(1)';
  }

  private handleWrongTileAttempt(tile: LetterTileItem): void {
    this.solvedFirstTry = false;
    this.wrongTries += 1;
    this.ctx.soundManager.playEffect('snd_wrong');
    this.mascot?.encourage(1500);
    this.springTileBack(tile);

    if (GameSessionRules.shouldActivateSmartHint(this.wrongTries, this.hintShown)) {
      this.activateSmartHint();
    } else {
      const task = this.currentTask();
      this.ctx.soundManager.playSequence([
        SoundManager.pauseStep(220),
        SoundManager.step('prompt_hint', 120),
        SoundManager.step(task.wordAudioId, 0),
      ]);
    }
  }

  private activateSmartHint(): void {
    if (this.hintShown) return;
    const nextEmptyIdx = this.filledFlags.findIndex((f) => !f);
    if (nextEmptyIdx === -1) return;

    this.hintShown = true;
    this.mascot?.pointHint(2600);
    const neededLetter = Array.from(this.currentTask().targetWord)[nextEmptyIdx];

    for (const t of this.tiles) {
      if (!t.used && t.letter === neededLetter) {
        t.el.classList.add('hint-glow');
        JuicySpring.bounceJoyfully(t.el);
        break;
      }
    }
    if (this.slotEls[nextEmptyIdx]) {
      JuicySpring.bounceJoyfully(this.slotEls[nextEmptyIdx]);
    }
  }

  private placeTileIntoSlot(tile: LetterTileItem, slotIdx: number): void {
    tile.used = true;
    tile.el.classList.remove('hint-glow');
    tile.el.style.opacity = '0';
    tile.el.style.pointerEvents = 'none';
    this.hintShown = false;
    this.idleSec = 0;

    // Скидаємо підсвітку підказки на інших плитках
    for (const t of this.tiles) {
      t.el.classList.remove('hint-glow');
    }

    this.filledFlags[slotIdx] = true;
    const slotEl = this.slotEls[slotIdx];
    const isVowel = LevelRepository.isVowel(tile.letter);
    slotEl.textContent = tile.letter;
    slotEl.className = `word-slot filled bukvar-tile ${isVowel ? 'vowel' : 'consonant'}`;

    const allPlaced = this.filledFlags.every(Boolean);
    // Не перебиваємо вимову літери гучним snd_snap!
    JuicySpring.bounceJoyfully(slotEl);
    this.arcsCanvas?.updateSlotStates(this.filledFlags, -1, false);

    const sRect = slotEl.getBoundingClientRect();
    this.ctx.confetti.burstAt(
      sRect.left + sRect.width * 0.5,
      sRect.top + sRect.height * 0.5,
      ParticleTheme.RAINBOW_STARS,
      18
    );

    if (allPlaced) {
      this.onAllLettersPlaced();
    }
  }

  private onAllLettersPlaced(): void {
    const task = this.currentTask();
    this.roundCompleted = true;
    this.isPromptPlaying = false;
    this.mascot?.celebrate(3400);

    if (this.trayRowEl && this.actionRowEl) {
      this.trayRowEl.style.display = 'none';
      this.actionRowEl.style.display = 'flex';
    }

    this.ctx.progressManager.unlockWordSticker(task.targetWord);
    this.ctx.progressManager.recordAttemptResult(task.targetWord, this.solvedFirstTry);
    const totalStars = this.ctx.progressManager.addStar();
    if (this.starsValEl) {
      this.starsValEl.textContent = String(totalStars);
      if (this.ctx.progressManager.isStreakMilestone()) {
        this.ctx.confetti.burstAt(960, 72, ParticleTheme.RAINBOW_STARS, 42);
      }
    }

    this.playWordSynthesis(this.ctx.progressManager.isBubblePartyMilestone(totalStars));
  }

  private playWordSynthesis(launchBubblePartyAfter: boolean): void {
    const task = this.currentTask();
    const chunks = LevelRepository.computeWordReadingChunks(task.targetWord);
    const steps: VoiceSequenceStep[] = [
      // Чиста пауза перед першим складом, щоб попередній звук кліку/плитки повністю стих!
      SoundManager.pauseStep(440),
    ];

    // Читання ПО СКЛАДАХ за методикою українського Букваря (МА ➔ ЛИ ➔ НА ➔ МАЛИНА, регресія bug-20261122-161642)!
    chunks.forEach((chunk, cIdx) => {
      const pauseAfter = cIdx === chunks.length - 1 ? 260 : 190;
      steps.push(
        SoundManager.stepWithAction(chunk.audioId, pauseAfter, () => {
          this.slotEls.forEach((el, k) => {
            const inChunk = k >= chunk.startIdx && k <= chunk.endIdx;
            el.classList.toggle('reading-highlight', inChunk);
            if (inChunk) {
              if (chunk.text === 'Ї') {
                el.style.transform = 'scale(1.28)';
                const tid = window.setTimeout(() => {
                  this.pendingTimers.delete(tid);
                  if (!this.isDestroyed && el.isConnected) el.style.transform = 'scale(1)';
                }, 280);
                this.pendingTimers.add(tid);
              } else {
                JuicySpring.bounceJoyfully(el);
              }
            }
          });
          this.arcsCanvas?.updateSlotStates(this.filledFlags, chunk.startIdx, false);
        })
      );
    });

    // Фінальне злиття в ціле живе слово + оживлення ілюстрації персонажа!
    steps.push(SoundManager.stepWithAction(task.wordAudioId, 200, () => this.finalizeWordReveal(task.targetWord)));
    steps.push(SoundManager.step('snd_success', 120));
    steps.push(SoundManager.step(this.ctx.soundManager.pickRandomPraiseId(), 0));

    this.ctx.soundManager.playSequence(
      steps,
      () => { if (!this.isDestroyed && launchBubblePartyAfter) this.ctx.bubbleParty.startParty(); },
      () => this.finalizeWordReveal(task.targetWord)
    );
  }

  private finalizeWordReveal(word: string): void {
    if (this.isDestroyed || this.characterRevealed || !this.roundCompleted) return;
    this.characterRevealed = true;
    this.slotEls.forEach((el) => el.classList.remove('reading-highlight'));
    this.arcsCanvas?.updateSlotStates(this.filledFlags, -1, true);
    this.revealAndAnimateLivingCharacter(word);
  }

  private revealAndAnimateLivingCharacter(word: string): void {
    if (!this.charImgEl || !this.charBadgeEl || !this.charCardEl) return;
    const task = this.currentTask();

    this.charImgEl.classList.remove('silhouette-mystery');
    const streak = this.ctx.progressManager.getCurrentStreak();
    this.charBadgeEl.textContent = streak >= 3 && streak % 3 === 0 ? `${word} • 🔥 ${streak}!` : `${word}`;
    this.charBadgeEl.classList.add('revealed');
    JuicySpring.bounceJoyfully(this.charCardEl);

    const rect = this.charCardEl.getBoundingClientRect();
    const cx = rect.left + rect.width * 0.5;
    const cy = rect.top + rect.height * 0.5;

    // Тематичне «Оживлення слів» через єдиний порт FeedbackPorts!
    GameSessionRules.playElementRevival(this.charImgEl, task.revivalAnim);
    if (task.revivalAnim === 'FLOAT_BUBBLES') {
      this.ctx.confetti.burstAt(cx, cy, ParticleTheme.WATER_SPLASH, 55);
    } else if (task.revivalAnim === 'FLUTTER_FLY') {
      this.ctx.confetti.burstAt(cx, cy, ParticleTheme.DANDELION_PUFFS, 55);
    } else {
      this.ctx.confetti.burstAt(cx, cy, ParticleTheme.RAINBOW_STARS, 58);
    }
  }

  destroy(): void {
    this.isDestroyed = true;
    this.clearPendingTimers();
    GameSessionRules.cancelElementRevival(this.charImgEl);
    if (this.initRafId !== null) {
      cancelAnimationFrame(this.initRafId);
      this.initRafId = null;
    }
    if (this.arcsRafId !== null) {
      cancelAnimationFrame(this.arcsRafId);
      this.arcsRafId = null;
    }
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
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
