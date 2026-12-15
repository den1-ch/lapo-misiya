# Архітектура та технічний огляд «Лапо-Місія» (PawReading)

**«Лапо-Місія»** — кросплатформний монорепозиторій української освітньої гри для раннього читання (вік 3–6 років), що об'єднує нативний **Android-додаток (Java 17)**, **Web / iPadOS 120Hz PWA (TypeScript + Vite + Canvas 2D + Web Audio)** та **Capacitor iOS** навколо єдиного джерела даних та асетів (`shared-assets/`).

---

## 1. Ігрові модулі та екрани

1. **Казкова Долина Пригод (`MainActivity` / `ValleyHomeScreen`):** жива 2D-панорама з автоматичним і ручним циклом часу доби (`Ранок` / `День` / `Вечір`), метеликами, світлячками, вітряком, 5 станціями та математичним замком Батьківського куточка.
2. **Місток складів (`SyllableBridgeActivity` / `SyllableBridgeScreen`):** 16 завдань у 2 режимах (`1 • Місток` і `2 • Острови`), інтерактивна річка з жабками й качечками, пружні дощечки мосту, ретро-пікап Тосі з нотками-димом і промінь `Acoustic Fusion Beam`.
3. **Повітряні кульки (`BalloonPopActivity` / `BalloonPopScreen`):** 26 завдань, 3-рівневий паралакс неба з монгольф'єрами, 5 глянцевих 3D-фольгованих форм (`STAR`, `HEART`, `SUN`, `KITTY`, `BEAR`), ефект `Sparkle Puff & Float Strings`.
4. **Складовий потяг (`SyllableTrainActivity` / `SyllableTrainScreen`):** 25 завдань, паралаксний український пейзаж, кольорова пара за Букварем і `Magnetic Coupler` із послідовним читанням складів і слова.
5. **Склади слово (`WordBuilderActivity` / `WordBuilderScreen`):** 60 слів у 5 раундах (4 тематики), 3D-плитки літер із інерційним нахилом, автоматичні складові дуги Букваря (`computeUkrainianSyllableSpans`) та живі сценки оживлення слів.
6. **Альбом друзів (`StickerBookActivity` / `StickerBookScreen`):** колекція всіх 60 слів-наліпок із м'яким силуетом до відкриття та озвученням при натисканні.
7. **Батьківський куточок (`ParentDashboardActivity` / `ParentDashboardModal`):** ізольований за посиленим математичним шлюзом (`AdultMathGateDialog` — множення або двозначне додавання з цифровою клавіатурою), статистика засвоєних слів, перемикачі раундів, керування звуком, локальні **«Сімейні фото»** (`ТАТО`, `МАМА`, `БАБА`, `ДІДО`), версія застосунку та зовнішні посилання (`/privacy`, `/support`, `apps@orbitatomlab.com`, `orbitatomlab.com`).

---

## 2. 4-рівнева архітектура залежностей

Обидві платформи дотримуються строгої ієрархії залежностей **згори вниз (`Рівень 4 → 3 → 2 → 1`)**; імпорти вгору заборонені й автоматично перевіряються скриптом [`tools/verify_architecture_and_hygiene.py`](../../tools/verify_architecture_and_hygiene.py) (див. також [`.agent/rules/architecture-and-policy.md`](../../.agent/rules/architecture-and-policy.md)).

```mermaid
flowchart TD
    CR["Composition Root (ipad-app/src/main.ts)"] --> L4
    L4["Рівень 4 — Screens / Activities (screens/, ui/)"] --> L3["Рівень 3 — Views (views/, ui/view/)"]
    L4 --> L2["Рівень 2 — Ports, Engine, Audio & Utils (ports/, engine/, audio/, ui/util/)"]
    L4 --> L1["Рівень 1 — Data & Content (data/)"]
    L3 --> L2
    L3 --> L1
    L2 --> L1
```

### Карта модулів за рівнями

| Рівень | Призначення | Android (`app/src/main/java/com/reading/pawreading/`) | Web / iPadOS (`ipad-app/src/`) |
|---|---|---|---|
| **Рівень 1 — Data & Content** | Чисті моделі, автогенерована програма, локальне збереження прогресу та сімейних фото | `data/LevelRepository.java`, `data/ProgressManager.java`, `data/KeyValueStore.java`, `data/FamilyPhotoStore.java`, `data/model/*Task.java` | `data/LevelRepository.ts`, `data/ProgressManager.ts`, `data/FamilyPhotoStore.ts` |
| **Рівень 2 — Ports, Engine, Audio & Utils** | Аудіо-секвенсер без накладань, пружинна фізика, порти зворотного зв'язку, адаптивність, захист домену | `audio/SoundManager.java`, `ports/FeedbackPorts.java`, `ui/util/JuicyTouchHelper.java`, `ui/util/AdaptiveLayoutHelper.java` | `audio/SoundManager.ts`, `audio/AudioPreloadQueue.ts`, `engine/JuicySpring.ts`, `engine/DomainGuard.ts`, `ports/FeedbackPorts.ts`, `ports/buildFlags.ts` |
| **Рівень 3 — Views** | Перевикористовувані Canvas / Custom Views (маскот, панорама, річка, кульки, потяг, дуги, частинки) | `ui/view/PuppyMascotView.java`, `AdventureValleyMapView.java`, `BridgeRiverView.java`, `BalloonSkySceneView.java`, `FoilBalloonView.java`, `TrainLandscapeView.java`, `SyllableArcsView.java`, `ConfettiView.java`, `JuicyParticleOverlayView.java`, `BubblePartyOverlayView.java` | `views/PuppyMascotCanvas.ts`, `AdventureValleyCanvas.ts`, `BridgeRiverCanvas.ts`, `BalloonSkyCanvas.ts`, `FoilBalloonCanvas.ts`, `TrainLandscapeCanvas.ts`, `SyllableArcsCanvas.ts`, `ConfettiOverlay.ts`, `BubblePartyOverlay.ts`, `FamilyPhotosSection.ts`, `WelcomeSplashOverlay.ts` |
| **Рівень 4 — Screens / Activities** | Оркестрація екранів, життєвий цикл, обробка дотиків, посилений Батьківський шлюз | `ui/BaseChildActivity.java`, `MainActivity.java`, `SyllableBridgeActivity.java`, `BalloonPopActivity.java`, `SyllableTrainActivity.java`, `WordBuilderActivity.java`, `StickerBookActivity.java`, `ParentDashboardActivity.java`, `AdultMathGateDialog.java` | `screens/ScreenRouter.ts`, `ValleyHomeScreen.ts`, `SyllableBridgeScreen.ts`, `BalloonPopScreen.ts`, `SyllableTrainScreen.ts`, `WordBuilderScreen.ts`, `StickerBookScreen.ts`, `ParentDashboardModal.ts` |
| **Composition Root / QA** | Ініціалізація та ізольований dev-модуль (виключений із prod-бандла) | — | `main.ts`, `qa/QaBridge.ts` |

---

## 3. Технологічний стек та ключові обмеження

### Android (`app/`)
- **Мова і збірка:** чиста Java 17, Gradle + Android Gradle Plugin, `compileSdk 36`, `targetSdk 36`, `minSdk 26`.
- **Ідентифікатори:** `applicationId "com.orbitatomlab.lapomisiya"`, `namespace "com.reading.pawreading"`.
- **Адаптивність і Edge-to-Edge:** підтримка телефонів (portrait/landscape) та 7"/10" планшетів (`layout-land/`, `layout-sw600dp/`, `values-sw600dp/dimens.xml`), обробка системних відступів і вирізу камери (`EdgeToEdge.enable` + `WindowInsetsCompat`) у `BaseChildActivity`.
- **Шрифти та анімації:** офлайн-безпечний `sans-serif-rounded` (ніколи `@font/nunito_bold`); усі анімації — нативні Android Views / `SpringAnimation` / `ObjectAnimator` (без Lottie).
- **Ресурси:** `app/build.gradle` підключає і `app/src/main/res`, і `../shared-assets/res`. Усі `.wav` лежать виключно у `shared-assets/res/raw/`.
- **Тестування:** JUnit 4 + Robolectric + жорсткі пороги JaCoCo `0.8.14` у `app/build.gradle`.

### Web / iPadOS / Capacitor (`ipad-app/`)
- **Стек:** TypeScript 5.6, Vite 5.4, Canvas 2D із чесною дельтою часу `dt` під 120Hz ProMotion, Web Audio API (`navigator.audioSession.type = "playback"` у Safari), офлайн `Service Worker` (`public/sw.js`).
- **Деплой:** автодеплой із GitHub у Cloudflare Pages (`https://read.orbitatomlab.com`, Linux CI, `NODE_VERSION = 22`).
- **Нативна обгортка iOS:** Capacitor (`ipad-app/capacitor.config.ts`, `appId: 'com.orbitatomlab.lapomisiya'`).
- **Production Hygiene:** `QaBridge`, `/__qa/*` та dev-сертифікати виключені з продакшн-збірки `dist/` на етапі компіляції (`ports/buildFlags.ts`).

---

## 4. Ідентичність маскота та IP-безпека

- **Маскот:** 100% авторське **Цуценя Тося** — золотисто-карамельна шубка (`#FBBF24` / `#F59E0B`), кремова мордочка (`#FEF3C7`), шоколадні висячі вушка (`#78350F`), небесно-блакитна хустинка (`#38BDF8`) із золотим соняшником (`#FACC15`), відкритий кораловий ретро-пікап без касок і сирен.
- **Заборонено:** будь-які візуальні елементи чи відсилки до сторонніх франшиз (*Bluey*, *PAW Patrol* тощо).
- **Дитяча приватність:** жодних сторонніх рекламних або аналітичних SDK, жодних зовнішніх CDN чи шрифтів; «Сімейні фото» обрізаються локально до `256×256` з очищенням EXIF/GPS і ніколи не покидають пристрій.
