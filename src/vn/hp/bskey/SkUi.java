package vn.hp.bskey;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * Bo dieu khien kieu Sakuga (chuyen tu sakuga-vfx, MIT) cho man Cai dat:
 * nut nhan bep xuong / dao mau / no gai + may + ドン; cong tac truot co vet nhoe, va cham bot nuoc; nen "liquid" chuyen dong.
 */
final class SkUi {
    static final int FILL = Sakuga.FILL, SHADE = Sakuga.SHADE, LINE = Sakuga.LINE, ACC = Sakuga.ACCENT, INK = Sakuga.INK;

    /**
     * Chu chay: neu chu dai hon khung thi cuon tu phai sang trai (lap lai) de doc het noi dung.
     * @return true neu dang chay (can ve lai)
     */
    static boolean marquee(Canvas c, String s, Paint p, float left, float right, float baseline, float d, boolean center) {
        Paint.Align old = p.getTextAlign();
        p.setTextAlign(Paint.Align.LEFT);
        float w = p.measureText(s), box = right - left;
        if (w <= box) {
            c.drawText(s, center ? left + (box - w) / 2 : left, baseline, p);
            p.setTextAlign(old);
            return false;
        }
        float gap = 40 * d, period = w + gap;
        long t = SystemClock.uptimeMillis();
        float pause = 1200, speed = 38 * d / 1000f;            // dung 1.2s o dau roi chay
        float cycle = pause + period / speed;
        float ph = t % (long) cycle;
        float off = ph < pause ? 0 : (ph - pause) * speed;
        c.save();
        c.clipRect(left, baseline - p.getTextSize() * 1.3f, right, baseline + p.getTextSize() * 0.5f);
        c.drawText(s, left - off, baseline, p);
        if (off > 0) c.drawText(s, left - off + period, baseline, p);
        c.restore();
        p.setTextAlign(old);
        return true;
    }

    /** Lop phu ve hieu ung tren toan man (khong nhan cham). */
    static final class FxLayer extends View {
        final Sakuga fx;
        private final int[] me = new int[2], other = new int[2];
        FxLayer(Context c) { super(c); fx = new Sakuga(c, c.getResources().getDisplayMetrics().density); setWillNotDraw(false); }
        /** toa do (trong lop phu) cua diem (fx, fy) tinh theo ty le kich thuoc view v */
        float[] at(View v, float fxr, float fyr) {
            getLocationInWindow(me); v.getLocationInWindow(other);
            return new float[]{other[0] - me[0] + v.getWidth() * fxr, other[1] - me[1] + v.getHeight() * fyr};
        }
        void kick() { postInvalidateOnAnimation(); }
        @Override protected void onDraw(Canvas c) { if (fx.draw(c)) postInvalidateOnAnimation(); }
    }

    /** Nen chat long: cac khoi mau mo troi cham + luoi tuong lai */
    static final class LiquidBg extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), g = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] cols = {0xFF00E5FF, 0xFFB14BFF, 0xFFFF3DAA, 0xFF3DFFB0, 0xFF3D6BFF};
        private final Shader[] sh = new Shader[cols.length];
        private final long t0 = SystemClock.uptimeMillis();
        private final float d;
        LiquidBg(Context c) {
            super(c); d = c.getResources().getDisplayMetrics().density;
            for (int i = 0; i < cols.length; i++) sh[i] = new RadialGradient(0, 0, 1, new int[]{(cols[i] & 0x00FFFFFF) | 0x8C000000, (cols[i] & 0x00FFFFFF) | 0x26000000, cols[i] & 0x00FFFFFF}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
            g.setStyle(Paint.Style.STROKE); g.setStrokeWidth(1);
        }
        @Override protected void onDraw(Canvas c) {
            int W = getWidth(), H = getHeight();
            float t = (SystemClock.uptimeMillis() - t0) / 1000f;
            p.setShader(new LinearGradient(0, 0, W, H, new int[]{0xFF05060F, 0xFF0B0A22, 0xFF040B14}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, H, p); p.setShader(null);
            float R = Math.max(W, H) * 0.42f;
            for (int i = 0; i < cols.length; i++) {
                float ph = i * 1.7f;
                float x = W * (0.5f + 0.42f * (float) Math.sin(t * 0.13f + ph) * (float) Math.cos(t * 0.07f + i));
                float y = H * (0.15f + 0.18f * i + 0.08f * (float) Math.sin(t * 0.11f + ph * 2));
                float r = R * (0.75f + 0.25f * (float) Math.sin(t * 0.2f + ph));
                p.setShader(sh[i]);
                c.save(); c.translate(x, y); c.scale(r * 1.25f, r * 0.85f); c.drawCircle(0, 0, 1, p); c.restore();
            }
            p.setShader(null);
            // luoi phoi canh mo o nua duoi + vach quet
            g.setColor(0x1A7FE8FF);
            float hz = H * 0.62f;
            for (int i = -12; i <= 12; i++) c.drawLine(W / 2f + i * W * 0.04f, hz, W / 2f + i * W * 0.22f, H, g);
            float sp = (t * 40 * d) % (40 * d);
            for (float y = hz; y < H; ) { c.drawLine(0, y, W, y, g); y += (y - hz) * 0.18f + 6 * d + sp * 0.05f; }
            float scan = (t * 0.12f % 1f) * H;
            p.setShader(new LinearGradient(0, scan - 60 * d, 0, scan, 0x0000E5FF, 0x1400E5FF, Shader.TileMode.CLAMP));
            c.drawRect(0, scan - 60 * d, W, scan, p); p.setShader(null);
            postInvalidateDelayed(33);
        }
    }

    /** Nut bam sakuga: primary = no lon + ドン; secondary = bep nhe + 3 gai o goc */
    static final class Button extends View {
        interface OnTap { void tap(Button b); }
        String text; final boolean primary; OnTap onTap; FxLayer layer; String word = "don";
        private final float d;
        private final Sakuga.Spring s = new Sakuga.Spring(1, 520, 15), pop = new Sakuga.Spring(1, 300, 12), tilt = new Sakuga.Spring(0, 260, 10);
        private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG), pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long invUntil, last;
        private final RectF r = new RectF();
        private final Runnable after = new Runnable() { public void run() {
            s.x = 1.22f;
            if (layer != null) {
                float[] c0 = layer.at(Button.this, 0.5f, 0.5f);
                layer.fx.ring(c0[0] + 6 * d, c0[1] - 30 * d, 22, 8, 1.1f, 3.5f);
                layer.fx.ring(c0[0] + 40 * d, c0[1] - 34 * d, 14, 5, 1f, 3f);
                layer.kick();
            }
            anim();
        }};

        Button(Context c, String text, boolean primary, Typeface tf) {
            super(c); this.text = text; this.primary = primary;
            d = c.getResources().getDisplayMetrics().density;
            pt.setTypeface(Typeface.create(tf, Typeface.BOLD_ITALIC)); pt.setTextAlign(Paint.Align.CENTER);
            pt.setTextSkewX(-0.12f);
            setClickable(true);
        }
        void setText(String t) { text = t; invalidate(); }
        private void anim() { last = 0; postInvalidateOnAnimation(); }

        @Override protected void onMeasure(int w, int h) {
            pt.setTextSize(d * (primary ? 17 : 14.5f));
            int want = (int) (pt.measureText(text) + d * (primary ? 64 : 40));
            int mode = View.MeasureSpec.getMode(w), size = View.MeasureSpec.getSize(w);
            int W = mode == View.MeasureSpec.EXACTLY ? size : mode == View.MeasureSpec.AT_MOST ? Math.min(want, size) : want;
            setMeasuredDimension(W, (int) (d * (primary ? 58 : 46)));
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    s.to = primary ? 0.5f : 0.72f; anim();
                    if (primary && layer != null) { float[] c0 = layer.at(this, 0.5f, 0); layer.fx.ticks(c0[0], c0[1] - 4 * d, 3, 4, 14, (float) (-Math.PI / 2), 0.4f, 0.5f); layer.kick(); }
                    return true;
                case MotionEvent.ACTION_UP:
                    s.to = 1;
                    if (e.getX() >= 0 && e.getX() <= getWidth() && e.getY() >= -d * 20 && e.getY() <= getHeight() + d * 20) impact();
                    anim();
                    return true;
                case MotionEvent.ACTION_CANCEL: s.to = 1; anim(); return true;
            }
            return true;
        }

        void impact() {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (primary) {
                s.x = Math.min(s.x, 0.6f); pop.x = 1.24f; tilt.x = -5; invUntil = SystemClock.uptimeMillis() + 190;
                if (layer != null) {
                    float[] c0 = layer.at(this, 0.5f, 0.5f); float hw = getWidth() / 2f;
                    layer.fx.burst(c0[0], c0[1], Math.min(70, getWidth() / d * 0.42f), 17, 0.48f);
                    layer.fx.shards(c0[0], c0[1], 9, 240, 7, 0.95f, 0, 6.28f);
                    float[][] dirs = {{-1, -0.5f}, {1, -1}, {-1, 0.9f}, {1, 1}};
                    for (float[] q : dirs) layer.fx.puff(c0[0] + q[0] * (hw + 6 * d), c0[1] + q[1] * 22 * d, 5, 12 + (float) Math.random() * 4, q[0] * 46, q[1] * 30 - 6, 0.85f);
                    layer.fx.word(word, c0[0] + 10 * d, c0[1] - 66 * d, 130, -0.12f, 1.05f, FILL, INK);
                    layer.kick();
                }
                removeCallbacks(after); postDelayed(after, 200);
            } else {
                s.x = Math.min(s.x, 0.8f); s.v += 4;
                if (layer != null) { float[] c0 = layer.at(this, 1, 0); layer.fx.ticks(c0[0] - 8 * d, c0[1] - 4 * d, 3, 5, 15, -1.05f, 0.42f, 0.36f); layer.kick(); }
            }
            if (onTap != null) onTap.tap(this);
        }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1000f); last = now;
            float y = s.step(dt), p = pop.step(dt), rt = tilt.step(dt);
            boolean still = Math.abs(y - 1) < 0.001f && Math.abs(s.v) < 0.01f && Math.abs(p - 1) < 0.001f && Math.abs(rt) < 0.02f && now > invUntil;
            float wide = primary ? 0.24f : 0.3f;
            int W = getWidth(), H = getHeight();
            c.save();
            c.translate(W / 2f, H / 2f); c.rotate(rt); c.scale((1 + (1 - y) * wide) * p, y * p); c.translate(-W / 2f, -H / 2f);
            float bw = 2.6f * d, sh = primary ? 5 * d : 3.5f * d, rad = (H - sh) / 2f;
            r.set(bw, bw, W - bw, H - sh - bw);
            boolean inv = now < invUntil;
            pf.setStyle(Paint.Style.FILL);
            pf.setColor(primary ? LINE : 0xFF8A80E8); c.drawRoundRect(new RectF(r.left, r.top + sh, r.right, r.bottom + sh), rad, rad, pf);   // bong cung
            pf.setColor(inv ? INK : FILL); c.drawRoundRect(r, rad, rad, pf);
            if (!inv) { // mat bong duoi kieu cel-shade
                c.save(); c.clipRect(r.left, r.centerY() + r.height() * 0.18f, r.right, r.bottom);
                pf.setColor(0x33B8B3FF); c.drawRoundRect(r, rad, rad, pf); c.restore();
            }
            pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(bw); pf.setColor(primary ? LINE : 0xFF8A80E8); c.drawRoundRect(r, rad, rad, pf);
            pt.setColor(inv ? FILL : INK);
            Paint.FontMetrics fm = pt.getFontMetrics();
            boolean run = marquee(c, text, pt, r.left + rad * 0.7f, r.right - rad * 0.7f, r.centerY() - (fm.ascent + fm.descent) / 2, d, true);
            c.restore();
            if (!still) postInvalidateOnAnimation(); else { last = 0; if (run) postInvalidateDelayed(16); }
        }
    }

    /** Cong tac: num truot co vet nhoe, dap vao dau ray tung bot, ray ngap mau */
    static final class Toggle extends View {
        interface OnChange { void change(boolean on); }
        boolean on; OnChange onChange; FxLayer layer; int accent = ACC;
        private final float d;
        private final Sakuga.Spring pos = new Sakuga.Spring(0, 260, 16), sq = new Sakuga.Spring(1, 520, 13), flood = new Sakuga.Spring(0, 140, 18);
        private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long last; private float prevPos;
        private final RectF tr = new RectF();
        private boolean hitEnd;

        Toggle(Context c, boolean on) {
            super(c); this.on = on; d = c.getResources().getDisplayMetrics().density;
            pos.x = pos.to = on ? 1 : 0; flood.x = flood.to = on ? 1 : 0; prevPos = pos.x;
            setClickable(true);
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension((int) (62 * d), (int) (38 * d)); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { sq.to = 0.78f; anim(); return true; }
            if (e.getActionMasked() == MotionEvent.ACTION_UP) { sq.to = 1; flip(); return true; }
            if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) { sq.to = 1; anim(); }
            return true;
        }

        /** dat trang thai khong hieu ung, khong goi onChange */
        void set(boolean v) { if (on == v) return; on = v; pos.x = pos.to = v ? 1 : 0; pos.v = 0; flood.x = flood.to = v ? 1 : 0; prevPos = pos.x; invalidate(); }

        void flip() {
            on = !on; pos.to = on ? 1 : 0; flood.to = on ? 1 : 0; hitEnd = false;
            pos.v += on ? 2 : -2;
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (onChange != null) onChange.change(on);
            anim();
        }
        private void anim() { last = 0; postInvalidateOnAnimation(); }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1000f); last = now;
            float x = pos.step(dt), q = sq.step(dt), fl = flood.step(dt);
            int W = getWidth(), H = getHeight();
            float bw = 2.4f * d, sh = 3 * d;
            tr.set(bw, bw + 2 * d, W - bw, H - sh - bw);
            float rad = tr.height() / 2;
            pf.setStyle(Paint.Style.FILL);
            pf.setColor(LINE); c.drawRoundRect(new RectF(tr.left, tr.top + sh, tr.right, tr.bottom + sh), rad, rad, pf);
            pf.setColor(FILL); c.drawRoundRect(tr, rad, rad, pf);
            // ray ngap mau tu trai sang
            if (fl > 0.01f) {
                c.save(); c.clipRect(tr.left, tr.top, tr.left + tr.width() * Math.min(1, fl), tr.bottom);
                pf.setColor(accent); c.drawRoundRect(tr, rad, rad, pf); c.restore();
            }
            pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(bw); pf.setColor(LINE); c.drawRoundRect(tr, rad, rad, pf);
            float kr = rad - 3 * d, kx0 = tr.left + rad, kx1 = tr.right - rad;
            float kx = kx0 + (kx1 - kx0) * x, ky = tr.centerY();
            float vel = (x - prevPos) / Math.max(dt, 0.001f); prevPos = x;
            // vet nhoe xe rach phia sau num
            if (Math.abs(vel) > 1.5f) {
                float len = Math.min(kx1 - kx0, Math.abs(vel) * 6 * d), dir = vel > 0 ? -1 : 1;
                Path tail = new Path();
                tail.moveTo(kx, ky - kr * 0.9f);
                int n = 5;
                for (int i = 1; i <= n; i++) { float u = i / (float) n; tail.lineTo(kx + dir * len * u, ky - kr * 0.9f * (1 - u) + (i % 2 == 0 ? 2 : -2) * d); }
                tail.lineTo(kx, ky + kr * 0.9f); tail.close();
                pf.setStyle(Paint.Style.FILL); pf.setColor(0xCCFFFFFF); c.drawPath(tail, pf);
                pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(1.6f * d); pf.setColor(LINE); c.drawPath(tail, pf);
            }
            // va cham cuoi ray -> bot nuoc + lap lanh
            if (!hitEnd && Math.abs(x - pos.to) < 0.04f && Math.abs(pos.v) > 0.5f) {
                hitEnd = true;
                if (layer != null) {
                    float[] p0 = layer.at(this, 0, 0);
                    float ex = p0[0] + kx + (on ? kr : -kr), ey = p0[1] + ky;
                    if (on) { layer.fx.splash(ex - 4 * d, ey - 2 * d, 26, 26, 0.6f); layer.fx.kira(ex + 10 * d, ey - 22 * d, 10, 0.7f); }
                    else layer.fx.puff(ex, ey, 4, 7, -20, -10, 0.6f);
                    layer.kick();
                }
            }
            float sx = 1 + Math.min(0.35f, Math.abs(vel) * 0.04f) + (1 - q) * 0.3f, sy = q / (1 + Math.min(0.25f, Math.abs(vel) * 0.03f));
            c.save(); c.translate(kx, ky); c.scale(sx, sy);
            pf.setStyle(Paint.Style.FILL); pf.setColor(LINE); c.drawCircle(0, 2 * d, kr, pf);
            pf.setColor(FILL); c.drawCircle(0, 0, kr, pf);
            pf.setColor(SHADE); c.save(); c.clipRect(-kr, kr * 0.25f, kr, kr); c.drawCircle(0, 0, kr, pf); c.restore();
            pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(2 * d); pf.setColor(LINE); c.drawCircle(0, 0, kr, pf);
            c.restore();
            boolean still = Math.abs(x - pos.to) < 0.001f && Math.abs(pos.v) < 0.01f && Math.abs(q - 1) < 0.002f && Math.abs(fl - flood.to) < 0.002f;
            if (!still) postInvalidateOnAnimation(); else last = 0;
        }
    }

    /** O thu hieu ung ngay trong Cai dat: phim chu + space + phim xoa, cham de xem, doi lua chon la tu chay mau */
    /** thanh keo chinh gia tri (kich thuoc hieu ung...): keo ngang, hien % va vong xem truoc kich thuoc */
    static final class Slider extends View {
        interface OnChange { void change(int v, boolean done); }
        private final float d; private final String label; private final int min, max; int value; OnChange cb;
        private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG), pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean drag; private Typeface font;
        Slider(Context c, String label, int min, int max, int value, Typeface tf) {
            super(c); d = c.getResources().getDisplayMetrics().density; this.label = label; this.min = min; this.max = max; this.value = value; font = tf;
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(View.MeasureSpec.getSize(w), (int) (58 * d)); }
        private float x0() { return 14 * d; } private float x1() { return getWidth() - 14 * d; }
        private float pos() { return x0() + (x1() - x0()) * (value - min) / (float) (max - min); }
        @Override protected void onDraw(Canvas c) {
            float y = 40 * d, p = pos();
            pt.setTypeface(font); pt.setTextAlign(Paint.Align.LEFT); pt.setTextSize(14 * d); pt.setColor(0xFFDDE6F0);
            c.drawText(label, x0() - 4 * d, 17 * d, pt);
            pt.setTextAlign(Paint.Align.RIGHT); pt.setColor(0xFF3CFF8E); pt.setTextSize(15 * d);
            c.drawText(value + "%", x1() + 4 * d, 17 * d, pt);
            pf.setColor(0x33FFFFFF); c.drawRoundRect(x0(), y - 2 * d, x1(), y + 2 * d, 2 * d, 2 * d, pf);
            pf.setShader(new LinearGradient(x0(), 0, p, 0, 0xFF1E9E5A, 0xFF3CFF8E, Shader.TileMode.CLAMP));
            c.drawRoundRect(x0(), y - 2.5f * d, p, y + 2.5f * d, 2.5f * d, 2.5f * d, pf); pf.setShader(null);
            // moc 100%
            float m = x0() + (x1() - x0()) * (100 - min) / (float) (max - min);
            pf.setColor(0x88FFFFFF); c.drawRect(m - 0.75f * d, y - 7 * d, m + 0.75f * d, y + 7 * d, pf);
            float r = (drag ? 13 : 10) * d;
            pf.setShader(new RadialGradient(p, y, r * 2.2f, 0x663CFF8E, 0x003CFF8E, Shader.TileMode.CLAMP)); c.drawCircle(p, y, r * 2.2f, pf); pf.setShader(null);
            pf.setColor(0xFF0B0F14); c.drawCircle(p, y, r, pf);
            pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(2.4f * d); pf.setColor(0xFF3CFF8E); c.drawCircle(p, y, r, pf);
            pf.setStrokeWidth(1.4f * d); c.drawCircle(p, y, r * 0.25f + r * 0.55f * (value - min) / (float) (max - min), pf); pf.setStyle(Paint.Style.FILL);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { drag = true; getParent().requestDisallowInterceptTouchEvent(true); }
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_UP) {
                float f = Math.max(0, Math.min(1, (e.getX() - x0()) / (x1() - x0())));
                int v = Math.round((min + f * (max - min)) / 5f) * 5;
                if (Math.abs(v - 100) <= 4) v = 100;   // hit vao moc 100%
                v = Math.max(min, Math.min(max, v));
                if (v != value) { value = v; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); if (cb != null) cb.change(v, false); }
            }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { drag = false; if (cb != null) cb.change(value, true); }
            invalidate();
            return true;
        }
    }

    static final class FxPad extends View {
        private final float d;
        private final Fx fx; private final FxExtra fxe; private final Sakuga sk;
        private final android.content.SharedPreferences sp;
        private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG), pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String[] labs = {"A", "S", "D", "F", "space", "⌫"};
        private final RectF[] rs = new RectF[6];
        private final long[] downAt = new long[6];
        private final java.util.ArrayList<float[]> live = new java.util.ArrayList<float[]>();   // x, y, kh, t0, letter, kind, seed
        private final java.util.Random rnd = new java.util.Random();
        private Typeface font;

        FxPad(Context c, Typeface tf) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            FxExtra.assets = c.getAssets();
            fx = new Fx(d); fxe = new FxExtra(d, fx); sk = new Sakuga(c, d);
            sp = Prefs.sp(c); font = tf;
            pt.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < 6; i++) rs[i] = new RectF();
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(View.MeasureSpec.getSize(w), (int) (150 * d)); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float kh = 50 * d, top = h - kh - 10 * d, gap = 6 * d;
            float kw = (w - gap * 5) / 7.2f;
            float x = 0;
            for (int i = 0; i < 4; i++) { rs[i].set(x, top, x + kw, top + kh); x += kw + gap; }
            rs[4].set(x, top, x + kw * 2, top + kh); x += kw * 2 + gap;
            rs[5].set(x, top, w, top + kh);
        }

        /** chay mau tren phim chu (letter) hoac space */
        void demo(boolean letter) { hit(letter ? 2 : 4); }

        private void hit(int i) {
            boolean letter = i < 4;
            if (!sp.getBoolean("glow", true)) return;
            int fxi = Prefs.clampFx(sp.getInt(letter ? "fxl" : "fxf", letter ? 0 : 1));
            downAt[i] = android.os.SystemClock.uptimeMillis();
            if (fxi != Prefs.FX_OFF) {
                RectF r = rs[i];
                float kh = Math.min(r.height(), 64 * d);
                float scl = Prefs.clampSize(sp.getInt(letter ? "fxsl" : "fxsf", 100)) / 100f;
                if (fxi == 7) {
                    sk.keyHit(r.centerX(), r.centerY(), kh * scl);
                    if (i == 4) sk.word("pon", r.centerX(), r.centerY() - r.height(), 60, -0.14f, 0.8f, Sakuga.FILL, Sakuga.INK);
                } else live.add(new float[]{r.centerX(), r.centerY(), i == 4 ? r.height() * 1.05f : kh, android.os.SystemClock.uptimeMillis(), fxi == 0 ? 1 : 0, Prefs.fxKind(fxi), rnd.nextInt(), scl});
                if (live.size() > 8) live.remove(0);
            }
            postInvalidateOnAnimation();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) {
                int idx = e.getActionIndex();
                for (int i = 0; i < 6; i++) if (rs[i].contains(e.getX(idx), e.getY(idx))) { hit(i); performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); getParent().requestDisallowInterceptTouchEvent(true); }
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            long now = android.os.SystemClock.uptimeMillis();
            boolean anim = false;
            pf.setColor(0x33000000); c.drawRoundRect(0, 0, getWidth(), getHeight(), 18 * d, 18 * d, pf);
            pt.setTypeface(font); pt.setTextSize(11 * d); pt.setColor(0x99FFFFFF);
            c.drawText("Chạm phím để xem — chữ / chức năng & space", getWidth() / 2f, 18 * d, pt);
            for (int i = 0; i < 6; i++) {
                RectF r = rs[i];
                float k = Math.max(0, 1 - (now - downAt[i]) / 220f);
                if (k > 0) anim = true;
                pf.setColor(Fx.lerp(0xFF15191F, 0xFF1C3A2A, k)); c.drawRoundRect(r, 8 * d, 8 * d, pf);
                pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(1.2f * d); pf.setColor(Fx.lerp(0xFF3A4250, 0xFF3CFF8E, k)); c.drawRoundRect(r, 8 * d, 8 * d, pf); pf.setStyle(Paint.Style.FILL);
                pt.setTextSize((i < 4 ? 20 : 13) * d); pt.setColor(k > 0 && i < 4 ? 0xFFFFD23C : 0xFF3CFF8E);
                Paint.FontMetrics fm = pt.getFontMetrics();
                c.drawText(labs[i], r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, pt);
            }
            for (int i = live.size() - 1; i >= 0; i--) {
                float[] f = live.get(i);
                long t = now - (long) f[3];
                boolean scd = f.length > 7 && f[7] != 1;
                if (scd) { c.save(); c.scale(f[7], f[7], f[0], f[1]); }
                boolean on = f[5] >= 4 ? fxe.draw(c, (int) f[5], f[0], f[1], f[2], t, (long) f[6]) : fx.press(c, f[0], f[1], f[2], t, f[4] > 0, (long) f[6]);
                if (scd) c.restore();
                if (!on) live.remove(i); else anim = true;
            }
            if (sk.draw(c)) anim = true;
            if (anim) postInvalidateOnAnimation();
        }
    }
}
