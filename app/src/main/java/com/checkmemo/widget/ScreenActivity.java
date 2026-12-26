package com.checkmemo.widget;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.Consumer;

/** A full screen of the app: a bar, a list that scrolls, and maybe a button at the bottom. It redraws when the data changes. */
abstract class ScreenActivity extends MemoActivity {

    private ScrollView scroll;
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> {
        if ("state".equals(key)) runOnUiThread(this::redraw);
    };

    @Override
    protected void onCreate(Bundle state) {
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        super.onCreate(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Store.watch(this, watcher, true);
        MemoWidget.updateAll(this);
        redraw();
    }

    @Override
    protected void onPause() {
        Store.watch(this, watcher, false);
        super.onPause();
    }

    void redraw() {
        loadColors();
        show();
    }

    /** The color behind everything. */
    int backdrop() {
        return ground;
    }

    /** Builds the screen and hands it to setScreen(). */
    abstract void show();

    void setScreen(View bar, View list, View bottom) {
        int y = scroll == null ? 0 : scroll.getScrollY();
        LinearLayout in = column();
        in.setPadding(dp(16), dp(8), dp(16), dp(16));
        in.addView(bar, match());
        scroll = new ScrollView(this);
        scroll.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        in.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (bottom != null) in.addView(bottom, margins(0, 12, 0, 0));

        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(backdrop());
        root.addView(in, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        ScrollView now = scroll;
        now.post(() -> now.scrollTo(0, y));

        int dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) c.setSystemBarsAppearance(Palette.contrast(backdrop(), 0xFF000000) > Palette.contrast(backdrop(), 0xFFFFFFFF) ? dark : 0, dark);
    }

    void askName(String title, String name, String ok, Consumer<String> then) {
        EditText field = field("문서 이름", DocPickActivity.NAME_MAX);
        field.setText(name);
        field.setSelection(field.getText().length());
        FrameLayout pad = new FrameLayout(this);
        pad.setPadding(dp(20), dp(12), dp(20), 0);
        pad.addView(field);
        font(new AlertDialog.Builder(this).setTitle(title).setView(pad).setNegativeButton("취소", null)
                .setPositiveButton(ok, (x, w) -> {
                    String to = field.getText().toString();
                    if (to.trim().isEmpty()) toast("이름을 입력하세요");
                    else then.accept(to);
                }).show().getWindow().getDecorView());
        field.requestFocus();
    }

    /** Marks the button of a window that removes something. */
    void danger(AlertDialog d, int button) {
        d.getButton(button).setTextColor(error);
        font(d.getWindow().getDecorView());
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /** A small rounded menu that opens from the upper right corner of its button. The trash icon makes an entry red. */
    void popup(View anchor, String[] names, int[] icons, Runnable[] actions) {
        LinearLayout p = column();
        p.setPadding(0, dp(8), 0, dp(8));
        p.setBackground(round(ground, dp(24), dp(1), box));
        p.setClipToOutline(true);
        PopupWindow w = new PopupWindow(p, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        for (int i = 0; i < names.length; i++) {
            Runnable action = actions[i];
            int color = icons[i] == R.drawable.ic_trash ? error : ink;
            TextView t = text(names[i], 17, color, false);
            Drawable icon = getDrawable(icons[i]).mutate();
            icon.setTint(color);
            icon.setBounds(0, 0, dp(22), dp(22));
            t.setCompoundDrawablesRelative(null, null, icon, null);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinWidth(dp(200));
            t.setMinHeight(dp(50));
            t.setPadding(dp(24), 0, dp(24), 0);
            t.setBackground(new RippleDrawable(ColorStateList.valueOf(track), null, new ColorDrawable(0xFFFFFFFF)));
            t.setOnClickListener(v -> {
                w.dismiss();
                action.run();
            });
            p.addView(t, match());
        }
        w.setElevation(dp(10));
        w.setOverlapAnchor(true);
        w.setAnimationStyle(R.style.MemoPopup);
        p.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        w.showAsDropDown(anchor, anchor.getWidth() - p.getMeasuredWidth(), 0, Gravity.TOP | Gravity.START);
    }

    LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    LinearLayout bar(View start, View title, View end) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        if (start != null) b.addView(start);
        b.addView(title, weight());
        if (end != null) b.addView(end);
        return b;
    }

    TextView title(String s) {
        TextView t = text(s, 22, ink, true);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    ImageView icon(int drawable, String description) {
        ImageView v = new ImageView(this);
        v.setImageResource(drawable);
        v.setColorFilter(ink);
        v.setPadding(dp(12), dp(12), dp(12), dp(12));
        v.setContentDescription(description);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return press(v, 24);
    }

    /** The list with an add button as its last row, after the same line as between the rows. */
    LinearLayout withAddRow(View rows, boolean line, String s, View.OnClickListener tap) {
        LinearLayout list = column();
        list.addView(rows, match());
        View v = new View(this);
        v.setBackgroundColor(track);
        if (line) list.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        TextView add = press(text(s, 17, ink, false), 0);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setMinHeight(dp(60));
        add.setPadding(dp(4), 0, dp(4), 0);
        Drawable plus = getDrawable(R.drawable.ic_add).mutate();
        plus.setTint(ink);
        plus.setBounds(0, 0, dp(22), dp(22));
        add.setCompoundDrawablesRelative(plus, null, null, null);
        add.setCompoundDrawablePadding(dp(8));
        add.setOnClickListener(tap);
        list.addView(add, match());
        return list;
    }

    TextView bigButton(String s, View.OnClickListener tap) {
        TextView b = button(s, onAccent);
        b.setTextSize(17);
        b.setMinHeight(dp(52));
        b.setBackground(round(accent, dp(26), 0, 0));
        b.setOnClickListener(tap);
        // The words of the button are the opposite of the ink, and so is the touch
        b.setForeground(new RippleDrawable(ColorStateList.valueOf(withAlpha(onAccent, 0.24f)), null, round(0xFFFFFFFF, dp(26), 0, 0)));
        return b;
    }
}
