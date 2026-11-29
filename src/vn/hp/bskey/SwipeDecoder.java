package vn.hp.bskey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Giai ma go vuot (gesture typing): so hinh dang vet vuot voi duong noi tam cac phim cua tung tu,
 * cong them do gan tung phim, tan suat tu va ngu canh tu truoc. Tieng Viet: vuot chu khong dau
 * (k-h-o-n-g) -> tu dien tra ra tu co dau ("không").
 */
final class SwipeDecoder {
    static final int N = 32;

    private static final class E { final String plain, word; final float logf; final boolean vi; E(String p, String w, float f, boolean v) { plain = p; word = w; logf = f; vi = v; } }
    private static List<E>[] index;   // theo chu cai dau
    private static Lexicon built;

    @SuppressWarnings("unchecked")
    private static synchronized void build(Lexicon lex) {
        if (built == lex && index != null) return;
        List<E>[] ix = new List[26];
        for (int i = 0; i < 26; i++) ix[i] = new ArrayList<E>();
        for (Map.Entry<String, Integer> e : lex.vi.entrySet()) {
            String w = e.getKey(), p = Lexicon.strip(w);
            if (!ok(p)) continue;
            ix[p.charAt(0) - 'a'].add(new E(dedup(p), w, (float) Math.log(1 + e.getValue()), true));
        }
        for (Map.Entry<String, Integer> e : lex.en.entrySet()) {
            String w = e.getKey();
            if (!ok(w)) continue;
            ix[w.charAt(0) - 'a'].add(new E(dedup(w), w, (float) Math.log(1 + e.getValue()), false));
        }
        index = ix; built = lex;
    }

    private static boolean ok(String p) {
        if (p.length() < 2 || p.length() > 18) return false;
        for (int i = 0; i < p.length(); i++) { char c = p.charAt(i); if (c < 'a' || c > 'z') return false; }
        return true;
    }

    /** "hello" -> "helo": chu lap lien tiep chi la 1 diem tren vet */
    static String dedup(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) if (i == 0 || s.charAt(i) != s.charAt(i - 1)) b.append(s.charAt(i));
        return b.toString();
    }

    static float[][] resample(List<float[]> pts, int n) {
        float total = 0;
        for (int i = 1; i < pts.size(); i++) total += dist(pts.get(i - 1), pts.get(i));
        float[][] out = new float[n][2];
        if (pts.isEmpty()) return out;
        if (total <= 0) { for (int i = 0; i < n; i++) { out[i][0] = pts.get(0)[0]; out[i][1] = pts.get(0)[1]; } return out; }
        float step = total / (n - 1), acc = 0; int k = 1;
        out[0][0] = pts.get(0)[0]; out[0][1] = pts.get(0)[1];
        float[] prev = pts.get(0);
        for (int i = 1; i < pts.size() && k < n; i++) {
            float[] cur = pts.get(i);
            float d = dist(prev, cur);
            while (acc + d >= step && k < n) {
                float t = (step - acc) / d;
                float x = prev[0] + (cur[0] - prev[0]) * t, y = prev[1] + (cur[1] - prev[1]) * t;
                out[k][0] = x; out[k][1] = y; k++;
                prev = new float[]{x, y}; d = dist(prev, cur); acc = 0;
            }
            acc += d; prev = cur;
        }
        while (k < n) { out[k][0] = pts.get(pts.size() - 1)[0]; out[k][1] = pts.get(pts.size() - 1)[1]; k++; }
        return out;
    }

    static float dist(float[] a, float[] b) { float dx = a[0] - b[0], dy = a[1] - b[1]; return (float) Math.sqrt(dx * dx + dy * dy); }

    static final class Result { final String word; final float score; Result(String w, float s) { word = w; score = s; } }

    /**
     * @param pts    vet vuot (toa do phim)
     * @param centers tam phim chu a-z (null neu khong co)
     * @param keyW   be rong 1 phim
     */
    static List<String> decode(List<float[]> pts, float[][] centers, float keyW, boolean vietnamese, String prev, Lexicon lex, UserDict ud, int max) {
        List<String> out = new ArrayList<String>();
        if (lex == null || pts.size() < 2 || keyW <= 0) return out;
        build(lex);
        float[][] path = resample(pts, N);
        List<float[]> dense = new ArrayList<float[]>();
        for (float[] q : resample(pts, 64)) dense.add(q);
        float[] s0 = pts.get(0), s1 = pts.get(pts.size() - 1);
        boolean[] startOk = new boolean[26], endOk = new boolean[26];
        for (int c = 0; c < 26; c++) {
            if (centers[c] == null) continue;
            startOk[c] = dist(centers[c], s0) < keyW * 1.15f;
            endOk[c] = dist(centers[c], s1) < keyW * 1.3f;
        }
        float pathLen = 0;
        for (int i = 1; i < pts.size(); i++) pathLen += dist(pts.get(i - 1), pts.get(i));
        ArrayList<Result> res = new ArrayList<Result>();
        java.util.HashMap<String, Result> best = new java.util.HashMap<String, Result>();
        ArrayList<float[]> tp = new ArrayList<float[]>();
        for (int c = 0; c < 26; c++) {
            if (!startOk[c]) continue;
            for (E e : index[c]) {
                if (!vietnamese && e.vi) continue;
                int last = e.plain.charAt(e.plain.length() - 1) - 'a';
                if (!endOk[last]) continue;
                // do dai duong mau gan bang vet
                tp.clear();
                float tl = 0; boolean miss = false;
                for (int i = 0; i < e.plain.length(); i++) {
                    float[] cc = centers[e.plain.charAt(i) - 'a'];
                    if (cc == null) { miss = true; break; }
                    if (!tp.isEmpty()) tl += dist(tp.get(tp.size() - 1), cc);
                    tp.add(cc);
                }
                if (miss) continue;
                if (tl > pathLen * 1.9f + keyW || tl < pathLen * 0.35f - keyW) continue;
                // moi phim cua tu phai nam gan vet
                float loc = 0;
                for (float[] cc : tp) {
                    float m = Float.MAX_VALUE;
                    for (float[] q : dense) { float dd = dist(cc, q); if (dd < m) m = dd; }
                    if (m > keyW * 0.95f) { loc = -1; break; }
                    loc += m;
                }
                if (loc < 0) continue;
                loc /= tp.size() * keyW;
                float[][] t = resample(tp, N);
                float sh = 0;
                for (int i = 0; i < N; i++) sh += dist(t[i], path[i]);
                sh /= N * keyW;
                float score = 3.2f * sh + 2.2f * loc - 0.22f * e.logf;
                if (vietnamese && !e.vi) score += 0.9f;     // dang go Viet: uu tien tu Viet
                score -= 0.18f * lex.nextBoost(prev, e.word, e.vi, ud);
                if (ud != null) score -= 0.25f * Math.min(6, ud.count(e.word));
                Result r = best.get(e.word);
                if (r == null || r.score > score) best.put(e.word, new Result(e.word, score));
            }
        }
        res.addAll(best.values());
        Collections.sort(res, new Comparator<Result>() { public int compare(Result a, Result b) { return Float.compare(a.score, b.score); } });
        for (Result r : res) { out.add(r.word); if (out.size() >= max) break; }
        return out;
    }
}
