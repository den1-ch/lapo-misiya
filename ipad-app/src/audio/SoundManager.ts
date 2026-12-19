/**
 * Секвенсер звуку та низьколатентний Web Audio рушій «Лапо-Місія» v5.0:
 * • Пріоритетне декодування UI-ефектів + фоновий батч-прелоад (по 6 файлів паралельно).
 * • Підтримка Mute/Unmute із localStorage та чистої зупинки голосу/лупів на visibilitychange/pagehide.
 * • Єдиний голосовий потік (AudioSequencer), безшовний playLoop та Safari playback session.
 */

import { ChildSpeechMode } from '../data/ChildProfileStore';
import {
  attachAudioLifecycleListeners,
  AudioPreloadQueue,
  DEFAULT_PRELOAD_CONCURRENCY,
  isAudioContextResumable,
  loadMutedPreference,
  safeDisconnectAudioNode,
  saveMutedPreference,
  SoundBgmHooks,
} from './AudioPreloadQueue';
import { CustomWordSpeechEngine } from './CustomWordSpeechEngine';

export interface AudioManifestEntry {
  file: string;
  durationMs: number;
  isLoop: boolean;
  category: string;
}

export interface AudioStep {
  clipId: string | null;
  pauseAfterMs: number;
  onStepStart?: (() => void) | null;
}

export type VoiceSequenceStep = AudioStep;

const PRAISE_IDS = ['snd_praise', 'snd_praise_2', 'snd_praise_3', 'snd_praise_4', 'snd_praise_5'];

export class SoundManager {
  private static instance: SoundManager | null = null;

  private audioCtx: AudioContext | null = null;
  private manifest: Record<string, AudioManifestEntry> = {};
  private buffers: Map<string, AudioBuffer> = new Map();
  private loadingPromises: Map<string, Promise<AudioBuffer | null>> = new Map();

  private activeVoiceSource: AudioBufferSourceNode | null = null;
  private voicePlayToken: number = 0;
  private activeLoopSource: AudioBufferSourceNode | null = null;
  private activeLoopGain: GainNode | null = null;
  private activeLoopClipId: string | null = null;
  private sequenceToken: number = 0;
  private sequenceTimerId: number | null = null;
  private activeSequenceOnCancel: (() => void) | null = null;
  private lastPraiseIndex: number = -1;
  private unlocked: boolean = false;
  private muted: boolean = loadMutedPreference();
  private listenersInstalled: boolean = false;
  private pendingUnlockAction: (() => void) | null = null;
  private bgmHooks: SoundBgmHooks | null = null;
  private readonly preloadQueue: AudioPreloadQueue;
  private readonly customSpeech: CustomWordSpeechEngine;

  constructor() {
    this.preloadQueue = new AudioPreloadQueue((id) => this.loadClipBuffer(id), DEFAULT_PRELOAD_CONCURRENCY);
    this.customSpeech = new CustomWordSpeechEngine({
      isMuted: () => this.muted,
      playSyllableSteps: (steps, onComplete, onCancel) => this.playSequence(steps, onComplete, onCancel),
    });
  }

  static getInstance(): SoundManager {
    if (!SoundManager.instance) SoundManager.instance = new SoundManager();
    return SoundManager.instance;
  }

  static step(clipId: string | null, pauseAfterMs: number = 0): AudioStep {
    return { clipId, pauseAfterMs: Math.max(0, pauseAfterMs), onStepStart: null };
  }

  static stepWithAction(clipId: string | null, pauseAfterMs: number, onStepStart: () => void): AudioStep {
    return { clipId, pauseAfterMs: Math.max(0, pauseAfterMs), onStepStart };
  }

  static pauseStep(pauseAfterMs: number, onStepStart?: (() => void) | null): AudioStep {
    return { clipId: null, pauseAfterMs: Math.max(0, pauseAfterMs), onStepStart: onStepStart || null };
  }

  isMuted(): boolean { return this.muted; }
  isAudioBlocked(): boolean { return !this.muted && isAudioContextResumable(this.audioCtx); }
  setMuted(muted: boolean): void { const next = Boolean(muted); this.muted = next; saveMutedPreference(next); if (next) this.stopAll(); this.bgmHooks?.onMuteChanged?.(next); }
  toggleMuted(): boolean { this.setMuted(!this.muted); return this.muted; }
  registerBgmHooks(hooks: SoundBgmHooks | null): void { this.bgmHooks = hooks; }
  getAudioContext(): AudioContext | null { return this.ensureContext(); }
  getClipUrl(clipId: string): string { const e = this.manifest[clipId]; return e ? e.file : `assets/audio/${clipId}.m4a`; }

  async init(): Promise<void> {
    this.configureSafariPlaybackSession();
    this.installLifecycleAndUnlockListeners();

    try {
      const resp = await fetch('assets/audio/audio-manifest.json');
      if (resp.ok) this.manifest = await resp.json();
    } catch {
      // Працює далі навіть якщо маніфест ще підвантажується
    }

    // Спочатку пріоритетно завантажуємо критичні UI-ефекти та похвалу, решту — батчами по 6 файлів у фоні
    const priorityIds = [
      'snd_pop', 'snd_snap', 'snd_flip', 'snd_wrong', 'snd_success', 'prompt_bridge', 'prompt_balloon',
      'prompt_train', 'prompt_word', 'prompt_memory', 'prompt_stickers', 'prompt_hint', ...PRAISE_IDS,
    ];
    this.preload(priorityIds, true);
    setTimeout(() => this.preload(Object.keys(this.manifest).filter((k) => this.manifest[k]?.category !== 'bgm'), false), 180);
  }

  private configureSafariPlaybackSession(): void {
    try {
      const nav = navigator as unknown as { audioSession?: { type: string } };
      if (nav && nav.audioSession) {
        nav.audioSession.type = 'playback';
      }
    } catch {
      // Доступно на iPadOS 17+ Safari WebKit
    }
  }

  private ensureContext(): AudioContext | null {
    if (typeof window === 'undefined') return null;
    if (!this.audioCtx) {
      const Ctx =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
      if (Ctx) {
        this.audioCtx = new Ctx({ latencyHint: 'interactive' });
      }
    }
    return this.audioCtx;
  }

  private flushPendingUnlock(): void {
    if (this.audioCtx && this.audioCtx.state === 'running') {
      if (this.pendingUnlockAction) {
        const fn = this.pendingUnlockAction;
        this.pendingUnlockAction = null;
        fn();
      }
      this.bgmHooks?.onUnlock?.();
    }
  }

  unlockFromUserGesture(): void {
    this.configureSafariPlaybackSession();
    const ctx = this.ensureContext();
    if (!ctx) return;

    if (!this.unlocked) {
      try {
        const silent = ctx.createBuffer(1, 1, 22050);
        const src = ctx.createBufferSource();
        src.buffer = silent;
        src.connect(ctx.destination);
        src.onended = () => safeDisconnectAudioNode(src);
        src.start(0);
        this.unlocked = true;
      } catch {
        // Ігноруємо
      }
    }

    if (isAudioContextResumable(ctx)) {
      ctx.resume().then(() => this.flushPendingUnlock()).catch(() => {});
    } else {
      this.flushPendingUnlock();
    }
  }

  private installLifecycleAndUnlockListeners(): void {
    if (this.listenersInstalled) return;
    this.listenersInstalled = true;
    attachAudioLifecycleListeners(
      () => this.unlockFromUserGesture(),
      () => {
        this.stopAll();
        this.bgmHooks?.onLifecycleHidden?.();
        if (this.audioCtx && this.audioCtx.state === 'running' && typeof this.audioCtx.suspend === 'function') {
          this.audioCtx.suspend().catch(() => {});
        }
      },
      () => {
        this.configureSafariPlaybackSession();
        this.bgmHooks?.onLifecycleVisible?.();
      }
    );
  }

  preload(clipIds: string[], highPriority: boolean = false): void {
    const missing = clipIds.filter((id) => Boolean(id) && !this.buffers.has(id));
    if (missing.length > 0) this.preloadQueue.enqueue(missing, highPriority);
  }

  private loadClipBuffer(clipId: string): Promise<AudioBuffer | null> {
    const existing = this.buffers.get(clipId);
    if (existing) return Promise.resolve(existing);
    const inflight = this.loadingPromises.get(clipId);
    if (inflight) return inflight;

    const ctx = this.ensureContext();
    if (!ctx) return Promise.resolve(null);

    const entry = this.manifest[clipId];
    const url = entry ? entry.file : `assets/audio/${clipId}.m4a`;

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

  getDurationMs(clipId: string | null): number {
    if (!clipId) return 0;
    const buf = this.buffers.get(clipId);
    if (buf && buf.duration > 0) {
      return Math.max(160, Math.round(buf.duration * 1000));
    }
    const entry = this.manifest[clipId];
    if (entry && entry.durationMs > 0) {
      return entry.durationMs;
    }
    return 600;
  }

  private isTactileClickEffect(clipId: string): boolean { return clipId === 'snd_pop' || clipId === 'snd_snap' || clipId === 'snd_flip'; }
  playEffect(clipId: string): void { this.playEffectPitched(clipId, 1.0, 0.85); }
  playPop(): void { this.playEffectPitched('snd_pop', 1.15, 0.9); }

  playEffectPitched(clipId: string, rate: number = 1.0, volume: number = 0.85): void {
    if (!clipId || this.muted) return;
    const ctx = this.ensureContext();
    if (!ctx) return;
    if (isAudioContextResumable(ctx)) ctx.resume().catch(() => {});

    const safeRate = Math.max(0.5, Math.min(2.0, rate));
    const safeVol = Math.max(0.04, Math.min(1.0, volume));

    const playDecoded = (buf: AudioBuffer | null): void => {
      if (!buf || !this.audioCtx || this.muted) return;
      const src = this.audioCtx.createBufferSource();
      const gain = this.audioCtx.createGain();
      src.buffer = buf;
      src.playbackRate.value = safeRate;
      gain.gain.value = safeVol;
      src.connect(gain);
      gain.connect(this.audioCtx.destination);
      src.onended = () => { safeDisconnectAudioNode(src); safeDisconnectAudioNode(gain); };
      src.start(0);
    };

    const cached = this.buffers.get(clipId);
    if (cached) {
      playDecoded(cached);
    } else {
      this.loadClipBuffer(clipId).then(playDecoded);
    }
  }

  playSound(clipId: string): void {
    if (!clipId) return;
    if (this.isTactileClickEffect(clipId)) {
      this.playEffect(clipId);
    } else {
      this.cancelSequence();
      this.playVoiceInternal(clipId);
    }
  }

  playVoice(clipId: string | null): void {
    if (!clipId) return;
    this.playSound(clipId);
  }

  playVoiceAfterPause(clipId: string, pauseBeforeMs: number): void {
    if (!clipId) return;
    this.playSequence([SoundManager.pauseStep(pauseBeforeMs, null), SoundManager.step(clipId, 0)]);
  }

  private playVoiceInternal(clipId: string): void {
    if (!clipId || this.muted) return;
    this.stopActiveVoice();
    const myVoiceToken = ++this.voicePlayToken;
    const ctx = this.ensureContext();
    if (!ctx) return;
    if (isAudioContextResumable(ctx)) ctx.resume().catch(() => {});

    const startBuffer = (buf: AudioBuffer | null): void => {
      if (!buf || !this.audioCtx || this.muted || myVoiceToken !== this.voicePlayToken) return;
      this.stopActiveVoice();
      const src = this.audioCtx.createBufferSource();
      src.buffer = buf;
      src.connect(this.audioCtx.destination);
      src.onended = () => {
        safeDisconnectAudioNode(src);
        if (this.activeVoiceSource === src) {
          this.activeVoiceSource = null;
          this.bgmHooks?.onVoiceActiveChanged?.(false);
        }
      };
      this.activeVoiceSource = src;
      this.bgmHooks?.onVoiceActiveChanged?.(true);
      src.start(0);
    };

    const cached = this.buffers.get(clipId);
    if (cached) {
      startBuffer(cached);
    } else {
      this.loadClipBuffer(clipId).then(startBuffer);
    }
  }

  private stopActiveVoice(): void {
    this.voicePlayToken += 1;
    this.customSpeech.stop();
    if (this.activeVoiceSource) {
      const prev = this.activeVoiceSource;
      this.activeVoiceSource = null;
      try { prev.onended = null; prev.stop(); } catch { /* Вже зупинено */ }
      safeDisconnectAudioNode(prev);
      this.bgmHooks?.onVoiceActiveChanged?.(false);
    }
  }

  cancelSequence(): void {
    this.sequenceToken += 1;
    this.pendingUnlockAction = null;
    if (this.sequenceTimerId !== null) {
      window.clearTimeout(this.sequenceTimerId);
      this.sequenceTimerId = null;
    }
    this.stopActiveVoice();
    const onCancel = this.activeSequenceOnCancel;
    this.activeSequenceOnCancel = null;
    if (onCancel) onCancel();
  }

  cancelPendingSequences(): void {
    this.cancelSequence();
  }

  playSequence(steps: AudioStep[], onComplete?: (() => void) | null, onCancel?: (() => void) | null): void {
    this.cancelSequence();
    if (!steps || steps.length === 0) {
      if (onComplete) onComplete();
      return;
    }

    if (this.sequenceTimerId !== null) {
      window.clearTimeout(this.sequenceTimerId);
      this.sequenceTimerId = null;
    }
    this.pendingUnlockAction = null;
    this.stopActiveVoice();
    const ctx = this.ensureContext();
    const token = ++this.sequenceToken;
    this.activeSequenceOnCancel = onCancel || null;

    if (!this.muted && ctx && isAudioContextResumable(ctx)) {
      let started = false;
      const startOnce = (): void => {
        if (started || token !== this.sequenceToken) return;
        started = true;
        this.pendingUnlockAction = null;
        this.runSequenceStep(steps, 0, token, onComplete || null);
      };
      const queuePending = (): void => {
        if (!started && token === this.sequenceToken) this.pendingUnlockAction = startOnce;
      };
      // Одразу ставимо в чергу на випадок, якщо Safari iPadOS затримає resume() до першого дотику
      queuePending();
      ctx
        .resume()
        .then(() => { if (ctx.state === 'running') startOnce(); })
        .catch(() => queuePending());
      return;
    }

    this.runSequenceStep(steps, 0, token, onComplete || null);
  }

  private runSequenceStep(
    steps: AudioStep[],
    index: number,
    token: number,
    onComplete: (() => void) | null
  ): void {
    if (token !== this.sequenceToken) return;
    if (index >= steps.length) {
      this.activeVoiceSource = null;
      this.activeSequenceOnCancel = null;
      if (onComplete) onComplete();
      return;
    }

    const current = steps[index];
    if (current.onStepStart) {
      current.onStepStart();
    }
    if (token !== this.sequenceToken) return;

    const proceedAfterClip = (durationMs: number): void => {
      if (token !== this.sequenceToken) return;
      const totalWaitMs = durationMs + current.pauseAfterMs;
      if (totalWaitMs <= 0) {
        this.runSequenceStep(steps, index + 1, token, onComplete);
      } else {
        this.sequenceTimerId = window.setTimeout(() => {
          this.sequenceTimerId = null;
          this.runSequenceStep(steps, index + 1, token, onComplete);
        }, totalWaitMs);
      }
    };

    if (current.clipId && !this.muted) {
      const clipId = current.clipId;
      const cached = this.buffers.get(clipId);
      if (cached) {
        this.playVoiceInternal(clipId);
        proceedAfterClip(this.getDurationMs(clipId));
      } else {
        this.loadClipBuffer(clipId).then(() => {
          if (token !== this.sequenceToken) return;
          if (this.muted) { proceedAfterClip(current.onStepStart ? 180 : 0); return; }
          this.playVoiceInternal(clipId);
          proceedAfterClip(this.getDurationMs(clipId));
        });
      }
    } else if (current.clipId && this.muted) {
      proceedAfterClip(current.onStepStart ? 180 : 0);
    } else {
      proceedAfterClip(0);
    }
  }

  pickRandomPraiseId(): string {
    let nextIdx = Math.floor(Math.random() * PRAISE_IDS.length);
    if (nextIdx === this.lastPraiseIndex) {
      nextIdx = (nextIdx + 1) % PRAISE_IDS.length;
    }
    this.lastPraiseIndex = nextIdx;
    return PRAISE_IDS[nextIdx];
  }

  playRandomPraise(): void {
    this.playSound(this.pickRandomPraiseId());
  }

  playLoop(clipId: string): void {
    if (!clipId || this.muted) return;
    this.cancelSequence();
    this.stopLoop();
    this.activeLoopClipId = clipId;

    const ctx = this.ensureContext();
    if (!ctx) return;
    if (isAudioContextResumable(ctx)) ctx.resume().catch(() => {});

    const startLoopBuffer = (buf: AudioBuffer | null): void => {
      if (!buf || !this.audioCtx || this.muted || this.activeLoopClipId !== clipId) return;
      this.stopLoopSourceOnly();
      const src = this.audioCtx.createBufferSource();
      const gain = this.audioCtx.createGain();
      src.buffer = buf;
      src.loop = true;
      gain.gain.value = 0.88;
      src.connect(gain);
      gain.connect(this.audioCtx.destination);
      this.activeLoopSource = src;
      this.activeLoopGain = gain;
      src.start(0);
    };

    const cached = this.buffers.get(clipId);
    if (cached) {
      startLoopBuffer(cached);
    } else {
      this.loadClipBuffer(clipId).then(startLoopBuffer);
    }
  }

  private stopLoopSourceOnly(): void {
    if (this.activeLoopSource) {
      try { this.activeLoopSource.stop(); } catch { /* Ігноруємо */ }
      safeDisconnectAudioNode(this.activeLoopSource);
      this.activeLoopSource = null;
    }
    safeDisconnectAudioNode(this.activeLoopGain);
    this.activeLoopGain = null;
  }

  isLocalUkrainianTtsAvailable(): boolean { return this.customSpeech.isLocalUkrainianTtsAvailable(); }
  willUseLocalTtsForCustomWord(mode: ChildSpeechMode): boolean { return this.customSpeech.willUseLocalTts(mode); }
  onTtsAvailabilityChanged(listener: () => void): () => void { return this.customSpeech.onAvailabilityChanged(listener); }
  speakCustomWord(word: string, speechMode: ChildSpeechMode, onComplete?: (() => void) | null, onCancel?: (() => void) | null): void {
    this.cancelSequence();
    this.bgmHooks?.onVoiceActiveChanged?.(true);
    this.customSpeech.speak(word, speechMode, () => { this.bgmHooks?.onVoiceActiveChanged?.(false); onComplete?.(); }, () => { this.bgmHooks?.onVoiceActiveChanged?.(false); onCancel?.(); });
  }
  stopLoop(): void { this.activeLoopClipId = null; this.stopLoopSourceOnly(); }
  stopAll(): void { this.cancelSequence(); this.stopLoop(); }
}
