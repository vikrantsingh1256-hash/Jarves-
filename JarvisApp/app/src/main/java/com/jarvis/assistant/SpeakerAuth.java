package com.jarvis.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Owner ki awaaz ka match (Vosk speaker vector ka cosine distance). Pure Java. */
public final class SpeakerAuth {
    private SpeakerAuth() {}

    /** Isse zyada doori = doosre ki awaaz. Phone par aazmakar badli ja sakti hai. */
    public static final double THRESHOLD = 0.55;
    public static final int ENROLL_SAMPLES = 3;

    private static final Pattern SPK = Pattern.compile("\"spk\"\\s*:\\s*\\[([^\\]]*)\\]");

    /** Vosk result JSON se "spk" vector; na ho to null. */
    public static double[] parseSpk(String json) {
        if (json == null) return null;
        Matcher m = SPK.matcher(json);
        if (!m.find()) return null;
        String[] p = m.group(1).split(",");
        double[] v = new double[p.length];
        try { for (int i = 0; i < p.length; i++) v[i] = Double.parseDouble(p[i].trim()); }
        catch (NumberFormatException e) { return null; }
        return v.length < 8 ? null : v;
    }

    public static double distance(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length) return 2.0;
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i]; }
        if (na == 0 || nb == 0) return 2.0;
        return 1.0 - dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    public static double[] average(List<double[]> vs) {
        if (vs.isEmpty()) return null;
        double[] out = new double[vs.get(0).length];
        for (double[] v : vs) for (int i = 0; i < out.length; i++) out[i] += v[i] / vs.size();
        return out;
    }

    public static String encode(double[] v) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length; i++) b.append(i > 0 ? "," : "").append(v[i]);
        return b.toString();
    }

    public static double[] decode(String s) {
        if (s == null || s.isEmpty()) return null;
        String[] p = s.split(",");
        double[] v = new double[p.length];
        try { for (int i = 0; i < p.length; i++) v[i] = Double.parseDouble(p[i]); }
        catch (NumberFormatException e) { return null; }
        return v;
    }

    public static boolean matches(double[] profile, double[] sample) {
        return distance(profile, sample) <= THRESHOLD;
    }

    public static List<double[]> newList() { return new ArrayList<>(); }
}
