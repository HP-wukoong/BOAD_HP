package vn.hp.bskey;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.SparseArray;

import java.util.ArrayList;
import java.util.Random;

/** Hieu ung nhan phim bo sung: sam set, dau lau, lua, ma phap tran, glitch. */
final class FxExtra {
    static final int THUNDER = 4, SKULL = 5, FIRE = 6, MAGIC = 7, GLITCH = 8;

    private final float d;
    private final Fx fx;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), add = new Paint(Paint.ANTI_ALIAS_FLAG), st = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SparseArray<Shader> grads = new SparseArray<Shader>();
    private final Path tmp = new Path(), tmp2 = new Path(), unitFlame = new Path();
    private Path skullBody, skullCrack;
    private final Matrix m = new Matrix();
    private final ArrayList<Path> branches = new ArrayList<Path>();
    private final Path main = new Path();

    FxExtra(float density, Fx fx) {
        d = density; this.fx = fx;
        add.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        st.setStyle(Paint.Style.STROKE); st.setStrokeCap(Paint.Cap.ROUND); st.setStrokeJoin(Paint.Join.ROUND);
        unitFlame.moveTo(0, -2.1f);
        unitFlame.cubicTo(0.95f, -0.7f, 1.05f, 0.35f, 0, 1);
        unitFlame.cubicTo(-1.05f, 0.35f, -0.95f, -0.7f, 0, -2.1f);
        unitFlame.close();
        Matrix sm = new Matrix(); sm.setScale(1 / 1.1f, 1 / 1.1f); unitFlame.transform(sm);   // shader ban kinh 1 = 1.1 x co lua
        buildSkull();
    }

    static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    static float out3(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }
    static float back(float t) { float u = t - 1; return 1 + 2.70158f * u * u * u + 1.70158f * u * u; }

    /** gradient tron don vi (ban kinh 1 tai goc) -> ve bang translate/scale, alpha qua paint */
    private Shader grad(int key, int[] cols, float[] pos) {
        Shader s = grads.get(key);
        if (s == null) { s = new RadialGradient(0, 0, 1, cols, pos, Shader.TileMode.CLAMP); grads.put(key, s); }
        return s;
    }

    private void glowDot(Canvas c, float x, float y, float r, int key, int[] cols, float[] pos, float a, boolean additive) {
        if (a <= 0.01f || r <= 0.5f) return;
        Paint q = additive ? add : p;
        q.setShader(grad(key, cols, pos)); q.setAlpha((int) (255 * clamp(a)));
        c.save(); c.translate(x, y); c.scale(r, r); c.drawCircle(0, 0, 1, q); c.restore();
        q.setShader(null); q.setAlpha(255);
    }

    private void flame(Canvas c, float x, float y, float s, float a, int key, int[] cols) {
        if (a <= 0.01f || s <= 0.5f) return;
        add.setShader(grad(key, cols, new float[]{0, 0.45f, 1})); add.setAlpha((int) (255 * clamp(a)));
        c.save(); c.translate(x, y); c.scale(s * 1.1f, s * 1.1f); c.drawPath(unitFlame, add); c.restore();
        add.setShader(null); add.setAlpha(255);
    }

    boolean draw(Canvas c, int kind, float cx, float cy, float kh, long tl, long seed) {
        float t = tl;
        switch (kind) {
            case THUNDER: return thunder(c, cx, cy, kh, t, seed);
            case SKULL: return skull(c, cx, cy, kh, t, seed);
            case FIRE: return fire(c, cx, cy, kh, t, seed);
            case MAGIC: return magic(c, cx, cy, kh, t, seed);
            case GLITCH: return glitch(c, cx, cy, kh, t, seed);
        }
        return false;
    }

    // ---------- SAM SET: tia set giang tu tren xuong, chop sang, vong va cham, tia lua ----------
    private void bolt(Path p, float x0, float y0, float x1, float y1, float disp, Random r, int depth, int lvl) {
        if (depth == 0) { p.lineTo(x1, y1); return; }
        float mx = (x0 + x1) / 2 + (r.nextFloat() * 2 - 1) * disp, my = (y0 + y1) / 2 + (r.nextFloat() * 2 - 1) * disp * 0.3f;
        bolt(p, x0, y0, mx, my, disp / 2, r, depth - 1, lvl);
        if (lvl < 1 && depth >= 3 && r.nextFloat() < 0.45f && branches.size() < 6) {
            Path b = new Path(); b.moveTo(mx, my);
            double ang = Math.atan2(y1 - y0, x1 - x0) + (r.nextBoolean() ? 1 : -1) * (0.5 + r.nextFloat() * 0.4);
            float L = (float) Math.hypot(x1 - x0, y1 - y0) * (0.4f + r.nextFloat() * 0.4f);
            bolt(b, mx, my, mx + (float) Math.cos(ang) * L, my + (float) Math.sin(ang) * L, disp / 2, r, depth - 1, lvl + 1);
            branches.add(b);
        }
        bolt(p, mx, my, x1, y1, disp / 2, r, depth - 1, lvl);
    }

    private boolean thunder(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 420) return false;
        float R = kh * 0.62f;
        if (t < 90) glowDot(c, cx, cy - R * 1.5f, R * 6, 40, new int[]{0xFFB9C8FF, 0x00B9C8FF}, null, (1 - t / 90f) * 0.35f, false);
        if (t < 230) {
            float a = t < 170 ? 1 : 1 - (t - 170) / 60f;
            Random r = new Random(seed * 31 + (long) (t / 40));
            float top = cy - R * 5f;
            branches.clear(); main.reset();
            float sx = cx + (r.nextFloat() * 2 - 1) * R * 0.6f;
            main.moveTo(sx, top);
            bolt(main, sx, top, cx, cy, R * 1.2f, r, 6, 0);
            for (Path b : branches) fx.glowStroke(c, b, 0xFF8F7BFF, 1.1f * d, a * 0.8f, 6 * d, 0xFFE9E4FF);
            fx.glowStroke(c, main, 0xFF7FA8FF, 2.6f * d, a, 10 * d, 0xFFFFFFFF);
        }
        if (t >= 60) {
            float k = (t - 60) / 360f, s = 0.4f + 1.2f * out3(k);
            st.setStrokeWidth(3 * d * (1 - k)); st.setColor(Fx.alpha(0xFFB9D4FF, 1 - k));
            c.drawOval(new RectF(cx - R * s, cy - R * 0.25f * s, cx + R * s, cy + R * 0.25f * s), st);
            Random r2 = new Random(seed);
            for (int i = 0; i < 14; i++) {
                double ang = -Math.PI / 2 + (r2.nextFloat() * 2 - 1) * 1.3; float v = R * (2.5f + r2.nextFloat() * 2.5f), tt = k * 0.36f;
                float x = cx + (float) Math.cos(ang) * v * tt, y = cy + (float) Math.sin(ang) * v * tt + R * 9 * tt * tt;
                st.setStrokeWidth(1.6f * d * (1 - k)); st.setColor(Fx.alpha(0xFFDDE6FF, 1 - k));
                c.drawLine(x, y, x - (float) Math.cos(ang) * R * 0.25f, y - (float) Math.sin(ang) * R * 0.25f, st);
            }
            glowDot(c, cx, cy, R * 1.2f, 41, new int[]{0x809DB4FF, 0x009DB4FF}, null, 1 - k, false);
        }
        return true;
    }

    // ---------- DAU LAU: so neon bat len, mat lua do, lua xanh ma tro ----------
    private void buildSkull() {
        float s = 1, cx = 0, cy = 0;
        Path p = new Path(); p.addCircle(cx, cy - s * 0.18f, s * 0.62f, Path.Direction.CW);
        Path jaw = new Path(); jaw.addRoundRect(new RectF(cx - s * 0.34f, cy + s * 0.12f, cx + s * 0.34f, cy + s * 0.72f), s * 0.14f, s * 0.14f, Path.Direction.CW);
        p.op(jaw, Path.Op.UNION);
        Path cut = new Path(); cut.addCircle(cx - s * 0.72f, cy + s * 0.28f, s * 0.3f, Path.Direction.CW); cut.addCircle(cx + s * 0.72f, cy + s * 0.28f, s * 0.3f, Path.Direction.CW);
        p.op(cut, Path.Op.DIFFERENCE);
        Path holes = new Path();
        for (int sx = -1; sx <= 1; sx += 2) {
            Path e = new Path(); float x0 = cx + sx * s * 0.07f, x1 = cx + sx * s * 0.45f;
            e.moveTo(x0, cy - s * 0.12f); e.lineTo(x1, cy - s * 0.3f); e.quadTo(cx + sx * s * 0.5f, cy + s * 0.02f, cx + sx * s * 0.24f, cy + s * 0.1f); e.quadTo(x0, cy + s * 0.06f, x0, cy - s * 0.12f); e.close();
            holes.op(e, Path.Op.UNION);
        }
        Path nose = new Path(); nose.moveTo(cx, cy + s * 0.12f); nose.lineTo(cx - s * 0.09f, cy + s * 0.3f); nose.lineTo(cx, cy + s * 0.27f); nose.lineTo(cx + s * 0.09f, cy + s * 0.3f); nose.close();
        holes.op(nose, Path.Op.UNION);
        for (int i = -2; i <= 2; i++) {
            Path tooth = new Path(); tooth.addRoundRect(new RectF(cx + i * s * 0.12f - s * 0.042f, cy + s * 0.42f, cx + i * s * 0.12f + s * 0.042f, cy + s * 0.64f), s * 0.02f, s * 0.02f, Path.Direction.CW);
            holes.op(tooth, Path.Op.UNION);
        }
        p.op(holes, Path.Op.DIFFERENCE);
        skullBody = p;
        skullCrack = new Path(); skullCrack.moveTo(cx + s * 0.12f, cy - s * 0.78f); skullCrack.lineTo(cx + s * 0.02f, cy - s * 0.6f); skullCrack.lineTo(cx + s * 0.14f, cy - s * 0.5f); skullCrack.lineTo(cx + s * 0.05f, cy - s * 0.36f);
    }

    private static final int[] GFLAME = {0xFFD8FFB0, 0xCC39FF6E, 0x000BAA3A}, OFLAME = {0xFFFFF6C8, 0xD9FF8A1A, 0x00FF2A00};

    private boolean skull(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 600) return false;
        float R = kh * 0.62f;
        float pop = back(clamp(t / 170f)), rise = out3(clamp(t / 600f)) * R * 0.8f, fade = 1 - clamp((t - 380) / 220f);
        float s = R * 1.25f * pop, y = cy - rise - R * 0.55f;
        if (s <= 1) return true;
        Random r = new Random(seed);
        for (int i = 0; i < 14; i++) {
            float st0 = r.nextFloat() * 200, rx = r.nextFloat() * 1.2f - 0.6f, ry = 1.2f + r.nextFloat() * 0.7f, rs = 0.25f + r.nextFloat() * 0.15f;
            float k = (t - st0) / 320f;
            if (k < 0 || k > 1) continue;
            flame(c, cx + rx * s, y + s * 0.2f - k * s * ry, s * rs * (1 - k * 0.6f), (1 - k) * fade, 60, GFLAME);
        }
        glowDot(c, cx, y, s * 1.5f, 61, new int[]{0x5939FF6E, 0x0039FF6E}, null, fade, false);
        m.setScale(s, s); m.postTranslate(cx, y);
        skullBody.transform(m, tmp);
        p.setShader(new android.graphics.LinearGradient(cx, y - s * 0.8f, cx, y + s * 0.8f, 0xFFF8FFF4, 0xFFB8C8BE, Shader.TileMode.CLAMP));
        p.setAlpha((int) (255 * fade)); c.drawPath(tmp, p); p.setShader(null); p.setAlpha(255);
        fx.glowStroke(c, tmp, 0xFF39FF8E, 1.2f * d, fade, 6 * d, 0xFFE8FFF0);
        skullCrack.transform(m, tmp2);
        st.setStrokeWidth(1.3f * d); st.setColor(Fx.alpha(0xFF1A2A20, fade)); c.drawPath(tmp2, st);
        Random re = new Random(seed + (long) (t / 50));
        for (int ex = -1; ex <= 1; ex += 2) {
            float a = fade * (0.7f + 0.3f * re.nextFloat());
            glowDot(c, cx + ex * 0.26f * s, y - s * 0.08f, s * 0.24f, 62, new int[]{0xFFFFE0A0, 0xE6FF3B1F, 0x00FF3B1F}, new float[]{0, 0.35f, 1}, a, false);
        }
        return true;
    }

    // ---------- LUA: ngon lua cong don, tan lua bay ----------
    private boolean fire(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 620) return false;
        float R = kh * 0.62f;
        Random r = new Random(seed);
        if (t < 260) glowDot(c, cx, cy, R * 1.8f, 70, new int[]{0x73FF6A00, 0x00FF6A00}, null, 1 - t / 260f, false);
        for (int i = 0; i < 26; i++) {
            float st0 = r.nextFloat() * 200, life = 300 + r.nextFloat() * 120, rx = r.nextFloat() * 1.4f - 0.7f, ry = 2.2f + r.nextFloat() * 1.2f, rs = 0.35f + r.nextFloat() * 0.25f;
            float k = (t - st0) / life;
            if (k < 0 || k > 1) continue;
            float x = cx + rx * R * (1 - k * 0.5f) + (float) Math.sin(k * 7 + i) * R * 0.1f, y = cy + R * 0.6f - out3(k) * R * ry;
            flame(c, x, y, R * rs * (1 - k * 0.75f), 1 - k, 71, OFLAME);
        }
        for (int i = 0; i < 16; i++) {
            float st0 = 60 + r.nextFloat() * 240, rx = r.nextFloat() * 1.6f - 0.8f, dx = r.nextFloat() * 2 - 1, ry = 2.6f + r.nextFloat() * 1.4f;
            float k = (t - st0) / 300f;
            if (k < 0 || k > 1) continue;
            p.setColor(Fx.alpha(0xFFFFD25A, 1 - k));
            c.drawCircle(cx + rx * R + dx * R * 0.6f * k, cy - k * R * ry, 1.8f * d * (1 - k), p);
        }
        return true;
    }

    // ---------- MA PHAP TRAN: vong phep xoay nam nghieng, sao 6 canh, hat sang ----------
    private boolean magic(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 520) return false;
        float R = kh * 0.62f;
        float sc = 0.5f + 0.75f * out3(clamp(t / 260f)), a = 1 - clamp((t - 300) / 220f);
        int C = 0xFF4FE3FF, G = 0xFFFFD35A;
        float r1 = R * 1.25f * sc, r2 = R * 1.05f * sc;
        c.save(); c.translate(cx, cy); c.scale(1, 0.55f);
        glowDot(c, 0, 0, R * 1.4f, 80, new int[]{0x594FE3FF, 0x004FE3FF}, null, a, false);
        c.rotate(t * 0.25f);
        tmp.reset(); tmp.addCircle(0, 0, r1, Path.Direction.CW); fx.glowStroke(c, tmp, C, 1.2f * d, a, 5 * d, 0xFFE0FAFF);
        tmp.reset(); tmp.addCircle(0, 0, r2, Path.Direction.CW); fx.glowStroke(c, tmp, C, 1.2f * d, a, 5 * d, 0xFFE0FAFF);
        tmp.reset();
        for (int tri = 0; tri < 2; tri++) for (int i = 0; i < 4; i++) {
            double an = tri * Math.PI / 3 + i * 2 * Math.PI / 3 - Math.PI / 2;
            float x = (float) Math.cos(an) * r2, y = (float) Math.sin(an) * r2;
            if (i == 0) tmp.moveTo(x, y); else tmp.lineTo(x, y);
        }
        fx.glowStroke(c, tmp, G, 1.0f * d, a, 4 * d, 0xFFFFF6D0);
        st.setStrokeWidth(1.2f * d); st.setColor(Fx.alpha(C, a));
        Random rn = new Random(seed);
        float g = (r1 - r2) * 0.35f, rm = (r1 + r2) / 2;
        for (int i = 0; i < 16; i++) {
            double an = i * Math.PI / 8;
            c.save(); c.translate((float) Math.cos(an) * rm, (float) Math.sin(an) * rm); c.rotate((float) Math.toDegrees(an) + 90);
            int kind = rn.nextInt(3);
            if (kind == 0) { c.drawLine(-g, 0, g, 0, st); c.drawLine(0, -g, 0, g, st); }
            else if (kind == 1) c.drawCircle(0, 0, g * 0.7f, st);
            else { c.drawLine(-g, -g, g, g, st); c.drawLine(-g, g, 0, 0, st); }
            c.restore();
        }
        c.restore();
        Random r3 = new Random(seed + 1);
        for (int i = 0; i < 12; i++) {
            float st0 = r3.nextFloat() * 250, rx = r3.nextFloat() * 2 - 1;
            float k = (t - st0) / 270f;
            if (k < 0 || k > 1) continue;
            p.setColor(Fx.alpha(i % 2 == 1 ? G : C, 1 - k));
            c.drawCircle(cx + rx * R * 1.1f, cy - k * R * 2.2f, 1.8f * d * (1 - k), p);
        }
        return true;
    }

    // ---------- GLITCH: vach nhieu RGB, khung lech mau, diem anh vo ----------
    private static final int[] GCOL = {0xFF00F0FF, 0xFFFF2BD6, 0xFFFFFFFF, 0xFF39FF8E};

    private boolean glitch(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 320) return false;
        float R = kh * 0.62f, k = t / 320f, a = 1 - k;
        Random r = new Random(seed * 7 + (long) (t / 33));
        for (int i = 0; i < 10; i++) {
            float w = R * (0.3f + r.nextFloat() * 1.3f), h = R * (0.05f + r.nextFloat() * 0.17f);
            float x = cx + (r.nextFloat() * 2.6f - 1.3f) * R, y = cy + (r.nextFloat() * 2 - 1) * R;
            add.setColor(Fx.alpha(GCOL[r.nextInt(4)], a * (0.4f + r.nextFloat() * 0.5f)));
            c.drawRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, add);
        }
        add.setColor(0xFFFFFFFF);
        float s = R * (0.9f + 0.4f * out3(k));
        for (int q = 0; q < 2; q++) {
            float off = (q == 0 ? -3 : 3) * d;
            st.setStrokeWidth(1.6f * d); st.setColor(Fx.alpha(q == 0 ? 0xFF00F0FF : 0xFFFF2BD6, a));
            c.drawRect(cx - s * 0.8f + off, cy - s, cx + s * 0.8f + off, cy + s, st);
        }
        for (int i = 0; i < 18; i++) {
            float x = cx + (r.nextFloat() * 3 - 1.5f) * R, y = cy + (r.nextFloat() * 2.4f - 1.2f) * R, z = (2 + r.nextFloat() * 3) * d;
            p.setColor(Fx.alpha(GCOL[r.nextInt(2) == 0 ? 0 : (r.nextBoolean() ? 1 : 3)], a));
            c.drawRect(x, y, x + z, y + z, p);
        }
        return true;
    }
}
