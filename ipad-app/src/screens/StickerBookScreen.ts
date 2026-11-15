/**
 * «Альбом друзів» (StickerBookScreen) для iPad Pro 10.5" (1112×834 pt Landscape + Portrait):
 * - Адаптивна галерея на всі 22 слова з 4 раундів
 * - Відкриті друзі сяють у повному кольорі, вимовляють своє слово українською та пускають зірковий салют при дотику!
 * - Ще не відкриті друзі чекають у вигляді загадкових силуетів «? ? ?»
 */

import { LevelRepository, WordTask } from '../data/LevelRepository';
import { JuicySpring } from '../engine/JuicySpring';
import { ParticleTheme } from '../views/ConfettiOverlay';
import { PuppyMascotCanvas } from '../views/PuppyMascotCanvas';
import { AppContext, AppScreen, ScreenId } from './ScreenRouter';

export class StickerBookScreen implements AppScreen {
  private readonly ctx: AppContext;
  private rootEl: HTMLDivElement | null = null;
  private mascot: PuppyMascotCanvas | null = null;

  constructor(ctx: AppContext) {
    this.ctx = ctx;
  }

  mount(container: HTMLElement): void {
    const root = document.createElement('div');
    root.className = 'screen-root';
    root.style.background = 'linear-gradient(180deg, #F5F3FF 0%, #EDE9FE 48%, #FEF3C7 100%)';
    this.rootEl = root;

    const allWords: WordTask[] = LevelRepository.getAllWordTasks();
    const unlockedCount = this.ctx.progressManager.getUnlockedWordsCount();

    // Верхній HUD
    const hud = document.createElement('header');
    hud.className = 'top-hud';
    hud.innerHTML = `
      <div class="hud-group">
        <button id="btn-home" class="btn-circle" aria-label="До Долини Пригод">
          <img src="assets/svg/ic_home.svg" width="30" height="30" alt="" />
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

    // Скролована галерея карток друзів (5 колонок у 1112×834 Landscape, 3 колонки у Portrait)
    const galleryWrap = document.createElement('main');
    galleryWrap.style.flex = '1';
    galleryWrap.style.overflowY = 'auto';
    galleryWrap.style.touchAction = 'pan-y';
    galleryWrap.style.padding = '8px 26px 128px 26px';

    const grid = document.createElement('div');
    grid.style.display = 'grid';
    grid.style.gridTemplateColumns = 'repeat(auto-fill, minmax(186px, 1fr))';
    grid.style.gap = '18px';
    grid.style.maxWidth = '1060px';
    grid.style.margin = '0 auto';

    for (const item of allWords) {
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

      card.innerHTML = `
        <div style="width:100%;display:flex;justify-content:space-between;align-items:center;font-size:14px;color:${unlocked ? '#B45309' : '#94A3B8'};">
          <span>Раунд ${item.roundNumber}</span>
          <span>${unlocked ? '🌟' : '🔒'}</span>
        </div>
        <img class="sticker-img${unlocked ? '' : ' silhouette-mystery'}" src="${item.imageSvg}" width="92" height="92" alt="" style="object-fit:contain;transition:transform 0.32s cubic-bezier(0.34,1.56,0.64,1);" />
        <div class="character-badge-pill${unlocked ? ' revealed' : ''}" style="font-size:21px;padding:5px 16px;">
          ${unlocked ? item.targetWord : '? ? ?'}
        </div>
      `;

      JuicySpring.attachSubtle(card, false);

      card.addEventListener('click', () => {
        const imgEl = card.querySelector('.sticker-img') as HTMLElement | null;
        if (unlocked) {
          this.ctx.soundManager.playVoice(item.wordAudioId);
          JuicySpring.bounceJoyfully(card);
          this.mascot?.celebrate(1800);
          if (imgEl) {
            imgEl.style.transform = 'rotate(-10deg) scale(1.16)';
            setTimeout(() => {
              imgEl.style.transform = 'rotate(8deg) scale(1.12)';
            }, 180);
            setTimeout(() => {
              imgEl.style.transform = 'rotate(0deg) scale(1)';
            }, 380);
          }
          const r = card.getBoundingClientRect();
          this.ctx.confetti.burstAt(r.left + r.width * 0.5, r.top + r.height * 0.45, ParticleTheme.RAINBOW_STARS, 34);
        } else {
          this.ctx.soundManager.playEffectPitched('snd_pop', 0.88, 0.45);
          this.mascot?.encourage(1500);
          if (imgEl) {
            imgEl.style.transform = 'translateX(-6px)';
            setTimeout(() => {
              imgEl.style.transform = 'translateX(6px)';
            }, 110);
            setTimeout(() => {
              imgEl.style.transform = 'translateX(0px)';
            }, 220);
          }
        }
      });

      grid.appendChild(card);
    }

    galleryWrap.appendChild(grid);
    root.appendChild(galleryWrap);

    // Кутовий помічник Цуценя Тося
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

  destroy(): void {
    this.mascot?.destroy();
    this.mascot = null;
    this.rootEl?.remove();
    this.rootEl = null;
  }
}
