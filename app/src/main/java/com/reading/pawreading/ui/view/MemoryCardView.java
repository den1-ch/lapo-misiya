package com.reading.pawreading.ui.view;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.reading.pawreading.R;
import com.reading.pawreading.data.LevelRepository;
import com.reading.pawreading.data.model.MemoryCard;
import com.reading.pawreading.ui.util.JuicyTouchHelper;

import java.util.List;

/**
 * Картка гри «Пам’ять: Слово ↔ Картинка» (Рівень 3 — ui/view/):
 * - 4 стани: CLOSED (лапка Тосі), OPEN (слово з Букварним підсвічуванням + дуги або картинка), MATCHED (★), wobble
 * - Використовує лише офлайн-шрифт `sans-serif-rounded`
 */
public class MemoryCardView extends FrameLayout {

    private static final int COLOR_VOWEL = 0xFFE11D48;
    private static final int COLOR_CONSONANT = 0xFF1D4ED8;
    private static final int COLOR_READING_GOLD = 0xFFD97706;
    private static final int COLOR_ARC_CORAL = 0xFFFB7185;
    private static final int COLOR_ARC_GOLD = 0xFFF59E0B;
    private static final int COLOR_DOT_SLATE = 0xFF94A3B8;

    private final MemoryCard card;
    private final TextView backPawView;
    private final LinearLayout wordContainer;
    private final TextView wordTextView;
    private final SyllableArcStripView arcStripView;
    private final ImageView imageView;
    private final TextView speakButton;
    private final TextView matchBadge;
    private int highlightStart = -1;
    private int highlightEnd = -1;

    public MemoryCardView(
            Context context,
            MemoryCard card,
            Runnable onCardClick,
            Runnable onSpeakClick
    ) {
        super(context);
        this.card = card;
        float d = getResources().getDisplayMetrics().density;
        Typeface roundedBold = Typeface.create("sans-serif-rounded", Typeface.BOLD);

        setClickable(true);
        setFocusable(true);
        setElevation(5f * d);
        setPadding(Math.round(8 * d), Math.round(8 * d), Math.round(8 * d), Math.round(8 * d));

        backPawView = new TextView(context);
        backPawView.setText("🐾");
        backPawView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f);
        backPawView.setGravity(Gravity.CENTER);
        addView(backPawView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        wordContainer = new LinearLayout(context);
        wordContainer.setOrientation(LinearLayout.VERTICAL);
        wordContainer.setGravity(Gravity.CENTER);
        wordContainer.setPadding(Math.round(4 * d), Math.round(14 * d), Math.round(4 * d), 0);

        wordTextView = new TextView(context);
        wordTextView.setTypeface(roundedBold);
        wordTextView.setSingleLine(true);
        wordTextView.setGravity(Gravity.CENTER);
        int maxWordSp = Math.round(computeWordSp(card.getTask().getTargetWord().length()));
        wordTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, maxWordSp);
        wordTextView.setAutoSizeTextTypeUniformWithConfiguration(14, maxWordSp, 1, TypedValue.COMPLEX_UNIT_SP);
        wordContainer.addView(wordTextView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        arcStripView = new SyllableArcStripView(context, card.getTask().getTargetWord());
        LinearLayout.LayoutParams arcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(24 * d));
        arcLp.topMargin = Math.round(2 * d);
        arcLp.setMarginStart(Math.round(10 * d));
        arcLp.setMarginEnd(Math.round(10 * d));
        wordContainer.addView(arcStripView, arcLp);
        addView(wordContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int imgPad = Math.round(10 * d);
        imageView.setPadding(imgPad, imgPad, imgPad, imgPad);
        addView(imageView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        speakButton = new TextView(context);
        speakButton.setText("🔊");
        speakButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        speakButton.setGravity(Gravity.CENTER);
        speakButton.setBackgroundResource(R.drawable.bg_round_pill_active);
        speakButton.setClickable(true);
        speakButton.setFocusable(true);
        LayoutParams spkLp = new LayoutParams(Math.round(44 * d), Math.round(44 * d));
        spkLp.gravity = Gravity.TOP | Gravity.START;
        addView(speakButton, spkLp);

        matchBadge = new TextView(context);
        matchBadge.setText("★");
        matchBadge.setTypeface(roundedBold);
        matchBadge.setTextColor(0xFFFFFFFF);
        matchBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        matchBadge.setGravity(Gravity.CENTER);
        matchBadge.setBackgroundResource(R.drawable.bg_card_orange);
        LayoutParams badgeLp = new LayoutParams(Math.round(32 * d), Math.round(32 * d));
        badgeLp.gravity = Gravity.TOP | Gravity.END;
        addView(matchBadge, badgeLp);

        JuicyTouchHelper.attachSubtle(this);
        setOnClickListener(v -> onCardClick.run());
        speakButton.setOnClickListener(v -> onSpeakClick.run());

        renderBukvarText();
        syncState();
    }

    public MemoryCard getCard() {
        return card;
    }

    public ImageView getImageView() {
        return imageView;
    }

    public View getSpeakButton() {
        return speakButton;
    }

    public void syncState() {
        MemoryCard.State st = card.getState();
        boolean revealed = st != MemoryCard.State.CLOSED;
        boolean matched = st == MemoryCard.State.MATCHED;
        boolean isWord = card.getKind() == MemoryCard.Kind.WORD;

        setBackgroundResource(matched
                ? R.drawable.bg_memory_card_matched
                : (revealed ? R.drawable.bg_memory_card_open : R.drawable.bg_memory_card_back));

        backPawView.setVisibility(revealed ? GONE : VISIBLE);
        wordContainer.setVisibility(revealed && isWord ? VISIBLE : GONE);
        imageView.setVisibility(revealed && !isWord ? VISIBLE : GONE);
        speakButton.setVisibility(revealed && isWord ? VISIBLE : GONE);
        matchBadge.setVisibility(matched ? VISIBLE : GONE);
        arcStripView.setGold(matched);

        setContentDescription(revealed
                ? card.getTask().getTargetWord()
                : "Картка " + (card.getIndex() + 1));
    }

    public void highlightCharRange(int startIdx, int endIdx) {
        this.highlightStart = startIdx;
        this.highlightEnd = endIdx;
        renderBukvarText();
    }

    public void clearHighlight() {
        highlightCharRange(-1, -1);
    }

    public void playMismatchWobble() {
        float shift = 6f * getResources().getDisplayMetrics().density;
        ObjectAnimator.ofFloat(this, View.TRANSLATION_X, 0f, -shift, shift, -shift * 0.5f, 0f)
                .setDuration(320L)
                .start();
    }

    public void playMatchBounce() {
        JuicyTouchHelper.bounceJoyfully(this);
    }

    private void renderBukvarText() {
        String word = card.getTask().getTargetWord();
        SpannableStringBuilder sb = new SpannableStringBuilder(word);
        for (int i = 0; i < word.length(); i++) {
            boolean active = highlightStart >= 0 && i >= highlightStart && i <= highlightEnd;
            int color = active
                    ? COLOR_READING_GOLD
                    : (LevelRepository.isVowel(String.valueOf(word.charAt(i))) ? COLOR_VOWEL : COLOR_CONSONANT);
            sb.setSpan(new ForegroundColorSpan(color), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        wordTextView.setText(sb);
    }

    static float computeWordSp(int length) {
        if (length <= 3) return 40f;
        if (length == 4) return 34f;
        if (length <= 6) return 27f;
        return 20f;
    }

    private static final class SyllableArcStripView extends View {
        private final int charCount;
        private final List<int[]> spans;
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path arcPath = new Path();
        private boolean gold;

        SyllableArcStripView(Context context, String word) {
            super(context);
            this.charCount = Math.max(1, word.length());
            this.spans = LevelRepository.computeUkrainianSyllableSpans(word);
            float d = getResources().getDisplayMetrics().density;
            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);
            arcPaint.setStrokeWidth(3.2f * d);
            dotPaint.setStyle(Paint.Style.FILL);
        }

        void setGold(boolean isGold) {
            this.gold = isGold;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 4 || h <= 4 || spans.isEmpty()) return;

            float unitW = (float) w / charCount;
            arcPaint.setColor(gold ? COLOR_ARC_GOLD : COLOR_ARC_CORAL);
            dotPaint.setColor(gold ? COLOR_ARC_GOLD : COLOR_DOT_SLATE);

            for (int i = 0; i < spans.size(); i++) {
                int[] sp = spans.get(i);
                float x1 = sp[0] * unitW + unitW * 0.14f;
                float x2 = (sp[1] + 1) * unitW - unitW * 0.14f;
                float midX = (x1 + x2) * 0.5f;
                arcPath.reset();
                arcPath.moveTo(x1, 3f);
                arcPath.quadTo(midX, h - 3f, x2, 3f);
                canvas.drawPath(arcPath, arcPaint);

                if (i < spans.size() - 1) {
                    int nextStart = spans.get(i + 1)[0];
                    float dotX = ((sp[1] + 1) * unitW + nextStart * unitW) * 0.5f;
                    canvas.drawCircle(dotX, h * 0.35f, 2.5f, dotPaint);
                }
            }
        }
    }
}
