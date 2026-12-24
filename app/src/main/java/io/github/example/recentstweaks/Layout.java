package io.github.example.recentstweaks;

import java.util.*;

/** Lines of "position x y scale rotation alpha z", interpolated by card position (0 = centre). */
final class Layout {
    static final String[] NAMES = {"Default", "Stack", "Carousel", "Fan", "Wheel", "Compact", "Two rows", "Custom"};
    static final String[] TEXT = {
        "",
        "-2 -0.7 0 0.78 0 0.7 -2\n-1 -0.45 0 0.88 0 0.9 -1\n0 0 0 1 0 1 0\n1 0.85 0 1 0 1 1\n2 1.8 0 1 0 1 2",
        "-2 -1.3 0 0.6 0 0.4 -2\n-1 -0.8 0 0.78 0 0.8 -1\n0 0 0 1 0 1 0\n1 0.8 0 0.78 0 0.8 -1\n2 1.3 0 0.6 0 0.4 -2",
        "-2 -1.2 0.16 0.85 -16 0.7 -2\n-1 -0.65 0.05 0.92 -8 0.9 -1\n0 0 0 1 0 1 0\n1 0.65 0.05 0.92 8 0.9 -1\n2 1.2 0.16 0.85 16 0.7 -2",
        "-2 -1.5 0.35 0.8 -30 0.5 -2\n-1 -0.85 0.09 0.9 -15 0.9 -1\n0 0 0 1 0 1 0\n1 0.85 0.09 0.9 15 0.9 -1\n2 1.5 0.35 0.8 30 0.5 -2",
        "-2 -1.3 0 0.65 0 1 0\n0 0 0 0.65 0 1 0\n2 1.3 0 0.65 0 1 0",
        "rows 0.26\n-2 -1.1 0 0.48 0 1 0\n0 0 0 0.48 0 1 0\n2 1.1 0 0.48 0 1 0"
    };

    float rows; // vertical offset for alternating cards, in card heights
    final List<float[]> keys = new ArrayList<>();

    static Layout parse(String text) {
        Layout l = new Layout();
        for (String line : text.split("\n")) {
            String[] p = line.trim().split("\\s+");
            if (p[0].isEmpty()) continue;
            if (p[0].equals("rows") && p.length == 2) { l.rows = number(p[1]); continue; }
            if (p.length != 7) throw new IllegalArgumentException("Need 7 numbers: " + line);
            float[] k = new float[7];
            for (int i = 0; i < 7; i++) k[i] = number(p[i]);
            l.keys.add(k);
        }
        l.keys.sort((a, b) -> Float.compare(a[0], b[0]));
        return l;
    }

    private static float number(String s) {
        float f = Float.parseFloat(s);
        if (!Float.isFinite(f)) throw new IllegalArgumentException("Bad number: " + s);
        return f;
    }

    /** Returns {position, x, y, scale, rotation, alpha, z}. Needs at least one key. */
    float[] at(float d) {
        float[] a = keys.get(0), b = keys.get(keys.size() - 1);
        if (d <= a[0]) return edge(a, d);
        if (d >= b[0]) return edge(b, d);
        int i = 1;
        while (keys.get(i)[0] < d) i++;
        a = keys.get(i - 1);
        b = keys.get(i);
        float t = (d - a[0]) / (b[0] - a[0]);
        float[] out = new float[7];
        for (int n = 0; n < 7; n++) out[n] = a[n] + (b[n] - a[n]) * t;
        return out;
    }

    // Past the last key, cards keep moving with the scroll.
    private static float[] edge(float[] k, float d) {
        float[] out = k.clone();
        out[1] += d - k[0];
        return out;
    }
}
