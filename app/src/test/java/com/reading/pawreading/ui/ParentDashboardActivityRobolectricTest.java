package com.reading.pawreading.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.BuildConfig;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ChildProfileStore;
import com.reading.pawreading.data.FamilyPhotoStore;
import com.reading.pawreading.data.ProgressManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Robolectric-тести Рівня 4 для {@link ParentDashboardActivity}:
 * відсутність {@code WindowLeaked} при {@code onDestroy()} із відкритим {@code resetConfirmDialog} (P0 #3),
 * відображення {@link BuildConfig#VERSION_NAME}, Mute/Unmute, захист останнього раунду,
 * скидання прогресу та Kids Policy (зовнішні URL виключно в Батьківському куточку).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ParentDashboardActivityRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<ParentDashboardActivity> controller;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        appContext = ApplicationProvider.getApplicationContext();
        FamilyPhotoStore.getInstance(appContext).deleteAllPhotos();
        mainLooper = shadowOf(Looper.getMainLooper());
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(controller);
        controller = null;
        if (appContext != null) {
            FamilyPhotoStore.getInstance(appContext).deleteAllPhotos();
        }
        UiTestSupport.resetGlobalTestState();
    }

    @Test
    public void onDestroyDismissesOpenResetConfirmDialogWithoutWindowLeaked() {
        ParentDashboardActivity activity = launchActivity();

        activity.findViewById(R.id.btnResetProgress).performClick();
        Dialog latest = ShadowDialog.getLatestDialog();
        assertNotNull("Має відкритися діалог підтвердження скидання", latest);
        assertTrue(latest instanceof AlertDialog);
        assertTrue(latest.isShowing());

        ExecutorService photoExecutor = ReflectionHelpers.getField(activity, "photoExecutor");
        assertNotNull(photoExecutor);
        assertFalse(photoExecutor.isShutdown());

        // P0 #3: onDestroy() закриває resetConfirmDialog до super.onDestroy() без WindowLeaked
        controller.pause().stop().destroy();
        assertFalse("resetConfirmDialog має бути закрито при onDestroy", latest.isShowing());
        assertNull(ReflectionHelpers.getField(activity, "resetConfirmDialog"));
        assertTrue("photoExecutor має завершуватися в onDestroy", photoExecutor.isShutdown());
    }

    @Test
    public void versionDisplayStatsAndConfirmResetClearProgressAndRestoreRounds() {
        ProgressManager pm = new ProgressManager(appContext);
        pm.addStar();
        pm.addStar();
        pm.unlockWordSticker("МАМА");
        pm.recordAttemptResult("МАМА", true);
        pm.recordAttemptResult("РИБА", false);
        assertTrue(pm.setRoundEnabled(5, false));

        ParentDashboardActivity activity = launchActivity();

        TextView tvAboutVersion = activity.findViewById(R.id.tvAboutVersion);
        String versionText = tvAboutVersion.getText().toString();
        assertTrue("Має відображатися BuildConfig.VERSION_NAME",
                versionText.contains("Лапо-Місія v" + BuildConfig.VERSION_NAME));
        assertTrue(versionText.contains("OrbitAtomLab"));

        TextView tvSummary = activity.findViewById(R.id.tvSummaryStats);
        assertTrue(tvSummary.getText().toString().contains("Зірочок: 2"));
        assertTrue(((TextView) activity.findViewById(R.id.tvMasteredList)).getText().toString().contains("МАМА"));
        assertTrue(((TextView) activity.findViewById(R.id.tvPracticeList)).getText().toString().contains("РИБА"));

        // Сімейна сітка має 3 ряди по 2 колонки (ТАТО/МАМА, БАБА/ДІДО, БРАТИК + невидимий spacer)
        LinearLayout familyGrid = activity.findViewById(R.id.familyPhotosContainer);
        assertEquals(3, familyGrid.getChildCount());
        LinearLayout thirdRow = (LinearLayout) familyGrid.getChildAt(2);
        assertEquals(2, thirdRow.getChildCount());
        assertEquals(View.INVISIBLE, thirdRow.getChildAt(1).getVisibility());

        // Підтверджуємо скидання прогресу в діалозі
        activity.findViewById(R.id.btnResetProgress).performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        mainLooper.idle();

        assertEquals(0, pm.getStars());
        assertEquals(0, pm.getUnlockedWordsCount());
        assertTrue("Після скидання всі раунди знову активні",
                ((CheckBox) activity.findViewById(R.id.cbRound5)).isChecked());
        assertTrue(tvSummary.getText().toString().contains("Зірочок: 0"));
    }

    @Test
    public void muteUnmuteTogglePersistsInSoundManagerAndUpdatesUi() {
        ParentDashboardActivity activity = launchActivity();
        SoundManager sm = SoundManager.getInstance(appContext);
        TextView btnMute = activity.findViewById(R.id.btnToggleSoundMute);
        TextView tvSub = activity.findViewById(R.id.tvSoundMuteSubtitle);

        assertFalse(sm.isMuted());
        assertEquals(activity.getString(R.string.parent_sound_on_btn), btnMute.getText().toString());
        assertEquals(activity.getString(R.string.parent_sound_on_sub), tvSub.getText().toString());

        btnMute.performClick();
        assertTrue(sm.isMuted());
        assertEquals(activity.getString(R.string.parent_sound_off_btn), btnMute.getText().toString());
        assertEquals(activity.getString(R.string.parent_sound_off_sub), tvSub.getText().toString());

        btnMute.performClick();
        assertFalse(sm.isMuted());
        assertEquals(activity.getString(R.string.parent_sound_on_btn), btnMute.getText().toString());
        assertEquals(activity.getString(R.string.parent_sound_on_sub), tvSub.getText().toString());
    }

    @Test
    public void roundCheckBoxesPersistChangesAndBlockDisablingLastActiveRound() {
        ParentDashboardActivity activity = launchActivity();
        ProgressManager pm = new ProgressManager(appContext);

        CheckBox cb1 = activity.findViewById(R.id.cbRound1);
        CheckBox cb2 = activity.findViewById(R.id.cbRound2);
        CheckBox cb3 = activity.findViewById(R.id.cbRound3);
        CheckBox cb4 = activity.findViewById(R.id.cbRound4);
        CheckBox cb5 = activity.findViewById(R.id.cbRound5);

        cb2.setChecked(false);
        cb3.setChecked(false);
        cb4.setChecked(false);
        cb5.setChecked(false);
        assertFalse(pm.isRoundEnabled(2));
        assertFalse(pm.isRoundEnabled(5));
        assertTrue(pm.isRoundEnabled(1));

        // Спроба вимкнути останній активний раунд блокується із підказкою Toast
        ShadowToast.reset();
        cb1.setChecked(false);
        assertTrue("Останній активний раунд має повернутися у checked=true", cb1.isChecked());
        assertTrue(pm.isRoundEnabled(1));
        assertEquals("Має бути активний хоча б один раунд", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void externalUrlsAreRoutedOnlyFromParentDashboardAndHomeFinishesActivity() {
        ParentDashboardActivity activity = launchActivity();

        assertExternalLinkIntent(activity, R.id.btnLinkPrivacy, Intent.ACTION_VIEW,
                "https://read.orbitatomlab.com/privacy");
        assertExternalLinkIntent(activity, R.id.btnLinkSupport, Intent.ACTION_VIEW,
                "https://read.orbitatomlab.com/support");
        assertExternalLinkIntent(activity, R.id.btnLinkEmail, Intent.ACTION_SENDTO,
                "mailto:apps@orbitatomlab.com");
        assertExternalLinkIntent(activity, R.id.btnLinkStudio, Intent.ACTION_VIEW,
                "https://orbitatomlab.com");

        activity.findViewById(R.id.btnHome).performClick();
        assertTrue(activity.isFinishing());
    }

    @Test
    public void coldCustomPhotoLoadsAsynchronouslyAndStaleCallbackDoesNotOverwriteReset() throws Exception {
        File tmpDir = Files.createTempDirectory("paw_parent_async_test").toFile();
        try {
            File samplePng = writeSamplePng(tmpDir, "dad.png");
            FamilyPhotoStore seedStore = FamilyPhotoStore.getInstance(appContext);
            assertTrue(seedStore.savePhotoFromUri(appContext, FamilyPhotoStore.KEY_DAD, Uri.fromFile(samplePng)));

            // Скидаємо singleton, щоб імітувати холодний запуск із фото на диску, але порожнім RAM-кешем
            ReflectionHelpers.callStaticMethod(FamilyPhotoStore.class, "resetInstanceForTesting");
            FamilyPhotoStore coldStore = FamilyPhotoStore.getInstance(appContext);
            assertTrue(coldStore.hasCustomPhoto(FamilyPhotoStore.KEY_DAD));
            assertNull("На старті фото ще не декодовано в кеш", coldStore.getCachedBitmap(FamilyPhotoStore.KEY_DAD));

            ParentDashboardActivity activity = launchActivity();
            ExecutorService photoExecutor = ReflectionHelpers.getField(activity, "photoExecutor");
            awaitPhotoExecutor(photoExecutor);
            mainLooper.idle();

            LinearLayout grid = activity.findViewById(R.id.familyPhotosContainer);
            ImageView dadPreview = findImageViewByContentDescription(grid, "Тато");
            assertNotNull(dadPreview);
            assertTrue("Після фонового декодування ImageView має показати BitmapDrawable",
                    dadPreview.getDrawable() instanceof BitmapDrawable);
            Bitmap expectedBitmap = coldStore.getCachedBitmap(FamilyPhotoStore.KEY_DAD);
            assertNotNull(expectedBitmap);
            assertSame(expectedBitmap, ((BitmapDrawable) dadPreview.getDrawable()).getBitmap());

            // Тест гонки поколінь: блокуємо photoExecutor, запускаємо холодний рендер, але тиснемо «↩ Скинути»
            Map<?, ?> cache = ReflectionHelpers.getField(coldStore, "bitmapCache");
            cache.clear();
            CountDownLatch gate = new CountDownLatch(1);
            photoExecutor.execute(() -> {
                try {
                    gate.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });

            ReflectionHelpers.callInstanceMethod(activity, "renderFamilyPhotosGrid");
            ImageView placeholderPreview = findImageViewByContentDescription(grid, "Тато");
            assertNotNull(placeholderPreview);
            assertFalse("Поки фото декодується у фоні, показується плейсхолдер-ілюстрація",
                    placeholderPreview.getDrawable() instanceof BitmapDrawable);

            TextView btnResetSlot = UiTestSupport.findFirstTextViewWithText(grid, "↩ Скинути", false);
            assertNotNull(btnResetSlot);
            btnResetSlot.performClick();

            gate.countDown();
            awaitPhotoExecutor(photoExecutor);
            mainLooper.idle();

            assertFalse(coldStore.hasCustomPhoto(FamilyPhotoStore.KEY_DAD));
            ImageView resetPreview = findImageViewByContentDescription(grid, "Тато");
            assertNotNull(resetPreview);
            assertFalse("Застарілий фоновий колбек не повинен перезаписувати скинутий портрет",
                    resetPreview.getDrawable() instanceof BitmapDrawable);
        } finally {
            deleteRecursively(tmpDir);
        }
    }

    @Test
    public void onPhotoPickedSavesPhotoHandlesErrorsAndStaysSafeAfterShutdownOrRejection() throws Exception {
        File tmpDir = Files.createTempDirectory("paw_parent_pick_test").toFile();
        try {
            File validPng = writeSamplePng(tmpDir, "mom_pick.png");
            File badFile = new File(tmpDir, "corrupt.jpg");
            Files.write(badFile.toPath(), "not-a-valid-image".getBytes(StandardCharsets.UTF_8));

            ParentDashboardActivity activity = launchActivity();
            ExecutorService photoExecutor = ReflectionHelpers.getField(activity, "photoExecutor");
            TextView tvStatus = activity.findViewById(R.id.tvFamilyPhotosStatus);

            // 1. Успішне збереження нового фото у фоні
            ReflectionHelpers.setField(activity, "pendingPhotoSlotKey", FamilyPhotoStore.KEY_MOM);
            ReflectionHelpers.callInstanceMethod(activity, "onPhotoPicked",
                    ClassParameter.from(Uri.class, Uri.fromFile(validPng)));
            awaitPhotoExecutor(photoExecutor);
            mainLooper.idle();

            assertTrue(FamilyPhotoStore.getInstance(appContext).hasCustomPhoto(FamilyPhotoStore.KEY_MOM));
            assertTrue(tvStatus.getText().toString().contains("МАМА"));

            // 2. Помилка обробки пошкодженого зображення
            ReflectionHelpers.setField(activity, "pendingPhotoSlotKey", FamilyPhotoStore.KEY_GRANDMA);
            ReflectionHelpers.callInstanceMethod(activity, "onPhotoPicked",
                    ClassParameter.from(Uri.class, Uri.fromFile(badFile)));
            awaitPhotoExecutor(photoExecutor);
            mainLooper.idle();

            assertFalse(FamilyPhotoStore.getInstance(appContext).hasCustomPhoto(FamilyPhotoStore.KEY_GRANDMA));
            assertTrue(tvStatus.getText().toString().contains("Не вдалося обробити"));

            // 3. null Uri ігнорується безпечно
            ReflectionHelpers.setField(activity, "pendingPhotoSlotKey", FamilyPhotoStore.KEY_DAD);
            ReflectionHelpers.callInstanceMethod(activity, "onPhotoPicked",
                    ClassParameter.from(Uri.class, null));

            // 4. Після shutdownNow() ні onPhotoPicked(), ні фонове декодування не кидають RejectedExecutionException
            photoExecutor.shutdownNow();
            assertTrue(photoExecutor.isShutdown());

            ReflectionHelpers.setField(activity, "pendingPhotoSlotKey", FamilyPhotoStore.KEY_GRANDPA);
            ReflectionHelpers.callInstanceMethod(activity, "onPhotoPicked",
                    ClassParameter.from(Uri.class, Uri.fromFile(validPng)));

            Map<?, ?> cache = ReflectionHelpers.getField(FamilyPhotoStore.getInstance(appContext), "bitmapCache");
            cache.clear();
            ReflectionHelpers.callInstanceMethod(activity, "renderFamilyPhotosGrid");

            // 5. Гонка, коли execute() кидає RejectedExecutionException при ще не виставленому isShutdown()
            ExecutorService rejectingExecutor = new AbstractExecutorService() {
                @Override public void shutdown() {}
                @Override public List<Runnable> shutdownNow() { return Collections.emptyList(); }
                @Override public boolean isShutdown() { return false; }
                @Override public boolean isTerminated() { return false; }
                @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
                @Override public void execute(Runnable command) {
                    throw new RejectedExecutionException("simulated race with onDestroy");
                }
            };
            ReflectionHelpers.setField(activity, "photoExecutor", rejectingExecutor);
            ReflectionHelpers.callInstanceMethod(activity, "submitPhotoTask",
                    ClassParameter.from(Runnable.class, () -> {}));
        } finally {
            deleteRecursively(tmpDir);
        }
    }

    @Test
    public void m2DoubleTapPhotoPickerGuardsPendingSlotAndResetsOnLaunchException() {
        ParentDashboardActivity activity = launchActivity();

        // Якщо вибір фото для KEY_DAD уже активний, повторний виклик для KEY_MOM ігнорується
        ReflectionHelpers.setField(activity, "pendingPhotoSlotKey", FamilyPhotoStore.KEY_DAD);
        ReflectionHelpers.callInstanceMethod(activity, "launchPhotoPicker",
                ClassParameter.from(String.class, FamilyPhotoStore.KEY_MOM));
        assertEquals("Подвійний тап не повинен перезаписувати pendingPhotoSlotKey",
                FamilyPhotoStore.KEY_DAD, ReflectionHelpers.getField(activity, "pendingPhotoSlotKey"));

        // При RuntimeException під час запуску системного Photo Picker pendingPhotoSlotKey скидається
        ReflectionHelpers.setField(activity, "pendingPhotoSlotKey", null);
        androidx.activity.result.ActivityResultLauncher<?> throwingLauncher =
                new androidx.activity.result.ActivityResultLauncher<androidx.activity.result.PickVisualMediaRequest>() {
                    @Override
                    public void launch(androidx.activity.result.PickVisualMediaRequest input,
                                       androidx.core.app.ActivityOptionsCompat options) {
                        throw new IllegalStateException("no photo picker");
                    }
                    @Override public void unregister() {}
                    @Override
                    public androidx.activity.result.contract.ActivityResultContract<androidx.activity.result.PickVisualMediaRequest, ?> getContract() {
                        return null;
                    }
                };
        ReflectionHelpers.setField(activity, "photoPickerLauncher", throwingLauncher);
        ReflectionHelpers.callInstanceMethod(activity, "launchPhotoPicker",
                ClassParameter.from(String.class, FamilyPhotoStore.KEY_MOM));
        assertNull("Після збою запуску Photo Picker слот має звільнитися",
                ReflectionHelpers.getField(activity, "pendingPhotoSlotKey"));
        TextView tvStatus = activity.findViewById(R.id.tvFamilyPhotosStatus);
        assertTrue(tvStatus.getText().toString().contains("Не вдалося відкрити галерею"));
    }

    private static void awaitPhotoExecutor(ExecutorService executor) throws Exception {
        executor.submit(() -> {}).get(5, TimeUnit.SECONDS);
    }

    private static File writeSamplePng(File dir, String name) throws IOException {
        Bitmap bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.rgb(56, 189, 248));
        File out = new File(dir, name);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, fos));
        } finally {
            bmp.recycle();
        }
        return out;
    }

    private static ImageView findImageViewByContentDescription(View root, String desc) {
        if (root instanceof ImageView && desc.equals(String.valueOf(root.getContentDescription()))) {
            return (ImageView) root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                ImageView found = findImageViewByContentDescription(vg.getChildAt(i), desc);
                if (found != null) return found;
            }
        }
        return null;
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

    private void assertExternalLinkIntent(
            ParentDashboardActivity activity, int viewId, String expectedAction, String expectedUri
    ) {
        activity.findViewById(viewId).performClick();
        Intent started = shadowOf(activity).getNextStartedActivity();
        assertNotNull("Очікувався зовнішній Intent для viewId=" + viewId, started);
        assertEquals(expectedAction, started.getAction());
        assertNotNull(started.getData());
        assertEquals(expectedUri, started.getData().toString());
    }

    @Test
    public void childProfileCardValidatesSavesSwitchesModePreviewsAndRemovesProfile() {
        ChildProfileStore.resetInstanceForTesting();
        appContext.getSharedPreferences(ChildProfileStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        ParentDashboardActivity activity = launchActivity();

        android.widget.EditText etName = activity.findViewById(R.id.etChildName);
        TextView btnSave = activity.findViewById(R.id.btnChildSave);
        TextView btnPreview = activity.findViewById(R.id.btnChildPreview);
        TextView btnRemove = activity.findViewById(R.id.btnChildRemove);
        TextView btnModeSyl = activity.findViewById(R.id.btnChildModeSyllables);
        TextView btnModeAuto = activity.findViewById(R.id.btnChildModeAuto);
        TextView tvStatus = activity.findViewById(R.id.tvChildProfileStatus);
        TextView tvTtsStatus = activity.findViewById(R.id.tvChildTtsStatus);

        assertEquals(View.GONE, btnRemove.getVisibility());
        assertFalse(tvTtsStatus.getText().toString().isEmpty());

        // Непідтримувана літера Ф показує підказку
        etName.setText("СОФІЯ");
        btnSave.performClick();
        assertEquals(View.VISIBLE, tvStatus.getVisibility());
        assertTrue(tvStatus.getText().toString().contains("Ф"));
        assertFalse(ChildProfileStore.getInstance(appContext).hasProfile());

        // Перемикання режиму на склади та збереження 7-літерного імені
        btnModeSyl.performClick();
        etName.setText("марічка");
        btnPreview.performClick();
        mainLooper.idle();

        btnSave.performClick();
        ChildProfileStore cs = ChildProfileStore.getInstance(appContext);
        assertTrue(cs.hasProfile());
        assertEquals("МАРІЧКА", cs.getProfile().name);
        assertEquals(ChildProfileStore.SPEECH_MODE_SYLLABLES, cs.getSpeechMode());
        assertEquals(View.VISIBLE, btnRemove.getVisibility());
        assertTrue(tvStatus.getText().toString().contains("Раунду 5"));

        // Зміна режиму на авто після збереження
        btnModeAuto.performClick();
        assertEquals(ChildProfileStore.SPEECH_MODE_AUTO, cs.getSpeechMode());

        // Видалення профілю
        btnRemove.performClick();
        long deadline = System.currentTimeMillis() + 2000L;
        while (cs.hasProfile() && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(15L); } catch (InterruptedException ignored) { break; }
            mainLooper.idle();
        }
        mainLooper.idle();
        assertFalse(cs.hasProfile());
        assertEquals("", etName.getText().toString());
        assertEquals(View.GONE, btnRemove.getVisibility());
    }

    private ParentDashboardActivity launchActivity() {
        controller = Robolectric.buildActivity(ParentDashboardActivity.class).setup();
        mainLooper.idle();
        return controller.get();
    }
}
