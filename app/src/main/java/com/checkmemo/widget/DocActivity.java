package com.checkmemo.widget;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;

/**
 * One document in the app. A tap on the words changes them in place, the pencil opens the input window,
 * and holding a row moves it. The name at the top is changed in place too.
 */
public class DocActivity extends ScreenActivity {

    /** Stands for the name of the document where the id of an item is typed in. */
    private static final long NAME = -2;

    private long docId, typingId = -1;
    private EditText typing;
    private boolean strike;
    private int dayStyle;

    @Override
    void redraw() {
        // Data that changes meanwhile, such as by a sync, does not take away what is being typed
        if (typing == null) super.redraw();
    }

    @Override
    protected void onPause() {
        stopTyping();
        super.onPause();
    }

    @Override
    void show() {
        docId = getIntent().getLongExtra(MemoWidget.EXTRA_DOC, -1);
        JSONObject doc = State.doc(Store.load(this), docId);
        if (doc == null) {
            finish();
            return;
        }
        LinearLayout undo = new LinearLayout(this);
        undo.addView(undoButton(R.drawable.ic_undo, R.string.undo, "undo", State.canUndo(doc)));
        undo.addView(undoButton(R.drawable.ic_redo, R.string.redo, "redo", State.canRedo(doc)));
        View more = icon(R.drawable.ic_more, "문서 관리");
        more.setOnClickListener(v -> popup(v, new String[]{"템플릿으로 저장"}, new int[]{R.drawable.ic_template}, new Runnable[]{() -> {
            stopTyping();
            JSONObject now = State.doc(Store.load(this), docId);
            if (now != null) saveTemplate(now);
        }}));
        undo.addView(more);
        View back = icon(R.drawable.ic_back, "뒤로");
        back.setOnClickListener(v -> finish());

        JSONArray items = State.items(doc);
        RowList rows = new RowList(this, new RowList.Listener() {
            public void change(int i) { input(items.optJSONObject(i).optLong("id")); }
            public void delete(int i) { run("remove", items.optJSONObject(i).optLong("id")); }
            public void move(int from, int to) {
                stopTyping();
                long id = items.optJSONObject(from).optLong("id");
                if (Store.edit(DocActivity.this, s -> State.moveTo(s, docId, id, to, System.currentTimeMillis()))) MemoWidget.updateAll(DocActivity.this);
            }
        });
        rows.sortable = rows.slidesOut = true;
        dayStyle = Looks.day(Store.looks(this));
        strike = Store.look(this, 0).optBoolean("strike");
        for (int i = 0; i < items.length(); i++) addRow(rows, items.optJSONObject(i));
        View list = rows;
        if (items.length() == 0) {
            TextView empty = text(getString(R.string.empty), 15, soft, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(48), 0, dp(24));
            list = empty;
        }
        setScreen(bar(back, name(doc.optString("name")), undo), withAddRow(list, items.length() > 0, "항목 추가", v -> input(-1)), null);
        if (typing != null) {
            typing.requestFocus();
            typing.setSelection(typing.getText().length());
            typing.post(() -> {
                WindowInsetsController c = getWindow().getInsetsController();
                if (c != null) c.show(WindowInsets.Type.ime());
            });
        }
    }

    private View undoButton(int drawable, int description, String op, boolean can) {
        ImageView v = icon(drawable, getString(description));
        v.setEnabled(can);
        v.setImageAlpha(can ? 255 : 70);
        v.setOnClickListener(x -> run(op, 0));
        return v;
    }

    private View name(String name) {
        if (typingId == NAME) {
            typing = typingField(name, 22);
            typing.setTypeface(bold);
            typing.setMaxLines(1);
            typing.setFilters(new InputFilter[]{new InputFilter.LengthFilter(DocPickActivity.NAME_MAX)});
            return typing;
        }
        TextView n = title(name);
        n.setMinHeight(dp(48));
        n.setGravity(Gravity.CENTER_VERTICAL);
        n.setContentDescription(name + ", 이름 변경");
        Drawable pencil = getDrawable(R.drawable.ic_edit).mutate();
        pencil.setTint(soft);
        pencil.setAlpha(140);
        pencil.setBounds(0, 0, dp(16), dp(16));
        n.setCompoundDrawablesRelative(null, null, pencil, null);
        n.setCompoundDrawablePadding(dp(8));
        n.setOnClickListener(v -> type(NAME));
        press(n, 8);
        // Only as wide as the name, so that the pencil stands next to it
        LinearLayout side = new LinearLayout(this);
        side.addView(n, wrap());
        return side;
    }

    private void addRow(RowList rows, JSONObject it) {
        long id = it.optLong("id");
        String words = it.optString("text");
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        row.setBackgroundColor(ground);
        ImageView handle = control(R.drawable.ic_grip, "순서 바꾸기, " + words);
        handle.setColorFilter(soft);
        handle.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(44)));
        row.addView(handle);

        LocalDate due = DDay.due(it), today = LocalDate.now();
        String day = due == null ? null : DDay.label(due, today, DDay.style(DDay.low(it), dayStyle, false));
        String other = due == null ? null : DDay.label(due, today, DDay.style(DDay.low(it), dayStyle, true));
        boolean below = day != null && DDay.low(it);
        boolean check = State.isCheck(it), on = it.optBoolean("check");
        if (check) {
            String word = State.word(it, on);
            TextView mark = tag(word != null ? word : on ? "✓" : " ", on);
            if (word == null && !on) mark.setBackground(round(ground, dp(6), dp(2), soft));
            mark.setMinWidth(dp(word != null ? 44 : 26));
            // The box is small, but the place to touch it is not
            FrameLayout touch = new FrameLayout(this);
            touch.setMinimumWidth(dp(44));
            touch.setMinimumHeight(dp(44));
            touch.addView(mark, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            touch.setContentDescription(words + ", " + (word != null ? word : on ? "체크됨" : "체크 안 됨"));
            touch.setOnClickListener(v -> run("toggle", id));
            row.addView(press(touch, 10), end(word != null ? 10 : 4));
        } else if (day != null && !below) {
            row.addView(peek(tag(day, today.equals(due)), tag(other, today.equals(due)), words, Gravity.CENTER), end(10));
        }
        LinearLayout middle = column();
        row.addView(middle, weight());
        if (id == typingId) {
            typing = typingField(words, 16);
            middle.addView(typing, match());
        } else {
            TextView text = text(words, 16, on ? soft : ink, false);
            if (on && strike) text.setText(MemoWidget.struck(words));
            text.setMinHeight(dp(44));
            // Close to the date below it, and both keep their room for a touch
            text.setGravity(below ? Gravity.BOTTOM : Gravity.CENTER_VERTICAL);
            text.setOnClickListener(v -> type(id));
            press(text, 8);
            middle.addView(text, match());
        }
        if (below) {
            int color = today.equals(due) ? ink : soft;
            middle.addView(peek(text(day, 13, color, true), text(other, 13, color, true), words, Gravity.START | Gravity.TOP), wrap());
        }
        else if (check && day != null) row.addView(peek(text(day, 15, soft, true), text(other, 15, soft, true), words, Gravity.CENTER), end(2));

        ImageView pencil = control(R.drawable.ic_edit, "수정, " + words), delete = control(R.drawable.ic_trash, "삭제, " + words);
        pencil.setOnClickListener(v -> input(id));
        delete.setOnClickListener(v -> run("remove", id));
        if (Store.showsEdit(this)) row.addView(pencil);
        if (Store.showsDelete(this)) row.addView(delete);
        rows.addRow(row, handle);
    }

    // ---- typing in a row, or in the name ----

    private EditText typingField(String words, float sp) {
        EditText e = new EditText(this);
        e.setText(words);
        e.setTextSize(sp);
        e.setTextColor(ink);
        e.setBackground(null);
        e.setPadding(0, 0, 0, 0);
        e.setMinHeight(dp(44));
        e.setGravity(Gravity.CENTER_VERTICAL);
        // Long words wrap, and the enter key still means done
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setHorizontallyScrolling(false);
        e.setMaxLines(6);
        e.setOnEditorActionListener((v, action, event) -> {
            stopTyping();
            return true;
        });
        return e;
    }

    private void type(long id) {
        stopTyping();
        typingId = id;
        super.redraw();
    }

    /** Saves what was typed. Empty words change nothing. */
    private void stopTyping() {
        if (typing == null) return;
        String words = typing.getText().toString();
        long id = typingId;
        typing.clearFocus();
        typing = null;
        typingId = -1;
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) c.hide(WindowInsets.Type.ime());
        long now = System.currentTimeMillis();
        if (Store.edit(this, s -> id == NAME ? State.renameDoc(s, docId, words, now) : State.reword(s, docId, id, words, now))) MemoWidget.updateAll(this);
        super.redraw();
    }

    // ---- small views and actions ----

    private TextView tag(String s, boolean strong) {
        TextView t = text(s, 12, strong ? onAccent : ink, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(26));
        t.setPadding(dp(7), 0, dp(7), 0);
        t.setBackground(round(strong ? accent : track, dp(8), 0, 0));
        return t;
    }

    /** The days that are left, or the date. A tap shows the other in its place for a moment, as in the widget. */
    private View peek(TextView days, TextView date, String words, int gravity) {
        FrameLayout both = new FrameLayout(this), touch = new FrameLayout(this);
        // One background that stays, while the words on it fade
        both.setBackground(days.getBackground());
        for (TextView t : new TextView[]{days, date}) {
            t.setBackground(null);
            font(t).measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            // Its own width, also while the background around it is still narrower
            both.addView(t, new FrameLayout.LayoutParams(t.getMeasuredWidth(), FrameLayout.LayoutParams.WRAP_CONTENT, gravity));
        }
        date.setAlpha(0);
        date.setVisibility(View.GONE);
        touch.setMinimumWidth(dp(44));
        touch.setMinimumHeight(dp(44));
        touch.addView(both, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, gravity));
        touch.setContentDescription(words + ", " + days.getText());
        Runnable back = () -> fade(touch, days, date, words, false);
        touch.setOnClickListener(v -> {
            touch.removeCallbacks(back);
            boolean show = !touch.isActivated();
            fade(touch, days, date, words, show);
            if (show) touch.postDelayed(back, Peek.SHOW_MS);
        });
        return press(touch, 10);
    }

    /** show: from the days to the date; otherwise back. */
    private void fade(View touch, TextView days, TextView date, String words, boolean show) {
        touch.setActivated(show);
        touch.setContentDescription(words + ", " + (show ? date : days).getText());
        date.setVisibility(View.VISIBLE);
        days.animate().alpha(show ? 0 : 1).setDuration(ms(Peek.FADE_MS));
        // The background, and with it the words beside it, goes along to the other width
        View both = (View) date.getParent();
        int from = both.getWidth(), to = (show ? date : days).getLayoutParams().width;
        date.animate().alpha(show ? 1 : 0).setDuration(ms(Peek.FADE_MS)).withEndAction(show ? null : () -> date.setVisibility(View.GONE))
                .setUpdateListener(a -> {
                    both.getLayoutParams().width = Math.round(from + (to - from) * a.getAnimatedFraction());
                    both.requestLayout();
                });
    }

    private LinearLayout.LayoutParams end(int gap) {
        LinearLayout.LayoutParams p = wrap();
        p.setMarginEnd(dp(gap));
        return p;
    }

    private ImageView control(int drawable, String description) {
        ImageView v = icon(drawable, description);
        v.setPadding(dp(11), dp(11), dp(11), dp(11));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
        p.setMarginStart(dp(4));
        v.setLayoutParams(p);
        return v;
    }

    private void run(String op, long id) {
        stopTyping();
        if (Store.edit(this, s -> State.apply(s, docId, op, id, System.currentTimeMillis()))) MemoWidget.updateAll(this);
    }

    private void input(long id) {
        stopTyping();
        startActivity(new Intent(this, AddActivity.class).putExtra(MemoWidget.EXTRA_DOC, docId).putExtra(AddActivity.EXTRA_EDIT_ID, id));
    }
}
