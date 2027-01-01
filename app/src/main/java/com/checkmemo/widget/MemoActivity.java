package com.checkmemo.widget;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.util.function.IntConsumer;

/** The colors of the theme, of the app or of the widget that opened the window, and the small views that every screen is built from. */
abstract class MemoActivity extends Activity {

    int ground, ink, soft, box, accent, onAccent, track, error;
    Typeface regular, bold;
    /** The widget that opened this window, or 0 for the app. */
    int widgetId;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        regular = getResources().getFont(R.font.pretendard_regular);
        bold = getResources().getFont(R.font.pretendard_bold);
        widgetId = getIntent().getIntExtra(MemoWidget.EXTRA_WIDGET, 0);
        loadColors();
        if (Build.VERSION.SDK_INT >= 34 || state == null) transition(true);
    }

    @Override
    public void finish() {
        // Again, as the setting may have changed since the screen was opened
        if (Build.VERSION.SDK_INT >= 34) transition(false);
        super.finish();
        if (Build.VERSION.SDK_INT < 34) transition(false);
    }

    // ---- motion, which the user can turn off ----

    boolean noMotion() {
        return Looks.noMotion(Store.looks(this));
    }

    /** How long a motion takes: as given, or no time at all. */
    int ms(int usual) {
        return noMotion() ? 0 : usual;
    }

    /** What comes and what goes when this screen opens, and then when it closes. Null: as the system does it. */
    int[] slides() {
        return null;
    }

    @SuppressWarnings("deprecation")
    private void transition(boolean opens) {
        int[] a = noMotion() ? new int[4] : slides();
        if (Build.VERSION.SDK_INT < 34) {
            if (a != null) overridePendingTransition(a[opens ? 0 : 2], a[opens ? 1 : 3]);
        } else if (a == null) {
            clearOverrideActivityTransition(OVERRIDE_TRANSITION_OPEN);
            clearOverrideActivityTransition(OVERRIDE_TRANSITION_CLOSE);
        } else {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, a[0], a[1]);
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, a[2], a[3]);
        }
    }

    /** Call it when the window has its content: before that, the theme sets the motion again. */
    void quiet(Window w) {
        if (noMotion()) w.setWindowAnimations(0);
    }

    /** Gives a window of the system the font of the app, and its motion. */
    void dress(AlertDialog d) {
        for (int b : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) still(d.getButton(b));
        font(d.getWindow().getDecorView());
        quiet(d.getWindow());
    }

    @Override
    public void setContentView(View v) {
        // A dialog as high as its content is not measured again by itself when the keyboard takes room from it
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            view.post(view::requestLayout);
            return view.onApplyWindowInsets(insets);
        });
        super.setContentView(font(v));
        quiet(getWindow());
        replayTouch();
    }

    // ---- a touch on a view that is made again at once ----

    /** The place of the view that was touched last, or null; where that was, and when the finger left. */
    private Rect touched;
    private float touchX, touchY;
    private long touchEnd;

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            touchX = e.getRawX();
            touchY = e.getRawY();
            touchEnd = 0;
            View v = touchable(getWindow().getDecorView());
            touched = v == null ? null : place(v);
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            touchEnd = e.getEventTime();
            // A swipe is not a tap
            if (Math.hypot(e.getRawX() - touchX, e.getRawY() - touchY) > ViewConfiguration.get(this).getScaledTouchSlop()) touched = null;
        }
        return super.dispatchTouchEvent(e);
    }

    private static Rect place(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight());
    }

    /** The innermost view at the last touch that answers to a tap. */
    private View touchable(View v) {
        if (v.getVisibility() != View.VISIBLE || !place(v).contains((int) touchX, (int) touchY)) return null;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View in = touchable(g.getChildAt(i));
                if (in != null) return in;
            }
        }
        return v.isClickable() ? v : null;
    }

    /** When a tap makes the views again, its ripple goes with the old one. This shows it on the view that took its place. */
    void replayTouch() {
        if (touched == null || SystemClock.uptimeMillis() - touchEnd > 300) return;
        // Once the new views are laid out, and scrolled to where they were
        getWindow().getDecorView().postDelayed(() -> {
            View v = touched == null ? null : touchable(getWindow().getDecorView());
            if (v == null || v instanceof Switch) return;
            Rect now = place(v);
            if (Math.abs(now.left - touched.left) > dp(8) || Math.abs(now.top - touched.top) > dp(8)) return;
            boolean bare = v.getForeground() == null;
            if (bare) press(v, 8);
            Drawable ripple = v.getForeground();
            // Not through setPressed(): a button may have become disabled by the tap
            ripple.setHotspot(touchX - now.left, touchY - now.top);
            ripple.setState(new int[]{android.R.attr.state_enabled, android.R.attr.state_pressed});
            v.postDelayed(() -> ripple.setState(v.getDrawableState()), 100);
            if (bare) v.postDelayed(() -> v.setForeground(null), 600);
        }, 50);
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
        Th t = Th.of(this, widgetId);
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
        LinearLayout p = new LinearLayout(this) {
            private final Rect seen = new Rect();

            @Override
            protected void onMeasure(int w, int h) {
                // The system often still offers the height behind the keyboard, and the buttons at the bottom would be there
                getWindowVisibleDisplayFrame(seen);
                if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(h) > seen.height()) {
                    h = MeasureSpec.makeMeasureSpec(seen.height(), MeasureSpec.AT_MOST);
                }
                super.onMeasure(w, h);
            }
        };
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

    /** What shows a touch, within a shape. Without motion it is there, but cannot be seen. */
    RippleDrawable ripple(ColorStateList color, Drawable shape) {
        return new RippleDrawable(noMotion() ? ColorStateList.valueOf(0) : color, null, shape);
    }

    /** Takes away what a view of the system shows at a touch, when there is no motion. */
    void still(View v) {
        if (v == null || !noMotion()) return;
        int l = v.getPaddingLeft(), t = v.getPaddingTop(), r = v.getPaddingRight(), b = v.getPaddingBottom();
        v.setBackground(null);
        v.setPadding(l, t, r, b);
    }

    /** Shows a touch on a view, within its rounded corners. */
    <V extends View> V press(V v, float radius) {
        return press(v, radius, ink);
    }

    <V extends View> V press(V v, float radius, int color) {
        v.setForeground(ripple(ColorStateList.valueOf(withAlpha(color, 0.14f)), round(0xFFFFFFFF, dp(radius), 0, 0)));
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

    /** One of many choices, as wide as its words. trash: a tap deletes it. */
    TextView chip(String s, boolean trash) {
        TextView v = choice(s, 13);
        v.setMaxLines(2);
        v.setPadding(dp(12), dp(6), dp(12), dp(6));
        if (trash) {
            Drawable icon = getDrawable(R.drawable.ic_trash).mutate();
            icon.setTint(soft);
            icon.setBounds(0, 0, dp(16), dp(16));
            v.setCompoundDrawablesRelative(null, null, icon, null);
            v.setCompoundDrawablePadding(dp(6));
            v.setContentDescription(s + " 삭제");
        }
        paintChoice(v, false, false);
        return v;
    }

    /** A quiet button inside a window. */
    TextView small(String s, Runnable tap) {
        TextView b = button(s, soft);
        b.setTextSize(14);
        b.setOnClickListener(v -> tap.run());
        return b;
    }

    /** A quiet button on a line of its own, with its words in line with what is above. */
    TextView line(String s, Runnable tap) {
        TextView b = small(s, tap);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(0, 0, dp(12), 0);
        return b;
    }

    /** A title and a row of choices below it, with the one that is chosen now. */
    void choices(LinearLayout to, String title, String[] names, int[] values, int now, IntConsumer pick) {
        to.addView(label(title), margins(0, 14, 0, 6));
        LinearLayout row = new LinearLayout(this);
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            int value = values[i];
            all[i] = choice(names[i], 14);
            all[i].setOnClickListener(v -> {
                for (int k = 0; k < all.length; k++) paintChoice(all[k], values[k] == value, false);
                pick.accept(value);
            });
            paintChoice(all[i], value == now, false);
            // Large text breaks into two lines, and all of them stay as high as the highest
            all[i].setMaxLines(2);
            LinearLayout.LayoutParams p = i == 0 ? weight() : weightGap();
            p.height = ViewGroup.LayoutParams.MATCH_PARENT;
            row.addView(all[i], p);
        }
        to.addView(row, match());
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
        // The ink cannot be seen on the accent
        if (v.getForeground() instanceof RippleDrawable) ((RippleDrawable) v.getForeground()).setColor(noMotion() ? ColorStateList.valueOf(0) : touch(on));
    }

    /** The color of a touch, on the accent or on the ground. */
    ColorStateList touch(boolean onTheAccent) {
        return ColorStateList.valueOf(onTheAccent ? withAlpha(onAccent, 0.24f) : withAlpha(ink, 0.14f));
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

    /** A row with a switch. A touch shows on the whole row, or only on the switch when that is what was touched. */
    @SuppressLint("ClickableViewAccessibility")
    Switch toggle(String name, boolean on, float radius) {
        Switch s = new Switch(this) {
            @Override
            public void setChecked(boolean to) {
                super.setChecked(to);
                if (isLaidOut() && noMotion()) jumpDrawablesToCurrentState();
            }
        };
        s.setBackground(null);
        press(s, radius);
        s.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return false;
            Rect t = s.getTrackDrawable().getBounds();
            if (e.getX() < t.left - dp(8) || e.getX() > t.right + dp(8)) {
                press(s, radius);
            } else {
                Drawable shape = new InsetDrawable(round(0xFFFFFFFF, t.height() / 2, 0, 0), t.left, t.top, s.getWidth() - t.right, s.getHeight() - t.bottom);
                s.setForeground(ripple(ColorStateList.valueOf(withAlpha(s.isChecked() ? onAccent : ground, 0.4f)), shape));
            }
            return false;
        });
        s.setText(name);
        s.setTextSize(16);
        s.setTextColor(ink);
        s.setMinHeight(dp(48));
        LayerDrawable thumb = new LayerDrawable(new Drawable[]{pill(onAccent, ground, 16, 16)});
        thumb.setLayerInset(0, dp(3), dp(3), dp(3), dp(3));
        s.setThumbDrawable(thumb);
        s.setTrackDrawable(pill(accent, soft, 44, 22));
        s.setChecked(on);
        return s;
    }

    /** A rounded shape with one color for on and one for off. */
    Drawable pill(int on, int off, int width, int height) {
        GradientDrawable d = round(on, dp(height / 2f), 0, 0);
        d.setColor(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{on, off}));
        d.setSize(dp(width), dp(height));
        return d;
    }

    /** Marks the button of a window that removes something. */
    void danger(AlertDialog d, int button) {
        d.getButton(button).setTextColor(error);
        dress(d);
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /** Gives the app, or the widget that opened this window, a theme. */
    void useTheme(String ref) {
        if (widgetId != 0) {
            useLook("theme", ref);
            return;
        }
        Store.editLooks(this, l -> Looks.setApp(l, ref));
        MemoWidget.updateAll(this);
    }

    /** Changes one setting of the widget that opened this window, or of the app. */
    void useLook(String key, Object value) {
        try {
            if (widgetId == 0) {
                Store.editLooks(this, l -> {
                    Looks.setDefault(l, key, value);
                    return true;
                });
            } else {
                Store.setWidgetLook(this, widgetId, Looks.change(Store.looks(this), Store.widgetLook(this, widgetId), key, value));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        if (key.equals("checked")) Store.fold(this, widgetId);
        MemoWidget.updateAll(this);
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
