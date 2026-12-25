package com.checkmemo.widget;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A full screen of the app: a bar, a list that scrolls, and a button at the bottom. It redraws when the data changes. */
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

    private void redraw() {
        loadColors();
        show();
    }

    /** Builds the screen and hands it to setScreen(). */
    abstract void show();

    void setScreen(View bar, View list, View bottom) {
        int y = scroll == null ? 0 : scroll.getScrollY();
        LinearLayout in = column();
        in.setPadding(dp(20), dp(8), dp(20), dp(16));
        in.addView(bar, match());
        scroll = new ScrollView(this);
        scroll.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        in.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        in.addView(bottom, margins(0, 12, 0, 0));

        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(ground);
        root.addView(in, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        ScrollView now = scroll;
        now.post(() -> now.scrollTo(0, y));

        int dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) c.setSystemBarsAppearance(Palette.contrast(ground, 0xFF000000) > Palette.contrast(ground, 0xFFFFFFFF) ? dark : 0, dark);
    }

    LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    LinearLayout bar(View start, String title, View end) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        if (start != null) b.addView(start);
        TextView t = text(title, 22, ink, true);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.addView(t, weight());
        b.addView(end);
        return b;
    }

    ImageView icon(int drawable, String description) {
        ImageView v = new ImageView(this);
        v.setImageResource(drawable);
        v.setColorFilter(ink);
        v.setPadding(dp(12), dp(12), dp(12), dp(12));
        v.setContentDescription(description);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return v;
    }

    TextView bigButton(String s, View.OnClickListener tap) {
        TextView b = button(s, onAccent);
        b.setMinHeight(dp(52));
        b.setBackground(round(accent, dp(26), 0, 0));
        b.setOnClickListener(tap);
        return b;
    }
}
