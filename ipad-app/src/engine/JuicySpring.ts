/**
 * 120Hz ProMotion тактильна пружинна фізика (`JuicySpring`) та центральний планувальник кадрів
 * для iPad Pro 10.5" (iPadOS 17).
 *
 * • Строго масштабує всі швидкості через реальний `dt = Math.min(0.05, (now - last) / 1000)`
 *   (однаково чесна швидкість анімацій як на 120Hz ProMotion, так і в режимі енергозбереження 60Hz).
 * • Компенсує відсутність Taptic Engine у iPad через 120Hz squash & stretch + легкий тактильний мікроклік.
 */

export type FrameSubscriber = (dt: number, elapsedSec: number) => boolean | void;

class ProMotionScheduler {
  private subscribers: Set<FrameSubscriber> = new Set();
  private rafId: number = 0;
  private ticking: boolean = false;
  private lastNowMs: number = 0;
  private lastTickTs: number = -1;
  private birthMs: number = 0;

  subscribe(fn: FrameSubscriber): () => void {
    this.subscribers.add(fn);
    this.ensureRunning();
    return () => {
      this.subscribers.delete(fn);
      if (this.subscribers.size === 0) {
        if (this.rafId !== 0 && typeof cancelAnimationFrame !== 'undefined') {
          cancelAnimationFrame(this.rafId);
        }
        this.rafId = 0;
        this.lastNowMs = 0;
        this.lastTickTs = -1;
      }
    };
  }

  private ensureRunning(): void {
    // Ніколи не плануємо другий паралельний requestAnimationFrame,
    // якщо цикл уже запланований або прямо зараз виконується tick() (регресія bug-20261215-003052).
    if (this.ticking || this.rafId !== 0 || typeof requestAnimationFrame === 'undefined') return;
    const now = performance.now();
    if (this.birthMs === 0) {
      this.birthMs = now;
    }
    this.lastNowMs = now;
    this.rafId = requestAnimationFrame((ts) => this.tick(ts));
  }

  private tick(nowMs: number): void {
    this.rafId = 0;
    if (this.ticking) return;
    this.ticking = true;
    try {
      if (nowMs === this.lastTickTs) {
        return;
      }
      this.lastTickTs = nowMs;
      const rawDt = this.lastNowMs > 0 ? (nowMs - this.lastNowMs) / 1000 : 1 / 120;
      const dt = Math.max(0.001, Math.min(0.05, rawDt > 0 ? rawDt : 1 / 120));
      this.lastNowMs = nowMs;
      const elapsedSec = (nowMs - this.birthMs) / 1000;

      for (const sub of Array.from(this.subscribers)) {
        if (!this.subscribers.has(sub)) continue;
        const keepGoing = sub(dt, elapsedSec);
        if (keepGoing === false) {
          this.subscribers.delete(sub);
        }
      }
    } finally {
      this.ticking = false;
      if (this.subscribers.size > 0) {
        if (this.rafId === 0 && typeof requestAnimationFrame !== 'undefined') {
          this.rafId = requestAnimationFrame((ts) => this.tick(ts));
        }
      } else {
        this.lastNowMs = 0;
        this.lastTickTs = -1;
      }
    }
  }
}

export const proMotionLoop = new ProMotionScheduler();

export class Spring1D {
  position: number;
  velocity: number = 0;
  target: number;
  stiffness: number;
  dampingRatio: number;

  constructor(initial: number = 1, stiffness: number = 220, dampingRatio: number = 0.48) {
    this.position = initial;
    this.target = initial;
    this.stiffness = stiffness;
    this.dampingRatio = dampingRatio;
  }

  step(dt: number): boolean {
    // Розбиваємо крок на суб-ітерації <= 8.5 мс для абсолютної стабільності Гуківської пружини
    const steps = dt > 0.012 ? 2 : 1;
    const h = dt / steps;
    const damping = 2 * this.dampingRatio * Math.sqrt(this.stiffness);

    for (let i = 0; i < steps; i++) {
      const displacement = this.position - this.target;
      const accel = -this.stiffness * displacement - damping * this.velocity;
      this.velocity += accel * h;
      this.position += this.velocity * h;
    }

    if (Math.abs(this.position - this.target) < 0.0015 && Math.abs(this.velocity) < 0.015) {
      this.position = this.target;
      this.velocity = 0;
      return false;
    }
    return true;
  }
}

export type TactileMicroClickHook = () => void;

let globalTactileClickHook: TactileMicroClickHook | null = null;

export function registerTactileMicroClick(hook: TactileMicroClickHook): void {
  globalTactileClickHook = hook;
}

interface ElementSpringPair {
  sx: Spring1D;
  sy: Spring1D;
  unsubscribe: (() => void) | null;
}

const springRegistry = new WeakMap<HTMLElement, ElementSpringPair>();

function getOrCreateSpringPair(el: HTMLElement): ElementSpringPair {
  let pair = springRegistry.get(el);
  if (!pair) {
    pair = {
      sx: new Spring1D(1, 215, 0.47),
      sy: new Spring1D(1, 215, 0.47),
      unsubscribe: null,
    };
    springRegistry.set(el, pair);
  }
  return pair;
}

function startElementSpring(el: HTMLElement, pair: ElementSpringPair): void {
  if (pair.unsubscribe || !el.isConnected) return;
  pair.unsubscribe = proMotionLoop.subscribe((dt) => {
    if (!el.isConnected) {
      pair.sx.position = pair.sx.target;
      pair.sx.velocity = 0;
      pair.sy.position = pair.sy.target;
      pair.sy.velocity = 0;
      pair.unsubscribe = null;
      return false;
    }
    const ax = pair.sx.step(dt);
    const ay = pair.sy.step(dt);
    const baseTx = el.dataset.tx || '0px';
    const baseTy = el.dataset.ty || '0px';
    const baseRot = el.dataset.rot || '0deg';
    el.style.transform = `translate3d(${baseTx}, ${baseTy}, 0) rotate(${baseRot}) scale(${pair.sx.position.toFixed(4)}, ${pair.sy.position.toFixed(4)})`;
    if (!ax && !ay) {
      pair.unsubscribe = null;
      return false;
    }
    return true;
  });
}

export class JuicySpring {
  static attach(el: HTMLElement | null, playMicroClick: boolean = false): void {
    JuicySpring.attachInternal(el, 1.12, 0.88, playMicroClick);
  }

  static attachSubtle(el: HTMLElement | null, playMicroClick: boolean = false): void {
    JuicySpring.attachInternal(el, 1.05, 0.94, playMicroClick);
  }

  static attachToAll(elements: Array<HTMLElement | null>, playMicroClick: boolean = false): void {
    for (const el of elements) {
      JuicySpring.attach(el, playMicroClick);
    }
  }

  private static attachInternal(
    el: HTMLElement | null,
    downScaleX: number,
    downScaleY: number,
    playMicroClick: boolean
  ): void {
    if (!el) return;
    const pair = getOrCreateSpringPair(el);
    let activePointer: number | null = null;

    el.addEventListener('pointerdown', (e: PointerEvent) => {
      if ((el as HTMLButtonElement).disabled || activePointer !== null) return;
      activePointer = e.pointerId;
      if (playMicroClick && globalTactileClickHook) {
        globalTactileClickHook();
      }
      pair.sx.target = downScaleX;
      pair.sy.target = downScaleY;
      pair.sx.velocity = 1.6;
      pair.sy.velocity = -1.6;
      startElementSpring(el, pair);
    });

    const release = (e: PointerEvent): void => {
      if (activePointer === null || e.pointerId !== activePointer) return;
      activePointer = null;
      pair.sx.target = 1.0;
      pair.sy.target = 1.0;
      pair.sx.velocity = -2.4;
      pair.sy.velocity = 2.8;
      startElementSpring(el, pair);
    };

    el.addEventListener('pointerup', release);
    el.addEventListener('pointercancel', release);
    el.addEventListener('pointerleave', release);
  }

  static bounceJoyfully(el: HTMLElement | null): void {
    if (!el) return;
    const pair = getOrCreateSpringPair(el);
    pair.sx.position = 1.16;
    pair.sy.position = 0.84;
    pair.sx.target = 1.0;
    pair.sy.target = 1.0;
    pair.sx.velocity = -3.0;
    pair.sy.velocity = 3.6;
    startElementSpring(el, pair);
  }
}

/**
 * Калібрує HTMLCanvasElement під Retina @2x дисплей iPad Pro 10.5" (2224×1668 px)
 * та повертає логічні розміри у точках (pt) і поточний 2D-контекст.
 */
export function syncRetinaCanvas(
  canvas: HTMLCanvasElement,
  logicalWidth?: number,
  logicalHeight?: number
): { ctx: CanvasRenderingContext2D | null; width: number; height: number; dpr: number } {
  let rawW = logicalWidth && logicalWidth > 0 ? logicalWidth : canvas.clientWidth;
  let rawH = logicalHeight && logicalHeight > 0 ? logicalHeight : canvas.clientHeight;
  if (!rawW || !rawH) {
    const rect = canvas.getBoundingClientRect();
    rawW = rawW || rect.width;
    rawH = rawH || rect.height;
  }
  const width = Math.max(1, Math.round(rawW || window.innerWidth));
  const height = Math.max(1, Math.round(rawH || window.innerHeight));
  const dpr = Math.min(2, Math.max(1, window.devicePixelRatio || 2));
  const targetW = Math.round(width * dpr);
  const targetH = Math.round(height * dpr);

  if (canvas.width !== targetW || canvas.height !== targetH) {
    canvas.width = targetW;
    canvas.height = targetH;
  }

  const ctx = canvas.getContext('2d');
  if (ctx) {
    if (typeof ctx.roundRect !== 'function') {
      (ctx as CanvasRenderingContext2D & { roundRect: (...a: number[]) => void }).roundRect = function (
        x: number,
        y: number,
        w: number,
        h: number,
        r: number = 0
      ): void {
        const rad = Math.min(r, Math.abs(w) * 0.5, Math.abs(h) * 0.5);
        this.moveTo(x + rad, y);
        this.lineTo(x + w - rad, y);
        this.quadraticCurveTo(x + w, y, x + w, y + rad);
        this.lineTo(x + w, y + h - rad);
        this.quadraticCurveTo(x + w, y + h, x + w - rad, y + h);
        this.lineTo(x + rad, y + h);
        this.quadraticCurveTo(x, y + h, x, y + h - rad);
        this.lineTo(x, y + rad);
        this.quadraticCurveTo(x, y, x + rad, y);
      };
    }
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  return { ctx, width, height, dpr };
}
