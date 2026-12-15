package com.reading.pawreading.ui.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/**
 * Тактильна «желейна» фізика (Squash & Stretch + м'який Haptic Feedback)
 * для всіх дитячих кнопок, карток і плашок у стилі Pixar / Toca Boca.
 */
public final class JuicyTouchHelper {

    private JuicyTouchHelper() {
    }

    /**
     * Додає пружне стискання (squash 1.12x / 0.88y) при дотику та желейне повернення при відпусканні.
     * Не перехоплює клік (повертає false), тому стандартний OnClickListener працює як зазвичай.
     */
    public static void attach(View view) {
        attachInternal(view, 1.12f, 0.88f);
    }

    /**
     * Делікатніший варіант пружного стискання для великих широких карток та банерів.
     */
    public static void attachSubtle(View view) {
        attachInternal(view, 1.05f, 0.94f);
    }

    public static void attachToAll(View... views) {
        if (views == null) return;
        for (View v : views) {
            if (v != null) {
                attach(v);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private static void attachInternal(View view, float downScaleX, float downScaleY) {
        if (view == null) return;

        SpringAnimation springX = new SpringAnimation(view, DynamicAnimation.SCALE_X, 1f);
        SpringAnimation springY = new SpringAnimation(view, DynamicAnimation.SCALE_Y, 1f);

        SpringForce forceX = new SpringForce(1f)
                .setStiffness(SpringForce.STIFFNESS_LOW)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
        SpringForce forceY = new SpringForce(1f)
                .setStiffness(SpringForce.STIFFNESS_LOW)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);

        springX.setSpring(forceX);
        springY.setSpring(forceY);

        view.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) {
                return false;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                springX.cancel();
                springY.cancel();
                v.performHapticFeedback(
                        HapticFeedbackConstants.KEYBOARD_TAP,
                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                );
                v.animate()
                        .scaleX(downScaleX)
                        .scaleY(downScaleY)
                        .setDuration(75L)
                        .start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                forceX.setFinalPosition(1f);
                forceY.setFinalPosition(1f);
                springX.setStartVelocity(-2.4f);
                springY.setStartVelocity(2.8f);
                springX.start();
                springY.start();
            }
            return false;
        });
    }

    /**
     * Програмний радісний «стрибок желе» для елемента (наприклад, при правильній відповіді).
     */
    public static void bounceJoyfully(View view) {
        if (view == null) return;
        view.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        );
        view.setScaleX(1.16f);
        view.setScaleY(0.84f);

        SpringAnimation sx = new SpringAnimation(view, DynamicAnimation.SCALE_X, 1f);
        SpringAnimation sy = new SpringAnimation(view, DynamicAnimation.SCALE_Y, 1f);
        sx.getSpring()
                .setStiffness(SpringForce.STIFFNESS_LOW)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
        sy.getSpring()
                .setStiffness(SpringForce.STIFFNESS_LOW)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
        sx.setStartVelocity(-3.0f);
        sy.setStartVelocity(3.6f);
        sx.start();
        sy.start();
    }

    /**
     * Нативна заміна Lottie confetti.json: плавне розширення золотого кільця (scale 0.2 → 1.3)
     * із м'яким згасанням (alpha 1.0 → 0.0) та автоматичним приховуванням після завершення.
     */
    public static void playCelebrationRingBurst(View ringView) {
        if (ringView == null) return;
        resetCelebrationRing(ringView);

        ringView.setVisibility(View.VISIBLE);
        ringView.setScaleX(0.2f);
        ringView.setScaleY(0.2f);
        ringView.setAlpha(1f);

        ObjectAnimator scaleX = ObjectAnimator.ofFloat(ringView, View.SCALE_X, 0.2f, 1.3f);
        scaleX.setDuration(1000L);
        scaleX.setInterpolator(new DecelerateInterpolator());

        ObjectAnimator scaleY = ObjectAnimator.ofFloat(ringView, View.SCALE_Y, 0.2f, 1.3f);
        scaleY.setDuration(1000L);
        scaleY.setInterpolator(new DecelerateInterpolator());

        ObjectAnimator alpha = ObjectAnimator.ofFloat(ringView, View.ALPHA, 1f, 0f);
        alpha.setDuration(1200L);

        AnimatorSet set = new AnimatorSet();
        set.playTogether(scaleX, scaleY, alpha);
        final boolean[] cancelled = {false};
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled[0] = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (ringView.getTag() == set) {
                    ringView.setTag(null);
                }
                if (!cancelled[0]) {
                    ringView.setVisibility(View.GONE);
                }
            }
        });
        ringView.setTag(set);
        set.start();
    }

    /**
     * Скасовує активну анімацію святкового кільця (якщо триває) та приховує View.
     */
    public static void resetCelebrationRing(View ringView) {
        if (ringView == null) return;
        Object existing = ringView.getTag();
        if (existing instanceof AnimatorSet) {
            ((AnimatorSet) existing).cancel();
        }
        ringView.setTag(null);
        ringView.setVisibility(View.GONE);
        ringView.setScaleX(1f);
        ringView.setScaleY(1f);
        ringView.setAlpha(1f);
    }

    /**
     * Відтворює індивідуальну анімацію оживлення слова з {@code WordTask.getRevivalAnim()}
     * (1:1 паритет з iPadOS {@code GameSessionRules.playElementRevival}):
     * {@code WARM_HEARTS}, {@code FLOAT_BUBBLES}, {@code FLUTTER_FLY}, {@code ZOOM_SPIN}, {@code BOUNCE_JOY}.
     */
    public static AnimatorSet playWordRevivalAnimation(View target, String revivalAnim) {
        if (target == null) return null;
        cancelWordRevival(target);

        float density = target.getResources() != null
                ? target.getResources().getDisplayMetrics().density
                : 1f;
        String mode = revivalAnim != null ? revivalAnim : "BOUNCE_JOY";

        AnimatorSet set = new AnimatorSet();
        if ("WARM_HEARTS".equals(mode)) {
            set.playTogether(
                    ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1.18f, 1.12f, 1.16f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1.18f, 1.12f, 1.16f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.ROTATION, 0f, -4f, 4f, 0f, 0f)
            );
            set.setDuration(760L);
        } else if ("FLOAT_BUBBLES".equals(mode)) {
            set.playTogether(
                    ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, 0f, -14f * density, -4f * density, 0f),
                    ObjectAnimator.ofFloat(target, View.ROTATION, 0f, 0f, 5f, 0f),
                    ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1.14f, 1.10f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1.14f, 1.10f, 1.06f)
            );
            set.setDuration(620L);
        } else if ("FLUTTER_FLY".equals(mode)) {
            set.playTogether(
                    ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, 0f, -12f * density, -16f * density, -8f * density, 0f),
                    ObjectAnimator.ofFloat(target, View.ROTATION, 0f, -9f, 9f, -5f, 0f),
                    ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1.15f, 1.15f, 1.12f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1.15f, 1.15f, 1.12f, 1.06f)
            );
            set.setDuration(600L);
        } else if ("ZOOM_SPIN".equals(mode)) {
            set.playTogether(
                    ObjectAnimator.ofFloat(target, View.TRANSLATION_X, 0f, 14f * density, -8f * density, 0f),
                    ObjectAnimator.ofFloat(target, View.ROTATION, 0f, 8f, -6f, 0f),
                    ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1.16f, 1.14f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1.16f, 1.14f, 1.06f)
            );
            set.setDuration(560L);
        } else {
            set.playTogether(
                    ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1.20f, 1.08f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1.20f, 1.08f, 1.06f),
                    ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, 0f, -10f * density, 0f, 0f),
                    ObjectAnimator.ofFloat(target, View.ROTATION, 0f, 0f, 5f, 0f)
            );
            set.setDuration(520L);
        }
        set.setInterpolator(new DecelerateInterpolator());
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (target.getTag() == set) {
                    target.setTag(null);
                }
            }
        });
        target.setTag(set);
        set.start();
        return set;
    }

    /**
     * Скасовує активну анімацію оживлення слова, якщо вона триває.
     */
    public static void cancelWordRevival(View target) {
        if (target == null) return;
        Object existing = target.getTag();
        if (existing instanceof AnimatorSet) {
            ((AnimatorSet) existing).cancel();
        }
        target.setTag(null);
        target.animate().cancel();
    }
}
