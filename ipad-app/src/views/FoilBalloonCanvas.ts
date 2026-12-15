/**
 * Глянцева 3D фольгована кулька «FoilBalloonCanvas» (Retina @2x Canvas 2D) для iPad Pro 10.5":
 * - 5 святкових фігурних форм: СЕРДЕЧКО, ЗІРОЧКА, КОШЕНЯ, ВЕДМЕЖА, СОНЕЧКО
 * - 5 триступеневих металевих градієнтних палітр + об'ємний віконний блік фольги
 * - Хвиляста ниточка знизу та надчіткий напис складу/слова шрифтом SF Pro Rounded Bold
 */

import { syncRetinaCanvas } from '../engine/JuicySpring';

export const FoilShape = {
  HEART: 'HEART',
  STAR: 'STAR',
  KITTY: 'KITTY',
  BEAR: 'BEAR',
  SUN: 'SUN',
} as const;

export type FoilShapeValue = (typeof FoilShape)[keyof typeof FoilShape];

export interface FoilPalette {
  light: string;
  mid: string;
  deep: string;
}

export const FOIL_SHAPES_LIST: FoilShapeValue[] = [
  FoilShape.HEART,
  FoilShape.STAR,
  FoilShape.KITTY,
  FoilShape.BEAR,
  FoilShape.SUN,
];

export const FOIL_PALETTES: FoilPalette[] = [
  { light: '#FDA4AF', mid: '#F43F5E', deep: '#9F1239' }, // Коралова троянда
  { light: '#93C5FD', mid: '#2563EB', deep: '#1E3A8A' }, // Сапфірове небо
  { light: '#FEF08A', mid: '#F59E0B', deep: '#92400E' }, // Сонячне золото
  { light: '#6EE7B7', mid: '#10B981', deep: '#065F46' }, // М'ятний смарагд
  { light: '#DDD6FE', mid: '#8B5CF6', deep: '#4C1D95' }, // Фіалкова ягідка
];

export class FoilBalloonCanvas {
  readonly rootEl: HTMLButtonElement;
  readonly canvas: HTMLCanvasElement;

  private readonly widthPt: number;
  private readonly heightPt: number;
  private labelText: string = 'МА';
  private shape: FoilShapeValue = FoilShape.HEART;
  private palette: FoilPalette = FOIL_PALETTES[0];
  private hintHalo: boolean = false;
  private stringPhase: number = 0;

  constructor(widthPt: number = 206, heightPt: number = 252) {
    this.widthPt = widthPt;
    this.heightPt = heightPt;
    this.rootEl = document.createElement('button');
    this.rootEl.style.position = 'absolute';
    this.rootEl.style.width = `${widthPt}px`;
    this.rootEl.style.height = `${heightPt}px`;
    this.rootEl.style.padding = '0';
    this.rootEl.style.background = 'none';
    this.rootEl.style.border = 'none';
    this.rootEl.style.willChange = 'transform, opacity';
    this.rootEl.style.touchAction = 'none';

    this.canvas = document.createElement('canvas');
    this.canvas.style.width = '100%';
    this.canvas.style.height = '100%';
    this.canvas.style.display = 'block';
    this.canvas.style.pointerEvents = 'none';
    this.rootEl.appendChild(this.canvas);
  }

  configure(text: string, shape: FoilShapeValue, palette: FoilPalette): void {
    this.labelText = text;
    this.shape = shape;
    this.palette = palette;
    this.hintHalo = false;
    this.render();
  }

  getPaletteMidColor(): string {
    return this.palette.mid;
  }

  setHintHalo(enabled: boolean): void {
    if (this.hintHalo !== enabled) {
      this.hintHalo = enabled;
      this.render();
    }
  }

  updateStringPhase(phase: number): void {
    this.stringPhase = phase;
    this.render();
  }

  render(): void {
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas, this.widthPt, this.heightPt);
    if (!ctx || w <= 2 || h <= 2) return;

    ctx.clearRect(0, 0, w, h);

    const cx = w * 0.5;
    const cy = h * 0.41;
    const r = Math.min(w * 0.41, h * 0.34);

    // 1. Хвиляста шовкова ниточка знизу кульки
    const knotY = cy + r * 0.98;
    const sway = Math.sin(this.stringPhase) * 9;
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.88)';
    ctx.lineWidth = 3;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(cx, knotY + 6);
    ctx.bezierCurveTo(cx + sway, knotY + 26, cx - sway, knotY + 46, cx + sway * 0.5, h - 6);
    ctx.stroke();

    // Вузол фольги під кулькою
    ctx.fillStyle = this.palette.deep;
    ctx.beginPath();
    ctx.moveTo(cx - 8, knotY + 9);
    ctx.lineTo(cx + 8, knotY + 9);
    ctx.lineTo(cx, knotY - 2);
    ctx.closePath();
    ctx.fill();

    // Золоте сяйво розумної підказки (якщо дитина вагається)
    if (this.hintHalo) {
      ctx.save();
      ctx.fillStyle = 'rgba(254, 240, 138, 0.45)';
      ctx.beginPath();
      ctx.arc(cx, cy, r * 1.18, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }

    // 2. Тіло 3D-фольгованої кульки з радіальним металевим градієнтом
    const grad = ctx.createRadialGradient(cx - r * 0.32, cy - r * 0.35, r * 0.12, cx, cy, r * 1.12);
    grad.addColorStop(0, this.palette.light);
    grad.addColorStop(0.56, this.palette.mid);
    grad.addColorStop(1, this.palette.deep);

    ctx.save();
    this.traceShapePath(ctx, cx, cy, r);
    ctx.fillStyle = grad;
    ctx.shadowColor = 'rgba(12, 74, 110, 0.22)';
    ctx.shadowBlur = 14;
    ctx.shadowOffsetY = 7;
    ctx.fill();
    ctx.shadowColor = 'transparent';

    // Металевий шов фольги по краю
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.68)';
    ctx.lineWidth = 3.2;
    ctx.stroke();

    // Глянцевий блік фольги зверху зліва
    ctx.clip();
    ctx.fillStyle = 'rgba(255, 255, 255, 0.36)';
    ctx.beginPath();
    ctx.ellipse(cx - r * 0.34, cy - r * 0.34, r * 0.28, r * 0.15, -0.55, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = 'rgba(255, 255, 255, 0.55)';
    ctx.beginPath();
    ctx.arc(cx - r * 0.46, cy - r * 0.16, r * 0.065, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    // 3. Чіткий напис складу або слова по центру кульки
    const charCount = Array.from(this.labelText).length;
    const fontSize = charCount <= 2 ? Math.round(r * 0.68) : charCount === 3 ? Math.round(r * 0.54) : Math.round(r * 0.44);
    const textY = this.shape === FoilShape.HEART ? cy - r * 0.04 : cy + r * 0.03;

    ctx.save();
    ctx.font = `800 ${fontSize}px ui-rounded, "SF Pro Rounded", -apple-system, sans-serif`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.lineJoin = 'round';
    ctx.strokeStyle = this.palette.deep;
    ctx.lineWidth = 6.5;
    ctx.strokeText(this.labelText, cx, textY);
    ctx.fillStyle = '#FFFFFF';
    ctx.fillText(this.labelText, cx, textY);
    ctx.restore();
  }

  private traceShapePath(ctx: CanvasRenderingContext2D, cx: number, cy: number, r: number): void {
    ctx.beginPath();
    if (this.shape === FoilShape.HEART) {
      const topY = cy - r * 0.36;
      ctx.moveTo(cx, cy + r * 0.94);
      ctx.bezierCurveTo(cx - r * 1.24, cy + r * 0.22, cx - r * 1.05, cy - r * 0.95, cx, topY);
      ctx.bezierCurveTo(cx + r * 1.05, cy - r * 0.95, cx + r * 1.24, cy + r * 0.22, cx, cy + r * 0.94);
      ctx.closePath();
    } else if (this.shape === FoilShape.STAR) {
      // Пухка дитяча 5-променева фольгована зірка з округленими кутами
      const pts = 10;
      const outer = r * 1.06;
      const inner = r * 0.64;
      const coords: Array<{ x: number; y: number }> = [];
      for (let i = 0; i < pts; i++) {
        const ang = -Math.PI / 2 + (i * Math.PI) / 5;
        const rad = i % 2 === 0 ? outer : inner;
        coords.push({ x: cx + Math.cos(ang) * rad, y: cy + Math.sin(ang) * rad });
      }
      const mid0x = (coords[pts - 1].x + coords[0].x) * 0.5;
      const mid0y = (coords[pts - 1].y + coords[0].y) * 0.5;
      ctx.moveTo(mid0x, mid0y);
      for (let i = 0; i < pts; i++) {
        const curr = coords[i];
        const next = coords[(i + 1) % pts];
        ctx.quadraticCurveTo(curr.x, curr.y, (curr.x + next.x) * 0.5, (curr.y + next.y) * 0.5);
      }
      ctx.closePath();
    } else if (this.shape === FoilShape.KITTY) {
      // Кругла мордочка з гостренькими котячими вушками зверху
      ctx.arc(cx, cy + r * 0.06, r * 0.88, 0.15 * Math.PI, 0.85 * Math.PI, false);
      ctx.quadraticCurveTo(cx - r * 0.95, cy - r * 0.25, cx - r * 0.72, cy - r * 0.92);
      ctx.quadraticCurveTo(cx - r * 0.34, cy - r * 0.74, cx - r * 0.22, cy - r * 0.76);
      ctx.quadraticCurveTo(cx, cy - r * 0.82, cx + r * 0.22, cy - r * 0.76);
      ctx.quadraticCurveTo(cx + r * 0.34, cy - r * 0.74, cx + r * 0.72, cy - r * 0.92);
      ctx.quadraticCurveTo(cx + r * 0.95, cy - r * 0.25, cx + Math.cos(0.15 * Math.PI) * r * 0.88, cy + r * 0.06 + Math.sin(0.15 * Math.PI) * r * 0.88);
      ctx.closePath();
    } else if (this.shape === FoilShape.BEAR) {
      // Кругла кулька з пухкими круглими вушками ведмедика
      const mainR = r * 0.86;
      const earR = r * 0.34;
      // Об'єднаний контур через дуги
      ctx.arc(cx - mainR * 0.65, cy - mainR * 0.68, earR, Math.PI * 0.75, Math.PI * 1.95);
      ctx.arc(cx, cy + r * 0.05, mainR, -Math.PI * 0.68, -Math.PI * 0.32);
      ctx.arc(cx + mainR * 0.65, cy - mainR * 0.68, earR, -Math.PI * 0.95, Math.PI * 0.25);
      ctx.arc(cx, cy + r * 0.05, mainR, -Math.PI * 0.12, Math.PI * 1.12);
      ctx.closePath();
    } else {
      // SUN — хвилясте фольговане сонечко з 12 пелюстками
      const waves = 24;
      const coords: Array<{ x: number; y: number }> = [];
      for (let i = 0; i < waves; i++) {
        const ang = (i * Math.PI * 2) / waves;
        const rad = i % 2 === 0 ? r * 1.02 : r * 0.86;
        coords.push({ x: cx + Math.cos(ang) * rad, y: cy + Math.sin(ang) * rad });
      }
      ctx.moveTo((coords[waves - 1].x + coords[0].x) * 0.5, (coords[waves - 1].y + coords[0].y) * 0.5);
      for (let i = 0; i < waves; i++) {
        const curr = coords[i];
        const next = coords[(i + 1) % waves];
        ctx.quadraticCurveTo(curr.x, curr.y, (curr.x + next.x) * 0.5, (curr.y + next.y) * 0.5);
      }
      ctx.closePath();
    }
  }
}
