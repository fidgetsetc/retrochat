package io.github.recentsstudio;

import org.json.JSONObject;

/** A preset is just these numbers. The hook and the preview share the math. */
final class Look {
    static final String[] KEYS = {"scale", "spreadX", "spreadY", "moveX", "moveY",
            "shrink", "fade", "tilt", "flip", "rows"};
    static final String[] NAMES = {"Card size", "Sideways spacing", "Vertical spacing",
            "Move left / right", "Move up / down", "Shrink distant cards",
            "Fade distant cards", "Fan angle", "3D flip", "Rows"};
    static final float[] MIN = {.2f, -.5f, -1.5f, -.5f, -.5f, 0, 0, -30, -60, 1};
    static final float[] MAX = {1.3f, 2, 1.5f, .5f, .5f, .3f, .5f, 30, 60, 2};

    //                                     scale sprX sprY  movX movY shrk fade tilt flip rows
    static final String[] BUILT_IN = {"Stock", "Honeycomb (3.x)", "Holo (4.x)",
            "Card stack (5.x)", "Grid", "Cover flow", "Card fan"};
    static final float[][] VALUES = {
            {1,    1,   0,    0,    0,   0,    0,    0,  0,  1},
            {.4f,  0,   .8f,  -.27f,0,   0,    0,    0,  0,  1},
            {.55f, 0,   .9f,  .12f, 0,   0,    .08f, 0,  0,  1},
            {.85f, 0,   .32f, 0,    .05f,.05f, 0,    0,  0,  1},
            {.5f,  .55f,0,    0,    0,   0,    0,    0,  0,  2},
            {.8f,  .55f,0,    0,    0,   .1f,  .15f, 0,  45, 1},
            {.75f, .35f,.04f, 0,    0,   .03f, 0,    9,  0,  1}};

    final float[] v;
    Look(float[] values) { v = values.clone(); }

    static Look parse(String json) {
        Look l = new Look(VALUES[0]);
        try {
            JSONObject o = new JSONObject(json);
            for (int i = 0; i < KEYS.length; i++) {
                float f = (float) o.optDouble(KEYS[i], l.v[i]);
                l.v[i] = Math.max(MIN[i], Math.min(MAX[i], f));
            }
        } catch (Exception ignored) { }
        return l;
    }

    String json() {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < KEYS.length; i++) o.put(KEYS[i], (double) v[i]); }
        catch (Exception ignored) { }
        return o.toString();
    }

    /** d = distance from the focused card in pages (negative = older).
     *  Returns {dx, dy, scale, alpha, rotation, rotationY, z}. */
    float[] place(float d, int index, float pitch, float cardH, float w, float h) {
        float far = Math.min(Math.abs(d), 4);
        float s = v[0] * (1 - far * v[5]);
        float dx = d * pitch * (v[1] - 1) + v[3] * w;
        float dy = d * pitch * v[2] + v[4] * h;
        if (Math.round(v[9]) == 2) dy += (index % 2 == 0 ? -1 : 1) * cardH * v[0] * .53f;
        float turn = Math.max(-1, Math.min(1, d));
        return new float[]{dx, dy, s, Math.max(.15f, 1 - far * v[6]),
                turn * v[7], -turn * v[8], d};
    }
}
