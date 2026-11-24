#!/usr/bin/env python3
"""
Студійний конвеєр озвучки Букваря v4.0 через Gemini 3.8 TTS (голос Тата — `Achird`).

Генерує 7 компактних батчів з `<short pause> <short pause>` (заощаджуючи Free-Tier ліміти та кешуючи кожен батч),
розрізає їх на кристально чисті 44-байтні 24000Hz 16-bit Mono RIFF WAV у `shared-assets/res/raw/` (AGENTS.md Rule 1.1),
експортує `.m4a` для iPadOS та перезбирає iPad PWA:
  • 21 новий відкритий склад v4.0 (`snd_la` .. `snd_nia`)
  • 6 слів v3.6, які раніше мали тимчасовий голос macOS (`word_lev`, `word_kyt`, `word_lys`, `word_rak`, `word_sik`, `word_osa`)
  • 32 нових слова Хвилі 1 v4.0 (`word_nis` .. `word_raketa`)

Запуск:
  GEMINI_API_KEY="..." python3 scripts/generate_achird_v4_voice.py
  python3 scripts/generate_achird_v4_voice.py --dry-run
"""

from __future__ import annotations

import argparse
import base64
import json
import math
import os
import ssl
import struct
import subprocess
import sys
import time
import urllib.error
import urllib.request
import wave
from pathlib import Path
from typing import List, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
RAW_OUT_DIR = REPO_ROOT / "shared-assets" / "res" / "raw"
BRAIN_SCRATCH = Path("/Users/denysch/.gemini/antigravity/brain/69bed2c6-9269-4e2d-85ef-613c269c474e/scratch")
CACHE_DIR = BRAIN_SCRATCH / "achird_v4_uk_batches"
KEY_FILE = BRAIN_SCRATCH / ".gemini_key"

API_BASE = "https://generativelanguage.googleapis.com/v1beta"
PRIMARY_MODEL = "gemini-3.8-flash-tts"
FALLBACK_MODEL = "gemini-3.8-flash-lite-tts"
VOICE_NAME = "Achird"

# Унікальний український фонетичний якір на старті кожного батчу (містить Ї, І, Є),
# щоб мультимовний автодетектор Gemini 3.8 TTS з першої мілісекунди вмикав чисту українську фонетику
# (тверде «РЕ», «НЕ», «МИ», «КИ», глоткове «ГА/ГО», ніколи російське «РЄ» чи «МІ»!).
# Перший сегмент (якір) автоматично відкидається під час нарізки (clips[1:])!
UKRAINIAN_ANCHOR = "Їжачок читає українською"
UK_SYLLABLE_STYLE = (
    "native Ukrainian speaker (uk-UA), crystal-clear Ukrainian Bukvar pronunciation "
    "with hard non-palatalized consonants before Е and И (hard РЕ like ребус, never Russian рє), "
    "warm, gentle, encouraging"
)
UK_WORD_STYLE = (
    "native Ukrainian speaker (uk-UA), authentic Ukrainian pronunciation "
    "with hard consonants before Е and И and soft glottal Г, warm, clear, gentle, smiling"
)
UK_VOWEL_STYLE = (
    "native Ukrainian speaker (uk-UA), warm friendly primary school Bukvar teacher, "
    "pronouncing each standalone Ukrainian vowel clearly and melodically (А, О, У, І, И, Е, Я, Ї)"
)
UK_PHONEME_STYLE = (
    "native Ukrainian speaker (uk-UA), Bukvar phonics teacher, pronouncing ONLY the pure short consonant "
    "phoneme sound (NOT the alphabet letter name: say short 'м' not 'ем', 'с' not 'ес', 'б' not 'бе', "
    "'к' not 'ка', 'р' not 'ер', glottal Ukrainian 'г', hard plosive 'ґ'), crisp, warm, clear"
)

SEP = ". <short pause> <short pause> "

# (batch_id, style, [(clip_id, spoken_uk_text), ...])
ACHIRD_BATCHES: List[Tuple[str, str, List[Tuple[str, str]]]] = [
    (
        "achird_01_syllables_a",
        UK_SYLLABLE_STYLE,
        [
            ("snd_la", "Ла"), ("snd_pa", "Па"), ("snd_ru", "Ру"), ("snd_no", "Но"),
            ("snd_ha", "Га"), ("snd_ho", "Го"), ("snd_ra", "Ра"), ("snd_my", "Ми"),
            ("snd_zi", "Зи"), ("snd_ne", "Не"), ("snd_bo", "Бо"),
        ],
    ),
    (
        "achird_02_syllables_b",
        UK_SYLLABLE_STYLE,
        [
            ("snd_mo", "Мо"), ("snd_re", "Ре"), ("snd_mu", "Му"), ("snd_kha", "Ха"),
            ("snd_za", "За"), ("snd_ky", "Ки"), ("snd_tsia", "Ця"), ("snd_lia", "Ля"),
            ("snd_dy", "Ди"), ("snd_nia", "Ня"),
        ],
    ),
    (
        "achird_03_words_v36",
        UK_WORD_STYLE,
        [
            ("word_lev", "Лев"), ("word_kyt", "Кит"), ("word_lys", "Лис"),
            ("word_rak", "Рак"), ("word_sik", "Сік"), ("word_osa", "Оса"),
        ],
    ),
    (
        "achird_04_words_r1_r2",
        UK_WORD_STYLE,
        [
            ("word_nis", "Ніс"), ("word_rot", "Рот"), ("word_oko", "Око"),
            ("word_sup", "Суп"), ("word_chai", "Чай"), ("word_lid", "Лід"),
            ("word_lialia", "Ляля"), ("word_kytsia", "Киця"), ("word_lapa", "Лапа"), ("word_ruka", "Рука"),
        ],
    ),
    (
        "achird_05_words_r2_r3",
        UK_WORD_STYLE,
        [
            ("word_noha", "Нога"), ("word_koza", "Коза"), ("word_mysha", "Миша"),
            ("word_zyma", "Зима"), ("word_lito", "Літо"), ("word_nebo", "Небо"),
            ("word_more", "Море"), ("word_hora", "Гора"), ("word_mukha", "Муха"), ("word_dynia", "Диня"),
        ],
    ),
    (
        "achird_06_words_r3_r4",
        UK_WORD_STYLE,
        [
            ("word_mylo", "Мило"), ("word_banan", "Банан"), ("word_lymon", "Лимон"),
            ("word_kavun", "Кавун"), ("word_kotyk", "Котик"), ("word_pesyk", "Песик"), ("word_ranok", "Ранок"),
        ],
    ),
    (
        "achird_07_words_r5",
        UK_WORD_STYLE,
        [
            ("word_mashyna", "Машина"), ("word_malyna", "Малина"), ("word_korova", "Корова"),
            ("word_moloko", "Молоко"), ("word_raketa", "Ракета"),
        ],
    ),
    (
        "achird_08_syllables_c",
        UK_SYLLABLE_STYLE,
        [
            ("snd_na", "На"), ("snd_ly", "Ли"), ("snd_shy", "Ши"),
            ("snd_ro", "Ро"), ("snd_ke", "Ке"), ("snd_sa", "Са"),
            ("snd_po", "По"), ("snd_pe", "Пе"), ("snd_ty", "Ти"),
        ],
    ),
    (
        "achird_09_syllables_d",
        UK_SYLLABLE_STYLE,
        [
            ("snd_sy", "Си"), ("snd_vu", "Ву"), ("snd_ki", "Кі"),
            ("snd_le", "Ле"), ("snd_zhu", "Жу"), ("snd_me", "Ме"),
            ("snd_ni", "Ні"), ("snd_si", "Сі"), ("snd_cha", "Ча"),
        ],
    ),
    (
        "achird_10_vowels",
        UK_VOWEL_STYLE,
        [
            ("snd_a", "А"), ("snd_o", "О"), ("snd_u", "У"), ("snd_i", "І"),
            ("snd_y", "И"), ("snd_e", "Е"), ("snd_ya", "Я"), ("snd_yi", "Ї"),
        ],
    ),
    (
        "achird_11_consonants_a",
        UK_PHONEME_STYLE,
        [
            ("snd_m", "Ммм"), ("snd_n", "Ннн"), ("snd_l", "Ллл"), ("snd_r", "Ррр"),
            ("snd_v", "Ввв"), ("snd_s", "Ссс"), ("snd_z", "Ззз"), ("snd_sh", "Шшш"),
            ("snd_zh", "Жжж"), ("snd_kh", "Ххх"),
        ],
    ),
    (
        "achird_12_consonants_b",
        UK_PHONEME_STYLE,
        [
            ("snd_b", "Б"), ("snd_p", "П"), ("snd_d", "Д"), ("snd_t", "Т"),
            ("snd_k", "К"), ("snd_h", "Г"), ("snd_g_hard", "Ґ"), ("snd_ch", "Ч"),
            ("snd_ts", "Ц"), ("snd_j", "Й"),
        ],
    ),
]


def resolve_api_key() -> str:
    env_key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
    if env_key:
        return env_key.strip()
    if KEY_FILE.exists():
        val = KEY_FILE.read_text(encoding="utf-8").strip()
        if val:
            return val
    raise RuntimeError(
        "Не знайдено GEMINI_API_KEY! Передайте змінну середовища:\n"
        '  GEMINI_API_KEY="ваш_ключ" python3 scripts/generate_achird_v4_voice.py'
    )


def fetch_tts_wav(api_key: str, style: str, prompt_text: str) -> bytes:
    model = PRIMARY_MODEL
    headers = {
        "x-goog-api-key": api_key,
        "Api-Revision": "2026-05-20",
        "Content-Type": "application/json",
    }
    for attempt in range(4):
        payload = {
            "model": model,
            "store": False,
            "input": [
                {
                    "type": "user_input",
                    "content": [
                        {
                            "type": "text",
                            "text": prompt_text,
                            "annotations": [{"type": "speech_metadata", "style": style}],
                        }
                    ],
                }
            ],
            "response_format": {"type": "audio"},
            "generation_config": {"speech_config": [{"voice": VOICE_NAME}]},
        }
        req = urllib.request.Request(
            f"{API_BASE}/interactions",
            data=json.dumps(payload).encode("utf-8"),
            headers=headers,
            method="POST",
        )
        try:
            ssl_ctx = ssl.create_default_context(cafile="/etc/ssl/cert.pem") if os.path.exists("/etc/ssl/cert.pem") else ssl.create_default_context()
            with urllib.request.urlopen(req, timeout=90, context=ssl_ctx) as resp:
                body = json.loads(resp.read().decode("utf-8"))
                for step in reversed(body.get("steps", [])):
                    if step.get("type") == "model_output":
                        for item in reversed(step.get("content", [])):
                            if item.get("type") == "audio" and item.get("data"):
                                return base64.b64decode(item["data"])
                raise RuntimeError(f"Аудіо відсутнє у відповіді API: {list(body.keys())}")
        except urllib.error.HTTPError as e:
            err = e.read().decode("utf-8", errors="replace")
            if e.code == 429 and "requests per day" in err and model == PRIMARY_MODEL:
                print(f"   ℹ️ Перемикання з {PRIMARY_MODEL} на {FALLBACK_MODEL} (денний ліміт Free-Tier)...")
                model = FALLBACK_MODEL
                time.sleep(3)
                continue
            if e.code == 429 and attempt < 3:
                wait_s = 18 * (attempt + 1)
                print(f"   ⏳ Пауза {wait_s}с для дотримання Free-Tier RPM...")
                time.sleep(wait_s)
                continue
            raise RuntimeError(f"Gemini TTS HTTP {e.code}: {err[:300]}") from e
    raise RuntimeError("Вичерпано спроби звернення до Gemini TTS API")


def read_wav_mono(path: Path) -> Tuple[int, List[float]]:
    with wave.open(str(path), "rb") as wf:
        sr = wf.getframerate()
        ch = wf.getnchannels()
        n = wf.getnframes()
        ints = struct.unpack(f"<{n * ch}h", wf.readframes(n))
        if ch == 1:
            samples = [x / 32768.0 for x in ints]
        else:
            samples = [ints[i] / 32768.0 for i in range(0, len(ints), ch)]
    return sr, samples


def apply_fades(samples: List[float], sr: int, fade_in_ms: float = 14.0, fade_out_ms: float = 35.0) -> List[float]:
    n = len(samples)
    if n == 0:
        return samples
    fi = min(n // 3, int(sr * fade_in_ms / 1000.0))
    fo = min(n // 3, int(sr * fade_out_ms / 1000.0))
    out = list(samples)
    for i in range(fi):
        out[i] *= i / max(1, fi)
    for i in range(fo):
        out[n - 1 - i] *= i / max(1, fo)
    return out


def gentle_trim_island(samples: List[float], sr: int) -> List[float]:
    win = sr // 100
    if len(samples) <= win * 2:
        return samples
    rms_vals = [
        math.sqrt(sum(x * x for x in samples[i : i + win]) / win)
        for i in range(0, len(samples) - win, win)
    ]
    peak_rms = max(rms_vals, default=0.0)
    thresh = max(0.0035, peak_rms * 0.025)
    active = [idx * win for idx, r in enumerate(rms_vals) if r > thresh]
    if not active:
        return samples
    s = max(0, active[0] - int(sr * 0.055))
    e = min(len(samples), active[-1] + win + int(sr * 0.180))
    return apply_fades(samples[s:e], sr, fade_in_ms=14.0, fade_out_ms=45.0)


def split_into_k_clips(samples: List[float], sr: int, k: int, batch_name: str) -> List[List[float]]:
    if k == 1:
        return [gentle_trim_island(samples, sr)]

    win = sr // 100
    rms = [
        math.sqrt(sum(x * x for x in samples[i : i + win]) / win)
        for i in range(0, len(samples) - win, win)
    ]
    voiced = [idx for idx, r in enumerate(rms) if r >= 0.012]
    if not voiced:
        raise RuntimeError(f"Батч {batch_name} порожній (тиша)!")

    first_v, last_v = voiced[0], voiced[-1]
    for min_canyon_frames in (55, 35, 22):
        canyons = []
        in_quiet = False
        q_start = first_v
        for idx in range(first_v, last_v + 1):
            if rms[idx] < 0.012:
                if not in_quiet:
                    in_quiet = True
                    q_start = idx
            else:
                if in_quiet:
                    q_len = idx - q_start
                    if q_len >= min_canyon_frames:
                        canyons.append((q_len, q_start, idx))
                    in_quiet = False
        if len(canyons) >= k - 1:
            chosen = sorted(canyons, key=lambda x: x[0], reverse=True)[: k - 1]
            chosen.sort(key=lambda x: x[1])
            cuts = [0] + [((qs + qe) // 2) * win for _, qs, qe in chosen] + [len(samples)]
            return [gentle_trim_island(samples[cuts[i] : cuts[i + 1]], sr) for i in range(k)]

    raise RuntimeError(f"Не вдалося знайти {k - 1} пауз у батчі {batch_name}")


def write_canonical_wav(out_path: Path, samples: List[float], sr: int, target_peak: float = 0.88) -> int:
    peak = max((abs(x) for x in samples), default=0.0)
    if peak < 1e-4:
        raise RuntimeError(f"Занадто тихий кліп: {out_path}")
    scale = target_peak / peak
    pcm_ints = [max(-32767, min(32767, int(round(s * scale * 32767.0)))) for s in samples]
    data_bytes = struct.pack(f"<{len(pcm_ints)}h", *pcm_ints)
    header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF",
        36 + len(data_bytes),
        b"WAVE",
        b"fmt ",
        16,
        1,
        1,
        sr,
        sr * 2,
        2,
        16,
        b"data",
        len(data_bytes),
    )
    out_path.write_bytes(header + data_bytes)
    return int(len(samples) * 1000 / sr)


def main() -> int:
    parser = argparse.ArgumentParser(description="Генерація студійної озвучки Achird (Gemini 3.8 TTS) для v4.0")
    parser.add_argument("--dry-run", action="store_true", help="Показати план 7 батчів без мережевих запитів")
    parser.add_argument("--fetch-only", action="store_true", help="Лише завантажити 7 батчів із Gemini TTS API у кеш")
    parser.add_argument("--split-only", action="store_true", help="Лише нарізати закешовані батчі та зібрати асети (офлайн)")
    args = parser.parse_args()

    total_clips = sum(len(items) for _, _, items in ACHIRD_BATCHES)
    if args.dry_run:
        print(f"🎙️ План озвучки голосом `{VOICE_NAME}` ({PRIMARY_MODEL}): {len(ACHIRD_BATCHES)} батчів ➔ {total_clips} кліпів:")
        for b_id, style, items in ACHIRD_BATCHES:
            preview = SEP.join(txt for _, txt in items) + "."
            print(f"  • {b_id} ({len(items)} шт., style='{style}'):\n    \"{preview}\"")
        return 0

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    RAW_OUT_DIR.mkdir(parents=True, exist_ok=True)

    if not args.split_only:
        api_key = resolve_api_key()
        calls_made = 0
        for b_id, style, items in ACHIRD_BATCHES:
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
        if args.fetch_only:
            print(f"✅ Усі {len(ACHIRD_BATCHES)} україномовних батчів `{VOICE_NAME}` завантажено у кеш!")
            return 0

    written = 0
    for b_id, _style, items in ACHIRD_BATCHES:
        batch_wav = CACHE_DIR / f"{b_id}.wav"
        if not batch_wav.exists():
            raise RuntimeError(f"Відсутній батч у кеші: {batch_wav}")
        sr, samples = read_wav_mono(batch_wav)
        # Нарізаємо (1 якір + N елементів) та відкидаємо 0-й якірний сегмент «Їжачок читає українською»!
        all_clips = split_into_k_clips(samples, sr, len(items) + 1, b_id)
        clips = all_clips[1:]
        for (cid, _txt), clip_samples in zip(items, clips):
            write_canonical_wav(RAW_OUT_DIR / f"{cid}.wav", clip_samples, sr, target_peak=0.88)
            written += 1

    print(f"✅ Успішно згенеровано та змастерено {written} кліпів голосом `{VOICE_NAME}` у shared-assets/res/raw/!")
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "export_assets_for_ios.py")], check=True)
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "build_ipad_pwa.py")], check=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
