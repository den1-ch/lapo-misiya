/**
 * Математичний Батьківський Шлюз (Adult Math Gate) та «Батьківський куточок» (ParentDashboardModal)
 * спеціально адаптований під iPad Pro 10.5" (iPadOS 17):
 * - Перевірка для дорослих (`a + b = ?`, 4 перемішані 3D-плитки відповідей)
 * - Статистика: зібрані зірочки, відкриті наклейки з 22, «Читає з першої спроби 🌟» та «Ще тренуємося 💪»
 * - Керування активними раундами складності 1..4 (із захистом від вимкнення всіх раундів)
 * - Двокрокове підтвердження скидання прогресу
 * - Інструкція «Керований доступ (Guided Access)» для iPad Pro 10.5" (потрійне натискання фізичної кнопки Home)
 */

import { SoundManager } from '../audio/SoundManager';
import { LevelRepository, shuffleArray } from '../data/LevelRepository';
import { ProgressManager } from '../data/ProgressManager';
import { JuicySpring } from '../engine/JuicySpring';
import { QaBridge } from '../qa/QaBridge';

export class ParentDashboardModal {
  private readonly soundManager: SoundManager;
  private readonly progressManager: ProgressManager;
  private readonly onProgressChanged: () => void;
  private backdropEl: HTMLDivElement | null = null;
  private resetConfirmArmed: boolean = false;

  constructor(
    soundManager: SoundManager,
    progressManager: ProgressManager,
    onProgressChanged: () => void
  ) {
    this.soundManager = soundManager;
    this.progressManager = progressManager;
    this.onProgressChanged = onProgressChanged;
  }

  openMathGate(): void {
    this.close();
    this.resetConfirmArmed = false;

    const a = 4 + Math.floor(Math.random() * 6); // 4..9
    const b = 3 + Math.floor(Math.random() * 6); // 3..8
    const correct = a + b;

    const candidates = new Set<number>([correct]);
    while (candidates.size < 4) {
      const delta = (Math.floor(Math.random() * 5) + 1) * (Math.random() < 0.5 ? -1 : 1);
      const val = correct + delta;
      if (val > 2) candidates.add(val);
    }
    const choices = shuffleArray(Array.from(candidates));

    const backdrop = document.createElement('div');
    backdrop.className = 'modal-backdrop';
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) this.close();
    });

    const card = document.createElement('div');
    card.className = 'modal-card';
    card.style.maxWidth = '500px';
    card.style.textAlign = 'center';
    card.innerHTML = `
      <div style="font-size:42px;line-height:1;">🔒</div>
      <h2 style="margin:10px 0 6px 0;font-size:28px;">Батьківський шлюз</h2>
      <p style="margin:0 0 18px 0;font-size:18px;font-weight:700;color:#475569;">
        Розв’яжіть приклад, щоб відкрити налаштування:
      </p>
      <div style="font-size:44px;color:#0C4A6E;background:#F0F9FF;border-radius:24px;padding:14px;border:3px solid #BAE6FD;margin-bottom:20px;">
        ${a} + ${b} = ?
      </div>
      <div id="math-choices" style="display:grid;grid-template-columns:repeat(4,1fr);gap:14px;margin-bottom:18px;"></div>
      <button id="btn-gate-cancel" class="btn-secondary-replay" style="height:54px;font-size:20px;">Скасувати</button>
    `;

    const choicesBox = card.querySelector('#math-choices') as HTMLDivElement;
    for (const num of choices) {
      const btn = document.createElement('button');
      btn.className = 'bukvar-tile consonant';
      btn.style.height = '82px';
      btn.style.fontSize = '34px';
      btn.textContent = String(num);
      JuicySpring.attach(btn, false);
      btn.addEventListener('click', () => {
        if (num === correct) {
          this.soundManager.playEffect('snd_snap');
          this.renderDashboardInside(backdrop);
        } else {
          this.soundManager.playEffect('snd_wrong');
          this.close();
        }
      });
      choicesBox.appendChild(btn);
    }

    const cancelBtn = card.querySelector('#btn-gate-cancel') as HTMLButtonElement;
    JuicySpring.attach(cancelBtn, true);
    cancelBtn.addEventListener('click', () => this.close());

    backdrop.appendChild(card);
    document.body.appendChild(backdrop);
    this.backdropEl = backdrop;
  }

  private renderDashboardInside(backdrop: HTMLDivElement): void {
    backdrop.innerHTML = '';
    this.resetConfirmArmed = false;

    const totalStars = this.progressManager.getStars();
    const bestStreak = this.progressManager.getBestStreak();
    const unlockedWords = this.progressManager.getUnlockedWordsCount();
    const totalWords = LevelRepository.getAllWordTasks().length;
    const mastered = this.progressManager.getMasteredItems();
    const practice = this.progressManager.getPracticeItems();
    const swActive = typeof navigator !== 'undefined' && Boolean(navigator.serviceWorker?.controller);
    const isHttps = typeof window !== 'undefined' && window.location.protocol === 'https:';
    const httpsHref =
      typeof window !== 'undefined' ? `https://${window.location.host}${window.location.pathname}` : '#';
    const swErr =
      typeof window !== 'undefined'
        ? (window as unknown as { __tosiaSwError?: string }).__tosiaSwError || ''
        : '';

    const offlineSetupCard = swActive
      ? ''
      : `
      <div id="offline-setup-box" style="background:#FEFCE8;border:2px solid #FACC15;border-radius:22px;padding:14px 18px;margin-bottom:16px;font-size:15px;line-height:1.45;color:#713F12;font-weight:700;">
        <div style="font-size:17px;color:#854D0E;margin-bottom:6px;">
          ${!isHttps ? '🔓 Зараз гру відкрито по HTTP (працює поки увімкнений сервер на Mac)' : '⏳ Завершіть довіру сертифікату для 100% роботи без Mac:'}
        </div>
        ${swErr ? `<div style="font-size:13px;color:#B91C1C;margin-bottom:6px;">Деталі Safari: ${swErr}</div>` : ''}
        <div>1. Натисніть кнопку нижче, щоб завантажити профіль сертифіката ➔ увімкніть його у <em>Параметри ➔ Загальні ➔ VPN і керування пристроєм</em> та у <em>Параметри ➔ Загальні ➔ Про пристрій ➔ Параметри довіри сертифікатів</em>.</div>
        <div>2. Після цього натисніть «Перейти на HTTPS» та додайте гру «На Початковий екран».</div>
        <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:10px;">
          <a href="./tosia-ipad-rootCA.cer" style="display:inline-flex;align-items:center;height:44px;padding:0 16px;border-radius:22px;background:#FFFFFF;border:2px solid #F59E0B;color:#92400E;text-decoration:none;font-size:15px;">📥 1. Завантажити сертифікат (.cer)</a>
          <a href="${httpsHref}" style="display:inline-flex;align-items:center;height:44px;padding:0 16px;border-radius:22px;background:#0284C7;color:#FFFFFF;text-decoration:none;font-size:15px;">🔒 2. Перейти на HTTPS</a>
        </div>
      </div>
    `;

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
          <h2 style="margin:0;font-size:30px;">👨‍👩‍👧 Батьківський куточок</h2>
          <div id="sw-status-line" style="font-size:15px;font-weight:700;color:${swActive ? '#15803D' : '#0284C7'};margin-top:2px;">
            Лапо-Місія v4.1 • iPad Pro 10.5" (${swActive ? '✈️ 100% Офлайн активний — Mac можна вимикати!' : isHttps ? '🌐 Підключено по HTTPS (перевірка офлайн-кешу…)' : '🌐 Режим Wi-Fi HTTP'})
          </div>
        </div>
        <button id="btn-dash-close" class="btn-circle" style="width:52px;height:52px;font-size:24px;" aria-label="Закрити">✕</button>
      </div>
      ${offlineSetupCard}

      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:14px;margin-bottom:18px;">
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
          <div style="font-size:32px;color:#6D28D9;">🐾 ${unlockedWords} з ${totalWords}</div>
        </div>
      </div>

      <div style="background:#F0FDF4;border:2px solid #BBF7D0;border-radius:22px;padding:14px 18px;margin-bottom:12px;">
        <div style="font-size:18px;color:#166534;margin-bottom:6px;">🌟 Читає з першої спроби</div>
        <div>${renderChips(mastered, '#DCFCE7', '#86EFAC', '#14532D', 'Ще попереду перші самостійні перемоги!')}</div>
      </div>

      <div style="background:#FFF7ED;border:2px solid #FED7AA;border-radius:22px;padding:14px 18px;margin-bottom:18px;">
        <div style="font-size:18px;color:#9A3412;margin-bottom:6px;">💪 Ще тренуємося</div>
        <div>${renderChips(practice, '#FFEDD5', '#FDBA74', '#7C2D12', 'Наразі немає складних слів — чудова робота!')}</div>
      </div>

      <div style="background:#F8FAFC;border:2px solid #E2E8F0;border-radius:22px;padding:16px 18px;margin-bottom:16px;">
        <div style="font-size:19px;margin-bottom:10px;">🎯 Активні раунди в грі «Склади слово»</div>
        <div id="rounds-toggle-list" style="display:flex;flex-direction:column;gap:10px;"></div>
        <div id="rounds-notice" style="font-size:14px;color:#E11D48;margin-top:8px;display:none;">
          Має залишатися увімкненим хоча б один раунд.
        </div>
      </div>

      <div style="background:#FFF1F2;border:2px solid #FECDD3;border-radius:22px;padding:14px 18px;margin-bottom:16px;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
        <div>
          <div style="font-size:18px;color:#9F1239;">🐞 Режим тестування (кнопка репорту багів на екрані)</div>
          <div style="font-size:14px;color:#881337;font-weight:700;">Дозволяє в 1 дотик позначити проблемне місце на iPad і надіслати скріншот + логи на Mac</div>
        </div>
        <button id="btn-toggle-qa-mode" style="height:44px;padding:0 18px;border-radius:22px;font-size:16px;"></button>
      </div>

      <div style="background:#F0F9FF;border:2px solid #BAE6FD;border-radius:22px;padding:14px 18px;margin-bottom:18px;font-size:15px;line-height:1.45;color:#0C4A6E;font-weight:700;">
        💡 <strong>Порада для iPad Pro 10.5" (Захист від випадкового виходу):</strong><br/>
        Увімкніть <em>Параметри ➔ Доступність ➔ Керований доступ (Guided Access)</em>. Під час гри <strong>тричі натисніть фізичну кнопку Home</strong> — це заблокує випадкове згортання гри та системні жести чотирма пальцями!
      </div>

      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
        <button id="btn-reset-progress" style="
          height:52px;padding:0 22px;border-radius:26px;background:#FEE2E2;border:2px solid #FCA5A5;
          color:#B91C1C;font-size:18px;">🗑️ Скинути прогрес</button>
        <button id="btn-dash-done" class="btn-primary-next" style="height:56px;font-size:22px;padding:0 28px;">Готово ✓</button>
      </div>
    `;

    backdrop.appendChild(card);

    // Перемикачі раундів 1..4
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
    const qaToggleBtn = card.querySelector('#btn-toggle-qa-mode') as HTMLButtonElement;

    const refreshQaToggleAppearance = (): void => {
      const qaOn = QaBridge.getInstance().isQaModeEnabled();
      qaToggleBtn.textContent = qaOn ? '🐞 Увімкнено' : 'Вимкнено';
      qaToggleBtn.style.background = qaOn ? '#E11D48' : '#E2E8F0';
      qaToggleBtn.style.color = qaOn ? '#FFFFFF' : '#475569';
    };
    refreshQaToggleAppearance();
    qaToggleBtn.addEventListener('click', () => {
      const next = !QaBridge.getInstance().isQaModeEnabled();
      QaBridge.getInstance().setQaModeEnabled(next);
      this.soundManager.playEffectPitched('snd_pop', 1.18, 0.45);
      refreshQaToggleAppearance();
    });

    JuicySpring.attachToAll([closeBtn, doneBtn, resetBtn, qaToggleBtn], true);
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
    this.backdropEl?.remove();
    this.backdropEl = null;
  }
}
