#!/usr/bin/env python3
"""
Перевірка цілісності ресурсів Android (захист від помилок збірки AAPT2 без необхідності повного запуску Gradle):
  1. Відсутність дублікатів ресурсів між `app/src/main/res` та `shared-assets/res` (зокрема `raw/*.wav`)
     та всередині `drawable/` (наприклад, одночасного існування `.xml` і `.png` з одним іменем).
  2. Валідність синтаксису всіх `.xml` файлів у `app/src/main/res/`.
  3. Відсутність битих посилань `R.drawable.*`, `R.raw.*`, `R.layout.*` у Java-коді та `@drawable/*`, `@raw/*`, `@layout/*` у XML.
"""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
RES_DIRS = [
    REPO_ROOT / "app" / "src" / "main" / "res",
    REPO_ROOT / "shared-assets" / "res",
]
JAVA_DIR = REPO_ROOT / "app" / "src" / "main" / "java"

STEM_RESOURCE_TYPES = {
    "drawable",
    "mipmap",
    "layout",
    "raw",
    "xml",
    "anim",
    "animator",
    "color",
    "menu",
}


def verify() -> int:
    errors: list[str] = []
    seen: dict[tuple[str, str], Path] = {}
    available: dict[str, set[str]] = {
        "drawable": set(),
        "raw": set(),
        "layout": set(),
        "mipmap": set(),
    }

    # 1. Scan for duplicate resources across all sourceSets + validate XML syntax
    xml_count = 0
    for base in RES_DIRS:
        if not base.exists():
            continue
        for subdir in sorted(base.iterdir()):
            if not subdir.is_dir():
                continue
            rtype = subdir.name.split("-")[0]
            qualifier = subdir.name
            for f in sorted(subdir.iterdir()):
                if f.name.startswith(".") or not f.is_file():
                    continue
                res_id = f.stem if rtype in STEM_RESOURCE_TYPES else f.name
                # Within the same qualifier directory (e.g. `raw` or `drawable`), duplicate stems break AAPT2
                key = (qualifier, res_id)
                if key in seen:
                    errors.append(
                        f"DUPLICATE RESOURCE [{qualifier}/{res_id}]: "
                        f"{seen[key].relative_to(REPO_ROOT)} <-> {f.relative_to(REPO_ROOT)}"
                    )
                else:
                    seen[key] = f

                if rtype in available:
                    available[rtype].add(f.stem)

                if f.suffix.lower() == ".xml":
                    xml_count += 1
                    try:
                        ET.parse(f)
                    except ET.ParseError as exc:
                        errors.append(f"INVALID XML [{f.relative_to(REPO_ROOT)}]: {exc}")

    # 2. Guard specifically against audio files (.wav / .m4a) placed in app/src/main/res/raw/
    app_raw_dir = REPO_ROOT / "app" / "src" / "main" / "res" / "raw"
    if app_raw_dir.exists():
        for audio_file in sorted(list(app_raw_dir.glob("*.wav")) + list(app_raw_dir.glob("*.m4a"))):
            errors.append(
                f"FORBIDDEN AUDIO LOCATION: {audio_file.relative_to(REPO_ROOT)} — "
                f"all audio files (.wav/.m4a) must live ONLY in shared-assets/res/raw/"
            )

    # 3. Check Java R.<type>.<name> references
    for jf in sorted(JAVA_DIR.rglob("*.java")):
        txt = jf.read_text(encoding="utf-8")
        for rtype in ("drawable", "raw", "layout"):
            for m in re.finditer(rf"\bR\.{rtype}\.([A-Za-z0-9_]+)\b", txt):
                name = m.group(1)
                if name not in available[rtype]:
                    errors.append(
                        f"MISSING RESOURCE R.{rtype}.{name} referenced in {jf.relative_to(REPO_ROOT)}"
                    )

    # 4. Check XML @<type>/<name> references
    for xf in sorted((REPO_ROOT / "app" / "src" / "main" / "res").rglob("*.xml")):
        txt = xf.read_text(encoding="utf-8")
        for rtype in ("drawable", "raw", "layout"):
            for m in re.finditer(rf"@{rtype}/([A-Za-z0-9_]+)", txt):
                name = m.group(1)
                if name not in available[rtype]:
                    errors.append(
                        f"MISSING RESOURCE @{rtype}/{name} referenced in {xf.relative_to(REPO_ROOT)}"
                    )

    if errors:
        print("❌ Виявлено помилки ресурсів Android:", file=sys.stderr)
        for err in errors:
            print(f"   • {err}", file=sys.stderr)
        return 1

    print(
        f"✅ Ресурси Android валідні: 0 дублікатів, 0 відсутніх посилань, "
        f"{xml_count} XML-файлів перевірено ({len(available['drawable'])} drawable, {len(available['raw'])} raw)."
    )
    return 0


if __name__ == "__main__":
    sys.exit(verify())
