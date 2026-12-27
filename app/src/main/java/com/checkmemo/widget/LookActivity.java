package com.checkmemo.widget;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * How a widget looks. Opened from a widget it is about that one, and from the app about all that follow the app.
 * While a widget follows the app it has none of its own; the first change gives it some.
 */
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
        panel.addView(text(widgetId == 0 ? "기본 설정" : "이 위젯 설정", 18, ink, true), margins(0, 0, 0, 8));

        if (widgetId != 0) {
            Switch follow = toggle("앱 설정 따르기", Store.widgetLook(this, widgetId) == null);
            follow.setOnCheckedChangeListener((v, on) -> {
                // Turned off, it keeps what it shows
                Store.setWidgetLook(this, widgetId, on ? null : Store.look(this, 0));
                MemoWidget.updateAll(this);
                show();
            });
            panel.addView(follow, match());
        }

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
        choices(panel, widgetId == 0 ? "위젯 글자 크기" : "글자 크기", new String[]{"작게", "보통", "크게"}, values, look.optInt("size"), v -> set("size", v));
        choices(panel, "체크한 항목", new String[]{"그대로", "아래로", "숨기기"}, values, look.optInt("checked"), v -> set("checked", v));
        Switch strike = toggle("취소선", look.optBoolean("strike"));
        strike.setOnCheckedChangeListener((v, on) -> set("strike", on));
        panel.addView(strike, margins(0, 10, 0, 0));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        if (widgetId == 0) {
            TextView all = button("모든 위젯에 적용", soft);
            all.setPadding(0, 0, dp(12), 0);
            all.setOnClickListener(v -> askAll());
            buttons.addView(all, weight());
            all.setGravity(Gravity.CENTER_VERTICAL);
        }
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

    private void set(String key, Object value) {
        useLook(key, value);
        show();
    }

    private void askAll() {
        int[] ids = AppWidgetManager.getInstance(this).getAppWidgetIds(new ComponentName(this, MemoWidget.class));
        int own = Store.ownLooks(this, ids);
        if (own == 0) {
            toast("모든 위젯이 앱 설정을 따르고 있어요");
            return;
        }
        font(new AlertDialog.Builder(this).setTitle("위젯 " + own + "개의 설정을 바꿀까요?")
                .setMessage("따로 정한 설정은 지워지고, 되돌릴 수 없어요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("적용", (x, w) -> {
                    Store.followAll(this, ids);
                    MemoWidget.updateAll(this);
                }).show().getWindow().getDecorView());
    }
}
