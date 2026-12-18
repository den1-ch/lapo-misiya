package com.reading.pawreading.audio;

import com.reading.pawreading.R;
import com.reading.pawreading.data.ChildNameAudioCatalog;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.model.WordTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Координатор аудіо-послідовностей для гри «Склади слово» (Рівень 2 — audio/):
 * - Об'єднує стандартні слова (аудіокліпи `word_*`) та кастомне ім'я дитини (`speakCustomWord`)
 * - У фінальному святкуванні не дублює складове прочитання двічі підряд при складовому режимі/фолбеку
 */
public final class WordTaskAudioDirector {

    private WordTaskAudioDirector() {
    }

    public static void playPrompt(
            SoundManager soundManager,
            WordTask task,
            String speechMode,
            boolean isFirstWordLoad,
            Runnable onComplete,
            Runnable onCancel,
            BooleanSupplier isAborted
    ) {
        if (ChildProfileStore.isCustomChildTask(task)) {
            List<SoundManager.AudioStep> lead = isFirstWordLoad
                    ? Arrays.asList(SoundManager.pauseStep(280L, null), SoundManager.step(R.raw.prompt_word, 420L))
                    : Arrays.asList(SoundManager.pauseStep(240L, null));
            soundManager.playSequence(
                    lead,
                    () -> {
                        if (isAborted.getAsBoolean()) {
                            if (onCancel != null) onCancel.run();
                            return;
                        }
                        soundManager.speakCustomWord(task.getTargetWord(), speechMode, onComplete, onCancel);
                    },
                    onCancel
            );
            return;
        }
        List<SoundManager.AudioStep> intro = isFirstWordLoad
                ? Arrays.asList(
                        SoundManager.pauseStep(280L, null),
                        SoundManager.step(R.raw.prompt_word, 420L),
                        SoundManager.step(task.getWordAudioResId(), 150L))
                : Arrays.asList(
                        SoundManager.pauseStep(240L, null),
                        SoundManager.step(task.getWordAudioResId(), 150L));
        soundManager.playSequence(intro, onComplete, onCancel);
    }

    public static void playRepeatWord(
            SoundManager soundManager,
            WordTask task,
            String speechMode,
            boolean isPromptPlaying,
            Runnable onUnlock
    ) {
        if (ChildProfileStore.isCustomChildTask(task)) {
            if (isPromptPlaying) {
                soundManager.speakCustomWord(task.getTargetWord(), speechMode, onUnlock, onUnlock);
            } else {
                soundManager.speakCustomWord(task.getTargetWord(), speechMode, null, null);
            }
            return;
        }
        if (isPromptPlaying) {
            soundManager.playSequence(
                    Arrays.asList(SoundManager.step(task.getWordAudioResId(), 150L)),
                    onUnlock,
                    onUnlock
            );
        } else {
            soundManager.playSound(task.getWordAudioResId());
        }
    }

    public static void playRevivalSequence(
            SoundManager soundManager,
            WordTask task,
            String speechMode,
            List<SoundManager.AudioStep> syllableSteps,
            Runnable onReveal,
            Runnable onComplete,
            BooleanSupplier isAborted
    ) {
        int praiseRes = soundManager.pickRandomPraiseResId();
        if (ChildProfileStore.isCustomChildTask(task)) {
            List<SoundManager.AudioStep> tail = Arrays.asList(
                    SoundManager.step(R.raw.snd_success, 350L),
                    SoundManager.step(praiseRes, 600L)
            );
            Runnable onCancelAll = () -> {
                if (onReveal != null) onReveal.run();
                if (onComplete != null) onComplete.run();
            };
            boolean hasWholeWordAudio =
                    (ChildProfileStore.SPEECH_MODE_AUTO.equals(ChildProfileStore.normalizeSpeechMode(speechMode))
                            && ChildNameAudioCatalog.hasStudioAudio(task.getTargetWord()))
                            || soundManager.willUseLocalTtsForCustomWord(speechMode);
            if (hasWholeWordAudio) {
                soundManager.playSequence(
                        syllableSteps,
                        () -> {
                            if (isAborted.getAsBoolean()) return;
                            if (onReveal != null) onReveal.run();
                            soundManager.speakCustomWord(
                                    task.getTargetWord(),
                                    speechMode,
                                    () -> {
                                        if (!isAborted.getAsBoolean()) {
                                            soundManager.playSequence(tail, onComplete, onCancelAll);
                                        }
                                    },
                                    onCancelAll
                            );
                        },
                        onCancelAll
                );
            } else {
                // У складовому режимі/фолбеку склади вже прозвучали — не повторюємо їх двічі підряд!
                List<SoundManager.AudioStep> combined = new ArrayList<>(syllableSteps);
                combined.add(SoundManager.pauseStep(180L, onReveal));
                combined.addAll(tail);
                soundManager.playSequence(combined, onComplete, onCancelAll);
            }
            return;
        }

        List<SoundManager.AudioStep> combined = new ArrayList<>(syllableSteps);
        combined.add(SoundManager.stepWithAction(task.getWordAudioResId(), 380L, onReveal));
        combined.add(SoundManager.step(R.raw.snd_success, 350L));
        combined.add(SoundManager.step(praiseRes, 600L));
        soundManager.playSequence(
                combined,
                onComplete,
                () -> {
                    if (onReveal != null) onReveal.run();
                    if (onComplete != null) onComplete.run();
                }
        );
    }
}
