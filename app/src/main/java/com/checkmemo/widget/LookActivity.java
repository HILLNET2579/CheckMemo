package com.checkmemo.widget;

import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONObject;

/** The settings of one widget. While it follows the app it has none of its own, and the first change gives it some. */
public class LookActivity extends MemoActivity {

    private ScrollView scroll;

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        loadColors();
        LinearLayout panel = panel();
        panel.addView(text("이 위젯 설정", 18, ink, true), margins(0, 0, 0, 8));

        Switch follow = toggle("앱 설정 따르기", Store.widgetLook(this, widgetId) == null, 8);
        follow.setOnCheckedChangeListener((v, on) -> {
            if (on == (Store.widgetLook(this, widgetId) == null)) return;
            // Turned off, it keeps what it shows
            Store.setWidgetLook(this, widgetId, on ? null : Store.look(this, 0));
            MemoWidget.updateAll(this);
            // The switch moves first; then the rest shows what the widget has now
            v.postDelayed(this::show, 250);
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

        JSONObject look = Store.look(this, widgetId);
        int[] values = {0, 1, 2};
        choices(panel, "글자 크기", new String[]{"작게", "보통", "크게"}, values, look.optInt("size"), v -> set(follow, "size", v));
        choices(panel, "체크한 항목", new String[]{"그대로", "아래로", "숨기기"}, values, look.optInt("checked"), v -> set(follow, "checked", v));
        Switch strike = toggle("취소선", look.optBoolean("strike"), 8);
        strike.setOnCheckedChangeListener((v, on) -> set(follow, "strike", on));
        panel.addView(strike, margins(0, 10, 0, 0));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView close = button("닫기", ink);
        close.setOnClickListener(v -> finish());
        buttons.addView(close, wrap());
        panel.addView(buttons, margins(0, 14, 0, 0));

        int y = scroll == null ? 0 : scroll.getScrollY();
        ScrollView now = scroll = new ScrollView(this);
        now.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(now);
        now.post(() -> now.scrollTo(0, y));
    }

    /** The window shows the change already, except that the widget no longer follows the app. */
    private void set(Switch follow, String key, Object value) {
        useLook(key, value);
        follow.setChecked(false);
    }
}
