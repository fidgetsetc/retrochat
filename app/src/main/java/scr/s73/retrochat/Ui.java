package scr.s73.retrochat;

import android.content.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Colours and widgets mirroring the iOS theme code in main.m. */
class Ui {
    final Context c; final SharedPreferences p;
    Ui(Context c) { this.c = c; p = c.getSharedPreferences("retrochat", 0); }
    int dp(int v) { return (int)(v * c.getResources().getDisplayMetrics().density + .5f); }
    int style() { return p.getInt("style", 0); }
    boolean dark() { return p.getBoolean("dark", "Midnight".equals(p.getString("theme", ""))); }
    int accent() { return 0xFF000000 | p.getInt("accent_color", 0x007AFF); }
    int on() { int v = accent(); return (((v>>16)&255)*299 + ((v>>8)&255)*587 + (v&255)*114)/1000 > 165 ? 0xFF000000 : 0xFFFFFFFF; }
    int bg() { return dark() ? 0xFF18181C : style()==0 ? 0xFFD9DEE6 : style()==2 ? 0xFFEEEEEE : 0xFFFFFFFF; }
    int card() { return dark() ? 0xFF2C2C32 : 0xFFFFFFFF; }
    int text() { return dark() ? 0xFFFFFFFF : 0xFF000000; }
    static int mix(int a, int b, float t) {
        int r = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) r |= (int)(((a>>s)&255)*(1-t) + ((b>>s)&255)*t) << s;
        return r;
    }
    Drawable box(int color, int radius, boolean gloss) {
        GradientDrawable d = gloss
            ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{mix(color,-1,.4f), color, mix(color,0xFF000000,.12f)})
            : new GradientDrawable();
        if (!gloss) d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    TextView label(String s, int size, int color) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t;
    }
    TextView barButton(String s, View.OnClickListener l) {
        boolean flat = style()==1;
        TextView t = label(s, 15, flat ? accent() : on());
        t.setPadding(dp(10), dp(7), dp(10), dp(7)); t.setGravity(Gravity.CENTER); t.setMinWidth(dp(64));
        if (style()==0) t.setBackgroundDrawable(box(mix(accent(),0xFF000000,.2f), 6, true));
        t.setOnClickListener(l); if (s.length()==0) t.setVisibility(View.INVISIBLE);
        return t;
    }
    LinearLayout bar(String title, String left, View.OnClickListener l, String right, View.OnClickListener r) {
        LinearLayout b = new LinearLayout(c); b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(6), dp(6), dp(6), dp(6)); b.setMinimumHeight(dp(48));
        int color = style()==1 ? card() : dark() && style()==0 ? 0xFF2D2D34 : accent();
        b.setBackgroundDrawable(box(color, 0, style()==0));
        b.addView(barButton(left, l));
        TextView t = label(title, 19, style()==1 ? text() : style()==0 && dark() ? -1 : on());
        t.setTypeface(null, 1); t.setGravity(Gravity.CENTER); t.setSingleLine(true);
        b.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        b.addView(barButton(right, r));
        return b;
    }
}
