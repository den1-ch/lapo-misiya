package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import com.airbnb.lottie.LottieAnimationView;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Механіка 1: «Місток-Потягушка» (v2.0 з живими хмаринками, помічником-цуценям,
 * авто-підказкою руху та святом бульбашок кожні 5 зірочок).
 */
public class SyllableBridgeActivity extends BaseChildActivity {

    private View carView;
    private ImageView ivPuppyCarSprite;
    private View targetIslandView;
    private TextView tvCarLetter;
    private TextView tvTargetLetter;
    private TextView tvSoundBubble;
    private TextView tvStars;
    private ImageView ivPuppyHelper;

    private View winOverlay;
    private View winCard;
    private TextView tvWinSyllable;
    private TextView tvWinSubtitle;
    private LottieAnimationView lottieBurst;
    private ConfettiView confettiView;
    private BubblePartyOverlayView bubblePartyView;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private List<SyllableTask> tasks;
    private int currentTaskIndex = 0;

    private float startCarX = 0f;
    private float downLocalX = 0f;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private boolean isMerged = false;

    private ObjectAnimator cloudLeftAnim;
    private ObjectAnimator cloudRightAnim;
    private ObjectAnimator mascotAnim;

    private final Runnable nudgeHintRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isMerged && activePointerId == MotionEvent.INVALID_POINTER_ID) {
                carView.animate()
                        .translationXBy(28f)
                        .setDuration(320)
                        .withEndAction(() -> carView.animate().x(startCarX).setDuration(320).start())
                        .start();
                handler.postDelayed(this, 6000L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_syllable_bridge);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        tasks = LevelRepository.getSyllableTasks();

        bindViews();
        startAmbientSceneAnimations();
        preloadAllSyllableAudio();
        loadCurrentTask(true);
        setupTouchControls();

        SyllableTask first = tasks.get(currentTaskIndex);
        soundManager.playSequence(
                SoundManager.pauseStep(280L, null),
                SoundManager.step(R.raw.prompt_bridge, 480L),
                SoundManager.step(first.getSoundResultRes(), 0L)
        );
    }

    private void bindViews() {
        carView = findViewById(R.id.carView);
        ivPuppyCarSprite = findViewById(R.id.ivPuppyCarSprite);
        targetIslandView = findViewById(R.id.targetIslandView);
        tvCarLetter = findViewById(R.id.tvCarLetter);
        tvTargetLetter = findViewById(R.id.tvTargetLetter);
        tvSoundBubble = findViewById(R.id.tvSoundBubble);
        tvStars = findViewById(R.id.tvStars);
        ivPuppyHelper = findViewById(R.id.ivPuppyHelper);

        winOverlay = findViewById(R.id.winOverlay);
        winCard = findViewById(R.id.winCard);
        tvWinSyllable = findViewById(R.id.tvWinSyllable);
        tvWinSubtitle = findViewById(R.id.tvWinSubtitle);
        lottieBurst = findViewById(R.id.lottieBurst);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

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

        ivPuppyHelper.setOnClickListener(v -> {
            v.animate().scaleX(1.18f).scaleY(1.18f).setDuration(120)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(150).start())
                    .start();
            soundManager.playSound(R.raw.prompt_bridge);
        });

        View btnReplay = findViewById(R.id.btnReplay);
        btnReplay.setOnClickListener(v -> {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            hideWinOverlay();
            resetCarPosition(false);
        });

        View btnNext = findViewById(R.id.btnNextSyllable);
        btnNext.setOnClickListener(v -> {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            hideWinOverlay();
            currentTaskIndex = (currentTaskIndex + 1) % tasks.size();
            loadCurrentTask(false);
            soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 450L);
        });
    }

    private void startAmbientSceneAnimations() {
        View cloudLeft = findViewById(R.id.ivCloudLeft);
        View cloudRight = findViewById(R.id.ivCloudRight);

        cloudLeftAnim = ObjectAnimator.ofFloat(cloudLeft, "translationX", 0f, 48f);
        cloudLeftAnim.setDuration(4500);
        cloudLeftAnim.setRepeatCount(ValueAnimator.INFINITE);
        cloudLeftAnim.setRepeatMode(ValueAnimator.REVERSE);
        cloudLeftAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        cloudLeftAnim.start();

        cloudRightAnim = ObjectAnimator.ofFloat(cloudRight, "translationX", 0f, -54f);
        cloudRightAnim.setDuration(5200);
        cloudRightAnim.setRepeatCount(ValueAnimator.INFINITE);
        cloudRightAnim.setRepeatMode(ValueAnimator.REVERSE);
        cloudRightAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        cloudRightAnim.start();

        mascotAnim = ObjectAnimator.ofFloat(ivPuppyHelper, "rotation", -5f, 5f);
        mascotAnim.setDuration(1300);
        mascotAnim.setRepeatCount(ValueAnimator.INFINITE);
        mascotAnim.setRepeatMode(ValueAnimator.REVERSE);
        mascotAnim.start();
    }

    private void preloadAllSyllableAudio() {
        soundManager.preload(R.raw.prompt_bridge, R.raw.prompt_bonus);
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

        scheduleHintNudge();
    }

    private void scheduleHintNudge() {
        handler.removeCallbacks(nudgeHintRunnable);
        handler.postDelayed(nudgeHintRunnable, 6000L);
    }

    private void resetCarPosition(boolean animatePopIn) {
        isMerged = false;
        carView.animate().cancel();
        carView.setX(startCarX);
        carView.setRotation(0f);
        ivPuppyCarSprite.setRotation(0f);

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
        scheduleHintNudge();
    }

    private void setupTouchControls() {
        carView.setOnTouchListener((view, event) -> {
            if (isMerged) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    handler.removeCallbacks(nudgeHintRunnable);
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

                    // Ефект їзди моторчика машинки під час руху
                    float rockAngle = (float) Math.sin(clampedX * 0.08f) * 3.5f;
                    ivPuppyCarSprite.setRotation(rockAngle);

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
        ivPuppyCarSprite.setRotation(0f);
        tvSoundBubble.animate().alpha(0f).setDuration(150).start();

        if (!isMerged) {
            carView.animate()
                    .x(startCarX)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(350)
                    .setInterpolator(new OvershootInterpolator(1.2f))
                    .start();
            scheduleHintNudge();
        }
    }

    private boolean checkIslandCollision(View car, View island) {
        Rect carRect = new Rect();
        car.getHitRect(carRect);

        Rect islandRect = new Rect();
        island.getHitRect(islandRect);
        islandRect.inset(-12, -12);

        return Rect.intersects(carRect, islandRect);
    }

    private void onSyllableMerged() {
        isMerged = true;
        handler.removeCallbacks(nudgeHintRunnable);
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();
        ivPuppyCarSprite.setRotation(0f);
        tvSoundBubble.animate().alpha(0f).setDuration(120).start();

        SyllableTask task = tasks.get(currentTaskIndex);

        float dockedX = targetIslandView.getX() - carView.getWidth() * 0.78f;
        carView.animate()
                .x(dockedX)
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(150)
                .start();

        // Помічник радісно підстрибує
        ivPuppyHelper.animate()
                .translationY(-22f)
                .setDuration(160)
                .withEndAction(() -> ivPuppyHelper.animate().translationY(0f).setDuration(180).start())
                .start();

        progressManager.recordAttemptResult(task.getResultSyllable(), true);

        int newStars = progressManager.addStar();
        tvStars.setText(String.valueOf(newStars));
        confettiView.burst();

        boolean milestone = progressManager.isBubblePartyMilestone(newStars);
        List<SoundManager.AudioStep> winSteps = Arrays.asList(
                SoundManager.step(task.getSoundResultRes(), 340L),
                SoundManager.pauseStep(80L, () -> showWinOverlay(task)),
                SoundManager.step(R.raw.snd_success, 350L),
                SoundManager.step(soundManager.pickRandomPraiseResId(), 600L)
        );

        soundManager.playSequence(winSteps, () -> {
            if (!isFinishing() && !isDestroyed() && milestone) {
                bubblePartyView.startBubbleParty(soundManager);
            }
        });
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

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (cloudLeftAnim != null) cloudLeftAnim.cancel();
        if (cloudRightAnim != null) cloudRightAnim.cancel();
        if (mascotAnim != null) mascotAnim.cancel();
        super.onDestroy();
    }
}
