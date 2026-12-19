#!/usr/bin/env python3
"""
Залізний Авто-Тест «Лапо-Місія» v3.0 (`tools/qa_verify_all.py` — Фаза 2 QA Plan):

Проганяє 7 незалежних рівнів захисту від регресій менш ніж за 3 секунди:
  [Gate 1] TypeScript, Node Check & Web Vitest V8 Coverage:
           • перевіряє erasable TS-синтаксис через `node` (у `--full` або без `tsc`)
           • автоматично запускає суворий `tsc --noEmit` і `npm run test:coverage` (Vitest + пороги V8 coverage), щойно встановлено `ipad-app/node_modules`
  [Gate 2] Цілісність спільних ресурсів Android (`LevelRepository.java`) + iPad (`ipad-app/src/`):
           • 100% збіг усіх `snd_*`, `word_*`, `prompt_*` з реальними `.wav` у `shared-assets/res/raw/`
           • 100% збіг усіх `svgPath(...)` та `assets/svg/*.svg` із файлами у `shared-assets/svg/`
  [Gate 3] Продакшн-збірка PWA + Service Worker + Precache Manifest:
           • збирає `ipad-app/dist/`, перевіряє наявність усіх 174 файлів із `precache-manifest.json`
           • валідує `dist/sw.js` у рушії Apple Safari WebKit (`jsc`)
  [Gate 4] 120Hz ProMotion фізика та алгоритми Українського Букваря:
           • ідентичність пружини `Spring1D` між 60Hz та 120Hz (`drift < 0.0001`)
           • поділ на склади (`КІТ`, `МА-МА`, `ПО-ЇЗД`, `Ї-ЖАК`)
           • захист `ProgressManager` від вимкнення всіх 4 раундів
  [Gate 5] Повна інтерактивна E2E-симуляція всіх 6 екранів + модалок + `🐞 QaBridge` у WebKit (`jsc`):
           • кліки, перемикання режимів `1 • Місток / 2 • Острови`, помилкові й правильні відповіді,
             розумні підказки, зчеплення потяга, складання слів у 4 раундах, `BubblePartyOverlay`,
             `ParentDashboardModal` та генерація візуального баг-репорту `QaBridge`!
  [Gate 6] Android Java 17 JVM Unit-тести та аудит баг-репортів iPad (`triage_ipad_bugs.py --check`).
  [Gate 7] Архітектура та гігієна коду (`verify_architecture_and_hygiene.py`):
           • 4-рівнева ієрархія залежностей (`4 → 3 → 2 → 1`), ліміти файлів (≤500 / Legacy Cap),
             чистота скриптів (`tools/`, `scripts/`), плюс опціонально `--prod-hygiene` для `dist/`.
"""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path
from typing import List, Optional, Set

REPO_ROOT = Path(__file__).resolve().parent.parent
IPAD_DIR = REPO_ROOT / "ipad-app"
SRC_DIR = IPAD_DIR / "src"
DIST_DIR = IPAD_DIR / "dist"
SHARED_RAW_DIR = REPO_ROOT / "shared-assets" / "res" / "raw"
SHARED_SVG_DIR = REPO_ROOT / "shared-assets" / "svg"
ANDROID_LEVEL_REPO = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "data" / "LevelRepository.java"
JSC_BIN = Path("/System/Library/Frameworks/JavaScriptCore.framework/Versions/Current/Helpers/jsc")

# Заморожений мінімальний перелік випущених слів (v5.13, 60 слів) — захист наліпок і прогресу гравців
RELEASED_TARGET_WORDS_V5_13: Set[str] = {
    # Раунд 1 (20 слів)
    "КІТ", "ПЕС", "ЛЕВ", "КИТ", "ЛИС", "РАК", "СІК", "ОСА", "МАК", "ДІМ",
    "ЖУК", "СИР", "МЕД", "ЛІС", "НІС", "РОТ", "ОКО", "СУП", "ЧАЙ", "ЛІД",
    # Раунд 2 (12 слів)
    "МАМА", "ТАТО", "БАБА", "ДІДО", "КАША", "ЛЯЛЯ", "КИЦЯ", "ЛАПА", "РУКА", "НОГА", "КОЗА", "МИША",
    # Раунд 3 (13 слів)
    "РИБА", "СОВА", "ЖАБА", "ВОДА", "КОЛО", "ЗИМА", "ЛІТО", "НЕБО", "МОРЕ", "ГОРА", "МУХА", "ДИНЯ", "МИЛО",
    # Раунд 4 (10 слів)
    "ЇЖАК", "ПОЇЗД", "ҐАВА", "ЯМА", "БАНАН", "ЛИМОН", "КАВУН", "КОТИК", "ПЕСИК", "РАНОК",
    # Раунд 5 (5 слів)
    "МАШИНА", "МАЛИНА", "КОРОВА", "МОЛОКО", "РАКЕТА",
}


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


def _run_node_ts_syntax_check(node_bin: Path, ts_files: List[Path]) -> None:
    batch_script = (
        "const fs=require('node:fs'),mod=require('node:module');"
        "if(typeof mod.stripTypeScriptTypes!=='function'){process.exit(42);}"
        "for(const f of process.argv.slice(1)){"
        "try{mod.stripTypeScriptTypes(fs.readFileSync(f,'utf8'));}"
        "catch(e){console.error(f+': '+(e&&e.message?e.message:e));process.exit(1);}"
        "}"
    )
    res = subprocess.run(
        [str(node_bin), "--no-warnings", "-e", batch_script, *[str(tf) for tf in ts_files]],
        capture_output=True,
        text=True,
        env=build_env(),
    )
    if res.returncode == 0:
        print(f"   ✅ Node ({node_bin}) перевірив erasable TS-синтаксис усіх {len(ts_files)} файлів за 1 прохід.")
        return
    if res.returncode == 42:
        for tf in ts_files:
            r = subprocess.run([str(node_bin), "--check", str(tf)], capture_output=True, text=True, env=build_env())
            if r.returncode != 0:
                raise RuntimeError(f"❌ Node TypeScript syntax error у {tf.relative_to(REPO_ROOT)}:\n{r.stderr}")
        print(f"   ✅ Node ({node_bin}) перевірив синтаксис усіх {len(ts_files)} TypeScript-файлів.")
        return
    raise RuntimeError(f"❌ Node TypeScript syntax error:\n{res.stderr or res.stdout}")


def gate_1_typescript_checks(require_tsc: bool, fast: bool = False) -> None:
    print("🔍 [Gate 1/7] Перевірка TypeScript модулів та Web Vitest V8 Coverage...")
    ts_files = sorted(SRC_DIR.rglob("*.ts"))
    assert ts_files, "Не знайдено жодного .ts файлу в ipad-app/src/"

    tsc_bin = IPAD_DIR / "node_modules" / ".bin" / "tsc"
    node_bin = resolve_node_bin()
    if node_bin and not (fast and tsc_bin.exists()):
        _run_node_ts_syntax_check(node_bin, ts_files)

    if tsc_bin.exists():
        res = subprocess.run(
            [str(tsc_bin), "--noEmit", "-p", str(IPAD_DIR / "tsconfig.json")],
            capture_output=True,
            text=True,
            env=build_env(),
        )
        if res.returncode != 0:
            raise RuntimeError(f"❌ Суворий TypeScript (tsc --noEmit) знайшов помилки:\n{res.stdout}\n{res.stderr}")
        print("   ✅ Суворий компілятор `tsc --noEmit`: 0 помилок типів!")
    elif require_tsc:
        raise RuntimeError("❌ Прапорець --require-tsc увімкнено, але ipad-app/node_modules ще не встановлено (`cd ipad-app && npm install`).")
    else:
        print("   ℹ️  `ipad-app/node_modules` ще не встановлено — щоб увімкнути `tsc --noEmit`, виконайте раз: `cd ipad-app && npm install`")

    vitest_bin = IPAD_DIR / "node_modules" / ".bin" / "vitest"
    if vitest_bin.exists():
        res_cov = subprocess.run(
            [str(vitest_bin), "run", "--coverage"],
            cwd=str(IPAD_DIR),
            capture_output=True,
            text=True,
            env=build_env(),
        )
        if res_cov.returncode != 0:
            raise RuntimeError(
                f"❌ Web Vitest / пороги V8 coverage (`npm run test:coverage`) провалилися:\n{res_cov.stdout}\n{res_cov.stderr}"
            )
        summary_bits: List[str] = []
        for line in res_cov.stdout.splitlines():
            stripped = line.strip()
            if stripped.startswith("Tests ") and "passed" in stripped:
                summary_bits.append(re.sub(r"\s+", " ", stripped))
            elif stripped.startswith("All files "):
                cols = [c.strip() for c in stripped.split("|")]
                if len(cols) >= 5:
                    summary_bits.append(f"V8 lines {cols[4]}% / branches {cols[2]}%")
        details = f" ({'; '.join(summary_bits)})" if summary_bits else ""
        print(f"   ✅ Web Vitest + V8 coverage (`npm run test:coverage`){details}: усі тести й пороги пройдено!")
    elif require_tsc:
        raise RuntimeError(
            "❌ Прапорець --require-tsc увімкнено, але `vitest` не встановлено в ipad-app/node_modules (`cd ipad-app && npm install`)."
        )
    else:
        print("   ℹ️  `vitest` ще не встановлено — щоб увімкнути V8 coverage у Gate 1, виконайте раз: `cd ipad-app && npm install`")


def verify_kids_policy_ts() -> None:
    """Сканує всі дитячі екрани та views у TypeScript на відсутність зовнішніх URL і target=\"_blank\"."""
    excluded_screens = {"ParentDashboardModal.ts", "ScreenRouter.ts"}
    forbidden_tokens = ("http://", "https://", "mailto:", 'target="_blank"', "target='_blank'")
    targets: List[Path] = []
    for p in sorted((SRC_DIR / "screens").glob("*.ts")):
        if p.name not in excluded_screens:
            targets.append(p)
    targets.extend(sorted((SRC_DIR / "views").glob("*.ts")))

    violations: List[str] = []
    for path in targets:
        lower_txt = path.read_text(encoding="utf-8").lower()
        rel = path.relative_to(REPO_ROOT).as_posix()
        for tok in forbidden_tokens:
            if tok in lower_txt:
                violations.append(f"{rel} містить заборонений токен `{tok}`")

    if violations:
        raise RuntimeError("❌ Порушення Kids Policy у дитячих TypeScript екранах/views:\n  • " + "\n  • ".join(violations))
    print(f"   ✅ Kids Policy TS скан: перевірено {len(targets)} дитячих екранів/views — 0 зовнішніх посилань!")


def verify_storage_and_dictionary_contract() -> None:
    """Захищає збережений прогрес гравців (ключі сховища, _headers, заборона clear/removeItem та 60 випущених слів)."""
    errors: List[str] = []
    java_data = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "data"

    # 1. Незмінність продакшн-ключів сховища на Web TS та Android Java
    key_checks = [
        (SRC_DIR / "data" / "ProgressManager.ts", ("'paw_reading_progress_v3'",)),
        (SRC_DIR / "data" / "FamilyPhotoStore.ts", ("'paw_reading_family_photos_v1'",)),
        (SRC_DIR / "audio" / "AudioPreloadQueue.ts", ("'paw_reading_muted_v1'",)),
        (java_data / "ProgressManager.java", ('"paw_reading_progress"', '"total_stars"', '"unlocked_words"')),
        (java_data / "FamilyPhotoStore.java", ('"family_photos"',)),
    ]
    for fpath, required_tokens in key_checks:
        txt = fpath.read_text(encoding="utf-8")
        rel = fpath.relative_to(REPO_ROOT).as_posix()
        for tok in required_tokens:
            if tok not in txt:
                errors.append(f"Контракт сховища: у {rel} відсутній обов'язковий ключ {tok}!")

    # 2. Заборона Clear-Site-Data у ipad-app/public/_headers
    headers_path = IPAD_DIR / "public" / "_headers"
    if not headers_path.exists():
        errors.append("Відсутній ipad-app/public/_headers!")
    elif "clear-site-data" in headers_path.read_text(encoding="utf-8").lower():
        errors.append("Заборонено заголовок Clear-Site-Data у ipad-app/public/_headers (стирає прогрес гравців)!")

    # 3. Заборона localStorage.clear() та removeItem('paw_reading_progress_v3') у ipad-app/src/
    clear_re = re.compile(r"\blocalStorage\s*\.\s*clear\s*\(")
    remove_progress_re = re.compile(r"removeItem\s*\(\s*['\"]paw_reading_progress_v3['\"]\s*\)")
    remove_storage_key_re = re.compile(r"removeItem\s*\(\s*STORAGE_KEY\s*\)")
    for ts_file in sorted(SRC_DIR.rglob("*.ts")):
        txt = ts_file.read_text(encoding="utf-8")
        rel = ts_file.relative_to(REPO_ROOT).as_posix()
        if clear_re.search(txt):
            errors.append(f"Заборонено localStorage.clear() у {rel}!")
        if remove_progress_re.search(txt):
            errors.append(f"Заборонено removeItem('paw_reading_progress_v3') у {rel}!")
        if ts_file.name == "ProgressManager.ts" and remove_storage_key_re.search(txt):
            errors.append(f"Заборонено removeItem(STORAGE_KEY) у {rel}!")

    # 4. Захист 60 випущених базових слів у shared-assets/content/curriculum.json
    cur_path = REPO_ROOT / "shared-assets" / "content" / "curriculum.json"
    cur_data = json.loads(cur_path.read_text(encoding="utf-8"))
    current_words = {str(w["word"]) for w in cur_data.get("words", []) if isinstance(w, dict) and "word" in w}
    migrations = cur_data.get("wordMigrations", {})
    if not isinstance(migrations, dict):
        errors.append("У curriculum.json поле wordMigrations має бути словником {oldWord: newWord}!")
        migrations = {}

    missing_released: List[str] = []
    for released_word in sorted(RELEASED_TARGET_WORDS_V5_13):
        if released_word in current_words:
            continue
        migrated_target = migrations.get(released_word)
        if not (isinstance(migrated_target, str) and migrated_target in current_words):
            missing_released.append(released_word)
    if missing_released:
        errors.append(
            "Видалено або перейменовано без міграції випущені слова в curriculum.json: "
            + ", ".join(missing_released)
        )

    if errors:
        raise RuntimeError("❌ Порушено Контракт збереження прогресу та словника:\n  • " + "\n  • ".join(errors))
    print(
        f"   ✅ Контракт сховища (Web TS + Android Java, без Clear-Site-Data/clear) та словник "
        f"({len(RELEASED_TARGET_WORDS_V5_13)} захищених слів) — 100% збережено!"
    )


def gate_2_shared_assets_audit(fast: bool = False) -> None:
    print("🔍 [Gate 2/7] Перевірка спільних звуків, SVG, Kids Policy TS та контракту сховища...")
    available_wavs: Set[str] = {p.stem for p in SHARED_RAW_DIR.glob("*.wav")}
    available_svgs: Set[str] = {p.stem for p in SHARED_SVG_DIR.glob("*.svg")}
    assert len(available_wavs) >= 85, f"Очікувалось >=85 спільних WAV у shared-assets/res/raw/, знайдено {len(available_wavs)}"
    assert len(available_svgs) >= 70, f"Очікувалось >=70 спільних SVG у shared-assets/svg/, знайдено {len(available_svgs)}"

    audio_id_re = re.compile(r"""['"]((?:snd|word|prompt)_[a-z0-9_]+)['"]""")
    svg_helper_re = re.compile(r"""svgPath\(\s*['"]([a-z0-9_]+)['"]\s*\)""")
    svg_direct_re = re.compile(r"""assets/svg/([a-z0-9_]+)\.svg""")

    missing_audio: List[str] = []
    missing_svg: List[str] = []

    for tf in sorted(SRC_DIR.rglob("*.ts")):
        text = tf.read_text(encoding="utf-8")
        rel = tf.relative_to(REPO_ROOT)
        for m in audio_id_re.finditer(text):
            aid = m.group(1)
            if aid not in available_wavs:
                missing_audio.append(f"{rel}: '{aid}'")
        for m in svg_helper_re.finditer(text):
            sname = m.group(1)
            if sname not in available_svgs:
                missing_svg.append(f"{rel}: svgPath('{sname}')")
        for m in svg_direct_re.finditer(text):
            sname = m.group(1)
            if sname not in available_svgs:
                missing_svg.append(f"{rel}: assets/svg/{sname}.svg")

    # Перевіряємо також R.raw.* у Android LevelRepository.java!
    assert ANDROID_LEVEL_REPO.exists(), f"Не знайдено {ANDROID_LEVEL_REPO}"
    java_text = ANDROID_LEVEL_REPO.read_text(encoding="utf-8")
    for m in re.finditer(r"\bR\.raw\.([a-z0-9_]+)\b", java_text):
        aid = m.group(1)
        if aid not in available_wavs:
            missing_audio.append(f"LevelRepository.java: R.raw.{aid}")

    if missing_audio:
        raise RuntimeError("❌ Відсутні аудіофайли у shared-assets/res/raw/:\n  " + "\n  ".join(missing_audio))
    if missing_svg:
        raise RuntimeError("❌ Відсутні SVG-файли у shared-assets/svg/:\n  " + "\n  ".join(missing_svg))

    subprocess.run(["python3", str(REPO_ROOT / "tools" / "verify_android_resources.py")], check=True, env=build_env())
    if not fast:
        subprocess.run(["python3", str(REPO_ROOT / "tools" / "export_assets_for_ios.py"), "--prebuilt-only"], check=True, env=build_env())
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "sync_curriculum.py"), "--check"], check=True, env=build_env())
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "verify_cross_platform_parity.py")], check=True, env=build_env())
    verify_storybook_assets()
    verify_version_sync()
    verify_kids_policy_ts()
    verify_storage_and_dictionary_contract()
    verify_audio_regressions()
    verify_svg_regressions()
    verify_p0_lifecycle_regressions()
    print(f"   ✅ Усі аудіо ({len(available_wavs)} WAV) та ілюстрації ({len(available_svgs)} SVG) узгоджені між Android, iPad та Linux CI!")


def verify_audio_regressions() -> None:
    import wave

    # Регресія bug-20261117-224014 + bug-20261213-001731:
    # Свято бульбашок (BubbleParty) грає легкий святковий дзвіночок snd_success замість голосового prompt_bonus.wav
    pb = SHARED_RAW_DIR / "prompt_bonus.wav"
    if pb.exists():
        raise RuntimeError("❌ Регресія bug-20261213-001731: голосовий prompt_bonus.wav має бути видалений (BubbleParty використовує snd_success)!")
    bp_ts = (REPO_ROOT / "ipad-app" / "src" / "views" / "BubblePartyOverlay.ts").read_text(encoding="utf-8")
    bp_java = (REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "ui" / "view" / "BubblePartyOverlayView.java").read_text(encoding="utf-8")
    if "playSound('snd_success')" not in bp_ts or "playSound(R.raw.snd_success)" not in bp_java:
        raise RuntimeError("❌ Регресія bug-20261213-001731: BubblePartyOverlay (TS + Java) має відтворювати snd_success замість prompt_bonus!")

    # Регресія bug-20261119-235329: вагончик «РЕ» (snd_re.wav) та «НЕ» (snd_ne.wav) не повинні генеруватися без українського якоря (Ї/І/Є),
    # інакше мультимовний TTS читає «Ре» м'яко по-російськи як «Рє»!
    achird_script = (REPO_ROOT / "scripts" / "generate_achird_v4_voice.py").read_text(encoding="utf-8")
    if "UKRAINIAN_ANCHOR" not in achird_script or not all(ch in achird_script for ch in ("Ї", "і", "є")):
        raise RuntimeError("❌ Регресія bug-20261119-235329: generate_achird_v4_voice.py втратив український фонетичний якір (Ї/і/є)!")
    for syl_id in ("snd_re", "snd_ne", "snd_my", "snd_ky"):
        sp = SHARED_RAW_DIR / f"{syl_id}.wav"
        with wave.open(str(sp), "rb") as wf:
            s_ms = wf.getnframes() * 1000 // wf.getframerate()
        if not (220 <= s_ms <= 1600):
            raise RuntimeError(f"❌ Регресія bug-20261119-235329: підозріла тривалість {syl_id}.wav ({s_ms}мс — можливо, не відрізано якір)!")

    # Регресія bug-20261120-181423 + єдиний голос фонем v4.5:
    # Усі 28 поодиноких літер у curriculum.json мають бути з єдиною частотою 24000Hz (голос Achird)
    # та чистою тривалістю [260..1600]мс (жодних 51мс уривків, 180мс заглушок чи міксу 22050Hz/24000Hz!)
    cur_data = json.loads((REPO_ROOT / "shared-assets" / "content" / "curriculum.json").read_text(encoding="utf-8"))
    for ch, aid in cur_data["phonemes"].items():
        ph_path = SHARED_RAW_DIR / f"{aid}.wav"
        with wave.open(str(ph_path), "rb") as wf:
            sr = wf.getframerate()
            ph_ms = wf.getnframes() * 1000 // sr
        if sr != 24000:
            raise RuntimeError(
                f"❌ Регресія єдиного голосу фонем: {ch} ({aid}.wav) має частоту {sr}Hz замість 24000Hz (змішані голоси)!"
            )
        if not (260 <= ph_ms <= 1600):
            raise RuntimeError(
                f"❌ Регресія якості фонеми: {ch} ({aid}.wav) має підозрілу тривалість {ph_ms}мс (очікується [260..1600]мс)!"
            )

    # Регресія аудиту озвучки (0.2, v5.1): усі 8 лупів snd_*_loop.wav мають бути 24000Hz (Achird, без залишків 22050Hz edge-tts) із гладким стиком
    import struct
    for loop_id in ("snd_m_loop", "snd_s_loop", "snd_r_loop", "snd_l_loop", "snd_b_loop", "snd_d_loop", "snd_k_loop", "snd_t_loop"):
        lp = SHARED_RAW_DIR / f"{loop_id}.wav"
        with wave.open(str(lp), "rb") as wf:
            lsr = wf.getframerate()
            ln = wf.getnframes()
            lms = ln * 1000 // lsr
            raw_frames = wf.readframes(ln)
        if lsr != 24000:
            raise RuntimeError(f"❌ Регресія аудиту 0.2: {loop_id}.wav має частоту {lsr}Hz замість 24000Hz (заборонені залишки edge-tts)!")
        if not (550 <= lms <= 1400):
            raise RuntimeError(f"❌ Регресія аудиту 0.2: {loop_id}.wav має підозрілу тривалість {lms}мс (очікується [550..1400]мс)!")
        first_s = struct.unpack_from("<h", raw_frames, 0)[0] / 32768.0
        last_s = struct.unpack_from("<h", raw_frames, (ln - 1) * 2)[0] / 32768.0
        if abs(last_s - first_s) > 0.05:
            raise RuntimeError(f"❌ Регресія якості лупу: {loop_id}.wav має різкий стик на межі циклу (Δ={abs(last_s - first_s):.4f})!")

    # Перевірка 3 адаптивних фонових треків Долини («Прогулянка Долиною», Варіант B)
    web_audio_dir = REPO_ROOT / "shared-assets" / "web-audio"
    web_manifest = json.loads((web_audio_dir / "audio-manifest.json").read_text(encoding="utf-8"))
    for bgm_id in ("bgm_valley_morning", "bgm_valley_day", "bgm_valley_evening"):
        raw_m4a = SHARED_RAW_DIR / f"{bgm_id}.m4a"
        web_m4a = web_audio_dir / f"{bgm_id}.m4a"
        if not raw_m4a.exists() or raw_m4a.stat().st_size < 100_000:
            raise RuntimeError(f"❌ Відсутній або пошкоджений спільний трек музики Долини: {raw_m4a}")
        if not web_m4a.exists() or web_m4a.stat().st_size != raw_m4a.stat().st_size:
            raise RuntimeError(f"❌ Розсинхрон веб-аудіо треку {bgm_id}.m4a із shared-assets/res/raw/!")
        entry = web_manifest.get(bgm_id)
        if not entry or entry.get("category") != "bgm" or not entry.get("isLoop"):
            raise RuntimeError(f"❌ У audio-manifest.json трек {bgm_id} має мати category='bgm' та isLoop=true!")


def verify_svg_regressions() -> None:
    import xml.etree.ElementTree as ET

    # Регресія bug-20261120-181748 та bug-20261120-181758:
    # 1. ic_train_wagon.svg, ic_railway_track.svg, ic_puppy_pickup.svg мають бути 100% валідними XML
    #    та містити явний заголовок <?xml version="1.0" encoding="UTF-8"?>
    critical_svgs = [
        "ic_train_wagon.svg",
        "ic_railway_track.svg",
        "ic_puppy_pickup.svg",
        "ic_car_wheel.svg",
        "img_train.svg",
        "img_whale.svg",
        "img_catfish.svg",
        "img_pony.svg",
        "img_llama.svg",
        "img_puma.svg",
        "img_wolf.svg",
        "img_calf.svg",
        "img_duck.svg",
        "img_goose.svg",
        "img_squirrel.svg",
        "img_zebra.svg",
        "img_brother.svg",
        "ic_music_on.svg",
        "ic_music_off.svg",
    ]
    for sname in critical_svgs:
        p = SHARED_SVG_DIR / sname
        if not p.exists():
            raise RuntimeError(f"❌ Відсутній критичний SVG: {p}")
        raw = p.read_bytes()
        if not raw.startswith(b"<?xml"):
            raise RuntimeError(f"❌ Регресія bug-20261120-181758: {sname} не має XML-декларації <?xml version=\"1.0\" encoding=\"UTF-8\"?>!")
        try:
            ET.fromstring(raw.decode("utf-8"))
        except Exception as exc:
            raise RuntimeError(f"❌ Регресія синтаксису SVG у {sname}: {exc}")

    # 2. Перевірка, що в serve_ipad_pwa.py встановлено charset=utf-8 для .svg та немає блокуючого get_request()
    #    (регресія bug-20261122-160916: порожні speculative TCP-сокети Safari блокували accept() на 25с)
    serve_code = (REPO_ROOT / "tools" / "serve_ipad_pwa.py").read_text(encoding="utf-8")
    if '".svg": "image/svg+xml; charset=utf-8"' not in serve_code:
        raise RuntimeError("❌ Регресія MIME-типу: serve_ipad_pwa.py має містити .svg з charset=utf-8!")
    if "def get_request(" in serve_code or "def process_request_thread(" not in serve_code:
        raise RuntimeError(
            "❌ Регресія bug-20261122-160916: serve_ipad_pwa.py має виконувати MSG_PEEK/TLS у process_request_thread(), а не в get_request()!"
        )
    if "request_queue_size = 64" not in serve_code:
        raise RuntimeError("❌ Регресія bug-20261122-160916: serve_ipad_pwa.py втратив request_queue_size = 64!")

    # 3. Перевірка, що QaBridge.ts автоматично повторює завантаження IMG при тимчасовому збої Wi-Fi
    qa_bridge_code = (SRC_DIR / "qa" / "QaBridge.ts").read_text(encoding="utf-8")
    if "imgRetry" not in qa_bridge_code:
        raise RuntimeError("❌ Регресія bug-20261122-160916: QaBridge.ts втратив авто-повтор завантаження IMG!")

    # 4. Перевірка, що TrainLandscapeCanvas.ts малює єдину анімовану колію (без дублюючого div#train-fullwidth-track — bug-20261213-001546)
    canvas_code = (SRC_DIR / "views" / "TrainLandscapeCanvas.ts").read_text(encoding="utf-8")
    if "sleeperStep" not in canvas_code or "trackBedY" not in canvas_code:
        raise RuntimeError("❌ Регресія bug-20261120-181748: TrainLandscapeCanvas.ts втратив малювання шпал/рейок колії!")
    train_screen_code = (SRC_DIR / "screens" / "SyllableTrainScreen.ts").read_text(encoding="utf-8")
    if "train-fullwidth-track" in train_screen_code:
        raise RuntimeError("❌ Регресія bug-20261213-001546: SyllableTrainScreen.ts малює другу статичну колію поверх TrainLandscapeCanvas!")

    # 5. Регресія bug-20261122-161642: «Склади слово» на Android та iPad має читати ПО СКЛАДАХ (МА-ЛИ-НА), а не по буквах!
    wb_ts = (SRC_DIR / "screens" / "WordBuilderScreen.ts").read_text(encoding="utf-8")
    wb_java = (REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "ui" / "WordBuilderActivity.java").read_text(encoding="utf-8")
    if "computeWordReadingChunks(" not in wb_ts or "computeWordReadingChunks(" not in wb_java:
        raise RuntimeError("❌ Регресія bug-20261122-161642: WordBuilder має використовувати computeWordReadingChunks() для читання по складах!")
    cur_data = json.loads((REPO_ROOT / "shared-assets" / "content" / "curriculum.json").read_text(encoding="utf-8"))
    syl_map = cur_data.get("syllables", {})
    for req_syl in ("МА", "ЛИ", "НА", "ШИ", "РО", "КЕ", "КІ", "ПЕ", "БИ", "ЧО", "ПУ", "ГУ", "БІ", "ЗЕ", "БРА"):
        if req_syl not in syl_map:
            raise RuntimeError(f"❌ Регресія bug-20261122-161642: у curriculum.json відсутній склад '{req_syl}'!")
        if not (SHARED_RAW_DIR / f"{syl_map[req_syl]}.wav").exists():
            raise RuntimeError(f"❌ Регресія bug-20261122-161642: відсутній WAV для складу '{req_syl}' ({syl_map[req_syl]}.wav)!")

    # 6. Регресія bug-20261124-183629 (ТАТО: чистий векторний img_dad.svg + img_dad.xml без особистого PNG + захист від старого силуету попереднього слова + м'який .silhouette-mystery без brightness(0) для круглих сімейних фото)
    dad_png = REPO_ROOT / "app" / "src" / "main" / "res" / "drawable" / "img_dad.png"
    dad_xml = REPO_ROOT / "app" / "src" / "main" / "res" / "drawable" / "img_dad.xml"
    dad_svg_path = SHARED_SVG_DIR / "img_dad.svg"
    if dad_png.exists():
        raise RuntimeError("❌ Регресія bug-20261124-183629: особисте фото app/src/main/res/drawable/img_dad.png має бути видалено!")
    if not dad_xml.exists():
        raise RuntimeError("❌ Регресія bug-20261124-183629: відсутній векторний app/src/main/res/drawable/img_dad.xml!")
    ET.parse(dad_xml)
    dad_svg_raw = dad_svg_path.read_bytes()
    if not dad_svg_raw.startswith(b"<?xml") or len(dad_svg_raw) > 16384:
        raise RuntimeError("❌ Регресія bug-20261124-183629: shared-assets/svg/img_dad.svg має бути легким (<16 КБ) векторним XML!")
    dad_svg_txt = dad_svg_raw.decode("utf-8")
    ET.fromstring(dad_svg_txt)
    if "<image" in dad_svg_txt or "data:image/" in dad_svg_txt:
        raise RuntimeError("❌ Регресія bug-20261124-183629: img_dad.svg не повинен містити вбудованого растрового фото!")
    ts_repo = (SRC_DIR / "data" / "LevelRepository.ts").read_text(encoding="utf-8")
    if "'img_dad'" in re.search(r"RASTER_PNG_IMAGES\s*=\s*new\s+Set<string>\(([^)]*)\)", ts_repo).group(1):
        raise RuntimeError("❌ Регресія bug-20261124-183629: 'img_dad' має бути прибрано з RASTER_PNG_IMAGES у LevelRepository.ts!")
    if "imgEl.style.visibility = 'hidden'" not in wb_ts:
        raise RuntimeError("❌ Регресія bug-20261124-183629: WordBuilderScreen.ts має очищати попередній силует при зміні слова!")
    css_code = (SRC_DIR / "styles" / "ipad-1112x834.css").read_text(encoding="utf-8")
    if "brightness(0)" in css_code:
        raise RuntimeError("❌ Регресія bug-20261124-183629: .silhouette-mystery з brightness(0) зафарбовує круглі сімейні фото у суцільну сіру кулю!")

    # 7. Регресія bug-20261124-183953 (МУХА: img_fly.svg має бути чистим pure-<path> XML; позиція банера BubblePartyOverlay перевіряється поведінково у Gate 5)
    fly_svg = (SHARED_SVG_DIR / "img_fly.svg").read_text(encoding="utf-8")
    ET.fromstring(fly_svg)
    if "#DC2626" not in fly_svg:
        raise RuntimeError("❌ Регресія bug-20261124-183953: img_fly.svg має мати характерні очі мухи (#DC2626)!")

    # 7b. Регресія bug-20261215-003052: ProMotionScheduler не повинен дублювати requestAnimationFrame при subscribe() всередині tick()
    juicy_ts = (REPO_ROOT / "ipad-app" / "src" / "engine" / "JuicySpring.ts").read_text(encoding="utf-8")
    if "this.ticking" not in juicy_ts or "this.rafId === 0" not in juicy_ts or "cancelAnimationFrame(this.rafId)" not in juicy_ts:
        raise RuntimeError(
            "❌ Регресія bug-20261215-003052: ProMotionScheduler втратив захист від дублювання requestAnimationFrame (this.ticking / this.rafId === 0 / cancelAnimationFrame)!"
        )

    # 7c. Регресія Батчу 1 (v5.17): стабільність довгих 30+ хв сесій на iPadOS Safari та повторного входу в BalloonPop
    sm_ts = (SRC_DIR / "audio" / "SoundManager.ts").read_text(encoding="utf-8")
    aq_ts = (SRC_DIR / "audio" / "AudioPreloadQueue.ts").read_text(encoding="utf-8")
    router_ts = (SRC_DIR / "screens" / "ScreenRouter.ts").read_text(encoding="utf-8")
    bp_screen_ts = (SRC_DIR / "screens" / "BalloonPopScreen.ts").read_text(encoding="utf-8")
    foil_ts = (SRC_DIR / "views" / "FoilBalloonCanvas.ts").read_text(encoding="utf-8")
    for tok in ("startOnce", "isAudioContextResumable", "safeDisconnectAudioNode", "activeLoopGain"):
        if tok not in sm_ts:
            raise RuntimeError(f"❌ Регресія Батчу 1 (v5.17): SoundManager.ts втратив `{tok}`!")
    for tok in ("'interrupted'", "safeDisconnectAudioNode"):
        if tok not in aq_ts:
            raise RuntimeError(f"❌ Регресія Батчу 1 (v5.17): AudioPreloadQueue.ts втратив `{tok}`!")
    for tok in ("if (!this.subscribers.has(sub)) continue;", "activePointer === null || e.pointerId !== activePointer", "!el.isConnected", "canvas.clientWidth"):
        if tok not in juicy_ts:
            raise RuntimeError(f"❌ Регресія Батчу 1 (v5.17): JuicySpring.ts втратив `{tok}`!")
    if "syncRetinaCanvas(this.canvas, this.widthPt, this.heightPt)" not in foil_ts:
        raise RuntimeError("❌ Регресія Батчу 1 (v5.17): FoilBalloonCanvas.ts має передавати явні widthPt/heightPt у syncRetinaCanvas()!")
    idx_router_destroy = router_ts.find("this.currentScreen.destroy();")
    idx_router_cancel = router_ts.find("this.context.soundManager.cancelPendingSequences();")
    if idx_router_destroy < 0 or idx_router_cancel < 0 or idx_router_destroy > idx_router_cancel:
        raise RuntimeError("❌ Регресія Батчу 1 (v5.17): ScreenRouter.navigate() має викликати currentScreen.destroy() ДО cancelPendingSequences()!")
    for tok in ("introFailsafeTimerId", "introPromptHeardInSession"):
        if tok not in bp_screen_ts:
            raise RuntimeError(f"❌ Регресія Батчу 1 (v5.17): BalloonPopScreen.ts втратив `{tok}`!")

    # 7d. Регресія Батчу 2 (v5.18): дитячий мультитач, pointercancel/lostpointercapture, очищення таймерів та відновлення Canvas-оверлеїв
    bridge_ts = (SRC_DIR / "screens" / "SyllableBridgeScreen.ts").read_text(encoding="utf-8")
    train_ts = (SRC_DIR / "screens" / "SyllableTrainScreen.ts").read_text(encoding="utf-8")
    fb_ports_ts = (SRC_DIR / "ports" / "FeedbackPorts.ts").read_text(encoding="utf-8")
    stickers_ts = (SRC_DIR / "screens" / "StickerBookScreen.ts").read_text(encoding="utf-8")
    confetti_ts = (SRC_DIR / "views" / "ConfettiOverlay.ts").read_text(encoding="utf-8")
    bubble_ts = (SRC_DIR / "views" / "BubblePartyOverlay.ts").read_text(encoding="utf-8")
    for tok in ("'lostpointercapture'", "try { playLayer.setPointerCapture", "!this.isDestroyed && launchBubblePartyAfter"):
        if tok not in bridge_ts:
            raise RuntimeError(f"❌ Регресія Батчу 2 (v5.18): SyllableBridgeScreen.ts втратив `{tok}`!")
    idx_bridge_start = bridge_ts.find("private startRound(): void")
    idx_bridge_stop_loop = bridge_ts.find("this.ctx.soundManager.stopLoop();", idx_bridge_start)
    if idx_bridge_start < 0 or idx_bridge_stop_loop < 0 or idx_bridge_stop_loop - idx_bridge_start > 260:
        raise RuntimeError("❌ Регресія Батчу 2 (v5.18): SyllableBridgeScreen.startRound() має зупиняти активний loop та initRafId!")
    for tok in ("e.type === 'pointercancel'", "!this.isDestroyed && launchBubblePartyAfter"):
        if tok not in train_ts:
            raise RuntimeError(f"❌ Регресія Батчу 2 (v5.18): SyllableTrainScreen.ts втратив `{tok}`!")
    for tok in ("e.type === 'pointercancel' || this.isPromptPlaying", "cancelElementRevival(this.charImgEl)", "clearPendingTimers"):
        if tok not in wb_ts:
            raise RuntimeError(f"❌ Регресія Батчу 2 (v5.18): WordBuilderScreen.ts втратив `{tok}`!")
    for tok in ("WeakMap<HTMLElement, number[]>", "cancelElementRevival(", "!imgEl.isConnected"):
        if tok not in fb_ports_ts:
            raise RuntimeError(f"❌ Регресія Батчу 2 (v5.18): FeedbackPorts.ts втратив `{tok}`!")
    for tok in ("lockedShakeTimers", "clearAllCardTimers"):
        if tok not in stickers_ts:
            raise RuntimeError(f"❌ Регресія Батчу 2 (v5.18): StickerBookScreen.ts втратив `{tok}`!")
    if "if (!ctx) {" not in confetti_ts or "this.unsubscribe = null;" not in confetti_ts:
        raise RuntimeError("❌ Регресія Батчу 2 (v5.18): ConfettiOverlay.ts має скидати unsubscribe і ховати canvas при !ctx!")
    if "if (!ctx) {" not in bubble_ts or "this.stopParty(true);" not in bubble_ts:
        raise RuntimeError("❌ Регресія Батчу 2 (v5.18): BubblePartyOverlay.ts має викликати stopParty(true) при !ctx!")

    # 7e. Регресія Батчу 3 (v5.19): вечірня Долина без накладання сонця/місяця, хмарки без вирізу (Web + Android), синхронна іконка #btn-home, вирівнювання мосту та Sticker Book
    valley_ts = (SRC_DIR / "screens" / "ValleyHomeScreen.ts").read_text(encoding="utf-8")
    balloon_sky_ts = (SRC_DIR / "views" / "BalloonSkyCanvas.ts").read_text(encoding="utf-8")
    bridge_river_ts = (SRC_DIR / "views" / "BridgeRiverCanvas.ts").read_text(encoding="utf-8")
    hud_icons_ts = (SRC_DIR / "views" / "HudIcons.ts").read_text(encoding="utf-8")
    resp_css = (SRC_DIR / "styles" / "responsive.css").read_text(encoding="utf-8")
    android_balloon_sky = (
        REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "ui" / "view" / "BalloonSkySceneView.java"
    ).read_text(encoding="utf-8")
    for tok in ("sessionTodKey", "setAttr('sunGroup', 'display'", "setAttr('moonGroup', 'display'", "subEl.classList.toggle('evening'"):
        if tok not in valley_ts:
            raise RuntimeError(f"❌ Регресія Батчу 3 (v5.19): ValleyHomeScreen.ts втратив `{tok}`!")
    if "drawPuffyCloud(" not in balloon_sky_ts or "ctx.moveTo(px + pr, py);" not in balloon_sky_ts:
        raise RuntimeError("❌ Регресія Батчу 3 (v5.19): BalloonSkyCanvas.ts має малювати хмарки з ctx.moveTo перед кожним arc!")
    if "cloudPath.addCircle(" not in android_balloon_sky or "canvas.drawPath(cloudPath, fillPaint)" not in android_balloon_sky:
        raise RuntimeError("❌ Регресія Батчу 3 (v5.19): BalloonSkySceneView.java втратив паритетний cloudPath для хмаринок!")
    if "HOME_ICON_SVG" not in hud_icons_ts or "HOME_ICON_SVG" not in bp_screen_ts:
        raise RuntimeError("❌ Регресія Батчу 3 (v5.19): BalloonPopScreen.ts має рендерити синхронний HOME_ICON_SVG у #btn-home!")
    if "BRIDGE_START_T" not in bridge_river_ts or "dataset.firstPlankLeft" not in bridge_river_ts:
        raise RuntimeError("❌ Регресія Батчу 3 (v5.19): BridgeRiverCanvas.ts втратив BRIDGE_START_T / dataset.firstPlankLeft!")
    if ".stickers-gallery-wrap" not in resp_css or "stickers-gallery-wrap" not in stickers_ts:
        raise RuntimeError("❌ Регресія Батчу 3 (v5.19): StickerBookScreen.ts і responsive.css втратили .stickers-gallery-wrap!")
    if ".valley-sub-title.evening" not in resp_css:
        raise RuntimeError("❌ Регресія Батчу 3 (v5.19): responsive.css втратив контрастний стиль .valley-sub-title.evening!")

    # 8. Регресія Фази 2A: Android 16 (API 36), minSdk 26, com.orbitatomlab.lapomisiya, R8 + shrinkResources, адаптивна іконка Тосі + monochrome, keystore.properties у .gitignore
    gradle_txt = (REPO_ROOT / "app" / "build.gradle").read_text(encoding="utf-8")
    for token, label in (
        ("compileSdk 36", "compileSdk 36"),
        ("targetSdk 36", "targetSdk 36"),
        ("minSdk 26", "minSdk 26"),
        ('applicationId "com.orbitatomlab.lapomisiya"', "applicationId com.orbitatomlab.lapomisiya"),
        ("minifyEnabled true", "minifyEnabled true"),
        ("shrinkResources true", "shrinkResources true"),
    ):
        if token not in gradle_txt:
            raise RuntimeError(f"❌ Регресія Фази 2A: у app/build.gradle відсутнє `{label}`!")
    for icon_xml in ("ic_launcher.xml", "ic_launcher_round.xml"):
        icon_txt = (REPO_ROOT / "app" / "src" / "main" / "res" / "mipmap-anydpi-v26" / icon_xml).read_text(encoding="utf-8")
        if "<monochrome" not in icon_txt:
            raise RuntimeError(f"❌ Регресія Фази 2A: у mipmap-anydpi-v26/{icon_xml} відсутній <monochrome> рівень!")
    fg_txt = (REPO_ROOT / "app" / "src" / "main" / "res" / "drawable" / "ic_launcher_foreground.xml").read_text(encoding="utf-8")
    if "#FBBF24" not in fg_txt or "#38BDF8" not in fg_txt:
        raise RuntimeError("❌ Регресія Фази 2A: ic_launcher_foreground.xml має містити кольоровий бренд-арт Цуценяти Тосі!")
    gitignore_txt = (REPO_ROOT / ".gitignore").read_text(encoding="utf-8")
    if "keystore.properties" not in gitignore_txt:
        raise RuntimeError("❌ Регресія Фази 2A: keystore.properties має бути додано у .gitignore!")

    # 9. Регресія Фази 2B: знято screenOrientation="portrait", allowBackup="false", видалено font_certs/nunito_bold,
    #    Edge-to-Edge + WindowInsetsCompat (systemBars | displayCutout) у BaseChildActivity, адаптивні dimens/layout-land/sw600dp
    manifest_txt = (REPO_ROOT / "app" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
    if "screenOrientation" in manifest_txt:
        raise RuntimeError("❌ Регресія Фази 2B: AndroidManifest.xml не повинен містити жорсткий android:screenOrientation!")
    if 'android:allowBackup="false"' not in manifest_txt:
        raise RuntimeError('❌ Регресія Фази 2B: AndroidManifest.xml має встановлювати android:allowBackup="false"!')
    for removed_font in (
        REPO_ROOT / "app" / "src" / "main" / "res" / "values" / "font_certs.xml",
        REPO_ROOT / "app" / "src" / "main" / "res" / "font" / "nunito_bold.xml",
    ):
        if removed_font.exists():
            raise RuntimeError(f"❌ Регресія Фази 2B: застарілий GMS font-файл має бути видалений: {removed_font.relative_to(REPO_ROOT)}")
    base_act_txt = (REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "ui" / "BaseChildActivity.java").read_text(encoding="utf-8")
    for token in ("ViewCompat.setOnApplyWindowInsetsListener", "WindowInsetsCompat.Type.displayCutout()", "EdgeToEdge.enable"):
        if token not in base_act_txt:
            raise RuntimeError(f"❌ Регресія Фази 2B: BaseChildActivity.java втратив `{token}`!")
    android_res = REPO_ROOT / "app" / "src" / "main" / "res"
    for req_rel in (
        "values/dimens.xml",
        "values-land/dimens.xml",
        "values-sw600dp/dimens.xml",
        "values-sw600dp-land/dimens.xml",
        "layout-land/activity_main.xml",
        "layout-sw600dp/activity_main.xml",
        "layout-land/activity_syllable_bridge.xml",
        "layout-land/activity_syllable_train.xml",
        "layout-land/activity_word_builder.xml",
    ):
        if not (android_res / req_rel).exists():
            raise RuntimeError(f"❌ Регресія Фази 2B: відсутній адаптивний ресурс app/src/main/res/{req_rel}!")
    for base_layout in sorted((android_res / "layout").glob("activity_*.xml")):
        if "safeContentContainer" not in base_layout.read_text(encoding="utf-8"):
            raise RuntimeError(f"❌ Регресія Фази 2B: у {base_layout.name} відсутній @+id/safeContentContainer для Edge-to-Edge!")

    # 10. Регресія Фази 2C: FamilyPhotoStore (Рівень 1), AdultMathGateDialog (Рівень 4), Android Photo Picker без READ_EXTERNAL_STORAGE,
    #     Mute/AudioFocus, зовнішні посилання виключно в ParentDashboardActivity, чистий дитячий HUD без tvAppVersionBadge
    if "READ_EXTERNAL_STORAGE" in manifest_txt or "READ_MEDIA_IMAGES" in manifest_txt:
        raise RuntimeError("❌ Регресія Фази 2C: AndroidManifest.xml не повинен вимагати READ_EXTERNAL_STORAGE / READ_MEDIA_IMAGES!")
    java_root = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading"
    fps_path = java_root / "data" / "FamilyPhotoStore.java"
    gate_path = java_root / "ui" / "AdultMathGateDialog.java"
    parent_path = java_root / "ui" / "ParentDashboardActivity.java"
    main_act_path = java_root / "ui" / "MainActivity.java"
    for req_file in (fps_path, gate_path, parent_path):
        if not req_file.exists():
            raise RuntimeError(f"❌ Регресія Фази 2C: відсутній обов'язковий файл {req_file.relative_to(REPO_ROOT)}!")
    fps_txt = fps_path.read_text(encoding="utf-8")
    for token in ("family_photos", "img_dad", "img_mom", "img_grandma", "img_grandpa", "img_brother", "getFilesDir()"):
        if token not in fps_txt:
            raise RuntimeError(f"❌ Регресія Фази 2C: FamilyPhotoStore.java втратив `{token}`!")
    gate_txt = gate_path.read_text(encoding="utf-8")
    for token in ("generateChallenge", "×", "⌫", "OK"):
        if token not in gate_txt:
            raise RuntimeError(f"❌ Регресія Фази 2C: AdultMathGateDialog.java втратив `{token}`!")
    main_txt = main_act_path.read_text(encoding="utf-8")
    if "AdultMathGateDialog.show(" not in main_txt or "showParentMathGateDialog" in main_txt:
        raise RuntimeError("❌ Регресія Фази 2C: MainActivity.java має делегувати Батьківський шлюз у AdultMathGateDialog!")
    parent_txt = parent_path.read_text(encoding="utf-8")
    for token in (
        "ActivityResultContracts.PickVisualMedia",
        "BuildConfig.VERSION_NAME",
        "soundManager.setMuted(",
        "https://read.orbitatomlab.com/privacy",
        "https://read.orbitatomlab.com/support",
        "mailto:apps@orbitatomlab.com",
        "https://orbitatomlab.com",
    ):
        if token not in parent_txt:
            raise RuntimeError(f"❌ Регресія Фази 2C: ParentDashboardActivity.java втратив `{token}`!")
    for child_act in (
        "MainActivity.java",
        "SyllableBridgeActivity.java",
        "BalloonPopActivity.java",
        "SyllableTrainActivity.java",
        "WordBuilderActivity.java",
        "MemoryGameActivity.java",
        "StickerBookActivity.java",
    ):
        c_txt = (java_root / "ui" / child_act).read_text(encoding="utf-8")
        for forbidden_url in ("http://", "https://", "mailto:"):
            if forbidden_url in c_txt:
                raise RuntimeError(f"❌ Регресія Kids Policy (2C): дитячий екран {child_act} містить зовнішнє посилання `{forbidden_url}`!")
    for photo_act in (
        "SyllableBridgeActivity.java",
        "SyllableTrainActivity.java",
        "WordBuilderActivity.java",
        "MemoryGameActivity.java",
        "StickerBookActivity.java",
    ):
        if "bindCharacterImage(" not in (java_root / "ui" / photo_act).read_text(encoding="utf-8"):
            raise RuntimeError(f"❌ Регресія Фази 2C: {photo_act} не підключає FamilyPhotoStore через bindCharacterImage(...)!")
    for main_xml in (
        android_res / "layout" / "activity_main.xml",
        android_res / "layout-land" / "activity_main.xml",
        android_res / "layout-sw600dp" / "activity_main.xml",
    ):
        if "tvAppVersionBadge" in main_xml.read_text(encoding="utf-8"):
            raise RuntimeError(f"❌ Регресія Фази 2C: дитячий HUD {main_xml.relative_to(REPO_ROOT)} не повинен показувати tvAppVersionBadge!")

    # 11. Регресія Фази 2.5 (v5.9): захист від подвійного кліку isLaunching у MainActivity та коректний contentDescription у btnHome
    if "isLaunching" not in main_txt:
        raise RuntimeError("❌ Регресія Фази 2.5: MainActivity.java втратив захист від подвійного кліку `isLaunching`!")
    for layout_xml in sorted(android_res.glob("layout*/activity_*.xml")):
        l_txt = layout_xml.read_text(encoding="utf-8")
        if re.search(r'id/btnHome"[^>]*contentDescription="@string/app_name"', l_txt, re.DOTALL):
            raise RuntimeError(f"❌ Регресія Фази 2.5: {layout_xml.relative_to(REPO_ROOT)} використовує @string/app_name для btnHome замість @string/btn_home_desc!")

    # 12. Регресія Фази 2.6 (v5.11): вилучено Lottie + confetti.json, замінено на нативний bg_celebration_ring.xml + ObjectAnimator
    confetti_json = android_res / "raw" / "confetti.json"
    if confetti_json.exists():
        raise RuntimeError("❌ Регресія Фази 2.6: застарілий app/src/main/res/raw/confetti.json має бути видалений!")
    if "com.airbnb.android:lottie" in gradle_txt:
        raise RuntimeError("❌ Регресія Фази 2.6: залежність com.airbnb.android:lottie має бути прибрана з app/build.gradle!")
    proguard_txt = (REPO_ROOT / "app" / "proguard-rules.pro").read_text(encoding="utf-8")
    if "com.airbnb.lottie" in proguard_txt:
        raise RuntimeError("❌ Регресія Фази 2.6: правило Lottie має бути прибране з app/proguard-rules.pro!")
    if not (android_res / "drawable" / "bg_celebration_ring.xml").exists():
        raise RuntimeError("❌ Регресія Фази 2.6: відсутній нативний drawable bg_celebration_ring.xml!")
    juicy_txt = (java_root / "ui" / "util" / "JuicyTouchHelper.java").read_text(encoding="utf-8")
    if "playCelebrationRingBurst(" not in juicy_txt or "resetCelebrationRing(" not in juicy_txt:
        raise RuntimeError("❌ Регресія Фази 2.6: JuicyTouchHelper.java втратив playCelebrationRingBurst/resetCelebrationRing!")
    for src_file in list(java_root.rglob("*.java")) + list(android_res.glob("layout*/activity_*.xml")):
        if "LottieAnimationView" in src_file.read_text(encoding="utf-8"):
            raise RuntimeError(f"❌ Регресія Фази 2.6: знайдено залишок LottieAnimationView у {src_file.relative_to(REPO_ROOT)}!")


def verify_p0_lifecycle_regressions() -> None:
    """Перевіряє наявність і цілісність P0 #1–#3 фіксів життєвого циклу на Android та iPadOS (v5.8)."""
    java_root = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading"

    # P0 #2: SoundManager.java + SoundManager.ts підтримують 3-аргументний playSequence(..., onCancel) і викликають onCancel у cancelSequence()
    sm_java = (java_root / "audio" / "SoundManager.java").read_text(encoding="utf-8")
    for tok in ("Runnable onCancel", "sequenceCancelTracker.cancelAndNotify()", "sequenceCancelTracker.arm(onCancel)", "sequenceCancelTracker.disarm()"):
        if tok not in sm_java:
            raise RuntimeError(f"❌ Регресія P0 #2: SoundManager.java втратив `{tok}`!")
    sm_ts = (SRC_DIR / "audio" / "SoundManager.ts").read_text(encoding="utf-8")
    for tok in ("onCancel?: (() => void) | null", "activeSequenceOnCancel", "if (onCancel) onCancel();"):
        if tok not in sm_ts:
            raise RuntimeError(f"❌ Регресія P0 #2: SoundManager.ts втратив `{tok}`!")

    # P0 #1 + #2: BalloonPopActivity.java — захист post-pop від playTargetPrompt(), onWinCancelled/onIntroCancelled, onResume/onPause
    bp_java = (java_root / "ui" / "BalloonPopActivity.java").read_text(encoding="utf-8")
    for tok in ("if (roundSolved || isFinishing() || isDestroyed()) return;", "this::onIntroCancelled", "this::onWinCancelled", "postPopGate.arm(", "postPopGate.consumeAndRun(", "protected void onResume()", "protected void onPause()"):
        if tok not in bp_java:
            raise RuntimeError(f"❌ Регресія P0 #1/#2: BalloonPopActivity.java втратив `{tok}`!")

    # P0 #1 + #2: WordBuilderActivity.java — unlockAfterPrompt на onCancel + миттєве відкриття btnNextWord у onAllLettersPlaced() + revealCompletedWord у onCancel
    wb_java = (java_root / "ui" / "WordBuilderActivity.java").read_text(encoding="utf-8")
    for tok in ("this::unlockAfterPrompt, this::unlockAfterPrompt", "onAllLettersPlaced()", "revealCompletedWord(task)"):
        if tok not in wb_java:
            raise RuntimeError(f"❌ Регресія P0 #1/#2: WordBuilderActivity.java втратив `{tok}`!")
    idx_next_word_vis = wb_java.find("btnNextWord.setVisibility(View.VISIBLE)")
    idx_revival_call = wb_java.find("playWordRevivalSequence(task)")
    if idx_next_word_vis < 0 or idx_revival_call < 0 or idx_next_word_vis > idx_revival_call:
        raise RuntimeError("❌ Регресія P0 #1: WordBuilderActivity.java має відкривати btnNextWord ДО запуску playWordRevivalSequence!")

    # P0 #1: SyllableTrainActivity.java — миттєве відкриття btnNextTrain та збереження прогресу ДО soundManager.playSequence(...)
    tr_java = (java_root / "ui" / "SyllableTrainActivity.java").read_text(encoding="utf-8")
    idx_coupled = tr_java.find("private void onWagonCoupled(")
    idx_next_train_vis = tr_java.find("btnNextTrain.setVisibility(View.VISIBLE)", idx_coupled)
    idx_train_seq = tr_java.find("soundManager.playSequence(steps", idx_coupled)
    if idx_coupled < 0 or idx_next_train_vis < 0 or idx_train_seq < 0 or idx_next_train_vis > idx_train_seq:
        raise RuntimeError("❌ Регресія P0 #1: SyllableTrainActivity.java має відкривати btnNextTrain ДО soundManager.playSequence(steps, ...)!")

    # P0 #3: WindowLeaked у AdultMathGateDialog та ParentDashboardActivity
    gate_java = (java_root / "ui" / "AdultMathGateDialog.java").read_text(encoding="utf-8")
    for tok in ("DefaultLifecycleObserver", "LifecycleOwner", "dialog.dismiss()", "setOnDismissListener", "removeObserver"):
        if tok not in gate_java:
            raise RuntimeError(f"❌ Регресія P0 #3: AdultMathGateDialog.java втратив `{tok}` для запобігання WindowLeaked!")
    parent_java = (java_root / "ui" / "ParentDashboardActivity.java").read_text(encoding="utf-8")
    idx_destroy = parent_java.find("protected void onDestroy()")
    idx_reset_dismiss = parent_java.find("resetConfirmDialog.dismiss()", idx_destroy)
    idx_super_destroy = parent_java.find("super.onDestroy()", idx_destroy)
    if idx_destroy < 0 or idx_reset_dismiss < 0 or idx_super_destroy < 0 or idx_reset_dismiss > idx_super_destroy:
        raise RuntimeError("❌ Регресія P0 #3: ParentDashboardActivity.onDestroy() має викликати resetConfirmDialog.dismiss() ДО super.onDestroy()!")


def verify_storybook_assets() -> None:
    """Перевіряє 16:9 WebP-ілюстрації v3 (bug-20261218-202038: стежка не заходить у річку), повний екран (bug-20261218-200115) і приземлену Тосю (bug-20261218-202012)."""
    sb_dir = REPO_ROOT / "shared-assets" / "storybook"
    required_webps = (
        "valley_storybook_morning_v3.webp",
        "valley_storybook_day_v3.webp",
        "valley_storybook_evening_v3.webp",
    )
    max_bytes = 400 * 1024
    for fname in required_webps:
        p = sb_dir / fname
        if not p.exists():
            raise RuntimeError(f"❌ Відсутня WebP-ілюстрація Казкової Долини: {p.relative_to(REPO_ROOT)}")
        sz = p.stat().st_size
        if sz <= 4096 or sz > max_bytes:
            raise RuntimeError(
                f"❌ Неприпустимий розмір {p.relative_to(REPO_ROOT)}: {sz} байт (очікується 4 КБ .. 400 КБ)!"
            )
    sb_css = (SRC_DIR / "styles" / "storybook-valley.css").read_text(encoding="utf-8")
    if "max(100vw, calc(100dvh * 16 / 9))" not in sb_css:
        raise RuntimeError(
            "❌ Регресія bug-20261218-200115: storybook-valley.css має використовувати повноекранний 16:9 cover!"
        )
    if "sbDoggyFloat" in sb_css:
        raise RuntimeError(
            "❌ Регресія bug-20261218-202012: Тося на стежці не повинна левітувати (sbDoggyFloat заборонено)!"
        )
    print(f"   ✅ 16:9 WebP-ілюстрації Казкової Долини v3 ({len(required_webps)} файли, кожен ≤ 400 КБ), повний екран і приземлена Тося перевірено!")


def verify_version_sync() -> None:
    gradle_txt = (REPO_ROOT / "app" / "build.gradle").read_text(encoding="utf-8")
    m_ver = re.search(r'versionName\s+"([^"]+)"', gradle_txt)
    assert m_ver, "Не знайдено versionName у app/build.gradle"
    ver = m_ver.group(1)
    expected_tag = f"v{ver}"

    parent_act = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "reading" / "pawreading" / "ui" / "ParentDashboardActivity.java"
    checks = [
        ("app/src/main/java/.../ParentDashboardActivity.java", parent_act, "BuildConfig.VERSION_NAME"),
        ("ipad-app/index.html", IPAD_DIR / "index.html", expected_tag),
        ("ipad-app/package.json", IPAD_DIR / "package.json", f'"version": "{ver}'),
        ("ipad-app/src/main.ts", SRC_DIR / "main.ts", expected_tag),
        ("ipad-app/src/screens/ParentDashboardModal.ts", SRC_DIR / "screens" / "ParentDashboardModal.ts", expected_tag),
    ]
    mismatches = []
    for label, path, needle in checks:
        if needle not in path.read_text(encoding="utf-8"):
            mismatches.append(f"{label} (очікувалось {needle})")
    if mismatches:
        raise RuntimeError(
            "❌ Розсинхрон версій між платформами (AGENTS.md Rule 3):\n  " + "\n  ".join(mismatches)
        )
    print(f"   ✅ Єдина версія `{expected_tag}` синхронізована в усіх 6 місцях Android (BuildConfig) + iPad!")


def gate_3_build_and_precache() -> None:
    print("🔍 [Gate 3/7] Продакшн-збірка PWA (Vite + build_ipad_pwa.py) та аудит офлайн Service Worker...")
    # 1. Перевіряємо автономний prod-білдер (без --lan-dev: DEV_QA=false, без .cer)
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "build_ipad_pwa.py")], check=True, env=build_env())
    assert not (DIST_DIR / "tosia-ipad-rootCA.cer").exists(), "build_ipad_pwa.py (prod) не повинен копіювати tosia-ipad-rootCA.cer!"

    # 2. Якщо встановлено Vite — фінальний prod `ipad-app/dist/` збираємо через `npm run build` (Cloudflare Pages)
    vite_bin = IPAD_DIR / "node_modules" / ".bin" / "vite"
    if vite_bin.exists():
        subprocess.run(["npm", "run", "build"], cwd=str(IPAD_DIR), check=True, env=build_env())

    manifest_path = DIST_DIR / "precache-manifest.json"
    sw_path = DIST_DIR / "sw.js"
    audio_manifest_path = DIST_DIR / "assets" / "audio" / "audio-manifest.json"
    assert manifest_path.exists() and sw_path.exists() and audio_manifest_path.exists(), "Відсутні маніфести у dist/"
    assert (DIST_DIR / "privacy.html").exists(), "Відсутній ipad-app/dist/privacy.html!"
    assert (DIST_DIR / "support.html").exists(), "Відсутній ipad-app/dist/support.html!"
    assert (DIST_DIR / "_headers").exists(), "Відсутній ipad-app/dist/_headers!"
    assert (DIST_DIR / "robots.txt").exists(), "Відсутній ipad-app/dist/robots.txt!"
    assert not (DIST_DIR / "tosia-ipad-rootCA.cer").exists(), "Локальний tosia-ipad-rootCA.cer не повинен потрапляти в prod dist/!"
    assert not (DIST_DIR / "assets" / "svg" / "img_dad.png").exists(), "Застарілий особистий img_dad.png не повинен потрапляти в dist/!"
    for sb_webp in ("valley_storybook_morning_v3.webp", "valley_storybook_day_v3.webp", "valley_storybook_evening_v3.webp"):
        assert (DIST_DIR / "assets" / "storybook" / sb_webp).exists(), f"Відсутній dist/assets/storybook/{sb_webp}!"

    precache = json.loads(manifest_path.read_text(encoding="utf-8"))
    for sb_webp in ("valley_storybook_morning_v3.webp", "valley_storybook_day_v3.webp", "valley_storybook_evening_v3.webp"):
        expected_u = f"./assets/storybook/{sb_webp}"
        if expected_u not in precache["urls"]:
            raise RuntimeError(f"❌ У precache-manifest.json відсутній WebP Казкової Долини: {expected_u}")
    for u in precache["urls"]:
        for forbidden_cf in ("_headers", "_redirects", "robots.txt"):
            if forbidden_cf in u:
                raise RuntimeError(f"❌ Службовий файл {forbidden_cf} не має бути у precache-manifest.json: {u}")
        rel = u[2:] if u.startswith("./") else u
        target = DIST_DIR / (rel or "index.html")
        if not target.exists():
            raise RuntimeError(f"❌ Відсутній файл із precache-manifest.json: {u} -> {target}")

    sw_code = sw_path.read_text(encoding="utf-8")
    assert "__CACHE_VERSION__" not in sw_code and precache["cacheVersion"] in sw_code
    assert "/cdn-cgi/" in sw_code, "dist/sw.js має пропускати /cdn-cgi/"
    assert "AbortController" in sw_code, "dist/sw.js має містити таймаут AbortController"
    assert "!fresh.redirected" in sw_code and "fresh.type === 'basic'" in sw_code, "dist/sw.js має перевіряти !fresh.redirected && fresh.type === 'basic'"
    # Регресія P0 #5 (Сесія 2C): санітизація Cloudflare 308 (redirected: true), аліаси /privacy та /support, без сирого cache.add/cache.addAll
    assert "sanitizeResponse" in sw_code, "Регресія P0 #5: dist/sw.js має містити sanitizeResponse()"
    assert "HTML_ALIAS_MAP" in sw_code and "'/privacy'" in sw_code and "'/support'" in sw_code, "Регресія P0 #5: dist/sw.js має містити мапінг аліасів /privacy та /support"
    assert "cache.add(" not in sw_code and "cache.addAll(" not in sw_code, "Регресія P0 #5: dist/sw.js не повинен використовувати сирий cache.add()/cache.addAll()!"

    if JSC_BIN.exists():
        r_sw = subprocess.run([str(JSC_BIN), "-e", f"new Function({sw_code!r})"], capture_output=True, text=True)
        if r_sw.returncode != 0:
            raise RuntimeError(f"❌ Помилка синтаксису sw.js (WebKit jsc):\n{r_sw.stderr}")
        sw_checker = "WebKit jsc"
    else:
        node_bin = resolve_node_bin()
        if not node_bin:
            raise RuntimeError("❌ Не знайдено ані WebKit jsc, ані node для синтаксичної перевірки dist/sw.js!")
        r_sw = subprocess.run([str(node_bin), "--check", str(sw_path)], capture_output=True, text=True, env=build_env())
        if r_sw.returncode != 0:
            raise RuntimeError(f"❌ Помилка синтаксису sw.js (node --check):\n{r_sw.stderr}")
        sw_checker = f"node --check ({node_bin.name})"

    print(f"   ✅ Precache ({precache['totalFiles']} файлів) та Service Worker `{precache['cacheVersion']}` валідні ({sw_checker})!")


def gate_4_and_5_webkit_e2e_simulation(require_jsc: bool = False) -> None:
    print("🔍 [Gate 4 & 5/7] 120Hz фізика + Повна інтерактивна E2E-симуляція всіх 6 екранів, SW/Capacitor та LAN-dev QaBridge у WebKit...")
    if not JSC_BIN.exists():
        if require_jsc:
            raise RuntimeError(f"❌ Прапорець --require-jsc увімкнено, але WebKit jsc не знайдено за шляхом {JSC_BIN}!")
        print(
            "   ℹ️  macOS-утиліта WebKit `jsc` відсутня (Linux CI) — пропуск `jsc` E2E "
            "(120Hz фізика, роутер, SW та бізнес-логіка вже перевірені у Gate 1 Vitest; передайте --require-jsc для суворого режиму)."
        )
        return

    # Будуємо IIFE-бандли в пам'яті, щоб не перезаписувати продакшн Vite `ipad-app/dist/`
    sys.path.insert(0, str(REPO_ROOT / "tools"))
    import build_ipad_pwa as pwa_builder

    prod_bundle_code = pwa_builder.bundle_typescript_entry(SRC_DIR / "main.ts", include_qa=False)
    dev_bundle_code = pwa_builder.bundle_typescript_entry(SRC_DIR / "main.ts", include_qa=True)

    harness_js = r"""
let nextRafId = 1;
const rafMap = new Map();
let nextTimerId = 1;
const timerMap = new Map();
let uncaughtErrors = [];
let qaSentPayloads = [];
let canvasTextCalls = [];
let virtualNowMs = 100;

globalThis.window = globalThis;
globalThis.console = {
  log(){},
  info(){},
  warn(){},
  error(...args) { uncaughtErrors.push(args.map(String).join(" ")); },
};
globalThis.innerWidth = 1112;
globalThis.innerHeight = 834;
globalThis.devicePixelRatio = 2;
let reloadCalls = 0;
let swRegisterCalls = 0;
const swListeners = {};
globalThis.location = {
  protocol: "https:",
  host: "read.orbitatomlab.com",
  hostname: "read.orbitatomlab.com",
  pathname: "/",
  search: "?qa=1",
  href: "https://read.orbitatomlab.com/?qa=1",
  reload() { reloadCalls++; },
};
globalThis.navigator = {
  userAgent: "Mozilla/5.0 (iPad; CPU OS 17_5 like Mac OS X) AppleWebKit/605.1.15",
  audioSession: { type: "ambient" },
  serviceWorker: {
    controller: {},
    register: async () => { swRegisterCalls++; return { update: async () => ({}) }; },
    addEventListener: (ev, fn) => { (swListeners[ev] = swListeners[ev] || []).push(fn); },
  },
};

globalThis.performance = { now: () => virtualNowMs };
globalThis.requestAnimationFrame = (cb) => {
  const id = nextRafId++;
  rafMap.set(id, cb);
  return id;
};
globalThis.cancelAnimationFrame = (id) => {
  rafMap.delete(id);
};
globalThis.setTimeout = (cb, ms) => {
  const id = nextTimerId++;
  const delay = Math.max(0, Number(ms) || 0);
  timerMap.set(id, { id, cb, dueAt: virtualNowMs + delay });
  return id;
};
globalThis.clearTimeout = (id) => {
  timerMap.delete(id);
};

// Mock WebAudio AudioContext (підтримує suspended -> async resume() та suspend() для Safari iPadOS)
const audioMetrics = { starts: 0, stops: 0, resumes: 0, suspends: 0 };
let mockAudioCtxInstance = null;
class MockAudioContext {
  constructor() {
    this.state = "running";
    this.currentTime = 0;
    this.destination = {};
    this._blockAutoResume = false;
    mockAudioCtxInstance = this;
  }
  resume() {
    audioMetrics.resumes++;
    if (this._blockAutoResume) {
      return new Promise(() => {});
    }
    return Promise.resolve().then(() => {
      this.state = "running";
    });
  }
  suspend() {
    audioMetrics.suspends++;
    this.state = "suspended";
    return Promise.resolve();
  }
  createBuffer(_ch, len, sr) {
    return { duration: len / (sr || 24000) };
  }
  createGain() {
    const param = {
      value: 1,
      cancelScheduledValues() {},
      setValueAtTime(v) { param.value = v; },
      linearRampToValueAtTime(v) { param.value = v; },
      exponentialRampToValueAtTime(v) { param.value = v; },
    };
    return { gain: param, connect() {}, disconnect() {} };
  }
  createBufferSource() {
    const src = {
      buffer: null,
      loop: false,
      playbackRate: { value: 1 },
      onended: null,
      connect() {},
      disconnect() {},
      start() { audioMetrics.starts++; },
      stop() { audioMetrics.stops++; },
    };
    return src;
  }
  decodeAudioData(_ab) {
    return Promise.resolve({ duration: 0.25 });
  }
}
globalThis.AudioContext = MockAudioContext;

const winListeners = {};
globalThis.addEventListener = (ev, fn) => {
  (winListeners[ev] = winListeners[ev] || []).push(fn);
};
globalThis.removeEventListener = (ev, fn) => {
  const arr = winListeners[ev];
  if (!arr) return;
  const idx = arr.indexOf(fn);
  if (idx >= 0) arr.splice(idx, 1);
};
globalThis.dispatchWindowEvent = (ev, payload) => {
  const evt = Object.assign({ type: ev }, payload || {});
  for (const fn of (winListeners[ev] || []).slice()) fn(evt);
};

globalThis.getComputedStyle = () => ({
  display: "block",
  visibility: "visible",
  opacity: "1",
  backgroundColor: "rgb(255, 255, 255)",
  borderRadius: "20px",
  fontSize: "24px",
  color: "#0C4A6E",
});

let qaLogCalls = 0;
globalThis.fetch = async (url, opts) => {
  const u = String(url);
  if (u.includes("__qa/log")) {
    qaLogCalls++;
    return { ok: true, json: async () => ({ ok: true }), arrayBuffer: async () => new ArrayBuffer(16) };
  }
  if (u.includes("__qa/report") && opts && opts.body) {
    qaSentPayloads.push(JSON.parse(opts.body));
    return { ok: true, json: async () => ({ ok: true }), arrayBuffer: async () => new ArrayBuffer(16) };
  }
  if (u.includes("audio-manifest.json")) {
    return { ok: true, json: async () => ({ clips: {} }), arrayBuffer: async () => new ArrayBuffer(16) };
  }
  return { ok: true, json: async () => ({}), arrayBuffer: async () => new ArrayBuffer(16) };
};

const memStore = {};
globalThis.localStorage = {
  getItem: (k) => (k in memStore ? memStore[k] : null),
  setItem: (k, v) => { memStore[k] = String(v); },
  removeItem: (k) => { delete memStore[k]; },
};
const sessionMemStore = {};
globalThis.sessionStorage = {
  getItem: (k) => (k in sessionMemStore ? sessionMemStore[k] : null),
  setItem: (k, v) => { sessionMemStore[k] = String(v); },
  removeItem: (k) => { delete sessionMemStore[k]; },
};

function makeCtx2d() {
  return new Proxy({}, {
    get(target, prop) {
      if (prop in target) return target[prop];
      if (prop === "createLinearGradient" || prop === "createRadialGradient") {
        return () => ({ addColorStop: () => {} });
      }
      if (prop === "measureText") {
        return (txt) => ({ width: String(txt).length * 9 });
      }
      if (prop === "fillText") {
        return (txt, x, y) => {
          canvasTextCalls.push({ text: String(txt), x: Number(x), y: Number(y) });
        };
      }
      return (...args) => {};
    },
    set(target, prop, val) { target[prop] = val; return true; }
  });
}

let allCreatedElements = [];

function matchesSingleSelector(el, rawSel) {
  const sel = rawSel.trim();
  if (!sel) return false;
  // Проста підтримка комбінацій: tag, #id, .class, [attr], [attr="val"]
  const parts = sel.split(/\s+/);
  const leaf = parts[parts.length - 1];
  let rem = leaf;
  let reqTag = null;
  let reqId = null;
  const reqClasses = [];
  const reqAttrs = [];

  rem = rem.replace(/\[([^\]=]+)(?:=["']?([^\]"']+)["']?)?\]/g, (_m, k, v) => {
    reqAttrs.push([k, v]);
    return "";
  });
  rem = rem.replace(/#([a-zA-Z0-9_-]+)/g, (_m, idVal) => {
    reqId = idVal;
    return "";
  });
  rem = rem.replace(/\.([a-zA-Z0-9_-]+)/g, (_m, clsVal) => {
    reqClasses.push(clsVal);
    return "";
  });
  if (rem && rem !== "*") reqTag = rem.toUpperCase();

  if (reqTag && el.tagName !== reqTag) return false;
  if (reqId && el.id !== reqId) return false;
  for (const c of reqClasses) {
    if (!el.classList.contains(c)) return false;
  }
  for (const [k, v] of reqAttrs) {
    const actual = el.getAttribute(k);
    if (actual === null) return false;
    if (v !== undefined && actual !== v) return false;
  }
  return true;
}

function queryAllDescendants(root, selector) {
  const groups = String(selector).split(",").map((s) => s.trim()).filter(Boolean);
  const out = [];
  const stack = [...root.children];
  while (stack.length) {
    const cur = stack.shift();
    if (groups.some((g) => matchesSingleSelector(cur, g))) {
      out.push(cur);
    }
    if (cur.children && cur.children.length) {
      stack.unshift(...cur.children);
    }
  }
  return out;
}

function makeEl(tag) {
  const children = [];
  const listeners = {};
  const classSet = new Set();
  const attrs = {};
  const el = {
    tagName: String(tag).toUpperCase(),
    id: "",
    value: "",
    src: "",
    complete: true,
    naturalWidth: 120,
    disabled: false,
    style: {},
    dataset: {},
    _className: "",
    _html: "",
    textContent: "",
    width: 1112,
    height: 834,
    clientWidth: 1112,
    clientHeight: 834,
    parentElement: null,
    isConnected: true,
    children,
    set className(v) {
      this._className = String(v || "");
      classSet.clear();
      for (const part of this._className.split(/\s+/)) if (part) classSet.add(part);
    },
    get className() { return this._className; },
    classList: {
      add(c) { classSet.add(c); },
      remove(c) { classSet.delete(c); },
      toggle(c, force) {
        const shouldAdd = force === undefined ? !classSet.has(c) : Boolean(force);
        if (shouldAdd) classSet.add(c); else classSet.delete(c);
      },
      contains(c) { return classSet.has(c); },
    },
    contains(other) {
      if (other === el) return true;
      return children.some((ch) => ch.contains && ch.contains(other));
    },
    set innerHTML(v) {
      this._html = String(v || "");
      children.length = 0;
      // Парсимо теги з id, class та data-* атрибутами, щоб строгий querySelector / querySelectorAll знаходив реальні вузли
      const tagRe = /<([a-z][a-z0-9-]*)(\s+[^>]*?)?\/?>/gi;
      let m;
      while ((m = tagRe.exec(this._html)) !== null) {
        const child = makeEl(m[1]);
        const attrBlob = m[2] || "";
        const attrRe = /([a-zA-Z0-9_:-]+)=["']([^"']*)["']/g;
        let am;
        while ((am = attrRe.exec(attrBlob)) !== null) {
          child.setAttribute(am[1], am[2]);
        }
        child.parentElement = el;
        children.push(child);
      }
    },
    get innerHTML() { return this._html; },
    appendChild(c) { c.parentElement = el; children.push(c); return c; },
    prepend(c) { c.parentElement = el; children.unshift(c); return c; },
    remove() {
      if (el.parentElement) {
        const idx = el.parentElement.children.indexOf(el);
        if (idx >= 0) el.parentElement.children.splice(idx, 1);
        el.parentElement = null;
      }
      el.isConnected = false;
    },
    setAttribute(k, v) {
      const sv = String(v);
      attrs[k] = sv;
      if (k === "id") el.id = sv;
      if (k === "class") el.className = sv;
      if (k.startsWith("data-")) {
        const camel = k.slice(5).replace(/-([a-z])/g, (_, ch) => ch.toUpperCase());
        el.dataset[camel] = sv;
      }
    },
    getAttribute(k) {
      if (k === "id" && el.id) return el.id;
      if (k === "class" && el._className) return el._className;
      return k in attrs ? attrs[k] : null;
    },
    closest(sel) {
      let cur = el;
      while (cur) {
        if (matchesSingleSelector(cur, sel)) return cur;
        cur = cur.parentElement;
      }
      return null;
    },
    setPointerCapture() {},
    blur() {},
    addEventListener(ev, fn) { (listeners[ev] = listeners[ev] || []).push(fn); },
    removeEventListener(ev, fn) {
      const arr = listeners[ev];
      if (!arr) return;
      const idx = arr.indexOf(fn);
      if (idx >= 0) arr.splice(idx, 1);
    },
    click() { el.dispatch("click", { stopPropagation(){}, preventDefault(){}, target: el, currentTarget: el }); },
    dispatch(ev, payload) {
      const base = Object.assign({ type: ev, stopPropagation(){}, preventDefault(){}, clientX: 420, clientY: 310, pointerId: 1, button: 0, target: el, currentTarget: el }, payload || {});
      for (const fn of (listeners[ev] || []).slice()) fn(base);
    },
    getBoundingClientRect() {
      if (el.classList.contains("overlay-canvas")) {
        const w = globalThis.innerWidth || 1112;
        const h = globalThis.innerHeight || 834;
        return { left: 0, top: 0, right: w, bottom: h, width: w, height: h };
      }
      return { left: 120, top: 120, right: 320, bottom: 280, width: 200, height: 160 };
    },
    getBBox: () => ({ x: 0, y: 0, width: 140, height: 32 }),
    getTotalLength: () => 1000,
    getPointAtLength: (d) => ({ x: 100 + d * 0.8, y: 400 + Math.sin(d * 0.01) * 40 }),
    getContext: () => makeCtx2d(),
    toDataURL: () => "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
    querySelector(sel) {
      const list = queryAllDescendants(el, sel);
      return list.length > 0 ? list[0] : null;
    },
    querySelectorAll(sel) {
      return queryAllDescendants(el, sel);
    },
  };
  allCreatedElements.push(el);
  return el;
}

const stage = makeEl("div");
stage.id = "ipad-stage";
const bodyEl = makeEl("body");
bodyEl.appendChild(stage);

const docListeners = {};
globalThis.document = {
  readyState: "complete",
  hidden: false,
  body: bodyEl,
  addEventListener(ev, fn) { (docListeners[ev] = docListeners[ev] || []).push(fn); },
  removeEventListener(ev, fn) {
    const arr = docListeners[ev];
    if (!arr) return;
    const idx = arr.indexOf(fn);
    if (idx >= 0) arr.splice(idx, 1);
  },
  createElement: (tag) => makeEl(tag),
  createElementNS: (_ns, tag) => makeEl(tag),
  getElementById: (id) => (id === "ipad-stage" ? stage : bodyEl.querySelector("#" + id)),
  querySelector: (sel) => bodyEl.querySelector(sel),
  querySelectorAll: (sel) => (sel === "canvas" ? allCreatedElements.filter((e) => e.tagName === "CANVAS") : bodyEl.querySelectorAll(sel)),
  elementFromPoint: () => stage,
};
globalThis.dispatchDocumentEvent = (ev, payload) => {
  for (const fn of (docListeners[ev] || []).slice()) fn(payload || {});
};
"""

    e2e_assertions = r"""
(async () => {
async function flushMicrotasks(n = 4) {
  for (let i = 0; i < n; i++) await Promise.resolve();
}

async function advanceClock(ms) {
  const target = virtualNowMs + ms;
  let guard = 0;
  while (guard++ < 200) {
    await flushMicrotasks(12);
    let earliest = null;
    for (const item of timerMap.values()) {
      if (item.dueAt <= target && (!earliest || item.dueAt < earliest.dueAt)) {
        earliest = item;
      }
    }
    if (!earliest) break;
    virtualNowMs = Math.max(virtualNowMs, earliest.dueAt);
    timerMap.delete(earliest.id);
    earliest.cb();
  }
  virtualNowMs = Math.max(virtualNowMs, target);
  await flushMicrotasks(12);
}

async function flushFrames(n, stepMs = 16.6667) {
  for (let i = 0; i < n; i++) {
    await flushMicrotasks(3);
    virtualNowMs += stepMs;
    const batch = Array.from(rafMap.entries());
    rafMap.clear();
    for (const [, cb] of batch) cb(virtualNowMs);
    await advanceClock(0);
  }
}

// === Gate 4: 120Hz Physics & Bukvar Spans & ProgressManager Guards ===
const s60 = new Spring1D(0.88, 220, 0.48); s60.target = 1.0;
const s120 = new Spring1D(0.88, 220, 0.48); s120.target = 1.0;
for (let i = 0; i < 10; i++) s60.step(1/60);
for (let i = 0; i < 20; i++) s120.step(1/120);
const springDiff = Math.abs(s60.position - s120.position);
if (!Number.isFinite(springDiff) || springDiff > 0.0001) {
  throw new Error("Spring1D 60Hz vs 120Hz drift too large: " + springDiff);
}

const spanPairs = [
  ["КІТ", "КІТ"],
  ["МАМА", "МА-МА"],
  ["ПОЇЗД", "ПО-ЇЗД"],
  ["ЇЖАК", "Ї-ЖАК"],
  ["МАШИНА", "МА-ШИ-НА"],
  ["ЯБЛУКО", "Я-БЛУ-КО"],
];
for (const [word, expected] of spanPairs) {
  const actual = LevelRepository.computeUkrainianSyllableSpans(word)
    .map(([a, b]) => Array.from(word).slice(a, b + 1).join(""))
    .join("-");
  if (actual !== expected) {
    throw new Error("Syllable span mismatch for " + word + ": got " + actual + ", expected " + expected);
  }
}

// Перевірка строгого querySelector: відсутній селектор ПОВИНЕН повертати null
if (stage.querySelector("#definitely-missing-node-xyz") !== null) {
  throw new Error("Strict DOM invariant broken: missing selector must return null!");
}

const pm = ProgressManager.getInstance();
pm.resetAllProgress();
const maxR = LevelRepository.getRoundCount();
if (maxR < 5) throw new Error("Expected at least 5 Bukvar rounds, got " + maxR);
for (let r = 1; r < maxR; r++) {
  if (!pm.setRoundEnabled(r, false)) {
    throw new Error("Should allow disabling round " + r + " of " + maxR);
  }
}
if (pm.setRoundEnabled(maxR, false) !== false) {
  throw new Error("ProgressManager MUST block disabling the last remaining active round!");
}
pm.resetAllProgress();

// === Gate 5: Strict Behavioral E2E Across All 6 Screens + Modals + WebAudio + QaBridge ===
await flushFrames(4);

const sm = SoundManager.getInstance();
const homeMusic = HomeMusicController.getInstance(sm);
const conf = new ConfettiOverlay(); conf.mount(document.body);
const bp = new BubblePartyOverlay(conf); bp.mount(document.body);
const router = new ScreenRouter(stage);
const parentModal = new ParentDashboardModal(sm, pm, () => router.refreshCurrent());
const appCtx = {
  soundManager: sm,
  homeMusic,
  progressManager: pm,
  confetti: conf,
  bubbleParty: bp,
  navigate: (id) => router.navigate(id),
  openParentGate: () => parentModal.openMathGate(),
};
router.setContext(appCtx);
router.register(ScreenId.VALLEY, (c) => new ValleyHomeScreen(c));
router.register(ScreenId.BRIDGE, (c) => new SyllableBridgeScreen(c));
router.register(ScreenId.BALLOONS, (c) => new BalloonPopScreen(c));
router.register(ScreenId.TRAIN, (c) => new SyllableTrainScreen(c));
router.register(ScreenId.WORDS, (c) => new WordBuilderScreen(c));
router.register(ScreenId.MEMORY, (c) => new MemoryGameScreen(c));
router.register(ScreenId.STICKERS, (c) => new StickerBookScreen(c));

// Test 0: 1-tap WelcomeSplashOverlay на старті (розблоковує Safari WebAudio та зникає після 1 дотику)
{
  const splashEl = document.getElementById("welcome-splash-overlay");
  if (!splashEl) throw new Error("Regression: WelcomeSplashOverlay must mount #welcome-splash-overlay on first open!");
  const playBtn = splashEl.querySelector("#btn-welcome-play");
  if (!playBtn) throw new Error("Regression: WelcomeSplashOverlay missing #btn-welcome-play button!");
  const ctx = sm.ensureContext();
  if (ctx) ctx.state = "suspended";
  playBtn.click();
  await advanceClock(320);
  if (document.getElementById("welcome-splash-overlay") !== null) {
    throw new Error("Regression: WelcomeSplashOverlay did not remove itself after #btn-welcome-play tap!");
  }
  if (ctx && ctx.state !== "running") {
    throw new Error("Regression: WelcomeSplashOverlay tap did not unlock Safari AudioContext!");
  }
}

// Test A: Safari suspended AudioContext first-touch unlock race (SoundManager.ts)
{
  const ctx = sm.ensureContext();
  if (!ctx) throw new Error("Mock AudioContext must be active in Gate 5!");
  ctx.state = "suspended";
  ctx._blockAutoResume = true; // Імітуємо Safari iPadOS до першого жесту користувача
  let unlockSeqDone = false;
  sm.playSequence([SoundManager.step("snd_ma", 20)], () => { unlockSeqDone = true; });
  await advanceClock(600);
  if (unlockSeqDone) throw new Error("Suspended AudioContext should wait for first user touch!");
  ctx._blockAutoResume = false;
  globalThis.dispatchWindowEvent("pointerdown", {});
  await advanceClock(1200);
  if (!unlockSeqDone) {
    throw new Error("Regression: SoundManager failed to flush pendingUnlockAction after async ctx.resume()!");
  }
}

// Test B: ValleyHomeScreen station tap deduplication + NO dev version badge + responsive SVG viewBox
router.navigate(ScreenId.VALLEY);
await flushFrames(5);
if (stage.querySelector("#app-version-badge") !== null) {
  throw new Error("Regression: ValleyHomeScreen child HUD must NOT show #app-version-badge!");
}
{
  const valleySvg = stage.querySelector("#valleySvg");
  if (!valleySvg || valleySvg.getAttribute("preserveAspectRatio") !== "xMidYMid meet") {
    throw new Error("Regression: ValleyHomeScreen #valleySvg must use preserveAspectRatio='xMidYMid meet'!");
  }
  globalThis.innerWidth = 390; globalThis.innerHeight = 844;
  globalThis.dispatchWindowEvent("resize", {});
  if (valleySvg.getAttribute("viewBox") !== "85 75 950 550") {
    throw new Error("Regression: ValleyHomeScreen portrait viewBox expected '85 75 950 550', got " + valleySvg.getAttribute("viewBox"));
  }
  globalThis.innerWidth = 1112; globalThis.innerHeight = 834;
  globalThis.dispatchWindowEvent("resize", {});
  if (valleySvg.getAttribute("viewBox") !== "0 0 1120 700") {
    throw new Error("Regression: ValleyHomeScreen landscape viewBox expected '0 0 1120 700', got " + valleySvg.getAttribute("viewBox"));
  }
}
stage.querySelector("#btn-hero-tosia").click();
stage.querySelector("#btn-time-of-day").click();
await flushFrames(3);
{
  const stationNode = stage.querySelector(".station-node");
  if (!stationNode) throw new Error("ValleyHomeScreen missing .station-node elements!");
  let burstCalls = 0;
  const origBurst = conf.burstAt.bind(conf);
  conf.burstAt = (...a) => { burstCalls++; return origBurst(...a); };
  stationNode.dispatch("pointerup", { button: 0 });
  stationNode.click();
  conf.burstAt = origBurst;
  if (burstCalls > 1) {
    throw new Error("Regression: ValleyHomeScreen station double-fired confetti (" + burstCalls + "x) on pointerup+click!");
  }
  await advanceClock(200);
}

// Test C: Initial rAF cancelled cleanly on immediate navigation/destroy
router.navigate(ScreenId.WORDS);
router.navigate(ScreenId.VALLEY);
await flushFrames(6);
if (router.getCurrentScreenId() !== ScreenId.VALLEY) {
  throw new Error("Immediate navigation failed to stay on VALLEY");
}

// 2. Syllable Bridge (2-island + duplicate listener check + stale #win-word-img + replay)
const bridge = new SyllableBridgeScreen(appCtx);
stage.innerHTML = "";
bridge.mount(stage);
await flushFrames(3);
await advanceClock(1200);
stage.querySelector("#pill-mode-2").click();
await flushFrames(3);
await advanceClock(1200);
bridge.activeBranch = bridge.targetBranch === 0 ? 1 : 0;
bridge.handleBridgeArrival();
await flushFrames(4);
bridge.activeBranch = bridge.targetBranch;
// Скидаємо img.complete=false щоб перевірити приховування старого #win-word-img + onerror recovery
const winImgBefore = bridge.winCardEl.querySelector("#win-word-img");
winImgBefore.complete = false;
winImgBefore.naturalWidth = 0;
bridge.handleBridgeArrival();
await flushFrames(4);
if (winImgBefore.style.visibility !== "hidden") {
  throw new Error("Regression: Bridge #win-word-img must hide previous artwork while loading new image!");
}
if (typeof winImgBefore.onerror !== "function") {
  throw new Error("Regression: Bridge #win-word-img must define onerror recovery!");
}
winImgBefore.onerror();
if (winImgBefore.style.visibility !== "visible") {
  throw new Error("Regression: Bridge #win-word-img onerror must restore visibility!");
}
winImgBefore.complete = true;
winImgBefore.naturalWidth = 120;

// Перевірка відсутності дубльованого click-слухача на unloadedConsonantEl
{
  let voiceCalls = 0;
  const origVoice = sm.playVoice.bind(sm);
  sm.playVoice = (...a) => { voiceCalls++; return origVoice(...a); };
  bridge.unloadedConsonantEl.click();
  sm.playVoice = origVoice;
  if (voiceCalls !== 1) {
    throw new Error("Regression: Bridge unloadedConsonantEl fired playVoice " + voiceCalls + "x instead of 1x!");
  }
}

if (pm.getStars() < 1) throw new Error("Bridge win did not award star");
if (!bridge.cargoTileEl || bridge.cargoTileEl.style.display !== "none") {
  throw new Error("Regression: Consonant must be unloaded from pickup truck bed upon arrival!");
}
if (!bridge.unloadedConsonantEl || bridge.unloadedConsonantEl.style.display !== "inline-flex") {
  throw new Error("Regression: Unloaded consonant must appear on island next to vowel!");
}
const targetVowelEl = bridge.targetBranch === 0 ? bridge.vowelTileTopEl : bridge.vowelTileBottomEl;
const consLeft = parseFloat(bridge.unloadedConsonantEl.style.left);
const vowelLeft = parseFloat(targetVowelEl.style.left);
const tileTop = parseFloat(targetVowelEl.style.top);
const truckTop = parseFloat(bridge.pickupEl.style.top);
if (!(consLeft + 92 < vowelLeft && vowelLeft - (consLeft + 92) <= 12)) {
  throw new Error("Regression: Unloaded consonant must sit side-by-side right to the left of vowel!");
}
if (!(truckTop >= tileTop + 92 || truckTop + 140 <= tileTop)) {
  throw new Error("Regression: Parked pickup truck must NOT cover [М][А] tiles on island!");
}
const bridgeIdxBefore = bridge.currentIndex;
bridge.winCardEl.querySelector("#btn-win-replay").click();
if (bridge.roundCompleted !== false || bridge.currentIndex !== bridgeIdxBefore) {
  throw new Error("Regression: Bridge #btn-win-replay must reset exercise on same task!");
}
bridge.destroy();

// 3. Balloon Pop: Test D (intro-interrupt soft-lock + visibilitychange intro + post-pop Listen/Mascot & visibilitychange deadlock + BubbleParty milestone!)
const balloons = new BalloonPopScreen(appCtx);
stage.innerHTML = "";
balloons.mount(stage);
await flushFrames(2); // startRound() запущено, вступна озвучка триває (roundLocked=true, flightStarted=false)
if (!balloons.roundLocked || balloons.flightStarted) {
  throw new Error("BalloonPop should lock balloons while intro prompt plays");
}
// P0 #2: visibilitychange(hidden=true) під час інтро має автоматично розблокувати раунд без soft-lock!
document.hidden = true;
globalThis.dispatchDocumentEvent("visibilitychange", {});
if (balloons.roundLocked || !balloons.flightStarted) {
  throw new Error("Regression P0 #2: BalloonPop soft-locked on visibilitychange(hidden) during intro prompt!");
}
document.hidden = false;
globalThis.dispatchDocumentEvent("visibilitychange", {});
if (mockAudioCtxInstance) mockAudioCtxInstance.state = "running";

// Перевірка Listen під час інтро на новому раунді:
balloons.startRound();
if (!balloons.roundLocked || balloons.flightStarted) {
  throw new Error("BalloonPop startRound should lock balloons during intro");
}
stage.querySelector("#btn-listen").click();
await advanceClock(2000);
await flushFrames(4);
if (balloons.roundLocked || !balloons.flightStarted) {
  throw new Error("Regression: BalloonPop soft-locked when Listen was tapped during intro prompt!");
}
if (balloons.smartHintActive) throw new Error("Regression: BalloonPop auto-activated hint with 0 mistakes!");
const wrongBalloonIdx = balloons.slots.findIndex((s) => !s.choice.isCorrect);
balloons.onBalloonTapped(wrongBalloonIdx);
balloons.onBalloonTapped(wrongBalloonIdx);
if (!balloons.smartHintActive) throw new Error("Balloon smart hint did not activate after 2 wrong taps");

// P0 #1a: Під час post-pop win-послідовності клік по #btn-listen та маскоту НЕ блокує і НЕ подвоює перехід!
const idxBeforePop1 = balloons.currentIndex;
const rightBalloonIdx = balloons.slots.findIndex((s) => s.choice.isCorrect);
balloons.onBalloonTapped(rightBalloonIdx);
stage.querySelector("#btn-listen").click();
stage.querySelector(".mascot-canvas-btn").click();
await advanceClock(2200);
await flushFrames(4);
if (balloons.currentIndex !== (idxBeforePop1 + 1) % balloons.tasks.length) {
  throw new Error("Regression P0 #1: BalloonPop post-pop transition broke or double-incremented after #btn-listen/mascot tap (expected " + ((idxBeforePop1 + 1) % balloons.tasks.length) + ", got " + balloons.currentIndex + ")!");
}
await advanceClock(2000);
await flushFrames(4);

// P0 #1b: visibilitychange(hidden) під час post-pop win-послідовності (на кратному 5 зірок) НЕ губить BubbleParty і НЕ блокує перехід!
while (pm.getStars() % 5 !== 4) pm.addStar();
const idxBeforePop2 = balloons.currentIndex;
const rightBalloonIdx2 = balloons.slots.findIndex((s) => s.choice.isCorrect);
let partyTriggeredAfterInterrupt = false;
const origStartParty = bp.startParty.bind(bp);
bp.startParty = (onFin) => { partyTriggeredAfterInterrupt = true; return origStartParty(onFin); };
balloons.onBalloonTapped(rightBalloonIdx2);
document.hidden = true;
globalThis.dispatchDocumentEvent("visibilitychange", {});
await advanceClock(400);
document.hidden = false;
globalThis.dispatchDocumentEvent("visibilitychange", {});
if (mockAudioCtxInstance) mockAudioCtxInstance.state = "running";
if (!partyTriggeredAfterInterrupt) {
  throw new Error("Regression P0 #1: BalloonPop lost BubbleParty milestone when post-pop was interrupted by visibilitychange(hidden)!");
}
bp.stopParty(true);
bp.startParty = origStartParty;
await advanceClock(600);
await flushFrames(4);
if (balloons.currentIndex !== (idxBeforePop2 + 1) % balloons.tasks.length) {
  throw new Error("Regression P0 #1: BalloonPop post-pop deadlocked or double-incremented after visibilitychange(hidden) (expected " + ((idxBeforePop2 + 1) % balloons.tasks.length) + ", got " + balloons.currentIndex + ")!");
}
balloons.destroy();

// 3b. Регресія Батчу 1 (v5.17): швидкий вихід (🏠) з Balloon Pop посеред раунду та миттєвий повторний вхід при interrupted/stalled AudioContext
{
  router.navigate(ScreenId.BALLOONS);
  await flushFrames(2);
  const homeBtnReentry = stage.querySelector("#btn-home");
  if (!homeBtnReentry) throw new Error("BalloonPop missing #btn-home on reentry test");
  homeBtnReentry.click();
  if (router.getCurrentScreenId() !== ScreenId.VALLEY) {
    throw new Error("BalloonPop #btn-home did not return to VALLEY");
  }
  if (mockAudioCtxInstance) {
    mockAudioCtxInstance.state = "interrupted";
    mockAudioCtxInstance._blockAutoResume = true;
  }
  router.navigate(ScreenId.BALLOONS);
  await flushFrames(2);
  await advanceClock(1800);
  await flushFrames(3);
  const b2 = router.currentScreen;
  if (!b2 || b2.roundLocked || !b2.flightStarted) {
    throw new Error("Regression v5.17: BalloonPop did not auto-launch balloons on fast reentry with interrupted AudioContext!");
  }
  if (mockAudioCtxInstance) {
    mockAudioCtxInstance._blockAutoResume = false;
    mockAudioCtxInstance.state = "running";
  }
  router.navigate(ScreenId.VALLEY);
}

// 4. Syllable Train (tight coupling + onerror recovery + NO premature hint -> coupling + replay)
const train = new SyllableTrainScreen(appCtx);
stage.innerHTML = "";
train.mount(stage);
await flushFrames(4);
await advanceClock(2000);
if (train.hintShown) throw new Error("Regression: SyllableTrain auto-activated hint with 0 mistakes!");
if (!train.locoBtnEl || train.locoBtnEl.style.marginRight !== "-34px") {
  throw new Error("Regression: Locomotive and wagon must stay tightly coupled!");
}
if (typeof train.charImgEl.onerror !== "function") {
  throw new Error("Regression: SyllableTrain charImgEl must define onerror recovery!");
}
const wrongWagon = train.wagons.find((w) => !w.option.isCorrect);
train.handleWrongWagon(wrongWagon);
const rightWagon = train.wagons.find((w) => w.option.isCorrect);
train.completeCoupling(rightWagon);
await advanceClock(2500);
await flushFrames(4);
if (pm.getUnlockedWordsCount() < 1) throw new Error("Train coupling did not unlock word sticker");
const trainIdxBefore = train.currentIndex;
train.actionRowEl.querySelector("#btn-train-replay").click();
if (train.roundSolved !== false || train.currentIndex !== trainIdxBefore) {
  throw new Error("Regression: Train #btn-train-replay must reset exercise on same task!");
}
train.destroy();

// 5. Word Builder across all 5 rounds + Test E (intro-interrupt soft-lock via charCard, filled slot, visibilitychange + post-win synthesis interrupt!)
let capturedWordSeq = null;
const origPlaySeq = sm.playSequence.bind(sm);
sm.playSequence = (steps, cb, onCancel) => {
  capturedWordSeq = steps;
  return origPlaySeq(steps, cb, onCancel);
};
for (let r = 1; r <= LevelRepository.getRoundCount(); r++) {
  const wb = new WordBuilderScreen(appCtx);
  wb.loadRoundPool(r);
  stage.innerHTML = "";
  wb.mount(stage);
  await flushFrames(2);
  if (r === 1) {
    // Натискаємо на картку персонажа ПІД ЧАС вступного промпту — плитки мають розблокуватися після завершення!
    if (!wb.isPromptPlaying) throw new Error("WordBuilder should set isPromptPlaying during intro");
    wb.charCardEl.click();
    await advanceClock(2500);
    if (wb.isPromptPlaying) {
      throw new Error("Regression: WordBuilder soft-locked when charCard clicked during intro prompt!");
    }
    if (wb.tiles[0].el.style.pointerEvents !== "auto") {
      throw new Error("Regression: WordBuilder tiles remained disabled after charCard intro interrupt!");
    }
  } else if (r === 3) {
    // P0 #2: visibilitychange(hidden) під час інтро WordBuilder має розблокувати isPromptPlaying та плитки!
    if (!wb.isPromptPlaying) throw new Error("WordBuilder round 3 should set isPromptPlaying during intro");
    document.hidden = true;
    globalThis.dispatchDocumentEvent("visibilitychange", {});
    if (wb.isPromptPlaying || wb.tiles[0].el.style.pointerEvents !== "auto") {
      throw new Error("Regression P0 #2: WordBuilder soft-locked on visibilitychange(hidden) during intro!");
    }
    document.hidden = false;
    globalThis.dispatchDocumentEvent("visibilitychange", {});
    if (mockAudioCtxInstance) mockAudioCtxInstance.state = "running";
  } else {
    await advanceClock(2500);
  }
  await flushFrames(4);
  if (wb.hintShown) throw new Error("Regression: WordBuilder auto-selected letter with 0 mistakes!");
  const targetChars = Array.from(wb.currentTask().targetWord);
  for (let slotIdx = 0; slotIdx < targetChars.length; slotIdx++) {
    const ch = targetChars[slotIdx];
    const matchingTile = wb.tiles.find((t) => !t.used && t.letter === ch);
    if (!matchingTile) throw new Error("Missing tile for letter " + ch);
    wb.placeTileIntoSlot(matchingTile, slotIdx);
    // У раунді 2 перевіряємо клік по заповненому слоту під час повторного «Послухай»
    if (r === 2 && slotIdx === 0) {
      stage.querySelector("#btn-listen").click();
      wb.slotEls[0].click();
      if (!wb.isPromptPlaying) throw new Error("Slot click during prompt should not break prompt state");
      await advanceClock(2500);
      if (wb.isPromptPlaying) {
        throw new Error("Regression: WordBuilder remained locked in isPromptPlaying after slot tap during listen!");
      }
    }
  }
  // P0 #1: У раунді 3 перериваємо синтез одразу після складання слова (#btn-listen + visibilitychange),
  // перевіряючи миттєве розкриття силуету та доступність #btn-word-next!
  if (r === 3) {
    stage.querySelector("#btn-listen").click();
    if (wb.charImgEl.classList.contains("silhouette-mystery")) {
      throw new Error("Regression P0 #1: WordBuilder silhouette stayed hidden after #btn-listen interrupted synthesis!");
    }
    if (!wb.charBadgeEl.classList.contains("revealed")) {
      throw new Error("Regression P0 #1: WordBuilder badge did not reveal after synthesis interruption!");
    }
    if (wb.actionRowEl.style.display !== "flex" || !wb.actionRowEl.querySelector("#btn-word-next")) {
      throw new Error("Regression P0 #1: WordBuilder #btn-word-next must remain visible after synthesis interruption!");
    }
  } else if (r === 4) {
    document.hidden = true;
    globalThis.dispatchDocumentEvent("visibilitychange", {});
    document.hidden = false;
    globalThis.dispatchDocumentEvent("visibilitychange", {});
    if (mockAudioCtxInstance) mockAudioCtxInstance.state = "running";
    if (wb.charImgEl.classList.contains("silhouette-mystery") || !wb.charBadgeEl.classList.contains("revealed")) {
      throw new Error("Regression P0 #1: WordBuilder silhouette stayed hidden after visibilitychange(hidden) interrupted synthesis!");
    }
    if (wb.actionRowEl.style.display !== "flex" || !wb.actionRowEl.querySelector("#btn-word-next")) {
      throw new Error("Regression P0 #1: WordBuilder #btn-word-next unavailable after visibilitychange(hidden)!");
    }
  } else {
    await advanceClock(2500);
  }
  if (!capturedWordSeq || capturedWordSeq[0].clipId !== null || capturedWordSeq[0].pauseAfterMs < 400) {
    throw new Error("Regression: WordBuilder must insert clean silence pause before 1st letter synthesis!");
  }
  if (!wb.arcsCanvas || !wb.arcsCanvas.canvas.style.width.endsWith("px")) {
    throw new Error("Regression: SyllableArcsCanvas must set explicit px width to avoid right-shifted arc!");
  }
  const wbIdxBefore = wb.taskIndex;
  wb.actionRowEl.querySelector("#btn-word-replay").click();
  if (wb.roundCompleted !== false || wb.taskIndex !== wbIdxBefore) {
    throw new Error("Regression: WordBuilder #btn-word-replay must reset exercise on same word!");
  }
  await advanceClock(1200);
  wb.destroy();
}
sm.playSequence = origPlaySeq;

// Regression bug-232245: Safari double-tap zoom guard on dblclick
let dblPrevented = false;
for (const fn of (docListeners["dblclick"] || [])) {
  fn({ preventDefault() { dblPrevented = true; } });
}
if (!dblPrevented) {
  throw new Error("Regression: document dblclick must call preventDefault() to block Safari double-tap zoom!");
}

// Test F: BubblePartyOverlay banner position (must NOT overlap top HUD 0..84 or character card 88..283) + mid-party navigate cleanup!
{
  canvasTextCalls = [];
  let zombieCallbackFired = false;
  bp.startParty(() => { zombieCallbackFired = true; });
  await flushFrames(3);
  const bannerCall = canvasTextCalls.find((c) => c.text.includes("Свято бульбашок"));
  if (!bannerCall) throw new Error("BubblePartyOverlay did not render celebration banner!");
  if (bannerCall.y <= 290) {
    throw new Error("Regression: BubblePartyOverlay banner y=" + bannerCall.y + " overlaps top HUD or character card (y<=283)!");
  }
  router.navigate(ScreenId.STICKERS);
  await advanceClock(7000);
  await flushFrames(6);
  if (zombieCallbackFired) {
    throw new Error("Regression: ScreenRouter.navigate() did not cancel active BubblePartyOverlay callback!");
  }
  if (bp.canvas.style.display !== "none") {
    throw new Error("Regression: BubblePartyOverlay canvas stayed visible after navigation!");
  }
}

// Test F2: Нова міні-гра «Пам’ять: Слово ↔ Картинка» (станція в Долині, 6 | 8, незбіг, збіг усіх пар, +1 ⭐ за пару, «Ще раз!»)
{
  router.navigate(ScreenId.VALLEY);
  await flushFrames(2);
  const memStation = stage.querySelector("#station-memory");
  if (!memStation) throw new Error("ValleyHomeScreen missing #station-memory node!");
  router.navigate(ScreenId.MEMORY);
  await flushFrames(2);

  const slots = stage.querySelectorAll(".memory-card-slot");
  if (slots.length !== 6) {
    throw new Error("MemoryGameScreen must start with 6 cards (3 pairs), got " + slots.length);
  }
  const starsBefore = pm.getStars();

  // Групуємо картки за pairId
  const byPair = {};
  for (const s of slots) {
    const pid = s.getAttribute("data-pair-id");
    if (!byPair[pid]) byPair[pid] = [];
    byPair[pid].push(s);
  }
  const pairIds = Object.keys(byPair);
  if (pairIds.length !== 3) {
    throw new Error("MemoryGameScreen expected 3 distinct pairs, got " + pairIds.length);
  }

  // 1) Тест незбігу + автозакриття через 1400 мс
  byPair[pairIds[0]][0].querySelector(".memory-card-btn").click();
  await advanceClock(220);
  byPair[pairIds[1]][0].querySelector(".memory-card-btn").click();
  await advanceClock(1600);

  // 2) Збираємо всі 3 пари (+3 зірочки)
  for (const pid of pairIds) {
    const wordSlot = byPair[pid].find((el) => el.getAttribute("data-card-kind") === "word");
    const imgSlot = byPair[pid].find((el) => el.getAttribute("data-card-kind") === "image");
    wordSlot.querySelector(".memory-card-btn").click();
    await advanceClock(220);
    const spkBtn = wordSlot.querySelector(".memory-speak-btn");
    if (spkBtn) spkBtn.click();
    await advanceClock(220);
    imgSlot.querySelector(".memory-card-btn").click();
    await advanceClock(4000);
    await flushFrames(4);
  }

  if (pm.getStars() !== starsBefore + 3) {
    throw new Error("MemoryGameScreen must award +1 star per pair (expected " + (starsBefore + 3) + ", got " + pm.getStars() + ")");
  }

  // Перемикач 8 карток (4 пари)
  const btn8 = stage.querySelector("#btn-memory-size-8");
  if (!btn8) throw new Error("MemoryGameScreen missing #btn-memory-size-8!");
  btn8.click();
  await flushFrames(2);
  if (stage.querySelectorAll(".memory-card-slot").length !== 8) {
    throw new Error("MemoryGameScreen switching to 8 cards did not render 8 slots!");
  }
}

// Test G: Sticker Book theme tabs + FamilyPhotoStore local substitution + ParentDashboardModal Adult Math Gate (keypad fail->new challenge + pass + links + clean texts)
{
  // Перевіряємо FamilyPhotoStore: збереження в localStorage, підстановка в StickerBookScreen зі збереженням .silhouette-mystery, скидання в 1 клік
  const fps = FamilyPhotoStore.getInstance();
  fps.resetAllPhotos();
  const samplePortrait = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=";
  if (!fps.setPhoto("img_dad", samplePortrait)) {
    throw new Error("FamilyPhotoStore.setPhoto('img_dad') failed!");
  }
  if (fps.resolveImageSrc("assets/svg/img_dad.svg") !== samplePortrait) {
    throw new Error("FamilyPhotoStore.resolveImageSrc failed to substitute img_dad!");
  }
  router.navigate(ScreenId.STICKERS);
  await flushFrames(2);
  const stickerImgs = stage.querySelectorAll(".sticker-img");
  const customDadSticker = stickerImgs.find((img) => img.getAttribute("src") === samplePortrait);
  if (!customDadSticker || !customDadSticker.classList.contains("family-photo-round")) {
    throw new Error("StickerBookScreen did not render custom FamilyPhotoStore portrait with .family-photo-round!");
  }

  const themeTabs = stage.querySelectorAll("#sticker-theme-tabs button");
  if (themeTabs.length < 3) throw new Error("StickerBookScreen did not render theme filter tabs!");
  themeTabs[1].click();
  await flushFrames(2);

  const solveGateExpr = (exprText) => {
    const mulM = exprText.match(/(\d+)\s*×\s*(\d+)\s*=\s*\?/);
    if (mulM) return Number(mulM[1]) * Number(mulM[2]);
    const addM = exprText.match(/(\d+)\s*\+\s*(\d+)\s*=\s*\?/);
    if (addM) return Number(addM[1]) + Number(addM[2]);
    throw new Error("Adult Math Gate equation format unrecognized: " + exprText);
  };
  const typeGateNumber = (backdrop, numStr) => {
    for (const ch of String(numStr)) {
      const kBtn = backdrop.querySelector('#math-keypad [data-key="' + ch + '"]');
      if (!kBtn) throw new Error("Math Gate keypad missing digit button: " + ch);
      kBtn.click();
    }
    const okBtn = backdrop.querySelector('#math-keypad [data-key="submit"]');
    if (!okBtn) throw new Error("Math Gate keypad missing submit button!");
    okBtn.click();
  };

  // Adult Math Gate: неправильна відповідь НЕ відкриває дашборд і генерує НОВИЙ приклад
  appCtx.openParentGate();
  const eq1El = parentModal.backdropEl.querySelector("#math-equation-display");
  const expr1 = eq1El.textContent;
  const ans1 = solveGateExpr(expr1);
  typeGateNumber(parentModal.backdropEl, String(ans1 + 1));
  if (parentModal.backdropEl.querySelector("#sw-status-line") !== null) {
    throw new Error("Adult Math Gate must NOT open dashboard on wrong answer!");
  }
  const expr2 = parentModal.backdropEl.querySelector("#math-equation-display").textContent;
  if (expr2 === expr1) {
    throw new Error("Adult Math Gate must generate a new challenge after wrong answer!");
  }

  // Adult Math Gate: правильна відповідь відкриває дашборд
  const ans2 = solveGateExpr(expr2);
  typeGateNumber(parentModal.backdropEl, String(ans2));
  const swStatus = parentModal.backdropEl.querySelector("#sw-status-line");
  if (!swStatus) throw new Error("ParentDashboardModal failed to open after correct Adult Math Gate answer!");
  if (parentModal.backdropEl.querySelector("#offline-setup-box") !== null) {
    throw new Error("Regression: ParentDashboardModal must NOT contain offline-setup-box (.cer/VPN instructions)!");
  }
  if (parentModal.backdropEl.querySelector("#btn-toggle-qa-mode") !== null) {
    throw new Error("Regression: Prod ParentDashboardModal must NOT render #btn-toggle-qa-mode when DEV_QA=false!");
  }
  const dashHtml = parentModal.backdropEl.querySelector(".modal-card").innerHTML;
  for (const forbidden of ['iPad Pro 10.5"', "Mac можна вимикати", "фізичну кнопку Home", "tosia-ipad-rootCA.cer", "Режим тестування"]) {
    if (dashHtml.includes(forbidden)) {
      throw new Error("Regression: ParentDashboardModal still contains forbidden dev text: " + forbidden);
    }
  }
  for (const requiredLink of ["privacy.html", "support.html", "mailto:apps@orbitatomlab.com", "https://orbitatomlab.com"]) {
    if (!dashHtml.includes(requiredLink)) {
      throw new Error("ParentDashboardModal missing required link behind Parental Gate: " + requiredLink);
    }
  }
  const resetDadBtn = parentModal.backdropEl.querySelector('[data-family-reset="img_dad"]');
  if (!resetDadBtn) {
    throw new Error("ParentDashboardModal FamilyPhotosSection missing 1-click reset button for custom img_dad!");
  }
  resetDadBtn.click();
  if (fps.hasCustomPhoto("img_dad")) {
    throw new Error("FamilyPhotosSection 1-click reset failed to clear img_dad!");
  }
  // Перевірка перемикача звуку (Mute/Unmute) у Батьківському куточку + localStorage + неблокуючий playSequence
  const muteBtn = parentModal.backdropEl.querySelector("#btn-toggle-sound-mute");
  if (!muteBtn) throw new Error("ParentDashboardModal missing #btn-toggle-sound-mute button!");
  muteBtn.click();
  if (!sm.isMuted() || globalThis.localStorage.getItem("paw_reading_muted_v1") !== "1") {
    throw new Error("Sound mute toggle did not persist muted='1' to localStorage!");
  }
  const startsWhileMutedBefore = audioMetrics.starts;
  let mutedStepHit = false;
  let mutedSeqDone = false;
  sm.playVoice("snd_ma");
  sm.playEffect("snd_pop");
  sm.playSequence(
    [SoundManager.stepWithAction("snd_ma", 40, () => { mutedStepHit = true; })],
    () => { mutedSeqDone = true; }
  );
  await advanceClock(400);
  if (audioMetrics.starts !== startsWhileMutedBefore) {
    throw new Error("Regression: SoundManager played audio while muted!");
  }
  if (!mutedStepHit || !mutedSeqDone) {
    throw new Error("Regression: Muted playSequence must still invoke onStepStart and onComplete so games never soft-lock!");
  }
  muteBtn.click();
  if (sm.isMuted() || globalThis.localStorage.getItem("paw_reading_muted_v1") !== "0") {
    throw new Error("Sound mute toggle did not restore unmuted='0' in localStorage!");
  }

  // Перевірка експериментального перемикача «Казкова Долина» у Батьківському куточку + рендер StorybookValleyScreen
  const valleyStyleBtn = parentModal.backdropEl.querySelector("#btn-toggle-valley-style");
  if (!valleyStyleBtn) throw new Error("ParentDashboardModal missing #btn-toggle-valley-style!");
  valleyStyleBtn.click();
  if (!ValleyStylePreferences.getInstance().isStorybook() || globalThis.localStorage.getItem("paw_reading_valley_style_v1") !== "storybook") {
    throw new Error("Valley style toggle did not persist 'storybook' to paw_reading_valley_style_v1!");
  }
  parentModal.backdropEl.querySelector("#btn-dash-close").click();
  if (parentModal.backdropEl !== null) throw new Error("ParentDashboardModal did not close on #btn-dash-close!");

  const sbRouter = new ScreenRouter(stage);
  const sbCtx = Object.assign({}, appCtx, { navigate: (id) => sbRouter.navigate(id) });
  sbRouter.setContext(sbCtx);
  sbRouter.register(ScreenId.VALLEY, (c) => ValleyStylePreferences.getInstance().isStorybook() ? new StorybookValleyScreen(c) : new ValleyHomeScreen(c));
  sbRouter.register(ScreenId.MEMORY, (c) => new MemoryGameScreen(c));
  sbRouter.navigate(ScreenId.VALLEY);
  await flushFrames(3);
  if (stage.querySelectorAll(".sb-station-hotspot").length !== 6 || stage.querySelectorAll(".sb-quick-pill").length !== 6) {
    throw new Error("StorybookValleyScreen must render 6 station hotspots and 6 quickbar pills!");
  }
  if (stage.querySelector("#app-version-badge") !== null) {
    throw new Error("StorybookValleyScreen child HUD must NOT render #app-version-badge!");
  }
  const sbDoggy = stage.querySelector("#sb-valley-doggy");
  if (!sbDoggy) {
    throw new Error("Regression bug-20261218-200133: StorybookValleyScreen must render live doggy #sb-valley-doggy on the valley footpath!");
  }
  const sbMusicBtn = stage.querySelector("#btn-valley-music");
  if (!sbMusicBtn) {
    throw new Error("StorybookValleyScreen must render always-visible music toggle button #btn-valley-music!");
  }
  sbMusicBtn.click();
  if (homeMusic.isEnabled() !== false || globalThis.localStorage.getItem("paw_reading_home_music_v1") !== "0") {
    throw new Error("Clicking #btn-valley-music must disable home music and persist '0' to paw_reading_home_music_v1!");
  }
  sbMusicBtn.click();
  if (homeMusic.isEnabled() !== true || globalThis.localStorage.getItem("paw_reading_home_music_v1") !== "1") {
    throw new Error("Second click on #btn-valley-music must re-enable home music!");
  }
  if (stage.querySelector("#sb-doggy-bubble") !== null) {
    throw new Error("Regression bug-20261218-202012: StorybookValleyScreen must NOT render speech bubble #sb-doggy-bubble over doggy!");
  }
  sbDoggy.click();
  stage.querySelector("#btn-time-of-day").click();
  await flushFrames(2);
  stage.querySelector("#sb-station-memory").click();
  await advanceClock(150);
  if (sbRouter.getCurrentScreenId() !== ScreenId.MEMORY) {
    throw new Error("StorybookValleyScreen #sb-station-memory click did not navigate to MEMORY!");
  }
  // Повертаємо дефолтний classic для подальших перевірок
  ValleyStylePreferences.getInstance().setStyle("classic");
}

// Test G2: SoundManager visibilitychange / pagehide stop + AudioPreloadQueue batch limit (<= 6 concurrent)
{
  sm.playLoop("snd_m_loop");
  await advanceClock(80);
  const stopsBeforeVis = audioMetrics.stops;
  document.hidden = true;
  globalThis.dispatchDocumentEvent("visibilitychange", {});
  if (audioMetrics.stops <= stopsBeforeVis || sm.activeLoopClipId !== null) {
    throw new Error("Regression: SoundManager did not stop active loop on visibilitychange(hidden=true)!");
  }
  document.hidden = false;
  globalThis.dispatchDocumentEvent("visibilitychange", {});
  if (mockAudioCtxInstance) mockAudioCtxInstance.state = "running";

  sm.playLoop("snd_m_loop");
  await advanceClock(80);
  const stopsBeforeHide = audioMetrics.stops;
  globalThis.dispatchWindowEvent("pagehide", {});
  if (audioMetrics.stops <= stopsBeforeHide || sm.activeLoopClipId !== null) {
    throw new Error("Regression: SoundManager did not stop active loop on pagehide!");
  }

  let activeJobs = 0;
  let peakJobs = 0;
  let completedJobs = 0;
  const q = new AudioPreloadQueue(async () => {
    activeJobs++;
    if (activeJobs > peakJobs) peakJobs = activeJobs;
    await new Promise((resolve) => setTimeout(resolve, 15));
    activeJobs--;
    completedJobs++;
  }, 6);
  q.enqueue(Array.from({ length: 24 }, (_, idx) => "clip_" + idx), false);
  await advanceClock(500);
  if (completedJobs !== 24 || peakJobs > 6 || peakJobs < 2) {
    throw new Error("Regression: AudioPreloadQueue batch concurrency failed (completed=" + completedJobs + ", peak=" + peakJobs + ")!");
  }
}

// Test G3: ScreenRouter try/catch error boundary (crash in game screen safely recovers to VALLEY)
{
  const errRouter = new ScreenRouter(stage);
  errRouter.setContext(appCtx);
  errRouter.register(ScreenId.VALLEY, (c) => new ValleyHomeScreen(c));
  errRouter.register(ScreenId.BRIDGE, () => ({
    mount() { throw new Error("Simulated screen crash"); },
    destroy() {},
  }));
  errRouter.navigate(ScreenId.BRIDGE);
  if (errRouter.getCurrentScreenId() !== ScreenId.VALLEY) {
    throw new Error("Regression: ScreenRouter error boundary failed to recover to VALLEY on screen mount crash!");
  }
}

// Multi-viewport layout test (iPhone SE, iPhone 14, iPad Portrait, iPad Landscape, Safari Tabs, Desktop)
for (const [vw, vh] of [[375, 667], [390, 844], [768, 1024], [834, 1112], [1112, 764], [1112, 834], [1440, 900]]) {
  globalThis.innerWidth = vw;
  globalThis.innerHeight = vh;
  stage.width = vw; stage.height = vh;
  stage.clientWidth = vw; stage.clientHeight = vh;
  globalThis.dispatchWindowEvent("resize", {});
  router.navigate(ScreenId.WORDS);
  await flushFrames(3);
  await advanceClock(600);
  router.navigate(ScreenId.STICKERS);
  await flushFrames(3);
}

// Drag gesture lifecycle test (pointerdown -> pointermove -> pointercancel) on WordBuilder tile + Batch 2 (v5.18) guards
{
  const wbDrag = new WordBuilderScreen(appCtx);
  stage.innerHTML = "";
  wbDrag.mount(stage);
  await flushFrames(2);
  await advanceClock(2500);
  if (wbDrag.tiles && wbDrag.tiles.length > 0) {
    const tEl = wbDrag.tiles[0].el;
    tEl.dispatch("pointerdown", { clientX: 300, clientY: 620, pointerId: 7 });
    globalThis.dispatchWindowEvent("pointercancel", { clientX: 300, clientY: 620, pointerId: 7 });
    if (wbDrag.wrongTries !== 0 || wbDrag.filledFlags.some(Boolean)) {
      throw new Error("Regression v5.18: WordBuilder pointercancel must NOT count attempt or mistake!");
    }
    tEl.dispatch("pointerdown", { clientX: 300, clientY: 620, pointerId: 8 });
    stage.querySelector("#btn-listen").click();
    if (wbDrag.dragState !== null) {
      throw new Error("Regression v5.18: WordBuilder playWordPrompt() must reset active dragState!");
    }
    await flushFrames(3);
  }
  wbDrag.destroy();

  // BubblePartyOverlay ctx === null guard must hide canvas & invoke onFinished
  const origBpGetCtx = bp.canvas.getContext;
  bp.canvas.getContext = () => null;
  let nullCtxFinished = false;
  bp.startParty(() => { nullCtxFinished = true; });
  await flushFrames(2);
  bp.canvas.getContext = origBpGetCtx;
  if (!nullCtxFinished || bp.canvas.style.display !== "none") {
    throw new Error("Regression v5.18: BubblePartyOverlay ctx===null must call stopParty(true) and hide canvas!");
  }
}

// Offline persistence reload verification
const savedRawBeforeReload = globalThis.localStorage.getItem("paw_reading_progress_v3");
if (!savedRawBeforeReload) throw new Error("Progress was not persisted to localStorage!");
const parsedReload = JSON.parse(savedRawBeforeReload);
if (parsedReload.totalStars !== pm.getStars() || parsedReload.unlockedWords.length !== pm.getUnlockedWordsCount()) {
  throw new Error("Persisted localStorage JSON does not match active ProgressManager state!");
}

// Test H (Prod): DEV_QA=false guarantees zero QaBridge button/logs even with ?qa=1, deferred SW update, and Capacitor SW disable
if (DEV_QA !== false) {
  throw new Error("Prod E2E bundle MUST have DEV_QA === false!");
}
if (document.getElementById("btn-qa-bug-floating") !== null) {
  throw new Error("Regression: Prod build with ?qa=1 must NOT mount #btn-qa-bug-floating!");
}
if (qaLogCalls !== 0 || qaSentPayloads.length !== 0) {
  throw new Error("Regression: Prod build must send ZERO /__qa/* requests!");
}
// Перевірка: controllerchange під час гри (WORDS) НЕ викликає миттєвий reload, а перезавантажує при поверненні на VALLEY
{
  const swTestRouter = new ScreenRouter(stage);
  swTestRouter.setContext(appCtx);
  swTestRouter.register(ScreenId.VALLEY, (c) => new ValleyHomeScreen(c));
  swTestRouter.register(ScreenId.WORDS, (c) => new WordBuilderScreen(c));
  const listenersBefore = (swListeners["controllerchange"] || []).length;
  registerOfflineServiceWorker(swTestRouter);
  const newCcListeners = (swListeners["controllerchange"] || []).slice(listenersBefore);
  if (newCcListeners.length === 0) {
    throw new Error("registerOfflineServiceWorker did not attach controllerchange listener!");
  }
  swTestRouter.navigate(ScreenId.WORDS);
  const reloadsBefore = reloadCalls;
  for (const fn of newCcListeners) fn({});
  if (reloadCalls !== reloadsBefore) {
    throw new Error("Regression: SW controllerchange must NOT call window.location.reload() mid-game!");
  }
  swTestRouter.navigate(ScreenId.VALLEY);
  if (reloadCalls !== reloadsBefore + 1) {
    throw new Error("Regression: Deferred SW update should reload cleanly when returning to VALLEY!");
  }

  // Перевірка: всередині Capacitor Service Worker НЕ реєструється
  const regsBeforeCap = swRegisterCalls;
  globalThis.Capacitor = { isNativePlatform: () => true };
  registerOfflineServiceWorker(swTestRouter);
  delete globalThis.Capacitor;
  if (swRegisterCalls !== regsBeforeCap) {
    throw new Error("Regression: Service Worker must be disabled inside Capacitor native platform!");
  }
}

if (uncaughtErrors.length > 0) {
  throw new Error("Unexpected console.error during Gate 5 E2E: " + uncaughtErrors.join(" | "));
}

print("QA_E2E_RESULT_JSON:" + JSON.stringify({
  stars: pm.getStars(),
  unlockedStickers: pm.getUnlockedWordsCount(),
  springDiff: Number(springDiff.toFixed(8)),
  qaLogCalls,
  audioStarts: audioMetrics.starts,
}));
})().catch((err) => {
  print("ASYNC_E2E_ERROR:" + (err && err.message ? err.message + " | " : "") + (err && err.stack ? err.stack : err));
  throw err;
});
})();
"""

    full_script = harness_js + "\n" + prod_bundle_code.replace("\n})();\n", "\n" + e2e_assertions)
    res = subprocess.run([str(JSC_BIN), "-e", full_script], capture_output=True, text=True)
    if res.returncode != 0 or "QA_E2E_RESULT_JSON:" not in res.stdout:
        raise RuntimeError(
            f"❌ WebKit Prod E2E симуляція провалилася (код {res.returncode}):\nSTDOUT:\n{res.stdout}\nSTDERR:\n{res.stderr}"
        )

    marker_line = [ln for ln in res.stdout.splitlines() if ln.startswith("QA_E2E_RESULT_JSON:")][0]
    metrics = json.loads(marker_line.split("QA_E2E_RESULT_JSON:", 1)[1])
    assert metrics["stars"] >= 6, f"Очікувалось >=6 зірочок після проходження ігор, отримано {metrics['stars']}"
    assert metrics["unlockedStickers"] >= 4, f"Очікувалось >=4 відкритих наклейок, отримано {metrics['unlockedStickers']}"
    assert metrics["qaLogCalls"] == 0, "Prod-збірка не повинна відправляти /__qa/log"
    assert metrics["audioStarts"] >= 10, f"Mock AudioContext мав реально програти аудіо, отримано {metrics['audioStarts']}"

    # Окремий LAN-dev тест для QaBridge (--lan-dev, include_qa=True): баг-репорт і Round 5 у progressSnapshot
    dev_qa_assertions = r"""
(async () => {
if (DEV_QA !== true) throw new Error("LAN-dev bundle must have DEV_QA === true!");
const qa = QaBridge.getInstance();
qa.setQaModeEnabled(true);
qa.openBugReporter();
qa.overlayEl.querySelector("#qa-btn-pick-spot").click();
qa.overlayEl.dispatch("pointerdown", { clientX: 512, clientY: 390 });
qa.overlayEl.querySelector("#qa-btn-send").click();
for (let i = 0; i < 8; i++) await Promise.resolve();
if (qaSentPayloads.length !== 1 || qaSentPayloads[0].progressSnapshot.roundsEnabled[5] !== true) {
  throw new Error("Regression: LAN-dev QaBridge progressSnapshot.roundsEnabled must include Round 5!");
}
print("DEV_QA_OK");
})().catch((err) => {
  print("DEV_QA_ERROR:" + (err && err.message ? err.message : err));
  throw err;
});
})();
"""
    dev_script = harness_js + "\n" + dev_bundle_code.replace("\n})();\n", "\n" + dev_qa_assertions)
    res_dev = subprocess.run([str(JSC_BIN), "-e", dev_script], capture_output=True, text=True)
    if res_dev.returncode != 0 or "DEV_QA_OK" not in res_dev.stdout:
        raise RuntimeError(
            f"❌ WebKit LAN-dev QaBridge перевірка провалилася (код {res_dev.returncode}):\nSTDOUT:\n{res_dev.stdout}\nSTDERR:\n{res_dev.stderr}"
        )

    print(
        f"   ✅ E2E-симуляція (Prod DEV_QA=false + відкладений SW + Capacitor guard + LAN-dev QaBridge) УСПІШНА "
        f"(зірочок: {metrics['stars']}, наклейок: {metrics['unlockedStickers']}, аудіо-запусків: {metrics['audioStarts']}, 120Hz похибка: {metrics['springDiff']})!"
    )


def gate_6_android_jvm_and_bug_triage() -> None:
    print("🔍 [Gate 6/7] Компіляція та JVM Unit-тести Android Java 17 + Аудит баг-репортів iPad...")
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "run_android_jvm_tests.py")], check=True, env=build_env())
    subprocess.run(["python3", str(REPO_ROOT / "tools" / "triage_ipad_bugs.py"), "--check"], check=True, env=build_env())


def gate_7_architecture_and_hygiene(prod_hygiene: bool = True) -> None:
    print("🔍 [Gate 7/7] Архітектурні межі (4 рівні), ліміти файлів, гігієна скриптів та чистота prod dist/...")
    cmd = ["python3", str(REPO_ROOT / "tools" / "verify_architecture_and_hygiene.py")]
    if prod_hygiene:
        cmd.append("--prod-hygiene")
    subprocess.run(cmd, check=True, env=build_env())


def main() -> None:
    parser = argparse.ArgumentParser(description="Повний 7-рівневий авто-тест Лапо-Місія (macOS + Linux CI)")
    mode_group = parser.add_mutually_exclusive_group()
    mode_group.add_argument(
        "--fast",
        action="store_true",
        help="Швидкий режим (< 4 с для pre-commit): Gate 1 (tsc + Vitest), Gate 2 (швидкі аудити), Gate 6 (Android JVM + triage), Gate 7 (архітектура)",
    )
    mode_group.add_argument(
        "--full",
        action="store_true",
        help="Повний режим (за замовчуванням): усі 7 гейтів разом із збіркою dist/, precache, sw.js, WebKit E2E та --prod-hygiene",
    )
    parser.add_argument("--require-tsc", action="store_true", help="Вимагати встановленого tsc --noEmit та vitest")
    parser.add_argument("--require-jsc", action="store_true", help="Вимагати macOS WebKit jsc (падати на Linux CI замість пропуску Gate 4 & 5)")
    parser.add_argument("--prod-hygiene", action="store_true", default=True, help="Перевірка чистоти prod dist/ у --full (увімкнено за замовчуванням)")
    parser.add_argument("--skip-prod-hygiene", action="store_true", help="Пропустити перевірку чистоти prod dist/")
    args = parser.parse_args()

    t0 = time.perf_counter()
    is_fast = bool(args.fast)
    mode_title = "ШВИДКОЇ ПЕРЕВІРКИ (--fast: Gates 1, 2, 6, 7)" if is_fast else "ПОВНОЇ АВТОМАТИЧНОЇ ПЕРЕВІРКИ (--full: Gates 1–7)"

    print("=" * 74)
    print(f"🛡️  ЗАПУСК {mode_title} «ЛАПО-МІСІЯ»")
    print("=" * 74)
    gate_1_typescript_checks(require_tsc=args.require_tsc, fast=is_fast)
    gate_2_shared_assets_audit(fast=is_fast)
    if not is_fast:
        gate_3_build_and_precache()
        gate_4_and_5_webkit_e2e_simulation(require_jsc=args.require_jsc)
    gate_6_android_jvm_and_bug_triage()
    gate_7_architecture_and_hygiene(prod_hygiene=(not is_fast and not args.skip_prod_hygiene))
    elapsed = time.perf_counter() - t0
    print("=" * 74)
    done_label = "ШВИДКУ ПЕРЕВІРКУ (--fast)" if is_fast else "УСІ 7 РІВНІВ ПЕРЕВІРКИ (--full)"
    print(f"🎉 {done_label} ПРОЙДЕНО УСПІШНО за {elapsed:.2f} с! Жодних регресій не виявлено.")
    print("=" * 74)


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"\n{exc}", file=sys.stderr)
        sys.exit(1)
