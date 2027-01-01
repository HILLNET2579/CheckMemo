package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class LooksTest {
    private static final int[] SEA = {0xFF102030, 0xFFFFFFFF, 0xFFFFCC00};
    private static final int[] RED = {0xFFFFFFFF, 0xFF111111, 0xFFCC0000};

    private static JSONObject state(int theme, String ink) throws Exception {
        JSONObject s = State.open(null, 1).state.put("theme", theme);
        return ink == null ? s : s.put("custom", new JSONObject().put("ground", "#FFFFFF").put("ink", ink).put("accent", "#1E3A66"));
    }

    @Test
    public void aNewInstallIsWhiteAndAnOldOneKeepsItsIvory() throws Exception {
        assertEquals("1", Looks.from(State.open(null, 1).state).getString("app"));
        assertEquals("after the settings were damaged", "1", Looks.empty().getString("app"));
        assertEquals("0", Looks.from(State.open("{\"items\":[],\"next\":1}", 1).state).getString("app"));
        assertEquals("0", Looks.from(State.open(null, 1).state.put("theme", 0)).getString("app"));
    }

    @Test
    public void aPresetMovesOver() throws Exception {
        JSONObject l = Looks.from(state(2, null));
        assertEquals("2", l.getString("app"));
        assertEquals(0, Looks.themes(l).length());
    }

    @Test
    public void theCustomThemeInUseMovesOver() throws Exception {
        JSONObject s = state(Palette.CUSTOM, "#111111");
        String before = s.toString();
        JSONObject l = Looks.from(s);
        JSONObject t = Looks.theme(l, l.getString("app"));
        assertEquals("내 테마 1", t.getString("name"));
        assertEquals(0xFF1E3A66, Palette.of(t).accent);
        assertEquals("the memos stay as they are", before, s.toString());
    }

    @Test
    public void anOldCustomThemeIsKeptButNotChosen() throws Exception {
        JSONObject l = Looks.from(state(1, "#111111"));
        assertEquals("1", l.getString("app"));
        assertEquals(1, Looks.themes(l).length());
    }

    @Test
    public void unreadableOldColorsGiveTheFirstPreset() throws Exception {
        JSONObject l = Looks.from(state(Palette.CUSTOM, "oops"));
        assertEquals(Looks.FIRST, l.getString("app"));
        assertEquals(0, Looks.themes(l).length());
    }

    @Test
    public void aThemeIsAddedChangedAndRemoved() throws Exception {
        JSONObject l = Looks.empty();
        String id = Looks.addTheme(l, " 밤바다 ", SEA);
        assertEquals("밤바다", Looks.theme(l, id).getString("name"));
        assertTrue(Looks.editTheme(l, id, "노을", RED));
        assertEquals("노을", Looks.theme(l, id).getString("name"));
        assertEquals(0xFFCC0000, Palette.of(Looks.theme(l, id)).accent);
        assertTrue(Looks.removeTheme(l, id));
        assertNull(Looks.theme(l, id));
        assertFalse(Looks.editTheme(l, id, "노을", RED));
        assertFalse(Looks.removeTheme(l, id));
    }

    @Test
    public void aThemeNeedsANameAndRoom() throws Exception {
        JSONObject l = Looks.empty();
        assertNull(Looks.addTheme(l, "  ", SEA));
        String id = Looks.addTheme(l, "a", SEA);
        assertFalse(Looks.editTheme(l, id, " ", RED));
        for (int i = 1; i < Looks.MAX_THEMES; i++) assertNotNull(Looks.addTheme(l, "a", SEA));
        assertNull(Looks.addTheme(l, "a", SEA));
    }

    @Test
    public void theNextNameTakesTheSmallestFreeNumber() throws Exception {
        JSONObject l = Looks.empty();
        assertEquals("내 테마 1", Looks.nextName(l));
        Looks.addTheme(l, "내 테마 1", SEA);
        Looks.addTheme(l, "내 테마 3", SEA);
        assertEquals("내 테마 2", Looks.nextName(l));
    }

    private static String theme(JSONObject l, JSONObject own) throws Exception {
        return Looks.look(l, own).getString("theme");
    }

    @Test
    public void aWidgetFollowsTheAppUntilItHasItsOwnTheme() throws Exception {
        JSONObject l = Looks.empty();
        String id = Looks.addTheme(l, "밤바다", SEA);
        assertTrue(Looks.setApp(l, "3"));
        assertEquals("3", theme(l, null));
        JSONObject own = Looks.change(l, null, "theme", id);
        assertEquals(id, theme(l, own));
        Looks.setApp(l, "1");
        assertEquals("its own theme stays", id, theme(l, own));
        assertEquals("1", theme(l, null));
        assertFalse(Looks.setApp(l, "9"));
        assertEquals("1", theme(l, new JSONObject().put("theme", "9")));
    }

    @Test
    public void removingAThemeInUseFallsBack() throws Exception {
        JSONObject l = Looks.empty();
        String id = Looks.addTheme(l, "밤바다", SEA);
        JSONObject own = Looks.change(l, null, "theme", id);
        Looks.setApp(l, "3");
        Looks.removeTheme(l, id);
        assertEquals("the widget shows the theme of the app", "3", theme(l, own));
        String both = Looks.addTheme(l, "노을", RED);
        own = Looks.change(l, null, "theme", both);
        Looks.setApp(l, both);
        Looks.removeTheme(l, both);
        assertEquals("used by the app too", Looks.FIRST, theme(l, own));
    }

    @Test
    public void brokenDataIsNotRead() throws Exception {
        for (String bad : new String[]{"", "oops", "{}", "{\"themes\":3,\"words\":[]}"}) assertNull(bad, Looks.read(bad));
        assertNotNull(Looks.read(Looks.empty().toString()));
    }

    private static String pairs(JSONObject l) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Looks.words(l).length(); i++) {
            JSONObject p = Looks.words(l).optJSONObject(i);
            out.append(p.optString("on")).append('/').append(p.optString("off")).append(' ');
        }
        return out.toString().trim();
    }

    @Test
    public void aPairIsSavedOnce() throws Exception {
        JSONObject l = Looks.empty();
        assertEquals(Looks.Added.YES, Looks.addWords(l, "확정", "미정"));
        assertEquals(Looks.Added.KNOWN, Looks.addWords(l, " 확정 ", "미정"));
        assertEquals(Looks.Added.KNOWN, Looks.addWords(l, "있음", "없음"));
        assertEquals(Looks.Added.BLANK, Looks.addWords(l, "확정", " "));
        assertEquals("the other way round is another pair", Looks.Added.YES, Looks.addWords(l, "미정", "확정"));
        assertEquals("확정/미정 미정/확정", pairs(l));
    }

    @Test
    public void pairsHaveALimit() throws Exception {
        JSONObject l = Looks.empty();
        for (int i = 0; i < Looks.MAX_WORDS; i++) assertEquals(Looks.Added.YES, Looks.addWords(l, "a" + i, "b"));
        assertEquals(Looks.Added.FULL, Looks.addWords(l, "x", "y"));
    }

    @Test
    public void removedPairsComeBackToTheirPlace() throws Exception {
        JSONObject l = Looks.empty();
        for (String w : new String[]{"a", "b", "c"}) Looks.addWords(l, w, "x");
        JSONObject a = Looks.removeWords(l, 0), b = Looks.removeWords(l, 0);
        assertEquals("c/x", pairs(l));
        assertEquals(Looks.Added.YES, Looks.putBack(l, 0, b));
        assertEquals(Looks.Added.YES, Looks.putBack(l, 0, a));
        assertEquals("a/x b/x c/x", pairs(l));
        assertNull(Looks.removeWords(l, 9));
    }

    @Test
    public void aPairThatWasSavedAgainDoesNotComeBackTwice() throws Exception {
        JSONObject l = Looks.empty();
        Looks.addWords(l, "a", "x");
        JSONObject a = Looks.removeWords(l, 0);
        Looks.addWords(l, "a", "x");
        assertEquals(Looks.Added.KNOWN, Looks.putBack(l, 0, a));
        assertEquals("a/x", pairs(l));
    }

    @Test
    public void theLastPairIsRemembered() throws Exception {
        JSONObject l = Looks.empty();
        assertEquals("", Looks.lastWord(l, true));
        Looks.remember(l, "확정", "");
        Looks.remember(l, " ", "");
        assertEquals("확정", Looks.lastWord(l, true));
        assertEquals("", Looks.lastWord(l, false));
    }

    @Test
    public void takingAddsOnlyWhatIsMissing() throws Exception {
        JSONObject from = Looks.empty(), to = Looks.empty();
        String id = Looks.addTheme(from, "밤바다", SEA);
        Looks.addWords(from, "확정", "미정");
        JSONObject part = Looks.export(from);
        assertFalse(Looks.take(to, part));
        Looks.editTheme(to, id, "내 이름", RED);
        assertFalse(Looks.take(to, part));
        assertEquals(1, Looks.themes(to).length());
        assertEquals("what is here stays", "내 이름", Looks.theme(to, id).getString("name"));
        assertEquals("확정/미정", pairs(to));
    }

    @Test
    public void takingSkipsWhatItCannotRead() throws Exception {
        JSONObject good = new JSONObject().put("uid", "u1").put("name", "밤바다").put("ground", "#102030").put("ink", "#FFFFFF").put("accent", "#FFCC00");
        JSONArray themes = new JSONArray().put(3)
                .put(new JSONObject(good.toString()).put("uid", "2"))
                .put(new JSONObject(good.toString()).put("uid", "u2").put("ink", "oops"))
                .put(new JSONObject(good.toString()).put("uid", "u3").put("name", " "))
                .put(good);
        JSONArray words = new JSONArray().put("x").put(new JSONObject().put("on", "확정")).put(new JSONObject().put("on", "O").put("off", "X"));
        JSONObject l = Looks.empty();
        assertFalse(Looks.take(l, new JSONObject().put("themes", themes).put("words", words)));
        assertEquals(1, Looks.themes(l).length());
        assertEquals("밤바다", Looks.theme(l, "u1").getString("name"));
        assertEquals("O/X", pairs(l));
        assertFalse(Looks.take(l, new JSONObject().put("themes", 5).put("words", "no")));
        assertFalse(Looks.take(l, null));
    }

    @Test
    public void takingSaysWhenItIsFull() throws Exception {
        JSONObject l = Looks.empty(), from = Looks.empty();
        for (int i = 1; i < Looks.MAX_THEMES; i++) Looks.addTheme(l, "a", SEA);
        Looks.addTheme(from, "b", SEA);
        Looks.addTheme(from, "c", SEA);
        assertTrue(Looks.take(l, Looks.export(from)));
        assertEquals(Looks.MAX_THEMES, Looks.themes(l).length());
    }

    @Test
    public void aRemovedPairThatHasNoRoomIsNotTakenForPutBack() throws Exception {
        JSONObject l = Looks.empty();
        for (int i = 0; i < Looks.MAX_WORDS; i++) Looks.addWords(l, "a" + i, "b");
        JSONObject gone = Looks.removeWords(l, 0);
        Looks.addWords(l, "new", "b");
        assertEquals(Looks.Added.FULL, Looks.putBack(l, 0, gone));
        Looks.removeWords(l, 19);
        assertEquals(Looks.Added.YES, Looks.putBack(l, 0, gone));
    }

    @Test
    public void theBasePairCanBeChanged() throws Exception {
        JSONObject l = Looks.empty();
        assertEquals("있음", Looks.base(l, true));
        assertEquals("없음", Looks.base(l, false));
        assertTrue(Looks.setBase(l, " 완료 ", "미완"));
        assertFalse(Looks.setBase(l, "확정", " "));
        assertEquals("완료", Looks.base(l, true));
        assertEquals("미완", Looks.base(l, false));
        assertEquals("it has a button of its own", Looks.Added.KNOWN, Looks.addWords(l, "완료", "미완"));
        assertEquals("and the old one has none", Looks.Added.YES, Looks.addWords(l, "있음", "없음"));
        assertFalse(Looks.export(l).has("base"));
        assertEquals("있음", Looks.base(l.put("base", new JSONObject().put("on", "a")), true));
    }

    private static JSONArray items() throws Exception {
        JSONArray a = new JSONArray();
        a.put(new JSONObject().put("text", "a").put("check", true));
        a.put(new JSONObject().put("text", "b"));
        a.put(new JSONObject().put("text", "c").put("check", false));
        a.put(new JSONObject().put("text", "d").put("check", true));
        return a;
    }

    private static String order(JSONArray items, int checked, boolean open) {
        StringBuilder out = new StringBuilder();
        for (JSONObject it : Looks.arrange(items, checked, open)) out.append(it.optString("text"));
        return out.toString();
    }

    @Test
    public void checkedItemsStaySinkOrHide() throws Exception {
        JSONArray items = items();
        String before = items.toString();
        assertEquals("abcd", order(items, Looks.KEEP, false));
        assertEquals("bcad", order(items, Looks.DOWN, false));
        assertEquals("bc", order(items, Looks.HIDE, false));
        assertEquals("abcd", order(items, Looks.HIDE, true));
        assertEquals(2, Looks.checkedCount(items));
        assertEquals("the memos stay as they are", before, items.toString());
    }

    @Test
    public void theLookStartsAsItWas() throws Exception {
        JSONObject look = Looks.look(Looks.empty(), null);
        assertEquals(Looks.NORMAL, look.getInt("size"));
        assertEquals(Looks.KEEP, look.getInt("checked"));
        assertFalse(look.getBoolean("strike"));
    }

    @Test
    public void aChangedWidgetTakesOverTheRestAndStaysApart() throws Exception {
        JSONObject l = Looks.empty();
        Looks.setDefault(l, "size", Looks.LARGE);
        JSONObject own = Looks.change(l, null, "checked", Looks.HIDE);
        Looks.setDefault(l, "size", Looks.SMALL);
        assertEquals(Looks.LARGE, Looks.look(l, own).getInt("size"));
        assertEquals(Looks.HIDE, Looks.look(l, own).getInt("checked"));
        assertEquals(Looks.SMALL, Looks.look(l, null).getInt("size"));
        assertEquals(Looks.KEEP, Looks.look(l, null).getInt("checked"));
    }

    @Test
    public void missingOrOddValuesFallBack() throws Exception {
        JSONObject l = Looks.empty();
        Looks.setDefault(l, "size", Looks.LARGE);
        assertEquals("saved before there were sizes", Looks.LARGE, Looks.look(l, new JSONObject().put("theme", "1")).getInt("size"));
        Looks.setDefault(l, "size", 9);
        assertEquals(Looks.NORMAL, Looks.look(l, null).getInt("size"));
    }

    @Test
    public void theDateStyleStartsAsItWas() throws Exception {
        JSONObject l = Looks.empty();
        assertEquals(DDay.COUNT, Looks.day(l));
        Looks.setDefault(l, "day", DDay.LEFT);
        assertEquals(DDay.LEFT, Looks.day(l));
        Looks.setDefault(l, "day", DDay.DATE);
        assertEquals("the date itself was a choice once", DDay.COUNT, Looks.day(l));
        Looks.setDefault(l, "day", 7);
        assertEquals(DDay.COUNT, Looks.day(l));
    }

    private static JSONObject template(String uid, Object name, Object items) throws Exception {
        return new JSONObject().put("uid", uid).put("name", name).put("items", items);
    }

    private static JSONArray list(Object... all) {
        JSONArray a = new JSONArray();
        for (Object o : all) a.put(o);
        return a;
    }

    @Test
    public void templatesTravelWithTheFile() throws Exception {
        JSONObject s = State.open(null, 1).state, l = Looks.empty();
        long doc = State.addDoc(s, "여행", 1);
        State.add(s, doc, State.fields("여권", true, "챙김", "아직"), 2);
        Templates.save(l, State.doc(s, doc), false);
        JSONObject file = Looks.export(l), other = Looks.empty();
        assertEquals("the built-in ones are not in the file", 1, file.getJSONArray("templates").length());
        assertFalse(Looks.take(other, file));
        assertFalse(Looks.take(other, file));
        assertEquals(3, Templates.all(other).size());
        assertEquals(Templates.all(l).get(2).toString(), Templates.all(other).get(2).toString());
    }

    @Test
    public void brokenTemplatesAreSkipped() throws Exception {
        JSONObject item = new JSONObject().put("text", "a").put("in", 3);
        JSONArray broken = list(7, template("u1", " ", list(item)), template("u2", "b", 5), template("u3", "c", new JSONArray()),
                template("u4", "d", list(new JSONObject().put("text", " "))), template("cart", "e", list(item)), template("", "f", list(item)),
                template("ok", "g", list(item, new JSONObject().put("text", ""), 9)));
        JSONObject l = Looks.empty();
        assertFalse(Looks.take(l, new JSONObject().put("templates", broken)));
        assertEquals(3, Templates.all(l).size());
        JSONArray items = Templates.all(l).get(2).getJSONArray("items");
        assertEquals(1, items.length());
        assertFalse(items.getJSONObject(0).has("in"));
        assertFalse(Looks.take(l, new JSONObject().put("templates", 7)));
    }

    @Test
    public void templatesWithoutRoomAreReported() throws Exception {
        JSONObject item = new JSONObject().put("text", "a"), l = Looks.empty();
        JSONArray many = new JSONArray();
        for (int i = 0; i <= Templates.MAX; i++) many.put(template("u" + i, "t" + i, list(item)));
        assertTrue(Looks.take(l, new JSONObject().put("templates", many)));
        assertEquals(2 + Templates.MAX, Templates.all(l).size());
    }

    @Test
    public void dataFromBeforeTemplatesStillWorks() throws Exception {
        JSONObject s = State.open(null, 1).state, l = Looks.empty();
        l.remove("templates");
        assertEquals(2, Templates.all(l).size());
        long doc = State.addDoc(s, "여행", 1);
        State.add(s, doc, State.fields("여권", false, null, null), 2);
        assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), false));
        assertEquals(3, Templates.all(l).size());
    }

    @Test
    public void motionIsOnUntilItIsTurnedOff() throws Exception {
        JSONObject l = Looks.empty();
        assertFalse(Looks.noMotion(l));
        assertFalse(Looks.noWidgetMotion(l));
        Looks.setDefault(l, "noWidgetMotion", true);
        assertTrue(Looks.noWidgetMotion(l));
        assertFalse("the app still moves", Looks.noMotion(l));
    }

    @Test
    public void withoutAnyMotionWidgetsDoNotMoveEitherAndTheirOwnChoiceComesBack() throws Exception {
        for (boolean own : new boolean[]{false, true}) {
            JSONObject l = Looks.empty();
            Looks.setDefault(l, "noWidgetMotion", own);
            Looks.setDefault(l, "noMotion", true);
            assertTrue(Looks.noWidgetMotion(l));
            Looks.setDefault(l, "noMotion", false);
            assertEquals(own, Looks.noWidgetMotion(l));
        }
    }

    @Test
    public void motionIsAChoiceOfThisDevice() throws Exception {
        JSONObject l = Looks.empty();
        Looks.setDefault(l, "noMotion", true);
        assertFalse(Looks.export(l).has("noMotion"));
        Looks.take(l, Looks.export(Looks.empty()));
        assertTrue(Looks.noMotion(l));
    }

    @Test
    public void onlyASavedPairIsSaved() throws Exception {
        JSONObject l = Looks.empty();
        assertFalse(Looks.saved(l, "확정", "미정"));
        Looks.addWords(l, "확정", "미정");
        assertTrue(Looks.saved(l, "확정", "미정"));
        assertFalse(Looks.saved(l, "미정", "확정"));
        assertFalse("the ready-made pair has its own button", Looks.saved(l, "있음", "없음"));
        assertFalse(Looks.saved(l, "", ""));
    }

    @Test
    public void wordsThatWereUsedAreKeptAsANameOnlyWhenAsked() throws Exception {
        JSONObject l = Looks.empty();
        assertNull(Looks.keep(l, "예약함", "예약 전", false));
        assertEquals("예약함", Looks.lastWord(l, true));
        assertFalse(Looks.saved(l, "예약함", "예약 전"));
        assertEquals(Looks.Added.YES, Looks.keep(l, "예약함", "예약 전", true));
        assertTrue(Looks.saved(l, "예약함", "예약 전"));
        assertEquals(Looks.Added.KNOWN, Looks.keep(l, "예약함", "예약 전", true));
        assertEquals(1, Looks.words(l).length());
    }

    @Test
    public void wordsThatCannotBeANameAreStillRemembered() throws Exception {
        JSONObject l = Looks.empty();
        assertEquals(Looks.Added.BLANK, Looks.keep(l, "예약함", "", true));
        assertEquals("예약함", Looks.lastWord(l, true));
        for (int i = 0; i < Looks.MAX_WORDS; i++) Looks.addWords(l, "a" + i, "b");
        assertEquals(Looks.Added.FULL, Looks.keep(l, "새것", "헌것", true));
        assertEquals("새것", Looks.lastWord(l, true));
        assertEquals(Looks.MAX_WORDS, Looks.words(l).length());
    }
}
