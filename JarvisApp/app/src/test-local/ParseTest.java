import com.jarvis.assistant.Parse;

/** Computer par chalane wala chhota test: javac + java se. */
public class ParseTest {
    static int fail = 0;
    static void eq(Object got, Object want, String what) {
        boolean ok = (got == null) ? want == null : got.equals(want);
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got);
        if (!ok) fail++;
    }
    public static void main(String[] a) {
        eq(Parse.afterWake("Jarvis time kya hai"), "time kya hai", "wake+command");
        eq(Parse.afterWake("hey Jarvis."), "", "sirf naam");
        eq(Parse.afterWake("kuch aur baat"), null, "naam nahi");
        eq(Parse.afterWake("जार्विस youtube kholo"), "youtube kholo", "hindi naam");
        eq(Parse.appName(Parse.norm("Open YouTube.")), "youtube", "open youtube");
        eq(Parse.appName(Parse.norm("WhatsApp kholo na")), "whatsapp", "whatsapp kholo");
        eq(Parse.appName(Parse.norm("play store open karo")), "play store", "play store");
        eq(Parse.appName(Parse.norm("time kya hai")), null, "no open");
        eq(Parse.playQuery("play arijit songs"), "arijit songs", "play");
        eq(Parse.playQuery("kesariya gaana youtube par chalao"), "kesariya gaana", "chalao");
        eq(Parse.searchQuery("search python tutorial"), "python tutorial", "search");
        eq(Parse.searchQuery("cricket score search karo"), "cricket score", "search karo");
        eq(Parse.fmt(Parse.calc("25 into 4 plus 10")), "110", "calc1");
        eq(Parse.fmt(Parse.calc("100 divided by 8 kitna hai")), "12.5", "calc2");
        eq(Parse.fmt(Parse.calc("(2+3)*4")), "20", "calc3");
        eq(Parse.calc("aaj ka din"), null, "not calc");
        eq(Parse.calc("2026"), null, "single number");
        eq(Parse.has("torch on karo", "torch"), true, "has");
        eq(Parse.has("flashlight", "flash"), false, "has boundary");
        System.out.println(fail == 0 ? "\nSAB TEST PASS" : "\n" + fail + " FAIL");
        System.exit(fail);
    }
}
