package com.jarvis.assistant;

import android.app.Notification;
import android.content.pm.PackageManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Notifications padhne ke liye (user ki ijazat se). Auto-bolna tabhi jab "notification bolo" chalu ho. */
public class JarvisNotifService extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (!Features.on(getSharedPreferences(Brain.PREFS, MODE_PRIVATE), Features.NOTIF)) return;
            Notification n = sbn.getNotification();
            CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            String title = t == null ? "" : t.toString(), text = x == null ? "" : x.toString();
            boolean ongoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
            boolean summary = (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
            if (NotifLog.skip(sbn.getPackageName(), title, text, ongoing, summary, getPackageName())) return;
            String app = NotifLog.appLabel(sbn.getPackageName(), label(sbn.getPackageName()));
            NotifLog.add(app, title, text);
            if (getSharedPreferences(Brain.PREFS, MODE_PRIVATE).getBoolean("notif_speak", false))
                JarvisService.announce("Naya notification. " + NotifLog.speak(app, title, text));
        } catch (Exception ignored) { }
    }

    private String label(String pkg) {
        try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (PackageManager.NameNotFoundException e) { return pkg; }
    }
}
