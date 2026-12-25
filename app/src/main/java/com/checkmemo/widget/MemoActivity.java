package com.checkmemo.widget;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The colors of the theme and the small views that every screen is built from. */
abstract class MemoActivity extends Activity {

    int ground, ink, soft, box, accent, onAccent, track, error;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        loadColors();
    }

    void loadColors() {
        int t = Th.clamp(Store.load(this).optInt("theme"));
        ground = getColor(Th.GROUND[t]);
        ink = getColor(Th.INK[t]);
        soft = getColor(Th.SOFT[t]);
        box = getColor(Th.BOX[t]);
        accent = getColor(Th.ACCENT[t]);
        onAccent = getColor(Th.ON_ACCENT[t]);
        track = getColor(Th.TRACK[t]);
        error = getColor(R.color.error);
    }

    /** The rounded panel of a dialog window. */
    LinearLayout panel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(20), dp(18), dp(20), dp(12));
        p.setBackground(round(ground, dp(20), 0, 0));
        return p;
    }

    // ---- small view helpers ----

    int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    GradientDrawable round(int fill, int radius, int strokeWidth, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (strokeWidth > 0) g.setStroke(strokeWidth, strokeColor);
        return g;
    }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    TextView label(String s) {
        return text(s, 12, soft, false);
    }

    TextView choice(String s, float sp) {
        TextView v = text(s, sp, ink, false);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(38));
        v.setPadding(dp(6), dp(6), dp(6), dp(6));
        v.setMaxLines(1);
        return v;
    }

    void paintChoice(TextView v, boolean on, boolean inSegment) {
        if (on) {
            v.setBackground(round(accent, dp(inSegment ? 9 : 10), 0, 0));
            v.setTextColor(onAccent);
            v.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            v.setBackground(inSegment ? null : round(ground, dp(10), dp(1), track));
            v.setTextColor(ink);
            v.setTypeface(Typeface.DEFAULT);
        }
        v.setSelected(on);
    }

    EditText field(String hint, int max) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(ink);
        e.setHintTextColor(withAlpha(soft, 0.75f));
        e.setBackground(round(box, dp(10), dp(1), track));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackgroundTintList((ColorStateList) null);
        if (max > 0) {
            e.setSingleLine(true);
            e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
            e.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMaxLines(4);
        }
        return e;
    }

    LinearLayout column(String title, EditText field, String example) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.addView(label(title), margins(0, 10, 0, 4));
        c.addView(field, match());
        c.addView(text(example, 11, withAlpha(soft, 0.85f), false), margins(2, 4, 0, 0));
        return c;
    }

    TextView button(String s, int color) {
        TextView v = text(s, 15, color, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(44));
        v.setMinWidth(dp(64));
        v.setPadding(dp(12), 0, dp(12), 0);
        return v;
    }

    static int withAlpha(int color, float a) {
        return (Math.round(a * 255) << 24) | (color & 0x00FFFFFF);
    }

    LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    LinearLayout.LayoutParams weightGap() {
        LinearLayout.LayoutParams p = weight();
        p.setMarginStart(dp(8));
        return p;
    }

    LinearLayout.LayoutParams margins(int start, int top, int end, int bottom) {
        LinearLayout.LayoutParams p = match();
        p.setMargins(dp(start), dp(top), dp(end), dp(bottom));
        return p;
    }
}
