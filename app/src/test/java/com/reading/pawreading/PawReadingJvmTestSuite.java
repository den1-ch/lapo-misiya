package com.reading.pawreading;

import com.reading.pawreading.data.FamilyPhotoStore;
import com.reading.pawreading.data.KeyValueStore;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.ProgressManager;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.data.model.SyllableTrainTask;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ports.FeedbackPorts;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Набір характеристичних та інваріантних JVM Unit-тестів для Android Java 17:
 * перевіряє LevelRepository, алгоритм складових дуг Букваря, моделі завдань, ProgressManager та порти.
 */
public final class PawReadingJvmTestSuite {

    private static int passedTests = 0;

    public static void main(String[] args) {
        testVowelsAndPhonemes();
        testBukvarSyllableSpansEngine();
        testSyllableReadingChunks();
        testAllWordTasksPhonemeCoverageAndPools();
        testSyllableBridgeTasks();
        testBalloonAndTrainTasksUniqueness();
        testProgressManagerParityStreaksAndLastRoundGuard();
        testFeedbackPortsAndGameSessionRules();
        testSequenceCancelTrackerAndRoundTransitionGate();
        testFamilyPhotoStoreKeysGeometryAndLifecycle();

        System.out.println("✅ Android Java 17 JVM Tests: " + passedTests + " тест-кейсів успішно пройдено!");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("ASSERTION FAILED: " + message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " (очікувалось=" + expected + ", отримано=" + actual + ")");
        }
    }

    private static String formatSyllables(String word) {
        List<int[]> spans = LevelRepository.computeUkrainianSyllableSpans(word);
        List<String> parts = new ArrayList<>();
        for (int[] sp : spans) {
            parts.add(word.substring(sp[0], sp[1] + 1));
        }
        return String.join("-", parts);
    }

    private static void testVowelsAndPhonemes() {
        String[] vowels = {"А", "О", "У", "І", "И", "Е", "Я", "Ї"};
        for (String v : vowels) {
            assertTrue(LevelRepository.isVowel(v), "Голосна має розпізнаватися: " + v);
            assertTrue(LevelRepository.getPhonemeSoundRes(v) != R.raw.snd_pop, "Голосна не має падати на snd_pop: " + v);
        }
        String[] sampleConsonants = {"М", "Б", "Д", "К", "Т", "Л", "Р", "С", "Ґ"};
        for (String c : sampleConsonants) {
            assertTrue(!LevelRepository.isVowel(c), "Приголосна не є голосною: " + c);
            assertTrue(LevelRepository.getPhonemeSoundRes(c) != R.raw.snd_pop, "Приголосна повинна мати власний звук: " + c);
        }
        assertTrue(!LevelRepository.isVowel(null), "null не є голосною");
        passedTests++;
    }

    private static void testBukvarSyllableSpansEngine() {
        assertEquals("КІТ", formatSyllables("КІТ"), "Односкладове слово");
        assertEquals("О-СА", formatSyllables("ОСА"), "Голосний склад на початку");
        assertEquals("МА-МА", formatSyllables("МАМА"), "2 відкриті склади");
        assertEquals("ПО-ЇЗД", formatSyllables("ПОЇЗД"), "Склад із Ї та закритим кінцем");
        assertEquals("Ї-ЖАК", formatSyllables("ЇЖАК"), "Початкова Ї");
        assertEquals("БА-НАН", formatSyllables("БАНАН"), "2 склади із закритим кінцем");
        assertEquals("МА-ШИ-НА", formatSyllables("МАШИНА"), "3 відкриті склади");
        assertEquals("МО-ЛО-КО", formatSyllables("МОЛОКО"), "3 відкриті склади МО-ЛО-КО");
        assertEquals("Я-БЛУ-КО", formatSyllables("ЯБЛУКО"), "Збіг шумний + сонорний БЛ іде до наступного складу");
        passedTests++;
    }

    private static void testAllWordTasksPhonemeCoverageAndPools() {
        List<WordTask> all = LevelRepository.getAllWordTasks();
        assertTrue(all.size() >= 28, "Має бути щонайменше 28 слів у репозиторії");

        Set<String> validThemeIds = new HashSet<>();
        for (LevelRepository.ThemeInfo ti : LevelRepository.getThemes()) {
            validThemeIds.add(ti.id);
        }

        Set<String> seenWords = new HashSet<>();
        for (WordTask task : all) {
            String word = task.getTargetWord();
            assertTrue(seenWords.add(word), "Дублікат слова в LevelRepository: " + word);
            assertTrue(task.getImageResId() > 0, "Некоректний imageResId для " + word);
            assertTrue(task.getWordAudioResId() > 0, "Некоректний wordAudioResId для " + word);
            assertTrue(validThemeIds.contains(task.getThemeId()), "Невідома тема " + task.getThemeId() + " для " + word);

            for (int i = 0; i < word.length(); i++) {
                String ch = String.valueOf(word.charAt(i));
                int soundId = LevelRepository.getPhonemeSoundRes(ch);
                assertTrue(soundId != R.raw.snd_pop, "Відсутня фонема для літери '" + ch + "' у слові " + word);
            }
            String dist = task.getDistractorLetter();
            if (dist != null && !dist.isEmpty()) {
                assertTrue(
                        LevelRepository.getPhonemeSoundRes(dist) != R.raw.snd_pop,
                        "Відсутня фонема для дистрактора '" + dist + "' у слові " + word
                );
            }

            List<String> pool = task.buildShuffledLettersPool();
            int expectedLen = word.length() + (dist != null && !dist.isEmpty() ? 1 : 0);
            assertEquals(expectedLen, pool.size(), "Довжина пулу літер для " + word);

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
            assertEquals(expectedCounts, actualCounts, "Мультимножина літер пулу для " + word);
        }
        passedTests++;
    }

    private static void testSyllableReadingChunks() {
        List<LevelRepository.ReadingChunk> malyna = LevelRepository.computeWordReadingChunks("МАЛИНА");
        assertEquals(3, malyna.size(), "МАЛИНА має читатися як 3 склади [МА, ЛИ, НА], а не 6 літер");
        assertEquals("МА", malyna.get(0).text, "1-й склад МАЛИНА");
        assertEquals("ЛИ", malyna.get(1).text, "2-й склад МАЛИНА");
        assertEquals("НА", malyna.get(2).text, "3-й склад МАЛИНА");

        List<LevelRepository.ReadingChunk> kit = LevelRepository.computeWordReadingChunks("КІТ");
        assertEquals(2, kit.size(), "КІТ має читатися як [КІ, Т]");
        assertEquals("КІ", kit.get(0).text, "1-й блок КІТ");
        assertEquals("Т", kit.get(1).text, "2-й блок КІТ");

        List<LevelRepository.ReadingChunk> banan = LevelRepository.computeWordReadingChunks("БАНАН");
        assertEquals(3, banan.size(), "БАНАН має читатися як [БА, НА, Н]");
        assertEquals("БА", banan.get(0).text, "1-й блок БАНАН");
        assertEquals("НА", banan.get(1).text, "2-й блок БАНАН");
        assertEquals("Н", banan.get(2).text, "3-й блок БАНАН");

        for (WordTask task : LevelRepository.getAllWordTasks()) {
            String w = task.getTargetWord();
            List<LevelRepository.ReadingChunk> chunks = LevelRepository.computeWordReadingChunks(w);
            assertTrue(!chunks.isEmpty(), "Непорожні складові блоки для " + w);
            int expectedStart = 0;
            for (LevelRepository.ReadingChunk c : chunks) {
                assertEquals(expectedStart, c.startIdx, "Неперервність індексів для " + w);
                assertTrue(c.audioResId != 0 && c.audioResId != R.raw.snd_pop, "Валідний аудіоресурс для " + c.text + " у " + w);
                expectedStart = c.endIdx + 1;
            }
            assertEquals(w.length(), expectedStart, "Повне покриття слова " + w);
        }
        passedTests++;
    }

    private static void testSyllableBridgeTasks() {
        List<SyllableTask> tasks = LevelRepository.getSyllableTasks();
        assertTrue(tasks.size() >= 8, "Має бути щонайменше 8 завдань містка");
        for (SyllableTask t : tasks) {
            assertEquals(
                    t.getConsonant() + t.getVowel(),
                    t.getResultSyllable(),
                    "Злиття приголосної та голосної у SyllableTask"
            );
            assertTrue(!t.getVowel().equals(t.getDistractorVowel()), "Дистрактор на острові має відрізнятися від цільової голосної");
        }
        passedTests++;
    }

    private static void testBalloonAndTrainTasksUniqueness() {
        List<BalloonTask> balloons = LevelRepository.getBalloonTasks();
        assertTrue(balloons.size() >= 12, "Має бути щонайменше 12 завдань кульок");
        for (BalloonTask b : balloons) {
            List<BalloonTask.BalloonChoice> choices = b.getShuffledChoices();
            assertEquals(3, choices.size(), "3 кульки у виборі");
            int correctCount = 0;
            Set<String> texts = new HashSet<>();
            for (BalloonTask.BalloonChoice c : choices) {
                texts.add(c.getText());
                if (c.isCorrect()) {
                    correctCount++;
                    assertEquals(b.getTargetText(), c.getText(), "Правильна кулька відповідає цілі");
                }
            }
            assertEquals(1, correctCount, "Рівно 1 правильна кулька");
            assertEquals(3, texts.size(), "Усі 3 кульки мають різні написи");
        }

        List<SyllableTrainTask> trains = LevelRepository.getTrainTasks();
        assertTrue(trains.size() >= 11, "Має бути щонайменше 11 завдань потяга");
        for (SyllableTrainTask tr : trains) {
            assertEquals(
                    tr.getFirstSyllable() + tr.getSecondSyllable(),
                    tr.getFullWord(),
                    "Склади потяга складають повне слово"
            );
            List<SyllableTrainTask.WagonOption> wagons = tr.getShuffledWagons();
            assertEquals(3, wagons.size(), "3 вагончики у депо");
            int correctWagons = 0;
            Set<String> syls = new HashSet<>();
            for (SyllableTrainTask.WagonOption w : wagons) {
                syls.add(w.getSyllable());
                if (w.isCorrect()) correctWagons++;
            }
            assertEquals(1, correctWagons, "Рівно 1 правильний вагончик");
            assertEquals(3, syls.size(), "Усі 3 вагончики у депо унікальні");
        }
        passedTests++;
    }

    private static final class InMemoryKeyValueStore implements KeyValueStore {
        private final Map<String, Object> data = new HashMap<>();

        @Override public int getInt(String key, int defaultValue) {
            Object v = data.get(key);
            return v instanceof Integer ? (Integer) v : defaultValue;
        }
        @Override public void putInt(String key, int value) { data.put(key, value); }
        @Override public boolean getBoolean(String key, boolean defaultValue) {
            Object v = data.get(key);
            return v instanceof Boolean ? (Boolean) v : defaultValue;
        }
        @Override public void putBoolean(String key, boolean value) { data.put(key, value); }
        @Override @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key) {
            Object v = data.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : new HashSet<>();
        }
        @Override public void putStringSet(String key, Set<String> values) {
            data.put(key, values == null ? new HashSet<>() : new HashSet<>(values));
        }
        @Override public void clear() { data.clear(); }
    }

    private static void testProgressManagerParityStreaksAndLastRoundGuard() {
        ProgressManager pm = new ProgressManager(new InMemoryKeyValueStore());
        pm.resetAllProgress();

        assertEquals(0, pm.getStars(), "Початкові зірки = 0");
        for (int i = 1; i <= 5; i++) {
            assertEquals(i, pm.addStar(), "Нарахування зірки #" + i);
        }
        assertTrue(pm.isBubblePartyMilestone(5), "5 зірок запускають BubbleParty");

        // Перевірка серій успіхів (Streaks)
        assertEquals(0, pm.getCurrentStreak(), "Початкова серія = 0");
        pm.recordAttemptResult("КІТ", true);
        pm.recordAttemptResult("ПЕС", true);
        assertTrue(!pm.isStreakMilestone(), "2 поспіль — ще не салют серії");
        pm.recordAttemptResult("ЛЕВ", true);
        assertEquals(3, pm.getCurrentStreak(), "Серія = 3");
        assertEquals(3, pm.getBestStreak(), "Рекорд серії = 3");
        assertTrue(pm.isStreakMilestone(), "3 поспіль активують салют серії!");

        // Помилка тихо скидає currentStreak, але НЕ bestStreak і НЕ зірочки
        pm.recordAttemptResult("РИБА", false);
        assertEquals(0, pm.getCurrentStreak(), "Тихе скидання поточної серії");
        assertEquals(3, pm.getBestStreak(), "Рекорд серії зберігається");
        assertEquals(5, pm.getStars(), "Зірочки ніколи не згорають при помилці");

        // Захист від вимкнення останнього активного раунду на Android (паритет з iPadOS!)
        int maxRound = LevelRepository.getRoundCount();
        for (int r = 1; r < maxRound; r++) {
            assertTrue(pm.setRoundEnabled(r, false), "Дозволено вимкнути раунд " + r);
        }
        assertTrue(!pm.setRoundEnabled(maxRound, false), "Блокування вимкнення останнього активного раунду!");
        assertEquals(maxRound, pm.getFirstEnabledRound(), "Останній раунд лишається активним");

        pm.resetAllProgress();
        passedTests++;
    }

    private static void testFeedbackPortsAndGameSessionRules() {
        assertTrue(!FeedbackPorts.GameSessionRules.shouldActivateSmartHint(0, false), "0 помилок — без підказки");
        assertTrue(!FeedbackPorts.GameSessionRules.shouldActivateSmartHint(1, false), "1 помилка — ще без підказки");
        assertTrue(FeedbackPorts.GameSessionRules.shouldActivateSmartHint(2, false), "2 помилки — вмикаємо розумну підказку");
        assertTrue(!FeedbackPorts.GameSessionRules.shouldActivateSmartHint(3, true), "Підказка не дублюється, якщо вже показана");
        assertEquals(
                FeedbackPorts.RevivalAnimation.FLOAT_BUBBLES,
                FeedbackPorts.RevivalAnimation.fromId("FLOAT_BUBBLES"),
                "Розпізнавання RevivalAnimation"
        );
        passedTests++;
    }

    private static void testSequenceCancelTrackerAndRoundTransitionGate() {
        // 1. SequenceCancelTracker: ідемпотентний виклик onCancel при скасуванні, 0 викликів після штатного disarm()
        FeedbackPorts.SequenceCancelTracker tracker = new FeedbackPorts.SequenceCancelTracker();
        final int[] cancelCalls = {0};
        tracker.arm(() -> cancelCalls[0]++);
        assertTrue(tracker.isArmed(), "Трекер має бути активним після arm()");
        tracker.cancelAndNotify();
        tracker.cancelAndNotify();
        assertEquals(1, cancelCalls[0], "onCancel має викликатися рівно 1 раз при повторному скасуванні");
        assertTrue(!tracker.isArmed(), "Трекер знімається після cancelAndNotify()");

        tracker.arm(() -> cancelCalls[0]++);
        tracker.disarm();
        tracker.cancelAndNotify();
        assertEquals(1, cancelCalls[0], "Після штатного disarm() onCancel не має викликатися");

        // Перевірка реентрантності: onCancel очищається ДО виклику, щоб переозброєння не загубилося
        final int[] reentrantCalls = {0};
        tracker.arm(() -> {
            reentrantCalls[0]++;
            tracker.arm(() -> reentrantCalls[0] += 10);
        });
        tracker.cancelAndNotify();
        assertEquals(1, reentrantCalls[0], "Перший onCancel спрацював");
        assertTrue(tracker.isArmed(), "Новий onCancel, поставлений усередині першого, зберігся");
        tracker.cancelAndNotify();
        assertEquals(11, reentrantCalls[0], "Другий onCancel спрацював окремо без нескінченної рекурсії");

        // 2. RoundTransitionGate: захист від подвійного переходу і збереження BubbleParty на кратному 5 зірок
        FeedbackPorts.RoundTransitionGate gate = new FeedbackPorts.RoundTransitionGate();
        final int[] nextRoundCalls = {0};
        final int[] partyCalls = {0};
        gate.arm(false);
        assertTrue(gate.isPending() && !gate.hasPendingBubbleParty(), "Шлюз озброєно для звичайного переходу");
        assertTrue(gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++), "Перший consume спрацьовує");
        assertTrue(!gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++), "Повторний consume ігнорується");
        assertEquals(1, nextRoundCalls[0], "Звичайний перехід без подвійного інкременту");
        assertEquals(0, partyCalls[0], "BubbleParty не запускається без мілстоуна");

        gate.arm(true);
        assertTrue(gate.hasPendingBubbleParty(), "Шлюз зберігає прапорець BubbleParty після переривання");
        assertTrue(gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++), "Consume запускає BubbleParty");
        assertTrue(!gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++), "Повторний consume не дублює BubbleParty");
        assertEquals(1, partyCalls[0], "BubbleParty не втрачено при перериванні");
        assertEquals(1, nextRoundCalls[0], "nextRound не дублювався");

        gate.arm(true);
        gate.reset();
        assertTrue(!gate.isPending() && !gate.hasPendingBubbleParty(), "reset() повністю очищає шлюз");
        passedTests++;
    }

    private static void testFamilyPhotoStoreKeysGeometryAndLifecycle() {
        List<FamilyPhotoStore.PortraitSlot> slots = FamilyPhotoStore.getSlots();
        assertEquals(4, slots.size(), "Рівно 4 сімейних портрети");
        assertEquals("img_dad", slots.get(0).key, "Слот 1 = img_dad");
        assertEquals("ТАТО", slots.get(0).word, "Слот 1 слово = ТАТО");
        assertEquals("img_mom", slots.get(1).key, "Слот 2 = img_mom");
        assertEquals("img_grandma", slots.get(2).key, "Слот 3 = img_grandma");
        assertEquals("img_grandpa", slots.get(3).key, "Слот 4 = img_grandpa");

        assertEquals("img_dad", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_dad), "Мапінг R.drawable.img_dad");
        assertEquals("img_mom", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_mom), "Мапінг R.drawable.img_mom");
        assertEquals("img_grandma", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_grandma), "Мапінг R.drawable.img_grandma");
        assertEquals("img_grandpa", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_grandpa), "Мапінг R.drawable.img_grandpa");
        assertEquals(null, FamilyPhotoStore.keyForDrawableRes(R.drawable.img_cat), "Звичайна тваринка не є сімейним ключем");

        assertTrue(FamilyPhotoStore.isValidKey("img_dad"), "Валідний ключ img_dad");
        assertTrue(!FamilyPhotoStore.isValidKey(null), "null не є валідним ключем");
        assertTrue(!FamilyPhotoStore.isValidKey(""), "Порожній рядок не є валідним ключем");
        assertTrue(!FamilyPhotoStore.isValidKey("img_cat"), "Сторонній ключ відхиляється");
        assertTrue(!FamilyPhotoStore.isValidKey("../img_dad"), "Захист від path traversal");

        // Перевірка геометрії центр-кропу 256×256 (квадрат, альбом і вертикальний портрет із yFocus=0.42)
        float[] squareRect = FamilyPhotoStore.computePortraitDrawRect(500, 500);
        assertTrue(Math.abs((squareRect[2] - squareRect[0]) - 228f) < 0.1f, "Квадрат заповнює inner diameter 228px");
        float[] portraitRect = FamilyPhotoStore.computePortraitDrawRect(600, 1200);
        assertTrue(portraitRect[1] < 0f && Math.abs(portraitRect[1]) < Math.abs(portraitRect[3] - 256f),
                "Вертикальний портрет зміщує фокус вгору до обличчя (yFocus=0.42)");

        try {
            File tmpDir = Files.createTempDirectory("paw_family_photos_test").toFile();
            File photosDir = new File(tmpDir, FamilyPhotoStore.PHOTOS_SUBDIR);
            FamilyPhotoStore store = new FamilyPhotoStore(photosDir);
            assertEquals(null, store.getPhotoFile("../evil"), "Path traversal повертає null");
            assertTrue(!store.hasCustomPhoto("img_dad"), "Початково фото відсутнє");

            File dadFile = store.getPhotoFile("img_dad");
            assertTrue(photosDir.mkdirs() || photosDir.exists(), "Створення локальної папки family_photos");
            try (FileOutputStream fos = new FileOutputStream(dadFile)) {
                fos.write(new byte[]{1, 2, 3, 4});
            }
            assertTrue(store.hasCustomPhoto("img_dad"), "Збережене фото розпізнається");
            assertTrue(store.hasCustomPhotoForDrawable(R.drawable.img_dad), "Пошук фото за drawable ID");
            assertTrue(store.deletePhoto("img_dad"), "Видалення фото в 1 клік");
            assertTrue(!store.hasCustomPhoto("img_dad"), "Після скидання фото відсутнє");

            //noinspection ResultOfMethodCallIgnored
            photosDir.delete();
            //noinspection ResultOfMethodCallIgnored
            tmpDir.delete();
        } catch (Exception e) {
            throw new AssertionError("Помилка локального тесту FamilyPhotoStore: " + e.getMessage(), e);
        }
        passedTests++;
    }
}
