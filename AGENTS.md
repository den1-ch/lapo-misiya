# Agent Rules — «Лапо-Місія» (PawReading: Android + iPadOS Monorepo)

These workspace rules apply unconditionally to all agents working in this repository.

## 1. Single Source of Truth for Shared Assets (Zero Duplicate Android Resources)

`app/build.gradle` mounts **both** `app/src/main/res` and `../shared-assets/res` in `android.sourceSets.main.res.srcDirs`. Violating resource uniqueness breaks Android's AAPT2 merger (`Duplicate resources`).

1. **Audio (`raw`) — ONLY in `shared-assets/res/raw/`**:
   - Place all `.wav` audio files **exclusively** in `shared-assets/res/raw/`.
   - **NEVER** copy or generate `.wav` files into `app/src/main/res/raw/` (which is reserved strictly for Android-only non-audio resources such as `confetti.json`).
   - After adding or modifying `.wav` files in `shared-assets/res/raw/`, run `python3 tools/export_assets_for_ios.py` so iPad Web Audio `.m4a`/`.wav` clips and manifests are updated.
2. **Drawables (`drawable`) — One File Per Resource Stem**:
   - Never leave two files with the same stem in `app/src/main/res/drawable/` (for example, `img_dad.xml` and `img_dad.png` simultaneously — both compile to `R.drawable.img_dad` and break AAPT2).
   - When switching an illustration from `VectorDrawable` (`.xml`) to raster (`.png`/`.webp`) or vice versa, **delete the previous file** in `app/src/main/res/drawable/`.
3. **Cross-Platform Vector SVG Authoring (`shared-assets/svg/*.svg`)**:
   - Canonical vector illustrations (`ic_*.svg`, `img_*.svg`) live in `shared-assets/svg/` and sync to `app/src/main/res/drawable/*.xml` via `python3 tools/export_assets_for_ios.py --sync-svg-to-android`.
   - For SVGs converted to Android `VectorDrawable`, use `<path>` elements with explicit hex colors (`#RRGGBB`) and standard stroke/fill attributes — avoid `<circle>`, `<ellipse>`, `<filter>`, or `url(#...)` paint servers unless the asset is intentionally raster-backed on Android (`.png`).

## 2. Mandatory Pre-Completion Verification

Before concluding any task that touches assets, resources, layouts, or code, **always run**:

```bash
python3 tools/verify_android_resources.py
python3 tools/build_ipad_pwa.py
```

 Both commands must exit with code `0` (confirming `0` duplicate Android resources, `0` missing `R.drawable` / `R.raw` / `R.layout` references, valid XML syntax across `app/src/main/res/`, and a clean WebKit-compatible `ipad-app/dist/` bundle).

## 3. Mandatory Version Bump on Every User-Facing Update

Whenever shipping code, UI, audio, or artwork changes, increment the version number in **all** of the following locations so the user can visually confirm the new build on both Android and iPad (note: child HUD screens stay clean — version is displayed inside the Parent Dashboard):

- `app/build.gradle` (`versionCode` and `versionName`; rendered dynamically via `BuildConfig.VERSION_NAME` in `ParentDashboardActivity.java`)
- `ipad-app/index.html` (`<title>`)
- `ipad-app/package.json` (`"version"`)
- `ipad-app/src/main.ts` (`win.__APP_VERSION__` and startup log)
- `ipad-app/src/screens/ParentDashboardModal.ts` (`PARENT_DASHBOARD_VERSION`)

## 4. Cross-Platform Parity (Android Java ↔ iPadOS TypeScript)

- Keep vocabulary, game mechanics, and bug fixes synchronized across `app/src/main/java/com/reading/pawreading/` (pure Java 17) and `ipad-app/src/` (TypeScript) unless the user explicitly scopes a change to one platform.
- In particular, keep `LevelRepository.java` and `ipad-app/src/data/LevelRepository.ts` aligned whenever adding or updating words, syllables, or rounds.

## 5. Brand, Mascot & Android UI Safety

- **Mascot Identity:** Commercial IP-safe **Цуценя Тося** (`#FBBF24` golden-caramel coat, `#78350F` cocoa floppy ears, `#38BDF8` sky-blue bandana with `#FACC15` sunflower). Never introduce *Bluey* or *PAW Patrol* visual elements.
- **Android Fonts:** Always use offline-safe `sans-serif-rounded` (`Typeface.create("sans-serif-rounded", Typeface.BOLD)` in Java / `android:fontFamily="sans-serif-rounded"` in XML) — never reference `@font/nunito_bold`.

## 6. Mandatory Git Commit After Every Verified Update

- After completing any code, UI, audio, artwork, or test change and confirming `python3 tools/qa_verify_all.py --require-tsc` exits with code `0`, **always create a clean, descriptive `git commit`** containing all verified changes (never commit secrets/API keys or temporary scratch files).

## 7. Store Listings & Release Notes Sync (Separate Commit)

- Whenever a **new mini-game / major feature** is added or **words / rounds / syllables** are added or updated in `shared-assets/content/curriculum.json`:
  1. Update **`store/google-play/listing_uk.md`** and **`store/google-play/listing_en.md`**:
     - Keep word/round/game counts accurate in `Short Description` (≤ 80 chars) and `Full Description` (≤ 4 000 chars).
     - Update **`Release Notes`** (≤ 500 chars each, UK + EN) for the new `versionName` / `versionCode` summarizing what was added.
     - Recalculate and update the exact character-count comments (`<!-- ... | Фактично / Actual: ... -->`) next to every modified field.
  2. **Always save store listing / Release Notes updates in a separate, dedicated `git commit`** (e.g., `docs(store): update Google Play listings and release notes for vX.Y`) — do not mix store copy changes into the gameplay/content implementation commit.
