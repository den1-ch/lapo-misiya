/**
 * Тришарова паралакс-сцена неба «Повітряні кульки» v3.0 (120Hz ProMotion Canvas 2D) для iPad Pro 10.5":
 * - 4-ступеневий небесний градієнт із сонячним сяйвом та діагональними променями світла
 * - 2 далекі монгольф'єри (повітряні кулі з кошиками), що плавно дрейфують у височині
 * - 3 шари паралакс-хмар із різною швидкістю руху (далекий, середній, ближній)
 * - Соковитий зелений пагорб унизу екрана
 * - Pixar-фізика лопання «Sparkle Puff & Float Strings»: м'яке світлове кільце, 16 зірочок-іскорок
 *   та хвиляста шовкова стрічка, що плавно опускається вниз!
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

interface ParallaxCloud {
  xRatio: number;
  yRatio: number;
  scale: number;
  speedPtPerSec: number;
  alpha: number;
}

interface SparkleBurst {
  cx: number;
  cy: number;
  ringR: number;
  ringAlpha: number;
  color: string;
  sparks: Array<{
    x: number;
    y: number;
    vx: number;
    vy: number;
    size: number;
    color: string;
    alpha: number;
    rot: number;
  }>;
  ribbon: {
    x: number;
    y: number;
    vy: number;
    swayPhase: number;
    alpha: number;
    color: string;
  };
}

const CLOUDS_SEED: ParallaxCloud[] = [
  // Далекий шар
  { xRatio: 0.12, yRatio: 0.16, scale: 0.72, speedPtPerSec: 9, alpha: 0.48 },
  { xRatio: 0.58, yRatio: 0.13, scale: 0.68, speedPtPerSec: 9, alpha: 0.45 },
  // Середній шар
  { xRatio: 0.32, yRatio: 0.28, scale: 0.96, speedPtPerSec: 17, alpha: 0.72 },
  { xRatio: 0.82, yRatio: 0.24, scale: 0.90, speedPtPerSec: 17, alpha: 0.70 },
  // Ближній пухнастий шар
  { xRatio: 0.18, yRatio: 0.44, scale: 1.22, speedPtPerSec: 27, alpha: 0.90 },
  { xRatio: 0.71, yRatio: 0.40, scale: 1.16, speedPtPerSec: 27, alpha: 0.88 },
];

export class BalloonSkyCanvas {
  readonly canvas: HTMLCanvasElement;
  private phaseSec: number = 0;
  private cloudOffsets: number[] = CLOUDS_SEED.map(() => 0);
  private bursts: SparkleBurst[] = [];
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

  /**
   * Запускає Pixar-ефект «Sparkle Puff & Float Strings» у точці лопання кульки!
   */
  triggerBalloonPopEffect(cx: number, cy: number, colorHex: string): void {
    const sparks: SparkleBurst['sparks'] = [];
    for (let i = 0; i < 16; i++) {
      const angle = (i * Math.PI * 2) / 16 + (Math.random() - 0.5) * 0.22;
      const speed = 130 + Math.random() * 190;
      sparks.push({
        x: cx,
        y: cy,
        vx: Math.cos(angle) * speed,
        vy: Math.sin(angle) * speed - 35,
        size: 6 + Math.random() * 6,
        color: i % 3 === 0 ? '#FEF08A' : i % 3 === 1 ? '#FFFFFF' : colorHex,
        alpha: 1,
        rot: Math.random() * Math.PI,
      });
    }

    this.bursts.push({
      cx,
      cy,
      ringR: 18,
      ringAlpha: 0.92,
      color: colorHex,
      sparks,
      ribbon: {
        x: cx,
        y: cy + 36,
        vy: 58,
        swayPhase: Math.random() * Math.PI * 2,
        alpha: 0.95,
        color: colorHex,
      },
    });
  }

  private stepPhysics(dt: number): void {
    this.phaseSec += dt;
    for (let i = 0; i < CLOUDS_SEED.length; i++) {
      this.cloudOffsets[i] += CLOUDS_SEED[i].speedPtPerSec * dt;
    }

    for (let i = this.bursts.length - 1; i >= 0; i--) {
      const b = this.bursts[i];
      b.ringR += 290 * dt;
      b.ringAlpha = Math.max(0, b.ringAlpha - 2.3 * dt);

      let aliveAny = b.ringAlpha > 0.02;
      for (const sp of b.sparks) {
        sp.vx *= Math.pow(0.92, dt * 60);
        sp.vy = sp.vy * Math.pow(0.94, dt * 60) + 190 * dt;
        sp.x += sp.vx * dt;
        sp.y += sp.vy * dt;
        sp.rot += 3.5 * dt;
        sp.alpha = Math.max(0, sp.alpha - 1.35 * dt);
        if (sp.alpha > 0.03) aliveAny = true;
      }

      b.ribbon.y += b.ribbon.vy * dt;
      b.ribbon.swayPhase += 4.8 * dt;
      b.ribbon.alpha = Math.max(0, b.ribbon.alpha - 0.62 * dt);
      if (b.ribbon.alpha > 0.03) aliveAny = true;

      if (!aliveAny) {
        this.bursts.splice(i, 1);
      }
    }
  }

  private render(): void {
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas);
    if (!ctx || w <= 2 || h <= 2) return;

    const t = this.phaseSec;

    // 1. 4-ступеневий небесний градієнт
    const sky = ctx.createLinearGradient(0, 0, 0, h);
    sky.addColorStop(0, '#38BDF8');
    sky.addColorStop(0.38, '#7DD3FC');
    sky.addColorStop(0.76, '#BAE6FD');
    sky.addColorStop(1, '#F0F9FF');
    ctx.fillStyle = sky;
    ctx.fillRect(0, 0, w, h);

    // 2. Сонечко та промені світла у верхньому правому куті
    const sunX = w * 0.88;
    const sunY = h * 0.13;
    ctx.save();
    ctx.fillStyle = 'rgba(254, 249, 195, 0.16)';
    ctx.beginPath();
    ctx.moveTo(sunX, sunY);
    ctx.lineTo(w * 0.56, h);
    ctx.lineTo(w * 0.72, h);
    ctx.closePath();
    ctx.fill();

    ctx.beginPath();
    ctx.moveTo(sunX, sunY);
    ctx.lineTo(w * 0.77, h);
    ctx.lineTo(w * 0.92, h);
    ctx.closePath();
    ctx.fill();

    const sunR = Math.min(w, h) * 0.058;
    const pulse = 1 + Math.sin(t * 2.1) * 0.06;
    ctx.fillStyle = 'rgba(254, 240, 138, 0.34)';
    ctx.beginPath();
    ctx.arc(sunX, sunY, sunR * 1.65 * pulse, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#FACC15';
    ctx.beginPath();
    ctx.arc(sunX, sunY, sunR, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    // 3. Далекі монгольф'єри у небі
    this.drawDistantHotAirBalloon(
      ctx,
      w * 0.15 + Math.sin(t * 0.35) * 26,
      h * 0.22 + Math.cos(t * 0.55) * 14,
      26,
      '#FB7185',
      '#FEF3C7'
    );
    this.drawDistantHotAirBalloon(
      ctx,
      w * 0.76 + Math.cos(t * 0.30) * 22,
      h * 0.30 + Math.sin(t * 0.48) * 12,
      21,
      '#A78BFA',
      '#FDE047'
    );

    // 4. 3 плани паралакс-хмар (кожне коло з окремим moveTo — без трикутного вирізу на правому краю!)
    const span = w + 320;
    for (let i = 0; i < CLOUDS_SEED.length; i++) {
      const c = CLOUDS_SEED[i];
      const cx = ((w * c.xRatio + this.cloudOffsets[i]) % span) - 160;
      const cy = h * c.yRatio;
      const r = 34 * c.scale;
      ctx.fillStyle = `rgba(255, 255, 255, ${c.alpha})`;
      this.drawPuffyCloud(ctx, cx, cy, r);
    }

    // 5. Соковита зелена галявина знизу
    const hill = ctx.createLinearGradient(0, h * 0.83, 0, h);
    hill.addColorStop(0, '#4ADE80');
    hill.addColorStop(1, '#16A34A');
    ctx.fillStyle = hill;
    ctx.beginPath();
    ctx.moveTo(0, h * 0.88);
    ctx.quadraticCurveTo(w * 0.5, h * 0.80, w, h * 0.89);
    ctx.lineTo(w, h);
    ctx.lineTo(0, h);
    ctx.closePath();
    ctx.fill();

    // 6. Pixar Sparkle Puff & Float Strings ефекти
    this.drawPopBursts(ctx);
  }

  private drawPuffyCloud(ctx: CanvasRenderingContext2D, cx: number, cy: number, r: number): void {
    const puffs: Array<[number, number, number]> = [
      [cx, cy, r],
      [cx - r * 0.85, cy + r * 0.18, r * 0.76],
      [cx + r * 0.90, cy + r * 0.15, r * 0.80],
    ];
    ctx.beginPath();
    for (const [px, py, pr] of puffs) {
      ctx.moveTo(px + pr, py);
      ctx.arc(px, py, pr, 0, Math.PI * 2);
    }
    ctx.fill();
  }

  private drawDistantHotAirBalloon(
    ctx: CanvasRenderingContext2D,
    cx: number,
    cy: number,
    r: number,
    primary: string,
    stripe: string
  ): void {
    ctx.save();
    ctx.globalAlpha = 0.78;

    // Стропи й плетений кошик
    ctx.strokeStyle = '#92400E';
    ctx.lineWidth = 1.4;
    ctx.beginPath();
    ctx.moveTo(cx - r * 0.32, cy + r * 0.85);
    ctx.lineTo(cx - r * 0.22, cy + r * 1.32);
    ctx.moveTo(cx + r * 0.32, cy + r * 0.85);
    ctx.lineTo(cx + r * 0.22, cy + r * 1.32);
    ctx.stroke();

    ctx.fillStyle = '#B45309';
    ctx.beginPath();
    ctx.roundRect(cx - r * 0.26, cy + r * 1.30, r * 0.52, r * 0.36, 3);
    ctx.fill();

    // Купол кулі
    ctx.fillStyle = primary;
    ctx.beginPath();
    ctx.ellipse(cx, cy, r, r * 1.12, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = stripe;
    ctx.beginPath();
    ctx.ellipse(cx, cy, r * 0.44, r * 1.10, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.restore();
  }

  private drawPopBursts(ctx: CanvasRenderingContext2D): void {
    for (const b of this.bursts) {
      if (b.ringAlpha > 0.02) {
        ctx.save();
        ctx.strokeStyle = `rgba(255, 255, 255, ${b.ringAlpha.toFixed(3)})`;
        ctx.lineWidth = 5;
        ctx.beginPath();
        ctx.arc(b.cx, b.cy, b.ringR, 0, Math.PI * 2);
        ctx.stroke();
        ctx.restore();
      }

      for (const sp of b.sparks) {
        if (sp.alpha <= 0.02) continue;
        ctx.save();
        ctx.globalAlpha = sp.alpha;
        ctx.translate(sp.x, sp.y);
        ctx.rotate(sp.rot);
        ctx.fillStyle = sp.color;
        ctx.beginPath();
        for (let k = 0; k < 8; k++) {
          const ang = (k * Math.PI) / 4;
          const rad = k % 2 === 0 ? sp.size : sp.size * 0.38;
          const px = Math.cos(ang) * rad;
          const py = Math.sin(ang) * rad;
          if (k === 0) ctx.moveTo(px, py);
          else ctx.lineTo(px, py);
        }
        ctx.closePath();
        ctx.fill();
        ctx.restore();
      }

      if (b.ribbon.alpha > 0.03) {
        const rb = b.ribbon;
        const sway = Math.sin(rb.swayPhase) * 14;
        ctx.save();
        ctx.globalAlpha = rb.alpha;
        ctx.strokeStyle = rb.color;
        ctx.lineWidth = 3.5;
        ctx.lineCap = 'round';
        ctx.beginPath();
        ctx.moveTo(rb.x, rb.y);
        ctx.bezierCurveTo(rb.x + sway, rb.y + 24, rb.x - sway, rb.y + 52, rb.x + sway * 0.6, rb.y + 78);
        ctx.stroke();
        ctx.restore();
      }
    }
  }
}
