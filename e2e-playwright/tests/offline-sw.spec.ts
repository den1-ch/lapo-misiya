import { expect, test } from '@playwright/test';
import { attachErrorCollector, dismissWelcomeSplash } from './helpers';

const PROGRESS_KEY = 'paw_reading_progress_v3';

const OFFLINE_SEEDED_PROGRESS = {
  totalStars: 12,
  currentStreak: 2,
  bestStreak: 5,
  unlockedWords: ['КІТ', 'МАМА', 'РИБА'],
  masteredItems: ['КІТ', 'МАМА'],
  practiceItems: ['РИБА'],
  roundsEnabled: { 1: true, 2: true, 3: true, 4: true, 5: true },
};

test.describe('Real Offline Service Worker (Chromium + WebKit, sw.js + Cloudflare 308 clean URLs)', () => {
  test('precache, офлайн-перезавантаження /, /privacy, /support, відкриття ігор та кешовані SVG/аудіо без 503', async ({
    context,
    page,
    request,
  }) => {
    // 0. Підтверджуємо реалістичні Cloudflare Pages 308 clean-URL редиректи на тестовому сервері
    const privacy308 = await request.get('/privacy.html', { maxRedirects: 0 });
    expect(privacy308.status()).toBe(308);
    expect(privacy308.headers()['location']).toBe('/privacy');

    const support308 = await request.get('/support.html', { maxRedirects: 0 });
    expect(support308.status()).toBe(308);
    expect(support308.headers()['location']).toBe('/support');

    const errors = attachErrorCollector(page);
    // WebKit сам логує фонову перевірку оновлення /sw.js як console.error, коли мережі немає — це очікувана поведінка браузера, а не помилка застосунку.
    const expectedOfflineSwUpdateErrors: string[] = [];
    let isOfflinePhase = false;
    page.on('console', (msg) => {
      if (msg.type() !== 'error' || !isOfflinePhase) return;
      const url = msg.location()?.url || '';
      if (url.endsWith('/sw.js')) expectedOfflineSwUpdateErrors.push(`console.error: ${msg.text()}`);
    });
    await page.setViewportSize({ width: 1112, height: 834 });
    await page.goto('/', { waitUntil: 'load' });
    await dismissWelcomeSplash(page, true);

    // 1. Чекаємо повного завершення install/precache та переходу Service Worker у стан 'activated'
    const swReady = await page.evaluate(async () => {
      if (!('serviceWorker' in navigator)) return false;
      const reg = await navigator.serviceWorker.ready;
      const active = reg.active;
      if (!active) return false;
      if (active.state === 'activated') return true;
      return await new Promise<boolean>((resolve) => {
        active.addEventListener('statechange', () => {
          if (active.state === 'activated') resolve(true);
        });
        if (active.state === 'activated') resolve(true);
      });
    });
    expect(swReady).toBe(true);

    // Перезавантажуємо сторінку й перевіряємо активний controller та precache у CacheStorage
    await page.reload({ waitUntil: 'load' });
    const swStatus = await page.evaluate(async () => {
      const reg = await navigator.serviceWorker.ready;
      const cacheKeys = await caches.keys();
      return {
        hasActive: Boolean(reg.active),
        hasController: Boolean(navigator.serviceWorker.controller),
        cacheKeys,
      };
    });
    expect(swStatus.hasActive).toBe(true);
    expect(swStatus.hasController).toBe(true);
    expect(swStatus.cacheKeys.some((k) => k.startsWith('pawreading-v4-'))).toBe(true);

    // 2. Засіваємо прогрес гравця перед переходом в офлайн
    await page.evaluate(
      ({ key, data }) => {
        localStorage.setItem(key, JSON.stringify(data));
      },
      { key: PROGRESS_KEY, data: OFFLINE_SEEDED_PROGRESS }
    );

    // 3. Вмикаємо реальний офлайн-режим браузера
    const offlineFailedHttp: string[] = [];
    page.on('response', (resp) => {
      if (resp.status() >= 400) {
        offlineFailedHttp.push(`${resp.status()} ${resp.url()}`);
      }
    });
    isOfflinePhase = true;
    await context.setOffline(true);
    try {
      // 3a. Офлайн-перезавантаження головної сторінки `/` із збереженням прогресу 1:1
      const homeResp = await page.reload({ waitUntil: 'domcontentloaded' });
      expect(homeResp?.status()).toBe(200);
      await dismissWelcomeSplash(page, false);
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      await expect(page.locator('#valley-stars-val')).toHaveText('12');

      // 3a-bis. Відкриття усіх 5 дитячих станцій в реальному офлайні без помилок мережі та битих <img>
      for (const jump of ['bridge', 'balloons', 'train', 'words', 'album'] as const) {
        await page.locator(`button.quick-jump-pill[data-jump="${jump}"]`).click();
        await expect(page.locator('#btn-home')).toBeVisible();
        await expect
          .poll(
            async () =>
              page.evaluate(() =>
                Array.from(document.querySelectorAll<HTMLCanvasElement>('#ipad-stage canvas')).some((c) => {
                  const r = c.getBoundingClientRect();
                  return c.width > 0 && c.height > 0 && r.width > 0 && r.height > 0;
                })
              ),
            { message: `Офлайн: очікувався активний Canvas на екрані ${jump}` }
          )
          .toBe(true);
        await page.locator('#btn-home').click();
        await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      }
      await expect(page.locator('#valley-stars-val')).toHaveText('12');

      const offlineProgress = await page.evaluate((key) => {
        const raw = localStorage.getItem(key);
        return raw ? JSON.parse(raw) : null;
      }, PROGRESS_KEY);
      expect(offlineProgress).toEqual(OFFLINE_SEEDED_PROGRESS);

      // 3b. SVG-асети та аудіо-маніфест віддаються з кешу SW зі статусом 200 (нуль 503)
      const assetChecks = await page.evaluate(async () => {
        const fetchInfo = async (url: string) => {
          const resp = await fetch(url);
          const text = await resp.text();
          return { url, status: resp.status, ok: resp.ok, length: text.length, preview: text.slice(0, 120) };
        };
        const mascot = await fetchInfo('/assets/svg/ic_puppy_mascot.svg');
        const cat = await fetchInfo('/assets/svg/img_cat.svg');
        const manifestResp = await fetch('/assets/audio/audio-manifest.json');
        const manifestJson = manifestResp.ok ? await manifestResp.json() : null;
        const storybookResp = await fetch('/assets/storybook/valley_storybook_day_v3.webp');
        const storybookBytes = (await storybookResp.arrayBuffer()).byteLength;
        return {
          mascot,
          cat,
          manifestStatus: manifestResp.status,
          hasPromptBalloon: Boolean(manifestJson && manifestJson.prompt_balloon),
          hasSndPop: Boolean(manifestJson && manifestJson.snd_pop),
          storybookStatus: storybookResp.status,
          storybookBytes,
        };
      });

      expect(assetChecks.mascot.status).toBe(200);
      expect(assetChecks.mascot.preview).toContain('<svg');
      expect(assetChecks.cat.status).toBe(200);
      expect(assetChecks.cat.preview).toContain('<svg');
      expect(assetChecks.manifestStatus).toBe(200);
      expect(assetChecks.hasPromptBalloon).toBe(true);
      expect(assetChecks.hasSndPop).toBe(true);
      expect(assetChecks.storybookStatus).toBe(200);
      expect(assetChecks.storybookBytes).toBeGreaterThan(4096);

      // 3c. Офлайн-відкриття /privacy та /support (і *.html аліасів) без крашу redirected: true (P0 #5)
      const privacyResp = await page.goto('/privacy', { waitUntil: 'domcontentloaded' });
      expect(privacyResp?.status()).toBe(200);
      await expect(page.locator('h1').first()).toBeVisible();
      expect(await page.title()).toContain('Політика конфіденційності');

      const supportResp = await page.goto('/support', { waitUntil: 'domcontentloaded' });
      expect(supportResp?.status()).toBe(200);
      await expect(page.locator('h1').first()).toBeVisible();
      expect(await page.title()).toContain('Підтримка');

      const privacyHtmlResp = await page.goto('/privacy.html', { waitUntil: 'domcontentloaded' });
      expect(privacyHtmlResp?.status()).toBe(200);
      await expect(page.locator('h1').first()).toBeVisible();

      // Повернення на `/` в офлайні
      const backHomeResp = await page.goto('/', { waitUntil: 'domcontentloaded' });
      expect(backHomeResp?.status()).toBe(200);
      await dismissWelcomeSplash(page, false);
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      await expect(page.locator('#valley-stars-val')).toHaveText('12');
    } finally {
      await context.setOffline(false);
      isOfflinePhase = false;
    }

    expect(offlineFailedHttp, 'Офлайн-режим повернув HTTP >= 400 (наприклад 503)').toEqual([]);
    const unexpectedErrors = [...errors];
    for (const swErr of expectedOfflineSwUpdateErrors) {
      const idx = unexpectedErrors.indexOf(swErr);
      if (idx >= 0) unexpectedErrors.splice(idx, 1);
    }
    expect(unexpectedErrors).toEqual([]);
  });
});
