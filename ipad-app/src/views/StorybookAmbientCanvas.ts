/**
 * 120Hz ProMotion атмосферний Canvas для «Казкової Долини Пригод» (Рівень 3 — views/):
 * - Ранок: золотий ранковий пилок + 5 пастельних метеликів
 * - День: 9 кольорових метеликів із живим змахом крил
 * - Вечір: 28 теплих світлячків, що плавно мерехтять над лугами та річкою
 * - Святкові іскри при дотику до Тосі, станцій або зміні пори доби
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

export type StorybookAmbientMode = 'morning' | 'day' | 'evening';

interface SbButterfly {
  x: number;
  y: number;
  vx: number;
  phase: number;
  color: string;
  size: number;
}

interface SbFirefly {
  x: number;
  y: number;
  vx: number;
  vy: number;
  phase: number;
  r: number;
}

interface SbPollen {
  x: number;
  y: number;
  vx: number;
  vy: number;
  phase: number;
  r: number;
}

interface SbSparkle {
  x: number;
  y: number;
  vx: number;
  vy: number;
  life: number;
  color: string;
}

const SB_BUTTERFLY_PALETTE = ['#F43F5E', '#F59E0B', '#FEF3C7', '#38BDF8', '#FB7185'];

export class StorybookAmbientCanvas {
  readonly canvas: HTMLCanvasElement;
  private ctx: CanvasRenderingContext2D | null = null;
  private unsubscribe: (() => void) | null = null;
  private mode: StorybookAmbientMode = 'day';
  private width: number = 1112;
  private height: number = 834;
  private elapsedSec: number = 0;

  private butterflies: SbButterfly[] = [];
  private fireflies: SbFirefly[] = [];
  private pollens: SbPollen[] = [];
  private sparkles: SbSparkle[] = [];

  constructor() {
    this.canvas = document.createElement('canvas');
    this.canvas.className = 'sb-ambient-canvas';
    this.canvas.setAttribute('aria-hidden', 'true');
  }

  mount(parent: HTMLElement, initialMode: StorybookAmbientMode): void {
    this.mode = initialMode;
    parent.appendChild(this.canvas);
    this.resize();
    this.seedParticles();
    this.unsubscribe = proMotionLoop.subscribe((dt) => this.tick(dt));
  }

  setMode(nextMode: StorybookAmbientMode): void {
    this.mode = nextMode;
  }

  resize(): void {
    const parent = this.canvas.parentElement;
    const rect = parent ? parent.getBoundingClientRect() : null;
    const fallbackW = typeof window !== 'undefined' ? window.innerWidth || 1112 : 1112;
    const fallbackH = typeof window !== 'undefined' ? window.innerHeight || 834 : 834;
    const targetW = Math.max(320, Math.round((rect && rect.width) || fallbackW));
    const targetH = Math.max(200, Math.round((rect && rect.height) || fallbackH));
    const synced = syncRetinaCanvas(this.canvas, targetW, targetH);
    this.ctx = synced.ctx;
    this.width = synced.width;
    this.height = synced.height;
  }

  spawnBurstAt(x?: number, y?: number): void {
    const cx = typeof x === 'number' ? x : this.width * 0.5;
    const cy = typeof y === 'number' ? y : this.height * 0.45;
    for (let i = 0; i < 16; i++) {
      const ang = (Math.PI * 2 * i) / 16;
      const spd = 85 + Math.random() * 140;
      this.sparkles.push({
        x: cx,
        y: cy,
        vx: Math.cos(ang) * spd,
        vy: Math.sin(ang) * spd - 40,
        life: 1,
        color: SB_BUTTERFLY_PALETTE[i % SB_BUTTERFLY_PALETTE.length],
      });
    }
  }

  private seedParticles(): void {
    const w = this.width;
    const h = this.height;
    this.butterflies = Array.from({ length: 9 }, (_, i) => ({
      x: (0.12 + i * 0.095) * w,
      y: (0.28 + (i % 3) * 0.19) * h,
      vx: (i % 2 === 0 ? 1 : -1) * (20 + (i % 3) * 8),
      phase: i * 1.35,
      color: SB_BUTTERFLY_PALETTE[i % SB_BUTTERFLY_PALETTE.length],
      size: 4.6 + (i % 3) * 1.1,
    }));
    this.fireflies = Array.from({ length: 28 }, () => ({
      x: Math.random() * w,
      y: (0.24 + Math.random() * 0.68) * h,
      vx: (Math.random() - 0.5) * 20,
      vy: (Math.random() - 0.5) * 14,
      phase: Math.random() * Math.PI * 2,
      r: 2.2 + Math.random() * 2.2,
    }));
    this.pollens = Array.from({ length: 18 }, () => ({
      x: Math.random() * w,
      y: (0.18 + Math.random() * 0.72) * h,
      vx: 8 + Math.random() * 12,
      vy: -6 - Math.random() * 10,
      phase: Math.random() * Math.PI * 2,
      r: 1.6 + Math.random() * 1.8,
    }));
  }

  private tick(dt: number): void {
    const ctx = this.ctx;
    if (!ctx) return;
    const cw = this.width;
    const ch = this.height;
    this.elapsedSec += dt;
    const t = this.elapsedSec;

    ctx.clearRect(0, 0, cw, ch);

    if (this.mode === 'morning' || this.mode === 'day') {
      if (this.mode === 'morning') {
        for (let i = 0; i < this.pollens.length; i++) {
          const p = this.pollens[i];
          p.x += p.vx * dt;
          p.y += (p.vy + Math.sin(t * 1.6 + p.phase) * 5) * dt;
          if (p.x > cw + 12) p.x = -10;
          if (p.y < ch * 0.12) p.y = ch * 0.88;
          const alpha = 0.25 + 0.45 * (0.5 + 0.5 * Math.sin(t * 2.2 + p.phase));
          ctx.save();
          ctx.globalAlpha = alpha;
          ctx.fillStyle = '#FEF08A';
          ctx.beginPath();
          ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
          ctx.fill();
          ctx.restore();
        }
      }
      const bCount = this.mode === 'day' ? this.butterflies.length : 5;
      for (let i = 0; i < bCount; i++) {
        const b = this.butterflies[i];
        b.x += b.vx * dt;
        const bobY = b.y + Math.sin(t * 2.4 + b.phase) * 13;
        if (b.x > cw + 24) b.x = -20;
        if (b.x < -24) b.x = cw + 20;
        const flap = Math.abs(Math.sin(t * 9.2 + b.phase));
        ctx.save();
        ctx.translate(b.x, bobY);
        ctx.rotate(b.vx > 0 ? 0.14 : -0.14);
        ctx.fillStyle = b.color;
        ctx.globalAlpha = 0.9;
        ctx.beginPath();
        ctx.ellipse(-b.size * 0.55 * flap, -2, b.size * flap, b.size * 0.72, -0.35, 0, Math.PI * 2);
        ctx.fill();
        ctx.beginPath();
        ctx.ellipse(b.size * 0.55 * flap, -2, b.size * flap, b.size * 0.72, 0.35, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = '#4A3122';
        ctx.fillRect(-1, -b.size * 0.48, 2, b.size * 0.96);
        ctx.restore();
      }
    } else {
      for (let i = 0; i < this.fireflies.length; i++) {
        const f = this.fireflies[i];
        f.x += (f.vx + Math.sin(t * 1.1 + f.phase) * 10) * dt;
        f.y += (f.vy + Math.cos(t * 0.9 + f.phase) * 8) * dt;
        if (f.x < 10) f.x = cw - 10;
        if (f.x > cw - 10) f.x = 10;
        if (f.y < ch * 0.2) f.y = ch * 0.88;
        if (f.y > ch * 0.92) f.y = ch * 0.24;
        const glow = 0.32 + 0.68 * (0.5 + 0.5 * Math.sin(t * 3.1 + f.phase));
        const grad = ctx.createRadialGradient(f.x, f.y, 0.5, f.x, f.y, f.r * 4.4);
        grad.addColorStop(0, `rgba(254, 249, 195, ${glow})`);
        grad.addColorStop(0.45, `rgba(250, 204, 21, ${glow * 0.55})`);
        grad.addColorStop(1, 'rgba(245, 158, 11, 0)');
        ctx.fillStyle = grad;
        ctx.beginPath();
        ctx.arc(f.x, f.y, f.r * 4.4, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    for (let i = this.sparkles.length - 1; i >= 0; i--) {
      const s = this.sparkles[i];
      s.x += s.vx * dt;
      s.y += s.vy * dt;
      s.vy += 180 * dt;
      s.life -= 1.35 * dt;
      if (s.life <= 0) {
        this.sparkles.splice(i, 1);
        continue;
      }
      ctx.save();
      ctx.globalAlpha = s.life;
      ctx.fillStyle = s.color;
      ctx.beginPath();
      ctx.arc(s.x, s.y, 4.8, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }
  }

  destroy(): void {
    if (this.unsubscribe) {
      this.unsubscribe();
      this.unsubscribe = null;
    }
    this.ctx = null;
    this.canvas.remove();
  }
}
