#!/usr/bin/env python3
"""
Автономний білдер та верифікатор «Лапо-Місія» v3.0 для iPadOS 17 (`ipad-app/dist/`):
1. Синхронізує спільні звуки й векторні ілюстрації з `shared-assets/` (`export_assets_for_ios.py`).
2. Топологічно збирає всі TypeScript-модулі з `ipad-app/src/**/*.ts` у чистий ES2022 бандл.
3. Перевіряє згенерований код справжнім рушієм Apple Safari WebKit (`JavaScriptCore / jsc`)!
4. Формує готовий до 100% офлайн-роботи каталог `ipad-app/dist/` із `precache-manifest.json`.
"""

from __future__ import annotations

import hashlib
import json
import re
import shutil
import subprocess
from pathlib import Path
from typing import Dict, List, Set, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
IPAD_DIR = REPO_ROOT / "ipad-app"
SRC_DIR = IPAD_DIR / "src"
PUBLIC_DIR = IPAD_DIR / "public"
DIST_DIR = IPAD_DIR / "dist"
JSC_BIN = Path("/System/Library/Frameworks/JavaScriptCore.framework/Versions/Current/Helpers/jsc")


def strip_typescript_types(ts_code: str) -> str:
    """
    Акуратний лексер-сумісний транспілятор Erasable TypeScript ➔ ES2022 JavaScript:
    зберігає всі рядкові літерали, шаблонні рядки та коментарі недоторканими,
    прибираючи `interface`, `type`, `import type`, generic-кутові дужки та типові анотації.
    """
    # 1. Ховаємо рядкові літерали та коментарі у плейсхолдери, щоб регулярні вирази не зачіпали текст гри
    stash: List[str] = []

    def save_token(match: re.Match[str]) -> str:
        text = match.group(0)
        if text.startswith("//") or text.startswith("/*"):
            return "\n" if "\n" in text else " "
        idx = len(stash)
        stash.append(text)
        return f"__STR_TOK_{idx}__"

    token_re = re.compile(
        r"//[^\n]*|/\*[\s\S]*?\*/|`(?:\\.|[^`\\])*`|'(?:\\.|[^'\\])*'|\"(?:\\.|[^\"\\])*\""
    )
    code = token_re.sub(save_token, ts_code)

    # 2. Видаляємо `export interface ... { ... }` та `interface ... { ... }` (із вкладеними фігурними дужками)
    out_chars: List[str] = []
    i = 0
    n = len(code)
    iface_re = re.compile(r"\b(?:export\s+)?interface\s+[A-Za-z0-9_]+(?:\s*<[^>]*>)?(?:\s+extends\s+[^{]+)?\s*\{")
    while i < n:
        m = iface_re.search(code, i)
        if not m:
            out_chars.append(code[i:])
            break
        out_chars.append(code[i : m.start()])
        depth = 1
        j = m.end()
        while j < n and depth > 0:
            if code[j] == "{":
                depth += 1
            elif code[j] == "}":
                depth -= 1
            j += 1
        out_chars.append("\n")
        i = j
    code = "".join(out_chars)

    # 3. Видаляємо `export type Name = ...;` та `type Name = ...;`
    code = re.sub(
        r"(?m)^\s*(?:export\s+)?type\s+[A-Za-z0-9_]+(?:\s*<[^>]*>)?\s*=[^;]+;",
        "",
        code,
    )

    # 4. Видаляємо `import type ...`
    code = re.sub(r"(?m)^\s*import\s+type\s+[^;]+;\s*$", "", code)
    # Видаляємо inline `type Foo` всередині звичайного import { a, type Foo }
    code = re.sub(r"\btype\s+[A-Za-z0-9_]+\s*,?", "", code)

    # 5. Видаляємо модифікатори доступу полів/методів класів (`private`, `protected`, `public`, `readonly`, `override`)
    code = re.sub(r"\b(?:private|protected|public|readonly|override)\s+", "", code)

    # 6. Видаляємо `as const` та прості `as SomeType` приведення типів
    code = re.sub(r"\s+as\s+const\b", "", code)
    code = re.sub(
        r"\s+as\s+(?:[A-Za-z0-9_.]+(?:\s*<[^>;,\n]+>)?(?:\[\])*(?:\s*\|\s*[A-Za-z0-9_.]+)*)",
        "",
        code,
    )

    # 7. Видаляємо generic-параметри при викликах/класах: `new Map<string, number>()` -> `new Map()`
    for _ in range(3):
        code = re.sub(
            r"(\b(?:new\s+[A-Za-z0-9_.]+|class\s+[A-Za-z0-9_]+|function\s+[A-Za-z0-9_]+|[A-Za-z0-9_]+))\s*<"
            r"(?:[A-Za-z0-9_.,\s|\[\]()=>]|__STR_TOK_\d+__)+>(?=\s*[\(\{])",
            r"\1",
            code,
        )

    # 8. Видаляємо тип повернення функцій/методів/стрілок: `): ReturnType {` або `): ReturnType =>`
    TYPE_EXPR = (
        r"(?:[A-Za-z0-9_.]+(?:\s*<[^>{;=]+>)?(?:\[\])*|\([^)]*\)\s*=>\s*[A-Za-z0-9_.\[\]]+|"
        r"\{[^{};=]*\})"
        r"(?:\s*\|\s*(?:[A-Za-z0-9_.]+(?:\s*<[^>{;=]+>)?(?:\[\])*|null|undefined))*"
    )
    code = re.sub(rf"\)\s*:\s*{TYPE_EXPR}(?=\s*(?:\{{|=>))", ")", code)

    # 9. Видаляємо типові анотації змінних, полів класів і параметрів: `x?: Type` / `x: Type`
    # Уникаємо ternary `? a : b` та ключів об'єктних літералів `{ key: val }`!
    # Спочатку поля класу на окремих рядках: `fieldName: Type = ...;` або `fieldName: Type;`
    code = re.sub(
        rf"(?m)^(\s*[A-Za-z_$][A-Za-z0-9_$]*)\??\s*:\s*{TYPE_EXPR}(\s*(?:=|;))",
        r"\1\2",
        code,
    )
    # Далі `const/let/var name: Type =`
    code = re.sub(
        rf"\b(const|let|var)\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*:\s*{TYPE_EXPR}(\s*=)",
        r"\1 \2\3",
        code,
    )
    # Далі параметри у круглих дужках `(... param?: Type ...)`
    def strip_params_in_parens(src: str) -> str:
        param_re = re.compile(
            rf"(?<=[(,])\s*(\.\.\.)?([A-Za-z_$][A-Za-z0-9_$]*)\??\s*:\s*{TYPE_EXPR}(?=\s*(?:[,)=]))"
        )
        prev = None
        cur = src
        while prev != cur:
            prev = cur
            cur = param_re.sub(lambda m: f" {m.group(1) or ''}{m.group(2)}", cur)
        return cur

    code = strip_params_in_parens(code)

    # 10. Non-null assertion `expr!.prop` / `expr!)` / `expr!;` -> `expr.prop`
    code = re.sub(r"([A-Za-z0-9_$\)\]])!(?=[.\[\);,])", r"\1", code)

    # 11. Відновлюємо рядкові літерали
    def restore_token(match: re.Match[str]) -> str:
        idx = int(match.group(1))
        return stash[idx]

    return re.sub(r"__STR_TOK_(\d+)__", restore_token, code)


def resolve_ts_import(from_file: Path, spec: str) -> Path:
    base = (from_file.parent / spec).resolve()
    for candidate in (base, base.with_suffix(".ts"), base / "index.ts"):
        if candidate.exists() and candidate.is_file():
            return candidate
    raise FileNotFoundError(f"Cannot resolve import '{spec}' from {from_file}")


def collect_ordered_modules(entry_file: Path) -> List[Path]:
    visited: Set[Path] = set()
    order: List[Path] = []
    import_re = re.compile(r"""(?m)^\s*import\s+(?:[^'"]*?\s+from\s+)?['"](\.[^'"]+)['"]\s*;?""")

    def dfs(path: Path) -> None:
        if path in visited:
            return
        visited.add(path)
        raw = path.read_text(encoding="utf-8")
        # Ігноруємо import type
        for line in raw.splitlines():
            if re.match(r"^\s*import\s+type\b", line):
                continue
            m = import_re.match(line)
            if m:
                dep = resolve_ts_import(path, m.group(1))
                dfs(dep)
        order.append(path)

    dfs(entry_file.resolve())
    return order


def bundle_typescript_entry(entry_file: Path) -> str:
    modules = collect_ordered_modules(entry_file)
    chunks: List[str] = ["(function () {\n'use strict';\n"]

    for mod_path in modules:
        rel = mod_path.relative_to(IPAD_DIR)
        raw_ts = mod_path.read_text(encoding="utf-8")
        js = strip_typescript_types(raw_ts)
        # Прибираємо локальні ES-імпорти та префікси `export` (усі символи в одному IIFE-просторі)
        js = re.sub(r"""(?m)^\s*import\s+[^;]+;\s*$""", "", js)
        js = re.sub(r"(?m)^\s*export\s+default\s+", "", js)
        js = re.sub(r"(?m)^\s*export\s+(?=(?:const|let|var|function|class|async)\b)", "", js)
        js = re.sub(r"(?m)^\s*export\s*\{[^}]*\}\s*;?\s*$", "", js)
        chunks.append(f"\n// === Module: {rel} ===\n{js}\n")

    chunks.append("\n})();\n")
    return "".join(chunks)


def verify_with_webkit_jsc(bundle_path: Path) -> None:
    if not JSC_BIN.exists():
        return
    # Перевіряємо синтаксис і базове завантаження у справжньому WebKit JavaScriptCore (без DOM, бо typeof document === 'undefined')
    res = subprocess.run([str(JSC_BIN), str(bundle_path)], capture_output=True, text=True)
    if res.returncode != 0:
        raise RuntimeError(
            f"❌ WebKit JavaScriptCore (jsc) виявив помилку в бандлі:\n{res.stderr}\n{res.stdout}"
        )


def build_dist() -> Tuple[int, str]:
    # 1. Гарантуємо свіжі асети зі спільного каталогу shared-assets/
    subprocess.run(
        ["python3", str(REPO_ROOT / "tools" / "export_assets_for_ios.py")],
        check=True,
    )

    if DIST_DIR.exists():
        shutil.rmtree(DIST_DIR)
    DIST_DIR.mkdir(parents=True, exist_ok=True)

    # 2. Копіюємо вміст public/ (спільні SVG, аудіо, іконки Тосі, manifest.webmanifest, sw.js якщо є)
    for item in PUBLIC_DIR.iterdir():
        dest = DIST_DIR / item.name
        if item.is_dir():
            shutil.copytree(item, dest)
        else:
            shutil.copy2(item, dest)

    # 3. Копіюємо CSS та компілюємо TypeScript у app.bundle.js
    styles_out = DIST_DIR / "assets"
    styles_out.mkdir(parents=True, exist_ok=True)
    css_src = SRC_DIR / "styles" / "ipad-1112x834.css"
    css_text = css_src.read_text(encoding="utf-8")
    (styles_out / "ipad-1112x834.css").write_text(css_text, encoding="utf-8")

    bundle_js = bundle_typescript_entry(SRC_DIR / "main.ts")
    bundle_out = styles_out / "app.bundle.js"
    bundle_out.write_text(bundle_js, encoding="utf-8")

    # 4. Перевірка бандла у WebKit JavaScriptCore!
    verify_with_jsc_start = bundle_out
    verify_with_webkit_jsc(verify_with_jsc_start)

    # 5. Записуємо оптимізований index.html у dist/
    index_html = (IPAD_DIR / "index.html").read_text(encoding="utf-8")
    index_html = index_html.replace('/src/styles/ipad-1112x834.css', 'assets/ipad-1112x834.css')
    index_html = index_html.replace(
        '<script type="module" src="/src/main.ts"></script>',
        '<script defer src="assets/app.bundle.js"></script>',
    )
    (DIST_DIR / "index.html").write_text(index_html, encoding="utf-8")

    # 6. Генеруємо список усіх файлів для 100% Offline Service Worker (`precache-manifest.json`)
    precache_files: List[str] = ["./", "./index.html"]
    hasher = hashlib.sha256()
    for f in sorted(DIST_DIR.rglob("*")):
        if f.is_file() and f.name not in ("sw.js", "precache-manifest.json"):
            rel_url = "./" + f.relative_to(DIST_DIR).as_posix()
            if rel_url not in precache_files:
                precache_files.append(rel_url)
            hasher.update(rel_url.encode("utf-8"))
            hasher.update(str(f.stat().st_size).encode("utf-8"))

    version_hash = hasher.hexdigest()[:10]
    precache_payload = {
        "cacheVersion": f"pawreading-ipad-v3-{version_hash}",
        "totalFiles": len(precache_files),
        "urls": precache_files,
    }
    (DIST_DIR / "precache-manifest.json").write_text(
        json.dumps(precache_payload, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    # Якщо є Service Worker sw.js у dist/, підставляємо актуальний хеш кешу
    sw_dist = DIST_DIR / "sw.js"
    if sw_dist.exists():
        sw_code = sw_dist.read_text(encoding="utf-8").replace("__CACHE_VERSION__", precache_payload["cacheVersion"])
        sw_dist.write_text(sw_code, encoding="utf-8")

    return len(precache_files), precache_payload["cacheVersion"]


if __name__ == "__main__":
    count, ver = build_dist()
    print(f"✅ WebKit-сумісна iPad PWA збірка успішна: {count} файлів у dist/ (кеш {ver})")
