package com.jarvis.assistant;

import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.os.Bundle;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.provider.MediaStore;

/** AppParse ke commands ke Intent banata hai. Email sirf draft banata hai, bhejna aap karte hain. */
final class AppCtl {
    private AppCtl() {}

    static Brain.Reply run(Context ctx, AppParse.Cmd c) {
        Intent i;
        switch (c.kind) {
            case NAVIGATE:
                i = new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(c.arg)));
                i.setPackage("com.google.android.apps.maps");
                if (i.resolveActivity(ctx.getPackageManager()) == null)
                    i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + Uri.encode(c.arg)));
                return new Brain.Reply(c.arg + " ka rasta Maps me khol raha hoon, Sir.", fresh(i));
            case NEARBY:
                i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(c.arg)));
                return new Brain.Reply("Aapke paas " + c.arg + " Maps me dhundh raha hoon.", fresh(i));
            case SPOTIFY: {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage("com.spotify.music");
                if (launch == null) return new Brain.Reply("Is phone me Spotify install nahi hai, Sir.");
                if (notifAccess(ctx)) {
                    // Spotify khol kar uske player ko seedha "ye gaana chalao" kehte hain
                    spotifyPlayLater(ctx, c.arg);
                    return new Brain.Reply("Spotify par " + c.arg + " chala raha hoon, Sir.", fresh(launch));
                }
                Intent play = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                        .setPackage("com.spotify.music")
                        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                        .putExtra(android.app.SearchManager.QUERY, c.arg);
                if (play.resolveActivity(ctx.getPackageManager()) != null)
                    return new Brain.Reply("Spotify par " + c.arg + " chalane ki koshish kar raha hoon, Sir. Na chale to boliye: notifications padho, aur settings me Jarvis ko ijazat dijiye.", fresh(play));
                i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/" + Uri.encode(c.arg)));
                return new Brain.Reply("Spotify par " + c.arg + " ka search khol raha hoon, Sir. Gaana aap chun lijiye.", fresh(i));
            }
            case SPOTIFY_RESUME: {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage("com.spotify.music");
                if (launch == null) return new Brain.Reply("Is phone me Spotify install nahi hai, Sir.");
                spotifyPlayLater(ctx, null);
                String extra = notifAccess(ctx) ? "" : " Agar gaana na chale, to boliye \"notifications padho\" aur settings me Jarvis ko ijazat dijiye, tab ye pakka chalega.";
                return new Brain.Reply("Spotify khol raha hoon, jo gaana pehle chal raha tha wahi chalu karta hoon, Sir." + extra, fresh(launch));
            }
            case MEDIA_PLAY:
                mediaKeyLater(ctx, KeyEvent.KEYCODE_MEDIA_PLAY, 0);
                return new Brain.Reply("Gaana chalu kar diya, Sir.");
            case MEDIA_PAUSE:
                mediaKeyLater(ctx, KeyEvent.KEYCODE_MEDIA_PAUSE, 0);
                return new Brain.Reply("Gaana roka, Sir.");
            case MEDIA_NEXT:
                mediaKeyLater(ctx, KeyEvent.KEYCODE_MEDIA_NEXT, 0);
                return new Brain.Reply("Agla gaana, Sir.");
            case MEDIA_PREV:
                mediaKeyLater(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0);
                return new Brain.Reply("Pichla gaana, Sir.");
            case CAMERA:
                return new Brain.Reply("Camera khol raha hoon, Sir.", fresh(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));
            case SELFIE:
                i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra("android.intent.extras.CAMERA_FACING", 1)
                        .putExtra("android.intent.extra.USE_FRONT_CAMERA", true);
                return new Brain.Reply("Selfie ke liye front camera khol raha hoon, Sir.", fresh(i));
            case EMAIL:
                i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + c.arg));
                if (!c.body.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, c.body);
                return new Brain.Reply(c.arg + " ke liye email ka draft khol diya. Bhejne ke liye aap Send dabaiye, Sir.", fresh(i));
            default:
                return null;
        }
    }

    private static Intent fresh(Intent i) { return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }

    /** Jo bhi music app abhi active hai (Spotify, YouTube Music...) use play/pause/next ka button dabana. */
    private static void mediaKeyLater(Context ctx, int key, long delayMs) {
        final Context app = ctx.getApplicationContext();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
            } catch (Exception ignored) { }
        }, delayMs);
    }

    static boolean notifAccess(Context ctx) {
        String e = android.provider.Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        return e != null && e.contains(ctx.getPackageName());
    }

    /**
     * Spotify khulne ke baad uske media session ko dhundh kar seedha play (ya naam se play) kehna.
     * Session na mile to media key ka sahara. 2.5 / 5 / 8 second par teen koshish.
     */
    private static void spotifyPlayLater(Context ctx, String query) {
        final Context app = ctx.getApplicationContext();
        final Handler h = new Handler(Looper.getMainLooper());
        final long[] delays = {2500, 5000, 8000};
        for (int n = 0; n < delays.length; n++) {
            final boolean last = n == delays.length - 1;
            final int attempt = n;
            h.postDelayed(() -> {
                if (spotifyDone[0]) return;
                boolean ok = false;
                try {
                    MediaSessionManager msm = (MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
                    for (MediaController mc : msm.getActiveSessions(new ComponentName(app, JarvisNotifService.class))) {
                        if ("com.spotify.music".equals(mc.getPackageName())) {
                            if (query != null) mc.getTransportControls().playFromSearch(query, new Bundle());
                            else mc.getTransportControls().play();
                            ok = true;
                            break;
                        }
                    }
                } catch (Exception ignored) { }
                if (ok) { spotifyDone[0] = true; return; }
                if (last || attempt == 1) mediaKeyLater(app, KeyEvent.KEYCODE_MEDIA_PLAY, 0);
            }, delays[n]);
        }
        spotifyDone[0] = false;
    }

    private static final boolean[] spotifyDone = {false};
}
