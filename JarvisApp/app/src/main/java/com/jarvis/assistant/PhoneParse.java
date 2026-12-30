package com.jarvis.assistant;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Phone control + WhatsApp + tasks ke commands samajhne wala pure-Java parser (V5 se liye idea). */
public final class PhoneParse {
    private PhoneParse() {}

    public enum Kind { NONE, ALARM, TIMER, BRIGHT_UP, BRIGHT_DOWN, WIFI, BLUETOOTH, SOUND_SILENT, SOUND_VIBRATE, SOUND_NORMAL,
        WHATSAPP, TASK_ADD, TASK_LIST, TASK_DONE, TASK_CLEAR }

    public static final class Cmd {
        public final Kind kind;
        public int hour, minute;     // ALARM
        public int seconds;          // TIMER
        public int index;            // TASK_DONE (1 se shuru)
        public String text = "";     // TIMER ka message / WHATSAPP ka text / TASK
        public String name = "";     // WHATSAPP: kisko
        Cmd(Kind k) { kind = k; }
    }

    private static final Pattern TIME = Pattern.compile("(\\d{1,2})(?:[: ](\\d{2}))?\\s*(am|pm|baje|बजे)?");
    private static final Pattern DURATION = Pattern.compile("(\\d+)\\s*(seconds?|sec|second|minutes?|mins?|mint|minute|ghante|ghanta|hours?|hour|मिनट|घंटे|घंटा|सेकंड)");

    public static Cmd parse(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस)\\s+", "");
        Cmd c;
        if ((c = tasks(s)) != null) return c;
        if ((c = whatsapp(s)) != null) return c;
        if (Parse.has(s, "alarm", "अलार्म") && !Parse.has(s, "band", "cancel", "delete", "hata")) {
            Cmd a = new Cmd(Kind.ALARM);
            if (alarmTime(s, a)) return a;
        }
        if (Parse.has(s, "timer", "टाइमर") || (Parse.has(s, "baad", "bad", "बाद") && Parse.has(s, "yaad dila", "yaad dilana", "yaad dila do", "remind", "reminder", "याद दिला", "याद दिलाना"))) {
            Matcher m = DURATION.matcher(s);
            if (m.find()) {
                Cmd t = new Cmd(Kind.TIMER);
                int n = Integer.parseInt(m.group(1));
                String u = m.group(2);
                int mult = (u.startsWith("sec") || u.startsWith("से")) ? 1 : (u.startsWith("h") || u.startsWith("g") || u.startsWith("घ")) ? 3600 : 60;
                t.seconds = n * mult;
                t.text = reminderText(s.substring(0, m.start()) + " " + s.substring(m.end()));
                return t;
            }
        }
        if (Parse.has(s, "brightness", "ब्राइटनेस", "roshni kam", "screen light")) {
            if (Parse.has(s, "badhao", "badha", "zyada", "tez", "up", "increase", "full", "बढ़ाओ", "बढ़ा")) return new Cmd(Kind.BRIGHT_UP);
            if (Parse.has(s, "kam", "ghatao", "dheema", "down", "decrease", "low", "कम", "घटाओ")) return new Cmd(Kind.BRIGHT_DOWN);
        }
        if (Parse.has(s, "wifi", "wi-fi", "wi fi", "वाईफाई", "वाई फाई", "internet settings")) return new Cmd(Kind.WIFI);
        if (Parse.has(s, "bluetooth", "ब्लूटूथ", "blutooth")) return new Cmd(Kind.BLUETOOTH);
        if (Parse.has(s, "silent", "silent mode", "mute", "chup", "साइलेंट", "म्यूट")
                && Parse.has(s, "karo", "kar do", "kardo", "mode", "on", "करो", "कर दो", "phone", "mobile")) return new Cmd(Kind.SOUND_SILENT);
        if (Parse.has(s, "vibrate", "vibration", "वाइब्रेट", "वाइब्रेशन") && Parse.has(s, "karo", "kar do", "mode", "on", "करो", "कर दो")) return new Cmd(Kind.SOUND_VIBRATE);
        if (Parse.has(s, "ring mode", "normal mode", "sound on", "ringer on", "ringtone on", "silent hatao", "silent band", "unmute")) return new Cmd(Kind.SOUND_NORMAL);
        return new Cmd(Kind.NONE);
    }

    static boolean alarmTime(String s, Cmd a) {
        Matcher m = TIME.matcher(s);
        while (m.find()) {
            int h = Integer.parseInt(m.group(1));
            int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
            if (h > 23 || min > 59) continue;
            String suffix = m.group(3) == null ? "" : m.group(3);
            boolean pm = suffix.equals("pm") || Parse.has(s, "shaam", "sham", "raat", "night", "evening", "dopahar", "afternoon", "शाम", "रात", "दोपहर");
            boolean am = suffix.equals("am") || Parse.has(s, "subah", "savere", "morning", "सुबह", "सवेरे");
            if (pm && h < 12) h += 12;
            if (am && h == 12) h = 0;
            if (Parse.has(s, "dopahar", "दोपहर") && h < 11) h = (h % 12) + 12;
            a.hour = h; a.minute = min;
            return true;
        }
        return false;
    }

    static String reminderText(String rest) {
        String t = " " + rest + " ";
        String[] drop = {"jarvis", "timer", "set", "lagao", "laga do", "laga", "karo", "kar do", "baad", "bad", "mujhe", "mujhko", "ko",
                "yaad dilana", "yaad dila do", "yaad dila", "yaad dilao", "remind me", "remind", "reminder", "me", "mein", "ka", "ki", "ke",
                "for", "in", "to", "that", "please", "ek", "bana do", "banao"};
        for (String d : drop) t = t.replaceAll("(?i)\\s" + Pattern.quote(d) + "(?=\\s)", " ");
        return t.replaceAll("\\s+", " ").trim();
    }

    private static Cmd whatsapp(String s) {
        if (!Parse.has(s, "whatsapp", "whats app", "वाट्सऐप", "व्हाट्सएप", "व्हाट्सऐप", "व्हाट्सअप")) return null;
        Cmd c = new Cmd(Kind.WHATSAPP);
        String t = s.replaceAll("(?i)\\b(whats ?app|वाट्सऐप|व्हाट्सएप|व्हाट्सऐप|व्हाट्सअप)\\b", " ").replaceAll("\\s+", " ").trim();
        t = t.replaceFirst("^(par|pe|se|per|me|mein) ", "");
        Matcher m = Pattern.compile("^(?:send |message |msg )?(.+?) (?:ko|को|to) (.*)$").matcher(t);
        if (m.find()) {
            c.name = m.group(1).replaceAll("^(message|msg|send|bhejo)\\s+", "").trim();
            c.text = cleanMessage(m.group(2));
            return c.name.isEmpty() ? null : c;
        }
        return null;
    }

    static String cleanMessage(String t) {
        String x = " " + t + " ";
        String[] drop = {"message", "msg", "bhejo", "bhej do", "bhej", "send", "karo", "kar do", "likho", "bolo", "ki", "ye", "yeh", "ye wala"};
        // sirf kinaron se hatao
        String[] w = x.trim().split(" ");
        int a = 0, b = w.length;
        boolean cut = true;
        while (cut && a < b) { cut = false; for (String d : drop) if (!d.contains(" ") && w[a].equals(d)) { a++; cut = true; break; } }
        cut = true;
        while (cut && b > a) { cut = false; for (String d : drop) if (!d.contains(" ") && w[b - 1].equals(d)) { b--; cut = true; break; } }
        StringBuilder sb = new StringBuilder();
        for (int i = a; i < b; i++) sb.append(i > a ? " " : "").append(w[i]);
        return sb.toString().replaceAll("\\s+(bhej do|kar do)$", "").trim();
    }

    private static Cmd tasks(String s) {
        if (Parse.has(s, "tasks clear", "task clear", "saare tasks hatao", "sab tasks hatao", "todo clear")) return new Cmd(Kind.TASK_CLEAR);
        if (Parse.has(s, "mere tasks", "task list", "tasks list", "todo list", "kaam batao", "mere kaam", "meri list", "tasks batao", "pending tasks", "मेरे काम", "मेरे टास्क")) return new Cmd(Kind.TASK_LIST);
        Matcher d = Pattern.compile("^(?:task|kaam|todo) (\\d+) (?:done|ho gaya|hogaya|complete|khatam|hata do|hatao|delete)").matcher(s);
        if (d.find()) { Cmd c = new Cmd(Kind.TASK_DONE); c.index = Integer.parseInt(d.group(1)); return c; }
        Matcher a = Pattern.compile("^(?:task|kaam|todo)\\s+(?:add|jodo|jodna|likho|banao|dalo)?\\s*(.+)$").matcher(s);
        Matcher b = Pattern.compile("^(?:mera )?(?:task|kaam|todo) (?:add|jodo|likho|dalo) (.+)$").matcher(s);
        if (b.find()) { Cmd c = new Cmd(Kind.TASK_ADD); c.text = b.group(1).trim(); return c; }
        if (s.startsWith("task ") || s.startsWith("todo ")) {
            Matcher x = Pattern.compile("^(?:task|todo) (.+)$").matcher(s);
            if (x.find() && !x.group(1).matches("\\d+.*")) { Cmd c = new Cmd(Kind.TASK_ADD); c.text = x.group(1).replaceFirst("^(add|jodo|likho|dalo)\\s+", "").trim(); return c.text.isEmpty() ? null : c; }
        }
        return null;
    }

    public static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
}
