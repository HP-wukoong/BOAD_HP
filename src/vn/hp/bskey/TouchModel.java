package vn.hp.bskey;

import android.content.SharedPreferences;

/**
 * Vung cham thich ung: hoc cho moi phim chu fen hay cham lech ve phia nao (so voi tam phim),
 * roi doi "tam that" cua phim theo do. Chi hoc tu lan go duoc giu lai (go xong xoa ngay -> bo mau).
 * Toa do luu theo ti le kich thuoc phim nen dung duoc cho ca man doc / ngang.
 */
final class TouchModel {
    static final int N = 26;
    static final float MAX_OFF = 0.38f, ALPHA = 0.06f;
    static final int MIN_SAMPLES = 12, PENDING_MS = 1300;

    final float[] ox = new float[N], oy = new float[N];
    final int[] n = new int[N];
    boolean enabled = true;
    private int dirty;

    // mau dang cho (bi xoa ngay thi bo)
    private int pk = -1; private float pdx, pdy; private long pt;

    static int idx(int code) { return code >= 'a' && code <= 'z' ? code - 'a' : -1; }

    float offX(int code) { int i = idx(code); return i < 0 || n[i] < MIN_SAMPLES ? 0 : ox[i]; }
    float offY(int code) { int i = idx(code); return i < 0 || n[i] < MIN_SAMPLES ? 0 : oy[i]; }

    /** vua go 1 phim chu: (dx, dy) = do lech so voi tam / kich thuoc phim */
    void tap(int code, float dx, float dy, long now) {
        commitIfDue(now, true);
        int i = idx(code);
        if (i < 0 || !enabled) return;
        // cham qua xa (vuot/nham han) -> khong hoc
        if (Math.abs(dx) > 0.75f || Math.abs(dy) > 0.75f) return;
        pk = i; pdx = dx; pdy = dy; pt = now;
    }

    /** nguoi dung xoa ngay sau khi go -> lan go do sai, khong hoc */
    void deleted(long now) { if (pk >= 0 && now - pt < PENDING_MS) pk = -1; }

    void commitIfDue(long now, boolean force) {
        if (pk < 0) return;
        if (!force && now - pt < PENDING_MS) return;
        int i = pk; pk = -1;
        float a = n[i] < 20 ? 1f / (n[i] + 1) : ALPHA;   // dau tien trung binh, sau do trung binh truot
        ox[i] = clamp(ox[i] + (pdx - ox[i]) * a);
        oy[i] = clamp(oy[i] + (pdy - oy[i]) * a);
        if (n[i] < 100000) n[i]++;
        dirty++;
    }

    private static float clamp(float v) { return Math.max(-MAX_OFF, Math.min(MAX_OFF, v)); }

    boolean needSave() { return dirty >= 25; }

    String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < N; i++) {
            if (i > 0) sb.append(';');
            sb.append(Math.round(ox[i] * 1000)).append(',').append(Math.round(oy[i] * 1000)).append(',').append(n[i]);
        }
        dirty = 0;
        return sb.toString();
    }

    void decode(String s) {
        if (s == null || s.length() == 0) return;
        try {
            String[] p = s.split(";");
            if (p.length != N) return;
            for (int i = 0; i < N; i++) {
                String[] q = p[i].split(",");
                ox[i] = clamp(Integer.parseInt(q[0]) / 1000f); oy[i] = clamp(Integer.parseInt(q[1]) / 1000f); n[i] = Integer.parseInt(q[2]);
            }
        } catch (Throwable ignored) { }
    }

    void reset() { for (int i = 0; i < N; i++) { ox[i] = oy[i] = 0; n[i] = 0; } dirty = 1; pk = -1; }

    void save(SharedPreferences sp) { sp.edit().putString("touch_model", encode()).apply(); }
}
