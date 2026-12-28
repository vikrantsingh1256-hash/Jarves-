package com.jarvis.assistant;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SmsManager;

import java.util.ArrayList;
import java.util.List;

/** SOS (alarm + location SMS + 112 dial pad), emergency contacts. */
public final class Safety {
    private Safety() {}

    private static final String KEY = "emergency_contacts";
    private static final long SEND_DELAY_MS = 10_000L;
    private static final long ALARM_MAX_MS = 60_000L;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Ringtone ringtone;
    private static Runnable pendingSend, stopAlarm;

    public static List<String> contacts(Context c) {
        SharedPreferences p = c.getSharedPreferences(Brain.PREFS, Context.MODE_PRIVATE);
        List<String> out = new ArrayList<>();
        for (String s : p.getString(KEY, "").split(",")) if (!s.trim().isEmpty()) out.add(s.trim());
        return out;
    }

    private static void save(Context c, List<String> l) {
        c.getSharedPreferences(Brain.PREFS, Context.MODE_PRIVATE).edit().putString(KEY, String.join(",", l)).apply();
    }

    public static String addContact(Context c, String number) {
        String n = SafetyParse.normalizeNumber(number);
        if (n == null) return "Number samajh nahi aaya, Sir. Poora 10 digit ka number dobara boliye.";
        List<String> l = contacts(c);
        if (l.contains(n)) return "Ye emergency contact pehle se save hai, Sir.";
        if (l.size() >= 5) return "Maximum 5 emergency contact ho sakte hain, Sir. Pehle purane hata dijiye.";
        l.add(n);
        save(c, l);
        boolean smsOk = c.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
        return "Emergency contact " + SafetyParse.mask(n) + " save ho gaya, Sir."
                + (smsOk ? "" : " SOS SMS ke liye app kholkar SMS aur location ki permission de dijiye.");
    }

    public static String listContacts(Context c) {
        List<String> l = contacts(c);
        if (l.isEmpty()) return "Koi emergency contact save nahi hai, Sir. Boliye: emergency contact add karo, phir number.";
        StringBuilder b = new StringBuilder(l.size() + " emergency contact save hain: ");
        for (int i = 0; i < l.size(); i++) { if (i > 0) b.append(", "); b.append(SafetyParse.mask(l.get(i))); }
        return b.toString();
    }

    public static String clearContacts(Context c) {
        save(c, new ArrayList<>());
        return "Saare emergency contact hata diye, Sir.";
    }

    public static synchronized String startSos(Context ctx) {
        final Context app = ctx.getApplicationContext();
        if (pendingSend != null) return "SOS pehle se chalu hai, Sir. Rokne ke liye cancel SOS boliye.";
        startAlarm(app);
        final List<String> list = contacts(app);
        pendingSend = () -> { pendingSend = null; sendAlerts(app, list); };
        MAIN.postDelayed(pendingSend, SEND_DELAY_MS);
        if (list.isEmpty())
            return "SOS chalu! Alarm baj raha hai aur 10 second mein 112 dial pad khulega. Koi emergency contact save nahi hai. Rokne ke liye cancel SOS boliye.";
        return "SOS chalu! Alarm baj raha hai. 10 second mein " + list.size()
                + " contact ko location ke saath alert jayega aur 112 dial pad khulega. Galti se bola ho to cancel SOS boliye.";
    }

    public static synchronized boolean cancelSos() {
        boolean was = pendingSend != null || ringtone != null;
        if (pendingSend != null) MAIN.removeCallbacks(pendingSend);
        pendingSend = null;
        stopAlarmNow();
        return was;
    }

    private static void startAlarm(Context app) {
        try {
            AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            Ringtone r = RingtoneManager.getRingtone(app, uri);
            r.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            if (Build.VERSION.SDK_INT >= 28) r.setLooping(true);
            r.play();
            ringtone = r;
            stopAlarm = Safety::stopAlarmNow;
            MAIN.postDelayed(stopAlarm, ALARM_MAX_MS);
        } catch (Exception ignored) { }
    }

    private static void stopAlarmNow() {
        try { if (ringtone != null) ringtone.stop(); } catch (Exception ignored) { }
        ringtone = null;
        if (stopAlarm != null) MAIN.removeCallbacks(stopAlarm);
        stopAlarm = null;
    }

    private static String locationLink(Context app) {
        boolean fine = app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) return null;
        try {
            LocationManager lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
            Location best = null;
            for (String p : lm.getProviders(true)) {
                Location l;
                try { l = lm.getLastKnownLocation(p); } catch (SecurityException e) { continue; }
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            return best == null ? null : "https://maps.google.com/?q=" + best.getLatitude() + "," + best.getLongitude();
        } catch (Exception e) {
            return null;
        }
    }

    private static void sendAlerts(Context app, List<String> numbers) {
        String link = locationLink(app);
        String body = "EMERGENCY! Mujhe madad chahiye. "
                + (link != null ? "Meri location: " + link : "Location abhi nahi mil payi.") + " (Jarvis SOS)";
        boolean canSms = app.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
        if (canSms) {
            try {
                SmsManager sms = Build.VERSION.SDK_INT >= 31 ? app.getSystemService(SmsManager.class) : SmsManager.getDefault();
                for (String n : numbers) {
                    try { sms.sendMultipartTextMessage(n, null, sms.divideMessage(body), null, null); } catch (Exception ignored) { }
                }
            } catch (Exception ignored) { }
        } else if (!numbers.isEmpty()) {
            try {
                app.startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + String.join(";", numbers)))
                        .putExtra("sms_body", body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) { }
        }
        try {
            app.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
    }
}
