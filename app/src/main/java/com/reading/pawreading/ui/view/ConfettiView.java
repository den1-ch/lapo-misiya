package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Святковий салют із різнокольорового конфеті на весь екран при перемозі дитини.
 */
public class ConfettiView extends View {

    private static final int[] COLORS = {
            0xFFF59E0B, // Amber
            0xFF3B82F6, // Blue
            0xFF10B981, // Emerald
            0xFFF43F5E, // Coral
            0xFF8B5CF6, // Purple
            0xFFEC4899  // Pink
    };

    private static class Particle {
        float x, y;
        float vx, vy;
        float rotation, rotationSpeed;
        float size;
        int color;
        float alpha;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Random random = new Random();
    private ValueAnimator animator;
    private long lastFrameMs = 0L;

    public ConfettiView(Context context) {
        super(context);
        init();
    }

    public ConfettiView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ConfettiView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setClickable(false);
        setFocusable(false);
    }

    public void burst() {
        post(() -> {
            int w = getWidth() > 0 ? getWidth() : 800;
            int h = getHeight() > 0 ? getHeight() : 1400;

            particles.clear();
            float density = getResources().getDisplayMetrics().density;

            for (int i = 0; i < 55; i++) {
                Particle p = new Particle();
                p.x = w * (0.15f + random.nextFloat() * 0.7f);
                p.y = h * (0.10f + random.nextFloat() * 0.2f);
                p.vx = (random.nextFloat() - 0.5f) * 320f * density;
                p.vy = (-220f + random.nextFloat() * 380f) * density;
                p.rotation = random.nextFloat() * 360f;
                p.rotationSpeed = (random.nextFloat() - 0.5f) * 540f;
                p.size = (8f + random.nextFloat() * 8f) * density;
                p.color = COLORS[random.nextInt(COLORS.length)];
                p.alpha = 1.0f;
                particles.add(p);
            }

            if (animator != null) {
                animator.cancel();
            }

            setVisibility(VISIBLE);
            lastFrameMs = System.currentTimeMillis();

            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(2200);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(anim -> {
                long now = System.currentTimeMillis();
                float dt = Math.min(0.05f, (now - lastFrameMs) / 1000f);
                lastFrameMs = now;

                float gravity = 680f * density;
                float progress = (float) anim.getAnimatedValue();

                for (Particle p : particles) {
                    p.vy += gravity * dt;
                    p.x += p.vx * dt;
                    p.y += p.vy * dt;
                    p.rotation += p.rotationSpeed * dt;
                    if (progress > 0.65f) {
                        p.alpha = Math.max(0f, 1f - (progress - 0.65f) / 0.35f);
                    }
                }
                invalidate();

                if (progress >= 1f) {
                    particles.clear();
                    setVisibility(GONE);
                }
            });
            animator.start();
        });
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (Particle p : particles) {
            if (p.alpha <= 0f) continue;
            paint.setColor(p.color);
            paint.setAlpha((int) (p.alpha * 255));
            canvas.save();
            canvas.translate(p.x, p.y);
            canvas.rotate(p.rotation);
            rect.set(-p.size / 2f, -p.size * 0.35f, p.size / 2f, p.size * 0.35f);
            canvas.drawRoundRect(rect, 6f, 6f, paint);
            canvas.restore();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
        }
        super.onDetachedFromWindow();
    }
}
