package vn.hp.bskey;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * Tu dien goi y: am tiet tieng Viet (tan suat + am tiet tiep theo) va tu tieng Anh.
 * Goi y, tu sua loi, doan tu tiep theo; ket hop du lieu da hoc (UserDict).
 */
public final class Lexicon {
    private static volatile Lexicon instance;
    private static boolean loading;

    final HashMap<String, Integer> vi = new HashMap<String, Integer>();
    final HashMap<String, Integer> en = new HashMap<String, Integer>();
    String[] viWords = new String[0]; String[] viStrip = new String[0]; float[] viLog = new float[0];
    final HashMap<String, List<String>> viByStrip = new HashMap<String, List<String>>();
    final HashMap<String, String[]> viNext = new HashMap<String, String[]>();
    String[] enSorted = new String[0];
    boolean modern;
    /** mo hinh 3 am tiet (null neu thieu file) */
    NgramLM lm;

    public static Lexicon get() { return instance; }

    /** Nap tu dien o luong nen (lan dau hoac khi doi kieu dat dau) */
    public static synchronized void loadAsync(final Context c, final boolean modernTone) {
        if (loading) return;
        if (instance != null && instance.modern == modernTone) return;
        loading = true;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { public void run() {
            try { Lexicon l = new Lexicon(); l.load(app, modernTone); instance = l; }
            catch (Throwable ignored) { }
            finally { synchronized (Lexicon.class) { loading = false; } }
        }}, "bskey-dict").start();
    }

    interface Opener { java.io.InputStream open(String name) throws Exception; }

    /** dung cho kiem thu tren may tinh */
    static Lexicon fromDir(final java.io.File dir, boolean modernTone) throws Exception {
        Lexicon l = new Lexicon();
        l.load(new Opener() { public java.io.InputStream open(String n) throws Exception { return new java.io.FileInputStream(new java.io.File(dir, n)); } }, modernTone);
        return l;
    }

    private void load(final Context c, boolean modernTone) throws Exception {
        load(new Opener() { public java.io.InputStream open(String n) throws Exception { return c.getAssets().open(n); } }, modernTone);
    }

    private void load(Opener c, boolean modernTone) throws Exception {
        modern = modernTone;
        VnEngine norm = new VnEngine(); norm.modernTone = modernTone;
        BufferedReader r = new BufferedReader(new InputStreamReader(c.open("vi_uni.txt"), "UTF-8"));
        ArrayList<String> ws = new ArrayList<String>(); ArrayList<Integer> fs = new ArrayList<Integer>();
        String line;
        while ((line = r.readLine()) != null) {
            int t = line.indexOf('\t'); if (t <= 0) continue;
            String w = norm.normalize(line.substring(0, t));
            int f = Integer.parseInt(line.substring(t + 1).trim());
            if (vi.containsKey(w)) continue;
            vi.put(w, f); ws.add(w); fs.add(f);
        }
        r.close();
        int n = ws.size();
        viWords = ws.toArray(new String[n]); viStrip = new String[n]; viLog = new float[n];
        for (int i = 0; i < n; i++) {
            viStrip[i] = strip(viWords[i]);
            viLog[i] = (float) Math.log(1 + fs.get(i));
            List<String> l = viByStrip.get(viStrip[i]);
            if (l == null) { l = new ArrayList<String>(); viByStrip.put(viStrip[i], l); }
            l.add(viWords[i]);
        }
        r = new BufferedReader(new InputStreamReader(c.open("vi_next.txt"), "UTF-8"));
        while ((line = r.readLine()) != null) {
            int t = line.indexOf('\t'); if (t <= 0) continue;
            String[] nx = line.substring(t + 1).trim().split(" ");
            for (int i = 0; i < nx.length; i++) nx[i] = norm.normalize(nx[i]);
            viNext.put(norm.normalize(line.substring(0, t)), nx);
        }
        r.close();
        r = new BufferedReader(new InputStreamReader(c.open("en_uni.txt"), "UTF-8"));
        ArrayList<String> el = new ArrayList<String>();
        while ((line = r.readLine()) != null) {
            int t = line.indexOf('\t'); if (t <= 0) continue;
            String w = line.substring(0, t);
            en.put(w, Integer.parseInt(line.substring(t + 1).trim())); el.add(w);
        }
        r.close();
        enSorted = el.toArray(new String[0]);
        Arrays.sort(enSorted);
        try {
            NgramLM m = new NgramLM(c.open("vi_lm.bin"), modernTone ? norm : null);
            m.setChatPrior(vi);
            try { m.nn = new NeuralDiac(c.open("vi_nn.bin")); } catch (Throwable ignored) { }
            lm = m;
        } catch (Throwable ignored) { }
    }

    // ---------------- tien ich ----------------
    public static String strip(String w) {
        StringBuilder b = new StringBuilder(w.length());
        for (int i = 0; i < w.length(); i++) {
            char c = Character.toLowerCase(w.charAt(i));
            if (c == 'đ') c = 'd'; else if (VnEngine.isVowel(c)) c = VnEngine.plain(c);
            b.append(c);
        }
        return b.toString();
    }

    static boolean hasMarks(String w) { return !strip(w).equals(w.toLowerCase(Locale.ROOT)); }

    static int toneOf(String w) {
        for (int i = 0; i < w.length(); i++) { int t = VnEngine.toneOf(w.charAt(i)); if (t != 0) return t; }
        return 0;
    }

    /** cac dau nguoi dung da go phai co trong ung vien */
    static boolean consistent(String typed, String cand) {
        if (cand.length() < typed.length()) return false;
        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i), t = cand.charAt(i);
            char bc = VnEngine.baseRow(c);
            if (bc == 'đ' && t != 'đ') return false;
            if ("ăâêôơư".indexOf(bc) >= 0 && VnEngine.baseRow(t) != bc) return false;
        }
        int tt = toneOf(typed);
        return tt == 0 || toneOf(cand) == tt;
    }

    static final class Cand { String w; float s; Cand(String w, float s) { this.w = w; this.s = s; } }

    private static void put(ArrayList<Cand> top, String w, float s, int max) {
        for (Cand c : top) if (c.w.equals(w)) { if (s > c.s) c.s = s; sort(top); return; }
        top.add(new Cand(w, s)); sort(top);
        while (top.size() > max) top.remove(top.size() - 1);
    }
    private static void sort(ArrayList<Cand> l) {
        for (int i = 1; i < l.size(); i++) for (int j = i; j > 0 && l.get(j).s > l.get(j - 1).s; j--) { Cand x = l.get(j); l.set(j, l.get(j - 1)); l.set(j - 1, x); }
    }
    private static List<String> words(ArrayList<Cand> l) { List<String> r = new ArrayList<String>(); for (Cand c : l) r.add(c.w); return r; }

    /** tu dung truoc tu dung truoc (cho mo hinh 3 am tiet); BsIME dat moi khi doi ngu canh */
    volatile String prev2 = "";

    float nextBoost(String prev, String w, boolean vietnamese, UserDict ud) {
        float b = 0;
        if (vietnamese && lm != null) b += Math.min(6f, lm.ctxGain(prev2, prev, w.toLowerCase(Locale.ROOT)) * 0.8f);
        if (prev == null || prev.length() == 0) return b;
        if (ud != null) b += Math.min(6, ud.bigram(prev, w) * 2f);
        if (vietnamese) {
            String[] nx = viNext.get(prev);
            if (nx != null) for (int i = 0; i < nx.length; i++) if (nx[i].equals(w)) { b += 5f - i * 0.3f; break; }
        }
        return b;
    }

    /** Goi y cho tu dang go (chu thuong). */
    public List<String> suggest(String prev, String typed, boolean vietnamese, UserDict ud, int max) {
        String lw = typed.toLowerCase(Locale.ROOT);
        String sw = strip(lw);
        ArrayList<Cand> top = new ArrayList<Cand>();
        if (sw.length() == 0) return words(top);
        if (vietnamese) {
            for (int i = 0; i < viWords.length; i++) {
                if (!viStrip[i].startsWith(sw)) continue;
                String w = viWords[i];
                if (!consistent(lw, w)) continue;
                float s = viLog[i] + (viStrip[i].length() == sw.length() ? 2f : 0f) + nextBoost(prev, w, true, ud);
                if (ud != null) s += Math.min(6, ud.count(w));
                put(top, w, s, max + 2);
            }
            // tu tieng Anh pho bien (go lan)
            if (!hasMarks(lw) && lw.length() >= 3) enPrefix(top, prev, lw, ud, max, -3f);
        } else {
            enPrefix(top, prev, lw, ud, max, 0);
        }
        // tu da hoc
        if (ud != null) for (String w : ud.prefix(sw, lw, 40)) {
            float s = 8 + Math.min(8, ud.count(w)) + nextBoost(prev, w, vietnamese, ud) + (strip(w).length() == sw.length() ? 2 : 0);
            put(top, w, s, max + 2);
        }
        // sua loi go nham khi khong co ung vien tot
        if (top.size() < max && lw.length() >= 3) {
            for (String w : edits(prev, lw, vietnamese, ud, 3)) put(top, w, 1f, max + 2);
        }
        List<String> r = words(top);
        return r.size() > max ? r.subList(0, max) : r;
    }

    private void enPrefix(ArrayList<Cand> top, String prev, String lw, UserDict ud, int max, float bias) {
        int lo = Arrays.binarySearch(enSorted, lw);
        if (lo < 0) lo = -lo - 1;
        int scanned = 0;
        for (int i = lo; i < enSorted.length && enSorted[i].startsWith(lw) && scanned < 3000; i++, scanned++) {
            String w = enSorted[i];
            float s = (float) Math.log(1 + en.get(w)) + (w.length() == lw.length() ? 2f : 0f) + bias + nextBoost(prev, w, false, ud);
            if (ud != null) s += Math.min(6, ud.count(w));
            put(top, w, s, max + 2);
        }
    }

    public boolean known(String w, boolean vietnamese, UserDict ud) {
        String lw = w.toLowerCase(Locale.ROOT);
        if (ud != null && ud.count(lw) >= 2) return true;
        if (vi.containsKey(lw)) return true;
        return en.containsKey(lw);
    }

    /** Cac tu cach 1 phep sua (xoa/them/thay/dao) */
    private List<String> edits(String prev, String lw, boolean vietnamese, UserDict ud, int max) {
        ArrayList<Cand> top = new ArrayList<Cand>();
        String sw = vietnamese ? strip(lw) : lw;
        String al = "abcdefghijklmnopqrstuvwxyz";
        ArrayList<String> e = new ArrayList<String>();
        for (int i = 0; i <= sw.length(); i++) {
            String a = sw.substring(0, i), b = sw.substring(i);
            if (b.length() > 0) e.add(a + b.substring(1));
            if (b.length() > 1) e.add(a + b.charAt(1) + b.charAt(0) + b.substring(2));
            for (int j = 0; j < 26; j++) {
                if (b.length() > 0) e.add(a + al.charAt(j) + b.substring(1));
                e.add(a + al.charAt(j) + b);
            }
        }
        for (String x : e) {
            if (x.equals(sw)) continue;
            if (vietnamese) {
                List<String> l = viByStrip.get(x);
                if (l != null) for (String w : l) {
                    int t = toneOf(lw);
                    if (t != 0 && toneOf(w) != t) continue;
                    put(top, w, (float) Math.log(1 + vi.get(w)) + nextBoost(prev, w, true, ud), max);
                }
            }
            Integer f = en.get(x);
            if (f != null && (!vietnamese || !hasMarks(lw))) put(top, x, (float) Math.log(1 + f) - (vietnamese ? 2 : 0) + nextBoost(prev, x, false, ud), max);
        }
        return words(top);
    }

    /**
     * Tu sua khi ket thuc tu. Tra ve tu moi (chu thuong) hoac null neu giu nguyen.
     * addTones: them dau cho tu go khong dau khi tu khong dau do khong ton tai (khong -> không).
     */
    public String autocorrect(String prev, String typed, boolean vietnamese, boolean addTones, UserDict ud) {
        String lw = typed.toLowerCase(Locale.ROOT);
        if (lw.length() < 2) return null;
        if (ud != null && ud.count(lw) >= 2) return null;
        if (vietnamese) {
            if (vi.containsKey(lw)) return null;
            if (addTones && !hasMarks(lw) && lm != null && !en.containsKey(lw)) {
                Object[] rr = lm.restore(prev2, prev, lw);
                if (rr != null && !lw.equals(rr[0])) return (String) rr[0];
            }
            if (addTones && !hasMarks(lw)) {
                List<String> l = viByStrip.get(lw);
                if (l != null && !en.containsKey(lw)) {
                    String best = null; float bs = -1e9f;
                    for (String w : l) { float s = (float) Math.log(1 + vi.get(w)) + nextBoost(prev, w, true, ud); if (s > bs) { bs = s; best = w; } }
                    return best;
                }
            }
            if (en.containsKey(lw)) return null;
            if (VnEngine.plausible(VnEngine.stripTone(lw)) && hasMarks(lw) == false && lw.length() <= 3) return null;
            List<String> c = edits(prev, lw, true, ud, 1);
            if (!c.isEmpty()) {
                String w = c.get(0);
                Integer f = vi.containsKey(w) ? vi.get(w) : en.get(w);
                if (f != null && f >= 200) return w;
            }
            return null;
        }
        if (en.containsKey(lw) || lw.length() < 3) return null;
        List<String> c = edits(prev, lw, false, ud, 1);
        if (!c.isEmpty()) { Integer f = en.get(c.get(0)); if (f != null && f >= 100) return c.get(0); }
        return null;
    }

    /** Doan tu tiep theo */
    public List<String> predict(String prev, boolean vietnamese, UserDict ud, int max) {
        ArrayList<Cand> top = new ArrayList<Cand>();
        if (vietnamese && lm != null) {   // theo 2 tu truoc (dau cau cung doan duoc)
            List<String> nx = lm.next(prev2, prev == null ? "" : prev.toLowerCase(Locale.ROOT), max + 3, true);
            for (int i = 0; i < nx.size(); i++) put(top, nx.get(i), 7.5f - i * 0.45f, max);
        }
        if (prev == null || prev.length() == 0) return words(top);
        String lp = prev.toLowerCase(Locale.ROOT);
        if (ud != null) for (String[] b : ud.nextOf(lp, 8)) put(top, b[0], 10 + Float.parseFloat(b[1]), max);
        if (vietnamese) {
            String[] nx = viNext.get(lp);
            if (nx != null) for (int i = 0; i < nx.length; i++) put(top, nx[i], 6 - i * 0.4f, max);
        }
        return words(top);
    }
}
