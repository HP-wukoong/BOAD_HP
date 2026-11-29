package vn.hp.bskey;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.MaskFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.util.SparseArray;

import java.util.Random;

/**
 * Hieu ung ve bang Canvas (khong dung anh): net phat sang 3 lop, vong dien, tia set.
 * Thoi gian theo video goc: cung xanh -> vong cyan -> vong dien -> tia set vang chanh ben trong
 * -> buc xa ngang/doc -> hat bui.
 */
final class Fx {
    static final int CYAN_RING = 0xFF22E0C0, CYAN_CORE = 0xFFC8FFF6, ARC_BLUE = 0xFF4FB8FF;
    static final int LIME = 0xFF9BFF2E, LIME_CORE = 0xFFF4FFB0, LIME_HAZE = 0xFFC6FF3A;
    static final int AMBER = 0xFFFFC23A, GREEN_RING = 0xFF2BFF9A;

    private final float d;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SparseArray<MaskFilter> blurs = new SparseArray<MaskFilter>();
    private final Path tmp = new Path();

    Fx(float density) {
        d = density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    static int alpha(int c, float a) {
        a = Math.max(0, Math.min(1, a));
        return (c & 0x00FFFFFF) | ((int) (((c >>> 24) & 255) * a) << 24);
    }

    static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) {
            int x = (a >> s) & 255, y = (b >> s) & 255;
            r |= ((int) (x + (y - x) * t)) << s;
        }
        return r;
    }

    static float ease(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t); }

    private MaskFilter blur(float r) {
        if (Build.VERSION.SDK_INT < 28 || r <= 0.5f) return null;
        int k = Math.round(r * 2);
        MaskFilter m = blurs.get(k);
        if (m == null) { m = new BlurMaskFilter(k / 2f, BlurMaskFilter.Blur.NORMAL); blurs.put(k, m); }
        return m;
    }

    /** Net phat sang: quang rong (mo), than mau, loi sang */
    void glowStroke(Canvas c, Path p, int color, float w, float a, float blurR, int core) {
        if (a <= 0.01f) return;
        stroke.setMaskFilter(blur(blurR * 1.6f)); stroke.setStrokeWidth(w * 3.4f); stroke.setColor(alpha(color, a * 0.45f)); c.drawPath(p, stroke);
        stroke.setMaskFilter(blur(blurR * 0.35f)); stroke.setStrokeWidth(w * 1.5f); stroke.setColor(alpha(color, a * 0.95f)); c.drawPath(p, stroke);
        stroke.setMaskFilter(null); stroke.setStrokeWidth(w * 0.45f); stroke.setColor(alpha(core, a * 0.9f)); c.drawPath(p, stroke);
    }

    Path jagCircle(Path p, float cx, float cy, float r, float amp, Random rnd, int n) {
        p.reset();
        for (int i = 0; i <= n; i++) {
            double a = i * 2 * Math.PI / n;
            float rr = r + (i % n == 0 ? 0 : (rnd.nextFloat() * 2 - 1) * amp);
            float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    Path bolt(Path p, float x0, float y0, float x1, float y1, Random rnd, int segs, float amp) {
        p.moveTo(x0, y0);
        float dx = x1 - x0, dy = y1 - y0, L = (float) Math.hypot(dx, dy);
        if (L < 1) L = 1;
        float nx = -dy / L, ny = dx / L;
        for (int s = 1; s < segs; s++) {
            float f = s / (float) segs, j = (rnd.nextFloat() * 2 - 1) * amp;
            p.lineTo(x0 + dx * f + nx * j, y0 + dy * f + ny * j);
        }
        p.lineTo(x1, y1);
        return p;
    }

    private void haze(Canvas c, float cx, float cy, float rx, float ry, int color, float a) {
        if (a <= 0.01f) return;
        fill.setMaskFilter(null);
        fill.setShader(new RadialGradient(cx, cy, Math.max(rx, ry), alpha(color, a), alpha(color, 0), Shader.TileMode.CLAMP));
        c.save(); c.scale(1, ry / rx, cx, cy);
        c.drawCircle(cx, cy, rx, fill);
        c.restore();
        fill.setShader(null);
    }

    static final int RING_MS = 200, LETTER_MS = 380;

    /**
     * Hieu ung nhan phim. t: ms tu luc nhan. letter=true: vong + tia set; false: chi vong sang.
     * @return true neu con dang chay
     */
    boolean press(Canvas c, float cx, float cy, float kh, long t, boolean letter, long seed) {
        float R = kh * 0.62f;
        int frame = (int) (t / 16);
        Random rnd = new Random(seed * 1000 + frame);
        if (t < RING_MS + (letter ? 0 : 60)) {
            if (t < 40) { // hai cung xanh duong mo ra tu hai ben
                float f = t / 40f, a = 0.35f + 0.4f * f, sweep = 60 + 90 * f;
                RectF o = new RectF(cx - R * 1.08f, cy - R * 1.08f, cx + R * 1.08f, cy + R * 1.08f);
                for (int i = 0; i < 2; i++) {
                    tmp.reset(); tmp.addArc(o, i == 0 ? 180 - sweep / 2 : -sweep / 2, sweep);
                    glowStroke(c, tmp, ARC_BLUE, 2.2f * d, a, 6 * d, 0xFFFFFFFF);
                }
            } else { // vong cyan -> vong dien
                long end = RING_MS + (letter ? 0 : 60);
                float f = (t - 40) / (float) (end - 40);
                float a = t < end - 80 ? 1f : Math.max(0, (end - t) / 80f);
                float amp = (t < 60 ? 0.6f : 2.0f) * d;
                for (int k = 0; k < 2; k++) {
                    jagCircle(tmp, cx, cy, R * (1f + 0.04f * f) + k * 1.2f * d, amp, rnd, 90);
                    glowStroke(c, tmp, CYAN_RING, (k == 0 ? 2.6f : 1.2f) * d, a * (k == 0 ? 1f : 0.7f), 7 * d, CYAN_CORE);
                }
            }
        }
        if (!letter) return t < RING_MS + 60;
        // tia set ben trong vong (80-190ms)
        if (t >= 80 && t < 190) {
            float a = Math.min(1, (t - 80) / 30f) * (t < 160 ? 1 : Math.max(0, 1 - (t - 160) / 30f));
            haze(c, cx, cy, R, R, LIME_HAZE, 0.35f * a);
            tmp.reset();
            for (int i = 0; i < 14; i++) {
                double ang = rnd.nextDouble() * Math.PI * 2;
                float L = R * (0.5f + 0.48f * rnd.nextFloat());
                bolt(tmp, cx + (rnd.nextFloat() * 8 - 4) * d, cy + (rnd.nextFloat() * 8 - 4) * d,
                    cx + (float) Math.cos(ang) * L, cy + (float) Math.sin(ang) * L, rnd, 9, R * 0.14f);
            }
            glowStroke(c, tmp, LIME, 0.9f * d, a, 4 * d, LIME_CORE);
        }
        // buc xa ngang + doc (150-290ms)
        if (t >= 150 && t < 290) {
            float f = (t - 150) / 140f, a = 1 - f * 0.8f;
            haze(c, cx, cy, R * 1.7f, R * 0.8f, LIME_HAZE, 0.28f * a);
            tmp.reset();
            for (int i = 0; i < 18; i++) {
                boolean horiz = i < 13;
                double ang = horiz ? (rnd.nextFloat() < 0.5f ? 0 : Math.PI) + (rnd.nextFloat() - 0.5f) * 0.7f
                    : (rnd.nextFloat() < 0.5f ? Math.PI / 2 : -Math.PI / 2) + (rnd.nextFloat() - 0.5f) * 0.6f;
                float L = R * (0.9f + 1.0f * ease(f)) * (0.6f + 0.55f * rnd.nextFloat()) * (horiz ? 1f : 0.8f);
                float s = R * 0.15f * rnd.nextFloat();
                bolt(tmp, cx + (float) Math.cos(ang) * s, cy + (float) Math.sin(ang) * s,
                    cx + (float) Math.cos(ang) * L, cy + (float) Math.sin(ang) * L, rnd, 7, R * 0.13f);
            }
            glowStroke(c, tmp, LIME, 0.85f * d, a, 3.5f * d, LIME_CORE);
        }
        // hat bui (240-380ms)
        if (t >= 240 && t < LETTER_MS) {
            float f = (t - 240) / 140f;
            fill.setMaskFilter(null); fill.setShader(null); fill.setColor(alpha(LIME_HAZE, 1 - f));
            Random r2 = new Random(seed);
            for (int i = 0; i < 18; i++) {
                double ang = r2.nextDouble() * Math.PI * 2;
                float L = R * (0.3f + 1.3f * r2.nextFloat()) * (1 + 0.3f * f);
                float x = cx + (float) Math.cos(ang) * L * (Math.abs(Math.cos(ang)) > 0.6 ? 1.4f : 1f), y = cy + (float) Math.sin(ang) * L;
                c.drawCircle(x, y, 0.9f * d * (0.6f + 0.8f * r2.nextFloat()), fill);
            }
        }
        return t < LETTER_MS;
    }

    // ================= vong nang luong cho man mo ban phim =================
    void energyRing(Canvas c, float cx, float cy, float ringR, int color, float a, float amp, long t) {
        Random rnd = new Random(t / 16);
        haze(c, cx, cy, ringR * 1.35f, ringR * 1.35f, color, 0.22f * a);
        for (int k = 0; k < 3; k++) {
            jagCircle(tmp, cx, cy, ringR + (k - 1) * 2.4f * d, amp * (1 + k * 0.3f), rnd, 96);
            glowStroke(c, tmp, color, (k == 1 ? 5.5f : 1.8f) * d, a * (k == 1 ? 1f : 0.8f), 10 * d, lerp(color, 0xFFFFFFFF, 0.6f));
        }
    }

    void steamPuff(Canvas c, float x, float y, float r, float a) {
        if (a <= 0.01f) return;
        fill.setMaskFilter(null);
        fill.setShader(new RadialGradient(x, y, r, alpha(0xFFE8EEF4, a), alpha(0xFFE8EEF4, 0), Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, fill);
        fill.setShader(null);
    }

    void heatBar(Canvas c, float x0, float x1, float cy, float h, float a) {
        fill.setMaskFilter(blur(3 * d));
        fill.setShader(new android.graphics.LinearGradient(x0, 0, x1, 0,
            new int[]{alpha(0xFFFFE08A, a), alpha(0xFFFF6A1A, a * 0.9f), alpha(0xFFB3200A, 0)}, null, Shader.TileMode.CLAMP));
        c.drawRect(Math.min(x0, x1), cy - h / 2, Math.max(x0, x1), cy + h / 2, fill);
        fill.setShader(null); fill.setMaskFilter(null);
    }
}
