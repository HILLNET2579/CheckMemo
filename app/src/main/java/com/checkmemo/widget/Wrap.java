package com.checkmemo.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Puts views next to each other, and goes on in the next line when there is no room. */
@SuppressLint("ViewConstructor") // only made in code
final class Wrap extends ViewGroup {
    private final int gap;

    Wrap(Context ctx, int gap) {
        super(ctx);
        this.gap = gap;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : MeasureSpec.getSize(widthSpec);
        int most = MeasureSpec.makeMeasureSpec(width == Integer.MAX_VALUE ? 0 : width, width == Integer.MAX_VALUE ? MeasureSpec.UNSPECIFIED : MeasureSpec.AT_MOST);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(most, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int[] size = place(width, false);
        setMeasuredDimension(resolveSize(size[0], widthSpec), resolveSize(size[1], heightSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        place(r - l, true);
    }

    /** Returns the width and height that the views take. */
    private int[] place(int width, boolean layout) {
        int x = 0, y = 0, line = 0, widest = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
            if (x > 0 && x + w > width) {
                x = 0;
                y += line + gap;
                line = 0;
            }
            if (layout) {
                int left = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? width - x - w : x;
                v.layout(left, y, left + w, y + h);
            }
            widest = Math.max(widest, x + w);
            x += w + gap;
            line = Math.max(line, h);
        }
        return new int[]{widest, y + line};
    }
}
