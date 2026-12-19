#!/usr/bin/env node
/**
 * Автоматичний Playwright-генератор короткого відео-проходження «Лапо-Місія» (v6.11+):
 * - Запускає локальний сервер на prod-збірці `ipad-app/dist/`
 * - Проходить Казкову Долину (День → Вечір + адаптивна музика), Місток складів,
 *   нову гру «Галявина пам’яті» (3 пари) та «Склади слово» + Фінальну картку
 * - Захоплює реальний Web Audio потік гри (голос Тосі + музика + SFX)
 * - Монтує через ffmpeg два готових MP4 у `media/walkthrough/`:
 *     1) `lapo_misiya_walkthrough_16x9.mp4` (1280×720 — сайт, YouTube, Telegram, Facebook)
 *     2) `lapo_misiya_walkthrough_9x16.mp4` (1080×1920 — Reels, TikTok, YouTube Shorts)
 *
 * Використання:
 *   cd e2e-playwright && npm run record:walkthrough
 *   node walkthrough/record_walkthrough.mjs --no-captions --no-vertical
 */

import { spawn, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from '@playwright/test';
import { buildWalkthroughInitScript } from './overlay.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const E2E_DIR = path.resolve(__dirname, '..');
const REPO_ROOT = path.resolve(E2E_DIR, '..');
const DIST_INDEX = path.join(REPO_ROOT, 'ipad-app', 'dist', 'index.html');
const CURRICULUM_PATH = path.join(REPO_ROOT, 'shared-assets', 'content', 'curriculum.json');
const OUT_DIR = path.join(REPO_ROOT, 'media', 'walkthrough');
const TMP_DIR = path.join(OUT_DIR, '.tmp');

const PORT = Number(process.env.WALKTHROUGH_PORT || 4199);
const BASE_URL = `http://127.0.0.1:${PORT}`;
const VIEWPORT = { width: 1280, height: 720 };

const args = new Set(process.argv.slice(2));
const CAPTIONS = !args.has('--no-captions');
const BUILD_VERTICAL = !args.has('--no-vertical');

function loadImageToWordMap() {
  const raw = JSON.parse(fs.readFileSync(CURRICULUM_PATH, 'utf8'));
  const map = new Map();
  for (const entry of raw.words || []) {
    if (entry.image && entry.word) map.set(entry.image, entry.word);
  }
  return map;
}

async function waitForServer(url, timeoutMs = 15000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    try {
      const res = await fetch(url);
      if (res.ok) return;
    } catch {
      // сервер ще запускається
    }
    await new Promise((r) => setTimeout(r, 150));
  }
  throw new Error(`Сервер ${url} не відповів за ${timeoutMs} мс`);
}

function startStaticServer() {
  const child = spawn(process.execPath, [path.join(E2E_DIR, 'server.mjs')], {
    cwd: E2E_DIR,
    env: { ...process.env, PLAYWRIGHT_HOST: '127.0.0.1', PLAYWRIGHT_PORT: String(PORT) },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  child.stderr.on('data', (d) => process.stderr.write(d));
  return child;
}

class FingerChoreographer {
  constructor(page) {
    this.page = page;
    this.x = VIEWPORT.width * 0.5;
    this.y = VIEWPORT.height * 0.55;
  }

  async caption(title, sub = '', pos = 'top-center') {
    await this.page.evaluate(([t, s, p]) => window.__walkthrough?.showCaption(t, s, p), [title, sub, pos]);
  }

  async hideCaption() {
    await this.page.evaluate(() => window.__walkthrough?.hideCaption());
  }

  async glideTo(tx, ty, durationMs = 420, pressed = false) {
    const steps = Math.max(8, Math.round(durationMs / 24));
    const sx = this.x;
    const sy = this.y;
    for (let i = 1; i <= steps; i++) {
      const t = i / steps;
      const ease = t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
      const cx = sx + (tx - sx) * ease;
      const cy = sy + (ty - sy) * ease;
      await this.page.mouse.move(cx, cy);
      await this.page.evaluate(([x, y, p]) => window.__walkthrough?.moveFinger(x, y, p), [cx, cy, pressed]);
      await this.page.waitForTimeout(Math.round(durationMs / steps));
    }
    this.x = tx;
    this.y = ty;
  }

  async tapPoint(tx, ty, glideMs = 380) {
    await this.glideTo(tx, ty, glideMs, false);
    await this.page.evaluate(([x, y]) => {
      window.__walkthrough?.moveFinger(x, y, true);
      window.__walkthrough?.tapRipple(x, y);
    }, [tx, ty]);
    await this.page.mouse.down();
    await this.page.waitForTimeout(90);
    await this.page.mouse.up();
    await this.page.evaluate(([x, y]) => window.__walkthrough?.moveFinger(x, y, false), [tx, ty]);
  }

  async tapLocator(locator, glideMs = 380) {
    await locator.waitFor({ state: 'visible', timeout: 10000 });
    const box = await locator.boundingBox();
    if (!box) throw new Error('Елемент не має boundingBox для тапу');
    await this.tapPoint(box.x + box.width * 0.5, box.y + box.height * 0.5, glideMs);
  }

  async dragPoints(from, to, glideMs = 320, dragMs = 950) {
    await this.glideTo(from.x, from.y, glideMs, false);
    await this.page.evaluate(([x, y]) => {
      window.__walkthrough?.moveFinger(x, y, true);
      window.__walkthrough?.tapRipple(x, y);
    }, [from.x, from.y]);
    await this.page.mouse.down();
    await this.page.waitForTimeout(110);
    await this.glideTo(to.x, to.y, dragMs, true);
    await this.page.waitForTimeout(80);
    await this.page.mouse.up();
    await this.page.evaluate(([x, y]) => window.__walkthrough?.moveFinger(x, y, false), [to.x, to.y]);
  }

  async hide() {
    await this.page.evaluate(() => window.__walkthrough?.hideFinger());
  }
}

async function ensureStorybookDayMode(page) {
  const todLabel = page.locator('#sb-tod-label');
  for (let i = 0; i < 4; i++) {
    const label = ((await todLabel.textContent()) || '').trim();
    if (label === 'День') return;
    await page.locator('#btn-time-of-day').click();
    await page.waitForTimeout(180);
  }
}

async function playBridgeScene(page, finger) {
  await finger.caption('Місток складів', 'Плавно зливаємо літери у склади', 'bottom-center');
  const cargo = page.locator('#pickup-cargo');
  const vowel = page.locator('button.bukvar-tile.vowel').first();
  await cargo.waitFor({ state: 'visible', timeout: 10000 });
  await vowel.waitFor({ state: 'visible', timeout: 10000 });
  await page.waitForTimeout(1300);

  const cargoBox = await cargo.boundingBox();
  const vowelBox = await vowel.boundingBox();
  if (!cargoBox || !vowelBox) throw new Error('Не знайдено елементи Містка складів');

  const from = { x: cargoBox.x + cargoBox.width * 0.7, y: cargoBox.y + cargoBox.height * 0.75 };
  const to = { x: vowelBox.x + vowelBox.width * 0.18, y: cargoBox.y + cargoBox.height * 0.75 };
  await finger.dragPoints(from, to, 340, 1450);
  await finger.hide();
  await page.waitForTimeout(2600);
}

async function playMemoryScene(page, finger) {
  await finger.caption('Нова гра «Галявина пам’яті»', 'Читай слово за дугами та знаходь пару', 'top-center');
  const slots = page.locator('#memory-cards-grid .memory-card-slot');
  await slots.first().waitFor({ state: 'visible', timeout: 10000 });
  await page.waitForTimeout(750);

  const cards = await slots.evaluateAll((els) =>
    els.map((el) => ({
      index: el.getAttribute('data-card-index'),
      pairId: el.getAttribute('data-pair-id'),
      kind: el.getAttribute('data-card-kind'),
    }))
  );

  const pairs = new Map();
  for (const c of cards) {
    if (!c.pairId) continue;
    if (!pairs.has(c.pairId)) pairs.set(c.pairId, {});
    pairs.get(c.pairId)[c.kind] = c.index;
  }

  let pairNum = 0;
  for (const [, pair] of pairs) {
    if (pair.word === undefined || pair.image === undefined) continue;
    const wordSlot = page.locator(`.memory-card-slot[data-card-index="${pair.word}"]`);
    const picSlot = page.locator(`.memory-card-slot[data-card-index="${pair.image}"]`);

    await finger.tapLocator(wordSlot.locator('.memory-card-btn'), 320);
    await page.waitForTimeout(520);

    // На першій парі натискаємо 🔊, щоб у відео прозвучала вимова слова за складами
    if (pairNum === 0) {
      const speakBtn = wordSlot.locator('.memory-speak-btn');
      if (await speakBtn.isVisible().catch(() => false)) {
        await finger.tapLocator(speakBtn, 240);
        await page.waitForTimeout(950);
      }
    }

    await finger.tapLocator(picSlot.locator('.memory-card-btn'), 320);
    pairNum++;
    await page.waitForTimeout(pairNum === pairs.size ? 2200 : 1050);
  }
  await finger.hide();
}

async function playWordBuilderScene(page, finger, imageToWord) {
  await finger.caption('Склади слово · 71 слово', 'Букварні дуги та оживлення', 'top-right');
  await page.locator('#word-char-img').waitFor({ state: 'visible', timeout: 10000 });

  // Чекаємо завершення вступного озвучення (поки плитки розблокуються)
  await page.waitForFunction(
    () => {
      const tile = document.querySelector('.word-bottom-area .bukvar-tile');
      return tile && getComputedStyle(tile).pointerEvents === 'auto';
    },
    null,
    { timeout: 15000 }
  );

  const imgSrc = (await page.locator('#word-char-img').getAttribute('src')) || '';
  const match = imgSrc.match(/\/([^/]+)\.(svg|png|webp)$/i);
  const targetWord = (match && imageToWord.get(match[1])) || 'КІТ';
  const letters = Array.from(targetWord);

  const usedIndices = new Set();
  for (let slotIdx = 0; slotIdx < letters.length; slotIdx++) {
    const needed = letters[slotIdx];
    const tiles = page.locator('.word-bottom-area .bukvar-tile');
    const count = await tiles.count();
    let chosenIdx = -1;
    for (let i = 0; i < count; i++) {
      if (usedIndices.has(i)) continue;
      const txt = ((await tiles.nth(i).textContent()) || '').trim();
      const visible = await tiles.nth(i).evaluate((el) => getComputedStyle(el).opacity !== '0');
      if (txt === needed && visible) {
        chosenIdx = i;
        break;
      }
    }
    if (chosenIdx < 0) break;
    usedIndices.add(chosenIdx);

    const tileBox = await tiles.nth(chosenIdx).boundingBox();
    const slotBox = await page.locator('.word-slot').nth(slotIdx).boundingBox();
    if (!tileBox || !slotBox) break;

    await finger.dragPoints(
      { x: tileBox.x + tileBox.width * 0.5, y: tileBox.y + tileBox.height * 0.5 },
      { x: slotBox.x + slotBox.width * 0.5, y: slotBox.y + slotBox.height * 0.5 },
      240,
      460
    );
    await page.waitForTimeout(260);
  }
  await finger.hide();
  await page.waitForTimeout(2700);
}

function runFfmpeg(ffmpegArgs, label) {
  const res = spawnSync('ffmpeg', ffmpegArgs, { stdio: 'inherit' });
  if (res.status !== 0) {
    throw new Error(`ffmpeg завершився з кодом ${res.status} (${label})`);
  }
}

function probeDurationSec(filePath) {
  const res = spawnSync(
    'ffprobe',
    ['-v', 'error', '-show_entries', 'format=duration', '-of', 'default=noprint_wrappers=1:nokey=1', filePath],
    { encoding: 'utf8' }
  );
  return Number.parseFloat((res.stdout || '').trim()) || 0;
}

async function main() {
  if (!fs.existsSync(DIST_INDEX)) {
    throw new Error('Відсутня збірка ipad-app/dist/index.html. Спершу запустіть: cd ipad-app && npm run build');
  }

  fs.mkdirSync(TMP_DIR, { recursive: true });
  const imageToWord = loadImageToWordMap();
  const serverProc = startStaticServer();

  let browser;
  try {
    await waitForServer(BASE_URL);
    console.log(`🎬 Старт запису walkthrough з ${BASE_URL} (${VIEWPORT.width}x${VIEWPORT.height})...`);

    browser = await chromium.launch({
      headless: true,
      args: [
        '--autoplay-policy=no-user-gesture-required',
        '--use-fake-ui-for-media-stream',
        '--disable-renderer-backgrounding',
      ],
    });

    const context = await browser.newContext({
      viewport: VIEWPORT,
      deviceScaleFactor: 1,
      recordVideo: { dir: TMP_DIR, size: VIEWPORT },
    });

    await context.addInitScript(buildWalkthroughInitScript({ captions: CAPTIONS }));

    const videoStartEpochMs = Date.now();
    const page = await context.newPage();
    await page.goto(`${BASE_URL}/?valley=storybook`, { waitUntil: 'networkidle' });

    // Прибираємо вітальний екран ДО початку чистого монтажного відрізку
    const playBtn = page.locator('#btn-welcome-play');
    if (await playBtn.isVisible().catch(() => false)) {
      await playBtn.click({ force: true });
      await page.locator('#welcome-splash-overlay').waitFor({ state: 'hidden', timeout: 8000 }).catch(() => {});
    }
    await page.locator('#sb-valley-doggy').waitFor({ state: 'visible', timeout: 10000 });
    await ensureStorybookDayMode(page);
    await page.waitForTimeout(450);

    // Починаємо синхронний запис аудіо + фіксуємо точну точку обрізки відео
    const audioStartEpochMs = await page.evaluate(() => window.__walkthrough.startAudioCapture());
    const trimStartSec = Math.max(0, (audioStartEpochMs - videoStartEpochMs) / 1000);
    const finger = new FingerChoreographer(page);

    // 1. КАЗКОВА ДОЛИНА: День → Тося → Вечір (світлячки + адаптивна музика)
    await finger.caption('Казкова Долина Пригод', '3 пори доби · жива адаптивна музика', 'top-center');
    await page.waitForTimeout(1400);
    await finger.tapLocator(page.locator('#sb-valley-doggy'), 400);
    await finger.hide();
    await page.waitForTimeout(950);
    await finger.tapLocator(page.locator('#btn-time-of-day'), 400);
    await finger.hide();
    await page.waitForTimeout(2000);

    // 2. МІСТОК СКЛАДІВ
    await finger.tapLocator(page.locator('button[data-jump="bridge"]'), 360);
    await playBridgeScene(page, finger);

    // 3. НОВА ГРА: ГАЛЯВИНА ПАМ'ЯТІ
    await finger.tapLocator(page.locator('#btn-home'), 340);
    await page.locator('#sb-valley-doggy').waitFor({ state: 'visible', timeout: 10000 });
    await page.waitForTimeout(450);
    await finger.tapLocator(page.locator('button[data-jump="memory"]'), 360);
    await playMemoryScene(page, finger);

    // 4. СКЛАДИ СЛОВО
    const memHomeBtn = page.locator('#btn-memory-home');
    if (await memHomeBtn.isVisible().catch(() => false)) {
      await finger.tapLocator(memHomeBtn, 320);
    } else {
      await finger.tapLocator(page.locator('#btn-home'), 320);
    }
    await page.locator('#sb-valley-doggy').waitFor({ state: 'visible', timeout: 10000 });
    await page.waitForTimeout(450);
    await finger.tapLocator(page.locator('button[data-jump="words"]'), 360);
    await playWordBuilderScene(page, finger, imageToWord);

    // 5. ПОВЕРНЕННЯ В ДОЛИНУ + ФІНАЛЬНА КАРТКА
    await finger.tapLocator(page.locator('#btn-home'), 340);
    await page.locator('#sb-valley-doggy').waitFor({ state: 'visible', timeout: 10000 });
    await finger.hideCaption();
    await finger.hide();
    await page.waitForTimeout(1000);
    await page.evaluate(() => window.__walkthrough?.showEndCard());
    await page.waitForTimeout(3000);

    // Зупиняємо захоплення аудіо й вивантажуємо webm-аудіо
    const audioResult = await page.evaluate(() => window.__walkthrough.stopAudioCaptureBase64());
    const videoHandle = page.video();
    await context.close();
    const rawVideoPath = await videoHandle.path();
    await browser.close();
    browser = null;

    const rawAudioPath = path.join(TMP_DIR, 'walkthrough_audio.webm');
    const hasAudio = Boolean(audioResult?.base64 && audioResult.base64.length > 100);
    if (hasAudio) {
      fs.writeFileSync(rawAudioPath, Buffer.from(audioResult.base64, 'base64'));
    }

    const out16x9 = path.join(OUT_DIR, 'lapo_misiya_walkthrough_16x9.mp4');
    const out9x16 = path.join(OUT_DIR, 'lapo_misiya_walkthrough_9x16.mp4');

    console.log(`🎞️ Монтаж 16:9 MP4 (trimStart=${trimStartSec.toFixed(2)}s, audio=${hasAudio ? 'так' : 'ні'})...`);
    const ffmpeg16x9 = ['-y', '-ss', trimStartSec.toFixed(3), '-i', rawVideoPath];
    if (hasAudio) {
      ffmpeg16x9.push('-i', rawAudioPath, '-map', '0:v:0', '-map', '1:a:0');
    } else {
      ffmpeg16x9.push('-map', '0:v:0');
    }
    ffmpeg16x9.push(
      '-c:v', 'libx264',
      '-preset', 'medium',
      '-crf', '20',
      '-pix_fmt', 'yuv420p',
      '-r', '30',
      '-c:a', 'aac',
      '-b:a', '192k',
      '-af', 'loudnorm=I=-16:TP=-1.5:LRA=11',
      '-shortest',
      '-movflags', '+faststart',
      out16x9
    );
    if (!hasAudio) {
      // Прибираємо аудіо-прапорці, якщо звук не записався
      const idx = ffmpeg16x9.indexOf('-c:a');
      ffmpeg16x9.splice(idx, 6);
    }
    runFfmpeg(ffmpeg16x9, '16:9 MP4');

    if (BUILD_VERTICAL) {
      console.log('📱 Монтаж вертикального 9:16 MP4 (Reels / TikTok / Shorts)...');
      const filterComplex = [
        '[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=28:6,eq=brightness=-0.12:saturation=1.15[bg]',
        '[0:v]scale=1040:585:flags=lanczos,pad=1052:597:6:6:color=white@0.85[fg]',
        '[bg][fg]overlay=(W-w)/2:(H-h)/2[v]',
      ].join(';');

      const ffmpeg9x16 = [
        '-y',
        '-i', out16x9,
        '-filter_complex', filterComplex,
        '-map', '[v]',
        ...(hasAudio ? ['-map', '0:a:0', '-c:a', 'copy'] : []),
        '-c:v', 'libx264',
        '-preset', 'medium',
        '-crf', '20',
        '-pix_fmt', 'yuv420p',
        '-movflags', '+faststart',
        out9x16,
      ];
      runFfmpeg(ffmpeg9x16, '9:16 MP4');
    }

    const dur = probeDurationSec(out16x9);
    console.log(`\n✅ Готово! Тривалість: ${dur.toFixed(1)} с`);
    console.log(`   • 16:9 (сайт / YouTube / Telegram): ${out16x9}`);
    if (BUILD_VERTICAL) {
      console.log(`   • 9:16 (Reels / TikTok / Shorts):   ${out9x16}`);
    }
  } finally {
    if (browser) await browser.close().catch(() => {});
    serverProc.kill('SIGTERM');
    fs.rmSync(TMP_DIR, { recursive: true, force: true });
  }
}

main().catch((err) => {
  console.error('❌ Помилка запису walkthrough:', err);
  process.exit(1);
});
