package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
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
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Казкова жива сцена для Першої гри «Місток складів» (v3.0):
 * - Інтерактивна річка з лататтям, зеленими жабками, що стрибають у воду з бризками, та жовтими качечками
 * - Дерев'яний місток із пружним прогином кожної дощечки під колесами пікапа Тосі
 * - Хмаринки диму з вихлопної труби у формі музичних ноток і сердечок
 * - Світловий промінь злиття звуків «Acoustic Fusion Beam» між приголосною машинки та голосною острова
 */
public class BridgeRiverView extends View {

    public interface OnRiverCritterTapListener {
        void onCritterTapped(float x, float y, boolean isDuck);
    }

    private static final int[] PLANK_RAINBOW = {
            0xFFFBBF24, // Sunny Gold
            0xFFFB923C, // Warm Orange
            0xFFF472B6, // Candy Pink
            0xFFA78BFA, // Soft Purple
            0xFF38BDF8, // Sky Blue
            0xFF34D399, // Emerald Mint
            0xFFFACC15  // Bright Yellow
    };

    private static class ExhaustPuff {
        float x, y;
        float vx, vy;
        float size;
        float alpha;
        boolean isHeart;
    }

    private static class WaterRipple {
        float x, y;
        float radius;
        float maxRadius;
        float alpha;
    }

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
    private final Paint critterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF tempRect = new RectF();
    private final Path tempPath = new Path();

    private final List<ExhaustPuff> exhaustPuffs = new ArrayList<>();
    private final List<WaterRipple> ripples = new ArrayList<>();

    private ValueAnimator waterAnimator;
    private float animPhase = 0f;
    private long lastFrameMs = 0L;

    private boolean forkMode = false;
    private float dragProgress = 0f; // 0..1
    private int activeBranch = 0;    // 0 = straight/both, -1 = upper, +1 = lower
    private boolean mergedCelebration = false;

    // Координати для променя злиття Acoustic Fusion Beam
    private boolean fusionBeamVisible = false;
    private float beamStartX = 0f, beamStartY = 0f;
    private float beamEndX = 0f, beamEndY = 0f;
    private float beamIntensity = 0f;

    // Стан анімації жабок та качечок
    private float frog1JumpProgress = -1f;
    private float frog2JumpProgress = -1f;
    private float duck1Bounce = 0f;
    private float duck2Bounce = 0f;
    private float cachedFrog1X, cachedFrog1Y;
    private float cachedFrog2X, cachedFrog2Y;
    private float cachedDuck1X, cachedDuck1Y;
    private float cachedDuck2X, cachedDuck2Y;

    private OnRiverCritterTapListener critterTapListener;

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

        beamPaint.setStyle(Paint.Style.STROKE);
        beamPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setOnRiverCritterTapListener(OnRiverCritterTapListener listener) {
        this.critterTapListener = listener;
    }

    public void setForkMode(boolean fork) {
        this.forkMode = fork;
        invalidate();
    }

    public void setBridgeState(float progress, int branch, boolean merged) {
        float prev = this.dragProgress;
        this.dragProgress = Math.max(0f, Math.min(1f, progress));
        this.activeBranch = branch;
        this.mergedCelebration = merged;

        // Коли пікап проїжджає місток — жабки радісно підстрибують на лататті!
        if (prev < 0.26f && this.dragProgress >= 0.26f && frog1JumpProgress < 0f) {
            triggerFrogJump(true);
        }
        if (prev < 0.66f && this.dragProgress >= 0.66f && frog2JumpProgress < 0f) {
            triggerFrogJump(false);
        }
        invalidate();
    }

    public void setFusionBeam(boolean visible, float startX, float startY, float endX, float endY, float intensity) {
        this.fusionBeamVisible = visible;
        this.beamStartX = startX;
        this.beamStartY = startY;
        this.beamEndX = endX;
        this.beamEndY = endY;
        this.beamIntensity = Math.max(0f, Math.min(1f, intensity));
        invalidate();
    }

    public void spawnExhaustPuff(float x, float y, boolean isHeart) {
        if (exhaustPuffs.size() > 26) {
            exhaustPuffs.remove(0);
        }
        float d = getResources().getDisplayMetrics().density;
        ExhaustPuff p = new ExhaustPuff();
        p.x = x;
        p.y = y;
        p.vx = (-26f - (float) Math.random() * 24f) * d;
        p.vy = (-34f - (float) Math.random() * 26f) * d;
        p.size = (8.5f + (float) Math.random() * 4.5f) * d;
        p.alpha = 0.92f;
        p.isHeart = isHeart;
        exhaustPuffs.add(p);
    }

    public void triggerFrogJump(boolean firstFrog) {
        float d = getResources().getDisplayMetrics().density;
        if (firstFrog) {
            frog1JumpProgress = 0f;
            spawnWaterRipple(cachedFrog1X, cachedFrog1Y, 34f * d);
        } else {
            frog2JumpProgress = 0f;
            spawnWaterRipple(cachedFrog2X, cachedFrog2Y, 34f * d);
        }
    }

    public void spawnWaterRipple(float x, float y, float maxRadius) {
        if (x <= 0f && y <= 0f) return;
        if (ripples.size() > 14) {
            ripples.remove(0);
        }
        WaterRipple r = new WaterRipple();
        r.x = x;
        r.y = y;
        r.radius = maxRadius * 0.18f;
        r.maxRadius = maxRadius;
        r.alpha = 0.85f;
        ripples.add(r);
    }

    public int getActivePlankIndex() {
        if (dragProgress <= 0.04f) return -1;
        int planks = forkMode ? 6 : 7;
        return Math.min(planks - 1, (int) (dragProgress * planks));
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            float tx = event.getX();
            float ty = event.getY();
            float hitR = 42f * getResources().getDisplayMetrics().density;

            if (dist(tx, ty, cachedDuck1X, cachedDuck1Y) < hitR) {
                duck1Bounce = 1f;
                spawnWaterRipple(cachedDuck1X, cachedDuck1Y + hitR * 0.2f, hitR * 0.9f);
                if (critterTapListener != null) critterTapListener.onCritterTapped(tx, ty, true);
                return true;
            }
            if (dist(tx, ty, cachedDuck2X, cachedDuck2Y) < hitR) {
                duck2Bounce = 1f;
                spawnWaterRipple(cachedDuck2X, cachedDuck2Y + hitR * 0.2f, hitR * 0.9f);
                if (critterTapListener != null) critterTapListener.onCritterTapped(tx, ty, true);
                return true;
            }
            if (dist(tx, ty, cachedFrog1X, cachedFrog1Y) < hitR) {
                triggerFrogJump(true);
                if (critterTapListener != null) critterTapListener.onCritterTapped(tx, ty, false);
                return true;
            }
            if (dist(tx, ty, cachedFrog2X, cachedFrog2Y) < hitR) {
                triggerFrogJump(false);
                if (critterTapListener != null) critterTapListener.onCritterTapped(tx, ty, false);
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    private float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private boolean isCompactHeight(int h) {
        return h > 0 && h < 500f * getResources().getDisplayMetrics().density;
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
        return isCompactHeight(h) ? h * 0.36f : h * 0.42f;
    }

    public float getLowerIslandCenterY() {
        int h = getHeight() > 0 ? getHeight() : 1600;
        return isCompactHeight(h) ? h * 0.74f : h * 0.71f;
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
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (waterAnimator == null) return;
        if (visibility == VISIBLE && waterAnimator.isPaused()) {
            lastFrameMs = SystemClock.elapsedRealtime();
            waterAnimator.resume();
        } else if (visibility != VISIBLE && waterAnimator.isRunning() && !waterAnimator.isPaused()) {
            waterAnimator.pause();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (waterAnimator != null) { waterAnimator.cancel(); waterAnimator = null; }
        super.onDetachedFromWindow();
    }

    private void startWaterAnimation() {
        if (waterAnimator != null) {
            waterAnimator.cancel();
        }
        lastFrameMs = SystemClock.elapsedRealtime();
        waterAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
        waterAnimator.setDuration(14000L);
        waterAnimator.setRepeatCount(ValueAnimator.INFINITE);
        waterAnimator.setInterpolator(new LinearInterpolator());
        waterAnimator.addUpdateListener(a -> {
            long now = SystemClock.elapsedRealtime();
            float dt = Math.min(0.05f, (now - lastFrameMs) / 1000f);
            lastFrameMs = now;
            animPhase = (float) a.getAnimatedValue();
            stepParticlesAndFauna(dt);
            invalidate();
        });
        waterAnimator.start();
        if (getWindowVisibility() != VISIBLE) waterAnimator.pause();
    }

    private void stepParticlesAndFauna(float dt) {
        float d = getResources().getDisplayMetrics().density;

        if (frog1JumpProgress >= 0f) {
            frog1JumpProgress += dt * 1.9f;
            if (frog1JumpProgress >= 1f) {
                frog1JumpProgress = -1f;
                spawnWaterRipple(cachedFrog1X, cachedFrog1Y, 26f * d);
            }
        }
        if (frog2JumpProgress >= 0f) {
            frog2JumpProgress += dt * 1.9f;
            if (frog2JumpProgress >= 1f) {
                frog2JumpProgress = -1f;
                spawnWaterRipple(cachedFrog2X, cachedFrog2Y, 26f * d);
            }
        }

        if (duck1Bounce > 0f) {
            duck1Bounce = Math.max(0f, duck1Bounce - dt * 2.4f);
        }
        if (duck2Bounce > 0f) {
            duck2Bounce = Math.max(0f, duck2Bounce - dt * 2.4f);
        }

        Iterator<WaterRipple> rit = ripples.iterator();
        while (rit.hasNext()) {
            WaterRipple r = rit.next();
            r.radius += 42f * d * dt;
            r.alpha -= 1.15f * dt;
            if (r.alpha <= 0f || r.radius >= r.maxRadius) {
                rit.remove();
            }
        }

        Iterator<ExhaustPuff> pit = exhaustPuffs.iterator();
        while (pit.hasNext()) {
            ExhaustPuff p = pit.next();
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.size += 5f * d * dt;
            p.alpha -= 1.05f * dt;
            if (p.alpha <= 0f) {
                pit.remove();
            }
        }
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
        float pulse = 1f + 0.03f * (float) Math.sin(animPhase);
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
        float riverSpan = riverRight - riverLeft;
        tempRect.set(riverLeft, h * 0.28f, riverRight, h);
        canvas.drawRect(tempRect, riverPaint);
        canvas.drawLine(riverLeft + 3f * d, h * 0.28f, riverLeft + 3f * d, h, foamPaint);
        canvas.drawLine(riverRight - 3f * d, h * 0.28f, riverRight - 3f * d, h, foamPaint);

        // Хвильки та водяні кола-бризки на воді
        drawRiverWaves(canvas, riverLeft, riverRight, h, d);
        drawWaterRipples(canvas, d);

        // Латаття з квіточками та зеленими жабками!
        float sway = (float) Math.sin(animPhase) * 2.5f * d;
        cachedFrog1X = riverLeft + riverSpan * 0.27f + sway;
        cachedFrog1Y = h * 0.36f;
        drawLilyPadWithFrog(canvas, cachedFrog1X, cachedFrog1Y, d, frog1JumpProgress);

        cachedFrog2X = riverLeft + riverSpan * 0.70f - sway;
        cachedFrog2Y = h * 0.85f;
        drawLilyPadWithFrog(canvas, cachedFrog2X, cachedFrog2Y, d, frog2JumpProgress);

        // Спокійні жовті качечки з V-подібним слідом на воді (завжди всередині водної поверхні річки)
        float minDuckY = h * 0.28f + 18f * d;
        float maxDuckY = Math.max(minDuckY, h - 18f * d);
        cachedDuck1X = riverLeft + riverSpan * (0.54f + 0.09f * (float) Math.sin(animPhase));
        cachedDuck1Y = Math.min(maxDuckY, Math.max(minDuckY, h * (0.35f + 0.012f * (float) Math.cos(animPhase)) - duck1Bounce * 8f * d));
        drawDuckling(canvas, cachedDuck1X, cachedDuck1Y, d, Math.cos(animPhase) >= 0, duck1Bounce);

        cachedDuck2X = riverLeft + riverSpan * (0.44f + 0.10f * (float) Math.cos(animPhase));
        cachedDuck2Y = Math.min(maxDuckY, Math.max(minDuckY, h * (0.77f + 0.015f * (float) Math.sin(animPhase)) - duck2Bounce * 8f * d));
        drawDuckling(canvas, cachedDuck2X, cachedDuck2Y, d, -Math.sin(animPhase) >= 0, duck2Bounce);

        // 4. Лівий берег старту (піщана облямівка + зелений пагорб)
        float startY = getStartShoreCenterY();
        float shoreTopHalf = Math.min(118f * d, h * 0.25f);
        tempRect.set(-w * 0.22f, startY - shoreTopHalf, w * 0.29f, h + 40f * d);
        canvas.drawRoundRect(tempRect, 68f * d, 68f * d, sandPaint);
        tempRect.inset(8f * d, 8f * d);
        canvas.drawRoundRect(tempRect, 62f * d, 62f * d, grassPaint);

        // 5. Правий острів (або 2 острови у режимі розвилки!) + пружний місток
        if (!forkMode) {
            float islandY = getSingleIslandCenterY();
            float singleTop = Math.min(112f * d, h * 0.26f);
            float singleBot = Math.min(132f * d, h * 0.30f);
            drawIsland(canvas, w * 0.69f, islandY - singleTop, w * 1.18f, islandY + singleBot, d, true);
            drawStraightBridge(canvas, getBridgeLeftX(), getBridgeRightX(), startY + 26f * d, d);
        } else {
            float upY = getUpperIslandCenterY();
            float lowY = getLowerIslandCenterY();
            float forkHalf = Math.min(78f * d, (lowY - upY) * 0.44f);
            drawIsland(canvas, w * 0.69f, upY - forkHalf, w * 1.18f, upY + forkHalf, d, true);
            drawIsland(canvas, w * 0.69f, lowY - forkHalf, w * 1.18f, lowY + forkHalf, d, false);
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

        // 6. Райдужний промінь «Acoustic Fusion Beam» (злиття приголосної та голосної!)
        if (fusionBeamVisible && beamIntensity > 0.02f) {
            drawAcousticFusionBeam(canvas, d);
        }

        // 7. Музичні нотки та сердечки з вихлопної труби пікапа
        drawExhaustPuffs(canvas, d);
    }

    private void drawWaterRipples(Canvas canvas, float d) {
        wavePaint.setStrokeWidth(2.4f * d);
        for (WaterRipple r : ripples) {
            wavePaint.setColor(Color.WHITE);
            wavePaint.setAlpha((int) (Math.max(0f, r.alpha) * 210f));
            canvas.drawCircle(r.x, r.y, r.radius, wavePaint);
        }
        wavePaint.setColor(0xAAFFFFFF);
        wavePaint.setStrokeWidth(3.2f * d);
    }

    private void drawLilyPadWithFrog(Canvas canvas, float cx, float cy, float d, float jumpProgress) {
        // Зелений листок латаття з вирізом та рожевим лотосом
        tempRect.set(cx - 18f * d, cy - 13f * d, cx + 18f * d, cy + 13f * d);
        canvas.drawArc(tempRect, 25f, 325f, true, lilyPaint);
        canvas.drawCircle(cx - 10f * d, cy - 4f * d, 5.2f * d, lotusPaint);

        // Кумедна зелена жабка на лататті (підстрибує параболою!)
        float jumpArcY = 0f;
        float stretchY = 1f;
        if (jumpProgress >= 0f && jumpProgress <= 1f) {
            jumpArcY = -4f * jumpProgress * (1f - jumpProgress) * 34f * d;
            stretchY = 1.18f;
        } else {
            // Спокійне повільне дихання горлечка жабки
            stretchY = 1f + 0.025f * (float) Math.sin(animPhase * 2f);
        }

        canvas.save();
        canvas.translate(cx + 3f * d, cy - 3f * d + jumpArcY);
        canvas.scale(1f, stretchY);

        critterPaint.setStyle(Paint.Style.FILL);
        critterPaint.setColor(0xFF16A34A);
        tempRect.set(-8.5f * d, -6.5f * d, 8.5f * d, 5.5f * d);
        canvas.drawOval(tempRect, critterPaint);

        // Світлий животик
        critterPaint.setColor(0xFFBBF7D0);
        tempRect.set(-5.5f * d, -2f * d, 5.5f * d, 4.8f * d);
        canvas.drawOval(tempRect, critterPaint);

        // Оченята на маківці
        critterPaint.setColor(0xFF16A34A);
        canvas.drawCircle(-4.5f * d, -7f * d, 3.4f * d, critterPaint);
        canvas.drawCircle(4.5f * d, -7f * d, 3.4f * d, critterPaint);
        critterPaint.setColor(Color.WHITE);
        canvas.drawCircle(-4.5f * d, -7.2f * d, 2.1f * d, critterPaint);
        canvas.drawCircle(4.5f * d, -7.2f * d, 2.1f * d, critterPaint);
        critterPaint.setColor(0xFF1E293B);
        canvas.drawCircle(-4.5f * d, -7.2f * d, 1.1f * d, critterPaint);
        canvas.drawCircle(4.5f * d, -7.2f * d, 1.1f * d, critterPaint);

        canvas.restore();
    }

    private void drawDuckling(Canvas canvas, float cx, float cy, float d, boolean facingRight, float bounce) {
        float dir = facingRight ? 1f : -1f;

        // V-подібний водяний слід позаду качечки
        wavePaint.setStrokeWidth(2.0f * d);
        canvas.drawLine(cx - dir * 8f * d, cy + 4f * d, cx - dir * 20f * d, cy + 1f * d, wavePaint);
        canvas.drawLine(cx - dir * 8f * d, cy + 4f * d, cx - dir * 19f * d, cy + 9f * d, wavePaint);
        wavePaint.setStrokeWidth(3.2f * d);

        canvas.save();
        canvas.translate(cx, cy);
        if (!facingRight) {
            canvas.scale(-1f, 1f);
        }
        if (bounce > 0f) {
            canvas.rotate((float) Math.sin(bounce * 18f) * 14f);
        }

        // Пухкеньке жовте тільце та голівка качечки
        critterPaint.setStyle(Paint.Style.FILL);
        critterPaint.setColor(0xFFFACC15);
        tempRect.set(-11f * d, -3f * d, 9f * d, 8f * d);
        canvas.drawOval(tempRect, critterPaint);
        canvas.drawCircle(6f * d, -5.5f * d, 6.2f * d, critterPaint);

        // Крильце
        critterPaint.setColor(0xFFEAB308);
        tempRect.set(-6f * d, -1f * d, 4f * d, 5f * d);
        canvas.drawOval(tempRect, critterPaint);

        // Помаранчевий дзьобик та очко
        critterPaint.setColor(0xFFF97316);
        tempRect.set(10.5f * d, -6.8f * d, 16.5f * d, -3.2f * d);
        canvas.drawOval(tempRect, critterPaint);

        critterPaint.setColor(0xFF1E293B);
        canvas.drawCircle(7.8f * d, -6.8f * d, 1.4f * d, critterPaint);

        canvas.restore();
    }

    private void drawAcousticFusionBeam(Canvas canvas, float d) {
        float midX = (beamStartX + beamEndX) * 0.5f;
        float arcWave = (float) Math.sin(animPhase * 4f) * 10f * d;
        float midY = (beamStartY + beamEndY) * 0.5f - 14f * d + arcWave;

        int[] rainbowBands = {0x9938BDF8, 0xBBFACC15, 0xCCF43F5E};
        float[] widths = {18f * d, 11f * d, 5.5f * d};

        for (int i = 0; i < rainbowBands.length; i++) {
            tempPath.reset();
            tempPath.moveTo(beamStartX, beamStartY);
            tempPath.quadTo(midX, midY + (i - 1) * 3.5f * d, beamEndX, beamEndY);
            beamPaint.setColor(rainbowBands[i]);
            beamPaint.setAlpha((int) (beamIntensity * 220f));
            beamPaint.setStrokeWidth(widths[i] * (0.65f + 0.35f * beamIntensity));
            canvas.drawPath(tempPath, beamPaint);
        }

        // Світлові магнітні іскорки, що біжать променем від приголосної до голосної!
        critterPaint.setStyle(Paint.Style.FILL);
        for (int s = 0; s < 4; s++) {
            float u = ((animPhase * 1.4f / (float) (Math.PI * 2.0)) + s * 0.25f) % 1.0f;
            float inv = 1f - u;
            float sx = inv * inv * beamStartX + 2f * inv * u * midX + u * u * beamEndX;
            float sy = inv * inv * beamStartY + 2f * inv * u * midY + u * u * beamEndY;
            critterPaint.setColor(s % 2 == 0 ? 0xFFFFFBEB : 0xFFFDE047);
            critterPaint.setAlpha((int) (beamIntensity * 255f));
            canvas.drawCircle(sx, sy, (3.5f + beamIntensity * 2.5f) * d, critterPaint);
        }
        critterPaint.setAlpha(255);
    }

    private void drawExhaustPuffs(Canvas canvas, float d) {
        for (ExhaustPuff p : exhaustPuffs) {
            int alphaInt = Math.min(255, Math.max(0, (int) (p.alpha * 255f)));
            if (p.isHeart) {
                critterPaint.setStyle(Paint.Style.FILL);
                critterPaint.setColor(0xFFFB7185);
                critterPaint.setAlpha(alphaInt);
                float r = p.size * 0.55f;
                tempPath.reset();
                tempPath.moveTo(p.x, p.y + r);
                tempPath.cubicTo(p.x - r * 1.6f, p.y - r * 0.2f, p.x - r * 0.8f, p.y - r * 1.5f, p.x, p.y - r * 0.5f);
                tempPath.cubicTo(p.x + r * 0.8f, p.y - r * 1.5f, p.x + r * 1.6f, p.y - r * 0.2f, p.x, p.y + r);
                tempPath.close();
                canvas.drawPath(tempPath, critterPaint);
            } else {
                // Хмаринка-нотка ♪
                critterPaint.setStyle(Paint.Style.FILL);
                critterPaint.setColor(0xEEFFFFFF);
                critterPaint.setAlpha((int) (alphaInt * 0.7f));
                canvas.drawCircle(p.x, p.y, p.size * 0.75f, critterPaint);

                critterPaint.setColor(0xFF0284C7);
                critterPaint.setAlpha(alphaInt);
                canvas.drawCircle(p.x - 1.5f * d, p.y + 2f * d, 3.0f * d, critterPaint);
                beamPaint.setColor(0xFF0284C7);
                beamPaint.setAlpha(alphaInt);
                beamPaint.setStrokeWidth(2.0f * d);
                canvas.drawLine(p.x + 1.2f * d, p.y + 2f * d, p.x + 1.2f * d, p.y - 5.5f * d, beamPaint);
                canvas.drawLine(p.x + 1.2f * d, p.y - 5.5f * d, p.x + 5.2f * d, p.y - 3.5f * d, beamPaint);
            }
        }
        critterPaint.setAlpha(255);
        beamPaint.setAlpha(255);
    }

    private void drawRiverWaves(Canvas canvas, float left, float right, int h, float d) {
        float width = right - left;
        float top = h * 0.28f + 14f * d;
        float spanY = Math.max(120f * d, h - top);
        float drift = (animPhase / (float) (Math.PI * 2.0)) * (spanY / 6f);
        for (int row = 0; row < 6; row++) {
            float baseY = top + ((row * (spanY / 6f) + drift) % spanY);
            float cx = left + width * ((row % 2 == 0) ? 0.36f : 0.64f);
            tempPath.reset();
            tempPath.moveTo(cx - 22f * d, baseY);
            tempPath.quadTo(cx - 11f * d, baseY - 6f * d, cx, baseY);
            tempPath.quadTo(cx + 11f * d, baseY + 6f * d, cx + 22f * d, baseY);
            canvas.drawPath(tempPath, wavePaint);
        }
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
        float p1 = startX + (endX - startX) * 0.30f;
        float p2 = startX + (endX - startX) * 0.70f;
        canvas.drawRoundRect(p1 - 6f * d, deckY, p1 + 6f * d, deckY + 46f * d, 4f * d, 4f * d, woodPilingPaint);
        canvas.drawRoundRect(p2 - 6f * d, deckY, p2 + 6f * d, deckY + 46f * d, 4f * d, 4f * d, woodPilingPaint);

        canvas.drawLine(startX - 8f * d, deckY - 12f * d, endX + 8f * d, deckY - 12f * d, woodRailPaint);
        canvas.drawLine(startX - 8f * d, deckY + 16f * d, endX + 8f * d, deckY + 16f * d, woodRailPaint);

        int planks = 7;
        float span = endX - startX;
        float step = span / planks;
        float plankW = step * 0.78f;
        int currentUnderWheels = getActivePlankIndex();

        for (int i = 0; i < planks; i++) {
            float threshold = (i + 0.35f) / planks;
            boolean lit = mergedCelebration || (dragProgress >= threshold);
            // Тактильний прогин дощечки під колесами (+6.5dp вниз), а пройдених — легкий підйом!
            float verticalOffset = 0f;
            if (!mergedCelebration && i == currentUnderWheels) {
                verticalOffset = 6.5f * d;
            } else if (lit) {
                verticalOffset = -3.5f * d;
            }

            float left = startX + i * step + (step - plankW) * 0.5f;
            tempRect.set(
                    left,
                    deckY - 16f * d + verticalOffset,
                    left + plankW,
                    deckY + 20f * d + verticalOffset
            );

            if (lit || i == currentUnderWheels) {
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
        tempPath.reset();
        tempPath.moveTo(startX, startY);
        tempPath.quadTo((startX + endX) * 0.5f, startY, endX, upperY);
        canvas.drawPath(tempPath, woodRailPaint);

        tempPath.reset();
        tempPath.moveTo(startX, startY);
        tempPath.quadTo((startX + endX) * 0.5f, startY, endX, lowerY);
        canvas.drawPath(tempPath, woodRailPaint);

        drawCurvedPlanks(canvas, startX, endX, startY, upperY, -1, d);
        drawCurvedPlanks(canvas, startX, endX, startY, lowerY, 1, d);
    }

    private void drawCurvedPlanks(
            Canvas canvas, float startX, float endX, float startY, float targetY, int branchSign, float d
    ) {
        int planks = 6;
        float midX = (startX + endX) * 0.5f;
        int currentUnderWheels = getActivePlankIndex();

        for (int i = 0; i < planks; i++) {
            float t = (i + 0.5f) / planks;
            float inv = 1f - t;
            float cx = inv * inv * startX + 2f * inv * t * midX + t * t * endX;
            float cy = inv * inv * startY + 2f * inv * t * startY + t * t * targetY;

            boolean branchMatches = mergedCelebration
                    ? (activeBranch == branchSign)
                    : (activeBranch == 0 && i == 0) || (activeBranch == branchSign);
            boolean lit = branchMatches && (mergedCelebration || dragProgress >= t * 0.9f);
            float verticalOffset = 0f;
            if (!mergedCelebration && branchMatches && i == currentUnderWheels) {
                verticalOffset = 5.5f * d;
            } else if (lit) {
                verticalOffset = -3.2f * d;
            }

            tempRect.set(cx - 11f * d, cy - 15f * d + verticalOffset, cx + 11f * d, cy + 15f * d + verticalOffset);
            if (lit || (branchMatches && i == currentUnderWheels)) {
                plankActivePaint.setColor(PLANK_RAINBOW[i % PLANK_RAINBOW.length]);
                canvas.drawRoundRect(tempRect, 6f * d, 6f * d, plankActivePaint);
                canvas.drawRoundRect(tempRect, 6f * d, 6f * d, plankStrokePaint);
            } else {
                canvas.drawRoundRect(tempRect, 6f * d, 6f * d, plankIdlePaint);
            }
        }
    }
}
