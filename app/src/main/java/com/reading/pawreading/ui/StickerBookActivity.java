package com.reading.pawreading.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.CycleInterpolator;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.ConfettiView;

import java.util.ArrayList;
import java.util.List;

/**
 * Ідея 1: «Альбом друзів / Колекція наклейок».
 * Кожне прочитане слово назавжди відкриває живу кольорову наклейку.
 * При натисканні на відкритого друга він підстрибує і вимовляє своє слово!
 */
public class StickerBookActivity extends BaseChildActivity {

    static final String STATE_ACTIVE_THEME = "state_active_theme";

    private SoundManager soundManager;
    private ProgressManager progressManager;
    private ChildProfileStore childProfileStore;
    private LinearLayout rowsContainer;
    private TextView tvStickerCount;
    private ConfettiView confettiView;
    private String activeThemeId = "all";
    private Runnable introPromptRunnable;
    private final List<ImageView> stickerIcons = new ArrayList<>();
    private final List<View> stickerCards = new ArrayList<>();
    private final List<Animator> activeWiggleAnims = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sticker_book);

        soundManager = SoundManager.getInstance(this);
        progressManager = new ProgressManager(this);
        childProfileStore = ChildProfileStore.getInstance(this);

        rowsContainer = findViewById(R.id.stickersRowsContainer);
        tvStickerCount = findViewById(R.id.tvStickerCount);
        confettiView = findViewById(R.id.confettiView);

        soundManager.preload(R.raw.prompt_stickers);

        View btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(v -> navigateToHome(soundManager, false, MainActivity.class));

        View btnListen = findViewById(R.id.btnListen);
        btnListen.setOnClickListener(v -> soundManager.playSound(R.raw.prompt_stickers));

        if (savedInstanceState != null) {
            activeThemeId = sanitizeThemeId(savedInstanceState.getString(STATE_ACTIVE_THEME));
        }

        populateStickersGrid();
        if (savedInstanceState == null) {
            introPromptRunnable = () -> {
                introPromptRunnable = null;
                if (isActivityActive()) {
                    soundManager.playSound(R.raw.prompt_stickers);
                }
            };
            rowsContainer.postDelayed(introPromptRunnable, 300L);
        }
    }

    private void cancelPendingIntroPrompt() {
        if (rowsContainer != null && introPromptRunnable != null) {
            rowsContainer.removeCallbacks(introPromptRunnable);
            introPromptRunnable = null;
        }
    }

    @Override
    protected void onPause() {
        cancelPendingIntroPrompt();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        cancelPendingIntroPrompt();
        cancelStickerAnimations();
        super.onDestroy();
    }

    private void cancelStickerAnimations() {
        if (!activeWiggleAnims.isEmpty()) {
            List<Animator> snapshot = new ArrayList<>(activeWiggleAnims);
            activeWiggleAnims.clear();
            for (Animator anim : snapshot) {
                anim.cancel();
            }
        }
        for (ImageView icon : stickerIcons) {
            JuicyTouchHelper.cancelWordRevival(icon);
        }
        stickerIcons.clear();
        JuicyTouchHelper.cancelAllViewAnimations(stickerCards);
        stickerCards.clear();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ACTIVE_THEME, activeThemeId);
    }

    private static String sanitizeThemeId(@Nullable String themeId) {
        if (themeId == null || themeId.isEmpty() || "all".equals(themeId)) {
            return "all";
        }
        for (LevelRepository.ThemeInfo ti : LevelRepository.getThemes()) {
            if (ti.id.equals(themeId)) {
                return themeId;
            }
        }
        return "all";
    }

    private void populateStickersGrid() {
        cancelStickerAnimations();
        rowsContainer.removeAllViews();
        List<WordTask> totalList = childProfileStore.getEffectiveAllWordTasks();
        int totalUnlocked = ChildProfileStore.countUnlockedInTasks(totalList, progressManager);
        tvStickerCount.setText(getString(R.string.sticker_progress_fmt, totalUnlocked, totalList.size()));

        // Верхня стрічка тематичних вкладок колекцій на всю ширину без вертикального обрізання правого чипа
        int sidePadding = getResources().getDimensionPixelSize(R.dimen.game_content_side_padding);
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.setClipToPadding(false);
        tabsScroll.setMotionEventSplittingEnabled(false);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        scrollLp.bottomMargin = dpToPx(12);
        tabsScroll.setLayoutParams(scrollLp);

        LinearLayout tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setClipToPadding(false);
        tabsRow.setPadding(sidePadding, 0, sidePadding, 0);
        tabsRow.setMotionEventSplittingEnabled(false);
        List<LevelRepository.ThemeInfo> themes = LevelRepository.getThemes();
        tabsRow.addView(createThemeTabChip("all", "🌟 Усі (" + totalUnlocked + "/" + totalList.size() + ")", themes.isEmpty()));
        for (int tiIdx = 0; tiIdx < themes.size(); tiIdx++) {
            LevelRepository.ThemeInfo ti = themes.get(tiIdx);
            List<WordTask> themeWords = childProfileStore.getEffectiveWordsForTheme(ti.id);
            int themeTotal = themeWords.size();
            int themeDone = ChildProfileStore.countUnlockedInTasks(themeWords, progressManager);
            String prefix = (themeTotal > 0 && themeDone == themeTotal) ? "🏆 " : "";
            tabsRow.addView(createThemeTabChip(
                    ti.id,
                    prefix + ti.icon + " " + ti.title + " (" + themeDone + "/" + themeTotal + ")",
                    tiIdx == themes.size() - 1
            ));
        }
        tabsScroll.addView(tabsRow);
        rowsContainer.addView(tabsScroll);

        List<WordTask> allWords = childProfileStore.getEffectiveWordsForTheme(activeThemeId);
        for (WordTask t : allWords) {
            soundManager.preload(t.getWordAudioResId());
        }

        int columns = getResources().getInteger(R.integer.sticker_grid_columns);
        int cardHeightPx = getResources().getDimensionPixelSize(R.dimen.sticker_card_height);
        LinearLayout currentRow = null;

        for (int i = 0; i < allWords.size(); i++) {
            if (i % columns == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setClipToPadding(false);
                currentRow.setPadding(sidePadding, 0, sidePadding, 0);
                currentRow.setMotionEventSplittingEnabled(false);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                rowLp.bottomMargin = dpToPx(12);
                currentRow.setLayoutParams(rowLp);
                rowsContainer.addView(currentRow);
            }

            WordTask task = allWords.get(i);
            boolean unlocked = progressManager.isWordUnlocked(task.getTargetWord());
            View card = createStickerCard(task, unlocked, i % columns > 0);
            currentRow.addView(card);
        }

        // Вирівнюємо останній рядок пустими комірками, якщо кількість не кратна кількості колонок
        int remainder = allWords.size() % columns;
        if (remainder != 0 && currentRow != null) {
            for (int pad = 0; pad < columns - remainder; pad++) {
                View spacer = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, cardHeightPx, 1f
                );
                lp.setMarginStart(dpToPx(10));
                spacer.setLayoutParams(lp);
                currentRow.addView(spacer);
            }
        }
    }

    private View createStickerCard(WordTask task, boolean unlocked, boolean addStartMargin) {
        int cardHeightPx = getResources().getDimensionPixelSize(R.dimen.sticker_card_height);
        int iconSizePx = getResources().getDimensionPixelSize(R.dimen.sticker_icon_size);
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, cardHeightPx, 1f);
        if (addStartMargin) {
            lp.setMarginStart(dpToPx(10));
        }
        card.setLayoutParams(lp);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dpToPx(8), dpToPx(10), dpToPx(8), dpToPx(8));
        card.setBackgroundResource(unlocked
                ? R.drawable.bg_sticker_unlocked
                : R.drawable.bg_sticker_locked);
        card.setElevation(dpToPx(unlocked ? 5 : 1));

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
        icon.setLayoutParams(iconLp);
        bindCharacterImage(icon, task.getImageResId());

        if (!unlocked) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0f);
            icon.setColorFilter(new ColorMatrixColorFilter(cm));
            icon.setAlpha(0.42f);
        }

        TextView label = new TextView(this);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        labelLp.topMargin = dpToPx(6);
        label.setLayoutParams(labelLp);
        label.setText(unlocked ? task.getTargetWord() : "? ? ?");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        label.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        label.setTextColor(ContextCompat.getColor(
                this, unlocked ? R.color.text_navy : R.color.text_slate
        ));

        card.addView(icon);
        card.addView(label);
        stickerIcons.add(icon);
        stickerCards.add(card);
        JuicyTouchHelper.attach(card);

        card.setOnClickListener(v -> {
            if (unlocked) {
                if (ChildProfileStore.isCustomChildTask(task)) {
                    soundManager.speakCustomWord(task.getTargetWord(), childProfileStore.getSpeechMode(), null);
                } else {
                    soundManager.playSound(task.getWordAudioResId());
                }
                JuicyTouchHelper.bounceJoyfully(v);
                JuicyTouchHelper.playWordRevivalAnimation(icon, task.getRevivalAnim());
                int[] loc = new int[2];
                int[] overlayLoc = new int[2];
                v.getLocationInWindow(loc);
                confettiView.getLocationInWindow(overlayLoc);
                float cx = loc[0] - overlayLoc[0] + v.getWidth() * 0.5f;
                float cy = loc[1] - overlayLoc[1] + v.getHeight() * 0.4f;
                confettiView.burstAt(cx, cy, ConfettiView.Theme.RAINBOW_STARS);
            } else {
                soundManager.playSound(R.raw.snd_pop);
                JuicyTouchHelper.cancelPendingViewAnimations(v);
                ObjectAnimator wiggle = ObjectAnimator.ofFloat(v, "translationX", 0f, dpToPx(6));
                wiggle.setDuration(240);
                wiggle.setInterpolator(new CycleInterpolator(2f));
                wiggle.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        activeWiggleAnims.remove(wiggle);
                        if (v.getTag(R.id.tag_juicy_shake_anim) == wiggle) {
                            v.setTag(R.id.tag_juicy_shake_anim, null);
                        }
                        v.setTranslationX(0f);
                    }
                });
                v.setTag(R.id.tag_juicy_shake_anim, wiggle);
                activeWiggleAnims.add(wiggle);
                wiggle.start();
            }
        });

        return card;
    }

    private View createThemeTabChip(String themeId, String title, boolean isLast) {
        TextView chip = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dpToPx(40)
        );
        if (!isLast) {
            lp.setMarginEnd(dpToPx(8));
        }
        chip.setLayoutParams(lp);
        boolean active = themeId.equals(activeThemeId);
        stylePillChip(chip, active);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dpToPx(14), 0, dpToPx(14), 0);
        chip.setText(title);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        chip.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        JuicyTouchHelper.attach(chip);
        chip.setOnClickListener(v -> {
            if (!themeId.equals(activeThemeId)) {
                soundManager.playSound(R.raw.snd_pop);
                activeThemeId = themeId;
                populateStickersGrid();
            }
        });
        return chip;
    }
}
