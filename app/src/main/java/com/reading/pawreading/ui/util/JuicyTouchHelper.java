package com.reading.pawreading.ui.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.CycleInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import com.reading.pawreading.R;

import java.util.List;
import java.util.function.BooleanSupplier;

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

    private static final class SpringPair {
        final SpringAnimation x;
        final SpringAnimation y;

        SpringPair(View view) {
            this.x = new SpringAnimation(view, DynamicAnimation.SCALE_X, 1f);
            this.y = new SpringAnimation(view, DynamicAnimation.SCALE_Y, 1f);
            this.x.setSpring(new SpringForce(1f)
                    .setStiffness(SpringForce.STIFFNESS_LOW)
                    .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY));
            this.y.setSpring(new SpringForce(1f)
                    .setStiffness(SpringForce.STIFFNESS_LOW)
                    .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY));
        }

        void cancel() {
            x.cancel();
            y.cancel();
        }

        void startWithVelocity(float vx, float vy) {
            x.getSpring().setFinalPosition(1f);
            y.getSpring().setFinalPosition(1f);
            x.setStartVelocity(vx);
            y.setStartVelocity(vy);
            x.start();
            y.start();
        }
    }

    private static SpringPair getOrCreateSprings(View view) {
        Object existing = view.getTag(R.id.tag_juicy_springs);
        if (existing instanceof SpringPair) {
            return (SpringPair) existing;
        }
        SpringPair pair = new SpringPair(view);
        view.setTag(R.id.tag_juicy_springs, pair);
        ensureDetachCleanup(view);
        return pair;
    }

    private static void ensureDetachCleanup(View view) {
        if (view.getTag(R.id.tag_juicy_detach_listener) != null) {
            return;
        }
        View.OnAttachStateChangeListener listener = new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                // No-op
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                cancelPendingViewAnimations(v);
                cancelTaggedAnimator(v, R.id.tag_juicy_ring_anim);
                cancelTaggedAnimator(v, R.id.tag_juicy_revival_anim);
            }
        };
        view.setTag(R.id.tag_juicy_detach_listener, listener);
        view.addOnAttachStateChangeListener(listener);
    }

    private static void cancelTaggedAnimator(View view, int tagId) {
        Object existing = view.getTag(tagId);
        if (existing instanceof Animator) {
            ((Animator) existing).cancel();
            view.setTag(tagId, null);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private static void attachInternal(View view, float downScaleX, float downScaleY) {
        if (view == null) return;

        SpringPair springs = getOrCreateSprings(view);

        view.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) {
                return false;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                springs.cancel();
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
                springs.startWithVelocity(-2.4f, 2.8f);
            }
            return false;
        });
    }

    /**
     * Програмний радісний «стрибок желе» для елемента (наприклад, при правильній відповіді).
     * Перевикористовує пару {@link SpringAnimation} і скасовує активні пружини перед запуском.
     */
    public static void bounceJoyfully(View view) {
        if (view == null) return;
        SpringPair springs = getOrCreateSprings(view);
        springs.cancel();
        view.animate().cancel();
        view.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        );
        view.setScaleX(1.16f);
        view.setScaleY(0.84f);
        springs.startWithVelocity(-3.0f, 3.6f);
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
                if (ringView.getTag(R.id.tag_juicy_ring_anim) == set) {
                    ringView.setTag(R.id.tag_juicy_ring_anim, null);
                }
                if (!cancelled[0]) {
                    ringView.setVisibility(View.GONE);
                }
            }
        });
        ensureDetachCleanup(ringView);
        ringView.setTag(R.id.tag_juicy_ring_anim, set);
        set.start();
    }

    /**
     * Скасовує активну анімацію святкового кільця (якщо триває) та приховує View.
     */
    public static void resetCelebrationRing(View ringView) {
        if (ringView == null) return;
        cancelTaggedAnimator(ringView, R.id.tag_juicy_ring_anim);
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
                if (target.getTag(R.id.tag_juicy_revival_anim) == set) {
                    target.setTag(R.id.tag_juicy_revival_anim, null);
                }
            }
        });
        ensureDetachCleanup(target);
        target.setTag(R.id.tag_juicy_revival_anim, set);
        set.start();
        return set;
    }

    /**
     * Скасовує активну анімацію оживлення слова, якщо вона триває.
     */
    public static void cancelWordRevival(View target) {
        if (target == null) return;
        cancelTaggedAnimator(target, R.id.tag_juicy_revival_anim);
        target.animate().cancel();
    }

    /**
     * Повертає екранну координату X вказаного pointerIndex (сумісно з minSdk 26).
     */
    public static float getPointerRawX(MotionEvent event, int pointerIndex) {
        if (pointerIndex <= 0 || pointerIndex >= event.getPointerCount()) {
            return event.getRawX();
        }
        return event.getX(pointerIndex) + (event.getRawX() - event.getX(0));
    }

    /**
     * Повертає екранну координату Y вказаного pointerIndex (сумісно з minSdk 26).
     */
    public static float getPointerRawY(MotionEvent event, int pointerIndex) {
        if (pointerIndex <= 0 || pointerIndex >= event.getPointerCount()) {
            return event.getRawY();
        }
        return event.getY(pointerIndex) + (event.getRawY() - event.getY(0));
    }

    /**
     * Скасовує активний shake-Animator і пружини у типізованих тегах View та очищає ViewPropertyAnimator.
     */
    public static void cancelPendingViewAnimations(View view) {
        if (view == null) return;
        cancelTaggedAnimator(view, R.id.tag_juicy_shake_anim);
        Object springs = view.getTag(R.id.tag_juicy_springs);
        if (springs instanceof SpringPair) {
            ((SpringPair) springs).cancel();
        }
        view.animate().withEndAction(null).cancel();
    }

    public static void cancelAllViewAnimations(List<? extends View> views) {
        if (views == null) return;
        for (View v : views) {
            cancelPendingViewAnimations(v);
        }
    }

    /**
     * Нейтрально повертає перетягувану плитку/вагончик у вихідне положення (для ACTION_CANCEL або анти-спаму)
     * без побічних ігрових ефектів, звуків і трясіння.
     */
    public static void settleDraggedViewNeutrally(View view) {
        if (view == null) return;
        cancelPendingViewAnimations(view);
        view.animate()
                .translationX(0f)
                .translationY(0f)
                .rotation(0f)
                .scaleX(1f)
                .scaleY(1f)
                .translationZ(0f)
                .setDuration(180L)
                .start();
    }

    /**
     * М'яко повертає помилковий елемент на місце й запускає коротке трясіння лише якщо
     * View досі прикріплений до вікна і немає активного перетягування.
     */
    public static void animateWrongReturnWithShake(
            View target, float shakeOffsetPx, long shakeDurationMs, BooleanSupplier canShake
    ) {
        if (target == null) return;
        cancelPendingViewAnimations(target);
        target.animate()
                .translationX(0f)
                .translationY(0f)
                .rotation(0f)
                .scaleX(1f)
                .scaleY(1f)
                .translationZ(0f)
                .setDuration(240L)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> {
                    if (!target.isAttachedToWindow() || (canShake != null && !canShake.getAsBoolean())) {
                        return;
                    }
                    ObjectAnimator shake = ObjectAnimator.ofFloat(target, "translationX", 0f, shakeOffsetPx);
                    shake.setDuration(shakeDurationMs);
                    shake.setInterpolator(new CycleInterpolator(2f));
                    shake.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            if (target.getTag(R.id.tag_juicy_shake_anim) == shake) {
                                target.setTag(R.id.tag_juicy_shake_anim, null);
                            }
                        }
                    });
                    ensureDetachCleanup(target);
                    target.setTag(R.id.tag_juicy_shake_anim, shake);
                    shake.start();
                })
                .start();
    }
}
