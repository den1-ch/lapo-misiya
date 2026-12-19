package com.reading.pawreading.ui;

import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.MemoryAudioDirector;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.MemoryPreferences;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.MemoryCard;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.util.MemoryDeckBuilder;
import com.reading.pawreading.ui.view.BubblePartyOverlayView;
import com.reading.pawreading.ui.view.ConfettiView;
import com.reading.pawreading.ui.view.MemoryCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Гра 5 — «Пам’ять: Слово ↔ Картинка» («Галявина пам’яті») на Android (Рівень 4 — ui/).
 * Повний паритет з iPadOS MemoryGameScreen: 6 | 8 карток, тиша при відкритті (або автоозвучення),
 * +1 ⭐ за кожну знайдену пару, відкриття наліпки в Альбомі друзів та безпечна координація BubbleParty.
 */
public class MemoryGameActivity extends BaseChildActivity {

    static final String STATE_PAIR_COUNT = "state_memory_pair_count";
    private static final long MISMATCH_PAUSE_MS = 1400L;
    private static final long FLIP_LOCK_MS = 180L;
    private static final long AUTO_SPEAK_DELAY_MS = 240L;
    private static final String[] MATCH_PHRASES = {"Ура, пара!", "Молодець!", "Супер!", "Чудово!"};

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MemoryDeckBuilder.RoundEngine engine = new MemoryDeckBuilder.RoundEngine();
    private final List<MemoryCardView> cardViews = new ArrayList<>();
    private final Random rng = new Random();

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private ChildProfileStore childStore;
    private MemoryPreferences memoryPrefs;

    private LinearLayout gridContainer;
    private TextView tvPairs;
    private TextView tvStars;
    private TextView tvBubble;
    private TextView btnSize6;
    private TextView btnSize8;
    private View winOverlay;
    private ConfettiView confettiView;
    private BubblePartyOverlayView bubblePartyView;

    private Runnable pendingMismatchTask;
    private int roundGeneration = 0;
    private boolean isFlipLocked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_memory_game);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        childStore = ChildProfileStore.getInstance(this);
        memoryPrefs = new MemoryPreferences(this);

        if (savedInstanceState != null) {
            engine.setPairCount(savedInstanceState.getInt(STATE_PAIR_COUNT, 3));
        }

        gridContainer = findViewById(R.id.memoryGridContainer);
        tvPairs = findViewById(R.id.tvMemoryPairs);
        tvStars = findViewById(R.id.tvMemoryStars);
        tvBubble = findViewById(R.id.tvMemoryBubble);
        btnSize6 = findViewById(R.id.btnMemorySize6);
        btnSize8 = findViewById(R.id.btnMemorySize8);
        winOverlay = findViewById(R.id.memoryWinOverlay);
        confettiView = findViewById(R.id.memoryConfettiView);
        bubblePartyView = findViewById(R.id.memoryBubblePartyView);

        ImageButton btnHome = findViewById(R.id.btnHome);
        View btnReplay = findViewById(R.id.btnMemoryReplay);
        View btnWinHome = findViewById(R.id.btnMemoryWinHome);
        View puppyHelper = findViewById(R.id.ivPuppyHelper);

        JuicyTouchHelper.attachToAll(btnReplay, btnWinHome, puppyHelper);
        JuicyTouchHelper.attachSubtle(btnSize6);
        JuicyTouchHelper.attachSubtle(btnSize8);

        btnHome.setOnClickListener(v -> navigateToHome(soundManager, true, MainActivity.class));
        btnWinHome.setOnClickListener(v -> navigateToHome(soundManager, true, MainActivity.class));
        btnReplay.setOnClickListener(v -> {
            soundManager.playEffect(R.raw.snd_pop);
            startFreshRound();
        });
        puppyHelper.setOnClickListener(v -> {
            mascotCelebrate();
            tvBubble.setText(R.string.memory_hint_find_pair);
            soundManager.playSound(R.raw.prompt_memory);
        });

        btnSize6.setOnClickListener(v -> switchPairCount(3));
        btnSize8.setOnClickListener(v -> switchPairCount(4));

        syncSizeToggleUi();
        startFreshRound();
        if (savedInstanceState == null) {
            soundManager.playSound(R.raw.prompt_memory);
            mascotCelebrate();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PAIR_COUNT, engine.getPairCount());
    }

    @VisibleForTesting
    List<MemoryCardView> getCardViewsForTesting() {
        return cardViews;
    }

    private void switchPairCount(int nextCount) {
        if (engine.getPairCount() == nextCount && !engine.isRoundComplete()) return;
        soundManager.playEffect(R.raw.snd_pop);
        engine.setPairCount(nextCount);
        syncSizeToggleUi();
        startFreshRound();
    }

    private void syncSizeToggleUi() {
        boolean isSix = engine.getPairCount() == 3;
        stylePillChip(btnSize6, isSix);
        stylePillChip(btnSize8, !isSix);
    }

    private void startFreshRound() {
        roundGeneration++;
        cancelTimers();
        soundManager.cancelSequence();
        clearPendingBubbleParty();
        isFlipLocked = false;
        winOverlay.setVisibility(View.GONE);
        tvBubble.setText(R.string.memory_hint_find_pair);

        List<WordTask> pool = MemoryDeckBuilder.collectActiveWordPool(progressManager, childStore);
        List<MemoryCard> cards = engine.startRound(pool, rng);
        renderCardGrid(cards);
        syncHudCounters();
    }

    private void renderCardGrid(List<MemoryCard> cards) {
        gridContainer.removeAllViews();
        cardViews.clear();

        boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int cols = isLandscape ? engine.getPairCount() : 2;
        int rows = (int) Math.ceil((double) cards.size() / cols);
        int gapPx = dpToPx(isLandscape ? 12 : 10);

        for (int r = 0; r < rows; r++) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            rowLayout.setMotionEventSplittingEnabled(false);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
            if (r > 0) rowLp.topMargin = gapPx;
            gridContainer.addView(rowLayout, rowLp);

            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= cards.size()) break;
                MemoryCard card = cards.get(idx);
                MemoryCardView cardView = new MemoryCardView(
                        this,
                        card,
                        () -> handleCardTap(idx),
                        () -> handleSpeakTap(idx)
                );
                if (card.getKind() == MemoryCard.Kind.IMAGE) {
                    bindCharacterImage(cardView.getImageView(), card.getTask().getImageResId());
                }
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                if (c > 0) cellLp.setMarginStart(gapPx);
                rowLayout.addView(cardView, cellLp);
                cardViews.add(cardView);
            }
        }
    }

    private void handleCardTap(int index) {
        if (isFlipLocked || isFinishing() || isDestroyed()) return;

        MemoryDeckBuilder.FlipOutcome outcome = engine.tapCard(index);
        if (outcome.type == MemoryDeckBuilder.FlipType.IGNORED) return;

        if (outcome.type == MemoryDeckBuilder.FlipType.SPEAK_ONLY) {
            speakCard(outcome.first, false);
            return;
        }

        final int gen = roundGeneration;
        if (outcome.type == MemoryDeckBuilder.FlipType.FIRST_OPEN) {
            if (outcome.autoClosedMismatch != null) {
                cancelMismatchTask();
                syncIndices(outcome.autoClosedMismatch);
            }
            soundManager.playEffectPitched(R.raw.snd_flip, 1.0f, 0.45f);
            cardViews.get(outcome.first.getIndex()).syncState();
            lockFlipBriefly(gen);

            if (outcome.first.getKind() == MemoryCard.Kind.WORD && memoryPrefs.isAutoSpeakOnReveal()) {
                postForGen(AUTO_SPEAK_DELAY_MS, gen, () -> {
                    if (outcome.first.getState() != MemoryCard.State.CLOSED) {
                        MemoryAudioDirector.speakWordWhole(
                                soundManager, outcome.first.getTask(), childStore.getSpeechMode());
                    }
                });
            }
            return;
        }

        if (outcome.type == MemoryDeckBuilder.FlipType.MISMATCH) {
            soundManager.playEffectPitched(R.raw.snd_flip, 1.0f, 0.45f);
            cardViews.get(outcome.second.getIndex()).syncState();
            lockFlipBriefly(gen);

            MemoryCardView v1 = cardViews.get(outcome.first.getIndex());
            MemoryCardView v2 = cardViews.get(outcome.second.getIndex());
            postForGen(240L, gen, () -> {
                soundManager.playEffectPitched(R.raw.snd_wrong, 1.0f, 0.35f);
                v1.playMismatchWobble();
                v2.playMismatchWobble();
            });

            cancelMismatchTask();
            pendingMismatchTask = () -> {
                pendingMismatchTask = null;
                if (roundGeneration != gen || isFinishing() || isDestroyed()) return;
                int[] closed = engine.clearPendingMismatch();
                if (closed != null) syncIndices(closed);
            };
            mainHandler.postDelayed(pendingMismatchTask, MISMATCH_PAUSE_MS);
            return;
        }

        // Збіг пари!
        soundManager.playEffectPitched(R.raw.snd_flip, 1.0f, 0.45f);
        MemoryCardView v1 = cardViews.get(outcome.first.getIndex());
        MemoryCardView v2 = cardViews.get(outcome.second.getIndex());
        v1.syncState();
        v2.syncState();
        v1.playMatchBounce();
        v2.playMatchBounce();
        lockFlipBriefly(gen);

        int newStars = progressManager.addStar();
        progressManager.unlockWordSticker(outcome.first.getPairId());
        progressManager.recordAttemptResult(outcome.first.getPairId(), outcome.solvedCleanly);
        syncHudCounters();

        tvBubble.setText(MATCH_PHRASES[(engine.getMatchedPairs() - 1) % MATCH_PHRASES.length]);
        mascotCelebrate();
        confettiView.burstTheme(ConfettiView.Theme.RAINBOW_STARS);

        boolean milestone = progressManager.isBubblePartyMilestone(newStars);
        armMilestoneBubbleParty(milestone, bubblePartyView, soundManager);

        MemoryAudioDirector.playMatchCelebration(
                soundManager,
                outcome.first.getTask(),
                childStore.getSpeechMode(),
                outcome.roundComplete,
                () -> roundGeneration != gen || isFinishing() || isDestroyed(),
                () -> {
                    if (roundGeneration != gen || isFinishing() || isDestroyed()) return;
                    triggerPendingBubblePartyIfReady();
                    if (outcome.roundComplete) {
                        tvBubble.setText(R.string.memory_win_title);
                        winOverlay.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void handleSpeakTap(int index) {
        if (isFinishing() || isDestroyed()) return;
        List<MemoryCard> list = engine.getCards();
        if (index < 0 || index >= list.size()) return;
        MemoryCard card = list.get(index);
        if (card.getState() == MemoryCard.State.CLOSED) return;
        speakCard(card, true);
    }

    private void speakCard(MemoryCard card, boolean syllableBySyllable) {
        final int gen = roundGeneration;
        MemoryCardView view = cardViews.get(card.getIndex());
        MemoryAudioDirector.speakWordReading(
                soundManager,
                card.getTask(),
                childStore.getSpeechMode(),
                syllableBySyllable,
                view::highlightCharRange,
                view::clearHighlight,
                () -> roundGeneration != gen || isFinishing() || isDestroyed()
        );
    }

    private void syncIndices(int[] indices) {
        for (int idx : indices) {
            if (idx >= 0 && idx < cardViews.size()) {
                cardViews.get(idx).syncState();
            }
        }
    }

    private void syncHudCounters() {
        tvPairs.setText(getString(R.string.memory_pairs_fmt, engine.getMatchedPairs(), engine.getTotalPairs()));
        tvStars.setText(String.valueOf(progressManager.getStars()));
    }

    private void lockFlipBriefly(int gen) {
        isFlipLocked = true;
        postForGen(FLIP_LOCK_MS, gen, () -> isFlipLocked = false);
    }

    private void postForGen(long delayMs, int gen, Runnable action) {
        mainHandler.postDelayed(() -> {
            if (roundGeneration == gen && !isFinishing() && !isDestroyed()) {
                action.run();
            }
        }, delayMs);
    }

    private void cancelMismatchTask() {
        if (pendingMismatchTask != null) {
            mainHandler.removeCallbacks(pendingMismatchTask);
            pendingMismatchTask = null;
        }
    }

    private void cancelTimers() {
        cancelMismatchTask();
        mainHandler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onPause() {
        cancelTimers();
        isFlipLocked = false;
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        roundGeneration++;
        cancelTimers();
        super.onDestroy();
    }
}
