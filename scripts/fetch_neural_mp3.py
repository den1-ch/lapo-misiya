#!/usr/bin/env python3
"""
Fetches warm Ukrainian neural voice clips (uk-UA-PolinaNeural via edge-tts,
with gTTS uk fallback) into a staging directory for offline WAV processing.
"""

import asyncio
import os
import sys

OUT_DIR = "/Users/denysch/.gemini/antigravity/brain/69bed2c6-9269-4e2d-85ef-613c269c474e/scratch/raw_mp3"
os.makedirs(OUT_DIR, exist_ok=True)

VOICE = "uk-UA-PolinaNeural"

# (filename_key, text, rate, pitch)
CLIPS = [
    # Vowels
    ("snd_a", "Аа!", "-10%", "+6Hz"),
    ("snd_o", "Оо!", "-10%", "+6Hz"),
    ("snd_u", "Уу!", "-10%", "+6Hz"),
    ("snd_i", "Іі!", "-10%", "+6Hz"),
    ("snd_y", "Ии!", "-10%", "+6Hz"),
    ("snd_e", "Ее!", "-10%", "+6Hz"),
    ("snd_yi", "Її!", "-10%", "+6Hz"),
    ("snd_ya", "Яя!", "-10%", "+6Hz"),

    # Continuant consonants (sustained for both phoneme & car loop!)
    ("snd_m_raw", "Мммммм", "-15%", "+4Hz"),
    ("snd_s_raw", "Сссссс", "-15%", "+4Hz"),
    ("snd_sh_raw", "Шшшшшш", "-15%", "+4Hz"),
    ("snd_zh_raw", "Жжжжжж", "-15%", "+4Hz"),
    ("snd_r_raw", "Рррррр", "-15%", "+4Hz"),
    ("snd_l_raw", "Лллллл", "-15%", "+4Hz"),
    ("snd_v_raw", "Вввввв", "-15%", "+4Hz"),
    ("snd_z_raw", "Зззззз", "-15%", "+4Hz"),
    ("snd_n_raw", "Нннннн", "-15%", "+4Hz"),

    # Backup syllable-onset versions in case TTS spells any consonant
    ("onset_m", "мму", "-15%", "+4Hz"),
    ("onset_s", "ссу", "-15%", "+4Hz"),
    ("onset_sh", "шшу", "-15%", "+4Hz"),
    ("onset_zh", "жжу", "-15%", "+4Hz"),
    ("onset_r", "рру", "-15%", "+4Hz"),
    ("onset_l", "ллу", "-15%", "+4Hz"),
    ("onset_v", "вву", "-15%", "+4Hz"),
    ("onset_z", "ззу", "-15%", "+4Hz"),
    ("onset_n", "нну", "-15%", "+4Hz"),

    # Plosive consonants (short crisp onset candidates)
    ("plosive_b", "б!", "-5%", "+4Hz"),
    ("plosive_d", "д!", "-5%", "+4Hz"),
    ("plosive_k", "кх!", "-5%", "+4Hz"),
    ("plosive_t", "тх!", "-5%", "+4Hz"),
    ("plosive_p", "пх!", "-5%", "+4Hz"),
    ("plosive_g", "ґ!", "-5%", "+4Hz"),

    ("onset_b", "бу", "-10%", "+4Hz"),
    ("onset_d", "ду", "-10%", "+4Hz"),
    ("onset_k", "ку", "-10%", "+4Hz"),
    ("onset_t", "ту", "-10%", "+4Hz"),
    ("onset_p", "пу", "-10%", "+4Hz"),
    ("onset_g", "ґу", "-10%", "+4Hz"),

    # Syllables (Game 1 Bridge, Game 2 Balloons, Game 3 Syllable Train)
    ("snd_ma", "Ма!", "-8%", "+8Hz"),
    ("snd_ba", "Ба!", "-8%", "+8Hz"),
    ("snd_da", "Да!", "-8%", "+8Hz"),
    ("snd_ko", "Ко!", "-8%", "+8Hz"),
    ("snd_to", "То!", "-8%", "+8Hz"),
    ("snd_su", "Су!", "-8%", "+8Hz"),
    ("snd_ri", "Рі!", "-8%", "+8Hz"),
    ("snd_li", "Лі!", "-8%", "+8Hz"),
    ("snd_ta", "Та!", "-8%", "+8Hz"),
    ("snd_di", "Ді!", "-8%", "+8Hz"),
    ("snd_do", "До!", "-8%", "+8Hz"),
    ("snd_ka", "Ка!", "-8%", "+8Hz"),
    ("snd_sha", "Ша!", "-8%", "+8Hz"),
    ("snd_ry", "Ри!", "-8%", "+8Hz"),
    ("snd_so", "Со!", "-8%", "+8Hz"),
    ("snd_va", "Ва!", "-8%", "+8Hz"),
    ("snd_zha", "Жа!", "-8%", "+8Hz"),
    ("snd_vo", "Во!", "-8%", "+8Hz"),
    ("snd_lo", "Ло!", "-8%", "+8Hz"),
    ("snd_ga", "Ґа!", "-8%", "+8Hz"),

    # All 22 Words across 4 rounds
    ("word_kit", "Кіт!", "-8%", "+8Hz"),
    ("word_pes", "Пес!", "-8%", "+8Hz"),
    ("word_mak", "Мак!", "-8%", "+8Hz"),
    ("word_dim", "Дім!", "-8%", "+8Hz"),
    ("word_zhuk", "Жук!", "-8%", "+8Hz"),
    ("word_syr", "Сир!", "-8%", "+8Hz"),
    ("word_med", "Мед!", "-8%", "+8Hz"),
    ("word_lis", "Ліс!", "-8%", "+8Hz"),
    ("word_mama", "Мама!", "-8%", "+8Hz"),
    ("word_tato", "Тато!", "-8%", "+8Hz"),
    ("word_baba", "Баба!", "-8%", "+8Hz"),
    ("word_dido", "Дідо!", "-8%", "+8Hz"),
    ("word_kasha", "Каша!", "-8%", "+8Hz"),
    ("word_ryba", "Риба!", "-8%", "+8Hz"),
    ("word_sova", "Сова!", "-8%", "+8Hz"),
    ("word_zhaba", "Жаба!", "-8%", "+8Hz"),
    ("word_voda", "Вода!", "-8%", "+8Hz"),
    ("word_kolo", "Коло!", "-8%", "+8Hz"),
    ("word_yizhak", "Їжак!", "-8%", "+8Hz"),
    ("word_poyizd", "Поїзд!", "-8%", "+8Hz"),
    ("word_gava", "Ґава!", "-8%", "+8Hz"),
    ("word_yama", "Яма!", "-8%", "+8Hz"),

    # Varied Praise Phrases
    ("snd_praise", "Молодець!", "-5%", "+10Hz"),
    ("snd_praise_2", "Супер! Розумничка!", "-5%", "+10Hz"),
    ("snd_praise_3", "Ура, вийшло!", "-5%", "+10Hz"),
    ("snd_praise_4", "Чудова робота!", "-5%", "+10Hz"),
    ("snd_praise_5", "Лапо-місія виконана!", "-5%", "+10Hz"),

    # Mascot Prompts
    ("prompt_bridge", "Тягни машинку до острівця!", "-6%", "+8Hz"),
    ("prompt_word", "Хто тут заховався? Склади слово!", "-6%", "+8Hz"),
    ("prompt_balloon", "Лусни правильну кульку!", "-6%", "+8Hz"),
    ("prompt_train", "Причепи вагончик зі складом!", "-6%", "+8Hz"),
    ("prompt_stickers", "Твій альбом друзів! Натисни на картинку!", "-6%", "+8Hz"),
    ("prompt_hint", "Подивись, ця літера світиться!", "-6%", "+8Hz"),
    ("prompt_bonus", "Ура, свято! Лопай бульбашки!", "-5%", "+10Hz"),
]


async def fetch_one(sem, key, text, rate, pitch):
    import edge_tts
    out_path = os.path.join(OUT_DIR, f"{key}.mp3")
    async with sem:
        for attempt in range(3):
            try:
                comm = edge_tts.Communicate(text=text, voice=VOICE, rate=rate, pitch=pitch)
                await comm.save(out_path)
                if os.path.exists(out_path) and os.path.getsize(out_path) > 200:
                    return True
            except Exception as e:
                if attempt == 2:
                    print(f"edge-tts failed for {key} ({e}), falling back to gTTS...")
                    from gtts import gTTS
                    tts = gTTS(text=text, lang="uk")
                    tts.save(out_path)
                    return True
                await asyncio.sleep(0.6)
    return False


async def main():
    sem = asyncio.Semaphore(5)
    tasks = [fetch_one(sem, k, t, r, p) for (k, t, r, p) in CLIPS]
    results = await asyncio.gather(*tasks)
    ok = sum(1 for r in results if r)
    print(f"Downloaded {ok}/{len(CLIPS)} neural Ukrainian MP3 clips.")
    if ok < len(CLIPS):
        sys.exit(1)


if __name__ == "__main__":
    asyncio.run(main())
