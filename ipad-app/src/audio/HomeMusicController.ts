/**
 * Адаптивний контролер фонової музики головного екрана «Прогулянка Долиною» (Рівень 2 — audio/):
 * • 3 безшовні акустичні цикли під пору доби (🌅 Ранок / ☀️ День / 🌙 Вечір) із плавним кросфейдом (750 мс)
 * • Ліниве завантаження лише активного треку (нуль зайвого навантаження на RAM при старті)
 * • Автоматичний ducking (0.22 → 0.07) під час озвучки Тосі з анти-пампінг затримкою 180 мс
 * • Окреме налаштування в localStorage (`paw_reading_home_music_v1`), повага до глобального Mute,
 *   розблокування на Safari iPadOS і миттєва зупинка при згортанні сторінки (visibilitychange/pagehide)
 */

import { isAudioContextResumable, safeDisconnectAudioNode } from './AudioPreloadQueue';
import { SoundManager } from './SoundManager';

export type HomeMusicTodKey = 'morning' | 'day' | 'evening';

export const HOME_MUSIC_STORAGE_KEY = 'paw_reading_home_music_v1';
export const HOME_MUSIC_TRACK_IDS: Record<HomeMusicTodKey, string> = {
  morning: 'bgm_valley_morning',
  day: 'bgm_valley_day',
  evening: 'bgm_valley_evening',
};

const HOME_MUSIC_BASE_GAIN = 0.22;
const HOME_MUSIC_DUCK_FACTOR = 0.32;
const HOME_MUSIC_CROSSFADE_SEC = 0.75;
const HOME_MUSIC_LEAVE_FADE_MS = 320;
const HOME_MUSIC_DUCK_IN_SEC = 0.14;
const HOME_MUSIC_DUCK_OUT_SEC = 0.55;
const HOME_MUSIC_DUCK_RELEASE_MS = 180;

interface ActiveBgmNode {
  tod: HomeMusicTodKey;
  source: AudioBufferSourceNode;
  gain: GainNode;
  stopTimerId: number | null;
}

export function loadHomeMusicPreference(): boolean {
  try {
    if (typeof localStorage === 'undefined') return true;
    return localStorage.getItem(HOME_MUSIC_STORAGE_KEY) !== '0';
  } catch {
    return true;
  }
}

export function saveHomeMusicPreference(enabled: boolean): void {
  try {
    if (typeof localStorage === 'undefined') return;
    localStorage.setItem(HOME_MUSIC_STORAGE_KEY, enabled ? '1' : '0');
  } catch {
    // Ігноруємо у приватному режимі Safari або при переповненні сховища
  }
}

function applyGainRamp(
  gainNode: GainNode | null,
  ctx: AudioContext | null,
  targetValue: number,
  durationSec: number
): void {
  if (!gainNode || !gainNode.gain) return;
  const param = gainNode.gain;
  const safeTarget = Math.max(0.0001, targetValue);
  const now = ctx && typeof ctx.currentTime === 'number' && Number.isFinite(ctx.currentTime) ? ctx.currentTime : null;
  if (
    now !== null &&
    durationSec > 0 &&
    typeof param.cancelScheduledValues === 'function' &&
    typeof param.setValueAtTime === 'function' &&
    typeof param.linearRampToValueAtTime === 'function'
  ) {
    try {
      const currentVal = Number.isFinite(param.value) ? Math.max(0.0001, param.value) : safeTarget;
      param.cancelScheduledValues(now);
      param.setValueAtTime(currentVal, now);
      param.linearRampToValueAtTime(safeTarget, now + durationSec);
      return;
    } catch {
      // Фолбек на пряме присвоєння у моках
    }
  }
  param.value = safeTarget;
}

export class HomeMusicController {
  private static instance: HomeMusicController | null = null;

  private readonly soundManager: SoundManager;
  private enabled: boolean;
  private inValley: boolean = false;
  private currentTod: HomeMusicTodKey = 'day';
  private splashDeferred: boolean = false;
  private playbackToken: number = 0;
  private masterGain: GainNode | null = null;
  private masterCtx: AudioContext | null = null;
  private activeNode: ActiveBgmNode | null = null;
  private readonly fadingNodes: Set<ActiveBgmNode> = new Set();
  private readonly buffers: Map<string, AudioBuffer> = new Map();
  private readonly loadingPromises: Map<string, Promise<AudioBuffer | null>> = new Map();
  private readonly listeners: Set<() => void> = new Set();
  private duckReleaseTimerId: number | null = null;
  private isDucked: boolean = false;

  constructor(soundManager: SoundManager, initialEnabled: boolean = loadHomeMusicPreference()) {
    this.soundManager = soundManager;
    this.enabled = Boolean(initialEnabled);
    this.attachToSoundManager();
  }

  static getInstance(soundManager?: SoundManager): HomeMusicController {
    if (!HomeMusicController.instance) {
      HomeMusicController.instance = new HomeMusicController(soundManager || SoundManager.getInstance());
    }
    return HomeMusicController.instance;
  }

  static resetInstanceForTesting(): void {
    if (HomeMusicController.instance) {
      HomeMusicController.instance.dispose();
      HomeMusicController.instance = null;
    }
  }

  private attachToSoundManager(): void {
    this.soundManager.registerBgmHooks({
      onUnlock: () => this.handleAudioUnlocked(),
      onMuteChanged: (muted: boolean) => this.handleGlobalMuteChanged(muted),
      onVoiceActiveChanged: (active: boolean) => this.handleVoiceActiveChanged(active),
      onLifecycleHidden: () => this.handleLifecycleHidden(),
      onLifecycleVisible: () => this.handleLifecycleVisible(),
    });
  }

  isEnabled(): boolean {
    return this.enabled;
  }

  isGloballyMuted(): boolean {
    return this.soundManager.isMuted();
  }

  isEffectivelyOn(): boolean {
    return this.enabled && !this.soundManager.isMuted();
  }

  getCurrentTimeOfDay(): HomeMusicTodKey {
    return this.currentTod;
  }

  isInValley(): boolean {
    return this.inValley;
  }

  setDeferredUntilSplashClose(deferred: boolean): void {
    this.splashDeferred = Boolean(deferred);
    if (!this.splashDeferred && this.inValley && this.isEffectivelyOn()) {
      this.ensurePlaybackForCurrentTod(0.6);
    }
  }

  releaseSplashDeferral(): void {
    this.setDeferredUntilSplashClose(false);
  }

  setEnabled(nextEnabled: boolean): void {
    const next = Boolean(nextEnabled);
    if (this.enabled === next) return;
    this.enabled = next;
    saveHomeMusicPreference(next);
    if (!next) {
      this.stopPlaybackWithFade(220);
    } else if (this.inValley && !this.soundManager.isMuted() && !this.splashDeferred) {
      this.ensurePlaybackForCurrentTod(0.45);
    }
    this.notifyListeners();
  }

  toggleEnabled(): boolean {
    if (this.soundManager.isMuted()) {
      this.notifyListeners();
      return false;
    }
    this.setEnabled(!this.enabled);
    return this.enabled;
  }

  onChange(listener: () => void): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  enterValley(tod: HomeMusicTodKey): void {
    this.inValley = true;
    const prevTod = this.currentTod;
    this.currentTod = tod;
    if (!this.isEffectivelyOn() || this.splashDeferred) return;
    if (this.activeNode && this.activeNode.tod === tod && prevTod === tod) {
      return;
    }
    this.ensurePlaybackForCurrentTod(this.activeNode ? HOME_MUSIC_CROSSFADE_SEC : 0.65);
  }

  setTimeOfDay(tod: HomeMusicTodKey): void {
    if (this.currentTod === tod && this.activeNode && this.activeNode.tod === tod) return;
    this.currentTod = tod;
    if (this.inValley && this.isEffectivelyOn() && !this.splashDeferred) {
      this.ensurePlaybackForCurrentTod(HOME_MUSIC_CROSSFADE_SEC);
    }
  }

  leaveValley(fadeMs: number = HOME_MUSIC_LEAVE_FADE_MS): void {
    this.inValley = false;
    this.stopPlaybackWithFade(fadeMs);
  }

  dispose(): void {
    this.inValley = false;
    this.clearDuckReleaseTimer();
    this.stopAllNodesImmediately();
    safeDisconnectAudioNode(this.masterGain);
    this.masterGain = null;
    this.masterCtx = null;
    this.listeners.clear();
    this.soundManager.registerBgmHooks(null);
  }

  private notifyListeners(): void {
    this.listeners.forEach((fn) => {
      try {
        fn();
      } catch {
        // Ігноруємо помилки підписників UI
      }
    });
  }

  private handleGlobalMuteChanged(muted: boolean): void {
    if (muted) {
      this.stopAllNodesImmediately();
    } else if (this.inValley && this.enabled && !this.splashDeferred) {
      this.ensurePlaybackForCurrentTod(0.45);
    }
    this.notifyListeners();
  }

  private handleAudioUnlocked(): void {
    if (this.inValley && this.isEffectivelyOn() && !this.splashDeferred && !this.activeNode) {
      this.ensurePlaybackForCurrentTod(0.55);
    }
  }

  private handleLifecycleHidden(): void {
    this.clearDuckReleaseTimer();
    this.isDucked = false;
    this.stopAllNodesImmediately();
  }

  private handleLifecycleVisible(): void {
    if (!this.inValley || !this.isEffectivelyOn() || this.splashDeferred) return;
    const ctx = this.soundManager.getAudioContext();
    if (!ctx) return;
    if (isAudioContextResumable(ctx) && typeof ctx.resume === 'function') {
      ctx
        .resume()
        .then(() => {
          if (this.inValley && this.isEffectivelyOn() && !this.splashDeferred && !this.activeNode) {
            this.ensurePlaybackForCurrentTod(0.55);
          }
        })
        .catch(() => {
          // Safari iPadOS може вимагати дотик — onUnlock підхопить автоматично
        });
      return;
    }
    if (!this.activeNode) {
      this.ensurePlaybackForCurrentTod(0.55);
    }
  }

  private handleVoiceActiveChanged(active: boolean): void {
    const ctx = this.masterCtx;
    if (active) {
      this.clearDuckReleaseTimer();
      this.isDucked = true;
      applyGainRamp(this.masterGain, ctx, HOME_MUSIC_BASE_GAIN * HOME_MUSIC_DUCK_FACTOR, HOME_MUSIC_DUCK_IN_SEC);
      return;
    }
    if (!this.isDucked) return;
    this.clearDuckReleaseTimer();
    this.duckReleaseTimerId = window.setTimeout(() => {
      this.duckReleaseTimerId = null;
      this.isDucked = false;
      applyGainRamp(this.masterGain, this.masterCtx, HOME_MUSIC_BASE_GAIN, HOME_MUSIC_DUCK_OUT_SEC);
    }, HOME_MUSIC_DUCK_RELEASE_MS);
  }

  private clearDuckReleaseTimer(): void {
    if (this.duckReleaseTimerId !== null) {
      window.clearTimeout(this.duckReleaseTimerId);
      this.duckReleaseTimerId = null;
    }
  }

  private ensureMasterGain(ctx: AudioContext): GainNode {
    if (this.masterGain && this.masterCtx === ctx) {
      return this.masterGain;
    }
    safeDisconnectAudioNode(this.masterGain);
    const master = ctx.createGain();
    master.gain.value = this.isDucked ? HOME_MUSIC_BASE_GAIN * HOME_MUSIC_DUCK_FACTOR : HOME_MUSIC_BASE_GAIN;
    master.connect(ctx.destination);
    this.masterGain = master;
    this.masterCtx = ctx;
    return master;
  }

  private ensurePlaybackForCurrentTod(fadeInSec: number): void {
    if (!this.inValley || !this.isEffectivelyOn() || this.splashDeferred) return;
    const ctx = this.soundManager.getAudioContext();
    if (!ctx) return;

    if (isAudioContextResumable(ctx)) {
      if (typeof ctx.resume === 'function') {
        ctx
          .resume()
          .then(() => {
            if (ctx.state === 'running' && this.inValley && this.isEffectivelyOn() && !this.splashDeferred && !this.activeNode) {
              this.ensurePlaybackForCurrentTod(fadeInSec);
            }
          })
          .catch(() => {
            // Очікуємо першого жесту користувача через onUnlock
          });
      }
      return;
    }

    const tod = this.currentTod;
    const clipId = HOME_MUSIC_TRACK_IDS[tod];
    const token = ++this.playbackToken;

    const startWithBuffer = (buf: AudioBuffer | null): void => {
      if (!buf || token !== this.playbackToken || !this.inValley || !this.isEffectivelyOn() || this.splashDeferred) {
        return;
      }
      const liveCtx = this.soundManager.getAudioContext();
      if (!liveCtx || isAudioContextResumable(liveCtx)) return;
      if (this.activeNode && this.activeNode.tod === tod) return;

      const outgoing = this.activeNode;
      this.activeNode = null;
      if (outgoing) {
        this.fadeOutNode(outgoing, Math.round(fadeInSec * 1000));
      }

      const master = this.ensureMasterGain(liveCtx);
      const src = liveCtx.createBufferSource();
      const trackGain = liveCtx.createGain();
      src.buffer = buf;
      src.loop = true;
      trackGain.gain.value = 0.0001;
      src.connect(trackGain);
      trackGain.connect(master);

      const entry: ActiveBgmNode = { tod, source: src, gain: trackGain, stopTimerId: null };
      this.activeNode = entry;
      src.start(0);
      applyGainRamp(trackGain, liveCtx, 1.0, fadeInSec);
    };

    const cached = this.buffers.get(clipId);
    if (cached) {
      startWithBuffer(cached);
    } else {
      this.loadTrackBuffer(clipId, ctx).then(startWithBuffer);
    }
  }

  private loadTrackBuffer(clipId: string, ctx: AudioContext): Promise<AudioBuffer | null> {
    const cached = this.buffers.get(clipId);
    if (cached) return Promise.resolve(cached);
    const inflight = this.loadingPromises.get(clipId);
    if (inflight) return inflight;

    const url = this.soundManager.getClipUrl(clipId);
    const promise = fetch(url)
      .then((res) => (res.ok ? res.arrayBuffer() : Promise.reject(new Error(`Missing ${url}`))))
      .then((arr) => ctx.decodeAudioData(arr))
      .then((decoded) => {
        this.buffers.set(clipId, decoded);
        this.loadingPromises.delete(clipId);
        return decoded;
      })
      .catch(() => {
        this.loadingPromises.delete(clipId);
        return null;
      });

    this.loadingPromises.set(clipId, promise);
    return promise;
  }

  private fadeOutNode(node: ActiveBgmNode, fadeMs: number): void {
    this.fadingNodes.add(node);
    const sec = Math.max(0.02, fadeMs / 1000);
    applyGainRamp(node.gain, this.masterCtx, 0.0001, sec);
    node.stopTimerId = window.setTimeout(() => {
      node.stopTimerId = null;
      this.fadingNodes.delete(node);
      this.teardownNode(node);
    }, Math.max(20, fadeMs + 30));
  }

  private stopPlaybackWithFade(fadeMs: number): void {
    this.playbackToken += 1;
    if (this.activeNode) {
      const node = this.activeNode;
      this.activeNode = null;
      this.fadeOutNode(node, fadeMs);
    }
  }

  private stopAllNodesImmediately(): void {
    this.playbackToken += 1;
    if (this.activeNode) {
      this.teardownNode(this.activeNode);
      this.activeNode = null;
    }
    this.fadingNodes.forEach((node) => this.teardownNode(node));
    this.fadingNodes.clear();
  }

  private teardownNode(node: ActiveBgmNode): void {
    if (node.stopTimerId !== null) {
      window.clearTimeout(node.stopTimerId);
      node.stopTimerId = null;
    }
    try {
      node.source.stop();
    } catch {
      // Вже зупинено
    }
    safeDisconnectAudioNode(node.source);
    safeDisconnectAudioNode(node.gain);
  }
}
