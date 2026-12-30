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
        refresh();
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
