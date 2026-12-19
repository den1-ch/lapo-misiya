/**
 * Посилений математичний Батьківський Шлюз (Adult Math Gate) та «Батьківський куточок» (ParentDashboardModal):
 * - Перевірка для дорослих (множення 6..9 × 4..9 або двозначне додавання) із компактною цифровою клавіатурою
 *   та генерацією нового прикладу при помилці
 * - Статистика прогресу дитини, керування активними раундами складності 1..5, двокрокове скидання прогресу
 * - Секція «📸 Сімейні фото (ТАТО / МАМА / БАБА / ДІДО)» із виключно локальним зберіганням на пристрої
 * - Посилання на Політику конфіденційності, Підтримку, apps@orbitatomlab.com та orbitatomlab.com (лише за шлюзом)
 */

import { SoundManager } from '../audio/SoundManager';
import { ChildProfileStore } from '../data/ChildProfileStore';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { LevelRepository } from '../data/LevelRepository';
import { MemoryPreferences } from '../data/MemoryPreferences';
import { ProgressManager } from '../data/ProgressManager';
import { JuicySpring } from '../engine/JuicySpring';
import { DEV_QA, DevQaHooks } from '../ports/buildFlags';
import { ChildProfileSection } from '../views/ChildProfileSection';
import { FamilyPhotosSection } from '../views/FamilyPhotosSection';
import { MemorySettingsSection } from '../views/MemorySettingsSection';

interface AdultMathChallenge {
  label: string;
  answer: number;
}

const PARENT_DASHBOARD_VERSION = 'v6.7';

export class ParentDashboardModal {
  private readonly soundManager: SoundManager;
  private readonly progressManager: ProgressManager;
  private readonly onProgressChanged: () => void;
  private backdropEl: HTMLDivElement | null = null;
  private resetConfirmArmed: boolean = false;
  private gateKeyHandler: ((e: KeyboardEvent) => void) | null = null;
  private qaHooks: DevQaHooks | null = null;
  private childProfileSection: ChildProfileSection | null = null;

  constructor(
    soundManager: SoundManager,
    progressManager: ProgressManager,
    onProgressChanged: () => void
  ) {
    this.soundManager = soundManager;
    this.progressManager = progressManager;
    this.onProgressChanged = onProgressChanged;
  }

  setQaHooks(hooks: DevQaHooks): void {
    this.qaHooks = hooks;
  }

  private generateAdultChallenge(prevLabel?: string): AdultMathChallenge {
    for (let attempt = 0; attempt < 8; attempt++) {
      const useMultiply = Math.random() < 0.55;
      let label: string;
      let answer: number;
      if (useMultiply) {
        const a = 6 + Math.floor(Math.random() * 4); // 6..9
        const b = 4 + Math.floor(Math.random() * 6); // 4..9
        label = `${a} × ${b} = ?`;
        answer = a * b;
      } else {
        const a = 14 + Math.floor(Math.random() * 25); // 14..38
        const b = 13 + Math.floor(Math.random() * 17); // 13..29
        label = `${a} + ${b} = ?`;
        answer = a + b;
      }
      if (!prevLabel || label !== prevLabel) {
        return { label, answer };
      }
    }
    return { label: '7 × 8 = ?', answer: 56 };
  }

  private detachGateKeyListener(): void {
    if (this.gateKeyHandler && typeof window !== 'undefined') {
      window.removeEventListener('keydown', this.gateKeyHandler);
      this.gateKeyHandler = null;
    }
  }

  openMathGate(): void {
    this.close();
    this.resetConfirmArmed = false;

    let challenge = this.generateAdultChallenge();
    let entered = '';

    const backdrop = document.createElement('div');
    backdrop.className = 'modal-backdrop';
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) this.close();
    });

    const card = document.createElement('div');
    card.className = 'modal-card';
    card.style.maxWidth = '460px';
    card.style.textAlign = 'center';
    card.innerHTML = `
      <div style="font-size:38px;line-height:1;">🔒</div>
      <h2 style="margin:8px 0 4px 0;font-size:26px;">Батьківський шлюз</h2>
      <p style="margin:0 0 14px 0;font-size:16px;font-weight:700;color:#475569;">
        Введіть відповідь, щоб відкрити налаштування для дорослих:
      </p>
      <div style="display:flex;align-items:center;justify-content:center;gap:14px;background:#F0F9FF;border-radius:22px;padding:12px 16px;border:3px solid #BAE6FD;margin-bottom:10px;">
        <span id="math-equation-display" style="font-size:36px;color:#0C4A6E;">${challenge.label}</span>
        <span id="math-answer-display" style="min-width:74px;height:52px;padding:0 12px;border-radius:14px;background:#FFFFFF;border:2px solid #38BDF8;display:inline-flex;align-items:center;justify-content:center;font-size:32px;color:#0284C7;">—</span>
      </div>
      <div id="math-gate-error" style="min-height:22px;font-size:14px;font-weight:700;color:#E11D48;margin-bottom:10px;"></div>
      <div id="math-keypad" style="display:grid;grid-template-columns:repeat(3,1fr);gap:10px;max-width:300px;margin:0 auto 14px auto;"></div>
      <button id="btn-gate-cancel" class="btn-secondary-replay" style="height:48px;font-size:18px;padding:0 24px;">Скасувати</button>
    `;

    const eqEl = card.querySelector('#math-equation-display') as HTMLSpanElement;
    const ansEl = card.querySelector('#math-answer-display') as HTMLSpanElement;
    const errEl = card.querySelector('#math-gate-error') as HTMLDivElement;
    const keypadEl = card.querySelector('#math-keypad') as HTMLDivElement;
    eqEl.textContent = challenge.label;

    const refreshInputView = (): void => {
      ansEl.textContent = entered || '—';
    };

    const submitAnswer = (): void => {
      if (!entered) {
        errEl.textContent = 'Спершу введіть число на клавіатурі.';
        this.soundManager.playEffect('snd_wrong');
        return;
      }
      if (Number(entered) === challenge.answer) {
        this.soundManager.playEffect('snd_snap');
        this.detachGateKeyListener();
        this.renderDashboardInside(backdrop);
        return;
      }
      this.soundManager.playEffect('snd_wrong');
      challenge = this.generateAdultChallenge(challenge.label);
      entered = '';
      eqEl.textContent = challenge.label;
      errEl.textContent = 'Неправильна відповідь — спробуйте новий приклад.';
      refreshInputView();
    };

    const handleKeyAction = (key: string): void => {
      if (key === 'backspace') {
        entered = entered.slice(0, -1);
        errEl.textContent = '';
        refreshInputView();
        return;
      }
      if (key === 'submit') {
        submitAnswer();
        return;
      }
      if (/^[0-9]$/.test(key) && entered.length < 3) {
        entered += key;
        errEl.textContent = '';
        this.soundManager.playEffectPitched('snd_pop', 1.15, 0.28);
        refreshInputView();
      }
    };

    const keys: Array<{ key: string; label: string; kind: 'num' | 'back' | 'ok' }> = [
      { key: '1', label: '1', kind: 'num' },
      { key: '2', label: '2', kind: 'num' },
      { key: '3', label: '3', kind: 'num' },
      { key: '4', label: '4', kind: 'num' },
      { key: '5', label: '5', kind: 'num' },
      { key: '6', label: '6', kind: 'num' },
      { key: '7', label: '7', kind: 'num' },
      { key: '8', label: '8', kind: 'num' },
      { key: '9', label: '9', kind: 'num' },
      { key: 'backspace', label: '⌫', kind: 'back' },
      { key: '0', label: '0', kind: 'num' },
      { key: 'submit', label: '✓', kind: 'ok' },
    ];

    for (const item of keys) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.setAttribute('data-key', item.key);
      Object.assign(btn.style, { height: '58px', borderRadius: '18px', fontSize: '26px', display: 'inline-flex', alignItems: 'center', justifyContent: 'center' });
      if (item.kind === 'ok') {
        Object.assign(btn.style, { background: 'linear-gradient(180deg, #4ADE80 0%, #10B981 100%)', color: '#FFFFFF', boxShadow: '0 5px 0 #047857' });
      } else if (item.kind === 'back') {
        Object.assign(btn.style, { background: '#FEE2E2', color: '#B91C1C', border: '2px solid #FCA5A5', boxShadow: '0 4px 0 rgba(185, 28, 28, 0.22)' });
      } else {
        btn.className = 'bukvar-tile consonant';
        Object.assign(btn.style, { paddingBottom: '2px', boxShadow: '0 5px 0 #1E3A8A' });
      }
      btn.textContent = item.label;
      JuicySpring.attach(btn, false);
      btn.addEventListener('click', () => handleKeyAction(item.key));
      keypadEl.appendChild(btn);
    }

    const cancelBtn = card.querySelector('#btn-gate-cancel') as HTMLButtonElement;
    JuicySpring.attach(cancelBtn, true);
    cancelBtn.addEventListener('click', () => this.close());

    if (typeof window !== 'undefined') {
      this.gateKeyHandler = (e: KeyboardEvent) => {
        if (e.key >= '0' && e.key <= '9') {
          handleKeyAction(e.key);
        } else if (e.key === 'Backspace') {
          handleKeyAction('backspace');
        } else if (e.key === 'Enter') {
          handleKeyAction('submit');
        } else if (e.key === 'Escape') {
          this.close();
        }
      };
      window.addEventListener('keydown', this.gateKeyHandler);
    }

    backdrop.appendChild(card);
    document.body.appendChild(backdrop);
    this.backdropEl = backdrop;
  }

  private renderDashboardInside(backdrop: HTMLDivElement): void {
    backdrop.innerHTML = '';
    this.resetConfirmArmed = false;

    const totalStars = this.progressManager.getStars();
    const bestStreak = this.progressManager.getBestStreak();
    const childStore = ChildProfileStore.getInstance();
    const effectiveWords = childStore.getEffectiveAllWordTasks();
    const unlockedWords = childStore.countUnlockedInTasks(effectiveWords, (w) => this.progressManager.isWordUnlocked(w));
    const totalWords = effectiveWords.length;
    const mastered = this.progressManager.getMasteredItems();
    const practice = this.progressManager.getPracticeItems();
    const cap =
      typeof window !== 'undefined'
        ? (window as unknown as { Capacitor?: { isNativePlatform?: () => boolean } }).Capacitor
        : undefined;
    const isNative = Boolean(cap && typeof cap.isNativePlatform === 'function' && cap.isNativePlatform());
    const swActive = isNative || (typeof navigator !== 'undefined' && Boolean(navigator.serviceWorker?.controller));

    const qaModeBlockHtml =
      DEV_QA && this.qaHooks
        ? `
      <div id="qa-mode-section" style="background:#FFF1F2;border:2px solid #FECDD3;border-radius:22px;padding:14px 18px;margin-bottom:16px;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
        <div>
          <div style="font-size:18px;color:#9F1239;">🐞 Режим тестування</div>
          <div style="font-size:14px;color:#881337;font-weight:700;">Дозволяє в 1 дотик позначити проблемне місце на екрані та зберегти діагностичний звіт</div>
        </div>
        <button id="btn-toggle-qa-mode" style="height:44px;padding:0 18px;border-radius:22px;font-size:16px;"></button>
      </div>`
        : '';

    const card = document.createElement('div');
    card.className = 'modal-card';
    card.style.width = 'min(760px, 94vw)';

    const renderChips = (items: string[], bg: string, border: string, color: string, emptyMsg: string): string => {
      if (items.length === 0) {
        return `<span style="font-size:16px;font-weight:700;color:#64748B;">${emptyMsg}</span>`;
      }
      return items
        .map(
          (t) =>
            `<span style="display:inline-block;padding:6px 14px;border-radius:16px;background:${bg};border:2px solid ${border};color:${color};font-size:18px;margin:4px;">${t}</span>`
        )
        .join('');
    };

    card.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:16px;">
        <div>
          <h2 style="margin:0;font-size:28px;">👨‍👩‍👧 Батьківський куточок</h2>
          <div id="sw-status-line" style="font-size:15px;font-weight:700;color:${swActive ? '#15803D' : '#0284C7'};margin-top:2px;">
            Лапо-Місія ${PARENT_DASHBOARD_VERSION} • ${swActive ? '✈️ 100% Офлайн-режим активний' : '🌐 Онлайн-режим (офлайн-кеш оновлюється)'}
          </div>
        </div>
        <button id="btn-dash-close" class="btn-circle" style="width:52px;height:52px;font-size:24px;" aria-label="Закрити">✕</button>
      </div>

      <div class="parent-stats-grid">
        <div style="background:#FFFBEB;border:3px solid #FDE68A;border-radius:22px;padding:14px 18px;">
          <div style="font-size:15px;color:#92400E;font-weight:700;">Зірочок зібрано</div>
          <div style="font-size:32px;color:#B45309;">⭐ ${totalStars}</div>
        </div>
        <div style="background:#FFF1F2;border:3px solid #FECDD3;border-radius:22px;padding:14px 18px;">
          <div style="font-size:15px;color:#9F1239;font-weight:700;">Рекорд серії</div>
          <div style="font-size:32px;color:#E11D48;">🔥 ${bestStreak}</div>
        </div>
        <div style="background:#F5F3FF;border:3px solid #DDD6FE;border-radius:22px;padding:14px 18px;">
          <div style="font-size:15px;color:#5B21B6;font-weight:700;">Відкрито друзів у Альбомі</div>
          <div id="dash-album-stat" style="font-size:32px;color:#6D28D9;">🐾 ${unlockedWords} з ${totalWords}</div>
        </div>
      </div>

      <div style="background:#F0FDF4;border:2px solid #BBF7D0;border-radius:22px;padding:14px 18px;margin-bottom:12px;">
        <div style="font-size:18px;color:#166534;margin-bottom:6px;">🌟 Читає з першої спроби</div>
        <div>${renderChips(mastered, '#DCFCE7', '#86EFAC', '#14532D', 'Ще попереду перші самостійні перемоги!')}</div>
      </div>

      <div style="background:#FFF7ED;border:2px solid #FED7AA;border-radius:22px;padding:14px 18px;margin-bottom:16px;">
        <div style="font-size:18px;color:#9A3412;margin-bottom:6px;">💪 Ще тренуємося</div>
        <div>${renderChips(practice, '#FFEDD5', '#FDBA74', '#7C2D12', 'Наразі немає складних слів — чудова робота!')}</div>
      </div>

      <div class="parent-sound-row">
        <div>
          <div style="font-size:18px;color:#0C4A6E;">🔊 Звук та озвучка</div>
          <div id="sound-mute-subtitle" style="font-size:14px;color:#0369A1;font-weight:700;">Озвучка літер, складів і слів у грі</div>
        </div>
        <button id="btn-toggle-sound-mute" type="button" style="height:44px;padding:0 18px;border-radius:22px;font-size:16px;"></button>
      </div>

      <div id="child-profile-mount"></div>
      <div id="family-photos-mount"></div>
      <div id="memory-settings-mount"></div>

      <div style="background:#F8FAFC;border:2px solid #E2E8F0;border-radius:22px;padding:16px 18px;margin-bottom:16px;">
        <div style="font-size:19px;margin-bottom:10px;">🎯 Активні раунди в іграх «Склади слово» та «Пам’ять»</div>
        <div id="rounds-toggle-list" style="display:flex;flex-direction:column;gap:10px;"></div>
        <div id="rounds-notice" style="font-size:14px;color:#E11D48;margin-top:8px;display:none;">
          Має залишатися увімкненим хоча б один раунд.
        </div>
      </div>

      ${qaModeBlockHtml}

      <div style="background:#F0F9FF;border:2px solid #BAE6FD;border-radius:22px;padding:14px 18px;margin-bottom:16px;font-size:15px;line-height:1.45;color:#0C4A6E;font-weight:700;">
        💡 <strong>Захист від випадкового виходу дитини:</strong><br/>
        На iPad увімкніть <em>Параметри ➔ Доступність ➔ Керований доступ (Guided Access)</em>, а на Android — <em>Закріплення застосунку (App Pinning)</em>. Це захистить гру від випадкового згортання та системних жестів.
      </div>

      <div id="parent-links-box" style="background:#F8FAFC;border:2px solid #E2E8F0;border-radius:22px;padding:14px 18px;margin-bottom:18px;">
        <div style="font-size:16px;color:#0C4A6E;margin-bottom:10px;">ℹ️ Інформація, конфіденційність та підтримка</div>
        <div style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
          <a href="privacy.html" target="_blank" rel="noopener noreferrer" style="display:inline-flex;align-items:center;height:38px;padding:0 14px;border-radius:16px;background:#FFFFFF;border:2px solid #BAE6FD;color:#0369A1;text-decoration:none;font-size:14px;">🔒 Політика конфіденційності</a>
          <a href="support.html" target="_blank" rel="noopener noreferrer" style="display:inline-flex;align-items:center;height:38px;padding:0 14px;border-radius:16px;background:#FFFFFF;border:2px solid #BAE6FD;color:#0369A1;text-decoration:none;font-size:14px;">🛟 Підтримка та інструкція</a>
          <a href="mailto:apps@orbitatomlab.com" style="display:inline-flex;align-items:center;height:38px;padding:0 14px;border-radius:16px;background:#FFFFFF;border:2px solid #CBD5E1;color:#334155;text-decoration:none;font-size:14px;">✉️ apps@orbitatomlab.com</a>
          <a href="https://orbitatomlab.com" target="_blank" rel="noopener noreferrer" style="display:inline-flex;align-items:center;height:38px;padding:0 14px;border-radius:16px;background:#FFFFFF;border:2px solid #CBD5E1;color:#334155;text-decoration:none;font-size:14px;">🌐 OrbitAtomLab</a>
        </div>
        <div style="font-size:13px;font-weight:700;color:#64748B;">
          Лапо-Місія ${PARENT_DASHBOARD_VERSION} • OrbitAtomLab • Без реклами та без збору даних
        </div>
      </div>

      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
        <button id="btn-reset-progress" style="
          height:52px;padding:0 22px;border-radius:26px;background:#FEE2E2;border:2px solid #FCA5A5;
          color:#B91C1C;font-size:18px;">🗑️ Скинути прогрес</button>
        <button id="btn-dash-done" class="btn-primary-next" style="height:56px;font-size:22px;padding:0 28px;">Готово ✓</button>
      </div>
    `;

    backdrop.appendChild(card);

    // Секція «⭐ Ім’я дитини в іграх» + «📸 Сімейні фото» (виключно за Батьківським шлюзом)
    const albumStatEl = card.querySelector('#dash-album-stat') as HTMLDivElement | null;
    const refreshAlbumStat = (): void => {
      if (!albumStatEl) return;
      const eff = childStore.getEffectiveAllWordTasks();
      const unl = childStore.countUnlockedInTasks(eff, (w) => this.progressManager.isWordUnlocked(w));
      albumStatEl.textContent = `🐾 ${unl} з ${eff.length}`;
    };
    this.childProfileSection?.destroy();
    const sm = this.soundManager;
    this.childProfileSection = new ChildProfileSection(childStore, {
      onChanged: () => { refreshAlbumStat(); this.onProgressChanged(); },
      onPlayEffect: (soundId: string) => sm.playEffect(soundId),
      onSpeakPreview: (word, mode, done) => sm.speakCustomWord ? sm.speakCustomWord(word, mode, done, done) : done(),
      isTtsAvailable: () => (typeof sm.isLocalUkrainianTtsAvailable === 'function' ? sm.isLocalUkrainianTtsAvailable() : false),
      onTtsAvailabilityChanged: (cb) => (typeof sm.onTtsAvailabilityChanged === 'function' ? sm.onTtsAvailabilityChanged(cb) : () => {}),
    });
    (card.querySelector('#child-profile-mount') as HTMLDivElement).appendChild(this.childProfileSection.createElement());
    const familyMount = card.querySelector('#family-photos-mount') as HTMLDivElement;
    const familySection = new FamilyPhotosSection(FamilyPhotoStore.getInstance(), {
      onChanged: () => this.onProgressChanged(),
      onPlayEffect: (soundId: string) => this.soundManager.playEffect(soundId),
    });
    familyMount.appendChild(familySection.createElement());
    const memSection = new MemorySettingsSection(MemoryPreferences.getInstance(), {
      onChanged: () => this.onProgressChanged(),
      onPlayEffect: (soundId: string) => this.soundManager.playEffect(soundId),
    });
    (card.querySelector('#memory-settings-mount') as HTMLDivElement).appendChild(memSection.createElement());

    // Перемикачі раундів 1..5
    const roundsList = card.querySelector('#rounds-toggle-list') as HTMLDivElement;
    const noticeEl = card.querySelector('#rounds-notice') as HTMLDivElement;

    const rebuildRoundButtons = (): void => {
      roundsList.innerHTML = '';
      for (const meta of LevelRepository.getRoundsMeta()) {
        const r = meta.number;
        const enabled = this.progressManager.isRoundEnabled(r);
        const rowBtn = document.createElement('button');
        rowBtn.style.display = 'flex';
        rowBtn.style.alignItems = 'center';
        rowBtn.style.justifyContent = 'space-between';
        rowBtn.style.padding = '10px 16px';
        rowBtn.style.borderRadius = '16px';
        rowBtn.style.background = enabled ? '#EFF6FF' : '#F1F5F9';
        rowBtn.style.border = `2px solid ${enabled ? '#60A5FA' : '#CBD5E1'}`;
        rowBtn.style.color = enabled ? '#1E3A8A' : '#64748B';
        rowBtn.style.fontSize = '17px';
        rowBtn.innerHTML = `
          <span>${meta.title}</span>
          <span style="padding:4px 12px;border-radius:12px;background:${enabled ? '#2563EB' : '#94A3B8'};color:#FFFFFF;font-size:15px;">
            ${enabled ? 'Увімкнено' : 'Вимкнено'}
          </span>
        `;
        rowBtn.addEventListener('click', () => {
          const ok = this.progressManager.setRoundEnabled(r, !enabled);
          if (!ok) {
            noticeEl.style.display = 'block';
            this.soundManager.playEffect('snd_wrong');
            return;
          }
          noticeEl.style.display = 'none';
          this.soundManager.playEffectPitched('snd_pop', 1.15, 0.4);
          rebuildRoundButtons();
          this.onProgressChanged();
        });
        roundsList.appendChild(rowBtn);
      }
    };
    rebuildRoundButtons();

    const closeBtn = card.querySelector('#btn-dash-close') as HTMLButtonElement;
    const doneBtn = card.querySelector('#btn-dash-done') as HTMLButtonElement;
    const resetBtn = card.querySelector('#btn-reset-progress') as HTMLButtonElement;
    const muteBtn = card.querySelector('#btn-toggle-sound-mute') as HTMLButtonElement;
    const muteSubEl = card.querySelector('#sound-mute-subtitle') as HTMLDivElement;
    const springTargets: HTMLElement[] = [closeBtn, doneBtn, resetBtn, muteBtn];

    const refreshMuteButton = (): void => {
      const muted = this.soundManager.isMuted();
      muteBtn.textContent = muted ? '🔇 Вимкнено' : '🔊 Увімкнено';
      muteBtn.style.background = muted ? '#E2E8F0' : '#0284C7';
      muteBtn.style.color = muted ? '#475569' : '#FFFFFF';
      muteSubEl.textContent = muted ? 'Звук тимчасово вимкнено (зберігається на пристрої)' : 'Озвучка літер, складів і слів увімкнена';
    };
    refreshMuteButton();
    muteBtn.addEventListener('click', () => {
      const nextMuted = !this.soundManager.isMuted();
      this.soundManager.setMuted(nextMuted);
      refreshMuteButton();
      if (!nextMuted) {
        this.soundManager.playEffectPitched('snd_pop', 1.18, 0.45);
      }
    });

    if (DEV_QA && this.qaHooks) {
      const qaHooks = this.qaHooks;
      const qaToggleBtn = card.querySelector('#btn-toggle-qa-mode') as HTMLButtonElement | null;
      if (qaToggleBtn) {
        const refreshQaToggleAppearance = (): void => {
          const qaOn = qaHooks.isQaModeEnabled();
          qaToggleBtn.textContent = qaOn ? '🐞 Увімкнено' : 'Вимкнено';
          qaToggleBtn.style.background = qaOn ? '#E11D48' : '#E2E8F0';
          qaToggleBtn.style.color = qaOn ? '#FFFFFF' : '#475569';
        };
        refreshQaToggleAppearance();
        qaToggleBtn.addEventListener('click', () => {
          const next = !qaHooks.isQaModeEnabled();
          qaHooks.setQaModeEnabled(next);
          this.soundManager.playEffectPitched('snd_pop', 1.18, 0.45);
          refreshQaToggleAppearance();
        });
        springTargets.push(qaToggleBtn);
      }
    }

    JuicySpring.attachToAll(springTargets, true);
    closeBtn.addEventListener('click', () => this.close());
    doneBtn.addEventListener('click', () => this.close());

    resetBtn.addEventListener('click', () => {
      if (!this.resetConfirmArmed) {
        this.resetConfirmArmed = true;
        resetBtn.textContent = '⚠️ Точно скинути все? Натисніть ще раз';
        resetBtn.style.background = '#EF4444';
        resetBtn.style.color = '#FFFFFF';
        return;
      }
      this.progressManager.resetAllProgress();
      this.soundManager.playEffect('snd_pop');
      this.onProgressChanged();
      this.renderDashboardInside(backdrop);
    });
  }

  close(): void {
    this.detachGateKeyListener();
    this.childProfileSection?.destroy();
    this.childProfileSection = null;
    this.backdropEl?.remove();
    this.backdropEl = null;
  }
}
