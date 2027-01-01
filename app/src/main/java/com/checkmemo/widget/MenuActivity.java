package com.checkmemo.widget;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** The settings of the app. The screen slides in from the right. */
public class MenuActivity extends ScreenActivity {

    /** An example of each way to show a date. */
    private static final String[] DAYS = {"D-3", "3일 남음"};
    private static final String[] SIZES = {"작게", "보통", "크게"}, CHECKED = {"그대로", "아래로", "숨기기"};
    private static final String ABOUT = "앱 설정을 따르는 위젯이 이렇게 보여요";
    private static final int EXPORT = 1, IMPORT = 2;
    private static final int MAX_FILE = 10_000_000;
    private static final int HOLD_MIN = 200, HOLD_MAX = 1000, HOLD_STEP = 50;

    @Override
    int[] slides() {
        return new int[]{R.anim.slide_in, R.anim.slide_stay, R.anim.slide_stay, R.anim.slide_out};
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
        JSONObject look = Store.look(this, 0), l = Store.looks(this);
        list.addView(text("화면", 14, soft, true), margins(16, 12, 0, 0));
        list.addView(group(
                entry("테마", Th.of(this, 0).name(), () -> startActivity(new Intent(this, ThemeActivity.class))),
                entry("날짜 표시", DAYS[Looks.day(l)], () -> pick("날짜 표시", "글자 앞이나 뒤에 둔 날짜가 앱과 모든 위젯에서 이렇게 보여요", DAYS, "day", Looks.day(l))),
                flip("취소선", look.optBoolean("strike"), to -> keep("strike", to)),
                entry("위젯 글자 크기", SIZES[look.optInt("size")], () -> pick("위젯 글자 크기", ABOUT, SIZES, "size", look.optInt("size"))),
                entry("위젯의 체크한 항목", CHECKED[look.optInt("checked")], () -> pick("위젯의 체크한 항목", ABOUT, CHECKED, "checked", look.optInt("checked"))),
                entry("모든 위젯에 적용", "따로 설정한 위젯도 앱 설정 따르기", this::askAll)), margins(0, 8, 0, 0));
        list.addView(text("움직임", 14, soft, true), margins(16, 28, 0, 0));
        list.addView(group(motion()), margins(0, 8, 0, 0));
        list.addView(text("상호작용", 14, soft, true), margins(16, 28, 0, 0));
        list.addView(group(
                entry("체크 이름", Looks.base(l, true) + "/" + Looks.base(l, false), this::openBase),
                flip("커스텀 이름 자동 저장", Store.savesNames(this), to -> Store.setSavesNames(this, to)),
                entry("항목 버튼 표시", buttons(), this::openButtons),
                entry("스와이프 설정", "← " + name(Store.swipe(this, true)) + "   → " + name(Store.swipe(this, false)), this::openSwipe),
                entry("반응 속도", "꾹 누르기 " + Store.holdMs(this) + "ms", this::openHold)), margins(0, 8, 0, 0));
        list.addView(text("백업", 14, soft, true), margins(16, 28, 0, 0));
        list.addView(group(
                entry("내보내기", "모든 문서와 저장한 템플릿, 테마를 파일로 저장", this::askExport),
                entry("불러오기", "내보낸 파일에서 문서 가져오기", this::askImport),
                // Until the Google API is set up (docs/google-drive-setup.md); then open SyncActivity here.
                entry("드라이브 동기화", null, () -> toast("드라이브 동기화는 지원 예정이에요"))), margins(0, 8, 0, 0));
        list.addView(text("도움말", 14, soft, true), margins(16, 28, 0, 0));
        list.addView(group(
                entry("가이드 다시 보기", null, () -> startActivity(new Intent(this, GuideActivity.class).putExtra(GuideActivity.EXTRA_AGAIN, true)))), margins(0, 8, 0, 0));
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
        Switch edit = toggle("연필 (수정)", Store.wantsEdit(this), 8), delete = toggle("휴지통 (삭제)", Store.wantsDelete(this), 8);
        p.addView(edit, margins(0, 10, 0, 0));
        p.addView(delete, match());
        p.addView(text("버튼을 꺼도 스와이프로 수정하고 삭제할 수 있어요. 스와이프에 없는 동작의 버튼은 계속 보여요.", 13, soft, false), margins(0, 8, 0, 0));
        window(p, () -> Store.setButtons(this, edit.isChecked(), delete.isChecked()));
    }

    // ---- the look of the app and of the widgets that follow it ----

    private boolean still;

    @Override
    void redraw() {
        if (!still) super.redraw();
    }

    private Switch flip(String name, boolean on, Consumer<Boolean> change) {
        Switch s = toggle(name, on, 0);
        s.setTextSize(17);
        s.setMinHeight(dp(56));
        s.setPadding(dp(16), 0, dp(16), 0);
        s.setOnCheckedChangeListener((v, to) -> change.accept(to));
        return s;
    }

    private void keep(String key, boolean to) {
        // The screen shows it already, and made again it would cut off the move of the switch
        still = true;
        useLook(key, to);
        still = false;
    }

    /** The switches for motion. When the first is off, that of the widgets is off too, and cannot be changed. */
    private View[] motion() {
        Switch[] s = new Switch[2];
        s[1] = flip("위젯 애니메이션", true, to -> {
            if (s[1].isEnabled()) keep("noWidgetMotion", !to);
        });
        s[0] = flip("애니메이션", !noMotion(), to -> {
            keep("noMotion", !to);
            follow(s[1]);
            // What shows a touch changes on the whole screen, once the switch has moved
            s[0].postDelayed(this::redraw, ms(300));
        });
        follow(s[1]);
        return s;
    }

    private void follow(Switch widgets) {
        // Disabled first, so that this is not taken for a choice of the user
        widgets.setEnabled(false);
        widgets.setChecked(!Looks.noWidgetMotion(Store.looks(this)));
        widgets.setEnabled(!noMotion());
        widgets.setAlpha(noMotion() ? 0.4f : 1);
    }

    /** A window with three choices, which are saved as 0 to 2. */
    private void pick(String title, String about, String[] names, String key, int value) {
        int[] now = {value};
        LinearLayout p = panel();
        p.addView(text(title, 18, ink, true), match());
        choices(p, about, names, IntStream.range(0, names.length).toArray(), value, v -> now[0] = v);
        window(p, () -> useLook(key, now[0]));
    }

    private void askAll() {
        int[] ids = AppWidgetManager.getInstance(this).getAppWidgetIds(new ComponentName(this, MemoWidget.class));
        int own = Store.ownLooks(this, ids);
        if (own == 0) {
            toast("모든 위젯이 앱 설정을 따르고 있어요");
            return;
        }
        dress(new AlertDialog.Builder(this).setTitle("위젯 " + own + "개의 설정을 바꿀까요?")
                .setMessage("따로 정한 설정은 지워지고, 되돌릴 수 없어요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("적용", (x, w) -> {
                    Store.followAll(this, ids);
                    MemoWidget.updateAll(this);
                }).show());
    }

    // ---- the ready-made pair of words ----

    private void openBase() {
        LinearLayout p = panel();
        p.addView(text("체크 이름", 18, ink, true), match());
        p.addView(text("체크 항목을 만들 때 바로 고를 수 있는 이름이에요. 이미 만든 항목은 바뀌지 않아요.", 13, soft, false), margins(0, 6, 0, 0));
        EditText on = field("", Looks.WORD_MAX), off = field("", Looks.WORD_MAX);
        on.setText(Looks.base(Store.looks(this), true));
        off.setText(Looks.base(Store.looks(this), false));
        LinearLayout fields = new LinearLayout(this);
        fields.addView(column("체크 시", on, "예: 완료, 있음, O"), weight());
        fields.addView(column("해제 시", off, "예: 미완, 없음, X"), weightGap());
        p.addView(fields, match());
        TextView problem = text("두 이름을 모두 입력하세요", 12, error, false);
        problem.setVisibility(View.GONE);
        p.addView(problem, margins(2, 4, 0, 0));
        TextView reset = button("기본값 " + Looks.BASE_ON + "/" + Looks.BASE_OFF, soft);
        reset.setTextSize(14);
        reset.setOnClickListener(v -> {
            on.setText(Looks.BASE_ON);
            off.setText(Looks.BASE_OFF);
        });
        p.addView(reset, wrap());
        window(p, () -> {
            boolean ok = Store.editLooks(this, l -> Looks.setBase(l, on.getText().toString(), off.getText().toString()));
            problem.setVisibility(ok ? View.GONE : View.VISIBLE);
            return ok;
        });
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
        choices(p, "왼쪽으로 밀기", names, actions, now[0], v -> now[0] = v);
        choices(p, "오른쪽으로 밀기", names, actions, now[1], v -> now[1] = v);
        choices(p, "미는 거리", new String[]{"짧게", "보통", "길게"}, new int[]{20, 30, 45}, now[2], v -> now[2] = v);
        window(p, () -> Store.setSwipe(this, now[0], now[1], now[2]));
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
        still(bar);
        // The thumb of the system grows at a touch
        if (noMotion()) bar.setThumb(pill(accent, accent, 16, 16));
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
        TextView reset = press(label("기본값 " + Store.HOLD_MS + "ms"), 10);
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
        window(panel, () -> {
            save.run();
            return true;
        });
    }

    /** save: returns false to keep the window open. */
    private void window(LinearLayout panel, BooleanSupplier save) {
        Dialog w = new Dialog(this, R.style.MemoDialog);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView cancel = button("취소", soft), ok = button("저장", ink);
        cancel.setOnClickListener(v -> w.dismiss());
        ok.setOnClickListener(v -> {
            if (!save.getAsBoolean()) return;
            w.dismiss();
            redraw();
        });
        buttons.addView(cancel, wrap());
        buttons.addView(ok, wrap());
        panel.addView(buttons, margins(0, 14, 0, 0));
        w.setContentView(font(panel));
        quiet(w.getWindow());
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
            out.write(Backup.write(Store.load(this), Store.looks(this)).getBytes(StandardCharsets.UTF_8));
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
                .setMessage("합치기: 지금 있는 문서에 파일의 내용을 더해요.\n\n바꾸기: 지금 있는 문서를 모두 지우고 파일의 내용만 남겨요. 되돌릴 수 없어요. 저장한 템플릿, 테마, 이름은 그대로 남아요.")
                .setPositiveButton("합치기", (d, w) -> take(file, false))
                .setNegativeButton("바꾸기", (d, w) -> take(file, true))
                .setNeutralButton("취소", null).show(), AlertDialog.BUTTON_NEGATIVE);
    }

    private void take(JSONObject file, boolean replace) {
        try {
            Store.remake(this, s -> replace ? Backup.replace(s, file, System.currentTimeMillis()) : Backup.add(s, file));
            boolean[] full = {false};
            Store.editLooks(this, l -> {
                full[0] = Looks.take(l, file.optJSONObject("looks"));
                return true;
            });
            MemoWidget.updateAll(this);
            toast(full[0] ? "일부 템플릿, 테마, 이름은 가득 차서 가져오지 못했어요" : "불러왔어요");
        } catch (JSONException e) {
            toast("파일을 읽지 못했어요");
        }
    }
}
