package com.checkmemo.widget;

import android.app.AlarmManager;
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

import java.time.LocalDate;
import java.time.ZoneId;

/** The home screen widget. Taps on buttons and rows come back here as broadcasts. */
public class MemoWidget extends AppWidgetProvider {

    static final String ACTION_OP = "com.checkmemo.widget.OP";
    private static final String ACTION_NEW_DAY = "com.checkmemo.widget.NEW_DAY";
    static final String EXTRA_OP = "op";
    static final String EXTRA_ID = "id";
    static final String EXTRA_DOC = "doc";
    static final String EXTRA_WIDGET = "widget";

    private static final long UNDO_ROW_ID = -1L;

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx);
    }

    @Override
    public void onDeleted(Context ctx, int[] ids) {
        for (int id : ids) Store.forgetWidget(ctx, id);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (ACTION_OP.equals(intent.getAction())) {
            String op = intent.getStringExtra(EXTRA_OP);
            if (op == null) return;
            if (op.equals("edit_mode")) {
                Store.toggleWidgetEdit(ctx, intent.getIntExtra(EXTRA_WIDGET, 0));
            } else {
                long doc = intent.getLongExtra(EXTRA_DOC, -1), id = intent.getLongExtra(EXTRA_ID, 0);
                Store.edit(ctx, s -> State.apply(s, doc, op, id, System.currentTimeMillis()));
            }
            updateAll(ctx);
            return;
        }
        String action = intent.getAction();
        if (ACTION_NEW_DAY.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            updateAll(ctx);
            return;
        }
        super.onReceive(ctx, intent);
    }

    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        Store.edit(ctx, s -> State.purgeExpired(s, LocalDate.now(), System.currentTimeMillis()));
        JSONObject s = Store.load(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, MemoWidget.class));
        for (int id : ids) mgr.updateAppWidget(id, build(ctx, s, id));
        if (ids.length > 0) wakeAtMidnight(ctx);
    }

    /** The D-day labels change with the date. Not an exact alarm: it may come a little late while the phone sleeps. */
    private static void wakeAtMidnight(Context ctx) {
        PendingIntent wake = PendingIntent.getBroadcast(ctx, 0, new Intent(ctx, MemoWidget.class).setAction(ACTION_NEW_DAY),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        ctx.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC, midnight + 1000, wake);
    }

    /** An intent of one widget. The data makes it differ from the same button of another widget. */
    private static Intent intent(Context ctx, Class<?> to, String what, int widgetId, long docId) {
        return new Intent(ctx, to).setData(Uri.parse("checkmemo://" + widgetId + "/" + what))
                .putExtra(EXTRA_WIDGET, widgetId).putExtra(EXTRA_DOC, docId);
    }

    /** Opens the app as its icon does. */
    private static Intent app(Context ctx) {
        return new Intent(ctx, MainActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private static PendingIntent window(Context ctx, Class<?> to, int widgetId, long docId) {
        Intent i = intent(ctx, to, "open", widgetId, docId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent broadcast(Context ctx, String op, int widgetId, long docId) {
        Intent i = intent(ctx, MemoWidget.class, op, widgetId, docId).setAction(ACTION_OP).putExtra(EXTRA_OP, op);
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Intent fill(String op, long id) {
        return new Intent().putExtra(EXTRA_OP, op).putExtra(EXTRA_ID, id);
    }

    private static RemoteViews build(Context ctx, JSONObject s, int widgetId) {
        JSONObject doc = State.docOrFirst(s, Store.widgetDoc(ctx, widgetId));
        long docId = doc.optLong("id");
        Th t = new Th(s);
        boolean edit = Store.widgetEdit(ctx, widgetId);
        JSONArray items = State.items(doc);
        String pkg = ctx.getPackageName();

        RemoteViews v = new RemoteViews(pkg, R.layout.widget);
        t.background(v, android.R.id.background, Th.ROOT, Th.GROUND);
        t.color(v, R.id.title, "setTextColor", Th.INK);
        t.color(v, R.id.empty, "setTextColor", Th.SOFT);

        // the empty places open the app; a plain memo does not answer to a tap
        v.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(ctx, 0, app(ctx),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // the title is the document's name; it opens the list of documents
        String name = doc.optString("name");
        v.setTextViewText(R.id.title, name + " ▾");
        v.setContentDescription(R.id.title, name + ", " + ctx.getString(R.string.pick_doc));
        v.setOnClickPendingIntent(R.id.title, window(ctx, DocPickActivity.class, widgetId, docId));

        // + opens the input window
        v.setOnClickPendingIntent(R.id.btn_add, window(ctx, AddActivity.class, widgetId, docId));
        t.background(v, R.id.btn_add, Th.DISC_ACC, Th.ACCENT);
        t.color(v, R.id.btn_add, "setColorFilter", Th.ON_ACCENT);

        // pencil: edit mode on/off; in edit mode it is a check, and the theme button shows
        v.setOnClickPendingIntent(R.id.btn_edit, broadcast(ctx, "edit_mode", widgetId, docId));
        t.background(v, R.id.btn_edit, edit ? Th.DISC_ACC : Th.DISC_TRK, edit ? Th.ACCENT : Th.TRACK);
        v.setImageViewResource(R.id.btn_edit, edit ? R.drawable.ic_check : R.drawable.ic_edit);
        t.color(v, R.id.btn_edit, "setColorFilter", edit ? Th.ON_ACCENT : Th.INK);
        v.setContentDescription(R.id.btn_edit, ctx.getString(edit ? R.string.done : R.string.edit));

        v.setViewVisibility(R.id.btn_theme, edit ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.btn_theme, window(ctx, ThemeActivity.class, widgetId, docId));
        t.background(v, R.id.btn_theme, Th.DISC_TRK, Th.TRACK);
        t.color(v, R.id.btn_theme, "setColorFilter", Th.INK);
        v.setContentDescription(R.id.btn_theme, ctx.getString(R.string.theme) + ": " + t.name());

        // the rows
        RemoteViews.RemoteCollectionItems.Builder rows = new RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(3);
        if (edit) rows.addItem(UNDO_ROW_ID, undoRow(ctx, doc, t));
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
            Intent a = intent(ctx, ActionActivity.class, "row", widgetId, docId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            template = PendingIntent.getActivity(ctx, 0, a, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        } else {
            Intent b = intent(ctx, MemoWidget.class, "row", widgetId, docId).setAction(ACTION_OP);
            template = PendingIntent.getBroadcast(ctx, 0, b, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        }
        v.setPendingIntentTemplate(R.id.list, template);
        return v;
    }

    private static RemoteViews row(Context ctx, JSONObject it, Th t) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item);
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        LocalDate due = DDay.due(it), today = LocalDate.now();
        String dday = due == null ? "" : DDay.label(due, today);
        // a plain memo has it in a box before the words, and a check item has faint words at the end
        boolean check = State.isCheck(it), now = today.equals(due);
        r.setViewVisibility(R.id.dday_left, due != null && !check ? View.VISIBLE : View.GONE);
        r.setTextViewText(R.id.dday_left, dday);
        t.background(r, R.id.dday_left, now ? Th.TAG_ON : Th.TAG_OFF, now ? Th.ACCENT : Th.TRACK);
        t.color(r, R.id.dday_left, "setTextColor", now ? Th.ON_ACCENT : Th.INK);
        r.setViewVisibility(R.id.dday_right, due != null && check ? View.VISIBLE : View.GONE);
        r.setTextViewText(R.id.dday_right, dday);
        t.color(r, R.id.dday_right, "setTextColor", Th.SOFT);
        // only a check item answers to a tap
        r.setInt(R.id.row, "setBackgroundResource", check ? R.drawable.row_press : 0);
        if (!check) {
            r.setViewVisibility(R.id.mark, View.GONE);
            t.color(r, R.id.text, "setTextColor", Th.INK);
            return r;
        }
        boolean on = it.optBoolean("check");
        String word = State.word(it, on);
        r.setViewVisibility(R.id.mark, View.VISIBLE);
        if (word == null) {
            r.setViewVisibility(R.id.box, View.VISIBLE);
            r.setViewVisibility(R.id.tag, View.GONE);
            t.background(r, R.id.box, on ? Th.BOX_ON : Th.BOX_OFF, on ? Th.ACCENT : Th.SOFT);
            r.setInt(R.id.box, "setImageAlpha", on ? 255 : 0);
            t.color(r, R.id.box, "setColorFilter", Th.ON_ACCENT);
        } else {
            r.setViewVisibility(R.id.box, View.GONE);
            r.setViewVisibility(R.id.tag, View.VISIBLE);
            r.setTextViewText(R.id.tag, word);
            t.background(r, R.id.tag, on ? Th.TAG_ON : Th.TAG_OFF, on ? Th.ACCENT : Th.TRACK);
            t.color(r, R.id.tag, "setTextColor", on ? Th.ON_ACCENT : Th.INK);
        }
        t.color(r, R.id.text, "setTextColor", on ? Th.SOFT : Th.INK);
        String state = word != null ? word : (on ? "체크됨" : "체크 안 됨");
        r.setContentDescription(R.id.row, text + ", " + state + (due == null ? "" : ", " + dday));
        r.setOnClickFillInIntent(R.id.row, fill("toggle", it.optLong("id")));
        return r;
    }

    private static RemoteViews editRow(Context ctx, JSONObject it, int index, int count, Th t) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_edit);
        long id = it.optLong("id");
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        t.color(r, R.id.text, "setTextColor", Th.INK);
        t.color(r, R.id.pencil, "setColorFilter", Th.SOFT);
        int[] ctl = {R.id.del, R.id.up, R.id.down};
        for (int c : ctl) {
            t.background(r, c, Th.CTL, Th.TRACK);
            t.color(r, c, "setColorFilter", Th.INK);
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

    private static RemoteViews undoRow(Context ctx, JSONObject doc, Th t) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_undo);
        undoButton(r, R.id.undo, R.id.undo_icon, R.id.undo_text, "undo", State.canUndo(doc), t);
        undoButton(r, R.id.redo, R.id.redo_icon, R.id.redo_text, "redo", State.canRedo(doc), t);
        return r;
    }

    private static void undoButton(RemoteViews r, int button, int icon, int text, String op, boolean can, Th t) {
        t.color(r, text, "setTextColor", can ? Th.INK : Th.SOFT);
        t.color(r, icon, "setColorFilter", can ? Th.INK : Th.SOFT);
        r.setInt(icon, "setImageAlpha", can ? 255 : 110);
        r.setInt(button, "setBackgroundResource", can ? R.drawable.row_press : 0);
        if (can) r.setOnClickFillInIntent(button, fill(op, 0));
    }
}
