package com.reading.pawreading.audio;

import com.reading.pawreading.R;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.model.WordTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * Координатор аудіо-послідовностей для гри «Пам’ять: Слово ↔ Картинка» (Рівень 2 — audio/).
 */
public final class MemoryAudioDirector {

    private MemoryAudioDirector() {
    }

    public static void speakWordWhole(SoundManager soundManager, WordTask task, String speechMode) {
        if (ChildProfileStore.isCustomChildTask(task)) {
            soundManager.speakCustomWord(task.getTargetWord(), speechMode, null, null);
        } else {
            soundManager.playSound(task.getWordAudioResId());
        }
    }

    public static void speakWordReading(
            SoundManager soundManager,
            WordTask task,
            String speechMode,
            boolean syllableBySyllable,
            BiConsumer<Integer, Integer> onHighlightRange,
            Runnable onClearHighlight,
            BooleanSupplier isStale
    ) {
        int fullEnd = Math.max(0, task.getTargetWord().length() - 1);
        if (ChildProfileStore.isCustomChildTask(task)) {
            onHighlightRange.accept(0, fullEnd);
            soundManager.speakCustomWord(task.getTargetWord(), speechMode, onClearHighlight, onClearHighlight);
            return;
        }
        if (!syllableBySyllable) {
            soundManager.playSound(task.getWordAudioResId());
            return;
        }

        List<LevelRepository.ReadingChunk> chunks = LevelRepository.computeWordReadingChunks(task.getTargetWord());
        List<SoundManager.AudioStep> steps = new ArrayList<>();
        for (LevelRepository.ReadingChunk chunk : chunks) {
            steps.add(SoundManager.stepWithAction(chunk.audioResId, 110L, () -> {
                if (!isStale.getAsBoolean()) {
                    onHighlightRange.accept(chunk.startIdx, chunk.endIdx);
                }
            }));
        }
        steps.add(SoundManager.stepWithAction(task.getWordAudioResId(), 120L, () -> {
            if (!isStale.getAsBoolean()) {
                onHighlightRange.accept(0, fullEnd);
            }
        }));
        soundManager.playSequence(steps, onClearHighlight, onClearHighlight);
    }

    public static void playMatchCelebration(
            SoundManager soundManager,
            WordTask task,
            String speechMode,
            boolean roundComplete,
            BooleanSupplier isStale,
            Runnable onDone
    ) {
        int praiseRes = soundManager.pickRandomPraiseResId();
        if (ChildProfileStore.isCustomChildTask(task)) {
            soundManager.playSequence(
                    Collections.singletonList(SoundManager.step(R.raw.snd_snap, 110L)),
                    () -> {
                        if (isStale.getAsBoolean()) return;
                        soundManager.speakCustomWord(task.getTargetWord(), speechMode, () -> {
                            if (isStale.getAsBoolean()) return;
                            if (roundComplete) {
                                List<SoundManager.AudioStep> tail = new ArrayList<>();
                                tail.add(SoundManager.step(R.raw.snd_success, 120L));
                                tail.add(SoundManager.step(praiseRes, 0L));
                                soundManager.playSequence(tail, onDone, onDone);
                            } else {
                                onDone.run();
                            }
                        }, onDone);
                    },
                    onDone
            );
            return;
        }

        List<SoundManager.AudioStep> steps = new ArrayList<>();
        steps.add(SoundManager.step(R.raw.snd_snap, 110L));
        steps.add(SoundManager.step(task.getWordAudioResId(), roundComplete ? 140L : 60L));
        if (roundComplete) {
            steps.add(SoundManager.step(R.raw.snd_success, 120L));
            steps.add(SoundManager.step(praiseRes, 0L));
        }
        soundManager.playSequence(steps, onDone, onDone);
    }
}
