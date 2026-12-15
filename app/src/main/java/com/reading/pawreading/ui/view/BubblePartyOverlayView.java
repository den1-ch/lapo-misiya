package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Бонусне 5-секундне свято бульбашок кожні 5 зірочок!
 * Дитина може весело лопати великі райдужні мильні бульбашки пальчиком для перепочинку.
 */
public class BubblePartyOverlayView extends View {

    private static final int[] BUBBLE_TINTS = {
            0xB360A5FA, // Sky Blue
            0xB3F472B6, // Pink
            0xB334D399, // Mint
            0xB3FBBF24, // Sunny Gold
            0xB3A78BFA  // Lavender
    };

    private static class Bubble {
        float x, y;
        float radius;
        float speedY;
        float wobblePhase;
        int color;
        boolean popped;
        float popScale;
    }

    private final List<Bubble> bubbles = new ArrayList<>();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();

    private ValueAnimator animator;
    private long lastMs = 0L;
    private Runnable finishCallback;
    private Runnable pendingStartRunnable;

    public BubblePartyOverlayView(Context context) {
        super(context);
        init();
    }

    public BubblePartyOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BubblePartyOverlayView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(5f);
        rimPaint.setColor(Color.WHITE);

        shinePaint.setStyle(Paint.Style.FILL);
        shinePaint.setColor(0xD9FFFFFF);

        scrimPaint.setColor(0x400C4A6E);
    }

    public void startBubbleParty(SoundManager soundManager) {
        startBubbleParty(soundManager, null);
    }

    public void startBubbleParty(SoundManager soundManager, Runnable onPartyFinished) {
        if (pendingStartRunnable != null) {
            removeCallbacks(pendingStartRunnable);
            pendingStartRunnable = null;
        }
        this.finishCallback = onPartyFinished;
        pendingStartRunnable = () -> {
            pendingStartRunnable = null;
            if (!isAttachedToWindow()) {
                finishCallback = null;
                return;
            }
            int w = getWidth() > 0 ? getWidth() : 900;
            int h = getHeight() > 0 ? getHeight() : 1600;
            float density = getResources().getDisplayMetrics().density;

            bubbles.clear();
            for (int i = 0; i < 18; i++) {
                Bubble b = new Bubble();
                b.radius = (34f + random.nextFloat() * 24f) * density;
                b.x = b.radius + random.nextFloat() * Math.max(100f, w - 2 * b.radius);
                b.y = h + (i * 65f * density);
                b.speedY = (165f + random.nextFloat() * 120f) * density;
                b.wobblePhase = random.nextFloat() * 6.28f;
                b.color = BUBBLE_TINTS[i % BUBBLE_TINTS.length];
                b.popped = false;
                b.popScale = 1f;
                bubbles.add(b);
            }

            if (animator != null) {
                animator.cancel();
            }

            setVisibility(VISIBLE);
            setClickable(true);
            soundManager.playSound(R.raw.snd_success);

            lastMs = System.currentTimeMillis();
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(5500);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(anim -> {
                long now = System.currentTimeMillis();
                float dt = Math.min(0.05f, (now - lastMs) / 1000f);
                lastMs = now;

                for (Bubble b : bubbles) {
                    if (b.popped) {
                        b.popScale = Math.max(0f, b.popScale - dt * 5f);
                    } else {
                        b.y -= b.speedY * dt;
                        b.wobblePhase += dt * 3.2f;
                        b.x += (float) Math.sin(b.wobblePhase) * 45f * dt * density;
                    }
                }
                invalidate();

                if ((float) anim.getAnimatedValue() >= 1f) {
                    stopParty();
                }
            });
            animator.start();
            if (getWindowVisibility() != VISIBLE) {
                animator.pause();
            }
        };
        post(pendingStartRunnable);
    }

    public void stopParty() {
        if (pendingStartRunnable != null) {
            removeCallbacks(pendingStartRunnable);
            pendingStartRunnable = null;
        }
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        bubbles.clear();
        setClickable(false);
        setVisibility(GONE);
        Runnable cb = finishCallback;
        finishCallback = null;
        if (cb != null) {
            cb.run();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (getVisibility() != VISIBLE) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int idx = event.getActionIndex();
            float tx = event.getX(idx);
            float ty = event.getY(idx);

            for (int i = bubbles.size() - 1; i >= 0; i--) {
                Bubble b = bubbles.get(i);
                if (b.popped) continue;
                float dist = (float) Math.hypot(tx - b.x, ty - b.y);
                if (dist <= b.radius * 1.35f) {
                    b.popped = true;
                    SoundManager.getInstance(getContext()).playSound(R.raw.snd_pop);
                    invalidate();
                    break;
                }
            }
            return true;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(0, 0, getWidth(), getHeight(), scrimPaint);

        for (Bubble b : bubbles) {
            if (b.popped && b.popScale <= 0.05f) continue;
            float r = b.radius * (b.popped ? (1.35f - 0.35f * b.popScale) : 1f);
            fillPaint.setColor(b.color);
            if (b.popped) {
                rimPaint.setAlpha((int) (255 * b.popScale));
                canvas.drawCircle(b.x, b.y, r, rimPaint);
                rimPaint.setAlpha(255);
            } else {
                canvas.drawCircle(b.x, b.y, r, fillPaint);
                canvas.drawCircle(b.x, b.y, r, rimPaint);
                canvas.drawCircle(b.x - r * 0.32f, b.y - r * 0.32f, r * 0.22f, shinePaint);
            }
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (animator == null) return;
        if (visibility == VISIBLE) {
            if (animator.isPaused()) {
                lastMs = System.currentTimeMillis();
                animator.resume();
            }
        } else if (animator.isRunning() && !animator.isPaused()) {
            animator.pause();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pendingStartRunnable != null) {
            removeCallbacks(pendingStartRunnable);
            pendingStartRunnable = null;
        }
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        finishCallback = null;
        super.onDetachedFromWindow();
    }
}
