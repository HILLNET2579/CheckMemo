package com.checkmemo.widget;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * The input window of +, and of a row tap in edit mode.
 * Top: plain memo or checklist. For a checklist: the check style (default, 있음/없음, custom),
 * and for custom the words shown when checked and unchecked.
 */
public class AddActivity extends Activity {

    static final String EXTRA_EDIT_ID = "edit_id";

    private static final int KIND_MEMO = 0, KIND_CHECK = 1;
    private static final int STYLE_BOX = 0, STYLE_YESNO = 1, STYLE_CUSTOM = 2;
    private static final int LABEL_MAX = 6;

    private int kind, style;
    private long editId = -1;

    private int ground, ink, soft, box, accent, onAccent, track, error;
    private TextView segMemo, segCheck, styleBox, styleYesNo, styleCustom, contentError;
    private EditText content, onField, offField;
    private View checkSection, customSection;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        JSONObject s = Store.load(this);
        int t = Th.clamp(s.optInt("theme"));
        ground = getColor(Th.GROUND[t]);
        ink = getColor(Th.INK[t]);
        soft = getColor(Th.SOFT[t]);
        box = getColor(Th.BOX[t]);
        accent = getColor(Th.ACCENT[t]);
        onAccent = getColor(Th.ON_ACCENT[t]);
        track = getColor(Th.TRACK[t]);
        error = getColor(R.color.error);

        editId = getIntent().getLongExtra(EXTRA_EDIT_ID, -1);
        JSONObject item = editId >= 0 ? Store.find(s, editId) : null;
        if (editId >= 0 && item == null) {
            finish();
            return;
        }

        kind = Store.lastKind(this) == KIND_CHECK ? KIND_CHECK : KIND_MEMO;
        style = clampStyle(Store.lastStyle(this));
        String onText = "", offText = "";
        if (item != null) {
            kind = Store.isCheck(item) ? KIND_CHECK : KIND_MEMO;
            String on = Store.word(item, true), off = Store.word(item, false);
            if (on == null && off == null) style = STYLE_BOX;
            else if ("있음".equals(on) && "없음".equals(off)) style = STYLE_YESNO;
            else {
                style = STYLE_CUSTOM;
                onText = on == null ? "" : on;
                offText = off == null ? "" : off;
            }
            if (kind == KIND_MEMO) style = clampStyle(Store.lastStyle(this));
        }

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(12));
        panel.setBackground(round(ground, dp(20), 0, 0));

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
        content = field("새 메모를 입력하세요", false);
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
        onField = field("확정", true);
        offField = field("미정", true);
        onField.setText(onText);
        offField.setText(offText);
        custom.addView(column("체크 시", onField, "예: 완료, 있음, O"), weight());
        custom.addView(column("해제 시", offField, "예: 미완, 없음, X"), weightGap());
        check.addView(custom, margins(0, 4, 0, 0));
        checkSection = check;
        customSection = custom;
        panel.addView(check, match());

        // cancel | add
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        TextView cancel = button("취소", soft);
        TextView ok = button(item == null ? "추가" : "저장", ink);
        cancel.setOnClickListener(x -> finish());
        ok.setOnClickListener(x -> save());
        buttons.addView(cancel, wrap());
        buttons.addView(ok, margins(8, 0, 0, 0));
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
        checkSection.setVisibility(kind == KIND_CHECK ? View.VISIBLE : View.GONE);
        customSection.setVisibility(kind == KIND_CHECK && style == STYLE_CUSTOM ? View.VISIBLE : View.GONE);
    }

    private void save() {
        String text = content.getText().toString().trim();
        if (text.isEmpty()) {
            contentError.setVisibility(View.VISIBLE);
            content.requestFocus();
            return;
        }
        boolean check = kind == KIND_CHECK;
        String on = null, off = null;
        if (check && style == STYLE_YESNO) {
            on = "있음";
            off = "없음";
        } else if (check && style == STYLE_CUSTOM) {
            on = onField.getText().toString().trim();
            off = offField.getText().toString().trim();
        }
        if (editId >= 0) {
            Store.update(this, editId, text, check, on, off);
        } else if (!Store.add(this, text, check, on, off)) {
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

    // ---- small view helpers ----

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable round(int fill, int radius, int strokeWidth, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (strokeWidth > 0) g.setStroke(strokeWidth, strokeColor);
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private TextView label(String s) {
        return text(s, 12, soft, false);
    }

    private TextView choice(String s, float sp) {
        TextView v = text(s, sp, ink, false);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(38));
        v.setPadding(dp(6), dp(6), dp(6), dp(6));
        v.setMaxLines(1);
        return v;
    }

    private void paintChoice(TextView v, boolean on, boolean inSegment) {
        if (on) {
            v.setBackground(round(accent, dp(inSegment ? 9 : 10), 0, 0));
            v.setTextColor(onAccent);
            v.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            v.setBackground(inSegment ? null : round(ground, dp(10), dp(1), track));
            v.setTextColor(ink);
            v.setTypeface(Typeface.DEFAULT);
        }
        v.setSelected(on);
    }

    private EditText field(String hint, boolean shortWord) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(ink);
        e.setHintTextColor(withAlpha(soft, 0.75f));
        e.setBackground(round(box, dp(10), dp(1), track));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackgroundTintList((ColorStateList) null);
        if (shortWord) {
            e.setSingleLine(true);
            e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(LABEL_MAX)});
            e.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMaxLines(4);
        }
        return e;
    }

    private LinearLayout column(String title, EditText field, String example) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.addView(label(title), margins(0, 10, 0, 4));
        c.addView(field, match());
        c.addView(text(example, 11, withAlpha(soft, 0.85f), false), margins(2, 4, 0, 0));
        return c;
    }

    private TextView button(String s, int color) {
        TextView v = text(s, 15, color, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(44));
        v.setMinWidth(dp(64));
        v.setPadding(dp(12), 0, dp(12), 0);
        return v;
    }

    private static int withAlpha(int color, float a) {
        return (Math.round(a * 255) << 24) | (color & 0x00FFFFFF);
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams weightGap() {
        LinearLayout.LayoutParams p = weight();
        p.setMarginStart(dp(8));
        return p;
    }

    private LinearLayout.LayoutParams margins(int start, int top, int end, int bottom) {
        LinearLayout.LayoutParams p = match();
        p.setMargins(dp(start), dp(top), dp(end), dp(bottom));
        return p;
    }
}
