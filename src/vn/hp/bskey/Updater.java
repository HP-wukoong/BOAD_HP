package vn.hp.bskey;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Tu cap nhat tu GitHub: doc update.json tren nhanh main cua HP-wukoong/BOAD_HP,
 * so sanh versionCode, tai APK va cai bang PackageInstaller (lan sau co the cai khong can hoi tren Android 12+).
 */
public final class Updater {
    public static final String MANIFEST_URL = "https://raw.githubusercontent.com/HP-wukoong/BOAD_HP/main/update.json";
    public static final String REPO_URL = "https://github.com/HP-wukoong/BOAD_HP";
    private static final long INTERVAL = 30L * 60 * 1000;   // 30 phut

    public static final class Info { public int code; public String name = "", apk = "", notes = "", sha = ""; }
    public interface Callback { void done(Info info); }
    public interface Progress { void progress(int percent); void finished(String error); }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static int currentCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable t) { return 0; }
    }

    public static String currentName(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable t) { return "?"; }
    }

    static Info parse(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        Info i = new Info();
        i.code = o.getInt("versionCode"); i.name = o.optString("versionName"); i.apk = o.optString("apk"); i.notes = o.optString("notes"); i.sha = o.optString("sha256");
        return i;
    }

    /** Kiem tra ban moi (toi da 6 gio/lan tru khi force). Callback chay tren luong chinh, null neu khong co ban moi. */
    public static void check(final Context ctx, final boolean force, final Callback cb) {
        final Context c = ctx.getApplicationContext();
        final SharedPreferences sp = Prefs.sp(c);
        final long now = System.currentTimeMillis();
        String cached = sp.getString("upd_json", null);
        if (!force && cached != null && now - sp.getLong("upd_at", 0) < INTERVAL) {
            deliver(c, cached, cb);
            return;
        }
        new Thread(new Runnable() { public void run() {
            String json = null;
            try {
                json = new String(get(MANIFEST_URL + "?t=" + now), "UTF-8");
                parse(json);
                sp.edit().putString("upd_json", json).putLong("upd_at", now).apply();
            } catch (Throwable t) { json = sp.getString("upd_json", null); }
            final String j = json;
            MAIN.post(new Runnable() { public void run() { deliver(c, j, cb); } });
        }}, "bskey-update").start();
    }

    private static void deliver(Context c, String json, Callback cb) {
        Info i = null;
        try { if (json != null) { Info x = parse(json); if (x.code > currentCode(c) && x.apk.length() > 0) i = x; } } catch (Throwable ignored) { }
        if (cb != null) cb.done(i);
    }

    private static byte[] get(String u) throws Exception {
        HttpURLConnection h = open(u);
        InputStream in = h.getInputStream();
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close(); h.disconnect();
        return b.toByteArray();
    }

    private static HttpURLConnection open(String u) throws Exception {
        for (int hop = 0; hop < 5; hop++) {
            HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
            h.setConnectTimeout(10000); h.setReadTimeout(20000);
            h.setInstanceFollowRedirects(false);
            h.setRequestProperty("User-Agent", "BSKey-Updater");
            int code = h.getResponseCode();
            if (code >= 300 && code < 400) { String loc = h.getHeaderField("Location"); h.disconnect(); u = new URL(new URL(u), loc).toString(); continue; }
            if (code != 200) { h.disconnect(); throw new Exception("HTTP " + code); }
            return h;
        }
        throw new Exception("Quá nhiều chuyển hướng");
    }

    /** Tai APK roi mo trinh cai dat (chay nen, bao tien do tren luong chinh) */
    public static void downloadAndInstall(final Context ctx, final Info info, final Progress pr) {
        final Context c = ctx.getApplicationContext();
        new Thread(new Runnable() { public void run() {
            String err = null;
            try {
                File f = apkFile(c, info);
                if (!(f.isFile() && shaOk(f, info))) {
                    // tai ve file .part, mat mang / doi wifi-4G thi tu noi tiep (Range) toi da 6 lan
                    File part = new File(f.getPath() + ".part");
                    long total = -1; Exception lastErr = null;
                    for (int attempt = 0; attempt < 6; attempt++) {
                        try {
                            long have = part.isFile() ? part.length() : 0;
                            HttpURLConnection h = (HttpURLConnection) new URL(info.apk).openConnection();
                            h.setConnectTimeout(10000); h.setReadTimeout(20000); h.setInstanceFollowRedirects(true);
                            if (have > 0) h.setRequestProperty("Range", "bytes=" + have + "-");
                            int code = h.getResponseCode();
                            if (code == 200) have = 0; else if (code != 206) throw new Exception("HTTP " + code);
                            long len = h.getContentLength();
                            if (len > 0) total = have + len;
                            InputStream in = h.getInputStream();
                            OutputStream out = new FileOutputStream(part, have > 0);
                            byte[] buf = new byte[16384]; int n; long done = have; int last = -1;
                            while ((n = in.read(buf)) > 0) {
                                out.write(buf, 0, n); done += n;
                                final int pct = total > 0 ? (int) (done * 100 / total) : -1;
                                if (pct != last) { last = pct; MAIN.post(new Runnable() { public void run() { pr.progress(pct); } }); }
                            }
                            out.close(); in.close(); h.disconnect();
                            lastErr = null; break;
                        } catch (Exception ex) { lastErr = ex; try { Thread.sleep(1500L * (attempt + 1)); } catch (InterruptedException ignored) { } }
                    }
                    if (lastErr != null) throw new Exception("Mạng chập chờn, đã thử lại 6 lần (" + lastErr.getMessage() + ")");
                    if (!shaOk(part, info)) { part.delete(); throw new Exception("File tải về bị lỗi (sai mã kiểm tra) — thử lại"); }
                    f.delete(); part.renameTo(f);
                }
                install(c, f);
            } catch (Throwable t) { err = t.getMessage() == null ? t.toString() : t.getMessage(); }
            final String e = err;
            MAIN.post(new Runnable() { public void run() { pr.finished(e); } });
        }}, "bskey-download").start();
    }

    static File apkFile(Context c, Info i) { return new File(c.getCacheDir(), "update-" + i.code + ".apk"); }

    static boolean shaOk(File f, Info i) {
        if (i.sha == null || i.sha.length() < 32) return f.length() > 100000;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            InputStream in = new FileInputStream(f);
            byte[] b = new byte[65536]; int n;
            while ((n = in.read(b)) > 0) md.update(b, 0, n);
            in.close();
            StringBuilder s = new StringBuilder();
            for (byte x : md.digest()) s.append(String.format("%02x", x));
            return s.toString().equalsIgnoreCase(i.sha);
        } catch (Throwable t) { return false; }
    }

    /** tai san ban moi o nen (khi ban phim phat hien) de bam la cai ngay */
    public static void prefetch(final Context ctx, final Info info) {
        final Context c = ctx.getApplicationContext();
        final File f = apkFile(c, info);
        if (f.isFile() && shaOk(f, info)) return;
        new Thread(new Runnable() { public void run() {
            try {
                File tmp = new File(f.getPath() + ".part");
                HttpURLConnection h = open(info.apk);
                InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(tmp);
                byte[] buf = new byte[16384]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.close(); in.close(); h.disconnect();
                if (shaOk(tmp, info)) tmp.renameTo(f); else tmp.delete();
                File[] old = c.getCacheDir().listFiles();
                if (old != null) for (File o : old) if (o.getName().startsWith("update") && o.getName().endsWith(".apk") && !o.equals(f)) o.delete();
            } catch (Throwable ignored) { }
        }}, "gboad-prefetch").start();
    }

    static void install(Context c, File apk) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = pi.createSession(sp);
        PackageInstaller.Session s = pi.openSession(id);
        OutputStream out = s.openWrite("base.apk", 0, apk.length());
        InputStream in = new FileInputStream(apk);
        byte[] buf = new byte[65536]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        s.fsync(out); in.close(); out.close();
        Intent i = new Intent(c, InstallReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        PendingIntent p = PendingIntent.getBroadcast(c, id, i, flags);
        s.commit(p.getIntentSender());
        s.close();
    }
}
