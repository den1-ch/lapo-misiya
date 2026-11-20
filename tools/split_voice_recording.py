#!/usr/bin/env python3
"""
Автоматична нарізка та студійний мастеринг єдиного голосового запису для «Лапо-Місії» (Android + iPadOS).

Приймає 1 аудіофайл будь-якого формату (`.m4a` з Диктофона iPhone/iPad/Mac, `.wav`, `.mp3`, `.caf`),
знаходить паузи тиші (1.2–2 с) між 75 елементами за списком суфлера, зберігаючи внутрішні мікропаузи
всередині слів («ТА-ТО», «ПО-ЇЗД», «О-СА»), нормалізує гучність, додає плавні 8 мс fade-in/out проти клацань,
записує канонічні 44-байтні 24000Hz 16-bit Mono WAV у `shared-assets/res/raw/`, автоматично будує ритмічні
лупи для проривних приголосних (`snd_b_loop`, `snd_d_loop`, `snd_k_loop`, `snd_t_loop`) та оновлює збірку iPad!

Використання:
  python3 tools/split_voice_recording.py /шлях/до/запису.m4a            # Нарізка у shared-assets/res/raw/
  python3 tools/split_voice_recording.py /шлях/до/запису.m4a --dry-run  # Перевірка знайдених сегментів без перезапису
  python3 tools/split_voice_recording.py --self-test                    # Автотест алгоритму на синтетичному файлі з 75 сегментів
"""

from __future__ import annotations

import argparse
import math
import os
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path
from typing import List, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
SHARED_RAW_DIR = REPO_ROOT / "shared-assets" / "res" / "raw"
TARGET_SR = 24000

# Точний порядок із 75 пунктів у суфлері (voice_recording_script.md)
RECORDING_SEQUENCE: List[Tuple[str, str]] = [
    # Блок 1А: Голосні та йотовані (8)
    ("snd_a", "А"),
    ("snd_o", "О"),
    ("snd_u", "У"),
    ("snd_i", "І"),
    ("snd_y", "И"),
    ("snd_e", "Е"),
    ("snd_yi", "Ї"),
    ("snd_ya", "Я"),
    # Блок 1Б: Приголосні — чисті короткі фонеми (15)
    ("snd_m", "М"),
    ("snd_b", "Б"),
    ("snd_d", "Д"),
    ("snd_k", "К"),
    ("snd_t", "Т"),
    ("snd_p", "П"),
    ("snd_s", "С"),
    ("snd_z", "З"),
    ("snd_l", "Л"),
    ("snd_r", "Р"),
    ("snd_v", "В"),
    ("snd_n", "Н"),
    ("snd_zh", "Ж"),
    ("snd_sh", "Ш"),
    ("snd_g_hard", "Ґ"),
    # Блок 2: Протяжні звуки для «Містка складів» ~1.5 с (4)
    ("snd_m_loop", "М-м-м-м..."),
    ("snd_s_loop", "С-с-с-с..."),
    ("snd_r_loop", "Р-р-р-р..."),
    ("snd_l_loop", "Л-л-л-л..."),
    # Блок 3: Відкриті склади (20)
    ("snd_ma", "МА"),
    ("snd_ba", "БА"),
    ("snd_da", "ДА"),
    ("snd_ta", "ТА"),
    ("snd_ka", "КА"),
    ("snd_va", "ВА"),
    ("snd_zha", "ЖА"),
    ("snd_sha", "ША"),
    ("snd_ga", "ҐА"),
    ("snd_ko", "КО"),
    ("snd_to", "ТО"),
    ("snd_do", "ДО"),
    ("snd_so", "СО"),
    ("snd_vo", "ВО"),
    ("snd_lo", "ЛО"),
    ("snd_su", "СУ"),
    ("snd_ri", "РІ"),
    ("snd_ry", "РИ"),
    ("snd_li", "ЛІ"),
    ("snd_di", "ДІ"),
    # Блок 4: Слова гри (28)
    ("word_kit", "Кіт"),
    ("word_pes", "Пес"),
    ("word_lev", "Лев"),
    ("word_kyt", "Кит"),
    ("word_lys", "Лис"),
    ("word_rak", "Рак"),
    ("word_sik", "Сік"),
    ("word_osa", "Оса"),
    ("word_mak", "Мак"),
    ("word_dim", "Дім"),
    ("word_zhuk", "Жук"),
    ("word_syr", "Сир"),
    ("word_med", "Мед"),
    ("word_lis", "Ліс"),
    ("word_mama", "Мама"),
    ("word_tato", "Тато"),
    ("word_baba", "Баба"),
    ("word_dido", "Дідо"),
    ("word_kasha", "Каша"),
    ("word_ryba", "Риба"),
    ("word_sova", "Сова"),
    ("word_zhaba", "Жаба"),
    ("word_voda", "Вода"),
    ("word_kolo", "Коло"),
    ("word_yizhak", "Їжак"),
    ("word_poyizd", "Поїзд"),
    ("word_gava", "Ґава"),
    ("word_yama", "Яма"),
]

# Додатковий пакет розширення Букваря v4.0 (--append-pack v4: 58 елементів = 5 фонем + 21 склад + 32 слова)
PACK_V4_SEQUENCE: List[Tuple[str, str]] = [
    ("snd_h", "Г"), ("snd_kh", "Х"), ("snd_ch", "Ч"), ("snd_j", "Й"), ("snd_ts", "Ц"),
    ("snd_la", "ЛА"), ("snd_pa", "ПА"), ("snd_ru", "РУ"), ("snd_no", "НО"),
    ("snd_ha", "ГА"), ("snd_ho", "ГО"), ("snd_ra", "РА"), ("snd_my", "МИ"),
    ("snd_zi", "ЗИ"), ("snd_ne", "НЕ"), ("snd_bo", "БО"), ("snd_mo", "МО"),
    ("snd_re", "РЕ"), ("snd_mu", "МУ"), ("snd_kha", "ХА"), ("snd_za", "ЗА"),
    ("snd_ky", "КИ"), ("snd_tsia", "ЦЯ"), ("snd_lia", "ЛЯ"), ("snd_dy", "ДИ"), ("snd_nia", "НЯ"),
    ("word_nis", "Ніс"), ("word_rot", "Рот"), ("word_oko", "Око"),
    ("word_sup", "Суп"), ("word_chai", "Чай"), ("word_lid", "Лід"),
    ("word_lialia", "Ляля"), ("word_kytsia", "Киця"), ("word_lapa", "Лапа"),
    ("word_ruka", "Рука"), ("word_noha", "Нога"), ("word_koza", "Коза"), ("word_mysha", "Миша"),
    ("word_zyma", "Зима"), ("word_lito", "Літо"), ("word_nebo", "Небо"), ("word_more", "Море"),
    ("word_hora", "Гора"), ("word_mukha", "Муха"), ("word_dynia", "Диня"), ("word_mylo", "Мило"),
    ("word_banan", "Банан"), ("word_lymon", "Лимон"), ("word_kavun", "Кавун"),
    ("word_kotyk", "Котик"), ("word_pesyk", "Песик"), ("word_ranok", "Ранок"),
    ("word_mashyna", "Машина"), ("word_malyna", "Малина"), ("word_korova", "Корова"),
    ("word_moloko", "Молоко"), ("word_raketa", "Ракета"),
]

# Проривні глухі приголосні — нормалізуємо трохи м'якше, щоб не піднімати кімнатний шум
SOFT_VOICELESS_IDS = {"snd_k", "snd_t", "snd_p", "snd_s", "snd_sh", "snd_kh", "snd_ch", "snd_ts"}

# Автоматичні ритмічні лупи для проривних приголосних на «Містку складів»
PLOSIVE_AUTO_LOOPS = {
    "snd_b_loop": "snd_b",
    "snd_d_loop": "snd_d",
    "snd_k_loop": "snd_k",
    "snd_t_loop": "snd_t",
}


def decode_to_mono_24k(input_path: Path) -> List[float]:
    """Конвертує .m4a / .mp3 / .wav / .caf через системний macOS afconvert у 24000Hz 16-bit Mono."""
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        tmp_wav = Path(tmp.name)
    try:
        subprocess.run(
            [
                "afconvert",
                "-f",
                "WAVE",
                "-d",
                f"LEI16@{TARGET_SR}",
                "-c",
                "1",
                str(input_path),
                str(tmp_wav),
            ],
            check=True,
        )
        with wave.open(str(tmp_wav), "rb") as wf:
            n = wf.getnframes()
            raw = wf.readframes(n)
            ints = struct.unpack(f"<{n}h", raw)
            # Видаляємо постійну складову (DC offset)
            mean_val = sum(ints) / max(1, n)
            return [(x - mean_val) / 32768.0 for x in ints]
    finally:
        if tmp_wav.exists():
            tmp_wav.unlink()


def write_canonical_riff_wav(out_path: Path, samples: List[float], sr: int = TARGET_SR) -> None:
    """Записує канонічний 44-байтний RIFF PCM WAV (потрібний для Android AudioSequencer)."""
    out_path.parent.mkdir(parents=True, exist_ok=True)
    pcm_ints = [max(-32767, min(32767, int(round(s * 32767.0)))) for s in samples]
    data_bytes = struct.pack(f"<{len(pcm_ints)}h", *pcm_ints)
    byte_rate = sr * 2
    header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF",
        36 + len(data_bytes),
        b"WAVE",
        b"fmt ",
        16,
        1,  # PCM
        1,  # Mono
        sr,
        byte_rate,
        2,  # block align
        16,  # bits per sample
        b"data",
        len(data_bytes),
    )
    out_path.write_bytes(header + data_bytes)


def detect_segments(
    samples: List[float],
    sr: int = TARGET_SR,
    expected_count: int = len(RECORDING_SEQUENCE),
) -> List[Tuple[int, int]]:
    """
    Адаптивно знаходить голосові сегменти у записі, підбираючи поріг тиші й вікно склеювання
    мікропауз всередині слів (наприклад, перед глухими Т/К у «ТА-ТО», «ПО-ЇЗД», «О-СА»).
    """
    frame_ms = 10
    frame_len = (sr * frame_ms) // 1000
    n_frames = len(samples) // frame_len
    if n_frames == 0:
        return []

    rms = []
    for i in range(n_frames):
        chunk = samples[i * frame_len : (i + 1) * frame_len]
        rms.append(math.sqrt(sum(x * x for x in chunk) / frame_len))

    sorted_rms = sorted(rms)
    noise_floor = sorted_rms[int(0.20 * len(sorted_rms))]
    speech_p90 = sorted_rms[int(0.90 * len(sorted_rms))]

    def run_pass(thresh: float, merge_gap_ms: int, min_dur_ms: int) -> List[Tuple[int, int]]:
        active = [r >= thresh for r in rms]
        raw_spans: List[Tuple[int, int]] = []
        i = 0
        while i < n_frames:
            if active[i]:
                j = i + 1
                while j < n_frames and active[j]:
                    j += 1
                raw_spans.append((i, j))
                i = j
            else:
                i += 1

        # Склеюємо внутрішні мікропаузи всередині одного слова (< merge_gap_ms)
        merge_frames = merge_gap_ms // frame_ms
        merged: List[Tuple[int, int]] = []
        for s, e in raw_spans:
            if merged and (s - merged[-1][1]) <= merge_frames:
                merged[-1] = (merged[-1][0], e)
            else:
                merged.append((s, e))

        # Відсіюємо випадкові мікроклацання коротші за min_dur_ms
        min_frames = max(2, min_dur_ms // frame_ms)
        filtered = [(s * frame_len, e * frame_len) for s, e in merged if (e - s) >= min_frames]
        return filtered

    best_segments: List[Tuple[int, int]] = []
    best_diff = 10**9

    # Перебираємо сітку порогів та вікон склеювання для точного влучання в expected_count
    base_thresh = max(noise_floor * 3.0, 0.004)
    for mult in (0.7, 0.85, 1.0, 1.2, 1.45, 1.75, 2.1, 2.5):
        thresh = min(base_thresh * mult, speech_p90 * 0.35)
        for merge_ms in (450, 380, 520, 320, 600):
            for min_ms in (45, 35, 65):
                segs = run_pass(thresh, merge_ms, min_ms)
                diff = abs(len(segs) - expected_count)
                if diff < best_diff:
                    best_diff = diff
                    best_segments = segs
                    if diff == 0:
                        return best_segments

    return best_segments


def master_clip(
    samples: List[float],
    start: int,
    end: int,
    clip_id: str,
    sr: int = TARGET_SR,
) -> List[float]:
    """Додає природний pre/post-roll, плавний 8мс fade-in/out та нормалізує гучність."""
    pre = int(0.025 * sr)   # 25 ms pre-roll
    post = int(0.045 * sr)  # 45 ms post-roll
    s = max(0, start - pre)
    e = min(len(samples), end + post)
    clip = list(samples[s:e])
    if not clip:
        return [0.0] * int(0.15 * sr)

    peak = max(abs(x) for x in clip)
    target_peak = 0.62 if clip_id in SOFT_VOICELESS_IDS else 0.84
    if peak > 1e-4:
        gain = min(target_peak / peak, 14.0)  # Обмежуємо макс. підсилення, щоб не витягувати шум
        clip = [max(-0.98, min(0.98, x * gain)) for x in clip]

    fade_n = min(int(0.008 * sr), len(clip) // 4)
    for i in range(fade_n):
        w = 0.5 * (1.0 - math.cos(math.pi * i / max(1, fade_n)))
        clip[i] *= w
        clip[-1 - i] *= w

    return clip


def build_plosive_loop(single_clip: List[float], sr: int = TARGET_SR) -> List[float]:
    """Будує м'який ритмічний 1.32-секундний луп із записаної короткої проривної фонеми (Б/Д/К/Т)."""
    pulse_max = int(0.16 * sr)
    pulse = [x * 0.65 for x in single_clip[:pulse_max]]
    fade_out = min(int(0.025 * sr), len(pulse) // 2)
    for i in range(fade_out):
        pulse[-1 - i] *= i / max(1, fade_out)

    step = int(0.22 * sr)  # 6 м'яких імпульсів за 1.32 секунди
    total = step * 6
    out = [0.0] * total
    for k in range(6):
        offset = k * step
        for j, val in enumerate(pulse):
            if offset + j < total:
                out[offset + j] += val
    return out


def run_self_test() -> int:
    """Перевіряє точність нарізки на синтетичному записі з 75 сегментів (включно з двоскладовими словами)."""
    sr = TARGET_SR
    full: List[float] = [0.0] * int(0.8 * sr)
    for idx, (cid, label) in enumerate(RECORDING_SEQUENCE):
        dur = 1.4 if cid.endswith("_loop") else (0.14 if cid in SOFT_VOICELESS_IDS else 0.42)
        amp = 0.12 if cid in SOFT_VOICELESS_IDS else 0.55
        n = int(dur * sr)
        seg = [amp * math.sin(2.0 * math.pi * (220.0 + idx) * i / sr) for i in range(n)]
        # Імітуємо внутрішню мікропаузу 160 мс всередині двоскладових слів (ТА-ТО, ПО-ЇЗД)
        if cid.startswith("word_") and len(label) >= 4:
            mid = n // 2
            gap = int(0.08 * sr)
            for g in range(mid - gap, mid + gap):
                if 0 <= g < n:
                    seg[g] = 0.0
        full.extend(seg)
        # Пауза 1.4 секунди між елементами
        full.extend([0.0005 * math.sin(i) for i in range(int(1.4 * sr))])

    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        tmp_path = Path(tmp.name)
    try:
        write_canonical_riff_wav(tmp_path, full, sr)
        decoded = decode_to_mono_24k(tmp_path)
        segs = detect_segments(decoded, sr, len(RECORDING_SEQUENCE))
        assert len(segs) == len(RECORDING_SEQUENCE), f"Expected {len(RECORDING_SEQUENCE)}, got {len(segs)}"
        print(f"✅ Self-test пройдено успішно: знайдено всі {len(segs)}/{len(RECORDING_SEQUENCE)} сегментів без розриву слів!")
        return 0
    finally:
        if tmp_path.exists():
            tmp_path.unlink()


def main() -> int:
    parser = argparse.ArgumentParser(description="Нарізка єдиного голосового запису для Лапо-Місії")
    parser.add_argument("input_audio", nargs="?", help="Шлях до записаного файлу (.m4a, .wav, .mp3, .caf)")
    parser.add_argument("--append-pack", choices=["v4"], help="Нарізати лише пакет дозапису нових слів v4 (58 елементів)")
    parser.add_argument("--dry-run", action="store_true", help="Лише показати таблицю таймкодів без запису файлів")
    parser.add_argument("--self-test", action="store_true", help="Запустити самоперевірку алгоритму")
    args = parser.parse_args()

    if args.self_test:
        return run_self_test()

    if not args.input_audio:
        parser.error("Вкажіть шлях до аудіофайлу або використайте --self-test")

    active_seq = PACK_V4_SEQUENCE if args.append_pack == "v4" else RECORDING_SEQUENCE

    in_path = Path(args.input_audio).expanduser().resolve()
    if not in_path.exists():
        print(f"❌ Файл не знайдено: {in_path}", file=sys.stderr)
        return 1

    print(f"🎙️ Декодування запису: {in_path.name} ➔ 24000Hz Mono PCM...")
    samples = decode_to_mono_24k(in_path)
    total_sec = len(samples) / TARGET_SR
    print(f"   Тривалість запису: {total_sec:.1f} с")

    segments = detect_segments(samples, TARGET_SR, len(active_seq))
    print(f"🔍 Знайдено голосових сегментів: {len(segments)} (очікується: {len(active_seq)})")

    limit = min(len(segments), len(active_seq))
    for i in range(limit):
        s, e = segments[i]
        cid, label = active_seq[i]
        print(f"   #{i+1:02d} [{s/TARGET_SR:6.2f}s – {e/TARGET_SR:6.2f}s] ({(e-s)/TARGET_SR:.2f}s) ➔ {cid:<12} «{label}»")

    if len(segments) != len(active_seq):
        if len(segments) > len(active_seq):
            for extra_i in range(len(active_seq), len(segments)):
                s, e = segments[extra_i]
                print(f"   ⚠️ ЗАЙВИЙ СЕГМЕНТ #{extra_i+1:02d} [{s/TARGET_SR:6.2f}s – {e/TARGET_SR:6.2f}s] ({(e-s)/TARGET_SR:.2f}s)")
        print(
            f"\n⚠️ Кількість сегментів ({len(segments)}) відрізняється від {len(active_seq)}. "
            f"Перевірте таблицю вище перед записом у гру!",
            file=sys.stderr,
        )
        if not args.dry_run:
            return 2

    if args.dry_run:
        print("\n✅ Перевірка (--dry-run) завершена без перезапису файлів.")
        return 0

    mastered_cache = {}
    for i, (cid, _label) in enumerate(active_seq):
        s, e = segments[i]
        clip = master_clip(samples, s, e, cid, TARGET_SR)
        mastered_cache[cid] = clip
        write_canonical_riff_wav(SHARED_RAW_DIR / f"{cid}.wav", clip, TARGET_SR)

    # Автогенерація м'яких ритмічних лупів для Б, Д, К, Т із записаного голосу (якщо присутні у пакеті)
    auto_count = 0
    for loop_id, src_id in PLOSIVE_AUTO_LOOPS.items():
        if src_id in mastered_cache:
            loop_clip = build_plosive_loop(mastered_cache[src_id], TARGET_SR)
            write_canonical_riff_wav(SHARED_RAW_DIR / f"{loop_id}.wav", loop_clip, TARGET_SR)
            auto_count += 1

    print(f"\n✅ Записано {len(active_seq)} голосових файлів + {auto_count} лупів у shared-assets/res/raw/!")
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "export_assets_for_ios.py")], check=True)
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "build_ipad_pwa.py")], check=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
