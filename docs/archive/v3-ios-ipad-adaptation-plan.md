> **Архів (`v3.0`):** Історичний handoff-план перенесення гри на iPadOS (повністю виконано; аудіо та SVG перенесено в `shared-assets/`). Актуальний посібник Web / iPadOS: [`docs/guides/ipad-and-web-dev.md`](../guides/ipad-and-web-dev.md).

# 🍎 План адаптації «Лапо-Місія» v3.0 (Цуценя Тося) для iPad Pro 10.5" (iPadOS 17)

Цей документ є **повністю автономним технічним планом (Handoff Blueprint)** для запуску розробки у **новому треді** в репозиторії, відкаліброваним точно під цільовий планшет.

---

## 1. Профіль цільового пристрою: iPad Pro 10.5" (iPadOS 17)

| Параметр iPad | Технічне значення | Що це дає грі «Лапо-Місія» v3.0 |
| :--- | :--- | :--- |
| **ОС** | **iPadOS 17.x** (`Deployment Target: 17.0`) | Доступні найновіші можливості Apple: повний **SwiftUI 5 (`Canvas`, `TimelineView`, `KeyframeAnimator`)** і сучасний **Safari 17 WebKit** (включно з `navigator.audioSession.type = "playback"`). Жодних компромісів під застарілі iOS 12–14! |
| **Екран і роздільність** | **10.5"** • **`1112 × 834 pt`** у Landscape (`834 × 1112 pt` у Portrait), Retina `@2x` (`2224 × 1668 px`) | Ідеальний простір для двох дитячих долоньок: широка панорама Долини, довгий місток через річку та великі 3D-літери! |
| **Частота оновлення** | **120 Hz ProMotion** | Пружинна фізика `JuicySpring`, політ кульок і рухи Тосі працюватимуть на **120 кадрах/с**. *Важливо:* усю фізику рахувати строго через `dt` (delta-time у секундах), щоб на 120 Гц анімації мали правильну швидкість. |
| **Процесор і пам'ять** | **Apple A10X Fusion** (6 ядер) + **4 ГБ RAM** | Всі 89 студійних WAV/M4A файлів можна тримати декодованими у RAM для **0 мс затримки звуку**. |
| **Звук, вібро та іконка** | **4 стереодинаміки**, немає Taptic Engine, іконка **`167 × 167 px`** (`83.5pt @2x`) | Оскільки в iPad немає вібромоторчика, тактильність кнопок передаємо через 120Hz `squash & stretch` + мікрозвуковий клік `playEffectPitched`. |

---

## 2. Два варіанти реалізації під iPadOS 17

### 🌟 Шлях А (Найшвидший старт удома, $0 і без перевстановлення кожні 7 днів): **120Hz Offline iPad PWA (TypeScript + Vite + Canvas 2D + Web Audio)**
* **Папка в репозиторії:** `ipad-app/`
* **Переваги:**
  1. Не потребує завантаження 15+ ГБ `Xcode.app` прямо зараз.
  2. **Не злітає через 7 днів** (на відміну від безкоштовного sideloading через кабель у Xcode). Встановлюється через Safari **«Поділитися ➔ На Початковий екран»**, має рідну іконку Тосі `167×167`, відкривається на весь екран без адресного рядка і працює **100% офлайн** завдяки `Service Worker`.
  3. За потреби релізу в App Store загортається у **Capacitor iOS** (`npx cap add ios`) без переписування коду.

### 🛠️ Шлях Б (Чистий нативний код під App Store): **Native Swift 5.9 + SwiftUI 5 (`iPadOS 17.0+`)**
* **Папка в репозиторії:** `ios-native/`
* **Переваги:** нативний SwiftUI 5 (`TimelineView(.animation)` 120 Гц + SwiftUI `Canvas` + `AVAudioEngine`). Потребує встановленого `Xcode.app` (та підписки Apple Developer $99/рік, якщо хочете уникнути перепідписання по кабелю кожні 7 днів або публікувати в App Store).

---

## 3. Готові ресурси Android v3.0 у репозиторії для перенесення

1. **Озвучка (`app/src/main/res/raw/` — 89 WAV-файлів):** студійний дует Gemini 3.8 TTS українською. Скриптом конвертувати голосові кліпи через macOS `afconvert` у `.m4a` (`AAC 96 kbps`), а `snd_*_loop.wav` зберегти безшовними PCM `.wav`/`.caf`.
2. **Векторна графіка (`app/src/main/res/drawable/` — 73 XML-файли):** IP-безпечне **Цуценя Тося** (`ic_puppy_mascot.xml`), відкритий пікап (`ic_puppy_pickup.xml`), колеса та 22 ілюстрації слів (`img_*.xml`). Автоматично експортувати у `.svg` / `Assets.xcassets` + згенерувати `apple-touch-icon-167x167.png`.
3. **Еталонні Java-класи (`app/src/main/java/com/reading/pawreading/`):**
   - Дані й прогрес: `data/LevelRepository.java`, `data/ProgressManager.java`
   - Секвенсер звуку: `audio/SoundManager.java`
   - Процедурні сцени v3.0: `PuppyMascotView.java`, `AdventureValleyMapView.java`, `BridgeRiverView.java`, `BalloonSkySceneView.java`, `FoilBalloonView.java`, `TrainLandscapeView.java`, `SyllableArcsView.java`, `ConfettiView.java`, `BubblePartyOverlayView.java`

---

## 4. Обов'язкові правила під iPad Pro 10.5" (1112×834 pt, 120Hz)

1. **Landscape-First + Portrait адаптивність (`1112×834 pt` та `834×1112 pt`):** широка панорама Долини, довгий місток через річку та великі 3D-літери для дитячих долоньок.
2. **Чесна фізика 120Hz ProMotion:** усі швидкості анімацій множити на реальний `dt = min(0.05, (now - last) / 1000)`.
3. **Звук навіть у Silent Mode:** у Safari 17 виставляти `navigator.audioSession.type = "playback"` + `audioCtx.resume()` на першому дотику; у Swift — `AVAudioSession.sharedInstance().setCategory(.playback)`.
4. **Child-Proof захист:** фіксація drag-жестів за першим `pointerId` / `UITouch`, блокування мультитач-зуму й виділення тексту + підказка для батьків про **Guided Access** (потрійний клік фізичною кнопкою Home на iPad Pro 10.5").

---

## 5. План покрокової реалізації в новому треді (7 атомарних комітів)

1. **Коміт 1 (`feat(ipad-assets-pipeline)`):** Скрипт `tools/export_assets_for_ios.py` (73 вектори -> SVG/Asset Catalog, іконка Тосі `167×167`, підготовка 89 аудіофайлів) + каркас проєкту зі шрифтом `SF Pro Rounded Bold` і адаптивною сіткою `1112×834 pt`.
2. **Коміт 2 (`feat(ipad-core-120hz)`):** `LevelRepository`, `ProgressManager`, 120Hz фізика `JuicySpring` (squash & stretch), `SoundManager` (`AudioSequencer` + `playback` сесія + `playLoop` + `playEffectPitched`), 4 фонтани частинок і «Свято бульбашок».
3. **Коміт 3 (`feat(ipad-mascot-and-valley)`):** Жива 120Hz **Тося** (5 емоцій) та панорамна мапа **«Казкова Долина Пригод»** під `1112×834 pt` зі зміною часу доби (`Ранок / День / Вечір`), метеликами та світлячками.
4. **Коміт 4 (`feat(ipad-bridge-v3)`):** Гра 1 «Місток складів» v3.0 (жабки й качечки, 1/2 острови, прогин дощечок зі звуком дерева, дим-нотки/сердечки з пікапа Тосі та промінь `Acoustic Fusion Beam`).
5. **Коміт 5 (`feat(ipad-balloons-v3)`):** Гра 2 «Повітряні кульки» v3.0 (3-шаровий паралакс, монгольф'єри, 5 глянцевих 3D-фольгованих форм кульок та `Sparkle Puff & Float Strings`).
6. **Коміт 6 (`feat(ipad-train-and-words-v3)`):** Гра 3 «Складовий потяг» (рухомий пейзаж, кольорова пара, `Magnetic Coupler`) та Гра 4 «Склади слово» (4 раунди, 3D-плитки літер із tilt-нахилом, складові дуги Букваря та оживлення 22 слів).
7. **Коміт 7 (`feat(ipad-stickers-parents-deploy)`):** «Альбом друзів» (22 наклейки), «Батьківський куточок» із математичним шлюзом, повний офлайн-кеш та інструкція встановлення на iPad Pro 10.5".
