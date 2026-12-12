#!/usr/bin/env python3
"""
Generates clean 24000Hz 16-bit Mono RIFF WAV audio files for 6 new words:
  - word_lev.wav ("Лев")
  - word_kyt.wav ("Кит")
  - word_lys.wav ("Лис")
  - word_rak.wav ("Рак")
  - word_sik.wav ("Сік")
  - word_osa.wav ("Оса")

Places them into shared-assets/res/raw/ (Android reads shared-assets/res via Gradle sourceSets).
"""

import os
import subprocess
import wave
import struct

NEW_WORDS = [
    ("word_lev", "Лев"),
    ("word_kyt", "Кит"),
    ("word_lys", "Лис"),
    ("word_rak", "Рак"),
    ("word_sik", "Сік"),
    ("word_osa", "Оса"),
]

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TARGET_DIRS = [
    os.path.join(REPO_ROOT, "shared-assets", "res", "raw"),
]

def main():
    tmp_dir = "/tmp/word_gen"
    os.makedirs(tmp_dir, exist_ok=True)

    for key, text in NEW_WORDS:
        aiff_path = os.path.join(tmp_dir, f"{key}.aiff")
        raw_wav_path = os.path.join(tmp_dir, f"{key}_raw.wav")

        # 1. Generate speech via macOS Lesya voice
        subprocess.run(
            ["say", "-v", "Lesya", "-r", "175", "-o", aiff_path, text],
            check=True
        )

        # 2. Convert to standard 24000Hz 16-bit Mono WAV
        subprocess.run(
            ["afconvert", "-f", "WAVE", "-d", "LEI16@24000", "-c", "1", aiff_path, raw_wav_path],
            check=True
        )

        # 3. Read, normalize volume to ~0.85 peak, trim silence
        with wave.open(raw_wav_path, "rb") as w:
            n_frames = w.getnframes()
            data = w.readframes(n_frames)
            samples = list(struct.unpack(f"<{n_frames}h", data))

        # Peak normalization
        peak = max(abs(s) for s in samples) if samples else 1
        target_peak = 27000  # ~82% of 32767
        gain = target_peak / peak if peak > 0 else 1.0

        # Gentle silence trim (start/end)
        threshold = 400
        start_idx = 0
        for i, s in enumerate(samples):
            if abs(s) > threshold:
                start_idx = max(0, i - 480) # 20ms pre-roll
                break

        end_idx = len(samples)
        for i in range(len(samples) - 1, -1, -1):
            if abs(samples[i]) > threshold:
                end_idx = min(len(samples), i + 720) # 30ms post-roll
                break

        trimmed = samples[start_idx:end_idx]
        normalized = [max(-32767, min(32767, int(s * gain))) for s in trimmed]
        packed = struct.pack(f"<{len(normalized)}h", *normalized)

        # 4. Save to all target directories
        for d in TARGET_DIRS:
            os.makedirs(d, exist_ok=True)
            out_path = os.path.join(d, f"{key}.wav")
            with wave.open(out_path, "wb") as out_w:
                out_w.setnchannels(1)
                out_w.setsampwidth(2)
                out_w.setframerate(24000)
                out_w.writeframes(packed)
            print(f"Created {out_path} ({len(normalized)/24000:.2f}s)")

if __name__ == "__main__":
    main()
