package vn.hp.bskey;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.RectF;

import java.io.InputStream;
import java.util.HashMap;

/**
 * Bo phim anh "HP" (assets/skin): nen ban phim 1216x940, khuon phim, ky tu PNG phat sang,
 * nhan chuc nang va anh man mo ban phim. Toa do lay tu toa_do_phim.json cua bo phim.
 */
final class Skin {
    static final float BW = 1216f, BH = 940f, TOOLBAR = 150f;
    static final float INTRO_W = 1310f, INTRO_H = 1200f, RING_X = 675f, RING_Y = 570f, RING_R = 160f, SEAM_X = 677f;

    private static final String[] BOX = {
        "q", "35,186,96,150", "w", "152,186,96,150", "e", "268,186,96,150", "r", "385,186,96,150", "t", "501,186,96,150",
        "y", "618,186,96,150", "u", "735,186,96,150", "i", "851,186,96,150", "o", "968,186,96,150", "p", "1084,186,96,150",
        "a", "93,374,96,150", "s", "210,374,96,150", "d", "326,374,96,150", "f", "443,374,96,150", "g", "560,374,96,150",
        "h", "676,374,96,150", "j", "793,374,96,150", "k", "909,374,96,150", "l", "1026,374,96,150",
        "z", "210,562,96,150", "x", "326,562,96,150", "c", "443,562,96,150", "v", "560,562,96,150", "b", "676,562,96,150",
        "n", "793,562,96,150", "m", "909,562,96,150",
        "shift", "40,575,140,130", "so_123", "40,760,140,140", "ky_hieu", "190,750,140,150", "dau_phay", "338,748,104,150",
        "space", "452,748,310,150", "dau_cham", "776,748,104,150", "doi_ngon_ngu", "888,750,140,150", "enter", "1036,760,140,140",
        "xoa", "1036,575,140,130", "top_logo", "55,30,120,95", "top_1", "270,45,85,75", "top_2", "475,45,80,75",
        "top_3", "665,45,80,75", "top_4", "865,45,80,75", "top_an", "1040,30,120,95"};

    private static final HashMap<String, float[]> boxes = new HashMap<String, float[]>();
    static {
        for (int i = 0; i < BOX.length; i += 2) {
            String[] p = BOX[i + 1].split(",");
            boxes.put(BOX[i], new float[]{Float.parseFloat(p[0]), Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
        }
    }

    /** o cua phim tren nen (toa do anh goc) -> toa do view */
    /** o phim goc tren anh nen 1216x940: {x, y, w, h} */
    static float[] boxOf(String name) { return boxes.get(name); }

    static boolean box(String name, float sx, float sy, float oy, RectF out) {
        float[] b = boxes.get(name);
        if (b == null) return false;
        out.set(b[0] * sx, oy + b[1] * sy, (b[0] + b[2]) * sx, oy + (b[1] + b[3]) * sy);
        return true;
    }

    private final AssetManager am;
    private final java.util.concurrent.ConcurrentHashMap<String, Bitmap> cache = new java.util.concurrent.ConcurrentHashMap<String, Bitmap>();
    private final java.util.concurrent.ConcurrentHashMap<String, Boolean> missing = new java.util.concurrent.ConcurrentHashMap<String, Boolean>();
    final boolean ok;

    Skin(AssetManager am) {
        this.am = am;
        boolean has = false;
        try { InputStream in = am.open("skin/board.webp"); in.close(); has = true; } catch (Throwable ignored) { }
        ok = has;
    }

    Bitmap get(String path) {
        Bitmap b = cache.get(path);
        if (b != null || missing.containsKey(path)) return b;
        try {
            InputStream in = am.open("skin/" + path);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            b = BitmapFactory.decodeStream(in, null, o);
            in.close();
        } catch (Throwable t) { b = null; }
        if (b == null) missing.put(path, true); else cache.put(path, b);
        return b;
    }

    /** nen moi (khong in san khung phim) neu co, khong thi nen cu */
    Bitmap board() { Bitmap b = get("board2.webp"); return b != null ? b : get("board.webp"); }
    /** nen moi: moi phim tu ve khung rieng */
    boolean freeBoard() { return get("board2.webp") != null; }
    Bitmap intro() { return get("intro.webp"); }

    /** Anh ky tu phat sang (ca o phim 96x150) hoac null */
    /** giai ma san anh giao dien o luong nen (mo ban phim lan dau khong khung giat) */
    void preloadAsync() {
        if (!ok) return;
        new Thread(new Runnable() { public void run() {
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                board();
                String[] fs = am.list("skin");
                if (fs != null) for (String f : fs) if (f.endsWith(".webp") && !f.equals("intro.webp")) get(f);
                String[] gs = am.list("skin/g");
                if (gs != null) for (String g : gs) get("g/" + g);
            } catch (Throwable ignored) { }
        }}, "skin-preload").start();
    }

    Bitmap glyph(String s) {
        if (s == null || s.length() != 1) return null;
        return get("g/" + String.format("u%04x", (int) s.charAt(0)) + ".webp");
    }

    void freeIntro() {
        Bitmap b = cache.remove("intro.webp");
        if (b != null) b.recycle();
    }
}
