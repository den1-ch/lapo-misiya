package com.reading.pawreading.ui;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Модульні JUnit 4 тести чистої математики Батьківського шлюзу {@link AdultMathGateDialog#generateChallenge(Random, String)}
 * (100% branch coverage для генерації прикладів; виконується через Gradle {@code testDebugUnitTest}).
 */
public class AdultMathGateMathTest {

    private static final class ScriptedRandom extends Random {
        private final float[] floats;
        private final int[] ints;
        private int floatIdx;
        private int intIdx;

        ScriptedRandom(float[] floats, int[] ints) {
            this.floats = floats;
            this.ints = ints;
        }

        @Override
        public float nextFloat() {
            float value = floats[Math.min(floatIdx, floats.length - 1)];
            floatIdx++;
            return value;
        }

        @Override
        public int nextInt(int bound) {
            int value = ints[Math.min(intIdx, ints.length - 1)];
            intIdx++;
            return Math.floorMod(value, bound);
        }
    }

    @Test
    public void multiplyBranchCoversExactMinAndMaxBounds() {
        AdultMathGateDialog.Challenge minMul = AdultMathGateDialog.generateChallenge(
                new ScriptedRandom(new float[]{0.0f}, new int[]{0, 0}),
                null
        );
        assertEquals("6 × 4 = ?", minMul.label);
        assertEquals(24, minMul.answer);

        AdultMathGateDialog.Challenge maxMul = AdultMathGateDialog.generateChallenge(
                new ScriptedRandom(new float[]{0.54f}, new int[]{3, 5}),
                null
        );
        assertEquals("9 × 9 = ?", maxMul.label);
        assertEquals(81, maxMul.answer);
    }

    @Test
    public void additionBranchCoversExactMinAndMaxBounds() {
        AdultMathGateDialog.Challenge minAdd = AdultMathGateDialog.generateChallenge(
                new ScriptedRandom(new float[]{0.55f}, new int[]{0, 0}),
                null
        );
        assertEquals("14 + 13 = ?", minAdd.label);
        assertEquals(27, minAdd.answer);

        AdultMathGateDialog.Challenge maxAdd = AdultMathGateDialog.generateChallenge(
                new ScriptedRandom(new float[]{0.99f}, new int[]{24, 16}),
                null
        );
        assertEquals("38 + 29 = ?", maxAdd.label);
        assertEquals(67, maxAdd.answer);
    }

    @Test
    public void seededSweepProducesBothMultiplyAndAdditionWithValidInvariants() {
        Random rng = new Random(20260413L);
        int multiplyCount = 0;
        int additionCount = 0;
        String prevLabel = null;

        for (int i = 0; i < 200; i++) {
            AdultMathGateDialog.Challenge ch = AdultMathGateDialog.generateChallenge(rng, prevLabel);
            assertNotEquals("Наступний приклад не має повторювати попередній", prevLabel, ch.label);
            assertTrue("Формат закінчується на ' = ?'", ch.label.endsWith(" = ?"));

            String expr = ch.label.substring(0, ch.label.length() - 4);
            if (expr.contains(" × ")) {
                String[] parts = expr.split(" × ");
                int a = Integer.parseInt(parts[0]);
                int b = Integer.parseInt(parts[1]);
                assertTrue("Множник a у [6..9]: " + a, a >= 6 && a <= 9);
                assertTrue("Множник b у [4..9]: " + b, b >= 4 && b <= 9);
                assertEquals(a * b, ch.answer);
                multiplyCount++;
            } else {
                String[] parts = expr.split(" \\+ ");
                int a = Integer.parseInt(parts[0]);
                int b = Integer.parseInt(parts[1]);
                assertTrue("Доданок a у [14..38]: " + a, a >= 14 && a <= 38);
                assertTrue("Доданок b у [13..29]: " + b, b >= 13 && b <= 29);
                assertEquals(a + b, ch.answer);
                additionCount++;
            }
            prevLabel = ch.label;
        }

        assertTrue("Мають генеруватися приклади на множення", multiplyCount > 0);
        assertTrue("Мають генеруватися приклади на додавання", additionCount > 0);
    }

    @Test
    public void avoidsRepeatingPreviousLabelWhenFirstAttemptCollides() {
        long seed = 123456789L;
        AdultMathGateDialog.Challenge first =
                AdultMathGateDialog.generateChallenge(new Random(seed), null);

        // Той самий seed на 1-й спробі згенерує first.label, отже генератор мусить повторити спробу
        AdultMathGateDialog.Challenge second =
                AdultMathGateDialog.generateChallenge(new Random(seed), first.label);
        assertNotEquals("Колізія з prevLabel має пропускатися на наступній спробі",
                first.label, second.label);

        // Non-null prevLabel, що не збігається вже на 1-й спробі
        AdultMathGateDialog.Challenge immediate = AdultMathGateDialog.generateChallenge(
                new ScriptedRandom(new float[]{0.1f}, new int[]{1, 2}),
                "99 + 99 = ?"
        );
        assertEquals("7 × 6 = ?", immediate.label);
        assertEquals(42, immediate.answer);
    }

    @Test
    public void fallsBackToSevenTimesEightAfterEightConsecutiveCollisions() {
        Random constantMultiply = new ScriptedRandom(new float[]{0.1f}, new int[]{0, 0});
        AdultMathGateDialog.Challenge fallback =
                AdultMathGateDialog.generateChallenge(constantMultiply, "6 × 4 = ?");

        assertEquals("Після 8 колізій поспіль спрацьовує fallback '7 × 8 = ?'",
                "7 × 8 = ?", fallback.label);
        assertEquals(56, fallback.answer);
    }
}
