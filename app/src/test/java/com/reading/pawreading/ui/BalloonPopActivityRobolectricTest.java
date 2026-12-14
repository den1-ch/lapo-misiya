package com.reading.pawreading.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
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
import org.robolectric.shadows.ShadowLooper;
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

        // P0 #2: згортання посеред інтро скасовує аудіо, а повернення запускає політ
        controller.pause();
        assertTrue((boolean) ReflectionHelpers.getField(activity, "pendingResumeLaunch"));

        controller.resume();
        mainLooper.idle();
        assertTrue((boolean) ReflectionHelpers.getField(activity, "flightStarted"));
        for (int i = 0; i < stage.getChildCount(); i++) {
            assertTrue("Після onResume кульки мають стати активними", stage.getChildAt(i).isEnabled());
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

    private BalloonPopActivity launchActivity() {
        controller = Robolectric.buildActivity(BalloonPopActivity.class).setup();
        mainLooper.idleFor(Duration.ofMillis(20L));
        return controller.get();
    }

    private void launchFlightByIntroPauseResume() {
        controller.pause();
        controller.resume();
        mainLooper.idleFor(Duration.ofMillis(20L));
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
