#!/usr/bin/env node
/**
 * Генератор YouTube-обкладинки (1280×720 PNG) для walkthrough-відео «Лапо-Місія».
 * Використовує лише автентичні асети гри: Казкову Долину, іконку Цуценяти Тосі та Букварні кубики.
 *
 * Використання:
 *   cd e2e-playwright && node walkthrough/render_thumbnail.mjs
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from '@playwright/test';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..', '..');
const OUT_DIR = path.join(REPO_ROOT, 'media', 'walkthrough');
const OUT_PNG = path.join(OUT_DIR, 'lapo_misiya_youtube_thumbnail_1280x720.png');

const VALLEY_BG = path.join(REPO_ROOT, 'shared-assets', 'storybook', 'valley_storybook_day_v3.webp');
const TOSIA_ICON = path.join(REPO_ROOT, 'ipad-app', 'public', 'icons', 'icon-512x512.png');
const BANANA_SVG = path.join(REPO_ROOT, 'shared-assets', 'svg', 'img_banana.svg');

function toDataUri(filePath, mime) {
  const b64 = fs.readFileSync(filePath).toString('base64');
  return `data:${mime};base64,${b64}`;
}

function buildHtml({ valleyUri, tosiaUri, bananaUri }) {
  return `<!doctype html>
<html lang="uk">
<head>
<meta charset="utf-8" />
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: 1280px;
    height: 720px;
    overflow: hidden;
    font-family: "SF Pro Rounded", "Nunito", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
  }
  .canvas {
    position: relative;
    width: 1280px;
    height: 720px;
    background: #0F172A;
    overflow: hidden;
  }
  .bg-valley {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transform: scale(1.03);
    filter: saturate(1.12) contrast(1.04);
  }
  .scrim {
    position: absolute;
    inset: 0;
    background:
      linear-gradient(96deg,
        rgba(15, 23, 42, 0.88) 0%,
        rgba(15, 23, 42, 0.74) 40%,
        rgba(15, 23, 42, 0.24) 68%,
        rgba(15, 23, 42, 0.06) 100%),
      radial-gradient(circle at 80% 35%, rgba(251, 191, 36, 0.22), transparent 55%);
  }
  .left-col {
    position: absolute;
    left: 56px;
    top: 46px;
    bottom: 46px;
    width: 670px;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    z-index: 10;
  }
  .top-badge {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    align-self: flex-start;
    background: linear-gradient(180deg, #FDE047 0%, #FBBF24 100%);
    color: #78350F;
    font-size: 23px;
    font-weight: 900;
    letter-spacing: 0.6px;
    padding: 10px 24px;
    border-radius: 999px;
    border: 3px solid #FEF9C3;
    box-shadow: 0 10px 26px rgba(15, 23, 42, 0.42);
  }
  .headline-wrap {
    margin-top: 8px;
  }
  .brand-kicker {
    font-size: 32px;
    font-weight: 900;
    color: #7DD3FC;
    letter-spacing: 0.4px;
    text-shadow: 0 4px 14px rgba(15, 23, 42, 0.65);
    margin-bottom: 4px;
  }
  .headline {
    font-size: 92px;
    font-weight: 900;
    line-height: 0.98;
    color: #FFFFFF;
    letter-spacing: -1px;
    text-shadow:
      0 6px 0 rgba(15, 23, 42, 0.65),
      0 14px 32px rgba(15, 23, 42, 0.55);
  }
  .headline .accent {
    color: #FDE047;
  }
  .bukvar-row {
    display: inline-flex;
    align-items: center;
    gap: 14px;
    background: rgba(255, 255, 255, 0.96);
    padding: 16px 26px 24px 26px;
    border-radius: 30px;
    box-shadow: 0 16px 36px rgba(15, 23, 42, 0.45);
    border: 4px solid rgba(255, 255, 255, 0.95);
    align-self: flex-start;
    position: relative;
  }
  .syllable-group {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
  }
  .tiles {
    display: flex;
    gap: 10px;
  }
  .tile {
    width: 76px;
    height: 76px;
    border-radius: 20px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 46px;
    font-weight: 900;
    color: #FFFFFF;
    text-shadow: 0 3px 0 rgba(15, 23, 42, 0.25);
  }
  .tile.cons {
    background: linear-gradient(180deg, #38BDF8 0%, #2563EB 100%);
    box-shadow: 0 6px 0 #1D4ED8;
  }
  .tile.vow {
    background: linear-gradient(180deg, #FB7185 0%, #E11D48 100%);
    box-shadow: 0 6px 0 #BE123C;
  }
  .arc {
    width: 150px;
    height: 14px;
  }
  .pills-row {
    display: flex;
    gap: 12px;
    flex-wrap: nowrap;
  }
  .pill {
    background: rgba(15, 23, 42, 0.74);
    border: 2.5px solid rgba(255, 255, 255, 0.34);
    backdrop-filter: blur(8px);
    color: #FFFFFF;
    font-size: 22px;
    font-weight: 800;
    padding: 10px 20px;
    border-radius: 999px;
    box-shadow: 0 8px 20px rgba(15, 23, 42, 0.35);
    white-space: nowrap;
  }
  .pill.highlight {
    background: rgba(14, 165, 233, 0.88);
    border-color: #BAE6FD;
  }

  /* Права зона: Тося + картка нової гри «Пам’ять» (правий нижній кут чистий для плашки 0:47 YouTube) */
  .right-col {
    position: absolute;
    right: 46px;
    top: 44px;
    width: 490px;
    height: 580px;
    z-index: 10;
  }
  .tosia-badge {
    position: absolute;
    right: 12px;
    top: 10px;
    width: 318px;
    height: 318px;
    border-radius: 50%;
    padding: 10px;
    background: linear-gradient(135deg, #FEF08A 0%, #FBBF24 55%, #F59E0B 100%);
    box-shadow:
      0 22px 52px rgba(15, 23, 42, 0.52),
      0 0 0 8px rgba(255, 255, 255, 0.88);
  }
  .tosia-badge img {
    width: 100%;
    height: 100%;
    border-radius: 50%;
    display: block;
    object-fit: cover;
  }
  .new-ribbon {
    position: absolute;
    left: -26px;
    top: -12px;
    background: linear-gradient(180deg, #34D399 0%, #059669 100%);
    color: #FFFFFF;
    font-size: 21px;
    font-weight: 900;
    padding: 8px 20px;
    border-radius: 999px;
    border: 3px solid #ECFDF5;
    box-shadow: 0 10px 24px rgba(15, 23, 42, 0.38);
    transform: rotate(-7deg);
  }
  .memory-pair {
    position: absolute;
    left: -18px;
    bottom: 34px;
    display: flex;
    gap: 12px;
    transform: rotate(-4deg);
  }
  .mem-card {
    width: 162px;
    height: 162px;
    background: #FFFFFF;
    border-radius: 26px;
    border: 5px solid #22C55E;
    box-shadow: 0 16px 34px rgba(15, 23, 42, 0.44);
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    position: relative;
  }
  .mem-card.pic {
    transform: rotate(7deg) translateY(10px);
  }
  .mem-star {
    position: absolute;
    top: 8px;
    right: 10px;
    font-size: 20px;
  }
  .mem-word {
    font-size: 32px;
    font-weight: 900;
    letter-spacing: 0.5px;
    margin-bottom: 4px;
  }
  .mem-word .c { color: #2563EB; }
  .mem-word .v { color: #E11D48; }
  .mem-card img {
    width: 108px;
    height: 108px;
    object-fit: contain;
  }
  .sparkle {
    position: absolute;
    font-size: 34px;
    filter: drop-shadow(0 4px 10px rgba(15, 23, 42, 0.45));
  }
  .sp1 { right: 328px; top: 18px; }
  .sp2 { right: 6px; top: 326px; font-size: 30px; }
</style>
</head>
<body>
  <div class="canvas">
    <img class="bg-valley" src="${valleyUri}" alt="" />
    <div class="scrim"></div>

    <div class="left-col">
      <div class="top-badge">🐾 УКРАЇНСЬКИЙ БУКВАР · 3–6 РОКІВ</div>

      <div class="headline-wrap">
        <div class="brand-kicker">ЛАПО-МІСІЯ · ОГЛЯД ГРИ</div>
        <h1 class="headline">Вчимося<br/><span class="accent">читати!</span></h1>
      </div>

      <div class="bukvar-row">
        <div class="syllable-group">
          <div class="tiles">
            <div class="tile cons">М</div>
            <div class="tile vow">А</div>
          </div>
          <svg class="arc" viewBox="0 0 150 14"><path d="M8 2 Q75 18 142 2" fill="none" stroke="#F59E0B" stroke-width="5.5" stroke-linecap="round"/></svg>
        </div>
        <div class="syllable-group">
          <div class="tiles">
            <div class="tile cons">М</div>
            <div class="tile vow">А</div>
          </div>
          <svg class="arc" viewBox="0 0 150 14"><path d="M8 2 Q75 18 142 2" fill="none" stroke="#F59E0B" stroke-width="5.5" stroke-linecap="round"/></svg>
        </div>
      </div>

      <div class="pills-row">
        <span class="pill highlight">🎮 5 мініігор</span>
        <span class="pill">✈️ 100% офлайн</span>
        <span class="pill">🛡️ Без реклами</span>
      </div>
    </div>

    <div class="right-col">
      <span class="sparkle sp1">✨</span>
      <span class="sparkle sp2">⭐</span>
      <div class="tosia-badge">
        <img src="${tosiaUri}" alt="Цуценя Тося" />
        <div class="new-ribbon">✨ НОВА ДОЛИНА</div>
      </div>
      <div class="memory-pair">
        <div class="mem-card">
          <span class="mem-star">⭐</span>
          <div class="mem-word"><span class="c">Б</span><span class="v">А</span><span class="c">Н</span><span class="v">А</span><span class="c">Н</span></div>
          <svg width="112" height="12" viewBox="0 0 112 12">
            <path d="M4 2 Q26 13 48 2" fill="none" stroke="#F59E0B" stroke-width="4" stroke-linecap="round"/>
            <path d="M52 2 Q80 13 108 2" fill="none" stroke="#F59E0B" stroke-width="4" stroke-linecap="round"/>
          </svg>
        </div>
        <div class="mem-card pic">
          <span class="mem-star">⭐</span>
          <img src="${bananaUri}" alt="Банан" />
        </div>
      </div>
    </div>
  </div>
</body>
</html>`;
}

async function main() {
  fs.mkdirSync(OUT_DIR, { recursive: true });
  const html = buildHtml({
    valleyUri: toDataUri(VALLEY_BG, 'image/webp'),
    tosiaUri: toDataUri(TOSIA_ICON, 'image/png'),
    bananaUri: toDataUri(BANANA_SVG, 'image/svg+xml'),
  });

  const browser = await chromium.launch({ headless: true });
  try {
    const page = await browser.newPage({ viewport: { width: 1280, height: 720 }, deviceScaleFactor: 1 });
    await page.setContent(html, { waitUntil: 'load' });
    await page.screenshot({ path: OUT_PNG, type: 'png' });
    console.log(`✅ Обкладинку збережено: ${OUT_PNG}`);
  } finally {
    await browser.close();
  }
}

main().catch((err) => {
  console.error('❌ Помилка рендеру обкладинки:', err);
  process.exit(1);
});
