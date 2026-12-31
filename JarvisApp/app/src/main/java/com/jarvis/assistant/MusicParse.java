package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "YouTube par Hanuman Chalisa chalao" / "gaana bajao" -> kya chalana hai. Pure Java. */
public final class MusicParse {
    private MusicParse() {}

    public static final class Cmd {
        public String query = "";       // khali = koi bhi gaana
        public boolean youtubeOnly;     // "youtube par ..." bola
        public boolean localOnly;       // "mere phone ke gaane" bola
    }

    private static final Pattern VERB = Pattern.compile("(?:^|\\s)(chalao|chala do|chalado|bajao|baja do|bajado|lagao|laga do|lagado|sunao|suna do|play|play karo|play kar do|chalu karo)(?:\\s|$)");
    private static final Pattern VIDEO_ID = Pattern.compile("\"videoId\"\\s*:\\s*\"([A-Za-z0-9_-]{11})\"");

    /** Music command ho to Cmd, warna null. */
    public static Cmd parse(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस)\\s+", "");
        if (!VERB.matcher(s).find()) return null;
        boolean music = Parse.has(s, "music", "gaana", "gana", "gaane", "gaano", "song", "songs", "video", "bhajan", "gazal", "ghazal", "youtube", "यूट्यूब", "गाना", "गाने", "भजन", "म्यूजिक");
        Cmd c = new Cmd();
        c.youtubeOnly = Parse.has(s, "youtube", "यूट्यूब", "you tube");
        c.localOnly = Parse.has(s, "mere phone me", "mere phone mein", "phone ke gaane", "phone me se", "offline", "local", "mere gaane", "mere gaano");
        String t = " " + s + " ";
        String[] drop = {"youtube par", "youtube pe", "youtube me", "youtube mein", "on youtube", "youtube", "you tube", "यूट्यूब पर", "यूट्यूब",
                "mere phone me se", "mere phone mein se", "mere phone me", "mere phone mein", "phone ke", "phone me se", "offline", "local", "mere",
                "music", "gaana", "gana", "gaane", "gaano", "song", "songs", "video", "mujhe", "ek", "koi", "kuch", "please", "karo", "kar do",
                "chala do", "chalado", "chalao", "baja do", "bajado", "bajao", "laga do", "lagado", "lagao", "suna do", "sunao", "play", "chalu",
                "jarvis", "ka", "ki", "ke", "wala", "wali", "vala", "se"};
        for (String d : drop) t = t.replaceAll("(?i)\\s" + Pattern.quote(d) + "(?=\\s)", " ");
        for (String d : drop) t = t.replaceAll("(?i)\\s" + Pattern.quote(d) + "(?=\\s)", " ");
        c.query = t.replaceAll("\\s+", " ").trim();
        // Music jaisa koi shabd nahi aur query bhi nahi -> ye music command nahi ("ac chalao" jaisa kuch)
        if (!music && c.query.isEmpty()) return null;
        // Bina music-shabd ke ek hi shabd ("ac", "fan") music nahi maana jaata, jab tak "play" na bola ho
        if (!music && !s.startsWith("play ") && c.query.split(" ").length < 2) return null;
        return c;
    }

    /** YouTube search page se pehla video ID; na mile to null. */
    public static String firstVideoId(String html) {
        if (html == null) return null;
        Matcher m = VIDEO_ID.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    /** Local gaano me naam dhundhne ke shabd. */
    public static List<String> words(String query) {
        List<String> w = new ArrayList<>();
        for (String x : query.toLowerCase(java.util.Locale.ROOT).split("\\s+")) if (x.length() >= 2) w.add(x);
        return w;
    }
}
