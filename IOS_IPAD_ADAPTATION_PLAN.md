# 🍎 План адаптації «Лапо-Місія» v3.0 (Цуценя Тося) для iOS та старшого iPad

Цей документ є **повністю автономним технічним планом (Handoff Blueprint)** для запуску розробки iOS/iPadOS-версії гри в **окремому новому треді** в межах поточного репозиторію `/Users/denysch/projects/ideas`.

---

## 1. Чому «старший iPad» змінює вибір технології (Критичні обмеження Apple)

Перед стартом кодування у новому треді важливо врахувати **три реальні особливості старих iPad** та екосистеми Apple:

| Обмеження на старому iPad | Як це проявляється на практиці | Як ми це обходимо |
| :--- | :--- | :--- |
| **1. Стеля версії iOS / iPadOS** | • iPad Air 1 / mini 2–3 застрягли на **iOS 12.5.7**.<br>• iPad Air 2 / mini 4 — максимум **iPadOS 15.8.x**.<br>• iPad 5-го покоління — максимум **iPadOS 16.7.x**.<br>Сучасний `SwiftUI Canvas` та новий Flutter не підтримують iOS 12, а останній Xcode на новому macOS часто не деплоїть на 32-бітні чи iOS 12 пристрої. | Обрати стек, який працює навіть на **iOS 12–15** при стабільних **60 FPS** і малому споживанні RAM (1–2 ГБ на старих iPad). |
| **2. «Прокляття 7 днів» безкоштовного Xcode Sideloading** | Якщо встановлювати нативний `.ipa` через кабель із безкоштовним Apple ID (без підписки Apple Developer за $99/рік), **сертифікат злітає рівно через 7 днів** — на 8-й день гра у дитини просто не відкриється, доки не перепідключити iPad до Mac. | **Offline PWA («На Початковий екран»)** працює вічно без перепідписання кожні 7 днів і коштує **$0**. Нативний Swift варто обирати, якщо є (або планується) акаунт за $99/рік / TestFlight. |
| **3. Поточне середовище цього Mac** | Перевірка показала: зараз активні лише `/Library/Developer/CommandLineTools` (повний `Xcode.app` на ~15+ ГБ ще не підключений). | Треба або легкий веб/гібридний стек без потреби качати Xcode прямо зараз, або встановлення `Xcode.app` для нативного Swift. |

**Як перевірити версію вашого iPad за 10 секунд:** відкрийте на iPad **Параметри (Settings) ➔ Загальні (General) ➔ Про пристрій (About)** і подивіться рядок **Версія ПЗ (Software Version)** — наприклад, `12.5.7`, `15.8.3` або `16.7.10`.

---

## 2. Порівняння 2 архітектурних шляхів (Оберіть на старті нового треду)

### 🌟 Шлях А (Рекомендований для старого iPad): **Offline-First iPad Web App (PWA) + Capacitor iOS Wrapper**
Гру створюємо в підпапці `/Users/denysch/projects/ideas/ipad-app/` на **TypeScript + HTML5 Canvas 2D + Web Audio API + Service Worker (100% Offline)**.

* **Як встановлюється на старий iPad за 1 хвилину:** Mac роздає локальну сторінку у домашньому Wi-Fi (або публікуємо на закритий безкоштовний GitHub Pages / Cloudflare Pages) ➔ відкриваєте в Safari на iPad ➔ натискаєте **«Поділитися» ➔ «На Початковий екран» (Add to Home Screen)**.
* **Як виглядає для дитини:** На екрані iPad з'являється повноцінна іконка **«Лапо-Місія» з Тосею**. Відкривається **на весь екран без адресного рядка Safari**, працює **повністю без інтернету** (усі 89 WAV-файлів і графіка кешуються на iPad назавжди) і **ніколи не блокується через 7 днів**!
* **Сумісність зі старими iPad:** Літає на 60 FPS навіть на iPad Air 1 / mini 2 (**iOS 12+**) та iPad Air 2 / iPad 5–7 (**iPadOS 15–17**), бо Canvas 2D апаратно прискорюється через Metal/CoreAnimation.
* **Публікація в App Store у майбутньому:** За допомогою **Capacitor iOS** (`npx cap add ios`) цей самий проєкт за 10 хвилин загортається у нативний Xcode-проєкт для публікації в Apple App Store («Kids — Ages 5 & Under»).

### 🛠️ Шлях Б (Класичний нативний Apple-стек): **Native Swift (`UIKit + SpriteKit / CoreGraphics`)**
Гру створюємо в підпапці `/Users/denysch/projects/ideas/ios-native/` на чистому **Swift**.

* **Чому `UIKit + SpriteKit/CoreGraphics`, а не чистий `SwiftUI`:** Якщо на вашому iPad стоїть **iOS 12–14**, `SwiftUI Canvas` та `TimelineView` там фізично відсутні. Натомість зв'язка `UIViewController` + `CADisplayLink` / `SKScene` (`SpriteKit`) підтримує **iOS 12.0 — iPadOS 18.0** з ідеальними 60 FPS і вбудованою фізикою пружин (`UISpringTimingParameters`). *(Якщо ж на iPad стоїть **iPadOS 15+**, можна сміливо брати `SwiftUI` + `SpriteKit`).*
* **Що потрібно на старті:** Встановити `Xcode.app` із Mac App Store (~15 ГБ) та мати кабель для iPad (пам'ятаючи про 7-денний ліміт безкоштовного підпису або річний Apple Developer Program $99).

---

## 3. Інвентаризація ресурсів і коду Android v3.0 (Що вже готово на 100%)

Агенту в новому треді **не потрібно нічого вигадувати з нуля** — вся педагогіка, графіка Тосі та студійна озвучка лежать у поточному репозиторії:

### 📦 Готові асети для автоматичного перенесення
1. **Озвучка (`app/src/main/res/raw/` — 89 WAV-файлів + `confetti.json`):**
   - Студійний дует **Gemini 3.8 TTS** українською (голосні, подовжені приголосні `snd_*_loop.wav` для перетягування машинки, прямі склади, 22 слова, підказки та 5 варіантів похвали).
   - *Оптимізація для старого iPad:* на кроці 1 конвертувати копії `.wav` у `.m4a` (AAC 64 kbps Mono через системний macOS `afconvert`), але залишити `snd_*_loop.wav` у безшовному PCM `.wav`/`.caf`, щоб цикл `[М-м-м...]` не мав мікропаузи на стику! Це зменшить обсяг пам'яті з ~24 МБ до ~3.5 МБ (критично для старих iPad на 16 ГБ та кешу Safari).
2. **Векторна графіка (`app/src/main/res/drawable/` — 73 XML-файли):**
   - Оригінальний IP-безпечний маскот **Цуценя Тося** (`ic_puppy_mascot.xml`) та відкритий ретро-пікап (`ic_puppy_pickup.xml`, `ic_car_wheel.xml`).
   - 22 ілюстрації слів (`img_cat.xml`, `img_dog.xml`, `img_fish.xml`, `img_train.xml`, `img_owl.xml`, `img_poppy.xml` тощо) та UI-іконки (`ic_home.xml`, `ic_speaker.xml`, `ic_star.xml`, `ic_parent_gate.xml`, `ic_sticker_book.xml`).
   - *Як переносимо:* Android `<vector>` використовує ті самі SVG path-команди (`android:pathData`), тож невеликий скрипт `tools/export_assets_for_ios.py` за 2 секунди сконвертує всі 73 файли у чисті `.svg` (для PWA) або PDF/SVG `Assets.xcassets` (для Xcode).
3. **60 FPS процедурні сцени у Java (`app/src/main/java/com/reading/pawreading/ui/view/`):**
   - `PuppyMascotView.java`, `AdventureValleyMapView.java`, `BridgeRiverView.java`, `BalloonSkySceneView.java`, `FoilBalloonView.java`, `TrainLandscapeView.java`, `SyllableArcsView.java`, `ConfettiView.java`, `BubblePartyOverlayView.java` — написані чистими геометричними примітивами (`drawOval`, `cubicTo`, `quadTo`, `LinearGradient`) і переносяться в HTML5 Canvas або `CoreGraphics` (`CGContext`) майже рядок у рядок.

### 🧠 Мапінг архітектури Android ➔ iPad (Шлях А / Шлях Б)

| Модуль Android (`com.reading.pawreading`) | Відповідник у **Шляху А (iPad PWA)** | Відповідник у **Шляху Б (Native Swift)** |
| :--- | :--- | :--- |
| `data/LevelRepository.java` + `data/model/*` | `src/data/levelRepository.ts` (чистий JSON/TS словник) | `Data/LevelRepository.swift` (`struct` моделі) |
| `data/ProgressManager.java` | `localStorage` + `IndexedDB` бекап | `UserDefaults.standard` |
| `audio/SoundManager.java` (`AudioSequencer` + `playLoop` + `playEffectPitched`) | **Web Audio API (`AudioContext`)** з попередньо декодованими `AudioBuffer` (`buffer.duration` дає точну тривалість до мілісекунди, `playbackRate` міняє висоту тону дощечок!) | **`AVAudioEngine` / `AVAudioPlayer`** + `AVAudioSession(.playback)` (щоб звук працював навіть якщо перемикач Mute збоку старого iPad увімкнений!) |
| `ui/BaseChildActivity.java` (Child-proofing) | Fullscreen Standalone PWA + `touch-action: none` + `user-select: none` + блокування pull-to-refresh і зуму двома пальцями | `prefersStatusBarHidden = true` + `preferredScreenEdgesDeferringSystemGestures = .all` + підтримка **Guided Access (Керований доступ)** |
| `ui/util/JuicyTouchHelper.java` + `ui/view/ConfettiView.java` | Пружинний фізичний рушій `Spring2D` у `requestAnimationFrame` + 4 фонтани частинок на оверлей-Canvas | `UIViewPropertyAnimator` із `UISpringTimingParameters` + `UIImpactFeedbackGenerator` + `CAEmitterLayer` / Canvas |
| Шрифт `sans-serif-rounded` | Системний шрифт Apple **`ui-rounded` (`SF Pro Rounded Bold`)** — вбудований у iPadOS без інтернету! | `UIFontDescriptor.SystemDesign.rounded` (`SF Pro Rounded Bold`) |

---

## 4. Специфічні нюанси iPad та старих пристроїв (Обов'язковий чекліст)

1. **Пропорції екрана iPad `4:3` (1024×768 pt у Landscape / 768×1024 pt у Portrait):**
   - Старі iPad мають книжкову пропорцію `4:3`, і діти 4 років найчастіше грають на iPad у чохлі-підставці **горизонтально (Landscape)**. Усі 5 екранів робимо адаптивними для обох орієнтацій (`Landscape` + `Portrait`).
2. **Розблокування звуку на iOS та перемикач беззвучного режиму (Silent Switch):**
   - **Шлях А (Web Audio):** iOS Safari вимагає першого дотику для `audioCtx.resume()` та перевірки при поверненні з фону (`visibilitychange`).
   - **Шлях Б (Native Swift):** виставити `AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)`, щоб звук грав незалежно від бокового перемикача Mute.
3. **Захист від випадкових мультитач-жестів дитини:**
   - Фіксувати перетягування за першим `pointerId` / `UITouch`, заблокувати зум двома пальцями, свайп «назад» та виділення тексту; додати в «Батьківський куточок» підказку про **Guided Access (Керований доступ)**.
4. **Економія оперативної пам'яті (RAM Budget < 50 МБ для iPad Air 1/2 із 1–2 ГБ RAM):**
   - Спиратися на векторні SVG та процедурний Canvas-рендеринг без важких растрових атласів.
5. **Точна синхронізація черги голосу (`AudioSequencer`):**
   - Зберегти правило єдиного активного голосового потоку з природними паузами між складами, словом і похвалою.

---

## 5. Покроковий план реалізації в новому треді (7 атомарних комітів)

1. **Коміт 1 (`feat(ipad-assets-pipeline)`):** Скрипт `tools/export_assets_for_ios.py` (конвертація 73 Android VectorDrawable XML у чисті SVG/PDF та 89 WAV у оптимізований аудіопакет із безшовними лупами) + ініціалізація iPad-проєкту зі шрифтом `SF Pro Rounded` і child-proof екраном `4:3`.
2. **Коміт 2 (`feat(ipad-core-engine)`):** Портування `LevelRepository`, `ProgressManager`, `SoundManager` (`AudioSequencer` + `playLoop` + `playEffectPitched`), пружинної фізики `JuicySpring`, 4 фонтанів частинок і бонусного «Свята бульбашок».
3. **Коміт 3 (`feat(ipad-mascot-and-valley)`):** 60 FPS процедурна **Тося** (5 емоцій `IDLE`, `LISTENING`, `HAPPY`, `HINT`, `ENCOURAGING`) та головна мапа **«Казкова Долина Пригод»** зі зміною часу доби (`Ранок / День / Вечір`), метеликами та світлячками.
4. **Коміт 4 (`feat(ipad-bridge-v3)`):** Гра 1 «Місток складів» v3.0 (жабки на лататті, качечки, режими 1/2 островів, пружні дощечки зі звуком дерева, дим-нотки/сердечки з пікапа та промінь `Acoustic Fusion Beam`).
5. **Коміт 5 (`feat(ipad-balloons-v3)`):** Гра 2 «Повітряні кульки» v3.0 (3-шаровий паралакс-небосхил, монгольф'єри, 5 глянцевих 3D-фольгованих форм кульок та ефект лопання `Sparkle Puff & Float Strings`).
6. **Коміт 6 (`feat(ipad-train-and-words-v3)`):** Гра 3 «Складовий потяг» (рухомий пейзаж, кольорова пара, `Magnetic Coupler`) та Гра 4 «Склади слово» (4 раунди, 3D-магнітні літери з tilt-нахилом, складові дуги Букваря та живі сцени оживлення 22 слів).
7. **Коміт 7 (`feat(ipad-stickers-parents-offline)`):** «Альбом друзів» (22 наклейки), «Батьківський куточок» із математичним шлюзом, повне офлайн-кешування (`Service Worker` + `apple-touch-icon` для Home Screen — або фінальна збірка Xcode) та локальна роздача у Wi-Fi для миттєвого встановлення на iPad.
