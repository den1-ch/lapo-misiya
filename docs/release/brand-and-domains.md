# Стратегія бренду, домени та Kids Policy (`orbitatomlab.com`)

Цей документ фіксує стабільні реквізити бренду **«Лапо-Місія»**, інфраструктуру домену **OrbitAtomLab** та обов'язкові правила безпеки для дитячих сторів.

---

## 1. Освітня лінійка студії OrbitAtomLab

«Лапо-Місія» входить до сімейної освітньої лінійки студії **OrbitAtomLab** із чіткою віковою прогресією:

| Вік | Проєкт | URL / Піддомен | Store ID (`applicationId` / Bundle ID) |
|---|---|---|---|
| **3–6 р.** | **Лапо-Місія** (читання, Буквар) | `https://read.orbitatomlab.com` | `com.orbitatomlab.lapomisiya` |
| **7–10 р.** | **Шаоліньський Бомбардир** (карате, геометрія, арифметика) | `https://dojo.orbitatomlab.com` *(резерв)* | `com.orbitatomlab.shaolinstriker` |
| **10–14+ р.** | **Orbit & Atom** (науково-інженерна гра) | `https://play.orbitatomlab.com` *(активний)* | `com.orbitatomlab.orbitatom` |
| **Студія + Блог** | Вітрина ігор та єдиний блог оновлень | `https://orbitatomlab.com` та `https://orbitatomlab.com/blog` | — |

---

## 2. Інфраструктура домену та деплою (Cloudflare)

- **Реєстратор і DNS:** домен `orbitatomlab.com` придбано на **Porkbun**, NS делеговано на **Cloudflare Free (`$0`)**, увімкнено `SSL/TLS: Full (strict)` і `Always Use HTTPS`.
- **Корінь домену:** `orbitatomlab.com` і `www.orbitatomlab.com` мають тимчасовий `302` редирект → `https://play.orbitatomlab.com` (заглушки `A 192.0.2.1` Proxied), що легко замінити на лендінг + блог студії без втрати `localStorage`/PWA піддоменів.
- **Деплой «Лапо-Місії»:** Private GitHub (`den1-ch/lapo-misiya`, без `LICENSE` → All Rights Reserved) → автодеплой на **Cloudflare Pages** (`lapo-misiya.pages.dev` → `read.orbitatomlab.com`, `NODE_VERSION = 22`, root `/`, build `cd ipad-app && npm ci && npm run build`, output `ipad-app/dist`).
- **Захист зони (безкоштовний рівень Cloudflare):** `Browser Cache TTL: Respect Existing Headers`, Bot Fight Mode, Block AI Scrapers, WAF Custom Rule проти утиліт дзеркалювання, Rate Limit на `/assets/*`.
- **Zero Trust Access:** на продакшн-домен `read.orbitatomlab.com` **не** ставимо (сторінки `/`, `/privacy`, `/support` відкриті публічно для родин і рецензентів сторів); за потреби використовується лише для preview-гілок `*.lapo-misiya.pages.dev`.

---

## 3. Офіційні реквізити «Лапо-Місії» для сторів і юридичних сторінок

- **Офіційний веб-адрес гри (PWA):** `https://read.orbitatomlab.com`
- **Політика приватності (UK + EN):** `https://read.orbitatomlab.com/privacy` *(редирект із `/privacy.html`)*
- **Сторінка підтримки (UK + EN):** `https://read.orbitatomlab.com/support` *(редирект із `/support.html`)*
- **Контактна пошта підтримки та політики приватності:** `apps@orbitatomlab.com`
- **Постійний ідентифікатор (`applicationId` / Bundle ID):** `com.orbitatomlab.lapomisiya`
- **Публічна фіксація дати першого запуску бренду «Лапо-Місія»™ (Wayback Machine, `2026-12-13 UTC`):**
  - Головна PWA: https://web.archive.org/web/20261213041631/https://read.orbitatomlab.com/
  - Політика конфіденційності та Copyright/DMCA: https://web.archive.org/web/20261213041811/https://read.orbitatomlab.com/privacy

---

## 4. Обов'язкові правила Kids Policy (Apple Guideline 1.3 + Google Play Families)

1. **Ізоляція зовнішніх посилань:** усі зовнішні URL (`/privacy`, `/support`, `mailto:apps@orbitatomlab.com`, `orbitatomlab.com`, блог та інші ігри студії) та вибір «Сімейних фото» розміщуються **виключно всередині Батьківського куточка за посиленим Батьківським шлюзом** (доросла арифметика з вводом числа, без 4-кнопкового вгадування).
2. **Чисті дитячі екрани:** нуль зовнішніх посилань, нуль реклами, нуль трекерів, нуль dev-бейджів.
3. **Локальність даних (COPPA / GDPR-K):** прогрес та опційні «Сімейні фото» (обрізані до `256×256` із очищенням EXIF/GPS) зберігаються виключно локально на пристрої і ніколи не передаються на сервери.
4. **Самохостинг ресурсів:** нуль сторонніх CDN чи зовнішніх шрифтів — усе працює на 100% офлайн.
