package com.checkmemo.widget;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.List;

/**
 * The window that makes a document, empty or from a template. The app then opens the document,
 * and a widget that opened the window shows it.
 */
public class NewDocActivity extends MemoActivity {

    private boolean fromTemplate;
    /** The uid of the chosen template. */
    private String chosen;
    /** Whether the user typed the name, so that a template does not write over it. */
    private boolean named, filling;
    private TextView segEmpty, segTemplate, nameError;
    private EditText name;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            fromTemplate = state.getBoolean("fromTemplate");
            chosen = state.getString("chosen");
        }
        LinearLayout window = panel(), panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.addView(text("새 문서", 18, ink, true), wrap());

        LinearLayout seg = new LinearLayout(this);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        seg.setBackground(round(box, dp(12), 0, 0));
        segEmpty = choice("빈 문서", 14);
        segTemplate = choice("템플릿", 14);
        segEmpty.setOnClickListener(v -> from(false));
        segTemplate.setOnClickListener(v -> from(true));
        seg.addView(segEmpty, weight());
        seg.addView(segTemplate, weight());
        panel.addView(seg, margins(0, 14, 0, 0));

        panel.addView(label("이름"), margins(0, 14, 0, 4));
        name = field("문서 이름", DocPickActivity.NAME_MAX);
        // With an id, the system keeps what is typed when the window is made again
        name.setId(R.id.text);
        name.setImeOptions(EditorInfo.IME_ACTION_DONE);
        name.setOnEditorActionListener((v, action, event) -> {
            make();
            return true;
        });
        name.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) {
                nameError.setVisibility(View.GONE);
                if (!filling) named = e.length() > 0;
            }
        });
        panel.addView(name, match());
        nameError = text("이름을 입력하세요", 12, error, false);
        nameError.setVisibility(View.GONE);
        panel.addView(nameError, margins(2, 4, 0, 0));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackground(round(ground, dp(10), dp(1), track));
        list.setClipToOutline(true);
        panel.addView(list, margins(0, 12, 0, 0));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        TextView cancel = button("취소", soft), ok = button("만들기", ink);
        cancel.setOnClickListener(v -> finish());
        ok.setOnClickListener(v -> make());
        buttons.addView(cancel, wrap());
        buttons.addView(ok, wrap());

        // The buttons stay in sight above the keyboard, and the rest scrolls
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        window.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        window.addView(buttons, margins(0, 14, 0, 0));
        setContentView(window);
        refresh();
        name.requestFocus();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("fromTemplate", fromTemplate);
        out.putString("chosen", chosen);
        out.putBoolean("named", named);
    }

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        filling = true;
        super.onRestoreInstanceState(state);
        filling = false;
        named = state.getBoolean("named");
    }

    private List<JSONObject> templates() {
        try {
            return Templates.all(Store.looks(this));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The chosen template, or the first one when it is gone. */
    private JSONObject template(List<JSONObject> all) {
        for (JSONObject t : all) if (t.optString("uid").equals(chosen)) return t;
        return all.get(0);
    }

    private void from(boolean template) {
        fromTemplate = template;
        if (template) {
            // The name is filled in, and the list needs the room
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) c.hide(WindowInsets.Type.ime());
        }
        refresh();
    }

    private void refresh() {
        paintChoice(segEmpty, !fromTemplate, true);
        paintChoice(segTemplate, fromTemplate, true);
        list.setVisibility(fromTemplate ? View.VISIBLE : View.GONE);
        list.removeAllViews();
        List<JSONObject> all = templates();
        JSONObject now = template(all);
        chosen = now.optString("uid");
        if (!named) {
            filling = true;
            name.setText(fromTemplate ? now.optString("name") : "");
            name.setSelection(name.getText().length());
            filling = false;
        }
        for (JSONObject t : all) list.addView(font(row(t, t == now)), match());
        replayTouch();
    }

    private View row(JSONObject t, boolean on) {
        String title = t.optString("name");
        boolean saved = !Templates.builtIn(t);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        row.setPadding(dp(12), 0, saved ? 0 : dp(12), 0);
        row.setSelected(on);
        row.setOnClickListener(v -> {
            chosen = t.optString("uid");
            refresh();
        });
        TextView words = text(title, 17, ink, on);
        words.setPadding(0, dp(8), dp(8), dp(8));
        row.addView(words, weight());
        row.addView(text(t.optJSONArray("items").length() + "개", 14, soft, false), wrap());
        ImageView tick = new ImageView(this);
        tick.setImageResource(R.drawable.ic_check);
        tick.setColorFilter(ink);
        tick.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(20), dp(20));
        p.setMarginStart(dp(8));
        row.addView(tick, p);
        if (saved) {
            ImageView trash = new ImageView(this);
            trash.setImageResource(R.drawable.ic_trash);
            trash.setColorFilter(soft);
            trash.setPadding(dp(13), dp(13), dp(13), dp(13));
            trash.setContentDescription(title + " 삭제");
            trash.setOnClickListener(v -> askDelete(t));
            row.addView(press(trash, 24), new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        return press(row, 0);
    }

    private void askDelete(JSONObject t) {
        danger(new AlertDialog.Builder(this).setTitle("'" + t.optString("name") + "' 템플릿을 삭제할까요?")
                .setMessage("되돌릴 수 없어요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (x, w) -> {
                    Store.editLooks(this, l -> Templates.remove(l, t.optString("uid")));
                    refresh();
                }).show(), AlertDialog.BUTTON_POSITIVE);
    }

    private void make() {
        // A second tap may still arrive while the window closes
        if (isFinishing()) return;
        String words = name.getText().toString();
        if (words.trim().isEmpty()) {
            nameError.setVisibility(View.VISIBLE);
            return;
        }
        JSONObject from = fromTemplate ? template(templates()) : null;
        long[] id = {-1};
        Store.edit(this, s -> (id[0] = Templates.make(s, words, from, LocalDate.now(), System.currentTimeMillis())) >= 0);
        if (id[0] < 0) {
            toast("문서를 더 만들 수 없어요");
            return;
        }
        if (widgetId != 0) {
            Store.setWidgetDoc(this, widgetId, id[0]);
            setResult(RESULT_OK);
        } else {
            startActivity(new Intent(this, DocActivity.class).putExtra(MemoWidget.EXTRA_DOC, id[0]));
        }
        MemoWidget.updateAll(this);
        finish();
    }
}
