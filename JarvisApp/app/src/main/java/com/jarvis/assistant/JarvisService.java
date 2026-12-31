package com.jarvis.assistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.SpeechService;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Jarvis ki background service.
 *
 * Do mode:
 *  - "naam" mode: chhota offline model (Vosk) bina kisi beep ke sirf "Jarvis" sunta hai.
 *    Naam sunte hi Jarvis "Ji Sir?" bolta hai, phir EK baar Google mic khulta hai aapki baat ke liye.
 *  - "button" mode: mic bilkul band. Notification ya app me "Bolo" dabane par hi mic khulta hai.
 */
public class JarvisService extends Service implements RecognitionListener, TextToSpeech.OnInitListener {

    public static final String EXTRA_CMD = "cmd";
    public static final String ACTION_STOP = "com.jarvis.assistant.STOP";
    public static final String ACTION_LISTEN = "com.jarvis.assistant.LISTEN";
    public static final String ACTION_MODE = "com.jarvis.assistant.MODE";
    private static final String CHANNEL = "jarvis_listen";
    private static final String GRAMMAR = "[\"jarvis\", \"jervis\", \"[unk]\"]";

    public static volatile boolean running = false;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable speakSafety = this::doneSpeaking;

    private SharedPreferences prefs;
    private Brain brain;
    private TextToSpeech tts;
    private boolean ttsReady = false, speaking = false, stopped = false;
    private boolean listenAfterSpeak = false;

    // Google mic (sirf command ke liye, ek baar)
    private SpeechRecognizer google;
    private boolean commandListening = false;

    // Vosk (naam sunne ke liye, bina beep)
    private Model voskModel;
    private org.vosk.SpeakerModel spkModel;
    private boolean enrolling = false;
    private final java.util.List<double[]> enrollVecs = SpeakerAuth.newList();
    private SpeechService wakeService;
    private boolean downloading = false;

    static JarvisService instance;
    private String lastPhoneState = "";

    /** Doosri service (notification listener) se bulwane ke liye. */
    static void announce(String text) {
        JarvisService s = instance;
        if (s == null || s.stopped) return;
        s.main.post(() -> { if (!s.speaking && !s.commandListening) s.say(text); });
    }

    private final android.content.BroadcastReceiver phoneReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String st = i.getStringExtra(android.telephony.TelephonyManager.EXTRA_STATE);
            if (st == null || st.equals(lastPhoneState)) return;
            lastPhoneState = st;
            if (!android.telephony.TelephonyManager.EXTRA_STATE_RINGING.equals(st)) return;
            if (!prefs.getBoolean("call_announce", true)) return;
            String num = i.getStringExtra(android.telephony.TelephonyManager.EXTRA_INCOMING_NUMBER);
            String who = Calls.nameFor(JarvisService.this, num);
            announce(who != null ? who + " ka call aa raha hai, Sir." : "Kisi ka call aa raha hai, Sir.");
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        instance = this;
        try { registerReceiver(phoneReceiver, new android.content.IntentFilter("android.intent.action.PHONE_STATE")); } catch (Exception ignored) { }
        prefs = getSharedPreferences(Brain.PREFS, MODE_PRIVATE);
        brain = new Brain(this);
        startAsForeground();
        tts = new TextToSpeech(this, this);
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            google = SpeechRecognizer.createSpeechRecognizer(this);
            google.setRecognitionListener(this);
        }
        idle();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startAsForeground();
        if (intent != null) {
            String a = intent.getAction();
            if (ACTION_STOP.equals(a)) { stopSelf(); return START_NOT_STICKY; }
            if (ACTION_LISTEN.equals(a)) listenForCommand(false);
            if (ACTION_MODE.equals(a)) { stopWake(); idle(); }
            String cmd = intent.getStringExtra(EXTRA_CMD);
            if (cmd != null && !cmd.trim().isEmpty()) process(cmd.trim());
        }
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        stopped = true;
        instance = null;
        try { unregisterReceiver(phoneReceiver); } catch (Exception ignored) { }
        running = false;
        main.removeCallbacksAndMessages(null);
        stopWake();
        if (google != null) { try { google.destroy(); } catch (Exception ignored) { } }
        if (tts != null) tts.shutdown();
        worker.shutdownNow();
        LogBus.state("Band hai");
        super.onDestroy();
    }

    private boolean nameMode() { return prefs.getBoolean("name_mode", true); }

    /** Kuch nahi ho raha: naam mode me chupchaap naam suno, button mode me mic band. */
    private void idle() {
        if (stopped || speaking || commandListening) return;
        if (nameMode()) startWake();
        else LogBus.state("Mic band hai — \"Bolo\" dabaiye");
    }

    // ---------------- Notification ----------------
    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Jarvis", NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, JarvisService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent talk = PendingIntent.getService(this, 2,
                new Intent(this, JarvisService.class).setAction(ACTION_LISTEN), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setContentTitle("Jarvis taiyaar hai")
                .setContentText(prefs.getBoolean("name_mode", true) ? "\"Jarvis\" boliye ya Bolo dabaiye" : "Bolo dabaiye")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, android.R.drawable.ic_btn_speak_now), "🎤 Bolo", talk).build())
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Band karo", stop).build())
                .build();
        if (Build.VERSION.SDK_INT >= 30) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(1, n);
    }

    // ---------------- Naam sunna (Vosk, offline, bina beep) ----------------
    private void startWake() {
        if (wakeService != null || stopped) return;
        if (!WakeModel.ready(this)) { downloadModel(); return; }
        worker.execute(() -> {
            try {
                if (voskModel == null) voskModel = new Model(WakeModel.dir(this).getAbsolutePath());
                Recognizer rec = new Recognizer(voskModel, 16000.0f, GRAMMAR);
                rec.setWords(true);   // har shabd ka confidence aur samay chahiye (galat jaagne se bachne ke liye)
                if ((lockOn() || enrolling) && SpkModel.ready(this)) {
                    try {
                        if (spkModel == null) spkModel = new org.vosk.SpeakerModel(SpkModel.dir(this).getAbsolutePath());
                        rec.setSpeakerModel(spkModel);
                    } catch (Throwable t) {
                        LogBus.post("bot", "Awaaz pehchanne wala model khul nahi paya, isliye lock abhi kaam nahi karega.");
                    }
                }
                main.post(() -> {
                    if (stopped || speaking || commandListening || wakeService != null || !nameMode()) return;
                    try {
                        wakeService = new SpeechService(rec, 16000.0f);
                        wakeService.startListening(wakeListener);
                        LogBus.state("Sun raha hoon — \"Jarvis\" boliye");
                    } catch (Exception e) {
                        wakeService = null;
                        LogBus.post("bot", "Naam sunne wala mic shuru nahi hua. App band karke dobara chalu kijiye.");
                    }
                });
            } catch (Exception e) {
                LogBus.post("bot", "Naam pehchanne wala model khul nahi paya. App me 'Model dobara download karo' dabaiye.");
            }
        });
    }

    private void stopWake() {
        if (wakeService != null) {
            try { wakeService.stop(); wakeService.shutdown(); } catch (Exception ignored) { }
            wakeService = null;
        }
    }

    private final org.vosk.android.RecognitionListener wakeListener = new org.vosk.android.RecognitionListener() {
        @Override public void onPartialResult(String hyp) { }
        @Override public void onResult(String hyp) { check(hyp, true); }
        @Override public void onFinalResult(String hyp) { }
        @Override public void onError(Exception e) { main.post(() -> { stopWake(); main.postDelayed(JarvisService.this::idle, 2000); }); }
        @Override public void onTimeout() { }

        private void check(String json, boolean isFinal) {
            if (json == null) return;
            if (!WakeGate.accept(json)) return;                                       // shor / halchal / kam bharosa
            if (System.currentTimeMillis() - lastWakeMs < 4000) return;               // abhi abhi jaaga tha
            if (enrolling) { if (isFinal) main.post(() -> enrollSample(SpeakerAuth.parseSpk(json))); return; }
            if (lockOn() && isFinal) {
                double[] profile = SpeakerAuth.decode(prefs.getString("voice_profile", ""));
                double[] v = SpeakerAuth.parseSpk(json);
                if (profile != null && v != null) {
                    double d = SpeakerAuth.distance(profile, v);
                    LogBus.state(String.format(Locale.ENGLISH, "Awaaz match: %.2f (limit %.2f)", d, SpeakerAuth.THRESHOLD));
                    if (d > SpeakerAuth.THRESHOLD) {
                        LogBus.post("bot", String.format(Locale.ENGLISH, "Ye aapki awaaz nahi lagi (%.2f), isliye nahi jaaga.", d));
                        return;
                    }
                }
            } else if (lockOn()) {
                return;   // lock me sirf poora (final) result dekha jaata hai
            }
            main.post(JarvisService.this::onWake);
        }
    };

    private boolean lockOn() { return prefs.getBoolean("voice_lock", false); }

    private void startEnroll() {
        if (!SpkModel.ready(this)) {
            LogBus.post("bot", "Awaaz pehchanne ka chhota model download kar raha hoon, Sir…");
            worker.execute(() -> {
                try {
                    SpkModel.download(this, pct -> { });
                    main.post(this::startEnroll);
                } catch (Exception e) {
                    LogBus.post("bot", "Awaaz model download nahi hua (" + e.getMessage() + "). Internet check kijiye.");
                }
            });
            return;
        }
        enrolling = true;
        enrollVecs.clear();
        stopWake();
        startWake();
        LogBus.state("Teen baar \"Jarvis\" boliye (1/3)");
    }

    private void enrollSample(double[] v) {
        if (!enrolling) return;
        if (v == null) { LogBus.post("bot", "Awaaz ka nishaan nahi mila, dobara Jarvis boliye."); return; }
        enrollVecs.add(v);
        if (enrollVecs.size() < SpeakerAuth.ENROLL_SAMPLES) {
            LogBus.state("Aur boliye \"Jarvis\" (" + (enrollVecs.size() + 1) + "/3)");
            return;
        }
        double[] avg = SpeakerAuth.average(enrollVecs);
        enrolling = false;
        prefs.edit().putString("voice_profile", SpeakerAuth.encode(avg)).putBoolean("voice_lock", true).apply();
        stopWake();
        LogBus.post("bot", "Aapki awaaz yaad kar li, Sir. Ab sirf aap Jarvis ko jaga sakte hain.");
        say("Aapki awaaz yaad kar li, Sir. Ab sirf aap Jarvis ko jaga sakte hain.");
    }

    private volatile long lastWakeMs = 0;

    private void onWake() {
        if (wakeService == null) return;   // pehle hi jaag chuka
        lastWakeMs = System.currentTimeMillis();
        stopWake();
        LogBus.state("Ji Sir? Boliye…");
        listenAfterSpeak = true;
        say("Ji Sir?");
    }

    private void downloadModel() {
        if (downloading) return;
        downloading = true;
        LogBus.state("Naam pehchanne ka model download ho raha hai…");
        LogBus.post("bot", "Pehli baar ek chhota offline model (~40 MB) download ho raha hai. Iske baad naam sunna bina internet aur bina beep ke chalega.");
        worker.execute(() -> {
            try {
                WakeModel.download(this, pct -> { if (pct >= 0) LogBus.state("Model download: " + pct + "%"); });
                LogBus.post("bot", "Model taiyaar hai. Ab \"Jarvis\" boliye.");
                main.post(() -> { downloading = false; idle(); });
            } catch (Exception e) {
                main.post(() -> {
                    downloading = false;
                    LogBus.post("bot", "Model download nahi hua (" + e.getMessage() + "). Internet check karke Jarvis band karke dobara chalu kijiye. Tab tak \"Bolo\" button se baat kijiye.");
                    LogBus.state("Mic band hai — \"Bolo\" dabaiye");
                });
            }
        });
    }

    // ---------------- Command sunna (Google, sirf ek baar) ----------------
    private void listenForCommand(boolean afterWake) {
        if (google == null) {
            LogBus.post("bot", "Is phone me awaaz pehchanne wali service nahi mili. Play Store se 'Google' app update kijiye.");
            return;
        }
        if (speaking) { tts.stop(); speaking = false; }
        stopWake();
        commandListening = true;
        LogBus.state("Boliye, Sir… 🎤");
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName())
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, prefs.getBoolean("offline_voice", false));
        try {
            google.cancel();
            google.startListening(i);
        } catch (Exception e) {
            commandListening = false;
            idle();
        }
    }

    @Override public void onResults(Bundle b) {
        commandListening = false;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        String heard = (r != null && !r.isEmpty()) ? r.get(0).trim() : "";
        String after = Parse.afterWake(heard);          // "Jarvis time kya hai" bhi chalega
        if (after != null) heard = after;
        if (heard.isEmpty()) { say("Kuch sunai nahi diya, Sir."); return; }
        process(heard);
    }

    @Override public void onError(int error) {
        commandListening = false;
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            LogBus.post("bot", "Mic ki permission nahi hai. App khol kar mic allow kijiye.");
            idle();
            return;
        }
        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
            say("Kuch sunai nahi diya, Sir.");
            return;
        }
        LogBus.post("bot", "Mic me dikkat aayi (error " + error + "). Dobara koshish kijiye.");
        main.postDelayed(this::idle, 1000);
    }

    // ---------------- Kaam karna ----------------
    private void process(String cmd) {
        LogBus.post("you", cmd);
        LogBus.state("Soch raha hoon…");
        worker.execute(() -> {
            Brain.Reply r = brain.handle(cmd);
            main.post(() -> {
                if (r.intent != null) launch(r.intent);
                if (r.callNumber != null) {
                    if (Calls.place(this, r.callNumber) == Calls.Result.DIALER_ONLY)
                        LogBus.post("bot", "Call ki permission nahi hai, isliye dial pad khola hai, Sir. App kholkar Phone ki permission dijiye.");
                }
                if (r.enrollVoice) { LogBus.post("bot", r.text); say(r.text); main.postDelayed(this::startEnroll, 4000); return; }
                if (r.listenNext) listenAfterSpeak = true;   // haan/nahi sunne ke liye mic dobara
                LogBus.post("bot", r.text);
                say(r.text);
                if (r.stop) main.postDelayed(this::stopSelf, 2500);
            });
        });
    }

    private void launch(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            LogBus.post("bot", "Ye khul nahi paya. App me 'Apps kholne ki permission' on kijiye.");
        }
        offerTapToOpen(i);   // MIUI background se khulne na de to ye notification dabane se khul jayega
    }

    /** Heads-up notification: seedha khulne ki koshish (full-screen) aur na khule to ek tap me khul jaye. */
    private void offerTapToOpen(Intent i) {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (android.os.Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel("jarvis_open") == null) {
                android.app.NotificationChannel ch = new android.app.NotificationChannel("jarvis_open", "Jarvis ne kholne ko kaha", android.app.NotificationManager.IMPORTANCE_HIGH);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, (int) (System.nanoTime() & 0xffff), new Intent(i),
                    android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
            android.app.Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, "jarvis_open") : new android.app.Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Jarvis")
                    .setContentText("Agar app nahi khula to yahan dabaiye")
                    .setContentIntent(pi).setFullScreenIntent(pi, true).setAutoCancel(true).setTimeoutAfter(20000);
            nm.notify(7771, b.build());
        } catch (Exception ignored) { }
    }

    // ---------------- Bolna ----------------
    @Override public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) return;
        if (tts.setLanguage(new Locale("en", "IN")) < 0) tts.setLanguage(Locale.US);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { main.post(JarvisService.this::doneSpeaking); }
            @Override public void onError(String id) { main.post(JarvisService.this::doneSpeaking); }
        });
        ttsReady = true;
    }

    private void say(String text) {
        if (!ttsReady) { doneSpeakingLater(0); return; }
        speaking = true;
        stopWake();                                         // bolte waqt apni awaaz na sune
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "j" + System.nanoTime());
        doneSpeakingLater(Math.min(25000, 2000 + text.length() * 90L));
    }

    private void doneSpeakingLater(long ms) {
        main.removeCallbacks(speakSafety);
        main.postDelayed(speakSafety, ms);
    }

    private void doneSpeaking() {
        main.removeCallbacks(speakSafety);
        speaking = false;
        if (listenAfterSpeak) { listenAfterSpeak = false; listenForCommand(true); }
        else idle();
    }

    // Google RecognitionListener ke baaki methods
    @Override public void onReadyForSpeech(Bundle params) { }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onRmsChanged(float rmsdB) { }
    @Override public void onBufferReceived(byte[] buffer) { }
    @Override public void onEndOfSpeech() { }
    @Override public void onPartialResults(Bundle partialResults) { }
    @Override public void onEvent(int eventType, Bundle params) { }
}
