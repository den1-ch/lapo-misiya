/**
 * Українські складові дуги Букваря «SyllableArcsCanvas» (Retina @2x Canvas 2D) під комірками слова:
 * - Будує плавні дуги під кожним складом (`МА-МА`, `РИ-БА`, `ПО-ЇЗД`, `Ї-ЖАК`) та крапочки-розділювачі між ними
 * - Кольори станів:
 *   • #CBD5E1 (спокійний сріблясто-блакитний) — склад ще не заповнений
 *   • #FB7185 (теплий кораловий Букваря) — усі літери складу вже поставлені
 *   • #F59E0B + золоте сяйво #55FACC15 — активний склад під час проголошення літер та святкування слова!
 */

import { LevelRepository } from '../data/LevelRepository';
import { syncRetinaCanvas } from '../engine/JuicySpring';

export class SyllableArcsCanvas {
  readonly canvas: HTMLCanvasElement;

  private spans: Array<[number, number]> = [];
  private filledFlags: boolean[] = [];
  private activeCharIndex: number = -1;
  private celebrateAllGold: boolean = false;
  private slotElements: HTMLElement[] = [];

  constructor() {
    this.canvas = document.createElement('canvas');
    this.canvas.style.width = '100%';
    this.canvas.style.height = '38px';
    this.canvas.style.display = 'block';
    this.canvas.style.pointerEvents = 'none';
  }

  configureWord(word: string, slotEls: HTMLElement[]): void {
    this.spans = LevelRepository.computeUkrainianSyllableSpans(word);
    this.slotElements = slotEls;
    this.filledFlags = slotEls.map(() => false);
    this.activeCharIndex = -1;
    this.celebrateAllGold = false;
    this.render();
  }

  updateSlotStates(filled: boolean[], activeCharIdx: number = -1, celebrateAll: boolean = false): void {
    this.filledFlags = filled.slice();
    this.activeCharIndex = activeCharIdx;
    this.celebrateAllGold = celebrateAll;
    this.render();
  }

  render(): void {
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas);
    if (!ctx || w <= 2 || h <= 2 || this.slotElements.length === 0 || this.spans.length === 0) return;

    ctx.clearRect(0, 0, w, h);

    const canvasRect = this.canvas.getBoundingClientRect();
    const slotBounds = this.slotElements.map((el) => {
      const r = el.getBoundingClientRect();
      return {
        left: r.left - canvasRect.left,
        right: r.right - canvasRect.left,
        center: r.left - canvasRect.left + r.width * 0.5,
      };
    });

    ctx.lineCap = 'round';

    for (let sIdx = 0; sIdx < this.spans.length; sIdx++) {
      const [startIdx, endIdx] = this.spans[sIdx];
      if (!slotBounds[startIdx] || !slotBounds[endIdx]) continue;

      const x1 = slotBounds[startIdx].left + 10;
      const x2 = slotBounds[endIdx].right - 10;
      const midX = (x1 + x2) * 0.5;
      const topY = 5;
      const depthY = Math.min(h - 5, 19 + (endIdx - startIdx) * 3.5);

      let allFilled = true;
      for (let k = startIdx; k <= endIdx; k++) {
        if (!this.filledFlags[k]) {
          allFilled = false;
          break;
        }
      }

      const isActiveReading =
        this.celebrateAllGold || (this.activeCharIndex >= startIdx && this.activeCharIndex <= endIdx);

      if (isActiveReading) {
        ctx.save();
        ctx.strokeStyle = 'rgba(250, 204, 21, 0.48)';
        ctx.lineWidth = 11;
        ctx.beginPath();
        ctx.moveTo(x1, topY);
        ctx.quadraticCurveTo(midX, depthY, x2, topY);
        ctx.stroke();
        ctx.restore();
      }

      ctx.strokeStyle = isActiveReading ? '#F59E0B' : allFilled ? '#FB7185' : '#CBD5E1';
      ctx.lineWidth = isActiveReading ? 5.5 : 4.5;
      ctx.beginPath();
      ctx.moveTo(x1, topY);
      ctx.quadraticCurveTo(midX, depthY, x2, topY);
      ctx.stroke();

      // Крапочка-розділювач між сусідніми складами
      if (sIdx < this.spans.length - 1) {
        const nextStart = this.spans[sIdx + 1][0];
        if (slotBounds[nextStart]) {
          const dotX = (slotBounds[endIdx].right + slotBounds[nextStart].left) * 0.5;
          ctx.fillStyle = isActiveReading ? '#F59E0B' : '#94A3B8';
          ctx.beginPath();
          ctx.arc(dotX, 9, 4, 0, Math.PI * 2);
          ctx.fill();
        }
      }
    }
  }
}
