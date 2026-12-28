package com.checkmemo.widget;

import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;

/** The three pages that a new user sees first. The settings open them again; then nothing is made at the end. */
public class GuideActivity extends ScreenActivity {

    static final String EXTRA_AGAIN = "again";
    private static final String PAGE = "page";
    private static final int PAGES = 3;

    private int page;
    /** When the page was turned last. */
    private long turned;
    private GestureDetector swipe;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) page = state.getInt(PAGE);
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
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        // A swipe that began on a button must not press it too
        if (swipe.onTouchEvent(e)) e.setAction(MotionEvent.ACTION_CANCEL);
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
        toTop();
        show();
        content.setTranslationX(dp(24) * by);
        content.setAlpha(0);
        content.animate().translationX(0).alpha(1).setDuration(150);
        return true;
    }

    private void leave() {
        Store.setGuideSeen(this);
        finish();
    }

    private void start() {
        // A second tap may still arrive while the screen closes
        if (isFinishing()) return;
        long[] id = {-1};
        Store.edit(this, s -> (id[0] = Templates.start(s, LocalDate.now(), System.currentTimeMillis())) >= 0);
        if (id[0] < 0) {
            toast("문서를 더 만들 수 없어요");
            return;
        }
        MemoWidget.updateAll(this);
        startActivity(new Intent(this, DocActivity.class).putExtra(MemoWidget.EXTRA_DOC, id[0]));
        leave();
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
        if (last && !again) bottom.addView(bigButton("기능 예시로 시작", v -> start()), margins(0, 0, 0, 8));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(dots(), wrap());
        row.addView(text("", 16, ink, false), weight());
        TextView next = button(!last ? "다음" : again ? "완료" : "그냥 시작", ink);
        next.setOnClickListener(v -> {
            // The second tap of a double tap on the page before must not close the last one unseen
            if (!turn(1) && SystemClock.uptimeMillis() - turned > ViewConfiguration.getDoubleTapTimeout()) leave();
        });
        row.addView(next, wrap());
        bottom.addView(row, match());
        setScreen(bar(null, text("", 16, ink, false), skip), content, bottom);
    }

    private void first() {
        content.addView(widget(false), match());
        heading("홈 화면에서 바로 체크하세요");
        content.addView(text("앱을 열지 않아도 위젯에서 항목을 누르면 체크돼요.", 16, soft, false), margins(0, 8, 0, 0));
    }

    private void second() {
        content.addView(widget(true), match());
        heading("위젯에서 모두 가능해요");
        line(badge(1), "제목: 다른 문서로 바꾸거나 새로 만들어요");
        line(badge(2), "＋: 메모나 체크 항목을 추가해요");
        line(badge(3), "연필: 수정, 삭제, 되돌리기와 위젯 설정이 있어요");
    }

    private void third() {
        heading("앱에서는 밀고 끌어서 정리해요");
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

    private void line(View sign, String s) {
        sign.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.addView(sign, wrap());
        LinearLayout.LayoutParams p = weight();
        p.setMarginStart(dp(12));
        l.addView(text(s, 16, ink, false), p);
        content.addView(l, margins(0, 16, 0, 0));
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

    /** A picture of the widget. numbers: with one under each part that the page explains. */
    private View widget(boolean numbers) {
        LinearLayout w = column();
        w.setBackground(round(ground, dp(20), dp(1), track));
        w.setPadding(dp(18), dp(14), dp(14), dp(14));
        LinearLayout top = new LinearLayout(this);
        TextView title = text("장보기 ▾", 17, ink, true);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMinHeight(dp(40));
        top.addView(numbered(title, numbers ? 1 : 0, Gravity.START), weight());
        top.addView(numbered(disc(R.drawable.ic_add, accent, onAccent), numbers ? 2 : 0, Gravity.CENTER_HORIZONTAL), wrap());
        LinearLayout.LayoutParams p = wrap();
        p.setMarginStart(dp(8));
        top.addView(numbered(disc(R.drawable.ic_edit, track, ink), numbers ? 3 : 0, Gravity.CENTER_HORIZONTAL), p);
        w.addView(top, match());
        w.addView(item("우유", true), margins(0, 4, 0, 0));
        w.addView(item("달걀", false), match());
        w.addView(item("빵", false), match());

        for (int i = 0; i < w.getChildCount(); i++) w.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        w.setContentDescription("위젯 예시. 장보기 문서에 우유, 달걀, 빵이 있고 우유가 체크되어 있어요");
        w.setScreenReaderFocusable(true);
        return w;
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

    private ImageView disc(int icon, int fill, int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(icon);
        v.setColorFilter(color);
        v.setPadding(dp(9), dp(9), dp(9), dp(9));
        v.setBackground(round(fill, dp(20), 0, 0));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return v;
    }

    private View item(String s, boolean on) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(44));
        ImageView b = new ImageView(this);
        b.setPadding(dp(3), dp(3), dp(3), dp(3));
        b.setBackground(on ? round(accent, dp(5), 0, 0) : round(0, dp(5), dp(2), soft));
        if (on) {
            b.setImageResource(R.drawable.ic_check);
            b.setColorFilter(onAccent);
        }
        l.addView(b, new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(dp(10));
        l.addView(text(s, 15, ink, false), p);
        return l;
    }
}
