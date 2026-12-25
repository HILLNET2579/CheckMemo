package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The saved data and every change to it, without Android, so that it can be tested on a PC.
 * State: {v:2, next, theme, docs:[doc]}. Doc: {id, uid, name, mod, items, trash}.
 * An item: {id, uid, mod, text} is a plain memo; with "check" (true/false) it is a check item,
 * and "on"/"off" hold the words shown when checked/unchecked (absent: a box).
 * "due" is its target date, and "autoDelete" deletes it from the next day on.
 * "id" is only for this device; "uid" is the same on every device. "mod" is the time of the last change.
 */
final class State {
    private State() {}

    static final int MAX_ITEMS = 200;
    static final int MAX_DOCS = 50;
    private static final int MAX_TRASH = 20;
    private static final String FIRST_DOC = "메모";
    private static final String[] FIELDS = {"text", "check", "on", "off", "due", "autoDelete"};

    /** What open() found: the state, and the key to keep the raw text under when it was replaced. */
    static final class Opened {
        final JSONObject state;
        final String backupKey;

        Opened(JSONObject state, String backupKey) {
            this.state = state;
            this.backupKey = backupKey;
        }
    }

    static Opened open(String raw, long now) {
        try {
            if (raw == null) return new Opened(migrate(new JSONObject(), now), null);
            try {
                JSONObject s = new JSONObject(raw);
                if (s.optInt("v") < 2) return new Opened(migrate(s, now), "state_v1_backup");
                if (docs(s) != null && docs(s).length() > 0) return new Opened(s, null);
            } catch (JSONException broken) {
                // falls through to a fresh state
            }
            return new Opened(migrate(new JSONObject(), now), "state_broken");
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Version 1 had one list: {items, trash, next, theme, edit}. It becomes the first document. */
    static JSONObject migrate(JSONObject old, long now) throws JSONException {
        JSONArray items = new JSONArray(), from = old.optJSONArray("items");
        long next = Math.max(1, old.optLong("next", 1));
        for (int i = 0; from != null && i < from.length(); i++) {
            JSONObject it = from.optJSONObject(i);
            if (it == null) continue;
            items.put(stamp(it, now));
            next = Math.max(next, it.optLong("id") + 1);
        }
        JSONArray trash = old.optJSONArray("trash");
        for (int i = 0; trash != null && i < trash.length(); i++) {
            JSONObject t = trash.optJSONObject(i);
            JSONObject it = t == null ? null : t.optJSONObject("item");
            if (it == null) continue;
            int live = indexOf(items, it.optLong("id"));
            stamp(it, now);
            if (live >= 0) it.put("uid", items.getJSONObject(live).getString("uid"));
        }
        JSONObject s = new JSONObject();
        s.put("v", 2);
        s.put("next", next);
        s.put("theme", old.optInt("theme"));
        s.put("docs", new JSONArray());
        JSONObject doc = doc(s, addDoc(s, FIRST_DOC, now));
        doc.put("items", items);
        doc.put("trash", trash == null ? new JSONArray() : trash);
        return s;
    }

    private static JSONObject stamp(JSONObject o, long now) throws JSONException {
        if (!o.has("uid")) o.put("uid", UUID.randomUUID().toString());
        return o.put("mod", now);
    }

    static long takeId(JSONObject s) throws JSONException {
        long id = s.optLong("next", 1);
        s.put("next", id + 1);
        return id;
    }

    // ---- documents ----

    static JSONArray docs(JSONObject s) {
        return s.optJSONArray("docs");
    }

    static JSONObject doc(JSONObject s, long docId) {
        int i = indexOf(docs(s), docId);
        return i < 0 ? null : docs(s).optJSONObject(i);
    }

    static JSONObject docOrFirst(JSONObject s, long docId) {
        JSONObject d = doc(s, docId);
        return d != null ? d : docs(s).optJSONObject(0);
    }

    /** Returns the new document's id, or -1 for an empty name or too many documents. */
    static long addDoc(JSONObject s, String name, long now) throws JSONException {
        if (name.trim().isEmpty() || docs(s).length() >= MAX_DOCS) return -1;
        long id = takeId(s);
        docs(s).put(stamp(new JSONObject(), now).put("id", id).put("name", name.trim())
                .put("items", new JSONArray()).put("trash", new JSONArray()));
        return id;
    }

    static boolean renameDoc(JSONObject s, long docId, String name, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        if (d == null || name.trim().isEmpty()) return false;
        d.put("name", name.trim()).put("mod", now);
        return true;
    }

    static boolean deleteDoc(JSONObject s, long docId, long now) {
        int i = indexOf(docs(s), docId);
        if (i < 0 || docs(s).length() < 2) return false;
        docs(s).remove(i);
        return true;
    }

    // ---- items ----

    static JSONArray items(JSONObject doc) {
        return doc.optJSONArray("items");
    }

    static int indexOf(JSONArray list, long id) {
        for (int i = 0; i < list.length(); i++) {
            JSONObject it = list.optJSONObject(i);
            if (it != null && it.optLong("id") == id) return i;
        }
        return -1;
    }

    static JSONObject find(JSONObject doc, long id) {
        int i = indexOf(items(doc), id);
        return i < 0 ? null : items(doc).optJSONObject(i);
    }

    static boolean isCheck(JSONObject it) {
        return it.has("check");
    }

    /** The word for a state, or null for a box. */
    static String word(JSONObject it, boolean on) {
        String w = it.optString(on ? "on" : "off", "").trim();
        return w.isEmpty() ? null : w;
    }

    /** What the input window sets on an item. */
    static JSONObject fields(String text, boolean check, String on, String off) throws JSONException {
        JSONObject f = new JSONObject().put("text", text);
        if (check) {
            f.put("check", false);
            if (on != null && !on.trim().isEmpty()) f.put("on", on.trim());
            if (off != null && !off.trim().isEmpty()) f.put("off", off.trim());
        }
        return f;
    }

    static JSONObject fields(String text, boolean check, String on, String off, String due, boolean autoDelete) throws JSONException {
        JSONObject f = fields(text, check, on, off);
        if (due != null) {
            f.put("due", due);
            if (autoDelete) f.put("autoDelete", true);
        }
        return f;
    }

    /** Deletes the items whose date has passed, in every document; undo brings them back. */
    static boolean purgeExpired(JSONObject s, LocalDate today, long now) throws JSONException {
        boolean changed = false;
        for (int k = 0; k < docs(s).length(); k++) {
            JSONObject d = docs(s).getJSONObject(k);
            for (int i = items(d).length() - 1; i >= 0; i--) {
                if (DDay.expired(items(d).getJSONObject(i), today)) {
                    changed |= apply(s, d.optLong("id"), "remove", items(d).getJSONObject(i).optLong("id"), now);
                }
            }
        }
        return changed;
    }

    /** Adds an item at the end. Returns false when the list is full. */
    static boolean add(JSONObject s, long docId, JSONObject fields, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        if (d == null || items(d).length() >= MAX_ITEMS) return false;
        items(d).put(stamp(new JSONObject(fields.toString()), now).put("id", takeId(s)));
        return true;
    }

    /** Changes an item's words and kind; its tick stays. */
    static boolean update(JSONObject s, long docId, long id, JSONObject fields, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        JSONObject it = d == null ? null : find(d, id);
        if (it == null) return false;
        pushTrash(d, it, indexOf(items(d), id), true);
        boolean was = it.optBoolean("check");
        for (String k : FIELDS) {
            it.remove(k);
            if (fields.has(k)) it.put(k, fields.get(k));
        }
        if (isCheck(it)) it.put("check", was);
        stamp(it, now);
        return true;
    }

    private static JSONObject pushTrash(JSONObject doc, JSONObject item, int index, boolean replace) throws JSONException {
        JSONArray trash = doc.getJSONArray("trash");
        JSONObject t = new JSONObject().put("item", new JSONObject(item.toString())).put("index", index).put("replace", replace);
        trash.put(t);
        while (trash.length() > MAX_TRASH) trash.remove(0);
        return t;
    }

    private static void insert(JSONObject doc, JSONObject item, int index) throws JSONException {
        JSONArray items = items(doc), next = new JSONArray();
        int at = Math.min(index, items.length());
        for (int i = 0; i <= items.length(); i++) {
            if (i == at) next.put(item);
            if (i < items.length()) next.put(items.get(i));
        }
        doc.put("items", next);
    }

    /** Runs one tap of the widget. Returns whether anything changed. */
    static boolean apply(JSONObject s, long docId, String op, long itemId, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        if (d == null) return false;
        JSONArray items = items(d);
        if (op.equals("undo")) return undo(d, now);
        int i = indexOf(items, itemId);
        if (i < 0) return false;
        JSONObject it = items.getJSONObject(i);
        switch (op) {
            case "toggle":
                if (!isCheck(it)) return false;
                it.put("check", !it.optBoolean("check"));
                stamp(it, now);
                return true;
            case "remove":
                pushTrash(d, it, i, false);
                items.remove(i);
                return true;
            case "up":
            case "down": {
                int j = op.equals("up") ? i - 1 : i + 1;
                if (j < 0 || j >= items.length()) return false;
                items.put(i, items.getJSONObject(j));
                items.put(j, it);
                return true;
            }
            default:
                return false;
        }
    }

    private static boolean undo(JSONObject d, long now) throws JSONException {
        JSONArray trash = d.getJSONArray("trash");
        if (trash.length() == 0) return false;
        JSONObject t = trash.getJSONObject(trash.length() - 1);
        trash.remove(trash.length() - 1);
        JSONObject old = stamp(t.getJSONObject("item"), now);
        if (DDay.expired(old, DDay.dateOf(now))) old.remove("autoDelete");
        int at = indexOf(items(d), old.optLong("id"));
        if (t.optBoolean("replace")) {
            if (at >= 0) items(d).put(at, old);
        } else if (at < 0) {
            insert(d, old, t.optInt("index"));
        }
        return true;
    }
}
