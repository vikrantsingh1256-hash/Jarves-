package com.jarvis.assistant;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Awaaz pehchanne wala chhota model (Vosk speaker, ~13 MB).
 * Pehli baar internet se ek hi baar download hota hai, phir hamesha phone par hi chalta hai.
 */
public final class SpkModel {
    private SpkModel() {}

    static final String NAME = "vosk-model-spk-0.4";
    static final String URL_ZIP = "https://alphacephei.com/vosk/models/" + NAME + ".zip";

    public interface Progress { void onProgress(int percent); }

    static File dir(Context c) { return new File(c.getFilesDir(), NAME); }

    static boolean ready(Context c) { return new File(dir(c), ".ready").exists(); }

    /** Background thread par chalao. */
    static void download(Context c, Progress p) throws IOException {
        File base = c.getFilesDir();
        HttpURLConnection con = (HttpURLConnection) new URL(URL_ZIP).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(30000);
        if (con.getResponseCode() != 200) throw new IOException("HTTP " + con.getResponseCode());
        long total = con.getContentLengthLong();
        String baseCanon = base.getCanonicalPath() + File.separator;
        long done = 0; int last = -1;
        try (InputStream raw = new BufferedInputStream(con.getInputStream());
             CountingStream counted = new CountingStream(raw);
             ZipInputStream zip = new ZipInputStream(counted)) {
            ZipEntry e;
            byte[] buf = new byte[65536];
            while ((e = zip.getNextEntry()) != null) {
                File out = new File(base, e.getName());
                if (!out.getCanonicalPath().startsWith(baseCanon)) throw new IOException("bad zip entry");
                if (e.isDirectory()) { out.mkdirs(); continue; }
                File parent = out.getParentFile();
                if (parent != null) parent.mkdirs();
                try (OutputStream os = new FileOutputStream(out)) {
                    int n;
                    while ((n = zip.read(buf)) > 0) {
                        os.write(buf, 0, n);
                        done = counted.count;
                        int pct = total > 0 ? (int) (done * 100 / total) : -1;
                        if (pct != last && p != null) { last = pct; p.onProgress(pct); }
                    }
                }
            }
        } finally {
            con.disconnect();
        }
        if (!new File(dir(c), "final.ext.raw").exists() && !new File(dir(c), "mfcc.conf").exists())
            throw new IOException("model incomplete");
        new File(dir(c), ".ready").createNewFile();
    }

    private static final class CountingStream extends java.io.FilterInputStream {
        long count;
        CountingStream(InputStream in) { super(in); }
        @Override public int read() throws IOException { int b = super.read(); if (b >= 0) count++; return b; }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len); if (n > 0) count += n; return n;
        }
    }
}
