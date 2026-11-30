package vn.hp.bskey;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;

/**
 * Go bang giong noi: qua cau micro phat sang dao theo am luong, chu tam thoi hien truc tiep,
 * noi lien tuc (tu nghe lai sau moi cau) cho den khi bam Xong / ABC.
 */
final class VoicePanel extends View {
    interface Listener {
        void onVoicePartial(String text);
        void onVoiceFinal(String text);
        void onVoiceClose();
        void onVoiceDelete();
        /** khong co dich vu nhan giong noi trong may -> mo hop thoai nhan giong cua he thong */
        void onVoiceFallback(String lang);
        void onVoicePermission();
    }

    private static final int ST_IDLE = 0, ST_LISTEN = 1, ST_SPEAK = 2, ST_WORK = 3, ST_ERR = 4;
    private final float d;
    private Listener listener;
    private SpeechRecognizer sr;
    private int state = ST_IDLE;
    private String partial = "", status = "", lang = "vi-VN";
    private float level, levelT;
    private int misses, busy;
    private boolean active;
    private int accent = 0xFF3DDC84;
    private final Paint pF = new Paint(Paint.ANTI_ALIAS_FLAG), pS = new Paint(Paint.ANTI_ALIAS_FLAG), pT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int down = -1;
    private final long t0 = SystemClock.uptimeMillis();
    private Typeface font, tech;

    VoicePanel(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        pS.setStyle(Paint.Style.STROKE); pS.setStrokeCap(Paint.Cap.ROUND);
        pT.setTextAlign(Paint.Align.CENTER);
        try { font = Typeface.createFromAsset(c.getAssets(), "Lexend.ttf"); tech = Typeface.createFromAsset(c.getAssets(), "Orbitron.ttf"); } catch (Throwable t) { font = Typeface.DEFAULT; tech = Typeface.DEFAULT_BOLD; }
    }

    void setListener(Listener l) { listener = l; }
    void setAccent(int a) { accent = a; }
    void setLang(boolean vi) { lang = vi ? "vi-VN" : "en-US"; }
    private boolean offlineOnly;
    void setOfflineOnly(boolean b) { offlineOnly = b; }

    static boolean hasMic(Context c) {
        return Build.VERSION.SDK_INT < 23 || c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private java.util.List<VoiceEngine.Svc> svcs = new ArrayList<VoiceEngine.Svc>();
    private int svcIdx;
    private String fixPkg;   // ung dung nhan giong thieu quyen micro -> cham vong tron de mo cai dat cua no

    /** bat dau nghe (goi khi hien bang) */
    void start() {
        active = true; misses = 0; partial = ""; fixPkg = null;
        if (!hasMic(getContext())) {
            state = ST_ERR; status = "Cần cấp quyền micro — chạm vòng tròn sau khi cho phép";
            if (listener != null) listener.onVoicePermission();
            invalidate(); return;
        }
        svcs = VoiceEngine.ordered(getContext());
        if (offlineOnly) {   // che do "GBOAD ngoai tuyen": chi dung goi tren may
            java.util.List<VoiceEngine.Svc> o = new ArrayList<VoiceEngine.Svc>();
            for (VoiceEngine.Svc s : svcs) if (s.vosk()) o.add(s);
            svcs = o;
        }
        svcIdx = 0;
        if (svcs.isEmpty()) { offerDownload("Máy không có dịch vụ nhận giọng của Google"); return; }
        listen();
    }

    // ---------- goi giong noi ngoai tuyen cua GBOAD (Vosk) ----------
    private final Vosk vosk = new Vosk();
    private boolean wantDownload;

    /** khong co dich vu nao chay duoc -> moi tai goi tieng Viet (1 cham) */
    private void offerDownload(String why) {
        if (lang.startsWith("vi") && !Vosk.installed(getContext())) {
            state = ST_ERR; wantDownload = true;
            status = Vosk.isDownloading() ? "Đang tải gói giọng nói…" : why + " — CHẠM VÒNG TRÒN để tải gói tiếng Việt (" + Vosk.SIZES[Vosk.variant(getContext())] + " MB, 1 lần)";
            invalidate(); return;
        }
        state = ST_ERR; status = why + " — mở hộp thoại hệ thống";
        if (listener != null) listener.onVoiceFallback(lang);
        invalidate();
    }

    private void doDownload() {
        wantDownload = false;
        state = ST_WORK; status = "Bắt đầu tải gói tiếng Việt…"; invalidate();
        Vosk.download(getContext(), new Vosk.DlProgress() {
            public void progress(int pct, String msg) { status = msg + (pct >= 0 && pct < 100 ? " · " + pct + "%" : ""); levelT = Math.max(0, pct) / 100f; invalidate(); }
            public void done(String err) {
                levelT = 0;
                if (err == null) { if (active) start(); }
                else { state = ST_ERR; wantDownload = true; status = "Tải lỗi: " + err + " — chạm vòng tròn thử lại"; invalidate(); }
            }
        });
    }

    private void listenVosk() {
        if (!lang.startsWith("vi")) { if (!nextService("Gói GBOAD chỉ có tiếng Việt")) offerDownload("Không có dịch vụ cho English"); return; }
        state = ST_WORK; status = "Đang nạp gói giọng nói…"; partial = ""; invalidate();
        vosk.start(getContext(), new Vosk.Listener() {
            public void ready() { state = ST_LISTEN; status = "Mời nói tiếng Việt… (ngoại tuyến)"; invalidate(); }
            public void partial(String t) { state = ST_SPEAK; partial = t; if (listener != null) listener.onVoicePartial(t); invalidate(); }
            public void fin(String t) { partial = ""; if (listener != null) listener.onVoiceFinal(t); state = vosk.isRunning() ? ST_LISTEN : ST_IDLE; invalidate(); }
            public void level(float lv) { levelT = lv; }
            public void error(String e) { levelT = 0; if (!nextService("Lỗi gói ngoại tuyến (" + e + ")")) { state = ST_ERR; status = "Lỗi: " + e; invalidate(); } }
        });
    }

    void stop() {
        active = false; state = ST_IDLE;
        destroySr();
        vosk.stop();
    }

    private void destroySr() { if (sr != null) { try { sr.cancel(); sr.destroy(); } catch (Throwable ignored) { } sr = null; } }

    private VoiceEngine.Svc svc() { return svcIdx < svcs.size() ? svcs.get(svcIdx) : null; }

    /** chuyen sang dich vu ke tiep; het thi mo hop thoai he thong */
    private boolean nextService(String why) {
        destroySr();
        svcIdx++;
        if (svcIdx < svcs.size()) { status = why + " → thử " + svcs.get(svcIdx).label; invalidate(); postDelayed(new Runnable() { public void run() { if (active) listen(); } }, 250); return true; }
        return false;
    }

    private void listen() {
        if (svc() != null && svc().vosk()) { listenVosk(); return; }
        try {
            if (sr == null) { sr = VoiceEngine.create(getContext(), svc()); sr.setRecognitionListener(rl); }
            Intent i = VoiceEngine.intent(getContext(), lang, true);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
            sr.startListening(i);
            state = ST_LISTEN; status = "Đang mở micro…"; partial = "";
        } catch (Throwable t) {
            if (!nextService("Không mở được " + (svc() != null ? svc().label : "dịch vụ"))) offerDownload("Không mở được dịch vụ nhận giọng");
        }
        invalidate();
    }

    private final RecognitionListener rl = new RecognitionListener() {
        public void onReadyForSpeech(Bundle b) { busy = 0; state = ST_LISTEN; misses = Math.min(misses, 1); status = lang.startsWith("vi") ? "Mời nói tiếng Việt…" : "Speak English…"; invalidate(); }
        public void onBeginningOfSpeech() { state = ST_SPEAK; status = "Đang nghe…"; invalidate(); }
        public void onRmsChanged(float db) { levelT = Math.max(0, Math.min(1, (db + 2) / 12f)); }
        public void onBufferReceived(byte[] b) { }
        public void onEndOfSpeech() { state = ST_WORK; status = "Đang chuyển thành chữ…"; levelT = 0; invalidate(); }
        public void onError(int e) {
            levelT = 0;
            if (!active) return;
            if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                if (partial.length() > 0 && listener != null) { listener.onVoiceFinal(partial); partial = ""; }
                if (++misses >= 2) { state = ST_IDLE; status = "Tạm dừng — chạm vòng tròn để nói tiếp"; invalidate(); return; }
                listen(); return;
            }
            VoiceEngine.Svc cur = svc();
            if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS && !hasMic(getContext())) {
                state = ST_ERR; status = "Cần quyền micro cho bàn phím"; if (listener != null) listener.onVoicePermission(); invalidate(); return;
            }
            if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                destroySr();
                if (++busy <= 3) { status = "Dịch vụ đang bận — thử lại (" + busy + "/3)…"; invalidate(); postDelayed(new Runnable() { public void run() { if (active) listen(); } }, 700L * busy); return; }
                busy = 0;
                if (nextService("Dịch vụ đang bận")) return;
                offerDownload("Dịch vụ đang bận"); return;
            }
            String why = VoiceEngine.errText(e);
            if (VoiceEngine.failover(e) && nextService(why)) return;
            state = ST_ERR;
            if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS && cur != null && cur.pkg() != null) {
                fixPkg = cur.pkg();
                status = "\"" + cur.label + "\" chưa có quyền micro — chạm vòng tròn để cấp";
            } else if (VoiceEngine.failover(e)) {
                offerDownload(why); return;
            } else status = why + " — chạm vòng tròn thử lại";
            invalidate();
        }
        public void onResults(Bundle b) {
            ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            String t = r != null && !r.isEmpty() ? r.get(0) : partial;
            partial = "";
            if (t != null && t.trim().length() > 0) { misses = 0; busy = 0; if (listener != null) listener.onVoiceFinal(t.trim()); }
            if (active) { state = ST_WORK; postDelayed(new Runnable() { public void run() { if (active) listen(); } }, 250); }
        }
        public void onPartialResults(Bundle b) {
            ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (r != null && !r.isEmpty() && r.get(0).trim().length() > 0) { partial = r.get(0).trim(); if (listener != null) listener.onVoicePartial(partial); invalidate(); }
        }
        public void onEvent(int t, Bundle b) { }
    };

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); stop(); }

    // ================= ve (nen may moc "TITAN", song am cot cam ngang) =================
    private static final float IW = 1204, IH = 900;   // toa do anh nen voice/bg.webp
    private android.graphics.Bitmap bg;
    private float sc, ox, oy;   // anh -> man hinh (phu kin, can giua)
    private final RectF bClose = new RectF(), bLang = new RectF(), bDel = new RectF(), ring = new RectF();
    private final float[] bars = new float[27];
    private final LinearGradient barSh = new LinearGradient(0, -0.5f, 0, 0.5f, new int[]{0xFFFFD24A, 0xFFFF8A00, 0xFFFFD24A}, null, Shader.TileMode.CLAMP);
    private final android.graphics.Matrix barM = new android.graphics.Matrix();
    private boolean bgTried;

    private float X(float x) { return ox + x * sc; }
    private float Y(float y) { return oy + y * sc; }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        sc = Math.max(w / IW, h / IH);
        ox = (w - IW * sc) / 2; oy = (h - IH * sc) / 2;
        float hit = Math.max(48 * d, 90 * sc);
        bClose.set(X(1137) - hit / 2, Y(45) - hit / 2, X(1137) + hit / 2, Y(45) + hit / 2);
        bLang.set(X(110) - hit * 0.7f, Y(50) - hit / 2, X(110) + hit * 0.7f, Y(50) + hit / 2);
        bDel.set(X(262) - hit / 2, Y(50) - hit / 2, X(262) + hit / 2, Y(50) + hit / 2);
        ring.set(X(602 - 175), Y(470 - 175), X(602 + 175), Y(470 + 175));
    }

    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        level += (levelT - level) * 0.3f;
        boolean live = state == ST_LISTEN || state == ST_SPEAK;
        if (bg == null && !bgTried) { bgTried = true; try { bg = android.graphics.BitmapFactory.decodeStream(getContext().getAssets().open("voice/bg.webp")); } catch (Throwable ignored) { } }
        c.drawColor(0xFF0E0F11);
        if (bg != null) { pF.setFilterBitmap(true); c.drawBitmap(bg, null, new RectF(ox, oy, ox + IW * sc, oy + IH * sc), pF); }
        // --- nut tren: ngon ngu (trai), xoa, dong X co san trong anh ---
        float u = 10 * sc;
        pT.setTypeface(tech); pT.setTextSize(Math.max(13 * d, 34 * sc)); pT.setColor(down == 1 ? 0xFFFFC400 : 0xFFFFFFFF);
        Paint.FontMetrics fm = pT.getFontMetrics();
        c.drawText(lang.startsWith("vi") ? "VI" : "EN", X(110), Y(50) - (fm.ascent + fm.descent) / 2, pT);
        pS.setStrokeWidth(Math.max(2 * d, 4.5f * sc)); pS.setColor(down == 2 ? 0xFFFFC400 : 0xFFFFFFFF); pS.setStrokeJoin(Paint.Join.ROUND);
        float dx = X(262), dy = Y(50);
        Path p = new Path();
        p.moveTo(dx - 3.2f * u, dy); p.lineTo(dx - 1.6f * u, dy - 2.2f * u); p.lineTo(dx + 3f * u, dy - 2.2f * u); p.lineTo(dx + 3f * u, dy + 2.2f * u); p.lineTo(dx - 1.6f * u, dy + 2.2f * u); p.close();
        c.drawPath(p, pS);
        c.drawLine(dx - 0.2f * u, dy - 1f * u, dx + 1.8f * u, dy + 1f * u, pS); c.drawLine(dx + 1.8f * u, dy - 1f * u, dx - 0.2f * u, dy + 1f * u, pS);
        if (down == 0) { pF.setColor(0x44FFC400); c.drawCircle(X(1137), Y(45), 40 * sc, pF); }
        // --- bang chu "HOLD DOWN" -> trang thai ---
        pF.setColor(0xFF1C1E1D); c.drawRect(X(556), Y(178), X(668), Y(196), pF);
        String st = state == ST_ERR ? "LỖI" : live ? (state == ST_SPEAK ? "ĐANG NGHE" : "MỜI NÓI") : state == ST_WORK ? "XỬ LÝ…" : "CHẠM ĐỂ NÓI";
        pT.setTypeface(Typeface.create(font, Typeface.BOLD)); pT.setTextSize(15 * sc * 1.05f + 2);
        pT.setColor(state == ST_ERR ? 0xFFFF5A5A : live ? 0xFFFFFFFF : 0xFFBFC4CC);
        fm = pT.getFontMetrics();
        c.drawText(st, X(612), Y(187) - (fm.ascent + fm.descent) / 2, pT);
        // --- song am: duong cham vang + cot cam ---
        float ly = Y(437), dot = 9 * sc, gap = 17 * sc, th = Math.max(2f, 3.2f * sc);
        pF.setColor(0xFFF2C21B);
        for (float x = X(75); x < X(1135); x += gap) c.drawRect(x, ly - th / 2, x + dot, ly + th / 2, pF);
        int n = bars.length;
        float bw = Math.max(3f, 7 * sc), span = 440 * sc, x0 = X(602) - span / 2, step = span / (n - 1);
        for (int i = 0; i < n; i++) {
            float k = (i - (n - 1) / 2f) / ((n - 1) / 2f);
            float env = (float) Math.exp(-k * k * 2.6);
            float noise = 0.55f + 0.45f * (float) Math.abs(Math.sin(t * (7 + i % 5) + i * 1.7));
            float target = live ? (0.08f + level * env * noise * 1.15f) : (0.05f + 0.03f * env * (float) Math.abs(Math.sin(t * 2 + i)));
            bars[i] += (target - bars[i]) * 0.35f;
            float hh = Math.max(th, bars[i] * 190 * sc);
            float x = x0 + i * step;
            barM.setScale(1, hh); barM.postTranslate(0, ly);
            barSh.setLocalMatrix(barM);
            pF.setShader(barSh);
            c.drawRect(x - bw / 2, ly - hh / 2, x + bw / 2, ly + hh / 2, pF);
            pF.setShader(null);
        }
        if (live && level > 0.05f) { pF.setShader(new RadialGradient(X(602), ly, 260 * sc, Fx.alpha(0xFFFF9A00, 0.22f * level), 0x00FF9A00, Shader.TileMode.CLAMP)); c.drawCircle(X(602), ly, 260 * sc, pF); pF.setShader(null); }
        // --- thanh nang luong duoi = am luong ---
        RectF lb = new RectF(X(517), Y(797), X(696), Y(810));
        pF.setColor(0xE6141516); c.drawRect(lb, pF);
        float f = live ? Math.max(0.04f, level) : 0.02f;
        pF.setShader(new LinearGradient(lb.left, 0, lb.right, 0, 0xFFFF8A00, 0xFFFFD24A, Shader.TileMode.CLAMP));
        c.drawRect(lb.left, lb.top, lb.left + lb.width() * f, lb.bottom, pF); pF.setShader(null);
        // --- chu dang noi / thong bao ---
        String msg = partial.length() > 0 ? partial : status;
        if (msg.length() > 0) {
            pT.setTypeface(font); pT.setTextSize(Math.max(13 * d, 30 * sc));
            float maxW = W - 56 * d;
            float tw = Math.min(maxW, pT.measureText(msg)), cy = Y(745);
            pF.setColor(0xB30A0B0D); c.drawRoundRect(new RectF(W / 2f - tw / 2 - 14 * d, cy - 18 * d, W / 2f + tw / 2 + 14 * d, cy + 14 * d), 10 * d, 10 * d, pF);
            pT.setColor(partial.length() > 0 ? 0xFFFFFFFF : state == ST_ERR ? 0xFFFF8A8A : 0xFFFFD24A);
            SkUi.marquee(c, msg, pT, W / 2f - tw / 2, W / 2f + tw / 2, cy + 5 * d, d, true);
        }
        postInvalidateOnAnimation();   // chi chay khi bang dang hien
    }

    private int hit(float x, float y) {
        if (bClose.contains(x, y)) return 0;
        if (bLang.contains(x, y)) return 1;
        if (bDel.contains(x, y)) return 2;
        if (ring.contains(x, y)) return 4;
        return -1;
    }

    private final Runnable repeatDel = new Runnable() { public void run() { if (down == 2 && listener != null) { listener.onVoiceDelete(); postDelayed(this, 60); } } };

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = hit(x, y);
                if (down >= 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (down == 2 && listener != null) { listener.onVoiceDelete(); postDelayed(repeatDel, 400); }
                invalidate(); return true;
            case MotionEvent.ACTION_UP: {
                removeCallbacks(repeatDel);
                int h = hit(x, y), was = down; down = -1;
                if (h != was || listener == null) { invalidate(); return true; }
                if (h == 0) { if (partial.length() > 0) { listener.onVoiceFinal(partial); partial = ""; } stop(); listener.onVoiceClose(); }
                else if (h == 1) { lang = lang.startsWith("vi") ? "en-US" : "vi-VN"; if (sr != null) { try { sr.cancel(); } catch (Throwable ignored) { } } if (active) start(); }
                else if (h == 4 && fixPkg != null) {
                    try { getContext().startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + fixPkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable ignored) { }
                    fixPkg = null; listener.onVoiceClose();
                }
                else if (h == 4 && wantDownload && !Vosk.isDownloading()) doDownload();
                else if (h == 4 && vosk.isRunning()) { vosk.stop(); state = ST_IDLE; status = "Tạm dừng — chạm vòng tròn để nói tiếp"; }
                else if (h == 4) {
                    if (state == ST_LISTEN || state == ST_SPEAK) { try { if (sr != null) sr.stopListening(); } catch (Throwable ignored) { } status = "Đang chuyển thành chữ…"; state = ST_WORK; }
                    else start();
                }
                invalidate(); return true;
            }
            case MotionEvent.ACTION_CANCEL: removeCallbacks(repeatDel); down = -1; invalidate(); return true;
        }
        return true;
    }
}
