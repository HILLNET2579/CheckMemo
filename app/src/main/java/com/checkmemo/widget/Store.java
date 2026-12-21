package com.checkmemo.widget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * All saved data, as one JSON object in SharedPreferences.
 * An item: {id, text} is a plain memo; with "check" (true/false) it is a check item,
 * and "on"/"off" hold the words shown when checked/unchecked (absent: a box).
 */
final class Store {
    private Store() {}

    private static final String PREFS = "memo";
    private static final String KEY = "state";
    static final int MAX_ITEMS = 200;
    private static final int MAX_TRASH = 20;

    static JSONObject load(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONObject s = new JSONObject(p.getString(KEY, "{}"));
            if (!s.has("items")) s.put("items", new JSONArray());
            if (!s.has("trash")) s.put("trash", new JSONArray());
            if (!s.has("next")) s.put("next", 1);
            return s;
        } catch (JSONException e) {
            JSONObject s = new JSONObject();
            try {
                s.put("items", new JSONArray());
                s.put("trash", new JSONArray());
                s.put("next", 1);
            } catch (JSONException ignored) {
            }
            return s;
        }
    }

    static void save(Context ctx, JSONObject s) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, s.toString()).apply();
    }

    static JSONArray items(JSONObject s) {
        return s.optJSONArray("items");
    }

    static int indexOf(JSONArray items, long id) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it != null && it.optLong("id") == id) return i;
        }
        return -1;
    }

    static JSONObject find(JSONObject s, long id) {
        JSONArray items = items(s);
        int i = indexOf(items, id);
        return i < 0 ? null : items.optJSONObject(i);
    }

    static boolean isCheck(JSONObject it) {
        return it.has("check");
    }

    /** The word for a state, or null for a box. */
    static String word(JSONObject it, boolean on) {
        String k = on ? "on" : "off";
        if (!it.has(k) || it.isNull(k)) return null;
        String w = it.optString(k, "").trim();
        return w.isEmpty() ? null : w;
    }

    private static void pushTrash(JSONObject s, JSONObject item, int index, boolean replace) throws JSONException {
        JSONArray trash = s.getJSONArray("trash");
        JSONObject t = new JSONObject();
        t.put("item", new JSONObject(item.toString()));
        t.put("index", index);
        t.put("replace", replace);
        trash.put(t);
        while (trash.length() > MAX_TRASH) trash.remove(0);
    }

    private static void fill(JSONObject it, String text, boolean check, String on, String off) throws JSONException {
        it.put("text", text);
        boolean was = it.optBoolean("check", false);
        it.remove("check");
        it.remove("on");
        it.remove("off");
        if (check) {
            it.put("check", was);
            if (on != null && !on.trim().isEmpty()) it.put("on", on.trim());
            if (off != null && !off.trim().isEmpty()) it.put("off", off.trim());
        }
    }

    /** Adds an item at the end. Returns false when the list is full. */
    static boolean add(Context ctx, String text, boolean check, String on, String off) {
        JSONObject s = load(ctx);
        try {
            JSONArray items = items(s);
            if (items.length() >= MAX_ITEMS) return false;
            JSONObject it = new JSONObject();
            long id = s.optLong("next", 1);
            it.put("id", id);
            s.put("next", id + 1);
            fill(it, text, check, on, off);
            items.put(it);
            save(ctx, s);
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    /** Changes an item's words and kind; its tick stays. */
    static void update(Context ctx, long id, String text, boolean check, String on, String off) {
        JSONObject s = load(ctx);
        try {
            JSONArray items = items(s);
            int i = indexOf(items, id);
            if (i < 0) return;
            JSONObject it = items.getJSONObject(i);
            pushTrash(s, it, i, true);
            fill(it, text, check, on, off);
            save(ctx, s);
        } catch (JSONException ignored) {
        }
    }

    /** Runs one tap of the widget. */
    static void apply(Context ctx, String op, long id) {
        JSONObject s = load(ctx);
        try {
            JSONArray items = items(s);
            int i = indexOf(items, id);
            switch (op) {
                case "toggle":
                    if (i >= 0) {
                        JSONObject it = items.getJSONObject(i);
                        if (isCheck(it)) it.put("check", !it.optBoolean("check"));
                    }
                    break;
                case "remove":
                    if (i >= 0) {
                        pushTrash(s, items.getJSONObject(i), i, false);
                        items.remove(i);
                    }
                    break;
                case "up":
                case "down": {
                    int j = op.equals("up") ? i - 1 : i + 1;
                    if (i >= 0 && j >= 0 && j < items.length()) {
                        JSONObject a = items.getJSONObject(i);
                        items.put(i, items.getJSONObject(j));
                        items.put(j, a);
                    }
                    break;
                }
                case "undo": {
                    JSONArray trash = s.getJSONArray("trash");
                    if (trash.length() == 0) break;
                    JSONObject t = trash.getJSONObject(trash.length() - 1);
                    trash.remove(trash.length() - 1);
                    JSONObject old = t.getJSONObject("item");
                    if (t.optBoolean("replace")) {
                        int k = indexOf(items, old.optLong("id"));
                        if (k >= 0) items.put(k, old);
                    } else {
                        int at = Math.min(t.optInt("index"), items.length());
                        JSONArray next = new JSONArray();
                        for (int k = 0; k < items.length(); k++) {
                            if (k == at) next.put(old);
                            next.put(items.get(k));
                        }
                        if (at >= items.length()) next.put(old);
                        s.put("items", next);
                    }
                    break;
                }
                case "edit_mode":
                    s.put("edit", !s.optBoolean("edit"));
                    break;
                case "theme":
                    s.put("theme", (Th.clamp(s.optInt("theme")) + 1) % Th.ROOT.length);
                    break;
                default:
                    return;
            }
            save(ctx, s);
        } catch (JSONException ignored) {
        }
    }

    // The choice that the input window opens with next time
    static int lastKind(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("lastKind", 0);
    }

    static int lastStyle(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("lastStyle", 0);
    }

    static void remember(Context ctx, int kind, int style) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("lastKind", kind).putInt("lastStyle", style).apply();
    }
}
