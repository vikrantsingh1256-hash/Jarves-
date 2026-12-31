package com.jarvis.assistant;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Alag-alag apps ke apne commands: Maps, Spotify, camera, email. Pure Java parser. */
public final class AppParse {
    private AppParse() {}

    public enum Kind { NONE, NAVIGATE, NEARBY, SPOTIFY, CAMERA, SELFIE, EMAIL }

    public static final class Cmd {
        public final Kind kind;
        public String arg = "";
        public String body = "";
        Cmd(Kind k) { kind = k; }
    }

    private static final Pattern NAV1 = Pattern.compile("^(?:navigate to|navigation|directions to|route to|take me to|le chalo|chalo) (.+)$");
    private static final Pattern NAV2 = Pattern.compile("^(.+?) (?:ka|ki|ke) (?:rasta|raasta|route|direction|directions) (?:batao|dikhao|bataiye|chahiye|do)$");
    private static final Pattern NAV3 = Pattern.compile("^(.+?) (?:tak|ko|jane ka|jaane ka) (?:navigate|navigation|rasta|raasta)(?: karo| kholo| chalu karo| batao)?$");
    private static final Pattern NEAR = Pattern.compile("^(?:paas me|paas mein|nearby|near me|aas paas|aaspaas) (?:koi )?(.+?)(?: batao| dikhao| dhundo| kahan hai| kaha hai| hai)?$");
    private static final Pattern NEAR2 = Pattern.compile("^(?:mere )?(?:paas|nazdeeki|najdiki) (?:ka |ki |ke )?(.+?)(?: kahan hai| kaha hai| batao| dikhao| dhundo)$");
    private static final Pattern SPOT = Pattern.compile("^(?:spotify (?:par|pe|me|mein) (.+?)(?: chalao| bajao| play karo| lagao)?|(.+?) spotify (?:par|pe|me|mein) (?:chalao|bajao|play karo|lagao)|play (.+?) on spotify)$");
    private static final Pattern MAIL = Pattern.compile("^(?:email|mail) (?:bhejo|likho|karo) (\\S+@\\S+|\\S+ at \\S+)(?: (?:ko|to))?(?: (.+))?$");

    public static Cmd parse(String raw) {
        String s = Parse.norm(raw).replaceFirst("^(jarvis|जार्विस)\\s+", "");
        Matcher m;
        if (Parse.has(s, "selfie", "सेल्फी")) return new Cmd(Kind.SELFIE);
        if (Parse.has(s, "camera kholo", "camera open", "photo kheecho", "photo khicho", "photo lo", "photo kheencho", "foto kheecho", "फोटो खींचो", "कैमरा खोलो")
                || s.equals("camera")) return new Cmd(Kind.CAMERA);
        if ((m = SPOT.matcher(s)).find()) {
            Cmd c = new Cmd(Kind.SPOTIFY);
            for (int i = 1; i <= 3; i++) if (m.group(i) != null) { c.arg = m.group(i).trim(); break; }
            return c.arg.isEmpty() ? new Cmd(Kind.NONE) : c;
        }
        if ((m = NAV1.matcher(s)).find() || (m = NAV2.matcher(s)).find() || (m = NAV3.matcher(s)).find()) {
            Cmd c = new Cmd(Kind.NAVIGATE);
            c.arg = m.group(1).trim();
            return c.arg.isEmpty() ? new Cmd(Kind.NONE) : c;
        }
        if ((m = NEAR.matcher(s)).find() || (m = NEAR2.matcher(s)).find()) {
            String a = m.group(1).trim();
            if (a.length() >= 3 && a.split(" ").length <= 4) { Cmd c = new Cmd(Kind.NEARBY); c.arg = a; return c; }
        }
        String rawLower = raw.toLowerCase(java.util.Locale.ROOT).trim().replaceFirst("^(jarvis|जार्विस)[ ,]+", "");
        if ((m = MAIL.matcher(rawLower)).find()) {
            Cmd c = new Cmd(Kind.EMAIL);
            c.arg = m.group(1).replace(" at ", "@");
            c.body = m.group(2) == null ? "" : m.group(2);
            return c;
        }
        return new Cmd(Kind.NONE);
    }
}
