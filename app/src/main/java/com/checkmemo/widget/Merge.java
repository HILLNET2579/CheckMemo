package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Brings the data of two devices together. Documents and items are matched by uid; the later version wins,
 * and a deletion wins over versions that are not later than it. Theme, ids and the undo list stay on the device.
 */
final class Merge {
    private Merge() {}

    private static final int MAX_GONE = 1000;

    /** What is sent to the other devices, in the same order on every device. */
    static JSONObject export(JSONObject s) throws JSONException {
        TreeMap<String, JSONObject> docs = new TreeMap<>();
        for (JSONObject d : list(State.docs(s))) {
            JSONArray items = new JSONArray();
            for (JSONObject it : list(State.items(d))) {
                JSONObject copy = new JSONObject(it.toString());
                copy.remove("id");
                items.put(copy);
            }
            docs.put(d.getString("uid"), new JSONObject().put("uid", d.getString("uid")).put("name", d.optString("name"))
                    .put("mod", d.optLong("mod")).put("ord", d.optLong("ord")).put("items", items));
        }
        TreeMap<String, JSONObject> gone = new TreeMap<>();
        for (JSONObject g : list(State.gone(s))) gone.put(g.getString("uid"), new JSONObject(g.toString()));
        return new JSONObject().put("v", 2).put("docs", new JSONArray(docs.values())).put("gone", new JSONArray(gone.values()));
    }

    /** Reads what another device sent. Throws when it is broken, or from a newer version of the app. */
    static JSONObject read(String text) throws JSONException {
        JSONObject r = new JSONObject(text);
        if (r.getInt("v") != 2) throw new JSONException("version");
        for (JSONObject d : list(r.getJSONArray("docs"))) {
            d.getString("uid");
            for (JSONObject it : list(d.getJSONArray("items"))) it.getString("uid");
        }
        return r;
    }

    /** Returns the new local state; both arguments stay as they are. */
    static JSONObject merge(JSONObject local, JSONObject remote) throws JSONException {
        JSONObject s = new JSONObject(local.toString());
        Map<String, Long> gone = new HashMap<>();
        for (JSONObject side : new JSONObject[]{s, remote}) {
            JSONArray g = side.optJSONArray("gone");
            if (g != null) for (JSONObject x : list(g)) gone.merge(x.optString("uid"), x.optLong("mod"), Math::max);
        }

        Map<String, JSONObject> mine = byUid(State.docs(s)), theirs = byUid(remote.getJSONArray("docs"));
        Map<String, JSONObject> all = new LinkedHashMap<>(mine);
        for (String uid : theirs.keySet()) all.putIfAbsent(uid, null);
        List<JSONObject> docs = new ArrayList<>();
        for (String uid : all.keySet()) {
            JSONObject a = mine.get(uid), b = theirs.get(uid);
            Long dead = gone.get(uid);
            if (dead != null && dead >= Math.max(lastChange(a), lastChange(b))) continue;
            docs.add(mergeDoc(s, a, b, gone));
        }
        // A first document that nobody has used gives way to the others
        Collections.sort(docs, (x, y) -> Boolean.compare(unused(x), unused(y)));
        while (docs.size() > 1 && unused(docs.get(docs.size() - 1))) docs.remove(docs.size() - 1);
        s.put("docs", new JSONArray(docs));
        if (docs.isEmpty()) {
            State.addDoc(s, State.FIRST_DOC, 0);
            State.docs(s).getJSONObject(0).put("mod", 0);
        }

        for (JSONObject d : docs) {
            gone.remove(d.optString("uid"));
            for (JSONObject it : list(State.items(d))) gone.remove(it.optString("uid"));
        }
        List<Map.Entry<String, Long>> left = new ArrayList<>(gone.entrySet());
        left.sort((x, y) -> x.getValue().equals(y.getValue()) ? x.getKey().compareTo(y.getKey()) : Long.compare(y.getValue(), x.getValue()));
        JSONArray kept = new JSONArray();
        for (Map.Entry<String, Long> g : left.subList(0, Math.min(MAX_GONE, left.size()))) {
            kept.put(new JSONObject().put("uid", g.getKey()).put("mod", g.getValue()));
        }
        return s.put("gone", kept);
    }

    private static JSONObject mergeDoc(JSONObject s, JSONObject a, JSONObject b, Map<String, Long> gone) throws JSONException {
        JSONObject d = a != null ? a : new JSONObject().put("uid", b.getString("uid")).put("id", State.takeId(s)).put("trash", new JSONArray());
        Map<String, JSONObject> mine = a == null ? new LinkedHashMap<>() : byUid(State.items(a));
        Map<String, JSONObject> theirs = b == null ? new LinkedHashMap<>() : byUid(State.items(b));
        boolean theirOrder = b != null && (a == null || b.optLong("ord") >= a.optLong("ord"));
        if (b != null && (a == null || b.optLong("mod") >= a.optLong("mod"))) d.put("name", b.optString("name")).put("mod", b.optLong("mod"));
        if (theirOrder) d.put("ord", b.optLong("ord"));

        Map<String, JSONObject> order = new LinkedHashMap<>(theirOrder ? theirs : mine);
        order.putAll(theirOrder ? mine : theirs);
        JSONArray items = new JSONArray();
        for (String uid : order.keySet()) {
            JSONObject x = mine.get(uid), y = theirs.get(uid);
            JSONObject win = x == null || y != null && y.optLong("mod") >= x.optLong("mod") ? y : x;
            Long dead = gone.get(uid);
            if (dead != null && dead >= win.optLong("mod")) continue;
            items.put(new JSONObject(win.toString()).put("id", x != null ? x.optLong("id") : State.takeId(s)));
        }
        return d.put("items", items);
    }

    /** Whether two JSON values hold the same, in whatever order the keys are. */
    static boolean same(Object a, Object b) {
        if (a instanceof JSONObject && b instanceof JSONObject) {
            JSONObject x = (JSONObject) a, y = (JSONObject) b;
            if (x.length() != y.length()) return false;
            for (Iterator<String> k = x.keys(); k.hasNext(); ) {
                String key = k.next();
                if (!y.has(key) || !same(x.opt(key), y.opt(key))) return false;
            }
            return true;
        }
        if (a instanceof JSONArray && b instanceof JSONArray) {
            JSONArray x = (JSONArray) a, y = (JSONArray) b;
            if (x.length() != y.length()) return false;
            for (int i = 0; i < x.length(); i++) if (!same(x.opt(i), y.opt(i))) return false;
            return true;
        }
        if (a instanceof Number && b instanceof Number) return ((Number) a).longValue() == ((Number) b).longValue();
        return a == null ? b == null : a.equals(b);
    }

    private static boolean unused(JSONObject d) {
        return d.optLong("mod") == 0 && State.items(d).length() == 0;
    }

    private static long lastChange(JSONObject d) throws JSONException {
        if (d == null) return -1;
        long last = d.optLong("mod");
        for (JSONObject it : list(State.items(d))) last = Math.max(last, it.optLong("mod"));
        return last;
    }

    private static Map<String, JSONObject> byUid(JSONArray list) throws JSONException {
        Map<String, JSONObject> m = new LinkedHashMap<>();
        for (JSONObject o : list(list)) m.put(o.getString("uid"), o);
        return m;
    }

    private static List<JSONObject> list(JSONArray a) throws JSONException {
        List<JSONObject> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.getJSONObject(i));
        return l;
    }
}
