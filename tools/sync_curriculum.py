#!/usr/bin/env python3
"""
Єдиний генератор та пед-валідатор навчальної програми «Лапо-Місія» (`shared-assets/content/curriculum.json`):
  • Валідує 100% покриття фонем для кожної літери слова та дистрактора (нуль фолбеків на `snd_pop`).
  • Перевіряє наявність усіх `.wav` у `shared-assets/res/raw/` та `.svg` у `shared-assets/svg/`.
  • Автоматично генерує `LevelRepository.java` (Android Java 17) та `LevelRepository.ts` (iPadOS TypeScript),
    включно з єдиним алгоритмом складових дуг Букваря (`computeUkrainianSyllableSpans` із правилом сонорних збігів `Я-БЛУ-КО`).

Запуск:
  python3 tools/sync_curriculum.py          # Валідація + генерація LevelRepository.java та LevelRepository.ts
  python3 tools/sync_curriculum.py --check  # Перевірка без перезапису (для CI / QA Gate 2)
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any, Dict, List

REPO_ROOT = Path(__file__).resolve().parent.parent
CURRICULUM_PATH = REPO_ROOT / "shared-assets" / "content" / "curriculum.json"
SHARED_RAW_DIR = REPO_ROOT / "shared-assets" / "res" / "raw"
SHARED_SVG_DIR = REPO_ROOT / "shared-assets" / "svg"
JAVA_OUT = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "data" / "LevelRepository.java"
TS_OUT = REPO_ROOT / "ipad-app" / "src" / "data" / "LevelRepository.ts"


def validate_curriculum(data: Dict[str, Any]) -> None:
    vowels = set(data["vowels"])
    phonemes: Dict[str, str] = data["phonemes"]
    themes = {t["id"] for t in data["themes"]}
    rounds = {int(r["number"]) for r in data["rounds"]}
    wavs = {p.stem for p in SHARED_RAW_DIR.glob("*.wav")}
    svgs = {p.stem for p in SHARED_SVG_DIR.glob("*.svg")}

    errors: List[str] = []

    for v in vowels:
        if v not in phonemes:
            errors.append(f"Голосна '{v}' відсутня у phonemes")
    for ch, snd in phonemes.items():
        if snd not in wavs:
            errors.append(f"Фонема '{ch}' посилається на відсутній WAV '{snd}.wav'")

    syllables: Dict[str, str] = data.get("syllables", {})
    for syl, snd in syllables.items():
        if snd not in wavs:
            errors.append(f"Склад '{syl}' посилається на відсутній WAV '{snd}.wav'")

    for b in data["bridges"]:
        if b["consonant"] + b["vowel"] != b["resultSyllable"]:
            errors.append(f"Місток {b['resultSyllable']}: {b['consonant']} + {b['vowel']} не збігається")
        for k in ("loopAudio", "vowelAudio", "resultAudio", "distractorAudio", "exampleWordAudio"):
            if b[k] not in wavs:
                errors.append(f"Місток {b['resultSyllable']}: відсутній WAV {b[k]}.wav")
        if b["exampleImage"] not in svgs:
            errors.append(f"Місток {b['resultSyllable']}: відсутній SVG {b['exampleImage']}.svg")

    for row in data["balloons"]:
        if len({row[0], row[2], row[4]}) != 3:
            errors.append(f"Кульки мають неунікальні підписи: {row}")
        for idx in (1, 3, 5):
            if row[idx] not in wavs:
                errors.append(f"Кулька {row[idx-1]}: відсутній WAV {row[idx]}.wav")

    for row in data["trains"]:
        if row[0] + row[2] != row[8]:
            errors.append(f"Потяг {row[8]}: {row[0]} + {row[2]} != {row[8]}")
        if len({row[2], row[4], row[6]}) != 3:
            errors.append(f"Потяг {row[8]}: дублікати вагончиків у депо {row[2], row[4], row[6]}")
        for idx in (1, 3, 5, 7, 10):
            if row[idx] not in wavs:
                errors.append(f"Потяг {row[8]}: відсутній WAV {row[idx]}.wav")
        if row[9] not in svgs:
            errors.append(f"Потяг {row[8]}: відсутній SVG {row[9]}.svg")

    seen_words = set()
    for w in data["words"]:
        word = w["word"]
        if word in seen_words:
            errors.append(f"Дублікат слова у curriculum.json: {word}")
        seen_words.add(word)
        if int(w["round"]) not in rounds:
            errors.append(f"Слово {word}: невідомий раунд {w['round']}")
        if w["theme"] not in themes:
            errors.append(f"Слово {word}: невідома тема {w['theme']}")
        for ch in word:
            if ch not in phonemes:
                errors.append(f"Слово {word}: літера '{ch}' не має фонеми в phonemes!")
        if w["distractor"] and w["distractor"] not in phonemes:
            errors.append(f"Слово {word}: дистрактор '{w['distractor']}' не має фонеми!")
        if w["image"] not in svgs:
            errors.append(f"Слово {word}: відсутній SVG {w['image']}.svg")
        if w["audio"] not in wavs:
            errors.append(f"Слово {word}: відсутній WAV {w['audio']}.wav")

    if errors:
        raise RuntimeError("❌ Помилки валідації curriculum.json:\n  • " + "\n  • ".join(errors))


def render_java(data: Dict[str, Any]) -> str:
    vowels_csv = ", ".join(f'"{v}"' for v in data["vowels"])
    ph_lines = [f'        PHONEME_MAP.put("{ch}", R.raw.{snd});' for ch, snd in data["phonemes"].items()]
    syl_lines = [f'        SYLLABLE_MAP.put("{syl}", R.raw.{snd});' for syl, snd in data.get("syllables", {}).items()]

    round_title_lines = []
    round_pill_lines = []
    for r in data["rounds"]:
        rn = int(r["number"])
        round_title_lines.append(f'        ROUND_TITLES.put({rn}, "{r["title"]}");')
        round_pill_lines.append(f'        ROUND_PILLS.put({rn}, "{r["pill"]}");')

    theme_lines = []
    for t in data["themes"]:
        theme_lines.append(f'                new ThemeInfo("{t["id"]}", "{t["icon"]}", "{t["title"]}")')
    themes_joined = ",\n".join(theme_lines)

    bridge_lines = []
    for b in data["bridges"]:
        bridge_lines.append(
            f'                new SyllableTask("{b["consonant"]}", "{b["vowel"]}", "{b["resultSyllable"]}", '
            f'R.raw.{b["loopAudio"]}, R.raw.{b["vowelAudio"]}, R.raw.{b["resultAudio"]},\n'
            f'                        "{b["distractorVowel"]}", R.raw.{b["distractorAudio"]}, '
            f'"{b["exampleWord"]}", R.drawable.{b["exampleImage"]}, R.raw.{b["exampleWordAudio"]})'
        )
    bridges_joined = ",\n".join(bridge_lines)

    word_lines = []
    for w in data["words"]:
        word_lines.append(
            f'                new WordTask({w["round"]}, "{w["word"]}", "{w["distractor"]}", '
            f'R.drawable.{w["image"]}, R.raw.{w["audio"]}, "{w["theme"]}", "{w["revival"]}")'
        )
    words_joined = ",\n".join(word_lines)

    balloon_lines = []
    for row in data["balloons"]:
        balloon_lines.append(
            f'                new BalloonTask("{row[0]}", R.raw.{row[1]}, "{row[2]}", R.raw.{row[3]}, "{row[4]}", R.raw.{row[5]})'
        )
    balloons_joined = ",\n".join(balloon_lines)

    train_lines = []
    for row in data["trains"]:
        train_lines.append(
            f'                new SyllableTrainTask("{row[0]}", R.raw.{row[1]}, "{row[2]}", R.raw.{row[3]},\n'
            f'                        "{row[4]}", R.raw.{row[5]}, "{row[6]}", R.raw.{row[7]},\n'
            f'                        "{row[8]}", R.drawable.{row[9]}, R.raw.{row[10]})'
        )
    trains_joined = ",\n".join(train_lines)
    max_round = max(int(r["number"]) for r in data["rounds"])

    return f"""// AUTO-GENERATED FROM shared-assets/content/curriculum.json BY tools/sync_curriculum.py — DO NOT EDIT MANUALLY
package com.reading.pawreading.data;

import com.reading.pawreading.R;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.data.model.SyllableTrainTask;
import com.reading.pawreading.data.model.WordTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Єдиний згенерований репозиторій навчальної програми Букваря «Лапо-Місія» (Android ↔ iPadOS).
 */
public class LevelRepository {{

    public static class ThemeInfo {{
        public final String id;
        public final String icon;
        public final String title;

        public ThemeInfo(String id, String icon, String title) {{
            this.id = id;
            this.icon = icon;
            this.title = title;
        }}
    }}

    public static class ReadingChunk {{
        public final int startIdx;
        public final int endIdx;
        public final String text;
        public final int audioResId;

        public ReadingChunk(int startIdx, int endIdx, String text, int audioResId) {{
            this.startIdx = startIdx;
            this.endIdx = endIdx;
            this.text = text;
            this.audioResId = audioResId;
        }}
    }}

    private static final int ROUND_COUNT = {max_round};
    private static final Map<String, Integer> PHONEME_MAP = new HashMap<>();
    private static final Map<String, Integer> SYLLABLE_MAP = new HashMap<>();
    private static final Map<Integer, String> ROUND_TITLES = new LinkedHashMap<>();
    private static final Map<Integer, String> ROUND_PILLS = new LinkedHashMap<>();
    private static final Set<String> VOWELS = new HashSet<>(
            Arrays.asList({vowels_csv})
    );
    private static final Set<Character> SONORANTS = new HashSet<>(
            Arrays.asList('Л', 'Р', 'Н', 'М', 'В', 'Й')
    );

    static {{
{chr(10).join(ph_lines)}

{chr(10).join(syl_lines)}

{chr(10).join(round_title_lines)}

{chr(10).join(round_pill_lines)}
    }}

    public static int getRoundCount() {{
        return ROUND_COUNT;
    }}

    public static String getRoundTitle(int roundNumber) {{
        String title = ROUND_TITLES.get(roundNumber);
        return title != null ? title : ("Раунд " + roundNumber);
    }}

    public static String getRoundPillLabel(int roundNumber) {{
        String pill = ROUND_PILLS.get(roundNumber);
        return pill != null ? pill : (roundNumber + " ⭐");
    }}

    public static List<ThemeInfo> getThemes() {{
        return Arrays.asList(
{themes_joined}
        );
    }}

    public static int getPhonemeSoundRes(String letter) {{
        Integer res = PHONEME_MAP.get(letter);
        return res != null ? res : R.raw.snd_pop;
    }}

    public static int getSyllableSoundRes(String syllable) {{
        Integer res = SYLLABLE_MAP.get(syllable);
        return res != null ? res : 0;
    }}

    public static boolean isVowel(String letter) {{
        return letter != null && VOWELS.contains(letter);
    }}

    public static List<SyllableTask> getSyllableTasks() {{
        return Arrays.asList(
{bridges_joined}
        );
    }}

    public static List<WordTask> getWordsForRound(int roundNumber) {{
        List<WordTask> result = new ArrayList<>();
        for (WordTask task : getAllWordTasks()) {{
            if (task.getRoundNumber() == roundNumber) {{
                result.add(task);
            }}
        }}
        return result;
    }}

    public static List<WordTask> getWordsForTheme(String themeId) {{
        if (themeId == null || "all".equals(themeId)) {{
            return getAllWordTasks();
        }}
        List<WordTask> result = new ArrayList<>();
        for (WordTask task : getAllWordTasks()) {{
            if (themeId.equals(task.getThemeId())) {{
                result.add(task);
            }}
        }}
        return result;
    }}

    public static List<WordTask> getAllWordTasks() {{
        return Arrays.asList(
{words_joined}
        );
    }}

    public static List<BalloonTask> getBalloonTasks() {{
        return Arrays.asList(
{balloons_joined}
        );
    }}

    public static List<SyllableTrainTask> getTrainTasks() {{
        return Arrays.asList(
{trains_joined}
        );
    }}

    /**
     * Єдиний алгоритм складових дуг українського Букваря (враховує відкриті склади та збіги шумний + сонорний: Я-БЛУ-КО).
     */
    public static List<int[]> computeUkrainianSyllableSpans(String word) {{
        List<int[]> spans = new ArrayList<>();
        if (word == null || word.isEmpty()) return spans;

        int n = word.length();
        List<Integer> vowelPositions = new ArrayList<>();
        for (int i = 0; i < n; i++) {{
            if (isVowel(String.valueOf(word.charAt(i)))) {{
                vowelPositions.add(i);
            }}
        }}

        if (vowelPositions.size() <= 1) {{
            spans.add(new int[]{{0, n - 1}});
            return spans;
        }}

        int start = 0;
        for (int vIdx = 0; vIdx < vowelPositions.size(); vIdx++) {{
            if (vIdx == vowelPositions.size() - 1) {{
                spans.add(new int[]{{start, n - 1}});
            }} else {{
                int v1 = vowelPositions.get(vIdx);
                int v2 = vowelPositions.get(vIdx + 1);
                int consonantsBetween = v2 - v1 - 1;
                int end;
                if (consonantsBetween <= 1) {{
                    end = v1;
                }} else {{
                    char c1 = word.charAt(v1 + 1);
                    char c2 = word.charAt(v1 + 2);
                    // Якщо перший у збігу не сонорний і не 'Й', а другий сонорний (напр. БЛ у Я-БЛУ-КО), обидва йдуть до наступного складу
                    if (consonantsBetween == 2 && !SONORANTS.contains(c1) && c1 != '\\'' && SONORANTS.contains(c2)) {{
                        end = v1;
                    }} else {{
                        end = v1 + 1;
                        if (end + 1 < n && word.charAt(end) == '\\'') {{
                            end = v1;
                        }} else if (end + 1 < n && word.charAt(end + 1) == '\\'') {{
                            end = end + 1;
                        }}
                    }}
                }}
                spans.add(new int[]{{start, end}});
                start = end + 1;
            }}
        }}
        return spans;
    }}

    /**
     * Складове озвучення слова за методикою українського Букваря:
     * МА-ЛИ-НА ➔ [МА, ЛИ, НА], КІТ ➔ [КІ, Т], БА-НАН ➔ [БА, НА, Н], О-СА ➔ [О, СА].
     */
    public static List<ReadingChunk> computeWordReadingChunks(String word) {{
        List<ReadingChunk> chunks = new ArrayList<>();
        if (word == null || word.isEmpty()) return chunks;
        List<int[]> spans = computeUkrainianSyllableSpans(word);
        for (int[] span : spans) {{
            int s = span[0];
            int e = span[1];
            String syl = word.substring(s, e + 1);
            int sylRes = getSyllableSoundRes(syl);
            if (sylRes != 0) {{
                chunks.add(new ReadingChunk(s, e, syl, sylRes));
            }} else if (syl.length() == 1) {{
                chunks.add(new ReadingChunk(s, e, syl, getPhonemeSoundRes(syl)));
            }} else if (syl.length() >= 3 && getSyllableSoundRes(syl.substring(0, 2)) != 0) {{
                String openCv = syl.substring(0, 2);
                chunks.add(new ReadingChunk(s, s + 1, openCv, getSyllableSoundRes(openCv)));
                for (int k = s + 2; k <= e; k++) {{
                    String ch = String.valueOf(word.charAt(k));
                    chunks.add(new ReadingChunk(k, k, ch, getPhonemeSoundRes(ch)));
                }}
            }} else {{
                for (int k = s; k <= e; k++) {{
                    String ch = String.valueOf(word.charAt(k));
                    chunks.add(new ReadingChunk(k, k, ch, getPhonemeSoundRes(ch)));
                }}
            }}
        }}
        return chunks;
    }}
}}
"""


def render_ts(data: Dict[str, Any]) -> str:
    vowels_csv = ", ".join(f"'{v}'" for v in data["vowels"])
    ph_lines = [f"  {ch}: '{snd}'," for ch, snd in data["phonemes"].items()]
    syl_lines = [f"  {syl}: '{snd}'," for syl, snd in data.get("syllables", {}).items()]

    round_lines = []
    for r in data["rounds"]:
        round_lines.append(
            f"  {{ number: {int(r['number'])}, pill: '{r['pill']}', shortLabel: '{r['shortLabel']}', title: '{r['title']}' }},"
        )

    theme_lines = []
    for t in data["themes"]:
        theme_lines.append(f"  {{ id: '{t['id']}', icon: '{t['icon']}', title: '{t['title']}' }},")

    bridge_lines = []
    for b in data["bridges"]:
        bridge_lines.append(
            "      {\n"
            f"        consonant: '{b['consonant']}',\n"
            f"        vowel: '{b['vowel']}',\n"
            f"        resultSyllable: '{b['resultSyllable']}',\n"
            f"        soundConsonantLoopId: '{b['loopAudio']}',\n"
            f"        soundVowelId: '{b['vowelAudio']}',\n"
            f"        soundResultId: '{b['resultAudio']}',\n"
            f"        distractorVowel: '{b['distractorVowel']}',\n"
            f"        distractorAudioId: '{b['distractorAudio']}',\n"
            f"        exampleWord: '{b['exampleWord']}',\n"
            f"        exampleImageSvg: svgPath('{b['exampleImage']}'),\n"
            f"        exampleWordAudioId: '{b['exampleWordAudio']}',\n"
            "      },"
        )

    balloon_lines = []
    for row in data["balloons"]:
        balloon_lines.append(f"      ['{row[0]}', '{row[1]}', '{row[2]}', '{row[3]}', '{row[4]}', '{row[5]}'],")

    train_lines = []
    for row in data["trains"]:
        vals = ", ".join(f"'{v}'" for v in row)
        train_lines.append(f"      [{vals}],")

    word_lines = []
    for w in data["words"]:
        word_lines.append(
            f"      {{ roundNumber: {w['round']}, targetWord: '{w['word']}', distractorLetter: '{w['distractor']}', "
            f"imageSvg: svgPath('{w['image']}'), wordAudioId: '{w['audio']}', themeId: '{w['theme']}', revivalAnim: '{w['revival']}' }},"
        )

    max_round = max(int(r["number"]) for r in data["rounds"])

    return f"""// AUTO-GENERATED FROM shared-assets/content/curriculum.json BY tools/sync_curriculum.py — DO NOT EDIT MANUALLY
/**
 * Єдиний згенерований репозиторій навчальної програми Букваря «Лапо-Місія» (Android ↔ iPadOS).
 */

export interface ThemeInfo {{
  id: string;
  icon: string;
  title: string;
}}

export interface RoundMeta {{
  number: number;
  pill: string;
  shortLabel: string;
  title: string;
}}

export interface SyllableTask {{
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
}}

export interface BalloonChoice {{
  text: string;
  audioId: string;
  isCorrect: boolean;
}}

export interface BalloonTask {{
  targetText: string;
  targetAudioId: string;
  choices: BalloonChoice[];
}}

export interface WagonOption {{
  syllable: string;
  audioId: string;
  isCorrect: boolean;
}}

export interface SyllableTrainTask {{
  firstSyllable: string;
  firstSyllableAudioId: string;
  secondSyllable: string;
  secondSyllableAudioId: string;
  fullWord: string;
  imageSvg: string;
  wordAudioId: string;
  wagonOptions: WagonOption[];
}}

export interface WordTask {{
  roundNumber: number;
  targetWord: string;
  distractorLetter: string;
  imageSvg: string;
  wordAudioId: string;
  themeId?: string;
  revivalAnim?: string;
}}

export interface ReadingChunk {{
  startIdx: number;
  endIdx: number;
  text: string;
  audioId: string;
}}

const ROUND_COUNT = {max_round};
const VOWEL_SET = new Set<string>([{vowels_csv}]);
const SONORANT_SET = new Set<string>(['Л', 'Р', 'Н', 'М', 'В', 'Й']);

const PHONEME_AUDIO_MAP: Record<string, string> = {{
{chr(10).join(ph_lines)}
}};

const SYLLABLE_AUDIO_MAP: Record<string, string> = {{
{chr(10).join(syl_lines)}
}};

const ROUNDS_META: RoundMeta[] = [
{chr(10).join(round_lines)}
];

const THEMES_META: ThemeInfo[] = [
{chr(10).join(theme_lines)}
];

const RASTER_PNG_IMAGES = new Set<string>(['img_dad']);

function svgPath(name: string): string {{
  if (RASTER_PNG_IMAGES.has(name)) {{
    return `assets/svg/${{name}}.png`;
  }}
  return `assets/svg/${{name}}.svg`;
}}

export function shuffleArray<T>(items: T[]): T[] {{
  const copy = items.slice();
  for (let i = copy.length - 1; i > 0; i--) {{
    const j = Math.floor(Math.random() * (i + 1));
    const tmp = copy[i];
    copy[i] = copy[j];
    copy[j] = tmp;
  }}
  return copy;
}}

export class LevelRepository {{
  static getRoundCount(): number {{
    return ROUND_COUNT;
  }}

  static getRoundsMeta(): RoundMeta[] {{
    return ROUNDS_META.slice();
  }}

  static getThemes(): ThemeInfo[] {{
    return THEMES_META.slice();
  }}

  static isVowel(letter: string): boolean {{
    return Boolean(letter) && VOWEL_SET.has(letter);
  }}

  static getPhonemeSoundId(letter: string): string {{
    return PHONEME_AUDIO_MAP[letter] || 'snd_pop';
  }}

  static getPhonemeAudioId(letter: string): string | null {{
    return PHONEME_AUDIO_MAP[letter] || null;
  }}

  static getSyllableAudioId(syllable: string): string | null {{
    return SYLLABLE_AUDIO_MAP[syllable] || null;
  }}

  static getSyllableTasks(): SyllableTask[] {{
    return [
{chr(10).join(bridge_lines)}
    ];
  }}

  static getBalloonTasks(): BalloonTask[] {{
    const raw: Array<[string, string, string, string, string, string]> = [
{chr(10).join(balloon_lines)}
    ];

    return raw.map(([tText, tAud, w1Text, w1Aud, w2Text, w2Aud]) => ({{
      targetText: tText,
      targetAudioId: tAud,
      choices: [
        {{ text: tText, audioId: tAud, isCorrect: true }},
        {{ text: w1Text, audioId: w1Aud, isCorrect: false }},
        {{ text: w2Text, audioId: w2Aud, isCorrect: false }},
      ],
    }}));
  }}

  static getTrainTasks(): SyllableTrainTask[] {{
    const raw: Array<[string, string, string, string, string, string, string, string, string, string, string]> = [
{chr(10).join(train_lines)}
    ];

    return raw.map(([s1, a1, s2, a2, w1, wa1, w2, wa2, word, img, wordAud]) => ({{
      firstSyllable: s1,
      firstSyllableAudioId: a1,
      secondSyllable: s2,
      secondSyllableAudioId: a2,
      fullWord: word,
      imageSvg: svgPath(img),
      wordAudioId: wordAud,
      wagonOptions: [
        {{ syllable: s2, audioId: a2, isCorrect: true }},
        {{ syllable: w1, audioId: wa1, isCorrect: false }},
        {{ syllable: w2, audioId: wa2, isCorrect: false }},
      ],
    }}));
  }}

  static getAllWordTasks(): WordTask[] {{
    return [
{chr(10).join(word_lines)}
    ];
  }}

  static getWordsForRound(roundNumber: number): WordTask[] {{
    return LevelRepository.getAllWordTasks().filter((w) => w.roundNumber === roundNumber);
  }}

  static getWordsForTheme(themeId: string): WordTask[] {{
    if (!themeId || themeId === 'all') return LevelRepository.getAllWordTasks();
    return LevelRepository.getAllWordTasks().filter((w) => w.themeId === themeId);
  }}

  static buildShuffledLettersPool(task: WordTask): string[] {{
    const pool = Array.from(task.targetWord);
    if (task.distractorLetter) {{
      pool.push(task.distractorLetter);
    }}
    return shuffleArray(pool);
  }}

  /**
   * Єдиний алгоритм складових дуг українського Букваря (МА-МА, РИ-БА, ПО-ЇЗД, Ї-ЖАК, МА-ШИ-НА, Я-БЛУ-КО).
   */
  static computeUkrainianSyllableSpans(word: string): Array<[number, number]> {{
    if (!word) return [];
    const chars = Array.from(word);
    const n = chars.length;
    const vowelPositions: number[] = [];

    for (let i = 0; i < n; i++) {{
      if (LevelRepository.isVowel(chars[i])) {{
        vowelPositions.push(i);
      }}
    }}

    if (vowelPositions.length <= 1) {{
      return [[0, n - 1]];
    }}

    const spans: Array<[number, number]> = [];
    let start = 0;
    for (let vIdx = 0; vIdx < vowelPositions.length; vIdx++) {{
      if (vIdx === vowelPositions.length - 1) {{
        spans.push([start, n - 1]);
      }} else {{
        const v1 = vowelPositions[vIdx];
        const v2 = vowelPositions[vIdx + 1];
        const consonantsBetween = v2 - v1 - 1;
        let end: number;
        if (consonantsBetween <= 1) {{
          end = v1;
        }} else {{
          const c1 = chars[v1 + 1];
          const c2 = chars[v1 + 2];
          if (consonantsBetween === 2 && !SONORANT_SET.has(c1) && c1 !== "'" && SONORANT_SET.has(c2)) {{
            end = v1;
          }} else {{
            end = v1 + 1;
            if (end + 1 < n && chars[end] === "'") {{
              end = v1;
            }} else if (end + 1 < n && chars[end + 1] === "'") {{
              end = end + 1;
            }}
          }}
        }}
        spans.push([start, end]);
        start = end + 1;
      }}
    }}
    return spans;
  }}

  /**
   * Складове озвучення слова за методикою українського Букваря:
   * МА-ЛИ-НА ➔ [МА, ЛИ, НА], КІТ ➔ [КІ, Т], БА-НАН ➔ [БА, НА, Н], О-СА ➔ [О, СА].
   */
  static computeWordReadingChunks(word: string): ReadingChunk[] {{
    const chunks: ReadingChunk[] = [];
    if (!word) return chunks;
    const chars = Array.from(word);
    const spans = LevelRepository.computeUkrainianSyllableSpans(word);
    for (const [s, e] of spans) {{
      const syl = chars.slice(s, e + 1).join('');
      const sylAud = LevelRepository.getSyllableAudioId(syl);
      if (sylAud) {{
        chunks.push({{ startIdx: s, endIdx: e, text: syl, audioId: sylAud }});
      }} else if (syl.length === 1) {{
        chunks.push({{ startIdx: s, endIdx: e, text: syl, audioId: LevelRepository.getPhonemeSoundId(syl) }});
      }} else if (syl.length >= 3 && LevelRepository.getSyllableAudioId(chars.slice(s, s + 2).join(''))) {{
        const openCv = chars.slice(s, s + 2).join('');
        chunks.push({{ startIdx: s, endIdx: s + 1, text: openCv, audioId: LevelRepository.getSyllableAudioId(openCv)! }});
        for (let k = s + 2; k <= e; k++) {{
          chunks.push({{ startIdx: k, endIdx: k, text: chars[k], audioId: LevelRepository.getPhonemeSoundId(chars[k]) }});
        }}
      }} else {{
        for (let k = s; k <= e; k++) {{
          chunks.push({{ startIdx: k, endIdx: k, text: chars[k], audioId: LevelRepository.getPhonemeSoundId(chars[k]) }});
        }}
      }}
    }}
    return chunks;
  }}
}}
"""


def main() -> int:
    parser = argparse.ArgumentParser(description="Синхронізація curriculum.json ➔ LevelRepository.{java,ts}")
    parser.add_argument("--check", action="store_true", help="Лише перевірити байтовий збіг згенерованих файлів")
    args = parser.parse_args()

    if not CURRICULUM_PATH.exists():
        print(f"❌ Відсутній {CURRICULUM_PATH}", file=sys.stderr)
        return 1

    data = json.loads(CURRICULUM_PATH.read_text(encoding="utf-8"))
    validate_curriculum(data)

    expected_java = render_java(data)
    expected_ts = render_ts(data)

    if args.check:
        ok_java = JAVA_OUT.exists() and JAVA_OUT.read_text(encoding="utf-8") == expected_java
        ok_ts = TS_OUT.exists() and TS_OUT.read_text(encoding="utf-8") == expected_ts
        if not ok_java or not ok_ts:
            print("❌ LevelRepository.java або LevelRepository.ts не синхронізовані з curriculum.json! Запустіть python3 tools/sync_curriculum.py", file=sys.stderr)
            return 1
        print("   ✅ curriculum.json синхронізовано 1:1 з LevelRepository.java та LevelRepository.ts!")
        return 0

    JAVA_OUT.write_text(expected_java, encoding="utf-8")
    TS_OUT.write_text(expected_ts, encoding="utf-8")
    print(
        f"✅ Згенеровано LevelRepository.java та LevelRepository.ts із curriculum.json "
        f"({len(data['phonemes'])} фонем, {len(data['words'])} слів у {len(data['rounds'])} раундах)!"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
