package com.checkmemo.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.util.TypedValue;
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

    private static final long UNDO_ROW_ID = -1L, FOLD_ROW_ID = -2L;

    /** By the size in Looks: the words in sp, the small boxes in sp, and the least height of a row in dp. */
    private static final int[] TEXT = {13, 15, 18}, TAG = {11, 12, 14}, ROW = {36, 44, 52};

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
            if (!"edit_item".equals(intent.getStringExtra(EXTRA_OP))) {
                run(ctx, intent);
                return;
            }
            // Not at once: while the app is still starting for this tap, Android may not let it open a window
            PendingResult wait = goAsync();
            MAIN.post(() -> {
                try {
                    run(ctx, intent);
                } finally {
                    wait.finish();
                }
            });
            return;
        }
        String action = intent.getAction();
        if (ACTION_NEW_DAY.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            updateAll(ctx);
            return;
        }
        super.onReceive(ctx, intent);
    }

    /** Does what a tap asks for. Without an EXTRA_OP it does nothing. */
    static void run(Context ctx, Intent intent) {
        String op = intent.getStringExtra(EXTRA_OP);
        if (op == null) return;
        int widget = intent.getIntExtra(EXTRA_WIDGET, 0);
        long doc = intent.getLongExtra(EXTRA_DOC, -1), id = intent.getLongExtra(EXTRA_ID, 0);
        switch (op) {
            case "peek":
                peek(ctx.getApplicationContext(), widget, id);
                return;
            case "edit_item":
                ctx.startActivity(new Intent(ctx, AddActivity.class)
                        .putExtra(AddActivity.EXTRA_EDIT_ID, id)
                        .putExtra(EXTRA_DOC, doc)
                        .putExtra(EXTRA_WIDGET, widget)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                return;
            case "edit_mode":
                Store.toggleWidgetEdit(ctx, widget);
                break;
            case "fold":
                Store.toggleWidgetOpen(ctx, widget);
                break;
            default:
                Store.edit(ctx, s -> State.apply(s, doc, op, id, System.currentTimeMillis()));
        }
        updateAll(ctx);
    }

    private static final Peek PEEK = new Peek();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /**
     * Shows the target date of a memo for a moment. Not with goAsync(): the taps on other items would wait until it is over.
     * shortcut: when the process is ended meanwhile, the date stays until the next update; use an alarm if that is ever seen.
     */
    private static void peek(Context ctx, int widgetId, long item) {
        int turn = PEEK.tap(widgetId, item);
        // Also takes back the one that another tap left open, in whichever widget it is
        updateAll(ctx);
        if (PEEK.shows(widgetId, item)) MAIN.postDelayed(() -> {
            if (PEEK.end(turn)) update(ctx, widgetId);
        }, Peek.SHOW_MS);
    }

    private static void update(Context ctx, int widgetId) {
        AppWidgetManager.getInstance(ctx).updateAppWidget(widgetId, build(ctx, Store.load(ctx), widgetId));
    }

    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        Store.edit(ctx, s -> State.purgeExpired(s, LocalDate.now(), System.currentTimeMillis()));
        JSONObject s = Store.load(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, MemoWidget.class));
        for (int id : ids) mgr.updateAppWidget(id, build(ctx, s, id));
        if (ids.length > 0) wakeAtMidnight(ctx);
    }

    /** The labels of dates change with the date. Not an exact alarm: it may come a little late while the phone sleeps. */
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
        Th t = Th.of(ctx, widgetId);
        boolean edit = Store.widgetEdit(ctx, widgetId);
        JSONArray items = State.items(doc);
        String pkg = ctx.getPackageName();

        RemoteViews v = new RemoteViews(pkg, R.layout.widget);
        t.background(v, android.R.id.background, Th.ROOT, Th.GROUND);
        t.color(v, R.id.title, "setTextColor", Th.INK);
        t.color(v, R.id.empty, "setTextColor", Th.SOFT);

        // the empty places open the app; not the rows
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

        // pencil: edit mode on/off; in edit mode it is a check, and the button of the settings shows
        v.setOnClickPendingIntent(R.id.btn_edit, broadcast(ctx, "edit_mode", widgetId, docId));
        t.background(v, R.id.btn_edit, edit ? Th.DISC_ACC : Th.DISC_TRK, edit ? Th.ACCENT : Th.TRACK);
        v.setImageViewResource(R.id.btn_edit, edit ? R.drawable.ic_check : R.drawable.ic_edit);
        t.color(v, R.id.btn_edit, "setColorFilter", edit ? Th.ON_ACCENT : Th.INK);
        v.setContentDescription(R.id.btn_edit, ctx.getString(edit ? R.string.done : R.string.edit));

        v.setViewVisibility(R.id.btn_theme, edit ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.btn_theme, window(ctx, LookActivity.class, widgetId, docId));
        t.background(v, R.id.btn_theme, Th.DISC_TRK, Th.TRACK);
        t.color(v, R.id.btn_theme, "setColorFilter", Th.INK);

        // the rows
        RemoteViews.RemoteCollectionItems.Builder rows = new RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(4);
        JSONObject look = Store.look(ctx, widgetId);
        int size = look.optInt("size");
        int press = Looks.noWidgetMotion(Store.looks(ctx)) ? 0 : R.drawable.row_press;
        if (edit) {
            // always all of them, in the order that is saved
            rows.addItem(UNDO_ROW_ID, undoRow(ctx, doc, t, press));
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it != null) rows.addItem(it.optLong("id"), editRow(ctx, it, i, items.length(), t, size));
            }
        } else {
            int checked = look.optInt("checked"), count = Looks.checkedCount(items);
            int day = Looks.day(Store.looks(ctx));
            boolean open = Store.widgetOpen(ctx, widgetId);
            for (JSONObject it : Looks.arrange(items, checked, open)) {
                long id = it.optLong("id");
                rows.addItem(id, row(ctx, it, t, size, look.optBoolean("strike"), day, PEEK.shows(widgetId, id), press));
            }
            if (checked == Looks.HIDE && count > 0) rows.addItem(FOLD_ROW_ID, foldRow(ctx, count, open, t, size, press));
        }
        v.setRemoteAdapter(R.id.list, rows.build());
        v.setEmptyView(R.id.list, R.id.empty);

        // All rows share one intent. In edit mode it is a window, which can always open the input window.
        // Otherwise a broadcast: through a window, quick ticks get lost while the phone is busy
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
        v.setPendingIntentTemplate(R.id.list, edit
                ? PendingIntent.getActivity(ctx, 0, intent(ctx, ActionActivity.class, "row", widgetId, docId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION), flags)
                : PendingIntent.getBroadcast(ctx, 0, intent(ctx, MemoWidget.class, "row", widgetId, docId).setAction(ACTION_OP)
                        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND), flags));
        return v;
    }

    private static int px(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    private static void size(RemoteViews r, int viewId, int sp) {
        r.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, sp);
    }

    /** The last row of a widget that hides checked items. */
    private static RemoteViews foldRow(Context ctx, int count, boolean open, Th t, int size, int press) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_fold);
        r.setTextViewText(R.id.fold, open ? "체크한 항목 숨기기" : "체크한 항목 " + count + "개 보기");
        t.color(r, R.id.fold, "setTextColor", Th.SOFT);
        size(r, R.id.fold, TEXT[size]);
        r.setInt(R.id.fold, "setBackgroundResource", press);
        r.setOnClickFillInIntent(R.id.fold, fill("fold", 0));
        return r;
    }

    /** The words of a checked item, with a line through them. */
    static CharSequence struck(String text) {
        SpannableString s = new SpannableString(text);
        s.setSpan(new StrikethroughSpan(), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /** peeked: the days that are left and the date change places. press: what a touch shows, or 0. */
    private static RemoteViews row(Context ctx, JSONObject it, Th t, int size, boolean strike, int day, boolean peeked, int press) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item);
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        size(r, R.id.text, TEXT[size]);
        size(r, R.id.dday_right, TEXT[size]);
        size(r, R.id.tag, TAG[size]);
        r.setInt(R.id.row, "setMinimumHeight", px(ctx, ROW[size]));
        LocalDate due = DDay.due(it), today = LocalDate.now();
        String dday = due == null ? "" : DDay.label(due, today, DDay.style(DDay.low(it), day, peeked));
        // A check item has it in faint words at the end, a plain memo in a box before the words. Or it is below them
        boolean check = State.isCheck(it), now = today.equals(due), below = due != null && DDay.low(it);
        for (int low : new int[]{R.id.dday_below, R.id.dday_peek}) {
            r.setViewVisibility(low, below && check == (low == R.id.dday_below) ? View.VISIBLE : View.GONE);
            r.setTextViewText(low, dday);
            size(r, low, TAG[size]);
            t.color(r, low, "setTextColor", now ? Th.INK : Th.SOFT);
        }
        r.setViewVisibility(R.id.dday_right, due != null && !below && check ? View.VISIBLE : View.GONE);
        r.setTextViewText(R.id.dday_right, dday);
        t.color(r, R.id.dday_right, "setTextColor", Th.SOFT);
        // The mark ticks a check item, the date of a plain memo changes for a moment, and the words open the input window.
        // All of them are always set: the view may have shown another item before, and would still answer for that one
        long id = it.optLong("id");
        boolean peeks = !check && due != null, tag = check ? State.word(it, it.optBoolean("check")) != null : peeks && !below;
        boolean box = check && !tag;
        // With a word for both states, the home screen changes them by itself
        String onWord = State.word(it, true), offWord = State.word(it, false);
        boolean pair = check && onWord != null && offWord != null;
        for (int view : new int[]{R.id.tag_day, R.id.tag_night}) {
            r.setViewVisibility(view, pair ? View.VISIBLE : View.GONE);
            r.setInt(view, "setBackgroundResource", press == 0 ? R.drawable.tag_pill : R.drawable.tag_pill_press);
            r.setCompoundButtonChecked(view, it.optBoolean("check"));
            r.setOnCheckedChangeResponse(view, RemoteViews.RemoteResponse.fromFillInIntent(fill("toggle", id)));
            size(r, view, TAG[size]);
            if (pair) t.words(ctx, r, view, view == R.id.tag_night, onWord, offWord);
            r.setContentDescription(view, text + ", " + onWord + "/" + offWord);
        }
        r.setViewVisibility(R.id.box, box ? View.VISIBLE : View.GONE);
        r.setViewVisibility(R.id.tag_zone, tag && !pair ? View.VISIBLE : View.GONE);
        r.setInt(R.id.box, "setBackgroundResource", press);
        r.setCompoundButtonChecked(R.id.box, it.optBoolean("check"));
        r.setOnCheckedChangeResponse(R.id.box, RemoteViews.RemoteResponse.fromFillInIntent(fill("toggle", id)));
        r.setContentDescription(R.id.box, text);
        t.tick(r, R.id.box);
        r.setInt(R.id.tag_zone, "setBackgroundResource", press);
        r.setOnClickFillInIntent(R.id.tag_zone, fill(check ? "toggle" : "peek", id));
        r.setInt(R.id.words, "setBackgroundResource", press);
        r.setViewPadding(R.id.words, box || tag ? 0 : px(ctx, 18), px(ctx, 4), 0, px(ctx, 4));
        r.setOnClickFillInIntent(R.id.words, fill("edit_item", id));
        r.setContentDescription(R.id.words, "수정, " + text + (check && due != null ? ", " + dday : ""));
        r.setInt(R.id.dday_peek, "setBackgroundResource", press);
        r.setOnClickFillInIntent(R.id.dday_peek, fill("peek", id));
        r.setContentDescription(R.id.dday_peek, text + ", " + dday);
        if (!check) {
            r.setTextViewText(R.id.tag, dday);
            t.background(r, R.id.tag, now ? Th.TAG_ON : Th.TAG_OFF, now ? Th.ACCENT : Th.TRACK);
            t.color(r, R.id.tag, "setTextColor", now ? Th.ON_ACCENT : Th.INK);
            t.color(r, R.id.text, "setTextColor", Th.INK);
            r.setContentDescription(R.id.tag_zone, text + ", " + dday);
            return r;
        }
        boolean on = it.optBoolean("check");
        if (on && strike) r.setTextViewText(R.id.text, struck(text));
        String word = State.word(it, on);
        if (word != null) {
            r.setTextViewText(R.id.tag, word);
            t.background(r, R.id.tag, on ? Th.TAG_ON : Th.TAG_OFF, on ? Th.ACCENT : Th.TRACK);
            t.color(r, R.id.tag, "setTextColor", on ? Th.ON_ACCENT : Th.INK);
        }
        t.color(r, R.id.text, "setTextColor", on ? Th.SOFT : Th.INK);
        if (word != null) r.setContentDescription(R.id.tag_zone, text + ", " + word);
        return r;
    }

    private static RemoteViews editRow(Context ctx, JSONObject it, int index, int count, Th t, int size) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_edit);
        long id = it.optLong("id");
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        size(r, R.id.text, TEXT[size]);
        t.color(r, R.id.text, "setTextColor", Th.INK);
        t.color(r, R.id.pencil, "setColorFilter", Th.SOFT);
        int[] ctl = {R.id.del, R.id.up, R.id.down};
        for (int c : ctl) {
            t.background(r, c, Th.CTL, Th.TRACK);
            t.color(r, c, "setColorFilter", Th.INK);
        }
        r.setContentDescription(R.id.del, "삭제, " + text);
        r.setContentDescription(R.id.words, "수정, " + text);
        r.setContentDescription(R.id.up, "위로, " + text);
        r.setContentDescription(R.id.down, "아래로, " + text);
        r.setOnClickFillInIntent(R.id.del, fill("remove", id));
        r.setOnClickFillInIntent(R.id.words, fill("edit_item", id));
        boolean canUp = index > 0, canDown = index < count - 1;
        r.setInt(R.id.up, "setImageAlpha", canUp ? 255 : 70);
        r.setInt(R.id.down, "setImageAlpha", canDown ? 255 : 70);
        // Always set: the view may have shown another item before, and would still move that one
        r.setOnClickFillInIntent(R.id.up, canUp ? fill("up", id) : new Intent());
        r.setOnClickFillInIntent(R.id.down, canDown ? fill("down", id) : new Intent());
        return r;
    }

    private static RemoteViews undoRow(Context ctx, JSONObject doc, Th t, int press) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_undo);
        undoButton(r, R.id.undo, R.id.undo_icon, R.id.undo_text, "undo", State.canUndo(doc), t, press);
        undoButton(r, R.id.redo, R.id.redo_icon, R.id.redo_text, "redo", State.canRedo(doc), t, press);
        return r;
    }

    private static void undoButton(RemoteViews r, int button, int icon, int text, String op, boolean can, Th t, int press) {
        t.color(r, text, "setTextColor", can ? Th.INK : Th.SOFT);
        t.color(r, icon, "setColorFilter", can ? Th.INK : Th.SOFT);
        r.setInt(icon, "setImageAlpha", can ? 255 : 110);
        r.setInt(button, "setBackgroundResource", can ? press : 0);
        if (can) r.setOnClickFillInIntent(button, fill(op, 0));
    }
}
