#!/usr/bin/env node
/**
 * Reproducible Google Play Store creative generator for «Лапо-Місія» (com.orbitatomlab.lapomisiya).
 *
 * Generates:
 *  1. store/google-play/assets/icon-512x512.png (512x512, 32-bit RGBA PNG, <= 1 MB)
 *  2. store/google-play/assets/feature-graphic-{uk,en}-1024x500.png (1024x500, 24-bit RGB PNG, no alpha)
 *  3. store/google-play/screenshots/{uk,en}/{phone,tablet-7,tablet-10}/*.png
 *     (24-bit RGB PNG, no alpha, min 1080px shorter side, 9:16 portrait or 16:9 landscape)
 *
 * Usage:
 *   node tools/generate_google_play_creatives.mjs [--feature-only | --screenshots-only | --icon-only]
 */

import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '..');

const require = createRequire(import.meta.url);
const { chromium } = require(path.join(REPO_ROOT, 'e2e-playwright', 'node_modules', '@playwright/test'));

const STORE_DIR = path.join(REPO_ROOT, 'store', 'google-play');
const ASSETS_DIR = path.join(STORE_DIR, 'assets');
const RAW_SHOTS_DIR = path.join(STORE_DIR, 'screenshots', 'raw');
const OUT_SHOTS_DIR = path.join(STORE_DIR, 'screenshots');

const FONT_SYSTEM_PATH = '/System/Library/Fonts/SFNSRounded.ttf';

function getEmbeddedFontCss() {
  if (fs.existsSync(FONT_SYSTEM_PATH)) {
    const b64 = fs.readFileSync(FONT_SYSTEM_PATH).toString('base64');
    return `
      @font-face {
        font-family: 'LapoRounded';
        src: url('data:font/ttf;base64,${b64}') format('truetype');
        font-weight: 100 900;
        font-style: normal;
      }
    `;
  }
  return '';
}

function readSvgInline(relPath) {
  const full = path.join(REPO_ROOT, relPath);
  return fs.readFileSync(full, 'utf8').replace(/<\?xml[^>]*\?>\s*/g, '');
}

function toDataUriPng(filePath) {
  const buf = fs.readFileSync(filePath);
  return `data:image/png;base64,${buf.toString('base64')}`;
}

function convertPngFormat(srcPng, dstPng, pixFmt) {
  fs.mkdirSync(path.dirname(dstPng), { recursive: true });
  execFileSync(
    'ffmpeg',
    ['-y', '-loglevel', 'error', '-i', srcPng, '-vf', `format=${pixFmt}`, '-pix_fmt', pixFmt, dstPng],
    { stdio: 'inherit' },
  );
}

function ensureIcon512() {
  const src = path.join(REPO_ROOT, 'shared-assets', 'icons', 'icon-512x512.png');
  const dst = path.join(ASSETS_DIR, 'icon-512x512.png');
  convertPngFormat(src, dst, 'rgba');
  console.log(`✓ App Icon (32-bit RGBA 512x512): ${path.relative(REPO_ROOT, dst)}`);
}

function buildFeatureGraphicHtml(locale) {
  const isUk = locale === 'uk';
  const titleMain = isUk ? 'Лапо-Місія' : 'Lapo-Misiya';
  const subtitle = isUk ? 'Український Буквар для малюків' : 'Ukrainian Reading for Kids';
  const mascotSvg = readSvgInline('shared-assets/svg/ic_launcher_foreground.svg');
  const fontCss = getEmbeddedFontCss();

  return `<!DOCTYPE html>
<html lang="${locale}">
<head>
<meta charset="utf-8" />
<style>
  ${fontCss}
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: 1024px;
    height: 500px;
    overflow: hidden;
    font-family: 'LapoRounded', ui-rounded, 'SF Pro Rounded', 'Arial Rounded MT Bold', system-ui, sans-serif;
    background: #38BDF8;
    -webkit-font-smoothing: antialiased;
  }
  .canvas {
    position: relative;
    width: 1024px;
    height: 500px;
    background: linear-gradient(180deg, #1EB8F5 0%, #5CD0FB 42%, #BAE6FD 76%, #FEF3C7 100%);
    overflow: hidden;
  }
  /* Sun with soft storybook rings */
  .sun-glow {
    position: absolute;
    left: 24px;
    top: -12px;
    width: 184px;
    height: 184px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(254,240,138,0.92) 0%, rgba(253,224,71,0.45) 45%, rgba(253,224,71,0) 72%);
  }
  .sun-core {
    position: absolute;
    left: 72px;
    top: 34px;
    width: 88px;
    height: 88px;
    border-radius: 50%;
    background: linear-gradient(145deg, #FEF08A 0%, #FACC15 65%, #F59E0B 100%);
    box-shadow: 0 0 0 14px rgba(254, 240, 138, 0.34);
  }

  /* Valley SVG backdrop */
  .valley-bg {
    position: absolute;
    inset: 0;
    width: 1024px;
    height: 500px;
  }

  /* Mascot container — generous safe area */
  .mascot-stage {
    position: absolute;
    left: 28px;
    top: 72px;
    width: 370px;
    height: 376px;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .mascot-aura {
    position: absolute;
    width: 380px;
    height: 380px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(255,255,255,0.62) 0%, rgba(254,249,195,0.34) 40%, rgba(255,255,255,0) 68%);
    top: 10px;
  }
  .mascot-shadow {
    position: absolute;
    bottom: 24px;
    width: 218px;
    height: 30px;
    border-radius: 50%;
    background: rgba(6, 95, 70, 0.24);
    filter: blur(6px);
  }
  .mascot-svg-wrap {
    position: relative;
    width: 470px;
    height: 470px;
    margin-top: -10px;
    filter: drop-shadow(0 14px 20px rgba(15, 23, 42, 0.22));
  }
  .mascot-svg-wrap svg {
    width: 100%;
    height: 100%;
    display: block;
  }

  /* Right content lockup — strictly inside safe margins (x: 386..944, y: 46..454) */
  .hero-copy {
    position: absolute;
    left: 384px;
    top: 46px;
    width: 556px;
    height: 404px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 20px;
    z-index: 5;
  }

  .title-block {
    text-align: center;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 12px;
  }

  .brand-title {
    font-size: ${isUk ? '78px' : '76px'};
    font-weight: 900;
    line-height: 1.02;
    letter-spacing: -0.015em;
    color: #FFFFFF;
    text-shadow:
      0 4px 0 #0369A1,
      0 7px 0 rgba(12, 74, 110, 0.42),
      0 14px 26px rgba(12, 74, 110, 0.28);
    display: inline-flex;
    align-items: flex-start;
  }
  .brand-tm {
    font-size: 22px;
    font-weight: 800;
    margin-top: 6px;
    margin-left: 2px;
    color: #FEF08A;
    text-shadow: 0 2px 0 #0369A1;
  }

  .subtitle-pill {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    padding: 10px 26px;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.94);
    border: 3px solid #FDE047;
    box-shadow: 0 8px 20px rgba(12, 74, 110, 0.16);
    font-size: 25px;
    font-weight: 800;
    color: #0F172A;
    letter-spacing: 0.005em;
  }

  /* 3D Bukvar syllable tiles: М + А = МА */
  .tiles-row {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 14px;
    margin-top: 6px;
  }

  .tile {
    position: relative;
    height: 92px;
    border-radius: 24px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 52px;
    font-weight: 900;
    letter-spacing: 0.02em;
    box-shadow: 0 12px 22px rgba(15, 23, 42, 0.20);
  }
  .tile::before {
    content: '';
    position: absolute;
    left: 12px;
    right: 12px;
    top: 7px;
    height: 18px;
    border-radius: 999px;
    background: linear-gradient(180deg, rgba(255,255,255,0.48) 0%, rgba(255,255,255,0) 100%);
  }

  .tile-consonant {
    width: 92px;
    color: #FFFFFF;
    background: linear-gradient(180deg, #60A5FA 0%, #2563EB 100%);
    border: 3px solid rgba(255, 255, 255, 0.72);
    border-bottom: 8px solid #1D4ED8;
    text-shadow: 0 2px 0 rgba(30, 58, 138, 0.45);
    transform: rotate(-3deg);
  }

  .tile-vowel {
    width: 92px;
    color: #FFFFFF;
    background: linear-gradient(180deg, #FB7185 0%, #E11D48 100%);
    border: 3px solid rgba(255, 255, 255, 0.72);
    border-bottom: 8px solid #9F1239;
    text-shadow: 0 2px 0 rgba(136, 19, 55, 0.45);
    transform: rotate(2.5deg);
  }

  .tile-result {
    width: 156px;
    color: #451A03;
    background: linear-gradient(180deg, #FEF08A 0%, #FBBF24 55%, #F59E0B 100%);
    border: 3.5px solid #FFFFFF;
    border-bottom: 8px solid #B45309;
    text-shadow: 0 1px 0 rgba(255, 255, 255, 0.55);
    transform: rotate(-1.5deg);
  }

  .tile-op {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.92);
    color: #0369A1;
    font-size: 28px;
    font-weight: 900;
    display: flex;
    align-items: center;
    justify-content: center;
    box-shadow: 0 6px 14px rgba(15, 23, 42, 0.14);
  }

  .studio-tag {
    position: absolute;
    right: 42px;
    bottom: 24px;
    font-size: 16px;
    font-weight: 800;
    letter-spacing: 0.04em;
    color: rgba(255, 255, 255, 0.92);
    text-shadow: 0 2px 6px rgba(6, 78, 59, 0.45);
    z-index: 6;
  }
</style>
</head>
<body>
  <div class="canvas">
    <div class="sun-glow"></div>
    <div class="sun-core"></div>

    <!-- Adventure Valley hills, clouds, wooden bridge accent, wildflowers & sparkles -->
    <svg class="valley-bg" viewBox="0 0 1024 500" xmlns="http://www.w3.org/2000/svg">
      <!-- Fluffy clouds -->
      <g fill="#FFFFFF" opacity="0.90">
        <path d="M210 92 C210 74 226 62 246 65 C254 49 278 46 293 58 C309 54 328 66 328 84 C328 96 318 104 304 104 L224 104 C215 104 210 99 210 92 Z"/>
        <path d="M824 80 C824 65 838 55 854 57 C862 43 884 40 897 51 C911 48 928 58 928 73 C928 84 919 91 907 91 L836 91 C829 91 824 87 824 80 Z"/>
        <path d="M518 60 C518 50 528 43 540 45 C546 35 562 33 572 41 C582 39 594 47 594 57 C594 64 587 69 578 69 L527 69 C521 69 518 65 518 60 Z" opacity="0.72"/>
      </g>

      <!-- Subtle pastel balloons in far right sky (clear of subtitle pill) -->
      <g opacity="0.92">
        <!-- Coral balloon -->
        <path d="M976 168 Q970 208 978 242" stroke="#FFFFFF" stroke-width="2.2" fill="none" opacity="0.75"/>
        <ellipse cx="976" cy="134" rx="25" ry="31" fill="#FB7185"/>
        <ellipse cx="967" cy="123" rx="6.5" ry="11" fill="#FFFFFF" opacity="0.38" transform="rotate(-18 967 123)"/>
        <polygon points="972,165 980,165 976,171" fill="#E11D48"/>
        <!-- Lavender balloon -->
        <path d="M946 218 Q950 248 944 276" stroke="#FFFFFF" stroke-width="2" fill="none" opacity="0.65"/>
        <ellipse cx="946" cy="194" rx="18" ry="23" fill="#A78BFA"/>
        <ellipse cx="940" cy="186" rx="4.5" ry="8" fill="#FFFFFF" opacity="0.38" transform="rotate(-18 940 186)"/>
        <polygon points="943,217 949,217 946,222" fill="#7C3AED"/>
      </g>

      <!-- Far soft hills -->
      <path d="M0 366 Q220 272 470 338 T1024 316 L1024 500 L0 500 Z" fill="#6EE7B7"/>
      <!-- Mid valley emerald meadow -->
      <path d="M0 398 Q260 326 560 388 T1024 362 L1024 500 L0 500 Z" fill="#34D399"/>
      <!-- Curving sunny trail through the valley -->
      <path d="M292 500 C338 446 430 412 522 418 C620 424 686 456 766 500 Z" fill="#FDE68A" opacity="0.72"/>
      <!-- Foreground lush rolling grass -->
      <path d="M0 430 Q180 392 380 442 T820 434 Q932 416 1024 438 L1024 500 L0 500 Z" fill="#10B981"/>
      <path d="M0 468 Q280 444 580 472 T1024 458 L1024 500 L0 500 Z" fill="#059669" opacity="0.58"/>

      <!-- Tiny cheerful meadow flowers -->
      <g>
        <circle cx="84" cy="444" r="5" fill="#FFFFFF"/><circle cx="84" cy="444" r="2.3" fill="#FACC15"/>
        <circle cx="122" cy="462" r="4.5" fill="#FDE047"/><circle cx="122" cy="462" r="2" fill="#F97316"/>
        <circle cx="358" cy="464" r="5" fill="#FFFFFF"/><circle cx="358" cy="464" r="2.3" fill="#FB7185"/>
        <circle cx="442" cy="452" r="4" fill="#FEF08A"/><circle cx="442" cy="452" r="1.8" fill="#F59E0B"/>
        <circle cx="712" cy="458" r="5" fill="#FFFFFF"/><circle cx="712" cy="458" r="2.2" fill="#FACC15"/>
        <circle cx="792" cy="446" r="4.5" fill="#FBCFE8"/><circle cx="792" cy="446" r="2" fill="#EC4899"/>
      </g>

      <!-- Twinkling stars around Tosia & the golden tile -->
      <g fill="#FEF08A" stroke="#F59E0B" stroke-width="1.5" stroke-linejoin="round">
        <path d="M366 138 L371 151 L384 156 L371 161 L366 174 L361 161 L348 156 L361 151 Z"/>
        <path d="M936 276 L940 286 L950 290 L940 294 L936 304 L932 294 L922 290 L932 286 Z"/>
        <path d="M72 232 L75 240 L83 243 L75 246 L72 254 L69 246 L61 243 L69 240 Z" opacity="0.9"/>
      </g>
    </svg>

    <!-- Mascot: Цуценя Тося -->
    <div class="mascot-stage">
      <div class="mascot-aura"></div>
      <div class="mascot-shadow"></div>
      <div class="mascot-svg-wrap">${mascotSvg}</div>
    </div>

    <!-- Brand title, subtitle & 3D Bukvar tiles -->
    <div class="hero-copy">
      <div class="title-block">
        <div class="brand-title">${titleMain}<span class="brand-tm">™</span></div>
        <div class="subtitle-pill">${subtitle}</div>
      </div>

      <div class="tiles-row">
        <div class="tile tile-consonant">М</div>
        <div class="tile-op">+</div>
        <div class="tile tile-vowel">А</div>
        <div class="tile-op">=</div>
        <div class="tile tile-result">МА</div>
      </div>
    </div>

    <div class="studio-tag">OrbitAtomLab</div>
  </div>
</body>
</html>`;
}

const SCREENSHOT_CARDS = [
  {
    id: '01_valley',
    bg: 'linear-gradient(160deg, #0EA5E9 0%, #38BDF8 45%, #34D399 100%)',
    accent: '#FDE047',
    uk: {
      title: 'Казкова Долина Пригод',
      sub: '4 ігри Букваря з Цуценям Тосею',
    },
    en: {
      title: 'Adventure Valley',
      sub: '4 Ukrainian reading games with Tosia',
    },
  },
  {
    id: '02_bridge',
    bg: 'linear-gradient(160deg, #0284C7 0%, #38BDF8 50%, #2DD4BF 100%)',
    accent: '#FDE047',
    uk: {
      title: 'Місток складів',
      sub: 'Зливаємо літери у перші склади: М + А = МА',
    },
    en: {
      title: 'Syllable Bridge',
      sub: 'Blend Ukrainian letters smoothly: М + А = МА',
    },
  },
  {
    id: '03_balloons',
    bg: 'linear-gradient(160deg, #6366F1 0%, #38BDF8 55%, #7DD3FC 100%)',
    accent: '#FDE047',
    uk: {
      title: 'Повітряні кульки',
      sub: 'Впізнаємо склади на слух і за виглядом',
    },
    en: {
      title: 'Balloon Pop',
      sub: 'Spot and pop syllables by sight & sound',
    },
  },
  {
    id: '04_train',
    bg: 'linear-gradient(160deg, #059669 0%, #10B981 48%, #34D399 100%)',
    accent: '#FEF08A',
    uk: {
      title: 'Складовий потяг',
      sub: 'Зчіплюємо вагончики та читаємо слова',
    },
    en: {
      title: 'Syllable Train',
      sub: 'Couple train cars to build full words',
    },
  },
  {
    id: '05_words',
    bg: 'linear-gradient(160deg, #EA580C 0%, #F59E0B 52%, #FBBF24 100%)',
    accent: '#FFFFFF',
    uk: {
      title: 'Склади слово',
      sub: '60 українських слів із живими ілюстраціями',
    },
    en: {
      title: 'Word Builder',
      sub: '60 Ukrainian words with playful illustrations',
    },
  },
  {
    id: '06_album',
    bg: 'linear-gradient(160deg, #7C3AED 0%, #A855F7 52%, #EC4899 100%)',
    accent: '#FEF08A',
    uk: {
      title: 'Альбом друзів',
      sub: 'Колекція відкритих слів • 100% офлайн',
    },
    en: {
      title: 'Friends Album',
      sub: 'Collect all 60 unlocked words • 100% offline',
    },
  },
];

function buildScreenshotCardHtml({ locale, formFactor, card, rawDataUri, isLandscape }) {
  const copy = card[locale];
  const fontCss = getEmbeddedFontCss();
  const width = isLandscape ? 1920 : 1080;
  const height = isLandscape ? 1080 : 1920;
  const brandLabel = locale === 'uk' ? 'Лапо-Місія™' : 'Lapo-Misiya™';
  const mascotSvg = readSvgInline('shared-assets/svg/ic_launcher_foreground.svg');

  if (isLandscape) {
    // 16:9 Tablet Showcase (1920 x 1080)
    const bezelRadius = formFactor === 'tablet-7' ? 38 : 34;
    const bezelPad = formFactor === 'tablet-7' ? 18 : 20;
    return `<!DOCTYPE html>
<html lang="${locale}">
<head>
<meta charset="utf-8" />
<style>
  ${fontCss}
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: ${width}px;
    height: ${height}px;
    overflow: hidden;
    font-family: 'LapoRounded', ui-rounded, 'SF Pro Rounded', 'Arial Rounded MT Bold', system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }
  .card {
    position: relative;
    width: ${width}px;
    height: ${height}px;
    background: ${card.bg};
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 40px 64px 44px;
    gap: 24px;
    overflow: hidden;
  }
  .orb {
    position: absolute;
    border-radius: 50%;
    background: rgba(255,255,255,0.14);
    pointer-events: none;
  }
  .orb-1 { width: 520px; height: 520px; top: -210px; left: -140px; }
  .orb-2 { width: 460px; height: 460px; bottom: -200px; right: -120px; }
  .header {
    position: relative;
    z-index: 2;
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
  }
  .text-col {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .title {
    font-size: 62px;
    font-weight: 900;
    line-height: 1.06;
    color: #FFFFFF;
    text-shadow: 0 4px 16px rgba(15, 23, 42, 0.22);
  }
  .sub {
    font-size: 32px;
    font-weight: 700;
    color: ${card.accent};
    text-shadow: 0 2px 10px rgba(15, 23, 42, 0.22);
  }
  .brand-chip {
    display: inline-flex;
    align-items: center;
    gap: 12px;
    padding: 10px 24px 10px 14px;
    border-radius: 999px;
    background: rgba(255,255,255,0.92);
    box-shadow: 0 10px 24px rgba(15,23,42,0.16);
    flex-shrink: 0;
  }
  .brand-chip-icon {
    width: 52px;
    height: 52px;
    border-radius: 50%;
    background: linear-gradient(180deg, #38BDF8 0%, #BAE6FD 100%);
    overflow: hidden;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .brand-chip-icon svg { width: 64px; height: 64px; }
  .brand-chip-text {
    font-size: 26px;
    font-weight: 900;
    color: #0F172A;
  }
  .device-wrap {
    position: relative;
    z-index: 2;
    flex: 1;
    width: 100%;
    min-height: 0;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .bezel {
    height: 100%;
    max-width: 100%;
    padding: ${bezelPad}px;
    border-radius: ${bezelRadius}px;
    background: linear-gradient(145deg, #1E293B 0%, #0F172A 100%);
    box-shadow:
      0 28px 60px rgba(15, 23, 42, 0.42),
      0 0 0 3px rgba(255, 255, 255, 0.22),
      inset 0 1px 0 rgba(255, 255, 255, 0.2);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .bezel img {
    height: 100%;
    width: auto;
    max-width: 100%;
    border-radius: ${bezelRadius - 14}px;
    display: block;
    object-fit: contain;
    background: #0F172A;
  }
</style>
</head>
<body>
  <div class="card">
    <div class="orb orb-1"></div>
    <div class="orb orb-2"></div>
    <div class="header">
      <div class="text-col">
        <div class="title">${copy.title}</div>
        <div class="sub">${copy.sub}</div>
      </div>
      <div class="brand-chip">
        <div class="brand-chip-icon">${mascotSvg}</div>
        <div class="brand-chip-text">${brandLabel}</div>
      </div>
    </div>
    <div class="device-wrap">
      <div class="bezel">
        <img src="${rawDataUri}" alt="" />
      </div>
    </div>
  </div>
</body>
</html>`;
  }

  // 9:16 Portrait Phone Showcase (1080 x 1920)
  return `<!DOCTYPE html>
<html lang="${locale}">
<head>
<meta charset="utf-8" />
<style>
  ${fontCss}
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: ${width}px;
    height: ${height}px;
    overflow: hidden;
    font-family: 'LapoRounded', ui-rounded, 'SF Pro Rounded', 'Arial Rounded MT Bold', system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }
  .card {
    position: relative;
    width: ${width}px;
    height: ${height}px;
    background: ${card.bg};
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 58px 54px 48px;
    gap: 28px;
    overflow: hidden;
  }
  .orb {
    position: absolute;
    border-radius: 50%;
    background: rgba(255,255,255,0.14);
    pointer-events: none;
  }
  .orb-1 { width: 460px; height: 460px; top: -160px; right: -140px; }
  .orb-2 { width: 520px; height: 520px; bottom: -180px; left: -180px; }
  .header {
    position: relative;
    z-index: 2;
    width: 100%;
    text-align: center;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 14px;
  }
  .brand-chip {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    padding: 8px 22px 8px 12px;
    border-radius: 999px;
    background: rgba(255,255,255,0.92);
    box-shadow: 0 8px 20px rgba(15,23,42,0.16);
  }
  .brand-chip-icon {
    width: 42px;
    height: 42px;
    border-radius: 50%;
    background: linear-gradient(180deg, #38BDF8 0%, #BAE6FD 100%);
    overflow: hidden;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .brand-chip-icon svg { width: 52px; height: 52px; }
  .brand-chip-text {
    font-size: 24px;
    font-weight: 900;
    color: #0F172A;
  }
  .title {
    font-size: 68px;
    font-weight: 900;
    line-height: 1.06;
    color: #FFFFFF;
    text-shadow: 0 4px 18px rgba(15, 23, 42, 0.24);
  }
  .sub {
    font-size: 34px;
    font-weight: 700;
    line-height: 1.24;
    color: ${card.accent};
    max-width: 920px;
    text-shadow: 0 2px 10px rgba(15, 23, 42, 0.22);
  }
  .device-wrap {
    position: relative;
    z-index: 2;
    flex: 1;
    width: 100%;
    min-height: 0;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .bezel {
    height: 100%;
    max-width: 100%;
    padding: 18px;
    border-radius: 56px;
    background: linear-gradient(155deg, #1E293B 0%, #0F172A 100%);
    box-shadow:
      0 32px 68px rgba(15, 23, 42, 0.44),
      0 0 0 3px rgba(255, 255, 255, 0.24),
      inset 0 1px 0 rgba(255, 255, 255, 0.22);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .bezel img {
    height: 100%;
    width: auto;
    max-width: 100%;
    border-radius: 40px;
    display: block;
    object-fit: contain;
    background: #0F172A;
  }
</style>
</head>
<body>
  <div class="card">
    <div class="orb orb-1"></div>
    <div class="orb orb-2"></div>
    <div class="header">
      <div class="brand-chip">
        <div class="brand-chip-icon">${mascotSvg}</div>
        <div class="brand-chip-text">${brandLabel}</div>
      </div>
      <div class="title">${copy.title}</div>
      <div class="sub">${copy.sub}</div>
    </div>
    <div class="device-wrap">
      <div class="bezel">
        <img src="${rawDataUri}" alt="" />
      </div>
    </div>
  </div>
</body>
</html>`;
}

function getPngDimensions(filePath) {
  const buf = fs.readFileSync(filePath);
  const w = buf.readUInt32BE(16);
  const h = buf.readUInt32BE(20);
  return { width: w, height: h };
}

async function renderHtmlToRgb24Png(page, html, width, height, dstPng) {
  await page.setViewportSize({ width, height });
  await page.setContent(html, { waitUntil: 'load' });
  await page.evaluate(() => document.fonts && document.fonts.ready);
  const tmpPng = `${dstPng}.tmp.png`;
  fs.mkdirSync(path.dirname(dstPng), { recursive: true });
  await page.screenshot({ path: tmpPng, type: 'png', omitBackground: false });
  convertPngFormat(tmpPng, dstPng, 'rgb24');
  fs.unlinkSync(tmpPng);
}

async function generateFeatureGraphics(page) {
  for (const locale of ['uk', 'en']) {
    const html = buildFeatureGraphicHtml(locale);
    const dst = path.join(ASSETS_DIR, `feature-graphic-${locale}-1024x500.png`);
    await renderHtmlToRgb24Png(page, html, 1024, 500, dst);
    console.log(`✓ Feature Graphic (${locale.toUpperCase()}, 24-bit RGB 1024x500): ${path.relative(REPO_ROOT, dst)}`);
  }
}

async function generateScreenshotCards(page) {
  const formFactors = ['phone', 'tablet-7', 'tablet-10'];
  let renderedCount = 0;

  for (const formFactor of formFactors) {
    const rawDir = path.join(RAW_SHOTS_DIR, formFactor);
    if (!fs.existsSync(rawDir)) {
      console.warn(`! Skipping ${formFactor}: missing ${path.relative(REPO_ROOT, rawDir)}`);
      continue;
    }

    for (const card of SCREENSHOT_CARDS) {
      const rawPath = path.join(rawDir, `${card.id}.png`);
      if (!fs.existsSync(rawPath)) {
        console.warn(`! Missing raw screenshot: ${path.relative(REPO_ROOT, rawPath)}`);
        continue;
      }

      const { width: rw, height: rh } = getPngDimensions(rawPath);
      const isLandscape = rw >= rh;
      const outW = isLandscape ? 1920 : 1080;
      const outH = isLandscape ? 1080 : 1920;
      const rawDataUri = toDataUriPng(rawPath);

      for (const locale of ['uk', 'en']) {
        const html = buildScreenshotCardHtml({
          locale,
          formFactor,
          card,
          rawDataUri,
          isLandscape,
        });
        const ffTag = formFactor.replace('-', '');
        const fileName = locale === 'en' ? `en_${ffTag}_${card.id}.png` : `${card.id}.png`;
        const dst = path.join(OUT_SHOTS_DIR, locale, formFactor, fileName);
        await renderHtmlToRgb24Png(page, html, outW, outH, dst);
        renderedCount += 1;
      }
      console.log(`✓ Branded cards (${formFactor}/${card.id} -> UK + EN, ${outW}x${outH} RGB24)`);
    }
  }
  console.log(`Done: ${renderedCount} branded screenshot cards generated.`);
}

async function main() {
  const args = new Set(process.argv.slice(2));
  const featureOnly = args.has('--feature-only');
  const screenshotsOnly = args.has('--screenshots-only');
  const iconOnly = args.has('--icon-only');

  if (!featureOnly && !screenshotsOnly) {
    ensureIcon512();
  }
  if (iconOnly) return;

  const browser = await chromium.launch({ headless: true });
  try {
    const page = await browser.newPage({ deviceScaleFactor: 1 });
    if (!screenshotsOnly) {
      await generateFeatureGraphics(page);
    }
    if (!featureOnly) {
      await generateScreenshotCards(page);
    }
  } finally {
    await browser.close();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
