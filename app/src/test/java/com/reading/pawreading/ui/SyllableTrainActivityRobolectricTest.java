package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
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
import static org.junit.Assert.assertNotEquals;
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

    @Test
    public void twoFingerWagonDragAndMismatchedUpAvoidDeadlock() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);

        TextView wrongWagon = findWagon(activity, firstTask.getSecondSyllable(), false);
        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        assertNotNull(wrongWagon);
        assertNotNull(correctWagon);

        // M4: 2 пальці з відпусканням активного через ACTION_POINTER_UP -> activePointerId скинуто
        UiTestSupport.dispatchTwoFingerPrimaryLiftFirst(wrongWagon, 0f, 0f);
        assertEquals(MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activePointerId"));
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isCoupled"));

        // M4: аномальний ACTION_UP від іншого pointerId без попереднього ACTION_POINTER_UP
        UiTestSupport.dispatchMismatchedUpWithoutPointerUp(wrongWagon);
        mainLooper.idleFor(Duration.ofMillis(250L));
        assertEquals(MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activePointerId"));
        assertEquals(0f, wrongWagon.getTranslationX(), 0.01f);
        assertEquals(1f, wrongWagon.getScaleX(), 0.01f);

        // M4: 2-й палець відпускається першим, потім 1-й завершує зчеплення правильного вагончика
        UiTestSupport.dispatchTwoFingerSecondaryLiftFirst(correctWagon, 0f, 0f);
        assertTrue((boolean) ReflectionHelpers.getField(activity, "isCoupled"));
    }

    @Test
    public void actionCancelNeutrallyResetsWagonAndSlotWithoutCouplingOrWrongAttempt() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);
        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        assertNotNull(correctWagon);

        TextView tvWagonSlot = activity.findViewById(R.id.tvWagonSlot);
        tvWagonSlot.setScaleX(1.09f);
        tvWagonSlot.setScaleY(1.09f);

        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        shadowPool.notifyResourceLoaded(R.raw.snd_snap, true);
        shadowPool.notifyResourceLoaded(R.raw.snd_wrong, true);
        shadowPool.clearPlayed();

        // C2: ACTION_CANCEL не зчіплює вагончик, не нараховує помилку і повертає масштаб слота
        // Тягнемо вниз подалі від верхньої зони магнітної зчіпки tvWagonSlot, щоб тест не залежав від shuffle
        UiTestSupport.dispatchDragAndCancel(correctWagon, -25f, 80f);
        mainLooper.idleFor(Duration.ofMillis(250L));

        assertFalse((boolean) ReflectionHelpers.getField(activity, "isCoupled"));
        assertEquals(MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activePointerId"));
        assertEquals(0, (int) ReflectionHelpers.getField(activity, "wrongWagonTries"));
        assertFalse((boolean) ReflectionHelpers.getField(activity, "hadWrongTryInTask"));
        assertEquals(1f, tvWagonSlot.getScaleX(), 0.01f);
        assertEquals(1f, tvWagonSlot.getScaleY(), 0.01f);
        assertEquals(0f, correctWagon.getTranslationX(), 0.01f);
        assertEquals(0f, correctWagon.getTranslationY(), 0.01f);
        assertEquals(0f, correctWagon.getRotation(), 0.01f);
        assertEquals(1f, correctWagon.getScaleX(), 0.01f);
        assertEquals(1f, correctWagon.getScaleY(), 0.01f);
        assertEquals(0f, correctWagon.getTranslationZ(), 0.01f);
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_snap));
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_wrong));
    }

    @Test
    public void hintAndChugAnimatorsCancelCleanlyAndContainersDisableSplitMotionAndDoubleHome() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);
        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        TextView wrongWagon = findWagon(activity, firstTask.getSecondSyllable(), false);
        assertNotNull(correctWagon);
        assertNotNull(wrongWagon);

        // H6: повторний showWagonSmartHint скасовує попередній activeHintAnim
        activity.findViewById(R.id.ivPuppyHelper).performClick();
        ObjectAnimator firstHint = ReflectionHelpers.getField(activity, "activeHintAnim");
        assertNotNull(firstHint);
        assertTrue(firstHint.isRunning());

        activity.findViewById(R.id.ivPuppyHelper).performClick();
        ObjectAnimator secondHint = ReflectionHelpers.getField(activity, "activeHintAnim");
        assertNotNull(secondHint);
        assertFalse("Попередній activeHintAnim має бути скасований", firstHint.isRunning());
        assertTrue(secondHint.isRunning());

        // H6: дотик до іншого (помилкового) вагончика скидає rotation=0 і фон підказки на ПРАВИЛЬНОМУ вагончику
        correctWagon.setRotation(5f);
        long t0 = SystemClock.uptimeMillis();
        MotionEvent downWrong = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        MotionEvent cancelWrong = MotionEvent.obtain(t0, t0 + 16L, MotionEvent.ACTION_CANCEL, 10f, 10f, 0);
        try {
            wrongWagon.dispatchTouchEvent(downWrong);
            assertNull(ReflectionHelpers.getField(activity, "activeHintAnim"));
            assertFalse(secondHint.isRunning());
            assertEquals(0f, correctWagon.getRotation(), 0.01f);
            assertNotEquals("Фон підказки має зніматися з усіх вагончиків",
                    R.drawable.bg_tile_hint_glow,
                    shadowOf(correctWagon.getBackground()).getCreatedFromResId());
            wrongWagon.dispatchTouchEvent(cancelWrong);
        } finally {
            downWrong.recycle();
            cancelWrong.recycle();
        }

        // H6: ACTION_DOWN під час повернення помилкового вагончика очищає withEndAction (без shake)
        UiTestSupport.dispatchTap(wrongWagon);
        mainLooper.idleFor(Duration.ofMillis(60L));
        long t1 = SystemClock.uptimeMillis();
        MotionEvent reDown = MotionEvent.obtain(t1, t1, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        MotionEvent reCancel = MotionEvent.obtain(t1, t1 + 300L, MotionEvent.ACTION_CANCEL, 10f, 10f, 0);
        try {
            wrongWagon.dispatchTouchEvent(reDown);
            mainLooper.idleFor(Duration.ofMillis(260L));
            assertNull("Shake не має стартувати під час нового перетягування",
                    wrongWagon.getTag(R.id.tag_juicy_shake_anim));
            wrongWagon.dispatchTouchEvent(reCancel);
        } finally {
            reDown.recycle();
            reCancel.recycle();
        }

        // H6: activeChugAnim скасовується у loadTrainTask() та onDestroy()
        ObjectAnimator mockChug = ObjectAnimator.ofFloat(
                activity.findViewById(R.id.trainAssemblyRow), "translationX", 0f, -16f);
        mockChug.setDuration(2000L);
        mockChug.start();
        ReflectionHelpers.setField(activity, "activeChugAnim", mockChug);
        assertTrue(mockChug.isRunning());

        activity.findViewById(R.id.btnReplayTrain).performClick();
        mainLooper.idle();
        assertFalse("loadTrainTask() має скасовувати activeChugAnim", mockChug.isRunning());
        assertNull(ReflectionHelpers.getField(activity, "activeChugAnim"));

        // H5: вкладені контейнери блокують splitMotionEvents
        assertFalse(((ViewGroup) activity.findViewById(R.id.trainAssemblyRow)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.trainActionRow)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.wagonsPoolContainer)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.btnHome).getParent()).isMotionEventSplittingEnabled());

        // H4: подвійний клік по btnHome ігнорується
        View btnHome = activity.findViewById(R.id.btnHome);
        btnHome.performClick();
        btnHome.performClick();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertTrue(activity.isFinishing());

        // H6: onDestroy скасовує activeChugAnim
        ObjectAnimator chugOnDestroy = ObjectAnimator.ofFloat(
                activity.findViewById(R.id.trainAssemblyRow), "translationX", 0f, -16f);
        chugOnDestroy.setDuration(2000L);
        chugOnDestroy.start();
        ReflectionHelpers.setField(activity, "activeChugAnim", chugOnDestroy);
        controller.pause().stop().destroy();
        assertFalse("onDestroy() має скасовувати activeChugAnim", chugOnDestroy.isRunning());
    }

    @Test
    public void pauseCancelsDelayedSmartHintAndSteamPuffs() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);
        TextView wrongWagon = findWagon(activity, firstTask.getSecondSyllable(), false);
        assertNotNull(wrongWagon);

        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        shadowPool.notifyResourceLoaded(R.raw.prompt_hint, true);
        shadowPool.clearPlayed();

        // 2 помилкові спроби планують showWagonSmartHint через 420ms -> onPause має скасувати його
        UiTestSupport.dispatchTap(wrongWagon);
        UiTestSupport.dispatchTap(wrongWagon);
        controller.pause();
        mainLooper.idleFor(Duration.ofMillis(6000L));

        assertNull("Після onPause() activeHintAnim не має стартувати",
                ReflectionHelpers.getField(activity, "activeHintAnim"));
        assertFalse("Після onPause() prompt_hint не має грати у фоні",
                shadowPool.wasResourcePlayed(R.raw.prompt_hint));

        // animateSteamPuffs у стані паузи є no-op і не запускає відкладену 200ms лямбду
        ImageView puff1 = activity.findViewById(R.id.ivSteamPuff1);
        ImageView puff2 = activity.findViewById(R.id.ivSteamPuff2);
        puff1.setAlpha(0f);
        puff2.setAlpha(0f);
        ReflectionHelpers.callInstanceMethod(activity, "animateSteamPuffs");
        mainLooper.idleFor(Duration.ofMillis(300L));
        assertEquals(0f, puff1.getAlpha(), 0.01f);
        assertEquals(0f, puff2.getAlpha(), 0.01f);
    }

    @Test
    public void wagonTilesAreAccessibleClickableAndPerformClickCouplesCorrectWagon() {
        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);
        LinearLayout pool = activity.findViewById(R.id.wagonsPoolContainer);
        assertTrue(pool.getChildCount() >= 3);
        for (int i = 0; i < pool.getChildCount(); i++) {
            TextView tv = (TextView) pool.getChildAt(i);
            assertTrue("Вагончик має бути clickable для a11y", tv.isClickable());
            assertTrue("Вагончик має бути focusable для a11y", tv.isFocusable());
            assertEquals(activity.getString(R.string.a11y_syllable_tile_fmt, tv.getText().toString()),
                    tv.getContentDescription());
        }

        TextView wrongWagon = findWagon(activity, firstTask.getSecondSyllable(), false);
        assertNotNull(wrongWagon);
        assertTrue(wrongWagon.performClick());
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isCoupled"));

        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        assertNotNull(correctWagon);
        assertTrue(correctWagon.performClick());
        assertTrue("Прямий performClick() має зчіплювати правильний вагончик",
                (boolean) ReflectionHelpers.getField(activity, "isCoupled"));
    }

    @Test
    public void m3PreservesFiveStarBubblePartyWhenInterruptedByListenOrCharacterTap() {
        ProgressManager pm = new ProgressManager(appContext);
        for (int i = 0; i < 4; i++) pm.addStar();

        SyllableTrainActivity activity = launchActivity();
        SyllableTrainTask firstTask = tasks.get(0);
        TextView correctWagon = findWagon(activity, firstTask.getSecondSyllable(), true);
        assertNotNull(correctWagon);
        UiTestSupport.dispatchTap(correctWagon);
        assertEquals(5, pm.getStars());

        // Тап по «Послухай» під час переможної озвучки скасовує playSequence, але НЕ губить BubbleParty
        activity.findViewById(R.id.btnListen).performClick();
        mainLooper.idleFor(Duration.ofMillis(60L));
        assertEquals("5-зіркове BubbleParty має стартувати після переривання через btnListen",
                View.VISIBLE, activity.findViewById(R.id.bubblePartyView).getVisibility());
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
