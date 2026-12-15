# Паритет платформ «Лапо-Місія» (`Android` ↔ `Web / iPadOS`)

Цей документ фіксує поточний стан паритету між **Android (`app/`, Java 17)** та **Web / iPadOS (`ipad-app/`, TypeScript + Vite)** і правила синхронного внесення змін.

> **Актуальний стан (`v5.11` / `versionCode 38`):** 60 слів (5 раундів, 4 тематики), 16 завдань «Містка складів», 26 «Повітряних кульок», 25 «Складового потяга», 170 WAV (`shared-assets/res/raw/`), 118 SVG (`shared-assets/svg/`).

---

## 1. Зведена матриця паритету

| Модуль / Функціонал | Спільні ресурси (`shared-assets/`) | Android (`app/`) | Web / iPadOS (`ipad-app/`) | Статус |
|---|---|---|---|---|
| **Навчальна програма (SSOT)** | `content/curriculum.json` (`tools/sync_curriculum.py`) | `data/LevelRepository.java` | `data/LevelRepository.ts` | ✅ Повний паритет |
| **Маскот «Цуценя Тося» (IP-Safe)** | `svg/ic_puppy_mascot.svg`, `svg/ic_puppy_pickup.svg` | `ui/view/PuppyMascotView.java` | `views/PuppyMascotCanvas.ts` | ✅ Повний паритет |
| **Пружинна фізика + частинки + бульбашки** | — | `ui/util/JuicyTouchHelper.java`, `ConfettiView.java`, `JuicyParticleOverlayView.java`, `BubblePartyOverlayView.java` | `engine/JuicySpring.ts`, `views/ConfettiOverlay.ts`, `views/BubblePartyOverlay.ts` | ✅ Повний паритет |
| **Головна мапа «Казкова Долина Пригод»** | Іконки станцій у `svg/` | `ui/MainActivity.java`, `AdventureValleyMapView.java` | `screens/ValleyHomeScreen.ts`, `AdventureValleyCanvas.ts` | ✅ Повний паритет |
| **Гра 1: «Місток складів»** *(16 завдань, 2 режими)* | `res/raw/snd_*_loop.wav`, `svg/img_*.svg` | `ui/SyllableBridgeActivity.java`, `BridgeRiverView.java` | `screens/SyllableBridgeScreen.ts`, `BridgeRiverCanvas.ts` | ✅ Повний паритет |
| **Гра 2: «Повітряні кульки»** *(26 завдань, 5 3D-форм)* | `res/raw/snd_*.wav`, `word_*.wav` | `ui/BalloonPopActivity.java`, `BalloonSkySceneView.java`, `FoilBalloonView.java` | `screens/BalloonPopScreen.ts`, `BalloonSkyCanvas.ts`, `FoilBalloonCanvas.ts` | ✅ Повний паритет |
| **Гра 3: «Складовий потяг»** *(25 завдань)* | `svg/img_train.svg`, `ic_railway_track.svg` | `ui/SyllableTrainActivity.java`, `TrainLandscapeView.java` | `screens/SyllableTrainScreen.ts`, `TrainLandscapeCanvas.ts` | ✅ Повний паритет |
| **Гра 4: «Склади слово»** *(60 слів, 5 раундів, дуги Букваря)* | 60 `svg/img_*.svg` + 60 `word_*.wav` | `ui/WordBuilderActivity.java`, `SyllableArcsView.java` | `screens/WordBuilderScreen.ts`, `SyllableArcsCanvas.ts` | ⚠️ Невелика різниця *(див. §2)* |
| **Альбом друзів** *(60 наліпок, м'який силует)* | `svg/ic_sticker_book.svg` + 60 `img_*.svg` | `ui/StickerBookActivity.java` | `screens/StickerBookScreen.ts` | ✅ Повний паритет |
| **Посилений Батьківський шлюз** *(доросла арифметика + numpad)* | — | `ui/AdultMathGateDialog.java` | `screens/ParentDashboardModal.ts` | ✅ Повний паритет |
| **Батьківський куточок + «Сімейні фото» + Mute + посилання** | `svg/ic_parent_gate.svg` | `ui/ParentDashboardActivity.java`, `data/FamilyPhotoStore.java` (Photo Picker) | `screens/ParentDashboardModal.ts`, `views/FamilyPhotosSection.ts`, `data/FamilyPhotoStore.ts` | ✅ Повний паритет |
| **Аудіо-рушій і секвенсер без накладань + Mute/Focus** | 170 WAV у `res/raw/` + `web-audio/` | `audio/SoundManager.java` (`SoundPool` + `AudioFocusRequest`) | `audio/SoundManager.ts` + `AudioPreloadQueue.ts` (`Web Audio API`) | ✅ Повний паритет |
| **Збереження прогресу** | — | `data/ProgressManager.java` (`SharedPreferences`) | `data/ProgressManager.ts` (`localStorage`) | ✅ Повний паритет |
| **Адаптивність (телефони + планшети, Portrait + Landscape)** | — | `AdaptiveLayoutHelper.java`, `layout-land/`, `layout-sw600dp/`, `WindowInsetsCompat` | `styles/responsive.css`, адаптивний `viewBox` | ✅ Повний паритет |

---

## 2. Відомі точкові розбіжності (у беклозі)

- **Android `WordBuilderActivity` / `StickerBookActivity`:** підключити індивідуальні анімації `WordTask.getRevivalAnim()` (див. [docs/release/launch-roadmap.md](../release/launch-roadmap.md) §4.1).
- **Android `onSaveInstanceState`:** збереження поточного раунду/індексу при повороті в 5 ігрових Activity (див. [docs/qa/testing-and-coverage.md](../qa/testing-and-coverage.md), P1 #9).
- **Web доступність:** `prefers-reduced-motion`, клавіша `Escape` та focus-trap у модалках (див. [docs/release/launch-roadmap.md](../release/launch-roadmap.md) §4.1).

---

## 3. Конвеєр синхронного додавання фіч та контенту

1. **Оновіть SSOT у `shared-assets/`:**
   - Нові слова/завдання → `shared-assets/content/curriculum.json` + `python3 tools/sync_curriculum.py`.
   - Нові звуки → `shared-assets/res/raw/*.wav` (ніколи не в `app/src/main/res/raw/`).
   - Нові ілюстрації → `shared-assets/svg/*.svg`, потім:
     ```bash
     python3 tools/export_assets_for_ios.py --sync-svg-to-android
     python3 tools/export_assets_for_ios.py
     ```
2. **Синхронно оновіть логіку обох платформ** згідно з таблицею вище (і 4-рівневою моделлю).
3. **Підніміть версію в усіх 5 місцях** (`AGENTS.md` Rule 3), якщо зміна видима користувачу.
4. **Пройдіть повну перевірку перед комітом:**
   ```bash
   python3 tools/qa_verify_all.py --require-tsc
   ./gradlew testDebugUnitTest   # коли змінювався Android-код
   ```
