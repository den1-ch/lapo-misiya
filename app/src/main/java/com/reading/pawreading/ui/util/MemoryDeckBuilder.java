package com.reading.pawreading.ui.util;

import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.MemoryCard;
import com.reading.pawreading.data.model.WordTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Генератор колоди та ігрове ядро «Пам’ять: Слово ↔ Картинка» (Рівень 2 — ui/util/):
 * - 100% паритет з TypeScript (`MemoryDeckBuilder.ts` + `MemoryGameEngine.ts`)
 * - Анти-плутаний фільтр: `levenshteinDistance <= 1` + 4 синонімічні родини образів
 * - Справедливий трекінг `solvedCleanly` (без штрафу за перше сліпе відкриття пари)
 */
public final class MemoryDeckBuilder {

    private static final int MAX_RECENT_WORDS = 10;

    private static final List<Set<String>> IMAGE_SYNONYM_FAMILIES = Arrays.asList(
            new HashSet<>(Arrays.asList("КІТ", "КИЦЯ", "КОТИК")),
            new HashSet<>(Arrays.asList("ПЕС", "ПЕСИК")),
            new HashSet<>(Arrays.asList("КАЧКА", "ГУСКА")),
            new HashSet<>(Arrays.asList("БИЧОК", "КОРОВА"))
    );

    private MemoryDeckBuilder() {
    }

    public static int levenshteinDistance(String a, String b) {
        if (a.equals(b)) return 0;
        int m = a.length();
        int n = b.length();
        if (m == 0) return n;
        if (n == 0) return m;

        int[] prev = new int[n + 1];
        int[] curr = new int[n + 1];
        for (int j = 0; j <= n; j++) prev[j] = j;

        for (int i = 1; i <= m; i++) {
            curr[0] = i;
            for (int j = 1; j <= n; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(prev[j] + 1, curr[j - 1] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[n];
    }

    public static boolean areSameImageFamily(String wordA, String wordB) {
        if (wordA.equals(wordB)) return true;
        for (Set<String> family : IMAGE_SYNONYM_FAMILIES) {
            if (family.contains(wordA) && family.contains(wordB)) {
                return true;
            }
        }
        return false;
    }

    public static boolean areConfusableWords(String wordA, String wordB) {
        return wordA.equals(wordB) || areSameImageFamily(wordA, wordB) || levenshteinDistance(wordA, wordB) <= 1;
    }

    public static List<WordTask> collectActiveWordPool(
            ProgressManager progressManager,
            ChildProfileStore childProfileStore
    ) {
        int maxRound = LevelRepository.getRoundCount();
        List<WordTask> pool = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (int r = 1; r <= maxRound; r++) {
            if (!progressManager.isRoundEnabled(r)) continue;
            List<WordTask> roundTasks = childProfileStore != null
                    ? childProfileStore.getEffectiveWordsForRound(r)
                    : LevelRepository.getWordsForRound(r);
            for (WordTask t : roundTasks) {
                if (seen.add(t.getTargetWord())) {
                    pool.add(t);
                }
            }
        }
        if (!pool.isEmpty()) return pool;
        return childProfileStore != null
                ? new ArrayList<>(childProfileStore.getEffectiveAllWordTasks())
                : new ArrayList<>(LevelRepository.getAllWordTasks());
    }

    public static List<WordTask> selectMemoryPairWords(
            List<WordTask> pool,
            int pairCount,
            List<String> recentWords,
            Random rng
    ) {
        List<WordTask> uniquePool = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (WordTask t : pool) {
            if (seen.add(t.getTargetWord())) {
                uniquePool.add(t);
            }
        }
        int targetCount = Math.min(pairCount, uniquePool.size());
        if (targetCount <= 0) return Collections.emptyList();

        Set<String> recentSet = new HashSet<>(recentWords);
        List<WordTask> fresh = new ArrayList<>();
        List<WordTask> stale = new ArrayList<>();
        for (WordTask t : uniquePool) {
            if (recentSet.contains(t.getTargetWord())) {
                stale.add(t);
            } else {
                fresh.add(t);
            }
        }
        Collections.shuffle(fresh, rng);
        Collections.shuffle(stale, rng);
        List<WordTask> ordered = new ArrayList<>(fresh.size() + stale.size());
        ordered.addAll(fresh);
        ordered.addAll(stale);

        List<WordTask> chosen = new ArrayList<>();
        for (WordTask cand : ordered) {
            if (chosen.size() >= targetCount) break;
            if (isDisjoint(chosen, cand.getTargetWord(), true)) {
                chosen.add(cand);
            }
        }
        if (chosen.size() < targetCount) {
            for (WordTask cand : ordered) {
                if (chosen.size() >= targetCount) break;
                if (!containsWord(chosen, cand.getTargetWord()) && isDisjoint(chosen, cand.getTargetWord(), false)) {
                    chosen.add(cand);
                }
            }
        }
        if (chosen.size() < targetCount) {
            for (WordTask cand : ordered) {
                if (chosen.size() >= targetCount) break;
                if (!containsWord(chosen, cand.getTargetWord())) {
                    chosen.add(cand);
                }
            }
        }
        return chosen;
    }

    private static boolean isDisjoint(List<WordTask> chosen, String candidate, boolean strict) {
        for (WordTask prev : chosen) {
            if (strict ? areConfusableWords(prev.getTargetWord(), candidate)
                    : areSameImageFamily(prev.getTargetWord(), candidate)) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsWord(List<WordTask> list, String word) {
        for (WordTask t : list) {
            if (t.getTargetWord().equals(word)) return true;
        }
        return false;
    }

    public static List<MemoryCard> buildMemoryDeck(List<WordTask> selectedWords, Random rng) {
        List<MemoryCard> raw = new ArrayList<>(selectedWords.size() * 2);
        for (int i = 0; i < selectedWords.size(); i++) {
            WordTask task = selectedWords.get(i);
            String pid = task.getTargetWord();
            raw.add(new MemoryCard(0, "w_" + i + "_" + pid, pid, MemoryCard.Kind.WORD, task));
            raw.add(new MemoryCard(0, "i_" + i + "_" + pid, pid, MemoryCard.Kind.IMAGE, task));
        }
        Collections.shuffle(raw, rng);
        List<MemoryCard> indexed = new ArrayList<>(raw.size());
        for (int i = 0; i < raw.size(); i++) {
            MemoryCard c = raw.get(i);
            indexed.add(new MemoryCard(i, c.getCardId(), c.getPairId(), c.getKind(), c.getTask()));
        }
        return indexed;
    }

    public enum FlipType {
        IGNORED,
        SPEAK_ONLY,
        FIRST_OPEN,
        MATCH,
        MISMATCH
    }

    public static final class FlipOutcome {
        public final FlipType type;
        public final MemoryCard first;
        public final MemoryCard second;
        public final int[] autoClosedMismatch;
        public final boolean solvedCleanly;
        public final boolean roundComplete;

        public FlipOutcome(
                FlipType type,
                MemoryCard first,
                MemoryCard second,
                int[] autoClosedMismatch,
                boolean solvedCleanly,
                boolean roundComplete
        ) {
            this.type = type;
            this.first = first;
            this.second = second;
            this.autoClosedMismatch = autoClosedMismatch;
            this.solvedCleanly = solvedCleanly;
            this.roundComplete = roundComplete;
        }
    }

    public static final class RoundEngine {
        private int pairCount = 3;
        private List<MemoryCard> cards = new ArrayList<>();
        private final List<Integer> openIndices = new ArrayList<>();
        private int[] pendingMismatch = null;
        private int matchedPairs = 0;
        private final Set<String> seenWord = new HashSet<>();
        private final Set<String> seenImage = new HashSet<>();
        private final Set<String> informedMistake = new HashSet<>();
        private final List<String> recentWords = new ArrayList<>();

        public int getPairCount() { return pairCount; }
        public void setPairCount(int count) { this.pairCount = (count == 4) ? 4 : 3; }
        public int getMatchedPairs() { return matchedPairs; }
        public int getTotalPairs() { return cards.size() / 2; }
        public boolean isRoundComplete() { return getTotalPairs() > 0 && matchedPairs >= getTotalPairs(); }
        public List<MemoryCard> getCards() { return Collections.unmodifiableList(cards); }

        public List<MemoryCard> startRound(List<WordTask> pool, Random rng) {
            List<WordTask> picked = selectMemoryPairWords(pool, pairCount, recentWords, rng);
            return loadDeck(buildMemoryDeck(picked, rng));
        }

        public List<MemoryCard> loadDeck(List<MemoryCard> deck) {
            cards = new ArrayList<>(deck);
            openIndices.clear();
            pendingMismatch = null;
            matchedPairs = 0;
            seenWord.clear();
            seenImage.clear();
            informedMistake.clear();

            LinkedHashSet<String> updated = new LinkedHashSet<>();
            for (MemoryCard c : deck) updated.add(c.getPairId());
            updated.addAll(recentWords);
            recentWords.clear();
            int added = 0;
            for (String w : updated) {
                if (added++ >= MAX_RECENT_WORDS) break;
                recentWords.add(w);
            }
            return getCards();
        }

        public int[] clearPendingMismatch() {
            if (pendingMismatch == null) return null;
            int[] closed = new int[]{pendingMismatch[0], pendingMismatch[1]};
            if (cards.get(closed[0]).getState() == MemoryCard.State.OPEN) {
                cards.get(closed[0]).setState(MemoryCard.State.CLOSED);
            }
            if (cards.get(closed[1]).getState() == MemoryCard.State.OPEN) {
                cards.get(closed[1]).setState(MemoryCard.State.CLOSED);
            }
            pendingMismatch = null;
            openIndices.clear();
            return closed;
        }

        public FlipOutcome tapCard(int index) {
            if (index < 0 || index >= cards.size()) {
                return new FlipOutcome(FlipType.IGNORED, null, null, null, false, false);
            }
            MemoryCard card = cards.get(index);
            if (card.getState() == MemoryCard.State.MATCHED) {
                return new FlipOutcome(FlipType.SPEAK_ONLY, card, null, null, false, false);
            }

            int[] autoClosed = null;
            if (pendingMismatch != null) {
                if (index == pendingMismatch[0] || index == pendingMismatch[1]) {
                    return new FlipOutcome(FlipType.IGNORED, null, null, null, false, false);
                }
                autoClosed = clearPendingMismatch();
            }

            if (card.getState() == MemoryCard.State.OPEN) {
                if (card.getKind() == MemoryCard.Kind.WORD) {
                    return new FlipOutcome(FlipType.SPEAK_ONLY, card, null, null, false, false);
                }
                return new FlipOutcome(FlipType.IGNORED, null, null, null, false, false);
            }

            card.setState(MemoryCard.State.OPEN);
            openIndices.add(index);

            if (openIndices.size() == 1) {
                markSeen(card);
                return new FlipOutcome(FlipType.FIRST_OPEN, card, null, autoClosed, false, false);
            }

            MemoryCard first = cards.get(openIndices.get(0));
            MemoryCard second = cards.get(openIndices.get(1));
            if (first.getPairId().equals(second.getPairId()) && first.getKind() != second.getKind()) {
                first.setState(MemoryCard.State.MATCHED);
                second.setState(MemoryCard.State.MATCHED);
                openIndices.clear();
                matchedPairs++;
                markSeen(second);
                boolean clean = !informedMistake.contains(first.getPairId());
                return new FlipOutcome(FlipType.MATCH, first, second, null, clean, isRoundComplete());
            }

            if (seenWord.contains(first.getPairId()) && seenImage.contains(first.getPairId())) {
                informedMistake.add(first.getPairId());
            }
            markSeen(second);
            pendingMismatch = new int[]{first.getIndex(), second.getIndex()};
            return new FlipOutcome(FlipType.MISMATCH, first, second, null, false, false);
        }

        private void markSeen(MemoryCard card) {
            if (card.getKind() == MemoryCard.Kind.WORD) {
                seenWord.add(card.getPairId());
            } else {
                seenImage.add(card.getPairId());
            }
        }
    }
}
