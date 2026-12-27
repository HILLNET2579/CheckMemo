package com.checkmemo.widget;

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

/** The theme window: a preset, or custom colors for the ground, the words and the accent. */
public class ThemeActivity extends MemoActivity {

    private static final String[] ROLES = {"배경", "글자", "강조"};
    private static final String[] KEYS = {"ground", "ink", "accent"};

    private int theme, role;
    private final int[] colors = new int[3];
    private boolean filling;

    private final TextView[] themes = new TextView[Th.NAMES.length + 1];
    private final TextView[] roles = new TextView[3];
    private TextView[][] cells;
    private EditText hex;
    private TextView warning, sampleTitle, sampleAccent, sampleText, sampleDay;
    private LinearLayout editor, sample;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        JSONObject s = Store.load(this);
        theme = s.optInt("theme") == Palette.CUSTOM && Palette.of(s.optJSONObject("custom")) != null ? Palette.CUSTOM : Math.min(s.optInt("theme"), Th.NAMES.length - 1);
        JSONObject saved = s.optJSONObject("custom");
        int[] now = {ground, ink, accent};
        for (int i = 0; i < 3; i++) {
            Integer c = saved == null ? null : Palette.parse(saved.optString(KEYS[i]));
            colors[i] = c == null ? now[i] : c;
        }

        LinearLayout panel = panel();
        panel.addView(text("테마", 18, ink, true), margins(0, 0, 0, 8));
        LinearLayout row = null;
        for (int i = 0; i < themes.length; i++) {
            int pick = i;
            themes[i] = choice(i < Th.NAMES.length ? Th.NAMES[i] : "커스텀", 13);
            themes[i].setOnClickListener(v -> { theme = pick; refresh(); });
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                panel.addView(row, margins(0, 6, 0, 0));
            }
            row.addView(themes[i], i % 3 == 0 ? weight() : weightGap());
        }
        View filler = new View(this);
        row.addView(filler, weightGap());

        editor = new LinearLayout(this);
        editor.setOrientation(LinearLayout.VERTICAL);
        LinearLayout which = new LinearLayout(this);
        for (int i = 0; i < 3; i++) {
            int pick = i;
            roles[i] = choice(ROLES[i], 13);
            roles[i].setOnClickListener(v -> { role = pick; show(); });
            which.addView(roles[i], i == 0 ? weight() : weightGap());
        }
        editor.addView(label("바꿀 색"), margins(0, 14, 0, 6));
        editor.addView(which, match());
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
                cells[i][k] = cell;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(30), 1f);
                p.setMargins(dp(1), dp(1), dp(1), dp(1));
                line.addView(cell, p);
            }
            editor.addView(line, margins(0, i == 0 ? 10 : 0, 0, 0));
        }
        hex = field("#RRGGBB", 7);
        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) { if (!filling) typed(e.toString()); }
        });
        editor.addView(hex, margins(0, 12, 0, 0));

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
        editor.addView(sample, margins(0, 12, 0, 0));
        warning = text("배경과 글자 색이 비슷해서 읽기 어려울 수 있어요", 12, error, false);
        editor.addView(warning, margins(2, 6, 0, 0));
        panel.addView(editor, match());

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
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
        for (int i = 0; i < themes.length; i++) paintChoice(themes[i], i == theme, false);
        for (int i = 0; i < 3; i++) paintChoice(roles[i], i == role, false);
        int[][] swatches = Palette.swatches();
        for (int i = 0; i < cells.length; i++) {
            for (int k = 0; k < cells[i].length; k++) cells[i][k].setText(swatches[i][k] == colors[role] ? "✓" : "");
        }
        editor.setVisibility(theme == Palette.CUSTOM ? View.VISIBLE : View.GONE);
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
        Store.edit(this, s -> {
            s.put("theme", theme);
            if (theme == Palette.CUSTOM) {
                JSONObject c = new JSONObject();
                for (int i = 0; i < 3; i++) c.put(KEYS[i], Palette.hex(colors[i]));
                s.put("custom", c);
            }
            return true;
        });
        MemoWidget.updateAll(this);
        finish();
    }
}
