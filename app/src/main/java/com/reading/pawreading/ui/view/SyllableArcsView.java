package com.reading.pawreading.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

import com.reading.pawreading.data.LevelRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * Ритмічні складові дуги Букваря («МА-МА», «РИ-БА», «ПО-ЇЗД») під слотами літер у Грі 4 (v3.0):
 * наочно показують дитині поділ слова на склади та послідовно засвічуються золотим сяйвом при читанні!
 */
public class SyllableArcsView extends View {

    private final List<int[]> syllableSpans = new ArrayList<>();
    private LinearLayout slotsContainer;
    private boolean[] filledSlots;
    private int highlightedLetterIdx = -1;
    private boolean allLit = false;

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arcPath = new Path();

    public SyllableArcsView(Context context) {
        super(context);
        init();
    }

    public SyllableArcsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SyllableArcsView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setStrokeWidth(3.6f * d);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setStrokeWidth(7.5f * d);
    }

    public void bindWord(String word, LinearLayout slotsLayout, boolean[] slotFilledState) {
        this.slotsContainer = slotsLayout;
        this.filledSlots = slotFilledState;
        this.highlightedLetterIdx = -1;
        this.allLit = false;
        computeUkrainianSyllableSpans(word);
        invalidate();
    }

    public void updateProgress(boolean[] slotFilledState) {
        this.filledSlots = slotFilledState;
        invalidate();
    }

    public void highlightLetterIndex(int letterIdx) {
        this.highlightedLetterIdx = letterIdx;
        invalidate();
    }

    public void celebrateAllArcs() {
        this.highlightedLetterIdx = -1;
        this.allLit = true;
        invalidate();
    }

    /**
     * Обчислює межі українських складів за голосними центрами для дитячого Букваря.
     */
    private void computeUkrainianSyllableSpans(String word) {
        syllableSpans.clear();
        if (word == null || word.isEmpty()) return;

        int n = word.length();
        List<Integer> vowelPositions = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String ch = String.valueOf(word.charAt(i));
            if (LevelRepository.isVowel(ch)) {
                vowelPositions.add(i);
            }
        }

        if (vowelPositions.size() <= 1) {
            syllableSpans.add(new int[]{0, n - 1});
            return;
        }

        int start = 0;
        for (int vIdx = 0; vIdx < vowelPositions.size(); vIdx++) {
            if (vIdx == vowelPositions.size() - 1) {
                syllableSpans.add(new int[]{start, n - 1});
            } else {
                int v1 = vowelPositions.get(vIdx);
                int v2 = vowelPositions.get(vIdx + 1);
                int consonantsBetween = v2 - v1 - 1;
                int end;
                if (consonantsBetween <= 1) {
                    // Відкритий склад: МА-МА, РИ-БА, МО-ЛО-КО
                    end = v1;
                } else {
                    // При збігу приголосних або апострофі перша частина лишається з поточним складом (СОН-ЦЕ, СІМ'-Я)
                    end = v1 + 1;
                    if (end + 1 < n && word.charAt(end) == '\'') {
                        end = v1;
                    } else if (end + 1 < n && word.charAt(end + 1) == '\'') {
                        end = end + 1;
                    }
                }
                syllableSpans.add(new int[]{start, end});
                start = end + 1;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (slotsContainer == null || slotsContainer.getChildCount() == 0 || syllableSpans.isEmpty()) {
            return;
        }

        float d = getResources().getDisplayMetrics().density;
        int childCount = slotsContainer.getChildCount();

        int[] myLoc = new int[2];
        int[] containerLoc = new int[2];
        getLocationInWindow(myLoc);
        slotsContainer.getLocationInWindow(containerLoc);
        float offsetX = containerLoc[0] - myLoc[0];

        float topY = 4f * d;
        float dipY = getHeight() - 4f * d;

        for (int s = 0; s < syllableSpans.size(); s++) {
            int[] span = syllableSpans.get(s);
            int firstIdx = Math.max(0, Math.min(childCount - 1, span[0]));
            int lastIdx = Math.max(0, Math.min(childCount - 1, span[1]));

            View firstChild = slotsContainer.getChildAt(firstIdx);
            View lastChild = slotsContainer.getChildAt(lastIdx);
            if (firstChild == null || lastChild == null) continue;

            float leftX = offsetX + firstChild.getLeft() + 8f * d;
            float rightX = offsetX + lastChild.getRight() - 8f * d;
            if (rightX <= leftX) continue;

            boolean spanCompleted = isSpanFilled(firstIdx, lastIdx);
            boolean spanActiveNow = (highlightedLetterIdx >= firstIdx && highlightedLetterIdx <= lastIdx);

            arcPath.reset();
            arcPath.moveTo(leftX, topY);
            arcPath.quadTo((leftX + rightX) * 0.5f, dipY, rightX, topY);

            if (allLit || spanActiveNow) {
                glowPaint.setColor(0x55FACC15);
                canvas.drawPath(arcPath, glowPaint);
                arcPaint.setColor(0xFFF59E0B);
            } else if (spanCompleted) {
                arcPaint.setColor(0xFFFB7185);
            } else {
                arcPaint.setColor(0xFFCBD5E1);
            }
            canvas.drawPath(arcPath, arcPaint);

            // Роздільна крапочка Букваря між складами
            if (s < syllableSpans.size() - 1) {
                View nextChild = slotsContainer.getChildAt(Math.min(childCount - 1, lastIdx + 1));
                if (nextChild != null) {
                    float midDotX = offsetX + (lastChild.getRight() + nextChild.getLeft()) * 0.5f;
                    dotPaint.setColor((allLit || spanCompleted) ? 0xFFF59E0B : 0xFFCBD5E1);
                    canvas.drawCircle(midDotX, topY + 3f * d, 2.5f * d, dotPaint);
                }
            }
        }
    }

    private boolean isSpanFilled(int from, int to) {
        if (filledSlots == null) return false;
        for (int i = from; i <= to && i < filledSlots.length; i++) {
            if (!filledSlots[i]) return false;
        }
        return true;
    }
}
