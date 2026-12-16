package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.CycleInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.ui.util.AdaptiveLayoutHelper;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.BridgeRiverView;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Перша гра: «Місток складів» (v3.0 — Жива Річка Складів із Тосею):
 * - Інтерактивна річка з жабками на лататті та жовтими качечками (клік створює бризки й звук!)
 * - Пружний прогин кожної дощечки мосту під колесами пікапа Тосі з музичним дерев'яним постукуванням
 * - Хмаринки диму у формі ноток і сердечок з вихлопної труби під час руху
 * - Світловий райдужний промінь «Acoustic Fusion Beam» між приголосною машинки та голосною острова
 */
public class SyllableBridgeActivity extends BaseChildActivity {

    static final String STATE_BRIDGE_MODE = "state_bridge_mode";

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

    private View celebrationBurstRing;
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

    private float startCarX = 0f, startCarY = 0f, islandBaseX = 0f;
    private float downRawX = 0f, downRawY = 0f;
    private float carDownX = 0f, carDownY = 0f;
    private float lastPuffCarX = 0f;
    private int lastCrossedPlankIndex = -1;
    private int exhaustCounter = 0;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private boolean isMerged = false;

    private ObjectAnimator cloudLeftAnim, cloudRightAnim, wrongIslandShakeAnim;
    private Runnable initialLoadRunnable;

    private final Runnable resetBridgeAfterNudgeRunnable = () -> {
        if (isActivityActive() && !isMerged && activePointerId == MotionEvent.INVALID_POINTER_ID) {
            bridgeRiverView.setBridgeState(0f, 0, false);
        }
    };

    private final Runnable nudgeHintRunnable = new Runnable() {
        @Override
        public void run() {
            if (isActivityActive() && !isMerged && activePointerId == MotionEvent.INVALID_POINTER_ID) {
                mascotHint();
                carView.animate().x(startCarX + dpToPx(24)).setDuration(300)
                        .withEndAction(() -> {
                            if (isActivityActive()) carView.animate().x(startCarX).setDuration(300).start();
                        }).start();
                bridgeRiverView.setBridgeState(0.18f, 0, false);
                handler.postDelayed(resetBridgeAfterNudgeRunnable, 620L);
                handler.postDelayed(this, 5500L);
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
        currentTaskIndex = restoreClampedIndex(savedInstanceState, STATE_TASK_INDEX, tasks.size());
        currentBridgeMode = (savedInstanceState != null && savedInstanceState.getInt(STATE_BRIDGE_MODE, 1) == 2) ? 2 : 1;

        bindViews();
        stylePillChip(pillBridgeMode1, currentBridgeMode == 1);
        stylePillChip(pillBridgeMode2, currentBridgeMode == 2);
        startAmbientSceneAnimations();
        preloadAllSyllableAudio();
        setupTouchControls();

        final boolean isFreshLaunch = (savedInstanceState == null);
        initialLoadRunnable = () -> {
            if (isFinishing() || isDestroyed()) return;
            loadCurrentTask(true);
            if (!isResumed) return;
            SyllableTask first = tasks.get(currentTaskIndex);
            mascotListen(isFreshLaunch ? 2300L : 1500L);
            if (isFreshLaunch) {
                soundManager.playSequence(SoundManager.pauseStep(260L, null),
                        SoundManager.step(R.raw.prompt_bridge, 480L), SoundManager.step(first.getSoundResultRes(), 0L));
            } else {
                soundManager.playVoiceAfterPause(first.getSoundResultRes(), 260L);
            }
        };
        playgroundContainer.post(initialLoadRunnable);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TASK_INDEX, currentTaskIndex);
        outState.putInt(STATE_BRIDGE_MODE, currentBridgeMode);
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

        celebrationBurstRing = findViewById(R.id.celebrationBurstRing);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

        tvStars.setText(String.valueOf(progressManager.getStars()));

        findViewById(R.id.btnHome).setOnClickListener(v ->
                navigateToHome(soundManager, true, MainActivity.class));

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(v -> {
            mascotListen(1400L);
            SyllableTask task = tasks.get(currentTaskIndex);
            soundManager.playSound(task.getSoundResultRes());
        });

        View btnReplay = findViewById(R.id.btnReplay);
        View btnNext = findViewById(R.id.btnNextSyllable);

        JuicyTouchHelper.attachToAll(
                pillBridgeMode1, pillBridgeMode2,
                targetIslandView, secondIslandView,
                btnReplay, btnNext
        );
        JuicyTouchHelper.attachSubtle(mergeResultBanner);

        pillBridgeMode1.setOnClickListener(v -> switchBridgeMode(1));
        pillBridgeMode2.setOnClickListener(v -> switchBridgeMode(2));

        // Інтерактивна річка: клік по качечці чи жабці запускає веселий плюскіт води!
        bridgeRiverView.setOnRiverCritterTapListener((x, y, isDuck) -> {
            soundManager.playEffectPitched(R.raw.snd_pop, isDuck ? 1.42f : 0.92f, 0.75f);
            mascotCelebrate();
            confettiView.burstAt(x, y, ConfettiView.Theme.WATER_SPLASH);
        });

        targetIslandView.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            mascotListen(1100L);
            soundManager.playSound(tasks.get(currentTaskIndex).getSoundVowelRes());
        });

        secondIslandView.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            mascotListen(1100L);
            String dv = tasks.get(currentTaskIndex).getDistractorVowel();
            soundManager.playSound(LevelRepository.getPhonemeSoundRes(dv));
        });

        mergeResultBanner.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            mascotCelebrate();
            SyllableTask task = tasks.get(currentTaskIndex);
            soundManager.playSequence(
                    SoundManager.step(task.getSoundResultRes(), 340L),
                    SoundManager.step(task.getExampleWordAudioRes(), 0L)
            );
        });

        ivPuppyHelper.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            mascotListen(2200L);
            SyllableTask task = tasks.get(currentTaskIndex);
            soundManager.playSequence(
                    SoundManager.step(R.raw.prompt_bridge, 420L),
                    SoundManager.step(task.getSoundResultRes(), 0L)
            );
        });

        btnReplay.setOnClickListener(v -> {
            clearPendingBubbleParty();
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            loadCurrentTask(false);
            mascotListen(1500L);
            soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 380L);
        });

        btnNext.setOnClickListener(v -> {
            clearPendingBubbleParty();
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            currentTaskIndex = (currentTaskIndex + 1) % tasks.size();
            loadCurrentTask(false);
            mascotListen(1500L);
            soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 450L);
        });
    }

    private void switchBridgeMode(int mode) {
        if (currentBridgeMode == mode) return;
        clearPendingBubbleParty();
        soundManager.cancelSequence();
        soundManager.playEffect(R.raw.snd_pop);
        currentBridgeMode = mode;
        stylePillChip(pillBridgeMode1, mode == 1);
        stylePillChip(pillBridgeMode2, mode == 2);
        bridgeRiverView.setForkMode(mode == 2);
        loadCurrentTask(false);
        mascotListen(1500L);
        soundManager.playVoiceAfterPause(tasks.get(currentTaskIndex).getSoundResultRes(), 420L);
    }

    private void startAmbientSceneAnimations() {
        View cloudLeft = findViewById(R.id.ivCloudLeft);
        View cloudRight = findViewById(R.id.ivCloudRight);

        cloudLeftAnim = ObjectAnimator.ofFloat(cloudLeft, "translationX", 0f, 32f);
        cloudLeftAnim.setDuration(12000);
        cloudLeftAnim.setRepeatCount(ValueAnimator.INFINITE);
        cloudLeftAnim.setRepeatMode(ValueAnimator.REVERSE);
        cloudLeftAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        cloudLeftAnim.start();

        cloudRightAnim = ObjectAnimator.ofFloat(cloudRight, "translationX", 0f, -36f);
        cloudRightAnim.setDuration(14000);
        cloudRightAnim.setRepeatCount(ValueAnimator.INFINITE);
        cloudRightAnim.setRepeatMode(ValueAnimator.REVERSE);
        cloudRightAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        cloudRightAnim.start();
    }

    private void preloadAllSyllableAudio() {
        soundManager.preload(R.raw.prompt_bridge, R.raw.snd_success);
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
        handler.removeCallbacksAndMessages(null);
        isMerged = false;
        hadWrongIslandTry = false;
        lastCrossedPlankIndex = -1;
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
        JuicyTouchHelper.resetCelebrationRing(celebrationBurstRing);

        targetIsOnUpperIsland = random.nextBoolean();
        bridgeRiverView.setForkMode(currentBridgeMode == 2);
        bridgeRiverView.setBridgeState(0f, 0, false);
        bridgeRiverView.setFusionBeam(false, 0f, 0f, 0f, 0f, 0f);

        positionSceneActors(!isInitialLayout);
        scheduleHintNudge();
    }

    @Override
    protected void onSafeAreaInsetsChanged(@NonNull Insets insets) {
        if (playgroundContainer != null && playgroundContainer.getWidth() > 0
                && !isMerged && activePointerId == MotionEvent.INVALID_POINTER_ID) {
            positionSceneActors(false);
        }
    }

    private void positionSceneActors(boolean animateCarPop) {
        int sceneW = Math.max(playgroundContainer.getWidth(), dpToPx(360));
        int carW = carView.getWidth() > 0 ? carView.getWidth() : getResources().getDimensionPixelSize(R.dimen.bridge_car_width);
        int carH = carView.getHeight() > 0 ? carView.getHeight() : getResources().getDimensionPixelSize(R.dimen.bridge_car_height);
        int islandW = targetIslandView.getWidth() > 0 ? targetIslandView.getWidth() : getResources().getDimensionPixelSize(R.dimen.bridge_island_size);
        int islandH = targetIslandView.getHeight() > 0 ? targetIslandView.getHeight() : getResources().getDimensionPixelSize(R.dimen.bridge_island_size);

        startCarX = AdaptiveLayoutHelper.computeBridgeStartCarX(
                bridgeRiverView.getBridgeLeftX(), carW, safeAreaInsets.left, dpToPx(14)
        );
        startCarY = bridgeRiverView.getStartShoreCenterY() - carH * 0.62f;

        if (wrongIslandShakeAnim != null) wrongIslandShakeAnim.cancel();
        islandBaseX = AdaptiveLayoutHelper.computeBridgeIslandX(
                bridgeRiverView.getBridgeRightX(), sceneW, islandW, safeAreaInsets.right, dpToPx(20), dpToPx(16)
        );
        targetIslandView.setScaleX(1f);
        targetIslandView.setScaleY(1f);

        if (currentBridgeMode == 1) {
            secondIslandView.setVisibility(View.GONE);
            float singleY = bridgeRiverView.getSingleIslandCenterY() - islandH * 0.45f;
            targetIslandView.setX(islandBaseX);
            targetIslandView.setY(singleY);
        } else {
            secondIslandView.setVisibility(View.VISIBLE);
            secondIslandView.setScaleX(1f);
            secondIslandView.setScaleY(1f);
            float upperY = bridgeRiverView.getUpperIslandCenterY() - islandH * 0.45f;
            float lowerY = bridgeRiverView.getLowerIslandCenterY() - islandH * 0.45f;

            if (targetIsOnUpperIsland) {
                targetIslandView.setX(islandBaseX);
                targetIslandView.setY(upperY);
                secondIslandView.setX(islandBaseX);
                secondIslandView.setY(lowerY);
            } else {
                targetIslandView.setX(islandBaseX);
                targetIslandView.setY(lowerY);
                secondIslandView.setX(islandBaseX);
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
        if (isActivityActive() && !isMerged && hadWrongIslandTry) {
            handler.postDelayed(nudgeHintRunnable, 5000L);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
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
                    lastPuffCarX = carDownX;
                    lastCrossedPlankIndex = -1;

                    view.performHapticFeedback(
                            HapticFeedbackConstants.KEYBOARD_TAP,
                            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                    );

                    SyllableTask task = tasks.get(currentTaskIndex);
                    soundManager.playLoop(task.getSoundConsonantLoopRes());
                    mascotListen(4000L);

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

                    int branch = 0;
                    float baseCarY = startCarY;
                    if (currentBridgeMode == 2) {
                        float minAllowedY = bridgeRiverView.getUpperIslandCenterY() - view.getHeight() * 0.78f;
                        float maxAllowedY = bridgeRiverView.getLowerIslandCenterY() - view.getHeight() * 0.22f;
                        baseCarY = Math.max(minAllowedY, Math.min(carDownY + dy, maxAllowedY));
                        if (clampedX - startCarX > dpToPx(24)) {
                            branch = (baseCarY < startCarY - dpToPx(10)) ? -1
                                    : (baseCarY > startCarY + dpToPx(10) ? 1 : 0);
                        }
                    }

                    // 1. Крутимо колеса та оновлюємо прогрес дощечок мосту
                    float distMoved = clampedX - startCarX;
                    float wheelDeg = distMoved * 1.35f;
                    ivWheelRear.setRotation(wheelDeg);
                    ivWheelFront.setRotation(wheelDeg);

                    float dockSpan = Math.max(1f, (targetIslandView.getX() - view.getWidth() * 0.65f) - startCarX);
                    float progress = Math.max(0f, Math.min(1f, distMoved / dockSpan));
                    bridgeRiverView.setBridgeState(progress, branch, false);

                    // 2. Пружний стукіт дерева (clack-clack) при переїзді кожної нової дощечки!
                    int plankIdx = bridgeRiverView.getActivePlankIndex();
                    float plankDipY = (plankIdx >= 0) ? (float) Math.abs(Math.sin(distMoved * 0.09f)) * dpToPx(3) : 0f;
                    view.setX(clampedX);
                    view.setY(baseCarY + plankDipY);

                    if (plankIdx >= 0 && plankIdx != lastCrossedPlankIndex) {
                        lastCrossedPlankIndex = plankIdx;
                        view.performHapticFeedback(
                                HapticFeedbackConstants.KEYBOARD_TAP,
                                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                        );
                        soundManager.playEffectPitched(R.raw.snd_pop, 0.74f + plankIdx * 0.07f, 0.42f);
                    }

                    float rockAngle = (float) Math.sin(distMoved * 0.08f) * 2.6f;
                    ivPuppyCarSprite.setRotation(rockAngle);

                    // 3. Хмаринки диму у формі ноток і сердечок із вихлопної труби!
                    if (Math.abs(clampedX - lastPuffCarX) >= dpToPx(24)) {
                        lastPuffCarX = clampedX;
                        exhaustCounter++;
                        bridgeRiverView.spawnExhaustPuff(
                                clampedX + dpToPx(8),
                                view.getY() + view.getHeight() * 0.68f,
                                (exhaustCounter % 3 == 0)
                        );
                    }

                    // 4. Світловий промінь «Acoustic Fusion Beam» при наближенні до потрібної голосної!
                    int winningBranch = (currentBridgeMode == 2) ? (targetIsOnUpperIsland ? -1 : 1) : 0;
                    boolean alignedForFusion = (currentBridgeMode == 1) || (branch == winningBranch);
                    if (alignedForFusion && progress >= 0.38f) {
                        float intensity = (progress - 0.38f) / 0.62f;
                        float beamSx = clampedX + view.getWidth() * 0.92f;
                        float beamSy = view.getY() + view.getHeight() * 0.54f;
                        float beamEx = targetIslandView.getX() + targetIslandView.getWidth() * 0.35f;
                        float beamEy = targetIslandView.getY() + targetIslandView.getHeight() * 0.50f;
                        bridgeRiverView.setFusionBeam(true, beamSx, beamSy, beamEx, beamEy, intensity);
                    } else {
                        bridgeRiverView.setFusionBeam(false, 0f, 0f, 0f, 0f, 0f);
                    }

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
        mascotIdle();

        if (!isMerged) {
            bridgeRiverView.setBridgeState(0f, 0, false);
            bridgeRiverView.setFusionBeam(false, 0f, 0f, 0f, 0f, 0f);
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
        mascotEncourage();

        if (wrongIslandShakeAnim != null) wrongIslandShakeAnim.cancel();
        float baseX = islandBaseX > 0f ? islandBaseX : secondIslandView.getX();
        wrongIslandShakeAnim = ObjectAnimator.ofFloat(secondIslandView, "x", baseX, baseX + dpToPx(8));
        wrongIslandShakeAnim.setDuration(280);
        wrongIslandShakeAnim.setInterpolator(new CycleInterpolator(2f));
        wrongIslandShakeAnim.start();

        bridgeRiverView.setBridgeState(0f, 0, false);
        bridgeRiverView.setFusionBeam(false, 0f, 0f, 0f, 0f, 0f);
        carView.animate()
                .x(startCarX)
                .y(startCarY)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(380)
                .setInterpolator(new OvershootInterpolator(1.1f))
                .start();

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
        handler.removeCallbacksAndMessages(null);
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        soundManager.stopLoop();
        soundManager.playEffect(R.raw.snd_snap);

        ivPuppyCarSprite.setRotation(0f);
        tvSoundBubble.animate().alpha(0f).setDuration(120).start();

        SyllableTask task = tasks.get(currentTaskIndex);
        int winningBranch = (currentBridgeMode == 2) ? (targetIsOnUpperIsland ? -1 : 1) : 0;
        bridgeRiverView.setBridgeState(1f, winningBranch, true);
        bridgeRiverView.triggerFrogJump(true);
        bridgeRiverView.triggerFrogJump(false);

        float dockedX = targetIslandView.getX() - carView.getWidth() * 0.82f;
        float dockedY = targetIslandView.getY() + targetIslandView.getHeight() * 0.5f - carView.getHeight() * 0.56f;
        bridgeRiverView.setFusionBeam(
                true,
                dockedX + carView.getWidth() * 0.92f,
                dockedY + carView.getHeight() * 0.54f,
                targetIslandView.getX() + targetIslandView.getWidth() * 0.45f,
                targetIslandView.getY() + targetIslandView.getHeight() * 0.50f,
                1.0f
        );

        carView.animate()
                .x(dockedX)
                .y(dockedY)
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(180)
                .start();

        JuicyTouchHelper.bounceJoyfully(targetIslandView);

        float ringHalfW = celebrationBurstRing.getLayoutParams().width * 0.5f;
        float ringHalfH = celebrationBurstRing.getLayoutParams().height * 0.5f;
        celebrationBurstRing.setX(targetIslandView.getX() + targetIslandView.getWidth() * 0.5f - ringHalfW);
        celebrationBurstRing.setY(targetIslandView.getY() + targetIslandView.getHeight() * 0.5f - ringHalfH);
        JuicyTouchHelper.playCelebrationRingBurst(celebrationBurstRing);

        mascotCelebrate();
        ivPuppyHelper.animate()
                .translationY(-dpToPx(18))
                .setDuration(160)
                .withEndAction(() -> ivPuppyHelper.animate().translationY(0f).setDuration(180).start())
                .start();

        progressManager.recordAttemptResult(task.getResultSyllable(), !hadWrongIslandTry);
        int newStars = progressManager.addStar();
        tvStars.setText(String.valueOf(newStars));
        confettiView.burstTheme(ConfettiView.Theme.RAINBOW_STARS);

        showInWorldMergeShowcase(task);

        armMilestoneBubbleParty(progressManager.isBubblePartyMilestone(newStars), bubblePartyView, soundManager);

        List<SoundManager.AudioStep> winSteps = Arrays.asList(
                SoundManager.pauseStep(120L, null),
                SoundManager.step(task.getSoundResultRes(), 360L),
                SoundManager.stepWithAction(task.getExampleWordAudioRes(), 340L, () ->
                        JuicyTouchHelper.bounceJoyfully(ivMergedWordPic)
                ),
                SoundManager.step(R.raw.snd_success, 350L),
                SoundManager.step(soundManager.pickRandomPraiseResId(), 600L)
        );

        soundManager.playSequence(winSteps, this::triggerPendingBubblePartyIfReady, this::triggerPendingBubblePartyIfReady);
    }

    private void showInWorldMergeShowcase(SyllableTask task) {
        tvWinSyllable.setText(task.getResultSyllable());
        tvWinSubtitle.setText(getString(R.string.syllable_friends_fmt,
                task.getConsonant(), task.getVowel(), task.getResultSyllable()));
        tvMergedWordLabel.setText(getString(R.string.bridge_word_example_fmt, task.getExampleWord()));
        bindCharacterImage(ivMergedWordPic, task.getExampleImageRes());

        mergeResultBanner.setVisibility(View.VISIBLE);
        mergeResultBanner.setScaleX(0.6f);
        mergeResultBanner.setScaleY(0.6f);
        mergeResultBanner.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator()).start();

        bottomActionRow.setVisibility(View.VISIBLE);
        bottomActionRow.setTranslationY(dpToPx(30));
        bottomActionRow.setAlpha(0f);
        bottomActionRow.animate().translationY(0f).alpha(1f).setDuration(260).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (cloudLeftAnim != null && cloudLeftAnim.isPaused()) cloudLeftAnim.resume();
        if (cloudRightAnim != null && cloudRightAnim.isPaused()) cloudRightAnim.resume();
        scheduleHintNudge();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        if (cloudLeftAnim != null && cloudLeftAnim.isRunning()) cloudLeftAnim.pause();
        if (cloudRightAnim != null && cloudRightAnim.isRunning()) cloudRightAnim.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (playgroundContainer != null && initialLoadRunnable != null) playgroundContainer.removeCallbacks(initialLoadRunnable);
        if (cloudLeftAnim != null) cloudLeftAnim.cancel();
        if (cloudRightAnim != null) cloudRightAnim.cancel();
        if (wrongIslandShakeAnim != null) wrongIslandShakeAnim.cancel();
        JuicyTouchHelper.resetCelebrationRing(celebrationBurstRing);
        super.onDestroy();
    }
}
