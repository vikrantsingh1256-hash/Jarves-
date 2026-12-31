import com.jarvis.assistant.BriefParse;
import com.jarvis.assistant.BriefParse.Kind;
import java.util.*;

public class BriefTest {
    static int fail = 0;
    static void eq(Object g, Object w, String t) { boolean ok = String.valueOf(g).equals(String.valueOf(w)); System.out.println((ok ? "OK   " : "FAIL ") + t + " -> " + g); if (!ok) fail++; }
    public static void main(String[] a) {
        eq(BriefParse.parse("good morning jarvis"), Kind.MORNING, "gm");
        eq(BriefParse.parse("aaj ka plan batao"), Kind.MORNING, "plan");
        eq(BriefParse.parse("good night"), Kind.NIGHT, "gn");
        eq(BriefParse.parse("time kya hua"), Kind.NONE, "none");
        String t = BriefParse.build(Kind.MORNING, "Vikrant", "Thursday, 31 December 2026", 80, false, Arrays.asList("doodh lana", "bill bharna"), 2);
        eq(t.contains("Suprabhat Vikrant") && t.contains("2 task hain") && t.contains("doodh lana") && t.contains("2 note"), true, "morning text");
        String n = BriefParse.build(Kind.NIGHT, "", "", 15, false, new ArrayList<String>(), 0);
        eq(n.contains("Shubh ratri Sir") && n.contains("charger") && n.contains("Koi task baaki nahi"), true, "night text");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
