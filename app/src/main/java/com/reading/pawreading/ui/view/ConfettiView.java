package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Святковий оверлей тематичних фонтанів частинок (v3.0):
 * - CONFETTI: різнокольорове конфеті та золоті іскорки
 * - RAINBOW_STARS: райдужні 5-променеві зірочки із внутрішнім сяйвом
 * - DANDELION_PUFFS: пухнасті насінинки кульбабок, що плавно летять за вітром
 * - WATER_SPLASH: кришталеві крапельки води з глянцевим відблиском
 */
public class ConfettiView extends View {

    public enum Theme {
        CONFETTI,
        RAINBOW_STARS,
        DANDELION_PUFFS,
        WATER_SPLASH
    }

    private static final int[] CONFETTI_COLORS = {
            0xFFF59E0B, // Amber
            0xFF3B82F6, // Sky Blue
            0xFF10B981, // Emerald
            0xFFF43F5E, // Coral Rose
            0xFF8B5CF6, // Violet
            0xFFEC4899  // Pink
    };

    private static final int[] RAINBOW_STAR_COLORS = {
            0xFFF43F5E,
            0xFFFB923C,
            0xFFFACC15,
            0xFF4ADE80,
            0xFF38BDF8,
            0xFFA855F7
    };

    private static final int[] DANDELION_COLORS = {
            0xFFFFFBEB,
            0xFFFEF3C7,
            0xFFFFFFFF,
            0xFFE0F2FE
    };

    private static final int[] WATER_COLORS = {
            0xFF38BDF8,
            0xFF0EA5E9,
            0xFF7DD3FC,
            0xFFBAE6FD
    };

    private static class Particle {
        float x, y;
        float vx, vy;
        float rotation, rotationSpeed;
        float size;
        int color;
        float alpha;
        float phase;
        Theme theme;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path reusablePath = new Path();
    private final Random random = new Random();
    private ValueAnimator animator;
    private long lastFrameMs = 0L;
    private float elapsedSec = 0f;
    private Runnable pendingBurstRunnable;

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
        detailPaint.setStyle(Paint.Style.STROKE);
        detailPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void burst() {
        burstTheme(Theme.CONFETTI);
    }

    private void scheduleBurst(Runnable action) {
        if (pendingBurstRunnable != null) {
            removeCallbacks(pendingBurstRunnable);
        }
        pendingBurstRunnable = () -> {
            pendingBurstRunnable = null;
            if (!isAttachedToWindow()) return;
            action.run();
        };
        post(pendingBurstRunnable);
    }

    public void burstTheme(Theme theme) {
        scheduleBurst(() -> {
            int w = getWidth() > 0 ? getWidth() : 1000;
            int h = getHeight() > 0 ? getHeight() : 1200;
            spawnParticles(w * 0.5f, h * 0.24f, true, theme);
        });
    }

    /**
     * Адитивний святковий салют двох тем одночасно в одному циклі анімації (наприклад, тема слова + серія зірок).
     */
    public void burstCombined(Theme primary, Theme secondary) {
        if (secondary == null || secondary == primary) {
            burstTheme(primary != null ? primary : Theme.CONFETTI);
            return;
        }
        Theme first = primary != null ? primary : Theme.CONFETTI;
        scheduleBurst(() -> {
            int w = getWidth() > 0 ? getWidth() : 1000;
            int h = getHeight() > 0 ? getHeight() : 1200;
            particles.clear();
            appendParticles(w * 0.5f, h * 0.24f, true, first, (first == Theme.DANDELION_PUFFS) ? 28 : 34);
            appendParticles(w * 0.5f, h * 0.24f, true, secondary, (secondary == Theme.DANDELION_PUFFS) ? 28 : 34);
            long dur = (first == Theme.DANDELION_PUFFS || secondary == Theme.DANDELION_PUFFS) ? 2600L : 2100L;
            startParticlesAnimator(dur);
        });
    }

    public void burstAt(float centerX, float centerY, Theme theme) {
        scheduleBurst(() -> spawnParticles(centerX, centerY, false, theme));
    }

    private void spawnParticles(float originX, float originY, boolean wideSpread, Theme theme) {
        particles.clear();
        int count = (theme == Theme.DANDELION_PUFFS) ? 38 : 54;
        appendParticles(originX, originY, wideSpread, theme, count);
        startParticlesAnimator((theme == Theme.DANDELION_PUFFS) ? 2600L : 2100L);
    }

    private void appendParticles(float originX, float originY, boolean wideSpread, Theme theme, int count) {
        int w = getWidth() > 0 ? getWidth() : 1000;
        int h = getHeight() > 0 ? getHeight() : 1200;
        float density = getResources().getDisplayMetrics().density;

        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            p.theme = theme;
            p.phase = random.nextFloat() * 6.28f;

            if (wideSpread) {
                p.x = w * (0.14f + random.nextFloat() * 0.72f);
                p.y = (theme == Theme.DANDELION_PUFFS)
                        ? h * (0.35f + random.nextFloat() * 0.40f)
                        : h * (0.10f + random.nextFloat() * 0.22f);
            } else {
                p.x = originX + (random.nextFloat() - 0.5f) * 36f * density;
                p.y = originY + (random.nextFloat() - 0.5f) * 28f * density;
            }

            double angle = -Math.PI * (0.12 + random.nextDouble() * 0.76);
            if (!wideSpread) {
                angle = random.nextDouble() * Math.PI * 2.0;
            }

            switch (theme) {
                case RAINBOW_STARS: {
                    float speed = (150f + random.nextFloat() * 290f) * density;
                    p.vx = (float) Math.cos(angle) * speed;
                    p.vy = (float) Math.sin(angle) * speed - 90f * density;
                    p.size = (10f + random.nextFloat() * 11f) * density;
                    p.color = RAINBOW_STAR_COLORS[random.nextInt(RAINBOW_STAR_COLORS.length)];
                    p.rotationSpeed = (random.nextFloat() - 0.5f) * 320f;
                    break;
                }
                case DANDELION_PUFFS: {
                    p.vx = (-75f + random.nextFloat() * 180f) * density;
                    p.vy = (-150f - random.nextFloat() * 130f) * density;
                    p.size = (11f + random.nextFloat() * 9f) * density;
                    p.color = DANDELION_COLORS[random.nextInt(DANDELION_COLORS.length)];
                    p.rotationSpeed = (random.nextFloat() - 0.5f) * 70f;
                    break;
                }
                case WATER_SPLASH: {
                    float speed = (180f + random.nextFloat() * 320f) * density;
                    p.vx = (random.nextFloat() - 0.5f) * 380f * density;
                    p.vy = (-280f - random.nextFloat() * 220f) * density;
                    if (!wideSpread) {
                        p.vx = (float) Math.cos(angle) * speed * 0.85f;
                        p.vy = -Math.abs((float) Math.sin(angle) * speed) - 120f * density;
                    }
                    p.size = (7f + random.nextFloat() * 8f) * density;
                    p.color = WATER_COLORS[random.nextInt(WATER_COLORS.length)];
                    p.rotationSpeed = 0f;
                    break;
                }
                case CONFETTI:
                default: {
                    p.vx = (random.nextFloat() - 0.5f) * 340f * density;
                    p.vy = (-230f + random.nextFloat() * 370f) * density;
                    p.size = (8f + random.nextFloat() * 8f) * density;
                    p.color = CONFETTI_COLORS[random.nextInt(CONFETTI_COLORS.length)];
                    p.rotationSpeed = (random.nextFloat() - 0.5f) * 520f;
                    break;
                }
            }

            p.rotation = random.nextFloat() * 360f;
            p.alpha = 1.0f;
            particles.add(p);
        }
    }

    private void startParticlesAnimator(long durationMs) {
        float density = getResources().getDisplayMetrics().density;
        if (animator != null) {
            animator.cancel();
        }

        setVisibility(VISIBLE);
        lastFrameMs = System.currentTimeMillis();
        elapsedSec = 0f;

        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(durationMs);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(anim -> {
            long now = System.currentTimeMillis();
            float dt = Math.min(0.05f, (now - lastFrameMs) / 1000f);
            lastFrameMs = now;
            elapsedSec += dt;

            float progress = (float) anim.getAnimatedValue();

            for (Particle p : particles) {
                if (p.theme == Theme.DANDELION_PUFFS) {
                    // Легкий вітерець і невагоме планування насінинок кульбабки
                    float breeze = (float) Math.sin(elapsedSec * 3.2f + p.phase) * 55f * density;
                    p.vy += 28f * density * dt;
                    p.x += (p.vx + breeze) * dt;
                    p.y += p.vy * dt;
                    p.rotation = (float) Math.sin(elapsedSec * 2.4f + p.phase) * 22f;
                } else if (p.theme == Theme.RAINBOW_STARS) {
                    p.vy += 420f * density * dt;
                    p.vx *= (1f - 0.6f * dt);
                    p.x += p.vx * dt;
                    p.y += p.vy * dt;
                    p.rotation += p.rotationSpeed * dt;
                } else if (p.theme == Theme.WATER_SPLASH) {
                    p.vy += 860f * density * dt;
                    p.x += p.vx * dt;
                    p.y += p.vy * dt;
                    p.rotation = (float) Math.toDegrees(Math.atan2(p.vy, p.vx)) - 90f;
                } else {
                    p.vy += 680f * density * dt;
                    p.x += p.vx * dt;
                    p.y += p.vy * dt;
                    p.rotation += p.rotationSpeed * dt;
                }

                if (progress > 0.62f) {
                    p.alpha = Math.max(0f, 1f - (progress - 0.62f) / 0.38f);
                }
            }
            invalidate();

            if (progress >= 1f) {
                particles.clear();
                setVisibility(GONE);
            }
        });
        animator.start();
        if (getWindowVisibility() != VISIBLE) {
            animator.pause();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;

        for (Particle p : particles) {
            if (p.alpha <= 0f) continue;
            int alphaInt = Math.min(255, Math.max(0, (int) (p.alpha * 255f)));

            canvas.save();
            canvas.translate(p.x, p.y);
            canvas.rotate(p.rotation);

            switch (p.theme) {
                case RAINBOW_STARS:
                    drawStarParticle(canvas, p, alphaInt);
                    break;
                case DANDELION_PUFFS:
                    drawDandelionParticle(canvas, p, alphaInt, density);
                    break;
                case WATER_SPLASH:
                    drawWaterDroplet(canvas, p, alphaInt);
                    break;
                case CONFETTI:
                default:
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(p.color);
                    paint.setAlpha(alphaInt);
                    rect.set(-p.size / 2f, -p.size * 0.35f, p.size / 2f, p.size * 0.35f);
                    canvas.drawRoundRect(rect, 6f, 6f, paint);
                    break;
            }

            canvas.restore();
        }
    }

    private void drawStarParticle(Canvas canvas, Particle p, int alphaInt) {
        float outerR = p.size * 0.65f;
        float innerR = outerR * 0.45f;
        reusablePath.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2.0 + i * (Math.PI / 5.0);
            float r = (i % 2 == 0) ? outerR : innerR;
            float sx = (float) Math.cos(a) * r;
            float sy = (float) Math.sin(a) * r;
            if (i == 0) {
                reusablePath.moveTo(sx, sy);
            } else {
                reusablePath.lineTo(sx, sy);
            }
        }
        reusablePath.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.color);
        paint.setAlpha(alphaInt);
        canvas.drawPath(reusablePath, paint);

        // Внутрішній білий блиск зірочки
        paint.setColor(Color.WHITE);
        paint.setAlpha((int) (alphaInt * 0.65f));
        canvas.drawCircle(0f, 0f, innerR * 0.55f, paint);
    }

    private void drawDandelionParticle(Canvas canvas, Particle p, int alphaInt, float density) {
        float r = p.size * 0.6f;
        detailPaint.setStrokeWidth(1.5f * density);
        detailPaint.setColor(0xFFD97706);
        detailPaint.setAlpha((int) (alphaInt * 0.8f));
        // Ніжка насінинки
        canvas.drawLine(0f, 0f, 0f, r * 1.35f, detailPaint);

        // Пухнаста парашутна корона з білих ворсинок
        detailPaint.setColor(p.color);
        detailPaint.setAlpha(alphaInt);
        detailPaint.setStrokeWidth(1.4f * density);
        for (int ray = -3; ray <= 3; ray++) {
            double a = -Math.PI / 2.0 + ray * 0.28;
            float rx = (float) Math.cos(a) * r;
            float ry = (float) Math.sin(a) * r;
            canvas.drawLine(0f, 0f, rx, ry, detailPaint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setAlpha((int) (alphaInt * 0.85f));
        canvas.drawCircle(0f, -r * 0.55f, r * 0.42f, paint);

        paint.setColor(0xFF92400E);
        paint.setAlpha(alphaInt);
        canvas.drawCircle(0f, r * 1.35f, 1.8f * density, paint);
    }

    private void drawWaterDroplet(Canvas canvas, Particle p, int alphaInt) {
        float r = p.size * 0.55f;
        reusablePath.reset();
        reusablePath.moveTo(0f, -r * 1.6f);
        reusablePath.quadTo(r * 1.15f, -r * 0.1f, 0f, r);
        reusablePath.quadTo(-r * 1.15f, -r * 0.1f, 0f, -r * 1.6f);
        reusablePath.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.color);
        paint.setAlpha(alphaInt);
        canvas.drawPath(reusablePath, paint);

        // Глянцевий білий блік на крапельці води
        paint.setColor(Color.WHITE);
        paint.setAlpha((int) (alphaInt * 0.8f));
        canvas.drawCircle(-r * 0.25f, -r * 0.15f, r * 0.26f, paint);
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (animator == null) return;
        if (visibility == VISIBLE) {
            if (animator.isPaused()) {
                lastFrameMs = System.currentTimeMillis();
                animator.resume();
            }
        } else if (animator.isRunning() && !animator.isPaused()) {
            animator.pause();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pendingBurstRunnable != null) {
            removeCallbacks(pendingBurstRunnable);
            pendingBurstRunnable = null;
        }
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
