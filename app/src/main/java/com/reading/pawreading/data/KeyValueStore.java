package com.reading.pawreading.data;

import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Чиста абстракція сховища ключ-значення для відокремлення ProgressManager від Android Context.
 */
public interface KeyValueStore {
    int getInt(String key, int defaultValue);
    void putInt(String key, int value);
    boolean getBoolean(String key, boolean defaultValue);
    void putBoolean(String key, boolean value);
    Set<String> getStringSet(String key);
    void putStringSet(String key, Set<String> values);
    void clear();

    final class SharedPreferencesStore implements KeyValueStore {
        private final SharedPreferences prefs;

        public SharedPreferencesStore(SharedPreferences prefs) {
            this.prefs = prefs;
        }

        @Override
        public int getInt(String key, int defaultValue) {
            return prefs.getInt(key, defaultValue);
        }

        @Override
        public void putInt(String key, int value) {
            prefs.edit().putInt(key, value).apply();
        }

        @Override
        public boolean getBoolean(String key, boolean defaultValue) {
            return prefs.getBoolean(key, defaultValue);
        }

        @Override
        public void putBoolean(String key, boolean value) {
            prefs.edit().putBoolean(key, value).apply();
        }

        @Override
        public Set<String> getStringSet(String key) {
            return new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
        }

        @Override
        public void putStringSet(String key, Set<String> values) {
            prefs.edit().putStringSet(key, new HashSet<>(values)).apply();
        }

        @Override
        public void clear() {
            prefs.edit().clear().apply();
        }
    }
}
