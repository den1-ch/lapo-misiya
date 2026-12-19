/**
 * Сцена «Казкової Долини Пригод» (Рівень 3 — views/):
 * - Координати 6 станцій і живої Тосі в нормалізованих відсотках поверх 16:9 панорам (ранок/день/вечір)
 * - Легкий HTML5 inline SVG-оверлей живих акцентів (димок потяга й димаря, іскри «Пам’яті», хвильки річки, зорі/сяйво)
 * - Міні-іконки нижньої панелі швидкого переходу без зовнішніх URL чи XML-просторів імен (Kids Policy)
 * - Суворо без імпортів Рівня 4 (`ScreenRouter`) чи `ProgressManager`
 */

export type StorybookStationKey = 'bridge' | 'balloons' | 'train' | 'words' | 'memory' | 'album';
export type StorybookTodKey = 'morning' | 'day' | 'evening';

export interface StorybookStationConfig {
  key: StorybookStationKey;
  order: number;
  title: string;
  quickShort: string;
  quickFull: string;
  speech: string;
  leftPct: number;
  topPct: number;
  widthPct: number;
  heightPct: number;
  isHero?: boolean;
  iconSvg: string;
}

export interface StorybookTodTheme {
  key: StorybookTodKey;
  label: string;
  greeting: string;
  iconSvg: string;
  backdropUrl: string;
  sunDisplay: 'inline' | 'none';
  moonDisplay: 'inline' | 'none';
  starsOpacity: string;
  eveningGlowOpacity: string;
}

export const STORYBOOK_BACKDROP_URLS: Record<StorybookTodKey, string> = {
  morning: 'assets/storybook/valley_storybook_morning_v2.webp',
  day: 'assets/storybook/valley_storybook_day_v2.webp',
  evening: 'assets/storybook/valley_storybook_evening_v2.webp',
};

export const STORYBOOK_DOGGY_POS = {
  leftPct: 39.8,
  topPct: 52.0,
} as const;

export const STORYBOOK_DOGGY_CHEERS: ReadonlyArray<string> = [
  'Гав! Обери пригоду! 🐾',
  'Пограймо разом! ✨',
  'Я поруч, друже! 💛',
];

const SB_ICON_SUN =
  '<svg class="sb-inline-svg" viewBox="0 0 24 24" aria-hidden="true">' +
  '<circle cx="12" cy="12" r="5" fill="#FBBF24" stroke="#B45309" stroke-width="1.6" />' +
  '<g stroke="#D97706" stroke-width="1.8" stroke-linecap="round">' +
  '<line x1="12" y1="2.2" x2="12" y2="4.6" /><line x1="12" y1="19.4" x2="12" y2="21.8" />' +
  '<line x1="2.2" y1="12" x2="4.6" y2="12" /><line x1="19.4" y1="12" x2="21.8" y2="12" />' +
  '<line x1="5.1" y1="5.1" x2="6.8" y2="6.8" /><line x1="17.2" y1="17.2" x2="18.9" y2="18.9" />' +
  '<line x1="18.9" y1="5.1" x2="17.2" y2="6.8" /><line x1="6.8" y1="17.2" x2="5.1" y2="18.9" />' +
  '</g></svg>';

const SB_ICON_MORNING =
  '<svg class="sb-inline-svg" viewBox="0 0 24 24" aria-hidden="true">' +
  '<path d="M5 17 A7 7 0 0 1 19 17 Z" fill="#FDBA74" stroke="#C2410C" stroke-width="1.6" />' +
  '<line x1="2.5" y1="17.5" x2="21.5" y2="17.5" stroke="#EA580C" stroke-width="1.8" stroke-linecap="round" />' +
  '<g stroke="#F59E0B" stroke-width="1.7" stroke-linecap="round">' +
  '<line x1="12" y1="4.2" x2="12" y2="7.2" /><line x1="6.2" y1="7.2" x2="8.1" y2="9.1" />' +
  '<line x1="17.8" y1="7.2" x2="15.9" y2="9.1" /></g></svg>';

const SB_ICON_EVENING =
  '<svg class="sb-inline-svg" viewBox="0 0 24 24" aria-hidden="true">' +
  '<path d="M15.8 4.4 A7.4 7.4 0 1 0 20.2 16.4 A6.2 6.2 0 1 1 15.8 4.4 Z" fill="#FDE68A" stroke="#92400E" stroke-width="1.4" />' +
  '<circle cx="18.5" cy="7" r="1.4" fill="#FDE047" /><circle cx="15" cy="10.2" r="1" fill="#FEF08A" /></svg>';

export const STORYBOOK_STAR_ICON_SVG =
  '<svg class="sb-inline-svg" viewBox="0 0 24 24" aria-hidden="true">' +
  '<path d="M12 2.4 L14.9 8.3 L21.4 9.2 L16.7 13.8 L17.8 20.2 L12 17.2 L6.2 20.2 L7.3 13.8 L2.6 9.2 L9.1 8.3 Z" ' +
  'fill="#FACC15" stroke="#B45309" stroke-width="1.5" stroke-linejoin="round" /></svg>';

export const STORYBOOK_TOD_THEMES: Record<StorybookTodKey, StorybookTodTheme> = {
  morning: {
    key: 'morning',
    label: 'Ранок',
    greeting: 'Доброго ранку, друже! 🌅',
    iconSvg: SB_ICON_MORNING,
    backdropUrl: STORYBOOK_BACKDROP_URLS.morning,
    sunDisplay: 'inline',
    moonDisplay: 'none',
    starsOpacity: '0',
    eveningGlowOpacity: '0',
  },
  day: {
    key: 'day',
    label: 'День',
    greeting: 'Куди вирушимо, друже?',
    iconSvg: SB_ICON_SUN,
    backdropUrl: STORYBOOK_BACKDROP_URLS.day,
    sunDisplay: 'none',
    moonDisplay: 'none',
    starsOpacity: '0',
    eveningGlowOpacity: '0',
  },
  evening: {
    key: 'evening',
    label: 'Вечір',
    greeting: 'Затишного вечора! ✨',
    iconSvg: SB_ICON_EVENING,
    backdropUrl: STORYBOOK_BACKDROP_URLS.evening,
    sunDisplay: 'none',
    moonDisplay: 'inline',
    starsOpacity: '1',
    eveningGlowOpacity: '1',
  },
};

const SB_QUICK_ICONS: Record<StorybookStationKey, string> = {
  bridge:
    '<svg class="sb-quick-svg" viewBox="0 0 28 24" aria-hidden="true">' +
    '<path d="M2 18 Q14 8 26 18" fill="none" stroke="#B94E3A" stroke-width="3" stroke-linecap="round" />' +
    '<path d="M3 14 Q14 6 25 14" fill="none" stroke="#D97757" stroke-width="2" stroke-linecap="round" />' +
    '<line x1="7" y1="12" x2="7" y2="18" stroke="#8A3B28" stroke-width="1.8" />' +
    '<line x1="14" y1="10" x2="14" y2="15" stroke="#8A3B28" stroke-width="1.8" />' +
    '<line x1="21" y1="12" x2="21" y2="18" stroke="#8A3B28" stroke-width="1.8" />' +
    '<path d="M2 20 Q14 17 26 20" fill="none" stroke="#38BDF8" stroke-width="2.4" stroke-linecap="round" /></svg>',
  balloons:
    '<svg class="sb-quick-svg" viewBox="0 0 28 24" aria-hidden="true">' +
    '<ellipse cx="9.5" cy="9" rx="4.6" ry="5.6" fill="#F87171" stroke="#7F1D1D" stroke-width="1.3" />' +
    '<ellipse cx="18.5" cy="8" rx="4.8" ry="5.8" fill="#60A5FA" stroke="#1E3A8A" stroke-width="1.3" />' +
    '<ellipse cx="14" cy="11" rx="4.2" ry="5" fill="#FCD34D" stroke="#92400E" stroke-width="1.3" />' +
    '<path d="M9.5 14.8 Q11 19 12.5 22 M18.5 14 Q16.8 18.5 15.2 22 M14 16 L14 22" fill="none" stroke="#78350F" stroke-width="1.3" /></svg>',
  train:
    '<svg class="sb-quick-svg" viewBox="0 0 28 24" aria-hidden="true">' +
    '<rect x="4" y="10" width="13" height="8" rx="2.5" fill="#EF4444" stroke="#7F1D1D" stroke-width="1.3" />' +
    '<rect x="14" y="6" width="9" height="12" rx="2" fill="#F97316" stroke="#7C2D12" stroke-width="1.3" />' +
    '<rect x="16" y="8" width="5" height="4.5" rx="1" fill="#FEF3C7" />' +
    '<rect x="6" y="5" width="3.2" height="5" rx="1" fill="#78350F" />' +
    '<circle cx="9" cy="19.5" r="2.6" fill="#FBBF24" stroke="#78350F" stroke-width="1.3" />' +
    '<circle cx="19" cy="19.5" r="2.6" fill="#FBBF24" stroke="#78350F" stroke-width="1.3" /></svg>',
  words:
    '<svg class="sb-quick-svg" viewBox="0 0 28 24" aria-hidden="true">' +
    '<rect x="3" y="11" width="10.5" height="10.5" rx="2.2" fill="#FCA5A5" stroke="#991B1B" stroke-width="1.3" />' +
    '<rect x="14.5" y="11" width="10.5" height="10.5" rx="2.2" fill="#FDE68A" stroke="#92400E" stroke-width="1.3" />' +
    '<rect x="8.8" y="2.5" width="10.5" height="10.5" rx="2.2" fill="#93C5FD" stroke="#1E3A8A" stroke-width="1.3" />' +
    '<text x="14" y="10.2" text-anchor="middle" font-size="7.5" font-weight="900" fill="#1E3A8A">А</text>' +
    '<text x="8.2" y="18.8" text-anchor="middle" font-size="7.5" font-weight="900" fill="#991B1B">Б</text>' +
    '<text x="19.8" y="18.8" text-anchor="middle" font-size="7.5" font-weight="900" fill="#92400E">В</text></svg>',
  memory:
    '<svg class="sb-quick-svg" viewBox="0 0 28 24" aria-hidden="true">' +
    '<rect x="3.5" y="4" width="11" height="15" rx="2.6" transform="rotate(-8 9 11)" fill="#60A5FA" stroke="#1E3A8A" stroke-width="1.3" />' +
    '<circle cx="9" cy="12" r="2.4" fill="#FFFFFF" />' +
    '<rect x="13.5" y="4.5" width="11" height="15" rx="2.6" transform="rotate(8 19 12)" fill="#FFFBEB" stroke="#92400E" stroke-width="1.3" />' +
    '<circle cx="19" cy="12" r="2.6" fill="#F59E0B" /></svg>',
  album:
    '<svg class="sb-quick-svg" viewBox="0 0 28 24" aria-hidden="true">' +
    '<path d="M5 11.5 L14 4 L23 11.5 Z" fill="#EF4444" stroke="#7F1D1D" stroke-width="1.3" stroke-linejoin="round" />' +
    '<rect x="7" y="11" width="14" height="10" rx="1.6" fill="#FEF3C7" stroke="#92400E" stroke-width="1.3" />' +
    '<rect x="12" y="14.5" width="4" height="6.5" rx="1.4" fill="#D97706" />' +
    '<rect x="17" y="13.5" width="2.5" height="2.5" rx="0.5" fill="#7DD3FC" /></svg>',
};

export const STORYBOOK_STATIONS: ReadonlyArray<StorybookStationConfig> = [
  {
    key: 'bridge',
    order: 1,
    title: 'Місток складів',
    quickShort: '1. Місток',
    quickFull: '1. Місток складів',
    speech: 'Ура! Лагодимо місток!',
    leftPct: 26.2,
    topPct: 68.8,
    widthPct: 18.5,
    heightPct: 24,
    iconSvg: SB_QUICK_ICONS.bridge,
  },
  {
    key: 'balloons',
    order: 2,
    title: 'Повітряні кульки',
    quickShort: '2. Кульки',
    quickFull: '2. Повітряні кульки',
    speech: 'Ловімо кульки в небі!',
    leftPct: 29.0,
    topPct: 34.5,
    widthPct: 17.5,
    heightPct: 32,
    iconSvg: SB_QUICK_ICONS.balloons,
  },
  {
    key: 'train',
    order: 3,
    title: 'Складовий потяг',
    quickShort: '3. Потяг',
    quickFull: '3. Складовий потяг',
    speech: 'Чух-чух! Потяг чекає!',
    leftPct: 58.0,
    topPct: 30.0,
    widthPct: 19.0,
    heightPct: 26,
    iconSvg: SB_QUICK_ICONS.train,
  },
  {
    key: 'words',
    order: 4,
    title: 'Склади слово',
    quickShort: '4. Слова',
    quickFull: '4. Склади слово',
    speech: 'Складемо слово разом!',
    leftPct: 74.0,
    topPct: 44.8,
    widthPct: 17.5,
    heightPct: 26,
    iconSvg: SB_QUICK_ICONS.words,
  },
  {
    key: 'memory',
    order: 5,
    title: 'Пам’ять',
    quickShort: '5. Пам’ять',
    quickFull: '5. Пам’ять',
    speech: 'Шукаймо веселі пари!',
    leftPct: 50.0,
    topPct: 72.2,
    widthPct: 18.5,
    heightPct: 28,
    isHero: true,
    iconSvg: SB_QUICK_ICONS.memory,
  },
  {
    key: 'album',
    order: 6,
    title: 'Альбом друзів',
    quickShort: '6. Альбом',
    quickFull: '6. Альбом друзів',
    speech: 'Гляньмо наші наліпки!',
    leftPct: 76.0,
    topPct: 72.4,
    widthPct: 18.0,
    heightPct: 27,
    iconSvg: SB_QUICK_ICONS.album,
  },
];

export function buildStorybookOverlaySvg(theme: StorybookTodTheme): string {
  return `
    <svg id="sbSceneOverlaySvg" class="sb-overlay-svg" viewBox="0 0 1600 900" preserveAspectRatio="none" aria-hidden="true">
      <defs>
        <radialGradient id="sbMorningGlow" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#FEF08A" stop-opacity="0.44" />
          <stop offset="55%" stop-color="#FDBA74" stop-opacity="0.16" />
          <stop offset="100%" stop-color="#FDBA74" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="sbLampGlow" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#FEF08A" stop-opacity="0.68" />
          <stop offset="55%" stop-color="#F59E0B" stop-opacity="0.2" />
          <stop offset="100%" stop-color="#F59E0B" stop-opacity="0" />
        </radialGradient>
      </defs>

      <g id="sbSunGroup" display="${theme.sunDisplay}">
        <circle cx="758" cy="252" r="145" fill="url(#sbMorningGlow)" class="sb-pulse-soft" />
      </g>

      <g id="sbMoonGroup" display="${theme.moonDisplay}">
        <circle cx="1136" cy="126" r="78" fill="url(#sbLampGlow)" opacity="0.36" />
      </g>

      <g id="sbStarsGroup" opacity="${theme.starsOpacity}" class="sb-fade-layer">
        <path class="sb-twinkle-a" d="M126 104 l3 7 l7 3 l-7 3 l-3 7 l-3-7 l-7-3 l7-3 z" fill="#FEF9C3" />
        <path class="sb-twinkle-b" d="M408 82 l2.5 5.5 l5.5 2.5 l-5.5 2.5 l-2.5 5.5 l-2.5-5.5 l-5.5-2.5 l5.5-2.5 z" fill="#FDE68A" />
        <path class="sb-twinkle-a" d="M680 68 l2.5 5.5 l5.5 2.5 l-5.5 2.5 l-2.5 5.5 l-2.5-5.5 l-5.5-2.5 l5.5-2.5 z" fill="#FEF9C3" />
        <path class="sb-twinkle-b" d="M1270 112 l3 6.5 l6.5 3 l-6.5 3 l-3 6.5 l-3-6.5 l-6.5-3 l6.5-3 z" fill="#FEF08A" />
        <path class="sb-twinkle-a" d="M1476 58 l3 6.5 l6.5 3 l-6.5 3 l-3 6.5 l-3-6.5 l-6.5-3 l6.5-3 z" fill="#FEF9C3" />
      </g>

      <g id="sbEveningGlowGroup" opacity="${theme.eveningGlowOpacity}" class="sb-fade-layer">
        <circle cx="1220" cy="662" r="56" fill="url(#sbLampGlow)" class="sb-pulse-soft" />
        <circle cx="312" cy="585" r="28" fill="url(#sbLampGlow)" class="sb-pulse-soft" />
        <circle cx="544" cy="612" r="28" fill="url(#sbLampGlow)" class="sb-pulse-soft" />
        <circle cx="1192" cy="387" r="40" fill="url(#sbLampGlow)" class="sb-pulse-soft" />
      </g>

      <g class="sb-steam-group">
        <circle class="sb-steam-1" cx="876" cy="204" r="10" fill="#FFFFFF" opacity="0.7" />
        <circle class="sb-steam-2" cx="894" cy="188" r="13" fill="#FFFFFF" opacity="0.6" />
        <circle class="sb-steam-3" cx="920" cy="176" r="9" fill="#FFFFFF" opacity="0.5" />
        <circle class="sb-chimney-1" cx="1264" cy="534" r="8" fill="#FFFFFF" opacity="0.52" />
        <circle class="sb-chimney-2" cx="1282" cy="516" r="11" fill="#FFFFFF" opacity="0.42" />
      </g>

      <g class="sb-river-shimmer-group">
        <path class="sb-river-shimmer" d="M708 525 C640 552, 608 588, 560 618" fill="none" stroke="#E0F2FE" stroke-width="2.5" stroke-linecap="round" opacity="0.34" />
        <path class="sb-river-shimmer" d="M388 712 C356 760, 404 804, 486 858" fill="none" stroke="#E0F2FE" stroke-width="2.8" stroke-linecap="round" opacity="0.32" />
      </g>

      <g class="sb-memory-sparkles">
        <path class="sb-twinkle-a" d="M712 598 l3 7 l7 3 l-7 3 l-3 7 l-3-7 l-7-3 l7-3 z" fill="#FEF08A" />
        <path class="sb-twinkle-b" d="M884 554 l3.5 8 l8 3.5 l-8 3.5 l-3.5 8 l-3.5-8 l-8-3.5 l8-3.5 z" fill="#FFFFFF" />
        <path class="sb-twinkle-a" d="M804 522 l2.5 6 l6 2.5 l-6 2.5 l-2.5 6 l-2.5-6 l-6-2.5 l6-2.5 z" fill="#FDE047" />
      </g>
    </svg>`;
}

export function buildStorybookHotspotsHtml(): string {
  return STORYBOOK_STATIONS.map((st) => {
    const pillClass = st.isHero ? 'sb-station-pill sb-station-pill--memory' : 'sb-station-pill';
    const labelInner = st.isHero
      ? `<span class="sb-memory-gem" aria-hidden="true">✦</span><span class="sb-pill-text">${st.title}</span><span class="sb-memory-gem" aria-hidden="true">✦</span>`
      : `<span class="sb-pill-text">${st.title}</span>`;
    return (
      `<button id="sb-station-${st.key}" type="button" class="sb-station-hotspot${st.isHero ? ' is-hero' : ''}" ` +
      `data-station="${st.key}" aria-label="${st.title}" ` +
      `style="left:${st.leftPct}%;top:${st.topPct}%;width:${st.widthPct}%;height:${st.heightPct}%;">` +
      `<span class="sb-station-pin" aria-hidden="true">${st.order}</span>` +
      `<span class="${pillClass}">${labelInner}</span>` +
      `</button>`
    );
  }).join('');
}

export function buildStorybookQuickbarHtml(): string {
  return STORYBOOK_STATIONS.map((st) => {
    const heroCls = st.isHero ? ' is-hero' : '';
    return (
      `<button type="button" data-jump="${st.key}" class="quick-jump-pill sb-quick-pill${heroCls}">` +
      `<span class="sb-quick-icon" aria-hidden="true">${st.iconSvg}</span>` +
      `<span class="sb-quick-short">${st.quickShort}</span>` +
      `<span class="sb-quick-full">${st.quickFull}</span>` +
      `</button>`
    );
  }).join('');
}
