package com.reading.pawreading.data;

import android.content.ContentResolver;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.ExifInterface;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric-тести Рівня 1 для {@link FamilyPhotoStore} із реальною нативною графікою Skia:
 * {@code getInstance}, {@code savePhotoFromUri} (API 36 ImageDecoder та API 27 BitmapFactory + EXIF),
 * медальйон 256×256 PNG без EXIF, кеш у пам'яті та повне очищення при видаленні.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FamilyPhotoStoreRobolectricTest {

    private Context appContext;
    private File tmpRoot;
    private File photosDir;
    private FamilyPhotoStore store;

    @Before
    public void setUp() throws IOException {
        FamilyPhotoStore.resetInstanceForTesting();
        appContext = ApplicationProvider.getApplicationContext();
        tmpRoot = Files.createTempDirectory("paw_family_robolectric").toFile();
        photosDir = new File(tmpRoot, FamilyPhotoStore.PHOTOS_SUBDIR);
        store = new FamilyPhotoStore(photosDir);
    }

    @After
    public void tearDown() {
        FamilyPhotoStore.resetInstanceForTesting();
        deleteRecursively(tmpRoot);
    }

    @Test
    public void getInstanceReturnsSingletonPointingToFilesDirFamilyPhotos() {
        FamilyPhotoStore first = FamilyPhotoStore.getInstance(appContext);
        FamilyPhotoStore second = FamilyPhotoStore.getInstance(appContext);

        assertSame("getInstance повертає єдиний екземпляр", first, second);
        assertEquals(
                new File(appContext.getFilesDir(), FamilyPhotoStore.PHOTOS_SUBDIR),
                first.getPhotosDir()
        );
    }

    @Test
    public void savePhotoFromUriApi36CropsSmallAndLargeImagesTo256PngAndStripsExif() throws IOException {
        // 1. Мале альбомне зображення (<= 512px) із JPEG EXIF-заголовком
        File smallJpeg = writeTempImage("small_dad.jpg", makeJpegWithExif(300, 200, ExifInterface.ORIENTATION_NORMAL));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(smallJpeg)));

        File saved = store.getPhotoFile(FamilyPhotoStore.KEY_DAD);
        assertNotNull(saved);
        assertTrue(saved.isFile());
        assertFalse("Тимчасовий .png.tmp не повинен лишатися на диску",
                new File(photosDir, FamilyPhotoStore.KEY_DAD + ".png.tmp").exists());

        byte[] pngBytes = Files.readAllBytes(saved.toPath());
        assertPngHeaderWithoutExif(pngBytes);

        Bitmap cached = store.loadBitmap(FamilyPhotoStore.KEY_DAD);
        assertNotNull(cached);
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, cached.getWidth());
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, cached.getHeight());
        assertEquals("Кут за межами круглого медальйона прозорий", 0, Color.alpha(cached.getPixel(0, 0)));
        assertEquals("Центр медальйона непрозорий", 255, Color.alpha(cached.getPixel(128, 128)));

        // 2. Перезапис того ж ключа великим вертикальним фото (> 512px -> setTargetSampleSize)
        File largeJpeg = writeTempImage("large_dad.jpg", makeJpegWithExif(900, 1400, ExifInterface.ORIENTATION_ROTATE_90));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(largeJpeg)));

        Bitmap overwritten = store.loadBitmap(FamilyPhotoStore.KEY_DAD);
        assertNotNull(overwritten);
        assertNotSame("Перезапис оновлює кешований Bitmap", cached, overwritten);
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, overwritten.getWidth());
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, overwritten.getHeight());
        assertPngHeaderWithoutExif(Files.readAllBytes(saved.toPath()));
    }

    @Test
    public void loadBitmapAndDrawableUseMemoryCacheReloadWhenRecycledAndIgnoreCorruptFiles() throws IOException {
        File src = writeTempImage("mom.png", makePngBytes(400, 400));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_MOM, Uri.fromFile(src)));

        Bitmap first = store.loadBitmap(FamilyPhotoStore.KEY_MOM);
        Bitmap second = store.loadBitmap(FamilyPhotoStore.KEY_MOM);
        Bitmap byDrawable = store.loadBitmapForDrawable(R.drawable.img_mom);
        assertNotNull(first);
        assertSame("Повторне loadBitmap береться з bitmapCache", first, second);
        assertSame("loadBitmapForDrawable повертає той самий кешований Bitmap", first, byDrawable);
        assertNull("Несімейний drawable повертає null", store.loadBitmapForDrawable(R.drawable.img_cat));

        // Якщо кешований Bitmap утилізовано (recycled), loadBitmap декодує його повторно з диска
        first.recycle();
        Bitmap reloaded = store.loadBitmap(FamilyPhotoStore.KEY_MOM);
        assertNotNull(reloaded);
        assertFalse(reloaded.isRecycled());
        assertNotSame(first, reloaded);
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, reloaded.getWidth());

        // Холодне читання новим екземпляром із тієї самої директорії
        FamilyPhotoStore coldStore = new FamilyPhotoStore(photosDir);
        Bitmap coldLoaded = coldStore.loadBitmap(FamilyPhotoStore.KEY_MOM);
        assertNotNull(coldLoaded);
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, coldLoaded.getWidth());

        // Пошкоджений не-PNG файл повертає null і не ламає застосунок
        File corruptGrandma = store.getPhotoFile(FamilyPhotoStore.KEY_GRANDMA);
        assertNotNull(corruptGrandma);
        Files.write(corruptGrandma.toPath(), "not-an-image".getBytes(StandardCharsets.UTF_8));
        assertNull(store.loadBitmap(FamilyPhotoStore.KEY_GRANDMA));

        // Порожній 0-байтовий файл очищає застарілий запис кешу
        File momFile = store.getPhotoFile(FamilyPhotoStore.KEY_MOM);
        assertNotNull(momFile);
        reloaded.recycle();
        Files.write(momFile.toPath(), new byte[0]);
        assertNull(store.loadBitmap(FamilyPhotoStore.KEY_MOM));
    }

    @Test
    public void deletePhotoAndDeleteAllPhotosEvictMemoryCacheAndFiles() throws IOException {
        File dadSrc = writeTempImage("dad_del.png", makePngBytes(300, 300));
        File momSrc = writeTempImage("mom_del.png", makePngBytes(300, 300));
        File brotherSrc = writeTempImage("brother_del.png", makePngBytes(300, 300));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(dadSrc)));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_MOM, Uri.fromFile(momSrc)));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_BROTHER, Uri.fromFile(brotherSrc)));
        assertNotNull(store.loadBitmap(FamilyPhotoStore.KEY_DAD));
        assertNotNull(store.loadBitmap(FamilyPhotoStore.KEY_MOM));
        assertNotNull(store.loadBitmapForDrawable(R.drawable.img_brother));

        assertTrue(store.deletePhoto(FamilyPhotoStore.KEY_BROTHER));
        assertFalse(store.hasCustomPhoto(FamilyPhotoStore.KEY_BROTHER));
        assertNull(store.loadBitmapForDrawable(R.drawable.img_brother));

        assertTrue(store.deletePhoto(FamilyPhotoStore.KEY_DAD));
        assertFalse(store.hasCustomPhoto(FamilyPhotoStore.KEY_DAD));
        assertNull("deletePhoto має очищати не лише файл, а й bitmapCache",
                store.loadBitmap(FamilyPhotoStore.KEY_DAD));
        assertNotNull("Інше сімейне фото лишається в кеші та на диску",
                store.loadBitmap(FamilyPhotoStore.KEY_MOM));

        store.deleteAllPhotos();
        assertFalse(store.hasCustomPhoto(FamilyPhotoStore.KEY_MOM));
        assertNull("deleteAllPhotos очищає весь кеш", store.loadBitmap(FamilyPhotoStore.KEY_MOM));
    }

    @Test
    public void savePhotoFromUriRejectsInvalidArgumentsCorruptDataAndBlockedDirectory() throws IOException {
        File validPng = writeTempImage("valid.png", makePngBytes(200, 200));
        Uri validUri = Uri.fromFile(validPng);

        assertFalse(store.savePhotoFromUri(null, FamilyPhotoStore.KEY_DAD, validUri));
        assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, null));
        assertFalse(store.savePhotoFromUri(appContext, "../evil", validUri));

        // Битий вміст файлу
        File corrupt = writeTempImage("corrupt.jpg", "corrupted-bytes".getBytes(StandardCharsets.UTF_8));
        assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(corrupt)));
        assertFalse(store.hasCustomPhoto(FamilyPhotoStore.KEY_DAD));

        // Неіснуючий файл (IOException)
        File missing = new File(tmpRoot, "missing_file.jpg");
        assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(missing)));

        // Неможливість створити photosDir (шлях зайнято звичайним файлом)
        File blockedFile = new File(tmpRoot, "blocked_as_file");
        assertTrue(blockedFile.createNewFile());
        FamilyPhotoStore blockedStore = new FamilyPhotoStore(blockedFile);
        assertFalse(blockedStore.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, validUri));
    }

    @Test
    public void getCachedBitmapReadsOnlyMemoryCacheAndEvictsRecycledBitmaps() throws IOException {
        assertNull(store.getCachedBitmap("../evil"));
        assertNull(store.getCachedBitmap(FamilyPhotoStore.KEY_DAD));

        File src = writeTempImage("cache_mom.png", makePngBytes(300, 300));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_MOM, Uri.fromFile(src)));
        Bitmap warm = store.getCachedBitmap(FamilyPhotoStore.KEY_MOM);
        assertNotNull("Після збереження фото одразу доступне у getCachedBitmap()", warm);
        assertSame(warm, store.loadBitmap(FamilyPhotoStore.KEY_MOM));

        // Холодний екземпляр: файл є на диску, але getCachedBitmap() не виконує дисковий I/O
        FamilyPhotoStore coldStore = new FamilyPhotoStore(photosDir);
        assertTrue(coldStore.hasCustomPhoto(FamilyPhotoStore.KEY_MOM));
        assertNull("getCachedBitmap() не повинен декодувати з диска",
                coldStore.getCachedBitmap(FamilyPhotoStore.KEY_MOM));

        Bitmap decoded = coldStore.loadBitmap(FamilyPhotoStore.KEY_MOM);
        assertNotNull(decoded);
        assertSame(decoded, coldStore.getCachedBitmap(FamilyPhotoStore.KEY_MOM));

        // Утилізований Bitmap автоматично витісняється без дискового читання
        decoded.recycle();
        assertNull(coldStore.getCachedBitmap(FamilyPhotoStore.KEY_MOM));
    }

    @Test
    public void savePhotoFromUriPreservesExistingFileOnFailuresAndCatchesOutOfMemoryError() throws IOException {
        File firstSrc = writeTempImage("first_dad.png", makePngBytes(260, 260));
        File secondSrc = writeTempImage("second_dad.png", makePngBytes(360, 260));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(firstSrc)));

        File target = store.getPhotoFile(FamilyPhotoStore.KEY_DAD);
        assertNotNull(target);
        byte[] originalBytes = Files.readAllBytes(target.toPath());
        Bitmap originalCached = store.getCachedBitmap(FamilyPhotoStore.KEY_DAD);
        assertNotNull(originalCached);

        // 1. Збій декодування (биті байти) не пошкоджує попереднє фото
        File corrupt = writeTempImage("bad_overwrite.jpg", "broken-image".getBytes(StandardCharsets.UTF_8));
        assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(corrupt)));
        assertTrue("Попередній файл має лишитися ідентичним після збою декодування",
                Arrays.equals(originalBytes, Files.readAllBytes(target.toPath())));
        assertSame(originalCached, store.getCachedBitmap(FamilyPhotoStore.KEY_DAD));

        // 2. OutOfMemoryError (Throwable) перехоплюється без крашу, попереднє фото не втрачається
        Context oomContext = new ContextWrapper(appContext) {
            @Override
            public ContentResolver getContentResolver() {
                throw new OutOfMemoryError("simulated OOM during decode");
            }
        };
        assertFalse(store.savePhotoFromUri(oomContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(secondSrc)));
        assertTrue("Попередній файл має лишитися ідентичним після OutOfMemoryError",
                Arrays.equals(originalBytes, Files.readAllBytes(target.toPath())));
        assertSame(originalCached, store.getCachedBitmap(FamilyPhotoStore.KEY_DAD));

        // 3. Збій запису .png.tmp (шлях temp зайнятий непорожньою директорією) зберігає попередній target
        File blockingTempDir = new File(photosDir, FamilyPhotoStore.KEY_DAD + ".png.tmp");
        assertTrue(blockingTempDir.mkdirs());
        File sentinel = new File(blockingTempDir, "lock.txt");
        assertTrue(sentinel.createNewFile());
        try {
            assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(secondSrc)));
            assertTrue("Попередній файл не повинен видалятися при збої запису temp",
                    Arrays.equals(originalBytes, Files.readAllBytes(target.toPath())));
            assertSame(originalCached, store.getCachedBitmap(FamilyPhotoStore.KEY_DAD));
        } finally {
            deleteRecursively(blockingTempDir);
        }

        // 4. Збій Files.move (target зайнято непорожньою директорією): temp очищається, target не чіпається
        File grandmaDirTarget = store.getPhotoFile(FamilyPhotoStore.KEY_GRANDMA);
        assertNotNull(grandmaDirTarget);
        assertTrue(grandmaDirTarget.mkdirs());
        File keepFile = new File(grandmaDirTarget, "keep.txt");
        assertTrue(keepFile.createNewFile());
        try {
            assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_GRANDMA, Uri.fromFile(secondSrc)));
            assertFalse("Тимчасовий .png.tmp має видалятися при збої Files.move",
                    new File(photosDir, FamilyPhotoStore.KEY_GRANDMA + ".png.tmp").exists());
            assertTrue("Наявний target залишається неушкодженим при збої Files.move", keepFile.isFile());
        } finally {
            deleteRecursively(grandmaDirTarget);
        }

        // 5. Після усунення перешкоди нове фото успішно замінює попереднє через atomic move
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(secondSrc)));
        assertPngHeaderWithoutExif(Files.readAllBytes(target.toPath()));
        assertFalse(new File(photosDir, FamilyPhotoStore.KEY_DAD + ".png.tmp").exists());
    }

    @Test
    @Config(sdk = 27)
    public void legacyApi27DecodeHandlesDownsamplingAllExifOrientationsAndFallback() throws IOException {
        // Велике фото (1200×800 > 1024px) перевіряє цикл inSampleSize *= 2
        File large = writeTempImage("legacy_large.jpg", makeJpegWithExif(1200, 800, ExifInterface.ORIENTATION_NORMAL));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_GRANDPA, Uri.fromFile(large)));
        Bitmap largeOut = store.loadBitmap(FamilyPhotoStore.KEY_GRANDPA);
        assertNotNull(largeOut);
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, largeOut.getWidth());

        // Перевірка всіх 8 EXIF-орієнтацій (1..8) + UNDEFINED (0) на legacy-шляху
        int[] orientations = {
                ExifInterface.ORIENTATION_UNDEFINED,
                ExifInterface.ORIENTATION_NORMAL,
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL,
                ExifInterface.ORIENTATION_ROTATE_180,
                ExifInterface.ORIENTATION_FLIP_VERTICAL,
                ExifInterface.ORIENTATION_TRANSPOSE,
                ExifInterface.ORIENTATION_ROTATE_90,
                ExifInterface.ORIENTATION_TRANSVERSE,
                ExifInterface.ORIENTATION_ROTATE_270
        };
        for (int orientation : orientations) {
            byte[] jpegBytes = makeJpegWithExif(320, 200, orientation);
            int parsed = new ExifInterface(new ByteArrayInputStream(jpegBytes))
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, -1);
            assertEquals("Тестова фікстура має містити EXIF orientation=" + orientation, orientation, parsed);

            File f = writeTempImage("exif_" + orientation + ".jpg", jpegBytes);
            assertTrue("Legacy збереження для orientation=" + orientation,
                    store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(f)));
            Bitmap out = store.loadBitmap(FamilyPhotoStore.KEY_DAD);
            assertNotNull(out);
            assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, out.getWidth());
            assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, out.getHeight());
            assertNotEquals("Пікселі в центрі не порожні", 0, out.getPixel(128, 128));
        }

        // PNG без EXIF-тегів (гілка нормальної орієнтації) + неіснуючий файл + захист від OOM на API 27
        File plainPng = writeTempImage("legacy_plain.png", makePngBytes(240, 240));
        assertTrue(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_GRANDMA, Uri.fromFile(plainPng)));
        assertFalse(store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_GRANDMA,
                Uri.fromFile(new File(tmpRoot, "does_not_exist.jpg"))));
        Context oomApi27Context = new ContextWrapper(appContext) {
            @Override
            public ContentResolver getContentResolver() {
                throw new OutOfMemoryError("simulated API 27 OOM");
            }
        };
        assertFalse(store.savePhotoFromUri(oomApi27Context, FamilyPhotoStore.KEY_GRANDMA, Uri.fromFile(plainPng)));
    }

    @Test
    public void m2ConcurrentSaveDeleteAndReadMaintainCacheAndDiskInvariant() throws Exception {
        File src = writeTempImage("conc_dad.png", makePngBytes(200, 200));
        Uri srcUri = Uri.fromFile(src);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            tasks.add(() -> {
                for (int i = 0; i < 20; i++) {
                    store.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, srcUri);
                }
                return null;
            });
            tasks.add(() -> {
                for (int i = 0; i < 20; i++) {
                    store.deletePhoto(FamilyPhotoStore.KEY_DAD);
                }
                return null;
            });
            tasks.add(() -> {
                for (int i = 0; i < 40; i++) {
                    Bitmap b = store.getCachedBitmap(FamilyPhotoStore.KEY_DAD);
                    if (b != null) assertFalse(b.isRecycled());
                    store.hasCustomPhoto(FamilyPhotoStore.KEY_DAD);
                }
                return null;
            });
            tasks.add(() -> {
                for (int i = 0; i < 20; i++) {
                    store.loadBitmap(FamilyPhotoStore.KEY_DAD);
                }
                return null;
            });

            List<Future<Void>> futures = pool.invokeAll(tasks);
            for (Future<Void> f : futures) {
                f.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        // Після завершення конкурентних операцій .png.tmp відсутній, а RAM-кеш узгоджений із диском
        assertFalse(new File(photosDir, FamilyPhotoStore.KEY_DAD + ".png.tmp").exists());
        if (!store.hasCustomPhoto(FamilyPhotoStore.KEY_DAD)) {
            assertNull("Видалене фото не має лишатися привидом у bitmapCache",
                    store.getCachedBitmap(FamilyPhotoStore.KEY_DAD));
        } else {
            assertNotNull(store.loadBitmap(FamilyPhotoStore.KEY_DAD));
        }
    }

    private File writeTempImage(String name, byte[] bytes) throws IOException {
        File out = new File(tmpRoot, name);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(bytes);
        }
        return out;
    }

    private static Bitmap makeQuadrantBitmap(int width, int height) {
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        p.setColor(Color.rgb(220, 60, 40));
        c.drawRect(0, 0, width * 0.5f, height * 0.5f, p);
        p.setColor(Color.rgb(40, 180, 70));
        c.drawRect(width * 0.5f, 0, width, height * 0.5f, p);
        p.setColor(Color.rgb(40, 110, 220));
        c.drawRect(0, height * 0.5f, width * 0.5f, height, p);
        p.setColor(Color.rgb(240, 190, 30));
        c.drawRect(width * 0.5f, height * 0.5f, width, height, p);
        return bmp;
    }

    private static byte[] makePngBytes(int width, int height) {
        Bitmap bmp = makeQuadrantBitmap(width, height);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, baos));
        bmp.recycle();
        return baos.toByteArray();
    }

    private static byte[] makeJpegWithExif(int width, int height, int orientation) {
        Bitmap bmp = makeQuadrantBitmap(width, height);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        assertTrue(bmp.compress(Bitmap.CompressFormat.JPEG, 92, baos));
        bmp.recycle();
        byte[] jpeg = baos.toByteArray();
        assertTrue("Валідний JPEG починається з FF D8",
                jpeg.length > 4 && (jpeg[0] & 0xFF) == 0xFF && (jpeg[1] & 0xFF) == 0xD8);

        // Вставляємо 36-байтовий APP1 EXIF-сегмент (TIFF Big-Endian, IFD0: Tag 0x0112 Orientation)
        byte[] app1 = new byte[]{
                (byte) 0xFF, (byte) 0xE1, 0x00, 0x22,
                'E', 'x', 'i', 'f', 0x00, 0x00,
                'M', 'M', 0x00, 0x2A, 0x00, 0x00, 0x00, 0x08,
                0x00, 0x01,
                0x01, 0x12, 0x00, 0x03, 0x00, 0x00, 0x00, 0x01, 0x00, (byte) orientation, 0x00, 0x00,
                0x00, 0x00, 0x00, 0x00
        };
        byte[] combined = new byte[jpeg.length + app1.length];
        combined[0] = jpeg[0];
        combined[1] = jpeg[1];
        System.arraycopy(app1, 0, combined, 2, app1.length);
        System.arraycopy(jpeg, 2, combined, 2 + app1.length, jpeg.length - 2);
        return combined;
    }

    private static void assertPngHeaderWithoutExif(byte[] bytes) {
        assertTrue("PNG-файл не порожній", bytes.length > 32);
        assertEquals((byte) 0x89, bytes[0]);
        assertEquals((byte) 'P', bytes[1]);
        assertEquals((byte) 'N', bytes[2]);
        assertEquals((byte) 'G', bytes[3]);
        String latin = new String(bytes, StandardCharsets.ISO_8859_1);
        assertFalse("Збережений PNG не повинен містити EXIF-метаданих", latin.contains("Exif\0\0"));
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
