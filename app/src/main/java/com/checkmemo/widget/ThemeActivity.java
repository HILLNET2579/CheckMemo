package com.checkmemo.widget;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** The list of themes: the presets, then the saved ones. Each row shows its own colors, and a tap uses it at once. */
public class ThemeActivity extends MemoActivity {

    private ScrollView scroll;

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        loadColors();
        JSONObject l = Store.looks(this);
        String chosen = Store.look(this, widgetId).optString("theme");
        LinearLayout panel = panel();
        panel.addView(text(widgetId == 0 ? "앱 테마" : "이 위젯의 테마", 18, ink, true), margins(0, 0, 0, 8));
        for (int i = 0; i < Th.NAMES.length; i++) panel.addView(row(l, String.valueOf(i), chosen, false), margins(0, 6, 0, 0));
        for (int i = 0; i < Looks.themes(l).length(); i++) {
            JSONObject t = Looks.themes(l).optJSONObject(i);
            if (t != null) panel.addView(row(l, t.optString("uid"), chosen, true), margins(0, 6, 0, 0));
        }

        TextView add = press(text("＋  새 테마 만들기", 16, ink, false), 12);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setMinHeight(dp(52));
        add.setPadding(dp(14), 0, dp(14), 0);
        add.setContentDescription("새 테마 만들기");
        add.setOnClickListener(v -> {
            if (Looks.themes(l).length() >= Looks.MAX_THEMES) toast("테마를 더 만들 수 없어요");
            else edit(null);
        });
        panel.addView(add, margins(0, 6, 0, 0));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView close = button("닫기", ink);
        close.setOnClickListener(v -> finish());
        buttons.addView(close, wrap());
        panel.addView(buttons, margins(0, 8, 0, 0));

        int y = scroll == null ? 0 : scroll.getScrollY();
        ScrollView now = scroll = new ScrollView(this);
        now.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(now);
        now.post(() -> now.scrollTo(0, y));
    }

    private View row(JSONObject l, String ref, String chosen, boolean saved) {
        Th t = new Th(l, ref);
        int back = t.color(this, Th.GROUND), words = t.color(this, Th.INK);
        boolean on = ref.equals(chosen);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(14), 0, saved ? 0 : dp(14), 0);
        row.setBackground(round(back, dp(12), dp(1), track));
        row.setSelected(on);
        row.setContentDescription(on ? t.name() + ", 선택됨" : t.name());
        row.setOnClickListener(v -> {
            useTheme(ref);
            show();
        });

        ImageView dot = new ImageView(this);
        GradientDrawable circle = round(t.color(this, Th.ACCENT), 0, 0, 0);
        circle.setShape(GradientDrawable.OVAL);
        dot.setBackground(circle);
        dot.setPadding(dp(4), dp(4), dp(4), dp(4));
        if (on) dot.setImageResource(R.drawable.ic_check);
        dot.setColorFilter(t.color(this, Th.ON_ACCENT));
        row.addView(dot, new LinearLayout.LayoutParams(dp(24), dp(24)));

        TextView name = text(t.name(), 17, words, false);
        name.setPadding(0, dp(8), 0, dp(8));
        LinearLayout.LayoutParams p = weight();
        p.setMarginStart(dp(12));
        row.addView(name, p);

        if (saved) {
            // Not in the colors of the theme: it has to be seen even when they are all alike
            int seen = Palette.contrast(back, 0xFFFFFFFF) > Palette.contrast(back, 0xFF000000) ? 0xFFFFFFFF : 0xFF000000;
            ImageView pencil = new ImageView(this);
            pencil.setImageResource(R.drawable.ic_edit);
            pencil.setColorFilter(seen);
            pencil.setPadding(dp(14), dp(14), dp(14), dp(14));
            pencil.setContentDescription(t.name() + " 수정");
            pencil.setOnClickListener(v -> edit(ref));
            row.addView(press(pencil, 24, seen), new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        return press(row, 12, words);
    }

    private void edit(String uid) {
        startActivity(new Intent(this, ThemeEditActivity.class).putExtra(MemoWidget.EXTRA_WIDGET, widgetId).putExtra(ThemeEditActivity.EXTRA_THEME, uid));
    }
}
