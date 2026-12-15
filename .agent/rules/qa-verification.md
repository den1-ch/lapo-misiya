---
trigger: always_on
---

# Обов'язкові правила QA-перевірки та розбору багів з iPad («Лапо-Місія»)

1. **Заборона здачі неперевірених змін (Zero Unverified Fixes):**
   - Перед тим як написати користувачу, що зміна або виправлення готові, агент **ЗОБОВ'ЯЗАНИЙ** запустити:
     ```bash
     python3 tools/qa_verify_all.py --require-tsc
     ```
   - Усі 7 рівнів перевірки (`Gates 1–7`: TypeScript / `tsc --noEmit` + Web Vitest із порогами V8 coverage `npm run test:coverage`, узгодженість `shared-assets/` та `curriculum.json` між Android і iPadOS, збірка PWA + `sw.js`, 120Hz фізика, інтерактивна E2E-симуляція всіх 6 екранів у Safari WebKit `jsc`, Android JVM-тести + аудит баг-репортів і перевірка 4-рівневої архітектури/гігієни) мають завершитися зі статусом `0`.
   - Якщо зміни зачіпають Android-код або ресурси (`app/`), агент додатково **ЗОБОВ'ЯЗАНИЙ** перед комітом запустити повну перевірку Android JUnit/Robolectric тестів і порогів покриття JaCoCo `0.8.14` по всіх 4 архітектурних рівнях:
     ```bash
     ./gradlew jacocoTestCoverageVerification
     ```
     *(автоматично виконує `testDebugUnitTest` + `jacocoTestReport` і падає при просіданні line/branch coverage нижче порогів у `app/build.gradle`)*.

2. **Миттєвий розбір баг-репортів з iPad (`bug-reports/latest/`):**
   - Коли користувач пише *«подивись останній баг»*, *«глянь баг»* або повідомляє про проблему на iPad:
     1. Першим кроком прочитай `bug-reports/latest/SUMMARY.md` та `bug-reports/latest/report.json`, а також переглянь `bug-reports/latest/screenshot.png` через `read_file` (на скріншоті червоним прицілом `🎯` позначено точне місце, куди користувач натиснув пальцем на iPad!).
     2. Перевір `ipad-app/.logs/ipad-session.jsonl` на наявність свіжих помилок Safari.
     3. Додай регресійну перевірку знайденого кейсу до `tools/qa_verify_all.py`, щоб цей баг ніколи не повернувся.

3. **Обов'язковий `git commit` після кожного верифікованого оновлення:**
   - Після кожного завершеного оновлення та успішного проходження `python3 tools/qa_verify_all.py --require-tsc` (код виходу `0`) агент **ЗОБОВ'ЯЗАНИЙ** автоматично зробити чистий локальний `git commit` із зрозумілим описом змін (не комітячи секретів, API-ключів чи тимчасових файлів, і без `git push` без явного підтвердження користувача).
