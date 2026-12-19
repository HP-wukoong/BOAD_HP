package vn.hp.bskey;
import java.io.*;
import java.util.*;
/** Do chinh xac tu them dau theo ngu canh + toc do. java LmT vi_lm.bin [file_cau] */
public class LmT {
  static final String[] CHAT = {
    "tôi đang đi ăn cơm với bạn", "được không em", "anh có rảnh không", "hôm nay trời đẹp quá",
    "mai mình đi chơi nhé", "em đã ăn cơm chưa", "cảm ơn bạn rất nhiều", "chúc mừng sinh nhật",
    "tôi yêu bạn", "bạn đang làm gì đó", "mình sẽ gọi lại sau", "đi học về chưa con",
    "chiều nay họp lúc mấy giờ", "gửi giúp mình file báo cáo", "xe bị hỏng giữa đường rồi",
    "tối nay ăn gì đây", "bao giờ bạn về quê", "con mèo nhà tôi rất dễ thương", "tôi không biết nữa",
    "học sinh phải đến trường đúng giờ", "giáo viên dạy lý thuyết lái xe", "sát hạch bằng lái xe mô tô",
    "ngày mai trời có mưa không", "bạn có muốn uống cà phê không", "đường về nhà rất xa",
    "tôi đã gửi tiền cho anh rồi", "chị ơi cho em hỏi chút", "điện thoại hết pin rồi",
    "việt nam là một đất nước xinh đẹp", "hà nội mùa thu rất đẹp"};
  public static void main(String[] a) throws Exception {
    long t0 = System.nanoTime();
    if (System.getProperty("w") != null) { NgramLM.AD_W = Float.parseFloat(System.getProperty("w")); NgramLM.AD_CAP = Float.parseFloat(System.getProperty("cap")); }
    NgramLM lm = new NgramLM(new FileInputStream(a[0]), null);
    if (a.length > 2) { java.util.HashMap<String,Integer> ch = new java.util.HashMap<String,Integer>(); BufferedReader r0 = new BufferedReader(new InputStreamReader(new FileInputStream(a[2]), "UTF-8")); String l0; VnEngine n0 = new VnEngine(); n0.modernTone = false; while ((l0 = r0.readLine()) != null) { int t = l0.indexOf('\t'); if (t > 0) ch.put(n0.normalize(l0.substring(0, t)), Integer.parseInt(l0.substring(t + 1).trim())); } lm.setChatPrior(ch); System.out.println("co uu tien van noi"); }
    boolean vit = System.getProperty("vit") != null;
    if (System.getProperty("nn") != null) { lm.nn = new NeuralDiac(new FileInputStream(System.getProperty("nn"))); NgramLM.BETA = Float.parseFloat(System.getProperty("beta", "1")); System.out.println("co no-ron, beta=" + NgramLM.BETA);
      String[] tw = {"toi","yeu","ban"}; float[][] q = lm.nn.encode(tw); float[] s = lm.nn.score(q[2], lm.candidates("ban")); StringBuilder sb = new StringBuilder(); int[] cs = lm.candidates("ban"); for (int i = 0; i < cs.length; i++) sb.append(lm.words[cs[i]]).append('=').append(String.format("%.3f", s[i])).append(' '); System.out.println("nn 'toi yeu ban'[2]: " + sb); }
    System.out.println("nap: " + (System.nanoTime() - t0) / 1000000 + " ms, V=" + lm.V);
    List<String> sents = new ArrayList<String>(Arrays.asList(CHAT));
    int chatN = sents.size();
    if (a.length > 1) { BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(a[1]), "UTF-8")); String l; while ((l = r.readLine()) != null) sents.add(l.trim()); }
    int ok = 0, tot = 0, okC = 0, totC = 0, sOk = 0; long calls = 0, ns = 0;
    VnEngine nm = new VnEngine(); nm.modernTone = false;
    for (int si = 0; si < sents.size(); si++) {
      String[] w = sents.get(si).split(" ");
      if (vit) {   // ca cau (Viterbi, co tu phia sau)
        String[] pl = new String[w.length], gold = new String[w.length];
        for (int i = 0; i < w.length; i++) { gold[i] = nm.normalize(w[i]); pl[i] = Lexicon.strip(gold[i]); }
        long s = System.nanoTime(); String[] got = lm.restoreRun("", "", pl, null); ns += System.nanoTime() - s; calls += w.length;
        boolean all = true; StringBuilder out = new StringBuilder();
        for (int i = 0; i < w.length; i++) { boolean g = got[i].equals(gold[i]); if (g) ok++; else all = false; tot++; if (si < chatN) { totC++; if (g) okC++; } out.append(got[i]).append(' '); }
        if (all) sOk++;
        if (si < chatN && !all) System.out.println("  " + sents.get(si) + "  ->  " + out.toString().trim());
        continue;
      }
      String p2 = "", p1 = ""; boolean all = true; StringBuilder out = new StringBuilder();
      for (String x : w) {
        x = nm.normalize(x);
        String plain = Lexicon.strip(x);
        long s = System.nanoTime();
        Object[] r = lm.restore(p2, p1, plain);
        ns += System.nanoTime() - s; calls++;
        String got = r == null ? plain : (String) r[0];
        boolean good = got.equals(x);
        if (good) ok++; else all = false;
        tot++;
        if (si < chatN) { totC++; if (good) okC++; }
        out.append(got).append(' ');
        p2 = p1; p1 = got;
      }
      if (all) sOk++;
      if (si < chatN && !all) System.out.println("  " + sents.get(si) + "  ->  " + out.toString().trim());
    }
    System.out.printf("tu dung: chat %d/%d (%.1f%%), tat ca %d/%d (%.1f%%), cau dung tron %d/%d, %.1f us/tu%n",
      okC, totC, 100.0 * okC / totC, ok, tot, 100.0 * ok / tot, sOk, sents.size(), ns / 1000.0 / calls);
    t0 = System.nanoTime();
    System.out.println("doan sau 'tôi đang': " + lm.next("tôi", "đang", 6, true) + "  sau 'cảm ơn': " + lm.next("cảm", "ơn", 6, true) + "  (" + (System.nanoTime() - t0) / 1000 + " us)");
  }
}
