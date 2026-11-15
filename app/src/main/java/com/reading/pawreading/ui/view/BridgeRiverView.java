package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Казкова жива сцена для Першої гри «Місток складів» (v2.5):
 * - Сонячне небо, жива блакитна річка з анімованими хвильками та лататтям
 * - Зелений берег старту зліва та піщано-зелений острів скарбів справа (1 або 2 острови у режимі розвилки)
 * - Дерев'яний місток із дощечками, які послідовно засвічуються кольорами веселки під час руху пікапа!
 */
public class BridgeRiverView extends View {

    private static final int[] PLANK_RAINBOW = {
            0xFFFBBF24, // Sunny Gold
            0xFFFB923C, // Warm Orange
            0xFFF472B6, // Candy Pink
            0xFFA78BFA, // Soft Purple
            0xFF38BDF8, // Sky Blue
            0xFF34D399, // Emerald Mint
            0xFFFACC15  // Bright Yellow
    };

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint riverPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint foamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grassDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint woodRailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint woodPilingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plankIdlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plankActivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plankStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lilyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lotusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint palmTrunkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint palmLeafPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF tempRect = new RectF();
    private final Path tempPath = new Path();

    private ValueAnimator waterAnimator;
    private float animPhase = 0f;

    private boolean forkMode = false;
    private float dragProgress = 0f; // 0..1
    private int activeBranch = 0;    // 0 = straight/both, -1 = upper, +1 = lower
    private boolean mergedCelebration = false;

    public BridgeRiverView(Context context) {
        super(context);
        init();
    }

    public BridgeRiverView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BridgeRiverView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;

        sunPaint.setColor(0xFFFDE047);
        sunGlowPaint.setColor(0x55FEF08A);

        riverPaint.setColor(0xFF38BDF8);
        foamPaint.setColor(0x88BAE6FD);
        foamPaint.setStyle(Paint.Style.STROKE);
        foamPaint.setStrokeWidth(6f * d);

        wavePaint.setColor(0xAAFFFFFF);
        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setStrokeWidth(3.2f * d);

        sandPaint.setColor(0xFFFDE68A);
        grassPaint.setColor(0xFF34D399);
        grassDarkPaint.setColor(0xFF10B981);

        woodRailPaint.setColor(0xFF92400E);
        woodRailPaint.setStyle(Paint.Style.STROKE);
        woodRailPaint.setStrokeCap(Paint.Cap.ROUND);
        woodRailPaint.setStrokeWidth(6f * d);

        woodPilingPaint.setColor(0xFF78350F);
        plankIdlePaint.setColor(0xFFD97706);

        plankStrokePaint.setStyle(Paint.Style.STROKE);
        plankStrokePaint.setStrokeWidth(2.2f * d);
        plankStrokePaint.setColor(0xFFFEF3C7);

        lilyPaint.setColor(0xFF22C55E);
        lotusPaint.setColor(0xFFF472B6);

        palmTrunkPaint.setColor(0xFFB45309);
        palmTrunkPaint.setStyle(Paint.Style.STROKE);
        palmTrunkPaint.setStrokeCap(Paint.Cap.ROUND);
        palmTrunkPaint.setStrokeWidth(5.5f * d);

        palmLeafPaint.setColor(0xFF16A34A);
    }

    public void setForkMode(boolean fork) {
        this.forkMode = fork;
        invalidate();
    }

    public void setBridgeState(float progress, int branch, boolean merged) {
        this.dragProgress = Math.max(0f, Math.min(1f, progress));
        this.activeBranch = branch;
        this.mergedCelebration = merged;
        invalidate();
    }

    public float getStartShoreCenterY() {
        int h = getHeight() > 0 ? getHeight() : 1600;
        return forkMode ? h * 0.56f : h * 0.55f;
    }

    public float getSingleIslandCenterY() {
        int h = getHeight() > 0 ? getHeight() : 1600;
        return h * 0.55f;
    }

    public float getUpperIslandCenterY() {
        int h = getHeight() > 0 ? getHeight() : 1600;
        return h * 0.42f;
    }

    public float getLowerIslandCenterY() {
        int h = getHeight() > 0 ? getHeight() : 1600;
        return h * 0.71f;
    }

    public float getBridgeLeftX() {
        int w = getWidth() > 0 ? getWidth() : 1080;
        return w * 0.25f;
    }

    public float getBridgeRightX() {
        int w = getWidth() > 0 ? getWidth() : 1080;
        return w * 0.72f;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            skyPaint.setShader(new LinearGradient(
                    0, 0, 0, h,
                    new int[]{0xFF7DD3FC, 0xFFBAE6FD, 0xFFE0F2FE},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP
            ));
            riverPaint.setShader(new LinearGradient(
                    w * 0.22f, 0, w * 0.76f, 0,
                    new int[]{0xFF38BDF8, 0xFF0EA5E9, 0xFF38BDF8},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startWaterAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (waterAnimator != null) {
            waterAnimator.cancel();
            waterAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    private void startWaterAnimation() {
        if (waterAnimator != null) {
            waterAnimator.cancel();
        }
        waterAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
        waterAnimator.setDuration(3600L);
        waterAnimator.setRepeatCount(ValueAnimator.INFINITE);
        waterAnimator.setInterpolator(new LinearInterpolator());
        waterAnimator.addUpdateListener(a -> {
            animPhase = (float) a.getAnimatedValue();
            invalidate();
        });
        waterAnimator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float d = getResources().getDisplayMetrics().density;

        // 1. Сонячне небо
        canvas.drawRect(0, 0, w, h, skyPaint);

        float sunX = w * 0.14f;
        float sunY = h * 0.16f;
        float pulse = 1f + 0.08f * (float) Math.sin(animPhase * 2f);
        canvas.drawCircle(sunX, sunY, 44f * d * pulse, sunGlowPaint);
        canvas.drawCircle(sunX, sunY, 28f * d, sunPaint);

        // 2. Далекий зелений горизонт лугів
        tempPath.reset();
        tempPath.moveTo(0, h * 0.30f);
        tempPath.quadTo(w * 0.25f, h * 0.26f, w * 0.5f, h * 0.30f);
        tempPath.quadTo(w * 0.78f, h * 0.33f, w, h * 0.28f);
        tempPath.lineTo(w, h);
        tempPath.lineTo(0, h);
        tempPath.close();
        grassDarkPaint.setColor(0xFF86EFAC);
        canvas.drawPath(tempPath, grassDarkPaint);

        // 3. Блакитна річка по центру зі спіненими берегами
        float riverLeft = w * 0.24f;
        float riverRight = w * 0.74f;
        tempRect.set(riverLeft, h * 0.28f, riverRight, h);
        canvas.drawRect(tempRect, riverPaint);
        canvas.drawLine(riverLeft + 3f * d, h * 0.28f, riverLeft + 3f * d, h, foamPaint);
        canvas.drawLine(riverRight - 3f * d, h * 0.28f, riverRight - 3f * d, h, foamPaint);

        // Хвильки на воді
        drawRiverWaves(canvas, riverLeft, riverRight, h, d);

        // Латаття з квіточками
        float sway = (float) Math.sin(animPhase) * 5f * d;
        drawLilyPad(canvas, riverLeft + (riverRight - riverLeft) * 0.28f + sway, h * 0.35f, d);
        drawLilyPad(canvas, riverLeft + (riverRight - riverLeft) * 0.68f - sway, h * 0.84f, d);

        // 4. Лівий берег старту (піщана облямівка + зелений пагорб)
        float startY = getStartShoreCenterY();
        tempRect.set(-w * 0.22f, startY - 118f * d, w * 0.29f, h + 40f * d);
        canvas.drawRoundRect(tempRect, 68f * d, 68f * d, sandPaint);
        tempRect.inset(8f * d, 8f * d);
        canvas.drawRoundRect(tempRect, 62f * d, 62f * d, grassPaint);

        // 5. Правий острів (або 2 острови у режимі розвилки!)
        if (!forkMode) {
            float islandY = getSingleIslandCenterY();
            drawIsland(canvas, w * 0.69f, islandY - 112f * d, w * 1.18f, islandY + 132f * d, d, true);
            drawStraightBridge(canvas, getBridgeLeftX(), getBridgeRightX(), startY + 26f * d, d);
        } else {
            float upY = getUpperIslandCenterY();
            float lowY = getLowerIslandCenterY();
            drawIsland(canvas, w * 0.69f, upY - 78f * d, w * 1.18f, upY + 84f * d, d, true);
            drawIsland(canvas, w * 0.69f, lowY - 78f * d, w * 1.18f, lowY + 84f * d, d, false);
            drawForkedBridge(
                    canvas,
                    getBridgeLeftX(),
                    getBridgeRightX(),
                    startY + 24f * d,
                    upY + 20f * d,
                    lowY + 20f * d,
                    d
            );
        }
    }

    private void drawRiverWaves(Canvas canvas, float left, float right, int h, float d) {
        float width = right - left;
        float drift = (animPhase / (float) (Math.PI * 2.0)) * 90f * d;
        for (int row = 0; row < 6; row++) {
            float baseY = h * 0.32f + row * 95f * d + drift;
            if (baseY > h) {
                baseY -= 570f * d;
            }
            float cx = left + width * ((row % 2 == 0) ? 0.36f : 0.64f);
            tempPath.reset();
            tempPath.moveTo(cx - 22f * d, baseY);
            tempPath.quadTo(cx - 11f * d, baseY - 6f * d, cx, baseY);
            tempPath.quadTo(cx + 11f * d, baseY + 6f * d, cx + 22f * d, baseY);
            canvas.drawPath(tempPath, wavePaint);
        }
    }

    private void drawLilyPad(Canvas canvas, float cx, float cy, float d) {
        canvas.drawCircle(cx, cy, 15f * d, lilyPaint);
        canvas.drawCircle(cx + 2f * d, cy - 3f * d, 5.5f * d, lotusPaint);
    }

    private void drawIsland(
            Canvas canvas, float left, float top, float right, float bottom, float d, boolean withPalm
    ) {
        tempRect.set(left, top, right, bottom);
        canvas.drawRoundRect(tempRect, 58f * d, 58f * d, sandPaint);
        tempRect.inset(8f * d, 8f * d);
        canvas.drawRoundRect(tempRect, 52f * d, 52f * d, grassPaint);

        if (withPalm) {
            float px = left + 76f * d;
            float py = top + 24f * d;
            tempPath.reset();
            tempPath.moveTo(px, py + 24f * d);
            tempPath.quadTo(px + 6f * d, py + 8f * d, px + 2f * d, py - 8f * d);
            canvas.drawPath(tempPath, palmTrunkPaint);

            canvas.drawOval(px - 20f * d, py - 16f * d, px + 4f * d, py - 4f * d, palmLeafPaint);
            canvas.drawOval(px, py - 16f * d, px + 24f * d, py - 4f * d, palmLeafPaint);
            canvas.drawOval(px - 10f * d, py - 24f * d, px + 14f * d, py - 10f * d, palmLeafPaint);
        }
    }

    private void drawStraightBridge(Canvas canvas, float startX, float endX, float deckY, float d) {
        // Дерев'яні опори в річці
        float p1 = startX + (endX - startX) * 0.30f;
        float p2 = startX + (endX - startX) * 0.70f;
        canvas.drawRoundRect(p1 - 6f * d, deckY, p1 + 6f * d, deckY + 46f * d, 4f * d, 4f * d, woodPilingPaint);
        canvas.drawRoundRect(p2 - 6f * d, deckY, p2 + 6f * d, deckY + 46f * d, 4f * d, 4f * d, woodPilingPaint);

        // Поручні мосту
        canvas.drawLine(startX - 8f * d, deckY - 12f * d, endX + 8f * d, deckY - 12f * d, woodRailPaint);
        canvas.drawLine(startX - 8f * d, deckY + 16f * d, endX + 8f * d, deckY + 16f * d, woodRailPaint);

        // 7 інтерактивних музичних дощечок!
        int planks = 7;
        float span = endX - startX;
        float step = span / planks;
        float plankW = step * 0.78f;

        for (int i = 0; i < planks; i++) {
            float threshold = (i + 0.35f) / planks;
            boolean lit = mergedCelebration || (dragProgress >= threshold);
            float lift = lit ? -4f * d : 0f;

            float left = startX + i * step + (step - plankW) * 0.5f;
            tempRect.set(left, deckY - 16f * d + lift, left + plankW, deckY + 20f * d + lift);

            if (lit) {
                plankActivePaint.setColor(PLANK_RAINBOW[i % PLANK_RAINBOW.length]);
                canvas.drawRoundRect(tempRect, 7f * d, 7f * d, plankActivePaint);
                canvas.drawRoundRect(tempRect, 7f * d, 7f * d, plankStrokePaint);
            } else {
                canvas.drawRoundRect(tempRect, 7f * d, 7f * d, plankIdlePaint);
            }
        }
    }

    private void drawForkedBridge(
            Canvas canvas, float startX, float endX, float startY, float upperY, float lowerY, float d
    ) {
        // Лінії поручнів для верхньої та нижньої гілки мосту
        tempPath.reset();
        tempPath.moveTo(startX, startY);
        tempPath.quadTo((startX + endX) * 0.5f, startY, endX, upperY);
        canvas.drawPath(tempPath, woodRailPaint);

        tempPath.reset();
        tempPath.moveTo(startX, startY);
        tempPath.quadTo((startX + endX) * 0.5f, startY, endX, lowerY);
        canvas.drawPath(tempPath, woodRailPaint);

        // Дощечки верхньої гілки (-1) та нижньої гілки (+1)
        drawCurvedPlanks(canvas, startX, endX, startY, upperY, -1, d);
        drawCurvedPlanks(canvas, startX, endX, startY, lowerY, 1, d);
    }

    private void drawCurvedPlanks(
            Canvas canvas, float startX, float endX, float startY, float targetY, int branchSign, float d
    ) {
        int planks = 6;
        float midX = (startX + endX) * 0.5f;
        for (int i = 0; i < planks; i++) {
            float t = (i + 0.5f) / planks;
            float inv = 1f - t;
            // Квадратична крива Безьє
            float cx = inv * inv * startX + 2f * inv * t * midX + t * t * endX;
            float cy = inv * inv * startY + 2f * inv * t * startY + t * t * targetY;

            boolean branchMatches = mergedCelebration
                    ? (activeBranch == branchSign)
                    : (activeBranch == 0 && i == 0) || (activeBranch == branchSign);
            boolean lit = branchMatches && (mergedCelebration || dragProgress >= t * 0.9f);
            float lift = lit ? -3.5f * d : 0f;

            tempRect.set(cx - 11f * d, cy - 15f * d + lift, cx + 11f * d, cy + 15f * d + lift);
            if (lit) {
                plankActivePaint.setColor(PLANK_RAINBOW[i % PLANK_RAINBOW.length]);
                canvas.drawRoundRect(tempRect, 6f * d, 6f * d, plankActivePaint);
                canvas.drawRoundRect(tempRect, 6f * d, 6f * d, plankStrokePaint);
            } else {
                canvas.drawRoundRect(tempRect, 6f * d, 6f * d, plankIdlePaint);
            }
        }
    }
}
