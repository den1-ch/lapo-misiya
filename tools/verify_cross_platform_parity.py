#!/usr/bin/env python3
"""
Перевірка 100% паритету навчального контенту між Android (`LevelRepository.java`) та iPadOS (`LevelRepository.ts`),
а також підтримка еталонного Golden Snapshot (`tools/golden_baseline_v3.json`) перед рефакторингом!

Запуск:
  python3 tools/verify_cross_platform_parity.py                  # Звірити поточні Java ↔ TypeScript
  python3 tools/verify_cross_platform_parity.py --save-golden    # Зберегти поточний знімок у golden_baseline_v3.json
  python3 tools/verify_cross_platform_parity.py --verify-golden  # Перевірити збіг із golden_baseline_v3.json
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any, Dict, List

REPO_ROOT = Path(__file__).resolve().parent.parent
JAVA_PATH = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "data" / "LevelRepository.java"
TS_PATH = REPO_ROOT / "ipad-app" / "src" / "data" / "LevelRepository.ts"
GOLDEN_PATH = REPO_ROOT / "tools" / "golden_baseline_v3.json"


def parse_java_repository(text: str) -> Dict[str, Any]:
    vowels_match = re.search(r"VOWELS\s*=\s*new\s+HashSet<>\(\s*Arrays\.asList\(([^)]+)\)", text, re.S)
    assert vowels_match, "Не знайдено VOWELS у LevelRepository.java"
    vowels = sorted(re.findall(r'"([^"]+)"', vowels_match.group(1)))

    phonemes: Dict[str, str] = {}
    for m in re.finditer(r'PHONEME_MAP\.put\(\s*"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*\)', text):
        phonemes[m.group(1)] = m.group(2)

    bridges: List[Dict[str, str]] = []
    bridge_re = re.compile(
        r'new\s+SyllableTask\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*'
        r"R\.raw\.([a-z0-9_]+)\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*"
        r'"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*"([^"]+)"\s*,\s*R\.drawable\.([a-z0-9_]+)\s*,\s*R\.raw\.([a-z0-9_]+)\s*\)',
        re.S,
    )
    for m in bridge_re.finditer(text):
        bridges.append(
            {
                "consonant": m.group(1),
                "vowel": m.group(2),
                "resultSyllable": m.group(3),
                "loopAudio": m.group(4),
                "vowelAudio": m.group(5),
                "resultAudio": m.group(6),
                "distractorVowel": m.group(7),
                "distractorAudio": m.group(8),
                "exampleWord": m.group(9),
                "exampleImage": m.group(10),
                "exampleWordAudio": m.group(11),
            }
        )

    balloons: List[List[str]] = []
    balloon_re = re.compile(
        r'new\s+BalloonTask\(\s*"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*'
        r'"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*\)',
        re.S,
    )
    for m in balloon_re.finditer(text):
        balloons.append(list(m.groups()))

    trains: List[List[str]] = []
    train_re = re.compile(
        r'new\s+SyllableTrainTask\(\s*"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*'
        r'"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*'
        r'"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*"([^"]+)"\s*,\s*R\.raw\.([a-z0-9_]+)\s*,\s*'
        r'"([^"]+)"\s*,\s*R\.drawable\.([a-z0-9_]+)\s*,\s*R\.raw\.([a-z0-9_]+)\s*\)',
        re.S,
    )
    for m in train_re.finditer(text):
        trains.append(list(m.groups()))

    words: List[Dict[str, Any]] = []
    word_re = re.compile(
        r'new\s+WordTask\(\s*(\d+)\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*R\.drawable\.([a-z0-9_]+)\s*,\s*R\.raw\.([a-z0-9_]+)'
    )
    for m in word_re.finditer(text):
        words.append(
            {
                "round": int(m.group(1)),
                "word": m.group(2),
                "distractor": m.group(3),
                "image": m.group(4),
                "audio": m.group(5),
            }
        )

    return {
        "vowels": vowels,
        "phonemes": dict(sorted(phonemes.items())),
        "bridges": bridges,
        "balloons": balloons,
        "trains": trains,
        "words": words,
    }


def parse_ts_repository(text: str) -> Dict[str, Any]:
    vowels_match = re.search(r"VOWEL_SET\s*=\s*new\s+Set<string>\(\s*\[([^\]]+)\]", text, re.S)
    assert vowels_match, "Не знайдено VOWEL_SET у LevelRepository.ts"
    vowels = sorted(re.findall(r"['\"]([^'\"]+)['\"]", vowels_match.group(1)))

    ph_block = re.search(r"PHONEME_AUDIO_MAP:\s*Record<string,\s*string>\s*=\s*\{([^}]+)\}", text, re.S)
    assert ph_block, "Не знайдено PHONEME_AUDIO_MAP у LevelRepository.ts"
    phonemes: Dict[str, str] = {}
    for m in re.finditer(r"['\"]?([А-ЯІЇЄҐA-Z])['\"]?\s*:\s*['\"]([a-z0-9_]+)['\"]", ph_block.group(1)):
        phonemes[m.group(1)] = m.group(2)

    bridges: List[Dict[str, str]] = []
    bridge_re = re.compile(
        r"consonant:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"vowel:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"resultSyllable:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"soundConsonantLoopId:\s*['\"]([a-z0-9_]+)['\"]\s*,\s*"
        r"soundVowelId:\s*['\"]([a-z0-9_]+)['\"]\s*,\s*"
        r"soundResultId:\s*['\"]([a-z0-9_]+)['\"]\s*,\s*"
        r"distractorVowel:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"distractorAudioId:\s*['\"]([a-z0-9_]+)['\"]\s*,\s*"
        r"exampleWord:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"exampleImageSvg:\s*svgPath\(\s*['\"]([a-z0-9_]+)['\"]\s*\)\s*,\s*"
        r"exampleWordAudioId:\s*['\"]([a-z0-9_]+)['\"]",
        re.S,
    )
    for m in bridge_re.finditer(text):
        bridges.append(
            {
                "consonant": m.group(1),
                "vowel": m.group(2),
                "resultSyllable": m.group(3),
                "loopAudio": m.group(4),
                "vowelAudio": m.group(5),
                "resultAudio": m.group(6),
                "distractorVowel": m.group(7),
                "distractorAudio": m.group(8),
                "exampleWord": m.group(9),
                "exampleImage": m.group(10),
                "exampleWordAudio": m.group(11),
            }
        )

    balloon_sec = re.search(r"getBalloonTasks\(\).*?const\s+raw[^=]*=\s*\[(.*?)\];", text, re.S)
    assert balloon_sec, "Не знайдено getBalloonTasks raw у LevelRepository.ts"
    balloons: List[List[str]] = []
    for row_m in re.finditer(r"\[([^\]]+)\]", balloon_sec.group(1)):
        vals = re.findall(r"['\"]([^'\"]+)['\"]", row_m.group(1))
        if len(vals) == 6:
            balloons.append(vals)

    train_sec = re.search(r"getTrainTasks\(\).*?const\s+raw[^=]*=\s*\[(.*?)\];", text, re.S)
    assert train_sec, "Не знайдено getTrainTasks raw у LevelRepository.ts"
    trains: List[List[str]] = []
    for row_m in re.finditer(r"\[([^\]]+)\]", train_sec.group(1)):
        vals = re.findall(r"['\"]([^'\"]+)['\"]", row_m.group(1))
        if len(vals) == 11:
            trains.append(vals)

    words: List[Dict[str, Any]] = []
    word_re = re.compile(
        r"roundNumber:\s*(\d+)\s*,\s*targetWord:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"distractorLetter:\s*['\"]([^'\"]+)['\"]\s*,\s*"
        r"imageSvg:\s*svgPath\(\s*['\"]([a-z0-9_]+)['\"]\s*\)\s*,\s*"
        r"wordAudioId:\s*['\"]([a-z0-9_]+)['\"]",
        re.S,
    )
    for m in word_re.finditer(text):
        words.append(
            {
                "round": int(m.group(1)),
                "word": m.group(2),
                "distractor": m.group(3),
                "image": m.group(4),
                "audio": m.group(5),
            }
        )

    return {
        "vowels": vowels,
        "phonemes": dict(sorted(phonemes.items())),
        "bridges": bridges,
        "balloons": balloons,
        "trains": trains,
        "words": words,
    }


def validate_pedagogical_invariants(model: Dict[str, Any]) -> List[str]:
    errors: List[str] = []
    phonemes = model["phonemes"]

    # Кожна літера кожного слова та дистрактора ПОВИННА мати власний звук у PHONEME_MAP (нуль фолбеків на snd_pop!)
    seen_words = set()
    for w in model["words"]:
        word = w["word"]
        if word in seen_words:
            errors.append(f"Дублікат слова у getAllWordTasks: {word}")
        seen_words.add(word)
        for ch in word:
            if ch not in phonemes:
                errors.append(f"Слово «{word}» містить літеру «{ch}», якої немає в PHONEME_MAP!")
        if w["distractor"] and w["distractor"] not in phonemes:
            errors.append(f"Слово «{word}» має дистрактор «{w['distractor']}», якого немає в PHONEME_MAP!")

    for b in model["balloons"]:
        texts = [b[0], b[2], b[4]]
        if len(set(texts)) != 3:
            errors.append(f"Дублікат варіантів у BalloonTask: {texts}")

    for t in model["trains"]:
        opts = [t[2], t[4], t[6]]
        if len(set(opts)) != 3:
            errors.append(f"Дублікат вагончиків у SyllableTrainTask ({t[8]}): {opts}")
        if t[0] + t[2] != t[8]:
            errors.append(f"Помилка склеювання потяга: {t[0]} + {t[2]} != {t[8]}")

    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description="Перевірка 100% паритету між LevelRepository.java та LevelRepository.ts")
    parser.add_argument("--save-golden", action="store_true", help="Зберегти поточний знімок у tools/golden_baseline_v3.json")
    parser.add_argument("--verify-golden", action="store_true", help="Перевірити точний збіг із tools/golden_baseline_v3.json")
    args = parser.parse_args()

    java_model = parse_java_repository(JAVA_PATH.read_text(encoding="utf-8"))
    ts_model = parse_ts_repository(TS_PATH.read_text(encoding="utf-8"))

    diffs: List[str] = []
    for section in ("vowels", "phonemes", "bridges", "balloons", "trains", "words"):
        if java_model[section] != ts_model[section]:
            diffs.append(
                f"Розбіжність у секції `{section}`:\n"
                f"  Android ({len(java_model[section])}): {json.dumps(java_model[section], ensure_ascii=False)[:300]}\n"
                f"  iPadOS  ({len(ts_model[section])}): {json.dumps(ts_model[section], ensure_ascii=False)[:300]}"
            )

    if diffs:
        print("❌ Виявлено розсинхрон між Android LevelRepository.java та iPadOS LevelRepository.ts:", file=sys.stderr)
        for d in diffs:
            print("  • " + d, file=sys.stderr)
        return 1

    ped_errors = validate_pedagogical_invariants(java_model)
    if ped_errors:
        print("❌ Порушено педагогічні інваріанти Букваря:", file=sys.stderr)
        for e in ped_errors:
            print("  • " + e, file=sys.stderr)
        return 1

    if args.save_golden:
        GOLDEN_PATH.write_text(json.dumps(java_model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"✅ Golden Baseline збережено у {GOLDEN_PATH.relative_to(REPO_ROOT)}!")

    if args.verify_golden:
        if not GOLDEN_PATH.exists():
            print(f"❌ Файл {GOLDEN_PATH} не знайдено!", file=sys.stderr)
            return 1
        golden = json.loads(GOLDEN_PATH.read_text(encoding="utf-8"))
        if java_model != golden:
            print("❌ Поточні репозиторії відрізняються від Golden Baseline v3!", file=sys.stderr)
            return 1
        print("   ✅ Golden Baseline v3: 100.0% байтова відповідність усіх поточних завдань!")

    print(
        f"   ✅ Паритет Android ↔ iPadOS 100%: "
        f"{len(java_model['phonemes'])} фонем, {len(java_model['bridges'])} мостів, "
        f"{len(java_model['balloons'])} кульок, {len(java_model['trains'])} потягів, "
        f"{len(java_model['words'])} слів!"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
