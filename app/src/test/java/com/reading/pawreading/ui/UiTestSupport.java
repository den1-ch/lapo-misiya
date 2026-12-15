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

    static void dispatchDragAndCancel(View target, float dx, float dy) {
        long downTime = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        MotionEvent move = MotionEvent.obtain(downTime, downTime + 16L, MotionEvent.ACTION_MOVE, 10f + dx, 10f + dy, 0);
        MotionEvent cancel = MotionEvent.obtain(downTime, downTime + 32L, MotionEvent.ACTION_CANCEL, 10f + dx, 10f + dy, 0);
        try {
            target.dispatchTouchEvent(down);
            target.dispatchTouchEvent(move);
            target.dispatchTouchEvent(cancel);
        } finally {
            down.recycle();
            move.recycle();
            cancel.recycle();
        }
    }

    static void dispatchTwoFingerPrimaryLiftFirst(View target, float dx, float dy) {
        long t0 = SystemClock.uptimeMillis();
        MotionEvent down = obtainPointers(t0, t0, MotionEvent.ACTION_DOWN,
                new int[]{0}, new float[]{10f}, new float[]{10f});
        MotionEvent ptrDown = obtainPointers(t0, t0 + 16L,
                MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{0, 1}, new float[]{10f, 70f}, new float[]{10f, 10f});
        // Міняємо індекси (ptr 1 на індексі 0, активний ptr 0 на індексі 1), щоб перевірити findPointerIndex
        MotionEvent move = obtainPointers(t0, t0 + 32L, MotionEvent.ACTION_MOVE,
                new int[]{1, 0}, new float[]{75f, 10f + dx}, new float[]{10f, 10f + dy});
        MotionEvent ptrUpPrimary = obtainPointers(t0, t0 + 48L,
                MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{1, 0}, new float[]{75f, 10f + dx}, new float[]{10f, 10f + dy});
        MotionEvent upSecondary = obtainPointers(t0, t0 + 64L, MotionEvent.ACTION_UP,
                new int[]{1}, new float[]{75f}, new float[]{10f});
        try {
            target.dispatchTouchEvent(down);
            target.dispatchTouchEvent(ptrDown);
            target.dispatchTouchEvent(move);
            target.dispatchTouchEvent(ptrUpPrimary);
            target.dispatchTouchEvent(upSecondary);
        } finally {
            down.recycle();
            ptrDown.recycle();
            move.recycle();
            ptrUpPrimary.recycle();
            upSecondary.recycle();
        }
    }

    static void dispatchTwoFingerSecondaryLiftFirst(View target, float dx, float dy) {
        long t0 = SystemClock.uptimeMillis();
        MotionEvent down = obtainPointers(t0, t0, MotionEvent.ACTION_DOWN,
                new int[]{0}, new float[]{10f}, new float[]{10f});
        MotionEvent ptrDown = obtainPointers(t0, t0 + 16L,
                MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{0, 1}, new float[]{10f, 70f}, new float[]{10f, 10f});
        MotionEvent ptrUpSecondary = obtainPointers(t0, t0 + 32L,
                MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{0, 1}, new float[]{10f, 70f}, new float[]{10f, 10f});
        MotionEvent move = obtainPointers(t0, t0 + 48L, MotionEvent.ACTION_MOVE,
                new int[]{0}, new float[]{10f + dx}, new float[]{10f + dy});
        MotionEvent up = obtainPointers(t0, t0 + 64L, MotionEvent.ACTION_UP,
                new int[]{0}, new float[]{10f + dx}, new float[]{10f + dy});
        try {
            target.dispatchTouchEvent(down);
            target.dispatchTouchEvent(ptrDown);
            target.dispatchTouchEvent(ptrUpSecondary);
            target.dispatchTouchEvent(move);
            target.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            ptrDown.recycle();
            ptrUpSecondary.recycle();
            move.recycle();
            up.recycle();
        }
    }

    static void dispatchMismatchedUpWithoutPointerUp(View target) {
        long t0 = SystemClock.uptimeMillis();
        MotionEvent down = obtainPointers(t0, t0, MotionEvent.ACTION_DOWN,
                new int[]{0}, new float[]{10f}, new float[]{10f});
        MotionEvent move = obtainPointers(t0, t0 + 16L, MotionEvent.ACTION_MOVE,
                new int[]{0}, new float[]{60f}, new float[]{25f});
        MotionEvent mismatchedUp = obtainPointers(t0, t0 + 32L, MotionEvent.ACTION_UP,
                new int[]{1}, new float[]{60f}, new float[]{25f});
        try {
            target.dispatchTouchEvent(down);
            target.dispatchTouchEvent(move);
            target.dispatchTouchEvent(mismatchedUp);
        } finally {
            down.recycle();
            move.recycle();
            mismatchedUp.recycle();
        }
    }

    private static MotionEvent obtainPointers(
            long downTime, long eventTime, int action, int[] ids, float[] xs, float[] ys
    ) {
        int count = ids.length;
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = ids[i];
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = xs[i];
            coords[i].y = ys[i];
            coords[i].pressure = 1f;
            coords[i].size = 1f;
        }
        return MotionEvent.obtain(downTime, eventTime, action, count, props, coords,
                0, 0, 1f, 1f, 0, 0, 0, 0);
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
