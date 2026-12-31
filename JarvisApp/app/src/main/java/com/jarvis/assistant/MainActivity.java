package com.jarvis.assistant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Jarvis ki screen: chalu/band button, permissions, Gemini key, aur baatchit. */
public class MainActivity extends Activity implements LogBus.Listener {

    private static final int BG = Color.parseColor("#060D14"), PANEL = Color.parseColor("#0C1824"),
            LINE = Color.parseColor("#17324A"), FG = Color.parseColor("#D7ECF7"),
            MUTED = Color.parseColor("#7F9DB3"), ICE = Color.parseColor("#5FD4FF"), OK = Color.parseColor("#4FE3A1");

    private TextView status, chat;
    private ScrollView chatScroll;
    private Button toggle, overlayBtn;
    private EditText input;
    private SharedPreferences prefs;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences(Brain.PREFS, MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(16), dp(16), dp(12));

        TextView title = text("J.A.R.V.I.S", 28, ICE);
        title.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        title.setLetterSpacing(0.25f);
        root.addView(title);
        status = text("", 14, MUTED);
        root.addView(status);

        toggle = button("", true);
        toggle.setOnClickListener(v -> toggleService());
        root.addView(toggle, lp(-1, dp(64), 12));

        Button talk = button("🎤  Bolo (abhi suno)", false);
        talk.setOnClickListener(v -> {
            if (!hasMic()) { askPermissions(); toast("Pehle mic ki permission dijiye"); return; }
            startForegroundService(new Intent(this, JarvisService.class).setAction(JarvisService.ACTION_LISTEN));
            status.postDelayed(this::refresh, 500);
        });
        root.addView(talk, lp(-1, dp(56), 8));

        CheckBox nameMode = new CheckBox(this);
        nameMode.setText("\"Jarvis\" naam sunkar jaago (mic chupchaap sunta rahega, bina beep). Band karoge to mic sirf Bolo dabane par khulega.");
        nameMode.setTextColor(FG);
        nameMode.setChecked(prefs.getBoolean("name_mode", true));
        nameMode.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean("name_mode", on).apply();
            if (JarvisService.running)
                startForegroundService(new Intent(this, JarvisService.class).setAction(JarvisService.ACTION_MODE));
            toast(on ? "Ab \"Jarvis\" bolkar bulaiye" : "Mic band. Notification ya app me Bolo dabaiye");
        });
        root.addView(nameMode, lp(-1, -2, 8));

        overlayBtn = button("1. Apps kholne ki permission do", false);
        overlayBtn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()))));
        root.addView(overlayBtn, lp(-1, -2, 8));

        Button settingsBtn = button("⚙  Settings (features chalu / band)", false);
        settingsBtn.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        root.addView(settingsBtn, lp(-1, -2, 8));

        Button battery = button("2. Battery saver se bachao (background ke liye)", false);
        battery.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { toast("Settings > Apps > Jarvis > Battery > Unrestricted chuniye"); }
        });
        root.addView(battery, lp(-1, -2, 8));

        // Gemini key (online jawab ke liye)
        LinearLayout keyRow = new LinearLayout(this);
        EditText key = field("Gemini API key (online jawab ke liye)");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(prefs.getString("key", ""));
        Button saveKey = button("Save", false);
        saveKey.setOnClickListener(v -> {
            prefs.edit().putString("key", key.getText().toString().replaceAll("[\\s\"\']", "")).apply();
            toast("Key save ho gayi");
        });
        keyRow.addView(key, new LinearLayout.LayoutParams(0, -2, 1));
        keyRow.addView(saveKey, new LinearLayout.LayoutParams(-2, -2));
        root.addView(keyRow, lp(-1, -2, 8));

        CheckBox offline = new CheckBox(this);
        offline.setText("Awaaz phone par hi pehchano (offline, zyada private)");
        offline.setTextColor(MUTED);
        offline.setChecked(prefs.getBoolean("offline_voice", false));
        offline.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean("offline_voice", on).apply();
            toast(on ? "Jarvis band karke dobara chalu kijiye. Google app me Hindi/English offline pack download hona chahiye."
                     : "Jarvis band karke dobara chalu kijiye.");
        });
        root.addView(offline, lp(-1, -2, 4));

        // Baatchit
        chat = text("", 15, FG);
        chat.setLineSpacing(dp(3), 1f);
        chatScroll = new ScrollView(this);
        chatScroll.setBackground(round(PANEL, LINE));
        chatScroll.setPadding(dp(12), dp(10), dp(12), dp(10));
        chatScroll.addView(chat);
        root.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        ((LinearLayout.LayoutParams) chatScroll.getLayoutParams()).topMargin = dp(10);

        LinearLayout sendRow = new LinearLayout(this);
        input = field("Likhkar poochho…");
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setSingleLine(true);
        input.setOnEditorActionListener((v, a, e) -> { send(); return true; });
        Button send = button("Bhejo", true);
        send.setOnClickListener(v -> send());
        sendRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        sendRow.addView(send, new LinearLayout.LayoutParams(-2, -2));
        root.addView(sendRow, lp(-1, -2, 10));

        setContentView(root);
        askPermissions();
    }

    @Override protected void onResume() {
        super.onResume();
        LogBus.setListener(this);
        StringBuilder b = new StringBuilder();
        for (String[] l : LogBus.lines()) b.append(format(l[0], l[1]));
        chat.setText(b.length() == 0 ? "Jarvis: Namaste Sir. \"Jarvis chalu karo\" dabaiye. Phir \"Jarvis\" boliye, ya \"Bolo\" dabaiye.\n" : b.toString());
        scrollDown();
        refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        LogBus.setListener(null);
    }

    @Override public void onLine(String who, String text) {
        chat.append(format(who, text));
        scrollDown();
    }

    @Override public void onState(String state) { refresh(); }

    private void refresh() {
        boolean on = JarvisService.running;
        status.setText(on ? "● " + LogBus.state() : "○ Band hai");
        status.setTextColor(on ? OK : MUTED);
        toggle.setText(on ? "Jarvis ko band karo" : "Jarvis chalu karo");
        boolean overlay = Settings.canDrawOverlays(this);
        overlayBtn.setText(overlay ? "✓ Apps kholne ki permission mil gayi" : "1. Apps kholne ki permission do");
        overlayBtn.setEnabled(!overlay);
    }

    private void toggleService() {
        Intent svc = new Intent(this, JarvisService.class);
        if (JarvisService.running) {
            stopService(svc);
            JarvisService.running = false;
            refresh();
            return;
        }
        if (!hasMic()) { askPermissions(); toast("Pehle mic ki permission dijiye"); return; }
        startForegroundService(svc);
        status.postDelayed(this::refresh, 500);
    }

    private void send() {
        String q = input.getText().toString().trim();
        if (q.isEmpty()) return;
        if (!hasMic()) { askPermissions(); toast("Pehle mic ki permission dijiye"); return; }
        input.setText("");
        startForegroundService(new Intent(this, JarvisService.class).putExtra(JarvisService.EXTRA_CMD, q));
        status.postDelayed(this::refresh, 500);
    }

    private boolean hasMic() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPermissions() {
        List<String> need = new ArrayList<>();
        if (!hasMic()) need.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            need.add("android.permission.POST_NOTIFICATIONS");
        // Call, contacts, SOS (SMS + location) ke liye
        String[] extra = {Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, Manifest.permission.SEND_SMS,
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG};
        for (String perm : extra)
            if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) need.add(perm);
        String audio = Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_AUDIO" : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(audio) != PackageManager.PERMISSION_GRANTED) need.add(audio);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    // ---------------- chhote helpers ----------------
    private String format(String who, String text) {
        return ("you".equals(who) ? "Aap: " : "Jarvis: ") + text + "\n\n";
    }

    private void scrollDown() { chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN)); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private Button button(String s, boolean primary) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(primary ? 17 : 14);
        b.setTextColor(primary ? BG : FG);
        b.setBackground(primary ? round(ICE, ICE) : round(PANEL, LINE));
        b.setPadding(dp(14), dp(10), dp(14), dp(10));
        return b;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(FG);
        e.setBackground(round(PANEL, LINE));
        e.setPadding(dp(12), dp(12), dp(12), dp(12));
        e.setGravity(Gravity.CENTER_VERTICAL);
        return e;
    }

    private GradientDrawable round(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(1), stroke);
        g.setCornerRadius(dp(12));
        return g;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(topDp);
        return p;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
