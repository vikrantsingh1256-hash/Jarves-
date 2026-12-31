package com.jarvis.assistant;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sirf asli "Jarvis" par jaagna: shor, halchal aur doosri awaazon se galat jaagne ko roko. Pure Java. */
public final class WakeGate {
    private WakeGate() {}

    public static final double MIN_CONF = 0.75;
    public static final double MIN_DUR = 0.25;   // second
    public static final double MAX_DUR = 1.6;

    private static final Pattern WORD = Pattern.compile("\\{[^{}]*?\"word\"\\s*:\\s*\"([^\"]+)\"[^{}]*?\\}");
    private static final Pattern CONF = Pattern.compile("\"conf\"\\s*:\\s*([0-9.eE+-]+)");
    private static final Pattern START = Pattern.compile("\"start\"\\s*:\\s*([0-9.eE+-]+)");
    private static final Pattern END = Pattern.compile("\"end\"\\s*:\\s*([0-9.eE+-]+)");

    private static double num(Pattern p, String s, double dflt) {
        Matcher m = p.matcher(s);
        if (!m.find()) return dflt;
        try { return Double.parseDouble(m.group(1)); } catch (NumberFormatException e) { return dflt; }
    }

    /** Vosk ka poora (final) result JSON. true = ye sach me "Jarvis" jaisa lagta hai. */
    public static boolean accept(String json) {
        if (json == null) return false;
        Matcher m = WORD.matcher(json);
        int words = 0;
        boolean jarvis = false;
        while (m.find()) {
            String w = m.group(1).toLowerCase(java.util.Locale.ROOT);
            String obj = m.group();
            words++;
            if (w.equals("jarvis") || w.equals("jervis")) {
                double conf = num(CONF, obj, 0);
                double dur = num(END, obj, 0) - num(START, obj, 0);
                if (conf >= MIN_CONF && dur >= MIN_DUR && dur <= MAX_DUR) jarvis = true;
            }
        }
        if (words == 0) {   // words wali jaankari na ho to sirf poora ek shabd "jarvis" maano
            Matcher t = Pattern.compile("\"text\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
            return t.find() && t.group(1).trim().matches("(?i)jarvis|jervis");
        }
        return jarvis && words <= 2;
    }
}
