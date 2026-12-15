package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Intent;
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
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.AdaptiveLayoutHelper;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;
import com.reading.pawreading.ui.view.SyllableArcsView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import android.os.SystemClock;

/**
 * Четверта гра: «Конструктор слів» (v3.0 — 3D-магнітні літери та Складові Дуги Букваря із Тосею):
 * - 3D-магнітні плашки літер із тактильним інерційним нахилом (tilt-ефектом) при перетягуванні
 * - Ритмічні складові дуги Букваря SyllableArcsView під слотами слова (МА-МА, РИ-БА, ПО-ЇЗД)
 * - Театральні живі сценки оживлення кожного слова з тематичними фонтанами частинок
 */
public class WordBuilderActivity extends BaseChildActivity {

    static final String STATE_ROUND = "state_round";
    static final String STATE_WORD_INDEX = "state_word_index";

    private static int getBukvarTileDrawable(String letter) {
        return LevelRepository.isVowel(letter)
                ? R.drawable.bg_tile_rose
                : R.drawable.bg_tile_blue;
    }

    private ImageView ivCharacter;
    private ImageView ivPuppyHelper;
    private TextView tvCharacterBadge;
    private LinearLayout slotsContainer;
    private SyllableArcsView syllableArcsView;
    private LinearLayout lettersPoolContainer;
    private View wordActionRow;
    private TextView btnReplayWord;
    private TextView btnNextWord;
    private TextView tvStars;
    private View celebrationWordGlow;
    private ConfettiView confettiView;
    private BubblePartyOverlayView bubblePartyView;

    private TextView[] roundPills;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int currentRound = 1;
    private List<WordTask> roundWords = new ArrayList<>();
    private int currentWordIndex = 0;

    private final List<TextView> slotViews = new ArrayList<>();
    private final List<TextView> tileViews = new ArrayList<>();
    private boolean[] slotFilled;
    private boolean isWordCompleted = false;
    private boolean isCharacterRevealed = false;
    private boolean isPromptPlaying = false;
    private boolean replacingPrompt = false;
    private long lastTapTimestamp = 0L;
    private int activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
    private int touchSlop;

    private int wrongAttemptsForCurrentSlot = 0;
    private int totalWrongAttemptsInWord = 0;
    private boolean isFirstWordLoad = true;
    private ObjectAnimator activeHintAnim;

    private final Runnable idleHintRunnable = this::triggerSmartHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_word_builder);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        soundManager.preload(R.raw.prompt_word, R.raw.prompt_hint, R.raw.snd_success);

        bindViews();
        isFirstWordLoad = (savedInstanceState == null);
        int fallbackRound = progressManager.getFirstEnabledRound();
        int initialRound = fallbackRound;
        int initialWordIndex = 0;
        if (savedInstanceState != null) {
            int savedRound = savedInstanceState.getInt(STATE_ROUND, fallbackRound);
            if (savedRound >= 1 && savedRound <= LevelRepository.getRoundCount()
                    && progressManager.isRoundEnabled(savedRound)) {
                initialRound = savedRound;
                initialWordIndex = savedInstanceState.getInt(STATE_WORD_INDEX, 0);
            }
        }
        selectRound(initialRound, initialWordIndex);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ROUND, currentRound);
        outState.putInt(STATE_WORD_INDEX, currentWordIndex);
    }

    private void bindViews() {
        ivCharacter = findViewById(R.id.ivCharacter);
        ivPuppyHelper = findViewById(R.id.ivPuppyHelper);
        tvCharacterBadge = findViewById(R.id.tvCharacterBadge);
        slotsContainer = findViewById(R.id.slotsContainer);
        syllableArcsView = findViewById(R.id.syllableArcsView);
        lettersPoolContainer = findViewById(R.id.lettersPoolContainer);
        wordActionRow = findViewById(R.id.wordActionRow);
        btnReplayWord = findViewById(R.id.btnReplayWord);
        btnNextWord = findViewById(R.id.btnNextWord);
        tvStars = findViewById(R.id.tvStars);
        celebrationWordGlow = findViewById(R.id.celebrationWordGlow);
        confettiView = findViewById(R.id.confettiView);
        bubblePartyView = findViewById(R.id.bubblePartyView);

        tvStars.setText(String.valueOf(progressManager.getStars()));

        ivPuppyHelper.setOnClickListener(v -> {
            JuicyTouchHelper.bounceJoyfully(v);
            triggerSmartHint();
        });

        roundPills = new TextView[]{
                findViewById(R.id.pillRound1),
                findViewById(R.id.pillRound2),
                findViewById(R.id.pillRound3),
                findViewById(R.id.pillRound4),
                findViewById(R.id.pillRound5)
        };
        for (int i = 0; i < roundPills.length; i++) {
            final int r = i + 1;
            boolean enabled = progressManager.isRoundEnabled(r);
            roundPills[i].setVisibility(enabled ? View.VISIBLE : View.GONE);
            JuicyTouchHelper.attach(roundPills[i]);
            roundPills[i].setOnClickListener(v -> {
                isWordCompleted = false;
                soundManager.cancelSequence();
                soundManager.playEffect(R.raw.snd_pop);
                selectRound(r, 0);
            });
        }

        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(this::playCurrentWordPrompt);

        View characterStage = findViewById(R.id.characterStage);
        JuicyTouchHelper.attach(characterStage);
        characterStage.setOnClickListener(this::playCurrentWordPrompt);

        if (btnReplayWord != null) {
            JuicyTouchHelper.attach(btnReplayWord);
            btnReplayWord.setOnClickListener(v -> {
                isWordCompleted = false;
                soundManager.cancelSequence();
                soundManager.playEffect(R.raw.snd_pop);
                loadCurrentWord();
            });
        }

        JuicyTouchHelper.attach(btnNextWord);
        btnNextWord.setOnClickListener(v -> {
            isWordCompleted = false;
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
            advanceToNextWord();
        });
    }

    private void unlockAfterPrompt() {
        if (replacingPrompt || isFinishing() || isDestroyed() || !isPromptPlaying) return;
        isPromptPlaying = false;
        if (!isWordCompleted) {
            setTilesInteractive(true);
            resetIdleHintTimer();
        }
    }

    private void playCurrentWordPrompt(View buttonToBounce) {
        if (roundWords.isEmpty()) return;
        mascotListen(1500L);
        WordTask task = roundWords.get(currentWordIndex);
        if (isPromptPlaying) {
            replacingPrompt = true;
            soundManager.playSequence(
                    Arrays.asList(SoundManager.step(task.getWordAudioResId(), 150L)),
                    this::unlockAfterPrompt,
                    this::unlockAfterPrompt
            );
            replacingPrompt = false;
        } else {
            soundManager.playSound(task.getWordAudioResId());
        }
    }

    private void selectRound(int round, int initialWordIndex) {
        handler.removeCallbacksAndMessages(null);
        currentRound = round;
        roundWords = LevelRepository.getWordsForRound(round);
        currentWordIndex = clampIndex(initialWordIndex, roundWords.size());

        for (int i = 0; i < roundPills.length; i++) {
            stylePillChip(roundPills[i], (i + 1) == round);
        }

        for (WordTask t : roundWords) {
            soundManager.preload(t.getWordAudioResId());
            for (int c = 0; c < t.getTargetWord().length(); c++) {
                String ch = String.valueOf(t.getTargetWord().charAt(c));
                soundManager.preload(LevelRepository.getPhonemeSoundRes(ch));
            }
        }

        loadCurrentWord();
    }

    private void advanceToNextWord() {
        currentWordIndex++;
        if (currentWordIndex >= roundWords.size()) {
            int nextRound = findNextEnabledRound(currentRound);
            selectRound(nextRound, 0);
        } else {
            loadCurrentWord();
        }
    }

    private int findNextEnabledRound(int fromRound) {
        int maxRound = LevelRepository.getRoundCount();
        for (int step = 1; step <= maxRound; step++) {
            int candidate = ((fromRound - 1 + step) % maxRound) + 1;
            if (progressManager.isRoundEnabled(candidate)) {
                return candidate;
            }
        }
        return 1;
    }

    private void loadCurrentWord() {
        handler.removeCallbacksAndMessages(null);
        cancelHintAnimation();
        isWordCompleted = false;
        isCharacterRevealed = false;
        activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
        wrongAttemptsForCurrentSlot = 0;
        totalWrongAttemptsInWord = 0;

        WordTask task = roundWords.get(currentWordIndex);
        String word = task.getTargetWord();
        int len = word.length();

        JuicyTouchHelper.resetCelebrationRing(celebrationWordGlow);
        ivCharacter.animate().cancel();
        bindCharacterImage(ivCharacter, task.getImageResId());
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        cm.setSaturation(0f);
        ivCharacter.setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
        ivCharacter.setAlpha(0.36f);
        ivCharacter.setScaleX(0.95f);
        ivCharacter.setScaleY(0.95f);
        ivCharacter.setTranslationX(0f);
        ivCharacter.setTranslationY(0f);
        ivCharacter.setRotation(0f);

        tvCharacterBadge.setText(R.string.who_is_hiding);
        tvCharacterBadge.setBackgroundResource(R.drawable.bg_floating_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_slate));

        if (wordActionRow != null) {
            wordActionRow.setVisibility(View.GONE);
        }
        btnNextWord.setVisibility(View.GONE);
        lettersPoolContainer.setVisibility(View.VISIBLE);

        buildWordSlots(len);
        if (syllableArcsView != null) {
            slotsContainer.post(() -> syllableArcsView.bindWord(word, slotsContainer, slotFilled));
        }
        buildLetterTiles(task);

        // Пояснення завдання: блокуємо випадковий спам кнопок, поки Тося говорить!
        isPromptPlaying = true;
        setTilesInteractive(false);
        List<SoundManager.AudioStep> intro = isFirstWordLoad
                ? Arrays.asList(SoundManager.pauseStep(280L, null), SoundManager.step(R.raw.prompt_word, 420L), SoundManager.step(task.getWordAudioResId(), 150L))
                : Arrays.asList(SoundManager.pauseStep(240L, null), SoundManager.step(task.getWordAudioResId(), 150L));
        mascotListen(isFirstWordLoad ? 5200L : 1600L);
        isFirstWordLoad = false;
        soundManager.playSequence(intro, this::unlockAfterPrompt, this::unlockAfterPrompt);
    }

    private void setTilesInteractive(boolean enabled) {
        for (TextView tile : tileViews) {
            if (tile.getVisibility() == View.VISIBLE) {
                tile.setEnabled(enabled);
                tile.setAlpha(enabled ? 1.0f : 0.65f);
            }
        }
    }

    private void resetIdleHintTimer() {
        handler.removeCallbacks(idleHintRunnable);
        // Не показуємо нав'язливу підказку при 0 помилках (паритет з iPad bug-20261120-224310)
        if (!isWordCompleted && wrongAttemptsForCurrentSlot > 0) {
            handler.postDelayed(idleHintRunnable, 5500L);
        }
    }

    private void triggerSmartHint() {
        if (isWordCompleted || roundWords.isEmpty()) return;
        cancelHintAnimation();
        mascotHint();

        int nextSlot = -1;
        for (int i = 0; i < slotFilled.length; i++) {
            if (!slotFilled[i]) {
                nextSlot = i;
                break;
            }
        }
        if (nextSlot < 0) return;

        String neededLetter = String.valueOf(
                roundWords.get(currentWordIndex).getTargetWord().charAt(nextSlot)
        );

        TextView targetSlotView = slotViews.get(nextSlot);
        JuicyTouchHelper.bounceJoyfully(targetSlotView);

        for (TextView tile : tileViews) {
            if (tile.isEnabled() && tile.getVisibility() == View.VISIBLE
                    && neededLetter.contentEquals(tile.getText())) {
                tile.setBackgroundResource(R.drawable.bg_tile_hint_glow);
                activeHintAnim = ObjectAnimator.ofFloat(tile, "rotation", -7f, 7f);
                activeHintAnim.setDuration(360);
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
        for (TextView tile : tileViews) {
            tile.setRotation(0f);
            tile.setBackgroundResource(getBukvarTileDrawable(tile.getText().toString()));
        }
    }

    private void buildWordSlots(int wordLength) {
        slotsContainer.removeAllViews();
        slotViews.clear();
        slotFilled = new boolean[wordLength];

        AdaptiveLayoutHelper.TileSpec spec = AdaptiveLayoutHelper.computeWordSlotSpec(
                wordLength,
                getResources().getInteger(R.integer.word_tile_scale_percent),
                getResources().getBoolean(R.bool.word_compact_height)
        );

        for (int i = 0; i < wordLength; i++) {
            TextView slot = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dpToPx(spec.widthDp), dpToPx(spec.heightDp)
            );
            if (i > 0) {
                lp.setMarginStart(dpToPx(spec.gapDp));
            }
            slot.setLayoutParams(lp);
            slot.setBackgroundResource(R.drawable.bg_slot_empty);
            slot.setGravity(Gravity.CENTER);
            slot.setText("_");
            slot.setTextColor(ContextCompat.getColor(this, R.color.slot_border));
            slot.setTextSize(TypedValue.COMPLEX_UNIT_SP, spec.textSp);
            slot.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));

            final int idx = i;
            slot.setOnClickListener(v -> {
                if (isPromptPlaying) return;
                if (slotFilled != null && idx < slotFilled.length && slotFilled[idx]) {
                    JuicyTouchHelper.bounceJoyfully(v);
                    mascotListen(900L);
                    soundManager.playSound(LevelRepository.getPhonemeSoundRes(slot.getText().toString()));
                }
            });

            slotsContainer.addView(slot);
            slotViews.add(slot);
        }
    }

    private void buildLetterTiles(WordTask task) {
        lettersPoolContainer.removeAllViews();
        tileViews.clear();
        List<String> letters = task.buildShuffledLettersPool();
        int count = letters.size();

        int maxRowWidthDp = Math.min(getResources().getConfiguration().screenWidthDp, 860) - 48;
        AdaptiveLayoutHelper.TileSpec spec = AdaptiveLayoutHelper.computeWordTileSpec(
                count,
                getResources().getInteger(R.integer.word_tile_scale_percent),
                getResources().getBoolean(R.bool.word_compact_height),
                maxRowWidthDp
        );

        for (int i = 0; i < count; i++) {
            String letter = letters.get(i);
            TextView tile = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dpToPx(spec.widthDp), dpToPx(spec.heightDp)
            );
            if (i > 0) {
                lp.setMarginStart(dpToPx(spec.gapDp));
            }
            tile.setLayoutParams(lp);
            tile.setBackgroundResource(getBukvarTileDrawable(letter));
            tile.setPadding(0, 0, 0, dpToPx(4));
            tile.setGravity(Gravity.CENTER);
            tile.setText(letter);
            tile.setTextColor(ContextCompat.getColor(this, R.color.white));
            tile.setTextSize(TypedValue.COMPLEX_UNIT_SP, spec.textSp);
            tile.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            tile.setElevation(dpToPx(5));

            attachTileTouchListener(tile, letter);
            lettersPoolContainer.addView(tile);
            tileViews.add(tile);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachTileTouchListener(TextView tile, String letter) {
        final float[] startRaw = new float[2];
        final float[] prevRawX = new float[1];

        tile.setOnTouchListener((v, event) -> {
            if (isWordCompleted || isPromptPlaying || !v.isEnabled()) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    if (activeDragPointerId != MotionEvent.INVALID_POINTER_ID) {
                        return false;
                    }
                    resetIdleHintTimer();
                    cancelHintAnimation();

                    activeDragPointerId = event.getPointerId(0);
                    startRaw[0] = event.getRawX();
                    startRaw[1] = event.getRawY();
                    prevRawX[0] = event.getRawX();

                    v.performHapticFeedback(
                            HapticFeedbackConstants.KEYBOARD_TAP,
                            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                    );
                    mascotListen(1000L);
                    soundManager.playSound(LevelRepository.getPhonemeSoundRes(letter));

                    v.bringToFront();
                    v.setTranslationZ(dpToPx(16));
                    v.animate().scaleX(1.16f).scaleY(1.16f).setDuration(90).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    if (event.getPointerId(0) != activeDragPointerId) return true;
                    float rawX = event.getRawX();
                    float rawY = event.getRawY();
                    float velX = rawX - prevRawX[0];
                    prevRawX[0] = rawX;

                    v.setTranslationX(rawX - startRaw[0]);
                    v.setTranslationY(rawY - startRaw[1]);

                    // Фізичний інерційний tilt-нахил 3D-магнітної плашки залежно від швидкості пальчика!
                    float targetTilt = Math.max(-9f, Math.min(9f, velX * 0.42f));
                    v.setRotation(v.getRotation() * 0.6f + targetTilt * 0.4f);
                    return true;
                }

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (event.getPointerId(event.getActionIndex()) != activeDragPointerId
                            && action != MotionEvent.ACTION_CANCEL) {
                        return true;
                    }
                    activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
                    v.setRotation(0f);

                    float totalDx = event.getRawX() - startRaw[0];
                    float totalDy = event.getRawY() - startRaw[1];
                    double distance = Math.hypot(totalDx, totalDy);

                    if (distance < touchSlop * 1.5) {
                        handleTileTap((TextView) v, letter);
                    } else {
                        handleTileDrop((TextView) v, letter);
                    }
                    return true;
                }
            }
            return false;
        });
    }

    private void handleTileTap(TextView tile, String letter) {
        long now = SystemClock.uptimeMillis();
        // Анти-спам: ігноруємо хаотичні кліки частіше ніж раз на 340мс
        if (now - lastTapTimestamp < 340L) {
            return;
        }
        lastTapTimestamp = now;

        WordTask task = roundWords.get(currentWordIndex);
        String targetWord = task.getTargetWord();

        int nextEmptyIdx = -1;
        for (int i = 0; i < slotFilled.length; i++) {
            if (!slotFilled[i]) {
                nextEmptyIdx = i;
                break;
            }
        }

        if (nextEmptyIdx >= 0 && String.valueOf(targetWord.charAt(nextEmptyIdx)).equals(letter)) {
            lockLetterIntoSlot(tile, nextEmptyIdx, letter);
        } else {
            onWrongLetterPicked(tile);
        }
    }

    private void handleTileDrop(TextView tile, String letter) {
        WordTask task = roundWords.get(currentWordIndex);
        String targetWord = task.getTargetWord();

        Rect tileScreenRect = getScreenRect(tile);
        int matchedSlotIdx = -1;

        for (int i = 0; i < slotViews.size(); i++) {
            if (slotFilled[i]) continue;
            Rect slotRect = getScreenRect(slotViews.get(i));
            slotRect.inset(-dpToPx(28), -dpToPx(28));

            if (Rect.intersects(tileScreenRect, slotRect)) {
                if (String.valueOf(targetWord.charAt(i)).equals(letter)) {
                    matchedSlotIdx = i;
                    break;
                }
            }
        }

        if (matchedSlotIdx >= 0) {
            lockLetterIntoSlot(tile, matchedSlotIdx, letter);
        } else {
            onWrongLetterPicked(tile);
        }
    }

    private void onWrongLetterPicked(TextView tile) {
        wrongAttemptsForCurrentSlot++;
        totalWrongAttemptsInWord++;
        mascotEncourage();
        animateGentleWrongTile(tile);

        if (wrongAttemptsForCurrentSlot >= 2) {
            wrongAttemptsForCurrentSlot = 0;
            handler.postDelayed(this::triggerSmartHint, 420L);
        } else {
            resetIdleHintTimer();
        }
    }

    private void lockLetterIntoSlot(TextView tile, int slotIndex, String letter) {
        slotFilled[slotIndex] = true;
        wrongAttemptsForCurrentSlot = 0;
        soundManager.playSound(R.raw.snd_snap);

        tile.setEnabled(false);
        tile.animate()
                .alpha(0f)
                .scaleX(0.4f)
                .scaleY(0.4f)
                .setDuration(150)
                .withEndAction(() -> tile.setVisibility(View.INVISIBLE))
                .start();

        TextView slot = slotViews.get(slotIndex);
        slot.setText(letter);
        slot.setPadding(0, 0, 0, dpToPx(4));
        slot.setTextColor(ContextCompat.getColor(this, R.color.white));
        slot.setBackgroundResource(getBukvarTileDrawable(letter));
        JuicyTouchHelper.bounceJoyfully(slot);

        if (syllableArcsView != null) {
            syllableArcsView.updateProgress(slotFilled);
        }

        boolean allDone = true;
        for (boolean filled : slotFilled) {
            if (!filled) {
                allDone = false;
                break;
            }
        }

        if (allDone) {
            onAllLettersPlaced();
        } else {
            resetIdleHintTimer();
        }
    }

    private void animateGentleWrongTile(TextView tile) {
        soundManager.playSound(R.raw.snd_wrong);

        tile.animate()
                .translationX(0f)
                .translationY(0f)
                .rotation(0f)
                .scaleX(1f)
                .scaleY(1f)
                .translationZ(0f)
                .setDuration(240)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> {
                    ObjectAnimator shake = ObjectAnimator.ofFloat(tile, "translationX", 0f, dpToPx(8));
                    shake.setDuration(260);
                    shake.setInterpolator(new CycleInterpolator(2f));
                    shake.start();
                })
                .start();
    }

    private void onAllLettersPlaced() {
        if (isWordCompleted || roundWords.isEmpty()) return;
        isWordCompleted = true;
        isPromptPlaying = false;
        handler.removeCallbacks(idleHintRunnable);

        WordTask task = roundWords.get(currentWordIndex);
        String word = task.getTargetWord();
        progressManager.unlockWordSticker(word);
        progressManager.recordAttemptResult(word, totalWrongAttemptsInWord == 0);
        int updatedStars = progressManager.addStar();
        tvStars.setText(String.valueOf(updatedStars));
        boolean milestoneReached = progressManager.isBubblePartyMilestone(updatedStars);

        lettersPoolContainer.setVisibility(View.GONE);
        if (wordActionRow != null) wordActionRow.setVisibility(View.VISIBLE);
        btnNextWord.setVisibility(View.VISIBLE);
        btnNextWord.setScaleX(0.6f);
        btnNextWord.setScaleY(0.6f);
        btnNextWord.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator()).start();

        playWordRevivalSequence(task, milestoneReached);
    }

    private void revealCompletedWord(WordTask task) {
        if (isCharacterRevealed || !isWordCompleted || isFinishing() || isDestroyed()) return;
        isCharacterRevealed = true;
        String word = task.getTargetWord();
        for (TextView slot : slotViews) {
            slot.setBackgroundResource(getBukvarTileDrawable(slot.getText().toString()));
        }
        if (syllableArcsView != null) syllableArcsView.celebrateAllArcs();

        mascotCelebrate();
        ivCharacter.clearColorFilter();
        ivCharacter.setAlpha(1f);
        playUniqueLivingSceneAnimation(word);

        JuicyTouchHelper.playCelebrationRingBurst(celebrationWordGlow);

        tvCharacterBadge.setBackgroundResource(R.drawable.bg_listen_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_navy));
        int streak = progressManager.getCurrentStreak();
        tvCharacterBadge.setText(progressManager.isStreakMilestone() ? (word + " • 🔥 " + streak + "!") : word);

        confettiView.burstTheme(pickThemeForWord(word));
        if (progressManager.isStreakMilestone()) confettiView.burstTheme(ConfettiView.Theme.RAINBOW_STARS);
    }

    private void playWordRevivalSequence(WordTask task, boolean milestoneReached) {
        String word = task.getTargetWord();

        List<SoundManager.AudioStep> seq = new ArrayList<>();
        seq.add(SoundManager.pauseStep(440L, null));

        List<LevelRepository.ReadingChunk> chunks = LevelRepository.computeWordReadingChunks(word);
        for (int cIdx = 0; cIdx < chunks.size(); cIdx++) {
            final LevelRepository.ReadingChunk chunk = chunks.get(cIdx);
            long pauseAfterChunk = (cIdx == chunks.size() - 1) ? 360L : 220L;

            seq.add(SoundManager.stepWithAction(
                    chunk.audioResId,
                    pauseAfterChunk,
                    () -> {
                        if (syllableArcsView != null) syllableArcsView.highlightLetterIndex(chunk.startIdx);
                        for (int k = 0; k < slotViews.size(); k++) {
                            TextView slot = slotViews.get(k);
                            boolean inChunk = (k >= chunk.startIdx && k <= chunk.endIdx);
                            if (inChunk) {
                                slot.setBackgroundResource(R.drawable.bg_slot_highlight);
                                float popScale = "Ї".equals(chunk.text) ? 1.28f : 1.18f;
                                slot.animate().scaleX(popScale).scaleY(popScale).setDuration(160)
                                        .withEndAction(() -> slot.animate().scaleX(1f).scaleY(1f).setDuration(160).start()).start();
                            } else {
                                slot.setBackgroundResource(getBukvarTileDrawable(slot.getText().toString()));
                            }
                        }
                    }
            ));
        }

        seq.add(SoundManager.stepWithAction(task.getWordAudioResId(), 380L, () -> revealCompletedWord(task)));
        seq.add(SoundManager.step(R.raw.snd_success, 350L));
        seq.add(SoundManager.step(soundManager.pickRandomPraiseResId(), 600L));

        soundManager.playSequence(
                seq,
                () -> { if (!isFinishing() && !isDestroyed() && milestoneReached) bubblePartyView.startBubbleParty(soundManager); },
                () -> revealCompletedWord(task)
        );
    }

    private ConfettiView.Theme pickThemeForWord(String word) {
        if ("РИБА".equals(word) || "ЖАБА".equals(word) || "ВОДА".equals(word)) {
            return ConfettiView.Theme.WATER_SPLASH;
        }
        if ("ЛІС".equals(word) || "МАК".equals(word) || "СОНЦЕ".equals(word)) {
            return ConfettiView.Theme.DANDELION_PUFFS;
        }
        return ConfettiView.Theme.RAINBOW_STARS;
    }

    private void playUniqueLivingSceneAnimation(String word) {
        if ("КОЛО".equals(word) || "СОНЦЕ".equals(word)) {
            ivCharacter.animate()
                    .scaleX(1.20f).scaleY(1.20f)
                    .rotationBy(360f)
                    .setDuration(860)
                    .setInterpolator(new OvershootInterpolator())
                    .start();
        } else if ("РИБА".equals(word)) {
            // Рибка весело пливе хвилькою та пірнає з водяними бризками!
            ivCharacter.animate()
                    .scaleX(1.20f).scaleY(1.20f)
                    .translationY(-dpToPx(16))
                    .setDuration(220)
                    .withEndAction(() -> {
                        ObjectAnimator swim = ObjectAnimator.ofFloat(ivCharacter, "rotation", -12f, 12f);
                        swim.setDuration(560);
                        swim.setInterpolator(new CycleInterpolator(2f));
                        swim.start();
                        ivCharacter.animate().translationY(0f).setDuration(320).start();
                    })
                    .start();
        } else if ("ЖАБА".equals(word) || "КІТ".equals(word) || "ПЕС".equals(word) || "СОБАКА".equals(word)) {
            ivCharacter.animate()
                    .scaleX(1.20f).scaleY(1.20f)
                    .translationY(-dpToPx(24))
                    .setDuration(230)
                    .withEndAction(() -> ivCharacter.animate()
                            .translationY(0f)
                            .setDuration(280)
                            .setInterpolator(new OvershootInterpolator(2.5f))
                            .start())
                    .start();
        } else if ("ПОЇЗД".equals(word) || "ЇЖАК".equals(word) || "МАШИНА".equals(word)) {
            ivCharacter.animate()
                    .scaleX(1.20f).scaleY(1.20f)
                    .setDuration(260)
                    .withEndAction(() -> {
                        ObjectAnimator chug = ObjectAnimator.ofFloat(ivCharacter, "translationX", 0f, dpToPx(16));
                        chug.setDuration(480);
                        chug.setInterpolator(new CycleInterpolator(2f));
                        chug.start();
                    })
                    .start();
        } else {
            ivCharacter.animate()
                    .scaleX(1.20f)
                    .scaleY(1.20f)
                    .setDuration(350)
                    .setInterpolator(new OvershootInterpolator(2.2f))
                    .withEndAction(() -> {
                        ObjectAnimator wiggle = ObjectAnimator.ofFloat(ivCharacter, "rotation", 0f, 9f);
                        wiggle.setDuration(520);
                        wiggle.setInterpolator(new CycleInterpolator(2f));
                        wiggle.start();
                    })
                    .start();
        }
    }

    private Rect getScreenRect(View view) {
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        return new Rect(loc[0], loc[1], loc[0] + view.getWidth(), loc[1] + view.getHeight());
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        cancelHintAnimation();
        JuicyTouchHelper.resetCelebrationRing(celebrationWordGlow);
        super.onDestroy();
    }
}
