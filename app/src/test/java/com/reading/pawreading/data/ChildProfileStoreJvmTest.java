package com.reading.pawreading.data;

import com.reading.pawreading.R;
import com.reading.pawreading.data.model.WordTask;
import com.reading.pawreading.ui.util.AdaptiveLayoutHelper;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Чисті JVM-тести для {@link ChildProfileStore} (Рівень 1) та адаптивної верстки довгих імен (Рівень 2).
 */
public class ChildProfileStoreJvmTest {

    @Test
    public void normalizesAndValidatesLengthAndUkrainianAlphabet() {
        assertEquals("СОНЯ", ChildProfileStore.normalizeName("  соня "));
        assertEquals("МАРІЧКА", ChildProfileStore.normalizeName("Марічка"));
        assertEquals("", ChildProfileStore.normalizeName(null));

        assertFalse(ChildProfileStore.validateName("").valid);
        assertFalse(ChildProfileStore.validateName("   ").valid);
        assertFalse(ChildProfileStore.validateName("А").valid);
        assertFalse(ChildProfileStore.validateName("ОЛЕКСАНДРА").valid); // 10 літер
        assertTrue(ChildProfileStore.validateName("ЯН").valid); // 2 літери
        assertTrue(ChildProfileStore.validateName("АНАСТАСІЯ").valid); // 9 літер

        assertFalse(ChildProfileStore.validateName("SONIA").valid);
        assertFalse(ChildProfileStore.validateName("СОНЯ 1").valid);
        assertFalse(ChildProfileStore.validateName("МАРІЯ-АННА").valid);
    }

    @Test
    public void rejectsUnsupportedPhonemesWithClearMessage() {
        ChildProfileStore.ValidationResult fCheck = ChildProfileStore.validateName("СОФІЯ");
        assertFalse(fCheck.valid);
        assertEquals(Arrays.asList("Ф"), fCheck.unsupportedLetters);
        assertTrue(fCheck.error.contains("Ф"));

        ChildProfileStore.ValidationResult multi = ChildProfileStore.validateName("ЄВГЕНІЮ");
        assertFalse(multi.valid);
        assertEquals(Arrays.asList("Є", "Ю"), multi.unsupportedLetters);
        assertTrue(multi.error.contains("Є"));
        assertTrue(multi.error.contains("Ю"));

        for (String bad : Arrays.asList("ЄВА", "ЩУКА", "ОЛЬГА", "ЮРА")) {
            ChildProfileStore.ValidationResult res = ChildProfileStore.validateName(bad);
            assertFalse("Має відхилити " + bad, res.valid);
            assertFalse(res.unsupportedLetters.isEmpty());
        }
    }

    @Test
    public void rejectsDuplicatesWithBaseLevelRepositoryDictionary() {
        for (String existing : Arrays.asList("МАМА", "ТАТО", "КІТ", "БРАТИК", "МАШИНА")) {
            ChildProfileStore.ValidationResult res = ChildProfileStore.validateName(existing);
            assertFalse("Має відхилити дублікат " + existing, res.valid);
            assertNotNull(res.error);
            assertTrue(res.error.contains(existing));
        }
    }

    @Test
    public void buildsDynamicWordTasksForSoniaRound2AndMarichkaRound5() {
        WordTask sonia = ChildProfileStore.buildWordTaskForName("СОНЯ");
        assertEquals(2, sonia.getRoundNumber());
        assertEquals("СОНЯ", sonia.getTargetWord());
        assertEquals("family_home", sonia.getThemeId());
        assertEquals("WARM_HEARTS", sonia.getRevivalAnim());
        assertEquals(R.drawable.img_child, sonia.getImageResId());
        assertEquals(0, sonia.getWordAudioResId());
        assertTrue(ChildProfileStore.isCustomChildTask(sonia));
        assertTrue(LevelRepository.isVowel(sonia.getDistractorLetter()));
        assertFalse(sonia.getTargetWord().contains(sonia.getDistractorLetter()));

        List<String> soniaSpans = extractSpans("СОНЯ");
        assertEquals(Arrays.asList("СО", "НЯ"), soniaSpans);
        List<String> soniaChunks = extractChunks("СОНЯ");
        assertEquals(Arrays.asList("СО", "НЯ"), soniaChunks);

        WordTask marichka = ChildProfileStore.buildWordTaskForName("МАРІЧКА");
        assertEquals(5, marichka.getRoundNumber());
        assertEquals("МАРІЧКА", marichka.getTargetWord());
        assertEquals("family_home", marichka.getThemeId());
        assertEquals("WARM_HEARTS", marichka.getRevivalAnim());
        assertTrue(LevelRepository.isVowel(marichka.getDistractorLetter()));
        assertFalse(marichka.getTargetWord().contains(marichka.getDistractorLetter()));

        List<String> marichkaSpans = extractSpans("МАРІЧКА");
        assertEquals(Arrays.asList("МА", "РІЧ", "КА"), marichkaSpans);
        List<String> marichkaChunks = extractChunks("МАРІЧКА");
        assertEquals(Arrays.asList("МА", "РІ", "Ч", "КА"), marichkaChunks);

        assertEquals(1, ChildProfileStore.resolveRoundForLength(3));
        assertEquals(2, ChildProfileStore.resolveRoundForLength(4));
        assertEquals(4, ChildProfileStore.resolveRoundForLength(5));
        assertEquals(5, ChildProfileStore.resolveRoundForLength(6));
        assertEquals(5, ChildProfileStore.resolveRoundForLength(9));
        assertEquals("О", ChildProfileStore.pickDistractorVowel("АОУІИЕЯЇМ"));
    }

    @Test
    public void adaptiveLayoutFitsSevenToNineLetterNamesOnNarrowPhonesAndTablets() {
        int narrowPhoneWidthDp = 304; // 360dp - 56dp margins
        for (int len : new int[]{7, 8, 9}) {
            AdaptiveLayoutHelper.TileSpec slotSpec =
                    AdaptiveLayoutHelper.computeWordSlotSpec(len, 100, false, narrowPhoneWidthDp);
            int totalSlotsDp = len * slotSpec.widthDp + (len - 1) * slotSpec.gapDp;
            assertTrue("Слоти (" + len + ") мають вміщуватися у " + narrowPhoneWidthDp + "dp, вийшло " + totalSlotsDp,
                    totalSlotsDp <= narrowPhoneWidthDp);
            assertEquals("На вузькому телефоні 8–10 плиток діляться на 2 ряди",
                    2, AdaptiveLayoutHelper.computeWordTileRowCount(len + 1, narrowPhoneWidthDp));
            assertEquals("На планшеті плитки вміщуються в 1 ряд",
                    1, AdaptiveLayoutHelper.computeWordTileRowCount(len + 1, 760));
        }
    }

    private static List<String> extractSpans(String word) {
        List<String> out = new ArrayList<>();
        for (int[] sp : LevelRepository.computeUkrainianSyllableSpans(word)) {
            out.add(word.substring(sp[0], sp[1] + 1));
        }
        return out;
    }

    private static List<String> extractChunks(String word) {
        List<String> out = new ArrayList<>();
        for (LevelRepository.ReadingChunk ch : LevelRepository.computeWordReadingChunks(word)) {
            out.add(ch.text);
        }
        return out;
    }
}
