package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

public class SettingsActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout form;
    private EditText endpoint, model, key, system, temperature, topP, maxTokens, frequency, presence;
    private EditText organization, referer, appTitle, headers, connectTimeout, readTimeout;
    private Spinner provider, theme;
    private final String[] providers={"OpenAI","Google","OpenRouter","Groq","Mistral","Custom"};
    private final String[] themes={"Blue","Midnight","Purple","Green","Sunset","Rose","Slate"};

    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("retrochat",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);
        form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(18,12,18,20);
        form.setBackgroundColor(Color.rgb(246,246,249));
        scroll.addView(form);
        TextView heading=new TextView(this);
        heading.setText("RetroChat Settings");
        heading.setTextSize(23);
        heading.setTextColor(Color.rgb(30,30,35));
        heading.setPadding(0,4,0,12);
        form.addView(heading);

        provider=spinner("API provider",providers,prefs.getString("provider","OpenAI"));
        theme=spinner("Appearance theme",themes,prefs.getString("theme","Blue"));
        endpoint=field("API endpoint URL","endpoint","https://api.openai.com/v1/chat/completions",17);
        model=field("Model identifier","model","gpt-4o-mini",1);
        key=field("API key / token","key","",129);
        system=field("System instructions","system","",131073);
        temperature=field("Temperature (optional)","temperature","",8193);
        topP=field("Top P (optional)","top_p","",8193);
        maxTokens=field("Maximum output tokens (optional)","max_tokens","",2);
        frequency=field("Frequency penalty (optional)","frequency_penalty","",8193);
        presence=field("Presence penalty (optional)","presence_penalty","",8193);
        organization=field("OpenAI organization header","organization","",1);
        referer=field("HTTP-Referer (OpenRouter)","http_referer","",17);
        appTitle=field("X-Title (OpenRouter)","app_title","RetroChat",1);
        headers=field("Additional HTTP headers (Name: value, one per line)","headers","",131073);
        connectTimeout=field("Connection timeout (milliseconds)","connect_timeout","20000",2);
        readTimeout=field("Response timeout (milliseconds)","read_timeout","60000",2);

        provider.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> a){}
            public void onItemSelected(AdapterView<?> a,View v,int position,long id){
                String p=providers[position];
                endpoint.setText(prefs.getString("endpoint_"+p,defaultEndpoint(p)));
                model.setText(prefs.getString("model_"+p,"gpt-4o-mini"));
                key.setText(prefs.getString("key_"+p,""));
            }
        });

        Button save=new Button(this);
        save.setText("Save settings");
        save.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ save(); }});
        form.addView(save);
        TextView note=new TextView(this);
        note.setText("API keys are stored in ordinary app preferences and are not encrypted. Provider presets use the OpenAI Chat Completions request format; native provider-specific APIs are not included yet.");
        note.setTextSize(12);
        note.setTextColor(Color.GRAY);
        note.setPadding(4,12,4,4);
        form.addView(note);
        setContentView(scroll);
    }

    private String defaultEndpoint(String p){
        if("Google".equals(p))return "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
        if("OpenRouter".equals(p))return "https://openrouter.ai/api/v1/chat/completions";
        if("Groq".equals(p))return "https://api.groq.com/openai/v1/chat/completions";
        if("Mistral".equals(p))return "https://api.mistral.ai/v1/chat/completions";
        if("Custom".equals(p))return "";
        return "https://api.openai.com/v1/chat/completions";
    }

    private Spinner spinner(String label,String[] values,String selected){
        caption(label);
        Spinner s=new Spinner(this);
        s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values));
        ((ArrayAdapter)s.getAdapter()).setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        for(int i=0;i<values.length;i++)if(values[i].equals(selected))s.setSelection(i);
        form.addView(s);
        return s;
    }

    private void caption(String label){
        TextView t=new TextView(this);
        t.setText(label);
        t.setTextColor(Color.rgb(70,70,78));
        t.setTextSize(13);
        t.setPadding(2,10,2,1);
        form.addView(t);
    }

    private EditText field(String label,String name,String fallback,int input){
        caption(label);
        EditText e=new EditText(this);
        e.setSingleLine(input!=131073);
        e.setText(prefs.getString(name,fallback));
        e.setInputType(input);
        e.setTextSize(15);
        form.addView(e,new LinearLayout.LayoutParams(-1,-2));
        return e;
    }

    private void save(){
        String p=providers[provider.getSelectedItemPosition()];
        SharedPreferences.Editor e=prefs.edit();
        e.putString("provider",p).putString("theme",themes[theme.getSelectedItemPosition()])
            .putString("endpoint_"+p,endpoint.getText().toString().trim())
            .putString("model_"+p,model.getText().toString().trim())
            .putString("key_"+p,key.getText().toString().trim())
            .putString("endpoint",endpoint.getText().toString().trim())
            .putString("model",model.getText().toString().trim())
            .putString("key",key.getText().toString().trim())
            .putString("system",system.getText().toString())
            .putString("temperature",temperature.getText().toString().trim())
            .putString("top_p",topP.getText().toString().trim())
            .putString("max_tokens",maxTokens.getText().toString().trim())
            .putString("frequency_penalty",frequency.getText().toString().trim())
            .putString("presence_penalty",presence.getText().toString().trim())
            .putString("organization",organization.getText().toString().trim())
            .putString("http_referer",referer.getText().toString().trim())
            .putString("app_title",appTitle.getText().toString().trim())
            .putString("headers",headers.getText().toString())
            .putString("connect_timeout",connectTimeout.getText().toString().trim())
            .putString("read_timeout",readTimeout.getText().toString().trim());
        e.commit();
        Toast.makeText(this,"Settings saved",Toast.LENGTH_SHORT).show();
        finish();
    }
}
