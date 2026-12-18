/**
 * Каталог попередньо згенерованих студійних аудіокліпів голосом Тосі (Achird)
 * для 30 популярних українських імен дітей (15 дівчаток + 15 хлопчиків) — Рівень 1 (data/).
 * Використовується як Пріоритет 0 перед системним TTS та складовим фолбеком.
 */

export const CHILD_NAME_STUDIO_AUDIO: Readonly<Record<string, string>> = Object.freeze({
  // 15 імен дівчаток
  МАРІЧКА: 'name_marichka',
  МАРІЯ: 'name_mariia',
  АННА: 'name_anna',
  СОНЯ: 'name_sonia',
  ОЛЕНА: 'name_olena',
  ДАРИНА: 'name_daryna',
  ПОЛІНА: 'name_polina',
  АЛІСА: 'name_alisa',
  ЗЛАТА: 'name_zlata',
  МІЛАНА: 'name_milana',
  СОЛОМІЯ: 'name_solomiia',
  ВЕРОНІКА: 'name_veronika',
  ВІКТОРІЯ: 'name_viktoriia',
  КАТЯ: 'name_katia',
  НАСТЯ: 'name_nastia',
  // 15 імен хлопчиків
  МАКСИМ: 'name_maksym',
  АРТЕМ: 'name_artem',
  МАТВІЙ: 'name_matvii',
  ІВАН: 'name_ivan',
  ОЛЕКСАНДР: 'name_oleksandr',
  ДАНИЛО: 'name_danylo',
  БОГДАН: 'name_bohdan',
  МАРК: 'name_mark',
  НАЗАР: 'name_nazar',
  ТАРАС: 'name_taras',
  ТИМУР: 'name_tymur',
  ДМИТРО: 'name_dmytro',
  ЛУКА: 'name_luka',
  РОМАН: 'name_roman',
  АНДРІЙ: 'name_andrii',
});

export function findStudioChildNameAudioId(rawName: string | null | undefined): string | null {
  if (!rawName) return null;
  const normalized = rawName.trim().toLocaleUpperCase('uk-UA');
  return Object.prototype.hasOwnProperty.call(CHILD_NAME_STUDIO_AUDIO, normalized)
    ? CHILD_NAME_STUDIO_AUDIO[normalized]
    : null;
}

export function hasStudioChildNameAudio(rawName: string | null | undefined): boolean {
  return findStudioChildNameAudioId(rawName) !== null;
}
