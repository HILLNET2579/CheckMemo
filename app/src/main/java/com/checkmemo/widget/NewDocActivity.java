package com.checkmemo.widget;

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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The window that makes a document, empty or from a template. The app then opens the document,
 * and a widget that opened the window shows it.
 */
public class NewDocActivity extends MemoActivity {

    /** The uid of the chosen template, or null for an empty document. */
    private String chosen;
    /** Whether the user typed the name, so that a template does not write over it. */
    private boolean named, filling;
    private TextView label, delete, undo, nameError;
    private boolean removing;
    /** The templates removed since the window opened, the last one at the end. */
    private final List<Removed> removed = new ArrayList<>();
    private EditText name;
    private Wrap list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            chosen = state.getString("chosen");
            removing = state.getBoolean("removing");
            removed.addAll(Removed.from(state));
        }
        LinearLayout window = panel(), panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.addView(text("새 문서", 18, ink, true), wrap());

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

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(dp(44));
        label = label("");
        bar.addView(label, weight());
        delete = small("", () -> {
            removing = !removing;
            refresh();
        });
        bar.addView(delete, wrap());
        panel.addView(bar, margins(0, 4, 0, 0));
        list = new Wrap(this, dp(8));
        panel.addView(list, match());
        undo = line("되돌리기", this::undoRemove);
        panel.addView(undo, wrap());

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
        out.putString("chosen", chosen);
        out.putBoolean("named", named);
        out.putBoolean("removing", removing);
        Removed.keep(out, removed);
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

    /** The chosen template; null for an empty document, or when it is gone. */
    private JSONObject template(List<JSONObject> all) {
        for (JSONObject t : all) if (t.optString("uid").equals(chosen)) return t;
        return null;
    }

    private void choose(String uid) {
        chosen = uid;
        if (uid != null) {
            // The name is filled in, and the list needs the room
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) c.hide(WindowInsets.Type.ime());
        }
        refresh();
    }

    private void refresh() {
        List<JSONObject> all = templates();
        JSONObject now = template(all);
        if (now == null) chosen = null;
        if (!named) {
            filling = true;
            name.setText(now == null ? "" : now.optString("name"));
            name.setSelection(name.getText().length());
            filling = false;
        }
        boolean any = Templates.saved(Store.looks(this)).length() > 0;
        if (!any) removing = false;
        label.setText(removing ? "지울 템플릿을 고르세요" : "템플릿");
        delete.setText(removing ? "완료" : "템플릿 삭제");
        delete.setVisibility(any ? View.VISIBLE : View.GONE);
        undo.setVisibility(removed.isEmpty() ? View.GONE : View.VISIBLE);
        list.removeAllViews();
        if (!removing) add("빈 문서", now == null, () -> choose(null));
        for (JSONObject t : all) {
            if (!removing) add(t.optString("name"), t == now, () -> choose(t.optString("uid")));
            else if (!Templates.builtIn(t)) add(t.optString("name"), false, () -> remove(t));
        }
        replayTouch();
    }

    private void add(String words, boolean on, Runnable tap) {
        TextView v = chip(words, removing);
        paintChoice(v, on, false);
        v.setOnClickListener(x -> tap.run());
        list.addView(v);
    }

    private void remove(JSONObject t) {
        int[] at = {-1};
        Store.editLooks(this, l -> (at[0] = Templates.remove(l, t.optString("uid"))) >= 0);
        if (at[0] >= 0) removed.add(new Removed(at[0], t));
        removing = false;
        refresh();
    }

    private void undoRemove() {
        Removed last = removed.get(removed.size() - 1);
        Templates.Saved[] result = {null};
        Store.editLooks(this, l -> (result[0] = Templates.putBack(l, last.at, last.what)) == Templates.Saved.YES);
        if (result[0] == Templates.Saved.YES) removed.remove(last);
        else toast(result[0] == Templates.Saved.FULL ? "템플릿을 더 저장할 수 없어요" : "같은 이름의 템플릿이 이미 있어요");
        refresh();
    }

    private void make() {
        // A second tap may still arrive while the window closes
        if (isFinishing()) return;
        String words = name.getText().toString();
        if (words.trim().isEmpty()) {
            nameError.setVisibility(View.VISIBLE);
            return;
        }
        JSONObject from = template(templates());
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
