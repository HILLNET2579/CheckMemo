package com.checkmemo.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

/** The home screen widget. Taps on buttons and rows come back here as broadcasts. */
public class MemoWidget extends AppWidgetProvider {

    static final String ACTION_OP = "com.checkmemo.widget.OP";
    static final String EXTRA_OP = "op";
    static final String EXTRA_ID = "id";

    private static final long UNDO_ROW_ID = -1L;

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(ctx));
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (ACTION_OP.equals(intent.getAction())) {
            String op = intent.getStringExtra(EXTRA_OP);
            if (op != null) {
                Store.apply(ctx, op, intent.getLongExtra(EXTRA_ID, 0));
                updateAll(ctx);
            }
            return;
        }
        super.onReceive(ctx, intent);
    }

    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, MemoWidget.class));
        RemoteViews views = build(ctx);
        for (int id : ids) mgr.updateAppWidget(id, views);
    }

    private static PendingIntent broadcast(Context ctx, String op, int code) {
        Intent i = new Intent(ctx, MemoWidget.class).setAction(ACTION_OP).putExtra(EXTRA_OP, op);
        i.setData(Uri.parse("checkmemo://op/" + op));
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Intent fill(String op, long id) {
        return new Intent().putExtra(EXTRA_OP, op).putExtra(EXTRA_ID, id);
    }

    private static void tintIcon(RemoteViews v, int viewId, int colorRes) {
        v.setColor(viewId, "setColorFilter", colorRes);
    }

    static RemoteViews build(Context ctx) {
        JSONObject s = Store.load(ctx);
        int t = Th.clamp(s.optInt("theme"));
        boolean edit = s.optBoolean("edit");
        JSONArray items = Store.items(s);
        String pkg = ctx.getPackageName();

        RemoteViews v = new RemoteViews(pkg, R.layout.widget);
        v.setInt(android.R.id.background, "setBackgroundResource", Th.ROOT[t]);
        v.setColor(R.id.title, "setTextColor", Th.INK[t]);
        v.setColor(R.id.empty, "setTextColor", Th.SOFT[t]);

        // + opens the input window
        Intent add = new Intent(ctx, AddActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        v.setOnClickPendingIntent(R.id.btn_add, PendingIntent.getActivity(ctx, 1, add, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        v.setInt(R.id.btn_add, "setBackgroundResource", Th.DISC_ACC[t]);
        tintIcon(v, R.id.btn_add, Th.ON_ACCENT[t]);

        // pencil: edit mode on/off; in edit mode it is a check, and the theme button shows
        v.setOnClickPendingIntent(R.id.btn_edit, broadcast(ctx, "edit_mode", 2));
        v.setInt(R.id.btn_edit, "setBackgroundResource", edit ? Th.DISC_ACC[t] : Th.DISC_TRK[t]);
        v.setImageViewResource(R.id.btn_edit, edit ? R.drawable.ic_check : R.drawable.ic_edit);
        tintIcon(v, R.id.btn_edit, edit ? Th.ON_ACCENT[t] : Th.INK[t]);
        v.setContentDescription(R.id.btn_edit, ctx.getString(edit ? R.string.done : R.string.edit));

        v.setViewVisibility(R.id.btn_theme, edit ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.btn_theme, broadcast(ctx, "theme", 3));
        v.setInt(R.id.btn_theme, "setBackgroundResource", Th.DISC_TRK[t]);
        tintIcon(v, R.id.btn_theme, Th.INK[t]);
        v.setContentDescription(R.id.btn_theme, ctx.getString(R.string.theme) + ": " + Th.NAMES[t]);

        // the rows
        RemoteViews.RemoteCollectionItems.Builder rows = new RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(3);
        if (edit) rows.addItem(UNDO_ROW_ID, undoRow(ctx, s, t));
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            rows.addItem(it.optLong("id"), edit ? editRow(ctx, it, i, items.length(), t) : row(ctx, it, t));
        }
        v.setRemoteAdapter(R.id.list, rows.build());
        v.setEmptyView(R.id.list, R.id.empty);

        // Row taps: in edit mode they go through ActionActivity, which can also open the input window
        PendingIntent template;
        if (edit) {
            Intent a = new Intent(ctx, ActionActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            template = PendingIntent.getActivity(ctx, 4, a, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        } else {
            Intent b = new Intent(ctx, MemoWidget.class).setAction(ACTION_OP);
            template = PendingIntent.getBroadcast(ctx, 5, b, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        }
        v.setPendingIntentTemplate(R.id.list, template);
        return v;
    }

    private static RemoteViews row(Context ctx, JSONObject it, int t) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item);
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        if (!Store.isCheck(it)) {
            r.setViewVisibility(R.id.mark, View.GONE);
            r.setColor(R.id.text, "setTextColor", Th.INK[t]);
            return r;
        }
        boolean on = it.optBoolean("check");
        String word = Store.word(it, on);
        r.setViewVisibility(R.id.mark, View.VISIBLE);
        if (word == null) {
            r.setViewVisibility(R.id.box, View.VISIBLE);
            r.setViewVisibility(R.id.tag, View.GONE);
            r.setInt(R.id.box, "setBackgroundResource", on ? Th.BOX_ON[t] : Th.BOX_OFF[t]);
            r.setInt(R.id.box, "setImageAlpha", on ? 255 : 0);
            tintIcon(r, R.id.box, Th.ON_ACCENT[t]);
        } else {
            r.setViewVisibility(R.id.box, View.GONE);
            r.setViewVisibility(R.id.tag, View.VISIBLE);
            r.setTextViewText(R.id.tag, word);
            r.setInt(R.id.tag, "setBackgroundResource", on ? Th.TAG_ON[t] : Th.TAG_OFF[t]);
            r.setColor(R.id.tag, "setTextColor", on ? Th.ON_ACCENT[t] : Th.INK[t]);
        }
        r.setColor(R.id.text, "setTextColor", on ? Th.SOFT[t] : Th.INK[t]);
        String state = word != null ? word : (on ? "체크됨" : "체크 안 됨");
        r.setContentDescription(R.id.row, text + ", " + state);
        r.setOnClickFillInIntent(R.id.row, fill("toggle", it.optLong("id")));
        return r;
    }

    private static RemoteViews editRow(Context ctx, JSONObject it, int index, int count, int t) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_edit);
        long id = it.optLong("id");
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        r.setColor(R.id.text, "setTextColor", Th.INK[t]);
        tintIcon(r, R.id.pencil, Th.SOFT[t]);
        int[] ctl = {R.id.del, R.id.up, R.id.down};
        for (int c : ctl) {
            r.setInt(c, "setBackgroundResource", Th.CTL[t]);
            tintIcon(r, c, Th.INK[t]);
        }
        r.setContentDescription(R.id.del, "삭제, " + text);
        r.setContentDescription(R.id.words, "고치기, " + text);
        r.setContentDescription(R.id.up, "위로, " + text);
        r.setContentDescription(R.id.down, "아래로, " + text);
        r.setOnClickFillInIntent(R.id.del, fill("remove", id));
        r.setOnClickFillInIntent(R.id.words, fill("edit_item", id));
        boolean canUp = index > 0, canDown = index < count - 1;
        r.setInt(R.id.up, "setImageAlpha", canUp ? 255 : 70);
        r.setInt(R.id.down, "setImageAlpha", canDown ? 255 : 70);
        if (canUp) r.setOnClickFillInIntent(R.id.up, fill("up", id));
        if (canDown) r.setOnClickFillInIntent(R.id.down, fill("down", id));
        return r;
    }

    private static RemoteViews undoRow(Context ctx, JSONObject s, int t) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_undo);
        boolean has = s.optJSONArray("trash") != null && s.optJSONArray("trash").length() > 0;
        r.setColor(R.id.text, "setTextColor", has ? Th.INK[t] : Th.SOFT[t]);
        tintIcon(r, R.id.icon, has ? Th.INK[t] : Th.SOFT[t]);
        r.setInt(R.id.icon, "setImageAlpha", has ? 255 : 110);
        if (has) r.setOnClickFillInIntent(R.id.row, fill("undo", 0));
        return r;
    }
}
