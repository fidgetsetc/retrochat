package io.github.example.recentstweaks;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.*;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.function.IntConsumer;

public class SettingsActivity extends Activity {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);
        root.setFitsSystemWindows(true);
        label("Waiting for the framework. Enable the module in the Vector manager.");
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override public void onServiceBind(XposedService s) {
                runOnUiThread(() -> show(s.getRemotePreferences("recents")));
            }
            @Override public void onServiceDied(XposedService s) { }
        });
    }

    private void show(SharedPreferences p) {
        root.removeAllViews();
        label("Force stop Trebuchet after changing settings.");
        layouts(p);
        toggle(p, "hide_clear", "Hide Clear all");
        toggle(p, "hide_actions", "Hide action buttons");
        slider("Card opacity (%)", 80, p.getInt("opacity", 100) - 20,
                i -> p.edit().putInt("opacity", i + 20).apply());
        // Position 0 keeps the launcher default.
        slider("Corner radius (far left = default)", 49, p.getInt("radius", -1) + 1,
                i -> p.edit().putInt("radius", i - 1).apply());
    }

    private void layouts(SharedPreferences p) {
        label("Layout. Custom lines: position x y scale rotation alpha z");
        Spinner pick = new Spinner(this);
        pick.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Layout.NAMES));
        EditText edit = new EditText(this);
        edit.setText(p.getString("layout", ""));
        int saved = p.getInt("preset", 0);
        pick.setSelection(saved);
        pick.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            int last = saved;
            @Override public void onItemSelected(AdapterView<?> a, android.view.View v, int i, long id) {
                if (i != last && i < Layout.TEXT.length) edit.setText(Layout.TEXT[i]);
                last = i;
            }
            @Override public void onNothingSelected(AdapterView<?> a) { }
        });
        Button apply = new Button(this);
        apply.setText("Apply layout");
        apply.setOnClickListener(b -> {
            String text = edit.getText().toString();
            try {
                Layout.parse(text);
            } catch (IllegalArgumentException e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
            p.edit().putString("layout", text).putInt("preset", pick.getSelectedItemPosition()).apply();
            // Keep user-made layouts even after trying a preset.
            if (pick.getSelectedItemPosition() == Layout.TEXT.length) p.edit().putString("custom", text).apply();
        });
        Button restore = new Button(this);
        restore.setText("Load my custom layout");
        restore.setOnClickListener(b -> {
            pick.setSelection(Layout.TEXT.length);
            edit.setText(p.getString("custom", ""));
        });
        root.addView(pick);
        root.addView(edit);
        root.addView(apply);
        root.addView(restore);
    }

    private void label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        root.addView(t);
    }

    private void toggle(SharedPreferences p, String key, String text) {
        Switch s = new Switch(this);
        s.setText(text);
        s.setChecked(p.getBoolean(key, false));
        s.setOnCheckedChangeListener((b, on) -> p.edit().putBoolean(key, on).apply());
        root.addView(s);
    }

    private void slider(String text, int max, int value, IntConsumer save) {
        label(text);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int i, boolean user) {
                if (user) save.accept(i);
            }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
        root.addView(bar);
    }
}
