package com.checkmemo.widget;

import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** The window of a widget's title: choose the document that this widget shows, or make a new one. */
public class DocPickActivity extends MemoActivity {

    static final int NAME_MAX = 20;

    private int widgetId;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        widgetId = getIntent().getIntExtra(MemoWidget.EXTRA_WIDGET, 0);
        JSONObject s = Store.load(this);
        long shown = State.docOrFirst(s, Store.widgetDoc(this, widgetId)).optLong("id");

        LinearLayout panel = panel();
        panel.addView(text(getString(R.string.pick_doc), 18, ink, true), margins(0, 0, 0, 8));
        JSONArray docs = State.shownDocs(s);
        for (int i = 0; i < docs.length(); i++) {
            JSONObject d = docs.optJSONObject(i);
            long id = d.optLong("id");
            TextView row = choice(d.optString("name") + "  " + State.items(d).length(), 15);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(dp(46));
            row.setPadding(dp(14), 0, dp(14), 0);
            paintChoice(row, id == shown, false);
            row.setOnClickListener(v -> show(id));
            panel.addView(row, margins(0, 6, 0, 0));
        }

        panel.addView(label("새 문서"), margins(0, 16, 0, 4));
        LinearLayout add = new LinearLayout(this);
        add.setGravity(Gravity.CENTER_VERTICAL);
        EditText name = field("문서 이름", NAME_MAX);
        add.addView(name, weight());
        TextView ok = button("만들기", ink);
        ok.setOnClickListener(v -> create(name.getText().toString()));
        name.setOnEditorActionListener((v, action, event) -> {
            create(name.getText().toString());
            return true;
        });
        add.addView(ok, wrap());
        panel.addView(add, margins(0, 0, 0, 6));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private void create(String name) {
        long[] id = {-1};
        Store.edit(this, s -> (id[0] = State.addDoc(s, name, System.currentTimeMillis())) >= 0);
        if (id[0] >= 0) show(id[0]);
        else Toast.makeText(this, name.trim().isEmpty() ? "이름을 입력하세요" : "문서를 더 만들 수 없어요", Toast.LENGTH_SHORT).show();
    }

    private void show(long docId) {
        Store.setWidgetDoc(this, widgetId, docId);
        MemoWidget.updateAll(this);
        finish();
    }
}
