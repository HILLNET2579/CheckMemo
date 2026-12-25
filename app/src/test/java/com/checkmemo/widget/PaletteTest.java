package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class PaletteTest {
    private static final int WHITE = 0xFFFFFFFF, INK = 0xFF111111;

    @Test
    public void textOnTheAccentIsReadable() {
        assertEquals(INK, Palette.derive(WHITE, INK, 0xFFFFEE55).onAccent);
        assertEquals(WHITE, Palette.derive(WHITE, INK, 0xFF1E3A66).onAccent);
    }

    @Test
    public void derivedColorsLieBetweenGroundAndInk() {
        Palette p = Palette.derive(WHITE, 0xFF000000, INK);
        double box = Palette.contrast(p.box, WHITE), track = Palette.contrast(p.track, WHITE), soft = Palette.contrast(p.soft, WHITE);
        assertTrue(1 < box && box < track && track < soft && soft < 21);
        assertTrue(soft >= 4.5);
    }

    @Test
    public void contrastOfBlackAndWhite() {
        assertEquals(21, Palette.contrast(WHITE, 0xFF000000), 0.01);
        assertEquals(1, Palette.contrast(INK, INK), 0.01);
    }

    @Test
    public void hexIsReadStrictly() {
        assertEquals(Integer.valueOf(0xFF12ABEF), Palette.parse("#12abEF"));
        assertEquals(Integer.valueOf(0xFF12ABEF), Palette.parse(" 12ABEF "));
        for (String bad : new String[]{"", "#12345", "#1234567", "#GG0000", "-12345", "red"}) assertNull(bad, Palette.parse(bad));
        assertEquals("#12ABEF", Palette.hex(0xFF12ABEF));
    }

    @Test
    public void customColorsAreOnlyUsedForTheCustomTheme() throws Exception {
        JSONObject custom = new JSONObject().put("ground", "#FFFFFF").put("ink", "#111111").put("accent", "#1E3A66");
        JSONObject s = new JSONObject().put("custom", custom);
        assertNull(Palette.of(s.put("theme", 2)));
        assertEquals(0xFF1E3A66, Palette.of(s.put("theme", Palette.CUSTOM)).accent);
        custom.put("ink", "oops");
        assertNull(Palette.of(s));
        assertNull(Palette.of(new JSONObject().put("theme", Palette.CUSTOM)));
    }

    @Test
    public void swatchesRunFromWhiteToBlackAndCoverTheHues() {
        int[][] rows = Palette.swatches();
        assertEquals(WHITE, rows[0][0]);
        assertEquals(0xFF000000, rows[0][rows[0].length - 1]);
        java.util.Set<Integer> all = new java.util.HashSet<>();
        for (int[] row : rows) {
            assertEquals(rows[0].length, row.length);
            for (int c : row) assertTrue(Palette.hex(c), all.add(c));
        }
        // the middle row holds the pure colors, starting with red
        assertEquals(0xFFFF0000, rows[4][0]);
        // from light to dark
        assertTrue(Palette.contrast(rows[1][0], WHITE) < Palette.contrast(rows[6][0], WHITE));
    }
}
