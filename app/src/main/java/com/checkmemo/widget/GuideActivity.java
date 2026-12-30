package com.checkmemo.widget;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;

/** The three pages that a new user sees first, with examples to try. The settings open them again; then no widget is added at the end. */
public class GuideActivity extends ScreenActivity {

    static final String EXTRA_AGAIN = "again";
    private static final String PAGE = "page", ASKED = "asked";
    private static final int PAGES = 3;

    private int page;
    /** When the page was turned last. */
    private long turned;
    private GestureDetector swipe;
    /** How many widgets there were when the home screen was asked for one more; -1 while it was not. */
    private int asked = -1;
    private GuideDemo demo = new GuideDemo();
    /** Whether the widget in the picture is in edit mode, and the part of it that was tapped last, from 1. */
    private boolean editing;
    private int tapped;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            page = state.getInt(PAGE);
            asked = state.getInt(ASKED, -1);
        }
        swipe = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent from, MotionEvent to, float vx, float vy) {
                if (from == null) return false;
                float x = to.getX() - from.getX(), y = to.getY() - from.getY();
                if (Math.abs(x) <= dp(48) || Math.abs(x) <= Math.abs(y)) return false;
                turn(x < 0 ? 1 : -1);
                // Also when there is no page to go to
                return true;
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(PAGE, page);
        state.putInt(ASKED, asked);
    }

    private boolean onRows;

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // In the list of the last page a swipe is for its rows
            Rect r = new Rect();
            onRows = page == PAGES - 1 && example != null && example.getGlobalVisibleRect(r) && r.contains((int) e.getX(), (int) e.getY());
        }
        // A swipe that began on a button must not press it too
        if (!onRows && swipe.onTouchEvent(e)) e.setAction(MotionEvent.ACTION_CANCEL);
        return super.dispatchTouchEvent(e);
    }

    // shortcut: only called while targetSdk is below 36, then an OnBackInvokedCallback has to take its place
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (!turn(-1)) leave();
    }

    /** Goes to the next page (1) or the one before (-1). Returns false when there is none. */
    private boolean turn(int by) {
        if (page + by < 0 || page + by >= PAGES) return false;
        page += by;
        turned = SystemClock.uptimeMillis();
        demo = new GuideDemo();
        editing = false;
        tapped = 0;
        toTop();
        show();
        content.setTranslationX(dp(24) * by);
        content.setAlpha(0);
        content.animate().translationX(0).alpha(1).setDuration(ms(150));
        return true;
    }

    private void leave() {
        Store.setGuideSeen(this);
        finish();
    }

    /** The end of the guide: the examples, a widget that shows them, and the home screen where it is. */
    private void addWidget() {
        // A second tap may still arrive while the window of the home screen opens
        if (asked >= 0 || isFinishing()) return;
        asked = widgets();
        Store.edit(this, s -> Templates.start(s, LocalDate.now(), System.currentTimeMillis()));
        MemoWidget.updateAll(this);
        if (!pin()) leave();
    }

    private int widgets() {
        return getSystemService(AppWidgetManager.class).getAppWidgetIds(new ComponentName(this, MemoWidget.class)).length;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (asked >= 0) arrive(5);
    }

    /** Back from the window of the home screen, which does not tell when it was cancelled. A new widget may take a moment. */
    private void arrive(int tries) {
        if (isFinishing()) return;
        if (widgets() > asked) {
            leave();
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (tries == 0) {
            leave();
        } else {
            content.postDelayed(() -> arrive(tries - 1), 100);
        }
    }

    // ---- the pages ----

    private LinearLayout content;

    @Override
    void show() {
        boolean last = page == PAGES - 1, again = getIntent().getBooleanExtra(EXTRA_AGAIN, false);
        content = column();
        content.setPadding(0, dp(8), 0, dp(16));
        // Read out when the page changes
        content.setAccessibilityPaneTitle(PAGES + "장 중 " + (page + 1) + "장");
        if (page == 0) first();
        else if (page == 1) second();
        else third();

        TextView skip = button("건너뛰기", soft);
        skip.setOnClickListener(v -> leave());

        LinearLayout bottom = column();
        if (last && !again) bottom.addView(bigButton("홈 화면에 위젯 추가", v -> addWidget()), margins(0, 0, 0, 8));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(dots(), wrap());
        row.addView(text("", 16, ink, false), weight());
        TextView next = button(!last ? "다음" : again ? "완료" : "나중에 하기", ink);
        next.setOnClickListener(v -> {
            // The second tap of a double tap on the page before must not close the last one unseen
            if (!turn(1) && SystemClock.uptimeMillis() - turned > ViewConfiguration.getDoubleTapTimeout()) leave();
        });
        row.addView(next, wrap());
        bottom.addView(row, match());
        setScreen(bar(null, title("가이드"), skip), content, bottom);
    }

    private void first() {
        example(widget(false));
        content.addView(text("상자와 글자를 눌러 보세요", 14, soft, true), margins(18, 8, 0, 0));
        heading("홈 화면에서 바로 체크하세요");
        content.addView(text("앱을 열지 않아도 돼요. 상자를 누르면 체크, 글자를 누르면 수정할 수 있어요.", 16, soft, false), margins(0, 8, 0, 0));
    }

    private void second() {
        example(widget(true));
        heading("위젯에서 모두 가능해요");
        parts[0] = line(badge(1), "제목: 다른 문서로 바꾸거나 새로 만들어요");
        parts[1] = line(badge(2), "＋: 메모나 체크 항목을 추가해요");
        parts[2] = line(badge(3), "연필: 삭제, 순서 바꾸기, 되돌리기와 위젯 설정이 있어요");
    }

    private void third() {
        heading("앱에서는 밀고 끌어서 정리해요");
        example(list());
        ((LinearLayout.LayoutParams) example.getLayoutParams()).topMargin = dp(16);
        String left = swipeWords(true, Store.swipe(this, true)), right = swipeWords(false, Store.swipe(this, false));
        if (left != null) line(sign("←"), left);
        if (right != null) line(sign("→"), right);
        ImageView grip = new ImageView(this);
        grip.setImageResource(R.drawable.ic_grip);
        grip.setColorFilter(ink);
        line(grip, "꾹 눌러 끌면 순서 변경");
    }

    /** What a swipe does, or null when it does nothing. */
    static String swipeWords(boolean left, int action) {
        if (action == Store.SWIPE_NONE) return null;
        return (left ? "왼쪽으로" : "오른쪽으로") + " 밀면 " + (action == Store.SWIPE_DELETE ? "삭제" : "수정");
    }

    // ---- the parts of a page ----

    private void heading(String s) {
        TextView t = text(s, 22, ink, true);
        t.setAccessibilityHeading(true);
        content.addView(t, margins(0, 24, 0, 0));
    }

    private TextView line(View sign, String s) {
        sign.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.addView(sign, wrap());
        LinearLayout.LayoutParams p = weight();
        p.setMarginStart(dp(12));
        TextView words = text(s, 16, ink, false);
        l.addView(words, p);
        content.addView(l, margins(0, 16, 0, 0));
        return words;
    }

    private TextView sign(String s) {
        TextView t = text(s, 17, ink, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(24));
        return t;
    }

    private TextView badge(int n) {
        TextView t = text(String.valueOf(n), 12, onAccent, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(24));
        t.setMinHeight(dp(24));
        t.setBackground(round(accent, dp(12), 0, 0));
        return t;
    }

    /** The page that is shown has a longer dot, not only another color. */
    private View dots() {
        LinearLayout d = new LinearLayout(this);
        for (int i = 0; i < PAGES; i++) {
            View dot = new View(this);
            dot.setBackground(round(i == page ? accent : track, dp(4), 0, 0));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(i == page ? 20 : 8), dp(8));
            p.setMarginEnd(dp(8));
            d.addView(dot, p);
        }
        d.setContentDescription(PAGES + "장 중 " + (page + 1) + "장");
        d.setScreenReaderFocusable(true);
        return d;
    }

    /** Where the example of a page is, and on the second page the words about each part of the widget. */
    private FrameLayout example;
    private final TextView[] parts = new TextView[3];

    private void example(View v) {
        example = new FrameLayout(this);
        example.addView(v);
        content.addView(example, match());
    }

    /** Shows what was done to the example. The rest of the page stays, so that a screen reader does not start again. */
    private void refresh() {
        example.removeAllViews();
        example.addView(page == PAGES - 1 ? list() : widget(page == 1));
        if (page == 1) for (int i = 0; i < parts.length; i++) parts[i].setTypeface(tapped == i + 1 ? bold : regular);
        replayTouch();
    }

    private void tap(int part, Runnable action) {
        tapped = part;
        action.run();
        refresh();
    }

    /** The widget, to try. all: every part works and has its number; otherwise only the items work. */
    private View widget(boolean all) {
        LinearLayout w = column();
        w.setBackground(round(ground, dp(20), dp(1), track));
        // The items have the space at the start in them, so that a tick reaches to the edge
        w.setPadding(0, dp(14), dp(14), dp(14));
        LinearLayout top = new LinearLayout(this);
        TextView title = press(text(demo.name() + " ▾", 17, ink, true), 8);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMinHeight(dp(40));
        title.setContentDescription(demo.name() + ", " + getString(R.string.pick_doc));
        top.addView(numbered(title, all ? 1 : 0, Gravity.START), weight());
        View add = disc(R.drawable.ic_add, R.string.add, accent, onAccent);
        top.addView(numbered(add, all ? 2 : 0, Gravity.CENTER_HORIZONTAL), wrap());
        LinearLayout.LayoutParams p = wrap();
        p.setMarginStart(dp(8));
        View edit = disc(editing ? R.drawable.ic_check : R.drawable.ic_edit, editing ? R.string.done : R.string.edit, editing ? accent : track, editing ? onAccent : ink);
        top.addView(numbered(edit, all ? 3 : 0, Gravity.CENTER_HORIZONTAL), p);
        w.addView(top, margins(0, 0, 0, 0));
        ((LinearLayout.LayoutParams) top.getLayoutParams()).setMarginStart(dp(18));
        if (all) {
            title.setOnClickListener(v -> tap(1, demo::next));
            add.setOnClickListener(v -> tap(2, demo::add));
            edit.setOnClickListener(v -> tap(3, () -> editing = !editing));
        } else {
            top.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        for (int i = 0; i < demo.items().length(); i++) w.addView(item(demo.items().optJSONObject(i)), i == 0 ? margins(0, 4, 0, 0) : match());
        return w;
    }

    /** A document as the app shows it, to try the gestures. */
    private View list() {
        RowList rows = new RowList(this, new RowList.Listener() {
            public void change(int i) { edited(); }
            public void delete(int i) { apply("remove", demo.items().optJSONObject(i)); }
            public void move(int from, int to) {
                demo.move(from, to);
                refresh();
            }
        });
        rows.sortable = rows.slidesOut = true;
        rows.setBackground(round(ground, dp(14), 0, 0));
        // Over the rows, which reach into the corners
        rows.setForeground(round(0, dp(14), dp(1), track));
        rows.setClipToOutline(true);
        for (int i = 0; i < demo.items().length(); i++) {
            JSONObject it = demo.items().optJSONObject(i);
            String words = it.optString("text");
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(4), dp(4), dp(4));
            row.setBackgroundColor(ground);
            ImageView handle = icon(R.drawable.ic_grip, "순서 바꾸기, " + words);
            handle.setColorFilter(soft);
            row.addView(handle);
            row.addView(item(it), weight());
            View pencil = icon(R.drawable.ic_edit, "수정, " + words), trash = icon(R.drawable.ic_trash, "삭제, " + words);
            pencil.setOnClickListener(v -> edited());
            trash.setOnClickListener(v -> apply("remove", it));
            if (Store.showsEdit(this)) row.addView(pencil);
            if (Store.showsDelete(this)) row.addView(trash);
            rows.addRow(row, handle);
        }
        return rows;
    }

    private void edited() {
        toast((page == PAGES - 1 ? "문서" : "홈 화면") + "에서는 '항목 수정' 창이 열려요");
    }

    private void apply(String op, JSONObject it) {
        demo.apply(op, it.optLong("id"));
        refresh();
    }

    private View numbered(View part, int number, int gravity) {
        LinearLayout c = column();
        c.setGravity(gravity);
        c.addView(part);
        if (number > 0) {
            LinearLayout.LayoutParams p = wrap();
            p.topMargin = dp(4);
            c.addView(badge(number), p);
        }
        return c;
    }

    private ImageView disc(int icon, int description, int fill, int color) {
        ImageView v = press(new ImageView(this), 20, color);
        v.setImageResource(icon);
        v.setContentDescription(getString(description));
        v.setColorFilter(color);
        v.setPadding(dp(9), dp(9), dp(9), dp(9));
        v.setBackground(round(fill, dp(20), 0, 0));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return v;
    }

    /** An item: its box ticks it and its words change it, as in the widget and in a document. In the widget in edit mode it has a trash button instead of its box, and buttons to move it. */
    private View item(JSONObject it) {
        String s = it.optString("text");
        boolean on = it.optBoolean("check");
        LinearLayout l = new LinearLayout(this);
        boolean widget = page < PAGES - 1;
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(44));
        TextView words = text(s, widget ? 15 : 16, ink, false);
        LinearLayout.LayoutParams p = weight();
        if (editing) {
            l.setPadding(dp(18), 0, 0, 0);
            p.setMarginStart(dp(10));
            l.addView(control(R.drawable.ic_trash, "삭제, " + s, "remove", it, true));
        } else {
            ImageView b = new ImageView(this);
            b.setPadding(dp(3), dp(3), dp(3), dp(3));
            b.setBackground(on ? round(accent, dp(5), 0, 0) : round(0, dp(5), dp(2), soft));
            if (on) {
                b.setImageResource(R.drawable.ic_check);
                b.setColorFilter(onAccent);
            }
            // As high as the item, with the space around the box
            FrameLayout tick = press(new FrameLayout(this), 8);
            tick.setPadding(dp(widget ? 18 : 12), 0, dp(10), 0);
            tick.addView(b, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER_VERTICAL));
            tick.setContentDescription(s + ", " + (on ? "체크됨" : "체크 안 됨"));
            tick.setOnClickListener(v -> apply("toggle", it));
            l.addView(tick, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
            press(words, 8);
            words.setGravity(Gravity.CENTER_VERTICAL);
            words.setMinHeight(dp(44));
            words.setContentDescription("수정, " + s);
            words.setOnClickListener(v -> {
                if (widget) edited();
                else toast("문서에서는 글자를 그 자리에서 고칠 수 있어요");
            });
        }
        l.addView(words, p);
        if (editing) {
            JSONArray items = demo.items();
            l.addView(control(R.drawable.ic_up, "위로, " + s, "up", it, it != items.opt(0)));
            View down = control(R.drawable.ic_down, "아래로, " + s, "down", it, it != items.opt(items.length() - 1));
            ((LinearLayout.LayoutParams) down.getLayoutParams()).setMarginStart(dp(6));
            l.addView(down);
        }
        return l;
    }

    /** A button of an item of the widget in edit mode. */
    private View control(int icon, String description, String op, JSONObject it, boolean can) {
        ImageView v = press(new ImageView(this), 10);
        v.setImageResource(icon);
        v.setColorFilter(ink);
        v.setImageAlpha(can ? 255 : 70);
        v.setEnabled(can);
        v.setPadding(dp(7), dp(7), dp(7), dp(7));
        v.setBackground(round(track, dp(10), 0, 0));
        v.setContentDescription(description);
        v.setOnClickListener(x -> apply(op, it));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        return v;
    }
}
