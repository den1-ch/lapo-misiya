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
import android.view.animation.CycleInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.airbnb.lottie.LottieAnimationView;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.ui.view.BridgeRiverView;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Перша гра: «Місток складів» (v2.5 Повний редизайн):
 * - Жива казкова річка з хвильками, берегом та дерев'яним містком із веселковими дощечками
 * - Горизонтальний рятувальний пікап цуценяти з обертовими колесами та синім кубиком приголосної
 * - 2 режими: «1 • Місток» (пряме злиття) та «2 • Острови» (вибір потрібної голосної на розвилці)
 * - Магнітне злиття прямо в сцені (без темного попапу!) + жива картинка слова-прикладу (МА -> МАК)
 */
public class SyllableBridgeActivity extends BaseChildActivity {

    private View playgroundContainer;
    private BridgeRiverView bridgeRiverView;
    private View carView;
    private ImageView ivPuppyCarSprite;
    private ImageView ivWheelRear;
    private ImageView ivWheelFront;
    private TextView tvCarLetter;

    private View targetIslandView;
    private TextView tvTargetLetter;
    private View secondIslandView;
    private TextView tvSecondTargetLetter;

    private TextView pillBridgeMode1;
    private TextView pillBridgeMode2;

    private TextView tvSoundBubble;
    private TextView tvStars;
    private ImageView ivPuppyHelper;

    private View mergeResultBanner;
    private TextView tvWinSyllable;
    private TextView tvWinSubtitle;
    private TextView tvMergedWordLabel;
    private ImageView ivMergedWordPic;
    private View bottomActionRow;

    private LottieAnimationView lottieBurst;
    private ConfettiView confettiView;
    private BubblePartyOverlayView bubblePartyView;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private List<SyllableTask> tasks;
    private int currentTaskIndex = 0;
    private int currentBridgeMode = 1; // 1 = Прямий місток, 2 = Розвилка на 2 острови
    private boolean targetIsOnUpperIsland = true;
    private boolean hadWrongIslandTry = false;

    private float startCarX = 0f;
    private float startCarY = 0f;
    private float downRawX = 0f;
    private float downRawY = 0f;
    private float carDownX = 0f;
    private float carDownY = 0f;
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
                        .x(startCarX + dpToPx(22))
                        .setDuration(300)
                        .withEndAction(() -> carView.animate().x(startCarX).setDuration(300).start())
                        .start();
                bridgeRiverView.setBridgeState(0.18f, 0, false);
                handler.postDelayed(() -> {
                    if (!isMerged && activePointerId == MotionEvent.INVALID_POINTER_ID) {
                        bridgeRiverView.setBridgeState(0f, 0, false);
                    }
                }, 620L);
                handler.postDelayed(this, 6500L);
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
        setupTouchControls();

        playgroundContainer.post(() -> {
            loadCurrentTask(true);
            SyllableTask first = tasks.get(currentTaskIndex);
            soundManager.playSequence(
                    SoundManager.pauseStep(260L, null),
                    SoundManager.step(R.raw.prompt_bridge, 480L),
                    SoundManager.step(first.getSoundResultRes(), 0L)
            );
        });
    }

    private void bindViews() {
        playgroundContainer = findViewById(R.id.playgroundContainer);
        bridgeRiverView = findViewById(R.id.bridgeRiverView);
        carView = findViewById(R.id.carView);
        ivPuppyCarSprite = findViewById(R.id.ivPuppyCarSprite);
        ivWheelRear = findViewById(R.id.ivWheelRear);
        ivWheelFront = findViewById(R.id.ivWheelFront);
        tvCarLetter = findViewById(R.id.tvCarLetter);

        targetIslandView = findViewById(R.id.targetIslandView);
        tvTargetLetter = findViewById(R.id.tvTargetLetter);
        secondIslandView = findViewById(R.id.secondIslandView);
        tvSecondTargetLetter = findViewById(R.id.tvSecondTargetLetter);

        pillBridgeMode1 = findViewById(R.id.pillBridgeMode1);
        pillBridgeMode2 = findViewById(R.id.pillBridgeMode2);

        tvSoundBubble = findViewById(R.id.tvSoundBubble);
        tvStars = findViewById(R.id.tvStars);
        ivPuppyHelper = findViewById(R.id.ivPuppyHelper);

        mergeResultBanner = findViewById(R.id.mergeResultBanner);
        tvWinSyllable = findViewById(R.id.tvWinSyllable);
        tvWinSubtitle = findViewById(R.id.tvWinSubtitle);
        tvMergedWordLabel = findViewById(R.id.tvMergedWordLabel);
        ivMergedWordPic = findViewById(R.id.ivMergedWordPic);
        bottomActionRow = findViewById(R.id.bottomActionRow);

        lottieBurst = findViewById(R.id.lottieBurst);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

        tvStars.setText(String.valueOf(progressManager.getStars()));

        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(v -> {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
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

        pillBridgeMode1.setOnClickListener(v -> switchBridgeMode(1));
        pillBridgeMode2.setOnClickListener(v -> switchBridgeMode(2));

        targetIslandView.setOnClickListener(v -> {
            bounceSmall(v);
            soundManager.playSound(tasks.get(currentTaskIndex).getSoundVowelRes());
        });

        secondIslandView.setOnClickListener(v -> {
            bounceSmall(v);
            String dv = tasks.get(currentTaskIndex).getDistractorVowel();
            soundManager.playSound(LevelRepository.getPhonemeSoundRes(dv));
        });

        mergeResultBanner.setOnClickListener(v -> {
            bounceSmall(v);
            SyllableTask task = tasks.get(currentTaskIndex);
            soundManager.playSequence(
                    SoundManager.step(task.getSoundResultRes(), 340L),
                    SoundManager.step(task.getExampleWordAudioRes(), 0L)
            );
        });

        ivPuppyHelper.setOnClickListener(v -> {
            bounceSmall(v);
            SyllableTask task = tasks.get(currentTaskIndex);
            soundManager.playSequence(
                    SoundManager.step(R.raw.prompt_bridge, 420L),
                    SoundManager.step(task.getSoundResultRes(), 0L)
            );
        });

        View btnReplay = findViewById(R.id.btnReplay);
        btnReplay.setOnClickListener(v -> {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            loadCurrentTask(false);
            soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 380L);
        });

        View btnNext = findViewById(R.id.btnNextSyllable);
        btnNext.setOnClickListener(v -> {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            currentTaskIndex = (currentTaskIndex + 1) % tasks.size();
            loadCurrentTask(false);
            soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 450L);
        });
    }

    private void switchBridgeMode(int mode) {
        if (currentBridgeMode == mode) return;
        soundManager.cancelSequence();
        soundManager.playEffect(R.raw.snd_pop);
        currentBridgeMode = mode;

        boolean m1 = (mode == 1);
        pillBridgeMode1.setBackgroundResource(
                m1 ? R.drawable.bg_round_pill_active : R.drawable.bg_round_pill_inactive
        );
        pillBridgeMode1.setTextColor(ContextCompat.getColor(this, m1 ? R.color.white : R.color.text_navy));

        pillBridgeMode2.setBackgroundResource(
                !m1 ? R.drawable.bg_round_pill_active : R.drawable.bg_round_pill_inactive
        );
        pillBridgeMode2.setTextColor(ContextCompat.getColor(this, !m1 ? R.color.white : R.color.text_navy));

        bridgeRiverView.setForkMode(mode == 2);
        loadCurrentTask(false);
        soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 420L);
    }

    private void bounceSmall(View v) {
        v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(100)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(130).start())
                .start();
    }

    private void startAmbientSceneAnimations() {
        View cloudLeft = findViewById(R.id.ivCloudLeft);
        View cloudRight = findViewById(R.id.ivCloudRight);

        cloudLeftAnim = ObjectAnimator.ofFloat(cloudLeft, "translationX", 0f, 46f);
        cloudLeftAnim.setDuration(4500);
        cloudLeftAnim.setRepeatCount(ValueAnimator.INFINITE);
        cloudLeftAnim.setRepeatMode(ValueAnimator.REVERSE);
        cloudLeftAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        cloudLeftAnim.start();

        cloudRightAnim = ObjectAnimator.ofFloat(cloudRight, "translationX", 0f, -52f);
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
                    task.getSoundResultRes(),
                    task.getDistractorAudioRes(),
                    task.getExampleWordAudioRes()
            );
        }
    }

    private void loadCurrentTask(boolean isInitialLayout) {
        isMerged = false;
        hadWrongIslandTry = false;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();

        SyllableTask task = tasks.get(currentTaskIndex);
        tvCarLetter.setText(task.getConsonant());
        tvTargetLetter.setText(task.getVowel());
        tvSecondTargetLetter.setText(task.getDistractorVowel());

        String lowerConsonant = task.getConsonant().toLowerCase(new Locale("uk", "UA"));
        tvSoundBubble.setText(getString(R.string.dragging_sound_fmt, task.getConsonant(), lowerConsonant));
        tvSoundBubble.setAlpha(0f);

        mergeResultBanner.setVisibility(View.GONE);
        bottomActionRow.setVisibility(View.GONE);
        lottieBurst.setVisibility(View.GONE);

        targetIsOnUpperIsland = random.nextBoolean();
        bridgeRiverView.setForkMode(currentBridgeMode == 2);
        bridgeRiverView.setBridgeState(0f, 0, false);

        positionSceneActors(!isInitialLayout);
        scheduleHintNudge();
    }

    private void positionSceneActors(boolean animateCarPop) {
        int sceneW = Math.max(playgroundContainer.getWidth(), dpToPx(360));
        int carW = carView.getWidth() > 0 ? carView.getWidth() : dpToPx(146);
        int carH = carView.getHeight() > 0 ? carView.getHeight() : dpToPx(104);
        int islandW = targetIslandView.getWidth() > 0 ? targetIslandView.getWidth() : dpToPx(86);
        int islandH = targetIslandView.getHeight() > 0 ? targetIslandView.getHeight() : dpToPx(90);

        startCarX = dpToPx(14);
        startCarY = bridgeRiverView.getStartShoreCenterY() - carH * 0.62f;

        float islandX = sceneW - islandW - dpToPx(20);
        targetIslandView.setScaleX(1f);
        targetIslandView.setScaleY(1f);

        if (currentBridgeMode == 1) {
            secondIslandView.setVisibility(View.GONE);
            float singleY = bridgeRiverView.getSingleIslandCenterY() - islandH * 0.45f;
            targetIslandView.setX(islandX);
            targetIslandView.setY(singleY);
        } else {
            secondIslandView.setVisibility(View.VISIBLE);
            secondIslandView.setScaleX(1f);
            secondIslandView.setScaleY(1f);
            float upperY = bridgeRiverView.getUpperIslandCenterY() - islandH * 0.45f;
            float lowerY = bridgeRiverView.getLowerIslandCenterY() - islandH * 0.45f;

            if (targetIsOnUpperIsland) {
                targetIslandView.setX(islandX);
                targetIslandView.setY(upperY);
                secondIslandView.setX(islandX);
                secondIslandView.setY(lowerY);
            } else {
                targetIslandView.setX(islandX);
                targetIslandView.setY(lowerY);
                secondIslandView.setX(islandX);
                secondIslandView.setY(upperY);
            }
        }

        carView.animate().cancel();
        carView.setX(startCarX);
        carView.setY(startCarY);
        carView.setRotation(0f);
        ivPuppyCarSprite.setRotation(0f);
        ivWheelRear.setRotation(0f);
        ivWheelFront.setRotation(0f);

        if (animateCarPop) {
            carView.setScaleX(0.7f);
            carView.setScaleY(0.7f);
            carView.animate()
                    .scaleX(1f).scaleY(1f)
                    .setDuration(280)
                    .setInterpolator(new OvershootInterpolator())
                    .start();
        } else {
            carView.setScaleX(1f);
            carView.setScaleY(1f);
        }
    }

    private void scheduleHintNudge() {
        handler.removeCallbacks(nudgeHintRunnable);
        handler.postDelayed(nudgeHintRunnable, 6500L);
    }

    private void setupTouchControls() {
        carView.setOnTouchListener((view, event) -> {
            if (isMerged) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    handler.removeCallbacks(nudgeHintRunnable);
                    activePointerId = event.getPointerId(0);
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    carDownX = view.getX();
                    carDownY = view.getY();

                    SyllableTask task = tasks.get(currentTaskIndex);
                    soundManager.playLoop(task.getSoundConsonantLoopRes());

                    view.animate().scaleX(1.08f).scaleY(1.08f).setDuration(110).start();
                    tvSoundBubble.animate().alpha(1f).setDuration(140).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    if (event.getPointerId(0) != activePointerId) return true;

                    float dx = event.getRawX() - downRawX;
                    float dy = event.getRawY() - downRawY;

                    float maxAllowedX = targetIslandView.getX() - view.getWidth() * 0.25f;
                    float clampedX = Math.max(startCarX, Math.min(carDownX + dx, maxAllowedX));
                    view.setX(clampedX);

                    int branch = 0;
                    if (currentBridgeMode == 2) {
                        float minAllowedY = bridgeRiverView.getUpperIslandCenterY() - view.getHeight() * 0.78f;
                        float maxAllowedY = bridgeRiverView.getLowerIslandCenterY() - view.getHeight() * 0.22f;
                        float clampedY = Math.max(minAllowedY, Math.min(carDownY + dy, maxAllowedY));
                        view.setY(clampedY);
                        if (clampedX - startCarX > dpToPx(24)) {
                            branch = (clampedY < startCarY - dpToPx(10)) ? -1
                                    : (clampedY > startCarY + dpToPx(10) ? 1 : 0);
                        }
                    }

                    // Крутимо колеса пропорційно пройденому шляху та підсвічуємо дощечки мосту!
                    float distMoved = clampedX - startCarX;
                    float wheelDeg = distMoved * 1.35f;
                    ivWheelRear.setRotation(wheelDeg);
                    ivWheelFront.setRotation(wheelDeg);

                    float rockAngle = (float) Math.sin(distMoved * 0.07f) * 2.4f;
                    ivPuppyCarSprite.setRotation(rockAngle);

                    float dockSpan = Math.max(1f, (targetIslandView.getX() - view.getWidth() * 0.65f) - startCarX);
                    float progress = Math.max(0f, Math.min(1f, distMoved / dockSpan));
                    bridgeRiverView.setBridgeState(progress, branch, false);

                    if (checkIslandCollision(view, targetIslandView)) {
                        onSyllableMerged();
                    } else if (currentBridgeMode == 2
                            && secondIslandView.getVisibility() == View.VISIBLE
                            && checkIslandCollision(view, secondIslandView)) {
                        onWrongIslandReached();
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
        if (activePointerId == MotionEvent.INVALID_POINTER_ID && !isMerged) return;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();
        ivPuppyCarSprite.setRotation(0f);
        tvSoundBubble.animate().alpha(0f).setDuration(140).start();

        if (!isMerged) {
            bridgeRiverView.setBridgeState(0f, 0, false);
            carView.animate()
                    .x(startCarX)
                    .y(startCarY)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(340)
                    .setInterpolator(new OvershootInterpolator(1.1f))
                    .start();
            ivWheelRear.animate().rotation(0f).setDuration(340).start();
            ivWheelFront.animate().rotation(0f).setDuration(340).start();
            scheduleHintNudge();
        }
    }

    private void onWrongIslandReached() {
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        hadWrongIslandTry = true;
        soundManager.stopLoop();
        ivPuppyCarSprite.setRotation(0f);
        tvSoundBubble.animate().alpha(0f).setDuration(120).start();

        ObjectAnimator shake = ObjectAnimator.ofFloat(secondIslandView, "translationX", 0f, dpToPx(8));
        shake.setDuration(280);
        shake.setInterpolator(new CycleInterpolator(2f));
        shake.start();

        bridgeRiverView.setBridgeState(0f, 0, false);
        carView.animate()
                .x(startCarX)
                .y(startCarY)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(380)
                .setInterpolator(new OvershootInterpolator(1.1f))
                .start();

        // Озвучуємо, який склад/звук вийшов помилково, робимо паузу 450мс і нагадуємо потрібний склад!
        SyllableTask task = tasks.get(currentTaskIndex);
        soundManager.playSequence(
                SoundManager.step(task.getDistractorAudioRes(), 450L),
                SoundManager.step(task.getSoundResultRes(), 0L)
        );
        scheduleHintNudge();
    }

    private boolean checkIslandCollision(View car, View island) {
        Rect carRect = new Rect();
        car.getHitRect(carRect);

        Rect islandRect = new Rect();
        island.getHitRect(islandRect);
        islandRect.inset(-dpToPx(8), -dpToPx(6));

        return Rect.intersects(carRect, islandRect);
    }

    private void onSyllableMerged() {
        isMerged = true;
        handler.removeCallbacks(nudgeHintRunnable);
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();
        soundManager.playEffect(R.raw.snd_snap);

        ivPuppyCarSprite.setRotation(0f);
        tvSoundBubble.animate().alpha(0f).setDuration(120).start();

        SyllableTask task = tasks.get(currentTaskIndex);
        int winningBranch = (currentBridgeMode == 2) ? (targetIsOnUpperIsland ? -1 : 1) : 0;
        bridgeRiverView.setBridgeState(1f, winningBranch, true);

        // Паркуємо пікап прямо біля острівця, залишаючи всю сцену відкритою!
        float dockedX = targetIslandView.getX() - carView.getWidth() * 0.82f;
        float dockedY = targetIslandView.getY() + targetIslandView.getHeight() * 0.5f - carView.getHeight() * 0.56f;
        carView.animate()
                .x(dockedX)
                .y(dockedY)
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(180)
                .start();

        targetIslandView.animate()
                .scaleX(1.16f).scaleY(1.16f)
                .setDuration(180)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> targetIslandView.animate().scaleX(1.04f).scaleY(1.04f).setDuration(150).start())
                .start();

        // Салют над островом
        lottieBurst.setX(targetIslandView.getX() + targetIslandView.getWidth() * 0.5f - dpToPx(110));
        lottieBurst.setY(targetIslandView.getY() + targetIslandView.getHeight() * 0.5f - dpToPx(110));
        lottieBurst.setVisibility(View.VISIBLE);
        lottieBurst.playAnimation();

        ivPuppyHelper.animate()
                .translationY(-dpToPx(18))
                .setDuration(160)
                .withEndAction(() -> ivPuppyHelper.animate().translationY(0f).setDuration(180).start())
                .start();

        progressManager.recordAttemptResult(task.getResultSyllable(), !hadWrongIslandTry);
        int newStars = progressManager.addStar();
        tvStars.setText(String.valueOf(newStars));
        confettiView.burst();

        showInWorldMergeShowcase(task);

        boolean milestone = progressManager.isBubblePartyMilestone(newStars);

        // Послідовно озвучуємо з природними паузами:
        // 1) Склад ("МА!") -> пауза 360мс -> 2) Слово-приклад ("МАК!") -> пауза 340мс ->
        // 3) Мелодія успіху -> пауза 350мс -> 4) Жива похвала!
        List<SoundManager.AudioStep> winSteps = Arrays.asList(
                SoundManager.pauseStep(120L, null),
                SoundManager.step(task.getSoundResultRes(), 360L),
                SoundManager.stepWithAction(task.getExampleWordAudioRes(), 340L, () ->
                        ivMergedWordPic.animate()
                                .scaleX(1.18f).scaleY(1.18f)
                                .setDuration(160)
                                .withEndAction(() -> ivMergedWordPic.animate().scaleX(1f).scaleY(1f).setDuration(160).start())
                                .start()
                ),
                SoundManager.step(R.raw.snd_success, 350L),
                SoundManager.step(soundManager.pickRandomPraiseResId(), 600L)
        );

        soundManager.playSequence(winSteps, () -> {
            if (!isFinishing() && !isDestroyed() && milestone) {
                bubblePartyView.startBubbleParty(soundManager);
            }
        });
    }

    private void showInWorldMergeShowcase(SyllableTask task) {
        tvWinSyllable.setText(task.getResultSyllable() + "!");
        tvWinSubtitle.setText(getString(
                R.string.syllable_friends_fmt,
                task.getConsonant(),
                task.getVowel(),
                task.getResultSyllable()
        ));
        tvMergedWordLabel.setText(getString(R.string.bridge_word_example_fmt, task.getExampleWord()));
        ivMergedWordPic.setImageResource(task.getExampleImageRes());

        mergeResultBanner.setVisibility(View.VISIBLE);
        mergeResultBanner.setScaleX(0.6f);
        mergeResultBanner.setScaleY(0.6f);
        mergeResultBanner.animate()
                .scaleX(1f).scaleY(1f)
                .setDuration(300)
                .setInterpolator(new OvershootInterpolator())
                .start();

        bottomActionRow.setVisibility(View.VISIBLE);
        bottomActionRow.setTranslationY(dpToPx(30));
        bottomActionRow.setAlpha(0f);
        bottomActionRow.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(260)
                .start();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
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
