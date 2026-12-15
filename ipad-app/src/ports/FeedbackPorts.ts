/**
 * Чисті порти аудіо/візуального зворотного зв'язку та єдині педагогічні правила сесії
 * (відокремлюють ігрову логіку від DOM та Web Audio).
 */

export type RevivalAnimationId =
  | 'BOUNCE_JOY'
  | 'FLOAT_BUBBLES'
  | 'WARM_HEARTS'
  | 'FLUTTER_FLY'
  | 'ZOOM_SPIN';

export interface AudioFeedbackPort {
  playEffect(clipId: string): void;
  playVoice(clipId: string): void;
  startLoop(clipId: string): void;
  stopLoop(): void;
  cancelAll(): void;
}

export interface VisualEffectsPort {
  triggerWordRevival(targetEl: HTMLElement, animId: RevivalAnimationId | string): void;
  celebrateStreakMilestone(streakCount: number): void;
  highlightSmartHint(): void;
}

export class GameSessionRules {
  static readonly MISTAKES_BEFORE_SMART_HINT = 2;
  static readonly STREAK_MILESTONE_STEP = 3;
  static readonly BUBBLE_PARTY_STAR_STEP = 5;
  private static readonly activeRevivalTimers = new WeakMap<HTMLElement, number[]>();

  static shouldActivateSmartHint(wrongAttempts: number, alreadyShown: boolean): boolean {
    return !alreadyShown && wrongAttempts >= GameSessionRules.MISTAKES_BEFORE_SMART_HINT;
  }

  static cancelElementRevival(imgEl: HTMLElement | null): void {
    if (!imgEl) return;
    const ids = GameSessionRules.activeRevivalTimers.get(imgEl);
    if (ids) {
      for (const id of ids) window.clearTimeout(id);
      GameSessionRules.activeRevivalTimers.delete(imgEl);
    }
  }

  /**
   * Застосовує живу 1.5-секундну мікро-анімацію «Оживлення слова» до ілюстрації персонажа.
   */
  static playElementRevival(imgEl: HTMLElement | null, animId?: string): void {
    if (!imgEl) return;
    GameSessionRules.cancelElementRevival(imgEl);
    const timers: number[] = [];
    GameSessionRules.activeRevivalTimers.set(imgEl, timers);
    const schedule = (delayMs: number, transform: string): void => {
      timers.push(
        window.setTimeout(() => {
          if (!imgEl.isConnected) return;
          imgEl.style.transform = transform;
        }, delayMs)
      );
    };

    const mode = animId || 'BOUNCE_JOY';
    if (mode === 'WARM_HEARTS') {
      imgEl.style.transform = 'scale(1.18) rotate(-4deg)';
      schedule(220, 'scale(1.12) rotate(4deg)');
      schedule(440, 'scale(1.16) rotate(0deg)');
      schedule(760, 'scale(1.06)');
    } else if (mode === 'FLOAT_BUBBLES') {
      imgEl.style.transform = 'translateY(-14px) scale(1.14)';
      schedule(260, 'translateY(-4px) rotate(5deg) scale(1.10)');
      schedule(620, 'translateY(0px) scale(1.06)');
    } else if (mode === 'FLUTTER_FLY') {
      imgEl.style.transform = 'translateY(-12px) rotate(-9deg) scale(1.15)';
      schedule(180, 'translateY(-16px) rotate(9deg) scale(1.15)');
      schedule(360, 'translateY(-8px) rotate(-5deg) scale(1.12)');
      schedule(600, 'translateY(0px) rotate(0deg) scale(1.06)');
    } else if (mode === 'ZOOM_SPIN') {
      imgEl.style.transform = 'translateX(14px) rotate(8deg) scale(1.16)';
      schedule(240, 'translateX(-8px) rotate(-6deg) scale(1.14)');
      schedule(560, 'translateX(0px) rotate(0deg) scale(1.06)');
    } else {
      imgEl.style.transform = 'scale(1.20) translateY(-10px)';
      schedule(240, 'scale(1.08) rotate(5deg)');
      schedule(520, 'scale(1.06) rotate(0deg)');
    }
  }
}
