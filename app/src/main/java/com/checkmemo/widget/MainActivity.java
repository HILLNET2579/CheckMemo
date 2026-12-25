package com.checkmemo.widget;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** The app's own screen: place the widget, rename or delete documents, and open the theme settings. */
public class MainActivity extends MemoActivity {

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        loadColors();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(32), dp(24), dp(32));

        TextView title = text(getString(R.string.app_name), 24, ink, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, match());
        TextView body = text("홈 화면에 위젯을 두고 쓰는 앱이에요.\n아래 버튼을 누르거나, 홈 화면을 길게 눌러 위젯 목록에서 '체크 메모'를 추가하세요.", 15, soft, false);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(0, 1.3f);
        root.addView(body, margins(0, 12, 0, 0));

        TextView add = button("홈 화면에 위젯 추가", onAccent);
        add.setMinHeight(dp(52));
        add.setBackground(round(accent, dp(26), 0, 0));
        add.setOnClickListener(v -> pin());
        root.addView(add, margins(0, 24, 0, 0));

        root.addView(text("문서", 17, ink, true), margins(0, 32, 0, 4));
        JSONArray docs = State.docs(Store.load(this));
        for (int i = 0; i < docs.length(); i++) root.addView(docRow(docs.optJSONObject(i), docs.length() > 1), margins(0, 8, 0, 0));

        TextView theme = button("테마 설정", ink);
        theme.setMinHeight(dp(52));
        theme.setBackground(round(box, dp(12), 0, 0));
        theme.setOnClickListener(v -> startActivity(new Intent(this, ThemeActivity.class)));
        root.addView(theme, margins(0, 32, 0, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ground);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private LinearLayout docRow(JSONObject d, boolean canDelete) {
        long id = d.optLong("id");
        String name = d.optString("name");
        int count = State.items(d).length();
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(4), dp(4), dp(4));
        row.setBackground(round(box, dp(12), 0, 0));
        row.addView(text(name + "  " + count, 15, ink, false), weight());
        TextView rename = button("이름 변경", ink);
        rename.setTextSize(13);
        rename.setOnClickListener(v -> rename(id, name));
        row.addView(rename, wrap());
        if (canDelete) {
            TextView delete = button("삭제", error);
            delete.setTextSize(13);
            delete.setOnClickListener(v -> delete(id, name, count));
            row.addView(delete, wrap());
        }
        return row;
    }

    private void rename(long id, String name) {
        EditText field = field("문서 이름", DocPickActivity.NAME_MAX);
        field.setText(name);
        field.setSelection(field.getText().length());
        FrameLayout pad = new FrameLayout(this);
        pad.setPadding(dp(20), dp(12), dp(20), 0);
        pad.addView(field);
        new AlertDialog.Builder(this).setTitle("이름 변경").setView(pad)
                .setNegativeButton("취소", null)
                .setPositiveButton("저장", (x, w) -> {
                    String to = field.getText().toString();
                    if (Store.edit(this, s -> State.renameDoc(s, id, to, System.currentTimeMillis()))) changed();
                    else Toast.makeText(this, "이름을 입력하세요", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void delete(long id, String name, int count) {
        new AlertDialog.Builder(this).setTitle("'" + name + "' 문서를 삭제할까요?")
                .setMessage("안에 있는 항목 " + count + "개도 함께 삭제되며, 되돌릴 수 없어요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (x, w) -> {
                    if (Store.edit(this, s -> State.deleteDoc(s, id, System.currentTimeMillis()))) changed();
                }).show();
    }

    private void changed() {
        MemoWidget.updateAll(this);
        show();
    }

    private void pin() {
        AppWidgetManager mgr = getSystemService(AppWidgetManager.class);
        if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
            mgr.requestPinAppWidget(new ComponentName(this, MemoWidget.class), null, null);
        } else {
            Toast.makeText(this, "홈 화면을 길게 눌러 위젯 목록에서 추가하세요", Toast.LENGTH_LONG).show();
        }
    }
}
