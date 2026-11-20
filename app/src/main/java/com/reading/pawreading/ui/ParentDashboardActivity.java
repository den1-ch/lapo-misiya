package com.reading.pawreading.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.ui.util.JuicyTouchHelper;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Захищений Батьківський куточок (Ідея 5):
 * Показує, які слова та склади донька читає з першої спроби, де потрібна практика,
 * і дозволяє вмикати/вимикати раунди складності.
 */
public class ParentDashboardActivity extends BaseChildActivity {

    private ProgressManager progressManager;
    private SoundManager soundManager;
    private TextView tvSummaryStats;
    private TextView tvMasteredList;
    private TextView tvPracticeList;
    private CheckBox[] roundCheckBoxes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_dashboard);

        progressManager = new ProgressManager(this);
        soundManager = SoundManager.getInstance(this);

        tvSummaryStats = findViewById(R.id.tvSummaryStats);
        tvMasteredList = findViewById(R.id.tvMasteredList);
        tvPracticeList = findViewById(R.id.tvPracticeList);

        roundCheckBoxes = new CheckBox[]{
                findViewById(R.id.cbRound1),
                findViewById(R.id.cbRound2),
                findViewById(R.id.cbRound3),
                findViewById(R.id.cbRound4),
                findViewById(R.id.cbRound5)
        };

        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            finish();
        });
        JuicyTouchHelper.attachToAll(btnHome, findViewById(R.id.btnResetProgress));

        for (int i = 0; i < roundCheckBoxes.length; i++) {
            final int roundNum = i + 1;
            CheckBox cb = roundCheckBoxes[i];
            cb.setChecked(progressManager.isRoundEnabled(roundNum));
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!progressManager.setRoundEnabled(roundNum, isChecked)) {
                    buttonView.setChecked(true);
                    Toast.makeText(this, "Має бути активний хоча б один раунд", Toast.LENGTH_SHORT).show();
                }
            });
        }

        findViewById(R.id.btnResetProgress).setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Скинути прогрес?")
                    .setMessage("Усі зірочки, відкриті наклейки та статистика почнуться спочатку.")
                    .setPositiveButton("Так, скинути", (d, w) -> {
                        progressManager.resetAllProgress();
                        for (CheckBox cb : roundCheckBoxes) {
                            cb.setChecked(true);
                        }
                        refreshStatsUI();
                    })
                    .setNegativeButton("Скасувати", null)
                    .show();
        });

        refreshStatsUI();
    }

    private int countCheckedRounds() {
        int count = 0;
        for (CheckBox cb : roundCheckBoxes) {
            if (cb.isChecked()) count++;
        }
        return count;
    }

    private void refreshStatsUI() {
        int stars = progressManager.getStars();
        int bestStreak = progressManager.getBestStreak();
        int unlocked = progressManager.getUnlockedWordsCount();
        int totalWords = LevelRepository.getAllWordTasks().size();

        tvSummaryStats.setText(String.format(
                Locale.forLanguageTag("uk-UA"),
                "⭐ Зірочок: %d   |   🔥 Рекорд серії: %d   |   🐾 Друзів: %d з %d",
                stars, bestStreak, unlocked, totalWords
        ));

        List<String> mastered = progressManager.getMasteredItems();
        Collections.sort(mastered);
        tvMasteredList.setText(mastered.isEmpty()
                ? getString(R.string.parent_empty_stats)
                : TextUtils.join("  •  ", mastered));

        List<String> practice = progressManager.getPracticeItems();
        Collections.sort(practice);
        tvPracticeList.setText(practice.isEmpty()
                ? "Немає складних слів — усе чудово!"
                : TextUtils.join("  •  ", practice));
    }
}
