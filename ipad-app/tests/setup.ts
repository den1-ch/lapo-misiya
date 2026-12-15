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
// що конфліктує з happy-dom. Перевизначаємо localStorage та sessionStorage, зберігаючи повний Web Storage API.
const memoryStorage = new MemoryWebStorage();
const memorySessionStorage = new MemoryWebStorage();

for (const [prop, impl] of [
  ['localStorage', memoryStorage],
  ['sessionStorage', memorySessionStorage],
] as const) {
  Object.defineProperty(globalThis, prop, {
    configurable: true,
    writable: true,
    value: impl,
  });
  if (typeof window !== 'undefined') {
    Object.defineProperty(window, prop, {
      configurable: true,
      writable: true,
      value: impl,
    });
  }
}

afterEach(() => {
  memoryStorage.clear();
  memorySessionStorage.clear();
});
