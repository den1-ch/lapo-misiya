package com.reading.pawreading.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTrainTask;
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
import org.robolectric.shadows.ShadowSoundPool;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric-тести Рівня 4 для {@link SyllableTrainActivity}:
 * зчеплення вагончика ({@code onWagonCoupled}), миттєва поява {@code btnNextTrain}
 * та збереження прогресу до завершення {@code playSequence} (P0 #1),
 * стійкість до {@code onPause}, помилкові вагончики та перехід до наступного потяга.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SyllableTrainActivityRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<SyllableTrainActivity> controller;
    private List<SyllableTrainTask> tasks;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
        tasks = LevelRepository.getTrainTasks();
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(controller);
        controller = null;
        UiTestSupport.resetGlobalTestState();
    }

    @Test
    public void wagonCoupledImmediatelyShowsNextButtonAndSavesProgressBeforeAudioCompletes() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);

        TextView tvLoco = activity.findViewById(R.id.tvLocomotiveSyllable);
        TextView tvSlot = activity.findViewById(R.id.tvWagonSlot);
        assertEquals(firstTask.getFirstSyllable(), tvLoco.getText().toString());
        assertEquals("?", tvSlot.getText().toString());
        assertEquals(View.GONE, activity.findViewById(R.id.btnNextTrain).getVisibility());

        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        assertNotNull(correctWagon);
        UiTestSupport.dispatchTap(correctWagon);

        // P0 #1: ще ДО завершення playSequence кнопка «Далі» видима, а прогрес збережено!
        assertTrue((boolean) ReflectionHelpers.getField(activity, "isCoupled"));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.btnNextTrain).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.trainActionRow).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.wagonsPoolContainer).getVisibility());
        assertEquals(firstTask.getSecondSyllable(), tvSlot.getText().toString());

        TextView tvBadge = activity.findViewById(R.id.tvCharacterBadge);
        assertEquals(firstTask.getFullWord(), tvBadge.getText().toString());
        ImageView ivChar = activity.findViewById(R.id.ivCharacter);
        assertNull(ivChar.getColorFilter());
        assertEquals(1.0f, ivChar.getAlpha(), 0.01f);

        ProgressManager pm = new ProgressManager(appContext);
        assertEquals(1, pm.getStars());
        assertTrue(pm.isWordUnlocked(firstTask.getFullWord()));
        assertEquals("1", ((TextView) activity.findViewById(R.id.tvStars)).getText().toString());

        // Згортання посеред переможної озвучки не блокує подальший перехід
        controller.pause();
        controller.resume();
        mainLooper.idle();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.btnNextTrain).getVisibility());

        // Клік по причепленому слоту й перехід до наступного завдання
        tvSlot.performClick();
        activity.findViewById(R.id.btnNextTrain).performClick();
        mainLooper.idle();

        SyllableTrainTask secondTask = tasks.get(1);
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentTaskIdx"));
        assertEquals(secondTask.getFirstSyllable(), tvLoco.getText().toString());
        assertEquals("?", tvSlot.getText().toString());
        assertEquals(View.GONE, activity.findViewById(R.id.btnNextTrain).getVisibility());
    }

    @Test
    public void wrongWagonsTriggerSmartHintAndReplayResetsTask() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);

        LinearLayout wagonsPool = activity.findViewById(R.id.wagonsPoolContainer);
        TextView wrongWagon = findWagon(activity, firstTask.getSecondSyllable(), false);
        assertNotNull(wrongWagon);
        int wrongInitialIndex = wagonsPool.indexOfChild(wrongWagon);

        UiTestSupport.dispatchTap(wrongWagon);
        assertEquals("Помилковий вагончик не має перестрибувати в кінець ряду",
                wrongInitialIndex, wagonsPool.indexOfChild(wrongWagon));
        PuppyMascotView mascot = activity.findViewById(R.id.ivPuppyHelper);
        assertEquals(PuppyMascotView.State.ENCOURAGING, mascot.getMascotState());
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isCoupled"));

        // Друга помилка планує розумну підказку через 420 мс
        UiTestSupport.dispatchTap(wrongWagon);
        assertEquals(wrongInitialIndex, wagonsPool.indexOfChild(wrongWagon));
        mainLooper.idleFor(Duration.ofMillis(460L));
        assertNotNull("Після 2 хибних спроб має стартувати activeHintAnim",
                ReflectionHelpers.getField(activity, "activeHintAnim"));

        // Причіплюємо правильний вагончик і тестуємо btnReplayTrain
        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        assertNotNull(correctWagon);
        UiTestSupport.dispatchTap(correctWagon);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.btnReplayTrain).getVisibility());

        activity.findViewById(R.id.btnReplayTrain).performClick();
        mainLooper.idle();
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isCoupled"));
        assertEquals(0, (int) ReflectionHelpers.getField(activity, "currentTaskIdx"));
        assertEquals(View.GONE, activity.findViewById(R.id.btnNextTrain).getVisibility());
    }

    @Test
    @Config(qualifiers = "land")
    public void landscapeLifecycleAndControlsWorkCleanly() {
        SyllableTrainActivity activity = launchActivity();

        activity.findViewById(R.id.btnListen).performClick();
        activity.findViewById(R.id.characterStage).performClick();
        activity.findViewById(R.id.locomotiveCard).performClick();
        activity.findViewById(R.id.ivPuppyHelper).performClick();

        activity.findViewById(R.id.btnHome).performClick();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(activity.isFinishing());

        controller.pause().stop().destroy();
    }

    @Test
    public void recreatePreservesTaskIndexWithoutReplayingInitialPrompt() {
        try (ActivityScenario<SyllableTrainActivity> scenario = ActivityScenario.launch(SyllableTrainActivity.class)) {
            scenario.onActivity(activity -> {
                mainLooper.idle();
                for (int idx = 0; idx < 2; idx++) {
                    TextView correct = findWagon(activity, tasks.get(idx).getSecondSyllable(), true);
                    assertNotNull(correct);
                    UiTestSupport.dispatchTap(correct);
                    activity.findViewById(R.id.btnNextTrain).performClick();
                    mainLooper.idle();
                }
                assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentTaskIdx"));
            });

            ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
            shadowPool.notifyResourceLoaded(R.raw.prompt_train, true);
            shadowPool.clearPlayed();

            scenario.recreate();
            mainLooper.idleFor(Duration.ofMillis(600L));

            scenario.onActivity(activity -> {
                SyllableTrainTask expected = tasks.get(2);
                assertEquals("Після recreate() має відновитися currentTaskIdx == 2",
                        2, (int) ReflectionHelpers.getField(activity, "currentTaskIdx"));
                assertFalse((boolean) ReflectionHelpers.getField(activity, "isFirstLoad"));
                assertEquals(expected.getFirstSyllable(),
                        ((TextView) activity.findViewById(R.id.tvLocomotiveSyllable)).getText().toString());
            });
            assertFalse("Після recreate() довгий prompt_train не має програватися повторно",
                    shadowPool.wasResourcePlayed(R.raw.prompt_train));
        }
    }

    @Test
    public void corruptedSavedInstanceStateClampsTrainTaskIndex() {
        Bundle tooLarge = new Bundle();
        tooLarge.putInt(BaseChildActivity.STATE_TASK_INDEX, 999);
        controller = Robolectric.buildActivity(SyllableTrainActivity.class).setup(tooLarge);
        mainLooper.idle();
        int lastIdx = tasks.size() - 1;
        assertEquals(lastIdx, (int) ReflectionHelpers.getField(controller.get(), "currentTaskIdx"));
        assertEquals(tasks.get(lastIdx).getFirstSyllable(),
                ((TextView) controller.get().findViewById(R.id.tvLocomotiveSyllable)).getText().toString());
        UiTestSupport.destroyQuietly(controller);

        Bundle negative = new Bundle();
        negative.putInt(BaseChildActivity.STATE_TASK_INDEX, -3);
        controller = Robolectric.buildActivity(SyllableTrainActivity.class).setup(negative);
        mainLooper.idle();
        assertEquals(0, (int) ReflectionHelpers.getField(controller.get(), "currentTaskIdx"));
        assertEquals(tasks.get(0).getFirstSyllable(),
                ((TextView) controller.get().findViewById(R.id.tvLocomotiveSyllable)).getText().toString());
    }

    private SyllableTrainActivity launchActivity() {
        controller = Robolectric.buildActivity(SyllableTrainActivity.class).setup();
        mainLooper.idle();
        return controller.get();
    }

    private TextView findWagon(SyllableTrainActivity activity, String correctSyllable, boolean wantCorrect) {
        LinearLayout pool = activity.findViewById(R.id.wagonsPoolContainer);
        for (int i = 0; i < pool.getChildCount(); i++) {
            View child = pool.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView tv = (TextView) child;
            boolean matches = correctSyllable.equals(tv.getText().toString());
            if (matches == wantCorrect) {
                return tv;
            }
        }
        return null;
    }
}
