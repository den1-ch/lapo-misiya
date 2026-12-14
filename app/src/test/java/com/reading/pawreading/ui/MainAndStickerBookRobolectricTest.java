package com.reading.pawreading.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.ui.view.AdventureValleyMapView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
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

        // Клік по маскоту Тосі та цикл часу доби (Ранок -> День -> Вечір)
        activity.findViewById(R.id.ivMascotBadge).performClick();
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

        mainController.pause().stop().destroy();
    }

    @Test
    @Config(qualifiers = "land")
    public void mainAndStickerBookWorkInLandscapeConfiguration() {
        mainController = Robolectric.buildActivity(MainActivity.class).setup();
        mainLooper.idle();
        MainActivity main = mainController.get();
        assertNotNull(main.findViewById(R.id.cardSyllables));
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
}
