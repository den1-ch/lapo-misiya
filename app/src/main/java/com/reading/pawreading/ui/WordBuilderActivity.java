package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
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
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.audio.WordTaskAudioDirector;
import com.reading.pawreading.data.ChildProfileStore;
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
    private ChildProfileStore childProfileStore;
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
    private boolean handlingTouchTap = false;
    private long lastTapTimestamp = 0L;
    private int activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
    private int touchSlop;

    private int wrongAttemptsForCurrentSlot = 0;
    private int totalWrongAttemptsInWord = 0;
    private boolean isFirstWordLoad = true;
    private int wordGeneration = 0;
    private ObjectAnimator activeHintAnim;

    private final Runnable idleHintRunnable = this::triggerSmartHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_word_builder);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        childProfileStore = ChildProfileStore.getInstance(this);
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
                clearPendingBubbleParty();
                soundManager.cancelSequence();
                soundManager.playEffect(R.raw.snd_pop);
                selectRound(r, 0);
            });
        }

        findViewById(R.id.btnHome).setOnClickListener(v ->
                navigateToHome(soundManager, false, MainActivity.class));

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(this::playCurrentWordPrompt);

        View characterStage = findViewById(R.id.characterStage);
        JuicyTouchHelper.attach(characterStage);
        characterStage.setOnClickListener(this::playCurrentWordPrompt);

        if (btnReplayWord != null) {
            JuicyTouchHelper.attach(btnReplayWord);
            btnReplayWord.setOnClickListener(v -> {
                isWordCompleted = false;
                clearPendingBubbleParty();
                soundManager.cancelSequence();
                soundManager.playEffect(R.raw.snd_pop);
                loadCurrentWord();
            });
        }

        JuicyTouchHelper.attach(btnNextWord);
        btnNextWord.setOnClickListener(v -> {
            isWordCompleted = false;
            clearPendingBubbleParty();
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
            if (isResumed) {
                resetIdleHintTimer();
            }
        }
    }

    private void playCurrentWordPrompt(View buttonToBounce) {
        if (roundWords.isEmpty()) return;
        mascotListen(1500L);
        WordTask task = roundWords.get(currentWordIndex);
        replacingPrompt = isPromptPlaying;
        WordTaskAudioDirector.playRepeatWord(
                soundManager, task, childProfileStore.getSpeechMode(), isPromptPlaying, this::unlockAfterPrompt
        );
        replacingPrompt = false;
    }

    private void selectRound(int round, int initialWordIndex) {
        handler.removeCallbacksAndMessages(null);
        currentRound = round;
        roundWords = childProfileStore.getEffectiveWordsForRound(round);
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
        final int generation = ++wordGeneration;
        isWordCompleted = false;
        isCharacterRevealed = false;
        activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
        wrongAttemptsForCurrentSlot = 0;
        totalWrongAttemptsInWord = 0;

        WordTask task = roundWords.get(currentWordIndex);
        String word = task.getTargetWord();
        int len = word.length();

        JuicyTouchHelper.resetCelebrationRing(celebrationWordGlow);
        JuicyTouchHelper.cancelWordRevival(ivCharacter);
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
            slotsContainer.post(() -> {
                if (generation == wordGeneration && !isFinishing() && !isDestroyed()) {
                    syllableArcsView.bindWord(word, slotsContainer, slotFilled);
                }
            });
        }
        buildLetterTiles(task);

        // Пояснення завдання: блокуємо випадковий спам кнопок, поки Тося говорить!
        isPromptPlaying = true;
        setTilesInteractive(false);
        boolean first = isFirstWordLoad;
        mascotListen(first ? 5200L : 1600L);
        isFirstWordLoad = false;
        WordTaskAudioDirector.playPrompt(
                soundManager, task, childProfileStore.getSpeechMode(), first,
                this::unlockAfterPrompt, this::unlockAfterPrompt, () -> isFinishing() || isDestroyed() || isWordCompleted
        );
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
        if (isActivityActive() && !isWordCompleted && wrongAttemptsForCurrentSlot > 0) {
            handler.postDelayed(idleHintRunnable, 5500L);
        }
    }

    private void triggerSmartHint() {
        if (!isActivityActive() || isWordCompleted || roundWords.isEmpty()) return;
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

        int maxSlotRowWidthDp = Math.min(getResources().getConfiguration().screenWidthDp, 860) - 56;
        AdaptiveLayoutHelper.TileSpec spec = AdaptiveLayoutHelper.computeWordSlotSpec(
                wordLength,
                getResources().getInteger(R.integer.word_tile_scale_percent),
                getResources().getBoolean(R.bool.word_compact_height),
                maxSlotRowWidthDp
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
        JuicyTouchHelper.cancelAllViewAnimations(tileViews);
        lettersPoolContainer.removeAllViews();
        tileViews.clear();
        List<String> letters = task.buildShuffledLettersPool();
        int count = letters.size();

        int maxRowWidthDp = Math.min(getResources().getConfiguration().screenWidthDp, 860) - 48;
        int rowCount = AdaptiveLayoutHelper.computeWordTileRowCount(count, maxRowWidthDp);
        int perRowCount = rowCount == 2 ? (count + 1) / 2 : count;
        AdaptiveLayoutHelper.TileSpec spec = AdaptiveLayoutHelper.computeWordTileSpec(
                perRowCount,
                getResources().getInteger(R.integer.word_tile_scale_percent),
                getResources().getBoolean(R.bool.word_compact_height),
                maxRowWidthDp
        );

        lettersPoolContainer.setOrientation(rowCount == 2 ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout activeRow = lettersPoolContainer;
        for (int i = 0; i < count; i++) {
            int colIdx = rowCount == 2 ? (i < perRowCount ? i : i - perRowCount) : i;
            if (rowCount == 2 && (i == 0 || i == perRowCount)) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                row.setMotionEventSplittingEnabled(false);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                if (i == perRowCount) rlp.topMargin = dpToPx(8);
                row.setLayoutParams(rlp);
                lettersPoolContainer.addView(row);
                activeRow = row;
            }
            String letter = letters.get(i);
            TextView tile = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dpToPx(spec.widthDp), dpToPx(spec.heightDp));
            if (colIdx > 0) lp.setMarginStart(dpToPx(spec.gapDp));
            tile.setLayoutParams(lp);
            tile.setBackgroundResource(getBukvarTileDrawable(letter));
            tile.setPadding(0, 0, 0, dpToPx(4));
            tile.setGravity(Gravity.CENTER);
            tile.setText(letter);
            tile.setTextColor(ContextCompat.getColor(this, R.color.white));
            tile.setTextSize(TypedValue.COMPLEX_UNIT_SP, spec.textSp);
            tile.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            tile.setElevation(dpToPx(5));
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setContentDescription(getString(R.string.a11y_letter_tile_fmt, letter));
            tile.setOnClickListener(v -> handleTileClick((TextView) v, letter));

            attachTileTouchListener(tile, letter);
            activeRow.addView(tile);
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
                    JuicyTouchHelper.cancelPendingViewAnimations(v);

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

                    // Z-підняття без bringToFront(): bringToFront() у LinearLayout переставляє плашку в кінець ряду!
                    v.setTranslationZ(dpToPx(16));
                    v.animate().scaleX(1.16f).scaleY(1.16f).setDuration(90).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    int pIdx = event.findPointerIndex(activeDragPointerId);
                    if (pIdx < 0) return true;
                    float rawX = JuicyTouchHelper.getPointerRawX(event, pIdx);
                    float rawY = JuicyTouchHelper.getPointerRawY(event, pIdx);
                    float velX = rawX - prevRawX[0];
                    prevRawX[0] = rawX;

                    v.setTranslationX(rawX - startRaw[0]);
                    v.setTranslationY(rawY - startRaw[1]);

                    // Фізичний інерційний tilt-нахил 3D-магнітної плашки залежно від швидкості пальчика!
                    float targetTilt = Math.max(-9f, Math.min(9f, velX * 0.42f));
                    v.setRotation(v.getRotation() * 0.6f + targetTilt * 0.4f);
                    return true;
                }

                case MotionEvent.ACTION_POINTER_UP:
                case MotionEvent.ACTION_UP: {
                    int pIdx = event.getActionIndex();
                    if (event.getPointerId(pIdx) == activeDragPointerId) {
                        finishTileRelease((TextView) v, letter,
                                JuicyTouchHelper.getPointerRawX(event, pIdx) - startRaw[0],
                                JuicyTouchHelper.getPointerRawY(event, pIdx) - startRaw[1]);
                    } else if (action == MotionEvent.ACTION_UP) {
                        if (activeDragPointerId != MotionEvent.INVALID_POINTER_ID) cancelTileDragNeutrally(v);
                        activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
                    }
                    return true;
                }

                case MotionEvent.ACTION_CANCEL: {
                    cancelTileDragNeutrally(v);
                    return true;
                }
            }
            return false;
        });
    }

    private void finishTileRelease(TextView tile, String letter, float totalDx, float totalDy) {
        activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
        tile.setRotation(0f);
        if (Math.hypot(totalDx, totalDy) < touchSlop * 1.5) {
            handlingTouchTap = true;
            try { tile.performClick(); } finally { handlingTouchTap = false; }
        } else {
            handleTileDrop(tile, letter);
        }
    }

    private void handleTileClick(TextView tile, String letter) {
        if (isWordCompleted || isPromptPlaying || !tile.isEnabled()) return;
        if (!handlingTouchTap) {
            resetIdleHintTimer();
            cancelHintAnimation();
            soundManager.playSound(LevelRepository.getPhonemeSoundRes(letter));
        }
        handleTileTap(tile, letter);
    }

    private void cancelTileDragNeutrally(View v) {
        activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
        JuicyTouchHelper.settleDraggedViewNeutrally(v);
    }

    private void handleTileTap(TextView tile, String letter) {
        long now = SystemClock.uptimeMillis();
        // Анти-спам: ігноруємо хаотичні кліки частіше ніж раз на 340мс, але повертаємо плашку в спокійний стан
        if (now - lastTapTimestamp < 340L) {
            JuicyTouchHelper.settleDraggedViewNeutrally(tile);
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
            if (isActivityActive()) {
                handler.postDelayed(this::triggerSmartHint, 420L);
            }
        } else {
            resetIdleHintTimer();
        }
    }

    private void lockLetterIntoSlot(TextView tile, int slotIndex, String letter) {
        slotFilled[slotIndex] = true;
        wrongAttemptsForCurrentSlot = 0;
        soundManager.playSound(R.raw.snd_snap);

        JuicyTouchHelper.cancelPendingViewAnimations(tile);
        tile.setEnabled(false);
        tile.animate()
                .alpha(0f)
                .scaleX(0.4f)
                .scaleY(0.4f)
                .setDuration(150)
                .withEndAction(() -> {
                    if (tile.isAttachedToWindow()) {
                        tile.setVisibility(View.INVISIBLE);
                    }
                })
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
        JuicyTouchHelper.animateWrongReturnWithShake(
                tile,
                dpToPx(8),
                260L,
                () -> !isWordCompleted && activeDragPointerId == MotionEvent.INVALID_POINTER_ID
        );
    }

    private void onAllLettersPlaced() {
        if (isWordCompleted || roundWords.isEmpty()) return;
        isWordCompleted = true;
        isPromptPlaying = false;
        handler.removeCallbacks(idleHintRunnable);
        cancelHintAnimation();

        WordTask task = roundWords.get(currentWordIndex);
        String word = task.getTargetWord();
        progressManager.unlockWordSticker(word);
        progressManager.recordAttemptResult(word, totalWrongAttemptsInWord == 0);
        int updatedStars = progressManager.addStar();
        tvStars.setText(String.valueOf(updatedStars));
        armMilestoneBubbleParty(progressManager.isBubblePartyMilestone(updatedStars), bubblePartyView, soundManager);

        lettersPoolContainer.setVisibility(View.GONE);
        if (wordActionRow != null) wordActionRow.setVisibility(View.VISIBLE);
        btnNextWord.setVisibility(View.VISIBLE);
        btnNextWord.setScaleX(0.6f);
        btnNextWord.setScaleY(0.6f);
        btnNextWord.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator()).start();

        playWordRevivalSequence(task);
    }

    private void revealCompletedWord(WordTask task) {
        if (isCharacterRevealed || !isWordCompleted || isFinishing() || isDestroyed()) return;
        isCharacterRevealed = true;
        String word = task.getTargetWord();
        for (TextView slot : slotViews) {
            slot.setBackgroundResource(getBukvarTileDrawable(slot.getText().toString()));
        }
        if (syllableArcsView != null) syllableArcsView.celebrateAllArcs();

        ivCharacter.clearColorFilter();
        ivCharacter.setAlpha(1f);

        tvCharacterBadge.setBackgroundResource(R.drawable.bg_listen_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_navy));
        int streak = progressManager.getCurrentStreak();
        tvCharacterBadge.setText(progressManager.isStreakMilestone() ? (word + " • 🔥 " + streak + "!") : word);

        if (isResumed) {
            mascotCelebrate();
            JuicyTouchHelper.playWordRevivalAnimation(ivCharacter, task.getRevivalAnim());
            JuicyTouchHelper.playCelebrationRingBurst(celebrationWordGlow);
            ConfettiView.Theme wordTheme = pickThemeForWord(task);
            if (progressManager.isStreakMilestone() && wordTheme != ConfettiView.Theme.RAINBOW_STARS) {
                confettiView.burstCombined(wordTheme, ConfettiView.Theme.RAINBOW_STARS);
            } else {
                confettiView.burstTheme(wordTheme);
            }
        }
    }

    private void playWordRevivalSequence(WordTask task) {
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

        WordTaskAudioDirector.playRevivalSequence(
                soundManager, task, childProfileStore.getSpeechMode(), seq,
                () -> revealCompletedWord(task),
                this::triggerPendingBubblePartyIfReady,
                () -> isFinishing() || isDestroyed()
        );
    }

    private ConfettiView.Theme pickThemeForWord(WordTask task) {
        String anim = task.getRevivalAnim();
        if ("FLOAT_BUBBLES".equals(anim)) {
            return ConfettiView.Theme.WATER_SPLASH;
        }
        if ("FLUTTER_FLY".equals(anim)) {
            return ConfettiView.Theme.DANDELION_PUFFS;
        }
        String word = task.getTargetWord();
        if ("ЛІС".equals(word) || "МАК".equals(word) || "СОНЦЕ".equals(word)) {
            return ConfettiView.Theme.DANDELION_PUFFS;
        }
        return ConfettiView.Theme.RAINBOW_STARS;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isPromptPlaying && !isWordCompleted) {
            resetIdleHintTimer();
        }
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
        JuicyTouchHelper.cancelAllViewAnimations(tileViews);
        JuicyTouchHelper.resetCelebrationRing(celebrationWordGlow);
        JuicyTouchHelper.cancelWordRevival(ivCharacter);
        super.onDestroy();
    }
}
