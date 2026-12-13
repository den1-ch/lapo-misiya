#!/usr/bin/env python3
"""
Швидкий компілятор та раннер JVM Unit-тестів для Android Java 17 (`< 1 с` без Gradle/емулятора):
  • Генерує актуальний `com.reading.pawreading.R` зі справжніх файлів `app/src/main/res` + `shared-assets/res`.
  • Підкладає легкі in-memory стабілізатори для `android.content.Context` та `android.content.SharedPreferences`.
  • Компілює справжні продакшн-класи `app/src/main/java/com/reading/pawreading/data/**/*.java`
    (та порти, якщо присутні) + тестовий набір `app/src/test/java/**/*.java` через системний `/usr/bin/javac --release 17`.
  • Запускає всі тести через `/usr/bin/java -ea com.reading.pawreading.PawReadingJvmTestSuite`.
"""

from __future__ import annotations

import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Dict, List, Set

REPO_ROOT = Path(__file__).resolve().parent.parent
MAIN_JAVA = REPO_ROOT / "app" / "src" / "main" / "java"
TEST_JAVA = REPO_ROOT / "app" / "src" / "test" / "java"
RES_DIRS = [
    REPO_ROOT / "app" / "src" / "main" / "res",
    REPO_ROOT / "shared-assets" / "res",
]

def resolve_jdk_bins() -> tuple[Path, Path]:
    import os

    candidates = []
    if os.environ.get("JAVA_HOME"):
        candidates.append(Path(os.environ["JAVA_HOME"]) / "bin")
    candidates.extend(
        [
            Path("/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin"),
            Path("/opt/homebrew/opt/openjdk@17/bin"),
            Path("/opt/homebrew/opt/openjdk/bin"),
            Path("/usr/bin"),
        ]
    )
    for bin_dir in candidates:
        jc = bin_dir / "javac"
        jv = bin_dir / "java"
        if jc.exists() and jv.exists():
            probe = subprocess.run([str(jc), "-version"], capture_output=True, text=True)
            if probe.returncode == 0:
                return jc, jv
    raise RuntimeError("❌ Не знайдено робочий JDK (перевірте Android Studio JBR або JAVA_HOME)!")


def collect_resources() -> Dict[str, Set[str]]:
    buckets: Dict[str, Set[str]] = {"drawable": set(), "raw": set(), "layout": set(), "string": set()}
    for base in RES_DIRS:
        if not base.exists():
            continue
        for sub in sorted(base.iterdir()):
            if not sub.is_dir():
                continue
            rtype = sub.name.split("-")[0]
            if rtype in ("drawable", "raw", "layout"):
                for f in sub.iterdir():
                    if not f.name.startswith(".") and f.is_file():
                        buckets[rtype].add(f.stem)
    return buckets


def write_generated_stubs(stub_src_dir: Path) -> None:
    buckets = collect_resources()

    # 1. Згенерований R.java зі справжніх ресурсів репозиторію
    r_file = stub_src_dir / "com" / "reading" / "pawreading" / "R.java"
    r_file.parent.mkdir(parents=True, exist_ok=True)
    lines = ["package com.reading.pawreading;", "public final class R {"]
    next_id = 1000
    for rtype in ("drawable", "raw", "layout"):
        lines.append(f"  public static final class {rtype} {{")
        for name in sorted(buckets[rtype]):
            next_id += 1
            lines.append(f"    public static final int {name} = {next_id};")
        lines.append("  }")
    lines.append("}")
    r_file.write_text("\n".join(lines) + "\n", encoding="utf-8")

    # 2. Мінімальний in-memory стаб android.content.SharedPreferences + Context для тестування ProgressManager
    android_dir = stub_src_dir / "android" / "content"
    android_dir.mkdir(parents=True, exist_ok=True)

    (android_dir / "SharedPreferences.java").write_text(
        """package android.content;
import java.util.Map;
import java.util.Set;

public interface SharedPreferences {
    int getInt(String key, int defValue);
    boolean getBoolean(String key, boolean defValue);
    String getString(String key, String defValue);
    Set<String> getStringSet(String key, Set<String> defValues);
    Map<String, ?> getAll();
    Editor edit();

    interface Editor {
        Editor putInt(String key, int value);
        Editor putBoolean(String key, boolean value);
        Editor putString(String key, String value);
        Editor putStringSet(String key, Set<String> values);
        Editor remove(String key);
        Editor clear();
        void apply();
        boolean commit();
    }
}
""",
        encoding="utf-8",
    )

    (android_dir / "Context.java").write_text(
        """package android.content;
import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Context {
    public static final int MODE_PRIVATE = 0;
    private final Map<String, InMemoryPrefs> stores = new HashMap<>();

    public Context getApplicationContext() {
        return this;
    }

    public File getFilesDir() {
        return new File(System.getProperty("java.io.tmpdir"));
    }

    public ContentResolver getContentResolver() {
        return new ContentResolver();
    }

    public SharedPreferences getSharedPreferences(String name, int mode) {
        return stores.computeIfAbsent(name, k -> new InMemoryPrefs());
    }

    private static final class InMemoryPrefs implements SharedPreferences {
        private final Map<String, Object> data = new HashMap<>();

        @Override public int getInt(String key, int defValue) {
            Object v = data.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }
        @Override public boolean getBoolean(String key, boolean defValue) {
            Object v = data.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }
        @Override public String getString(String key, String defValue) {
            Object v = data.get(key);
            return v instanceof String ? (String) v : defValue;
        }
        @Override @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = data.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
        }
        @Override public Map<String, ?> getAll() { return new HashMap<>(data); }
        @Override public Editor edit() { return new EditorImpl(data); }
    }

    private static final class EditorImpl implements SharedPreferences.Editor {
        private final Map<String, Object> target;
        private final Map<String, Object> staged = new HashMap<>();
        private boolean clearFlag = false;

        EditorImpl(Map<String, Object> target) { this.target = target; }
        @Override public SharedPreferences.Editor putInt(String k, int v) { staged.put(k, v); return this; }
        @Override public SharedPreferences.Editor putBoolean(String k, boolean v) { staged.put(k, v); return this; }
        @Override public SharedPreferences.Editor putString(String k, String v) { staged.put(k, v); return this; }
        @Override public SharedPreferences.Editor putStringSet(String k, Set<String> v) {
            staged.put(k, v == null ? null : new HashSet<>(v));
            return this;
        }
        @Override public SharedPreferences.Editor remove(String k) { staged.put(k, null); return this; }
        @Override public SharedPreferences.Editor clear() { clearFlag = true; return this; }
        @Override public void apply() { commit(); }
        @Override public boolean commit() {
            if (clearFlag) target.clear();
            for (Map.Entry<String, Object> e : staged.entrySet()) {
                if (e.getValue() == null) target.remove(e.getKey());
                else target.put(e.getKey(), e.getValue());
            }
            return true;
        }
    }
}
""",
        encoding="utf-8",
    )

    (android_dir / "ContentResolver.java").write_text(
        """package android.content;
import android.net.Uri;
import java.io.IOException;
import java.io.InputStream;

public class ContentResolver {
    public InputStream openInputStream(Uri uri) throws IOException {
        return null;
    }
}
""",
        encoding="utf-8",
    )

    # 3. Легкі compile-стаби для FamilyPhotoStore (Uri, Build, ExifInterface, Size, android.graphics.*)
    stubs = {
        "android/net/Uri.java": "package android.net;\npublic abstract class Uri {}\n",
        "android/util/Size.java": (
            "package android.util;\npublic final class Size {\n"
            "  private final int w, h;\n"
            "  public Size(int w, int h) { this.w = w; this.h = h; }\n"
            "  public int getWidth() { return w; }\n"
            "  public int getHeight() { return h; }\n}\n"
        ),
        "android/os/Build.java": (
            "package android.os;\npublic final class Build {\n"
            "  public static final class VERSION { public static int SDK_INT = 36; }\n"
            "  public static final class VERSION_CODES { public static final int P = 28; }\n}\n"
        ),
        "android/media/ExifInterface.java": (
            "package android.media;\nimport java.io.IOException;\nimport java.io.InputStream;\n"
            "public class ExifInterface {\n"
            "  public static final String TAG_ORIENTATION = \"Orientation\";\n"
            "  public static final int ORIENTATION_UNDEFINED = 0, ORIENTATION_NORMAL = 1;\n"
            "  public static final int ORIENTATION_FLIP_HORIZONTAL = 2, ORIENTATION_ROTATE_180 = 3;\n"
            "  public static final int ORIENTATION_FLIP_VERTICAL = 4, ORIENTATION_TRANSPOSE = 5;\n"
            "  public static final int ORIENTATION_ROTATE_90 = 6, ORIENTATION_TRANSVERSE = 7, ORIENTATION_ROTATE_270 = 8;\n"
            "  public ExifInterface(InputStream is) throws IOException {}\n"
            "  public int getAttributeInt(String tag, int def) { return def; }\n}\n"
        ),
        "android/graphics/Bitmap.java": (
            "package android.graphics;\nimport java.io.OutputStream;\npublic final class Bitmap {\n"
            "  public enum Config { ARGB_8888 }\n"
            "  public enum CompressFormat { PNG, JPEG, WEBP }\n"
            "  private final int w, h; private boolean recycled;\n"
            "  private Bitmap(int w, int h) { this.w = w; this.h = h; }\n"
            "  public static Bitmap createBitmap(int w, int h, Config c) { return new Bitmap(w, h); }\n"
            "  public static Bitmap createBitmap(Bitmap s, int x, int y, int w, int h, Matrix m, boolean f) { return new Bitmap(w, h); }\n"
            "  public int getWidth() { return w; } public int getHeight() { return h; }\n"
            "  public boolean isRecycled() { return recycled; } public void recycle() { recycled = true; }\n"
            "  public boolean compress(CompressFormat fmt, int q, OutputStream out) { return true; }\n}\n"
        ),
        "android/graphics/BitmapFactory.java": (
            "package android.graphics;\nimport java.io.InputStream;\npublic class BitmapFactory {\n"
            "  public static class Options { public boolean inJustDecodeBounds; public int outWidth, outHeight, inSampleSize; public Bitmap.Config inPreferredConfig; }\n"
            "  public static Bitmap decodeFile(String p) { return null; }\n"
            "  public static Bitmap decodeStream(InputStream is, Object pad, Options o) { return null; }\n}\n"
        ),
        "android/graphics/Canvas.java": (
            "package android.graphics;\npublic class Canvas {\n"
            "  public Canvas(Bitmap b) {}\n"
            "  public int save() { return 0; } public void restore() {}\n"
            "  public boolean clipPath(Path p) { return true; }\n"
            "  public void drawRect(float l, float t, float r, float b, Paint p) {}\n"
            "  public void drawBitmap(Bitmap bm, Object s, RectF d, Paint p) {}\n"
            "  public void drawCircle(float cx, float cy, float r, Paint p) {}\n}\n"
        ),
        "android/graphics/Color.java": (
            "package android.graphics;\npublic class Color {\n"
            "  public static final int WHITE = 0xFFFFFFFF;\n"
            "  public static int parseColor(String s) { return 0; }\n}\n"
        ),
        "android/graphics/Matrix.java": (
            "package android.graphics;\npublic class Matrix {\n"
            "  public void setScale(float sx, float sy) {} public void postScale(float sx, float sy) {}\n"
            "  public void setRotate(float deg) {}\n}\n"
        ),
        "android/graphics/Paint.java": (
            "package android.graphics;\npublic class Paint {\n"
            "  public static final int ANTI_ALIAS_FLAG = 1, FILTER_BITMAP_FLAG = 2;\n"
            "  public enum Style { FILL, STROKE }\n"
            "  public Paint(int flags) {} public void setColor(int c) {}\n"
            "  public void setStyle(Style s) {} public void setStrokeWidth(float w) {}\n"
            "  public Shader setShader(Shader s) { return s; }\n}\n"
        ),
        "android/graphics/Path.java": (
            "package android.graphics;\npublic class Path {\n"
            "  public enum Direction { CW, CCW }\n"
            "  public void addCircle(float x, float y, float r, Direction d) {}\n}\n"
        ),
        "android/graphics/RectF.java": (
            "package android.graphics;\npublic class RectF {\n"
            "  public RectF(float l, float t, float r, float b) {}\n}\n"
        ),
        "android/graphics/Shader.java": (
            "package android.graphics;\npublic class Shader { public enum TileMode { CLAMP } }\n"
        ),
        "android/graphics/LinearGradient.java": (
            "package android.graphics;\npublic class LinearGradient extends Shader {\n"
            "  public LinearGradient(float x0, float y0, float x1, float y1, int[] c, float[] p, TileMode t) {}\n}\n"
        ),
        "android/graphics/ImageDecoder.java": (
            "package android.graphics;\nimport android.content.ContentResolver;\nimport android.net.Uri;\n"
            "import android.util.Size;\nimport java.io.IOException;\n"
            "public final class ImageDecoder {\n"
            "  public static final int ALLOCATOR_SOFTWARE = 1;\n"
            "  public static final class Source {}\n"
            "  public static final class ImageInfo { public Size getSize() { return new Size(256, 256); } }\n"
            "  public interface OnHeaderDecodedListener { void onHeaderDecoded(ImageDecoder d, ImageInfo i, Source s); }\n"
            "  public static Source createSource(ContentResolver cr, Uri u) { return new Source(); }\n"
            "  public static Bitmap decodeBitmap(Source s, OnHeaderDecodedListener l) throws IOException { return Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888); }\n"
            "  public void setAllocator(int a) {} public void setTargetSampleSize(int s) {}\n}\n"
        ),
    }
    for rel_path, content in stubs.items():
        p = stub_src_dir / rel_path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(content, encoding="utf-8")


def main() -> int:
    javac_bin, java_bin = resolve_jdk_bins()

    tmp_root = Path(tempfile.mkdtemp(prefix="pawreading_jvm_"))
    try:
        stub_src = tmp_root / "stubs"
        classes_out = tmp_root / "classes"
        classes_out.mkdir(parents=True, exist_ok=True)
        write_generated_stubs(stub_src)

        java_sources: List[str] = []
        for p in sorted(stub_src.rglob("*.java")):
            java_sources.append(str(p))

        # Доменні класи даних та портів Android (без важких UI View/Activity)
        for subpkg in ("data", "ports", "domain"):
            pkg_dir = MAIN_JAVA / "com" / "reading" / "pawreading" / subpkg
            if pkg_dir.exists():
                for p in sorted(pkg_dir.rglob("*.java")):
                    java_sources.append(str(p))

        assert TEST_JAVA.exists(), f"Відсутня папка тестів {TEST_JAVA}"
        for p in sorted(TEST_JAVA.rglob("*.java")):
            java_sources.append(str(p))

        compile_cmd = [
            str(javac_bin),
            "--release",
            "17",
            "-encoding",
            "UTF-8",
            "-d",
            str(classes_out),
            *java_sources,
        ]
        c_res = subprocess.run(compile_cmd, capture_output=True, text=True)
        if c_res.returncode != 0:
            print("❌ Помилка компіляції Android Java 17:", file=sys.stderr)
            print(c_res.stderr, file=sys.stderr)
            return 1

        run_cmd = [
            str(java_bin),
            "-ea",
            "-cp",
            str(classes_out),
            "com.reading.pawreading.PawReadingJvmTestSuite",
        ]
        r_res = subprocess.run(run_cmd, capture_output=True, text=True)
        if r_res.returncode != 0:
            print("❌ Провал Android JVM Unit-тестів:", file=sys.stderr)
            print(r_res.stdout, file=sys.stderr)
            print(r_res.stderr, file=sys.stderr)
            return 1

        for line in r_res.stdout.strip().splitlines():
            print("   " + line)
        return 0
    finally:
        shutil.rmtree(tmp_root, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
