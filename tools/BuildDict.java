import vn.hp.bskey.VnEngine;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Tao tu dien: vi_uni.txt (am tiet tan suat), vi_next.txt (am tiet tiep theo), en_uni.txt */
public class BuildDict {
    static boolean isViSyl(String s) {
        if (s.isEmpty() || s.length() > 7) return false;
        for (char c : s.toCharArray()) if (!VnEngine.isWordChar(c)) return false;
        return VnEngine.plausible(VnEngine.stripTone(s));
    }
    public static void main(String[] a) throws Exception {
        String dir = a[0], out = a[1];
        Map<String, Long> vi = new LinkedHashMap<>();
        for (String line : Files.readAllLines(Paths.get(dir, "vi_50k.txt"), StandardCharsets.UTF_8)) {
            String[] p = line.trim().split(" ");
            if (p.length != 2) continue;
            String w = p[0].toLowerCase(Locale.ROOT);
            if (!isViSyl(w)) continue;
            vi.merge(w, Long.parseLong(p[1]), Long::sum);
        }
        // them am tiet tu Viet74K chua co (tan suat thap)
        Map<String, Integer> pair = new HashMap<>();
        Set<String> extra = new HashSet<>();
        for (String line : Files.readAllLines(Paths.get(dir, "Viet74K.txt"), StandardCharsets.UTF_8)) {
            String l = line.trim().toLowerCase(Locale.ROOT);
            if (l.contains(",") ) l = l.substring(0, l.indexOf(','));
            String[] t = l.split("[ \\-]+");
            boolean ok = true;
            for (String s : t) if (!isViSyl(s)) { ok = false; break; }
            if (!ok) continue;
            for (String s : t) if (!vi.containsKey(s)) extra.add(s);
            for (int i = 0; i + 1 < t.length; i++) pair.merge(t[i] + " " + t[i + 1], 1, Integer::sum);
        }
        for (String s : extra) vi.put(s, 1L);
        List<Map.Entry<String, Long>> l = new ArrayList<>(vi.entrySet());
        l.sort((x, y) -> Long.compare(y.getValue(), x.getValue()));
        try (Writer w = new OutputStreamWriter(new FileOutputStream(out + "/vi_uni.txt"), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, Long> e : l) w.write(e.getKey() + "\t" + e.getValue() + "\n");
        }
        // vi_next: moi am tiet -> toi da 12 am tiet tiep theo, xep theo (so tu ghep * log tan suat)
        Map<String, List<String>> next = new HashMap<>();
        for (String k : pair.keySet()) { String[] p = k.split(" "); next.computeIfAbsent(p[0], z -> new ArrayList<>()).add(p[1]); }
        int n = 0;
        try (Writer w = new OutputStreamWriter(new FileOutputStream(out + "/vi_next.txt"), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, List<String>> e : next.entrySet()) {
                final String s1 = e.getKey();
                List<String> c = e.getValue();
                c.sort((x, y) -> Double.compare(score(vi, pair, s1, y), score(vi, pair, s1, x)));
                if (c.size() > 12) c = c.subList(0, 12);
                w.write(s1 + "\t" + String.join(" ", c) + "\n"); n++;
            }
        }
        int en = 0;
        try (Writer w = new OutputStreamWriter(new FileOutputStream(out + "/en_uni.txt"), StandardCharsets.UTF_8)) {
            for (String line : Files.readAllLines(Paths.get(dir, "en_50k.txt"), StandardCharsets.UTF_8)) {
                String[] p = line.trim().split(" ");
                if (p.length != 2 || !p[0].matches("[a-z']+") || p[0].length() > 18) continue;
                w.write(p[0] + "\t" + p[1] + "\n");
                if (++en >= 30000) break;
            }
        }
        System.out.println("vi=" + l.size() + " next=" + n + " en=" + en);
    }
    static double score(Map<String, Long> vi, Map<String, Integer> pair, String a, String b) {
        return pair.get(a + " " + b) * 2 + Math.log(1 + vi.getOrDefault(b, 1L));
    }
}
