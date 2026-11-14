package com.reading.pawreading.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.reading.pawreading.R;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Керує всіма звуками гри через SoundPool для миттєвого відгуку без затримок.
 * Підтримує короткі фонеми, слова, UI-ефекти, варіативну похвалу та безперервний loop.
 */
public class SoundManager {

    private static final int[] PRAISE_SOUNDS = {
            R.raw.snd_praise,
            R.raw.snd_praise_2,
            R.raw.snd_praise_3,
            R.raw.snd_praise_4,
            R.raw.snd_praise_5
    };

    private static SoundManager instance;

    private final Context appContext;
    private final SoundPool soundPool;
    private final Map<Integer, Integer> resToSoundId = new HashMap<>();
    private final Set<Integer> loadedSoundIds = new HashSet<>();
    private final Map<Integer, Boolean> pendingPlayLoop = new HashMap<>();
    private final Random random = new Random();

    private int activeLoopStreamId = 0;
    private int lastPraiseIndex = -1;

    private SoundManager(Context context) {
        this.appContext = context.getApplicationContext();

        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        this.soundPool = new SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attributes)
                .build();

        this.soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status == 0) {
                loadedSoundIds.add(sampleId);
                Boolean shouldLoop = pendingPlayLoop.remove(sampleId);
                if (shouldLoop != null) {
                    if (shouldLoop) {
                        stopLoop();
                        activeLoopStreamId = pool.play(sampleId, 0.9f, 0.9f, 2, -1, 1.0f);
                    } else {
                        pool.play(sampleId, 1.0f, 1.0f, 1, 0, 1.0f);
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

    public void preload(int... rawResIds) {
        for (int resId : rawResIds) {
            if (resId != 0 && !resToSoundId.containsKey(resId)) {
                int soundId = soundPool.load(appContext, resId, 1);
                resToSoundId.put(resId, soundId);
            }
        }
    }

    public void playSound(int rawResId) {
        if (rawResId == 0) return;
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            int newId = soundPool.load(appContext, rawResId, 1);
            resToSoundId.put(rawResId, newId);
            pendingPlayLoop.put(newId, false);
        } else if (loadedSoundIds.contains(soundId)) {
            soundPool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f);
        } else {
            pendingPlayLoop.put(soundId, false);
        }
    }

    /**
     * Відтворює випадкову живу фразу похвали, не повторюючи попередню.
     */
    public void playRandomPraise() {
        int nextIdx = random.nextInt(PRAISE_SOUNDS.length);
        if (nextIdx == lastPraiseIndex) {
            nextIdx = (nextIdx + 1) % PRAISE_SOUNDS.length;
        }
        lastPraiseIndex = nextIdx;
        playSound(PRAISE_SOUNDS[nextIdx]);
    }

    public void playLoop(int rawResId) {
        if (rawResId == 0) return;
        stopLoop();
        Integer soundId = resToSoundId.get(rawResId);
        if (soundId == null) {
            int newId = soundPool.load(appContext, rawResId, 1);
            resToSoundId.put(rawResId, newId);
            pendingPlayLoop.put(newId, true);
        } else if (loadedSoundIds.contains(soundId)) {
            activeLoopStreamId = soundPool.play(soundId, 0.9f, 0.9f, 2, -1, 1.0f);
        } else {
            pendingPlayLoop.put(soundId, true);
        }
    }

    public void stopLoop() {
        pendingPlayLoop.entrySet().removeIf(Map.Entry::getValue);
        if (activeLoopStreamId != 0) {
            soundPool.stop(activeLoopStreamId);
            activeLoopStreamId = 0;
        }
    }

    public void stopAll() {
        stopLoop();
        soundPool.autoPause();
    }
}
