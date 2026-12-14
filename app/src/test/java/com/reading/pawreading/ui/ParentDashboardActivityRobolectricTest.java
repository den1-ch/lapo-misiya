package com.reading.pawreading.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Looper;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.BuildConfig;
import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.ProgressManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.util.concurrent.ExecutorService;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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
public class ParentDashboardActivityRobolectricTest {

    private Context appContext;
    private ShadowLooper mainLooper;
    private ActivityController<ParentDashboardActivity> controller;

    @Before
    public void setUp() {
        UiTestSupport.resetGlobalTestState();
        appContext = ApplicationProvider.getApplicationContext();
        mainLooper = shadowOf(Looper.getMainLooper());
    }

    @After
    public void tearDown() {
        UiTestSupport.destroyQuietly(controller);
        controller = null;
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

        // Сімейна сітка має 2 ряди по 2 портрети (ТАТО/МАМА/БАБА/ДІДО)
        LinearLayout familyGrid = activity.findViewById(R.id.familyPhotosContainer);
        assertEquals(2, familyGrid.getChildCount());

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

    private ParentDashboardActivity launchActivity() {
        controller = Robolectric.buildActivity(ParentDashboardActivity.class).setup();
        mainLooper.idle();
        return controller.get();
    }
}
