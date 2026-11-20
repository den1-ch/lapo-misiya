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
}
