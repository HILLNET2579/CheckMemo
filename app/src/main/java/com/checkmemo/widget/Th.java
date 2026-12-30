package com.checkmemo.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.LineHeightSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.TextAppearanceSpan;
import android.widget.RemoteViews;

import org.json.JSONObject;

/**
 * The chosen theme. A preset takes its drawables and colors by theme index, and its night colors from values-night.
 * A saved theme takes the drawables of the first preset and tints them.
 */
final class Th {
    private final int t;
    private final Palette custom;
    private final String name;

    /** ref: the name of a theme, as in Looks. */
    Th(JSONObject looks, String ref) {
        JSONObject saved = Looks.theme(looks, ref);
        custom = Palette.of(saved);
        t = saved == null ? preset(ref) : 0;
        name = saved == null ? NAMES[t] : saved.optString("name");
    }

    /** The theme of a widget; 0 stands for the app. */
    static Th of(Context ctx, int widgetId) {
        return new Th(Store.looks(ctx), Store.look(ctx, widgetId).optString("theme"));
    }

    String name() {
        return name;
    }

    /** A color by its role: one of the color arrays below. */
    int color(Context ctx, int[] role) {
        return custom != null ? pick(role) : ctx.getColor(role[t]);
    }

    /** Sets a color of a widget view with a method that takes a color. */
    void color(RemoteViews v, int viewId, String method, int[] role) {
        if (custom != null) v.setInt(viewId, method, pick(role));
        else v.setColor(viewId, method, role[t]);
    }

    /** Sets a background of a widget view; role is the color that it is drawn with. */
    void background(RemoteViews v, int viewId, int[] drawable, int[] role) {
        v.setInt(viewId, "setBackgroundResource", drawable[t]);
        v.setColorStateList(viewId, "setBackgroundTintList", custom != null ? ColorStateList.valueOf(pick(role)) : (ColorStateList) null);
    }

    /** Sets the colors of a CheckBox with tick_box and tick_mark for both of its states. */
    void tick(RemoteViews v, int viewId) {
        if (custom != null) {
            v.setColorStateList(viewId, "setButtonTintList", checked(custom.accent, custom.soft));
            v.setColorStateList(viewId, "setForegroundTintList", ColorStateList.valueOf(custom.onAccent));
        } else {
            v.setColorStateList(viewId, "setButtonTintList", TICK[t]);
            v.setColorStateList(viewId, "setForegroundTintList", ON_ACCENT[t]);
        }
    }

    /** Sets the words of a tag_check, and the colors for both of its states. */
    void words(Context ctx, RemoteViews v, int viewId, boolean night, String on, String off) {
        Configuration c = new Configuration(ctx.getResources().getConfiguration());
        c.uiMode = c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        Context in = ctx.createConfigurationContext(c);
        v.setTextViewText(viewId, both(on, off, color(in, ON_ACCENT), color(in, INK)));
        if (custom != null) v.setColorStateList(viewId, "setBackgroundTintList", checked(custom.accent, custom.track));
        else v.setColorStateList(viewId, "setBackgroundTintList", PILL[t]);
    }

    private static ColorStateList checked(int on, int off) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{on, off});
    }

    /**
     * Two words in the same place, of which the state shows one: the home screen changes them by itself, before the app has started.
     * Each stands on a line that takes no height. The empty line above moves them down to where a single line would stand.
     */
    private static CharSequence both(String on, String off, int onColor, int offColor) {
        SpannableString s = new SpannableString("\n" + on + "\n" + off);
        int two = on.length() + 2;
        s.setSpan(new RelativeSizeSpan(0.68f), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new LineHeightSpan.Standard(1), 1, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new TextAppearanceSpan(null, 0, 0, checked(onColor, 0), null), 1, two, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new TextAppearanceSpan(null, 0, 0, checked(0, offColor), null), two, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private int pick(int[] role) {
        if (role == GROUND) return custom.ground;
        if (role == INK) return custom.ink;
        if (role == SOFT) return custom.soft;
        if (role == BOX) return custom.box;
        if (role == ACCENT) return custom.accent;
        if (role == ON_ACCENT) return custom.onAccent;
        return custom.track;
    }

    static final String[] NAMES = {"아이보리", "화이트", "세이지", "블루"};

    static final int[] ROOT = {R.drawable.bg_root_t0, R.drawable.bg_root_t1, R.drawable.bg_root_t2, R.drawable.bg_root_t3};
    static final int[] DISC_ACC = {R.drawable.disc_acc_t0, R.drawable.disc_acc_t1, R.drawable.disc_acc_t2, R.drawable.disc_acc_t3};
    static final int[] DISC_TRK = {R.drawable.disc_trk_t0, R.drawable.disc_trk_t1, R.drawable.disc_trk_t2, R.drawable.disc_trk_t3};
    static final int[] TAG_ON = {R.drawable.tag_on_t0, R.drawable.tag_on_t1, R.drawable.tag_on_t2, R.drawable.tag_on_t3};
    static final int[] TAG_OFF = {R.drawable.tag_off_t0, R.drawable.tag_off_t1, R.drawable.tag_off_t2, R.drawable.tag_off_t3};
    private static final int[] TICK = {R.color.tick_t0, R.color.tick_t1, R.color.tick_t2, R.color.tick_t3};
    private static final int[] PILL = {R.color.pill_t0, R.color.pill_t1, R.color.pill_t2, R.color.pill_t3};
    static final int[] CTL = {R.drawable.ctl_t0, R.drawable.ctl_t1, R.drawable.ctl_t2, R.drawable.ctl_t3};

    static final int[] GROUND = {R.color.t0_ground, R.color.t1_ground, R.color.t2_ground, R.color.t3_ground};
    static final int[] INK = {R.color.t0_ink, R.color.t1_ink, R.color.t2_ink, R.color.t3_ink};
    static final int[] SOFT = {R.color.t0_soft, R.color.t1_soft, R.color.t2_soft, R.color.t3_soft};
    static final int[] BOX = {R.color.t0_box, R.color.t1_box, R.color.t2_box, R.color.t3_box};
    static final int[] ACCENT = {R.color.t0_accent, R.color.t1_accent, R.color.t2_accent, R.color.t3_accent};
    static final int[] ON_ACCENT = {R.color.t0_on_accent, R.color.t1_on_accent, R.color.t2_on_accent, R.color.t3_on_accent};
    static final int[] TRACK = {R.color.t0_track, R.color.t1_track, R.color.t2_track, R.color.t3_track};

    private static int preset(String ref) {
        for (int i = 0; i < NAMES.length; i++) if (String.valueOf(i).equals(ref)) return i;
        return 0;
    }
}
