import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  HOME_MUSIC_STORAGE_KEY,
  HOME_MUSIC_TRACK_IDS,
  HomeMusicController,
  loadHomeMusicPreference,
  saveHomeMusicPreference,
} from '../../src/audio/HomeMusicController';
import { SoundManager } from '../../src/audio/SoundManager';
import { bindHomeMusicToggleButton, buildHomeMusicButtonHtml } from '../../src/views/HomeMusicToggleButton';

interface FakeGainNode {
  gain: {
    value: number;
    cancelScheduledValues: ReturnType<typeof vi.fn>;
    setValueAtTime: ReturnType<typeof vi.fn>;
    linearRampToValueAtTime: ReturnType<typeof vi.fn>;
  };
  connect: ReturnType<typeof vi.fn>;
  disconnect: ReturnType<typeof vi.fn>;
}

interface FakeBgmSourceNode {
  buffer: AudioBuffer | null;
  loop: boolean;
  playbackRate: { value: number };
  onended: (() => void) | null;
  connect: ReturnType<typeof vi.fn>;
  disconnect: ReturnType<typeof vi.fn>;
  start: ReturnType<typeof vi.fn>;
  stop: ReturnType<typeof vi.fn>;
}

function setupMockBgmAudioEnv(initialState: 'running' | 'suspended' = 'running', resumeSucceeds = true) {
  const sources: FakeBgmSourceNode[] = [];
  const gains: FakeGainNode[] = [];
  const ctx = {
    state: initialState as string,
    currentTime: 1.5,
    destination: {},
    createBuffer: vi.fn(() => ({ duration: 0.01 }) as AudioBuffer),
    createBufferSource: vi.fn(() => {
      const node: FakeBgmSourceNode = {
        buffer: null,
        loop: false,
        playbackRate: { value: 1 },
        onended: null,
        connect: vi.fn(),
        disconnect: vi.fn(),
        start: vi.fn(),
        stop: vi.fn(),
      };
      sources.push(node);
      return node;
    }),
    createGain: vi.fn(() => {
      const g: FakeGainNode = {
        gain: {
          value: 1,
          cancelScheduledValues: vi.fn(),
          setValueAtTime: vi.fn(),
          linearRampToValueAtTime: vi.fn(function (this: { value: number }, v: number) {
            this.value = v;
          }),
        },
        connect: vi.fn(),
        disconnect: vi.fn(),
      };
      gains.push(g);
      return g;
    }),
    decodeAudioData: vi.fn(async () => ({ duration: 40.0 }) as AudioBuffer),
    resume: vi.fn(async () => {
      if (!resumeSucceeds) throw new Error('Gesture required');
      ctx.state = 'running';
    }),
    suspend: vi.fn(async () => {
      ctx.state = 'suspended';
    }),
  };

  vi.stubGlobal('AudioContext', vi.fn(function () { return ctx; }));
  const fetchMock = vi.fn(async (url: string) => {
    if (String(url).includes('audio-manifest.json')) {
      return {
        ok: true,
        json: async () => ({
          bgm_valley_morning: { file: 'assets/audio/bgm_valley_morning.m4a', durationMs: 45766, isLoop: true, category: 'bgm' },
          bgm_valley_day: { file: 'assets/audio/bgm_valley_day.m4a', durationMs: 40054, isLoop: true, category: 'bgm' },
          bgm_valley_evening: { file: 'assets/audio/bgm_valley_evening.m4a', durationMs: 54915, isLoop: true, category: 'bgm' },
          snd_pop: { file: 'assets/audio/snd_pop.wav', durationMs: 180, isLoop: false, category: 'sfx' },
          snd_praise: { file: 'assets/audio/snd_praise.m4a', durationMs: 700, isLoop: false, category: 'voice_prompt' },
        }),
      };
    }
    if (String(url).includes('fail_404')) {
      return { ok: false, arrayBuffer: async () => new ArrayBuffer(0) };
    }
    return { ok: true, arrayBuffer: async () => new ArrayBuffer(16) };
  });
  vi.stubGlobal('fetch', fetchMock);
  return { ctx, sources, gains, fetchMock };
}

async function flushMicrotasks(turns: number = 16): Promise<void> {
  for (let i = 0; i < turns; i++) {
    await Promise.resolve();
  }
}

describe('HomeMusicController та кнопка музики (Рівні 2–3)', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    HomeMusicController.resetInstanceForTesting();
    (SoundManager as unknown as { instance: SoundManager | null }).instance = null;
  });

  afterEach(() => {
    HomeMusicController.resetInstanceForTesting();
    (SoundManager as unknown as { instance: SoundManager | null }).instance = null;
    vi.useRealTimers();
    vi.restoreAllMocks();
    document.body.innerHTML = '';
    localStorage.clear();
  });

  it('зберігає/читає paw_reading_home_music_v1 (дефолт ON) і витримує збої Private Mode', () => {
    expect(loadHomeMusicPreference()).toBe(true);
    saveHomeMusicPreference(false);
    expect(localStorage.getItem(HOME_MUSIC_STORAGE_KEY)).toBe('0');
    expect(loadHomeMusicPreference()).toBe(false);
    saveHomeMusicPreference(true);
    expect(localStorage.getItem(HOME_MUSIC_STORAGE_KEY)).toBe('1');
    expect(loadHomeMusicPreference()).toBe(true);

    vi.spyOn(localStorage, 'getItem').mockImplementation(() => { throw new Error('blocked'); });
    vi.spyOn(localStorage, 'setItem').mockImplementation(() => { throw new Error('quota'); });
    expect(loadHomeMusicPreference()).toBe(true);
    expect(() => saveHomeMusicPreference(false)).not.toThrow();
  });

  it('ліниво завантажує активний трек, кросфейдить між порами доби, не рве при refresh та затухає на виході', async () => {
    const env = setupMockBgmAudioEnv('running');
    const sm = SoundManager.getInstance();
    await sm.init();
    const bgm = HomeMusicController.getInstance(sm);
    expect(HomeMusicController.getInstance()).toBe(bgm);

    // Дефолт увімкнено, вхід у Долину стартує лише bgm_valley_day
    bgm.enterValley('day');
    await flushMicrotasks();
    expect(bgm.isInValley()).toBe(true);
    expect(bgm.getCurrentTimeOfDay()).toBe('day');
    expect(env.sources.length).toBe(1);
    expect(env.sources[0].loop).toBe(true);
    expect(env.sources[0].start).toHaveBeenCalledTimes(1);
    expect(env.fetchMock).toHaveBeenCalledWith('assets/audio/bgm_valley_day.m4a');

    // Ідемпотентний enterValley('day') (імітує router.refreshCurrent із Батьківського куточка) не перезапускає трек
    bgm.enterValley('day');
    await flushMicrotasks();
    expect(env.sources.length).toBe(1);

    // Перемикання доби day -> evening виконує плавний кросфейд і зупиняє попередній вузол
    bgm.setTimeOfDay('evening');
    await flushMicrotasks();
    expect(bgm.getCurrentTimeOfDay()).toBe('evening');
    expect(env.sources.length).toBe(2);
    expect(env.fetchMock).toHaveBeenCalledWith('assets/audio/bgm_valley_evening.m4a');
    vi.advanceTimersByTime(900);
    expect(env.sources[0].stop).toHaveBeenCalledTimes(1);

    // Повторний setTimeOfDay('evening') — no-op
    bgm.setTimeOfDay('evening');
    await flushMicrotasks();
    expect(env.sources.length).toBe(2);

    // Перемикання на morning (та швидкий повторний запит кешованого day)
    bgm.setTimeOfDay('morning');
    bgm.setTimeOfDay('day');
    await flushMicrotasks();
    expect(bgm.getCurrentTimeOfDay()).toBe('day');
    expect(env.sources.length).toBe(3);

    // Вихід у міні-гру: плавне затухання і зупинка
    bgm.leaveValley(300);
    expect(bgm.isInValley()).toBe(false);
    vi.advanceTimersByTime(360);
    expect(env.sources[2].stop).toHaveBeenCalledTimes(1);
  });

  it('виконує автоматичний ducking під час озвучки Тосі, поважає global mute, splash deferral та Safari unlock', async () => {
    const env = setupMockBgmAudioEnv('suspended', false);
    const sm = SoundManager.getInstance();
    await sm.init();
    const bgm = HomeMusicController.getInstance(sm);

    // 1. Splash deferral не запускає музику до закриття WelcomeSplashOverlay
    bgm.setDeferredUntilSplashClose(true);
    bgm.enterValley('morning');
    await flushMicrotasks();
    expect(env.sources.length).toBe(0);

    // 2. Закриваємо splash при suspended Safari AudioContext — чекає на unlock
    bgm.releaseSplashDeferral();
    await flushMicrotasks();
    expect(env.sources.length).toBe(0);

    // 3. Перший дотик користувача розблоковує AudioContext -> музика автоматично стартує
    env.ctx.resume.mockImplementation(async () => { env.ctx.state = 'running'; });
    sm.unlockFromUserGesture();
    await flushMicrotasks();
    expect(env.sources.some((s) => s.loop)).toBe(true);

    // 4. Озвучка Тосі (playSound) притишує masterGain (ducking), а після завершення повертає через 180 мс
    const masterGain = env.gains[0];
    sm.playSound('snd_praise');
    await flushMicrotasks();
    const voiceSrc = env.sources[env.sources.length - 1];
    expect(masterGain.gain.linearRampToValueAtTime).toHaveBeenCalled();
    expect(masterGain.gain.value).toBeLessThan(0.1);

    // Завершення голосу -> через 180мс повертає до базових 0.22
    voiceSrc.onended?.();
    vi.advanceTimersByTime(220);
    expect(masterGain.gain.value).toBeCloseTo(0.22, 2);

    // 5. Глобальний mute з Батьківського куточка зупиняє музику, але не ламає збережене homeMusic.isEnabled()
    const onChangeSpy = vi.fn();
    const unsub = bgm.onChange(onChangeSpy);
    sm.setMuted(true);
    expect(bgm.isGloballyMuted()).toBe(true);
    expect(bgm.isEnabled()).toBe(true);
    expect(bgm.isEffectivelyOn()).toBe(false);
    expect(bgm.toggleEnabled()).toBe(false);
    expect(bgm.isEnabled()).toBe(true);

    // Зняття глобального mute автоматично відновлює музику на Долині
    sm.setMuted(false);
    await flushMicrotasks();
    expect(bgm.isEffectivelyOn()).toBe(true);
    expect(onChangeSpy).toHaveBeenCalled();
    unsub();
  });

  it('зупиняє музику при згортанні сторінки та відновлює при поверненні, плюс коректно працює кнопка HUD', async () => {
    const env = setupMockBgmAudioEnv('running');
    const sm = SoundManager.getInstance();
    await sm.init();
    const bgm = HomeMusicController.getInstance(sm);
    bgm.enterValley('day');
    await flushMicrotasks();

    // Кнопка музики в HUD Казкової Долини
    const btnHtml = buildHomeMusicButtonHtml();
    expect(btnHtml).toContain('id="btn-valley-music"');
    expect(btnHtml).toContain('sb-music-pill');
    const host = document.createElement('div');
    host.innerHTML = btnHtml;
    document.body.appendChild(host);
    const btn = host.querySelector('#btn-valley-music') as HTMLButtonElement;
    const afterToggle = vi.fn();
    const unbind = bindHomeMusicToggleButton(btn, bgm, afterToggle);

    expect(btn.getAttribute('aria-pressed')).toBe('true');
    expect(btn.classList.contains('is-music-on')).toBe(true);

    // Клік вимикає музику і зберігає '0'
    btn.click();
    expect(bgm.isEnabled()).toBe(false);
    expect(localStorage.getItem(HOME_MUSIC_STORAGE_KEY)).toBe('0');
    expect(btn.getAttribute('aria-pressed')).toBe('false');
    expect(btn.classList.contains('is-music-off')).toBe(true);
    expect(afterToggle).toHaveBeenCalledWith(false);
    vi.advanceTimersByTime(300);

    // Повторний клік вмикає музику назад
    btn.click();
    await flushMicrotasks();
    expect(bgm.isEnabled()).toBe(true);
    expect(btn.getAttribute('aria-pressed')).toBe('true');
    expect(afterToggle).toHaveBeenCalledWith(true);

    // Згортання вкладки (hidden -> visible)
    Object.defineProperty(document, 'hidden', { configurable: true, get: () => true });
    document.dispatchEvent(new Event('visibilitychange'));
    expect(env.sources[env.sources.length - 1].stop).toHaveBeenCalled();

    Object.defineProperty(document, 'hidden', { configurable: true, get: () => false });
    document.dispatchEvent(new Event('visibilitychange'));
    await flushMicrotasks();
    expect(env.ctx.resume).toHaveBeenCalled();

    // Глобальний mute оновлює aria-label кнопки автоматично
    sm.setMuted(true);
    expect(btn.classList.contains('is-global-muted')).toBe(true);
    expect(btn.getAttribute('aria-label')).toContain('Батьківському куточку');

    unbind();
    // Покриття null-кнопки, помилки завантаження 404 і fallback без GainNode ramp-методів
    expect(bindHomeMusicToggleButton(null, bgm)).toBeTypeOf('function');
    expect(Object.keys(HOME_MUSIC_TRACK_IDS)).toEqual(['morning', 'day', 'evening']);

    // Помилка 404 при завантаженні треку безпечно не кидає виняток
    sm.setMuted(false);
    vi.spyOn(sm, 'getClipUrl').mockReturnValue('assets/audio/fail_404.m4a');
    bgm.setTimeOfDay('morning');
    await flushMicrotasks();
    expect(bgm.getCurrentTimeOfDay()).toBe('morning');

    // Fallback GainNode без методів linearRampToValueAtTime / currentTime
    const bareGain = { gain: { value: 1 }, connect: vi.fn(), disconnect: vi.fn() };
    env.ctx.createGain.mockReturnValue(bareGain as unknown as FakeGainNode);
    env.ctx.currentTime = Number.NaN;
    vi.spyOn(sm, 'getClipUrl').mockReturnValue('assets/audio/bgm_valley_evening.m4a');
    bgm.setTimeOfDay('evening');
    await flushMicrotasks();
    expect(bareGain.gain.value).toBe(1);
    bgm.dispose();
  });
});
