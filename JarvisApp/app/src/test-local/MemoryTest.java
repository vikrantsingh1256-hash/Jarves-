import com.jarvis.assistant.MemoryParse;
import com.jarvis.assistant.MemoryParse.*;
import java.util.List;

public class MemoryTest {
    static int fail = 0;
    static void eq(Object g, Object w, String t) { boolean ok = String.valueOf(g).equals(String.valueOf(w)); System.out.println((ok ? "OK   " : "FAIL ") + t + " -> " + g); if (!ok) fail++; }
    static String k(String s) { Cmd c = MemoryParse.parse(s); return c.kind + (c.kind == Kind.LEARN || c.kind == Kind.RECALL_ONE ? "|" + c.key + "|" + c.value : ""); }
    public static void main(String[] a) {
        eq(k("mera naam vikrant hai"), "LEARN|naam|vikrant", "naam");
        eq(k("main delhi me rehta hoon"), "LEARN|shehar|delhi", "shehar");
        eq(k("mujhe cricket pasand hai"), "LEARN|pasand|cricket", "pasand");
        eq(k("meri favourite film sholay hai"), "LEARN|pasandida film|sholay", "fav");
        eq(k("mera naam kya hai"), "RECALL_ONE|naam|", "recall one");
        eq(k("mere baare me kya pata hai"), "RECALL_ALL", "recall all");
        eq(k("mere baare me sab bhool jao"), "FORGET_ALL", "forget");
        eq(k("albert einstein kaun the"), "NONE", "none gk");
        eq(k("time kya hua"), "NONE", "none time");
        String st = MemoryParse.put("", "naam", "vikrant");
        st = MemoryParse.put(st, "shehar", "delhi");
        st = MemoryParse.put(st, "naam", "vikrant singh");
        eq(MemoryParse.get(st, "naam"), "vikrant singh", "update");
        eq(MemoryParse.describe(st), "naam: vikrant singh. shehar: delhi.", "describe");
        eq(MemoryParse.splitCommands("torch jalao aur volume kam karo"), "[torch jalao, volume kam karo]", "multi");
        eq(MemoryParse.splitCommands("tom aur jerry kaun the"), "null", "no hijack");
        eq(MemoryParse.splitCommands("torch jalao"), "null", "single");
        eq(MemoryParse.splitCommands("5 minute ka timer lagao phir torch band karo"), "[5 minute ka timer lagao, torch band karo]", "timer+torch");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
