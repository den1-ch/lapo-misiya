package com.reading.pawreading.data;

import android.content.Context;

/**
 * Локальне налаштування гри «Пам’ять: Слово ↔ Картинка» (Рівень 1 — data/):
 * - Зберігає опцію «Озвучувати одразу» у власному SharedPreferences-файлі (`paw_reading_memory_prefs`),
 *   не змінюючи контракт `paw_reading_progress`.
 */
public class MemoryPreferences {

    private static final String PREFS_NAME = "paw_reading_memory_prefs";
    private static final String KEY_AUTO_SPEAK = "memory_auto_speak";

    private final KeyValueStore store;

    public MemoryPreferences(Context context) {
        this(new KeyValueStore.SharedPreferencesStore(
                context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ));
    }

    public MemoryPreferences(KeyValueStore store) {
        this.store = store;
    }

    public boolean isAutoSpeakOnReveal() {
        return store.getBoolean(KEY_AUTO_SPEAK, false);
    }

    public void setAutoSpeakOnReveal(boolean enabled) {
        store.putBoolean(KEY_AUTO_SPEAK, enabled);
    }
}
