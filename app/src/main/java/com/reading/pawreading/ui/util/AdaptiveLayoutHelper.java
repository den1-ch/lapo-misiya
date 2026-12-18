package com.reading.pawreading.ui.util;

/**
 * Утиліта адаптивної геометрії (Рівень 2) для телефонів (portrait / landscape) та планшетів (sw600dp):
 * - Обчислює розміри слотів і плиток у грі «Склади слово» без виходу за межі екрана та зі збереженням
 *   великих дитячих зон дотику.
 * - Прив'язує стартовий пікап і острів голосної у «Містку складів» до країв мосту з урахуванням displayCutout.
 */
public final class AdaptiveLayoutHelper {

    public static final class TileSpec {
        public final int widthDp;
        public final int heightDp;
        public final int gapDp;
        public final float textSp;

        public TileSpec(int widthDp, int heightDp, int gapDp, float textSp) {
            this.widthDp = widthDp;
            this.heightDp = heightDp;
            this.gapDp = gapDp;
            this.textSp = textSp;
        }
    }

    private AdaptiveLayoutHelper() {
    }

    public static TileSpec computeWordSlotSpec(int wordLength, int scalePercent, boolean compactHeight) {
        return computeWordSlotSpec(wordLength, scalePercent, compactHeight, 0);
    }

    public static TileSpec computeWordSlotSpec(
            int wordLength, int scalePercent, boolean compactHeight, int maxRowWidthDp
    ) {
        int baseW = wordLength <= 3 ? 68 : (wordLength == 4 ? 60 : (wordLength == 5 ? 52 : (wordLength == 6 ? 44 : 40)));
        int baseH = wordLength <= 3 ? 78 : (wordLength == 4 ? 70 : (wordLength == 5 ? 62 : (wordLength == 6 ? 56 : 52)));
        float baseSp = wordLength <= 3 ? 34f : (wordLength == 4 ? 30f : (wordLength == 5 ? 26f : (wordLength == 6 ? 22f : 20f)));
        int baseGap = wordLength >= 7 ? 5 : (wordLength == 6 ? 6 : 8);

        float scale = Math.max(0.80f, Math.min(1.35f, scalePercent / 100f));
        int w = Math.max(wordLength >= 7 ? 38 : 42, Math.round(baseW * scale));
        int h = Math.max(wordLength >= 7 ? 48 : 52, Math.round(baseH * scale));
        int gap = Math.max(wordLength >= 7 ? 4 : 5, Math.round(baseGap * scale));
        float sp = Math.max(wordLength >= 7 ? 18f : 20f, baseSp * scale);

        if (compactHeight) {
            h = Math.min(h, 66);
            sp = Math.min(sp, 30f);
        }

        if (maxRowWidthDp > 0 && wordLength > 0) {
            if (wordLength >= 7 && (wordLength * w + (wordLength - 1) * gap) > maxRowWidthDp) {
                gap = Math.min(gap, wordLength >= 8 ? 3 : 4);
                int maxSingleW = (maxRowWidthDp - Math.max(0, wordLength - 1) * gap) / wordLength;
                if (maxSingleW < w) {
                    w = Math.max(30, maxSingleW);
                    h = Math.max(42, Math.min(h, w + 10));
                    sp = Math.min(sp, w < 36 ? 16f : 18f);
                }
            }
        }
        return new TileSpec(w, h, gap, sp);
    }

    /**
     * Визначає, чи потрібно розбити плитки на 2 ряди на вузькому екрані (7–9 літер + дистрактор = 8–10 плиток).
     */
    public static int computeWordTileRowCount(int tileCount, int maxRowWidthDp) {
        if (tileCount >= 8 && maxRowWidthDp > 0 && maxRowWidthDp < tileCount * 46) {
            return 2;
        }
        return 1;
    }

    public static TileSpec computeWordTileSpec(
            int tileCount, int scalePercent, boolean compactHeight, int maxRowWidthDp
    ) {
        int baseW = tileCount <= 4 ? 66 : (tileCount == 5 ? 56 : (tileCount == 6 ? 48 : 42));
        int baseH = tileCount <= 4 ? 80 : (tileCount == 5 ? 72 : (tileCount == 6 ? 64 : 58));
        float baseSp = tileCount <= 4 ? 34f : (tileCount == 5 ? 28f : (tileCount == 6 ? 24f : 21f));
        int baseGap = tileCount >= 7 ? 5 : (tileCount == 6 ? 7 : 8);

        float scale = Math.max(0.80f, Math.min(1.35f, scalePercent / 100f));
        int w = Math.max(40, Math.round(baseW * scale));
        int h = Math.max(54, Math.round(baseH * scale));
        int gap = Math.max(5, Math.round(baseGap * scale));
        float sp = Math.max(19f, baseSp * scale);

        if (compactHeight) {
            h = Math.min(h, 62);
            w = Math.max(w, tileCount <= 5 ? 60 : 50);
            sp = Math.min(sp, 28f);
        }

        if (maxRowWidthDp > 0 && tileCount > 0) {
            int totalGaps = Math.max(0, tileCount - 1) * gap;
            int maxSingleW = (maxRowWidthDp - totalGaps) / tileCount;
            if (maxSingleW < w) {
                w = Math.max(38, maxSingleW);
                if (w < 44) {
                    sp = Math.min(sp, 20f);
                }
            }
        }
        return new TileSpec(w, h, gap, sp);
    }

    public static float computeBridgeStartCarX(
            float bridgeLeftX, int carWidthPx, int safeInsetLeftPx, int minMarginPx
    ) {
        float minX = safeInsetLeftPx + minMarginPx;
        float idealX = bridgeLeftX - carWidthPx * 0.72f;
        return Math.max(minX, idealX);
    }

    public static float computeBridgeIslandX(
            float bridgeRightX,
            int sceneWidthPx,
            int islandWidthPx,
            int safeInsetRightPx,
            int edgeMarginPx,
            int bridgeGapPx
    ) {
        float maxX = sceneWidthPx - safeInsetRightPx - islandWidthPx - edgeMarginPx;
        float idealX = bridgeRightX + bridgeGapPx;
        return Math.max(0f, Math.min(maxX, idealX));
    }
}
