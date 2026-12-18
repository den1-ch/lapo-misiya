package com.reading.pawreading.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ChildNameAudioCatalog;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.ui.util.JuicyTouchHelper;

/**
 * UI-контролер картки «⭐ Ім’я дитини в іграх» у Батьківському куточку (Рівень 4, без циклічних імпортів).
 * Доступний виключно за Батьківським шлюзом.
 */
public final class ChildProfileSectionHelper {

    public interface HostCallbacks {
        void onRequestChildPhotoPick();
        void onProfileChanged();
        void submitBackgroundTask(Runnable task);
    }

    private final Activity activity;
    private final ChildProfileStore store;
    private final SoundManager soundManager;
    private final HostCallbacks callbacks;

    private final ImageView ivChildAvatar;
    private final EditText etChildName;
    private final TextView btnChildPhotoPick;
    private final TextView btnChildPhotoReset;
    private final TextView btnChildModeAuto;
    private final TextView btnChildModeSyllables;
    private final TextView tvChildTtsStatus;
    private final TextView btnChildPreview;
    private final TextView btnChildSave;
    private final TextView btnChildRemove;
    private final TextView tvChildProfileStatus;

    private String selectedMode;
    private int avatarGeneration = 0;
    private final Runnable ttsAvailabilityListener = this::refreshTtsStatus;

    public ChildProfileSectionHelper(
            Activity activity,
            ChildProfileStore store,
            SoundManager soundManager,
            HostCallbacks callbacks
    ) {
        this.activity = activity;
        this.store = store;
        this.soundManager = soundManager;
        this.callbacks = callbacks;

        this.ivChildAvatar = activity.findViewById(R.id.ivChildAvatar);
        this.etChildName = activity.findViewById(R.id.etChildName);
        this.btnChildPhotoPick = activity.findViewById(R.id.btnChildPhotoPick);
        this.btnChildPhotoReset = activity.findViewById(R.id.btnChildPhotoReset);
        this.btnChildModeAuto = activity.findViewById(R.id.btnChildModeAuto);
        this.btnChildModeSyllables = activity.findViewById(R.id.btnChildModeSyllables);
        this.tvChildTtsStatus = activity.findViewById(R.id.tvChildTtsStatus);
        this.btnChildPreview = activity.findViewById(R.id.btnChildPreview);
        this.btnChildSave = activity.findViewById(R.id.btnChildSave);
        this.btnChildRemove = activity.findViewById(R.id.btnChildRemove);
        this.tvChildProfileStatus = activity.findViewById(R.id.tvChildProfileStatus);

        ChildProfileStore.Profile existing = store.getProfile();
        this.selectedMode = existing != null ? existing.speechMode : ChildProfileStore.SPEECH_MODE_AUTO;
        if (existing != null) {
            etChildName.setText(existing.name);
        }

        JuicyTouchHelper.attachToAll(
                btnChildPhotoPick, btnChildPhotoReset, btnChildModeAuto,
                btnChildModeSyllables, btnChildPreview, btnChildSave, btnChildRemove
        );

        bindListeners();
        soundManager.addTtsAvailabilityListener(ttsAvailabilityListener);
        refreshUi();
    }

    private void bindListeners() {
        btnChildPhotoPick.setOnClickListener(v -> callbacks.onRequestChildPhotoPick());

        btnChildPhotoReset.setOnClickListener(v -> {
            v.setEnabled(false);
            ++avatarGeneration;
            callbacks.submitBackgroundTask(() -> {
                store.deletePhoto();
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    v.setEnabled(true);
                    soundManager.playSound(R.raw.snd_pop);
                    setStatus("Фото скинуто до стандартного аватара.", false);
                    refreshUi();
                    callbacks.onProfileChanged();
                });
            });
        });

        btnChildModeAuto.setOnClickListener(v -> selectMode(ChildProfileStore.SPEECH_MODE_AUTO));
        btnChildModeSyllables.setOnClickListener(v -> selectMode(ChildProfileStore.SPEECH_MODE_SYLLABLES));

        btnChildPreview.setOnClickListener(v -> {
            ChildProfileStore.ValidationResult check =
                    ChildProfileStore.validateName(etChildName.getText().toString());
            if (!check.valid) {
                soundManager.playSound(R.raw.snd_wrong);
                setStatus(check.error, true);
                return;
            }
            setStatus("Озвучуємо «" + check.normalized + "»…", false);
            btnChildPreview.setEnabled(false);
            Runnable restore = () -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    btnChildPreview.setEnabled(true);
                }
            };
            soundManager.speakCustomWord(check.normalized, selectedMode, restore, restore);
        });

        btnChildSave.setOnClickListener(v -> {
            ChildProfileStore.ValidationResult res =
                    store.saveProfile(etChildName.getText().toString(), selectedMode);
            if (!res.valid) {
                soundManager.playSound(R.raw.snd_wrong);
                setStatus(res.error, true);
                return;
            }
            etChildName.setText(res.normalized);
            int round = ChildProfileStore.resolveRoundForLength(res.normalized.length());
            soundManager.playSound(R.raw.snd_snap);
            setStatus("Ім’я «" + res.normalized + "» збережено! Додано до Раунду " + round + " та «Альбому друзів».", false);
            refreshUi();
            callbacks.onProfileChanged();
        });

        btnChildRemove.setOnClickListener(v -> {
            v.setEnabled(false);
            ++avatarGeneration;
            callbacks.submitBackgroundTask(() -> {
                store.clearProfile();
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    v.setEnabled(true);
                    selectedMode = ChildProfileStore.SPEECH_MODE_AUTO;
                    etChildName.setText("");
                    soundManager.playSound(R.raw.snd_pop);
                    setStatus("Профіль дитини прибрано з ігор.", false);
                    refreshUi();
                    callbacks.onProfileChanged();
                });
            });
        });
    }

    private void selectMode(String mode) {
        if (mode.equals(selectedMode)) return;
        selectedMode = mode;
        if (store.hasProfile()) {
            store.setSpeechMode(mode);
            callbacks.onProfileChanged();
        }
        soundManager.playSound(R.raw.snd_pop);
        refreshModePills();
        refreshTtsStatus();
    }

    public void handlePhotoPicked(Uri uri) {
        if (uri == null || activity.isFinishing() || activity.isDestroyed()) return;
        setStatus("Обробка фото профілю…", false);
        final int gen = ++avatarGeneration;
        callbacks.submitBackgroundTask(() -> {
            boolean saved = store.savePhotoFromUri(activity.getApplicationContext(), uri);
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed() || gen != avatarGeneration) return;
                if (saved) {
                    soundManager.playSound(R.raw.snd_snap);
                    setStatus("Фото збережено локально на цьому пристрої!", false);
                    refreshUi();
                    callbacks.onProfileChanged();
                } else {
                    soundManager.playSound(R.raw.snd_wrong);
                    setStatus("Не вдалося обробити обране фото. Спробуйте інше зображення.", true);
                }
            });
        });
    }

    public void refreshUi() {
        boolean hasProfile = store.hasProfile();
        boolean hasPhoto = store.hasCustomPhoto();

        btnChildPhotoPick.setText(hasPhoto ? R.string.parent_child_photo_change : R.string.parent_child_photo_pick);
        btnChildPhotoReset.setVisibility(hasPhoto ? View.VISIBLE : View.GONE);
        btnChildRemove.setVisibility(hasProfile ? View.VISIBLE : View.GONE);

        final int gen = ++avatarGeneration;
        Bitmap cached = hasPhoto ? store.getCachedBitmap() : null;
        if (cached != null) {
            ivChildAvatar.setImageBitmap(cached);
        } else {
            ivChildAvatar.setImageResource(R.drawable.img_child);
            if (hasPhoto) {
                callbacks.submitBackgroundTask(() -> {
                    Bitmap decoded = store.loadBitmap();
                    if (decoded == null || decoded.isRecycled()) return;
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed() || gen != avatarGeneration) return;
                        if (!decoded.isRecycled()) {
                            ivChildAvatar.setImageBitmap(decoded);
                        }
                    });
                });
            }
        }

        refreshModePills();
        refreshTtsStatus();
    }

    private void refreshModePills() {
        boolean autoActive = ChildProfileStore.SPEECH_MODE_AUTO.equals(selectedMode);
        stylePill(btnChildModeAuto, autoActive);
        stylePill(btnChildModeSyllables, !autoActive);
    }

    private void stylePill(TextView pill, boolean active) {
        pill.setBackgroundResource(active ? R.drawable.bg_round_pill_active : R.drawable.bg_round_pill_inactive);
        pill.setTextColor(ContextCompat.getColor(activity, active ? R.color.white : R.color.text_navy));
    }

    public void refreshTtsStatus() {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        boolean ukAvailable = soundManager.isLocalUkrainianTtsAvailable();
        String currentName = etChildName.getText() != null ? etChildName.getText().toString() : "";
        boolean hasStudio = ChildNameAudioCatalog.hasStudioAudio(currentName);
        if (ChildProfileStore.SPEECH_MODE_SYLLABLES.equals(selectedMode)) {
            tvChildTtsStatus.setText("🐾 Обрано складове озвучення голосом Цуценяти Тосі (100% офлайн).");
        } else if (hasStudio) {
            tvChildTtsStatus.setText("✨ Доступна студійна озвучка голосом Цуценяти Тосі (100% офлайн)!");
        } else if (ukAvailable) {
            tvChildTtsStatus.setText("✅ Локальний український голос (uk-UA) доступний на цьому пристрої.");
        } else {
            tvChildTtsStatus.setText("ℹ️ Локальний голос uk-UA не знайдено — автоматично озвучуватиметься по складах голосом Тосі.");
        }
    }

    private void setStatus(String message, boolean isError) {
        if (message == null || message.isEmpty()) {
            tvChildProfileStatus.setVisibility(View.GONE);
            tvChildProfileStatus.setText("");
            return;
        }
        tvChildProfileStatus.setVisibility(View.VISIBLE);
        tvChildProfileStatus.setTextColor(Color.parseColor(isError ? "#B91C1C" : "#15803D"));
        tvChildProfileStatus.setText(message);
    }

    public void destroy() {
        soundManager.removeTtsAvailabilityListener(ttsAvailabilityListener);
    }
}
