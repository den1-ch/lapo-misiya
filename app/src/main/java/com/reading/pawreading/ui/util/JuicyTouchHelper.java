package com.reading.pawreading.ui.util;

import android.annotation.SuppressLint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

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
}
