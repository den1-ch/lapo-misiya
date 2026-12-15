# Розробка, встановлення та тестування Web / iPadOS (`ipad-app/`)

Вебверсія гри **«Лапо-Місія»** адаптована для iPad (Portrait + Landscape, 120Hz ProMotion), iPhone і десктопів, працює 100% офлайн через `Service Worker` і підтримує пакування у Capacitor iOS.

---

## 1. Встановлення публічної PWA (найпростіший спосіб для iPad / iPhone)

1. Відкрийте **https://read.orbitatomlab.com** у **Safari** на iPad або iPhone.
2. Натисніть кнопку **«Поділитися»** (*Share*) → **«На Початковий екран»** (*Add to Home Screen*) → **«Додати»**.
3. Запустіть гру з іконки Цуценяти Тосі на робочому столі:
   - відкривається на весь екран без адресного рядка Safari;
   - після першого завантаження працює в **Авіарежимі**;
   - відтворює звук навіть із увімкненим перемикачем тиші завдяки `navigator.audioSession.type = "playback"`.

---

## 2. Локальна розробка (Vite)

```bash
cd ipad-app
npm ci
npm run dev          # http://localhost:8080 (із dev-режимом та QaBridge)
npm run typecheck    # tsc --noEmit
npm run build        # Продакшн-збірка у ipad-app/dist/ (без QaBridge і без dev-сертифікатів)
```

> У продакшн-збірці (`npm run build` або `python3 tools/build_ipad_pwa.py`) `QaBridge`, ендпоїнти `/__qa/*` та локальний Root CA сертифікат повністю виключені (`ports/buildFlags.ts`).

---

## 3. Тестування на фізичному iPad через домашній Wi-Fi (LAN Dev)

Якщо потрібно перевірити локальні зміни на iPad без деплою в Cloudflare Pages:

### Швидкий запуск по HTTP (без офлайн-кешу SW)
```bash
python3 tools/serve_ipad_pwa.py
```
Скрипт підготує асети із `shared-assets/`, збере LAN-dev бандл і виведе локальну Wi-Fi адресу Mac (`http://<IP>:8080/`).

### Запуск по HTTPS із Service Worker та збором баг-репортів
```bash
python3 tools/serve_ipad_pwa.py --https
```
1. На iPad один раз відкрийте `https://<IP-вашого-Mac>:8443/tosia-ipad-rootCA.cer` та дозвольте завантаження профілю (генерується лише під прапорцем `--lan-dev` / `--https` і ніколи не потрапляє в prod-збірку).
2. Увімкніть довіру профілю:
   - **Параметри → Загальні → VPN і керування пристроєм** → встановіть `LapoMisiya iPad Local CA`.
   - **Параметри → Загальні → Про пристрій → Параметри довіри сертифікатів** → увімкніть перемикач для цього сертифіката.
3. Відкрийте `https://<IP-вашого-Mac>:8443/` у Safari на iPad.
4. У LAN-dev режимі активна кнопка баг-репорту (`QaBridge`), яка зберігає скріншот із точкою дотику `🎯`, `report.json` і `SUMMARY.md` у `bug-reports/latest/` (ігнорується Git).

---

## 4. Керований доступ (Guided Access) на iPad для дитини

Щоб дитина випадково не згорнула гру жестами:
1. Одноразово увімкніть: **Параметри → Доступність → Керований доступ (Guided Access)** та задайте PIN-код / Face ID / Touch ID.
2. Відкрийте **«Лапо-Місію»** й тричі натисніть бічну кнопку (або фізичну кнопку Home на старіших моделях iPad) → **«Почати»**.
3. Для виходу знову тричі натисніть ту саму кнопку.

---

## 5. Збірка для App Store / Xcode через Capacitor iOS

Конфігурація вже налаштована в [`ipad-app/capacitor.config.ts`](../../ipad-app/capacitor.config.ts) (`appId: 'com.orbitatomlab.lapomisiya'`). Коли на Mac встановлено Node.js 22 та актуальний Xcode:

```bash
cd ipad-app
npm ci
npm run build
npx cap add ios       # одноразово при ініціалізації нативного проєкту (ipad-app/ios/ у .gitignore)
npx cap sync ios
npx cap open ios
```

Детальні вимоги App Store Kids Category (`PrivacyInfo.xcprivacy`, `AVAudioSession`, `@capacitor/browser`, `1024×1024` RGB AppIcon) описані в [docs/release/launch-roadmap.md](../release/launch-roadmap.md) (Фаза 3) та [docs/release/store-publishing.md](../release/store-publishing.md).
