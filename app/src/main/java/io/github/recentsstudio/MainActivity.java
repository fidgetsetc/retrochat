package io.github.recentsstudio;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final int BG = 0xFF17132B, PANEL = 0xFF251F42, INK = 0xFFF4F1FF, ACCENT = 0xFF66D9FF;
    private SharedPreferences prefs;
    private Look look;
    private Preview preview;
    private LinearLayout chips, sliders;
    private boolean live = true;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { prefs = getSharedPreferences("cfg", MODE_WORLD_READABLE); }
        catch (SecurityException e) { prefs = getSharedPreferences("cfg", MODE_PRIVATE); live = false; }
        look = Look.parse(prefs.getString("active", "{}"));
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = column();
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(12), dp(18), 0);
        root.addView(text("Recents Studio", 28));
        if (!live) root.addView(text("Module is off. Enable it in LSPosed, then reopen this app.", 14));
        preview = new Preview(this);
        root.addView(preview, new LinearLayout.LayoutParams(-1, dp(260)));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        chips = new LinearLayout(this);
        hs.addView(chips);
        root.addView(hs);

        LinearLayout actions = new LinearLayout(this);
        actions.addView(button("Save preset", v -> ask("Preset name", "", this::save)));
        actions.addView(button("Copy", v -> {
            getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("preset", look.json()));
            toast("Preset copied");
        }));
        actions.addView(button("Import", v -> ask("Paste preset code", "", s -> {
            try { new JSONObject(s); } catch (Exception e) { toast("That isn't a preset code"); return; }
            use(Look.parse(s));
        })));
        root.addView(actions);

        ScrollView scroll = new ScrollView(this);
        sliders = column();
        scroll.addView(sliders);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        buildChips();
        use(look);
    }

    private JSONObject saved() {
        try { return new JSONObject(prefs.getString("saved", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    private void save(String name) {
        if (name.trim().isEmpty()) return;
        try {
            prefs.edit().putString("saved", saved().put(name.trim(), look.json()).toString()).apply();
        } catch (Exception ignored) { }
        buildChips();
        toast("Preset saved");
    }

    private void buildChips() {
        chips.removeAllViews();
        for (int i = 0; i < Look.BUILT_IN.length; i++) {
            float[] values = Look.VALUES[i];
            chips.addView(button(Look.BUILT_IN[i], v -> use(new Look(values))));
        }
        JSONObject all = saved();
        all.keys().forEachRemaining(name -> {
            Button c = button("★ " + name, v -> use(Look.parse(all.optString(name))));
            c.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle("Delete " + name + "?")
                        .setPositiveButton("Delete", (d, w) -> {
                            all.remove(name);
                            prefs.edit().putString("saved", all.toString()).apply();
                            buildChips();
                        }).setNegativeButton("Keep", null).show();
                return true;
            });
            chips.addView(c);
        });
    }

    private void use(Look next) {
        look = new Look(next.v);
        sliders.removeAllViews();
        for (int i = 0; i < Look.KEYS.length; i++) {
            final int k = i;
            final float min = Look.MIN[k], range = Look.MAX[k] - min;
            final int steps = k == 9 ? 1 : 200;
            TextView label = text("", 14);
            SeekBar bar = new SeekBar(this);
            bar.setMax(steps);
            bar.setProgress(Math.round((look.v[k] - min) / range * steps));
            Runnable show = () -> label.setText(Look.NAMES[k] + ":  "
                    + Math.round(look.v[k] * 100) / 100f);
            show.run();
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    if (!user) return;
                    look.v[k] = min + range * p / steps;
                    show.run();
                    commit();
                }
                public void onStartTrackingTouch(SeekBar s) { }
                public void onStopTrackingTouch(SeekBar s) { }
            });
            sliders.addView(label);
            sliders.addView(bar);
        }
        commit();
    }

    private void commit() {
        prefs.edit().putString("active", look.json()).apply();
        preview.invalidate();
    }

    /** Phone mock-up. Swipe it sideways to scroll, as in Recents. */
    private class Preview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors = {0xFF66D9FF, 0xFFFFB84D, 0xFF8CE99A, 0xFFFF7AA8, 0xFFB197FC};
        private float scroll = 1, lastX;
        Preview(Context c) { super(c); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_MOVE) {
                scroll = Math.max(0, Math.min(4, scroll - (e.getX() - lastX) / dp(90)));
                invalidate();
            }
            lastX = e.getX();
            getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            float h = getHeight() - dp(16), w = h * .5f;
            c.translate((getWidth() - w) / 2, dp(8));
            paint.setColor(PANEL);
            c.drawRoundRect(0, 0, w, h, dp(20), dp(20), paint);
            c.clipRect(0, 0, w, h);
            float cw = w * .68f, ch = h * .68f;
            // Index 0 is the newest task and sits on the right; draw oldest first.
            for (int i = 4; i >= 0; i--) {
                float d = scroll - i;
                float[] t = look.place(d, i, cw * 1.08f, ch, w, h);
                c.save();
                c.translate(w / 2 + d * cw * 1.08f + t[0], h / 2 + t[1]);
                c.rotate(t[4]);
                c.scale(t[2] * (float) Math.cos(Math.toRadians(t[5])), t[2]);
                paint.setColor(colors[i]);
                paint.setAlpha((int) (255 * t[3]));
                paint.setShadowLayer(dp(8), 0, dp(3), 0x99000000);
                c.drawRoundRect(-cw / 2, -ch / 2, cw / 2, ch / 2, dp(14), dp(14), paint);
                paint.clearShadowLayer();
                paint.setColor(BG);
                c.drawCircle(0, -ch / 2 + dp(20), dp(9), paint);
                c.restore();
            }
        }
    }

    interface Done { void run(String s); }

    private void ask(String title, String initial, Done done) {
        EditText input = new EditText(this);
        input.setText(initial);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("OK", (d, w) -> done.run(input.getText().toString()))
                .setNegativeButton("Cancel", null).show();
    }

    private Button button(String label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(INK);
        GradientDrawable g = new GradientDrawable();
        g.setColor(PANEL);
        g.setCornerRadius(dp(24));
        g.setStroke(dp(1), ACCENT);
        b.setBackground(g);
        b.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(44));
        p.setMargins(0, dp(4), dp(8), dp(4));
        b.setLayoutParams(p);
        b.setOnClickListener(click);
        return b;
    }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(INK);
        t.setPadding(0, dp(6), 0, dp(2));
        return t;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
