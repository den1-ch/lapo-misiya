package com.reading.pawreading.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.reading.pawreading.BuildConfig;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.AdventureValleyMapView;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Головний екран «Казкова Долина Пригод» із цуценям Тосею (v3.0):
 * - Панорамна жива мапа AdventureValleyMapView зі зміною часу доби (Ранок / День / Вечір)
 * - 5 інтерактивних пригодницьких станцій із пружинною фізикою JuicyTouchHelper
 * - Інтерактивний «Будиночок друзів» із лічильником зібраних наклейок
 * - Математичний замочок «Батьківський куточок» у лівому верхньому куті
 */
public class MainActivity extends BaseChildActivity {

    private TextView tvMenuStars;
    private TextView tvMenuStickers;
    private TextView tvAppTitle;
    private TextView pillTimeOfDay;
    private AdventureValleyMapView valleyMapView;
    private ConfettiView menuConfettiView;
    private ProgressManager progressManager;
    private SoundManager soundManager;
    private final Random random = new Random();
    private int totalStickersCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        totalStickersCount = LevelRepository.getAllWordTasks().size();

        valleyMapView = findViewById(R.id.valleyMapView);
        menuConfettiView = findViewById(R.id.menuConfettiView);
        tvAppTitle = findViewById(R.id.tvAppTitle);
        pillTimeOfDay = findViewById(R.id.pillTimeOfDay);
        tvMenuStars = findViewById(R.id.tvMenuStars);
        tvMenuStickers = findViewById(R.id.tvMenuStickers);
        TextView tvAppVersionBadge = findViewById(R.id.tvAppVersionBadge);
        if (tvAppVersionBadge != null) {
            tvAppVersionBadge.setText("v" + BuildConfig.VERSION_NAME + " • Буквар");
        }

        ImageView ivMascotBadge = findViewById(R.id.ivMascotBadge);
        ImageButton btnParentGate = findViewById(R.id.btnParentGate);
        View starsPill = findViewById(R.id.starsPill);

        View cardSyllables = findViewById(R.id.cardSyllables);
        View cardBalloons = findViewById(R.id.cardBalloons);
        View cardTrain = findViewById(R.id.cardTrain);
        View cardWords = findViewById(R.id.cardWords);
        View cardStickerBook = findViewById(R.id.cardStickerBook);

        JuicyTouchHelper.attachToAll(btnParentGate, starsPill, pillTimeOfDay);
        JuicyTouchHelper.attachSubtle(cardSyllables);
        JuicyTouchHelper.attachSubtle(cardBalloons);
        JuicyTouchHelper.attachSubtle(cardTrain);
        JuicyTouchHelper.attachSubtle(cardWords);
        JuicyTouchHelper.attachSubtle(cardStickerBook);

        syncTimeOfDayHeader();

        // Клік по живій Тосі дарує похвалу, стрибок радості та фонтан зірочок
        ivMascotBadge.setOnClickListener(v -> {
            soundManager.playRandomPraise();
            mascotCelebrate();
            JuicyTouchHelper.bounceJoyfully(v);
            if (menuConfettiView != null) {
                menuConfettiView.burstTheme(ConfettiView.Theme.RAINBOW_STARS);
            }
        });

        // Інтерактивне перемикання атмосфери Долини (Ранок ➔ День ➔ Вечір)
        pillTimeOfDay.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            valleyMapView.cycleTimeOfDay();
            syncTimeOfDayHeader();
            mascotCelebrate();
            if (menuConfettiView != null) {
                ConfettiView.Theme theme = valleyMapView.isEveningMode()
                        ? ConfettiView.Theme.RAINBOW_STARS
                        : ConfettiView.Theme.DANDELION_PUFFS;
                menuConfettiView.burstTheme(theme);
            }
        });

        starsPill.setOnClickListener(v -> animateCardLaunch(v, StickerBookActivity.class));
        btnParentGate.setOnClickListener(v -> showParentMathGateDialog());

        cardSyllables.setOnClickListener(v -> animateCardLaunch(v, SyllableBridgeActivity.class));
        cardBalloons.setOnClickListener(v -> animateCardLaunch(v, BalloonPopActivity.class));
        cardTrain.setOnClickListener(v -> animateCardLaunch(v, SyllableTrainActivity.class));
        cardWords.setOnClickListener(v -> animateCardLaunch(v, WordBuilderActivity.class));
        cardStickerBook.setOnClickListener(v -> animateCardLaunch(v, StickerBookActivity.class));
    }

    private void syncTimeOfDayHeader() {
        if (valleyMapView == null || pillTimeOfDay == null || tvAppTitle == null) return;
        pillTimeOfDay.setText(valleyMapView.getTimeBadgeLabel());
        if (valleyMapView.isEveningMode()) {
            tvAppTitle.setTextColor(Color.WHITE);
            tvAppTitle.setShadowLayer(8f, 0f, 2f, 0x990F172A);
        } else {
            tvAppTitle.setTextColor(ContextCompat.getColor(this, R.color.text_navy));
            tvAppTitle.setShadowLayer(6f, 0f, 2f, 0x88FFFFFF);
        }
    }

    private void animateCardLaunch(View card, Class<?> targetActivity) {
        soundManager.playSound(R.raw.snd_pop);
        mascotCelebrate();
        JuicyTouchHelper.bounceJoyfully(card);
        card.postDelayed(() -> startActivity(new Intent(this, targetActivity)), 130L);
    }

    /**
     * Захист від випадкового натискання 4-річною дитиною:
     * просить дорослого розв'язати простий приклад на додавання.
     */
    private void showParentMathGateDialog() {
        soundManager.playSound(R.raw.snd_pop);

        int a = 3 + random.nextInt(5); // 3..7
        int b = 2 + random.nextInt(5); // 2..6
        int correct = a + b;

        List<Integer> choices = new ArrayList<>();
        choices.add(correct);
        choices.add(correct + 2);
        choices.add(Math.max(1, correct - 2));
        choices.add(correct + 5);
        Collections.shuffle(choices);

        Typeface roundedBold = Typeface.create("sans-serif-rounded", Typeface.BOLD);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dpToPx(22);
        container.setPadding(pad, pad, pad, pad);
        container.setBackgroundResource(R.drawable.bg_modal_card);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(R.string.parent_gate_title);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_navy));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        tvTitle.setTypeface(roundedBold);
        tvTitle.setGravity(Gravity.CENTER);
        container.addView(tvTitle);

        TextView tvSubtitle = new TextView(this);
        tvSubtitle.setText(R.string.parent_gate_subtitle);
        tvSubtitle.setTextColor(ContextCompat.getColor(this, R.color.text_slate));
        tvSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        tvSubtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subLp.topMargin = dpToPx(6);
        tvSubtitle.setLayoutParams(subLp);
        container.addView(tvSubtitle);

        TextView tvEquation = new TextView(this);
        tvEquation.setText(a + " + " + b + " = ?");
        tvEquation.setTextColor(ContextCompat.getColor(this, R.color.paw_blue_dark));
        tvEquation.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f);
        tvEquation.setTypeface(roundedBold);
        tvEquation.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams eqLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        eqLp.topMargin = dpToPx(12);
        eqLp.bottomMargin = dpToPx(16);
        tvEquation.setLayoutParams(eqLp);
        container.addView(tvEquation);

        LinearLayout buttonsRow = new LinearLayout(this);
        buttonsRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonsRow.setGravity(Gravity.CENTER);
        container.addView(buttonsRow);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(container)
                .setCancelable(true)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        for (int i = 0; i < choices.size(); i++) {
            int val = choices.get(i);
            TextView btn = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dpToPx(62), dpToPx(56));
            if (i > 0) {
                lp.setMarginStart(dpToPx(10));
            }
            btn.setLayoutParams(lp);
            btn.setBackgroundResource(R.drawable.bg_tile_blue);
            btn.setGravity(Gravity.CENTER);
            btn.setText(String.valueOf(val));
            btn.setTextColor(Color.WHITE);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
            btn.setTypeface(roundedBold);
            JuicyTouchHelper.attach(btn);

            btn.setOnClickListener(v -> {
                dialog.dismiss();
                if (val == correct) {
                    soundManager.playSound(R.raw.snd_snap);
                    startActivity(new Intent(this, ParentDashboardActivity.class));
                } else {
                    soundManager.playSound(R.raw.snd_wrong);
                }
            });
            buttonsRow.addView(btn);
        }

        dialog.show();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        tvMenuStars.setText(String.valueOf(progressManager.getStars()));
        tvMenuStickers.setText(getString(
                R.string.sticker_progress_fmt,
                progressManager.getUnlockedWordsCount(),
                totalStickersCount
        ));
    }
}
