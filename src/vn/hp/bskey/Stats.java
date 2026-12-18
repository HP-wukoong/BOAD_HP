package vn.hp.bskey;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Dem luot tai: moi may chi tinh 1 lan (Firebase Realtime Database).
 * - Ma may = md5(ANDROID_ID + muoi): khong lo thong tin ca nhan, giu nguyen khi go/cai lai app.
 * - PUT installs/<ma> chi thanh cong lan dau (luat Firebase: chi ghi khi chua co) -> moi tang stats/total.
 * - Dia chi database doc tu truong "statsDb" trong update.json (doi khong can phat hanh ban moi).
 * Chu so huu: Nguyen Ho Hoai Phuc.
 */
public final class Stats {
    public static final String OWNER = "Nguyễn Hồ Hoài Phúc";
    // PBKDF2-HMAC-SHA256, 120000 vong, muoi rieng -> do nguoc PIN tu APK ton hang gio thay vi vai giay
    static final String PIN_SALT = "555d4854252979cacc7fdf1a91e615c3";
    static final String PIN_HASH = "3fe9154963e3cf2d92d68d436c48742421e97dbb20fa27d4fe3daf6a0c84dfa8";
    static final int PIN_ITER = 120000;
    private static final long RETRY = 6L * 3600 * 1000;
    private static volatile boolean running;

    public static final class Report { public long devices = -1, githubDownloads = -1; public boolean thisCounted; public String db = "", error; }
    public interface Cb { void done(Report r); }

    static String pbkdf2(String pin, String saltHex, int iter) {
        try {
            javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] s = new byte[saltHex.length() / 2];
            for (int i = 0; i < s.length; i++) s[i] = (byte) Integer.parseInt(saltHex.substring(i * 2, i * 2 + 2), 16);
            byte[] h = f.generateSecret(new javax.crypto.spec.PBEKeySpec(pin.toCharArray(), s, iter, 256)).getEncoded();
            StringBuilder b = new StringBuilder();
            for (byte x : h) b.append(String.format("%02x", x & 0xff));
            return b.toString();
        } catch (Throwable t) { return ""; }
    }

    /** thoi gian con bi khoa (ms); 0 = duoc nhap */
    static long pinLockLeft(Context c) {
        long until = Prefs.sp(c).getLong("pin_lock_until", 0);
        return Math.max(0, until - System.currentTimeMillis());
    }

    /** kiem tra PIN (chay o luong nen vi PBKDF2 mat ~0.3s); sai 5 lan -> khoa 1 phut, tang dan gap doi */
    static boolean checkPin(Context c, String pin) {
        SharedPreferences sp = Prefs.sp(c);
        if (pinLockLeft(c) > 0) return false;
        String salt = sp.getString("pin_salt2", PIN_SALT), hash = sp.getString("pin_hash2", PIN_HASH);
        boolean ok = hash.equals(pbkdf2(pin.trim(), salt, PIN_ITER));
        if (ok) { sp.edit().putInt("pin_fail", 0).apply(); return true; }
        int n = sp.getInt("pin_fail", 0) + 1;
        SharedPreferences.Editor ed = sp.edit().putInt("pin_fail", n);
        if (n >= 5) ed.putLong("pin_lock_until", System.currentTimeMillis() + 60000L * (1L << Math.min(6, n - 5)));
        ed.apply();
        return false;
    }

    /** doi PIN tren may nay (luu bam PBKDF2 + muoi moi, khong luu PIN) */
    static void setPin(Context c, String pin) {
        byte[] s = new byte[16]; new java.security.SecureRandom().nextBytes(s);
        StringBuilder b = new StringBuilder(); for (byte x : s) b.append(String.format("%02x", x & 0xff));
        String salt = b.toString();
        Prefs.sp(c).edit().putString("pin_salt2", salt).putString("pin_hash2", pbkdf2(pin.trim(), salt, PIN_ITER)).apply();
    }

    /** goi khi app/bàn phím khoi dong: chay nen, tu bo qua neu da dem xong */
    public static void ping(Context ctx) {
        final Context c = ctx.getApplicationContext();
        final SharedPreferences sp = Prefs.sp(c);
        if (counted(c) || running) return;
        long now = System.currentTimeMillis();
        if (now - sp.getLong("st_try", 0) < RETRY) return;
        running = true;
        sp.edit().putLong("st_try", now).apply();
        new Thread(new Runnable() { public void run() {
            try { count(c, sp); } catch (Throwable ignored) { } finally { running = false; }
        }}, "gboad-stats").start();
    }

    private static void count(Context c, SharedPreferences sp) throws Exception {
        String db = dbUrl(sp);
        if (db.length() == 0) return;
        String id = deviceId(c);
        if (!id.equals(sp.getString("st_pend", ""))) {
            int code = http("PUT", db + "/installs/" + id + ".json", String.valueOf(System.currentTimeMillis()), null, null);
            if (code == 401 || code == 403) { sp.edit().putString("st_id", id).apply(); return; } // may nay da dem truoc do
            if (code != 200) return;
            sp.edit().putString("st_pend", id).apply();
        }
        for (int i = 0; i < 6; i++) {      // tang tong (co ETag chong ghi de khi nhieu may cung luc)
            String[] etag = new String[1];
            StringBuilder body = new StringBuilder();
            int g = http("GET", db + "/stats/total.json", null, etag, body);
            if (g != 200) return;
            String s = body.toString().trim();
            long v = s.equals("null") || s.length() == 0 ? 0 : Long.parseLong(s);
            int p = http("PUT", db + "/stats/total.json", String.valueOf(v + 1), etag, null);
            if (p == 200) { sp.edit().putString("st_id", id).remove("st_pend").apply(); return; }
            if (p != 412) return;
        }
    }

    /** chi chu so huu: tong so may + tong luot tai APK tren GitHub */
    public static void report(Context ctx, final Cb cb) {
        final Context c = ctx.getApplicationContext();
        final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(new Runnable() { public void run() {
            final Report r = new Report();
            SharedPreferences sp = Prefs.sp(c);
            try { refreshManifest(sp); } catch (Throwable ignored) { }
            r.db = dbUrl(sp);
            r.thisCounted = counted(c);
            try {
                if (r.db.length() > 0) {
                    StringBuilder b = new StringBuilder();
                    if (http("GET", r.db + "/stats/total.json", null, null, b) == 200) { String s = b.toString().trim(); r.devices = s.equals("null") ? 0 : Long.parseLong(s); }
                    else r.error = "Không đọc được database (kiểm tra luật Rules)";
                } else r.error = "Chưa cấu hình database đếm lượt tải";
            } catch (Throwable t) { r.error = "Lỗi mạng: " + t.getMessage(); }
            try {
                StringBuilder b = new StringBuilder();
                if (http("GET", "https://api.github.com/repos/HP-wukoong/BOAD_HP/releases?per_page=100", null, null, b) == 200) {
                    JSONArray a = new JSONArray(b.toString()); long sum = 0;
                    for (int i = 0; i < a.length(); i++) { JSONArray as = a.getJSONObject(i).optJSONArray("assets"); if (as != null) for (int j = 0; j < as.length(); j++) sum += as.getJSONObject(j).optLong("download_count"); }
                    r.githubDownloads = sum;
                }
            } catch (Throwable ignored) { }
            ui.post(new Runnable() { public void run() { cb.done(r); } });
        }}, "gboad-stats-report").start();
    }

    /** dia chi database: "statsDb" (chuoi hoac mang) trong update.json; thu lan luot, nho dia chi dung duoc */
    static String dbUrl(SharedPreferences sp) {
        String j = sp.getString("upd_json", null);
        if (j == null) { try { refreshManifest(sp); } catch (Throwable ignored) { } j = sp.getString("upd_json", null); }
        java.util.ArrayList<String> c = new java.util.ArrayList<String>();
        try {
            JSONObject o = new JSONObject(j);
            JSONArray a = o.optJSONArray("statsDb");
            if (a != null) for (int i = 0; i < a.length(); i++) c.add(a.optString(i)); else c.add(o.optString("statsDb", ""));
        } catch (Throwable t) { return ""; }
        java.util.ArrayList<String> ok = new java.util.ArrayList<String>();
        for (String u : c) { u = u.trim(); while (u.endsWith("/")) u = u.substring(0, u.length() - 1); if (u.startsWith("https://")) ok.add(u); }
        if (ok.isEmpty()) return "";
        String good = sp.getString("st_db", "");
        if (ok.contains(good)) return good;
        if (ok.size() == 1) return ok.get(0);
        for (String u : ok) {
            try { if (http("GET", u + "/stats/total.json", null, null, new StringBuilder()) == 200) { sp.edit().putString("st_db", u).apply(); return u; } } catch (Throwable ignored) { }
        }
        return ok.get(0);
    }

    private static void refreshManifest(SharedPreferences sp) throws Exception {
        StringBuilder b = new StringBuilder();
        if (http("GET", Updater.MANIFEST_URL + "?t=" + System.currentTimeMillis(), null, null, b) == 200) {
            new JSONObject(b.toString());
            sp.edit().putString("upd_json", b.toString()).apply();
        }
    }

    /** gan voi ma may (du lieu app duoc sao luu/khoi phuc sang may khac van dem dung) */
    static boolean counted(Context c) { return deviceId(c).equals(Prefs.sp(c).getString("st_id", "")); }

    static String deviceId(Context c) {
        String a = null;
        try { a = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID); } catch (Throwable ignored) { }
        if (a == null || a.length() == 0) {   // du phong: ma ngau nhien luu trong app
            SharedPreferences sp = Prefs.sp(c);
            a = sp.getString("st_rid", null);
            if (a == null) { a = java.util.UUID.randomUUID().toString(); sp.edit().putString("st_rid", a).apply(); }
        }
        return md5("gboad-hp-install:" + a);
    }

    /** etag[0]: GET -> nhan ETag; PUT -> gui if-match */
    static int http(String method, String u, String body, String[] etag, StringBuilder out) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(10000); h.setReadTimeout(15000);
        h.setRequestMethod(method);
        h.setRequestProperty("User-Agent", "GBOAD-HP");
        if (etag != null) { if (body == null) h.setRequestProperty("X-Firebase-ETag", "true"); else if (etag[0] != null) h.setRequestProperty("if-match", etag[0]); }
        if (body != null) {
            h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/json");
            OutputStream o = h.getOutputStream(); o.write(body.getBytes("UTF-8")); o.close();
        }
        int code = h.getResponseCode();
        if (etag != null && body == null) etag[0] = h.getHeaderField("ETag");
        if (out != null && code == 200) {
            InputStream in = h.getInputStream(); ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n; while ((n = in.read(buf)) > 0) b.write(buf, 0, n); in.close();
            out.append(new String(b.toByteArray(), "UTF-8"));
        }
        h.disconnect();
        return code;
    }

    private static String md5(String s) { return hex("MD5", s); }
    static String sha256(String s) { return hex("SHA-256", s); }
    private static String hex(String alg, String s) {
        try { byte[] d = MessageDigest.getInstance(alg).digest(s.getBytes("UTF-8")); StringBuilder b = new StringBuilder(); for (byte x : d) b.append(String.format("%02x", x & 255)); return b.toString(); }
        catch (Throwable t) { return ""; }
    }
}
