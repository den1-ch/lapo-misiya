/**
 * Картка гри «Пам’ять: Слово ↔ Картинка» (Рівень 3 — views/):
 * - 4 стани: closed (лапка Тосі), open (слово або картинка), matched (смарагдово-золоте сяйво + ⭐), mismatch (м'яке похитування)
 * - Картка — `<button type="button">`, а кнопка озвучення 🔊 — сусідній (не вкладений) `<button>` у `.memory-card-slot`
 *   (повна сумісність із Safari double-tap zoom guard у main.ts)
 * - Букварне фарбування голосних (#E11D48) і приголосних (#1D4ED8) + плавні HTML5 SVG складові дуги (без зовнішнього namespace)
 */

import { LevelRepository } from '../data/LevelRepository';
import { JuicySpring } from '../engine/JuicySpring';
import { MemoryCardEntity } from '../engine/MemoryGameEngine';

export interface MemoryCardViewCallbacks {
  onCardTap: (index: number) => void;
  onSpeakTap: (index: number) => void;
}

function getWordSizeClass(wordLength: number): string {
  if (wordLength <= 3) return 'len-short';
  if (wordLength === 4) return 'len-med';
  if (wordLength <= 6) return 'len-long';
  return 'len-extra';
}

function buildBukvarWordHtml(word: string): string {
  const chars = Array.from(word);
  return chars
    .map((ch, idx) => {
      const cls = LevelRepository.isVowel(ch) ? 'vowel' : 'consonant';
      return `<span class="memory-letter ${cls}" data-char-idx="${idx}">${ch}</span>`;
    })
    .join('');
}

function buildSyllableArcsSvg(word: string, isGold: boolean): string {
  const chars = Array.from(word);
  const n = chars.length;
  const spans = LevelRepository.computeUkrainianSyllableSpans(word);
  if (n === 0 || spans.length === 0) return '';

  const vbW = Math.max(120, n * 32);
  const vbH = 26;
  const unitW = vbW / n;
  const strokeColor = isGold ? '#F59E0B' : '#FB7185';
  const dotColor = isGold ? '#F59E0B' : '#94A3B8';

  const parts: string[] = [];
  for (let i = 0; i < spans.length; i++) {
    const [startIdx, endIdx] = spans[i];
    const x1 = startIdx * unitW + unitW * 0.16;
    const x2 = (endIdx + 1) * unitW - unitW * 0.16;
    const midX = (x1 + x2) * 0.5;
    const depthY = Math.min(vbH - 3, 15 + (endIdx - startIdx) * 2.5);
    parts.push(
      `<path class="memory-arc-path" data-span-idx="${i}" d="M ${x1.toFixed(1)} 4 Q ${midX.toFixed(1)} ${depthY.toFixed(1)} ${x2.toFixed(1)} 4" fill="none" stroke="${strokeColor}" stroke-width="4.2" stroke-linecap="round" />`
    );
    if (i < spans.length - 1) {
      const nextStart = spans[i + 1][0];
      const dotX = ((endIdx + 1) * unitW + nextStart * unitW) * 0.5;
      parts.push(`<circle cx="${dotX.toFixed(1)}" cy="8" r="2.8" fill="${dotColor}" />`);
    }
  }

  return `<svg class="memory-arcs-svg" viewBox="0 0 ${vbW} ${vbH}" aria-hidden="true">${parts.join('')}</svg>`;
}

export class MemoryCardView {
  readonly slotEl: HTMLDivElement;
  readonly cardBtn: HTMLButtonElement;
  readonly speakBtn: HTMLButtonElement | null;
  readonly index: number;
  readonly entity: MemoryCardEntity;

  private readonly arcsWrap: HTMLDivElement | null;
  private readonly letterEls: HTMLSpanElement[];
  private wobbleTimerId: number | null = null;

  constructor(entity: MemoryCardEntity, imageSrc: string, callbacks: MemoryCardViewCallbacks) {
    this.entity = entity;
    this.index = entity.index;

    const slot = document.createElement('div');
    slot.className = `memory-card-slot kind-${entity.kind}`;
    slot.dataset.cardIndex = String(entity.index);
    slot.dataset.pairId = entity.pairId;
    slot.dataset.cardKind = entity.kind;
    slot.setAttribute('data-card-index', String(entity.index));
    slot.setAttribute('data-pair-id', entity.pairId);
    slot.setAttribute('data-card-kind', entity.kind);
    this.slotEl = slot;

    const cardBtn = document.createElement('button');
    cardBtn.type = 'button';
    cardBtn.className = 'memory-card-btn state-closed';
    cardBtn.setAttribute('aria-label', `Картка ${entity.index + 1}`);
    cardBtn.setAttribute('aria-pressed', 'false');

    const frontContent =
      entity.kind === 'word'
        ? `
          <div class="memory-word-stack">
            <div class="memory-word-text ${getWordSizeClass(Array.from(entity.task.targetWord).length)}">
              ${buildBukvarWordHtml(entity.task.targetWord)}
            </div>
            <div class="memory-arcs-wrap">${buildSyllableArcsSvg(entity.task.targetWord, false)}</div>
          </div>
        `
        : `
          <div class="memory-image-wrap">
            <img class="memory-card-img" src="${imageSrc}" alt="" draggable="false" />
          </div>
        `;

    cardBtn.innerHTML = `
      <div class="memory-card-inner">
        <div class="memory-face memory-face-back">
          <div class="memory-back-pattern" aria-hidden="true">
            <svg class="memory-paw-svg" viewBox="0 0 80 80">
              <circle cx="40" cy="48" r="15" fill="#FEF3C7" />
              <circle cx="22" cy="30" r="7.5" fill="#FEF3C7" />
              <circle cx="34" cy="21" r="8" fill="#FEF3C7" />
              <circle cx="48" cy="21" r="8" fill="#FEF3C7" />
              <circle cx="59" cy="30" r="7.5" fill="#FEF3C7" />
            </svg>
          </div>
        </div>
        <div class="memory-face memory-face-front kind-${entity.kind}">
          ${frontContent}
          <span class="memory-match-badge" aria-hidden="true">★</span>
        </div>
      </div>
    `;

    slot.appendChild(cardBtn);
    this.cardBtn = cardBtn;
    this.arcsWrap = cardBtn.querySelector('.memory-arcs-wrap') as HTMLDivElement | null;
    this.letterEls = Array.from(cardBtn.querySelectorAll('.memory-letter')) as HTMLSpanElement[];

    if (entity.kind === 'word') {
      const speakBtn = document.createElement('button');
      speakBtn.type = 'button';
      speakBtn.className = 'memory-speak-btn';
      speakBtn.setAttribute('aria-label', `Озвучити слово ${entity.task.targetWord}`);
      speakBtn.textContent = '🔊';
      slot.appendChild(speakBtn);
      this.speakBtn = speakBtn;

      JuicySpring.attachSubtle(speakBtn, true);
      speakBtn.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        callbacks.onSpeakTap(this.index);
      });
    } else {
      this.speakBtn = null;
    }

    JuicySpring.attachSubtle(cardBtn, false);
    cardBtn.addEventListener('click', (e) => {
      e.preventDefault();
      callbacks.onCardTap(this.index);
    });
  }

  syncState(): void {
    const st = this.entity.state;
    this.cardBtn.classList.remove('state-closed', 'state-open', 'state-matched');
    this.cardBtn.classList.add(`state-${st}`);
    this.slotEl.classList.toggle('is-revealed', st !== 'closed');
    this.slotEl.classList.toggle('is-matched', st === 'matched');
    this.cardBtn.setAttribute('aria-pressed', st !== 'closed' ? 'true' : 'false');

    if (st === 'closed') {
      this.cardBtn.setAttribute('aria-label', `Закрита картка ${this.index + 1}`);
    } else if (this.entity.kind === 'word') {
      this.cardBtn.setAttribute('aria-label', `Слово ${this.entity.task.targetWord}`);
    } else {
      this.cardBtn.setAttribute('aria-label', `Картинка ${this.entity.task.targetWord}`);
    }

    if (this.arcsWrap && this.entity.kind === 'word') {
      this.arcsWrap.innerHTML = buildSyllableArcsSvg(this.entity.task.targetWord, st === 'matched');
    }
  }

  highlightCharRange(startIdx: number, endIdx: number): void {
    for (let i = 0; i < this.letterEls.length; i++) {
      const active = startIdx >= 0 && i >= startIdx && i <= endIdx;
      this.letterEls[i].classList.toggle('reading-active', active);
    }
  }

  clearHighlight(): void {
    this.highlightCharRange(-1, -1);
  }

  playMismatchWobble(): void {
    if (this.wobbleTimerId !== null) {
      window.clearTimeout(this.wobbleTimerId);
    }
    this.slotEl.classList.remove('is-wobble');
    void this.slotEl.offsetWidth;
    this.slotEl.classList.add('is-wobble');
    this.wobbleTimerId = window.setTimeout(() => {
      this.slotEl.classList.remove('is-wobble');
      this.wobbleTimerId = null;
    }, 360);
  }

  playMatchBounce(): void {
    JuicySpring.bounceJoyfully(this.cardBtn);
  }

  destroy(): void {
    if (this.wobbleTimerId !== null) {
      window.clearTimeout(this.wobbleTimerId);
      this.wobbleTimerId = null;
    }
  }
}
