package com.reading.pawreading.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.reading.pawreading.BuildConfig;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.FamilyPhotoStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.JuicyTouchHelper;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Захищений Батьківський куточок (відкривається виключно через AdultMathGateDialog):
 * - Статистика прогресу дитини та керування активними раундами 1..5
 * - Перемикач звуку (Mute / Unmute) зі збереженням на пристрої
 * - Секція «📸 Сімейні фото (ТАТО / МАМА / БАБА / ДІДО)» через системний Android Photo Picker
 * - Блок «Про застосунок», підказка App Pinning і зовнішні посилання виключно для дорослих
 */
public class ParentDashboardActivity extends BaseChildActivity {

    private static final String STATE_PENDING_PHOTO_KEY = "pending_photo_slot_key";
    private static final String URL_PRIVACY = "https://read.orbitatomlab.com/privacy";
    private static final String URL_SUPPORT = "https://read.orbitatomlab.com/support";
    private static final String URL_EMAIL = "mailto:apps@orbitatomlab.com";
    private static final String URL_STUDIO = "https://orbitatomlab.com";

    private ProgressManager progressManager;
    private SoundManager soundManager;
    private FamilyPhotoStore familyPhotoStore;
    private ChildProfileStore childProfileStore;
    private ChildProfileSectionHelper childProfileHelper;
    private final ExecutorService photoExecutor = Executors.newSingleThreadExecutor();

    private TextView tvSummaryStats;
    private TextView tvMasteredList;
    private TextView tvPracticeList;
    private TextView tvSoundMuteSubtitle;
    private TextView btnToggleSoundMute;
    private LinearLayout familyPhotosContainer;
    private TextView tvFamilyPhotosStatus;
    private CheckBox[] roundCheckBoxes;
    private String pendingPhotoSlotKey;
    private int photoGridGeneration;
    private AlertDialog resetConfirmDialog;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::onPhotoPicked);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_dashboard);

        if (savedInstanceState != null) {
            pendingPhotoSlotKey = savedInstanceState.getString(STATE_PENDING_PHOTO_KEY);
        }

        progressManager = new ProgressManager(this);
        soundManager = SoundManager.getInstance(this);
        familyPhotoStore = FamilyPhotoStore.getInstance(this);
        childProfileStore = ChildProfileStore.getInstance(this);

        tvSummaryStats = findViewById(R.id.tvSummaryStats);
        tvMasteredList = findViewById(R.id.tvMasteredList);
        tvPracticeList = findViewById(R.id.tvPracticeList);
        tvSoundMuteSubtitle = findViewById(R.id.tvSoundMuteSubtitle);
        btnToggleSoundMute = findViewById(R.id.btnToggleSoundMute);
        familyPhotosContainer = findViewById(R.id.familyPhotosContainer);
        tvFamilyPhotosStatus = findViewById(R.id.tvFamilyPhotosStatus);

        roundCheckBoxes = new CheckBox[]{
                findViewById(R.id.cbRound1), findViewById(R.id.cbRound2),
                findViewById(R.id.cbRound3), findViewById(R.id.cbRound4), findViewById(R.id.cbRound5)
        };

        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(v -> {
            soundManager.playSound(R.raw.snd_pop);
            finish();
        });

        View btnReset = findViewById(R.id.btnResetProgress);
        View btnPrivacy = findViewById(R.id.btnLinkPrivacy);
        View btnSupport = findViewById(R.id.btnLinkSupport);
        View btnEmail = findViewById(R.id.btnLinkEmail);
        View btnStudio = findViewById(R.id.btnLinkStudio);
        JuicyTouchHelper.attachToAll(
                btnReset, btnToggleSoundMute, btnPrivacy, btnSupport, btnEmail, btnStudio
        );

        setupSoundMuteToggle();
        MemorySettingsSectionHelper.bind(this, soundManager);
        setupRoundCheckBoxes();
        setupAboutAndExternalLinks(btnPrivacy, btnSupport, btnEmail, btnStudio);

        btnReset.setOnClickListener(v -> {
            if (isFinishing() || isDestroyed()) return;
            if (resetConfirmDialog != null && resetConfirmDialog.isShowing()) {
                resetConfirmDialog.dismiss();
            }
            resetConfirmDialog = new AlertDialog.Builder(this)
                    .setTitle("Скинути прогрес?")
                    .setMessage("Усі зірочки, відкриті наклейки та статистика почнуться спочатку.")
                    .setPositiveButton("Так, скинути", (d, w) -> {
                        progressManager.resetAllProgress();
                        for (CheckBox cb : roundCheckBoxes) {
                            cb.setChecked(true);
                        }
                        refreshStatsUI();
                    })
                    .setNegativeButton("Скасувати", null)
                    .create();
            resetConfirmDialog.setOnDismissListener(d -> {
                if (resetConfirmDialog == d) {
                    resetConfirmDialog = null;
                }
            });
            resetConfirmDialog.show();
        });

        childProfileHelper = new ChildProfileSectionHelper(this, childProfileStore, soundManager, new ChildProfileSectionHelper.HostCallbacks() {
            @Override public void onRequestChildPhotoPick() { launchPhotoPicker(ChildProfileStore.KEY_CHILD); }
            @Override public void onProfileChanged() { refreshStatsUI(); }
            @Override public void submitBackgroundTask(Runnable task) { submitPhotoTask(task); }
        });
        renderFamilyPhotosGrid();
        refreshStatsUI();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingPhotoSlotKey != null) {
            outState.putString(STATE_PENDING_PHOTO_KEY, pendingPhotoSlotKey);
        }
    }

    @Override
    protected void onDestroy() {
        if (childProfileHelper != null) childProfileHelper.destroy();
        if (resetConfirmDialog != null) {
            if (resetConfirmDialog.isShowing()) resetConfirmDialog.dismiss();
            resetConfirmDialog = null;
        }
        photoExecutor.shutdownNow();
        super.onDestroy();
    }

    private void setupSoundMuteToggle() {
        refreshMuteUI();
        btnToggleSoundMute.setOnClickListener(v -> {
            boolean nextMuted = !soundManager.isMuted();
            soundManager.setMuted(nextMuted);
            refreshMuteUI();
            if (!nextMuted) {
                soundManager.playEffectPitched(R.raw.snd_pop, 1.18f, 0.50f);
            }
        });
    }

    private void refreshMuteUI() {
        boolean muted = soundManager.isMuted();
        btnToggleSoundMute.setText(muted ? R.string.parent_sound_off_btn : R.string.parent_sound_on_btn);
        btnToggleSoundMute.setBackgroundResource(muted ? R.drawable.bg_round_pill_inactive : R.drawable.bg_round_pill_active);
        btnToggleSoundMute.setTextColor(ContextCompat.getColor(this, muted ? R.color.text_slate : R.color.white));
        tvSoundMuteSubtitle.setText(muted ? R.string.parent_sound_off_sub : R.string.parent_sound_on_sub);
    }

    private void setupRoundCheckBoxes() {
        for (int i = 0; i < roundCheckBoxes.length; i++) {
            final int roundNum = i + 1;
            CheckBox cb = roundCheckBoxes[i];
            cb.setChecked(progressManager.isRoundEnabled(roundNum));
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!progressManager.setRoundEnabled(roundNum, isChecked)) {
                    buttonView.setChecked(true);
                    Toast.makeText(this, "Має бути активний хоча б один раунд", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void setupAboutAndExternalLinks(
            View btnPrivacy, View btnSupport, View btnEmail, View btnStudio
    ) {
        TextView tvAboutVersion = findViewById(R.id.tvAboutVersion);
        tvAboutVersion.setText("Лапо-Місія v" + BuildConfig.VERSION_NAME
                + " • OrbitAtomLab • Без реклами та без збору даних");

        btnPrivacy.setOnClickListener(v -> openExternalUri(URL_PRIVACY));
        btnSupport.setOnClickListener(v -> openExternalUri(URL_SUPPORT));
        btnEmail.setOnClickListener(v -> openExternalUri(URL_EMAIL));
        btnStudio.setOnClickListener(v -> openExternalUri(URL_STUDIO));
    }

    private void openExternalUri(String rawUrl) {
        soundManager.playSound(R.raw.snd_pop);
        Uri uri = Uri.parse(rawUrl);
        Intent intent = rawUrl.startsWith("mailto:")
                ? new Intent(Intent.ACTION_SENDTO, uri)
                : new Intent(Intent.ACTION_VIEW, uri);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, "Не знайдено застосунок для відкриття посилання", Toast.LENGTH_SHORT).show();
        }
    }

    private void renderFamilyPhotosGrid() {
        final int generation = ++photoGridGeneration;
        familyPhotosContainer.removeAllViews();
        List<FamilyPhotoStore.PortraitSlot> slots = FamilyPhotoStore.getSlots();
        Typeface roundedBold = Typeface.create("sans-serif-rounded", Typeface.BOLD);

        LinearLayout currentRow = null;
        for (int i = 0; i < slots.size(); i++) {
            if (i % 2 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                );
                if (i > 0) rowLp.topMargin = dp(10);
                currentRow.setLayoutParams(rowLp);
                familyPhotosContainer.addView(currentRow);
            }
            if (currentRow != null) {
                currentRow.addView(createPortraitCard(slots.get(i), i % 2 == 1, roundedBold, generation));
            }
        }
        if (slots.size() % 2 == 1 && currentRow != null) {
            View spacer = new View(this);
            spacer.setVisibility(View.INVISIBLE);
            LinearLayout.LayoutParams spacerLp = new LinearLayout.LayoutParams(0, 0, 1f);
            spacerLp.setMarginStart(dp(10));
            spacer.setLayoutParams(spacerLp);
            currentRow.addView(spacer);
        }
    }

    private View createPortraitCard(
            FamilyPhotoStore.PortraitSlot slot, boolean addStartMargin, Typeface roundedBold, int generation
    ) {
        boolean hasCustom = familyPhotoStore.hasCustomPhoto(slot.key);
        Bitmap cached = hasCustom ? familyPhotoStore.getCachedBitmap(slot.key) : null;

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(10), dp(12), dp(10), dp(10));
        card.setBackground(makeCardBox("#FFFFFF", hasCustom ? "#F59E0B" : "#FDE68A", 2, 18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        if (addStartMargin) lp.setMarginStart(dp(10));
        card.setLayoutParams(lp);

        ImageView preview = new ImageView(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(dp(68), dp(68)));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setContentDescription(slot.label);
        final String previewTag = slot.key + "#" + generation;
        preview.setTag(previewTag);
        if (cached != null) {
            preview.setImageBitmap(cached);
        } else {
            preview.setImageResource(slot.defaultDrawableRes);
            if (hasCustom) {
                loadPortraitAsync(slot, preview, previewTag, generation);
            }
        }
        card.addView(preview);

        TextView tvWord = new TextView(this);
        tvWord.setText(slot.word);
        tvWord.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tvWord.setTextColor(ContextCompat.getColor(this, R.color.text_navy));
        tvWord.setTypeface(roundedBold);
        tvWord.setPadding(0, dp(6), 0, 0);
        card.addView(tvWord);

        TextView tvState = new TextView(this);
        tvState.setText(hasCustom ? "✨ Власне фото" : "🎨 Ілюстрація");
        tvState.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tvState.setTextColor(Color.parseColor(hasCustom ? "#15803D" : "#64748B"));
        tvState.setPadding(0, dp(2), 0, dp(8));
        card.addView(tvState);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);

        TextView btnPick = makeChipButton(hasCustom ? "📷 Змінити" : "📷 Обрати",
                "#0284C7", "#0284C7", Color.WHITE, roundedBold);
        btnPick.setOnClickListener(v -> launchPhotoPicker(slot.key));
        actions.addView(btnPick);

        if (hasCustom) {
            TextView btnReset = makeChipButton("↩ Скинути",
                    "#FEE2E2", "#FCA5A5", Color.parseColor("#B91C1C"), roundedBold);
            LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(36));
            resetLp.setMarginStart(dp(6));
            btnReset.setLayoutParams(resetLp);
            btnReset.setOnClickListener(v -> {
                v.setEnabled(false);
                ++photoGridGeneration;
                submitPhotoTask(() -> {
                    familyPhotoStore.deletePhoto(slot.key);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        soundManager.playSound(R.raw.snd_pop);
                        setFamilyStatus("Портрет «" + slot.word + "» скинуто до стандартної ілюстрації.", false);
                        renderFamilyPhotosGrid();
                    });
                });
            });
            actions.addView(btnReset);
        }

        card.addView(actions);
        return card;
    }

    private TextView makeChipButton(
            String text, String fillHex, String strokeHex, int textColor, Typeface tf
    ) {
        TextView btn = new TextView(this);
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(36)
        ));
        btn.setBackground(makeCardBox(fillHex, strokeHex, 1, 14));
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(10), 0, dp(10), 0);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        btn.setTypeface(tf);
        JuicyTouchHelper.attach(btn);
        return btn;
    }

    private void launchPhotoPicker(String slotKey) {
        if (pendingPhotoSlotKey != null || isFinishing() || isDestroyed()) {
            return;
        }
        pendingPhotoSlotKey = slotKey;
        try {
            photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        } catch (RuntimeException ex) {
            pendingPhotoSlotKey = null;
            setFamilyStatus("Не вдалося відкрити галерею на цьому пристрої.", true);
        }
    }

    private void loadPortraitAsync(
            FamilyPhotoStore.PortraitSlot slot, ImageView preview, String expectedTag, int generation
    ) {
        submitPhotoTask(() -> {
            Bitmap decoded = familyPhotoStore.loadBitmap(slot.key);
            if (decoded == null || decoded.isRecycled()) return;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (generation != photoGridGeneration || !expectedTag.equals(preview.getTag())) return;
                if (!decoded.isRecycled()) {
                    preview.setImageBitmap(decoded);
                }
            });
        });
    }

    private void onPhotoPicked(Uri uri) {
        final String slotKey = pendingPhotoSlotKey;
        pendingPhotoSlotKey = null;
        if (uri == null || isFinishing() || isDestroyed() || photoExecutor.isShutdown()) return;
        if (ChildProfileStore.KEY_CHILD.equals(slotKey)) {
            if (childProfileHelper != null) childProfileHelper.handlePhotoPicked(uri);
            return;
        }
        if (!FamilyPhotoStore.isValidKey(slotKey)) return;
        final String word = findWordForSlot(slotKey);
        setFamilyStatus("Обробка портрета «" + word + "»…", false);
        submitPhotoTask(() -> {
            boolean saved = familyPhotoStore.savePhotoFromUri(getApplicationContext(), slotKey, uri);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (saved) {
                    soundManager.playSound(R.raw.snd_snap);
                    setFamilyStatus("Фото для слова «" + word + "» збережено локально на цьому пристрої!", false);
                    renderFamilyPhotosGrid();
                } else {
                    soundManager.playSound(R.raw.snd_wrong);
                    setFamilyStatus("Не вдалося обробити обране фото. Спробуйте інше зображення.", true);
                }
            });
        });
    }

    private void submitPhotoTask(Runnable task) {
        if (isFinishing() || isDestroyed() || photoExecutor.isShutdown()) {
            return;
        }
        try {
            photoExecutor.execute(task);
        } catch (RejectedExecutionException ignored) {
            // Захист від гонки між відправкою фонового завдання та onDestroy()
        }
    }

    private String findWordForSlot(String key) {
        for (FamilyPhotoStore.PortraitSlot slot : FamilyPhotoStore.getSlots()) {
            if (slot.key.equals(key)) return slot.word;
        }
        return "";
    }

    private void setFamilyStatus(String message, boolean isError) {
        tvFamilyPhotosStatus.setVisibility(View.VISIBLE);
        tvFamilyPhotosStatus.setTextColor(Color.parseColor(isError ? "#B91C1C" : "#15803D"));
        tvFamilyPhotosStatus.setText(message);
    }

    private void refreshStatsUI() {
        int stars = progressManager.getStars();
        int bestStreak = progressManager.getBestStreak();
        List<WordTask> effectiveWords = childProfileStore.getEffectiveAllWordTasks();
        int unlocked = ChildProfileStore.countUnlockedInTasks(effectiveWords, progressManager);
        int totalWords = effectiveWords.size();

        tvSummaryStats.setText(String.format(Locale.forLanguageTag("uk-UA"),
                "⭐ Зірочок: %d   |   🔥 Рекорд серії: %d   |   🐾 Друзів: %d з %d",
                stars, bestStreak, unlocked, totalWords));
        List<String> mastered = progressManager.getMasteredItems();
        Collections.sort(mastered);
        tvMasteredList.setText(mastered.isEmpty() ? getString(R.string.parent_empty_stats) : TextUtils.join("  •  ", mastered));
        List<String> practice = progressManager.getPracticeItems();
        Collections.sort(practice);
        tvPracticeList.setText(practice.isEmpty() ? "Немає складних слів — усе чудово!" : TextUtils.join("  •  ", practice));
    }

    private GradientDrawable makeCardBox(String fillHex, String strokeHex, int strokeDp, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(strokeDp), Color.parseColor(strokeHex));
        return gd;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
