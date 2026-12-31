package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Aapke baare me baatein yaad rakhna (naam, shehar, pasand...) aur batana. Pure Java. */
public final class MemoryParse {
    private MemoryParse() {}

    public enum Kind { NONE, LEARN, RECALL_ALL, RECALL_ONE, FORGET_ALL }

    public static final class Cmd {
        public final Kind kind;
        public String key = "", value = "";
        Cmd(Kind k) { kind = k; }
    }

    private static final Pattern NAME = Pattern.compile("^(?:mera|meraa) (?:naam|name) (.+?)(?: hai| he)?$");
    private static final Pattern CITY = Pattern.compile("^main (.+?) (?:me|mein) (?:rehta|rahta|rehti|rahti) (?:hoon|hu|hun|hoon)$");
    private static final Pattern LIKE = Pattern.compile("^(?:mujhe|mujko) (.+?) (?:pasand|pasand hai|achha lagta hai|acha lagta hai)(?: hai)?$");
    private static final Pattern FAV = Pattern.compile("^(?:meri|mera|mere) (?:favourite|favorite|pasandida|pasand ka|pasand ki) (.+?) (.+?)(?: hai| he)?$");
    private static final Pattern WORK = Pattern.compile("^main (.+?) (?:karta|karti) (?:hoon|hu|hun)$");
    private static final Pattern RECALL_ONE = Pattern.compile("^(?:mera|meri) (naam|name|shehar|city|pasand) (?:kya|kaun|kon) (?:hai|he)$");

    public static Cmd parse(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस|yaad rakho ki|yaad rakhna ki|yaad rakho|remember that)\\s+", "");
        if (Parse.has(s, "mere baare me", "mere baare mein", "mere bare me", "mere baare") &&
                Parse.has(s, "bhool jao", "bhul jao", "mita do", "delete", "clear", "hata do")) return new Cmd(Kind.FORGET_ALL);
        if (Parse.has(s, "mere baare me", "mere baare mein", "mere bare me", "mere bare mein") &&
                Parse.has(s, "kya pata", "kya jaante", "kya jante", "batao", "bataiye", "kya yaad", "kya kya")) return new Cmd(Kind.RECALL_ALL);
        if (Parse.has(s, "tumhe kya yaad hai", "tum mere baare me", "kya kya yaad hai")) return new Cmd(Kind.RECALL_ALL);
        Matcher m;
        if ((m = RECALL_ONE.matcher(s)).find()) { Cmd c = new Cmd(Kind.RECALL_ONE); c.key = canon(m.group(1)); return c; }
        if ((m = NAME.matcher(s)).find()) return learn("naam", m.group(1));
        if ((m = CITY.matcher(s)).find()) return learn("shehar", m.group(1));
        if ((m = LIKE.matcher(s)).find()) return learn("pasand", m.group(1));
        if ((m = FAV.matcher(s)).find()) return learn("pasandida " + m.group(1), m.group(2));
        if ((m = WORK.matcher(s)).find()) return learn("kaam", m.group(1));
        return new Cmd(Kind.NONE);
    }

    private static String canon(String k) {
        if (k.equals("name")) return "naam";
        if (k.equals("city")) return "shehar";
        return k;
    }

    private static Cmd learn(String key, String value) {
        String v = value.trim();
        if (v.isEmpty() || v.split(" ").length > 6) return new Cmd(Kind.NONE);
        Cmd c = new Cmd(Kind.LEARN);
        c.key = key;
        c.value = v;
        return c;
    }

    // ---- Store: "key=value" ki lines ----
    public static String put(String stored, String key, String value) {
        List<String> out = new ArrayList<>();
        boolean done = false;
        for (String line : stored.split("\n")) {
            if (line.isEmpty()) continue;
            if (line.startsWith(key + "=")) { out.add(key + "=" + value); done = true; }
            else out.add(line);
        }
        if (!done) out.add(key + "=" + value);
        return String.join("\n", out);
    }

    public static String get(String stored, String key) {
        for (String line : stored.split("\n")) if (line.startsWith(key + "=")) return line.substring(key.length() + 1);
        return null;
    }

    public static String describe(String stored) {
        StringBuilder b = new StringBuilder();
        for (String line : stored.split("\n")) {
            int i = line.indexOf('=');
            if (i > 0) b.append(line, 0, i).append(": ").append(line.substring(i + 1)).append(". ");
        }
        return b.toString().trim();
    }

    /** Gemini ko bhejne ke liye chhota context. */
    public static String forAi(String stored) {
        String d = describe(stored);
        return d.isEmpty() ? "" : " Facts about the user (use naturally, do not repeat unless relevant): " + d;
    }

    // ---- Ek saath kai commands: "torch jalao aur volume kam karo" ----
    private static final Pattern SPLIT = Pattern.compile("\\s+(?:aur phir|aur fir|phir|fir|uske baad|and then|aur|and)\\s+");

    static boolean recognized(String p) {
        return PhoneParse.parse(p).kind != PhoneParse.Kind.NONE || Parse.isTorch(p)
                || Parse.has(p, "volume", "awaaz", "aawaz", "battery") || Parse.appName(p) != null;
    }

    /** Agar har hissa pehchana hua command ho to hisse, warna null. */
    public static List<String> splitCommands(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस)\\s+", "");
        String[] parts = SPLIT.split(s);
        if (parts.length < 2 || parts.length > 4) return null;
        List<String> out = new ArrayList<>();
        for (String p : parts) {
            p = p.trim();
            if (p.isEmpty() || !recognized(p)) return null;
            out.add(p);
        }
        return out;
    }
}
