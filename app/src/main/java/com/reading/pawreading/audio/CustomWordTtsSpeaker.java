package com.reading.pawreading.audio;

import android.content.Context;
import android.os.Handler;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;

import androidx.annotation.VisibleForTesting;

import com.reading.pawreading.data.ChildNameAudioCatalog;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.LevelRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Офлайн-озвучка довільного імені дитини на Android (Рівень 2 — audio/, без RECORD_AUDIO):
 * 1. Режим 'auto' (Пріоритет 1): локальний системний TextToSpeech із uk-UA (лише офлайн-голос),
 *    зі start-watchdog (~450 мс) та completion-watchdog.
 * 2. Пріоритет 2 або режим 'syllables': плавне складове прочитання через
 *    {@link LevelRepository#computeWordReadingChunks(String)} студійними .wav голосом Тосі (Achird).
 * 3. Повністю поважає глобальний mute і гарантовано викликає onComplete за будь-яких умов.
 */
public class CustomWordTtsSpeaker {

    public static final long DEFAULT_START_WATCHDOG_MS = 450L;
    private static final Locale UK_LOCALE = Locale.forLanguageTag("uk-UA");

    public interface SpeechHost {
        boolean isMuted();
        void playSyllableSteps(List<SoundManager.AudioStep> steps, Runnable onComplete, Runnable onCancel);
    }

    public interface TtsEngine {
        interface Callback {
            void onStart(String utteranceId);
            void onDone(String utteranceId);
            void onError(String utteranceId);
        }

        void setCallback(Callback callback);
        int speak(String text, String utteranceId);
        void stop();
        void shutdown();
        boolean isLocalUkrainianAvailable();
    }

    public interface TtsEngineFactory {
        TtsEngine create(Context context, Runnable onReady);
    }

    private final Context appContext;
    private final Handler mainHandler;
    private final SpeechHost host;
    private final TtsEngineFactory engineFactory;
    private final long startWatchdogMs;
    private final Set<Runnable> availabilityListeners = new CopyOnWriteArraySet<>();

    private TtsEngine ttsEngine;
    private boolean initStarted = false;
    private boolean ukrainianAvailable = false;
    private int activeToken = 0;
    private boolean ttsActive = false;
    private String activeUtteranceId = null;
    private Runnable activeStartWatchdog = null;
    private Runnable activeEndWatchdog = null;
    private Runnable activeOnComplete = null;
    private Runnable activeOnCancel = null;
    private String activeNormalizedWord = null;
    private boolean activeStarted = false;

    public CustomWordTtsSpeaker(Context appContext, Handler mainHandler, SpeechHost host) {
        this(appContext, mainHandler, host, AndroidTtsEngine::new, DEFAULT_START_WATCHDOG_MS);
    }

    @VisibleForTesting
    public CustomWordTtsSpeaker(
            Context appContext,
            Handler mainHandler,
            SpeechHost host,
            TtsEngineFactory engineFactory,
            long startWatchdogMs
    ) {
        this.appContext = appContext;
        this.mainHandler = mainHandler;
        this.host = host;
        this.engineFactory = engineFactory;
        this.startWatchdogMs = Math.max(20L, startWatchdogMs);
    }

    public static String formatWordForNaturalTts(String word) {
        if (word == null) return "";
        String trimmed = word.trim();
        if (trimmed.isEmpty()) return "";
        if (trimmed.length() == 1) return trimmed.toUpperCase(UK_LOCALE);
        return trimmed.substring(0, 1).toUpperCase(UK_LOCALE)
                + trimmed.substring(1).toLowerCase(UK_LOCALE);
    }

    public static long computeEndWatchdogMs(String word) {
        int len = word == null ? 0 : word.trim().length();
        return Math.max(2400L, len * 480L);
    }

    public void warmUp() {
        ensureEngineInitialized();
    }

    public void addAvailabilityListener(Runnable listener) {
        if (listener != null) {
            availabilityListeners.add(listener);
            ensureEngineInitialized();
        }
    }

    public void removeAvailabilityListener(Runnable listener) {
        if (listener != null) {
            availabilityListeners.remove(listener);
        }
    }

    private void ensureEngineInitialized() {
        if (initStarted) return;
        initStarted = true;
        try {
            ttsEngine = engineFactory.create(appContext, () -> mainHandler.post(this::handleEngineReady));
            if (ttsEngine != null) {
                ttsEngine.setCallback(new TtsEngine.Callback() {
                    @Override
                    public void onStart(String utteranceId) {
                        mainHandler.post(() -> handleUtteranceStart(utteranceId));
                    }

                    @Override
                    public void onDone(String utteranceId) {
                        mainHandler.post(() -> handleUtteranceDone(utteranceId));
                    }

                    @Override
                    public void onError(String utteranceId) {
                        mainHandler.post(() -> handleUtteranceError(utteranceId));
                    }
                });
            }
        } catch (Throwable ignored) {
            ttsEngine = null;
            ukrainianAvailable = false;
        }
    }

    private void handleEngineReady() {
        boolean available = ttsEngine != null && ttsEngine.isLocalUkrainianAvailable();
        ukrainianAvailable = available;
        for (Runnable listener : availabilityListeners) {
            listener.run();
        }
    }

    public boolean isLocalUkrainianTtsAvailable() {
        ensureEngineInitialized();
        return ukrainianAvailable && ttsEngine != null;
    }

    public boolean willUseLocalTts(String speechMode) {
        String mode = ChildProfileStore.normalizeSpeechMode(speechMode);
        return ChildProfileStore.SPEECH_MODE_AUTO.equals(mode) && isLocalUkrainianTtsAvailable();
    }

    public static List<SoundManager.AudioStep> buildSyllableFallbackSteps(String word) {
        String normalized = ChildProfileStore.normalizeName(word);
        List<LevelRepository.ReadingChunk> chunks = LevelRepository.computeWordReadingChunks(normalized);
        List<SoundManager.AudioStep> steps = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            long pause = (i == chunks.size() - 1) ? 120L : 85L;
            steps.add(SoundManager.step(chunks.get(i).audioResId, pause));
        }
        return steps;
    }

    public void speak(String word, String speechMode, Runnable onComplete, Runnable onCancel) {
        stop();
        String normalized = ChildProfileStore.normalizeName(word);
        if (normalized.isEmpty() || host.isMuted()) {
            if (onComplete != null) onComplete.run();
            return;
        }

        String mode = ChildProfileStore.normalizeSpeechMode(speechMode);
        if (ChildProfileStore.SPEECH_MODE_AUTO.equals(mode)) {
            int studioResId = ChildNameAudioCatalog.findStudioAudioResId(normalized);
            if (studioResId != 0) {
                host.playSyllableSteps(
                        Collections.singletonList(SoundManager.step(studioResId, 120L)),
                        onComplete,
                        onCancel
                );
                return;
            }
        }

        ensureEngineInitialized();
        if (!ChildProfileStore.SPEECH_MODE_AUTO.equals(mode) || !ukrainianAvailable || ttsEngine == null) {
            speakViaSyllables(normalized, onComplete, onCancel);
            return;
        }

        final int token = ++activeToken;
        final String uttId = "paw_child_" + token;
        ttsActive = true;
        activeStarted = false;
        activeUtteranceId = uttId;
        activeNormalizedWord = normalized;
        activeOnComplete = onComplete;
        activeOnCancel = onCancel;

        activeStartWatchdog = () -> {
            if (token == activeToken && ttsActive && !activeStarted) {
                fallbackToSyllablesFromTts();
            }
        };
        mainHandler.postDelayed(activeStartWatchdog, startWatchdogMs);

        try {
            int result = ttsEngine.speak(formatWordForNaturalTts(normalized), uttId);
            if (result != TextToSpeech.SUCCESS) {
                fallbackToSyllablesFromTts();
            }
        } catch (Throwable ignored) {
            fallbackToSyllablesFromTts();
        }
    }

    private void handleUtteranceStart(String utteranceId) {
        if (!ttsActive || utteranceId == null || !utteranceId.equals(activeUtteranceId)) return;
        activeStarted = true;
        clearStartWatchdog();
        final int token = activeToken;
        activeEndWatchdog = () -> {
            if (token == activeToken && ttsActive) {
                safeStopEngine();
                finishTtsSuccess();
            }
        };
        mainHandler.postDelayed(activeEndWatchdog, computeEndWatchdogMs(activeNormalizedWord));
    }

    private void handleUtteranceDone(String utteranceId) {
        if (!ttsActive || utteranceId == null || !utteranceId.equals(activeUtteranceId)) return;
        finishTtsSuccess();
    }

    private void handleUtteranceError(String utteranceId) {
        if (!ttsActive || utteranceId == null || !utteranceId.equals(activeUtteranceId)) return;
        if (!activeStarted) {
            fallbackToSyllablesFromTts();
        } else {
            finishTtsSuccess();
        }
    }

    private void finishTtsSuccess() {
        clearWatchdogs();
        ttsActive = false;
        activeUtteranceId = null;
        activeNormalizedWord = null;
        activeOnCancel = null;
        Runnable done = activeOnComplete;
        activeOnComplete = null;
        if (done != null) done.run();
    }

    private void fallbackToSyllablesFromTts() {
        clearWatchdogs();
        safeStopEngine();
        ttsActive = false;
        String word = activeNormalizedWord;
        Runnable done = activeOnComplete;
        Runnable cancel = activeOnCancel;
        activeUtteranceId = null;
        activeNormalizedWord = null;
        activeOnComplete = null;
        activeOnCancel = null;
        speakViaSyllables(word, done, cancel);
    }

    private void speakViaSyllables(String normalizedWord, Runnable onComplete, Runnable onCancel) {
        List<SoundManager.AudioStep> steps = buildSyllableFallbackSteps(normalizedWord);
        if (steps.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return;
        }
        host.playSyllableSteps(steps, onComplete, onCancel);
    }

    public void stop() {
        activeToken++;
        clearWatchdogs();
        boolean wasActive = ttsActive;
        ttsActive = false;
        activeStarted = false;
        activeUtteranceId = null;
        activeNormalizedWord = null;
        activeOnComplete = null;
        Runnable cancel = activeOnCancel;
        activeOnCancel = null;
        if (wasActive) {
            safeStopEngine();
            if (cancel != null) cancel.run();
        }
    }

    public void shutdown() {
        stop();
        availabilityListeners.clear();
        ukrainianAvailable = false;
        initStarted = false;
        if (ttsEngine != null) {
            try {
                ttsEngine.shutdown();
            } catch (Throwable ignored) {
                // Ігноруємо при завершенні
            }
            ttsEngine = null;
        }
    }

    private void clearStartWatchdog() {
        if (activeStartWatchdog != null) {
            mainHandler.removeCallbacks(activeStartWatchdog);
            activeStartWatchdog = null;
        }
    }

    private void clearWatchdogs() {
        clearStartWatchdog();
        if (activeEndWatchdog != null) {
            mainHandler.removeCallbacks(activeEndWatchdog);
            activeEndWatchdog = null;
        }
    }

    private void safeStopEngine() {
        if (ttsEngine != null) {
            try {
                ttsEngine.stop();
            } catch (Throwable ignored) {
                // Ігноруємо
            }
        }
    }

    private static final class AndroidTtsEngine implements TtsEngine {
        private TextToSpeech tts;
        private boolean ready = false;
        private boolean localUkAvailable = false;
        private Callback callback;

        AndroidTtsEngine(Context context, Runnable onReady) {
            this.tts = new TextToSpeech(context, status -> {
                if (status == TextToSpeech.SUCCESS && this.tts != null) {
                    this.localUkAvailable = configureLocalUkrainian(this.tts);
                    this.ready = true;
                } else {
                    this.localUkAvailable = false;
                    this.ready = false;
                }
                if (onReady != null) onReady.run();
            });
            this.tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                    if (callback != null) callback.onStart(utteranceId);
                }

                @Override
                public void onDone(String utteranceId) {
                    if (callback != null) callback.onDone(utteranceId);
                }

                @Override
                @Deprecated
                public void onError(String utteranceId) {
                    if (callback != null) callback.onError(utteranceId);
                }

                @Override
                public void onError(String utteranceId, int errorCode) {
                    if (callback != null) callback.onError(utteranceId);
                }
            });
        }

        private static boolean configureLocalUkrainian(TextToSpeech engine) {
            try {
                int avail = engine.isLanguageAvailable(UK_LOCALE);
                if (avail < TextToSpeech.LANG_AVAILABLE) {
                    return false;
                }
                int setRes = engine.setLanguage(UK_LOCALE);
                if (setRes < TextToSpeech.LANG_AVAILABLE) {
                    return false;
                }
                Voice selected = engine.getVoice();
                if (selected != null && selected.isNetworkConnectionRequired()) {
                    Voice offlineUk = findOfflineUkrainianVoice(engine);
                    if (offlineUk == null) {
                        return false;
                    }
                    engine.setVoice(offlineUk);
                }
                engine.setSpeechRate(0.88f);
                engine.setPitch(1.05f);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private static Voice findOfflineUkrainianVoice(TextToSpeech engine) {
            Set<Voice> voices = engine.getVoices();
            if (voices == null) return null;
            for (Voice v : voices) {
                if (v == null || v.isNetworkConnectionRequired()) continue;
                Locale loc = v.getLocale();
                if (loc != null && "uk".equalsIgnoreCase(loc.getLanguage())) {
                    return v;
                }
            }
            return null;
        }

        @Override
        public void setCallback(Callback callback) {
            this.callback = callback;
        }

        @Override
        public int speak(String text, String utteranceId) {
            if (!ready || !localUkAvailable) return TextToSpeech.ERROR;
            return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
        }

        @Override
        public void stop() {
            tts.stop();
        }

        @Override
        public void shutdown() {
            tts.stop();
            tts.shutdown();
        }

        @Override
        public boolean isLocalUkrainianAvailable() {
            return ready && localUkAvailable;
        }
    }
}
