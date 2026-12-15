# Трекер тестування, QA-ризиків та покриття коду

Єдиний чекліст якості та готовності до сторів (`v5.7` → `v5.13`), узгоджений із 4-рівневою архітектурою (`Рівень 4 → 3 → 2 → 1`) та `Session Size Budget` ([`.agent/rules/architecture-and-policy.md`](../../.agent/rules/architecture-and-policy.md)).

> **Головна команда перевірки перед кожним комітом:**
> ```bash
> python3 tools/qa_verify_all.py --fast --require-tsc   # локальний pre-commit (< 4 с)
> python3 tools/qa_verify_all.py --full --require-tsc   # повні Gates 1–7 + dist/ + Prod Hygiene (CI / реліз)
> ```
> У **Gate 1** автоматично запускається Vitest + V8 coverage (`7` тестових модулів, включно з `PersistenceContract`, DOM-вью Рівня 3 та `public/sw.js`, із порогами у `ipad-app/vitest.config.ts`).  
> Для Android-змін додатково обов'язково: `./gradlew jacocoTestCoverageVerification` (запускає всі JUnit/Robolectric тестові файли, звіт JaCoCo `0.8.14` і перевіряє пороги покриття в `app/build.gradle`).

---

## 1. Критичні ризики перед сторами (P0 / P1)

- [x] **P0 #1 — Post-win deadlocks («Кульки», «Склади слово», «Потяг», Android + Web):** усунуто в `v5.8` (`719d536`) через `SequenceCancelTracker`, `RoundTransitionGate` та миттєву фіналізацію перемоги.
- [x] **P0 #2 — Intro soft-locks при `onPause()` / `AUDIOFOCUS_LOSS_TRANSIENT` / `visibilitychange`:** усунуто в `v5.8` (`719d536`) через `onCancel` у `SoundManager` (Android + Web).
- [x] **P0 #3 — `WindowLeaked` на повороті екрана (`AdultMathGateDialog`, діалог скидання `ParentDashboardActivity`):** усунуто в `v5.8` (`719d536`) через `DefaultLifecycleObserver` і безпечний `dismiss()` в `onDestroy()`.
- [x] **P0 #4 — Захист `FamilyPhotoStore.java` від OOM / втрати фото при збої I/O:** виконано в `v5.10` (Сесія 3A-1) — `catch (Throwable)` у `savePhotoFromUri()`, atomic swap через `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)` із фолбеком, гарантований `medallion.recycle()`, `getCachedBitmap()` і фонове декодування портретів на `photoExecutor` у `ParentDashboardActivity` із контролем покоління та захистом від `RejectedExecutionException`.
- [x] **P0 #5 — Офлайн-краш `sw.js` на Cloudflare Pages (`redirected: true` від `308` на `*.html` + `/privacy`):** усунуто в `v5.13` (`versionCode 40`, Сесія 2C) — додано `sanitizeResponse()` (чистий `Response` без `redirected: true` та невалідних заголовків), санітизований `precacheUrl()` замість сирого `cache.add`/`cache.addAll`, мапінг аліасів `/` ↔ `/index.html`, `/privacy` ↔ `/privacy.html`, `/support` ↔ `/support.html` і runtime-тести `ServiceWorker.test.ts` (`93.9%` line / `83.9%` branch у V8 coverage).
- [x] **P0 #6 — Фальшиво-зелений `./gradlew testDebugUnitTest` (`0 tests`):** усунуто в Сесії 1A (`4d8535e`) + розширено в Сесіях 2A / 2B-1 / 2B-2 (`4a3ac18`, `3ec640c`, `6d9b1db`) — 18 JUnit/Robolectric тестових файлів із жорсткими порогами JaCoCo `0.8.14`.
- [ ] **P0 #7 — Capacitor iOS Kids Review (`target="_blank"` на відносні `*.html` + подвійний splash):** реалізувати в межах Фази 3 ([launch-roadmap.md](../release/launch-roadmap.md) `3.3`) разом із `npx cap add ios`.
- [x] **P1 #8 — Нескінченний `postInvalidateOnAnimation()` у 5 Android Custom Views (блокер Espresso):** виконано в `v5.10` (Сесія 3A-1) — додано `ValueAnimator.areAnimatorsEnabled()` у `onDraw()` для `AdventureValleyMapView`, `PuppyMascotView`, `BalloonSkySceneView`, `FoilBalloonView` і `TrainLandscapeView` із Robolectric-регресією.
- [x] **P1 #9 — Поворот екрана та подвійний клік на Android:** `isLaunching` у `MainActivity` виконано в `v5.9` (`0ef132e`); `onSaveInstanceState` у 5 ігрових Activity + `ParentDashboardActivity` виконано в `v5.11` (`775e0b6`, Сесія `3A-2`) з Robolectric-регресіями.
- [x] **P1 #10 — Сліпа зона CSS/layout Web, мок `audio-manifest.json`, `DomainGuard` (`0%`) та Accessibility `btnHome`:** `btnHome` `contentDescription` виконано в `v5.9` (`0ef132e`); реальний плоский `audio-manifest.json` і `DomainGuard` (`96%` line) закрито в Сесії `1B`; GitHub Actions CI, Kids Policy TS та DOM-вью Рівня 3 закрито в Сесії `1C`; реальний браузерний Playwright E2E (`chromium` + `webkit`, 7 viewport-ів, Canvas-кроп, Батьківський шлюз, справжній офлайн `sw.js`, геймплей-дим) закрито в Сесії `3C`.

---

## 2. Чекліст QA-сесій (`Етапи 1–3`, формат `🟢 Green Zone`)

- [x] **Hotfix P0 #1–#3 (`719d536`, `v5.8`):** Android + Web lifecycle deadlocks, intro soft-lock та `WindowLeaked`.
- [x] **Сесія 1A (`4d8535e`):** Android JUnit 4 + JaCoCo `0.8.14` + декомпозиція чистих JVM-тестів (`LevelRepository`, `ProgressManager`, `FamilyPhotoStoreJvm`, `PureUtilsAndPorts`, `AdultMathGateMath`) зі збереженням `< 1 с` `tools/run_android_jvm_tests.py`.
- [x] **Сесія 2A (`4a3ac18`):** Android Robolectric `4.18.1` для `FamilyPhotoStore`, `ProgressManager` (`SharedPreferencesStore`), `SoundManager` (`AudioFocus`/Mute/Sequencer) та `AdultMathGateDialog`.
- [x] **Сесія 2B-1 (`3ec640c`):** Android Robolectric `4.18.1` для всіх 7 Activity (життєвий цикл, повороти, P0-регресії).
- [x] **Сесія 2B-2 (`6d9b1db`):** Android Robolectric `4.18.1` (нативна графіка) для всіх 10 Custom Views.
- [x] **Сесія 1B (Web Vitest `3.2.7` + `@vitest/coverage-v8` + `happy-dom`):** 4 компактні модулі (`DomainGuard`, `DataLayer`, `AudioAndEngine`, `ParentDashboardAndRouter`, 52 тести за `~0.5 с`), реальний плоский `audio-manifest.json`, V8 coverage `97.4%` line / `88.9%` branch із активними порогами в `ipad-app/vitest.config.ts`.
- [x] **Сесія 2C (Web Service Worker P0 #5, `v5.13`):** фікс `ipad-app/public/sw.js` (`sanitizeResponse` для Cloudflare `308`, `precacheUrl` без `cache.add`/`cache.addAll`, офлайн-мапінг `/` ↔ `/index.html`, `/privacy` ↔ `/privacy.html`, `/support` ↔ `/support.html`) + 7 runtime-тестів у `ServiceWorker.test.ts` із порогом V8 coverage у `vitest.config.ts` (`93.9%` line / `83.9%` branch / `100%` func) та регресійним гейтом у `tools/qa_verify_all.py`.
- [x] **Сесія 1C (Швидкість QA `< 4 с` + Linux CI + Kids Policy TS + Контракт сховища + DOM-вью Рівня 3):** `tools/qa_verify_all.py` розділено на `--fast` (`< 4 с` для `pre-commit`) і `--full` (Linux CI без хардкоду `NODE_BIN`/`JSC_BIN`), додано Kids Policy TS скан, Storage & Dictionary Contract (`localStorage`/`SharedPreferences`, заборона `Clear-Site-Data`/`localStorage.clear()`, захист 60 випущених слів), golden-snapshot `PersistenceContract.test.ts`, фільтр свіжості `--max-age-hours` у `triage_ipad_bugs.py`, `.github/workflows/ci.yml` (Node 22 + Temurin JDK 21) і тести DOM-вью `DomViews.test.ts` (`FamilyPhotosSection` `96.6%`, `WelcomeSplashOverlay` `100%`).
- [x] **Сесія 3A (Android Hardening):** P0 #4 і P1 #8 виконано в `v5.10` (`9ce2db7`, Сесія `3A-1`); P1 #9 (`onSaveInstanceState` у 5 ігрових Activity) виконано в `v5.11` (`775e0b6`, Сесія `3A-2`) з Robolectric-регресіями.
- [ ] **Сесія 3B (Android Instrumented Espresso + R8 Smoke):** `app/src/androidTest/` для 7 Activity у portrait + landscape + tablet (`sw600dp`), перевірка `WindowInsets`/`displayCutout`, Gradle Managed Devices (`pixel6Api35`, `pixelTabletApi36`) + димовий прогін мініфікованого `app-release.aab`.
- [x] **Сесія 3C (Real Browser Playwright E2E):** ізольований `e2e-playwright/` (`server.mjs` із Cloudflare `308` clean-URL редиректами проти прод Vite `ipad-app/dist/`, `chromium` + `webkit`, 4 спеки — 7 реальних viewport-ів CSS + runtime Kids Policy, Батьківський шлюз + реальний Canvas-кроп «Сімейних фото» + 2-кроковий Reset, справжній офлайн `sw.js` із `/privacy` і `/support`, геймплей-дим у «Повітряних кульках» — 19 passed / 1 skipped за `~16 с` + джоб `Web Playwright E2E` у `.github/workflows/ci.yml`).

---

## 3. Пороги покриття (KPI) за 4-рівневою архітектурою

| Рівень архітектури | Android Java 17 (JaCoCo `0.8.14` — фактичний гейт у `app/build.gradle`) | Web / iPadOS TS (Vitest V8 — ціль Етапів 1B–2C) |
|---|---|---|
| **Рівень 1 — Data & Content** (`data/`) | ✅ **Активний гейт:** `LevelRepository` ≥90%/85%, `ProgressManager` ≥95%/95%, `FamilyPhotoStore` ≥80%/70%, моделі ≥95%/90% | ✅ **Активний гейт (Сесія 1B):** `src/data/**` ≥ 92% line / ≥ 82% branch *(факт: 99.0% / 92.3%)* |
| **Рівень 2 — Ports, Engine, Audio & Utils** (`ports/`, `engine/`, `audio/`, `ui/util/`) | ✅ **Активний гейт:** `ports` ≥90%/95%, `SoundManager` ≥85%/75%, `AdaptiveLayoutHelper` ≥95%/95% | ✅ **Активний гейт (Сесія 1B):** `engine/`, `audio/`, `ports/` ≥ 90% line / ≥ 80% branch *(факт: 97–100% / 85–100%)* |
| **Рівень 3 — Views** (`ui/view/`, `views/`) | ✅ **Активний гейт:** пакет `ui.view` ≥90%/78% (усі 10 View ≥85–90% line) | ✅ **Активний гейт DOM-вью (Сесія 1C) + Real Browser Playwright (Сесія 3C):** `FamilyPhotosSection` ≥ 80% *(факт: 96.6% / 91.7%)*, `WelcomeSplashOverlay` ≥ 80% *(факт: 100% / 94.7%)*; Canvas + 7 viewport-ів — Playwright E2E (`chromium` + `webkit`) |
| **Рівень 4 — Screens / Activities & `sw.js`** (`ui/`, `screens/`, `sw.js`) | ✅ **Активний гейт:** `AdultMathGateDialog` ≥85%/75%, `BaseChildActivity` ≥80%, 7 Activity ≥70–90% line | ✅ **Активний гейт (Сесії 1B–2C):** `ParentDashboardModal` ≥ 85% *(92.7%)*, `ScreenRouter` ≥ 90% *(94.4%)*, `public/sw.js` ≥ 85%/80% *(факт: 93.9% / 83.9%)* |
