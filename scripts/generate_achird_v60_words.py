#!/usr/bin/env python3
"""
Студійний конвеєр озвучки v6.0 («Лапо-Місія») через Gemini 3.8 TTS (голос `Achird`):
  • 7 нових складів: БИ (snd_by), ЧО (snd_cho), ПУ (snd_pu), ГУ (snd_hu), БІ (snd_bi), ЗЕ (snd_ze), БРА (snd_bra)
  • 11 нових слів: СОМ, ПОНІ, ЛАМА, ПУМА, ВОВК, БИЧОК, КАЧКА, ГУСКА, БІЛКА, ЗЕБРА, БРАТИК

Генерує 3 компактні батчі з українським фонетичним якорем (`UKRAINIAN_ANCHOR`),
нарізає у 44-байтні 24000Hz 16-bit Mono RIFF WAV виключно у `shared-assets/res/raw/`.

Запуск:
  GEMINI_API_KEY="..." python3 scripts/generate_achird_v60_words.py
  python3 scripts/generate_achird_v60_words.py --dry-run
"""

from __future__ import annotations

import argparse
import os
import sys
import time
import wave
from pathlib import Path
from typing import List, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from generate_achird_v4_voice import (  # noqa: E402
    PRIMARY_MODEL,
    RAW_OUT_DIR,
    SEP,
    UK_SYLLABLE_STYLE,
    UK_WORD_STYLE,
    UKRAINIAN_ANCHOR,
    VOICE_NAME,
    fetch_tts_wav,
    read_wav_mono,
    resolve_api_key,
    split_into_k_clips,
    write_canonical_wav,
)

BRAIN_SCRATCH = Path(os.environ.get("PAWREADING_SCRATCH_DIR", "/tmp/pawreading_scratch"))
CACHE_DIR = BRAIN_SCRATCH / "achird_v60_uk_batches"

V60_BATCHES: List[Tuple[str, str, List[Tuple[str, str]]]] = [
    (
        "achird_v60_01_syllables",
        UK_SYLLABLE_STYLE,
        [
            ("snd_by", "Би"),
            ("snd_cho", "Чо"),
            ("snd_pu", "Пу"),
            ("snd_hu", "Гу"),
            ("snd_bi", "Бі"),
            ("snd_ze", "Зе"),
            ("snd_bra", "Бра"),
        ],
    ),
    (
        "achird_v60_02_words_a",
        UK_WORD_STYLE,
        [
            ("word_som", "Сом"),
            ("word_poni", "Поні"),
            ("word_lama", "Лама"),
            ("word_puma", "Пума"),
            ("word_vovk", "Вовк"),
            ("word_bychok", "Бичок"),
        ],
    ),
    (
        "achird_v60_03_words_b",
        UK_WORD_STYLE,
        [
            ("word_kachka", "Качка"),
            ("word_huska", "Гуска"),
            ("word_bilka", "Білка"),
            ("word_zebra", "Зебра"),
            ("word_bratyk", "Братик"),
        ],
    ),
]


def main() -> int:
    parser = argparse.ArgumentParser(description="Генерація студійної озвучки Achird для v6.0 (11 слів + 7 складів)")
    parser.add_argument("--dry-run", action="store_true", help="Показати план батчів без мережевих запитів")
    parser.add_argument("--split-only", action="store_true", help="Лише нарізати закешовані батчі у shared-assets/res/raw/")
    args = parser.parse_args()

    total_clips = sum(len(items) for _, _, items in V60_BATCHES)
    if args.dry_run:
        print(f"🎙️ План озвучки v6.0 (`{VOICE_NAME}`, {PRIMARY_MODEL}): {len(V60_BATCHES)} батчів ➔ {total_clips} кліпів:")
        for b_id, style, items in V60_BATCHES:
            preview = SEP.join(txt for _, txt in items) + "."
            print(f"  • {b_id} ({len(items)} шт.): \"{preview}\"")
        return 0

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    RAW_OUT_DIR.mkdir(parents=True, exist_ok=True)

    if not args.split_only:
        api_key = resolve_api_key()
        calls_made = 0
        for b_id, style, items in V60_BATCHES:
            batch_wav = CACHE_DIR / f"{b_id}.wav"
            prompt_text = SEP.join([UKRAINIAN_ANCHOR] + [txt for _, txt in items]) + "."
            if not batch_wav.exists() or batch_wav.stat().st_size < 4000:
                if calls_made > 0:
                    time.sleep(6)
                print(f"🎙️ Запит до Gemini TTS ({VOICE_NAME}, uk-UA anchor): {b_id} ({len(items)} елементів)...", flush=True)
                wav_bytes = fetch_tts_wav(api_key, style, prompt_text)
                batch_wav.write_bytes(wav_bytes)
                calls_made += 1
            else:
                print(f"📦 З кешу: {b_id}.wav", flush=True)

    written = 0
    for b_id, _style, items in V60_BATCHES:
        batch_wav = CACHE_DIR / f"{b_id}.wav"
        if not batch_wav.exists():
            raise RuntimeError(f"Відсутній батч у кеші: {batch_wav}")
        sr, samples = read_wav_mono(batch_wav)
        if sr != 24000:
            raise RuntimeError(f"Очікувалась частота 24000Hz для {b_id}, отримано {sr}Hz")
        all_clips = split_into_k_clips(samples, sr, len(items) + 1, b_id)
        clips = all_clips[1:]
        for (cid, txt), clip_samples in zip(items, clips):
            out_path = RAW_OUT_DIR / f"{cid}.wav"
            dur_ms = write_canonical_wav(out_path, clip_samples, sr, target_peak=0.88)
            with wave.open(str(out_path), "rb") as wf:
                assert wf.getframerate() == 24000 and wf.getnchannels() == 1 and wf.getsampwidth() == 2
            print(f"   ✅ {cid}.wav («{txt}») — {dur_ms} мс, 24000Hz 16-bit Mono", flush=True)
            written += 1

    print(f"✅ Успішно згенеровано та змастерено {written} кліпів v6.0 у shared-assets/res/raw/!")
    return 0


if __name__ == "__main__":
    sys.exit(main())
