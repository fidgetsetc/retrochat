package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class SettingsActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout page;
    private final String[] providers = {"Google","OpenRouter","OpenAI","Groq","Mistral","Custom"};
    private final String[] themes = {"Blue","Midnight","Purple","Green","Sunset","Rose","Slate"};
    private String activeProvider;

    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("retrochat", MODE_PRIVATE);
        activeProvider = prefs.getString("provider", "OpenAI");
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(8), dp(16), dp(24));
        page.setBackgroundColor(Color.rgb(242,243,247));
        scroll.addView(page);
        setContentView(scroll);
        render();
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void section(String title) {
        TextView label = new TextView(this);
        label.setText(title.toUpperCase());
        label.setTextSize(12);
        label.setTextColor(Color.rgb(100,105,115));
        label.setTypeface(null, 1);
        label.setPadding(dp(4), dp(18), dp(4), dp(7));
        page.addView(label);
    }

    private void row(String title, String detail, View.OnClickListener click) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(13), dp(10), dp(13), dp(10));
        item.setBackgroundColor(Color.WHITE);
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextSize(16);
        name.setTextColor(Color.rgb(30,32,38));
        item.addView(name);
        if (detail != null && detail.length() > 0) {
            TextView sub = new TextView(this);
            sub.setText(detail);
            sub.setTextSize(12);
            sub.setTextColor(Color.rgb(115,118,126));
            sub.setPadding(0, dp(3), 0, 0);
            item.addView(sub);
        }
        item.setOnClickListener(click);
        page.addView(item, new LinearLayout.LayoutParams(-1, -2));
        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(224,226,231));
        page.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private String defaultEndpoint(String p) {
        if ("Google".equals(p)) return "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
        if ("OpenRouter".equals(p)) return "https://openrouter.ai/api/v1/chat/completions";
        if ("Groq".equals(p)) return "https://api.groq.com/openai/v1/chat/completions";
        if ("Mistral".equals(p)) return "https://api.mistral.ai/v1/chat/completions";
        if ("Custom".equals(p)) return "";
        return "https://api.openai.com/v1/chat/completions";
    }

    private String model(String p) {
        String value = prefs.getString("model_" + p, "");
        if (value.length() == 0 && p.equals(activeProvider)) value = prefs.getString("model", "");
        return value.length() == 0 ? "gpt-4o-mini" : value;
    }

    private String keys(String p) {
        String value = prefs.getString("key_" + p, "");
        if (value.length() == 0 && p.equals(activeProvider)) value = prefs.getString("key", "");
        return value;
    }

    private String keySummary(String p) {
        String value = keys(p).trim();
        if (value.length() == 0) return "No API keys added";
        String[] lines = value.split("\\r?\\n");
        int count = 0;
        for (int i=0;i<lines.length;i++) if (lines[i].trim().length()>0) count++;
        return count + (count == 1 ? " key configured" : " keys configured");
    }

    private void render() {
        page.removeAllViews();
        TextView heading = new TextView(this);
        heading.setText("Settings");
        heading.setTextSize(26);
        heading.setTypeface(null, 1);
        heading.setTextColor(Color.rgb(28,30,36));
        heading.setPadding(dp(3), dp(5), 0, dp(8));
        page.addView(heading);

        section("General");
        row("API provider", activeProvider, new View.OnClickListener() {
            public void onClick(View v) { chooseProvider(); }
        });
        row("Theme", prefs.getString("theme","Blue"), new View.OnClickListener() {
            public void onClick(View v) { chooseTheme(); }
        });
        row("Accent colour", accentSummary(), new View.OnClickListener() {
            public void onClick(View v) { editAccent(); }
        });

        section("API keys");
        for (int i=0;i<providers.length;i++) {
            final String p = providers[i];
            row(p + " API keys", keySummary(p) + " · first line tried first; reorder lines to change order", new View.OnClickListener() {
                public void onClick(View v) {
                    editText("API keys · " + p, keys(p), true, new SaveValue() {
                        public void save(String value) {
                            prefs.edit().putString("key_" + p, value).commit();
                            if (p.equals(activeProvider)) prefs.edit().putString("key",value).commit();
                            render();
                        }
                    });
                }
            });
        }

        section("Models");
        for (int i=0;i<providers.length;i++) {
            final String p = providers[i];
            row(p + " model", model(p), new View.OnClickListener() {
                public void onClick(View v) {
                    editText(p + " model", model(p), false, new SaveValue() {
                        public void save(String value) {
                            prefs.edit().putString("model_" + p,value).commit();
                            if (p.equals(activeProvider)) prefs.edit().putString("model",value).commit();
                            render();
                        }
                    });
                }
            });
        }
        row("Custom endpoint URL", prefs.getString("endpoint_Custom",""), new View.OnClickListener() {
            public void onClick(View v) {
                editText("Custom endpoint URL", prefs.getString("endpoint_Custom",""), false, new SaveValue() {
                    public void save(String value) {
                        prefs.edit().putString("endpoint_Custom",value.trim()).commit();
                        if ("Custom".equals(activeProvider)) prefs.edit().putString("endpoint",value.trim()).commit();
                        render();
                    }
                });
            }
        });

        section("Personalization");
        String instructions = prefs.getString("system","");
        row("Custom instructions", instructions.length()==0 ? "Not set" : "Configured", new View.OnClickListener() {
            public void onClick(View v) {
                editText("Custom instructions", prefs.getString("system",""), true, new SaveValue() {
                    public void save(String value) {
                        prefs.edit().putString("system",value).commit();
                        render();
                    }
                });
            }
        });

        TextView footer = new TextView(this);
        footer.setText("API keys are stored in ordinary app preferences and are not encrypted. Requests use the OpenAI Chat Completions format; provider-specific APIs are not implemented.");
        footer.setTextSize(12);
        footer.setTextColor(Color.rgb(110,113,121));
        footer.setPadding(dp(5), dp(18), dp(5), dp(8));
        page.addView(footer);
    }

    private String accentSummary() {
        int value = prefs.getInt("accent_color", -1);
        if (value == -1) return "Theme default";
        return String.format("#%06X", value & 0xFFFFFF);
    }

    private void chooseProvider() {
        new AlertDialog.Builder(this).setTitle("API provider")
            .setSingleChoiceItems(providers, indexOf(providers,activeProvider), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    activeProvider = providers[which];
                    prefs.edit().putString("provider",activeProvider)
                        .putString("endpoint",prefs.getString("endpoint_"+activeProvider,defaultEndpoint(activeProvider)))
                        .putString("model",model(activeProvider))
                        .putString("key",keys(activeProvider)).commit();
                    dialog.dismiss();
                    render();
                }
            }).setNegativeButton("Cancel",null).show();
    }

    private int indexOf(String[] values, String target) {
        for (int i=0;i<values.length;i++) if (values[i].equals(target)) return i;
        return 0;
    }

    private void chooseTheme() {
        new AlertDialog.Builder(this).setTitle("Theme")
            .setSingleChoiceItems(themes,indexOf(themes,prefs.getString("theme","Blue")),new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    prefs.edit().putString("theme",themes[which]).commit();
                    dialog.dismiss();
                    render();
                }
            }).setNegativeButton("Cancel",null).show();
    }

    private void editAccent() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("#007AFF");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        int current = prefs.getInt("accent_color",-1);
        if (current != -1) input.setText(String.format("#%06X",current & 0xFFFFFF));
        new AlertDialog.Builder(this).setTitle("Accent colour (hex)")
            .setView(input)
            .setPositiveButton("Save",new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    String value=input.getText().toString().trim().replace("#","");
                    try {
                        int color = (int)Long.parseLong(value,16);
                        if (value.length()!=6) throw new NumberFormatException();
                        prefs.edit().putInt("accent_color",color).commit();
                    } catch(Exception e) {
                        Toast.makeText(SettingsActivity.this,"Enter a six-digit hex colour.",Toast.LENGTH_SHORT).show();
                    }
                    render();
                }
            })
            .setNeutralButton("Use theme default",new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    prefs.edit().remove("accent_color").commit();
                    render();
                }
            }).setNegativeButton("Cancel",null).show();
    }

    private interface SaveValue { void save(String value); }

    private void editText(String title, String initial, boolean multiline, final SaveValue callback) {
        final EditText input = new EditText(this);
        input.setText(initial);
        input.setTextSize(15);
        input.setGravity(Gravity.TOP | Gravity.LEFT);
        input.setSingleLine(!multiline);
        input.setInputType(multiline ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | (title.startsWith("API keys") ? InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS : InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)) : InputType.TYPE_CLASS_TEXT);
        if (multiline) input.setMinLines(4);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
            .setPositiveButton("Save",new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    callback.save(input.getText().toString());
                }
            })
            .setNegativeButton("Cancel",null).show();
    }
}
