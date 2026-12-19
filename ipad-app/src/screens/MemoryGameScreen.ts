/**
 * Екран нової міні-гри «Пам’ять: Слово ↔ Картинка» («Галявина пам’яті») — Рівень 4 (screens/):
 * - 6 (3 пари) або 8 (4 пари) карток із компактним перемикачем `6 | 8` у верхньому HUD
 * - За замовчуванням: тиша при відкритті (дитина читає сама за Букварними дугами), озвучка за 🔊 та при збігу
 * - Підтримка опції Батьківського куточка «Озвучувати одразу» (`MemoryPreferences`)
 * - +1 ⭐ за кожну знайдену пару + відкриття наліпки в «Альбомі друзів» + безпечна координація `BubbleParty`
 */

import { ChildProfileStore } from '../data/ChildProfileStore';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { MemoryPreferences } from '../data/MemoryPreferences';
import { JuicySpring } from '../engine/JuicySpring';
import {
  playMemoryMatchCelebration,
  speakMemoryWordReading,
  speakMemoryWordWhole,
} from '../engine/MemoryAudioDirector';
import { collectActiveWordPool, MemoryPairCount } from '../engine/MemoryDeckBuilder';
import { MemoryCardEntity, MemoryGameEngine } from '../engine/MemoryGameEngine';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { HOME_ICON_SVG } from '../views/HudIcons';
import { MemoryCardView } from '../views/MemoryCardView';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

const MISMATCH_PAUSE_MS = 1400;
const FLIP_LOCK_MS = 180;
const AUTO_SPEAK_DELAY_MS = 240;
const MATCH_PHRASES = ['Ура, пара!', 'Молодець!', 'Супер!', 'Чудово!'];

export class MemoryGameScreen implements AppScreen {
  private readonly ctx: AppContext;
  private readonly engine: MemoryGameEngine;
  private readonly childStore: ChildProfileStore;
  private readonly familyStore: FamilyPhotoStore;
  private readonly prefs: MemoryPreferences;

  private rootEl: HTMLDivElement | null = null;
  private gridEl: HTMLDivElement | null = null;
  private pairsCountEl: HTMLSpanElement | null = null;
  private starsValEl: HTMLSpanElement | null = null;
  private bubbleEl: HTMLDivElement | null = null;
  private winOverlayEl: HTMLDivElement | null = null;
  private sizeBtn6: HTMLButtonElement | null = null;
  private sizeBtn8: HTMLButtonElement | null = null;
  private mascot: PuppyMascotCanvas | null = null;

  private cardViews: MemoryCardView[] = [];
  private activeTimers: Set<number> = new Set();
  private mismatchTimerId: number | null = null;
  private roundGeneration: number = 0;
  private isFlipLocked: boolean = false;
  private isBubblePartyActive: boolean = false;
  private isDestroyed: boolean = false;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
    this.engine = new MemoryGameEngine(3);
    this.childStore = ChildProfileStore.getInstance();
    this.familyStore = FamilyPhotoStore.getInstance();
    this.prefs = MemoryPreferences.getInstance();
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root memory-screen-root';
    this.rootEl = root;

    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" type="button" class="btn-circle" aria-label="До Долини Пригод">
          ${HOME_ICON_SVG}
        </button>
        <div class="hud-pill" aria-live="polite">
          🃏 <span id="memory-pairs-val">0 / 3</span>
        </div>
        <div class="memory-size-toggle" role="group" aria-label="Кількість карток">
          <button id="btn-memory-size-6" type="button" class="memory-size-btn active" aria-pressed="true">6</button>
          <button id="btn-memory-size-8" type="button" class="memory-size-btn" aria-pressed="false">8</button>
        </div>
      </div>
      <div class="hud-group">
        <div class="hud-pill stars-pill">⭐ <span id="memory-stars-val">${this.ctx.progressManager.getStars()}</span></div>
      </div>
    `;
    root.appendChild(hud);

    const stage = document.createElement('main');
    stage.className = 'memory-stage';
    const grid = document.createElement('div');
    grid.id = 'memory-cards-grid';
    grid.className = 'memory-grid pair-count-3';
    stage.appendChild(grid);
    root.appendChild(stage);
    this.gridEl = grid;

    // Помічниця Тося у лівому нижньому куті
    const mascotDock = document.createElement('div');
    mascotDock.className = 'mascot-helper-dock';
    const mascotBtn = document.createElement('button');
    mascotBtn.id = 'btn-memory-mascot';
    mascotBtn.type = 'button';
    mascotBtn.className = 'mascot-canvas-btn';
    mascotBtn.setAttribute('aria-label', 'Підказка Тосі');
    mascotDock.appendChild(mascotBtn);
    root.appendChild(mascotDock);

    const bubble = document.createElement('div');
    bubble.id = 'memory-mascot-bubble';
    bubble.className = 'memory-mascot-bubble';
    bubble.textContent = 'Шукай пару!';
    root.appendChild(bubble);
    this.bubbleEl = bubble;

    this.mascot = new PuppyMascotCanvas(102);
    this.mascot.mount(mascotBtn);

    // Оверлей перемоги партії
    const winOverlay = document.createElement('div');
    winOverlay.id = 'memory-win-overlay';
    winOverlay.className = 'memory-win-overlay hidden';
    winOverlay.innerHTML = `
      <div class="memory-win-card">
        <div style="font-size:48px;line-height:1;">🌟</div>
        <h2 class="memory-win-title">Усі пари знайдено!</h2>
        <p class="memory-win-sub">Тося пишається тобою! Зіграємо ще?</p>
        <div class="memory-win-actions">
          <button id="btn-memory-replay" type="button" class="btn-primary-next">🔄 Ще раз!</button>
          <button id="btn-memory-home" type="button" class="hud-pill" style="height:56px;padding:0 22px;cursor:pointer;">🏡 До Долини</button>
        </div>
      </div>
    `;
    root.appendChild(winOverlay);
    this.winOverlayEl = winOverlay;

    container.appendChild(root);

    this.pairsCountEl = hud.querySelector('#memory-pairs-val') as HTMLSpanElement;
    this.starsValEl = hud.querySelector('#memory-stars-val') as HTMLSpanElement;
    this.sizeBtn6 = hud.querySelector('#btn-memory-size-6') as HTMLButtonElement;
    this.sizeBtn8 = hud.querySelector('#btn-memory-size-8') as HTMLButtonElement;

    const homeBtn = hud.querySelector('#btn-home') as HTMLButtonElement;
    const replayBtn = winOverlay.querySelector('#btn-memory-replay') as HTMLButtonElement;
    const winHomeBtn = winOverlay.querySelector('#btn-memory-home') as HTMLButtonElement;

    JuicySpring.attach(homeBtn, true);
    JuicySpring.attach(mascotBtn, true);
    JuicySpring.attach(replayBtn, true);
    JuicySpring.attachSubtle(winHomeBtn, true);

    homeBtn.addEventListener('click', () => this.ctx.navigate(ScreenId.VALLEY));
    winHomeBtn.addEventListener('click', () => this.ctx.navigate(ScreenId.VALLEY));
    replayBtn.addEventListener('click', () => {
      this.ctx.soundManager.playPop();
      this.startFreshRound();
    });

    mascotBtn.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(mascotBtn);
      this.mascot?.celebrate(1600);
      this.setBubble('Шукай пару!');
      this.ctx.soundManager.playVoice('prompt_memory');
    });

    this.sizeBtn6.addEventListener('click', () => this.switchPairCount(3));
    this.sizeBtn8.addEventListener('click', () => this.switchPairCount(4));

    this.startFreshRound();
    this.ctx.soundManager.playVoice('prompt_memory');
    this.mascot.celebrate(1500);
  }

  private switchPairCount(nextCount: MemoryPairCount): void {
    if (this.engine.getPairCount() === nextCount && !this.engine.isRoundComplete()) {
      return;
    }
    this.ctx.soundManager.playPop();
    this.engine.setPairCount(nextCount);
    this.syncSizeToggleUi();
    this.startFreshRound();
  }

  private syncSizeToggleUi(): void {
    const isSix = this.engine.getPairCount() === 3;
    if (this.sizeBtn6) {
      this.sizeBtn6.classList.toggle('active', isSix);
      this.sizeBtn6.setAttribute('aria-pressed', isSix ? 'true' : 'false');
    }
    if (this.sizeBtn8) {
      this.sizeBtn8.classList.toggle('active', !isSix);
      this.sizeBtn8.setAttribute('aria-pressed', !isSix ? 'true' : 'false');
    }
  }

  private startFreshRound(): void {
    this.roundGeneration += 1;
    this.clearAllTimers();
    this.ctx.soundManager.cancelPendingSequences();
    this.isFlipLocked = false;
    this.isBubblePartyActive = false;
    this.winOverlayEl?.classList.add('hidden');
    this.setBubble('Шукай пару!');

    const pool = collectActiveWordPool(this.ctx.progressManager, this.childStore);
    const cards = this.engine.startRound(pool);
    this.renderDeck(cards);
    this.syncHudCounters();
  }

  private renderDeck(cards: readonly MemoryCardEntity[]): void {
    for (const view of this.cardViews) {
      view.destroy();
    }
    this.cardViews = [];
    if (!this.gridEl) return;

    this.gridEl.innerHTML = '';
    this.gridEl.className = `memory-grid pair-count-${this.engine.getPairCount()}`;

    for (const entity of cards) {
      const resolvedImg = this.childStore.resolveImageSrc(entity.task.imageSvg, this.familyStore);
      const cardView = new MemoryCardView(entity, resolvedImg, {
        onCardTap: (idx) => this.handleCardTap(idx),
        onSpeakTap: (idx) => this.handleSpeakTap(idx),
      });
      cardView.syncState();
      this.cardViews.push(cardView);
      this.gridEl.appendChild(cardView.slotEl);
    }
  }

  private handleCardTap(index: number): void {
    if (this.isDestroyed || this.isFlipLocked || this.isBubblePartyActive) return;

    const outcome = this.engine.tapCard(index);
    if (outcome.type === 'ignored') return;

    if (outcome.type === 'speak_only') {
      this.speakWordCard(outcome.card, false);
      return;
    }

    const gen = this.roundGeneration;

    if (outcome.type === 'first_open') {
      if (outcome.autoClosedMismatch) {
        this.cancelMismatchTimer();
        this.syncCardIndices(outcome.autoClosedMismatch);
      }
      this.ctx.soundManager.playEffectPitched('snd_flip', 1.0, 0.45);
      this.cardViews[outcome.card.index]?.syncState();
      this.lockFlipBriefly(gen);

      if (outcome.card.kind === 'word' && this.prefs.isAutoSpeakOnReveal()) {
        this.schedule(AUTO_SPEAK_DELAY_MS, gen, () => {
          if (outcome.card.state !== 'closed') {
            speakMemoryWordWhole(this.ctx.soundManager, outcome.card.task, this.childStore.getSpeechMode());
          }
        });
      }
      return;
    }

    if (outcome.type === 'mismatch') {
      this.ctx.soundManager.playEffectPitched('snd_flip', 1.0, 0.45);
      this.cardViews[outcome.second.index]?.syncState();
      this.lockFlipBriefly(gen);

      const firstView = this.cardViews[outcome.first.index];
      const secondView = this.cardViews[outcome.second.index];

      this.schedule(240, gen, () => {
        this.ctx.soundManager.playEffectPitched('snd_wrong', 1.0, 0.35);
        firstView?.playMismatchWobble();
        secondView?.playMismatchWobble();
      });

      this.cancelMismatchTimer();
      this.mismatchTimerId = this.schedule(MISMATCH_PAUSE_MS, gen, () => {
        this.mismatchTimerId = null;
        const closed = this.engine.clearPendingMismatch();
        if (closed) {
          this.syncCardIndices(closed);
        }
      });
      return;
    }

    // Збіг пари!
    this.ctx.soundManager.playEffectPitched('snd_flip', 1.0, 0.45);
    this.cardViews[outcome.first.index]?.syncState();
    this.cardViews[outcome.second.index]?.syncState();
    this.cardViews[outcome.first.index]?.playMatchBounce();
    this.cardViews[outcome.second.index]?.playMatchBounce();
    this.lockFlipBriefly(gen);

    const newStars = this.ctx.progressManager.addStar();
    this.ctx.progressManager.unlockWordSticker(outcome.task.targetWord);
    this.ctx.progressManager.recordAttemptResult(outcome.task.targetWord, outcome.solvedCleanly);
    this.syncHudCounters();

    const phrase = MATCH_PHRASES[(outcome.matchedPairs - 1) % MATCH_PHRASES.length];
    this.setBubble(phrase);
    this.mascot?.celebrate(1800);
    this.burstConfettiBetween(outcome.first.index, outcome.second.index);

    const isBubbleMilestone = this.ctx.progressManager.isBubblePartyMilestone(newStars);
    const shouldCelebrateWin = outcome.roundComplete;

    const afterAudio = (): void => {
      if (this.isDestroyed || this.roundGeneration !== gen) return;
      if (isBubbleMilestone) {
        this.isBubblePartyActive = true;
        this.ctx.bubbleParty.startParty(() => {
          this.isBubblePartyActive = false;
          if (!this.isDestroyed && this.roundGeneration === gen && shouldCelebrateWin) {
            this.showWinOverlay();
          }
        });
      } else if (shouldCelebrateWin) {
        this.showWinOverlay();
      }
    };

    playMemoryMatchCelebration(
      this.ctx.soundManager,
      outcome.task,
      this.childStore.getSpeechMode(),
      shouldCelebrateWin,
      () => this.isDestroyed || this.roundGeneration !== gen,
      afterAudio
    );
  }

  private handleSpeakTap(index: number): void {
    if (this.isDestroyed || this.isBubblePartyActive) return;
    const card = this.engine.getCards()[index];
    if (!card || card.state === 'closed') return;
    this.speakWordCard(card, true);
  }

  private speakWordCard(card: MemoryCardEntity, syllableBySyllable: boolean): void {
    const gen = this.roundGeneration;
    const view = this.cardViews[card.index];
    speakMemoryWordReading(
      this.ctx.soundManager,
      card.task,
      this.childStore.getSpeechMode(),
      syllableBySyllable,
      (s, e) => view?.highlightCharRange(s, e),
      () => view?.clearHighlight(),
      () => this.isDestroyed || this.roundGeneration !== gen
    );
  }

  private showWinOverlay(): void {
    this.setBubble('Усі пари знайдено!');
    this.ctx.confetti.burstTheme(ParticleTheme.RAINBOW_STARS);
    this.mascot?.celebrate(2800);
    this.winOverlayEl?.classList.remove('hidden');
  }

  private burstConfettiBetween(idxA: number, idxB: number): void {
    const a = this.cardViews[idxA]?.cardBtn.getBoundingClientRect();
    const b = this.cardViews[idxB]?.cardBtn.getBoundingClientRect();
    if (a && b && a.width > 0 && b.width > 0) {
      const cx = (a.left + a.width * 0.5 + b.left + b.width * 0.5) * 0.5;
      const cy = (a.top + a.height * 0.5 + b.top + b.height * 0.5) * 0.5;
      this.ctx.confetti.burstAt(cx, cy, ParticleTheme.RAINBOW_STARS, 34);
    } else {
      this.ctx.confetti.burstTheme(ParticleTheme.RAINBOW_STARS);
    }
  }

  private syncCardIndices(indices: [number, number]): void {
    this.cardViews[indices[0]]?.syncState();
    this.cardViews[indices[1]]?.syncState();
  }

  private syncHudCounters(): void {
    if (this.pairsCountEl) {
      this.pairsCountEl.textContent = `${this.engine.getMatchedPairs()} / ${this.engine.getTotalPairs()}`;
    }
    if (this.starsValEl) {
      this.starsValEl.textContent = String(this.ctx.progressManager.getStars());
    }
  }

  private setBubble(text: string): void {
    if (this.bubbleEl) this.bubbleEl.textContent = text;
  }

  private lockFlipBriefly(gen: number): void {
    this.isFlipLocked = true;
    this.schedule(FLIP_LOCK_MS, gen, () => {
      this.isFlipLocked = false;
    });
  }

  private schedule(ms: number, gen: number, fn: () => void): number {
    const id = window.setTimeout(() => {
      this.activeTimers.delete(id);
      if (!this.isDestroyed && this.roundGeneration === gen) {
        fn();
      }
    }, ms);
    this.activeTimers.add(id);
    return id;
  }

  private cancelMismatchTimer(): void {
    if (this.mismatchTimerId !== null) {
      window.clearTimeout(this.mismatchTimerId);
      this.activeTimers.delete(this.mismatchTimerId);
      this.mismatchTimerId = null;
    }
  }

  private clearAllTimers(): void {
    this.cancelMismatchTimer();
    for (const id of this.activeTimers) {
      window.clearTimeout(id);
    }
    this.activeTimers.clear();
  }

  destroy(): void {
    this.isDestroyed = true;
    this.roundGeneration += 1;
    this.clearAllTimers();
    this.ctx.soundManager.cancelPendingSequences();
    for (const view of this.cardViews) {
      view.destroy();
    }
    this.cardViews = [];
    this.mascot?.destroy();
    this.mascot = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
