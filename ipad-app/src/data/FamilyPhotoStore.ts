/**
 * Локальне сховище «Сімейних фото» (ТАТО / МАМА / БАБА / ДІДО / БРАТИК) — Рівень 1 (data/).
 * - Клієнтська обрізка обраного зображення у круглий портрет 256×256 із золотою рамкою (~25–60 КБ)
 * - 100% офлайн-збереження виключно у localStorage поточного пристрою (0 мережевих запитів)
 * - Миттєве скидання до векторної ілюстрації в 1 клік
 */

export type FamilyPortraitKey = 'img_dad' | 'img_mom' | 'img_grandma' | 'img_grandpa' | 'img_brother';

export interface FamilyPortraitSlot {
  key: FamilyPortraitKey;
  word: string;
  label: string;
  defaultSvg: string;
}

export interface FamilyPhotoStorageAdapter {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem?(key: string): void;
}

export const FAMILY_PORTRAIT_SLOTS: readonly FamilyPortraitSlot[] = [
  { key: 'img_dad', word: 'ТАТО', label: 'Тато', defaultSvg: 'assets/svg/img_dad.svg' },
  { key: 'img_mom', word: 'МАМА', label: 'Мама', defaultSvg: 'assets/svg/img_mom.svg' },
  { key: 'img_grandma', word: 'БАБА', label: 'Баба', defaultSvg: 'assets/svg/img_grandma.svg' },
  { key: 'img_grandpa', word: 'ДІДО', label: 'Дідо', defaultSvg: 'assets/svg/img_grandpa.svg' },
  { key: 'img_brother', word: 'БРАТИК', label: 'Братик', defaultSvg: 'assets/svg/img_brother.svg' },
];

const FAMILY_PHOTOS_STORAGE_KEY = 'paw_reading_family_photos_v1';
const FAMILY_PORTRAIT_SIZE_PX = 256;
const FAMILY_PORTRAIT_KEY_SET = new Set<string>(FAMILY_PORTRAIT_SLOTS.map((s) => s.key));

export class FamilyPhotoStore {
  private static instance: FamilyPhotoStore | null = null;
  private readonly storage: FamilyPhotoStorageAdapter | null;
  private photos: Partial<Record<FamilyPortraitKey, string>> = {};

  constructor(customStorage?: FamilyPhotoStorageAdapter) {
    if (customStorage) {
      this.storage = customStorage;
    } else if (typeof localStorage !== 'undefined') {
      this.storage = localStorage;
    } else {
      this.storage = null;
    }
    this.load();
  }

  static getInstance(): FamilyPhotoStore {
    if (!FamilyPhotoStore.instance) {
      FamilyPhotoStore.instance = new FamilyPhotoStore();
    }
    return FamilyPhotoStore.instance;
  }

  static isCustomPhotoUrl(src: string): boolean {
    return typeof src === 'string' && src.startsWith('data:image/');
  }

  static extractPortraitKey(srcOrKey: string): FamilyPortraitKey | null {
    if (!srcOrKey) return null;
    if (FAMILY_PORTRAIT_KEY_SET.has(srcOrKey)) {
      return srcOrKey as FamilyPortraitKey;
    }
    const match = srcOrKey.match(/(?:^|\/)(img_(?:dad|mom|grandma|grandpa|brother))(?:\.[a-z0-9]+)?$/i);
    if (match && FAMILY_PORTRAIT_KEY_SET.has(match[1])) {
      return match[1] as FamilyPortraitKey;
    }
    return null;
  }

  private load(): void {
    this.photos = {};
    try {
      if (!this.storage) return;
      const raw = this.storage.getItem(FAMILY_PHOTOS_STORAGE_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw);
      if (!parsed || typeof parsed !== 'object') return;
      for (const slot of FAMILY_PORTRAIT_SLOTS) {
        const val = parsed[slot.key];
        if (typeof val === 'string' && FamilyPhotoStore.isCustomPhotoUrl(val)) {
          this.photos[slot.key] = val;
        }
      }
    } catch {
      this.photos = {};
    }
  }

  private persist(): boolean {
    try {
      if (!this.storage) return true;
      const keys = Object.keys(this.photos);
      if (keys.length === 0) {
        if (typeof this.storage.removeItem === 'function') {
          this.storage.removeItem(FAMILY_PHOTOS_STORAGE_KEY);
        } else {
          this.storage.setItem(FAMILY_PHOTOS_STORAGE_KEY, '{}');
        }
      } else {
        this.storage.setItem(FAMILY_PHOTOS_STORAGE_KEY, JSON.stringify(this.photos));
      }
      return true;
    } catch {
      return false;
    }
  }

  getPhoto(key: FamilyPortraitKey): string | null {
    return this.photos[key] || null;
  }

  hasCustomPhoto(key: FamilyPortraitKey): boolean {
    return Boolean(this.photos[key]);
  }

  setPhoto(key: FamilyPortraitKey, dataUrl: string): boolean {
    if (!FAMILY_PORTRAIT_KEY_SET.has(key) || !FamilyPhotoStore.isCustomPhotoUrl(dataUrl)) {
      return false;
    }
    const prev = this.photos[key];
    this.photos[key] = dataUrl;
    if (!this.persist()) {
      if (prev) {
        this.photos[key] = prev;
      } else {
        delete this.photos[key];
      }
      return false;
    }
    return true;
  }

  resetPhoto(key: FamilyPortraitKey): void {
    if (!this.photos[key]) return;
    delete this.photos[key];
    this.persist();
  }

  resetAllPhotos(): void {
    this.photos = {};
    this.persist();
  }

  resolveImageSrc(defaultSrc: string): string {
    const key = FamilyPhotoStore.extractPortraitKey(defaultSrc);
    if (key && this.photos[key]) {
      return this.photos[key]!;
    }
    return defaultSrc;
  }

  /**
   * Клієнтський Canvas-кроп обраного файлу в круглий портрет 256×256 із золотою рамкою.
   * Повністю виконується у браузері — жодного байта не передається в мережу.
   */
  static async cropFileToPortraitDataUrl(file: File): Promise<string> {
    if (!file || (file.type && !file.type.startsWith('image/'))) {
      throw new Error('Оберіть файл зображення (JPG, PNG або WebP).');
    }

    const rawDataUrl = await new Promise<string>((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        if (typeof reader.result === 'string') {
          resolve(reader.result);
        } else {
          reject(new Error('Не вдалося прочитати зображення.'));
        }
      };
      reader.onerror = () => reject(new Error('Помилка читання файлу зображення.'));
      reader.readAsDataURL(file);
    });

    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const imageEl = new Image();
      imageEl.onload = () => resolve(imageEl);
      imageEl.onerror = () => reject(new Error('Непідтримуваний формат зображення.'));
      imageEl.src = rawDataUrl;
    });

    return FamilyPhotoStore.renderPortraitCanvas(img);
  }

  private static renderPortraitCanvas(img: HTMLImageElement): string {
    const size = FAMILY_PORTRAIT_SIZE_PX;
    const half = size * 0.5;
    const innerRadius = half - 14;

    const canvas = document.createElement('canvas');
    canvas.width = size;
    canvas.height = size;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      throw new Error('Canvas 2D недоступний.');
    }

    const drawPortrait = (fillBackdrop: boolean): void => {
      ctx.clearRect(0, 0, size, size);
      if (fillBackdrop) {
        ctx.fillStyle = '#FFFBEB';
        ctx.fillRect(0, 0, size, size);
      }

      // Внутрішня кругова маска для фото
      ctx.save();
      ctx.beginPath();
      ctx.arc(half, half, innerRadius, 0, Math.PI * 2);
      ctx.closePath();
      ctx.clip();

      ctx.fillStyle = '#FFFBEB';
      ctx.fillRect(0, 0, size, size);

      const nw = Math.max(1, img.naturalWidth || img.width || size);
      const nh = Math.max(1, img.naturalHeight || img.height || size);
      const targetBox = innerRadius * 2;
      const scale = Math.max(targetBox / nw, targetBox / nh);
      const drawW = nw * scale;
      const drawH = nh * scale;
      const dx = half - drawW * 0.5;
      // Для вертикальних портретів злегка піднімаємо фокус вгору, щоб обличчя було по центру
      const yFocus = nh > nw * 1.12 ? 0.42 : 0.5;
      const dy = half - drawH * yFocus;

      ctx.drawImage(img, dx, dy, drawW, drawH);
      ctx.restore();

      // Охайний білий внутрішній обідок
      ctx.beginPath();
      ctx.arc(half, half, innerRadius + 1, 0, Math.PI * 2);
      ctx.strokeStyle = '#FFFFFF';
      ctx.lineWidth = 4;
      ctx.stroke();

      // Тепла золота медальйонна рамка
      const goldGrad = ctx.createLinearGradient(0, 0, size, size);
      goldGrad.addColorStop(0, '#FEF08A');
      goldGrad.addColorStop(0.5, '#F59E0B');
      goldGrad.addColorStop(1, '#D97706');
      ctx.beginPath();
      ctx.arc(half, half, half - 6, 0, Math.PI * 2);
      ctx.strokeStyle = goldGrad;
      ctx.lineWidth = 9;
      ctx.stroke();
    };

    // Спершу пробуємо прозорий WebP (~20–45 КБ)
    drawPortrait(false);
    const webpUrl = canvas.toDataURL('image/webp', 0.86);
    if (webpUrl.startsWith('data:image/webp;') && webpUrl.length <= 120_000) {
      return webpUrl;
    }

    // Резервний компактний JPEG (~25–55 КБ) для браузерів без WebP-кодера (скруглюється класом .family-photo-round)
    drawPortrait(true);
    return canvas.toDataURL('image/jpeg', 0.84);
  }
}
