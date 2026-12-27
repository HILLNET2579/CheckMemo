package com.checkmemo.widget;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** The settings of the app. The screen slides in from the right. */
public class MenuActivity extends ScreenActivity {

    private static final int EXPORT = 1, IMPORT = 2;
    private static final int MAX_FILE = 10_000_000;
    private static final int HOLD_MIN = 200, HOLD_MAX = 1000, HOLD_STEP = 50;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.slide_in, R.anim.slide_stay);
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.slide_stay, R.anim.slide_out);
        } else if (state == null) {
            overridePendingTransition(R.anim.slide_in, R.anim.slide_stay);
        }
    }

    @Override
    public void finish() {
        super.finish();
        if (Build.VERSION.SDK_INT < 34) overridePendingTransition(R.anim.slide_stay, R.anim.slide_out);
    }

    /** The darker of the two colors is behind, and the entries stand out in the lighter one, by day and by night. */
    @Override
    int backdrop() {
        return Palette.contrast(box, 0xFF000000) < Palette.contrast(ground, 0xFF000000) ? box : ground;
    }

    @Override
    void show() {
        View back = icon(R.drawable.ic_back, "뒤로");
        back.setOnClickListener(v -> finish());
        LinearLayout list = column();
        list.addView(text("앱 설정", 14, soft, true), margins(16, 12, 0, 0));
        list.addView(group(
                entry("테마 설정", null, () -> startActivity(new Intent(this, ThemeActivity.class))),
                entry("스와이프 설정", "← " + name(Store.swipe(this, true)) + "   → " + name(Store.swipe(this, false)), this::openSwipe),
                entry("항목 버튼 표시", buttons(), this::openButtons),
                entry("반응 속도", "꾹 누르기 " + Store.holdMs(this) + "ms", this::openHold)), margins(0, 8, 0, 0));
        list.addView(text("백업", 14, soft, true), margins(16, 28, 0, 0));
        list.addView(group(
                entry("내보내기", "모든 문서를 파일로 저장", this::askExport),
                entry("불러오기", "내보낸 파일에서 문서 가져오기", this::askImport),
                // Until the Google API is set up (docs/google-drive-setup.md); then open SyncActivity here.
                entry("드라이브 동기화", null, () -> toast("드라이브 동기화는 지원 예정이에요"))), margins(0, 8, 0, 0));
        setScreen(bar(back, title("설정"), null), list, null);
    }

    /** Entries that belong together, on one rounded surface with thin lines between them. */
    private View group(View... entries) {
        LinearLayout g = column();
        g.setBackground(round(backdrop() == box ? ground : box, dp(14), 0, 0));
        g.setClipToOutline(true);
        for (int i = 0; i < entries.length; i++) {
            if (i > 0) {
                View line = new View(this);
                line.setBackgroundColor(track);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f)));
                p.setMarginStart(dp(16));
                g.addView(line, p);
            }
            g.addView(entries[i], match());
        }
        return g;
    }

    private View entry(String name, String about, Runnable open) {
        LinearLayout e = column();
        e.setGravity(Gravity.CENTER_VERTICAL);
        e.setMinimumHeight(dp(56));
        e.setPadding(dp(16), dp(10), dp(16), dp(10));
        e.addView(text(name, 17, ink, false), match());
        if (about != null) e.addView(text(about, 14, soft, false), margins(0, 2, 0, 0));
        e.setOnClickListener(v -> open.run());
        return press(e, 0);
    }

    // ---- the buttons of an item ----

    private String buttons() {
        boolean edit = Store.showsEdit(this), delete = Store.showsDelete(this);
        return edit && delete ? "연필, 휴지통" : edit ? "연필만 표시" : delete ? "휴지통만 표시" : "모두 숨김";
    }

    private void openButtons() {
        LinearLayout p = panel();
        p.addView(text("항목 버튼 표시", 18, ink, true), match());
        Switch edit = toggle("연필 (수정)", Store.wantsEdit(this)), delete = toggle("휴지통 (삭제)", Store.wantsDelete(this));
        p.addView(edit, margins(0, 10, 0, 0));
        p.addView(delete, match());
        p.addView(text("버튼을 꺼도 스와이프로 수정하고 삭제할 수 있어요. 스와이프에 없는 동작의 버튼은 계속 보여요.", 13, soft, false), margins(0, 8, 0, 0));
        window(p, () -> Store.setButtons(this, edit.isChecked(), delete.isChecked()));
    }

    private Switch toggle(String name, boolean on) {
        Switch s = new Switch(this);
        s.setText(name);
        s.setTextSize(16);
        s.setTextColor(ink);
        s.setMinHeight(dp(48));
        LayerDrawable thumb = new LayerDrawable(new Drawable[]{pill(onAccent, ground, 22, 22)});
        thumb.setLayerInset(0, dp(3), dp(3), dp(3), dp(3));
        s.setThumbDrawable(thumb);
        s.setTrackDrawable(pill(accent, soft, 50, 28));
        s.setChecked(on);
        return s;
    }

    /** A rounded shape with one color for on and one for off. */
    private Drawable pill(int on, int off, int width, int height) {
        GradientDrawable d = round(on, dp(height / 2f), 0, 0);
        d.setColor(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{on, off}));
        d.setSize(dp(width), dp(height));
        return d;
    }

    // ---- gestures ----

    private static String name(int action) {
        return action == Store.SWIPE_DELETE ? "삭제" : action == Store.SWIPE_EDIT ? "수정" : "없음";
    }

    private void openSwipe() {
        int[] now = {Store.swipe(this, true), Store.swipe(this, false), Store.swipeDistance(this)};
        LinearLayout p = panel();
        p.addView(text("스와이프 설정", 18, ink, true), match());
        int[] actions = {Store.SWIPE_DELETE, Store.SWIPE_EDIT, Store.SWIPE_NONE};
        String[] names = {name(actions[0]), name(actions[1]), name(actions[2])};
        choices(p, "왼쪽으로 밀기", names, actions, now, 0);
        choices(p, "오른쪽으로 밀기", names, actions, now, 1);
        choices(p, "미는 거리", new String[]{"짧게", "보통", "길게"}, new int[]{20, 30, 45}, now, 2);
        window(p, () -> Store.setSwipe(this, now[0], now[1], now[2]));
    }

    /** A row of choices that sets now[at]. */
    private void choices(LinearLayout to, String title, String[] names, int[] values, int[] now, int at) {
        to.addView(label(title), margins(0, 14, 0, 6));
        LinearLayout row = new LinearLayout(this);
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            int value = values[i];
            all[i] = choice(names[i], 14);
            all[i].setOnClickListener(v -> {
                now[at] = value;
                for (int k = 0; k < all.length; k++) paintChoice(all[k], values[k] == value, false);
            });
            paintChoice(all[i], value == now[at], false);
            row.addView(all[i], i == 0 ? weight() : weightGap());
        }
        to.addView(row, match());
    }

    private void openHold() {
        LinearLayout p = panel();
        p.addView(text("반응 속도", 18, ink, true), match());
        p.addView(text("항목의 순서를 바꾸려면 이 시간만큼 꾹 누르세요.", 13, soft, false), margins(0, 6, 0, 0));
        TextView ms = text("", 16, ink, true);
        ms.setGravity(Gravity.CENTER);
        SeekBar bar = new SeekBar(this);
        bar.setMax((HOLD_MAX - HOLD_MIN) / HOLD_STEP);
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setThumbTintList(ColorStateList.valueOf(accent));
        bar.setContentDescription("꾹 누르는 시간");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean byUser) { ms.setText((HOLD_MIN + v * HOLD_STEP) + "ms"); }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        ms.setText(Store.holdMs(this) + "ms");
        bar.setProgress((Store.holdMs(this) - HOLD_MIN) / HOLD_STEP);
        p.addView(ms, margins(0, 14, 0, 6));
        p.addView(bar, match());
        LinearLayout ends = new LinearLayout(this);
        ends.addView(label("빠르게"), weight());
        TextView reset = label("기본값 " + Store.HOLD_MS + "ms");
        reset.setGravity(Gravity.CENTER);
        reset.setMinHeight(dp(40));
        reset.setOnClickListener(v -> bar.setProgress((Store.HOLD_MS - HOLD_MIN) / HOLD_STEP));
        ends.addView(reset, weight());
        TextView slow = label("느리게");
        slow.setGravity(Gravity.END);
        ends.addView(slow, weight());
        p.addView(ends, margins(0, 4, 0, 0));
        window(p, () -> Store.setHoldMs(this, HOLD_MIN + bar.getProgress() * HOLD_STEP));
    }

    private void window(LinearLayout panel, Runnable save) {
        Dialog w = new Dialog(this, R.style.MemoDialog);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView cancel = button("취소", soft), ok = button("저장", ink);
        cancel.setOnClickListener(v -> w.dismiss());
        ok.setOnClickListener(v -> {
            save.run();
            w.dismiss();
            redraw();
        });
        buttons.addView(cancel, wrap());
        buttons.addView(ok, wrap());
        panel.addView(buttons, margins(0, 14, 0, 0));
        w.setContentView(font(panel));
        w.show();
    }

    // ---- export and import ----

    private void askExport() {
        if (State.shownDocs(Store.load(this)).length() == 0) {
            toast("내보낼 문서가 없어요");
            return;
        }
        start(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "체크메모-" + LocalDate.now() + ".json"), EXPORT);
    }

    private void askImport() {
        // Not only JSON: many apps give the file another type
        start(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), IMPORT);
    }

    private void start(Intent i, int request) {
        try {
            startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE), request);
        } catch (android.content.ActivityNotFoundException e) {
            toast("파일을 고를 수 있는 앱이 없어요");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri file = data.getData();
        // The file may be in a cloud, so not on the main thread
        new Thread(() -> {
            if (request == EXPORT) writeFile(file);
            else if (request == IMPORT) readFile(file);
        }).start();
    }

    private void writeFile(Uri file) {
        String done = "파일로 내보냈어요";
        try (OutputStream out = getContentResolver().openOutputStream(file, "wt")) {
            if (out == null) throw new IOException();
            out.write(Backup.write(Store.load(this), Looks.empty()).getBytes(StandardCharsets.UTF_8));
        } catch (IOException | JSONException | RuntimeException e) {
            done = "내보내지 못했어요";
        }
        String say = done;
        runOnUiThread(() -> toast(say));
    }

    private void readFile(Uri file) {
        try (InputStream in = getContentResolver().openInputStream(file)) {
            if (in == null) throw new IOException();
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) {
                all.write(buf, 0, n);
                if (all.size() > MAX_FILE) throw new IOException();
            }
            JSONObject read = Backup.read(new String(all.toByteArray(), StandardCharsets.UTF_8));
            int items = Backup.countItems(read);
            runOnUiThread(() -> askHow(read, items));
        } catch (JSONException e) {
            runOnUiThread(() -> toast("체크 메모에서 내보낸 파일이 아니에요"));
        } catch (IOException | RuntimeException e) {
            runOnUiThread(() -> toast("파일을 읽지 못했어요"));
        }
    }

    private void askHow(JSONObject file, int items) {
        if (isFinishing() || isDestroyed()) return;
        int docs = file.optJSONArray("docs").length();
        danger(new AlertDialog.Builder(this).setTitle("문서 " + docs + "개, 항목 " + items + "개")
                .setMessage("합치기: 지금 있는 문서에 파일의 내용을 더해요.\n\n바꾸기: 지금 있는 문서를 모두 지우고 파일의 내용만 남겨요. 되돌릴 수 없어요.")
                .setPositiveButton("합치기", (d, w) -> take(file, false))
                .setNegativeButton("바꾸기", (d, w) -> take(file, true))
                .setNeutralButton("취소", null).show(), AlertDialog.BUTTON_NEGATIVE);
    }

    private void take(JSONObject file, boolean replace) {
        try {
            Store.remake(this, s -> replace ? Backup.replace(s, file, System.currentTimeMillis()) : Backup.add(s, file));
            MemoWidget.updateAll(this);
            toast("불러왔어요");
        } catch (JSONException e) {
            toast("파일을 읽지 못했어요");
        }
    }
}
