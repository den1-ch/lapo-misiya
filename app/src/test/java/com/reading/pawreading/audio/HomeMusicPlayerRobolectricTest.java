package com.reading.pawreading.audio;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;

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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric тести Рівня 2 для {@link HomeMusicPlayer}:
 * вибір треку доби, кросфейд, ducking при озвучці, повага до глобального Mute, збереження у SharedPreferences.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class HomeMusicPlayerRobolectricTest {

    private static final class FakeTrackHandle implements HomeMusicPlayer.TrackHandle {
        final int resId;
        boolean playing = false;
        boolean released = false;
        float lastVolume = -1f;

        FakeTrackHandle(int resId) {
            this.resId = resId;
        }

        @Override
        public void start() {
            playing = true;
        }

        @Override
        public void setVolume(float volume) {
            lastVolume = volume;
        }

        @Override
        public void release() {
            playing = false;
            released = true;
        }

        @Override
        public boolean isPlaying() {
            return playing && !released;
        }
    }

    private Context appContext;
    private SoundManager soundManager;
    private ShadowLooper mainLooper;
    private List<FakeTrackHandle> createdTracks;

    @Before
    public void setUp() {
        appContext = ApplicationProvider.getApplicationContext();
        appContext.getSharedPreferences(HomeMusicPlayer.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        SoundManager.resetInstanceForTesting();
        soundManager = SoundManager.getInstance(appContext);
        mainLooper = shadowOf(Looper.getMainLooper());
        createdTracks = new ArrayList<>();
    }

    @After
    public void tearDown() {
        SoundManager.resetInstanceForTesting();
        appContext.getSharedPreferences(HomeMusicPlayer.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit();
    }

    private HomeMusicPlayer createPlayer() {
        return new HomeMusicPlayer(
                appContext,
                soundManager,
                new Handler(Looper.getMainLooper()),
                (ctx, resId) -> {
                    FakeTrackHandle handle = new FakeTrackHandle(resId);
                    createdTracks.add(handle);
                    return handle;
                }
        );
    }

    @Test
    public void resolvesRawResourcesPersistsToggleAndCrossfadesAcrossTimesOfDay() {
        assertEquals(R.raw.bgm_valley_morning, HomeMusicPlayer.resolveRawResForTimeOfDay(HomeMusicPlayer.TimeOfDay.MORNING));
        assertEquals(R.raw.bgm_valley_day, HomeMusicPlayer.resolveRawResForTimeOfDay(HomeMusicPlayer.TimeOfDay.DAY));
        assertEquals(R.raw.bgm_valley_evening, HomeMusicPlayer.resolveRawResForTimeOfDay(HomeMusicPlayer.TimeOfDay.EVENING));

        HomeMusicPlayer player = createPlayer();
        assertTrue(player.isEnabled());
        assertTrue(player.isEffectivelyOn());
        assertFalse(player.isGloballyMuted());

        player.startOrResume(HomeMusicPlayer.TimeOfDay.DAY);
        assertEquals(1, createdTracks.size());
        assertEquals(R.raw.bgm_valley_day, createdTracks.get(0).resId);
        assertTrue(createdTracks.get(0).isPlaying());
        mainLooper.idleFor(Duration.ofMillis(500L));
        assertEquals(HomeMusicPlayer.BASE_VOLUME, createdTracks.get(0).lastVolume, 0.01f);

        // Ідемпотентний startOrResume того ж часу доби не створює новий плеєр
        player.startOrResume(HomeMusicPlayer.TimeOfDay.DAY);
        assertEquals(1, createdTracks.size());

        // Перемикання доби виконує кросфейд і звільняє старий трек
        player.setTimeOfDay(HomeMusicPlayer.TimeOfDay.EVENING);
        assertEquals(2, createdTracks.size());
        assertEquals(R.raw.bgm_valley_evening, createdTracks.get(1).resId);
        mainLooper.idleFor(Duration.ofMillis(700L));
        assertTrue("Попередній трек має звільнитися після кросфейду", createdTracks.get(0).released);
        assertTrue(createdTracks.get(1).isPlaying());
        assertEquals(HomeMusicPlayer.TimeOfDay.EVENING, player.getCurrentTimeOfDay());

        // Повторний setTimeOfDay(EVENING) — no-op
        player.setTimeOfDay(HomeMusicPlayer.TimeOfDay.EVENING);
        assertEquals(2, createdTracks.size());

        // Вимкнення зберігається в SharedPreferences і зупиняє трек
        assertFalse(player.toggleEnabled());
        assertFalse(player.isEnabled());
        assertTrue(createdTracks.get(1).released);

        // Повторне створення читає збережене false
        HomeMusicPlayer reloaded = createPlayer();
        assertFalse(reloaded.isEnabled());
        reloaded.startOrResume(HomeMusicPlayer.TimeOfDay.MORNING);
        assertEquals(2, createdTracks.size());

        // Вмикання знову запускає активну пору доби
        assertTrue(reloaded.toggleEnabled());
        assertEquals(3, createdTracks.size());
        assertEquals(R.raw.bgm_valley_morning, createdTracks.get(2).resId);
        reloaded.pauseAndRelease();
        assertTrue(createdTracks.get(2).released);
    }

    @Test
    public void ducksDuringVoiceRespectsGlobalMuteAndHandlesExternalStopOrFactoryFailure() {
        HomeMusicPlayer player = createPlayer();
        player.startOrResume(HomeMusicPlayer.TimeOfDay.DAY);
        mainLooper.idleFor(Duration.ofMillis(500L));
        FakeTrackHandle track = createdTracks.get(0);
        assertEquals(HomeMusicPlayer.BASE_VOLUME, track.lastVolume, 0.01f);

        // Озвучка притишує музику до BASE_VOLUME * DUCK_FACTOR
        player.onVoiceActiveChanged(true);
        player.onVoiceActiveChanged(true);
        assertEquals(HomeMusicPlayer.BASE_VOLUME * HomeMusicPlayer.DUCK_FACTOR, track.lastVolume, 0.01f);

        // Після завершення голосу повертає через 180 мс
        player.onVoiceActiveChanged(false);
        mainLooper.idleFor(Duration.ofMillis(200L));
        assertEquals(HomeMusicPlayer.BASE_VOLUME, track.lastVolume, 0.01f);
        player.onVoiceActiveChanged(false);

        // Глобальний mute зупиняє музику, але не ламає збережене home_music_enabled
        soundManager.setMuted(true);
        player.onMuteChanged(true);
        assertTrue(track.released);
        assertTrue(player.isGloballyMuted());
        assertFalse(player.isEffectivelyOn());
        assertFalse(player.toggleEnabled());
        assertTrue(player.isEnabled());

        // Зняття mute відновлює музику
        soundManager.setMuted(false);
        player.onMuteChanged(false);
        assertEquals(2, createdTracks.size());
        assertTrue(createdTracks.get(1).isPlaying());

        // Зовнішня втрата AudioFocus -> stopAll
        player.onExternalStopAll();
        assertTrue(createdTracks.get(1).released);

        // Фолбек при null від TrackFactory (пошкоджений медіакодек)
        HomeMusicPlayer broken = new HomeMusicPlayer(
                appContext, soundManager, new Handler(Looper.getMainLooper()), (ctx, resId) -> null
        );
        broken.startOrResume(null);
        broken.setTimeOfDay(null);
        broken.pauseAndRelease();
    }
}
