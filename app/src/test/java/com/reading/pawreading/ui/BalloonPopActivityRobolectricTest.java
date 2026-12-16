package com.reading.pawreading.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.ports.FeedbackPorts;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.PuppyMascotView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAudioManager;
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
 * Robolectric-тести Рівня 4 для {@link BalloonPopActivity}:
 * життєвий цикл інтро та перемоги при {@code onPause()}/{@code onResume()},
 * {@code postPopGate} без подвійного переходу та без втрати {@code BubbleParty},
 * захист від {@code playTargetPrompt()} після {@code roundSolved} (P0 #1/#2).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BalloonPopActivityRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<BalloonPopActivity> controller;
    private List<BalloonTask> tasks;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        UiTestSupport.enableDeterministicChoreographer();
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
        tasks = LevelRepository.getBalloonTasks();
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(controller);
        controller = null;
        UiTestSupport.resetGlobalTestState();
    }

    @Test
    public void introCancelledOnPauseResumesFlightWithoutSoftLock() {
        BalloonPopActivity activity = launchActivity();
        FrameLayout stage = activity.findViewById(R.id.balloonsStage);

        // Одразу після startBalloonRound триває інтро — кульки ще неактивні
        assertEquals(3, stage.getChildCount());
        assertFalse((boolean) ReflectionHelpers.getField(activity, "flightStarted"));
        for (int i = 0; i < stage.getChildCount(); i++) {
            assertFalse(stage.getChildAt(i).isEnabled());
        }

        // P0 #2 + M3: згортання посеред інтро скасовує аудіо, а повернення повторно озвучує цільовий склад перед запуском
        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        int targetRes = tasks.get(0).getTargetAudioResId();
        shadowPool.notifyResourceLoaded(targetRes, true);
        shadowPool.clearPlayed();

        controller.pause();
        assertTrue((boolean) ReflectionHelpers.getField(activity, "pendingResumeLaunch"));

        controller.resume();
        assertTrue("При виході з pendingResumeLaunch має повторно озвучуватися цільовий склад",
                shadowPool.wasResourcePlayed(targetRes));
        assertFalse("Кульки чекають завершення повторної озвучки перед зльотом",
                (boolean) ReflectionHelpers.getField(activity, "flightStarted"));

        mainLooper.idleFor(Duration.ofMillis(1700L));
        assertTrue((boolean) ReflectionHelpers.getField(activity, "flightStarted"));
        for (int i = 0; i < stage.getChildCount(); i++) {
            assertTrue("Після озвучення складу кульки мають стати активними", stage.getChildAt(i).isEnabled());
        }
    }

    @Test
    public void winWithPauseAndResumeAdvancesOnceWithoutDoubleTransition() {
        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();

        View correctBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), true);
        assertNotNull(correctBalloon);
        correctBalloon.performClick();

        ProgressManager pm = new ProgressManager(appContext);
        assertEquals(1, pm.getStars());
        TextView tvStars = activity.findViewById(R.id.tvStars);
        assertEquals("1", tvStars.getText().toString());

        FeedbackPorts.RoundTransitionGate gate = ReflectionHelpers.getField(activity, "postPopGate");
        assertTrue("Після перемоги postPopGate має бути зведений", gate.isPending());
        assertFalse(gate.hasPendingBubbleParty());

        // Згортаємо Activity посеред переможної аудіо-послідовності
        controller.pause();
        assertEquals("На паузі раунд ще не переключено",
                0, (int) ReflectionHelpers.getField(activity, "currentIndex"));
        assertTrue("postPopGate зберігає очікування до onResume", gate.isPending());

        // Повертаємося — перехід виконується рівно 1 раз
        controller.resume();
        mainLooper.idle();
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentIndex"));
        assertFalse("Після переходу postPopGate має бути спожитий", gate.isPending());

        // Прокручуємо час уперед: подвійного переходу не відбувається
        mainLooper.idleFor(Duration.ofMillis(4000L));
        assertEquals("Немає подвійного інкременту currentIndex",
                1, (int) ReflectionHelpers.getField(activity, "currentIndex"));
    }

    @Test
    public void bubblePartyMilestonePreservedAcrossPauseAndResumeDuringWinSequence() {
        ProgressManager pm = new ProgressManager(appContext);
        for (int i = 0; i < 4; i++) {
            pm.addStar();
        }
        assertEquals(4, pm.getStars());

        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();

        View correctBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), true);
        assertNotNull(correctBalloon);
        correctBalloon.performClick();

        assertEquals(5, pm.getStars());
        FeedbackPorts.RoundTransitionGate gate = ReflectionHelpers.getField(activity, "postPopGate");
        assertTrue(gate.isPending());
        assertTrue("На 5-й зірці postPopGate має зберегти BubbleParty", gate.hasPendingBubbleParty());

        BubblePartyOverlayView bubbleParty = activity.findViewById(R.id.bubblePartyView);
        assertEquals(View.GONE, bubbleParty.getVisibility());

        // P0 #1/#2: пауза посеред переможної озвучки не губить BubbleParty
        controller.pause();
        assertEquals(View.GONE, bubbleParty.getVisibility());
        assertTrue(gate.hasPendingBubbleParty());

        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(50L));
        assertEquals("Після onResume має стартувати BubbleParty", View.VISIBLE, bubbleParty.getVisibility());
        assertEquals("Раунд чекає завершення BubbleParty",
                0, (int) ReflectionHelpers.getField(activity, "currentIndex"));

        // Завершення BubbleParty переводить на наступний раунд рівно один раз
        bubbleParty.stopParty();
        mainLooper.idleFor(Duration.ofMillis(700L));
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentIndex"));
    }

    @Test
    public void stageAndHudDisableSplitMotionAndHomeButtonGuardsDoubleTap() {
        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();

        assertFalse(((ViewGroup) activity.findViewById(R.id.balloonsStage)).isMotionEventSplittingEnabled());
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
    public void playTargetPromptIgnoredAfterRoundSolvedAndWrongTapsTriggerHint() {
        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();

        // 2 помилкові натискання активують підказку маскота Тосі
        View wrongBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), false);
        assertNotNull(wrongBalloon);
        wrongBalloon.performClick();
        PuppyMascotView mascot = activity.findViewById(R.id.ivPuppyHelper);
        assertEquals(PuppyMascotView.State.ENCOURAGING, mascot.getMascotState());

        wrongBalloon.performClick();
        assertEquals(PuppyMascotView.State.HINT, mascot.getMascotState());

        // Тепер лопаємо правильну кульку
        View correctBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), true);
        assertNotNull(correctBalloon);
        correctBalloon.performClick();
        assertTrue((boolean) ReflectionHelpers.getField(activity, "roundSolved"));
        assertEquals(PuppyMascotView.State.HAPPY, mascot.getMascotState());

        // P0-захист: натискання btnListen або маскота після roundSolved ігнорується
        activity.findViewById(R.id.btnListen).performClick();
        activity.findViewById(R.id.ivPuppyHelper).performClick();
        assertEquals("playTargetPrompt не повинен перебивати стан HAPPY після перемоги",
                PuppyMascotView.State.HAPPY, mascot.getMascotState());
        assertEquals("Переможна послідовність не має передчасно стрибати на наступний раунд",
                0, (int) ReflectionHelpers.getField(activity, "currentIndex"));
    }

    @Test
    public void homeButtonLaunchesMainAndDestroyCancelsFlightAnimator() {
        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();
        mainLooper.idleFor(Duration.ofMillis(50L));

        ValueAnimator flightAnimator = ReflectionHelpers.getField(activity, "flightAnimator");
        assertNotNull(flightAnimator);
        assertTrue("flightAnimator має бути активним під час польоту кульок", flightAnimator.isRunning());

        activity.findViewById(R.id.btnHome).performClick();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(activity.isFinishing());

        controller.pause().stop().destroy();
        assertFalse("onDestroy має скасовувати flightAnimator", flightAnimator.isRunning());
    }

    @Test
    public void recreatePreservesCurrentIndexWithoutReplayingInitialPrompt() {
        ShadowChoreographer.reset();
        try (ActivityScenario<BalloonPopActivity> scenario = ActivityScenario.launch(BalloonPopActivity.class)) {
            mainLooper.idleFor(Duration.ofMillis(20L));
            // Проходимо 2 раунди, щоб опинитися на currentIndex == 2
            for (int expectedIdx = 0; expectedIdx < 2; expectedIdx++) {
                final int idx = expectedIdx;
                scenario.moveToState(Lifecycle.State.STARTED);
                scenario.moveToState(Lifecycle.State.RESUMED);
                mainLooper.idleFor(Duration.ofMillis(1700L));
                scenario.onActivity(activity -> {
                    View correct = findBalloonBox(activity, tasks.get(idx).getTargetText(), true);
                    assertNotNull(correct);
                    correct.performClick();
                });
                scenario.moveToState(Lifecycle.State.STARTED);
                scenario.moveToState(Lifecycle.State.RESUMED);
                mainLooper.idleFor(Duration.ofMillis(20L));
            }

            scenario.onActivity(activity ->
                    assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentIndex")));

            ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
            shadowPool.notifyResourceLoaded(R.raw.prompt_balloon, true);
            shadowPool.clearPlayed();

            scenario.recreate();
            mainLooper.idleFor(Duration.ofMillis(600L));

            scenario.onActivity(activity -> {
                assertEquals("Після recreate() має відновитися currentIndex == 2",
                        2, (int) ReflectionHelpers.getField(activity, "currentIndex"));
                assertNotNull("Сцена має містити цільову кульку раунду 2",
                        findBalloonBox(activity, tasks.get(2).getTargetText(), true));
            });
            assertFalse("Після recreate() довгий prompt_balloon не має програватися повторно",
                    shadowPool.wasResourcePlayed(R.raw.prompt_balloon));
        }
    }

    @Test
    public void corruptedSavedInstanceStateClampsBalloonTaskIndex() {
        Bundle tooLarge = new Bundle();
        tooLarge.putInt(BaseChildActivity.STATE_TASK_INDEX, 999);
        controller = Robolectric.buildActivity(BalloonPopActivity.class).setup(tooLarge);
        mainLooper.idleFor(Duration.ofMillis(20L));
        int lastIdx = tasks.size() - 1;
        assertEquals(lastIdx, (int) ReflectionHelpers.getField(controller.get(), "currentIndex"));
        assertNotNull(findBalloonBox(controller.get(), tasks.get(lastIdx).getTargetText(), true));
        UiTestSupport.destroyQuietly(controller);

        Bundle negative = new Bundle();
        negative.putInt(BaseChildActivity.STATE_TASK_INDEX, -10);
        controller = Robolectric.buildActivity(BalloonPopActivity.class).setup(negative);
        mainLooper.idleFor(Duration.ofMillis(20L));
        assertEquals(0, (int) ReflectionHelpers.getField(controller.get(), "currentIndex"));
        assertNotNull(findBalloonBox(controller.get(), tasks.get(0).getTargetText(), true));
    }

    @Test
    public void pauseCancelsIdleHintLoopAndResumesAfterReturnAndDefersPostPartyAdvance() {
        ProgressManager pm = new ProgressManager(appContext);
        for (int i = 0; i < 4; i++) pm.addStar();

        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();

        // 1 помилка зводить idleHintRunnable (5.2s)
        View wrongBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), false);
        assertNotNull(wrongBalloon);
        wrongBalloon.performClick();

        PuppyMascotView mascot = activity.findViewById(R.id.ivPuppyHelper);
        controller.pause();
        mascot.setIdle();
        mainLooper.idleFor(Duration.ofMillis(12_000L));
        assertEquals("У паузі цикл idleHintRunnable не має спрацьовувати у фоні",
                PuppyMascotView.State.IDLE, mascot.getMascotState());

        // Після onResume цикл підказки коректно відновлюється
        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(5300L));
        assertEquals("Після onResume цикл підказки має відновитися",
                PuppyMascotView.State.HINT, mascot.getMascotState());

        // Перевірка: пауза під час 600ms затримки після BubbleParty не переводить раунд у фоні
        View correctBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), true);
        assertNotNull(correctBalloon);
        correctBalloon.performClick();
        controller.pause();
        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(50L));
        BubblePartyOverlayView bubbleParty = activity.findViewById(R.id.bubblePartyView);
        assertEquals(View.VISIBLE, bubbleParty.getVisibility());

        bubbleParty.stopParty();
        controller.pause();
        mainLooper.idleFor(Duration.ofMillis(1000L));
        assertEquals("Під час паузи advanceToNextRound не має запускатися у фоні",
                0, (int) ReflectionHelpers.getField(activity, "currentIndex"));

        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(50L));
        assertEquals("Після повернення раунд має безпечно перейти на наступний",
                1, (int) ReflectionHelpers.getField(activity, "currentIndex"));
    }

    @Test
    public void m1WrongTapPhaseShakeAndM3RecreateSolvedAndTransientAudioFocusGuard() {
        ProgressManager pm = new ProgressManager(appContext);
        for (int i = 0; i < 4; i++) pm.addStar();

        ShadowAudioManager shadowAudio = shadowOf((AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE));
        shadowAudio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED);

        BalloonPopActivity activity = launchActivity();
        launchFlightByIntroPauseResume();

        // M1: хибний тап задає фазовий shakeRemainingSec без конфлікту з flightAnimator
        View wrongBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), false);
        assertNotNull(wrongBalloon);
        wrongBalloon.performClick();
        List<?> activeBalloons = ReflectionHelpers.getField(activity, "activeBalloons");
        boolean foundShake = false;
        for (Object fb : activeBalloons) {
            float rem = ReflectionHelpers.getField(fb, "shakeRemainingSec");
            if (rem > 0f) foundShake = true;
        }
        assertTrue("Хибний тап має вмикати фазовий shakeRemainingSec", foundShake);
        mainLooper.idleFor(Duration.ofMillis(120L));

        // M3: при AUDIOFOCUS_LOSS_TRANSIENT під час перемоги 5-ї зірки BubbleParty НЕ стартує поверх чужого звуку
        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        shadowPool.notifyResourceLoaded(R.raw.snd_success, true);
        View correctBalloon = findBalloonBox(activity, tasks.get(0).getTargetText(), true);
        assertNotNull(correctBalloon);
        correctBalloon.performClick();
        assertEquals(5, pm.getStars());

        ShadowAudioManager.AudioFocusRequest req = shadowAudio.getLastAudioFocusRequest();
        assertNotNull(req);
        assertNotNull(req.audioFocusRequest);
        AudioManager.OnAudioFocusChangeListener focusListener = ReflectionHelpers.callInstanceMethod(
                req.audioFocusRequest, "getOnAudioFocusChangeListener");
        assertNotNull(focusListener);

        focusListener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        mainLooper.idleFor(Duration.ofMillis(100L));
        BubblePartyOverlayView bubbleParty = activity.findViewById(R.id.bubblePartyView);
        assertEquals("Під час AUDIOFOCUS_LOSS_TRANSIENT BubbleParty не має запускатися зі звуком",
                View.GONE, bubbleParty.getVisibility());
        FeedbackPorts.RoundTransitionGate gate = ReflectionHelpers.getField(activity, "postPopGate");
        assertTrue("postPopGate лишається зведеним до AUDIOFOCUS_GAIN", gate.isPending());

        // Після повернення AUDIOFOCUS_GAIN BubbleParty безпечно стартує
        focusListener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
        mainLooper.idleFor(Duration.ofMillis(60L));
        assertEquals("Після AUDIOFOCUS_GAIN BubbleParty має стартувати",
                View.VISIBLE, bubbleParty.getVisibility());
        UiTestSupport.destroyQuietly(controller);
        controller = null;

        // M3: поворот (recreate) після пройденого раунду без BubbleParty одразу переходить до наступного без дубля зірки
        Bundle solvedNoParty = new Bundle();
        solvedNoParty.putInt(BaseChildActivity.STATE_TASK_INDEX, 0);
        solvedNoParty.putBoolean(BalloonPopActivity.STATE_ROUND_SOLVED, true);
        solvedNoParty.putBoolean(BalloonPopActivity.STATE_PENDING_BUBBLE_PARTY, false);
        controller = Robolectric.buildActivity(BalloonPopActivity.class).setup(solvedNoParty);
        mainLooper.idleFor(Duration.ofMillis(40L));
        assertEquals("Пройдений раунд після recreate() має перейти на наступний індекс 1",
                1, (int) ReflectionHelpers.getField(controller.get(), "currentIndex"));
        UiTestSupport.destroyQuietly(controller);
        controller = null;

        // M3: поворот із очікуючим 5-зірковим BubbleParty зберігає свято і не дає дубля зірки
        Bundle solvedWithParty = new Bundle();
        solvedWithParty.putInt(BaseChildActivity.STATE_TASK_INDEX, 1);
        solvedWithParty.putBoolean(BalloonPopActivity.STATE_ROUND_SOLVED, true);
        solvedWithParty.putBoolean(BalloonPopActivity.STATE_PENDING_BUBBLE_PARTY, true);
        controller = Robolectric.buildActivity(BalloonPopActivity.class).setup(solvedWithParty);
        mainLooper.idleFor(Duration.ofMillis(60L));
        assertEquals("Після recreate() збережене BubbleParty має запуститися",
                View.VISIBLE, controller.get().findViewById(R.id.bubblePartyView).getVisibility());
        assertEquals("Стартова зірка не нараховується повторно", 5, pm.getStars());
    }

    private BalloonPopActivity launchActivity() {
        controller = Robolectric.buildActivity(BalloonPopActivity.class).setup();
        mainLooper.idleFor(Duration.ofMillis(20L));
        return controller.get();
    }

    private void launchFlightByIntroPauseResume() {
        controller.pause();
        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(1700L));
    }

    private View findBalloonBox(BalloonPopActivity activity, String targetText, boolean wantCorrect) {
        FrameLayout stage = activity.findViewById(R.id.balloonsStage);
        for (int i = 0; i < stage.getChildCount(); i++) {
            View child = stage.getChildAt(i);
            if (!(child instanceof ViewGroup)) continue;
            List<TextView> texts = UiTestSupport.collectTextViews(child);
            if (texts.isEmpty()) continue;
            boolean matchesTarget = targetText.equals(texts.get(0).getText().toString());
            if (matchesTarget == wantCorrect) {
                return child;
            }
        }
        return null;
    }
}
