package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class StateTest {
    private static final String V1 = "{\"items\":[{\"id\":1,\"text\":\"a\"},{\"id\":2,\"text\":\"b\",\"check\":true},"
            + "{\"id\":3,\"text\":\"c\",\"check\":false,\"on\":\"있음\",\"off\":\"없음\"}],"
            + "\"trash\":[{\"item\":{\"id\":9,\"text\":\"old\"},\"index\":1,\"replace\":false}],\"next\":10,\"theme\":2,\"edit\":true}";

    private static String texts(JSONObject doc) throws Exception {
        StringBuilder b = new StringBuilder();
        JSONArray items = State.items(doc);
        for (int i = 0; i < items.length(); i++) b.append(items.getJSONObject(i).getString("text"));
        return b.toString();
    }

    private static JSONObject v1() throws Exception {
        return State.open(V1, 100).state;
    }

    private static long first(JSONObject s) throws Exception {
        return State.docs(s).getJSONObject(0).getLong("id");
    }

    @Test
    public void v1ItemsMoveIntoOneDocumentInOrder() throws Exception {
        State.Opened o = State.open(V1, 100);
        JSONObject doc = State.docs(o.state).getJSONObject(0);
        assertEquals(1, State.docs(o.state).length());
        assertEquals("메모", doc.getString("name"));
        assertEquals("abc", texts(doc));
        assertTrue(State.items(doc).getJSONObject(1).getBoolean("check"));
        assertEquals("있음", State.items(doc).getJSONObject(2).getString("on"));
        assertEquals(2, o.state.getInt("theme"));
        assertEquals("state_v1_backup", o.backupKey);
    }

    @Test
    public void v1TrashCanStillBeUndone() throws Exception {
        JSONObject s = v1();
        assertTrue(State.apply(s, first(s), "undo", 0, 200));
        assertEquals("aoldbc", texts(State.doc(s, first(s))));
    }

    @Test
    public void migratedIdsAreUnique() throws Exception {
        JSONObject s = v1();
        JSONArray items = State.items(State.doc(s, first(s)));
        assertNotEquals(items.getJSONObject(0).getString("uid"), items.getJSONObject(1).getString("uid"));
        assertTrue(s.getLong("next") > first(s));
        assertEquals(-1, State.indexOf(items, first(s)));
    }

    @Test
    public void openingV2ChangesNothing() throws Exception {
        String saved = v1().toString();
        State.Opened o = State.open(saved, 999);
        assertEquals(new JSONObject(saved).toString(), o.state.toString());
        assertNull(o.backupKey);
    }

    @Test
    public void nothingSavedGivesOneEmptyDocument() throws Exception {
        State.Opened o = State.open(null, 1);
        assertEquals(1, State.docs(o.state).length());
        assertEquals("", texts(State.docs(o.state).getJSONObject(0)));
        assertNull(o.backupKey);
    }

    @Test
    public void brokenDataIsKeptAside() throws Exception {
        State.Opened o = State.open("{\"items\":[{", 1);
        assertEquals("state_broken", o.backupKey);
        assertEquals(1, State.docs(o.state).length());
    }

    @Test
    public void toggleFlipsOnlyCheckItemsAndMarksTheChange() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        State.apply(s, d, "toggle", 2, 500);
        State.apply(s, d, "toggle", 1, 500);
        JSONObject b = State.find(State.doc(s, d), 2);
        assertFalse(b.getBoolean("check"));
        assertEquals(500, b.getLong("mod"));
        assertFalse(State.find(State.doc(s, d), 1).has("check"));
    }

    @Test
    public void moveStopsAtTheEnds() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        State.apply(s, d, "up", 1, 1);
        assertEquals("abc", texts(State.doc(s, d)));
        State.apply(s, d, "down", 1, 1);
        assertEquals("bac", texts(State.doc(s, d)));
        State.apply(s, d, "down", 3, 1);
        assertEquals("bac", texts(State.doc(s, d)));
    }

    @Test
    public void removeAndUndoRestoresThePlace() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        State.apply(s, d, "remove", 2, 300);
        assertEquals("ac", texts(State.doc(s, d)));
        State.apply(s, d, "undo", 0, 400);
        assertEquals("abc", texts(State.doc(s, d)));
        assertEquals(400, State.find(State.doc(s, d), 2).getLong("mod"));
    }

    @Test
    public void editKeepsTheTickAndCanBeUndone() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        assertTrue(State.update(s, d, 2, State.fields("B", true, "O", "X"), 300));
        JSONObject b = State.find(State.doc(s, d), 2);
        assertEquals("B", b.getString("text"));
        assertTrue(b.getBoolean("check"));
        assertEquals("O", b.getString("on"));
        State.apply(s, d, "undo", 0, 400);
        assertEquals("abc", texts(State.doc(s, d)));
        assertFalse(State.find(State.doc(s, d), 2).has("on"));
    }

    @Test
    public void addStopsAtTheLimit() throws Exception {
        JSONObject s = State.open(null, 1).state;
        for (int i = 0; i < State.MAX_ITEMS; i++) assertTrue(State.add(s, first(s), State.fields("x", false, null, null), 1));
        assertFalse(State.add(s, first(s), State.fields("x", false, null, null), 1));
    }

    @Test
    public void moveToPutsTheItemAtAnyPlace() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        assertTrue(State.moveTo(s, d, 1, 2, 700));
        assertEquals("bca", texts(State.doc(s, d)));
        assertEquals(700, State.doc(s, d).getLong("ord"));
        assertTrue(State.moveTo(s, d, 1, 0, 701));
        assertEquals("abc", texts(State.doc(s, d)));
        assertFalse(State.moveTo(s, d, 1, 0, 702));
        assertFalse(State.moveTo(s, d, 1, 3, 702));
        assertFalse(State.moveTo(s, d, 99, 0, 702));
        assertEquals("abc", texts(State.doc(s, d)));
    }

    @Test
    public void rewordChangesOnlyTheWords() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        State.update(s, d, 3, State.fields("c", true, "있음", "없음", "2026-12-31", true, false), 200);
        assertTrue(State.reword(s, d, 3, " new ", 300));
        JSONObject it = State.find(State.doc(s, d), 3);
        assertEquals("new", it.getString("text"));
        assertEquals("있음", it.getString("on"));
        assertEquals("2026-12-31", it.getString("due"));
        assertTrue(it.getBoolean("autoDelete"));
        assertEquals(300, it.getLong("mod"));
        State.apply(s, d, "undo", 0, 400);
        assertEquals("c", State.find(State.doc(s, d), 3).getString("text"));
    }

    @Test
    public void rewordIgnoresEmptyAndSameWords() throws Exception {
        JSONObject s = v1();
        long d = first(s);
        int trash = State.doc(s, d).getJSONArray("trash").length();
        assertFalse(State.reword(s, d, 1, "  ", 300));
        assertFalse(State.reword(s, d, 1, "a", 300));
        assertFalse(State.reword(s, d, 99, "x", 300));
        assertEquals(trash, State.doc(s, d).getJSONArray("trash").length());
    }

    // ---- documents ----

    @Test
    public void itemsOfDocumentsStayApart() throws Exception {
        JSONObject s = v1();
        long d = State.addDoc(s, " 장보기 ", 5);
        assertTrue(State.add(s, d, State.fields("milk", true, null, null), 5));
        assertEquals("장보기", State.doc(s, d).getString("name"));
        assertEquals("milk", texts(State.doc(s, d)));
        assertEquals("abc", texts(State.doc(s, first(s))));
        // a tap that carries an item of another document does nothing
        assertFalse(State.apply(s, d, "remove", 1, 6));
        assertEquals("abc", texts(State.doc(s, first(s))));
    }

    @Test
    public void emptyDocumentNamesAreRefused() throws Exception {
        JSONObject s = v1();
        assertEquals(-1, State.addDoc(s, "  ", 5));
        assertFalse(State.renameDoc(s, first(s), " ", 5));
        assertTrue(State.renameDoc(s, first(s), "집", 5));
        assertFalse("the same name is no change", State.renameDoc(s, first(s), "집", 6));
        assertEquals("집", State.doc(s, first(s)).getString("name"));
    }

    @Test
    public void lastDocumentCanBeDeleted() throws Exception {
        JSONObject s = v1();
        long old = first(s);
        assertTrue(State.deleteDoc(s, old, 5));
        assertNull(State.doc(s, old));
        assertEquals("nothing is listed", 0, State.shownDocs(s).length());
        assertEquals("it stays so after a restart", 0, State.shownDocs(State.open(s.toString(), 6).state).length());
        assertFalse("there is nothing left to delete", State.deleteDoc(s, first(s), 7));
    }

    @Test
    public void widgetCanAddAfterTheLastDocumentIsDeleted() throws Exception {
        JSONObject s = v1();
        State.deleteDoc(s, first(s), 5);
        assertTrue(State.add(s, State.docOrFirst(s, -1).getLong("id"), State.fields("new", false, null, null), 6));
        assertEquals(1, State.shownDocs(s).length());
        assertEquals(1, State.items(State.shownDocs(s).getJSONObject(0)).length());
    }

    @Test
    public void newDocumentTakesThePlaceOfTheHiddenOne() throws Exception {
        JSONObject s = v1();
        State.deleteDoc(s, first(s), 5);
        long d = State.addDoc(s, "x", 6);
        assertEquals(1, State.docs(s).length());
        assertEquals("a widget shows it", d, State.docOrFirst(s, -1).getLong("id"));
    }

    @Test
    public void firstDocumentOfANewInstallIsListed() {
        assertEquals(1, State.shownDocs(State.open(null, 1).state).length());
    }

    @Test
    public void onlyAStateThatWasNeverUsedIsUntouched() throws Exception {
        assertTrue(State.untouched(empty()));

        JSONObject used = empty();
        add(used, "우유", 2);
        assertFalse(State.untouched(used));
        assertTrue(State.apply(used, first(used), "remove", State.items(State.doc(used, first(used))).getJSONObject(0).getLong("id"), 3));
        assertFalse("its memo can still come back", State.untouched(used));

        JSONObject renamed = empty();
        assertTrue(State.renameDoc(renamed, first(renamed), "장보기", 2));
        assertFalse(State.untouched(renamed));

        JSONObject two = empty();
        State.addDoc(two, "여행", 2);
        assertFalse(State.untouched(two));

        JSONObject emptied = empty();
        assertTrue(State.deleteDoc(emptied, first(emptied), 2));
        assertFalse(State.untouched(emptied));
    }

    @Test
    public void deletedDocumentFallsBackToTheFirst() throws Exception {
        JSONObject s = v1();
        long d = State.addDoc(s, "x", 5);
        assertTrue(State.deleteDoc(s, d, 6));
        assertNull(State.doc(s, d));
        assertEquals(first(s), State.docOrFirst(s, d).getLong("id"));
    }

    // ---- undo and redo ----

    /** An empty document, and what is done to it one second after the other. */
    private static JSONObject empty() {
        return State.open(null, 1).state;
    }

    private static void add(JSONObject s, String text, long now) throws Exception {
        assertTrue(State.add(s, first(s), State.fields(text, true, null, null), now));
    }

    private static String after(JSONObject s, String op, long now) throws Exception {
        State.apply(s, first(s), op, 0, now);
        return texts(State.doc(s, first(s)));
    }

    private static long idOf(JSONObject s, int index) throws Exception {
        return State.items(State.doc(s, first(s))).getJSONObject(index).getLong("id");
    }

    @Test
    public void undoTakesBackAnAddition() throws Exception {
        JSONObject s = empty();
        add(s, "a", 10);
        add(s, "b", 11);
        assertEquals("a", after(s, "undo", 12));
        assertEquals("", after(s, "undo", 13));
        assertFalse("nothing is left to undo", State.apply(s, first(s), "undo", 0, 14));
    }

    @Test
    public void addEditDeleteAreUndoneAndRedoneInOrder() throws Exception {
        JSONObject s = empty();
        add(s, "a", 10);
        State.reword(s, first(s), idOf(s, 0), "b", 11);
        State.apply(s, first(s), "remove", idOf(s, 0), 12);
        assertEquals("b", after(s, "undo", 13));
        assertEquals("a", after(s, "undo", 14));
        assertEquals("", after(s, "undo", 15));
        assertEquals("a", after(s, "redo", 16));
        assertEquals("b", after(s, "redo", 17));
        assertEquals("", after(s, "redo", 18));
        assertFalse("nothing is left to redo", State.apply(s, first(s), "redo", 0, 19));
        assertEquals("b", after(s, "undo", 20));
    }

    @Test
    public void redoBringsBackTheSameItemAtItsPlace() throws Exception {
        JSONObject s = empty();
        add(s, "a", 10);
        add(s, "b", 11);
        State.moveTo(s, first(s), idOf(s, 1), 0, 12);
        State.apply(s, first(s), "toggle", idOf(s, 0), 13);
        String uid = State.items(State.doc(s, first(s))).getJSONObject(0).getString("uid");
        assertEquals("a", after(s, "undo", 14));
        assertEquals("ba", after(s, "redo", 15));
        JSONObject b = State.items(State.doc(s, first(s))).getJSONObject(0);
        assertEquals(uid, b.getString("uid"));
        assertTrue("its tick stays", b.getBoolean("check"));
    }

    @Test
    public void anotherChangeEndsRedo() throws Exception {
        for (String change : new String[]{"add", "update", "reword", "remove"}) {
            JSONObject s = empty();
            add(s, "a", 10);
            add(s, "b", 11);
            assertEquals("a", after(s, "undo", 12));
            switch (change) {
                case "add": add(s, "c", 13); break;
                case "update": State.update(s, first(s), idOf(s, 0), State.fields("c", false, null, null), 13); break;
                case "reword": State.reword(s, first(s), idOf(s, 0), "c", 13); break;
                default: State.apply(s, first(s), "remove", idOf(s, 0), 13);
            }
            assertFalse(change, State.apply(s, first(s), "redo", 0, 14));
        }
    }

    @Test
    public void tickAndMoveKeepRedo() throws Exception {
        JSONObject s = empty();
        add(s, "a", 10);
        add(s, "b", 11);
        add(s, "c", 12);
        assertEquals("ab", after(s, "undo", 13));
        State.apply(s, first(s), "toggle", idOf(s, 0), 14);
        State.apply(s, first(s), "down", idOf(s, 0), 15);
        assertEquals("bac", after(s, "redo", 16));
    }

    @Test
    public void automaticDeletionKeepsRedo() throws Exception {
        JSONObject s = empty();
        State.add(s, first(s), State.fields("due", false, null, null, "2026-01-01", true, false), 10);
        add(s, "a", 11);
        assertEquals("due", after(s, "undo", 12));
        assertTrue(State.purgeExpired(s, java.time.LocalDate.of(2026, 1, 2), 13));
        assertEquals("a", after(s, "redo", 14));
    }

    @Test
    public void manyAdditionsDoNotPushOutADeletion() throws Exception {
        JSONObject s = empty();
        add(s, "x", 10);
        State.apply(s, first(s), "remove", idOf(s, 0), 11);
        for (int i = 0; i < 49; i++) add(s, "n", 12);
        for (int i = 0; i < 49; i++) after(s, "undo", 13);
        assertEquals("x", after(s, "undo", 14));
    }
}
