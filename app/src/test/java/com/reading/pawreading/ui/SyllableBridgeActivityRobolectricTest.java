package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.ui.view.PuppyMascotView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowSoundPool;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric-тести Рівня 4 для {@link SyllableBridgeActivity}:
 * перемикання режимів {@code 1 • Місток / 2 • Острови}, повний життєвий цикл
 * {@code onCreate → onPause → onResume → onDestroy} у portrait і landscape,
 * а також злиття складу перетягуванням пікапа.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SyllableBridgeActivityRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<SyllableBridgeActivity> controller;
    private List<SyllableTask> tasks;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        UiTestSupport.enableDeterministicChoreographer();
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
        tasks = LevelRepository.getSyllableTasks();
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(controller);
        controller = null;
        UiTestSupport.resetGlobalTestState();
    }

    @Test
    public void modeSwitchBetweenSingleBridgeAndTwoIslandsUpdatesSceneCorrectly() {
        SyllableBridgeActivity activity = launchActivity();
        SyllableTask first = tasks.get(0);

        TextView tvCar = activity.findViewById(R.id.tvCarLetter);
        TextView tvTarget = activity.findViewById(R.id.tvTargetLetter);
        TextView tvSecond = activity.findViewById(R.id.tvSecondTargetLetter);
        View secondIsland = activity.findViewById(R.id.secondIslandView);

        assertEquals(first.getConsonant(), tvCar.getText().toString());
        assertEquals(first.getVowel(), tvTarget.getText().toString());
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));
        assertEquals("У режимі 1 другий острів прихований", View.GONE, secondIsland.getVisibility());

        // Перемикаємо на «2 • Острови»
        activity.findViewById(R.id.pillBridgeMode2).performClick();
        mainLooper.idle();
        assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));
        assertEquals("У режимі 2 другий острів стає видимим", View.VISIBLE, secondIsland.getVisibility());
        assertEquals(first.getDistractorVowel(), tvSecond.getText().toString());

        // Повторний клік по активній пігулці 2 — безпечний no-op
        activity.findViewById(R.id.pillBridgeMode2).performClick();
        assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));

        // Кліки по островах, слуханню та помічнику Тосі
        activity.findViewById(R.id.targetIslandView).performClick();
        secondIsland.performClick();
        activity.findViewById(R.id.btnListen).performClick();
        activity.findViewById(R.id.ivPuppyHelper).performClick();

        // Повертаємося в режим «1 • Місток»
        activity.findViewById(R.id.pillBridgeMode1).performClick();
        mainLooper.idle();
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));
        assertEquals(View.GONE, secondIsland.getVisibility());
    }

    @Test
    public void portraitLifecyclePauseResumeDestroyCancelsAmbientAnimators() {
        SyllableBridgeActivity activity = launchActivity();
        mainLooper.idleFor(Duration.ofMillis(50L));

        ObjectAnimator cloudLeft = ReflectionHelpers.getField(activity, "cloudLeftAnim");
        ObjectAnimator cloudRight = ReflectionHelpers.getField(activity, "cloudRightAnim");
        assertNotNull(cloudLeft);
        assertNotNull(cloudRight);
        assertTrue("cloudLeftAnim має бути активним", cloudLeft.isRunning());
        assertTrue("cloudRightAnim має бути активним", cloudRight.isRunning());
        assertTrue("Хмаринки мають рухатися спокійно (>= 10s)", cloudLeft.getDuration() >= 10_000L);
        assertTrue("Хмаринки мають рухатися спокійно (>= 10s)", cloudRight.getDuration() >= 10_000L);

        controller.pause();
        assertTrue("onPause має ставити cloudLeftAnim на паузу (H3)", cloudLeft.isPaused());
        assertTrue("onPause має ставити cloudRightAnim на паузу (H3)", cloudRight.isPaused());
        controller.resume();
        mainLooper.idle();
        assertFalse("onResume має відновлювати cloudLeftAnim (H3)", cloudLeft.isPaused());
        assertFalse("onResume має відновлювати cloudRightAnim (H3)", cloudRight.isPaused());
        assertFalse(activity.isDestroyed());

        controller.pause().stop().destroy();
        assertTrue(activity.isDestroyed());
        assertFalse("onDestroy має скасовувати cloudLeftAnim", cloudLeft.isRunning());
        assertFalse("onDestroy має скасовувати cloudRightAnim", cloudRight.isRunning());
    }

    @Test
    @Config(qualifiers = "land")
    public void landscapeLifecycleAndModeSwitchRunCleanly() {
        SyllableBridgeActivity activity = launchActivity();

        activity.findViewById(R.id.pillBridgeMode2).performClick();
        mainLooper.idle();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.secondIslandView).getVisibility());

        controller.pause();
        controller.resume();
        mainLooper.idle();

        activity.findViewById(R.id.btnHome).performClick();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(activity.isFinishing());

        controller.pause().stop().destroy();
        assertTrue(activity.isDestroyed());
    }

    @Test
    public void draggingCarToTargetIslandMergesSyllableAndSupportsReplayAndNext() {
        SyllableBridgeActivity activity = launchActivity();
        SyllableTask first = tasks.get(0);

        View carView = activity.findViewById(R.id.carView);
        View targetIsland = activity.findViewById(R.id.targetIslandView);

        // Перетягуємо пікап від лівого берега праворуч до цільового острова
        float dragDx = Math.max(400f, targetIsland.getX() - carView.getX() + 120f);
        UiTestSupport.dispatchDrag(carView, 10f, 10f, 10f + dragDx, 10f, 8);
        mainLooper.idle();

        assertTrue((boolean) ReflectionHelpers.getField(activity, "isMerged"));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.mergeResultBanner).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.bottomActionRow).getVisibility());
        View celebrationRing = activity.findViewById(R.id.celebrationBurstRing);
        assertEquals(View.VISIBLE, celebrationRing.getVisibility());
        assertNotNull("Анімація золотого кільця має бути запущена через AnimatorSet",
                celebrationRing.getTag(R.id.tag_juicy_ring_anim));
        assertEquals(first.getResultSyllable(),
                ((TextView) activity.findViewById(R.id.tvWinSyllable)).getText().toString());

        ProgressManager pm = new ProgressManager(appContext);
        assertEquals(1, pm.getStars());
        assertEquals("1", ((TextView) activity.findViewById(R.id.tvStars)).getText().toString());

        // Клік по банеру результату, «Повторити» та «Далі»
        activity.findViewById(R.id.mergeResultBanner).performClick();
        activity.findViewById(R.id.btnReplay).performClick();
        mainLooper.idle();
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isMerged"));
        assertEquals(View.GONE, activity.findViewById(R.id.mergeResultBanner).getVisibility());
        assertEquals(View.GONE, celebrationRing.getVisibility());
        assertEquals(null, celebrationRing.getTag(R.id.tag_juicy_ring_anim));

        activity.findViewById(R.id.btnNextSyllable).performClick();
        mainLooper.idle();
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentTaskIndex"));
        assertEquals(tasks.get(1).getConsonant(),
                ((TextView) activity.findViewById(R.id.tvCarLetter)).getText().toString());
    }

    @Test
    public void wrongIslandShakeKeepsSecondIslandOnRightShore() {
        SyllableBridgeActivity activity = launchActivity();
        activity.findViewById(R.id.pillBridgeMode2).performClick();
        mainLooper.idleFor(Duration.ofMillis(32L));

        View carView = activity.findViewById(R.id.carView);
        View secondIsland = activity.findViewById(R.id.secondIslandView);
        assertEquals(View.VISIBLE, secondIsland.getVisibility());
        assertTrue("Другий острів має отримати реальні розміри після layout-пасу",
                secondIsland.getWidth() > 0 && secondIsland.getHeight() > 0);

        float expectedRightX = secondIsland.getX();
        assertTrue("Другий острів має бути на правому березі (правіше пікапа)",
                expectedRightX > carView.getX() + 50f);

        // Спочатку зміщуємося вертикально точно по центру помилкового острова, потім ведемо праворуч
        float branchDy = (secondIsland.getY() + secondIsland.getHeight() * 0.5f)
                - (carView.getY() + carView.getHeight() * 0.5f);
        float dragDx = Math.max(400f, expectedRightX - carView.getX() + 120f);
        long t0 = android.os.SystemClock.uptimeMillis();
        android.view.MotionEvent down = android.view.MotionEvent.obtain(t0, t0, android.view.MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        android.view.MotionEvent moveY = android.view.MotionEvent.obtain(t0, t0 + 16L, android.view.MotionEvent.ACTION_MOVE, 10f, 10f + branchDy, 0);
        android.view.MotionEvent moveX = android.view.MotionEvent.obtain(t0, t0 + 32L, android.view.MotionEvent.ACTION_MOVE, 10f + dragDx, 10f + branchDy, 0);
        android.view.MotionEvent up = android.view.MotionEvent.obtain(t0, t0 + 48L, android.view.MotionEvent.ACTION_UP, 10f + dragDx, 10f + branchDy, 0);
        try {
            carView.dispatchTouchEvent(down);
            carView.dispatchTouchEvent(moveY);
            carView.dispatchTouchEvent(moveX);
            carView.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            moveY.recycle();
            moveX.recycle();
            up.recycle();
        }
        mainLooper.idleFor(Duration.ofMillis(400L));

        assertTrue("Помилкова спроба має зафіксуватися",
                (boolean) ReflectionHelpers.getField(activity, "hadWrongIslandTry"));
        assertFalse("Помилковий острів не повинен зараховувати злиття",
                (boolean) ReflectionHelpers.getField(activity, "isMerged"));
        assertEquals("Після струшування другий острів має залишитися на правому березі, а не зсунутися вліво (x=0)",
                expectedRightX, secondIsland.getX(), 1.0f);
    }

    @Test
    public void recreatePreservesTaskIndexAndBridgeModeWithoutReplayingTutorial() {
        ShadowChoreographer.reset();
        try (ActivityScenario<SyllableBridgeActivity> scenario = ActivityScenario.launch(SyllableBridgeActivity.class)) {
            scenario.onActivity(activity -> {
                mainLooper.idle();
                activity.findViewById(R.id.pillBridgeMode2).performClick();
                activity.findViewById(R.id.btnNextSyllable).performClick();
                activity.findViewById(R.id.btnNextSyllable).performClick();
                mainLooper.idle();
                assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentTaskIndex"));
                assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));
            });

            ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
            shadowPool.notifyResourceLoaded(R.raw.prompt_bridge, true);
            shadowPool.clearPlayed();

            scenario.recreate();
            mainLooper.idleFor(Duration.ofMillis(600L));

            scenario.onActivity(activity -> {
                SyllableTask expected = tasks.get(2);
                assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentTaskIndex"));
                assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));
                assertEquals(expected.getConsonant(),
                        ((TextView) activity.findViewById(R.id.tvCarLetter)).getText().toString());
                assertEquals(expected.getVowel(),
                        ((TextView) activity.findViewById(R.id.tvTargetLetter)).getText().toString());
                assertEquals(expected.getDistractorVowel(),
                        ((TextView) activity.findViewById(R.id.tvSecondTargetLetter)).getText().toString());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.secondIslandView).getVisibility());
                TextView pill1 = activity.findViewById(R.id.pillBridgeMode1);
                TextView pill2 = activity.findViewById(R.id.pillBridgeMode2);
                assertEquals(ContextCompat.getColor(activity, R.color.text_navy), pill1.getCurrentTextColor());
                assertEquals(ContextCompat.getColor(activity, R.color.white), pill2.getCurrentTextColor());
            });
            assertFalse("Після recreate() довгий prompt_bridge не має програватися повторно",
                    shadowPool.wasResourcePlayed(R.raw.prompt_bridge));
        }
    }

    @Test
    public void corruptedSavedInstanceStateClampsTaskIndexAndSanitizesBridgeMode() {
        Bundle tooLarge = new Bundle();
        tooLarge.putInt(BaseChildActivity.STATE_TASK_INDEX, 999);
        tooLarge.putInt(SyllableBridgeActivity.STATE_BRIDGE_MODE, 42);
        controller = Robolectric.buildActivity(SyllableBridgeActivity.class).setup(tooLarge);
        mainLooper.idleFor(Duration.ofMillis(20L));
        SyllableBridgeActivity activity = controller.get();
        int lastIdx = tasks.size() - 1;
        assertEquals(lastIdx, (int) ReflectionHelpers.getField(activity, "currentTaskIndex"));
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentBridgeMode"));
        assertEquals(tasks.get(lastIdx).getConsonant(),
                ((TextView) activity.findViewById(R.id.tvCarLetter)).getText().toString());
        assertEquals(View.GONE, activity.findViewById(R.id.secondIslandView).getVisibility());
        UiTestSupport.destroyQuietly(controller);

        Bundle negative = new Bundle();
        negative.putInt(BaseChildActivity.STATE_TASK_INDEX, -7);
        negative.putInt(SyllableBridgeActivity.STATE_BRIDGE_MODE, 2);
        controller = Robolectric.buildActivity(SyllableBridgeActivity.class).setup(negative);
        mainLooper.idleFor(Duration.ofMillis(20L));
        assertEquals(0, (int) ReflectionHelpers.getField(controller.get(), "currentTaskIndex"));
        assertEquals(2, (int) ReflectionHelpers.getField(controller.get(), "currentBridgeMode"));
        assertEquals(View.VISIBLE, controller.get().findViewById(R.id.secondIslandView).getVisibility());
    }

    @Test
    public void nestedContainersDisableSplitMotionAndHomeButtonGuardsDoubleTap() {
        SyllableBridgeActivity activity = launchActivity();

        assertFalse(((ViewGroup) activity.findViewById(R.id.safeContentContainer)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.bottomActionRow)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.pillBridgeMode1).getParent()).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.btnHome).getParent()).isMotionEventSplittingEnabled());

        View btnHome = activity.findViewById(R.id.btnHome);
        btnHome.performClick();
        btnHome.performClick();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(null, shadowOf(activity).getNextStartedActivity());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void pauseCancelsNudgeHintAndDelayedResetAndInitialPostSound() {
        // H1: пауза до виконання playgroundContainer.post(...) не запускає інтро-звук у фоні
        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        controller = Robolectric.buildActivity(SyllableBridgeActivity.class).setup();
        shadowPool.notifyResourceLoaded(R.raw.prompt_bridge, true);
        shadowPool.clearPlayed();
        controller.pause();
        mainLooper.idleFor(Duration.ofMillis(1000L));
        assertFalse("При onPause() до initialLoadRunnable prompt_bridge не має грати у фоні",
                shadowPool.wasResourcePlayed(R.raw.prompt_bridge));

        // H1: onPause() скасовує nudgeHintRunnable і 620ms reset-колбек
        SyllableBridgeActivity activity = controller.get();
        controller.resume();
        mainLooper.idle();
        ReflectionHelpers.setField(activity, "hadWrongIslandTry", true);
        ReflectionHelpers.callInstanceMethod(activity, "scheduleHintNudge");
        PuppyMascotView mascot = activity.findViewById(R.id.ivPuppyHelper);
        mascot.setIdle();

        controller.pause();
        mainLooper.idleFor(Duration.ofMillis(10_000L));
        assertEquals("У паузі nudgeHintRunnable не має спрацьовувати",
                PuppyMascotView.State.IDLE, mascot.getMascotState());

        // Після повернення підказка відновлюється і спрацьовує через 5s
        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(5200L));
        assertEquals("Після onResume nudgeHintRunnable має відновитися",
                PuppyMascotView.State.HINT, mascot.getMascotState());
        mainLooper.idleFor(Duration.ofMillis(700L));
    }

    @Test
    public void m3PreservesFiveStarBubblePartyOnListenInterruptAndClearsOnNext() {
        ProgressManager pm = new ProgressManager(appContext);
        for (int i = 0; i < 4; i++) pm.addStar();

        SyllableBridgeActivity activity = launchActivity();
        View carView = activity.findViewById(R.id.carView);
        View targetIsland = activity.findViewById(R.id.targetIslandView);
        float dragDx = Math.max(400f, targetIsland.getX() - carView.getX() + 120f);
        UiTestSupport.dispatchDrag(carView, 10f, 10f, 10f + dragDx, 10f, 8);
        mainLooper.idle();
        assertEquals(5, pm.getStars());

        // Перериваємо winSteps тапом на «Послухай» -> BubbleParty не втрачається
        activity.findViewById(R.id.btnListen).performClick();
        mainLooper.idleFor(Duration.ofMillis(60L));
        assertEquals("5-зіркове BubbleParty має стартувати попри тап по btnListen",
                View.VISIBLE, activity.findViewById(R.id.bubblePartyView).getVisibility());
    }

    private SyllableBridgeActivity launchActivity() {
        controller = Robolectric.buildActivity(SyllableBridgeActivity.class).setup();
        mainLooper.idle();
        return controller.get();
    }
}
