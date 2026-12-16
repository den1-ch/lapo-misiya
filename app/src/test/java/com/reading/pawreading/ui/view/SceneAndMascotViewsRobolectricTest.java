package com.reading.pawreading.ui.view;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.appcompat.app.AppCompatActivity;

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
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.time.Duration;
import java.util.ArrayList;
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
 * для процедурних сцен та маскота: {@link PuppyMascotView}, {@link BridgeRiverView},
 * {@link TrainLandscapeView}, {@link AdventureValleyMapView} та {@link BalloonSkySceneView}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SceneAndMascotViewsRobolectricTest {

    public static class SceneHostActivity extends AppCompatActivity {
        FrameLayout root;

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            setTheme(R.style.Theme_PawReading);
            super.onCreate(savedInstanceState);
            root = new FrameLayout(this);
            setContentView(root);
        }
    }

    private ShadowLooper mainLooper;
    private ActivityController<SceneHostActivity> controller;
    private SceneHostActivity host;

    @Before
    public void setUp() {
        SoundManager.resetInstanceForTesting();
        ShadowChoreographer.reset();
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16L));
        mainLooper = shadowOf(Looper.getMainLooper());
        controller = Robolectric.buildActivity(SceneHostActivity.class).setup();
        host = controller.get();
        mainLooper.idleFor(Duration.ofMillis(20L));
    }

    @After
    public void tearDown() {
        setAnimatorDurationScale(1.0f);
        if (controller != null && !host.isDestroyed()) {
            controller.pause().stop().destroy();
        }
        ShadowChoreographer.reset();
        SoundManager.resetInstanceForTesting();
    }

    @Test
    public void puppyMascotViewRendersAllFiveStatesBlinkAndAutoReturnsToIdle() {
        assertNotNull(new PuppyMascotView(host, null));
        assertNotNull(new PuppyMascotView(host, null, 0));

        PuppyMascotView mascot = new PuppyMascotView(host);
        host.root.addView(mascot);
        measureLayoutAndDraw(mascot, 2, 2); // guard availW <= 4f

        measureLayoutAndDraw(mascot, 180, 180);
        assertEquals(PuppyMascotView.State.IDLE, mascot.getMascotState());

        mascot.celebrate();
        assertEquals(PuppyMascotView.State.HAPPY, mascot.getMascotState());
        drawToBitmap(mascot, 180, 180);

        mascot.showHintGesture();
        assertEquals(PuppyMascotView.State.HINT, mascot.getMascotState());
        drawToBitmap(mascot, 180, 180);

        mascot.encourage();
        assertEquals(PuppyMascotView.State.ENCOURAGING, mascot.getMascotState());
        drawToBitmap(mascot, 180, 180);

        mascot.listenFor(1200L);
        assertEquals(PuppyMascotView.State.LISTENING, mascot.getMascotState());
        drawToBitmap(mascot, 180, 180);

        // Природне моргання ((t % 3.4f) > 3.24f) + автоповернення в IDLE після durationMs
        mainLooper.idleFor(Duration.ofMillis(3300L));
        drawToBitmap(mascot, 180, 180);
        assertEquals("Після завершення таймера стану Тося повертається в IDLE",
                PuppyMascotView.State.IDLE, mascot.getMascotState());

        mascot.setIdle();
        host.root.removeView(mascot);
    }

    @Test
    public void bridgeRiverViewRendersBothModesHandlesCritterTapsAndCancelsWaterAnimatorOnDetach() {
        assertNotNull(new BridgeRiverView(host, null));
        assertNotNull(new BridgeRiverView(host, null, 0));

        BridgeRiverView river = new BridgeRiverView(host);
        host.root.addView(river);
        mainLooper.idleFor(Duration.ofMillis(48L));

        ValueAnimator waterAnim = ReflectionHelpers.getField(river, "waterAnimator");
        assertNotNull(waterAnim);
        assertTrue("onAttachedToWindow запускає waterAnimator", waterAnim.isRunning());

        // 0x0 guard, далі стандартний і компактний розміри
        measureLayoutAndDraw(river, 0, 0);
        measureLayoutAndDraw(river, 1080, 720);
        assertEquals(-1, river.getActivePlankIndex());
        assertTrue(river.getBridgeRightX() > river.getBridgeLeftX());

        // Прямий місток, прогін дощечок, стрибки жабок, промінь злиття, вихлоп і хвилі
        river.setForkMode(false);
        river.setBridgeState(0.45f, 0, false);
        assertTrue(river.getActivePlankIndex() >= 0);
        river.setBridgeState(0.75f, 0, false);
        river.setFusionBeam(true, 300f, 360f, 760f, 360f, 0.8f);
        river.spawnExhaustPuff(320f, 390f, false);
        river.spawnExhaustPuff(340f, 385f, true);
        river.spawnWaterRipple(500f, 300f, 40f);
        drawToBitmap(river, 1080, 720);

        // Режим розвилки (2 острови) + компактна висота
        measureAndLayout(river, 800, 380);
        river.setForkMode(true);
        assertTrue(river.getLowerIslandCenterY() > river.getUpperIslandCenterY());
        river.setBridgeState(0.65f, -1, false);
        drawToBitmap(river, 800, 380);
        river.setBridgeState(1.0f, 1, true);
        drawToBitmap(river, 800, 380);

        // Інтерактивні кліки по качечках і жабках на річці
        List<Boolean> tappedKinds = new ArrayList<>();
        river.setOnRiverCritterTapListener((x, y, isDuck) -> tappedKinds.add(isDuck));
        tapAt(river, ReflectionHelpers.getField(river, "cachedDuck1X"),
                ReflectionHelpers.getField(river, "cachedDuck1Y"));
        tapAt(river, ReflectionHelpers.getField(river, "cachedDuck2X"),
                ReflectionHelpers.getField(river, "cachedDuck2Y"));
        tapAt(river, ReflectionHelpers.getField(river, "cachedFrog1X"),
                ReflectionHelpers.getField(river, "cachedFrog1Y"));
        tapAt(river, ReflectionHelpers.getField(river, "cachedFrog2X"),
                ReflectionHelpers.getField(river, "cachedFrog2Y"));
        assertEquals(4, tappedKinds.size());
        assertTrue(tappedKinds.contains(Boolean.TRUE));
        assertTrue(tappedKinds.contains(Boolean.FALSE));

        // Прокручуємо фізику стрибків, хвиль і хмаринок
        mainLooper.idleFor(Duration.ofMillis(900L));
        drawToBitmap(river, 800, 380);

        // H3: onWindowVisibilityChanged ставить waterAnimator на паузу у фоні й відновлює при поверненні
        river.onWindowVisibilityChanged(View.GONE);
        assertTrue("При GONE waterAnimator має ставати на паузу", waterAnim.isPaused());
        river.onWindowVisibilityChanged(View.VISIBLE);
        assertFalse("При VISIBLE waterAnimator має відновлюватися", waterAnim.isPaused());
        assertTrue(waterAnim.isRunning());

        // Від'єднання має скасувати та обнулити waterAnimator без витоку
        host.root.removeView(river);
        assertFalse("onDetachedFromWindow має скасовувати waterAnimator", waterAnim.isRunning());
        assertNull(ReflectionHelpers.getField(river, "waterAnimator"));
    }

    @Test
    public void bridgeRiverViewDucksAlwaysStayInsideWaterBoundsAcrossAllPhases() {
        BridgeRiverView river = new BridgeRiverView(host);
        host.root.addView(river);
        ValueAnimator waterAnim = ReflectionHelpers.getField(river, "waterAnimator");
        assertNotNull(waterAnim);
        assertTrue("Спокійний темп річки має мати цикл >= 10s, щоб не відволікати дитину",
                waterAnim.getDuration() >= 10_000L);
        float d = host.getResources().getDisplayMetrics().density;
        int[][] viewports = {{1080, 2400}, {800, 380}};

        for (boolean fork : new boolean[]{false, true}) {
            river.setForkMode(fork);
            for (int[] vp : viewports) {
                int w = vp[0];
                int h = vp[1];
                measureAndLayout(river, w, h);
                float riverLeft = w * 0.24f;
                float riverRight = w * 0.74f;
                float minSafeCenterY = h * 0.28f + 12f * d;
                float maxSafeCenterY = h - 12f * d;

                for (int step = 0; step < 24; step++) {
                    float phase = (float) (step * Math.PI / 12.0);
                    ReflectionHelpers.setField(river, "animPhase", phase);
                    for (float bounce : new float[]{0f, 1f}) {
                        ReflectionHelpers.setField(river, "duck1Bounce", bounce);
                        ReflectionHelpers.setField(river, "duck2Bounce", bounce);
                        drawToBitmap(river, w, h);

                        float d1x = ReflectionHelpers.getField(river, "cachedDuck1X");
                        float d1y = ReflectionHelpers.getField(river, "cachedDuck1Y");
                        float d2x = ReflectionHelpers.getField(river, "cachedDuck2X");
                        float d2y = ReflectionHelpers.getField(river, "cachedDuck2Y");

                        assertTrue("Качечка 1 має лишатися у воді (fork=" + fork + ", phase=" + phase + ", h=" + h + ")",
                                d1y >= minSafeCenterY && d1y <= maxSafeCenterY);
                        assertTrue("Качечка 1 має залишатися між берегами",
                                d1x > riverLeft && d1x < riverRight);
                        assertTrue("Качечка 2 має лишатися у воді (fork=" + fork + ")",
                                d2y >= minSafeCenterY && d2y <= maxSafeCenterY);
                        assertTrue("Качечка 2 має залишатися між берегами",
                                d2x > riverLeft && d2x < riverRight);
                    }
                }
            }
        }
        host.root.removeView(river);
    }

    @Test
    public void trainLandscapeViewDrawsIdleAndDepartureCelebrationParticles() {
        assertNotNull(new TrainLandscapeView(host, null));
        assertNotNull(new TrainLandscapeView(host, null, 0));

        TrainLandscapeView landscape = new TrainLandscapeView(host);
        host.root.addView(landscape);
        measureLayoutAndDraw(landscape, 0, 0);
        measureLayoutAndDraw(landscape, 840, 260);

        landscape.triggerDepartureCelebration(true);
        mainLooper.idleFor(Duration.ofMillis(200L));
        drawToBitmap(landscape, 840, 260);

        landscape.triggerDepartureCelebration(false);
        mainLooper.idleFor(Duration.ofMillis(600L));
        drawToBitmap(landscape, 840, 260);

        host.root.removeView(landscape);
    }

    @Test
    public void adventureValleyMapViewCyclesAndRendersAllThreeTimesOfDay() {
        assertNotNull(new AdventureValleyMapView(host, null));
        assertNotNull(new AdventureValleyMapView(host, null, 0));
        assertNotNull(AdventureValleyMapView.detectSystemTimeOfDay());

        AdventureValleyMapView map = new AdventureValleyMapView(host);
        host.root.addView(map);
        measureLayoutAndDraw(map, 0, 0);

        map.setTimeOfDay(AdventureValleyMapView.TimeOfDay.MORNING);
        assertEquals("🌅 Ранок", map.getTimeBadgeLabel());
        assertFalse(map.isEveningMode());
        measureLayoutAndDraw(map, 720, 1200);

        assertEquals(AdventureValleyMapView.TimeOfDay.DAY, map.cycleTimeOfDay());
        assertEquals("☀️ День", map.getTimeBadgeLabel());
        assertFalse(map.isEveningMode());
        drawToBitmap(map, 720, 1200);

        assertEquals(AdventureValleyMapView.TimeOfDay.EVENING, map.cycleTimeOfDay());
        assertEquals("🌙 Вечір", map.getTimeBadgeLabel());
        assertTrue(map.isEveningMode());
        drawToBitmap(map, 720, 1200);

        assertEquals(AdventureValleyMapView.TimeOfDay.MORNING, map.cycleTimeOfDay());
        assertEquals(AdventureValleyMapView.TimeOfDay.MORNING, map.getTimeOfDay());

        host.root.removeView(map);
    }

    @Test
    public void balloonSkySceneViewDrawsParallaxLayersAndPopEffectsSafely() {
        assertNotNull(new BalloonSkySceneView(host, null));
        assertNotNull(new BalloonSkySceneView(host, null, 0));

        BalloonSkySceneView sky = new BalloonSkySceneView(host);
        host.root.addView(sky);
        measureLayoutAndDraw(sky, 0, 0);
        measureLayoutAndDraw(sky, 720, 1200);

        sky.spawnPopEffect(360f, 520f, 0xFFF43F5E);
        mainLooper.idleFor(Duration.ofMillis(200L));
        drawToBitmap(sky, 720, 1200);

        mainLooper.idleFor(Duration.ofMillis(800L));
        drawToBitmap(sky, 720, 1200);

        host.root.removeView(sky);
    }

    @Test
    public void allFiveAnimatedViewsRespectAreAnimatorsEnabledAndStopLoopingWhenDisabled() {
        AtomicInteger valleyPosts = new AtomicInteger();
        AdventureValleyMapView map = new AdventureValleyMapView(host) {
            @Override
            public void postInvalidateOnAnimation() {
                valleyPosts.incrementAndGet();
                super.postInvalidateOnAnimation();
            }
        };

        AtomicInteger mascotPosts = new AtomicInteger();
        PuppyMascotView mascot = new PuppyMascotView(host) {
            @Override
            public void postInvalidateOnAnimation() {
                mascotPosts.incrementAndGet();
                super.postInvalidateOnAnimation();
            }
        };

        AtomicInteger skyPosts = new AtomicInteger();
        BalloonSkySceneView sky = new BalloonSkySceneView(host) {
            @Override
            public void postInvalidateOnAnimation() {
                skyPosts.incrementAndGet();
                super.postInvalidateOnAnimation();
            }
        };

        AtomicInteger balloonPosts = new AtomicInteger();
        FoilBalloonView balloon = new FoilBalloonView(host) {
            @Override
            public void postInvalidateOnAnimation() {
                balloonPosts.incrementAndGet();
                super.postInvalidateOnAnimation();
            }
        };

        AtomicInteger trainPosts = new AtomicInteger();
        TrainLandscapeView train = new TrainLandscapeView(host) {
            @Override
            public void postInvalidateOnAnimation() {
                trainPosts.incrementAndGet();
                super.postInvalidateOnAnimation();
            }
        };

        View[] views = {map, mascot, sky, balloon, train};
        AtomicInteger[] counters = {valleyPosts, mascotPosts, skyPosts, balloonPosts, trainPosts};
        for (View view : views) {
            host.root.addView(view);
            measureAndLayout(view, 360, 260);
        }

        try {
            // 1. З увімкненими анімаціями (durationScale = 1.0f) усі 5 View рендеряться і планують кадр
            setAnimatorDurationScale(1.0f);
            assertTrue(ValueAnimator.areAnimatorsEnabled());
            for (int i = 0; i < views.length; i++) {
                counters[i].set(0);
                drawToBitmap(views[i], 360, 260);
                assertEquals("При ввімкнених анімаціях View має планувати наступний кадр",
                        1, counters[i].get());
            }

            // 2. При вимкнених анімаціях (Espresso / «Прибрати анімації») рендер без зациклення
            setAnimatorDurationScale(0.0f);
            assertFalse(ValueAnimator.areAnimatorsEnabled());
            for (int i = 0; i < views.length; i++) {
                counters[i].set(0);
                drawToBitmap(views[i], 360, 260);
                assertEquals("При вимкнених анімаціях View не повинен викликати postInvalidateOnAnimation()",
                        0, counters[i].get());
            }

            // L3: при вимкнених анімаціях спавн частинок пропускається, а списки лишаються порожніми
            sky.spawnPopEffect(120f, 120f, 0xFFF43F5E);
            train.triggerDepartureCelebration(true);
            assertTrue(((List<?>) ReflectionHelpers.getField(sky, "puffs")).isEmpty());
            assertTrue(((List<?>) ReflectionHelpers.getField(sky, "fallingRibbons")).isEmpty());
            assertTrue(((List<?>) ReflectionHelpers.getField(train, "steamClouds")).isEmpty());
            assertTrue(((List<?>) ReflectionHelpers.getField(train, "sparks")).isEmpty());

            // L3: при ввімкнених анімаціях розмір списків частинок обмежений верхньою межею
            setAnimatorDurationScale(1.0f);
            for (int i = 0; i < 40; i++) {
                sky.spawnPopEffect(120f, 120f, 0xFFF43F5E);
            }
            for (int i = 0; i < 12; i++) {
                train.triggerDepartureCelebration(i % 2 == 0);
            }
            assertTrue(((List<?>) ReflectionHelpers.getField(sky, "puffs")).size() <= 24);
            assertTrue(((List<?>) ReflectionHelpers.getField(sky, "fallingRibbons")).size() <= 24);
            assertTrue(((List<?>) ReflectionHelpers.getField(train, "steamClouds")).size() <= 36);
            assertTrue(((List<?>) ReflectionHelpers.getField(train, "sparks")).size() <= 48);

            // Якщо анімації вимкнулися після спавну, наступний onDraw очищає накопичені частинки
            setAnimatorDurationScale(0.0f);
            drawToBitmap(sky, 360, 260);
            drawToBitmap(train, 360, 260);
            assertTrue(((List<?>) ReflectionHelpers.getField(sky, "puffs")).isEmpty());
            assertTrue(((List<?>) ReflectionHelpers.getField(sky, "fallingRibbons")).isEmpty());
            assertTrue(((List<?>) ReflectionHelpers.getField(train, "steamClouds")).isEmpty());
            assertTrue(((List<?>) ReflectionHelpers.getField(train, "sparks")).isEmpty());
        } finally {
            setAnimatorDurationScale(1.0f);
            for (View view : views) {
                host.root.removeView(view);
            }
        }
    }

    private static void setAnimatorDurationScale(float scale) {
        ReflectionHelpers.callStaticMethod(
                ValueAnimator.class, "setDurationScale", ClassParameter.from(float.class, scale)
        );
    }

    private static void tapAt(View view, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        try {
            assertTrue(view.onTouchEvent(ev));
        } finally {
            ev.recycle();
        }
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
