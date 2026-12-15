import { afterEach, describe, expect, it, vi } from 'vitest';
import { SoundManager } from '../../src/audio/SoundManager';
import { LevelRepository } from '../../src/data/LevelRepository';
import { KeyValueStorageAdapter, ProgressManager } from '../../src/data/ProgressManager';
import { ParentDashboardModal } from '../../src/screens/ParentDashboardModal';
import { AppContext, AppScreen, ScreenId, ScreenRouter } from '../../src/screens/ScreenRouter';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (k) => (map.has(k) ? map.get(k)! : null),
    setItem: (k, v) => void map.set(k, v),
  };
}

function createMockSoundManager() {
  let muted = false;
  return {
    isMuted: vi.fn(() => muted),
    setMuted: vi.fn((next: boolean) => {
      muted = Boolean(next);
    }),
    playEffect: vi.fn(),
    playEffectPitched: vi.fn(),
    cancelPendingSequences: vi.fn(),
    stopLoop: vi.fn(),
    stopAll: vi.fn(),
  } as unknown as SoundManager;
}

function solveEquationText(equation: string): number {
  const mul = equation.match(/(\d+)\s*×\s*(\d+)/);
  if (mul) return Number(mul[1]) * Number(mul[2]);
  const add = equation.match(/(\d+)\s*\+\s*(\d+)/);
  if (add) return Number(add[1]) + Number(add[2]);
  throw new Error(`Нерозпізнане рівняння шлюзу: ${equation}`);
}

describe('ParentDashboardModal (Батьківський шлюз, 2-кроковий Reset, Kids Policy)', () => {
  let modal: ParentDashboardModal | null = null;

  afterEach(() => {
    modal?.close();
    modal = null;
    document.body.innerHTML = '';
    localStorage.clear();
  });

  it('ізолює зовнішні посилання за шлюзом, підтримує кнопки + keydown і генерує новий приклад при помилці', () => {
    const sound = createMockSoundManager();
    const progress = new ProgressManager(createMemoryStorage());
    const onChanged = vi.fn();
    modal = new ParentDashboardModal(sound, progress, onChanged);

    modal.openMathGate();

    // До проходження шлюзу в DOM НЕМАЄ жодних зовнішніх посилань чи Сімейних фото
    expect(document.querySelector('#parent-links-box')).toBeNull();
    expect(document.querySelector('#family-photos-section')).toBeNull();
    expect(document.querySelectorAll('a[href]').length).toBe(0);

    // Порожнє підтвердження показує підказку та грає snd_wrong
    const submitBtn = document.querySelector('[data-key="submit"]') as HTMLButtonElement;
    submitBtn.click();
    expect(document.querySelector('#math-gate-error')?.textContent).toContain('Спершу введіть число');
    expect(sound.playEffect).toHaveBeenCalledWith('snd_wrong');

    // Введення неправильної відповіді кнопками генерує інший приклад і скидає поле
    const eqEl = document.querySelector('#math-equation-display') as HTMLSpanElement;
    const ansEl = document.querySelector('#math-answer-display') as HTMLSpanElement;
    const firstEquation = eqEl.textContent || '';
    const wrongAnswer = String(solveEquationText(firstEquation) + 1);

    for (const ch of wrongAnswer) {
      (document.querySelector(`[data-key="${ch}"]`) as HTMLButtonElement).click();
    }
    expect(ansEl.textContent).toBe(wrongAnswer);
    submitBtn.click();

    expect(eqEl.textContent).not.toBe(firstEquation);
    expect(ansEl.textContent).toBe('—');
    expect(document.querySelector('#math-gate-error')?.textContent).toContain('Неправильна відповідь');

    // Клавіатура: цифра + Backspace + правильна відповідь + Enter відкривають дашборд
    window.dispatchEvent(new KeyboardEvent('keydown', { key: '9' }));
    expect(ansEl.textContent).toBe('9');
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Backspace' }));
    expect(ansEl.textContent).toBe('—');

    const secondAnswer = String(solveEquationText(eqEl.textContent || ''));
    for (const ch of secondAnswer) {
      window.dispatchEvent(new KeyboardEvent('keydown', { key: ch }));
    }
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));

    // Після проходження шлюзу з’являються дашборд, Сімейні фото та рівно 4 захищені посилання
    expect(document.querySelector('#family-photos-section')).not.toBeNull();
    const links = Array.from(document.querySelectorAll('#parent-links-box a')).map((a) => ({
      href: a.getAttribute('href'),
      rel: a.getAttribute('rel'),
    }));
    expect(links).toEqual([
      { href: 'privacy.html', rel: 'noopener noreferrer' },
      { href: 'support.html', rel: 'noopener noreferrer' },
      { href: 'mailto:apps@orbitatomlab.com', rel: null },
      { href: 'https://orbitatomlab.com', rel: 'noopener noreferrer' },
    ]);
  });

  it('закриває шлюз по Escape, кнопці Скасувати та кліку по backdrop', () => {
    const sound = createMockSoundManager();
    const progress = new ProgressManager(createMemoryStorage());
    modal = new ParentDashboardModal(sound, progress, vi.fn());

    modal.openMathGate();
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    expect(document.querySelector('.modal-backdrop')).toBeNull();

    modal.openMathGate();
    (document.querySelector('#btn-gate-cancel') as HTMLButtonElement).click();
    expect(document.querySelector('.modal-backdrop')).toBeNull();

    modal.openMathGate();
    const backdrop = document.querySelector('.modal-backdrop') as HTMLDivElement;
    backdrop.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    expect(document.querySelector('.modal-backdrop')).toBeNull();
  });

  it('підтримує Mute/Unmute, захист останнього раунду та 2-кроковий Reset у дашборді', () => {
    const sound = createMockSoundManager();
    const progress = new ProgressManager(createMemoryStorage());
    progress.addStar();
    progress.addStar();
    progress.unlockWordSticker('КІТ');
    progress.recordAttemptResult('КІТ', true);
    progress.recordAttemptResult('СОВА', false);

    const onChanged = vi.fn();
    modal = new ParentDashboardModal(sound, progress, onChanged);
    modal.openMathGate();

    const answer = String(solveEquationText(document.querySelector('#math-equation-display')?.textContent || ''));
    for (const ch of answer) {
      window.dispatchEvent(new KeyboardEvent('keydown', { key: ch }));
    }
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));

    expect(document.body.textContent).toContain('⭐ 2');
    expect(document.body.textContent).toContain('КІТ');
    expect(document.body.textContent).toContain('СОВА');

    // Перемикач Mute / Unmute
    const muteBtn = document.querySelector('#btn-toggle-sound-mute') as HTMLButtonElement;
    expect(muteBtn.textContent).toContain('Увімкнено');
    muteBtn.click();
    expect(sound.setMuted).toHaveBeenCalledWith(true);
    expect(muteBtn.textContent).toContain('Вимкнено');
    muteBtn.click();
    expect(sound.setMuted).toHaveBeenCalledWith(false);

    // Вимкнення 4 із 5 раундів працює, 5-й показує #rounds-notice
    const roundCount = LevelRepository.getRoundCount();
    for (let i = 0; i < roundCount - 1; i++) {
      const btn = document.querySelectorAll('#rounds-toggle-list button')[i] as HTMLButtonElement;
      btn.click();
    }
    const noticeEl = document.querySelector('#rounds-notice') as HTMLDivElement;
    expect(noticeEl.style.display).toBe('none');
    const lastRoundBtn = document.querySelectorAll('#rounds-toggle-list button')[roundCount - 1] as HTMLButtonElement;
    lastRoundBtn.click();
    expect(noticeEl.style.display).toBe('block');
    expect(sound.playEffect).toHaveBeenCalledWith('snd_wrong');

    // 2-кроковий Reset: 1-й клік лише озброює підтвердження, 2-й реально скидає прогрес
    const resetBtn = document.querySelector('#btn-reset-progress') as HTMLButtonElement;
    resetBtn.click();
    expect(progress.getStars()).toBe(2);
    expect(resetBtn.textContent).toContain('Точно скинути все?');

    resetBtn.click();
    expect(progress.getStars()).toBe(0);
    expect(progress.getUnlockedWordsCount()).toBe(0);
    expect(onChanged).toHaveBeenCalled();
    expect(document.body.textContent).toContain('⭐ 0');

    (document.querySelector('#btn-dash-done') as HTMLButtonElement).click();
    expect(document.querySelector('.modal-backdrop')).toBeNull();
  });
});

describe('ScreenRouter (навігація, очищення та error boundary при збої mount)', () => {
  afterEach(() => {
    document.body.innerHTML = '';
  });

  function setupRouter() {
    const root = document.createElement('div');
    document.body.appendChild(root);
    const router = new ScreenRouter(root);
    const soundManager = createMockSoundManager();
    const progressManager = new ProgressManager(createMemoryStorage());
    const bubbleParty = { stopParty: vi.fn() };
    const ctx = {
      soundManager,
      progressManager,
      confetti: {},
      bubbleParty,
      navigate: (id) => router.navigate(id),
      openParentGate: vi.fn(),
    } as unknown as AppContext;
    router.setContext(ctx);
    return { root, router, soundManager, bubbleParty };
  }

  it('перемикає екрани, викликає destroy/stopLoop, підтримує beforeNavigateHook і refreshCurrent', () => {
    const { root, router, soundManager, bubbleParty } = setupRouter();
    const valleyDestroy = vi.fn();
    const bridgeMount = vi.fn((c: HTMLElement) => {
      c.innerHTML = '<section id="bridge-view">bridge</section>';
    });

    router.register(ScreenId.VALLEY, () => ({
      mount: (c) => {
        c.innerHTML = '<section id="valley-view">valley</section>';
      },
      destroy: valleyDestroy,
    }));
    router.register(ScreenId.BRIDGE, () => ({
      mount: bridgeMount,
      destroy: vi.fn(),
    }));

    expect(router.has(ScreenId.VALLEY)).toBe(true);
    expect(router.has(ScreenId.WORDS)).toBe(false);

    router.navigate(ScreenId.VALLEY);
    expect(router.getCurrentScreenId()).toBe(ScreenId.VALLEY);
    expect(root.querySelector('#valley-view')).not.toBeNull();

    // beforeNavigateHook може заблокувати перехід
    router.setBeforeNavigateHook(() => false);
    router.navigate(ScreenId.BRIDGE);
    expect(router.getCurrentScreenId()).toBe(ScreenId.VALLEY);

    router.setBeforeNavigateHook(() => true);
    router.navigate(ScreenId.BRIDGE);
    expect(valleyDestroy).toHaveBeenCalledTimes(1);
    expect(soundManager.cancelPendingSequences).toHaveBeenCalled();
    expect(soundManager.stopLoop).toHaveBeenCalled();
    expect(bubbleParty.stopParty).toHaveBeenCalledWith(false);
    expect(router.getCurrentScreenId()).toBe(ScreenId.BRIDGE);

    router.refreshCurrent();
    expect(bridgeMount).toHaveBeenCalledTimes(2);
  });

  it('викликає currentScreen.destroy() ДО cancelPendingSequences()/stopLoop(), блокуючи побічні дії onCancel старого екрана', () => {
    const { router, soundManager, bubbleParty } = setupRouter();
    const order: string[] = [];
    let destroyed = false;
    let staleOnCancelSideEffect = false;

    const oldScreenOnCancel = () => {
      if (!destroyed) staleOnCancelSideEffect = true;
    };

    (soundManager.cancelPendingSequences as ReturnType<typeof vi.fn>).mockImplementation(() => {
      order.push('cancelPendingSequences');
      oldScreenOnCancel();
    });
    (soundManager.stopLoop as ReturnType<typeof vi.fn>).mockImplementation(() => {
      order.push('stopLoop');
    });
    (bubbleParty.stopParty as ReturnType<typeof vi.fn>).mockImplementation(() => {
      order.push('stopParty');
    });

    router.register(ScreenId.BALLOONS, () => ({
      mount: (c) => { c.innerHTML = '<div id="old-balloons"></div>'; },
      destroy: () => {
        destroyed = true;
        order.push('destroy');
      },
    }));
    router.register(ScreenId.VALLEY, () => ({
      mount: (c) => { c.innerHTML = '<div id="new-valley"></div>'; },
      destroy: vi.fn(),
    }));

    router.navigate(ScreenId.BALLOONS);
    order.length = 0;
    staleOnCancelSideEffect = false;

    router.navigate(ScreenId.VALLEY);
    expect(order).toEqual(['destroy', 'cancelPendingSequences', 'stopLoop', 'stopParty']);
    expect(staleOnCancelSideEffect).toBe(false);
  });

  it('перехоплює збій mount() ігрового екрана та безпечно відновлює Долину Пригод', () => {
    const warnSpy = vi.spyOn(console, 'warn').mockImplementation(() => {});
    const { root, router, soundManager } = setupRouter();
    const brokenDestroy = vi.fn(() => {
      throw new Error('secondary destroy error');
    });

    router.register(ScreenId.VALLEY, () => ({
      mount: (c) => {
        c.innerHTML = '<div id="safe-valley">Долина</div>';
      },
      destroy: vi.fn(),
    }));
    router.register(ScreenId.WORDS, (): AppScreen => ({
      mount: () => {
        throw new Error('mount boom');
      },
      destroy: brokenDestroy,
    }));

    router.navigate(ScreenId.WORDS);
    expect(brokenDestroy).toHaveBeenCalledTimes(1);
    expect(soundManager.stopAll).toHaveBeenCalled();
    expect(router.getCurrentScreenId()).toBe(ScreenId.VALLEY);
    expect(root.querySelector('#safe-valley')).not.toBeNull();
    expect(warnSpy).toHaveBeenCalled();
  });

  it('рендерить картку аварійного відновлення, якщо падає сама Долина, і дозволяє перезапуск', () => {
    vi.spyOn(console, 'warn').mockImplementation(() => {});
    const { root, router } = setupRouter();
    let failValley = true;

    router.register(ScreenId.VALLEY, () => ({
      mount: (c) => {
        if (failValley) throw new Error('valley crash');
        c.innerHTML = '<div id="recovered-valley">OK</div>';
      },
      destroy: vi.fn(),
    }));

    router.navigate(ScreenId.VALLEY);
    expect(router.getCurrentScreenId()).toBeNull();
    expect(root.textContent).toContain('Тося перезапускає пригоду');

    const recoverBtn = root.querySelector('#btn-router-recover') as HTMLButtonElement;
    expect(recoverBtn).not.toBeNull();

    failValley = false;
    recoverBtn.click();
    expect(router.getCurrentScreenId()).toBe(ScreenId.VALLEY);
    expect(root.querySelector('#recovered-valley')).not.toBeNull();
  });
});
