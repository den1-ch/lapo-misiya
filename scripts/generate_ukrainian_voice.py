#!/usr/bin/env python3
"""
Studio Ukrainian Audio Mastering Pipeline (Gemini 3.8 Flash TTS — Duet Edition).
Splits cached Gemini 3.8 TTS batch recordings into 62 crystal-clear, unclipped,
canonical 44-byte RIFF 24000Hz 16-bit Mono WAV assets in app/src/main/res/raw/:
  - 8 Ukrainian vowels (Мама — voice_mnihwxtnvekq)
  - 20 Ukrainian open syllables (Мама — voice_mnihwxtnvekq)
  - 22 Ukrainian words across all 4 rounds (Мама — voice_mnihwxtnvekq)
  - 7 Lively cartoon mascot prompts (Тато Achird + Мама + Duet)
  - 5 Varied celebration praise clips (Тато Achird + Мама + Duet)
Leaves non-speech SFX (snd_pop, snd_snap, snd_success, snd_wrong) and pure
acoustic consonant phonemes/loops untouched.
"""

import math
import os
import struct
import sys
import wave

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_BATCH_DIR = os.environ.get("PAWREADING_BATCH_DIR", "/tmp/pawreading_gemini_duet_batches")
RAW_OUT_DIR = os.path.join(REPO_ROOT, "shared-assets", "res", "raw")

BATCH_MAP = [
    ("batch_01_vowels", [
        "snd_a", "snd_o", "snd_u", "snd_i", "snd_y", "snd_e", "snd_yi", "snd_ya",
    ]),
    ("batch_02_syllables_a", [
        "snd_ma", "snd_ba", "snd_da", "snd_ko", "snd_to",
        "snd_su", "snd_ri", "snd_li", "snd_ta", "snd_di",
    ]),
    ("batch_03_syllables_b", [
        "snd_do", "snd_ka", "snd_sha", "snd_ry", "snd_so",
        "snd_va", "snd_zha", "snd_vo", "snd_lo", "snd_ga",
    ]),
    ("batch_04_words_a", [
        "word_kit", "word_pes", "word_mak", "word_dim",
        "word_zhuk", "word_syr", "word_med", "word_lis",
    ]),
    ("batch_05_words_b", [
        "word_mama", "word_tato", "word_baba", "word_dido",
        "word_kasha", "word_ryba", "word_sova",
    ]),
    ("batch_06_words_c", [
        "word_zhaba", "word_voda", "word_kolo", "word_yizhak",
        "word_poyizd", "word_gava", "word_yama",
    ]),
    ("batch_07_tato_prompts", [
        "prompt_bridge", "prompt_balloon", "prompt_train",
    ]),
    ("batch_08_mama_prompts", [
        "prompt_word", "prompt_stickers", "prompt_hint",
    ]),
    ("batch_09_tato_praises", [
        "snd_praise", "snd_praise_3",
    ]),
    ("batch_10_mama_praises", [
        "snd_praise_2", "snd_praise_4",
    ]),
    ("batch_11_duet_prompt_bonus", [
        "prompt_bonus",
    ]),
    ("batch_12_duet_praise_5", [
        "snd_praise_5",
    ]),
]


def read_wav_mono(path: str) -> tuple[int, list[float]]:
    """Reads any standard PCM WAV (even with extra RIFF metadata chunks) into float samples."""
    with wave.open(path, "rb") as wf:
        sr = wf.getframerate()
        ch = wf.getnchannels()
        sw = wf.getsampwidth()
        assert sw == 2, f"Expected 16-bit PCM in {path}, got sampwidth={sw}"
        n = wf.getnframes()
        raw = wf.readframes(n)
        ints = struct.unpack(f"<{n * ch}h", raw)
        if ch == 1:
            samples = [x / 32768.0 for x in ints]
        else:
            samples = [ints[i] / 32768.0 for i in range(0, len(ints), ch)]
    return sr, samples


def apply_fades(samples: list[float], sr: int, fade_in_ms: float = 14.0, fade_out_ms: float = 35.0) -> list[float]:
    n = len(samples)
    if n == 0:
        return samples
    fi = min(n // 3, int(sr * fade_in_ms / 1000.0))
    fo = min(n // 3, int(sr * fade_out_ms / 1000.0))
    out = list(samples)
    for i in range(fi):
        out[i] *= (i / max(1, fi))
    for i in range(fo):
        out[n - 1 - i] *= (i / max(1, fo))
    return out


def gentle_trim_island(
    samples: list[float],
    sr: int,
    threshold: float = 0.0010,
    pad_start_ms: float = 85.0,
    pad_end_ms: float = 260.0,
) -> list[float]:
    """
    Ultra-gentle silence trim that preserves soft breathy/voiceless Ukrainian word endings
    ([т], [с], [к], [х], final unstressed vowels) with +220ms natural room tail.
    """
    win = sr // 100  # 10ms
    if len(samples) <= win * 2:
        return samples
    active = [
        i for i in range(0, len(samples) - win, win)
        if math.sqrt(sum(x * x for x in samples[i:i + win]) / win) > threshold
    ]
    if not active:
        return samples
    s = max(0, active[0] - int(sr * pad_start_ms / 1000.0))
    e = min(len(samples), active[-1] + win + int(sr * pad_end_ms / 1000.0))
    return apply_fades(samples[s:e], sr, fade_in_ms=14.0, fade_out_ms=35.0)


def split_into_k_clips(samples: list[float], sr: int, k: int, batch_name: str) -> list[list[float]]:
    """
    Splits a multi-item studio recording into exact K clips by locating the K-1 widest
    silence canyons (>= 260ms) between first and last voiced frames, then gently trimming
    each isolated island without ever cutting internal plosive stops.
    """
    if k == 1:
        return [gentle_trim_island(samples, sr)]

    win = sr // 100  # 10ms frame
    rms = [
        math.sqrt(sum(x * x for x in samples[i:i + win]) / win)
        for i in range(0, len(samples) - win, win)
    ]
    voiced = [idx for idx, r in enumerate(rms) if r >= 0.035]
    if not voiced:
        raise RuntimeError(f"Batch {batch_name} appears completely silent!")

    first_v, last_v = voiced[0], voiced[-1]

    # Identify contiguous quiet canyons (rms < 0.032, ignoring soft breath sighs) inside [first_v .. last_v]
    canyons = []
    in_quiet = False
    q_start = first_v
    for idx in range(first_v, last_v + 1):
        if rms[idx] < 0.032:
            if not in_quiet:
                in_quiet = True
                q_start = idx
        else:
            if in_quiet:
                q_len = idx - q_start
                if q_len >= 24:  # >= 240ms silence canyon
                    canyons.append((q_len, q_start, idx))
                in_quiet = False

    if len(canyons) < k - 1:
        raise RuntimeError(
            f"Batch {batch_name}: expected {k - 1} silence canyons (>=240ms), found {len(canyons)}: "
            f"{[(c[0]*10, c[1]*10, c[2]*10) for c in canyons]}"
        )

    # Pick the K - 1 widest silence canyons and sort chronologically
    chosen = sorted(canyons, key=lambda x: x[0], reverse=True)[: k - 1]
    min_gap_ms = min(c[0] * 10 for c in chosen)
    if min_gap_ms < 240:
        raise RuntimeError(f"Batch {batch_name}: narrowest boundary gap too small ({min_gap_ms}ms)")
    chosen.sort(key=lambda x: x[1])

    cut_samples = [0]
    for _, qs, qe in chosen:
        mid_frame = (qs + qe) // 2
        cut_samples.append(mid_frame * win)
    cut_samples.append(len(samples))

    clips = []
    for i in range(k):
        island = samples[cut_samples[i]:cut_samples[i + 1]]
        clips.append(gentle_trim_island(island, sr))
    return clips


def write_canonical_wav(out_path: str, samples: list[float], sr: int, target_peak: float = 0.88) -> int:
    """Writes a canonical 44-byte RIFF PCM WAV so SoundManager.readWavDurationMs() is 100% exact."""
    peak = max((abs(x) for x in samples), default=0.0)
    if peak < 1e-4:
        raise RuntimeError(f"Refusing to write near-silent clip: {out_path}")
    scale = target_peak / peak
    with wave.open(out_path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        buf = bytearray()
        for s in samples:
            v = max(-0.98, min(0.98, s * scale))
            buf.extend(struct.pack("<h", int(v * 32767)))
        wf.writeframes(buf)

    # Verify canonical 44-byte RIFF header
    with open(out_path, "rb") as f:
        hdr = f.read(44)
    assert hdr[0:4] == b"RIFF" and hdr[8:12] == b"WAVE" and hdr[36:40] == b"data", (
        f"Non-canonical RIFF header in {out_path}!"
    )
    dur_ms = int(len(samples) * 1000 / sr)
    return dur_ms


def trim_double_glide_to_first_syllable(samples: list[float], sr: int) -> list[float]:
    """
    For palatalized Ukrainian vowels Ї ([ji]) and Я ([ja]), if TTS pronounces two glides
    ('Ї-ї' or 'Я-я'), detects the energy valley after the first vowel peak and cleanly
    fades out so only one crisp single vowel phoneme is heard.
    """
    win = sr // 100  # 10ms
    rms = [
        math.sqrt(sum(x * x for x in samples[i:i + win]) / win)
        for i in range(0, len(samples) - win, win)
    ]
    if len(rms) < 50:
        return samples
    peak_r = max(rms, default=0.0)
    if peak_r < 1e-4:
        return samples
    # Find first strong vowel peak (>= 45% of peak RMS)
    peaks = [i for i, r in enumerate(rms[:85]) if r >= 0.45 * peak_r]
    if not peaks:
        return samples
    first_peak = peaks[0]
    # Look for a local valley between first_peak + 100ms and first_peak + 500ms followed by a 2nd rise
    valley_idx = None
    min_r = 999.0
    for idx in range(first_peak + 10, min(len(rms) - 12, first_peak + 50)):
        if rms[idx] < min_r:
            min_r = rms[idx]
            valley_idx = idx
    if valley_idx is not None and min_r < 0.25 * peak_r:
        later_max = max(rms[valley_idx + 3:], default=0.0)
        if later_max > min_r * 2.2:
            cut = min(len(samples), (valley_idx + 1) * win)
            return gentle_trim_island(apply_fades(samples[:cut], sr, 14.0, 45.0), sr, pad_end_ms=120.0)
    return samples


def main():
    batch_dir = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_BATCH_DIR
    os.makedirs(RAW_OUT_DIR, exist_ok=True)

    total_written = 0
    summary = []
    for batch_name, keys in BATCH_MAP:
        in_path = os.path.join(batch_dir, f"{batch_name}.wav")
        if not os.path.exists(in_path):
            raise FileNotFoundError(f"Missing studio batch WAV: {in_path}")
        sr, samples = read_wav_mono(in_path)
        clips = split_into_k_clips(samples, sr, len(keys), batch_name)
        assert len(clips) == len(keys)
        for key, clip_samples in zip(keys, clips):
            if key in ("snd_yi", "snd_ya"):
                clip_samples = trim_double_glide_to_first_syllable(clip_samples, sr)
            out_path = os.path.join(RAW_OUT_DIR, f"{key}.wav")
            dur_ms = write_canonical_wav(out_path, clip_samples, sr, target_peak=0.88)
            assert 220 <= dur_ms <= 7500, f"Unexpected duration {dur_ms}ms for {key}.wav"
            total_written += 1
            summary.append((key, dur_ms))

    print(f"Successfully mastered {total_written} Gemini 3.8 Studio Duet WAV clips into {RAW_OUT_DIR}!")
    print("Sample durations:", ", ".join(f"{k}={d}ms" for k, d in summary[:10]), "...")


if __name__ == "__main__":
    main()
