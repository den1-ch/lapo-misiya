/**
 * Розрахунок адаптивної геометрії гри «Склади слово» (Рівень 2 — engine/):
 * - Підтримує слова довжиною 3..9 літер (та 4..10 плиток із дистрактором)
 * - Зберігає комфортний 1-рядковий вигляд на iPad (1112×834) і запобігає переповненню на вузьких телефонах (375px)
 */

export interface WordBoardLayoutMetrics {
  slotSize: number;
  slotHeight: number;
  slotGap: number;
  slotFont: number;
  tileWidth: number;
  tileHeight: number;
  tileGap: number;
  tileFont: number;
}

export function computeWordBoardLayout(
  viewportWidth: number,
  slotCount: number,
  tileCount: number
): WordBoardLayoutMetrics {
  const vw = Math.max(320, viewportWidth || 1112);
  const nSlots = Math.max(1, slotCount);
  const nTiles = Math.max(1, tileCount);
  const isPhone = vw < 520;

  const slotGap = isPhone
    ? nSlots >= 8 ? 4 : nSlots >= 6 ? 5 : 6
    : nSlots >= 9 ? 7 : nSlots >= 7 ? 8 : nSlots === 6 ? 10 : 14;
  const baseSlot =
    nSlots >= 9 ? 64 : nSlots === 8 ? 68 : nSlots === 7 ? 74 : nSlots === 6 ? 80 : nSlots === 5 ? 90 : 98;
  const horizontalSlotPadding = isPhone ? 40 : 56;
  const maxFitSlot = Math.floor((vw - horizontalSlotPadding - slotGap * (nSlots - 1)) / nSlots);
  const minSlot = nSlots >= 7 ? 32 : 44;
  const slotSize = Math.max(minSlot, Math.min(baseSlot, maxFitSlot));
  const slotHeight = slotSize + (slotSize >= 56 ? 4 : 3);
  const slotFont = Math.max(17, Math.round(slotSize * 0.46));

  const tileGap = isPhone
    ? nTiles >= 8 ? 6 : 8
    : nTiles >= 9 ? 8 : nTiles >= 7 ? 10 : 14;
  const baseTileW =
    nTiles >= 9 ? 70 : nTiles === 8 ? 78 : nTiles === 7 ? 84 : nTiles === 6 ? 94 : 102;
  const colsPerRow = isPhone ? Math.min(nTiles, nTiles >= 8 ? 5 : 4) : nTiles;
  const maxFitTile = Math.floor((vw - 44 - tileGap * (colsPerRow - 1)) / colsPerRow);
  const tileWidth = Math.max(48, Math.min(baseTileW, maxFitTile));
  const tileHeight = Math.round(tileWidth * 1.07);
  const tileFont = Math.max(22, Math.round(tileWidth * 0.46));

  return {
    slotSize,
    slotHeight,
    slotGap,
    slotFont,
    tileWidth,
    tileHeight,
    tileGap,
    tileFont,
  };
}
