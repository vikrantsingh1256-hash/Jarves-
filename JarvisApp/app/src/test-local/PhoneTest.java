import com.jarvis.assistant.PhoneParse;
import com.jarvis.assistant.PhoneParse.*;

public class PhoneTest {
    static int fail = 0;
    static void eq(Object got, Object want, String w) {
        boolean ok = got.equals(want);
        System.out.println((ok ? "OK   " : "FAIL ") + w + " -> " + got);
        if (!ok) fail++;
    }
    static Kind k(String s) { return PhoneParse.parse(s).kind; }
    public static void main(String[] a) {
        Cmd c = PhoneParse.parse("subah 6:30 baje alarm laga do");
        eq(c.kind + " " + c.hour + ":" + c.minute, "ALARM 6:30", "alarm subah");
        c = PhoneParse.parse("shaam 5 baje alarm lagao");
        eq(c.kind + " " + c.hour + ":" + c.minute, "ALARM 17:0", "alarm shaam");
        c = PhoneParse.parse("set alarm for 7 am");
        eq(c.kind + " " + c.hour, "ALARM 7", "alarm 7 am");
        c = PhoneParse.parse("5 minute ka timer lagao");
        eq(c.kind + " " + c.seconds, "TIMER 300", "timer");
        c = PhoneParse.parse("10 minute baad yaad dilana chai banani hai");
        eq(c.kind + " " + c.seconds + " " + c.text, "TIMER 600 chai banani hai", "remind");
        eq(k("brightness badhao"), Kind.BRIGHT_UP, "bright up");
        eq(k("brightness kam karo"), Kind.BRIGHT_DOWN, "bright down");
        eq(k("wifi on karo"), Kind.WIFI, "wifi");
        eq(k("bluetooth chalu karo"), Kind.BLUETOOTH, "bt");
        eq(k("phone silent kar do"), Kind.SOUND_SILENT, "silent");
        eq(k("vibrate mode karo"), Kind.SOUND_VIBRATE, "vibrate");
        eq(k("silent hatao"), Kind.SOUND_NORMAL, "normal");
        c = PhoneParse.parse("whatsapp par rahul ko message bhejo main der se aaunga");
        eq(c.kind + "|" + c.name + "|" + c.text, "WHATSAPP|rahul|main der se aaunga", "whatsapp");
        c = PhoneParse.parse("rahul ko whatsapp karo kal milte hain");
        eq(c.kind + "|" + c.name + "|" + c.text, "WHATSAPP|rahul|kal milte hain", "whatsapp2");
        c = PhoneParse.parse("task add doodh lana");
        eq(c.kind + "|" + c.text, "TASK_ADD|doodh lana", "task add");
        eq(k("mere tasks batao"), Kind.TASK_LIST, "task list");
        c = PhoneParse.parse("task 2 done");
        eq(c.kind + " " + c.index, "TASK_DONE 2", "task done");
        eq(k("time kya hua hai"), Kind.NONE, "none time");
        eq(k("albert einstein kaun the"), Kind.NONE, "none gk");
        eq(k("torch chalu karo"), Kind.NONE, "none torch");
        eq(k("youtube kholo"), Kind.NONE, "none app");
        eq(k("call father"), Kind.NONE, "none call");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        System.exit(fail == 0 ? 0 : 1);
    }
}
