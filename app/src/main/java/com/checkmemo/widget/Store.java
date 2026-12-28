package com.checkmemo.widget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

/** Loads and saves the State, the Looks, and the settings of this device: which document each widget shows. */
final class Store {
    private Store() {}

    private static final String PREFS = "memo";
    private static final String KEY = "state";
    static final String LOOKS = "looks";

    interface Change {
        /** Returns whether the state changed and has to be saved. */
        boolean on(JSONObject s) throws JSONException;
    }

    interface Remake {
        JSONObject on(JSONObject s) throws JSONException;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static synchronized JSONObject load(Context ctx) {
        SharedPreferences p = prefs(ctx);
        String raw = p.getString(KEY, null);
        State.Opened o = State.open(raw, System.currentTimeMillis());
        if (raw == null || o.backupKey != null) {
            SharedPreferences.Editor e = p.edit().putString(KEY, o.state.toString());
            if (o.backupKey != null) e.putString(o.backupKey, raw);
            e.commit();
        }
        return o.state;
    }

    /** One change, from load to save. Returns what the change returned; false when it failed. */
    static synchronized boolean edit(Context ctx, Change change) {
        JSONObject s = load(ctx);
        try {
            if (!change.on(s)) return false;
        } catch (JSONException e) {
            return false;
        }
        prefs(ctx).edit().putString(KEY, s.toString()).apply();
        SyncWorker.in(ctx, 30);
        return true;
    }

    /** Puts a whole new state in the place of the old one. */
    static synchronized void remake(Context ctx, Remake make) throws JSONException {
        prefs(ctx).edit().putString(KEY, make.on(load(ctx)).toString()).apply();
        SyncWorker.in(ctx, 30);
    }

    /** Takes in the data of the other devices. */
    static synchronized void merge(Context ctx, JSONObject remote) throws JSONException {
        prefs(ctx).edit().putString(KEY, Merge.merge(load(ctx), remote).toString()).apply();
    }

    // ---- the looks: themes, pairs of words, and what a widget has of its own ----

    static synchronized JSONObject looks(Context ctx) {
        SharedPreferences p = prefs(ctx);
        String raw = p.getString(LOOKS, null);
        JSONObject l = raw == null ? null : Looks.read(raw);
        if (l != null) return l;
        try {
            l = raw == null ? Looks.from(load(ctx)) : Looks.empty();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        SharedPreferences.Editor e = p.edit().putString(LOOKS, l.toString());
        if (raw != null) e.putString("looks_broken", raw);
        e.commit();
        return l;
    }

    /** Like edit(), for the looks. They stay on this device. */
    static synchronized boolean editLooks(Context ctx, Change change) {
        JSONObject l = looks(ctx);
        try {
            if (!change.on(l)) return false;
        } catch (JSONException e) {
            return false;
        }
        prefs(ctx).edit().putString(LOOKS, l.toString()).apply();
        return true;
    }

    /** The settings of a widget, or null while it follows the app. */
    static JSONObject widgetLook(Context ctx, int widgetId) {
        String raw = prefs(ctx).getString("look_" + widgetId, null);
        try {
            return raw == null ? null : new JSONObject(raw);
        } catch (JSONException e) {
            return null;
        }
    }

    /** own: null to follow the app. */
    static void setWidgetLook(Context ctx, int widgetId, JSONObject own) {
        prefs(ctx).edit().putString("look_" + widgetId, own == null ? null : own.toString()).apply();
        if (own == null) fold(ctx, widgetId);
    }

    /** How many of the widgets have settings of their own. */
    static int ownLooks(Context ctx, int[] widgetIds) {
        int n = 0;
        for (int id : widgetIds) if (widgetLook(ctx, id) != null) n++;
        return n;
    }

    static void followAll(Context ctx, int[] widgetIds) {
        for (int id : widgetIds) setWidgetLook(ctx, id, null);
    }

    /** What a widget shows; 0 stands for the app. */
    static JSONObject look(Context ctx, int widgetId) {
        try {
            return Looks.look(looks(ctx), widgetId == 0 ? null : widgetLook(ctx, widgetId));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- sync: on or off, and how the last one went ----

    static boolean syncOn(Context ctx) {
        return prefs(ctx).getBoolean("sync", false);
    }

    static void setSync(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean("sync", on).remove("syncError").apply();
    }

    /** error: null when it went well. */
    static void synced(Context ctx, String error) {
        SharedPreferences.Editor e = prefs(ctx).edit().putString("syncError", error);
        if (error == null) e.putLong("syncAt", System.currentTimeMillis());
        e.apply();
    }

    static String syncError(Context ctx) {
        return prefs(ctx).getString("syncError", null);
    }

    static long syncAt(Context ctx) {
        return prefs(ctx).getLong("syncAt", 0);
    }

    static void watch(Context ctx, SharedPreferences.OnSharedPreferenceChangeListener l, boolean on) {
        if (on) prefs(ctx).registerOnSharedPreferenceChangeListener(l);
        else prefs(ctx).unregisterOnSharedPreferenceChangeListener(l);
    }

    // ---- the guide of the first run ----

    static boolean guideSeen(Context ctx) {
        return prefs(ctx).getBoolean("guide_seen", false);
    }

    static void setGuideSeen(Context ctx) {
        prefs(ctx).edit().putBoolean("guide_seen", true).apply();
    }

    // ---- each widget: its document, and edit mode ----

    static long widgetDoc(Context ctx, int widgetId) {
        return prefs(ctx).getLong("doc_" + widgetId, -1);
    }

    static void setWidgetDoc(Context ctx, int widgetId, long docId) {
        prefs(ctx).edit().putLong("doc_" + widgetId, docId).apply();
    }

    static boolean widgetEdit(Context ctx, int widgetId) {
        return prefs(ctx).getBoolean("edit_" + widgetId, false);
    }

    static void toggleWidgetEdit(Context ctx, int widgetId) {
        prefs(ctx).edit().putBoolean("edit_" + widgetId, !widgetEdit(ctx, widgetId)).apply();
    }

    /** Whether a widget that hides checked items shows them for now. */
    static boolean widgetOpen(Context ctx, int widgetId) {
        return prefs(ctx).getBoolean("open_" + widgetId, false);
    }

    static void toggleWidgetOpen(Context ctx, int widgetId) {
        prefs(ctx).edit().putBoolean("open_" + widgetId, !widgetOpen(ctx, widgetId)).apply();
    }

    /** Hides the checked items again that a widget, or with 0 every widget, shows for now. */
    static void fold(Context ctx, int widgetId) {
        SharedPreferences.Editor e = prefs(ctx).edit();
        for (String key : prefs(ctx).getAll().keySet()) {
            if (widgetId == 0 ? key.startsWith("open_") : key.equals("open_" + widgetId)) e.remove(key);
        }
        e.apply();
    }

    static void forgetWidget(Context ctx, int widgetId) {
        prefs(ctx).edit().remove("doc_" + widgetId).remove("edit_" + widgetId).remove("look_" + widgetId).remove("open_" + widgetId).apply();
    }

    // ---- the gestures of the lists in the app ----

    static final int SWIPE_NONE = 0, SWIPE_DELETE = 1, SWIPE_EDIT = 2;
    static final int HOLD_MS = 500;

    static int swipe(Context ctx, boolean left) {
        return prefs(ctx).getInt(left ? "swipeLeft" : "swipeRight", left ? SWIPE_DELETE : SWIPE_EDIT);
    }

    /** How far a row has to be swiped, in percent of its width. */
    static int swipeDistance(Context ctx) {
        return prefs(ctx).getInt("swipeDistance", 30);
    }

    static void setSwipe(Context ctx, int left, int right, int distance) {
        prefs(ctx).edit().putInt("swipeLeft", left).putInt("swipeRight", right).putInt("swipeDistance", distance).apply();
    }

    /** How long a row has to be held before it can be moved. */
    static int holdMs(Context ctx) {
        return prefs(ctx).getInt("holdMs", HOLD_MS);
    }

    static void setHoldMs(Context ctx, int ms) {
        prefs(ctx).edit().putInt("holdMs", ms).apply();
    }

    // ---- the buttons of an item in the app ----

    /** A hidden button comes back when no swipe does its work, so that there is always a way. */
    static boolean shown(boolean wanted, int left, int right, int action) {
        return wanted || left != action && right != action;
    }

    static boolean showsEdit(Context ctx) {
        return shown(wantsEdit(ctx), swipe(ctx, true), swipe(ctx, false), SWIPE_EDIT);
    }

    static boolean showsDelete(Context ctx) {
        return shown(wantsDelete(ctx), swipe(ctx, true), swipe(ctx, false), SWIPE_DELETE);
    }

    static boolean wantsEdit(Context ctx) {
        return prefs(ctx).getBoolean("editButton", true);
    }

    static boolean wantsDelete(Context ctx) {
        return prefs(ctx).getBoolean("deleteButton", true);
    }

    static void setButtons(Context ctx, boolean edit, boolean delete) {
        prefs(ctx).edit().putBoolean("editButton", edit).putBoolean("deleteButton", delete).apply();
    }

    // ---- whether the advanced part of the input window was left open ----

    static boolean advanced(Context ctx) {
        return prefs(ctx).getBoolean("advanced", false);
    }

    static void setAdvanced(Context ctx, boolean open) {
        prefs(ctx).edit().putBoolean("advanced", open).apply();
    }

    // ---- the choice that the input window opens with next time ----

    static int lastKind(Context ctx) {
        return prefs(ctx).getInt("lastKind", 0);
    }

    static int lastStyle(Context ctx) {
        return prefs(ctx).getInt("lastStyle", 0);
    }

    static void remember(Context ctx, int kind, int style) {
        prefs(ctx).edit().putInt("lastKind", kind).putInt("lastStyle", style).apply();
    }
}
