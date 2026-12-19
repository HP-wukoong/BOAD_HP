package vn.hp.bskey;
/** Kiem tra bo cuc hang duoi + vung cham thich ung (logic thuan). */
public class LayoutT {
  static int fail = 0;
  static void ok(boolean c, String m) { if (!c) { fail++; System.out.println("FAIL " + m); } else System.out.println("ok   " + m); }
  static float sum(float[] w) { float s = 0; for (float x : w) s += x; return s; }
  public static void main(String[] a) {
    BottomLayout b = new BottomLayout();
    ok(!b.custom() && Math.abs(sum(b.w) - 10) < 1e-3, "mac dinh tong 10, chua tuy chinh");
    ok(b.moveBoundary(2, 0.5f) && b.custom(), "keo vach phay|space");
    ok(Math.abs(sum(b.w) - 10) < 1e-3, "tong van 10 sau khi keo");
    for (int i = 0; i < 50; i++) b.moveBoundary(2, 0.3f);
    ok(b.w[3] >= BottomLayout.MIN_SPACE - 1e-3, "space khong nho hon toi thieu: " + b.w[3]);
    for (int i = 0; i < 50; i++) b.moveBoundary(0, -0.3f);
    ok(b.w[0] >= BottomLayout.MIN_W - 1e-3, "phim khac khong nho hon toi thieu: " + b.w[0]);
    b.swap(0, 6);
    ok(b.ids[0].equals("enter") && b.ids[6].equals("s0"), "doi cho enter <-> nut 1");
    b.hs = 1.3f;
    BottomLayout c = BottomLayout.decode(b.encode());
    ok(java.util.Arrays.equals(c.ids, b.ids) && Math.abs(c.hs - 1.3f) < 0.01f && Math.abs(sum(c.w) - 10) < 0.01f, "luu / doc lai: " + b.encode());
    ok(!BottomLayout.decode("rac|1").custom() && !BottomLayout.decode(null).custom(), "chuoi hong -> mac dinh");
    ok(!BottomLayout.decode("s0:1,s0:1,comma:1,space:3,dot:1,s2:1,enter:2|1").custom(), "trung id -> mac dinh");
    // hang chu: keo vach giu nguyen tong do rong, luu/doc lai
    BottomLayout r = new BottomLayout();
    float[] slot = {116,116,116,116,116,116,116,116,116,116};
    ok(r.moveRowBoundary(0, 3, 20, slot) && r.custom(), "keo vach hang qwerty");
    float tw = 0; for (int i = 0; i < 10; i++) tw += r.rs[0][i] * slot[i];
    ok(Math.abs(tw - 1160) < 0.01f, "tong do rong hang khong doi: " + tw);
    ok(!r.moveRowBoundary(0, 3, 5000, slot), "khong cho keo qua gioi han");
    r.rh[1] = 1.2f;
    BottomLayout r2 = BottomLayout.decode(r.encode());
    ok(Math.abs(r2.rs[0][3] - r.rs[0][3]) < 0.01f && Math.abs(r2.rh[1] - 1.2f) < 0.01f, "luu / doc hang chu: " + r.encode());
    ok(!BottomLayout.decode(new BottomLayout().encode()).custom(), "mac dinh van la mac dinh sau luu");
    ok(!BottomLayout.decode("s0:1.2,s1:1.1,comma:0.95,space:3.5,dot:0.95,s2:1.1,enter:1.2|1").custom(), "chuoi ban cu doc duoc");
    // vung cham: bam lech phai deu tay -> hoc duoc
    TouchModel t = new TouchModel();
    long now = 0;
    for (int i = 0; i < 40; i++) { t.tap('a', 0.3f, 0.1f, now); now += 2000; }
    t.commitIfDue(now, true);
    ok(Math.abs(t.offX('a') - 0.3f) < 0.02f && Math.abs(t.offY('a') - 0.1f) < 0.02f, "hoc do lech phim a: " + t.offX('a') + "," + t.offY('a'));
    ok(t.offX('s') == 0, "phim chua du mau -> khong doi");
    // go roi xoa ngay -> khong hoc
    TouchModel u = new TouchModel(); now = 0;
    for (int i = 0; i < 30; i++) { u.tap('e', -0.5f, 0, now); u.deleted(now + 300); now += 2000; }
    u.commitIfDue(now, true);
    ok(u.offX('e') == 0, "lan go bi xoa ngay khong duoc hoc");
    TouchModel v = new TouchModel(); v.decode(t.encode());
    ok(Math.abs(v.offX('a') - t.offX('a')) < 0.002f, "luu / doc model");
    for (int i = 0; i < 40; i++) { t.tap('a', 0.9f, 0, now); now += 2000; }
    ok(t.offX('a') <= TouchModel.MAX_OFF, "cham qua xa khong lam lech qua muc");
    System.out.println("fail=" + fail);
    if (fail > 0) System.exit(1);
  }
}
