/**
 * Аудіо-координатор гри «Пам’ять: Слово ↔ Картинка» (Рівень 2 — engine/):
 * - Об’єднує озвучення стандартних слів (`word_*`) і власного імені дитини (`speakCustomWord`)
 * - Веде послідовне складове читання за Букварем (`computeWordReadingChunks`) із колбеком підсвічування літер
 * - Координує фінальну аудіо-послідовність при збігу пари перед викликом `BubbleParty` / перемоги
 */

import { AudioStep, SoundManager } from '../audio/SoundManager';
import { ChildProfileStore, ChildSpeechMode } from '../data/ChildProfileStore';
import { LevelRepository, WordTask } from '../data/LevelRepository';

export function speakMemoryWordWhole(
  soundManager: SoundManager,
  task: WordTask,
  speechMode: ChildSpeechMode
): void {
  if (ChildProfileStore.isCustomChildTask(task)) {
    soundManager.speakCustomWord(task.targetWord, speechMode);
  } else {
    soundManager.playVoice(task.wordAudioId);
  }
}

export function speakMemoryWordReading(
  soundManager: SoundManager,
  task: WordTask,
  speechMode: ChildSpeechMode,
  syllableBySyllable: boolean,
  onHighlightRange: (startIdx: number, endIdx: number) => void,
  onClearHighlight: () => void,
  isStale: () => boolean
): void {
  const fullEnd = Math.max(0, Array.from(task.targetWord).length - 1);

  if (ChildProfileStore.isCustomChildTask(task)) {
    onHighlightRange(0, fullEnd);
    soundManager.speakCustomWord(task.targetWord, speechMode, onClearHighlight, onClearHighlight);
    return;
  }

  if (!syllableBySyllable) {
    soundManager.playVoice(task.wordAudioId);
    return;
  }

  const chunks = LevelRepository.computeWordReadingChunks(task.targetWord);
  const steps: AudioStep[] = chunks.map((chunk) =>
    SoundManager.stepWithAction(chunk.audioId, 110, () => {
      if (!isStale()) {
        onHighlightRange(chunk.startIdx, chunk.endIdx);
      }
    })
  );
  steps.push(
    SoundManager.stepWithAction(task.wordAudioId, 120, () => {
      if (!isStale()) {
        onHighlightRange(0, fullEnd);
      }
    })
  );

  soundManager.playSequence(steps, onClearHighlight, onClearHighlight);
}

export function playMemoryMatchCelebration(
  soundManager: SoundManager,
  task: WordTask,
  speechMode: ChildSpeechMode,
  roundComplete: boolean,
  isStale: () => boolean,
  onDone: () => void
): void {
  const praiseId = soundManager.pickRandomPraiseId();

  if (ChildProfileStore.isCustomChildTask(task)) {
    soundManager.playSequence([SoundManager.step('snd_snap', 110)], () => {
      if (isStale()) return;
      soundManager.speakCustomWord(
        task.targetWord,
        speechMode,
        () => {
          if (isStale()) return;
          if (roundComplete) {
            soundManager.playSequence(
              [SoundManager.step('snd_success', 120), SoundManager.step(praiseId, 0)],
              onDone,
              onDone
            );
          } else {
            onDone();
          }
        },
        onDone
      );
    });
    return;
  }

  const steps: AudioStep[] = [
    SoundManager.step('snd_snap', 110),
    SoundManager.step(task.wordAudioId, roundComplete ? 140 : 60),
  ];
  if (roundComplete) {
    steps.push(SoundManager.step('snd_success', 120), SoundManager.step(praiseId, 0));
  }
  soundManager.playSequence(steps, onDone, onDone);
}
