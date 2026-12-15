import { expect, test } from '@playwright/test';
import { attachErrorCollector, dismissWelcomeSplash } from './helpers';

const PROGRESS_KEY = 'paw_reading_progress_v3';

test.describe('Gameplay Smoke (Balloons +1 star & persistence across reload)', () => {
  test('проходження раунду в «Повітряних кульках» нараховує зірочку і зберігає прогрес після reload', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1112, height: 834 });
    const errors = attachErrorCollector(page);

    await page.goto('/', { waitUntil: 'domcontentloaded' });
    await dismissWelcomeSplash(page, true);
    await expect(page.locator('#valley-stars-val')).toHaveText('0');

    // Заходимо в «Повітряні кульки»
    await page.locator('button.quick-jump-pill[data-jump="balloons"]').click();
    const starsEl = page.locator('#balloon-stars');
    await expect(starsEl).toBeVisible();
    await expect(starsEl).toHaveText('0');

    // Чекаємо завершення вступного озвучення, виклику launchBalloonsFlight() і першого кадру tick120Hz
    const balloonButtons = page.locator('#ipad-stage button:not(.mascot-canvas-btn):has(canvas)');
    await expect(balloonButtons).toHaveCount(3);
    await expect
      .poll(
        async () =>
          balloonButtons.evaluateAll((els) =>
            els.filter((el) => {
              const htmlEl = el as HTMLElement;
              return (
                htmlEl.style.opacity === '1' &&
                htmlEl.style.pointerEvents === 'auto' &&
                htmlEl.style.transform.includes('translate3d(')
              );
            }).length
          ),
        { timeout: 20_000, message: 'Очікувалися 3 активні кульки у польоті після вступної підказки' }
      )
      .toBe(3);

    // Тапаємо по кульках у видимій зоні viewport до нарахування першої зірочки (1 із 3 гарантовано правильна)
    let starsAwarded = 0;
    for (let attempt = 0; attempt < 6 && starsAwarded < 1; attempt++) {
      for (let i = 0; i < 3; i++) {
        const currentStars = Number((await starsEl.textContent()) || '0');
        if (currentStars >= 1) {
          starsAwarded = currentStars;
          break;
        }
        const box = await balloonButtons.nth(i).boundingBox();
        if (box && box.width > 20 && box.height > 20) {
          const cx = box.x + box.width * 0.5;
          const cy = box.y + box.height * 0.42;
          if (cy > 95 && cy < 760 && cx > 20 && cx < 1090) {
            await page.mouse.click(cx, cy);
            await page.waitForTimeout(180);
          }
        }
      }
      starsAwarded = Number((await starsEl.textContent()) || '0');
    }

    expect(starsAwarded).toBeGreaterThanOrEqual(1);

    // Перевіряємо запис у localStorage
    const savedBeforeReload = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : null;
    }, PROGRESS_KEY);
    expect(savedBeforeReload?.totalStars).toBe(starsAwarded);
    const recordedItems =
      (savedBeforeReload?.masteredItems?.length || 0) + (savedBeforeReload?.practiceItems?.length || 0);
    expect(recordedItems).toBeGreaterThanOrEqual(1);

    // Повертаємося в Долину Пригод і перезавантажуємо сторінку
    await page.locator('#btn-home').click();
    await expect(page.locator('#valley-stars-val')).toHaveText(String(starsAwarded));

    await page.reload({ waitUntil: 'domcontentloaded' });
    await dismissWelcomeSplash(page, false);
    await expect(page.locator('#valley-stars-val')).toHaveText(String(starsAwarded));

    const savedAfterReload = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : null;
    }, PROGRESS_KEY);
    expect(savedAfterReload?.totalStars).toBe(starsAwarded);

    expect(errors).toEqual([]);
  });
});
