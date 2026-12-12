#!/usr/bin/env python3
"""
Спільний кросплатформний конвеєр асетів «Лапо-Місія» v3.0 (Цуценя Тося)
для єдиного монорепозиторію Android (`app/`) + iPadOS 17 (`ipad-app/`):

Єдине джерело правди у Git (`shared-assets/`):
  • `shared-assets/res/raw/*.wav` — 89 студійних майстер-звуків (Android читає їх напряму через
    Gradle `sourceSets`, а для iPad вони автоматично конвертуються у `.m4a` AAC 96kbps + `.wav` цикли).
  • `shared-assets/svg/*.svg` — 73 спільні векторні ілюстрації та UI-елементи (стандартний SVG для
    Figma/Preview/iPad + двостороння синхронізація `--sync-svg-to-android` у VectorDrawable XML).
  • `shared-assets/icons/*` — іконки домашнього екрана з Цуценям Тосею (включно з рідною
    `apple-touch-icon-167x167.png` для iPad Pro 10.5").
"""

from __future__ import annotations

import argparse
import ctypes
import json
import math
import re
import shutil
import struct
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Dict, List, Optional, Tuple

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
SVG_NS = "{http://www.w3.org/2000/svg}"

REPO_ROOT = Path(__file__).resolve().parent.parent
ANDROID_DRAWABLE_DIR = REPO_ROOT / "app" / "src" / "main" / "res" / "drawable"

SHARED_DIR = REPO_ROOT / "shared-assets"
SHARED_RAW_AUDIO_DIR = SHARED_DIR / "res" / "raw"
SHARED_SVG_DIR = SHARED_DIR / "svg"
SHARED_ICONS_DIR = SHARED_DIR / "icons"

IPAD_PUBLIC_DIR = REPO_ROOT / "ipad-app" / "public"
IPAD_SVG_OUT_DIR = IPAD_PUBLIC_DIR / "assets" / "svg"
IPAD_AUDIO_OUT_DIR = IPAD_PUBLIC_DIR / "assets" / "audio"
IPAD_ICONS_OUT_DIR = IPAD_PUBLIC_DIR / "icons"


def parse_dp(val: Optional[str], default: float = 100.0) -> float:
    if not val:
        return default
    cleaned = val.replace("dp", "").replace("px", "").replace("sp", "").strip()
    try:
        return float(cleaned)
    except ValueError:
        return default


def parse_android_color(color_str: Optional[str]) -> Tuple[str, float]:
    """Перетворює Android колір #RGB, #ARGB, #RRGGBB або #AARRGGBB у (#RRGGBB, alpha 0..1)."""
    if not color_str:
        return ("#000000", 0.0)
    c = color_str.strip()
    if not c.startswith("#"):
        return (c, 1.0)
    hex_part = c[1:]
    if len(hex_part) == 3:
        r, g, b = [ch * 2 for ch in hex_part]
        return (f"#{r}{g}{b}".upper(), 1.0)
    if len(hex_part) == 4:
        a_hex = hex_part[0] * 2
        r, g, b = [ch * 2 for ch in hex_part[1:]]
        return (f"#{r}{g}{b}".upper(), round(int(a_hex, 16) / 255.0, 4))
    if len(hex_part) == 6:
        return (f"#{hex_part.upper()}", 1.0)
    if len(hex_part) == 8:
        a_hex = hex_part[:2]
        rgb_hex = hex_part[2:]
        return (f"#{rgb_hex.upper()}", round(int(a_hex, 16) / 255.0, 4))
    return ("#000000", 1.0)


def format_android_color(rgb_hex: str, opacity: float = 1.0) -> str:
    h = rgb_hex.strip().lstrip("#").upper()
    if len(h) == 3:
        h = "".join(ch * 2 for ch in h)
    if opacity >= 0.996:
        return f"#{h}"
    alpha_byte = max(0, min(255, int(round(opacity * 255.0))))
    return f"#{alpha_byte:02X}{h}"


def attr(el: ET.Element, name: str, default: Optional[str] = None) -> Optional[str]:
    return el.attrib.get(f"{ANDROID_NS}{name}", default)


def gradient_coords(angle_deg: float) -> Tuple[str, str, str, str]:
    rad = math.radians(angle_deg % 360)
    dx = math.cos(rad)
    dy = -math.sin(rad)
    return (
        f"{round(50 - dx * 50, 1)}%",
        f"{round(50 - dy * 50, 1)}%",
        f"{round(50 + dx * 50, 1)}%",
        f"{round(50 + dy * 50, 1)}%",
    )


def convert_vector_xml_to_svg(root: ET.Element) -> Tuple[str, float, float]:
    vw = parse_dp(attr(root, "viewportWidth"), 100.0)
    vh = parse_dp(attr(root, "viewportHeight"), 100.0)
    w_dp = parse_dp(attr(root, "width"), vw)
    h_dp = parse_dp(attr(root, "height"), vh)

    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vw:g} {vh:g}" width="{w_dp:g}" height="{h_dp:g}">'
    ]
    for child in root:
        if child.tag != "path":
            continue
        d = attr(child, "pathData")
        if not d:
            continue
        fill_raw = attr(child, "fillColor")
        stroke_raw = attr(child, "strokeColor")
        stroke_w = attr(child, "strokeWidth")
        line_cap = attr(child, "strokeLineCap")
        line_join = attr(child, "strokeLineJoin")

        parts = [f'd="{d}"']
        if fill_raw:
            f_hex, f_alpha = parse_android_color(fill_raw)
            if f_alpha <= 0.0:
                parts.append('fill="none"')
            else:
                parts.append(f'fill="{f_hex}"')
                if f_alpha < 0.999:
                    parts.append(f'fill-opacity="{f_alpha}"')
        else:
            parts.append('fill="none"')

        if stroke_raw:
            s_hex, s_alpha = parse_android_color(stroke_raw)
            parts.append(f'stroke="{s_hex}"')
            if s_alpha < 0.999:
                parts.append(f'stroke-opacity="{s_alpha}"')
            if stroke_w:
                parts.append(f'stroke-width="{parse_dp(stroke_w, 1.0):g}"')
            if line_cap:
                parts.append(f'stroke-linecap="{line_cap}"')
            if line_join:
                parts.append(f'stroke-linejoin="{line_join}"')

        lines.append(f"  <path {' '.join(parts)} />")
    lines.append("</svg>")
    return ("\n".join(lines) + "\n", w_dp, h_dp)


def build_shape_elements(
    shape_el: ET.Element, grad_id: str, x: float, y: float, w: float, h: float
) -> Tuple[List[str], List[str]]:
    defs: List[str] = []
    body: List[str] = []
    shape_kind = attr(shape_el, "shape", "rectangle")

    solid_el = shape_el.find("solid")
    grad_el = shape_el.find("gradient")
    corners_el = shape_el.find("corners")
    stroke_el = shape_el.find("stroke")

    fill_attr = 'fill="none"'
    if grad_el is not None:
        angle = parse_dp(attr(grad_el, "angle"), 270.0)
        x1, y1, x2, y2 = gradient_coords(angle)
        s_col, s_a = parse_android_color(attr(grad_el, "startColor", "#FFFFFF"))
        c_raw = attr(grad_el, "centerColor")
        e_col, e_a = parse_android_color(attr(grad_el, "endColor", "#000000"))

        defs.append(f'    <linearGradient id="{grad_id}" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">')
        defs.append(f'      <stop offset="0%" stop-color="{s_col}" stop-opacity="{s_a}" />')
        if c_raw:
            c_col, c_a = parse_android_color(c_raw)
            defs.append(f'      <stop offset="50%" stop-color="{c_col}" stop-opacity="{c_a}" />')
        defs.append(f'      <stop offset="100%" stop-color="{e_col}" stop-opacity="{e_a}" />')
        defs.append("    </linearGradient>")
        fill_attr = f'fill="url(#{grad_id})"'
    elif solid_el is not None:
        col, alpha = parse_android_color(attr(solid_el, "color", "#FFFFFF"))
        fill_attr = f'fill="{col}"' + (f' fill-opacity="{alpha}"' if alpha < 0.999 else "")

    stroke_attrs = ""
    inset = 0.0
    if stroke_el is not None:
        sw = parse_dp(attr(stroke_el, "width"), 0.0)
        if sw > 0:
            scol, salpha = parse_android_color(attr(stroke_el, "color", "#000000"))
            inset = sw * 0.5
            s_parts = [f'stroke="{scol}"', f'stroke-width="{sw:g}"']
            if salpha < 0.999:
                s_parts.append(f'stroke-opacity="{salpha}"')
            dw = parse_dp(attr(stroke_el, "dashWidth"), 0.0)
            dg = parse_dp(attr(stroke_el, "dashGap"), 0.0)
            if dw > 0:
                s_parts.append(f'stroke-dasharray="{dw:g} {max(1.0, dg):g}"')
            stroke_attrs = " " + " ".join(s_parts)

    rx = parse_dp(attr(corners_el, "radius"), 0.0) if corners_el is not None else 0.0

    if shape_kind == "oval":
        cx = x + w * 0.5
        cy = y + h * 0.5
        body.append(
            f'  <ellipse cx="{cx:g}" cy="{cy:g}" rx="{max(1.0, w * 0.5 - inset):g}" '
            f'ry="{max(1.0, h * 0.5 - inset):g}" {fill_attr}{stroke_attrs} />'
        )
    else:
        rx_attr = f' rx="{rx:g}" ry="{rx:g}"' if rx > 0 else ""
        body.append(
            f'  <rect x="{x + inset:g}" y="{y + inset:g}" '
            f'width="{max(1.0, w - 2 * inset):g}" height="{max(1.0, h - 2 * inset):g}"'
            f"{rx_attr} {fill_attr}{stroke_attrs} />"
        )
    return defs, body


def convert_drawable_to_svg(xml_path: Path) -> Tuple[str, float, float, str]:
    root = ET.parse(xml_path).getroot()
    tag = root.tag

    if tag == "vector":
        svg, w, h = convert_vector_xml_to_svg(root)
        return svg, w, h, "vector"

    if tag == "shape":
        w, h = 120.0, 120.0
        defs, body = build_shape_elements(root, "grad0", 0.0, 0.0, w, h)
        lines = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w:g} {h:g}" preserveAspectRatio="none">']
        if defs:
            lines.append("  <defs>")
            lines.extend(defs)
            lines.append("  </defs>")
        lines.extend(body)
        lines.append("</svg>\n")
        return "\n".join(lines), w, h, "shape"

    if tag == "layer-list":
        w, h = 100.0, 112.0
        all_defs: List[str] = []
        all_body: List[str] = []
        for idx, item in enumerate(root.findall("item")):
            top = parse_dp(attr(item, "top"), 0.0)
            bottom = parse_dp(attr(item, "bottom"), 0.0)
            left = parse_dp(attr(item, "left"), 0.0)
            right = parse_dp(attr(item, "right"), 0.0)
            sub_shape = item.find("shape")
            if sub_shape is not None:
                defs, body = build_shape_elements(
                    sub_shape,
                    f"grad_{idx}",
                    left,
                    top,
                    w - left - right,
                    h - top - bottom,
                )
                all_defs.extend(defs)
                all_body.extend(body)
        lines = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w:g} {h:g}" preserveAspectRatio="none">']
        if all_defs:
            lines.append("  <defs>")
            lines.extend(all_defs)
            lines.append("  </defs>")
        lines.extend(all_body)
        lines.append("</svg>\n")
        return "\n".join(lines), w, h, "layer-list"

    raise ValueError(f"Unsupported drawable XML root <{tag}> in {xml_path}")


def sync_svg_to_android_vector(svg_path: Path, out_xml_path: Path) -> bool:
    """
    Двостороння синхронізація: конвертує векторну ілюстрацію `.svg` (ic_*, img_*)
    із `shared-assets/svg/` у нативний Android `VectorDrawable` XML.
    """
    root = ET.parse(svg_path).getroot()
    vb = root.attrib.get("viewBox", "0 0 100 100").split()
    vw = float(vb[2]) if len(vb) == 4 else 100.0
    vh = float(vb[3]) if len(vb) == 4 else 100.0
    w_dp = parse_dp(root.attrib.get("width"), vw)
    h_dp = parse_dp(root.attrib.get("height"), vh)

    paths = [el for el in root.iter() if el.tag in ("path", f"{SVG_NS}path")]
    if not paths:
        return False

    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        f'    android:width="{w_dp:g}dp"',
        f'    android:height="{h_dp:g}dp"',
        f'    android:viewportWidth="{vw:g}"',
        f'    android:viewportHeight="{vh:g}">',
    ]
    for p in paths:
        d = p.attrib.get("d", "")
        if not d:
            continue
        fill = p.attrib.get("fill")
        fill_op = float(p.attrib.get("fill-opacity", "1.0"))
        stroke = p.attrib.get("stroke")
        stroke_op = float(p.attrib.get("stroke-opacity", "1.0"))
        sw = p.attrib.get("stroke-width")
        cap = p.attrib.get("stroke-linecap")
        join = p.attrib.get("stroke-linejoin")

        attrs: List[str] = []
        if fill and fill != "none" and not fill.startswith("url("):
            attrs.append(f'android:fillColor="{format_android_color(fill, fill_op)}"')
        if stroke and stroke != "none":
            attrs.append(f'android:strokeColor="{format_android_color(stroke, stroke_op)}"')
            if sw:
                attrs.append(f'android:strokeWidth="{sw}"')
            if cap:
                attrs.append(f'android:strokeLineCap="{cap}"')
            if join:
                attrs.append(f'android:strokeLineJoin="{join}"')
        attrs.append(f'android:pathData="{d}"')
        lines.append("    <path " + " ".join(attrs) + " />")

    lines.append("</vector>\n")
    out_xml_path.write_text("\n".join(lines), encoding="utf-8")
    return True


# ==================== Рендер іконок Цуценяти Тосі через Cairo ====================

def render_tosia_app_icons(out_dir: Path) -> List[str]:
    out_dir.mkdir(parents=True, exist_ok=True)
    cairo_path = "/opt/homebrew/opt/cairo/lib/libcairo.dylib"
    cairo = ctypes.CDLL(cairo_path)

    D = ctypes.c_double
    VP = ctypes.c_void_p
    I = ctypes.c_int

    cairo.cairo_image_surface_create.argtypes = [I, I, I]
    cairo.cairo_image_surface_create.restype = VP
    cairo.cairo_create.argtypes = [VP]
    cairo.cairo_create.restype = VP
    cairo.cairo_scale.argtypes = [VP, D, D]
    cairo.cairo_translate.argtypes = [VP, D, D]
    cairo.cairo_rotate.argtypes = [VP, D]
    cairo.cairo_save.argtypes = [VP]
    cairo.cairo_restore.argtypes = [VP]
    cairo.cairo_set_source_rgba.argtypes = [VP, D, D, D, D]
    cairo.cairo_set_line_width.argtypes = [VP, D]
    cairo.cairo_set_line_cap.argtypes = [VP, I]
    cairo.cairo_arc.argtypes = [VP, D, D, D, D, D]
    cairo.cairo_move_to.argtypes = [VP, D, D]
    cairo.cairo_line_to.argtypes = [VP, D, D]
    cairo.cairo_curve_to.argtypes = [VP, D, D, D, D, D, D]
    cairo.cairo_close_path.argtypes = [VP]
    cairo.cairo_new_path.argtypes = [VP]
    cairo.cairo_fill.argtypes = [VP]
    cairo.cairo_stroke.argtypes = [VP]
    cairo.cairo_paint.argtypes = [VP]
    cairo.cairo_pattern_create_linear.argtypes = [D, D, D, D]
    cairo.cairo_pattern_create_linear.restype = VP
    cairo.cairo_pattern_add_color_stop_rgba.argtypes = [VP, D, D, D, D, D]
    cairo.cairo_set_source.argtypes = [VP, VP]
    cairo.cairo_pattern_destroy.argtypes = [VP]
    cairo.cairo_surface_write_to_png.argtypes = [VP, ctypes.c_char_p]
    cairo.cairo_surface_write_to_png.restype = I
    cairo.cairo_destroy.argtypes = [VP]
    cairo.cairo_surface_destroy.argtypes = [VP]

    def set_hex(cr: VP, hex_col: str, alpha: float = 1.0) -> None:
        h = hex_col.lstrip("#")
        cairo.cairo_set_source_rgba(
            cr, int(h[0:2], 16) / 255.0, int(h[2:4], 16) / 255.0, int(h[4:6], 16) / 255.0, alpha
        )

    def fill_ellipse(cr: VP, cx: float, cy: float, rx: float, ry: float, rot_deg: float = 0.0) -> None:
        cairo.cairo_save(cr)
        cairo.cairo_translate(cr, cx, cy)
        if rot_deg != 0.0:
            cairo.cairo_rotate(cr, math.radians(rot_deg))
        cairo.cairo_scale(cr, rx, ry)
        cairo.cairo_new_path(cr)
        cairo.cairo_arc(cr, 0.0, 0.0, 1.0, 0.0, math.pi * 2.0)
        cairo.cairo_restore(cr)
        cairo.cairo_fill(cr)

    targets = [
        ("apple-touch-icon-167x167.png", 167),
        ("apple-touch-icon-180x180.png", 180),
        ("icon-192x192.png", 192),
        ("icon-512x512.png", 512),
    ]
    created: List[str] = []

    for filename, px in targets:
        surface = cairo.cairo_image_surface_create(0, px, px)
        cr = cairo.cairo_create(surface)
        sc = px / 100.0
        cairo.cairo_scale(cr, sc, sc)

        pat = cairo.cairo_pattern_create_linear(0.0, 0.0, 0.0, 100.0)
        cairo.cairo_pattern_add_color_stop_rgba(pat, 0.0, 0.22, 0.74, 0.97, 1.0)
        cairo.cairo_pattern_add_color_stop_rgba(pat, 0.58, 0.73, 0.90, 0.99, 1.0)
        cairo.cairo_pattern_add_color_stop_rgba(pat, 1.0, 0.996, 0.953, 0.780, 1.0)
        cairo.cairo_set_source(cr, pat)
        cairo.cairo_paint(cr)
        cairo.cairo_pattern_destroy(pat)

        set_hex(cr, "#FDE047", 0.45)
        fill_ellipse(cr, 84.0, 16.0, 16.0, 16.0)
        set_hex(cr, "#FACC15", 0.95)
        fill_ellipse(cr, 84.0, 16.0, 10.5, 10.5)
        set_hex(cr, "#34D399", 1.0)
        fill_ellipse(cr, 50.0, 98.0, 66.0, 26.0)

        set_hex(cr, "#78350F")
        fill_ellipse(cr, 20.5, 48.0, 10.5, 22.0, 16.0)
        fill_ellipse(cr, 79.5, 48.0, 10.5, 22.0, -16.0)
        set_hex(cr, "#92400E")
        fill_ellipse(cr, 20.0, 50.0, 6.2, 15.0, 16.0)
        fill_ellipse(cr, 80.0, 50.0, 6.2, 15.0, -16.0)

        set_hex(cr, "#F59E0B")
        fill_ellipse(cr, 50.0, 84.0, 24.0, 17.0)

        set_hex(cr, "#0284C7")
        cairo.cairo_new_path(cr)
        cairo.cairo_move_to(cr, 27.0, 71.0)
        cairo.cairo_line_to(cr, 73.0, 71.0)
        cairo.cairo_line_to(cr, 50.0, 94.0)
        cairo.cairo_close_path(cr)
        cairo.cairo_fill(cr)

        set_hex(cr, "#38BDF8")
        cairo.cairo_new_path(cr)
        cairo.cairo_move_to(cr, 29.0, 70.0)
        cairo.cairo_line_to(cr, 71.0, 70.0)
        cairo.cairo_line_to(cr, 50.0, 90.5)
        cairo.cairo_close_path(cr)
        cairo.cairo_fill(cr)

        set_hex(cr, "#FACC15")
        for p in range(6):
            ang = p * (math.pi / 3.0)
            fill_ellipse(cr, 50.0 + math.cos(ang) * 3.8, 79.5 + math.sin(ang) * 3.8, 2.3, 2.3)
        set_hex(cr, "#78350F")
        fill_ellipse(cr, 50.0, 79.5, 2.4, 2.4)

        set_hex(cr, "#FBBF24")
        fill_ellipse(cr, 50.0, 47.0, 29.0, 26.5)
        fill_ellipse(cr, 48.0, 20.0, 5.5, 4.0, -20.0)
        fill_ellipse(cr, 54.0, 20.5, 5.0, 3.6, 18.0)

        set_hex(cr, "#FEF3C7")
        fill_ellipse(cr, 38.0, 34.0, 4.6, 3.8)
        fill_ellipse(cr, 62.0, 34.0, 4.6, 3.8)
        fill_ellipse(cr, 50.0, 56.0, 18.5, 13.5)

        set_hex(cr, "#FB7185", 0.50)
        fill_ellipse(cr, 30.5, 54.0, 5.6, 3.6)
        fill_ellipse(cr, 69.5, 54.0, 5.6, 3.6)

        set_hex(cr, "#FFFFFF")
        fill_ellipse(cr, 38.5, 43.5, 6.8, 7.4)
        fill_ellipse(cr, 61.5, 43.5, 6.8, 7.4)
        set_hex(cr, "#1E293B")
        fill_ellipse(cr, 39.2, 44.2, 4.4, 4.9)
        fill_ellipse(cr, 60.8, 44.2, 4.4, 4.9)
        set_hex(cr, "#FFFFFF")
        fill_ellipse(cr, 37.6, 42.2, 1.8, 1.8)
        fill_ellipse(cr, 59.2, 42.2, 1.8, 1.8)

        set_hex(cr, "#451A03")
        fill_ellipse(cr, 50.0, 51.8, 6.0, 4.2)
        set_hex(cr, "#FFFFFF", 0.78)
        fill_ellipse(cr, 48.2, 50.5, 2.1, 1.1)

        set_hex(cr, "#FB7185")
        fill_ellipse(cr, 50.0, 60.8, 4.4, 5.2)
        set_hex(cr, "#FEF3C7")
        fill_ellipse(cr, 50.0, 57.2, 6.0, 2.8)

        set_hex(cr, "#451A03")
        cairo.cairo_set_line_width(cr, 2.5)
        cairo.cairo_set_line_cap(cr, 1)
        cairo.cairo_new_path(cr)
        cairo.cairo_move_to(cr, 42.0, 57.5)
        cairo.cairo_curve_to(cr, 44.5, 62.5, 48.0, 62.5, 50.0, 57.5)
        cairo.cairo_curve_to(cr, 52.0, 62.5, 55.5, 62.5, 58.0, 57.5)
        cairo.cairo_stroke(cr)

        out_path = out_dir / filename
        status = cairo.cairo_surface_write_to_png(surface, str(out_path).encode("utf-8"))
        cairo.cairo_destroy(cr)
        cairo.cairo_surface_destroy(surface)
        if status != 0:
            raise RuntimeError(f"Cairo failed to write {out_path} (status={status})")
        created.append(filename)

    mascot_svg = SHARED_SVG_DIR / "ic_puppy_mascot.svg"
    if mascot_svg.exists():
        shutil.copy2(mascot_svg, out_dir / "favicon.svg")
        created.append("favicon.svg")

    return created


# ==================== Підготовка 89 студійних аудіофайлів ====================

def read_wav_duration_ms(wav_path: Path) -> int:
    with wav_path.open("rb") as f:
        header = f.read(44)
    if len(header) >= 44 and header[0:4] == b"RIFF":
        byte_rate = struct.unpack("<I", header[28:32])[0]
        data_size = struct.unpack("<I", header[40:44])[0]
        if byte_rate > 0 and data_size > 0:
            return max(160, int((data_size * 1000) // byte_rate))
    return 600


def classify_audio_clip(stem: str) -> str:
    if stem.endswith("_loop"):
        return "loop"
    if stem in ("snd_pop", "snd_snap", "snd_wrong", "snd_success"):
        return "sfx"
    if stem.startswith("prompt_") or stem.startswith("snd_praise"):
        return "voice_prompt"
    if stem.startswith("word_"):
        return "word"
    return "phoneme_or_syllable"


def export_all_audio(raw_dir: Path, out_dir: Path) -> Dict[str, dict]:
    out_dir.mkdir(parents=True, exist_ok=True)
    manifest: Dict[str, dict] = {}
    wav_files = sorted(raw_dir.glob("*.wav"))

    for wav_path in wav_files:
        stem = wav_path.stem
        duration_ms = read_wav_duration_ms(wav_path)
        is_loop = stem.endswith("_loop")
        size_bytes = wav_path.stat().st_size
        keep_lossless_wav = is_loop or size_bytes < 24576

        if keep_lossless_wav:
            target_name = f"{stem}.wav"
            target_path = out_dir / target_name
            stale_alt = out_dir / f"{stem}.m4a"
            if stale_alt.exists():
                stale_alt.unlink()
            if not target_path.exists() or target_path.stat().st_mtime < wav_path.stat().st_mtime:
                shutil.copy2(wav_path, target_path)
        else:
            target_name = f"{stem}.m4a"
            target_path = out_dir / target_name
            stale_alt = out_dir / f"{stem}.wav"
            if stale_alt.exists():
                stale_alt.unlink()
            if not target_path.exists() or target_path.stat().st_mtime < wav_path.stat().st_mtime:
                subprocess.run(
                    [
                        "/usr/bin/afconvert",
                        "-f",
                        "m4af",
                        "-d",
                        "aac@44100",
                        "-b",
                        "96000",
                        str(wav_path),
                        str(target_path),
                    ],
                    check=True,
                    stdout=subprocess.DEVNULL,
                    stderr=subprocess.DEVNULL,
                )

        manifest[stem] = {
            "file": f"assets/audio/{target_name}?v={target_path.stat().st_size}",
            "durationMs": duration_ms,
            "isLoop": is_loop,
            "category": classify_audio_clip(stem),
        }

    (out_dir / "audio-manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    return manifest


def main() -> None:
    parser = argparse.ArgumentParser(description="Кросплатформний конвеєр спільних асетів Android + iPadOS")
    parser.add_argument(
        "--sync-svg-to-android",
        action="store_true",
        help="Синхронізувати векторні ілюстрації з shared-assets/svg/ назад в app/src/main/res/drawable/",
    )
    parser.add_argument(
        "--force-xml-to-svg",
        action="store_true",
        help="Примусово перегенерувати всі shared-assets/svg/*.svg із Android XML",
    )
    args = parser.parse_args()

    SHARED_SVG_DIR.mkdir(parents=True, exist_ok=True)
    SHARED_ICONS_DIR.mkdir(parents=True, exist_ok=True)

    if args.sync_svg_to_android:
        synced = 0
        for svg_file in sorted(SHARED_SVG_DIR.glob("*.svg")):
            if svg_file.stem.startswith(("ic_", "img_")):
                out_xml = ANDROID_DRAWABLE_DIR / f"{svg_file.stem}.xml"
                if sync_svg_to_android_vector(svg_file, out_xml):
                    # Якщо раніше цей ресурс був растровим (.png/.webp/.jpg), видаляємо дублікат для AAPT2
                    for ext in (".png", ".webp", ".jpg", ".jpeg"):
                        dup_raster = ANDROID_DRAWABLE_DIR / f"{svg_file.stem}{ext}"
                        if dup_raster.exists():
                            dup_raster.unlink()
                    synced += 1
        print(f"✅ Синхронізовано {synced} спільних SVG-ілюстрацій у Android VectorDrawable XML.")
        subprocess.run(["python3", str(REPO_ROOT / "tools" / "verify_android_resources.py")], check=True)
        return

    # 1. Заповнюємо канонічну папку shared-assets/svg/ (якщо файл ще не створено або --force-xml-to-svg)
    xcassets_index: Dict[str, dict] = {}
    for xml_file in sorted(ANDROID_DRAWABLE_DIR.glob("*.xml")):
        shared_svg = SHARED_SVG_DIR / f"{xml_file.stem}.svg"
        svg_text, w_dp, h_dp, source_kind = convert_drawable_to_svg(xml_file)
        if args.force_xml_to_svg or not shared_svg.exists():
            shared_svg.write_text(svg_text, encoding="utf-8")
        xcassets_index[xml_file.stem] = {
            "svg": f"assets/svg/{xml_file.stem}.svg",
            "widthPt": w_dp,
            "heightPt": h_dp,
            "sourceType": source_kind,
        }

    # Також підхоплюємо будь-які нові .svg, додані дизайнером прямо в shared-assets/svg/!
    for extra_svg in sorted(SHARED_SVG_DIR.glob("*.svg")):
        if extra_svg.stem not in xcassets_index:
            xcassets_index[extra_svg.stem] = {
                "svg": f"assets/svg/{extra_svg.stem}.svg",
                "widthPt": 100.0,
                "heightPt": 100.0,
                "sourceType": "shared-svg",
            }

    # 2. Генеруємо іконки Тосі у shared-assets/icons/ (якщо ще не згенеровані)
    if args.force_xml_to_svg or not (SHARED_ICONS_DIR / "apple-touch-icon-167x167.png").exists():
        render_tosia_app_icons(SHARED_ICONS_DIR)

    # 3. Копіюємо спільні SVG та іконки у робочу теку ipad-app/public/ (вона в .gitignore — нуль дублів у Git!)
    IPAD_SVG_OUT_DIR.mkdir(parents=True, exist_ok=True)
    IPAD_ICONS_OUT_DIR.mkdir(parents=True, exist_ok=True)
    for svg_file in sorted(SHARED_SVG_DIR.glob("*.svg")):
        shutil.copy2(svg_file, IPAD_SVG_OUT_DIR / svg_file.name)
    # Прибираємо застарілі растрові img_*.png у ipad-app/public/assets/svg/, яких уже немає в Android drawable/
    active_rasters = {p.name for p in ANDROID_DRAWABLE_DIR.glob("img_*.png")}
    for stale_png in sorted(IPAD_SVG_OUT_DIR.glob("img_*.png")):
        if stale_png.name not in active_rasters:
            stale_png.unlink()
    for raster_file in sorted(ANDROID_DRAWABLE_DIR.glob("img_*.png")):
        shutil.copy2(raster_file, IPAD_SVG_OUT_DIR / raster_file.name)
    for icon_file in sorted(SHARED_ICONS_DIR.glob("*")):
        shutil.copy2(icon_file, IPAD_ICONS_OUT_DIR / icon_file.name)

    (IPAD_PUBLIC_DIR / "assets" / "xcassets-manifest.json").write_text(
        json.dumps(xcassets_index, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    # 4. Експортуємо спільні звуки з shared-assets/res/raw/*.wav для iPad Web Audio
    audio_manifest = export_all_audio(SHARED_RAW_AUDIO_DIR, IPAD_AUDIO_OUT_DIR)
    m4a_count = sum(1 for v in audio_manifest.values() if ".m4a" in v["file"])
    wav_count = sum(1 for v in audio_manifest.values() if ".wav" in v["file"])

    print(
        f"✅ Спільні асети (shared-assets/) підготовлено для iPadOS 17:\n"
        f"   • Спільні SVG: {len(xcassets_index)} файлів (shared-assets/svg/ ➔ ipad-app/public/assets/svg/)\n"
        f"   • Спільні звуки: {len(audio_manifest)} кліпів із shared-assets/res/raw/ "
        f"({m4a_count} M4A AAC 96kbps + {wav_count} безшовних PCM WAV)\n"
        f"   • Іконки Тосі: 167×167 (iPad Pro 10.5\"), 180×180, 192×192, 512×512"
    )
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "verify_android_resources.py")], check=True)


if __name__ == "__main__":
    main()
