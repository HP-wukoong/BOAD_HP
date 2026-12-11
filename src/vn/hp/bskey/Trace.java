package vn.hp.bskey;

import android.content.Context;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;

import org.json.JSONObject;

/**
 * Che do chan doan go: ghi lai TUNG buoc giua ban phim va o nhap cua app
 * (phim bam, lenh chen/xoa, vi tri con tro app bao ve, chu that truoc con tro...).
 * Bat trong Cai dat, tu tat sau 15 phut; an ban phim la tu gui ban ghi len (nhat ky loi -> GitHub Issue).
 */
final class Trace {
    private static final StringBuilder buf = new StringBuilder();
    private static long t0;
    static String app = "?";

    static boolean on(Context c) {
        long until = Prefs.sp(c).getLong("trace_until", 0);
        return System.currentTimeMillis() < until;
    }

    static synchronized void add(String s) {
        long now = SystemClock.uptimeMillis();
        if (buf.length() == 0) t0 = now;
        buf.append('+').append(now - t0).append("ms ").append(s).append('\n');
        if (buf.length() > 60000) buf.delete(0, buf.length() - 50000);
    }

    static String q(CharSequence s) { return s == null ? "null" : "'" + s.toString().replace("\n", "\\n") + "'"; }

    /** gui ban ghi hien tai (chia nho <= 3000 ky tu/phan) */
    static synchronized void upload(Context c) {
        if (buf.length() < 40) { buf.setLength(0); return; }
        String all = buf.toString(); buf.setLength(0);
        String id = Long.toHexString(System.currentTimeMillis());
        int parts = (all.length() + 2999) / 3000;
        for (int i = 0; i < parts; i++) {
            try {
                JSONObject o = new JSONObject();
                o.put("app", app); o.put("trace", id); o.put("part", i); o.put("parts", parts);
                ErrLog.log(c, "trace", "trace " + id + " " + app + " phan " + (i + 1) + "/" + parts, all.substring(i * 3000, Math.min(all.length(), (i + 1) * 3000)), o);
            } catch (Throwable ignored) { }
        }
    }

    /** boc InputConnection: moi lenh ban phim gui deu duoc ghi lai kem ket qua */
    static final class IC extends InputConnectionWrapper {
        IC(InputConnection t) { super(t, true); }
        /** ban ghi "nhe": KHONG doc lai chu sau moi lenh (viec doc lam app xu ly tuan tu -> che mat loi); chi ghi lenh */
        private String before() { return ""; }
        @Override public boolean setComposingText(CharSequence text, int p) { boolean r = super.setComposingText(text, p); add("setComposingText(" + q(text) + ")=" + r + " -> " + q(before())); return r; }
        @Override public boolean commitText(CharSequence text, int p) { boolean r = super.commitText(text, p); add("commitText(" + q(text) + ")=" + r + " -> " + q(before())); return r; }
        @Override public boolean deleteSurroundingText(int a, int b) { boolean r = super.deleteSurroundingText(a, b); add("deleteSurrounding(" + a + "," + b + ")=" + r + " -> " + q(before())); return r; }
        @Override public boolean finishComposingText() { boolean r = super.finishComposingText(); add("finishComposing()=" + r); return r; }
        @Override public boolean setComposingRegion(int s, int e) { boolean r = super.setComposingRegion(s, e); add("setComposingRegion(" + s + "," + e + ")=" + r); return r; }
        @Override public boolean sendKeyEvent(KeyEvent e) { boolean r = super.sendKeyEvent(e); if (e.getAction() == KeyEvent.ACTION_UP) add("key " + KeyEvent.keyCodeToString(e.getKeyCode()) + "=" + r + " -> " + q(before())); return r; }
        @Override public boolean beginBatchEdit() { add("begin"); return super.beginBatchEdit(); }
        @Override public boolean endBatchEdit() { boolean r = super.endBatchEdit(); add("end -> " + q(before())); return r; }
        @Override public CharSequence getTextBeforeCursor(int n, int f) { CharSequence r = super.getTextBeforeCursor(n, f); add("  read before(" + n + ")=" + q(r)); return r; }
        @Override public CharSequence getTextAfterCursor(int n, int f) { CharSequence r = super.getTextAfterCursor(n, f); add("  read after(" + n + ")=" + q(r)); return r; }
        @Override public boolean performEditorAction(int a) { add("editorAction " + a); return super.performEditorAction(a); }
    }
}
