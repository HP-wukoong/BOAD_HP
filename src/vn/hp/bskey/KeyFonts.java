package vn.hp.bskey;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Font chu tren phim. Gia tri luu (pref "key_font"):
 *   ""            = mac dinh cua giao dien (bo chu anh AKUMA / Comfortaa)
 *   "a:Ten.ttf"   = font kem theo app (assets/kfonts, giay phep SIL OFL)
 *   "f:ten.ttf"   = font nguoi dung tu them (filesDir/fonts)
 */
final class KeyFonts {
    private KeyFonts() { }

    static final String[][] BUILTIN = {
        {"Roboto", "Roboto.ttf"},
        {"Playfair Display", "PlayfairDisplay.ttf"},
        {"Dancing Script", "DancingScript.ttf"},
        {"Pacifico", "Pacifico.ttf"},
        {"Lobster", "Lobster.ttf"},
        {"Great Vibes", "GreatVibes.ttf"},
        {"Pecita", "Pecita.ttf"},
    };

    static File dir(Context c) { File d = new File(c.getFilesDir(), "fonts"); if (!d.isDirectory()) d.mkdirs(); return d; }

    static List<File> userFonts(Context c) {
        List<File> r = new ArrayList<File>();
        File[] fs = dir(c).listFiles();
        if (fs != null) for (File f : fs) { String n = f.getName().toLowerCase(java.util.Locale.ROOT); if (n.endsWith(".ttf") || n.endsWith(".otf")) r.add(f); }
        java.util.Collections.sort(r);
        return r;
    }

    static String display(String fileName) {
        String n = fileName; int d = n.lastIndexOf('.'); if (d > 0) n = n.substring(0, d);
        return n.replace('_', ' ').replace('-', ' ');
    }

    private static String cachedKey;
    private static Typeface cached;

    static Typeface load(Context c, String v) {
        if (v == null || v.length() == 0) return null;
        if (v.equals(cachedKey)) return cached;
        Typeface t = null;
        try {
            if (v.startsWith("a:")) t = Typeface.createFromAsset(c.getAssets(), "kfonts/" + v.substring(2));
            else if (v.startsWith("f:")) { File f = new File(dir(c), v.substring(2)); if (f.isFile()) t = Typeface.createFromFile(f); }
        } catch (Throwable ignored) { t = null; }
        cachedKey = v; cached = t;
        return t;
    }

    static Typeface current(Context c) { return load(c, Prefs.sp(c).getString("key_font", "")); }

    /** font co du chu Viet + so khong (de canh bao khi them font ngoai) */
    static String coverage(Typeface t) {
        if (t == null) return "Không đọc được font";
        Paint p = new Paint(); p.setTypeface(t);
        String need = "aăâđeêoôơuưyếệộữỳ0123456789";
        StringBuilder miss = new StringBuilder();
        if (android.os.Build.VERSION.SDK_INT >= 23) for (int i = 0; i < need.length(); i++) { String ch = need.substring(i, i + 1); if (!p.hasGlyph(ch)) miss.append(ch); }
        return miss.length() == 0 ? null : "Font thiếu: " + miss;
    }
}
