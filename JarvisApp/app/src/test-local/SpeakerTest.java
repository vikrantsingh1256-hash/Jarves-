import com.jarvis.assistant.SpeakerAuth;
import java.util.*;

public class SpeakerTest {
    static int fail = 0;
    static void ok(boolean c, String w) { System.out.println((c ? "OK   " : "FAIL ") + w); if (!c) fail++; }
    public static void main(String[] a) {
        double[] v = SpeakerAuth.parseSpk("{\"text\":\"jarvis\",\"spk\":[1.0,2.0,3.0,4.0,5.0,6.0,7.0,8.0],\"spk_frames\":120}");
        ok(v != null && v.length == 8 && v[7] == 8.0, "parse spk");
        ok(SpeakerAuth.parseSpk("{\"text\":\"jarvis\"}") == null, "no spk -> null");
        ok(SpeakerAuth.distance(v, v) < 1e-9, "same vector distance 0");
        double[] other = {8, 7, 6, 5, 4, 3, 2, 1};
        ok(SpeakerAuth.distance(v, other) > 0.3, "different vector far");
        double[] near = {1.1, 2.0, 2.9, 4.0, 5.1, 6.0, 7.0, 8.1};
        ok(SpeakerAuth.matches(v, near), "close vector matches");
        ok(!SpeakerAuth.matches(v, new double[]{-1, -2, -3, -4, -5, -6, -7, -8}), "opposite rejected");
        List<double[]> l = new ArrayList<>(); l.add(v); l.add(near);
        double[] avg = SpeakerAuth.average(l);
        ok(Math.abs(avg[0] - 1.05) < 1e-9, "average");
        double[] back = SpeakerAuth.decode(SpeakerAuth.encode(avg));
        ok(back != null && SpeakerAuth.distance(avg, back) < 1e-9, "encode/decode");
        ok(SpeakerAuth.decode("") == null && SpeakerAuth.decode("x,y") == null, "bad decode");
        ok(SpeakerAuth.distance(null, v) == 2.0, "null safe");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
