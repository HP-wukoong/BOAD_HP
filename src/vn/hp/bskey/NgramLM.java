package vn.hp.bskey;

import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Mo hinh ngon ngu 3 am tiet (Phuong an A), dung tu Wikipedia / Wikisource tieng Viet (CC BY-SA 4.0).
 * Tinh xac suat am tiet tiep theo theo 2 am tiet truoc (lui dan "stupid backoff"), dung de:
 *  - doan tu tiep theo, - tu them dau theo ngu canh (duoc khong -> duoc khong co dau), - xep hang goi y / sua loi.
 * Dinh dang file: xem tools/lm/pack.py. Toan bo nam trong bo nho (~12 MB), tra cuu bang tim kiem nhi phan.
 */
final class NgramLM {
    static final float BACKOFF = -0.92f;   // ln(0.4)
    static final float Q = 12f;

    final int V;
    final String[] words;
    final boolean[] vi;
    final byte[] q1;
    final int[] boff; final char[] bw2; final byte[] bq;
    final int[] tctx; final int[] toff; final char[] tw3; final byte[] tq;
    final HashMap<String, Integer> id = new HashMap<String, Integer>();
    /** chinh lech "van noi / tin nhan" so voi van Wikipedia cho tung tu (ln), 0 neu chua dat */
    float[] adapt;
    /** mo hinh no-ron them dau (null neu khong co) va trong so khi ket hop */
    NeuralDiac nn;
    static float BETA = 1.0f;
    static float AD_W = 0.8f, AD_CAP = 3f;

    /** dua tan suat tu van noi (vi_uni) vao: tu hay dung khi nhan tin duoc cong diem */
    void setChatPrior(java.util.Map<String, Integer> chat) {
        long tot = 0; for (Integer c : chat.values()) tot += c;
        long wt = 0; for (int i = 3; i < V; i++) if (vi[i]) wt += Math.round(Math.exp(uni(i)) * 1e9);
        float[] ad = new float[V];
        for (int i = 3; i < V; i++) {
            if (!vi[i]) continue;
            Integer c = chat.get(words[i]);
            float pc = c == null ? 0.2f / tot : (float) c / tot;
            float pw = (float) Math.exp(uni(i));
            ad[i] = Math.max(-AD_CAP, Math.min(AD_CAP, AD_W * (float) Math.log(pc / pw)));
        }
        adapt = ad;
    }
    float ad(int w) { return adapt == null ? 0 : adapt[w]; }

    /** dang bo dau -> cac am tiet (xep theo tan suat giam dan) */
    final HashMap<String, int[]> byStrip = new HashMap<String, int[]>();

    static final int S = 0, UNK = 1, NUM = 2;

    /** norm: doi kieu dat dau theo cai dat (null = giu nguyen kieu cu "hòa") */
    NgramLM(InputStream raw, VnEngine norm) throws Exception {
        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw, 1 << 16));
        byte[] mg = new byte[4]; in.readFully(mg);
        if (mg[0] != 'V' || mg[1] != 'L' || mg[2] != 'M' || mg[3] != '1') throw new Exception("sai dinh dang");
        V = le32(in);
        words = new String[V];
        byte[] buf = new byte[256];
        for (int i = 0; i < V; i++) {
            int n = in.readUnsignedByte(); in.readFully(buf, 0, n);
            String w = new String(buf, 0, n, "UTF-8");
            words[i] = norm != null && i > 2 ? norm.normalize(w) : w;
        }
        byte[] kind = new byte[V]; in.readFully(kind);
        vi = new boolean[V]; for (int i = 0; i < V; i++) vi[i] = kind[i] != 0;
        q1 = new byte[V]; in.readFully(q1);
        int nb = le32(in);
        boff = ints(in, V + 1);
        bw2 = chars(in, nb);
        bq = new byte[nb]; in.readFully(bq);
        int nc = le32(in), nt = le32(in);
        tctx = ints(in, nc);
        char[] cc = chars(in, nc);
        toff = new int[nc + 1];
        for (int i = 0; i < nc; i++) toff[i + 1] = toff[i] + cc[i];
        tw3 = chars(in, nt);
        tq = new byte[nt]; in.readFully(tq);
        in.close();
        for (int i = 0; i < V; i++) if (!id.containsKey(words[i])) id.put(words[i], i);
        HashMap<String, ArrayList<Integer>> m = new HashMap<String, ArrayList<Integer>>();
        for (int i = 3; i < V; i++) if (vi[i]) {
            String s = Lexicon.strip(words[i]);
            ArrayList<Integer> l = m.get(s);
            if (l == null) { l = new ArrayList<Integer>(); m.put(s, l); }
            l.add(i);   // id nho = tan suat cao
        }
        for (java.util.Map.Entry<String, ArrayList<Integer>> e : m.entrySet()) {
            int[] a = new int[e.getValue().size()];
            for (int i = 0; i < a.length; i++) a[i] = e.getValue().get(i);
            byStrip.put(e.getKey(), a);
        }
    }

    private static int le32(DataInputStream in) throws Exception {
        int a = in.readUnsignedByte(), b = in.readUnsignedByte(), c = in.readUnsignedByte(), d = in.readUnsignedByte();
        return a | (b << 8) | (c << 16) | (d << 24);
    }
    private static int[] ints(DataInputStream in, int n) throws Exception {
        byte[] b = new byte[n * 4]; in.readFully(b);
        int[] r = new int[n]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(r); return r;
    }
    private static char[] chars(DataInputStream in, int n) throws Exception {
        byte[] b = new byte[n * 2]; in.readFully(b);
        char[] r = new char[n]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asCharBuffer().get(r); return r;
    }

    // ---------------- tra cuu ----------------
    /** id cua tu ("" / null = dau cau) */
    int idOf(String w) {
        if (w == null || w.length() == 0) return S;
        boolean dig = true; for (int i = 0; i < w.length(); i++) if (!Character.isDigit(w.charAt(i))) { dig = false; break; }
        if (dig) return NUM;
        Integer i = id.get(w.toLowerCase(java.util.Locale.ROOT));
        return i == null ? UNK : i;
    }

    float uni(int w) { return -(q1[w] & 0xFF) / Q; }

    /** ln P(w2|w1), NaN neu khong co */
    float bi(int w1, int w2) {
        int lo = boff[w1], hi = boff[w1 + 1] - 1;
        while (lo <= hi) {
            int m = (lo + hi) >>> 1; int x = bw2[m];
            if (x < w2) lo = m + 1; else if (x > w2) hi = m - 1; else return -(bq[m] & 0xFF) / Q;
        }
        return Float.NaN;
    }

    private int ctxIndex(int w1, int w2) {
        long key = ((long) w1 << 16) | w2;
        int lo = 0, hi = tctx.length - 1;
        while (lo <= hi) {
            int m = (lo + hi) >>> 1; long x = tctx[m] & 0xFFFFFFFFL;
            if (x < key) lo = m + 1; else if (x > key) hi = m - 1; else return m;
        }
        return -1;
    }

    float tri(int w1, int w2, int w3) {
        int c = ctxIndex(w1, w2);
        if (c < 0) return Float.NaN;
        int lo = toff[c], hi = toff[c + 1] - 1;
        while (lo <= hi) {
            int m = (lo + hi) >>> 1; int x = tw3[m];
            if (x < w3) lo = m + 1; else if (x > w3) hi = m - 1; else return -(tq[m] & 0xFF) / Q;
        }
        return Float.NaN;
    }

    /** ln P(w3 | w1 w2) co lui dan */
    float logp(int w1, int w2, int w3) {
        if (w3 == UNK) return -14f;
        if (w2 != UNK) {
            if (w1 != UNK) { float t = tri(w1, w2, w3); if (t == t) return t; }
            float b = bi(w2, w3); if (b == b) return (w1 != UNK ? BACKOFF : 0) + b;
            return BACKOFF * (w1 != UNK ? 2 : 1) + uni(w3);
        }
        return BACKOFF + uni(w3);
    }

    float logp(String p2, String p1, String w) { return logp(idOf(p2), idOf(p1), idOf(w)); }

    /** muc "hop ngu canh" so voi dung mot minh (>= 0): dung de cong diem goi y */
    float ctxGain(String p2, String p1, String w) {
        int c = idOf(w);
        if (c <= NUM) return 0;
        return Math.max(0, logp(idOf(p2), idOf(p1), c) - uni(c));
    }

    // ---------------- doan tu tiep theo ----------------
    /** cac tu tiep theo co xac suat cao nhat sau (p2, p1) */
    List<String> next(String p2, String p1, int k, boolean viOnly) {
        int a = idOf(p2), b = idOf(p1);
        ArrayList<int[]> best = new ArrayList<int[]>();   // {id, -score*1000}
        java.util.HashSet<Integer> seen = new java.util.HashSet<Integer>();
        if (a != UNK && b != UNK) {
            int c = ctxIndex(a, b);
            if (c >= 0) for (int i = toff[c]; i < toff[c + 1]; i++) add(best, seen, tw3[i], -(tq[i] & 0xFF) / Q, k * 2, viOnly);
        }
        if (b != UNK) for (int i = boff[b]; i < boff[b + 1]; i++) add(best, seen, bw2[i], BACKOFF - (bq[i] & 0xFF) / Q, k * 2, viOnly);
        List<String> r = new ArrayList<String>();
        for (int[] x : best) { if (r.size() >= k) break; r.add(words[x[0]]); }
        return r;
    }

    private void add(ArrayList<int[]> best, java.util.HashSet<Integer> seen, int w, float s, int cap, boolean viOnly) {
        if (w <= NUM || (viOnly && !vi[w]) || seen.contains(w)) return;
        int sc = (int) (s * 1000);
        if (best.size() >= cap && sc <= best.get(best.size() - 1)[1]) return;
        seen.add(w);
        int i = best.size();
        while (i > 0 && best.get(i - 1)[1] < sc) i--;
        best.add(i, new int[]{w, sc});
        if (best.size() > cap) best.remove(best.size() - 1);
    }

    // ---------------- them dau theo ngu canh ----------------
    /** cac am tiet co dau ung voi chu go khong dau (theo tan suat) */
    int[] candidates(String plain) { return byStrip.get(Lexicon.strip(plain)); }

    /**
     * Them dau ca chuoi tu go khong dau (Viterbi, xet ca tu phia sau): dung khi go lien nhieu tu khong dau,
     * tu sau co the sua lai tu truoc ("ban dang" -> "ban/bạn" duoc quyet khi thay "dang").
     * fixed[i] != null: giu nguyen tu do (nguoi dung da go co dau / khong phai tieng Viet).
     */
    String[] restoreRun(String p2, String p1, String[] typed, String[] fixed) {
        int n = typed.length;
        int[][] cand = new int[n][];
        for (int i = 0; i < n; i++) {
            if (fixed != null && fixed[i] != null) { cand[i] = new int[]{idOf(fixed[i])}; continue; }
            int[] cs = candidates(typed[i]);
            String lw = typed[i].toLowerCase(java.util.Locale.ROOT);
            ArrayList<Integer> l = new ArrayList<Integer>();
            if (cs != null) for (int c : cs) if (Lexicon.consistent(lw, words[c])) l.add(c);
            if (l.isEmpty()) l.add(idOf(lw));
            if (l.size() > 12) l = new ArrayList<Integer>(l.subList(0, 12));
            cand[i] = new int[l.size()]; for (int j = 0; j < l.size(); j++) cand[i][j] = l.get(j);
        }
        // diem no-ron cho tung vi tri (doc ca chuoi, ca phia sau)
        float[][] em = null;
        if (nn != null && BETA > 0) {
            String[] pl = new String[n];
            for (int i = 0; i < n; i++) pl[i] = Lexicon.strip(fixed != null && fixed[i] != null ? fixed[i] : typed[i]);
            try {
                float[][] q = nn.encode(pl);
                em = new float[n][];
                for (int i = 0; i < n; i++) if (cand[i].length > 1) em[i] = nn.score(q[i], cand[i]);
            } catch (Throwable t) { em = null; }
        }
        int a0 = idOf(p2), b0 = idOf(p1);
        // trang thai = (tu i-1, tu i): diem tot nhat + vet
        HashMap<Long, float[]> cur = new HashMap<Long, float[]>();
        HashMap<Long, Long> dummy = null;
        ArrayList<HashMap<Long, Long>> back = new ArrayList<HashMap<Long, Long>>();
        cur.put(((long) a0 << 20) | b0, new float[]{0});
        for (int i = 0; i < n; i++) {
            HashMap<Long, float[]> nx = new HashMap<Long, float[]>();
            HashMap<Long, Long> bk = new HashMap<Long, Long>();
            for (java.util.Map.Entry<Long, float[]> e : cur.entrySet()) {
                int x = (int) (e.getKey() >> 20), y = (int) (e.getKey() & 0xFFFFF);
                for (int ci = 0; ci < cand[i].length; ci++) {
                    int c = cand[i][ci];
                    float s = e.getValue()[0] + logp(x, y, c) + (fixed != null && fixed[i] != null ? 0 : ad(c))
                        + (em != null && em[i] != null ? BETA * em[i][ci] : 0);
                    long k = ((long) y << 20) | c;
                    float[] o = nx.get(k);
                    if (o == null || s > o[0]) { nx.put(k, new float[]{s}); bk.put(k, e.getKey()); }
                }
            }
            back.add(bk); cur = nx;
        }
        long bestK = -1; float bs = -1e30f;
        for (java.util.Map.Entry<Long, float[]> e : cur.entrySet()) if (e.getValue()[0] > bs) { bs = e.getValue()[0]; bestK = e.getKey(); }
        String[] out = new String[n];
        long k = bestK;
        for (int i = n - 1; i >= 0; i--) {
            int c = (int) (k & 0xFFFFF);
            out[i] = fixed != null && fixed[i] != null ? fixed[i] : (c > NUM ? words[c] : typed[i]);
            k = back.get(i).get(k);
        }
        return out;
    }

    /**
     * Chon cach viet tot nhat cho tu go khong dau theo 2 tu truoc.
     * Tra ve {tu, chenh lech ln giua phuong an tot nhat va chinh chu go (neu chu go la am tiet hop le)}.
     */
    Object[] restore(String p2, String p1, String typed) {
        int[] cs = candidates(typed);
        if (cs == null) return null;
        int a = idOf(p2), b = idOf(p1);
        String lw = typed.toLowerCase(java.util.Locale.ROOT);
        int self = idOf(lw);
        float bs = -1e9f, selfS = -1e9f; int best = -1;
        for (int c : cs) {
            if (!Lexicon.consistent(lw, words[c])) continue;
            float s = logp(a, b, c) + ad(c);
            if (c == self) selfS = s;
            if (s > bs) { bs = s; best = c; }
        }
        if (best < 0) return null;
        return new Object[]{words[best], self > NUM ? bs - selfS : 99f};
    }
}
