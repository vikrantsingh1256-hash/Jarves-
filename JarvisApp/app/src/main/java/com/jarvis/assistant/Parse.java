package com.jarvis.assistant;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text samajhne wale chhote helpers. Isme Android ka koi code nahi, isliye computer par test ho sakta hai. */
public final class Parse {
    private Parse() {}

    static final Pattern WAKE = Pattern.compile(
            "\\b(jarvis|jarvees|jarvice|javis|jervis|jaarvis|jarvish)\\b|जार्विस|जारविस|जरविस",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** null = naam nahi bola; "" = sirf naam bola; warna naam ke baad wali baat. */
    public static String afterWake(String text) {
        if (text == null) return null;
        Matcher m = WAKE.matcher(text);
        if (!m.find()) return null;
        return text.substring(m.end()).replaceAll("^[\\s,.!?।]+", "").trim();
    }

    public static String norm(String q) {
        return q.toLowerCase(Locale.ROOT).replaceAll("[.,!?।]", " ").replaceAll("\\s+", " ").trim();
    }

    public static boolean has(String s, String... words) {
        for (String w : words) {
            if (Pattern.compile("(^|\\s)" + Pattern.quote(w) + "($|\\s)").matcher(s).find()) return true;
        }
        return false;
    }

    /** "youtube kholo" / "open play store" -> app ka naam; command nahi to null. */
    public static String appName(String s) {
        if (!has(s, "open", "kholo", "khol do", "chalu karo", "start karo", "launch")) return null;
        String n = (" " + s + " ")
                .replaceAll("\\s(please|jarvis|open|karo|kholo|khol|do|na|the|app|application|chalu|start|launch|zara|mera|meri|ko|dena|de|to)(?=\\s)", " ")
                .replaceAll("\\s+", " ").trim();
        return n.isEmpty() ? null : n;
    }

    /** "play arijit songs" / "arijit songs chalao" -> "arijit songs"; warna null. */
    public static String playQuery(String s) {
        String t = null;
        if (s.startsWith("play ")) t = s.substring(5);
        else if (s.matches(".+\\s(chalao|bajao|lagao)$")) t = s.replaceAll("\\s(chalao|bajao|lagao)$", "");
        if (t == null) return null;
        t = t.replaceAll("^(youtube par|youtube pe|on youtube)\\s*", "").replaceAll("\\s*(youtube par|youtube pe|on youtube)$", "").trim();
        return t.isEmpty() ? null : t;
    }

    /** "search python" / "google cricket score" / "python search karo" -> query; warna null. */
    public static String searchQuery(String s) {
        String t = null;
        if (s.startsWith("search ")) t = s.substring(7);
        else if (s.startsWith("google ")) t = s.substring(7);
        else if (s.endsWith(" search karo")) t = s.substring(0, s.length() - 12);
        else if (s.endsWith(" google karo")) t = s.substring(0, s.length() - 12);
        if (t == null) return null;
        t = t.trim();
        return t.isEmpty() ? null : t;
    }

    /** "25 into 4 plus 10" -> 110. Hisaab na ho to null. */
    public static Double calc(String s) {
        String e = (" " + s + " ")
                .replaceAll("\\s(into|guna|x|times|multiply)(?=\\s)", " * ")
                .replace("×", "*").replace("÷", "/")
                .replaceAll("\\s(plus|jod|add)(?=\\s)", " + ")
                .replaceAll("\\s(minus|ghatao)(?=\\s)", " - ")
                .replaceAll("\\s(divided by|divide by|divide|bhag)(?=\\s)", " / ")
                .replaceAll("\\s(kitna|kitne|hai|hota|hote|calculate|what is|whats|kya|batao|equals|barabar)(?=\\s)", " ")
                .replace("=", " ").trim();
        if (!e.matches("[0-9+\\-*/(). ]+") || !e.matches(".*\\d.*") || !e.matches(".*\\d\\s*[+\\-*/].*")) return null;
        try {
            Calc p = new Calc(e.replace(" ", ""));
            double v = p.expr();
            if (p.pos != p.s.length() || Double.isNaN(v) || Double.isInfinite(v)) return null;
            return v;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public static String fmt(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return String.valueOf((long) v);
        return String.valueOf(Math.round(v * 10000.0) / 10000.0);
    }

    private static final class Calc {
        final String s; int pos;
        Calc(String s) { this.s = s; }
        double expr() {
            double v = term();
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == '+') { pos++; v += term(); }
                else if (c == '-') { pos++; v -= term(); }
                else break;
            }
            return v;
        }
        double term() {
            double v = factor();
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == '*') { pos++; v *= factor(); }
                else if (c == '/') { pos++; v /= factor(); }
                else break;
            }
            return v;
        }
        double factor() {
            if (pos < s.length() && s.charAt(pos) == '-') { pos++; return -factor(); }
            if (pos < s.length() && s.charAt(pos) == '(') {
                pos++;
                double v = expr();
                if (pos >= s.length() || s.charAt(pos) != ')') throw new IllegalArgumentException();
                pos++;
                return v;
            }
            int st = pos;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
            if (st == pos) throw new IllegalArgumentException();
            return Double.parseDouble(s.substring(st, pos));
        }
    }

    public static boolean isTorch(String s) {
        if (Parse.has(s, "torch", "tourch", "touch light", "torchlight", "torch light", "flashlight", "flash light", "flashlite",
                "flash", "phone light", "mobile light", "phone ki light", "mobile ki light", "phone ki roshni", "mobile ki roshni",
                "camera light", "camera flash", "battery light", "batti", "bati", "roshni", "रोशनी", "बत्ती", "टॉर्च", "टार्च", "फ्लैशलाइट", "फ्लैश"))
            return true;
        return Parse.has(s, "light on", "light off", "light jalao", "light jala do", "light band", "light chalu", "light bujhao",
                "light on karo", "light off karo");
    }
}
