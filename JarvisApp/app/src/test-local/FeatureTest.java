import com.jarvis.assistant.CallParse;
import com.jarvis.assistant.SafetyParse;

/** Computer par chalane wala test: javac + java se (Android ki zarurat nahi). */
public class FeatureTest {
    static int fail = 0;
    static void eq(Object got, Object want, String what) {
        boolean ok = (got == null) ? want == null : got.equals(want);
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got);
        if (!ok) fail++;
    }
    static String name(String s) { CallParse.Req r = CallParse.parse(s); return r == null ? "<none>" : String.valueOf(r.name); }
    static String num(String s) { CallParse.Req r = CallParse.parse(s); return r == null ? "<none>" : String.valueOf(r.number); }

    public static void main(String[] a) {
        eq(name("call father"), "father", "call father");
        eq(name("father ko call karo"), "father", "father ko call karo");
        eq(name("call rahul"), "rahul", "call rahul");
        eq(name("mummy ko phone lagao"), "mummy", "mummy phone lagao");
        eq(name("राहुल को कॉल करो"), "राहुल", "devanagari");
        eq(num("call 98765 43210"), "9876543210", "digits grouped");
        eq(num("9876543210 par call karo"), "9876543210", "number first");
        eq(num("call kar do 9 8 7 6 5 4 3 2 1 0"), "9876543210", "kar do + spaced digits");
        eq(num("call nau aath saat chhe paanch char teen do ek zero"), "9876543210", "hindi digit words");
        eq(num("call double nine double eight double seven double six double five"), "9988776655", "double");
        eq(num("call nine eight seven six five four three two one zero"), "9876543210", "english digit words");
        eq(num("call 112"), "112", "112");
        eq(CallParse.parse("open youtube"), null, "not call");
        eq(CallParse.parse("video call karo rahul ko"), null, "video call");
        eq(CallParse.parse("remind me in 15 minutes to call office"), null, "reminder");
        eq(CallParse.parse("call history dikhao"), null, "call history");
        eq(name("call karo"), "null", "empty target");
        eq(CallParse.aliases("father")[1], "papa", "alias father");
        eq(CallParse.aliases("rahul")[0], "rahul", "alias plain");
        eq(SafetyParse.parse("SOS").kind, SafetyParse.Kind.SOS, "sos");
        eq(SafetyParse.parse("bachao bachao").kind, SafetyParse.Kind.SOS, "bachao");
        eq(SafetyParse.parse("help me").kind, SafetyParse.Kind.SOS, "help me");
        eq(SafetyParse.parse("open youtube").kind, SafetyParse.Kind.NONE, "normal");
        eq(SafetyParse.parse("emergency exit ka rasta batao mujhe is building ka please").kind, SafetyParse.Kind.NONE, "long sentence");
        eq(SafetyParse.parse("cancel sos").kind, SafetyParse.Kind.CANCEL_SOS, "cancel");
        SafetyParse.Parsed p = SafetyParse.parse("emergency contact add karo 98765 43210");
        eq(p.kind, SafetyParse.Kind.ADD_CONTACT, "add kind");
        eq(p.payload, "9876543210", "add number");
        eq(SafetyParse.parse("emergency contact hatao").kind, SafetyParse.Kind.CLEAR_CONTACTS, "clear");
        eq(SafetyParse.parse("emergency contact kaun kaun hai").kind, SafetyParse.Kind.LIST_CONTACTS, "list");
        eq(SafetyParse.parse("scam check karo lottery jeeti hai").kind, SafetyParse.Kind.SCAM_CHECK, "scam kind");
        eq(SafetyParse.scam("Urgent! KYC expire, abhi http://bit.ly/x par OTP daalo warna account block").level(), "HIGH", "scam high");
        eq(SafetyParse.scam("kal shaam 5 baje milte hain").level(), "NONE", "scam none");
        eq(SafetyParse.mask("9876543210"), "******3210", "mask");
        System.out.println(fail == 0 ? "\nSAB TEST PASS" : "\n" + fail + " FAIL");
        System.exit(fail);
    }
}
