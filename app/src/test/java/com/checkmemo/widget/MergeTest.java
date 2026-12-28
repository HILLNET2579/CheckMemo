package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

public class MergeTest {
    private JSONObject a, b;

    /** Two devices that already share one document with items x, y. */
    @Before
    public void twoDevices() throws Exception {
        a = State.open(null, 1).state;
        add(a, "x", 10);
        add(a, "y", 11);
        b = Merge.merge(State.open(null, 1).state, sent(a));
    }

    private static JSONObject sent(JSONObject s) throws Exception {
        return Merge.read(Merge.export(s).toString());
    }

    private static long doc(JSONObject s) {
        return State.docOrFirst(s, -1).optLong("id");
    }

    private static void add(JSONObject s, String text, long now) throws Exception {
        assertTrue(State.add(s, doc(s), State.fields(text, true, null, null), now));
    }

    private static JSONObject item(JSONObject s, String text) {
        for (int k = 0; k < State.docs(s).length(); k++) {
            JSONArray items = State.items(State.docs(s).optJSONObject(k));
            for (int i = 0; i < items.length(); i++) if (items.optJSONObject(i).optString("text").equals(text)) return items.optJSONObject(i);
        }
        return null;
    }

    private static void op(JSONObject s, String op, String text, long now) throws Exception {
        assertTrue(State.apply(s, doc(s), op, text == null ? 0 : item(s, text).optLong("id"), now));
    }

    private static String texts(JSONObject s) {
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < State.docs(s).length(); k++) {
            JSONArray items = State.items(State.docs(s).optJSONObject(k));
            out.append(k > 0 ? "|" : "");
            for (int i = 0; i < items.length(); i++) out.append(items.optJSONObject(i).optString("text"));
        }
        return out.toString();
    }

    /** a sends, b merges and sends, a merges. */
    private void sync() throws Exception {
        b = Merge.merge(b, sent(a));
        a = Merge.merge(a, sent(b));
        assertTrue(Merge.same(Merge.export(a), Merge.export(b)));
    }

    @Test
    public void newDeviceTakesOverTheDocument() {
        assertEquals("xy", texts(b));
        assertEquals(1, State.docs(b).length());
    }

    @Test
    public void additionsOfBothSidesStay() throws Exception {
        add(a, "p", 20);
        add(b, "q", 21);
        sync();
        for (JSONObject s : new JSONObject[]{a, b}) for (String t : new String[]{"x", "y", "p", "q"}) assertTrue(item(s, t) != null);
    }

    @Test
    public void idsStayUniqueOnEachDevice() throws Exception {
        add(a, "p", 20);
        add(b, "q", 21);
        sync();
        for (JSONObject s : new JSONObject[]{a, b}) {
            Set<Long> ids = new HashSet<>();
            JSONArray items = State.items(State.docOrFirst(s, -1));
            for (int i = 0; i < items.length(); i++) assertTrue(ids.add(items.optJSONObject(i).optLong("id")));
            assertEquals(4, ids.size());
        }
    }

    @Test
    public void laterChangeWins() throws Exception {
        State.update(a, doc(a), item(a, "x").optLong("id"), State.fields("early", true, null, null), 30);
        State.update(b, doc(b), item(b, "x").optLong("id"), State.fields("late", true, null, null), 31);
        sync();
        assertEquals("latey", texts(a));
        assertEquals("latey", texts(b));
    }

    @Test
    public void deletionReachesTheOtherDevice() throws Exception {
        op(a, "remove", "x", 30);
        sync();
        assertEquals("y", texts(b));
        assertEquals("y", texts(a));
    }

    @Test
    public void changeAfterADeletionBringsTheItemBack() throws Exception {
        op(a, "remove", "x", 30);
        op(b, "toggle", "x", 40);
        sync();
        assertTrue(item(a, "x").optBoolean("check"));
    }

    @Test
    public void undoneDeletionStaysUndone() throws Exception {
        op(a, "remove", "x", 30);
        sync();
        op(a, "undo", null, 30);
        sync();
        assertEquals("xy", texts(a));
        assertEquals("xy", texts(b));
    }

    @Test
    public void autoDeleteElsewhereDoesNotBeatAnUndo() throws Exception {
        State.add(a, doc(a), State.fields("due", false, null, null, "2026-01-01", true, false), 20);
        sync();
        LocalDate later = LocalDate.of(2026, 1, 2);
        long now = 1767400000000L; // 2026-01-03
        State.purgeExpired(a, later, now);
        op(a, "undo", null, now + 1);
        State.purgeExpired(b, later, now + 5000);
        sync();
        assertTrue(item(a, "due") != null);
        assertTrue(item(b, "due") != null);
    }

    @Test
    public void orderFollowsTheLastMove() throws Exception {
        op(b, "up", "y", 30);
        sync();
        assertEquals("yx", texts(a));
    }

    @Test
    public void editBeatsAVersionFromAFastClock() throws Exception {
        op(a, "toggle", "x", 9_000_000);
        sync();
        op(b, "toggle", "x", 50);
        sync();
        assertFalse(item(a, "x").optBoolean("check"));
    }

    @Test
    public void deletedDocumentGoesUnlessItWasChangedLater() throws Exception {
        long d = State.addDoc(a, "second", 20);
        State.add(a, d, State.fields("s", false, null, null), 21);
        sync();
        assertEquals("xy|s", texts(b));
        State.deleteDoc(a, d, 30);
        sync();
        assertEquals("xy", texts(b));
    }

    @Test
    public void itemAddedLaterKeepsADeletedDocument() throws Exception {
        long d = State.addDoc(a, "second", 20);
        sync();
        State.deleteDoc(a, d, 30);
        State.add(b, State.docs(b).optJSONObject(1).optLong("id"), State.fields("new", false, null, null), 40);
        sync();
        assertEquals("xy|new", texts(a));
    }

    @Test
    public void thereIsAlwaysADocument() throws Exception {
        long d = State.addDoc(a, "second", 20);
        sync();
        State.deleteDoc(a, d, 30);
        State.deleteDoc(b, doc(b), 30);
        b = Merge.merge(b, sent(a));
        assertEquals(1, State.docs(b).length());
    }

    @Test
    public void mergingAgainChangesNothing() throws Exception {
        add(a, "p", 20);
        sync();
        assertEquals(a.toString(), Merge.merge(a, sent(b)).toString());
    }

    @Test
    public void themeAndUndoListStayOnTheDevice() throws Exception {
        a.put("theme", 3);
        op(b, "remove", "x", 30);
        sync();
        assertEquals(Integer.parseInt(Looks.FIRST), b.optInt("theme"));
        assertEquals(3, a.optInt("theme"));
        op(b, "undo", null, 40);
        assertEquals("xy", texts(b));
        assertFalse(Merge.export(a).toString().contains("trash"));
    }

    @Test
    public void unreadableFileIsRefusedAndLocalStays() throws Exception {
        String before = a.toString();
        for (String bad : new String[]{"", "{\"v\":2", "[]", "{}", "{\"v\":3,\"docs\":[]}", "{\"v\":2}"}) {
            assertThrows(bad, JSONException.class, () -> Merge.read(bad));
        }
        Merge.merge(a, sent(b));
        assertEquals(before, a.toString());
    }

    @Test
    public void sameIgnoresOnlyTheOrderOfKeys() throws Exception {
        assertTrue(Merge.same(new JSONObject("{\"a\":1,\"b\":[1,2]}"), new JSONObject("{\"b\":[1,2],\"a\":1}")));
        assertFalse(Merge.same(new JSONObject("{\"b\":[1,2]}"), new JSONObject("{\"b\":[2,1]}")));
        assertNotEquals(null, Merge.export(a));
    }

    @Test
    public void deletingTheLastDocumentReachesTheOtherDevice() throws Exception {
        State.deleteDoc(a, doc(a), 30);
        sync();
        assertEquals(0, State.shownDocs(a).length());
        assertEquals(0, State.shownDocs(b).length());
    }

    @Test
    public void hiddenDocumentGivesWayToTheOtherDevice() throws Exception {
        State.deleteDoc(a, doc(a), 30);
        add(b, "later", 40);
        sync();
        assertEquals("a later change keeps the whole document", "xylater", texts(a));
        assertEquals(1, State.docs(a).length());
    }

    @Test
    public void newInstallAndEmptiedDeviceAgree() throws Exception {
        State.deleteDoc(a, doc(a), 30);
        b = State.open(null, 1).state;
        sync();
    }

    @Test
    public void undoneAdditionStaysAwayAndRedoBringsItBack() throws Exception {
        add(a, "p", 20);
        sync();
        op(a, "undo", null, 20);
        sync();
        assertEquals("xy", texts(a));
        assertEquals("xy", texts(b));
        op(a, "redo", null, 20);
        sync();
        assertEquals("xyp", texts(a));
        assertEquals("xyp", texts(b));
    }

    @Test
    public void undoKeepsAnAddedItemThatAnotherDeviceChanged() throws Exception {
        add(a, "p", 20);
        sync();
        assertTrue(State.reword(b, doc(b), item(b, "p").optLong("id"), "q", 30));
        sync();
        op(a, "undo", null, 40);
        assertEquals("xyq", texts(a));
    }

    @Test
    public void undoRemovesAnAddedItemThatWasOnlyTickedElsewhere() throws Exception {
        add(a, "p", 20);
        sync();
        op(b, "toggle", "p", 30);
        sync();
        op(a, "undo", null, 25);
        sync();
        assertEquals("xy", texts(a));
        assertEquals("xy", texts(b));
    }

    @Test
    public void redoneDeletionKeepsAnItemThatAnotherDeviceChanged() throws Exception {
        op(a, "remove", "x", 30);
        op(a, "undo", null, 31);
        sync();
        assertTrue(State.reword(b, doc(b), item(b, "x").optLong("id"), "z", 40));
        sync();
        op(a, "redo", null, 50);
        assertEquals("zy", texts(a));
    }

    @Test
    public void redoListStaysOnTheDevice() throws Exception {
        add(a, "secret", 20);
        op(a, "undo", null, 21);
        assertFalse(Merge.export(a).toString().contains("secret"));
        assertFalse(Backup.write(a, Looks.empty()).contains("secret"));
        sync();
        op(a, "redo", null, 30);
        assertEquals("xysecret", texts(a));
    }
}
