/**
 * Репозиторій усіх рівнів гри «Лапо-Місія» v3.0 (Цуценя Тося):
 * - Етап 1: 8 завдань «Місток складів» із розвилкою на 2 острови та живими словами-прикладами
 * - Етап 2: 10 завдань «Повітряні кульки» (впізнавання складів і слів на слух)
 * - Етап 3: 11 завдань «Складовий потяг» (читання 2-складових слів вагончиками)
 * - Етап 4: 22 слова у 4 раундах зростаючої складності для «Склади слово» (включно з Ї, Ґ, Я)
 * - Повна таблиця чистих українських фонем та алгоритм складових дуг Букваря
 */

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
}

const VOWEL_SET = new Set<string>(['А', 'О', 'У', 'І', 'И', 'Е', 'Я', 'Ї']);

const PHONEME_AUDIO_MAP: Record<string, string> = {
  // Голосні
  А: 'snd_a',
  О: 'snd_o',
  У: 'snd_u',
  І: 'snd_i',
  И: 'snd_y',
  Е: 'snd_e',
  // Приголосні
  М: 'snd_m',
  Б: 'snd_b',
  Д: 'snd_d',
  К: 'snd_k',
  Т: 'snd_t',
  П: 'snd_p',
  С: 'snd_s',
  Ж: 'snd_zh',
  Л: 'snd_l',
  Р: 'snd_r',
  В: 'snd_v',
  Ш: 'snd_sh',
  Н: 'snd_n',
  З: 'snd_z',
  // Магічні літери Раунду 4
  Ї: 'snd_yi',
  Ґ: 'snd_g_hard',
  Я: 'snd_ya',
};

function svgPath(name: string): string {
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
  static isVowel(letter: string): boolean {
    return Boolean(letter) && VOWEL_SET.has(letter);
  }

  static getPhonemeSoundId(letter: string): string {
    return PHONEME_AUDIO_MAP[letter] || 'snd_pop';
  }

  static getPhonemeAudioId(letter: string): string | null {
    return PHONEME_AUDIO_MAP[letter] || null;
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
      // Раунд 1: Стартові слова з 3 літер (CVC / VCV)
      { roundNumber: 1, targetWord: 'КІТ', distractorLetter: 'О', imageSvg: svgPath('img_cat'), wordAudioId: 'word_kit' },
      { roundNumber: 1, targetWord: 'ПЕС', distractorLetter: 'А', imageSvg: svgPath('img_dog'), wordAudioId: 'word_pes' },
      { roundNumber: 1, targetWord: 'ЛЕВ', distractorLetter: 'А', imageSvg: svgPath('img_lion'), wordAudioId: 'word_lev' },
      { roundNumber: 1, targetWord: 'КИТ', distractorLetter: 'О', imageSvg: svgPath('img_whale'), wordAudioId: 'word_kyt' },
      { roundNumber: 1, targetWord: 'ЛИС', distractorLetter: 'А', imageSvg: svgPath('img_fox'), wordAudioId: 'word_lys' },
      { roundNumber: 1, targetWord: 'РАК', distractorLetter: 'У', imageSvg: svgPath('img_crayfish'), wordAudioId: 'word_rak' },
      { roundNumber: 1, targetWord: 'СІК', distractorLetter: 'О', imageSvg: svgPath('img_juice'), wordAudioId: 'word_sik' },
      { roundNumber: 1, targetWord: 'ОСА', distractorLetter: 'И', imageSvg: svgPath('img_wasp'), wordAudioId: 'word_osa' },
      { roundNumber: 1, targetWord: 'МАК', distractorLetter: 'У', imageSvg: svgPath('img_poppy'), wordAudioId: 'word_mak' },
      { roundNumber: 1, targetWord: 'ДІМ', distractorLetter: 'О', imageSvg: svgPath('img_house'), wordAudioId: 'word_dim' },
      { roundNumber: 1, targetWord: 'ЖУК', distractorLetter: 'І', imageSvg: svgPath('img_beetle'), wordAudioId: 'word_zhuk' },
      { roundNumber: 1, targetWord: 'СИР', distractorLetter: 'А', imageSvg: svgPath('img_cheese'), wordAudioId: 'word_syr' },
      { roundNumber: 1, targetWord: 'МЕД', distractorLetter: 'У', imageSvg: svgPath('img_honey'), wordAudioId: 'word_med' },
      { roundNumber: 1, targetWord: 'ЛІС', distractorLetter: 'О', imageSvg: svgPath('img_forest'), wordAudioId: 'word_lis' },

      // Раунд 2: Прості 4-літерні слова з повторюваними складами
      { roundNumber: 2, targetWord: 'МАМА', distractorLetter: 'О', imageSvg: svgPath('img_mom'), wordAudioId: 'word_mama' },
      { roundNumber: 2, targetWord: 'ТАТО', distractorLetter: 'У', imageSvg: svgPath('img_dad'), wordAudioId: 'word_tato' },
      { roundNumber: 2, targetWord: 'БАБА', distractorLetter: 'І', imageSvg: svgPath('img_grandma'), wordAudioId: 'word_baba' },
      { roundNumber: 2, targetWord: 'ДІДО', distractorLetter: 'А', imageSvg: svgPath('img_grandpa'), wordAudioId: 'word_dido' },
      { roundNumber: 2, targetWord: 'КАША', distractorLetter: 'О', imageSvg: svgPath('img_porridge'), wordAudioId: 'word_kasha' },

      // Раунд 3: 4-літерні слова з різними відкритими складами
      { roundNumber: 3, targetWord: 'РИБА', distractorLetter: 'О', imageSvg: svgPath('img_fish'), wordAudioId: 'word_ryba' },
      { roundNumber: 3, targetWord: 'СОВА', distractorLetter: 'У', imageSvg: svgPath('img_owl'), wordAudioId: 'word_sova' },
      { roundNumber: 3, targetWord: 'ЖАБА', distractorLetter: 'І', imageSvg: svgPath('img_frog'), wordAudioId: 'word_zhaba' },
      { roundNumber: 3, targetWord: 'ВОДА', distractorLetter: 'И', imageSvg: svgPath('img_water'), wordAudioId: 'word_voda' },
      { roundNumber: 3, targetWord: 'КОЛО', distractorLetter: 'А', imageSvg: svgPath('img_wheel'), wordAudioId: 'word_kolo' },

      // Раунд 4: Магічні українські літери (Ї, Ґ, Я)
      { roundNumber: 4, targetWord: 'ЇЖАК', distractorLetter: 'О', imageSvg: svgPath('img_hedgehog'), wordAudioId: 'word_yizhak' },
      { roundNumber: 4, targetWord: 'ПОЇЗД', distractorLetter: 'А', imageSvg: svgPath('img_train'), wordAudioId: 'word_poyizd' },
      { roundNumber: 4, targetWord: 'ҐАВА', distractorLetter: 'У', imageSvg: svgPath('img_crow'), wordAudioId: 'word_gava' },
      { roundNumber: 4, targetWord: 'ЯМА', distractorLetter: 'І', imageSvg: svgPath('img_pit'), wordAudioId: 'word_yama' },
    ];
  }

  static getWordsForRound(roundNumber: number): WordTask[] {
    return LevelRepository.getAllWordTasks().filter((w) => w.roundNumber === roundNumber);
  }

  static buildShuffledLettersPool(task: WordTask): string[] {
    const pool = Array.from(task.targetWord);
    if (task.distractorLetter) {
      pool.push(task.distractorLetter);
    }
    return shuffleArray(pool);
  }

  /**
   * Обчислює межі українських складів за голосними центрами для дитячого Букваря
   * (МА-МА, РИ-БА, ПО-ЇЗД, Ї-ЖАК).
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
        let end = consonantsBetween <= 1 ? v1 : v1 + 1;
        if (end + 1 < n && chars[end] === "'") {
          end = v1;
        } else if (end + 1 < n && chars[end + 1] === "'") {
          end = end + 1;
        }
        spans.push([start, end]);
        start = end + 1;
      }
    }
    return spans;
  }
}
