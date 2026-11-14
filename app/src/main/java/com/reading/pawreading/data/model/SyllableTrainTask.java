package com.reading.pawreading.data.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Завдання для Міні-гри «Складовий потяг» (Ідея 3: складання слів із готових складів-вагончиків).
 */
public class SyllableTrainTask {

    public static class WagonOption {
        private final String syllable;
        private final int audioResId;
        private final boolean isCorrect;

        public WagonOption(String syllable, int audioResId, boolean isCorrect) {
            this.syllable = syllable;
            this.audioResId = audioResId;
            this.isCorrect = isCorrect;
        }

        public String getSyllable() {
            return syllable;
        }

        public int getAudioResId() {
            return audioResId;
        }

        public boolean isCorrect() {
            return isCorrect;
        }
    }

    private final String firstSyllable;
    private final int firstSyllableAudioRes;
    private final String secondSyllable;
    private final int secondSyllableAudioRes;
    private final String fullWord;
    private final int imageResId;
    private final int wordAudioResId;
    private final List<WagonOption> wagonOptions;

    public SyllableTrainTask(
            String firstSyllable, int firstSyllableAudioRes,
            String secondSyllable, int secondSyllableAudioRes,
            String wrong1Syllable, int wrong1AudioRes,
            String wrong2Syllable, int wrong2AudioRes,
            String fullWord, int imageResId, int wordAudioResId
    ) {
        this.firstSyllable = firstSyllable;
        this.firstSyllableAudioRes = firstSyllableAudioRes;
        this.secondSyllable = secondSyllable;
        this.secondSyllableAudioRes = secondSyllableAudioRes;
        this.fullWord = fullWord;
        this.imageResId = imageResId;
        this.wordAudioResId = wordAudioResId;

        this.wagonOptions = new ArrayList<>();
        this.wagonOptions.add(new WagonOption(secondSyllable, secondSyllableAudioRes, true));
        this.wagonOptions.add(new WagonOption(wrong1Syllable, wrong1AudioRes, false));
        this.wagonOptions.add(new WagonOption(wrong2Syllable, wrong2AudioRes, false));
    }

    public String getFirstSyllable() {
        return firstSyllable;
    }

    public int getFirstSyllableAudioRes() {
        return firstSyllableAudioRes;
    }

    public String getSecondSyllable() {
        return secondSyllable;
    }

    public int getSecondSyllableAudioRes() {
        return secondSyllableAudioRes;
    }

    public String getFullWord() {
        return fullWord;
    }

    public int getImageResId() {
        return imageResId;
    }

    public int getWordAudioResId() {
        return wordAudioResId;
    }

    public List<WagonOption> getShuffledWagons() {
        List<WagonOption> copy = new ArrayList<>(wagonOptions);
        Collections.shuffle(copy);
        return copy;
    }
}
