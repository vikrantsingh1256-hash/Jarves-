package com.jarvis.assistant;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Har feature ko chalu / band karne ki screen. */
public class SettingsActivity extends Activity {
    private static final int BG = Color.parseColor("#0B1220"), FG = Color.parseColor("#E6F1FF"), ICE = Color.parseColor("#7FDBFF"),
            MUTED = Color.parseColor("#8FA3BF"), PANEL = Color.parseColor("#121C2E"), LINE = Color.parseColor("#22324D");
    private SharedPreferences prefs;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(Brain.PREFS, MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = text("Settings", 26, ICE, true);
        root.addView(title);
        root.addView(text("Jo feature chahiye use chalu rakhiye, baaki band kar dijiye. Band feature ka command bolne par Jarvis bata deta hai ki wo band hai.", 13, MUTED, false));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        list.addView(header("Kaam ke features"));
        for (Features.F f : Features.ALL) list.addView(row(f.title, f.desc, Features.on(prefs, f.key), (v, on) -> prefs.edit().putBoolean(f.key, on).apply()));

        list.addView(header("Sunna aur bolna"));
        list.addView(row("Call aane par naam bolna", "Kaun call kar raha hai ye bolkar batata hai (Contacts aur Phone permission chahiye)",
                prefs.getBoolean("call_announce", true), (v, on) -> prefs.edit().putBoolean("call_announce", on).apply()));
        list.addView(row("Naya notification apne aap bolna", "Notifications padhne ki ijazat deni hogi. Shuru me band rehta hai",
                prefs.getBoolean("notif_speak", false), (v, on) -> prefs.edit().putBoolean("notif_speak", on).apply()));
        list.addView(row("Sirf meri awaaz par jaagna", "Pehle bolo: \"meri awaaz sikho\". Uske baad hi chalu hota hai",
                prefs.getBoolean("voice_lock", false), (Switch) null));

        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        Button close = new Button(this);
        close.setText("Theek hai");
        close.setAllCaps(false);
        close.setTextColor(BG);
        close.setBackground(round(ICE, ICE));
        close.setOnClickListener(v -> finish());
        root.addView(close, new LinearLayout.LayoutParams(-1, dp(52)));
        setContentView(root);
    }

    private LinearLayout row(String title, String desc, boolean checked, CompoundButton.OnCheckedChangeListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(round(PANEL, LINE));
        r.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(text(title, 15, FG, false));
        t.addView(text(desc, 12, MUTED, false));
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        if (l != null) sw.setOnCheckedChangeListener(l);
        r.addView(sw);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        r.setLayoutParams(p);
        return r;
    }

    /** Awaaz lock ke liye: pehle awaaz sikhaani padti hai, isliye chalu karne se pehle jaanch. */
    private LinearLayout row(String title, String desc, boolean checked, Switch ignored) {
        return row(title, desc, checked, (CompoundButton.OnCheckedChangeListener) (v, on) -> {
            if (on && SpeakerAuth.decode(prefs.getString("voice_profile", "")) == null) {
                v.setChecked(false);
                Toast.makeText(this, "Pehle Jarvis se boliye: meri awaaz sikho", Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putBoolean("voice_lock", on).apply();
        });
    }

    private TextView header(String s) {
        TextView h = text(s, 13, ICE, true);
        h.setPadding(0, dp(16), 0, 0);
        return h;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable round(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(1), stroke);
        g.setCornerRadius(dp(12));
        return g;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
