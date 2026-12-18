package com.reading.pawreading.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.reading.pawreading.R;
import com.reading.pawreading.data.model.WordTask;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * Локальне сховище профілю дитини («Ім’я та фото дитини в іграх») — Рівень 1 (data/).
 * - Зберігає ім’я та режим озвучки в окремому SharedPreferences (`paw_reading_child_profile`),
 *   не змінюючи `paw_reading_progress` та `filesDir/family_photos/`
 * - Зберігає опційне фото в `filesDir/child_profile/img_child.png` (256×256, круглий кроп, без EXIF)
 * - Валідує 2..9 українських літер за 28 фонемами LevelRepository та генерує динамічний WordTask
 */
public final class ChildProfileStore {

    public static final String PREFS_NAME = "paw_reading_child_profile";
    public static final String KEY_NAME = "child_name";
    public static final String KEY_SPEECH_MODE = "speech_mode";
    public static final String PHOTO_SUBDIR = "child_profile";
    public static final String KEY_CHILD = "img_child";
    public static final String PHOTO_FILENAME = "img_child.png";
    public static final String SPEECH_MODE_AUTO = "auto";
    public static final String SPEECH_MODE_SYLLABLES = "syllables";
    public static final int MIN_NAME_LENGTH = 2;
    public static final int MAX_NAME_LENGTH = 9;

    private static final Locale UK_LOCALE = Locale.forLanguageTag("uk-UA");
    private static final String UKRAINIAN_ALPHABET = "АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯ";
    private static final String[] DISTRACTOR_VOWELS = {"О", "А", "У", "І", "И", "Е", "Я", "Ї"};

    public static final class Profile {
        public final String name;
        public final String speechMode;

        public Profile(String name, String speechMode) {
            this.name = name;
            this.speechMode = normalizeSpeechMode(speechMode);
        }
    }

    public static final class ValidationResult {
        public final boolean valid;
        public final String normalized;
        public final String error;
        public final List<String> unsupportedLetters;

        public ValidationResult(boolean valid, String normalized, String error, List<String> unsupportedLetters) {
            this.valid = valid;
            this.normalized = normalized;
            this.error = error;
            this.unsupportedLetters = Collections.unmodifiableList(unsupportedLetters);
        }
    }

    private static ChildProfileStore instance;

    private final SharedPreferences prefs;
    private final File photoDir;
    private final Object fileLock = new Object();
    private final Object cacheLock = new Object();
    private Bitmap cachedBitmap;
    private ExecutorService ioExecutor;

    public ChildProfileStore(SharedPreferences prefs, File photoDir) {
        this.prefs = prefs;
        this.photoDir = photoDir;
    }

    public static synchronized ChildProfileStore getInstance(Context context) {
        if (instance == null) {
            Context app = context.getApplicationContext();
            SharedPreferences sp = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            File dir = new File(app.getFilesDir(), PHOTO_SUBDIR);
            instance = new ChildProfileStore(sp, dir);
        }
        return instance;
    }

    public static synchronized void resetInstanceForTesting() {
        if (instance != null) {
            instance.shutdownIoExecutor();
            instance = null;
        }
    }

    private synchronized ExecutorService getIoExecutor() {
        if (ioExecutor == null || ioExecutor.isShutdown()) {
            ioExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "paw-child-profile-io");
                t.setDaemon(true);
                return t;
            });
        }
        return ioExecutor;
    }

    private synchronized void shutdownIoExecutor() {
        if (ioExecutor != null) {
            ioExecutor.shutdownNow();
            ioExecutor = null;
        }
    }

    public static String normalizeName(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(UK_LOCALE);
    }

    public static String normalizeSpeechMode(String raw) {
        return SPEECH_MODE_SYLLABLES.equals(raw) ? SPEECH_MODE_SYLLABLES : SPEECH_MODE_AUTO;
    }

    public static ValidationResult validateName(String raw) {
        String normalized = normalizeName(raw);
        if (normalized.isEmpty()) {
            return new ValidationResult(
                    false, "", "Введіть ім’я дитини (від 2 до 9 українських літер).", Collections.emptyList()
            );
        }

        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (UKRAINIAN_ALPHABET.indexOf(ch) < 0) {
                return new ValidationResult(
                        false, normalized,
                        "Використовуйте лише українські літери (без цифр, пробілів і знаків).",
                        Collections.emptyList()
                );
            }
        }

        if (normalized.length() < MIN_NAME_LENGTH) {
            return new ValidationResult(
                    false, normalized,
                    "Ім’я має містити щонайменше " + MIN_NAME_LENGTH + " літери.",
                    Collections.emptyList()
            );
        }

        if (normalized.length() > MAX_NAME_LENGTH) {
            return new ValidationResult(
                    false, normalized,
                    "Ім’я має містити не більше " + MAX_NAME_LENGTH + " літер.",
                    Collections.emptyList()
            );
        }

        List<String> unsupported = new ArrayList<>();
        for (int i = 0; i < normalized.length(); i++) {
            String letter = String.valueOf(normalized.charAt(i));
            if (LevelRepository.getPhonemeSoundRes(letter) == R.raw.snd_pop && !unsupported.contains(letter)) {
                unsupported.add(letter);
            }
        }
        if (!unsupported.isEmpty()) {
            String msg = unsupported.size() == 1
                    ? "Літера «" + unsupported.get(0) + "» поки не підтримується в озвучці Букваря."
                    : "Літери «" + String.join(", ", unsupported) + "» поки не підтримуються в озвучці Букваря.";
            return new ValidationResult(false, normalized, msg, unsupported);
        }

        for (WordTask existing : LevelRepository.getAllWordTasks()) {
            if (normalized.equals(existing.getTargetWord())) {
                return new ValidationResult(
                        false, normalized,
                        "Слово «" + normalized + "» вже є в основному словнику гри.",
                        Collections.emptyList()
                );
            }
        }

        return new ValidationResult(true, normalized, null, Collections.emptyList());
    }

    public static int resolveRoundForLength(int length) {
        if (length <= 3) return 1;
        if (length == 4) return 2;
        if (length == 5) return 4;
        return 5;
    }

    public static String pickDistractorVowel(String normalizedName) {
        Set<String> present = new HashSet<>();
        if (normalizedName != null) {
            for (int i = 0; i < normalizedName.length(); i++) {
                present.add(String.valueOf(normalizedName.charAt(i)));
            }
        }
        for (String vowel : DISTRACTOR_VOWELS) {
            if (LevelRepository.isVowel(vowel) && !present.contains(vowel)) {
                return vowel;
            }
        }
        return "О";
    }

    public static WordTask buildWordTaskForName(String normalizedName) {
        int round = resolveRoundForLength(normalizedName.length());
        String distractor = pickDistractorVowel(normalizedName);
        return new WordTask(
                round,
                normalizedName,
                distractor,
                R.drawable.img_child,
                0,
                "family_home",
                "WARM_HEARTS"
        );
    }

    public static boolean isCustomChildTask(WordTask task) {
        return task != null && task.getWordAudioResId() == 0 && task.getImageResId() == R.drawable.img_child;
    }

    public Profile getProfile() {
        String storedName = prefs.getString(KEY_NAME, null);
        if (storedName == null || storedName.isEmpty()) return null;
        ValidationResult check = validateName(storedName);
        if (!check.valid) return null;
        String mode = normalizeSpeechMode(prefs.getString(KEY_SPEECH_MODE, SPEECH_MODE_AUTO));
        return new Profile(check.normalized, mode);
    }

    public boolean hasProfile() {
        return getProfile() != null;
    }

    public String getSpeechMode() {
        return normalizeSpeechMode(prefs.getString(KEY_SPEECH_MODE, SPEECH_MODE_AUTO));
    }

    public ValidationResult saveProfile(String rawName, String speechMode) {
        ValidationResult check = validateName(rawName);
        if (!check.valid) {
            return check;
        }
        String mode = normalizeSpeechMode(speechMode);
        prefs.edit()
                .putString(KEY_NAME, check.normalized)
                .putString(KEY_SPEECH_MODE, mode)
                .apply();
        return check;
    }

    public void setSpeechMode(String speechMode) {
        if (!hasProfile()) return;
        prefs.edit().putString(KEY_SPEECH_MODE, normalizeSpeechMode(speechMode)).apply();
    }

    public void clearProfile() {
        prefs.edit().remove(KEY_NAME).remove(KEY_SPEECH_MODE).apply();
        deletePhoto();
    }

    public WordTask getWordTask() {
        Profile p = getProfile();
        return p != null ? buildWordTaskForName(p.name) : null;
    }

    public File getPhotoDir() {
        return photoDir;
    }

    public File getPhotoFile() {
        return new File(photoDir, PHOTO_FILENAME);
    }

    public boolean hasCustomPhoto() {
        synchronized (fileLock) {
            File file = getPhotoFile();
            return file.isFile() && file.length() > 0L;
        }
    }

    public Bitmap getCachedBitmap() {
        synchronized (cacheLock) {
            if (cachedBitmap != null && cachedBitmap.isRecycled()) {
                cachedBitmap = null;
                return null;
            }
            return cachedBitmap;
        }
    }

    public Bitmap loadBitmap() {
        Bitmap cached = getCachedBitmap();
        if (cached != null) return cached;
        synchronized (fileLock) {
            cached = getCachedBitmap();
            if (cached != null) return cached;
            File file = getPhotoFile();
            if (!file.isFile() || file.length() <= 0L) {
                synchronized (cacheLock) {
                    cachedBitmap = null;
                }
                return null;
            }
            Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (decoded != null) {
                synchronized (cacheLock) {
                    cachedBitmap = decoded;
                }
            }
            return decoded;
        }
    }

    public void loadBitmapAsync(Consumer<Bitmap> onLoaded) {
        if (onLoaded == null) return;
        try {
            getIoExecutor().execute(() -> onLoaded.accept(loadBitmap()));
        } catch (RejectedExecutionException ignored) {
            // Ігноруємо при зупинці пулу під час завершення
        }
    }

    public boolean savePhotoFromUri(Context context, Uri sourceUri) {
        if (context == null || sourceUri == null) return false;
        Bitmap medallion = null;
        boolean committed = false;
        try {
            medallion = FamilyPhotoStore.decodeAndCropPortrait(context.getContentResolver(), sourceUri);
            if (medallion == null) return false;
            synchronized (fileLock) {
                if (!FamilyPhotoStore.writePngAtomicallyToFile(photoDir, PHOTO_FILENAME, medallion)) {
                    return false;
                }
                synchronized (cacheLock) {
                    cachedBitmap = medallion;
                }
                committed = true;
                return true;
            }
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (!committed && medallion != null && !medallion.isRecycled()) {
                medallion.recycle();
            }
        }
    }

    public boolean deletePhoto() {
        synchronized (fileLock) {
            synchronized (cacheLock) {
                cachedBitmap = null;
            }
            File file = getPhotoFile();
            return !file.exists() || file.delete();
        }
    }

    public List<WordTask> getEffectiveAllWordTasks() {
        List<WordTask> result = new ArrayList<>(LevelRepository.getAllWordTasks());
        WordTask childTask = getWordTask();
        if (childTask != null) {
            result.add(childTask);
        }
        return result;
    }

    public List<WordTask> getEffectiveWordsForRound(int roundNumber) {
        List<WordTask> result = new ArrayList<>(LevelRepository.getWordsForRound(roundNumber));
        WordTask childTask = getWordTask();
        if (childTask != null && childTask.getRoundNumber() == roundNumber) {
            result.add(childTask);
        }
        return result;
    }

    public List<WordTask> getEffectiveWordsForTheme(String themeId) {
        List<WordTask> result = new ArrayList<>(LevelRepository.getWordsForTheme(themeId));
        WordTask childTask = getWordTask();
        if (childTask != null && (themeId == null || themeId.isEmpty() || "all".equals(themeId)
                || themeId.equals(childTask.getThemeId()))) {
            result.add(childTask);
        }
        return result;
    }

    public static int countUnlockedInTasks(List<WordTask> tasks, ProgressManager progressManager) {
        if (tasks == null || progressManager == null) return 0;
        int count = 0;
        for (WordTask t : tasks) {
            if (progressManager.isWordUnlocked(t.getTargetWord())) {
                count++;
            }
        }
        return count;
    }
}
