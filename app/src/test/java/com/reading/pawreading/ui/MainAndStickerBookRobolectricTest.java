package com.reading.pawreading.ui;

import android.animation.Animator;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.FamilyPhotoStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.AdventureValleyMapView;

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
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowSoundPool;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric smoke-тести Рівня 4 для {@link MainActivity} та {@link StickerBookActivity}:
 * життєвий цикл і адаптивні конфігурації ({@code portrait} / {@code land} / {@code sw600dp}),
 * Kids Policy (Батьківський шлюз перед {@link ParentDashboardActivity}),
 * перемикання атмосфери Долини, навігація й тематичні вкладки Альбому друзів.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MainAndStickerBookRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<MainActivity> mainController;
    private ActivityController<StickerBookActivity> stickerController;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(mainController);
        UiTestSupport.destroyQuietly(stickerController);
        mainController = null;
        stickerController = null;
        UiTestSupport.resetGlobalTestState();
    }

    @Test
    public void mainActivityPortraitRendersStatsCyclesTimeOpensParentGateAndLaunchesGames() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.addStar();
        pm.addStar();
        pm.addStar();
        pm.unlockWordSticker("МАМА");

        mainController = Robolectric.buildActivity(MainActivity.class).setup();
        mainLooper.idle();
        MainActivity activity = mainController.get();

        int totalStickers = LevelRepository.getAllWordTasks().size();
        assertEquals("3", ((TextView) activity.findViewById(R.id.tvMenuStars)).getText().toString());
        assertEquals(
                activity.getString(R.string.sticker_progress_fmt, 1, totalStickers),
                ((TextView) activity.findViewById(R.id.tvMenuStickers)).getText().toString()
        );

        // Клік по маскоту Тосі, кнопці музики (ON -> OFF -> ON) та цикл часу доби (Ранок -> День -> Вечір)
        activity.findViewById(R.id.ivMascotBadge).performClick();
        View btnMusic = activity.findViewById(R.id.btnHomeMusic);
        assertNotNull("Завжди видима кнопка музики має бути у верхній панелі", btnMusic);
        assertEquals(activity.getString(R.string.btn_home_music_on_desc), btnMusic.getContentDescription());
        btnMusic.performClick();
        assertEquals(activity.getString(R.string.btn_home_music_off_desc), btnMusic.getContentDescription());
        btnMusic.performClick();
        assertEquals(activity.getString(R.string.btn_home_music_on_desc), btnMusic.getContentDescription());

        // При глобальному Mute з Батьківського куточка кнопка показує стан приглушення і не перемикає збережений прапорець
        SoundManager.getInstance(appContext).setMuted(true);
        mainController.pause().resume();
        assertEquals(activity.getString(R.string.btn_home_music_muted_desc), btnMusic.getContentDescription());
        btnMusic.performClick();
        assertEquals(activity.getString(R.string.btn_home_music_muted_desc), btnMusic.getContentDescription());
        SoundManager.getInstance(appContext).setMuted(false);
        mainController.pause().resume();
        assertEquals(activity.getString(R.string.btn_home_music_on_desc), btnMusic.getContentDescription());

        AdventureValleyMapView mapView = activity.findViewById(R.id.valleyMapView);
        TextView pillTime = activity.findViewById(R.id.pillTimeOfDay);
        TextView tvTitle = activity.findViewById(R.id.tvAppTitle);
        for (int i = 0; i < 3; i++) {
            pillTime.performClick();
            assertEquals(mapView.getTimeBadgeLabel(), pillTime.getText().toString());
            if (mapView.isEveningMode()) {
                assertEquals(Color.WHITE, tvTitle.getCurrentTextColor());
            }
        }

        // Kids Policy: кнопка Батьківського куточка відкриває AdultMathGateDialog, а не зовнішній URL / Dashboard напряму
        activity.findViewById(R.id.btnParentGate).performClick();
        Dialog gateDialog = ShadowDialog.getLatestDialog();
        assertNotNull("Має відкритися AdultMathGateDialog", gateDialog);
        assertTrue(gateDialog.isShowing());
        assertNull("Без розв'язання шлюзу Activity не запускається",
                shadowOf(activity).getNextStartedActivity());
        gateDialog.dismiss();

        // Навігація по картці гри «Повітряні кульки» + захист від подвійного кліку (isLaunching)
        activity.findViewById(R.id.cardBalloons).performClick();
        activity.findViewById(R.id.cardWords).performClick();
        mainLooper.idleFor(Duration.ofMillis(160L));
        Intent launched = shadowOf(activity).getNextStartedActivity();
        assertNotNull(launched);
        assertEquals(BalloonPopActivity.class.getName(), launched.getComponent().getClassName());
        assertNull("Повторний швидкий клік не повинен запускати другу Activity",
                shadowOf(activity).getNextStartedActivity());

        // Після повернення (onResume) захист isLaunching скидається і запуск іншої гри працює
        mainController.pause().resume();
        activity.findViewById(R.id.cardWords).performClick();
        mainLooper.idleFor(Duration.ofMillis(160L));
        Intent secondLaunch = shadowOf(activity).getNextStartedActivity();
        assertNotNull(secondLaunch);
        assertEquals(WordBuilderActivity.class.getName(), secondLaunch.getComponent().getClassName());

        mainController.pause().resume();
        activity.findViewById(R.id.cardMemory).performClick();
        mainLooper.idleFor(Duration.ofMillis(160L));
        Intent memoryLaunch = shadowOf(activity).getNextStartedActivity();
        assertNotNull(memoryLaunch);
        assertEquals(MemoryGameActivity.class.getName(), memoryLaunch.getComponent().getClassName());

        mainController.pause().stop().destroy();
    }

    @Test
    @Config(qualifiers = "land")
    public void mainAndStickerBookWorkInLandscapeConfiguration() {
        mainController = Robolectric.buildActivity(MainActivity.class).setup();
        mainLooper.idle();
        MainActivity main = mainController.get();
        assertNotNull(main.findViewById(R.id.btnHomeMusic));
        assertNotNull(main.findViewById(R.id.cardSyllables));
        assertNotNull(main.findViewById(R.id.cardMemory));
        assertNotNull(main.findViewById(R.id.cardWords));
        mainController.pause().stop().destroy();

        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup();
        mainLooper.idle();
        StickerBookActivity sticker = stickerController.get();
        assertEquals("У landscape очікується 5 колонок сітки наклейок",
                5, sticker.getResources().getInteger(R.integer.sticker_grid_columns));
        stickerController.pause().stop().destroy();
    }

    @Test
    @Config(qualifiers = "sw600dp")
    public void mainAndStickerBookWorkInTabletSw600dpConfiguration() {
        mainController = Robolectric.buildActivity(MainActivity.class).setup();
        mainLooper.idle();
        MainActivity main = mainController.get();
        assertNotNull(main.findViewById(R.id.btnHomeMusic));
        assertNotNull(main.findViewById(R.id.cardTrain));
        assertNotNull(main.findViewById(R.id.cardStickerBook));
        mainController.pause().stop().destroy();

        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup();
        mainLooper.idle();
        StickerBookActivity sticker = stickerController.get();
        assertEquals("На планшеті sw600dp очікується 4 колонки сітки наклейок",
                4, sticker.getResources().getInteger(R.integer.sticker_grid_columns));
        stickerController.pause().stop().destroy();
    }

    @Test
    public void stickerBookRendersUnlockedAndLockedCardsSwitchesThemeTabsAndReturnsHome() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.unlockWordSticker("МАМА");

        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup();
        mainLooper.idleFor(Duration.ofMillis(350L));
        StickerBookActivity activity = stickerController.get();

        assertEquals(3, activity.getResources().getInteger(R.integer.sticker_grid_columns));
        int totalWords = LevelRepository.getAllWordTasks().size();
        assertEquals(
                activity.getString(R.string.sticker_progress_fmt, 1, totalWords),
                ((TextView) activity.findViewById(R.id.tvStickerCount)).getText().toString()
        );

        LinearLayout rows = activity.findViewById(R.id.stickersRowsContainer);
        TextView unlockedLabel = UiTestSupport.findFirstTextViewWithText(rows, "МАМА", false);
        assertNotNull("Розблоковане слово має показувати підпис МАМА", unlockedLabel);
        ((View) unlockedLabel.getParent()).performClick();

        TextView lockedLabel = UiTestSupport.findFirstTextViewWithText(rows, "? ? ?", false);
        assertNotNull("Заблокована наклейка має показувати ? ? ?", lockedLabel);
        ((View) lockedLabel.getParent()).performClick();

        // Перемикаємося на вкладку теми «Родина і дім»
        LevelRepository.ThemeInfo familyTheme = LevelRepository.getThemes().get(2);
        TextView themeChip = null;
        for (TextView tv : UiTestSupport.collectTextViews(rows)) {
            if (tv.getText() != null && tv.getText().toString().contains(familyTheme.title)) {
                themeChip = tv;
                break;
            }
        }
        assertNotNull("Має існувати чіп теми " + familyTheme.title, themeChip);
        themeChip.performClick();
        mainLooper.idle();
        assertNotNull("У вкладці Родина і дім МАМА лишається розблокованою",
                UiTestSupport.findFirstTextViewWithText(rows, "МАМА", false));

        activity.findViewById(R.id.btnListen).performClick();
        View btnHome = activity.findViewById(R.id.btnHome);
        assertEquals(activity.getString(R.string.btn_home_desc), btnHome.getContentDescription());
        btnHome.performClick();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void stickerBookRecreatePreservesActiveThemeWithoutReplayingPrompt() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.unlockWordSticker("МАМА");
        LevelRepository.ThemeInfo familyTheme = LevelRepository.getThemes().get(2);

        try (ActivityScenario<StickerBookActivity> scenario = ActivityScenario.launch(StickerBookActivity.class)) {
            scenario.onActivity(activity -> {
                mainLooper.idleFor(Duration.ofMillis(350L));
                LinearLayout rows = activity.findViewById(R.id.stickersRowsContainer);
                TextView themeChip = null;
                for (TextView tv : UiTestSupport.collectTextViews(rows)) {
                    if (tv.getText() != null && tv.getText().toString().contains(familyTheme.title)) {
                        themeChip = tv;
                        break;
                    }
                }
                assertNotNull(themeChip);
                themeChip.performClick();
                mainLooper.idle();
                assertEquals(familyTheme.id, ReflectionHelpers.getField(activity, "activeThemeId"));
            });

            ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
            shadowPool.notifyResourceLoaded(R.raw.prompt_stickers, true);
            shadowPool.clearPlayed();

            scenario.recreate();
            mainLooper.idleFor(Duration.ofMillis(450L));

            scenario.onActivity(activity -> {
                assertEquals("Після recreate() має зберегтися активна тема " + familyTheme.id,
                        familyTheme.id, ReflectionHelpers.getField(activity, "activeThemeId"));
                LinearLayout rows = activity.findViewById(R.id.stickersRowsContainer);
                int expectedRows = 1 + (int) Math.ceil(LevelRepository.getWordsForTheme(familyTheme.id).size() / 3.0);
                assertEquals("Сітка має показувати лише слова вибраної теми", expectedRows, rows.getChildCount());
                assertNotNull(UiTestSupport.findFirstTextViewWithText(rows, "МАМА", false));
            });
            assertFalse("Після recreate() prompt_stickers не повинен програватися повторно",
                    shadowPool.wasResourcePlayed(R.raw.prompt_stickers));
        }
    }

    @Test
    public void stickerBookCorruptedSavedInstanceStateFallsBackToAllThemeAndClampsBaseHelpers() {
        // Порожній рядок теми -> фолбек на "all"
        Bundle emptyTheme = new Bundle();
        emptyTheme.putString(StickerBookActivity.STATE_ACTIVE_THEME, "");
        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup(emptyTheme);
        mainLooper.idle();
        assertEquals("all", ReflectionHelpers.getField(stickerController.get(), "activeThemeId"));
        UiTestSupport.destroyQuietly(stickerController);

        // Відсутній (null) рядок теми -> фолбек на "all"
        Bundle nullTheme = new Bundle();
        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup(nullTheme);
        mainLooper.idle();
        assertEquals("all", ReflectionHelpers.getField(stickerController.get(), "activeThemeId"));
        UiTestSupport.destroyQuietly(stickerController);

        // Невідома тема -> фолбек на "all"
        Bundle unknownTheme = new Bundle();
        unknownTheme.putString(StickerBookActivity.STATE_ACTIVE_THEME, "corrupted_unknown_theme");
        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup(unknownTheme);
        mainLooper.idle();
        assertEquals("all", ReflectionHelpers.getField(stickerController.get(), "activeThemeId"));
        UiTestSupport.destroyQuietly(stickerController);

        // Явний "all" -> лишається "all"
        Bundle explicitAll = new Bundle();
        explicitAll.putString(StickerBookActivity.STATE_ACTIVE_THEME, "all");
        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup(explicitAll);
        mainLooper.idle();
        assertEquals("all", ReflectionHelpers.getField(stickerController.get(), "activeThemeId"));

        // Граничні випадки спільних хелперів BaseChildActivity
        assertEquals(0, BaseChildActivity.restoreClampedIndex(null, BaseChildActivity.STATE_TASK_INDEX, 5));
        assertEquals(0, BaseChildActivity.restoreClampedIndex(explicitAll, BaseChildActivity.STATE_TASK_INDEX, 0));
        assertEquals(0, BaseChildActivity.clampIndex(5, 0));
        assertEquals(0, BaseChildActivity.clampIndex(-4, 5));
        assertEquals(4, BaseChildActivity.clampIndex(99, 5));
    }

    public static class NonRootChildActivity extends BaseChildActivity {
        @Override
        public boolean isTaskRoot() {
            return false;
        }
    }

    @Test
    public void parentGateAndStationLaunchMutuallyExcludeAndManifestUsesSingleTop() throws Exception {
        mainController = Robolectric.buildActivity(MainActivity.class).setup();
        mainLooper.idle();
        MainActivity activity = mainController.get();

        // H4: подвійний клік по btnParentGate відкриває лише один діалог
        View btnGate = activity.findViewById(R.id.btnParentGate);
        btnGate.performClick();
        btnGate.performClick();
        assertEquals("Подвійний тап по шлюзу не має відкривати два діалоги",
                1, ShadowDialog.getShownDialogs().size());
        Dialog gateDialog = ShadowDialog.getLatestDialog();
        assertNotNull(gateDialog);
        assertTrue(gateDialog.isShowing());

        // H4: поки відкрито шлюз, тапи по станції та зірочках заблоковані
        activity.findViewById(R.id.cardWords).performClick();
        activity.findViewById(R.id.starsPill).performClick();
        mainLooper.idleFor(Duration.ofMillis(200L));
        assertNull("Гра не має запускатися поверх відкритого батьківського шлюзу",
                shadowOf(activity).getNextStartedActivity());

        // Після закриття шлюзу запуск станції працює, а швидкий тап по шлюзу під час isLaunching блокується
        gateDialog.dismiss();
        activity.findViewById(R.id.cardBalloons).performClick();
        btnGate.performClick();
        assertEquals("Під час isLaunching діалог шлюзу не має відкриватися",
                1, ShadowDialog.getShownDialogs().size());
        mainLooper.idleFor(Duration.ofMillis(160L));
        Intent launched = shadowOf(activity).getNextStartedActivity();
        assertNotNull(launched);
        assertEquals(BalloonPopActivity.class.getName(), launched.getComponent().getClassName());

        // H5: верхня панель та контейнери карток MainActivity вимикають splitMotionEvents
        assertFalse(((ViewGroup) btnGate.getParent()).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.ivMascotBadge).getParent()).isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.cardSyllables).getParent()).isMotionEventSplittingEnabled());

        // H4: усі 7 дочірніх Activity мають android:launchMode="singleTop"
        PackageManager pm = appContext.getPackageManager();
        Class<?>[] childActivities = {
                SyllableBridgeActivity.class,
                BalloonPopActivity.class,
                SyllableTrainActivity.class,
                WordBuilderActivity.class,
                MemoryGameActivity.class,
                StickerBookActivity.class,
                ParentDashboardActivity.class
        };
        for (Class<?> cls : childActivities) {
            ActivityInfo info = pm.getActivityInfo(new ComponentName(appContext, cls), 0);
            assertEquals("Очікується singleTop для " + cls.getSimpleName(),
                    ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode);
        }

        mainController.pause().stop().destroy();
    }

    @Test
    public void stickerBookDisablesSplitMotionAndNonRootNavigateToHomeFinishesWithoutDuplicateStart() {
        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup();
        mainLooper.idle();
        StickerBookActivity activity = stickerController.get();

        // H5: контейнери й програмно створені рядки вимикають splitMotionEvents
        LinearLayout rows = activity.findViewById(R.id.stickersRowsContainer);
        assertFalse(rows.isMotionEventSplittingEnabled());
        assertFalse(((ViewGroup) activity.findViewById(R.id.btnHome).getParent()).isMotionEventSplittingEnabled());
        HorizontalScrollView tabsScroll = (HorizontalScrollView) rows.getChildAt(0);
        assertFalse(tabsScroll.isMotionEventSplittingEnabled());
        assertFalse("HorizontalScrollView чипів має не обрізати padding", tabsScroll.getClipToPadding());
        View tabsRow = tabsScroll.getChildAt(0);
        assertFalse(((ViewGroup) tabsRow).isMotionEventSplittingEnabled());
        int expectedSidePad = activity.getResources().getDimensionPixelSize(R.dimen.game_content_side_padding);
        assertEquals("Горизонтальний відступ чипів перенесено у padding внутрішнього контейнера",
                expectedSidePad, tabsRow.getPaddingLeft());
        assertEquals(expectedSidePad, tabsRow.getPaddingRight());
        assertTrue(rows.getChildCount() >= 2);
        for (int i = 1; i < rows.getChildCount(); i++) {
            assertFalse("Рядок наклейок #" + i + " має вимикати splitMotionEvents",
                    ((ViewGroup) rows.getChildAt(i)).isMotionEventSplittingEnabled());
        }

        // H4: подвійний клік по btnHome запускає перехід лише один раз
        View btnHome = activity.findViewById(R.id.btnHome);
        btnHome.performClick();
        btnHome.performClick();
        assertNotNull(shadowOf(activity).getNextStartedActivity());
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertTrue(activity.isFinishing());

        // H4: при !isTaskRoot() (типовий стек [MainActivity -> гра]) navigateToHome викликає лише finish()
        ActivityController<NonRootChildActivity> nonRootCtrl =
                Robolectric.buildActivity(NonRootChildActivity.class).create().start().resume();
        NonRootChildActivity nonRoot = nonRootCtrl.get();
        SoundManager sm = SoundManager.getInstance(appContext);
        nonRoot.navigateToHome(sm, true, MainActivity.class);
        nonRoot.navigateToHome(sm, false, MainActivity.class);
        assertTrue(nonRoot.isFinishing());
        assertNull("При !isTaskRoot() не має бути зайвого startActivity(CLEAR_TOP)",
                shadowOf(nonRoot).getNextStartedActivity());
        UiTestSupport.destroyQuietly(nonRootCtrl);
    }

    @Test
    public void pauseCancelsMainPendingCardLaunchAndStickerBookDelayedIntroPrompt() {
        // H1: згортання MainActivity протягом 130ms скасовує відкладений startActivity та скидає isLaunching
        mainController = Robolectric.buildActivity(MainActivity.class).setup();
        mainLooper.idle();
        UiTestSupport.enableDeterministicChoreographer();
        MainActivity main = mainController.get();

        main.findViewById(R.id.cardWords).performClick();
        assertTrue((boolean) ReflectionHelpers.getField(main, "isLaunching"));
        mainLooper.idleFor(Duration.ofMillis(50L));
        mainController.pause().stop();
        assertFalse("onPause()/onStop() має скидати isLaunching",
                (boolean) ReflectionHelpers.getField(main, "isLaunching"));
        mainLooper.idleFor(Duration.ofMillis(200L));
        assertNull("У фоні startActivity() не має викликатися після onPause()",
                shadowOf(main).getNextStartedActivity());

        // Після повернення запуск станції знову працює
        mainController.restart().start().resume();
        main.findViewById(R.id.cardWords).performClick();
        mainLooper.idleFor(Duration.ofMillis(160L));
        Intent launched = shadowOf(main).getNextStartedActivity();
        assertNotNull(launched);
        assertEquals(WordBuilderActivity.class.getName(), launched.getComponent().getClassName());
        UiTestSupport.destroyQuietly(mainController);
        mainController = null;
        ShadowChoreographer.reset();

        // H1: згортання StickerBookActivity протягом 300ms скасовує відкладений prompt_stickers
        ShadowSoundPool shadowPool = UiTestSupport.getShadowSoundPool(appContext);
        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup();
        shadowPool.notifyResourceLoaded(R.raw.prompt_stickers, true);
        shadowPool.clearPlayed();
        stickerController.pause();
        mainLooper.idleFor(Duration.ofMillis(500L));
        assertFalse("Після onPause() відкладений prompt_stickers не має грати у фоні",
                shadowPool.wasResourcePlayed(R.raw.prompt_stickers));
    }

    @Test
    public void l3MainActivityRecreatePersistsTimeOfDayAndHandlesCorruptedState() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            final AdventureValleyMapView.TimeOfDay[] expected = new AdventureValleyMapView.TimeOfDay[1];
            scenario.onActivity(activity -> {
                AdventureValleyMapView map = activity.findViewById(R.id.valleyMapView);
                AdventureValleyMapView.TimeOfDay initial = map.getTimeOfDay();
                activity.findViewById(R.id.pillTimeOfDay).performClick();
                expected[0] = map.getTimeOfDay();
                assertTrue("Клік по пігулці змінює час доби", expected[0] != initial);
            });

            scenario.recreate();
            scenario.onActivity(activity -> {
                AdventureValleyMapView map = activity.findViewById(R.id.valleyMapView);
                assertEquals("Після recreate() обраний вручну час доби має зберегтися",
                        expected[0], map.getTimeOfDay());
                TextView pill = activity.findViewById(R.id.pillTimeOfDay);
                assertEquals(map.getTimeBadgeLabel(), pill.getText().toString());
                pill.performClick();
                assertTrue("Після recreate() повторний клік по пігулці має перемикати час доби далі",
                        map.getTimeOfDay() != expected[0]);
            });
        }

        // Пошкоджене значення STATE_TIME_OF_DAY безпечно ігнорується
        Bundle bad = new Bundle();
        bad.putString(MainActivity.STATE_TIME_OF_DAY, "INVALID_MODE");
        mainController = Robolectric.buildActivity(MainActivity.class).setup(bad);
        assertNotNull(((AdventureValleyMapView) mainController.get().findViewById(R.id.valleyMapView)).getTimeOfDay());
    }

    @Test
    public void m1StickerBookCancelsWiggleAndRevivalAnimatorsAndJuicyReusesSprings() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.unlockWordSticker("МАМА");

        stickerController = Robolectric.buildActivity(StickerBookActivity.class).setup();
        mainLooper.idle();
        StickerBookActivity activity = stickerController.get();
        LinearLayout rows = activity.findViewById(R.id.stickersRowsContainer);

        // Клік по заблокованій наклейці запускає wiggle, а по відкритій — revival
        TextView lockedLabel = UiTestSupport.findFirstTextViewWithText(rows, "? ? ?", false);
        assertNotNull(lockedLabel);
        View lockedCard = (View) lockedLabel.getParent();
        lockedCard.performClick();
        List<Animator> wiggles = ReflectionHelpers.getField(activity, "activeWiggleAnims");
        assertEquals(1, wiggles.size());
        Animator activeWiggle = wiggles.get(0);
        assertTrue(activeWiggle.isRunning());

        TextView unlockedLabel = UiTestSupport.findFirstTextViewWithText(rows, "МАМА", false);
        assertNotNull(unlockedLabel);
        LinearLayout unlockedCard = (LinearLayout) unlockedLabel.getParent();
        unlockedCard.performClick();
        ImageView unlockedIcon = (ImageView) unlockedCard.getChildAt(0);
        Animator revival = (Animator) unlockedIcon.getTag(R.id.tag_juicy_revival_anim);
        assertNotNull(revival);
        assertTrue(revival.isRunning());

        // Перемикання вкладки (перед removeAllViews) скасовує всі активні аніматори
        LevelRepository.ThemeInfo familyTheme = LevelRepository.getThemes().get(2);
        TextView themeChip = null;
        for (TextView tv : UiTestSupport.collectTextViews(rows)) {
            if (tv.getText() != null && tv.getText().toString().contains(familyTheme.title)) {
                themeChip = tv;
                break;
            }
        }
        assertNotNull(themeChip);
        themeChip.performClick();
        assertFalse("Перемикання вкладки має скасовувати wiggle", activeWiggle.isRunning());
        assertFalse("Перемикання вкладки має скасовувати revival", revival.isRunning());

        // Перевикористання пружин у JuicyTouchHelper та очищення при detach без затирання custom tag
        View probe = new View(activity);
        probe.setTag("keep_me");
        rows.addView(probe);
        JuicyTouchHelper.attach(probe);
        Object springPair1 = probe.getTag(R.id.tag_juicy_springs);
        assertNotNull(springPair1);
        JuicyTouchHelper.bounceJoyfully(probe);
        assertEquals("bounceJoyfully має перевикористовувати ту саму пару пружин",
                springPair1, probe.getTag(R.id.tag_juicy_springs));
        assertEquals("Зовнішній getTag() не повинен змінюватися", "keep_me", probe.getTag());

        Animator probeRevival = JuicyTouchHelper.playWordRevivalAnimation(probe, "WARM_HEARTS");
        assertNotNull(probeRevival);
        assertTrue(probeRevival.isRunning());
        rows.removeView(probe);
        assertFalse("onViewDetachedFromWindow має скасовувати аніматори JuicyTouchHelper",
                probeRevival.isRunning());
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void m2BindCharacterImageLoadsColdCustomPhotoAsynchronouslyWithoutMainThreadDecode() throws Exception {
        File tmpDir = Files.createTempDirectory("paw_base_bind_test").toFile();
        try {
            File png = new File(tmpDir, "dad.png");
            Bitmap bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            new Canvas(bmp).drawColor(Color.BLUE);
            try (FileOutputStream fos = new FileOutputStream(png)) {
                assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, fos));
            } finally {
                bmp.recycle();
            }

            FamilyPhotoStore seed = FamilyPhotoStore.getInstance(appContext);
            assertTrue(seed.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(png)));

            // Скидаємо singleton -> фото є на диску, RAM-кеш холодний
            ReflectionHelpers.callStaticMethod(FamilyPhotoStore.class, "resetInstanceForTesting");
            FamilyPhotoStore coldStore = FamilyPhotoStore.getInstance(appContext);
            assertNull(coldStore.getCachedBitmap(FamilyPhotoStore.KEY_DAD));

            mainController = Robolectric.buildActivity(MainActivity.class).setup();
            MainActivity activity = mainController.get();
            ImageView iv = new ImageView(activity);

            // На холодному кеші bindCharacterImage одразу ставить ілюстрацію і НЕ декодує синхронно на Main Thread
            activity.bindCharacterImage(iv, R.drawable.img_dad);
            assertFalse("До завершення фонового I/O показується дефолтна ілюстрація",
                    iv.getDrawable() instanceof BitmapDrawable);

            ExecutorService ioExec = ReflectionHelpers.getField(coldStore, "ioExecutor");
            assertNotNull(ioExec);
            ioExec.submit(() -> {}).get(5, TimeUnit.SECONDS);
            mainLooper.idle();

            assertTrue("Після фонового декодування ImageView має показати сімейне фото",
                    iv.getDrawable() instanceof BitmapDrawable);
            assertNotNull(coldStore.getCachedBitmap(FamilyPhotoStore.KEY_DAD));

            // Повторна прив'язка на теплому кеші миттєво бере Bitmap синхронно
            ImageView warmIv = new ImageView(activity);
            activity.bindCharacterImage(warmIv, R.drawable.img_dad);
            assertTrue(warmIv.getDrawable() instanceof BitmapDrawable);

            // Несімейний drawable скидає тег і ставить звичайний ресурс
            activity.bindCharacterImage(warmIv, R.drawable.img_cat);
            assertNull(warmIv.getTag(R.id.tag_character_photo_bind));
            assertFalse(warmIv.getDrawable() instanceof BitmapDrawable);
        } finally {
            FamilyPhotoStore.getInstance(appContext).deleteAllPhotos();
            File[] files = tmpDir.listFiles();
            if (files != null) for (File f : files) f.delete();
            tmpDir.delete();
        }
    }
}
