package com.reading.pawreading.ui;

import android.animation.ObjectAnimator;
import android.content.Intent;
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

import com.airbnb.lottie.LottieAnimationView;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.ArrayList;
import java.util.List;

/**
 * Механіка 2: «Конструктор слів» з підтримкою 4 раундів складності.
 * Підтримує як перетягування літери пальчиком у слот (магнітне прилипання),
 * так і просте натискання на правильну літеру.
 * Після збору слова літери по черзі підсвічуються зліва направо, а тінь перетворюється на кольорового героя!
 */
public class WordBuilderActivity extends BaseChildActivity {

    private static final int[] TILE_DRAWABLES = {
            R.drawable.bg_tile_blue,
            R.drawable.bg_tile_amber,
            R.drawable.bg_tile_emerald,
            R.drawable.bg_tile_purple,
            R.drawable.bg_tile_rose
    };

    private ImageView ivCharacter;
    private TextView tvCharacterBadge;
    private LinearLayout slotsContainer;
    private LinearLayout lettersPoolContainer;
    private TextView btnNextWord;
    private TextView tvStars;
    private LottieAnimationView lottieWordGlow;
    private ConfettiView confettiView;

    private TextView[] roundPills;

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int currentRound = 1;
    private List<WordTask> roundWords = new ArrayList<>();
    private int currentWordIndex = 0;

    private final List<TextView> slotViews = new ArrayList<>();
    private boolean[] slotFilled;
    private boolean isWordCompleted = false;
    private int activeDragPointerId = MotionEvent.INVALID_POINTER_ID;
    private int touchSlop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_word_builder);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        bindViews();
        selectRound(1);
    }

    private void bindViews() {
        ivCharacter = findViewById(R.id.ivCharacter);
        tvCharacterBadge = findViewById(R.id.tvCharacterBadge);
        slotsContainer = findViewById(R.id.slotsContainer);
        lettersPoolContainer = findViewById(R.id.lettersPoolContainer);
        btnNextWord = findViewById(R.id.btnNextWord);
        tvStars = findViewById(R.id.tvStars);
        lottieWordGlow = findViewById(R.id.lottieWordGlow);
        confettiView = findViewById(R.id.confettiView);

        tvStars.setText(String.valueOf(progressManager.getStars()));

        roundPills = new TextView[]{
                findViewById(R.id.pillRound1),
                findViewById(R.id.pillRound2),
                findViewById(R.id.pillRound3),
                findViewById(R.id.pillRound4)
        };
        for (int i = 0; i < roundPills.length; i++) {
            final int r = i + 1;
            roundPills[i].setOnClickListener(v -> {
                soundManager.playSound(R.raw.snd_pop);
                selectRound(r);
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
        btnListen.setOnClickListener(v -> playCurrentWordPrompt(v));

        View characterStage = findViewById(R.id.characterStage);
        characterStage.setOnClickListener(this::playCurrentWordPrompt);

        btnNextWord.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            advanceToNextWord();
        });
    }

    private void playCurrentWordPrompt(View buttonToBounce) {
        if (roundWords.isEmpty()) return;
        buttonToBounce.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80)
                .withEndAction(() -> buttonToBounce.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                .start();
        WordTask task = roundWords.get(currentWordIndex);
        soundManager.playSound(task.getWordAudioResId());
    }

    private void selectRound(int round) {
        handler.removeCallbacksAndMessages(null);
        currentRound = round;
        currentWordIndex = 0;
        roundWords = LevelRepository.getWordsForRound(round);

        for (int i = 0; i < roundPills.length; i++) {
            boolean active = (i + 1) == round;
            roundPills[i].setBackgroundResource(
                    active ? R.drawable.bg_round_pill_active : R.drawable.bg_round_pill_inactive
            );
            roundPills[i].setTextColor(ContextCompat.getColor(
                    this, active ? R.color.white : R.color.text_navy
            ));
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
            int nextRound = (currentRound % 4) + 1;
            selectRound(nextRound);
        } else {
            loadCurrentWord();
        }
    }

    private void loadCurrentWord() {
        handler.removeCallbacksAndMessages(null);
        isWordCompleted = false;
        activeDragPointerId = MotionEvent.INVALID_POINTER_ID;

        WordTask task = roundWords.get(currentWordIndex);
        String word = task.getTargetWord();
        int len = word.length();

        // Скидаємо сцену персонажа у загадковий силует-тінь
        lottieWordGlow.setVisibility(View.GONE);
        ivCharacter.setImageResource(task.getImageResId());
        ivCharacter.setColorFilter(
                ContextCompat.getColor(this, R.color.silhouette_shadow),
                PorterDuff.Mode.SRC_IN
        );
        ivCharacter.setScaleX(0.95f);
        ivCharacter.setScaleY(0.95f);
        ivCharacter.setRotation(0f);

        tvCharacterBadge.setText(R.string.who_is_hiding);
        tvCharacterBadge.setBackgroundResource(R.drawable.bg_floating_pill);
        tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_slate));

        btnNextWord.setVisibility(View.GONE);
        lettersPoolContainer.setVisibility(View.VISIBLE);

        buildWordSlots(len);
        buildLetterTiles(task);
    }

    private void buildWordSlots(int wordLength) {
        slotsContainer.removeAllViews();
        slotViews.clear();
        slotFilled = new boolean[wordLength];

        // Автоматично підбираємо розмір слотів, щоб 3, 4 або 5 літер виглядали пропорційно
        int slotWidthDp = wordLength <= 3 ? 68 : (wordLength == 4 ? 60 : 52);
        int slotHeightDp = wordLength <= 3 ? 78 : (wordLength == 4 ? 70 : 62);
        float textSp = wordLength <= 3 ? 34f : (wordLength == 4 ? 30f : 26f);

        for (int i = 0; i < wordLength; i++) {
            TextView slot = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dpToPx(slotWidthDp), dpToPx(slotHeightDp)
            );
            if (i > 0) {
                lp.setMarginStart(dpToPx(8));
            }
            slot.setLayoutParams(lp);
            slot.setBackgroundResource(R.drawable.bg_slot_empty);
            slot.setGravity(Gravity.CENTER);
            slot.setText("_");
            slot.setTextColor(ContextCompat.getColor(this, R.color.slot_border));
            slot.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
            slot.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));

            slotsContainer.addView(slot);
            slotViews.add(slot);
        }
    }

    private void buildLetterTiles(WordTask task) {
        lettersPoolContainer.removeAllViews();
        List<String> letters = task.buildShuffledLettersPool();
        int count = letters.size();

        int tileWidthDp = count <= 4 ? 66 : (count == 5 ? 56 : 48);
        int tileHeightDp = count <= 4 ? 78 : (count == 5 ? 70 : 62);
        float textSp = count <= 4 ? 34f : (count == 5 ? 28f : 24f);

        for (int i = 0; i < count; i++) {
            String letter = letters.get(i);
            TextView tile = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dpToPx(tileWidthDp), dpToPx(tileHeightDp)
            );
            if (i > 0) {
                lp.setMarginStart(dpToPx(8));
            }
            tile.setLayoutParams(lp);
            tile.setBackgroundResource(TILE_DRAWABLES[i % TILE_DRAWABLES.length]);
            tile.setGravity(Gravity.CENTER);
            tile.setText(letter);
            tile.setTextColor(ContextCompat.getColor(this, R.color.white));
            tile.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
            tile.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            tile.setElevation(dpToPx(4));

            // Особливий блиск для магічних літер Ї / Ґ / Я
            if ("Ї".equals(letter) || "Ґ".equals(letter) || "Я".equals(letter)) {
                tile.animate().scaleX(1.06f).scaleY(1.06f).setDuration(400).start();
            }

            attachTileTouchListener(tile, letter);
            lettersPoolContainer.addView(tile);
        }
    }

    private void attachTileTouchListener(TextView tile, String letter) {
        final float[] startRaw = new float[2];

        tile.setOnTouchListener((v, event) -> {
            if (isWordCompleted || !v.isEnabled()) return false;

            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN: {
                    if (activeDragPointerId != MotionEvent.INVALID_POINTER_ID) {
                        return false;
                    }
                    activeDragPointerId = event.getPointerId(0);
                    startRaw[0] = event.getRawX();
                    startRaw[1] = event.getRawY();

                    // Озвучуємо чистий звук літери одразу при дотику!
                    soundManager.playSound(LevelRepository.getPhonemeSoundRes(letter));

                    v.bringToFront();
                    v.setTranslationZ(dpToPx(16));
                    v.animate().scaleX(1.15f).scaleY(1.15f).setDuration(100).start();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    if (event.getPointerId(0) != activeDragPointerId) return true;
                    float dx = event.getRawX() - startRaw[0];
                    float dy = event.getRawY() - startRaw[1];
                    v.setTranslationX(dx);
                    v.setTranslationY(dy);
                    return true;
                }

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (event.getPointerId(event.getActionIndex()) != activeDragPointerId
                            && action != MotionEvent.ACTION_CANCEL) {
                        return true;
                    }
                    activeDragPointerId = MotionEvent.INVALID_POINTER_ID;

                    float totalDx = event.getRawX() - startRaw[0];
                    float totalDy = event.getRawY() - startRaw[1];
                    double distance = Math.hypot(totalDx, totalDy);

                    if (distance < touchSlop * 1.5) {
                        // Дитина просто натиснула на літеру — перевіряємо наступний вільний слот
                        handleTileTap((TextView) v, letter);
                    } else {
                        // Дитина перетягнула літеру пальчиком — шукаємо слот під нею
                        handleTileDrop((TextView) v, letter);
                    }
                    return true;
                }
            }
            return false;
        });
    }

    private void handleTileTap(TextView tile, String letter) {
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
            animateGentleWrongTile(tile);
        }
    }

    private void handleTileDrop(TextView tile, String letter) {
        WordTask task = roundWords.get(currentWordIndex);
        String targetWord = task.getTargetWord();

        Rect tileScreenRect = getScreenRect(tile);
        int matchedSlotIdx = -1;

        // Спочатку шукаємо слот, до якого безпосередньо піднесли правильну літеру
        for (int i = 0; i < slotViews.size(); i++) {
            if (slotFilled[i]) continue;
            Rect slotRect = getScreenRect(slotViews.get(i));
            slotRect.inset(-dpToPx(24), -dpToPx(24)); // Магнітна зона притягання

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
            animateGentleWrongTile(tile);
        }
    }

    private void lockLetterIntoSlot(TextView tile, int slotIndex, String letter) {
        slotFilled[slotIndex] = true;
        soundManager.playSound(R.raw.snd_snap);

        // Приховуємо використану плитку в нижньому пулі
        tile.setEnabled(false);
        tile.animate()
                .alpha(0f)
                .scaleX(0.4f)
                .scaleY(0.4f)
                .setDuration(150)
                .withEndAction(() -> tile.setVisibility(View.INVISIBLE))
                .start();

        // Заповнюємо слот із приємним пружинним ефектом
        TextView slot = slotViews.get(slotIndex);
        slot.setText(letter);
        slot.setTextColor(ContextCompat.getColor(this, R.color.white));
        slot.setBackgroundResource(R.drawable.bg_slot_filled);
        slot.setScaleX(0.7f);
        slot.setScaleY(0.7f);
        slot.animate()
                .scaleX(1.08f)
                .scaleY(1.08f)
                .setDuration(180)
                .setInterpolator(new OvershootInterpolator(2.0f))
                .withEndAction(() -> slot.animate().scaleX(1f).scaleY(1f).setDuration(100).start())
                .start();

        // Перевіряємо, чи всі слоти заповнені
        boolean allDone = true;
        for (boolean filled : slotFilled) {
            if (!filled) {
                allDone = false;
                break;
            }
        }

        if (allDone) {
            isWordCompleted = true;
            handler.postDelayed(this::playWordRevivalSequence, 320);
        }
    }

    private void animateGentleWrongTile(TextView tile) {
        soundManager.playSound(R.raw.snd_wrong);

        tile.animate()
                .translationX(0f)
                .translationY(0f)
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

    /**
     * Фінальне оживлення слова:
     * 1) Підсвічуємо кожну букву зліва направо та озвучуємо її звук («К... І... Т...»)
     * 2) Вимовляємо все слово цілком («КІТ!»)
     * 3) Знімаємо сіру тінь — малюнок оживає яскравими кольорами та підстрибує!
     */
    private void playWordRevivalSequence() {
        WordTask task = roundWords.get(currentWordIndex);
        String word = task.getTargetWord();
        long stepDelayMs = 380L;

        for (int i = 0; i < slotViews.size(); i++) {
            final int idx = i;
            final String ch = String.valueOf(word.charAt(i));

            handler.postDelayed(() -> {
                TextView slot = slotViews.get(idx);
                slot.setBackgroundResource(R.drawable.bg_slot_highlight);
                slot.animate()
                        .scaleX(1.18f)
                        .scaleY(1.18f)
                        .setDuration(160)
                        .withEndAction(() -> slot.animate().scaleX(1f).scaleY(1f).setDuration(160).start())
                        .start();
                soundManager.playSound(LevelRepository.getPhonemeSoundRes(ch));
            }, idx * stepDelayMs);
        }

        long revealDelay = slotViews.size() * stepDelayMs + 220L;
        handler.postDelayed(() -> {
            for (TextView slot : slotViews) {
                slot.setBackgroundResource(R.drawable.bg_slot_filled);
            }

            // Звучить ціле слово!
            soundManager.playSound(task.getWordAudioResId());

            // Тінь перетворюється на кольорового анімованого персонажа!
            ivCharacter.clearColorFilter();
            ivCharacter.animate()
                    .scaleX(1.18f)
                    .scaleY(1.18f)
                    .setDuration(350)
                    .setInterpolator(new OvershootInterpolator(2.2f))
                    .withEndAction(() -> {
                        ObjectAnimator wiggle = ObjectAnimator.ofFloat(ivCharacter, "rotation", 0f, 8f);
                        wiggle.setDuration(500);
                        wiggle.setInterpolator(new CycleInterpolator(2f));
                        wiggle.start();
                    })
                    .start();

            lottieWordGlow.setVisibility(View.VISIBLE);
            lottieWordGlow.playAnimation();

            tvCharacterBadge.setText(word + "!");
            tvCharacterBadge.setBackgroundResource(R.drawable.bg_listen_pill);
            tvCharacterBadge.setTextColor(ContextCompat.getColor(this, R.color.text_navy));

            // Салют + зірочка + схвалення
            confettiView.burst();
            int updatedStars = progressManager.addStar();
            tvStars.setText(String.valueOf(updatedStars));

            handler.postDelayed(() -> soundManager.playSound(R.raw.snd_success), 420);
            handler.postDelayed(() -> soundManager.playSound(R.raw.snd_praise), 850);

            // Показуємо велику кнопку переходу до наступного слова
            lettersPoolContainer.setVisibility(View.GONE);
            btnNextWord.setVisibility(View.VISIBLE);
            btnNextWord.setScaleX(0.6f);
            btnNextWord.setScaleY(0.6f);
            btnNextWord.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(300)
                    .setInterpolator(new OvershootInterpolator())
                    .start();
        }, revealDelay);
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
        super.onDestroy();
    }
}
