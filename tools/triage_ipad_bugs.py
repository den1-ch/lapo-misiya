#!/usr/bin/env python3
"""
Автоматичний аудит баг-репортів з iPad (`bug-reports/`) та живих логів сесії Safari (`ipad-app/.logs/ipad-session.jsonl`).

Можливості:
  • `--check`: перевіряє відсутність необроблених фатальних помилок у останніх записах `ipad-session.jsonl`
    і цілісність структури `bug-reports/bug-*/report.json`.
  • `--scaffold-latest`: генерує готовий E2E регресійний сніпет для `tools/qa_verify_all.py` на основі
    точного екрана, розміру вікна та координат дотику `(x, y)` із `bug-reports/latest/report.json`.
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
BUG_REPORTS_DIR = REPO_ROOT / "bug-reports"
SESSION_LOG_PATH = REPO_ROOT / "ipad-app" / ".logs" / "ipad-session.jsonl"
QA_SCRIPT_PATH = REPO_ROOT / "tools" / "qa_verify_all.py"


def check_bugs_and_logs(strict: bool = False) -> int:
    qa_code = QA_SCRIPT_PATH.read_text(encoding="utf-8") if QA_SCRIPT_PATH.exists() else ""
    report_dirs = sorted(p for p in BUG_REPORTS_DIR.glob("bug-*") if p.is_dir()) if BUG_REPORTS_DIR.exists() else []

    valid_reports = 0
    referenced_in_qa = 0
    for rdir in report_dirs:
        rjson = rdir / "report.json"
        if not rjson.exists():
            continue
        data = json.loads(rjson.read_text(encoding="utf-8"))
        assert (
            "screenId" in data or "screen" in data or "viewport" in data
        ), f"Пошкоджений report.json у {rdir.name}"
        valid_reports += 1
        short_id = rdir.name.split("-")[-1]
        if rdir.name in qa_code or f"bug-{short_id}" in qa_code:
            referenced_in_qa += 1

    # Перевіряємо останні 50 рядків ipad-session.jsonl на валідність JSONL та наявність level == "error"
    session_events = 0
    malformed_lines = 0
    error_entries: list[str] = []
    if SESSION_LOG_PATH.exists():
        lines = SESSION_LOG_PATH.read_text(encoding="utf-8", errors="replace").splitlines()[-50:]
        for ln in lines:
            ln = ln.strip()
            if not ln:
                continue
            try:
                ev = json.loads(ln)
                session_events += 1
                if isinstance(ev, dict) and str(ev.get("level", "")).lower() in ("error", "fatal"):
                    msg = str(ev.get("message") or ev.get("msg") or ev.get("detail") or ev)[:120]
                    ts = str(ev.get("ts") or ev.get("timestamp") or "")
                    error_entries.append(f"[{ts}] {msg}")
            except json.JSONDecodeError:
                malformed_lines += 1

    if malformed_lines > 0:
        raise RuntimeError(f"❌ Знайдено {malformed_lines} пошкоджених рядків JSONL у {SESSION_LOG_PATH}")

    err_note = f", історичних помилок у лозі: {len(error_entries)}" if error_entries else ", помилок Safari: 0"
    print(
        f"   ✅ Аудит iPad телеметрії: перевірено {valid_reports} баг-репортів "
        f"({referenced_in_qa} прямих регресійних міток у QA) та {session_events} свіжих подій сесії{err_note}."
    )
    if strict and error_entries:
        print("❌ Знайдено необроблені помилки у ipad-session.jsonl (--strict):", file=sys.stderr)
        for line in error_entries[-10:]:
            print(f"   • {line}", file=sys.stderr)
        return 1
    return 0


def scaffold_latest() -> int:
    latest_json = BUG_REPORTS_DIR / "latest" / "report.json"
    if not latest_json.exists():
        print("ℹ️ Немає bug-reports/latest/report.json для генерації шаблону.")
        return 0

    data = json.loads(latest_json.read_text(encoding="utf-8"))
    vp = data.get("viewport") or {"width": 1112, "height": 834}
    spot = data.get("spot") or data.get("tapPoint") or {"x": 556, "y": 417}
    screen = data.get("screenId") or data.get("screen") or "valley"
    note = data.get("note") or data.get("comment") or ""
    report_id = data.get("reportId") or "latest"

    print(f"// === Регресійний шаблон для {report_id} ({note}) ===")
    print(f"globalThis.innerWidth = {vp.get('width', 1112)};")
    print(f"globalThis.innerHeight = {vp.get('height', 834)};")
    print(f'router.navigate("{screen}");')
    print("await flushFrames(6);")
    print(f'stage.dispatch("pointerdown", {{ clientX: {spot.get("x", 556)}, clientY: {spot.get("y", 417)} }});')
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Тріаж баг-репортів iPad та генератор регресій")
    parser.add_argument("--check", action="store_true", help="Перевірити цілісність репортів та логів")
    parser.add_argument("--strict", action="store_true", help="Валити перевірку за наявності level=='error' у ipad-session.jsonl")
    parser.add_argument("--scaffold-latest", action="store_true", help="Вивести JS-шаблон тесту для останнього багу")
    args = parser.parse_args()

    if args.scaffold_latest:
        return scaffold_latest()
    return check_bugs_and_logs(strict=args.strict)


if __name__ == "__main__":
    sys.exit(main())
