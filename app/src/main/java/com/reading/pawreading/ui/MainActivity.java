package com.reading.pawreading.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.HomeMusicPlayer;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.AdventureValleyMapView;
import com.reading.pawreading.ui.view.ConfettiView;

/**
 * Головний екран «Казкова Долина Пригод» із цуценям Тосею (v3.0):
 * - Панорамна жива мапа AdventureValleyMapView зі зміною часу доби (Ранок / День / Вечір)
 * - 5 інтерактивних пригодницьких станцій із пружинною фізикою JuicyTouchHelper
 * - Інтерактивний «Будиночок друзів» із лічильником зібраних наклейок
 * - Математичний замочок «Батьківський куточок» у лівому верхньому куті
 */
public class MainActivity extends BaseChildActivity {

    static final String STATE_TIME_OF_DAY = "state_time_of_day";

    private TextView tvMenuStars;
    private TextView tvMenuStickers;
    private TextView tvAppTitle;
    private TextView pillTimeOfDay;
    private ImageButton btnHomeMusic;
    private AdventureValleyMapView valleyMapView;
    private ConfettiView menuConfettiView;
    private ProgressManager progressManager;
    private SoundManager soundManager;
    private HomeMusicPlayer homeMusicPlayer;
    private int totalStickersCount;
    private boolean isLaunching = false;
    private AlertDialog parentGateDialog;
    private View pendingLaunchCard;
    private Runnable pendingLaunchRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        soundManager = SoundManager.getInstance(this);
        homeMusicPlayer = new HomeMusicPlayer(this, soundManager);
        progressManager = new ProgressManager(this);
        totalStickersCount = LevelRepository.getAllWordTasks().size();

        valleyMapView = findViewById(R.id.valleyMapView);
        menuConfettiView = findViewById(R.id.menuConfettiView);
        tvAppTitle = findViewById(R.id.tvAppTitle);
        pillTimeOfDay = findViewById(R.id.pillTimeOfDay);
        btnHomeMusic = findViewById(R.id.btnHomeMusic);
        tvMenuStars = findViewById(R.id.tvMenuStars);
        tvMenuStickers = findViewById(R.id.tvMenuStickers);

        ImageView ivMascotBadge = findViewById(R.id.ivMascotBadge);
        ImageButton btnParentGate = findViewById(R.id.btnParentGate);
        View starsPill = findViewById(R.id.starsPill);

        View cardSyllables = findViewById(R.id.cardSyllables);
        View cardBalloons = findViewById(R.id.cardBalloons);
        View cardTrain = findViewById(R.id.cardTrain);
        View cardWords = findViewById(R.id.cardWords);
        View cardMemory = findViewById(R.id.cardMemory);
        View cardStickerBook = findViewById(R.id.cardStickerBook);

        JuicyTouchHelper.attachToAll(btnParentGate, btnHomeMusic, starsPill, pillTimeOfDay);
        JuicyTouchHelper.attachSubtle(cardSyllables);
        JuicyTouchHelper.attachSubtle(cardBalloons);
        JuicyTouchHelper.attachSubtle(cardTrain);
        JuicyTouchHelper.attachSubtle(cardWords);
        JuicyTouchHelper.attachSubtle(cardMemory);
        JuicyTouchHelper.attachSubtle(cardStickerBook);

        if (savedInstanceState != null && valleyMapView != null) {
            String savedTime = savedInstanceState.getString(STATE_TIME_OF_DAY);
            if (savedTime != null) {
                try {
                    valleyMapView.setTimeOfDay(AdventureValleyMapView.TimeOfDay.valueOf(savedTime));
                } catch (IllegalArgumentException ignored) {
                    // Фолбек на автоматичний час доби при пошкодженому стані
                }
            }
        }
        syncTimeOfDayHeader();
        syncHomeMusicButton();

        // Завжди видима кнопка керування фоновою музикою Долини
        btnHomeMusic.setOnClickListener(v -> {
            if (!homeMusicPlayer.isGloballyMuted()) {
                homeMusicPlayer.toggleEnabled();
                soundManager.playSound(R.raw.snd_pop);
            }
            syncHomeMusicButton();
        });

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
            homeMusicPlayer.setTimeOfDay(mapTimeOfDay(valleyMapView.getTimeOfDay()));
            mascotCelebrate();
            if (menuConfettiView != null) {
                ConfettiView.Theme theme = valleyMapView.isEveningMode()
                        ? ConfettiView.Theme.RAINBOW_STARS
                        : ConfettiView.Theme.DANDELION_PUFFS;
                menuConfettiView.burstTheme(theme);
            }
        });

        starsPill.setOnClickListener(v -> animateCardLaunch(v, StickerBookActivity.class));
        btnParentGate.setOnClickListener(v -> openParentGate());

        cardSyllables.setOnClickListener(v -> animateCardLaunch(v, SyllableBridgeActivity.class));
        cardBalloons.setOnClickListener(v -> animateCardLaunch(v, BalloonPopActivity.class));
        cardTrain.setOnClickListener(v -> animateCardLaunch(v, SyllableTrainActivity.class));
        cardWords.setOnClickListener(v -> animateCardLaunch(v, WordBuilderActivity.class));
        cardMemory.setOnClickListener(v -> animateCardLaunch(v, MemoryGameActivity.class));
        cardStickerBook.setOnClickListener(v -> animateCardLaunch(v, StickerBookActivity.class));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (valleyMapView != null && valleyMapView.getTimeOfDay() != null) {
            outState.putString(STATE_TIME_OF_DAY, valleyMapView.getTimeOfDay().name());
        }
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

    private static HomeMusicPlayer.TimeOfDay mapTimeOfDay(AdventureValleyMapView.TimeOfDay tod) {
        if (tod == AdventureValleyMapView.TimeOfDay.MORNING) return HomeMusicPlayer.TimeOfDay.MORNING;
        if (tod == AdventureValleyMapView.TimeOfDay.EVENING) return HomeMusicPlayer.TimeOfDay.EVENING;
        return HomeMusicPlayer.TimeOfDay.DAY;
    }

    private void syncHomeMusicButton() {
        boolean isOn = homeMusicPlayer.isEffectivelyOn();
        btnHomeMusic.setImageResource(isOn ? R.drawable.ic_music_on : R.drawable.ic_music_off);
        btnHomeMusic.setAlpha(homeMusicPlayer.isGloballyMuted() ? 0.62f : (isOn ? 1.0f : 0.85f));
        int descRes = homeMusicPlayer.isGloballyMuted()
                ? R.string.btn_home_music_muted_desc
                : (isOn ? R.string.btn_home_music_on_desc : R.string.btn_home_music_off_desc);
        btnHomeMusic.setContentDescription(getString(descRes));
    }

    private boolean isParentGateShowing() {
        return parentGateDialog != null && parentGateDialog.isShowing();
    }

    private void openParentGate() {
        if (isLaunching || isParentGateShowing() || isFinishing() || isDestroyed()) {
            return;
        }
        parentGateDialog = AdultMathGateDialog.show(
                this,
                soundManager,
                () -> {
                    parentGateDialog = null;
                    if (isLaunching || isFinishing() || isDestroyed()) {
                        return;
                    }
                    isLaunching = true;
                    startActivity(new Intent(this, ParentDashboardActivity.class));
                }
        );
    }

    private void animateCardLaunch(View card, Class<?> targetActivity) {
        if (isLaunching || isParentGateShowing() || !isActivityActive()) return;
        cancelPendingLaunch();
        isLaunching = true;
        soundManager.playSound(R.raw.snd_pop);
        mascotCelebrate();
        JuicyTouchHelper.bounceJoyfully(card);
        pendingLaunchCard = card;
        pendingLaunchRunnable = () -> {
            pendingLaunchCard = null;
            pendingLaunchRunnable = null;
            if (!isActivityActive() || isParentGateShowing()) {
                isLaunching = false;
                return;
            }
            startActivity(new Intent(this, targetActivity));
        };
        card.postDelayed(pendingLaunchRunnable, 130L);
    }

    private void cancelPendingLaunch() {
        if (pendingLaunchCard != null && pendingLaunchRunnable != null) {
            pendingLaunchCard.removeCallbacks(pendingLaunchRunnable);
        }
        pendingLaunchCard = null;
        pendingLaunchRunnable = null;
        isLaunching = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        isLaunching = false;
        tvMenuStars.setText(String.valueOf(progressManager.getStars()));
        tvMenuStickers.setText(getString(
                R.string.sticker_progress_fmt,
                progressManager.getUnlockedWordsCount(),
                totalStickersCount
        ));
        soundManager.setBgmBridgeListener(homeMusicPlayer);
        syncHomeMusicButton();
        homeMusicPlayer.startOrResume(mapTimeOfDay(valleyMapView.getTimeOfDay()));
    }

    @Override
    protected void onPause() {
        cancelPendingLaunch();
        soundManager.setBgmBridgeListener(null);
        homeMusicPlayer.pauseAndRelease();
        super.onPause();
    }

    @Override
    protected void onStop() {
        cancelPendingLaunch();
        soundManager.setBgmBridgeListener(null);
        homeMusicPlayer.pauseAndRelease();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        cancelPendingLaunch();
        soundManager.setBgmBridgeListener(null);
        homeMusicPlayer.pauseAndRelease();
        parentGateDialog = null;
        super.onDestroy();
    }
}
