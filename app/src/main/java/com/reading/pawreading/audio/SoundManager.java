package com.reading.pawreading.audio;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.VisibleForTesting;

import com.reading.pawreading.R;
import com.reading.pawreading.ports.FeedbackPorts;

import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Керує всіма звуками гри через SoundPool та вбудований AudioSequencer:
 * - Визначає точну тривалість кожного WAV-файлу з PCM-заголовка
 * - Гарантує єдиний голосовий потік (фрази ніколи не накладаються одна на одну)
 * - Підтримує послідовні ланцюжки озвучки з природними паузами між діями та етапами
 */
public class SoundManager {

    private static final int[] PRAISE_SOUNDS = {
            R.raw.snd_praise,
            R.raw.snd_praise_2,
            R.raw.snd_praise_3,
            R.raw.snd_praise_4,
            R.raw.snd_praise_5
    };

    /**
     * Окремий крок аудіо-послідовності з паузою після завершення звуку та синхронною UI-дією.
     */
    public static class AudioStep {
        public final int rawResId;
        public final long pauseAfterMs;
        public final Runnable onStepStart;

        public AudioStep(int rawResId, long pauseAfterMs, Runnable onStepStart) {
            this.rawResId = rawResId;
            this.pauseAfterMs = Math.max(0L, pauseAfterMs);
            this.onStepStart = onStepStart;
        }
    }

    public static AudioStep step(int rawResId, long pauseAfterMs) {
        return new AudioStep(rawResId, pauseAfterMs, null);
    }

    public static AudioStep stepWithAction(int rawResId, long pauseAfterMs, Runnable onStart) {
        return new AudioStep(rawResId, pauseAfterMs, onStart);
    }

    public static AudioStep pauseStep(long pauseMs, Runnable onStart) {
        return new AudioStep(0, pauseMs, onStart);
    }

    private static final String PREFS_NAME = "paw_reading_audio";
    private static final String KEY_MUTED = "sound_muted";

    private static SoundManager instance;

    private final Context appContext;
    private final SharedPreferences audioPrefs;
    private final AudioManager audioManager;
    private final AudioFocusRequest audioFocusRequest;
    private final SoundPool soundPool;
    private final Handler sequenceHandler = new Handler(Looper.getMainLooper());

    private final Map<Integer, Integer> resToSoundId = new HashMap<>();
    private final Map<Integer, Long> resToDurationMs = new HashMap<>();
    private final Set<Integer> loadedSoundIds = new HashSet<>();
    private final Map<Integer, Integer> pendingPlayMode = new HashMap<>(); // 0=effect, 1=voice, 2=loop
    private final Random random = new Random();
    private final FeedbackPorts.SequenceCancelTracker sequenceCancelTracker =
            new FeedbackPorts.SequenceCancelTracker();

    private int activeLoopStreamId = 0;
    private int activeVoiceStreamId = 0;
    private int sequenceToken = 0;
    private int lastPraiseIndex = -1;
    private boolean muted;
    private boolean hasAudioFocus = false;

    private SoundManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.audioPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.muted = audioPrefs.getBoolean(KEY_MUTED, false);
        this.audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);

        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        this.audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(focusChange -> {
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS
                            || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        hasAudioFocus = false;
                        stopAll();
                    }
                }, sequenceHandler)
                .build();

        this.soundPool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attributes)
                .build();

        this.soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status == 0) {
                loadedSoundIds.add(sampleId);
                Integer mode = pendingPlayMode.remove(sampleId);
                if (mode != null && !muted) {
                    if (mode == 2) {
                        ensureAudioFocus();
                        stopLoop();
                        activeLoopStreamId = pool.play(sampleId, 0.88f, 0.88f, 2, -1, 1.0f);
                    } else if (mode == 1) {
                        ensureAudioFocus();
                        stopActiveVoice();
                        activeVoiceStreamId = pool.play(sampleId, 1.0f, 1.0f, 2, 0, 1.0f);
                    } else {
                        pool.play(sampleId, 0.85f, 0.85f, 1, 0, 1.0f);
                    }
                }
            }
        });

        preload(
                R.raw.snd_pop,
                R.raw.snd_snap,
                R.raw.snd_wrong,
                R.raw.snd_success,
                R.raw.snd_praise,
                R.raw.snd_praise_2,
                R.raw.snd_praise_3,
                R.raw.snd_praise_4,
                R.raw.snd_praise_5
        );
    }

    public static synchronized SoundManager getInstance(Context context) {
        if (instance == null) {
            instance = new SoundManager(context);
        }
        return instance;
    }

    @VisibleForTesting
    public static synchronized void resetInstanceForTesting() {
        if (instance != null) {
            instance.stopAll();
            instance.soundPool.release();
            instance = null;
        }
    }

    @VisibleForTesting
    SoundPool getSoundPoolForTesting() {
        return soundPool;
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        audioPrefs.edit().putBoolean(KEY_MUTED, muted).apply();
        if (muted) {
            stopAll();
        }
    }

    private void ensureAudioFocus() {
        if (muted || hasAudioFocus || audioManager == null) return;
        int result = audioManager.requestAudioFocus(audioFocusRequest);
        hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
    }

    private void abandonAudioFocus() {
        if (hasAudioFocus && audioManager != null) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest);
            hasAudioFocus = false;
        }
    }

    public void preload(int... rawResIds) {
        for (int resId : rawResIds) {
            if (resId != 0 && !resToSoundId.containsKey(resId)) {
                int soundId = soundPool.load(appContext, resId, 1);
                resToSoundId.put(resId, soundId);
                resToDurationMs.put(resId, readWavDurationMs(resId));
            }
        }
    }

    /**
     * Обчислює точну тривалість WAV-файлу в мілісекундах із 44-байтного RIFF-заголовка.
     */
    public long getDurationMs(int rawResId) {
        if (rawResId == 0) return 0L;
        Long cached = resToDurationMs.get(rawResId);
        if (cached != null) {
            return cached;
        }
        long measured = readWavDurationMs(rawResId);
        resToDurationMs.put(rawResId, measured);
        return measured;
    }

    private long readWavDurationMs(int rawResId) {
        try (InputStream is = appContext.getResources().openRawResource(rawResId)) {
            byte[] header = new byte[44];
            int read = 0;
            while (read < 44) {
                int n = is.read(header, read, 44 - read);
                if (n <= 0) break;
                read += n;
            }
            if (read >= 44
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F') {
                long byteRate = ((header[28] & 0xFFL))
                        | ((header[29] & 0xFFL) << 8)
                        | ((header[30] & 0xFFL) << 16)
                        | ((header[31] & 0xFFL) << 24);
                long dataSize = ((header[40] & 0xFFL))
                        | ((header[41] & 0xFFL) << 8)
                        | ((header[42] & 0xFFL) << 16)
                        | ((header[43] & 0xFFL) << 24);
                if (byteRate > 0 && dataSize > 0) {
                    return Math.max(160L, (dataSize * 1000L) / byteRate);
                }
            }
        } catch (Exception ignored) {
        }
        return 600L;
    }

    private boolean isTactileClickEffect(int rawResId) {
        return rawResId == R.raw.snd_pop || rawResId == R.raw.snd_snap;
    }

    /**
     * Короткий тактильний звук кліку/лускання, який не перериває активну голосову чергу.
     */
    public void playEffect(int rawResId) {
        playEffectPitched(rawResId, 1.0f, 0.85f);
    }

    /**
     * Відтворює тактильний звуковий ефект із заданою висотою тону (rate 0.5..2.0) та гучністю,
     * не перериваючи голосову доріжку чи цикл приголосного звука.
     */
    public void playEffectPitched(int rawResId, float rate, float volume) {
        if (muted || rawResId == 0) return;
        float safeRate = Math.max(0.5f, Math.min(2.0f, rate));
        float safeVol = Math.max(0.05f, Math.min(1.0f, volume));
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            int newId = soundPool.load(appContext, rawResId, 1);
            resToSoundId.put(rawResId, newId);
            resToDurationMs.put(rawResId, readWavDurationMs(rawResId));
            pendingPlayMode.put(newId, 0);
        } else if (loadedSoundIds.contains(soundId)) {
            soundPool.play(soundId, safeVol, safeVol, 1, 0, safeRate);
        } else {
            pendingPlayMode.put(soundId, 0);
        }
    }

    /**
     * Відтворює звук: тактильні кліки йдуть у фоновий ефект, а всі голосові/ігрові звуки —
     * в єдиний голосовий потік із автоматичним скасуванням попередньої незавершеної репліки.
     */
    public void playSound(int rawResId) {
        if (rawResId == 0) return;
        if (isTactileClickEffect(rawResId)) {
            playEffect(rawResId);
        } else {
            cancelSequence();
            playVoiceInternal(rawResId);
        }
    }

    /**
     * Відтворює звук із невеликою паузою перед початком (наприклад, при переході на новий етап).
     */
    public void playVoiceAfterPause(int rawResId, long pauseBeforeMs) {
        if (rawResId == 0) return;
        playSequence(
                Arrays.asList(pauseStep(pauseBeforeMs, null), step(rawResId, 0L)),
                null
        );
    }

    private void playVoiceInternal(int rawResId) {
        if (muted || rawResId == 0) return;
        ensureAudioFocus();
        stopActiveVoice();
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            int newId = soundPool.load(appContext, rawResId, 1);
            resToSoundId.put(rawResId, newId);
            resToDurationMs.put(rawResId, readWavDurationMs(rawResId));
            pendingPlayMode.put(newId, 1);
        } else if (loadedSoundIds.contains(soundId)) {
            activeVoiceStreamId = soundPool.play(soundId, 1.0f, 1.0f, 2, 0, 1.0f);
        } else {
            pendingPlayMode.put(soundId, 1);
        }
    }

    private void stopActiveVoice() {
        pendingPlayMode.entrySet().removeIf(e -> e.getValue() == 1);
        if (activeVoiceStreamId != 0) {
            soundPool.stop(activeVoiceStreamId);
            activeVoiceStreamId = 0;
        }
    }

    /**
     * Скасовує будь-яку заплановану аудіо-послідовність, зупиняє поточний голос
     * та ідемпотентно сповіщає активний {@code onCancel}-колбек.
     */
    public void cancelSequence() {
        sequenceToken++;
        sequenceHandler.removeCallbacksAndMessages(null);
        stopActiveVoice();
        sequenceCancelTracker.cancelAndNotify();
    }

    /**
     * Послідовно програє кроки один за одним: кожен наступний крок чекає фактичного завершення
     * попереднього WAV-файлу + вказану паузу тиші (pauseAfterMs).
     */
    public void playSequence(AudioStep... steps) {
        if (steps == null || steps.length == 0) return;
        playSequence(Arrays.asList(steps), null, null);
    }

    public void playSequence(List<AudioStep> steps, Runnable onComplete) {
        playSequence(steps, onComplete, null);
    }

    public void playSequence(List<AudioStep> steps, Runnable onComplete, Runnable onCancel) {
        cancelSequence();
        if (steps == null || steps.isEmpty()) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        // Захист від реентрантності, якщо попередній onCancel встиг поставити інший крок у чергу
        sequenceToken++;
        sequenceHandler.removeCallbacksAndMessages(null);
        stopActiveVoice();
        final int token = sequenceToken;
        sequenceCancelTracker.arm(onCancel);
        runSequenceStep(steps, 0, token, onComplete);
    }

    private void runSequenceStep(
            List<AudioStep> steps, int index, int token, Runnable onComplete
    ) {
        if (token != sequenceToken) return;
        if (index >= steps.size()) {
            activeVoiceStreamId = 0;
            sequenceCancelTracker.disarm();
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        AudioStep current = steps.get(index);
        if (current.onStepStart != null) {
            current.onStepStart.run();
        }
        if (token != sequenceToken) return;

        long clipDurationMs = 0L;
        if (current.rawResId != 0) {
            playVoiceInternal(current.rawResId);
            long rawMs = getDurationMs(current.rawResId);
            clipDurationMs = muted ? Math.min(320L, rawMs) : rawMs;
        }

        long totalWaitMs = clipDurationMs + current.pauseAfterMs;
        if (totalWaitMs <= 0L) {
            runSequenceStep(steps, index + 1, token, onComplete);
        } else {
            sequenceHandler.postDelayed(
                    () -> runSequenceStep(steps, index + 1, token, onComplete),
                    totalWaitMs
            );
        }
    }

    /**
     * Повертає випадковий ресурс живої похвали без повторення попередньої фрази.
     */
    public int pickRandomPraiseResId() {
        int nextIdx = random.nextInt(PRAISE_SOUNDS.length);
        if (nextIdx == lastPraiseIndex) {
            nextIdx = (nextIdx + 1) % PRAISE_SOUNDS.length;
        }
        lastPraiseIndex = nextIdx;
        return PRAISE_SOUNDS[nextIdx];
    }

    /**
     * Відтворює випадкову живу фразу похвали, не повторюючи попередню.
     */
    public void playRandomPraise() {
        playSound(pickRandomPraiseResId());
    }

    public void playLoop(int rawResId) {
        if (muted || rawResId == 0) return;
        ensureAudioFocus();
        cancelSequence();
        stopLoop();
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            int newId = soundPool.load(appContext, rawResId, 1);
            resToSoundId.put(rawResId, newId);
            resToDurationMs.put(rawResId, readWavDurationMs(rawResId));
            pendingPlayMode.put(newId, 2);
        } else if (loadedSoundIds.contains(soundId)) {
            activeLoopStreamId = soundPool.play(soundId, 0.88f, 0.88f, 2, -1, 1.0f);
        } else {
            pendingPlayMode.put(soundId, 2);
        }
    }

    public void stopLoop() {
        pendingPlayMode.entrySet().removeIf(e -> e.getValue() == 2);
        if (activeLoopStreamId != 0) {
            soundPool.stop(activeLoopStreamId);
            activeLoopStreamId = 0;
        }
    }

    public void stopAll() {
        cancelSequence();
        stopLoop();
        abandonAudioFocus();
    }
}
