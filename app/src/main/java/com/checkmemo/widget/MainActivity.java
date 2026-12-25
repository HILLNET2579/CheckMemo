package com.checkmemo.widget;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;

import org.json.JSONArray;
import org.json.JSONObject;

/** The app's own screen: place the widget, rename or delete documents, and set the theme and the sync. */
public class MainActivity extends MemoActivity {

    private static final int ASK_GOOGLE = 1;

    private ScrollView scroll;
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> {
        if ("syncAt".equals(key) || "syncError".equals(key) || "state".equals(key)) runOnUiThread(this::show);
    };

    @Override
    protected void onResume() {
        super.onResume();
        Store.watch(this, watcher, true);
        MemoWidget.updateAll(this);
        SyncWorker.in(this, 0);
        show();
    }

    @Override
    protected void onPause() {
        Store.watch(this, watcher, false);
        super.onPause();
    }

    private void show() {
        int y = scroll == null ? 0 : scroll.getScrollY();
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

        root.addView(text("구글 드라이브 동기화", 17, ink, true), margins(0, 32, 0, 4));
        root.addView(syncBox(), margins(0, 8, 0, 0));

        scroll = new ScrollView(this);
        scroll.setBackgroundColor(ground);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private LinearLayout syncBox() {
        boolean on = Store.syncOn(this);
        String error = Store.syncError(this);
        long at = Store.syncAt(this);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(14), dp(12), dp(4), dp(4));
        b.setBackground(round(box, dp(12), 0, 0));
        String status = !on ? "연결하면 여러 기기에서 같은 메모를 볼 수 있어요. 메모는 내 드라이브의 앱 전용 공간에 저장돼요."
                : at == 0 ? "아직 동기화하지 않았어요"
                : "마지막 동기화: " + DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME);
        b.addView(text(status, 13, soft, false), margins(0, 0, 10, 0));
        if (error != null) b.addView(text(error, 13, this.error, false), margins(0, 4, 10, 0));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        if (on) {
            TextView off = button("연결 해제", soft), now = button(error == null ? "지금 동기화" : "다시 연결", ink);
            off.setOnClickListener(v -> {
                SyncWorker.stop(this);
                show();
            });
            now.setOnClickListener(v -> connect());
            row.addView(off, wrap());
            row.addView(now, wrap());
        } else {
            TextView go = button("연결", ink);
            go.setOnClickListener(v -> connect());
            row.addView(go, wrap());
        }
        b.addView(row, match());
        return b;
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
