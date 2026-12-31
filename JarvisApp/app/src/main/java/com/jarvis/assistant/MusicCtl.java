package com.jarvis.assistant;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.content.ComponentName;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Online ho to YouTube par seedha video chalata hai, offline ho to phone ke gaane. Background thread par chalao. */
final class MusicCtl {
    private MusicCtl() {}

    private static final String[] PREFERRED = {"com.spotify.music", "com.google.android.apps.youtube.music", "com.jio.media.jiobeats",
            "com.gaana", "com.amazon.mp3", "com.google.android.music", "com.miui.player", "com.google.android.youtube"};

    /** Gemini jaisa: jo music app phone me pehle se "connected" (media session) hai use seedha play kehna. */
    private static Brain.Reply viaSession(Context ctx, MusicParse.Cmd c) {
        if (!AppCtl.notifAccess(ctx)) return null;
        try {
            MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> all = msm.getActiveSessions(new ComponentName(ctx, JarvisNotifService.class));
            MediaController pick = null;
            for (String pkg : PREFERRED) {
                for (MediaController mc : all) if (pkg.equals(mc.getPackageName())) { pick = mc; break; }
                if (pick != null) break;
            }
            if (pick == null && !all.isEmpty()) pick = all.get(0);
            if (pick == null) return null;
            String app = appName(ctx, pick.getPackageName());
            if (c.query.isEmpty()) {
                pick.getTransportControls().play();
                return new Brain.Reply(app + " par gaana chalu kar diya, Sir.");
            }
            pick.getTransportControls().playFromSearch(c.query, new Bundle());
            return new Brain.Reply(app + " par " + c.query + " chala raha hoon, Sir.");
        } catch (Exception e) {
            return null;
        }
    }

    private static String appName(Context ctx, String pkg) {
        try { return ctx.getPackageManager().getApplicationLabel(ctx.getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (Exception e) { return pkg; }
    }

    static Brain.Reply run(Context ctx, MusicParse.Cmd c, boolean online) {
        if (!c.youtubeOnly && !c.localOnly) {
            Brain.Reply sr = viaSession(ctx, c);
            if (sr != null) return sr;
            if (c.query.isEmpty()) {
                // jaise Gemini: "music play karo" -> jo bhi music app hai usme chalao
                Intent any = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                        .putExtra(android.app.SearchManager.QUERY, "")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (any.resolveActivity(ctx.getPackageManager()) != null)
                    return new Brain.Reply("Music app me gaana chala raha hoon, Sir.", any);
            }
        }
        boolean wantLocal = c.localOnly || !online;
        if (!wantLocal && c.query.isEmpty() && !c.youtubeOnly && hasAudioPermission(ctx)) wantLocal = true;   // "gaana chalao": phone ka gaana
        if (!wantLocal) {
            String q = c.query.isEmpty() ? "latest hindi songs" : c.query;
            String id = youtubeFirstVideo(q);
            Intent i = id != null
                    ? new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + id))
                    : new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return new Brain.Reply(id != null ? "YouTube par " + q + " chala raha hoon, Sir."
                    : "YouTube par " + q + " ka search khol raha hoon, Sir. Video aap chun lijiye.", i);
        }
        if (!hasAudioPermission(ctx))
            return new Brain.Reply("Phone ke gaane chalane ke liye app kholkar Music ki permission dijiye, Sir.");
        Song s = findLocal(ctx, c.query);
        if (s == null) {
            return new Brain.Reply(c.query.isEmpty() ? "Phone me koi gaana nahi mila, Sir."
                    : "Phone me " + c.query + " naam ka gaana nahi mila, Sir." + (online ? "" : " Internet aane par YouTube se chala dunga."));
        }
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(s.uri, "audio/*")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return new Brain.Reply("Phone se " + s.title + " chala raha hoon, Sir.", i);
    }

    static boolean hasAudioPermission(Context ctx) {
        String p = Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_AUDIO" : Manifest.permission.READ_EXTERNAL_STORAGE;
        return ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private static final class Song { Uri uri; String title; }

    private static Song findLocal(Context ctx, String query) {
        List<String> words = MusicParse.words(query);
        Uri base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        StringBuilder sel = new StringBuilder(MediaStore.Audio.Media.IS_MUSIC + "!=0");
        List<String> args = new ArrayList<>();
        for (String w : words) {
            sel.append(" AND (").append(MediaStore.Audio.Media.TITLE).append(" LIKE ? OR ").append(MediaStore.Audio.Media.ARTIST)
                    .append(" LIKE ? OR ").append(MediaStore.Audio.Media.ALBUM).append(" LIKE ? OR ").append(MediaStore.Audio.Media.DISPLAY_NAME).append(" LIKE ?)");
            for (int k = 0; k < 4; k++) args.add("%" + w + "%");
        }
        List<Song> all = new ArrayList<>();
        try (Cursor cur = ctx.getContentResolver().query(base, new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE},
                sel.toString(), args.toArray(new String[0]), null)) {
            while (cur != null && cur.moveToNext() && all.size() < 200) {
                Song s = new Song();
                s.uri = ContentUris.withAppendedId(base, cur.getLong(0));
                s.title = cur.getString(1);
                all.add(s);
            }
        } catch (Exception e) {
            return null;
        }
        return all.isEmpty() ? null : all.get(new Random().nextInt(all.size()));
    }

    /** YouTube ke search page se pehla video ka ID (internet chahiye). */
    private static String youtubeFirstVideo(String q) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL("https://www.youtube.com/results?sp=EgIQAQ%253D%253D&search_query=" + Uri.encode(q)).openConnection();
            con.setConnectTimeout(6000);
            con.setReadTimeout(8000);
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
            con.setRequestProperty("Accept-Language", "en-IN,en;q=0.9");
            if (con.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"))) {
                char[] buf = new char[8192];
                int n;
                while ((n = r.read(buf)) > 0 && sb.length() < 600_000) {
                    sb.append(buf, 0, n);
                    String id = MusicParse.firstVideoId(sb.toString());
                    if (id != null) return id;
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
