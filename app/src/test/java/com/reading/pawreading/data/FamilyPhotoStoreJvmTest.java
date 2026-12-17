package com.reading.pawreading.data;

import com.reading.pawreading.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Чисті JVM-тести для {@link FamilyPhotoStore} (Рівень 1):
 * слоти родини, валідація ключів і захист від path traversal, геометрія центр-кропу та файловий життєвий цикл.
 */
public class FamilyPhotoStoreJvmTest {

    private File tmpDir;
    private File photosDir;
    private FamilyPhotoStore store;

    @Before
    public void setUp() throws IOException {
        tmpDir = Files.createTempDirectory("paw_family_photos_test").toFile();
        photosDir = new File(tmpDir, FamilyPhotoStore.PHOTOS_SUBDIR);
        store = new FamilyPhotoStore(photosDir);
    }

    @After
    public void tearDown() {
        if (photosDir != null && photosDir.exists()) {
            File[] files = photosDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
            //noinspection ResultOfMethodCallIgnored
            photosDir.delete();
        }
        if (tmpDir != null && tmpDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            tmpDir.delete();
        }
    }

    @Test
    public void slotsContainFiveFamilyMembersInExpectedOrder() {
        List<FamilyPhotoStore.PortraitSlot> slots = FamilyPhotoStore.getSlots();
        assertEquals("Рівно 5 сімейних портретів", 5, slots.size());

        assertEquals(FamilyPhotoStore.KEY_DAD, slots.get(0).key);
        assertEquals("ТАТО", slots.get(0).word);
        assertEquals("Тато", slots.get(0).label);
        assertEquals(R.drawable.img_dad, slots.get(0).defaultDrawableRes);

        assertEquals(FamilyPhotoStore.KEY_MOM, slots.get(1).key);
        assertEquals("МАМА", slots.get(1).word);
        assertEquals(R.drawable.img_mom, slots.get(1).defaultDrawableRes);

        assertEquals(FamilyPhotoStore.KEY_GRANDMA, slots.get(2).key);
        assertEquals("БАБА", slots.get(2).word);
        assertEquals(R.drawable.img_grandma, slots.get(2).defaultDrawableRes);

        assertEquals(FamilyPhotoStore.KEY_GRANDPA, slots.get(3).key);
        assertEquals("ДІДО", slots.get(3).word);
        assertEquals(R.drawable.img_grandpa, slots.get(3).defaultDrawableRes);

        assertEquals(FamilyPhotoStore.KEY_BROTHER, slots.get(4).key);
        assertEquals("БРАТИК", slots.get(4).word);
        assertEquals("Братик", slots.get(4).label);
        assertEquals(R.drawable.img_brother, slots.get(4).defaultDrawableRes);
    }

    @Test
    public void keyMappingAndValidationBlockInvalidAndPathTraversalKeys() {
        assertEquals("img_dad", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_dad));
        assertEquals("img_mom", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_mom));
        assertEquals("img_grandma", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_grandma));
        assertEquals("img_grandpa", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_grandpa));
        assertEquals("img_brother", FamilyPhotoStore.keyForDrawableRes(R.drawable.img_brother));
        assertNull("Звичайна тваринка не є сімейним ключем",
                FamilyPhotoStore.keyForDrawableRes(R.drawable.img_cat));

        assertTrue(FamilyPhotoStore.isValidKey("img_dad"));
        assertTrue(FamilyPhotoStore.isValidKey("img_mom"));
        assertTrue(FamilyPhotoStore.isValidKey("img_grandma"));
        assertTrue(FamilyPhotoStore.isValidKey("img_grandpa"));
        assertTrue(FamilyPhotoStore.isValidKey("img_brother"));

        assertFalse("null не є валідним ключем", FamilyPhotoStore.isValidKey(null));
        assertFalse("Порожній рядок не є валідним ключем", FamilyPhotoStore.isValidKey(""));
        assertFalse("Сторонній ключ відхиляється", FamilyPhotoStore.isValidKey("img_cat"));
        assertFalse("Захист від path traversal", FamilyPhotoStore.isValidKey("../img_dad"));
        assertFalse("Ключ із розширенням відхиляється", FamilyPhotoStore.isValidKey("img_dad.png"));
    }

    @Test
    public void computePortraitDrawRectHandlesSquareLandscapePortraitAndInvalidDimensions() {
        // Квадрат 500×500 -> точно заповнює inner diameter 228px симетрично
        float[] squareRect = FamilyPhotoStore.computePortraitDrawRect(500, 500);
        assertEquals(14f, squareRect[0], 0.05f);
        assertEquals(14f, squareRect[1], 0.05f);
        assertEquals(242f, squareRect[2], 0.05f);
        assertEquals(242f, squareRect[3], 0.05f);

        // Альбомне фото 1200×600 -> висота 228px, ширина виходить симетрично зліва/справа (yFocus = 0.5)
        float[] landscapeRect = FamilyPhotoStore.computePortraitDrawRect(1200, 600);
        assertEquals(14f, landscapeRect[1], 0.05f);
        assertEquals(242f, landscapeRect[3], 0.05f);
        assertEquals(456f, landscapeRect[2] - landscapeRect[0], 0.1f);
        assertEquals(256f, landscapeRect[0] + landscapeRect[2], 0.1f);

        // Вертикальний портрет 600×1200 -> ширина 228px, фокус зміщено вгору до обличчя (yFocus = 0.42)
        float[] portraitRect = FamilyPhotoStore.computePortraitDrawRect(600, 1200);
        assertEquals(14f, portraitRect[0], 0.05f);
        assertEquals(242f, portraitRect[2], 0.05f);
        assertTrue("Вертикальний портрет зміщує фокус вгору (yFocus=0.42)",
                portraitRect[1] < 0f && Math.abs(portraitRect[1]) < Math.abs(portraitRect[3] - 256f));

        // Граничні невалідні розміри (0 та негативні) безпечно клемпляться через Math.max(1, ...)
        float[] zeroRect = FamilyPhotoStore.computePortraitDrawRect(0, 0);
        assertEquals(228f, zeroRect[2] - zeroRect[0], 0.1f);
        assertEquals(228f, zeroRect[3] - zeroRect[1], 0.1f);

        float[] negativeRect = FamilyPhotoStore.computePortraitDrawRect(-200, -50);
        assertEquals(228f, negativeRect[2] - negativeRect[0], 0.1f);
        assertEquals(228f, negativeRect[3] - negativeRect[1], 0.1f);
    }

    @Test
    public void localFilesLifecycleDeleteSingleDeleteAllAndNonFamilyDrawable() throws IOException {
        assertEquals(photosDir, store.getPhotosDir());
        assertNull("Path traversal повертає null", store.getPhotoFile("../evil"));
        assertFalse(store.hasCustomPhoto("../evil"));
        assertFalse("Початково фото відсутнє", store.hasCustomPhoto("img_dad"));
        assertFalse("Початково фото за drawable відсутнє",
                store.hasCustomPhotoForDrawable(R.drawable.img_dad));
        assertFalse("Несімейний drawable ніколи не має кастомного фото",
                store.hasCustomPhotoForDrawable(R.drawable.img_cat));

        assertTrue("Створення локальної папки family_photos", photosDir.mkdirs() || photosDir.exists());

        // Порожній 0-байтовий файл не вважається валідним фото
        File dadFile = store.getPhotoFile("img_dad");
        assertNotNull(dadFile);
        assertTrue(dadFile.createNewFile());
        assertFalse("0-байтовий файл не вважається збереженим фото", store.hasCustomPhoto("img_dad"));

        // Записуємо реальні байти для img_dad і img_mom
        writeSampleBytes(dadFile);
        File momFile = store.getPhotoFile("img_mom");
        assertNotNull(momFile);
        writeSampleBytes(momFile);

        assertTrue("Збережене фото img_dad розпізнається", store.hasCustomPhoto("img_dad"));
        assertTrue("Збережене фото img_mom розпізнається", store.hasCustomPhoto("img_mom"));
        assertTrue("Пошук фото за R.drawable.img_dad",
                store.hasCustomPhotoForDrawable(R.drawable.img_dad));
        assertFalse("Несімейний R.drawable.img_cat навіть за наявності інших фото повертає false",
                store.hasCustomPhotoForDrawable(R.drawable.img_cat));

        // Видалення невалідного та окремого валідного фото
        assertFalse("Невалідний ключ не видаляється", store.deletePhoto("../evil"));
        assertTrue("Видалення відсутнього валідного фото ідемпотентно повертає true",
                store.deletePhoto("img_grandma"));
        assertTrue("Видалення img_dad у 1 клік", store.deletePhoto("img_dad"));
        assertFalse("Після видалення img_dad відсутній", store.hasCustomPhoto("img_dad"));
        assertTrue("Інше фото img_mom залишилося недоторканим", store.hasCustomPhoto("img_mom"));

        // deleteAllPhotos() очищає всі сімейні фото
        store.deleteAllPhotos();
        assertFalse("Після deleteAllPhotos() img_mom видалено", store.hasCustomPhoto("img_mom"));
        assertFalse(store.hasCustomPhotoForDrawable(R.drawable.img_mom));

        // Захисні перевірки раннього виходу без звернення до Android BitmapFactory/ContentResolver
        assertNull(store.getCachedBitmap("../evil"));
        assertNull(store.getCachedBitmap("img_dad"));
        assertNull(store.loadBitmap("../evil"));
        assertNull(store.loadBitmap("img_dad"));
        assertNull(store.loadBitmapForDrawable(R.drawable.img_cat));
        assertFalse(store.savePhotoFromUri(null, "img_dad", null));
    }

    private static void writeSampleBytes(File target) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(target)) {
            fos.write(new byte[]{1, 2, 3, 4});
        }
    }
}
