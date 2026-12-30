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
    private Ui ui() { return new Ui(this); }
    private int accent() { return ui().accent(); }
    private int surface() { return ui().card(); }
    private int background() { return ui().bg(); }
    private int textColor() { return ui().text(); }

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
        root.addView(ui().bar("Chat", "‹ Back", new View.OnClickListener(){ public void onClick(View v){ finish(); }}, "", null));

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
        plus.setTextSize(24); plus.setTextColor(accent()); plus.setBackgroundColor(0);
        bottom.addView(plus);
        composer = new EditText(this);
        composer.setHint("Message");
        composer.setTextSize(16);
        composer.setSingleLine(false);
        bottom.addView(composer,new LinearLayout.LayoutParams(0,-2,1));
        send = new Button(this);
        send.setText("Send");
        send.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ sendMessage(); }});
        send.setTextColor(ui().style()==1 ? accent() : ui().on());
        send.setBackgroundDrawable(ui().box(ui().style()==1 ? surface() : accent(), 8, ui().style()==0));
        bottom.addView(send);
        root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
    }

    private void welcome() { addBubble("Welcome to RetroChat.\\nOpen Settings to configure an API, or go back to reopen a saved chat.",false); }
    private void addBubble(String value, boolean mine) {
        TextView b = new TextView(this);
        b.setText(value);
        b.setTextSize(16);
        b.setPadding(13,10,13,10);
        Ui u=ui();
        b.setTextSize(15); b.setPadding(u.dp(12),u.dp(9),u.dp(12),u.dp(9));
        b.setTextColor(mine ? u.on() : textColor());
        int color = mine ? accent() : u.style()==1 && !u.dark() ? 0xFFE5E5EA : surface();
        b.setBackgroundDrawable(u.box(color, u.style()==2 ? 2 : 16, u.style()==0));
        b.setMaxWidth(u.dp(260));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2,-2);
        lp.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        lp.setMargins(0,u.dp(4),0,u.dp(4));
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
        if(Providers.tries(prefs).size()==0) {
            startActivity(new Intent(this,SettingsActivity.class));
            Toast.makeText(this,"Add an API key and a model in Settings first.",1).show();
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

    private void requestReply() {
        String answer = "No API keys are configured.";
        java.util.List<String[]> tries = Providers.tries(prefs);
        int startIndex = tries.size()==0 ? 0 : prefs.getInt("last",0) % tries.size();
        for(int attempt=0;attempt<tries.size();attempt++) {
            int at=(startIndex+attempt)%tries.size();
            String name=tries.get(at)[0], apiKey=tries.get(at)[1];
            HttpURLConnection c=null;
            try {
                JSONObject body=new JSONObject();
                body.put("model",Providers.model(prefs,name));
                JSONArray messages=new JSONArray();
                String system=pref("system","");
                if(prefs.getString("notes","").length()>0) system+="\nReference notes:\n"+prefs.getString("notes","");
                if(prefs.getBoolean("memOn",false)) system+="\nKnown about the user:\n"+pref("memory","")+"\nIf the user shares a new lasting fact about themselves, end with <mem>the fact</mem>. Never store passwords or keys.";
                if(prefs.getBoolean("devInfo",false)) system+="\nUser's device: "+android.os.Build.MODEL+", Android "+android.os.Build.VERSION.RELEASE+".";
                if(system.length()>0){ JSONObject s=new JSONObject(); s.put("role","system"); s.put("content",system); messages.put(s); }
                for(int i=0;i<history.length();i++) messages.put(history.getJSONObject(i));
                body.put("messages",messages);
                addNumber(body,"temperature"); addNumber(body,"top_p");
                addNumber(body,"frequency_penalty"); addNumber(body,"presence_penalty");
                String max=pref("max_tokens","");
                if(max.length()>0) body.put("max_tokens",Integer.parseInt(max));
                c=(HttpURLConnection)new URL(Providers.url(prefs,name)).openConnection();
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
                        prefs.edit().putInt("last",at).commit();
                        break;
                    }
                } else answer="Request failed (HTTP "+code+"): "+json.toString();
            } catch(Exception e) { answer="API error: "+e.getMessage(); }
            finally { if(c!=null)c.disconnect(); }
        }
        if(prefs.getBoolean("memOn",false)) {
            java.util.regex.Matcher x=java.util.regex.Pattern.compile("(?s)<mem>(.*?)</mem>").matcher(answer);
            String memory=pref("memory","");
            while(x.find()) { String f=x.group(1).trim(); if(f.length()>0&&memory.indexOf(f)<0) memory+="- "+f+"\n"; }
            if(memory.length()>4000) memory=memory.substring(memory.length()-4000);
            prefs.edit().putString("memory",memory).commit();
            answer=answer.replaceAll("(?s)<mem>.*?</mem>","").trim();
            if(answer.length()==0) answer="Noted.";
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
        if(root!=null && !busy){
            String draft=composer.getText().toString();
            buildUI(); composer.setText(draft);
            if(history.length()>0) renderHistory(); else welcome();
        }
    }
    protected void onPause(){ super.onPause(); saveChat(); }
}
