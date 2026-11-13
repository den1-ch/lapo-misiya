package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ProgressManager;

/**
 * Головний екран вибору гри для 4-річної дитини:
 * Дві великі ілюстровані картки без зайвого тексту та хедерів.
 */
public class MainActivity extends BaseChildActivity {

    private TextView tvMenuStars;
    private ProgressManager progressManager;
    private SoundManager soundManager;
    private ObjectAnimator mascotWiggle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);

        tvMenuStars = findViewById(R.id.tvMenuStars);
        ImageView ivMascotBadge = findViewById(R.id.ivMascotBadge);
        View cardSyllables = findViewById(R.id.cardSyllables);
        View cardWords = findViewById(R.id.cardWords);

        // Лагідне похитування емблеми лапки
        mascotWiggle = ObjectAnimator.ofFloat(ivMascotBadge, "rotation", -6f, 6f);
        mascotWiggle.setDuration(1400);
        mascotWiggle.setRepeatCount(ValueAnimator.INFINITE);
        mascotWiggle.setRepeatMode(ValueAnimator.REVERSE);
        mascotWiggle.setInterpolator(new AccelerateDecelerateInterpolator());
        mascotWiggle.start();

        ivMascotBadge.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            v.animate().scaleX(1.18f).scaleY(1.18f).setDuration(120)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(150).start())
                    .start();
        });

        cardSyllables.setOnClickListener(v -> animateCardLaunch(v, SyllableBridgeActivity.class));
        cardWords.setOnClickListener(v -> animateCardLaunch(v, WordBuilderActivity.class));
    }

    private void animateCardLaunch(View card, Class<?> targetActivity) {
        soundManager.playSound(R.raw.snd_pop);
        card.animate()
                .scaleX(0.94f)
                .scaleY(0.94f)
                .setDuration(90)
                .withEndAction(() -> card.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(100)
                        .withEndAction(() -> startActivity(new Intent(this, targetActivity)))
                        .start())
                .start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        tvMenuStars.setText(String.valueOf(progressManager.getStars()));
    }

    @Override
    protected void onDestroy() {
        if (mascotWiggle != null) {
            mascotWiggle.cancel();
        }
        super.onDestroy();
    }
}
