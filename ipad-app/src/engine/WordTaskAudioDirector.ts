/**
 * Координатор аудіо-послідовностей для гри «Склади слово» (Рівень 2 — engine/):
 * - Об’єднує озвучку стандартних слів (`word_*`) і кастомного імені дитини (`speakCustomWord`)
 * - У фінальному святкуванні не дублює складове прочитання двічі підряд, коли активний складовий режим або фолбек
 */

import { AudioStep, SoundManager } from '../audio/SoundManager';
import { hasStudioChildNameAudio } from '../data/ChildNameAudioCatalog';
import { ChildProfileStore, ChildSpeechMode } from '../data/ChildProfileStore';
import { WordTask } from '../data/LevelRepository';

export function playWordBuilderPrompt(
  soundManager: SoundManager,
  task: WordTask,
  speechMode: ChildSpeechMode,
  isFirstWordLoad: boolean,
  onDone: () => void,
  isAborted: () => boolean
): void {
  if (ChildProfileStore.isCustomChildTask(task)) {
    const lead: AudioStep[] = isFirstWordLoad
      ? [SoundManager.pauseStep(250), SoundManager.step('prompt_word', 360)]
      : [SoundManager.pauseStep(220)];
    soundManager.playSequence(
      lead,
      () => {
        if (isAborted()) {
          onDone();
          return;
        }
        soundManager.speakCustomWord(task.targetWord, speechMode, onDone, onDone);
      },
      onDone
    );
    return;
  }

  const steps: AudioStep[] = isFirstWordLoad
    ? [SoundManager.pauseStep(250), SoundManager.step('prompt_word', 360), SoundManager.step(task.wordAudioId, 150)]
    : [SoundManager.pauseStep(220), SoundManager.step(task.wordAudioId, 150)];
  soundManager.playSequence(steps, onDone, onDone);
}

export function playWordBuilderWrongHint(
  soundManager: SoundManager,
  task: WordTask,
  speechMode: ChildSpeechMode,
  isAborted: () => boolean
): void {
  if (ChildProfileStore.isCustomChildTask(task)) {
    soundManager.playSequence(
      [SoundManager.pauseStep(220), SoundManager.step('prompt_hint', 120)],
      () => {
        if (!isAborted()) {
          soundManager.speakCustomWord(task.targetWord, speechMode);
        }
      }
    );
    return;
  }
  soundManager.playSequence([
    SoundManager.pauseStep(220),
    SoundManager.step('prompt_hint', 120),
    SoundManager.step(task.wordAudioId, 0),
  ]);
}

export function playWordBuilderSynthesis(
  soundManager: SoundManager,
  task: WordTask,
  speechMode: ChildSpeechMode,
  syllableSteps: AudioStep[],
  onReveal: () => void,
  onComplete: () => void,
  isAborted: () => boolean
): void {
  const praiseId = soundManager.pickRandomPraiseId();
  if (ChildProfileStore.isCustomChildTask(task)) {
    const tailSteps: AudioStep[] = [
      SoundManager.step('snd_success', 120),
      SoundManager.step(praiseId, 0),
    ];
    const hasWholeWordAudio =
      (speechMode === 'auto' && hasStudioChildNameAudio(task.targetWord)) ||
      soundManager.willUseLocalTtsForCustomWord(speechMode);
    if (hasWholeWordAudio) {
      soundManager.playSequence(
        syllableSteps,
        () => {
          if (isAborted()) return;
          onReveal();
          soundManager.speakCustomWord(
            task.targetWord,
            speechMode,
            () => {
              if (!isAborted()) soundManager.playSequence(tailSteps, onComplete);
            },
            onReveal
          );
        },
        onReveal
      );
    } else {
      // У складовому режимі або фолбеку склади вже прозвучали — не дублюємо їх вдруге!
      const allSteps: AudioStep[] = [
        ...syllableSteps,
        SoundManager.pauseStep(120, onReveal),
        ...tailSteps,
      ];
      soundManager.playSequence(allSteps, onComplete, onReveal);
    }
    return;
  }

  const allSteps: AudioStep[] = [
    ...syllableSteps,
    SoundManager.stepWithAction(task.wordAudioId, 200, onReveal),
    SoundManager.step('snd_success', 120),
    SoundManager.step(praiseId, 0),
  ];
  soundManager.playSequence(allSteps, onComplete, onReveal);
}
