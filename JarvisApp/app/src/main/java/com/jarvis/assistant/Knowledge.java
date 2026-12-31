package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Aapke notes/yaaddasht me se offline jawab dhundhna (shabdon ke milan se). Pure Java. */
public final class Knowledge {
    private Knowledge() {}

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "me", "mein", "ka", "ki", "ke", "kya", "hai", "he", "ho", "tha", "the", "kaun", "kab", "kahan", "kaha", "kitna", "kitne", "kitni",
            "mera", "meri", "mere", "mujhe", "batao", "bataiye", "dhundo", "search", "notes", "note", "padho", "ko", "se", "aur", "ya", "the", "is", "of", "what", "my"));

    static Set<String> tokens(String s) {
        Set<String> out = new HashSet<>();
        for (String t : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]", " ").split("\\s+"))
            if (t.length() >= 2 && !STOP.contains(t)) out.add(t);
        return out;
    }

    public static boolean isSearchCommand(String raw) {
        String s = Parse.norm(raw);
        return Parse.has(s, "notes me dhundo", "notes me search", "notes me dekho", "notes mein dhundo", "mere notes me", "mere notes mein", "notes se batao", "search my notes", "meri yaaddasht me");
    }

    /** Sabse milti lines (kam se kam ek khaas shabd milna chahiye). */
    public static List<String> search(String query, List<String> lines, int max) {
        Set<String> q = tokens(query);
        List<String[]> scored = new ArrayList<>();
        if (q.isEmpty()) return new ArrayList<>();
        for (String line : lines) {
            Set<String> t = tokens(line);
            int hit = 0;
            for (String w : q) if (t.contains(w)) hit++;
            if (hit > 0) scored.add(new String[]{String.valueOf(1000 - hit * 10 - Math.min(9, t.size() / 5)), line});
        }
        scored.sort((a, b) -> a[0].compareTo(b[0]));
        List<String> out = new ArrayList<>();
        for (String[] e : scored) { if (out.size() >= max) break; out.add(e[1]); }
        return out;
    }
}
