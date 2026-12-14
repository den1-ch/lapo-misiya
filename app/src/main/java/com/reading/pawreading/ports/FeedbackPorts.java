package com.reading.pawreading.ports;

/**
 * Чисті порти аудіо/візуального зворотного зв'язку та єдині педагогічні правила сесії
 * (не залежать від Android View чи Activity — 100% тестуються у JVM).
 */
public final class FeedbackPorts {

    private FeedbackPorts() {}

    public enum RevivalAnimation {
        BOUNCE_JOY,
        FLOAT_BUBBLES,
        WARM_HEARTS,
        FLUTTER_FLY,
        ZOOM_SPIN;

        public static RevivalAnimation fromId(String id) {
            if (id == null) return BOUNCE_JOY;
            try {
                return RevivalAnimation.valueOf(id);
            } catch (IllegalArgumentException ex) {
                return BOUNCE_JOY;
            }
        }
    }

    public interface AudioFeedbackPort {
        void playEffect(int rawResId);
        void playVoice(int rawResId);
        void startLoop(int rawResId);
        void stopLoop();
        void cancelAll();
    }

    public interface VisualEffectsPort {
        void triggerWordRevival(RevivalAnimation animation);
        void celebrateStreakMilestone(int streakCount);
        void highlightSmartHint();
    }

    /**
     * Єдині дитячі UX-правила підказок та нагород для всіх 4 міні-ігор (4 роки).
     */
    public static final class GameSessionRules {
        public static final int MISTAKES_BEFORE_SMART_HINT = 2;
        public static final int STREAK_MILESTONE_STEP = 3;
        public static final int BUBBLE_PARTY_STAR_STEP = 5;

        public static boolean shouldActivateSmartHint(int wrongAttempts, boolean alreadyShown) {
            return !alreadyShown && wrongAttempts >= MISTAKES_BEFORE_SMART_HINT;
        }
    }

    /**
     * Чистий ідемпотентний трекер колбека скасування активної аудіо-послідовності (Рівень 2).
     * Гарантує виклик {@code onCancel} рівно один раз при перериванні та нуль викликів після штатного завершення.
     */
    public static final class SequenceCancelTracker {
        private Runnable pendingOnCancel;

        public void arm(Runnable onCancel) {
            this.pendingOnCancel = onCancel;
        }

        public void disarm() {
            this.pendingOnCancel = null;
        }

        public boolean isArmed() {
            return pendingOnCancel != null;
        }

        public void cancelAndNotify() {
            Runnable cb = pendingOnCancel;
            pendingOnCancel = null;
            if (cb != null) {
                cb.run();
            }
        }
    }

    /**
     * Ідемпотентний шлюз переходу до наступного раунду після перемоги (Рівень 2).
     * Запобігає подвійному інкременту раунду та зберігає бонусне «Свято бульбашок» при перериванні аудіо.
     */
    public static final class RoundTransitionGate {
        private boolean pending;
        private boolean bubblePartyPending;

        public void reset() {
            pending = false;
            bubblePartyPending = false;
        }

        public void arm(boolean withBubbleParty) {
            pending = true;
            bubblePartyPending = withBubbleParty;
        }

        public boolean isPending() {
            return pending;
        }

        public boolean hasPendingBubbleParty() {
            return bubblePartyPending;
        }

        public boolean consumeAndRun(Runnable onBubbleParty, Runnable onNextRound) {
            if (!pending) return false;
            pending = false;
            boolean startParty = bubblePartyPending;
            bubblePartyPending = false;
            if (startParty && onBubbleParty != null) {
                onBubbleParty.run();
            } else if (onNextRound != null) {
                onNextRound.run();
            }
            return true;
        }
    }
}
