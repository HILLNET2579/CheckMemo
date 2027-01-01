package com.checkmemo.widget;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.StateSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The input window of +, and of a tap on the words of an item.
 * Below the words, one group of choices: plain memo, check box, the ready-made pair of words, the saved pairs, custom.
 * Custom has fields for the words shown when checked and unchecked.
 */
public class AddActivity extends MemoActivity {

    static final String EXTRA_EDIT_ID = "edit_id";

    private static final int KIND_MEMO = 0, KIND_CHECK = 1;
    private static final int STYLE_BOX = 0, STYLE_BASE = 1, STYLE_CUSTOM = 2;

    private int kind, style;
    /** With STYLE_CUSTOM: whether the words are typed, and not those of a saved pair. */
    private boolean typing;
    private long editId = -1, docId;

    private TextView contentError;
    private LocalDate due;
    private boolean autoDelete, low;
    /** What was set when the calendar opened, for when it is cancelled. */
    private LocalDate oldDue;
    private boolean oldAuto;
    /** The days of the month that is shown, each with its date as its tag. */
    private final List<TextView> cells = new ArrayList<>();
    private TextView dayRow, high, below;
    private View placeSection;
    private CheckBox auto;
    private ScrollView form;
    /** What the window shows: the form, or the calendar in its place while a month is set. */
    private LinearLayout window, calendar;
    private View buttons;
    private YearMonth month;
    private EditText content, onField, offField;
    private String baseOn, baseOff;
    private View customSection;

    /** The choices; each has as its tag its pair of words, or its style, or -1 for a plain memo. */
    private Wrap kinds;
    private TextView kindsLabel, pairsDelete, pairsUndo, pairError;
    private boolean removing;
    /** The pairs removed since the window opened, the last one at the end. */
    private final List<Removed> removed = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        JSONObject s = Store.load(this);

        docId = getIntent().getLongExtra(MemoWidget.EXTRA_DOC, -1);
        editId = getIntent().getLongExtra(EXTRA_EDIT_ID, -1);
        JSONObject doc = State.docOrFirst(s, docId);
        JSONObject item = editId >= 0 ? State.find(doc, editId) : null;
        if (editId >= 0 && item == null) {
            finish();
            return;
        }

        kind = Store.lastKind(this) == KIND_CHECK ? KIND_CHECK : KIND_MEMO;
        style = clampStyle(Store.lastStyle(this));
        JSONObject l = Store.looks(this);
        baseOn = Looks.base(l, true);
        baseOff = Looks.base(l, false);
        String onText = "", offText = "";
        if (item != null) {
            kind = State.isCheck(item) ? KIND_CHECK : KIND_MEMO;
            String on = State.word(item, true), off = State.word(item, false);
            if (on == null && off == null) style = STYLE_BOX;
            else if (baseOn.equals(on) && baseOff.equals(off)) style = STYLE_BASE;
            else {
                style = STYLE_CUSTOM;
                onText = on == null ? "" : on;
                offText = off == null ? "" : off;
            }
            if (kind == KIND_MEMO) style = clampStyle(Store.lastStyle(this));
        }

        // The name that was used last is chosen again; other words are not filled in
        if (onText.isEmpty() && offText.isEmpty() && Looks.saved(l, Looks.lastWord(l, true), Looks.lastWord(l, false))) {
            onText = Looks.lastWord(l, true);
            offText = Looks.lastWord(l, false);
        }

        typing = !Looks.saved(l, onText, offText);

        if (state != null) {
            kind = state.getInt("kind");
            style = state.getInt("style");
            removing = state.getBoolean("removing");
            typing = state.getBoolean("typing");
            removed.addAll(Removed.from(state));
        }

        window = panel();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);

        TextView title = text(item == null ? "새 항목" : "항목 수정", 18, ink, true);
        panel.addView(title, wrap());

        panel.addView(label("내용"), margins(0, 14, 0, 4));
        content = field("새 항목을 입력하세요", 0);
        content.setText(item == null ? "" : item.optString("text"));
        content.setSelection(content.getText().length());
        // With an id, the system keeps what is typed when the window is made again
        content.setId(R.id.text);
        content.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { contentError.setVisibility(View.GONE); }
            public void afterTextChanged(Editable e) {}
        });
        panel.addView(content, match());
        contentError = text("내용을 입력하세요", 12, error, false);
        contentError.setVisibility(View.GONE);
        panel.addView(contentError, margins(2, 4, 0, 0));

        // kind
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(dp(44));
        kindsLabel = label("");
        bar.addView(kindsLabel, weight());
        pairsDelete = small("", () -> {
            int at = chosenPair();
            if (at >= 0) {
                removePair(at);
                return;
            }
            removing = !removing;
            showKinds();
        });
        bar.addView(pairsDelete, wrap());
        panel.addView(bar, margins(0, 4, 0, 0));
        kinds = new Wrap(this, dp(8));
        panel.addView(kinds, match());
        pairsUndo = line("되돌리기", this::undoRemove);
        panel.addView(pairsUndo, wrap());

        // custom words
        LinearLayout custom = new LinearLayout(this);
        custom.setOrientation(LinearLayout.VERTICAL);
        LinearLayout fields = new LinearLayout(this);
        onField = field("확정", Looks.WORD_MAX);
        offField = field("미정", Looks.WORD_MAX);
        onField.setText(onText);
        offField.setText(offText);
        onField.setId(R.id.box);
        offField.setId(R.id.tag);
        TextWatcher typed = new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) {
                pairError.setVisibility(View.GONE);
            }
        };
        onField.addTextChangedListener(typed);
        offField.addTextChangedListener(typed);
        fields.addView(column("체크 시", onField, "예: 완료, 있음, O"), weight());
        fields.addView(column("해제 시", offField, "예: 미완, 없음, X"), weightGap());
        custom.addView(fields, match());
        TextView keep = line("＋ 이 이름 저장", this::savePair);
        keep.setContentDescription("이 이름 저장");
        if (!Store.savesNames(this)) custom.addView(keep, wrap());
        pairError = text("두 이름을 모두 입력하세요", 12, error, false);
        pairError.setVisibility(View.GONE);
        custom.addView(pairError, margins(2, 0, 0, 0));
        customSection = custom;
        panel.addView(custom, match());

        // target date
        if (item != null) {
            due = DDay.due(item);
            autoDelete = item.optBoolean("autoDelete");
            low = DDay.low(item);
        }
        if (state != null) {
            due = (LocalDate) state.getSerializable("due");
            autoDelete = state.getBoolean("autoDelete");
            low = state.getBoolean("low");
            month = (YearMonth) state.getSerializable("month");
            oldDue = (LocalDate) state.getSerializable("oldDue");
            oldAuto = state.getBoolean("oldAuto");
        }
        // Quiet words and not a box, so that it does not look like a second field to fill in
        dayRow = button("", soft);
        dayRow.setTextSize(14);
        dayRow.setGravity(Gravity.CENTER_VERTICAL);
        dayRow.setPadding(dp(8), 0, dp(8), 0);
        dayRow.setOnClickListener(x -> {
            oldDue = due;
            oldAuto = autoDelete;
            // Today is chosen at first, so that the deletion below the calendar can be set at once
            if (due == null) due = LocalDate.now();
            refresh();
            showCalendar(YearMonth.from(due));
        });
        // Only as wide as its words; they stay in line with the rest, and the touch shows a little around them
        LinearLayout.LayoutParams narrow = wrap();
        narrow.setMargins(-dp(8), dp(8), 0, 0);
        panel.setClipToPadding(false);
        panel.addView(dayRow, narrow);

        // Where the date stands; only shown once there is one
        LinearLayout more = new LinearLayout(this);
        more.setOrientation(LinearLayout.VERTICAL);
        more.addView(label("날짜 자리"), margins(0, 6, 0, 6));
        LinearLayout places = new LinearLayout(this);
        places.setBaselineAligned(false);
        // As high as the check styles above
        high = choice("", 13);
        below = choice("", 13);
        for (TextView v : new TextView[]{high, below}) {
            v.setMaxLines(3);
            v.setOnClickListener(x -> { low = v == below; refresh(); });
            LinearLayout.LayoutParams p = v == high ? weight() : weightGap();
            p.height = ViewGroup.LayoutParams.MATCH_PARENT;
            places.addView(v, p);
        }
        more.addView(places, match());
        placeSection = more;
        panel.addView(more, match());

        // Stands below the calendar
        auto = new CheckBox(this);
        auto.setText("목표일 다음 날 자동 삭제");
        auto.setTextColor(ink);
        auto.setBackground(null);
        auto.setMinHeight(dp(44));
        press(auto, 8);
        auto.setButtonTintList(ColorStateList.valueOf(accent));
        auto.setOnClickListener(x -> {
            if (noMotion()) auto.jumpDrawablesToCurrentState();
            autoDelete = auto.isChecked();
            keepPast();
            refresh();
        });

        // cancel | add
        LinearLayout buttons = new LinearLayout(this);
        this.buttons = buttons;
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        TextView cancel = button("취소", soft);
        TextView ok = button(item == null ? "추가" : "저장", ink);
        cancel.setOnClickListener(x -> finish());
        ok.setOnClickListener(x -> save());
        buttons.addView(cancel, wrap());
        buttons.addView(ok, wrap());

        // The buttons stay in sight above the keyboard, and the rest scrolls
        ScrollView scroll = new ScrollView(this);
        form = scroll;
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // The scroll view cuts off what is outside it, so it is wider than the words by the room for the touch on the date
        panel.setPadding(dp(8), 0, dp(8), 0);
        window.setClipToPadding(false);
        LinearLayout.LayoutParams wide = margins(-8, 0, -8, 0);
        wide.weight = 1;
        window.addView(scroll, wide);
        window.addView(buttons, margins(0, 14, 0, 0));
        setContentView(window);
        showKinds();
        content.requestFocus();
        if (month != null) showCalendar(month);
    }

    @Override
    RippleDrawable ripple(ColorStateList color, Drawable shape) {
        return new Fill(noMotion() ? ColorStateList.valueOf(0) : color, shape);
    }

    /** The system draws a ripple only with the GPU, which this window does without (see the manifest). This fills the shape instead. */
    private static final class Fill extends RippleDrawable {
        private boolean pressed;

        Fill(ColorStateList color, Drawable shape) {
            super(color, null, shape);
        }

        @Override
        public void setColor(ColorStateList color) {
            super.setColor(color);
            findDrawableByLayerId(android.R.id.mask).setTintList(color);
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean was = pressed;
            pressed = StateSet.stateSetMatches(new int[]{android.R.attr.state_enabled, android.R.attr.state_pressed}, state);
            if (pressed != was) invalidateSelf();
            return super.onStateChange(state) || pressed != was;
        }

        @Override
        public void draw(Canvas canvas) {
            if (pressed) findDrawableByLayerId(android.R.id.mask).draw(canvas);
        }
    }

    // shortcut: only called while targetSdk is below 36, then an OnBackInvokedCallback has to take its place
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (month != null) cancelCalendar();
        else super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("kind", kind);
        out.putInt("style", style);
        out.putBoolean("typing", typing);
        out.putSerializable("due", due);
        out.putBoolean("autoDelete", autoDelete);
        out.putBoolean("low", low);
        out.putSerializable("month", month);
        out.putSerializable("oldDue", oldDue);
        out.putBoolean("oldAuto", oldAuto);
        out.putBoolean("removing", removing);
        Removed.keep(out, removed);
    }

    private void refresh() {
        String on = onField.getText().toString(), off = offField.getText().toString();
        for (int i = 0; i < kinds.getChildCount(); i++) {
            TextView v = (TextView) kinds.getChildAt(i);
            boolean chosen;
            if (v.getTag() instanceof JSONObject) {
                JSONObject p = (JSONObject) v.getTag();
                chosen = kind == KIND_CHECK && style == STYLE_CUSTOM && !typing && p.optString("on").equals(on) && p.optString("off").equals(off);
            } else {
                int its = (Integer) v.getTag();
                chosen = its < 0 ? kind == KIND_MEMO : kind == KIND_CHECK && style == its && (its != STYLE_CUSTOM || typing);
            }
            paintChoice(v, chosen && !removing, false);
        }
        boolean custom = kind == KIND_CHECK && style == STYLE_CUSTOM && typing;
        customSection.setVisibility(custom ? View.VISIBLE : View.GONE);
        // Deletes the chosen name, or with custom lets one be picked
        boolean one = chosenPair() >= 0;
        pairsDelete.setVisibility(one || custom && Looks.words(Store.looks(this)).length() > 0 ? View.VISIBLE : View.GONE);
        pairsDelete.setContentDescription(one ? on + "/" + off + " 삭제" : null);
        String day = due == null ? "" : left(due);
        String date = due == null ? "" : "날짜 " + DDay.label(due, LocalDate.now(), DDay.DATE) + " (" + day + ")" + (autoDelete ? " · 다음 날 삭제" : "");
        dayRow.setText(due == null ? "＋ 날짜 추가" : date + "  ›");
        dayRow.setContentDescription(due == null ? "날짜 추가" : date + ", 바꾸기");
        placeSection.setVisibility(due == null ? View.GONE : View.VISIBLE);
        if (due != null) {
            // The box of a check item is before its words, so the days stand after them
            high.setText((kind == KIND_CHECK ? "글자 뒤" : "글자 앞") + " (" + day + ")");
            below.setText("글자 아래 (" + DDay.label(due, LocalDate.now(), DDay.DATE) + ")");
            paintChoice(high, !low, false);
            paintChoice(below, low, false);
        }
        auto.setChecked(autoDelete);
    }

    // ---- the saved pairs of words ----

    /** Puts the choices there; while removing, only the saved pairs. */
    private void showKinds() {
        JSONArray words = Looks.words(Store.looks(this));
        if (words.length() == 0) removing = false;
        kindsLabel.setText(removing ? "지울 이름을 고르세요" : "종류");
        pairsDelete.setText(removing ? "완료" : "이름 삭제");
        pairsUndo.setVisibility(removed.isEmpty() ? View.GONE : View.VISIBLE);
        kinds.removeAllViews();
        if (!removing) {
            addKind("일반 메모", null, -1);
            addKind("체크 ☐/☑", "체크 항목", STYLE_BOX);
            // A long pair breaks after the slash
            addKind(baseOn + "/\u200B" + baseOff, "체크 항목, " + baseOn + "/" + baseOff, STYLE_BASE);
        }
        for (int i = 0; i < words.length(); i++) {
            JSONObject p = words.optJSONObject(i);
            if (p == null) continue;
            int at = i;
            String on = p.optString("on"), off = p.optString("off");
            TextView v = chip(on + "/\u200B" + off, removing);
            v.setContentDescription(removing ? on + "/" + off + " 삭제" : "체크 항목, " + on + "/" + off);
            v.setTag(p);
            v.setOnClickListener(x -> {
                if (removing) {
                    removePair(at);
                    return;
                }
                setWords(on, off);
                choose(STYLE_CUSTOM, false);
            });
            kinds.addView(v);
        }
        if (!removing) addKind("커스텀", "체크 항목, 커스텀", STYLE_CUSTOM);
        refresh();
    }

    private void addKind(String name, String description, int its) {
        TextView v = chip(name, false);
        v.setContentDescription(description);
        v.setTag(its);
        v.setOnClickListener(x -> choose(its, its == STYLE_CUSTOM));
        kinds.addView(v);
    }

    /** its: a style, or -1 for a plain memo. */
    private void choose(int its, boolean typed) {
        // The fields start empty, and not with the name that was chosen before
        if (typed && !typing && Looks.saved(Store.looks(this), words(onField), words(offField))) setWords("", "");
        kind = its < 0 ? KIND_MEMO : KIND_CHECK;
        if (its >= 0) style = its;
        typing = typed;
        refresh();
    }

    /** The place of the saved pair that is chosen, or -1. */
    private int chosenPair() {
        if (kind != KIND_CHECK || style != STYLE_CUSTOM || typing) return -1;
        JSONArray all = Looks.words(Store.looks(this));
        for (int i = 0; i < all.length(); i++) {
            JSONObject p = all.optJSONObject(i);
            if (p != null && p.optString("on").equals(words(onField)) && p.optString("off").equals(words(offField))) return i;
        }
        return -1;
    }

    private static String words(EditText field) {
        return field.getText().toString();
    }

    private void setWords(String on, String off) {
        onField.setText(on);
        offField.setText(off);
    }

    private void removePair(int at) {
        JSONObject[] gone = {null};
        Store.editLooks(this, l -> (gone[0] = Looks.removeWords(l, at)) != null);
        if (gone[0] != null) {
            removed.add(new Removed(at, gone[0]));
            if (!typing && gone[0].optString("on").equals(words(onField)) && gone[0].optString("off").equals(words(offField))) {
                // The chosen name is gone: an item that has it keeps its words, and a new one starts over
                boolean chosen = kind == KIND_CHECK && style == STYLE_CUSTOM;
                if (editId < 0) {
                    setWords("", "");
                    if (chosen) kind = KIND_MEMO;
                } else if (chosen) {
                    typing = true;
                }
            }
        }
        removing = false;
        showKinds();
    }

    private void undoRemove() {
        Removed last = removed.get(removed.size() - 1);
        Looks.Added[] result = {null};
        Store.editLooks(this, l -> (result[0] = Looks.putBack(l, last.at, last.what)) == Looks.Added.YES);
        if (result[0] == Looks.Added.FULL) toast("이름을 더 저장할 수 없어요");
        else removed.remove(last);
        if (typing && Looks.saved(Store.looks(this), words(onField), words(offField))) typing = false;
        showKinds();
    }

    private void savePair() {
        Looks.Added[] result = {null};
        Store.editLooks(this, l -> (result[0] = Looks.addWords(l, onField.getText().toString(), offField.getText().toString())) == Looks.Added.YES);
        // The new pair is the chosen one now
        if (result[0] == Looks.Added.YES) {
            onField.setText(onField.getText().toString().trim());
            offField.setText(offField.getText().toString().trim());
            typing = removing = false;
        }
        if (result[0] == Looks.Added.BLANK) pairError.setVisibility(View.VISIBLE);
        else if (result[0] == Looks.Added.KNOWN) toast("이미 있는 이름이에요");
        else if (result[0] == Looks.Added.FULL) toast("이름을 더 저장할 수 없어요");
        showKinds();
    }

    /** The days that are left, in the chosen style. */
    private String left(LocalDate date) {
        return DDay.label(date, LocalDate.now(), Looks.day(Store.looks(this)));
    }

    // ---- the calendar, in the place of the form ----

    private void showCalendar(YearMonth to) {
        boolean opened = calendar == null;
        month = to;
        if (opened) {
            // A tap beside the window would lose what is typed
            setFinishOnTouchOutside(false);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            getWindow().getInsetsController().hide(WindowInsets.Type.ime());
            form.setVisibility(View.GONE);
            buttons.setVisibility(View.GONE);
        } else {
            window.removeView(calendar);
        }
        calendar = font(calendar());
        LinearLayout.LayoutParams p = margins(-8, 0, -8, 0);
        p.weight = 1;
        window.addView(calendar, p);
        replayTouch();
    }

    private void showForm() {
        month = null;
        window.removeView(calendar);
        calendar = null;
        setFinishOnTouchOutside(true);
        form.setVisibility(View.VISIBLE);
        buttons.setVisibility(View.VISIBLE);
        refresh();
        // To the date and what can be set for it
        form.post(() -> {
            int end = form.getChildAt(0).getHeight();
            if (noMotion()) form.scrollTo(0, end);
            else form.smoothScrollTo(0, end);
        });
    }

    private void choose(LocalDate date) {
        due = date;
        keepPast();
        refresh();
        paintDays();
    }

    private void clearDate() {
        due = null;
        autoDelete = low = false;
        showForm();
    }

    private void cancelCalendar() {
        due = oldDue;
        autoDelete = oldAuto;
        showForm();
    }

    /** Marks the chosen day, and today. */
    private void paintDays() {
        for (TextView v : cells) {
            boolean chosen = v.getTag().equals(due);
            paintChoice(v, chosen, true);
            if (!chosen && v.getTag().equals(LocalDate.now())) v.setBackground(round(ground, dp(9), dp(1), ink));
        }
    }

    /** A memo whose date has passed would be deleted as soon as it is saved. */
    private void keepPast() {
        if (!autoDelete || !due.isBefore(LocalDate.now())) return;
        autoDelete = false;
        toast("이미 지난 날짜에는 자동 삭제를 쓸 수 없어요");
    }

    private LinearLayout calendar() {
        LinearLayout all = new LinearLayout(this), days = new LinearLayout(this), bar = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        days.setOrientation(LinearLayout.VERTICAL);
        all.addView(text("날짜", 18, ink, true), margins(8, 0, 8, 8));
        TextView name = text(month.getYear() + "년 " + month.getMonthValue() + "월", 16, ink, true);
        name.setGravity(Gravity.CENTER);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(turn("«", "이전 해", -12), wrap());
        bar.addView(turn("‹", "이전 달", -1), wrap());
        bar.addView(name, weight());
        bar.addView(turn("›", "다음 달", 1), wrap());
        bar.addView(turn("»", "다음 해", 12), wrap());
        days.addView(bar, match());

        LocalDate today = LocalDate.now(), first = month.atDay(1).minusDays(DDay.lead(month));
        LinearLayout week = new LinearLayout(this);
        for (int i = 0; i < 7; i++) {
            TextView v = text(first.plusDays(i).getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN), 13, soft, false);
            v.setGravity(Gravity.CENTER);
            week.addView(v, weight());
        }
        days.addView(week, margins(0, 4, 0, 4));
        cells.clear();
        // Always six weeks, so that the arrows stay where they are
        for (int i = 0; i < 42; i++) {
            if (i % 7 == 0) days.addView(week = new LinearLayout(this), match());
            LocalDate date = first.plusDays(i);
            boolean in = YearMonth.from(date).equals(month), now = date.equals(today);
            TextView v = choice(in ? String.valueOf(date.getDayOfMonth()) : "", 15);
            v.setPadding(0, 0, 0, 0);
            paintChoice(v, false, true);
            if (in) {
                v.setTag(date);
                cells.add(v);
                v.setContentDescription((now ? "오늘, " : "") + DDay.label(date, today, DDay.DATE) + " " + date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.KOREAN));
                v.setOnClickListener(x -> choose(date));
            } else {
                v.setForeground(null);
                v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            week.addView(v, weight());
        }
        paintDays();
        // The same view again when the month is turned
        if (auto.getParent() != null) ((ViewGroup) auto.getParent()).removeView(auto);
        days.addView(auto, margins(8, 10, 8, 0));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(days);
        LinearLayout.LayoutParams p = match();
        p.weight = 1;
        all.addView(scroll, p);

        LinearLayout end = new LinearLayout(this);
        TextView clear = button("날짜 지우기", soft), cancel = button("취소", soft), ok = button("완료", ink);
        clear.setVisibility(oldDue == null ? View.INVISIBLE : View.VISIBLE);
        clear.setOnClickListener(x -> clearDate());
        cancel.setOnClickListener(x -> cancelCalendar());
        ok.setOnClickListener(x -> showForm());
        end.addView(clear, wrap());
        end.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        end.addView(cancel, wrap());
        end.addView(ok, wrap());
        all.addView(end, margins(0, 10, 0, 0));
        return all;
    }

    /** An arrow of the calendar. */
    private TextView turn(String arrow, String description, int months) {
        TextView v = choice(arrow, 17);
        v.setMinWidth(dp(44));
        v.setContentDescription(description);
        v.setOnClickListener(x -> showCalendar(month.plusMonths(months)));
        return v;
    }

    private void save() {
        String text = content.getText().toString().trim();
        if (text.isEmpty()) {
            contentError.setVisibility(View.VISIBLE);
            content.requestFocus();
            return;
        }
        String date = due == null ? null : due.toString();
        boolean check = kind == KIND_CHECK;
        String on = null, off = null;
        if (check && style == STYLE_BASE) {
            on = baseOn;
            off = baseOff;
        } else if (check && style == STYLE_CUSTOM) {
            on = onField.getText().toString().trim();
            off = offField.getText().toString().trim();
        }
        String onWord = on, offWord = off;
        long now = System.currentTimeMillis();
        // An item that was deleted meanwhile, by its date or by another device, is added again
        boolean changed = editId >= 0 && Store.edit(this, s -> State.update(s, docId, editId, State.fields(text, check, onWord, offWord, date, autoDelete, low), now));
        if (!changed && !Store.edit(this, s -> State.add(s, State.docOrFirst(s, docId).optLong("id"),
                State.fields(text, check, onWord, offWord, date, autoDelete, low), now))) {
            Toast.makeText(this, "항목을 더 추가할 수 없어요", Toast.LENGTH_SHORT).show();
            return;
        }
        Store.remember(this, kind, style);
        if (check && style == STYLE_CUSTOM) {
            boolean keep = typing && Store.savesNames(this);
            Looks.Added[] result = {null};
            Store.editLooks(this, l -> {
                result[0] = Looks.keep(l, onWord, offWord, keep);
                return true;
            });
            if (result[0] == Looks.Added.FULL) toast("이름이 가득 차서 자동 저장하지 못했어요");
        }
        MemoWidget.updateAll(this);
        finish();
    }

    private static int clampStyle(int s) {
        return s < STYLE_BOX || s > STYLE_CUSTOM ? STYLE_BOX : s;
    }
}
