# Довідник публікації в Google Play Families та Apple App Store Kids

Практичний довідник підготовки білдів, графіки, юридичних анкет, тестування та підтримки акаунтів спеціально для дитячої гри **«Лапо-Місія» (`com.orbitatomlab.lapomisiya`)**.

---

## Частина 1. Google Play Store (Android / Designed for Families)

### 1.1 Акаунт розробника та верифікація
- Реєстрація у [Google Play Console](https://play.google.com/console): разовий збір **\$25**.
- **Personal-акаунт:** документ із фото (паспорт / ID / водійське), підтвердження адреси, верифікація телефону та email. Обов'язкове правило Closed Testing (**≥ 12 тестерів на 14 днів поспіль**).
- **Organization-акаунт:** D-U-N-S номер, корпоративні документи, офіційний домен та email (не підпадає під вимогу 12 тестерів для Personal).

### 1.2 Технічна збірка `.aab` та Play App Signing
- Формат публікації: **Android App Bundle (`.aab`)** (`./gradlew bundleRelease`, поточний розмір `8.78 MiB`, ліміт базового `.aab` — `200 MB`).
- **Цільовий SDK:** `compileSdk 36` / `targetSdk 36`, `minSdk 26`, R8 (`minifyEnabled true`, `shrinkResources true`).
- **Play App Signing:** увімкніть у **Release → Setup → App Integrity** — Google зберігає master-ключ, а локально використовується **Upload Keystore**:
  ```bash
  keytool -genkey -v -keystore release-upload-key.jks \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -alias upload
  ```
  - Зберігайте `.jks` і `keystore.properties` **поза Git** (вони в `.gitignore`) із надійною резервною копією.

#### Покрокова шпаргалка випуску нового Android-релізу
1. **Підняти версію (усі 5 місць згідно з `AGENTS.md` §3):**
   - `app/build.gradle`: `versionCode` (+1, суворо зростає для кожного завантаження в Play Console) та `versionName` (напр. `5.25`).
   - `ipad-app/index.html`, `ipad-app/package.json`, `ipad-app/src/main.ts`, `ipad-app/src/screens/ParentDashboardModal.ts` *(для синхронної версії на обох платформах)*.
2. **Прогнати повну QA-перевірку та Android JaCoCo-покриття:**
   ```bash
   python3 tools/qa_verify_all.py --require-tsc
   JAVA_HOME="/opt/homebrew/opt/openjdk@21" ./gradlew jacocoTestCoverageVerification
   ```
3. **Зібрати підписаний версіонований `.aab` і перевірити підпис:**
   *(використовує локальний `keystore.properties` із `~/keystores/lapomisiya-upload.jks`; `app/build.gradle` автоматично додає `v<versionName>-vc<versionCode>` в ім’я файлу)*
   ```bash
   JAVA_HOME="/opt/homebrew/opt/openjdk@21" ./gradlew clean bundleRelease
   /opt/homebrew/opt/openjdk@21/bin/jarsigner -verify app/build/outputs/bundle/release/lapo-misiya-v*-release.aab
   ```
   - Очікуваний результат: `jar verified.` та файл `app/build/outputs/bundle/release/lapo-misiya-v<versionName>-vc<versionCode>-release.aab`.
4. **Завантажити у Google Play Console:**
   - Відкрити **Test and release → Testing → Internal / Open testing** (або **Production**) → **Create new release**.
   - Перетягнути `app/build/outputs/bundle/release/lapo-misiya-v<versionName>-vc<versionCode>-release.aab` у блок **App bundles**.
   - Заповнити **Release notes** двома локалями (`<uk>...</uk>` та `<en-US>...</en-US>`, ≤ 500 символів кожна; шаблони у `store/google-play/listing_uk.md` і `listing_en.md`).
   - Натиснути **Next → Save** (або **Save and publish** для Internal testing) → **Publishing overview → Send changes for review**.
   - Для просування вже завантаженого `.aab` на вищий трек (напр. з *Internal* чи *Open testing* у *Production*) достатньо натиснути **Promote release** — повторно завантажувати бандл не потрібно.
5. **Оновити статус у `docs/release/launch-roadmap.md` та зафіксувати локальний `git commit`.**

### 1.3 Графіка та метадані вітрини (UK + EN)

| Асет / Поле | Вимоги Google Play | Примітки для «Лапо-Місії» |
|---|---|---|
| **App Name** | До 30 символів | «Лапо-Місія: Вчимося читати» / «Lapo-Misiya: Ukrainian Reading» |
| **Short Description** | До 80 символів | Чітко підкреслити: українською, 3–6 років, без реклами, офлайн |
| **Full Description** | До 4 000 символів | 4 міні-ігри, 60 слів, Буквар, Цуценя Тося, 100% офлайн |
| **App Icon** | `512 × 512 px`, 32-bit PNG (alpha), ≤ 1 MB | Авторський портрет Цуценяти Тосі |
| **Feature Graphic** | `1024 × 500 px`, JPEG або 24-bit PNG | Без фейкових бейджів рейтингів чи завантажень |
| **Скріншоти телефону** | 2–8 шт. (рекомендовано 6–8), мін. `1080px` по меншій стороні | Реальний геймплей (Долина, Місток, Кульки, Потяг, Слова, Альбом) |
| **Скріншоти планшетів 7" та 10"** | Мін. 1 кожен (рекомендовано 2–4) | Обов'язково для планшетного лістингу й вітрини Kids |
| **Промо-відео (опційно)** | YouTube URL (landscape) | Можна використати фінальний рендер трейлера `media/trailer/` |

### 1.4 App Content, Families Policy та IARC
- **Privacy Policy URL:** `https://read.orbitatomlab.com/privacy` (контакт `apps@orbitatomlab.com`).
- **Data Safety:** **«Дані користувачів не збираються й не передаються»** (прогрес і «Сімейні фото» — виключно локально).
- **Target Audience & Families Policy:** цільова аудиторія **До 5 років** (і 6–8 років), нуль реклами, нуль зовнішніх посилань на дитячих екранах (лише за посиленим `AdultMathGateDialog`).
- **IARC Content Rating:** анкета автоматично присвоює **PEGI 3 / ESRB Everyone / USK 0**.

### 1.5 Треки тестування та правило 12 тестерів (Personal Account)

```mermaid
flowchart LR
    A["Internal Testing\n(до 100 тестерів, миттєво)"] --> B["Closed Testing\n(мін. 12 тестерів × 14 днів поспіль)"]
    B --> C["Заявка на Production Access"]
    C --> D["Поетапний реліз\n(20% -> 50% -> 100%)"]
```

- Для особистих акаунтів Google вимагає щонайменше **12 тестерів**, що безперервно підписані на Closed Testing **14 днів поспіль** і реально запускають застосунок (рекомендовано залучити **16–18 тестерів** із запасом).
- Після завантаження білда обов'язково перевірте **Pre-launch report (Firebase Test Lab Robo Test)** на краші, ANR і верстку на планшетах/вирізах екрана.
- Час першої модерації для Families Policy: зазвичай **3–7 днів** (ручна перевірка дитячої безпеки).

### 1.6 Післярелізний моніторинг (Android Vitals та активність акаунта)
- **User-perceived Crash Rate:** тримати нижче **1.09%** загалом і **8%** на окрему модель.
- **User-perceived ANR Rate:** тримати нижче **0.47%**.
- **Захист від деактивації акаунта:** періодично заходьте в Play Console, підтримуйте актуальність контактів і принаймні один активний реліз (Google може закрити неактивний акаунт через 180–365 днів).

---

## Частина 2. Apple App Store (iPadOS / Made for Kids через Capacitor)

### 2.1 Технічні вимоги та Guideline 1.3 (Kids Category)
- **Apple Developer Program:** \$99/рік.
- **Bundle ID:** `com.orbitatomlab.lapomisiya`.
- **Обов'язкові налаштування Xcode / Capacitor:**
  - `PrivacyInfo.xcprivacy` із декларацією Required Reason API (зокрема `NSPrivacyAccessedAPICategoryUserDefaults`).
  - `Info.plist`: `ITSAppUsesNonExemptEncryption = false`, `CFBundleLocalizations` (`uk`, `en`), `UIRequiresFullScreen = YES` (або перевірений Split View / Slide Over).
  - `AppDelegate.swift`: `AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)` (звук навіть у беззвучному режимі iPad).
  - `Assets.xcassets`: AppIcon `1024 × 1024 px` RGB **без альфа-каналу**.
  - Зовнішні посилання за Батьківським шлюзом відкривати через `@capacitor/browser` (`SFSafariViewController`), а не відносні `target="_blank"`.
  - Нативна цінність (Guideline 4.2): `@capacitor/haptics`, `@capacitor/splash-screen` + `LaunchScreen.storyboard`, без браузерних підказок PWA і без реєстрації Service Worker усередині Capacitor.

### 2.2 App Store Connect та TestFlight
- **TestFlight:** протестувати на фізичному iPad в Авіарежимі, беззвучному режимі, при згортанні та при проходженні Батьківського шлюзу.
- **Категорія:** **Education** / **Games (Word)** + **Made for Kids (Ages 5 & Under)**, віковий рейтинг **4+**.
- **App Privacy («Nutrition Label»):** **Data Not Collected**.
- **URLs:** Privacy `https://read.orbitatomlab.com/privacy`, Support `https://read.orbitatomlab.com/support`, Marketing `https://orbitatomlab.com`.
- **Скріншоти:** обов'язкові **iPad Pro 13" / 12.9"** (`2732 × 2048` / `2048 × 2732`, UK + EN) + iPhone 6.9" (для універсального білда).
- **Review Notes:** коротко пояснити рецензенту, що гра 100% офлайн, не містить реклами/аналітики/акаунтів, а всі зовнішні посилання та «Сімейні фото» захищені дорослим математичним шлюзом.
