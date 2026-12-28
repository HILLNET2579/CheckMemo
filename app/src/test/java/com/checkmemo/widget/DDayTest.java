package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

public class DDayTest {
    private static final LocalDate DUE = LocalDate.of(2026, 12, 31);

    private static long at(LocalDate d) {
        return d.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static JSONObject with(boolean autoDelete) throws Exception {
        JSONObject s = State.open(null, 1).state;
        State.add(s, 1, State.fields("x", false, null, null, "2026-12-31", autoDelete, false), 1);
        return s;
    }

    private static int count(JSONObject s) {
        return State.items(State.docOrFirst(s, 1)).length();
    }

    @Test
    public void labelCountsDays() {
        assertEquals("D-3", DDay.label(DUE, DUE.minusDays(3), DDay.COUNT));
        assertEquals("D-DAY", DDay.label(DUE, DUE, DDay.COUNT));
        assertEquals("D+2", DDay.label(DUE, LocalDate.of(2027, 1, 2), DDay.COUNT));
        assertEquals("D-2", DDay.label(LocalDate.of(2028, 3, 1), LocalDate.of(2028, 2, 28), DDay.COUNT));
    }

    @Test
    public void labelCanBeWordsOrTheDate() {
        assertEquals("3일 남음", DDay.label(DUE, DUE.minusDays(3), DDay.LEFT));
        assertEquals("오늘", DDay.label(DUE, DUE, DDay.LEFT));
        assertEquals("2일 지남", DDay.label(DUE, DUE.plusDays(2), DDay.LEFT));
        assertEquals("12월 31일", DDay.label(DUE, DUE, DDay.DATE));
        assertEquals("2026년 12월 31일", DDay.label(DUE, DUE.plusDays(2), DDay.DATE));
        assertEquals("2027년 1월 2일", DDay.label(LocalDate.of(2027, 1, 2), DUE, DDay.DATE));
    }

    @Test
    public void unreadableDateIsNoDate() throws Exception {
        assertNull(DDay.due(new JSONObject().put("due", "2026-13-40")));
        assertNull(DDay.due(new JSONObject()));
    }

    @Test
    public void autoDeleteWaitsForTheNextDay() throws Exception {
        JSONObject s = with(true);
        assertFalse(State.purgeExpired(s, DUE, 2));
        assertEquals(1, count(s));
        assertTrue(State.purgeExpired(s, DUE.plusDays(1), 3));
        assertEquals(0, count(s));
    }

    @Test
    public void withoutAutoDeleteTheItemStays() throws Exception {
        JSONObject s = with(false);
        assertFalse(State.purgeExpired(s, DUE.plusDays(30), 3));
        assertEquals(1, count(s));
    }

    @Test
    public void undoneItemIsNotDeletedAgain() throws Exception {
        JSONObject s = with(true);
        LocalDate later = DUE.plusDays(1);
        State.purgeExpired(s, later, at(later));
        State.apply(s, 1, "undo", 0, at(later));
        assertEquals(1, count(s));
        assertFalse(State.purgeExpired(s, later, at(later)));
        assertEquals("2026-12-31", State.items(State.docOrFirst(s, 1)).getJSONObject(0).getString("due"));
    }

    @Test
    public void undoBeforeTheDateKeepsAutoDelete() throws Exception {
        JSONObject s = with(true);
        long id = State.items(State.docOrFirst(s, 1)).getJSONObject(0).getLong("id");
        State.apply(s, 1, "remove", id, at(DUE));
        State.apply(s, 1, "undo", 0, at(DUE));
        assertTrue(State.purgeExpired(s, DUE.plusDays(1), 3));
    }

    @Test
    public void editCanClearTheDate() throws Exception {
        JSONObject s = with(true);
        JSONObject it = State.items(State.docOrFirst(s, 1)).getJSONObject(0);
        State.update(s, 1, it.getLong("id"), State.fields("x", false, null, null, null, true, false), 2);
        assertFalse(it.has("due"));
        assertFalse(it.has("autoDelete"));
    }

    private static JSONObject low(boolean low) throws Exception {
        JSONObject s = State.open(null, 1).state;
        State.add(s, 1, State.fields("x", false, null, null, "2026-12-31", false, low), 1);
        return s;
    }

    private static JSONObject only(JSONObject s) {
        return State.items(State.docs(s).optJSONObject(0)).optJSONObject(0);
    }

    @Test
    public void thePlaceIsSavedOnlyWithADateAndWhenItIsBelow() throws Exception {
        assertTrue(DDay.low(only(low(true))));
        assertFalse(only(low(false)).has("low"));
        assertFalse(State.fields("x", false, null, null, null, false, true).has("low"));
    }

    @Test
    public void clearingTheDateClearsThePlace() throws Exception {
        JSONObject s = low(true);
        State.update(s, 1, only(s).getLong("id"), State.fields("x", false, null, null, null, false, true), 2);
        assertFalse(only(s).has("low"));
    }

    @Test
    public void anUndoBringsBackThePlaceWhenOnlyThatWasChanged() throws Exception {
        JSONObject s = low(true);
        State.update(s, 1, only(s).getLong("id"), State.fields("x", false, null, null, "2026-12-31", false, false), 2);
        assertFalse(DDay.low(only(s)));
        State.apply(s, 1, "undo", 0, 3);
        assertTrue(DDay.low(only(s)));
        State.apply(s, 1, "redo", 0, 4);
        assertFalse(DDay.low(only(s)));
    }

    @Test
    public void thePlaceGoesToOtherDevicesAndThroughAFile() throws Exception {
        JSONObject s = low(true);
        String file = Merge.export(s).toString();
        JSONObject other = Merge.merge(State.open(null, 1).state, Merge.read(file));
        boolean found = false;
        for (int i = 0; i < State.docs(other).length(); i++) {
            JSONObject it = State.items(State.docs(other).getJSONObject(i)).optJSONObject(0);
            found |= it != null && DDay.low(it);
        }
        assertTrue(found);
        assertTrue(DDay.low(only(Backup.replace(s, Backup.read(Backup.write(s, Looks.empty())), 100))));
    }

    @Test
    public void thePlaceDecidesTheStyleAndATapShowsTheOther() {
        for (int chosen : new int[]{DDay.COUNT, DDay.LEFT}) {
            assertEquals(chosen, DDay.style(false, chosen, false));
            assertEquals(DDay.DATE, DDay.style(false, chosen, true));
            assertEquals(DDay.DATE, DDay.style(true, chosen, false));
            assertEquals(chosen, DDay.style(true, chosen, true));
        }
    }

    @Test
    public void aMonthStartsUnderItsDayOfTheWeek() {
        assertEquals("a Friday", 5, DDay.lead(YearMonth.of(2027, 1)));
        assertEquals("a Sunday", 0, DDay.lead(YearMonth.of(2026, 11)));
        assertEquals("a Saturday", 6, DDay.lead(YearMonth.of(2026, 8)));
    }
}
