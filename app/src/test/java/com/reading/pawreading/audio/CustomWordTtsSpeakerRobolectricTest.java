package com.reading.pawreading.audio;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.data.ChildNameAudioCatalog;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.model.WordTask;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric-тести Рівня 2 для {@link CustomWordTtsSpeaker} та {@link WordTaskAudioDirector}:
 * - Локальний uk-UA TTS у Title Case, відсутність uk-UA → склади Achird
 * - Start-watchdog (~450 мс) і end-watchdog, onError, режим 'syllables', глобальний mute, stop/shutdown
 * - Відсутність подвійного складового прочитання під час фінального святкування
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CustomWordTtsSpeakerRobolectricTest {

    private static final class FakeTtsEngine implements CustomWordTtsSpeaker.TtsEngine {
        boolean available;
        int speakReturnCode = TextToSpeech.SUCCESS;
        Callback callback;
        final List<String> spokenTexts = new ArrayList<>();
        final List<String> spokenIds = new ArrayList<>();
        int stopCount = 0;
        int shutdownCount = 0;

        FakeTtsEngine(boolean available) {
            this.available = available;
        }

        @Override
        public void setCallback(Callback callback) {
            this.callback = callback;
        }

        @Override
        public int speak(String text, String utteranceId) {
            spokenTexts.add(text);
            spokenIds.add(utteranceId);
            return speakReturnCode;
        }

        @Override
        public void stop() {
            stopCount++;
        }

        @Override
        public void shutdown() {
            shutdownCount++;
        }

        @Override
        public boolean isLocalUkrainianAvailable() {
            return available;
        }
    }

    private Context appContext;
    private Handler mainHandler;
    private ShadowLooper mainLooper;

    @Before
    public void setUp() {
        SoundManager.resetInstanceForTesting();
        appContext = ApplicationProvider.getApplicationContext();
        mainHandler = new Handler(Looper.getMainLooper());
        mainLooper = shadowOf(Looper.getMainLooper());
    }

    @After
    public void tearDown() {
        SoundManager.resetInstanceForTesting();
    }

    @Test
    public void formatsNaturalTitleCaseAndUsesLocalUkrainianTtsWhenAvailable() {
        assertEquals("Марічка", CustomWordTtsSpeaker.formatWordForNaturalTts("МАРІЧКА"));
        assertEquals("Соня", CustomWordTtsSpeaker.formatWordForNaturalTts("  соня "));
        assertEquals("", CustomWordTtsSpeaker.formatWordForNaturalTts(""));

        FakeTtsEngine fake = new FakeTtsEngine(true);
        List<List<SoundManager.AudioStep>> syllableCalls = new ArrayList<>();
        CustomWordTtsSpeaker speaker = new CustomWordTtsSpeaker(
                appContext,
                mainHandler,
                new CustomWordTtsSpeaker.SpeechHost() {
                    @Override public boolean isMuted() { return false; }
                    @Override public void playSyllableSteps(List<SoundManager.AudioStep> steps, Runnable onComplete, Runnable onCancel) {
                        syllableCalls.add(steps);
                        if (onComplete != null) onComplete.run();
                    }
                },
                (ctx, onReady) -> {
                    onReady.run();
                    return fake;
                },
                450L
        );

        AtomicInteger listenerHits = new AtomicInteger();
        speaker.addAvailabilityListener(listenerHits::incrementAndGet);
        mainLooper.idle();

        assertTrue(speaker.isLocalUkrainianTtsAvailable());
        assertTrue(speaker.willUseLocalTts(ChildProfileStore.SPEECH_MODE_AUTO));
        assertFalse(speaker.willUseLocalTts(ChildProfileStore.SPEECH_MODE_SYLLABLES));
        assertEquals(1, listenerHits.get());

        AtomicInteger done = new AtomicInteger();
        speaker.speak("ОЛЕСЯ", ChildProfileStore.SPEECH_MODE_AUTO, done::incrementAndGet, null);
        assertEquals(1, fake.spokenTexts.size());
        assertEquals("Олеся", fake.spokenTexts.get(0));
        assertTrue(syllableCalls.isEmpty());

        String uttId = fake.spokenIds.get(0);
        fake.callback.onStart(uttId);
        fake.callback.onDone(uttId);
        mainLooper.idle();
        assertEquals(1, done.get());

        // Пріоритет 0: для 30 імен каталогу (включно з МАРІЧКА) одразу грається студійний Achird-кліп без TTS
        AtomicInteger doneStudio = new AtomicInteger();
        speaker.speak("МАРІЧКА", ChildProfileStore.SPEECH_MODE_AUTO, doneStudio::incrementAndGet, null);
        assertEquals(1, fake.spokenTexts.size()); // TTS не викликався
        assertEquals(1, syllableCalls.size());
        assertEquals(1, syllableCalls.get(0).size());
        assertEquals(R.raw.name_marichka, syllableCalls.get(0).get(0).rawResId);
        assertEquals(1, doneStudio.get());
        assertEquals(30, ChildNameAudioCatalog.getAllEntries().size());
        for (String catalogName : ChildNameAudioCatalog.getAllEntries().keySet()) {
            assertTrue("Ім'я " + catalogName + " має бути валідним", ChildProfileStore.validateName(catalogName).valid);
        }

        speaker.shutdown();
        assertEquals(1, fake.shutdownCount);
    }

    @Test
    public void fallsBackToSyllablesWhenUkUnavailableOrStartWatchdogFiresOrSyllableModeSelected() {
        // 1. Відсутній uk-UA голос -> одразу склади
        FakeTtsEngine unavailable = new FakeTtsEngine(false);
        List<List<SoundManager.AudioStep>> syllableCalls = new ArrayList<>();
        CustomWordTtsSpeaker speakerNoUk = new CustomWordTtsSpeaker(
                appContext, mainHandler,
                new CustomWordTtsSpeaker.SpeechHost() {
                    @Override public boolean isMuted() { return false; }
                    @Override public void playSyllableSteps(List<SoundManager.AudioStep> steps, Runnable onComplete, Runnable onCancel) {
                        syllableCalls.add(steps);
                        if (onComplete != null) onComplete.run();
                    }
                },
                (ctx, onReady) -> { onReady.run(); return unavailable; },
                450L
        );
        speakerNoUk.warmUp();
        mainLooper.idle();
        assertFalse(speakerNoUk.isLocalUkrainianTtsAvailable());

        AtomicInteger done1 = new AtomicInteger();
        speakerNoUk.speak("КІРА", ChildProfileStore.SPEECH_MODE_AUTO, done1::incrementAndGet, null);
        assertEquals(0, unavailable.spokenTexts.size());
        assertEquals(1, syllableCalls.size());
        assertEquals(2, syllableCalls.get(0).size()); // КІ + РА
        assertEquals(1, done1.get());

        // 2. Start-watchdog (~450ms) коли TTS не стартував -> фолбек на склади
        FakeTtsEngine hanging = new FakeTtsEngine(true);
        AtomicBoolean muted = new AtomicBoolean(false);
        List<List<SoundManager.AudioStep>> fallbackCalls = new ArrayList<>();
        CustomWordTtsSpeaker speakerHang = new CustomWordTtsSpeaker(
                appContext, mainHandler,
                new CustomWordTtsSpeaker.SpeechHost() {
                    @Override public boolean isMuted() { return muted.get(); }
                    @Override public void playSyllableSteps(List<SoundManager.AudioStep> steps, Runnable onComplete, Runnable onCancel) {
                        fallbackCalls.add(steps);
                        if (onComplete != null) onComplete.run();
                    }
                },
                (ctx, onReady) -> { onReady.run(); return hanging; },
                450L
        );
        speakerHang.warmUp();
        mainLooper.idle();

        AtomicInteger doneWatchdog = new AtomicInteger();
        speakerHang.speak("ДАРИНКА", ChildProfileStore.SPEECH_MODE_AUTO, doneWatchdog::incrementAndGet, null);
        assertEquals(1, hanging.spokenTexts.size());
        assertTrue(fallbackCalls.isEmpty());

        mainLooper.idleFor(Duration.ofMillis(500));
        assertEquals(1, fallbackCalls.size());
        assertEquals(4, fallbackCalls.get(0).size()); // ДА + РИ + Н + КА
        assertEquals(1, doneWatchdog.get());

        // 3. End-watchdog коли onStart відбувся, але onDone завис
        AtomicInteger doneEnd = new AtomicInteger();
        speakerHang.speak("КІРА", ChildProfileStore.SPEECH_MODE_AUTO, doneEnd::incrementAndGet, null);
        hanging.callback.onStart(hanging.spokenIds.get(1));
        mainLooper.idle();
        assertEquals(0, doneEnd.get());
        mainLooper.idleFor(Duration.ofMillis(2600));
        assertEquals(1, doneEnd.get());

        // 4. Режим 'syllables' пропускає і студійний кліп, і TTS
        AtomicInteger doneSyl = new AtomicInteger();
        speakerHang.speak("МАРІЧКА", ChildProfileStore.SPEECH_MODE_SYLLABLES, doneSyl::incrementAndGet, null);
        assertEquals(2, hanging.spokenTexts.size());
        assertEquals(2, fallbackCalls.size());
        assertEquals(4, fallbackCalls.get(1).size()); // МА + РІ + Ч + КА
        assertEquals(1, doneSyl.get());

        // 5. Глобальний mute не грає нічого, але гарантовано викликає onComplete
        muted.set(true);
        AtomicInteger doneMuted = new AtomicInteger();
        speakerHang.speak("МАРІЧКА", ChildProfileStore.SPEECH_MODE_AUTO, doneMuted::incrementAndGet, null);
        assertEquals(2, hanging.spokenTexts.size());
        assertEquals(2, fallbackCalls.size());
        assertEquals(1, doneMuted.get());
    }

    @Test
    public void wordTaskAudioDirectorPlaysCustomWordPromptAndRevivalWithoutDuplicateSyllables() {
        SoundManager sm = SoundManager.getInstance(appContext);
        sm.setMuted(true); // Миттєвий детермінований перебіг послідовностей без очікування WAV
        WordTask childTask = ChildProfileStore.buildWordTaskForName("МАРІЧКА");

        AtomicInteger promptDone = new AtomicInteger();
        WordTaskAudioDirector.playPrompt(
                sm, childTask, ChildProfileStore.SPEECH_MODE_SYLLABLES, true,
                promptDone::incrementAndGet, promptDone::incrementAndGet, () -> false
        );
        mainLooper.idleFor(Duration.ofSeconds(3));
        assertEquals(1, promptDone.get());

        AtomicInteger repeatDone = new AtomicInteger();
        WordTaskAudioDirector.playRepeatWord(sm, childTask, ChildProfileStore.SPEECH_MODE_SYLLABLES, true, repeatDone::incrementAndGet);
        mainLooper.idle();
        assertEquals(1, repeatDone.get());

        AtomicInteger revealed = new AtomicInteger();
        AtomicInteger finished = new AtomicInteger();
        List<SoundManager.AudioStep> sylSteps = CustomWordTtsSpeaker.buildSyllableFallbackSteps("МАРІЧКА");
        WordTaskAudioDirector.playRevivalSequence(
                sm, childTask, ChildProfileStore.SPEECH_MODE_SYLLABLES, sylSteps,
                revealed::incrementAndGet, finished::incrementAndGet, () -> false
        );
        mainLooper.idleFor(Duration.ofSeconds(5));
        assertEquals(1, revealed.get());
        assertEquals(1, finished.get());
    }
}
