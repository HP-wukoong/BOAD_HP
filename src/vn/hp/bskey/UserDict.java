package vn.hp.bskey;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Du lieu tu hoc: tan suat tu va cap tu nguoi dung hay go. Luu trong bo nho rieng cua ung dung. */
public final class UserDict {
    private static UserDict instance;
    private final HashMap<String, Integer> words = new HashMap<String, Integer>();
    private final HashMap<String, HashMap<String, Integer>> next = new HashMap<String, HashMap<String, Integer>>();
    private final File file;
    private int dirty;

    public static synchronized UserDict get(Context c) {
        if (instance == null) instance = new UserDict(new File(c.getFilesDir(), "learn.txt"));
        return instance;
    }

    private UserDict(File f) {
        file = f;
        try {
            if (!f.exists()) return;
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split("\t");
                if (p.length == 3 && p[0].equals("w")) words.put(p[1], Integer.parseInt(p[2]));
                else if (p.length == 4 && p[0].equals("b")) bucket(p[1]).put(p[2], Integer.parseInt(p[3]));
            }
            r.close();
        } catch (Throwable ignored) { }
    }

    private HashMap<String, Integer> bucket(String a) {
        HashMap<String, Integer> m = next.get(a);
        if (m == null) { m = new HashMap<String, Integer>(); next.put(a, m); }
        return m;
    }

    public synchronized int count(String w) { Integer c = words.get(w.toLowerCase(Locale.ROOT)); return c == null ? 0 : c; }

    public synchronized int bigram(String a, String b) {
        HashMap<String, Integer> m = next.get(a.toLowerCase(Locale.ROOT));
        if (m == null) return 0;
        Integer c = m.get(b.toLowerCase(Locale.ROOT));
        return c == null ? 0 : c;
    }

    /** hoc mot tu vua go (va tu dung truoc no) */
    public synchronized void learn(String prev, String w, int weight) {
        if (w == null) return;
        String lw = w.toLowerCase(Locale.ROOT);
        if (lw.length() == 0 || lw.length() > 30) return;
        for (int i = 0; i < lw.length(); i++) if (!VnEngine.isWordChar(lw.charAt(i)) && lw.charAt(i) != '\'') return;
        Integer c = words.get(lw);
        words.put(lw, (c == null ? 0 : c) + weight);
        if (prev != null && prev.length() > 0) {
            HashMap<String, Integer> m = bucket(prev.toLowerCase(Locale.ROOT));
            Integer b = m.get(lw);
            m.put(lw, (b == null ? 0 : b) + weight);
        }
        dirty++;
        if (words.size() > 8000) prune();
    }

    public synchronized void forget(String w) { words.remove(w.toLowerCase(Locale.ROOT)); dirty++; }

    private void prune() {
        Iterator<Map.Entry<String, Integer>> it = words.entrySet().iterator();
        while (it.hasNext()) if (it.next().getValue() <= 1) it.remove();
        Iterator<Map.Entry<String, HashMap<String, Integer>>> jt = next.entrySet().iterator();
        while (jt.hasNext()) {
            HashMap<String, Integer> m = jt.next().getValue();
            Iterator<Map.Entry<String, Integer>> kt = m.entrySet().iterator();
            while (kt.hasNext()) if (kt.next().getValue() <= 1) kt.remove();
            if (m.isEmpty()) jt.remove();
        }
    }

    /** tu da hoc co dang bo dau bat dau bang sw va khop dau da go */
    public synchronized List<String> prefix(String sw, String typed, int max) {
        List<String> r = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : words.entrySet()) {
            if (e.getValue() < 2) continue;
            String w = e.getKey();
            if (Lexicon.strip(w).startsWith(sw) && Lexicon.consistent(typed, w)) { r.add(w); if (r.size() >= max) break; }
        }
        return r;
    }

    public synchronized List<String[]> nextOf(String a, int max) {
        List<String[]> r = new ArrayList<String[]>();
        HashMap<String, Integer> m = next.get(a);
        if (m == null) return r;
        ArrayList<Map.Entry<String, Integer>> l = new ArrayList<Map.Entry<String, Integer>>(m.entrySet());
        for (int i = 1; i < l.size(); i++) for (int j = i; j > 0 && l.get(j).getValue() > l.get(j - 1).getValue(); j--) { Map.Entry<String, Integer> x = l.get(j); l.set(j, l.get(j - 1)); l.set(j - 1, x); }
        for (Map.Entry<String, Integer> e : l) { if (e.getValue() < 2) continue; r.add(new String[]{e.getKey(), String.valueOf(Math.min(6, e.getValue()))}); if (r.size() >= max) break; }
        return r;
    }

    public synchronized int size() { return words.size(); }

    public synchronized void clear() { words.clear(); next.clear(); dirty++; save(); }

    public synchronized void saveIfDirty() { if (dirty > 0) save(); }

    private void save() {
        try {
            File tmp = new File(file.getPath() + ".tmp");
            Writer w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8");
            for (Map.Entry<String, Integer> e : words.entrySet()) w.write("w\t" + e.getKey() + "\t" + e.getValue() + "\n");
            for (Map.Entry<String, HashMap<String, Integer>> e : next.entrySet())
                for (Map.Entry<String, Integer> b : e.getValue().entrySet()) w.write("b\t" + e.getKey() + "\t" + b.getKey() + "\t" + b.getValue() + "\n");
            w.close();
            tmp.renameTo(file);
            dirty = 0;
        } catch (Throwable ignored) { }
    }
}
