package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChatHistoryActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout list;
    private JSONArray chats;

    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("retrochat",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);
        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(12,12,12,12);
        scroll.addView(list);
        setContentView(scroll);
        if(state==null) configureAutoUpdates();
    }

    private void configureAutoUpdates() {
        if (!prefs.contains("auto_update")) {
            new AlertDialog.Builder(this)
                .setTitle("Enable automatic updates?")
                .setMessage("RetroChat can check for new versions whenever you open the app.")
                .setNegativeButton("No thanks", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        prefs.edit().putBoolean("auto_update", false).commit();
                    }
                })
                .setPositiveButton("Enable", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        prefs.edit().putBoolean("auto_update", true).commit();
                        if (Updater.installed(ChatHistoryActivity.this)>0)
                            Updater.check(ChatHistoryActivity.this, false);
                    }
                }).show();
        } else if (prefs.getBoolean("auto_update", false) && Updater.installed(this)>0) {
            Updater.check(this, false);
        }
    }

    protected void onResume(){ super.onResume(); if(prefs!=null) buildHome(); }

    private int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }

    private void buildHome(){
        final Ui ui=new Ui(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setBackgroundColor(ui.bg());
        root.addView(ui.bar("RetroChat","Settings",new View.OnClickListener(){ public void onClick(View v){
            startActivity(new Intent(ChatHistoryActivity.this,SettingsActivity.class)); }},
            "✎",new View.OnClickListener(){ public void onClick(View v){
            startActivity(new Intent(ChatHistoryActivity.this,MainActivity.class)); }}));
        ScrollView scroll=new ScrollView(this); list=new LinearLayout(this); list.setOrientation(1);
        scroll.addView(list); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); setContentView(root);
        try { chats=new JSONArray(prefs.getString("saved_chats","[]")); } catch(Exception e){ chats=new JSONArray(); }
        if(chats.length()==0){ TextView empty=ui.label("No chats yet.\nAdd an API key in Settings,\nthen tap the compose button.",14,0xFF808080);
            empty.setGravity(android.view.Gravity.CENTER); empty.setPadding(0,ui.dp(36),0,0); list.addView(empty); return; }
        for(int i=0;i<chats.length();i++){
            final JSONObject chat=chats.optJSONObject(i); if(chat==null)continue;
            TextView row=ui.label(chat.optString("title","Untitled chat"),17,ui.text());
            row.setSingleLine(true); row.setBackgroundColor(ui.card());
            row.setPadding(ui.dp(14),ui.dp(13),ui.dp(14),ui.dp(13));
            row.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                Intent intent=new Intent(ChatHistoryActivity.this,MainActivity.class);
                intent.putExtra("history",chat.optJSONArray("messages").toString());
                intent.putExtra("chat_id",chat.optString("id")); intent.putExtra("chat_title",chat.optString("title","Chat"));
                startActivity(intent); }});
            row.setOnLongClickListener(new View.OnLongClickListener(){ public boolean onLongClick(View v){
                new AlertDialog.Builder(ChatHistoryActivity.this).setTitle("Delete saved chat?")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Delete",new android.content.DialogInterface.OnClickListener(){
                        public void onClick(android.content.DialogInterface d,int w){ removeChat(chat.optString("id")); }}).show();
                return true; }});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=1; list.addView(row,lp);
        }
    }

    private void removeChat(String id){
        JSONArray next=new JSONArray();
        for(int i=0;i<chats.length();i++){
            JSONObject item=chats.optJSONObject(i);
            if(item!=null&&!id.equals(item.optString("id")))next.put(item);
        }
        prefs.edit().putString("saved_chats",next.toString()).commit();
        chats=next;
        buildHome();
    }
}
