package com.reading.pawreading.data.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Завдання для Механіки 2: складання цілого слова з літер, прив'язка до теми колекції та анімація оживлення.
 */
public class WordTask {
    private final int roundNumber;
    private final String targetWord;
    private final String distractorLetter;
    private final int imageResId;
    private final int wordAudioResId;
    private final String themeId;
    private final String revivalAnim;

    public WordTask(
            int roundNumber,
            String targetWord,
            String distractorLetter,
            int imageResId,
            int wordAudioResId
    ) {
        this(roundNumber, targetWord, distractorLetter, imageResId, wordAudioResId, "animals", "BOUNCE_JOY");
    }

    public WordTask(
            int roundNumber,
            String targetWord,
            String distractorLetter,
            int imageResId,
            int wordAudioResId,
            String themeId,
            String revivalAnim
    ) {
        this.roundNumber = roundNumber;
        this.targetWord = targetWord;
        this.distractorLetter = distractorLetter;
        this.imageResId = imageResId;
        this.wordAudioResId = wordAudioResId;
        this.themeId = themeId != null ? themeId : "animals";
        this.revivalAnim = revivalAnim != null ? revivalAnim : "BOUNCE_JOY";
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public String getTargetWord() {
        return targetWord;
    }

    public String getDistractorLetter() {
        return distractorLetter;
    }

    public int getImageResId() {
        return imageResId;
    }

    public int getWordAudioResId() {
        return wordAudioResId;
    }

    public String getThemeId() {
        return themeId;
    }

    public String getRevivalAnim() {
        return revivalAnim;
    }

    /**
     * Повертає перемішаний набір літер (усі літери слова + 1 зайва літера для уважності).
     */
    public List<String> buildShuffledLettersPool() {
        List<String> pool = new ArrayList<>();
        for (int i = 0; i < targetWord.length(); i++) {
            pool.add(String.valueOf(targetWord.charAt(i)));
        }
        if (distractorLetter != null && !distractorLetter.isEmpty()) {
            pool.add(distractorLetter);
        }
        Collections.shuffle(pool);
        return pool;
    }
}
