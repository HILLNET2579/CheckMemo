package com.checkmemo.widget;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.function.Consumer;

/** The app's first screen: the documents. Theme and sync are in the menu, and the widget button is at the bottom. */
public class MainActivity extends ScreenActivity {

    @Override
    protected void onStart() {
        super.onStart();
        SyncWorker.in(this, 0);
    }

    @Override
    void show() {
        View menu = icon(R.drawable.ic_menu, "메뉴");
        menu.setOnClickListener(this::openMenu);

        LinearLayout list = column();
        JSONArray docs = State.docs(Store.load(this));
        for (int i = 0; i < docs.length(); i++) list.addView(docRow(docs.optJSONObject(i)), margins(0, 8, 0, 0));
        TextView create = button("＋ 새 문서", ink);
        create.setMinHeight(dp(52));
        create.setBackground(round(ground, dp(12), dp(1), track));
        create.setOnClickListener(v -> askName("새 문서", "", "만들기", this::create));
        list.addView(create, margins(0, 8, 0, 0));

        setScreen(bar(null, "문서", menu), list, bigButton("홈 화면에 위젯 추가", v -> pin()));
    }

    private void openMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor, Gravity.END);
        m.getMenu().add("테마 설정").setOnMenuItemClickListener(x -> open(ThemeActivity.class));
        m.getMenu().add("드라이브 동기화").setOnMenuItemClickListener(x -> open(SyncActivity.class));
        m.show();
    }

    private boolean open(Class<?> screen) {
        startActivity(new Intent(this, screen));
        return true;
    }

    private LinearLayout docRow(JSONObject d) {
        long id = d.optLong("id");
        String name = d.optString("name");
        int count = State.items(d).length();
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(6), dp(4), dp(6));
        row.setBackground(round(box, dp(12), 0, 0));
        row.setOnClickListener(v -> edit(id));
        row.addView(text(name, 16, ink, true), weight());
        row.addView(text(count + "개", 13, soft, false), wrap());
        View more = icon(R.drawable.ic_more, name + " 관리");
        more.setOnClickListener(v -> {
            PopupMenu m = new PopupMenu(this, v, Gravity.END);
            m.getMenu().add("수정").setOnMenuItemClickListener(x -> edit(id));
            m.getMenu().add("이름 변경").setOnMenuItemClickListener(x -> {
                askName("이름 변경", name, "저장", to -> rename(id, to));
                return true;
            });
            m.getMenu().add("삭제").setOnMenuItemClickListener(x -> delete(id, name, count));
            m.show();
        });
        row.addView(more);
        return row;
    }

    private boolean edit(long id) {
        startActivity(new Intent(this, DocActivity.class).putExtra(MemoWidget.EXTRA_DOC, id));
        return true;
    }

    private void askName(String title, String name, String ok, Consumer<String> then) {
        EditText field = field("문서 이름", DocPickActivity.NAME_MAX);
        field.setText(name);
        field.setSelection(field.getText().length());
        FrameLayout pad = new FrameLayout(this);
        pad.setPadding(dp(20), dp(12), dp(20), 0);
        pad.addView(field);
        new AlertDialog.Builder(this).setTitle(title).setView(pad).setNegativeButton("취소", null)
                .setPositiveButton(ok, (x, w) -> {
                    String to = field.getText().toString();
                    if (to.trim().isEmpty()) toast("이름을 입력하세요");
                    else then.accept(to);
                }).show();
        field.requestFocus();
    }

    private void create(String name) {
        long[] id = {-1};
        Store.edit(this, s -> (id[0] = State.addDoc(s, name, System.currentTimeMillis())) >= 0);
        if (id[0] >= 0) edit(id[0]);
        else toast("문서를 더 만들 수 없어요");
    }

    private void rename(long id, String to) {
        if (Store.edit(this, s -> State.renameDoc(s, id, to, System.currentTimeMillis()))) MemoWidget.updateAll(this);
    }

    private boolean delete(long id, String name, int count) {
        if (State.docs(Store.load(this)).length() < 2) {
            toast("마지막 문서는 삭제할 수 없어요");
            return true;
        }
        new AlertDialog.Builder(this).setTitle("'" + name + "' 문서를 삭제할까요?")
                .setMessage("안에 있는 항목 " + count + "개도 함께 삭제되며, 되돌릴 수 없어요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (x, w) -> {
                    if (Store.edit(this, s -> State.deleteDoc(s, id, System.currentTimeMillis()))) MemoWidget.updateAll(this);
                }).show();
        return true;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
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
