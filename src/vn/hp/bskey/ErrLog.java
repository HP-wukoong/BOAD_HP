package vn.hp.bskey;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;

/**
 * Tu phat hien & gui nhat ky loi.
 * - Ghi vao filesDir/errlog.jsonl (toi da ~150 dong), gui len Firebase /logs (chi ghi, khong ai doc cong khai),
 *   GitHub Action cua repo gom lai thanh Issue de chu so huu (va Claude) xem va sua.
 * - KHONG chua noi dung go, tru khi nguoi dung tu bat "kem tu dang go" (mac dinh tat).
 */
final class ErrLog {
    private static final String FILE = "errlog.jsonl";
    private static final int MAX_LINES = 150, MAX_PER_DAY = 40;
    private static volatile boolean flushing; private static volatile long lastTry;
    private static Context app;

    static void init(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try { log(app, "crash", e.getClass().getName() + ": " + e.getMessage(), stack(e), null); } catch (Throwable ignored) { }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    static boolean enabled(Context c) { return Prefs.sp(c).getBoolean("errlog", true); }
    static boolean withText(Context c) { return Prefs.sp(c).getBoolean("errlog_text", false); }

    static String stack(Throwable e) {
        StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w));
        String s = w.toString();
        return s.length() > 3500 ? s.substring(0, 3500) : s;
    }

    /** loi bat duoc (khong lam sap app) */
    static void caught(Context c, String where, Throwable e) {
        if (c == null || e == null) return;
        log(c, "caught:" + where, e.getClass().getName() + ": " + e.getMessage(), stack(e), null);
    }

    /** ghi mot su kien loi; info = thong tin them (app dich, che do...) */
    static synchronized void log(Context c, String kind, String msg, String detail, JSONObject info) {
        if (c == null || !enabled(c)) return;
        try {
            SharedPreferences sp = Prefs.sp(c);
            long day = System.currentTimeMillis() / 86400000L;
            int n = sp.getLong("el_day", 0) == day ? sp.getInt("el_n", 0) : 0;
            if (n >= MAX_PER_DAY && !"trace".equals(kind)) return;
            sp.edit().putLong("el_day", day).putInt("el_n", n + 1).commit();
            JSONObject o = info != null ? new JSONObject(info.toString()) : new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("kind", kind.length() > 38 ? kind.substring(0, 38) : kind);
            o.put("msg", msg == null ? "" : msg.length() > 600 ? msg.substring(0, 600) : msg);
            if (detail != null) o.put("detail", detail.length() > 3500 ? detail.substring(0, 3500) : detail);
            o.put("v", Updater.currentName(c));
            o.put("sdk", Build.VERSION.SDK_INT);
            o.put("dev", (Build.MANUFACTURER + " " + Build.MODEL).trim());
            o.put("id", Stats.deviceId(c).substring(0, 8));
            ArrayList<String> lines = read(c);
            lines.add(o.toString());
            while (lines.size() > MAX_LINES + 30) lines.remove(0);
            write(c, lines);
            if (!"crash".equals(kind)) soon(c);   // gui ngay (gom cac loi xay ra cung luc trong 1,5 giay)
        } catch (Throwable ignored) { }
    }

    private static final android.os.Handler H = new android.os.Handler(android.os.Looper.getMainLooper());
    private static Runnable soonR;
    private static void soon(final Context c) {
        if (soonR == null) soonR = new Runnable() { public void run() { flush(c); } };
        H.removeCallbacks(soonR); H.postDelayed(soonR, 1500);
    }

    /** gui cac dong dang cho len database (chay nen, toi da 10 phut/lan) */
    static void flush(Context ctx) {
        final Context c = ctx.getApplicationContext();
        if (flushing || !enabled(c)) return;
        final SharedPreferences sp = Prefs.sp(c);
        if (read(c).isEmpty()) return;
        flushing = true;
        new Thread(new Runnable() { public void run() {
            try {
                String db = Stats.dbUrl(sp);
                if (db.length() == 0) return;
                ArrayList<String> lines = read(c), left = new ArrayList<String>();
                for (String l : lines) {
                    int code = 0;
                    try { code = Stats.http("POST", db + "/logs.json", l, null, null); } catch (Throwable ignored) { }
                    if (code != 200 && code != 400 && code != 401 && code != 403) left.add(l);   // loi mang -> giu lai; bi tu choi -> bo
                }
                synchronized (ErrLog.class) {
                    ArrayList<String> cur = read(c);   // co the da them dong moi trong luc gui
                    ArrayList<String> keep = new ArrayList<String>(left);
                    for (int i = lines.size(); i < cur.size(); i++) keep.add(cur.get(i));
                    write(c, keep);
                }
            } catch (Throwable ignored) { } finally {
                flushing = false;
                if (!read(c).isEmpty() && System.currentTimeMillis() - lastTry > 60000) { lastTry = System.currentTimeMillis(); soon(c); }   // con sot (vd mat mang) -> thu lai sau
            }
        }}, "gboad-errlog").start();
    }

    static int pending(Context c) { return read(c).size(); }

    private static ArrayList<String> read(Context c) {
        ArrayList<String> r = new ArrayList<String>();
        File f = new File(c.getFilesDir(), FILE);
        if (!f.isFile()) return r;
        try { BufferedReader br = new BufferedReader(new FileReader(f)); String l; while ((l = br.readLine()) != null) if (l.length() > 2) r.add(l); br.close(); } catch (Throwable ignored) { }
        return r;
    }

    private static void write(Context c, ArrayList<String> lines) {
        try {
            File tmp = new File(c.getFilesDir(), FILE + ".tmp");
            FileOutputStream o = new FileOutputStream(tmp);
            StringBuilder b = new StringBuilder(); for (String l : lines) b.append(l).append('\n');
            o.write(b.toString().getBytes("UTF-8")); o.close();
            tmp.renameTo(new File(c.getFilesDir(), FILE));
        } catch (Throwable ignored) { }
    }
}
