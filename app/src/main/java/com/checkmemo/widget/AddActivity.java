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

import org.json.JSONObject;

import java.time.LocalDate;

/**
 * The input window of +, and of a row tap in edit mode.
 * Top: plain memo or checklist. For a checklist: the check style (default, 있음/없음, custom),
 * and for custom the words shown when checked and unchecked.
 */
public class AddActivity extends MemoActivity {

    static final String EXTRA_EDIT_ID = "edit_id";

    private static final int KIND_MEMO = 0, KIND_CHECK = 1;
    private static final int STYLE_BOX = 0, STYLE_YESNO = 1, STYLE_CUSTOM = 2;
    private static final int LABEL_MAX = 6;

    private int kind, style;
    private long editId = -1, docId;

    private TextView segMemo, segCheck, styleBox, styleYesNo, styleCustom, contentError;
    private LocalDate due;
    private boolean autoDelete, advanced;
    private TextView advancedToggle, dayRow;
    private EditText content, onField, offField;
    private View checkSection, customSection;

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
        String onText = "", offText = "";
        if (item != null) {
            kind = State.isCheck(item) ? KIND_CHECK : KIND_MEMO;
            String on = State.word(item, true), off = State.word(item, false);
            if (on == null && off == null) style = STYLE_BOX;
            else if ("있음".equals(on) && "없음".equals(off)) style = STYLE_YESNO;
            else {
                style = STYLE_CUSTOM;
                onText = on == null ? "" : on;
                offText = off == null ? "" : off;
            }
            if (kind == KIND_MEMO) style = clampStyle(Store.lastStyle(this));
        }

        LinearLayout panel = panel();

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
        styleYesNo = choice("있음/없음", 13);
        styleCustom = choice("커스텀", 13);
        styles.addView(styleBox, weight());
        styles.addView(styleYesNo, weightGap());
        styles.addView(styleCustom, weightGap());
        styleBox.setOnClickListener(x -> { style = STYLE_BOX; refresh(); });
        styleYesNo.setOnClickListener(x -> { style = STYLE_YESNO; refresh(); });
        styleCustom.setOnClickListener(x -> { style = STYLE_CUSTOM; refresh(); });
        check.addView(styles, match());

        // custom words
        LinearLayout custom = new LinearLayout(this);
        custom.setOrientation(LinearLayout.HORIZONTAL);
        onField = field("확정", LABEL_MAX);
        offField = field("미정", LABEL_MAX);
        onField.setText(onText);
        offField.setText(offText);
        custom.addView(column("체크 시", onField, "예: 완료, 있음, O"), weight());
        custom.addView(column("해제 시", offField, "예: 미완, 없음, X"), weightGap());
        check.addView(custom, margins(0, 4, 0, 0));
        checkSection = check;
        customSection = custom;
        panel.addView(check, match());

        // target date
        if (item != null) {
            due = DDay.due(item);
            autoDelete = item.optBoolean("autoDelete");
        }
        advanced = Store.advanced(this);
        advancedToggle = button("", soft);
        advancedToggle.setTextSize(14);
        advancedToggle.setGravity(Gravity.CENTER_VERTICAL);
        advancedToggle.setPadding(0, 0, 0, 0);
        advancedToggle.setOnClickListener(x -> {
            advanced = !advanced;
            Store.setAdvanced(this, advanced);
            refresh();
        });
        panel.addView(advancedToggle, margins(0, 8, 0, 0));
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
        panel.addView(buttons, margins(0, 14, 0, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        refresh();
        content.requestFocus();
    }

    private void refresh() {
        paintChoice(segMemo, kind == KIND_MEMO, true);
        paintChoice(segCheck, kind == KIND_CHECK, true);
        paintChoice(styleBox, style == STYLE_BOX, false);
        paintChoice(styleYesNo, style == STYLE_YESNO, false);
        paintChoice(styleCustom, style == STYLE_CUSTOM, false);
        String day = due == null ? "" : DDay.label(due, LocalDate.now());
        advancedToggle.setText((advanced ? "고급 ▴" : "고급 ▾") + (advanced || due == null ? "" : "   " + day));
        dayRow.setText(due == null ? "D-day   설정 안 함  ›" : "D-day   " + due + " (" + day + ")" + (autoDelete ? ", 자동 삭제" : "") + "  ›");
        dayRow.setVisibility(advanced ? View.VISIBLE : View.GONE);
        checkSection.setVisibility(kind == KIND_CHECK ? View.VISIBLE : View.GONE);
        customSection.setVisibility(kind == KIND_CHECK && style == STYLE_CUSTOM ? View.VISIBLE : View.GONE);
    }

    /** The D-day window: the date, and whether the item is deleted after it. */
    private void openDDay() {
        LocalDate[] date = {due};
        Dialog w = new Dialog(this, R.style.MemoDialog);
        LinearLayout p = panel();
        p.addView(text("D-day", 18, ink, true), margins(0, 0, 0, 12));
        TextView pick = choice("", 14);
        pick.setMinHeight(dp(44));
        TextView clear = choice("날짜 지우기", 14);
        clear.setMinHeight(dp(44));
        CheckBox auto = new CheckBox(this);
        auto.setText("목표일 다음 날 자동 삭제");
        auto.setTextColor(ink);
        auto.setButtonTintList(ColorStateList.valueOf(accent));
        auto.setChecked(autoDelete);
        Runnable paint = () -> {
            pick.setText(date[0] == null ? "날짜 선택" : date[0] + " (" + DDay.label(date[0], LocalDate.now()) + ")");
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
        if (check && style == STYLE_YESNO) {
            on = "있음";
            off = "없음";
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
        MemoWidget.updateAll(this);
        finish();
    }

    private static int clampStyle(int s) {
        return s < STYLE_BOX || s > STYLE_CUSTOM ? STYLE_BOX : s;
    }
}
