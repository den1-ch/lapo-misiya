package com.reading.pawreading.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Зберігає зірочки, відкриті наклейки в «Альбомі друзів», статистику успішності
 * та батьківські налаштування раундів.
 */
public class ProgressManager {

    private static final String PREFS_NAME = "paw_reading_progress";
    private static final String KEY_STARS = "total_stars";
    private static final String KEY_UNLOCKED_WORDS = "unlocked_words";
    private static final String KEY_MASTERED_ITEMS = "mastered_items";
    private static final String KEY_PRACTICE_ITEMS = "practice_items";
    private static final String KEY_ROUND_ENABLED_PREFIX = "round_enabled_";

    private final SharedPreferences prefs;

    public ProgressManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getStars() {
        return prefs.getInt(KEY_STARS, 0);
    }

    public int addStar() {
        int updated = getStars() + 1;
        prefs.edit().putInt(KEY_STARS, updated).apply();
        return updated;
    }

    public boolean isBubblePartyMilestone(int stars) {
        return stars > 0 && (stars % 5 == 0);
    }

    // ==================== Альбом наклейок (Sticker Book) ====================

    public void unlockWordSticker(String word) {
        Set<String> current = new HashSet<>(prefs.getStringSet(KEY_UNLOCKED_WORDS, new HashSet<>()));
        current.add(word);
        prefs.edit().putStringSet(KEY_UNLOCKED_WORDS, current).apply();
    }

    public boolean isWordUnlocked(String word) {
        Set<String> current = prefs.getStringSet(KEY_UNLOCKED_WORDS, new HashSet<>());
        return current.contains(word);
    }

    public int getUnlockedWordsCount() {
        Set<String> current = prefs.getStringSet(KEY_UNLOCKED_WORDS, new HashSet<>());
        return current.size();
    }

    // ==================== Статистика для батьків ====================

    public void recordAttemptResult(String itemText, boolean solvedFirstTry) {
        Set<String> mastered = new HashSet<>(prefs.getStringSet(KEY_MASTERED_ITEMS, new HashSet<>()));
        Set<String> practice = new HashSet<>(prefs.getStringSet(KEY_PRACTICE_ITEMS, new HashSet<>()));

        if (solvedFirstTry) {
            mastered.add(itemText);
            practice.remove(itemText);
        } else if (!mastered.contains(itemText)) {
            practice.add(itemText);
        }

        prefs.edit()
                .putStringSet(KEY_MASTERED_ITEMS, mastered)
                .putStringSet(KEY_PRACTICE_ITEMS, practice)
                .apply();
    }

    public List<String> getMasteredItems() {
        return new ArrayList<>(prefs.getStringSet(KEY_MASTERED_ITEMS, new HashSet<>()));
    }

    public List<String> getPracticeItems() {
        return new ArrayList<>(prefs.getStringSet(KEY_PRACTICE_ITEMS, new HashSet<>()));
    }

    // ==================== Активні раунди (1..4) ====================

    public boolean isRoundEnabled(int roundNumber) {
        return prefs.getBoolean(KEY_ROUND_ENABLED_PREFIX + roundNumber, true);
    }

    public void setRoundEnabled(int roundNumber, boolean enabled) {
        prefs.edit().putBoolean(KEY_ROUND_ENABLED_PREFIX + roundNumber, enabled).apply();
    }

    public int getFirstEnabledRound() {
        for (int r = 1; r <= 4; r++) {
            if (isRoundEnabled(r)) return r;
        }
        return 1;
    }

    public void resetAllProgress() {
        prefs.edit().clear().apply();
    }
}
