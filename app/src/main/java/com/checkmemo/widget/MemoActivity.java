package com.checkmemo.widget;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The colors of the theme and the small views that every screen is built from. */
abstract class MemoActivity extends Activity {

    int ground, ink, soft, box, accent, onAccent, track, error;
    Typeface regular, bold;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        regular = getResources().getFont(R.font.pretendard_regular);
        bold = getResources().getFont(R.font.pretendard_bold);
        loadColors();
    }

    @Override
    public void setContentView(View v) {
        super.setContentView(font(v));
    }

    /** Gives all words in a view the font of the app, also those in the windows of the system. */
    <V extends View> V font(V v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            t.setTypeface(t.getTypeface() != null && t.getTypeface().getWeight() >= 500 ? bold : regular);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) font(g.getChildAt(i));
        }
        return v;
    }

    void loadColors() {
        Th t = new Th(Store.load(this));
        ground = t.color(this, Th.GROUND);
        ink = t.color(this, Th.INK);
        soft = t.color(this, Th.SOFT);
        box = t.color(this, Th.BOX);
        accent = t.color(this, Th.ACCENT);
        onAccent = t.color(this, Th.ON_ACCENT);
        track = t.color(this, Th.TRACK);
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

    /** Shows a touch on a view, within its rounded corners. */
    <V extends View> V press(V v, float radius) {
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(withAlpha(ink, 0.14f)), null, round(0xFFFFFFFF, dp(radius), 0, 0)));
        return v;
    }

    TextView text(String s, float sp, int color, boolean strong) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setTypeface(strong ? bold : regular);
        return v;
    }

    TextView label(String s) {
        return text(s, 13, soft, false);
    }

    TextView choice(String s, float sp) {
        TextView v = text(s, sp, ink, false);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(44));
        v.setPadding(dp(6), dp(6), dp(6), dp(6));
        v.setMaxLines(1);
        return press(v, 10);
    }

    void paintChoice(TextView v, boolean on, boolean inSegment) {
        if (on) {
            v.setBackground(round(accent, dp(inSegment ? 9 : 10), 0, 0));
            v.setTextColor(onAccent);
            v.setTypeface(bold);
        } else {
            v.setBackground(inSegment ? null : round(ground, dp(10), dp(1), track));
            v.setTextColor(ink);
            v.setTypeface(regular);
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
        TextView v = text(s, 16, color, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(44));
        v.setMinWidth(dp(64));
        v.setPadding(dp(12), 0, dp(12), 0);
        return press(v, 12);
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
