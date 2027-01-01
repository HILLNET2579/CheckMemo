package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

public class TemplatesTest {

    private JSONObject s, l;
    private long doc;

    @Before
    public void start() throws Exception {
        s = State.open(null, 1).state;
        l = Looks.empty();
        doc = State.addDoc(s, "여행", 1);
        State.add(s, doc, State.fields("여권", true, "챙김", "아직", "2027-01-01", true, false), 2);
        State.add(s, doc, State.fields("일찍 출발", false, null, null), 3);
        State.apply(s, doc, "toggle", State.items(State.doc(s, doc)).getJSONObject(0).getLong("id"), 4);
    }

    private JSONArray made(JSONObject t) throws Exception {
        long id = Templates.make(s, "새것", t, LocalDate.of(2026, 12, 30), 10);
        return State.items(State.doc(s, id));
    }

    @Test
    public void aTemplateKeepsTheWordsButNotTheTicksOrDates() throws Exception {
        assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), false));
        JSONArray items = made(Templates.all(l).get(2));
        JSONObject first = items.getJSONObject(0);
        assertEquals("여권", first.getString("text"));
        assertEquals("챙김", first.getString("on"));
        assertFalse(first.getBoolean("check"));
        assertFalse(first.has("due") || first.has("autoDelete"));
        assertFalse(State.isCheck(items.getJSONObject(1)));
    }

    @Test
    public void savingAgainAsksAndThenReplaces() throws Exception {
        Templates.save(l, State.doc(s, doc), false);
        String uid = Templates.all(l).get(2).getString("uid");
        State.add(s, doc, State.fields("충전기", true, null, null), 5);
        assertEquals(Templates.Saved.EXISTS, Templates.save(l, State.doc(s, doc), false));
        assertEquals(2, Templates.all(l).get(2).getJSONArray("items").length());
        assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), true));
        assertEquals(3, Templates.all(l).size());
        assertEquals(3, Templates.all(l).get(2).getJSONArray("items").length());
        assertEquals(uid, Templates.all(l).get(2).getString("uid"));
    }

    @Test
    public void emptyDocumentsAndFullListsAreRefused() throws Exception {
        long empty = State.addDoc(s, "빈 것", 5);
        assertEquals(Templates.Saved.EMPTY, Templates.save(l, State.doc(s, empty), false));
        for (int i = 0; i < Templates.MAX; i++) {
            State.renameDoc(s, doc, "t" + i, 6);
            assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), false));
        }
        assertEquals("replacing needs no room", Templates.Saved.YES, Templates.save(l, State.doc(s, doc), true));
        State.renameDoc(s, doc, "one more", 7);
        assertEquals(Templates.Saved.FULL, Templates.save(l, State.doc(s, doc), false));
    }

    @Test
    public void theBuiltInOnesStay() throws Exception {
        List<JSONObject> all = Templates.all(l);
        assertEquals("장바구니", all.get(0).getString("name"));
        assertEquals("기능 예시", all.get(1).getString("name"));
        assertEquals(-1, Templates.remove(l, all.get(0).getString("uid")));
        assertEquals(5, made(all.get(0)).length());
        JSONArray tour = made(all.get(1));
        assertEquals("우산 (왼쪽 상자를 눌러 상태를 바꿔요)", tour.getJSONObject(2).getString("text"));
        assertEquals("있음", tour.getJSONObject(2).getString("on"));
        assertEquals("여행 숙소 (왼쪽 상자를 눌러 상태를 바꿔요)", tour.getJSONObject(3).getString("text"));
        assertEquals("2027-01-02", tour.getJSONObject(4).getString("due"));
        assertFalse(tour.getJSONObject(4).has("in"));
        assertEquals(6, tour.length());
        assertFalse("a plain memo with a date", State.isCheck(tour.getJSONObject(5)));
        assertEquals("2027-01-06", tour.getJSONObject(5).getString("due"));
    }

    @Test
    public void aNewDocumentHasNothingToUndo() throws Exception {
        long id = Templates.make(s, "장보기", Templates.all(l).get(0), LocalDate.of(2026, 12, 30), 10);
        assertFalse(State.canUndo(State.doc(s, id)));
        assertEquals(-1, Templates.make(s, " ", Templates.all(l).get(0), LocalDate.of(2026, 12, 30), 10));
    }

    @Test
    public void noDocumentIsMadeWhenThereAreTooMany() throws Exception {
        while (State.addDoc(s, "d", 5) >= 0) { }
        String before = s.toString();
        assertEquals(-1, Templates.make(s, "장보기", Templates.all(l).get(0), LocalDate.of(2026, 12, 30), 10));
        assertEquals(before, s.toString());
    }

    @Test
    public void theExamplesTakeThePlaceOfTheUntouchedDocument() throws Exception {
        JSONObject fresh = State.open(null, 1).state;
        assertTrue(Templates.start(fresh, LocalDate.of(2026, 12, 28), 10));
        // A widget without a document of its own shows the first one
        long id = State.docOrFirst(fresh, -1).getLong("id");
        assertEquals(1, State.docs(fresh).length());
        assertEquals("기능 예시", State.doc(fresh, id).getString("name"));
        assertEquals(6, State.items(State.doc(fresh, id)).length());
    }

    @Test
    public void theExamplesLeaveAMemoThatIsThere() throws Exception {
        JSONObject used = State.open(null, 1).state;
        long first = State.docs(used).getJSONObject(0).getLong("id");
        State.add(used, first, State.fields("우유", true, null, null), 2);
        assertFalse(Templates.start(used, LocalDate.of(2026, 12, 28), 10));
        assertEquals(1, State.docs(used).length());
        assertEquals(1, State.items(State.doc(used, first)).length());
    }

    private void save(String name) throws Exception {
        State.renameDoc(s, doc, name, 6);
        assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), false));
    }

    @Test
    public void aDeletedTemplateComesBackAsItWas() throws Exception {
        for (String name : new String[]{"a", "b", "c"}) save(name);
        String before = Templates.saved(l).toString();
        JSONObject b = Templates.saved(l).getJSONObject(1);
        int at = Templates.remove(l, b.getString("uid"));
        assertEquals(1, at);
        assertEquals(2, Templates.saved(l).length());
        assertEquals(Templates.Saved.YES, Templates.putBack(l, at, b));
        assertEquals(before, Templates.saved(l).toString());
    }

    @Test
    public void theLastTemplateComesBackIntoAnEmptyList() throws Exception {
        save("a");
        JSONObject a = Templates.saved(l).getJSONObject(0);
        Templates.remove(l, a.getString("uid"));
        // Its place may be past the end when others went too
        assertEquals(Templates.Saved.YES, Templates.putBack(l, 5, a));
        assertEquals("a", Templates.saved(l).getJSONObject(0).getString("name"));
    }

    @Test
    public void aTemplateDoesNotComeBackOverAnotherOfItsName() throws Exception {
        save("a");
        JSONObject a = Templates.saved(l).getJSONObject(0);
        Templates.remove(l, a.getString("uid"));
        save("a");
        String now = l.toString();
        assertEquals(Templates.Saved.EXISTS, Templates.putBack(l, 0, a));
        assertEquals(now, l.toString());
    }

    @Test
    public void aTemplateDoesNotComeBackIntoAFullList() throws Exception {
        save("gone");
        JSONObject gone = Templates.saved(l).getJSONObject(0);
        Templates.remove(l, gone.getString("uid"));
        for (int i = 0; i < Templates.MAX; i++) save("t" + i);
        assertEquals(Templates.Saved.FULL, Templates.putBack(l, 0, gone));
        assertEquals(Templates.MAX, Templates.saved(l).length());
    }
}
