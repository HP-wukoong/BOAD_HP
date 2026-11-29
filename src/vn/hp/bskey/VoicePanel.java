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
    private int misses;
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

    static boolean hasMic(Context c) {
        return Build.VERSION.SDK_INT < 23 || c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    /** bat dau nghe (goi khi hien bang) */
    void start() {
        active = true; misses = 0; partial = "";
        if (!hasMic(getContext())) {
            state = ST_ERR; status = "Cần cấp quyền micro — chạm 🎤 sau khi cho phép";
            if (listener != null) listener.onVoicePermission();
            invalidate(); return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(getContext())) {
            state = ST_ERR; status = "Máy chưa có dịch vụ nhận giọng nói — đang mở hộp thoại hệ thống";
            if (listener != null) listener.onVoiceFallback(lang);
            invalidate(); return;
        }
        listen();
    }

    void stop() {
        active = false; state = ST_IDLE;
        if (sr != null) { try { sr.cancel(); sr.destroy(); } catch (Throwable ignored) { } sr = null; }
    }

    private void listen() {
        try {
            if (sr == null) { sr = SpeechRecognizer.createSpeechRecognizer(getContext()); sr.setRecognitionListener(rl); }
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getContext().getPackageName());
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
            sr.startListening(i);
            state = ST_LISTEN; status = "Đang nghe…"; partial = "";
        } catch (Throwable t) {
            state = ST_ERR; status = "Không mở được micro: " + t.getClass().getSimpleName();
        }
        invalidate();
    }

    private final RecognitionListener rl = new RecognitionListener() {
        public void onReadyForSpeech(Bundle b) { state = ST_LISTEN; status = lang.startsWith("vi") ? "Mời nói tiếng Việt…" : "Speak English…"; invalidate(); }
        public void onBeginningOfSpeech() { state = ST_SPEAK; status = "Đang nghe…"; invalidate(); }
        public void onRmsChanged(float db) { levelT = Math.max(0, Math.min(1, (db + 2) / 12f)); invalidate(); }
        public void onBufferReceived(byte[] b) { }
        public void onEndOfSpeech() { state = ST_WORK; status = "Đang chuyển thành chữ…"; levelT = 0; invalidate(); }
        public void onError(int e) {
            levelT = 0;
            if (!active) return;
            if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                if (partial.length() > 0 && listener != null) { listener.onVoiceFinal(partial); partial = ""; }
                if (++misses >= 2) { state = ST_IDLE; status = "Tạm dừng — chạm 🎤 để nói tiếp"; invalidate(); return; }
                listen(); return;
            }
            if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { state = ST_ERR; status = "Cần quyền micro"; if (listener != null) listener.onVoicePermission(); invalidate(); return; }
            if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == SpeechRecognizer.ERROR_CLIENT) {
                if (sr != null) { try { sr.destroy(); } catch (Throwable ignored) { } sr = null; }
                if (++misses < 3) { postDelayed(new Runnable() { public void run() { if (active) listen(); } }, 300); return; }
            }
            state = ST_ERR;
            status = e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ? "Lỗi mạng — kiểm tra kết nối rồi chạm 🎤"
                : e == SpeechRecognizer.ERROR_AUDIO ? "Lỗi micro — ứng dụng khác đang dùng?"
                : e == 12 || e == 13 ? "Chưa có gói ngôn ngữ này — chạm 🎤 thử lại / đổi ngôn ngữ"
                : "Lỗi nhận giọng (" + e + ") — chạm 🎤 thử lại";
            invalidate();
        }
        public void onResults(Bundle b) {
            ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            String t = r != null && !r.isEmpty() ? r.get(0) : partial;
            partial = "";
            if (t != null && t.trim().length() > 0) { misses = 0; if (listener != null) listener.onVoiceFinal(t.trim()); }
            if (active) listen();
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
        if (bg == null) { try { bg = android.graphics.BitmapFactory.decodeStream(getContext().getAssets().open("voice/bg.webp")); } catch (Throwable ignored) { } }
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
            pF.setShader(new LinearGradient(0, ly - hh / 2, 0, ly + hh / 2, new int[]{0xFFFFD24A, 0xFFFF8A00, 0xFFFFD24A}, null, Shader.TileMode.CLAMP));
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
            float maxW = W - 40 * d;
            String m2 = msg;
            while (m2.length() > 1 && pT.measureText("…" + m2) > maxW) m2 = m2.substring(1);
            if (!m2.equals(msg)) m2 = "…" + m2;
            float tw = pT.measureText(m2), cy = Y(745);
            pF.setColor(0xB30A0B0D); c.drawRoundRect(new RectF(W / 2f - tw / 2 - 14 * d, cy - 18 * d, W / 2f + tw / 2 + 14 * d, cy + 14 * d), 10 * d, 10 * d, pF);
            pT.setColor(partial.length() > 0 ? 0xFFFFFFFF : state == ST_ERR ? 0xFFFF8A8A : 0xFFFFD24A);
            c.drawText(m2, W / 2f, cy + 5 * d, pT);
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
