package vn.hp.bskey;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * O xem noi dung dang nhap, nam ngay tren ban phim.
 * Dung cho game / ung dung khong day khung nhap len (vd man hinh ngang, game toan man hinh):
 * chu lay truc tiep tu o nhap cua ung dung (InputConnection) nen luon dong bo, co con tro nhap nhay.
 */
final class EchoBar extends View {
    private final float d;
    private String before = "", after = "", hint = "";
    private boolean password;
    private int accent = 0xFF3CFF8E;
    private final Paint pF = new Paint(Paint.ANTI_ALIAS_FLAG), pS = new Paint(Paint.ANTI_ALIAS_FLAG), pT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long blink0 = System.currentTimeMillis();
    private final Runnable blink = new Runnable() { public void run() { invalidate(); if (isShown()) postDelayed(this, 530); } };

    EchoBar(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        pS.setStyle(Paint.Style.STROKE);
        try { pT.setTypeface(Typeface.createFromAsset(c.getAssets(), "Lexend.ttf")); } catch (Throwable ignored) { }
    }

    void setAccent(int a) { accent = a; invalidate(); }

    void set(CharSequence b, CharSequence a, CharSequence h, boolean pw) {
        String nb = b == null ? "" : b.toString(), na = a == null ? "" : a.toString(), nh = h == null ? "" : h.toString();
        if (nb.equals(before) && na.equals(after) && nh.equals(hint) && pw == password) return;
        before = nb; after = na; hint = nh; password = pw;
        blink0 = System.currentTimeMillis();
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) (44 * d)); }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(blink); post(blink); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(blink); super.onDetachedFromWindow(); }
    @Override protected void onVisibilityChanged(View v, int vis) { super.onVisibilityChanged(v, vis); removeCallbacks(blink); if (vis == VISIBLE) post(blink); }

    private String mask(String s) { if (!password) return s.replace('\n', ' '); StringBuilder b = new StringBuilder(); for (int i = 0; i < s.length(); i++) b.append('•'); return b.toString(); }

    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight();
        pF.setColor(0xF20A0C10); c.drawRect(0, 0, W, H, pF);
        RectF r = new RectF(d * 6, d * 5, W - d * 6, H - d * 5);
        pF.setColor(0x14FFFFFF); c.drawRoundRect(r, r.height() / 2, r.height() / 2, pF);
        pS.setStrokeWidth(d * 1.2f);
        pS.setShader(new LinearGradient(r.left, 0, r.right, 0, 0xFF00E5FF, accent, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, r.height() / 2, r.height() / 2, pS); pS.setShader(null);
        // bieu tuong but
        float ix = r.left + r.height() * 0.55f, iy = r.centerY();
        pS.setColor(accent); pS.setStrokeWidth(d * 1.6f); pS.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(ix - d * 5, iy + d * 5, ix + d * 4, iy - d * 4, pS);
        c.drawLine(ix - d * 6, iy + d * 6.5f, ix - d * 3, iy + d * 6.5f, pS);
        float x0 = r.left + r.height() * 1.05f, x1 = r.right - r.height() * 0.5f, base = r.centerY() + d * 5.2f;
        pT.setTextSize(d * 15);
        String b = mask(before), a = mask(after);
        c.save(); c.clipRect(x0, r.top, x1, r.bottom);
        if (b.length() == 0 && a.length() == 0) {
            pT.setColor(0x66EFF4F8); c.drawText(hint.length() > 0 ? hint : "Nội dung đang nhập sẽ hiện ở đây…", x0, base, pT);
        } else {
            float bw = pT.measureText(b), room = x1 - x0;
            // giu con tro trong khung: neu chu truoc con tro dai qua thi cuon sang trai
            float sx = bw > room * 0.85f ? x0 + room * 0.85f - bw : x0;
            pT.setColor(0xFFEFF4F8); c.drawText(b, sx, base, pT);
            pT.setColor(0xB3EFF4F8); c.drawText(a, sx + bw, base, pT);
            if (((System.currentTimeMillis() - blink0) / 530) % 2 == 0) {
                pF.setColor(accent); float cx = sx + bw + d;
                c.drawRect(cx, r.centerY() - d * 9, cx + d * 2, r.centerY() + d * 9, pF);
            }
        }
        c.restore();
    }
}
