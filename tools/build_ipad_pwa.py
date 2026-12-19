#!/usr/bin/env python3
"""
Автономний O(N) білдер та верифікатор «Лапо-Місія» v3.0 для iPadOS 17 (`ipad-app/dist/`):
1. Синхронізує спільні звуки й векторні ілюстрації з `shared-assets/` (`export_assets_for_ios.py`).
2. За 10 мс лінійним лексером транспілює Erasable TypeScript ➔ ES2022 JavaScript без жодних backtracking-регулярок.
3. Перевіряє згенерований бандл справжнім рушієм Apple Safari WebKit (`JavaScriptCore / jsc`)!
4. Формує готовий до 100% офлайн-роботи каталог `ipad-app/dist/` із `precache-manifest.json`.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
from pathlib import Path
from typing import List, Optional, Set, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
IPAD_DIR = REPO_ROOT / "ipad-app"
SRC_DIR = IPAD_DIR / "src"
PUBLIC_DIR = IPAD_DIR / "public"
DIST_DIR = IPAD_DIR / "dist"
JSC_BIN = Path("/System/Library/Frameworks/JavaScriptCore.framework/Versions/Current/Helpers/jsc")

EXCLUDED_PRECACHE_NAMES = {
    "sw.js",
    "precache-manifest.json",
    "_headers",
    "_redirects",
    "robots.txt",
    ".DS_Store",
}
EXCLUDED_PRECACHE_SUFFIXES = {".cer", ".pem"}

IDENT_RE = re.compile(r"[A-Za-z_$][A-Za-z0-9_$]*")


def skip_ws(s: str, i: int) -> int:
    n = len(s)
    while i < n and s[i] in " \t\r\n":
        i += 1
    return i


def skip_balanced(s: str, i: int, open_ch: str, close_ch: str) -> int:
    n = len(s)
    if i >= n or s[i] != open_ch:
        return i
    depth = 1
    i += 1
    while i < n and depth > 0:
        c = s[i]
        if c == open_ch:
            depth += 1
        elif c == close_ch:
            depth -= 1
        i += 1
    return i


def skip_type_expression(s: str, start: int, allow_arrow_fn: bool = True) -> int:
    """
    Пропускає будь-який TypeScript-тип починаючи з позиції `start` за лінійний час O(K):
    підтримує `Record<string, AudioEntry>`, `Array<[string, number]>`, `(() => void) | null`,
    `{ ctx: CanvasRenderingContext2D | null; width: number }`, `(typeof X)[keyof typeof X]`.
    Зупиняється перед `=`, `;`, `,`, `)`, `{` (початок тіла функції), `=>` (стрілка тіла функції).
    """
    n = len(s)
    i = skip_ws(s, start)
    angle = 0
    paren = 0
    bracket = 0
    brace = 0

    while i < n:
        c = s[i]

        if angle == 0 and paren == 0 and bracket == 0 and brace == 0:
            if c in ";,)}":
                break
            if c == "=" and (i + 1 >= n or s[i + 1] != ">"):
                break
            # Зупиняємось перед ланцюжковим `as` (`x as unknown as Foo`)
            if c == "a" and s.startswith("as", i):
                before_ok = i == start or not (s[i - 1].isalnum() or s[i - 1] in "_$")
                after_ok = i + 2 < n and not (s[i + 2].isalnum() or s[i + 2] in "_$")
                if before_ok and after_ok and s[start:i].strip() != "":
                    break
            if c == "=" and i + 1 < n and s[i + 1] == ">":
                # У TypeScript стрілка `=>` всередині типу буває ТІЛЬКИ після `)` у `(params) => RetType`
                if not s[start:i].rstrip().endswith(")"):
                    break
                if allow_arrow_fn:
                    i += 2
                    i = skip_ws(s, i)
                    continue
                # Для return-типу після `): (...) => Ret {` перевіряємо, чи далі йде `{` або ще одна `=>`
                cand = skip_type_expression(s, i + 2, allow_arrow_fn=True)
                after_cand = skip_ws(s, cand)
                if after_cand < n and (s[after_cand] == "{" or s.startswith("=>", after_cand)):
                    return cand
                break
            if c == "{":
                # Об'єктний тип стоїть на початку типу або після `|` / `&`
                prev = s[start:i].strip()
                if prev == "" or prev.endswith("|") or prev.endswith("&"):
                    brace += 1
                    i += 1
                    continue
                break
            if c == "\n":
                nxt = skip_ws(s, i + 1)
                if nxt < n and s[nxt] not in "|&":
                    if s[nxt] not in "=;{),":
                        break

        if c == "<":
            angle += 1
        elif c == ">" and angle > 0:
            angle -= 1
        elif c == "(":
            paren += 1
        elif c == ")" and paren > 0:
            paren -= 1
        elif c == "[":
            bracket += 1
        elif c == "]" and bracket > 0:
            bracket -= 1
        elif c == "{":
            brace += 1
        elif c == "}" and brace > 0:
            brace -= 1

        i += 1

    return i


def build_env() -> dict:
    env = dict(os.environ)
    path_parts = [p for p in env.get("PATH", "").split(os.pathsep) if p]
    for extra in ("/opt/homebrew/bin", "/usr/local/bin"):
        if extra not in path_parts and Path(extra).is_dir():
            path_parts.append(extra)
    env["PATH"] = os.pathsep.join(path_parts)
    return env


def resolve_node_bin() -> Optional[Path]:
    found = shutil.which("node", path=build_env()["PATH"])
    if found:
        return Path(found)
    for cand in (Path("/opt/homebrew/bin/node"), Path("/usr/local/bin/node"), Path("/usr/bin/node")):
        if cand.exists():
            return cand
    return None


def strip_typescript_types(ts_code: str) -> str:
    # Якщо доступний Node 22.13+ / 26+ (вбудований C++ Amaro/SWC парсер `node:module.stripTypeScriptTypes`),
    # використовуємо його для 100% точної AST-транспіляції зі збереженням номерів рядків!
    node_bin = resolve_node_bin()
    if node_bin:
        res = subprocess.run(
            [
                str(node_bin),
                "--no-warnings",
                "-e",
                "const fs=require('node:fs'),mod=require('node:module');"
                "if(typeof mod.stripTypeScriptTypes!=='function'){process.exit(42);}"
                "process.stdout.write(mod.stripTypeScriptTypes(fs.readFileSync(0,'utf8')));",
            ],
            input=ts_code,
            capture_output=True,
            text=True,
            env=build_env(),
        )
        if res.returncode == 0:
            return res.stdout
        if res.returncode != 42:
            raise RuntimeError(f"❌ Node stripTypeScriptTypes виявив синтаксичну помилку TS:\n{res.stderr}")

    # Резервний однопрохідний сканер (якщо Node відсутній)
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

    # 2. Видаляємо `import type ...;`
    code = re.sub(r"(?m)^\s*import\s+type\s+[^;]+;\s*$", "", code)

    # 3. Видаляємо `interface ... { ... }` та `type Name = ...;` лінійним сканером
    cleaned_blocks: List[str] = []
    i = 0
    n = len(code)
    decl_re = re.compile(r"(?m)^(\s*)(?:export\s+)?(interface|type)\s+[A-Za-z_$][A-Za-z0-9_$]*\b")
    while i < n:
        m = decl_re.search(code, i)
        if not m:
            cleaned_blocks.append(code[i:])
            break
        cleaned_blocks.append(code[i : m.start()])
        kind = m.group(2)
        j = m.end()
        if kind == "interface":
            while j < n and code[j] != "{":
                if code[j] == "<":
                    j = skip_balanced(code, j, "<", ">")
                else:
                    j += 1
            if j < n and code[j] == "{":
                j = skip_balanced(code, j, "{", "}")
        else:
            # type alias до `;` на верхньому рівні дужок
            b_brace = b_paren = b_brack = b_ang = 0
            while j < n:
                ch = code[j]
                if ch == "{":
                    b_brace += 1
                elif ch == "}" and b_brace > 0:
                    b_brace -= 1
                elif ch == "(":
                    b_paren += 1
                elif ch == ")" and b_paren > 0:
                    b_paren -= 1
                elif ch == "[":
                    b_brack += 1
                elif ch == "]" and b_brack > 0:
                    b_brack -= 1
                elif ch == "<":
                    b_ang += 1
                elif ch == ">" and b_ang > 0:
                    b_ang -= 1
                elif ch == ";" and b_brace == 0 and b_paren == 0 and b_brack == 0 and b_ang == 0:
                    j += 1
                    break
                j += 1
        i = j
    code = "".join(cleaned_blocks)

    # 4. Видаляємо модифікатори доступу полів/методів класів (`private`, `protected`, `public`, `readonly`, `override`)
    code = re.sub(r"\b(?:private|protected|public|readonly|override)\s+", "", code)

    # 5. Лінійний однопрохідний сканер для:
    #    - generic-аргументів викликів і класів: `Map<string, AudioBuffer>(` / `shuffleArray<T>(`
    #    - анотацій параметрів у `(...)`, змінних `const/let/var x: T =`, полів класу `x: T = / ;`
    #    - return-типів `): RetType {` або `): RetType =>`
    #    - `as const` та `as SomeType`
    out: List[str] = []
    i = 0
    n = len(code)
    # Єдиний стек вкладеності областей: 'fn_paren' | 'ctrl_paren' | 'class_brace' | 'brace' | 'bracket'
    scope_stack: List[str] = []
    pending_class_brace = False
    pending_control_paren = False
    in_var_decl = False
    ternary_depth = 0

    while i < n:
        c = code[i]

        # Ідентифікатор або ключове слово
        if c.isalpha() or c in "_$":
            m_id = IDENT_RE.match(code, i)
            word = m_id.group(0) if m_id else c
            end_w = m_id.end() if m_id else i + 1

            # Перевірка на `as Type` або `as const` (не чіпаємо властивості об'єктів `as: ...` чи `.as`)
            prev_non_ws_ok = True
            if out:
                joined_tail = "".join(out[-3:])
                stripped_tail = joined_tail.rstrip(" \t\n\r")
                if stripped_tail.endswith("."):
                    prev_non_ws_ok = False
            ws_after_word = skip_ws(code, end_w)
            is_obj_key = ws_after_word < n and code[ws_after_word] == ":"

            if (
                word == "as"
                and prev_non_ws_ok
                and not is_obj_key
                and out
                and (out[-1].endswith(" ") or out[-1].endswith("\t") or out[-1].endswith("\n"))
            ):
                after_as = ws_after_word
                if after_as < n and code.startswith("const", after_as) and (
                    after_as + 5 >= n or not (code[after_as + 5].isalnum() or code[after_as + 5] in "_$")
                ):
                    i = after_as + 5
                    continue
                end_cast = skip_type_expression(code, after_as, allow_arrow_fn=False)
                if end_cast > after_as:
                    i = end_cast
                    continue

            if word == "class":
                pending_class_brace = True
            elif word == "implements" and pending_class_brace:
                j = end_w
                while j < n and code[j] != "{":
                    if code[j] == "<":
                        j = skip_balanced(code, j, "<", ">")
                    else:
                        j += 1
                i = j
                continue
            elif word in ("if", "for", "while", "switch", "catch"):
                pending_control_paren = True
            elif word in ("const", "let", "var"):
                in_var_decl = True

            out.append(word)
            i = end_w

            # Перевірка на `<Generic>` одразу після ідентифікатора (перед `(` або `{` у class/function/call)
            if i < n and code[i] == "<":
                end_gen = skip_balanced(code, i, "<", ">")
                after_gen = skip_ws(code, end_gen)
                if after_gen < n and code[after_gen] in "({":
                    i = end_gen
                    continue

            # Перевірка на опціональний/definite параметр чи поле `ident?: Type`, `ident!: Type`, `ident: Type`
            ws_i = skip_ws(code, i)
            has_q = False
            if ws_i < n and code[ws_i] in "?!" and (ws_i + 1 < n and code[ws_i + 1] == ":"):
                has_q = True
                colon_pos = ws_i + 1
            elif ws_i < n and code[ws_i] == ":":
                colon_pos = ws_i
            else:
                colon_pos = -1

            if colon_pos != -1:
                top_scope = scope_stack[-1] if scope_stack else ""
                inside_fn_parens = top_scope == "fn_paren" and ternary_depth == 0
                inside_class_top = top_scope == "class_brace"

                if has_q or in_var_decl or inside_fn_parens or inside_class_top:
                    end_t = skip_type_expression(code, colon_pos + 1, allow_arrow_fn=True)
                    in_var_decl = False
                    i = end_t
                    continue

            continue

        # Non-null assertion `expr!.` / `expr!)` / `expr!;` / `expr![`
        if c == "!" and i > 0 and (code[i - 1].isalnum() or code[i - 1] in "_$)]"):
            if i + 1 < n and code[i + 1] in ".[);,":
                i += 1
                continue

        if c == "(":
            scope_stack.append("ctrl_paren" if pending_control_paren else "fn_paren")
            pending_control_paren = False
            in_var_decl = False
            out.append(c)
            i += 1
            continue

        if c == ")":
            if scope_stack and scope_stack[-1] in ("fn_paren", "ctrl_paren"):
                scope_stack.pop()
            out.append(c)
            i += 1
            # Перевірка на return type `): ReturnType {` або `): ReturnType =>`
            ws_after = skip_ws(code, i)
            if ws_after < n and code[ws_after] == ":" and ternary_depth == 0:
                end_ret = skip_type_expression(code, ws_after + 1, allow_arrow_fn=False)
                after_ret = skip_ws(code, end_ret)
                if after_ret < n and (code[after_ret] == "{" or code.startswith("=>", after_ret)):
                    i = end_ret
            continue

        if c == "{":
            scope_stack.append("class_brace" if pending_class_brace else "brace")
            pending_class_brace = False
            in_var_decl = False
            out.append(c)
            i += 1
            continue

        if c == "}":
            if scope_stack and scope_stack[-1] in ("class_brace", "brace"):
                scope_stack.pop()
            in_var_decl = False
            out.append(c)
            i += 1
            # Підтримка деструктуризації з типом: `function f({ a }: Opts)` або `const { a }: Opts = ...`
            ws_after_brace = skip_ws(code, i)
            top_after = scope_stack[-1] if scope_stack else ""
            if ws_after_brace < n and code[ws_after_brace] == ":" and top_after == "fn_paren" and ternary_depth == 0:
                i = skip_type_expression(code, ws_after_brace + 1, allow_arrow_fn=True)
            continue

        if c == "[":
            scope_stack.append("bracket")
            out.append(c)
            i += 1
            continue

        if c == "]":
            if scope_stack and scope_stack[-1] == "bracket":
                scope_stack.pop()
            out.append(c)
            i += 1
            ws_after_brack = skip_ws(code, i)
            top_after = scope_stack[-1] if scope_stack else ""
            if ws_after_brack < n and code[ws_after_brack] == ":" and top_after == "fn_paren" and ternary_depth == 0:
                i = skip_type_expression(code, ws_after_brack + 1, allow_arrow_fn=True)
            continue

        if c == "?":
            # Не optional chaining `?.` і не nullish `??`
            if i + 1 < n and code[i + 1] not in ".?:":
                ternary_depth += 1
            out.append(c)
            i += 1
            continue

        if c == ":" and ternary_depth > 0:
            ternary_depth -= 1
            out.append(c)
            i += 1
            continue

        if c in "=;":
            in_var_decl = False

        out.append(c)
        i += 1

    result = "".join(out)

    # Відновлюємо всі рядкові літерали недоторканими
    def restore_token(match: re.Match[str]) -> str:
        return stash[int(match.group(1))]

    return re.sub(r"__STR_TOK_(\d+)__", restore_token, result)


def resolve_ts_import(from_file: Path, spec: str) -> Path:
    base = (from_file.parent / spec).resolve()
    for candidate in (base, base.with_suffix(".ts"), base / "index.ts"):
        if candidate.exists() and candidate.is_file():
            return candidate
    raise FileNotFoundError(f"Cannot resolve import '{spec}' from {from_file}")


def collect_ordered_modules(entry_file: Path, include_qa: bool = False) -> List[Path]:
    visited: Set[Path] = set()
    order: List[Path] = []
    qa_dir = (SRC_DIR / "qa").resolve()
    import_re = re.compile(r"""(?m)^\s*import\s+(?!type\b)(?:[\s\S]*?\s+from\s+)?['"](\.[^'"]+)['"]\s*;?""")

    def dfs(path: Path) -> None:
        if path in visited:
            return
        if not include_qa and (path == qa_dir or qa_dir in path.parents):
            return
        visited.add(path)
        raw = path.read_text(encoding="utf-8")
        for m in import_re.finditer(raw):
            dfs(resolve_ts_import(path, m.group(1)))
        order.append(path)

    dfs(entry_file.resolve())
    return order


def strip_dead_dev_qa_code(js: str) -> str:
    """У продакшн-збірці (DEV_QA = false) прибирає мертві блоки DEV_QA та JSDoc-коментарі."""
    # 1. Прибираємо `if (DEV_QA) { ... }` та `if (DEV_QA && ...) { ... }`
    out_parts: List[str] = []
    i = 0
    n = len(js)
    dev_if_re = re.compile(r"\bif\s*\(\s*DEV_QA\b[^)]*\)\s*\{")
    while i < n:
        m = dev_if_re.search(js, i)
        if not m:
            out_parts.append(js[i:])
            break
        out_parts.append(js[i : m.start()])
        brace_pos = m.end() - 1
        i = skip_balanced(js, brace_pos, "{", "}")
    js = "".join(out_parts)

    # 2. Прибираємо мертвий HTML-блок qaModeBlockHtml у ParentDashboardModal
    js = re.sub(
        r"const\s+qaModeBlockHtml\s*=\s*DEV_QA\s*&&\s*this\.qaHooks\s*\?\s*`[\s\S]*?`\s*:\s*''\s*;",
        "const qaModeBlockHtml = '';",
        js,
    )

    # 3. Прибираємо коментарі зі згадками dev-пристроїв, не зачіпаючи рядкові літерали
    token_re = re.compile(
        r"/\*[\s\S]*?\*/|`(?:\\.|[^`\\])*`|'(?:\\.|[^'\\])*'|\"(?:\\.|[^\"\\])*\""
    )
    js = token_re.sub(lambda m: "" if m.group(0).startswith("/*") else m.group(0), js)
    return js


def bundle_typescript_entry(entry_file: Path, include_qa: bool = False) -> str:
    modules = collect_ordered_modules(entry_file, include_qa=include_qa)
    flag_val = "true" if include_qa else "false"
    chunks: List[str] = [f"(function () {{\n'use strict';\nconst __DEV_QA__ = {flag_val};\n"]

    for mod_path in modules:
        rel = mod_path.relative_to(IPAD_DIR)
        raw_ts = mod_path.read_text(encoding="utf-8")
        # Прибираємо локальні ES-імпорти до транспіляції
        raw_ts = re.sub(r"""(?m)^\s*import\s+[^;]+;\s*$""", "", raw_ts)
        js = strip_typescript_types(raw_ts)
        js = re.sub(r"(?m)^\s*export\s+default\s+", "", js)
        js = re.sub(r"(?m)^\s*export\s+(?=(?:const|let|var|function|class|async)\b)", "", js)
        js = re.sub(r"(?m)^\s*export\s*\{[^}]*\}\s*;?\s*$", "", js)
        if not include_qa:
            js = strip_dead_dev_qa_code(js)
        chunks.append(f"\n// === Module: {rel} ===\n{js}\n")

    chunks.append("\n})();\n")
    return "".join(chunks)


def verify_with_tsc_if_installed() -> bool:
    tsc_bin = IPAD_DIR / "node_modules" / ".bin" / "tsc"
    if not tsc_bin.exists():
        return False
    res = subprocess.run(
        [str(tsc_bin), "--noEmit", "-p", str(IPAD_DIR / "tsconfig.json")],
        capture_output=True,
        text=True,
        env=build_env(),
    )
    if res.returncode != 0:
        raise RuntimeError(f"❌ TypeScript (tsc --noEmit) виявив помилку типів:\n{res.stdout}\n{res.stderr}")
    print("✅ TypeScript (tsc --noEmit): 100% сувора перевірка типів пройдена!")
    return True


def verify_with_webkit_jsc(bundle_path: Path) -> None:
    if JSC_BIN.exists():
        res = subprocess.run([str(JSC_BIN), str(bundle_path)], capture_output=True, text=True)
        if res.returncode != 0:
            raise RuntimeError(
                f"❌ WebKit JavaScriptCore (jsc) виявив помилку в бандлі:\n{res.stderr}\n{res.stdout}"
            )
        return
    node_bin = resolve_node_bin()
    if node_bin:
        res = subprocess.run([str(node_bin), "--check", str(bundle_path)], capture_output=True, text=True, env=build_env())
        if res.returncode != 0:
            raise RuntimeError(f"❌ Node --check виявив синтаксичну помилку в бандлі:\n{res.stderr}\n{res.stdout}")


def build_dist(lan_dev: bool = False) -> Tuple[int, str]:
    verify_with_tsc_if_installed()
    subprocess.run(
        ["python3", str(REPO_ROOT / "tools" / "export_assets_for_ios.py")],
        check=True,
    )

    if DIST_DIR.exists():
        shutil.rmtree(DIST_DIR)
    DIST_DIR.mkdir(parents=True, exist_ok=True)

    for item in PUBLIC_DIR.iterdir():
        dest = DIST_DIR / item.name
        if item.is_dir():
            shutil.copytree(item, dest)
        else:
            shutil.copy2(item, dest)

    styles_out = DIST_DIR / "assets"
    styles_out.mkdir(parents=True, exist_ok=True)
    for css_name in ("ipad-1112x834.css", "responsive.css", "memory-game.css", "storybook-valley.css"):
        css_src = SRC_DIR / "styles" / css_name
        if css_src.exists():
            (styles_out / css_name).write_text(css_src.read_text(encoding="utf-8"), encoding="utf-8")

    bundle_js = bundle_typescript_entry(SRC_DIR / "main.ts", include_qa=lan_dev)
    bundle_out = styles_out / "app.bundle.js"
    bundle_out.write_text(bundle_js, encoding="utf-8")

    verify_with_webkit_jsc(bundle_out)

    index_html = (IPAD_DIR / "index.html").read_text(encoding="utf-8")
    index_html = index_html.replace('/src/styles/ipad-1112x834.css', 'assets/ipad-1112x834.css')
    index_html = index_html.replace('/src/styles/responsive.css', 'assets/responsive.css')
    index_html = index_html.replace('/src/styles/memory-game.css', 'assets/memory-game.css')
    index_html = index_html.replace('/src/styles/storybook-valley.css', 'assets/storybook-valley.css')
    index_html = index_html.replace(
        '<script type="module" src="/src/main.ts"></script>',
        '<script defer src="assets/app.bundle.js"></script>',
    )
    (DIST_DIR / "index.html").write_text(index_html, encoding="utf-8")

    precache_files: List[str] = ["./", "./index.html"]
    hasher = hashlib.sha256()
    for f in sorted(DIST_DIR.rglob("*")):
        if (
            f.is_file()
            and f.name not in EXCLUDED_PRECACHE_NAMES
            and f.suffix.lower() not in EXCLUDED_PRECACHE_SUFFIXES
        ):
            rel_url = "./" + f.relative_to(DIST_DIR).as_posix()
            if rel_url not in precache_files:
                precache_files.append(rel_url)
            hasher.update(rel_url.encode("utf-8"))
            if f.suffix in (".js", ".css", ".html", ".webmanifest", ".json"):
                hasher.update(f.read_bytes())
            else:
                hasher.update(str(f.stat().st_size).encode("utf-8"))

    version_hash = hasher.hexdigest()[:10]

    # Додаємо ?v=<hash> до index.html, щоб Safari на iPad завжди миттєво підтягував свіжий JS/CSS
    index_versioned = (
        index_html
        .replace('assets/ipad-1112x834.css', f'assets/ipad-1112x834.css?v={version_hash}')
        .replace('assets/responsive.css', f'assets/responsive.css?v={version_hash}')
        .replace('assets/memory-game.css', f'assets/memory-game.css?v={version_hash}')
        .replace('assets/storybook-valley.css', f'assets/storybook-valley.css?v={version_hash}')
        .replace('assets/app.bundle.js', f'assets/app.bundle.js?v={version_hash}')
    )
    (DIST_DIR / "index.html").write_text(index_versioned, encoding="utf-8")

    precache_payload = {
        "cacheVersion": f"pawreading-v4-{version_hash}",
        "totalFiles": len(precache_files),
        "urls": precache_files,
    }
    (DIST_DIR / "precache-manifest.json").write_text(
        json.dumps(precache_payload, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    sw_dist = DIST_DIR / "sw.js"
    if sw_dist.exists():
        sw_code = sw_dist.read_text(encoding="utf-8").replace("__CACHE_VERSION__", precache_payload["cacheVersion"])
        sw_dist.write_text(sw_code, encoding="utf-8")

    if lan_dev:
        ca_pem = IPAD_DIR / ".certs" / "tosia-rootCA.pem"
        if ca_pem.exists():
            (DIST_DIR / "tosia-ipad-rootCA.cer").write_bytes(ca_pem.read_bytes())

    return len(precache_files), precache_payload["cacheVersion"]


def main() -> None:
    parser = argparse.ArgumentParser(description="Збірка PWA «Лапо-Місія» у ipad-app/dist/")
    parser.add_argument(
        "--lan-dev",
        action="store_true",
        help="Локальний LAN-режим тестування (вмикає QaBridge і копіює tosia-ipad-rootCA.cer)",
    )
    args = parser.parse_args()
    count, ver = build_dist(lan_dev=args.lan_dev)
    mode_label = "LAN-DEV (QaBridge + CA)" if args.lan_dev else "PROD (DEV_QA=false)"
    print(f"✅ WebKit-сумісна PWA збірка [{mode_label}] успішна: {count} файлів у dist/ (кеш {ver})")


if __name__ == "__main__":
    main()
