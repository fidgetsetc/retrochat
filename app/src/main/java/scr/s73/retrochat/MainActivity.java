package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout root, conversation;
    private ScrollView scroll;
    private EditText composer;
    private Button send;
    private JSONArray history = new JSONArray();
    private String chatId = "";
    private String chatTitle = "New chat";
    private boolean busy;
    private final Handler handler = new Handler();
    private static final int CHATS_REQUEST = 41;

    private String pref(String k, String d) { return prefs.getString(k, d); }
    private String provider() { return pref("provider", "OpenAI"); }
    private String pvalue(String key, String fallback) { return pref(key + "_" + provider(), fallback); }
    private String firstApiKey() {
        String raw = pvalue("key", "");
        String[] values = raw.split("\\r?\\n");
        for (int i=0;i<values.length;i++) if (values[i].trim().length()>0) return values[i].trim();
        return "";
    }
    private String nextApiKey() {
        String[] values = pvalue("key", "").split("\\r?\\n");
        java.util.ArrayList<String> valid = new java.util.ArrayList<String>();
        for (int i=0;i<values.length;i++) if (values[i].trim().length()>0) valid.add(values[i].trim());
        if (valid.size()==0) return "";
        String indexKey = "key_index_" + provider();
        int index = prefs.getInt(indexKey,0);
        String selected = valid.get(index % valid.size());
        prefs.edit().putInt(indexKey,(index+1)%valid.size()).commit();
        return selected;
    }
    private int accent() {
        int custom = prefs.getInt("accent_color",-1);
        if (custom != -1) return custom;
        String t = pref("theme", "Blue");
        if ("Purple".equals(t)) return Color.rgb(126, 87, 194);
        if ("Green".equals(t)) return Color.rgb(46, 125, 50);
        if ("Sunset".equals(t)) return Color.rgb(230, 81, 0);
        if ("Rose".equals(t)) return Color.rgb(194, 24, 91);
        if ("Slate".equals(t)) return Color.rgb(69, 90, 100);
        return Color.rgb(0, 122, 255);
    }
    private boolean dark() { return "Midnight".equals(pref("theme", "Blue")); }
    private int surface() { return dark() ? Color.rgb(43,46,55) : Color.WHITE; }
    private int background() { return dark() ? Color.rgb(25,27,33) : Color.rgb(242,243,247); }
    private int textColor() { return dark() ? Color.WHITE : Color.rgb(35,35,40); }

    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("retrochat", MODE_PRIVATE);
        buildUI();
        String saved = getIntent().getStringExtra("history");
        if (saved != null) {
            try {
                history = new JSONArray(saved);
                chatId = getIntent().getStringExtra("chat_id");
                chatTitle = getIntent().getStringExtra("chat_title");
                renderHistory();
            } catch (Exception e) { welcome(); }
        } else welcome();
    }

    private void buildUI() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background());
        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(8,4,8,4);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(accent());
        TextView title = new TextView(this);
        title.setText("RetroChat");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(null,1);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button chats = new Button(this);
        chats.setText("Chats");
        chats.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            saveChat();
            startActivityForResult(new Intent(MainActivity.this,ChatHistoryActivity.class),CHATS_REQUEST);
        }});
        bar.addView(chats);
        Button fresh = new Button(this);
        fresh.setText("New");
        fresh.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ newChat(); }});
        bar.addView(fresh);
        Button settings = new Button(this);
        settings.setText("Settings");
        settings.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            startActivity(new Intent(MainActivity.this,SettingsActivity.class));
        }});
        bar.addView(settings);
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2));

        scroll = new ScrollView(this);
        conversation = new LinearLayout(this);
        conversation.setOrientation(LinearLayout.VERTICAL);
        conversation.setPadding(9,12,9,12);
        scroll.addView(conversation);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(6,5,6,5);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(surface());
        Button plus = new Button(this);
        plus.setText("+");
        plus.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            new AlertDialog.Builder(MainActivity.this).setTitle("Attachments")
                .setMessage("Attachments are not implemented in this Android prototype yet.")
                .setPositiveButton("OK",null).show();
        }});
        bottom.addView(plus);
        composer = new EditText(this);
        composer.setHint("Message");
        composer.setTextSize(16);
        composer.setSingleLine(false);
        bottom.addView(composer,new LinearLayout.LayoutParams(0,-2,1));
        send = new Button(this);
        send.setText("Send");
        send.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ sendMessage(); }});
        bottom.addView(send);
        root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
    }

    private void welcome() { addBubble("Welcome to RetroChat.\\nOpen Settings to configure an API, or Chats to reopen a saved conversation.",false); }
    private void addBubble(String value, boolean mine) {
        TextView b = new TextView(this);
        b.setText(value);
        b.setTextSize(16);
        b.setPadding(13,10,13,10);
        b.setTextColor(mine ? Color.WHITE : textColor());
        b.setBackgroundColor(mine ? accent() : surface());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int)(getResources().getDisplayMetrics().widthPixels*.84),-2);
        lp.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        lp.setMargins(3,4,3,7);
        conversation.addView(b,lp);
        scroll.post(new Runnable(){ public void run(){ scroll.fullScroll(View.FOCUS_DOWN); }});
    }

    private void renderHistory() {
        conversation.removeAllViews();
        for (int i=0;i<history.length();i++) try {
            JSONObject m=history.getJSONObject(i);
            addBubble(m.optString("content"),"user".equals(m.optString("role")));
        } catch(Exception ignored) {}
    }

    private void newChat() {
        if (busy) { Toast.makeText(this,"Wait for the current reply to finish.",Toast.LENGTH_SHORT).show(); return; }
        saveChat();
        history=new JSONArray();
        chatId="";
        chatTitle="New chat";
        conversation.removeAllViews();
        welcome();
    }

    private void saveChat() {
        if (history.length()==0) return;
        try {
            JSONArray old = new JSONArray(pref("saved_chats","[]"));
            if (chatId.length()==0) chatId=String.valueOf(System.currentTimeMillis());
            JSONObject item=new JSONObject();
            item.put("id",chatId);
            item.put("title",chatTitle);
            item.put("updated",System.currentTimeMillis());
            item.put("messages",history);
            JSONArray all=new JSONArray();
            all.put(item);
            for(int i=0;i<old.length();i++){
                JSONObject x=old.optJSONObject(i);
                if(x!=null&&!chatId.equals(x.optString("id"))) all.put(x);
            }
            prefs.edit().putString("saved_chats",all.toString()).commit();
        } catch(Exception e) { Toast.makeText(this,"Could not save chat.",Toast.LENGTH_SHORT).show(); }
    }

    protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==CHATS_REQUEST && result==RESULT_OK && data!=null) {
            try {
                history=new JSONArray(data.getStringExtra("history"));
                chatId=data.getStringExtra("chat_id");
                chatTitle=data.getStringExtra("chat_title");
                renderHistory();
            } catch(Exception e) { Toast.makeText(this,"Could not open saved chat.",Toast.LENGTH_SHORT).show(); }
        }
    }

    private void sendMessage() {
        if(busy) return;
        final String prompt=composer.getText().toString().trim();
        if(prompt.length()==0) return;
        if(firstApiKey().length()==0) {
            startActivity(new Intent(this,SettingsActivity.class));
            Toast.makeText(this,"Add an API key in Settings first.",Toast.LENGTH_LONG).show();
            return;
        }
        composer.setText("");
        if(history.length()==0) chatTitle=prompt.length()>56?prompt.substring(0,56):prompt;
        addMessage("user",prompt);
        addBubble(prompt,true);
        busy=true;
        send.setEnabled(false);
        addBubble("Thinking…",false);
        new Thread(new Runnable(){ public void run(){ requestReply(); }}).start();
    }

    private void addMessage(String role,String content) {
        try {
            JSONObject m=new JSONObject();
            m.put("role",role);
            m.put("content",content);
            history.put(m);
            saveChat();
        } catch(Exception ignored) {}
    }

    private String endpoint() {
        String p=provider();
        String fallback="https://api.openai.com/v1/chat/completions";
        if("Google".equals(p)) fallback="https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
        else if("OpenRouter".equals(p)) fallback="https://openrouter.ai/api/v1/chat/completions";
        else if("Groq".equals(p)) fallback="https://api.groq.com/openai/v1/chat/completions";
        else if("Mistral".equals(p)) fallback="https://api.mistral.ai/v1/chat/completions";
        else if("Custom".equals(p)) fallback="";
        return pvalue("endpoint",fallback);
    }

    private void requestReply() {
        String answer = "No API keys are configured.";
        String raw = pvalue("key", "");
        String[] lines = raw.split("\\r?\\n");
        java.util.ArrayList<String> keys = new java.util.ArrayList<String>();
        for (int i=0;i<lines.length;i++) if(lines[i].trim().length()>0) keys.add(lines[i].trim());
        if(keys.size()==0) {
            final String result = answer;
            handler.post(new Runnable(){ public void run(){
                if(conversation.getChildCount()>0)conversation.removeViewAt(conversation.getChildCount()-1);
                addBubble(result,false); busy=false; send.setEnabled(true);
            }});
            return;
        }
        int startIndex = prefs.getInt("key_index_" + provider(),0) % keys.size();
        for(int attempt=0;attempt<keys.size();attempt++) {
            String apiKey = keys.get((startIndex+attempt)%keys.size());
            HttpURLConnection c=null;
            try {
                JSONObject body=new JSONObject();
                body.put("model",pvalue("model","gpt-4o-mini"));
                JSONArray messages=new JSONArray();
                String system=pref("system","");
                if(system.length()>0){ JSONObject s=new JSONObject(); s.put("role","system"); s.put("content",system); messages.put(s); }
                for(int i=0;i<history.length();i++) messages.put(history.getJSONObject(i));
                body.put("messages",messages);
                addNumber(body,"temperature"); addNumber(body,"top_p");
                addNumber(body,"frequency_penalty"); addNumber(body,"presence_penalty");
                String max=pref("max_tokens","");
                if(max.length()>0) body.put("max_tokens",Integer.parseInt(max));
                c=(HttpURLConnection)new URL(endpoint()).openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(numberPref("connect_timeout",20000));
                c.setReadTimeout(numberPref("read_timeout",60000));
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                c.setRequestProperty("Authorization","Bearer "+apiKey);
                setHeader(c,"OpenAI-Organization",pref("organization",""));
                setHeader(c,"HTTP-Referer",pref("http_referer",""));
                setHeader(c,"X-Title",pref("app_title",""));
                String[] headers=pref("headers","").split("\\n");
                for(int i=0;i<headers.length;i++){ int k=headers[i].indexOf(':'); if(k>0)c.setRequestProperty(headers[i].substring(0,k).trim(),headers[i].substring(k+1).trim()); }
                byte[] bytes=body.toString().getBytes("UTF-8");
                c.setFixedLengthStreamingMode(bytes.length);
                OutputStream out=c.getOutputStream(); out.write(bytes); out.close();
                int code=c.getResponseCode();
                InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
                BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"));
                StringBuilder response=new StringBuilder(); String line;
                while((line=reader.readLine())!=null)response.append(line);
                reader.close();
                JSONObject json=new JSONObject(response.toString());
                if(code>=200&&code<300) {
                    answer=json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                    if(answer.length()>0) {
                        prefs.edit().putInt("key_index_"+provider(),(startIndex+attempt+1)%keys.size()).commit();
                        break;
                    }
                } else answer="Request failed (HTTP "+code+"): "+json.toString();
            } catch(Exception e) { answer="API error: "+e.getMessage(); }
            finally { if(c!=null)c.disconnect(); }
        }
        final String result=answer;
        handler.post(new Runnable(){ public void run(){
            if(conversation.getChildCount()>0)conversation.removeViewAt(conversation.getChildCount()-1);
            addBubble(result,false);
            if(!result.startsWith("API error:")&&!result.startsWith("Request failed")&&!result.equals("No API keys are configured.")) addMessage("assistant",result);
            busy=false; send.setEnabled(true);
        }});
    }

    private void addNumber(JSONObject body,String key) throws Exception {
        String v=pref(key,""); if(v.length()>0)body.put(key,Double.parseDouble(v));
    }
    private int numberPref(String key,int fallback) {
        try{return Integer.parseInt(pref(key,String.valueOf(fallback)));}catch(Exception e){return fallback;}
    }
    private void setHeader(HttpURLConnection c,String key,String value) {
        if(value.length()>0)c.setRequestProperty(key,value);
    }
    protected void onResume(){
        super.onResume();
        if(root!=null){
            root.setBackgroundColor(background());
            if(root.getChildCount()>0) root.getChildAt(0).setBackgroundColor(accent());
            if(root.getChildCount()>2) root.getChildAt(2).setBackgroundColor(surface());
            if(conversation!=null && history.length()>0) renderHistory();
        }
    }
    protected void onPause(){ super.onPause(); saveChat(); }
}
