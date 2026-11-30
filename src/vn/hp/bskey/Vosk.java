package vn.hp.bskey;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

import com.sun.jna.Native;
import com.sun.jna.Pointer;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Nhan dang giong noi NGOAI TUYEN ngay trong ban phim (Vosk, Apache-2.0) — khong can Google.
 * Goi mo hinh tieng Viet (~32 MB) tai mot lan, giai nen vao files/vosk/vn.
 */
final class Vosk {
    // ---------- thu vien C (JNA direct mapping) ----------
    static final class Lib {
        private static boolean loaded; static String err;
        static synchronized boolean load() {
            if (loaded) return true;
            try {
                System.setProperty("jna.nosys", "false");
                System.loadLibrary("jnidispatch");
                System.loadLibrary("vosk");          // nap vao vung ten cua ung dung truoc, JNA dlopen se tim thay
                Native.register(Lib.class, "vosk");
                vosk_set_log_level(-1);
                loaded = true;
            } catch (Throwable t) { err = t.toString(); }
            return loaded;
        }
        static native void vosk_set_log_level(int level);
        static native Pointer vosk_model_new(String path);
        static native void vosk_model_free(Pointer m);
        static native Pointer vosk_recognizer_new(Pointer m, float rate);
        static native int vosk_recognizer_accept_waveform(Pointer r, byte[] data, int len);
        static native Pointer vosk_recognizer_result(Pointer r);
        static native Pointer vosk_recognizer_partial_result(Pointer r);
        static native Pointer vosk_recognizer_final_result(Pointer r);
        static native void vosk_recognizer_free(Pointer r);
    }

    static String str(Pointer p) { return p == null ? "" : p.getString(0, "UTF-8"); }

    // ---------- goi mo hinh ----------
    /** 0 = goi nho (nhanh, nhe), 1 = goi lon (tu vung lon hon) */
    static final String[] NAMES = {"vosk-model-small-vn-0.4", "vosk-model-vn-0.4"};
    static final int[] SIZES = {32, 78};
    static final int SIZE_MB = 32;

    static String[] urls(int v) {
        return new String[]{"https://alphacephei.com/vosk/models/" + NAMES[v] + ".zip",
            "https://huggingface.co/rhasspy/vosk-models/resolve/main/vi/" + NAMES[v] + ".zip"};
    }

    static int variant(Context c) { return Prefs.sp(c).getInt("vmodel", 0) == 1 ? 1 : 0; }
    static File dir(Context c, int v) { return new File(c.getFilesDir(), v == 1 ? "vosk/vn-big" : "vosk/vn"); }
    static boolean installed(Context c, int v) {
        File d = dir(c, v);
        return new File(d, "am/final.mdl").isFile() || new File(d, "final.mdl").isFile() || new File(d, "conf/model.conf").isFile();
    }
    /** goi dang dung: goi duoc chon neu co, khong thi goi con lai */
    static int usable(Context c) { int v = variant(c); return installed(c, v) ? v : installed(c, 1 - v) ? 1 - v : -1; }
    static boolean installed(Context c) { return usable(c) >= 0; }
    static File dir(Context c) { int v = usable(c); return dir(c, v < 0 ? variant(c) : v); }

    interface DlProgress { void progress(int pct, String msg); void done(String err); }
    private static volatile boolean downloading;
    static boolean isDownloading() { return downloading; }

    /** tai + giai nen goi tieng Viet (chay nen, bao tien do tren luong chinh) */
    static void download(Context ctx, DlProgress cb) { download(ctx, variant(ctx), cb); }

    static void download(final Context ctx, final int variant, final DlProgress cb) {
        if (downloading) return;
        downloading = true;
        final Context c = ctx.getApplicationContext();
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() { public void run() {
            String err = null;
            File tmp = new File(c.getCacheDir(), "vosk-vn.zip");
            File work = new File(c.getFilesDir(), "vosk/tmp");
            final int mb = SIZES[variant];
            for (String u : urls(variant)) {
                err = null;
                try {
                    HttpURLConnection con = null;
                    String url = u;
                    for (int hop = 0; hop < 6; hop++) {
                        con = (HttpURLConnection) new URL(url).openConnection();
                        con.setInstanceFollowRedirects(false); con.setConnectTimeout(15000); con.setReadTimeout(30000);
                        con.setRequestProperty("User-Agent", "GBOAD-HP");
                        int code = con.getResponseCode();
                        if (code >= 300 && code < 400) { url = new URL(new URL(url), con.getHeaderField("Location")).toString(); con.disconnect(); continue; }
                        if (code != 200) throw new java.io.IOException("HTTP " + code);
                        break;
                    }
                    long total = con.getContentLength();
                    InputStream in = con.getInputStream();
                    FileOutputStream out = new FileOutputStream(tmp);
                    byte[] buf = new byte[65536]; long done = 0; int last = -1, n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n); done += n;
                        final int pct = total > 0 ? (int) (done * 90 / total) : -1;
                        final long dmb = done >> 20;
                        if (pct != last) { last = pct; h.post(new Runnable() { public void run() { cb.progress(pct, "Đang tải " + dmb + "/" + mb + " MB"); } }); }
                    }
                    out.close(); in.close(); con.disconnect();
                    h.post(new Runnable() { public void run() { cb.progress(92, "Đang giải nén…"); } });
                    deleteRec(work); work.mkdirs();
                    ZipInputStream z = new ZipInputStream(new java.io.FileInputStream(tmp));
                    ZipEntry e;
                    String root = null;
                    while ((e = z.getNextEntry()) != null) {
                        String name = e.getName();
                        if (name.contains("..")) continue;
                        int sl = name.indexOf('/');
                        if (root == null && sl > 0) root = name.substring(0, sl);
                        String rel = sl > 0 ? name.substring(sl + 1) : name;
                        if (rel.length() == 0) continue;
                        File f = new File(work, rel);
                        if (e.isDirectory()) { f.mkdirs(); continue; }
                        f.getParentFile().mkdirs();
                        FileOutputStream fo = new FileOutputStream(f);
                        while ((n = z.read(buf)) > 0) fo.write(buf, 0, n);
                        fo.close();
                    }
                    z.close();
                    File d = dir(c, variant);
                    deleteRec(d); d.getParentFile().mkdirs();
                    if (!work.renameTo(d)) throw new java.io.IOException("Không ghi được thư mục mô hình");
                    tmp.delete();
                    if (!installed(c, variant)) throw new java.io.IOException("Gói tải về không đúng định dạng");
                    break;
                } catch (Throwable t) { err = t.getMessage() != null ? t.getMessage() : t.toString(); tmp.delete(); }
            }
            downloading = false;
            final String fe = err;
            h.post(new Runnable() { public void run() { cb.progress(100, fe == null ? "Đã cài gói tiếng Việt ✓" : "Lỗi: " + fe); cb.done(fe); } });
        }}, "gboad-vosk-dl").start();
    }

    static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        File[] l = f.listFiles();
        if (l != null) for (File x : l) deleteRec(x);
        f.delete();
    }

    static void uninstall(Context c, int v) {
        synchronized (Vosk.class) { if (model != null && dir(c, v).getAbsolutePath().equals(modelPath)) { try { Lib.vosk_model_free(model); } catch (Throwable ignored) { } model = null; modelPath = null; } }
        deleteRec(dir(c, v));
    }

    // ---------- nhan dang ----------
    private static Pointer model;
    private static String modelPath;

    interface Listener { void ready(); void partial(String t); void fin(String t); void level(float v); void error(String e); }

    private volatile boolean running;
    private Thread th;
    private final Handler h = new Handler(Looper.getMainLooper());

    boolean isRunning() { return running; }

    void start(final Context c, final Listener l) {
        if (running) return;
        running = true;
        th = new Thread(new Runnable() { public void run() {
            Pointer rec = null; AudioRecord ar = null;
            try {
                if (!Lib.load()) throw new Exception("Không nạp được thư viện: " + Lib.err);
                synchronized (Vosk.class) {
                    String path = dir(c).getAbsolutePath();
                    if (model != null && !path.equals(modelPath)) { Lib.vosk_model_free(model); model = null; }
                    if (model == null) { model = Lib.vosk_model_new(path); modelPath = path; }
                }
                if (model == null) throw new Exception("Không nạp được gói giọng nói");
                rec = Lib.vosk_recognizer_new(model, 16000f);
                int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                ar = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 16000));
                if (ar.getState() != AudioRecord.STATE_INITIALIZED) throw new Exception("Không mở được micro");
                ar.startRecording();
                h.post(new Runnable() { public void run() { l.ready(); } });
                byte[] buf = new byte[3200];
                String lastPartial = "";
                long lastPost = 0;
                while (running) {
                    int n = ar.read(buf, 0, buf.length);
                    if (n <= 0) continue;
                    long sum = 0;
                    for (int i = 0; i + 1 < n; i += 2) { int s = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8)); sum += (long) s * s; }
                    final float rms = (float) Math.sqrt(sum / Math.max(1.0, n / 2.0)) / 6000f;
                    if (Lib.vosk_recognizer_accept_waveform(rec, buf, n) != 0) {
                        final String t = new JSONObject(str(Lib.vosk_recognizer_result(rec))).optString("text", "").trim();
                        lastPartial = "";
                        if (t.length() > 0) h.post(new Runnable() { public void run() { l.fin(t); } });
                    } else {
                        long now = System.currentTimeMillis();
                        if (now - lastPost > 120) {
                            lastPost = now;
                            final String p = new JSONObject(str(Lib.vosk_recognizer_partial_result(rec))).optString("partial", "").trim();
                            if (!p.equals(lastPartial)) { lastPartial = p; if (p.length() > 0) h.post(new Runnable() { public void run() { l.partial(p); } }); }
                        }
                    }
                    h.post(new Runnable() { public void run() { l.level(Math.min(1f, rms)); } });
                }
                final String t = new JSONObject(str(Lib.vosk_recognizer_final_result(rec))).optString("text", "").trim();
                if (t.length() > 0) h.post(new Runnable() { public void run() { l.fin(t); } });
            } catch (final Throwable t) {
                running = false;
                h.post(new Runnable() { public void run() { l.error(t.getMessage() != null ? t.getMessage() : t.toString()); } });
            } finally {
                try { if (ar != null) { ar.stop(); ar.release(); } } catch (Throwable ignored) { }
                try { if (rec != null) Lib.vosk_recognizer_free(rec); } catch (Throwable ignored) { }
                running = false;
            }
        }}, "gboad-vosk");
        th.start();
    }

    void stop() { running = false; }
}
