package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The file of export and import: all documents and their items, and in "looks" the saved themes,
 * pairs of words and templates. The chosen theme and the settings are not in it.
 */
final class Backup {
    private Backup() {}

    private static final String APP = "checkmemo";

    static String write(JSONObject s, JSONObject looks) throws JSONException {
        JSONObject f = Merge.export(s).put("app", APP).put("looks", Looks.export(looks));
        f.remove("gone");
        // Merge.export() sorts the documents by uid; the file keeps them as they are listed here
        JSONArray docs = new JSONArray();
        for (JSONObject d : Merge.list(State.docs(s))) {
            for (JSONObject x : Merge.list(f.getJSONArray("docs"))) if (x.getString("uid").equals(d.getString("uid"))) docs.put(x);
        }
        return f.put("docs", docs).toString(2);
    }

    /** Throws when the text is not such a file, or has no document. */
    static JSONObject read(String text) throws JSONException {
        JSONObject f = Merge.read(text);
        if (!APP.equals(f.optString("app")) || f.getJSONArray("docs").length() == 0) throw new JSONException("not a backup");
        f.remove("gone");
        return f;
    }

    static int countItems(JSONObject file) throws JSONException {
        int n = 0;
        for (JSONObject d : Merge.list(file.getJSONArray("docs"))) n += d.getJSONArray("items").length();
        return n;
    }

    /** Adds the file to what is here. Deleted things in the file come back; a later change here stays. */
    static JSONObject add(JSONObject local, JSONObject file) throws JSONException {
        JSONObject s = new JSONObject(local.toString()), f = new JSONObject(file.toString());
        for (JSONObject d : Merge.list(f.getJSONArray("docs"))) {
            revive(s, d);
            for (JSONObject it : Merge.list(d.getJSONArray("items"))) revive(s, it);
        }
        return Merge.merge(s, f);
    }

    private static void revive(JSONObject s, JSONObject o) throws JSONException {
        o.put("mod", Math.max(o.optLong("mod"), State.unbury(s, o.getString("uid")) + 1));
    }

    /** Puts the file in the place of everything here. A document that was here before keeps its id, for the widgets. */
    static JSONObject replace(JSONObject local, JSONObject file, long now) throws JSONException {
        JSONObject s = new JSONObject(local.toString()), f = new JSONObject(file.toString());
        long last = now;
        for (JSONObject g : Merge.list(State.gone(s))) last = Math.max(last, g.optLong("mod"));
        for (JSONObject d : Merge.list(State.docs(s))) {
            last = Math.max(last, Math.max(Merge.lastChange(d), d.optLong("ord")));
        }
        for (JSONObject d : Merge.list(State.docs(s))) {
            State.bury(s, d.getString("uid"), last);
            for (JSONObject it : Merge.list(State.items(d))) State.bury(s, it.getString("uid"), last);
        }
        for (JSONObject d : Merge.list(f.getJSONArray("docs"))) {
            d.put("mod", last + 1).put("ord", last + 1);
            for (JSONObject it : Merge.list(d.getJSONArray("items"))) it.put("mod", last + 1);
        }
        JSONArray before = State.docs(s);
        JSONObject r = Merge.merge(s.put("docs", new JSONArray()), f);
        for (JSONObject d : Merge.list(State.docs(r))) {
            for (JSONObject old : Merge.list(before)) if (old.getString("uid").equals(d.getString("uid"))) d.put("id", old.getLong("id"));
        }
        return r;
    }
}
