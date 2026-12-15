/**
 * Живий процедурний персонаж-провідник «Цуценя Тося» (120Hz ProMotion Canvas 2D Rig).
 *
 * 100% оригінальний IP-безпечний дизайн:
 * - Золотаво-карамельне хутро (#FBBF24 / #F59E0B) з кремовою мордочкою та животиком (#FEF3C7)
 * - М'які висячі какао-вушка (#78350F / #92400E)
 * - Блакитна хустинка (#38BDF8) із соняшниковим значком (#FACC15)
 * - 5 емоційних станів: IDLE, LISTENING, HAPPY, HINT, ENCOURAGING
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

export const MascotState = {
  IDLE: 'IDLE',
  LISTENING: 'LISTENING',
  HAPPY: 'HAPPY',
  HINT: 'HINT',
  ENCOURAGING: 'ENCOURAGING',
} as const;

export type MascotStateValue = (typeof MascotState)[keyof typeof MascotState];

function drawStar5(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  outerR: number,
  innerR: number,
  fillStyle: string,
  alpha: number = 1
): void {
  ctx.save();
  ctx.globalAlpha = Math.max(0, Math.min(1, alpha));
  ctx.fillStyle = fillStyle;
  ctx.beginPath();
  for (let i = 0; i < 10; i++) {
    const angle = -Math.PI / 2 + (i * Math.PI) / 5;
    const r = i % 2 === 0 ? outerR : innerR;
    const px = cx + Math.cos(angle) * r;
    const py = cy + Math.sin(angle) * r;
    if (i === 0) ctx.moveTo(px, py);
    else ctx.lineTo(px, py);
  }
  ctx.closePath();
  ctx.fill();
  ctx.restore();
}

function drawHeart(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  size: number,
  fillStyle: string,
  alpha: number = 1
): void {
  ctx.save();
  ctx.globalAlpha = Math.max(0, Math.min(1, alpha));
  ctx.fillStyle = fillStyle;
  ctx.beginPath();
  ctx.moveTo(cx, cy + size * 0.45);
  ctx.bezierCurveTo(cx - size, cy - size * 0.2, cx - size * 0.55, cy - size * 0.95, cx, cy - size * 0.35);
  ctx.bezierCurveTo(cx + size * 0.55, cy - size * 0.95, cx + size, cy - size * 0.2, cx, cy + size * 0.45);
  ctx.closePath();
  ctx.fill();
  ctx.restore();
}

function roundRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
): void {
  const rad = Math.min(r, Math.abs(w) * 0.5, Math.abs(h) * 0.5);
  ctx.beginPath();
  ctx.moveTo(x + rad, y);
  ctx.lineTo(x + w - rad, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + rad);
  ctx.lineTo(x + w, y + h - rad);
  ctx.quadraticCurveTo(x + w, y + h, x + w - rad, y + h);
  ctx.lineTo(x + rad, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - rad);
  ctx.lineTo(x, y + rad);
  ctx.quadraticCurveTo(x, y, x + rad, y);
  ctx.closePath();
}

export class PuppyMascotCanvas {
  readonly canvas: HTMLCanvasElement;
  private readonly sizePt: number;
  private state: MascotStateValue = MascotState.IDLE;
  private phaseSec: number = 0;
  private blinkTimerSec: number = 0;
  private stateTimerId: number | null = null;
  private unsubscribe: (() => void) | null = null;

  constructor(sizePt: number = 108) {
    this.sizePt = sizePt;
    this.canvas = document.createElement('canvas');
    this.canvas.style.width = `${sizePt}px`;
    this.canvas.style.height = `${sizePt}px`;
    this.canvas.style.display = 'block';
    this.canvas.style.pointerEvents = 'none';
  }

  mount(parent: HTMLElement): void {
    parent.appendChild(this.canvas);
    if (!this.unsubscribe) {
      this.unsubscribe = proMotionLoop.subscribe((dt) => {
        if (!this.canvas.isConnected) return true;
        this.phaseSec += dt;
        this.blinkTimerSec += dt;
        this.render();
        return true;
      });
    }
    this.render();
  }

  destroy(): void {
    if (this.stateTimerId !== null) {
      window.clearTimeout(this.stateTimerId);
      this.stateTimerId = null;
    }
    if (this.unsubscribe) {
      this.unsubscribe();
      this.unsubscribe = null;
    }
    this.canvas.remove();
  }

  getState(): MascotStateValue {
    return this.state;
  }

  setState(newState: MascotStateValue, durationMs: number = 0): void {
    if (this.stateTimerId !== null) {
      window.clearTimeout(this.stateTimerId);
      this.stateTimerId = null;
    }
    this.state = newState;
    if (durationMs > 0 && newState !== MascotState.IDLE) {
      this.stateTimerId = window.setTimeout(() => {
        this.state = MascotState.IDLE;
        this.stateTimerId = null;
      }, durationMs);
    }
  }

  celebrate(durationMs: number = 2200): void {
    this.setState(MascotState.HAPPY, durationMs);
  }

  listen(durationMs: number = 2000): void {
    this.setState(MascotState.LISTENING, durationMs);
  }

  pointHint(durationMs: number = 2600): void {
    this.setState(MascotState.HINT, durationMs);
  }

  encourage(durationMs: number = 1800): void {
    this.setState(MascotState.ENCOURAGING, durationMs);
  }

  private render(): void {
    const logicalW = this.canvas.clientWidth || this.sizePt;
    const logicalH = this.canvas.clientHeight || this.sizePt;
    const { ctx, width, height } = syncRetinaCanvas(this.canvas, logicalW, logicalH);
    if (!ctx || width <= 2 || height <= 2) return;

    ctx.clearRect(0, 0, width, height);

    const scale = Math.min(width, height) / 100;
    const t = this.phaseSec;

    ctx.save();
    ctx.translate((width - 100 * scale) * 0.5, (height - 100 * scale) * 0.5);
    ctx.scale(scale, scale);

    // М'яка тінь на землі
    const hopY = this.state === MascotState.HAPPY ? -Math.abs(Math.sin(t * 9.5)) * 7.5 : 0;
    const shadowScale = 1 - Math.abs(hopY) * 0.025;
    ctx.fillStyle = 'rgba(12, 74, 110, 0.14)';
    ctx.beginPath();
    ctx.ellipse(50, 93, 25 * shadowScale, 4.5 * shadowScale, 0, 0, Math.PI * 2);
    ctx.fill();

    // Подих і радісний стрибок
    const breathScaleY = 1 + Math.sin(t * 2.8) * 0.022;
    const breathScaleX = 1 - Math.sin(t * 2.8) * 0.012;

    ctx.save();
    ctx.translate(50, 88 + hopY);
    ctx.scale(breathScaleX, breathScaleY);
    ctx.translate(-50, -88);

    // 1. Пухнастий хвостик позаду тулуба (швидше махає від радості!)
    const tailSpeed = this.state === MascotState.HAPPY ? 16 : 6.2;
    const tailAngleDeg = Math.sin(t * tailSpeed) * (this.state === MascotState.HAPPY ? 24 : 13);
    ctx.save();
    ctx.translate(67, 79);
    ctx.rotate((tailAngleDeg * Math.PI) / 180);
    ctx.strokeStyle = '#F59E0B';
    ctx.lineWidth = 7.5;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.quadraticCurveTo(13, -7, 17, -19);
    ctx.stroke();

    ctx.fillStyle = '#FEF3C7';
    ctx.beginPath();
    ctx.arc(17, -19, 3.8, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    // 2. Тулуб і кремовий животик
    ctx.fillStyle = '#F59E0B';
    roundRectPath(ctx, 31, 59, 38, 31, 16);
    ctx.fill();

    ctx.fillStyle = '#FEF3C7';
    ctx.beginPath();
    ctx.ellipse(50, 76.5, 12, 11.5, 0, 0, Math.PI * 2);
    ctx.fill();

    // 3. Хустинка Тосі та соняшниковий значок
    ctx.fillStyle = '#38BDF8';
    ctx.strokeStyle = '#0284C7';
    ctx.lineWidth = 1.6;
    ctx.lineJoin = 'round';
    ctx.beginPath();
    ctx.moveTo(32, 60);
    ctx.lineTo(68, 60);
    ctx.lineTo(50, 74.5);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();

    const sunCX = 50;
    const sunCY = 65.5;
    const sunRot = ((t * 18) % 360) * (Math.PI / 180);
    ctx.save();
    ctx.translate(sunCX, sunCY);
    ctx.rotate(sunRot);
    ctx.fillStyle = '#FACC15';
    for (let p = 0; p < 6; p++) {
      const a = (p * Math.PI) / 3;
      ctx.beginPath();
      ctx.arc(Math.cos(a) * 3.1, Math.sin(a) * 3.1, 1.9, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.fillStyle = '#78350F';
    ctx.beginPath();
    ctx.arc(0, 0, 2.0, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    // 4. Лапки залежно від емоційного стану
    if (this.state === MascotState.HAPPY) {
      // Дві лапки підняті вгору «Ура!»
      this.drawPaw(ctx, 25.5, 53.5, 5.8);
      this.drawPaw(ctx, 74.5, 53.5, 5.8);
    } else if (this.state === MascotState.LISTENING) {
      // Ліва лапка внизу, права біля вушка
      this.drawPaw(ctx, 36.5, 88.5, 5.8);
      this.drawPaw(ctx, 76, 40, 5.6);
    } else if (this.state === MascotState.HINT) {
      // Права лапка підбадьорливо вказує вбік до завдання
      const nudgeX = Math.sin(t * 7.5) * 3.5;
      this.drawPaw(ctx, 36.5, 88.5, 5.8);
      this.drawPaw(ctx, 77 + nudgeX, 64, 5.8);
    } else {
      // Спокійні передні лапки з подушечками
      this.drawPaw(ctx, 37.5, 88.5, 6);
      this.drawPaw(ctx, 62.5, 88.5, 6);
    }

    // 5. Голова з нахилом під час слухання / підказки / підбадьорення
    let headTiltDeg = Math.sin(t * 1.9) * 2.2;
    let headNodY = 0;
    if (this.state === MascotState.LISTENING) {
      headTiltDeg = -11 + Math.sin(t * 4.2) * 2.5;
    } else if (this.state === MascotState.HINT) {
      headTiltDeg = 7 + Math.sin(t * 4.5) * 2;
    } else if (this.state === MascotState.ENCOURAGING) {
      headNodY = Math.abs(Math.sin(t * 6.5)) * 3.2;
      headTiltDeg = -5;
    }

    ctx.save();
    ctx.translate(50, 44 + headNodY);
    ctx.rotate((headTiltDeg * Math.PI) / 180);
    ctx.translate(-50, -44);

    // Ліве висяче какао-вушко
    const leftEarFlap = Math.sin(t * 3.4) * (this.state === MascotState.HAPPY ? 10 : 3);
    ctx.save();
    ctx.translate(27, 27);
    ctx.rotate(((-14 - leftEarFlap) * Math.PI) / 180);
    ctx.fillStyle = '#78350F';
    roundRectPath(ctx, -8, 0, 15, 29, 8);
    ctx.fill();
    ctx.restore();

    // Праве вушко (піднімається, коли Тося прислухається!)
    const rightEarLift = this.state === MascotState.LISTENING ? -24 : 14 + leftEarFlap;
    ctx.save();
    ctx.translate(73, 27);
    ctx.rotate((rightEarLift * Math.PI) / 180);
    ctx.fillStyle = '#92400E';
    roundRectPath(ctx, -7, 0, 15, 29, 8);
    ctx.fill();
    ctx.restore();

    // Основа голови + карамельна плямка навколо лівого ока
    ctx.fillStyle = '#FBBF24';
    roundRectPath(ctx, 24, 15, 52, 47, 23);
    ctx.fill();

    ctx.fillStyle = 'rgba(217, 119, 6, 0.34)';
    ctx.beginPath();
    ctx.ellipse(38.5, 35.5, 9.5, 8.8, 0, 0, Math.PI * 2);
    ctx.fill();

    // Кремова мордочка та рожеві щічки
    ctx.fillStyle = '#FEF3C7';
    ctx.beginPath();
    ctx.ellipse(50, 47.5, 16.5, 11.5, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = 'rgba(251, 113, 133, 0.42)';
    ctx.beginPath();
    ctx.ellipse(31.5, 45.5, 5.2, 3.4, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.ellipse(68.5, 45.5, 5.2, 3.4, 0, 0, Math.PI * 2);
    ctx.fill();

    // Оченята (живе моргання кожні ~3.4 сек, радісні дуги або підморгування)
    const isBlinking = this.blinkTimerSec % 3.4 > 3.24;
    ctx.strokeStyle = '#1E293B';
    ctx.lineCap = 'round';

    if (this.state === MascotState.HAPPY) {
      ctx.lineWidth = 2.9;
      ctx.beginPath();
      ctx.arc(39, 38, 4.5, Math.PI * 1.1, Math.PI * 1.9);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(61, 38, 4.5, Math.PI * 1.1, Math.PI * 1.9);
      ctx.stroke();
    } else if (isBlinking) {
      ctx.lineWidth = 2.6;
      ctx.beginPath();
      ctx.moveTo(35, 36);
      ctx.lineTo(43, 36);
      ctx.moveTo(57, 36);
      ctx.lineTo(65, 36);
      ctx.stroke();
    } else {
      // Ліве око
      ctx.fillStyle = '#1E293B';
      ctx.beginPath();
      ctx.arc(39, 36, 4.3, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = '#FFFFFF';
      ctx.beginPath();
      ctx.arc(37.6, 34.4, 1.6, 0, Math.PI * 2);
      ctx.fill();

      // Праве око (підморгує у режимі підказки!)
      if (this.state === MascotState.HINT) {
        ctx.lineWidth = 2.8;
        ctx.beginPath();
        ctx.arc(61, 38, 4.2, Math.PI * 1.1, Math.PI * 1.9);
        ctx.stroke();
      } else {
        ctx.fillStyle = '#1E293B';
        ctx.beginPath();
        ctx.arc(61, 36, 4.3, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = '#FFFFFF';
        ctx.beginPath();
        ctx.arc(59.6, 34.4, 1.6, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Шоколадний носик з бліком
    ctx.fillStyle = '#451A03';
    roundRectPath(ctx, 45, 41, 10, 6.8, 3.4);
    ctx.fill();
    ctx.fillStyle = 'rgba(255, 255, 255, 0.72)';
    ctx.beginPath();
    ctx.ellipse(48.2, 42.9, 2.0, 1.0, 0, 0, Math.PI * 2);
    ctx.fill();

    // Ротик і веселий рожевий язичок
    ctx.strokeStyle = '#451A03';
    ctx.lineWidth = 2.2;
    ctx.beginPath();
    ctx.moveTo(50, 47.6);
    ctx.quadraticCurveTo(45, 53.2, 41.5, 49.8);
    ctx.moveTo(50, 47.6);
    ctx.quadraticCurveTo(55, 53.2, 58.5, 49.8);
    ctx.stroke();

    if (this.state === MascotState.HAPPY || this.state === MascotState.ENCOURAGING) {
      ctx.fillStyle = '#FB7185';
      roundRectPath(ctx, 46.8, 50.2, 6.4, 6.8, 3.2);
      ctx.fill();
    }

    ctx.restore(); // head
    ctx.restore(); // breath + hop

    // 6. Атмосферні ефекти навколо Тосі (звукові хвилі, зірочки або сердечко)
    if (this.state === MascotState.LISTENING) {
      const wavePulse = (t * 2.1) % 1;
      ctx.strokeStyle = `rgba(2, 132, 199, ${(1 - wavePulse) * 0.88})`;
      ctx.lineWidth = 2.6;
      ctx.lineCap = 'round';
      const r1 = 8 + wavePulse * 10;
      ctx.beginPath();
      ctx.arc(80, 26, r1, -0.85, 0.45);
      ctx.stroke();

      const wavePulse2 = (wavePulse + 0.5) % 1;
      ctx.strokeStyle = `rgba(2, 132, 199, ${(1 - wavePulse2) * 0.85})`;
      const r2 = 8 + wavePulse2 * 10;
      ctx.beginPath();
      ctx.arc(80, 26, r2, -0.85, 0.45);
      ctx.stroke();
    } else if (this.state === MascotState.HAPPY) {
      const floatY = ((t * 24) % 14);
      const alpha = 1 - floatY / 15;
      drawStar5(ctx, 15, 22 - floatY * 0.7, 5.8, 2.5, '#FACC15', alpha);
      drawStar5(ctx, 85, 19 - floatY * 0.55, 5.0, 2.2, '#38BDF8', alpha);
    } else if (this.state === MascotState.ENCOURAGING) {
      const floatY = ((t * 18) % 14);
      drawHeart(ctx, 83, 24 - floatY * 0.65, 6.8, '#FB7185', 1 - floatY / 15);
    } else if (this.state === MascotState.HINT) {
      const pulse = 0.85 + Math.sin(t * 7) * 0.18;
      drawStar5(ctx, 87, 50, 5.2 * pulse, 2.3 * pulse, '#FACC15', 0.95);
    }

    ctx.restore();
  }

  private drawPaw(ctx: CanvasRenderingContext2D, cx: number, cy: number, r: number): void {
    ctx.fillStyle = '#FEF3C7';
    ctx.beginPath();
    ctx.arc(cx, cy, r, 0, Math.PI * 2);
    ctx.fill();

    ctx.strokeStyle = 'rgba(180, 83, 9, 0.25)';
    ctx.lineWidth = 1.1;
    ctx.stroke();
  }
}
