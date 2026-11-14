#!/usr/bin/env python3
"""
Master Ukrainian Neural Audio Pipeline (Stage A of v2.0 Roadmap).
Processes neural Ukrainian TTS staging recordings into normalized, silence-trimmed,
phonetically pure 16-bit 22050Hz Mono WAV assets in app/src/main/res/raw/:
- Pure crisp phonemes (zero "ем/бе/ка" letter-name artifacts, zero "два" Roman numeral bugs)
- Smooth crossfaded continuous loops (*_loop.wav) for SyllableBridge car dragging
- Expressive syllables, all 22 words, 5 varied praise phrases, and 7 mascot prompts
"""

import math
import os
import struct
import wave

STAGING_DIR = "/Users/denysch/.gemini/antigravity/brain/69bed2c6-9269-4e2d-85ef-613c269c474e/scratch/staging_wav"
RAW_OUT_DIR = "/Users/denysch/projects/ideas/app/src/main/res/raw"
SAMPLE_RATE = 22050


def read_wav_samples(name: str) -> list[float]:
    path = os.path.join(STAGING_DIR, f"{name}.wav")
    with wave.open(path, "rb") as wf:
        sr = wf.getframerate()
        assert sr == SAMPLE_RATE, f"Expected {SAMPLE_RATE}Hz, got {sr}Hz for {name}"
        n = wf.getnframes()
        ints = struct.unpack(f"<{n}h", wf.readframes(n))
    return [x / 32768.0 for x in ints]


def write_wav_samples(out_name: str, samples: list[float], target_peak: float = 0.88):
    if not samples:
        return
    peak = max(abs(x) for x in samples)
    scale = (target_peak / peak) if peak > 1e-4 else 1.0
    path = os.path.join(RAW_OUT_DIR, f"{out_name}.wav")
    with wave.open(path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        buf = bytearray()
        for s in samples:
            val = max(-0.98, min(0.98, s * scale))
            buf.extend(struct.pack("<h", int(val * 32767)))
        wf.writeframes(buf)


def apply_envelope(samples: list[float], fade_in_ms: float = 12.0, fade_out_ms: float = 28.0) -> list[float]:
    n = len(samples)
    if n == 0:
        return samples
    fi = min(n // 2, int(SAMPLE_RATE * fade_in_ms / 1000.0))
    fo = min(n // 2, int(SAMPLE_RATE * fade_out_ms / 1000.0))
    out = list(samples)
    for i in range(fi):
        out[i] *= (i / max(1, fi))
    for i in range(fo):
        out[n - 1 - i] *= (i / max(1, fo))
    return out


def slice_ms(samples: list[float], start_ms: float, end_ms: float, fade_in_ms: float = 10.0, fade_out_ms: float = 25.0) -> list[float]:
    s = max(0, int(SAMPLE_RATE * start_ms / 1000.0))
    e = min(len(samples), int(SAMPLE_RATE * end_ms / 1000.0))
    return apply_envelope(samples[s:e], fade_in_ms, fade_out_ms)


def trim_silence(samples: list[float], threshold: float = 0.008, pad_start_ms: float = 18.0, pad_end_ms: float = 45.0) -> list[float]:
    win = SAMPLE_RATE // 100  # 10ms
    active = []
    for i in range(0, len(samples) - win, win):
        rms = math.sqrt(sum(x * x for x in samples[i:i + win]) / win)
        if rms > threshold:
            active.append(i)
    if not active:
        return samples
    s = max(0, active[0] - int(SAMPLE_RATE * pad_start_ms / 1000.0))
    e = min(len(samples), active[-1] + win + int(SAMPLE_RATE * pad_end_ms / 1000.0))
    return apply_envelope(samples[s:e], 10.0, 25.0)


def make_seamless_loop(grain: list[float], repeat_count: int = 8, crossfade_ms: float = 25.0) -> list[float]:
    """Crossfades a clean voiced/fricative consonant grain into a smooth ~0.9s loop."""
    xf = min(len(grain) // 3, int(SAMPLE_RATE * crossfade_ms / 1000.0))
    if xf < 10:
        return grain * repeat_count
    result = list(grain)
    for _ in range(repeat_count - 1):
        overlap_prev = result[-xf:]
        overlap_next = grain[:xf]
        blended = [
            overlap_prev[i] * (1.0 - i / xf) + overlap_next[i] * (i / xf)
            for i in range(xf)
        ]
        result = result[:-xf] + blended + grain[xf:]
    # Smooth endpoints so SoundPool loop wraparound has zero click
    return apply_envelope(result, 18.0, 18.0)


def main():
    os.makedirs(RAW_OUT_DIR, exist_ok=True)

    # 1. FULL EXPRESSIVE CLIPS (Syllables, Words, Praise, Mascot Prompts)
    direct_clips = [
        # Vowels that were cleanly spoken
        "snd_a", "snd_o", "snd_u", "snd_y", "snd_e", "snd_ya",
        # Syllables (20 open Ukrainian syllables)
        "snd_ma", "snd_ba", "snd_da", "snd_ko", "snd_to",
        "snd_su", "snd_ri", "snd_li", "snd_ta", "snd_di",
        "snd_do", "snd_ka", "snd_sha", "snd_ry", "snd_so",
        "snd_va", "snd_zha", "snd_vo", "snd_lo", "snd_ga",
        # All 22 Words
        "word_kit", "word_pes", "word_mak", "word_dim",
        "word_zhuk", "word_syr", "word_med", "word_lis",
        "word_mama", "word_tato", "word_baba", "word_dido", "word_kasha",
        "word_ryba", "word_sova", "word_zhaba", "word_voda", "word_kolo",
        "word_yizhak", "word_poyizd", "word_gava", "word_yama",
        # 5 Varied Praise Clips
        "snd_praise", "snd_praise_2", "snd_praise_3", "snd_praise_4", "snd_praise_5",
        # 7 Mascot Voice Prompts
        "prompt_bridge", "prompt_word", "prompt_balloon", "prompt_train",
        "prompt_stickers", "prompt_hint", "prompt_bonus",
    ]
    for name in direct_clips:
        raw = read_wav_samples(name)
        cleaned = trim_silence(raw)
        write_wav_samples(name, cleaned, target_peak=0.88)

    # 2. FIX VOWELS І & Ї (pure single Ukrainian vowels!)
    # Pure [i] from "Лі!" (330ms..475ms is crystal-clear open [i])
    li_samples = read_wav_samples("snd_li")
    pure_i = slice_ms(li_samples, 325, 475, fade_in_ms=18.0, fade_out_ms=30.0)
    write_wav_samples("snd_i", pure_i, target_peak=0.88)

    # Pure [ji] ("Ї") from first syllable of snd_yi ("Ї-ї" -> 205ms..410ms)
    yi_samples = read_wav_samples("snd_yi")
    pure_yi = slice_ms(yi_samples, 205, 410, fade_in_ms=12.0, fade_out_ms=30.0)
    write_wav_samples("snd_yi", pure_yi, target_peak=0.88)

    # 3. PURE CONSONANT PHONEMES (zero "ем / бе / ка" vowel names!)
    # Continuants sliced cleanly from pure consonant segments:
    m_grain = slice_ms(read_wav_samples("snd_ma"), 220, 308, 10, 18)
    write_wav_samples("snd_m", make_seamless_loop(m_grain, repeat_count=3, crossfade_ms=20), 0.85)

    s_grain = slice_ms(read_wav_samples("snd_su"), 195, 338, 10, 20)
    write_wav_samples("snd_s", s_grain, 0.78)

    sh_grain = slice_ms(read_wav_samples("snd_sha"), 200, 318, 10, 20)
    write_wav_samples("snd_sh", sh_grain, 0.78)

    zh_grain = slice_ms(read_wav_samples("snd_zha"), 205, 318, 10, 20)
    write_wav_samples("snd_zh", zh_grain, 0.82)

    r_grain = slice_ms(read_wav_samples("snd_ri"), 208, 290, 8, 18)
    write_wav_samples("snd_r", make_seamless_loop(r_grain, repeat_count=3, crossfade_ms=15), 0.85)

    l_grain = slice_ms(read_wav_samples("snd_li"), 220, 318, 10, 20)
    write_wav_samples("snd_l", make_seamless_loop(l_grain, repeat_count=2, crossfade_ms=18), 0.85)

    v_grain = slice_ms(read_wav_samples("snd_va"), 210, 292, 10, 18)
    write_wav_samples("snd_v", make_seamless_loop(v_grain, repeat_count=2, crossfade_ms=18), 0.85)

    z_grain = slice_ms(read_wav_samples("onset_z"), 300, 405, 10, 20)
    write_wav_samples("snd_z", make_seamless_loop(z_grain, repeat_count=2, crossfade_ms=18), 0.82)

    n_grain = slice_ms(read_wav_samples("onset_n"), 240, 420, 12, 22)
    write_wav_samples("snd_n", n_grain, 0.85)

    # Plosives (crisp release bursts / voice-bar onsets without full vowels!)
    # [к] from final crisp release of "Мак!" (480..585ms)
    write_wav_samples("snd_k", slice_ms(read_wav_samples("word_mak"), 480, 585, 4, 18), 0.85)
    # [т] from final crisp release of "Кіт!" (432..505ms)
    write_wav_samples("snd_t", slice_ms(read_wav_samples("word_kit"), 432, 505, 4, 18), 0.85)
    # [п] crisp labial burst from onset_p (240..292ms)
    write_wav_samples("snd_p", slice_ms(read_wav_samples("onset_p"), 240, 292, 4, 18), 0.85)
    # [б] voiced labial onset from onset_b (180..292ms)
    b_grain = slice_ms(read_wav_samples("onset_b"), 180, 292, 6, 22)
    write_wav_samples("snd_b", b_grain, 0.88)
    # [д] voiced dental onset from onset_d (210..308ms)
    d_grain = slice_ms(read_wav_samples("onset_d"), 210, 308, 6, 22)
    write_wav_samples("snd_d", d_grain, 0.88)
    # [ґ] voiced velar plosive onset from onset_g (210..335ms)
    write_wav_samples("snd_g_hard", slice_ms(read_wav_samples("onset_g"), 210, 335, 6, 22), 0.88)

    # 4. CONTINUOUS CAR DRAGGING LOOPS (*_loop.wav)
    write_wav_samples("snd_m_loop", make_seamless_loop(slice_ms(read_wav_samples("snd_ma"), 228, 304, 0, 0), 12, 22), 0.72)
    write_wav_samples("snd_s_loop", make_seamless_loop(slice_ms(read_wav_samples("snd_su"), 215, 325, 0, 0), 9, 25), 0.65)
    write_wav_samples("snd_r_loop", make_seamless_loop(slice_ms(read_wav_samples("snd_ri"), 215, 286, 0, 0), 12, 16), 0.72)
    write_wav_samples("snd_l_loop", make_seamless_loop(slice_ms(read_wav_samples("snd_li"), 228, 312, 0, 0), 11, 22), 0.72)

    # Rhythmic gentle engine-chug consonant pulses for plosive cars (б-б-б, д-д-д, к-к-к, т-т-т)
    pad_silence = [0.0] * int(SAMPLE_RATE * 0.08)
    write_wav_samples("snd_b_loop", (b_grain + pad_silence) * 4, 0.72)
    write_wav_samples("snd_d_loop", (d_grain + pad_silence) * 4, 0.72)
    k_pulse = slice_ms(read_wav_samples("word_mak"), 480, 575, 4, 15)
    t_pulse = slice_ms(read_wav_samples("word_kit"), 432, 502, 4, 15)
    write_wav_samples("snd_k_loop", (k_pulse + pad_silence) * 5, 0.70)
    write_wav_samples("snd_t_loop", (t_pulse + pad_silence) * 5, 0.70)

    print("Processed all neural Ukrainian WAV assets into app/src/main/res/raw/!")


if __name__ == "__main__":
    main()
