# Trailer Draft v1 (`47 с` raw → `45.25 с` із `xfade`, `360p`, `UA`, голос Тата `Achird`)

Перша версія промо-трейлера «Лапо-Місія» (Варіант А — книжкова 2D-анімація на базі 6 ключових кадрів із Цуценям Тосею).

## Склад сцен
1. `01_valley.mp4` (`8 с`) — Казкова Долина Пригод і знайомство з Цуценям Тосею (`shared/keyframes/01_valley.jpg`)
2. `02_bridge.mp4` (`8 с`) — Місток складів: пікап із `М` до `А` та райдужне злиття (`shared/keyframes/02_bridge.jpg`)
3. `03_balloons.mp4` (`7 с`) — Повітряні кульки `МА`, `КО`, `СА`, `ТА` (`shared/keyframes/03_balloons.jpg`)
4. `04_train.mp4` (`8 с`) — Складовий потяг `МА` + `МА` (`shared/keyframes/04_train.jpg`)
5. `05_words_album.mp4` (`8 с`) — Склади слово `МАМА`, Альбом наліпок і Сімейні фото (`shared/keyframes/05_words_album.jpg`)
6. `06_outro.mp4` (`8 с`) — Вечірня Долина + титр-плашка `Лапо-Місія • read.orbitatomlab.com` (`shared/keyframes/06_outro.jpg` + `shared/title_card_uk.png`)

## Команди

```bash
# Сухий прогін (перевірка без API-викликів)
python3 scripts/generate_trailer.py --version v1_47s --mode draft --dry-run

# Генерація чернетки 360p + озвучення + саундтреку + збірка preview_uk.mp4 (~$1.17)
python3 scripts/generate_trailer.py --version v1_47s --mode draft --lang uk

# Офлайн-перезбірка preview_uk.mp4 ($0)
python3 scripts/generate_trailer.py --version v1_47s --mode draft --only assemble --lang uk

# Фінальний рендер 720p у media/trailer/final/v1_47s_720p/ (~$3.29)
python3 scripts/generate_trailer.py --version v1_47s --mode final --lang uk
```
