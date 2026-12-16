package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric-тести Рівня 3 ({@code com.reading.pawreading.ui.view}) із нативною графікою Skia
 * для оверлеїв та ігрових віджетів: {@link SyllableArcsView}, {@link BubblePartyOverlayView},
 * {@link FoilBalloonView}, {@link ConfettiView} та {@link JuicyParticleOverlayView}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GameOverlayViewsRobolectricTest {

    public static class ViewHostActivity extends AppCompatActivity {
        FrameLayout root;

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            setTheme(R.style.Theme_PawReading);
            super.onCreate(savedInstanceState);
            root = new FrameLayout(this);
            setContentView(root);
        }
    }

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<ViewHostActivity> controller;
    private ViewHostActivity host;

    @Before
    public void setUp() {
        SoundManager.resetInstanceForTesting();
        ShadowChoreographer.reset();
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16L));
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
        controller = Robolectric.buildActivity(ViewHostActivity.class).setup();
        host = controller.get();
        mainLooper.idleFor(Duration.ofMillis(20L));
    }

    @After
    public void tearDown() {
        if (controller != null && !host.isDestroyed()) {
            controller.pause().stop().destroy();
        }
        ShadowChoreographer.reset();
        SoundManager.resetInstanceForTesting();
    }

    @Test
    public void syllableArcsViewDrawsEmptyProgressHighlightedAndCelebratedStatesSafely() {
        assertNotNull(new SyllableArcsView(host, null));
        assertNotNull(new SyllableArcsView(host, null, 0));

        SyllableArcsView arcs = new SyllableArcsView(host);
        host.root.addView(arcs);
        measureLayoutAndDraw(arcs, 0, 0);
        measureLayoutAndDraw(arcs, 480, 64);

        LinearLayout slots = new LinearLayout(host);
        slots.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            TextView tv = new TextView(host);
            tv.setText(String.valueOf("МАМА".charAt(i)));
            slots.addView(tv, new LinearLayout.LayoutParams(90, 90));
        }
        host.root.addView(slots);
        measureAndLayout(slots, 480, 96);

        boolean[] filled = new boolean[]{true, true, false, false};
        arcs.bindWord("МАМА", slots, filled);
        measureLayoutAndDraw(arcs, 480, 64);

        arcs.highlightLetterIndex(0);
        drawToBitmap(arcs, 480, 64);

        filled[2] = true;
        filled[3] = true;
        arcs.updateProgress(filled);
        drawToBitmap(arcs, 480, 64);

        arcs.celebrateAllArcs();
        drawToBitmap(arcs, 480, 64);

        host.root.removeView(arcs);
        host.root.removeView(slots);
    }

    @Test
    public void bubblePartyOverlayHandlesTouchPopsCallbackAndCancelsAnimatorOnDetach() {
        assertNotNull(new BubblePartyOverlayView(host, null));
        assertNotNull(new BubblePartyOverlayView(host, null, 0));

        BubblePartyOverlayView overlay = new BubblePartyOverlayView(host);
        overlay.setVisibility(View.GONE);
        host.root.addView(overlay);
        measureAndLayout(overlay, 720, 1280);

        // Невидимий оверлей не перехоплює дотики
        MotionEvent ignoredTouch = MotionEvent.obtain(10L, 10L, MotionEvent.ACTION_DOWN, 100f, 100f, 0);
        try {
            assertFalse(overlay.onTouchEvent(ignoredTouch));
        } finally {
            ignoredTouch.recycle();
        }

        SoundManager sm = SoundManager.getInstance(appContext);
        AtomicInteger finishedCount = new AtomicInteger();
        overlay.startBubbleParty(sm, finishedCount::incrementAndGet);
        mainLooper.idleFor(Duration.ofMillis(48L));

        assertEquals(View.VISIBLE, overlay.getVisibility());
        assertTrue(overlay.isClickable());
        ValueAnimator anim1 = ReflectionHelpers.getField(overlay, "animator");
        assertNotNull(anim1);
        assertTrue("Аніматор свята має бути активним", anim1.isRunning());
        drawToBitmap(overlay, 720, 1280);

        // Тапаємо точно по першій бульбашці, щоб покрити гілку лопання та рендеру кільця
        List<?> bubbles = ReflectionHelpers.getField(overlay, "bubbles");
        assertFalse(bubbles.isEmpty());
        Object firstBubble = bubbles.get(0);
        float bx = ReflectionHelpers.getField(firstBubble, "x");
        float by = ReflectionHelpers.getField(firstBubble, "y");
        long now = SystemClock.uptimeMillis();
        MotionEvent popEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, bx, by, 0);
        try {
            assertTrue(overlay.onTouchEvent(popEvent));
        } finally {
            popEvent.recycle();
        }
        assertTrue((boolean) ReflectionHelpers.getField(firstBubble, "popped"));
        mainLooper.idleFor(Duration.ofMillis(48L));
        drawToBitmap(overlay, 720, 1280);

        // stopParty() приховує оверлей, зупиняє аніматор і викликає callback рівно 1 раз
        overlay.stopParty();
        assertEquals(View.GONE, overlay.getVisibility());
        assertFalse(overlay.isClickable());
        assertFalse(anim1.isRunning());
        assertEquals(1, finishedCount.get());

        // Повторний запуск і від'єднання від вікна -> аніматор скасовується без витоку
        overlay.startBubbleParty(sm);
        mainLooper.idleFor(Duration.ofMillis(48L));
        ValueAnimator anim2 = ReflectionHelpers.getField(overlay, "animator");
        assertNotNull(anim2);
        assertTrue(anim2.isRunning());

        host.root.removeView(overlay);
        assertFalse("onDetachedFromWindow має скасовувати ValueAnimator", anim2.isRunning());
    }

    @Test
    public void foilBalloonViewRendersAllFiveShapesAndHandlesZeroSizeAndNullShape() {
        assertNotNull(new FoilBalloonView(host, null));
        assertNotNull(new FoilBalloonView(host, null, 0));

        FoilBalloonView balloon = new FoilBalloonView(host);
        host.root.addView(balloon);
        measureLayoutAndDraw(balloon, 0, 0);
        measureLayoutAndDraw(balloon, 4, 4);

        for (FoilBalloonView.Shape shape : FoilBalloonView.Shape.values()) {
            balloon.configure(shape, 0xFFFF99AC, 0xFFF43F5E, 0xFFBE123C);
            assertEquals(0xFFF43F5E, balloon.getPrimaryColor());
            measureLayoutAndDraw(balloon, 240, 320);
        }

        // Повторний рендер із кешованим градієнтом + fallback при null Shape
        balloon.configure(null, 0xFF93C5FD, 0xFF3B82F6, 0xFF1D4ED8);
        assertEquals(0xFF3B82F6, balloon.getPrimaryColor());
        drawToBitmap(balloon, 240, 320);
        drawToBitmap(balloon, 240, 320);

        host.root.removeView(balloon);
    }

    @Test
    public void confettiAndJuicyParticleViewsRenderAllThemesAutoHideAndCancelOnDetach() {
        assertNotNull(new ConfettiView(host, null));
        assertNotNull(new ConfettiView(host, null, 0));
        assertNotNull(new JuicyParticleOverlayView(host));
        assertNotNull(new JuicyParticleOverlayView(host, null));
        assertNotNull(new JuicyParticleOverlayView(host, null, 0));

        JuicyParticleOverlayView confetti = new JuicyParticleOverlayView(host);
        confetti.setVisibility(View.GONE);
        host.root.addView(confetti);
        measureAndLayout(confetti, 600, 800);

        // Тестуємо всі 4 теми частинок (широкий і точковий вибух) + рендер активних кадрів
        confetti.burst();
        mainLooper.idleFor(Duration.ofMillis(80L));
        assertEquals(View.VISIBLE, confetti.getVisibility());
        drawToBitmap(confetti, 600, 800);

        for (ConfettiView.Theme theme : ConfettiView.Theme.values()) {
            confetti.burstAt(300f, 360f, theme);
            mainLooper.idleFor(Duration.ofMillis(120L));
            assertEquals(View.VISIBLE, confetti.getVisibility());
            drawToBitmap(confetti, 600, 800);
        }

        // Дочікуємося завершення тривалості DANDELION_PUFFS (2600 мс) -> автоприховування GONE
        confetti.burstTheme(ConfettiView.Theme.DANDELION_PUFFS);
        mainLooper.idleFor(Duration.ofMillis(32L));
        mainLooper.idleFor(Duration.ofMillis(1800L));
        drawToBitmap(confetti, 600, 800);
        mainLooper.idleFor(Duration.ofMillis(1000L));
        assertEquals("Після завершення анімації ConfettiView має сховатися",
                View.GONE, confetti.getVisibility());

        // Запускаємо новий вибух і від'єднуємо від вікна -> перевірка відсутності витоку аніматора
        confetti.burstTheme(ConfettiView.Theme.RAINBOW_STARS);
        mainLooper.idleFor(Duration.ofMillis(80L));
        ValueAnimator runningAnim = ReflectionHelpers.getField(confetti, "animator");
        assertNotNull(runningAnim);
        assertTrue(runningAnim.isRunning());

        host.root.removeView(confetti);
        assertFalse("onDetachedFromWindow має скасовувати ConfettiView.animator", runningAnim.isRunning());
    }

    @Test
    public void m5ConfettiViewBurstCombinedEmitsBothThemesSimultaneously() {
        ConfettiView confetti = new ConfettiView(host);
        confetti.setVisibility(View.GONE);
        host.root.addView(confetti);
        measureAndLayout(confetti, 600, 800);

        confetti.burstCombined(ConfettiView.Theme.WATER_SPLASH, ConfettiView.Theme.RAINBOW_STARS);
        mainLooper.idleFor(Duration.ofMillis(48L));
        assertEquals(View.VISIBLE, confetti.getVisibility());

        List<?> particles = ReflectionHelpers.getField(confetti, "particles");
        boolean hasWater = false;
        boolean hasStars = false;
        for (Object p : particles) {
            ConfettiView.Theme t = ReflectionHelpers.getField(p, "theme");
            if (t == ConfettiView.Theme.WATER_SPLASH) hasWater = true;
            if (t == ConfettiView.Theme.RAINBOW_STARS) hasStars = true;
        }
        assertTrue("burstCombined має містити частинки основної теми", hasWater);
        assertTrue("burstCombined має містити частинки додаткової теми", hasStars);
        drawToBitmap(confetti, 600, 800);

        // Ідентичні або null-теми безпечно делегують у burstTheme
        confetti.burstCombined(ConfettiView.Theme.DANDELION_PUFFS, ConfettiView.Theme.DANDELION_PUFFS);
        mainLooper.idleFor(Duration.ofMillis(48L));
        confetti.burstCombined(null, ConfettiView.Theme.RAINBOW_STARS);
        mainLooper.idleFor(Duration.ofMillis(48L));
        confetti.burstCombined(null, null);
        mainLooper.idleFor(Duration.ofMillis(48L));
        host.root.removeView(confetti);
    }

    @Test
    public void bubblePartyAndConfettiCancelPendingPostOnDetachAndPauseOnWindowVisibilityChange() {
        SoundManager sm = SoundManager.getInstance(appContext);

        // H2: BubblePartyOverlayView скасовує pendingStartRunnable і обнуляє finishCallback при detach
        BubblePartyOverlayView overlay = new BubblePartyOverlayView(host);
        overlay.setVisibility(View.GONE);
        host.root.addView(overlay);
        measureAndLayout(overlay, 720, 1280);

        AtomicInteger detachedCb = new AtomicInteger();
        overlay.startBubbleParty(sm, detachedCb::incrementAndGet);
        host.root.removeView(overlay);
        mainLooper.idleFor(Duration.ofMillis(64L));
        assertEquals(View.GONE, overlay.getVisibility());
        assertEquals("finishCallback не має викликатися після detach", 0, detachedCb.get());
        assertNull(ReflectionHelpers.getField(overlay, "finishCallback"));
        assertNull(ReflectionHelpers.getField(overlay, "animator"));

        // H2: stopParty() знімає pendingStartRunnable ще до виконання post()
        host.root.addView(overlay);
        measureAndLayout(overlay, 720, 1280);
        AtomicInteger stoppedEarlyCb = new AtomicInteger();
        overlay.startBubbleParty(sm, stoppedEarlyCb::incrementAndGet);
        overlay.stopParty();
        mainLooper.idleFor(Duration.ofMillis(64L));
        assertEquals(View.GONE, overlay.getVisibility());
        assertEquals(1, stoppedEarlyCb.get());
        assertNull(ReflectionHelpers.getField(overlay, "animator"));

        // H2: onWindowVisibilityChanged ставить на паузу та відновлює ValueAnimator без втрати свята
        overlay.startBubbleParty(sm);
        mainLooper.idleFor(Duration.ofMillis(48L));
        ValueAnimator partyAnim = ReflectionHelpers.getField(overlay, "animator");
        assertNotNull(partyAnim);
        assertTrue(partyAnim.isRunning());
        assertFalse(partyAnim.isPaused());

        overlay.onWindowVisibilityChanged(View.GONE);
        assertTrue("При згортанні вікна BubbleParty аніматор має ставати на паузу", partyAnim.isPaused());
        overlay.onWindowVisibilityChanged(View.VISIBLE);
        assertFalse("При поверненні вікна BubbleParty аніматор має відновлюватися", partyAnim.isPaused());
        assertTrue(partyAnim.isRunning());
        host.root.removeView(overlay);

        // H2: ConfettiView скасовує pendingBurstRunnable при detach і ставить на паузу при GONE
        ConfettiView confetti = new ConfettiView(host);
        confetti.setVisibility(View.GONE);
        host.root.addView(confetti);
        measureAndLayout(confetti, 600, 800);

        confetti.burstTheme(ConfettiView.Theme.CONFETTI);
        host.root.removeView(confetti);
        mainLooper.idleFor(Duration.ofMillis(64L));
        assertEquals(View.GONE, confetti.getVisibility());
        assertNull(ReflectionHelpers.getField(confetti, "animator"));

        host.root.addView(confetti);
        measureAndLayout(confetti, 600, 800);
        confetti.burstTheme(ConfettiView.Theme.RAINBOW_STARS);
        mainLooper.idleFor(Duration.ofMillis(48L));
        ValueAnimator confettiAnim = ReflectionHelpers.getField(confetti, "animator");
        assertNotNull(confettiAnim);
        assertTrue(confettiAnim.isRunning());

        confetti.onWindowVisibilityChanged(View.GONE);
        assertTrue("При згортанні вікна ConfettiView аніматор має ставати на паузу", confettiAnim.isPaused());
        confetti.onWindowVisibilityChanged(View.VISIBLE);
        assertFalse("При поверненні вікна ConfettiView аніматор має відновлюватися", confettiAnim.isPaused());
        host.root.removeView(confetti);
    }

    private static void measureAndLayout(View view, int w, int h) {
        int ws = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY);
        int hs = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY);
        view.measure(ws, hs);
        view.layout(0, 0, w, h);
    }

    private static void measureLayoutAndDraw(View view, int w, int h) {
        measureAndLayout(view, w, h);
        drawToBitmap(view, Math.max(1, w), Math.max(1, h));
    }

    private static void drawToBitmap(View view, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bmp);
            view.draw(canvas);
        } finally {
            bmp.recycle();
        }
    }
}
