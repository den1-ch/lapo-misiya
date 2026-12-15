/**
 * Жива річкова сцена «Місток складів» v3.0 (120Hz ProMotion Canvas 2D) для iPad Pro 10.5":
 * - Іскриста блакитна річка з пінними берегами, хвильками та інтерактивними кругами на воді
 * - 2 жабки на лататті з лотосами (стрибають параболою при проїзді Тосі або при дотику!)
 * - 2 жовті качечки з V-подібним слідом на воді (крякають і пускають бризки при дотику!)
 * - 1 прямий райдужний місток (7 дощечок) або 2 розгалужені дерев'яні містки на 2 острови (по 6 дощечок)
 * - Тактильний прогин дощечки під колесами пікапа (+6.5pt) та підсвічування пройдених дощечок (-3.5pt)
 * - v3.0 «Acoustic Fusion Beam» (райдужний магнітний промінь злиття звуків) + хмарки-нотки ♪ і сердечка ♥
 */

import { proMotionLoop, syncRetinaCanvas } from '../engine/JuicySpring';

interface WaterRipple {
  x: number;
  y: number;
  radius: number;
  maxRadius: number;
  alpha: number;
}

interface ExhaustNotePuff {
  x: number;
  y: number;
  vx: number;
  vy: number;
  size: number;
  alpha: number;
  kind: 'note' | 'heart';
  color: string;
  rotRad: number;
}

const PLANK_RAINBOW = [
  '#FF7043',
  '#FFA726',
  '#FFCA28',
  '#66BB6A',
  '#29B6F6',
  '#5C6BC0',
  '#AB47BC',
];

export type CritterHitType = 'frog' | 'duck' | null;

export class BridgeRiverCanvas {
  static readonly BRIDGE_START_T = 0.21;
  static readonly BRIDGE_END_T = 0.99;

  readonly canvas: HTMLCanvasElement;

  private twoIslandsMode: boolean = false;
  private targetBranch: number = 0; // 0 = прямий або верхній острів, 1 = нижній острів
  private activeBranch: number = 0;
  private progress: number = 0; // 0.0 .. 1.0
  private fusionBeamTarget: { x: number; y: number } | null = null;
  private pickupCargoAnchor: { x: number; y: number } | null = null;

  private phaseSec: number = 0;
  private ripples: WaterRipple[] = [];
  private puffs: ExhaustNotePuff[] = [];

  private frog1Jump: number = -1;
  private frog2Jump: number = -1;
  private frog1AutoTriggered: boolean = false;
  private frog2AutoTriggered: boolean = false;

  private widthPt: number = 1112;
  private heightPt: number = 834;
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

  setMode(twoIslands: boolean, targetBranch: number = 0): void {
    this.twoIslandsMode = twoIslands;
    this.targetBranch = targetBranch;
    this.activeBranch = 0;
    this.progress = 0;
    this.frog1AutoTriggered = false;
    this.frog2AutoTriggered = false;
  }

  resetRound(targetBranch: number): void {
    this.targetBranch = targetBranch;
    this.activeBranch = 0;
    this.progress = 0;
    this.frog1AutoTriggered = false;
    this.frog2AutoTriggered = false;
  }

  setProgress(progress: number, branch: number = 0): void {
    const clamped = Math.max(0, Math.min(1, progress));
    this.progress = clamped;
    this.activeBranch = branch;

    if (!this.frog1AutoTriggered && clamped >= 0.26) {
      this.frog1AutoTriggered = true;
      this.frog1Jump = 0;
      this.addRipple(this.widthPt * 0.37, this.heightPt * 0.28, 46);
    }
    if (!this.frog2AutoTriggered && clamped >= 0.66) {
      this.frog2AutoTriggered = true;
      this.frog2Jump = 0;
      this.addRipple(this.widthPt * 0.58, this.heightPt * 0.79, 46);
    }
  }

  setFusionAnchors(
    cargoPt: { x: number; y: number } | null,
    targetVowelPt: { x: number; y: number } | null
  ): void {
    this.pickupCargoAnchor = cargoPt;
    this.fusionBeamTarget = targetVowelPt;
  }

  emitExhaustPuff(x: number, y: number): void {
    if (this.puffs.length > 26) {
      this.puffs.shift();
    }
    const isHeart = Math.random() < 0.34;
    const noteColors = ['#0284C7', '#7C3AED', '#0EA5E9'];
    this.puffs.push({
      x,
      y,
      vx: -28 - Math.random() * 24,
      vy: -38 - Math.random() * 26,
      size: isHeart ? 15 : 19,
      alpha: 0.96,
      kind: isHeart ? 'heart' : 'note',
      color: isHeart ? '#FB7185' : noteColors[Math.floor(Math.random() * noteColors.length)],
      rotRad: (Math.random() - 0.5) * 0.4,
    });
  }

  addRipple(x: number, y: number, maxRadius: number = 52): void {
    if (this.ripples.length > 18) {
      this.ripples.shift();
    }
    this.ripples.push({ x, y, radius: 6, maxRadius, alpha: 0.85 });
  }

  /**
   * Обчислює координати (x, y) точки вздовж містка для поточного progress (0..1) та гілки (0 або 1).
   */
  getBridgePoint(progress: number, branch: number = 0, w: number = this.widthPt, h: number = this.heightPt): { x: number; y: number } {
    const t = Math.max(0, Math.min(1, progress));
    const startX = w * 0.14;
    const endX = w * 0.75;
    const x = startX + (endX - startX) * t;

    if (!this.twoIslandsMode) {
      const arch = Math.sin(t * Math.PI) * -14;
      return { x, y: h * 0.56 + arch };
    }

    const startY = h * 0.56;
    const endY = branch === 0 ? h * 0.33 : h * 0.75;
    // Плавна S-крива від спільного лівого берега до обраного острова
    const ease = t * t * (3 - 2 * t);
    const arch = Math.sin(t * Math.PI) * -8;
    return {
      x,
      y: startY + (endY - startY) * ease + arch,
    };
  }

  getVowelIslandAnchor(branch: number = 0, w: number = this.widthPt, h: number = this.heightPt): { x: number; y: number } {
    if (!this.twoIslandsMode) {
      return { x: w * 0.915, y: h * 0.45 };
    }
    return {
      x: w * 0.915,
      y: branch === 0 ? h * 0.28 : h * 0.74,
    };
  }

  getDimensions(): { width: number; height: number } {
    return { width: this.widthPt, height: this.heightPt };
  }

  getActivePlankIndex(progress: number = this.progress): number {
    const startT = BridgeRiverCanvas.BRIDGE_START_T;
    if (progress < startT) return -1;
    const plankCount = this.twoIslandsMode ? 6 : 7;
    const norm = (progress - startT) / (BridgeRiverCanvas.BRIDGE_END_T - startT);
    return Math.min(plankCount - 1, Math.floor(norm * plankCount));
  }

  /**
   * Перевіряє, чи дитина торкнулася жабки, качечки або води.
   */
  handleSceneTap(tx: number, ty: number): CritterHitType {
    const w = this.widthPt;
    const h = this.heightPt;

    // Жабка 1 і Жабка 2
    const f1x = w * 0.37;
    const f1y = h * 0.27;
    if (Math.hypot(tx - f1x, ty - f1y) <= 48) {
      this.frog1Jump = 0;
      this.addRipple(f1x, f1y, 56);
      return 'frog';
    }

    const f2x = w * 0.58;
    const f2y = h * 0.80;
    if (Math.hypot(tx - f2x, ty - f2y) <= 48) {
      this.frog2Jump = 0;
      this.addRipple(f2x, f2y, 56);
      return 'frog';
    }

    // Качечки 1 і 2
    const d1Pos = this.getDuckPosition(0, w, h);
    if (Math.hypot(tx - d1Pos.x, ty - d1Pos.y) <= 46) {
      this.addRipple(d1Pos.x, d1Pos.y, 54);
      return 'duck';
    }

    const d2Pos = this.getDuckPosition(1, w, h);
    if (Math.hypot(tx - d2Pos.x, ty - d2Pos.y) <= 46) {
      this.addRipple(d2Pos.x, d2Pos.y, 54);
      return 'duck';
    }

    // Дотик по річці — легкі круги на воді
    if (tx > w * 0.24 && tx < w * 0.76) {
      this.addRipple(tx, ty, 44);
    }
    return null;
  }

  private getDuckPosition(idx: number, w: number, h: number): { x: number; y: number; dir: number } {
    const t = this.phaseSec;
    if (idx === 0) {
      const s = Math.sin(t * 0.28);
      const dir = Math.cos(t * 0.28) >= 0 ? 1 : -1;
      return { x: w * 0.51 + s * (w * 0.06), y: Math.max(h * 0.18 + 20, h * 0.22 + Math.sin(t * 0.8) * 1.8), dir };
    }
    const s = Math.sin(t * 0.24 + 2.1);
    const dir = Math.cos(t * 0.24 + 2.1) >= 0 ? 1 : -1;
    return { x: w * 0.44 + s * (w * 0.065), y: h * 0.86 + Math.cos(t * 0.75) * 1.8, dir };
  }

  private stepPhysics(dt: number): void {
    this.phaseSec += dt;

    if (this.frog1Jump >= 0) {
      this.frog1Jump += dt * 1.9;
      if (this.frog1Jump >= 1) this.frog1Jump = -1;
    }
    if (this.frog2Jump >= 0) {
      this.frog2Jump += dt * 1.9;
      if (this.frog2Jump >= 1) this.frog2Jump = -1;
    }

    for (let i = this.ripples.length - 1; i >= 0; i--) {
      const r = this.ripples[i];
      r.radius += 58 * dt;
      r.alpha = Math.max(0, 0.85 * (1 - r.radius / r.maxRadius));
      if (r.radius >= r.maxRadius || r.alpha <= 0.02) {
        this.ripples.splice(i, 1);
      }
    }

    for (let i = this.puffs.length - 1; i >= 0; i--) {
      const p = this.puffs[i];
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      p.size += 12 * dt;
      p.alpha -= 1.05 * dt;
      if (p.alpha <= 0.02) {
        this.puffs.splice(i, 1);
      }
    }
  }

  private render(): void {
    const { ctx, width: w, height: h } = syncRetinaCanvas(this.canvas);
    if (!ctx || w <= 2 || h <= 2) return;
    this.widthPt = w;
    this.heightPt = h;

    const t = this.phaseSec;

    // 1. Сонячне небо та зелений горизонт
    const skyGrad = ctx.createLinearGradient(0, 0, 0, h * 0.30);
    skyGrad.addColorStop(0, '#7DD3FC');
    skyGrad.addColorStop(1, '#E0F2FE');
    ctx.fillStyle = skyGrad;
    ctx.fillRect(0, 0, w, h * 0.24);

    // Хмаринки в небі (з moveTo перед кожним колом — без вирізу на правому краю)
    ctx.fillStyle = 'rgba(255, 255, 255, 0.85)';
    const cx1 = ((t * 14) % (w + 240)) - 120;
    const cx2 = ((t * 9 + w * 0.52) % (w + 240)) - 120;
    for (const puffs of [
      [[cx1, h * 0.11, 24], [cx1 + 22, h * 0.12, 19], [cx1 - 20, h * 0.12, 18]],
      [[cx2, h * 0.09, 20], [cx2 + 18, h * 0.10, 16]],
    ]) {
      ctx.beginPath();
      for (const [px, py, pr] of puffs) { ctx.moveTo(px + pr, py); ctx.arc(px, py, pr, 0, Math.PI * 2); }
      ctx.fill();
    }

    // Трава луків ліворуч/праворуч та фонове русло
    const grassGrad = ctx.createLinearGradient(0, h * 0.18, 0, h);
    grassGrad.addColorStop(0, '#86EFAC');
    grassGrad.addColorStop(0.35, '#4ADE80');
    grassGrad.addColorStop(1, '#22C55E');
    ctx.fillStyle = grassGrad;
    ctx.fillRect(0, h * 0.18, w, h * 0.82);

    // 2. Іскриста блакитна Річка Складів по центру
    this.drawRiver(ctx, w, h, t);

    // 3. Береги та острівці голосних із пальмою та квітами
    this.drawShoresAndIslands(ctx, w, h, t);

    // 4. Мешканці річки: латаття з жабками та жовті качечки
    this.drawFrogOnLilyPad(ctx, w * 0.37, h * 0.27, this.frog1Jump, t);
    this.drawFrogOnLilyPad(ctx, w * 0.58, h * 0.80, this.frog2Jump, t + 1.4);

    const d1 = this.getDuckPosition(0, w, h);
    const d2 = this.getDuckPosition(1, w, h);
    this.drawDuckling(ctx, d1.x, d1.y, d1.dir);
    this.drawDuckling(ctx, d2.x, d2.y, d2.dir);

    // 5. Дерев'яні дощечки містка (1 прямий або 2 розгалужені з пружним прогином!)
    if (!this.twoIslandsMode) {
      this.drawPlankBridge(ctx, 7, 0, true, w, h);
    } else {
      // Спочатку малюємо неактивну гілку, потім активну поверх
      const other = this.activeBranch === 0 ? 1 : 0;
      this.drawPlankBridge(ctx, 6, other, false, w, h);
      this.drawPlankBridge(ctx, 6, this.activeBranch, true, w, h);
    }

    // 6. v3.0 Acoustic Fusion Beam (коли пікап везе приголосну ближче до острова голосної!)
    if (
      this.progress >= 0.38 &&
      this.progress < 0.96 &&
      this.pickupCargoAnchor &&
      this.fusionBeamTarget &&
      (!this.twoIslandsMode || this.activeBranch === this.targetBranch)
    ) {
      this.drawAcousticFusionBeam(ctx, this.pickupCargoAnchor, this.fusionBeamTarget, t);
    }

    // 7. Музичні нотки ♪ і сердечка ♥ з вихлопної труби пікапа
    this.drawExhaustPuffs(ctx);
  }

  private drawRiver(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    const leftBank = w * 0.25;
    const rightBank = w * 0.75;

    const riverGrad = ctx.createLinearGradient(leftBank, 0, rightBank, 0);
    riverGrad.addColorStop(0, '#38BDF8');
    riverGrad.addColorStop(0.5, '#0EA5E9');
    riverGrad.addColorStop(1, '#38BDF8');

    ctx.save();
    ctx.beginPath();
    ctx.moveTo(leftBank, h * 0.18);
    for (let y = h * 0.18; y <= h + 20; y += 36) {
      const wave = Math.sin(y * 0.025 + t * 0.65) * 10;
      ctx.lineTo(leftBank + wave, y);
    }
    ctx.lineTo(rightBank, h + 20);
    for (let y = h + 20; y >= h * 0.18; y -= 36) {
      const wave = Math.cos(y * 0.025 + t * 0.55) * 10;
      ctx.lineTo(rightBank + wave, y);
    }
    ctx.closePath();
    ctx.fillStyle = riverGrad;
    ctx.fill();

    // М'яка біла піна вздовж берегів
    ctx.strokeStyle = 'rgba(224, 242, 254, 0.82)';
    ctx.lineWidth = 7;
    ctx.stroke();

    // Рухомі вертикальні хвильки-відблиски
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.42)';
    ctx.lineWidth = 3;
    ctx.lineCap = 'round';
    const flowOffset = (t * 16) % 90;
    for (let col = 0; col < 4; col++) {
      const wx = leftBank + (rightBank - leftBank) * (0.2 + col * 0.2);
      for (let wy = h * 0.18 + 14 + flowOffset; wy < h; wy += 90) {
        ctx.beginPath();
        ctx.moveTo(wx - 14, wy);
        ctx.quadraticCurveTo(wx, wy - 5, wx + 14, wy);
        ctx.stroke();
      }
    }

    // Круги на воді (WaterRipples)
    for (const r of this.ripples) {
      ctx.strokeStyle = `rgba(255, 255, 255, ${r.alpha.toFixed(3)})`;
      ctx.lineWidth = 2.6;
      ctx.beginPath();
      ctx.ellipse(r.x, r.y, r.radius, r.radius * 0.58, 0, 0, Math.PI * 2);
      ctx.stroke();
    }
    ctx.restore();
  }

  private drawShoresAndIslands(ctx: CanvasRenderingContext2D, w: number, h: number, t: number): void {
    // Лівий стартовий піщано-трав'яний мис
    ctx.fillStyle = '#FDE68A';
    ctx.beginPath();
    ctx.ellipse(w * 0.12, h * 0.58, w * 0.16, h * 0.25, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#4ADE80';
    ctx.beginPath();
    ctx.ellipse(w * 0.10, h * 0.58, w * 0.14, h * 0.22, 0, 0, Math.PI * 2);
    ctx.fill();

    if (!this.twoIslandsMode) {
      this.drawIslandWithPalm(ctx, w * 0.87, h * 0.56, w * 0.15, h * 0.23, t, true);
    } else {
      this.drawIslandWithPalm(ctx, w * 0.87, h * 0.35, w * 0.14, h * 0.16, t, true);
      this.drawIslandWithPalm(ctx, w * 0.87, h * 0.76, w * 0.14, h * 0.16, t + 1.2, false);
    }
  }

  private drawIslandWithPalm(
    ctx: CanvasRenderingContext2D,
    cx: number,
    cy: number,
    rx: number,
    ry: number,
    t: number,
    withPalm: boolean
  ): void {
    // Піщана облямівка острова
    ctx.fillStyle = '#FDE68A';
    ctx.beginPath();
    ctx.ellipse(cx, cy, rx * 1.1, ry * 1.1, 0, 0, Math.PI * 2);
    ctx.fill();

    // Смарагдова галявина острова
    ctx.fillStyle = '#4ADE80';
    ctx.beginPath();
    ctx.ellipse(cx + rx * 0.06, cy, rx * 0.94, ry * 0.92, 0, 0, Math.PI * 2);
    ctx.fill();

    if (withPalm) {
      const px = cx + rx * 0.44;
      const py = cy - ry * 0.28;
      const sway = Math.sin(t * 2.1) * 5;

      ctx.strokeStyle = '#92400E';
      ctx.lineWidth = 9;
      ctx.lineCap = 'round';
      ctx.beginPath();
      ctx.moveTo(px, py + 24);
      ctx.quadraticCurveTo(px + 8, py - 24, px + sway, py - 66);
      ctx.stroke();

      const topX = px + sway;
      const topY = py - 66;
      ctx.fillStyle = '#16A34A';
      for (const ang of [-2.4, -1.6, -0.7, 0.2, 0.9]) {
        ctx.save();
        ctx.translate(topX, topY);
        ctx.rotate(ang);
        ctx.beginPath();
        ctx.ellipse(22, 0, 24, 7.5, 0, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }
    }
  }

  private drawPlankBridge(
    ctx: CanvasRenderingContext2D,
    plankCount: number,
    branch: number,
    isSelectedBranch: boolean,
    w: number,
    h: number
  ): void {
    // Дві поздовжні канати-опори під дощечками (починаються від лівого берега річки, праворуч від переднього колеса пікапа)
    const tStart = BridgeRiverCanvas.BRIDGE_START_T;
    const tSpan = BridgeRiverCanvas.BRIDGE_END_T - tStart;
    for (const railOffset of [-20, 20]) {
      ctx.strokeStyle = '#78350F';
      ctx.lineWidth = 5;
      ctx.beginPath();
      for (let s = 0; s <= 24; s++) {
        const pt = this.getBridgePoint(tStart + (s / 24) * tSpan, branch, w, h);
        if (s === 0) ctx.moveTo(pt.x, pt.y + railOffset);
        else ctx.lineTo(pt.x, pt.y + railOffset);
      }
      ctx.stroke();
    }

    const plankW = this.twoIslandsMode ? 44 : 50;
    const plankH = this.twoIslandsMode ? 60 : 78;

    for (let i = 0; i < plankCount; i++) {
      const plankT = tStart + ((i + 0.5) / plankCount) * tSpan;
      const pt = this.getBridgePoint(plankT, branch, w, h);
      if (i === 0 && isSelectedBranch) {
        this.canvas.dataset.firstPlankLeft = (pt.x - plankW * 0.5).toFixed(1);
      }

      const distToTruck = Math.abs(this.progress - plankT);
      const isUnderWheels = isSelectedBranch && this.progress >= tStart - 0.02 && distToTruck < 0.085;
      const isLit = isSelectedBranch && this.progress >= plankT - 0.025;

      let flexY = 0;
      if (isUnderWheels) {
        flexY = 6.5 * (1 - distToTruck / 0.085); // Дощечка пружно прогинається під вагою пікапа!
      } else if (isLit) {
        flexY = -3.5; // Засвічені пройдені дощечки піднімаються
      }

      const fill = isLit ? PLANK_RAINBOW[i % PLANK_RAINBOW.length] : '#B45309';
      const border = isLit ? '#FFFFFF' : '#78350F';

      ctx.save();
      ctx.translate(pt.x, pt.y + flexY);

      // Тінь дощечки на воді
      ctx.fillStyle = 'rgba(12, 74, 110, 0.22)';
      ctx.beginPath();
      ctx.roundRect(-plankW * 0.5, -plankH * 0.5 + 7, plankW, plankH, 11);
      ctx.fill();

      // Корпус дощечки
      ctx.fillStyle = fill;
      ctx.strokeStyle = border;
      ctx.lineWidth = isLit ? 3 : 2.2;
      ctx.beginPath();
      ctx.roundRect(-plankW * 0.5, -plankH * 0.5, plankW, plankH, 11);
      ctx.fill();
      ctx.stroke();

      // Цвяшки по кутах дощечки
      ctx.fillStyle = isLit ? 'rgba(255,255,255,0.85)' : '#451A03';
      for (const ny of [-plankH * 0.34, plankH * 0.34]) {
        ctx.beginPath();
        ctx.arc(0, ny, 2.8, 0, Math.PI * 2);
        ctx.fill();
      }

      ctx.restore();
    }
  }

  private drawAcousticFusionBeam(
    ctx: CanvasRenderingContext2D,
    from: { x: number; y: number },
    to: { x: number; y: number },
    t: number
  ): void {
    const strength = Math.min(1, (this.progress - 0.38) / 0.45);
    const pulse = 1 + Math.sin(t * 10) * 0.16;
    const midX = (from.x + to.x) * 0.5;
    const midY = Math.min(from.y, to.y) - 28 * (1 - strength * 0.4);

    ctx.save();
    ctx.lineCap = 'round';

    // Зовнішнє рожево-коралове сяйво Букваря
    ctx.strokeStyle = `rgba(251, 113, 133, ${(0.34 * strength).toFixed(3)})`;
    ctx.lineWidth = 20 * pulse;
    ctx.beginPath();
    ctx.moveTo(from.x, from.y);
    ctx.quadraticCurveTo(midX, midY, to.x, to.y);
    ctx.stroke();

    // Середнє сонячно-золоте ядро
    ctx.strokeStyle = `rgba(250, 204, 21, ${(0.68 * strength).toFixed(3)})`;
    ctx.lineWidth = 10 * pulse;
    ctx.beginPath();
    ctx.moveTo(from.x, from.y);
    ctx.quadraticCurveTo(midX, midY, to.x, to.y);
    ctx.stroke();

    // Біла серцевина
    ctx.strokeStyle = `rgba(255, 255, 255, ${(0.88 * strength).toFixed(3)})`;
    ctx.lineWidth = 3.6;
    ctx.beginPath();
    ctx.moveTo(from.x, from.y);
    ctx.quadraticCurveTo(midX, midY, to.x, to.y);
    ctx.stroke();

    // 4 біжучі магнітні іскорки вздовж променя злиття
    for (let i = 0; i < 4; i++) {
      const u = ((t * 1.65 + i * 0.25) % 1);
      const inv = 1 - u;
      const sx = inv * inv * from.x + 2 * inv * u * midX + u * u * to.x;
      const sy = inv * inv * from.y + 2 * inv * u * midY + u * u * to.y;
      ctx.fillStyle = i % 2 === 0 ? '#FEF08A' : '#FFFFFF';
      ctx.beginPath();
      ctx.arc(sx, sy, 5.5, 0, Math.PI * 2);
      ctx.fill();
    }

    ctx.restore();
  }

  private drawExhaustPuffs(ctx: CanvasRenderingContext2D): void {
    if (this.puffs.length === 0) return;
    ctx.save();
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    for (const p of this.puffs) {
      ctx.save();
      ctx.globalAlpha = Math.max(0, p.alpha);
      ctx.translate(p.x, p.y);
      ctx.rotate(p.rotRad);
      ctx.fillStyle = p.color;
      ctx.font = `800 ${Math.round(p.size)}px ui-rounded, "SF Pro Rounded", -apple-system, sans-serif`;
      ctx.fillText(p.kind === 'heart' ? '♥' : '♪', 0, 0);
      ctx.restore();
    }
    ctx.restore();
  }

  private drawFrogOnLilyPad(
    ctx: CanvasRenderingContext2D,
    cx: number,
    cy: number,
    jumpProg: number,
    t: number
  ): void {
    // Латаття з вирізом та рожевим лотосом
    ctx.fillStyle = '#22C55E';
    ctx.beginPath();
    ctx.ellipse(cx, cy + 6, 28, 17, 0, 0.25, Math.PI * 2 - 0.25);
    ctx.lineTo(cx, cy + 6);
    ctx.closePath();
    ctx.fill();

    // Рожева квіточка лотоса збоку латаття
    ctx.fillStyle = '#F472B6';
    ctx.beginPath();
    ctx.arc(cx - 19, cy + 2, 6, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#FEF08A';
    ctx.beginPath();
    ctx.arc(cx - 19, cy + 2, 2.5, 0, Math.PI * 2);
    ctx.fill();

    // Параболічний стрибок жабки
    const jumpArcY = jumpProg >= 0 ? -Math.sin(jumpProg * Math.PI) * 38 : Math.sin(t * 2.5) * 1.5;
    const fy = cy + jumpArcY;

    ctx.fillStyle = '#16A34A';
    ctx.beginPath();
    ctx.ellipse(cx + 3, fy, 13, 10, 0, 0, Math.PI * 2);
    ctx.fill();

    // Вирячені веселі оченята жабки
    ctx.fillStyle = '#FFFFFF';
    ctx.beginPath();
    ctx.moveTo(cx - 3 + 4.5, fy - 9); ctx.arc(cx - 3, fy - 9, 4.5, 0, Math.PI * 2);
    ctx.moveTo(cx + 9 + 4.5, fy - 9); ctx.arc(cx + 9, fy - 9, 4.5, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#0F172A';
    ctx.beginPath();
    ctx.moveTo(cx - 3 + 2.2, fy - 9); ctx.arc(cx - 3, fy - 9, 2.2, 0, Math.PI * 2);
    ctx.moveTo(cx + 9 + 2.2, fy - 9); ctx.arc(cx + 9, fy - 9, 2.2, 0, Math.PI * 2);
    ctx.fill();
  }

  private drawDuckling(ctx: CanvasRenderingContext2D, cx: number, cy: number, dir: number): void {
    ctx.save();
    ctx.translate(cx, cy);
    ctx.scale(dir, 1);

    // V-хвилька позаду качечки
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.58)';
    ctx.lineWidth = 2.4;
    ctx.beginPath();
    ctx.moveTo(-14, 5);
    ctx.lineTo(-28, 0);
    ctx.moveTo(-14, 5);
    ctx.lineTo(-28, 10);
    ctx.stroke();

    // Тільце та голівка
    ctx.fillStyle = '#FACC15';
    ctx.beginPath();
    ctx.ellipse(0, 3, 14, 9.5, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.arc(10, -6, 8, 0, Math.PI * 2);
    ctx.fill();

    // Помаранчевий дзьобик і очко
    ctx.fillStyle = '#F97316';
    ctx.beginPath();
    ctx.ellipse(18, -5, 4.8, 2.6, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = '#0F172A';
    ctx.beginPath();
    ctx.arc(12, -7.5, 1.8, 0, Math.PI * 2);
    ctx.fill();

    ctx.restore();
  }
}
