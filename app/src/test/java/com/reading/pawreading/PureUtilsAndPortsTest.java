package com.reading.pawreading;

import com.reading.pawreading.ports.FeedbackPorts;
import com.reading.pawreading.ui.util.AdaptiveLayoutHelper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Модульні JVM-тести для чистих утиліт та портів Рівня 2:
 * {@link AdaptiveLayoutHelper} (100% line/branch) і {@link FeedbackPorts} (100% branch).
 */
public class PureUtilsAndPortsTest {

    // ==================== AdaptiveLayoutHelper ====================

    @Test
    public void computeWordSlotSpecCoversLengthsScaleClampsAndCompactHeight() {
        // Довжини <=3, 4, 5, >=6 при scale = 100%, compactHeight = false
        AdaptiveLayoutHelper.TileSpec len3 = AdaptiveLayoutHelper.computeWordSlotSpec(3, 100, false);
        assertEquals(68, len3.widthDp);
        assertEquals(78, len3.heightDp);
        assertEquals(8, len3.gapDp);
        assertEquals(34f, len3.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec len4 = AdaptiveLayoutHelper.computeWordSlotSpec(4, 100, false);
        assertEquals(60, len4.widthDp);
        assertEquals(70, len4.heightDp);
        assertEquals(8, len4.gapDp);
        assertEquals(30f, len4.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec len5 = AdaptiveLayoutHelper.computeWordSlotSpec(5, 100, false);
        assertEquals(52, len5.widthDp);
        assertEquals(62, len5.heightDp);
        assertEquals(8, len5.gapDp);
        assertEquals(26f, len5.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec len6 = AdaptiveLayoutHelper.computeWordSlotSpec(6, 100, false);
        assertEquals(44, len6.widthDp);
        assertEquals(56, len6.heightDp);
        assertEquals(6, len6.gapDp);
        assertEquals(22f, len6.textSp, 0.01f);

        // Клемп масштабу < 80% (до 0.80) та спрацювання мінімумів (42 / 52 / 5 / 20f)
        AdaptiveLayoutHelper.TileSpec lowScale = AdaptiveLayoutHelper.computeWordSlotSpec(6, 50, false);
        AdaptiveLayoutHelper.TileSpec atMinScale = AdaptiveLayoutHelper.computeWordSlotSpec(6, 80, false);
        assertEquals(atMinScale.widthDp, lowScale.widthDp);
        assertEquals(42, lowScale.widthDp);
        assertEquals(52, lowScale.heightDp);
        assertEquals(5, lowScale.gapDp);
        assertEquals(20f, lowScale.textSp, 0.01f);

        // Клемп масштабу > 135% (до 1.35)
        AdaptiveLayoutHelper.TileSpec highScale = AdaptiveLayoutHelper.computeWordSlotSpec(3, 200, false);
        AdaptiveLayoutHelper.TileSpec atMaxScale = AdaptiveLayoutHelper.computeWordSlotSpec(3, 135, false);
        assertEquals(atMaxScale.widthDp, highScale.widthDp);
        assertEquals(atMaxScale.heightDp, highScale.heightDp);
        assertEquals(atMaxScale.gapDp, highScale.gapDp);
        assertEquals(atMaxScale.textSp, highScale.textSp, 0.01f);

        // compactHeight = true обмежує висоту до 66dp і шрифт до 30sp
        AdaptiveLayoutHelper.TileSpec compact = AdaptiveLayoutHelper.computeWordSlotSpec(3, 100, true);
        assertEquals(68, compact.widthDp);
        assertEquals(66, compact.heightDp);
        assertEquals(30f, compact.textSp, 0.01f);
    }

    @Test
    public void computeWordTileSpecCoversCountsCompactAndRowWidthCompression() {
        // Кількість плиток <=4, 5, 6, >=7 при 100%, без compact та без maxRowWidthDp
        AdaptiveLayoutHelper.TileSpec c4 = AdaptiveLayoutHelper.computeWordTileSpec(4, 100, false, 0);
        assertEquals(66, c4.widthDp);
        assertEquals(80, c4.heightDp);
        assertEquals(8, c4.gapDp);
        assertEquals(34f, c4.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec c5 = AdaptiveLayoutHelper.computeWordTileSpec(5, 100, false, 0);
        assertEquals(56, c5.widthDp);
        assertEquals(72, c5.heightDp);
        assertEquals(8, c5.gapDp);
        assertEquals(28f, c5.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec c6 = AdaptiveLayoutHelper.computeWordTileSpec(6, 100, false, 0);
        assertEquals(48, c6.widthDp);
        assertEquals(64, c6.heightDp);
        assertEquals(7, c6.gapDp);
        assertEquals(24f, c6.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec c7 = AdaptiveLayoutHelper.computeWordTileSpec(7, 100, false, 0);
        assertEquals(42, c7.widthDp);
        assertEquals(58, c7.heightDp);
        assertEquals(5, c7.gapDp);
        assertEquals(21f, c7.textSp, 0.01f);

        // Масштабування <80% і >135%
        AdaptiveLayoutHelper.TileSpec lowC7 = AdaptiveLayoutHelper.computeWordTileSpec(7, 50, false, 0);
        assertEquals(40, lowC7.widthDp);
        assertEquals(54, lowC7.heightDp);
        assertEquals(5, lowC7.gapDp);
        assertEquals(19f, lowC7.textSp, 0.01f);

        AdaptiveLayoutHelper.TileSpec highC4 = AdaptiveLayoutHelper.computeWordTileSpec(4, 180, false, 0);
        AdaptiveLayoutHelper.TileSpec capC4 = AdaptiveLayoutHelper.computeWordTileSpec(4, 135, false, 0);
        assertEquals(capC4.widthDp, highC4.widthDp);
        assertEquals(capC4.heightDp, highC4.heightDp);

        // compactHeight = true: для <=5 мінімальна ширина 60dp, для >5 — 50dp; висота <= 62dp, шрифт <= 28sp
        AdaptiveLayoutHelper.TileSpec compact5 = AdaptiveLayoutHelper.computeWordTileSpec(5, 80, true, 0);
        assertEquals(60, compact5.widthDp);
        assertEquals(58, compact5.heightDp);
        assertTrue(compact5.textSp <= 28f);

        AdaptiveLayoutHelper.TileSpec compact7 = AdaptiveLayoutHelper.computeWordTileSpec(7, 80, true, 0);
        assertEquals(50, compact7.widthDp);
        assertEquals(54, compact7.heightDp);

        AdaptiveLayoutHelper.TileSpec compactTall = AdaptiveLayoutHelper.computeWordTileSpec(4, 100, true, 0);
        assertEquals(62, compactTall.heightDp);
        assertEquals(28f, compactTall.textSp, 0.01f);

        // Стиснення за maxRowWidthDp:
        // 1) tileCount <= 0 не входить у стиснення
        AdaptiveLayoutHelper.TileSpec zeroTiles = AdaptiveLayoutHelper.computeWordTileSpec(0, 100, false, 300);
        assertEquals(66, zeroTiles.widthDp);

        // 2) Достатньо місця (maxSingleW >= w) — без стиснення
        AdaptiveLayoutHelper.TileSpec plenty = AdaptiveLayoutHelper.computeWordTileSpec(5, 100, false, 500);
        assertEquals(56, plenty.widthDp);
        assertEquals(28f, plenty.textSp, 0.01f);

        // 3) Помірне стиснення (44 <= maxSingleW < w) — ширина зменшується, шрифт НЕ обрізається до 20sp
        //    5 плиток, gap=8 -> (280 - 32) / 5 = 49dp (< 56, >= 44)
        AdaptiveLayoutHelper.TileSpec mildShrink = AdaptiveLayoutHelper.computeWordTileSpec(5, 100, false, 280);
        assertEquals(49, mildShrink.widthDp);
        assertEquals(28f, mildShrink.textSp, 0.01f);

        // 4) Сильне стиснення (38 <= maxSingleW < 44) — шрифт обрізається до <= 20sp
        //    6 плиток, gap=7 -> (280 - 35) / 6 = 40dp (< 44)
        AdaptiveLayoutHelper.TileSpec tightShrink = AdaptiveLayoutHelper.computeWordTileSpec(6, 100, false, 280);
        assertEquals(40, tightShrink.widthDp);
        assertEquals(20f, tightShrink.textSp, 0.01f);

        // 5) Критично вузький рядок (maxSingleW < 38) — ширина фіксується на мінімумі 38dp, шрифт <= 20sp
        AdaptiveLayoutHelper.TileSpec minClamped = AdaptiveLayoutHelper.computeWordTileSpec(7, 100, false, 180);
        assertEquals(38, minClamped.widthDp);
        assertEquals(20f, minClamped.textSp, 0.01f);
    }

    @Test
    public void computeBridgeStartCarXAndIslandXClampCorrectly() {
        // Пікап: idealX < minX -> клемп до safeInsetLeftPx + minMarginPx
        float clampedCarX = AdaptiveLayoutHelper.computeBridgeStartCarX(80f, 150, 48, 12);
        assertEquals(60f, clampedCarX, 0.01f);

        // Пікап: idealX > minX -> обирається idealX = bridgeLeftX - carWidthPx * 0.72f
        float idealCarX = AdaptiveLayoutHelper.computeBridgeStartCarX(400f, 100, 24, 10);
        assertEquals(328f, idealCarX, 0.01f);

        // Острів: нормальна позиція в межах [0, maxX]
        float idealIslandX = AdaptiveLayoutHelper.computeBridgeIslandX(500f, 1000, 120, 20, 10, 15);
        assertEquals(515f, idealIslandX, 0.01f);

        // Острів: переповнення правого краю -> клемп до maxX
        float rightClamped = AdaptiveLayoutHelper.computeBridgeIslandX(900f, 1000, 120, 20, 10, 15);
        assertEquals(850f, rightClamped, 0.01f);

        // Острів: негативний idealX або негативний maxX -> клемп до 0f
        float zeroFromNegativeIdeal = AdaptiveLayoutHelper.computeBridgeIslandX(-50f, 1000, 120, 20, 10, 10);
        assertEquals(0f, zeroFromNegativeIdeal, 0.01f);

        float zeroFromNegativeMax = AdaptiveLayoutHelper.computeBridgeIslandX(100f, 100, 120, 20, 10, 10);
        assertEquals(0f, zeroFromNegativeMax, 0.01f);
    }

    // ==================== FeedbackPorts ====================

    @Test
    public void gameSessionRulesAndAllRevivalAnimations() {
        assertEquals(2, FeedbackPorts.GameSessionRules.MISTAKES_BEFORE_SMART_HINT);
        assertEquals(3, FeedbackPorts.GameSessionRules.STREAK_MILESTONE_STEP);
        assertEquals(5, FeedbackPorts.GameSessionRules.BUBBLE_PARTY_STAR_STEP);

        assertFalse("0 помилок — без підказки",
                FeedbackPorts.GameSessionRules.shouldActivateSmartHint(0, false));
        assertFalse("1 помилка — ще без підказки",
                FeedbackPorts.GameSessionRules.shouldActivateSmartHint(1, false));
        assertTrue("2 помилки — вмикаємо розумну підказку",
                FeedbackPorts.GameSessionRules.shouldActivateSmartHint(2, false));
        assertTrue("3 помилки — підказка активна, якщо ще не показана",
                FeedbackPorts.GameSessionRules.shouldActivateSmartHint(3, false));
        assertFalse("Підказка не дублюється, якщо вже показана",
                FeedbackPorts.GameSessionRules.shouldActivateSmartHint(2, true));
        assertFalse("Підказка не дублюється на 3 помилках, якщо вже показана",
                FeedbackPorts.GameSessionRules.shouldActivateSmartHint(3, true));

        // Усі 5 значень RevivalAnimation + null та невідомий id -> fallback BOUNCE_JOY
        assertEquals(5, FeedbackPorts.RevivalAnimation.values().length);
        assertEquals(FeedbackPorts.RevivalAnimation.BOUNCE_JOY,
                FeedbackPorts.RevivalAnimation.fromId("BOUNCE_JOY"));
        assertEquals(FeedbackPorts.RevivalAnimation.FLOAT_BUBBLES,
                FeedbackPorts.RevivalAnimation.fromId("FLOAT_BUBBLES"));
        assertEquals(FeedbackPorts.RevivalAnimation.WARM_HEARTS,
                FeedbackPorts.RevivalAnimation.fromId("WARM_HEARTS"));
        assertEquals(FeedbackPorts.RevivalAnimation.FLUTTER_FLY,
                FeedbackPorts.RevivalAnimation.fromId("FLUTTER_FLY"));
        assertEquals(FeedbackPorts.RevivalAnimation.ZOOM_SPIN,
                FeedbackPorts.RevivalAnimation.fromId("ZOOM_SPIN"));
        assertEquals(FeedbackPorts.RevivalAnimation.BOUNCE_JOY,
                FeedbackPorts.RevivalAnimation.fromId(null));
        assertEquals(FeedbackPorts.RevivalAnimation.BOUNCE_JOY,
                FeedbackPorts.RevivalAnimation.fromId("UNKNOWN_ANIMATION"));
    }

    @Test
    public void sequenceCancelTrackerIdempotencyDisarmAndReentrancy() {
        FeedbackPorts.SequenceCancelTracker tracker = new FeedbackPorts.SequenceCancelTracker();
        assertFalse("Новий трекер не озброєний", tracker.isArmed());
        tracker.cancelAndNotify(); // безпечний no-op

        final int[] cancelCalls = {0};
        tracker.arm(() -> cancelCalls[0]++);
        assertTrue("Трекер має бути активним після arm()", tracker.isArmed());
        tracker.cancelAndNotify();
        tracker.cancelAndNotify();
        assertEquals("onCancel має викликатися рівно 1 раз при повторному скасуванні", 1, cancelCalls[0]);
        assertFalse("Трекер знімається після cancelAndNotify()", tracker.isArmed());

        tracker.arm(() -> cancelCalls[0]++);
        tracker.disarm();
        assertFalse("Трекер знімається після disarm()", tracker.isArmed());
        tracker.cancelAndNotify();
        assertEquals("Після штатного disarm() onCancel не має викликатися", 1, cancelCalls[0]);

        // Реентрантність: onCancel очищається ДО виклику, щоб переозброєння не загубилося
        final int[] reentrantCalls = {0};
        tracker.arm(() -> {
            reentrantCalls[0]++;
            tracker.arm(() -> reentrantCalls[0] += 10);
        });
        tracker.cancelAndNotify();
        assertEquals("Перший onCancel спрацював", 1, reentrantCalls[0]);
        assertTrue("Новий onCancel, поставлений усередині першого, зберігся", tracker.isArmed());
        tracker.cancelAndNotify();
        assertEquals("Другий onCancel спрацював окремо без рекурсії", 11, reentrantCalls[0]);
        assertFalse(tracker.isArmed());
    }

    @Test
    public void roundTransitionGateCoversNormalBubblePartyNullCallbacksAndReset() {
        FeedbackPorts.RoundTransitionGate gate = new FeedbackPorts.RoundTransitionGate();
        final int[] nextRoundCalls = {0};
        final int[] partyCalls = {0};

        assertFalse(gate.isPending());
        assertFalse(gate.hasPendingBubbleParty());
        assertFalse("Неозброєний шлюз ігнорує consume",
                gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++));

        // Звичайний перехід без BubbleParty
        gate.arm(false);
        assertTrue(gate.isPending() && !gate.hasPendingBubbleParty());
        assertTrue(gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++));
        assertFalse("Повторний consume ігнорується",
                gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++));
        assertEquals(1, nextRoundCalls[0]);
        assertEquals(0, partyCalls[0]);

        // Перехід із BubbleParty на кратному 5 зірок
        gate.arm(true);
        assertTrue(gate.isPending() && gate.hasPendingBubbleParty());
        assertTrue(gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++));
        assertFalse(gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++));
        assertEquals(1, partyCalls[0]);
        assertEquals(1, nextRoundCalls[0]);

        // Null-безпека колбеків
        gate.arm(true);
        assertTrue(gate.consumeAndRun(null, () -> nextRoundCalls[0]++));
        assertEquals("Якщо onBubbleParty == null, викликається onNextRound", 2, nextRoundCalls[0]);

        gate.arm(true);
        assertTrue(gate.consumeAndRun(null, null));

        gate.arm(false);
        assertTrue(gate.consumeAndRun(() -> partyCalls[0]++, null));
        assertEquals(1, partyCalls[0]);

        // reset() повністю очищає шлюз
        gate.arm(true);
        gate.reset();
        assertFalse(gate.isPending());
        assertFalse(gate.hasPendingBubbleParty());
        assertFalse(gate.consumeAndRun(() -> partyCalls[0]++, () -> nextRoundCalls[0]++));
    }
}
