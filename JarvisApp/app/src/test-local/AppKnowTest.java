import com.jarvis.assistant.AppParse;
import com.jarvis.assistant.AppParse.*;
import com.jarvis.assistant.Knowledge;
import java.util.*;

public class AppKnowTest {
    static int fail = 0;
    static void eq(Object g, Object w, String t) { boolean ok = String.valueOf(g).equals(String.valueOf(w)); System.out.println((ok ? "OK   " : "FAIL ") + t + " -> " + g); if (!ok) fail++; }
    static String k(String s) { Cmd c = AppParse.parse(s); return c.kind + (c.arg.isEmpty() ? "" : "|" + c.arg + (c.body.isEmpty() ? "" : "|" + c.body)); }
    public static void main(String[] a) {
        eq(k("navigate to india gate"), "NAVIGATE|india gate", "nav1");
        eq(k("india gate ka rasta batao"), "NAVIGATE|india gate", "nav2");
        eq(k("station tak navigate karo"), "NAVIGATE|station", "nav3");
        eq(k("paas me petrol pump batao"), "NEARBY|petrol pump", "nearby");
        eq(k("spotify par arijit singh chalao"), "SPOTIFY|arijit singh", "spotify");
        eq(k("arijit singh spotify par chalao"), "SPOTIFY|arijit singh", "spotify2");
        eq(k("spotify par music play karo"), "SPOTIFY_RESUME", "spotify generic");
        eq(k("spotify pe gaana chalao"), "SPOTIFY_RESUME", "spotify gaana");
        eq(k("spotify chalao"), "SPOTIFY_RESUME", "spotify only");
        eq(k("spotify par koi gaana bajao"), "SPOTIFY_RESUME", "spotify koi");
        eq(k("pause karo"), "MEDIA_PAUSE", "pause");
        eq(k("next gaana"), "MEDIA_NEXT", "next");
        eq(k("pichla gaana"), "MEDIA_PREV", "prev");
        eq(k("resume"), "MEDIA_PLAY", "resume");
        eq(k("selfie lo"), "SELFIE", "selfie");
        eq(k("photo kheecho"), "CAMERA", "camera");
        eq(k("email bhejo rahul@gmail.com kal milte hain"), "EMAIL|rahul@gmail.com|kal milte hain", "email");
        eq(k("time kya hua"), "NONE", "none time");
        eq(k("albert einstein kaun the"), "NONE", "none gk");
        eq(k("youtube par gaana chalao"), "NONE", "none yt");
        eq(k("call father"), "NONE", "none call");
        List<String> lines = Arrays.asList("31 Dec - wifi password ghar ka hai sunshine123", "31 Dec - doodh lana", "Task: bijli ka bill bharna", "naam: vikrant");
        eq(Knowledge.search("wifi password kya hai", lines, 3), "[31 Dec - wifi password ghar ka hai sunshine123]", "search wifi");
        eq(Knowledge.search("bijli bill", lines, 3), "[Task: bijli ka bill bharna]", "search bill");
        eq(Knowledge.search("rocket science", lines, 3), "[]", "no match");
        eq(Knowledge.isSearchCommand("mere notes me wifi password dhundo"), true, "cmd");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
