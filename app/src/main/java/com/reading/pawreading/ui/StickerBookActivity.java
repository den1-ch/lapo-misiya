package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.CycleInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.List;

/**
 * Ідея 1: «Альбом друзів / Колекція наклейок».
 * Кожне прочитане слово назавжди відкриває живу кольорову наклейку.
 * При натисканні на відкритого друга він підстрибує і вимовляє своє слово!
 */
public class StickerBookActivity extends BaseChildActivity {

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private LinearLayout rowsContainer;
    private TextView tvStickerCount;
    private ConfettiView confettiView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sticker_book);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);

        rowsContainer = findViewById(R.id.stickersRowsContainer);
        tvStickerCount = findViewById(R.id.tvStickerCount);
        confettiView = findViewById(R.id.confettiView);

        soundManager.preload(R.raw.prompt_stickers);

        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(v -> {
            v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                    .start();
            soundManager.playSound(R.raw.prompt_stickers);
        });

        populateStickersGrid();
        rowsContainer.postDelayed(() -> soundManager.playSound(R.raw.prompt_stickers), 300L);
    }

    private void populateStickersGrid() {
        rowsContainer.removeAllViews();
        List<WordTask> allWords = LevelRepository.getAllWordTasks();

        int unlockedCount = 0;
        for (WordTask t : allWords) {
            soundManager.preload(t.getWordAudioResId());
            if (progressManager.isWordUnlocked(t.getTargetWord())) {
                unlockedCount++;
            }
        }
        tvStickerCount.setText(getString(R.string.sticker_progress_fmt, unlockedCount, allWords.size()));

        int columns = 3;
        LinearLayout currentRow = null;

        for (int i = 0; i < allWords.size(); i++) {
            if (i % columns == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                rowLp.bottomMargin = dpToPx(12);
                currentRow.setLayoutParams(rowLp);
                rowsContainer.addView(currentRow);
            }

            WordTask task = allWords.get(i);
            boolean unlocked = progressManager.isWordUnlocked(task.getTargetWord());
            View card = createStickerCard(task, unlocked, i % columns > 0);
            currentRow.addView(card);
        }

        // Вирівнюємо останній рядок пустими комірками, якщо кількість не кратна 3
        int remainder = allWords.size() % columns;
        if (remainder != 0 && currentRow != null) {
            for (int pad = 0; pad < columns - remainder; pad++) {
                View spacer = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dpToPx(134), 1f
                );
                lp.setMarginStart(dpToPx(10));
                spacer.setLayoutParams(lp);
                currentRow.addView(spacer);
            }
        }
    }

    private View createStickerCard(WordTask task, boolean unlocked, boolean addStartMargin) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dpToPx(138), 1f);
        if (addStartMargin) {
            lp.setMarginStart(dpToPx(10));
        }
        card.setLayoutParams(lp);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dpToPx(8), dpToPx(10), dpToPx(8), dpToPx(8));
        card.setBackgroundResource(unlocked
                ? R.drawable.bg_sticker_unlocked
                : R.drawable.bg_sticker_locked);
        card.setElevation(dpToPx(unlocked ? 5 : 1));

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dpToPx(74), dpToPx(74));
        icon.setLayoutParams(iconLp);
        icon.setImageResource(task.getImageResId());

        if (!unlocked) {
            icon.setColorFilter(
                    ContextCompat.getColor(this, R.color.silhouette_shadow),
                    PorterDuff.Mode.SRC_IN
            );
            icon.setAlpha(0.55f);
        }

        TextView label = new TextView(this);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        labelLp.topMargin = dpToPx(6);
        label.setLayoutParams(labelLp);
        label.setText(unlocked ? task.getTargetWord() : "? ? ?");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        label.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        label.setTextColor(ContextCompat.getColor(
                this, unlocked ? R.color.text_navy : R.color.text_slate
        ));

        card.addView(icon);
        card.addView(label);

        card.setOnClickListener(v -> {
            if (unlocked) {
                soundManager.playSound(task.getWordAudioResId());
                v.animate()
                        .scaleX(1.12f).scaleY(1.12f)
                        .setDuration(150)
                        .setInterpolator(new OvershootInterpolator())
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(160).start())
                        .start();
                ObjectAnimator rock = ObjectAnimator.ofFloat(icon, "rotation", 0f, 10f);
                rock.setDuration(420);
                rock.setInterpolator(new CycleInterpolator(2f));
                rock.start();
                confettiView.burst();
            } else {
                soundManager.playSound(R.raw.snd_pop);
                ObjectAnimator wiggle = ObjectAnimator.ofFloat(v, "translationX", 0f, dpToPx(6));
                wiggle.setDuration(240);
                wiggle.setInterpolator(new CycleInterpolator(2f));
                wiggle.start();
            }
        });

        return card;
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
