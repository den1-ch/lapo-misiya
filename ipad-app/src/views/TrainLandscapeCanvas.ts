/**
 * Живий український краєвид за вікном «Складового потяга» v3.0 (120Hz ProMotion Canvas 2D):
 * - Пагорби, міні-вітряк, золотий стіжок сіна та 4 соняшники, що пропливають повз колію
 * - Прискорення краєвиду в 5.2× рази (`boostChug`), коли вагончик причіплюється і потяг рушає «чух-чух»!
 * - Пухнасті хмарки пари в кольорах Букваря (#FFCDD2 рожеві голосні / #BAE6FD блакитні приголосні)
 * - 12 золотих іскорок на автозчепленні («Magnetic Coupler»)
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

interface SteamPuff {
  x: number;
  y: number;
  vx: number;
  vy: number;
  r: number;
  alpha: number;
  color: string;
}

interface CouplerSpark {
  x: number;
  y: number;
  vx: number;
  vy: number;
  r: number;
  alpha: number;
  color: string;
}

export class TrainLandscapeCanvas {
  readonly canvas: HTMLCanvasElement;

  private phaseSec: number = 0;
  private scrollPx: number = 0;
  private boostSec: number = 0;
  private steamPuffs: SteamPuff[] = [];
  private sparks: CouplerSpark[] = [];
  private puffToggle: number = 0;
  private customTrackBedY: number | null = null;
  private unsubscribe: (() => void) | null = null;

  constructor() {
    this.canvas = document.createElement('canvas');
    this.canvas.className = 'scene-canvas-bg';
  }

  mount(parent: HTMLElement): void {
    parent.prepend(this.canvas);
    if (!this.unsubscribe) {
      this.unsubscribe = proMotionLoop.subscribe((dt) => {
        if (!this.canvas.isConnected) return true;
        this.stepPhysics(dt);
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

  boostChug(durationSec: number = 2.4): void {
    this.boostSec = Math.max(this.boostSec, durationSec);
  }

  setTrackBedY(y: number): void {
    if (Number.isFinite(y) && y > 60) {
      this.customTrackBedY = y;
    }
  }

  emitSteamPuff(x: number, y: number): void {
    if (this.steamPuffs.length > 28) {
      this.steamPuffs.shift();
    }
    const palette = ['#FFFFFF', '#FFCDD2', '#BAE6FD'];
    const color = palette[this.puffToggle % palette.length];
    this.puffToggle += 1;

    this.steamPuffs.push({
      x,
      y,
      vx: -34 - Math.random() * 26,
      vy: -48 - Math.random() * 24,
      r: 13 + Math.random() * 6,
      alpha: 0.88,
      color,
    });
  }

  triggerCouplerSparks(cx: number, cy: number): void {
    const colors = ['#FACC15', '#FEF08A', '#FB923C', '#FFFFFF'];
    for (let i = 0; i < 12; i++) {
      const ang = (i * Math.PI * 2) / 12 + (Math.random() - 0.5) * 0.25;
      const spd = 110 + Math.random() * 140;
      this.sparks.push({
        x: cx,
        y: cy,
        vx: Math.cos(ang) * spd,
        vy: Math.sin(ang) * spd - 30,
        r: 4.5 + Math.random() * 3,
        alpha: 1,
        color: colors[i % colors.length],
      });
    }
  }

  private stepPhysics(dt: number): void {
    this.phaseSec += dt;
    const baseSpeed = 28;
    let mult = 1;
    if (this.boostSec > 0) {
      this.boostSec = Math.max(0, this.boostSec - dt);
      mult = 5.2;
    }
    this.scrollPx = (this.scrollPx + baseSpeed * mult * dt) % 2400;

    for (let i = this.steamPuffs.length - 1; i >= 0; i--) {
      const p = this.steamPuffs[i];
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      p.r += 18 * dt;
      p.alpha -= 0.72 * dt;
      if (p.alpha <= 0.02) {
        this.steamPuffs.splice(i, 1);
      }
    }

    for (let i = this.sparks.length - 1; i >= 0; i--) {
      const sp = this.sparks[i];
      sp.vy += 260 * dt;
      sp.x += sp.vx * dt;
      sp.y += sp.vy * dt;
      sp.alpha -= 1.85 * dt;
      if (sp.alpha <= 0.02) {
        this.sparks.splice(i, 1);
      }
    }
  }

  private render(): void {
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas);
    if (!ctx || w <= 2 || h <= 2) return;

    const t = this.phaseSec;

    // 1. Ясне блакитно-сонячне небо
    const sky = ctx.createLinearGradient(0, 0, 0, h * 0.62);
    sky.addColorStop(0, '#7DD3FC');
    sky.addColorStop(0.65, '#E0F2FE');
    sky.addColorStop(1, '#FEF9C3');
    ctx.fillStyle = sky;
    ctx.fillRect(0, 0, w, h);

    // 2. Пухнасті хмаринки
    ctx.fillStyle = 'rgba(255, 255, 255, 0.86)';
    const span = w + 280;
    const c1 = ((w * 0.22 - this.scrollPx * 0.18) % span + span) % span - 140;
    const c2 = ((w * 0.74 - this.scrollPx * 0.12) % span + span) % span - 140;
    this.drawCloud(ctx, c1, h * 0.15, 28);
    this.drawCloud(ctx, c2, h * 0.12, 23);

    // 3. Далекі пагорби
    ctx.fillStyle = '#86EFAC';
    ctx.beginPath();
    ctx.moveTo(0, h * 0.50);
    ctx.quadraticCurveTo(w * 0.28, h * 0.37, w * 0.58, h * 0.48);
    ctx.quadraticCurveTo(w * 0.82, h * 0.39, w, h * 0.47);
    ctx.lineTo(w, h);
    ctx.lineTo(0, h);
    ctx.closePath();
    ctx.fill();

    // Об'єкти далекого плану, що пропливають повз вікно потяга: міні-вітряк та стіжок сіна
    const propSpan = w + 320;
    const millX = ((w * 0.82 - this.scrollPx * 0.45) % propSpan + propSpan) % propSpan - 160;
    this.drawMiniWindmill(ctx, millX, h * 0.44, 42, t);

    const hayX = ((w * 0.28 - this.scrollPx * 0.55) % propSpan + propSpan) % propSpan - 160;
    this.drawHaystack(ctx, hayX, h * 0.49, 28);

    // 4. Ближня зелена долина + насип під колію та депо вагончиків
    const meadow = ctx.createLinearGradient(0, h * 0.50, 0, h);
    meadow.addColorStop(0, '#4ADE80');
    meadow.addColorStop(0.55, '#22C55E');
    meadow.addColorStop(1, '#15803D');
    ctx.fillStyle = meadow;
    ctx.beginPath();
    ctx.moveTo(0, h * 0.55);
    ctx.quadraticCurveTo(w * 0.5, h * 0.50, w, h * 0.55);
    ctx.lineTo(w, h);
    ctx.lineTo(0, h);
    ctx.closePath();
    ctx.fill();

    // 5. 4 золоті українські соняшники вздовж колії
    for (let i = 0; i < 4; i++) {
      const sx = ((i * (propSpan / 4) - this.scrollPx * 0.85) % propSpan + propSpan) % propSpan - 120;
      this.drawSunflower(ctx, sx, h * 0.56, 30, t + i);
    }

    // 5. Єдина жива залізнична колія (гравійний насип, дерев'яні шпали та подвійні сталеві рейки)
    const trackBedY = this.customTrackBedY ?? h * 0.62;
    ctx.fillStyle = 'rgba(120, 53, 15, 0.28)';
    ctx.fillRect(0, trackBedY - 2, w, 24);

    // Дерев'яні шпали вздовж усієї колії
    const sleeperStep = 26;
    const startX = -((this.scrollPx % sleeperStep) + sleeperStep) % sleeperStep;
    ctx.fillStyle = '#92400E';
    for (let x = startX; x < w + sleeperStep; x += sleeperStep) {
      ctx.fillRect(x, trackBedY, 12, 20);
    }

    // Подвійні сталеві рейки з металевим відблиском
    ctx.fillStyle = '#475569';
    ctx.fillRect(0, trackBedY + 3, w, 4);
    ctx.fillRect(0, trackBedY + 13, w, 4);
    ctx.fillStyle = '#E2E8F0';
    ctx.fillRect(0, trackBedY + 3, w, 1.5);
    ctx.fillRect(0, trackBedY + 13, w, 1.5);

    // 6. Хмарки пари з димаря локомотива
    for (const p of this.steamPuffs) {
      ctx.save();
      ctx.globalAlpha = Math.max(0, p.alpha);
      ctx.fillStyle = p.color;
      ctx.beginPath();
      ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }

    // 7. Іскорки магнітного автозчеплення
    for (const sp of this.sparks) {
      ctx.save();
      ctx.globalAlpha = Math.max(0, sp.alpha);
      ctx.fillStyle = sp.color;
      ctx.beginPath();
      ctx.arc(sp.x, sp.y, sp.r, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }
  }

  private drawCloud(ctx: CanvasRenderingContext2D, cx: number, cy: number, r: number): void {
    ctx.beginPath();
    ctx.arc(cx, cy, r, 0, Math.PI * 2);
    ctx.arc(cx - r * 0.85, cy + 5, r * 0.75, 0, Math.PI * 2);
    ctx.arc(cx + r * 0.88, cy + 4, r * 0.78, 0, Math.PI * 2);
    ctx.fill();
  }

  private drawMiniWindmill(ctx: CanvasRenderingContext2D, cx: number, baseY: number, hSize: number, t: number): void {
    ctx.fillStyle = '#FFFBEB';
    ctx.beginPath();
    ctx.moveTo(cx - 11, baseY);
    ctx.lineTo(cx - 7, baseY - hSize);
    ctx.lineTo(cx + 7, baseY - hSize);
    ctx.lineTo(cx + 11, baseY);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = '#EF4444';
    ctx.beginPath();
    ctx.moveTo(cx - 10, baseY - hSize);
    ctx.lineTo(cx, baseY - hSize - 13);
    ctx.lineTo(cx + 10, baseY - hSize);
    ctx.closePath();
    ctx.fill();

    ctx.save();
    ctx.translate(cx, baseY - hSize * 0.82);
    ctx.rotate(((t * 48) % 360) * (Math.PI / 180));
    ctx.strokeStyle = '#92400E';
    ctx.lineWidth = 3;
    for (let i = 0; i < 4; i++) {
      ctx.rotate(Math.PI / 2);
      ctx.beginPath();
      ctx.moveTo(0, 0);
      ctx.lineTo(0, -hSize * 0.72);
      ctx.stroke();
    }
    ctx.restore();
  }

  private drawHaystack(ctx: CanvasRenderingContext2D, cx: number, baseY: number, r: number): void {
    ctx.fillStyle = '#F59E0B';
    ctx.beginPath();
    ctx.arc(cx, baseY, r, Math.PI, 0, false);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = '#FDE047';
    ctx.beginPath();
    ctx.arc(cx - 3, baseY, r * 0.78, Math.PI, 0, false);
    ctx.closePath();
    ctx.fill();
  }

  private drawSunflower(ctx: CanvasRenderingContext2D, cx: number, baseY: number, hSize: number, t: number): void {
    const sway = Math.sin(t * 2.6) * 4;
    ctx.strokeStyle = '#15803D';
    ctx.lineWidth = 3.5;
    ctx.beginPath();
    ctx.moveTo(cx, baseY);
    ctx.lineTo(cx + sway, baseY - hSize);
    ctx.stroke();

    ctx.fillStyle = '#FACC15';
    ctx.beginPath();
    ctx.arc(cx + sway, baseY - hSize, 9.5, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#78350F';
    ctx.beginPath();
    ctx.arc(cx + sway, baseY - hSize, 4.4, 0, Math.PI * 2);
    ctx.fill();
  }
}
