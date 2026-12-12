#!/usr/bin/env python3
"""
Генератор безшовних 24000Hz 16-bit Mono лупів приголосних (`snd_*_loop.wav`)
із уже наявних чистих 24000Hz фонем голосу `Achird` у `shared-assets/res/raw/`.

Замінює 8 застарілих 22050Hz файлів `edge-tts` (`uk-UA-PolinaNeural`) на єдиний
ліцензійно чистий голос Тата `Achird` (24000Hz):
  • Протяжні (`snd_m_loop`, `snd_s_loop`, `snd_r_loop`, `snd_l_loop`):
    WSOLA-подібний циклічний overlap-add (вирівнювання фази за крос-кореляцією
    + equal-power cosine crossfade + wrap-around на межі циклу = 0 клацань).
  • Проривні (`snd_b_loop`, `snd_d_loop`, `snd_k_loop`, `snd_t_loop`):
    4 м'які ритмічні імпульси з чистої фонеми `Achird` (840 мс, тиша на стику).
"""

from __future__ import annotations

import math
import struct
import wave
from pathlib import Path
from typing import List, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
RAW_DIR = REPO_ROOT / "shared-assets" / "res" / "raw"
TARGET_SR = 24000

CONTINUANTS = ("m", "s", "r", "l")
PLOSIVES = ("b", "d", "k", "t")


def read_wav_mono_24k(path: Path) -> Tuple[int, List[float]]:
    with wave.open(str(path), "rb") as wf:
        sr = wf.getframerate()
        ch = wf.getnchannels()
        sw = wf.getsampwidth()
        if sr != TARGET_SR or ch != 1 or sw != 2:
            raise RuntimeError(f"{path.name}: очікувалось 24000Hz 16-bit Mono, отримано {sr}Hz ch={ch} sw={sw}")
        n = wf.getnframes()
        ints = struct.unpack(f"<{n}h", wf.readframes(n))
        return sr, [x / 32768.0 for x in ints]


def write_canonical_wav_24k(path: Path, samples: List[float], target_peak: float = 0.78) -> None:
    peak = max((abs(x) for x in samples), default=0.0)
    scale = (target_peak / peak) if peak > 1e-4 else 1.0
    buf = bytearray(len(samples) * 2)
    for i, x in enumerate(samples):
        v = max(-0.96, min(0.96, x * scale))
        struct.pack_into("<h", buf, i * 2, int(round(v * 32767.0)))
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(TARGET_SR)
        wf.writeframes(buf)


def find_active_bounds(samples: List[float], sr: int, ratio: float) -> Tuple[int, int]:
    win = sr // 100  # 10 мс
    rms = [
        math.sqrt(sum(x * x for x in samples[i : i + win]) / win)
        for i in range(0, max(1, len(samples) - win), win)
    ]
    peak_rms = max(rms) if rms else 0.0
    thr = peak_rms * ratio
    active = [idx for idx, val in enumerate(rms) if val >= thr]
    if not active:
        return 0, len(samples)
    start = active[0] * win
    end = min(len(samples), (active[-1] + 1) * win)
    return start, end


def best_correlation_shift(a: List[float], b: List[float], max_shift: int) -> int:
    """Шукає зсув у [-max_shift..max_shift], за якого кінець `a` найкраще фазово збігається з початком `b`."""
    n = min(len(a), len(b))
    best_s = 0
    best_score = -1e18
    step = 2  # Швидке проріджування без втрати фазової точності на 24кГц
    for shift in range(-max_shift, max_shift + 1):
        score = 0.0
        count = 0
        for i in range(0, n, step):
            j = i + shift
            if 0 <= j < len(b):
                score += a[i] * b[j]
                count += 1
        if count > 0:
            norm = score / count
            if norm > best_score:
                best_score = norm
                best_s = shift
    return best_s


def build_continuant_loop(samples: List[float], sr: int = TARGET_SR) -> List[float]:
    """Будує безшовний циклічний луп ~760–880 мс із чистого стійкого ядра протяжної приголосної."""
    hi_start, hi_end = find_active_bounds(samples, sr, ratio=0.30)
    span = hi_end - hi_start
    # Відступаємо від початку/кінця, щоб прибрати приступ та фінальний спад
    core_start = hi_start + int(span * 0.14)
    core_end = hi_end - int(span * 0.14)
    core = samples[core_start:core_end]
    if len(core) < int(0.14 * sr):
        core = samples[hi_start:hi_end]

    xfade = min(int(0.048 * sr), len(core) // 3)
    search_rad = min(int(0.012 * sr), max(1, (len(core) - xfade * 2) // 4))

    # Знаходимо найкраще фазове вирівнювання між хвостом і початком ядра
    tail = core[len(core) - xfade :]
    head_window = core[: xfade + search_rad * 2]
    shift = best_correlation_shift(tail, head_window[search_rad:], search_rad)
    loop_start = max(0, search_rad + shift)
    seg = core[loop_start:]
    if len(seg) <= xfade * 2:
        seg = core

    # Будуємо 1 ідеально замкнене безшовне зерно: накладаємо хвіст на голову через equal-power (cos/sin)
    grain_len = len(seg) - xfade
    grain = list(seg[:grain_len])
    for i in range(xfade):
        theta = (math.pi * 0.5) * (i / max(1, xfade - 1))
        w_head = math.sin(theta)
        w_tail = math.cos(theta)
        grain[i] = seg[i] * w_head + seg[grain_len + i] * w_tail

    # Циклічно зсуваємо безшовне зерно до точки з найменшим стрибком біля нуля (zero-crossing = 0 кліків)
    best_rot = min(
        range(grain_len),
        key=lambda idx: abs(grain[idx]) + abs(grain[idx] - grain[idx - 1]),
    )
    grain = grain[best_rot:] + grain[:best_rot]

    # Повторюємо ідеальне безшовне зерно до тривалості ~750..900 мс (мінімум 4 цикли)
    repeats = max(4, int(round(0.80 * sr / max(1, grain_len))))
    out = grain * repeats
    return out


def build_plosive_loop(samples: List[float], sr: int = TARGET_SR) -> List[float]:
    """Будує м'який ритмічний 840-мс луп (4 рівномірні імпульси) із чистої проривної фонеми Achird."""
    lo_start, lo_end = find_active_bounds(samples, sr, ratio=0.10)
    pad_pre = int(0.008 * sr)
    pad_post = int(0.022 * sr)
    s0 = max(0, lo_start - pad_pre)
    s1 = min(len(samples), lo_end + pad_post)
    pulse = list(samples[s0:s1])
    max_pulse = int(0.165 * sr)
    if len(pulse) > max_pulse:
        pulse = pulse[:max_pulse]

    fi = min(int(0.008 * sr), len(pulse) // 4)
    fo = min(int(0.028 * sr), len(pulse) // 2)
    for i in range(fi):
        pulse[i] *= 0.5 * (1.0 - math.cos(math.pi * i / max(1, fi)))
    for i in range(fo):
        pulse[-1 - i] *= 0.5 * (1.0 - math.cos(math.pi * i / max(1, fo)))

    step = int(0.21 * sr)  # 4 рівні м'які удари = 840 мс
    total = step * 4
    out = [0.0] * total
    for k in range(4):
        offset = k * step + int(0.015 * sr)
        for j, val in enumerate(pulse):
            if offset + j < total:
                out[offset + j] += val
    return out


def main() -> None:
    print("🎙️ Перебудова 8 лупів приголосних (snd_*_loop.wav) у 24000Hz з чистого голосу Achird...")
    for key in CONTINUANTS:
        src = RAW_DIR / f"snd_{key}.wav"
        dst = RAW_DIR / f"snd_{key}_loop.wav"
        sr, samples = read_wav_mono_24k(src)
        loop_samples = build_continuant_loop(samples, sr)
        write_canonical_wav_24k(dst, loop_samples, target_peak=0.76)
        seam_jump = abs(loop_samples[-1] - loop_samples[0])
        print(f"   ✅ {dst.name:16s} ← {src.name} | {len(loop_samples) * 1000 // sr:4d} мс | 24000Hz | стик Δ={seam_jump:.4f}")

    for key in PLOSIVES:
        src = RAW_DIR / f"snd_{key}.wav"
        dst = RAW_DIR / f"snd_{key}_loop.wav"
        sr, samples = read_wav_mono_24k(src)
        loop_samples = build_plosive_loop(samples, sr)
        write_canonical_wav_24k(dst, loop_samples, target_peak=0.72)
        seam_jump = abs(loop_samples[-1] - loop_samples[0])
        print(f"   ✅ {dst.name:16s} ← {src.name} | {len(loop_samples) * 1000 // sr:4d} мс | 24000Hz | стик Δ={seam_jump:.4f}")


if __name__ == "__main__":
    main()
