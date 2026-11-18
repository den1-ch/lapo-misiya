#!/usr/bin/env python3
"""
Встановлює локальний Git pre-commit хук (`.git/hooks/pre-commit`),
який автоматично запускає `python3 tools/qa_verify_all.py` перед кожним комітом.
"""

from pathlib import Path
import stat

REPO_ROOT = Path(__file__).resolve().parent.parent
HOOK_PATH = REPO_ROOT / ".git" / "hooks" / "pre-commit"

HOOK_SCRIPT = """#!/bin/sh
set -e
echo "🛡️ [pre-commit] Перевірка проєкту через tools/qa_verify_all.py..."
python3 tools/qa_verify_all.py
"""


def main() -> None:
    HOOK_PATH.parent.mkdir(parents=True, exist_ok=True)
    HOOK_PATH.write_text(HOOK_SCRIPT, encoding="utf-8")
    HOOK_PATH.chmod(HOOK_PATH.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
    print(f"✅ Git pre-commit хук встановлено: {HOOK_PATH}")


if __name__ == "__main__":
    main()
