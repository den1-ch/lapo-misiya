import { afterEach } from 'vitest';

class MemoryWebStorage implements Storage {
  private readonly store = new Map<string, string>();

  get length(): number {
    return this.store.size;
  }

  clear(): void {
    this.store.clear();
  }

  getItem(key: string): string | null {
    return this.store.has(key) ? this.store.get(key)! : null;
  }

  key(index: number): string | null {
    return Array.from(this.store.keys())[index] ?? null;
  }

  removeItem(key: string): void {
    this.store.delete(key);
  }

  setItem(key: string, value: string): void {
    this.store.set(key, String(value));
  }
}

// Node 25/26 експонує експериментальний геттер globalThis.localStorage (undefined без --localstorage-file),
// що конфліктує з happy-dom. Перевизначаємо без читання геттера Node, зберігаючи повний Web Storage API.
const memoryStorage = new MemoryWebStorage();
Object.defineProperty(globalThis, 'localStorage', {
  configurable: true,
  writable: true,
  value: memoryStorage,
});
if (typeof window !== 'undefined') {
  Object.defineProperty(window, 'localStorage', {
    configurable: true,
    writable: true,
    value: memoryStorage,
  });
}

afterEach(() => {
  memoryStorage.clear();
});
