package com.jarvis.assistant;

import java.util.List;

/** Subah/raat ki briefing: kab bolni hai aur kya bolna hai. Pure Java. */
public final class BriefParse {
    private BriefParse() {}

    public enum Kind { NONE, MORNING, NIGHT }

    public static Kind parse(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस)\\s+", "");
        if (Parse.has(s, "good morning", "gud morning", "suprabhat", "subah ki briefing", "subah ka brief", "morning briefing",
                "daily briefing", "aaj ka briefing", "aaj ki briefing", "aaj ka plan", "briefing do", "briefing batao", "सुप्रभात")) return Kind.MORNING;
        if (Parse.has(s, "good night", "gud night", "shubh ratri", "raat ki briefing", "night briefing", "शुभ रात्रि")) return Kind.NIGHT;
        return Kind.NONE;
    }

    public static String build(Kind k, String name, String dateText, int battery, boolean charging, List<String> tasks, int notes) {
        StringBuilder b = new StringBuilder();
        String who = (name == null || name.isEmpty()) ? "Sir" : name;
        b.append(k == Kind.MORNING ? "Suprabhat " : "Shubh ratri ").append(who).append(". ");
        if (k == Kind.MORNING) b.append("Aaj ").append(dateText).append(" hai. ");
        b.append("Battery ").append(battery).append("%").append(charging ? " aur charging par hai. " : (battery < 25 ? " hai, charger laga lijiye. " : " hai. "));
        if (tasks.isEmpty()) {
            b.append(k == Kind.MORNING ? "Aaj ke liye koi task baaki nahi hai. " : "Koi task baaki nahi hai. ");
        } else {
            b.append(k == Kind.MORNING ? "Aaj " : "Kal ke liye ").append(tasks.size()).append(" task hain: ");
            for (int i = 0; i < tasks.size() && i < 5; i++) b.append(i + 1).append(". ").append(tasks.get(i)).append(". ");
        }
        if (notes > 0) b.append("Aapke ").append(notes).append(" note saved hain. ");
        b.append(k == Kind.MORNING ? "Aapka din shubh ho." : "Alarm laga lena ho to bataiye. Aaram se soiye.");
        return b.toString().trim();
    }
}
