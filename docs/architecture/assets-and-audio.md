# Спільні асети, навчальна програма та аудіо-конвеєр (`shared-assets/`)

Усі спільні ресурси для **Android (`app/`)** та **Web / iPadOS (`ipad-app/`)** зберігаються за принципом **Single Source of Truth (SSOT)** у каталозі `shared-assets/`. Це унеможливлює розсинхронізацію платформ і конфлікти Android AAPT2 (`Duplicate resources`).

---

## 1. Структура `shared-assets/`

```text
shared-assets/
├── content/
│   └── curriculum.json      # Єдине джерело навчальної програми (фонеми, склади, раунди, 60 слів, завдання 4 ігор)
├── res/
│   └── raw/
│       └── *.wav            # Єдине джерело WAV-аудіо (16-bit Mono 24kHz PCM, підхоплюється Android напряму через Gradle sourceSets)
├── web-audio/
│   ├── *.m4a / *.wav        # Готові вебкліпи (AAC M4A + безшовні WAV-лупи) для Linux CI / Cloudflare Pages без macOS afconvert
│   └── audio-manifest.json  # Плаский маніфест аудіоресурсів для Web / iPadOS
├── svg/
│   └── *.svg                # Канонічні векторні ілюстрації (ic_*, img_*, адаптивна іконка Тосі)
└── icons/
    └── *.png                # Іконки бренду Цуценяти Тосі (167×167, 180×180, 192×192, 512×512)
```

> **Критичне правило Android (`AGENTS.md` Rule 1):**
> - **НІКОЛИ** не копіюйте `.wav` або `.ogg` у `app/src/main/res/raw/` — `app/build.gradle` уже монтує `../shared-assets/res` у `sourceSets.main.res.srcDirs`.
> - У `app/src/main/res/drawable/` допускається лише **один файл на кожну основу імені** (ніколи не залишайте `img_foo.xml` і `img_foo.png` одночасно).

---

## 2. Навчальна програма (`curriculum.json`)

Єдиний файл опису всього навчального контенту — [`shared-assets/content/curriculum.json`](../../shared-assets/content/curriculum.json). Поточний обсяг програми (`v5.11`):
- **Голосні:** 8
- **Фонеми літер:** 28 (кожна літера у слові та дистракторі має власну чисту фонему без фолбеку на `snd_pop`)
- **Склади:** 59
- **Завдання ігор:** 16 («Місток складів»), 26 («Повітряні кульки»), 25 («Складовий потяг»), 60 слів у 5 раундах / 4 тематиках («Склади слово» + «Альбом друзів»)

### Як змінювати слова, склади чи завдання

1. Відредагуйте `shared-assets/content/curriculum.json`.
2. Додайте необхідні `.wav` у `shared-assets/res/raw/` та `.svg` у `shared-assets/svg/`.
3. Запустіть генератор і пед-валідатор:
   ```bash
   python3 tools/sync_curriculum.py
   ```
   Скрипт перевірить 100% покриття фонем, аудіо й SVG та автоматично перегенерує обидва файли:
   - `app/src/main/java/com/reading/pawreading/data/LevelRepository.java`
   - `ipad-app/src/data/LevelRepository.ts`
   *(Не редагуйте `LevelRepository.*` вручну — зміни будуть перезаписані; у CI працює `python3 tools/sync_curriculum.py --check`.)*

---

## 3. Конвеєр озвучення (Audio Pipeline)

### Педагогічні вимоги до звуків
- **Чисті фонеми (`snd_<letter>.wav`):** короткий чистий звук літери (`[м]`, `[с]`, `[к]`), без шкільної назви (*«ем»*, *«ес»*, *«ка»*).
- **Протяжні лупи (`snd_<consonant>_loop.wav`):** безшовні зациклені звуки для «Містка складів» (`м-м-м…`, `с-с-с…`), зберігаються у PCM `.wav` і на Web, щоб уникнути паузи AAC на стику циклу.
- **Злиті склади (`snd_<syllable>.wav`):** чітке й радісне вимовляння складу (`МА!`, `БА!`, `РИ!`).
- **Слова (`word_<id>.wav`):** чітка артикуляція кожного слова з `curriculum.json`.
- **Голосові підказки та варіативна похвала (`prompt_*.wav`, `praise_*.wav`):** дует Gemini TTS (`24kHz 16-bit mono WAV`, 44-байтний стандартний RIFF-заголовок, який читає `AudioSequencer` у `SoundManager.java`).
- **Системні SFX (`snd_pop.wav`, `snd_snap.wav`, `snd_wrong.wav`, `snd_success.wav`):** процедурно згенеровані короткі ефекти.

### Оновлення веб-аудіо після зміни `.wav`

Після додавання або зміни будь-якого `.wav` у `shared-assets/res/raw/` запустіть на macOS:

```bash
python3 tools/export_assets_for_ios.py
```

Скрипт:
1. Конвертує нові/змінені голосові `.wav` у компактні `.m4a` (`AAC 96 kbps`) та залишає `snd_*_loop.wav` безшовними `.wav` у `shared-assets/web-audio/`.
2. Оновлює `shared-assets/web-audio/audio-manifest.json`.
3. Копіює готові ресурси до `ipad-app/public/assets/` (у `.gitignore`).

На Linux-раннері (Cloudflare Pages) той самий `export_assets_for_ios.py` не викликає macOS `/usr/bin/afconvert`, а просто копіює попередньо підготовлені файли з `shared-assets/web-audio/` за ~1 секунду.

> **Комерційний аудит озвучення:** статус ліцензійної перевірки TTS-кліпів відстежується у [docs/release/launch-roadmap.md](../release/launch-roadmap.md) (пункт `0.2`).

---

## 4. Конвеєр векторної графіки (`shared-assets/svg/`)

Усі канонічні ілюстрації (`ic_*.svg`, `img_*.svg`) живуть у `shared-assets/svg/`.

### Правила сумісності з Android `VectorDrawable`
- Використовуйте елементи `<path>` із явними hex-кольорами (`#RRGGBB`) та стандартними атрибутами `fill` / `stroke`.
- Уникайте `<circle>`, `<ellipse>`, `<filter>` і `url(#...)` paint servers, якщо ілюстрація синхронізується у `VectorDrawable` `.xml`.
- Синхронізація на обидві платформи:
  ```bash
  python3 tools/export_assets_for_ios.py --sync-svg-to-android
  python3 tools/export_assets_for_ios.py
  ```

### Обов'язкова перевірка цілісності

```bash
python3 tools/verify_android_resources.py
python3 tools/verify_cross_platform_parity.py
python3 tools/qa_verify_all.py --require-tsc
```
