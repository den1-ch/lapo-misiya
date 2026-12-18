package com.reading.pawreading.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;

import com.reading.pawreading.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * Локальне сховище «Сімейних фото» (ТАТО / МАМА / БАБА / ДІДО / БРАТИК) — Рівень 1 (data/).
 * - Зберігає портрети виключно у внутрішній директорії context.getFilesDir()/family_photos/
 * - Нуль мережевих запитів, нуль зовнішніх дозволів (працює з Android Photo Picker)
 * - Автоматичний центр-кроп у круг 256×256 із золотою медальйонною рамкою та збереження у PNG
 *   (повне очищення всіх EXIF/GPS-метаданих вихідного файлу)
 */
public final class FamilyPhotoStore {

    public static final String KEY_DAD = "img_dad";
    public static final String KEY_MOM = "img_mom";
    public static final String KEY_GRANDMA = "img_grandma";
    public static final String KEY_GRANDPA = "img_grandpa";
    public static final String KEY_BROTHER = "img_brother";

    public static final String PHOTOS_SUBDIR = "family_photos";
    public static final int PORTRAIT_SIZE_PX = 256;
    private static final int DECODE_MAX_EDGE_PX = 512;
    private static final float INNER_MARGIN_PX = 14f;

    public static final class PortraitSlot {
        public final String key;
        public final String word;
        public final String label;
        public final int defaultDrawableRes;

        public PortraitSlot(String key, String word, String label, int defaultDrawableRes) {
            this.key = key;
            this.word = word;
            this.label = label;
            this.defaultDrawableRes = defaultDrawableRes;
        }
    }

    private static final List<PortraitSlot> SLOTS = Collections.unmodifiableList(Arrays.asList(
            new PortraitSlot(KEY_DAD, "ТАТО", "Тато", R.drawable.img_dad),
            new PortraitSlot(KEY_MOM, "МАМА", "Мама", R.drawable.img_mom),
            new PortraitSlot(KEY_GRANDMA, "БАБА", "Баба", R.drawable.img_grandma),
            new PortraitSlot(KEY_GRANDPA, "ДІДО", "Дідо", R.drawable.img_grandpa),
            new PortraitSlot(KEY_BROTHER, "БРАТИК", "Братик", R.drawable.img_brother)
    ));

    private static FamilyPhotoStore instance;

    private final File photosDir;
    private final Object fileLock = new Object();
    private final Object cacheLock = new Object();
    private final Map<String, Bitmap> bitmapCache = new HashMap<>();
    private ExecutorService ioExecutor;

    public FamilyPhotoStore(File photosDir) {
        this.photosDir = photosDir;
    }

    public static synchronized FamilyPhotoStore getInstance(Context context) {
        if (instance == null) {
            File dir = new File(context.getApplicationContext().getFilesDir(), PHOTOS_SUBDIR);
            instance = new FamilyPhotoStore(dir);
        }
        return instance;
    }

    static synchronized void resetInstanceForTesting() {
        if (instance != null) {
            instance.shutdownIoExecutor();
            instance = null;
        }
    }

    private synchronized ExecutorService getIoExecutor() {
        if (ioExecutor == null || ioExecutor.isShutdown()) {
            ioExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "paw-family-photo-io");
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

    public void loadBitmapAsync(String key, Consumer<Bitmap> onLoaded) {
        if (!isValidKey(key) || onLoaded == null) return;
        try {
            getIoExecutor().execute(() -> onLoaded.accept(loadBitmap(key)));
        } catch (RejectedExecutionException ignored) {
            // Ігноруємо при зупинці пулу під час завершення
        }
    }

    public static List<PortraitSlot> getSlots() {
        return SLOTS;
    }

    public static boolean isValidKey(String key) {
        return KEY_DAD.equals(key)
                || KEY_MOM.equals(key)
                || KEY_GRANDMA.equals(key)
                || KEY_GRANDPA.equals(key)
                || KEY_BROTHER.equals(key);
    }

    public static String keyForDrawableRes(int drawableResId) {
        if (drawableResId == R.drawable.img_dad) return KEY_DAD;
        if (drawableResId == R.drawable.img_mom) return KEY_MOM;
        if (drawableResId == R.drawable.img_grandma) return KEY_GRANDMA;
        if (drawableResId == R.drawable.img_grandpa) return KEY_GRANDPA;
        if (drawableResId == R.drawable.img_brother) return KEY_BROTHER;
        return null;
    }

    /**
     * Обчислює прямокутник центр-кропу [left, top, right, bottom] усередині полотна 256×256
     * (для вертикальних портретів злегка піднімає фокус до yFocus=0.42, паритет з iPadOS).
     */
    public static float[] computePortraitDrawRect(int srcWidth, int srcHeight) {
        int safeW = Math.max(1, srcWidth);
        int safeH = Math.max(1, srcHeight);
        float half = PORTRAIT_SIZE_PX * 0.5f;
        float targetBox = (half - INNER_MARGIN_PX) * 2f;
        float scale = Math.max(targetBox / safeW, targetBox / safeH);
        float drawW = safeW * scale;
        float drawH = safeH * scale;
        float dx = half - drawW * 0.5f;
        float yFocus = (safeH > safeW * 1.12f) ? 0.42f : 0.5f;
        float dy = half - drawH * yFocus;
        return new float[]{dx, dy, dx + drawW, dy + drawH};
    }

    public File getPhotosDir() {
        return photosDir;
    }

    public File getPhotoFile(String key) {
        if (!isValidKey(key)) return null;
        return new File(photosDir, key + ".png");
    }

    public boolean hasCustomPhoto(String key) {
        synchronized (fileLock) {
            File file = getPhotoFile(key);
            return file != null && file.isFile() && file.length() > 0L;
        }
    }

    public boolean hasCustomPhotoForDrawable(int drawableResId) {
        String key = keyForDrawableRes(drawableResId);
        return key != null && hasCustomPhoto(key);
    }

    /**
     * Повертає кешований у пам’яті Bitmap без дискового I/O та без блокування на fileLock (безпечно для Main Thread).
     */
    public Bitmap getCachedBitmap(String key) {
        if (!isValidKey(key)) return null;
        synchronized (cacheLock) {
            Bitmap cached = bitmapCache.get(key);
            if (cached != null && cached.isRecycled()) {
                bitmapCache.remove(key);
                return null;
            }
            return cached;
        }
    }

    public Bitmap loadBitmap(String key) {
        if (!isValidKey(key)) return null;
        Bitmap cached = getCachedBitmap(key);
        if (cached != null) {
            return cached;
        }
        synchronized (fileLock) {
            cached = getCachedBitmap(key);
            if (cached != null) {
                return cached;
            }
            File file = getPhotoFile(key);
            if (file == null || !file.isFile() || file.length() <= 0L) {
                synchronized (cacheLock) {
                    bitmapCache.remove(key);
                }
                return null;
            }
            Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (decoded != null) {
                synchronized (cacheLock) {
                    bitmapCache.put(key, decoded);
                }
            }
            return decoded;
        }
    }

    public Bitmap loadBitmapForDrawable(int drawableResId) {
        String key = keyForDrawableRes(drawableResId);
        return key != null ? loadBitmap(key) : null;
    }

    /**
     * Декодує зображення з Uri (Android Photo Picker), виконує центр-кроп 256×256 із золотою рамкою
     * та зберігає чистий PNG (без EXIF/GPS-метаданих) у внутрішній пам’яті застосунку.
     */
    public boolean savePhotoFromUri(Context context, String key, Uri sourceUri) {
        if (context == null || sourceUri == null || !isValidKey(key)) {
            return false;
        }
        Bitmap medallion = null;
        boolean committed = false;
        try {
            medallion = decodeAndCropPortrait(context.getContentResolver(), sourceUri);
            if (medallion == null) {
                return false;
            }
            synchronized (fileLock) {
                if (!writePngAtomically(key, medallion)) {
                    return false;
                }
                synchronized (cacheLock) {
                    bitmapCache.put(key, medallion);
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

    /**
     * Спільний конвеєр декодування + центр-кропу 256×256 із золотою рамкою (використовується також у ChildProfileStore).
     */
    static Bitmap decodeAndCropPortrait(ContentResolver resolver, Uri sourceUri) throws IOException {
        if (resolver == null || sourceUri == null) return null;
        Bitmap source = null;
        try {
            source = decodeScaledSource(resolver, sourceUri);
            if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) {
                return null;
            }
            return renderCircularMedallion(source);
        } finally {
            if (source != null && !source.isRecycled()) {
                source.recycle();
            }
        }
    }

    public boolean deletePhoto(String key) {
        if (!isValidKey(key)) return false;
        synchronized (fileLock) {
            synchronized (cacheLock) {
                bitmapCache.remove(key);
            }
            File file = getPhotoFile(key);
            return file == null || !file.exists() || file.delete();
        }
    }

    public void deleteAllPhotos() {
        synchronized (fileLock) {
            synchronized (cacheLock) {
                bitmapCache.clear();
            }
            for (PortraitSlot slot : SLOTS) {
                File file = getPhotoFile(slot.key);
                if (file != null && file.exists()) file.delete();
            }
        }
    }

    private boolean writePngAtomically(String key, Bitmap bitmap) {
        File target = getPhotoFile(key);
        if (target == null) return false;
        return writePngAtomicallyToFile(photosDir, target.getName(), bitmap);
    }

    static boolean writePngAtomicallyToFile(File dir, String fileName, Bitmap bitmap) {
        if (dir == null || fileName == null || bitmap == null) return false;
        if (!dir.exists() && !dir.mkdirs()) return false;
        File target = new File(dir, fileName);
        File temp = new File(dir, fileName + ".tmp");
        boolean moved = false;
        try {
            try (FileOutputStream fos = new FileOutputStream(temp)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                    return false;
                }
                fos.flush();
            }
            moveTempToTarget(temp.toPath(), target.toPath());
            moved = true;
            return true;
        } catch (IOException ignored) {
            return false;
        } finally {
            if (!moved && temp.isFile()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        }
    }

    static void moveTempToTarget(java.nio.file.Path temp, java.nio.file.Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException | UnsupportedOperationException ignored) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Bitmap decodeScaledSource(ContentResolver resolver, Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.Source src = ImageDecoder.createSource(resolver, uri);
            return ImageDecoder.decodeBitmap(src, (decoder, info, s) -> {
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int maxEdge = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                if (maxEdge > DECODE_MAX_EDGE_PX) {
                    decoder.setTargetSampleSize(Math.max(1, maxEdge / DECODE_MAX_EDGE_PX));
                }
            });
        }
        return decodeLegacySource(resolver, uri);
    }

    private static Bitmap decodeLegacySource(ContentResolver resolver, Uri uri) throws IOException {
        int orientation = readExifOrientation(resolver, uri);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) return null;
            BitmapFactory.decodeStream(is, null, bounds);
        }
        int sampleSize = 1;
        int maxEdge = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxEdge / sampleSize > DECODE_MAX_EDGE_PX * 2) sampleSize *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sampleSize;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) return null;
            decoded = BitmapFactory.decodeStream(is, null, opts);
        }
        return applyExifOrientation(decoded, orientation);
    }

    private static int readExifOrientation(ContentResolver resolver, Uri uri) {
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) return ExifInterface.ORIENTATION_NORMAL;
            return new ExifInterface(is).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception ignored) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    private static Bitmap applyExifOrientation(Bitmap src, int orientation) {
        if (src == null || orientation == ExifInterface.ORIENTATION_NORMAL
                || orientation == ExifInterface.ORIENTATION_UNDEFINED) {
            return src;
        }
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.setScale(-1f, 1f); break;
            case ExifInterface.ORIENTATION_ROTATE_180: m.setRotate(180f); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.setScale(1f, -1f); break;
            case ExifInterface.ORIENTATION_TRANSPOSE: m.setRotate(90f); m.postScale(-1f, 1f); break;
            case ExifInterface.ORIENTATION_ROTATE_90: m.setRotate(90f); break;
            case ExifInterface.ORIENTATION_TRANSVERSE: m.setRotate(270f); m.postScale(-1f, 1f); break;
            case ExifInterface.ORIENTATION_ROTATE_270: m.setRotate(270f); break;
            default: return src;
        }
        Bitmap rotated = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        if (rotated != src) src.recycle();
        return rotated;
    }

    private static Bitmap renderCircularMedallion(Bitmap source) {
        int size = PORTRAIT_SIZE_PX;
        float half = size * 0.5f;
        float innerRadius = half - INNER_MARGIN_PX;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);

        canvas.save();
        Path clipPath = new Path();
        clipPath.addCircle(half, half, innerRadius, Path.Direction.CW);
        canvas.clipPath(clipPath);
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(Color.parseColor("#FFFBEB"));
        canvas.drawRect(0f, 0f, size, size, bgPaint);

        float[] r = computePortraitDrawRect(source.getWidth(), source.getHeight());
        Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(source, null, new RectF(r[0], r[1], r[2], r[3]), imgPaint);
        canvas.restore();

        // Охайний білий внутрішній обідок + тепла золота медальйонна рамка (паритет з iPadOS)
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(4f);
        ring.setColor(Color.WHITE);
        canvas.drawCircle(half, half, innerRadius + 1f, ring);

        ring.setStrokeWidth(9f);
        ring.setShader(new LinearGradient(0f, 0f, size, size,
                new int[]{Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Color.parseColor("#D97706")},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(half, half, half - 6f, ring);
        return out;
    }
}
