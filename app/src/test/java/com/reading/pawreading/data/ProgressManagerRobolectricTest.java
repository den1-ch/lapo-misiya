package com.reading.pawreading.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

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

    @Test
    public void l3RecordAttemptResultWritesAllFieldsInSingleSharedPreferencesBatch() {
        SharedPreferences delegate = appContext.getSharedPreferences(
                "paw_reading_batch_test", Context.MODE_PRIVATE
        );
        delegate.edit().clear().commit();
        AtomicInteger editCalls = new AtomicInteger();
        AtomicInteger applyCalls = new AtomicInteger();

        SharedPreferences countingPrefs = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> {
                    if ("edit".equals(method.getName())) {
                        editCalls.incrementAndGet();
                        SharedPreferences.Editor realEditor = delegate.edit();
                        return Proxy.newProxyInstance(
                                SharedPreferences.Editor.class.getClassLoader(),
                                new Class<?>[]{SharedPreferences.Editor.class},
                                (ep, em, ea) -> {
                                    if ("apply".equals(em.getName())) {
                                        applyCalls.incrementAndGet();
                                    }
                                    Object res = em.invoke(realEditor, ea);
                                    return res == realEditor ? ep : res;
                                }
                        );
                    }
                    return method.invoke(delegate, args);
                }
        );

        KeyValueStore.SharedPreferencesStore store = new KeyValueStore.SharedPreferencesStore(countingPrefs);
        ProgressManager pm = new ProgressManager(store);

        // Перша успішна спроба (оновлює current_streak, best_streak, mastered_items, practice_items) -> 1 edit / 1 apply
        pm.recordAttemptResult("КІТ", true);
        assertEquals("recordAttemptResult(true) має робити рівно 1 SharedPreferences.edit()", 1, editCalls.get());
        assertEquals("recordAttemptResult(true) має робити рівно 1 Editor.apply()", 1, applyCalls.get());
        assertEquals(1, pm.getCurrentStreak());
        assertEquals(1, pm.getBestStreak());
        assertEquals(Collections.singletonList("КІТ"), pm.getMasteredItems());

        // Помилкова спроба -> також рівно 1 edit / 1 apply
        editCalls.set(0);
        applyCalls.set(0);
        pm.recordAttemptResult("РИБА", false);
        assertEquals("recordAttemptResult(false) має робити рівно 1 SharedPreferences.edit()", 1, editCalls.get());
        assertEquals("recordAttemptResult(false) має робити рівно 1 Editor.apply()", 1, applyCalls.get());
        assertEquals(0, pm.getCurrentStreak());
        assertEquals(1, pm.getBestStreak());
        assertEquals(Collections.singletonList("РИБА"), pm.getPracticeItems());

        // Пряма перевірка putBoolean у BatchEditor (100% покриття SharedPreferencesStore)
        editCalls.set(0);
        applyCalls.set(0);
        store.editBatch(b -> b.putBoolean("round_enabled_3", false).putInt("total_stars", 4));
        assertEquals(1, editCalls.get());
        assertEquals(1, applyCalls.get());
        assertFalse(pm.isRoundEnabled(3));
        assertEquals(4, pm.getStars());
    }
}
