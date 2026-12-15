package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.ports.FeedbackPorts;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.BalloonSkySceneView;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;
import com.reading.pawreading.ui.view.FoilBalloonView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Друга гра: «Повітряні кульки» (v3.0 — Паралакс-небо та 3D-фольговані кульки із Тосею):
 * - 5 казкових форм глянцевих кульок: Зірочка, Сердечко, Сонечко, Котик та Ведмедик
 * - 3-шаровий паралакс-небосхил із променями сонця та далекими монгольф'єрами
 * - Ефект лопання «Sparkle Puff & Float Strings» із зоряним пилом і плануючою донизу стрічкою
 */
public class BalloonPopActivity extends BaseChildActivity {

    private static final FoilBalloonView.Shape[] BALLOON_SHAPES = {
            FoilBalloonView.Shape.HEART,
            FoilBalloonView.Shape.STAR,
            FoilBalloonView.Shape.KITTY,
            FoilBalloonView.Shape.BEAR,
            FoilBalloonView.Shape.SUN
    };

    // Палітри 3D-глянцю: {світлий блік, основний тон, глибока тінь}
    private static final int[][] BALLOON_PALETTES = {
            {0xFFFF99AC, 0xFFF43F5E, 0xFFBE123C}, // Coral Rose
            {0xFF93C5FD, 0xFF3B82F6, 0xFF1D4ED8}, // Sky Blue
            {0xFFFDE68A, 0xFFF59E0B, 0xFFB45309}, // Sunny Amber
            {0xFFD8B4FE, 0xFF8B5CF6, 0xFF6D28D9}, // Lavender Purple
            {0xFF6EE7B7, 0xFF10B981, 0xFF047857}  // Emerald Mint
    };

    private static class FloatingBalloon {
        FrameLayout view;
        FoilBalloonView foilView;
        BalloonTask.BalloonChoice choice;
        float baseX;
        float y;
        float speedY;
        float phase;
    }

    private BalloonSkySceneView balloonSkySceneView;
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
    private boolean flightStarted = false;
    private boolean pendingResumeLaunch = false;
    private boolean pendingAdvanceAfterParty = false;
    private boolean replacingPrompt = false;
    private final FeedbackPorts.RoundTransitionGate postPopGate = new FeedbackPorts.RoundTransitionGate();
    private int wrongTapsInRound = 0;
    private final Runnable advanceRoundRunnable = this::advanceToNextRound;

    private final Runnable idleHintRunnable = new Runnable() {
        @Override
        public void run() {
            if (isActivityActive() && !roundSolved) {
                mascotHint();
                for (FloatingBalloon fb : activeBalloons) {
                    if (fb.choice.isCorrect()) {
                        JuicyTouchHelper.bounceJoyfully(fb.view);
                        break;
                    }
                }
                handler.postDelayed(this, 5500L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_balloon_pop);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        tasks = LevelRepository.getBalloonTasks();
        currentIndex = restoreClampedIndex(savedInstanceState, STATE_TASK_INDEX, tasks.size());

        balloonSkySceneView = findViewById(R.id.balloonSkySceneView);
        balloonsStage = findViewById(R.id.balloonsStage);
        seriesProgressRow = findViewById(R.id.seriesProgressRow);
        tvStars = findViewById(R.id.tvStars);
        ivPuppyHelper = findViewById(R.id.ivPuppyHelper);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

        // Прибираємо статичні хмаринки, бо BalloonSkySceneView малює 3 живі паралакс-шари!
        View cloudL = findViewById(R.id.ivCloudLeft);
        View cloudR = findViewById(R.id.ivCloudRight);
        if (cloudL != null) cloudL.setAlpha(0.35f);
        if (cloudR != null) cloudR.setAlpha(0.35f);

        tvStars.setText(String.valueOf(progressManager.getStars()));
        updateSeriesProgressDots(progressManager.getStars());

        preloadAudio();
        setupControls();

        balloonsStage.post(() -> { if (!isFinishing() && !isDestroyed()) startBalloonRound(savedInstanceState == null); });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TASK_INDEX, currentIndex);
    }

    private void preloadAudio() {
        soundManager.preload(R.raw.prompt_balloon, R.raw.snd_success);
        for (BalloonTask task : tasks) {
            for (BalloonTask.BalloonChoice c : task.getShuffledChoices()) {
                soundManager.preload(c.getAudioResId());
            }
        }
    }

    private void setupControls() {
        findViewById(R.id.btnHome).setOnClickListener(v ->
                navigateToHome(soundManager, false, MainActivity.class));

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(v -> playTargetPrompt());

        ivPuppyHelper.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            playTargetPrompt();
        });
    }

    private void playTargetPrompt() {
        if (roundSolved || isFinishing() || isDestroyed()) return;
        mascotListen(1600L);
        BalloonTask task = tasks.get(currentIndex);
        if (!flightStarted) {
            replacingPrompt = true;
            soundManager.playSequence(
                    Arrays.asList(SoundManager.step(task.getTargetAudioResId(), 150L)),
                    this::launchBalloonsFlight,
                    this::onIntroCancelled
            );
            replacingPrompt = false;
        } else {
            soundManager.playSound(task.getTargetAudioResId());
        }
        scheduleIdleHint();
    }

    private void scheduleIdleHint() {
        handler.removeCallbacks(idleHintRunnable);
        if (isActivityActive() && !roundSolved && wrongTapsInRound > 0) {
            handler.postDelayed(idleHintRunnable, 5200L);
        }
    }

    private void startBalloonRound(boolean isInitialLaunch) {
        if (isFinishing() || isDestroyed()) return;
        handler.removeCallbacks(idleHintRunnable);
        if (flightAnimator != null) flightAnimator.cancel();
        balloonsStage.removeAllViews();
        activeBalloons.clear();
        roundSolved = false;
        flightStarted = false;
        pendingResumeLaunch = false;
        pendingAdvanceAfterParty = false;
        postPopGate.reset();
        wrongTapsInRound = 0;

        BalloonTask task = tasks.get(currentIndex);
        List<BalloonTask.BalloonChoice> choices = task.getShuffledChoices();

        int stageW = Math.max(balloonsStage.getWidth(), dpToPx(300));
        int stageH = Math.max(balloonsStage.getHeight(), dpToPx(220));
        int balloonW = getResources().getDimensionPixelSize(R.dimen.balloon_width);
        int balloonH = getResources().getDimensionPixelSize(R.dimen.balloon_height);

        float laneWidth = stageW / 3f;
        float density = getResources().getDisplayMetrics().density;

        for (int i = 0; i < choices.size(); i++) {
            BalloonTask.BalloonChoice choice = choices.get(i);
            FoilBalloonView.Shape shape = BALLOON_SHAPES[(currentIndex + i) % BALLOON_SHAPES.length];
            int[] palette = BALLOON_PALETTES[(currentIndex * 2 + i) % BALLOON_PALETTES.length];

            FloatingBalloon fb = createBalloonView(choice, shape, palette, balloonW, balloonH);
            fb.baseX = (i * laneWidth) + (laneWidth - balloonW) * 0.5f;
            // Початкова позиція внизу під екраном: кульки з'являються та злітають ТІЛЬКИ ПІСЛЯ завершення пояснення!
            fb.y = stageH + dpToPx(30) + (i * dpToPx(28));
            fb.speedY = (42f + (i * 7f)) * density;
            fb.phase = i * 2.1f;

            fb.view.setX(fb.baseX);
            fb.view.setY(fb.y);
            fb.view.setAlpha(0f);
            fb.view.setEnabled(false);

            balloonsStage.addView(fb.view);
            activeBalloons.add(fb);
        }

        // Пояснення Тосі: кульки НЕ злітають, доки Тося не закінчить пояснення та назву складу!
        if (!isResumed) {
            pendingResumeLaunch = true;
            return;
        }
        mascotListen(isInitialLaunch ? 5200L : 1600L);
        List<SoundManager.AudioStep> intro = isInitialLaunch
                ? Arrays.asList(SoundManager.pauseStep(260L, null), SoundManager.step(R.raw.prompt_balloon, 350L), SoundManager.step(task.getTargetAudioResId(), 150L))
                : Arrays.asList(SoundManager.pauseStep(250L, null), SoundManager.step(task.getTargetAudioResId(), 150L));
        soundManager.playSequence(intro, this::launchBalloonsFlight, this::onIntroCancelled);
    }

    private void onIntroCancelled() {
        if (replacingPrompt || isFinishing() || isDestroyed() || roundSolved || flightStarted) return;
        if (isResumed) launchBalloonsFlight();
        else pendingResumeLaunch = true;
    }

    private void launchBalloonsFlight() {
        if (isFinishing() || isDestroyed() || roundSolved || flightStarted) return;
        flightStarted = true;
        pendingResumeLaunch = false;

        int stageH = Math.max(balloonsStage.getHeight(), dpToPx(220));
        int balloonH = getResources().getDimensionPixelSize(R.dimen.balloon_height);

        for (int i = 0; i < activeBalloons.size(); i++) {
            FloatingBalloon fb = activeBalloons.get(i);
            fb.y = stageH * (0.64f + (i % 2) * 0.16f);
            fb.view.setY(fb.y);
            fb.view.setEnabled(true);
            fb.view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(360).start();
        }

        scheduleIdleHint();

        lastTickMs = System.currentTimeMillis();
        if (flightAnimator != null) flightAnimator.cancel();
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
                float swayX = (float) Math.sin(fb.phase) * dpToPx(11);
                float gentleTilt = (float) Math.cos(fb.phase) * 4.5f;
                fb.view.setX(fb.baseX + swayX);
                fb.view.setY(fb.y);
                fb.view.setRotation(gentleTilt);
            }
        });
        flightAnimator.start();
    }

    private FloatingBalloon createBalloonView(
            BalloonTask.BalloonChoice choice, FoilBalloonView.Shape shape, int[] palette, int wPx, int hPx
    ) {
        FrameLayout box = new FrameLayout(this);
        box.setLayoutParams(new FrameLayout.LayoutParams(wPx, hPx));

        FoilBalloonView foil = new FoilBalloonView(this);
        foil.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        foil.configure(shape, palette[0], palette[1], palette[2]);

        TextView tv = new TextView(this);
        FrameLayout.LayoutParams tvLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, (int) (hPx * 0.70f));
        tvLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        tv.setLayoutParams(tvLp);
        tv.setGravity(Gravity.CENTER);
        tv.setText(choice.getText());
        tv.setTextColor(Color.WHITE);
        float sp = choice.getText().length() <= 2 ? 31f : (choice.getText().length() == 3 ? 24f : 20f);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        tv.setShadowLayer(5f, 0f, 2f, 0x66000000);

        box.addView(foil);
        box.addView(tv);
        JuicyTouchHelper.attach(box);

        FloatingBalloon fb = new FloatingBalloon();
        fb.view = box;
        fb.foilView = foil;
        fb.choice = choice;

        box.setOnClickListener(v -> onBalloonTapped(fb));
        return fb;
    }

    private void onBalloonTapped(FloatingBalloon tapped) {
        if (roundSolved) return;
        handler.removeCallbacks(idleHintRunnable);

        FrameLayout balloonView = tapped.view;
        BalloonTask.BalloonChoice choice = tapped.choice;

        if (choice.isCorrect()) {
            roundSolved = true;
            if (flightAnimator != null) flightAnimator.cancel();

            soundManager.playEffectPitched(R.raw.snd_pop, 1.15f, 0.95f);

            // Ефект «Sparkle Puff & Float Strings» точно в місці лопання кульки!
            float popCx = balloonView.getX() + balloonView.getWidth() * 0.5f;
            float popCy = balloonView.getY() + balloonView.getHeight() * 0.36f;
            if (balloonSkySceneView != null) {
                balloonSkySceneView.spawnPopEffect(popCx, popCy, tapped.foilView.getPrimaryColor());
            }

            int[] winLoc = new int[2], confLoc = new int[2];
            balloonView.getLocationInWindow(winLoc);
            confettiView.getLocationInWindow(confLoc);
            confettiView.burstAt(
                    winLoc[0] - confLoc[0] + balloonView.getWidth() * 0.5f,
                    winLoc[1] - confLoc[1] + balloonView.getHeight() * 0.36f,
                    (currentIndex % 2 == 0) ? ConfettiView.Theme.DANDELION_PUFFS : ConfettiView.Theme.RAINBOW_STARS
            );

            balloonView.animate().scaleX(1.48f).scaleY(1.48f).alpha(0f).setDuration(200).start();

            mascotCelebrate();
            ivPuppyHelper.animate().translationY(-dpToPx(20)).setDuration(150)
                    .withEndAction(() -> ivPuppyHelper.animate().translationY(0f).setDuration(180).start()).start();

            progressManager.recordAttemptResult(choice.getText(), wrongTapsInRound == 0);
            int updatedStars = progressManager.addStar();
            tvStars.setText(String.valueOf(updatedStars));
            updateSeriesProgressDots(updatedStars);

            postPopGate.arm(progressManager.isBubblePartyMilestone(updatedStars));
            List<SoundManager.AudioStep> winSteps = Arrays.asList(
                    SoundManager.pauseStep(120L, null),
                    SoundManager.step(choice.getAudioResId(), 320L),
                    SoundManager.step(R.raw.snd_success, 350L),
                    SoundManager.step(soundManager.pickRandomPraiseResId(), 650L)
            );
            soundManager.playSequence(winSteps, this::finishRoundTransition, this::onWinCancelled);
        } else {
            wrongTapsInRound++;
            mascotEncourage();
            scheduleIdleHint();

            ObjectAnimator bounce = ObjectAnimator.ofFloat(balloonView, "rotation", 0f, 12f);
            bounce.setDuration(320);
            bounce.setInterpolator(new CycleInterpolator(2f));
            bounce.start();

            BalloonTask currentTask = tasks.get(currentIndex);
            soundManager.playSequence(
                    SoundManager.step(choice.getAudioResId(), 450L),
                    SoundManager.step(currentTask.getTargetAudioResId(), 0L)
            );

            if (wrongTapsInRound >= 2) {
                mascotHint();
                for (FloatingBalloon fb : activeBalloons) {
                    if (fb.choice.isCorrect()) {
                        fb.view.animate().scaleX(1.18f).scaleY(1.18f).setDuration(260)
                                .setInterpolator(new OvershootInterpolator()).start();
                    }
                }
            }
        }
    }

    private void onWinCancelled() {
        if (!postPopGate.isPending() || isFinishing() || isDestroyed()) return;
        if (isResumed) handler.post(this::finishRoundTransition);
    }

    private void finishRoundTransition() {
        if (isFinishing() || isDestroyed()) return;
        postPopGate.consumeAndRun(
                () -> bubblePartyView.startBubbleParty(soundManager, () -> {
                    if (!isActivityActive()) { postPopGate.arm(false); return; }
                    pendingAdvanceAfterParty = true;
                    handler.postDelayed(advanceRoundRunnable, 600L);
                }),
                this::advanceToNextRound
        );
    }

    private void advanceToNextRound() {
        pendingAdvanceAfterParty = false;
        if (isFinishing() || isDestroyed()) return;
        if (!isResumed) { postPopGate.arm(false); return; }
        currentIndex = (currentIndex + 1) % tasks.size();
        startBalloonRound(false);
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

    @Override
    protected void onResume() {
        super.onResume();
        if (postPopGate.isPending()) {
            finishRoundTransition();
        } else if (pendingResumeLaunch) {
            pendingResumeLaunch = false;
            launchBalloonsFlight();
        } else {
            if (flightAnimator != null && flightAnimator.isPaused()) { lastTickMs = System.currentTimeMillis(); flightAnimator.resume(); }
            if (flightStarted && !roundSolved) scheduleIdleHint();
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(idleHintRunnable);
        if (pendingAdvanceAfterParty) { handler.removeCallbacks(advanceRoundRunnable); pendingAdvanceAfterParty = false; postPopGate.arm(false); }
        if (flightAnimator != null && flightAnimator.isRunning()) flightAnimator.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (flightAnimator != null) flightAnimator.cancel();
        super.onDestroy();
    }
}
