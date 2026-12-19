package vn.hp.bskey;
import java.io.File;
import java.util.*;
/** Kiem tra tim / chu de / goi y cua SmartIndex tren du lieu that (assets). */
public class SmartT {
  static int fail = 0;
  static void ok(boolean c, String m) { if (!c) { fail++; System.out.println("FAIL " + m); } else System.out.println("ok   " + m); }
  public static void main(String[] a) throws Exception {
    final File as = new File(a[0]);
    File tmp = java.nio.file.Files.createTempDirectory("smt").toFile();
    SmartIndex s = new SmartIndex(new SmartIndex.Src() { public java.io.InputStream open(String p) throws Exception { return new java.io.FileInputStream(new File(as, p)); } }, tmp);
    List<File> gifs = new ArrayList<File>();
    for (String n : new File(as, "gifs").list()) gifs.add(new File(tmp, "g_" + n));
    Collections.sort(gifs);
    ok(s.topics.size() == 12, "12 chu de");
    List<File> r = s.search(gifs, "ngau");
    ok(r.size() >= 5 && r.get(0).getName().matches("g_meo2?_\\d+\\.webp"), "tim 'ngau' (khong dau) -> " + r.size());
    ok(s.search(gifs, "ngầu").size() == r.size(), "co dau = khong dau");
    ok(s.search(gifs, "tức").size() > 0, "tu dong nghia 'tức' -> chu de Gian: " + s.search(gifs, "tức").size());
    ok(s.search(gifs, "chuối").size() >= 3, "tim 'chuối': " + s.search(gifs, "chuối").size());
    ok(s.search(gifs, "xyzabc").isEmpty(), "khong khop -> rong");
    ok(s.emojis("cười").get(0).equals("😂"), "emoji 'cười' -> 😂");
    ok(s.suggestEmoji(null, "buồn") != null, "goi y emoji 'buồn' = " + s.suggestEmoji(null, "buồn"));
    ok(s.suggestEmoji(null, "và") == null, "khong goi y voi tu thuong 'và'");
    ok(s.suggestEmoji("cảm", "ơn") != null, "cum 2 tu 'cảm ơn' -> " + s.suggestEmoji("cảm", "ơn"));
    ok("ngầu".equals(s.gifQuery(gifs, null, "ngầu")), "goi y GIF cho ngầu");
    ok(s.gifQuery(gifs, null, "bàn") == null, "khong goi y GIF cho 'bàn' (khac 'bắn')");
    ok(s.gifQuery(gifs, null, "bắn") != null, "goi y GIF cho 'bắn'");
    ok(s.gifQuery(gifs, null, "ban") != null, "go khong dau 'ban' van ra");
    ok(s.suggestEmoji(null, "gà") != null && s.suggestEmoji(null, "ga") != null, "emoji 'gà'/'ga'");
    for (SmartIndex.Topic t : s.topics) ok(!s.topic(gifs, t).isEmpty(), "chu de " + t.label + ": " + s.topic(gifs, t).size());
    File f = gifs.get(3);
    s.setUserTags(f, "sếp, họp hành");
    ok(s.search(gifs, "sep").contains(f), "tu khoa nguoi dung gan");
    s.usedFile(gifs.get(5)); s.usedFile(gifs.get(5)); s.usedFile(gifs.get(9));
    List<File> fr = s.frequent(gifs);
    ok(fr.size() == 2 && fr.get(0).equals(gifs.get(5)), "hay dung xep theo so lan");
    ok("mèo ngầu".equals(SmartIndex.guessTags("mèo_ngầu.mov")), "doan tu khoa tu ten file: " + SmartIndex.guessTags("mèo_ngầu.mov"));
    ok(SmartIndex.guessTags("IMG_0E01.MOV") == null, "bo ten may dat san");
    System.out.println("fail=" + fail);
    if (fail > 0) System.exit(1);
  }
}
