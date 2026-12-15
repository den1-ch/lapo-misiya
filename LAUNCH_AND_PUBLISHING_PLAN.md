# План запуску та публікації «Лапо-Місія» (PawReading)

**Версія плану:** 1.3 (оновлено до збірки `v5.11` / `versionCode 38`)  
**Дата:** 2026-12-14  
**Цільові платформи:**  
1. **Фаза 1:** Публічний Web / PWA на **Cloudflare** (`https://read.orbitatomlab.com`)  
2. **Фаза 2:** **Google Play Store** (категорія Families / Kids, Android Java)  
3. **Фаза 3:** **Apple App Store** (категорія Kids / iPadOS через Capacitor)  

---

## 1. Єдина стратегія бренду та домену `orbitatomlab.com`

> **Синхронізовано з чинною конфігурацією `play.orbitatomlab.com`** ([розмова 8c029e0e](conversation://8c029e0e-887a-474a-a6db-15cb8b3f4e01)):
> - **Реєстратор і DNS:** домен `orbitatomlab.com` куплено на **Porkbun**, NS делеговано на **Cloudflare Free (`$0`)**, `SSL/TLS: Full (strict)`, `Always Use HTTPS` увімкнено.
> - **Корінь домену зараз:** `orbitatomlab.com` і `www.orbitatomlab.com` мають тимчасовий `302` редирект → `https://play.orbitatomlab.com` (заглушки `A 192.0.2.1` Proxied 🟠), що легко замінити на лендінг + блог студії без втрати `localStorage`/PWA піддоменів.
> - **Стандарт деплою:** **Private GitHub (`den1-ch/...`, порожній репо без LICENSE → All Rights Reserved)** → автодеплой на **Cloudflare Pages (`$0/міс`, `NODE_VERSION = 22`)** + опційний **Cloudflare Zero Trust Access (`$0`, до 50 користувачів, One-Time PIN, сесія `1 month`)** на етапі приватного тестування.

«Лапо-Місія» входить до сімейної освітньої лінійки студії **OrbitAtomLab** із чіткою віковою прогресією:

| Вік | Проєкт | URL / Піддомен | Store ID (`applicationId` / Bundle ID) |
|---|---|---|---|
| **3–6 р.** | **Лапо-Місія** (читання, Буквар) | `https://read.orbitatomlab.com` | `com.orbitatomlab.lapomisiya` |
| **7–10 р.** | **Шаоліньський Бомбардир** (карате, геометрія, арифметика) | `https://dojo.orbitatomlab.com` *(резерв)* | `com.orbitatomlab.shaolinstriker` |
| **10–14+ р.** | **Orbit & Atom** (науково-інженерна гра) | `https://play.orbitatomlab.com` *(активний)* | `com.orbitatomlab.orbitatom` |
| **Студія + Блог** | Вітрина ігор та єдиний блог оновлень | `https://orbitatomlab.com` та `https://orbitatomlab.com/blog` | — |

### Офіційні реквізити «Лапо-Місії» для всіх сторінок і сторів
- **Офіційний веб-адрес гри (PWA):** `https://read.orbitatomlab.com`
- **Політика приватності (UK + EN):** `https://read.orbitatomlab.com/privacy` *(редирект із `/privacy.html`)*
- **Сторінка підтримки (UK + EN):** `https://read.orbitatomlab.com/support` *(редирект із `/support.html`)*
- **Контактна пошта підтримки та політики приватності:** `apps@orbitatomlab.com`
- **Постійний ідентифікатор (`applicationId` / Bundle ID):** `com.orbitatomlab.lapomisiya`
- **Публічна фіксація дати першого запуску бренду «Лапо-Місія»™ (Wayback Machine, `2026-12-13 UTC`):**
  - Головна PWA: https://web.archive.org/web/20261213041631/https://read.orbitatomlab.com/
  - Політика конфіденційності та Copyright/DMCA: https://web.archive.org/web/20261213041811/https://read.orbitatomlab.com/privacy

> **Правило безпеки для Kids Policy (Apple Guideline 1.3 + Google Play Families):**  
> Усі зовнішні посилання (`/privacy.html`, `/support.html`, `mailto:apps@orbitatomlab.com`, `orbitatomlab.com`, блог та інші ігри студії) розміщуються **виключно всередині «Батьківського куточка» за посиленим Батьківським шлюзом**. На дитячих ігрових екранах — нуль зовнішніх посилань, нуль реклами, нуль трекерів.

---

## 2. Загальна дорожня карта (порядок запуску)

```mermaid
flowchart LR
    F0["Фаза 0: Спільний контент\n(img_dad SVG, ліцензія TTS,\nID та реквізити)"] --> F1["Фаза 1: Web / PWA\nread.orbitatomlab.com (Cloudflare)\n~2.5-3.5 дні"]
    F1 --> F2["Фаза 2: Google Play Store\nAPI 36, AAB, планшети, Families\n~4-6 днів + 14д Closed Test"]
    F2 --> F3["Фаза 3: Apple App Store\nCapacitor iOS, Kids Review\n~4-6 днів + TestFlight"]
    F3 --> F4["Фаза 4: Post-Launch\nTeacher Approved + блог студії"]
```

**Чому саме такий порядок найшвидший:**
1. **Фаза 1 (Cloudflare PWA)** виходить за кілька днів без очікування модерації сторів і одразу піднімає живі HTTPS-сторінки `/privacy.html` та `/support.html`, без яких неможливо заповнити анкети Google Play і App Store.
2. **Фаза 2 (Google Play)** запускає 14-денний таймер Closed Testing (якщо акаунт Personal), поки паралельно збирається й тестується **Фаза 3 (App Store)**.

---

## 3. Фаза 0 — Спільні рішення та підготовка контенту (`~1 день`)

Обов'язкові кроки, спільні для всіх трьох платформ:

- [x] **0.1 Замінити особисте фото `img_dad` на векторний арт + локальні «Сімейні фото» (Варіант A, P0):** *(виконано в `v4.10` для спільних асетів та Web/iPadOS; нативний Android Photo Picker — у пункті `2.4`)*
  - Намалювати оригінальну векторну ілюстрацію `shared-assets/svg/img_dad.svg` (добрий тато в окулярах у єдиному стилі з `img_mom.svg` та `img_grandpa.svg`, ~3 КБ замість 274 КБ base64 + 205 КБ PNG).
  - Виконати `python3 tools/export_assets_for_ios.py --sync-svg-to-android`, щоб згенерувати `app/src/main/res/drawable/img_dad.xml` та автоматично видалити `app/src/main/res/drawable/img_dad.png`.
  - Прибрати `'img_dad'` із `RASTER_PNG_IMAGES` у `ipad-app/src/data/LevelRepository.ts` та `tools/sync_curriculum.py`.
  - Оновити регресійну перевірку `bug-20261124-183629` у `tools/qa_verify_all.py` (перевіряти валідний векторний `img_dad.svg`/`img_dad.xml` + збереження м'якого силуету `.silhouette-mystery` для круглих сімейних фото).
  - Реалізувати у Батьківському куточку (тільки за Батьківським шлюзом!) опцію **«📸 Сімейні фото на цьому пристрої»** для слів `ТАТО` (`img_dad`), `МАМА` (`img_mom`), `БАБА` (`img_grandma`), `ДІДО` (`img_grandpa`): автообрізка в круглий портрет із золотою рамкою (~40–60 КБ), збереження виключно локально (`localStorage` у PWA / внутрішня пам'ять + системний Photo Picker на Android), нуль передачі в мережу, скидання до векторної ілюстрації в 1 клік.
- [ ] **0.2 Перевірити комерційні права на озвучку TTS (P1):** *(аудит усіх 171 WAV виконано в `v5.1`: 4 процедурні SFX — власний код; `voice_mnihwxtnvekq` (49 кліпів) підтверджено як синтетичний Gemini Voice Design, не voice cloning; 8 залишкових 22050Hz `edge-tts` лупів `snd_*_loop.wav` повністю замінено на 24000Hz `Achird` через `scripts/rebuild_achird_loops.py`; залишилося лише підтвердити/перегенерувати 167 Gemini-кліпів під Paid Tier білінг для комерційного поширення в EEA/UK/CH)*
  - [x] Провести пофайловий аудит усіх 171 WAV, підтвердити статус `voice_mnihwxtnvekq` та прибрати 8 залишків `edge-tts` (`snd_*_loop.wav`).
  - [ ] Підтвердити білінг Google Gemini API (Paid Tier) для комерційного розповсюдження в ЄС/EEA/UK/CH (або перегенерувати 167 кліпів під Paid Tier-ключем).
- [x] **0.3 Зафіксувати пошту та ідентифікатор (P0):** *(виконано: доставку на `apps@orbitatomlab.com` підтверджено; `com.orbitatomlab.lapomisiya` встановлено в `ipad-app/capacitor.config.ts` у `v4.11` та в `app/build.gradle` у `v5.2`)*
  - [x] Перевірити доставку листів на `apps@orbitatomlab.com`.
  - [x] Узгодити `com.orbitatomlab.lapomisiya` для `app/build.gradle` та `ipad-app/capacitor.config.ts`.

---

## 4. Фаза 1 — Публічний Web / PWA на `read.orbitatomlab.com` (Cloudflare) (`~2.5–3.5 дні`)

### 4.1 Видалення dev-витоків і гігієна коду (P0)
- [x] **1.1 Вимкнути `QaBridge` у продакшн-збірках:** *(виконано в `v4.11`)*
  - Ввести compile-time прапорець (`__ENABLE_QA__` / `import.meta.env.DEV`), який у продакшн-збірці має значення `false`.
  - У `ipad-app/src/main.ts` і `ipad-app/src/screens/ParentDashboardModal.ts` повністю виключити ініціалізацію `QaBridge`, слухач `?qa=1`, перемикач `🐞 Режим тестування` та будь-які `POST ./__qa/log` / `./__qa/report` у продакшн-бандлі.
- [x] **1.2 Прибрати dev Root CA сертифікат та згадки про локальний Mac:** *(виконано в `v4.10`–`v4.11`)*
  - У `tools/build_ipad_pwa.py` прибрати копіювання `tosia-ipad-rootCA.cer` у `ipad-app/dist/` за замовчуванням (залишити лише під явним прапорцем `--lan-dev` для локального тестування).
  - У `ipad-app/src/screens/ParentDashboardModal.ts` видалити блок `offlineSetupCard` (інструкцію з `.cer` та VPN/профілем) і прибрати згадки про `"iPad Pro 10.5\""`, `"Mac можна вимикати!"` та `"фізичну кнопку Home"`.

### 4.2 Уніфікована продакшн-збірка (Linux CI на Cloudflare Pages) та надійний Service Worker (P0)
- [x] **1.3 Сумісність збірки з Linux-раннером Cloudflare Pages (`export_assets_for_ios.py` + `vite build`):** *(виконано в `v4.11`)*
  - **Критичний нюанс, виявлений у `tools/export_assets_for_ios.py`:** зараз скрипт викликає macOS-утиліту `/usr/bin/afconvert` (рядки 563–578) та `libcairo`, а `ipad-app/public/assets/` у `.gitignore`. На Linux-раннері Cloudflare Pages `prebuild` впаде!
  - **Рішення:** зберігати згенеровані веб-кліпи `m4a` + `audio-manifest.json` (`~3.1 МБ`) у `shared-assets/web-audio/` (або додати Linux-шлях без `/usr/bin/afconvert`), щоб `export_assets_for_ios.py` на macOS конвертував нові `.wav`, а на Cloudflare Pages Linux просто копіював готові асети з `shared-assets/` (`svg/`, `icons/`, `web-audio/`) за ~1 секунду.
  - Налаштувати продакшн-збірку через **Vite** (`minify`, `sourcemap: false`, `build.target: 'safari15'` / `es2020`) із Vite-плагіном генерації `dist/sw.js` + `precache-manifest.json` (за перевіреним патерном `orbitPwaPlugin` із `play.orbitatomlab.com`).
  - Оновити метадані у `ipad-app/package.json` (`version`) та `ipad-app/public/manifest.webmanifest` (актуальний опис без згадки `v3.0 • iPadOS 17`).
- [x] **1.4 Полагодити поведінку `ipad-app/public/sw.js` та `main.ts` (повна сумісність із Cloudflare Pages + Zero Trust Access):** *(виконано в `v4.11`)*
  - **Критично (Cloudflare Pages):** виключити `/_headers`, `/_redirects`, `/robots.txt` із `precache-manifest.json` / `SHELL_URLS` — Cloudflare Pages не віддає `/_headers` по HTTP (`404`), що зламає встановлення Service Worker.
  - **Критично (Cloudflare Zero Trust Access):** у `fetch`-обробнику `sw.js` додати виняток `url.pathname.startsWith('/cdn-cgi/')`, а в гілці навігації (`req.mode === 'navigate'`) перевіряти `if (fresh.ok && !fresh.redirected && fresh.type === 'basic')`, щоб сторінка логіну Access ніколи не закешувалася замість `index.html`.
  - Прибрати агресивне примусове `window.location.reload()` посеред активної гри на `controllerchange` — оновлювати при поверненні на головний екран (`VALLEY`) або через спокійне сповіщення.
  - Додати `AbortController` із таймаутом (~3–4 с) для Network-First запитів у `sw.js`, обробку помилок кешування та явне вимкнення Service Worker усередині Capacitor (`!window.Capacitor?.isNativePlatform()`).

### 4.3 Батьківський шлюз та юридичні сторінки (P0)
- [x] **1.5 Посилити Батьківський шлюз (`ParentDashboardModal.ts`):** *(виконано в `v4.10`)*
  - Замінити 4-кнопкове додавання (`4 + 3 = ?`) на дорослий приклад множення або двозначного додавання (напр., `7 × 6 = ?` чи `24 + 17 = ?`) із вводом числа на компактній цифровій клавіатурі (без можливості випадкового вгадування за 4 натискання) та генерацією нового прикладу при помилці.
- [x] **1.6 Створити сторінки `privacy.html` та `support.html` + секцію «Сімейні фото» в Батьківському куточку:** *(виконано в `v4.10`)*
  - `ipad-app/public/privacy.html` (двомовна UK + EN): чітка декларація COPPA / GDPR-K — нуль збору персональних даних, нуль реклами й аналітики, прогрес та опційні «Сімейні фото» зберігаються виключно локально на пристрої й ніколи не передаються на сервери, контакт `apps@orbitatomlab.com`.
  - `ipad-app/public/support.html` (двомовна UK + EN): коротка інструкція для батьків (встановлення PWA «На Початковий екран», як додати власні сімейні фото в Батьківському куточку, Guided Access / Закріплення застосунку, скидання прогресу, FAQ, контакт `apps@orbitatomlab.com`, посилання на `https://orbitatomlab.com`).
  - Додати в `ParentDashboardModal.ts` (тільки за Батьківським шлюзом!):
    - секцію **«📸 Сімейні фото (ТАТО / МАМА / БАБА / ДІДО)»** з `<input type="file" accept="image/*">`, клієнтським Canvas-кропом у коло (~256×256 WebP/JPEG/PNG ~40–60 КБ), збереженням у `localStorage` та кнопкою скидання для кожного портрета;
    - акуратний блок із посиланнями: «Політика конфіденційності», «Підтримка (`apps@orbitatomlab.com`)», «Про студію OrbitAtomLab» та номер поточної версії застосунку.

### 4.4 Мультипристроєва адаптивність і UX-полірування (P1)
- [x] **1.7 Адаптивність поза `1112×834` (`ipad-1112x834.css` та екрани):** *(виконано в `v5.0`)*
  - Виправити `ValleyHomeScreen.ts`: прибрати обрізання крайніх станцій на портретних iPad і телефонах (`preserveAspectRatio="xMidYMid slice"` → адаптивний `viewBox` або `xMidYMid meet` + фонове розширення неба/пагорбів).
  - Замінити фіксовані піксельні розміри (`430px` winCard у `SyllableBridgeScreen.ts`, `204px + 240px` у `SyllableTrainScreen.ts`, `nowrap` пігулки в `WordBuilderScreen.ts`, верхній HUD у `ValleyHomeScreen.ts`, сітки в `ParentDashboardModal.ts`) на гнучкі `clamp()` і `@media`-брейкпоїнти для телефонів (`375–430px`), портретних iPad (`768–834px`), Split View і десктопів.
- [x] **1.8 Аудіо, вітальний екран і стабільність:** *(виконано в `v5.0`)*
  - Додати кнопку **ввімкнення/вимкнення звуку** у Батьківському куточку (збереження у `localStorage`).
  - Додати в `SoundManager.ts` обробники `visibilitychange` / `pagehide` (зупинка лупів і голосу при згортанні вкладки) та обмеження паралельних `fetch()` під час фонового прелоаду (батчами по 6–8 файлів замість 171 одночасно).
  - Прибрати dev-бейдж `v4.9 • Буквар` із дитячого HUD у `ValleyHomeScreen.ts` (перенести у Батьківський куточок).
  - Додати легкий 1-tap вітальний екран при першому відкритті (розблоковує Safari WebAudio з першого дотику) та `try/catch` error boundary у `ScreenRouter.ts`.

### 4.5 Деплой на Cloudflare Pages (`read.orbitatomlab.com`) за перевіреним патерном `play.orbitatomlab.com` (P0)
- [x] **1.9 Підготовка `ipad-app/public/_headers` та `ipad-app/public/robots.txt` (одразу Public Go-Live):** *(виконано в `v4.11`)*
  - Додати `ipad-app/public/_headers` (підтримується Cloudflare Pages із коробки без `wrangler.jsonc`):
    - `/index.html`, `/sw.js`, `/precache-manifest.json`: `Cache-Control: no-cache`
    - `/assets/*`, `/icons/*`: `Cache-Control: public, max-age=31536000, immutable`
    - Глобальні безпекові заголовки: `Content-Security-Policy: frame-ancestors 'self'`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer` *(без `noindex`, оскільки `read.orbitatomlab.com` запускається публічно одразу)*.
  - Додати `ipad-app/public/robots.txt` (`User-agent: *` + `Allow: /`).
- [x] **1.10 Private GitHub + Cloudflare Pages (`Connect to Git`):** *(підключено `den1-ch/lapo-misiya` → `lapo-misiya.pages.dev` → `read.orbitatomlab.com` `Active`, `2026-12-12`)*
  - Створити порожній **Private** GitHub-репозиторій у `den1-ch` (напр. `den1-ch/lapo-misiya`, **без** README / `.gitignore` / License → All Rights Reserved) і запушити гілку `main`.
  - У **Cloudflare → Workers & Pages → Create application → Pages (внизу «Looking to deploy Pages? Get started») → Import an existing Git repository** підключити `den1-ch/lapo-misiya`:
    - **Project name:** `lapo-misiya` (`lapo-misiya.pages.dev`)
    - **Production branch:** `main`
    - **Root directory:** `/` *(корінь монорепозиторію, щоб білд бачив `shared-assets/` та `tools/`)*
    - **Build command:** `cd ipad-app && npm ci && npm run build`
    - **Build output directory:** `ipad-app/dist`
    - **Environment variable:** `NODE_VERSION = 22`
  - У вкладці **Custom domains** додати **`read.orbitatomlab.com`** (Cloudflare автоматично створить CNAME у DNS зони `orbitatomlab.com`).
- [x] **1.11 Публічний запуск `read.orbitatomlab.com` (Public Go-Live + Сесія 1D `v5.3`):** *(запущено публічно; додано `DomainGuard.ts`, `CDN-Cache-Control: no-store` для `/sw.js`, Copyright/Terms DMCA у `privacy.html` та `support.html`)*
  - **`read.orbitatomlab.com` відкритий публічно з першого дня** (Zero Trust Access на продакшн-домен **не** ставимо — `/`, `/privacy`, `/support` одразу доступні родинам і рецензентам Google Play / App Store).
  - *(Опційно)* Увімкнути **Preview access** у Pages Settings для preview-гілок `*.lapo-misiya.pages.dev`, щоб тестувати PR/чернетки приватно.
  - Увімкнути безкоштовний захист зони в Cloudflare (**Browser Cache TTL: Respect Existing Headers**, **Bot Fight Mode**, **Block AI Scrapers**, **WAF Custom Rule** проти утиліт дзеркалювання, **Rate Limit** на `/assets/*`).
  - Оновити версію в усіх 5 місцях (`AGENTS.md` Rule 3), прогнати `python3 tools/qa_verify_all.py --require-tsc` і зробити верифікований `git commit`.

**Критерій готовності Фази 1 (DoD):**
- `https://read.orbitatomlab.com/` відкривається на iPhone, iPad (Portrait + Landscape) і Desktop без обрізання елементів.
- У Network-вкладці — **нуль** запитів до `/__qa/*`, а `https://read.orbitatomlab.com/tosia-ipad-rootCA.cer` повертає `404`.
- Працює в Авіарежимі після першого відкриття.
- `https://read.orbitatomlab.com/privacy.html` та `/support.html` доступні й містять `apps@orbitatomlab.com`.

---

## 5. Фаза 2 — Google Play Store (Families / Kids) (`~4–6 днів розробки + 14 днів Closed Test`)

### 5.1 Критичні технічні вимоги Android (P0)
- [x] **2.1 Оновлення SDK, `applicationId` та Release Build (`app/build.gradle`):** *(виконано в `v5.2`, Сесія 2A — `compileSdk/targetSdk 36`, `minSdk 26`, `applicationId "com.orbitatomlab.lapomisiya"`, `signingConfigs.release` через `keystore.properties` / env, `minifyEnabled true` + `shrinkResources true`, `./gradlew assembleRelease bundleRelease` → `app-release.aab` `9.0 МБ`)*
  - Підняти `compileSdk 36` та `targetSdk 36` (Android 16 — обов'язково для Google Play із серпня 2026 року).
  - Змінити `applicationId` на `"com.orbitatomlab.lapomisiya"` (зберегти `namespace 'com.reading.pawreading'` або синхронно оновити при бажанні; достатньо змінити `applicationId` для Play Store).
  - Додати `signingConfigs.release` через змінні середовища / локальний `keystore.properties` (у `.gitignore`!) і створити Upload Keystore (`.jks`) для **Play App Signing** з безпечним резервним копіюванням.
  - Увімкнути `minifyEnabled true` та `shrinkResources true` у `buildTypes.release`, доповнити `app/proguard-rules.pro` правилами збереження кастомних View (`com.reading.pawreading.ui.view.**`), зібрати та перевірити `./gradlew bundleRelease`.
- [x] **2.2 Адаптивна іконка та підтримка API 24–25 (P0):** *(виконано в `v5.2`, Сесія 2A — кольорова адаптивна іконка Тосі + `<monochrome>` синхронізовано через `shared-assets/svg/`, піднято `minSdk 26`)*
  - Замінити білу лапку в `app/src/main/res/drawable/ic_launcher_foreground.xml` на кольоровий бренд-арт Цуценяти Тосі (ідентичний iPad-іконці) та додати `<monochrome>`-рівень у `mipmap-anydpi-v26/ic_launcher*.xml`.
  - Додати legacy-іконки `mipmap-mdpi`, `hdpi`, `xhdpi`, `xxhdpi`, `xxxhdpi` (або підняти `minSdk 26`), щоб виключити краш на Android 7.0–7.1.
- [x] **2.3 Підтримка планшетів, складних екранів і Edge-to-Edge (P0):** *(виконано в `v5.6`, Сесія 2B — прибрано `screenOrientation="portrait"` з усіх 7 активностей, додано `EdgeToEdge.enable` + `WindowInsetsCompat` (`Type.systemBars() | Type.displayCutout()`) у `BaseChildActivity.java`, створено `AdaptiveLayoutHelper.java`, `values*/dimens.xml` (`default`, `land`, `sw600dp`, `sw600dp-land`) та адаптивні макети `layout-land/` / `layout-sw600dp/` для телефонів у landscape і планшетів 7"/10")*
  - [x] Прибрати жорсткий `android:screenOrientation="portrait"` з усіх 7 активностей у `AndroidManifest.xml` (Android 16 ігнорує блокування орієнтації на екранах `sw ≥ 600dp`).
  - [x] Додати адаптивні лейаути (`layout-sw600dp` / `layout-land`) для планшетів і перевірити коректність відображення на 7" та 10" планшетах.
  - [x] Додати обробку `WindowInsetsCompat` (системні панелі + `displayCutout`) у `BaseChildActivity.java`, щоб HUD не перекривався вирізом камери на Android 15/16.
- [x] **2.4 Приватність, Батьківський шлюз і чистота ресурсів (P0/P1):** *(виконано в `v5.7`, Сесія 2C — `FamilyPhotoStore.java` у `filesDir/family_photos/` із центр-кропом `256×256` і очищенням EXIF/GPS, `AdultMathGateDialog.java` із дорослою арифметикою та цифровою клавіатурою `0–9, ⌫, OK`, оновлено `ParentDashboardActivity` із Android Photo Picker `PickVisualMedia` без `READ_EXTERNAL_STORAGE`, Mute/Unmute + `AudioFocusRequest` у `SoundManager.java`, підказкою App Pinning, версією `BuildConfig.VERSION_NAME` і 4 зовнішніми посиланнями виключно за шлюзом, підстановкою фото в 4 ігрових Activity та чистим дитячим HUD без dev-бейджа)*
  - [x] У `AndroidManifest.xml` встановити `android:allowBackup="false"` *(виконано в `v5.6`, Сесія 2B)*.
  - [x] Видалити невикористовуваний `app/src/main/res/values/font_certs.xml` (разом із `res/font/nunito_bold.xml`) *(виконано в `v5.6`, Сесія 2B)*.
  - [x] Посилити Батьківський шлюз у `MainActivity.java` → винесено в `AdultMathGateDialog.java` (доросла арифметика з числовим вводом, без 4-кнопкового вгадування).
  - [x] У `ParentDashboardActivity.java` додати: кнопку звуку/mute, опцію **«📸 Сімейні фото (ТАТО / МАМА / БАБА / ДІДО)»** через системний Android Photo Picker (`PickVisualMedia`, без дозволу `READ_EXTERNAL_STORAGE`, локальне збереження в `filesDir`), номер версії застосунку (`BuildConfig.VERSION_NAME`; прибрано dev-бейдж із усіх варіантів `activity_main.xml`), коротку підказку про «Закріплення застосунку (App Pinning)», посилання на `https://read.orbitatomlab.com/privacy`, `https://read.orbitatomlab.com/support`, `mailto:apps@orbitatomlab.com` та `https://orbitatomlab.com`.

### 5.2 Якість, паритет і зменшення розміру `.aab` (P1)
- [x] **2.5 UX-фікси Android:** *(виконано у `v5.7`–`v5.9`: `AudioFocusRequest` + mute у `SoundManager.java` та м’який ч/б силует `ColorMatrix` у `StickerBookActivity.java` вже працюють; у `v5.9` додано захист від подвійного кліку `isLaunching` у `MainActivity.animateCardLaunch()` із скиданням у `onResume()` та оновлено `android:contentDescription="@string/btn_home_desc"` для `btnHome` в усіх 8 ігрових лейаутах)*
  - [x] Додати `AudioManager` AudioFocus та mute-прапорець у `SoundManager.java`.
  - [x] Додати захист від подвійного кліку (`isLaunching`) в `MainActivity.animateCardLaunch()`.
  - [x] Замінити `PorterDuff.Mode.SRC_IN` у `StickerBookActivity.java` на м'який ч/б силует (як на iPadOS).
  - [x] Виправити `android:contentDescription` кнопок `btnHome` (замінити `@string/app_name` на `@string/btn_home_desc` — «На головну»).
- [x] **2.6 Оптимізація розміру бандла (`app-release.aab` < 9 MiB, без порушення SSOT `.wav`):** *(виконано у `v5.11` / `vc 38`: замінено 719-байтний `confetti.json` та `LottieAnimationView` у `SyllableBridgeActivity` і `WordBuilderActivity` на нативний `bg_celebration_ring.xml` + `ObjectAnimator`/`AnimatorSet` у `JuicyTouchHelper`, вилучено `com.airbnb.android:lottie:6.4.0` з `app/build.gradle` та правило Lottie з `app/proguard-rules.pro`; фінальний `app-release.aab` зменшився з `9 436 047` байт (`9.00 MiB`) до **`9 207 418` байт (`8.78 MiB`, `-223 КіБ`)**. Конвертацію `.wav` → `.ogg` на Android свідомо пропущено, оскільки бандл уже `< 9 MiB`, а відмова від `.ogg` зберігає єдине джерело аудіо SSOT `shared-assets/res/raw/*.wav` за `AGENTS.md` Rule 1.1)*
  - [x] Замінити `confetti.json` (719 байт) на нативний `ObjectAnimator` і прибрати залежність `com.airbnb.android:lottie:6.4.0`.
  - [x] *(Пропущено свідомо)* Конвертація 153 `.wav` → `.ogg` не потрібна: `app-release.aab` уже `8.78 MiB` (`< 9 MiB`), зберігаємо SSOT `shared-assets/res/raw/*.wav` та 44-байтний RIFF-парсер у `SoundManager.java`.

### 5.3 Вітрина Google Play та Closed Testing (12 тестерів / 14 днів)
- [ ] **2.7 Підготовка креативів і текстів (UK + EN):**
  - Іконка `512 × 512 px` (32-bit PNG), Feature Graphic `1024 × 500 px`, 6–8 скріншотів для телефону, 2–4 скріншоти для 7" і 10" планшетів.
  - Метадані UK + EN: назва (≤30 симв.), короткий опис (≤80 симв.), повний опис (≤4000 симв.).
- [ ] **2.8 Анкети Play Console:**
  - Privacy Policy URL: `https://read.orbitatomlab.com/privacy.html`, email: `apps@orbitatomlab.com`.
  - Data Safety: **«Дані користувачів не збираються й не передаються»**.
  - Target Audience & Families Policy: **До 5 років** (+ 6–8 років), нуль реклами.
  - IARC: очікувано **PEGI 3 / ESRB Everyone**.
- [ ] **2.9 План Closed Testing (якщо акаунт Personal):**
  - Залучити **16–18 тестерів** (запас поверх мінімуму 12), надіслати opt-in посилання, протримати ≥12 активних тестерів **14 днів поспіль**, випустити мінімум 1 оновлення за відгуками, перевірити **Pre-launch report (Robo Test)** без крашів/ANR, подати заявку на Production Access і запустити поетапний реліз (`20% → 50% → 100%`).

---

## 6. Фаза 3 — Apple App Store (iPadOS / Kids через Capacitor) (`~4–6 днів розробки + TestFlight`)

### 6.1 Нативний проєкт iOS у Capacitor (P0)
- [ ] **3.1 Оновлення та ініціалізація iOS:**
  - Оновити `@capacitor/core`, `@capacitor/cli`, `@capacitor/ios` до актуальної версії, сумісної з поточним Xcode SDK.
  - Встановити `appId: 'com.orbitatomlab.lapomisiya'` у `ipad-app/capacitor.config.ts` і перевірити `preferredContentMode` на iPad.
  - Створити нативний проєкт (`npx cap add ios`), налаштувати Signing & Capabilities у Xcode.
- [ ] **3.2 Обов'язкові файли Apple App Store та Kids Category:**
  - Додати `PrivacyInfo.xcprivacy` із декларацією Required Reason API (зокрема `NSPrivacyAccessedAPICategoryUserDefaults`, який використовує Capacitor/WKWebView).
  - У `Info.plist` додати:
    - `ITSAppUsesNonExemptEncryption = false`
    - `UIRequiresFullScreen = YES` *(рекомендовано для дитячих ігор на iPad, або повна перевірка Split View / Slide Over)*
    - Локалізації `CFBundleLocalizations` (`uk`, `en`).
  - Налаштувати `AppDelegate.swift`: `AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)` — гарантує звук у `WKWebView` навіть при ввімкненому беззвучному перемикачі iPad.
- [ ] **3.3 Нативна якість (Guideline 4.2 — «не обгортка сайту»):**
  - Підключити `@capacitor/haptics` (легкий тактильний відгук) і `@capacitor/splash-screen` + `LaunchScreen.storyboard` (без білого спалаху на старті).
  - Додати `1024 × 1024 px` RGB AppIcon (без альфа-каналу/прозорості) в `Assets.xcassets`.
  - Переконатися, що у нативній збірці не відображаються підказки «Додати на Початковий екран» чи статуси браузерного Service Worker, а `WelcomeSplashOverlay` не дублює нативний `LaunchScreen`.
  - **P0 #7 (Kids Review `WKWebView`):** відкривати `https://read.orbitatomlab.com/privacy`, `https://read.orbitatomlab.com/support` та `https://orbitatomlab.com` через `@capacitor/browser` (`SFSafariViewController`) замість відносних `<a href="privacy.html" target="_blank">` у `ParentDashboardModal.ts`.

### 6.2 TestFlight і подання в App Store Connect
- [ ] **3.4 Перевірка через TestFlight:**
  - Протестувати на фізичному iPad у режимі авіапольоту, в беззвучному режимі, при згортанні/поверненні додатку та при проходженні Батьківського шлюзу.
- [ ] **3.5 Заповнення App Store Connect:**
  - Категорія: **Education / Games (Word)** + **Made for Kids (Ages 5 & Under)**, віковий рейтинг `4+`.
  - App Privacy («Nutrition Label»): **Data Not Collected**.
  - URLs: Privacy `https://read.orbitatomlab.com/privacy.html`, Support `https://read.orbitatomlab.com/support.html`, Marketing `https://orbitatomlab.com`, Contact `apps@orbitatomlab.com`.
  - Скріншоти: обов'язкові для **iPad Pro 13" / 12.9"** (`2732 × 2048` / `2048 × 2732`, UK + EN) + iPhone 6.9", якщо білд універсальний.
  - Review Notes для рецензента Apple: вказати, що гра 100% офлайн, без акаунтів/реклами, а всі зовнішні посилання захищені математичним Батьківським шлюзом.

---

## 7. Фаза 4 — Після релізу (Post-Launch та розвиток OrbitAtomLab)

- [ ] **4.1 Повний паритет анімацій та доступності:**
  - Підключити `WordTask.getRevivalAnim()` на Android (`WordBuilderActivity` + `StickerBookActivity`).
  - Додати `prefers-reduced-motion`, `Escape` і focus-trap для модалок у Web/iPadOS та `onSaveInstanceState` на Android.
- [ ] **4.2 Програма Google Play Teacher Approved:**
  - Подати «Лапо-Місію» на експертну оцінку педагогів після виходу в Production (суттєвий буст органічної видимості у вкладці Kids).
- [ ] **4.3 Оновити документацію репозиторію:**
  - Оновити `PROJECT_SYNC_TRACKER.md` (синхронізувати з `v5.x` / 60 слів / 170 WAV), `GOOGLE_PLAY_PUBLISHING_GUIDE.md` (12 тестерів, API 36, Families Policy), `SOUNDS_GUIDE.md` та прибрати локальний шлях `/Users/denysch/...` у `scripts/generate_achird_v4_voice.py`.
- [ ] **4.4 Запустити спільний блог на `orbitatomlab.com/blog`:**
  - Опублікувати анонс запуску «Лапо-Місії» та дорожню карту оновлень усіх трьох ігор (`Orbit & Atom`, `Лапо-Місія`, `Шаоліньський Бомбардир`).

---

## 8. Трекер тестування, покриття та QA-готовності до сторів

> Єдиний чекліст за результатами технічного аудиту тестування (`v5.7` → `v5.11`), узгоджений із 4-рівневою моделлю `Рівень 4 → 3 → 2 → 1` та `Session Size Budget` (`.agent/rules/architecture-and-policy.md`).

### 8.1 Критичні ризики перед сторами (P0 / P1)

- [x] **P0 #1 — Post-win deadlocks («Кульки», «Склади слово», «Потяг», Android + Web):** усунуто в `v5.8` (`719d536`) через `SequenceCancelTracker`, `RoundTransitionGate` та миттєву фіналізацію перемоги.
- [x] **P0 #2 — Intro soft-locks при `onPause()` / `AUDIOFOCUS_LOSS_TRANSIENT` / `visibilitychange`:** усунуто в `v5.8` (`719d536`) через `onCancel` у `SoundManager` (Android + Web).
- [x] **P0 #3 — `WindowLeaked` на повороті екрана (`AdultMathGateDialog`, діалог скидання `ParentDashboardActivity`):** усунуто в `v5.8` (`719d536`) через `DefaultLifecycleObserver` і безпечний `dismiss()` в `onDestroy()`.
- [x] **P0 #6 — Фальшиво-зелений `./gradlew testDebugUnitTest` (`0 tests`):** усунуто в Сесії 1A (`4d8535e`) + розширено в Сесіях 2A / 2B-1 / 2B-2 (`4a3ac18`, `3ec640c`, `6d9b1db`) — 18 JUnit/Robolectric тестових файлів із жорсткими порогами JaCoCo `0.8.14`.
- [ ] **P0 #5 — Офлайн-краш `sw.js` на Cloudflare Pages (`redirected: true` від `308` на `*.html` + `/privacy`):** потребує санітизації кешування у `ipad-app/public/sw.js` та runtime-тестів `ServiceWorker.test.ts` *(Сесія 2C — пріоритет №1 для живого `read.orbitatomlab.com`)*.
- [x] **P0 #4 — Захист `FamilyPhotoStore.java` від OOM / втрати фото при збої I/O:** виконано в `v5.10` (Сесія 3A-1) — `catch (Throwable)` у `savePhotoFromUri()`, безпечний atomic swap через `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)` із фолбеком без видалення старого файлу до успішного збереження нового, гарантований `medallion.recycle()`, `getCachedBitmap()` і фонове декодування портретів на `photoExecutor` у `ParentDashboardActivity` із контролем покоління та захистом від `RejectedExecutionException`.
- [ ] **P0 #7 — Capacitor iOS Kids Review (`target="_blank"` на відносні `*.html` + подвійний splash):** реалізувати в межах Фази 3 (`3.3`) разом із `npx cap add ios`.
- [x] **P1 #8 — Нескінченний `postInvalidateOnAnimation()` у 5 Android Custom Views (блокер Espresso):** виконано в `v5.10` (Сесія 3A-1) — додано `ValueAnimator.areAnimatorsEnabled()` у `onDraw()` для `AdventureValleyMapView`, `PuppyMascotView`, `BalloonSkySceneView`, `FoilBalloonView` і `TrainLandscapeView` із Robolectric-регресією.
- [x] **P1 #9 — Поворот екрана та подвійний клік на Android:** `isLaunching` у `MainActivity` виконано в `v5.9` (`0ef132e`); у `v5.11` (Сесія 3A-2) додано `onSaveInstanceState` і безпечне відновлення стану (з bounds-клемпом і без повтору довгого туторіалу) в усіх 5 ігрових Activity (`WordBuilderActivity`, `SyllableBridgeActivity`, `BalloonPopActivity`, `SyllableTrainActivity`, `StickerBookActivity`) із Robolectric-регресіями `scenario.recreate()` і пошкоджених `Bundle`.
- [ ] **P1 #10 — Сліпа зона CSS/layout Web, мок `audio-manifest.json`, `DomainGuard` (`0%`) та Accessibility `btnHome`:** `btnHome` `contentDescription` виконано в `v5.9` (`0ef132e`); решта закривається у Сесіях `1B`, `1C`, `3C`.

### 8.2 Чекліст QA-сесій (`Етапи 1–3`, формат `🟢 Green Zone`)

- [x] **Hotfix P0 #1–#3 (`719d536`, `v5.8`):** Android + Web lifecycle deadlocks, intro soft-lock та `WindowLeaked`.
- [x] **Сесія 1A (`4d8535e`):** Android JUnit 4 + JaCoCo `0.8.14` + декомпозиція чистих JVM-тестів (`LevelRepository`, `ProgressManager`, `FamilyPhotoStoreJvm`, `PureUtilsAndPorts`, `AdultMathGateMath`) зі збереженням `< 1 с` `tools/run_android_jvm_tests.py`.
- [x] **Сесія 2A (`4a3ac18`):** Android Robolectric `4.18.1` для `FamilyPhotoStore`, `ProgressManager` (`SharedPreferencesStore`), `SoundManager` (`AudioFocus`/Mute/Sequencer) та `AdultMathGateDialog`.
- [x] **Сесія 2B-1 (`3ec640c`):** Android Robolectric `4.18.1` для всіх 7 Activity (життєвий цикл, повороти, P0-регресії).
- [x] **Сесія 2B-2 (`6d9b1db`):** Android Robolectric `4.18.1` (нативна графіка) для всіх 10 Custom Views.
- [ ] **Сесія 1B (Web Vitest `3.2+` + `@vitest/coverage-v8` + `happy-dom`):** чесний V8 line/branch coverage за `~1.2 с`; тести `DomainGuard.ts`, `DataLayer` (`QuotaExceededError`, битий JSON), `AudioAndEngine` (реальний плоский `audio-manifest.json`), `ParentDashboardModal` (`keydown`, 2-кроковий Reset).
- [ ] **Сесія 2C (Web Service Worker P0 #5):** фікс `ipad-app/public/sw.js` (санітизація `redirected: true` для Cloudflare `308`, офлайн-мапінг `/privacy` ↔ `/privacy.html`, `/support` ↔ `/support.html`) + runtime-тести `ServiceWorker.test.ts` (перевіривши фактичні HTTP-статуси `read.orbitatomlab.com`).
- [ ] **Сесія 1C (Швидкість QA `< 4 с` + Linux CI + Kids Policy TS):** розділити `tools/qa_verify_all.py` на `--fast` (`< 4 с`) і `--full`, прибрати хардкод `NODE_BIN`/`JSC_BIN`, додати `.github/workflows/ci.yml` (Node 22 + Temurin JDK 21), Kids Policy скан для TS та фільтр свіжості `ipad-session.jsonl`.
- [x] **Сесія 3A (Android Hardening):** P0 #4 і P1 #8 виконано в `v5.10` (Сесія 3A-1); P1 #9 (`onSaveInstanceState` у 5 ігрових Activity + Robolectric-регресії `recreate()` і пошкоджених `Bundle`) виконано в `v5.11` (Сесія 3A-2).
- [ ] **Сесія 3B (Android Instrumented Espresso + R8 Smoke):** `app/src/androidTest/` для 7 Activity у portrait + landscape + tablet (`sw600dp`), перевірка `WindowInsets`/`displayCutout`, Gradle Managed Devices (`pixel6Api35`, `pixelTabletApi36`) + димовий прогін мініфікованого `app-release.aab`.
- [ ] **Сесія 3C (Real Browser Playwright E2E):** ізольований `e2e-playwright/` (`webkit` + `chromium` проти прод Vite `ipad-app/dist/` — 7 реальних viewport-ів CSS, справжній офлайн `sw.js`, Canvas-кроп «Сімейних фото», Батьківський шлюз).

### 8.3 Пороги покриття (KPI) за 4-рівневою архітектурою

| Рівень архітектури | Android Java 17 (JaCoCo `0.8.14` — фактичний гейт у `app/build.gradle`) | Web / iPadOS TS (Vitest V8 — ціль Етапів 1B–2C) |
|---|---|---|
| **Рівень 1 — Data & Content** (`data/`) | ✅ **Активний гейт:** `LevelRepository` ≥90%/85%, `ProgressManager` ≥95%/95%, `FamilyPhotoStore` ≥80%/70%, моделі ≥95%/90% | 🎯 **Ціль:** ≥ 92% line / ≥ 82% branch *(ще не підключено)* |
| **Рівень 2 — Ports, Engine, Audio & Utils** (`ports/`, `engine/`, `audio/`, `ui/util/`) | ✅ **Активний гейт:** `ports` ≥90%/95%, `SoundManager` ≥85%/75%, `AdaptiveLayoutHelper` ≥95%/95% | 🎯 **Ціль:** ≥ 90% line / ≥ 80% branch *(включно з `DomainGuard`)* |
| **Рівень 3 — Views** (`ui/view/`, `views/`) | ✅ **Активний гейт:** пакет `ui.view` ≥90%/78% (усі 10 View ≥85–90% line) | 🎯 **Ціль:** ≥ 60% line (DOM-вью ≥ 80%; Canvas — Playwright visual/smoke) |
| **Рівень 4 — Screens / Activities & `sw.js`** (`ui/`, `screens/`, `sw.js`) | ✅ **Активний гейт:** `AdultMathGateDialog` ≥85%/75%, `BaseChildActivity` ≥80%, 7 Activity ≥70–90% line | 🎯 **Ціль:** ≥ 70% line (`sw.js` & `ParentDashboardModal` ≥ 85%, `ScreenRouter` ≥ 90%) |

---

## 9. Зведена оцінка трудовитрат

| Фаза | Орієнтовний час розробки | Зовнішнє очікування |
|---|---|---|
| **Фаза 0** (Контент, `img_dad`, TTS-аудит) | ~1 день | — |
| **Фаза 1** (PWA на `read.orbitatomlab.com` + Cloudflare) | ~2.5–3.5 дні | Миттєвий деплой |
| **Фаза 2** (Google Play Families / Android 16) | ~4–6 днів | 14 днів Closed Test (Personal) + 3–7 днів модерація |
| **Фаза 3** (Apple App Store / Capacitor iPadOS) | ~4–6 днів | 1–5 днів TestFlight + App Review |
| **Фаза 4** (Post-Launch + блог) | ~2–3 дні | — |
