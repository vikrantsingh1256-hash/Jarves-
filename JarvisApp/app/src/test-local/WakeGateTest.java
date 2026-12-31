import com.jarvis.assistant.WakeGate;

public class WakeGateTest {
    static int fail = 0;
    static void eq(Object g, Object w, String t) { boolean ok = String.valueOf(g).equals(String.valueOf(w)); System.out.println((ok ? "OK   " : "FAIL ") + t + " -> " + g); if (!ok) fail++; }
    static String r(double conf, double st, double en, String w) {
        return "{\"result\":[{\"conf\":" + conf + ",\"end\":" + en + ",\"start\":" + st + ",\"word\":\"" + w + "\"}],\"text\":\"" + w + "\"}";
    }
    public static void main(String[] a) {
        eq(WakeGate.accept(r(0.98, 1.0, 1.6, "jarvis")), true, "clear jarvis");
        eq(WakeGate.accept(r(0.4, 1.0, 1.6, "jarvis")), false, "low confidence (noise)");
        eq(WakeGate.accept(r(0.99, 1.0, 1.05, "jarvis")), false, "too short click");
        eq(WakeGate.accept(r(0.99, 1.0, 3.5, "jarvis")), false, "too long");
        eq(WakeGate.accept(r(0.99, 1.0, 1.6, "travis")), false, "travis no longer wakes");
        eq(WakeGate.accept(r(0.99, 1.0, 1.6, "[unk]")), false, "unk");
        eq(WakeGate.accept("{\"result\":[{\"conf\":0.9,\"end\":1.0,\"start\":0.5,\"word\":\"[unk]\"},{\"conf\":0.95,\"end\":2.0,\"start\":1.3,\"word\":\"jarvis\"}],\"text\":\"[unk] jarvis\"}"), true, "hey jarvis");
        eq(WakeGate.accept("{\"result\":[{\"conf\":0.9,\"end\":1.0,\"start\":0.5,\"word\":\"[unk]\"},{\"conf\":0.9,\"end\":1.5,\"start\":1.1,\"word\":\"[unk]\"},{\"conf\":0.95,\"end\":2.0,\"start\":1.6,\"word\":\"jarvis\"}]}"), false, "chatter with jarvis in sentence");
        eq(WakeGate.accept("{\"text\":\"jarvis\"}"), true, "text only fallback");
        eq(WakeGate.accept("{\"text\":\"\"}"), false, "empty");
        eq(WakeGate.accept(null), false, "null");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
