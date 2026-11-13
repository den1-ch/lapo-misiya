package com.reading.pawreading.data.model;

/**
 * Завдання для Механіки 1: злиття приголосного та голосного звуків у відкритий склад.
 */
public class SyllableTask {
    private final String consonant;
    private final String vowel;
    private final String resultSyllable;
    private final int soundConsonantLoopRes;
    private final int soundVowelRes;
    private final int soundResultRes;

    public SyllableTask(
            String consonant,
            String vowel,
            String resultSyllable,
            int soundConsonantLoopRes,
            int soundVowelRes,
            int soundResultRes
    ) {
        this.consonant = consonant;
        this.vowel = vowel;
        this.resultSyllable = resultSyllable;
        this.soundConsonantLoopRes = soundConsonantLoopRes;
        this.soundVowelRes = soundVowelRes;
        this.soundResultRes = soundResultRes;
    }

    public String getConsonant() {
        return consonant;
    }

    public String getVowel() {
        return vowel;
    }

    public String getResultSyllable() {
        return resultSyllable;
    }

    public int getSoundConsonantLoopRes() {
        return soundConsonantLoopRes;
    }

    public int getSoundVowelRes() {
        return soundVowelRes;
    }

    public int getSoundResultRes() {
        return soundResultRes;
    }
}
