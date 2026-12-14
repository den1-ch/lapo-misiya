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

/**
 * Глянцева 3D-фольгована кулька з 5 казковими формами (Зірочка, Сердечко, Сонечко, Котик, Ведмедик),
 * об'ємним світловим бліком та хвилястою стрічкою внизу (v3.0).
 */
public class FoilBalloonView extends View {

    public enum Shape {
        STAR,
        HEART,
        SUN,
        KITTY,
        BEAR
    }

    private Shape shape = Shape.HEART;
    private int primaryColor = 0xFFF43F5E;
    private int deepColor = 0xFFBE123C;
    private int highlightColor = 0xFFFF99AC;
    private final long birthMs = SystemClock.elapsedRealtime();

    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ribbonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path bodyPath = new Path();
    private final Path ribbonPath = new Path();
    private final RectF oval = new RectF();
    private int cachedH = -1;
    private int cachedPrimary = 0;

    public FoilBalloonView(Context context) {
        super(context);
        init();
    }

    public FoilBalloonView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public FoilBalloonView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(2.4f * d);
        rimPaint.setColor(0x55FFFFFF);

        shinePaint.setStyle(Paint.Style.FILL);
        shinePaint.setColor(0x88FFFFFF);

        ribbonPaint.setStyle(Paint.Style.STROKE);
        ribbonPaint.setStrokeCap(Paint.Cap.ROUND);
        ribbonPaint.setStrokeWidth(2.6f * d);
    }

    public void configure(Shape balloonShape, int topLightHex, int mainHex, int darkHex) {
        this.shape = balloonShape != null ? balloonShape : Shape.HEART;
        this.highlightColor = topLightHex;
        this.primaryColor = mainHex;
        this.deepColor = darkHex;
        this.cachedH = -1;
        invalidate();
    }

    public int getPrimaryColor() {
        return primaryColor;
    }

    private void ensureGradient(int w, int h) {
        if (h == cachedH && primaryColor == cachedPrimary) return;
        cachedH = h;
        cachedPrimary = primaryColor;
        bodyPaint.setShader(new LinearGradient(
                w * 0.25f, 0f, w * 0.78f, h * 0.74f,
                new int[]{highlightColor, primaryColor, deepColor},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 4 || h <= 4) return;

        float d = getResources().getDisplayMetrics().density;
        float t = (SystemClock.elapsedRealtime() - birthMs) / 1000f;
        ensureGradient(w, h);

        float cx = w * 0.5f;
        float bodyBottom = h * 0.72f;
        float cy = bodyBottom * 0.52f;
        float rx = w * 0.44f;
        float ry = bodyBottom * 0.44f;

        // 1. Жива кучерява стрічка під кулькою
        ribbonPath.reset();
        float knotY = bodyBottom + 2f * d;
        float sway1 = (float) Math.sin(t * 3.4f) * 7f * d;
        float sway2 = (float) Math.cos(t * 3.0f) * 8f * d;
        ribbonPath.moveTo(cx, knotY);
        ribbonPath.cubicTo(
                cx + sway1, knotY + (h - knotY) * 0.35f,
                cx - sway2, knotY + (h - knotY) * 0.70f,
                cx + sway1 * 0.6f, h - 3f * d
        );
        ribbonPaint.setColor(0xDDFFFBEB);
        canvas.drawPath(ribbonPath, ribbonPaint);

        // Фольгований хвостик-вузлик кульки
        bodyPath.reset();
        bodyPath.moveTo(cx - 5f * d, bodyBottom - 2f * d);
        bodyPath.lineTo(cx + 5f * d, bodyBottom - 2f * d);
        bodyPath.lineTo(cx + 8f * d, bodyBottom + 6f * d);
        bodyPath.lineTo(cx - 8f * d, bodyBottom + 6f * d);
        bodyPath.close();
        detailPaint.setStyle(Paint.Style.FILL);
        detailPaint.setColor(deepColor);
        canvas.drawPath(bodyPath, detailPaint);

        // 2. Корпус 3D-фольгованої кульки обраної форми
        switch (shape) {
            case STAR:
                drawStarFoilBody(canvas, cx, cy + 2f * d, Math.min(rx, ry) * 1.12f);
                break;
            case HEART:
                drawHeartFoilBody(canvas, cx, cy, rx * 1.05f, ry * 1.05f);
                break;
            case SUN:
                drawSunFoilBody(canvas, cx, cy, Math.min(rx, ry) * 0.96f, d, t);
                break;
            case KITTY:
                drawKittyFoilBody(canvas, cx, cy + 3f * d, rx * 0.95f, ry * 0.92f, d);
                break;
            case BEAR:
            default:
                drawBearFoilBody(canvas, cx, cy + 3f * d, rx * 0.95f, ry * 0.92f, d);
                break;
        }

        // 3. Глянцевий вигнутий відблиск вікна на фользі
        canvas.save();
        canvas.translate(cx - rx * 0.36f, cy - ry * 0.34f);
        canvas.rotate(-26f);
        shinePaint.setColor(0x80FFFFFF);
        oval.set(-rx * 0.24f, -ry * 0.13f, rx * 0.24f, ry * 0.13f);
        canvas.drawOval(oval, shinePaint);
        shinePaint.setColor(0xAAFFFFFF);
        canvas.drawCircle(rx * 0.28f, 0f, 3.2f * d, shinePaint);
        canvas.restore();

        if (isShown() && ValueAnimator.areAnimatorsEnabled()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawStarFoilBody(Canvas canvas, float cx, float cy, float outerR) {
        float innerR = outerR * 0.56f;
        bodyPath.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2.0 + i * (Math.PI / 5.0);
            float r = (i % 2 == 0) ? outerR : innerR;
            float x = cx + (float) Math.cos(a) * r;
            float y = cy + (float) Math.sin(a) * r;
            if (i == 0) {
                bodyPath.moveTo(x, y);
            } else {
                bodyPath.lineTo(x, y);
            }
        }
        bodyPath.close();
        Paint roundedJoin = new Paint(bodyPaint);
        roundedJoin.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(bodyPath, bodyPaint);
        canvas.drawPath(bodyPath, rimPaint);
    }

    private void drawHeartFoilBody(Canvas canvas, float cx, float cy, float rx, float ry) {
        bodyPath.reset();
        float topDip = cy - ry * 0.52f;
        float bottomTip = cy + ry * 0.96f;
        bodyPath.moveTo(cx, bottomTip);
        bodyPath.cubicTo(cx - rx * 1.32f, cy + ry * 0.22f, cx - rx * 0.95f, cy - ry * 1.05f, cx, topDip);
        bodyPath.cubicTo(cx + rx * 0.95f, cy - ry * 1.05f, cx + rx * 1.32f, cy + ry * 0.22f, cx, bottomTip);
        bodyPath.close();
        canvas.drawPath(bodyPath, bodyPaint);
        canvas.drawPath(bodyPath, rimPaint);
    }

    private void drawSunFoilBody(Canvas canvas, float cx, float cy, float r, float d, float t) {
        // М'які хвилясті сонячні промінчики по колу
        detailPaint.setStyle(Paint.Style.FILL);
        detailPaint.setColor(highlightColor);
        int rays = 12;
        for (int i = 0; i < rays; i++) {
            double a = i * (Math.PI * 2.0 / rays) + t * 0.35;
            float px = cx + (float) Math.cos(a) * (r * 0.96f);
            float py = cy + (float) Math.sin(a) * (r * 0.96f);
            canvas.drawCircle(px, py, 6.5f * d, detailPaint);
        }
        oval.set(cx - r, cy - r, cx + r, cy + r);
        canvas.drawOval(oval, bodyPaint);
        canvas.drawOval(oval, rimPaint);
    }

    private void drawKittyFoilBody(Canvas canvas, float cx, float cy, float rx, float ry, float d) {
        // Гострі вушка котика зверху
        bodyPath.reset();
        bodyPath.moveTo(cx - rx * 0.78f, cy - ry * 0.35f);
        bodyPath.lineTo(cx - rx * 0.62f, cy - ry * 1.12f);
        bodyPath.lineTo(cx - rx * 0.18f, cy - ry * 0.78f);
        bodyPath.close();
        canvas.drawPath(bodyPath, bodyPaint);

        bodyPath.reset();
        bodyPath.moveTo(cx + rx * 0.78f, cy - ry * 0.35f);
        bodyPath.lineTo(cx + rx * 0.62f, cy - ry * 1.12f);
        bodyPath.lineTo(cx + rx * 0.18f, cy - ry * 0.78f);
        bodyPath.close();
        canvas.drawPath(bodyPath, bodyPaint);

        // Рожеві серединки вушок
        detailPaint.setColor(0x88FFE4E6);
        canvas.drawCircle(cx - rx * 0.54f, cy - ry * 0.82f, 4.5f * d, detailPaint);
        canvas.drawCircle(cx + rx * 0.54f, cy - ry * 0.82f, 4.5f * d, detailPaint);

        oval.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(oval, bodyPaint);
        canvas.drawOval(oval, rimPaint);

        // Ніжні білі вусики з боків, щоб не заважати літерам у центрі
        rimPaint.setColor(0x88FFFFFF);
        canvas.drawLine(cx - rx * 0.95f, cy + 2f * d, cx - rx * 0.68f, cy + 4f * d, rimPaint);
        canvas.drawLine(cx + rx * 0.68f, cy + 4f * d, cx + rx * 0.95f, cy + 2f * d, rimPaint);
        rimPaint.setColor(0x55FFFFFF);
    }

    private void drawBearFoilBody(Canvas canvas, float cx, float cy, float rx, float ry, float d) {
        // Кругленькі вушка ведмедика
        canvas.drawCircle(cx - rx * 0.65f, cy - ry * 0.74f, 12.5f * d, bodyPaint);
        canvas.drawCircle(cx + rx * 0.65f, cy - ry * 0.74f, 12.5f * d, bodyPaint);

        detailPaint.setColor(0x66FEF3C7);
        canvas.drawCircle(cx - rx * 0.65f, cy - ry * 0.74f, 6.2f * d, detailPaint);
        canvas.drawCircle(cx + rx * 0.65f, cy - ry * 0.74f, 6.2f * d, detailPaint);

        oval.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(oval, bodyPaint);
        canvas.drawOval(oval, rimPaint);
    }
}
