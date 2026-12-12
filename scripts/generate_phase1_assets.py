#!/usr/bin/env python3
"""
Generates Phase 1 resources for PawReading Android app:
1. Placeholder WAV audio files & musical UI SFX in app/src/main/res/raw/
2. Valid Lottie confetti.json in app/src/main/res/raw/
3. UI shape drawables & crisp Android VectorDrawables in app/src/main/res/drawable/
4. Adaptive launcher icons in app/src/main/res/mipmap-anydpi-v26/
"""

import json
import math
import os
import struct
import wave

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BASE_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res")
RAW_DIR = os.path.join(BASE_DIR, "raw")
DRAWABLE_DIR = os.path.join(BASE_DIR, "drawable")
MIPMAP_DIR = os.path.join(BASE_DIR, "mipmap-anydpi-v26")

os.makedirs(RAW_DIR, exist_ok=True)
os.makedirs(DRAWABLE_DIR, exist_ok=True)
os.makedirs(MIPMAP_DIR, exist_ok=True)


# ==============================================================================
# 1. AUDIO GENERATION (16-bit 22050Hz Mono PCM WAV)
# ==============================================================================
SAMPLE_RATE = 22050


def write_wav(filename: str, samples: list[float]):
    path = os.path.join(RAW_DIR, filename)
    with wave.open(path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        frames = bytearray()
        for s in samples:
            clamped = max(-0.95, min(0.95, s))
            frames.extend(struct.pack("<h", int(clamped * 32767)))
        wf.writeframes(frames)


def synth_tone(freq: float, duration: float, volume: float = 0.35, wave_type: str = "sine", fade_out: bool = True) -> list[float]:
    n = int(SAMPLE_RATE * duration)
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        phase = 2.0 * math.pi * freq * t
        if wave_type == "triangle":
            val = (2.0 / math.pi) * math.asin(math.sin(phase))
        else:
            val = math.sin(phase)
        env = 1.0
        attack = int(0.015 * SAMPLE_RATE)
        if i < attack:
            env = i / max(1, attack)
        elif fade_out:
            env = max(0.0, 1.0 - (i - attack) / max(1, n - attack))
        out.append(val * volume * env)
    return out


def synth_loop_hum(base_freq: float, duration: float = 0.6) -> list[float]:
    # Seamless loopable warm hum (exact integer number of cycles)
    cycles = max(1, round(base_freq * duration))
    n = int(round(cycles * SAMPLE_RATE / base_freq))
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        val = 0.65 * math.sin(2 * math.pi * base_freq * t) + 0.35 * math.sin(4 * math.pi * base_freq * t)
        out.append(val * 0.22)
    return out


def generate_all_audio():
    # Musical UI Sound Effects
    # Pop (rising bubble)
    pop_samples = []
    n_pop = int(SAMPLE_RATE * 0.11)
    for i in range(n_pop):
        t = i / SAMPLE_RATE
        f = 380 + 420 * (i / n_pop)
        env = math.sin(math.pi * i / n_pop)
        pop_samples.append(math.sin(2 * math.pi * f * t) * 0.4 * env)
    write_wav("snd_pop.wav", pop_samples)

    # Magnetic Snap (two crisp bell notes)
    snap = synth_tone(587.33, 0.08, 0.35) + synth_tone(880.0, 0.14, 0.40)
    write_wav("snd_snap.wav", snap)

    # Gentle wrong wiggle (soft low marimba boing, non-scary)
    wrong = synth_tone(240.0, 0.12, 0.25, "triangle") + synth_tone(195.0, 0.18, 0.22, "triangle")
    write_wav("snd_wrong.wav", wrong)

    # Fanfare Success Chord (C5 - E5 - G5 - C6 arpeggio)
    success = (
        synth_tone(523.25, 0.11, 0.35, "triangle")
        + synth_tone(659.25, 0.11, 0.35, "triangle")
        + synth_tone(783.99, 0.12, 0.38, "triangle")
        + synth_tone(1046.50, 0.38, 0.42, "triangle")
    )
    write_wav("snd_success.wav", success)

    # Praise placeholder ("Молодець!")
    praise = synth_tone(659.25, 0.14, 0.3) + synth_tone(783.99, 0.14, 0.32) + synth_tone(987.77, 0.30, 0.35)
    write_wav("snd_praise.wav", praise)

    # Loopable consonants while dragging the car
    loop_consonants = {
        "snd_m_loop.wav": 196.0,
        "snd_b_loop.wav": 207.65,
        "snd_d_loop.wav": 220.0,
        "snd_k_loop.wav": 233.08,
        "snd_t_loop.wav": 246.94,
        "snd_s_loop.wav": 261.63,
        "snd_r_loop.wav": 277.18,
        "snd_l_loop.wav": 293.66,
    }
    for fname, freq in loop_consonants.items():
        write_wav(fname, synth_loop_hum(freq))

    # Individual Ukrainian letter phoneme placeholders (replace later with voice!)
    phonemes = [
        "snd_a", "snd_o", "snd_u", "snd_i", "snd_y", "snd_e",
        "snd_m", "snd_b", "snd_d", "snd_k", "snd_t", "snd_p",
        "snd_s", "snd_zh", "snd_l", "snd_r", "snd_v", "snd_sh",
        "snd_n", "snd_z", "snd_yi", "snd_g_hard", "snd_ya",
    ]
    for idx, name in enumerate(phonemes):
        freq = 330.0 + (idx % 12) * 28.0
        write_wav(f"{name}.wav", synth_tone(freq, 0.22, 0.30))

    # Merged syllables placeholders
    syllables = [
        "snd_ma", "snd_ba", "snd_da", "snd_ko",
        "snd_to", "snd_su", "snd_ri", "snd_li",
    ]
    for idx, name in enumerate(syllables):
        f1 = 392.0 + idx * 20.0
        clip = synth_tone(f1, 0.14, 0.32) + synth_tone(f1 * 1.25, 0.26, 0.36)
        write_wav(f"{name}.wav", clip)

    # Word pronunciation placeholders across all 4 rounds
    words = [
        # Round 1 (3-letter CVC)
        "word_kit", "word_pes", "word_mak", "word_dim",
        "word_zhuk", "word_syr", "word_med", "word_lis",
        # Round 2 (4-letter repeated syllables)
        "word_mama", "word_tato", "word_baba", "word_dido", "word_kasha",
        # Round 3 (4-letter mixed syllables)
        "word_ryba", "word_sova", "word_zhaba", "word_voda", "word_kolo",
        # Round 4 (Magic letters Ї / Ґ / Я)
        "word_yizhak", "word_poyizd", "word_gava", "word_yama",
    ]
    for idx, name in enumerate(words):
        f = 440.0 + (idx % 8) * 25.0
        clip = synth_tone(f, 0.15, 0.32) + synth_tone(f * 1.2, 0.15, 0.32) + synth_tone(f * 1.5, 0.28, 0.36)
        write_wav(f"{name}.wav", clip)


# ==============================================================================
# 2. LOTTIE CONFETTI JSON
# ==============================================================================
def generate_lottie_json():
    lottie = {
        "v": "5.7.4",
        "fr": 60,
        "ip": 0,
        "op": 90,
        "w": 400,
        "h": 400,
        "nm": "CelebrationBurst",
        "ddd": 0,
        "assets": [],
        "layers": [
            {
                "ddd": 0,
                "ind": 1,
                "ty": 4,
                "nm": "StarRing",
                "sr": 1,
                "ks": {
                    "o": {"a": 1, "k": [{"t": 0, "s": [100]}, {"t": 90, "s": [0]}]},
                    "r": {"a": 0, "k": 0},
                    "p": {"a": 0, "k": [200, 200, 0]},
                    "a": {"a": 0, "k": [0, 0, 0]},
                    "s": {"a": 1, "k": [{"t": 0, "s": [20, 20, 100]}, {"t": 60, "s": [130, 130, 100]}]},
                },
                "ao": 0,
                "shapes": [
                    {
                        "ty": "el",
                        "p": {"a": 0, "k": [0, 0]},
                        "s": {"a": 0, "k": [220, 220]},
                        "nm": "Ellipse",
                    },
                    {
                        "ty": "st",
                        "c": {"a": 0, "k": [0.98, 0.75, 0.14, 1]},
                        "o": {"a": 0, "k": 100},
                        "w": {"a": 0, "k": 12},
                        "lc": 2,
                        "lj": 2,
                        "nm": "Stroke",
                    },
                ],
                "ip": 0,
                "op": 90,
                "st": 0,
                "bm": 0,
            }
        ],
    }
    with open(os.path.join(RAW_DIR, "confetti.json"), "w", encoding="utf-8") as f:
        json.dump(lottie, f)


# ==============================================================================
# 3. SHAPE & VECTOR DRAWABLES
# ==============================================================================
def write_drawable(name: str, xml_content: str):
    with open(os.path.join(DRAWABLE_DIR, name), "w", encoding="utf-8") as f:
        f.write(xml_content.strip() + "\n")


def circle_path(cx: float, cy: float, r: float) -> str:
    return f"M{cx},{cy} m-{r},0 a{r},{r} 0 1,0 {2*r},0 a{r},{r} 0 1,0 -{2*r},0"


def oval_path(cx: float, cy: float, rx: float, ry: float) -> str:
    return f"M{cx},{cy} m-{rx},0 a{rx},{ry} 0 1,0 {2*rx},0 a{rx},{ry} 0 1,0 -{2*rx},0"


def rrect_path(x: float, y: float, w: float, h: float, r: float) -> str:
    return (
        f"M{x+r},{y} H{x+w-r} A{r},{r} 0 0 1 {x+w},{y+r} "
        f"V{y+h-r} A{r},{r} 0 0 1 {x+w-r},{y+h} "
        f"H{x+r} A{r},{r} 0 0 1 {x},{y+h-r} "
        f"V{y+r} A{r},{r} 0 0 1 {x+r},{y} Z"
    )


def vector_xml(paths: list[tuple[str, str]], size_dp: int = 120) -> str:
    body = "\n    ".join(
        f'<path android:fillColor="{color}" android:pathData="{d}" />'
        for color, d in paths
    )
    return f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size_dp}dp"
    android:height="{size_dp}dp"
    android:viewportWidth="100"
    android:viewportHeight="100">
    {body}
</vector>"""


def generate_ui_shapes():
    write_drawable("bg_menu_gradient.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#7DD3FC" android:centerColor="#BAE6FD" android:endColor="#FEF3C7" />
</shape>""")

    write_drawable("bg_sky_scene.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#7DD3FC" android:centerColor="#BAE6FD" android:endColor="#A7F3D0" />
    <corners android:radius="32dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_card_blue.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="0" android:startColor="#3B82F6" android:endColor="#2563EB" />
    <corners android:radius="32dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_card_orange.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="0" android:startColor="#FBBF24" android:endColor="#F97316" />
    <corners android:radius="32dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_card_icon_box.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#38FFFFFF" />
    <corners android:radius="24dp" />
</shape>""")

    write_drawable("bg_floating_pill.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#F2FFFFFF" />
    <corners android:radius="20dp" />
    <stroke android:width="2dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_listen_pill.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#FBBF24" />
    <corners android:radius="22dp" />
    <stroke android:width="3dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_road_bridge.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#334155" />
    <stroke android:width="4dp" android:color="#FBBF24" />
</shape>""")

    write_drawable("bg_car_badge.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#60A5FA" android:endColor="#2563EB" />
    <corners android:radius="28dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_island_badge.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#FB7185" android:endColor="#E11D48" />
    <corners android:radius="28dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_showcase_card.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#EBFFFFFF" />
    <corners android:radius="32dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_character_stage.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#FEF3C7" android:endColor="#FDE68A" />
    <corners android:radius="28dp" />
    <stroke android:width="3dp" android:color="#FCD34D" />
</shape>""")

    write_drawable("bg_slot_empty.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#F0F9FF" />
    <corners android:radius="20dp" />
    <stroke android:width="3dp" android:color="#38BDF8" android:dashWidth="8dp" android:dashGap="5dp" />
</shape>""")

    write_drawable("bg_slot_filled.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#34D399" android:endColor="#059669" />
    <corners android:radius="20dp" />
    <stroke android:width="3dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_slot_highlight.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#FBBF24" android:endColor="#D97706" />
    <corners android:radius="20dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    tiles = [
        ("bg_tile_blue.xml", "#60A5FA", "#2563EB"),
        ("bg_tile_amber.xml", "#FBBF24", "#D97706"),
        ("bg_tile_emerald.xml", "#34D399", "#059669"),
        ("bg_tile_purple.xml", "#A78BFA", "#7C3AED"),
        ("bg_tile_rose.xml", "#FB7185", "#E11D48"),
    ]
    for fname, c_top, c_bot in tiles:
        write_drawable(fname, f"""<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="{c_top}" android:endColor="{c_bot}" />
    <corners android:radius="20dp" />
    <stroke android:width="3dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_modal_card.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#FFFFFF" />
    <corners android:radius="32dp" />
    <stroke android:width="5dp" android:color="#FBBF24" />
</shape>""")

    write_drawable("bg_btn_primary.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="0" android:startColor="#FBBF24" android:endColor="#F97316" />
    <corners android:radius="22dp" />
    <stroke android:width="3dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_round_pill_active.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#2563EB" />
    <corners android:radius="16dp" />
    <stroke android:width="2dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_round_pill_inactive.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#CCFFFFFF" />
    <corners android:radius="16dp" />
</shape>""")


def generate_vector_illustrations():
    # UI Icons
    write_drawable("ic_home.xml", vector_xml([
        ("#2563EB", "M50,14 L12,48 H24 V84 H43 V60 H57 V84 H76 V48 H88 Z"),
        ("#FBBF24", circle_path(50, 38, 8)),
    ], 32))

    write_drawable("ic_speaker.xml", vector_xml([
        ("#78350F", "M16,38 H34 L56,18 V82 L34,62 H16 Z"),
        ("#92400E", "M66,32 C75,40 75,60 66,68 L72,74 C85,62 85,38 72,26 Z"),
        ("#B45309", "M77,20 C93,36 93,64 77,80 L83,86 C103,66 103,34 83,14 Z"),
    ], 32))

    write_drawable("ic_star.xml", vector_xml([
        ("#F59E0B", "M50,8 L62,35 L92,38 L70,58 L76,88 L50,72 L24,88 L30,58 L8,38 L38,35 Z"),
        ("#FDE68A", "M50,18 L58,37 L78,39 L63,53 L67,73 L50,62 Z"),
    ], 32))

    write_drawable("ic_paw.xml", vector_xml([
        ("#2563EB", circle_path(50, 50, 44)),
        ("#FFFFFF", oval_path(50, 62, 18, 15)),
        ("#FFFFFF", circle_path(27, 40, 8)),
        ("#FFFFFF", circle_path(42, 28, 8)),
        ("#FFFFFF", circle_path(58, 28, 8)),
        ("#FFFFFF", circle_path(73, 40, 8)),
    ], 64))

    write_drawable("ic_puppy_car.xml", vector_xml([
        # Rescue Car + Cute Puppy Driver
        ("#EF4444", rrect_path(42, 12, 16, 10, 4)),  # Siren light
        ("#D97706", oval_path(48, 34, 15, 13)),      # Puppy head
        ("#92400E", oval_path(34, 34, 6, 11)),       # Left ear
        ("#92400E", oval_path(62, 34, 6, 11)),       # Right ear
        ("#1E293B", circle_path(44, 32, 2.5)),       # Eye
        ("#1E293B", circle_path(54, 32, 2.5)),       # Eye
        ("#1E293B", oval_path(50, 38, 4, 2.8)),      # Nose
        ("#3B82F6", rrect_path(10, 44, 80, 30, 12)), # Car body
        ("#BAE6FD", "M56,44 L72,44 L64,28 L52,28 Z"),# Windshield
        ("#FBBF24", rrect_path(82, 52, 8, 10, 3)),   # Headlight
        ("#1E293B", circle_path(28, 76, 12)),        # Rear wheel
        ("#E2E8F0", circle_path(28, 76, 5)),
        ("#1E293B", circle_path(72, 76, 12)),        # Front wheel
        ("#E2E8F0", circle_path(72, 76, 5)),
    ], 96))

    write_drawable("ic_cloud.xml", vector_xml([
        ("#FFFFFF", oval_path(50, 60, 36, 18)),
        ("#FFFFFF", circle_path(36, 48, 18)),
        ("#FFFFFF", circle_path(58, 44, 22)),
    ], 80))

    # Word Illustrations (Distinctive silhouettes so PorterDuff SRC_IN shadow looks super recognizable!)
    # 1. КІТ (Cat)
    write_drawable("img_cat.xml", vector_xml([
        ("#FB923C", "M22,42 L18,12 L42,28 Z"),        # Left pointy ear
        ("#FB923C", "M78,42 L82,12 L58,28 Z"),        # Right pointy ear
        ("#FDBA74", "M26,38 L23,19 L39,30 Z"),
        ("#FDBA74", "M74,38 L77,19 L61,30 Z"),
        ("#FB923C", oval_path(50, 74, 24, 18)),       # Body
        ("#FB923C", "M72,78 C90,74 92,50 82,46 C77,44 76,52 80,56 C84,60 80,70 70,72 Z"), # Tail
        ("#F97316", circle_path(50, 45, 25)),         # Head
        ("#FFFFFF", circle_path(40, 42, 5)),
        ("#FFFFFF", circle_path(60, 42, 5)),
        ("#1E293B", circle_path(40, 42, 2.8)),
        ("#1E293B", circle_path(60, 42, 2.8)),
        ("#F43F5E", "M46,50 L54,50 L50,55 Z"),        # Pink nose
    ]))

    # 2. ПЕС (Dog / Puppy)
    write_drawable("img_dog.xml", vector_xml([
        ("#D97706", oval_path(50, 74, 24, 18)),       # Body
        ("#B45309", "M26,70 C10,62 12,48 20,52 C24,54 22,62 28,66 Z"), # Wagging tail
        ("#F59E0B", circle_path(50, 44, 24)),         # Head
        ("#92400E", oval_path(23, 46, 9, 18)),        # Floppy left ear
        ("#92400E", oval_path(77, 46, 9, 18)),        # Floppy right ear
        ("#FEF3C7", oval_path(50, 52, 13, 10)),       # Muzzle
        ("#1E293B", circle_path(41, 39, 3.5)),
        ("#1E293B", circle_path(59, 39, 3.5)),
        ("#1E293B", oval_path(50, 48, 5.5, 4)),       # Nose
        ("#F43F5E", oval_path(50, 59, 4.5, 6)),       # Happy tongue
    ]))

    # 3. МАК (Poppy Flower)
    write_drawable("img_poppy.xml", vector_xml([
        ("#16A34A", rrect_path(47, 52, 6, 40, 3)),    # Stem
        ("#22C55E", "M50,76 C30,72 24,58 38,62 C44,64 48,70 50,76 Z"), # Leaf L
        ("#22C55E", "M50,72 C70,68 76,54 62,58 C56,60 52,66 50,72 Z"), # Leaf R
        ("#DC2626", circle_path(36, 34, 18)),         # Top-L petal
        ("#DC2626", circle_path(64, 34, 18)),         # Top-R petal
        ("#EF4444", circle_path(36, 52, 18)),         # Bot-L petal
        ("#EF4444", circle_path(64, 52, 18)),         # Bot-R petal
        ("#1E293B", circle_path(50, 43, 10)),         # Black poppy center
        ("#FBBF24", circle_path(50, 43, 4)),
    ]))

    # 4. ДІМ (House)
    write_drawable("img_house.xml", vector_xml([
        ("#B45309", rrect_path(66, 16, 10, 22, 2)),   # Chimney
        ("#FDE68A", rrect_path(22, 46, 56, 44, 4)),   # Walls
        ("#EF4444", "M50,12 L12,48 H88 Z"),           # Roof
        ("#92400E", rrect_path(43, 62, 14, 28, 3)),   # Door
        ("#38BDF8", rrect_path(28, 54, 11, 11, 2)),   # Window L
        ("#38BDF8", rrect_path(61, 54, 11, 11, 2)),   # Window R
    ]))

    # 5. ЖУК (Beetle / Ladybug)
    write_drawable("img_beetle.xml", vector_xml([
        ("#1E293B", "M36,24 L26,10 L30,8 L39,22 Z"),  # Antenna L
        ("#1E293B", "M64,24 L74,10 L70,8 L61,22 Z"),  # Antenna R
        ("#1E293B", "M14,44 L30,48 L30,53 L14,49 Z"), # Legs L
        ("#1E293B", "M12,60 L30,60 L30,65 L12,65 Z"),
        ("#1E293B", "M14,76 L30,72 L30,77 L14,81 Z"),
        ("#1E293B", "M86,44 L70,48 L70,53 L86,49 Z"), # Legs R
        ("#1E293B", "M88,60 L70,60 L70,65 L88,65 Z"),
        ("#1E293B", "M86,76 L70,72 L70,77 L86,81 Z"),
        ("#1E293B", circle_path(50, 28, 13)),         # Head
        ("#F59E0B", oval_path(50, 60, 26, 30)),       # Golden-amber beetle shell
        ("#78350F", rrect_path(48.5, 30, 3, 60, 1)),  # Wing split
        ("#1E293B", circle_path(38, 50, 4.5)),
        ("#1E293B", circle_path(62, 50, 4.5)),
        ("#1E293B", circle_path(36, 68, 4.5)),
        ("#1E293B", circle_path(64, 68, 4.5)),
    ]))

    # 6. СИР (Cheese Wedge)
    write_drawable("img_cheese.xml", vector_xml([
        ("#F59E0B", "M14,44 L76,20 L88,44 Z"),        # Top wedge surface
        ("#FBBF24", "M14,44 H88 V78 H14 Z"),          # Front cheese face
        ("#D97706", circle_path(32, 60, 7)),          # Cheese holes
        ("#D97706", circle_path(58, 56, 5)),
        ("#D97706", circle_path(72, 68, 6)),
        ("#D97706", circle_path(46, 70, 4)),
    ]))

    # 7. МЕД (Honey Pot)
    write_drawable("img_honey.xml", vector_xml([
        ("#D97706", oval_path(50, 60, 28, 26)),       # Pot body
        ("#92400E", rrect_path(28, 28, 44, 10, 5)),   # Rim
        ("#FBBF24", "M32,36 H68 V46 C62,52 56,42 50,48 C44,54 38,42 32,46 Z"), # Dripping honey
        ("#FEF3C7", rrect_path(36, 56, 28, 14, 4)),   # Label
    ]))

    # 8. ЛІС (Forest Pine Trees)
    write_drawable("img_forest.xml", vector_xml([
        ("#78350F", rrect_path(25, 72, 8, 18, 2)),
        ("#15803D", "M29,24 L10,54 H48 Z"),
        ("#15803D", "M29,42 L8,74 H50 Z"),
        ("#78350F", rrect_path(67, 72, 8, 18, 2)),
        ("#16A34A", "M71,28 L52,56 H90 Z"),
        ("#16A34A", "M71,44 L50,74 H92 Z"),
        ("#78350F", rrect_path(46, 74, 8, 18, 2)),
        ("#22C55E", "M50,12 L26,48 H74 Z"),
        ("#22C55E", "M50,34 L22,76 H78 Z"),
    ]))

    # 9. Сім'я / МАМА / ТАТО / БАБА / ДІДО (Warm Heart + Smiling Bear/Pup)
    write_drawable("img_family.xml", vector_xml([
        ("#F43F5E", "M50,86 C20,66 12,42 26,26 C36,16 46,22 50,30 C54,22 64,16 74,26 C88,42 80,66 50,86 Z"),
        ("#FFFFFF", circle_path(38, 46, 10)),
        ("#FFFFFF", circle_path(62, 48, 8)),
        ("#FDE68A", circle_path(50, 64, 7)),
    ]))

    # 10. КАША (Warm Bowl of Porridge)
    write_drawable("img_porridge.xml", vector_xml([
        ("#94A3B8", "M38,16 C34,24 42,28 38,36 L43,36 C47,28 39,24 43,16 Z"), # Steam
        ("#94A3B8", "M58,14 C54,22 62,26 58,34 L63,34 C67,26 59,22 63,14 Z"),
        ("#FEF3C7", oval_path(50, 48, 32, 10)),       # Porridge top
        ("#F59E0B", circle_path(50, 48, 6)),          # Butter pat
        ("#3B82F6", "M16,48 H84 C82,74 68,86 50,86 C32,86 18,74 16,48 Z"), # Bowl
    ]))

    # 11. РИБА (Fish)
    write_drawable("img_fish.xml", vector_xml([
        ("#F97316", "M72,50 L92,30 V70 Z"),           # Tail fin
        ("#FB923C", "M44,28 L58,14 L62,30 Z"),        # Top fin
        ("#F59E0B", oval_path(46, 50, 30, 20)),       # Fish body
        ("#FFFFFF", circle_path(28, 45, 5)),
        ("#1E293B", circle_path(27, 45, 2.8)),
        ("#FDE68A", "M44,34 C52,44 52,56 44,66 C48,56 48,44 44,34 Z"),
    ]))

    # 12. СОВА (Owl)
    write_drawable("img_owl.xml", vector_xml([
        ("#7C3AED", "M26,28 L20,12 L38,22 Z"),        # Ear tuft L
        ("#7C3AED", "M74,28 L80,12 L62,22 Z"),        # Ear tuft R
        ("#8B5CF6", oval_path(50, 54, 28, 34)),       # Body
        ("#DDD6FE", oval_path(50, 64, 18, 18)),       # Belly
        ("#FFFFFF", circle_path(38, 40, 10)),         # Big owl eyes
        ("#FFFFFF", circle_path(62, 40, 10)),
        ("#1E293B", circle_path(38, 40, 5)),
        ("#1E293B", circle_path(62, 40, 5)),
        ("#F59E0B", "M45,48 L55,48 L50,57 Z"),        # Beak
    ]))

    # 13. ЖАБА (Frog)
    write_drawable("img_frog.xml", vector_xml([
        ("#22C55E", oval_path(50, 58, 32, 24)),       # Head/Body
        ("#22C55E", circle_path(32, 32, 11)),         # Eye bump L
        ("#22C55E", circle_path(68, 32, 11)),         # Eye bump R
        ("#FFFFFF", circle_path(32, 32, 7)),
        ("#FFFFFF", circle_path(68, 32, 7)),
        ("#1E293B", circle_path(32, 32, 3.8)),
        ("#1E293B", circle_path(68, 32, 3.8)),
        ("#BBF7D0", oval_path(50, 66, 20, 12)),       # Belly
        ("#15803D", "M32,56 C42,66 58,66 68,56 L66,53 C58,61 42,61 34,53 Z"), # Big smile
    ]))

    # 14. ВОДА (Water Droplet)
    write_drawable("img_water.xml", vector_xml([
        ("#0EA5E9", "M50,12 C50,12 20,48 20,66 C20,82 33,92 50,92 C67,92 80,82 80,66 C80,48 50,12 50,12 Z"),
        ("#BAE6FD", oval_path(38, 60, 6, 12)),
    ]))

    # 15. КОЛО (Colorful Wheel / Circle)
    write_drawable("img_wheel.xml", vector_xml([
        ("#3B82F6", circle_path(50, 50, 38)),
        ("#FBBF24", circle_path(50, 50, 26)),
        ("#F43F5E", circle_path(50, 50, 14)),
        ("#FFFFFF", circle_path(50, 50, 5)),
    ]))

    # 16. ЇЖАК (Hedgehog)
    write_drawable("img_hedgehog.xml", vector_xml([
        ("#57534E", "M22,64 L14,44 L28,48 L24,28 L40,38 L44,20 L56,36 L66,22 L70,40 L84,32 L78,52 L88,64 Z"), # Spikes
        ("#D6D3D1", oval_path(54, 64, 28, 18)),       # Body/Face
        ("#EF4444", circle_path(48, 28, 9)),          # Little red apple on back!
        ("#16A34A", rrect_path(47, 16, 3, 5, 1)),
        ("#1E293B", circle_path(68, 58, 3.5)),        # Eye
        ("#1E293B", circle_path(82, 62, 4.5)),        # Snout nose
    ]))

    # 17. ПОЇЗД (Train)
    write_drawable("img_train.xml", vector_xml([
        ("#94A3B8", circle_path(30, 18, 6)),          # Steam puffs
        ("#CBD5E1", circle_path(42, 12, 8)),
        ("#EF4444", rrect_path(22, 26, 10, 18, 2)),   # Smokestack
        ("#2563EB", rrect_path(16, 42, 66, 28, 6)),   # Engine body
        ("#FBBF24", rrect_path(52, 26, 28, 20, 4)),   # Cab
        ("#BAE6FD", rrect_path(57, 30, 18, 12, 2)),   # Cab window
        ("#EF4444", "M16,70 L6,70 L16,56 Z"),         # Cowcatcher
        ("#1E293B", circle_path(30, 74, 10)),
        ("#1E293B", circle_path(54, 74, 10)),
        ("#1E293B", circle_path(74, 74, 10)),
    ]))

    # 18. ҐАВА (Crow Bird)
    write_drawable("img_crow.xml", vector_xml([
        ("#334155", oval_path(48, 58, 26, 20)),       # Body
        ("#1E293B", "M18,62 L32,50 L32,68 Z"),        # Tail
        ("#1E293B", circle_path(62, 36, 15)),         # Head
        ("#F59E0B", "M74,32 L92,38 L74,44 Z"),        # Big yellow beak
        ("#FFFFFF", circle_path(64, 33, 4)),
        ("#0F172A", circle_path(65, 33, 2)),
    ]))

    # 19. ЯМА (Road Pit with Safety Cone)
    write_drawable("img_pit.xml", vector_xml([
        ("#78350F", oval_path(50, 68, 36, 16)),       # Pit oval
        ("#451A03", oval_path(50, 70, 28, 11)),       # Deep pit center
        ("#F97316", "M50,18 L34,58 H66 Z"),           # Construction cone
        ("#FFFFFF", "M41,40 L59,40 L62,48 L38,48 Z"), # Cone stripe
        ("#EA580C", rrect_path(30, 56, 40, 6, 2)),    # Cone base
    ]))

    # Adaptive Launcher Icon
    write_drawable("ic_launcher_background.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#38BDF8" android:endColor="#2563EB" />
</shape>""")

    write_drawable("ic_launcher_foreground.xml", vector_xml([
        ("#FFFFFF", oval_path(50, 58, 14, 12)),
        ("#FFFFFF", circle_path(34, 42, 6)),
        ("#FFFFFF", circle_path(45, 34, 6)),
        ("#FFFFFF", circle_path(55, 34, 6)),
        ("#FFFFFF", circle_path(66, 42, 6)),
    ], 108))

    launcher_xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
"""
    with open(os.path.join(MIPMAP_DIR, "ic_launcher.xml"), "w", encoding="utf-8") as f:
        f.write(launcher_xml)
    with open(os.path.join(MIPMAP_DIR, "ic_launcher_round.xml"), "w", encoding="utf-8") as f:
        f.write(launcher_xml)


if __name__ == "__main__":
    generate_all_audio()
    generate_lottie_json()
    generate_ui_shapes()
    generate_vector_illustrations()
    print("Phase 1 assets generated successfully!")
