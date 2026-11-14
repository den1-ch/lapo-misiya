package com.reading.pawreading.ui;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.TextView;

import com.airbnb.lottie.LottieAnimationView;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.List;
import java.util.Locale;

/**
 * Механіка 1: «Місток-Потягушка» (Злиття приголосного та голосного звуків у склад).
 * Поки дитина тягне машинку з літерою М до острівця з літерою А, лунає безперервне «М-м-м...»,
 * а в момент контакту з острівцем лунає злитий склад «МА!» та святкове конфеті.
 */
public class SyllableBridgeActivity extends BaseChildActivity {

    private View carView;
    private View targetIslandView;
    private TextView tvCarLetter;
    private TextView tvTargetLetter;
    private TextView tvSoundBubble;
    private TextView tvStars;

    private View winOverlay;
    private View winCard;
    private TextView tvWinSyllable;
    private TextView tvWinSubtitle;
    private LottieAnimationView lottieBurst;
    private ConfettiView confettiView;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private List<SyllableTask> tasks;
    private int currentTaskIndex = 0;

    private float startCarX = 0f;
    private float downLocalX = 0f;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private boolean isMerged = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_syllable_bridge);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        tasks = LevelRepository.getSyllableTasks();

        bindViews();
        preloadAllSyllableAudio();
        loadCurrentTask(true);
        setupTouchControls();
    }

    private void bindViews() {
        carView = findViewById(R.id.carView);
        targetIslandView = findViewById(R.id.targetIslandView);
        tvCarLetter = findViewById(R.id.tvCarLetter);
        tvTargetLetter = findViewById(R.id.tvTargetLetter);
        tvSoundBubble = findViewById(R.id.tvSoundBubble);
        tvStars = findViewById(R.id.tvStars);

        winOverlay = findViewById(R.id.winOverlay);
        winCard = findViewById(R.id.winCard);
        tvWinSyllable = findViewById(R.id.tvWinSyllable);
        tvWinSubtitle = findViewById(R.id.tvWinSubtitle);
        lottieBurst = findViewById(R.id.lottieBurst);
        confettiView = findViewById(R.id.confettiView);

        tvStars.setText(String.valueOf(progressManager.getStars()));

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
            v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                    .start();
            SyllableTask task = tasks.get(currentTaskIndex);
            soundManager.playSound(task.getSoundResultRes());
        });

        View btnReplay = findViewById(R.id.btnReplay);
        btnReplay.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            hideWinOverlay();
            resetCarPosition(false);
        });

        View btnNext = findViewById(R.id.btnNextSyllable);
        btnNext.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            hideWinOverlay();
            currentTaskIndex = (currentTaskIndex + 1) % tasks.size();
            loadCurrentTask(false);
        });
    }

    private void preloadAllSyllableAudio() {
        for (SyllableTask task : tasks) {
            soundManager.preload(
                    task.getSoundConsonantLoopRes(),
                    task.getSoundVowelRes(),
                    task.getSoundResultRes()
            );
        }
    }

    private void loadCurrentTask(boolean isInitialLayout) {
        isMerged = false;
        SyllableTask task = tasks.get(currentTaskIndex);

        tvCarLetter.setText(task.getConsonant());
        tvTargetLetter.setText(task.getVowel());

        String lowerConsonant = task.getConsonant().toLowerCase(new Locale("uk", "UA"));
        tvSoundBubble.setText(getString(R.string.dragging_sound_fmt, task.getConsonant(), lowerConsonant));
        tvSoundBubble.setAlpha(0f);

        if (isInitialLayout) {
            carView.post(() -> startCarX = carView.getX());
        } else {
            resetCarPosition(true);
        }
    }

    private void resetCarPosition(boolean animatePopIn) {
        isMerged = false;
        carView.animate().cancel();
        carView.setX(startCarX);
        if (animatePopIn) {
            carView.setScaleX(0.6f);
            carView.setScaleY(0.6f);
            carView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(300)
                    .setInterpolator(new OvershootInterpolator())
                    .start();
        } else {
            carView.setScaleX(1f);
            carView.setScaleY(1f);
        }
    }

    private void setupTouchControls() {
        carView.setOnTouchListener((view, event) -> {
            if (isMerged) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    activePointerId = event.getPointerId(0);
                    downLocalX = event.getX(0);

                    SyllableTask task = tasks.get(currentTaskIndex);
                    soundManager.playLoop(task.getSoundConsonantLoopRes());

                    view.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120).start();
                    tvSoundBubble.animate().alpha(1f).setDuration(150).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    int pointerIndex = event.findPointerIndex(activePointerId);
                    if (pointerIndex < 0) return true;

                    float deltaX = event.getX(pointerIndex) - downLocalX;
                    float candidateX = view.getX() + deltaX;
                    float maxAllowedX = targetIslandView.getX();

                    float clampedX = Math.max(startCarX, Math.min(candidateX, maxAllowedX));
                    view.setX(clampedX);

                    if (checkIslandCollision(view, targetIslandView)) {
                        onSyllableMerged();
                    }
                    return true;
                }

                case MotionEvent.ACTION_POINTER_UP: {
                    int pointerIndex = event.getActionIndex();
                    if (event.getPointerId(pointerIndex) == activePointerId) {
                        releaseCarIfNotMerged();
                    }
                    return true;
                }

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    releaseCarIfNotMerged();
                    return true;
                }
            }
            return false;
        });
    }

    private void releaseCarIfNotMerged() {
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();
        tvSoundBubble.animate().alpha(0f).setDuration(150).start();

        if (!isMerged) {
            carView.animate()
                    .x(startCarX)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(350)
                    .setInterpolator(new OvershootInterpolator(1.2f))
                    .start();
        }
    }

    private boolean checkIslandCollision(View car, View island) {
        Rect carRect = new Rect();
        car.getHitRect(carRect);

        Rect islandRect = new Rect();
        island.getHitRect(islandRect);
        // Робимо зону контакту трохи дружньою для дитячого пальчика
        islandRect.inset(-12, -12);

        return Rect.intersects(carRect, islandRect);
    }

    private void onSyllableMerged() {
        isMerged = true;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();
        tvSoundBubble.animate().alpha(0f).setDuration(120).start();

        SyllableTask task = tasks.get(currentTaskIndex);

        // Пристиковуємо машинку впритул до острівця
        float dockedX = targetIslandView.getX() - carView.getWidth() * 0.78f;
        carView.animate()
                .x(dockedX)
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(150)
                .start();

        // Озвучуємо злитий склад: «МА!»
        soundManager.playSound(task.getSoundResultRes());

        // Збільшуємо зірочки
        int newStars = progressManager.addStar();
        tvStars.setText(String.valueOf(newStars));

        // Салют конфеті та схвалення
        confettiView.burst();
        carView.postDelayed(() -> soundManager.playSound(R.raw.snd_success), 350);
        carView.postDelayed(() -> soundManager.playSound(R.raw.snd_praise), 750);

        // Показуємо вікно з великим складом
        carView.postDelayed(() -> showWinOverlay(task), 450);
    }

    private void showWinOverlay(SyllableTask task) {
        tvWinSyllable.setText(task.getResultSyllable());
        tvWinSubtitle.setText(getString(
                R.string.syllable_friends_fmt,
                task.getConsonant(),
                task.getVowel(),
                task.getResultSyllable()
        ));

        winOverlay.setVisibility(View.VISIBLE);
        winCard.setScaleX(0.5f);
        winCard.setScaleY(0.5f);
        winCard.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(350)
                .setInterpolator(new OvershootInterpolator())
                .start();

        lottieBurst.playAnimation();
    }

    private void hideWinOverlay() {
        winOverlay.setVisibility(View.GONE);
    }

    @Override
    protected void onPause() {
        soundManager.stopLoop();
        super.onPause();
    }
}
