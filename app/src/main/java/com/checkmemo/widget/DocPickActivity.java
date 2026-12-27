package com.checkmemo.widget;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** The window of a widget's title: choose the document that this widget shows, or make a new one. */
public class DocPickActivity extends MemoActivity {

    static final int NAME_MAX = 20;
    private static final int NEW_DOC = 1;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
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

        TextView add = press(text("＋  새 문서", 16, ink, false), 10);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setMinHeight(dp(48));
        add.setPadding(dp(14), 0, dp(14), 0);
        add.setContentDescription("새 문서");
        add.setOnClickListener(v -> startActivityForResult(new Intent(this, NewDocActivity.class).putExtra(MemoWidget.EXTRA_WIDGET, widgetId), NEW_DOC));
        panel.addView(add, margins(0, 6, 0, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        // The widget shows the new document already
        if (request == NEW_DOC && result == RESULT_OK) finish();
    }

    private void show(long docId) {
        Store.setWidgetDoc(this, widgetId, docId);
        MemoWidget.updateAll(this);
        finish();
    }
}
