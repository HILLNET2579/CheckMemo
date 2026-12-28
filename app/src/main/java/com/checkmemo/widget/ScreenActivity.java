package com.checkmemo.widget;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** A full screen of the app: a bar, a list that scrolls, and maybe a button at the bottom. It redraws when the data changes. */
abstract class ScreenActivity extends MemoActivity {

    private ScrollView scroll;
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> {
        if ("state".equals(key) || Store.LOOKS.equals(key)) runOnUiThread(this::redraw);
    };

    @Override
    protected void onCreate(Bundle state) {
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        super.onCreate(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Store.watch(this, watcher, true);
        MemoWidget.updateAll(this);
        redraw();
    }

    @Override
    protected void onPause() {
        Store.watch(this, watcher, false);
        super.onPause();
    }

    void redraw() {
        loadColors();
        show();
    }

    /** The color behind everything. */
    int backdrop() {
        return ground;
    }

    /** Builds the screen and hands it to setScreen(). */
    abstract void show();

    /** The next setScreen() begins at the top, not where the last one was scrolled to. */
    void toTop() {
        scroll = null;
    }

    void setScreen(View bar, View list, View bottom) {
        int y = scroll == null ? 0 : scroll.getScrollY();
        LinearLayout in = column();
        in.setPadding(dp(16), dp(8), dp(16), dp(16));
        in.addView(bar, match());
        scroll = new ScrollView(this);
        scroll.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        in.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (bottom != null) in.addView(bottom, margins(0, 12, 0, 0));

        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(backdrop());
        root.addView(in, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        ScrollView now = scroll;
        now.post(() -> now.scrollTo(0, y));

        int dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) c.setSystemBarsAppearance(Palette.contrast(backdrop(), 0xFF000000) > Palette.contrast(backdrop(), 0xFFFFFFFF) ? dark : 0, dark);
    }

    /** Asks the home screen to add a widget. Returns whether it can; if not, tells how to do it by hand. */
    boolean pin() {
        AppWidgetManager mgr = getSystemService(AppWidgetManager.class);
        if (mgr != null && mgr.isRequestPinAppWidgetSupported() && mgr.requestPinAppWidget(new ComponentName(this, MemoWidget.class), null, null)) return true;
        Toast.makeText(this, "홈 화면을 길게 눌러 위젯 목록에서 추가하세요", Toast.LENGTH_LONG).show();
        return false;
    }

    /** Keeps a document as a template under its name. One with that name is only replaced after a question. */
    void saveTemplate(JSONObject doc) {
        saveTemplate(doc, false);
    }

    private void saveTemplate(JSONObject doc, boolean replace) {
        Templates.Saved[] result = {null};
        Store.editLooks(this, l -> (result[0] = Templates.save(l, doc, replace)) == Templates.Saved.YES);
        switch (result[0]) {
            case YES: toast("템플릿으로 저장했어요"); break;
            case EMPTY: toast("저장할 항목이 없어요"); break;
            case FULL: toast("템플릿을 더 저장할 수 없어요"); break;
            case EXISTS:
                danger(new AlertDialog.Builder(this).setTitle("'" + doc.optString("name") + "' 템플릿을 바꿀까요?")
                        .setMessage("저장한 항목이 이 문서의 항목으로 바뀌며, 되돌릴 수 없어요.")
                        .setNegativeButton("취소", null)
                        .setPositiveButton("바꾸기", (x, w) -> saveTemplate(doc, true)).show(), AlertDialog.BUTTON_POSITIVE);
        }
    }

    /** A small rounded menu that opens from the upper right corner of its button. The trash icon makes an entry red. */
    void popup(View anchor, String[] names, int[] icons, Runnable[] actions) {
        LinearLayout p = column();
        p.setPadding(0, dp(8), 0, dp(8));
        p.setBackground(round(ground, dp(24), dp(1), box));
        p.setClipToOutline(true);
        PopupWindow w = new PopupWindow(p, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        for (int i = 0; i < names.length; i++) {
            Runnable action = actions[i];
            int color = icons[i] == R.drawable.ic_trash ? error : ink;
            TextView t = text(names[i], 17, color, false);
            Drawable icon = getDrawable(icons[i]).mutate();
            icon.setTint(color);
            icon.setBounds(0, 0, dp(22), dp(22));
            t.setCompoundDrawablesRelative(null, null, icon, null);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinWidth(dp(200));
            t.setMinHeight(dp(50));
            t.setPadding(dp(24), 0, dp(24), 0);
            t.setBackground(new RippleDrawable(ColorStateList.valueOf(track), null, new ColorDrawable(0xFFFFFFFF)));
            t.setOnClickListener(v -> {
                w.dismiss();
                action.run();
            });
            p.addView(t, match());
        }
        w.setElevation(dp(10));
        w.setOverlapAnchor(true);
        w.setAnimationStyle(noMotion() ? 0 : R.style.MemoPopup);
        p.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        w.showAsDropDown(anchor, anchor.getWidth() - p.getMeasuredWidth(), 0, Gravity.TOP | Gravity.START);
    }

    LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    LinearLayout bar(View start, View title, View end) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        if (start != null) b.addView(start);
        b.addView(title, weight());
        if (end != null) b.addView(end);
        return b;
    }

    TextView title(String s) {
        TextView t = text(s, 22, ink, true);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    ImageView icon(int drawable, String description) {
        ImageView v = new ImageView(this);
        v.setImageResource(drawable);
        v.setColorFilter(ink);
        v.setPadding(dp(12), dp(12), dp(12), dp(12));
        v.setContentDescription(description);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return press(v, 24);
    }

    /** The list with an add button as its last row, after the same line as between the rows. */
    LinearLayout withAddRow(View rows, boolean line, String s, View.OnClickListener tap) {
        LinearLayout list = column();
        list.addView(rows, match());
        View v = new View(this);
        v.setBackgroundColor(track);
        if (line) list.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        TextView add = press(text(s, 17, ink, false), 0);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setMinHeight(dp(60));
        add.setPadding(dp(4), 0, dp(4), 0);
        Drawable plus = getDrawable(R.drawable.ic_add).mutate();
        plus.setTint(ink);
        plus.setBounds(0, 0, dp(22), dp(22));
        add.setCompoundDrawablesRelative(plus, null, null, null);
        add.setCompoundDrawablePadding(dp(8));
        add.setOnClickListener(tap);
        list.addView(add, match());
        return list;
    }

    TextView bigButton(String s, View.OnClickListener tap) {
        TextView b = button(s, onAccent);
        b.setTextSize(17);
        b.setMinHeight(dp(52));
        b.setBackground(round(accent, dp(26), 0, 0));
        b.setOnClickListener(tap);
        // The words of the button are the opposite of the ink, and so is the touch
        b.setForeground(new RippleDrawable(touch(true), null, round(0xFFFFFFFF, dp(26), 0, 0)));
        return b;
    }
}
