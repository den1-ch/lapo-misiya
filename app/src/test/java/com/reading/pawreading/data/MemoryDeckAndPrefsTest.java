package com.reading.pawreading.data;

import com.reading.pawreading.data.model.MemoryCard;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.MemoryDeckBuilder;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Чисті JVM-тести для MemoryCard (Рівень 1), MemoryPreferences (Рівень 1) та MemoryDeckBuilder (Рівень 2).
 */
public class MemoryDeckAndPrefsTest {

    private static WordTask task(String word, int round) {
        return new WordTask(round, word, "О", 101, 202, "animals", "BOUNCE_JOY");
    }

    private static final class FakeKvStore implements KeyValueStore {
        private final Map<String, Object> map = new HashMap<>();
        @Override public int getInt(String k, int d) { Object v = map.get(k); return v instanceof Integer ? (Integer) v : d; }
        @Override public void putInt(String k, int v) { map.put(k, v); }
        @Override public boolean getBoolean(String k, boolean d) { Object v = map.get(k); return v instanceof Boolean ? (Boolean) v : d; }
        @Override public void putBoolean(String k, boolean v) { map.put(k, v); }
        @SuppressWarnings("unchecked")
        @Override public Set<String> getStringSet(String k) { Object v = map.get(k); return v instanceof Set ? new HashSet<>((Set<String>) v) : new HashSet<>(); }
        @Override public void putStringSet(String k, Set<String> v) { map.put(k, new HashSet<>(v)); }
        @Override public void clear() { map.clear(); }
    }

    @Test
    public void memoryCardModelAndPreferencesWork() {
        WordTask wt = task("КІТ", 1);
        MemoryCard card = new MemoryCard(2, "w_0_КІТ", "КІТ", MemoryCard.Kind.WORD, wt);
        assertEquals(2, card.getIndex());
        assertEquals("w_0_КІТ", card.getCardId());
        assertEquals("КІТ", card.getPairId());
        assertEquals(MemoryCard.Kind.WORD, card.getKind());
        assertEquals(wt, card.getTask());
        assertEquals(MemoryCard.State.CLOSED, card.getState());
        card.setState(MemoryCard.State.OPEN);
        assertEquals(MemoryCard.State.OPEN, card.getState());
        card.setState(MemoryCard.State.MATCHED);
        assertEquals(MemoryCard.State.MATCHED, card.getState());

        FakeKvStore kv = new FakeKvStore();
        MemoryPreferences prefs = new MemoryPreferences(kv);
        assertFalse(prefs.isAutoSpeakOnReveal());
        prefs.setAutoSpeakOnReveal(true);
        assertTrue(prefs.isAutoSpeakOnReveal());
        prefs.setAutoSpeakOnReveal(false);
        assertFalse(prefs.isAutoSpeakOnReveal());
    }

    @Test
    public void antiConfusionFilterCoversAllMinimalPairsAndFamilies() {
        assertEquals(0, MemoryDeckBuilder.levenshteinDistance("КІТ", "КІТ"));
        assertEquals(3, MemoryDeckBuilder.levenshteinDistance("", "МАК"));
        assertEquals(3, MemoryDeckBuilder.levenshteinDistance("МАК", ""));

        String[][] minimal = {
                {"КІТ", "КИТ"}, {"ЛИС", "ЛІС"}, {"ЛАПА", "ЛАМА"}, {"МАШИНА", "МАЛИНА"},
                {"ЛІД", "ЛІС"}, {"РАК", "МАК"}, {"ЛІС", "НІС"}, {"МАМА", "ЛАМА"}, {"БАБА", "ЖАБА"}
        };
        for (String[] pair : minimal) {
            assertEquals(1, MemoryDeckBuilder.levenshteinDistance(pair[0], pair[1]));
            assertTrue(MemoryDeckBuilder.areConfusableWords(pair[0], pair[1]));
        }

        assertTrue(MemoryDeckBuilder.areSameImageFamily("КІТ", "КОТИК"));
        assertTrue(MemoryDeckBuilder.areSameImageFamily("КІТ", "КИЦЯ"));
        assertTrue(MemoryDeckBuilder.areSameImageFamily("ПЕС", "ПЕСИК"));
        assertTrue(MemoryDeckBuilder.areSameImageFamily("КАЧКА", "ГУСКА"));
        assertTrue(MemoryDeckBuilder.areSameImageFamily("БИЧОК", "КОРОВА"));
        assertFalse(MemoryDeckBuilder.areConfusableWords("СОВА", "БАНАН"));
    }

    @Test
    public void deckBuilderSelectionAndFallbacksWork() {
        Random rng = new Random(42L);
        List<WordTask> all = LevelRepository.getAllWordTasks();
        List<WordTask> picked = MemoryDeckBuilder.selectMemoryPairWords(all, 4, Collections.emptyList(), rng);
        assertEquals(4, picked.size());
        for (int i = 0; i < picked.size(); i++) {
            for (int j = i + 1; j < picked.size(); j++) {
                assertFalse(MemoryDeckBuilder.areConfusableWords(
                        picked.get(i).getTargetWord(), picked.get(j).getTargetWord()));
            }
        }

        // Фолбек прохід 2 (близькі слова, різні образи) та прохід 3 (одна родина образів)
        assertEquals(3, MemoryDeckBuilder.selectMemoryPairWords(
                Arrays.asList(task("РАК", 1), task("МАК", 1), task("ЛАК", 1)),
                3, Collections.emptyList(), rng).size());
        assertEquals(3, MemoryDeckBuilder.selectMemoryPairWords(
                Arrays.asList(task("КІТ", 1), task("КИЦЯ", 2), task("КОТИК", 4)),
                3, Collections.emptyList(), rng).size());
        assertTrue(MemoryDeckBuilder.selectMemoryPairWords(
                Collections.emptyList(), 3, Collections.emptyList(), rng).isEmpty());

        ProgressManager pm = new ProgressManager(new FakeKvStore());
        for (int r = 1; r <= 4; r++) pm.setRoundEnabled(r, false);
        List<WordTask> r5Pool = MemoryDeckBuilder.collectActiveWordPool(pm, null);
        assertEquals(6, r5Pool.size());
    }

    @Test
    public void roundEngineHandlesMismatchMatchAndFirstTryFairness() {
        MemoryDeckBuilder.RoundEngine engine = new MemoryDeckBuilder.RoundEngine();
        assertEquals(3, engine.getPairCount());
        engine.setPairCount(4);
        assertEquals(4, engine.getPairCount());
        engine.setPairCount(3);

        WordTask t1 = task("КІТ", 1);
        WordTask t2 = task("МАМА", 2);
        List<MemoryCard> deck = Arrays.asList(
                new MemoryCard(0, "w0", "КІТ", MemoryCard.Kind.WORD, t1),
                new MemoryCard(1, "i0", "КІТ", MemoryCard.Kind.IMAGE, t1),
                new MemoryCard(2, "w1", "МАМА", MemoryCard.Kind.WORD, t2),
                new MemoryCard(3, "i1", "МАМА", MemoryCard.Kind.IMAGE, t2)
        );
        engine.loadDeck(deck);

        assertEquals(MemoryDeckBuilder.FlipType.IGNORED, engine.tapCard(-1).type);
        assertEquals(MemoryDeckBuilder.FlipType.FIRST_OPEN, engine.tapCard(0).type);
        assertEquals(MemoryDeckBuilder.FlipType.SPEAK_ONLY, engine.tapCard(0).type);

        // Сліпий незбіг (не штрафуємо КІТ)
        assertEquals(MemoryDeckBuilder.FlipType.MISMATCH, engine.tapCard(3).type);
        assertEquals(MemoryDeckBuilder.FlipType.IGNORED, engine.tapCard(0).type);

        // Миттєвий тап по іншій картці закриває незбіг
        MemoryDeckBuilder.FlipOutcome fast = engine.tapCard(1);
        assertEquals(MemoryDeckBuilder.FlipType.FIRST_OPEN, fast.type);
        assertNotNull(fast.autoClosedMismatch);
        assertEquals(MemoryDeckBuilder.FlipType.IGNORED, engine.tapCard(1).type);

        // Усвідомлений незбіг (обидві картки КІТ уже бачили)
        assertEquals(MemoryDeckBuilder.FlipType.MISMATCH, engine.tapCard(2).type);
        assertNotNull(engine.clearPendingMismatch());
        assertNull(engine.clearPendingMismatch());

        // Збіг КІТ -> solvedCleanly == false
        assertEquals(MemoryDeckBuilder.FlipType.FIRST_OPEN, engine.tapCard(0).type);
        MemoryDeckBuilder.FlipOutcome match1 = engine.tapCard(1);
        assertEquals(MemoryDeckBuilder.FlipType.MATCH, match1.type);
        assertFalse(match1.solvedCleanly);
        assertFalse(match1.roundComplete);
        assertEquals(MemoryDeckBuilder.FlipType.SPEAK_ONLY, engine.tapCard(1).type);

        // Збіг МАМА -> solvedCleanly == true, roundComplete == true
        assertEquals(MemoryDeckBuilder.FlipType.FIRST_OPEN, engine.tapCard(2).type);
        MemoryDeckBuilder.FlipOutcome match2 = engine.tapCard(3);
        assertEquals(MemoryDeckBuilder.FlipType.MATCH, match2.type);
        assertTrue(match2.solvedCleanly);
        assertTrue(match2.roundComplete);
        assertTrue(engine.isRoundComplete());
    }
}
