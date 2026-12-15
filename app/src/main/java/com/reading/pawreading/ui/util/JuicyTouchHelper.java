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
}
