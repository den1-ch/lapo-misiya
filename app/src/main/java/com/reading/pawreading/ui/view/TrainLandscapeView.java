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
 * Кінематографічний рухомий пейзаж для Гри 3 «Складовий потяг» (v3.0):
 * - Українські смарагдові пагорби, вітряки з обертовими крилами, соняшники та копиці сіна
 * - Плавний паралакс-рух декорацій уздовж колії при зчепленні та русі потяга
 * - Кольорові за Букварем хмаринки пари з труби паровоза та золоті іскри магнітної зчіпки
 */
public class TrainLandscapeView extends View {

    private static class SteamCloud {
        float x, y;
        float vx, vy;
        float radius;
        float alpha;
        int color;
    }

    private static class CouplerSpark {
        float x, y;
        float vx, vy;
        float alpha;
    }

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hillPath = new Path();
    private final Path clipRoundPath = new Path();
    private final RectF oval = new RectF();

    private static final int MAX_STEAM_CLOUDS = 36;
    private static final int MAX_SPARKS = 48;

    private final List<SteamCloud> steamClouds = new ArrayList<>();
    private final List<CouplerSpark> sparks = new ArrayList<>();

    private long lastFrameMs = SystemClock.elapsedRealtime();
    private final long birthMs = SystemClock.elapsedRealtime();
    private float scrollOffsetDp = 0f;
    private float speedMultiplier = 1.0f;
    private float boostTimerSec = 0f;
    private int cachedW = -1;
    private int cachedH = -1;

    public TrainLandscapeView(Context context) {
        super(context);
        init();
    }

    public TrainLandscapeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TrainLandscapeView(Context context, AttributeSet attrs, int defStyleAttr) {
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
     * Запускає прискорений рух пейзажу, золоті іскри зчіпки та кольорові клуби пари з паровоза!
     */
    public void triggerDepartureCelebration(boolean warmVowelTint) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            steamClouds.clear();
            sparks.clear();
            boostTimerSec = 0f;
            return;
        }
        boostTimerSec = 2.4f;
        float d = getResources().getDisplayMetrics().density;
        int w = getWidth() > 0 ? getWidth() : 800;
        int h = getHeight() > 0 ? getHeight() : 320;

        float chimneyX = w * 0.28f;
        float chimneyY = h * 0.28f;
        int tintColor = warmVowelTint ? 0xFFFFCDD2 : 0xFFBAE6FD;

        for (int i = 0; i < 6; i++) {
            while (steamClouds.size() >= MAX_STEAM_CLOUDS) steamClouds.remove(0);
            SteamCloud sc = new SteamCloud();
            sc.x = chimneyX + i * 6f * d;
            sc.y = chimneyY - i * 4f * d;
            sc.vx = (-18f - i * 5f) * d;
            sc.vy = (-28f - i * 4f) * d;
            sc.radius = (10f + i * 2.2f) * d;
            sc.alpha = 0.92f;
            sc.color = (i % 2 == 0) ? tintColor : 0xFFFFFFFF;
            steamClouds.add(sc);
        }

        float couplerX = w * 0.52f;
        float couplerY = h * 0.62f;
        for (int s = 0; s < 12; s++) {
            while (sparks.size() >= MAX_SPARKS) sparks.remove(0);
            double a = s * (Math.PI * 2.0 / 12.0);
            CouplerSpark sp = new CouplerSpark();
            sp.x = couplerX;
            sp.y = couplerY;
            sp.vx = (float) Math.cos(a) * 95f * d;
            sp.vy = (float) Math.sin(a) * 95f * d;
            sp.alpha = 1.0f;
            sparks.add(sp);
        }
        postInvalidateOnAnimation();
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
        float t = (now - birthMs) / 1000f;
        float d = getResources().getDisplayMetrics().density;

        if (w != cachedW || h != cachedH) {
            cachedW = w;
            cachedH = h;
            skyPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{0xFFE0F2FE, 0xFFF0FDF4, 0xFFDCFCE7},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP
            ));
            clipRoundPath.reset();
            oval.set(0f, 0f, w, h);
            clipRoundPath.addRoundRect(oval, 18f * d, 18f * d, Path.Direction.CW);
        }

        if (boostTimerSec > 0f) {
            boostTimerSec = Math.max(0f, boostTimerSec - dt);
            speedMultiplier = 1.0f + 4.2f * (boostTimerSec / 2.4f);
        } else {
            speedMultiplier = 1.0f;
        }
        scrollOffsetDp = (scrollOffsetDp + dt * 18f * speedMultiplier) % 360f;

        // Обрізаємо пейзаж за заокругленим контуром, щоб декорації не виглядали за межі білої картки
        canvas.save();
        canvas.clipPath(clipRoundPath);

        // 1. Ніжне небо долини
        canvas.drawRect(0f, 0f, w, h, skyPaint);

        // 2. Далекий смарагдовий пагорб
        hillPath.reset();
        hillPath.moveTo(0f, h * 0.54f);
        hillPath.quadTo(w * 0.30f, h * 0.40f, w * 0.62f, h * 0.52f);
        hillPath.quadTo(w * 0.84f, h * 0.60f, w, h * 0.46f);
        hillPath.lineTo(w, h);
        hillPath.lineTo(0f, h);
        hillPath.close();
        fillPaint.setColor(0xFF86EFAC);
        canvas.drawPath(hillPath, fillPaint);

        // 3. Рухомі декорації уздовж колії: вітряк, копиця сіна та соняшники
        float span = w + 120f * d;
        float windmillX = w - ((scrollOffsetDp * 0.7f * d) % span) + 50f * d;
        drawMiniWindmill(canvas, windmillX, h * 0.50f, d, t);

        float haystackX = w - (((scrollOffsetDp * 1.1f + 160f) * d) % span) + 50f * d;
        drawHaystack(canvas, haystackX, h * 0.66f, d);

        // Ближній луг під колією
        hillPath.reset();
        hillPath.moveTo(0f, h * 0.68f);
        hillPath.quadTo(w * 0.5f, h * 0.62f, w, h * 0.69f);
        hillPath.lineTo(w, h);
        hillPath.lineTo(0f, h);
        hillPath.close();
        fillPaint.setColor(0xFF4ADE80);
        canvas.drawPath(hillPath, fillPaint);

        // Соняшники обабіч залізниці
        for (int i = 0; i < 4; i++) {
            float sx = w - (((scrollOffsetDp * 1.5f + i * 90f) * d) % span) + 40f * d;
            drawSunflower(canvas, sx, h * 0.76f, d, t + i);
        }

        // 4. Кольорові хмаринки пари та золоті іскри магнітної зчіпки
        if (ValueAnimator.areAnimatorsEnabled()) {
            stepAndDrawSteamAndSparks(canvas, d, dt);
        } else {
            steamClouds.clear();
            sparks.clear();
            boostTimerSec = 0f;
        }
        canvas.restore();

        if (isShown() && ValueAnimator.areAnimatorsEnabled()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawMiniWindmill(Canvas canvas, float cx, float baseY, float d, float t) {
        fillPaint.setColor(0xFFFFFBEB);
        oval.set(cx - 7f * d, baseY - 24f * d, cx + 7f * d, baseY);
        canvas.drawRoundRect(oval, 3f * d, 3f * d, fillPaint);

        hillPath.reset();
        hillPath.moveTo(cx - 9f * d, baseY - 23f * d);
        hillPath.lineTo(cx, baseY - 31f * d);
        hillPath.lineTo(cx + 9f * d, baseY - 23f * d);
        hillPath.close();
        fillPaint.setColor(0xFFF97316);
        canvas.drawPath(hillPath, fillPaint);

        canvas.save();
        canvas.translate(cx, baseY - 20f * d);
        canvas.rotate(t * 36f * speedMultiplier);
        strokePaint.setColor(0xFF92400E);
        strokePaint.setStrokeWidth(2.0f * d);
        for (int i = 0; i < 4; i++) {
            canvas.drawLine(0f, 0f, 0f, -13f * d, strokePaint);
            canvas.rotate(90f);
        }
        canvas.restore();
    }

    private void drawHaystack(Canvas canvas, float cx, float baseY, float d) {
        fillPaint.setColor(0xFFFBBF24);
        oval.set(cx - 12f * d, baseY - 14f * d, cx + 12f * d, baseY + 2f * d);
        canvas.drawArc(oval, 180f, 180f, true, fillPaint);
    }

    private void drawSunflower(Canvas canvas, float cx, float baseY, float d, float phase) {
        float sway = (float) Math.sin(phase * 2.5f) * 2f * d;
        strokePaint.setColor(0xFF15803D);
        strokePaint.setStrokeWidth(2.0f * d);
        canvas.drawLine(cx, baseY, cx + sway, baseY - 12f * d, strokePaint);

        fillPaint.setColor(0xFFFACC15);
        canvas.drawCircle(cx + sway, baseY - 13f * d, 4.6f * d, fillPaint);
        fillPaint.setColor(0xFF78350F);
        canvas.drawCircle(cx + sway, baseY - 13f * d, 2.0f * d, fillPaint);
    }

    private void stepAndDrawSteamAndSparks(Canvas canvas, float d, float dt) {
        Iterator<SteamCloud> sit = steamClouds.iterator();
        while (sit.hasNext()) {
            SteamCloud s = sit.next();
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.radius += 12f * d * dt;
            s.alpha -= 0.85f * dt;
            if (s.alpha <= 0f) {
                sit.remove();
                continue;
            }
            fillPaint.setColor(s.color);
            fillPaint.setAlpha((int) (s.alpha * 225f));
            canvas.drawCircle(s.x, s.y, s.radius, fillPaint);
        }

        Iterator<CouplerSpark> kit = sparks.iterator();
        while (kit.hasNext()) {
            CouplerSpark sp = kit.next();
            sp.x += sp.vx * dt;
            sp.y += sp.vy * dt;
            sp.alpha -= 2.2f * dt;
            if (sp.alpha <= 0f) {
                kit.remove();
                continue;
            }
            fillPaint.setColor(0xFFFDE047);
            fillPaint.setAlpha((int) (sp.alpha * 255f));
            canvas.drawCircle(sp.x, sp.y, 3.4f * d, fillPaint);
        }
        fillPaint.setAlpha(255);
    }
}
