package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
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
import java.util.LinkedHashSet;
import java.util.List;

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
    private static final int CHATS_REQUEST = 41, CAMERA_REQUEST = 42, PHOTO_REQUEST = 43;
    private JSONArray pending = new JSONArray();
    private LinearLayout preview;
    private HorizontalScrollView previewScroll;
    private String cameraPath = "";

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
        // Android may recreate this screen while the camera or gallery is open.
        Bundle from = state != null ? state : getIntent().getExtras();
        String saved = from == null ? null : from.getString("history");
        if (state != null) try {
            pending = new JSONArray(state.getString("pending"));
            cameraPath = state.getString("camera");
            updatePreview();
        } catch (Exception ignored) {}
        if (saved != null) {
            try {
                history = new JSONArray(saved);
                chatId = from.getString("chat_id");
                chatTitle = from.getString("chat_title");
                renderHistory();
            } catch (Exception e) { welcome(); }
        } else welcome();
    }

    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("history", history.toString());
        out.putString("chat_id", chatId);
        out.putString("chat_title", chatTitle);
        out.putString("pending", pending.toString());
        out.putString("camera", cameraPath);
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

        previewScroll = new HorizontalScrollView(this);
        previewScroll.setBackgroundColor(surface());
        preview = new LinearLayout(this);
        previewScroll.addView(preview);
        root.addView(previewScroll,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(6,5,6,5);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(surface());
        Button plus = new Button(this);
        plus.setText("+");
        plus.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ attachmentMenu(); }});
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
        updatePreview();
    }

    private void welcome() { } // iOS starts with an empty chat
    private void addBubble(String value, boolean mine) { addBubble(value,mine,null); }
    private void addBubble(String value, boolean mine, JSONArray files) {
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
        if (files == null || files.length() == 0) conversation.addView(b,lp);
        else {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundDrawable(u.box(color, u.style()==2 ? 2 : 16, u.style()==0));
            box.setPadding(u.dp(8),u.dp(4),u.dp(8),u.dp(8));
            b.setBackgroundDrawable(null);
            if (value.length() > 0) box.addView(b);
            HorizontalScrollView strip = new HorizontalScrollView(this);
            LinearLayout row = new LinearLayout(this);
            for (int i=0;i<files.length();i++) {
                JSONObject f = files.optJSONObject(i);
                if (f != null) row.addView(tile(f,112,92,mine ? u.on() : textColor()));
            }
            strip.addView(row);
            box.addView(strip,new LinearLayout.LayoutParams(u.dp(Math.min(files.length(),2)*116),-2));
            conversation.addView(box,lp);
        }
        scroll.post(new Runnable(){ public void run(){ scroll.fullScroll(View.FOCUS_DOWN); }});
    }

    private void renderHistory() {
        conversation.removeAllViews();
        for (int i=0;i<history.length();i++) try {
            JSONObject m=history.getJSONObject(i);
            addBubble(m.optString("content"),"user".equals(m.optString("role")),m.optJSONArray("attachments"));
        } catch(Exception ignored) {}
    }

    private void newChat() {
        if (busy) { Toast.makeText(this,"Wait for the current reply to finish.",Toast.LENGTH_SHORT).show(); return; }
        saveChat();
        history=new JSONArray();
        chatId="";
        chatTitle="New chat";
        conversation.removeAllViews();
        pending=new JSONArray();
        updatePreview();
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
        if((request==CAMERA_REQUEST || request==PHOTO_REQUEST) && result==RESULT_OK) { addPicture(request,data); return; }
        if(request==CHATS_REQUEST && result==RESULT_OK && data!=null) {
            try {
                history=new JSONArray(data.getStringExtra("history"));
                chatId=data.getStringExtra("chat_id");
                chatTitle=data.getStringExtra("chat_title");
                renderHistory();
            } catch(Exception e) { Toast.makeText(this,"Could not open saved chat.",Toast.LENGTH_SHORT).show(); }
        }
    }

    private View tile(JSONObject file, int width, int thumbHeight, int color) {
        Ui u=ui();
        String path=file.optString("path"), name=file.optString("name","File");
        LinearLayout t=new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(u.dp(2),u.dp(4),u.dp(2),u.dp(2));
        Bitmap bitmap=Attachments.thumbnail(path);
        View thumb;
        if (bitmap != null) {
            ImageView image=new ImageView(this);
            image.setImageBitmap(bitmap);
            thumb=image;
        } else {
            String label=Attachments.isPdf(path) ? "PDF" : Attachments.isText(path) ? "TXT" : "FILE";
            boolean snippet=false;
            if (thumbHeight > 60 && Attachments.isText(path)) try { label=Attachments.readText(path,220); snippet=true; } catch(Exception ignored) {}
            TextView text=u.label(label, snippet ? 8 : 16, color);
            text.setGravity(snippet ? Gravity.LEFT : Gravity.CENTER);
            thumb=text;
        }
        t.addView(thumb,new LinearLayout.LayoutParams(-1,u.dp(thumbHeight)));
        TextView label=u.label(name,9,color);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        label.setGravity(Gravity.CENTER);
        t.addView(label,new LinearLayout.LayoutParams(-1,-2));
        t.setLayoutParams(new LinearLayout.LayoutParams(u.dp(width),-2));
        return t;
    }

    private void updatePreview() {
        if (preview == null) return;
        preview.removeAllViews();
        for (int i=0;i<pending.length();i++) {
            final int index=i;
            LinearLayout item=(LinearLayout)tile(pending.optJSONObject(i),72,44,textColor());
            TextView remove=ui().label("× Remove",11,0xFFD23737);
            remove.setGravity(Gravity.CENTER);
            remove.setPadding(0,ui().dp(3),0,ui().dp(3));
            remove.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ removePending(index); }});
            item.addView(remove,new LinearLayout.LayoutParams(-1,-2));
            preview.addView(item);
        }
        previewScroll.setVisibility(pending.length()>0 ? View.VISIBLE : View.GONE);
        updateHint();
    }

    private void updateHint() {
        if (composer != null) composer.setHint(pending.length()>0 ? "Message ("+pending.length()+" attached)" : "Message");
    }

    private void removePending(int index) {
        JSONArray next=new JSONArray();
        for (int i=0;i<pending.length();i++) if (i!=index) next.put(pending.optJSONObject(i));
        pending=next;
        updatePreview();
    }

    private void attachmentMenu() {
        final String[] items = pending.length()>0 ? new String[]{"Camera","Photos","Files","Clear attachments"} : new String[]{"Camera","Photos","Files"};
        new AlertDialog.Builder(this).setTitle("Add attachment").setItems(items,new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface d,int which){
                if(which==0) openCamera();
                else if(which==1) openPhotos();
                else if(which==2) openFiles();
                else { pending=new JSONArray(); updatePreview(); }
            }}).setNegativeButton("Cancel",null).show();
    }

    private void openCamera() {
        try {
            File dir=new File(Environment.getExternalStorageDirectory(),"RetroChat");
            dir.mkdirs();
            File photo=new File(dir,"camera.jpg");
            photo.delete();
            cameraPath=photo.getAbsolutePath();
            // file:// is permitted here because targetSdk is below 24.
            Intent intent=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,Uri.fromFile(photo));
            startActivityForResult(intent,CAMERA_REQUEST);
        } catch(Exception e) { toast("This device does not have an available camera."); }
    }

    private void openPhotos() {
        try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"),PHOTO_REQUEST); }
        catch(Exception e) { toast("No photo app is available."); }
    }

    private void openFiles() {
        Attachments.browse(this,Environment.getExternalStorageDirectory(),new LinkedHashSet<File>(),new Attachments.Picked(){
            public void files(List<File> files) {
                for (File source : files) try {
                    File dest=Attachments.newFile(MainActivity.this,Attachments.isText(source.getName()) && source.getName().indexOf('.')<0 ? "txt" : Attachments.ext(source.getName()));
                    Attachments.copy(new FileInputStream(source),dest);
                    pending.put(Attachments.entry(source.getName(),dest));
                } catch(Exception e) { toast("Could not attach "+source.getName()); }
                updatePreview();
            }});
    }

    private void addPicture(int request, Intent data) {
        File raw=Attachments.newFile(this,"tmp");
        try {
            Bitmap bitmap=null;
            if (request==CAMERA_REQUEST && new File(cameraPath).length()>0) bitmap=Attachments.image(cameraPath,1600);
            else if (data!=null && data.getData()!=null) {
                Attachments.copy(getContentResolver().openInputStream(data.getData()),raw);
                bitmap=Attachments.image(raw.getPath(),1600);
            } else if (data!=null && data.getExtras()!=null) bitmap=(Bitmap)data.getExtras().get("data");
            if (bitmap==null) throw new IOException("No image was returned.");
            File dest=Attachments.newFile(this,"jpg");
            Attachments.saveJpeg(bitmap,dest,85);
            pending.put(Attachments.entry("Photo "+(pending.length()+1)+".jpg",dest));
            if (request==CAMERA_REQUEST) new File(cameraPath).delete();
        } catch(Exception e) { toast("Could not attach photo: "+e.getMessage()); }
        catch(OutOfMemoryError e) { toast("Photo is too large for this device."); }
        finally { raw.delete(); }
        updatePreview();
    }

    private void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); }

    private void sendMessage() {
        if(busy) return;
        final String prompt=composer.getText().toString().trim();
        if(prompt.length()==0 && pending.length()==0) return;
        if(Providers.tries(prefs).size()==0) {
            startActivity(new Intent(this,SettingsActivity.class));
            Toast.makeText(this,"Add an API key and a model in Settings first.",1).show();
            return;
        }
        composer.setText("");
        String title=prompt.length()>0 ? prompt.replace('\n',' ') : pending.optJSONObject(0).optString("name");
        if(history.length()==0) chatTitle=title.length()>56?title.substring(0,56):title;
        JSONArray files=pending;
        pending=new JSONArray();
        updatePreview();
        addMessage("user",prompt,files);
        addBubble(prompt,true,files);
        busy=true;
        send.setEnabled(false);
        addBubble("Thinking…",false);
        new Thread(new Runnable(){ public void run(){ requestReply(); }}).start();
    }

    private void addMessage(String role,String content,JSONArray files) {
        try {
            JSONObject m=new JSONObject();
            m.put("role",role);
            m.put("content",content);
            if(files!=null && files.length()>0) m.put("attachments",files);
            history.put(m);
            saveChat();
        } catch(Exception ignored) {}
    }

    private void requestReply() {
        String answer = "No API keys are configured.";
        java.util.List<String[]> tries = Providers.tries(prefs);
        int startIndex = tries.size()==0 ? 0 : prefs.getInt("last",0) % tries.size();
        // As on iOS, send recent history only, starting from a user turn.
        JSONArray recent=new JSONArray();
        try {
            int first=Math.max(0,history.length()-20);
            while(first<history.length()-1 && !"user".equals(history.getJSONObject(first).optString("role"))) first++;
            for(int i=first;i<history.length();i++) {
                JSONObject m=history.getJSONObject(i);
                recent.put(new JSONObject().put("role",m.getString("role")).put("content",Attachments.content(m)));
            }
        } catch(Exception e) { tries.clear(); answer="API error: could not read attachment: "+e.getMessage(); }
        catch(OutOfMemoryError e) { tries.clear(); answer="API error: attachments are too large for this device."; }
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
                for(int i=0;i<recent.length();i++) messages.put(recent.get(i));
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
            catch(OutOfMemoryError e) { answer="API error: attachments are too large for this device."; }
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
            if(!result.startsWith("API error:")&&!result.startsWith("Request failed")&&!result.equals("No API keys are configured.")) addMessage("assistant",result,null);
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
