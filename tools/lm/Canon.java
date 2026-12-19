package vn.hp.bskey;
import java.io.*;
/** uni_raw.tsv -> canon.tsv: tu goc \t dang chuan (dat dau kieu cu) \t loai (v = am tiet Viet, e = khac) */
public class Canon {
  public static void main(String[] a) throws Exception {
    VnEngine n = new VnEngine(); n.modernTone = false;
    BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(a[0]), "UTF-8"));
    PrintWriter o = new PrintWriter(new OutputStreamWriter(new FileOutputStream(a[1]), "UTF-8"));
    String l;
    while ((l = r.readLine()) != null) {
      int t = l.indexOf('\t'); String w = l.substring(0, t);
      boolean letters = true; for (int i = 0; i < w.length(); i++) { char c = w.charAt(i); if (!(c >= 'a' && c <= 'z') && !(c == 'đ') && !VnEngine.isVowel(c)) { letters = false; break; } }
      String kind = "e", cw = w;
      if (w.equals("<num>")) kind = "n";
      else if (letters && VnEngine.plausible(w)) { cw = n.normalize(w); kind = Lexicon.hasMarks(w) ? "v" : "p"; }
      else if (!w.matches("[a-z]+")) kind = "x";
      o.println(w + "\t" + cw + "\t" + kind + "\t" + l.substring(t + 1));
    }
    o.close();
  }
}
