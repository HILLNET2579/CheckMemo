package com.checkmemo.widget;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;

/** One document in the app: add, tick, change, move and delete its items. */
public class DocActivity extends ScreenActivity {

    private long docId;

    @Override
    void show() {
        docId = getIntent().getLongExtra(MemoWidget.EXTRA_DOC, -1);
        JSONObject doc = State.doc(Store.load(this), docId);
        if (doc == null) {
            finish();
            return;
        }
        View back = icon(R.drawable.ic_back, "뒤로");
        back.setOnClickListener(v -> finish());
        ImageView undo = icon(R.drawable.ic_undo, getString(R.string.undo));
        boolean canUndo = doc.optJSONArray("trash").length() > 0;
        undo.setEnabled(canUndo);
        undo.setImageAlpha(canUndo ? 255 : 70);
        undo.setOnClickListener(v -> run("undo", 0));

        LinearLayout list = column();
        JSONArray items = State.items(doc);
        for (int i = 0; i < items.length(); i++) list.addView(row(items.optJSONObject(i), i, items.length()), margins(0, 8, 0, 0));
        if (items.length() == 0) {
            TextView empty = text(getString(R.string.empty), 15, soft, false);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, margins(0, 48, 0, 0));
        }
        setScreen(bar(back, doc.optString("name"), undo), list, bigButton("항목 추가", v -> input(-1)));
    }

    private LinearLayout row(JSONObject it, int index, int count) {
        long id = it.optLong("id");
        String words = it.optString("text");
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(4), dp(2), dp(4));
        row.setBackground(round(box, dp(12), 0, 0));

        LocalDate due = DDay.due(it);
        TextView day = due == null ? null : tag(DDay.label(due, LocalDate.now()), LocalDate.now().equals(due));
        boolean check = State.isCheck(it), on = it.optBoolean("check");
        if (check) {
            String word = State.word(it, on);
            TextView mark = tag(word != null ? word : on ? "✓" : " ", on);
            if (word == null && !on) mark.setBackground(round(box, dp(6), dp(2), soft));
            mark.setMinWidth(dp(word != null ? 44 : 26));
            mark.setContentDescription(words + ", " + (word != null ? word : on ? "체크됨" : "체크 안 됨"));
            mark.setOnClickListener(v -> run("toggle", id));
            row.addView(mark, end(10));
        } else if (day != null) {
            row.addView(day, end(10));
        }
        TextView text = text(words, 15, on ? soft : ink, false);
        text.setMinHeight(dp(44));
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setOnClickListener(v -> input(id));
        row.addView(text, weight());
        if (check && day != null) row.addView(day, end(2));

        row.addView(control(R.drawable.ic_up, "위로, " + words, "up", id, index > 0));
        row.addView(control(R.drawable.ic_down, "아래로, " + words, "down", id, index < count - 1));
        row.addView(control(R.drawable.ic_close, "삭제, " + words, "remove", id, true));
        return row;
    }

    private TextView tag(String s, boolean strong) {
        TextView t = text(s, 12, strong ? onAccent : ink, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(26));
        t.setPadding(dp(7), 0, dp(7), 0);
        t.setBackground(round(strong ? accent : track, dp(8), 0, 0));
        return t;
    }

    private LinearLayout.LayoutParams end(int gap) {
        LinearLayout.LayoutParams p = wrap();
        p.setMarginEnd(dp(gap));
        return p;
    }

    private View control(int drawable, String description, String op, long id, boolean enabled) {
        ImageView v = icon(drawable, description);
        v.setPadding(dp(9), dp(13), dp(9), dp(13));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(44)));
        v.setImageAlpha(enabled ? 255 : 70);
        v.setEnabled(enabled);
        v.setOnClickListener(x -> run(op, id));
        return v;
    }

    private void run(String op, long id) {
        if (Store.edit(this, s -> State.apply(s, docId, op, id, System.currentTimeMillis()))) MemoWidget.updateAll(this);
    }

    private void input(long id) {
        startActivity(new Intent(this, AddActivity.class).putExtra(MemoWidget.EXTRA_DOC, docId).putExtra(AddActivity.EXTRA_EDIT_ID, id));
    }
}
