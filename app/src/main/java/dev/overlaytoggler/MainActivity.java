package dev.overlaytoggler;

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static class Overlay {
        String pkg;
        boolean enabled;
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Overlay> all = new ArrayList<>();
    private final List<Overlay> shown = new ArrayList<>();
    private ArrayAdapter<Overlay> adapter;
    private EditText search;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        search = new EditText(this);
        search.setId(View.generateViewId());
        search.setHint("Filter (accents, font, qstile...)");
        search.setSingleLine();
        ListView list = new ListView(this);
        root.addView(search);
        root.addView(list);
        setContentView(root);

        adapter = new ArrayAdapter<Overlay>(this, android.R.layout.simple_list_item_checked, shown) {
            @Override
            public View getView(int pos, View old, ViewGroup parent) {
                CheckedTextView v = (CheckedTextView) super.getView(pos, old, parent);
                v.setText(shown.get(pos).pkg);
                v.setChecked(shown.get(pos).enabled);
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> toggle(shown.get(pos)));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { filter(); }
        });
        refresh();
    }

    private void toggle(Overlay o) {
        // Package names come from the system; validate before passing to a root shell.
        if (!o.pkg.matches("[A-Za-z0-9._]+")) return;
        String action = "disable";
        if (!o.enabled) {
            // Accents, fonts and icon shapes: switch off others in the same category.
            boolean exclusive = o.pkg.startsWith("com.accents.")
                    || o.pkg.startsWith("com.android.theme.");
            action = exclusive ? "enable-exclusive --category" : "enable";
        }
        String command = "cmd overlay " + action + " --user current " + o.pkg;
        io.execute(() -> {
            try {
                su(command);
                runOnUiThread(this::refresh);
            } catch (Exception e) {
                report(e);
            }
        });
    }

    private void refresh() {
        io.execute(() -> {
            try {
                List<Overlay> found = new ArrayList<>();
                for (String line : su("cmd overlay list --user current").split("\n")) {
                    line = line.trim();
                    if (!line.startsWith("[x]") && !line.startsWith("[ ]")) continue;
                    Overlay o = new Overlay();
                    o.enabled = line.startsWith("[x]");
                    o.pkg = line.substring(3).trim();
                    found.add(o);
                }
                found.sort(Comparator.comparing(o -> o.pkg));
                runOnUiThread(() -> {
                    all.clear();
                    all.addAll(found);
                    filter();
                });
            } catch (Exception e) {
                report(e);
            }
        });
    }

    private void filter() {
        String q = search.getText().toString().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Overlay o : all) {
            if (o.pkg.toLowerCase(Locale.ROOT).contains(q)) shown.add(o);
        }
        adapter.notifyDataSetChanged();
    }

    private static String su(String command) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
        StringBuilder out = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            for (String line; (line = r.readLine()) != null; ) out.append(line).append('\n');
        }
        if (p.waitFor() != 0) throw new IOException(out.toString());
        return out.toString();
    }

    private void report(Exception e) {
        runOnUiThread(() -> Toast.makeText(this,
                "Failed (is root granted?): " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }
}
