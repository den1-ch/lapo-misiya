# Agent On-Device Testing Instructions — «Лапо-Місія» (PawReading v2.0)

Use this runbook to autonomously build, install, launch, and verify **PawReading (`com.reading.pawreading`)** on a connected Android Virtual Device (AVD) or physical phone, while monitoring `logcat` for crashes or audio/resource errors.

---

## 1. Pre-Flight & Build / Install

1. **Check connected device / emulator:**
   ```bash
   adb devices
   ```
   - Ensure at least one device shows `device` (not `offline` or `unauthorized`). Set `SERIAL=<device-id>`.
   - Wait until boot completes if an emulator just started:
     ```bash
     adb -s $SERIAL wait-for-device shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 1; done'
     ```

2. **Clear app data (clean baseline) & clear Logcat:**
   ```bash
   adb -s $SERIAL logcat -c
   ```

3. **Build & install debug APK:**
   ```bash
   ./gradlew assembleDebug installDebug
   ```
   *(If running inside Android Studio Agent View, you can also trigger Gradle build/install directly or use `./gradlew installDebug`.)*

4. **Reset app state for deterministic testing & launch `MainActivity`:**
   ```bash
   adb -s $SERIAL shell pm clear com.reading.pawreading
   adb -s $SERIAL shell am start -n com.reading.pawreading/.ui.MainActivity
   ```

---

## 2. How to Inspect UI & Interact (Agent Tooling)

Depending on your environment, use **one** of these inspection methods before each action:

- **Option A — `android` CLI (Antigravity / Android CLI plugin):**
  ```bash
  android layout --device $SERIAL --pretty
  android screen capture --device $SERIAL --annotate --output /tmp/paw_screen.png
  ```
- **Option B — Standard `adb` UI Automator dump (works everywhere, including Android Studio terminal):**
  ```bash
  adb -s $SERIAL shell uiautomator dump /sdcard/ui.xml && adb -s $SERIAL pull /sdcard/ui.xml /tmp/ui.xml
  ```
  Read `/tmp/ui.xml` to get exact `resource-id`, `text`, and `bounds="[x1,y1][x2,y2]"`, then tap the center `((x1+x2)/2, (y1+y2)/2)`:
  ```bash
  adb -s $SERIAL shell input tap <centerX> <centerY>
  ```
  *(Note: For moving views like floating balloons in `BalloonPopActivity`, take a screenshot `adb -s $SERIAL exec-out screencap -p > /tmp/screen.png` or tap based on visual lane coordinates if `uiautomator dump` waits for idle animations.)*

---

## 3. End-to-End Functional Test Suite (7 Scenarios)

### Test 1: Home Hub (`MainActivity`)
- **Verify visible elements:**
  - `com.reading.pawreading:id/btnParentGate` (top-left lock button)
  - `com.reading.pawreading:id/ivMascotBadge` + title `Лапо-Місія`
  - `com.reading.pawreading:id/tvMenuStars` == `"0"`
  - 5 Adventure Cards (scroll down slightly if on a small `<700dp` screen):
    1. `id/cardSyllables` (`Місток складів`)
    2. `id/cardBalloons` (`Повітряні кульки`)
    3. `id/cardTrain` (`Складовий потяг`)
    4. `id/cardWords` (`Склади слово`)
    5. `id/cardStickerBook` (`Альбом друзів`, with `id/tvMenuStickers` == `"0 / 22"`)
- **Action:** Tap `id/ivMascotBadge` once and verify no crash occurs (plays random Ukrainian praise audio).

---

### Test 2: Mechanic 1 — Scenic Syllable Bridge (`SyllableBridgeActivity` v2.5)
1. Tap `id/cardSyllables` on `MainActivity`.
2. **Verify initial state (Mode 1 `1 • Місток`, Task 1 = `М` + `А` -> `МА` / `МАК`):**
   - `id/pillBridgeMode1` and `id/pillBridgeMode2` are visible (`id/bridgeRiverView` renders animated river & wooden bridge planks; use `android layout` or `screencap` if `uiautomator dump` waits on continuous river animation).
   - `id/tvCarLetter` == `"М"` (blue consonant cube inside pickup truck bed)
   - `id/tvTargetLetter` == `"А"` (coral-red vowel dock on island)
   - `id/ivPuppyHelper` is visible.
3. **Test Smart Hint:** Tap `id/ivPuppyHelper` or wait 6.5 seconds — verify pickup truck gently nudges right without crashing and sequential audio plays without overlapping.
4. **Test Drag-to-Merge (Mode 1):**
   - Read bounds of `id/carView` `(carX, carY)` and `id/targetIslandView` `(islandX, islandY)`.
   - Drag the pickup truck onto the vowel island smoothly:
     ```bash
     adb -s $SERIAL shell input swipe <carX> <carY> <islandX> <islandY> 900
     ```
5. **Verify In-World Win State (No fullscreen dark scrim!):**
   - `id/mergeResultBanner` becomes visible in the sky (`id/tvWinSyllable` == `"МА!"`, `id/tvMergedWordLabel` contains `"МАК"`).
   - `id/bottomActionRow` (`id/btnReplay` + `id/btnNextSyllable`) becomes visible.
   - `id/tvStars` increments to `"1"`, and audio plays sequentially with pauses (`"МА!"` -> pause -> `"МАК!"` -> pause -> chime -> pause -> praise).
6. **Test Mode 2 (`2 • Острови` — 2-Island Vowel Fork):**
   - Tap `id/btnNextSyllable` (`Далі! 🚀`) to load Task 2 (`id/tvCarLetter` == `"Б"`, `id/tvTargetLetter` == `"А"`).
   - Tap `id/pillBridgeMode2` (`2 • Острови`) — verify both `id/targetIslandView` (`"А"`) and `id/secondIslandView` (`"У"`) are visible on the upper/lower islands!
   - Swipe `id/carView` to `id/secondIslandView` first — verify gentle bounce back to start and sequential audio reminder without adding a star.
   - Tap `id/btnHome` to return to `MainActivity` (keeping star count at `"1"` for the remaining tests).

---

### Test 3: Mechanic 2 — Word Builder (`WordBuilderActivity`)
1. Tap `id/cardWords` on `MainActivity`.
2. **Verify initial state (Round 1, Word 1 = `КІТ`, distractor `О`):**
   - Round pills `id/pillRound1`..`id/pillRound4` are visible.
   - `id/tvCharacterBadge` == `"?"`.
   - `id/lettersPoolContainer` contains 4 letter tiles: `"К"`, `"І"`, `"Т"`, `"О"`.
3. **Test Wrong Attempt & Smart Hint:**
   - Tap the distractor tile `"О"` twice.
   - Wait 600ms and verify no crash; smart hint highlights the needed tile `"К"` with golden glow.
4. **Test Completing Word (`КІТ`):**
   - Simple taps work in addition to drag-and-drop! Tap tile `"К"`, wait 300ms, tap `"І"`, wait 300ms, tap `"Т"`.
5. **Verify Revival Celebration:**
   - Wait 1.5 seconds for revival sequence.
   - `id/tvCharacterBadge` updates to `"КІТ!"`.
   - `id/tvStars` increments to `"2"`.
   - `id/btnNextWord` becomes visible.
6. Tap `id/btnHome` to return to `MainActivity`.

---

### Test 4: Mechanic 3 — Syllable Train (`SyllableTrainActivity`)
1. Tap `id/cardTrain` on `MainActivity`.
2. **Verify initial state (Task 1 = `РИ` + `БА` = `РИБА`):**
   - `id/tvLocomotiveSyllable` == `"РИ"`
   - `id/tvWagonSlot` == `"?"`
   - `id/wagonsPoolContainer` has 3 syllable wagons: `"БА"`, `"КО"`, `"ША"`.
3. **Test Coupling Wagon:**
   - Tap the `"БА"` wagon inside `id/wagonsPoolContainer`.
4. **Verify Sequential Reading & Unlock:**
   - Wait 1.8 seconds (plays `"РИ"` -> `"БА"` -> `"РИБА!"`).
   - `id/tvWagonSlot` == `"БА"`.
   - `id/tvCharacterBadge` == `"РИБА!"`.
   - `id/tvStars` increments to `"3"`.
   - `id/btnNextTrain` becomes visible.
5. Tap `id/btnHome` to return to `MainActivity`.

---

### Test 5: Mechanic 4 — Keepy-Uppy Balloons (`BalloonPopActivity`)
1. Tap `id/cardBalloons` on `MainActivity`.
2. **Verify initial state (Task 1 target = `"МА"`, distractors = `"КО"`, `"СУ"`):**
   - Wait 1.2 seconds for the 3 balloons to float into view inside `id/balloonsStage`.
   - Note: Because balloons animate continuously at 60fps, `uiautomator dump` may time out waiting for idle; prefer `android layout` or `screencap` (`adb -s $SERIAL exec-out screencap -p > /tmp/balloons.png`) to locate the `"МА"` balloon and tap its current `(x, y)` (slightly above center by ~30px since balloons float upward).
3. **Verify Pop & Advance:**
   - When `"МА"` is tapped, `id/tvStars` increments to `"4"`, confetti bursts, and after ~1.3s Round 2 spawns (`"БА"`, `"ТО"`, `"ЛІ"`).
4. **Bonus 5-Star Bubble Party Check:**
   - Pop `"БА"` in Round 2 so `id/tvStars` reaches `"5"` (divisible by 5!).
   - Verify `id/bubblePartyView` (`Свято бульбашок! 🫧`) appears for 5 seconds; tap a few soap bubbles on screen, wait 5.5 seconds for auto-dismiss, then tap `id/btnHome`.

---

### Test 6: Sticker Book Collection (`StickerBookActivity`)
1. On `MainActivity`, verify `id/tvMenuStickers` now shows `"2 / 22"` (unlocked `"КІТ"` from Test 3 and `"РИБА"` from Test 4) and `id/tvMenuStars` shows `"5"`.
2. Tap `id/cardStickerBook` (or `id/starsPill`).
3. **Verify Sticker Gallery:**
   - `id/tvStickerCount` == `"2 / 22"`.
   - Unlocked cards `"КІТ"` and `"РИБА"` display their full word labels instead of `"?"`.
4. **Action:** Tap `"КІТ"` card — verify bounce animation & word audio playback with zero errors.
5. Tap `id/btnHome` to return to `MainActivity`.

---

### Test 7: Math-Protected Parent Gate & Dashboard (`ParentDashboardActivity`)
1. On `MainActivity`, tap top-left `id/btnParentGate`.
2. **Test Wrong Answer Rejection:**
   - Read the equation text matching `<A> + <B> = ?` in the dialog.
   - Tap one of the **incorrect** number buttons.
   - Verify the dialog dismisses and stays on `MainActivity` (does **not** open `ParentDashboardActivity`).
3. **Test Correct Answer Entry:**
   - Tap `id/btnParentGate` again.
   - Parse `<A> + <B> = ?`, compute `SUM = A + B`, and tap the button with text `SUM`.
4. **Verify `ParentDashboardActivity`:**
   - `id/tvMasteredList` contains `"РИБА"` (solved on first try in Test 4).
   - `id/tvPracticeList` contains `"КІТ"` (had 2 wrong `"О"` taps before solving in Test 3).
   - Round checkboxes `id/cbRound1`..`id/cbRound4` are checked; toggle `id/cbRound4` off and back on to verify persistence.
5. Tap `id/btnHome` to return cleanly to `MainActivity`.

---

## 4. Logcat & Health Audit (Must Pass)

After completing Tests 1–7, run:
```bash
adb -s $SERIAL logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|pawreading" | tail -n 60
```
**Pass Criteria:**
- **Zero** `FATAL EXCEPTION` or `AndroidRuntime` crashes.
- **Zero** `Resources$NotFoundException` (including fonts — offline `sans-serif-rounded` must never fail without internet).
- **Zero** `SoundPool` load errors (`sample 0 not READY` or missing raw WAV files).
- Immersive Sticky Mode hides status/navigation bars across all 7 activities.
