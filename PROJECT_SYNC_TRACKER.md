# 🔄 Трекер синхронізації платформ «Лапо-Місія» v3.0 (Android ↔ iPadOS)

Цей файл — **єдиний центр відстеження прогресу (Single Source of Truth)** для паралельної розробки Android-версії (`app/`) та iOS/iPadOS-версії (`ipad-app/`), щоб обидва додатки завжди залишалися на 100% синхронізованими за дизайном, механіками, графікою та словниковим запасом.

---

## 📊 1. Зведений статус платформ (Поточний стан: **v3.0 Візуал і Механіки = 100% Sync**)

| Модуль / Функціонал | Спільні ресурси (`shared-assets/`) | Android (`app/` — Java) | iOS / iPadOS (`ipad-app/` — TS 120Hz PWA) | Статус синхронізації |
| :--- | :--- | :--- | :--- | :--- |
| **Маскот «Цуценя Тося» (IP-Safe Варіант 1)** | `svg/ic_puppy_mascot.svg`, `svg/ic_puppy_pickup.svg` | [PuppyMascotView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/PuppyMascotView.java) + `ic_puppy_*.xml` | [PuppyMascotCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/PuppyMascotCanvas.ts) | ✅ **Синхронізовано** |
| **Пружинна фізика (Squash & Stretch)** | — | [JuicyTouchHelper.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/util/JuicyTouchHelper.java) | [JuicySpring.ts](file:///Users/denysch/projects/ideas/ipad-app/src/engine/JuicySpring.ts) | ✅ **Синхронізовано** |
| **4 тематичні фонтани частинок + Бульбашки** | — | [ConfettiView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/ConfettiView.java), [BubblePartyOverlayView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/BubblePartyOverlayView.java) | [ConfettiOverlay.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/ConfettiOverlay.ts), [BubblePartyOverlay.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/BubblePartyOverlay.ts) | ✅ **Синхронізовано** |
| **Головна мапа «Казкова Долина Пригод»** | Іконки станцій у `svg/` | [MainActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/MainActivity.java), [AdventureValleyMapView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/AdventureValleyMapView.java) | [ValleyHomeScreen.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/ValleyHomeScreen.ts), [AdventureValleyCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/AdventureValleyCanvas.ts) | ✅ **Синхронізовано** |
| **Гра 1: «Місток складів» v3.0** *(8 завдань, 2 режими, жабки, качечки, дощечки, дим-нотки, Fusion Beam)* | `res/raw/snd_*_loop.wav`, `svg/img_*.svg` | [SyllableBridgeActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/SyllableBridgeActivity.java), [BridgeRiverView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/BridgeRiverView.java) | [SyllableBridgeScreen.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/SyllableBridgeScreen.ts), [BridgeRiverCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/BridgeRiverCanvas.ts) | ✅ **Синхронізовано** |
| **Гра 2: «Повітряні кульки» v3.0** *(10 завдань, 5 3D-фольгованих форм, 3 шари паралаксу, Sparkle Puff + стрічки)* | `res/raw/snd_*.wav`, `word_*.wav` | [BalloonPopActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/BalloonPopActivity.java), [BalloonSkySceneView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/BalloonSkySceneView.java), [FoilBalloonView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/FoilBalloonView.java) | [BalloonPopScreen.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/BalloonPopScreen.ts), [BalloonSkyCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/BalloonSkyCanvas.ts), [FoilBalloonCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/FoilBalloonCanvas.ts) | ✅ **Синхронізовано** |
| **Гра 3: «Складовий потяг» v3.0** *(11 завдань, паралакс-пейзаж, кольорова пара, Magnetic Coupler)* | `svg/img_train.svg`, `svg/ic_railway_track.svg` | [SyllableTrainActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/SyllableTrainActivity.java), [TrainLandscapeView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/TrainLandscapeView.java) | [SyllableTrainScreen.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/SyllableTrainScreen.ts), [TrainLandscapeCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/TrainLandscapeCanvas.ts) | ✅ **Синхронізовано** |
| **Гра 4: «Склади слово» v3.0** *(22 слова, 4 раунди, 3D-плитки з tilt, дуги Букваря, живі сценки)* | 22 `svg/img_*.svg` + 22 `word_*.wav` | [WordBuilderActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/WordBuilderActivity.java), [SyllableArcsView.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/view/SyllableArcsView.java) | [WordBuilderScreen.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/WordBuilderScreen.ts), [SyllableArcsCanvas.ts](file:///Users/denysch/projects/ideas/ipad-app/src/views/SyllableArcsCanvas.ts) | ✅ **Синхронізовано** |
| **Альбом друзів (22 наклейки)** | `svg/ic_sticker_book.svg` + 22 `img_*.svg` | [StickerBookActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/StickerBookActivity.java) | [StickerBookScreen.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/StickerBookScreen.ts) | ✅ **Синхронізовано** |
| **Батьківський куточок (мат-шлюз `a+b=?`, статистика, раунди)** | `svg/ic_parent_gate.svg` | [ParentDashboardActivity.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/ui/ParentDashboardActivity.java) | [ParentDashboardModal.ts](file:///Users/denysch/projects/ideas/ipad-app/src/screens/ParentDashboardModal.ts) *(+ кнопки HTTPS-налаштування iPad)* | ✅ **Синхронізовано** |
| **Аудіо-рушій та секвенсер без накладань** | **89 WAV** у `shared-assets/res/raw/` | [SoundManager.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/audio/SoundManager.java) (`SoundPool`) | [SoundManager.ts](file:///Users/denysch/projects/ideas/ipad-app/src/audio/SoundManager.ts) (`Web Audio API` + `.m4a`/`.wav`) | ✅ **Синхронізовано** |
| **Репозиторій завдань та Збереження прогресу** | — | [LevelRepository.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/data/LevelRepository.java), [ProgressManager.java](file:///Users/denysch/projects/ideas/app/src/main/java/com/reading/pawreading/data/ProgressManager.java) (`SharedPreferences`) | [LevelRepository.ts](file:///Users/denysch/projects/ideas/ipad-app/src/data/LevelRepository.ts), [ProgressManager.ts](file:///Users/denysch/projects/ideas/ipad-app/src/data/ProgressManager.ts) (`localStorage`) | ✅ **Синхронізовано** |

---

## 🎯 2. Беклог наступних робіт (Частина 3 плану — Розширення контенту)

Ось чекліст того, над чим працюємо далі за планом [DESIGN_AND_CONTENT_PLAN_V3.md](file:///Users/denysch/projects/ideas/DESIGN_AND_CONTENT_PLAN_V3.md). Кожен пункт має **3 прапорці** (`Спільні асети`, `Android`, `iPadOS`), щоб нічого не розійшлося:

### Етап C1. Розширення словника до 5 тематичних світів (40 слів замість 22)
*Категорії: 🐾 Тваринки та птахи • 🍎 Смакота та дім • 🌲 Природа та ліс • 🚂 Транспорт та подорожі • 👨‍👩‍👧 Родина та друзі*
- [ ] **Спільні асети (`shared-assets/`):** намалювати нові векторні ілюстрації `svg/img_*.svg` та згенерувати озвучку `res/raw/word_*.wav` (дует Gemini 3.8 TTS «Тато + Мама»).
- [ ] **Android (`app/`):** оновити `LevelRepository.java`, селектор категорій у `WordBuilderActivity` / `StickerBookActivity`.
- [ ] **iPadOS (`ipad-app/`):** запустити `export_assets_for_ios.py`, оновити `LevelRepository.ts`, `WordBuilderScreen.ts` та `StickerBookScreen.ts`.

### Етап C2. Короткі рими / чистомовки після прочитання слова
*Наприклад: «Ма-ма-ма — ось зима!», «Ко-ко-ко — тепле молоко!»*
- [ ] **Спільні асети (`shared-assets/`):** згенерувати аудіофайли чистомовок `res/raw/rhyme_*.wav`.
- [ ] **Android (`app/`):** додати крок чистомовки у фінальну послідовність `SoundManager` в `WordBuilderActivity` / `SyllableBridgeActivity`.
- [ ] **iPadOS (`ipad-app/`):** додати відповідний крок у `WordBuilderScreen.ts` / `SyllableBridgeScreen.ts`.

### Етап C3. Режим «Сім'ї слів» (`Word Families`: `МАК ➔ РАК ➔ БАК`)
- [ ] **Спільні асети (`shared-assets/`):** ілюстрації та озвучка для пар/трійок слів-рим (`РАК`, `БАК`, `СОМ`, `СІМ` тощо).
- [ ] **Android (`app/`):** режим заміни першої приголосної у `WordBuilderActivity.java`.
- [ ] **iPadOS (`ipad-app/`):** режим заміни першої приголосної у `WordBuilderScreen.ts`.

### Етап C4. М'який знак (`Ь`) та апостроф (`'`) із візуальною пір'їнкою
*Слова: `КІНЬ`, `РИСЬ`, `СІЛЬ`, `ДЕНЬ`, `М'ЯЧ`, `П'ЯТЬ`*
- [ ] **Спільні асети (`shared-assets/`):** озвучка пом'якшених фонем + ілюстрації нових слів та `ic_feather_soft.svg`.
- [ ] **Android (`app/`):** підтримка `Ь` у `LevelRepository.java`, `SyllableArcsView.java` та візуальна плитка з пір'їнкою.
- [ ] **iPadOS (`ipad-app/`):** підтримка `Ь` у `LevelRepository.ts`, `SyllableArcsCanvas.ts` та `WordBuilderScreen.ts`.

### Етап C5. Щоденна «Пригода дня» зі скринькою сюрпризів
- [ ] **Спільні асети (`shared-assets/`):** `svg/ic_treasure_chest.svg` + вітальна фраза Тосі `prompt_daily_quest.wav`.
- [ ] **Android (`app/`):** віджет «Пригода дня» на мапі `MainActivity` + збереження дати у `ProgressManager.java`.
- [ ] **iPadOS (`ipad-app/`):** віджет «Пригода дня» у `ValleyHomeScreen.ts` + збереження дати у `ProgressManager.ts`.

---

## 🛠️ 3. Золоте правило синхронізації (Як додавати будь-яку фічу чи слово)

Щоб проєкти Android та iPad завжди залишалися єдиним цілим, під час будь-якої нової задачі дотримуємося **4-крокового конвеєра**:

1. **Спочатку оновлюємо `shared-assets/` (ніколи не кладемо сирі звуки тільки в одну платформу):**
   - Нові `.wav` кладемо у `shared-assets/res/raw/` *(Android `app/build.gradle` підхоплює цю папку напряму!)*.
   - Нові ілюстрації кладемо у `shared-assets/svg/` і запускаємо синхронізацію в обидва боки:
     ```bash
     python3 tools/export_assets_for_ios.py --sync-svg-to-android
     python3 tools/export_assets_for_ios.py
     ```
2. **Синхронно оновлюємо код обох платформ за таблицею відповідності вище:**
   - Спочатку логіку даних (`LevelRepository.java` + `LevelRepository.ts`), потім UI-екран (`*Activity.java` + `*Screen.ts`).
3. **Перевіряємо обидві збірки перед комітом:**
   - **iPad PWA:** `python3 tools/build_ipad_pwa.py` (оновлює `ipad-app/dist` і прекеш офлайн `Service Worker`).
   - **Android APK:** Gradle `assembleDebug`.
4. **Оновлюємо галочки `[x]` у цьому файлі (`PROJECT_SYNC_TRACKER.md`)** в одному коміті зі змінами!

---

## 📂 4. Карта всіх ключових документів репозиторію

- **[PROJECT_SYNC_TRACKER.md](file:///Users/denysch/projects/ideas/PROJECT_SYNC_TRACKER.md)** — *(цей файл)* головний дашборд синхронізації Android ↔ iPadOS та беклог задач.
- **[DESIGN_AND_CONTENT_PLAN_V3.md](file:///Users/denysch/projects/ideas/DESIGN_AND_CONTENT_PLAN_V3.md)** — план дизайну v3.0 (Цуценя Тося) та 5 напрямків розширення контенту.
- **[IOS_IPAD_ADAPTATION_PLAN.md](file:///Users/denysch/projects/ideas/IOS_IPAD_ADAPTATION_PLAN.md)** — архітектура адаптації під iPad Pro 10.5" (iPadOS 17, 120Hz ProMotion).
- **[ipad-app/README_IPAD_INSTALL.md](file:///Users/denysch/projects/ideas/ipad-app/README_IPAD_INSTALL.md)** — інструкція запуску локального HTTPS-сервера та встановлення офлайн-гри на iPad.
- **[.android_studio_context.md](file:///Users/denysch/projects/ideas/.android_studio_context.md)** — технічний контекст проєкту для AI-агентів.
- **[AGENT_DEVICE_TEST_GUIDE.md](file:///Users/denysch/projects/ideas/AGENT_DEVICE_TEST_GUIDE.md)** — сценарії автоматизованого E2E-тестування Android-версії.
