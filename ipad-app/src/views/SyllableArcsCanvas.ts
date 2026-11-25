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
    this.canvas.style.width = '322px';
    this.canvas.style.height = '38px';
    this.canvas.style.display = 'block';
    this.canvas.style.pointerEvents = 'none';
  }

  private syncExactSlotsWidth(): number {
    const n = this.slotElements.length;
    if (n === 0) return 322;
    const firstRect = this.slotElements[0].getBoundingClientRect();
    const lastRect = this.slotElements[n - 1].getBoundingClientRect();
    const measured = Math.round(lastRect.right - firstRect.left);
    const slotW = n >= 6 ? 80 : n === 5 ? 90 : 98;
    const gapW = n >= 6 ? 10 : 14;
    const expected = n * slotW + (n - 1) * gapW;
    // Використовуємо точну ширину рядка слотів (щоб Retina canvas.width=w*2 ніколи не розширював shrink-to-fit wordBoard!)
    const exactW = measured >= expected * 0.7 && measured <= expected * 1.4 ? measured : expected;
    this.canvas.style.width = `${exactW}px`;
    return exactW;
  }

  configureWord(word: string, slotEls: HTMLElement[]): void {
    this.spans = LevelRepository.computeUkrainianSyllableSpans(word);
    this.slotElements = slotEls;
    this.filledFlags = slotEls.map(() => false);
    this.activeCharIndex = -1;
    this.celebrateAllGold = false;
    this.syncExactSlotsWidth();
    this.render();
  }

  updateSlotStates(filled: boolean[], activeCharIdx: number = -1, celebrateAll: boolean = false): void {
    this.filledFlags = filled.slice();
    this.activeCharIndex = activeCharIdx;
    this.celebrateAllGold = celebrateAll;
    this.render();
  }

  render(): void {
    if (this.slotElements.length === 0 || this.spans.length === 0) return;
    const exactW = this.syncExactSlotsWidth();
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas);
    if (!ctx || w <= 2 || h <= 2) return;

    ctx.clearRect(0, 0, w, h);

    const firstSlotLeft = this.slotElements[0].getBoundingClientRect().left;
    const n = this.slotElements.length;
    const slotW = n >= 5 ? 92 : 98;
    const slotBounds = this.slotElements.map((el, idx) => {
      const r = el.getBoundingClientRect();
      const measuredLeft = r.left - firstSlotLeft;
      const useMeasured = r.width > 10 && measuredLeft >= -2 && measuredLeft + r.width <= exactW + 8;
      const left = useMeasured ? measuredLeft : idx * (slotW + 14);
      const width = useMeasured ? r.width : slotW;
      return {
        left,
        right: left + width,
        center: left + width * 0.5,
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
