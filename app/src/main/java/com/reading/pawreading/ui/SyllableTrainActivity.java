package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.CycleInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTrainTask;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;
import com.reading.pawreading.ui.view.TrainLandscapeView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Третя гра: «Складовий потяг» (v3.0 — Кінематографічна Залізниця із Тосею):
 * - Рухомий український пейзаж TrainLandscapeView (вітряки, соняшники, копиці сіна)
 * - Магнітне авто-зчеплення вагончиків (Magnetic Coupler) із золотими іскрами без потреби у точності до пікселя
 * - Кольорові хмаринки пари за Букварем та живі реакції маскота Тосі
 */
public class SyllableTrainActivity extends BaseChildActivity {

    private static final int[] WAGON_BGS = {
            R.drawable.bg_wagon_card,
            R.drawable.bg_tile_emerald,
            R.drawable.bg_tile_purple
    };

    private TrainLandscapeView trainLandscapeView;
    private ImageView ivCharacter;
    private ImageView ivPuppyHelper;
    private ImageView ivSteamPuff1;
    private ImageView ivSteamPuff2;
    private TextView tvCharacterBadge;
    private View locomotiveCard;
    private View trainAssemblyRow;
    private TextView tvLocomotiveSyllable;
    private TextView tvWagonSlot;
    private LinearLayout wagonsPoolContainer;
    private View trainActionRow;
    private TextView btnReplayTrain;
    private TextView btnNextTrain;
    private TextView tvStars;
    private ConfettiView confettiView;
    private BubblePartyOverlayView bubblePartyView;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<SyllableTrainTask> tasks;
    private int currentTaskIdx = 0;
    private final List<TextView> wagonViews = new ArrayList<>();
    private final List<SyllableTrainTask.WagonOption> currentOptions = new ArrayList<>();

    private boolean isCoupled = false;
    private boolean handlingTouchTap = false;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private int touchSlop;
    private int wrongWagonTries = 0;
    private boolean hadWrongTryInTask = false;
    private boolean isFirstLoad = true;
    private ObjectAnimator activeHintAnim;
    private ObjectAnimator activeChugAnim;

    private final Runnable idleHintRunnable = this::showWagonSmartHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_syllable_train);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        tasks = LevelRepository.getTrainTasks();
        currentTaskIdx = restoreClampedIndex(savedInstanceState, STATE_TASK_INDEX, tasks.size());
        isFirstLoad = (savedInstanceState == null);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        preloadTrainAudio();
        bindViews();
        loadTrainTask();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TASK_INDEX, currentTaskIdx);
    }

    private void preloadTrainAudio() {
        soundManager.preload(R.raw.prompt_train, R.raw.prompt_hint, R.raw.snd_success);
        for (SyllableTrainTask t : tasks) {
            soundManager.preload(
                    t.getFirstSyllableAudioRes(),
                    t.getSecondSyllableAudioRes(),
                    t.getWordAudioResId()
            );
            for (SyllableTrainTask.WagonOption opt : t.getShuffledWagons()) {
                soundManager.preload(opt.getAudioResId());
            }
        }
    }

    private void bindViews() {
        trainLandscapeView = findViewById(R.id.trainLandscapeView);
        ivCharacter = findViewById(R.id.ivCharacter);
        ivPuppyHelper = findViewById(R.id.ivPuppyHelper);
        ivSteamPuff1 = findViewById(R.id.ivSteamPuff1);
        ivSteamPuff2 = findViewById(R.id.ivSteamPuff2);
        tvCharacterBadge = findViewById(R.id.tvCharacterBadge);
        locomotiveCard = findViewById(R.id.locomotiveCard);
        trainAssemblyRow = findViewById(R.id.trainAssemblyRow);
        tvLocomotiveSyllable = findViewById(R.id.tvLocomotiveSyllable);
        tvWagonSlot = findViewById(R.id.tvWagonSlot);
        wagonsPoolContainer = findViewById(R.id.wagonsPoolContainer);
        trainActionRow = findViewById(R.id.trainActionRow);
        btnReplayTrain = findViewById(R.id.btnReplayTrain);
        btnNextTrain = findViewById(R.id.btnNextTrain);
        tvStars = findViewById(R.id.tvStars);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

        tvStars.setText(String.valueOf(progressManager.getStars()));

        View characterStage = findViewById(R.id.characterStage);
        JuicyTouchHelper.attachToAll(locomotiveCard, characterStage, btnNextTrain);

        findViewById(R.id.btnHome).setOnClickListener(v ->
                navigateToHome(soundManager, false, MainActivity.class));

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(v -> {
            mascotListen(1500L);
            soundManager.playSound(tasks.get(currentTaskIdx).getWordAudioResId());
        });

        characterStage.setOnClickListener(v -> {
            mascotListen(1500L);
            soundManager.playSound(tasks.get(currentTaskIdx).getWordAudioResId());
        });

        locomotiveCard.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            mascotListen(1100L);
            soundManager.playSound(tasks.get(currentTaskIdx).getFirstSyllableAudioRes());
        });

        tvWagonSlot.setOnClickListener(v -> {
            if (isCoupled) {
                JuicyTouchHelper.bounceJoyfully(v);
                mascotListen(1100L);
                soundManager.playSound(tasks.get(currentTaskIdx).getSecondSyllableAudioRes());
            }
        });

        ivPuppyHelper.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            showWagonSmartHint();
        });

        if (btnReplayTrain != null) {
            JuicyTouchHelper.attach(btnReplayTrain);
            btnReplayTrain.setOnClickListener(v -> {
                clearPendingBubbleParty();
                soundManager.cancelSequence();
                soundManager.playEffect(R.raw.snd_pop);
                loadTrainTask();
            });
        }

        btnNextTrain.setOnClickListener(v -> {
            clearPendingBubbleParty();
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            currentTaskIdx = (currentTaskIdx + 1) % tasks.size();
            loadTrainTask();
        });
    }

    private void loadTrainTask() {
        handler.removeCallbacksAndMessages(null);
        cancelHintAnimation();
        if (activeChugAnim != null) { activeChugAnim.cancel(); activeChugAnim = null; }
        isCoupled = false;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        wrongWagonTries = 0;
        hadWrongTryInTask = false;

        SyllableTrainTask task = tasks.get(currentTaskIdx);

        trainAssemblyRow.setTranslationX(0f);
        ivSteamPuff1.setAlpha(0f);
        ivSteamPuff1.setTranslationY(0f);
        ivSteamPuff2.setAlpha(0f);
        ivSteamPuff2.setTranslationY(0f);
        bindCharacterImage(ivCharacter, task.getImageResId());
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        cm.setSaturation(0f);
        ivCharacter.setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
        ivCharacter.setAlpha(0.36f);
        ivCharacter.setScaleX(0.95f);
        ivCharacter.setScaleY(0.95f);

        tvCharacterBadge.setText(R.string.who_is_hiding);
        tvCharacterBadge.setBackgroundResource(R.drawable.bg_floating_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_slate));

        tvLocomotiveSyllable.setText(task.getFirstSyllable());

        tvWagonSlot.setText("?");
        tvWagonSlot.setScaleX(1f);
        tvWagonSlot.setScaleY(1f);
        tvWagonSlot.setTextColor(ContextCompat.getColor(this, R.color.slot_border));
        tvWagonSlot.setBackgroundResource(R.drawable.bg_slot_empty);

        if (trainActionRow != null) {
            trainActionRow.setVisibility(View.GONE);
        }
        btnNextTrain.setVisibility(View.GONE);
        wagonsPoolContainer.setVisibility(View.VISIBLE);

        buildWagons(task);

        mascotListen(isFirstLoad ? 2400L : 1500L);
        if (isFirstLoad) {
            isFirstLoad = false;
            soundManager.playSequence(
                    SoundManager.pauseStep(280L, null),
                    SoundManager.step(R.raw.prompt_train, 480L),
                    SoundManager.step(task.getWordAudioResId(), 0L)
            );
        } else {
            soundManager.playVoiceAfterPause(task.getWordAudioResId(), 450L);
        }
        resetHintTimer();
    }

    private void resetHintTimer() {
        handler.removeCallbacks(idleHintRunnable);
        if (isActivityActive() && !isCoupled && wrongWagonTries > 0) {
            handler.postDelayed(idleHintRunnable, 5500L);
        }
    }

    private void showWagonSmartHint() {
        if (!isActivityActive() || isCoupled) return;
        cancelHintAnimation();
        mascotHint();
        for (int i = 0; i < currentOptions.size(); i++) {
            if (currentOptions.get(i).isCorrect() && i < wagonViews.size()) {
                TextView wv = wagonViews.get(i);
                wv.setBackgroundResource(R.drawable.bg_tile_hint_glow);
                activeHintAnim = ObjectAnimator.ofFloat(wv, "rotation", -6f, 6f);
                activeHintAnim.setDuration(350);
                activeHintAnim.setRepeatCount(5);
                activeHintAnim.setRepeatMode(ValueAnimator.REVERSE);
                activeHintAnim.start();
                soundManager.playSound(R.raw.prompt_hint);
                break;
            }
        }
    }

    private void cancelHintAnimation() {
        if (activeHintAnim != null) {
            activeHintAnim.cancel();
            activeHintAnim = null;
        }
        for (int i = 0; i < wagonViews.size(); i++) {
            TextView wv = wagonViews.get(i);
            wv.setRotation(0f);
            wv.setBackgroundResource(WAGON_BGS[i % WAGON_BGS.length]);
        }
    }

    private void buildWagons(SyllableTrainTask task) {
        JuicyTouchHelper.cancelAllViewAnimations(wagonViews);
        wagonsPoolContainer.removeAllViews();
        wagonViews.clear();
        currentOptions.clear();
        currentOptions.addAll(task.getShuffledWagons());

        int wagonW = getResources().getDimensionPixelSize(R.dimen.train_wagon_width);
        int wagonH = getResources().getDimensionPixelSize(R.dimen.train_wagon_height);
        int wagonGap = getResources().getDimensionPixelSize(R.dimen.train_wagon_gap);
        float wagonTextPx = getResources().getDimension(R.dimen.train_wagon_text_size);

        for (int i = 0; i < currentOptions.size(); i++) {
            SyllableTrainTask.WagonOption option = currentOptions.get(i);
            TextView wagon = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(wagonW, wagonH);
            if (i > 0) {
                lp.setMarginStart(wagonGap);
            }
            wagon.setLayoutParams(lp);
            wagon.setBackgroundResource(WAGON_BGS[i % WAGON_BGS.length]);
            wagon.setGravity(Gravity.CENTER);
            wagon.setText(option.getSyllable());
            wagon.setTextColor(Color.WHITE);
            wagon.setTextSize(TypedValue.COMPLEX_UNIT_PX, wagonTextPx);
            wagon.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            wagon.setElevation(dpToPx(5));
            wagon.setClickable(true);
            wagon.setFocusable(true);
            wagon.setContentDescription(getString(R.string.a11y_syllable_tile_fmt, option.getSyllable()));
            wagon.setOnClickListener(v -> handleWagonClick((TextView) v, option));

            attachWagonTouch(wagon, option);
            wagonsPoolContainer.addView(wagon);
            wagonViews.add(wagon);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachWagonTouch(TextView wagonView, SyllableTrainTask.WagonOption option) {
        final float[] downRaw = new float[2];
        final float[] lastMoveX = new float[1];

        wagonView.setOnTouchListener((v, event) -> {
            if (isCoupled || !v.isEnabled()) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    if (activePointerId != MotionEvent.INVALID_POINTER_ID) return false;
                    resetHintTimer();
                    cancelHintAnimation();
                    JuicyTouchHelper.cancelPendingViewAnimations(v);
                    activePointerId = event.getPointerId(0);
                    downRaw[0] = event.getRawX();
                    downRaw[1] = event.getRawY();
                    lastMoveX[0] = event.getRawX();

                    v.performHapticFeedback(
                            HapticFeedbackConstants.KEYBOARD_TAP,
                            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                    );
                    mascotListen(1200L);
                    soundManager.playSound(option.getAudioResId());
                    // Z-підняття без bringToFront(), щоб не переставляти вагончик у кінець LinearLayout!
                    v.setTranslationZ(dpToPx(16));
                    v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    int pIdx = event.findPointerIndex(activePointerId);
                    if (pIdx < 0) return true;
                    float rawX = JuicyTouchHelper.getPointerRawX(event, pIdx);
                    float rawY = JuicyTouchHelper.getPointerRawY(event, pIdx);
                    float velX = rawX - lastMoveX[0];
                    lastMoveX[0] = rawX;

                    v.setTranslationX(rawX - downRaw[0]);
                    v.setTranslationY(rawY - downRaw[1]);
                    // Живий інерційний нахил вагончика при перетягуванні
                    float targetTilt = Math.max(-7f, Math.min(7f, velX * 0.35f));
                    v.setRotation(v.getRotation() * 0.65f + targetTilt * 0.35f);

                    // Магнітна зчіпка (Magnetic Coupler): авто-притягування правильного вагончика біля колії!
                    Rect wRect = getScreenRect(v);
                    Rect sRect = getScreenRect(tvWagonSlot);
                    sRect.inset(-dpToPx(44), -dpToPx(44));
                    if (Rect.intersects(wRect, sRect)) {
                        tvWagonSlot.setScaleX(1.09f);
                        tvWagonSlot.setScaleY(1.09f);
                        if (option.isCorrect()) {
                            Rect tightMagneticRect = getScreenRect(tvWagonSlot);
                            tightMagneticRect.inset(-dpToPx(24), -dpToPx(24));
                            if (Rect.intersects(wRect, tightMagneticRect)) {
                                activePointerId = MotionEvent.INVALID_POINTER_ID;
                                v.setRotation(0f);
                                onWagonCoupled((TextView) v, option);
                                return true;
                            }
                        }
                    } else {
                        tvWagonSlot.setScaleX(1f);
                        tvWagonSlot.setScaleY(1f);
                    }
                    return true;
                }

                case MotionEvent.ACTION_POINTER_UP:
                case MotionEvent.ACTION_UP: {
                    int pIdx = event.getActionIndex();
                    if (event.getPointerId(pIdx) == activePointerId) {
                        finishWagonRelease((TextView) v, option,
                                JuicyTouchHelper.getPointerRawX(event, pIdx) - downRaw[0],
                                JuicyTouchHelper.getPointerRawY(event, pIdx) - downRaw[1]);
                    } else if (action == MotionEvent.ACTION_UP) {
                        if (activePointerId != MotionEvent.INVALID_POINTER_ID) cancelWagonDragNeutrally(v);
                        activePointerId = MotionEvent.INVALID_POINTER_ID;
                    }
                    return true;
                }

                case MotionEvent.ACTION_CANCEL: {
                    cancelWagonDragNeutrally(v);
                    return true;
                }
            }
            return false;
        });
    }

    private void finishWagonRelease(TextView wagon, SyllableTrainTask.WagonOption option, float dx, float dy) {
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        wagon.setRotation(0f);
        tvWagonSlot.setScaleX(1f);
        tvWagonSlot.setScaleY(1f);
        if (Math.hypot(dx, dy) < touchSlop * 1.5) {
            handlingTouchTap = true;
            try { wagon.performClick(); } finally { handlingTouchTap = false; }
            return;
        }
        Rect sRect = getScreenRect(tvWagonSlot);
        sRect.inset(-dpToPx(42), -dpToPx(42));
        if (Rect.intersects(getScreenRect(wagon), sRect) && option.isCorrect()) onWagonCoupled(wagon, option);
        else onWrongWagon(wagon, true);
    }

    private void handleWagonClick(TextView wagon, SyllableTrainTask.WagonOption option) {
        if (isCoupled || !wagon.isEnabled()) return;
        if (!handlingTouchTap) {
            resetHintTimer();
            cancelHintAnimation();
            soundManager.playSound(option.getAudioResId());
        }
        if (option.isCorrect()) onWagonCoupled(wagon, option);
        else onWrongWagon(wagon, false);
    }

    private void cancelWagonDragNeutrally(View v) {
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        tvWagonSlot.setScaleX(1f);
        tvWagonSlot.setScaleY(1f);
        JuicyTouchHelper.settleDraggedViewNeutrally(v);
    }

    private void onWrongWagon(TextView wagon, boolean wasDragged) {
        wrongWagonTries++;
        hadWrongTryInTask = true;
        mascotEncourage();
        if (wasDragged || wrongWagonTries > 0) {
            soundManager.playSound(R.raw.snd_wrong);
        }
        JuicyTouchHelper.animateWrongReturnWithShake(wagon, dpToPx(8), 250L,
                () -> !isCoupled && activePointerId == MotionEvent.INVALID_POINTER_ID);

        if (wrongWagonTries >= 2) {
            wrongWagonTries = 0;
            if (isActivityActive()) handler.postDelayed(this::showWagonSmartHint, 420L);
        } else {
            resetHintTimer();
        }
    }

    private void onWagonCoupled(TextView wagon, SyllableTrainTask.WagonOption option) {
        if (isCoupled) return;
        isCoupled = true;
        handler.removeCallbacks(idleHintRunnable);
        cancelHintAnimation();
        JuicyTouchHelper.cancelPendingViewAnimations(wagon);
        wagon.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        );
        soundManager.playEffect(R.raw.snd_snap);

        wagon.setEnabled(false);
        wagon.setVisibility(View.INVISIBLE);

        SyllableTrainTask task = tasks.get(currentTaskIdx);
        String lastChar = option.getSyllable().substring(option.getSyllable().length() - 1);
        if (trainLandscapeView != null) {
            trainLandscapeView.triggerDepartureCelebration(LevelRepository.isVowel(lastChar));
        }

        // Вагончик із радісним смайликом-пасажиром!
        tvWagonSlot.setText(option.getSyllable());
        tvWagonSlot.setTextColor(Color.WHITE);
        tvWagonSlot.setBackgroundResource(R.drawable.bg_wagon_card);
        JuicyTouchHelper.bounceJoyfully(tvWagonSlot);
        mascotCelebrate();

        // Миттєве розкриття персонажа, збереження зірки/наліпки та показ «Далі» (паритет із Web — нуль deadlock при перериванні!)
        ivCharacter.clearColorFilter();
        ivCharacter.setAlpha(1f);
        ivCharacter.animate().scaleX(1.18f).scaleY(1.18f).setDuration(320)
                .setInterpolator(new OvershootInterpolator(2.0f)).start();

        tvCharacterBadge.setText(task.getFullWord());
        tvCharacterBadge.setBackgroundResource(R.drawable.bg_listen_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_navy));

        progressManager.unlockWordSticker(task.getFullWord());
        progressManager.recordAttemptResult(task.getFullWord(), !hadWrongTryInTask);

        int updatedStars = progressManager.addStar();
        tvStars.setText(String.valueOf(updatedStars));
        confettiView.burstTheme(ConfettiView.Theme.RAINBOW_STARS);
        armMilestoneBubbleParty(progressManager.isBubblePartyMilestone(updatedStars), bubblePartyView, soundManager);

        wagonsPoolContainer.setVisibility(View.GONE);
        if (trainActionRow != null) trainActionRow.setVisibility(View.VISIBLE);
        btnNextTrain.setVisibility(View.VISIBLE);
        btnNextTrain.setScaleX(0.6f);
        btnNextTrain.setScaleY(0.6f);
        btnNextTrain.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator()).start();

        List<SoundManager.AudioStep> steps = Arrays.asList(
                SoundManager.pauseStep(260L, null),
                SoundManager.stepWithAction(task.getFirstSyllableAudioRes(), 340L, () ->
                        JuicyTouchHelper.bounceJoyfully(locomotiveCard)
                ),
                SoundManager.stepWithAction(task.getSecondSyllableAudioRes(), 400L, () ->
                        JuicyTouchHelper.bounceJoyfully(tvWagonSlot)
                ),
                SoundManager.stepWithAction(task.getWordAudioResId(), 380L, () -> {
                    animateSteamPuffs();
                    if (trainLandscapeView != null) {
                        trainLandscapeView.triggerDepartureCelebration(true);
                    }
                    // Живий рух зчепленого потяга по колії («чух-чух»)!
                    if (activeChugAnim != null) activeChugAnim.cancel();
                    activeChugAnim = ObjectAnimator.ofFloat(trainAssemblyRow, "translationX", 0f, -dpToPx(16));
                    activeChugAnim.setDuration(460);
                    activeChugAnim.setInterpolator(new CycleInterpolator(2f));
                    activeChugAnim.start();
                }),
                SoundManager.step(R.raw.snd_success, 350L),
                SoundManager.step(soundManager.pickRandomPraiseResId(), 600L)
        );

        soundManager.playSequence(steps, this::triggerPendingBubblePartyIfReady, this::triggerPendingBubblePartyIfReady);
    }

    private void animateSteamPuffs() {
        if (!isActivityActive()) return;
        ivSteamPuff1.setTranslationY(dpToPx(6));
        ivSteamPuff1.setScaleX(0.6f);
        ivSteamPuff1.setScaleY(0.6f);
        ivSteamPuff1.setAlpha(0.95f);
        ivSteamPuff1.animate().translationY(-dpToPx(26)).scaleX(1.25f).scaleY(1.25f).alpha(0f).setDuration(750).start();

        handler.postDelayed(() -> {
            if (!isActivityActive()) return;
            ivSteamPuff2.setTranslationY(dpToPx(8));
            ivSteamPuff2.setScaleX(0.5f);
            ivSteamPuff2.setScaleY(0.5f);
            ivSteamPuff2.setAlpha(0.9f);
            ivSteamPuff2.animate().translationY(-dpToPx(30)).scaleX(1.3f).scaleY(1.3f).alpha(0f).setDuration(800).start();
        }, 200L);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resetHintTimer();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        cancelHintAnimation();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        cancelHintAnimation();
        if (activeChugAnim != null) { activeChugAnim.cancel(); activeChugAnim = null; }
        JuicyTouchHelper.cancelAllViewAnimations(wagonViews);
        super.onDestroy();
    }
}
