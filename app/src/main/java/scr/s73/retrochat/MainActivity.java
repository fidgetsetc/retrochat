package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.content.Intent;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private LinearLayout root, conversation;
    private ScrollView scroll;
    private EditText composer;
    private Button sendButton;
    private SharedPreferences prefs;
    private JSONArray history = new JSONArray();
    private String currentTitle = "New chat";
    private static final int REQUEST_CHATS = 41;
    private final Handler handler = new Handler();
    private boolean busy = false;

    private String setting(String key, String fallback) { return prefs.getString(key, fallback); }
    private String provider() { return setting("provider", "OpenAI"); }
    private String providerValue(String field, String fallback) {
        return setting(field + "_" + provider(), setting(field, fallback));
    }

    private String defaultEndpoint(String p) {
        if ("Google".equals(p)) return "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
        if ("OpenRouter".equals(p)) return "https://openrouter.ai/api/v1/chat/completions";
        if ("Groq".equals(p)) return "https://api.groq.com/openai/v1/chat/completions";
        if ("Mistral".equals(p)) return "https://api.mistral.ai/v1/chat/completions";
        if ("Custom".equals(p)) return "";
        return "https://api.openai.com/v1/chat/completions";
    }

    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("retrochat", MODE_PRIVATE);
        buildUI();
        addBubble("Welcome to RetroChat.\nConfigure your provider and API settings, then start chatting.", false);
    }

    private void buildUI() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(themeBackground());

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(12, 5, 8, 5);
        bar.setBackgroundColor(themeAccent());
        TextView title = new TextView(this);
        title.setText("RetroChat");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(null, 1);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button newChat = new Button(this);
        newChat.setText("New");
        newChat.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { newChat(); }
        });
        bar.addView(newChat);
        Button settings = new Button(this);
        settings.setText("Settings");
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }
        });
        bar.addView(settings);
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(this);
        conversation = new LinearLayout(this);
        conversation.setOrientation(LinearLayout.VERTICAL);
        conversation.setPadding(9, 12, 9, 12);
        scroll.addView(conversation);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(7, 6, 7, 6);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(themeSurface());
        Button plus = new Button(this);
        plus.setText("+");
        plus.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Attachments")
                    .setMessage("Attachment support is not implemented in this Android prototype yet.")
                    .setPositiveButton("OK", null).show();
            }
        });
        bottom.addView(plus, new LinearLayout.LayoutParams(-2, -2));
        composer = new EditText(this);
        composer.setSingleLine(false);
        composer.setHint("Message");
        composer.setTextSize(16);
        bottom.addView(composer, new LinearLayout.LayoutParams(0, -2, 1));
        sendButton = new Button(this);
        sendButton.setText("Send");
        sendButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { sendMessage(); }
        });
        bottom.addView(sendButton);
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private void addBubble(String text, boolean mine) {
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(16);
        bubble.setTextColor(mine ? Color.WHITE : Color.rgb(35, 35, 40));
        bubble.setPadding(13, 10, 13, 10);
        bubble.setBackgroundColor(mine ? Color.rgb(0, 122, 255) : Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            (int)(getResources().getDisplayMetrics().widthPixels * 0.84), -2);
        lp.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        lp.setMargins(3, 4, 3, 7);
        conversation.addView(bubble, lp);
        scroll.post(new Runnable() { public void run() { scroll.fullScroll(View.FOCUS_DOWN); } });
    }

    private void newChat() {
        if (busy) {
            Toast.makeText(this, "Wait for the current reply to finish.", Toast.LENGTH_SHORT).show();
            return;
        }
        history = new JSONArray();
        conversation.removeAllViews();
        addBubble("New conversation", false);
    }

    private void sendMessage() {
        if (busy) return;
        final String prompt = composer.getText().toString().trim();
        if (prompt.length() == 0) return;
        if (setting("key", "").length() == 0) {
            showSettings();
            addBubble("Add an API key in Settings before sending.", false);
            return;
        }
        composer.setText("");
        addBubble(prompt, true);
        try {
            JSONObject item = new JSONObject();
            item.put("role", "user");
            item.put("content", prompt);
            history.put(item);
        } catch (Exception ignored) { }
        busy = true;
        sendButton.setEnabled(false);
        addBubble("Thinking…", false);
        new Thread(new Runnable() { public void run() { requestReply(); } }).start();
    }

    private void requestReply() {
        HttpURLConnection connection = null;
        String answer;
        try {
            String endpoint = setting("endpoint", defaultEndpoint(provider()));
            String model = setting("model", "gpt-4o-mini");
            JSONObject body = new JSONObject();
            body.put("model", model);
            JSONArray messages = new JSONArray();
            String system = setting("system", "");
            if (system.length() > 0) {
                JSONObject sys = new JSONObject();
                sys.put("role", "system");
                sys.put("content", system);
                messages.put(sys);
            }
            for (int i = 0; i < history.length(); i++) messages.put(history.getJSONObject(i));
            body.put("messages", messages);
            putNumber(body, "temperature", "temperature");
            putNumber(body, "top_p", "top_p");
            putNumber(body, "frequency_penalty", "frequency_penalty");
            putNumber(body, "presence_penalty", "presence_penalty");
            String maxTokens = setting("max_tokens", "");
            if (maxTokens.length() > 0) body.put("max_tokens", Integer.parseInt(maxTokens));

            connection = (HttpURLConnection)new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(integerSetting("connect_timeout", 20000));
            connection.setReadTimeout(integerSetting("read_timeout", 60000));
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Authorization", "Bearer " + providerValue("key", ""));
            String org = setting("organization", "");
            if (org.length() > 0) connection.setRequestProperty("OpenAI-Organization", org);
            String referer = setting("http_referer", "");
            if (referer.length() > 0) connection.setRequestProperty("HTTP-Referer", referer);
            String title = setting("app_title", "");
            if (title.length() > 0) connection.setRequestProperty("X-Title", title);
            applyHeaders(connection, setting("headers", ""));
            byte[] data = body.toString().getBytes("UTF-8");
            connection.setFixedLengthStreamingMode(data.length);
            OutputStream out = connection.getOutputStream();
            out.write(data);
            out.close();
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            StringBuilder result = new StringBuilder();
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
            reader.close();
            JSONObject response = new JSONObject(result.toString());
            if (code < 200 || code >= 300) {
                answer = "Request failed (HTTP " + code + "): " + errorMessage(response);
            } else {
                answer = response.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content");
                JSONObject item = new JSONObject();
                item.put("role", "assistant");
                item.put("content", answer);
                history.put(item);
            }
        } catch (final Exception e) {
            answer = "Network or API error: " + e.getMessage();
        } finally {
            if (connection != null) connection.disconnect();
        }
        final String shown = answer;
        handler.post(new Runnable() {
            public void run() {
                if (conversation.getChildCount() > 0)
                    conversation.removeViewAt(conversation.getChildCount() - 1);
                addBubble(shown, false);
                busy = false;
                sendButton.setEnabled(true);
            }
        });
    }

    private void putNumber(JSONObject body, String jsonKey, String prefKey) throws Exception {
        String value = setting(prefKey, "");
        if (value.length() > 0) body.put(jsonKey, Double.parseDouble(value));
    }

    private int integerSetting(String key, int fallback) {
        try { return Integer.parseInt(setting(key, String.valueOf(fallback))); }
        catch (Exception e) { return fallback; }
    }

    private String errorMessage(JSONObject response) {
        try {
            JSONObject error = response.optJSONObject("error");
            if (error != null) return error.optString("message", response.toString());
        } catch (Exception ignored) { }
        return response.toString();
    }

    private void applyHeaders(HttpURLConnection c, String raw) {
        String[] lines = raw.split("\\n");
        for (int i = 0; i < lines.length; i++) {
            int split = lines[i].indexOf(':');
            if (split > 0) {
                String name = lines[i].substring(0, split).trim();
                String value = lines[i].substring(split + 1).trim();
                if (name.length() > 0) c.setRequestProperty(name, value);
            }
        }
    }

    private EditText field(LinearLayout form, String label, String key, String fallback, int inputType, boolean multiline) {
        TextView caption = new TextView(this);
        caption.setText(label);
        caption.setTextColor(Color.rgb(75, 75, 82));
        caption.setTextSize(13);
        caption.setPadding(2, 9, 2, 1);
        form.addView(caption);
        EditText edit = new EditText(this);
        edit.setSingleLine(!multiline);
        edit.setText(setting(key, fallback));
        edit.setTextSize(15);
        edit.setInputType(inputType);
        if (multiline) edit.setMinLines(2);
        form.addView(edit, new LinearLayout.LayoutParams(-1, -2));
        return edit;
    }

    private void showSettings() {
        final ScrollView scroller = new ScrollView(this);
        final LinearLayout form = new LinearLayout(this);
        form.setPadding(16, 8, 16, 12);
        form.setOrientation(LinearLayout.VERTICAL);
        scroller.addView(form);

        TextView providerLabel = new TextView(this);
        providerLabel.setText("Provider preset");
        providerLabel.setTextColor(Color.rgb(75, 75, 82));
        form.addView(providerLabel);
        final Spinner providers = new Spinner(this);
        final String[] names = new String[] {"OpenAI", "Google", "OpenRouter", "Groq", "Mistral", "Custom"};
        providers.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, names));
        ((ArrayAdapter)providers.getAdapter()).setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        int selected = 0;
        for (int i = 0; i < names.length; i++) if (names[i].equals(provider())) selected = i;
        providers.setSelection(selected);
        form.addView(providers);

        final EditText endpoint = field(form, "API endpoint URL", "endpoint",
            setting("endpoint", defaultEndpoint(provider())), 17, false);
        final EditText model = field(form, "Model identifier", "model", "gpt-4o-mini", 1, false);
        final EditText key = field(form, "API key / token", "key", "", 129, false);
        final EditText system = field(form, "System instructions", "system", "",  textInputMulti(), true);
        final EditText temperature = field(form, "Temperature (optional, e.g. 0.7)", "temperature", "", 8193, false);
        final EditText topP = field(form, "Top P (optional)", "top_p", "", 8193, false);
        final EditText maxTokens = field(form, "Maximum output tokens (optional)", "max_tokens", "", 2, false);
        final EditText frequency = field(form, "Frequency penalty (optional)", "frequency_penalty", "", 8193, false);
        final EditText presence = field(form, "Presence penalty (optional)", "presence_penalty", "", 8193, false);
        final EditText organization = field(form, "Organization header (optional)", "organization", "", 1, false);
        final EditText referer = field(form, "HTTP-Referer header (OpenRouter, optional)", "http_referer", "", 17, false);
        final EditText appTitle = field(form, "X-Title header (OpenRouter, optional)", "app_title", "RetroChat", 1, false);
        final EditText headers = field(form, "Additional HTTP headers (one per line: Name: value)", "headers", "", textInputMulti(), true);
        final EditText connectTimeout = field(form, "Connect timeout in milliseconds", "connect_timeout", "20000", 2, false);
        final EditText readTimeout = field(form, "Response timeout in milliseconds", "read_timeout", "60000", 2, false);

        final String[] lastProvider = new String[] { provider() };
        providers.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> parent) { }
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String p = names[position];
                String old = setting("provider", "OpenAI");
                if (!old.equals(p) && endpoint.getText().toString().equals(defaultEndpoint(old)))
                    endpoint.setText(defaultEndpoint(p));
                prefs.edit().putString("provider", p).commit();
            }
        });

        new AlertDialog.Builder(this)
            .setTitle("API settings")
            .setView(scroller)
            .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    String p = names[providers.getSelectedItemPosition()];
                    SharedPreferences.Editor edit = prefs.edit();
                    edit.putString("provider", p)
                        .putString("endpoint", endpoint.getText().toString().trim())
                        .putString("model", model.getText().toString().trim())
                        .putString("key", key.getText().toString().trim())
                        .putString("system", system.getText().toString())
                        .putString("temperature", temperature.getText().toString().trim())
                        .putString("top_p", topP.getText().toString().trim())
                        .putString("max_tokens", maxTokens.getText().toString().trim())
                        .putString("frequency_penalty", frequency.getText().toString().trim())
                        .putString("presence_penalty", presence.getText().toString().trim())
                        .putString("organization", organization.getText().toString().trim())
                        .putString("http_referer", referer.getText().toString().trim())
                        .putString("app_title", appTitle.getText().toString().trim())
                        .putString("headers", headers.getText().toString())
                        .putString("connect_timeout", connectTimeout.getText().toString().trim())
                        .putString("read_timeout", readTimeout.getText().toString().trim());
                    edit.commit();
                    Toast.makeText(MainActivity.this, "API settings saved", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private int textInputMulti() { return 131073; }
}
