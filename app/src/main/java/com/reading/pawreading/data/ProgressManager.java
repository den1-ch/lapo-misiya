package com.reading.pawreading.data;

import android.content.Context;

import com.reading.pawreading.data.model.WordTask;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Уніфікований менеджер прогресу (100% паритет Android Java ↔ iPadOS TypeScript):
 * - зірочки та перевірка BubbleParty (кожні 5 зірочок)
 * - серії безпомилкових відповідей (Streaks: салют кожні 3 поспіль, тихе скидання при помилці)
 * - відкриті наліпки в «Альбомі друзів» та прогрес за тематичними колекціями
 * - динамічні активні раунди (1..N) із захистом від вимкнення останнього активного раунду!
 */
public class ProgressManager {

    private static final String PREFS_NAME = "paw_reading_progress";
    private static final String KEY_STARS = "total_stars";
    private static final String KEY_CURRENT_STREAK = "current_streak";
    private static final String KEY_BEST_STREAK = "best_streak";
    private static final String KEY_UNLOCKED_WORDS = "unlocked_words";
    private static final String KEY_MASTERED_ITEMS = "mastered_items";
    private static final String KEY_PRACTICE_ITEMS = "practice_items";
    private static final String KEY_ROUND_ENABLED_PREFIX = "round_enabled_";

    private final KeyValueStore store;

    public ProgressManager(Context context) {
        this(new KeyValueStore.SharedPreferencesStore(
                context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ));
    }

    public ProgressManager(KeyValueStore store) {
        this.store = store;
    }

    public int getStars() {
        return store.getInt(KEY_STARS, 0);
    }

    public int addStar() {
        int updated = getStars() + 1;
        store.putInt(KEY_STARS, updated);
        return updated;
    }

    public boolean isBubblePartyMilestone(int stars) {
        return stars > 0 && (stars % 5 == 0);
    }

    // ==================== Серії успіхів (Success Streaks) ====================

    public int getCurrentStreak() {
        return store.getInt(KEY_CURRENT_STREAK, 0);
    }

    public int getBestStreak() {
        return store.getInt(KEY_BEST_STREAK, 0);
    }

    public boolean isStreakMilestone() {
        int s = getCurrentStreak();
        return s > 0 && (s % 3 == 0);
    }

    // ==================== Альбом наклейок та Тематичні колекції ====================

    public void unlockWordSticker(String word) {
        Set<String> current = store.getStringSet(KEY_UNLOCKED_WORDS);
        current.add(word);
        store.putStringSet(KEY_UNLOCKED_WORDS, current);
    }

    public boolean isWordUnlocked(String word) {
        return store.getStringSet(KEY_UNLOCKED_WORDS).contains(word);
    }

    public int getUnlockedWordsCount() {
        return store.getStringSet(KEY_UNLOCKED_WORDS).size();
    }

    public int getUnlockedWordsCountForTheme(String themeId) {
        List<WordTask> themeWords = LevelRepository.getWordsForTheme(themeId);
        Set<String> unlocked = store.getStringSet(KEY_UNLOCKED_WORDS);
        int count = 0;
        for (WordTask t : themeWords) {
            if (unlocked.contains(t.getTargetWord())) count++;
        }
        return count;
    }

    public boolean isThemeCompleted(String themeId) {
        List<WordTask> themeWords = LevelRepository.getWordsForTheme(themeId);
        return !themeWords.isEmpty() && getUnlockedWordsCountForTheme(themeId) == themeWords.size();
    }

    // ==================== Статистика для батьків та Серія ====================

    public void recordAttemptResult(String itemText, boolean solvedFirstTry) {
        Set<String> mastered = store.getStringSet(KEY_MASTERED_ITEMS);
        Set<String> practice = store.getStringSet(KEY_PRACTICE_ITEMS);

        final int nextStreak;
        final boolean updateBest;
        if (solvedFirstTry) {
            mastered.add(itemText);
            practice.remove(itemText);
            nextStreak = getCurrentStreak() + 1;
            updateBest = nextStreak > getBestStreak();
        } else {
            if (!mastered.contains(itemText)) {
                practice.add(itemText);
            }
            // Тихе скидання серії без штрафу за зірочками чи наліпками
            nextStreak = 0;
            updateBest = false;
        }

        store.editBatch(batch -> {
            batch.putInt(KEY_CURRENT_STREAK, nextStreak);
            if (updateBest) {
                batch.putInt(KEY_BEST_STREAK, nextStreak);
            }
            batch.putStringSet(KEY_MASTERED_ITEMS, mastered);
            batch.putStringSet(KEY_PRACTICE_ITEMS, practice);
        });
    }

    public List<String> getMasteredItems() {
        return sortUkrainian(new ArrayList<>(store.getStringSet(KEY_MASTERED_ITEMS)));
    }

    public List<String> getPracticeItems() {
        return sortUkrainian(new ArrayList<>(store.getStringSet(KEY_PRACTICE_ITEMS)));
    }

    private static List<String> sortUkrainian(List<String> items) {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("uk-UA"));
        items.sort(collator);
        return items;
    }

    // ==================== Активні раунди (1..N) ====================

    public boolean isRoundEnabled(int roundNumber) {
        return store.getBoolean(KEY_ROUND_ENABLED_PREFIX + roundNumber, true);
    }

    /**
     * Повертає false та блокує дію, якщо користувач намагається вимкнути останній активний раунд!
     */
    public boolean setRoundEnabled(int roundNumber, boolean enabled) {
        int maxRound = LevelRepository.getRoundCount();
        if (!enabled) {
            int activeOthers = 0;
            for (int r = 1; r <= maxRound; r++) {
                if (r != roundNumber && isRoundEnabled(r)) {
                    activeOthers++;
                }
            }
            if (activeOthers == 0) {
                return false;
            }
        }
        store.putBoolean(KEY_ROUND_ENABLED_PREFIX + roundNumber, enabled);
        return true;
    }

    public int getFirstEnabledRound() {
        int maxRound = LevelRepository.getRoundCount();
        for (int r = 1; r <= maxRound; r++) {
            if (isRoundEnabled(r)) return r;
        }
        return 1;
    }

    public void resetAllProgress() {
        store.clear();
    }
}
