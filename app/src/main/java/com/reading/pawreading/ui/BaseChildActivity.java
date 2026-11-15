package com.reading.pawreading.ui;

import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.ui.util.JuicyTouchHelper;
import com.reading.pawreading.ui.view.PuppyMascotView;

/**
 * Базова Activity із захистом для 4-річної дитини (Child-proofing) та живою підтримкою маскота Тосі:
 * - Sticky Immersive Mode (приховує системні панелі навігації від випадкових натискань)
 * - Утримує екран увімкненим під час гри
 * - Автоматично підключає пружинну фізику JuicyTouchHelper до спільних кнопок навігації
 * - Керує емоціями живого цуценяти Тосі (PuppyMascotView), якщо воно присутнє на екрані
 */
public abstract class BaseChildActivity extends AppCompatActivity {

    @Nullable
    protected PuppyMascotView mascotView;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        enableImmersiveMode();
    }

    @Override
    public void setContentView(@LayoutRes int layoutResID) {
        super.setContentView(layoutResID);
        bindCommonChildUi();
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
    protected void onPause() {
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
