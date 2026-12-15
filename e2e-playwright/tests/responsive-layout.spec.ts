import { expect, test } from '@playwright/test';
import { assertInsideViewport, attachErrorCollector, dismissWelcomeSplash } from './helpers';

const VIEWPORTS = [
  { name: 'iPhone SE', width: 375, height: 667 },
  { name: 'iPhone 15 Pro', width: 393, height: 852 },
  { name: 'iPhone landscape', width: 844, height: 390 },
  { name: 'iPad portrait', width: 768, height: 1024 },
  { name: 'iPad Pro 10.5"', width: 1112, height: 834 },
  { name: 'iPad Split View', width: 507, height: 834 },
  { name: 'Desktop', width: 1440, height: 900 },
] as const;

const STATIONS = [
  { key: 'bridge', label: 'Місток складів' },
  { key: 'balloons', label: 'Повітряні кульки' },
  { key: 'train', label: 'Складовий потяг' },
  { key: 'words', label: 'Склади слово' },
  { key: 'album', label: 'Альбом друзів' },
] as const;

test.describe('Responsive Layout & Runtime Kids Policy (7 real viewports)', () => {
  for (const vp of VIEWPORTS) {
    test(`${vp.name} (${vp.width}×${vp.height}): Долина Пригод + 5 станцій`, async ({ page }) => {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      const errors = attachErrorCollector(page);

      // Відкриваємо з /?qa=1, щоб одночасно перевірити 0 dev-витоків у prod dist/
      await page.goto('/?qa=1', { waitUntil: 'domcontentloaded' });
      await dismissWelcomeSplash(page, true);

      await expect(page.locator('#valleySvg')).toBeVisible();
      await expect(page.locator('#btn-qa-bug-floating')).toHaveCount(0);
      await expect(page.locator('a[href]')).toHaveCount(0);

      // Перевірка відсутності горизонтального переповнення на Долині Пригод
      const valleyOverflow = await page.evaluate(() => ({
        scrollWidth: document.documentElement.scrollWidth,
        innerWidth: window.innerWidth,
      }));
      expect(valleyOverflow.scrollWidth).toBeLessThanOrEqual(valleyOverflow.innerWidth + 1);

      // HUD зірочок і кнопка Батьківського куточка видимі в межах viewport без обрізання
      const starsBtn = page.locator('#btn-valley-stars');
      const parentBtn = page.locator('#btn-parent-lock');
      await expect(starsBtn).toBeVisible();
      await expect(parentBtn).toBeVisible();
      assertInsideViewport(await starsBtn.boundingBox(), vp.width, vp.height, `${vp.name} #btn-valley-stars`);
      assertInsideViewport(await parentBtn.boundingBox(), vp.width, vp.height, `${vp.name} #btn-parent-lock`);

      // Усі 5 станцій Долини Пригод видимі в межах viewport без обрізання
      for (const st of STATIONS) {
        const node = page.locator(`#station-${st.key}`);
        await expect(node).toBeVisible();
        const rect = await node.boundingBox();
        assertInsideViewport(rect, vp.width, vp.height, `${vp.name} #station-${st.key}`, 4);
      }

      // Послідовний захід у кожну з 5 станцій (bridge, balloons, train, words, stickers)
      for (const st of STATIONS) {
        const jumpBtn = page.locator(`button.quick-jump-pill[data-jump="${st.key}"]`);
        await jumpBtn.scrollIntoViewIfNeeded();
        await jumpBtn.click();

        const homeBtn = page.locator('#btn-home');
        await expect(homeBtn).toBeVisible();
        assertInsideViewport(await homeBtn.boundingBox(), vp.width, vp.height, `${vp.name} ${st.key} #btn-home`);

        // Нуль горизонтального переповнення на екрані станції
        const screenOverflow = await page.evaluate(() => ({
          scrollWidth: document.documentElement.scrollWidth,
          innerWidth: window.innerWidth,
        }));
        expect(screenOverflow.scrollWidth).toBeLessThanOrEqual(screenOverflow.innerWidth + 1);

        // Активний Canvas із реальними розмірами всередині активної сцени (#ipad-stage)
        await expect
          .poll(
            async () =>
              page.evaluate(() => {
                const canvases = Array.from(
                  document.querySelectorAll<HTMLCanvasElement>('#ipad-stage canvas')
                );
                return canvases.some((c) => {
                  const r = c.getBoundingClientRect();
                  return c.width > 0 && c.height > 0 && r.width > 0 && r.height > 0;
                });
              }),
            { message: `${vp.name} / ${st.label}: очікувався активний Canvas із width > 0 && height > 0` }
          )
          .toBe(true);

        // Runtime Kids Policy: жодних посилань і жодних dev-витоків на дитячому екрані
        await expect(page.locator('a[href]')).toHaveCount(0);
        await expect(page.locator('#btn-qa-bug-floating')).toHaveCount(0);

        // Повернення в Долину Пригод
        await homeBtn.click();
        await expect(page.locator('#valleySvg')).toBeVisible();
      }

      expect(errors, `${vp.name}: неочікувані console.error або pageerror`).toEqual([]);
    });
  }
});
