package com.reading.pawreading.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.DrawableRes;
import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.data.FamilyPhotoStore;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.PuppyMascotView;

/**
 * Базова Activity із захистом для 4-річної дитини (Child-proofing), підтримкою Edge-to-Edge (Android 15/16)
 * та живою підтримкою маскота Тосі:
 * - Edge-to-Edge + коректні WindowInsetsCompat (systemBars | displayCutout) для захисту HUD від вирізу камери
 * - Sticky Immersive Mode (приховує системні панелі навігації від випадкових натискань)
 * - Утримує екран увімкненим під час гри
 * - Автоматично підключає пружинну фізику JuicyTouchHelper до спільних кнопок навігації
 * - Керує емоціями живого цуценяти Тосі (PuppyMascotView), якщо воно присутнє на екрані
 */
public abstract class BaseChildActivity extends AppCompatActivity {

    static final String STATE_TASK_INDEX = "state_task_index";

    @Nullable
    protected PuppyMascotView mascotView;

    @NonNull
    protected Insets safeAreaInsets = Insets.NONE;

    protected boolean isResumed = false;

    protected boolean isActivityActive() {
        return isResumed && !isFinishing() && !isDestroyed();
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(
                this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        enableImmersiveMode();
    }

    @Override
    public void setContentView(@LayoutRes int layoutResID) {
        super.setContentView(layoutResID);
        applyEdgeToEdgeInsets();
        bindCommonChildUi();
    }

    private void applyEdgeToEdgeInsets() {
        View target = findViewById(R.id.safeContentContainer);
        if (target == null) {
            target = findViewById(android.R.id.content);
        }
        if (target == null) {
            return;
        }

        final int initialLeft = target.getPaddingLeft();
        final int initialTop = target.getPaddingTop();
        final int initialRight = target.getPaddingRight();
        final int initialBottom = target.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            Insets safe = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initialLeft + safe.left,
                    initialTop + safe.top,
                    initialRight + safe.right,
                    initialBottom + safe.bottom
            );
            safeAreaInsets = safe;
            onSafeAreaInsetsChanged(safe);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(target);
    }

    /**
     * Хук для екранів із програмним позиціонуванням елементів поверх повноекранної сцени
     * (зокрема {@link SyllableBridgeActivity}), щоб уникати перекриття вирізом камери та системними панелями.
     */
    protected void onSafeAreaInsetsChanged(@NonNull Insets insets) {
        // За замовчуванням достатньо padding на safeContentContainer
    }

    /**
     * Підставляє локальне сімейне фото для ТАТО/МАМА/БАБА/ДІДО, якщо воно збережене у FamilyPhotoStore,
     * або стандартний векторний drawable у всіх інших випадках.
     */
    protected void bindCharacterImage(@NonNull ImageView target, @DrawableRes int defaultDrawableRes) {
        Bitmap custom = FamilyPhotoStore.getInstance(this).loadBitmapForDrawable(defaultDrawableRes);
        if (custom != null) {
            target.setImageBitmap(custom);
        } else {
            target.setImageResource(defaultDrawableRes);
        }
    }

    /**
     * Безпечно відновлює індекс завдання з {@link Bundle} у межах {@code [0, size - 1]}.
     */
    protected static int restoreClampedIndex(@Nullable Bundle savedInstanceState, @NonNull String key, int size) {
        if (savedInstanceState == null || size <= 0) {
            return 0;
        }
        return clampIndex(savedInstanceState.getInt(key, 0), size);
    }

    /**
     * Обмежує індекс у допустимі межі {@code [0, size - 1]} (або {@code 0}, якщо список порожній).
     */
    protected static int clampIndex(int index, int size) {
        if (size <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(index, size - 1));
    }

    protected void stylePillChip(@NonNull TextView pill, boolean active) {
        pill.setBackgroundResource(active ? R.drawable.bg_round_pill_active : R.drawable.bg_round_pill_inactive);
        pill.setTextColor(ContextCompat.getColor(this, active ? R.color.white : R.color.text_navy));
    }

    protected int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    protected static Rect getScreenRect(@NonNull View view) {
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        return new Rect(loc[0], loc[1], loc[0] + view.getWidth(), loc[1] + view.getHeight());
    }

    /**
     * Безпечно повертає дитину на головний екран без подвійного {@code finish()}
     * (усуває {@code W/ActivityTaskManager: Duplicate finish request} при поверненні до вже наявної MainActivity).
     */
    protected void navigateToHome(
            @NonNull SoundManager soundManager,
            boolean cancelSequenceFirst,
            @NonNull Class<? extends AppCompatActivity> homeActivityClass
    ) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (cancelSequenceFirst) {
            soundManager.cancelSequence();
            soundManager.playEffect(R.raw.snd_pop);
        } else {
            soundManager.playSound(R.raw.snd_pop);
        }
        if (isTaskRoot()) {
            Intent intent = new Intent(this, homeActivityClass);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        }
        finish();
    }

    private void bindCommonChildUi() {
        View btnHome = findViewById(R.id.btnHome);
        View btnListen = findViewById(R.id.btnListen);
        JuicyTouchHelper.attachToAll(btnHome, btnListen);

        View helper = findViewById(R.id.ivPuppyHelper);
        if (helper instanceof PuppyMascotView) {
            mascotView = (PuppyMascotView) helper;
        } else {
            View badge = findViewById(R.id.ivMascotBadge);
            if (badge instanceof PuppyMascotView) {
                mascotView = (PuppyMascotView) badge;
            }
        }
    }

    public void mascotListen(long durationMs) {
        if (mascotView != null) {
            mascotView.listenFor(durationMs);
        }
    }

    public void mascotCelebrate() {
        if (mascotView != null) {
            mascotView.celebrate();
        }
    }

    public void mascotHint() {
        if (mascotView != null) {
            mascotView.showHintGesture();
        }
    }

    public void mascotEncourage() {
        if (mascotView != null) {
            mascotView.encourage();
        }
    }

    public void mascotIdle() {
        if (mascotView != null) {
            mascotView.setIdle();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
    }

    @Override
    protected void onPause() {
        isResumed = false;
        SoundManager.getInstance(this).stopAll();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            enableImmersiveMode();
        }
    }

    private void enableImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.hide(WindowInsetsCompat.Type.systemBars());
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            );
        }
    }
}
