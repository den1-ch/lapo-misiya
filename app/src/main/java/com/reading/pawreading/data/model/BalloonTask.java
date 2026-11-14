package com.reading.pawreading.data.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Завдання для Міні-гри «Повітряні кульки» (Ідея 2: пошук складу або слова на слух).
 */
public class BalloonTask {

    public static class BalloonChoice {
        private final String text;
        private final int audioResId;
        private final boolean isCorrect;

        public BalloonChoice(String text, int audioResId, boolean isCorrect) {
            this.text = text;
            this.audioResId = audioResId;
            this.isCorrect = isCorrect;
        }

        public String getText() {
            return text;
        }

        public int getAudioResId() {
            return audioResId;
        }

        public boolean isCorrect() {
            return isCorrect;
        }
    }

    private final String targetText;
    private final int targetAudioResId;
    private final List<BalloonChoice> choices;

    public BalloonTask(
            String targetText, int targetAudioResId,
            String wrong1Text, int wrong1AudioRes,
            String wrong2Text, int wrong2AudioRes
    ) {
        this.targetText = targetText;
        this.targetAudioResId = targetAudioResId;
        this.choices = new ArrayList<>();
        this.choices.add(new BalloonChoice(targetText, targetAudioResId, true));
        this.choices.add(new BalloonChoice(wrong1Text, wrong1AudioRes, false));
        this.choices.add(new BalloonChoice(wrong2Text, wrong2AudioRes, false));
    }

    public String getTargetText() {
        return targetText;
    }

    public int getTargetAudioResId() {
        return targetAudioResId;
    }

    public List<BalloonChoice> getShuffledChoices() {
        List<BalloonChoice> copy = new ArrayList<>(choices);
        Collections.shuffle(copy);
        return copy;
    }
}
