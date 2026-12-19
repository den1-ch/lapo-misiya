import { expect, test } from '@playwright/test';
import { assertInsideViewport, attachErrorCollector, type BoxRect, dismissWelcomeSplash } from './helpers';

const VIEWPORTS = [
  { name: 'iPhone SE', width: 375, height: 667 },
  { name: 'iPhone 15 Pro', width: 393, height: 852 },
  { name: 'iPhone landscape', width: 844, height: 390 },
  { name: 'iPad portrait', width: 768, height: 1024 },
  { name: 'iPad Pro 10.5"', width: 1112, height: 834 },
  { name: 'Desktop 1280×800', width: 1280, height: 800 },
  { name: 'iPad Split View', width: 507, height: 834 },
  { name: 'Desktop', width: 1440, height: 900 },
] as const;

function rectsOverlap(a: BoxRect, b: BoxRect, gap = 0): boolean {
  return !(
    a.x + a.width <= b.x + gap ||
    b.x + b.width <= a.x + gap ||
    a.y + a.height <= b.y + gap ||
    b.y + b.height <= a.y + gap
  );
}

const STATIONS = [
  { key: 'bridge', label: 'Місток складів' },
  { key: 'balloons', label: 'Повітряні кульки' },
  { key: 'train', label: 'Складовий потяг' },
  { key: 'words', label: 'Склади слово' },
  { key: 'memory', label: 'Пам’ять' },
  { key: 'album', label: 'Альбом друзів' },
] as const;

test.describe('Responsive Layout & Runtime Kids Policy (8 real viewports)', () => {
  for (const vp of VIEWPORTS) {
    test(`${vp.name} (${vp.width}×${vp.height}): Казкова Долина Пригод + 6 станцій`, async ({ page }) => {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      const errors = attachErrorCollector(page);

      // Відкриваємо з /?qa=1, щоб одночасно перевірити 0 dev-витоків у prod dist/
      await page.goto('/?qa=1', { waitUntil: 'domcontentloaded' });
      await dismissWelcomeSplash(page, true);

      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      await expect(page.locator('#btn-qa-bug-floating')).toHaveCount(0);
      await expect(page.locator('a[href]')).toHaveCount(0);

      // Перевірка відсутності горизонтального переповнення на Долині Пригод
      const valleyOverflow = await page.evaluate(() => ({
        scrollWidth: document.documentElement.scrollWidth,
        innerWidth: window.innerWidth,
      }));
      expect(valleyOverflow.scrollWidth).toBeLessThanOrEqual(valleyOverflow.innerWidth + 1);

      // HUD зірочок, музика, замок батьків і жива Тося видимі в межах viewport без обрізання
      const starsBtn = page.locator('#btn-valley-stars');
      const parentBtn = page.locator('#btn-parent-lock');
      const musicBtn = page.locator('#btn-valley-music');
      const doggyBtn = page.locator('#sb-valley-doggy');
      await expect(starsBtn).toBeVisible();
      await expect(parentBtn).toBeVisible();
      await expect(musicBtn).toBeVisible();
      await expect(doggyBtn).toBeVisible();
      assertInsideViewport(await starsBtn.boundingBox(), vp.width, vp.height, `${vp.name} #btn-valley-stars`);
      assertInsideViewport(await parentBtn.boundingBox(), vp.width, vp.height, `${vp.name} #btn-parent-lock`);
      assertInsideViewport(await musicBtn.boundingBox(), vp.width, vp.height, `${vp.name} #btn-valley-music`);
      assertInsideViewport(await doggyBtn.boundingBox(), vp.width, vp.height, `${vp.name} #sb-valley-doggy`);

      // Усі 6 станцій Казкової Долини Пригод видимі в межах viewport без обрізання
      for (const st of STATIONS) {
        const node = page.locator(`#sb-station-${st.key}`);
        await expect(node).toBeVisible();
        const rect = await node.boundingBox();
        assertInsideViewport(rect, vp.width, vp.height, `${vp.name} #sb-station-${st.key}`, 4);
      }

      // Послідовний захід у кожну з 6 станцій (bridge, balloons, train, words, memory, stickers)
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

        if (st.key === 'memory') {
          // У міні-грі «Пам’ять» маскот ховається на вузьких/невисоких екранах — перевіряємо саму сітку 6 карток
          await expect(page.locator('#memory-cards-grid')).toBeVisible();
          const slots = page.locator('.memory-card-slot');
          await expect(slots).toHaveCount(6);
          const firstSlotBox = await slots.first().boundingBox();
          expect(firstSlotBox && firstSlotBox.width > 0 && firstSlotBox.height > 0).toBe(true);
        } else {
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
        }

        // Runtime Kids Policy: жодних посилань і жодних dev-витоків на дитячому екрані
        await expect(page.locator('a[href]')).toHaveCount(0);
        await expect(page.locator('#btn-qa-bug-floating')).toHaveCount(0);

        // Повернення в Долину Пригод
        await homeBtn.click();
        await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      }

      expect(errors, `${vp.name}: неочікувані console.error або pageerror`).toEqual([]);
    });
  }
});

const AUDIT_VIEWPORTS = [
  { name: 'iPad 1112×834', width: 1112, height: 834 },
  { name: 'Desktop 1280×800', width: 1280, height: 800 },
] as const;

test.describe('Geometry & No-Overlap Audits (boundingBox на 1112×834 та 1280×800)', () => {
  for (const vp of AUDIT_VIEWPORTS) {
    test(`${vp.name}: Долина (3 режими доби), Місток/пікап, Кульки HUD та Альбом без перекриттів`, async ({
      page,
    }) => {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      const errors = attachErrorCollector(page);

      await page.goto('/', { waitUntil: 'load' });
      await dismissWelcomeSplash(page, true);
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();

      const assertHudGroupsClean = async (screenLabel: string): Promise<void> => {
        const groups = page.locator('.top-hud > .hud-group');
        const count = await groups.count();
        expect(count, `${vp.name} ${screenLabel}: очікувались 2 групи .top-hud`).toBeGreaterThanOrEqual(2);
        const leftBox = await groups.nth(0).boundingBox();
        const rightBox = await groups.nth(1).boundingBox();
        assertInsideViewport(leftBox, vp.width, vp.height, `${vp.name} ${screenLabel} HUD left`);
        assertInsideViewport(rightBox, vp.width, vp.height, `${vp.name} ${screenLabel} HUD right`);
        if (leftBox && rightBox) {
          expect(rectsOverlap(leftBox, rightBox, 1), `${vp.name} ${screenLabel}: перекриття груп HUD`).toBe(false);
        }
      };

      // 1. Казкова Долина: перевіряємо точну 3-станову матрицю (Ранок / День / Вечір)
      await assertHudGroupsClean('valley');
      const todBtn = page.locator('#btn-time-of-day');
      const seenModes = new Set<string>();
      for (let i = 0; i < 3; i++) {
        const state = await page.evaluate(() => {
          const label = (document.querySelector('#sb-tod-label')?.textContent || '').trim();
          const sun = document.querySelector('#sbSunGroup');
          const moon = document.querySelector('#sbMoonGroup');
          const vpEl = document.querySelector('.sb-valley-viewport');
          const hudEl = document.querySelector('.sb-top-hud');
          return {
            label,
            morningActive: Boolean(document.querySelector('#sb-bg-morning')?.classList.contains('is-active')),
            dayActive: Boolean(document.querySelector('#sb-bg-day')?.classList.contains('is-active')),
            eveningActive: Boolean(document.querySelector('#sb-bg-evening')?.classList.contains('is-active')),
            sunDisplay: sun ? getComputedStyle(sun).display : 'none',
            moonDisplay: moon ? getComputedStyle(moon).display : 'none',
            vpMorning: Boolean(vpEl?.classList.contains('tod-morning')),
            vpDay: Boolean(vpEl?.classList.contains('tod-day')),
            vpEvening: Boolean(vpEl?.classList.contains('tod-evening')),
            hudMorning: Boolean(hudEl?.classList.contains('tod-morning')),
            hudDay: Boolean(hudEl?.classList.contains('tod-day')),
            hudEvening: Boolean(hudEl?.classList.contains('tod-evening')),
          };
        });
        seenModes.add(state.label);
        if (state.label === 'Ранок') {
          expect(state.morningActive).toBe(true);
          expect(state.dayActive).toBe(false);
          expect(state.eveningActive).toBe(false);
          expect(state.sunDisplay).not.toBe('none');
          expect(state.moonDisplay).toBe('none');
          expect(state.vpMorning && state.hudMorning).toBe(true);
        } else if (state.label === 'День') {
          expect(state.morningActive).toBe(false);
          expect(state.dayActive).toBe(true);
          expect(state.eveningActive).toBe(false);
          expect(state.sunDisplay).toBe('none');
          expect(state.moonDisplay).toBe('none');
          expect(state.vpDay && state.hudDay).toBe(true);
        } else {
          expect(state.label).toBe('Вечір');
          expect(state.morningActive).toBe(false);
          expect(state.dayActive).toBe(false);
          expect(state.eveningActive).toBe(true);
          expect(state.sunDisplay).toBe('none');
          expect(state.moonDisplay).not.toBe('none');
          expect(state.vpEvening && state.hudEvening).toBe(true);
        }
        if (i < 2) {
          await todBtn.click();
          await expect(page.locator('#sb-tod-label')).not.toHaveText(state.label);
        }
      }
      expect(seenModes).toEqual(new Set(['Ранок', 'День', 'Вечір']));

      // 2. Syllable Bridge (1 • Місток та 2 • Острови): ліві дошки не заходять під переднє колесо пікапа
      await page.locator('button.quick-jump-pill[data-jump="bridge"]').click();
      await expect(page.locator('#pill-mode-1')).toBeVisible();
      await assertHudGroupsClean('bridge');

      for (const modeId of ['#pill-mode-1', '#pill-mode-2'] as const) {
        const modeBtn = page.locator(modeId);
        await modeBtn.click();
        await expect(modeBtn).toHaveClass(/active/);
        // Чекаємо щонайменше 2 кадри RAF, щоб BridgeRiverCanvas гарантовано перемалювався в новому режимі
        await page.evaluate(
          () => new Promise<void>((resolve) => requestAnimationFrame(() => requestAnimationFrame(() => resolve())))
        );
        const wheelBox = await page.locator('#wheel-front').boundingBox();
        const firstPlankLeftStr = await page
          .locator('canvas.scene-canvas-bg')
          .getAttribute('data-first-plank-left');
        expect(wheelBox, `${vp.name} ${modeId}: #wheel-front boundingBox`).not.toBeNull();
        expect(firstPlankLeftStr, `${vp.name} ${modeId}: data-first-plank-left`).not.toBeNull();
        const firstPlankLeft = Number(firstPlankLeftStr);
        if (wheelBox) {
          const wheelRight = wheelBox.x + wheelBox.width;
          expect(
            firstPlankLeft,
            `${vp.name} ${modeId}: перша дошка (${firstPlankLeft}) заходить під переднє колесо (right=${wheelRight})`
          ).toBeGreaterThanOrEqual(wheelRight + 4);
        }
      }

      // 3. Balloon Pop: синхронна іконка Додому + чистий HUD
      await page.locator('#btn-home').click();
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      await page.locator('button.quick-jump-pill[data-jump="balloons"]').click();
      const homeSvgBox = await page.locator('#btn-home svg.btn-home-icon').boundingBox();
      assertInsideViewport(homeSvgBox, vp.width, vp.height, `${vp.name} balloons #btn-home svg`);
      expect(homeSvgBox?.width || 0).toBeGreaterThanOrEqual(20);
      await assertHudGroupsClean('balloons');

      // 4. Sticker Book: плаваючий Тося не перекриває картки наклейок (ні вгорі, ні в нижньому ряді після скролу)
      await page.locator('#btn-home').click();
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      await page.locator('button.quick-jump-pill[data-jump="album"]').click();
      await expect(page.locator('#stickers-grid')).toBeVisible();
      await assertHudGroupsClean('stickers');

      const assertNoStickerMascotOverlap = async (scrollLabel: string): Promise<void> => {
        const mascotBox = await page.locator('.mascot-canvas-btn').boundingBox();
        assertInsideViewport(mascotBox, vp.width, vp.height, `${vp.name} stickers mascot`);
        const overlaps = await page.evaluate(() => {
          const m = document.querySelector('.mascot-canvas-btn')?.getBoundingClientRect();
          if (!m) return -1;
          const cards = Array.from(document.querySelectorAll('#stickers-grid > button'));
          let count = 0;
          for (const card of cards) {
            const c = card.getBoundingClientRect();
            if (c.bottom <= 0 || c.top >= window.innerHeight) continue;
            const hit = !(c.right <= m.left || c.left >= m.right || c.bottom <= m.top || c.top >= m.bottom);
            if (hit) count += 1;
          }
          return count;
        });
        expect(overlaps, `${vp.name} stickers (${scrollLabel}): Тося перекриває картку наклейок`).toBe(0);
      };

      await assertNoStickerMascotOverlap('top');
      await page.evaluate(() => {
        const mainEl = document.querySelector('main.stickers-gallery-wrap');
        if (mainEl) mainEl.scrollTop = mainEl.scrollHeight;
      });
      await page.waitForTimeout(150);
      await assertNoStickerMascotOverlap('bottom');

      expect(errors, `${vp.name} geometry audit: помилки консолі`).toEqual([]);
    });
  }
});
