package com.reading.pawreading.data;

import com.reading.pawreading.R;
import com.reading.pawreading.data.model.BalloonTask;
import com.reading.pawreading.data.model.SyllableTask;
import com.reading.pawreading.data.model.SyllableTrainTask;
import com.reading.pawreading.data.model.WordTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Репозиторій усіх рівнів гри:
 * - Етап 1: Склади для гри «Місток складів» (з розвилкою та словами-прикладами)
 * - Етап 2: 4 раунди слів зростаючої складності для гри «Конструктор слів»
 * - Карта чистих українських фонем та ознака голосних/приголосних (Буквар)
 */
public class LevelRepository {

    private static final Map<String, Integer> PHONEME_MAP = new HashMap<>();
    private static final Set<String> VOWELS = new HashSet<>(
            Arrays.asList("А", "О", "У", "І", "И", "Е", "Я", "Ї")
    );

    static {
        // Голосні
        PHONEME_MAP.put("А", R.raw.snd_a);
        PHONEME_MAP.put("О", R.raw.snd_o);
        PHONEME_MAP.put("У", R.raw.snd_u);
        PHONEME_MAP.put("І", R.raw.snd_i);
        PHONEME_MAP.put("И", R.raw.snd_y);
        PHONEME_MAP.put("Е", R.raw.snd_e);

        // Приголосні
        PHONEME_MAP.put("М", R.raw.snd_m);
        PHONEME_MAP.put("Б", R.raw.snd_b);
        PHONEME_MAP.put("Д", R.raw.snd_d);
        PHONEME_MAP.put("К", R.raw.snd_k);
        PHONEME_MAP.put("Т", R.raw.snd_t);
        PHONEME_MAP.put("П", R.raw.snd_p);
        PHONEME_MAP.put("С", R.raw.snd_s);
        PHONEME_MAP.put("Ж", R.raw.snd_zh);
        PHONEME_MAP.put("Л", R.raw.snd_l);
        PHONEME_MAP.put("Р", R.raw.snd_r);
        PHONEME_MAP.put("В", R.raw.snd_v);
        PHONEME_MAP.put("Ш", R.raw.snd_sh);
        PHONEME_MAP.put("Н", R.raw.snd_n);
        PHONEME_MAP.put("З", R.raw.snd_z);

        // Магічні літери Раунду 4
        PHONEME_MAP.put("Ї", R.raw.snd_yi);
        PHONEME_MAP.put("Ґ", R.raw.snd_g_hard);
        PHONEME_MAP.put("Я", R.raw.snd_ya);
    }

    public static int getPhonemeSoundRes(String letter) {
        Integer res = PHONEME_MAP.get(letter);
        return res != null ? res : R.raw.snd_pop;
    }

    /**
     * Повертає true для голосних літер (коралово-червоний колір за методикою Букваря).
     */
    public static boolean isVowel(String letter) {
        return letter != null && VOWELS.contains(letter);
    }

    /**
     * Завдання для Механіки 1: Злиття звуків у склади з прикладом живого слова та розвилкою.
     */
    public static List<SyllableTask> getSyllableTasks() {
        return Arrays.asList(
                new SyllableTask("М", "А", "МА", R.raw.snd_m_loop, R.raw.snd_a, R.raw.snd_ma,
                        "О", R.raw.snd_o, "МАК", R.drawable.img_poppy, R.raw.word_mak),
                new SyllableTask("Б", "А", "БА", R.raw.snd_b_loop, R.raw.snd_a, R.raw.snd_ba,
                        "У", R.raw.snd_u, "БАБА", R.drawable.img_grandma, R.raw.word_baba),
                new SyllableTask("К", "О", "КО", R.raw.snd_k_loop, R.raw.snd_o, R.raw.snd_ko,
                        "А", R.raw.snd_ka, "КОЛО", R.drawable.img_wheel, R.raw.word_kolo),
                new SyllableTask("Т", "А", "ТА", R.raw.snd_t_loop, R.raw.snd_a, R.raw.snd_ta,
                        "О", R.raw.snd_to, "ТАТО", R.drawable.img_dad, R.raw.word_tato),
                new SyllableTask("С", "О", "СО", R.raw.snd_s_loop, R.raw.snd_o, R.raw.snd_so,
                        "У", R.raw.snd_su, "СОВА", R.drawable.img_owl, R.raw.word_sova),
                new SyllableTask("Р", "И", "РИ", R.raw.snd_r_loop, R.raw.snd_y, R.raw.snd_ry,
                        "І", R.raw.snd_ri, "РИБА", R.drawable.img_fish, R.raw.word_ryba),
                new SyllableTask("Л", "І", "ЛІ", R.raw.snd_l_loop, R.raw.snd_i, R.raw.snd_li,
                        "О", R.raw.snd_lo, "ЛІС", R.drawable.img_forest, R.raw.word_lis),
                new SyllableTask("Д", "І", "ДІ", R.raw.snd_d_loop, R.raw.snd_i, R.raw.snd_di,
                        "А", R.raw.snd_da, "ДІМ", R.drawable.img_house, R.raw.word_dim)
        );
    }

    /**
     * Повертає слова для обраного раунду (1..4).
     */
    public static List<WordTask> getWordsForRound(int roundNumber) {
        List<WordTask> result = new ArrayList<>();
        for (WordTask task : getAllWordTasks()) {
            if (task.getRoundNumber() == roundNumber) {
                result.add(task);
            }
        }
        return result;
    }

    /**
     * Усі 4 раунди слів відповідно до педагогічного плану.
     */
    public static List<WordTask> getAllWordTasks() {
        return Arrays.asList(
                // Раунд 1: Стартові слова з 3 літер (CVC / VCV)
                new WordTask(1, "КІТ", "О", R.drawable.img_cat, R.raw.word_kit),
                new WordTask(1, "ПЕС", "А", R.drawable.img_dog, R.raw.word_pes),
                new WordTask(1, "ЛЕВ", "А", R.drawable.img_lion, R.raw.word_lev),
                new WordTask(1, "КИТ", "О", R.drawable.img_whale, R.raw.word_kyt),
                new WordTask(1, "ЛИС", "А", R.drawable.img_fox, R.raw.word_lys),
                new WordTask(1, "РАК", "У", R.drawable.img_crayfish, R.raw.word_rak),
                new WordTask(1, "СІК", "О", R.drawable.img_juice, R.raw.word_sik),
                new WordTask(1, "ОСА", "И", R.drawable.img_wasp, R.raw.word_osa),
                new WordTask(1, "МАК", "У", R.drawable.img_poppy, R.raw.word_mak),
                new WordTask(1, "ДІМ", "О", R.drawable.img_house, R.raw.word_dim),
                new WordTask(1, "ЖУК", "І", R.drawable.img_beetle, R.raw.word_zhuk),
                new WordTask(1, "СИР", "А", R.drawable.img_cheese, R.raw.word_syr),
                new WordTask(1, "МЕД", "У", R.drawable.img_honey, R.raw.word_med),
                new WordTask(1, "ЛІС", "О", R.drawable.img_forest, R.raw.word_lis),

                // Раунд 2: Прості 4-літерні слова з повторюваними складами
                new WordTask(2, "МАМА", "О", R.drawable.img_mom, R.raw.word_mama),
                new WordTask(2, "ТАТО", "У", R.drawable.img_dad, R.raw.word_tato),
                new WordTask(2, "БАБА", "І", R.drawable.img_grandma, R.raw.word_baba),
                new WordTask(2, "ДІДО", "А", R.drawable.img_grandpa, R.raw.word_dido),
                new WordTask(2, "КАША", "О", R.drawable.img_porridge, R.raw.word_kasha),

                // Раунд 3: 4-літерні слова з різними відкритими складами
                new WordTask(3, "РИБА", "О", R.drawable.img_fish, R.raw.word_ryba),
                new WordTask(3, "СОВА", "У", R.drawable.img_owl, R.raw.word_sova),
                new WordTask(3, "ЖАБА", "І", R.drawable.img_frog, R.raw.word_zhaba),
                new WordTask(3, "ВОДА", "И", R.drawable.img_water, R.raw.word_voda),
                new WordTask(3, "КОЛО", "А", R.drawable.img_wheel, R.raw.word_kolo),

                // Раунд 4: Магічні українські літери (Ї, Ґ, Я)
                new WordTask(4, "ЇЖАК", "О", R.drawable.img_hedgehog, R.raw.word_yizhak),
                new WordTask(4, "ПОЇЗД", "А", R.drawable.img_train, R.raw.word_poyizd),
                new WordTask(4, "ҐАВА", "У", R.drawable.img_crow, R.raw.word_gava),
                new WordTask(4, "ЯМА", "І", R.drawable.img_pit, R.raw.word_yama)
        );
    }

    /**
     * Завдання для Міні-гри «Повітряні кульки» (впізнавання складів та коротких слів на слух).
     */
    public static List<BalloonTask> getBalloonTasks() {
        return Arrays.asList(
                new BalloonTask("МА", R.raw.snd_ma, "КО", R.raw.snd_ko, "СУ", R.raw.snd_su),
                new BalloonTask("БА", R.raw.snd_ba, "ТО", R.raw.snd_to, "ЛІ", R.raw.snd_li),
                new BalloonTask("КО", R.raw.snd_ko, "МА", R.raw.snd_ma, "РІ", R.raw.snd_ri),
                new BalloonTask("ША", R.raw.snd_sha, "ВА", R.raw.snd_va, "ДО", R.raw.snd_do),
                new BalloonTask("РИ", R.raw.snd_ry, "СО", R.raw.snd_so, "БА", R.raw.snd_ba),
                new BalloonTask("ЖА", R.raw.snd_zha, "ЛО", R.raw.snd_lo, "ТА", R.raw.snd_ta),
                new BalloonTask("КІТ", R.raw.word_kit, "МАК", R.raw.word_mak, "ЖУК", R.raw.word_zhuk),
                new BalloonTask("ПЕС", R.raw.word_pes, "ДІМ", R.raw.word_dim, "СИР", R.raw.word_syr),
                new BalloonTask("ЛЕВ", R.raw.word_lev, "ЛИС", R.raw.word_lys, "КИТ", R.raw.word_kyt),
                new BalloonTask("РАК", R.raw.word_rak, "СІК", R.raw.word_sik, "ОСА", R.raw.word_osa),
                new BalloonTask("МАМА", R.raw.word_mama, "ТАТО", R.raw.word_tato, "КАША", R.raw.word_kasha),
                new BalloonTask("СОВА", R.raw.word_sova, "РИБА", R.raw.word_ryba, "ЖАБА", R.raw.word_zhaba)
        );
    }

    /**
     * Завдання для Міні-гри «Складовий потяг» (читання 2-складових слів вагончиками).
     */
    public static List<SyllableTrainTask> getTrainTasks() {
        return Arrays.asList(
                new SyllableTrainTask("РИ", R.raw.snd_ry, "БА", R.raw.snd_ba,
                        "КО", R.raw.snd_ko, "ША", R.raw.snd_sha,
                        "РИБА", R.drawable.img_fish, R.raw.word_ryba),
                new SyllableTrainTask("СО", R.raw.snd_so, "ВА", R.raw.snd_va,
                        "МА", R.raw.snd_ma, "ЛО", R.raw.snd_lo,
                        "СОВА", R.drawable.img_owl, R.raw.word_sova),
                new SyllableTrainTask("ЖА", R.raw.snd_zha, "БА", R.raw.snd_ba,
                        "ТО", R.raw.snd_to, "СУ", R.raw.snd_su,
                        "ЖАБА", R.drawable.img_frog, R.raw.word_zhaba),
                new SyllableTrainTask("КА", R.raw.snd_ka, "ША", R.raw.snd_sha,
                        "ВА", R.raw.snd_va, "ДО", R.raw.snd_do,
                        "КАША", R.drawable.img_porridge, R.raw.word_kasha),
                new SyllableTrainTask("МА", R.raw.snd_ma, "МА", R.raw.snd_ma,
                        "КО", R.raw.snd_ko, "РИ", R.raw.snd_ry,
                        "МАМА", R.drawable.img_mom, R.raw.word_mama),
                new SyllableTrainTask("ТА", R.raw.snd_ta, "ТО", R.raw.snd_to,
                        "БА", R.raw.snd_ba, "ЛІ", R.raw.snd_li,
                        "ТАТО", R.drawable.img_dad, R.raw.word_tato),
                new SyllableTrainTask("ВО", R.raw.snd_vo, "ДА", R.raw.snd_da,
                        "ША", R.raw.snd_sha, "СУ", R.raw.snd_su,
                        "ВОДА", R.drawable.img_water, R.raw.word_voda),
                new SyllableTrainTask("КО", R.raw.snd_ko, "ЛО", R.raw.snd_lo,
                        "БА", R.raw.snd_ba, "МА", R.raw.snd_ma,
                        "КОЛО", R.drawable.img_wheel, R.raw.word_kolo),
                new SyllableTrainTask("БА", R.raw.snd_ba, "БА", R.raw.snd_ba,
                        "ТО", R.raw.snd_to, "ВА", R.raw.snd_va,
                        "БАБА", R.drawable.img_grandma, R.raw.word_baba),
                new SyllableTrainTask("ДІ", R.raw.snd_di, "ДО", R.raw.snd_do,
                        "МА", R.raw.snd_ma, "ША", R.raw.snd_sha,
                        "ДІДО", R.drawable.img_grandpa, R.raw.word_dido),
                new SyllableTrainTask("ҐА", R.raw.snd_ga, "ВА", R.raw.snd_va,
                        "КО", R.raw.snd_ko, "ЛО", R.raw.snd_lo,
                        "ҐАВА", R.drawable.img_crow, R.raw.word_gava)
        );
    }
}
