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

  static shouldActivateSmartHint(wrongAttempts: number, alreadyShown: boolean): boolean {
    return !alreadyShown && wrongAttempts >= GameSessionRules.MISTAKES_BEFORE_SMART_HINT;
  }

  /**
   * Застосовує живу 1.5-секундну мікро-анімацію «Оживлення слова» до ілюстрації персонажа.
   */
  static playElementRevival(imgEl: HTMLElement | null, animId?: string): void {
    if (!imgEl) return;
    const mode = animId || 'BOUNCE_JOY';
    if (mode === 'WARM_HEARTS') {
      imgEl.style.transform = 'scale(1.18) rotate(-4deg)';
      setTimeout(() => { imgEl.style.transform = 'scale(1.12) rotate(4deg)'; }, 220);
      setTimeout(() => { imgEl.style.transform = 'scale(1.16) rotate(0deg)'; }, 440);
      setTimeout(() => { imgEl.style.transform = 'scale(1.06)'; }, 760);
    } else if (mode === 'FLOAT_BUBBLES') {
      imgEl.style.transform = 'translateY(-14px) scale(1.14)';
      setTimeout(() => { imgEl.style.transform = 'translateY(-4px) rotate(5deg) scale(1.10)'; }, 260);
      setTimeout(() => { imgEl.style.transform = 'translateY(0px) scale(1.06)'; }, 620);
    } else if (mode === 'FLUTTER_FLY') {
      imgEl.style.transform = 'translateY(-12px) rotate(-9deg) scale(1.15)';
      setTimeout(() => { imgEl.style.transform = 'translateY(-16px) rotate(9deg) scale(1.15)'; }, 180);
      setTimeout(() => { imgEl.style.transform = 'translateY(-8px) rotate(-5deg) scale(1.12)'; }, 360);
      setTimeout(() => { imgEl.style.transform = 'translateY(0px) rotate(0deg) scale(1.06)'; }, 600);
    } else if (mode === 'ZOOM_SPIN') {
      imgEl.style.transform = 'translateX(14px) rotate(8deg) scale(1.16)';
      setTimeout(() => { imgEl.style.transform = 'translateX(-8px) rotate(-6deg) scale(1.14)'; }, 240);
      setTimeout(() => { imgEl.style.transform = 'translateX(0px) rotate(0deg) scale(1.06)'; }, 560);
    } else {
      imgEl.style.transform = 'scale(1.20) translateY(-10px)';
      setTimeout(() => { imgEl.style.transform = 'scale(1.08) rotate(5deg)'; }, 240);
      setTimeout(() => { imgEl.style.transform = 'scale(1.06) rotate(0deg)'; }, 520);
    }
  }
}
