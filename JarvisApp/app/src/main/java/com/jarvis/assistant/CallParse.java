package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * "Rahul ko call karo" / "call 98765 43210" / "call nau aath saat ..." samajhne wala helper.
 * Isme Android ka koi code nahi, isliye computer par test ho sakta hai.
 */
public final class CallParse {
    private CallParse() {}

    public static final class Req {
        public final String name;    // contact ka naam, ya null
        public final String number;  // seedha number, ya null
        Req(String name, String number) { this.name = name; this.number = number; }
        @Override public String toString() { return "Req(" + name + "," + number + ")"; }
    }

    private static final String[] CALL_WORDS = {
            "call", "कॉल", "phone lagao", "phone laga", "phone karo", "phone kar", "फोन लगा", "फोन कर", "dial", "डायल"};
    private static final String[] BLOCKERS = {
            "video", "वीडियो", "call log", "call history", "missed", "recording", "block", "forward", "waiting",
            "emergency contact", "emergency number", "scam", "recall", "remind", "reminder", "yaad", "याद",
            "note", "alarm", "timer", "schedule", "task", "tomorrow", "kal "};
    private static final String[] REMOVE = {"kar do", "kardo", "laga do", "lagado", "de do", "कर दो", "लगा दो", "दे दो"};
    private static final Set<String> START_WORDS = set("jarvis", "please", "plz", "जार्विस", "प्लीज");
    private static final Set<String> CALL_TOKENS = set("call", "phone", "dial", "कॉल", "फोन", "डायल");
    private static final Set<String> END_VERBS = set("karo", "kar", "lagao", "laga", "lagana", "kariye", "करो", "कर", "लगाओ", "लगा", "करना");
    private static final Set<String> FILLERS = set(
            "call", "phone", "dial", "karo", "kar", "karna", "kariye", "lagao", "laga", "lagana", "lagaiye",
            "ko", "ka", "ki", "ke", "number", "nambar", "no", "par", "pe", "per", "se", "baat", "mujhe", "mera", "meri",
            "please", "plz", "jarvis", "zara", "ek", "to", "my", "me", "the", "a",
            "कॉल", "फोन", "करो", "कर", "करना", "लगाओ", "लगा", "को", "का", "की", "के", "नंबर", "पर", "से", "बात",
            "मुझे", "मेरा", "प्लीज", "डायल", "जरा", "ज़रा", "एक", "तो");
    private static final Map<String, Integer> DIGIT_WORDS = new HashMap<>();
    private static final Map<String, Integer> MULT = new HashMap<>();
    static {
        put(0, "zero", "shunya", "sunya", "oh", "शून्य", "जीरो", "ज़ीरो", "जिरो");
        put(1, "one", "ek", "एक");
        put(2, "two", "do", "दो");
        put(3, "three", "teen", "तीन");
        put(4, "four", "char", "chaar", "चार");
        put(5, "five", "paanch", "panch", "pach", "पांच", "पाँच");
        put(6, "six", "chhe", "chhah", "che", "chheh", "छह", "छे", "छः", "छ");
        put(7, "seven", "saat", "sat", "सात");
        put(8, "eight", "aath", "ath", "आठ");
        put(9, "nine", "nau", "nao", "नौ", "नो");
        for (String w : new String[]{"double", "dabal", "डबल"}) MULT.put(w, 2);
        for (String w : new String[]{"triple", "tripal", "ट्रिपल"}) MULT.put(w, 3);
    }
    private static final Set<String> EMERGENCY = set("112", "100", "101", "102", "108");

    private static void put(int d, String... ws) { for (String w : ws) DIGIT_WORDS.put(w, d); }
    private static Set<String> set(String... a) { return new HashSet<>(Arrays.asList(a)); }

    /** Call command nahi to null. Call hai par naam/number nahi mila to Req(null,null). */
    public static Req parse(String raw) {
        if (raw == null) return null;
        String text = raw.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) return null;
        boolean hasCall = false;
        for (String w : CALL_WORDS) if (text.contains(w)) { hasCall = true; break; }
        if (!hasCall) return null;
        for (String b : BLOCKERS) if (text.contains(b)) return null;
        for (String p : REMOVE) text = text.replace(p, " ");
        text = text.replaceAll("[,.:;!?\\-]", " ");
        List<String> tokens = new ArrayList<>();
        for (String t : text.split("\\s+")) if (!t.isEmpty()) tokens.add(t);
        if (tokens.isEmpty()) return null;

        // Command jaisa dikhna chahiye: shuru me "call ..." ya aakhir me "... call karo"
        String firstReal = null;
        for (String t : tokens) if (!START_WORDS.contains(t)) { firstReal = t; break; }
        boolean starts = firstReal != null && CALL_TOKENS.contains(firstReal);
        String last = tokens.get(tokens.size() - 1);
        boolean endsVerb = false;
        if (END_VERBS.contains(last)) {
            for (int i = Math.max(0, tokens.size() - 3); i < tokens.size(); i++) if (CALL_TOKENS.contains(tokens.get(i))) endsVerb = true;
        }
        boolean endsCallWord = CALL_TOKENS.contains(last);
        if (!starts && !endsVerb && !endsCallWord) return null;

        StringBuilder digits = new StringBuilder();
        List<String> names = new ArrayList<>();
        int times = 1;
        for (String tok : tokens) {
            Integer m = MULT.get(tok);
            if (m != null) { times = m; continue; }
            if (isNumeric(tok)) {
                String d = digitsOf(tok);
                for (int i = 0; i < times; i++) digits.append(d);
                times = 1;
                continue;
            }
            Integer dw = DIGIT_WORDS.get(tok);
            if (dw != null) {
                for (int i = 0; i < times; i++) digits.append(dw);
                times = 1;
                continue;
            }
            times = 1;
            if (!FILLERS.contains(tok)) names.add(tok);
        }
        String number = digits.toString();
        boolean plus = raw.contains("+");
        if ((number.length() >= 10 && number.length() <= 13) || EMERGENCY.contains(number)) {
            return new Req(null, (plus && number.length() > 10 ? "+" : "") + number);
        }
        if (!names.isEmpty() && names.size() <= 4) return new Req(join(names), null);
        return new Req(null, null);
    }

    /** "9876543210" ya "98765 43210" ya bole hue digits se phone number (10-13 digit) nikalo; warna null. */
    public static String extractNumber(String raw) {
        if (raw == null) return null;
        Req r = parse("call " + raw);
        return r != null ? r.number : null;
    }

    /** "father" -> father, papa, dad, pitaji ... Contact me jo naam ho, uske liye. */
    public static String[] aliases(String name) {
        String n = name.toLowerCase(Locale.ROOT).trim();
        String[][] groups = {
                {"father", "papa", "pappa", "dad", "daddy", "pitaji", "pita", "baba", "abbu", "abba", "पापा", "पिताजी", "पिता"},
                {"mother", "mummy", "mommy", "mom", "maa", "mama", "ammi", "mata", "मम्मी", "माँ", "मां", "माता"},
                {"brother", "bhai", "bhaiya", "bro", "भाई", "भैया"},
                {"sister", "didi", "behen", "bahen", "sis", "दीदी", "बहन"},
                {"wife", "biwi", "patni", "पत्नी"},
                {"husband", "pati", "पति"},
                {"son", "beta", "बेटा"},
                {"daughter", "beti", "बेटी"},
        };
        for (String[] g : groups) {
            for (String a : g) if (a.equals(n)) return g;
        }
        return new String[]{n};
    }

    private static boolean isNumeric(String t) {
        boolean any = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.digit(c, 10) >= 0) any = true;
            else if (c != '+') return false;
        }
        return any;
    }

    private static String digitsOf(String t) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); i++) { int d = Character.digit(t.charAt(i), 10); if (d >= 0) b.append(d); }
        return b.toString();
    }

    private static String join(List<String> l) {
        StringBuilder b = new StringBuilder();
        for (String s : l) { if (b.length() > 0) b.append(' '); b.append(s); }
        return b.toString();
    }
}
