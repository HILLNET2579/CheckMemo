package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Two documents to try things on in the guide. They work like real ones, but are only here and never saved. */
final class GuideDemo {
    private static final int MAX = 6;

    private JSONObject s;
    private int shown;

    GuideDemo() {
        fill();
    }

    private void fill() {
        try {
            s = State.open(null, 1).state;
            long start = State.docs(s).getJSONObject(0).getLong("id");
            make("장보기", "우유", "달걀", "빵");
            make("여행 준비", "여권", "충전기", "우산");
            State.deleteDoc(s, start, 1);
            State.items(State.docs(s).getJSONObject(0)).getJSONObject(0).put("check", true);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private void make(String name, String... items) throws JSONException {
        long id = State.addDoc(s, name, 1);
        for (String i : items) State.add(s, id, State.fields(i, true, null, null), 1);
    }

    private JSONObject doc() {
        return State.docs(s).optJSONObject(shown);
    }

    String name() {
        return doc().optString("name");
    }

    JSONArray items() {
        return State.items(doc());
    }

    /** Shows the other document. */
    void next() {
        shown = 1 - shown;
    }

    void add() {
        if (items().length() >= MAX) return;
        try {
            State.add(s, doc().optLong("id"), State.fields("새 항목", true, null, null), 1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** op: as in State.apply(). When nothing is left, the examples come back. */
    void apply(String op, long id) {
        try {
            State.apply(s, doc().optLong("id"), op, id, 1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        if (items().length() == 0) fill();
    }

    void move(int from, int to) {
        try {
            State.moveTo(s, doc().optLong("id"), items().getJSONObject(from).getLong("id"), to, 1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
