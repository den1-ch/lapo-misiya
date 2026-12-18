package com.reading.pawreading.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.data.model.WordTask;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric-тести Рівня 1 для {@link ChildProfileStore}:
 * збереження в окремому SharedPreferences (`paw_reading_child_profile`), круглий кроп фото 256×256 PNG
 * у `filesDir/child_profile/img_child.png`, ізоляція від прогресу та сімейних фото.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ChildProfileStoreRobolectricTest {

    private Context appContext;
    private ChildProfileStore store;

    @Before
    public void setUp() {
        appContext = ApplicationProvider.getApplicationContext();
        ChildProfileStore.resetInstanceForTesting();
        appContext.getSharedPreferences(ChildProfileStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        store = ChildProfileStore.getInstance(appContext);
        store.clearProfile();
    }

    @After
    public void tearDown() {
        store.clearProfile();
        ChildProfileStore.resetInstanceForTesting();
    }

    @Test
    public void persistsProfileAndCatalogAndKeepsProgressIsolated() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.resetAllProgress();
        pm.addStar();
        pm.unlockWordSticker("МАМА");

        int baseTotal = LevelRepository.getAllWordTasks().size();
        int baseFamily = LevelRepository.getWordsForTheme("family_home").size();
        int baseRound5 = LevelRepository.getWordsForRound(5).size();

        assertFalse(store.hasProfile());
        ChildProfileStore.ValidationResult res = store.saveProfile("марічка", ChildProfileStore.SPEECH_MODE_SYLLABLES);
        assertTrue(res.valid);
        assertEquals("МАРІЧКА", res.normalized);

        ChildProfileStore.resetInstanceForTesting();
        ChildProfileStore reloaded = ChildProfileStore.getInstance(appContext);
        assertTrue(reloaded.hasProfile());
        assertEquals("МАРІЧКА", reloaded.getProfile().name);
        assertEquals(ChildProfileStore.SPEECH_MODE_SYLLABLES, reloaded.getSpeechMode());

        List<WordTask> effectiveAll = reloaded.getEffectiveAllWordTasks();
        assertEquals(baseTotal + 1, effectiveAll.size());
        assertEquals(baseFamily + 1, reloaded.getEffectiveWordsForTheme("family_home").size());
        assertEquals(baseRound5 + 1, reloaded.getEffectiveWordsForRound(5).size());

        pm.unlockWordSticker("МАРІЧКА");
        assertEquals(2, ChildProfileStore.countUnlockedInTasks(effectiveAll, pm));

        reloaded.setSpeechMode(ChildProfileStore.SPEECH_MODE_AUTO);
        assertEquals(ChildProfileStore.SPEECH_MODE_AUTO, reloaded.getSpeechMode());

        reloaded.clearProfile();
        assertFalse(reloaded.hasProfile());
        assertEquals(baseTotal, reloaded.getEffectiveAllWordTasks().size());
        assertEquals("Прогрес гравця не зачеплено", 1, pm.getStars());
        assertEquals(1, ChildProfileStore.countUnlockedInTasks(reloaded.getEffectiveAllWordTasks(), pm));
    }

    @Test
    public void cropsAndSavesChildPhotoToIsolatedChildProfileDirAndLoadsAsync() throws Exception {
        File tmpSrc = new File(appContext.getCacheDir(), "child_src_test.png");
        Bitmap raw = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(raw);
        c.drawColor(Color.parseColor("#38BDF8"));
        try (FileOutputStream fos = new FileOutputStream(tmpSrc)) {
            assertTrue(raw.compress(Bitmap.CompressFormat.PNG, 100, fos));
        }
        raw.recycle();

        assertTrue(store.savePhotoFromUri(appContext, Uri.fromFile(tmpSrc)));
        assertTrue(store.hasCustomPhoto());
        assertEquals("child_profile", store.getPhotoDir().getName());
        assertEquals("img_child.png", store.getPhotoFile().getName());
        assertTrue(store.getPhotoFile().isFile());

        Bitmap cached = store.getCachedBitmap();
        assertNotNull(cached);
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, cached.getWidth());
        assertEquals(FamilyPhotoStore.PORTRAIT_SIZE_PX, cached.getHeight());

        // Перевірка асинхронного завантаження після холодного старту
        ChildProfileStore.resetInstanceForTesting();
        ChildProfileStore cold = ChildProfileStore.getInstance(appContext);
        assertNull(cold.getCachedBitmap());
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Bitmap> loaded = new AtomicReference<>();
        cold.loadBitmapAsync(bmp -> {
            loaded.set(bmp);
            latch.countDown();
        });
        assertTrue(latch.await(3, TimeUnit.SECONDS));
        assertNotNull(loaded.get());
        assertEquals(256, loaded.get().getWidth());

        assertTrue(cold.deletePhoto());
        assertFalse(cold.hasCustomPhoto());
        assertNull(cold.loadBitmap());
        //noinspection ResultOfMethodCallIgnored
        tmpSrc.delete();
    }
}
