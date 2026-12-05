package vn.hp.bskey;

import android.content.Context;
import android.content.SharedPreferences;

/** Cai dat cua ban phim, doc lai moi lan ban phim hien len */
public final class Prefs {
    public static final String FILE = "bskey_prefs";
    public boolean vietnamese = true;      // VI hay EN
    public int method = VnEngine.TELEX;
    public boolean modernTone = true;
    public boolean spell = true;
    public boolean doubleSpace = true;
    public boolean autoCap = true;
    public boolean sound = true;
    public boolean vibrate = true;
    public int vibStrength = 1;            // 0 nhe 1 vua 2 manh
    public boolean preview = false;
    public boolean rgb = false;            // den RGB kieu gaming
    public boolean glow = true;            // hieu ung phat sang khi nhan
    public boolean numberRow = false;
    public int heightLevel = 1;            // 0 thap 1 vua 2 cao
    public int theme = 0;                  // 0 bo phim anh HP, 1 Black Shark ve code, 2 toi don gian, 3 sang
    public int accent = 0;                 // 0 xanh BS, 1 cyan, 2 do, 3 tim, 4 cam
    public String recentEmoji = "";
    public boolean suggest = true;         // goi y tu
    public boolean autoCorrect = true;     // tu sua loi
    public boolean addTones = true;        // tu them dau cho tu go khong dau (khong -> không)
    public boolean predictNext = true;     // goi y tu tiep theo
    public boolean learn = true;           // hoc tu cua toi
    public int effect = 0;                 // (cu) giu de chuyen doi
    public int fxLetter = 0, fxFunc = 1;   // hieu ung phim chu / phim chuc nang + space (chi so FX_NAMES)                 // 0 tia dien + vong sang, 1 vong sang, 2 tia dien, 3 tat
    public boolean autoUpdate = true;
    public boolean intro = true;           // hieu ung mo ban phim
    public boolean swipe = true, swipeTrail = true;   // go vuot, hien vet vuot
    public int oneHand = 0;                // 0 tat, 1 trai, 2 phai
    public String tools = "";            // thu tu cong cu tren thanh (ma hanh dong, cach nhau dau phay)
    public float introSec = 0.005f;        // thoi luong hieu ung mo (giay), nguoi dung tu nhap
    public int heightPct = 100;            // chieu cao ban phim (70-140%)
    public boolean floating = false;       // ban phim noi
    public int floatX = -1, floatY = -1;   // vi tri ban phim noi (px)
    public int floatWidthPct = 88;
    public int fxSizeL = 100, fxSizeF = 100;   // kich thuoc hieu ung (%) phim chu / chuc nang
    public int echoMode = 0;              // o xem chu dang nhap: 0 tu dong (ngang/game), 1 luon, 2 tat
    public int landFit = 0;                // AKUMA man hinh ngang: 0 keo gian du anh, 1 giu ti le (can giua)
    public boolean bgOn = false;           // anh nen tu thu vien
    public String bgP = "", bgL = "";      // vung cat (ti le 0..1 tren anh goc) cho man doc / ngang
    public int bgDim = 25;                 // do toi phu len anh nen (%)
    public long bgVer = 0;

    public static SharedPreferences sp(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public static Prefs load(Context c) {
        SharedPreferences p = sp(c);
        Prefs r = new Prefs();
        r.vietnamese = p.getBoolean("vi", true);
        r.method = p.getInt("method", VnEngine.TELEX);
        r.modernTone = p.getBoolean("modern", true);
        r.spell = p.getBoolean("spell", true);
        r.doubleSpace = p.getBoolean("dsp", true);
        r.autoCap = p.getBoolean("autocap", true);
        r.sound = p.getBoolean("sound", true);
        r.vibrate = p.getBoolean("vib", true);
        r.vibStrength = p.getInt("vibs", 1);
        r.preview = p.getBoolean("preview", false);
        r.rgb = p.getBoolean("rgb", false);
        r.glow = p.getBoolean("glow", true);
        r.numberRow = p.getBoolean("numrow", false);
        r.heightLevel = p.getInt("height", 1);
        r.theme = p.getInt("theme", 0);
        r.accent = p.getInt("accent", 0);
        r.recentEmoji = p.getString("recent", "");
        r.suggest = p.getBoolean("suggest", true);
        r.autoCorrect = p.getBoolean("autocorrect", true);
        r.addTones = p.getBoolean("addtones", true);
        r.predictNext = p.getBoolean("predict", true);
        r.learn = p.getBoolean("learn", true);
        r.effect = p.getInt("effect", 0);
        if (p.contains("fxl")) { r.fxLetter = clampFx(p.getInt("fxl", 0)); r.fxFunc = clampFx(p.getInt("fxf", 1)); }
        else { // chuyen tu kieu cu (1 lua chon chung)
            int e = r.effect;
            r.fxLetter = e == 1 ? 1 : e == 3 ? FX_OFF : e >= 4 && e <= 8 ? e - 2 : e == 9 ? 7 : 0;
            r.fxFunc = e == 2 ? 0 : e == 3 ? FX_OFF : e >= 4 && e <= 8 ? e - 2 : e == 9 ? 7 : 1;
        }
        r.autoUpdate = p.getBoolean("autoupdate", true);
        r.intro = p.getBoolean("intro", true);
        r.tools = p.getString("tools", "");
        r.swipe = p.getBoolean("swipe", true); r.swipeTrail = p.getBoolean("swipetrail", true);
        r.oneHand = p.getInt("onehand", 0);
        r.introSec = clampSec(p.getFloat("introsec", 0.005f));
        r.heightPct = p.getInt("hpct", 100);
        r.floating = p.getBoolean("floating", false);
        r.floatX = p.getInt("fx", -1); r.floatY = p.getInt("fy", -1);
        r.floatWidthPct = p.getInt("fw", 88);
        r.landFit = p.getInt("landfit", 0);
        r.echoMode = p.getInt("echo", 0);
        r.fxSizeL = clampSize(p.getInt("fxsl", 100)); r.fxSizeF = clampSize(p.getInt("fxsf", 100));
        r.bgOn = p.getBoolean("bg_on", false);
        r.bgP = p.getString("bg_p", ""); r.bgL = p.getString("bg_l", "");
        int[] dims = {0, 15, 25, 40, 55};
        r.bgDim = dims[Math.max(0, Math.min(dims.length - 1, p.getInt("bg_dimi", 2)))];
        r.bgVer = p.getLong("bg_ver", 0);
        return r;
    }

    public static float clampSec(float v) { return v != v ? 0.005f : Math.max(0.001f, Math.min(10f, v)); }

    /** danh sach hieu ung dung chung cho phim chu va phim chuc nang/space */
    public static final String[] FX_NAMES = {"Tia điện", "Vòng sáng", "Sấm sét", "Đầu lâu", "Lửa", "Ma pháp trận", "Glitch", "Sakuga ドン!", "Tắt", "Phi tiêu", "Sương máu", "Chữ vạn 卍", "Phật Như Lai vàng kim"};
    public static final int FX_OFF = 8;
    /** thu tu hien khi bam doi (Tat de cuoi) */
    public static final int[] FX_ORDER = {0, 1, 2, 3, 4, 5, 6, 7, 9, 10, 11, 12, 8};
    /** "l,t,r,b" -> mang 4 so, null neu sai */
    static float[] rect4(String s) {
        try { String[] a = s.split(","); if (a.length != 4) return null; float[] r = new float[4]; for (int i = 0; i < 4; i++) r[i] = Float.parseFloat(a[i]); return r[2] > r[0] && r[3] > r[1] ? r : null; } catch (Throwable t) { return null; }
    }
    static final int FXS_MIN = 40, FXS_MAX = 250;
    static int clampSize(int v) { return Math.max(FXS_MIN, Math.min(FXS_MAX, v)); }
    static int clampFx(int v) { return v < 0 || v >= FX_NAMES.length ? 0 : v; }
    /** chi so FX_NAMES -> loai hieu ung FxExtra (0 = Fx goc) */
    static int fxKind(int i) { return i >= 2 && i <= 6 ? i + 2 : i >= 9 && i <= 12 ? i + 1 : 0; }

    public static final int[] ACCENTS = {0xFF3DDC84, 0xFF22D3EE, 0xFFFF3B5C, 0xFFB26BFF, 0xFFFF9F1C};
    public static final String[] ACCENT_NAMES = {"Xanh Black Shark", "Xanh ngọc", "Đỏ", "Tím", "Cam"};
}
