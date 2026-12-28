package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The saved data and every change to it, without Android, so that it can be tested on a PC.
 * State: {v:2, next, theme, custom, docs:[doc], gone:[{uid, mod}]}. Doc: {id, uid, name, mod, ord, items, trash}.
 * "gone" remembers what was deleted, for the other devices. "ord" is the time of the last move in the list.
 * "blank" marks the hidden document that stands in after the last one was deleted, until it is used.
 * "trash" and "redo" hold what undo and redo take back, the last one at the end: {item, index} was deleted,
 * with "replace" it was changed, and with "add" it was added. "redo" may be absent.
 * An item: {id, uid, mod, text} is a plain memo; with "check" (true/false) it is a check item,
 * and "on"/"off" hold the words shown when checked/unchecked (absent: a box).
 * "due" is its target date, "autoDelete" deletes it from the next day on, and "low" shows it below the words.
 * "id" is only for this device; "uid" is the same on every device. "mod" is the time of the last change.
 */
final class State {
    private State() {}

    static final int MAX_ITEMS = 200;
    static final int MAX_DOCS = 50;
    private static final int MAX_TRASH = 50;
    static final String FIRST_DOC = "메모";
    private static final String[] FIELDS = {"text", "check", "on", "off", "due", "autoDelete", "low"};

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
            if (raw == null) return new Opened(fresh(now), null);
            try {
                JSONObject s = new JSONObject(raw);
                if (s.optInt("v") < 2) return new Opened(migrate(s, now), "state_v1_backup");
                if (docs(s) != null && docs(s).length() > 0) return new Opened(s, null);
            } catch (JSONException broken) {
                // falls through to a fresh state
            }
            return new Opened(fresh(now), "state_broken");
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One empty document. Its mod is 0 until it is used, so that it can give way to the documents of another device. */
    private static JSONObject fresh(long now) throws JSONException {
        JSONObject s = migrate(new JSONObject(), now);
        docs(s).getJSONObject(0).put("mod", 0);
        // Only a new install: without this, a state from before the looks stands for ivory, 0
        s.put("theme", Integer.parseInt(Looks.FIRST));
        return s;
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
        return touch(o, "mod", now);
    }

    /** A change is always later than the version it changes, even when a clock is wrong. */
    private static JSONObject touch(JSONObject o, String key, long now) throws JSONException {
        return o.put(key, Math.max(now, o.optLong(key) + 1));
    }

    static JSONArray gone(JSONObject s) throws JSONException {
        if (!s.has("gone")) s.put("gone", new JSONArray());
        return s.getJSONArray("gone");
    }

    static void bury(JSONObject s, String uid, long mod) throws JSONException {
        gone(s).put(new JSONObject().put("uid", uid).put("mod", mod));
    }

    /** Forgets a deletion. Returns its time, or 0. */
    static long unbury(JSONObject s, String uid) throws JSONException {
        long mod = 0;
        for (int i = gone(s).length() - 1; i >= 0; i--) {
            JSONObject g = gone(s).getJSONObject(i);
            if (!g.optString("uid").equals(uid)) continue;
            mod = Math.max(mod, g.optLong("mod"));
            gone(s).remove(i);
        }
        return mod;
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

    /** Whether a document only stands in for the last one that was deleted. The first item or a name makes it a real one. */
    static boolean blank(JSONObject d) {
        return d.optBoolean("blank") && d.optLong("mod") == 0 && items(d).length() == 0;
    }

    /** Whether nothing was done yet since the app was installed: there is only the document that every install starts with. */
    static boolean untouched(JSONObject s) {
        JSONObject d = docs(s).optJSONObject(0);
        return docs(s).length() == 1 && d.optLong("mod") == 0 && !d.optBoolean("blank") && items(d).length() == 0;
    }

    /** The documents to list. There may be none, while docs() always has one, so that a widget has a place to add to. */
    static JSONArray shownDocs(JSONObject s) {
        JSONArray shown = new JSONArray();
        for (int i = 0; i < docs(s).length(); i++) if (!blank(docs(s).optJSONObject(i))) shown.put(docs(s).optJSONObject(i));
        return shown;
    }

    static void addBlank(JSONObject s) throws JSONException {
        doc(s, addDoc(s, FIRST_DOC, 0)).put("mod", 0).put("blank", true);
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
        for (int i = docs(s).length() - 1; i >= 0; i--) if (blank(docs(s).getJSONObject(i))) docs(s).remove(i);
        long id = takeId(s);
        docs(s).put(stamp(new JSONObject(), now).put("id", id).put("name", name.trim())
                .put("items", new JSONArray()).put("trash", new JSONArray()));
        return id;
    }

    static boolean renameDoc(JSONObject s, long docId, String name, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        if (d == null || name.trim().isEmpty() || name.trim().equals(d.optString("name"))) return false;
        touch(d.put("name", name.trim()), "mod", now);
        return true;
    }

    static boolean deleteDoc(JSONObject s, long docId, long now) throws JSONException {
        int i = indexOf(docs(s), docId);
        JSONObject d = i < 0 ? null : docs(s).getJSONObject(i);
        if (d == null || blank(d)) return false;
        long last = Math.max(now, d.optLong("mod"));
        for (int k = 0; k < items(d).length(); k++) last = Math.max(last, items(d).getJSONObject(k).optLong("mod"));
        bury(s, d.optString("uid"), last);
        docs(s).remove(i);
        if (docs(s).length() == 0) addBlank(s);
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

    static JSONObject fields(String text, boolean check, String on, String off, String due, boolean autoDelete, boolean low) throws JSONException {
        JSONObject f = fields(text, check, on, off);
        if (due != null) {
            f.put("due", due);
            if (autoDelete) f.put("autoDelete", true);
            if (low) f.put("low", true);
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
                    // Buried with its own time: a change made on another device, or an undo, still wins
                    remove(s, d, "trash", i, items(d).getJSONObject(i).optLong("mod"));
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** Adds an item at the end. Returns false when the list is full. */
    static boolean add(JSONObject s, long docId, JSONObject fields, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        if (d == null || items(d).length() >= MAX_ITEMS) return false;
        if (d.optLong("mod") == 0) d.put("mod", now);
        JSONObject it = stamp(new JSONObject(fields.toString()), now).put("id", takeId(s));
        items(d).put(it);
        push(d, "trash", it, items(d).length() - 1, "add");
        d.remove("redo");
        return true;
    }

    /** Changes an item's words and kind; its tick stays. */
    static boolean update(JSONObject s, long docId, long id, JSONObject fields, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        JSONObject it = d == null ? null : find(d, id);
        if (it == null) return false;
        push(d, "trash", it, indexOf(items(d), id), "replace");
        d.remove("redo");
        boolean was = it.optBoolean("check");
        for (String k : FIELDS) {
            it.remove(k);
            if (fields.has(k)) it.put(k, fields.get(k));
        }
        if (isCheck(it)) it.put("check", was);
        stamp(it, now);
        return true;
    }

    /** Changes only the words. Empty or unchanged words do nothing. */
    static boolean reword(JSONObject s, long docId, long id, String text, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        JSONObject it = d == null ? null : find(d, id);
        String to = text.trim();
        if (it == null || to.isEmpty() || to.equals(it.optString("text"))) return false;
        push(d, "trash", it, indexOf(items(d), id), "replace");
        d.remove("redo");
        stamp(it.put("text", to), now);
        return true;
    }

    /** Moves an item to a place in the list, counted from 0. */
    static boolean moveTo(JSONObject s, long docId, long id, int to, long now) throws JSONException {
        JSONObject d = doc(s, docId);
        int from = d == null ? -1 : indexOf(items(d), id);
        if (from < 0 || to == from || to < 0 || to >= items(d).length()) return false;
        JSONObject it = items(d).getJSONObject(from);
        items(d).remove(from);
        insert(d, it, to);
        touch(d, "ord", now);
        return true;
    }

    static boolean canUndo(JSONObject doc) {
        return has(doc, "trash");
    }

    static boolean canRedo(JSONObject doc) {
        return has(doc, "redo");
    }

    private static boolean has(JSONObject doc, String list) {
        return doc.optJSONArray(list) != null && doc.optJSONArray(list).length() > 0;
    }

    /** Remembers an item in "trash" or "redo". kind: "add", "replace", or null for a deletion. */
    private static void push(JSONObject doc, String list, JSONObject item, int index, String kind) throws JSONException {
        if (!doc.has(list)) doc.put(list, new JSONArray());
        JSONArray l = doc.getJSONArray(list);
        JSONObject t = new JSONObject().put("item", new JSONObject(item.toString())).put("index", index);
        if (kind != null) t.put(kind, true);
        l.put(t);
        while (l.length() > MAX_TRASH) l.remove(0);
    }

    private static void remove(JSONObject s, JSONObject doc, String list, int index, long goneMod) throws JSONException {
        JSONObject it = items(doc).getJSONObject(index);
        push(doc, list, it, index, null);
        bury(s, it.optString("uid"), goneMod);
        items(doc).remove(index);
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
        if (op.equals("undo")) return step(s, d, "trash", "redo", now);
        if (op.equals("redo")) return step(s, d, "redo", "trash", now);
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
                remove(s, d, "trash", i, Math.max(now, it.optLong("mod")));
                d.remove("redo");
                return true;
            case "up":
            case "down": {
                int j = op.equals("up") ? i - 1 : i + 1;
                if (j < 0 || j >= items.length()) return false;
                items.put(i, items.getJSONObject(j));
                items.put(j, it);
                touch(d, "ord", now);
                return true;
            }
            default:
                return false;
        }
    }

    /** Takes back the last entry of one list, and puts its opposite in the other: undo and redo are the same but for the lists. */
    private static boolean step(JSONObject s, JSONObject d, String from, String to, long now) throws JSONException {
        if (!has(d, from)) return false;
        JSONArray list = d.getJSONArray(from);
        JSONObject t = list.getJSONObject(list.length() - 1), old = t.getJSONObject("item");
        list.remove(list.length() - 1);
        int at = indexOf(items(d), old.optLong("id"));
        JSONObject live = at < 0 ? null : items(d).getJSONObject(at);
        if (t.optBoolean("add")) {
            // Words that another device changed meanwhile are in no list, so that item stays
            if (live != null && sameWords(old, live)) remove(s, d, to, at, Math.max(now, live.optLong("mod")));
            return true;
        }
        stamp(old, now);
        if (DDay.expired(old, DDay.dateOf(now))) old.remove("autoDelete");
        if (t.optBoolean("replace")) {
            if (live == null) return true;
            push(d, to, live, at, "replace");
            items(d).put(at, old.put("mod", Math.max(old.optLong("mod"), live.optLong("mod") + 1)));
        } else if (live == null) {
            long buried = unbury(s, old.optString("uid"));
            old.put("mod", Math.max(old.optLong("mod"), buried + 1));
            insert(d, old, t.optInt("index"));
            push(d, to, old, t.optInt("index"), "add");
            touch(d, "ord", now);
        }
        return true;
    }

    /** Whether two versions of an item say the same; the tick does not count. */
    private static boolean sameWords(JSONObject a, JSONObject b) {
        for (String k : new String[]{"text", "on", "off", "due", "low"}) if (!a.optString(k).equals(b.optString(k))) return false;
        return isCheck(a) == isCheck(b);
    }
}
