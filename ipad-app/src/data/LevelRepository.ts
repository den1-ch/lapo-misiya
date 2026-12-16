// AUTO-GENERATED FROM shared-assets/content/curriculum.json BY tools/sync_curriculum.py — DO NOT EDIT MANUALLY
/**
 * Єдиний згенерований репозиторій навчальної програми Букваря «Лапо-Місія» (Android ↔ iPadOS).
 */

export interface ThemeInfo {
  id: string;
  icon: string;
  title: string;
}

export interface RoundMeta {
  number: number;
  pill: string;
  shortLabel: string;
  title: string;
}

export interface SyllableTask {
  consonant: string;
  vowel: string;
  resultSyllable: string;
  soundConsonantLoopId: string;
  soundVowelId: string;
  soundResultId: string;
  distractorVowel: string;
  distractorAudioId: string;
  exampleWord: string;
  exampleImageSvg: string;
  exampleWordAudioId: string;
}

export interface BalloonChoice {
  text: string;
  audioId: string;
  isCorrect: boolean;
}

export interface BalloonTask {
  targetText: string;
  targetAudioId: string;
  choices: BalloonChoice[];
}

export interface WagonOption {
  syllable: string;
  audioId: string;
  isCorrect: boolean;
}

export interface SyllableTrainTask {
  firstSyllable: string;
  firstSyllableAudioId: string;
  secondSyllable: string;
  secondSyllableAudioId: string;
  fullWord: string;
  imageSvg: string;
  wordAudioId: string;
  wagonOptions: WagonOption[];
}

export interface WordTask {
  roundNumber: number;
  targetWord: string;
  distractorLetter: string;
  imageSvg: string;
  wordAudioId: string;
  themeId?: string;
  revivalAnim?: string;
}

export interface ReadingChunk {
  startIdx: number;
  endIdx: number;
  text: string;
  audioId: string;
}

const ROUND_COUNT = 5;
const VOWEL_SET = new Set<string>(['І', 'Ї', 'А', 'Е', 'И', 'О', 'У', 'Я']);
const SONORANT_SET = new Set<string>(['Л', 'Р', 'Н', 'М', 'В', 'Й']);

const PHONEME_AUDIO_MAP: Record<string, string> = {
  І: 'snd_i',
  Ї: 'snd_yi',
  А: 'snd_a',
  Б: 'snd_b',
  В: 'snd_v',
  Д: 'snd_d',
  Е: 'snd_e',
  Ж: 'snd_zh',
  З: 'snd_z',
  И: 'snd_y',
  К: 'snd_k',
  Л: 'snd_l',
  М: 'snd_m',
  Н: 'snd_n',
  О: 'snd_o',
  П: 'snd_p',
  Р: 'snd_r',
  С: 'snd_s',
  Т: 'snd_t',
  У: 'snd_u',
  Ш: 'snd_sh',
  Я: 'snd_ya',
  Ґ: 'snd_g_hard',
  Г: 'snd_h',
  Х: 'snd_kh',
  Ч: 'snd_ch',
  Й: 'snd_j',
  Ц: 'snd_ts',
};

const SYLLABLE_AUDIO_MAP: Record<string, string> = {
  БА: 'snd_ba',
  БИ: 'snd_by',
  БІ: 'snd_bi',
  БО: 'snd_bo',
  БРА: 'snd_bra',
  ВА: 'snd_va',
  ВО: 'snd_vo',
  ВУ: 'snd_vu',
  ГА: 'snd_ha',
  ГО: 'snd_ho',
  ГУ: 'snd_hu',
  ДІ: 'snd_di',
  ДА: 'snd_da',
  ДИ: 'snd_dy',
  ДО: 'snd_do',
  ЖА: 'snd_zha',
  ЖУ: 'snd_zhu',
  ЗА: 'snd_za',
  ЗЕ: 'snd_ze',
  ЗИ: 'snd_zi',
  КІ: 'snd_ki',
  КА: 'snd_ka',
  КЕ: 'snd_ke',
  КИ: 'snd_ky',
  КО: 'snd_ko',
  ЛІ: 'snd_li',
  ЛА: 'snd_la',
  ЛЕ: 'snd_le',
  ЛИ: 'snd_ly',
  ЛО: 'snd_lo',
  ЛЯ: 'snd_lia',
  МА: 'snd_ma',
  МЕ: 'snd_me',
  МИ: 'snd_my',
  МО: 'snd_mo',
  МУ: 'snd_mu',
  НІ: 'snd_ni',
  НА: 'snd_na',
  НЕ: 'snd_ne',
  НО: 'snd_no',
  НЯ: 'snd_nia',
  ПА: 'snd_pa',
  ПЕ: 'snd_pe',
  ПО: 'snd_po',
  ПУ: 'snd_pu',
  РІ: 'snd_ri',
  РА: 'snd_ra',
  РЕ: 'snd_re',
  РИ: 'snd_ry',
  РО: 'snd_ro',
  РУ: 'snd_ru',
  СІ: 'snd_si',
  СА: 'snd_sa',
  СИ: 'snd_sy',
  СО: 'snd_so',
  СУ: 'snd_su',
  ТА: 'snd_ta',
  ТИ: 'snd_ty',
  ТО: 'snd_to',
  ХА: 'snd_kha',
  ЦЯ: 'snd_tsia',
  ЧА: 'snd_cha',
  ЧО: 'snd_cho',
  ША: 'snd_sha',
  ШИ: 'snd_shy',
  ҐА: 'snd_ga',
};

const ROUNDS_META: RoundMeta[] = [
  { number: 1, pill: '1 ⭐', shortLabel: 'Раунд 1', title: 'Раунд 1 • 3 літери (КІТ, ПЕС, НІС, СУП…)' },
  { number: 2, pill: '2 ⭐', shortLabel: 'Раунд 2', title: 'Раунд 2 • Прості 2 склади (МАМА, ЛАПА, РУКА…)' },
  { number: 3, pill: '3 ⭐', shortLabel: 'Раунд 3', title: 'Раунд 3 • Відкриті склади (ЗИМА, МОРЕ, МИЛО…)' },
  { number: 4, pill: '4 ✨', shortLabel: '4 • Закритий склад + Ї Ґ', title: 'Раунд 4 • 5 літер та Ї, Ґ, Я (БАНАН, КОТИК, ЇЖАК…)' },
  { number: 5, pill: '5 🚀', shortLabel: '5 • 3 склади', title: 'Раунд 5 • 3 відкриті склади (МАШИНА, МАЛИНА, МОЛОКО…)' },
];

const THEMES_META: ThemeInfo[] = [
  { id: 'body_tosia', icon: '🐾', title: 'Тося і я' },
  { id: 'animals', icon: '🦊', title: 'Звірята' },
  { id: 'family_home', icon: '🏠', title: 'Родина і дім' },
  { id: 'nature_food', icon: '🌈', title: 'Природа і смаколики' },
];

const RASTER_PNG_IMAGES = new Set<string>();

function svgPath(name: string): string {
  if (RASTER_PNG_IMAGES.has(name)) {
    return `assets/svg/${name}.png`;
  }
  return `assets/svg/${name}.svg`;
}

export function shuffleArray<T>(items: T[]): T[] {
  const copy = items.slice();
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    const tmp = copy[i];
    copy[i] = copy[j];
    copy[j] = tmp;
  }
  return copy;
}

export class LevelRepository {
  static getRoundCount(): number {
    return ROUND_COUNT;
  }

  static getRoundsMeta(): RoundMeta[] {
    return ROUNDS_META.slice();
  }

  static getThemes(): ThemeInfo[] {
    return THEMES_META.slice();
  }

  static isVowel(letter: string): boolean {
    return Boolean(letter) && VOWEL_SET.has(letter);
  }

  static getPhonemeSoundId(letter: string): string {
    return PHONEME_AUDIO_MAP[letter] || 'snd_pop';
  }

  static getPhonemeAudioId(letter: string): string | null {
    return PHONEME_AUDIO_MAP[letter] || null;
  }

  static getSyllableAudioId(syllable: string): string | null {
    return SYLLABLE_AUDIO_MAP[syllable] || null;
  }

  static getSyllableTasks(): SyllableTask[] {
    return [
      {
        consonant: 'М',
        vowel: 'А',
        resultSyllable: 'МА',
        soundConsonantLoopId: 'snd_m_loop',
        soundVowelId: 'snd_a',
        soundResultId: 'snd_ma',
        distractorVowel: 'О',
        distractorAudioId: 'snd_o',
        exampleWord: 'МАК',
        exampleImageSvg: svgPath('img_poppy'),
        exampleWordAudioId: 'word_mak',
      },
      {
        consonant: 'Б',
        vowel: 'А',
        resultSyllable: 'БА',
        soundConsonantLoopId: 'snd_b_loop',
        soundVowelId: 'snd_a',
        soundResultId: 'snd_ba',
        distractorVowel: 'У',
        distractorAudioId: 'snd_u',
        exampleWord: 'БАБА',
        exampleImageSvg: svgPath('img_grandma'),
        exampleWordAudioId: 'word_baba',
      },
      {
        consonant: 'К',
        vowel: 'О',
        resultSyllable: 'КО',
        soundConsonantLoopId: 'snd_k_loop',
        soundVowelId: 'snd_o',
        soundResultId: 'snd_ko',
        distractorVowel: 'А',
        distractorAudioId: 'snd_ka',
        exampleWord: 'КОЛО',
        exampleImageSvg: svgPath('img_wheel'),
        exampleWordAudioId: 'word_kolo',
      },
      {
        consonant: 'Т',
        vowel: 'А',
        resultSyllable: 'ТА',
        soundConsonantLoopId: 'snd_t_loop',
        soundVowelId: 'snd_a',
        soundResultId: 'snd_ta',
        distractorVowel: 'О',
        distractorAudioId: 'snd_to',
        exampleWord: 'ТАТО',
        exampleImageSvg: svgPath('img_dad'),
        exampleWordAudioId: 'word_tato',
      },
      {
        consonant: 'С',
        vowel: 'О',
        resultSyllable: 'СО',
        soundConsonantLoopId: 'snd_s_loop',
        soundVowelId: 'snd_o',
        soundResultId: 'snd_so',
        distractorVowel: 'У',
        distractorAudioId: 'snd_su',
        exampleWord: 'СОВА',
        exampleImageSvg: svgPath('img_owl'),
        exampleWordAudioId: 'word_sova',
      },
      {
        consonant: 'Р',
        vowel: 'И',
        resultSyllable: 'РИ',
        soundConsonantLoopId: 'snd_r_loop',
        soundVowelId: 'snd_y',
        soundResultId: 'snd_ry',
        distractorVowel: 'І',
        distractorAudioId: 'snd_ri',
        exampleWord: 'РИБА',
        exampleImageSvg: svgPath('img_fish'),
        exampleWordAudioId: 'word_ryba',
      },
      {
        consonant: 'Л',
        vowel: 'І',
        resultSyllable: 'ЛІ',
        soundConsonantLoopId: 'snd_l_loop',
        soundVowelId: 'snd_i',
        soundResultId: 'snd_li',
        distractorVowel: 'О',
        distractorAudioId: 'snd_lo',
        exampleWord: 'ЛІС',
        exampleImageSvg: svgPath('img_forest'),
        exampleWordAudioId: 'word_lis',
      },
      {
        consonant: 'Д',
        vowel: 'І',
        resultSyllable: 'ДІ',
        soundConsonantLoopId: 'snd_d_loop',
        soundVowelId: 'snd_i',
        soundResultId: 'snd_di',
        distractorVowel: 'А',
        distractorAudioId: 'snd_da',
        exampleWord: 'ДІМ',
        exampleImageSvg: svgPath('img_house'),
        exampleWordAudioId: 'word_dim',
      },
      {
        consonant: 'Л',
        vowel: 'А',
        resultSyllable: 'ЛА',
        soundConsonantLoopId: 'snd_l_loop',
        soundVowelId: 'snd_a',
        soundResultId: 'snd_la',
        distractorVowel: 'І',
        distractorAudioId: 'snd_li',
        exampleWord: 'ЛАПА',
        exampleImageSvg: svgPath('img_paw'),
        exampleWordAudioId: 'word_lapa',
      },
      {
        consonant: 'Р',
        vowel: 'У',
        resultSyllable: 'РУ',
        soundConsonantLoopId: 'snd_r_loop',
        soundVowelId: 'snd_u',
        soundResultId: 'snd_ru',
        distractorVowel: 'А',
        distractorAudioId: 'snd_ra',
        exampleWord: 'РУКА',
        exampleImageSvg: svgPath('img_hand'),
        exampleWordAudioId: 'word_ruka',
      },
      {
        consonant: 'М',
        vowel: 'И',
        resultSyllable: 'МИ',
        soundConsonantLoopId: 'snd_m_loop',
        soundVowelId: 'snd_y',
        soundResultId: 'snd_my',
        distractorVowel: 'А',
        distractorAudioId: 'snd_ma',
        exampleWord: 'МИЛО',
        exampleImageSvg: svgPath('img_soap'),
        exampleWordAudioId: 'word_mylo',
      },
      {
        consonant: 'М',
        vowel: 'О',
        resultSyllable: 'МО',
        soundConsonantLoopId: 'snd_m_loop',
        soundVowelId: 'snd_o',
        soundResultId: 'snd_mo',
        distractorVowel: 'У',
        distractorAudioId: 'snd_mu',
        exampleWord: 'МОРЕ',
        exampleImageSvg: svgPath('img_sea'),
        exampleWordAudioId: 'word_more',
      },
      {
        consonant: 'С',
        vowel: 'У',
        resultSyllable: 'СУ',
        soundConsonantLoopId: 'snd_s_loop',
        soundVowelId: 'snd_u',
        soundResultId: 'snd_su',
        distractorVowel: 'О',
        distractorAudioId: 'snd_so',
        exampleWord: 'СУП',
        exampleImageSvg: svgPath('img_soup'),
        exampleWordAudioId: 'word_sup',
      },
      {
        consonant: 'К',
        vowel: 'И',
        resultSyllable: 'КИ',
        soundConsonantLoopId: 'snd_k_loop',
        soundVowelId: 'snd_y',
        soundResultId: 'snd_ky',
        distractorVowel: 'О',
        distractorAudioId: 'snd_ko',
        exampleWord: 'КИЦЯ',
        exampleImageSvg: svgPath('img_kitty'),
        exampleWordAudioId: 'word_kytsia',
      },
      {
        consonant: 'Д',
        vowel: 'И',
        resultSyllable: 'ДИ',
        soundConsonantLoopId: 'snd_d_loop',
        soundVowelId: 'snd_y',
        soundResultId: 'snd_dy',
        distractorVowel: 'О',
        distractorAudioId: 'snd_do',
        exampleWord: 'ДИНЯ',
        exampleImageSvg: svgPath('img_melon'),
        exampleWordAudioId: 'word_dynia',
      },
      {
        consonant: 'Л',
        vowel: 'Я',
        resultSyllable: 'ЛЯ',
        soundConsonantLoopId: 'snd_l_loop',
        soundVowelId: 'snd_ya',
        soundResultId: 'snd_lia',
        distractorVowel: 'А',
        distractorAudioId: 'snd_la',
        exampleWord: 'ЛЯЛЯ',
        exampleImageSvg: svgPath('img_doll'),
        exampleWordAudioId: 'word_lialia',
      },
    ];
  }

  static getBalloonTasks(): BalloonTask[] {
    const raw: Array<[string, string, string, string, string, string]> = [
      ['МА', 'snd_ma', 'КО', 'snd_ko', 'СУ', 'snd_su'],
      ['БА', 'snd_ba', 'ТО', 'snd_to', 'ЛІ', 'snd_li'],
      ['КО', 'snd_ko', 'МА', 'snd_ma', 'РІ', 'snd_ri'],
      ['ША', 'snd_sha', 'ВА', 'snd_va', 'ДО', 'snd_do'],
      ['РИ', 'snd_ry', 'СО', 'snd_so', 'БА', 'snd_ba'],
      ['ЖА', 'snd_zha', 'ЛО', 'snd_lo', 'ТА', 'snd_ta'],
      ['КІТ', 'word_kit', 'МАК', 'word_mak', 'ЖУК', 'word_zhuk'],
      ['ПЕС', 'word_pes', 'ДІМ', 'word_dim', 'СИР', 'word_syr'],
      ['ЛЕВ', 'word_lev', 'ЛИС', 'word_lys', 'КИТ', 'word_kyt'],
      ['РАК', 'word_rak', 'СІК', 'word_sik', 'ОСА', 'word_osa'],
      ['МАМА', 'word_mama', 'ТАТО', 'word_tato', 'КАША', 'word_kasha'],
      ['СОВА', 'word_sova', 'РИБА', 'word_ryba', 'ЖАБА', 'word_zhaba'],
      ['ЛА', 'snd_la', 'МО', 'snd_mo', 'РУ', 'snd_ru'],
      ['МИ', 'snd_my', 'ЗИ', 'snd_zi', 'ПА', 'snd_pa'],
      ['НЕ', 'snd_ne', 'БО', 'snd_bo', 'ГА', 'snd_ha'],
      ['МУ', 'snd_mu', 'ХА', 'snd_kha', 'ЗА', 'snd_za'],
      ['НІС', 'word_nis', 'РОТ', 'word_rot', 'ОКО', 'word_oko'],
      ['СУП', 'word_sup', 'ЧАЙ', 'word_chai', 'ЛІД', 'word_lid'],
      ['ЛАПА', 'word_lapa', 'РУКА', 'word_ruka', 'НОГА', 'word_noha'],
      ['ЛЯЛЯ', 'word_lialia', 'КИЦЯ', 'word_kytsia', 'МИША', 'word_mysha'],
      ['ЗИМА', 'word_zyma', 'ЛІТО', 'word_lito', 'НЕБО', 'word_nebo'],
      ['МОРЕ', 'word_more', 'ГОРА', 'word_hora', 'МИЛО', 'word_mylo'],
      ['БАНАН', 'word_banan', 'ЛИМОН', 'word_lymon', 'КАВУН', 'word_kavun'],
      ['КОТИК', 'word_kotyk', 'ПЕСИК', 'word_pesyk', 'РАНОК', 'word_ranok'],
      ['МАШИНА', 'word_mashyna', 'РАКЕТА', 'word_raketa', 'КОРОВА', 'word_korova'],
      ['МАЛИНА', 'word_malyna', 'МОЛОКО', 'word_moloko', 'ДИНЯ', 'word_dynia'],
    ];

    return raw.map(([tText, tAud, w1Text, w1Aud, w2Text, w2Aud]) => ({
      targetText: tText,
      targetAudioId: tAud,
      choices: [
        { text: tText, audioId: tAud, isCorrect: true },
        { text: w1Text, audioId: w1Aud, isCorrect: false },
        { text: w2Text, audioId: w2Aud, isCorrect: false },
      ],
    }));
  }

  static getTrainTasks(): SyllableTrainTask[] {
    const raw: Array<[string, string, string, string, string, string, string, string, string, string, string]> = [
      ['РИ', 'snd_ry', 'БА', 'snd_ba', 'КО', 'snd_ko', 'ША', 'snd_sha', 'РИБА', 'img_fish', 'word_ryba'],
      ['СО', 'snd_so', 'ВА', 'snd_va', 'МА', 'snd_ma', 'ЛО', 'snd_lo', 'СОВА', 'img_owl', 'word_sova'],
      ['ЖА', 'snd_zha', 'БА', 'snd_ba', 'ТО', 'snd_to', 'СУ', 'snd_su', 'ЖАБА', 'img_frog', 'word_zhaba'],
      ['КА', 'snd_ka', 'ША', 'snd_sha', 'ВА', 'snd_va', 'ДО', 'snd_do', 'КАША', 'img_porridge', 'word_kasha'],
      ['МА', 'snd_ma', 'МА', 'snd_ma', 'КО', 'snd_ko', 'РИ', 'snd_ry', 'МАМА', 'img_mom', 'word_mama'],
      ['ТА', 'snd_ta', 'ТО', 'snd_to', 'БА', 'snd_ba', 'ЛІ', 'snd_li', 'ТАТО', 'img_dad', 'word_tato'],
      ['ВО', 'snd_vo', 'ДА', 'snd_da', 'ША', 'snd_sha', 'СУ', 'snd_su', 'ВОДА', 'img_water', 'word_voda'],
      ['КО', 'snd_ko', 'ЛО', 'snd_lo', 'БА', 'snd_ba', 'МА', 'snd_ma', 'КОЛО', 'img_wheel', 'word_kolo'],
      ['БА', 'snd_ba', 'БА', 'snd_ba', 'ТО', 'snd_to', 'ВА', 'snd_va', 'БАБА', 'img_grandma', 'word_baba'],
      ['ДІ', 'snd_di', 'ДО', 'snd_do', 'МА', 'snd_ma', 'ША', 'snd_sha', 'ДІДО', 'img_grandpa', 'word_dido'],
      ['ҐА', 'snd_ga', 'ВА', 'snd_va', 'КО', 'snd_ko', 'ЛО', 'snd_lo', 'ҐАВА', 'img_crow', 'word_gava'],
      ['ЛА', 'snd_la', 'ПА', 'snd_pa', 'КО', 'snd_ko', 'СУ', 'snd_su', 'ЛАПА', 'img_paw', 'word_lapa'],
      ['РУ', 'snd_ru', 'КА', 'snd_ka', 'БА', 'snd_ba', 'ТО', 'snd_to', 'РУКА', 'img_hand', 'word_ruka'],
      ['НО', 'snd_no', 'ГА', 'snd_ha', 'МА', 'snd_ma', 'ЛО', 'snd_lo', 'НОГА', 'img_leg', 'word_noha'],
      ['КО', 'snd_ko', 'ЗА', 'snd_za', 'ША', 'snd_sha', 'ЛІ', 'snd_li', 'КОЗА', 'img_goat', 'word_koza'],
      ['МИ', 'snd_my', 'ША', 'snd_sha', 'ДА', 'snd_da', 'РИ', 'snd_ry', 'МИША', 'img_mouse', 'word_mysha'],
      ['КИ', 'snd_ky', 'ЦЯ', 'snd_tsia', 'ВА', 'snd_va', 'ДО', 'snd_do', 'КИЦЯ', 'img_kitty', 'word_kytsia'],
      ['ЛЯ', 'snd_lia', 'ЛЯ', 'snd_lia', 'КО', 'snd_ko', 'БА', 'snd_ba', 'ЛЯЛЯ', 'img_doll', 'word_lialia'],
      ['ЗИ', 'snd_zi', 'МА', 'snd_ma', 'ТО', 'snd_to', 'СУ', 'snd_su', 'ЗИМА', 'img_winter', 'word_zyma'],
      ['ЛІ', 'snd_li', 'ТО', 'snd_to', 'БА', 'snd_ba', 'ША', 'snd_sha', 'ЛІТО', 'img_summer', 'word_lito'],
      ['НЕ', 'snd_ne', 'БО', 'snd_bo', 'КА', 'snd_ka', 'РИ', 'snd_ry', 'НЕБО', 'img_sky', 'word_nebo'],
      ['МО', 'snd_mo', 'РЕ', 'snd_re', 'ВА', 'snd_va', 'ЛО', 'snd_lo', 'МОРЕ', 'img_sea', 'word_more'],
      ['ГО', 'snd_ho', 'РА', 'snd_ra', 'МА', 'snd_ma', 'ТО', 'snd_to', 'ГОРА', 'img_mountain', 'word_hora'],
      ['МУ', 'snd_mu', 'ХА', 'snd_kha', 'БА', 'snd_ba', 'СО', 'snd_so', 'МУХА', 'img_fly', 'word_mukha'],
      ['МИ', 'snd_my', 'ЛО', 'snd_lo', 'ДА', 'snd_da', 'ША', 'snd_sha', 'МИЛО', 'img_soap', 'word_mylo'],
    ];

    return raw.map(([s1, a1, s2, a2, w1, wa1, w2, wa2, word, img, wordAud]) => ({
      firstSyllable: s1,
      firstSyllableAudioId: a1,
      secondSyllable: s2,
      secondSyllableAudioId: a2,
      fullWord: word,
      imageSvg: svgPath(img),
      wordAudioId: wordAud,
      wagonOptions: [
        { syllable: s2, audioId: a2, isCorrect: true },
        { syllable: w1, audioId: wa1, isCorrect: false },
        { syllable: w2, audioId: wa2, isCorrect: false },
      ],
    }));
  }

  static getAllWordTasks(): WordTask[] {
    return [
      { roundNumber: 1, targetWord: 'КІТ', distractorLetter: 'О', imageSvg: svgPath('img_cat'), wordAudioId: 'word_kit', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'ПЕС', distractorLetter: 'А', imageSvg: svgPath('img_dog'), wordAudioId: 'word_pes', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'ЛЕВ', distractorLetter: 'А', imageSvg: svgPath('img_lion'), wordAudioId: 'word_lev', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'КИТ', distractorLetter: 'О', imageSvg: svgPath('img_whale'), wordAudioId: 'word_kyt', themeId: 'animals', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 1, targetWord: 'ЛИС', distractorLetter: 'А', imageSvg: svgPath('img_fox'), wordAudioId: 'word_lys', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'РАК', distractorLetter: 'У', imageSvg: svgPath('img_crayfish'), wordAudioId: 'word_rak', themeId: 'animals', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 1, targetWord: 'СІК', distractorLetter: 'О', imageSvg: svgPath('img_juice'), wordAudioId: 'word_sik', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 1, targetWord: 'ОСА', distractorLetter: 'И', imageSvg: svgPath('img_wasp'), wordAudioId: 'word_osa', themeId: 'animals', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 1, targetWord: 'МАК', distractorLetter: 'У', imageSvg: svgPath('img_poppy'), wordAudioId: 'word_mak', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'ДІМ', distractorLetter: 'О', imageSvg: svgPath('img_house'), wordAudioId: 'word_dim', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 1, targetWord: 'ЖУК', distractorLetter: 'І', imageSvg: svgPath('img_beetle'), wordAudioId: 'word_zhuk', themeId: 'animals', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 1, targetWord: 'СИР', distractorLetter: 'А', imageSvg: svgPath('img_cheese'), wordAudioId: 'word_syr', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'МЕД', distractorLetter: 'У', imageSvg: svgPath('img_honey'), wordAudioId: 'word_med', themeId: 'nature_food', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 1, targetWord: 'ЛІС', distractorLetter: 'О', imageSvg: svgPath('img_forest'), wordAudioId: 'word_lis', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'НІС', distractorLetter: 'О', imageSvg: svgPath('img_nose'), wordAudioId: 'word_nis', themeId: 'body_tosia', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'РОТ', distractorLetter: 'А', imageSvg: svgPath('img_mouth'), wordAudioId: 'word_rot', themeId: 'body_tosia', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 1, targetWord: 'ОКО', distractorLetter: 'У', imageSvg: svgPath('img_eye'), wordAudioId: 'word_oko', themeId: 'body_tosia', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 1, targetWord: 'СУП', distractorLetter: 'А', imageSvg: svgPath('img_soup'), wordAudioId: 'word_sup', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 1, targetWord: 'ЧАЙ', distractorLetter: 'О', imageSvg: svgPath('img_tea'), wordAudioId: 'word_chai', themeId: 'nature_food', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 1, targetWord: 'ЛІД', distractorLetter: 'А', imageSvg: svgPath('img_ice'), wordAudioId: 'word_lid', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 1, targetWord: 'СОМ', distractorLetter: 'А', imageSvg: svgPath('img_catfish'), wordAudioId: 'word_som', themeId: 'animals', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 2, targetWord: 'МАМА', distractorLetter: 'О', imageSvg: svgPath('img_mom'), wordAudioId: 'word_mama', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'ТАТО', distractorLetter: 'У', imageSvg: svgPath('img_dad'), wordAudioId: 'word_tato', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'БАБА', distractorLetter: 'І', imageSvg: svgPath('img_grandma'), wordAudioId: 'word_baba', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'ДІДО', distractorLetter: 'А', imageSvg: svgPath('img_grandpa'), wordAudioId: 'word_dido', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'КАША', distractorLetter: 'О', imageSvg: svgPath('img_porridge'), wordAudioId: 'word_kasha', themeId: 'nature_food', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'ЛЯЛЯ', distractorLetter: 'О', imageSvg: svgPath('img_doll'), wordAudioId: 'word_lialia', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'КИЦЯ', distractorLetter: 'У', imageSvg: svgPath('img_kitty'), wordAudioId: 'word_kytsia', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 2, targetWord: 'ЛАПА', distractorLetter: 'О', imageSvg: svgPath('img_paw'), wordAudioId: 'word_lapa', themeId: 'body_tosia', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 2, targetWord: 'РУКА', distractorLetter: 'І', imageSvg: svgPath('img_hand'), wordAudioId: 'word_ruka', themeId: 'body_tosia', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 2, targetWord: 'НОГА', distractorLetter: 'У', imageSvg: svgPath('img_leg'), wordAudioId: 'word_noha', themeId: 'body_tosia', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 2, targetWord: 'КОЗА', distractorLetter: 'И', imageSvg: svgPath('img_goat'), wordAudioId: 'word_koza', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 2, targetWord: 'МИША', distractorLetter: 'О', imageSvg: svgPath('img_mouse'), wordAudioId: 'word_mysha', themeId: 'animals', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 2, targetWord: 'ПОНІ', distractorLetter: 'А', imageSvg: svgPath('img_pony'), wordAudioId: 'word_poni', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 2, targetWord: 'ЛАМА', distractorLetter: 'О', imageSvg: svgPath('img_llama'), wordAudioId: 'word_lama', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 3, targetWord: 'РИБА', distractorLetter: 'О', imageSvg: svgPath('img_fish'), wordAudioId: 'word_ryba', themeId: 'animals', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 3, targetWord: 'СОВА', distractorLetter: 'У', imageSvg: svgPath('img_owl'), wordAudioId: 'word_sova', themeId: 'animals', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 3, targetWord: 'ЖАБА', distractorLetter: 'І', imageSvg: svgPath('img_frog'), wordAudioId: 'word_zhaba', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 3, targetWord: 'ВОДА', distractorLetter: 'И', imageSvg: svgPath('img_water'), wordAudioId: 'word_voda', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 3, targetWord: 'КОЛО', distractorLetter: 'А', imageSvg: svgPath('img_wheel'), wordAudioId: 'word_kolo', themeId: 'family_home', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 3, targetWord: 'ЗИМА', distractorLetter: 'О', imageSvg: svgPath('img_winter'), wordAudioId: 'word_zyma', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 3, targetWord: 'ЛІТО', distractorLetter: 'У', imageSvg: svgPath('img_summer'), wordAudioId: 'word_lito', themeId: 'nature_food', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 3, targetWord: 'НЕБО', distractorLetter: 'А', imageSvg: svgPath('img_sky'), wordAudioId: 'word_nebo', themeId: 'nature_food', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 3, targetWord: 'МОРЕ', distractorLetter: 'І', imageSvg: svgPath('img_sea'), wordAudioId: 'word_more', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 3, targetWord: 'ГОРА', distractorLetter: 'У', imageSvg: svgPath('img_mountain'), wordAudioId: 'word_hora', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 3, targetWord: 'МУХА', distractorLetter: 'О', imageSvg: svgPath('img_fly'), wordAudioId: 'word_mukha', themeId: 'animals', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 3, targetWord: 'ДИНЯ', distractorLetter: 'О', imageSvg: svgPath('img_melon'), wordAudioId: 'word_dynia', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 3, targetWord: 'МИЛО', distractorLetter: 'А', imageSvg: svgPath('img_soap'), wordAudioId: 'word_mylo', themeId: 'family_home', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 3, targetWord: 'ПУМА', distractorLetter: 'О', imageSvg: svgPath('img_puma'), wordAudioId: 'word_puma', themeId: 'animals', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 4, targetWord: 'ЇЖАК', distractorLetter: 'О', imageSvg: svgPath('img_hedgehog'), wordAudioId: 'word_yizhak', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'ПОЇЗД', distractorLetter: 'А', imageSvg: svgPath('img_train'), wordAudioId: 'word_poyizd', themeId: 'family_home', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 4, targetWord: 'ҐАВА', distractorLetter: 'У', imageSvg: svgPath('img_crow'), wordAudioId: 'word_gava', themeId: 'animals', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 4, targetWord: 'ЯМА', distractorLetter: 'І', imageSvg: svgPath('img_pit'), wordAudioId: 'word_yama', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'БАНАН', distractorLetter: 'О', imageSvg: svgPath('img_banana'), wordAudioId: 'word_banan', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'ЛИМОН', distractorLetter: 'А', imageSvg: svgPath('img_lemon'), wordAudioId: 'word_lymon', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'КАВУН', distractorLetter: 'І', imageSvg: svgPath('img_watermelon'), wordAudioId: 'word_kavun', themeId: 'nature_food', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'КОТИК', distractorLetter: 'А', imageSvg: svgPath('img_kitten'), wordAudioId: 'word_kotyk', themeId: 'animals', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 4, targetWord: 'ПЕСИК', distractorLetter: 'О', imageSvg: svgPath('img_puppy_friend'), wordAudioId: 'word_pesyk', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'РАНОК', distractorLetter: 'У', imageSvg: svgPath('img_morning'), wordAudioId: 'word_ranok', themeId: 'nature_food', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 4, targetWord: 'ВОВК', distractorLetter: 'А', imageSvg: svgPath('img_wolf'), wordAudioId: 'word_vovk', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'БИЧОК', distractorLetter: 'А', imageSvg: svgPath('img_calf'), wordAudioId: 'word_bychok', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'КАЧКА', distractorLetter: 'О', imageSvg: svgPath('img_duck'), wordAudioId: 'word_kachka', themeId: 'animals', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 4, targetWord: 'ГУСКА', distractorLetter: 'О', imageSvg: svgPath('img_goose'), wordAudioId: 'word_huska', themeId: 'animals', revivalAnim: 'FLUTTER_FLY' },
      { roundNumber: 4, targetWord: 'БІЛКА', distractorLetter: 'У', imageSvg: svgPath('img_squirrel'), wordAudioId: 'word_bilka', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 4, targetWord: 'ЗЕБРА', distractorLetter: 'О', imageSvg: svgPath('img_zebra'), wordAudioId: 'word_zebra', themeId: 'animals', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 5, targetWord: 'МАШИНА', distractorLetter: 'О', imageSvg: svgPath('img_car'), wordAudioId: 'word_mashyna', themeId: 'family_home', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 5, targetWord: 'МАЛИНА', distractorLetter: 'У', imageSvg: svgPath('img_raspberry'), wordAudioId: 'word_malyna', themeId: 'nature_food', revivalAnim: 'WARM_HEARTS' },
      { roundNumber: 5, targetWord: 'КОРОВА', distractorLetter: 'І', imageSvg: svgPath('img_cow'), wordAudioId: 'word_korova', themeId: 'animals', revivalAnim: 'BOUNCE_JOY' },
      { roundNumber: 5, targetWord: 'МОЛОКО', distractorLetter: 'А', imageSvg: svgPath('img_milk'), wordAudioId: 'word_moloko', themeId: 'nature_food', revivalAnim: 'FLOAT_BUBBLES' },
      { roundNumber: 5, targetWord: 'РАКЕТА', distractorLetter: 'У', imageSvg: svgPath('img_rocket'), wordAudioId: 'word_raketa', themeId: 'family_home', revivalAnim: 'ZOOM_SPIN' },
      { roundNumber: 5, targetWord: 'БРАТИК', distractorLetter: 'О', imageSvg: svgPath('img_brother'), wordAudioId: 'word_bratyk', themeId: 'family_home', revivalAnim: 'WARM_HEARTS' },
    ];
  }

  static getWordsForRound(roundNumber: number): WordTask[] {
    return LevelRepository.getAllWordTasks().filter((w) => w.roundNumber === roundNumber);
  }

  static getWordsForTheme(themeId: string): WordTask[] {
    if (!themeId || themeId === 'all') return LevelRepository.getAllWordTasks();
    return LevelRepository.getAllWordTasks().filter((w) => w.themeId === themeId);
  }

  static buildShuffledLettersPool(task: WordTask): string[] {
    const pool = Array.from(task.targetWord);
    if (task.distractorLetter) {
      pool.push(task.distractorLetter);
    }
    return shuffleArray(pool);
  }

  /**
   * Єдиний алгоритм складових дуг українського Букваря (МА-МА, РИ-БА, ПО-ЇЗД, Ї-ЖАК, МА-ШИ-НА, Я-БЛУ-КО).
   */
  static computeUkrainianSyllableSpans(word: string): Array<[number, number]> {
    if (!word) return [];
    const chars = Array.from(word);
    const n = chars.length;
    const vowelPositions: number[] = [];

    for (let i = 0; i < n; i++) {
      if (LevelRepository.isVowel(chars[i])) {
        vowelPositions.push(i);
      }
    }

    if (vowelPositions.length <= 1) {
      return [[0, n - 1]];
    }

    const spans: Array<[number, number]> = [];
    let start = 0;
    for (let vIdx = 0; vIdx < vowelPositions.length; vIdx++) {
      if (vIdx === vowelPositions.length - 1) {
        spans.push([start, n - 1]);
      } else {
        const v1 = vowelPositions[vIdx];
        const v2 = vowelPositions[vIdx + 1];
        const consonantsBetween = v2 - v1 - 1;
        let end: number;
        if (consonantsBetween <= 1) {
          end = v1;
        } else {
          const c1 = chars[v1 + 1];
          const c2 = chars[v1 + 2];
          if (consonantsBetween === 2 && !SONORANT_SET.has(c1) && c1 !== "'" && SONORANT_SET.has(c2)) {
            end = v1;
          } else {
            end = v1 + 1;
            if (end + 1 < n && chars[end] === "'") {
              end = v1;
            } else if (end + 1 < n && chars[end + 1] === "'") {
              end = end + 1;
            }
          }
        }
        spans.push([start, end]);
        start = end + 1;
      }
    }
    return spans;
  }

  /**
   * Складове озвучення слова за методикою українського Букваря:
   * МА-ЛИ-НА ➔ [МА, ЛИ, НА], КІТ ➔ [КІ, Т], БА-НАН ➔ [БА, НА, Н], О-СА ➔ [О, СА].
   */
  static computeWordReadingChunks(word: string): ReadingChunk[] {
    const chunks: ReadingChunk[] = [];
    if (!word) return chunks;
    const chars = Array.from(word);
    const spans = LevelRepository.computeUkrainianSyllableSpans(word);
    for (const [s, e] of spans) {
      const syl = chars.slice(s, e + 1).join('');
      const sylAud = LevelRepository.getSyllableAudioId(syl);
      if (sylAud) {
        chunks.push({ startIdx: s, endIdx: e, text: syl, audioId: sylAud });
      } else if (syl.length === 1) {
        chunks.push({ startIdx: s, endIdx: e, text: syl, audioId: LevelRepository.getPhonemeSoundId(syl) });
      } else if (syl.length >= 3 && LevelRepository.getSyllableAudioId(chars.slice(s, s + 2).join(''))) {
        const openCv = chars.slice(s, s + 2).join('');
        chunks.push({ startIdx: s, endIdx: s + 1, text: openCv, audioId: LevelRepository.getSyllableAudioId(openCv)! });
        for (let k = s + 2; k <= e; k++) {
          chunks.push({ startIdx: k, endIdx: k, text: chars[k], audioId: LevelRepository.getPhonemeSoundId(chars[k]) });
        }
      } else {
        for (let k = s; k <= e; k++) {
          chunks.push({ startIdx: k, endIdx: k, text: chars[k], audioId: LevelRepository.getPhonemeSoundId(chars[k]) });
        }
      }
    }
    return chunks;
  }
}
