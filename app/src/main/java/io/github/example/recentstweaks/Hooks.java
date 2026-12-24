package io.github.example.recentstweaks;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import io.github.libxposed.api.XposedModule;

public class Hooks extends XposedModule {
    private static final String VIEWS = "com.android.quickstep.views.";
    private static final String THUMB = "com.android.quickstep.task.thumbnail.TaskThumbnailView";
    private SharedPreferences prefs;

    private LayoutEngine engine;

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.getPackageName().equals("com.android.launcher3")) return;
        try {
            prefs = getRemotePreferences("recents");
            engine = new LayoutEngine(prefs);
            // Framework methods are hooked, so launcher method renaming does not matter.
            hook(View.class.getDeclaredMethod("onAttachedToWindow")).intercept(chain -> {
                Object result = chain.proceed();
                style((View) chain.getThisObject());
                return result;
            });
            for (Class<?> c : new Class<?>[]{View.class, ViewGroup.class}) {
                hook(c.getDeclaredMethod("dispatchTouchEvent", MotionEvent.class)).intercept(chain ->
                        hidden((View) chain.getThisObject()) ? Boolean.FALSE : chain.proceed());
            }
        } catch (Throwable t) {
            log(Log.ERROR, "RecentsTweaks", "Hook failed", t);
        }
    }

    private boolean hidden(View v) {
        String name = v.getClass().getName();
        if (!name.startsWith(VIEWS)) return false;
        return (name.equals(VIEWS + "ClearAllButton") && prefs.getBoolean("hide_clear", false))
                || (name.equals(VIEWS + "OverviewActionsView") && prefs.getBoolean("hide_actions", false));
    }

    private void style(View v) {
        String name = v.getClass().getName();
        if (!name.startsWith("com.android.quickstep.")) return;
        if (hidden(v)) v.setTransitionAlpha(0f);
        if (LayoutEngine.is(v, "RecentsView")) {
            // The listener removes itself on detach, so each attach adds one.
            v.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    if (!v.isAttachedToWindow()) v.getViewTreeObserver().removeOnPreDrawListener(this);
                    else engine.apply((ViewGroup) v);
                    return true;
                }
            });
        }
        if (LayoutEngine.is(v, "TaskView")) v.setTransitionAlpha(prefs.getInt("opacity", 100) / 100f);
        if (name.equals(THUMB)) {
            int dp = prefs.getInt("radius", -1);
            if (dp < 0) return;
            float px = dp * v.getResources().getDisplayMetrics().density;
            v.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), px);
                }
            });
            v.setClipToOutline(true);
        }
    }
}
