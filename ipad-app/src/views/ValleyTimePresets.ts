/**
 * Палітри доби для SVG-мапи «Казкової Долини Пригод» (Рівень 3 — views/).
 * Винесено з ValleyHomeScreen.ts для чистої декомпозиції та дотримання Legacy Cap.
 */

export interface ValleyTodPreset {
  skyTop: string;
  skyMid: string;
  skyBot: string;
  farHillTop: string;
  farHillBot: string;
  midHillTop: string;
  midHillBot: string;
  foreHillTop: string;
  foreHillBot: string;
  riverTop: string;
  riverBot: string;
  pathTop: string;
  pathBot: string;
  sunOpacity: string;
  sunTransform: string;
  sunCore: string;
  moonOpacity: string;
  starsOpacity: string;
  cloudsOpacity: string;
  windowFill: string;
  windowGlowOpacity: string;
  grassGlowOpacity: string;
  riverWarmOpacity: string;
  tintOpacity: string;
  particleMode: 'morning' | 'butterflies' | 'fireflies';
  label: string;
}

export const VALLEY_TOD_PRESETS: Record<string, ValleyTodPreset> = {
  morning: {
    skyTop: '#FDBA74',
    skyMid: '#FDE68A',
    skyBot: '#E0F2FE',
    farHillTop: '#6EE7B7',
    farHillBot: '#34D399',
    midHillTop: '#34D399',
    midHillBot: '#10B981',
    foreHillTop: '#34D399',
    foreHillBot: '#059669',
    riverTop: '#7DD3FC',
    riverBot: '#0284C7',
    pathTop: '#FEF3C7',
    pathBot: '#FBBF24',
    sunOpacity: '1',
    sunTransform: 'translate(185, 135)',
    sunCore: '#FDE047',
    moonOpacity: '0',
    starsOpacity: '0',
    cloudsOpacity: '0.88',
    windowFill: '#FEF9C3',
    windowGlowOpacity: '0.35',
    grassGlowOpacity: '0.12',
    riverWarmOpacity: '0.55',
    tintOpacity: '0',
    particleMode: 'morning',
    label: '🌅 Ранок',
  },
  day: {
    skyTop: '#7DD3FC',
    skyMid: '#BAE6FD',
    skyBot: '#E0F2FE',
    farHillTop: '#6EE7B7',
    farHillBot: '#34D399',
    midHillTop: '#34D399',
    midHillBot: '#10B981',
    foreHillTop: '#28C794',
    foreHillBot: '#059669',
    riverTop: '#38BDF8',
    riverBot: '#0284C7',
    pathTop: '#FEF3C7',
    pathBot: '#FCD34D',
    sunOpacity: '1',
    sunTransform: 'translate(960, 108)',
    sunCore: '#FEF08A',
    moonOpacity: '0',
    starsOpacity: '0',
    cloudsOpacity: '0.94',
    windowFill: '#BAE6FD',
    windowGlowOpacity: '0',
    grassGlowOpacity: '0',
    riverWarmOpacity: '0',
    tintOpacity: '0',
    particleMode: 'butterflies',
    label: '☀️ День',
  },
  evening: {
    skyTop: '#1E3A8A',
    skyMid: '#312E81',
    skyBot: '#3B82F6',
    farHillTop: '#065F46',
    farHillBot: '#064E3B',
    midHillTop: '#047857',
    midHillBot: '#065F46',
    foreHillTop: '#059669',
    foreHillBot: '#064E3B',
    riverTop: '#1D4ED8',
    riverBot: '#1E3A8A',
    pathTop: '#FDE68A',
    pathBot: '#D97706',
    sunOpacity: '0',
    sunTransform: 'translate(960, 180)',
    sunCore: '#F59E0B',
    moonOpacity: '1',
    starsOpacity: '1',
    cloudsOpacity: '0.28',
    windowFill: '#FEF08A',
    windowGlowOpacity: '1',
    grassGlowOpacity: '0.45',
    riverWarmOpacity: '0.85',
    tintOpacity: '0.14',
    particleMode: 'fireflies',
    label: '🌙 Вечір',
  },
};
