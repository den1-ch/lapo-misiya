package com.reading.pawreading.audio;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAudioManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowSoundPool;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric-тести Рівня 2 для {@link SoundManager}:
 * {@code muted} у {@link SharedPreferences}, парсинг тривалості WAV із PCM-заголовків,
 * {@code SoundPool} pending/loaded, {@code playSequence} із {@link ShadowLooper},
 * ідемпотентний {@code onCancel} (P0 #2) та втрата {@code AudioFocus}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SoundManagerRobolectricTest {

    private Context appContext;
    private SoundManager soundManager;
    private ShadowSoundPool shadowPool;
    private ShadowAudioManager shadowAudioManager;
    private ShadowLooper mainLooper;

    @Before
    public void setUp() {
        SoundManager.resetInstanceForTesting();
        appContext = ApplicationProvider.getApplicationContext();
        soundManager = SoundManager.getInstance(appContext);
        shadowPool = shadowOf(soundManager.getSoundPoolForTesting());
        shadowAudioManager = shadowOf((AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE));
        mainLooper = shadowOf(Looper.getMainLooper());
    }

    @After
    public void tearDown() {
        SoundManager.resetInstanceForTesting();
    }

    @Test
    public void singletonAndMutedStatePersistAcrossReinitialization() {
        assertSame(soundManager, SoundManager.getInstance(appContext));
        assertFalse("За замовчуванням звук увімкнено", soundManager.isMuted());

        AtomicInteger cancelled = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(SoundManager.pauseStep(500L, null)),
                null, cancelled::incrementAndGet);

        soundManager.setMuted(true);
        assertTrue(soundManager.isMuted());
        assertEquals("setMuted(true) зупиняє активну послідовність", 1, cancelled.get());

        SharedPreferences prefs = appContext.getSharedPreferences("paw_reading_audio", Context.MODE_PRIVATE);
        assertTrue(prefs.getBoolean("sound_muted", false));

        SoundManager.resetInstanceForTesting();
        SoundManager reloaded = SoundManager.getInstance(appContext);
        assertTrue(reloaded.isMuted());

        reloaded.setMuted(false);
        assertFalse(reloaded.isMuted());
        assertFalse(prefs.getBoolean("sound_muted", true));
    }

    @Test
    public void readWavDurationMsParsesRealPcmHeadersCachesAndFallsBack() {
        assertEquals(0L, soundManager.getDurationMs(0));
        assertEquals(160L, soundManager.getDurationMs(R.raw.snd_pop));
        assertEquals(220L, soundManager.getDurationMs(R.raw.snd_snap));
        assertEquals(300L, soundManager.getDurationMs(R.raw.snd_wrong));
        assertEquals(719L, soundManager.getDurationMs(R.raw.snd_success));
        assertEquals(2415L, soundManager.getDurationMs(R.raw.snd_praise));
        assertEquals(826L, soundManager.getDurationMs(R.raw.snd_m_loop));
        assertEquals(826L, soundManager.getDurationMs(R.raw.snd_m_loop));
        assertEquals("Не-RIFF ресурс дає fallback 600 мс", 600L, soundManager.getDurationMs(R.drawable.ic_launcher_foreground));
        assertEquals("Неіснуючий resId дає fallback 600 мс", 600L, soundManager.getDurationMs(999_999));
    }

    @Test
    public void soundPoolPendingLoadedEffectsVoiceLoopAndMutedGuards() {
        SoundManager.AudioStep clamped = SoundManager.step(R.raw.snd_pop, -50L);
        assertEquals(R.raw.snd_pop, clamped.rawResId);
        assertEquals(0L, clamped.pauseAfterMs);

        // status != 0 не додає в loadedSoundIds і не програє звук
        soundManager.playEffect(R.raw.snd_pop);
        shadowPool.notifyResourceLoaded(R.raw.snd_pop, false);
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_pop));

        // Ефекти: pending (прелоаджений і новий) + loaded із clamping rate/volume
        soundManager.playEffectPitched(R.raw.snd_pop, 1.2f, 0.5f);
        soundManager.playEffectPitched(R.raw.snd_a, 1.0f, 0.8f);
        shadowPool.notifyResourceLoaded(R.raw.snd_pop, true);
        shadowPool.notifyResourceLoaded(R.raw.snd_a, true);
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_pop));
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_a));

        soundManager.playEffectPitched(0, 1.0f, 1.0f);
        soundManager.playEffectPitched(R.raw.snd_pop, 5.0f, 2.0f);
        soundManager.playEffectPitched(R.raw.snd_pop, 0.1f, 0.0f);
        assertEquals(3, shadowPool.getResourcePlaybacks(R.raw.snd_pop).size());

        // Голос: pending (прелоаджений і новий) + loaded із зупинкою попереднього потоку
        soundManager.playSound(0);
        soundManager.playSound(R.raw.snd_success);
        shadowPool.notifyResourceLoaded(R.raw.snd_success, true);
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_success));

        soundManager.playSound(R.raw.snd_ma);
        shadowPool.notifyResourceLoaded(R.raw.snd_ma, true);
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_ma));
        soundManager.playSound(R.raw.snd_success);
        assertEquals(2, shadowPool.getResourcePlaybacks(R.raw.snd_success).size());

        // Луп: новий + попередньо прелоаджений + loaded + stopLoop
        soundManager.playLoop(0);
        soundManager.playLoop(R.raw.snd_m_loop);
        shadowPool.notifyResourceLoaded(R.raw.snd_m_loop, true);
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_m_loop));

        soundManager.preload(0, R.raw.snd_s_loop, R.raw.snd_s_loop);
        soundManager.playLoop(R.raw.snd_s_loop);
        shadowPool.notifyResourceLoaded(R.raw.snd_s_loop, true);
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_s_loop));
        soundManager.playLoop(R.raw.snd_m_loop);
        assertEquals(2, shadowPool.getResourcePlaybacks(R.raw.snd_m_loop).size());
        soundManager.stopLoop();

        // Режим muted блокує ефекти, голос і луп
        soundManager.setMuted(true);
        shadowPool.clearPlayed();
        soundManager.playEffect(R.raw.snd_pop);
        soundManager.playSound(R.raw.snd_success);
        soundManager.playLoop(R.raw.snd_m_loop);
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_pop));
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_success));
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_m_loop));
    }

    @Test
    public void playSequenceAdvancesStepsWithShadowLooperAndDisarmsOnCancel() {
        AtomicInteger emptyDone = new AtomicInteger();
        soundManager.playSequence((SoundManager.AudioStep[]) null);
        soundManager.playSequence(new SoundManager.AudioStep[0]);
        soundManager.playSequence(Collections.emptyList(), emptyDone::incrementAndGet, null);
        soundManager.playSequence((List<SoundManager.AudioStep>) null, null, null);
        assertEquals(1, emptyDone.get());

        shadowPool.notifyResourceLoaded(R.raw.snd_snap, true);
        List<String> events = new ArrayList<>();
        AtomicInteger completed = new AtomicInteger();
        AtomicInteger cancelled = new AtomicInteger();

        soundManager.playSequence(
                Arrays.asList(
                        SoundManager.pauseStep(0L, () -> events.add("sync")),
                        SoundManager.stepWithAction(R.raw.snd_snap, 100L, () -> events.add("snap")),
                        SoundManager.pauseStep(150L, () -> events.add("pause"))
                ),
                () -> { events.add("done"); completed.incrementAndGet(); },
                cancelled::incrementAndGet
        );

        assertEquals(Arrays.asList("sync", "snap"), events);
        soundManager.playSound(R.raw.snd_pop); // тактильний клік не скасовує чергу
        assertEquals(0, cancelled.get());

        // snd_snap (220 мс) + pauseAfter (100 мс) = 320 мс
        mainLooper.idleFor(Duration.ofMillis(319L));
        assertEquals(Arrays.asList("sync", "snap"), events);
        mainLooper.idleFor(Duration.ofMillis(1L));
        assertEquals(Arrays.asList("sync", "snap", "pause"), events);
        assertEquals(0, completed.get());

        mainLooper.idleFor(Duration.ofMillis(150L));
        assertEquals(Arrays.asList("sync", "snap", "pause", "done"), events);
        assertEquals(1, completed.get());

        soundManager.cancelSequence();
        assertEquals("Після onComplete повторний cancelSequence не викликає onCancel", 0, cancelled.get());

        // У muted-режимі тривалість кліпу клемпиться до 320 мс
        soundManager.setMuted(true);
        AtomicInteger mutedDone = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(SoundManager.step(R.raw.snd_praise, 0L)),
                mutedDone::incrementAndGet);
        mainLooper.idleFor(Duration.ofMillis(320L));
        assertEquals(1, mutedDone.get());

        // playVoiceAfterPause + varargs playSequence
        soundManager.setMuted(false);
        soundManager.playVoiceAfterPause(0, 100L);
        shadowPool.clearPlayed();
        soundManager.playVoiceAfterPause(R.raw.snd_snap, 200L);
        assertFalse(shadowPool.wasResourcePlayed(R.raw.snd_snap));
        mainLooper.idleFor(Duration.ofMillis(200L));
        assertTrue(shadowPool.wasResourcePlayed(R.raw.snd_snap));

        soundManager.playSequence(SoundManager.pauseStep(50L, null));
        mainLooper.idleFor(Duration.ofMillis(50L));
    }

    @Test
    public void cancelSequenceAndStopAllInvokeOnCancelIdempotentlyAndGuardReentrancy() {
        AtomicInteger completedA = new AtomicInteger();
        AtomicInteger cancelledA = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(SoundManager.step(R.raw.snd_success, 100L)),
                completedA::incrementAndGet, cancelledA::incrementAndGet);

        soundManager.cancelSequence();
        soundManager.cancelSequence();
        soundManager.stopAll();
        mainLooper.idleFor(Duration.ofMillis(2000L));
        assertEquals("P0 #2: onCancel викликається рівно 1 раз", 1, cancelledA.get());
        assertEquals("Скасована послідовність не викликає onComplete", 0, completedA.get());

        // Реентрантний onCancel не ламає нову послідовність
        AtomicInteger reentrantDone = new AtomicInteger();
        AtomicInteger oldCancelRuns = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(SoundManager.pauseStep(500L, null)), null, () -> {
            oldCancelRuns.incrementAndGet();
            soundManager.playSequence(Collections.singletonList(SoundManager.pauseStep(100L, null)),
                    reentrantDone::incrementAndGet);
        });

        AtomicInteger replacementDone = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(SoundManager.pauseStep(200L, null)),
                replacementDone::incrementAndGet);
        mainLooper.idleFor(Duration.ofMillis(500L));
        assertEquals(1, oldCancelRuns.get());
        assertEquals(1, replacementDone.get());
        assertEquals(0, reentrantDone.get());

        // Самоскасування всередині onStepStart
        AtomicInteger selfCancelledDone = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(
                SoundManager.stepWithAction(R.raw.snd_success, 100L, () -> soundManager.cancelSequence())),
                selfCancelledDone::incrementAndGet);
        mainLooper.idleFor(Duration.ofMillis(2000L));
        assertEquals(0, selfCancelledDone.get());
    }

    @Test
    public void audioFocusLossStopsPlaybackAndStopAllAbandonsFocus() {
        soundManager.preload(R.raw.snd_m_loop);
        shadowPool.notifyResourceLoaded(R.raw.snd_success, true);
        shadowPool.notifyResourceLoaded(R.raw.snd_m_loop, true);

        shadowAudioManager.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED);
        soundManager.playSound(R.raw.snd_success);

        shadowAudioManager.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
        AtomicInteger cancelled = new AtomicInteger();
        soundManager.playLoop(R.raw.snd_m_loop);
        soundManager.playSequence(Collections.singletonList(SoundManager.step(R.raw.snd_success, 200L)),
                null, cancelled::incrementAndGet);

        ShadowAudioManager.AudioFocusRequest lastReq = shadowAudioManager.getLastAudioFocusRequest();
        assertNotNull(lastReq);
        assertNotNull(lastReq.audioFocusRequest);
        AudioManager.OnAudioFocusChangeListener listener = ReflectionHelpers.callInstanceMethod(
                lastReq.audioFocusRequest, "getOnAudioFocusChangeListener");
        assertNotNull(listener);

        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
        assertEquals(0, cancelled.get());
        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS);
        assertEquals(1, cancelled.get());

        AtomicInteger cancelledTransient = new AtomicInteger();
        soundManager.playSequence(Collections.singletonList(SoundManager.step(R.raw.snd_success, 200L)),
                null, cancelledTransient::incrementAndGet);
        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        assertEquals(1, cancelledTransient.get());

        soundManager.playSound(R.raw.snd_success);
        soundManager.stopAll();
        assertSame(lastReq.audioFocusRequest, shadowAudioManager.getLastAbandonedAudioFocusRequest());
    }

    @Test
    public void pickRandomPraiseAndPlayRandomPraiseNeverRepeatConsecutively() {
        Set<Integer> allowed = new HashSet<>(Arrays.asList(
                R.raw.snd_praise, R.raw.snd_praise_2, R.raw.snd_praise_3, R.raw.snd_praise_4, R.raw.snd_praise_5
        ));
        for (int resId : allowed) {
            shadowPool.notifyResourceLoaded(resId, true);
        }

        int prev = -1;
        for (int i = 0; i < 30; i++) {
            int current = soundManager.pickRandomPraiseResId();
            assertTrue(allowed.contains(current));
            assertNotEquals("Похвала не повторюється двічі поспіль", prev, current);
            prev = current;
        }

        soundManager.playRandomPraise();
        boolean anyPlayed = false;
        for (int resId : allowed) {
            if (shadowPool.wasResourcePlayed(resId)) {
                anyPlayed = true;
                break;
            }
        }
        assertTrue(anyPlayed);
    }
}
