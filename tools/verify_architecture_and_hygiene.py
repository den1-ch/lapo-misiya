#!/usr/bin/env python3
"""
Автоматична перевірка архітектури, лімітів коду та гігієни скриптів («Лапо-Місія»).

Перевірки Етапу 1 (завжди активні):
  1. 4-рівнева ієрархія залежностей (`Рівень 4 → 3 → 2 → 1`) у `ipad-app/src/` та Android Java.
  2. Гігієна скриптів у `tools/` (і `scripts/`): нуль персональних шляхів і маркерів секретів.
  3. Ліміт розміру файлів (`≤ 500` рядків для нових `.ts`/`.css`/`.java` + Legacy Cap ratchet).

Опціональна перевірка Етапу 2 (`--prod-hygiene`, для продакшн-збірки Cloudflare Pages):
  4. Нуль dev-витоків у `ipad-app/dist/` (`QaBridge`, `/__qa/`, `?qa=1`, `iPad Pro 10.5`, `.cer`/`.pem`)
     та безпечні виключення Service Worker (`/_headers`, `/_redirects`, `/robots.txt`, `/cdn-cgi/`).
"""

import argparse
import re
import sys
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
IPAD_SRC = REPO_ROOT / "ipad-app" / "src"
IPAD_DIST = REPO_ROOT / "ipad-app" / "dist"
ANDROID_JAVA_ROOT = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading"

MAX_NEW_FILE_LINES = 500

AUTOGEN_EXEMPT_FILES: Set[str] = {
    "ipad-app/src/data/LevelRepository.ts",
    "app/src/main/java/com/reading/pawreading/data/LevelRepository.java",
}

# Поточний розмір існуючих legacy-файлів (> 500 рядків) + буфер 20 рядків на точкові багфікси.
# Додавання нових великих підсистем у ці файли заборонено — виносьте їх в окремі модулі.
LEGACY_LINE_CAPS: Dict[str, int] = {
    "ipad-app/src/screens/ValleyHomeScreen.ts": 1371,
    "ipad-app/src/qa/QaBridge.ts": 797,
    "ipad-app/src/screens/WordBuilderScreen.ts": 781,
    "ipad-app/src/styles/ipad-1112x834.css": 760,
    "ipad-app/src/views/BridgeRiverCanvas.ts": 740,
    "ipad-app/src/screens/SyllableBridgeScreen.ts": 726,
    "ipad-app/src/screens/SyllableTrainScreen.ts": 674,
    "ipad-app/src/views/AdventureValleyCanvas.ts": 545,
    "ipad-app/src/audio/SoundManager.ts": 522,
    "app/src/main/java/com/reading/pawreading/ui/WordBuilderActivity.java": 877,
    "app/src/main/java/com/reading/pawreading/ui/view/BridgeRiverView.java": 846,
    "app/src/main/java/com/reading/pawreading/ui/SyllableBridgeActivity.java": 763,
    "app/src/main/java/com/reading/pawreading/ui/SyllableTrainActivity.java": 608,
}

TS_IMPORT_RE = re.compile(r"""(?:import|export)\s+(?:type\s+)?[\s\S]*?\s+from\s+['"]([^'"]+)['"]""")
JAVA_IMPORT_RE = re.compile(r"""^\s*import\s+(?:static\s+)?(com\.reading\.pawreading\.[A-Za-z0-9_.*]+)\s*;""", re.MULTILINE)


def _rel(path: Path) -> str:
    return path.relative_to(REPO_ROOT).as_posix()


def _strip_block_comments(text: str) -> str:
    return re.sub(r"/\*[\s\S]*?\*/", "", text)


def _strip_line_comments(text: str) -> str:
    return re.sub(r"//[^\n]*", "", text)


def _ts_layer(rel_inside_src: str) -> Optional[int]:
    top = rel_inside_src.split("/", 1)[0]
    if rel_inside_src == "main.ts":
        return None  # Composition Root
    if top == "qa":
        return 99  # Ізольований dev/QA-модуль
    if top == "data":
        return 1
    if top in {"ports", "engine", "audio"}:
        return 2
    if top == "views":
        return 3
    if top == "screens":
        return 4
    return None


def _resolve_ts_target(source_file: Path, spec: str) -> Optional[str]:
    if not spec.startswith("."):
        return None
    raw = (source_file.parent / spec).resolve()
    candidates = [raw, raw.with_suffix(".ts"), raw / "index.ts"]
    for cand in candidates:
        if cand.exists() and cand.is_file():
            try:
                return cand.relative_to(IPAD_SRC.resolve()).as_posix()
            except ValueError:
                return None
    try:
        return raw.relative_to(IPAD_SRC.resolve()).as_posix()
    except ValueError:
        return None


def _find_cycles(graph: Dict[str, Set[str]]) -> List[List[str]]:
    visited: Set[str] = set()
    stack: Set[str] = set()
    path: List[str] = []
    cycles: List[List[str]] = []

    def dfs(node: str) -> None:
        visited.add(node)
        stack.add(node)
        path.append(node)
        for nxt in sorted(graph.get(node, set())):
            if nxt not in graph:
                continue
            if nxt in stack:
                idx = path.index(nxt)
                cycles.append(path[idx:] + [nxt])
            elif nxt not in visited:
                dfs(nxt)
        path.pop()
        stack.remove(node)

    for node in sorted(graph):
        if node not in visited:
            dfs(node)
    return cycles


def check_ts_architecture() -> List[str]:
    errors: List[str] = []
    screen_graph: Dict[str, Set[str]] = {}

    for ts_file in sorted(IPAD_SRC.rglob("*.ts")):
        rel_src = ts_file.relative_to(IPAD_SRC).as_posix()
        src_layer = _ts_layer(rel_src)
        if src_layer is None:
            continue
        if src_layer == 4:
            screen_graph.setdefault(rel_src, set())

        cleaned = _strip_line_comments(_strip_block_comments(ts_file.read_text(encoding="utf-8")))
        for match in TS_IMPORT_RE.finditer(cleaned):
            spec = match.group(1)
            target_rel = _resolve_ts_target(ts_file, spec)
            if not target_rel:
                continue
            tgt_layer = _ts_layer(target_rel)
            if tgt_layer is None:
                continue

            if src_layer in {1, 2, 3}:
                if tgt_layer == 99:
                    errors.append(f"[TS Рівень {src_layer}] {_rel(ts_file)} не може імпортувати dev-модуль {target_rel}")
                elif tgt_layer > src_layer:
                    errors.append(
                        f"[TS Рівень {src_layer} → {tgt_layer}] Заборонений імпорт вгору: "
                        f"{_rel(ts_file)} → ipad-app/src/{target_rel}"
                    )
            if src_layer == 3 and target_rel in {"data/ProgressManager.ts", "screens/ScreenRouter.ts"}:
                errors.append(
                    f"[TS Рівень 3] View {_rel(ts_file)} не має звертатися напряму до {target_rel}"
                )
            if src_layer == 4 and tgt_layer == 4:
                screen_graph[rel_src].add(target_rel)

    for cycle in _find_cycles(screen_graph):
        errors.append(f"[TS Рівень 4] Циклічний імпорт між екранами: {' → '.join(cycle)}")
    return errors


def _java_layer_from_rel(rel_inside_pkg: str) -> Optional[int]:
    parts = rel_inside_pkg.split("/")
    if parts[0] == "data":
        return 1
    if parts[0] in {"ports", "audio"}:
        return 2
    if parts[0] == "ui" and len(parts) >= 2 and parts[1] == "util":
        return 2
    if parts[0] == "ui" and len(parts) >= 2 and parts[1] == "view":
        return 3
    if parts[0] == "ui":
        return 4
    return None


def _java_target_layer(fqcn: str) -> Tuple[Optional[int], str]:
    suffix = fqcn.removeprefix("com.reading.pawreading.")
    if suffix in {"R", "BuildConfig"} or suffix.startswith("R."):
        return None, suffix
    parts = suffix.split(".")
    if parts[0] == "data":
        return 1, suffix
    if parts[0] in {"ports", "audio"}:
        return 2, suffix
    if parts[0] == "ui" and len(parts) >= 2 and parts[1] == "util":
        return 2, suffix
    if parts[0] == "ui" and len(parts) >= 2 and parts[1] == "view":
        return 3, suffix
    if parts[0] == "ui":
        return 4, suffix
    return None, suffix


def check_java_architecture() -> List[str]:
    errors: List[str] = []
    ui_graph: Dict[str, Set[str]] = {}

    for java_file in sorted(ANDROID_JAVA_ROOT.rglob("*.java")):
        rel_pkg = java_file.relative_to(ANDROID_JAVA_ROOT).as_posix()
        src_layer = _java_layer_from_rel(rel_pkg)
        if src_layer is None:
            continue
        cls_key = rel_pkg.removesuffix(".java").replace("/", ".")
        if src_layer == 4:
            ui_graph.setdefault(cls_key, set())

        cleaned = _strip_line_comments(_strip_block_comments(java_file.read_text(encoding="utf-8")))
        for match in JAVA_IMPORT_RE.finditer(cleaned):
            fqcn = match.group(1)
            tgt_layer, suffix = _java_target_layer(fqcn)
            if tgt_layer is None:
                continue

            if src_layer in {1, 2, 3} and tgt_layer > src_layer:
                errors.append(
                    f"[Java Рівень {src_layer} → {tgt_layer}] Заборонений імпорт вгору: "
                    f"{_rel(java_file)} → {fqcn}"
                )
            if src_layer == 3 and suffix == "data.ProgressManager":
                errors.append(
                    f"[Java Рівень 3] View {_rel(java_file)} не має звертатися напряму до {fqcn}"
                )
            if src_layer == 4 and tgt_layer == 4 and suffix != cls_key:
                ui_graph[cls_key].add(suffix)

    for cycle in _find_cycles(ui_graph):
        errors.append(f"[Java Рівень 4] Циклічний імпорт між Activity/UI: {' → '.join(cycle)}")
    return errors


def check_script_hygiene() -> List[str]:
    errors: List[str] = []
    personal_path_re = re.compile(r"(" + "/" + r"Users/[A-Za-z0-9._-]+|" + r"C:\\" + r"Users\\[A-Za-z0-9._-]+)")
    secret_patterns = [
        ("Google API key", re.compile(r"\bAI" + r"za[0-9A-Za-z_-]{35}\b")),
        ("OpenAI/Stripe key", re.compile(r"\bsk" + r"-[A-Za-z0-9]{20,}\b")),
        ("GitHub PAT", re.compile(r"\bghp" + r"_[A-Za-z0-9]{20,}\b")),
        ("Private key block", re.compile(r"-----BEGIN " + r"(?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
    ]

    scan_dirs = [REPO_ROOT / "tools", REPO_ROOT / "scripts"]
    exts = {".py", ".sh", ".js", ".mjs", ".ts"}
    for base in scan_dirs:
        if not base.exists():
            continue
        for fpath in sorted(base.rglob("*")):
            if not fpath.is_file() or fpath.suffix not in exts:
                continue
            text = fpath.read_text(encoding="utf-8", errors="ignore")
            for idx, line in enumerate(text.splitlines(), start=1):
                if personal_path_re.search(line):
                    errors.append(f"[Гігієна скриптів] Захардкоджений персональний шлях у {_rel(fpath)}:{idx}")
                for label, pattern in secret_patterns:
                    if pattern.search(line):
                        errors.append(f"[Гігієна скриптів] Підозрілий секрет ({label}) у {_rel(fpath)}:{idx}")
    return errors


def check_file_size_limits() -> List[str]:
    errors: List[str] = []
    targets: List[Path] = []
    targets.extend(sorted(IPAD_SRC.rglob("*.ts")))
    targets.extend(sorted(IPAD_SRC.rglob("*.css")))
    targets.extend(sorted(ANDROID_JAVA_ROOT.rglob("*.java")))

    for fpath in targets:
        rel = _rel(fpath)
        if rel in AUTOGEN_EXEMPT_FILES:
            continue
        line_count = len(fpath.read_text(encoding="utf-8").splitlines())
        cap = LEGACY_LINE_CAPS.get(rel, MAX_NEW_FILE_LINES)
        if line_count > cap:
            if rel in LEGACY_LINE_CAPS:
                errors.append(
                    f"[Legacy Cap] {rel} виріс до {line_count} рядків (ліміт {cap}) — "
                    f"винесіть нову функціональність в окремий модуль."
                )
            else:
                errors.append(
                    f"[Ліміт розміру] {rel} має {line_count} рядків (максимум {MAX_NEW_FILE_LINES}) — "
                    f"декомпозуйте файл на менші модулі."
                )
    return errors


def check_prod_hygiene() -> List[str]:
    errors: List[str] = []
    if not IPAD_DIST.exists():
        return [f"[Prod Hygiene] Каталог {_rel(IPAD_DIST)} не знайдено — спершу зберіть PWA."]

    for cert in sorted(IPAD_DIST.rglob("*")):
        if cert.is_file() and cert.suffix.lower() in {".cer", ".pem"}:
            errors.append(f"[Prod Hygiene] Локальний сертифікат у prod dist/: {_rel(cert)}")

    forbidden_tokens = [
        ("QaBridge", "QaBridge"),
        ("/__qa/", "/__qa/"),
        ("?qa=1", "?qa=1"),
        ("Режим тестування", "Режим тестування"),
        ('iPad Pro 10.5"', 'iPad Pro 10.5"'),
    ]
    for fpath in sorted(IPAD_DIST.rglob("*")):
        if not fpath.is_file() or fpath.suffix.lower() not in {".js", ".html", ".json"}:
            continue
        text = fpath.read_text(encoding="utf-8", errors="ignore")
        for label, token in forbidden_tokens:
            if token in text:
                errors.append(f"[Prod Hygiene] Dev-витік `{label}` у {_rel(fpath)}")

    headers_path = IPAD_DIST / "_headers"
    if not headers_path.exists():
        errors.append("[Prod Hygiene] Відсутній dist/_headers для Cloudflare Pages")
    else:
        headers_text = headers_path.read_text(encoding="utf-8", errors="ignore")
        if "noindex" in headers_text.lower():
            errors.append("[Prod Hygiene] dist/_headers не повинен містити noindex для публічного запуску")
    if not (IPAD_DIST / "robots.txt").exists():
        errors.append("[Prod Hygiene] Відсутній dist/robots.txt")

    sw_path = IPAD_DIST / "sw.js"
    if sw_path.exists():
        sw_text = sw_path.read_text(encoding="utf-8", errors="ignore")
        if "/cdn-cgi/" not in sw_text:
            errors.append("[Prod Hygiene] dist/sw.js не містить виключення для `/cdn-cgi/`")
        if "AbortController" not in sw_text:
            errors.append("[Prod Hygiene] dist/sw.js не містить таймауту `AbortController`")
        if "!fresh.redirected" not in sw_text or "fresh.type === 'basic'" not in sw_text:
            errors.append("[Prod Hygiene] dist/sw.js має кешувати навігацію лише при `!fresh.redirected && fresh.type === 'basic'`")
    precache_path = IPAD_DIST / "precache-manifest.json"
    if precache_path.exists():
        manifest_text = precache_path.read_text(encoding="utf-8", errors="ignore")
        for cf_file in ("_headers", "_redirects", "robots.txt"):
            if cf_file in manifest_text:
                errors.append(f"[Prod Hygiene] {cf_file} не має потрапляти в dist/precache-manifest.json")
    return errors


def main() -> None:
    parser = argparse.ArgumentParser(description="Перевірка архітектури, лімітів коду та гігієни скриптів")
    parser.add_argument(
        "--prod-hygiene",
        action="store_true",
        help="Увімкнути Етап 2: перевірка чистоти продакшн-збірки dist/ для Cloudflare Pages",
    )
    args = parser.parse_args()

    errors: List[str] = []
    errors.extend(check_ts_architecture())
    errors.extend(check_java_architecture())
    errors.extend(check_script_hygiene())
    errors.extend(check_file_size_limits())
    if args.prod_hygiene:
        errors.extend(check_prod_hygiene())

    if errors:
        print("❌ Виявлено порушення архітектури або гігієни коду:", file=sys.stderr)
        for err in errors:
            print(f"   • {err}", file=sys.stderr)
        sys.exit(1)

    mode = " + Prod Hygiene (dist/)" if args.prod_hygiene else ""
    print(f"   ✅ 4-рівнева архітектура (TS + Java), ліміти файлів (≤500 / Legacy Cap) та гігієна tools/{mode} — 0 порушень!")


if __name__ == "__main__":
    main()
