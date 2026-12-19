package com.reading.pawreading.audio;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.RawRes;
import androidx.annotation.VisibleForTesting;

import com.reading.pawreading.R;

import java.io.IOException;

/**
 * Адаптивний плеєр фонової музики головного екрана «Прогулянка Долиною» (Рівень 2 — audio/):
 * - Безшовне зациклення 3 треків доби (Ранок / День / Вечір) з м’яким кросфейдом гучності
 * - Автоматичний ducking під час озвучки Тосі з анти-пампінг затримкою 180 мс
 * - Повага до глобального Mute у {@link SoundManager} без конкуруючого AudioFocus
 * - Окреме налаштування {@code home_music_enabled} у {@code paw_reading_audio} (дефолт: увімкнено)
 */
public class HomeMusicPlayer implements BgmBridgeListener {

    public enum TimeOfDay {
        MORNING,
        DAY,
        EVENING
    }

    @VisibleForTesting
    interface TrackHandle {
        void start();

        void setVolume(float volume);

        void release();

        boolean isPlaying();
    }

    @VisibleForTesting
    interface TrackFactory {
        TrackHandle create(Context context, @RawRes int rawResId);
    }

    static final String PREFS_NAME = "paw_reading_audio";
    public static final String KEY_HOME_MUSIC_ENABLED = "home_music_enabled";

    static final float BASE_VOLUME = 0.22f;
    static final float DUCK_FACTOR = 0.32f;
    private static final long FADE_STEP_MS = 30L;
    private static final int FADE_IN_STEPS = 12;
    private static final int CROSSFADE_STEPS = 18;
    private static final long DUCK_RELEASE_DELAY_MS = 180L;

    private final Context appContext;
    private final SharedPreferences prefs;
    private final SoundManager soundManager;
    private final Handler handler;
    private final TrackFactory trackFactory;

    private boolean enabled;
    private boolean activeInValley = false;
    private boolean voiceDucked = false;
    private TimeOfDay currentTod = TimeOfDay.DAY;
    private TrackHandle activeTrack;
    private TrackHandle outgoingTrack;
    private float activeTrackGain = 0f;
    private float outgoingTrackGain = 0f;
    private Runnable fadeRunnable;
    private Runnable duckReleaseRunnable;

    public HomeMusicPlayer(Context context, SoundManager soundManager) {
        this(context, soundManager, new Handler(Looper.getMainLooper()), HomeMusicPlayer::createMediaPlayerTrack);
    }

    @VisibleForTesting
    HomeMusicPlayer(Context context, SoundManager soundManager, Handler handler, TrackFactory trackFactory) {
        this.appContext = context.getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.soundManager = soundManager;
        this.handler = handler;
        this.trackFactory = trackFactory;
        this.enabled = prefs.getBoolean(KEY_HOME_MUSIC_ENABLED, true);
    }

    @RawRes
    public static int resolveRawResForTimeOfDay(TimeOfDay tod) {
        if (tod == TimeOfDay.MORNING) return R.raw.bgm_valley_morning;
        if (tod == TimeOfDay.EVENING) return R.raw.bgm_valley_evening;
        return R.raw.bgm_valley_day;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isGloballyMuted() {
        return soundManager.isMuted();
    }

    public boolean isEffectivelyOn() {
        return enabled && !soundManager.isMuted();
    }

    public TimeOfDay getCurrentTimeOfDay() {
        return currentTod;
    }

    public void setEnabled(boolean nextEnabled) {
        if (this.enabled == nextEnabled) return;
        this.enabled = nextEnabled;
        prefs.edit().putBoolean(KEY_HOME_MUSIC_ENABLED, nextEnabled).apply();
        if (!nextEnabled) {
            stopTracksImmediately();
        } else if (activeInValley && !soundManager.isMuted()) {
            startTrack(currentTod, false);
        }
    }

    public boolean toggleEnabled() {
        if (soundManager.isMuted()) {
            return false;
        }
        setEnabled(!enabled);
        return enabled;
    }

    public void startOrResume(TimeOfDay tod) {
        TimeOfDay safeTod = tod != null ? tod : TimeOfDay.DAY;
        activeInValley = true;
        boolean changed = (currentTod != safeTod);
        currentTod = safeTod;
        if (!isEffectivelyOn()) {
            stopTracksImmediately();
            return;
        }
        if (activeTrack != null && activeTrack.isPlaying() && !changed) {
            applyCurrentVolumes();
            return;
        }
        startTrack(safeTod, activeTrack != null && changed);
    }

    public void setTimeOfDay(TimeOfDay tod) {
        TimeOfDay safeTod = tod != null ? tod : TimeOfDay.DAY;
        if (currentTod == safeTod && activeTrack != null && activeTrack.isPlaying()) return;
        currentTod = safeTod;
        if (activeInValley && isEffectivelyOn()) {
            startTrack(safeTod, activeTrack != null);
        }
    }

    public void pauseAndRelease() {
        activeInValley = false;
        voiceDucked = false;
        clearDuckRelease();
        stopTracksImmediately();
    }

    @Override
    public void onMuteChanged(boolean muted) {
        if (muted) {
            stopTracksImmediately();
        } else if (activeInValley && enabled) {
            startTrack(currentTod, false);
        }
    }

    @Override
    public void onVoiceActiveChanged(boolean active) {
        if (active) {
            clearDuckRelease();
            if (!voiceDucked) {
                voiceDucked = true;
                applyCurrentVolumes();
            }
            return;
        }
        if (!voiceDucked) return;
        clearDuckRelease();
        duckReleaseRunnable = () -> {
            duckReleaseRunnable = null;
            voiceDucked = false;
            applyCurrentVolumes();
        };
        handler.postDelayed(duckReleaseRunnable, DUCK_RELEASE_DELAY_MS);
    }

    @Override
    public void onExternalStopAll() {
        voiceDucked = false;
        clearDuckRelease();
        stopTracksImmediately();
    }

    private void startTrack(TimeOfDay tod, boolean crossfade) {
        cancelFade();
        releaseOutgoingTrack();

        TrackHandle next = trackFactory.create(appContext, resolveRawResForTimeOfDay(tod));
        if (next == null) {
            stopTracksImmediately();
            return;
        }

        if (crossfade && activeTrack != null) {
            outgoingTrack = activeTrack;
            outgoingTrackGain = Math.max(0.05f, activeTrackGain);
        } else {
            releaseActiveTrack();
        }

        activeTrack = next;
        activeTrackGain = 0.05f;
        activeTrack.setVolume(effectiveVolume(activeTrackGain));
        activeTrack.start();

        final int totalSteps = crossfade ? CROSSFADE_STEPS : FADE_IN_STEPS;
        final float startOutGain = outgoingTrackGain;
        final int[] step = {0};
        fadeRunnable = new Runnable() {
            @Override
            public void run() {
                step[0]++;
                float progress = Math.min(1f, (float) step[0] / (float) totalSteps);
                activeTrackGain = 0.05f + 0.95f * progress;
                if (outgoingTrack != null) {
                    outgoingTrackGain = startOutGain * (1f - progress);
                }
                applyCurrentVolumes();
                if (progress >= 1f) {
                    fadeRunnable = null;
                    releaseOutgoingTrack();
                } else {
                    handler.postDelayed(this, FADE_STEP_MS);
                }
            }
        };
        handler.postDelayed(fadeRunnable, FADE_STEP_MS);
    }

    private float effectiveVolume(float normalizedGain) {
        float duckMultiplier = voiceDucked ? DUCK_FACTOR : 1.0f;
        return Math.max(0f, Math.min(1f, normalizedGain * BASE_VOLUME * duckMultiplier));
    }

    private void applyCurrentVolumes() {
        if (activeTrack != null) {
            activeTrack.setVolume(effectiveVolume(activeTrackGain));
        }
        if (outgoingTrack != null) {
            outgoingTrack.setVolume(effectiveVolume(outgoingTrackGain));
        }
    }

    private void clearDuckRelease() {
        if (duckReleaseRunnable != null) {
            handler.removeCallbacks(duckReleaseRunnable);
            duckReleaseRunnable = null;
        }
    }

    private void cancelFade() {
        if (fadeRunnable != null) {
            handler.removeCallbacks(fadeRunnable);
            fadeRunnable = null;
        }
    }

    private void stopTracksImmediately() {
        cancelFade();
        releaseActiveTrack();
        releaseOutgoingTrack();
    }

    private void releaseActiveTrack() {
        if (activeTrack != null) {
            activeTrack.release();
            activeTrack = null;
            activeTrackGain = 0f;
        }
    }

    private void releaseOutgoingTrack() {
        if (outgoingTrack != null) {
            outgoingTrack.release();
            outgoingTrack = null;
            outgoingTrackGain = 0f;
        }
    }

    private static TrackHandle createMediaPlayerTrack(Context context, @RawRes int rawResId) {
        MediaPlayer mp = new MediaPlayer();
        try (AssetFileDescriptor afd = context.getResources().openRawResourceFd(rawResId)) {
            if (afd == null) {
                mp.release();
                return null;
            }
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            mp.setLooping(true);
            mp.prepare();
            return new MediaPlayerTrackHandle(mp);
        } catch (IOException | RuntimeException ignored) {
            try {
                mp.release();
            } catch (RuntimeException ignoredRelease) {
                // Безпечне звільнення
            }
            return null;
        }
    }

    private static final class MediaPlayerTrackHandle implements TrackHandle {
        private final MediaPlayer player;
        private boolean released = false;

        MediaPlayerTrackHandle(MediaPlayer player) {
            this.player = player;
        }

        @Override
        public void start() {
            if (!released) {
                try {
                    player.start();
                } catch (IllegalStateException ignored) {
                    // Ігноруємо стан гонки
                }
            }
        }

        @Override
        public void setVolume(float volume) {
            if (!released) {
                try {
                    player.setVolume(volume, volume);
                } catch (IllegalStateException ignored) {
                    // Ігноруємо стан гонки
                }
            }
        }

        @Override
        public void release() {
            if (!released) {
                released = true;
                try {
                    if (player.isPlaying()) player.stop();
                } catch (IllegalStateException ignored) {
                    // Вже зупинено
                }
                try {
                    player.release();
                } catch (RuntimeException ignored) {
                    // Безпечне звільнення
                }
            }
        }

        @Override
        public boolean isPlaying() {
            if (released) return false;
            try {
                return player.isPlaying();
            } catch (IllegalStateException ignored) {
                return false;
            }
        }
    }
}
