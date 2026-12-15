# «Лапо-Місія» (PawReading) — Монорепозиторій Android + Web/iPadOS

Українська освітня офлайн-гра для навчання читання дітей 3–6 років від студії **OrbitAtomLab** із повністю авторським комерційно безпечним маскотом **Цуценям Тосею**.

- **Публічна Web / PWA:** https://read.orbitatomlab.com
- **Store ID (`applicationId` / Bundle ID):** `com.orbitatomlab.lapomisiya`
- **Платформи:** Android (чиста Java 17, `compileSdk/targetSdk 36`, `minSdk 26`) + Web / iPadOS / Capacitor iOS (TypeScript + Vite + Canvas 2D + Web Audio 120Hz)
- **Приватність (Kids Policy / COPPA / GDPR-K):** 100% офлайн, нуль реклами, нуль зовнішньої аналітики чи трекерів; зовнішні посилання та «Сімейні фото» ізольовані за посиленим Батьківським шлюзом.

---

## Структура репозиторію

```text
.
├── app/                     # Нативний Android-додаток (Java 17, Gradle, JUnit/Robolectric + JaCoCo)
├── ipad-app/                # Web / iPadOS PWA та Capacitor iOS (TypeScript, Vite, Canvas 2D, Web Audio)
├── shared-assets/           # Єдине джерело істини (SSOT): curriculum.json, WAV-аудіо, SVG, web-audio, іконки
├── tools/                   # Конвеєр збірки, sync_curriculum, export_assets_for_ios, 7-рівнева QA-перевірка
├── scripts/                 # Допоміжні скрипти генерації асетів, TTS-озвучення та трейлера
├── media/                   # Промо-матеріали й чернетки трейлера
├── docs/                    # Уся структурована документація проєкту
├── AGENTS.md                # Обов'язкові робочі правила монорепозиторію для AI-агентів
└── .agent/rules/            # Автоматичні правила архітектури, гігієни, Kids Policy та QA
```

---

## Швидкий старт

### 1. Повна QA-перевірка (7 рівнів: TS, ресурси, PWA, WebKit E2E, Android JVM, архітектура)

```bash
python3 tools/qa_verify_all.py --require-tsc
```

### 2. Web / iPadOS (Vite + офлайн PWA)

```bash
cd ipad-app
npm ci
npm run dev          # Локальний dev-сервер (порт 8080)
npm run build        # Продакшн-збірка (tsc --noEmit + vite build + SW)
```

Локальний LAN HTTPS-сервер для тестування на iPad вдома:

```bash
python3 tools/serve_ipad_pwa.py --https
```

### 3. Android (Gradle)

```bash
./gradlew testDebugUnitTest      # JUnit + Robolectric + перевірка порогів JaCoCo
./gradlew assembleDebug          # Debug APK
./gradlew bundleRelease          # Release AAB (потребує keystore.properties або env)
```

### 4. Синхронізація навчальної програми та спільних асетів

```bash
python3 tools/sync_curriculum.py                        # Генерує LevelRepository.java + LevelRepository.ts із curriculum.json
python3 tools/export_assets_for_ios.py --sync-svg-to-android  # Синхронізує shared-assets/svg -> Android VectorDrawable XML
python3 tools/export_assets_for_ios.py                  # Готує асети для ipad-app/public/
```

---

## Мапа документації (`docs/`)

### Архітектура та ресурси
- [docs/architecture/overview.md](docs/architecture/overview.md) — 4-рівнева архітектура, модулі Android ↔ Web/iPadOS, маскот, технологічний стек
- [docs/architecture/assets-and-audio.md](docs/architecture/assets-and-audio.md) — SSOT у `shared-assets/`, `curriculum.json`, озвучення WAV/M4A та векторні SVG

### Посібники з розробки та тестування
- [docs/guides/ipad-and-web-dev.md](docs/guides/ipad-and-web-dev.md) — встановлення PWA, локальний LAN HTTPS-режим, Guided Access, Capacitor iOS
- [docs/guides/android-e2e-testing.md](docs/guides/android-e2e-testing.md) — E2E-тестування Android на пристрої або емуляторі (`adb` / `android` CLI + `logcat`)

### Продукт і синхронізація платформ
- [docs/product/platform-parity.md](docs/product/platform-parity.md) — матриця паритету Android ↔ Web/iPadOS та 4-кроковий конвеєр змін
- [docs/product/content-backlog.md](docs/product/content-backlog.md) — продуктовий беклог розвитку контенту та ігрових режимів

### Реліз, публікація та QA
- [docs/release/brand-and-domains.md](docs/release/brand-and-domains.md) — стратегія бренду OrbitAtomLab, домени, офіційні реквізити й Kids Policy
- [docs/release/launch-roadmap.md](docs/release/launch-roadmap.md) — покроковий план запуску по фазах (Cloudflare PWA → Google Play → Apple App Store)
- [docs/release/store-publishing.md](docs/release/store-publishing.md) — практичний довідник публікації в Google Play Families та Apple App Store Kids
- [docs/qa/testing-and-coverage.md](docs/qa/testing-and-coverage.md) — трекер P0/P1-ризиків, QA-сесій та порогів покриття JaCoCo / Vitest

### Правила та архів
- [AGENTS.md](AGENTS.md), [.agent/rules/architecture-and-policy.md](.agent/rules/architecture-and-policy.md), [.agent/rules/qa-verification.md](.agent/rules/qa-verification.md) — обов'язкові інженерні правила репозиторію
- `docs/archive/` — історичні плани `v1–v3` (лише для довідки, не є чинною специфікацією)
