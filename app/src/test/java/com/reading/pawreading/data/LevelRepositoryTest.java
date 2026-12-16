package com.reading.pawreading.data;

import com.reading.pawreading.R;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.data.model.SyllableTrainTask;
import com.reading.pawreading.data.model.WordTask;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Модульні JVM-тести для {@link LevelRepository} та моделей завдань (Рівень 1).
 */
public class LevelRepositoryTest {

    private static String formatSyllables(String word) {
        List<int[]> spans = LevelRepository.computeUkrainianSyllableSpans(word);
        List<String> parts = new ArrayList<>();
        for (int[] sp : spans) {
            parts.add(word.substring(sp[0], sp[1] + 1));
        }
        return String.join("-", parts);
    }

    @Test
    public void vowelsAndPhonemesRecognizedAndEdgeCasesHandled() {
        String[] vowels = {"А", "О", "У", "І", "И", "Е", "Я", "Ї"};
        for (String v : vowels) {
            assertTrue("Голосна має розпізнаватися: " + v, LevelRepository.isVowel(v));
            assertNotEquals("Голосна не має падати на snd_pop: " + v,
                    R.raw.snd_pop, LevelRepository.getPhonemeSoundRes(v));
        }

        String[] sampleConsonants = {"М", "Б", "Д", "К", "Т", "Л", "Р", "С", "Ґ"};
        for (String c : sampleConsonants) {
            assertFalse("Приголосна не є голосною: " + c, LevelRepository.isVowel(c));
            assertNotEquals("Приголосна повинна мати власний звук: " + c,
                    R.raw.snd_pop, LevelRepository.getPhonemeSoundRes(c));
        }

        assertFalse("null не є голосною", LevelRepository.isVowel(null));
        assertFalse("Порожній рядок не є голосною", LevelRepository.isVowel(""));
        assertFalse("Невідомий символ не є голосною", LevelRepository.isVowel("?"));
        assertFalse("Склад із 2 літер не є голосною", LevelRepository.isVowel("МА"));

        assertEquals("null фонема -> snd_pop", R.raw.snd_pop, LevelRepository.getPhonemeSoundRes(null));
        assertEquals("Порожня фонема -> snd_pop", R.raw.snd_pop, LevelRepository.getPhonemeSoundRes(""));
        assertEquals("Невідомий символ -> snd_pop", R.raw.snd_pop, LevelRepository.getPhonemeSoundRes("?"));
    }

    @Test
    public void bukvarSyllableSpansCoverStandardClustersApostrophesAndEdges() {
        assertEquals("Односкладове слово", "КІТ", formatSyllables("КІТ"));
        assertEquals("Голосний склад на початку", "О-СА", formatSyllables("ОСА"));
        assertEquals("2 відкриті склади", "МА-МА", formatSyllables("МАМА"));
        assertEquals("Склад із Ї та закритим кінцем", "ПО-ЇЗД", formatSyllables("ПОЇЗД"));
        assertEquals("Початкова Ї", "Ї-ЖАК", formatSyllables("ЇЖАК"));
        assertEquals("2 склади із закритим кінцем", "БА-НАН", formatSyllables("БАНАН"));
        assertEquals("3 відкриті склади", "МА-ШИ-НА", formatSyllables("МАШИНА"));
        assertEquals("3 відкриті склади МО-ЛО-КО", "МО-ЛО-КО", formatSyllables("МОЛОКО"));
        assertEquals("Збіг шумний + сонорний БЛ іде до наступного складу",
                "Я-БЛУ-КО", formatSyllables("ЯБЛУКО"));
        assertEquals("v6.0: СОМ", "СОМ", formatSyllables("СОМ"));
        assertEquals("v6.0: ПОНІ", "ПО-НІ", formatSyllables("ПОНІ"));
        assertEquals("v6.0: ЛАМА", "ЛА-МА", formatSyllables("ЛАМА"));
        assertEquals("v6.0: ПУМА", "ПУ-МА", formatSyllables("ПУМА"));
        assertEquals("v6.0: ВОВК", "ВОВК", formatSyllables("ВОВК"));
        assertEquals("v6.0: БИЧОК", "БИ-ЧОК", formatSyllables("БИЧОК"));
        assertEquals("v6.0: КАЧКА", "КАЧ-КА", formatSyllables("КАЧКА"));
        assertEquals("v6.0: ГУСКА", "ГУС-КА", formatSyllables("ГУСКА"));
        assertEquals("v6.0: БІЛКА", "БІЛ-КА", formatSyllables("БІЛКА"));
        assertEquals("v6.0: ЗЕБРА (шумний Б + сонорний Р)", "ЗЕ-БРА", formatSyllables("ЗЕБРА"));
        assertEquals("v6.0: БРАТИК", "БРА-ТИК", formatSyllables("БРАТИК"));

        // Додаткові гілки: сонорний перший, два шумні, 3 приголосні, апостроф, граничні входи
        assertEquals("Сонорний на початку збігу лишається у попередньому складі", "БАН-КА", formatSyllables("БАНКА"));
        assertEquals("Два несонорні діляться між складами", "КАЗ-КА", formatSyllables("КАЗКА"));
        assertEquals("Збіг із 3 приголосних", "ОС-ТРІВ", formatSyllables("ОСТРІВ"));
        assertEquals("Апостроф після приголосної лишається з нею", "ОБ'-Я-ВА", formatSyllables("ОБ'ЯВА"));
        assertEquals("Апостроф на межі переноситься коректно", "А-'БА", formatSyllables("А'БА"));

        assertTrue("null -> порожній список дуг", LevelRepository.computeUkrainianSyllableSpans(null).isEmpty());
        assertTrue("Порожній рядок -> порожній список дуг", LevelRepository.computeUkrainianSyllableSpans("").isEmpty());
        assertEquals("1-літерне слово (голосна)", "А", formatSyllables("А"));
        assertEquals("1-літерне слово (приголосна)", "К", formatSyllables("К"));
        assertEquals("Слово без голосних лишається одним блоком", "БР", formatSyllables("БР"));
        assertEquals("Невідомі символи не падають", "123", formatSyllables("123"));
    }

    @Test
    public void readingChunksCoverSyllablesFallbackAndAllWordTasks() {
        List<LevelRepository.ReadingChunk> malyna = LevelRepository.computeWordReadingChunks("МАЛИНА");
        assertEquals("МАЛИНА має читатися як 3 склади [МА, ЛИ, НА]", 3, malyna.size());
        assertEquals("МА", malyna.get(0).text);
        assertEquals("ЛИ", malyna.get(1).text);
        assertEquals("НА", malyna.get(2).text);

        List<LevelRepository.ReadingChunk> kit = LevelRepository.computeWordReadingChunks("КІТ");
        assertEquals("КІТ має читатися як [КІ, Т]", 2, kit.size());
        assertEquals("КІ", kit.get(0).text);
        assertEquals("Т", kit.get(1).text);

        List<LevelRepository.ReadingChunk> banan = LevelRepository.computeWordReadingChunks("БАНАН");
        assertEquals("БАНАН має читатися як [БА, НА, Н]", 3, banan.size());
        assertEquals("БА", banan.get(0).text);
        assertEquals("НА", banan.get(1).text);
        assertEquals("Н", banan.get(2).text);

        // v6.0: перевірка складового читання нових слів
        List<LevelRepository.ReadingChunk> vovk = LevelRepository.computeWordReadingChunks("ВОВК");
        assertEquals(3, vovk.size());
        assertEquals("ВО", vovk.get(0).text);
        assertEquals("В", vovk.get(1).text);
        assertEquals("К", vovk.get(2).text);

        List<LevelRepository.ReadingChunk> bychok = LevelRepository.computeWordReadingChunks("БИЧОК");
        assertEquals(3, bychok.size());
        assertEquals("БИ", bychok.get(0).text);
        assertEquals(R.raw.snd_by, bychok.get(0).audioResId);
        assertEquals("ЧО", bychok.get(1).text);
        assertEquals(R.raw.snd_cho, bychok.get(1).audioResId);
        assertEquals("К", bychok.get(2).text);

        List<LevelRepository.ReadingChunk> kachka = LevelRepository.computeWordReadingChunks("КАЧКА");
        assertEquals(3, kachka.size());
        assertEquals("КА", kachka.get(0).text);
        assertEquals("Ч", kachka.get(1).text);
        assertEquals("КА", kachka.get(2).text);

        List<LevelRepository.ReadingChunk> huska = LevelRepository.computeWordReadingChunks("ГУСКА");
        assertEquals(3, huska.size());
        assertEquals("ГУ", huska.get(0).text);
        assertEquals(R.raw.snd_hu, huska.get(0).audioResId);
        assertEquals("С", huska.get(1).text);
        assertEquals("КА", huska.get(2).text);

        List<LevelRepository.ReadingChunk> bilka = LevelRepository.computeWordReadingChunks("БІЛКА");
        assertEquals(3, bilka.size());
        assertEquals("БІ", bilka.get(0).text);
        assertEquals(R.raw.snd_bi, bilka.get(0).audioResId);
        assertEquals("Л", bilka.get(1).text);
        assertEquals("КА", bilka.get(2).text);

        List<LevelRepository.ReadingChunk> zebra = LevelRepository.computeWordReadingChunks("ЗЕБРА");
        assertEquals(2, zebra.size());
        assertEquals("ЗЕ", zebra.get(0).text);
        assertEquals(R.raw.snd_ze, zebra.get(0).audioResId);
        assertEquals("БРА", zebra.get(1).text);
        assertEquals(R.raw.snd_bra, zebra.get(1).audioResId);

        List<LevelRepository.ReadingChunk> bratyk = LevelRepository.computeWordReadingChunks("БРАТИК");
        assertEquals(3, bratyk.size());
        assertEquals("БРА", bratyk.get(0).text);
        assertEquals(R.raw.snd_bra, bratyk.get(0).audioResId);
        assertEquals("ТИ", bratyk.get(1).text);
        assertEquals("К", bratyk.get(2).text);

        // Граничні та fallback-гілки computeWordReadingChunks
        assertTrue("null повертає порожні блоки",
                LevelRepository.computeWordReadingChunks(null).isEmpty());
        assertTrue("Порожній рядок повертає порожні блоки",
                LevelRepository.computeWordReadingChunks("").isEmpty());

        List<LevelRepository.ReadingChunk> single = LevelRepository.computeWordReadingChunks("О");
        assertEquals(1, single.size());
        assertEquals("О", single.get(0).text);
        assertEquals(R.raw.snd_o, single.get(0).audioResId);

        List<LevelRepository.ReadingChunk> unknownSingle = LevelRepository.computeWordReadingChunks("?");
        assertEquals(1, unknownSingle.size());
        assertEquals(R.raw.snd_pop, unknownSingle.get(0).audioResId);

        // 2-літерний склад без запису в SYLLABLE_MAP -> побуквений fallback
        List<LevelRepository.ReadingChunk> unknownPair = LevelRepository.computeWordReadingChunks("ШО");
        assertEquals(2, unknownPair.size());
        assertEquals("Ш", unknownPair.get(0).text);
        assertEquals("О", unknownPair.get(1).text);

        // 3+-літерний склад без префікса у SYLLABLE_MAP ("ЇЗД" у ПОЇЗД) -> побуквений fallback
        List<LevelRepository.ReadingChunk> train = LevelRepository.computeWordReadingChunks("ПОЇЗД");
        assertEquals(4, train.size());
        assertEquals("ПО", train.get(0).text);
        assertEquals("Ї", train.get(1).text);
        assertEquals("З", train.get(2).text);
        assertEquals("Д", train.get(3).text);

        for (WordTask task : LevelRepository.getAllWordTasks()) {
            String w = task.getTargetWord();
            List<LevelRepository.ReadingChunk> chunks = LevelRepository.computeWordReadingChunks(w);
            assertFalse("Непорожні складові блоки для " + w, chunks.isEmpty());
            int expectedStart = 0;
            for (LevelRepository.ReadingChunk c : chunks) {
                assertEquals("Неперервність індексів для " + w, expectedStart, c.startIdx);
                assertTrue("Валідний аудіоресурс для " + c.text + " у " + w,
                        c.audioResId != 0 && c.audioResId != R.raw.snd_pop);
                expectedStart = c.endIdx + 1;
            }
            assertEquals("Повне покриття слова " + w, w.length(), expectedStart);
        }
    }

    @Test
    public void allWordTasksHaveUniqueWordsValidThemesPhonemesAndPools() {
        List<WordTask> all = LevelRepository.getAllWordTasks();
        assertTrue("Має бути щонайменше 28 слів у репозиторії", all.size() >= 28);

        Set<String> validThemeIds = new HashSet<>();
        for (LevelRepository.ThemeInfo ti : LevelRepository.getThemes()) {
            assertFalse(ti.id.isEmpty());
            assertFalse(ti.icon.isEmpty());
            assertFalse(ti.title.isEmpty());
            validThemeIds.add(ti.id);
        }

        Set<String> seenWords = new HashSet<>();
        for (WordTask task : all) {
            String word = task.getTargetWord();
            assertTrue("Дублікат слова в LevelRepository: " + word, seenWords.add(word));
            assertTrue("Некоректний imageResId для " + word, task.getImageResId() > 0);
            assertTrue("Некоректний wordAudioResId для " + word, task.getWordAudioResId() > 0);
            assertTrue("Невідома тема " + task.getThemeId() + " для " + word,
                    validThemeIds.contains(task.getThemeId()));
            assertFalse("Непорожній revivalAnim для " + word, task.getRevivalAnim().isEmpty());

            for (int i = 0; i < word.length(); i++) {
                String ch = String.valueOf(word.charAt(i));
                assertNotEquals("Відсутня фонема для літери '" + ch + "' у слові " + word,
                        R.raw.snd_pop, LevelRepository.getPhonemeSoundRes(ch));
            }
            String dist = task.getDistractorLetter();
            if (dist != null && !dist.isEmpty()) {
                assertNotEquals("Відсутня фонема для дистрактора '" + dist + "' у слові " + word,
                        R.raw.snd_pop, LevelRepository.getPhonemeSoundRes(dist));
            }

            List<String> pool = task.buildShuffledLettersPool();
            int expectedLen = word.length() + (dist != null && !dist.isEmpty() ? 1 : 0);
            assertEquals("Довжина пулу літер для " + word, expectedLen, pool.size());

            Map<String, Integer> expectedCounts = new HashMap<>();
            for (int i = 0; i < word.length(); i++) {
                String ch = String.valueOf(word.charAt(i));
                expectedCounts.put(ch, expectedCounts.getOrDefault(ch, 0) + 1);
            }
            if (dist != null && !dist.isEmpty()) {
                expectedCounts.put(dist, expectedCounts.getOrDefault(dist, 0) + 1);
            }
            Map<String, Integer> actualCounts = new HashMap<>();
            for (String ch : pool) {
                actualCounts.put(ch, actualCounts.getOrDefault(ch, 0) + 1);
            }
            assertEquals("Мультимножина літер пулу для " + word, expectedCounts, actualCounts);
        }

        // Перевірка 5-аргументного конструктора, fallback-полів і пулів без дистрактора у WordTask
        WordTask legacyTask = new WordTask(1, "КІТ", null, R.drawable.img_cat, R.raw.word_kit);
        assertEquals("animals", legacyTask.getThemeId());
        assertEquals("BOUNCE_JOY", legacyTask.getRevivalAnim());
        assertEquals(3, legacyTask.buildShuffledLettersPool().size());

        WordTask emptyDistTask = new WordTask(2, "МАМА", "", R.drawable.img_mom, R.raw.word_mama, null, null);
        assertEquals("animals", emptyDistTask.getThemeId());
        assertEquals("BOUNCE_JOY", emptyDistTask.getRevivalAnim());
        assertEquals(4, emptyDistTask.buildShuffledLettersPool().size());
    }

    @Test
    public void wordsForRoundAndThemeAndRoundMetadataAndSyllableSoundRes() {
        int roundCount = LevelRepository.getRoundCount();
        assertTrue("Очікується щонайменше 5 раундів", roundCount >= 5);

        int totalAcrossRounds = 0;
        for (int r = 1; r <= roundCount; r++) {
            List<WordTask> roundWords = LevelRepository.getWordsForRound(r);
            assertFalse("Раунд " + r + " не має бути порожнім", roundWords.isEmpty());
            for (WordTask t : roundWords) {
                assertEquals("Слово має належати раунду " + r, r, t.getRoundNumber());
            }
            totalAcrossRounds += roundWords.size();

            String title = LevelRepository.getRoundTitle(r);
            assertTrue("Заголовок раунду " + r, title.startsWith("Раунд " + r) && title.contains("•"));
            String pill = LevelRepository.getRoundPillLabel(r);
            assertTrue("Пілюля раунду " + r, pill.startsWith(r + " "));
        }
        assertEquals("Сума слів по всіх раундах дорівнює getAllWordTasks()",
                LevelRepository.getAllWordTasks().size(), totalAcrossRounds);

        assertTrue("Невалідний раунд 0 -> порожній список", LevelRepository.getWordsForRound(0).isEmpty());
        assertTrue("Невалідний раунд -1 -> порожній список", LevelRepository.getWordsForRound(-1).isEmpty());
        assertTrue("Невалідний раунд 99 -> порожній список", LevelRepository.getWordsForRound(99).isEmpty());
        assertEquals("Fallback-заголовок", "Раунд 99", LevelRepository.getRoundTitle(99));
        assertEquals("Fallback-пілюля", "99 ⭐", LevelRepository.getRoundPillLabel(99));

        // getWordsForTheme: усі теми, null, "all", невідома тема
        int totalAcrossThemes = 0;
        for (LevelRepository.ThemeInfo theme : LevelRepository.getThemes()) {
            List<WordTask> themeWords = LevelRepository.getWordsForTheme(theme.id);
            assertFalse("Тема " + theme.id + " не має бути порожньою", themeWords.isEmpty());
            for (WordTask t : themeWords) {
                assertEquals("Слово має належати темі " + theme.id, theme.id, t.getThemeId());
            }
            totalAcrossThemes += themeWords.size();
        }
        assertEquals("Сума слів по всіх темах дорівнює getAllWordTasks()",
                LevelRepository.getAllWordTasks().size(), totalAcrossThemes);
        assertEquals("getWordsForTheme(null) повертає всі слова",
                LevelRepository.getAllWordTasks().size(), LevelRepository.getWordsForTheme(null).size());
        assertEquals("getWordsForTheme(\"all\") повертає всі слова",
                LevelRepository.getAllWordTasks().size(), LevelRepository.getWordsForTheme("all").size());
        assertTrue("Невідома тема повертає порожній список",
                LevelRepository.getWordsForTheme("unknown_theme").isEmpty());

        // getSyllableSoundRes: існуючі склади, null та невідомий склад
        assertEquals(R.raw.snd_ma, LevelRepository.getSyllableSoundRes("МА"));
        assertEquals(R.raw.snd_ki, LevelRepository.getSyllableSoundRes("КІ"));
        assertEquals(R.raw.snd_ga, LevelRepository.getSyllableSoundRes("ҐА"));
        assertEquals(R.raw.snd_tsia, LevelRepository.getSyllableSoundRes("ЦЯ"));
        assertEquals(R.raw.snd_by, LevelRepository.getSyllableSoundRes("БИ"));
        assertEquals(R.raw.snd_cho, LevelRepository.getSyllableSoundRes("ЧО"));
        assertEquals(R.raw.snd_pu, LevelRepository.getSyllableSoundRes("ПУ"));
        assertEquals(R.raw.snd_hu, LevelRepository.getSyllableSoundRes("ГУ"));
        assertEquals(R.raw.snd_bi, LevelRepository.getSyllableSoundRes("БІ"));
        assertEquals(R.raw.snd_ze, LevelRepository.getSyllableSoundRes("ЗЕ"));
        assertEquals(R.raw.snd_bra, LevelRepository.getSyllableSoundRes("БРА"));
        assertEquals(0, LevelRepository.getSyllableSoundRes(null));
        assertEquals(0, LevelRepository.getSyllableSoundRes(""));
        assertEquals(0, LevelRepository.getSyllableSoundRes("ZZ"));
    }

    @Test
    public void syllableBridgeBalloonAndTrainTasksAreValidAndUnique() {
        List<SyllableTask> bridgeTasks = LevelRepository.getSyllableTasks();
        assertTrue("Має бути щонайменше 8 завдань містка", bridgeTasks.size() >= 8);
        for (SyllableTask t : bridgeTasks) {
            assertEquals("Злиття приголосної та голосної у SyllableTask",
                    t.getConsonant() + t.getVowel(), t.getResultSyllable());
            assertNotEquals("Дистрактор на острові має відрізнятися від цільової голосної",
                    t.getVowel(), t.getDistractorVowel());
            assertTrue(t.getSoundConsonantLoopRes() > 0);
            assertTrue(t.getSoundVowelRes() > 0);
            assertTrue(t.getSoundResultRes() > 0);
            assertTrue(t.getDistractorAudioRes() > 0);
            assertFalse(t.getExampleWord().isEmpty());
            assertTrue(t.getExampleImageRes() > 0);
            assertTrue(t.getExampleWordAudioRes() > 0);
        }

        List<BalloonTask> balloons = LevelRepository.getBalloonTasks();
        assertTrue("Має бути щонайменше 12 завдань кульок", balloons.size() >= 12);
        for (BalloonTask b : balloons) {
            assertTrue(b.getTargetAudioResId() > 0);
            List<BalloonTask.BalloonChoice> choices = b.getShuffledChoices();
            assertEquals("3 кульки у виборі", 3, choices.size());
            int correctCount = 0;
            Set<String> texts = new HashSet<>();
            for (BalloonTask.BalloonChoice c : choices) {
                texts.add(c.getText());
                assertTrue(c.getAudioResId() > 0);
                if (c.isCorrect()) {
                    correctCount++;
                    assertEquals("Правильна кулька відповідає цілі", b.getTargetText(), c.getText());
                }
            }
            assertEquals("Рівно 1 правильна кулька", 1, correctCount);
            assertEquals("Усі 3 кульки мають різні написи", 3, texts.size());
        }

        List<SyllableTrainTask> trains = LevelRepository.getTrainTasks();
        assertTrue("Має бути щонайменше 11 завдань потяга", trains.size() >= 11);
        for (SyllableTrainTask tr : trains) {
            assertEquals("Склади потяга складають повне слово",
                    tr.getFirstSyllable() + tr.getSecondSyllable(), tr.getFullWord());
            assertTrue(tr.getFirstSyllableAudioRes() > 0);
            assertTrue(tr.getSecondSyllableAudioRes() > 0);
            assertTrue(tr.getImageResId() > 0);
            assertTrue(tr.getWordAudioResId() > 0);
            List<SyllableTrainTask.WagonOption> wagons = tr.getShuffledWagons();
            assertEquals("3 вагончики у депо", 3, wagons.size());
            int correctWagons = 0;
            Set<String> syls = new HashSet<>();
            for (SyllableTrainTask.WagonOption w : wagons) {
                syls.add(w.getSyllable());
                assertTrue(w.getAudioResId() > 0);
                if (w.isCorrect()) {
                    correctWagons++;
                }
            }
            assertEquals("Рівно 1 правильний вагончик", 1, correctWagons);
            assertEquals("Усі 3 вагончики у депо унікальні", 3, syls.size());
        }
    }
}
