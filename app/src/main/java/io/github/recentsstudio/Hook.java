package io.github.recentsstudio;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import java.util.WeakHashMap;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {
    private static final String CLS = "com.android.quickstep.views.";
    private final XSharedPreferences prefs =
            new XSharedPreferences("io.github.recentsstudio", "cfg");
    private Look look;
    private long checked;

    /** For each property: the launcher's own value and what we last wrote. */
    private final WeakHashMap<View, float[][]> state = new WeakHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        Class<?> recents = XposedHelpers.findClassIfExists(CLS + "RecentsView", p.classLoader);
        Class<?> task = XposedHelpers.findClassIfExists(CLS + "TaskView", p.classLoader);
        if (recents == null || task == null) {
            XposedBridge.log("RecentsStudio: Quickstep not found in " + p.packageName);
            return;
        }
        XposedBridge.hookAllConstructors(recents, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam m) {
                attach((ViewGroup) m.thisObject, task);
            }
        });
    }

    private void attach(ViewGroup rv, Class<?> task) {
        ViewTreeObserver.OnPreDrawListener draw = () -> {
            try { apply(rv, task); }
            catch (Throwable t) { XposedBridge.log(t); }
            return true;
        };
        rv.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnPreDrawListener(draw);
            }
            @Override public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(draw);
            }
        });
    }

    private void reload() {
        long now = System.currentTimeMillis();
        if (look != null && now - checked < 1000) return;
        checked = now;
        prefs.reload();
        look = Look.parse(prefs.getString("active", "{}"));
    }

    private void apply(ViewGroup rv, Class<?> task) {
        if (!rv.isShown()) return;
        reload();
        float pitch = 0;
        View prev = null;
        for (int i = 0; i < rv.getChildCount(); i++) {
            View c = rv.getChildAt(i);
            if (!task.isInstance(c)) continue;
            if (prev != null) { pitch = Math.abs(c.getLeft() - prev.getLeft()); break; }
            prev = c;
        }
        int index = 0;
        for (int i = 0; i < rv.getChildCount(); i++) {
            View c = rv.getChildAt(i);
            if (!task.isInstance(c) || c.getWidth() == 0) continue;
            float step = pitch > 0 ? pitch : c.getWidth() * 1.1f;
            float d = (c.getLeft() + c.getWidth() / 2f - rv.getScrollX() - rv.getWidth() / 2f) / step;
            float[] t = look.place(d, index++, step, c.getHeight(), rv.getWidth(), rv.getHeight());

            float[] cur = {c.getTranslationX(), c.getTranslationY(), c.getScaleX(),
                    c.getScaleY(), c.getAlpha(), c.getRotation(), c.getRotationY()};
            float[][] s = state.get(c);
            if (s == null) state.put(c, s = new float[][]{cur.clone(), cur.clone()});
            // A changed value means the launcher animated it, so take it as the new base.
            for (int k = 0; k < cur.length; k++)
                if (cur[k] != s[1][k]) s[0][k] = cur[k];
            float[] b = s[0];
            c.setTranslationX(b[0] + t[0]);
            c.setTranslationY(b[1] + t[1]);
            c.setScaleX(b[2] * t[2]);
            c.setScaleY(b[3] * t[2]);
            c.setAlpha(b[4] * t[3]);
            c.setRotation(b[5] + t[4]);
            c.setRotationY(b[6] + t[5]);
            c.setTranslationZ(t[6]);
            s[1] = new float[]{c.getTranslationX(), c.getTranslationY(), c.getScaleX(),
                    c.getScaleY(), c.getAlpha(), c.getRotation(), c.getRotationY()};
        }
    }
}
