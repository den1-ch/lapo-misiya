package com.reading.pawreading.data;

import com.reading.pawreading.R;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Каталог попередньо згенерованих студійних аудіокліпів голосом Тосі (Achird)
 * для 30 популярних українських імен дітей (15 дівчаток + 15 хлопчиків) — Рівень 1 (data/).
 * Використовується як Пріоритет 0 перед системним TTS та складовим фолбеком.
 */
public final class ChildNameAudioCatalog {

    private static final Map<String, Integer> STUDIO_AUDIO_BY_NAME;

    static {
        Map<String, Integer> m = new LinkedHashMap<>();
        // 15 імен дівчаток
        m.put("МАРІЧКА", R.raw.name_marichka);
        m.put("МАРІЯ", R.raw.name_mariia);
        m.put("АННА", R.raw.name_anna);
        m.put("СОНЯ", R.raw.name_sonia);
        m.put("ОЛЕНА", R.raw.name_olena);
        m.put("ДАРИНА", R.raw.name_daryna);
        m.put("ПОЛІНА", R.raw.name_polina);
        m.put("АЛІСА", R.raw.name_alisa);
        m.put("ЗЛАТА", R.raw.name_zlata);
        m.put("МІЛАНА", R.raw.name_milana);
        m.put("СОЛОМІЯ", R.raw.name_solomiia);
        m.put("ВЕРОНІКА", R.raw.name_veronika);
        m.put("ВІКТОРІЯ", R.raw.name_viktoriia);
        m.put("КАТЯ", R.raw.name_katia);
        m.put("НАСТЯ", R.raw.name_nastia);
        // 15 імен хлопчиків
        m.put("МАКСИМ", R.raw.name_maksym);
        m.put("АРТЕМ", R.raw.name_artem);
        m.put("МАТВІЙ", R.raw.name_matvii);
        m.put("ІВАН", R.raw.name_ivan);
        m.put("ОЛЕКСАНДР", R.raw.name_oleksandr);
        m.put("ДАНИЛО", R.raw.name_danylo);
        m.put("БОГДАН", R.raw.name_bohdan);
        m.put("МАРК", R.raw.name_mark);
        m.put("НАЗАР", R.raw.name_nazar);
        m.put("ТАРАС", R.raw.name_taras);
        m.put("ТИМУР", R.raw.name_tymur);
        m.put("ДМИТРО", R.raw.name_dmytro);
        m.put("ЛУКА", R.raw.name_luka);
        m.put("РОМАН", R.raw.name_roman);
        m.put("АНДРІЙ", R.raw.name_andrii);
        STUDIO_AUDIO_BY_NAME = Collections.unmodifiableMap(m);
    }

    private ChildNameAudioCatalog() {
    }

    /**
     * Повертає ідентифікатор аудіоресурсу name_*.wav для вказаного імені або 0, якщо студійного кліпу немає.
     */
    public static int findStudioAudioResId(String rawName) {
        String normalized = ChildProfileStore.normalizeName(rawName);
        Integer resId = STUDIO_AUDIO_BY_NAME.get(normalized);
        return resId != null ? resId : 0;
    }

    public static boolean hasStudioAudio(String rawName) {
        return findStudioAudioResId(rawName) != 0;
    }

    public static Map<String, Integer> getAllEntries() {
        return STUDIO_AUDIO_BY_NAME;
    }
}
