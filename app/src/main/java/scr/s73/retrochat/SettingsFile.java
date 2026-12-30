package scr.s73.retrochat;

import android.content.SharedPreferences;
import java.io.*;
import javax.crypto.Cipher;
import org.json.JSONObject;

/** Settings file shared with iOS. Chats are not included. */
class SettingsFile {
    static final String[] NAMES = {"Google","OpenRouter","OpenAI","Anthropic","Groq","Mistral","Custom"};
    static final String[][] TEXT = {{"providerOrder","provider_order"},{"customURL","endpoint_Custom"},{"memory","memory"},{"system","system"},{"notes","notes"}};
    static final String[] FLAGS = {"free","memOn","devInfo"};

    static void write(Ui ui, File file, String password) throws Exception {
        SharedPreferences p = ui.p;
        JSONObject s = new JSONObject(), keys = new JSONObject(), models = new JSONObject();
        for (String n : NAMES) { keys.put(n, p.getString("key_"+n, "")); if (p.contains("model_"+n)) models.put(n, p.getString("model_"+n, "")); }
        for (String[] t : TEXT) s.put(t[0], p.getString(t[1], ""));
        for (String f : FLAGS) s.put(f, p.getBoolean(f, false));
        s.put("keys", keys).put("models", models).put("style", ui.style()).put("dark", ui.dark()).put("color", ui.accent() & 0xFFFFFF);
        JSONObject out = new JSONObject().put("retrochat", 1);
        if (password == null) out.put("settings", s);
        else {
            byte[] salt = new byte[16], iv = new byte[16];
            java.security.SecureRandom random = new java.security.SecureRandom(); random.nextBytes(salt); random.nextBytes(iv);
            byte[] k = Crypt.derive(password, salt, 20000);
            byte[] data = Crypt.aes(Cipher.ENCRYPT_MODE, k, iv, s.toString().getBytes("UTF-8"));
            out.put("encrypted", true).put("iterations", 20000).put("salt", Crypt.hex(salt)).put("iv", Crypt.hex(iv))
               .put("data", Crypt.hex(data)).put("mac", Crypt.hex(Crypt.tag(k, salt, iv, data)));
        }
        file.getParentFile().mkdirs();
        OutputStream o = new FileOutputStream(file);
        try { o.write(out.toString().getBytes("UTF-8")); } finally { o.close(); }
    }
    static JSONObject read(File file) throws Exception {
        if (file.length() > 1000000) throw new IOException("File is too large.");
        byte[] b = new byte[(int)file.length()];
        DataInputStream in = new DataInputStream(new FileInputStream(file));
        try { in.readFully(b); } finally { in.close(); }
        JSONObject j = new JSONObject(new String(b, "UTF-8"));
        if (j.optInt("retrochat") != 1) throw new IOException("Not a RetroChat settings file.");
        return j;
    }
    static JSONObject open(JSONObject j, String password) throws Exception {
        int rounds = j.getInt("iterations");
        if (rounds < 1 || rounds > 200000) throw new IOException("Unsupported file.");
        byte[] salt = Crypt.unhex(j.getString("salt")), iv = Crypt.unhex(j.getString("iv")), data = Crypt.unhex(j.getString("data"));
        byte[] k = Crypt.derive(password, salt, rounds);
        if (!Crypt.hex(Crypt.tag(k, salt, iv, data)).equals(j.getString("mac"))) throw new IOException("Wrong password or damaged file.");
        return new JSONObject(new String(Crypt.aes(Cipher.DECRYPT_MODE, k, iv, data), "UTF-8"));
    }
    static void apply(SharedPreferences p, JSONObject s) {
        SharedPreferences.Editor e = p.edit();
        JSONObject keys = s.optJSONObject("keys"), models = s.optJSONObject("models");
        for (String n : NAMES) {
            if (keys != null && keys.has(n)) e.putString("key_"+n, keys.optString(n));
            if (models != null && models.has(n)) e.putString("model_"+n, models.optString(n));
        }
        for (String[] t : TEXT) if (s.has(t[0])) e.putString(t[1], s.optString(t[0]));
        for (String f : FLAGS) if (s.has(f)) e.putBoolean(f, s.optBoolean(f));
        if (s.has("dark")) e.putBoolean("dark", s.optBoolean("dark"));
        if (s.has("style")) e.putInt("style", Math.max(0, Math.min(2, s.optInt("style"))));
        if (s.has("color")) e.putInt("accent_color", s.optInt("color") & 0xFFFFFF);
        e.commit();
    }
}
