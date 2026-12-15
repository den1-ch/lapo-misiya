import { expect, test } from '@playwright/test';
import {
  attachErrorCollector,
  createSolidPngBuffer,
  dismissWelcomeSplash,
  enterMathGateAnswer,
  openParentDashboard,
  solveMathEquation,
} from './helpers';

const PROGRESS_KEY = 'paw_reading_progress_v3';
const FAMILY_PHOTOS_KEY = 'paw_reading_family_photos_v1';

const SEEDED_PROGRESS = {
  totalStars: 7,
  currentStreak: 2,
  bestStreak: 3,
  unlockedWords: ['КІТ', 'ТАТО'],
  masteredItems: ['КІТ'],
  practiceItems: ['ТАТО'],
  roundsEnabled: { 1: true, 2: true, 3: true, 4: true, 5: true },
};

test.describe('Parent Gate, Family Photos Canvas Crop & 2-Step Reset', () => {
  test('повний браузерний цикл Батьківського шлюзу, Canvas-кропу фото та 2-крокового скидання', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1112, height: 834 });
    const errors = attachErrorCollector(page);

    await page.goto('/', { waitUntil: 'domcontentloaded' });
    await page.evaluate(
      ({ key, data }) => {
        localStorage.setItem(key, JSON.stringify(data));
      },
      { key: PROGRESS_KEY, data: SEEDED_PROGRESS }
    );
    await page.reload({ waitUntil: 'domcontentloaded' });
    await dismissWelcomeSplash(page, true);

    // 1. До проходження шлюзу — 0 посилань та відсутня секція Сімейних фото
    await expect(page.locator('a[href]')).toHaveCount(0);
    await expect(page.locator('#family-photos-section')).toHaveCount(0);
    await expect(page.locator('#valley-stars-val')).toHaveText('7');

    // Відкриваємо Батьківський шлюз
    await page.locator('#btn-parent-lock').click();
    const eqEl = page.locator('#math-equation-display');
    await expect(eqEl).toBeVisible();
    await expect(page.locator('a[href]')).toHaveCount(0);
    await expect(page.locator('#family-photos-section')).toHaveCount(0);

    // 2. Помилкова відповідь генерує новий приклад і не відкриває дашборд
    const firstEquation = (await eqEl.textContent()) || '';
    const firstAnswer = solveMathEquation(firstEquation);
    const wrongAnswer = firstAnswer === 99 ? 98 : firstAnswer + 1;
    await enterMathGateAnswer(page, wrongAnswer);

    await expect(page.locator('#math-gate-error')).toContainText('Неправильна відповідь');
    await expect(page.locator('#family-photos-section')).toHaveCount(0);
    const secondEquation = (await eqEl.textContent()) || '';
    expect(secondEquation).not.toBe(firstEquation);

    // 3. Правильна відповідь відкриває Батьківський куточок і рівно 4 посилання за шлюзом
    const secondAnswer = solveMathEquation(secondEquation);
    await enterMathGateAnswer(page, secondAnswer);

    await expect(page.locator('#family-photos-section')).toBeVisible();
    await expect(page.locator('#parent-links-box')).toBeVisible();

    const linkHrefs = await page
      .locator('a[href]')
      .evaluateAll((els) => els.map((el) => el.getAttribute('href') || ''));
    expect(linkHrefs).toEqual([
      'privacy.html',
      'support.html',
      'mailto:apps@orbitatomlab.com',
      'https://orbitatomlab.com',
    ]);

    // 4. Реальний браузерний Canvas-кроп «Сімейних фото» для img_dad
    const pngBuffer = createSolidPngBuffer(48, 36);
    await page.locator('input[data-family-input="img_dad"]').setInputFiles({
      name: 'dad-portrait.png',
      mimeType: 'image/png',
      buffer: pngBuffer,
    });

    await expect(page.locator('#family-photos-status')).toContainText('збережено локально');

    const storedPhoto = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? (JSON.parse(raw).img_dad as string | undefined) : undefined;
    }, FAMILY_PHOTOS_KEY);
    expect(storedPhoto).toMatch(/^data:image\/(webp|jpeg);/);

    const dadPreview = page.locator('img[data-family-preview="img_dad"]');
    await expect(dadPreview).toHaveAttribute('src', /^data:image\/(webp|jpeg);/);
    await expect(dadPreview).toHaveClass(/family-photo-round/);
    await expect
      .poll(() =>
        dadPreview.evaluate((el) => {
          const img = el as HTMLImageElement;
          return img.complete && img.naturalWidth > 0;
        })
      )
      .toBe(true);

    // Перевіряємо збереження портрета після перезавантаження сторінки
    await page.reload({ waitUntil: 'domcontentloaded' });
    await dismissWelcomeSplash(page, false);
    await openParentDashboard(page);

    const storedAfterReload = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? (JSON.parse(raw).img_dad as string | undefined) : undefined;
    }, FAMILY_PHOTOS_KEY);
    expect(storedAfterReload).toBe(storedPhoto);
    await expect(page.locator('img[data-family-preview="img_dad"]')).toHaveAttribute(
      'src',
      /^data:image\/(webp|jpeg);/
    );

    // Скидання портрета в 1 клік
    const resetPhotoBtn = page.locator('button[data-family-reset="img_dad"]');
    await expect(resetPhotoBtn).toBeVisible();
    await resetPhotoBtn.click();

    await expect(page.locator('img[data-family-preview="img_dad"]')).toHaveAttribute(
      'src',
      'assets/svg/img_dad.svg'
    );
    await expect(resetPhotoBtn).toHaveCount(0);
    const storedAfterReset = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : null;
    }, FAMILY_PHOTOS_KEY);
    expect(storedAfterReset?.img_dad).toBeUndefined();

    // 5. 2-кроковий Reset прогресу
    const resetProgressBtn = page.locator('#btn-reset-progress');
    await expect(page.locator('.parent-stats-grid')).toContainText('⭐ 7');

    // Крок 1: лише озброює підтвердження, прогрес ще не стерто
    await resetProgressBtn.click();
    await expect(resetProgressBtn).toContainText('Точно скинути все');
    const starsAfterFirstClick = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? (JSON.parse(raw).totalStars as number) : -1;
    }, PROGRESS_KEY);
    expect(starsAfterFirstClick).toBe(7);

    // Крок 2: повне скидання прогресу
    await resetProgressBtn.click();
    await expect(page.locator('.parent-stats-grid')).toContainText('⭐ 0');
    const progressAfterReset = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : null;
    }, PROGRESS_KEY);
    expect(progressAfterReset?.totalStars).toBe(0);
    expect(progressAfterReset?.unlockedWords).toEqual([]);
    expect(progressAfterReset?.bestStreak).toBe(0);

    expect(errors).toEqual([]);
  });
});
