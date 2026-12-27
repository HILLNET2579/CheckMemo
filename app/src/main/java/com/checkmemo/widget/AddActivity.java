package com.checkmemo.widget;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The input window of +, and of a row tap in edit mode.
 * Top: plain memo or checklist. For a checklist: the check style (default, the ready-made pair of words, custom),
 * and for custom the words shown when checked and unchecked, with the pairs that were saved.
 */
public class AddActivity extends MemoActivity {

    static final String EXTRA_EDIT_ID = "edit_id";

    private static final int KIND_MEMO = 0, KIND_CHECK = 1;
    private static final int STYLE_BOX = 0, STYLE_BASE = 1, STYLE_CUSTOM = 2;

    private int kind, style;
    private long editId = -1, docId;

    private TextView segMemo, segCheck, styleBox, styleBase, styleCustom, contentError;
    private LocalDate due;
    private boolean autoDelete, advanced;
    private TextView advancedToggle, dayRow;
    private EditText content, onField, offField;
    private String baseOn, baseOff;
    private View checkSection, customSection;

    /** The saved pairs of words, and those removed since the window opened, the last one at the end. */
    private Wrap pairs;
    private View pairsBar;
    private TextView pairsEdit, pairsUndo, pairError;
    private boolean removing;
    private final List<Removed> removed = new ArrayList<>();

    private static final class Removed {
        final int at;
        final JSONObject pair;

        Removed(int at, JSONObject pair) {
            this.at = at;
            this.pair = pair;
        }
    }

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

        if (onText.isEmpty() && offText.isEmpty()) {
            onText = Looks.lastWord(l, true);
            offText = Looks.lastWord(l, false);
        }

        if (state != null) {
            kind = state.getInt("kind");
            style = state.getInt("style");
            removing = state.getBoolean("removing");
            int[] places = state.getIntArray("places");
            String[] gone = state.getStringArray("removed");
            for (int i = 0; i < places.length; i++) {
                try {
                    removed.add(new Removed(places[i], new JSONObject(gone[i])));
                } catch (JSONException e) {
                    throw new IllegalStateException(e);
                }
            }
        }

        LinearLayout window = panel(), panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);

        TextView title = text(item == null ? "새 항목" : "항목 수정", 18, ink, true);
        panel.addView(title, wrap());

        // plain memo | checklist
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        seg.setBackground(round(box, dp(12), 0, 0));
        segMemo = choice("일반 메모", 14);
        segCheck = choice("체크리스트", 14);
        seg.addView(segMemo, weight());
        seg.addView(segCheck, weight());
        segMemo.setOnClickListener(x -> { kind = KIND_MEMO; refresh(); });
        segCheck.setOnClickListener(x -> { kind = KIND_CHECK; refresh(); });
        panel.addView(seg, margins(0, 14, 0, 0));

        panel.addView(label("내용"), margins(0, 14, 0, 4));
        content = field("새 메모를 입력하세요", 0);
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

        // check style
        LinearLayout check = new LinearLayout(this);
        check.setOrientation(LinearLayout.VERTICAL);
        check.addView(label("체크 표시"), margins(0, 14, 0, 6));
        LinearLayout styles = new LinearLayout(this);
        styles.setOrientation(LinearLayout.HORIZONTAL);
        styleBox = choice("기본 ☐/☑", 13);
        // A long pair breaks after the slash
        styleBase = choice(baseOn + "/\u200B" + baseOff, 13);
        styleCustom = choice("커스텀", 13);
        for (TextView v : new TextView[]{styleBox, styleBase, styleCustom}) {
            v.setMaxLines(2);
            LinearLayout.LayoutParams p = v == styleBox ? weight() : weightGap();
            p.height = ViewGroup.LayoutParams.MATCH_PARENT;
            styles.addView(v, p);
        }
        styleBox.setOnClickListener(x -> { style = STYLE_BOX; refresh(); });
        styleBase.setOnClickListener(x -> { style = STYLE_BASE; refresh(); });
        styleCustom.setOnClickListener(x -> { style = STYLE_CUSTOM; refresh(); });
        check.addView(styles, match());

        // custom words
        LinearLayout custom = new LinearLayout(this);
        custom.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(label("저장한 이름"), weight());
        pairsUndo = small("되돌리기", this::undoRemove);
        pairsEdit = small("편집", () -> {
            removing = !removing;
            showPairs();
        });
        bar.addView(pairsUndo, wrap());
        bar.addView(pairsEdit, wrap());
        pairsBar = bar;
        custom.addView(bar, margins(0, 6, 0, 0));
        pairs = new Wrap(this, dp(8));
        custom.addView(pairs, match());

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
                paintPairs();
            }
        };
        onField.addTextChangedListener(typed);
        offField.addTextChangedListener(typed);
        fields.addView(column("체크 시", onField, "예: 완료, 있음, O"), weight());
        fields.addView(column("해제 시", offField, "예: 미완, 없음, X"), weightGap());
        custom.addView(fields, match());
        TextView keep = small("＋ 이 이름 저장", this::savePair);
        keep.setContentDescription("이 이름 저장");
        custom.addView(keep, wrap());
        pairError = text("두 이름을 모두 입력하세요", 12, error, false);
        pairError.setVisibility(View.GONE);
        custom.addView(pairError, margins(2, 0, 0, 0));
        check.addView(custom, margins(0, 4, 0, 0));
        checkSection = check;
        customSection = custom;
        showPairs();
        panel.addView(check, match());

        // target date
        if (item != null) {
            due = DDay.due(item);
            autoDelete = item.optBoolean("autoDelete");
        }
        if (state != null) {
            due = (LocalDate) state.getSerializable("due");
            autoDelete = state.getBoolean("autoDelete");
        }
        advanced = Store.advanced(this);
        advancedToggle = button("", soft);
        advancedToggle.setTextSize(14);
        advancedToggle.setGravity(Gravity.CENTER_VERTICAL);
        advancedToggle.setMinWidth(dp(44));
        advancedToggle.setPadding(dp(8), 0, dp(8), 0);
        advancedToggle.setOnClickListener(x -> {
            advanced = !advanced;
            Store.setAdvanced(this, advanced);
            refresh();
        });
        // Only as wide as its words; they stay in line with the rest, and the touch shows a little around them
        LinearLayout.LayoutParams narrow = wrap();
        narrow.setMargins(-dp(8), dp(8), 0, 0);
        panel.setClipToPadding(false);
        panel.addView(advancedToggle, narrow);
        dayRow = choice("", 14);
        dayRow.setMinHeight(dp(44));
        dayRow.setGravity(Gravity.CENTER_VERTICAL);
        dayRow.setPadding(dp(12), 0, dp(12), 0);
        dayRow.setBackground(round(box, dp(10), dp(1), track));
        dayRow.setOnClickListener(x -> openDDay());
        panel.addView(dayRow, match());

        // cancel | add
        LinearLayout buttons = new LinearLayout(this);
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
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // The scroll view cuts off what is outside it, so it is wider than the words by the room for the touch on 고급
        panel.setPadding(dp(8), 0, dp(8), 0);
        window.setClipToPadding(false);
        LinearLayout.LayoutParams wide = margins(-8, 0, -8, 0);
        wide.weight = 1;
        window.addView(scroll, wide);
        window.addView(buttons, margins(0, 14, 0, 0));
        setContentView(window);
        refresh();
        content.requestFocus();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("kind", kind);
        out.putInt("style", style);
        out.putSerializable("due", due);
        out.putBoolean("autoDelete", autoDelete);
        out.putBoolean("removing", removing);
        int[] places = new int[removed.size()];
        String[] gone = new String[removed.size()];
        for (int i = 0; i < places.length; i++) {
            places[i] = removed.get(i).at;
            gone[i] = removed.get(i).pair.toString();
        }
        out.putIntArray("places", places);
        out.putStringArray("removed", gone);
    }

    private void refresh() {
        paintChoice(segMemo, kind == KIND_MEMO, true);
        paintChoice(segCheck, kind == KIND_CHECK, true);
        paintChoice(styleBox, style == STYLE_BOX, false);
        paintChoice(styleBase, style == STYLE_BASE, false);
        paintChoice(styleCustom, style == STYLE_CUSTOM, false);
        String day = due == null ? "" : left(due);
        advancedToggle.setText((advanced ? "고급 ▴" : "고급 ▾") + (advanced || due == null ? "" : "   " + day));
        dayRow.setText(due == null ? "날짜   설정 안 함  ›" : "날짜   " + due + " (" + day + ")" + (autoDelete ? ", 자동 삭제" : "") + "  ›");
        dayRow.setVisibility(advanced ? View.VISIBLE : View.GONE);
        checkSection.setVisibility(kind == KIND_CHECK ? View.VISIBLE : View.GONE);
        customSection.setVisibility(kind == KIND_CHECK && style == STYLE_CUSTOM ? View.VISIBLE : View.GONE);
    }

    // ---- the saved pairs of words ----

    /** A quiet button inside the window. */
    private TextView small(String s, Runnable tap) {
        TextView b = button(s, soft);
        b.setTextSize(14);
        b.setOnClickListener(v -> tap.run());
        return b;
    }

    private void showPairs() {
        JSONObject l = Store.looks(this);
        int count = Looks.words(l).length();
        if (count == 0) removing = false;
        pairs.removeAllViews();
        for (int i = 0; i < count; i++) {
            int at = i;
            JSONObject p = Looks.words(l).optJSONObject(i);
            String on = p == null ? "" : p.optString("on"), off = p == null ? "" : p.optString("off");
            TextView v = choice(on + "/" + off + (removing ? "  ✕" : ""), 13);
            v.setPadding(dp(12), dp(6), dp(12), dp(6));
            v.setTag(p);
            if (removing) v.setContentDescription(on + "/" + off + " 삭제");
            v.setOnClickListener(x -> {
                if (removing) {
                    removePair(at);
                } else {
                    onField.setText(on);
                    offField.setText(off);
                }
            });
            pairs.addView(font(v));
        }
        pairs.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        pairsBar.setVisibility(count > 0 || !removed.isEmpty() ? View.VISIBLE : View.GONE);
        pairsEdit.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        pairsEdit.setText(removing ? "완료" : "편집");
        pairsUndo.setVisibility(removed.isEmpty() ? View.GONE : View.VISIBLE);
        paintPairs();
    }

    /** Marks the pair that is in the fields. */
    private void paintPairs() {
        String on = onField.getText().toString().trim(), off = offField.getText().toString().trim();
        for (int i = 0; i < pairs.getChildCount(); i++) {
            TextView v = (TextView) pairs.getChildAt(i);
            JSONObject p = (JSONObject) v.getTag();
            paintChoice(v, !removing && p != null && p.optString("on").equals(on) && p.optString("off").equals(off), false);
        }
    }

    private void removePair(int at) {
        JSONObject[] gone = {null};
        Store.editLooks(this, l -> (gone[0] = Looks.removeWords(l, at)) != null);
        if (gone[0] != null) removed.add(new Removed(at, gone[0]));
        showPairs();
    }

    private void undoRemove() {
        Removed last = removed.get(removed.size() - 1);
        Looks.Added[] result = {null};
        Store.editLooks(this, l -> (result[0] = Looks.putBack(l, last.at, last.pair)) == Looks.Added.YES);
        if (result[0] == Looks.Added.FULL) toast("이름을 더 저장할 수 없어요");
        else removed.remove(last);
        showPairs();
    }

    private void savePair() {
        Looks.Added[] result = {null};
        Store.editLooks(this, l -> (result[0] = Looks.addWords(l, onField.getText().toString(), offField.getText().toString())) == Looks.Added.YES);
        if (result[0] == Looks.Added.BLANK) pairError.setVisibility(View.VISIBLE);
        else if (result[0] == Looks.Added.KNOWN) toast("이미 있는 이름이에요");
        else if (result[0] == Looks.Added.FULL) toast("이름을 더 저장할 수 없어요");
        showPairs();
    }

    /** The date in the chosen style. Next to the date itself it is the days that are left. */
    private String left(LocalDate date) {
        int style = Looks.day(Store.looks(this));
        return DDay.label(date, LocalDate.now(), style == DDay.DATE ? DDay.LEFT : style);
    }

    /** The window of the date: the date, and whether the item is deleted after it. */
    private void openDDay() {
        LocalDate[] date = {due};
        Dialog w = new Dialog(this, R.style.MemoDialog);
        LinearLayout p = panel();
        p.addView(text("날짜", 18, ink, true), margins(0, 0, 0, 12));
        TextView pick = choice("", 14);
        pick.setMinHeight(dp(44));
        TextView clear = choice("날짜 지우기", 14);
        clear.setMinHeight(dp(44));
        CheckBox auto = new CheckBox(this);
        auto.setText("목표일 다음 날 자동 삭제");
        auto.setTextColor(ink);
        auto.setBackground(null);
        press(auto, 8);
        auto.setButtonTintList(ColorStateList.valueOf(accent));
        auto.setChecked(autoDelete);
        Runnable paint = () -> {
            pick.setText(date[0] == null ? "날짜 선택" : date[0] + " (" + left(date[0]) + ")");
            paintChoice(pick, date[0] != null, false);
            paintChoice(clear, false, false);
            clear.setVisibility(date[0] == null ? View.GONE : View.VISIBLE);
            auto.setEnabled(date[0] != null);
            auto.setAlpha(date[0] != null ? 1 : 0.4f);
        };
        pick.setOnClickListener(x -> {
            LocalDate from = date[0] == null ? LocalDate.now() : date[0];
            new DatePickerDialog(this, (v, y, m, d) -> {
                date[0] = LocalDate.of(y, m + 1, d);
                paint.run();
            }, from.getYear(), from.getMonthValue() - 1, from.getDayOfMonth()).show();
        });
        clear.setOnClickListener(x -> {
            date[0] = null;
            auto.setChecked(false);
            paint.run();
        });
        LinearLayout day = new LinearLayout(this);
        day.addView(pick, weight());
        day.addView(clear, weightGap());
        p.addView(day, match());
        p.addView(auto, margins(0, 10, 0, 0));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView cancel = button("취소", soft), ok = button("확인", ink);
        cancel.setOnClickListener(x -> w.dismiss());
        ok.setOnClickListener(x -> {
            if (date[0] != null && auto.isChecked() && date[0].isBefore(LocalDate.now())) {
                Toast.makeText(this, "이미 지난 날짜에는 자동 삭제를 쓸 수 없어요", Toast.LENGTH_SHORT).show();
                return;
            }
            due = date[0];
            autoDelete = due != null && auto.isChecked();
            refresh();
            w.dismiss();
        });
        buttons.addView(cancel, wrap());
        buttons.addView(ok, wrap());
        p.addView(buttons, margins(0, 10, 0, 0));
        paint.run();
        w.setContentView(font(p));
        w.show();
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
        boolean changed = editId >= 0 && Store.edit(this, s -> State.update(s, docId, editId, State.fields(text, check, onWord, offWord, date, autoDelete), now));
        if (!changed && !Store.edit(this, s -> State.add(s, State.docOrFirst(s, docId).optLong("id"),
                State.fields(text, check, onWord, offWord, date, autoDelete), now))) {
            Toast.makeText(this, "메모가 가득 찼어요", Toast.LENGTH_SHORT).show();
            return;
        }
        Store.remember(this, kind, style);
        if (check && style == STYLE_CUSTOM) {
            Store.editLooks(this, l -> {
                Looks.remember(l, onWord, offWord);
                return true;
            });
        }
        MemoWidget.updateAll(this);
        finish();
    }

    private static int clampStyle(int s) {
        return s < STYLE_BOX || s > STYLE_CUSTOM ? STYLE_BOX : s;
    }
}
