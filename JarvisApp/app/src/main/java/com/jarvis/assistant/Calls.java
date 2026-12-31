package com.jarvis.assistant;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.telecom.TelecomManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Contact dhoondhna aur asli phone call lagana. */
public final class Calls {
    private Calls() {}

    public static final class Contact {
        public final String name, number;
        Contact(String n, String num) { name = n; number = num; }
    }

    public static boolean hasContactsPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasCallPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Naam (ya uske rishte wale naam: father=papa=dad...) se contact dhoondho. Behtar match pehle. */
    public static List<Contact> find(Context ctx, String name) {
        List<Contact> out = new ArrayList<>();
        ContentResolver cr = ctx.getContentResolver();
        String[] aliases = CallParse.aliases(name);
        for (String alias : aliases) {
            try (Cursor cur = cr.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER},
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                    new String[]{"%" + alias + "%"}, null)) {
                if (cur == null) continue;
                while (cur.moveToNext()) {
                    String n = cur.getString(0), num = cur.getString(1);
                    if (n == null || num == null) continue;
                    String clean = num.replaceAll("[^0-9+]", "");
                    if (clean.length() < 5) continue;
                    boolean dup = false;
                    for (Contact c : out) if (c.number.equals(clean)) { dup = true; break; }
                    if (!dup) out.add(new Contact(n.trim(), clean));
                }
            } catch (Exception ignored) { }
            if (!out.isEmpty() && alias.equals(name.toLowerCase(Locale.ROOT))) break;   // seedha naam mila to wahi kaafi
        }
        // sabse chhota (yaani sabse sahi) naam pehle
        out.sort((a, b) -> Integer.compare(a.name.length(), b.name.length()));
        return out;
    }

    public enum Result { PLACED, DIALER_ONLY, FAILED }

    /** Permission ho to seedha call, warna dial pad me number bhar ke. */
    public static Result place(Context ctx, String number) {
        String clean = number.replaceAll("[^0-9+]", "");
        if (clean.isEmpty()) return Result.FAILED;
        Uri uri = Uri.fromParts("tel", clean, null);
        if (hasCallPermission(ctx)) {
            try {
                ((TelecomManager) ctx.getSystemService(Context.TELECOM_SERVICE)).placeCall(uri, new Bundle());
                return Result.PLACED;
            } catch (Exception ignored) { }
            try {
                ctx.startActivity(new Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return Result.PLACED;
            } catch (Exception ignored) { }
        }
        try {
            ctx.startActivity(new Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return Result.DIALER_ONLY;
        } catch (Exception e) {
            return Result.FAILED;
        }
    }

    /** Number se contact ka naam; na mile (ya permission na ho) to null. */
    public static String nameFor(Context ctx, String number) {
        if (number == null || number.isEmpty() || !hasContactsPermission(ctx)) return null;
        try (Cursor cur = ctx.getContentResolver().query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) { }
        return null;
    }
}
