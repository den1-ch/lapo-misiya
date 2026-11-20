#!/usr/bin/env python3
"""
Генератор 32 нових дитячих векторних ілюстрацій Букваря v4.0 (`shared-assets/svg/img_*.svg`).
Дотримується суворих правил AGENTS.md Rule 1.3:
  • Виключно елементи `<path>` із прямими `#RRGGBB` кольорами (100% сумісність з Android VectorDrawable XML).
  • М'які, радісні, висококонтрастні форми на viewBox="0 0 100 100" для 4-річної дитини.
  • Привітно нагадує фірмову палітру Цуценяти Тосі на `img_paw.svg` та `img_puppy_friend.svg`.
"""

from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
SVG_DIR = REPO_ROOT / "shared-assets" / "svg"


def circle_path(cx: float, cy: float, r: float) -> str:
    k = round(r * 0.55228, 2)
    return (
        f"M{cx},{cy - r} "
        f"C{round(cx + k, 2)},{cy - r} {cx + r},{round(cy - k, 2)} {cx + r},{cy} "
        f"C{cx + r},{round(cy + k, 2)} {round(cx + k, 2)},{cy + r} {cx},{cy + r} "
        f"C{round(cx - k, 2)},{cy + r} {cx - r},{round(cy + k, 2)} {cx - r},{cy} "
        f"C{cx - r},{round(cy - k, 2)} {round(cx - k, 2)},{cy - r} {cx},{cy - r} Z"
    )


def ellipse_path(cx: float, cy: float, rx: float, ry: float) -> str:
    kx = round(rx * 0.55228, 2)
    ky = round(ry * 0.55228, 2)
    return (
        f"M{cx},{cy - ry} "
        f"C{round(cx + kx, 2)},{cy - ry} {cx + rx},{round(cy - ky, 2)} {cx + rx},{cy} "
        f"C{cx + rx},{round(cy + ky, 2)} {round(cx + kx, 2)},{cy + ry} {cx},{cy + ry} "
        f"C{round(cx - kx, 2)},{cy + ry} {cx - rx},{round(cy + ky, 2)} {cx - rx},{cy} "
        f"C{cx - rx},{round(cy - ky, 2)} {round(cx - kx, 2)},{cy - ry} {cx},{cy - ry} Z"
    )


def wrap_svg(body: str) -> str:
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">\n{body.strip()}\n</svg>\n'


SVGS = {
    # ==================== РАУНД 1 (6 слів) ====================
    "img_nose": f"""
  <path d="{circle_path(50, 50, 40)}" fill="#FEF3C7" />
  <path d="M46,24 C46,40 34,54 34,64 C34,72 42,75 50,75 C58,75 66,72 66,64 C66,54 54,40 54,24" fill="#FDBA74" stroke="#C2410C" stroke-width="3" stroke-linecap="round" />
  <path d="{circle_path(43, 66, 3.2)}" fill="#9A3412" />
  <path d="{circle_path(57, 66, 3.2)}" fill="#9A3412" />
  <path d="{circle_path(47, 56, 4)}" fill="#FFEDD5" />
""",
    "img_mouth": f"""
  <path d="{circle_path(50, 50, 40)}" fill="#FFE4E6" />
  <path d="M22,48 C30,42 42,42 50,47 C58,42 70,42 78,48 C74,68 62,76 50,76 C38,76 26,68 22,48 Z" fill="#E11D48" />
  <path d="M28,50 H72 C70,56 60,58 50,58 C40,58 30,56 28,50 Z" fill="#FFFFFF" />
  <path d="M36,68 C42,62 58,62 64,68 C58,74 42,74 36,68 Z" fill="#FB7185" />
""",
    "img_eye": f"""
  <path d="M12,50 C24,28 40,24 50,24 C60,24 76,28 88,50 C76,72 60,76 50,76 C40,76 24,72 12,50 Z" fill="#FFFFFF" stroke="#0F172A" stroke-width="3.5" />
  <path d="{circle_path(50, 50, 17)}" fill="#0284C7" />
  <path d="{circle_path(50, 50, 9)}" fill="#0F172A" />
  <path d="{circle_path(44, 44, 4.5)}" fill="#FFFFFF" />
  <path d="{circle_path(55, 55, 2.2)}" fill="#FFFFFF" />
  <path d="M26,30 L22,20 M50,22 L50,12 M74,30 L78,20" stroke="#0F172A" stroke-width="3" stroke-linecap="round" fill="none" />
""",
    "img_soup": f"""
  <path d="M16,52 H84 C82,76 68,86 50,86 C32,86 18,76 16,52 Z" fill="#F97316" />
  <path d="{ellipse_path(50, 52, 34, 9)}" fill="#FDE047" stroke="#EA580C" stroke-width="3" />
  <path d="{circle_path(40, 51, 3.5)}" fill="#22C55E" />
  <path d="{circle_path(56, 53, 4)}" fill="#EF4444" />
  <path d="{circle_path(49, 49, 3)}" fill="#16A34A" />
  <path d="M38,34 C35,28 41,22 38,16 M52,32 C49,26 55,20 52,14 M64,34 C61,28 67,22 64,16" stroke="#94A3B8" stroke-width="3" stroke-linecap="round" fill="none" />
""",
    "img_tea": f"""
  <path d="M24,38 H68 L64,76 C63,82 56,86 46,86 C36,86 29,82 28,76 Z" fill="#38BDF8" />
  <path d="M68,44 C80,44 82,64 66,66" stroke="#0284C7" stroke-width="5" stroke-linecap="round" fill="none" />
  <path d="{ellipse_path(46, 38, 22, 6)}" fill="#D97706" stroke="#BAE6FD" stroke-width="2.5" />
  <path d="M52,38 L52,54 H60 V64 H48 V54" fill="#FACC15" />
  <path d="M38,26 C35,20 41,16 38,11 M54,26 C51,20 57,16 54,11" stroke="#CBD5E1" stroke-width="3" stroke-linecap="round" fill="none" />
""",
    "img_ice": f"""
  <path d="M22,34 L50,20 L78,34 L78,68 L50,82 L22,68 Z" fill="#7DD3FC" stroke="#0284C7" stroke-width="3" stroke-linejoin="round" />
  <path d="M22,34 L50,48 L78,34 L50,20 Z" fill="#E0F2FE" />
  <path d="M50,48 V82 L78,68 V34 Z" fill="#38BDF8" />
  <path d="M32,42 L38,58" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round" />
""",

    # ==================== РАУНД 2 (7 слів) ====================
    "img_doll": f"""
  <path d="M32,88 L40,58 H60 L68,88 Z" fill="#EC4899" />
  <path d="M24,32 C20,26 28,20 34,26 Z" fill="#92400E" />
  <path d="M76,32 C80,26 72,20 66,26 Z" fill="#92400E" />
  <path d="{circle_path(31, 28, 7)}" fill="#78350F" />
  <path d="{circle_path(69, 28, 7)}" fill="#78350F" />
  <path d="{circle_path(50, 40, 17)}" fill="#FED7AA" />
  <path d="M34,36 C38,22 62,22 66,36 C60,30 40,30 34,36 Z" fill="#78350F" />
  <path d="{circle_path(44, 41, 2.6)}" fill="#0F172A" />
  <path d="{circle_path(56, 41, 2.6)}" fill="#0F172A" />
  <path d="{circle_path(39, 46, 3.2)}" fill="#FDA4AF" />
  <path d="{circle_path(61, 46, 3.2)}" fill="#FDA4AF" />
  <path d="M45,48 C48,52 52,52 55,48" stroke="#E11D48" stroke-width="2.4" stroke-linecap="round" fill="none" />
""",
    "img_kitty": f"""
  <path d="M28,38 L22,16 L42,28 Z" fill="#F472B6" />
  <path d="M72,38 L78,16 L58,28 Z" fill="#F472B6" />
  <path d="{circle_path(50, 54, 25)}" fill="#FCE7F3" stroke="#F472B6" stroke-width="3" />
  <path d="M62,24 L74,18 L72,32 Z" fill="#E11D48" />
  <path d="{circle_path(64, 25, 4)}" fill="#FACC15" />
  <path d="{circle_path(41, 50, 3.5)}" fill="#0F172A" />
  <path d="{circle_path(59, 50, 3.5)}" fill="#0F172A" />
  <path d="M47,57 L53,57 L50,61 Z" fill="#FB7185" />
  <path d="M44,63 C47,67 53,67 56,63" stroke="#9D174D" stroke-width="2.2" stroke-linecap="round" fill="none" />
  <path d="M20,54 L34,56 M20,61 L34,60 M80,54 L66,56 M80,61 L66,60" stroke="#F472B6" stroke-width="2" stroke-linecap="round" />
""",
    "img_paw": f"""
  <path d="{circle_path(50, 50, 42)}" fill="#E0F2FE" />
  <path d="M32,66 C32,52 68,52 68,66 C68,78 58,82 50,80 C42,82 32,78 32,66 Z" fill="#FBBF24" stroke="#78350F" stroke-width="3" />
  <path d="{ellipse_path(27, 45, 7, 9)}" fill="#FBBF24" stroke="#78350F" stroke-width="2.8" />
  <path d="{ellipse_path(42, 34, 7, 9.5)}" fill="#FBBF24" stroke="#78350F" stroke-width="2.8" />
  <path d="{ellipse_path(58, 34, 7, 9.5)}" fill="#FBBF24" stroke="#78350F" stroke-width="2.8" />
  <path d="{ellipse_path(73, 45, 7, 9)}" fill="#FBBF24" stroke="#78350F" stroke-width="2.8" />
  <path d="{ellipse_path(50, 67, 10, 7)}" fill="#78350F" />
""",
    "img_hand": f"""
  <path d="{circle_path(50, 52, 40)}" fill="#FEF9C3" />
  <path d="M32,54 V28 C32,24 38,24 38,28 V48 V22 C38,18 45,18 45,22 V48 V20 C45,16 52,16 52,20 V48 V24 C52,20 59,20 59,24 V54 L68,44 C71,41 76,45 73,50 L60,72 C56,80 48,84 40,84 C34,84 32,76 32,66 Z" fill="#FED7AA" stroke="#EA580C" stroke-width="2.8" stroke-linejoin="round" />
""",
    "img_leg": f"""
  <path d="{circle_path(50, 50, 40)}" fill="#DCFCE7" />
  <path d="M38,18 H56 L54,62 L72,68 C78,70 78,80 70,80 H36 C32,80 32,74 34,66 Z" fill="#FED7AA" stroke="#C2410C" stroke-width="2.8" stroke-linejoin="round" />
  <path d="M33,66 H56 L74,71 C78,73 77,82 69,82 H33 Z" fill="#38BDF8" stroke="#0369A1" stroke-width="2.5" />
  <path d="M33,78 H74" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round" />
""",
    "img_goat": f"""
  <path d="M34,28 C28,14 20,16 24,28 Z" fill="#D6D3D1" stroke="#57534E" stroke-width="2.2" />
  <path d="M66,28 C72,14 80,16 76,28 Z" fill="#D6D3D1" stroke="#57534E" stroke-width="2.2" />
  <path d="M26,40 L14,36 L24,48 Z" fill="#E7E5E4" />
  <path d="M74,40 L86,36 L76,48 Z" fill="#E7E5E4" />
  <path d="{ellipse_path(50, 52, 22, 24)}" fill="#F5F5F4" stroke="#78716C" stroke-width="2.8" />
  <path d="M45,74 L50,88 L55,74 Z" fill="#D6D3D1" />
  <path d="{circle_path(42, 48, 3.2)}" fill="#0F172A" />
  <path d="{circle_path(58, 48, 3.2)}" fill="#0F172A" />
  <path d="{ellipse_path(50, 61, 8, 6)}" fill="#FDA4AF" />
  <path d="M46,64 C48,67 52,67 54,64" stroke="#881337" stroke-width="2" stroke-linecap="round" fill="none" />
""",
    "img_mouse": f"""
  <path d="{circle_path(28, 32, 13)}" fill="#94A3B8" />
  <path d="{circle_path(28, 32, 8)}" fill="#FDA4AF" />
  <path d="{circle_path(72, 32, 13)}" fill="#94A3B8" />
  <path d="{circle_path(72, 32, 8)}" fill="#FDA4AF" />
  <path d="M26,56 C26,38 74,38 74,56 C74,72 58,82 50,82 C42,82 26,72 26,56 Z" fill="#CBD5E1" stroke="#64748B" stroke-width="2.5" />
  <path d="{circle_path(42, 54, 3.2)}" fill="#0F172A" />
  <path d="{circle_path(58, 54, 3.2)}" fill="#0F172A" />
  <path d="{circle_path(50, 68, 4.5)}" fill="#F43F5E" />
  <path d="M18,64 L34,66 M18,70 L34,69 M82,64 L66,66 M82,70 L66,69" stroke="#475569" stroke-width="2" stroke-linecap="round" />
""",

    # ==================== РАУНД 3 (8 слів) ====================
    "img_winter": f"""
  <path d="{circle_path(50, 50, 42)}" fill="#0284C7" />
  <path d="M50,16 V84 M16,50 H84 M26,26 L74,74 M74,26 L26,74" stroke="#FFFFFF" stroke-width="4.5" stroke-linecap="round" />
  <path d="M43,24 L50,31 L57,24 M43,76 L50,69 L57,76 M24,43 L31,50 L24,57 M76,43 L69,50 L76,57" stroke="#E0F2FE" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round" fill="none" />
""",
    "img_summer": f"""
  <path d="M50,10 L55,22 M50,90 L55,78 M10,50 L22,50 M90,50 L78,50 M22,22 L31,31 M78,78 L69,69 M78,22 L69,31 M22,78 L31,69" stroke="#F59E0B" stroke-width="5" stroke-linecap="round" />
  <path d="{circle_path(50, 50, 23)}" fill="#FACC15" stroke="#F59E0B" stroke-width="3" />
  <path d="{circle_path(43, 46, 2.8)}" fill="#78350F" />
  <path d="{circle_path(57, 46, 2.8)}" fill="#78350F" />
  <path d="M43,55 C46,60 54,60 57,55" stroke="#B45309" stroke-width="2.6" stroke-linecap="round" fill="none" />
""",
    "img_sky": f"""
  <path d="M12,24 H88 V78 H12 Z" fill="#38BDF8" />
  <path d="{circle_path(74, 30, 10)}" fill="#FDE047" />
  <path d="M24,68 C16,68 14,56 22,54 C24,44 38,42 44,50 C50,46 62,50 62,58 C68,58 70,68 62,68 Z" fill="#FFFFFF" />
  <path d="M48,76 C42,76 42,68 48,66 C50,60 60,60 64,65 C70,65 72,76 64,76 Z" fill="#E0F2FE" />
""",
    "img_sea": f"""
  <path d="{circle_path(50, 50, 42)}" fill="#BAE6FD" />
  <path d="{circle_path(68, 28, 9)}" fill="#FACC15" />
  <path d="M12,56 C22,48 32,64 42,56 C52,48 62,64 72,56 C80,50 86,54 88,58 L84,84 H16 Z" fill="#0284C7" />
  <path d="M16,68 C26,60 36,76 46,68 C56,60 66,76 76,68 C82,64 85,68 86,72 L78,88 H22 Z" fill="#0369A1" />
  <path d="M34,50 L48,32 L54,50 Z" fill="#EF4444" />
  <path d="M30,50 H58 L54,56 H34 Z" fill="#FDE68A" />
""",
    "img_mountain": f"""
  <path d="M10,82 L38,28 L64,82 Z" fill="#64748B" />
  <path d="M34,82 L62,22 L90,82 Z" fill="#475569" />
  <path d="M62,22 L51,45 L57,42 L62,48 L67,42 L73,45 Z" fill="#FFFFFF" />
  <path d="M38,28 L30,44 L36,42 L38,46 L42,42 L46,44 Z" fill="#F8FAFC" />
  <path d="M8,80 H92 V88 H8 Z" fill="#22C55E" />
""",
    "img_fly": f"""
  <path d="{ellipse_path(34, 42, 16, 10)}" fill="#BAE6FD" stroke="#38BDF8" stroke-width="2" />
  <path d="{ellipse_path(66, 42, 16, 10)}" fill="#BAE6FD" stroke="#38BDF8" stroke-width="2" />
  <path d="{ellipse_path(50, 56, 13, 19)}" fill="#334155" />
  <path d="{circle_path(50, 34, 10)}" fill="#1E293B" />
  <path d="{circle_path(44, 31, 4.5)}" fill="#38BDF8" />
  <path d="{circle_path(56, 31, 4.5)}" fill="#38BDF8" />
  <path d="M38,60 H62 M39,67 H61" stroke="#94A3B8" stroke-width="2.5" />
""",
    "img_melon": f"""
  <path d="{ellipse_path(50, 52, 34, 25)}" fill="#FACC15" stroke="#CA8A04" stroke-width="3" />
  <path d="M26,52 C34,36 66,36 74,52" stroke="#FEF08A" stroke-width="2.5" fill="none" />
  <path d="M26,52 C34,68 66,68 74,52" stroke="#EAB308" stroke-width="2.5" fill="none" />
  <path d="M84,50 C89,48 91,53 86,55" stroke="#65A30D" stroke-width="3.5" stroke-linecap="round" fill="none" />
""",
    "img_soap": f"""
  <path d="M20,46 C20,38 28,34 50,34 C72,34 80,38 80,46 V64 C80,72 72,76 50,76 C28,76 20,72 20,64 Z" fill="#F472B6" stroke="#DB2777" stroke-width="3" />
  <path d="M30,46 C30,42 70,42 70,46 V60 C70,64 30,64 30,60 Z" fill="#FBCFE8" />
  <path d="{circle_path(26, 26, 7)}" fill="#E0F2FE" stroke="#38BDF8" stroke-width="2" />
  <path d="{circle_path(42, 20, 5)}" fill="#E0F2FE" stroke="#38BDF8" stroke-width="2" />
  <path d="{circle_path(72, 26, 8)}" fill="#E0F2FE" stroke="#38BDF8" stroke-width="2" />
""",

    # ==================== РАУНД 4 (6 слів) ====================
    "img_banana": f"""
  <path d="M24,26 C22,62 50,84 82,72 C76,84 42,88 22,62 C12,48 16,30 24,26 Z" fill="#FACC15" stroke="#CA8A04" stroke-width="3" stroke-linejoin="round" />
  <path d="M28,26 C32,54 54,70 80,68 C62,78 34,70 24,42 Z" fill="#FEF08A" />
  <path d="M20,22 L27,28" stroke="#78350F" stroke-width="5" stroke-linecap="round" />
""",
    "img_lemon": f"""
  <path d="M14,50 C18,44 22,42 26,42 C34,26 66,26 74,42 C78,42 82,44 86,50 C82,56 78,58 74,58 C66,74 34,74 26,58 C22,58 18,56 14,50 Z" fill="#FDE047" stroke="#CA8A04" stroke-width="3" stroke-linejoin="round" />
  <path d="M48,28 C52,18 64,16 68,24 C60,28 52,28 48,28 Z" fill="#22C55E" />
  <path d="{circle_path(38, 44, 2)}" fill="#EAB308" />
  <path d="{circle_path(56, 56, 2)}" fill="#EAB308" />
""",
    "img_watermelon": f"""
  <path d="M14,40 H86 C84,68 68,82 50,82 C32,82 16,68 14,40 Z" fill="#16A34A" />
  <path d="M20,40 H80 C78,62 65,74 50,74 C35,74 22,62 20,40 Z" fill="#F43F5E" />
  <path d="{circle_path(38, 50, 2.5)}" fill="#0F172A" />
  <path d="{circle_path(50, 56, 2.5)}" fill="#0F172A" />
  <path d="{circle_path(62, 50, 2.5)}" fill="#0F172A" />
  <path d="{circle_path(45, 46, 2.2)}" fill="#0F172A" />
  <path d="{circle_path(56, 46, 2.2)}" fill="#0F172A" />
""",
    "img_kitten": f"""
  <path d="M28,40 L24,20 L42,30 Z" fill="#FB923C" />
  <path d="M72,40 L76,20 L58,30 Z" fill="#FB923C" />
  <path d="{circle_path(50, 54, 23)}" fill="#FED7AA" stroke="#EA580C" stroke-width="2.8" />
  <path d="{circle_path(42, 51, 3.8)}" fill="#0F172A" />
  <path d="{circle_path(58, 51, 3.8)}" fill="#0F172A" />
  <path d="{circle_path(41, 49.5, 1.4)}" fill="#FFFFFF" />
  <path d="{circle_path(57, 49.5, 1.4)}" fill="#FFFFFF" />
  <path d="M47,58 H53 L50,61 Z" fill="#F43F5E" />
  <path d="M44,64 C47,67 53,67 56,64" stroke="#9A3412" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="{circle_path(68, 76, 9)}" fill="#38BDF8" stroke="#0284C7" stroke-width="2" />
""",
    "img_puppy_friend": f"""
  <path d="M24,38 C14,42 14,64 24,66 C30,66 30,48 28,40 Z" fill="#78350F" />
  <path d="M76,38 C86,42 86,64 76,66 C70,66 70,48 72,40 Z" fill="#78350F" />
  <path d="{circle_path(50, 50, 23)}" fill="#FBBF24" stroke="#B45309" stroke-width="2.5" />
  <path d="M34,68 L50,82 L66,68 Z" fill="#38BDF8" />
  <path d="{circle_path(50, 73, 3.5)}" fill="#FACC15" />
  <path d="{circle_path(42, 47, 3.6)}" fill="#0F172A" />
  <path d="{circle_path(58, 47, 3.6)}" fill="#0F172A" />
  <path d="{ellipse_path(50, 56, 5, 3.8)}" fill="#451A03" />
  <path d="M44,62 C47,66 53,66 56,62" stroke="#78350F" stroke-width="2.2" stroke-linecap="round" fill="none" />
""",
    "img_morning": f"""
  <path d="M12,68 H88 V84 H12 Z" fill="#4ADE80" />
  <path d="M24,68 C24,52 36,40 50,40 C64,40 76,52 76,68 Z" fill="#FACC15" stroke="#F59E0B" stroke-width="3" />
  <path d="M50,22 V32 M26,34 L33,41 M74,34 L67,41 M16,54 L26,56 M84,54 L74,56" stroke="#F59E0B" stroke-width="4" stroke-linecap="round" />
  <path d="M12,68 C32,62 68,62 88,68" stroke="#16A34A" stroke-width="3" fill="none" />
""",

    # ==================== РАУНД 5 (5 слів на 6 літер) ====================
    "img_car": f"""
  <path d="M14,56 L26,36 H66 L82,56 H88 C90,56 90,72 86,72 H14 C10,72 10,56 14,56 Z" fill="#EF4444" stroke="#B91C1C" stroke-width="2.5" stroke-linejoin="round" />
  <path d="M30,40 H46 V54 H22 Z" fill="#BAE6FD" />
  <path d="M50,40 H64 L74,54 H50 Z" fill="#BAE6FD" />
  <path d="{circle_path(28, 72, 10)}" fill="#1E293B" />
  <path d="{circle_path(28, 72, 4.5)}" fill="#E2E8F0" />
  <path d="{circle_path(72, 72, 10)}" fill="#1E293B" />
  <path d="{circle_path(72, 72, 4.5)}" fill="#E2E8F0" />
""",
    "img_raspberry": f"""
  <path d="M36,28 L50,16 L64,28 L50,34 Z" fill="#16A34A" />
  <path d="{circle_path(38, 42, 10)}" fill="#E11D48" />
  <path d="{circle_path(62, 42, 10)}" fill="#E11D48" />
  <path d="{circle_path(50, 40, 11)}" fill="#F43F5E" />
  <path d="{circle_path(34, 56, 10)}" fill="#BE123C" />
  <path d="{circle_path(66, 56, 10)}" fill="#BE123C" />
  <path d="{circle_path(50, 56, 11)}" fill="#E11D48" />
  <path d="{circle_path(42, 70, 10)}" fill="#E11D48" />
  <path d="{circle_path(58, 70, 10)}" fill="#E11D48" />
  <path d="{circle_path(50, 78, 9)}" fill="#BE123C" />
""",
    "img_cow": f"""
  <path d="M28,28 C22,18 18,22 22,32 Z" fill="#FDE68A" stroke="#B45309" stroke-width="2" />
  <path d="M72,28 C78,18 82,22 78,32 Z" fill="#FDE68A" stroke="#B45309" stroke-width="2" />
  <path d="{ellipse_path(50, 48, 24, 22)}" fill="#FFFFFF" stroke="#334155" stroke-width="2.6" />
  <path d="M32,34 C42,32 44,44 34,46 Z" fill="#1E293B" />
  <path d="M66,36 C58,38 60,48 70,48 Z" fill="#1E293B" />
  <path d="{ellipse_path(50, 62, 18, 11)}" fill="#FDA4AF" stroke="#E11D48" stroke-width="2" />
  <path d="{circle_path(43, 61, 2.5)}" fill="#881337" />
  <path d="{circle_path(57, 61, 2.5)}" fill="#881337" />
  <path d="{circle_path(41, 45, 3)}" fill="#0F172A" />
  <path d="{circle_path(59, 45, 3)}" fill="#0F172A" />
""",
    "img_milk": f"""
  <path d="M32,32 L40,18 H60 L68,32 V82 C68,85 32,85 32,82 Z" fill="#F8FAFC" stroke="#0284C7" stroke-width="3" stroke-linejoin="round" />
  <path d="M40,18 H60 V25 H40 Z" fill="#38BDF8" />
  <path d="M32,48 H68 V68 H32 Z" fill="#BAE6FD" />
  <path d="{circle_path(50, 58, 6)}" fill="#FFFFFF" />
""",
    "img_rocket": f"""
  <path d="M50,12 C64,26 68,46 66,68 H34 C32,46 36,26 50,12 Z" fill="#F8FAFC" stroke="#0284C7" stroke-width="3" />
  <path d="M50,12 C58,20 62,28 63,34 H37 C38,28 42,20 50,12 Z" fill="#EF4444" />
  <path d="M34,54 L20,72 L34,68 Z" fill="#EF4444" />
  <path d="M66,54 L80,72 L66,68 Z" fill="#EF4444" />
  <path d="{circle_path(50, 46, 8)}" fill="#38BDF8" stroke="#0369A1" stroke-width="2.5" />
  <path d="M40,68 L50,88 L60,68 Z" fill="#FACC15" />
  <path d="M44,68 L50,80 L56,68 Z" fill="#F97316" />
""",
}


def main() -> None:
    SVG_DIR.mkdir(parents=True, exist_ok=True)
    assert len(SVGS) == 32, f"Очікувалось 32 SVG, отримано {len(SVGS)}"
    for stem, body in SVGS.items():
        svg_text = wrap_svg(body)
        root = ET.fromstring(svg_text)
        # Переконуємось, що всі дочірні теги — виключно <path> без url(#...)
        for el in list(root):
            tag = el.tag.split("}")[-1]
            assert tag == "path", f"{stem}: заборонений тег <{tag}> (дозволено лише <path>)"
            assert "url(" not in svg_text, f"{stem}: заборонений url(...) градієнт"
        (SVG_DIR / f"{stem}.svg").write_text(svg_text, encoding="utf-8")
    print(f"✅ Згенеровано та провалідовано всі {len(SVGS)} векторні ілюстрації Букваря у shared-assets/svg/!")


if __name__ == "__main__":
    main()
