package scr.s73.retrochat;

import android.content.SharedPreferences;
import java.util.*;

class Providers {
    static String[] order(SharedPreferences p) {
        List<String> all = Arrays.asList(p.getBoolean("free", false) ? new String[]{"Google","OpenRouter"}
            : new String[]{"Google","OpenRouter","OpenAI","Anthropic","Groq","Mistral","Custom"});
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        for (String line : p.getString("provider_order", "").split("\n")) if (all.contains(line.trim())) out.add(line.trim());
        out.addAll(all);
        return out.toArray(new String[0]);
    }
    static String model(SharedPreferences p, String name) {
        boolean free = p.getBoolean("free", false);
        if (name.equals("Google")) return free ? "gemini-3-flash-preview" : p.getString("model_Google", "gemini-3.8-flash").trim();
        if (name.equals("OpenRouter")) return free ? "openrouter/free" : p.getString("model_OpenRouter", "openrouter/auto").trim();
        return p.getString("model_" + name, "").trim();
    }
    static String url(SharedPreferences p, String name) {
        if (name.equals("Google")) return "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
        if (name.equals("OpenRouter")) return "https://openrouter.ai/api/v1/chat/completions";
        if (name.equals("OpenAI")) return "https://api.openai.com/v1/chat/completions";
        if (name.equals("Anthropic")) return "https://api.anthropic.com/v1/chat/completions";
        if (name.equals("Groq")) return "https://api.groq.com/openai/v1/chat/completions";
        if (name.equals("Mistral")) return "https://api.mistral.ai/v1/chat/completions";
        return p.getString("endpoint_Custom", "").trim();
    }
    /** {provider, key} pairs in retry order. */
    static List<String[]> tries(SharedPreferences p) {
        List<String[]> out = new ArrayList<String[]>();
        for (String name : order(p)) for (String k : p.getString("key_" + name, "").split("\\s+"))
            if (k.length()>0 && model(p,name).length()>0 && url(p,name).length()>0) out.add(new String[]{name,k});
        return out;
    }
}
