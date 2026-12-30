package com.jarvis.assistant;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/** PhoneParse ke commands ko asli phone par chalata hai. Message bhejna user ke haath me rehta hai (WhatsApp me Send dabana). */
final class PhoneCtl {
    private PhoneCtl() {}

    private static Intent newTask(Intent i) { return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }

    static Brain.Reply run(Context ctx, SharedPreferences prefs, PhoneParse.Cmd c) {
        switch (c.kind) {
            case ALARM: {
                Intent i = newTask(new Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, c.hour).putExtra(AlarmClock.EXTRA_MINUTES, c.minute)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true));
                String t = String.format(java.util.Locale.ENGLISH, "%d:%02d", c.hour % 12 == 0 ? 12 : c.hour % 12, c.minute) + (c.hour >= 12 ? " PM" : " AM");
                return new Brain.Reply("Alarm " + t + " ke liye laga raha hoon, Sir.", i);
            }
            case TIMER: {
                Intent i = newTask(new Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, c.seconds).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
                if (!c.text.isEmpty()) i.putExtra(AlarmClock.EXTRA_MESSAGE, c.text);
                String when = c.seconds >= 3600 ? (c.seconds / 3600) + " ghante" : c.seconds >= 60 ? (c.seconds / 60) + " minute" : c.seconds + " second";
                return new Brain.Reply(when + (c.text.isEmpty() ? " ka timer laga diya, Sir." : " baad yaad dilaunga: " + c.text + "."), i);
            }
            case BRIGHT_UP:
            case BRIGHT_DOWN: {
                if (!Settings.System.canWrite(ctx)) {
                    Intent i = newTask(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.getPackageName())));
                    return new Brain.Reply("Brightness badalne ke liye settings me Jarvis ko ijazat dijiye, Sir.", i);
                }
                try {
                    int cur = Settings.System.getInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
                    int next = Math.max(10, Math.min(255, cur + (c.kind == PhoneParse.Kind.BRIGHT_UP ? 70 : -70)));
                    Settings.System.putInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                    Settings.System.putInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, next);
                    return new Brain.Reply(c.kind == PhoneParse.Kind.BRIGHT_UP ? "Brightness badha di." : "Brightness kam kar di.");
                } catch (Exception e) {
                    return new Brain.Reply("Brightness nahi badal payi, Sir.");
                }
            }
            case WIFI: {
                Intent i = Build.VERSION.SDK_INT >= 29 ? new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) : new Intent(Settings.ACTION_WIFI_SETTINGS);
                return new Brain.Reply("WiFi ka panel khol raha hoon, Sir. Naye Android me app seedha WiFi on/off nahi kar sakti.", newTask(i));
            }
            case BLUETOOTH:
                return new Brain.Reply("Bluetooth ki settings khol raha hoon, Sir.", newTask(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
            case SOUND_SILENT:
            case SOUND_VIBRATE:
            case SOUND_NORMAL: {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                int mode = c.kind == PhoneParse.Kind.SOUND_SILENT ? AudioManager.RINGER_MODE_SILENT
                        : c.kind == PhoneParse.Kind.SOUND_VIBRATE ? AudioManager.RINGER_MODE_VIBRATE : AudioManager.RINGER_MODE_NORMAL;
                try {
                    am.setRingerMode(mode);
                    return new Brain.Reply(mode == AudioManager.RINGER_MODE_SILENT ? "Phone silent kar diya." : mode == AudioManager.RINGER_MODE_VIBRATE ? "Vibrate mode on kar diya." : "Phone ki ghanti chalu kar di.");
                } catch (SecurityException e) {
                    return new Brain.Reply("Silent ke liye settings me Do Not Disturb ki ijazat dijiye, Sir.",
                            newTask(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
                }
            }
            case WHATSAPP: {
                List<Calls.Contact> found = new ArrayList<>();
                String num = CallParse.extractNumber(c.name);
                String label = c.name;
                if (num != null) {
                    found.add(new Calls.Contact(c.name, num));
                } else if (Calls.hasContactsPermission(ctx)) {
                    found = Calls.find(ctx, c.name);
                } else {
                    return new Brain.Reply("Contact dhundhne ke liye Contacts ki permission dijiye, Sir.");
                }
                if (found.isEmpty()) return new Brain.Reply(c.name + " naam ka contact nahi mila, Sir.");
                String digits = found.get(0).number.replaceAll("[^0-9+]", "");
                if (!digits.startsWith("+")) digits = digits.length() == 10 ? "+91" + digits : "+" + digits;
                Uri u = Uri.parse("https://wa.me/" + digits.replace("+", "") + (c.text.isEmpty() ? "" : "?text=" + Uri.encode(c.text)));
                Intent i = newTask(new Intent(Intent.ACTION_VIEW, u).setPackage("com.whatsapp"));
                if (i.resolveActivity(ctx.getPackageManager()) == null) i.setPackage(null);
                return new Brain.Reply("WhatsApp par " + found.get(0).name + " ka chat khol diya" + (c.text.isEmpty() ? "" : ", message likh diya") + ". Bhejne ke liye aap Send dabaiye, Sir.", i);
            }
            case TASK_ADD: {
                List<String> t = tasks(prefs);
                t.add(c.text);
                save(prefs, t);
                return new Brain.Reply("Task jod diya: " + c.text + ". Ab " + t.size() + " task baaki hain.");
            }
            case TASK_LIST: {
                List<String> t = tasks(prefs);
                if (t.isEmpty()) return new Brain.Reply("Koi task baaki nahi hai, Sir.");
                StringBuilder b = new StringBuilder("Aapke " + t.size() + " task hain. ");
                for (int i = 0; i < t.size() && i < 8; i++) b.append(i + 1).append(". ").append(t.get(i)).append(". ");
                return new Brain.Reply(b.toString().trim());
            }
            case TASK_DONE: {
                List<String> t = tasks(prefs);
                if (c.index < 1 || c.index > t.size()) return new Brain.Reply("Is number ka task nahi mila, Sir.");
                String done = t.remove(c.index - 1);
                save(prefs, t);
                return new Brain.Reply("Task pura mark kar diya: " + done + ".");
            }
            case TASK_CLEAR:
                save(prefs, new ArrayList<String>());
                return new Brain.Reply("Saare tasks hata diye.");
            default:
                return null;
        }
    }

    private static List<String> tasks(SharedPreferences p) {
        List<String> l = new ArrayList<>();
        String all = p.getString("tasks", "");
        if (!all.isEmpty()) for (String x : all.split("\n")) if (!x.trim().isEmpty()) l.add(x);
        return l;
    }

    private static void save(SharedPreferences p, List<String> l) {
        p.edit().putString("tasks", android.text.TextUtils.join("\n", l)).apply();
    }
}
