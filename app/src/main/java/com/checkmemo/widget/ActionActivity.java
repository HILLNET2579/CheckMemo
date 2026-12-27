package com.checkmemo.widget;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** An invisible step for row taps in edit mode: it runs the tap, or opens the input window to change a row. */
public class ActionActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent in = getIntent();
        String op = in.getStringExtra(MemoWidget.EXTRA_OP);
        long id = in.getLongExtra(MemoWidget.EXTRA_ID, 0);
        long doc = in.getLongExtra(MemoWidget.EXTRA_DOC, -1);
        if ("edit_item".equals(op)) {
            Intent edit = new Intent(this, AddActivity.class)
                    .putExtra(AddActivity.EXTRA_EDIT_ID, id)
                    .putExtra(MemoWidget.EXTRA_DOC, doc)
                    .putExtra(MemoWidget.EXTRA_WIDGET, in.getIntExtra(MemoWidget.EXTRA_WIDGET, 0))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(edit);
        } else if (op != null) {
            Store.edit(this, s -> State.apply(s, doc, op, id, System.currentTimeMillis()));
            MemoWidget.updateAll(this);
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
