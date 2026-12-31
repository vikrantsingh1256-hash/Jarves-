package com.jarvis.assistant;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Jarvis ka dimaag: pehle phone ke commands, phir online AI (Gemini). Background thread par chalao. */
public class Brain {

    public static class Reply {
        public final String text;
        public Intent intent;      // koi app/link kholna ho to
        public boolean stop;       // "so jao" -> service band
        public String callNumber;  // asli call lagani ho to number
        public boolean listenNext; // jawab ke baad dobara mic kholo (haan/nahi ke liye)
        public boolean enrollVoice; // owner ki awaaz sikhani hai
        Reply(String text) { this.text = text; }
        Reply(String text, Intent intent) { this.text = text; this.intent = intent; }
    }

    static final String PREFS = "jarvis";
    static final String SYSTEM = "You are JARVIS, a smart, witty personal AI assistant like Iron Man's JARVIS, "
            + "running on the user's Android phone. Address the user as Sir. Reply in the same language the user "
            + "uses (Hindi, English or Hinglish in Roman script). Keep answers short, 1-3 sentences, because they "
            + "are spoken aloud. No markdown, no emojis.";

    private final Context ctx;
    private final SharedPreferences prefs;
    private final List<String[]> history = new ArrayList<>();
    private String pendingCallNumber;   // "haan" ka intezar
    private String pendingCallLabel;

    public Brain(Context c) {
        ctx = c.getApplicationContext();
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private boolean on(String key) { return Features.on(prefs, key); }
    private Reply off(String key) { return new Reply(Features.offText(key)); }

    public Reply handle(String raw) {
        if (Parse.has(Parse.norm(raw), "settings kholo", "setting kholo", "settings dikhao", "jarvis settings", "features band chalu", "सेटिंग"))
            return new Reply("Jarvis ki settings khol raha hoon, Sir.", new Intent(ctx, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        String s = Parse.norm(raw);
        Reply conf = confirmation(s);
        if (conf != null) return conf;
        Reply safe = safetyAndCalls(s, raw);
        if (safe != null) return safe;
        List<String> multi = on(Features.MULTI) ? MemoryParse.splitCommands(raw) : null;
        if (multi != null) {
            StringBuilder text = new StringBuilder();
            Intent last = null;
            for (String part : multi) {
                Reply pr = handle(part);
                if (pr.callNumber != null || pr.listenNext || pr.enrollVoice) return pr;   // sensitive kaam akele hi
                if (pr.intent != null) last = pr.intent;
                text.append(pr.text).append(' ');
            }
            return new Reply(text.toString().trim(), last);
        }
        AppParse.Cmd ac = AppParse.parse(raw);
        if (ac.kind != AppParse.Kind.NONE) {
            if (!on(Features.APPS)) return off(Features.APPS);
            Reply ar = AppCtl.run(ctx, ac);
            if (ar != null) return ar;
        }
        if (Knowledge.isSearchCommand(raw)) return on(Features.KNOW) ? knowledgeReply(raw, true) : off(Features.KNOW);
        NotifLog.Kind nk = NotifLog.parse(raw);
        if (nk != NotifLog.Kind.NONE) return on(Features.NOTIF) ? notifications(nk) : off(Features.NOTIF);
        BriefParse.Kind bk = BriefParse.parse(raw);
        if (bk != BriefParse.Kind.NONE) {
            if (!on(Features.BRIEF)) return off(Features.BRIEF);
            BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
            List<String> tl = new ArrayList<>();
            for (String x : prefs.getString("tasks", "").split("\n")) if (!x.trim().isEmpty()) tl.add(x);
            String notesAll = prefs.getString("notes", "");
            int notes = notesAll.isEmpty() ? 0 : notesAll.split("\n").length;
            return new Reply(BriefParse.build(bk, MemoryParse.get(prefs.getString("facts", ""), "naam"),
                    new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(new Date()),
                    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), bm.isCharging(), tl, notes));
        }
        MemoryParse.Cmd mc = MemoryParse.parse(raw);
        if (mc.kind != MemoryParse.Kind.NONE) return on(Features.MEMORY) ? memory(mc) : off(Features.MEMORY);
        Reply vl = voiceLock(s);
        if (vl != null) return vl;
        PhoneParse.Cmd pc = PhoneParse.parse(raw);
        if (pc.kind != PhoneParse.Kind.NONE) {
            String fk = pc.kind == PhoneParse.Kind.WHATSAPP ? Features.WHATSAPP
                    : (pc.kind == PhoneParse.Kind.TASK_ADD || pc.kind == PhoneParse.Kind.TASK_LIST || pc.kind == PhoneParse.Kind.TASK_DONE || pc.kind == PhoneParse.Kind.TASK_CLEAR) ? Features.TASKS : Features.PHONE;
            if (!on(fk)) return off(fk);
            Reply pr = PhoneCtl.run(ctx, prefs, pc);
            if (pr != null) return pr;
        }
        Reply r = local(s, raw);
        if (r != null) return r;
        if (!isOnline()) {
            Reply kr = on(Features.KNOW) ? knowledgeReply(raw, false) : null;
            if (kr != null) return kr;
            return new Reply("Abhi internet nahi hai, Sir. Offline me time, date, calculator, torch, notes aur apps kholna chalta hai.");
        }
        try {
            return new Reply(askGemini(raw));
        } catch (IllegalStateException e) {
            return new Reply("Online jawab ke liye app khol kar Gemini key daaliye, Sir.");
        } catch (IOException e) {
            String m = String.valueOf(e.getMessage());
            if (m.contains("429")) return new Reply("Gemini ki free limit abhi poori ho gayi. Thodi der baad poochhiye.");
            if (m.contains("400") || m.contains("403")) {
                String why = m.contains(":") ? m.substring(m.indexOf(':') + 1).trim() : "";
                String hint;
                String lower = why.toLowerCase(Locale.ROOT);
                if (lower.contains("api key not valid") || lower.contains("api_key_invalid"))
                    hint = "Ye key galat hai. aistudio.google.com/apikey se nayi key banakar poori copy kijiye.";
                else if (lower.contains("has not been used") || lower.contains("disabled") || lower.contains("service_disabled"))
                    hint = "Is key ke project me Generative Language API band hai. AI Studio se nayi key banaiye.";
                else if (lower.contains("restrict") || lower.contains("referer") || lower.contains("android client"))
                    hint = "Ye key kisi app tak seemit hai. AI Studio se bani bina rok-tok wali key daaliye.";
                else
                    hint = "App me key check kijiye.";
                return new Reply("Gemini ne key nahi maani. " + hint + (why.isEmpty() ? "" : " (Google ka jawab: " + why + ")"));
            }
            if (m.contains("404")) return new Reply("Gemini model ka naam galat hai. App me model badaliye.");
            return new Reply("Internet se jawab nahi aa paya. Dobara poochhiye.");
        } catch (Exception e) {
            return new Reply("Jawab samajh nahi aaya. Dobara poochhiye.");
        }
    }

    // ---------------- Notes / yaaddasht me se jawab ----------------
    private Reply knowledgeReply(String raw, boolean explicit) {
        List<String> lines = new ArrayList<>();
        for (String x : prefs.getString("notes", "").split("\n")) if (!x.trim().isEmpty()) lines.add(x.trim());
        for (String x : prefs.getString("tasks", "").split("\n")) if (!x.trim().isEmpty()) lines.add("Task: " + x.trim());
        for (String x : prefs.getString("facts", "").split("\n")) if (x.contains("=")) lines.add(x.replace("=", ": "));
        String q = raw.replaceFirst("(?i)^\\s*(jarvis\\s+)?(mere notes (me|mein)|notes (me|mein) (dhundo|search|dekho)|notes se batao|search my notes|meri yaaddasht (me|mein))\\s*", "");
        List<String> found = Knowledge.search(q.isEmpty() ? raw : q, lines, 3);
        if (found.isEmpty())
            return explicit ? new Reply("Aapke notes me iske baare me kuch nahi mila, Sir.") : null;
        StringBuilder b = new StringBuilder(explicit ? "Notes me ye mila: " : "Internet nahi hai, par aapke notes me ye mila: ");
        for (String f : found) b.append(f).append(". ");
        return new Reply(b.toString().trim());
    }

    // ---------------- Notification aur call batana ----------------
    private boolean notifAccess() {
        String enabled = android.provider.Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        return enabled != null && enabled.contains(ctx.getPackageName());
    }

    private Reply notifications(NotifLog.Kind k) {
        switch (k) {
            case CALL_ON:
                prefs.edit().putBoolean("call_announce", true).apply();
                return new Reply("Ab call aane par main naam bataunga, Sir. (Naam ke liye Contacts, aur number ke liye Phone ki permission chahiye.)");
            case CALL_OFF:
                prefs.edit().putBoolean("call_announce", false).apply();
                return new Reply("Call ka naam bolna band kar diya.");
            case CLEAR:
                NotifLog.clear();
                return new Reply("Notifications ki list saaf kar di.");
            default: break;
        }
        if (!notifAccess()) {
            Intent i = new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return new Reply("Notifications padhne ke liye settings me Jarvis ko ijazat dijiye, Sir. Wahi khol raha hoon.", i);
        }
        if (k == NotifLog.Kind.SPEAK_ON) {
            prefs.edit().putBoolean("notif_speak", true).apply();
            return new Reply("Theek hai Sir, ab naya notification aate hi bolunga. Band karne ke liye boliye: notification bolna band karo.");
        }
        if (k == NotifLog.Kind.SPEAK_OFF) {
            prefs.edit().putBoolean("notif_speak", false).apply();
            return new Reply("Notification apne aap bolna band kar diya.");
        }
        List<String> r = NotifLog.recent(4);
        if (r.isEmpty()) return new Reply("Abhi koi naya notification nahi hai, Sir.");
        StringBuilder b = new StringBuilder("Aapke " + r.size() + " naye notification: ");
        for (int i = 0; i < r.size(); i++) b.append(i + 1).append(". ").append(r.get(i)).append(". ");
        return new Reply(b.toString().trim());
    }

    // ---------------- Aapke baare me yaaddasht ----------------
    private Reply memory(MemoryParse.Cmd c) {
        String facts = prefs.getString("facts", "");
        switch (c.kind) {
            case LEARN:
                prefs.edit().putString("facts", MemoryParse.put(facts, c.key, c.value)).apply();
                return new Reply("Yaad kar liya, Sir: " + c.key + " - " + c.value + ".");
            case RECALL_ONE: {
                String v = MemoryParse.get(facts, c.key);
                return new Reply(v == null ? "Ye mujhe abhi nahi pata, Sir. Bata dijiye, main yaad rakhunga." : c.key + " hai: " + v + ".");
            }
            case RECALL_ALL:
                return new Reply(facts.isEmpty() ? "Abhi mujhe aapke baare me kuch yaad nahi hai, Sir." : "Mujhe aapke baare me ye yaad hai: " + MemoryParse.describe(facts));
            case FORGET_ALL:
                prefs.edit().remove("facts").apply();
                return new Reply("Aapke baare me sab bhool gaya, Sir.");
            default:
                return null;
        }
    }

    // ---------------- Owner ki awaaz (Siri jaisa lock) ----------------
    private Reply voiceLock(String s) {
        boolean voice = Parse.has(s, "awaaz", "aawaz", "voice", "आवाज़", "आवाज");
        if (!voice) return null;
        if (Parse.has(s, "sikho", "seekho", "yaad karo", "pehchano", "pehchan lo", "register", "setup", "set up", "enroll", "train", "सीखो", "याद करो", "पहचानो")
                && Parse.has(s, "meri", "my", "mera", "मेरी")) {
            Reply r = new Reply("Theek hai Sir. Ab teen baar, thoda ruk ruk kar, Jarvis boliye.");
            r.enrollVoice = true;
            return r;
        }
        if (Parse.has(s, "lock", "लॉक")) {
            if (Parse.has(s, "band", "off", "hatao", "hata do", "disable", "बंद")) {
                prefs.edit().putBoolean("voice_lock", false).apply();
                return new Reply("Awaaz lock band kar diya. Ab koi bhi Jarvis ko jaga sakta hai.");
            }
            if (Parse.has(s, "on", "chalu", "lagao", "laga do", "enable", "चालू")) {
                if (SpeakerAuth.decode(prefs.getString("voice_profile", "")) == null)
                    return new Reply("Pehle bataiye: meri awaaz sikho. Tab lock chalu hoga.");
                prefs.edit().putBoolean("voice_lock", true).apply();
                return new Reply("Awaaz lock chalu. Ab sirf aapki awaaz par Jarvis jaagega. Dobara sunne ke liye Jarvis band karke chalu kijiye.");
            }
        }
        if (Parse.has(s, "profile", "purani", "bhool", "delete", "mita") && Parse.has(s, "meri", "my", "mera")) {
            prefs.edit().remove("voice_profile").putBoolean("voice_lock", false).apply();
            return new Reply("Aapki awaaz ka record mita diya, aur lock band hai.");
        }
        return null;
    }

    // ---------------- Phone ke commands (offline bhi) ----------------
    private Reply local(String s, String raw) {
        Date now = new Date();

        if (Parse.has(s, "so jao", "band ho jao", "stop listening", "sunna band karo")) {
            Reply r = new Reply("Theek hai Sir, main so raha hoon.");
            r.stop = true;
            return r;
        }
        if (Parse.has(s, "time", "samay", "kitne baje", "baje"))
            return new Reply("Abhi " + new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(now) + " ho rahe hain, Sir.");
        if (Parse.has(s, "date", "tarikh", "aaj kya din", "aaj kaun sa din"))
            return new Reply("Aaj " + new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(now) + " hai.");

        Double c = Parse.calc(s);
        if (c != null) return new Reply("Jawab hai " + Parse.fmt(c) + ".");

        if (isTorchCommand(s)) {
            boolean on = !Parse.has(s, "off", "band", "bandh", "bujhao", "bujha", "bujha do", "बंद", "बुझाओ", "बन्द");
            return new Reply(torch(on) ? (on ? "Torch on kar di." : "Torch band kar di.") : "Is phone me torch nahi chal payi.");
        }
        if (Parse.has(s, "volume", "awaaz", "aawaz")) {
            boolean up = Parse.has(s, "badhao", "up", "tez", "zyada", "increase");
            boolean down = Parse.has(s, "kam", "down", "dheere", "ghatao", "decrease");
            if (up || down) {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                for (int i = 0; i < 3; i++)
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
                return new Reply(up ? "Awaaz badha di." : "Awaaz kam kar di.");
            }
        }
        if (Parse.has(s, "battery", "charging")) {
            BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
            int pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            return new Reply("Battery " + pct + "% hai" + (bm.isCharging() ? " aur charging ho rahi hai." : "."));
        }

        if (s.startsWith("note ") || s.startsWith("yaad rakho") || s.startsWith("remember ")) {
            String note = raw.replaceFirst("(?i)^\\s*(note|yaad rakho|remember)\\s*:?\\s*", "").trim();
            if (note.isEmpty()) return new Reply("Kya note karun, Sir?");
            String all = prefs.getString("notes", "");
            String line = new SimpleDateFormat("d MMM", Locale.ENGLISH).format(now) + " - " + note;
            prefs.edit().putString("notes", all.isEmpty() ? line : all + "\n" + line).apply();
            return new Reply("Note save kar liya.");
        }
        if (Parse.has(s, "notes padho", "mere notes", "read notes", "notes batao")) {
            String all = prefs.getString("notes", "");
            if (all.isEmpty()) return new Reply("Abhi koi note nahi hai.");
            String[] lines = all.split("\n");
            StringBuilder b = new StringBuilder("Aapke notes: ");
            for (int i = Math.max(0, lines.length - 5); i < lines.length; i++) b.append(lines[i]).append(". ");
            return new Reply(b.toString().trim());
        }
        if (Parse.has(s, "notes delete", "notes mitao", "notes clear")) {
            prefs.edit().remove("notes").apply();
            return new Reply("Saare notes mita diye.");
        }

        MusicParse.Cmd music = MusicParse.parse(raw);
        if (music != null) return on(Features.MUSIC) ? MusicCtl.run(ctx, music, isOnline()) : off(Features.MUSIC);
        String q = Parse.searchQuery(s);
        if (q != null) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)));
            return new Reply("Google par " + q + " dhoondh raha hoon.", i);
        }

        String app = Parse.appName(s);
        if (app != null) {
            Intent launch = findApp(app);
            if (launch != null) return new Reply(cap(app) + " khol raha hoon, Sir.", launch);
            if (app.split(" ").length <= 2) return new Reply(cap(app) + " naam ki app phone me nahi mili.");
        }

        if (Parse.has(s, "online ho", "internet hai", "mode kya"))
            return new Reply(isOnline() ? "Main online hoon, Sir." : "Main offline hoon, Sir.");
        if (Parse.has(s, "sab bhool jao", "clear memory")) {
            history.clear();
            return new Reply("Baatchit bhool gaya, Sir.");
        }
        if (Parse.has(s, "help", "kya kar sakte ho", "kya kya kar sakte ho"))
            return new Reply("Main time, date, hisaab, torch, awaaz, battery, notes, apps kholna, YouTube aur Google search kar sakta hoon. Naam ya number bolkar call bhi lagata hoon. Alarm, timer, yaad dilana, WhatsApp message (aap Send dabate hain), brightness, silent mode aur tasks bhi sambhalta hoon. SOS boliye to alarm bajega aur contacts ko location jayegi. Scam check karo bolkar message jaanch sakta hoon. Baaki sawaal internet se jawab deta hoon.");
        return null;
    }

    // ---------------- Torch ke bahut saare naam ----------------
    static boolean isTorchCommand(String s) { return Parse.isTorch(s); }

    // ---------------- Haan / Nahi (call ki pushti) ----------------
    private Reply confirmation(String s) {
        if (pendingCallNumber == null) return null;
        String number = pendingCallNumber, label = pendingCallLabel;
        pendingCallNumber = null;
        pendingCallLabel = null;
        if (Parse.has(s, "haan", "han", "ha", "haa", "yes", "yeah", "ok", "okay", "theek hai", "thik hai", "ji", "ji haan", "bilkul",
                "laga do", "lagao", "kar do", "kardo", "call karo", "हाँ", "हां", "हा", "जी", "ठीक है")) {
            Reply r = new Reply(label + " ko call laga raha hoon, Sir.");
            r.callNumber = number;
            return r;
        }
        if (Parse.has(s, "nahi", "nahin", "no", "nope", "mat", "cancel", "ruko", "rehne do", "chhodo", "नहीं", "मत", "रुको", "रहने दो"))
            return new Reply("Theek hai Sir, call nahi laga raha.");
        return null;   // kuch aur bola — naya command maan lo
    }

    // ---------------- SOS, emergency contact, scam check, call ----------------
    private Reply safetyAndCalls(String s, String raw) {
        SafetyParse.Parsed p = SafetyParse.parse(raw);
        if (p.kind != SafetyParse.Kind.NONE && !on(Features.SAFETY)) return off(Features.SAFETY);
        switch (p.kind) {
            case SOS: return new Reply(Safety.startSos(ctx));
            case CANCEL_SOS:
                return new Reply(Safety.cancelSos() ? "SOS band kar diya, Sir. Achha hua ki aap theek hain." : "Abhi koi SOS chalu nahi hai, Sir.");
            case ADD_CONTACT: return new Reply(Safety.addContact(ctx, p.payload));
            case LIST_CONTACTS: return new Reply(Safety.listContacts(ctx));
            case CLEAR_CONTACTS: return new Reply(Safety.clearContacts(ctx));
            case SCAM_CHECK: return new Reply(scamReply(p.payload));
            default: break;
        }
        CallParse.Req req = CallParse.parse(s);
        if (req == null) return null;
        if (!on(Features.CALLS)) return off(Features.CALLS);
        if (req.number != null) return askCall(null, req.number);
        if (req.name == null) {
            Reply r = new Reply("Kise call karna hai, Sir? Naam ya poora number boliye.");
            r.listenNext = true;
            return r;
        }
        if (!Calls.hasContactsPermission(ctx))
            return new Reply("Contact dhundhne ke liye app kholkar Contacts ki permission dijiye, Sir. Tab tak number bolkar bhi call kar sakte hain.");
        List<Calls.Contact> found = Calls.find(ctx, req.name);
        if (found.isEmpty())
            return new Reply(req.name + " naam ka contact nahi mila, Sir. Naam English me bolkar dekhiye, ya number bolkar bataiye.");
        Calls.Contact c = found.get(0);
        return askCall(c.name, c.number, found.size() - 1);
    }

    private Reply askCall(String name, String number) { return askCall(name, number, 0); }

    private Reply askCall(String name, String number, int others) {
        pendingCallNumber = number;
        pendingCallLabel = name != null ? name : spaced(number);
        String more = others > 0 ? " (is naam ke " + others + " aur contact bhi hain)" : "";
        String text = name != null
                ? name + " (" + number + ") ko call lagaun, Sir?" + more + " Haan ya nahi boliye."
                : spaced(number) + " par call lagaun, Sir? Haan ya nahi boliye.";
        Reply r = new Reply(text);
        r.listenNext = true;
        return r;
    }

    private static String spaced(String n) {
        StringBuilder b = new StringBuilder();
        for (char c : n.toCharArray()) { if (b.length() > 0) b.append(' '); b.append(c); }
        return b.toString();
    }

    private static String scamReply(String message) {
        if (message == null || message.trim().isEmpty())
            return "Jo message check karna hai wo scam check ke baad boliye, Sir.";
        SafetyParse.Scam v = SafetyParse.scam(message);
        String why = v.reasons.isEmpty() ? "" : " Wajah: " + String.join("; ", v.reasons) + ".";
        switch (v.level()) {
            case "HIGH": return "Savdhan Sir! Ye message scam lagta hai." + why + " OTP ya PIN kisi ko mat batao aur link mat kholo.";
            case "MEDIUM": return "Ye message sandigdh hai, Sir." + why + " Bina jaanch link ya number par bharosa mat karo.";
            case "LOW": return "Thoda sandigdh hai, Sir." + why + " Savdhani rakhiye.";
            default: return "Koi bada khatre ka sanket nahi mila, Sir. Phir bhi OTP ya PIN kisi ko mat batana.";
        }
    }

    private Intent findApp(String name) {
        PackageManager pm = ctx.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
        String best = null; int bestScore = -1;
        for (ResolveInfo ri : apps) {
            String label = String.valueOf(ri.loadLabel(pm)).toLowerCase(Locale.ROOT).trim();
            String pkg = ri.activityInfo.packageName;
            int score = -1;
            if (label.equals(name)) score = 1000;
            else if (label.replace(" ", "").equals(name.replace(" ", ""))) score = 900;
            else if (label.startsWith(name)) score = 500 - label.length();
            else if (label.contains(name)) score = 400 - label.length();
            else if (name.contains(label) && label.length() >= 3) score = 100 + label.length();
            if (score > bestScore) { bestScore = score; best = pkg; }
        }
        return best == null ? null : pm.getLaunchIntentForPackage(best);
    }

    private boolean torch(boolean on) {
        try {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            for (String id : cm.getCameraIdList()) {
                Boolean flash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) { cm.setTorchMode(id, on); return true; }
            }
        } catch (Exception ignored) { }
        return false;
    }

    boolean isOnline() {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = cm.getActiveNetwork();
        if (n == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(n);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    // ---------------- Online AI ----------------
    private String askGemini(String q) throws Exception {
        String key = prefs.getString("key", "").trim();
        if (key.isEmpty()) throw new IllegalStateException("no key");
        String chosen = prefs.getString("model", "gemini-2.5-flash").trim();
        // Ek model ka free quota bhar jaye (429) ya naam na mile (404/503) to agla model try karo.
        List<String> models = new ArrayList<>();
        if (!chosen.isEmpty()) models.add(chosen);
        for (String m : new String[]{"gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-2.5-flash-lite"})
            if (!models.contains(m)) models.add(m);
        IOException last = null;
        for (String model : models) {
            try {
                return askGeminiModel(q, key, model);
            } catch (IOException e) {
                last = e;
                String m = String.valueOf(e.getMessage());
                if (!(m.contains("404") || m.contains("429") || m.contains("503") || m.contains("500"))) throw e;
            }
        }
        throw last != null ? last : new IOException("HTTP 404");
    }

    private String askGeminiModel(String q, String key, String model) throws Exception {

        JSONArray contents = new JSONArray();
        for (String[] h : history) contents.put(turn(h[0], h[1]));
        contents.put(turn("user", q));
        JSONObject body = new JSONObject()
                .put("system_instruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", SYSTEM + MemoryParse.forAi(prefs.getString("facts", ""))))))
                .put("contents", contents);

        URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("x-goog-api-key", key);
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setDoOutput(true);
        try (OutputStream os = c.getOutputStream()) { os.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        int code = c.getResponseCode();
        String resp = readAll(code < 400 ? c.getInputStream() : c.getErrorStream());
        c.disconnect();
        if (code >= 400) throw new IOException("HTTP " + code + ": " + googleError(resp));

        String text = new JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                .replace("*", "").trim();
        history.add(new String[]{"user", q});
        history.add(new String[]{"model", text});
        while (history.size() > 20) history.remove(0);
        return text;
    }

    /** Google ke error body se asli wajah ("API key not valid", "API has not been used"...) nikalo. */
    private static String googleError(String resp) {
        try {
            JSONObject e = new JSONObject(resp).getJSONObject("error");
            String msg = e.optString("message", "").replaceAll("\\s+", " ").trim();
            String st = e.optString("status", "");
            String out = (st.isEmpty() ? "" : st + " - ") + msg;
            return out.length() > 160 ? out.substring(0, 160) : out;
        } catch (Exception ex) {
            return "";
        }
    }

    private static JSONObject turn(String role, String text) throws Exception {
        return new JSONObject().put("role", role).put("parts", new JSONArray().put(new JSONObject().put("text", text)));
    }

    private static String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) b.append(line);
        }
        return b.toString();
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
