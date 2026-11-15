package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.CycleInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.SyllableTrainTask;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Ідея 3: Міні-гра «Складовий потяг».
 * Вчить 4-річну дитину збирати двоскладові слова цілими складами-вагончиками:
 * [🚂 РИ] + [БА] -> «РИ... БА... РИБА!»
 */
public class SyllableTrainActivity extends BaseChildActivity {

    private static final int[] WAGON_BGS = {
            R.drawable.bg_wagon_card,
            R.drawable.bg_tile_emerald,
            R.drawable.bg_tile_purple
    };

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
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private int touchSlop;
    private int wrongWagonTries = 0;
    private boolean hadWrongTryInTask = false;
    private boolean isFirstLoad = true;
    private ObjectAnimator activeHintAnim;

    private final Runnable idleHintRunnable = this::showWagonSmartHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_syllable_train);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        tasks = LevelRepository.getTrainTasks();
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        preloadTrainAudio();
        bindViews();
        loadTrainTask();
    }

    private void preloadTrainAudio() {
        soundManager.preload(R.raw.prompt_train, R.raw.prompt_hint, R.raw.prompt_bonus);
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
        btnNextTrain = findViewById(R.id.btnNextTrain);
        tvStars = findViewById(R.id.tvStars);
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
            v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                    .start();
            soundManager.playSound(tasks.get(currentTaskIdx).getWordAudioResId());
        });

        findViewById(R.id.characterStage).setOnClickListener(v ->
                soundManager.playSound(tasks.get(currentTaskIdx).getWordAudioResId()));

        locomotiveCard.setOnClickListener(v -> {
            v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(100)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                    .start();
            soundManager.playSound(tasks.get(currentTaskIdx).getFirstSyllableAudioRes());
        });

        tvWagonSlot.setOnClickListener(v -> {
            if (isCoupled) {
                v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(100)
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                        .start();
                soundManager.playSound(tasks.get(currentTaskIdx).getSecondSyllableAudioRes());
            }
        });

        ivPuppyHelper.setOnClickListener(v -> {
            v.animate().scaleX(1.18f).scaleY(1.18f).setDuration(120)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(150).start())
                    .start();
            showWagonSmartHint();
        });

        btnNextTrain.setOnClickListener(v -> {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            currentTaskIdx = (currentTaskIdx + 1) % tasks.size();
            loadTrainTask();
        });
    }

    private void loadTrainTask() {
        handler.removeCallbacksAndMessages(null);
        if (activeHintAnim != null) {
            activeHintAnim.cancel();
            activeHintAnim = null;
        }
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
        ivCharacter.setImageResource(task.getImageResId());
        ivCharacter.setColorFilter(
                ContextCompat.getColor(this, R.color.silhouette_shadow),
                PorterDuff.Mode.SRC_IN
        );
        ivCharacter.setScaleX(0.95f);
        ivCharacter.setScaleY(0.95f);

        tvCharacterBadge.setText(R.string.who_is_hiding);
        tvCharacterBadge.setBackgroundResource(R.drawable.bg_floating_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_slate));

        tvLocomotiveSyllable.setText(task.getFirstSyllable());

        tvWagonSlot.setText("?");
        tvWagonSlot.setTextColor(ContextCompat.getColor(this, R.color.slot_border));
        tvWagonSlot.setBackgroundResource(R.drawable.bg_slot_empty);

        btnNextTrain.setVisibility(View.GONE);
        wagonsPoolContainer.setVisibility(View.VISIBLE);

        buildWagons(task);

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
        if (!isCoupled) {
            handler.postDelayed(idleHintRunnable, 6500L);
        }
    }

    private void showWagonSmartHint() {
        if (isCoupled) return;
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

    private void buildWagons(SyllableTrainTask task) {
        wagonsPoolContainer.removeAllViews();
        wagonViews.clear();
        currentOptions.clear();
        currentOptions.addAll(task.getShuffledWagons());

        for (int i = 0; i < currentOptions.size(); i++) {
            SyllableTrainTask.WagonOption option = currentOptions.get(i);
            TextView wagon = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dpToPx(98), dpToPx(82));
            if (i > 0) {
                lp.setMarginStart(dpToPx(12));
            }
            wagon.setLayoutParams(lp);
            wagon.setBackgroundResource(WAGON_BGS[i % WAGON_BGS.length]);
            wagon.setGravity(Gravity.CENTER);
            wagon.setText(option.getSyllable());
            wagon.setTextColor(Color.WHITE);
            wagon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f);
            wagon.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            wagon.setElevation(dpToPx(5));

            attachWagonTouch(wagon, option);
            wagonsPoolContainer.addView(wagon);
            wagonViews.add(wagon);
        }
    }

    private void attachWagonTouch(TextView wagonView, SyllableTrainTask.WagonOption option) {
        final float[] downRaw = new float[2];

        wagonView.setOnTouchListener((v, event) -> {
            if (isCoupled || !v.isEnabled()) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    if (activePointerId != MotionEvent.INVALID_POINTER_ID) return false;
                    resetHintTimer();
                    if (activeHintAnim != null) {
                        activeHintAnim.cancel();
                        v.setRotation(0f);
                    }
                    activePointerId = event.getPointerId(0);
                    downRaw[0] = event.getRawX();
                    downRaw[1] = event.getRawY();

                    soundManager.playSound(option.getAudioResId());
                    v.bringToFront();
                    v.setTranslationZ(dpToPx(16));
                    v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(100).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    if (event.getPointerId(0) != activePointerId) return true;
                    v.setTranslationX(event.getRawX() - downRaw[0]);
                    v.setTranslationY(event.getRawY() - downRaw[1]);
                    return true;
                }

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    activePointerId = MotionEvent.INVALID_POINTER_ID;
                    double dist = Math.hypot(
                            event.getRawX() - downRaw[0],
                            event.getRawY() - downRaw[1]
                    );

                    boolean droppedNearSlot = false;
                    if (dist >= touchSlop * 1.5) {
                        Rect wRect = getScreenRect(v);
                        Rect sRect = getScreenRect(tvWagonSlot);
                        sRect.inset(-dpToPx(32), -dpToPx(32));
                        droppedNearSlot = Rect.intersects(wRect, sRect);
                    } else {
                        droppedNearSlot = true; // Тап одразу пробує причепити вагончик
                    }

                    if (droppedNearSlot && option.isCorrect()) {
                        onWagonCoupled((TextView) v, option);
                    } else {
                        onWrongWagon((TextView) v, dist >= touchSlop * 1.5);
                    }
                    return true;
                }
            }
            return false;
        });
    }

    private void onWrongWagon(TextView wagon, boolean wasDragged) {
        wrongWagonTries++;
        hadWrongTryInTask = true;
        if (wasDragged || wrongWagonTries > 0) {
            soundManager.playSound(R.raw.snd_wrong);
        }
        wagon.animate()
                .translationX(0f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .translationZ(0f)
                .setDuration(240)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> {
                    ObjectAnimator shake = ObjectAnimator.ofFloat(wagon, "translationX", 0f, dpToPx(8));
                    shake.setDuration(250);
                    shake.setInterpolator(new CycleInterpolator(2f));
                    shake.start();
                })
                .start();

        if (wrongWagonTries >= 2) {
            wrongWagonTries = 0;
            handler.postDelayed(this::showWagonSmartHint, 420L);
        } else {
            resetHintTimer();
        }
    }

    private void onWagonCoupled(TextView wagon, SyllableTrainTask.WagonOption option) {
        isCoupled = true;
        handler.removeCallbacks(idleHintRunnable);
        soundManager.playEffect(R.raw.snd_snap);

        wagon.setEnabled(false);
        wagon.setVisibility(View.INVISIBLE);

        SyllableTrainTask task = tasks.get(currentTaskIdx);

        tvWagonSlot.setText(option.getSyllable());
        tvWagonSlot.setTextColor(Color.WHITE);
        tvWagonSlot.setBackgroundResource(R.drawable.bg_wagon_card);
        tvWagonSlot.setScaleX(0.75f);
        tvWagonSlot.setScaleY(0.75f);
        tvWagonSlot.animate()
                .scaleX(1.06f).scaleY(1.06f)
                .setDuration(200)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> tvWagonSlot.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                .start();

        final boolean[] milestoneReached = {false};

        // Послідовно озвучуємо з паузами: Склад 1 -> Склад 2 -> Ціле слово -> Успіх -> Похвала!
        List<SoundManager.AudioStep> steps = Arrays.asList(
                SoundManager.pauseStep(280L, null),
                SoundManager.stepWithAction(task.getFirstSyllableAudioRes(), 340L, () ->
                        locomotiveCard.animate().scaleX(1.12f).scaleY(1.12f).setDuration(160)
                                .withEndAction(() -> locomotiveCard.animate().scaleX(1f).scaleY(1f).setDuration(160).start())
                                .start()
                ),
                SoundManager.stepWithAction(task.getSecondSyllableAudioRes(), 400L, () ->
                        tvWagonSlot.animate().scaleX(1.12f).scaleY(1.12f).setDuration(160)
                                .withEndAction(() -> tvWagonSlot.animate().scaleX(1f).scaleY(1f).setDuration(160).start())
                                .start()
                ),
                SoundManager.stepWithAction(task.getWordAudioResId(), 380L, () -> {
                    animateSteamPuffs();
                    trainAssemblyRow.animate()
                            .translationX(-dpToPx(14))
                            .setDuration(240)
                            .withEndAction(() -> trainAssemblyRow.animate().translationX(0f).setDuration(240).start())
                            .start();

                    ivCharacter.clearColorFilter();
                    ivCharacter.animate()
                            .scaleX(1.18f).scaleY(1.18f)
                            .setDuration(320)
                            .setInterpolator(new OvershootInterpolator(2.0f))
                            .start();

                    tvCharacterBadge.setText(task.getFullWord() + "!");
                    tvCharacterBadge.setBackgroundResource(R.drawable.bg_listen_pill);
                    tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_navy));

                    progressManager.unlockWordSticker(task.getFullWord());
                    progressManager.recordAttemptResult(task.getFullWord(), !hadWrongTryInTask);

                    int updatedStars = progressManager.addStar();
                    tvStars.setText(String.valueOf(updatedStars));
                    confettiView.burst();
                    milestoneReached[0] = progressManager.isBubblePartyMilestone(updatedStars);

                    wagonsPoolContainer.setVisibility(View.GONE);
                    btnNextTrain.setVisibility(View.VISIBLE);
                    btnNextTrain.setScaleX(0.6f);
                    btnNextTrain.setScaleY(0.6f);
                    btnNextTrain.animate()
                            .scaleX(1f).scaleY(1f)
                            .setDuration(300)
                            .setInterpolator(new OvershootInterpolator())
                            .start();
                }),
                SoundManager.step(R.raw.snd_success, 350L),
                SoundManager.step(soundManager.pickRandomPraiseResId(), 600L)
        );

        soundManager.playSequence(steps, () -> {
            if (!isFinishing() && !isDestroyed() && milestoneReached[0]) {
                bubblePartyView.startBubbleParty(soundManager);
            }
        });
    }

    private void animateSteamPuffs() {
        ivSteamPuff1.setTranslationY(dpToPx(6));
        ivSteamPuff1.setScaleX(0.6f);
        ivSteamPuff1.setScaleY(0.6f);
        ivSteamPuff1.setAlpha(0.95f);
        ivSteamPuff1.animate()
                .translationY(-dpToPx(26))
                .scaleX(1.25f)
                .scaleY(1.25f)
                .alpha(0f)
                .setDuration(750)
                .start();

        handler.postDelayed(() -> {
            ivSteamPuff2.setTranslationY(dpToPx(8));
            ivSteamPuff2.setScaleX(0.5f);
            ivSteamPuff2.setScaleY(0.5f);
            ivSteamPuff2.setAlpha(0.9f);
            ivSteamPuff2.animate()
                    .translationY(-dpToPx(30))
                    .scaleX(1.3f)
                    .scaleY(1.3f)
                    .alpha(0f)
                    .setDuration(800)
                    .start();
        }, 200L);
    }

    private Rect getScreenRect(View view) {
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        return new Rect(loc[0], loc[1], loc[0] + view.getWidth(), loc[1] + view.getHeight());
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (activeHintAnim != null) activeHintAnim.cancel();
        super.onDestroy();
    }
}
