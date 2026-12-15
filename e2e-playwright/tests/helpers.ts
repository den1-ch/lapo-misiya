import zlib from 'node:zlib';
import { expect, type Page } from '@playwright/test';

export interface BoxRect {
  x: number;
  y: number;
  width: number;
  height: number;
}

export function attachErrorCollector(page: Page): string[] {
  const errors: string[] = [];
  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      errors.push(`console.error: ${msg.text()}`);
    }
  });
  page.on('pageerror', (err) => {
    errors.push(`pageerror: ${err.message}`);
  });
  return errors;
}

export async function dismissWelcomeSplash(page: Page, requireVisible = true): Promise<void> {
  const playBtn = page.locator('#btn-welcome-play');
  if (requireVisible) {
    await expect(playBtn).toBeVisible();
    // Кнопка має безперервну CSS-пульсацію welcomePulse, тому клікаємо по її реальних координатах без очікування нерухомості
    await playBtn.click({ force: true });
    await expect(page.locator('#welcome-splash-overlay')).toBeHidden();
    return;
  }
  const visible = await playBtn.isVisible().catch(() => false);
  if (visible) {
    await playBtn.click({ force: true });
    await expect(page.locator('#welcome-splash-overlay')).toBeHidden();
  }
}

export function solveMathEquation(equationText: string): number {
  const match = equationText.match(/(\d+)\s*([×xX*+])\s*(\d+)/);
  if (!match) {
    throw new Error(`Не вдалося розпарсити приклад Батьківського шлюзу: "${equationText}"`);
  }
  const a = Number(match[1]);
  const op = match[2];
  const b = Number(match[3]);
  return op === '+' ? a + b : a * b;
}

export async function enterMathGateAnswer(page: Page, value: number): Promise<void> {
  for (const digit of String(value)) {
    await page.locator(`#math-keypad [data-key="${digit}"]`).click();
  }
  await page.locator('#math-keypad [data-key="submit"]').click();
}

export async function openParentDashboard(page: Page): Promise<void> {
  await page.locator('#btn-parent-lock').click();
  const eqEl = page.locator('#math-equation-display');
  await expect(eqEl).toBeVisible();
  const eqText = (await eqEl.textContent()) || '';
  const answer = solveMathEquation(eqText);
  await enterMathGateAnswer(page, answer);
  await expect(page.locator('#family-photos-section')).toBeVisible();
}

export function assertInsideViewport(
  rect: BoxRect | null,
  vw: number,
  vh: number,
  label: string,
  tolerance = 2
): void {
  expect(rect, `${label}: елемент має мати boundingBox`).not.toBeNull();
  if (!rect) return;
  expect(rect.width, `${label}: width > 0`).toBeGreaterThan(0);
  expect(rect.height, `${label}: height > 0`).toBeGreaterThan(0);
  expect(rect.x, `${label}: left >= -${tolerance}`).toBeGreaterThanOrEqual(-tolerance);
  expect(rect.y, `${label}: top >= -${tolerance}`).toBeGreaterThanOrEqual(-tolerance);
  expect(rect.x + rect.width, `${label}: right <= ${vw + tolerance}`).toBeLessThanOrEqual(vw + tolerance);
  expect(rect.y + rect.height, `${label}: bottom <= ${vh + tolerance}`).toBeLessThanOrEqual(vh + tolerance);
}

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) !== 0 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function pngChunk(type: string, data: Buffer): Buffer {
  const lenBuf = Buffer.alloc(4);
  lenBuf.writeUInt32BE(data.length, 0);
  const typeBuf = Buffer.from(type, 'ascii');
  const crcBuf = Buffer.alloc(4);
  crcBuf.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([lenBuf, typeBuf, data, crcBuf]);
}

/**
 * Генерує валідний RGB PNG-буфер у пам'яті (без зовнішніх залежностей) для тесту Canvas-кропу.
 */
export function createSolidPngBuffer(width = 48, height = 36): Buffer {
  const signature = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = 2; // RGB
  ihdr[10] = 0;
  ihdr[11] = 0;
  ihdr[12] = 0;

  const rowLen = 1 + width * 3;
  const raw = Buffer.alloc(rowLen * height);
  for (let y = 0; y < height; y++) {
    const rowStart = y * rowLen;
    raw[rowStart] = 0; // filter None
    for (let x = 0; x < width; x++) {
      const idx = rowStart + 1 + x * 3;
      raw[idx] = (64 + x * 3) & 0xff;
      raw[idx + 1] = (140 + y * 2) & 0xff;
      raw[idx + 2] = 235;
    }
  }

  const compressed = zlib.deflateSync(raw);
  return Buffer.concat([
    signature,
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', compressed),
    pngChunk('IEND', Buffer.alloc(0)),
  ]);
}
