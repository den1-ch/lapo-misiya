package com.reading.pawreading.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric-тести Рівня 1 для {@link KeyValueStore.SharedPreferencesStore}
 * та конструктора {@link ProgressManager#ProgressManager(Context)} поверх реальних {@link SharedPreferences}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ProgressManagerRobolectricTest {

    private Context appContext;

    @Before
    public void setUp() {
        appContext = ApplicationProvider.getApplicationContext();
    }

    @Test
    public void sharedPreferencesStoreRoundTripsIntBooleanStringSetAndClear() {
        SharedPreferences prefs = appContext.getSharedPreferences(
                "paw_reading_kv_store_test", Context.MODE_PRIVATE
        );
        KeyValueStore.SharedPreferencesStore store = new KeyValueStore.SharedPreferencesStore(prefs);

        // Дефолтні значення для відсутніх ключів
        assertEquals(7, store.getInt("missing_int", 7));
        assertTrue(store.getBoolean("missing_bool_true", true));
        assertFalse(store.getBoolean("missing_bool_false", false));
        assertTrue(store.getStringSet("missing_set").isEmpty());

        // Запис і читання int / boolean
        store.putInt("total_stars", 12);
        store.putBoolean("round_enabled_1", false);
        assertEquals(12, store.getInt("total_stars", 0));
        assertFalse(store.getBoolean("round_enabled_1", true));

        // Запис і читання Set<String> + захисне копіювання (мутація зовнішнього набору не псує сховище)
        Set<String> source = new HashSet<>(Arrays.asList("КІТ", "МАМА"));
        store.putStringSet("unlocked_words", source);
        source.add("СОНЦЕ");

        Set<String> loaded = store.getStringSet("unlocked_words");
        assertEquals(new HashSet<>(Arrays.asList("КІТ", "МАМА")), loaded);
        loaded.add("ПЕС");
        assertEquals(
                "Мутація повернутого Set не повинна змінювати збережені SharedPreferences",
                new HashSet<>(Arrays.asList("КІТ", "МАМА")),
                store.getStringSet("unlocked_words")
        );

        // Повне очищення clear()
        store.clear();
        assertEquals(0, store.getInt("total_stars", 0));
        assertTrue(store.getBoolean("round_enabled_1", true));
        assertTrue(store.getStringSet("unlocked_words").isEmpty());
    }

    @Test
    public void contextConstructorPersistsProgressAcrossFreshManagerInstances() {
        ProgressManager writer = new ProgressManager(appContext);
        writer.addStar();
        writer.addStar();
        writer.addStar();
        writer.recordAttemptResult("КІТ", true);
        writer.recordAttemptResult("ТАТО", true);
        writer.recordAttemptResult("СОВА", false);
        writer.unlockWordSticker("КІТ");
        writer.unlockWordSticker("МАМА");
        assertTrue(writer.setRoundEnabled(1, false));

        // Новий екземпляр ProgressManager(Context) читає той самий файл SharedPreferences
        ProgressManager reader = new ProgressManager(appContext);
        assertEquals(3, reader.getStars());
        assertEquals(0, reader.getCurrentStreak());
        assertEquals(2, reader.getBestStreak());
        assertEquals(2, reader.getUnlockedWordsCount());
        assertTrue(reader.isWordUnlocked("КІТ"));
        assertTrue(reader.isWordUnlocked("МАМА"));
        assertEquals(Arrays.asList("КІТ", "ТАТО"), reader.getMasteredItems());
        assertEquals(Collections.singletonList("СОВА"), reader.getPracticeItems());
        assertFalse(reader.isRoundEnabled(1));
        assertEquals(2, reader.getFirstEnabledRound());
    }

    @Test
    public void contextConstructorResetAllProgressClearsPersistedSharedPreferences() {
        ProgressManager first = new ProgressManager(appContext);
        first.addStar();
        first.recordAttemptResult("ЛЕВ", true);
        first.unlockWordSticker("ЛЕВ");
        assertTrue(first.setRoundEnabled(1, false));

        first.resetAllProgress();

        ProgressManager afterReset = new ProgressManager(appContext);
        assertEquals(0, afterReset.getStars());
        assertEquals(0, afterReset.getCurrentStreak());
        assertEquals(0, afterReset.getBestStreak());
        assertEquals(0, afterReset.getUnlockedWordsCount());
        assertFalse(afterReset.isWordUnlocked("ЛЕВ"));
        assertTrue(afterReset.getMasteredItems().isEmpty());
        assertTrue(afterReset.getPracticeItems().isEmpty());
        assertTrue(afterReset.isRoundEnabled(1));
        assertEquals(1, afterReset.getFirstEnabledRound());
    }
}
