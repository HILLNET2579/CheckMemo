package com.checkmemo.widget;

import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** The settings of one widget. While it follows the app it has none of its own; the first change gives it some. */
public class LookActivity extends MemoActivity {

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        loadColors();
        LinearLayout panel = panel();
        panel.addView(text("이 위젯 설정", 18, ink, true), margins(0, 0, 0, 8));

        Switch follow = toggle("앱 설정 따르기", Store.widgetLook(this, widgetId) == null);
        follow.setOnCheckedChangeListener((v, on) -> {
            // Turned off, it keeps what it shows
            Store.setWidgetLook(this, widgetId, on ? null : Store.look(this, 0));
            MemoWidget.updateAll(this);
            show();
        });
        panel.addView(follow, match());

        LinearLayout theme = new LinearLayout(this);
        theme.setGravity(Gravity.CENTER_VERTICAL);
        theme.setMinimumHeight(dp(48));
        theme.addView(text("테마", 16, ink, false), wrap());
        TextView name = text(Th.of(this, widgetId).name() + "  ›", 16, soft, false);
        name.setGravity(Gravity.END);
        theme.addView(name, weightGap());
        theme.setOnClickListener(v -> startActivity(new Intent(this, ThemeActivity.class).putExtra(MemoWidget.EXTRA_WIDGET, widgetId)));
        panel.addView(press(theme, 8), match());

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView close = button("닫기", ink);
        close.setOnClickListener(v -> finish());
        buttons.addView(close, wrap());
        panel.addView(buttons, margins(0, 14, 0, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }
}
