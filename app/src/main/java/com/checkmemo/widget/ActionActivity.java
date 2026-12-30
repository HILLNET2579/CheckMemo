package com.checkmemo.widget;

import android.app.Activity;
import android.os.Bundle;

/** An invisible step for taps on the rows of a widget in edit mode. */
public class ActionActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        MemoWidget.run(this, getIntent());
        finish();
        overridePendingTransition(0, 0);
    }
}
