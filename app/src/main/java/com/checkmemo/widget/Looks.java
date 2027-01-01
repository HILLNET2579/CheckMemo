package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What the user made for the looks of the app, without Android, so that it can be tested on a PC. It is kept apart
 * from the memos: {app, themes:[{uid, name, ground, ink, accent}], words:[{on, off}], last:{on, off}, base:{on, off},
 * templates: see Templates}.
 * A theme is named by a string: "0" to "3" for a preset, or the uid of a saved one. "app" is the theme of the app.
 * "size", "checked" and "strike" say how widgets show their items; without them it is as it was before there was a choice.
 * A widget has its own settings, {theme, size, checked, strike}, or none while it follows the app.
 */
final class Looks {
    private Looks() {}

    static final int MAX_THEMES = 30;
    static final int NAME_MAX = 20;
    static final int MAX_WORDS = 20;
    static final int WORD_MAX = 6;
    static final String BASE_ON = "있음", BASE_OFF = "없음";
    static final String FIRST = "1";
    private static final String NEW_NAME = "내 테마 ";
    private static final String[] COLORS = {"ground", "ink", "accent"};

    static JSONObject empty() throws JSONException {
        return new JSONObject().put("app", FIRST).put("themes", new JSONArray()).put("words", new JSONArray());
    }

    /** The first time: takes the theme over from the memos, where it was before. They stay as they are. */
    static JSONObject from(JSONObject state) throws JSONException {
        JSONObject l = empty(), custom = state.optJSONObject("custom");
        int theme = state.optInt("theme");
        String saved = null;
        if (Palette.of(custom) != null) {
            int[] colors = new int[COLORS.length];
            for (int i = 0; i < colors.length; i++) colors[i] = Palette.parse(custom.getString(COLORS[i]));
            saved = addTheme(l, nextName(l), colors);
        }
        setApp(l, theme == Palette.CUSTOM ? saved : String.valueOf(theme));
        return l;
    }

    /** Null when the text cannot be read. */
    static JSONObject read(String raw) {
        try {
            JSONObject l = new JSONObject(raw);
            return l.optJSONArray("themes") == null || l.optJSONArray("words") == null ? null : l;
        } catch (JSONException e) {
            return null;
        }
    }

    // ---- themes ----

    static JSONArray themes(JSONObject l) {
        return l.optJSONArray("themes");
    }

    private static int indexOf(JSONObject l, String uid) {
        for (int i = 0; i < themes(l).length(); i++) {
            JSONObject t = themes(l).optJSONObject(i);
            if (t != null && t.optString("uid").equals(uid)) return i;
        }
        return -1;
    }

    /** A saved theme, or null. */
    static JSONObject theme(JSONObject l, String ref) {
        return themes(l).optJSONObject(indexOf(l, ref));
    }

    private static boolean preset(String ref) {
        for (int i = 0; i < Palette.CUSTOM; i++) if (String.valueOf(i).equals(ref)) return true;
        return false;
    }

    static boolean exists(JSONObject l, String ref) {
        return preset(ref) || theme(l, ref) != null;
    }

    static boolean setApp(JSONObject l, String ref) throws JSONException {
        if (!exists(l, ref)) return false;
        l.put("app", ref);
        return true;
    }

    /** A name for a new theme, with the smallest number that is free. */
    static String nextName(JSONObject l) {
        for (int n = 1; ; n++) {
            boolean taken = false;
            for (int i = 0; i < themes(l).length(); i++) {
                JSONObject t = themes(l).optJSONObject(i);
                taken |= t != null && t.optString("name").equals(NEW_NAME + n);
            }
            if (!taken) return NEW_NAME + n;
        }
    }

    /** colors: ground, ink, accent. Returns the uid, or null for an empty name or too many themes. */
    static String addTheme(JSONObject l, String name, int[] colors) throws JSONException {
        if (name.trim().isEmpty() || themes(l).length() >= MAX_THEMES) return null;
        String uid = UUID.randomUUID().toString();
        themes(l).put(fill(new JSONObject().put("uid", uid), name, colors));
        return uid;
    }

    static boolean editTheme(JSONObject l, String uid, String name, int[] colors) throws JSONException {
        JSONObject t = theme(l, uid);
        if (t == null || name.trim().isEmpty()) return false;
        fill(t, name, colors);
        return true;
    }

    private static JSONObject fill(JSONObject t, String name, int[] colors) throws JSONException {
        for (int i = 0; i < COLORS.length; i++) t.put(COLORS[i], Palette.hex(colors[i]));
        return t.put("name", cut(name, NAME_MAX));
    }

    static String cut(String s, int max) {
        String t = s.trim();
        return t.length() > max ? t.substring(0, max).trim() : t;
    }

    static boolean removeTheme(JSONObject l, String uid) throws JSONException {
        int i = indexOf(l, uid);
        if (i < 0) return false;
        themes(l).remove(i);
        if (l.optString("app").equals(uid)) l.put("app", FIRST);
        return true;
    }

    // ---- the settings that a widget shows ----

    /** size: of the words in a widget. */
    static final int SMALL = 0, NORMAL = 1, LARGE = 2;
    /** checked: whether checked items keep their place, go to the end, or are folded away. */
    static final int KEEP = 0, DOWN = 1, HIDE = 2;

    /** own: the settings of a widget, or null when it follows the app. A theme that is gone gives way to that of the app. */
    static JSONObject look(JSONObject l, JSONObject own) throws JSONException {
        String app = l.optString("app"), theme = own == null ? app : own.optString("theme");
        return new JSONObject().put("theme", exists(l, theme) ? theme : exists(l, app) ? app : FIRST)
                .put("size", oneOf3(l, own, "size", NORMAL))
                .put("checked", oneOf3(l, own, "checked", KEEP))
                .put("strike", own != null && own.has("strike") ? own.optBoolean("strike") : l.optBoolean("strike"));
    }

    private static int oneOf3(JSONObject l, JSONObject own, String key, int normal) {
        int v = own != null && own.has(key) ? own.optInt(key, normal) : l.optInt(key, normal);
        return v < 0 || v > 2 ? normal : v;
    }

    /** How the days that are left are shown, in the app and in all widgets. DATE was a choice too, before items had a place for it. */
    static int day(JSONObject l) {
        return l.optInt("day") == DDay.LEFT ? DDay.LEFT : DDay.COUNT;
    }

    /** Whether the user turned off all motion, in the app and in the widgets. */
    static boolean noMotion(JSONObject l) {
        return l.optBoolean("noMotion");
    }

    /** Whether widgets do not even show a touch: by their own switch, or with everything else. */
    static boolean noWidgetMotion(JSONObject l) {
        return noMotion(l) || l.optBoolean("noWidgetMotion");
    }

    /** Sets one of the settings of the app, which the widgets follow. */
    static void setDefault(JSONObject l, String key, Object value) throws JSONException {
        l.put(key, value);
    }

    /** The settings of a widget after one change. The others stay as they are shown now. */
    static JSONObject change(JSONObject l, JSONObject own, String key, Object value) throws JSONException {
        return look(l, own).put(key, value);
    }

    // ---- pairs of words for checked and unchecked ----

    enum Added { YES, BLANK, KNOWN, FULL }

    static JSONArray words(JSONObject l) {
        return l.optJSONArray("words");
    }

    private static JSONObject pair(String on, String off) throws JSONException {
        return new JSONObject().put("on", cut(on, WORD_MAX)).put("off", cut(off, WORD_MAX));
    }

    static boolean saved(JSONObject l, String on, String off) {
        for (int i = 0; i < words(l).length(); i++) {
            JSONObject p = words(l).optJSONObject(i);
            if (p != null && p.optString("on").equals(on) && p.optString("off").equals(off)) return true;
        }
        return false;
    }

    private static boolean known(JSONObject l, JSONObject pair) {
        String on = pair.optString("on"), off = pair.optString("off");
        // the ready-made pair has a button of its own
        return saved(l, on, off) || on.equals(base(l, true)) && off.equals(base(l, false));
    }

    /** The ready-made pair, which the user can change. */
    static String base(JSONObject l, boolean on) {
        JSONObject p = l.optJSONObject("base");
        boolean whole = p != null && !p.optString("on").isEmpty() && !p.optString("off").isEmpty();
        return whole ? p.optString(on ? "on" : "off") : on ? BASE_ON : BASE_OFF;
    }

    /** Returns false when a word is empty. */
    static boolean setBase(JSONObject l, String on, String off) throws JSONException {
        JSONObject p = pair(on, off);
        if (p.getString("on").isEmpty() || p.getString("off").isEmpty()) return false;
        l.put("base", p);
        return true;
    }

    static Added addWords(JSONObject l, String on, String off) throws JSONException {
        JSONObject p = pair(on, off);
        if (p.getString("on").isEmpty() || p.getString("off").isEmpty()) return Added.BLANK;
        if (known(l, p)) return Added.KNOWN;
        if (words(l).length() >= MAX_WORDS) return Added.FULL;
        words(l).put(p);
        return Added.YES;
    }

    /** Returns the pair that was removed, or null. */
    static JSONObject removeWords(JSONObject l, int at) {
        return (JSONObject) words(l).remove(at);
    }

    /** Undoes removeWords(), unless the pair is there again or the list is full. */
    static Added putBack(JSONObject l, int at, JSONObject pair) throws JSONException {
        if (known(l, pair)) return Added.KNOWN;
        if (words(l).length() >= MAX_WORDS) return Added.FULL;
        l.put("words", insert(words(l), at, pair));
        return Added.YES;
    }

    /** A copy of a list with one more in it, at the end when its place is past that. */
    static JSONArray insert(JSONArray list, int at, JSONObject what) throws JSONException {
        JSONArray next = new JSONArray();
        int to = Math.min(at, list.length());
        for (int i = 0; i <= list.length(); i++) {
            if (i == to) next.put(what);
            if (i < list.length()) next.put(list.get(i));
        }
        return next;
    }

    /** Keeps the pair that was used last, for the next item. */
    static void remember(JSONObject l, String on, String off) throws JSONException {
        JSONObject p = pair(on, off);
        if (!p.getString("on").isEmpty() || !p.getString("off").isEmpty()) l.put("last", p);
    }

    /** Remembers the words of an item. save: also keeps them as a name; otherwise returns null. */
    static Added keep(JSONObject l, String on, String off, boolean save) throws JSONException {
        remember(l, on, off);
        return save ? addWords(l, on, off) : null;
    }

    static String lastWord(JSONObject l, boolean on) {
        JSONObject last = l.optJSONObject("last");
        return last == null ? "" : last.optString(on ? "on" : "off");
    }

    private static boolean ticked(JSONObject it) {
        return it != null && State.isCheck(it) && it.optBoolean("check");
    }

    static int checkedCount(JSONArray items) {
        int n = 0;
        for (int i = 0; i < items.length(); i++) if (ticked(items.optJSONObject(i))) n++;
        return n;
    }

    /** The items in the order that a widget shows them. open: hidden items are unfolded, each in its place. */
    static List<JSONObject> arrange(JSONArray items, int checked, boolean open) {
        List<JSONObject> shown = new ArrayList<>(), end = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            if (!ticked(it) || checked == KEEP || checked == HIDE && open) shown.add(it);
            else if (checked == DOWN) end.add(it);
        }
        shown.addAll(end);
        return shown;
    }

    // ---- export and import ----

    /** What goes into the file: what was made, but not what is chosen on this device. */
    static JSONObject export(JSONObject l) throws JSONException {
        return new JSONObject().put("themes", themes(l)).put("words", words(l)).put("templates", Templates.saved(l));
    }

    /**
     * Adds what a file has and is not here. What is here stays, and what cannot be read is left out.
     * Returns whether something had no room.
     */
    static boolean take(JSONObject l, JSONObject part) throws JSONException {
        if (part == null) return false;
        boolean full = Templates.take(l, part.optJSONArray("templates"));
        JSONArray themes = part.optJSONArray("themes"), words = part.optJSONArray("words");
        for (int i = 0; themes != null && i < themes.length(); i++) {
            JSONObject t = themes.optJSONObject(i);
            Palette p = Palette.of(t);
            if (p == null || t.optString("uid").isEmpty() || t.optString("name").trim().isEmpty() || exists(l, t.optString("uid"))) continue;
            if (themes(l).length() < MAX_THEMES) {
                themes(l).put(fill(new JSONObject().put("uid", t.optString("uid")), t.optString("name"), new int[]{p.ground, p.ink, p.accent}));
            } else {
                full = true;
            }
        }
        for (int i = 0; words != null && i < words.length(); i++) {
            JSONObject w = words.optJSONObject(i);
            if (w != null && addWords(l, w.optString("on"), w.optString("off")) == Added.FULL) full = true;
        }
        return full;
    }
}
