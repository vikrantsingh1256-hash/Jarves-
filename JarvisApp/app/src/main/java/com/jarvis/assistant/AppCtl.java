package com.jarvis.assistant;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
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
            case SPOTIFY:
                i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/" + Uri.encode(c.arg)));
                return new Brain.Reply("Spotify par " + c.arg + " dhundh raha hoon, Sir.", fresh(i));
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
}
