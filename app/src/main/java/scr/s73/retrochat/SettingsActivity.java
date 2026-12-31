package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Environment;
import java.io.File;
import org.json.JSONObject;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;

/** Mirrors the iOS Settings table and its pushed subpages. */
public class SettingsActivity extends Activity {
    private Ui ui;
    private LinearLayout page, group;
    private String screen = "", editKey, editTitle;
    private EditText editor;

    public void onCreate(Bundle s) { super.onCreate(s); ui = new Ui(this); show(""); }

    private View.OnClickListener go(final String to) {
        return new View.OnClickListener() { public void onClick(View v) { show(to); } };
    }
    private void show(String to) {
        screen = to;
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setBackgroundColor(ui.bg());
        String title = to.equals("theme") ? "Theme" : to.equals("color") ? "Accent colour" : to.equals("edit") ? editTitle : "Settings";
        root.addView(ui.bar(title, "‹ Back", new View.OnClickListener() { public void onClick(View v) { onBackPressed(); } }, "", null));
        if (to.equals("edit")) {
            editor = new EditText(this); editor.setGravity(Gravity.TOP); editor.setTextSize(15);
            editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            String value = ui.p.getString(editKey, "");
            if (editKey.equals("provider_order") && value.length()==0) value = "Google\nOpenRouter\nOpenAI\nAnthropic\nGroq\nMistral\nCustom";
            editor.setText(value);
            root.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            ScrollView scroll = new ScrollView(this); page = new LinearLayout(this); page.setOrientation(1);
            page.setPadding(ui.dp(10), 0, ui.dp(10), ui.dp(20));
            scroll.addView(page); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            if (to.equals("theme")) themes(); else if (to.equals("color")) colors(); else main();
        }
        setContentView(root);
    }

    private void section(String header) {
        if (header.length()>0) { TextView h = ui.label(header, 15, 0xFF6D6D78); h.setPadding(ui.dp(8), ui.dp(14), 0, 0); page.addView(h); }
        group = new LinearLayout(this); group.setOrientation(1); group.setBackgroundDrawable(ui.box(ui.card(), ui.style()==0 ? 10 : 2, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = ui.dp(10);
        page.addView(group, lp);
    }
    private void footer(String s) { TextView f = ui.label(s, 12, 0xFF6D6D78); f.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), 0); page.addView(f); }
    private LinearLayout row(String title, View accessory, View.OnClickListener l) {
        if (group.getChildCount()>0) { View line = new View(this); line.setBackgroundColor(0x40808080); group.addView(line, new LinearLayout.LayoutParams(-1, 1)); }
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setMinimumHeight(ui.dp(46));
        r.setPadding(ui.dp(12), ui.dp(5), ui.dp(12), ui.dp(5));
        r.addView(ui.label(title, 15, ui.text()), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(accessory); r.setOnClickListener(l); group.addView(r); return r;
    }
    private void link(String title, String detail, View.OnClickListener l) { row(title, ui.label(detail + "  ›", 15, 0xFF8E8E93), l); }
    private void edit(final String title, final String key) {
        link(title, "", new View.OnClickListener() { public void onClick(View v) { editTitle = title; editKey = key; show("edit"); } });
    }
    private void toggle(String title, final String key) {
        final boolean on = ui.p.getBoolean(key, false);
        TextView t = ui.label(on ? "ON" : "OFF", 13, on ? ui.on() : 0xFF555555);
        t.setGravity(Gravity.CENTER); t.setTypeface(null, 1); t.setMinWidth(ui.dp(68)); t.setMinHeight(ui.dp(28));
        t.setBackgroundDrawable(ui.box(on ? ui.accent() : 0xFFE5E5EA, 14, ui.style()==0));
        row(title, t, new View.OnClickListener() { public void onClick(View v) { ui.p.edit().putBoolean(key, !on).commit(); show(""); if (key.equals("rolling") || (key.equals("auto_update") && !on)) Updater.check(SettingsActivity.this, true); } });
    }

    private void main() {
        boolean free = ui.p.getBoolean("free", false);
        String[] providers = Providers.order(ui.p);
        section("");
        toggle("Free mode", "free");
        link("Theme", new String[]{"iOS 6","iOS 7+","Material"}[ui.style()] + (ui.dark() ? ", Dark" : ", Light"), go("theme"));
        TextView dot = ui.label("●  ›", 17, ui.accent()); row("Accent colour", dot, go("color"));
        edit("Provider retry order", "provider_order");
        footer("Free mode uses only Google and OpenRouter with preset models. Provider order and key-line order determine retry order. A Google key with billing turned on can still be charged.");
        section("");
        for (String p : providers) edit(p + " API keys (one per line; top tried first)", "key_" + p);
        footer("Keys are stored unencrypted on this device.");
        if (!free) { section(""); for (String p : providers) edit(p + " model", "model_" + p); edit("Custom endpoint URL", "endpoint_Custom"); }
        section("");
        toggle("Remember things about me", "memOn");
        edit("View / edit memory", "memory");
        edit("Custom instructions", "system");
        edit("Local knowledge", "notes");
        toggle("Share device info with AI", "devInfo");
        footer("Messages, notes and memory are sent to the AI provider you use.\n\nRetroChat by s73.scr");
        section("Updates");
        toggle("Automatic updates", "auto_update");
        toggle("Rolling updates", "rolling");
        link("Check for updates", "", new View.OnClickListener() { public void onClick(View v) { Updater.check(SettingsActivity.this, true); } });
        footer("Stable checks manually published stable-v* tags. Rolling checks rolling builds. Changing channels checks the selected channel.");
        section("");
        link("Export settings", "", new View.OnClickListener() { public void onClick(View v) { exportMenu(); } });
        link("Import settings", "", new View.OnClickListener() { public void onClick(View v) { importPath(); } });
        footer("The file includes your API keys, memory and notes, but not chats. Unencrypted files can be read by other apps.");
    }

    private interface Answer { void ok(String a, String b); }
    private void ask(String title, String initial, final int fields, final Answer answer) {
        LinearLayout box = new LinearLayout(this); box.setOrientation(1);
        final EditText a = new EditText(this), b = new EditText(this);
        a.setSingleLine(true); b.setSingleLine(true); a.setText(initial);
        if (initial.length()==0) {
            int hidden = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
            a.setInputType(hidden); b.setInputType(hidden); a.setHint("Password"); b.setHint("Repeat password");
        }
        if (fields>0) box.addView(a); if (fields>1) box.addView(b);
        new AlertDialog.Builder(this).setTitle(title).setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("OK", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                answer.ok(a.getText().toString(), b.getText().toString()); } }).show();
    }
    private void say(String s) { Toast.makeText(this, s, 1).show(); }
    private File defaultFile() { return new File(Environment.getExternalStorageDirectory(), "RetroChat/retrochat-settings.json"); }
    private void exportMenu() {
        new AlertDialog.Builder(this).setTitle("Export settings")
            .setItems(new String[]{"Encrypted with a password", "Unencrypted (keys readable)"}, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    if (which==1) export(null);
                    else ask("Set a password", "", 2, new Answer() { public void ok(String a, String b) {
                        if (a.length()==0 || !a.equals(b)) say("Passwords are empty or do not match. Nothing was exported.");
                        else export(a);
                    }});
                }}).show();
    }
    private void export(String password) {
        try { SettingsFile.write(ui, defaultFile(), password); say("Saved to " + defaultFile()); }
        catch (Exception e) { say("Export failed: " + e.getMessage()); }
    }
    private void importPath() {
        ask("Settings file to import", defaultFile().getPath(), 1, new Answer() { public void ok(String path, String unused) {
            try {
                final JSONObject j = SettingsFile.read(new File(path.trim()));
                if (!j.optBoolean("encrypted")) confirm(j.getJSONObject("settings"));
                else ask("File password", "", 1, new Answer() { public void ok(String a, String b) {
                    try { confirm(SettingsFile.open(j, a)); } catch (Exception e) { say("Import failed: " + e.getMessage()); }
                }});
            } catch (Exception e) { say("Import failed: " + e.getMessage()); }
        }});
    }
    private void confirm(final JSONObject settings) {
        ask("Replace your settings and keys? Only import files you trust.", " ", 0, new Answer() { public void ok(String a, String b) {
            SettingsFile.apply(ui.p, settings); show(""); say("Settings imported.");
        }});
    }

    private void choice(String title, boolean checked, final String key, final Object value) {
        row(title, ui.label(checked ? "✓" : "", 18, ui.accent()), new View.OnClickListener() { public void onClick(View v) {
            if (value instanceof Boolean) ui.p.edit().putBoolean(key, (Boolean)value).commit();
            else ui.p.edit().putInt(key, (Integer)value).commit();
            show("theme");
        }});
    }
    private void themes() {
        section("Design");
        String[] names = {"iOS 6","iOS 7+","Material (beta)"};
        for (int i=0;i<3;i++) choice(names[i], ui.style()==i, "style", i);
        section("Appearance");
        choice("Light", !ui.dark(), "dark", false); choice("Dark", ui.dark(), "dark", true);
    }
    private void colors() {
        final EditText hex = new EditText(this); hex.setSingleLine(true); hex.setText(String.format("#%06X", ui.accent() & 0xFFFFFF)); page.addView(hex);
        int[] colors = {0x007AFF,0x5AC8FA,0x009688,0x4CAF50,0x8BC34A,0xFFCC00,0xFF9500,0xFF5722,0xF44336,0xE91E63,0x9C27B0,0x673AB7,0x3F51B5,0x1F3A5F,0x795548,0x607D8B,0x8E8E93,0x222222};
        LinearLayout line = null;
        for (int i=0;i<colors.length;i++) {
            if (i%6==0) { line = new LinearLayout(this); page.addView(line); }
            View s = new View(this); s.setBackgroundDrawable(ui.box(0xFF000000|colors[i], 8, false));
            final int value = colors[i];
            s.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pick(value); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(44), 1); lp.setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
            line.addView(s, lp);
        }
        Button use = new Button(this); use.setText("Use hex colour"); page.addView(use);
        use.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            String t = hex.getText().toString().trim().replace("#", "");
            if (t.matches("[0-9a-fA-F]{6}")) pick(Integer.parseInt(t, 16));
            else Toast.makeText(SettingsActivity.this, "Enter a six-digit hex colour.", 0).show();
        }});
    }
    private void pick(int color) { ui.p.edit().putInt("accent_color", color).commit(); show("color"); }

    private void store() { if (screen.equals("edit")) ui.p.edit().putString(editKey, editor.getText().toString()).commit(); }
    protected void onPause() { super.onPause(); store(); }
    public void onBackPressed() { if (screen.length()==0) finish(); else { store(); show(""); } }
}
