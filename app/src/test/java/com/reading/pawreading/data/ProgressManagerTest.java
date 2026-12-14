package com.reading.pawreading.data;

import com.reading.pawreading.data.model.WordTask;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Модульні JVM-тести для {@link ProgressManager} (Рівень 1):
 * зірочки, BubbleParty, серії успіхів, наліпки, колекції, статистика з Collator("uk-UA") та захист раундів.
 */
public class ProgressManagerTest {

    static final class InMemoryKeyValueStore implements KeyValueStore {
        private final Map<String, Object> data = new HashMap<>();

        @Override
        public int getInt(String key, int defaultValue) {
            Object v = data.get(key);
            return v instanceof Integer ? (Integer) v : defaultValue;
        }

        @Override
        public void putInt(String key, int value) {
            data.put(key, value);
        }

        @Override
        public boolean getBoolean(String key, boolean defaultValue) {
            Object v = data.get(key);
            return v instanceof Boolean ? (Boolean) v : defaultValue;
        }

        @Override
        public void putBoolean(String key, boolean value) {
            data.put(key, value);
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key) {
            Object v = data.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : new HashSet<>();
        }

        @Override
        public void putStringSet(String key, Set<String> values) {
            data.put(key, values == null ? new HashSet<>() : new HashSet<>(values));
        }

        @Override
        public void clear() {
            data.clear();
        }
    }

    private InMemoryKeyValueStore store;
    private ProgressManager pm;

    @Before
    public void setUp() {
        store = new InMemoryKeyValueStore();
        pm = new ProgressManager(store);
    }

    @Test
    public void starsAndBubblePartyMilestones() {
        assertEquals("Початкові зірки = 0", 0, pm.getStars());
        assertFalse("0 зірок не запускають BubbleParty", pm.isBubblePartyMilestone(0));
        assertFalse("Негативні зірки не запускають BubbleParty", pm.isBubblePartyMilestone(-5));

        for (int i = 1; i <= 10; i++) {
            assertEquals("Нарахування зірки #" + i, i, pm.addStar());
            boolean expectedMilestone = (i == 5 || i == 10);
            assertEquals("Перевірка BubbleParty для " + i + " зірок",
                    expectedMilestone, pm.isBubblePartyMilestone(i));
        }
        assertEquals(10, pm.getStars());
    }

    @Test
    public void streaksBestStreakAndSilentResetOnMistake() {
        assertEquals("Початкова серія = 0", 0, pm.getCurrentStreak());
        assertEquals("Початковий рекорд серії = 0", 0, pm.getBestStreak());
        assertFalse("0 поспіль — без салюту серії", pm.isStreakMilestone());

        pm.addStar();
        pm.recordAttemptResult("КІТ", true);
        pm.recordAttemptResult("ПЕС", true);
        assertFalse("2 поспіль — ще не салют серії", pm.isStreakMilestone());

        pm.recordAttemptResult("ЛЕВ", true);
        assertEquals("Серія = 3", 3, pm.getCurrentStreak());
        assertEquals("Рекорд серії = 3", 3, pm.getBestStreak());
        assertTrue("3 поспіль активують салют серії", pm.isStreakMilestone());

        // Помилка тихо скидає currentStreak, але НЕ bestStreak і НЕ зірочки
        pm.recordAttemptResult("РИБА", false);
        assertEquals("Тихе скидання поточної серії", 0, pm.getCurrentStreak());
        assertEquals("Рекорд серії зберігається", 3, pm.getBestStreak());
        assertEquals("Зірочки ніколи не згорають при помилці", 1, pm.getStars());

        // Коротша серія не перезаписує рекорд, а довша — оновлює
        pm.recordAttemptResult("МАМА", true);
        assertEquals(1, pm.getCurrentStreak());
        assertEquals(3, pm.getBestStreak());

        pm.recordAttemptResult("ТАТО", true);
        pm.recordAttemptResult("СОВА", true);
        pm.recordAttemptResult("ЖАБА", true);
        assertEquals(4, pm.getCurrentStreak());
        assertEquals(4, pm.getBestStreak());
        assertFalse("4 поспіль — не кратне 3", pm.isStreakMilestone());
    }

    @Test
    public void wordStickersAndThemeCompletionProgress() {
        assertEquals(0, pm.getUnlockedWordsCount());
        assertFalse(pm.isWordUnlocked("НІС"));
        assertFalse("Невідома тема ніколи не є завершеною", pm.isThemeCompleted("unknown_theme"));
        assertEquals(0, pm.getUnlockedWordsCountForTheme("unknown_theme"));

        List<WordTask> bodyWords = LevelRepository.getWordsForTheme("body_tosia");
        assertTrue("Тема body_tosia має містити щонайменше 2 слова", bodyWords.size() >= 2);

        // Часткове відкриття теми + ідемпотентність повторного відкриття того ж слова
        String firstWord = bodyWords.get(0).getTargetWord();
        pm.unlockWordSticker(firstWord);
        pm.unlockWordSticker(firstWord);
        assertTrue(pm.isWordUnlocked(firstWord));
        assertEquals(1, pm.getUnlockedWordsCount());
        assertEquals(1, pm.getUnlockedWordsCountForTheme("body_tosia"));
        assertFalse("Частково відкрита тема ще не завершена", pm.isThemeCompleted("body_tosia"));

        // Повне відкриття теми
        for (WordTask t : bodyWords) {
            pm.unlockWordSticker(t.getTargetWord());
        }
        assertEquals(bodyWords.size(), pm.getUnlockedWordsCount());
        assertEquals(bodyWords.size(), pm.getUnlockedWordsCountForTheme("body_tosia"));
        assertTrue("Повністю відкрита тема позначена завершеною", pm.isThemeCompleted("body_tosia"));
        assertFalse("Інші теми лишаються незавершеними", pm.isThemeCompleted("animals"));
    }

    @Test
    public void masteredAndPracticeTransitionsAndUkrainianCollatorSorting() {
        assertTrue(pm.getMasteredItems().isEmpty());
        assertTrue(pm.getPracticeItems().isEmpty());

        // Помилки додають слова до списку повторення (practice)
        // Використовуємо ГАВА/ҐАВА (ідентичний хвіст) + ДІМ/ЕКРАН/ЄНОТ/ИРІЙ/ІНДИК/ЇЖАК,
        // щоб перевірити саме Collator("uk-UA"), а не UTF-16 порядок кодів (де Є/І/Ї < А, а Ґ > Я).
        List<String> practiceSeed = Arrays.asList("ЇЖАК", "ҐАВА", "ЄНОТ", "ІНДИК", "ГАВА", "ЕКРАН", "ИРІЙ", "АБЕТКА", "ДІМ");
        for (String w : practiceSeed) {
            pm.recordAttemptResult(w, false);
        }
        assertTrue(pm.getMasteredItems().isEmpty());
        assertEquals(
                "Українське алфавітне сортування Collator(uk-UA) у practice",
                Arrays.asList("АБЕТКА", "ГАВА", "ҐАВА", "ДІМ", "ЕКРАН", "ЄНОТ", "ИРІЙ", "ІНДИК", "ЇЖАК"),
                pm.getPracticeItems()
        );

        // Успішна спроба переводить слова з practice у mastered
        pm.recordAttemptResult("ЇЖАК", true);
        pm.recordAttemptResult("ҐАВА", true);
        pm.recordAttemptResult("ЄНОТ", true);
        pm.recordAttemptResult("ІНДИК", true);

        assertEquals(
                "Українське алфавітне сортування Collator(uk-UA) у mastered",
                Arrays.asList("ҐАВА", "ЄНОТ", "ІНДИК", "ЇЖАК"),
                pm.getMasteredItems()
        );
        assertEquals(
                "Опановані слова зникають зі списку practice",
                Arrays.asList("АБЕТКА", "ГАВА", "ДІМ", "ЕКРАН", "ИРІЙ"),
                pm.getPracticeItems()
        );

        // Подальша помилка на вже опанованому слові НЕ повертає його в practice
        pm.recordAttemptResult("ЇЖАК", false);
        assertTrue("ЇЖАК лишається у mastered", pm.getMasteredItems().contains("ЇЖАК"));
        assertFalse("ЇЖАК не регресує назад у practice", pm.getPracticeItems().contains("ЇЖАК"));
    }

    @Test
    public void roundEnableDisableLastRoundGuardAndFallback() {
        int maxRound = LevelRepository.getRoundCount();
        for (int r = 1; r <= maxRound; r++) {
            assertTrue("За замовчуванням раунд " + r + " активний", pm.isRoundEnabled(r));
        }
        assertEquals(1, pm.getFirstEnabledRound());

        assertTrue(pm.setRoundEnabled(1, false));
        assertFalse(pm.isRoundEnabled(1));
        assertEquals(2, pm.getFirstEnabledRound());

        assertTrue("Повторне увімкнення раунду завжди дозволено", pm.setRoundEnabled(1, true));
        assertTrue(pm.isRoundEnabled(1));
        assertEquals(1, pm.getFirstEnabledRound());

        // Захист від вимкнення останнього активного раунду
        for (int r = 1; r < maxRound; r++) {
            assertTrue("Дозволено вимкнути раунд " + r, pm.setRoundEnabled(r, false));
        }
        assertFalse("Блокування вимкнення останнього активного раунду", pm.setRoundEnabled(maxRound, false));
        assertTrue("Останній раунд лишається активним", pm.isRoundEnabled(maxRound));
        assertEquals("Перший активний раунд = останній", maxRound, pm.getFirstEnabledRound());

        // Захисний fallback, якщо в сховищі всі раунди вимкнені напряму
        for (int r = 1; r <= maxRound; r++) {
            store.putBoolean("round_enabled_" + r, false);
        }
        assertEquals("Fallback getFirstEnabledRound() повертає 1", 1, pm.getFirstEnabledRound());
    }

    @Test
    public void resetAllProgressClearsAllState() {
        pm.addStar();
        pm.addStar();
        pm.recordAttemptResult("КІТ", true);
        pm.recordAttemptResult("СОВА", false);
        pm.unlockWordSticker("КІТ");
        pm.setRoundEnabled(1, false);

        pm.resetAllProgress();

        assertEquals(0, pm.getStars());
        assertEquals(0, pm.getCurrentStreak());
        assertEquals(0, pm.getBestStreak());
        assertEquals(0, pm.getUnlockedWordsCount());
        assertFalse(pm.isWordUnlocked("КІТ"));
        assertTrue(pm.getMasteredItems().isEmpty());
        assertTrue(pm.getPracticeItems().isEmpty());
        assertTrue(pm.isRoundEnabled(1));
        assertEquals(1, pm.getFirstEnabledRound());
    }
}
