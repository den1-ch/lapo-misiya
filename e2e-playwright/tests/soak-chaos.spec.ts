import { expect, test } from '@playwright/test';
import { attachErrorCollector, dismissWelcomeSplash } from './helpers';

interface RafProbeWindow extends Window {
  __rafProbe?: {
    pending: Set<number>;
    maxPending: number;
    callbacks: number;
  };
}

const STATIONS = ['bridge', 'balloons', 'train', 'words', 'album'] as const;

test.describe('Soak / Chaos E2E (24 швидких переходи, стабільний RAF, повторний вхід)', () => {
  test('24 хаотичних переходи між усіма екранами: 0 помилок, 0 битих IMG/404, стабільний RAF, робочі кульки та вечірня Долина', async ({
    page,
    browserName,
  }) => {
    // На Linux CI (без GPU) WebKit софтверно рендерить 28 переходів ~110–150с, тому даємо реалістичний запас
    test.setTimeout(process.env.CI && browserName === 'webkit' ? 240_000 : 90_000);
    await page.setViewportSize({ width: 1112, height: 834 });

    // Інструментація requestAnimationFrame для перевірки відсутності дублювання RAF-циклів
    await page.addInitScript(() => {
      const win = window as unknown as RafProbeWindow;
      const probe = {
        pending: new Set<number>(),
        maxPending: 0,
        callbacks: 0,
      };
      win.__rafProbe = probe;
      const origRaf = window.requestAnimationFrame.bind(window);
      const origCancel = window.cancelAnimationFrame.bind(window);
      window.requestAnimationFrame = (cb: FrameRequestCallback): number => {
        let id = 0;
        id = origRaf((ts: number) => {
          probe.pending.delete(id);
          probe.callbacks += 1;
          cb(ts);
        });
        probe.pending.add(id);
        if (probe.pending.size > probe.maxPending) {
          probe.maxPending = probe.pending.size;
        }
        return id;
      };
      window.cancelAnimationFrame = (id: number): void => {
        probe.pending.delete(id);
        origCancel(id);
      };
    });

    const errors = attachErrorCollector(page);
    const failedHttp: string[] = [];
    page.on('response', (resp) => {
      if (resp.status() >= 400) {
        failedHttp.push(`${resp.status()} ${resp.url()}`);
      }
    });

    await page.goto('/', { waitUntil: 'load' });
    await dismissWelcomeSplash(page, true);
    await expect(page.locator('.sb-valley-viewport')).toBeVisible();

    // Вмикаємо режим 🌙 Вечір і перевіряємо, що він стабільно тримається через усю сесію
    const todBtn = page.locator('#btn-time-of-day');
    for (let i = 0; i < 3; i++) {
      const label = (await todBtn.textContent()) || '';
      if (label.includes('Вечір')) break;
      await todBtn.click();
      await expect(todBtn).not.toHaveText(label);
    }
    await expect(todBtn).toContainText('Вечір');

    const measureRafWindow = async (durationMs = 400): Promise<{ callbacks: number; pendingNow: number }> => {
      await page.evaluate(() => {
        const probe = (window as unknown as RafProbeWindow).__rafProbe;
        if (probe) probe.callbacks = 0;
      });
      await page.waitForTimeout(durationMs);
      return page.evaluate(() => {
        const probe = (window as unknown as RafProbeWindow).__rafProbe;
        return {
          callbacks: probe ? probe.callbacks : 0,
          pendingNow: probe ? probe.pending.size : 0,
        };
      });
    };

    const assertNoBrokenImages = async (contextLabel: string): Promise<void> => {
      const broken = await page.evaluate(() => {
        const imgs = Array.from(document.querySelectorAll<HTMLImageElement>('#ipad-stage img'));
        return imgs
          .filter((img) => {
            const style = getComputedStyle(img);
            return style.display !== 'none' && style.visibility !== 'hidden' && (!img.complete || img.naturalWidth === 0);
          })
          .map((img) => img.getAttribute('src') || 'unknown');
      });
      expect(broken, `${contextLabel}: знайдено биті <img>`).toEqual([]);
    };

    // Фіксуємо baseline частоти RAF на екрані Balloon Pop до початку хаос-циклу
    await page.locator('button.quick-jump-pill[data-jump="balloons"]').click();
    await expect(page.locator('#btn-home svg.btn-home-icon')).toBeVisible();
    const baselineRaf = await measureRafWindow(400);
    await page.locator('#btn-home').click();
    await expect(page.locator('.sb-valley-viewport')).toBeVisible();

    // 24 швидкі переходи (4 повних кола по 5 іграх + 4 додаткових швидких заходи) із хаотичними кліками дитини
    const sequence: Array<(typeof STATIONS)[number]> = [];
    for (let cycle = 0; cycle < 4; cycle++) {
      sequence.push(...STATIONS);
    }
    sequence.push('balloons', 'bridge', 'balloons', 'album');

    for (let step = 0; step < sequence.length; step++) {
      const target = sequence[step];
      const jumpBtn = page.locator(`button.quick-jump-pill[data-jump="${target}"]`);
      await expect(jumpBtn).toBeVisible();
      await jumpBtn.click();

      const homeBtn = page.locator('#btn-home');
      await expect(homeBtn).toBeVisible();

      if (target === 'balloons') {
        // Іконка Додому має рендеритися синхронно на першому кадрі без порожнього білого кола
        await expect(page.locator('#btn-home svg.btn-home-icon')).toBeVisible();
        await page.locator('#btn-listen').click();
        await page.mouse.click(556, 420);
        await page.waitForTimeout(70);
      } else if (target === 'bridge') {
        await page.locator(step % 2 === 0 ? '#pill-mode-2' : '#pill-mode-1').click();
        await page.mouse.click(420, 320);
        await page.waitForTimeout(70);
      } else if (target === 'train') {
        await page.locator('#btn-listen').click();
        await page.mouse.click(500, 620);
        await page.waitForTimeout(70);
      } else if (target === 'words') {
        await page.locator('#btn-listen').click();
        await page.mouse.click(520, 650);
        await page.waitForTimeout(70);
      } else if (target === 'album') {
        const tabs = page.locator('#sticker-theme-tabs button');
        const tabCount = await tabs.count();
        if (tabCount > 1) {
          await tabs.nth((step % (tabCount - 1)) + 1).click();
        }
        const firstCard = page.locator('#stickers-grid > button').first();
        if (await firstCard.isVisible()) {
          await firstCard.click();
        }
        await page.waitForTimeout(60);
      }

      if (step % 5 === 0) {
        await assertNoBrokenImages(`soak step ${step} (${target})`);
      }

      // Швидкий вихід посеред раунду через 🏠
      await homeBtn.click();
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
      if (step % 6 === 0) {
        await page.locator('#btn-hero-tosia').click();
      }
    }

    // Після 24 переходів перевіряємо цілісність вечірньої Казкової Долини (без світлого неба і накладання сонця/місяця)
    const valleyAfterSoak = await page.evaluate(() => {
      const sun = document.querySelector('#sbSunGroup');
      const moon = document.querySelector('#sbMoonGroup');
      const vpEl = document.querySelector('.sb-valley-viewport');
      const hudEl = document.querySelector('.sb-top-hud');
      return {
        todLabel: document.querySelector('#btn-time-of-day')?.textContent || '',
        eveningBgActive: Boolean(document.querySelector('#sb-bg-evening')?.classList.contains('is-active')),
        sunDisplay: sun ? getComputedStyle(sun).display : null,
        moonDisplay: moon ? getComputedStyle(moon).display : null,
        vpEvening: Boolean(vpEl?.classList.contains('tod-evening')),
        hudEvening: Boolean(hudEl?.classList.contains('tod-evening')),
      };
    });
    expect(valleyAfterSoak.todLabel).toContain('Вечір');
    expect(valleyAfterSoak.eveningBgActive).toBe(true);
    expect(valleyAfterSoak.sunDisplay).toBe('none');
    expect(valleyAfterSoak.moonDisplay).not.toBe('none');
    expect(valleyAfterSoak.vpEvening).toBe(true);
    expect(valleyAfterSoak.hudEvening).toBe(true);
    await expect
      .poll(
        async () =>
          page.evaluate(() => {
            const imgs = Array.from(document.querySelectorAll<HTMLImageElement>('#ipad-stage img'));
            return imgs
              .filter((img) => {
                const style = getComputedStyle(img);
                return style.display !== 'none' && style.visibility !== 'hidden' && (!img.complete || img.naturalWidth === 0);
              })
              .map((img) => img.getAttribute('src') || 'unknown');
          }),
        { timeout: 10_000, message: 'valley after 24 soak transitions: знайдено биті або недозавантажені <img>' }
      )
      .toEqual([]);

    // Фінальна перевірка швидкого повторного входу в Balloon Pop + стабільність RAF
    for (let burst = 0; burst < 2; burst++) {
      await page.locator('button.quick-jump-pill[data-jump="balloons"]').click();
      await expect(page.locator('#btn-home svg.btn-home-icon')).toBeVisible();
      await page.waitForTimeout(100);
      await page.locator('#btn-home').click();
      await expect(page.locator('.sb-valley-viewport')).toBeVisible();
    }

    await page.locator('button.quick-jump-pill[data-jump="balloons"]').click();
    await expect(page.locator('#btn-home svg.btn-home-icon')).toBeVisible();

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
        { timeout: 15_000, message: 'Після швидкого повторного входу в Balloon Pop мають вилетіти всі 3 кульки' }
      )
      .toBe(3);

    const afterRaf = await measureRafWindow(400);
    // Кількість активних pending RAF не повинна зростати лінійно (макс 1 центральний цикл + допоміжні)
    expect(afterRaf.pendingNow, 'Витік активних requestAnimationFrame після 24 переходів').toBeLessThanOrEqual(4);
    // Частота RAF не повинна розганятися (захист від регресії bug-20261215-003052)
    const maxExpectedCallbacks = Math.max(baselineRaf.callbacks * 2.4, 70);
    expect(
      afterRaf.callbacks,
      `Прискорення RAF після soak-тесту (baseline=${baselineRaf.callbacks}, after=${afterRaf.callbacks})`
    ).toBeLessThanOrEqual(maxExpectedCallbacks);

    await assertNoBrokenImages('balloons after rapid reentry');
    expect(failedHttp, 'Виявлено HTTP-відповіді >= 400 під час soak-тесту').toEqual([]);
    expect(errors, 'Виявлено console.error / pageerror під час soak-тесту').toEqual([]);
  });
});
