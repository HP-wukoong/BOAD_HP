package vn.hp.bskey;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Kho nhan dan: luu tai files/stickers, phat qua StickerProvider. */
final class StickerStore {
    static final String AUTH = "vn.hp.bskey.stickers";
    static final int MAX_BYTES = 12 * 1024 * 1024;
    static final int SIZE = 512;

    static File dir(Context c) { File d = new File(c.getFilesDir(), "stickers"); if (!d.isDirectory()) d.mkdirs(); return d; }
    /** muc Anh dong (GIF) rieng */
    static File gifDir(Context c) { File d = new File(c.getFilesDir(), "gifs"); if (!d.isDirectory()) d.mkdirs(); return d; }
    /** man hinh nap dang luu vao muc Anh dong */
    static volatile boolean toGif;
    private static File saveDir(Context c) { return toGif ? gifDir(c) : dir(c); }

    static List<File> listGifs(Context c) { seedGifs(c); return listIn(gifDir(c)); }

    /** nap san bo anh dong di kem app (assets/gifs) mot lan cho moi dot; anh nguoi dung da xoa khong nap lai */
    /** dot anh dong mau theo ten file: meo_ = dot 1, meo2_ = dot 2 ... */
    static int gifBatch(String name) {
        int u = name.indexOf('_');
        String p = u > 0 ? name.substring(0, u) : name;
        int i = p.length();
        while (i > 0 && Character.isDigit(p.charAt(i - 1))) i--;
        try { return i < p.length() ? Integer.parseInt(p.substring(i)) : 1; } catch (Throwable t) { return 1; }
    }

    /** chep anh dong mau vao muc Anh dong; moi dot chi chep 1 lan (anh nguoi dung da xoa khong bi chep lai) */
    static void seedGifs(Context c) {
        android.content.SharedPreferences sp = Prefs.sp(c);
        int done = sp.getInt("gif_seed", 0), top = done;
        try {
            String[] names = c.getAssets().list("gifs");
            if (names == null) return;
            java.util.Arrays.sort(names);
            for (String nm : names) top = Math.max(top, gifBatch(nm));
            if (top <= done) return;
            long t = System.currentTimeMillis();
            for (int i = 0; i < names.length; i++) {
                int bt = gifBatch(names[i]);
                if (bt <= done) continue;
                File f = new File(gifDir(c), "g_" + names[i]);
                if (f.exists()) continue;
                java.io.InputStream in = c.getAssets().open("gifs/" + names[i]);
                File tmp = new File(f.getPath() + ".tmp");
                FileOutputStream o = new FileOutputStream(tmp);
                byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n);
                o.close(); in.close();
                tmp.renameTo(f);
                // dot moi chep sau nen moi hon -> hien truoc; trong dot giu dung thu tu
                f.setLastModified(t - i * 1000L);
            }
            sp.edit().putInt("gif_seed", top).apply();
        } catch (Throwable ignored) { }
    }

    static boolean validName(String n) {
        if (n == null || n.length() == 0 || n.length() > 80 || n.contains("/") || n.contains("\\") || n.startsWith(".")) return false;
        String e = ext(n);
        return e.equals("png") || e.equals("gif") || e.equals("webp");
    }

    static String ext(String n) { int i = n.lastIndexOf('.'); return i < 0 ? "" : n.substring(i + 1).toLowerCase(java.util.Locale.ROOT); }

    static String mime(String name) {
        String e = ext(name);
        return e.equals("gif") ? "image/gif" : e.equals("webp") ? "image/webp" : "image/png";
    }

    static List<File> list(Context c) { return listIn(dir(c)); }
    static List<File> listIn(File d) {
        File[] fs = d.listFiles();
        List<File> r = new ArrayList<File>();
        if (fs == null) return r;
        Arrays.sort(fs, new Comparator<File>() { public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); } });
        for (File f : fs) if (f.isFile() && validName(f.getName()) && f.length() > 0) r.add(f);
        return r;
    }

    static Uri uri(File f) { return Uri.parse("content://" + AUTH + ("gifs".equals(f.getParentFile().getName()) ? "/g/" : "/s/") + Uri.encode(f.getName())); }

    /** dua len dau danh sach (dung gan day) */
    static void touch(File f) { f.setLastModified(System.currentTimeMillis()); }

    // ---------- nhan dang dinh dang ----------
    /** "gif", "webp", "png", "jpg" hoac null */
    static String sniff(byte[] b) {
        if (b == null || b.length < 12) return null;
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') return "gif";
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "jpg";
        if (b.length > 12 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') return "heif";
        return null;
    }

    /** GIF co nhieu khung, WebP co chunk ANIM */
    static boolean animated(byte[] b, String kind) {
        if ("gif".equals(kind)) {
            int frames = 0;
            for (int i = 0; i + 2 < b.length; i++) if ((b[i] & 0xFF) == 0x21 && (b[i + 1] & 0xFF) == 0xF9 && (b[i + 2] & 0xFF) == 0x04) { if (++frames > 1) return true; }
            return false;
        }
        if ("webp".equals(kind) && b.length > 16 && b[12] == 'V' && b[13] == 'P' && b[14] == '8' && b[15] == 'X') return (b[20] & 0x02) != 0;
        return false;
    }

    static byte[] readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[16384]; int n;
        try {
            while ((n = in.read(buf)) > 0) { o.write(buf, 0, n); if (o.size() > MAX_BYTES) throw new java.io.IOException("Ảnh quá lớn (>12 MB)"); }
        } finally { try { in.close(); } catch (Throwable ignored) { } }
        return o.toByteArray();
    }

    /** Luu nguyen ban (anh dong) */
    static File saveRaw(Context c, byte[] b, String kind) throws java.io.IOException {
        File f = new File(saveDir(c), "s_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000) + "." + kind);
        FileOutputStream o = new FileOutputStream(f);
        try { o.write(b); } finally { o.close(); }
        return f;
    }

    static File saveBitmap(Context c, Bitmap bm) throws java.io.IOException {
        File f = new File(saveDir(c), "s_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000) + ".png");
        FileOutputStream o = new FileOutputStream(f);
        try { if (!bm.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new java.io.IOException("Không nén được ảnh"); } finally { o.close(); }
        return f;
    }

    /** Giai ma anh tinh, gioi han canh dai ~ max */
    static Bitmap decode(byte[] b, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2;
        o = new BitmapFactory.Options(); o.inSampleSize = s;
        return BitmapFactory.decodeByteArray(b, 0, b.length, o);
    }

    /** Tao nhan dan: cat vuong / vien trang kieu die-cut / chu tren anh */
    static Bitmap compose(Bitmap src, boolean square, boolean outline, String caption, Typeface tf) {
        int sw = src.getWidth(), sh = src.getHeight();
        Rect from = new Rect(0, 0, sw, sh);
        if (square) { int m = Math.min(sw, sh); from.set((sw - m) / 2, (sh - m) / 2, (sw - m) / 2 + m, (sh - m) / 2 + m); }
        float sc = Math.min((float) SIZE / from.width(), (float) SIZE / from.height());
        int pad = outline ? 14 : 0;
        int w = Math.round(from.width() * sc) + pad * 2, h = Math.round(from.height() * sc) + pad * 2;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        RectF to = new RectF(pad, pad, w - pad, h - pad);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (outline) {
            Bitmap img = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            new Canvas(img).drawBitmap(src, from, to, p);
            Bitmap a = img.extractAlpha();
            Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG); wp.setColor(0xFFFFFFFF);
            Paint sh2 = new Paint(Paint.ANTI_ALIAS_FLAG); sh2.setColor(0x55000000); sh2.setMaskFilter(new BlurMaskFilter(6, BlurMaskFilter.Blur.NORMAL));
            c.drawBitmap(a, 0, 5, sh2);
            for (int i = 0; i < 24; i++) { double an = i * Math.PI / 12; c.drawBitmap(a, (float) Math.cos(an) * 9, (float) Math.sin(an) * 9, wp); }
            c.drawBitmap(img, 0, 0, p);
            a.recycle(); img.recycle();
        } else c.drawBitmap(src, from, to, p);
        if (caption != null && caption.trim().length() > 0) drawCaption(c, caption.trim(), w, h, tf);
        return out;
    }

    private static void drawCaption(Canvas c, String text, int w, int h, Typeface tf) {
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setTypeface(tf != null ? Typeface.create(tf, Typeface.BOLD) : Typeface.DEFAULT_BOLD);
        f.setTextAlign(Paint.Align.CENTER);
        float size = w / 8.5f;
        f.setTextSize(size);
        List<String> lines = wrap(text, f, w * 0.92f);
        while (lines.size() > 2 && size > w / 16f) { size *= 0.88f; f.setTextSize(size); lines = wrap(text, f, w * 0.92f); }
        Paint s = new Paint(f); s.setStyle(Paint.Style.STROKE); s.setStrokeWidth(size / 5.5f); s.setStrokeJoin(Paint.Join.ROUND); s.setColor(0xFF111111);
        f.setColor(0xFFFFFFFF);
        float lh = size * 1.12f, y = h - h * 0.05f - lh * (lines.size() - 1);
        for (String l : lines) { c.drawText(l, w / 2f, y, s); c.drawText(l, w / 2f, y, f); y += lh; }
    }

    static List<String> wrap(String t, Paint p, float max) {
        List<String> r = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (String word : t.split("\\s+")) {
            String tryS = cur.length() == 0 ? word : cur + " " + word;
            if (p.measureText(tryS) <= max || cur.length() == 0) { cur.setLength(0); cur.append(tryS); }
            else { r.add(cur.toString()); cur.setLength(0); cur.append(word); }
        }
        if (cur.length() > 0) r.add(cur.toString());
        return r;
    }

    static PorterDuffColorFilter tint(int col) { return new PorterDuffColorFilter(col, PorterDuff.Mode.SRC_IN); }
}
