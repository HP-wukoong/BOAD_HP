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
    static final int THUNDER = 4, SKULL = 5, FIRE = 6, MAGIC = 7, GLITCH = 8, SHURIKEN = 10, BLOOD = 11, MANJI = 12, BUDDHA = 13;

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
            case SHURIKEN: return shuriken(c, cx, cy, kh, t, seed);
            case BLOOD: return blood(c, cx, cy, kh, t, seed);
            case MANJI: return manji(c, cx, cy, kh, t, seed);
            case BUDDHA: return buddha(c, cx, cy, kh, t, seed);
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

    // ---------- PHI TIEU: nhat chem chu X, 3 phi tieu thep xoay bay ra co bong mo, tia lua ----------
    private Path shuri;
    private Path shurikenPath() {
        if (shuri != null) return shuri;
        Path p = new Path(); float s = 1;
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            float tx = (float) Math.cos(a) * s, ty = (float) Math.sin(a) * s;
            float lx = (float) Math.cos(a - Math.PI / 4) * s * 0.28f, ly = (float) Math.sin(a - Math.PI / 4) * s * 0.28f;
            float rx = (float) Math.cos(a + Math.PI / 4) * s * 0.28f, ry = (float) Math.sin(a + Math.PI / 4) * s * 0.28f;
            if (i == 0) p.moveTo(lx, ly); else p.lineTo(lx, ly);
            p.quadTo(tx * 0.55f + lx * 0.2f, ty * 0.55f + ly * 0.2f, tx, ty);
            p.lineTo(rx, ry);
        }
        p.close();
        Path h = new Path(); h.addCircle(0, 0, 0.12f, Path.Direction.CW);
        p.op(h, Path.Op.DIFFERENCE);
        return shuri = p;
    }
    private final Paint steel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader steelSh;

    private boolean shuriken(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 520) return false;
        float R = kh * 0.62f;
        Random r = new Random(seed);
        if (t < 160) {
            float k = t / 160f, L = R * 1.3f * out3(Math.min(1, k * 2.5f));
            for (int sg = -1; sg <= 1; sg += 2) {
                tmp.reset(); tmp.moveTo(cx - L, cy - sg * L * 0.6f); tmp.lineTo(cx + L, cy + sg * L * 0.6f);
                fx.glowStroke(c, tmp, 0xFFBFE8FF, 2 * d * (1 - k), 1 - k, 5 * d, 0xFFFFFFFF);
            }
        }
        if (steelSh == null) steelSh = new android.graphics.LinearGradient(-1, -1, 1, 1, new int[]{0xFFF4F8FF, 0xFF7C8796, 0xFFD8DEE8}, null, Shader.TileMode.CLAMP);
        Path base = shurikenPath();
        float S = R * 0.42f, fade = 1 - clamp((t - 300) / 220f);
        for (int i = 0; i < 3; i++) {
            double ang = -Math.PI / 2 + (i - 1) * 0.75 + (r.nextFloat() - 0.5f) * 0.3;
            float v = R * (5.5f + r.nextFloat() * 1.5f), spin = (r.nextBoolean() ? 1 : -1) * (20 + r.nextFloat() * 8);
            for (int g = 4; g >= 0; g--) {
                float tg = t - g * 14;
                if (tg < 0) continue;
                float tt = tg / 1000f;
                float x = cx + (float) Math.cos(ang) * v * tt, y = cy + (float) Math.sin(ang) * v * tt + R * 6 * tt * tt;
                float a = fade * (g == 0 ? 1 : 0.18f * (5 - g) / 5f);
                c.save(); c.translate(x, y); c.rotate((float) Math.toDegrees(spin * tt)); c.scale(S, S);
                steel.setShader(steelSh); steel.setStyle(Paint.Style.FILL); steel.setAlpha((int) (255 * a)); c.drawPath(base, steel); steel.setShader(null);
                if (g == 0) {
                    steel.setStyle(Paint.Style.STROKE); steel.setStrokeWidth(d / S); steel.setColor(Fx.alpha(0xFF2A3040, a)); c.drawPath(base, steel);
                    steel.setStyle(Paint.Style.FILL); steel.setColor(Fx.alpha(0xFFFF3B3B, a)); c.drawCircle(0.3f, 0, 1.2f * d / S, steel);
                }
                c.restore();
            }
        }
        if (t < 220) {
            float k = t / 220f;
            st.setStrokeWidth(1.4f * d); st.setColor(Fx.alpha(0xFFFFE29A, 1 - k));
            for (int i = 0; i < 8; i++) {
                double a = r.nextFloat() * 6.283; float L = R * (0.4f + out3(k));
                c.drawLine(cx + (float) Math.cos(a) * L * 0.6f, cy + (float) Math.sin(a) * L * 0.6f, cx + (float) Math.cos(a) * L, cy + (float) Math.sin(a) * L, st);
            }
        }
        return true;
    }

    // ---------- SUONG MAU: lop suong do lan rong, giot mau ban len roi roi, vet loang ----------
    private static final int[] MIST = {0xFFB3001B, 0x806E0010, 0x006E0010}, DROP = {0xFFFF4D5E, 0xFFC0001A, 0xFF5A000C};

    private boolean blood(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 640) return false;
        float R = kh * 0.62f, k = clamp(t / 640f);
        Random r = new Random(seed);
        for (int i = 0; i < 9; i++) {
            double a = r.nextFloat() * 6.283; float dist = R * (0.2f + r.nextFloat() * 0.8f), rr = R * (0.6f + r.nextFloat() * 0.4f) * (0.6f + 0.8f * out3(k));
            float x = cx + (float) Math.cos(a) * dist * (0.5f + out3(k)), y = cy + (float) Math.sin(a) * dist * (0.5f + out3(k)) * 0.7f - k * R * 0.3f;
            glowDot(c, x, y, rr, 110, MIST, null, 0.65f * (1 - k) * Math.min(1, t / 60f), false);
        }
        if (t < 400) glowDot(c, cx, cy, R * 0.9f, 111, new int[]{0x8CFF2A3D, 0x00FF2A3D}, null, 1 - t / 400f, false);
        float kd = clamp(t / 560f);
        if (kd < 1) {
            float tt = t / 1000f;
            for (int i = 0; i < 18; i++) {
                double a = -Math.PI / 2 + (r.nextFloat() * 2 - 1) * 1.9; float v = R * (3 + r.nextFloat() * 4), sz = R * (0.05f + r.nextFloat() * 0.09f);
                float vx = (float) Math.cos(a) * v, vy0 = (float) Math.sin(a) * v;
                float x = cx + vx * tt, y = cy + vy0 * tt + R * 16 * tt * tt, vy = vy0 + R * 32 * tt;
                float sp = (float) Math.hypot(vx, vy) / (R * 6);
                c.save(); c.translate(x, y); c.rotate((float) Math.toDegrees(Math.atan2(vy, vx)));
                p.setShader(grad(112, DROP, null)); p.setAlpha((int) (255 * (1 - kd)));
                c.scale(sz, sz);
                c.drawOval(new RectF(-(1 + sp), -1, 1, 1), p);
                p.setShader(null); p.setAlpha(255);
                c.restore();
            }
        }
        return true;
    }

    // ---------- CHU VAN (Nhu Lai Than Chuong): 卍 vang tu lon thu lai, hao quang tia xoay, vong phat sang, hat vang ----------
    private final Path manjiP = new Path();

    private boolean manji(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 700) return false;
        float R = kh * 0.62f;
        float sc = 1.9f - 0.9f * out3(clamp(t / 220f)), a = Math.min(1, t / 80f) * (1 - clamp((t - 480) / 220f)), rot = t * 0.12f;
        c.save(); c.translate(cx, cy); c.rotate(-rot * 0.5f);
        for (int i = 0; i < 24; i++) {
            double an = i * Math.PI / 12; float L = R * (1.5f + 0.35f * (i % 2)) * sc, w = 0.09f;
            p.setShader(new android.graphics.LinearGradient(0, 0, (float) Math.cos(an) * L, (float) Math.sin(an) * L, Fx.alpha(0xFFFFE08A, 0.55f * a), 0x00FFB300, Shader.TileMode.CLAMP));
            tmp.reset(); tmp.moveTo(0, 0); tmp.lineTo((float) Math.cos(an - w) * L, (float) Math.sin(an - w) * L); tmp.lineTo((float) Math.cos(an + w) * L, (float) Math.sin(an + w) * L); tmp.close();
            c.drawPath(tmp, p);
        }
        p.setShader(null);
        c.restore();
        float k = clamp((t - 60) / 500f);
        if (k > 0) { tmp.reset(); tmp.addCircle(cx, cy, R * (0.9f + out3(k)), Path.Direction.CW); fx.glowStroke(c, tmp, 0xFFFFC233, 1.6f * d, (1 - k) * a, 6 * d, 0xFFFFF4C8); }
        glowDot(c, cx, cy, R * 1.3f * sc, 120, new int[]{0x80FFD45A, 0x00FFD45A}, null, a, false);
        float L = R * 0.62f * sc;
        manjiP.reset();
        for (int q = 0; q < 4; q++) {   // 卍: moi canh di ra roi be nguoc chieu kim dong ho
            double th = q * Math.PI / 2; float co = (float) Math.cos(th), si = (float) Math.sin(th);
            manjiP.moveTo(cx, cy);
            manjiP.lineTo(cx - (-L) * si, cy + (-L) * co);
            manjiP.lineTo(cx + (-L) * co - (-L) * si, cy + (-L) * si + (-L) * co);
        }
        fx.glowStroke(c, manjiP, 0xFFFFB300, L * 0.32f, a, 8 * d, 0xFFFFF0B0);
        st.setStrokeWidth(L * 0.26f); st.setStrokeCap(Paint.Cap.SQUARE); st.setStrokeJoin(Paint.Join.MITER);
        st.setShader(new android.graphics.LinearGradient(cx - L, cy - L, cx + L, cy + L, new int[]{Fx.alpha(0xFFFFF6C8, a), Fx.alpha(0xFFFFC233, a), Fx.alpha(0xFFE08A00, a)}, null, Shader.TileMode.CLAMP));
        c.drawPath(manjiP, st);
        st.setShader(null); st.setStrokeCap(Paint.Cap.ROUND); st.setStrokeJoin(Paint.Join.ROUND);
        Random r = new Random(seed);
        for (int i = 0; i < 14; i++) {
            double an = r.nextFloat() * 6.283; float st0 = r.nextFloat() * 250, kk = (t - st0) / 400f;
            if (kk < 0 || kk > 1) continue;
            float dd = R * (0.6f + 1.6f * out3(kk));
            p.setColor(Fx.alpha(0xFFFFE08A, 1 - kk));
            c.drawCircle(cx + (float) Math.cos(an) * dd, cy + (float) Math.sin(an) * dd - kk * R * 0.4f, 1.8f * d * (1 - kk), p);
        }
        return true;
    }

    // ---------- PHAT TO NHU LAI VANG KIM: tuong ngoi thien tren toa sen, hao quang tia xoay, cot sang, hat vang ----------
    private Path bBody, bDetail;
    private final Path bTmp = new Path(), bLotus = new Path();

    private static Path U(Path a, Path b) { a.op(b, Path.Op.UNION); return a; }

    private void buildBuddha() {
        Path p = new Path(); p.addCircle(0, -0.56f, 0.165f, Path.Direction.CW);              // dau
        Path q = new Path(); q.addCircle(0, -0.745f, 0.075f, Path.Direction.CW); U(p, q);   // nhuc ke
        for (int sg = -1; sg <= 1; sg += 2) {                                               // tai dai
            q = new Path(); q.addRoundRect(new RectF(sg * 0.2f - 0.045f, -0.6f, sg * 0.2f + 0.045f, -0.43f), 0.04f, 0.04f, Path.Direction.CW); U(p, q);
        }
        q = new Path(); q.addRect(-0.07f, -0.43f, 0.07f, -0.33f, Path.Direction.CW); U(p, q);   // co
        Path body = new Path();                                                              // vai, than, ca sa
        body.moveTo(-0.08f, -0.36f); body.cubicTo(-0.3f, -0.36f, -0.44f, -0.3f, -0.46f, -0.12f);
        body.cubicTo(-0.5f, 0.05f, -0.47f, 0.16f, -0.42f, 0.22f); body.lineTo(0.42f, 0.22f);
        body.cubicTo(0.47f, 0.16f, 0.5f, 0.05f, 0.46f, -0.12f); body.cubicTo(0.44f, -0.3f, 0.3f, -0.36f, 0.08f, -0.36f); body.close();
        U(p, body);
        q = new Path(); q.addOval(new RectF(-0.66f, 0.08f, 0.66f, 0.42f), Path.Direction.CW); U(p, q);   // chan xep bang
        bBody = p;
        Path d0 = new Path();
        d0.moveTo(-0.3f, -0.3f); d0.quadTo(0.05f, -0.1f, 0.12f, 0.2f);       // nep ca sa
        d0.moveTo(-0.22f, 0.18f); d0.quadTo(0, 0.08f, 0.22f, 0.18f);         // an thien dinh
        d0.moveTo(-0.08f, -0.53f); d0.quadTo(-0.05f, -0.51f, -0.02f, -0.53f); // mat nham
        d0.moveTo(0.02f, -0.53f); d0.quadTo(0.05f, -0.51f, 0.08f, -0.53f);
        bDetail = d0;
    }

    private void lotus(Path out, float k) {
        out.reset();
        int n = 9;
        for (int i = 0; i < n; i++) {
            float u = (i - (n - 1) / 2f) / ((n - 1) / 2f), x = u * 0.72f, w = 0.17f * (1 - Math.abs(u) * 0.25f), h = 0.3f * (1 - Math.abs(u) * 0.35f) * k;
            Path q = new Path(); q.moveTo(x - w, 0.62f); q.quadTo(x - w * 0.9f, 0.62f - h * 0.6f, x, 0.62f - h); q.quadTo(x + w * 0.9f, 0.62f - h * 0.6f, x + w, 0.62f); q.close();
            U(out, q);
        }
        Path b = new Path(); b.addRoundRect(new RectF(-0.8f, 0.58f, 0.8f, 0.7f), 0.06f, 0.06f, Path.Direction.CW); U(out, b);
    }

    private final Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean buddha(Canvas c, float cx, float cy, float kh, float t, long seed) {
        if (t > 900) return false;
        if (bBody == null) buildBuddha();
        float R = kh * 0.62f;
        float pop = back(clamp(t / 260f)), fade = 1 - clamp((t - 620) / 280f), ap = Math.min(1, t / 120f) * fade;
        float S = R * 1.55f * pop;
        float ox = cx, oy = cy - R * 0.2f - 0.62f * S - R * 0.5f * out3(clamp(t / 900f));
        if (S < 1) return true;
        // cot sang
        bp.setShader(new android.graphics.LinearGradient(cx, cy, cx, oy - S * 1.4f, new int[]{0x00FFE9A8, Fx.alpha(0xFFFFD45A, 0.35f * ap), 0x00FFD45A}, new float[]{0, 0.3f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(cx - S * 0.5f, oy - S * 1.4f, cx + S * 0.5f, cy, bp);
        // hao quang tia xoay
        float hy = oy - 0.56f * S;
        c.save(); c.translate(ox, hy); c.rotate(t * 0.06f);
        for (int i = 0; i < 32; i++) {
            double an = i * Math.PI / 16; float L = S * (0.95f + 0.25f * (i % 2)), w = 0.045f;
            bp.setShader(new android.graphics.LinearGradient(0, 0, (float) Math.cos(an) * L, (float) Math.sin(an) * L, Fx.alpha(0xFFFFF0B0, 0.5f * ap), 0x00FFB300, Shader.TileMode.CLAMP));
            bTmp.reset(); bTmp.moveTo(0, 0); bTmp.lineTo((float) Math.cos(an - w) * L, (float) Math.sin(an - w) * L); bTmp.lineTo((float) Math.cos(an + w) * L, (float) Math.sin(an + w) * L); bTmp.close();
            c.drawPath(bTmp, bp);
        }
        bp.setShader(null);
        c.restore();
        bTmp.reset(); bTmp.addCircle(ox, hy, 0.36f * S, Path.Direction.CW); fx.glowStroke(c, bTmp, 0xFFFFC233, 2.2f * d, ap, 8 * d, 0xFFFFF6D0);
        bTmp.reset(); bTmp.addOval(new RectF(ox - 0.78f * S, oy - 0.98f * S, ox + 0.78f * S, oy + 0.5f * S), Path.Direction.CW); fx.glowStroke(c, bTmp, 0xFFFFB300, 1.4f * d, ap * 0.8f, 6 * d, 0xFFFFE9A8);
        glowDot(c, ox, oy - 0.3f * S, S * 1.1f, 130, new int[]{0x8CFFD45A, 0x00FFD45A}, null, ap, false);
        m.setScale(S, S); m.postTranslate(ox, oy);
        // toa sen
        lotus(bLotus, out3(clamp((t - 80) / 300f)));
        bLotus.transform(m);
        fx.glowStroke(c, bLotus, 0xFFFF9E1A, 1.2f * d, ap, 6 * d, 0xFFFFE08A);
        bp.setShader(new android.graphics.LinearGradient(ox, oy + 0.3f * S, ox, oy + 0.7f * S, Fx.alpha(0xFFFFD27A, ap), Fx.alpha(0xFFE0700A, ap), Shader.TileMode.CLAMP));
        c.drawPath(bLotus, bp);
        // than Phat vang kim
        bBody.transform(m, bTmp);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            bp.setShader(null); bp.setColor(Fx.alpha(0xFFFFC233, 0.7f * ap));
            bp.setMaskFilter(new android.graphics.BlurMaskFilter(6 * d, android.graphics.BlurMaskFilter.Blur.NORMAL));
            c.drawPath(bTmp, bp); bp.setMaskFilter(null);
        }
        bp.setShader(new android.graphics.LinearGradient(ox, oy - 0.85f * S, ox, oy + 0.7f * S, new int[]{Fx.alpha(0xFFFFF6CC, ap), Fx.alpha(0xFFFFC433, ap), Fx.alpha(0xFFC77A00, ap)}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(bTmp, bp); bp.setShader(null);
        bDetail.transform(m, bTmp);
        st.setStrokeWidth(0.022f * S); st.setColor(Fx.alpha(0xFF9A5A00, 0.8f * ap)); c.drawPath(bTmp, st);
        // hat vang bay len
        Random r = new Random(seed);
        for (int i = 0; i < 22; i++) {
            float st0 = r.nextFloat() * 400, rx = r.nextFloat() * 2 - 1, ry = 1 + r.nextFloat(), rs = r.nextFloat();
            float kk = (t - st0) / 450f;
            if (kk < 0 || kk > 1) continue;
            p.setColor(Fx.alpha(0xFFFFE9A0, 1 - kk));
            c.drawCircle(ox + rx * S * 0.9f, oy + 0.6f * S - kk * S * ry, (1.2f + rs * 1.4f) * d * (1 - kk), p);
        }
        return true;
    }
}
