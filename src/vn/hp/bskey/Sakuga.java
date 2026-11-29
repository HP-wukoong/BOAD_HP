package vn.hp.bskey;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;

/**
 * Hieu ung "sakuga" (anime) chuyen tu thu vien sakuga-vfx (MIT, Justin Finkelman):
 * may khoi, vu no gai, manh pha le, vong khoi, bot nuoc, vet gach, lap lanh va chu tuong thanh (ドン, カチッ, ポン...).
 * Moi hieu ung la mot "hat" ve bang Canvas; draw() tra ve true khi con hat dang chay.
 */
final class Sakuga {
    // bang mau goc cua sakuga-vfx
    static int FILL = 0xFFFFFFFF, SHADE = 0xFFB8B3FF, LINE = 0xFF5A4FD8, ACCENT = 0xFFFF5FA8, INK = 0xFF1D1A4A;

    interface Draw { void draw(Canvas c, float k, float t); }

    private static final class P { float life, t0; Draw d; }

    static final class Spring {
        float x, v, to, k, damp;
        Spring(float x, float k, float d) { this.x = x; this.to = x; this.k = k; this.damp = d; }
        float step(float dt) {
            if (!(dt > 0)) return x;
            int n = (int) Math.ceil(dt / 0.008f); float h = dt / n;
            while (n-- > 0) { v += (-k * (x - to) - damp * v) * h; x += v * h; }
            return x;
        }
    }

    private final ArrayList<P> live = new ArrayList<P>();
    private final Random rnd = new Random();
    private final float d;
    private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG), ps = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static HashMap<String, Object[]> words;   // ten -> {w, h, Path}

    Sakuga(Context c, float density) {
        d = density;
        ps.setStyle(Paint.Style.STROKE); ps.setStrokeJoin(Paint.Join.ROUND); ps.setStrokeCap(Paint.Cap.ROUND);
        loadWords(c);
    }

    static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    static float out(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }
    static float inn(float t) { return t * t * t; }
    static float back(float t) { float u = t - 1; return 1 + 2.70158f * u * u * u + 1.70158f * u * u; }
    private float r(float a, float b) { return a + rnd.nextFloat() * (b - a); }
    private static float now() { return SystemClock.uptimeMillis() / 1000f; }

    private void add(float life, Draw dr) {
        P p = new P(); p.life = life; p.t0 = now(); p.d = dr;
        if (live.size() > 160) live.remove(0);
        live.add(p);
    }

    boolean active() { return !live.isEmpty(); }
    void clear() { live.clear(); }

    boolean draw(Canvas c) {
        float n = now();
        for (int i = 0; i < live.size(); i++) {
            P p = live.get(i);
            float t = n - p.t0;
            if (t >= p.life) { live.remove(i--); continue; }
            int sc = c.save();
            p.d.draw(c, t / p.life, t);
            c.restoreToCount(sc);
        }
        return !live.isEmpty();
    }

    // ---------- ve co ban ----------
    /** khoi tron: vien dam, mau bong, mat sang lech len trai */
    private void blob(Canvas c, float[][] cs, float lw, boolean arcs, float lx, float deep) {
        Path u = new Path();
        for (float[] q : cs) if (q[2] > 0.3f) u.addCircle(q[0], q[1], q[2], Path.Direction.CW);
        ps.setStrokeWidth(lw * 2 * d); ps.setColor(LINE); c.drawPath(u, ps);
        c.save(); c.clipPath(u);
        pf.setColor(SHADE); c.drawPaint(pf);
        float r0 = cs.length > 0 ? cs[0][2] : 8 * d;
        c.save(); c.translate(lx * r0 * 0.2f * deep, -r0 * 0.26f * deep); pf.setColor(FILL); c.drawPath(u, pf); c.restore();
        if (arcs) {
            ps.setStrokeWidth(lw * 0.75f * d); ps.setColor(LINE);
            for (float[] q : cs) if (q[2] > 3 * d) c.drawArc(new RectF(q[0] - q[2], q[1] - q[2], q[0] + q[2], q[1] + q[2]), (float) Math.toDegrees(-2.7), (float) Math.toDegrees(2.2), false, ps);
        }
        c.restore();
    }

    private void shape(Canvas c, Path p, float lw, float off, int fill) {
        ps.setStrokeWidth(lw * 2 * d); ps.setColor(LINE); c.drawPath(p, ps);
        c.save(); c.clipPath(p); pf.setColor(SHADE); c.drawPaint(pf);
        c.translate(-off * 0.7f, -off); pf.setColor(fill); c.drawPath(p, pf); c.restore();
    }

    // ---------- hieu ung ----------
    /** may khoi phong ra roi tan */
    void puff(final float x, final float y, int n, float size, final float vx, final float vy, final float life) {
        final float S = size * d;
        final float[][] lobes = new float[n + 1][5];
        lobes[0] = new float[]{0, 0, S, 0, 1};
        for (int i = 1; i <= n; i++) lobes[i] = new float[]{(i / (float) n) * 6.283f + r(0, 0.6f), r(0.25f, 0.9f) * S, r(0.55f, 1f) * S, r(0, 6.283f), r(0.6f, 1.3f)};
        add(life, new Draw() { public void draw(Canvas c, float k, float t) {
            float grow = back(clamp(t / 0.22f)), die = 1 - inn(clamp((k - 0.55f) / 0.45f));
            float px = x + vx * d * out(k) * life, py = y + vy * d * out(k) * life;
            float[][] cs = new float[lobes.length][3];
            for (int i = 0; i < lobes.length; i++) {
                float[] l = lobes[i];
                float a = l[0] + t * 0.9f * l[4], dd = l[1] * (0.5f + out(k) * 0.9f);
                cs[i][0] = px + (float) Math.cos(a) * dd; cs[i][1] = py + (float) Math.sin(a) * dd - out(k) * 5 * d * l[4];
                cs[i][2] = l[2] * grow * die * (1 + (float) Math.sin(t * 9 + l[3]) * 0.05f);
            }
            blob(c, cs, 1.5f, S > 6.5f * d, 0.5f, 1.5f);
        }});
    }

    /** vu no: kim hong, sao bong, sao trang; mui nhon mong dan roi bien mat */
    void burst(final float x, final float y, float radius, int spikes, float life) {
        final float R0 = radius * d;
        final float[] j = new float[spikes * 2];
        for (int i = 0; i < j.length; i++) j[i] = i % 2 == 1 ? r(0.34f, 0.5f) : r(0.75f, 1.15f);
        final float rot = r(0, 6.283f);
        final float[][] pins = new float[8][3];
        for (int i = 0; i < 8; i++) pins[i] = new float[]{i / 8f * 6.283f + r(0, 0.5f), r(1.25f, 1.75f), r(0.03f, 0.055f)};
        add(life, new Draw() {
            Path star(float R, float turn, float inner) {
                Path p = new Path();
                for (int i = 0; i < j.length; i++) {
                    double a = rot + turn + (i / (double) j.length) * 6.283;
                    float rr = R * (i % 2 == 1 ? j[i] * inner : j[i]);
                    float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
                    if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
                }
                p.close(); return p;
            }
            public void draw(Canvas c, float k, float t) {
                float R = R0 * out(clamp(k / 0.3f)), hollow = 1 + inn(clamp((k - 0.35f) / 0.65f)) * 1.3f, r0 = R * 0.6f * Math.min(1.9f, hollow);
                Path pin = new Path();
                for (float[] n : pins) {
                    float l = R * n[1]; if (l <= r0) continue;
                    pin.moveTo(x + (float) Math.cos(n[0] - n[2]) * r0, y + (float) Math.sin(n[0] - n[2]) * r0);
                    pin.lineTo(x + (float) Math.cos(n[0]) * l, y + (float) Math.sin(n[0]) * l);
                    pin.lineTo(x + (float) Math.cos(n[0] + n[2]) * r0, y + (float) Math.sin(n[0] + n[2]) * r0); pin.close();
                }
                pf.setColor(ACCENT); c.drawPath(pin, pf);
                Path big = star(R * 1.16f, 0.19f, hollow);
                pf.setColor(SHADE); c.drawPath(big, pf);
                ps.setColor(LINE); ps.setStrokeWidth(1.2f * d); c.drawPath(big, ps);
                shape(c, star(R * 0.84f, 0, hollow), 1.4f, 3 * d, FILL);
            }
        });
    }

    /** manh pha le bay va roi */
    void shards(final float x, final float y, int n, float speed, float size, float life, final float dir, float arc) {
        for (int i = 0; i < n; i++) {
            final float a = dir + r(-arc, arc) / 2, v = speed * d * r(0.5f, 1.15f), s = size * d * r(0.6f, 1.4f), spin = r(-7, 7);
            final float[][] pts = {{-1.4f, 0.1f}, {-0.6f, -0.7f}, {1.2f, -0.45f}, {1.5f, 0.15f}, {0.4f, 0.75f}};
            for (float[] q : pts) { q[0] *= r(0.8f, 1.2f); q[1] *= r(0.8f, 1.2f); }
            add(life * r(0.7f, 1f), new Draw() { public void draw(Canvas c, float k, float t) {
                float px = x + (float) Math.cos(a) * v * t, py = y + (float) Math.sin(a) * v * t + 420 * d * t * t, sc = s * (1 - inn(clamp((k - 0.6f) / 0.4f)));
                c.translate(px, py); c.rotate((float) Math.toDegrees(spin * t + a));
                Path p = new Path();
                for (int q = 0; q < pts.length; q++) { if (q == 0) p.moveTo(pts[q][0] * sc, pts[q][1] * sc); else p.lineTo(pts[q][0] * sc, pts[q][1] * sc); }
                p.close(); shape(c, p, 1.1f, sc * 0.45f, FILL);
                if (sc > 2.5f * d) { ps.setColor(LINE); ps.setStrokeWidth(0.9f * d); c.drawLine(pts[1][0] * sc, pts[1][1] * sc, pts[4][0] * sc, pts[4][1] * sc, ps); }
            }});
        }
    }

    /** vong khoi elip */
    void ring(final float x, final float y, float rx, float ry, float life, final float w) {
        final float RX = rx * d, RY = ry * d;
        add(life, new Draw() { public void draw(Canvas c, float k, float t) {
            float s = out(k), lw = w * d * (1 - k);
            RectF o = new RectF(x - RX * (0.3f + s), y - RY * (0.3f + s), x + RX * (0.3f + s), y + RY * (0.3f + s));
            ps.setColor(LINE); ps.setStrokeWidth(lw + 2.4f * d); c.drawOval(o, ps);
            if (lw > 0.3f) { ps.setColor(FILL); ps.setStrokeWidth(lw); c.drawOval(o, ps); }
        }});
    }

    /** vuong mien nuoc ban len + giot nuoc */
    void splash(final float x, final float y, float w, float h, final float life) {
        final float W = w * d, H = h * d;
        final int n = 7;
        final float[][] ts = new float[n][4];
        for (int i = 0; i < n; i++) { float u = i / (float) (n - 1) - 0.5f; ts[i] = new float[]{u, H * r(0.55f, 1.1f) * (1 - Math.abs(u) * 0.7f), r(-0.4f, 0.4f), r(0, 0.14f)}; }
        add(life, new Draw() { public void draw(Canvas c, float k, float t) {
            Path p = new Path(); p.moveTo(x - W * 0.62f, y);
            ArrayList<float[]> tips = new ArrayList<float[]>();
            for (float[] s : ts) {
                float kk = clamp((k - s[3]) / 0.8f), up = (float) Math.sin(kk * Math.PI) * s[1] * (1 - kk * 0.25f), bx = x + s[0] * W, half = W / n * 0.62f, tx = bx + (s[0] * 1.6f + s[2]) * up * 0.5f;
                tips.add(new float[]{tx, y - up, up});
                p.quadTo(bx - half, y - up * 0.25f, tx, y - up); p.quadTo(bx + half * 0.5f, y - up * 0.3f, bx + half, y);
            }
            p.lineTo(x + W * 0.62f, y); p.close();
            ps.setColor(LINE); ps.setStrokeWidth(2.8f * d); c.drawPath(p, ps);
            pf.setColor(SHADE); c.drawPath(p, pf);
            c.save(); c.clipPath(p); pf.setColor(FILL);
            for (float[] q : tips) if (q[2] > 4 * d) c.drawOval(new RectF(q[0] - q[2] * 0.2f - 1.4f * d, q[1] + q[2] * 0.2f - q[2] * 0.34f, q[0] + q[2] * 0.2f + 1.4f * d, q[1] + q[2] * 0.2f + q[2] * 0.34f), pf);
            c.restore();
        }});
        for (int i = 0; i < 7; i++) {
            final float a = (float) (-Math.PI / 2) + r(-1.1f, 1.1f), v = r(100, 210) * d, r0 = r(2, 4) * d;
            add(life * r(0.8f, 1.15f), new Draw() { public void draw(Canvas c, float k, float t) {
                float px = x + (float) Math.cos(a) * v * t, py = y - 6 * d + (float) Math.sin(a) * v * t + 520 * d * t * t, rr = r0 * (1 - inn(clamp((k - 0.6f) / 0.4f)));
                if (rr <= 0.5f) return;
                c.drawCircle(px, py, rr, pfFill(FILL)); ps.setColor(LINE); ps.setStrokeWidth(1 * d); c.drawCircle(px, py, rr, ps);
            }});
        }
    }

    private Paint pfFill(int col) { pf.setColor(col); return pf; }

    /** nem nhon nho bay ra tu mot diem */
    void ticks(final float x, final float y, final int n, float rr, float len, final float dir, float life, final float fan) {
        final float R = rr * d, L = len * d;
        add(life, new Draw() { public void draw(Canvas c, float k, float t) {
            float a = out(clamp(k / 0.5f)), b = inn(clamp((k - 0.4f) / 0.6f));
            Path p = new Path();
            for (int i = 0; i < n; i++) {
                float an = dir + (i - (n - 1) / 2f) * fan, r0 = R + L * b * 1.25f, r1 = R + L * a * 1.25f, hw = 0.07f + 2.2f * d / (r1 + 8 * d);
                if (r1 - r0 < 0.6f) continue;
                p.moveTo(x + (float) Math.cos(an) * r0, y + (float) Math.sin(an) * r0);
                p.lineTo(x + (float) Math.cos(an - hw) * r1, y + (float) Math.sin(an - hw) * r1);
                p.lineTo(x + (float) Math.cos(an + hw) * r1, y + (float) Math.sin(an + hw) * r1); p.close();
            }
            pf.setColor(ACCENT); c.drawPath(p, pf);
        }});
    }

    /** lap lanh 4 canh */
    void kira(final float x, final float y, float rr, float life) {
        final float R = rr * d;
        add(life, new Draw() { public void draw(Canvas c, float k, float t) {
            float s = R * (float) Math.pow(Math.sin(k * Math.PI), 0.6), q = s * 0.16f;
            c.translate(x, y); c.rotate((float) Math.toDegrees(Math.sin(t * 3) * 0.2));
            Path p = new Path(); p.moveTo(0, -s); p.quadTo(q, -q, s * 0.7f, 0); p.quadTo(q, q, 0, s); p.quadTo(-q, q, -s * 0.7f, 0); p.quadTo(-q, -q, 0, -s);
            pf.setColor(FILL); c.drawPath(p, pf); ps.setColor(ACCENT); ps.setStrokeWidth(2 * d); c.drawPath(p, ps);
        }});
    }

    /** chu tuong thanh: roi xuong hoi to roi rung nhe */
    void word(String name, final float x, final float y, float size, final float rot, float life, final int fill, final int edge) {
        final Object[] w = words == null ? null : words.get(name);
        if (w == null) return;
        final float k0 = size * d / (Float) w[0];
        final Spring s = new Spring(0.2f, 520, 17); s.to = 1;
        final float[] last = {0};
        final Path path = (Path) w[2];
        final float ww = (Float) w[0], hh = (Float) w[1];
        add(life, new Draw() { public void draw(Canvas c, float k, float t) {
            float sc = s.step(t - last[0]) * (1 - inn(clamp((k - 0.86f) / 0.14f))) * k0; last[0] = t;
            c.translate(x + (float) Math.sin(t * 31) * 0.8f * d, y + (float) Math.cos(t * 27) * 0.8f * d);
            c.rotate((float) Math.toDegrees(rot + Math.sin(t * 6) * 0.03));
            c.scale(sc, sc); c.translate(-ww / 2, -hh / 2);
            ps.setColor(edge); ps.setStrokeWidth(ww * 0.07f); c.drawPath(path, ps);
            pf.setColor(edge); c.drawPath(path, pf);
            pf.setColor(fill); c.drawPath(path, pf);
        }});
    }

    // ---------- to hop dung san ----------
    /** nhan nut: vu no + 4 cum may + chu ドン */
    void impact(float x, float y, float w, float h, boolean withWord) {
        burst(x, y, Math.max(26, Math.min(60, h / d * 0.9f)), 13, 0.34f);
        shards(x, y, 6, 190, 4.5f, 0.75f, (float) (-Math.PI / 2), (float) Math.PI);
        float ox = w * 0.45f, oy = h * 0.35f;
        puff(x - ox, y - oy, 4, 9, -22, -14, 0.8f); puff(x + ox, y - oy, 4, 9, 22, -14, 0.8f);
        puff(x - ox, y + oy, 4, 8, -26, 6, 0.75f); puff(x + ox, y + oy, 4, 8, 26, 6, 0.75f);
        if (withWord) word("don", x + w * 0.25f, y - h * 0.9f, 74, -0.14f, 0.95f, FILL, INK);
    }

    /** go phim kieu anime (nho, khong chu) */
    void keyHit(float x, float y, float kh) {
        burst(x, y, Math.max(18, kh / d * 0.55f), 11, 0.3f);
        ticks(x, y, 3, kh / d * 0.35f, 9, (float) (-Math.PI / 2 - 0.5), 0.4f, 0.42f);
        puff(x + r(-8, 8) * d, y + kh * 0.25f, 3, 6, r(-20, 20), -16, 0.6f);
        if (rnd.nextFloat() < 0.35f) shards(x, y, 3, 150, 3.5f, 0.6f, (float) (-Math.PI / 2), 2.2f);
    }

    // ---------- doc chu tu sakuga_words.json ----------
    private static synchronized void loadWords(Context c) {
        if (words != null) return;
        words = new HashMap<String, Object[]>();
        try {
            byte[] b = StickerStore.readAll(c.getAssets().open("sakuga_words.json"));
            JSONObject o = new JSONObject(new String(b, "UTF-8"));
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONArray a = o.getJSONArray(k);
                words.put(k, new Object[]{(float) a.getDouble(0), (float) a.getDouble(1), parsePath(a.getString(2))});
            }
        } catch (Throwable ignored) { }
    }

    /** bo doc duong SVG toi gian: M L C Q Z (tuyet doi) */
    static Path parsePath(String s) {
        Path p = new Path();
        int i = 0, n = s.length(); char cmd = 'M';
        float[] v = new float[6];
        while (i < n) {
            char ch = s.charAt(i);
            if (Character.isLetter(ch)) { cmd = ch; i++; if (cmd == 'Z' || cmd == 'z') { p.close(); } continue; }
            if (ch == ' ' || ch == ',') { i++; continue; }
            int need = cmd == 'C' ? 6 : cmd == 'Q' ? 4 : 2;
            for (int q = 0; q < need; q++) {
                while (i < n && (s.charAt(i) == ' ' || s.charAt(i) == ',')) i++;
                int st = i;
                if (i < n && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
                while (i < n && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
                v[q] = st < i ? Float.parseFloat(s.substring(st, i)) : 0;
            }
            switch (cmd) {
                case 'M': p.moveTo(v[0], v[1]); cmd = 'L'; break;
                case 'L': p.lineTo(v[0], v[1]); break;
                case 'C': p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); break;
                case 'Q': p.quadTo(v[0], v[1], v[2], v[3]); break;
                default: i++;
            }
        }
        return p;
    }
}
