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
    private final RectF bClose = new RectF(), bLang = new RectF(), bDel = new RectF(), bDone = new RectF(), orb = new RectF();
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
        public void onReadyForSpeech(Bundle b) { state = ST_LISTEN; status = "Mời nói" + (lang.startsWith("vi") ? " (Tiếng Việt)…" : " (English)…"); invalidate(); }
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

    // ================= ve =================
    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        level += (levelT - level) * 0.25f;
        pF.setShader(new LinearGradient(0, 0, 0, H, 0xF708101A, 0xF70B0D11, Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, pF); pF.setShader(null);
        // luoi HUD mo
        pS.setStrokeWidth(1); pS.setColor(0x1400E5FF);
        for (float x = (t * 12 * d) % (24 * d); x < W; x += 24 * d) c.drawLine(x, 0, x, H, pS);
        for (float y = 0; y < H; y += 24 * d) c.drawLine(0, y, W, y, pS);
        // thanh tren: ABC · ngon ngu · ⌫ · Xong
        float bh = 34 * d, y0 = 8 * d;
        bClose.set(8 * d, y0, 8 * d + 60 * d, y0 + bh);
        bDone.set(W - 8 * d - 72 * d, y0, W - 8 * d, y0 + bh);
        bDel.set(bDone.left - 8 * d - 48 * d, y0, bDone.left - 8 * d, y0 + bh);
        bLang.set(bClose.right + 8 * d, y0, bClose.right + 8 * d + 92 * d, y0 + bh);
        chip(c, bClose, "ABC", down == 0, false);
        chip(c, bLang, lang.startsWith("vi") ? "🇻🇳 Tiếng Việt" : "🇺🇸 English", down == 1, false);
        chip(c, bDel, "⌫", down == 2, false);
        chip(c, bDone, "Xong", down == 3, true);
        // qua cau micro
        float cx = W / 2f, cy = y0 + bh + (H - y0 - bh) * 0.52f, R = Math.min(36 * d, (H - y0 - bh) * 0.2f);
        boolean live = state == ST_LISTEN || state == ST_SPEAK;
        orb.set(cx - R * 1.6f, cy - R * 1.6f, cx + R * 1.6f, cy + R * 1.6f);
        int hot = state == ST_ERR ? 0xFFFF4D6A : accent;
        // vong song am
        for (int i = 0; i < 3; i++) {
            float ph = (t * 0.9f + i / 3f) % 1f;
            float rr = R * (1.15f + (live ? ph * (0.9f + level * 1.4f) : 0.15f * i));
            pS.setStrokeWidth(2 * d * (1 - ph)); pS.setColor(Fx.alpha(0xFF00E5FF, live ? 0.6f * (1 - ph) : 0.18f));
            c.drawCircle(cx, cy, rr, pS);
        }
        // vong HUD xoay
        pS.setStrokeWidth(2.2f * d);
        for (int k = 0; k < 2; k++) {
            float rr = R * (1.32f + k * 0.18f), sw = k == 0 ? 50 : 30, rot = (k == 0 ? 1 : -1.6f) * t * 90;
            pS.setShader(new LinearGradient(cx - rr, cy, cx + rr, cy, 0xFF00E5FF, hot, Shader.TileMode.CLAMP));
            for (int q = 0; q < 3; q++) c.drawArc(new RectF(cx - rr, cy - rr, cx + rr, cy + rr), rot + q * 120, sw, false, pS);
            pS.setShader(null);
        }
        float pulse = 1 + level * 0.18f + (state == ST_WORK ? 0.05f * (float) Math.sin(t * 10) : 0);
        pF.setShader(new RadialGradient(cx, cy, R * 2.2f * pulse, new int[]{Fx.alpha(hot, 0.55f), Fx.alpha(hot, 0)}, null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 2.2f * pulse, pF);
        pF.setShader(new RadialGradient(cx - R * 0.3f, cy - R * 0.4f, R * 1.3f * pulse, new int[]{0xFF3DF2FF, hot, Fx.lerp(hot, 0xFF0B0D11, 0.55f)}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * pulse, pF); pF.setShader(null);
        // bieu tuong micro
        float u = R * 0.11f;
        pS.setColor(0xFF06121A); pS.setStrokeWidth(2.4f * d);
        c.drawRoundRect(new RectF(cx - 2.2f * u, cy - 4.6f * u, cx + 2.2f * u, cy + 1.4f * u), 2.2f * u, 2.2f * u, pS);
        c.drawArc(new RectF(cx - 3.8f * u, cy - 2.4f * u, cx + 3.8f * u, cy + 3.6f * u), 20, 140, false, pS);
        c.drawLine(cx, cy + 3.6f * u, cx, cy + 5.2f * u, pS);
        // cot am luong hai ben
        for (int sd = -1; sd <= 1; sd += 2) for (int i = 0; i < 6; i++) {
            float x = cx + sd * (R * 2.0f + i * 9 * d);
            float hh = (6 + (live ? 26 * level * (float) Math.abs(Math.sin(t * 7 + i * 1.3f + sd)) : 2)) * d * (1 - i * 0.1f);
            pS.setColor(Fx.alpha(i % 2 == 0 ? 0xFF00E5FF : accent, live ? 0.9f - i * 0.1f : 0.25f)); pS.setStrokeWidth(3.2f * d);
            c.drawLine(x, cy - hh / 2, x, cy + hh / 2, pS);
        }
        // chu tam thoi + trang thai
        pT.setTypeface(font); pT.setTextSize(15 * d); pT.setColor(0xFFF2FBFF);
        String p = partial.length() > 0 ? partial : "";
        if (p.length() > 0) {
            float maxW = W - 32 * d;
            while (p.length() > 1 && pT.measureText("…" + p) > maxW) p = p.substring(1);
            if (!p.equals(partial)) p = "…" + p;
            c.drawText(p, cx, y0 + bh + 26 * d, pT);
        }
        pT.setTypeface(tech); pT.setTextSize(11 * d); pT.setColor(state == ST_ERR ? 0xFFFF8AA0 : 0xB3CDEBFF);
        c.drawText(status, cx, H - 14 * d, pT);
        postInvalidateOnAnimation();   // chi chay khi bang dang hien
    }

    private void chip(Canvas c, RectF r, String s, boolean dn, boolean primary) {
        float rr = r.height() / 2;
        if (primary) { pF.setShader(new LinearGradient(r.left, 0, r.right, 0, 0xFF00E5FF, accent, Shader.TileMode.CLAMP)); c.drawRoundRect(r, rr, rr, pF); pF.setShader(null); }
        else { pF.setColor(dn ? 0x4400E5FF : 0x1FFFFFFF); c.drawRoundRect(r, rr, rr, pF); pS.setColor(0x6600E5FF); pS.setStrokeWidth(d); c.drawRoundRect(r, rr, rr, pS); }
        if (dn && primary) { pF.setColor(0x33000000); c.drawRoundRect(r, rr, rr, pF); }
        pT.setTypeface(font); pT.setTextSize(13 * d); pT.setColor(primary ? 0xFF06121A : 0xFFE9FCFF);
        Paint.FontMetrics fm = pT.getFontMetrics();
        c.drawText(s, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, pT);
    }

    private int hit(float x, float y) {
        if (bClose.contains(x, y)) return 0;
        if (bLang.contains(x, y)) return 1;
        if (bDel.contains(x, y)) return 2;
        if (bDone.contains(x, y)) return 3;
        if (orb.contains(x, y)) return 4;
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
                if (h == 0 || h == 3) { if (partial.length() > 0) { listener.onVoiceFinal(partial); partial = ""; } stop(); listener.onVoiceClose(); }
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
