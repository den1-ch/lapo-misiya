package com.reading.pawreading.audio;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.VisibleForTesting;

import com.reading.pawreading.R;
import com.reading.pawreading.ports.FeedbackPorts;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Керує всіма звуками гри через SoundPool та вбудований AudioSequencer:
 * - Визначає тривалість WAV-файлів асинхронно у фоновому {@link WavDurationCache}
 * - Гарантує єдиний голосовий потік (фрази ніколи не накладаються одна на одну)
 * - Коректно звільняє AudioFocus, синхронізує OnLoadComplete на Main Thread і чекає довантаження кліпів
 */
public class SoundManager {

    private static final int[] PRAISE_SOUNDS = {
            R.raw.snd_praise, R.raw.snd_praise_2, R.raw.snd_praise_3, R.raw.snd_praise_4, R.raw.snd_praise_5
    };

    private static final String PREFS_NAME = "paw_reading_audio";
    private static final String KEY_MUTED = "sound_muted";
    static final long LOAD_FALLBACK_TIMEOUT_MS = 1500L;

    /** Окремий крок аудіо-послідовності з паузою після завершення звуку та синхронною UI-дією. */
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

    private static SoundManager instance;

    private final Context appContext;
    private final SharedPreferences audioPrefs;
    private final AudioFocusController focusController;
    private final SoundPool soundPool;
    private final Handler sequenceHandler = new Handler(Looper.getMainLooper());
    private final WavDurationCache wavDurationCache;
    private final CustomWordTtsSpeaker customWordSpeaker;

    private final Map<Integer, Integer> resToSoundId = new HashMap<>();
    private final Map<Integer, Integer> soundIdToRes = new HashMap<>();
    private final Set<Integer> loadedSoundIds = new HashSet<>();
    private final Map<Integer, Integer> pendingPlayMode = new HashMap<>(); // 0=effect, 1=voice, 2=loop
    private final Random random = new Random();
    private final FeedbackPorts.SequenceCancelTracker sequenceCancelTracker =
            new FeedbackPorts.SequenceCancelTracker();

    private int activeEffectStreamId = 0;
    private int activeLoopStreamId = 0;
    private int activeVoiceStreamId = 0;
    private int sequenceToken = 0;
    private boolean sequenceActive = false;
    private int pendingSeqSoundId = 0;
    private int pendingSeqToken = -1;
    private long pendingSeqWaitAfterPlayMs = 0L;
    private Runnable pendingSeqAdvanceAction = null;
    private Runnable pendingSeqFallback = null;
    private int lastPraiseIndex = -1;
    private boolean muted;
    private boolean soundPoolPaused = false;
    private Runnable onAudioFocusGainListener;
    private BgmBridgeListener bgmBridgeListener;

    private SoundManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.audioPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.muted = audioPrefs.getBoolean(KEY_MUTED, false);
        this.wavDurationCache = new WavDurationCache(appContext);
        this.customWordSpeaker = new CustomWordTtsSpeaker(appContext, sequenceHandler, new CustomWordTtsSpeaker.SpeechHost() {
            @Override public boolean isMuted() { return muted; }
            @Override public void playSyllableSteps(List<AudioStep> steps, Runnable onComplete, Runnable onCancel) {
                playSequence(steps, onComplete, onCancel);
            }
        });

        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        this.focusController = new AudioFocusController(
                appContext, attributes, sequenceHandler, this::stopAll, this::handleAudioFocusRegained);
        this.soundPool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attributes)
                .build();

        this.soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            Runnable task = () -> handleSoundLoaded(pool, sampleId, status);
            if (Looper.myLooper() == Looper.getMainLooper()) {
                task.run();
            } else {
                sequenceHandler.post(task);
            }
        });

        preload(
                R.raw.snd_pop, R.raw.snd_snap, R.raw.snd_flip, R.raw.snd_wrong, R.raw.snd_success,
                R.raw.prompt_memory,
                R.raw.snd_praise, R.raw.snd_praise_2, R.raw.snd_praise_3, R.raw.snd_praise_4, R.raw.snd_praise_5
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
            instance.customWordSpeaker.shutdown();
            instance.wavDurationCache.shutdown();
            instance.soundPool.release();
            instance = null;
        }
    }

    @VisibleForTesting SoundPool getSoundPoolForTesting() { return soundPool; }
    @VisibleForTesting WavDurationCache getWavDurationCacheForTesting() { return wavDurationCache; }
    public boolean isMuted() { return muted; }
    public boolean isTransientAudioFocusLost() { return focusController.isTransientFocusLoss(); }
    public void clearTransientAudioFocusLoss() { focusController.clearTransientFocusLoss(); }
    public void setOnAudioFocusGainListener(Runnable listener) { this.onAudioFocusGainListener = listener; }
    public void setBgmBridgeListener(BgmBridgeListener listener) { this.bgmBridgeListener = listener; }
    private void notifyBgmVoice(boolean active) { if (bgmBridgeListener != null) bgmBridgeListener.onVoiceActiveChanged(active); }
    private void handleAudioFocusRegained() { if (onAudioFocusGainListener != null) onAudioFocusGainListener.run(); }
    public void setMuted(boolean muted) { this.muted = muted; audioPrefs.edit().putBoolean(KEY_MUTED, muted).apply(); if (muted) stopAll(); if (bgmBridgeListener != null) bgmBridgeListener.onMuteChanged(muted); }
    private void ensureAudioFocus() { focusController.requestIfNeeded(muted); }
    private void abandonAudioFocus() { focusController.abandonIfHeld(); }

    private void releaseAudioFocusIfIdle() {
        if (!sequenceActive
                && activeLoopStreamId == 0
                && activeVoiceStreamId == 0
                && !pendingPlayMode.containsValue(1)
                && !pendingPlayMode.containsValue(2)) {
            abandonAudioFocus();
        }
    }

    private void ensureSoundPoolResumed() {
        if (soundPoolPaused) {
            soundPool.autoResume();
            soundPoolPaused = false;
        }
    }

    private int loadAndRegisterSound(int rawResId) {
        int soundId = soundPool.load(appContext, rawResId, 1);
        resToSoundId.put(rawResId, soundId);
        soundIdToRes.put(soundId, rawResId);
        wavDurationCache.preloadAsync(rawResId);
        return soundId;
    }

    private void handleSoundLoaded(SoundPool pool, int sampleId, int status) {
        if (status != 0) {
            Integer failedResId = soundIdToRes.remove(sampleId);
            if (failedResId != null) resToSoundId.remove(failedResId);
            Integer failedMode = pendingPlayMode.remove(sampleId);
            if (pendingSeqSoundId == sampleId && pendingSeqToken == sequenceToken && pendingSeqAdvanceAction != null) {
                Runnable next = pendingSeqAdvanceAction;
                clearPendingSeqWait();
                sequenceHandler.post(next);
            } else if (Integer.valueOf(1).equals(failedMode)) {
                releaseAudioFocusIfIdle();
            }
            return;
        }

        loadedSoundIds.add(sampleId);
        Integer mode = pendingPlayMode.remove(sampleId);
        if (mode == null || muted) return;

        ensureSoundPoolResumed();
        if (mode == 2) {
            stopLoopInternal();
            ensureAudioFocus();
            activeLoopStreamId = pool.play(sampleId, 0.88f, 0.88f, 2, -1, 1.0f);
        } else if (mode == 1) {
            ensureAudioFocus();
            stopActiveVoice();
            notifyBgmVoice(true);
            activeVoiceStreamId = pool.play(sampleId, 1.0f, 1.0f, 2, 0, 1.0f);
            if (pendingSeqSoundId == sampleId && pendingSeqToken == sequenceToken && pendingSeqAdvanceAction != null) {
                Runnable next = pendingSeqAdvanceAction;
                long waitMs = pendingSeqWaitAfterPlayMs;
                clearPendingSeqWait();
                scheduleStepAdvance(next, waitMs);
            } else {
                Integer resId = soundIdToRes.get(sampleId);
                if (resId != null) scheduleSingleVoiceFocusRelease(sequenceToken, getDurationMs(resId));
            }
        } else {
            activeEffectStreamId = pool.play(sampleId, 0.85f, 0.85f, 1, 0, 1.0f);
        }
    }

    public void preload(int... rawResIds) {
        for (int resId : rawResIds) {
            if (resId != 0 && !resToSoundId.containsKey(resId)) {
                loadAndRegisterSound(resId);
            }
        }
    }

    public long getDurationMs(int rawResId) {
        return wavDurationCache.getDurationMs(rawResId);
    }

    private boolean isTactileClickEffect(int rawResId) {
        return rawResId == R.raw.snd_pop || rawResId == R.raw.snd_snap || rawResId == R.raw.snd_flip;
    }

    public void playEffect(int rawResId) {
        playEffectPitched(rawResId, 1.0f, 0.85f);
    }

    public void playEffectPitched(int rawResId, float rate, float volume) {
        if (muted || rawResId == 0) return;
        float safeRate = Math.max(0.5f, Math.min(2.0f, rate));
        float safeVol = Math.max(0.05f, Math.min(1.0f, volume));
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            pendingPlayMode.put(loadAndRegisterSound(rawResId), 0);
        } else if (loadedSoundIds.contains(soundId)) {
            ensureSoundPoolResumed();
            activeEffectStreamId = soundPool.play(soundId, safeVol, safeVol, 1, 0, safeRate);
        } else {
            pendingPlayMode.put(soundId, 0);
        }
    }

    public void playSound(int rawResId) {
        if (rawResId == 0) return;
        if (isTactileClickEffect(rawResId)) {
            playEffect(rawResId);
        } else {
            cancelSequence();
            if (playVoiceInternal(rawResId) > 0) {
                scheduleSingleVoiceFocusRelease(sequenceToken, getDurationMs(rawResId));
            }
        }
    }

    public void playVoiceAfterPause(int rawResId, long pauseBeforeMs) {
        if (rawResId == 0) return;
        playSequence(Arrays.asList(pauseStep(pauseBeforeMs, null), step(rawResId, 0L)), null);
    }

    /** @return >0 якщо кліп уже грає, <0 (-soundId) якщо чекає довантаження, 0 при muted/0. */
    private int playVoiceInternal(int rawResId) {
        if (muted || rawResId == 0) return 0;
        ensureAudioFocus();
        stopActiveVoice();
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            int newId = loadAndRegisterSound(rawResId);
            pendingPlayMode.put(newId, 1);
            return -newId;
        }
        if (loadedSoundIds.contains(soundId)) {
            ensureSoundPoolResumed();
            notifyBgmVoice(true);
            activeVoiceStreamId = soundPool.play(soundId, 1.0f, 1.0f, 2, 0, 1.0f);
            return soundId;
        }
        pendingPlayMode.put(soundId, 1);
        return -soundId;
    }

    private void scheduleSingleVoiceFocusRelease(int token, long durationMs) {
        sequenceHandler.postDelayed(() -> {
            if (token == sequenceToken) {
                activeVoiceStreamId = 0;
                notifyBgmVoice(false);
                releaseAudioFocusIfIdle();
            }
        }, Math.max(0L, durationMs));
    }

    private void stopActiveVoice() {
        pendingPlayMode.entrySet().removeIf(e -> e.getValue() == 1);
        if (activeVoiceStreamId != 0) {
            soundPool.stop(activeVoiceStreamId);
            activeVoiceStreamId = 0;
        }
    }

    private void clearPendingSeqWait() {
        if (pendingSeqFallback != null) {
            sequenceHandler.removeCallbacks(pendingSeqFallback);
            pendingSeqFallback = null;
        }
        pendingSeqSoundId = 0;
        pendingSeqToken = -1;
        pendingSeqWaitAfterPlayMs = 0L;
        pendingSeqAdvanceAction = null;
    }

    private void scheduleStepAdvance(Runnable nextAction, long totalWaitMs) {
        if (totalWaitMs <= 0L) {
            nextAction.run();
        } else {
            sequenceHandler.postDelayed(nextAction, totalWaitMs);
        }
    }

    public void cancelSequence() {
        sequenceToken++;
        sequenceActive = false;
        clearPendingSeqWait();
        sequenceHandler.removeCallbacksAndMessages(null);
        stopActiveVoice();
        customWordSpeaker.stop();
        notifyBgmVoice(false);
        sequenceCancelTracker.cancelAndNotify();
    }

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
            if (onComplete != null) onComplete.run();
            return;
        }
        // Захист від реентрантності, якщо попередній onCancel встиг поставити інший крок у чергу
        sequenceToken++;
        clearPendingSeqWait();
        sequenceHandler.removeCallbacksAndMessages(null);
        stopActiveVoice();
        sequenceActive = true;
        final int token = sequenceToken;
        sequenceCancelTracker.arm(onCancel);
        runSequenceStep(steps, 0, token, onComplete);
    }

    private void runSequenceStep(List<AudioStep> steps, int index, int token, Runnable onComplete) {
        if (token != sequenceToken) return;
        if (index >= steps.size()) {
            sequenceActive = false;
            activeVoiceStreamId = 0;
            notifyBgmVoice(false);
            sequenceCancelTracker.disarm();
            if (onComplete != null) onComplete.run();
            releaseAudioFocusIfIdle();
            return;
        }

        AudioStep current = steps.get(index);
        if (current.onStepStart != null) current.onStepStart.run();
        if (token != sequenceToken) return;

        Runnable nextAction = () -> runSequenceStep(steps, index + 1, token, onComplete);
        if (current.rawResId != 0) {
            int playResult = playVoiceInternal(current.rawResId);
            long rawMs = getDurationMs(current.rawResId);
            if (playResult < 0) {
                pendingSeqSoundId = -playResult;
                pendingSeqToken = token;
                pendingSeqWaitAfterPlayMs = rawMs + current.pauseAfterMs;
                pendingSeqAdvanceAction = nextAction;
                pendingSeqFallback = () -> {
                    if (token == sequenceToken && pendingSeqToken == token) {
                        clearPendingSeqWait();
                        nextAction.run();
                    }
                };
                sequenceHandler.postDelayed(pendingSeqFallback, LOAD_FALLBACK_TIMEOUT_MS);
                return;
            }
            long clipDurationMs = muted ? Math.min(320L, rawMs) : rawMs;
            scheduleStepAdvance(nextAction, clipDurationMs + current.pauseAfterMs);
        } else {
            scheduleStepAdvance(nextAction, current.pauseAfterMs);
        }
    }

    public int pickRandomPraiseResId() {
        int nextIdx = random.nextInt(PRAISE_SOUNDS.length);
        if (nextIdx == lastPraiseIndex) nextIdx = (nextIdx + 1) % PRAISE_SOUNDS.length;
        lastPraiseIndex = nextIdx;
        return PRAISE_SOUNDS[nextIdx];
    }

    public void playRandomPraise() {
        playSound(pickRandomPraiseResId());
    }

    public void playLoop(int rawResId) {
        if (muted || rawResId == 0) return;
        cancelSequence();
        stopLoopInternal();
        ensureAudioFocus();
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            pendingPlayMode.put(loadAndRegisterSound(rawResId), 2);
        } else if (loadedSoundIds.contains(soundId)) {
            ensureSoundPoolResumed();
            activeLoopStreamId = soundPool.play(soundId, 0.88f, 0.88f, 2, -1, 1.0f);
        } else {
            pendingPlayMode.put(soundId, 2);
        }
    }

    private void stopLoopInternal() {
        pendingPlayMode.entrySet().removeIf(e -> e.getValue() == 2);
        if (activeLoopStreamId != 0) {
            soundPool.stop(activeLoopStreamId);
            activeLoopStreamId = 0;
        }
    }

    public boolean isLocalUkrainianTtsAvailable() { return customWordSpeaker.isLocalUkrainianTtsAvailable(); }
    public boolean willUseLocalTtsForCustomWord(String speechMode) { return customWordSpeaker.willUseLocalTts(speechMode); }
    public void addTtsAvailabilityListener(Runnable listener) { customWordSpeaker.addAvailabilityListener(listener); }
    public void removeTtsAvailabilityListener(Runnable listener) { customWordSpeaker.removeAvailabilityListener(listener); }
    public void speakCustomWord(String word, String speechMode, Runnable onComplete) { speakCustomWord(word, speechMode, onComplete, null); }
    public void speakCustomWord(String word, String speechMode, Runnable onComplete, Runnable onCancel) {
        cancelSequence();
        customWordSpeaker.speak(word, speechMode, onComplete, onCancel);
    }
    public void shutdownTts() { customWordSpeaker.shutdown(); }

    public void stopLoop() {
        stopLoopInternal();
        releaseAudioFocusIfIdle();
    }

    public void stopAll() {
        cancelSequence();
        stopLoopInternal();
        if (activeEffectStreamId != 0) {
            soundPool.stop(activeEffectStreamId);
            activeEffectStreamId = 0;
        }
        pendingPlayMode.clear();
        soundPool.autoPause();
        soundPoolPaused = true;
        if (bgmBridgeListener != null) bgmBridgeListener.onExternalStopAll();
        abandonAudioFocus();
    }
}
