import fs from 'node:fs';
import path from 'node:path';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  AudioPreloadQueue,
  isAudioContextResumable,
  loadMutedPreference,
  safeDisconnectAudioNode,
  saveMutedPreference,
  SOUND_MUTE_STORAGE_KEY,
} from '../../src/audio/AudioPreloadQueue';
import { AudioManifestEntry, SoundManager } from '../../src/audio/SoundManager';
import { JuicySpring, proMotionLoop, registerTactileMicroClick, Spring1D, syncRetinaCanvas } from '../../src/engine/JuicySpring';
import { GameSessionRules } from '../../src/ports/FeedbackPorts';

function loadRealFlatAudioManifest(): Record<string, AudioManifestEntry> {
  const pubPath = path.resolve(__dirname, '../../public/assets/audio/audio-manifest.json');
  const sharedPath = path.resolve(__dirname, '../../../shared-assets/web-audio/audio-manifest.json');
  return JSON.parse(fs.readFileSync(fs.existsSync(pubPath) ? pubPath : sharedPath, 'utf8'));
}

const REAL_MANIFEST = loadRealFlatAudioManifest();

interface FakeSourceNode {
  buffer: AudioBuffer | null; loop: boolean; playbackRate: { value: number }; onended: (() => void) | null;
  connect: ReturnType<typeof vi.fn>; disconnect: ReturnType<typeof vi.fn>;
  start: ReturnType<typeof vi.fn>; stop: ReturnType<typeof vi.fn>;
}

function installFakeAudioEnv(initialState: 'running' | 'suspended' | 'interrupted' = 'running', resumeSucceeds = true) {
  const sources: FakeSourceNode[] = [];
  const gains: Array<{ gain: { value: number }; connect: ReturnType<typeof vi.fn>; disconnect: ReturnType<typeof vi.fn> }> = [];
  const ctx = {
    state: initialState as string,
    destination: {},
    createBuffer: vi.fn(() => ({ duration: 0.01 }) as AudioBuffer),
    createBufferSource: vi.fn(() => {
      const node: FakeSourceNode = {
        buffer: null, loop: false, playbackRate: { value: 1 }, onended: null,
        connect: vi.fn(), disconnect: vi.fn(), start: vi.fn(), stop: vi.fn(),
      };
      sources.push(node);
      return node;
    }),
    createGain: vi.fn(() => {
      const g = { gain: { value: 1 }, connect: vi.fn(), disconnect: vi.fn() };
      gains.push(g);
      return g;
    }),
    decodeAudioData: vi.fn(async () => ({ duration: 0.35 }) as AudioBuffer),
    resume: vi.fn(async () => { if (!resumeSucceeds) throw new Error('Gesture required'); ctx.state = 'running'; }),
    suspend: vi.fn(async () => { ctx.state = 'suspended'; }),
  };
  vi.stubGlobal('AudioContext', vi.fn(function () { return ctx; }));
  const fetchMock = vi.fn(async (url: string) => {
    if (String(url).includes('audio-manifest.json')) return { ok: true, json: async () => REAL_MANIFEST };
    if (String(url).includes('missing_404')) return { ok: false, arrayBuffer: async () => new ArrayBuffer(0) };
    return { ok: true, arrayBuffer: async () => new ArrayBuffer(8) };
  });
  vi.stubGlobal('fetch', fetchMock);
  return { ctx, sources, gains, fetchMock };
}

function trackDomListeners() {
  const cleanups: Array<() => void> = [];
  const origWin = window.addEventListener.bind(window);
  const origDoc = document.addEventListener.bind(document);
  vi.spyOn(window, 'addEventListener').mockImplementation((t, fn, o) => { origWin(t, fn, o); cleanups.push(() => window.removeEventListener(t, fn, o)); });
  vi.spyOn(document, 'addEventListener').mockImplementation((t, fn, o) => { origDoc(t, fn, o); cleanups.push(() => document.removeEventListener(t, fn, o)); });
  return () => cleanups.forEach((off) => off());
}

describe('AudioPreloadQueue & Mute preferences', () => {
  it('обмежує паралельність батчів, дедуплікує ID та пріоритезує highPriority', async () => {
    let inFlight = 0;
    let peak = 0;
    const startedOrder: string[] = [];
    const resolvers = new Map<string, () => void>();
    const queue = new AudioPreloadQueue((id) => {
      inFlight += 1;
      peak = Math.max(peak, inFlight);
      startedOrder.push(id);
      return new Promise<void>((resolve, reject) => {
        resolvers.set(id, () => {
          inFlight -= 1;
          if (id === 'bad_clip') reject(new Error('decode failed'));
          else resolve();
        });
      });
    }, 3);

    queue.enqueue([''], false);
    queue.enqueue(['c1', 'c2', 'c3', 'c4', 'c4', '', 'bad_clip'], false);
    queue.enqueue(['urgent'], true);
    expect([queue.getActiveCount(), queue.getQueuedCount()]).toEqual([3, 3]);
    await Promise.resolve();
    expect(peak).toBe(3);

    while (resolvers.size > 0 || queue.getActiveCount() > 0) {
      const batch = Array.from(resolvers.values());
      resolvers.clear();
      batch.forEach((done) => done());
      await new Promise((r) => setTimeout(r, 0));
    }
    expect([peak, queue.getActiveCount(), queue.getQueuedCount()]).toEqual([3, 0, 0]);
    expect(startedOrder.indexOf('urgent')).toBe(3);
  });

  it('зберігає/читає Mute та стійкий до помилок localStorage', () => {
    expect(loadMutedPreference()).toBe(false);
    saveMutedPreference(true);
    expect(localStorage.getItem(SOUND_MUTE_STORAGE_KEY)).toBe('1');
    expect(loadMutedPreference()).toBe(true);
    saveMutedPreference(false);
    expect(loadMutedPreference()).toBe(false);

    vi.spyOn(localStorage, 'getItem').mockImplementation(() => { throw new Error('blocked'); });
    vi.spyOn(localStorage, 'setItem').mockImplementation(() => { throw new DOMException('QuotaExceededError'); });
    expect(loadMutedPreference()).toBe(false);
    expect(() => saveMutedPreference(true)).not.toThrow();
  });
});

describe('SoundManager (реальний плоский audio-manifest.json + lifecycle)', () => {
  let cleanupListeners: (() => void) | null = null;

  afterEach(() => {
    cleanupListeners?.();
    cleanupListeners = null;
    vi.useRealTimers();
    vi.unstubAllGlobals();
    Object.defineProperty(document, 'hidden', { configurable: true, value: false });
  });

  it('завантажує реальний плоский audio-manifest.json, рахує тривалості й відтворює ефекти/лупи/похвалу', async () => {
    vi.useFakeTimers();
    cleanupListeners = trackDomListeners();
    const { ctx, sources, gains, fetchMock } = installFakeAudioEnv('running');

    // Перевіряємо реальну плоску структуру маніфесту (Record<string, AudioManifestEntry>)
    expect(REAL_MANIFEST.snd_pop).toMatchObject({ isLoop: false });
    expect(REAL_MANIFEST.snd_m_loop).toMatchObject({ isLoop: true, category: 'loop' });
    expect(REAL_MANIFEST.prompt_bridge.durationMs).toBeGreaterThan(1000);
    expect(Object.keys(REAL_MANIFEST).length).toBeGreaterThan(100);

    const sm = new SoundManager();
    await sm.init();
    expect(fetchMock).toHaveBeenCalledWith('assets/audio/audio-manifest.json');
    expect([sm.getDurationMs(null), sm.getDurationMs('prompt_bridge'), sm.getDurationMs('unknown_clip')]).toEqual([
      0, REAL_MANIFEST.prompt_bridge.durationMs, 600,
    ]);

    sm.playSound(''); sm.playVoice(null); sm.playVoiceAfterPause('', 50); sm.playEffect('missing_404');
    await vi.advanceTimersByTimeAsync(10);

    // Ефекти (uncached + cached) і кламп rate/volume
    sm.playPop();
    sm.playEffect('snd_snap');
    await vi.advanceTimersByTimeAsync(10);
    sm.playEffectPitched('snd_pop', 3.0, 2.0);
    expect(sources.length).toBeGreaterThan(0);
    expect(gains.some((g) => g.gain.value === 1.0)).toBe(true);
    expect(sm.getDurationMs('snd_pop')).toBe(350);

    // Похвала ніколи не повторюється двічі поспіль навіть при однаковому Math.random()
    vi.spyOn(Math, 'random').mockReturnValue(0.2);
    const first = sm.pickRandomPraiseId();
    expect(sm.pickRandomPraiseId()).not.toBe(first);
    sm.playRandomPraise();

    // Луп (uncached + cached + suspended resume) і зупинка
    ctx.state = 'suspended';
    sm.playLoop('snd_m_loop');
    await vi.advanceTimersByTimeAsync(10);
    sm.playLoop('snd_m_loop');
    const loopNode = sources.find((s) => s.loop);
    expect(loopNode).toBeDefined();
    sm.stopLoop();
    expect(loopNode?.stop).toHaveBeenCalled();

    // Голос (uncached + cached + onended), послідовність із кешованим кліпом і синглтон
    sm.playVoice('word_kit');
    await vi.advanceTimersByTimeAsync(10);
    sm.playVoice('word_kit');
    const lastVoice = sources[sources.length - 1];
    lastVoice.onended?.();
    sm.playVoiceAfterPause('word_kit', 50);
    await vi.advanceTimersByTimeAsync(500);
    sm.stopAll();
    expect(SoundManager.getInstance()).toBe(SoundManager.getInstance());
  });

  it('викликає onCancel при visibilitychange / pagehide і коректно працює у режимі Mute/Unmute', async () => {
    vi.useFakeTimers();
    cleanupListeners = trackDomListeners();
    const { ctx } = installFakeAudioEnv('running');
    const audioSession = { type: 'auto' };
    Object.defineProperty(navigator, 'audioSession', { configurable: true, value: audioSession });

    const sm = new SoundManager();
    await sm.init();
    expect(audioSession.type).toBe('playback');

    const emptyDone = vi.fn();
    sm.playSequence([], emptyDone);
    expect(emptyDone).toHaveBeenCalledTimes(1);

    const onCancelVis = vi.fn();
    const onStep = vi.fn();
    sm.playSequence([SoundManager.stepWithAction('prompt_bridge', 200, onStep), SoundManager.pauseStep(500)], vi.fn(), onCancelVis);
    await vi.advanceTimersByTimeAsync(20);
    expect(onStep).toHaveBeenCalledTimes(1);

    Object.defineProperty(document, 'hidden', { configurable: true, value: true });
    document.dispatchEvent(new Event('visibilitychange'));
    expect(onCancelVis).toHaveBeenCalledTimes(1);
    expect(ctx.suspend).toHaveBeenCalled();

    Object.defineProperty(document, 'hidden', { configurable: true, value: false });
    document.dispatchEvent(new Event('visibilitychange'));
    const onCancelHide = vi.fn();
    sm.playSequence([SoundManager.step('snd_a', 300)], vi.fn(), onCancelHide);
    window.dispatchEvent(new Event('pagehide'));
    expect(onCancelHide).toHaveBeenCalledTimes(1);

    // Mute / Unmute: не запускає ефекти/лупи, але завершує playSequence
    expect(sm.toggleMuted()).toBe(true);
    expect(sm.isMuted()).toBe(true);
    sm.playEffect('snd_pop');
    sm.playLoop('snd_m_loop');
    const mutedDone = vi.fn();
    sm.playSequence([SoundManager.stepWithAction('snd_a', 50, vi.fn()), SoundManager.step('snd_b', 0)], mutedDone);
    await vi.advanceTimersByTimeAsync(400);
    expect(mutedDone).toHaveBeenCalledTimes(1);
    expect(sm.toggleMuted()).toBe(false);
  });

  it('підтримує suspended AudioContext (авто-resume і pendingUnlockAction) та збій fetch маніфесту', async () => {
    vi.useFakeTimers();
    cleanupListeners = trackDomListeners();
    const { ctx, fetchMock } = installFakeAudioEnv('suspended', false);
    fetchMock.mockRejectedValueOnce(new Error('offline'));

    const sm = new SoundManager();
    await sm.init();
    const doneGesture = vi.fn();
    sm.playSequence([SoundManager.pauseStep(50)], doneGesture);
    await vi.advanceTimersByTimeAsync(100);
    expect(doneGesture).not.toHaveBeenCalled();

    ctx.resume.mockImplementationOnce(async () => { ctx.state = 'running'; });
    window.dispatchEvent(new Event('pointerdown'));
    await vi.advanceTimersByTimeAsync(100);
    expect(doneGesture).toHaveBeenCalledTimes(1);

    // Автоматичний resume при suspended контексті + повторний unlock у running стані
    ctx.state = 'suspended';
    ctx.resume.mockImplementationOnce(async () => { ctx.state = 'running'; });
    const doneAuto = vi.fn();
    sm.playSequence([SoundManager.pauseStep(0)], doneAuto);
    await vi.advanceTimersByTimeAsync(20);
    expect(doneAuto).toHaveBeenCalledTimes(1);
    sm.unlockFromUserGesture();
    sm.playEffect('snd_pop');
    sm.cancelPendingSequences();
  });

  it('гарантує одноразовий запуск runSequenceStep() через startOnce(), підтримує interrupted, muted після loadClipBuffer та disconnect()', async () => {
    vi.useFakeTimers();
    cleanupListeners = trackDomListeners();
    const { ctx, sources, gains } = installFakeAudioEnv('suspended');

    // Допоміжні хелпери AudioPreloadQueue
    expect(isAudioContextResumable(null)).toBe(false);
    expect(isAudioContextResumable({ state: 'interrupted' } as unknown as AudioContext)).toBe(true);
    expect(isAudioContextResumable({ state: 'running' } as unknown as AudioContext)).toBe(false);
    expect(() => safeDisconnectAudioNode(null)).not.toThrow();
    expect(() => safeDisconnectAudioNode({ disconnect: () => { throw new Error('already disconnected'); } })).not.toThrow();

    // 1. Одночасний unlockFromUserGesture() + ctx.resume().then() запускає послідовність рівно 1 раз
    let resolveResumeA: (() => void) | null = null;
    let resolveResumeB: (() => void) | null = null;
    ctx.resume
      .mockImplementationOnce(() => new Promise<void>((r) => { resolveResumeA = () => { ctx.state = 'running'; r(); }; }))
      .mockImplementationOnce(() => new Promise<void>((r) => { resolveResumeB = () => { ctx.state = 'running'; r(); }; }));

    const sm = new SoundManager();
    await sm.init();
    const onStep = vi.fn();
    const onDone = vi.fn();
    sm.playSequence([SoundManager.pauseStep(40, onStep)], onDone);
    expect(sm.isAudioBlocked()).toBe(true);
    window.dispatchEvent(new Event('pointerdown'));

    resolveResumeB?.();
    await Promise.resolve();
    resolveResumeA?.();
    await vi.advanceTimersByTimeAsync(120);
    expect(onStep).toHaveBeenCalledTimes(1);
    expect(onDone).toHaveBeenCalledTimes(1);

    // 2. Стан iPadOS Safari 'interrupted' відновлюється у playSequence, playEffect, playVoice, playLoop та unlockFromUserGesture
    ctx.state = 'interrupted';
    expect(sm.isAudioBlocked()).toBe(true);
    ctx.resume.mockImplementation(async () => { ctx.state = 'running'; });
    const doneInterrupted = vi.fn();
    sm.playSequence([SoundManager.pauseStep(20)], doneInterrupted);
    await vi.advanceTimersByTimeAsync(60);
    expect(doneInterrupted).toHaveBeenCalledTimes(1);
    expect(ctx.state).toBe('running');

    ctx.state = 'interrupted';
    sm.unlockFromUserGesture();
    await Promise.resolve();
    expect(ctx.state).toBe('running');

    // 3. Перевірка this.muted після асинхронного loadClipBuffer (ефект, голос, послідовність, луп)
    const pendingDecodes: Array<(buf: AudioBuffer) => void> = [];
    ctx.decodeAudioData.mockImplementation(() => new Promise<AudioBuffer>((resolve) => { pendingDecodes.push(resolve); }));
    const sourcesBeforeMuted = sources.length;
    sm.playEffect('uncached_eff');
    sm.playVoice('uncached_voice');
    sm.playLoop('uncached_loop');
    const seqMutedDone = vi.fn();
    sm.playSequence([SoundManager.step('uncached_seq', 10)], seqMutedDone);
    await vi.advanceTimersByTimeAsync(0);
    sm.setMuted(true);

    while (pendingDecodes.length > 0) {
      pendingDecodes.shift()!({ duration: 0.25 } as AudioBuffer);
      await vi.advanceTimersByTimeAsync(0);
    }
    await vi.advanceTimersByTimeAsync(250);
    expect(sources.length).toBe(sourcesBeforeMuted);
    expect(seqMutedDone).not.toHaveBeenCalled(); // setMuted(true) викликав stopAll()
    sm.setMuted(false);

    // 3b. Перевірка this.muted безпосередньо в runSequenceStep після loadClipBuffer (без stopAll)
    const seqDecodeResolvers: Array<(buf: AudioBuffer) => void> = [];
    ctx.decodeAudioData.mockImplementation(() => new Promise<AudioBuffer>((resolve) => { seqDecodeResolvers.push(resolve); }));
    const seqMidMuteDone = vi.fn();
    sm.playSequence([SoundManager.step('uncached_seq_mid', 10)], seqMidMuteDone);
    await vi.advanceTimersByTimeAsync(0);
    (sm as unknown as { muted: boolean }).muted = true;
    while (seqDecodeResolvers.length > 0) {
      seqDecodeResolvers.shift()!({ duration: 0.25 } as AudioBuffer);
      await vi.advanceTimersByTimeAsync(0);
    }
    await vi.advanceTimersByTimeAsync(100);
    expect(sources.length).toBe(sourcesBeforeMuted);
    expect(seqMidMuteDone).toHaveBeenCalledTimes(1);
    (sm as unknown as { muted: boolean }).muted = false;

    // 4. Виклики .disconnect() на AudioBufferSourceNode та GainNode у onended і stop*()
    ctx.decodeAudioData.mockImplementation(async () => ({ duration: 0.25 }) as AudioBuffer);
    sm.playEffect('snd_pop');
    await vi.advanceTimersByTimeAsync(10);
    const effSrc = sources[sources.length - 1];
    const effGain = gains[gains.length - 1];
    effSrc.onended?.();
    expect(effSrc.disconnect).toHaveBeenCalledTimes(1);
    expect(effGain.disconnect).toHaveBeenCalledTimes(1);

    sm.playVoice('word_kit');
    await vi.advanceTimersByTimeAsync(10);
    const voiceSrc = sources[sources.length - 1];
    sm.stopAll();
    expect(voiceSrc.stop).toHaveBeenCalled();
    expect(voiceSrc.disconnect).toHaveBeenCalledTimes(1);

    sm.playLoop('snd_m_loop');
    await vi.advanceTimersByTimeAsync(10);
    const loopSrc = sources[sources.length - 1];
    const loopGain = gains[gains.length - 1];
    sm.stopLoop();
    expect(loopSrc.stop).toHaveBeenCalled();
    expect(loopSrc.disconnect).toHaveBeenCalledTimes(1);
    expect(loopGain.disconnect).toHaveBeenCalledTimes(1);
  });
});

describe('JuicySpring та FeedbackPorts (Рівень 2 — Engine & Ports)', () => {
  afterEach(() => {
    document.body.innerHTML = '';
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('Spring1D узгоджений між 60Hz/120Hz, а JuicySpring обробляє жести та syncRetinaCanvas', () => {
    const s60 = new Spring1D(1.0, 220, 0.48);
    const s120 = new Spring1D(1.0, 220, 0.48);
    s60.target = 1.2;
    s120.target = 1.2;
    for (let i = 0; i < 40; i++) {
      s60.step(1 / 60);
      s120.step(1 / 120);
      s120.step(1 / 120);
    }
    expect(Math.abs(s60.position - s120.position)).toBeLessThan(0.0005);
    let active = true;
    for (let i = 0; i < 400 && active; i++) active = s120.step(1 / 120);
    expect(active).toBe(false);
    expect(s120.position).toBe(1.2);

    let now = 1000;
    const rafQueue: Array<(t: number) => void> = [];
    vi.spyOn(performance, 'now').mockImplementation(() => now);
    vi.stubGlobal('requestAnimationFrame', (cb: (t: number) => void) => { rafQueue.push(cb); return rafQueue.length; });
    const flushFrames = (n: number) => {
      for (let i = 0; i < n && rafQueue.length > 0; i++) { now += 16; rafQueue.shift()!(now); }
    };

    const microClick = vi.fn();
    registerTactileMicroClick(microClick);
    const btn = document.createElement('button');
    const subtle = document.createElement('button');
    document.body.appendChild(btn);
    document.body.appendChild(subtle);
    JuicySpring.attachToAll([btn, null], true);
    JuicySpring.attachSubtle(subtle, false);
    JuicySpring.bounceJoyfully(null);

    btn.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 1 }));
    btn.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 2 }));
    expect(microClick).toHaveBeenCalledTimes(1);
    flushFrames(5);
    expect(btn.style.transform).toContain('scale(');

    btn.dispatchEvent(new PointerEvent('pointerup', { pointerId: 2 }));
    btn.dispatchEvent(new PointerEvent('pointerup', { pointerId: 1 }));
    JuicySpring.bounceJoyfully(subtle);
    flushFrames(120);
    expect(btn.style.transform).toContain('scale(1.0000, 1.0000)');

    btn.disabled = true;
    btn.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 3 }));
    expect(microClick).toHaveBeenCalledTimes(1);

    const unsub = proMotionLoop.subscribe(() => false);
    flushFrames(2);
    unsub();

    const ctxStub = { setTransform: vi.fn(), moveTo: vi.fn(), lineTo: vi.fn(), quadraticCurveTo: vi.fn() };
    const canvas = document.createElement('canvas');
    vi.spyOn(canvas, 'getBoundingClientRect').mockReturnValue({ width: 300, height: 200 } as DOMRect);
    vi.spyOn(canvas, 'getContext').mockReturnValue(ctxStub as unknown as CanvasRenderingContext2D);
    expect(syncRetinaCanvas(canvas)).toMatchObject({ width: 300, height: 200 });
    (ctxStub as unknown as { roundRect: (...a: number[]) => void }).roundRect(0, 0, 100, 50, 10);
    expect(ctxStub.quadraticCurveTo).toHaveBeenCalledTimes(4);
  });

  it('proMotionLoop не дублює requestAnimationFrame при підписці всередині tick() (регресія bug-20261215-003052)', () => {
    let now = 5000;
    let nextId = 1;
    const pending = new Map<number, (t: number) => void>();
    vi.spyOn(performance, 'now').mockImplementation(() => now);
    vi.stubGlobal('requestAnimationFrame', (cb: (t: number) => void) => {
      const id = nextId++;
      pending.set(id, cb);
      return id;
    });
    vi.stubGlobal('cancelAnimationFrame', (id: number) => {
      pending.delete(id);
    });

    const el = document.createElement('button');
    document.body.appendChild(el);
    let totalDt = 0;
    let ticks = 0;
    const unsubs: Array<() => void> = [];

    const mainUnsub = proMotionLoop.subscribe((dt) => {
      ticks += 1;
      totalDt += dt;
      if (ticks <= 15) {
        // Симулюємо реальний кейс: усередині кадру спрацьовує JuicySpring.bounceJoyfully або нова підписка
        JuicySpring.bounceJoyfully(el);
        const childUnsub = proMotionLoop.subscribe(() => false);
        unsubs.push(childUnsub);
      }
      return true;
    });

    // Проганяємо 60 кадрів по 16мс (0.96 с) — у черзі RAF завжди має бути рівно 1 кадр
    for (let i = 0; i < 60; i++) {
      expect(pending.size).toBe(1);
      const batch = Array.from(pending.entries());
      pending.clear();
      now += 16;
      for (const [, cb] of batch) {
        cb(now);
      }
    }

    expect(ticks).toBe(60);
    expect(totalDt).toBeCloseTo(60 * 0.016, 2);

    // Повна відписка має скасувати очікуючий RAF
    mainUnsub();
    for (const u of unsubs) u();
    // Дамо пружині el завершитися або очистимо pending
    for (let i = 0; i < 120 && pending.size > 0; i++) {
      const batch = Array.from(pending.entries());
      pending.clear();
      now += 16;
      for (const [, cb] of batch) {
        cb(now);
      }
    }
    expect(pending.size).toBe(0);
  });

  it('syncRetinaCanvas не перевиділяє буфер при CSS rotate/scale, tick() пропускає відписаних, а JuicySpring ігнорує pointerleave без натискання і зупиняється при !isConnected', () => {
    vi.stubGlobal('devicePixelRatio', 2);
    // 1. syncRetinaCanvas: пріоритет явних розмірів та clientWidth/clientHeight (ігнорує змінний getBoundingClientRect при rotate/scale)
    const ctxStub = { setTransform: vi.fn(), roundRect: vi.fn() };
    const canvas = document.createElement('canvas');
    document.body.appendChild(canvas);
    Object.defineProperty(canvas, 'clientWidth', { configurable: true, value: 212 });
    Object.defineProperty(canvas, 'clientHeight', { configurable: true, value: 258 });
    const rectSpy = vi.spyOn(canvas, 'getBoundingClientRect').mockReturnValue({ width: 233, height: 275 } as DOMRect);
    vi.spyOn(canvas, 'getContext').mockReturnValue(ctxStub as unknown as CanvasRenderingContext2D);

    const r1 = syncRetinaCanvas(canvas);
    expect([r1.width, r1.height, canvas.width, canvas.height]).toEqual([212, 258, 424, 516]);
    expect(rectSpy).not.toHaveBeenCalled();

    rectSpy.mockReturnValue({ width: 229, height: 271 } as DOMRect);
    const r2 = syncRetinaCanvas(canvas, 212, 258);
    expect([r2.width, r2.height, canvas.width, canvas.height]).toEqual([212, 258, 424, 516]);
    expect(rectSpy).not.toHaveBeenCalled();

    // 2. ProMotionScheduler.tick() пропускає підписника, відписаного іншим підписником у межах того самого кадру
    let now = 9000;
    let nextId = 1;
    const pending = new Map<number, (t: number) => void>();
    vi.spyOn(performance, 'now').mockImplementation(() => now);
    vi.stubGlobal('requestAnimationFrame', (cb: (t: number) => void) => { const id = nextId++; pending.set(id, cb); return id; });
    vi.stubGlobal('cancelAnimationFrame', (id: number) => { pending.delete(id); });

    const runOneFrame = () => {
      const batch = Array.from(pending.entries());
      pending.clear();
      now += 16;
      for (const [, cb] of batch) cb(now);
    };

    const subBCalled = vi.fn();
    let unsubB: (() => void) | null = null;
    const unsubA = proMotionLoop.subscribe(() => {
      unsubB?.();
      return false;
    });
    unsubB = proMotionLoop.subscribe(() => {
      subBCalled();
      return false;
    });
    runOneFrame();
    expect(subBCalled).not.toHaveBeenCalled();
    unsubA();
    expect(pending.size).toBe(0);

    // 3. JuicySpring: pointerleave при activePointer === null не запускає пружину; !el.isConnected негайно зупиняє активну пружину
    const hoverBtn = document.createElement('button');
    document.body.appendChild(hoverBtn);
    JuicySpring.attach(hoverBtn, false);
    hoverBtn.dispatchEvent(new PointerEvent('pointerleave', { pointerId: 7 }));
    expect(pending.size).toBe(0);
    expect(hoverBtn.style.transform).toBe('');

    hoverBtn.dispatchEvent(new PointerEvent('pointerdown', { pointerId: 8 }));
    expect(pending.size).toBe(1);
    hoverBtn.remove(); // isConnected -> false
    runOneFrame();
    expect(pending.size).toBe(0);

    // Від'єднаний елемент не запускає нову пружину через bounceJoyfully
    JuicySpring.bounceJoyfully(hoverBtn);
    expect(pending.size).toBe(0);
  });

  it('GameSessionRules активує розумну підказку на 2-й помилці та виконує всі 5 анімацій оживлення', () => {
    vi.useFakeTimers();
    expect(GameSessionRules.shouldActivateSmartHint(1, false)).toBe(false);
    expect(GameSessionRules.shouldActivateSmartHint(2, false)).toBe(true);
    expect(GameSessionRules.shouldActivateSmartHint(2, true)).toBe(false);

    GameSessionRules.playElementRevival(null, 'WARM_HEARTS');
    GameSessionRules.cancelElementRevival(null);
    for (const anim of ['WARM_HEARTS', 'FLOAT_BUBBLES', 'FLUTTER_FLY', 'ZOOM_SPIN', 'BOUNCE_JOY', undefined]) {
      const el = document.createElement('img');
      document.body.appendChild(el);
      GameSessionRules.playElementRevival(el, anim);
      expect(el.style.transform).toBeTruthy();
      vi.runAllTimers();
      expect(el.style.transform).toContain('scale(1.06)');
    }

    // Повторний запуск на тому самому елементі скасовує попередні таймери
    const shared = document.createElement('img');
    document.body.appendChild(shared);
    GameSessionRules.playElementRevival(shared, 'WARM_HEARTS');
    vi.advanceTimersByTime(100);
    GameSessionRules.playElementRevival(shared, 'ZOOM_SPIN');
    vi.advanceTimersByTime(150); // t=250мс: старий 220мс WARM_HEARTS НЕ повинен спрацювати
    expect(shared.style.transform).toBe('translateX(14px) rotate(8deg) scale(1.16)');
    vi.runAllTimers();
    expect(shared.style.transform).toBe('translateX(0px) rotate(0deg) scale(1.06)');

    // cancelElementRevival скасовує всі активні таймери
    GameSessionRules.playElementRevival(shared, 'FLUTTER_FLY');
    GameSessionRules.cancelElementRevival(shared);
    shared.style.transform = 'none';
    vi.runAllTimers();
    expect(shared.style.transform).toBe('none');

    // Від’єднаний від DOM елемент (!isConnected) ігнорується у відкладених колбеках
    GameSessionRules.playElementRevival(shared, 'FLOAT_BUBBLES');
    shared.remove();
    shared.style.transform = 'detached';
    vi.runAllTimers();
    expect(shared.style.transform).toBe('detached');
  });

  it('SoundManager не прелоадить category=bgm на старті та коректно прокидає BGM-хуки', async () => {
    vi.useFakeTimers();
    const detach = trackDomListeners();
    try {
      const env = installFakeAudioEnv('running');
      const sm = new SoundManager();
      const preloadSpy = vi.spyOn(sm, 'preload').mockImplementation(() => {});
      const hooks = {
        onUnlock: vi.fn(),
        onMuteChanged: vi.fn(),
        onVoiceActiveChanged: vi.fn(),
        onLifecycleHidden: vi.fn(),
        onLifecycleVisible: vi.fn(),
      };
      sm.registerBgmHooks(hooks);
      await sm.init();
      vi.advanceTimersByTime(250);

      const allQueuedIds = preloadSpy.mock.calls.flatMap((c) => c[0]);
      expect(allQueuedIds.length).toBeGreaterThan(20);
      expect(allQueuedIds.some((id) => id.startsWith('bgm_'))).toBe(false);
      expect(sm.getClipUrl('bgm_valley_day')).toContain('bgm_valley_day.m4a');
      expect(sm.getClipUrl('unknown_bgm_clip')).toBe('assets/audio/unknown_bgm_clip.m4a');
      expect(sm.getAudioContext()).toBe(env.ctx);

      sm.unlockFromUserGesture();
      expect(hooks.onUnlock).toHaveBeenCalled();
      sm.setMuted(true);
      expect(hooks.onMuteChanged).toHaveBeenCalledWith(true);
      sm.setMuted(false);
      expect(hooks.onMuteChanged).toHaveBeenCalledWith(false);
      sm.registerBgmHooks(null);
    } finally {
      detach();
      vi.useRealTimers();
    }
  });
});
