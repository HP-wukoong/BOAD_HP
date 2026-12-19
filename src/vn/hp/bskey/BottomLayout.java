package vn.hp.bskey;

/**
 * Bo cuc hang phim duoi cung (trang chu cai) do nguoi dung tu chinh: thu tu, do rong tung phim, chieu cao ca hang.
 * Luu rieng man doc / man ngang. Tong do rong luon = 10 don vi (vua khit hang).
 */
final class BottomLayout {
    static final String[] DEF_IDS = {"s0", "s1", "comma", "space", "dot", "s2", "enter"};
    static final float[] DEF_W = {1.2f, 1.1f, 0.95f, 3.5f, 0.95f, 1.1f, 1.2f};
    static final float TOTAL = 10f, MIN_W = 0.7f, MIN_SPACE = 2.0f, MAX_W = 5.5f, MIN_H = 0.75f, MAX_H = 1.5f;

    String[] ids = DEF_IDS.clone();
    float[] w = DEF_W.clone();
    float hs = 1f;
    /** 3 hang chu (qwerty / asdf / shift-zxcv-xoa): he so do rong tung phim (1 = mac dinh) va chieu cao hang */
    static final int[] ROW_N = {10, 9, 9};
    static final float MIN_S = 0.6f, MAX_S = 2.6f;
    float[][] rs = {ones(10), ones(9), ones(9)};
    float[] rh = {1f, 1f, 1f};
    private static float[] ones(int n) { float[] a = new float[n]; java.util.Arrays.fill(a, 1f); return a; }

    static float minW(String id) { return "space".equals(id) ? MIN_SPACE : MIN_W; }

    boolean custom() {
        if (Math.abs(hs - 1f) > 0.01f) return true;
        for (int r = 0; r < 3; r++) {
            if (Math.abs(rh[r] - 1f) > 0.01f) return true;
            for (float x : rs[r]) if (Math.abs(x - 1f) > 0.01f) return true;
        }
        for (int i = 0; i < ids.length; i++) if (!ids[i].equals(DEF_IDS[i]) || Math.abs(w[i] - DEF_W[i]) > 0.01f) return true;
        return false;
    }

    BottomLayout copy() {
        BottomLayout b = new BottomLayout(); b.ids = ids.clone(); b.w = w.clone(); b.hs = hs;
        for (int r = 0; r < 3; r++) b.rs[r] = rs[r].clone();
        b.rh = rh.clone();
        return b;
    }

    String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.length; i++) { if (i > 0) sb.append(','); sb.append(ids[i]).append(':').append(Math.round(w[i] * 100) / 100f); }
        sb.append('|').append(Math.round(hs * 100) / 100f);
        sb.append('|');
        for (int r = 0; r < 3; r++) {
            if (r > 0) sb.append(';');
            for (int i = 0; i < rs[r].length; i++) { if (i > 0) sb.append(','); sb.append(Math.round(rs[r][i] * 100) / 100f); }
        }
        sb.append('|').append(Math.round(rh[0] * 100) / 100f).append(',').append(Math.round(rh[1] * 100) / 100f).append(',').append(Math.round(rh[2] * 100) / 100f);
        return sb.toString();
    }

    /** chuoi luu -> bo cuc; sai/thieu -> mac dinh */
    static BottomLayout decode(String s) {
        BottomLayout b = new BottomLayout();
        if (s == null || s.length() == 0) return b;
        try {
            String[] p = s.split("\\|");
            String[] it = p[0].split(",");
            if (it.length != DEF_IDS.length) return b;
            String[] ids = new String[it.length]; float[] w = new float[it.length];
            java.util.HashSet<String> seen = new java.util.HashSet<String>();
            float sum = 0;
            for (int i = 0; i < it.length; i++) {
                String[] kv = it[i].split(":");
                ids[i] = kv[0]; w[i] = Float.parseFloat(kv[1]);
                if (!seen.add(ids[i]) || java.util.Arrays.asList(DEF_IDS).indexOf(ids[i]) < 0) return b;
                w[i] = Math.max(minW(ids[i]), Math.min(MAX_W, w[i]));
                sum += w[i];
            }
            for (int i = 0; i < w.length; i++) w[i] = w[i] * TOTAL / sum;   // chuan hoa ve 10
            b.ids = ids; b.w = w;
            if (p.length > 1) b.hs = Math.max(MIN_H, Math.min(MAX_H, Float.parseFloat(p[1])));
            if (p.length > 3) {   // hang chu
                String[] rr = p[2].split(";"), hh = p[3].split(",");
                if (rr.length == 3 && hh.length == 3) {
                    float[][] rs = new float[3][]; float[] rh = new float[3];
                    for (int r = 0; r < 3; r++) {
                        String[] v = rr[r].split(",");
                        if (v.length != ROW_N[r]) { rs = null; break; }
                        rs[r] = new float[v.length];
                        for (int i = 0; i < v.length; i++) { rs[r][i] = Math.max(MIN_S, Math.min(MAX_S, Float.parseFloat(v[i]))); }
                        rh[r] = Math.max(MIN_H, Math.min(MAX_H, Float.parseFloat(hh[r])));
                    }
                    if (rs != null) { b.rs = rs; b.rh = rh; }
                }
            }
        } catch (Throwable t) { return new BottomLayout(); }
        return b;
    }

    /** keo vach giua phim i va i+1: chuyen do rong tu phim nay sang phim kia */
    boolean moveBoundary(int i, float du) {
        if (i < 0 || i + 1 >= w.length) return false;
        float a = w[i] + du, c = w[i + 1] - du;
        float minA = minW(ids[i]), minC = minW(ids[i + 1]);
        if (a < minA) { c -= minA - a; a = minA; }
        if (c < minC) { a -= minC - c; c = minC; }
        if (a < minA || c < minC || a > MAX_W || c > MAX_W) return false;
        w[i] = a; w[i + 1] = c;
        return true;
    }

    /** keo vach giua phim i va i+1 cua hang chu r: d = do dai (don vi anh nen), slot = do rong mac dinh tung o */
    boolean moveRowBoundary(int r, int i, float d, float[] slot) {
        float[] s = rs[r];
        if (i < 0 || i + 1 >= s.length) return false;
        float a = s[i] + d / slot[i], c = s[i + 1] - d / slot[i + 1];
        if (a < MIN_S || c < MIN_S || a > MAX_S || c > MAX_S) return false;
        s[i] = a; s[i + 1] = c;
        return true;
    }

    void swap(int i, int j) {
        String t = ids[i]; ids[i] = ids[j]; ids[j] = t;
        float x = w[i]; w[i] = w[j]; w[j] = x;
    }
}
