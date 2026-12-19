package vn.hp.bskey;
import java.util.*;
/** Gia lap go khong dau tung tu nhu BsIME.runCommit (cua so 5 tu, tu sau sua tu truoc). */
public class StreamT {
  public static void main(String[] a) throws Exception {
    Lexicon lex = Lexicon.fromDir(new java.io.File(a[0]), false);
    NgramLM lm = lex.lm;
    VnEngine nm = new VnEngine(); nm.modernTone = false;
    int ok = 0, tot = 0, sok = 0;
    for (String s : LmT.CHAT) {
      String[] gold = s.split(" ");
      List<String> outText = new ArrayList<String>();
      List<String> rt = new ArrayList<String>(), ro = new ArrayList<String>();
      String c2 = "", c1 = "", p2 = "", p1 = "", rc2 = "", rc1 = "";
      List<String> pre = new ArrayList<String>(); List<String[]> preCtx = new ArrayList<String[]>();
      for (String g : gold) {
        String w = Lexicon.strip(nm.normalize(g));
        String fin = w;
        if (rt.isEmpty()) {
          Object[] r = lm.restore(p2, p1, w);
          boolean valid = lex.vi.containsKey(w);
          if (r != null && !(valid && (Float) r[1] < 3f)) {
            rc2 = p2; rc1 = p1;
            if (!pre.isEmpty()) { rc2 = preCtx.get(0)[0]; rc1 = preCtx.get(0)[1]; rt.addAll(pre); ro.addAll(pre); pre.clear(); preCtx.clear(); }
          }
          else {
            fin = r == null ? w : (valid ? w : (String) r[0]); outText.add(fin);
            if (valid && fin.equals(w)) { pre.add(w); preCtx.add(new String[]{p2, p1}); if (pre.size() > 3) { pre.remove(0); preCtx.remove(0); } } else { pre.clear(); preCtx.clear(); }
            p2 = p1; p1 = fin; continue;
          }
        }
        while (rt.size() >= 5) { rc2 = rc1; rc1 = ro.get(0); rt.remove(0); ro.remove(0); }
        String[] ty = new String[rt.size() + 1];
        for (int i = 0; i < rt.size(); i++) ty[i] = rt.get(i);
        ty[rt.size()] = w;
        String[] out = lm.restoreRun(rc2, rc1, ty, null);
        int base = outText.size() - rt.size();
        for (int i = 0; i < rt.size(); i++) { ro.set(i, out[i]); outText.set(base + i, out[i]); }
        rt.add(w); ro.add(out[rt.size() - 1]); outText.add(out[rt.size() - 1]);
        p2 = p1; p1 = out[rt.size() - 1];
      }
      boolean all = true;
      for (int i = 0; i < gold.length; i++) { tot++; if (outText.get(i).equals(nm.normalize(gold[i]))) ok++; else all = false; }
      if (all) sok++; else System.out.println("  " + s + " -> " + String.join(" ", outText));
    }
    System.out.printf("go lien khong dau: %d/%d tu dung (%.1f%%), %d/%d cau dung tron%n", ok, tot, 100.0 * ok / tot, sok, LmT.CHAT.length);
  }
}
