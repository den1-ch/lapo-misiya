package com.reading.pawreading.data.model;

/**
 * Завдання для Механіки 1 («Місток складів» v2.5):
 * - Приголосна в кузові пікапа + цільова голосна на острові
 * - Додаткова голосна-дистрактор для режиму «2 • Острови» (розвилка)
 * - Живе слово-приклад із картинкою та озвучкою, яке починається на цей склад
 */
public class SyllableTask {
    private final String consonant;
    private final String vowel;
    private final String resultSyllable;
    private final int soundConsonantLoopRes;
    private final int soundVowelRes;
    private final int soundResultRes;

    private final String distractorVowel;
    private final int distractorAudioRes;
    private final String exampleWord;
    private final int exampleImageRes;
    private final int exampleWordAudioRes;

    public SyllableTask(
            String consonant,
            String vowel,
            String resultSyllable,
            int soundConsonantLoopRes,
            int soundVowelRes,
            int soundResultRes,
            String distractorVowel,
            int distractorAudioRes,
            String exampleWord,
            int exampleImageRes,
            int exampleWordAudioRes
    ) {
        this.consonant = consonant;
        this.vowel = vowel;
        this.resultSyllable = resultSyllable;
        this.soundConsonantLoopRes = soundConsonantLoopRes;
        this.soundVowelRes = soundVowelRes;
        this.soundResultRes = soundResultRes;
        this.distractorVowel = distractorVowel;
        this.distractorAudioRes = distractorAudioRes;
        this.exampleWord = exampleWord;
        this.exampleImageRes = exampleImageRes;
        this.exampleWordAudioRes = exampleWordAudioRes;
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

    public String getDistractorVowel() {
        return distractorVowel;
    }

    public int getDistractorAudioRes() {
        return distractorAudioRes;
    }

    public String getExampleWord() {
        return exampleWord;
    }

    public int getExampleImageRes() {
        return exampleImageRes;
    }

    public int getExampleWordAudioRes() {
        return exampleWordAudioRes;
    }
}
