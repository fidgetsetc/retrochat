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
    }

    protected void onResume(){ super.onResume(); if(prefs!=null) buildHome(); }

    private int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }

    private void buildHome(){
        ScrollView scroll=new ScrollView(this);
        list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16),dp(12),dp(16),dp(20)); scroll.addView(list); setContentView(scroll);
        TextView heading=new TextView(this); heading.setText("RetroChat");
        heading.setTextSize(27); heading.setTypeface(null,1); heading.setTextColor(Color.BLACK);
        heading.setPadding(dp(3),dp(8),dp(3),dp(14)); list.addView(heading);
        LinearLayout actions=new LinearLayout(this);
        Button compose=new Button(this); compose.setText("New chat");
        compose.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            startActivity(new Intent(ChatHistoryActivity.this,MainActivity.class));
        }}); actions.addView(compose,new LinearLayout.LayoutParams(0,-2,1));
        Button settings=new Button(this); settings.setText("Settings");
        settings.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            startActivity(new Intent(ChatHistoryActivity.this,SettingsActivity.class));
        }}); actions.addView(settings,new LinearLayout.LayoutParams(0,-2,1));
        list.addView(actions);
        TextView label=new TextView(this); label.setText("Recent chats"); label.setTextSize(13);
        label.setTypeface(null,1); label.setTextColor(Color.DKGRAY); label.setPadding(dp(4),dp(20),0,dp(8)); list.addView(label);
        try { chats=new JSONArray(prefs.getString("saved_chats","[]")); } catch(Exception e){ chats=new JSONArray(); }
        if(chats.length()==0){ TextView empty=new TextView(this); empty.setText("No chats yet. Start a conversation and it will appear here.");
            empty.setTextSize(15); empty.setTextColor(Color.DKGRAY); empty.setPadding(dp(4),dp(8),dp(4),dp(8)); list.addView(empty); return; }
        for(int i=0;i<chats.length();i++){
            final JSONObject chat=chats.optJSONObject(i); if(chat==null)continue;
            final String id=chat.optString("id");
            LinearLayout row=new LinearLayout(this); row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8),dp(7),dp(4),dp(7));
            TextView name=new TextView(this); name.setText(chat.optString("title","Untitled chat"));
            name.setTextSize(16); name.setTextColor(Color.BLACK);
            row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            Button open=new Button(this); open.setText("Open");
            open.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                Intent intent=new Intent(ChatHistoryActivity.this,MainActivity.class);
                intent.putExtra("history",chat.optJSONArray("messages").toString());
                intent.putExtra("chat_id",id); intent.putExtra("chat_title",chat.optString("title","Chat"));
                startActivity(intent);
            }}); row.addView(open);
            Button delete=new Button(this); delete.setText("×");
            delete.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                new AlertDialog.Builder(ChatHistoryActivity.this).setTitle("Delete saved chat?")
                    .setMessage(chat.optString("title","Untitled chat"))
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Delete",new android.content.DialogInterface.OnClickListener(){
                        public void onClick(android.content.DialogInterface d,int w){ removeChat(id); buildHome(); }
                    }).show();
            }}); row.addView(delete); list.addView(row);
            View divider=new View(this); divider.setBackgroundColor(Color.LTGRAY);
            list.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        }
    }

    private void refresh(){
        list.removeAllViews();
        try { chats=new JSONArray(prefs.getString("saved_chats","[]")); }
        catch(Exception e){ chats=new JSONArray(); }
        TextView heading=new TextView(this);
        heading.setText("Saved conversations");
        heading.setTextSize(22);
        heading.setTextColor(Color.BLACK);
        heading.setPadding(4,8,4,14);
        list.addView(heading);
        if(chats.length()==0){
            TextView empty=new TextView(this);
            empty.setText("No saved chats yet. Conversations are saved automatically as you use RetroChat.");
            empty.setTextSize(15);
            empty.setTextColor(Color.DKGRAY);
            list.addView(empty);
            return;
        }
        for(int i=0;i<chats.length();i++){
            final JSONObject chat=chats.optJSONObject(i);
            if(chat==null)continue;
            final String id=chat.optString("id");
            LinearLayout row=new LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(4,5,4,5);
            TextView name=new TextView(this);
            name.setText(chat.optString("title","Untitled chat"));
            name.setTextSize(16);
            name.setTextColor(Color.BLACK);
            row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            Button open=new Button(this);
            open.setText("Open");
            open.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                Intent result=new Intent();
                result.putExtra("history",chat.optJSONArray("messages").toString());
                result.putExtra("chat_id",id);
                result.putExtra("chat_title",chat.optString("title","Chat"));
                setResult(RESULT_OK,result);
                finish();
            }});
            row.addView(open);
            Button delete=new Button(this);
            delete.setText("Delete");
            delete.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                new AlertDialog.Builder(ChatHistoryActivity.this).setTitle("Delete saved chat?")
                    .setMessage(chat.optString("title","Untitled chat"))
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Delete",new android.content.DialogInterface.OnClickListener(){
                        public void onClick(android.content.DialogInterface d,int w){ removeChat(id); }
                    }).show();
            }});
            row.addView(delete);
            list.addView(row);
            View divider=new View(this);
            divider.setBackgroundColor(Color.LTGRAY);
            list.addView(divider,new LinearLayout.LayoutParams(-1,1));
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
        refresh();
    }
}
