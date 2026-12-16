package com.reading.pawreading.ui;

import android.animation.AnimatorSet;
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

import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.ConfettiView;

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
 * Robolectric-тести Рівня 4 для {@link WordBuilderActivity}:
 * поява {@code btnNextWord} до завершення озвучення, {@code unlockAfterPrompt} та
 * {@code revealCompletedWord} при скасуванні аудіо ({@code onPause}), переходи між словами й раундами.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class WordBuilderActivityRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<WordBuilderActivity> controller;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(controller);
        controller = null;
        UiTestSupport.resetGlobalTestState();
    }

    @Test
    public void pauseDuringIntroUnlocksTilesViaUnlockAfterPrompt() {
        WordBuilderActivity activity = launchActivity();
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);

        assertTrue(pool.getChildCount() >= 3);
        assertTrue((boolean) ReflectionHelpers.getField(activity, "isPromptPlaying"));
        for (int i = 0; i < pool.getChildCount(); i++) {
            assertFalse("Під час інтро літери заблоковані", pool.getChildAt(i).isEnabled());
        }

        // Заміна інтро через btnListen не повинна передчасно розблокувати літери (replacingPrompt)
        activity.findViewById(R.id.btnListen).performClick();
        assertTrue((boolean) ReflectionHelpers.getField(activity, "isPromptPlaying"));

        // P0 #2: onPause -> SoundManager.stopAll() -> onCancel -> unlockAfterPrompt()
        controller.pause();
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isPromptPlaying"));
        for (int i = 0; i < pool.getChildCount(); i++) {
            assertTrue("Після скасування інтро літери мають бути активні", pool.getChildAt(i).isEnabled());
            assertEquals(1.0f, pool.getChildAt(i).getAlpha(), 0.01f);
        }

        controller.resume();
        mainLooper.idle();
        assertTrue(pool.getChildAt(0).isEnabled());
    }

    @Test
    public void completingWordShowsNextButtonBeforeAudioEndsAndPauseRevealsCharacter() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        WordTask firstWord = LevelRepository.getWordsForRound(1).get(0);
        completeCurrentWordByTapping(activity, firstWord.getTargetWord());

        // P0 #1: btnNextWord і прогрес доступні МИТТЄВО, до завершення playWordRevivalSequence
        View btnNextWord = activity.findViewById(R.id.btnNextWord);
        View wordActionRow = activity.findViewById(R.id.wordActionRow);
        View pool = activity.findViewById(R.id.lettersPoolContainer);
        TextView tvBadge = activity.findViewById(R.id.tvCharacterBadge);
        ImageView ivCharacter = activity.findViewById(R.id.ivCharacter);
        View celebrationGlow = activity.findViewById(R.id.celebrationWordGlow);

        assertEquals(View.VISIBLE, btnNextWord.getVisibility());
        assertEquals(View.VISIBLE, wordActionRow.getVisibility());
        assertEquals(View.GONE, pool.getVisibility());
        assertEquals("До кроку озвучення слова бейдж ще прихований",
                activity.getString(R.string.who_is_hiding), tvBadge.getText().toString());
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isCharacterRevealed"));

        ProgressManager pm = new ProgressManager(appContext);
        assertEquals(1, pm.getStars());
        assertTrue(pm.isWordUnlocked(firstWord.getTargetWord()));

        // P0 #2 + H2: onPause посеред playWordRevivalSequence викликає onCancel -> статичне розкриття без анімацій/конфеті
        ConfettiView confettiView = activity.findViewById(R.id.confettiView);
        controller.pause();
        mainLooper.idleFor(Duration.ofMillis(100L));
        assertTrue((boolean) ReflectionHelpers.getField(activity, "isCharacterRevealed"));
        assertTrue("Бейдж має розкрити зібране слово",
                tvBadge.getText().toString().startsWith(firstWord.getTargetWord()));
        assertNull("Кольоровий фільтр силуету має бути знятий", ivCharacter.getColorFilter());
        assertEquals(1.0f, ivCharacter.getAlpha(), 0.01f);
        assertEquals(View.VISIBLE, btnNextWord.getVisibility());
        assertEquals("У паузі celebrationGlow не має запускатися (H2)", View.GONE, celebrationGlow.getVisibility());
        assertNull("У паузі playCelebrationRingBurst не має ставити AnimatorSet",
                celebrationGlow.getTag(R.id.tag_juicy_ring_anim));
        assertNull("У паузі playWordRevivalAnimation не має стартувати",
                ivCharacter.getTag(R.id.tag_juicy_revival_anim));
        assertNotEquals("У паузі ConfettiView не має ставати видимим", View.VISIBLE, confettiView.getVisibility());
    }

    @Test
    public void resumedRevealPlaysCelebrationEffectsAndPauseCancelsSmartHint() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        // H1: 2 помилкові тапи планують triggerSmartHint через 420ms -> onPause скасовує його без фонового звуку
        WordTask firstWord = LevelRepository.getWordsForRound(1).get(0);
        String firstLetter = String.valueOf(firstWord.getTargetWord().charAt(0));
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);
        TextView wrongTile = null;
        for (int i = 0; i < pool.getChildCount(); i++) {
            TextView cand = (TextView) pool.getChildAt(i);
            if (!firstLetter.equals(cand.getText().toString())) {
                wrongTile = cand;
                break;
            }
        }
        assertNotNull(wrongTile);
        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        shadowPool.notifyResourceLoaded(R.raw.prompt_hint, true);
        shadowPool.clearPlayed();

        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(wrongTile);
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(wrongTile);
        controller.pause();
        mainLooper.idleFor(Duration.ofMillis(6000L));
        assertNull("У паузі activeHintAnim не має стартувати", ReflectionHelpers.getField(activity, "activeHintAnim"));
        assertFalse("У паузі prompt_hint не має грати", shadowPool.wasResourcePlayed(R.raw.prompt_hint));

        // H2: у resumed-стані revealCompletedWord запускає святкове кільце, оживлення та конфеті
        controller.resume();
        mainLooper.idle();
        completeCurrentWordByTapping(activity, firstWord.getTargetWord());
        ReflectionHelpers.callInstanceMethod(activity, "revealCompletedWord",
                ReflectionHelpers.ClassParameter.from(WordTask.class, firstWord));

        View celebrationGlow = activity.findViewById(R.id.celebrationWordGlow);
        ImageView ivCharacter = activity.findViewById(R.id.ivCharacter);
        assertEquals(View.VISIBLE, celebrationGlow.getVisibility());
        assertNotNull(celebrationGlow.getTag(R.id.tag_juicy_ring_anim));
        assertNotNull(ivCharacter.getTag(R.id.tag_juicy_revival_anim));

        mainLooper.idleFor(Duration.ofMillis(1300L));
        assertEquals(View.GONE, celebrationGlow.getVisibility());
        assertNull(celebrationGlow.getTag(R.id.tag_juicy_ring_anim));
    }

    @Test
    public void nextWordReplayAndRoundTransitionsRespectEnabledRounds() {
        ProgressManager pm = new ProgressManager(appContext);
        // Залишаємо активними лише Раунд 1 та Раунд 5
        assertTrue(pm.setRoundEnabled(2, false));
        assertTrue(pm.setRoundEnabled(3, false));
        assertTrue(pm.setRoundEnabled(4, false));

        WordBuilderActivity activity = launchActivity();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.pillRound1).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.pillRound2).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.pillRound5).getVisibility());

        List<WordTask> round1Words = LevelRepository.getWordsForRound(1);
        unlockIntroViaPauseResume();

        // Складаємо перше слово й натискаємо «Далі» -> перехід до слова №2 у Раунді 1
        completeCurrentWordByTapping(activity, round1Words.get(0).getTargetWord());
        activity.findViewById(R.id.btnNextWord).performClick();
        mainLooper.idle();

        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentRound"));
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));
        assertEquals(View.GONE, activity.findViewById(R.id.btnNextWord).getVisibility());

        // Перевірка кнопки «Повторити» на поточному слові
        unlockIntroViaPauseResume();
        completeCurrentWordByTapping(activity, round1Words.get(1).getTargetWord());
        activity.findViewById(R.id.btnReplayWord).performClick();
        mainLooper.idle();
        assertEquals(1, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));
        assertEquals(View.GONE, activity.findViewById(R.id.btnNextWord).getVisibility());

        // Клік по пігулці Раунду 5 перемикає на Раунд 5 зі словом індексу 0
        activity.findViewById(R.id.pillRound5).performClick();
        mainLooper.idle();
        assertEquals(5, (int) ReflectionHelpers.getField(activity, "currentRound"));
        assertEquals(0, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));

        LinearLayout slots = activity.findViewById(R.id.slotsContainer);
        WordTask round5First = LevelRepository.getWordsForRound(5).get(0);
        assertEquals(round5First.getTargetWord().length(), slots.getChildCount());
    }

    @Test
    public void finishingLastWordInRoundWrapsToNextEnabledRound() {
        ProgressManager pm = new ProgressManager(appContext);
        assertTrue(pm.setRoundEnabled(2, false));
        assertTrue(pm.setRoundEnabled(3, false));
        assertTrue(pm.setRoundEnabled(4, false));

        WordBuilderActivity activity = launchActivity();
        List<WordTask> round1Words = LevelRepository.getWordsForRound(1);
        int lastIdx = round1Words.size() - 1;

        // Переходимо до останнього слова Раунду 1 через btnNextWord (імітуємо кінець раунду)
        ReflectionHelpers.setField(activity, "currentWordIndex", lastIdx);
        ReflectionHelpers.callInstanceMethod(activity, "loadCurrentWord");
        unlockIntroViaPauseResume();

        completeCurrentWordByTapping(activity, round1Words.get(lastIdx).getTargetWord());
        activity.findViewById(R.id.btnNextWord).performClick();
        mainLooper.idle();

        assertEquals("Після останнього слова Раунду 1 має відкритися наступний активний Раунд 5",
                5, (int) ReflectionHelpers.getField(activity, "currentRound"));
        assertEquals(0, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));
    }

    @Test
    public void wrongTapsTriggerSmartHintAndFilledSlotSpeaksOnClick() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        WordTask firstWord = LevelRepository.getWordsForRound(1).get(0);
        String target = firstWord.getTargetWord();
        String expectedFirstLetter = String.valueOf(target.charAt(0));
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);
        // Обираємо неправильну літеру НЕ в останній позиції, щоб детерміновано ловити регресію bringToFront()
        TextView wrongTile = null;
        for (int i = 0; i < pool.getChildCount() - 1; i++) {
            TextView cand = (TextView) pool.getChildAt(i);
            if (!expectedFirstLetter.equals(cand.getText().toString())) {
                wrongTile = cand;
                break;
            }
        }
        assertNotNull(wrongTile);
        int wrongTileInitialIndex = pool.indexOfChild(wrongTile);
        assertTrue(wrongTileInitialIndex < pool.getChildCount() - 1);

        // 2 помилкові тапи (+ швидкий анти-спам тап) не повинні переставляти плашку в LinearLayout
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(wrongTile);
        UiTestSupport.dispatchTap(wrongTile); // анти-спам (< 340 мс) повертає плашку в спокійний стан
        assertEquals("Помилковий тап не має змінювати позицію літери в ряду",
                wrongTileInitialIndex, pool.indexOfChild(wrongTile));
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(wrongTile);
        mainLooper.idleFor(Duration.ofMillis(500L));
        assertEquals("Повторний помилковий тап теж зберігає початкову позицію літери",
                wrongTileInitialIndex, pool.indexOfChild(wrongTile));
        assertNotNull("Після 2 помилок має стартувати activeHintAnim",
                ReflectionHelpers.getField(activity, "activeHintAnim"));

        // Ставимо першу правильну літеру та клікаємо по заповненому слоту
        TextView firstTile = UiTestSupport.findFirstTextViewWithText(pool, String.valueOf(target.charAt(0)), true);
        assertNotNull(firstTile);
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(firstTile);

        LinearLayout slots = activity.findViewById(R.id.slotsContainer);
        TextView firstSlot = (TextView) slots.getChildAt(0);
        assertEquals(String.valueOf(target.charAt(0)), firstSlot.getText().toString());
        firstSlot.performClick();
    }

    @Test
    public void recreatePreservesRoundAndWordIndexWithoutReplayingInitialTutorial() {
        List<WordTask> round3Words = LevelRepository.getWordsForRound(3);
        try (ActivityScenario<WordBuilderActivity> scenario = ActivityScenario.launch(WordBuilderActivity.class)) {
            scenario.onActivity(activity -> {
                mainLooper.idle();
                activity.findViewById(R.id.pillRound3).performClick();
                mainLooper.idle();
            });
            scenario.moveToState(Lifecycle.State.STARTED);
            scenario.moveToState(Lifecycle.State.RESUMED);
            scenario.onActivity(activity -> {
                mainLooper.idle();
                completeCurrentWordByTapping(activity, round3Words.get(0).getTargetWord());
                activity.findViewById(R.id.btnNextWord).performClick();
                mainLooper.idle();
            });
            scenario.moveToState(Lifecycle.State.STARTED);
            scenario.moveToState(Lifecycle.State.RESUMED);
            scenario.onActivity(activity -> {
                mainLooper.idle();
                completeCurrentWordByTapping(activity, round3Words.get(1).getTargetWord());
                activity.findViewById(R.id.btnNextWord).performClick();
                mainLooper.idle();
                assertEquals(3, (int) ReflectionHelpers.getField(activity, "currentRound"));
                assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));
            });

            ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
            shadowPool.notifyResourceLoaded(R.raw.prompt_word, true);
            shadowPool.clearPlayed();

            scenario.recreate();
            mainLooper.idleFor(Duration.ofMillis(600L));

            scenario.onActivity(activity -> {
                assertEquals("Після recreate() має зберегтися Раунд 3",
                        3, (int) ReflectionHelpers.getField(activity, "currentRound"));
                assertEquals("Після recreate() має зберегтися індекс слова 2",
                        2, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));
                assertFalse("Після recreate() isFirstWordLoad має бути false",
                        (boolean) ReflectionHelpers.getField(activity, "isFirstWordLoad"));
                LinearLayout slots = activity.findViewById(R.id.slotsContainer);
                assertEquals(round3Words.get(2).getTargetWord().length(), slots.getChildCount());
                TextView pill3 = activity.findViewById(R.id.pillRound3);
                TextView pill1 = activity.findViewById(R.id.pillRound1);
                assertEquals(ContextCompat.getColor(activity, R.color.white), pill3.getCurrentTextColor());
                assertEquals(ContextCompat.getColor(activity, R.color.text_navy), pill1.getCurrentTextColor());
            });
            assertFalse("Після recreate() довгий prompt_word не повинен програватися повторно",
                    shadowPool.wasResourcePlayed(R.raw.prompt_word));
        }
    }

    @Test
    public void corruptedSavedInstanceStateClampsWordIndexAndFallsBackFromDisabledOrInvalidRound() {
        List<WordTask> round2Words = LevelRepository.getWordsForRound(2);

        // Завеликий індекс слова у валідному раунді клемпиться до останнього слова
        Bundle tooLarge = new Bundle();
        tooLarge.putInt(WordBuilderActivity.STATE_ROUND, 2);
        tooLarge.putInt(WordBuilderActivity.STATE_WORD_INDEX, 999);
        controller = Robolectric.buildActivity(WordBuilderActivity.class).setup(tooLarge);
        mainLooper.idle();
        WordBuilderActivity activity = controller.get();
        assertEquals(2, (int) ReflectionHelpers.getField(activity, "currentRound"));
        assertEquals(round2Words.size() - 1, (int) ReflectionHelpers.getField(activity, "currentWordIndex"));
        assertFalse((boolean) ReflectionHelpers.getField(activity, "isFirstWordLoad"));
        UiTestSupport.destroyQuietly(controller);

        // Від'ємний індекс слова клемпиться до 0
        Bundle negative = new Bundle();
        negative.putInt(WordBuilderActivity.STATE_ROUND, 2);
        negative.putInt(WordBuilderActivity.STATE_WORD_INDEX, -5);
        controller = Robolectric.buildActivity(WordBuilderActivity.class).setup(negative);
        mainLooper.idle();
        assertEquals(2, (int) ReflectionHelpers.getField(controller.get(), "currentRound"));
        assertEquals(0, (int) ReflectionHelpers.getField(controller.get(), "currentWordIndex"));
        UiTestSupport.destroyQuietly(controller);

        // Вимкнений раунд робить фолбек на getFirstEnabledRound() зі словом 0
        ProgressManager pm = new ProgressManager(appContext);
        assertTrue(pm.setRoundEnabled(1, false));
        assertTrue(pm.setRoundEnabled(2, false));
        Bundle disabledRound = new Bundle();
        disabledRound.putInt(WordBuilderActivity.STATE_ROUND, 2);
        disabledRound.putInt(WordBuilderActivity.STATE_WORD_INDEX, 3);
        controller = Robolectric.buildActivity(WordBuilderActivity.class).setup(disabledRound);
        mainLooper.idle();
        assertEquals(3, (int) ReflectionHelpers.getField(controller.get(), "currentRound"));
        assertEquals(0, (int) ReflectionHelpers.getField(controller.get(), "currentWordIndex"));
        UiTestSupport.destroyQuietly(controller);

        // Неіснуючий номер раунду робить фолбек на getFirstEnabledRound()
        Bundle invalidRound = new Bundle();
        invalidRound.putInt(WordBuilderActivity.STATE_ROUND, 99);
        invalidRound.putInt(WordBuilderActivity.STATE_WORD_INDEX, 4);
        controller = Robolectric.buildActivity(WordBuilderActivity.class).setup(invalidRound);
        mainLooper.idle();
        assertEquals(3, (int) ReflectionHelpers.getField(controller.get(), "currentRound"));
        assertEquals(0, (int) ReflectionHelpers.getField(controller.get(), "currentWordIndex"));
    }

    @Test
    public void wordRevivalAnimationsSupportAllFiveModesAndParticleThemes() {
        View target = new View(appContext);
        target.setTag("custom_tag");
        String[] modes = {"WARM_HEARTS", "FLOAT_BUBBLES", "FLUTTER_FLY", "ZOOM_SPIN", "BOUNCE_JOY", null};
        long[] expectedDurations = {760L, 620L, 600L, 560L, 520L, 520L};

        for (int i = 0; i < modes.length; i++) {
            AnimatorSet set = JuicyTouchHelper.playWordRevivalAnimation(target, modes[i]);
            assertNotNull("Анімація має стартувати для режиму " + modes[i], set);
            assertEquals(expectedDurations[i], set.getDuration());
            assertEquals(set, target.getTag(R.id.tag_juicy_revival_anim));
            assertEquals("Зовнішній view.getTag() не має затиратися", "custom_tag", target.getTag());
            mainLooper.idleFor(Duration.ofMillis(expectedDurations[i] + 50L));
            assertNull("Після завершення тег має очищатися", target.getTag(R.id.tag_juicy_revival_anim));
        }

        // Перевірка cancelWordRevival та null-захисту
        AnimatorSet running = JuicyTouchHelper.playWordRevivalAnimation(target, "WARM_HEARTS");
        assertNotNull(running);
        JuicyTouchHelper.cancelWordRevival(target);
        assertNull(target.getTag(R.id.tag_juicy_revival_anim));
        assertEquals("custom_tag", target.getTag());
        assertNull(JuicyTouchHelper.playWordRevivalAnimation(null, "BOUNCE_JOY"));
        JuicyTouchHelper.cancelWordRevival(null);

        // Перевірка вибору тематики частинок у WordBuilderActivity за WordTask.getRevivalAnim()
        WordBuilderActivity activity = launchActivity();
        WordTask bubbleTask = new WordTask(1, "КИТ", "О", R.drawable.img_whale, R.raw.word_kyt, "animals", "FLOAT_BUBBLES");
        WordTask flutterTask = new WordTask(1, "ОСА", "И", R.drawable.img_wasp, R.raw.word_osa, "animals", "FLUTTER_FLY");
        WordTask forestTask = new WordTask(1, "ЛІС", "О", R.drawable.img_forest, R.raw.word_lis, "nature_food", "BOUNCE_JOY");
        WordTask bounceTask = new WordTask(1, "КІТ", "О", R.drawable.img_cat, R.raw.word_kit, "animals", "BOUNCE_JOY");

        assertEquals(ConfettiView.Theme.WATER_SPLASH,
                ReflectionHelpers.callInstanceMethod(activity, "pickThemeForWord",
                        ReflectionHelpers.ClassParameter.from(WordTask.class, bubbleTask)));
        assertEquals(ConfettiView.Theme.DANDELION_PUFFS,
                ReflectionHelpers.callInstanceMethod(activity, "pickThemeForWord",
                        ReflectionHelpers.ClassParameter.from(WordTask.class, flutterTask)));
        assertEquals(ConfettiView.Theme.DANDELION_PUFFS,
                ReflectionHelpers.callInstanceMethod(activity, "pickThemeForWord",
                        ReflectionHelpers.ClassParameter.from(WordTask.class, forestTask)));
        assertEquals(ConfettiView.Theme.RAINBOW_STARS,
                ReflectionHelpers.callInstanceMethod(activity, "pickThemeForWord",
                        ReflectionHelpers.ClassParameter.from(WordTask.class, bounceTask)));
    }

    @Test
    public void twoFingerReleaseAndMismatchedUpNeverDeadlockLetterTiles() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        WordTask firstWord = LevelRepository.getWordsForRound(1).get(0);
        String target = firstWord.getTargetWord();
        String firstLetter = String.valueOf(target.charAt(0));
        String secondLetter = String.valueOf(target.charAt(1));
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);

        TextView wrongTile = null;
        for (int i = 0; i < pool.getChildCount(); i++) {
            TextView cand = (TextView) pool.getChildAt(i);
            if (!firstLetter.equals(cand.getText().toString())) {
                wrongTile = cand;
                break;
            }
        }
        assertNotNull(wrongTile);

        // C1: 1-й палець відпускається через ACTION_POINTER_UP, 2-й через ACTION_UP -> без deadlock
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTwoFingerPrimaryLiftFirst(wrongTile, 0f, 0f);
        assertEquals("activeDragPointerId має скидатися після ACTION_POINTER_UP + ACTION_UP",
                MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activeDragPointerId"));

        // C1: 2-й палець відпускається першим, потім 1-й завершує вибір правильної літери
        TextView firstTile = UiTestSupport.findFirstTextViewWithText(pool, firstLetter, true);
        assertNotNull(firstTile);
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTwoFingerSecondaryLiftFirst(firstTile, 0f, 0f);
        LinearLayout slots = activity.findViewById(R.id.slotsContainer);
        assertEquals(firstLetter, ((TextView) slots.getChildAt(0)).getText().toString());
        assertEquals(MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activeDragPointerId"));

        // C1: аномальний ACTION_UP від іншого pointerId без попереднього ACTION_POINTER_UP теж скидає стан
        TextView secondTile = UiTestSupport.findFirstTextViewWithText(pool, secondLetter, true);
        assertNotNull(secondTile);
        UiTestSupport.dispatchMismatchedUpWithoutPointerUp(secondTile);
        mainLooper.idleFor(Duration.ofMillis(250L));
        assertEquals(MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activeDragPointerId"));
        assertEquals(0f, secondTile.getTranslationX(), 0.01f);
        assertEquals(1f, secondTile.getScaleX(), 0.01f);

        // Після цього звичайний тап по наступній правильній літері працює без блокування
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(secondTile);
        assertEquals(secondLetter, ((TextView) slots.getChildAt(1)).getText().toString());
    }

    @Test
    public void actionCancelNeutrallyResetsTileWithoutScoringOrWrongAttempt() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        WordTask firstWord = LevelRepository.getWordsForRound(1).get(0);
        String firstLetter = String.valueOf(firstWord.getTargetWord().charAt(0));
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);
        TextView firstTile = UiTestSupport.findFirstTextViewWithText(pool, firstLetter, true);
        assertNotNull(firstTile);

        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        shadowPool.notifyResourceLoaded(R.raw.snd_snap, true);
        shadowPool.notifyResourceLoaded(R.raw.snd_wrong, true);
        shadowPool.clearPlayed();

        // C2: ACTION_CANCEL на правильній плитці не зараховує відповідь і не створює помилки
        UiTestSupport.dispatchDragAndCancel(firstTile, 65f, -40f);
        mainLooper.idleFor(Duration.ofMillis(250L));

        LinearLayout slots = activity.findViewById(R.id.slotsContainer);
        assertEquals("_", ((TextView) slots.getChildAt(0)).getText().toString());
        assertEquals(MotionEvent.INVALID_POINTER_ID,
                (int) ReflectionHelpers.getField(activity, "activeDragPointerId"));
        assertEquals(0, (int) ReflectionHelpers.getField(activity, "wrongAttemptsForCurrentSlot"));
        assertEquals(0, (int) ReflectionHelpers.getField(activity, "totalWrongAttemptsInWord"));
        assertNull(ReflectionHelpers.getField(activity, "activeHintAnim"));
        assertFalse("ACTION_CANCEL не має відтворювати snd_snap", shadowPool.wasResourcePlayed(R.raw.snd_snap));
        assertFalse("ACTION_CANCEL не має відтворювати snd_wrong", shadowPool.wasResourcePlayed(R.raw.snd_wrong));
        assertEquals(0f, firstTile.getTranslationX(), 0.01f);
        assertEquals(0f, firstTile.getTranslationY(), 0.01f);
        assertEquals(0f, firstTile.getRotation(), 0.01f);
        assertEquals(1f, firstTile.getScaleX(), 0.01f);
        assertEquals(1f, firstTile.getScaleY(), 0.01f);
        assertEquals(0f, firstTile.getTranslationZ(), 0.01f);
    }

    @Test
    public void actionDownClearsWrongEndActionAndContainersDisableSplitMotionAndDoubleHome() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        WordTask firstWord = LevelRepository.getWordsForRound(1).get(0);
        String firstLetter = String.valueOf(firstWord.getTargetWord().charAt(0));
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);
        TextView wrongTile = null;
        for (int i = 0; i < pool.getChildCount(); i++) {
            TextView cand = (TextView) pool.getChildAt(i);
            if (!firstLetter.equals(cand.getText().toString())) {
                wrongTile = cand;
                break;
            }
        }
        assertNotNull(wrongTile);

        // H6: швидкий ACTION_DOWN під час повернення помилкової плитки очищає withEndAction і не запускає shake
        mainLooper.idleFor(Duration.ofMillis(400L));
        UiTestSupport.dispatchTap(wrongTile);
        mainLooper.idleFor(Duration.ofMillis(60L));
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        MotionEvent cancel = MotionEvent.obtain(now, now + 300L, MotionEvent.ACTION_CANCEL, 10f, 10f, 0);
        try {
            wrongTile.dispatchTouchEvent(down);
            mainLooper.idleFor(Duration.ofMillis(260L));
            assertNull("Під час активного перетягування shake-аніматор не має стартувати",
                    wrongTile.getTag(R.id.tag_juicy_shake_anim));
            wrongTile.dispatchTouchEvent(cancel);
        } finally {
            down.recycle();
            cancel.recycle();
        }

        // H5: вкладені інтерактивні контейнери блокують splitMotionEvents
        assertFalse(((ViewGroup) activity.findViewById(R.id.slotsContainer)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.wordActionRow)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.lettersPoolContainer)).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.pillRound1).getParent()).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.btnHome).getParent()).isMotionEventSplittingEnabled());

        // H4: повторний клік по btnHome при isFinishing() ігнорується
        View btnHome = activity.findViewById(R.id.btnHome);
        btnHome.performClick();
        btnHome.performClick();
        Intent first = shadowOf(activity).getNextStartedActivity();
        assertNotNull(first);
        assertEquals(MainActivity.class.getName(), first.getComponent().getClassName());
        assertNull("Повторний клік по btnHome не повинен стартувати другу Activity",
                shadowOf(activity).getNextStartedActivity());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void letterTilesAreAccessibleClickableAndPerformClickPlacesLetter() {
        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);
        assertTrue(pool.getChildCount() >= 3);
        for (int i = 0; i < pool.getChildCount(); i++) {
            TextView tile = (TextView) pool.getChildAt(i);
            assertTrue("Плитка літери має бути clickable для a11y", tile.isClickable());
            assertTrue("Плитка літери має бути focusable для a11y", tile.isFocusable());
            assertEquals(activity.getString(R.string.a11y_letter_tile_fmt, tile.getText().toString()),
                    tile.getContentDescription());
        }

        String firstChar = String.valueOf(LevelRepository.getWordsForRound(1).get(0).getTargetWord().charAt(0));
        mainLooper.idleFor(Duration.ofMillis(400L));
        TextView matchingTile = UiTestSupport.findFirstTextViewWithText(pool, firstChar, true);
        assertNotNull(matchingTile);
        assertTrue(matchingTile.performClick());
        boolean[] filled = ReflectionHelpers.getField(activity, "slotFilled");
        assertTrue("Прямий performClick() має ставити літеру в перший слот", filled[0]);
    }

    @Test
    public void m3PreservesBubblePartyOnListenInterruptAndM5GuardsGenerationAndCombinesStreakConfetti() {
        ProgressManager pm = new ProgressManager(appContext);
        for (int i = 0; i < 4; i++) pm.addStar();
        // 2 поспіль без помилок -> наступне слово дасть 3-тю серію (streakMilestone) і 5-ту зірку (BubbleParty)
        pm.recordAttemptResult("МАМА", true);
        pm.recordAttemptResult("ТАТО", true);

        WordBuilderActivity activity = launchActivity();
        unlockIntroViaPauseResume();

        // M5: перевірка generation-лічильника (застаріле слово не перетирає нове в syllableArcsView)
        int genBefore = ReflectionHelpers.getField(activity, "wordGeneration");
        activity.findViewById(R.id.pillRound2).performClick();
        int genRound2 = ReflectionHelpers.getField(activity, "wordGeneration");
        assertTrue("Зміна раунду має збільшувати wordGeneration", genRound2 > genBefore);

        // Повертаємося в Раунд 1 та обираємо слово з тематикою WATER_SPLASH (КИТ) для перевірки адитивного конфеті
        activity.findViewById(R.id.pillRound1).performClick();
        List<WordTask> round1Words = LevelRepository.getWordsForRound(1);
        int waterIdx = -1;
        for (int i = 0; i < round1Words.size(); i++) {
            if ("FLOAT_BUBBLES".equals(round1Words.get(i).getRevivalAnim())) {
                waterIdx = i;
                break;
            }
        }
        assertTrue("У раунді 1 має бути слово з FLOAT_BUBBLES (WATER_SPLASH)", waterIdx >= 0);
        ReflectionHelpers.setField(activity, "currentWordIndex", waterIdx);
        ReflectionHelpers.callInstanceMethod(activity, "loadCurrentWord");
        unlockIntroViaPauseResume();

        WordTask waterTask = round1Words.get(waterIdx);
        completeCurrentWordByTapping(activity, waterTask.getTargetWord());
        assertEquals(5, pm.getStars());
        assertTrue(pm.isStreakMilestone());

        // M3: тап по «Послухай» під час переможної послідовності НЕ губить 5-зіркове BubbleParty
        activity.findViewById(R.id.btnListen).performClick();
        mainLooper.idleFor(Duration.ofMillis(60L));

        assertEquals("BubbleParty має стартувати попри переривання через btnListen",
                View.VISIBLE, activity.findViewById(R.id.bubblePartyView).getVisibility());

        // M5: при streakMilestone ConfettiView містить частинки ОБОХ тем (WATER_SPLASH + RAINBOW_STARS)
        ConfettiView confetti = activity.findViewById(R.id.confettiView);
        List<?> particles = ReflectionHelpers.getField(confetti, "particles");
        assertNotNull(particles);
        boolean hasWater = false;
        boolean hasStars = false;
        for (Object p : particles) {
            ConfettiView.Theme t = ReflectionHelpers.getField(p, "theme");
            if (t == ConfettiView.Theme.WATER_SPLASH) hasWater = true;
            if (t == ConfettiView.Theme.RAINBOW_STARS) hasStars = true;
        }
        assertTrue("Тематичний салют слова (WATER_SPLASH) не має стиратися", hasWater);
        assertTrue("Серійний салют (RAINBOW_STARS) має додаватися адитивно", hasStars);
    }

    private WordBuilderActivity launchActivity() {
        controller = Robolectric.buildActivity(WordBuilderActivity.class).setup();
        mainLooper.idle();
        return controller.get();
    }

    private void unlockIntroViaPauseResume() {
        controller.pause();
        controller.resume();
        mainLooper.idle();
    }

    private void completeCurrentWordByTapping(WordBuilderActivity activity, String targetWord) {
        LinearLayout pool = activity.findViewById(R.id.lettersPoolContainer);
        for (int i = 0; i < targetWord.length(); i++) {
            // Просуваємо годинник > 340 мс для проходження анти-спаму handleTileTap
            mainLooper.idleFor(Duration.ofMillis(400L));
            String needed = String.valueOf(targetWord.charAt(i));
            TextView tile = UiTestSupport.findFirstTextViewWithText(pool, needed, true);
            assertNotNull("Не знайдено активну плашку для літери " + needed, tile);
            UiTestSupport.dispatchTap(tile);
        }
    }
}
