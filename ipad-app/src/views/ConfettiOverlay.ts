/**
 * 120Hz ProMotion святковий оверлей 4 тематичних фонтанів частинок (v3.0):
 * - CONFETTI: різнокольорове конфеті
 * - RAINBOW_STARS: райдужні 5-променеві зірочки із внутрішнім сяйвом
 * - DANDELION_PUFFS: пухнасті насінинки кульбабок, що плавно летять за вітерцем
 * - WATER_SPLASH: кришталеві крапельки води з глянцевим бліком
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

export const ParticleTheme = {
  CONFETTI: 'CONFETTI',
  RAINBOW_STARS: 'RAINBOW_STARS',
  DANDELION_PUFFS: 'DANDELION_PUFFS',
  WATER_SPLASH: 'WATER_SPLASH',
} as const;

export type ParticleTheme = (typeof ParticleTheme)[keyof typeof ParticleTheme];

const CONFETTI_COLORS = ['#F59E0B', '#3B82F6', '#10B981', '#F43F5E', '#8B5CF6', '#EC4899'];
const RAINBOW_STAR_COLORS = ['#F43F5E', '#FB923C', '#FACC15', '#4ADE80', '#38BDF8', '#A855F7'];
const DANDELION_COLORS = ['#FFFBEB', '#FEF3C7', '#FFFFFF', '#E0F2FE'];
const WATER_COLORS = ['#38BDF8', '#0EA5E9', '#7DD3FC', '#BAE6FD'];

interface Particle {
  x: number;
  y: number;
  vx: number;
  vy: number;
  rotationDeg: number;
  rotationSpeed: number;
  size: number;
  color: string;
  alpha: number;
  phase: number;
  theme: ParticleTheme;
  ageSec: number;
  lifeSec: number;
}

export class ConfettiOverlay {
  readonly canvas: HTMLCanvasElement;
  private particles: Particle[] = [];
  private unsubscribe: (() => void) | null = null;
  private elapsedSec: number = 0;

  constructor() {
    this.canvas = document.createElement('canvas');
    this.canvas.className = 'overlay-canvas';
    this.canvas.style.display = 'none';
  }

  mount(parent: HTMLElement): void {
    if (!this.canvas.parentElement) {
      parent.appendChild(this.canvas);
    }
  }

  burst(): void {
    this.burstTheme(ParticleTheme.CONFETTI);
  }

  burstTheme(theme: ParticleTheme): void {
    const w = window.innerWidth || 1112;
    const h = window.innerHeight || 834;
    this.spawnParticles(w * 0.5, h * 0.24, true, theme);
  }

  burstAt(centerX: number, centerY: number, theme: ParticleTheme, customCount?: number): void {
    this.spawnParticles(centerX, centerY, false, theme, customCount);
  }

  private spawnParticles(
    originX: number,
    originY: number,
    wideSpread: boolean,
    theme: ParticleTheme,
    customCount?: number
  ): void {
    const w = window.innerWidth || 1112;
    const h = window.innerHeight || 834;
    const count = customCount && customCount > 0 ? customCount : theme === ParticleTheme.DANDELION_PUFFS ? 40 : 58;
    const lifeSec = theme === ParticleTheme.DANDELION_PUFFS ? 2.6 : 2.1;

    for (let i = 0; i < count; i++) {
      const phase = Math.random() * Math.PI * 2;
      let x = originX + (Math.random() - 0.5) * 42;
      let y = originY + (Math.random() - 0.5) * 32;

      if (wideSpread) {
        x = w * (0.12 + Math.random() * 0.76);
        y =
          theme === ParticleTheme.DANDELION_PUFFS
            ? h * (0.35 + Math.random() * 0.4)
            : h * (0.1 + Math.random() * 0.22);
      }

      const angle = wideSpread
        ? -Math.PI * (0.12 + Math.random() * 0.76)
        : Math.random() * Math.PI * 2;

      let vx = 0;
      let vy = 0;
      let size = 12;
      let color = '#F59E0B';
      let rotationSpeed = 0;

      if (theme === ParticleTheme.RAINBOW_STARS) {
        const speed = 170 + Math.random() * 320;
        vx = Math.cos(angle) * speed;
        vy = Math.sin(angle) * speed - 95;
        size = 13 + Math.random() * 13;
        color = RAINBOW_STAR_COLORS[Math.floor(Math.random() * RAINBOW_STAR_COLORS.length)];
        rotationSpeed = (Math.random() - 0.5) * 320;
      } else if (theme === ParticleTheme.DANDELION_PUFFS) {
        vx = -75 + Math.random() * 185;
        vy = -155 - Math.random() * 135;
        size = 13 + Math.random() * 10;
        color = DANDELION_COLORS[Math.floor(Math.random() * DANDELION_COLORS.length)];
        rotationSpeed = (Math.random() - 0.5) * 70;
      } else if (theme === ParticleTheme.WATER_SPLASH) {
        const speed = 190 + Math.random() * 340;
        if (wideSpread) {
          vx = (Math.random() - 0.5) * 400;
          vy = -290 - Math.random() * 230;
        } else {
          vx = Math.cos(angle) * speed * 0.85;
          vy = -Math.abs(Math.sin(angle) * speed) - 130;
        }
        size = 9 + Math.random() * 9;
        color = WATER_COLORS[Math.floor(Math.random() * WATER_COLORS.length)];
      } else {
        vx = (Math.random() - 0.5) * 360;
        vy = -240 + Math.random() * 380;
        size = 10 + Math.random() * 9;
        color = CONFETTI_COLORS[Math.floor(Math.random() * CONFETTI_COLORS.length)];
        rotationSpeed = (Math.random() - 0.5) * 520;
      }

      this.particles.push({
        x,
        y,
        vx,
        vy,
        rotationDeg: Math.random() * 360,
        rotationSpeed,
        size,
        color,
        alpha: 1.0,
        phase,
        theme,
        ageSec: 0,
        lifeSec,
      });
    }

    if (this.particles.length > 180) {
      this.particles.splice(0, this.particles.length - 180);
    }

    this.canvas.style.display = 'block';
    this.ensureLoop();
  }

  private ensureLoop(): void {
    if (this.unsubscribe) return;
    this.unsubscribe = proMotionLoop.subscribe((dt) => {
      this.elapsedSec += dt;
      const { ctx, width, height } = syncRetinaCanvas(this.canvas);
      if (!ctx) {
        this.particles = [];
        this.canvas.style.display = 'none';
        this.unsubscribe = null;
        return false;
      }

      ctx.clearRect(0, 0, width, height);

      for (let i = this.particles.length - 1; i >= 0; i--) {
        const p = this.particles[i];
        p.ageSec += dt;
        const progress = p.ageSec / p.lifeSec;
        if (progress >= 1) {
          this.particles.splice(i, 1);
          continue;
        }

        if (p.theme === ParticleTheme.DANDELION_PUFFS) {
          const breeze = Math.sin(this.elapsedSec * 3.2 + p.phase) * 58;
          p.vy += 28 * dt;
          p.x += (p.vx + breeze) * dt;
          p.y += p.vy * dt;
          p.rotationDeg = Math.sin(this.elapsedSec * 2.4 + p.phase) * 22;
        } else if (p.theme === ParticleTheme.RAINBOW_STARS) {
          p.vy += 440 * dt;
          p.vx *= 1 - 0.6 * dt;
          p.x += p.vx * dt;
          p.y += p.vy * dt;
          p.rotationDeg += p.rotationSpeed * dt;
        } else if (p.theme === ParticleTheme.WATER_SPLASH) {
          p.vy += 880 * dt;
          p.x += p.vx * dt;
          p.y += p.vy * dt;
          p.rotationDeg = (Math.atan2(p.vy, p.vx) * 180) / Math.PI - 90;
        } else {
          p.vy += 700 * dt;
          p.x += p.vx * dt;
          p.y += p.vy * dt;
          p.rotationDeg += p.rotationSpeed * dt;
        }

        if (progress > 0.62) {
          p.alpha = Math.max(0, 1 - (progress - 0.62) / 0.38);
        }

        this.drawParticle(ctx, p);
      }

      if (this.particles.length === 0) {
        this.canvas.style.display = 'none';
        this.unsubscribe = null;
        return false;
      }
      return true;
    });
  }

  private drawParticle(ctx: CanvasRenderingContext2D, p: Particle): void {
    if (p.alpha <= 0.01) return;
    ctx.save();
    ctx.globalAlpha = p.alpha;
    ctx.translate(p.x, p.y);
    ctx.rotate((p.rotationDeg * Math.PI) / 180);

    if (p.theme === ParticleTheme.RAINBOW_STARS) {
      const outerR = p.size * 0.65;
      const innerR = outerR * 0.45;
      ctx.beginPath();
      for (let i = 0; i < 10; i++) {
        const a = -Math.PI / 2 + i * (Math.PI / 5);
        const r = i % 2 === 0 ? outerR : innerR;
        const sx = Math.cos(a) * r;
        const sy = Math.sin(a) * r;
        if (i === 0) ctx.moveTo(sx, sy);
        else ctx.lineTo(sx, sy);
      }
      ctx.closePath();
      ctx.fillStyle = p.color;
      ctx.fill();

      ctx.globalAlpha = p.alpha * 0.68;
      ctx.fillStyle = '#FFFFFF';
      ctx.beginPath();
      ctx.arc(0, 0, innerR * 0.55, 0, Math.PI * 2);
      ctx.fill();
    } else if (p.theme === ParticleTheme.DANDELION_PUFFS) {
      const r = p.size * 0.6;
      ctx.strokeStyle = '#D97706';
      ctx.lineWidth = 1.6;
      ctx.lineCap = 'round';
      ctx.beginPath();
      ctx.moveTo(0, 0);
      ctx.lineTo(0, r * 1.35);
      ctx.stroke();

      ctx.strokeStyle = p.color;
      ctx.lineWidth = 1.5;
      for (let ray = -3; ray <= 3; ray++) {
        const a = -Math.PI / 2 + ray * 0.28;
        ctx.beginPath();
        ctx.moveTo(0, 0);
        ctx.lineTo(Math.cos(a) * r, Math.sin(a) * r);
        ctx.stroke();
      }

      ctx.fillStyle = '#FFFFFF';
      ctx.beginPath();
      ctx.arc(0, -r * 0.55, r * 0.42, 0, Math.PI * 2);
      ctx.fill();

      ctx.fillStyle = '#92400E';
      ctx.beginPath();
      ctx.arc(0, r * 1.35, 2.0, 0, Math.PI * 2);
      ctx.fill();
    } else if (p.theme === ParticleTheme.WATER_SPLASH) {
      const r = p.size * 0.55;
      ctx.beginPath();
      ctx.moveTo(0, -r * 1.6);
      ctx.quadraticCurveTo(r * 1.15, -r * 0.1, 0, r);
      ctx.quadraticCurveTo(-r * 1.15, -r * 0.1, 0, -r * 1.6);
      ctx.closePath();
      ctx.fillStyle = p.color;
      ctx.fill();

      ctx.globalAlpha = p.alpha * 0.82;
      ctx.fillStyle = '#FFFFFF';
      ctx.beginPath();
      ctx.arc(-r * 0.25, -r * 0.15, r * 0.26, 0, Math.PI * 2);
      ctx.fill();
    } else {
      ctx.fillStyle = p.color;
      ctx.beginPath();
      ctx.roundRect(-p.size * 0.5, -p.size * 0.35, p.size, p.size * 0.7, 4);
      ctx.fill();
    }

    ctx.restore();
  }
}
