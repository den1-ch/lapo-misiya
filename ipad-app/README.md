# «Лапо-Місія» — Web / iPadOS PWA та Capacitor iOS (`ipad-app/`)

Вебклієнт та офлайн-PWA гри **«Лапо-Місія»** (`https://read.orbitatomlab.com`), побудований на TypeScript, Vite, Canvas 2D та Web Audio API із чесною 120Hz `dt`-фізикою та обгорткою Capacitor для iPadOS / App Store.

## Команди розробки

```bash
npm ci                 # Встановлення залежностей
npm run sync:assets    # Підготовка спільних SVG / web-audio / іконок із ../shared-assets/
npm run dev            # Локальний Vite dev-сервер (http://0.0.0.0:8080)
npm run typecheck      # Перевірка типів TypeScript (tsc --noEmit)
npm run build          # Продакшн-збірка (sync:assets + tsc + vite build + sw.js)
npm run qa             # Повна 7-рівнева перевірка репозиторію (tools/qa_verify_all.py)
npm run serve:lan      # Локальний сервер для тестування на iPad у домашній Wi-Fi мережі
npm run cap:sync       # Продакшн-збірка + синхронізація у Capacitor iOS
```

## Детальна документація

- Встановлення PWA, LAN HTTPS-тестування, Guided Access та Capacitor iOS: [docs/guides/ipad-and-web-dev.md](../docs/guides/ipad-and-web-dev.md)
- 4-рівнева архітектура та структура `src/`: [docs/architecture/overview.md](../docs/architecture/overview.md)
- Спільні асети та навчальна програма (`shared-assets/`): [docs/architecture/assets-and-audio.md](../docs/architecture/assets-and-audio.md)
- Продакшн-деплой на Cloudflare Pages та App Store: [docs/release/launch-roadmap.md](../docs/release/launch-roadmap.md)
