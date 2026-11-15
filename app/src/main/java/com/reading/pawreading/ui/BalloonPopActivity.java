package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.CycleInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Ідея 2: Міні-гра «Повітряні кульки» (Keepy Uppy стиль Bluey).
 * Голос називає склад або слово, а по небу плавно летять 3 різнокольорові кульки.
 * Дитина знаходить очима потрібний напис і лускає кульку пальчиком!
 */
public class BalloonPopActivity extends BaseChildActivity {

    private static final int[] BALLOON_DRAWABLES = {
            R.drawable.ic_balloon_coral,
            R.drawable.ic_balloon_blue,
            R.drawable.ic_balloon_amber,
            R.drawable.ic_balloon_purple,
            R.drawable.ic_balloon_emerald
    };

    private static class FloatingBalloon {
        FrameLayout view;
        BalloonTask.BalloonChoice choice;
        float baseX;
        float y;
        float speedY;
        float phase;
    }

    private FrameLayout balloonsStage;
    private LinearLayout seriesProgressRow;
    private TextView tvStars;
    private ImageView ivPuppyHelper;
    private ConfettiView confettiView;
    private BubblePartyOverlayView bubblePartyView;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<BalloonTask> tasks;
    private int currentIndex = 0;
    private final List<FloatingBalloon> activeBalloons = new ArrayList<>();
    private ValueAnimator flightAnimator;
    private long lastTickMs = 0L;
    private boolean roundSolved = false;
    private int wrongTapsInRound = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_balloon_pop);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        tasks = LevelRepository.getBalloonTasks();

        balloonsStage = findViewById(R.id.balloonsStage);
        seriesProgressRow = findViewById(R.id.seriesProgressRow);
        tvStars = findViewById(R.id.tvStars);
        ivPuppyHelper = findViewById(R.id.ivPuppyHelper);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

        tvStars.setText(String.valueOf(progressManager.getStars()));
        updateSeriesProgressDots(progressManager.getStars());

        preloadAudio();
        setupControls();

        balloonsStage.post(() -> startBalloonRound(true));
    }

    private void preloadAudio() {
        soundManager.preload(R.raw.prompt_balloon, R.raw.prompt_bonus);
        for (BalloonTask task : tasks) {
            for (BalloonTask.BalloonChoice c : task.getShuffledChoices()) {
                soundManager.preload(c.getAudioResId());
            }
        }
    }

    private void setupControls() {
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
            playTargetPrompt();
        });

        ivPuppyHelper.setOnClickListener(v -> {
            v.animate().scaleX(1.16f).scaleY(1.16f).setDuration(120)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(150).start())
                    .start();
            playTargetPrompt();
        });
    }

    private void playTargetPrompt() {
        BalloonTask task = tasks.get(currentIndex);
        soundManager.playSound(task.getTargetAudioResId());
    }

    private void startBalloonRound(boolean isInitialLaunch) {
        if (flightAnimator != null) {
            flightAnimator.cancel();
        }
        balloonsStage.removeAllViews();
        activeBalloons.clear();
        roundSolved = false;
        wrongTapsInRound = 0;

        BalloonTask task = tasks.get(currentIndex);
        List<BalloonTask.BalloonChoice> choices = task.getShuffledChoices();

        int stageW = Math.max(balloonsStage.getWidth(), dpToPx(300));
        int stageH = Math.max(balloonsStage.getHeight(), dpToPx(500));
        int balloonW = dpToPx(106);
        int balloonH = dpToPx(134);

        float laneWidth = stageW / 3f;
        float density = getResources().getDisplayMetrics().density;

        for (int i = 0; i < choices.size(); i++) {
            BalloonTask.BalloonChoice choice = choices.get(i);
            FrameLayout balloonContainer = createBalloonView(
                    choice, BALLOON_DRAWABLES[(currentIndex + i) % BALLOON_DRAWABLES.length],
                    balloonW, balloonH
            );

            FloatingBalloon fb = new FloatingBalloon();
            fb.view = balloonContainer;
            fb.choice = choice;
            fb.baseX = (i * laneWidth) + (laneWidth - balloonW) * 0.5f;
            fb.y = stageH * (0.68f + (i % 2) * 0.16f);
            fb.speedY = (44f + (i * 7f)) * density;
            fb.phase = i * 2.1f;

            balloonContainer.setX(fb.baseX);
            balloonContainer.setY(fb.y);

            balloonsStage.addView(balloonContainer);
            activeBalloons.add(fb);
        }

        // Послідовно озвучуємо підказку на старті або цільовий склад після паузи між раундами
        if (isInitialLaunch) {
            soundManager.playSequence(
                    SoundManager.pauseStep(260L, null),
                    SoundManager.step(R.raw.prompt_balloon, 460L),
                    SoundManager.step(task.getTargetAudioResId(), 0L)
            );
        } else {
            soundManager.playVoiceAfterPause(task.getTargetAudioResId(), 420L);
        }

        lastTickMs = System.currentTimeMillis();
        flightAnimator = ValueAnimator.ofFloat(0f, 1f);
        flightAnimator.setDuration(60000L);
        flightAnimator.setRepeatCount(ValueAnimator.INFINITE);
        flightAnimator.setInterpolator(new LinearInterpolator());
        flightAnimator.addUpdateListener(anim -> {
            long now = System.currentTimeMillis();
            float dt = Math.min(0.05f, (now - lastTickMs) / 1000f);
            lastTickMs = now;
            if (roundSolved) return;

            for (FloatingBalloon fb : activeBalloons) {
                fb.y -= fb.speedY * dt;
                fb.phase += dt * 2.2f;
                if (fb.y < -balloonH * 0.85f) {
                    fb.y = stageH + dpToPx(20);
                }
                float swayX = (float) Math.sin(fb.phase) * dpToPx(10);
                fb.view.setX(fb.baseX + swayX);
                fb.view.setY(fb.y);
            }
        });
        flightAnimator.start();
    }

    private FrameLayout createBalloonView(
            BalloonTask.BalloonChoice choice, int drawableRes, int wPx, int hPx
    ) {
        FrameLayout box = new FrameLayout(this);
        box.setLayoutParams(new FrameLayout.LayoutParams(wPx, hPx));

        ImageView img = new ImageView(this);
        img.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        img.setScaleType(ImageView.ScaleType.FIT_XY);
        img.setImageResource(drawableRes);

        TextView tv = new TextView(this);
        FrameLayout.LayoutParams tvLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dpToPx(86)
        );
        tvLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        tv.setLayoutParams(tvLp);
        tv.setGravity(Gravity.CENTER);
        tv.setText(choice.getText());
        tv.setTextColor(Color.WHITE);
        float sp = choice.getText().length() <= 2 ? 32f : (choice.getText().length() == 3 ? 25f : 21f);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        tv.setShadowLayer(4f, 0f, 2f, 0x55000000);

        box.addView(img);
        box.addView(tv);

        box.setOnClickListener(v -> onBalloonTapped(box, choice));
        return box;
    }

    private void onBalloonTapped(FrameLayout balloonView, BalloonTask.BalloonChoice choice) {
        if (roundSolved) return;

        if (choice.isCorrect()) {
            roundSolved = true;
            if (flightAnimator != null) {
                flightAnimator.cancel();
            }

            soundManager.playEffect(R.raw.snd_pop);

            balloonView.animate()
                    .scaleX(1.45f)
                    .scaleY(1.45f)
                    .alpha(0f)
                    .setDuration(220)
                    .start();

            ivPuppyHelper.animate()
                    .translationY(-dpToPx(20))
                    .setDuration(150)
                    .withEndAction(() -> ivPuppyHelper.animate().translationY(0f).setDuration(180).start())
                    .start();

            progressManager.recordAttemptResult(choice.getText(), wrongTapsInRound == 0);
            int updatedStars = progressManager.addStar();
            tvStars.setText(String.valueOf(updatedStars));
            updateSeriesProgressDots(updatedStars);

            confettiView.burst();

            boolean startParty = progressManager.isBubblePartyMilestone(updatedStars);
            List<SoundManager.AudioStep> winSteps = Arrays.asList(
                    SoundManager.pauseStep(120L, null),
                    SoundManager.step(choice.getAudioResId(), 320L),
                    SoundManager.step(R.raw.snd_success, 350L),
                    SoundManager.step(soundManager.pickRandomPraiseResId(), 650L)
            );

            soundManager.playSequence(winSteps, () -> {
                if (isFinishing() || isDestroyed()) return;
                if (startParty) {
                    bubblePartyView.startBubbleParty(soundManager, () ->
                            handler.postDelayed(() -> {
                                currentIndex = (currentIndex + 1) % tasks.size();
                                startBalloonRound(false);
                            }, 600L)
                    );
                } else {
                    currentIndex = (currentIndex + 1) % tasks.size();
                    startBalloonRound(false);
                }
            });
        } else {
            wrongTapsInRound++;
            ObjectAnimator bounce = ObjectAnimator.ofFloat(balloonView, "rotation", 0f, 12f);
            bounce.setDuration(320);
            bounce.setInterpolator(new CycleInterpolator(2f));
            bounce.start();

            // Озвучуємо склад на натиснутій кульці, робимо паузу 450мс і нагадуємо цільовий!
            BalloonTask currentTask = tasks.get(currentIndex);
            soundManager.playSequence(
                    SoundManager.step(choice.getAudioResId(), 450L),
                    SoundManager.step(currentTask.getTargetAudioResId(), 0L)
            );

            // М'яка візуальна підказка після 2 помилок
            if (wrongTapsInRound >= 2) {
                for (FloatingBalloon fb : activeBalloons) {
                    if (fb.choice.isCorrect()) {
                        fb.view.animate()
                                .scaleX(1.18f).scaleY(1.18f)
                                .setDuration(260)
                                .setInterpolator(new OvershootInterpolator())
                                .start();
                    }
                }
            }
        }
    }

    private void updateSeriesProgressDots(int stars) {
        if (seriesProgressRow == null) return;
        seriesProgressRow.removeAllViews();
        int stepInFive = stars % 5;
        for (int i = 0; i < 5; i++) {
            ImageView dot = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dpToPx(20), dpToPx(20));
            if (i > 0) {
                lp.setMarginStart(dpToPx(6));
            }
            dot.setLayoutParams(lp);
            dot.setImageResource(R.drawable.ic_star);
            boolean lit = (stars > 0 && stepInFive == 0) || (i < stepInFive);
            dot.setAlpha(lit ? 1.0f : 0.25f);
            seriesProgressRow.addView(dot);
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (flightAnimator != null) {
            flightAnimator.cancel();
        }
        super.onDestroy();
    }
}
