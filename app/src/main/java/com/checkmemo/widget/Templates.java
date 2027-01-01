package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Documents to start from, without Android, so that it can be tested on a PC. The saved ones are in "templates" of
 * Looks, apart from the memos: [{uid, name, items:[{text, check, on, off}]}]. It may be absent.
 * The two built-in ones are only here. Their "in" is a date, as the number of days from when the document is made.
 */
final class Templates {
    private Templates() {}

    static final int MAX = 20;
    private static final String KEY = "templates", CART = "cart", TOUR = "tour";

    enum Saved { YES, EMPTY, EXISTS, FULL }

    /** The built-in ones, then the saved ones. */
    static List<JSONObject> all(JSONObject l) throws JSONException {
        List<JSONObject> all = new ArrayList<>();
        JSONArray cart = new JSONArray();
        for (String s : new String[]{"우유", "달걀", "빵", "과일", "휴지"}) cart.put(State.fields(s, true, null, null));
        all.add(of(CART, "장바구니", cart));
        all.add(tour());
        for (int i = 0; i < saved(l).length(); i++) if (saved(l).optJSONObject(i) != null) all.add(saved(l).optJSONObject(i));
        return all;
    }

    private static JSONObject tour() throws JSONException {
        return of(TOUR, "기능 예시", new JSONArray()
                .put(State.fields("글자를 누르면 수정하고, 위젯의 맨 위 오른쪽 버튼을 누르면 지우거나 옮길 수 있어요", false, null, null))
                .put(State.fields("상자를 눌러서 체크해 보세요", true, null, null))
                .put(State.fields("우산 (왼쪽 상자를 눌러 상태를 바꿔요)", true, "있음", "없음"))
                .put(State.fields("여행 숙소 (왼쪽 상자를 눌러 상태를 바꿔요)", true, "확정", "미정"))
                .put(State.fields("날짜를 넣으면 이렇게 보여요", true, null, null).put("in", 3))
                .put(State.fields("일반 메모에도 날짜를 넣을 수 있어요", false, null, null).put("in", 7)));
    }

    private static JSONObject of(String uid, String name, JSONArray items) throws JSONException {
        return new JSONObject().put("uid", uid).put("name", name).put("items", items);
    }

    static boolean builtIn(JSONObject t) {
        return CART.equals(t.optString("uid")) || TOUR.equals(t.optString("uid"));
    }

    static JSONArray saved(JSONObject l) {
        JSONArray a = l.optJSONArray(KEY);
        return a == null ? new JSONArray() : a;
    }

    private static int indexOf(JSONObject l, String key, String value) {
        for (int i = 0; i < saved(l).length(); i++) {
            JSONObject t = saved(l).optJSONObject(i);
            if (t != null && t.optString(key).equals(value)) return i;
        }
        return -1;
    }

    /** The items without their ticks and dates. Those without words are left out. */
    private static JSONArray clean(JSONArray items) throws JSONException {
        JSONArray to = new JSONArray();
        for (int i = 0; items != null && i < items.length() && to.length() < State.MAX_ITEMS; i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null || it.isNull("text") || it.optString("text").trim().isEmpty()) continue;
            to.put(State.fields(it.optString("text"), State.isCheck(it), State.word(it, true), State.word(it, false)));
        }
        return to;
    }

    /** Keeps a document under its name. replace: also in the place of the saved one with the same name. */
    static Saved save(JSONObject l, JSONObject doc, boolean replace) throws JSONException {
        JSONArray items = clean(State.items(doc)), list = saved(l);
        if (items.length() == 0) return Saved.EMPTY;
        String name = Looks.cut(doc.optString("name"), Looks.NAME_MAX);
        int at = indexOf(l, "name", name);
        if (at >= 0 && !replace) return Saved.EXISTS;
        if (at >= 0) list.getJSONObject(at).put("items", items);
        else if (list.length() >= MAX) return Saved.FULL;
        else list.put(of(UUID.randomUUID().toString(), name, items));
        l.put(KEY, list);
        return Saved.YES;
    }

    /** Returns the place that it had, or -1. */
    static int remove(JSONObject l, String uid) {
        int at = indexOf(l, "uid", uid);
        if (at >= 0) saved(l).remove(at);
        return at;
    }

    /** Undoes remove(), unless there is another of its name by now or the list is full. */
    static Saved putBack(JSONObject l, int at, JSONObject t) throws JSONException {
        if (indexOf(l, "uid", t.optString("uid")) >= 0 || indexOf(l, "name", t.optString("name")) >= 0) return Saved.EXISTS;
        if (saved(l).length() >= MAX) return Saved.FULL;
        l.put(KEY, Looks.insert(saved(l), at, t));
        return Saved.YES;
    }

    /** Adds those of a file that are not here. Returns whether some had no room. */
    static boolean take(JSONObject l, JSONArray from) throws JSONException {
        boolean full = false;
        JSONArray list = saved(l);
        for (int i = 0; from != null && i < from.length(); i++) {
            JSONObject t = from.optJSONObject(i);
            if (t == null || t.isNull("uid") || t.isNull("name")) continue;
            String uid = t.optString("uid"), name = Looks.cut(t.optString("name"), Looks.NAME_MAX);
            JSONArray items = clean(t.optJSONArray("items"));
            if (uid.isEmpty() || name.isEmpty() || items.length() == 0 || builtIn(t) || indexOf(l, "uid", uid) >= 0) continue;
            if (list.length() >= MAX) {
                full = true;
                continue;
            }
            l.put(KEY, list.put(of(uid, name, items)));
        }
        return full;
    }

    /** Makes a document, empty when template is null. Returns its id, or -1 for an empty name or too many documents. */
    static long make(JSONObject s, String name, JSONObject template, LocalDate today, long now) throws JSONException {
        long id = State.addDoc(s, name, now);
        if (id < 0 || template == null) return id;
        JSONArray items = template.getJSONArray("items");
        for (int i = 0; i < items.length(); i++) {
            JSONObject f = new JSONObject(items.getJSONObject(i).toString());
            int in = f.optInt("in");
            f.remove("in");
            if (in > 0) f.put("due", today.plusDays(in).toString());
            State.add(s, id, f, now);
        }
        // Undo is for what the user did in the document, not for how it came to be
        State.doc(s, id).put("trash", new JSONArray());
        return id;
    }

    /** Puts the examples in the place of the empty document of a new user, so that a widget shows them. Leaves a used state alone. */
    static boolean start(JSONObject s, LocalDate today, long now) throws JSONException {
        if (!State.untouched(s)) return false;
        // addDoc() takes away a document that only stands in
        State.docs(s).getJSONObject(0).put("blank", true);
        JSONObject tour = tour();
        return make(s, tour.getString("name"), tour, today, now) >= 0;
    }
}
