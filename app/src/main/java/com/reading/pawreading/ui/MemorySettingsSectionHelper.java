package com.reading.pawreading.ui;

import android.app.Activity;
import android.widget.TextView;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.MemoryPreferences;
import com.reading.pawreading.ui.util.JuicyTouchHelper;

/**
 * Хелпер секції налаштувань «Галявина пам’яті» у Батьківському куточку (Рівень 4 — ui/).
 * Винесено окремо, щоб зберегти ParentDashboardActivity у межах ліміту ≤ 500 рядків.
 */
final class MemorySettingsSectionHelper {

    private MemorySettingsSectionHelper() {
    }

    static void bind(Activity activity, SoundManager soundManager) {
        TextView subtitle = activity.findViewById(R.id.tvMemoryAutoSpeakSubtitle);
        TextView toggleBtn = activity.findViewById(R.id.btnToggleMemoryAutoSpeak);
        if (subtitle == null || toggleBtn == null) return;

        MemoryPreferences prefs = new MemoryPreferences(activity);
        Runnable syncUi = () -> {
            boolean enabled = prefs.isAutoSpeakOnReveal();
            toggleBtn.setText(enabled
                    ? R.string.parent_memory_autospeak_on_btn
                    : R.string.parent_memory_autospeak_off_btn);
            toggleBtn.setBackgroundResource(enabled
                    ? R.drawable.bg_round_pill_active
                    : R.drawable.bg_floating_pill);
            toggleBtn.setTextColor(activity.getColor(enabled ? R.color.white : R.color.text_navy));
            subtitle.setText(enabled
                    ? R.string.parent_memory_autospeak_on_sub
                    : R.string.parent_memory_autospeak_off_sub);
        };

        syncUi.run();
        JuicyTouchHelper.attachSubtle(toggleBtn);
        toggleBtn.setOnClickListener(v -> {
            prefs.setAutoSpeakOnReveal(!prefs.isAutoSpeakOnReveal());
            soundManager.playEffect(R.raw.snd_pop);
            syncUi.run();
        });
    }
}
