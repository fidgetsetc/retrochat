package io.github.example.recentstweaks;

import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import java.util.WeakHashMap;

/** Adds our offsets on top of the launcher's own transforms just before each frame. */
final class LayoutEngine {
    // base x, y, scaleX, scaleY, then the values we last wrote
    private final WeakHashMap<View, float[]> cards = new WeakHashMap<>();
    private final SharedPreferences prefs;
    private String text;
    private Layout layout;

    LayoutEngine(SharedPreferences prefs) { this.prefs = prefs; }

    static boolean is(View v, String simpleName) {
        for (Class<?> c = v.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("com.android.quickstep.views." + simpleName)) return true;
        }
        return false;
    }

    void apply(ViewGroup recents) {
        String now = prefs.getString("layout", "");
        if (!now.equals(text)) {
            text = now;
            try { layout = Layout.parse(now); } catch (IllegalArgumentException e) { layout = null; }
        }
        boolean active = layout != null && !layout.keys.isEmpty();
        float opacity = prefs.getInt("opacity", 100) / 100f;
        int index = 0;
        for (int i = 0; i < recents.getChildCount(); i++) {
            View v = recents.getChildAt(i);
            if (!is(v, "TaskView") || v.getWidth() == 0) continue;
            int row = index++ % 2 == 0 ? -1 : 1;
            float[] s = cards.get(v);
            if (s == null && !active) continue;
            float[] cur = {v.getTranslationX(), v.getTranslationY(), v.getScaleX(), v.getScaleY()};
            if (s == null) {
                s = new float[8];
                System.arraycopy(cur, 0, s, 0, 4);
                cards.put(v, s);
            } else {
                // A value we did not write means the launcher changed it: that is the new base.
                for (int n = 0; n < 4; n++) if (cur[n] != s[n + 4]) s[n] = cur[n];
            }
            float x = 0, y = 0, scale = 1, rotation = 0, alpha = 1, z = 0;
            if (active) {
                float w = v.getWidth();
                float d = (v.getLeft() + s[0] + w / 2 - recents.getScrollX() - recents.getWidth() / 2f) / w;
                float[] k = layout.at(d);
                x = (k[1] - d) * w;
                y = (k[2] + row * layout.rows) * v.getHeight();
                scale = k[3];
                rotation = k[4];
                alpha = Math.max(0, Math.min(1, k[5]));
                z = k[6];
            }
            v.setTranslationX(s[4] = s[0] + x);
            v.setTranslationY(s[5] = s[1] + y);
            v.setScaleX(s[6] = s[2] * scale);
            v.setScaleY(s[7] = s[3] * scale);
            v.setRotation(rotation);
            v.setTranslationZ(z);
            v.setTransitionAlpha(alpha * opacity);
            if (!active) cards.remove(v);
        }
    }
}
