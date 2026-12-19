/**
 * Допоміжний модуль Рівня 2 для SoundManager:
 * - Безпечне збереження налаштування звуку (Mute/Unmute) у localStorage
 * - Черга фонового прелоаду аудіо з обмеженням паралельності (батчами по 6 файлів
 *   замість 171 одночасного fetch(), що береже HTTP/2-пул та пам'ять Safari на iPhone/iPad)
 */

export const SOUND_MUTE_STORAGE_KEY = 'paw_reading_muted_v1';
export const DEFAULT_PRELOAD_CONCURRENCY = 6;

export interface SoundBgmHooks {
  onUnlock?: () => void;
  onMuteChanged?: (muted: boolean) => void;
  onVoiceActiveChanged?: (active: boolean) => void;
  onLifecycleHidden?: () => void;
  onLifecycleVisible?: () => void;
}

export function loadMutedPreference(): boolean {
  try {
    if (typeof localStorage === 'undefined') return false;
    return localStorage.getItem(SOUND_MUTE_STORAGE_KEY) === '1';
  } catch {
    return false;
  }
}

export function saveMutedPreference(muted: boolean): void {
  try {
    if (typeof localStorage === 'undefined') return;
    localStorage.setItem(SOUND_MUTE_STORAGE_KEY, muted ? '1' : '0');
  } catch {
    // Ігноруємо у приватному режимі Safari або при переповненні сховища
  }
}

export function isAudioContextResumable(ctx: AudioContext | null): boolean {
  if (!ctx) return false;
  const state = ctx.state as string;
  return state === 'suspended' || state === 'interrupted';
}

export function safeDisconnectAudioNode(node: { disconnect?: () => void } | null | undefined): void {
  if (!node || typeof node.disconnect !== 'function') return;
  try {
    node.disconnect();
  } catch {
    // Вузол уже від'єднано
  }
}

export function attachAudioLifecycleListeners(
  onUnlockGesture: () => void,
  onHiddenOrPageHide: () => void,
  onVisibleAgain: () => void
): void {
  if (typeof window === 'undefined') return;
  window.addEventListener('pointerdown', onUnlockGesture, { capture: true, passive: true });
  window.addEventListener('touchstart', onUnlockGesture, { capture: true, passive: true });
  window.addEventListener('touchend', onUnlockGesture, { capture: true, passive: true });
  window.addEventListener('pagehide', onHiddenOrPageHide);
  if (typeof document !== 'undefined') {
    document.addEventListener('visibilitychange', () => {
      if (document.hidden) onHiddenOrPageHide();
      else onVisibleAgain();
    });
  }
}

export class AudioPreloadQueue {
  private readonly loader: (clipId: string) => Promise<unknown>;
  private readonly maxConcurrent: number;
  private readonly pendingQueue: string[] = [];
  private readonly queuedOrActive: Set<string> = new Set();
  private activeCount: number = 0;

  constructor(
    loader: (clipId: string) => Promise<unknown>,
    maxConcurrent: number = DEFAULT_PRELOAD_CONCURRENCY
  ) {
    this.loader = loader;
    this.maxConcurrent = Math.max(1, Math.min(8, maxConcurrent));
  }

  enqueue(clipIds: string[], highPriority: boolean = false): void {
    const fresh: string[] = [];
    for (const id of clipIds) {
      if (!id || this.queuedOrActive.has(id)) continue;
      this.queuedOrActive.add(id);
      fresh.push(id);
    }
    if (fresh.length === 0) return;

    if (highPriority) {
      this.pendingQueue.unshift(...fresh);
    } else {
      this.pendingQueue.push(...fresh);
    }
    this.pump();
  }

  getActiveCount(): number {
    return this.activeCount;
  }

  getQueuedCount(): number {
    return this.pendingQueue.length;
  }

  private pump(): void {
    while (this.activeCount < this.maxConcurrent && this.pendingQueue.length > 0) {
      const nextId = this.pendingQueue.shift()!;
      this.activeCount += 1;
      Promise.resolve()
        .then(() => this.loader(nextId))
        .catch(() => undefined)
        .finally(() => {
          this.activeCount = Math.max(0, this.activeCount - 1);
          this.queuedOrActive.delete(nextId);
          this.pump();
        });
    }
  }
}
