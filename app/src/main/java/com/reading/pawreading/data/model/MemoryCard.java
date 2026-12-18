package com.reading.pawreading.data.model;

/**
 * Модель картки гри «Пам’ять: Слово ↔ Картинка» (Рівень 1 — data/model/).
 */
public class MemoryCard {

    public enum Kind {
        WORD,
        IMAGE
    }

    public enum State {
        CLOSED,
        OPEN,
        MATCHED
    }

    private final int index;
    private final String cardId;
    private final String pairId;
    private final Kind kind;
    private final WordTask task;
    private State state;

    public MemoryCard(int index, String cardId, String pairId, Kind kind, WordTask task) {
        this.index = index;
        this.cardId = cardId;
        this.pairId = pairId;
        this.kind = kind;
        this.task = task;
        this.state = State.CLOSED;
    }

    public int getIndex() {
        return index;
    }

    public String getCardId() {
        return cardId;
    }

    public String getPairId() {
        return pairId;
    }

    public Kind getKind() {
        return kind;
    }

    public WordTask getTask() {
        return task;
    }

    public State getState() {
        return state;
    }

    public void setState(State state) {
        this.state = state;
    }
}
