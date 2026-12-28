package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** SOS / emergency contact / scam check ke text-helpers. Android ka koi code nahi. */
public final class SafetyParse {
    private SafetyParse() {}

    public enum Kind { SOS, CANCEL_SOS, ADD_CONTACT, LIST_CONTACTS, CLEAR_CONTACTS, SCAM_CHECK, NONE }

    public static final class Parsed {
        public final Kind kind; public final String payload;
        Parsed(Kind k, String p) { kind = k; payload = p; }
    }

    private static final String[] SOS = {"sos", "s o s", "emergency", "bachao", "bachaao", "help me", "save me", "madad karo", "meri madad",
            "बचाओ", "मदद करो", "मेरी मदद", "इमरजेंसी", "एसओएस"};
    private static final String[] CANCEL = {"cancel sos", "sos cancel", "sos band", "stop sos", "false alarm", "galti se", "galti thi",
            "main theek hu", "main theek hoon", "i am fine", "sab theek hai", "सब ठीक है", "मैं ठीक हूं", "गलती से"};
    private static final String[] CONTACT = {"emergency contact", "emergency number", "इमरजेंसी कॉन्टैक्ट", "इमरजेंसी नंबर"};
    private static final String[] CLEAR = {"hatao", "delete", "clear", "remove", "mita", "हटाओ", "मिटा"};
    private static final String[] SCAM_PREFIX = {"scam check", "fraud check", "ye scam hai kya", "yeh scam hai kya", "स्कैम चेक"};

    public static Parsed parse(String raw) {
        String t = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return new Parsed(Kind.NONE, "");
        for (String p : SCAM_PREFIX) {
            int i = t.indexOf(p);
            if (i >= 0) return new Parsed(Kind.SCAM_CHECK, t.substring(i + p.length()).replaceAll("^[\\s:,\\-]+", ""));
        }
        if (containsAny(t, CONTACT)) {
            if (containsAny(t, CLEAR)) return new Parsed(Kind.CLEAR_CONTACTS, "");
            String num = CallParse.extractNumber(t.replaceAll("emergency (contact|number)|इमरजेंसी (कॉन्टैक्ट|नंबर)|add|set|save|karo|jodo|daalo|rakho", " "));
            if (num != null) return new Parsed(Kind.ADD_CONTACT, num);
            return new Parsed(Kind.LIST_CONTACTS, "");
        }
        if (containsAny(t, CANCEL)) return new Parsed(Kind.CANCEL_SOS, "");
        // SOS sirf chhote, zor dene wale vaakyon par, taaki normal baat se na lage
        if (t.split("\\s+").length <= 6) {
            for (String w : SOS) if (word(t, w)) return new Parsed(Kind.SOS, "");
        }
        return new Parsed(Kind.NONE, "");
    }

    private static boolean containsAny(String t, String[] ws) { for (String w : ws) if (t.contains(w)) return true; return false; }

    private static boolean word(String t, String w) {
        boolean plain = true;
        for (char c : w.toCharArray()) if (c == ' ' || c > 127) { plain = false; break; }
        if (!plain) return t.contains(w);
        return Pattern.compile("(^|\\W)" + Pattern.quote(w) + "(\\W|$)").matcher(t).find();
    }

    public static String normalizeNumber(String raw) {
        if (raw == null) return null;
        boolean plus = raw.startsWith("+");
        StringBuilder d = new StringBuilder();
        for (char c : raw.toCharArray()) if (Character.isDigit(c)) d.append(c);
        if (d.length() < 10 || d.length() > 13) return null;
        return (plus ? "+" : "") + d;
    }

    public static String mask(String n) {
        if (n.length() <= 4) return n;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n.length() - 4; i++) b.append('*');
        return b.append(n.substring(n.length() - 4)).toString();
    }

    // ---- Scam check ----
    public static final class Scam {
        public final int score; public final List<String> reasons;
        Scam(int s, List<String> r) { score = s; reasons = r; }
        public String level() { return score >= 5 ? "HIGH" : score >= 3 ? "MEDIUM" : score >= 1 ? "LOW" : "NONE"; }
    }

    public static Scam scam(String message) {
        String t = message.toLowerCase(Locale.ROOT);
        int score = 0;
        List<String> why = new ArrayList<>();
        if (containsAny(t, new String[]{"otp", "pin", "cvv", "password", "card number", "atm", "ओटीपी", "पिन"})) { score += 3; why.add("OTP/PIN/password maanga ja raha hai"); }
        if (containsAny(t, new String[]{"anydesk", "teamviewer", "quicksupport", "screen share"})) { score += 3; why.add("remote access app install karne ko bola"); }
        if (containsAny(t, new String[]{"kyc", "pan update", "aadhaar update", "account verify", "केवाईसी"})) { score += 2; why.add("KYC/account verify ka dabav"); }
        if (containsAny(t, new String[]{"lottery", "jeeto", "jeet", "prize", "winner", "cashback", "reward", "refund", "lucky", "लॉटरी", "इनाम"})) { score += 2; why.add("lottery/inaam/refund ka laalach"); }
        if (containsAny(t, new String[]{"urgent", "turant", "abhi", "immediately", "24 hours", "last chance", "expire", "block", "suspend", "band ho", "तुरंत", "अभी"})) { score += 1; why.add("jaldi karne ka dabav"); }
        boolean shortLink = containsAny(t, new String[]{"bit.ly", "tinyurl", "t.co/", "cutt.ly", "wa.me", "is.gd"});
        boolean badTld = containsAny(t, new String[]{".xyz", ".top", ".click", ".buzz", ".icu", ".work", ".apk"});
        if (shortLink) { score += 2; why.add("chhota/chhupa link"); }
        if (badTld) { score += 2; why.add("sandigdh website ya APK link"); }
        if (t.contains("http") && !shortLink && !badTld) { score += 1; why.add("message mein link hai"); }
        return new Scam(score, why);
    }
}
