# План запуску та публікації «Лапо-Місія» (PawReading)

**Версія плану:** 1.4 (оновлено до збірки `v5.13` / `versionCode 40`)  
**Дата:** 2026-12-14  
**Цільові платформи:**
1. **Фаза 1:** Публічний Web / PWA на **Cloudflare Pages** (`https://read.orbitatomlab.com`) — ✅ Запущено
2. **Фаза 2:** **Google Play Store** (категорія Families / Kids, Android Java) — ⏳ Технічна частина готова, залишилися вітрина й Closed Testing
3. **Фаза 3:** **Apple App Store** (категорія Kids / iPadOS через Capacitor) — ⏳ У черзі

> **Супутні документи:**
> - Реквізити бренду, домени та Kids Policy: [brand-and-domains.md](brand-and-domains.md)
> - Довідник публікації в Google Play та App Store: [store-publishing.md](store-publishing.md)
> - Трекер P0/P1 QA-ризиків, сесій та KPI покриття: [../qa/testing-and-coverage.md](../qa/testing-and-coverage.md)

---

## 1. Загальна дорожня карта (порядок запуску)

```mermaid
flowchart LR
    F0["Фаза 0: Спільний контент\n(img_dad SVG, ліцензія TTS,\nID та реквізити)"] --> F1["Фаза 1: Web / PWA\nread.orbitatomlab.com (Cloudflare)\n~2.5-3.5 дні"]
    F1 --> F2["Фаза 2: Google Play Store\nAPI 36, AAB, планшети, Families\n~4-6 днів + 14д Closed Test"]
    F2 --> F3["Фаза 3: Apple App Store\nCapacitor iOS, Kids Review\n~4-6 днів + TestFlight"]
    F3 --> F4["Фаза 4: Post-Launch\nTeacher Approved + блог студії"]
```

**Чому саме такий порядок найшвидший:**
1. **Фаза 1 (Cloudflare PWA)** піднімає живі HTTPS-сторінки `/privacy` та `/support`, без яких неможливо заповнити анкети Google Play і App Store.
2. **Фаза 2 (Google Play)** запускає 14-денний таймер Closed Testing (для Personal-акаунта), поки паралельно збирається й тестується **Фаза 3 (App Store)**.

---

## 2. Фаза 0 — Спільні рішення та підготовка контенту (`~1 день`)

- [x] **0.1 Замінити особисте фото `img_dad` на векторний арт + локальні «Сімейні фото» (Варіант A, P0):** *(виконано в `v4.10` для спільних асетів та Web/iPadOS; нативний Android Photo Picker — у пункті `2.4`)*
  - Створено векторний `shared-assets/svg/img_dad.svg` і синхронізовано `img_dad.xml` на Android (видалено `img_dad.png`).
  - Реалізовано опцію **«📸 Сімейні фото на цьому пристрої»** для `ТАТО`, `МАМА`, `БАБА`, `ДІДО` виключно за Батьківським шлюзом (локальне збереження, автокроп, скидання в 1 клік).
- [ ] **0.2 Перевірити комерційні права на озвучення TTS (P1):** *(аудит усіх WAV виконано в `v5.1`: 4 процедурні SFX — власний код; `voice_mnihwxtnvekq` (49 кліпів) підтверджено як синтетичний Gemini Voice Design; 8 залишкових `edge-tts` лупів `snd_*_loop.wav` замінено на 24000Hz `Achird` через `scripts/rebuild_achird_loops.py`; залишилося підтвердити/перегенерувати 167 Gemini-кліпів під Paid Tier білінг для комерційного поширення в EEA/UK/CH)*
  - [x] Провести пофайловий аудит WAV, підтвердити статус `voice_mnihwxtnvekq` та прибрати залишки `edge-tts` (`snd_*_loop.wav`).
  - [ ] Підтвердити білінг Google Gemini API (Paid Tier) для комерційного розповсюдження в ЄС/EEA/UK/CH (або перегенерувати 167 кліпів під Paid Tier-ключем).
- [x] **0.3 Зафіксувати пошту та ідентифікатор (P0):** *(доставку на `apps@orbitatomlab.com` підтверджено; `com.orbitatomlab.lapomisiya` встановлено в `ipad-app/capacitor.config.ts` у `v4.11` та в `app/build.gradle` у `v5.2`)*

---

## 3. Фаза 1 — Публічний Web / PWA на `read.orbitatomlab.com` (Cloudflare) (`~2.5–3.5 дні`) — ✅ Запущено

### 3.1 Видалення dev-витоків і гігієна коду (P0)
- [x] **1.1 Вимкнути `QaBridge` у продакшн-збірках:** *(виконано в `v4.11`)* — compile-time прапорець у `ports/buildFlags.ts`, нуль `/__qa/*` у `dist/`.
- [x] **1.2 Прибрати dev Root CA сертифікат та згадки про локальний Mac:** *(виконано в `v4.10`–`v4.11`)* — `tosia-ipad-rootCA.cer` лише під `--lan-dev`, видалено `offlineSetupCard`.

### 3.2 Уніфікована продакшн-збірка (Linux CI) та надійний Service Worker (P0)
- [x] **1.3 Сумісність збірки з Linux-раннером Cloudflare Pages (`export_assets_for_ios.py` + `vite build`):** *(виконано в `v4.11`)* — готові вебкліпи у `shared-assets/web-audio/`, Vite-збірка `safari15`/`es2020`, генерація `dist/sw.js` + `precache-manifest.json`.
- [x] **1.4 Поведінка `ipad-app/public/sw.js` та `main.ts`:** *(базова сумісність виконана в `v4.11`; фікс **P0 #5** виконано в `v5.13` / Сесія 2C — `sanitizeResponse` для Cloudflare `308`/`redirected: true`, офлайн-аліаси `/` ↔ `/index.html`, `/privacy` ↔ `/privacy.html`, `/support` ↔ `/support.html`, 7 runtime-тестів `ServiceWorker.test.ts` із V8 coverage `93.9%` line / `83.9%` branch)*

### 3.3 Батьківський шлюз та юридичні сторінки (P0)
- [x] **1.5 Посилити Батьківський шлюз (`ParentDashboardModal.ts`):** *(виконано в `v4.10`)* — доросла арифметика з цифровою клавіатурою та новим прикладом при помилці.
- [x] **1.6 Створити сторінки `privacy.html` та `support.html` + секцію «Сімейні фото»:** *(виконано в `v4.10`)* — двомовні UK + EN сторінки, локальний Canvas-кроп, блок зовнішніх посилань за шлюзом.

### 3.4 Мультипристроєва адаптивність і UX-полірування (P1)
- [x] **1.7 Адаптивність поза `1112×834`:** *(виконано в `v5.0`)* — адаптивний `viewBox` у `ValleyHomeScreen`, `styles/responsive.css` із `clamp()` та `@media` для телефонів, планшетів, Split View і десктопів.
- [x] **1.8 Аудіо, вітальний екран і стабільність:** *(виконано в `v5.0`)* — Mute/Unmute, `visibilitychange`/`pagehide`, батчевий прелоад (`AudioPreloadQueue.ts`), чистий дитячий HUD, `WelcomeSplashOverlay`, error boundary у `ScreenRouter`.

### 3.5 Деплой на Cloudflare Pages (`read.orbitatomlab.com`) (P0)
- [x] **1.9 `ipad-app/public/_headers` та `ipad-app/public/robots.txt`:** *(виконано в `v4.11`)*
- [x] **1.10 Private GitHub + Cloudflare Pages (`Connect to Git`):** *(підключено `den1-ch/lapo-misiya` → `lapo-misiya.pages.dev` → `read.orbitatomlab.com` `Active`, `2026-12-12`)*
- [x] **1.11 Публічний запуск `read.orbitatomlab.com` (`v5.3`):** *(додано `DomainGuard.ts`, `CDN-Cache-Control: no-store` для `/sw.js`, Copyright/DMCA у `privacy.html` та `support.html`)*

---

## 4. Фаза 2 — Google Play Store (Families / Kids) (`~4–6 днів + 14 днів Closed Test`)

### 4.1 Критичні технічні вимоги Android (P0)
- [x] **2.1 Оновлення SDK, `applicationId` та Release Build (`app/build.gradle`):** *(виконано в `v5.2`)* — `compileSdk/targetSdk 36`, `minSdk 26`, `applicationId "com.orbitatomlab.lapomisiya"`, `signingConfigs.release` через `keystore.properties`/env, R8 `minifyEnabled true` + `shrinkResources true`.
- [x] **2.2 Адаптивна іконка Тосі та `minSdk 26`:** *(виконано в `v5.2`)* — кольорова адаптивна іконка + `<monochrome>`, синхронізовано через `shared-assets/svg/`.
- [x] **2.3 Підтримка планшетів, складних екранів і Edge-to-Edge:** *(виконано в `v5.6`)* — прибрано `screenOrientation="portrait"` з усіх 7 активностей, додано `EdgeToEdge.enable` + `WindowInsetsCompat` (`systemBars | displayCutout`), `AdaptiveLayoutHelper.java`, `layout-land/` і `layout-sw600dp/`.
- [x] **2.4 Приватність, Батьківський шлюз і чистота ресурсів:** *(виконано в `v5.6`–`v5.7`)* — `allowBackup="false"`, видалено `font_certs.xml`/`nunito_bold.xml`, створено `FamilyPhotoStore.java` (EXIF/GPS strip) та `AdultMathGateDialog.java`, додано Android Photo Picker (`PickVisualMedia`), Mute/Unmute + `AudioFocusRequest`, підказку App Pinning, версію `BuildConfig.VERSION_NAME` і 4 зовнішні посилання виключно за шлюзом.

### 4.2 Якість, паритет і розмір `.aab` (P1)
- [x] **2.5 UX-фікси Android:** *(виконано в `v5.7`–`v5.9`)* — `AudioFocusRequest` + Mute, м'який ч/б силует `ColorMatrix` у `StickerBookActivity`, захист від подвійного кліку `isLaunching` у `MainActivity`, `contentDescription="@string/btn_home_desc"` у всіх 8 ігрових лейаутах.
- [x] **2.6 Оптимізація розміру бандла (`app-release.aab` < 9 MiB, без порушення SSOT `.wav`):** *(виконано в `v5.11` / `vc 38`)* — прибрано `Lottie` і `confetti.json`, замінено на `bg_celebration_ring.xml` + нативний `AnimatorSet`; розмір `app-release.aab` зменшено до **`8.78 MiB` (`9 207 418` байт)**. Конвертацію `.wav` → `.ogg` свідомо пропущено для збереження SSOT `shared-assets/res/raw/*.wav`.

### 4.3 Вітрина Google Play та Closed Testing (12 тестерів / 14 днів)
- [x] **2.7 Підготовка креативів і текстів (UK + EN):** *(виконано в `v5.24` / `store/google-play/`)*
  - Іконка `store/google-play/assets/icon-512x512.png` (`512 × 512 px`, 32-bit RGBA PNG, `50.9 KB`), Feature Graphic `feature-graphic-{uk,en}-1024x500.png` (`1024 × 500 px`, 24-bit RGB без альфа-каналу).
  - 18 реальних Android-скріншотів у `store/google-play/screenshots/raw/{phone,tablet-7,tablet-10}/` (`Medium_Phone_API_37.0`, `Table_7_2gb`, `Tablet_10`) та 36 брендованих стор-скріншотів UK + EN у `store/google-play/screenshots/{uk,en}/{phone,tablet-7,tablet-10}/` (`1080×1920` для телефону, `1920×1080` для 7" і 10" планшетів, 24-bit RGB PNG без альфа-каналу; генератор `tools/generate_google_play_creatives.mjs`).
  - Метадані UK + EN із точним підрахунком символів у `store/google-play/listing_uk.md` та `store/google-play/listing_en.md` (App Name, Short Description, Full Description, Release Notes).
- [x] **2.8 Анкети Play Console:** *(виконано `2026-12-16` для `v5.24` / `vc 51`; детальний чекліст див. у [store-publishing.md](store-publishing.md))*
  - Privacy Policy URL: `https://read.orbitatomlab.com/privacy`, email: `apps@orbitatomlab.com`, website: `https://read.orbitatomlab.com`.
  - Data Safety: **«Дані користувачів не збираються й не передаються»** (`No`), App Access: без обмежень (`No`).
  - Target Audience & Families Policy: **5 and under** + **6–8**, нуль реклами (Teacher Approved відкладено на після Production).
  - IARC: **PEGI 3 / ESRB Everyone / USK 0**; Main Store Listing (UK + EN) та Store Settings (`Games → Educational`) збережено.
  - Створено локальний Upload Keystore (`~/keystores/lapomisiya-upload.jks`), зібрано й підписано `app-release.aab` (`8.8 MB`, `jar verified.`), активовано **Internal testing**.
- [ ] **2.9 План Closed Testing (якщо акаунт Personal):** *(⏳ реліз `v5.24` / `vc 51` відправлено на перевірку Google `2026-12-16`)*
  - [x] Перевести збірку на **Closed testing** та відправити зміни на перевірку (**Send changes for review**).
  - [ ] Дочекатися першої перевірки Families Policy (3–7 днів) і перевірити **Pre-launch report (Robo Test)** без крашів/ANR.
  - [ ] Залучити **16–18 тестерів** (запас поверх мінімуму **12**), протримати ≥12 активних тестерів **14 днів поспіль**, випустити мінімум 1 оновлення за відгуками, подати заявку на Production Access і запустити поетапний реліз (`20% → 50% → 100%`).

---

## 5. Фаза 3 — Apple App Store (iPadOS / Kids через Capacitor) (`~4–6 днів + TestFlight`)

### 5.1 Нативний проєкт iOS у Capacitor (P0)
- [ ] **3.1 Оновлення та ініціалізація iOS:**
  - Оновити `@capacitor/core`, `@capacitor/cli`, `@capacitor/ios` до актуальної версії, сумісної з поточним Xcode SDK.
  - Перевірити `appId: 'com.orbitatomlab.lapomisiya'` і `preferredContentMode` у `ipad-app/capacitor.config.ts`.
  - Виконати `npx cap add ios`, налаштувати Signing & Capabilities у Xcode.
- [ ] **3.2 Обов'язкові файли Apple App Store та Kids Category:**
  - Додати `PrivacyInfo.xcprivacy` із декларацією Required Reason API (зокрема `NSPrivacyAccessedAPICategoryUserDefaults`).
  - В `Info.plist` додати `ITSAppUsesNonExemptEncryption = false`, `UIRequiresFullScreen = YES` *(або повна перевірка Split View / Slide Over)* та `CFBundleLocalizations` (`uk`, `en`).
  - Налаштувати в `AppDelegate.swift`: `AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)`.
- [ ] **3.3 Нативна якість (Guideline 4.2 + P0 #7 Kids Review `WKWebView`):**
  - Підключити `@capacitor/haptics` і `@capacitor/splash-screen` + `LaunchScreen.storyboard` (без білого спалаху та без дублювання `WelcomeSplashOverlay`).
  - Додати `1024 × 1024 px` RGB AppIcon (без альфа-каналу) в `Assets.xcassets`.
  - У нативній збірці не показувати підказки браузерної PWA чи статуси Service Worker.
  - Відкривати `https://read.orbitatomlab.com/privacy`, `https://read.orbitatomlab.com/support` та `https://orbitatomlab.com` через `@capacitor/browser` (`SFSafariViewController`) замість відносних `<a href="privacy.html" target="_blank">` у `ParentDashboardModal.ts`.

### 5.2 TestFlight і подання в App Store Connect
- [ ] **3.4 Перевірка через TestFlight:** фізичний iPad в Авіарежимі, беззвучному режимі, при згортанні/поверненні та при проходженні Батьківського шлюзу.
- [ ] **3.5 Заповнення App Store Connect:** *(детальний чекліст див. у [store-publishing.md](store-publishing.md))*
  - Категорія: **Education / Games (Word)** + **Made for Kids (Ages 5 & Under)**, рейтинг `4+`.
  - App Privacy: **Data Not Collected**.
  - Скріншоти для **iPad Pro 13" / 12.9"** (`2732 × 2048` / `2048 × 2732`, UK + EN) + iPhone 6.9" (якщо білд універсальний).
  - Review Notes: вказати 100% офлайн-роботу, нуль реклами/акаунтів і посилений Батьківський шлюз для всіх зовнішніх посилань.

---

## 6. Фаза 4 — Після релізу (Post-Launch та розвиток OrbitAtomLab)

- [ ] **4.1 Повний паритет анімацій та доступності:**
  - [x] Підключити `WordTask.getRevivalAnim()` на Android (`JuicyTouchHelper.playWordRevivalAnimation` у `WordBuilderActivity` + `StickerBookActivity`, виконано в `v5.12`).
  - [x] Додати `onSaveInstanceState` у 5 ігрових Activity на Android *(виконано в `v5.11`, `775e0b6`)*.
  - [ ] Додати `prefers-reduced-motion`, повний `Escape` і focus-trap для модалок у Web/iPadOS.
- [ ] **4.2 Програма Google Play Teacher Approved:** подати «Лапо-Місію» на експертну оцінку педагогів після виходу в Production.
- [ ] **4.3 Гігієна скриптів:** прибрати захардкоджений локальний шлях до репозиторію у `scripts/generate_achird_v4_voice.py` *(реорганізацію та оновлення документації завершено)*.
- [ ] **4.4 Запустити спільний блог на `orbitatomlab.com/blog`:** анонс «Лапо-Місії» та дорожня карта лінійки ігор OrbitAtomLab.

---

## 7. Зведена оцінка трудовитрат

| Фаза | Орієнтовний час розробки | Зовнішнє очікування |
|---|---|---|
| **Фаза 0** (Контент, `img_dad`, TTS-аудит) | ~1 день | — |
| **Фаза 1** (PWA на `read.orbitatomlab.com` + Cloudflare) | ~2.5–3.5 дні *(✅ виконано)* | Миттєвий деплой |
| **Фаза 2** (Google Play Families / Android 16) | ~4–6 днів *(технічно готово)* | 14 днів Closed Test (Personal) + 3–7 днів модерація |
| **Фаза 3** (Apple App Store / Capacitor iPadOS) | ~4–6 днів | 1–5 днів TestFlight + App Review |
| **Фаза 4** (Post-Launch + блог) | ~2–3 дні | — |
