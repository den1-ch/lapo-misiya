package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.util.Calendar;

/**
 * Жива панорама «Казкова Долина Пригод» для головного екрана (v3.0):
 * - Автоматична зміна атмосфери за часом доби (Ранок / День / Вечір) + ручне перемикання
 * - Багатошарові пагорби, вітряк, затишний будиночок із соняшниками, звивиста стежка та річка
 * - Денні пурхаючі метелики, ранкові промені сонця або вечірні мерехтливі світлячки й зорі
 */
public class AdventureValleyMapView extends View {

    public enum TimeOfDay {
        MORNING,
        DAY,
        EVENING
    }

    private TimeOfDay timeOfDay = detectSystemTimeOfDay();
    private final long startMs = SystemClock.elapsedRealtime();

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trailDashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path hillPath = new Path();
    private final Path trailPath = new Path();
    private final Path riverPath = new Path();
    private final RectF oval = new RectF();

    private int cachedW = -1;
    private int cachedH = -1;
    private TimeOfDay cachedSkyMode = null;

    public AdventureValleyMapView(Context context) {
        super(context);
        init();
    }

    public AdventureValleyMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AdventureValleyMapView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        trailDashPaint.setStyle(Paint.Style.STROKE);
        trailDashPaint.setStrokeCap(Paint.Cap.ROUND);
        trailDashPaint.setStrokeWidth(4.5f * density);
        trailDashPaint.setPathEffect(new DashPathEffect(new float[]{12f * density, 10f * density}, 0f));
    }

    public static TimeOfDay detectSystemTimeOfDay() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 6 && hour <= 10) {
            return TimeOfDay.MORNING;
        } else if (hour >= 11 && hour <= 17) {
            return TimeOfDay.DAY;
        } else {
            return TimeOfDay.EVENING;
        }
    }

    public TimeOfDay getTimeOfDay() {
        return timeOfDay;
    }

    public void setTimeOfDay(TimeOfDay mode) {
        if (mode != null && this.timeOfDay != mode) {
            this.timeOfDay = mode;
            this.cachedSkyMode = null;
            invalidate();
        }
    }

    public TimeOfDay cycleTimeOfDay() {
        if (timeOfDay == TimeOfDay.MORNING) {
            setTimeOfDay(TimeOfDay.DAY);
        } else if (timeOfDay == TimeOfDay.DAY) {
            setTimeOfDay(TimeOfDay.EVENING);
        } else {
            setTimeOfDay(TimeOfDay.MORNING);
        }
        return timeOfDay;
    }

    public String getTimeBadgeLabel() {
        switch (timeOfDay) {
            case MORNING:
                return "🌅 Ранок";
            case EVENING:
                return "🌙 Вечір";
            case DAY:
            default:
                return "☀️ День";
        }
    }

    public boolean isEveningMode() {
        return timeOfDay == TimeOfDay.EVENING;
    }

    private void ensureSkyShader(int w, int h) {
        if (w == cachedW && h == cachedH && timeOfDay == cachedSkyMode) {
            return;
        }
        cachedW = w;
        cachedH = h;
        cachedSkyMode = timeOfDay;

        int[] colors;
        if (timeOfDay == TimeOfDay.MORNING) {
            colors = new int[]{0xFF7DD3FC, 0xFFFDE68A, 0xFFFFFBEB};
        } else if (timeOfDay == TimeOfDay.EVENING) {
            colors = new int[]{0xFF1E1B4B, 0xFF4338CA, 0xFFFB7185};
        } else {
            colors = new int[]{0xFF38BDF8, 0xFF7DD3FC, 0xFFE0F9FF};
        }
        skyPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h * 0.65f,
                colors, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float t = (SystemClock.elapsedRealtime() - startMs) / 1000f;

        ensureSkyShader(w, h);
        canvas.drawRect(0f, 0f, w, h, skyPaint);

        // 1. Небесні світила, веселка (вдень), зорі (ввечері) та хмаринки
        drawSkyCelestials(canvas, w, h, d, t);
        drawDriftingClouds(canvas, w, h, d, t);

        // 2. Три глибинні шари мальовничих пагорбів Долини
        int farHillCol = (timeOfDay == TimeOfDay.EVENING) ? 0xFF312E81
                : (timeOfDay == TimeOfDay.MORNING ? 0xFF86EFAC : 0xFF6EE7B7);
        int midHillCol = (timeOfDay == TimeOfDay.EVENING) ? 0xFF1E3A5F
                : (timeOfDay == TimeOfDay.MORNING ? 0xFF4ADE80 : 0xFF34D399);
        int nearMeadowCol = (timeOfDay == TimeOfDay.EVENING) ? 0xFF0F2942
                : (timeOfDay == TimeOfDay.MORNING ? 0xFF22C55E : 0xFF10B981);

        hillPath.reset();
        hillPath.moveTo(0f, h * 0.34f);
        hillPath.quadTo(w * 0.28f, h * 0.25f, w * 0.58f, h * 0.33f);
        hillPath.quadTo(w * 0.82f, h * 0.39f, w, h * 0.30f);
        hillPath.lineTo(w, h);
        hillPath.lineTo(0f, h);
        hillPath.close();
        fillPaint.setColor(farHillCol);
        canvas.drawPath(hillPath, fillPaint);

        // Вітряк на далекому пагорбі справа та затишний будиночок зліва
        drawWindmill(canvas, w * 0.86f, h * 0.29f, d, t);
        drawCozyCottage(canvas, w * 0.14f, h * 0.30f, d, t);

        // Середній пагорб
        hillPath.reset();
        hillPath.moveTo(0f, h * 0.48f);
        hillPath.quadTo(w * 0.35f, h * 0.56f, w * 0.68f, h * 0.46f);
        hillPath.quadTo(w * 0.88f, h * 0.41f, w, h * 0.49f);
        hillPath.lineTo(w, h);
        hillPath.lineTo(0f, h);
        hillPath.close();
        fillPaint.setColor(midHillCol);
        canvas.drawPath(hillPath, fillPaint);

        // Ближня квітуча галявина
        hillPath.reset();
        hillPath.moveTo(0f, h * 0.68f);
        hillPath.quadTo(w * 0.42f, h * 0.61f, w, h * 0.72f);
        hillPath.lineTo(w, h);
        hillPath.lineTo(0f, h);
        hillPath.close();
        fillPaint.setColor(nearMeadowCol);
        canvas.drawPath(hillPath, fillPaint);

        // 3. Блакитна Річка Складів у долині з живими хвильками
        riverPath.reset();
        riverPath.moveTo(-20f * d, h * 0.24f);
        riverPath.cubicTo(w * 0.32f, h * 0.28f, w * 0.18f, h * 0.52f, -10f * d, h * 0.60f);
        strokePaint.setColor(timeOfDay == TimeOfDay.EVENING ? 0xFF0284C7 : 0xFF38BDF8);
        strokePaint.setStrokeWidth(26f * d);
        canvas.drawPath(riverPath, strokePaint);

        strokePaint.setColor(0x88E0F2FE);
        strokePaint.setStrokeWidth(3f * d);
        float rippleShift = (float) Math.sin(t * 2.2f) * 6f * d;
        canvas.drawLine(w * 0.06f + rippleShift, h * 0.36f, w * 0.15f + rippleShift, h * 0.37f, strokePaint);
        canvas.drawLine(w * 0.04f - rippleShift, h * 0.46f, w * 0.12f - rippleShift, h * 0.47f, strokePaint);

        // 4. Золотиста звивиста стежка пригод через усі 5 станцій карти
        trailPath.reset();
        trailPath.moveTo(w * 0.26f, h * 0.17f);
        trailPath.cubicTo(w * 0.86f, h * 0.28f, w * 0.14f, h * 0.46f, w * 0.78f, h * 0.62f);
        trailPath.cubicTo(w * 0.92f, h * 0.72f, w * 0.22f, h * 0.82f, w * 0.52f, h * 0.95f);

        strokePaint.setColor(timeOfDay == TimeOfDay.EVENING ? 0xFF92400E : 0xFFD97706);
        strokePaint.setStrokeWidth(34f * d);
        strokePaint.setAlpha(150);
        canvas.drawPath(trailPath, strokePaint);

        strokePaint.setColor(timeOfDay == TimeOfDay.EVENING ? 0xFFFDE68A : 0xFFFEF3C7);
        strokePaint.setStrokeWidth(24f * d);
        strokePaint.setAlpha(210);
        canvas.drawPath(trailPath, strokePaint);
        strokePaint.setAlpha(255);

        trailDashPaint.setColor(0x88B45309);
        canvas.drawPath(trailPath, trailDashPaint);

        // 5. Квіточки соняшників і кульбабок уздовж галявини
        drawMeadowFlowers(canvas, w, h, d, t);

        // 6. Жива фауна за часом доби: метелики вдень/вранці або золоті світлячки ввечері!
        if (timeOfDay == TimeOfDay.EVENING) {
            drawFireflies(canvas, w, h, d, t);
        } else {
            drawButterflies(canvas, w, h, d, t);
        }

        if (isShown() && ValueAnimator.areAnimatorsEnabled()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawSkyCelestials(Canvas canvas, int w, int h, float d, float t) {
        if (timeOfDay == TimeOfDay.EVENING) {
            // Мерехтливі зірочки та теплий півмісяць
            for (int i = 0; i < 16; i++) {
                float sx = ((i * 73 + 19) % 94 + 3) / 100f * w;
                float sy = ((i * 41 + 7) % 24 + 3) / 100f * h;
                float twinkle = 0.45f + 0.55f * (float) Math.abs(Math.sin(t * 2.1f + i));
                fillPaint.setColor(0xFFFEF9C3);
                fillPaint.setAlpha((int) (twinkle * 240f));
                canvas.drawCircle(sx, sy, (1.6f + (i % 2) * 1.1f) * d, fillPaint);
            }
            fillPaint.setAlpha(255);

            float mx = w * 0.85f;
            float my = h * 0.11f;
            fillPaint.setColor(0x33FDE047);
            canvas.drawCircle(mx, my, 28f * d, fillPaint);
            fillPaint.setColor(0xFFFEF08A);
            canvas.drawCircle(mx, my, 18f * d, fillPaint);
            fillPaint.setColor(0xFF282469);
            canvas.drawCircle(mx + 6f * d, my - 4f * d, 15f * d, fillPaint);
        } else {
            // Ніжна веселка вдень
            if (timeOfDay == TimeOfDay.DAY) {
                int[] arcCols = {0x44F43F5E, 0x44FB923C, 0x44FACC15, 0x444ADE80, 0x4438BDF8};
                strokePaint.setStrokeWidth(5f * d);
                for (int i = 0; i < arcCols.length; i++) {
                    strokePaint.setColor(arcCols[i]);
                    float inset = i * 5f * d;
                    oval.set(w * 0.12f + inset, h * 0.08f + inset, w * 0.88f - inset, h * 0.52f - inset);
                    canvas.drawArc(oval, 195f, 150f, false, strokePaint);
                }
            }

            // Тепле сонечко з променями, що дихають
            float sx = (timeOfDay == TimeOfDay.MORNING) ? w * 0.18f : w * 0.84f;
            float sy = (timeOfDay == TimeOfDay.MORNING) ? h * 0.16f : h * 0.11f;
            float pulse = 1f + 0.08f * (float) Math.sin(t * 2.4f);

            fillPaint.setColor(0x33FDE047);
            canvas.drawCircle(sx, sy, 38f * d * pulse, fillPaint);
            fillPaint.setColor(0x55FACC15);
            canvas.drawCircle(sx, sy, 27f * d * pulse, fillPaint);
            fillPaint.setColor(0xFFFDE047);
            canvas.drawCircle(sx, sy, 19f * d, fillPaint);
        }
    }

    private void drawDriftingClouds(Canvas canvas, int w, int h, float d, float t) {
        int cloudCol = (timeOfDay == TimeOfDay.EVENING) ? 0x55C7D2FE : 0xDDF8FAFC;
        fillPaint.setColor(cloudCol);

        float c1x = ((t * 12f * d) % (w + 160f * d)) - 80f * d;
        drawPuffyCloud(canvas, c1x, h * 0.12f, 22f * d);

        float c2x = ((w * 0.55f + t * 8f * d) % (w + 160f * d)) - 80f * d;
        drawPuffyCloud(canvas, c2x, h * 0.20f, 17f * d);
    }

    private void drawPuffyCloud(Canvas canvas, float cx, float cy, float r) {
        canvas.drawCircle(cx, cy, r, fillPaint);
        canvas.drawCircle(cx - r * 0.85f, cy + r * 0.2f, r * 0.75f, fillPaint);
        canvas.drawCircle(cx + r * 0.85f, cy + r * 0.2f, r * 0.78f, fillPaint);
    }

    private void drawWindmill(Canvas canvas, float cx, float baseY, float d, float t) {
        // Вежа вітряка
        hillPath.reset();
        hillPath.moveTo(cx - 10f * d, baseY);
        hillPath.lineTo(cx - 6f * d, baseY - 34f * d);
        hillPath.lineTo(cx + 6f * d, baseY - 34f * d);
        hillPath.lineTo(cx + 10f * d, baseY);
        hillPath.close();
        fillPaint.setColor(timeOfDay == TimeOfDay.EVENING ? 0xFFCBD5E1 : 0xFFFFFBEB);
        canvas.drawPath(hillPath, fillPaint);

        // Дашок
        hillPath.reset();
        hillPath.moveTo(cx - 8f * d, baseY - 34f * d);
        hillPath.lineTo(cx, baseY - 43f * d);
        hillPath.lineTo(cx + 8f * d, baseY - 34f * d);
        hillPath.close();
        fillPaint.setColor(0xFFEF4444);
        canvas.drawPath(hillPath, fillPaint);

        // Крила вітряка, що плавно обертаються
        canvas.save();
        canvas.translate(cx, baseY - 30f * d);
        canvas.rotate(t * 28f);
        strokePaint.setColor(0xFF92400E);
        strokePaint.setStrokeWidth(2.6f * d);
        for (int i = 0; i < 4; i++) {
            canvas.drawLine(0f, 0f, 0f, -18f * d, strokePaint);
            canvas.rotate(90f);
        }
        fillPaint.setColor(0xFFFACC15);
        canvas.drawCircle(0f, 0f, 3.2f * d, fillPaint);
        canvas.restore();
    }

    private void drawCozyCottage(Canvas canvas, float cx, float baseY, float d, float t) {
        // Стіни хатинки
        fillPaint.setColor(timeOfDay == TimeOfDay.EVENING ? 0xFFE2E8F0 : 0xFFFFFBEB);
        oval.set(cx - 15f * d, baseY - 22f * d, cx + 15f * d, baseY);
        canvas.drawRoundRect(oval, 4f * d, 4f * d, fillPaint);

        // Черепичний дах
        hillPath.reset();
        hillPath.moveTo(cx - 19f * d, baseY - 20f * d);
        hillPath.lineTo(cx, baseY - 35f * d);
        hillPath.lineTo(cx + 19f * d, baseY - 20f * d);
        hillPath.close();
        fillPaint.setColor(0xFFF97316);
        canvas.drawPath(hillPath, fillPaint);

        // Віконечко (ввечері тепло світиться золотим вогником!)
        fillPaint.setColor(timeOfDay == TimeOfDay.EVENING ? 0xFFFDE047 : 0xFF38BDF8);
        oval.set(cx - 5f * d, baseY - 15f * d, cx + 5f * d, baseY - 6f * d);
        canvas.drawRoundRect(oval, 2f * d, 2f * d, fillPaint);

        // Соняшник біля хатинки
        float sway = (float) Math.sin(t * 2.5f) * 2f * d;
        strokePaint.setColor(0xFF15803D);
        strokePaint.setStrokeWidth(2.2f * d);
        canvas.drawLine(cx + 20f * d, baseY, cx + 20f * d + sway, baseY - 14f * d, strokePaint);
        fillPaint.setColor(0xFFFACC15);
        canvas.drawCircle(cx + 20f * d + sway, baseY - 15f * d, 5f * d, fillPaint);
        fillPaint.setColor(0xFF78350F);
        canvas.drawCircle(cx + 20f * d + sway, baseY - 15f * d, 2.3f * d, fillPaint);
    }

    private void drawMeadowFlowers(Canvas canvas, int w, int h, float d, float t) {
        float[] fx = {0.08f, 0.91f, 0.12f, 0.89f, 0.07f, 0.93f};
        float[] fy = {0.56f, 0.54f, 0.74f, 0.78f, 0.90f, 0.91f};
        int[] cols = {0xFFFACC15, 0xFFFB7185, 0xFFFFFBEB, 0xFFFACC15, 0xFFFB7185, 0xFFFFFBEB};

        for (int i = 0; i < fx.length; i++) {
            float x = w * fx[i] + (float) Math.sin(t * 2.2f + i) * 2f * d;
            float y = h * fy[i];
            fillPaint.setColor(cols[i]);
            canvas.drawCircle(x, y, 4.2f * d, fillPaint);
            fillPaint.setColor(0xFFF59E0B);
            canvas.drawCircle(x, y, 1.8f * d, fillPaint);
        }
    }

    private void drawButterflies(Canvas canvas, int w, int h, float d, float t) {
        int[] wingColors = {0xFFF472B6, 0xFFFACC15, 0xFFA78BFA};
        for (int i = 0; i < 3; i++) {
            float bx = w * (0.12f + 0.36f * i) + (float) Math.sin(t * 1.1f + i * 2.1f) * 34f * d;
            float by = h * (0.28f + 0.22f * i) + (float) Math.cos(t * 1.6f + i) * 18f * d;
            float flap = 0.45f + 0.55f * (float) Math.abs(Math.sin(t * 11f + i));

            canvas.save();
            canvas.translate(bx, by);
            canvas.rotate((float) Math.sin(t * 2f + i) * 18f);
            fillPaint.setColor(wingColors[i]);
            oval.set(-7f * d * flap, -5f * d, -1f * d, 4f * d);
            canvas.drawOval(oval, fillPaint);
            oval.set(1f * d, -5f * d, 7f * d * flap, 4f * d);
            canvas.drawOval(oval, fillPaint);
            fillPaint.setColor(0xFF451A03);
            oval.set(-1.2f * d, -4.5f * d, 1.2f * d, 4.5f * d);
            canvas.drawOval(oval, fillPaint);
            canvas.restore();
        }
    }

    private void drawFireflies(Canvas canvas, int w, int h, float d, float t) {
        for (int i = 0; i < 10; i++) {
            float fx = w * ((i * 19 + 9) % 88 + 6) / 100f + (float) Math.sin(t * 1.3f + i) * 18f * d;
            float fy = h * (0.35f + (i % 5) * 0.12f) + (float) Math.cos(t * 1.5f + i * 1.7f) * 12f * d;
            float glow = 0.35f + 0.65f * (float) Math.abs(Math.sin(t * 3.0f + i * 1.3f));

            fillPaint.setColor(0xFFFDE047);
            fillPaint.setAlpha((int) (glow * 90f));
            canvas.drawCircle(fx, fy, 9f * d, fillPaint);
            fillPaint.setAlpha((int) (glow * 245f));
            canvas.drawCircle(fx, fy, 3.0f * d, fillPaint);
        }
        fillPaint.setAlpha(255);
    }
}
