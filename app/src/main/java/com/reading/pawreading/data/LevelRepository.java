// AUTO-GENERATED FROM shared-assets/content/curriculum.json BY tools/sync_curriculum.py — DO NOT EDIT MANUALLY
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Єдиний згенерований репозиторій навчальної програми Букваря «Лапо-Місія» (Android ↔ iPadOS).
 */
public class LevelRepository {

    public static class ThemeInfo {
        public final String id;
        public final String icon;
        public final String title;

        public ThemeInfo(String id, String icon, String title) {
            this.id = id;
            this.icon = icon;
            this.title = title;
        }
    }

    public static class ReadingChunk {
        public final int startIdx;
        public final int endIdx;
        public final String text;
        public final int audioResId;

        public ReadingChunk(int startIdx, int endIdx, String text, int audioResId) {
            this.startIdx = startIdx;
            this.endIdx = endIdx;
            this.text = text;
            this.audioResId = audioResId;
        }
    }

    private static final int ROUND_COUNT = 5;
    private static final Map<String, Integer> PHONEME_MAP = new HashMap<>();
    private static final Map<String, Integer> SYLLABLE_MAP = new HashMap<>();
    private static final Map<Integer, String> ROUND_TITLES = new LinkedHashMap<>();
    private static final Map<Integer, String> ROUND_PILLS = new LinkedHashMap<>();
    private static final Set<String> VOWELS = new HashSet<>(
            Arrays.asList("І", "Ї", "А", "Е", "И", "О", "У", "Я")
    );
    private static final Set<Character> SONORANTS = new HashSet<>(
            Arrays.asList('Л', 'Р', 'Н', 'М', 'В', 'Й')
    );

    static {
        PHONEME_MAP.put("І", R.raw.snd_i);
        PHONEME_MAP.put("Ї", R.raw.snd_yi);
        PHONEME_MAP.put("А", R.raw.snd_a);
        PHONEME_MAP.put("Б", R.raw.snd_b);
        PHONEME_MAP.put("В", R.raw.snd_v);
        PHONEME_MAP.put("Д", R.raw.snd_d);
        PHONEME_MAP.put("Е", R.raw.snd_e);
        PHONEME_MAP.put("Ж", R.raw.snd_zh);
        PHONEME_MAP.put("З", R.raw.snd_z);
        PHONEME_MAP.put("И", R.raw.snd_y);
        PHONEME_MAP.put("К", R.raw.snd_k);
        PHONEME_MAP.put("Л", R.raw.snd_l);
        PHONEME_MAP.put("М", R.raw.snd_m);
        PHONEME_MAP.put("Н", R.raw.snd_n);
        PHONEME_MAP.put("О", R.raw.snd_o);
        PHONEME_MAP.put("П", R.raw.snd_p);
        PHONEME_MAP.put("Р", R.raw.snd_r);
        PHONEME_MAP.put("С", R.raw.snd_s);
        PHONEME_MAP.put("Т", R.raw.snd_t);
        PHONEME_MAP.put("У", R.raw.snd_u);
        PHONEME_MAP.put("Ш", R.raw.snd_sh);
        PHONEME_MAP.put("Я", R.raw.snd_ya);
        PHONEME_MAP.put("Ґ", R.raw.snd_g_hard);
        PHONEME_MAP.put("Г", R.raw.snd_h);
        PHONEME_MAP.put("Х", R.raw.snd_kh);
        PHONEME_MAP.put("Ч", R.raw.snd_ch);
        PHONEME_MAP.put("Й", R.raw.snd_j);
        PHONEME_MAP.put("Ц", R.raw.snd_ts);

        SYLLABLE_MAP.put("БА", R.raw.snd_ba);
        SYLLABLE_MAP.put("БИ", R.raw.snd_by);
        SYLLABLE_MAP.put("БІ", R.raw.snd_bi);
        SYLLABLE_MAP.put("БО", R.raw.snd_bo);
        SYLLABLE_MAP.put("БРА", R.raw.snd_bra);
        SYLLABLE_MAP.put("ВА", R.raw.snd_va);
        SYLLABLE_MAP.put("ВО", R.raw.snd_vo);
        SYLLABLE_MAP.put("ВУ", R.raw.snd_vu);
        SYLLABLE_MAP.put("ГА", R.raw.snd_ha);
        SYLLABLE_MAP.put("ГО", R.raw.snd_ho);
        SYLLABLE_MAP.put("ГУ", R.raw.snd_hu);
        SYLLABLE_MAP.put("ДІ", R.raw.snd_di);
        SYLLABLE_MAP.put("ДА", R.raw.snd_da);
        SYLLABLE_MAP.put("ДИ", R.raw.snd_dy);
        SYLLABLE_MAP.put("ДО", R.raw.snd_do);
        SYLLABLE_MAP.put("ЖА", R.raw.snd_zha);
        SYLLABLE_MAP.put("ЖУ", R.raw.snd_zhu);
        SYLLABLE_MAP.put("ЗА", R.raw.snd_za);
        SYLLABLE_MAP.put("ЗЕ", R.raw.snd_ze);
        SYLLABLE_MAP.put("ЗИ", R.raw.snd_zi);
        SYLLABLE_MAP.put("КІ", R.raw.snd_ki);
        SYLLABLE_MAP.put("КА", R.raw.snd_ka);
        SYLLABLE_MAP.put("КЕ", R.raw.snd_ke);
        SYLLABLE_MAP.put("КИ", R.raw.snd_ky);
        SYLLABLE_MAP.put("КО", R.raw.snd_ko);
        SYLLABLE_MAP.put("ЛІ", R.raw.snd_li);
        SYLLABLE_MAP.put("ЛА", R.raw.snd_la);
        SYLLABLE_MAP.put("ЛЕ", R.raw.snd_le);
        SYLLABLE_MAP.put("ЛИ", R.raw.snd_ly);
        SYLLABLE_MAP.put("ЛО", R.raw.snd_lo);
        SYLLABLE_MAP.put("ЛЯ", R.raw.snd_lia);
        SYLLABLE_MAP.put("МА", R.raw.snd_ma);
        SYLLABLE_MAP.put("МЕ", R.raw.snd_me);
        SYLLABLE_MAP.put("МИ", R.raw.snd_my);
        SYLLABLE_MAP.put("МО", R.raw.snd_mo);
        SYLLABLE_MAP.put("МУ", R.raw.snd_mu);
        SYLLABLE_MAP.put("НІ", R.raw.snd_ni);
        SYLLABLE_MAP.put("НА", R.raw.snd_na);
        SYLLABLE_MAP.put("НЕ", R.raw.snd_ne);
        SYLLABLE_MAP.put("НО", R.raw.snd_no);
        SYLLABLE_MAP.put("НЯ", R.raw.snd_nia);
        SYLLABLE_MAP.put("ПА", R.raw.snd_pa);
        SYLLABLE_MAP.put("ПЕ", R.raw.snd_pe);
        SYLLABLE_MAP.put("ПО", R.raw.snd_po);
        SYLLABLE_MAP.put("ПУ", R.raw.snd_pu);
        SYLLABLE_MAP.put("РІ", R.raw.snd_ri);
        SYLLABLE_MAP.put("РА", R.raw.snd_ra);
        SYLLABLE_MAP.put("РЕ", R.raw.snd_re);
        SYLLABLE_MAP.put("РИ", R.raw.snd_ry);
        SYLLABLE_MAP.put("РО", R.raw.snd_ro);
        SYLLABLE_MAP.put("РУ", R.raw.snd_ru);
        SYLLABLE_MAP.put("СІ", R.raw.snd_si);
        SYLLABLE_MAP.put("СА", R.raw.snd_sa);
        SYLLABLE_MAP.put("СИ", R.raw.snd_sy);
        SYLLABLE_MAP.put("СО", R.raw.snd_so);
        SYLLABLE_MAP.put("СУ", R.raw.snd_su);
        SYLLABLE_MAP.put("ТА", R.raw.snd_ta);
        SYLLABLE_MAP.put("ТИ", R.raw.snd_ty);
        SYLLABLE_MAP.put("ТО", R.raw.snd_to);
        SYLLABLE_MAP.put("ХА", R.raw.snd_kha);
        SYLLABLE_MAP.put("ЦЯ", R.raw.snd_tsia);
        SYLLABLE_MAP.put("ЧА", R.raw.snd_cha);
        SYLLABLE_MAP.put("ЧО", R.raw.snd_cho);
        SYLLABLE_MAP.put("ША", R.raw.snd_sha);
        SYLLABLE_MAP.put("ШИ", R.raw.snd_shy);
        SYLLABLE_MAP.put("ҐА", R.raw.snd_ga);

        ROUND_TITLES.put(1, "Раунд 1 • 3 літери (КІТ, ПЕС, НІС, СУП…)");
        ROUND_TITLES.put(2, "Раунд 2 • Прості 2 склади (МАМА, ЛАПА, РУКА…)");
        ROUND_TITLES.put(3, "Раунд 3 • Відкриті склади (ЗИМА, МОРЕ, МИЛО…)");
        ROUND_TITLES.put(4, "Раунд 4 • 5 літер та Ї, Ґ, Я (БАНАН, КОТИК, ЇЖАК…)");
        ROUND_TITLES.put(5, "Раунд 5 • 3 відкриті склади (МАШИНА, МАЛИНА, МОЛОКО…)");

        ROUND_PILLS.put(1, "1 ⭐");
        ROUND_PILLS.put(2, "2 ⭐");
        ROUND_PILLS.put(3, "3 ⭐");
        ROUND_PILLS.put(4, "4 ✨");
        ROUND_PILLS.put(5, "5 🚀");
    }

    public static int getRoundCount() {
        return ROUND_COUNT;
    }

    public static String getRoundTitle(int roundNumber) {
        String title = ROUND_TITLES.get(roundNumber);
        return title != null ? title : ("Раунд " + roundNumber);
    }

    public static String getRoundPillLabel(int roundNumber) {
        String pill = ROUND_PILLS.get(roundNumber);
        return pill != null ? pill : (roundNumber + " ⭐");
    }

    public static List<ThemeInfo> getThemes() {
        return Arrays.asList(
                new ThemeInfo("body_tosia", "🐾", "Тося і я"),
                new ThemeInfo("animals", "🦊", "Звірята"),
                new ThemeInfo("family_home", "🏠", "Родина і дім"),
                new ThemeInfo("nature_food", "🌈", "Природа і смаколики")
        );
    }

    public static int getPhonemeSoundRes(String letter) {
        Integer res = PHONEME_MAP.get(letter);
        return res != null ? res : R.raw.snd_pop;
    }

    public static int getSyllableSoundRes(String syllable) {
        Integer res = SYLLABLE_MAP.get(syllable);
        return res != null ? res : 0;
    }

    public static boolean isVowel(String letter) {
        return letter != null && VOWELS.contains(letter);
    }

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
                        "А", R.raw.snd_da, "ДІМ", R.drawable.img_house, R.raw.word_dim),
                new SyllableTask("Л", "А", "ЛА", R.raw.snd_l_loop, R.raw.snd_a, R.raw.snd_la,
                        "І", R.raw.snd_li, "ЛАПА", R.drawable.img_paw, R.raw.word_lapa),
                new SyllableTask("Р", "У", "РУ", R.raw.snd_r_loop, R.raw.snd_u, R.raw.snd_ru,
                        "А", R.raw.snd_ra, "РУКА", R.drawable.img_hand, R.raw.word_ruka),
                new SyllableTask("М", "И", "МИ", R.raw.snd_m_loop, R.raw.snd_y, R.raw.snd_my,
                        "А", R.raw.snd_ma, "МИЛО", R.drawable.img_soap, R.raw.word_mylo),
                new SyllableTask("М", "О", "МО", R.raw.snd_m_loop, R.raw.snd_o, R.raw.snd_mo,
                        "У", R.raw.snd_mu, "МОРЕ", R.drawable.img_sea, R.raw.word_more),
                new SyllableTask("С", "У", "СУ", R.raw.snd_s_loop, R.raw.snd_u, R.raw.snd_su,
                        "О", R.raw.snd_so, "СУП", R.drawable.img_soup, R.raw.word_sup),
                new SyllableTask("К", "И", "КИ", R.raw.snd_k_loop, R.raw.snd_y, R.raw.snd_ky,
                        "О", R.raw.snd_ko, "КИЦЯ", R.drawable.img_kitty, R.raw.word_kytsia),
                new SyllableTask("Д", "И", "ДИ", R.raw.snd_d_loop, R.raw.snd_y, R.raw.snd_dy,
                        "О", R.raw.snd_do, "ДИНЯ", R.drawable.img_melon, R.raw.word_dynia),
                new SyllableTask("Л", "Я", "ЛЯ", R.raw.snd_l_loop, R.raw.snd_ya, R.raw.snd_lia,
                        "А", R.raw.snd_la, "ЛЯЛЯ", R.drawable.img_doll, R.raw.word_lialia)
        );
    }

    public static List<WordTask> getWordsForRound(int roundNumber) {
        List<WordTask> result = new ArrayList<>();
        for (WordTask task : getAllWordTasks()) {
            if (task.getRoundNumber() == roundNumber) {
                result.add(task);
            }
        }
        return result;
    }

    public static List<WordTask> getWordsForTheme(String themeId) {
        if (themeId == null || "all".equals(themeId)) {
            return getAllWordTasks();
        }
        List<WordTask> result = new ArrayList<>();
        for (WordTask task : getAllWordTasks()) {
            if (themeId.equals(task.getThemeId())) {
                result.add(task);
            }
        }
        return result;
    }

    public static List<WordTask> getAllWordTasks() {
        return Arrays.asList(
                new WordTask(1, "КІТ", "О", R.drawable.img_cat, R.raw.word_kit, "animals", "BOUNCE_JOY"),
                new WordTask(1, "ПЕС", "А", R.drawable.img_dog, R.raw.word_pes, "animals", "BOUNCE_JOY"),
                new WordTask(1, "ЛЕВ", "А", R.drawable.img_lion, R.raw.word_lev, "animals", "BOUNCE_JOY"),
                new WordTask(1, "КИТ", "О", R.drawable.img_whale, R.raw.word_kyt, "animals", "FLOAT_BUBBLES"),
                new WordTask(1, "ЛИС", "А", R.drawable.img_fox, R.raw.word_lys, "animals", "BOUNCE_JOY"),
                new WordTask(1, "РАК", "У", R.drawable.img_crayfish, R.raw.word_rak, "animals", "FLOAT_BUBBLES"),
                new WordTask(1, "СІК", "О", R.drawable.img_juice, R.raw.word_sik, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(1, "ОСА", "И", R.drawable.img_wasp, R.raw.word_osa, "animals", "FLUTTER_FLY"),
                new WordTask(1, "МАК", "У", R.drawable.img_poppy, R.raw.word_mak, "nature_food", "BOUNCE_JOY"),
                new WordTask(1, "ДІМ", "О", R.drawable.img_house, R.raw.word_dim, "family_home", "WARM_HEARTS"),
                new WordTask(1, "ЖУК", "І", R.drawable.img_beetle, R.raw.word_zhuk, "animals", "FLUTTER_FLY"),
                new WordTask(1, "СИР", "А", R.drawable.img_cheese, R.raw.word_syr, "nature_food", "BOUNCE_JOY"),
                new WordTask(1, "МЕД", "У", R.drawable.img_honey, R.raw.word_med, "nature_food", "WARM_HEARTS"),
                new WordTask(1, "ЛІС", "О", R.drawable.img_forest, R.raw.word_lis, "nature_food", "BOUNCE_JOY"),
                new WordTask(1, "НІС", "О", R.drawable.img_nose, R.raw.word_nis, "body_tosia", "BOUNCE_JOY"),
                new WordTask(1, "РОТ", "А", R.drawable.img_mouth, R.raw.word_rot, "body_tosia", "WARM_HEARTS"),
                new WordTask(1, "ОКО", "У", R.drawable.img_eye, R.raw.word_oko, "body_tosia", "BOUNCE_JOY"),
                new WordTask(1, "СУП", "А", R.drawable.img_soup, R.raw.word_sup, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(1, "ЧАЙ", "О", R.drawable.img_tea, R.raw.word_chai, "nature_food", "WARM_HEARTS"),
                new WordTask(1, "ЛІД", "А", R.drawable.img_ice, R.raw.word_lid, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(1, "СОМ", "А", R.drawable.img_catfish, R.raw.word_som, "animals", "FLOAT_BUBBLES"),
                new WordTask(2, "МАМА", "О", R.drawable.img_mom, R.raw.word_mama, "family_home", "WARM_HEARTS"),
                new WordTask(2, "ТАТО", "У", R.drawable.img_dad, R.raw.word_tato, "family_home", "WARM_HEARTS"),
                new WordTask(2, "БАБА", "І", R.drawable.img_grandma, R.raw.word_baba, "family_home", "WARM_HEARTS"),
                new WordTask(2, "ДІДО", "А", R.drawable.img_grandpa, R.raw.word_dido, "family_home", "WARM_HEARTS"),
                new WordTask(2, "КАША", "О", R.drawable.img_porridge, R.raw.word_kasha, "nature_food", "WARM_HEARTS"),
                new WordTask(2, "ЛЯЛЯ", "О", R.drawable.img_doll, R.raw.word_lialia, "family_home", "WARM_HEARTS"),
                new WordTask(2, "КИЦЯ", "У", R.drawable.img_kitty, R.raw.word_kytsia, "animals", "BOUNCE_JOY"),
                new WordTask(2, "ЛАПА", "О", R.drawable.img_paw, R.raw.word_lapa, "body_tosia", "BOUNCE_JOY"),
                new WordTask(2, "РУКА", "І", R.drawable.img_hand, R.raw.word_ruka, "body_tosia", "WARM_HEARTS"),
                new WordTask(2, "НОГА", "У", R.drawable.img_leg, R.raw.word_noha, "body_tosia", "BOUNCE_JOY"),
                new WordTask(2, "КОЗА", "И", R.drawable.img_goat, R.raw.word_koza, "animals", "BOUNCE_JOY"),
                new WordTask(2, "МИША", "О", R.drawable.img_mouse, R.raw.word_mysha, "animals", "ZOOM_SPIN"),
                new WordTask(2, "ПОНІ", "А", R.drawable.img_pony, R.raw.word_poni, "animals", "BOUNCE_JOY"),
                new WordTask(2, "ЛАМА", "О", R.drawable.img_llama, R.raw.word_lama, "animals", "BOUNCE_JOY"),
                new WordTask(3, "РИБА", "О", R.drawable.img_fish, R.raw.word_ryba, "animals", "FLOAT_BUBBLES"),
                new WordTask(3, "СОВА", "У", R.drawable.img_owl, R.raw.word_sova, "animals", "FLUTTER_FLY"),
                new WordTask(3, "ЖАБА", "І", R.drawable.img_frog, R.raw.word_zhaba, "animals", "BOUNCE_JOY"),
                new WordTask(3, "ВОДА", "И", R.drawable.img_water, R.raw.word_voda, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(3, "КОЛО", "А", R.drawable.img_wheel, R.raw.word_kolo, "family_home", "ZOOM_SPIN"),
                new WordTask(3, "ЗИМА", "О", R.drawable.img_winter, R.raw.word_zyma, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(3, "ЛІТО", "У", R.drawable.img_summer, R.raw.word_lito, "nature_food", "WARM_HEARTS"),
                new WordTask(3, "НЕБО", "А", R.drawable.img_sky, R.raw.word_nebo, "nature_food", "FLUTTER_FLY"),
                new WordTask(3, "МОРЕ", "І", R.drawable.img_sea, R.raw.word_more, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(3, "ГОРА", "У", R.drawable.img_mountain, R.raw.word_hora, "nature_food", "BOUNCE_JOY"),
                new WordTask(3, "МУХА", "О", R.drawable.img_fly, R.raw.word_mukha, "animals", "FLUTTER_FLY"),
                new WordTask(3, "ДИНЯ", "О", R.drawable.img_melon, R.raw.word_dynia, "nature_food", "BOUNCE_JOY"),
                new WordTask(3, "МИЛО", "А", R.drawable.img_soap, R.raw.word_mylo, "family_home", "FLOAT_BUBBLES"),
                new WordTask(3, "ПУМА", "О", R.drawable.img_puma, R.raw.word_puma, "animals", "ZOOM_SPIN"),
                new WordTask(4, "ЇЖАК", "О", R.drawable.img_hedgehog, R.raw.word_yizhak, "animals", "BOUNCE_JOY"),
                new WordTask(4, "ПОЇЗД", "А", R.drawable.img_train, R.raw.word_poyizd, "family_home", "ZOOM_SPIN"),
                new WordTask(4, "ҐАВА", "У", R.drawable.img_crow, R.raw.word_gava, "animals", "FLUTTER_FLY"),
                new WordTask(4, "ЯМА", "І", R.drawable.img_pit, R.raw.word_yama, "nature_food", "BOUNCE_JOY"),
                new WordTask(4, "БАНАН", "О", R.drawable.img_banana, R.raw.word_banan, "nature_food", "BOUNCE_JOY"),
                new WordTask(4, "ЛИМОН", "А", R.drawable.img_lemon, R.raw.word_lymon, "nature_food", "BOUNCE_JOY"),
                new WordTask(4, "КАВУН", "І", R.drawable.img_watermelon, R.raw.word_kavun, "nature_food", "BOUNCE_JOY"),
                new WordTask(4, "КОТИК", "А", R.drawable.img_kitten, R.raw.word_kotyk, "animals", "WARM_HEARTS"),
                new WordTask(4, "ПЕСИК", "О", R.drawable.img_puppy_friend, R.raw.word_pesyk, "animals", "BOUNCE_JOY"),
                new WordTask(4, "РАНОК", "У", R.drawable.img_morning, R.raw.word_ranok, "nature_food", "WARM_HEARTS"),
                new WordTask(4, "ВОВК", "А", R.drawable.img_wolf, R.raw.word_vovk, "animals", "BOUNCE_JOY"),
                new WordTask(4, "БИЧОК", "А", R.drawable.img_calf, R.raw.word_bychok, "animals", "BOUNCE_JOY"),
                new WordTask(4, "КАЧКА", "О", R.drawable.img_duck, R.raw.word_kachka, "animals", "FLOAT_BUBBLES"),
                new WordTask(4, "ГУСКА", "О", R.drawable.img_goose, R.raw.word_huska, "animals", "FLUTTER_FLY"),
                new WordTask(4, "БІЛКА", "У", R.drawable.img_squirrel, R.raw.word_bilka, "animals", "BOUNCE_JOY"),
                new WordTask(4, "ЗЕБРА", "О", R.drawable.img_zebra, R.raw.word_zebra, "animals", "ZOOM_SPIN"),
                new WordTask(5, "МАШИНА", "О", R.drawable.img_car, R.raw.word_mashyna, "family_home", "ZOOM_SPIN"),
                new WordTask(5, "МАЛИНА", "У", R.drawable.img_raspberry, R.raw.word_malyna, "nature_food", "WARM_HEARTS"),
                new WordTask(5, "КОРОВА", "І", R.drawable.img_cow, R.raw.word_korova, "animals", "BOUNCE_JOY"),
                new WordTask(5, "МОЛОКО", "А", R.drawable.img_milk, R.raw.word_moloko, "nature_food", "FLOAT_BUBBLES"),
                new WordTask(5, "РАКЕТА", "У", R.drawable.img_rocket, R.raw.word_raketa, "family_home", "ZOOM_SPIN"),
                new WordTask(5, "БРАТИК", "О", R.drawable.img_brother, R.raw.word_bratyk, "family_home", "WARM_HEARTS")
        );
    }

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
                new BalloonTask("СОВА", R.raw.word_sova, "РИБА", R.raw.word_ryba, "ЖАБА", R.raw.word_zhaba),
                new BalloonTask("ЛА", R.raw.snd_la, "МО", R.raw.snd_mo, "РУ", R.raw.snd_ru),
                new BalloonTask("МИ", R.raw.snd_my, "ЗИ", R.raw.snd_zi, "ПА", R.raw.snd_pa),
                new BalloonTask("НЕ", R.raw.snd_ne, "БО", R.raw.snd_bo, "ГА", R.raw.snd_ha),
                new BalloonTask("МУ", R.raw.snd_mu, "ХА", R.raw.snd_kha, "ЗА", R.raw.snd_za),
                new BalloonTask("НІС", R.raw.word_nis, "РОТ", R.raw.word_rot, "ОКО", R.raw.word_oko),
                new BalloonTask("СУП", R.raw.word_sup, "ЧАЙ", R.raw.word_chai, "ЛІД", R.raw.word_lid),
                new BalloonTask("ЛАПА", R.raw.word_lapa, "РУКА", R.raw.word_ruka, "НОГА", R.raw.word_noha),
                new BalloonTask("ЛЯЛЯ", R.raw.word_lialia, "КИЦЯ", R.raw.word_kytsia, "МИША", R.raw.word_mysha),
                new BalloonTask("ЗИМА", R.raw.word_zyma, "ЛІТО", R.raw.word_lito, "НЕБО", R.raw.word_nebo),
                new BalloonTask("МОРЕ", R.raw.word_more, "ГОРА", R.raw.word_hora, "МИЛО", R.raw.word_mylo),
                new BalloonTask("БАНАН", R.raw.word_banan, "ЛИМОН", R.raw.word_lymon, "КАВУН", R.raw.word_kavun),
                new BalloonTask("КОТИК", R.raw.word_kotyk, "ПЕСИК", R.raw.word_pesyk, "РАНОК", R.raw.word_ranok),
                new BalloonTask("МАШИНА", R.raw.word_mashyna, "РАКЕТА", R.raw.word_raketa, "КОРОВА", R.raw.word_korova),
                new BalloonTask("МАЛИНА", R.raw.word_malyna, "МОЛОКО", R.raw.word_moloko, "ДИНЯ", R.raw.word_dynia)
        );
    }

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
                        "ҐАВА", R.drawable.img_crow, R.raw.word_gava),
                new SyllableTrainTask("ЛА", R.raw.snd_la, "ПА", R.raw.snd_pa,
                        "КО", R.raw.snd_ko, "СУ", R.raw.snd_su,
                        "ЛАПА", R.drawable.img_paw, R.raw.word_lapa),
                new SyllableTrainTask("РУ", R.raw.snd_ru, "КА", R.raw.snd_ka,
                        "БА", R.raw.snd_ba, "ТО", R.raw.snd_to,
                        "РУКА", R.drawable.img_hand, R.raw.word_ruka),
                new SyllableTrainTask("НО", R.raw.snd_no, "ГА", R.raw.snd_ha,
                        "МА", R.raw.snd_ma, "ЛО", R.raw.snd_lo,
                        "НОГА", R.drawable.img_leg, R.raw.word_noha),
                new SyllableTrainTask("КО", R.raw.snd_ko, "ЗА", R.raw.snd_za,
                        "ША", R.raw.snd_sha, "ЛІ", R.raw.snd_li,
                        "КОЗА", R.drawable.img_goat, R.raw.word_koza),
                new SyllableTrainTask("МИ", R.raw.snd_my, "ША", R.raw.snd_sha,
                        "ДА", R.raw.snd_da, "РИ", R.raw.snd_ry,
                        "МИША", R.drawable.img_mouse, R.raw.word_mysha),
                new SyllableTrainTask("КИ", R.raw.snd_ky, "ЦЯ", R.raw.snd_tsia,
                        "ВА", R.raw.snd_va, "ДО", R.raw.snd_do,
                        "КИЦЯ", R.drawable.img_kitty, R.raw.word_kytsia),
                new SyllableTrainTask("ЛЯ", R.raw.snd_lia, "ЛЯ", R.raw.snd_lia,
                        "КО", R.raw.snd_ko, "БА", R.raw.snd_ba,
                        "ЛЯЛЯ", R.drawable.img_doll, R.raw.word_lialia),
                new SyllableTrainTask("ЗИ", R.raw.snd_zi, "МА", R.raw.snd_ma,
                        "ТО", R.raw.snd_to, "СУ", R.raw.snd_su,
                        "ЗИМА", R.drawable.img_winter, R.raw.word_zyma),
                new SyllableTrainTask("ЛІ", R.raw.snd_li, "ТО", R.raw.snd_to,
                        "БА", R.raw.snd_ba, "ША", R.raw.snd_sha,
                        "ЛІТО", R.drawable.img_summer, R.raw.word_lito),
                new SyllableTrainTask("НЕ", R.raw.snd_ne, "БО", R.raw.snd_bo,
                        "КА", R.raw.snd_ka, "РИ", R.raw.snd_ry,
                        "НЕБО", R.drawable.img_sky, R.raw.word_nebo),
                new SyllableTrainTask("МО", R.raw.snd_mo, "РЕ", R.raw.snd_re,
                        "ВА", R.raw.snd_va, "ЛО", R.raw.snd_lo,
                        "МОРЕ", R.drawable.img_sea, R.raw.word_more),
                new SyllableTrainTask("ГО", R.raw.snd_ho, "РА", R.raw.snd_ra,
                        "МА", R.raw.snd_ma, "ТО", R.raw.snd_to,
                        "ГОРА", R.drawable.img_mountain, R.raw.word_hora),
                new SyllableTrainTask("МУ", R.raw.snd_mu, "ХА", R.raw.snd_kha,
                        "БА", R.raw.snd_ba, "СО", R.raw.snd_so,
                        "МУХА", R.drawable.img_fly, R.raw.word_mukha),
                new SyllableTrainTask("МИ", R.raw.snd_my, "ЛО", R.raw.snd_lo,
                        "ДА", R.raw.snd_da, "ША", R.raw.snd_sha,
                        "МИЛО", R.drawable.img_soap, R.raw.word_mylo)
        );
    }

    /**
     * Єдиний алгоритм складових дуг українського Букваря (враховує відкриті склади та збіги шумний + сонорний: Я-БЛУ-КО).
     */
    public static List<int[]> computeUkrainianSyllableSpans(String word) {
        List<int[]> spans = new ArrayList<>();
        if (word == null || word.isEmpty()) return spans;

        int n = word.length();
        List<Integer> vowelPositions = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (isVowel(String.valueOf(word.charAt(i)))) {
                vowelPositions.add(i);
            }
        }

        if (vowelPositions.size() <= 1) {
            spans.add(new int[]{0, n - 1});
            return spans;
        }

        int start = 0;
        for (int vIdx = 0; vIdx < vowelPositions.size(); vIdx++) {
            if (vIdx == vowelPositions.size() - 1) {
                spans.add(new int[]{start, n - 1});
            } else {
                int v1 = vowelPositions.get(vIdx);
                int v2 = vowelPositions.get(vIdx + 1);
                int consonantsBetween = v2 - v1 - 1;
                int end;
                if (consonantsBetween <= 1) {
                    end = v1;
                } else {
                    char c1 = word.charAt(v1 + 1);
                    char c2 = word.charAt(v1 + 2);
                    // Якщо перший у збігу не сонорний і не 'Й', а другий сонорний (напр. БЛ у Я-БЛУ-КО), обидва йдуть до наступного складу
                    if (consonantsBetween == 2 && !SONORANTS.contains(c1) && c1 != '\'' && SONORANTS.contains(c2)) {
                        end = v1;
                    } else {
                        end = v1 + 1;
                        if (end + 1 < n && word.charAt(end) == '\'') {
                            end = v1;
                        } else if (end + 1 < n && word.charAt(end + 1) == '\'') {
                            end = end + 1;
                        }
                    }
                }
                spans.add(new int[]{start, end});
                start = end + 1;
            }
        }
        return spans;
    }

    /**
     * Складове озвучення слова за методикою українського Букваря:
     * МА-ЛИ-НА ➔ [МА, ЛИ, НА], КІТ ➔ [КІ, Т], БА-НАН ➔ [БА, НА, Н], О-СА ➔ [О, СА].
     */
    public static List<ReadingChunk> computeWordReadingChunks(String word) {
        List<ReadingChunk> chunks = new ArrayList<>();
        if (word == null || word.isEmpty()) return chunks;
        List<int[]> spans = computeUkrainianSyllableSpans(word);
        for (int[] span : spans) {
            int s = span[0];
            int e = span[1];
            String syl = word.substring(s, e + 1);
            int sylRes = getSyllableSoundRes(syl);
            if (sylRes != 0) {
                chunks.add(new ReadingChunk(s, e, syl, sylRes));
            } else if (syl.length() == 1) {
                chunks.add(new ReadingChunk(s, e, syl, getPhonemeSoundRes(syl)));
            } else if (syl.length() >= 3 && getSyllableSoundRes(syl.substring(0, 2)) != 0) {
                String openCv = syl.substring(0, 2);
                chunks.add(new ReadingChunk(s, s + 1, openCv, getSyllableSoundRes(openCv)));
                for (int k = s + 2; k <= e; k++) {
                    String ch = String.valueOf(word.charAt(k));
                    chunks.add(new ReadingChunk(k, k, ch, getPhonemeSoundRes(ch)));
                }
            } else {
                for (int k = s; k <= e; k++) {
                    String ch = String.valueOf(word.charAt(k));
                    chunks.add(new ReadingChunk(k, k, ch, getPhonemeSoundRes(ch)));
                }
            }
        }
        return chunks;
    }
}
