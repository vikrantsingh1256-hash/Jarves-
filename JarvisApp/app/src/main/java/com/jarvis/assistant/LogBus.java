package com.jarvis.assistant;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Service se screen tak baatchit pahunchane ka chhota raasta. Sab kuch main thread par. */
public final class LogBus {
    public interface Listener {
        void onLine(String who, String text);
        void onState(String state);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<String[]> LINES = new ArrayList<>();
    private static Listener listener;
    private static String state = "Band hai";

    private LogBus() {}

    public static void post(String who, String text) {
        MAIN.post(() -> {
            LINES.add(new String[]{who, text});
            while (LINES.size() > 100) LINES.remove(0);
            if (listener != null) listener.onLine(who, text);
        });
    }

    public static void state(String s) {
        MAIN.post(() -> {
            state = s;
            if (listener != null) listener.onState(s);
        });
    }

    public static void setListener(Listener l) { listener = l; }
    public static List<String[]> lines() { return LINES; }
    public static String state() { return state; }
}
