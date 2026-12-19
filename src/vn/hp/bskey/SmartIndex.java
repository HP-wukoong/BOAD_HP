package vn.hp.bskey;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * "Bo nao" cua bang Anh dong / Nhan dan / Emoji:
 *  - tu khoa cho tung anh (co san cho bo meo, nguoi dung tu gan them, nhan dan lay chu tren nhan)
 *  - chu de (Ngau, Vui, Buon...) - tim 1 tu ra ca nhom tu dong nghia
 *  - dem so lan dung -> hang "Hay dung" tu sap xep
 *  - goi y emoji / anh dong theo chu dang go
 * Moi so sanh deu bo dau tieng Viet ("ngau" = "ngầu").
 */
final class SmartIndex {
    static final class Topic { String id, label, icon; String[] words; }

    private static SmartIndex inst;
    static synchronized SmartIndex get(Context c) {
        if (inst == null) inst = new SmartIndex(c.getApplicationContext());
        return inst;
    }

    /** nguon doc tai nguyen (assets tren may, thu muc khi kiem thu) */
    interface Src { java.io.InputStream open(String path) throws Exception; }
    private final Src src;
    final List<Topic> topics = new ArrayList<Topic>();
    /** ten file (khong co tien to g_) -> tu khoa da bo dau */
    private final HashMap<String, String[]> builtin = new HashMap<String, String[]>();
    /** tu khoa nguoi dung gan: ten file -> chuoi tu khoa (co dau, de hien lai) */
    private final HashMap<String, String> user = new HashMap<String, String>();
    /** emoji: tu khoa da bo dau -> danh sach emoji */
    private final LinkedHashMap<String, String[]> emojiKw = new LinkedHashMap<String, String[]>();
    /** so lan dung: khoa ("f:ten" / "e:emoji") -> {so lan, lan cuoi} */
    private final HashMap<String, long[]> use = new HashMap<String, long[]>();
    private boolean dirty;
    private final File userFile, useFile;

    private SmartIndex(final Context c) {
        this(new Src() { public java.io.InputStream open(String p) throws Exception { return c.getAssets().open(p); } }, c.getFilesDir());
    }

    SmartIndex(Src s, File filesDir) {
        src = s;
        userFile = new File(filesDir, "smart_tags.json");
        useFile = new File(filesDir, "smart_use.json");
        try {
            for (String l : lines("smart/topics.txt")) {
                String[] p = l.split("\\|");
                if (p.length < 4) continue;
                Topic t = new Topic(); t.id = p[0].trim(); t.label = p[1].trim(); t.icon = p[2].trim(); t.words = norms(p[3]);
                topics.add(t);
            }
            for (String l : lines("smart/gif_tags.txt")) {
                int i = l.indexOf('|'); if (i < 0) continue;
                builtin.put(l.substring(0, i).trim(), norms(l.substring(i + 1)));
            }
            for (String l : lines("smart/emoji_vi.txt")) {
                int i = l.indexOf('|'); if (i < 0) continue;
                String[] es = l.substring(i + 1).trim().split("\\s+");
                for (String k : norms(l.substring(0, i))) if (!emojiKw.containsKey(k)) emojiKw.put(k, es);
            }
        } catch (Throwable ignored) { }
        try {
            JSONObject j = new JSONObject(read(userFile));
            for (Iterator<String> it = j.keys(); it.hasNext(); ) { String k = it.next(); user.put(k, j.getString(k)); }
        } catch (Throwable ignored) { }
        try {
            JSONObject j = new JSONObject(read(useFile));
            for (Iterator<String> it = j.keys(); it.hasNext(); ) {
                String k = it.next(); org.json.JSONArray a = j.getJSONArray(k);
                use.put(k, new long[]{a.getLong(0), a.getLong(1)});
            }
        } catch (Throwable ignored) { }
    }

    /** doan tu khoa tu ten file ("meo ngau.mov" -> "meo ngau"); bo ten may dat san (IMG_1234, VID_...) */
    static String guessTags(String name) {
        if (name == null) return null;
        String n = name; int dot = n.lastIndexOf('.'); if (dot > 0) n = n.substring(0, dot);
        StringBuilder sb = new StringBuilder();
        for (String w : n.split("[\\s_\\-.()\\[\\]]+")) {
            if (w.length() < 2 || w.matches("\\d+") || w.matches("(?i)(img|vid|mov|pxl|dsc|dcim|screenshot|screenrecorder|video|image|photo|gif|webp|mp4|copy|edit|\\d+[a-z]?\\d*)")) continue;
            if (w.matches("(?i)[a-z]*\\d+[a-z0-9]*") && w.replaceAll("[^0-9]", "").length() >= 3) continue;   // ma so lan chu (0E01, 7C12)
            if (sb.length() > 0) sb.append(' ');
            sb.append(w.toLowerCase(java.util.Locale.ROOT));
        }
        return sb.length() >= 2 ? sb.toString() : null;
    }

    // ---------- tien ich ----------
    static String norm(String s) { return Lexicon.strip(s.trim()).replaceAll("\\s+", " "); }
    /** giu dau, chi chu thuong + gon khoang trang */
    static String low(String s) { return s.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " "); }
    /** nguoi dung go co dau ("bàn") thi so khop co dau (khong lan voi "bắn"); go khong dau thi so khong dau */
    static boolean accented(String q) { return !norm(q).equals(low(q)); }

    /** danh sach tu khoa, giu dau (so sanh qua k()) */
    static String[] norms(String csv) {
        ArrayList<String> r = new ArrayList<String>();
        for (String x : csv.split("[,;]")) { String n = low(x); if (n.length() > 0) r.add(n); }
        return r.toArray(new String[0]);
    }

    /** dang so sanh cua 1 tu khoa theo kieu go cua nguoi dung */
    private static String k(String tag, boolean acc) { return acc ? tag : norm(tag); }

    private List<String> lines(String asset) throws Exception {
        List<String> r = new ArrayList<String>();
        BufferedReader br = new BufferedReader(new InputStreamReader(src.open(asset), "UTF-8"));
        try { String l; while ((l = br.readLine()) != null) { l = l.trim(); if (l.length() > 0 && !l.startsWith("#")) r.add(l); } }
        finally { br.close(); }
        return r;
    }

    private static String read(File f) throws Exception {
        if (!f.isFile()) return "{}";
        return new String(StickerStore.readAll(new java.io.FileInputStream(f)), "UTF-8");
    }

    private static void write(File f, String s) {
        try {
            File t = new File(f.getPath() + ".tmp");
            java.io.FileOutputStream o = new java.io.FileOutputStream(t);
            o.write(s.getBytes("UTF-8")); o.close();
            if (!t.renameTo(f)) { f.delete(); t.renameTo(f); }
        } catch (Throwable ignored) { }
    }

    static String baseName(File f) { String n = f.getName(); return n.startsWith("g_") ? n.substring(2) : n; }

    // ---------- tu khoa cua tung anh ----------
    synchronized String userTags(File f) { String s = user.get(f.getName()); return s == null ? "" : s; }

    synchronized void setUserTags(File f, String tags) {
        String t = tags == null ? "" : tags.trim();
        if (t.length() == 0) user.remove(f.getName()); else user.put(f.getName(), t);
        try { JSONObject j = new JSONObject(); for (Map.Entry<String, String> e : user.entrySet()) j.put(e.getKey(), e.getValue()); write(userFile, j.toString()); }
        catch (Throwable ignored) { }
    }

    /** them tu khoa (vd chu tren nhan dan) vao tu khoa san co */
    synchronized void addUserTags(File f, String tags) {
        if (tags == null || tags.trim().length() == 0) return;
        String old = userTags(f);
        setUserTags(f, old.length() == 0 ? tags.trim() : old + ", " + tags.trim());
    }

    private synchronized String[] tagsOf(File f) {
        String[] b = builtin.get(baseName(f));
        String u = user.get(f.getName());
        if (u == null) return b == null ? new String[0] : b;
        String[] us = norms(u);
        if (b == null) return us;
        String[] r = new String[b.length + us.length];
        System.arraycopy(b, 0, r, 0, b.length); System.arraycopy(us, 0, r, b.length, us.length);
        return r;
    }

    boolean hasTags(File f) { return tagsOf(f).length > 0; }

    /** diem khop: 0 = khong khop. Tu khoa trung ca cum > tien to > tu dong nghia cua chu de */
    int score(File f, String query) {
        boolean acc = accented(query);
        String q = k(low(query), acc);
        if (q.length() == 0) return 1;
        String[] tags = tagsOf(f);
        int best = 0;
        for (String t0 : tags) {
            String t = k(t0, acc);
            if (t.equals(q)) best = Math.max(best, 100);
            else if (t.startsWith(q) || (" " + t).contains(" " + q)) best = Math.max(best, 60);
        }
        if (best == 0) {   // tung tu cua cau tim deu phai co
            String[] ws = q.split(" ");
            if (ws.length > 1) {
                int ok = 0;
                for (String w : ws) { for (String t : tags) if ((" " + k(t, acc)).contains(" " + w)) { ok++; break; } }
                if (ok == ws.length) best = 50;
            }
        }
        if (best == 0) {   // "tuc" -> chu de Gian -> anh co tu "gian", "het"...
            for (Topic tp : topics) {
                boolean hit = false;
                for (String w0 : tp.words) { String w = k(w0, acc); if (w.equals(q) || (q.length() >= 3 && w.startsWith(q))) { hit = true; break; } }
                if (hit && inTopic(tags, tp)) { best = 30; break; }
            }
        }
        return best;
    }

    private static boolean inTopic(String[] tags, Topic tp) {
        for (String t : tags) for (String w : tp.words) if (t.equals(w) || (" " + t + " ").contains(" " + w + " ")) return true;
        return false;
    }

    boolean inTopic(File f, Topic tp) { return inTopic(tagsOf(f), tp); }

    /** loc + xep theo do khop (giu thu tu goc khi bang diem) */
    List<File> search(List<File> all, String query) {
        final HashMap<File, Integer> sc = new HashMap<File, Integer>();
        List<File> r = new ArrayList<File>();
        for (File f : all) { int s = score(f, query); if (s > 0) { sc.put(f, s); r.add(f); } }
        final HashMap<File, Integer> pos = new HashMap<File, Integer>();
        for (int i = 0; i < r.size(); i++) pos.put(r.get(i), i);
        Collections.sort(r, new Comparator<File>() { public int compare(File a, File b) {
            int d = sc.get(b) - sc.get(a); return d != 0 ? d : pos.get(a) - pos.get(b);
        }});
        return r;
    }

    List<File> topic(List<File> all, Topic tp) {
        List<File> r = new ArrayList<File>();
        for (File f : all) if (inTopic(f, tp)) r.add(f);
        return r;
    }

    /** chu de co it nhat 1 anh trong danh sach */
    List<Topic> topicsFor(List<File> all) {
        List<Topic> r = new ArrayList<Topic>();
        for (Topic tp : topics) for (File f : all) if (inTopic(f, tp)) { r.add(tp); break; }
        return r;
    }

    // ---------- emoji ----------
    private String[] emojiFor(String q, boolean acc) {
        if (acc) return emojiKw.get(q);
        for (Map.Entry<String, String[]> e : emojiKw.entrySet()) if (norm(e.getKey()).equals(q)) return e.getValue();
        return null;
    }

    /** emoji theo tu khoa tieng Viet (co dau / khong dau deu duoc) */
    List<String> emojis(String query) {
        boolean acc = accented(query);
        String q = k(low(query), acc);
        LinkedHashSet<String> r = new LinkedHashSet<String>();
        if (q.length() == 0) return new ArrayList<String>(r);
        String[] ex = emojiFor(q, acc);
        if (ex != null) Collections.addAll(r, ex);
        for (Map.Entry<String, String[]> e : emojiKw.entrySet()) {
            String kk = k(e.getKey(), acc);
            if (kk.startsWith(q) || (" " + kk).contains(" " + q)) Collections.addAll(r, e.getValue());
        }
        for (Topic tp : topics) for (String w : tp.words) if (k(w, acc).equals(q)) { String[] x = emojiKw.get(tp.words[0]); if (x != null) Collections.addAll(r, x); }
        return new ArrayList<String>(r);
    }

    // ---------- goi y khi go chu ----------
    /** emoji goi y cho tu vua go (chi khop tron tu / cum 2 tu, khong goi y lung tung) */
    String suggestEmoji(String prev, String word) {
        if (word == null || word.trim().length() < 2) return null;
        boolean acc = accented(word);
        String w = k(low(word), acc);
        if (prev != null && prev.trim().length() > 0) {
            String[] e2 = emojiFor(k(low(prev), acc || accented(prev)) + " " + w, acc || accented(prev));
            if (e2 != null) return pickUsed(e2);
        }
        String[] e = emojiFor(w, acc);
        return e == null ? null : pickUsed(e);
    }

    /** trong cac emoji hop y, uu tien cai nguoi dung hay chon */
    private synchronized String pickUsed(String[] es) {
        String best = es[0]; long bc = 0;
        for (String e : es) { long[] u = use.get("e:" + e); if (u != null && u[0] > bc) { bc = u[0]; best = e; } }
        return best;
    }

    /** cum tu de loc anh dong cho tu vua go; null neu khong co anh nao hop */
    String gifQuery(List<File> gifs, String prev, String word) {
        if (word == null || word.trim().length() < 2) return null;
        boolean acc = accented(word);
        String w = k(low(word), acc), wl = low(word);
        if (prev != null && prev.trim().length() > 0) {
            boolean a2 = acc || accented(prev);
            String two = k(low(prev), a2) + " " + k(wl, a2);
            for (File f : gifs) for (String t : tagsOf(f)) if (k(t, a2).equals(two)) return low(prev) + " " + wl;
        }
        for (File f : gifs) for (String t : tagsOf(f)) if (k(t, acc).equals(w)) return wl;
        for (Topic tp : topics) for (String x : tp.words) if (k(x, acc).equals(w)) { for (File f : gifs) if (inTopic(f, tp)) return wl; }
        return null;
    }

    // ---------- hay dung ----------
    synchronized void used(String key) {
        long[] u = use.get(key);
        if (u == null) { u = new long[2]; use.put(key, u); }
        u[0]++; u[1] = System.currentTimeMillis();
        dirty = true;
        saveSoon();
    }

    void usedFile(File f) { used("f:" + f.getName()); }
    void usedEmoji(String e) { used("e:" + e); }

    synchronized long count(File f) { long[] u = use.get("f:" + f.getName()); return u == null ? 0 : u[0]; }

    /** hay dung: diem = so lan dung, giam dan theo thoi gian (nua doi 14 ngay) */
    synchronized List<File> frequent(List<File> all) {
        final HashMap<File, Double> sc = new HashMap<File, Double>();
        long now = System.currentTimeMillis();
        List<File> r = new ArrayList<File>();
        for (File f : all) {
            long[] u = use.get("f:" + f.getName());
            if (u == null || u[0] <= 0) continue;
            double age = Math.max(0, now - u[1]) / 86400000.0;
            sc.put(f, u[0] * Math.pow(0.5, age / 14.0) + 0.5);
            r.add(f);
        }
        Collections.sort(r, new Comparator<File>() { public int compare(File a, File b) { return Double.compare(sc.get(b), sc.get(a)); } });
        return r;
    }

    private android.os.Handler h;
    private final Runnable saveR = new Runnable() { public void run() { flush(); } };
    private void saveSoon() {
        try {
            if (h == null) h = new android.os.Handler(android.os.Looper.getMainLooper());
            h.removeCallbacks(saveR); h.postDelayed(saveR, 1500);
        } catch (Throwable t) { flush(); }   // ngoai Android (kiem thu)
    }

    synchronized void flush() {
        if (!dirty) return;
        dirty = false;
        try {
            JSONObject j = new JSONObject();
            for (Map.Entry<String, long[]> e : use.entrySet()) j.put(e.getKey(), new org.json.JSONArray().put(e.getValue()[0]).put(e.getValue()[1]));
            write(useFile, j.toString());
        } catch (Throwable ignored) { }
    }

    /** xoa file -> bo tu khoa + dem cua no */
    synchronized void forget(File f) {
        if (user.remove(f.getName()) != null) setUserTags(f, null);
        if (use.remove("f:" + f.getName()) != null) { dirty = true; saveSoon(); }
    }
}
