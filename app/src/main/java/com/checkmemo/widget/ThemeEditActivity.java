package com.checkmemo.widget;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** The window that makes a theme or changes a saved one: its name, and the colors of the ground, the words and the accent. */
public class ThemeEditActivity extends MemoActivity {

    /** The theme to change; absent for a new one. */
    static final String EXTRA_THEME = "theme";

    private static final String[] ROLES = {"배경", "글자", "강조"};
    private static final String[] KEYS = {"ground", "ink", "accent"};

    private String uid;
    private int role;
    private final int[] colors = new int[3];
    private boolean filling;

    private final TextView[] roles = new TextView[3];
    private TextView[][] cells;
    private EditText name, hex;
    private TextView nameError, warning, sampleTitle, sampleAccent, sampleText, sampleDay;
    private LinearLayout sample;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        JSONObject l = Store.looks(this);
        uid = getIntent().getStringExtra(EXTRA_THEME);
        JSONObject saved = uid == null ? null : Looks.theme(l, uid);
        if (uid != null && saved == null) {
            finish();
            return;
        }
        int[] now = {ground, ink, accent};
        for (int i = 0; i < 3; i++) {
            Integer c = saved == null ? null : Palette.parse(saved.optString(KEYS[i]));
            colors[i] = c == null ? now[i] : c;
        }
        if (state != null) {
            System.arraycopy(state.getIntArray("colors"), 0, colors, 0, colors.length);
            role = state.getInt("role");
        }

        LinearLayout panel = panel();
        panel.addView(text(uid == null ? "새 테마" : "테마 수정", 18, ink, true), match());
        panel.addView(label("이름"), margins(0, 14, 0, 4));
        name = field("테마 이름", Looks.NAME_MAX);
        name.setId(R.id.text); // with an id, the system keeps what is typed when the window is made again
        name.setText(saved == null ? Looks.nextName(l) : saved.optString("name"));
        name.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { nameError.setVisibility(View.GONE); }
            public void afterTextChanged(Editable e) {}
        });
        panel.addView(name, match());
        nameError = text("이름을 입력하세요", 12, error, false);
        nameError.setVisibility(View.GONE);
        panel.addView(nameError, margins(2, 4, 0, 0));

        LinearLayout which = new LinearLayout(this);
        for (int i = 0; i < 3; i++) {
            int pick = i;
            roles[i] = choice(ROLES[i], 13);
            roles[i].setOnClickListener(v -> { role = pick; show(); });
            which.addView(roles[i], i == 0 ? weight() : weightGap());
        }
        panel.addView(label("바꿀 색"), margins(0, 14, 0, 6));
        panel.addView(which, match());
        int[][] swatches = Palette.swatches();
        cells = new TextView[swatches.length][swatches[0].length];
        for (int i = 0; i < swatches.length; i++) {
            LinearLayout line = new LinearLayout(this);
            for (int k = 0; k < swatches[i].length; k++) {
                int color = swatches[i][k];
                TextView cell = text("", 14, Palette.derive(color, color, color).onAccent, true);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(round(color, dp(6), dp(1), track));
                cell.setContentDescription(Palette.hex(color));
                cell.setOnClickListener(v -> pick(color));
                press(cell, 6, Palette.derive(color, color, color).onAccent);
                cells[i][k] = cell;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(30), 1f);
                p.setMargins(dp(1), dp(1), dp(1), dp(1));
                line.addView(cell, p);
            }
            panel.addView(line, margins(0, i == 0 ? 10 : 0, 0, 0));
        }
        hex = field("#RRGGBB", 7);
        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) { if (!filling) typed(e.toString()); }
        });
        panel.addView(hex, margins(0, 12, 0, 0));

        // how the colors look together
        sample = new LinearLayout(this);
        sample.setGravity(Gravity.CENTER_VERTICAL);
        sample.setPadding(dp(14), dp(12), dp(14), dp(12));
        sampleTitle = text("메모", 15, ink, true);
        sampleAccent = text("있음", 12, ink, true);
        sampleAccent.setPadding(dp(9), dp(4), dp(9), dp(4));
        sampleText = text("미리보기", 14, ink, false);
        sampleDay = text("D-3", 13, ink, true);
        sample.addView(sampleTitle, wrap());
        LinearLayout.LayoutParams gap = wrap();
        gap.setMarginStart(dp(12));
        sample.addView(sampleAccent, gap);
        sample.addView(sampleText, weightGap());
        sample.addView(sampleDay, wrap());
        panel.addView(sample, margins(0, 12, 0, 0));
        warning = text("배경과 글자 색이 비슷해서 읽기 어려울 수 있어요", 12, error, false);
        panel.addView(warning, margins(2, 6, 0, 0));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        if (uid != null) {
            TextView delete = button("삭제", error);
            delete.setOnClickListener(v -> askDelete());
            buttons.addView(delete, wrap());
            buttons.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1f));
        }
        TextView cancel = button("취소", soft), ok = button("저장", ink);
        cancel.setOnClickListener(v -> finish());
        ok.setOnClickListener(v -> save());
        buttons.addView(cancel, wrap());
        buttons.addView(ok, wrap());
        panel.addView(buttons, margins(0, 14, 0, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        show();
        refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putIntArray("colors", colors);
        out.putInt("role", role);
    }

    private void pick(int color) {
        colors[role] = color;
        show();
    }

    private void typed(String text) {
        Integer c = Palette.parse(text);
        if (c == null) {
            hex.setTextColor(error);
            return;
        }
        colors[role] = c;
        refresh();
    }

    /** Puts the color of the chosen role into the field. */
    private void show() {
        fillHex();
        refresh();
    }

    private void fillHex() {
        filling = true;
        hex.setText(Palette.hex(colors[role]));
        filling = false;
    }

    private void refresh() {
        for (int i = 0; i < 3; i++) paintChoice(roles[i], i == role, false);
        int[][] swatches = Palette.swatches();
        for (int i = 0; i < cells.length; i++) {
            for (int k = 0; k < cells[i].length; k++) cells[i][k].setText(swatches[i][k] == colors[role] ? "✓" : "");
        }
        hex.setTextColor(ink);
        Palette p = Palette.derive(colors[0], colors[1], colors[2]);
        sample.setBackground(round(p.ground, dp(12), dp(1), track));
        sampleTitle.setTextColor(p.ink);
        sampleAccent.setBackground(round(p.accent, dp(9), 0, 0));
        sampleAccent.setTextColor(p.onAccent);
        sampleText.setTextColor(p.ink);
        sampleDay.setTextColor(p.soft);
        warning.setVisibility(Palette.contrast(p.ground, p.ink) < 4.5 ? View.VISIBLE : View.GONE);
    }

    private void save() {
        String to = name.getText().toString();
        if (to.trim().isEmpty()) {
            nameError.setVisibility(View.VISIBLE);
            name.requestFocus();
            return;
        }
        String[] made = {null};
        if (uid != null) {
            Store.editLooks(this, l -> Looks.editTheme(l, uid, to, colors));
            MemoWidget.updateAll(this);
        } else if (Store.editLooks(this, l -> (made[0] = Looks.addTheme(l, to, colors)) != null)) {
            useTheme(made[0]);
        } else {
            toast("테마를 더 만들 수 없어요");
            return;
        }
        finish();
    }

    private void askDelete() {
        JSONObject l = Store.looks(this);
        JSONObject saved = Looks.theme(l, uid);
        if (saved == null) return;
        boolean inApp = uid.equals(l.optString("app"));
        danger(new AlertDialog.Builder(this).setTitle("'" + saved.optString("name") + "' 테마를 삭제할까요?")
                .setMessage("이 테마를 쓰던 위젯은 앱 테마로 바뀌며, 되돌릴 수 없어요." + (inApp ? " 앱은 " + Th.NAMES[Integer.parseInt(Looks.FIRST)] + "로 바뀌어요." : ""))
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (x, w) -> {
                    Store.editLooks(this, now -> Looks.removeTheme(now, uid));
                    MemoWidget.updateAll(this);
                    finish();
                }).show(), AlertDialog.BUTTON_POSITIVE);
    }
}
