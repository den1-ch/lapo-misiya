package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

import com.reading.pawreading.ui.util.JuicyTouchHelper;

/**
 * 60 FPS процедурний живий маскот «Цуценя Тося» (Варіант 1 — IP-Safe):
 * золотисто-карамельне цуценя з м'якими шоколадними вушками та блакитною хустинкою із соняшником.
 * Підтримує 5 живих емоційних станів: IDLE, LISTENING, HAPPY, HINT, ENCOURAGING.
 */
public class PuppyMascotView extends AppCompatImageView {

    public enum State {
        IDLE,
        LISTENING,
        HAPPY,
        HINT,
        ENCOURAGING
    }

    private State currentState = State.IDLE;
    private long stateStartElapsedMs = 0L;
    private long autoReturnIdleAtMs = 0L;
    private final long birthElapsedMs = SystemClock.elapsedRealtime();

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Path path = new Path();

    // Кольори оригінальної Тосі (Варіант 1)
    private static final int COL_COAT_GOLD = 0xFFFBBF24;
    private static final int COL_COAT_WARM = 0xFFF59E0B;
    private static final int COL_CREAM = 0xFFFEF3C7;
    private static final int COL_EAR_COCOA = 0xFF78350F;
    private static final int COL_EAR_INNER = 0xFF92400E;
    private static final int COL_BANDANA_SKY = 0xFF38BDF8;
    private static final int COL_BANDANA_DEEP = 0xFF0284C7;
    private static final int COL_SUNFLOWER = 0xFFFACC15;
    private static final int COL_CHEEK_ROSE = 0xFFFCA5A5;
    private static final int COL_EYE_DARK = 0xFF292524;
    private static final int COL_NOSE_DARK = 0xFF451A03;
    private static final int COL_TONGUE_ROSE = 0xFFFB7185;

    public PuppyMascotView(@NonNull Context context) {
        super(context);
        init();
    }

    public PuppyMascotView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PuppyMascotView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        stateStartElapsedMs = SystemClock.elapsedRealtime();
        JuicyTouchHelper.attach(this);
    }

    public void setMascotState(@NonNull State state, long durationMs) {
        this.currentState = state;
        this.stateStartElapsedMs = SystemClock.elapsedRealtime();
        this.autoReturnIdleAtMs = durationMs > 0 ? (stateStartElapsedMs + durationMs) : 0L;
        postInvalidateOnAnimation();
    }

    public void setIdle() {
        setMascotState(State.IDLE, 0L);
    }

    public void listenFor(long durationMs) {
        setMascotState(State.LISTENING, Math.max(1200L, durationMs));
    }

    public void celebrate() {
        setMascotState(State.HAPPY, 2400L);
    }

    public void showHintGesture() {
        setMascotState(State.HINT, 2800L);
    }

    public void encourage() {
        setMascotState(State.ENCOURAGING, 2200L);
    }

    @NonNull
    public State getMascotState() {
        return currentState;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // Не викликаємо super.onDraw(canvas), щоб малювати 60 FPS живу Тосю замість статичного вектора
        int pl = getPaddingLeft();
        int pt = getPaddingTop();
        int pr = getPaddingRight();
        int pb = getPaddingBottom();
        float availW = getWidth() - pl - pr;
        float availH = getHeight() - pt - pb;
        if (availW <= 4f || availH <= 4f) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (autoReturnIdleAtMs > 0L && now >= autoReturnIdleAtMs) {
            currentState = State.IDLE;
            autoReturnIdleAtMs = 0L;
        }

        float t = (now - birthElapsedMs) / 1000f;
        float stateSec = (now - stateStartElapsedMs) / 1000f;

        float scale = Math.min(availW, availH) / 100f;
        float cx = pl + availW * 0.5f;
        float cy = pt + availH * 0.5f;

        canvas.save();
        canvas.translate(cx - 50f * scale, cy - 50f * scale);
        canvas.scale(scale, scale);

        drawProceduralTosia(canvas, t, stateSec);

        canvas.restore();

        if (isShown() && ValueAnimator.areAnimatorsEnabled()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawProceduralTosia(Canvas canvas, float t, float stateSec) {
        // Динамічні параметри анімації залежно від емоції Тосі
        float breathY = (float) Math.sin(t * 2.8f) * 1.4f;
        float hopY = 0f;
        float headTilt = (float) Math.sin(t * 1.7f) * 2.2f;
        float tailSpeed = 4.5f;
        float tailAmp = 14f;
        float rightEarLift = 0f;

        if (currentState == State.HAPPY) {
            hopY = -Math.abs((float) Math.sin(t * 9.5f)) * 5.5f;
            headTilt = (float) Math.sin(t * 8.0f) * 6.5f;
            tailSpeed = 16.0f;
            tailAmp = 26f;
            rightEarLift = -10f;
        } else if (currentState == State.LISTENING) {
            headTilt = -11f + (float) Math.sin(t * 3.2f) * 2.0f;
            tailSpeed = 3.2f;
            tailAmp = 9f;
            rightEarLift = -16f;
        } else if (currentState == State.HINT) {
            headTilt = 7.5f + (float) Math.sin(t * 3.0f) * 1.8f;
            tailSpeed = 6.5f;
            tailAmp = 16f;
        } else if (currentState == State.ENCOURAGING) {
            hopY = (float) Math.sin(stateSec * 6.5f) * 1.8f;
            headTilt = -5f + (float) Math.sin(t * 2.5f) * 3.0f;
            tailSpeed = 5.5f;
            tailAmp = 14f;
        }

        float bodyOffsetY = breathY + hopY;

        // 1. М'яка тінь під лапками
        fillPaint.setColor(0x220F172A);
        oval.set(24f, 89f, 76f, 96f);
        canvas.drawOval(oval, fillPaint);

        // 2. Пухнастий хвостик позаду тіла (махає із кремовим кінчиком)
        float tailAngle = (float) Math.sin(t * tailSpeed) * tailAmp;
        canvas.save();
        canvas.translate(70f, 75f + bodyOffsetY);
        canvas.rotate(tailAngle);
        path.reset();
        path.moveTo(0f, 2f);
        path.quadTo(15f, -8f, 19f, -20f);
        path.quadTo(11f, -23f, 4f, -11f);
        path.close();
        fillPaint.setColor(COL_COAT_WARM);
        canvas.drawPath(path, fillPaint);
        fillPaint.setColor(COL_CREAM);
        canvas.drawCircle(16.5f, -18.5f, 4.2f, fillPaint);
        canvas.restore();

        // 3. Пухкенький тулуб і кремовий животик
        canvas.save();
        canvas.translate(0f, bodyOffsetY);

        fillPaint.setColor(COL_COAT_WARM);
        oval.set(27f, 56f, 73f, 92f);
        canvas.drawOval(oval, fillPaint);

        fillPaint.setColor(COL_CREAM);
        oval.set(36f, 63f, 64f, 90f);
        canvas.drawOval(oval, fillPaint);

        // 4. Небесно-блакитна хустинка із золотим соняшником
        path.reset();
        path.moveTo(30f, 57f);
        path.quadTo(50f, 64f, 70f, 57f);
        path.lineTo(50f, 75f);
        path.close();
        fillPaint.setColor(COL_BANDANA_SKY);
        canvas.drawPath(path, fillPaint);

        strokePaint.setColor(COL_BANDANA_DEEP);
        strokePaint.setStrokeWidth(2.4f);
        canvas.drawLine(31f, 57.5f, 69f, 57.5f, strokePaint);

        // Соняшник на хустинці
        fillPaint.setColor(COL_SUNFLOWER);
        for (int p = 0; p < 6; p++) {
            double a = p * (Math.PI / 3.0) + t * 0.4;
            float px = 50f + (float) Math.cos(a) * 3.1f;
            float py = 65.5f + (float) Math.sin(a) * 3.1f;
            canvas.drawCircle(px, py, 1.9f, fillPaint);
        }
        fillPaint.setColor(COL_EAR_COCOA);
        canvas.drawCircle(50f, 65.5f, 2.0f, fillPaint);

        // Нижні лапки (якщо не підняті)
        if (currentState == State.HAPPY) {
            // Обидві передні лапки радісно підняті вгору!
            drawRaisedPaw(canvas, 24f, 55f, -28f);
            drawRaisedPaw(canvas, 76f, 55f, 28f);
        } else if (currentState == State.LISTENING) {
            // Ліва лапка внизу, права біля вушка («Слухай уважно!»)
            drawRestingPaw(canvas, 37f, 88f);
        } else if (currentState == State.HINT) {
            // Ліва лапка внизу, права вказує вбік на підказку!
            drawRestingPaw(canvas, 37f, 88f);
            drawPointingPaw(canvas, 74f, 67f, t);
        } else {
            drawRestingPaw(canvas, 37f, 88f);
            drawRestingPaw(canvas, 63f, 88f);
        }
        canvas.restore();

        // 5. Голівка Тосі з незалежним нахилом та живими вушками
        canvas.save();
        canvas.translate(50f, 38f + bodyOffsetY);
        canvas.rotate(headTilt);

        // Ліве м'яке шоколадне вушко (маятникове погойдування)
        float leftEarSwing = 14f + (float) Math.sin(t * 3.1f) * 4.5f;
        canvas.save();
        canvas.translate(-22f, -10f);
        canvas.rotate(leftEarSwing);
        fillPaint.setColor(COL_EAR_COCOA);
        oval.set(-10f, -4f, 8f, 31f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setColor(COL_EAR_INNER);
        oval.set(-6.5f, 2f, 4.5f, 25f);
        canvas.drawOval(oval, fillPaint);
        canvas.restore();

        // Праве м'яке шоколадне вушко (відкривається під час слухання!)
        float rightEarSwing = -14f - (float) Math.sin(t * 3.1f + 0.8f) * 4.5f + rightEarLift;
        canvas.save();
        canvas.translate(22f, -10f);
        canvas.rotate(rightEarSwing);
        fillPaint.setColor(COL_EAR_COCOA);
        oval.set(-8f, -4f, 10f, 31f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setColor(COL_EAR_INNER);
        oval.set(-4.5f, 2f, 6.5f, 25f);
        canvas.drawOval(oval, fillPaint);
        canvas.restore();

        // Основа круглої карамельної щічки-голови + чубчик
        fillPaint.setColor(COL_COAT_GOLD);
        oval.set(-25f, -23f, 25f, 22f);
        canvas.drawOval(oval, fillPaint);

        // Пухнастий чубчик зверху
        path.reset();
        path.moveTo(-6f, -21f);
        path.quadTo(-2f, -29f, 2f, -23f);
        path.quadTo(7f, -28f, 8f, -20f);
        path.close();
        fillPaint.setColor(COL_COAT_GOLD);
        canvas.drawPath(path, fillPaint);

        // Світлі кремові брівки-плямки та мордочка
        fillPaint.setColor(COL_CREAM);
        canvas.drawCircle(-10f, -10f, 4.2f, fillPaint);
        canvas.drawCircle(10f, -10f, 4.2f, fillPaint);
        oval.set(-15f, -1f, 15f, 20f);
        canvas.drawOval(oval, fillPaint);

        // Рум'яні рожеві щічки
        fillPaint.setColor(COL_CHEEK_ROSE);
        fillPaint.setAlpha(155);
        oval.set(-21f, 4f, -11f, 11f);
        canvas.drawOval(oval, fillPaint);
        oval.set(11f, 4f, 21f, 11f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setAlpha(255);

        // Оченята (живе моргання кожні ~3.4с, мруження в HAPPY або підморгування в HINT)
        boolean naturalBlink = ((t % 3.4f) > 3.24f);
        if (currentState == State.HAPPY) {
            drawHappySquintEye(canvas, -10f, -4f);
            drawHappySquintEye(canvas, 10f, -4f);
        } else if (currentState == State.HINT) {
            drawOpenEye(canvas, -10f, -4f, naturalBlink);
            drawWinkEye(canvas, 10f, -4f);
        } else {
            drawOpenEye(canvas, -10f, -4f, naturalBlink);
            drawOpenEye(canvas, 10f, -4f, naturalBlink);
        }

        // Шоколадний носик із бліком
        fillPaint.setColor(COL_NOSE_DARK);
        oval.set(-5.2f, 2.5f, 5.2f, 9.5f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setColor(Color.WHITE);
        fillPaint.setAlpha(180);
        oval.set(-3.2f, 3.6f, 0.5f, 5.6f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setAlpha(255);

        // Усмішка та рожевий язичок
        strokePaint.setColor(COL_NOSE_DARK);
        strokePaint.setStrokeWidth(2.2f);
        if (currentState == State.HAPPY) {
            fillPaint.setColor(COL_TONGUE_ROSE);
            oval.set(-4.5f, 10.5f, 4.5f, 18.5f);
            canvas.drawOval(oval, fillPaint);
        }
        path.reset();
        path.moveTo(-7.5f, 11f);
        path.quadTo(-3.5f, 15.5f, 0f, 11f);
        path.quadTo(3.5f, 15.5f, 7.5f, 11f);
        canvas.drawPath(path, strokePaint);

        // Якщо Тося слухає — права лапка піднята прямо до вушка + звукові хвильки!
        if (currentState == State.LISTENING) {
            drawRaisedPaw(canvas, 23f, 8f, -18f);
            drawListeningSoundWaves(canvas, t);
        }

        canvas.restore();

        // 6. Атмосферні мікро-ефекти навколо Тосі (зірочки в HAPPY, сердечко в ENCOURAGING)
        if (currentState == State.HAPPY) {
            drawFloatingStar(canvas, 14f, 20f + (float) Math.sin(t * 7f) * 3f, 5.5f, COL_SUNFLOWER);
            drawFloatingStar(canvas, 86f, 18f + (float) Math.cos(t * 7f) * 3f, 5.0f, COL_BANDANA_SKY);
        } else if (currentState == State.ENCOURAGING) {
            float heartFloat = (float) Math.sin(t * 4.5f) * 2.5f;
            drawFloatingHeart(canvas, 82f, 20f + heartFloat, 6.2f);
        } else if (currentState == State.HINT) {
            drawFloatingStar(canvas, 88f, 44f + (float) Math.sin(t * 6f) * 2.5f, 5.2f, COL_SUNFLOWER);
        }
    }

    private void drawOpenEye(Canvas canvas, float cx, float cy, boolean blinking) {
        if (blinking) {
            strokePaint.setColor(COL_EYE_DARK);
            strokePaint.setStrokeWidth(2.4f);
            canvas.drawLine(cx - 4.5f, cy, cx + 4.5f, cy, strokePaint);
            return;
        }
        fillPaint.setColor(COL_EYE_DARK);
        canvas.drawCircle(cx, cy, 4.8f, fillPaint);
        fillPaint.setColor(Color.WHITE);
        canvas.drawCircle(cx - 1.5f, cy - 1.6f, 1.8f, fillPaint);
        canvas.drawCircle(cx + 1.6f, cy + 1.5f, 0.9f, fillPaint);
    }

    private void drawHappySquintEye(Canvas canvas, float cx, float cy) {
        strokePaint.setColor(COL_EYE_DARK);
        strokePaint.setStrokeWidth(2.6f);
        path.reset();
        path.moveTo(cx - 4.8f, cy + 1.5f);
        path.quadTo(cx, cy - 4.2f, cx + 4.8f, cy + 1.5f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawWinkEye(Canvas canvas, float cx, float cy) {
        strokePaint.setColor(COL_EYE_DARK);
        strokePaint.setStrokeWidth(2.6f);
        path.reset();
        path.moveTo(cx - 4.8f, cy - 1.0f);
        path.quadTo(cx, cy + 2.6f, cx + 4.8f, cy - 0.5f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawRestingPaw(Canvas canvas, float cx, float cy) {
        fillPaint.setColor(COL_COAT_GOLD);
        oval.set(cx - 7.5f, cy - 5.5f, cx + 7.5f, cy + 5.5f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setColor(COL_CREAM);
        oval.set(cx - 5.5f, cy - 2.5f, cx + 5.5f, cy + 5.2f);
        canvas.drawOval(oval, fillPaint);
    }

    private void drawRaisedPaw(Canvas canvas, float cx, float cy, float deg) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(deg);
        fillPaint.setColor(COL_COAT_GOLD);
        oval.set(-5.5f, -9f, 5.5f, 7f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setColor(COL_CREAM);
        canvas.drawCircle(0f, -6f, 4.2f, fillPaint);
        canvas.restore();
    }

    private void drawPointingPaw(Canvas canvas, float cx, float cy, float t) {
        float nudgeX = (float) Math.sin(t * 7.0f) * 3.2f;
        canvas.save();
        canvas.translate(cx + nudgeX, cy);
        fillPaint.setColor(COL_COAT_GOLD);
        oval.set(-7f, -5f, 9f, 5f);
        canvas.drawOval(oval, fillPaint);
        fillPaint.setColor(COL_CREAM);
        canvas.drawCircle(6.5f, 0f, 3.8f, fillPaint);
        canvas.restore();
    }

    private void drawListeningSoundWaves(Canvas canvas, float t) {
        strokePaint.setColor(COL_BANDANA_DEEP);
        strokePaint.setStrokeWidth(2.2f);
        float pulse = (t * 2.4f) % 1.0f;

        int a1 = (int) ((1f - pulse) * 230f);
        strokePaint.setAlpha(Math.max(40, a1));
        oval.set(27f, -15f, 39f, 3f);
        canvas.drawArc(oval, -45f, 90f, false, strokePaint);

        float pulse2 = ((t * 2.4f) + 0.5f) % 1.0f;
        int a2 = (int) ((1f - pulse2) * 210f);
        strokePaint.setAlpha(Math.max(30, a2));
        oval.set(31f, -20f, 46f, 8f);
        canvas.drawArc(oval, -45f, 90f, false, strokePaint);
        strokePaint.setAlpha(255);
    }

    private void drawFloatingStar(Canvas canvas, float cx, float cy, float r, int color) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2.0 + i * (Math.PI / 5.0);
            float rad = (i % 2 == 0) ? r : r * 0.45f;
            float sx = cx + (float) Math.cos(a) * rad;
            float sy = cy + (float) Math.sin(a) * rad;
            if (i == 0) path.moveTo(sx, sy);
            else path.lineTo(sx, sy);
        }
        path.close();
        fillPaint.setColor(color);
        canvas.drawPath(path, fillPaint);
    }

    private void drawFloatingHeart(Canvas canvas, float cx, float cy, float size) {
        path.reset();
        path.moveTo(cx, cy + size * 0.65f);
        path.cubicTo(cx - size * 1.2f, cy - size * 0.2f,
                cx - size * 0.6f, cy - size * 1.1f,
                cx, cy - size * 0.35f);
        path.cubicTo(cx + size * 0.6f, cy - size * 1.1f,
                cx + size * 1.2f, cy - size * 0.2f,
                cx, cy + size * 0.65f);
        path.close();
        fillPaint.setColor(COL_TONGUE_ROSE);
        canvas.drawPath(path, fillPaint);
    }
}
