package com.reading.pawreading.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Зберігає зірочки-винагороди дитини між сесіями гри.
 */
public class ProgressManager {

    private static final String PREFS_NAME = "paw_reading_progress";
    private static final String KEY_STARS = "total_stars";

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
}
