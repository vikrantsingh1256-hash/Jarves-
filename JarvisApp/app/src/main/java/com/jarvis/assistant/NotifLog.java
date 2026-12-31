package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/** Aaye hue notifications ki chhoti list + unhe bolne ke niyam + commands. Pure Java. */
public final class NotifLog {
    private NotifLog() {}

    public enum Kind { NONE, READ, CLEAR, SPEAK_ON, SPEAK_OFF, CALL_ON, CALL_OFF }

    private static final LinkedList<String[]> LOG = new LinkedList<>();   // {app, title, text}
    private static final int MAX = 15;

    public static synchronized void add(String app, String title, String text) {
        LOG.addFirst(new String[]{app, title, text});
        while (LOG.size() > MAX) LOG.removeLast();
    }

    public static synchronized void clear() { LOG.clear(); }

    public static synchronized List<String> recent(int n) {
        List<String> out = new ArrayList<>();
        for (String[] e : LOG) { if (out.size() >= n) break; out.add(speak(e[0], e[1], e[2])); }
        return out;
    }

    public static String speak(String app, String title, String text) {
        String t = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        if (t.length() > 140) t = t.substring(0, 140) + "…";
        String who = title == null ? "" : title.trim();
        return app + (who.isEmpty() ? "" : " par " + who) + (t.isEmpty() ? "" : ": " + t);
    }

    /** Kaun se notification bolne/jodne layak nahi. */
    public static boolean skip(String pkg, String title, String text, boolean ongoing, boolean groupSummary, String ownPkg) {
        if (ongoing || groupSummary) return true;
        if (pkg == null || pkg.equals(ownPkg) || pkg.equals("android") || pkg.startsWith("com.android.systemui")) return true;
        if (pkg.contains("dialer") || pkg.contains("telecom") || pkg.contains("incallui")) return true;   // call ka alag bolta hai
        boolean noTitle = title == null || title.trim().isEmpty();
        boolean noText = text == null || text.trim().isEmpty();
        return noTitle && noText;
    }

    public static String appLabel(String pkg, String fallback) {
        if (pkg == null) return fallback;
        if (pkg.equals("com.whatsapp") || pkg.equals("com.whatsapp.w4b")) return "WhatsApp";
        if (pkg.contains("messaging") || pkg.contains("mms") || pkg.contains("sms")) return "Message";
        if (pkg.equals("com.google.android.gm")) return "Gmail";
        if (pkg.equals("org.telegram.messenger")) return "Telegram";
        if (pkg.equals("com.instagram.android")) return "Instagram";
        return fallback == null || fallback.isEmpty() ? pkg : fallback;
    }

    public static Kind parse(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस)\\s+", "");
        boolean notif = Parse.has(s, "notification", "notifications", "नोटिफिकेशन");
        boolean call = Parse.has(s, "call announce", "call ka naam", "call ka naam batao", "caller ka naam");
        boolean off = Parse.has(s, "band", "off", "mat bolo", "disable", "बंद");
        boolean on = Parse.has(s, "chalu", "on", "bolo", "batao", "enable", "चालू");
        if (call) return off ? Kind.CALL_OFF : Kind.CALL_ON;
        if (notif) {
            if (Parse.has(s, "clear", "saaf", "mita", "hata")) return Kind.CLEAR;
            if (Parse.has(s, "padho", "sunao", "kya aaye", "kya aaya", "dikhao", "batao") && !Parse.has(s, "chalu", "on", "hamesha")) return Kind.READ;
            if (off) return Kind.SPEAK_OFF;
            if (on) return Kind.SPEAK_ON;
            return Kind.READ;
        }
        if (Parse.has(s, "koi message aaya", "koi message aya", "naye messages", "naye message", "kya message aaya", "messages padho", "message padho")) return Kind.READ;
        return Kind.NONE;
    }
}
