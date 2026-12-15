/**
 * Бонусне 5.5-секундне «Свято бульбашок! 🫧» кожні 5 зірочок на iPad Pro 10.5" (120Hz ProMotion)!
 * Дитина може весело лопати великі райдужні мильні бульбашки обома долоньками для перепочинку.
 */

import { SoundManager } from '../audio/SoundManager';
import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';
import { ConfettiOverlay, ParticleTheme } from './ConfettiOverlay';

const BUBBLE_TINTS = [
  'rgba(96, 165, 250, 0.72)',  // Sky Blue
  'rgba(244, 114, 182, 0.72)', // Pink
  'rgba(52, 211, 153, 0.72)',  // Mint
  'rgba(251, 191, 36, 0.72)',  // Sunny Gold
  'rgba(167, 139, 250, 0.72)', // Lavender
];

interface SoapBubble {
  x: number;
  y: number;
  radius: number;
  speedY: number;
  wobblePhase: number;
  color: string;
  popped: boolean;
  popScale: number;
}

export class BubblePartyOverlay {
  readonly canvas: HTMLCanvasElement;
  private bubbles: SoapBubble[] = [];
  private unsubscribe: (() => void) | null = null;
  private finishCallback: (() => void) | null = null;
  private elapsedPartySec: number = 0;
  private confetti: ConfettiOverlay;

  constructor(confetti: ConfettiOverlay) {
    this.confetti = confetti;
    this.canvas = document.createElement('canvas');
    this.canvas.className = 'overlay-canvas interactive';
    this.canvas.style.display = 'none';

    this.canvas.addEventListener('pointerdown', (e: PointerEvent) => {
      this.handleTap(e.clientX, e.clientY);
    });
  }

  mount(parent: HTMLElement): void {
    if (!this.canvas.parentElement) {
      parent.appendChild(this.canvas);
    }
  }

  startParty(onFinished?: (() => void) | null): void {
    this.startBubbleParty(SoundManager.getInstance(), onFinished || null);
  }

  startBubbleParty(soundManager: SoundManager, onFinished?: (() => void) | null): void {
    this.stopParty(false);
    this.finishCallback = onFinished || null;
    this.elapsedPartySec = 0;

    const w = window.innerWidth || 1112;
    const h = window.innerHeight || 834;

    this.bubbles = [];
    for (let i = 0; i < 22; i++) {
      const radius = 38 + Math.random() * 28;
      this.bubbles.push({
        x: radius + Math.random() * Math.max(120, w - 2 * radius),
        y: h + i * 52,
        radius,
        speedY: 165 + Math.random() * 125,
        wobblePhase: Math.random() * Math.PI * 2,
        color: BUBBLE_TINTS[i % BUBBLE_TINTS.length],
        popped: false,
        popScale: 1,
      });
    }

    this.canvas.style.display = 'block';
    soundManager.playSound('snd_success');

    this.unsubscribe = proMotionLoop.subscribe((dt) => {
      this.elapsedPartySec += dt;
      const { ctx, width, height } = syncRetinaCanvas(this.canvas);
      if (!ctx) {
        this.stopParty(true);
        return false;
      }

      ctx.clearRect(0, 0, width, height);
      ctx.fillStyle = 'rgba(12, 74, 110, 0.26)';
      ctx.fillRect(0, 0, width, height);

      // Святковий заголовок унизу екрана — ніколи не перекриває верхній HUD раундів (y=0..84) і картку персонажа (y=88..283)
      ctx.save();
      const pillW = Math.min(width - 48, 600);
      const pillH = 48;
      const pillX = (width - pillW) * 0.5;
      const pillY = Math.max(96, height - 82);
      ctx.fillStyle = 'rgba(2, 132, 199, 0.84)';
      ctx.beginPath();
      if (typeof ctx.roundRect === 'function') {
        ctx.roundRect(pillX, pillY, pillW, pillH, 24);
      } else {
        ctx.rect(pillX, pillY, pillW, pillH);
      }
      ctx.fill();
      ctx.font = '800 28px ui-rounded, "SF Pro Rounded", -apple-system, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillStyle = '#FFFFFF';
      ctx.fillText('Свято бульбашок! 🫧 Лопай пальчиком!', width * 0.5, pillY + pillH * 0.52);
      ctx.restore();

      for (const b of this.bubbles) {
        if (b.popped) {
          b.popScale = Math.max(0, b.popScale - dt * 5.2);
          if (b.popScale > 0.05) {
            const r = b.radius * (1.35 - 0.35 * b.popScale);
            ctx.save();
            ctx.globalAlpha = b.popScale;
            ctx.strokeStyle = '#FFFFFF';
            ctx.lineWidth = 5;
            ctx.beginPath();
            ctx.arc(b.x, b.y, r, 0, Math.PI * 2);
            ctx.stroke();
            ctx.restore();
          }
        } else {
          b.y -= b.speedY * dt;
          b.wobblePhase += dt * 3.2;
          b.x += Math.sin(b.wobblePhase) * 46 * dt;

          ctx.fillStyle = b.color;
          ctx.beginPath();
          ctx.arc(b.x, b.y, b.radius, 0, Math.PI * 2);
          ctx.fill();

          ctx.strokeStyle = 'rgba(255, 255, 255, 0.92)';
          ctx.lineWidth = 4.5;
          ctx.stroke();

          ctx.fillStyle = 'rgba(255, 255, 255, 0.86)';
          ctx.beginPath();
          ctx.arc(b.x - b.radius * 0.32, b.y - b.radius * 0.32, b.radius * 0.22, 0, Math.PI * 2);
          ctx.fill();
        }
      }

      if (this.elapsedPartySec >= 5.6) {
        this.stopParty(true);
        return false;
      }
      return true;
    });
  }

  private handleTap(tx: number, ty: number): void {
    for (let i = this.bubbles.length - 1; i >= 0; i--) {
      const b = this.bubbles[i];
      if (b.popped) continue;
      const dist = Math.hypot(tx - b.x, ty - b.y);
      if (dist <= b.radius * 1.38) {
        b.popped = true;
        SoundManager.getInstance().playEffectPitched('snd_pop', 0.95 + Math.random() * 0.4, 0.9);
        this.confetti.burstAt(b.x, b.y, ParticleTheme.RAINBOW_STARS);
        break;
      }
    }
  }

  stopParty(runCallback: boolean = true): void {
    if (this.unsubscribe) {
      this.unsubscribe();
      this.unsubscribe = null;
    }
    this.bubbles = [];
    this.canvas.style.display = 'none';
    const cb = this.finishCallback;
    this.finishCallback = null;
    if (runCallback && cb) {
      cb();
    }
  }
}
