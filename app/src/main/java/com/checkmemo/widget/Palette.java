package com.checkmemo.widget;

import org.json.JSONObject;

/** The colors of the custom theme: three are chosen, the others are mixed from them. */
final class Palette {
    /** The theme number of the custom colors; the presets come before it. */
    static final int CUSTOM = 4;

    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF111111;

    final int ground, ink, accent, soft, box, track, onAccent;

    private Palette(int ground, int ink, int accent) {
        this.ground = ground;
        this.ink = ink;
        this.accent = accent;
        soft = mix(ink, ground, 0.3f);
        box = mix(ground, ink, 0.06f);
        track = mix(ground, ink, 0.16f);
        onAccent = contrast(WHITE, accent) >= contrast(BLACK, accent) ? WHITE : BLACK;
    }

    static Palette derive(int ground, int ink, int accent) {
        return new Palette(ground, ink, accent);
    }

    /** The custom colors of a state, or null when a preset is chosen or a color is unreadable. */
    static Palette of(JSONObject s) {
        JSONObject c = s.optInt("theme") == CUSTOM ? s.optJSONObject("custom") : null;
        if (c == null) return null;
        Integer ground = parse(c.optString("ground")), ink = parse(c.optString("ink")), accent = parse(c.optString("accent"));
        return ground == null || ink == null || accent == null ? null : derive(ground, ink, accent);
    }

    /** Reads RRGGBB with or without #; null for anything else. */
    static Integer parse(String text) {
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        return t.matches("[0-9a-fA-F]{6}") ? 0xFF000000 | Integer.parseInt(t, 16) : null;
    }

    /** The colors to pick from: a row of grays, then one column for each hue, from light to dark. */
    static int[][] swatches() {
        int[] hues = {0, 25, 45, 70, 130, 170, 200, 220, 270, 320};
        float[][] tones = {{0.15f, 1}, {0.35f, 1}, {0.65f, 1}, {1, 1}, {1, 0.75f}, {1, 0.5f}, {1, 0.28f}};
        int[][] rows = new int[tones.length + 1][hues.length];
        for (int i = 0; i < hues.length; i++) {
            rows[0][i] = mix(WHITE, 0xFF000000, i / (hues.length - 1f));
            for (int k = 0; k < tones.length; k++) rows[k + 1][i] = hsv(hues[i], tones[k][0], tones[k][1]);
        }
        return rows;
    }

    private static int hsv(int hue, float saturation, float value) {
        int out = 0xFF;
        for (int n = 5; n >= 1; n -= 2) {
            float k = (n + hue / 60f) % 6;
            float part = Math.max(0, Math.min(1, Math.min(k, 4 - k)));
            out = out << 8 | Math.round(255 * value * (1 - saturation * part));
        }
        return out;
    }

    static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    /** WCAG contrast, from 1 to 21. */
    static double contrast(int a, int b) {
        double x = light(a), y = light(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double light(int c) {
        return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255);
    }

    private static double linear(int v) {
        double x = v / 255.0;
        return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4);
    }

    private static int mix(int a, int b, float part) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int x = a >> shift & 255, y = b >> shift & 255;
            out = out << 8 | Math.round(x + (y - x) * part);
        }
        return out;
    }
}
