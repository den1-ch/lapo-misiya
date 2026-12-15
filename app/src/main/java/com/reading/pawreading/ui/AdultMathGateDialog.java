package com.reading.pawreading.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import com.reading.pawreading.R;
import com.reading.pawreading.audio.SoundManager;
import com.reading.pawreading.ui.util.JuicyTouchHelper;

import java.util.Random;

/**
 * Посилений Батьківський шлюз (Adult Math Gate) — Рівень 4 (ui/).
 * - Доросла арифметика: множення (6..9 × 4..9) або двозначне додавання (14..38 + 13..29)
 * - Компактна цифрова клавіатура (0–9, ⌫, OK) без можливості вгадати за 4 кнопки
 * - При помилковій відповіді одразу генерується новий приклад (повний паритет з iPadOS)
 */
public final class AdultMathGateDialog {

    public static final class Challenge {
        public final String label;
        public final int answer;

        public Challenge(String label, int answer) {
            this.label = label;
            this.answer = answer;
        }
    }

    private static final int MAX_DIGITS = 3;
    private static final String[][] KEYPAD_ROWS = {
            {"1", "2", "3"},
            {"4", "5", "6"},
            {"7", "8", "9"},
            {"⌫", "0", "OK"}
    };

    private AdultMathGateDialog() {
    }

    @NonNull
    public static Challenge generateChallenge(@NonNull Random rng, @Nullable String prevLabel) {
        for (int attempt = 0; attempt < 8; attempt++) {
            boolean useMultiply = rng.nextFloat() < 0.55f;
            String label;
            int answer;
            if (useMultiply) {
                int a = 6 + rng.nextInt(4); // 6..9
                int b = 4 + rng.nextInt(6); // 4..9
                label = a + " × " + b + " = ?";
                answer = a * b;
            } else {
                int a = 14 + rng.nextInt(25); // 14..38
                int b = 13 + rng.nextInt(17); // 13..29
                label = a + " + " + b + " = ?";
                answer = a + b;
            }
            if (prevLabel == null || !prevLabel.equals(label)) {
                return new Challenge(label, answer);
            }
        }
        return new Challenge("7 × 8 = ?", 56);
    }

    @Nullable
    public static AlertDialog show(
            @NonNull Activity activity,
            @NonNull SoundManager soundManager,
            @NonNull Runnable onUnlocked
    ) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return null;
        }
        soundManager.playSound(R.raw.snd_pop);

        final Random rng = new Random();
        final Challenge[] current = {generateChallenge(rng, null)};
        final StringBuilder entered = new StringBuilder();
        final boolean[] unlocked = {false};
        final Typeface roundedBold = Typeface.create("sans-serif-rounded", Typeface.BOLD);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setMotionEventSplittingEnabled(false);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        container.setMotionEventSplittingEnabled(false);
        int pad = dp(activity, 18);
        container.setPadding(pad, pad, pad, pad);
        container.setBackgroundResource(R.drawable.bg_modal_card);
        scroll.addView(container);

        TextView tvTitle = makeText(activity, activity.getString(R.string.parent_gate_title), 20f,
                ContextCompat.getColor(activity, R.color.text_navy), roundedBold);
        container.addView(tvTitle);

        TextView tvSubtitle = makeText(activity, activity.getString(R.string.parent_gate_subtitle), 14f,
                ContextCompat.getColor(activity, R.color.text_slate), null);
        tvSubtitle.setPadding(0, dp(activity, 4), 0, dp(activity, 10));
        container.addView(tvSubtitle);

        // Панель прикладу та поля відповіді
        LinearLayout eqRow = new LinearLayout(activity);
        eqRow.setOrientation(LinearLayout.HORIZONTAL);
        eqRow.setGravity(Gravity.CENTER);
        eqRow.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        eqRow.setBackground(makeRoundedBox(activity, "#F0F9FF", "#BAE6FD", 2, 18));
        LinearLayout.LayoutParams eqRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        eqRow.setLayoutParams(eqRowLp);

        TextView tvEquation = makeText(activity, current[0].label, 25f,
                ContextCompat.getColor(activity, R.color.text_navy), roundedBold);
        eqRow.addView(tvEquation);

        TextView tvAnswer = makeText(activity, "—", 24f,
                ContextCompat.getColor(activity, R.color.paw_blue_dark), roundedBold);
        tvAnswer.setBackground(makeRoundedBox(activity, "#FFFFFF", "#38BDF8", 2, 14));
        tvAnswer.setMinWidth(dp(activity, 68));
        tvAnswer.setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 4));
        LinearLayout.LayoutParams ansLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ansLp.setMarginStart(dp(activity, 12));
        tvAnswer.setLayoutParams(ansLp);
        eqRow.addView(tvAnswer);
        container.addView(eqRow);

        TextView tvError = makeText(activity, "", 13f, Color.parseColor("#E11D48"), roundedBold);
        tvError.setMinLines(1);
        tvError.setPadding(0, dp(activity, 6), 0, dp(activity, 6));
        container.addView(tvError);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(scroll)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        Runnable refreshAnswer = () -> tvAnswer.setText(entered.length() == 0 ? "—" : entered.toString());

        Runnable submitAnswer = () -> {
            if (unlocked[0]) {
                return;
            }
            if (entered.length() == 0) {
                soundManager.playSound(R.raw.snd_wrong);
                tvError.setText(R.string.parent_gate_empty_error);
                return;
            }
            int parsed;
            try {
                parsed = Integer.parseInt(entered.toString());
            } catch (NumberFormatException e) {
                parsed = Integer.MIN_VALUE;
            }
            if (parsed == current[0].answer) {
                unlocked[0] = true;
                soundManager.playSound(R.raw.snd_snap);
                dialog.dismiss();
                onUnlocked.run();
            } else {
                soundManager.playSound(R.raw.snd_wrong);
                current[0] = generateChallenge(rng, current[0].label);
                entered.setLength(0);
                tvEquation.setText(current[0].label);
                tvError.setText(R.string.parent_gate_wrong_error);
                refreshAnswer.run();
            }
        };

        // Компактна цифрова клавіатура 3×4 (0–9, ⌫, OK)
        LinearLayout keypad = new LinearLayout(activity);
        keypad.setOrientation(LinearLayout.VERTICAL);
        keypad.setMotionEventSplittingEnabled(false);
        LinearLayout.LayoutParams kpLp = new LinearLayout.LayoutParams(
                dp(activity, 264), LinearLayout.LayoutParams.WRAP_CONTENT);
        keypad.setLayoutParams(kpLp);

        int keyGap = dp(activity, 8);
        int keyHeight = dp(activity, 48);

        for (int r = 0; r < KEYPAD_ROWS.length; r++) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setMotionEventSplittingEnabled(false);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowLp.topMargin = keyGap;
            row.setLayoutParams(rowLp);

            for (int c = 0; c < KEYPAD_ROWS[r].length; c++) {
                String token = KEYPAD_ROWS[r][c];
                TextView btn = new TextView(activity);
                LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(0, keyHeight, 1f);
                if (c > 0) btnLp.setMarginStart(keyGap);
                btn.setLayoutParams(btnLp);
                btn.setGravity(Gravity.CENTER);
                btn.setText(token);
                btn.setTypeface(roundedBold);

                if ("OK".equals(token)) {
                    btn.setBackgroundResource(R.drawable.bg_tile_emerald);
                    btn.setTextColor(Color.WHITE);
                    btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
                } else if ("⌫".equals(token)) {
                    btn.setBackground(makeRoundedBox(activity, "#FEE2E2", "#FCA5A5", 2, 16));
                    btn.setTextColor(Color.parseColor("#B91C1C"));
                    btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
                } else {
                    btn.setBackgroundResource(R.drawable.bg_tile_blue);
                    btn.setTextColor(Color.WHITE);
                    btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
                }

                JuicyTouchHelper.attach(btn);
                btn.setOnClickListener(v -> {
                    if ("⌫".equals(token)) {
                        if (entered.length() > 0) {
                            entered.deleteCharAt(entered.length() - 1);
                            tvError.setText("");
                            refreshAnswer.run();
                        }
                    } else if ("OK".equals(token)) {
                        submitAnswer.run();
                    } else if (entered.length() < MAX_DIGITS) {
                        entered.append(token);
                        tvError.setText("");
                        soundManager.playEffectPitched(R.raw.snd_pop, 1.15f, 0.30f);
                        refreshAnswer.run();
                    }
                });
                row.addView(btn);
            }
            keypad.addView(row);
        }
        container.addView(keypad);

        TextView btnCancel = makeText(activity, activity.getString(R.string.parent_gate_cancel), 15f,
                ContextCompat.getColor(activity, R.color.text_slate), roundedBold);
        btnCancel.setBackgroundResource(R.drawable.bg_floating_pill);
        btnCancel.setPadding(dp(activity, 24), dp(activity, 9), dp(activity, 24), dp(activity, 9));
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cancelLp.topMargin = dp(activity, 12);
        btnCancel.setLayoutParams(cancelLp);
        JuicyTouchHelper.attach(btnCancel);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        container.addView(btnCancel);

        if (activity instanceof LifecycleOwner) {
            final Lifecycle lifecycle = ((LifecycleOwner) activity).getLifecycle();
            if (lifecycle.getCurrentState() == Lifecycle.State.DESTROYED) {
                return null;
            }
            final DefaultLifecycleObserver destroyObserver = new DefaultLifecycleObserver() {
                @Override
                public void onDestroy(@NonNull LifecycleOwner owner) {
                    if (dialog.isShowing()) {
                        dialog.dismiss();
                    }
                    lifecycle.removeObserver(this);
                }
            };
            lifecycle.addObserver(destroyObserver);
            dialog.setOnDismissListener(d -> lifecycle.removeObserver(destroyObserver));
        }

        dialog.show();
        return dialog;
    }

    private static TextView makeText(
            Activity activity, String text, float sizeSp, int color, @Nullable Typeface tf
    ) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        if (tf != null) tv.setTypeface(tf);
        return tv;
    }

    private static GradientDrawable makeRoundedBox(
            Activity activity, String fillHex, String strokeHex, int strokeDp, int radiusDp
    ) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setCornerRadius(dp(activity, radiusDp));
        gd.setStroke(dp(activity, strokeDp), Color.parseColor(strokeHex));
        return gd;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
