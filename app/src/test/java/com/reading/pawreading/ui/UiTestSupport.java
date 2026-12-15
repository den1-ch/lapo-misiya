package com.reading.pawreading.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.media.SoundPool;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.FamilyPhotoStore;

import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowSoundPool;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Спільний package-private хелпер для Robolectric-тестів Рівня 4 ({@code com.reading.pawreading.ui}).
 * Без суфікса {@code Test}, щоб Gradle JUnit-раннер не намагався запускати його як тестовий клас.
 */
final class UiTestSupport {

    private UiTestSupport() {
    }

    static void resetGlobalTestState() {
        Dialog latest = ShadowDialog.getLatestDialog();
        if (latest != null && latest.isShowing()) {
            latest.dismiss();
        }
        ShadowDialog.reset();
        ShadowToast.reset();
        ShadowChoreographer.reset();
        SoundManager.resetInstanceForTesting();
        ReflectionHelpers.callStaticMethod(FamilyPhotoStore.class, "resetInstanceForTesting");
    }

    static void enableDeterministicChoreographer() {
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16L));
    }

    static ShadowSoundPool getShadowSoundPool(Context context) {
        SoundPool pool = ReflectionHelpers.getField(SoundManager.getInstance(context), "soundPool");
        return Shadows.shadowOf(pool);
    }

    static <T extends Activity> void destroyQuietly(ActivityController<T> controller) {
        if (controller == null) return;
        T activity = controller.get();
        if (activity != null && !activity.isDestroyed()) {
            controller.pause().stop().destroy();
        }
    }

    static void dispatchTap(View target) {
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 20L, MotionEvent.ACTION_UP, 10f, 10f, 0);
        try {
            target.dispatchTouchEvent(down);
            target.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    static void dispatchDrag(View target, float startX, float startY, float endX, float endY, int steps) {
        long downTime = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY, 0);
        try {
            target.dispatchTouchEvent(down);
        } finally {
            down.recycle();
        }

        int moveSteps = Math.max(1, steps);
        for (int i = 1; i <= moveSteps; i++) {
            float frac = (float) i / moveSteps;
            float x = startX + (endX - startX) * frac;
            float y = startY + (endY - startY) * frac;
            MotionEvent move = MotionEvent.obtain(
                    downTime, downTime + i * 16L, MotionEvent.ACTION_MOVE, x, y, 0
            );
            try {
                target.dispatchTouchEvent(move);
            } finally {
                move.recycle();
            }
        }

        MotionEvent up = MotionEvent.obtain(
                downTime, downTime + (moveSteps + 1) * 16L, MotionEvent.ACTION_UP, endX, endY, 0
        );
        try {
            target.dispatchTouchEvent(up);
        } finally {
            up.recycle();
        }
    }

    static TextView findFirstTextViewWithText(View root, String exactText, boolean requireEnabled) {
        for (TextView tv : collectTextViews(root)) {
            CharSequence text = tv.getText();
            if (text != null && exactText.equals(text.toString())
                    && (!requireEnabled || tv.isEnabled())) {
                return tv;
            }
        }
        return null;
    }

    static List<TextView> collectTextViews(View root) {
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
}
