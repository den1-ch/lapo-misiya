package com.reading.pawreading.ui;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.test.core.app.ApplicationProvider;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric-тести Рівня 4 для {@link AdultMathGateDialog#show}:
 * рендер діалогу, цифрова клавіатура 0–9, ліміт {@code MAX_DIGITS=3}, {@code ⌫},
 * порожнє підтвердження {@code OK}, хибна й правильна відповіді та авто-{@code dismiss()}
 * при {@code Lifecycle.Event.ON_DESTROY} без {@code WindowLeaked} (P0 #3).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AdultMathGateDialogRobolectricTest {

    public static class TestHostActivity extends AppCompatActivity {
        @Override
        protected void onCreate(Bundle savedInstanceState) {
            setTheme(R.style.Theme_PawReading);
            super.onCreate(savedInstanceState);
        }
    }

    private ActivityController<TestHostActivity> controller;
    private TestHostActivity activity;
    private SoundManager soundManager;

    @Before
    public void setUp() {
        SoundManager.resetInstanceForTesting();
        ShadowDialog.reset();
        Context appContext = ApplicationProvider.getApplicationContext();
        soundManager = SoundManager.getInstance(appContext);
        controller = Robolectric.buildActivity(TestHostActivity.class).setup();
        activity = controller.get();
    }

    @After
    public void tearDown() {
        Dialog latest = ShadowDialog.getLatestDialog();
        if (latest != null && latest.isShowing()) {
            latest.dismiss();
        }
        if (controller != null && !activity.isDestroyed()) {
            controller.pause().stop().destroy();
        }
        ShadowDialog.reset();
        SoundManager.resetInstanceForTesting();
    }

    @Test
    public void showRendersDialogEquationAnswerPlaceholderAndFullKeypad() {
        AtomicInteger unlocked = new AtomicInteger();
        AdultMathGateDialog.show(activity, soundManager, unlocked::incrementAndGet);

        GateViews views = captureGateViews();
        assertTrue(views.dialog.isShowing());
        assertNotNull(findTextViewByExactText(views.root, activity.getString(R.string.parent_gate_title)));
        assertNotNull(findTextViewByExactText(views.root, activity.getString(R.string.parent_gate_subtitle)));
        assertTrue("Приклад має закінчуватися на ' = ?'",
                views.tvEquation.getText().toString().endsWith(" = ?"));
        assertEquals("—", views.tvAnswer.getText().toString());
        assertEquals("", views.tvError.getText().toString());

        for (String key : new String[]{"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "OK"}) {
            assertNotNull("Клавіша має існувати: " + key, findTextViewByExactText(views.root, key));
        }
        assertNotNull(findTextViewByExactText(views.root, activity.getString(R.string.parent_gate_cancel)));
        assertEquals(0, unlocked.get());
    }

    @Test
    public void digitInputRespectsMaxDigits3AndBackspaceErasesSafely() {
        AdultMathGateDialog.show(activity, soundManager, () -> {});
        GateViews views = captureGateViews();

        // Введення 4 цифр: 4-та цифра відсікається через MAX_DIGITS = 3
        clickKey(views.keypad, "1");
        assertEquals("1", views.tvAnswer.getText().toString());
        clickKey(views.keypad, "2");
        assertEquals("12", views.tvAnswer.getText().toString());
        clickKey(views.keypad, "3");
        assertEquals("123", views.tvAnswer.getText().toString());
        clickKey(views.keypad, "4");
        assertEquals("MAX_DIGITS=3 обмежує ввід трьома цифрами", "123", views.tvAnswer.getText().toString());

        // Стирання через ⌫ до порожнього стану + безпечний ⌫ на порожньому вводі
        clickKey(views.keypad, "⌫");
        assertEquals("12", views.tvAnswer.getText().toString());
        clickKey(views.keypad, "⌫");
        assertEquals("1", views.tvAnswer.getText().toString());
        clickKey(views.keypad, "⌫");
        assertEquals("—", views.tvAnswer.getText().toString());
        clickKey(views.keypad, "⌫");
        assertEquals("—", views.tvAnswer.getText().toString());
    }

    @Test
    public void emptySubmitShowsEmptyErrorAndSubsequentInputClearsIt() {
        AtomicInteger unlocked = new AtomicInteger();
        AdultMathGateDialog.show(activity, soundManager, unlocked::incrementAndGet);
        GateViews views = captureGateViews();

        clickKey(views.keypad, "OK");
        assertTrue("Діалог лишається відкритим при порожньому вводі", views.dialog.isShowing());
        assertEquals(activity.getString(R.string.parent_gate_empty_error), views.tvError.getText().toString());
        assertEquals(0, unlocked.get());

        // Введення цифри очищає повідомлення про помилку
        clickKey(views.keypad, "5");
        assertEquals("5", views.tvAnswer.getText().toString());
        assertEquals("", views.tvError.getText().toString());
    }

    @Test
    public void wrongAnswerGeneratesNewChallengeShowsErrorAndResetsInput() {
        AtomicInteger unlocked = new AtomicInteger();
        AdultMathGateDialog.show(activity, soundManager, unlocked::incrementAndGet);
        GateViews views = captureGateViews();

        String initialEquation = views.tvEquation.getText().toString();
        int expectedAnswer = solveEquation(initialEquation);
        int wrongAnswer = expectedAnswer + 1;

        enterDigits(views.keypad, wrongAnswer);
        clickKey(views.keypad, "OK");

        assertTrue("Діалог лишається відкритим після помилкової відповіді", views.dialog.isShowing());
        assertEquals(0, unlocked.get());
        assertEquals("Поле відповіді очищається до '—'", "—", views.tvAnswer.getText().toString());
        assertEquals(activity.getString(R.string.parent_gate_wrong_error), views.tvError.getText().toString());
        assertNotEquals("При помилці генерується інший приклад",
                initialEquation, views.tvEquation.getText().toString());

        // Введення цифри та стирання ⌫ після помилки очищають текст помилки
        clickKey(views.keypad, "7");
        clickKey(views.keypad, "⌫");
        assertEquals("", views.tvError.getText().toString());
    }

    @Test
    public void correctAnswerDismissesDialogAndInvokesOnUnlockedOnce() {
        AtomicInteger unlocked = new AtomicInteger();
        AlertDialog returned = AdultMathGateDialog.show(activity, soundManager, unlocked::incrementAndGet);
        assertNotNull(returned);
        GateViews views = captureGateViews();

        int expectedAnswer = solveEquation(views.tvEquation.getText().toString());
        enterDigits(views.keypad, expectedAnswer);
        // H4: подвійне натискання OK викликає onUnlocked рівно 1 раз
        TextView okKey = findTextViewByExactText(views.keypad, "OK");
        assertNotNull(okKey);
        okKey.performClick();
        okKey.performClick();

        assertFalse("Правильна відповідь закриває діалог", views.dialog.isShowing());
        assertEquals("Колбек onUnlocked викликається рівно 1 раз", 1, unlocked.get());
    }

    @Test
    public void keypadContainersDisableMotionEventSplitting() {
        AdultMathGateDialog.show(activity, soundManager, () -> {});
        GateViews views = captureGateViews();

        ViewGroup keypad = (ViewGroup) views.keypad;
        ViewGroup container = (ViewGroup) keypad.getParent();
        assertFalse("container має вимикати splitMotionEvents", container.isMotionEventSplittingEnabled());
        assertFalse("keypad має вимикати splitMotionEvents", keypad.isMotionEventSplittingEnabled());
        assertEquals(4, keypad.getChildCount());
        for (int i = 0; i < keypad.getChildCount(); i++) {
            ViewGroup row = (ViewGroup) keypad.getChildAt(i);
            assertFalse("Рядок клавіатури #" + i + " має вимикати splitMotionEvents",
                    row.isMotionEventSplittingEnabled());
        }
    }

    @Test
    public void cancelButtonDismissesDialogWithoutUnlocking() {
        AtomicInteger unlocked = new AtomicInteger();
        AdultMathGateDialog.show(activity, soundManager, unlocked::incrementAndGet);
        GateViews views = captureGateViews();

        clickKey(views.root, activity.getString(R.string.parent_gate_cancel));

        assertFalse(views.dialog.isShowing());
        assertEquals(0, unlocked.get());
    }

    @Test
    public void activityOnDestroyAutoDismissesShowingDialogWithoutWindowLeaked() {
        AtomicInteger unlocked = new AtomicInteger();
        AdultMathGateDialog.show(activity, soundManager, unlocked::incrementAndGet);
        GateViews views = captureGateViews();
        assertTrue(views.dialog.isShowing());

        // P0 #3: перехід Lifecycle у ON_DESTROY автоматично викликає dialog.dismiss()
        controller.pause().stop().destroy();

        assertFalse("ON_DESTROY має автоматично закрити діалог без WindowLeaked",
                views.dialog.isShowing());
        assertEquals(0, unlocked.get());
    }

    @Test
    public void showSkipsFinishingOrDestroyedActivity() {
        activity.finish();
        AdultMathGateDialog.show(activity, soundManager, () -> {});
        assertNull("Для finishing Activity діалог не відкривається", ShadowDialog.getLatestDialog());

        controller.pause().stop().destroy();
        AdultMathGateDialog.show(activity, soundManager, () -> {});
        assertNull("Для destroyed Activity діалог не відкривається", ShadowDialog.getLatestDialog());
    }

    private GateViews captureGateViews() {
        Dialog latest = ShadowDialog.getLatestDialog();
        assertNotNull("Очікувався відкритий AlertDialog", latest);
        assertTrue(latest instanceof AlertDialog);
        AlertDialog dialog = (AlertDialog) latest;
        assertNotNull(dialog.getWindow());
        View root = dialog.getWindow().getDecorView();

        TextView tvEquation = findEquationTextView(root);
        assertNotNull("Не знайдено TextView рівняння", tvEquation);
        LinearLayout eqRow = (LinearLayout) tvEquation.getParent();
        TextView tvAnswer = (TextView) eqRow.getChildAt(1);
        LinearLayout container = (LinearLayout) eqRow.getParent();
        int eqIndex = container.indexOfChild(eqRow);
        TextView tvError = (TextView) container.getChildAt(eqIndex + 1);
        View keypad = container.getChildAt(eqIndex + 2);
        return new GateViews(dialog, root, keypad, tvEquation, tvAnswer, tvError);
    }

    private static void enterDigits(View root, int value) {
        String s = String.valueOf(value);
        for (int i = 0; i < s.length(); i++) {
            clickKey(root, String.valueOf(s.charAt(i)));
        }
    }

    private static void clickKey(View root, String label) {
        TextView key = findTextViewByExactText(root, label);
        assertNotNull("Клавішу не знайдено: " + label, key);
        key.performClick();
    }

    private static int solveEquation(String label) {
        assertTrue(label.endsWith(" = ?"));
        String expr = label.substring(0, label.length() - 4);
        if (expr.contains(" × ")) {
            String[] parts = expr.split(" × ");
            return Integer.parseInt(parts[0].trim()) * Integer.parseInt(parts[1].trim());
        }
        String[] parts = expr.split(" \\+ ");
        return Integer.parseInt(parts[0].trim()) + Integer.parseInt(parts[1].trim());
    }

    private static TextView findEquationTextView(View root) {
        for (TextView tv : collectTextViews(root)) {
            CharSequence text = tv.getText();
            if (text != null && text.toString().endsWith(" = ?")) {
                return tv;
            }
        }
        return null;
    }

    private static TextView findTextViewByExactText(View root, String expected) {
        for (TextView tv : collectTextViews(root)) {
            CharSequence text = tv.getText();
            if (text != null && expected.equals(text.toString())) {
                return tv;
            }
        }
        return null;
    }

    private static List<TextView> collectTextViews(View root) {
        List<TextView> out = new ArrayList<>();
        collectRecursive(root, out);
        return out;
    }

    private static void collectRecursive(View view, List<TextView> out) {
        if (view instanceof TextView) {
            out.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectRecursive(vg.getChildAt(i), out);
            }
        }
    }

    private static final class GateViews {
        final AlertDialog dialog;
        final View root;
        final View keypad;
        final TextView tvEquation;
        final TextView tvAnswer;
        final TextView tvError;

        GateViews(AlertDialog dialog, View root, View keypad, TextView tvEquation, TextView tvAnswer, TextView tvError) {
            this.dialog = dialog;
            this.root = root;
            this.keypad = keypad;
            this.tvEquation = tvEquation;
            this.tvAnswer = tvAnswer;
            this.tvError = tvError;
        }
    }
}
