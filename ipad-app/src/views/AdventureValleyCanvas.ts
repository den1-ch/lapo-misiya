/**
 * Жива панорама «Казкова Долина Пригод» (120Hz ProMotion Canvas 2D) для головного екрана iPad Pro 10.5":
 * - Автоматичний та ручний час доби (🌅 Ранок / ☀️ День / 🌙 Вечір)
 * - Хмаринки, веселка, сонечко або місяць і мерехтливі зорі
 * - Три плани пагорбів, вітряк на далекому пагорбі та затишна хатинка з соняшником
 * - Річка Складів із хвильками та звивиста золота Стежка Пригод
 * - Денні метелики й вечірні світлячки
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

export const ValleyTimeOfDay = {
  MORNING: 'MORNING',
  DAY: 'DAY',
  EVENING: 'EVENING',
} as const;

export type ValleyTimeOfDayValue = (typeof ValleyTimeOfDay)[keyof typeof ValleyTimeOfDay];

const STAR_COORDS: Array<[number, number, number]> = [
  [0.08, 0.08, 2.5], [0.16, 0.14, 1.8], [0.24, 0.06, 2.8], [0.33, 0.16, 2.0],
  [0.42, 0.09, 2.4], [0.51, 0.18, 1.7], [0.59, 0.07, 2.7], [0.67, 0.15, 2.1],
  [0.74, 0.08, 1.9], [0.81, 0.19, 2.3], [0.93, 0.11, 2.5], [0.12, 0.23, 1.9],
  [0.29, 0.24, 2.2], [0.47, 0.25, 1.8], [0.64, 0.24, 2.4], [0.78, 0.26, 1.7],
];

const FLOWER_SPOTS: Array<[number, number, string]> = [
  [0.07, 0.77, '#FB7185'],
  [0.14, 0.89, '#FACC15'],
  [0.26, 0.67, '#FFFFFF'],
  [0.41, 0.93, '#FB7185'],
  [0.57, 0.64, '#FACC15'],
  [0.73, 0.91, '#FFFFFF'],
  [0.86, 0.72, '#FB7185'],
  [0.93, 0.87, '#FACC15'],
];

const RAINBOW_COLORS = [
  'rgba(251, 113, 133, 0.25)',
  'rgba(251, 191, 36, 0.25)',
  'rgba(74, 222, 128, 0.24)',
  'rgba(56, 189, 248, 0.24)',
  'rgba(167, 139, 250, 0.22)',
];

export class AdventureValleyCanvas {
  readonly canvas: HTMLCanvasElement;
  private timeOfDay: ValleyTimeOfDayValue;
  private phaseSec: number = 0;
  private unsubscribe: (() => void) | null = null;

  constructor() {
    this.canvas = document.createElement('canvas');
    this.canvas.className = 'scene-canvas-bg';
    this.timeOfDay = AdventureValleyCanvas.detectAutoTimeOfDay();
  }

  static detectAutoTimeOfDay(): ValleyTimeOfDayValue {
    const hour = new Date().getHours();
    if (hour >= 6 && hour < 11) return ValleyTimeOfDay.MORNING;
    if (hour >= 11 && hour < 18) return ValleyTimeOfDay.DAY;
    return ValleyTimeOfDay.EVENING;
  }

  getTimeOfDay(): ValleyTimeOfDayValue {
    return this.timeOfDay;
  }

  cycleTimeOfDay(): ValleyTimeOfDayValue {
    if (this.timeOfDay === ValleyTimeOfDay.MORNING) {
      this.timeOfDay = ValleyTimeOfDay.DAY;
    } else if (this.timeOfDay === ValleyTimeOfDay.DAY) {
      this.timeOfDay = ValleyTimeOfDay.EVENING;
    } else {
      this.timeOfDay = ValleyTimeOfDay.MORNING;
    }
    this.render();
    return this.timeOfDay;
  }

  getTimeOfDayLabel(): string {
    if (this.timeOfDay === ValleyTimeOfDay.MORNING) return '🌅 Ранок';
    if (this.timeOfDay === ValleyTimeOfDay.DAY) return '☀️ День';
    return '🌙 Вечір';
  }

  mount(parent: HTMLElement): void {
    parent.prepend(this.canvas);
    if (!this.unsubscribe) {
      this.unsubscribe = proMotionLoop.subscribe((dt) => {
        if (!this.canvas.isConnected) return true;
        this.phaseSec += dt;
        this.render();
        return true;
      });
    }
    this.render();
  }

  destroy(): void {
    if (this.unsubscribe) {
      this.unsubscribe();
      this.unsubscribe = null;
    }
    this.canvas.remove();
  }

  private render(): void {
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas);
    if (!ctx || w <= 2 || h <= 2) return;

    const t = this.phaseSec;

    // 1. Градієнт неба за часом доби
    const skyGrad = ctx.createLinearGradient(0, 0, 0, h * 0.65);
    if (this.timeOfDay === ValleyTimeOfDay.MORNING) {
      skyGrad.addColorStop(0, '#FDA4AF');
      skyGrad.addColorStop(0.48, '#FDE68A');
      skyGrad.addColorStop(1, '#BAE6FD');
    } else if (this.timeOfDay === ValleyTimeOfDay.DAY) {
      skyGrad.addColorStop(0, '#38BDF8');
      skyGrad.addColorStop(0.55, '#7DD3FC');
      skyGrad.addColorStop(1, '#E0F2FE');
    } else {
      skyGrad.addColorStop(0, '#1E1B4B');
      skyGrad.addColorStop(0.55, '#312E81');
      skyGrad.addColorStop(1, '#4C1D95');
    }
    ctx.fillStyle = skyGrad;
    ctx.fillRect(0, 0, w, h);

    // 2. Світила, веселка (вдень) або зорі й півмісяць (увечері)
    if (this.timeOfDay === ValleyTimeOfDay.EVENING) {
      this.drawEveningStarsAndMoon(ctx, w, h, t);
    } else {
      if (this.timeOfDay === ValleyTimeOfDay.DAY) {
        this.drawRainbow(ctx, w, h);
      }
      this.drawSun(ctx, w, h, t);
    }

    // 3. Пухнасті хмаринки
    this.drawClouds(ctx, w, h, t);

    // 4. Далекі, середні й передні пагорби + вітряк та хатинка з соняшником
    this.drawHillsAndLandmarks(ctx, w, h, t);

    // 5. Річка Складів та золота Стежка Пригод
    this.drawRiverAndAdventureTrail(ctx, w, h, t);

    // 6. Квіти на галявині + метелики або вечірні світлячки
    this.drawMeadowFlowers(ctx, w, h);
    if (this.timeOfDay === ValleyTimeOfDay.EVENING) {
      this.drawFireflies(ctx, w, h, t);
    } else {
      this.drawButterflies(ctx, w, h, t);
    }
  }

  private drawSun(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    const sunX = this.timeOfDay === ValleyTimeOfDay.MORNING ? w * 0.17 : w * 0.85;
    const sunY = this.timeOfDay === ValleyTimeOfDay.MORNING ? h * 0.24 : h * 0.15;
    const baseR = Math.min(w, h) * 0.062;
    const pulse = 1 + Math.sin(t * 2.2) * 0.07;

    ctx.fillStyle = 'rgba(254, 240, 138, 0.30)';
    ctx.beginPath();
    ctx.arc(sunX, sunY, baseR * 1.72 * pulse, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = 'rgba(253, 224, 71, 0.45)';
    ctx.beginPath();
    ctx.arc(sunX, sunY, baseR * 1.32 * pulse, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = this.timeOfDay === ValleyTimeOfDay.MORNING ? '#FB923C' : '#FACC15';
    ctx.beginPath();
    ctx.arc(sunX, sunY, baseR, 0, Math.PI * 2);
    ctx.fill();
  }

  private drawRainbow(ctx: CanvasRenderingContext2D, w: number, h: number): void {
    const cx = w * 0.5;
    const cy = h * 0.56;
    let radius = Math.min(w, h) * 0.45;
    const strokeW = Math.max(6, h * 0.013);

    ctx.save();
    ctx.lineWidth = strokeW;
    ctx.lineCap = 'round';
    for (const color of RAINBOW_COLORS) {
      ctx.strokeStyle = color;
      ctx.beginPath();
      ctx.arc(cx, cy, radius, Math.PI * 1.07, Math.PI * 1.93);
      ctx.stroke();
      radius -= strokeW * 0.94;
    }
    ctx.restore();
  }

  private drawEveningStarsAndMoon(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    for (let i = 0; i < STAR_COORDS.length; i++) {
      const [rx, ry, rBase] = STAR_COORDS[i];
      const twinkle = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * 2.8 + i * 1.3));
      ctx.fillStyle = `rgba(254, 249, 195, ${twinkle.toFixed(3)})`;
      ctx.beginPath();
      ctx.arc(w * rx, h * ry, rBase * (w / 1000 + 0.5), 0, Math.PI * 2);
      ctx.fill();
    }

    // Золотий півмісяць через offscreen-виріз або дуговий контур (без артефактів прозорості)
    const moonX = w * 0.85;
    const moonY = h * 0.15;
    const moonR = Math.min(w, h) * 0.052;

    ctx.save();
    ctx.fillStyle = 'rgba(254, 240, 138, 0.22)';
    ctx.beginPath();
    ctx.arc(moonX, moonY, moonR * 1.65, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#FEF08A';
    ctx.beginPath();
    ctx.arc(moonX, moonY, moonR, 0.45, Math.PI * 2 - 0.45, false);
    ctx.quadraticCurveTo(moonX - moonR * 0.35, moonY, moonX + Math.cos(0.45) * moonR, moonY + Math.sin(0.45) * moonR);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
  }

  private drawClouds(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    const cloudFill =
      this.timeOfDay === ValleyTimeOfDay.EVENING
        ? 'rgba(199, 210, 254, 0.22)'
        : this.timeOfDay === ValleyTimeOfDay.MORNING
          ? 'rgba(255, 247, 237, 0.86)'
          : 'rgba(255, 255, 255, 0.88)';

    const span = w + 320;
    const c1x = ((t * 15) % span) - 160;
    const c2x = ((t * 10 + span * 0.44) % span) - 160;
    const c3x = ((t * 12.5 + span * 0.78) % span) - 160;

    this.drawSingleCloud(ctx, c1x, h * 0.14, h * 0.044, cloudFill);
    this.drawSingleCloud(ctx, c2x, h * 0.22, h * 0.036, cloudFill);
    this.drawSingleCloud(ctx, c3x, h * 0.11, h * 0.032, cloudFill);
  }

  private drawSingleCloud(ctx: CanvasRenderingContext2D, cx: number, cy: number, r: number, fill: string): void {
    ctx.fillStyle = fill;
    ctx.beginPath();
    ctx.arc(cx, cy, r, 0, Math.PI * 2);
    ctx.arc(cx - r * 0.88, cy + r * 0.18, r * 0.75, 0, Math.PI * 2);
    ctx.arc(cx + r * 0.92, cy + r * 0.16, r * 0.78, 0, Math.PI * 2);
    ctx.fill();
  }

  private drawHillsAndLandmarks(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    const evening = this.timeOfDay === ValleyTimeOfDay.EVENING;

    // Далекий пагорб
    ctx.fillStyle = evening ? '#1E3A5F' : '#86EFAC';
    ctx.beginPath();
    ctx.moveTo(0, h * 0.50);
    ctx.quadraticCurveTo(w * 0.26, h * 0.34, w * 0.56, h * 0.46);
    ctx.quadraticCurveTo(w * 0.82, h * 0.35, w, h * 0.45);
    ctx.lineTo(w, h);
    ctx.lineTo(0, h);
    ctx.closePath();
    ctx.fill();

    // Вітряк на далекому правому пагорбі (плавно крутиться на 120Hz)
    this.drawWindmill(ctx, w * 0.79, h * 0.39, h * 0.068, t);

    // Затишна хатинка й соняшник на лівому пагорбі
    this.drawCottageAndSunflower(ctx, w * 0.20, h * 0.41, h * 0.056, t);

    // Середній смарагдовий пагорб
    ctx.fillStyle = evening ? '#065F46' : '#4ADE80';
    ctx.beginPath();
    ctx.moveTo(0, h * 0.57);
    ctx.quadraticCurveTo(w * 0.34, h * 0.45, w * 0.68, h * 0.58);
    ctx.quadraticCurveTo(w * 0.88, h * 0.51, w, h * 0.56);
    ctx.lineTo(w, h);
    ctx.lineTo(0, h);
    ctx.closePath();
    ctx.fill();

    // Передня сонячна галявина
    const meadowGrad = ctx.createLinearGradient(0, h * 0.56, 0, h);
    if (evening) {
      meadowGrad.addColorStop(0, '#047857');
      meadowGrad.addColorStop(1, '#064E3B');
    } else {
      meadowGrad.addColorStop(0, '#22C55E');
      meadowGrad.addColorStop(1, '#16A34A');
    }
    ctx.fillStyle = meadowGrad;
    ctx.beginPath();
    ctx.moveTo(0, h * 0.64);
    ctx.quadraticCurveTo(w * 0.46, h * 0.56, w, h * 0.65);
    ctx.lineTo(w, h);
    ctx.lineTo(0, h);
    ctx.closePath();
    ctx.fill();
  }

  private drawWindmill(ctx: CanvasRenderingContext2D, cx: number, baseY: number, size: number, t: number): void {
    const evening = this.timeOfDay === ValleyTimeOfDay.EVENING;

    ctx.fillStyle = evening ? '#CBD5E1' : '#FFFBEB';
    ctx.beginPath();
    ctx.moveTo(cx - size * 0.26, baseY);
    ctx.lineTo(cx - size * 0.15, baseY - size);
    ctx.lineTo(cx + size * 0.15, baseY - size);
    ctx.lineTo(cx + size * 0.26, baseY);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = '#EF4444';
    ctx.beginPath();
    ctx.moveTo(cx - size * 0.21, baseY - size);
    ctx.lineTo(cx, baseY - size * 1.32);
    ctx.lineTo(cx + size * 0.21, baseY - size);
    ctx.closePath();
    ctx.fill();

    const hubY = baseY - size * 0.84;
    const rotRad = ((t * 36) % 360) * (Math.PI / 180);
    ctx.save();
    ctx.translate(cx, hubY);
    ctx.rotate(rotRad);
    ctx.strokeStyle = '#92400E';
    ctx.lineWidth = Math.max(2.6, size * 0.08);
    ctx.lineCap = 'round';
    for (let i = 0; i < 4; i++) {
      ctx.rotate(Math.PI / 2);
      ctx.beginPath();
      ctx.moveTo(0, 0);
      ctx.lineTo(0, -size * 0.76);
      ctx.stroke();
    }
    ctx.fillStyle = '#FACC15';
    ctx.beginPath();
    ctx.arc(0, 0, size * 0.10, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }

  private drawCottageAndSunflower(
    ctx: CanvasRenderingContext2D,
    cx: number,
    baseY: number,
    size: number,
    t: number
  ): void {
    const evening = this.timeOfDay === ValleyTimeOfDay.EVENING;

    // Стіни хатинки
    ctx.fillStyle = evening ? '#E2E8F0' : '#FEF3C7';
    ctx.beginPath();
    ctx.roundRect(cx - size * 0.45, baseY - size * 0.65, size * 0.9, size * 0.65, 5);
    ctx.fill();

    // Черепичний дах
    ctx.fillStyle = '#FB7185';
    ctx.beginPath();
    ctx.moveTo(cx - size * 0.58, baseY - size * 0.62);
    ctx.lineTo(cx, baseY - size * 1.12);
    ctx.lineTo(cx + size * 0.58, baseY - size * 0.62);
    ctx.closePath();
    ctx.fill();

    // Віконечко (увечері світиться теплим затишним вогником!)
    ctx.fillStyle = evening ? '#FDE047' : '#38BDF8';
    ctx.beginPath();
    ctx.roundRect(cx - size * 0.16, baseY - size * 0.46, size * 0.32, size * 0.26, 3);
    ctx.fill();
    if (evening) {
      ctx.fillStyle = 'rgba(253, 224, 71, 0.35)';
      ctx.beginPath();
      ctx.arc(cx, baseY - size * 0.33, size * 0.36, 0, Math.PI * 2);
      ctx.fill();
    }

    // Соняшник поруч із хатинкою (погойдується на вітрі)
    const sway = Math.sin(t * 2.4) * (size * 0.08);
    const sX = cx + size * 0.74;
    ctx.strokeStyle = '#15803D';
    ctx.lineWidth = Math.max(2.4, size * 0.08);
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(sX, baseY);
    ctx.lineTo(sX + sway, baseY - size * 0.72);
    ctx.stroke();

    ctx.fillStyle = '#FACC15';
    ctx.beginPath();
    ctx.arc(sX + sway, baseY - size * 0.74, size * 0.21, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#78350F';
    ctx.beginPath();
    ctx.arc(sX + sway, baseY - size * 0.74, size * 0.095, 0, Math.PI * 2);
    ctx.fill();
  }

  private drawRiverAndAdventureTrail(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    const evening = this.timeOfDay === ValleyTimeOfDay.EVENING;

    // Річка Складів
    ctx.save();
    ctx.lineCap = 'round';
    ctx.strokeStyle = 'rgba(186, 230, 253, 0.62)';
    ctx.lineWidth = Math.max(24, h * 0.056);
    ctx.beginPath();
    ctx.moveTo(-20, h * 0.61);
    ctx.bezierCurveTo(w * 0.28, h * 0.54, w * 0.45, h * 0.73, w + 20, h * 0.62);
    ctx.stroke();

    ctx.strokeStyle = evening ? '#0284C7' : '#38BDF8';
    ctx.lineWidth = Math.max(18, h * 0.043);
    ctx.beginPath();
    ctx.moveTo(-20, h * 0.61);
    ctx.bezierCurveTo(w * 0.28, h * 0.54, w * 0.45, h * 0.73, w + 20, h * 0.62);
    ctx.stroke();

    // Мерехтливі відблиски на воді
    const shift = ((t * 28) % 90);
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.55)';
    ctx.lineWidth = 2.6;
    for (let x = shift - 60; x < w; x += 115) {
      const ratio = x / w;
      const ry = h * (0.60 + 0.04 * Math.sin(ratio * Math.PI * 2));
      ctx.beginPath();
      ctx.moveTo(x, ry);
      ctx.lineTo(x + 26, ry);
      ctx.stroke();
    }
    ctx.restore();

    // Звивиста золота Стежка Пригод між станціями
    ctx.save();
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';

    const buildTrail = (): void => {
      ctx.beginPath();
      ctx.moveTo(w * 0.15, h * 0.43);
      ctx.quadraticCurveTo(w * 0.34, h * 0.34, w * 0.50, h * 0.44);
      ctx.quadraticCurveTo(w * 0.68, h * 0.53, w * 0.84, h * 0.43);
      ctx.quadraticCurveTo(w * 0.90, h * 0.66, w * 0.68, h * 0.79);
      ctx.quadraticCurveTo(w * 0.50, h * 0.87, w * 0.32, h * 0.79);
    };

    ctx.strokeStyle = 'rgba(255, 255, 255, 0.58)';
    ctx.lineWidth = Math.max(20, h * 0.038);
    buildTrail();
    ctx.stroke();

    ctx.strokeStyle = evening ? '#D97706' : '#FDE68A';
    ctx.lineWidth = Math.max(14, h * 0.027);
    buildTrail();
    ctx.stroke();

    ctx.strokeStyle = '#FFFBEB';
    ctx.lineWidth = 3.2;
    ctx.setLineDash([12, 12]);
    ctx.lineDashOffset = -(t * 18) % 24;
    buildTrail();
    ctx.stroke();
    ctx.restore();
  }

  private drawMeadowFlowers(ctx: CanvasRenderingContext2D, w: number, h: number): void {
    for (const [fx, fy, petalColor] of FLOWER_SPOTS) {
      const cx = w * fx;
      const cy = h * fy;
      ctx.fillStyle = petalColor;
      for (let p = 0; p < 5; p++) {
        const a = (p * Math.PI * 2) / 5;
        ctx.beginPath();
        ctx.arc(cx + Math.cos(a) * 4.5, cy + Math.sin(a) * 4.5, 3.2, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.fillStyle = '#FEF08A';
      ctx.beginPath();
      ctx.arc(cx, cy, 2.5, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  private drawButterflies(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    const colors = ['#F472B6', '#FACC15', '#38BDF8'];
    for (let i = 0; i < 3; i++) {
      const bx = w * (0.20 + 0.30 * i) + Math.sin(t * 1.4 + i * 2.1) * 34;
      const by = h * (0.50 + 0.09 * (i % 2)) + Math.cos(t * 2.1 + i) * 16;
      const wingW = 3.2 + 5.2 * Math.abs(Math.sin(t * 11 + i));

      ctx.fillStyle = colors[i];
      ctx.beginPath();
      ctx.ellipse(bx - wingW * 0.7, by, wingW, 5.2, -0.2, 0, Math.PI * 2);
      ctx.ellipse(bx + wingW * 0.7, by, wingW, 5.2, 0.2, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  private drawFireflies(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    for (let i = 0; i < 10; i++) {
      const fx = w * (0.08 + 0.092 * i) + Math.sin(t * 1.5 + i * 1.7) * 20;
      const fy = h * (0.54 + 0.038 * (i % 4)) + Math.cos(t * 1.9 + i) * 13;
      const glow = 0.3 + 0.7 * (0.5 + 0.5 * Math.sin(t * 3.8 + i * 1.9));

      ctx.fillStyle = `rgba(253, 224, 71, ${(glow * 0.34).toFixed(3)})`;
      ctx.beginPath();
      ctx.arc(fx, fy, 10, 0, Math.PI * 2);
      ctx.fill();

      ctx.fillStyle = `rgba(254, 240, 138, ${glow.toFixed(3)})`;
      ctx.beginPath();
      ctx.arc(fx, fy, 3.3, 0, Math.PI * 2);
      ctx.fill();
    }
  }
}
