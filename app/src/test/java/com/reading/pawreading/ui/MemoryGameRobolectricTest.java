package com.reading.pawreading.ui;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.MemoryAudioDirector;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.MemoryPreferences;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.MemoryCard;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.view.MemoryCardView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric-тести для MemoryCardView (Рівень 3), MemoryGameActivity (Рівень 4),
 * MemorySettingsSectionHelper та MemoryAudioDirector (Рівень 2).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MemoryGameRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;

    @Before
    public void setUp() {
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = Shadows.shadowOf(Looper.getMainLooper());
        SoundManager.resetInstanceForTesting();
        ChildProfileStore.resetInstanceForTesting();
        new ProgressManager(appContext).resetAllProgress();
        new MemoryPreferences(appContext).setAutoSpeakOnReveal(false);
    }

    @After
    public void tearDown() {
        SoundManager.resetInstanceForTesting();
        ChildProfileStore.resetInstanceForTesting();
    }

    @Test
    public void memoryCardViewDrawsAllStatesWordLengthsAndHighlights() {
        WordTask[] tasks = {
                new WordTask(1, "КІТ", "О", R.drawable.img_cat, R.raw.word_kit),
                new WordTask(2, "МАМА", "О", R.drawable.img_mom, R.raw.word_mama),
                new WordTask(5, "МАШИНА", "О", R.drawable.img_car, R.raw.word_mashyna),
                new WordTask(4, "МАРІЧКА", "О", R.drawable.img_child, 0)
        };
        Bitmap bmp = Bitmap.createBitmap(220, 220, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        for (int i = 0; i < tasks.length; i++) {
            AtomicBoolean tapped = new AtomicBoolean(false);
            AtomicBoolean spoken = new AtomicBoolean(false);
            MemoryCard card = new MemoryCard(i, "w_" + i, tasks[i].getTargetWord(), MemoryCard.Kind.WORD, tasks[i]);
            MemoryCardView view = new MemoryCardView(appContext, card, () -> tapped.set(true), () -> spoken.set(true));

            view.measure(
                    View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, 200, 200);
            view.draw(canvas);
            assertEquals(View.GONE, view.getSpeakButton().getVisibility());

            card.setState(MemoryCard.State.OPEN);
            view.syncState();
            view.highlightCharRange(0, 1);
            view.draw(canvas);
            assertEquals(View.VISIBLE, view.getSpeakButton().getVisibility());

            view.performClick();
            view.getSpeakButton().performClick();
            assertTrue(tapped.get());
            assertTrue(spoken.get());

            view.clearHighlight();
            view.playMismatchWobble();
            view.playMatchBounce();
            card.setState(MemoryCard.State.MATCHED);
            view.syncState();
            view.draw(canvas);
            assertNotNull(view.getImageView());
        }

        MemoryCard imgCard = new MemoryCard(4, "i_0", "КІТ", MemoryCard.Kind.IMAGE, tasks[0]);
        MemoryCardView imgView = new MemoryCardView(appContext, imgCard, () -> {}, () -> {});
        imgCard.setState(MemoryCard.State.OPEN);
        imgView.syncState();
        assertEquals(View.VISIBLE, imgView.getImageView().getVisibility());
        assertEquals(View.GONE, imgView.getSpeakButton().getVisibility());
        bmp.recycle();
    }

    @Test
    public void memoryGameActivityFullRoundSixEightCardsAndAutoSpeak() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.addStar();
        pm.addStar();
        pm.addStar(); // 3 зірочки, щоб на 2-й парі (5-та зірочка) спрацювало BubbleParty

        new MemoryPreferences(appContext).setAutoSpeakOnReveal(true);

        ActivityController<MemoryGameActivity> controller =
                Robolectric.buildActivity(MemoryGameActivity.class).setup();
        mainLooper.idle();
        MemoryGameActivity activity = controller.get();

        List<MemoryCardView> views = activity.getCardViewsForTesting();
        assertEquals(6, views.size());

        Map<String, List<MemoryCardView>> byPair = new LinkedHashMap<>();
        for (MemoryCardView v : views) {
            byPair.computeIfAbsent(v.getCard().getPairId(), k -> new ArrayList<>()).add(v);
        }
        List<String> pairIds = new ArrayList<>(byPair.keySet());
        assertEquals(3, pairIds.size());

        // Незбіг + пауза
        MemoryCardView firstWord = findKind(byPair.get(pairIds.get(0)), MemoryCard.Kind.WORD);
        MemoryCardView secondImg = findKind(byPair.get(pairIds.get(1)), MemoryCard.Kind.IMAGE);
        firstWord.performClick();
        mainLooper.idleFor(Duration.ofMillis(260L));
        secondImg.performClick();
        mainLooper.idleFor(Duration.ofMillis(1600L));

        // Збираємо всі 3 пари (+3 зірочки)
        for (String pid : pairIds) {
            MemoryCardView w = findKind(byPair.get(pid), MemoryCard.Kind.WORD);
            MemoryCardView im = findKind(byPair.get(pid), MemoryCard.Kind.IMAGE);
            w.performClick();
            mainLooper.idleFor(Duration.ofMillis(220L));
            w.getSpeakButton().performClick();
            mainLooper.idleFor(Duration.ofMillis(220L));
            im.performClick();
            mainLooper.idleFor(Duration.ofMillis(7500L));
        }

        assertEquals(6, pm.getStars());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.memoryWinOverlay).getVisibility());

        // «Ще раз!» + перемикач 8 карток + Тося + збереження стану
        activity.findViewById(R.id.btnMemoryReplay).performClick();
        mainLooper.idle();
        assertEquals(View.GONE, activity.findViewById(R.id.memoryWinOverlay).getVisibility());

        activity.findViewById(R.id.btnMemorySize8).performClick();
        mainLooper.idle();
        assertEquals(8, activity.getCardViewsForTesting().size());

        activity.findViewById(R.id.ivPuppyHelper).performClick();
        Bundle saved = new Bundle();
        controller.saveInstanceState(saved);
        assertEquals(4, saved.getInt(MemoryGameActivity.STATE_PAIR_COUNT));

        activity.findViewById(R.id.btnHome).performClick();
        assertTrue(activity.isFinishing());
        controller.pause().stop().destroy();
    }

    @Test
    @Config(qualifiers = "land")
    public void memoryGameActivityLandscapeAndParentDashboardMemoryToggleWork() {
        ActivityController<MemoryGameActivity> memCtrl =
                Robolectric.buildActivity(MemoryGameActivity.class).setup();
        mainLooper.idle();
        assertEquals(6, memCtrl.get().getCardViewsForTesting().size());
        memCtrl.pause().stop().destroy();

        ActivityController<ParentDashboardActivity> dashCtrl =
                Robolectric.buildActivity(ParentDashboardActivity.class).setup();
        mainLooper.idle();
        ParentDashboardActivity dash = dashCtrl.get();
        View toggle = dash.findViewById(R.id.btnToggleMemoryAutoSpeak);
        assertNotNull(toggle);
        MemoryPreferences prefs = new MemoryPreferences(appContext);
        assertFalse(prefs.isAutoSpeakOnReveal());
        toggle.performClick();
        assertTrue(prefs.isAutoSpeakOnReveal());
        toggle.performClick();
        assertFalse(prefs.isAutoSpeakOnReveal());
        dashCtrl.pause().stop().destroy();
    }

    @Test
    public void memoryAudioDirectorSupportsCustomChildWordAndStandardWord() {
        SoundManager sm = SoundManager.getInstance(appContext);
        sm.setMuted(true);
        ChildProfileStore cs = ChildProfileStore.getInstance(appContext);
        cs.saveProfile("МАРІЧКА", ChildProfileStore.SPEECH_MODE_SYLLABLES);
        WordTask custom = null;
        for (WordTask t : cs.getEffectiveAllWordTasks()) {
            if (ChildProfileStore.isCustomChildTask(t)) {
                custom = t;
                break;
            }
        }
        assertNotNull(custom);

        MemoryAudioDirector.speakWordWhole(sm, custom, ChildProfileStore.SPEECH_MODE_SYLLABLES);
        AtomicBoolean cleared = new AtomicBoolean(false);
        MemoryAudioDirector.speakWordReading(
                sm, custom, ChildProfileStore.SPEECH_MODE_SYLLABLES, true,
                (s, e) -> {}, () -> cleared.set(true), () -> false);
        mainLooper.idleFor(Duration.ofMillis(3000L));
        assertTrue(cleared.get());

        AtomicBoolean done = new AtomicBoolean(false);
        MemoryAudioDirector.playMatchCelebration(
                sm, custom, ChildProfileStore.SPEECH_MODE_SYLLABLES, true, () -> false, () -> done.set(true));
        mainLooper.idleFor(Duration.ofMillis(4000L));
        assertTrue(done.get());

        WordTask std = LevelRepository.getAllWordTasks().get(0);
        MemoryAudioDirector.speakWordWhole(sm, std, ChildProfileStore.SPEECH_MODE_AUTO);
        MemoryAudioDirector.speakWordReading(sm, std, ChildProfileStore.SPEECH_MODE_AUTO, false, (s, e) -> {}, () -> {}, () -> false);
    }

    private static MemoryCardView findKind(List<MemoryCardView> list, MemoryCard.Kind kind) {
        for (MemoryCardView v : list) {
            if (v.getCard().getKind() == kind) return v;
        }
        throw new AssertionError("Missing card kind: " + kind);
    }
}
