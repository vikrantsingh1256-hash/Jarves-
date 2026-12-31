package com.jarvis.assistant;

import android.content.SharedPreferences;

/** Jarvis ke sabhi features ki list: kaun sa chalu hai, kaun sa band (Settings se badalta hai). */
final class Features {
    private Features() {}

    static final class F {
        final String key, title, desc;
        final boolean def;
        F(String key, String title, String desc, boolean def) { this.key = key; this.title = title; this.desc = desc; this.def = def; }
    }

    static final String SAFETY = "feat_safety", CALLS = "feat_calls", PHONE = "feat_phone", WHATSAPP = "feat_whatsapp",
            TASKS = "feat_tasks", MEMORY = "feat_memory", MUSIC = "feat_music", APPS = "feat_apps", BRIEF = "feat_brief",
            MULTI = "feat_multi", KNOW = "feat_know", NOTIF = "feat_notif";

    static final F[] ALL = {
            new F(CALLS, "Call lagana", "Naam ya number bolkar call (haan bolne par hi lagta hai)", true),
            new F(SAFETY, "SOS aur scam check", "SOS alarm + SMS, emergency contacts, dhokhe ke message ki jaanch", true),
            new F(PHONE, "Phone control", "Alarm, timer, yaad dilana, brightness, WiFi/Bluetooth, silent mode", true),
            new F(WHATSAPP, "WhatsApp message", "Chat khulta hai aur message likha milta hai (Send aap dabate hain)", true),
            new F(TASKS, "Tasks", "Task jodna, padhna, pura karna", true),
            new F(MEMORY, "Aapke baare me yaaddasht", "Naam, shehar, pasand yaad rakhna aur Gemini ko batana", true),
            new F(MUSIC, "Gaana / YouTube", "YouTube par seedha video, offline me phone ke gaane", true),
            new F(APPS, "Maps, Spotify, camera, email", "Rasta, paas ki jagah, Spotify, selfie, email draft, pause/next", true),
            new F(BRIEF, "Subah / raat ki briefing", "Good morning aur good night par din ka hisaab", true),
            new F(MULTI, "Ek saath kai commands", "\"torch jalao aur volume kam karo\"", true),
            new F(KNOW, "Notes se offline jawab", "Notes, tasks aur yaaddasht me se dhundhna", true),
            new F(NOTIF, "Notifications padhna", "Aaye hue notifications ki list (access ki ijazat chahiye)", true),
    };

    static boolean on(SharedPreferences p, String key) {
        for (F f : ALL) if (f.key.equals(key)) return p.getBoolean(key, f.def);
        return true;
    }

    static String offText(String key) {
        for (F f : ALL) if (f.key.equals(key)) return f.title + " abhi band hai, Sir. Settings me jaakar chalu kar sakte hain.";
        return "Ye feature band hai, Sir.";
    }
}
