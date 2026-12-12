#!/usr/bin/env python3
"""
Generates v2.0 vector drawables and UI backgrounds for:
- Sticker Book / Friends Album (Idea 1)
- Keepy-Uppy Balloons Mini-Game (Idea 2)
- Syllable Train Mini-Game (Idea 3)
- Animated Puppy Mascot, Smart Hints & Bubble Party (Idea 4)
- Parent Gate & Living Scenes (Idea 5)
"""

import os

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAWABLE_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "drawable")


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


def vector_xml(paths: list[tuple[str, str]], w_dp: int = 96, h_dp: int = 96) -> str:
    body = "\n    ".join(
        f'<path android:fillColor="{color}" android:pathData="{d}" />'
        for color, d in paths
    )
    return f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{w_dp}dp"
    android:height="{h_dp}dp"
    android:viewportWidth="100"
    android:viewportHeight="100">
    {body}
</vector>"""


def main():
    # Menu Card Gradients for new games & album
    write_drawable("bg_card_emerald.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="0" android:startColor="#34D399" android:endColor="#059669" />
    <corners android:radius="28dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_card_purple.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="0" android:startColor="#A78BFA" android:endColor="#7C3AED" />
    <corners android:radius="28dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_card_coral.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="0" android:startColor="#FB7185" android:endColor="#E11D48" />
    <corners android:radius="28dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    # Golden Smart Hint Glow Tile
    write_drawable("bg_tile_hint_glow.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#FDE047" android:endColor="#F59E0B" />
    <corners android:radius="20dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    # Sticker Book Cards (Unlocked vs Locked)
    write_drawable("bg_sticker_unlocked.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#FFFFFF" android:endColor="#FEF3C7" />
    <corners android:radius="24dp" />
    <stroke android:width="3dp" android:color="#FBBF24" />
</shape>""")

    write_drawable("bg_sticker_locked.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#D9E2E8F0" />
    <corners android:radius="24dp" />
    <stroke android:width="2dp" android:color="#FFFFFF" />
</shape>""")

    # Train Wagon Cards
    write_drawable("bg_wagon_card.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#FB923C" android:endColor="#EA580C" />
    <corners android:radius="22dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    write_drawable("bg_locomotive_card.xml", """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#3B82F6" android:endColor="#1D4ED8" />
    <corners android:radius="24dp" />
    <stroke android:width="4dp" android:color="#FFFFFF" />
</shape>""")

    # Balloons (4 vibrant colors with knot + string + glossy highlight!)
    balloons = [
        ("ic_balloon_coral.xml", "#F43F5E", "#FDA4AF"),
        ("ic_balloon_blue.xml", "#3B82F6", "#93C5FD"),
        ("ic_balloon_amber.xml", "#F59E0B", "#FDE68A"),
        ("ic_balloon_purple.xml", "#8B5CF6", "#DDD6FE"),
        ("ic_balloon_emerald.xml", "#10B981", "#6EE7B7"),
    ]
    for fname, main_c, shine_c in balloons:
        write_drawable(fname, vector_xml([
            ("#94A3B8", "M49,80 C44,86 56,92 49,99 L52,99 C59,92 47,86 52,80 Z"), # Wavy string
            (main_c, "M45,81 L55,81 L50,74 Z"),                                    # Knot
            (main_c, oval_path(50, 44, 34, 36)),                                   # Balloon body
            (shine_c, oval_path(36, 30, 7, 13)),                                   # Glossy shine
        ], 110, 130))

    # Soap Bubble for Bonus Celebration Party
    write_drawable("ic_soap_bubble.xml", vector_xml([
        ("#80BAE6FD", circle_path(50, 50, 42)),
        ("#CCFFFFFF", circle_path(35, 34, 9)),
        ("#99FDE68A", circle_path(66, 66, 5)),
    ], 80, 80))

    # Cute Puppy Mascot Helper (Bluey/Paw Patrol inspired friendly pup)
    write_drawable("ic_puppy_mascot.xml", vector_xml([
        ("#3B82F6", circle_path(50, 52, 34)),          # Friendly blue pup head
        ("#1D4ED8", "M20,38 L16,10 L40,24 Z"),         # Left perky ear
        ("#1D4ED8", "M80,38 L84,10 L60,24 Z"),         # Right perky ear
        ("#93C5FD", "M24,34 L21,17 L37,26 Z"),
        ("#93C5FD", "M76,34 L79,17 L63,26 Z"),
        ("#FEF3C7", oval_path(50, 62, 18, 14)),        # Warm cream muzzle
        ("#FFFFFF", circle_path(38, 46, 7)),           # Expressive eyes
        ("#FFFFFF", circle_path(62, 46, 7)),
        ("#0F172A", circle_path(39, 46, 4)),
        ("#0F172A", circle_path(61, 46, 4)),
        ("#1E293B", oval_path(50, 56, 6, 4.5)),        # Cute nose
        ("#F43F5E", oval_path(50, 69, 5, 6)),          # Happy smile tongue
    ], 88, 88))

    # Sticker Book Icon
    write_drawable("ic_sticker_book.xml", vector_xml([
        ("#7C3AED", rrect_path(16, 14, 68, 74, 10)),
        ("#DDD6FE", rrect_path(24, 20, 54, 62, 6)),
        ("#F59E0B", "M51,30 L58,45 L74,47 L62,58 L65,74 L51,66 L37,74 L40,58 L28,47 L44,45 Z"),
        ("#EF4444", rrect_path(14, 26, 8, 10, 3)),
        ("#EF4444", rrect_path(14, 46, 8, 10, 3)),
        ("#EF4444", rrect_path(14, 66, 8, 10, 3)),
    ], 88, 88))

    # Parent Gate Gear / Lock Icon
    write_drawable("ic_parent_gate.xml", vector_xml([
        ("#64748B", "M34,44 V32 C34,22 66,22 66,32 V44 H58 V33 C58,28 42,28 42,33 V44 Z"),
        ("#475569", rrect_path(24, 42, 52, 42, 10)),
        ("#FDE68A", circle_path(50, 60, 6)),
        ("#FDE68A", rrect_path(47, 62, 6, 12, 2)),
    ], 36, 36))

    # Wheel Icon (for rotating car wheels in Living Scenes!)
    write_drawable("ic_car_wheel.xml", vector_xml([
        ("#1E293B", circle_path(50, 50, 42)),
        ("#94A3B8", circle_path(50, 50, 22)),
        ("#FFFFFF", rrect_path(45, 16, 10, 68, 4)),
        ("#FFFFFF", rrect_path(16, 45, 68, 10, 4)),
    ], 32, 32))

    print("Generated all v2.0 vector drawables cleanly!")


if __name__ == "__main__":
    main()
