import com.jarvis.assistant.MusicParse;

public class MusicTest {
    static int fail = 0;
    static void eq(Object g, Object w, String t) { boolean ok = String.valueOf(g).equals(String.valueOf(w)); System.out.println((ok ? "OK   " : "FAIL ") + t + " -> " + g); if (!ok) fail++; }
    static String d(String s) { MusicParse.Cmd c = MusicParse.parse(s); return c == null ? "null" : "[" + c.query + "]" + (c.youtubeOnly ? "Y" : "") + (c.localOnly ? "L" : ""); }
    public static void main(String[] a) {
        eq(d("youtube pe hanuman chalisa chalao"), "[hanuman chalisa]Y", "yt hanuman");
        eq(d("youtube par kesariya gaana chalao"), "[kesariya]Y", "yt kesariya");
        eq(d("music play karo"), "[]", "generic music");
        eq(d("gaana bajao"), "[]", "generic gaana");
        eq(d("play arijit singh songs"), "[arijit singh]", "play arijit");
        eq(d("arijit singh ke gaane chalao"), "[arijit singh]", "gaane chalao");
        eq(d("mere phone ke gaane chalao"), "[]L", "local");
        eq(d("hanuman chalisa lagao"), "[hanuman chalisa]", "lagao");
        eq(d("ac chalao"), "null", "ac not music");
        eq(d("fan chalu karo"), "null", "fan not music");
        eq(d("torch chalao"), "null", "torch single word");
        eq(d("time kya hua"), "null", "none");
        eq(d("albert einstein kaun the"), "null", "gk");
        eq(MusicParse.firstVideoId("xx \"videoId\":\"dQw4w9WgXcQ\",\"thumbnail\" yy"), "dQw4w9WgXcQ", "video id");
        eq(MusicParse.firstVideoId("no id here"), "null", "no id");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
