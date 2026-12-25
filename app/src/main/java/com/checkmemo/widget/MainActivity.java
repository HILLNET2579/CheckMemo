package com.checkmemo.widget;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** The app's first screen: the documents. Everything else is in the settings, and the widget button is at the bottom. */
public class MainActivity extends ScreenActivity {

    @Override
    protected void onStart() {
        super.onStart();
        SyncWorker.in(this, 0);
    }

    @Override
    void show() {
        View menu = icon(R.drawable.ic_gear, "설정");
        menu.setOnClickListener(v -> startActivity(new Intent(this, MenuActivity.class)));

        JSONArray docs = State.docs(Store.load(this));
        boolean canDelete = docs.length() > 1;
        RowList rows = new RowList(this, new RowList.Listener() {
            public void change(int i) { edit(docs.optJSONObject(i).optLong("id")); }
            public void delete(int i) { MainActivity.this.delete(docs.optJSONObject(i)); }
            public void move(int from, int to) {}
        });
        rows.deletable = canDelete;
        for (int i = 0; i < docs.length(); i++) rows.addRow(docRow(docs.optJSONObject(i), canDelete), null);
        LinearLayout list = column();
        list.addView(rows, match());
        // The last row of the list, after the same line as between the documents
        View line = new View(this);
        line.setBackgroundColor(track);
        list.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        TextView create = press(text("새 문서", 17, ink, false), 0);
        create.setGravity(Gravity.CENTER_VERTICAL);
        create.setMinHeight(dp(60));
        create.setPadding(dp(4), 0, dp(4), 0);
        Drawable plus = getDrawable(R.drawable.ic_add).mutate();
        plus.setTint(ink);
        plus.setBounds(0, 0, dp(22), dp(22));
        create.setCompoundDrawablesRelative(plus, null, null, null);
        create.setCompoundDrawablePadding(dp(8));
        create.setOnClickListener(v -> askName("새 문서", "", "만들기", this::create));
        list.addView(create, match());

        TextView title = title("문서");
        title.setTextSize(30);
        setScreen(bar(null, title, menu), list, bigButton("홈 화면에 위젯 추가", v -> pin()));
    }

    private LinearLayout docRow(JSONObject d, boolean canDelete) {
        long id = d.optLong("id");
        String name = d.optString("name");
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(6), 0, dp(6));
        row.setBackgroundColor(ground);
        row.setOnClickListener(v -> edit(id));
        press(row, 0);
        row.addView(text(name, 17, ink, true), weight());
        row.addView(text(State.items(d).length() + "개", 15, soft, false), wrap());
        View more = icon(R.drawable.ic_more, name + " 관리");
        more.setOnClickListener(v -> {
            if (canDelete) popup(v, new String[]{"수정", "삭제"}, new int[]{R.drawable.ic_edit, R.drawable.ic_trash}, new Runnable[]{() -> edit(id), () -> delete(d)});
            else popup(v, new String[]{"수정"}, new int[]{R.drawable.ic_edit}, new Runnable[]{() -> edit(id)});
        });
        row.addView(more);
        return row;
    }

    private void edit(long id) {
        startActivity(new Intent(this, DocActivity.class).putExtra(MemoWidget.EXTRA_DOC, id));
    }

    private void create(String name) {
        long[] id = {-1};
        Store.edit(this, s -> (id[0] = State.addDoc(s, name, System.currentTimeMillis())) >= 0);
        if (id[0] >= 0) edit(id[0]);
        else toast("문서를 더 만들 수 없어요");
    }

    private void delete(JSONObject d) {
        long id = d.optLong("id");
        danger(new AlertDialog.Builder(this).setTitle("'" + d.optString("name") + "' 문서를 삭제할까요?")
                .setMessage("안에 있는 항목 " + State.items(d).length() + "개도 함께 삭제되며, 되돌릴 수 없어요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (x, w) -> {
                    if (Store.edit(this, s -> State.deleteDoc(s, id, System.currentTimeMillis()))) MemoWidget.updateAll(this);
                }).show(), AlertDialog.BUTTON_POSITIVE);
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
