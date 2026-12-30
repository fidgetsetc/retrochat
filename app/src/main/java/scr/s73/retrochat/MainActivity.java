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
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private LinearLayout root;
    private LinearLayout conversation;
    private ScrollView scroll;
    private EditText composer;
    private Button sendButton;
    private SharedPreferences prefs;
    private JSONArray history = new JSONArray();
    private final Handler handler = new Handler();
    private boolean busy = false;

    private String setting(String key, String fallback) {
        return prefs.getString(key, fallback);
    }

    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("retrochat", MODE_PRIVATE);
        buildUI();
        addBubble("RetroChat Android experimental\nAndroid 2.0–4.4 compatibility baseline. Configure an API endpoint and key in Settings.", false);
    }

    private void buildUI() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(245, 245, 248));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(12, 8, 12, 8);
        bar.setBackgroundColor(Color.rgb(35, 39, 47));
        TextView title = new TextView(this);
        title.setText("RetroChat");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button settings = new Button(this);
        settings.setText("Settings");
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showSettings(); }
        });
        bar.addView(settings, new LinearLayout.LayoutParams(-2, -2));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(this);
        conversation = new LinearLayout(this);
        conversation.setOrientation(LinearLayout.VERTICAL);
        conversation.setPadding(10, 10, 10, 10);
        scroll.addView(conversation);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(6, 5, 6, 5);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(Color.WHITE);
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
        bottom.addView(sendButton, new LinearLayout.LayoutParams(-2, -2));
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private void addBubble(String text, boolean mine) {
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(16);
        bubble.setTextColor(mine ? Color.WHITE : Color.rgb(35, 35, 40));
        bubble.setPadding(12, 9, 12, 9);
        bubble.setBackgroundColor(mine ? Color.rgb(0, 122, 255) : Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            (int)(getResources().getDisplayMetrics().widthPixels * 0.84), -2);
        lp.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        lp.setMargins(2, 3, 2, 7);
        conversation.addView(bubble, lp);
        scroll.post(new Runnable() {
            public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    private void sendMessage() {
        if (busy) return;
        final String prompt = composer.getText().toString().trim();
        if (prompt.length() == 0) return;
        if (setting("key", "").length() == 0) {
            showSettings();
            addBubble("Add your API key in Settings before sending.", false);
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
        new Thread(new Runnable() {
            public void run() { requestReply(); }
        }).start();
    }

    private void requestReply() {
        HttpURLConnection connection = null;
        String answer;
        try {
            String endpoint = setting("endpoint", "https://api.openai.com/v1/chat/completions");
            String model = setting("model", "gpt-4o-mini");
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", history);
            connection = (HttpURLConnection)new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Authorization", "Bearer " + setting("key", ""));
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
                answer = "Request failed (" + code + "): " + response.toString();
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

    private void showSettings() {
        LinearLayout form = new LinearLayout(this);
        form.setPadding(14, 4, 14, 4);
        form.setOrientation(LinearLayout.VERTICAL);
        final EditText endpoint = field("Chat completions URL",
            setting("endpoint", "https://api.openai.com/v1/chat/completions"));
        final EditText model = field("Model", setting("model", "gpt-4o-mini"));
        final EditText key = field("API key", setting("key", ""));
        key.setInputType(129);
        form.addView(endpoint);
        form.addView(model);
        form.addView(key);
        new AlertDialog.Builder(this)
            .setTitle("API settings")
            .setView(form)
            .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    prefs.edit().putString("endpoint", endpoint.getText().toString().trim())
                        .putString("model", model.getText().toString().trim())
                        .putString("key", key.getText().toString().trim()).commit();
                }
            })
            .setNegativeButton("Cancel", null).show();
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setText(value);
        return e;
    }
}
