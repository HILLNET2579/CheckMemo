package com.checkmemo.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * A list of rows, inside a ScrollView, with gestures: swipe a row left to delete it or right to change it,
 * and, when it can be sorted, hold a row (or pull its handle) to move it.
 */
@SuppressLint("ViewConstructor")
final class RowList extends LinearLayout {

    interface Listener {
        /** The row was swiped to the right. */
        void change(int index);

        /** The row was swiped to the left. */
        void delete(int index);

        /** The row was dropped at another place. */
        void move(int from, int to);
    }

    private final Listener listener;
    private final MemoActivity ui;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int slop, gap;
    private final Runnable hold = this::startDrag, autoScroll = this::autoScroll;

    /** Whether rows can be moved, and deleted by a swipe; whether a deleted row slides out at once. */
    boolean sortable, deletable = true, slidesOut;

    private View row;
    private float downX, downY, lastRawY, dragRawY;
    private int dragScroll, from, to;
    private boolean swiping, dragging;

    RowList(MemoActivity ui, Listener listener) {
        super(ui);
        this.ui = ui;
        this.listener = listener;
        slop = ViewConfiguration.get(ui).getScaledTouchSlop();
        gap = ui.dp(8);
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        setClipChildren(false);
        paint.setTextSize(ui.dp(14));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
    }

    void addRow(View v, View handle) {
        v.setTag(handle);
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        p.topMargin = gap;
        addView(v, p);
    }

    private View rowAt(float y) {
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            // A row whose words are being typed keeps its touches for itself
            if (y >= c.getTop() && y < c.getBottom()) return c.hasFocus() ? null : c;
        }
        return null;
    }

    private boolean onHandle(View v, float x, float y) {
        if (!sortable || !(v.getTag() instanceof View)) return false;
        View handle = (View) v.getTag();
        Rect r = new Rect(0, 0, handle.getWidth(), handle.getHeight());
        offsetDescendantRectToMyCoords(handle, r);
        return r.contains((int) x, (int) y);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return follow(e);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        // A touch that starts here has already been seen by onInterceptTouchEvent
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return row != null;
        follow(e);
        return true;
    }

    /** Follows the finger. Returns whether the touch belongs to a gesture, and no longer to the row's own views. */
    private boolean follow(MotionEvent e) {
        lastRawY = e.getRawY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                reset();
                row = rowAt(e.getY());
                downX = e.getX();
                downY = e.getY();
                if (row == null) return false;
                if (onHandle(row, downX, downY)) {
                    startDrag();
                    return true;
                }
                if (sortable) postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                return false;
            case MotionEvent.ACTION_MOVE:
                if (row == null) return false;
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (!dragging && !swiping && Math.hypot(dx, dy) > slop) {
                    removeCallbacks(hold);
                    if (Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        swiping = true;
                        keepTouch();
                    }
                }
                if (dragging) drag();
                if (swiping) {
                    row.setTranslationX(deletable ? dx : Math.max(0, dx));
                    invalidate();
                }
                return dragging || swiping;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                boolean mine = dragging || swiping;
                if (dragging) drop();
                else if (swiping) release();
                return mine;
            case MotionEvent.ACTION_CANCEL:
                reset();
                return false;
            default:
                return dragging || swiping;
        }
    }

    private void keepTouch() {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
    }

    private void reset() {
        removeCallbacks(hold);
        removeCallbacks(autoScroll);
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            c.animate().cancel();
            c.setTranslationX(0);
            c.setTranslationY(0);
            c.setTranslationZ(0);
        }
        row = null;
        swiping = dragging = false;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(hold);
        removeCallbacks(autoScroll);
        super.onDetachedFromWindow();
    }

    // ---- swipe ----

    private void release() {
        View v = row;
        int index = indexOfChild(v);
        float x = v.getTranslationX();
        swiping = false;
        if (Math.abs(x) < getWidth() * 0.3f) {
            back(v);
        } else if (x > 0) {
            back(v);
            listener.change(index);
        } else if (slidesOut) {
            v.animate().translationX(-getWidth()).setDuration(150).setUpdateListener(a -> invalidate())
                    .withEndAction(() -> listener.delete(index));
        } else {
            back(v);
            listener.delete(index);
        }
    }

    private void back(View v) {
        v.animate().translationX(0).setDuration(150).setUpdateListener(a -> invalidate());
    }

    /** What a swipe will do, shown in the space that the row leaves. */
    @Override
    protected void onDraw(Canvas canvas) {
        if (row == null || row.getTranslationX() == 0) return;
        boolean delete = row.getTranslationX() < 0;
        int r = ui.dp(12);
        paint.setColor(delete ? ui.error : ui.accent);
        canvas.drawRoundRect(row.getLeft(), row.getTop(), row.getRight(), row.getBottom(), r, r, paint);
        String s = delete ? "삭제" : "수정";
        paint.setColor(delete ? ui.ground : ui.onAccent);
        float y = (row.getTop() + row.getBottom() - paint.ascent() - paint.descent()) / 2f;
        canvas.drawText(s, delete ? row.getRight() - ui.dp(20) - paint.measureText(s) : row.getLeft() + ui.dp(20), y, paint);
    }

    // ---- move ----

    private int scrolled() {
        return getParent() instanceof ScrollView ? ((ScrollView) getParent()).getScrollY() : 0;
    }

    private void startDrag() {
        if (row == null) return;
        dragging = true;
        from = to = indexOfChild(row);
        dragRawY = lastRawY;
        dragScroll = scrolled();
        keepTouch();
        row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        row.animate().translationZ(ui.dp(8)).setDuration(100);
        postOnAnimation(autoScroll);
    }

    private void drag() {
        float y = lastRawY - dragRawY + scrolled() - dragScroll;
        y = Math.max(gap - row.getTop(), Math.min(getHeight() - row.getBottom(), y));
        row.setTranslationY(y);
        float middle = (row.getTop() + row.getBottom()) / 2f + y;
        int at = from;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            float m = (c.getTop() + c.getBottom()) / 2f;
            if (i < from && middle < m) at = Math.min(at, i);
            if (i > from && middle > m) at = i;
        }
        if (at == to) return;
        to = at;
        int step = row.getHeight() + gap;
        for (int i = 0; i < getChildCount(); i++) {
            if (i == from) continue;
            int shift = i > from && i <= to ? -step : i < from && i >= to ? step : 0;
            getChildAt(i).animate().translationY(shift).setDuration(120);
        }
    }

    /** Scrolls on while a row is held near the upper or lower edge. */
    private void autoScroll() {
        if (!dragging || !(getParent() instanceof ScrollView)) return;
        ScrollView s = (ScrollView) getParent();
        int[] at = new int[2];
        s.getLocationOnScreen(at);
        float edge = ui.dp(56), up = at[1] + edge - lastRawY, down = lastRawY - (at[1] + s.getHeight() - edge);
        int before = s.getScrollY();
        if (up > 0) s.scrollBy(0, -Math.round(Math.min(up, edge) / 5));
        else if (down > 0) s.scrollBy(0, Math.round(Math.min(down, edge) / 5));
        if (s.getScrollY() != before) drag();
        postOnAnimation(autoScroll);
    }

    private void drop() {
        int a = from, b = to;
        reset();
        if (a != b) listener.move(a, b);
    }
}
