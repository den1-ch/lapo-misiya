#!/usr/bin/env python3
"""
Генерує канонічні 44-байтні 24000Hz 16-bit Mono RIFF WAV файли для пакету Букваря v4.0
ВИКЛЮЧНО у `shared-assets/res/raw/` (відповідно до AGENTS.md Rule 1.1):
  • +5 нових чистих приголосних фонем (`snd_h`, `snd_kh`, `snd_ch`, `snd_j`, `snd_ts`)
  • +21 нових відкритих складів для Містка, Кульок та Потяга
  • +32 нових слова Хвилі 1 (Раунди 1–5)
"""

from __future__ import annotations

import math
import struct
import subprocess
import tempfile
import wave
from pathlib import Path
from typing import List, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
RAW_OUT_DIR = REPO_ROOT / "shared-assets" / "res" / "raw"
TARGET_SR = 24000

PHONEMES_V4: List[Tuple[str, str, int, float]] = [
    # (clip_id, tts_text, rate, max_dur_sec)
    ("snd_h", "г", 190, 0.24),
    ("snd_kh", "х", 190, 0.24),
    ("snd_ch", "ч", 195, 0.24),
    ("snd_j", "й", 195, 0.22),
    ("snd_ts", "ц", 195, 0.24),
]

SYLLABLES_V4: List[Tuple[str, str]] = [
    ("snd_la", "ла"),
    ("snd_pa", "па"),
    ("snd_ru", "ру"),
    ("snd_no", "но"),
    ("snd_ha", "га"),
    ("snd_ho", "го"),
    ("snd_ra", "ра"),
    ("snd_my", "ми"),
    ("snd_zi", "зи"),
    ("snd_ne", "не"),
    ("snd_bo", "бо"),
    ("snd_mo", "мо"),
    ("snd_re", "ре"),
    ("snd_mu", "му"),
    ("snd_kha", "ха"),
    ("snd_za", "за"),
    ("snd_ky", "ки"),
    ("snd_tsia", "ця"),
    ("snd_lia", "ля"),
    ("snd_dy", "ди"),
    ("snd_nia", "ня"),
]

WORDS_V4: List[Tuple[str, str]] = [
    # Раунд 1 (+6)
    ("word_nis", "ніс"),
    ("word_rot", "рот"),
    ("word_oko", "око"),
    ("word_sup", "суп"),
    ("word_chai", "чай"),
    ("word_lid", "лід"),
    # Раунд 2 (+7)
    ("word_lialia", "ляля"),
    ("word_kytsia", "киця"),
    ("word_lapa", "лапа"),
    ("word_ruka", "рука"),
    ("word_noha", "нога"),
    ("word_koza", "коза"),
    ("word_mysha", "миша"),
    # Раунд 3 (+8)
    ("word_zyma", "зима"),
    ("word_lito", "літо"),
    ("word_nebo", "небо"),
    ("word_more", "море"),
    ("word_hora", "гора"),
    ("word_mukha", "муха"),
    ("word_dynia", "диня"),
    ("word_mylo", "мило"),
    # Раунд 4 (+6)
    ("word_banan", "банан"),
    ("word_lymon", "лимон"),
    ("word_kavun", "кавун"),
    ("word_kotyk", "котик"),
    ("word_pesyk", "песик"),
    ("word_ranok", "ранок"),
    # Раунд 5 (+5)
    ("word_mashyna", "машина"),
    ("word_malyna", "малина"),
    ("word_korova", "корова"),
    ("word_moloko", "молоко"),
    ("word_raketa", "ракета"),
]


def write_canonical_riff_wav(out_path: Path, samples: List[int], sr: int = TARGET_SR) -> None:
    data_bytes = struct.pack(f"<{len(samples)}h", *samples)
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


def synth_clip(text: str, rate: int = 175, max_dur_sec: float = 1.6, target_peak: int = 27000) -> List[int]:
    with tempfile.TemporaryDirectory() as td:
        aiff_p = Path(td) / "t.aiff"
        wav_p = Path(td) / "t.wav"
        subprocess.run(["say", "-v", "Lesya", "-r", str(rate), "-o", str(aiff_p), text], check=True)
        subprocess.run(
            ["afconvert", "-f", "WAVE", "-d", f"LEI16@{TARGET_SR}", "-c", "1", str(aiff_p), str(wav_p)],
            check=True,
        )
        with wave.open(str(wav_p), "rb") as wf:
            n = wf.getnframes()
            samples = list(struct.unpack(f"<{n}h", wf.readframes(n)))

    threshold = 360
    start_idx = 0
    for i, s in enumerate(samples):
        if abs(s) > threshold:
            start_idx = max(0, i - 360)
            break

    end_idx = len(samples)
    for i in range(len(samples) - 1, -1, -1):
        if abs(samples[i]) > threshold:
            end_idx = min(len(samples), i + 600)
            break

    trimmed = samples[start_idx:end_idx]
    max_samples = int(max_dur_sec * TARGET_SR)
    if len(trimmed) > max_samples:
        trimmed = trimmed[:max_samples]

    if not trimmed:
        trimmed = [0] * int(0.18 * TARGET_SR)

    peak = max(abs(x) for x in trimmed) or 1
    gain = min(target_peak / peak, 10.0)
    out = [max(-32767, min(32767, int(x * gain))) for x in trimmed]

    fade_n = min(int(0.012 * TARGET_SR), len(out) // 3)
    for i in range(fade_n):
        w = 0.5 * (1.0 - math.cos(math.pi * i / max(1, fade_n)))
        out[i] = int(out[i] * w)
        out[-1 - i] = int(out[-1 - i] * w)

    return out


def main() -> None:
    RAW_OUT_DIR.mkdir(parents=True, exist_ok=True)
    created = 0

    for cid, text, rate, max_sec in PHONEMES_V4:
        clip = synth_clip(text, rate=rate, max_dur_sec=max_sec, target_peak=21000)
        write_canonical_riff_wav(RAW_OUT_DIR / f"{cid}.wav", clip)
        created += 1

    for cid, text in SYLLABLES_V4:
        clip = synth_clip(text, rate=172, max_dur_sec=0.85, target_peak=26500)
        write_canonical_riff_wav(RAW_OUT_DIR / f"{cid}.wav", clip)
        created += 1

    for cid, text in WORDS_V4:
        clip = synth_clip(text, rate=170, max_dur_sec=1.5, target_peak=27200)
        write_canonical_riff_wav(RAW_OUT_DIR / f"{cid}.wav", clip)
        created += 1

    print(f"✅ Згенеровано {created} канонічних 24kHz WAV файлів Букваря v4.0 у shared-assets/res/raw/!")


if __name__ == "__main__":
    main()
