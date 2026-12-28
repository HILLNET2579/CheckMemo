package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

public class BackupTest {
    private JSONObject s, file;
    private long doc;

    /** A file with one document, "xy", taken from s. */
    @Before
    public void take() throws Exception {
        s = State.open(null, 1).state;
        doc = State.docs(s).getJSONObject(0).getLong("id");
        add("x");
        add("y");
        file = Backup.read(Backup.write(s, Looks.empty()));
    }

    private void add(String text) throws Exception {
        State.add(s, doc, State.fields(text, true, "O", "X", "2027-01-01", false, false), 10);
    }

    private long id(String text) {
        JSONArray items = State.items(State.doc(s, doc));
        for (int i = 0; i < items.length(); i++) if (items.optJSONObject(i).optString("text").equals(text)) return items.optJSONObject(i).optLong("id");
        return -1;
    }

    private static String texts(JSONObject s) {
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < State.docs(s).length(); k++) {
            out.append(k > 0 ? "|" : "");
            JSONArray items = State.items(State.docs(s).optJSONObject(k));
            for (int i = 0; i < items.length(); i++) out.append(items.optJSONObject(i).optString("text"));
        }
        return out.toString();
    }

    @Test
    public void addingBringsBackWhatWasDeletedAndKeepsWhatIsNew() throws Exception {
        State.apply(s, doc, "remove", id("x"), 20);
        add("z");
        JSONObject r = Backup.add(s, file);
        assertEquals(3, State.items(State.doc(r, doc)).length());
        assertTrue(texts(r).contains("x") && texts(r).contains("z"));
    }

    @Test
    public void addingKeepsALaterChange() throws Exception {
        State.reword(s, doc, id("x"), "changed", 50);
        assertEquals("changedy", texts(Backup.add(s, file)));
    }

    @Test
    public void addingBringsBackADeletedDocument() throws Exception {
        State.addDoc(s, "other", 20);
        State.deleteDoc(s, doc, 30);
        assertEquals("|xy", texts(Backup.add(s, file)));
    }

    @Test
    public void replacingLeavesOnlyTheFile() throws Exception {
        State.reword(s, doc, id("x"), "changed", 50);
        add("z");
        long other = State.addDoc(s, "other", 60);
        JSONObject r = Backup.replace(s, file, 100);
        assertEquals("xy", texts(r));
        assertEquals("the widget still finds its document", doc, State.docs(r).getJSONObject(0).getLong("id"));
        assertEquals(null, State.doc(r, other));
        JSONObject x = State.items(State.docs(r).getJSONObject(0)).getJSONObject(0);
        assertEquals("O", x.getString("on"));
        assertEquals("2027-01-01", x.getString("due"));
    }

    @Test
    public void replacingAlsoReachesTheOtherDevices() throws Exception {
        add("z");
        JSONObject other = Merge.merge(State.open(null, 1).state, Merge.read(Merge.export(s).toString()));
        s = Backup.replace(s, file, 100);
        assertEquals("xy", texts(Merge.merge(other, Merge.read(Merge.export(s).toString()))));
    }

    @Test
    public void bothLeaveTheirArgumentsAlone() throws Exception {
        String a = s.toString(), b = file.toString();
        Backup.add(s, file);
        Backup.replace(s, file, 100);
        assertEquals(a, s.toString());
        assertEquals(b, file.toString());
    }

    @Test
    public void otherFilesAreRefused() {
        for (String bad : new String[]{"", "hello", "{}", "[]", "{\"v\":2,\"docs\":[]}", "{\"app\":\"checkmemo\",\"v\":2,\"docs\":[]}"}) {
            assertThrows(bad, JSONException.class, () -> Backup.read(bad));
        }
    }

    @Test
    public void documentsKeepTheirOrder() throws Exception {
        StringBuilder names = new StringBuilder("메모");
        for (int i = 0; i < 8; i++) {
            State.addDoc(s, "d" + i, 20);
            names.append("d").append(i);
        }
        JSONObject r = Backup.replace(s, Backup.read(Backup.write(s, Looks.empty())), 100);
        StringBuilder after = new StringBuilder();
        for (int i = 0; i < State.docs(r).length(); i++) after.append(State.docs(r).getJSONObject(i).getString("name"));
        assertEquals(names.toString(), after.toString());
    }

    @Test
    public void importWorksAfterTheLastDocumentIsDeleted() throws Exception {
        State.deleteDoc(s, doc, 30);
        assertEquals("xy", texts(Backup.add(s, file)));
        assertEquals("xy", texts(Backup.replace(s, file, 100)));
        assertThrows("nothing to export", JSONException.class, () -> Backup.read(Backup.write(s, Looks.empty())));
    }

    @Test
    public void aFileFromBeforeStillWorks() throws Exception {
        JSONObject old = new JSONObject(Backup.write(s, Looks.empty()));
        old.remove("looks");
        JSONObject f = Backup.read(old.toString());
        assertFalse(Looks.take(Looks.empty(), f.optJSONObject("looks")));
        assertEquals("xy", texts(Backup.replace(s, f, 100)));
    }

    @Test
    public void theChosenThemeIsNotInTheFile() throws Exception {
        s.put("theme", 3);
        JSONObject l = Looks.empty();
        Looks.setApp(l, "3");
        JSONObject f = new JSONObject(Backup.write(s, l));
        assertFalse(f.has("theme"));
        assertFalse(f.getJSONObject("looks").has("app"));
        assertEquals(3, Backup.replace(s, file, 100).getInt("theme"));
    }

    @Test
    public void themesAndWordsAreInTheFileButNotInTheMemos() throws Exception {
        JSONObject l = Looks.empty(), back = Looks.empty();
        String id = Looks.addTheme(l, "밤바다", new int[]{0xFF102030, 0xFFFFFFFF, 0xFFFFCC00});
        Looks.addWords(l, "확정", "미정");
        JSONObject f = Backup.read(Backup.write(s, l));
        assertEquals(2, f.getInt("v"));
        Looks.take(back, f.optJSONObject("looks"));
        assertEquals("밤바다", Looks.theme(back, id).getString("name"));
        assertEquals(1, Looks.words(back).length());
        assertFalse(Backup.add(s, f).has("looks"));
        assertFalse(Backup.replace(s, f, 100).has("looks"));
    }

    @Test
    public void aFileWithBrokenLooksStillGivesTheMemos() throws Exception {
        JSONObject f = Backup.read(new JSONObject(Backup.write(s, Looks.empty())).put("looks", 7).toString());
        assertNull(f.optJSONObject("looks"));
        assertEquals("xy", texts(Backup.replace(s, f, 100)));
    }
}
