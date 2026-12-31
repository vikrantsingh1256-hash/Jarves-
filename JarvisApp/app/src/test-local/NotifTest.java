import com.jarvis.assistant.NotifLog;
import com.jarvis.assistant.NotifLog.Kind;

public class NotifTest {
    static int fail = 0;
    static void eq(Object g, Object w, String t) { boolean ok = String.valueOf(g).equals(String.valueOf(w)); System.out.println((ok ? "OK   " : "FAIL ") + t + " -> " + g); if (!ok) fail++; }
    public static void main(String[] a) {
        eq(NotifLog.parse("notifications padho"), Kind.READ, "read");
        eq(NotifLog.parse("koi message aaya"), Kind.READ, "msg aaya");
        eq(NotifLog.parse("notification bolna chalu karo"), Kind.SPEAK_ON, "speak on");
        eq(NotifLog.parse("notification bolna band karo"), Kind.SPEAK_OFF, "speak off");
        eq(NotifLog.parse("notifications clear karo"), Kind.CLEAR, "clear");
        eq(NotifLog.parse("call announce band karo"), Kind.CALL_OFF, "call off");
        eq(NotifLog.parse("call ka naam batao"), Kind.CALL_ON, "call on");
        eq(NotifLog.parse("call father"), Kind.NONE, "call father not hijacked");
        eq(NotifLog.parse("time kya hua"), Kind.NONE, "none");
        eq(NotifLog.skip("com.whatsapp", "Rahul", "hi", false, false, "x"), false, "keep wa");
        eq(NotifLog.skip("com.whatsapp", "Rahul", "hi", true, false, "x"), true, "skip ongoing");
        eq(NotifLog.skip("com.android.systemui", "a", "b", false, false, "x"), true, "skip systemui");
        eq(NotifLog.skip("com.google.android.dialer", "a", "b", false, false, "x"), true, "skip dialer");
        eq(NotifLog.skip("com.foo", "", "", false, false, "x"), true, "skip empty");
        NotifLog.clear(); NotifLog.add("WhatsApp", "Rahul", "kaha ho?"); NotifLog.add("Gmail", "Bank", "statement");
        eq(NotifLog.recent(5), "[Gmail par Bank: statement, WhatsApp par Rahul: kaha ho?]", "recent");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
