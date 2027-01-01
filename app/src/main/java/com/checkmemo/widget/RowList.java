package com.checkmemo.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * A list of rows with thin lines between them, inside a ScrollView, with gestures: swipe a row to delete or change it, as set in the menu,
 * and, when it can be sorted, hold a row, push it down or pull its handle to move it.
 */
@SuppressLint("ViewConstructor")
final class RowList extends LinearLayout {

    interface Listener {
        /** The row was swiped to change it. */
        void change(int index);

        /** The row was swiped to delete it. */
        void delete(int index);

        /** The row was dropped at another place. */
        void move(int from, int to);
    }

    /** A press of this length before a push down means moving the row, and not scrolling the list. */
    private static final int PRESS_MS = 150;

    private final Listener listener;
    private final MemoActivity ui;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int slop, gap, leftAction, rightAction, holdMs;
    private final float distance;
    private final Drawable trash, pencil;
    private final Runnable hold = this::startDrag, autoScroll = this::autoScroll;

    /** Whether rows can be moved; whether a deleted row slides out at once; whether a swipe can change a row. */
    boolean sortable, slidesOut, changeable = true;

    private View row;
    private float downX, downY, lastRawY, dragRawY;
    private int dragScroll, from, to;
    private boolean swiping, dragging;

    RowList(MemoActivity ui, Listener listener) {
        super(ui);
        this.ui = ui;
        this.listener = listener;
        slop = ViewConfiguration.get(ui).getScaledTouchSlop();
        // The line between two rows is drawn in the gap
        gap = ui.dp(1);
        leftAction = Store.swipe(ui, true);
        rightAction = Store.swipe(ui, false);
        distance = Store.swipeDistance(ui) / 100f;
        holdMs = Store.holdMs(ui);
        trash = ui.getDrawable(R.drawable.ic_trash).mutate();
        pencil = ui.getDrawable(R.drawable.ic_edit).mutate();
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        setClipChildren(false);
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
                if (sortable) {
                    postDelayed(hold, holdMs);
                    // The list decides first what a move means; it gives the touch back for scrolling
                    keepTouch(true);
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (row == null) return false;
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (!dragging && !swiping && Math.hypot(dx, dy) > slop) {
                    removeCallbacks(hold);
                    if (Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        swiping = true;
                        keepTouch(true);
                    } else if (sortable && dy > 0 && (e.getEventTime() - e.getDownTime() >= PRESS_MS || scrolled() == 0)) {
                        startDrag();
                    } else {
                        keepTouch(false);
                        row = null;
                        return false;
                    }
                }
                if (dragging) drag();
                if (swiping) {
                    row.setTranslationX(action(dx) == Store.SWIPE_NONE ? 0 : dx);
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

    private void keepTouch(boolean keep) {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(keep);
    }

    /** What a swipe does, by its direction. */
    private int action(float x) {
        int action = x < 0 ? leftAction : rightAction;
        return action == Store.SWIPE_EDIT && !changeable ? Store.SWIPE_NONE : action;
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
        if (Math.abs(x) < Math.max(slop, getWidth() * distance)) {
            back(v);
        } else if (action(x) == Store.SWIPE_EDIT) {
            back(v);
            listener.change(index);
        } else if (slidesOut) {
            v.animate().translationX(Math.signum(x) * getWidth()).setDuration(ui.ms(150)).setUpdateListener(a -> invalidate())
                    .withEndAction(() -> listener.delete(index));
        } else {
            back(v);
            listener.delete(index);
        }
    }

    private void back(View v) {
        v.animate().translationX(0).setDuration(ui.ms(150)).setUpdateListener(a -> invalidate());
    }

    /** The lines, and what a swipe will do, shown in the space that the row leaves. */
    @Override
    protected void onDraw(Canvas canvas) {
        paint.setColor(ui.track);
        for (int i = 1; i < getChildCount(); i++) {
            int top = getChildAt(i).getTop();
            canvas.drawRect(0, top - gap, getWidth(), top, paint);
        }
        if (row == null || row.getTranslationX() == 0) return;
        boolean left = row.getTranslationX() < 0, delete = action(row.getTranslationX()) == Store.SWIPE_DELETE;
        int size = ui.dp(24), side = ui.dp(20);
        paint.setColor(delete ? ui.error : ui.accent);
        canvas.drawRect(row.getLeft(), row.getTop(), row.getRight(), row.getBottom(), paint);
        Drawable icon = delete ? trash : pencil;
        icon.setTint(delete ? ui.ground : ui.onAccent);
        int x = left ? row.getRight() - side - size : row.getLeft() + side, y = (row.getTop() + row.getBottom() - size) / 2;
        icon.setBounds(x, y, x + size, y + size);
        icon.draw(canvas);
    }

    // ---- move ----

    /** The ScrollView around the list, which may hold more than the list; null when there is none. */
    private ScrollView scroller() {
        ViewParent p = getParent();
        while (p != null && !(p instanceof ScrollView)) p = p.getParent();
        return (ScrollView) p;
    }

    private int scrolled() {
        ScrollView s = scroller();
        return s == null ? 0 : s.getScrollY();
    }

    private void startDrag() {
        if (row == null) return;
        dragging = true;
        from = to = indexOfChild(row);
        dragRawY = lastRawY;
        dragScroll = scrolled();
        keepTouch(true);
        row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        row.animate().translationZ(ui.dp(8)).setDuration(ui.ms(100));
        postOnAnimation(autoScroll);
    }

    /** The place of a row that is held at top to bottom, by the middles of all rows before the move. */
    static int place(float[] middles, int from, float top, float bottom) {
        int at = from;
        for (int i = middles.length - 1; i >= 0; i--) {
            if (i < from && top < middles[i]) at = i;
            if (i > from && at == from && bottom > middles[i]) at = i;
        }
        return at;
    }

    private void drag() {
        float y = lastRawY - dragRawY + scrolled() - dragScroll;
        y = Math.max(gap - row.getTop(), Math.min(getHeight() - row.getBottom(), y));
        row.setTranslationY(y);
        float[] middles = new float[getChildCount()];
        for (int i = 0; i < middles.length; i++) middles[i] = (getChildAt(i).getTop() + getChildAt(i).getBottom()) / 2f;
        int at = place(middles, from, row.getTop() + y, row.getBottom() + y);
        if (at == to) return;
        to = at;
        int step = row.getHeight() + gap;
        for (int i = 0; i < getChildCount(); i++) {
            if (i == from) continue;
            int shift = i > from && i <= to ? -step : i < from && i >= to ? step : 0;
            getChildAt(i).animate().translationY(shift).setDuration(ui.ms(120));
        }
    }

    /** Scrolls on while a row is held near the upper or lower edge. */
    private void autoScroll() {
        ScrollView s = scroller();
        if (!dragging || s == null) return;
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
