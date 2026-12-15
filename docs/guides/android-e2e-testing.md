# Інструкція E2E-тестування Android на пристрої або емуляторі (`v5.11`)

Цей runbook описує автономне складання, встановлення та наскрізну перевірку **«Лапо-Місія» (`com.orbitatomlab.lapomisiya`)** на підключеному Android Virtual Device (AVD) або фізичному смартфоні/планшеті з аудитом `logcat`.

---

## 1. Підготовка, збірка та встановлення

1. **Перевірте підключений пристрій / емулятор:**
   ```bash
   adb devices
   ```
   Задайте `SERIAL=<device-id>`. Якщо емулятор щойно запустився, дочекайтеся завершення завантаження:
   ```bash
   adb -s $SERIAL wait-for-device shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 1; done'
   ```

2. **Проженіть unit/Robolectric-тести та зберіть debug APK:**
   ```bash
   ./gradlew testDebugUnitTest assembleDebug installDebug
   ```

3. **Очистіть дані застосунку й `logcat`, потім запустіть `MainActivity`:**
   ```bash
   adb -s $SERIAL logcat -c
   adb -s $SERIAL shell pm clear com.orbitatomlab.lapomisiya
   adb -s $SERIAL shell am start -n com.orbitatomlab.lapomisiya/com.reading.pawreading.ui.MainActivity
   ```
   *(Зверніть увагу: `applicationId` = `com.orbitatomlab.lapomisiya`, а Java-пакет активностей — `com.reading.pawreading.ui.*`.)*

---

## 2. Інструменти інспекції UI та взаємодії

- **Варіант A — `android` CLI (рекомендовано):**
  ```bash
  android layout --device $SERIAL --pretty
  android screen capture --device $SERIAL --annotate --output /tmp/paw_screen.png
  ```
- **Варіант B — стандартний `adb uiautomator`:**
  ```bash
  adb -s $SERIAL shell uiautomator dump /sdcard/ui.xml && adb -s $SERIAL pull /sdcard/ui.xml /tmp/ui.xml
  adb -s $SERIAL shell input tap <centerX> <centerY>
  ```
  *(Для екранів із безперервною анімацією, як-от «Повітряні кульки» або «Місток складів», краще використовувати `android layout` або `adb exec-out screencap -p > /tmp/screen.png`.)*

---

## 3. Функціональний E2E-набір (7 сценаріїв)

### Сценарій 1: Головна мапа — Казкова Долина Пригод (`MainActivity`)
- Перевірити видимі елементи:
  - `id/btnParentGate`, `id/ivMascotBadge`, `id/tvAppTitle` (`Лапо-Місія`), `id/pillTimeOfDay`, `id/tvMenuStars` (`"0"`).
  - 5 станцій: `id/cardSyllables`, `id/cardBalloons`, `id/cardTrain`, `id/cardWords`, `id/cardStickerBook` (`id/tvMenuStickers` == `"0 / 60"`).
  - На дитячому HUD **немає** dev-бейджа версії та зовнішніх посилань.
- Натиснути `id/ivMascotBadge` і `id/pillTimeOfDay` — перевірити відсутність крашів і зміну часу доби.
- Перевірити поворот екрана (portrait ↔ landscape) — HUD не перекривається вирізом камери (`WindowInsetsCompat`).

### Сценарій 2: «Місток складів» (`SyllableBridgeActivity`)
1. Відкрити `id/cardSyllables`.
2. Перевірити режим `1 • Місток` (`id/pillBridgeMode1`, `id/pillBridgeMode2`, `id/tvCarLetter` == `"М"`, `id/tvTargetLetter` == `"А"`).
3. Натиснути `id/ivPuppyHelper` — перевірити м'яку підказку без накладання звуків.
4. Протягнути `id/carView` до `id/targetIslandView` (`adb shell input swipe <carX> <carY> <islandX> <islandY> 900`).
5. Перевірити переможний стан: `id/mergeResultBanner` видимий (`"МА!"` / `"МАК"`), `id/btnReplay` + `id/btnNextSyllable` активні, `id/tvStars` == `"1"`.
6. Перейти до наступного завдання (`id/btnNextSyllable`), перемкнути на `id/pillBridgeMode2` (`2 • Острови`), перевірити відскік на хибний острів без нарахування зірки, повернутися через `id/btnHome`.

### Сценарій 3: «Склади слово» (`WordBuilderActivity`)
1. Відкрити `id/cardWords`.
2. Перевірити перше слово Раунду 1 (`КІТ`): `id/tvCharacterBadge` == `"?"`, у `id/lettersPoolContainer` доступні літери слова й дистрактор.
3. Двічі натиснути зайву літеру — перевірити м'яку реакцію та золоту підказку на потрібній плитці.
4. Натиснути по черзі `"К"`, `"І"`, `"Т"` (пауза ~300 мс).
5. Перевірити оживлення слова: `id/tvCharacterBadge` == `"КІТ!"`, `id/tvStars` == `"2"`, кнопка `id/btnNextWord` видима. Повернутися через `id/btnHome`.

### Сценарій 4: «Складовий потяг» (`SyllableTrainActivity`)
1. Відкрити `id/cardTrain`.
2. Перевірити перший склад на локомотиві (`id/tvLocomotiveSyllable`), порожній слот вагончика (`"?"`) і 3 варіанти в `id/wagonsPoolContainer`.
3. Натиснути правильний вагончик — перевірити послідовне озвучення, появу слова в `id/tvCharacterBadge`, `id/tvStars` == `"3"` та кнопку `id/btnNextTrain`.
4. Повернутися через `id/btnHome`.

### Сценарій 5: «Повітряні кульки» (`BalloonPopActivity`) та «Свято бульбашок»
1. Відкрити `id/cardBalloons`, зачекати ~1.2 с появи кульок у `id/balloonsStage`.
2. Лопнути цільову кульку Раунду 1 (`id/tvStars` == `"4"`), потім Раунду 2 (`id/tvStars` == `"5"`).
3. На 5-й зірці перевірити появу `id/bubblePartyView`, лопнути кілька бульбашок, дочекатися автозакриття (~5.5 с) та повернутися через `id/btnHome`.

### Сценарій 6: «Альбом друзів» (`StickerBookActivity`)
1. На `MainActivity` перевірити `id/tvMenuStickers` == `"2 / 60"` та `id/tvMenuStars` == `"5"`.
2. Відкрити `id/cardStickerBook`, перевірити `id/tvStickerCount` == `"2 / 60"`, м'який ч/б силует на закритих картках та повні назви на відкритих.
3. Натиснути на відкриту картку — перевірити анімацію й озвучення без помилок. Повернутися через `id/btnHome`.

### Сценарій 7: Посилений Батьківський шлюз та кабінет (`AdultMathGateDialog` + `ParentDashboardActivity`)
1. На `MainActivity` натиснути `id/btnParentGate`.
2. Перевірити `AdultMathGateDialog`: дорослий приклад (множення `a × b = ?` або двозначне додавання `a + b = ?`) та цифрова клавіатура `0–9`, `⌫`, `OK`.
3. Ввести **хибне** число → `OK`: діалог **не** відкриває кабінет і генерує **новий** приклад.
4. Обчислити й ввести **правильну** відповідь → `OK` — відкривається `ParentDashboardActivity`.
5. Перевірити в `ParentDashboardActivity`:
   - відображення версії застосунку (`BuildConfig.VERSION_NAME`),
   - списки `id/tvMasteredList` і `id/tvPracticeList`,
   - перемикачі раундів, кнопку Mute/Unmute, секцію «Сімейні фото» (системний Photo Picker без `READ_EXTERNAL_STORAGE`),
   - 4 зовнішні посилання (`/privacy`, `/support`, `mailto:apps@orbitatomlab.com`, `orbitatomlab.com`) доступні **лише тут**.
6. Повернути екран у landscape/portrait усередині шлюзу й кабінету — перевірити відсутність `WindowLeaked`.

---

## 4. Аудит `logcat` (обов'язковий критерій проходження)

```bash
adb -s $SERIAL logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|WindowLeaked|pawreading|lapomisiya" | tail -n 80
```

**Критерії успіху:**
- **0** `FATAL EXCEPTION`, `AndroidRuntime` або `WindowLeaked`.
- **0** `Resources$NotFoundException` (усі шрифти — офлайн `sans-serif-rounded`).
- **0** помилок `SoundPool` (`sample 0 not READY` або відсутніх WAV).
- Коректна робота в portrait, landscape і на планшетах (`sw600dp`), включно з `displayCutout`.
