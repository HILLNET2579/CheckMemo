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
import android.view.ViewGroup;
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
            String op = intent.getStringExtra(EXTRA_OP);
            if (op == null) return;
            if (op.equals("peek")) {
                peek(ctx.getApplicationContext(), intent.getIntExtra(EXTRA_WIDGET, 0), intent.getLongExtra(EXTRA_ID, 0));
                return;
            }
            if (op.equals("edit_mode")) {
                Store.toggleWidgetEdit(ctx, intent.getIntExtra(EXTRA_WIDGET, 0));
            } else if (op.equals("fold")) {
                Store.toggleWidgetOpen(ctx, intent.getIntExtra(EXTRA_WIDGET, 0));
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

    private static final Peek PEEK = new Peek();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /**
     * Shows the target date of a memo for a moment. Not with goAsync(): the taps on other items would wait until it is over.
     * shortcut: when the process is ended meanwhile, the date stays until the next update; use an alarm if that is ever seen.
     */
    private static void peek(Context ctx, int widgetId, long item) {
        int turn = PEEK.tap(widgetId, item);
        boolean in = PEEK.of(widgetId, item) == Peek.IN;
        // Also takes back the one that another tap left open, in whichever widget it is
        updateAll(ctx);
        int fade = Peek.FADE_MS + 50, out = in ? Peek.SHOW_MS : 0;
        if (in) {
            later(ctx, widgetId, turn, Peek.SHOWN, fade);
            later(ctx, widgetId, turn, Peek.OUT, out);
        }
        later(ctx, widgetId, turn, Peek.NONE, out + fade);
    }

    private static void later(Context ctx, int widgetId, int turn, int phase, int ms) {
        MAIN.postDelayed(() -> {
            if (PEEK.go(turn, phase)) update(ctx, widgetId);
        }, ms);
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
                .setViewTypeCount(6);
        JSONObject look = Store.look(ctx, widgetId);
        int size = look.optInt("size");
        boolean peeking = false;
        if (edit) {
            // always all of them, in the order that is saved
            rows.addItem(UNDO_ROW_ID, undoRow(ctx, doc, t));
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it != null) rows.addItem(it.optLong("id"), editRow(ctx, it, i, items.length(), t, size));
            }
        } else {
            int checked = look.optInt("checked"), count = Looks.checkedCount(items);
            int day = Looks.day(Store.looks(ctx));
            boolean still = Looks.noWidgetMotion(Store.looks(ctx));
            boolean open = Store.widgetOpen(ctx, widgetId);
            for (JSONObject it : Looks.arrange(items, checked, open)) {
                int peek = State.isCheck(it) ? Peek.NONE : PEEK.of(widgetId, it.optLong("id"));
                if (still) peek = Peek.still(peek);
                peeking |= !still && peek != Peek.NONE;
                rows.addItem(it.optLong("id"), State.isCheck(it) || DDay.due(it) == null ? row(ctx, it, t, size, look.optBoolean("strike"), day) : peekRow(ctx, it, t, size, day, peek, still));
            }
            if (checked == Looks.HIDE && count > 0) rows.addItem(FOLD_ROW_ID, foldRow(ctx, count, open, t, size));
        }
        // To be as high as its rows, the list measures them on copies. The motion would begin on a copy, which then takes the
        // place of the row at once. So for these seconds it fills its room, where a tap on the space below the rows does nothing
        v.setViewLayoutHeight(R.id.list, peeking ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT, TypedValue.COMPLEX_UNIT_PX);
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

    private static int px(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    private static void size(RemoteViews r, int viewId, int sp) {
        r.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, sp);
    }

    /** The last row of a widget that hides checked items. */
    private static RemoteViews foldRow(Context ctx, int count, boolean open, Th t, int size) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item_fold);
        r.setTextViewText(R.id.fold, open ? "체크한 항목 숨기기" : "체크한 항목 " + count + "개 보기");
        t.color(r, R.id.fold, "setTextColor", Th.SOFT);
        size(r, R.id.fold, TEXT[size]);
        r.setOnClickFillInIntent(R.id.fold, fill("fold", 0));
        return r;
    }

    /** The words of a checked item, with a line through them. */
    static CharSequence struck(String text) {
        SpannableString s = new SpannableString(text);
        s.setSpan(new StrikethroughSpan(), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /**
     * A plain memo with a date, also while its days fade into its date, or the other way around. It always has this view, as
     * only a view that stays can move to another width.
     */
    private static RemoteViews peekRow(Context ctx, JSONObject it, Th t, int size, int day, int peek, boolean still) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), DDay.low(it) ? R.layout.item_peek_below : R.layout.item_peek);
        LocalDate due = DDay.due(it), today = LocalDate.now();
        boolean now = today.equals(due), in = peek == Peek.IN || peek == Peek.SHOWN, fades = peek == Peek.IN || peek == Peek.OUT, low = DDay.low(it);
        String text = it.optString("text"), usual = DDay.label(due, today, DDay.style(low, day, false)), other = DDay.label(due, today, DDay.style(low, day, true));
        r.setInt(R.id.row, "setMinimumHeight", px(ctx, ROW[size]));
        r.setTextViewText(R.id.text, text);
        size(r, R.id.text, TEXT[size]);
        t.color(r, R.id.text, "setTextColor", Th.INK);
        if (!low) t.background(r, R.id.peek, now ? Th.TAG_ON : Th.TAG_OFF, now ? Th.ACCENT : Th.TRACK);
        // Without a fade the flipper is left alone, as each call would fade it again, and both of its texts are the same
        r.setTextViewText(R.id.peek_usual, in && !fades ? other : usual);
        r.setTextViewText(R.id.peek_other, in || fades ? other : usual);
        if (!low && !still) {
            // The row moves its parts at once for a view that comes, but late for one that goes. The first of the two counts
            r.setViewVisibility(in ? R.id.peek_wide : R.id.peek_narrow, View.VISIBLE);
            r.setViewVisibility(in ? R.id.peek_narrow : R.id.peek_wide, View.GONE);
        }
        for (int v : new int[]{R.id.peek_usual, R.id.peek_other}) {
            size(r, v, TAG[size]);
            t.color(r, v, "setTextColor", low ? now ? Th.INK : Th.SOFT : now ? Th.ON_ACCENT : Th.INK);
        }
        if (fades) {
            // The view may still show the end of the fade before
            r.setDisplayedChild(R.id.peek, in ? 0 : 1);
            r.setDisplayedChild(R.id.peek, in ? 1 : 0);
        }
        r.setContentDescription(R.id.row, text + ", " + (in ? other : usual));
        r.setOnClickFillInIntent(R.id.row, fill("peek", it.optLong("id")));
        return r;
    }

    /** A check item, or a plain memo without a date. */
    private static RemoteViews row(Context ctx, JSONObject it, Th t, int size, boolean strike, int day) {
        RemoteViews r = new RemoteViews(ctx.getPackageName(), R.layout.item);
        String text = it.optString("text");
        r.setTextViewText(R.id.text, text);
        size(r, R.id.text, TEXT[size]);
        size(r, R.id.dday_right, TEXT[size]);
        size(r, R.id.dday_below, TAG[size]);
        size(r, R.id.tag, TAG[size]);
        r.setInt(R.id.row, "setMinimumHeight", px(ctx, ROW[size]));
        LocalDate due = DDay.due(it), today = LocalDate.now();
        String dday = due == null ? "" : DDay.label(due, today, DDay.style(DDay.low(it), day, false));
        // In faint words at the end, or the date itself below the words
        boolean check = State.isCheck(it), now = today.equals(due), below = due != null && DDay.low(it);
        r.setViewVisibility(R.id.dday_below, below ? View.VISIBLE : View.GONE);
        r.setTextViewText(R.id.dday_below, dday);
        t.color(r, R.id.dday_below, "setTextColor", now ? Th.INK : Th.SOFT);
        r.setViewVisibility(R.id.dday_right, due != null && !below ? View.VISIBLE : View.GONE);
        r.setTextViewText(R.id.dday_right, dday);
        t.color(r, R.id.dday_right, "setTextColor", Th.SOFT);
        // Here only a check item answers to a tap
        r.setInt(R.id.row, "setBackgroundResource", check ? R.drawable.row_press : 0);
        if (!check) {
            r.setViewVisibility(R.id.box, View.GONE);
            r.setViewVisibility(R.id.tag, View.GONE);
            t.color(r, R.id.text, "setTextColor", Th.INK);
            // The view may have shown a check item before, and would still tick it
            r.setOnClickFillInIntent(R.id.row, new Intent());
            r.setContentDescription(R.id.row, text);
            return r;
        }
        boolean on = it.optBoolean("check");
        if (on && strike) r.setTextViewText(R.id.text, struck(text));
        String word = State.word(it, on);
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
        r.setContentDescription(R.id.words, "고치기, " + text);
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
