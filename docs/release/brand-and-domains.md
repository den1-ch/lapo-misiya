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

---

## 5. Анонімний 1st-party лічильник відкриттів Web / PWA (`ACTIVITY_AE`)

Лічильник працює **виключно на продакшн-домені `https://read.orbitatomlab.com`** через Cloudflare Pages Function `functions/api/ping.ts` (Android та Capacitor iOS залишаються на 100% офлайн без мережевих запитів).

### Підключення binding у Cloudflare Pages Dashboard

1. Відкрийте **Cloudflare Dashboard → Workers & Pages → `lapo-misiya` → Settings → Functions / Bindings**.
2. Натисніть **Add binding → Analytics Engine Dataset**.
3. Задайте:
   - **Variable name:** `ACTIVITY_AE`
   - **Dataset name:** `lapo_misiya_activity`
4. Збережіть налаштування і виконайте повторний деплой (Redeploy) останньої продакшн-збірки, щоб binding активувався.
   *(Поки binding не налаштовано, `POST /api/ping` усе одно стабільно повертає `204 No Content` без помилок `500`.)*

### Схема точок (`writeDataPoint`)

| Поле Analytics Engine | Значення | Призначення |
|---|---|---|
| `index1` | `'open'` | Семплування / індекс події |
| `blob1` | `'open'` | Тип події |
| `blob2` | `'pwa'` \| `'web'` | Режим запуску (встановлена PWA чи вкладка браузера) |
| `blob3` | `version` (напр. `v6.12`) | Санітизована версія застосунку (`^[A-Za-z0-9._-]{1,16}$`) |
| `blob4` | `country` (напр. `UA`, `XX`) | 2-літерний код країни з `request.cf.country` |
| `blob5` | `'new'` \| `'existing'` \| `''` | Перше чи повторне відкриття на пристрої (`''` для старих клієнтів `< v6.12`) |
| `blob6` | `'facebook'` \| `'youtube'` \| `'other'` \| `'direct'` \| `''` | Узагальнене джерело переходу **лише для `blob5 = 'new'`** (для `existing` — `''`) |
| `double1` | `count` (`1..100`) | Кількість відкриттів (включно з офлайн-буфером `paw_reading_pending_opens_v1`) |

### Посилання для соцмереж (щоб мобільні застосунки не губили реферер)

- **Facebook:** `https://read.orbitatomlab.com/?src=fb` *(також автоматично розпізнається `fbclid` і реферери `facebook.com` / `fb.com` / `fb.me` / `messenger.com`)*
- **YouTube:** `https://read.orbitatomlab.com/?src=yt` *(рекомендовано в описах відео, оскільки мобільний застосунок YouTube часто приховує `document.referrer`; веб-переходи з `youtube.com` / `youtu.be` розпізнаються автоматично)*
- Параметри `src`, `fbclid` та `utm_*` одразу очищаються з адресного рядка через `history.replaceState` і ніколи не передаються на сервер.

### Готові SQL-запити для Cloudflare Workers Analytics Engine

1. **Відкриття по днях (останні 30 днів):**
   ```sql
   SELECT
     toDate(timestamp) AS day,
     SUM(_sample_interval * double1) AS opens
   FROM lapo_misiya_activity
   WHERE blob1 = 'open'
     AND timestamp >= NOW() - INTERVAL '30' DAY
   GROUP BY day
   ORDER BY day DESC
   ```

2. **Розподіл `pwa` vs `web` (останні 30 днів):**
   ```sql
   SELECT
     blob2 AS mode,
     SUM(_sample_interval * double1) AS opens
   FROM lapo_misiya_activity
   WHERE blob1 = 'open'
     AND timestamp >= NOW() - INTERVAL '30' DAY
   GROUP BY mode
   ORDER BY opens DESC
   ```

3. **Розподіл за версіями та країнами (останні 30 днів):**
   ```sql
   SELECT
     blob3 AS version,
     blob4 AS country,
     SUM(_sample_interval * double1) AS opens
   FROM lapo_misiya_activity
   WHERE blob1 = 'open'
     AND timestamp >= NOW() - INTERVAL '30' DAY
   GROUP BY version, country
   ORDER BY opens DESC
   LIMIT 50
   ```

4. **Нові vs повторні (`new` / `existing`) у розрізі `pwa` / `web` (останні 30 днів):**
   ```sql
   SELECT
     blob2 AS mode,
     blob5 AS visitor,
     SUM(_sample_interval) AS events,
     SUM(_sample_interval * double1) AS opens
   FROM lapo_misiya_activity
   WHERE blob1 = 'open'
     AND blob5 != ''
     AND timestamp >= NOW() - INTERVAL '30' DAY
   GROUP BY mode, visitor
   ORDER BY mode, visitor
   ```

5. **Джерела нових користувачів (`facebook` / `youtube` / `other` / `direct`, останні 30 днів):**
   ```sql
   SELECT
     blob6 AS source,
     blob2 AS mode,
     SUM(_sample_interval) AS new_opens
   FROM lapo_misiya_activity
   WHERE blob1 = 'open'
     AND blob5 = 'new'
     AND timestamp >= NOW() - INTERVAL '30' DAY
   GROUP BY source, mode
   ORDER BY new_opens DESC
   ```

### Дашборд Grafana (версіонований у Git)

- Файл конфігурації (Grafana `13.4.0`, `dashboard.grafana.app/v2`, datasource `vertamedia-clickhouse-datasource`, усі 10 панелей підключені до верхнього Time Picker через `toDateTime(${__from:date:seconds})` .. `toDateTime(${__to:date:seconds})`): **`docs/release/grafana-lapo-misiya-activity.json`**.
- **Як оновити наявний дашборд у Grafana:**
  1. Відкрийте дашборд **«Лапо-Місія — Web / PWA Activity»** у Grafana.
  2. Натисніть **Edit → Settings (⚙️) → JSON Model**.
  3. Замініть вміст на JSON із `docs/release/grafana-lapo-misiya-activity.json` і натисніть **Save changes** *(або **Dashboards → New → Import → Upload dashboard JSON file** з перезаписом існуючого `lapo-misiya-activity`)*.
  4. Якщо UID вашого ClickHouse datasource зміниться в майбутньому, оновіть значення `"datasource": { "name": "fg7offk32ylmoa" }` у файлі.
