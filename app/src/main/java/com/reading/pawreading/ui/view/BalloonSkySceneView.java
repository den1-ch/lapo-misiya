package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Багатошаровий паралакс-небосхил для Гри 2 «Повітряні кульки» (v3.0):
 * - 3 глибинні шари хмаринок, що пливуть із різною швидкістю
 * - М'які діагональні сонячні промені та далекі повітряні кулі-монгольф'єри на горизонті
 * - Pixar-ефект лопання «Sparkle Puff & Float Strings»: сяюче кільце зоряного пилу та кучерява стрічка,
 *   яка кумедно й повільно планує донизу!
 */
public class BalloonSkySceneView extends View {

    private static class SparklePuff {
        float cx, cy;
        float radius;
        float maxRadius;
        float alpha;
        int color;
    }

    private static class FallingRibbon {
        float x, y;
        float vy;
        float phase;
        float alpha;
        int accentColor;
    }

    private final long startMs = SystemClock.elapsedRealtime();
    private long lastFrameMs = SystemClock.elapsedRealtime();

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path rayPath = new Path();
    private final Path hillPath = new Path();
    private final Path ribbonPath = new Path();
    private final Path cloudPath = new Path();
    private final RectF oval = new RectF();

    private static final int MAX_PUFFS = 24;
    private static final int MAX_RIBBONS = 24;

    private final List<SparklePuff> puffs = new ArrayList<>();
    private final List<FallingRibbon> fallingRibbons = new ArrayList<>();

    private int cachedW = -1;
    private int cachedH = -1;

    public BalloonSkySceneView(Context context) {
        super(context);
        init();
    }

    public BalloonSkySceneView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BalloonSkySceneView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setClickable(false);
        setFocusable(false);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    /**
     * Запускає м'який «чпок» із кільцем іскристого пилу та плануючою донизу стрічкою!
     */
    public void spawnPopEffect(float cx, float cy, int balloonColor) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            puffs.clear();
            fallingRibbons.clear();
            return;
        }
        float d = getResources().getDisplayMetrics().density;

        while (puffs.size() >= MAX_PUFFS) puffs.remove(0);
        SparklePuff puff = new SparklePuff();
        puff.cx = cx;
        puff.cy = cy;
        puff.radius = 14f * d;
        puff.maxRadius = 78f * d;
        puff.alpha = 1.0f;
        puff.color = balloonColor;
        puffs.add(puff);

        while (fallingRibbons.size() >= MAX_RIBBONS) fallingRibbons.remove(0);
        FallingRibbon ribbon = new FallingRibbon();
        ribbon.x = cx;
        ribbon.y = cy + 20f * d;
        ribbon.vy = 52f * d;
        ribbon.phase = (float) (Math.random() * 6.28);
        ribbon.alpha = 1.0f;
        ribbon.accentColor = balloonColor;
        fallingRibbons.add(ribbon);

        postInvalidateOnAnimation();
    }

    private void ensureSkyGradient(int w, int h) {
        if (w == cachedW && h == cachedH) return;
        cachedW = w;
        cachedH = h;
        skyPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                new int[]{0xFF38BDF8, 0xFF7DD3FC, 0xFFE0F9FF, 0xFFFEF9C3},
                new float[]{0f, 0.45f, 0.82f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.elapsedRealtime();
        float dt = Math.min(0.05f, (now - lastFrameMs) / 1000f);
        lastFrameMs = now;
        float t = (now - startMs) / 1000f;
        float d = getResources().getDisplayMetrics().density;

        ensureSkyGradient(w, h);
        canvas.drawRect(0f, 0f, w, h, skyPaint);

        // 1. М'які діагональні сонячні промені з правого верхнього кута
        drawSunbeams(canvas, w, h, d, t);

        // 2. Далекі повітряні кулі-монгольф'єри на горизонті (глибинний план)
        float hab1X = w * 0.16f + (float) Math.sin(t * 0.45f) * 14f * d;
        float hab1Y = h * 0.34f + (float) Math.cos(t * 0.55f) * 8f * d;
        drawDistantHotAirBalloon(canvas, hab1X, hab1Y, 15f * d, 0xFFF472B6, 0xFFFDE047, d);

        float hab2X = w * 0.84f + (float) Math.cos(t * 0.38f) * 16f * d;
        float hab2Y = h * 0.46f + (float) Math.sin(t * 0.50f) * 7f * d;
        drawDistantHotAirBalloon(canvas, hab2X, hab2Y, 12f * d, 0xFFA78BFA, 0xFF38BDF8, d);

        // 3. Три глибинні шари паралакс-хмаринок (далекий, середній, ближній)
        drawParallaxCloudLayer(canvas, w, h * 0.18f, 14f * d, 8f * d, 0x66FFFFFF, t, 0.1f);
        drawParallaxCloudLayer(canvas, w, h * 0.42f, 20f * d, 15f * d, 0x99FFFFFF, t, 0.55f);
        drawParallaxCloudLayer(canvas, w, h * 0.68f, 26f * d, 24f * d, 0xCCFFFFFF, t, 0.82f);

        // 4. Квітучий зелений пагорб унизу галявини
        hillPath.reset();
        hillPath.moveTo(0f, h * 0.90f);
        hillPath.quadTo(w * 0.45f, h * 0.83f, w, h * 0.91f);
        hillPath.lineTo(w, h);
        hillPath.lineTo(0f, h);
        hillPath.close();
        fillPaint.setColor(0xFF4ADE80);
        canvas.drawPath(hillPath, fillPaint);

        // 5. Оновлення та малювання Sparkle Puff та плануючих стрічок (Float Strings)
        if (ValueAnimator.areAnimatorsEnabled()) {
            stepAndDrawPopEffects(canvas, h, d, dt);
            if (isShown()) {
                postInvalidateOnAnimation();
            }
        } else {
            puffs.clear();
            fallingRibbons.clear();
        }
    }

    private void drawSunbeams(Canvas canvas, int w, int h, float d, float t) {
        float glowR = Math.min(54f * d, Math.min(w, h) * 0.14f);
        float coreR = glowR * 0.48f;
        float sunX = Math.max(glowR + 8f * d, Math.min(w - glowR - 12f * d, w * 0.86f));
        float sunY = Math.max(glowR + 12f * d, h * 0.14f);

        fillPaint.setColor(0x38FEF08A);
        canvas.drawCircle(sunX, sunY, glowR, fillPaint);
        fillPaint.setColor(0xCCFDE047);
        canvas.drawCircle(sunX, sunY, coreR, fillPaint);

        // Дві прозорі світлові смуги променів
        float shimmer = 0.08f + 0.04f * (float) Math.sin(t * 1.6f);
        fillPaint.setColor(Color.WHITE);
        fillPaint.setAlpha((int) (shimmer * 255f));

        rayPath.reset();
        rayPath.moveTo(sunX - coreR * 0.38f, sunY);
        rayPath.lineTo(sunX + coreR * 0.92f, sunY);
        rayPath.lineTo(w * 0.34f, h);
        rayPath.lineTo(w * 0.14f, h);
        rayPath.close();
        canvas.drawPath(rayPath, fillPaint);

        rayPath.reset();
        rayPath.moveTo(sunX - coreR * 0.92f, sunY);
        rayPath.lineTo(sunX, sunY);
        rayPath.lineTo(w * 0.72f, h);
        rayPath.lineTo(w * 0.54f, h);
        rayPath.close();
        canvas.drawPath(rayPath, fillPaint);
        fillPaint.setAlpha(255);
    }

    private void drawDistantHotAirBalloon(
            Canvas canvas, float cx, float cy, float r, int colA, int colB, float d
    ) {
        // Кошик монгольф'єра
        strokePaint.setColor(0xFF92400E);
        strokePaint.setStrokeWidth(1.2f * d);
        canvas.drawLine(cx - r * 0.25f, cy + r * 0.85f, cx - r * 0.18f, cy + r * 1.25f, strokePaint);
        canvas.drawLine(cx + r * 0.25f, cy + r * 0.85f, cx + r * 0.18f, cy + r * 1.25f, strokePaint);

        fillPaint.setColor(0xFFB45309);
        oval.set(cx - r * 0.24f, cy + r * 1.22f, cx + r * 0.24f, cy + r * 1.52f);
        canvas.drawRoundRect(oval, 2f * d, 2f * d, fillPaint);

        // Купол кулі зі смугами
        fillPaint.setColor(colA);
        oval.set(cx - r, cy - r, cx + r, cy + r * 0.95f);
        canvas.drawOval(oval, fillPaint);

        fillPaint.setColor(colB);
        oval.set(cx - r * 0.48f, cy - r, cx + r * 0.48f, cy + r * 0.95f);
        canvas.drawOval(oval, fillPaint);
    }

    private void drawParallaxCloudLayer(
            Canvas canvas, int w, float y, float radius, float speedPxPerSec,
            int color, float t, float seedOffset
    ) {
        fillPaint.setColor(color);
        float span = w + 180f;
        float x = ((w * seedOffset + t * speedPxPerSec) % span) - 90f;
        cloudPath.reset();
        cloudPath.addCircle(x, y, radius, Path.Direction.CW);
        cloudPath.addCircle(x - radius * 0.85f, y + radius * 0.22f, radius * 0.74f, Path.Direction.CW);
        cloudPath.addCircle(x + radius * 0.85f, y + radius * 0.22f, radius * 0.78f, Path.Direction.CW);
        canvas.drawPath(cloudPath, fillPaint);
    }

    private void stepAndDrawPopEffects(Canvas canvas, int h, float d, float dt) {
        // 1. Іскристі кільця зоряного пилу (Sparkle Puff)
        Iterator<SparklePuff> pit = puffs.iterator();
        while (pit.hasNext()) {
            SparklePuff p = pit.next();
            p.radius += 175f * d * dt;
            p.alpha -= 2.3f * dt;
            if (p.alpha <= 0f || p.radius >= p.maxRadius) {
                pit.remove();
                continue;
            }

            int alphaInt = (int) (Math.max(0f, p.alpha) * 235f);
            strokePaint.setColor(Color.WHITE);
            strokePaint.setAlpha(alphaInt);
            strokePaint.setStrokeWidth(4.5f * d * p.alpha);
            canvas.drawCircle(p.cx, p.cy, p.radius * 0.72f, strokePaint);

            // 8 іскорок по колу розлітання
            fillPaint.setColor(p.color);
            fillPaint.setAlpha(alphaInt);
            for (int i = 0; i < 8; i++) {
                double a = i * (Math.PI / 4.0) + (1f - p.alpha) * 0.8;
                float sx = p.cx + (float) Math.cos(a) * p.radius;
                float sy = p.cy + (float) Math.sin(a) * p.radius;
                canvas.drawCircle(sx, sy, 4.2f * d * p.alpha, fillPaint);
            }
            fillPaint.setColor(0xFFFDE047);
            fillPaint.setAlpha(alphaInt);
            for (int i = 0; i < 8; i++) {
                double a = i * (Math.PI / 4.0) + 0.39;
                float sx = p.cx + (float) Math.cos(a) * (p.radius * 0.82f);
                float sy = p.cy + (float) Math.sin(a) * (p.radius * 0.82f);
                canvas.drawCircle(sx, sy, 3.0f * d * p.alpha, fillPaint);
            }
        }
        fillPaint.setAlpha(255);
        strokePaint.setAlpha(255);

        // 2. Мотузочка кульки, яка повільно й кумедно планує донизу як пір'їнка!
        Iterator<FallingRibbon> rit = fallingRibbons.iterator();
        while (rit.hasNext()) {
            FallingRibbon r = rit.next();
            r.phase += dt * 5.2f;
            r.y += r.vy * dt;
            float swayX = (float) Math.sin(r.phase) * 16f * d;
            if (r.y > h * 0.75f) {
                r.alpha -= dt * 1.4f;
            }
            if (r.alpha <= 0f || r.y > h + 40f * d) {
                rit.remove();
                continue;
            }

            int alphaInt = (int) (Math.max(0f, r.alpha) * 235f);
            ribbonPath.reset();
            float rx = r.x + swayX;
            ribbonPath.moveTo(rx, r.y);
            ribbonPath.cubicTo(
                    rx + 12f * d, r.y + 14f * d,
                    rx - 12f * d, r.y + 28f * d,
                    rx + 6f * d, r.y + 42f * d
            );
            strokePaint.setColor(Color.WHITE);
            strokePaint.setAlpha(alphaInt);
            strokePaint.setStrokeWidth(2.8f * d);
            canvas.drawPath(ribbonPath, strokePaint);

            fillPaint.setColor(r.accentColor);
            fillPaint.setAlpha(alphaInt);
            canvas.drawCircle(rx, r.y, 4.0f * d, fillPaint);
        }
        fillPaint.setAlpha(255);
        strokePaint.setAlpha(255);
    }
}
