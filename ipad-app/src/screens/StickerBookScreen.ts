/**
 * Тематичний «Альбом друзів» v4.0 (StickerBookScreen) для iPad Pro 10.5":
 * - Великі візуальні вкладки колекцій для 4-річної дитини (`🌟 Усі`, `🐾 Тося і я`, `🦊 Звірята`, `🏠 Родина і дім`, `🌈 Природа і смаколики`)
 * - Золотий значок колекції `🏆`, коли відкрито всі слова у тематиці!
 * - Усі 60 слів з 5 раундів Букваря з інтерактивним озвучуванням і мікро-анімацією при дотику
 */

import { ChildProfileStore } from '../data/ChildProfileStore';
import { FamilyPhotoStore } from '../data/FamilyPhotoStore';
import { LevelRepository, WordTask } from '../data/LevelRepository';
import { JuicySpring } from '../engine/JuicySpring';
import { GameSessionRules } from '../ports/FeedbackPorts';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { HOME_ICON_SVG } from '../views/HudIcons';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

export class StickerBookScreen implements AppScreen {
  private readonly ctx: AppContext;
  private rootEl: HTMLDivElement | null = null;
  private gridEl: HTMLDivElement | null = null;
  private filterBarEl: HTMLElement | null = null;
  private mascot: PuppyMascotCanvas | null = null;
  private activeThemeId: string = 'all';
  private lockedShakeTimers: Map<HTMLElement, number[]> = new Map();
  private isDestroyed: boolean = false;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    root.style.background = 'linear-gradient(180deg, #F5F3FF 0%, #EDE9FE 48%, #FEF3C7 100%)';
    this.rootEl = root;

    const childStore = ChildProfileStore.getInstance();
    const allWords: WordTask[] = childStore.getEffectiveAllWordTasks();
    const unlockedCount = childStore.countUnlockedInTasks(allWords, (w) => this.ctx.progressManager.isWordUnlocked(w));

    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" class="btn-circle" aria-label="До Долини Пригод">
          ${HOME_ICON_SVG}
        </button>
        <div class="hud-pill" style="background:linear-gradient(180deg,#FFFFFF,#F3E8FF);border-color:#DDD6FE;color:#5B21B6;">
          🐾 Альбом друзів • ${unlockedCount} / ${allWords.length}
        </div>
      </div>
      <div class="hud-group">
        <div class="hud-pill stars-pill">⭐ <span>${this.ctx.progressManager.getStars()}</span></div>
      </div>
    `;
    root.appendChild(hud);

    // Тематичні вкладки колекцій із Золотими значками 🏆
    const filterBar = document.createElement('nav');
    filterBar.id = 'sticker-theme-tabs';
    filterBar.style.display = 'flex';
    filterBar.style.alignItems = 'center';
    filterBar.style.justifyContent = 'center';
    filterBar.style.flexWrap = 'wrap';
    filterBar.style.gap = '10px';
    filterBar.style.padding = '4px 24px 8px 24px';
    filterBar.style.zIndex = '20';
    root.appendChild(filterBar);
    this.filterBarEl = filterBar;

    const galleryWrap = document.createElement('main');
    galleryWrap.className = 'stickers-gallery-wrap';

    const grid = document.createElement('div');
    grid.id = 'stickers-grid';
    grid.className = 'stickers-grid';
    galleryWrap.appendChild(grid);
    root.appendChild(galleryWrap);
    this.gridEl = grid;

    this.renderThemeTabs();
    this.renderStickersGrid();

    const mascotDock = document.createElement('div');
    mascotDock.className = 'mascot-helper-dock';
    const mascotBtn = document.createElement('button');
    mascotBtn.className = 'mascot-canvas-btn';
    mascotBtn.setAttribute('aria-label', 'Привітання Тосі');
    mascotDock.appendChild(mascotBtn);
    root.appendChild(mascotDock);

    this.mascot = new PuppyMascotCanvas(108);
    this.mascot.mount(mascotBtn);

    container.appendChild(root);

    const homeBtn = hud.querySelector('#btn-home') as HTMLButtonElement;
    JuicySpring.attach(homeBtn, true);
    JuicySpring.attach(mascotBtn, true);

    homeBtn.addEventListener('click', () => this.ctx.navigate(ScreenId.VALLEY));
    mascotBtn.addEventListener('click', () => {
      JuicySpring.bounceJoyfully(mascotBtn);
      this.mascot?.celebrate(2000);
      this.ctx.soundManager.playVoice('prompt_stickers');
    });

    this.ctx.soundManager.playVoice('prompt_stickers');
    this.mascot.celebrate(2000);
  }

  private renderThemeTabs(): void {
    if (!this.filterBarEl) return;
    this.filterBarEl.innerHTML = '';

    const childStore = ChildProfileStore.getInstance();
    const allTasks = childStore.getEffectiveAllWordTasks();
    const allUnlocked = childStore.countUnlockedInTasks(allTasks, (w) => this.ctx.progressManager.isWordUnlocked(w));
    const tabs = [
      { id: 'all', label: `🌟 Усі (${allUnlocked}/${allTasks.length})`, completed: false },
      ...LevelRepository.getThemes().map((t) => {
        const themeTasks = childStore.getEffectiveWordsForTheme(t.id);
        const total = themeTasks.length;
        const done = childStore.countUnlockedInTasks(themeTasks, (w) => this.ctx.progressManager.isWordUnlocked(w));
        const completed = total > 0 && done === total;
        return {
          id: t.id,
          label: `${completed ? '🏆 ' : ''}${t.icon} ${t.title} (${done}/${total})`,
          completed,
        };
      }),
    ];

    for (const tab of tabs) {
      const btn = document.createElement('button');
      const isActive = tab.id === this.activeThemeId;
      btn.className = `mode-pill${isActive ? ' active' : ''}`;
      btn.style.height = '44px';
      btn.style.padding = '0 16px';
      btn.style.fontSize = '16px';
      if (tab.completed && !isActive) {
        btn.style.borderColor = '#F59E0B';
        btn.style.background = '#FEF3C7';
      }
      btn.textContent = tab.label;
      JuicySpring.attach(btn, true);
      btn.addEventListener('click', () => {
        if (this.activeThemeId === tab.id) return;
        this.activeThemeId = tab.id;
        this.renderThemeTabs();
        this.renderStickersGrid();
      });
      this.filterBarEl.appendChild(btn);
    }
  }

  private clearShakeTimersFor(el: HTMLElement): void {
    const ids = this.lockedShakeTimers.get(el);
    if (!ids) return;
    for (const id of ids) window.clearTimeout(id);
    this.lockedShakeTimers.delete(el);
  }

  private clearAllCardTimers(): void {
    for (const ids of this.lockedShakeTimers.values()) {
      for (const id of ids) window.clearTimeout(id);
    }
    this.lockedShakeTimers.clear();
    if (this.gridEl) {
      this.gridEl.querySelectorAll('.sticker-img').forEach((img) => {
        GameSessionRules.cancelElementRevival(img as HTMLElement);
      });
    }
  }

  private renderStickersGrid(): void {
    if (!this.gridEl) return;
    this.clearAllCardTimers();
    this.gridEl.innerHTML = '';

    const childStore = ChildProfileStore.getInstance();
    const filteredWords = childStore.getEffectiveWordsForTheme(this.activeThemeId);
    for (const item of filteredWords) {
      const unlocked = this.ctx.progressManager.isWordUnlocked(item.targetWord);
      const card = document.createElement('button');
      card.style.position = 'relative';
      card.style.display = 'flex';
      card.style.flexDirection = 'column';
      card.style.alignItems = 'center';
      card.style.justifyContent = 'space-between';
      card.style.gap = '10px';
      card.style.padding = '16px 14px';
      card.style.borderRadius = '28px';
      card.style.touchAction = 'manipulation';
      card.style.willChange = 'transform';

      if (unlocked) {
        card.style.background = 'linear-gradient(180deg, #FFFFFF 0%, #FFFBEB 100%)';
        card.style.border = '4px solid #FDE68A';
        card.style.boxShadow = '0 8px 0 rgba(217, 119, 6, 0.22), 0 14px 24px rgba(12, 74, 110, 0.10)';
      } else {
        card.style.background = 'rgba(241, 245, 249, 0.88)';
        card.style.border = '3px dashed #CBD5E1';
        card.style.boxShadow = '0 5px 0 rgba(100, 116, 139, 0.14)';
      }

      const resolvedImg = childStore.resolveImageSrc(item.imageSvg);
      const customCls = FamilyPhotoStore.isCustomPhotoUrl(resolvedImg) ? ' family-photo-round' : '';
      card.innerHTML = `
        <div style="width:100%;display:flex;justify-content:space-between;align-items:center;font-size:14px;color:${unlocked ? '#B45309' : '#94A3B8'};">
          <span>Раунд ${item.roundNumber}</span>
          <span>${unlocked ? '🌟' : '🔒'}</span>
        </div>
        <img class="sticker-img${unlocked ? '' : ' silhouette-mystery'}${customCls}" src="${resolvedImg}" width="92" height="92" alt="" style="object-fit:contain;transition:transform 0.32s cubic-bezier(0.34,1.56,0.64,1);" />
        <div class="character-badge-pill${unlocked ? ' revealed' : ''}" style="font-size:21px;padding:5px 16px;">
          ${unlocked ? item.targetWord : '? ? ?'}
        </div>
      `;

      JuicySpring.attachSubtle(card, false);

      card.addEventListener('click', () => {
        const imgEl = card.querySelector('.sticker-img') as HTMLElement | null;
        if (unlocked) {
          if (ChildProfileStore.isCustomChildTask(item)) {
            this.ctx.soundManager.speakCustomWord(item.targetWord, childStore.getSpeechMode());
          } else {
            this.ctx.soundManager.playVoice(item.wordAudioId);
          }
          JuicySpring.bounceJoyfully(card);
          this.mascot?.celebrate(1800);
          GameSessionRules.playElementRevival(imgEl, item.revivalAnim);
          const r = card.getBoundingClientRect();
          this.ctx.confetti.burstAt(r.left + r.width * 0.5, r.top + r.height * 0.45, ParticleTheme.RAINBOW_STARS, 34);
        } else {
          this.ctx.soundManager.playEffectPitched('snd_pop', 0.88, 0.45);
          this.mascot?.encourage(1500);
          if (imgEl) {
            this.clearShakeTimersFor(imgEl);
            imgEl.style.transform = 'translateX(-6px)';
            const t1 = window.setTimeout(() => {
              if (this.isDestroyed || !imgEl.isConnected) return;
              imgEl.style.transform = 'translateX(6px)';
            }, 110);
            const t2 = window.setTimeout(() => {
              this.lockedShakeTimers.delete(imgEl);
              if (this.isDestroyed || !imgEl.isConnected) return;
              imgEl.style.transform = 'translateX(0px)';
            }, 220);
            this.lockedShakeTimers.set(imgEl, [t1, t2]);
          }
        }
      });

      this.gridEl.appendChild(card);
    }
  }

  destroy(): void {
    this.isDestroyed = true;
    this.clearAllCardTimers();
    this.mascot?.destroy();
    this.mascot = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
