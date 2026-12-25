package com.checkmemo.widget;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;

/** The window of the Google Drive sync: connect, disconnect, sync now. */
public class SyncActivity extends MemoActivity {

    private static final int ASK_GOOGLE = 1;

    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> {
        if ("syncAt".equals(key) || "syncError".equals(key)) runOnUiThread(this::show);
    };

    @Override
    protected void onResume() {
        super.onResume();
        Store.watch(this, watcher, true);
        show();
    }

    @Override
    protected void onPause() {
        Store.watch(this, watcher, false);
        super.onPause();
    }

    private void show() {
        boolean on = Store.syncOn(this);
        String error = Store.syncError(this);
        long at = Store.syncAt(this);
        LinearLayout p = panel();
        p.addView(text("드라이브 동기화", 18, ink, true), margins(0, 0, 0, 10));
        String status = !on ? "연결하면 여러 기기에서 같은 메모를 볼 수 있어요. 메모는 내 드라이브의 앱 전용 공간에 저장돼요."
                : at == 0 ? "아직 동기화하지 않았어요"
                : "마지막 동기화: " + DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME);
        p.addView(text(status, 14, soft, false), match());
        if (error != null) p.addView(text(error, 13, this.error, false), margins(0, 6, 0, 0));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        TextView close = button("닫기", soft);
        close.setOnClickListener(v -> finish());
        row.addView(close, wrap());
        if (on) {
            TextView off = button("연결 해제", soft);
            off.setOnClickListener(v -> {
                SyncWorker.stop(this);
                show();
            });
            row.addView(off, wrap());
        }
        TextView go = button(!on ? "연결" : error == null ? "지금 동기화" : "다시 연결", ink);
        go.setOnClickListener(v -> connect());
        row.addView(go, wrap());
        p.addView(row, margins(0, 14, 0, 0));
        setContentView(p);
    }

    /** Asks Google for access, with its own window when needed, and then syncs. */
    private void connect() {
        Identity.getAuthorizationClient(this).authorize(SyncWorker.access()).addOnSuccessListener(this, r -> {
            PendingIntent ask = r.getPendingIntent();
            if (!r.hasResolution() || ask == null) {
                connected();
                return;
            }
            try {
                startIntentSenderForResult(ask.getIntentSender(), ASK_GOOGLE, null, 0, 0, 0);
            } catch (IntentSender.SendIntentException e) {
                refused();
            }
        }).addOnFailureListener(this, e -> refused());
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != ASK_GOOGLE) return;
        try {
            Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data);
            connected();
        } catch (ApiException e) {
            refused();
        }
    }

    private void connected() {
        SyncWorker.start(this);
        Toast.makeText(this, "동기화를 시작했어요", Toast.LENGTH_SHORT).show();
        show();
    }

    private void refused() {
        Toast.makeText(this, "구글 계정에 연결하지 못했어요", Toast.LENGTH_LONG).show();
    }
}
