# Trailer Draft v1 (`53 с` raw → `51.41 с` із `xfade`, `360p`, `UA`, голос Тата `Achird`)

Перша зведена версія промо-трейлера «Лапо-Місія» (Варіант А — книжкова 2D-анімація на базі 6 ключових кадрів із Цуценям Тосею, чистий темп озвучення `1.00x` на всіх 6 сценах).

## Склад сцен
- `preview_uk.mp4` — повне зведене відео (`51.41 с`, `640×360`, `24 fps`, `0.35 с` кросфейди `xfade`, анімована титр-плашка на Сцені 06, стерео `48 кГц`)
- `scenes/01_valley.mp4` (`9 с`) — Казкова Долина Пригод і знайомство з Цуценям Тосею (`TTS 7.12 с`, `1.00x`)
- `scenes/02_bridge.mp4` (`10 с`) — Місток складів: пікап із `М` до `А` та райдужне злиття (`TTS 7.95 с`, `1.00x`)
- `scenes/03_balloons.mp4` (`7 с`) — Повітряні кульки `МА`, `КО`, `СА`, `ТА` (`TTS 5.65 с`, `1.00x`)
- `scenes/04_train.mp4` (`9 с`) — Складовий потяг `МА` + `МА` (`TTS 7.75 с`, `1.00x`)
- `scenes/05_words_album.mp4` (`9 с`) — Склади слово `МАМА`, Альбом наліпок і Сімейні фото (`TTS 7.24 с`, `1.00x`)
- `scenes/06_outro.mp4` (`9 с`) — Вечірня Долина + титр-плашка `Лапо-Місія • Перші кроки до читання українською • read.orbitatomlab.com` (`TTS 7.46 с`, `1.00x`)
- `tts/uk/` — озвучення Тата (`gemini-3.8-flash-tts`, `Achird`)
- Спільний саундтрек: `../../shared/music/soundtrack.mp3` (`lyria-3.5`)

## Команди

```bash
# Офлайн-перезбірка preview_uk.mp4 ($0)
python3 scripts/generate_trailer.py --version v1_53s --mode draft --only assemble --lang uk

# Перегенерувати конкретну сцену в чернетці (напр., Сцену 3)
python3 scripts/generate_trailer.py --version v1_53s --mode draft --only video --scene 3 --force
python3 scripts/generate_trailer.py --version v1_53s --mode draft --only assemble --lang uk

# Фінальний рендер 720p у media/trailer/final/v1_53s_720p/ (~$3.71, перевикористовує TTS і музику)
python3 scripts/generate_trailer.py --version v1_53s --mode final --lang uk
```
