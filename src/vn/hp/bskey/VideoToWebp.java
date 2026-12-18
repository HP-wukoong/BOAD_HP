package vn.hp.bskey;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Chuyen video (MOV / MP4, vd Live Photo) thanh anh dong WebP ngay tren may, khong can thu vien ngoai:
 * - lay khung hinh bang MediaMetadataRetriever (giai ma tuan tu tung cum),
 * - nen tung khung thanh WebP bang Bitmap.compress cua Android,
 * - ghep cac khung vao vo WebP dong (RIFF: VP8X + ANIM + ANMF...).
 */
final class VideoToWebp {
    static final int WIDTH = 240, FPS = 15, MAX_SEC = 6, QUALITY = 72;

    interface Progress { void at(int pct); }

    static boolean isVideo(Context c, Uri u) {
        try { String t = c.getContentResolver().getType(u); if (t != null && t.startsWith("video/")) return true; } catch (Throwable ignored) { }
        String s = String.valueOf(u.getLastPathSegment()).toLowerCase(java.util.Locale.ROOT);
        return s.endsWith(".mov") || s.endsWith(".mp4") || s.endsWith(".m4v") || s.endsWith(".3gp") || s.endsWith(".webm");
    }

    static byte[] convert(Context c, Uri u, Progress pr) throws Exception {
        if (Build.VERSION.SDK_INT < 28) throw new Exception("Cần Android 9 trở lên");
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(c, u);
            int n = num(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT));
            long dur = num(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if (dur <= 0) throw new Exception("Không đọc được video");
            // vien den (video quay lai man hinh / cat khung) -> cat bo, lay khung giua video de do
            Rect box = null;
            try { Bitmap mid = r.getFrameAtTime(dur * 500L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC); if (mid != null) { box = contentBox(mid); mid.recycle(); } } catch (Throwable ignored) { }
            Sink sink = new Sink(box);
            if (n > 0) {
                double srcFps = n * 1000.0 / dur, step = Math.max(1.0, srcFps / FPS);
                int want = (int) Math.min(MAX_SEC * FPS, Math.floor((n - 1) / step) + 1);
                int last = (int) Math.min(n - 1, Math.round((want - 1) * step));
                MediaMetadataRetriever.BitmapParams bp = new MediaMetadataRetriever.BitmapParams();
                bp.setPreferredConfig(Bitmap.Config.ARGB_8888);
                int k = 0;
                try {
                    for (int s = 0; s <= last && k < want; s += 8) {   // giai ma tuan tu tung cum 8 khung (nhanh, it bo nho)
                        List<Bitmap> chunk = r.getFramesAtIndex(s, Math.min(8, last - s + 1), bp);
                        for (int j = 0; j < chunk.size(); j++) {
                            Bitmap b = chunk.get(j);
                            int idx = s + j;
                            if (k < want && idx == (int) Math.round(k * step)) {
                                sink.add(b); k++;
                                if (pr != null) pr.at(k * 100 / want);
                            }
                            b.recycle();
                        }
                    }
                } catch (Throwable t) { if (sink.frames.isEmpty()) n = -1; }   // mot so may/codec khong ho tro doc theo chi so -> doc theo thoi gian
            }
            if (n <= 0 || sink.frames.isEmpty()) {
                long end = Math.min(dur, MAX_SEC * 1000L);
                int want = (int) Math.max(1, end * FPS / 1000);
                for (int k = 0; k < want; k++) {
                    Bitmap b = r.getFrameAtTime(k * 1000000L / FPS, MediaMetadataRetriever.OPTION_CLOSEST);
                    if (b == null) continue;
                    sink.add(b); b.recycle();
                    if (pr != null) pr.at((k + 1) * 100 / want);
                }
            }
            if (sink.frames.isEmpty()) throw new Exception("Video không có khung hình");
            return assemble(sink.frames, sink.W, sink.H, Math.round(1000f / FPS));
        } finally {
            try { r.release(); } catch (Throwable ignored) { }
        }
    }

    /** cat vien + thu nho (canh dai nhat = WIDTH) + nen tung khung */
    private static final class Sink {
        final Rect box; final List<byte[]> frames = new ArrayList<byte[]>(); int W, H;
        Sink(Rect box) { this.box = box; }
        void add(Bitmap b) throws Exception {
            Rect bx = box != null && box.right <= b.getWidth() && box.bottom <= b.getHeight() ? box : new Rect(0, 0, b.getWidth(), b.getHeight());
            if (W == 0) {
                float sc = WIDTH / (float) Math.max(bx.width(), bx.height());
                W = Math.max(2, Math.round(bx.width() * sc) & ~1); H = Math.max(2, Math.round(bx.height() * sc) & ~1);
            }
            Bitmap sc = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(sc);
            cv.drawBitmap(b, bx, new Rect(0, 0, W, H), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            sc.setHasAlpha(false);
            frames.add(frameChunks(sc));
            sc.recycle();
        }
    }

    /** tim vung co noi dung (bo cac hang/cot gan nhu den o 4 canh); null neu khong co vien */
    static Rect contentBox(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[Math.max(w, h)];
        int top = 0, bot = h - 1, left = 0, right = w - 1;
        while (top < bot && darkRow(b, top, w, px)) top++;
        while (bot > top && darkRow(b, bot, w, px)) bot--;
        while (left < right && darkCol(b, left, top, bot, px)) left++;
        while (right > left && darkCol(b, right, top, bot, px)) right--;
        int cw = right - left + 1, ch = bot - top + 1;
        if (cw < w * 0.3f || ch < h * 0.3f) return null;            // gan nhu den het: giu nguyen
        if (cw > w - 8 && ch > h - 8) return null;                    // khong co vien
        return new Rect(left, top, right + 1, bot + 1);
    }

    private static boolean dark(int c) { return ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) < 3 * 26; }
    private static boolean darkRow(Bitmap b, int y, int w, int[] px) {
        b.getPixels(px, 0, w, 0, y, w, 1);
        int bright = 0; for (int i = 0; i < w; i += 2) if (!dark(px[i])) bright++;
        return bright * 2 < w / 50 + 1;
    }
    private static boolean darkCol(Bitmap b, int x, int y0, int y1, int[] px) {
        int n = y1 - y0 + 1;
        b.getPixels(px, 0, 1, x, y0, 1, n);
        int bright = 0; for (int i = 0; i < n; i += 2) if (!dark(px[i])) bright++;
        return bright * 2 < n / 50 + 1;
    }

    private static int num(String s) { try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return -1; } }

    /** nen 1 khung -> cac chunk du lieu anh (VP8 / ALPH...) bo vo RIFF va VP8X */
    @SuppressWarnings("deprecation")
    private static byte[] frameChunks(Bitmap b) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        Bitmap.CompressFormat f = Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP;
        if (!b.compress(f, QUALITY, o)) throw new Exception("Không nén được khung hình");
        byte[] w = o.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int p = 12;   // bo "RIFF" + kich thuoc + "WEBP"
        while (p + 8 <= w.length) {
            String id = new String(w, p, 4, "US-ASCII");
            int len = (w[p + 4] & 255) | (w[p + 5] & 255) << 8 | (w[p + 6] & 255) << 16 | (w[p + 7] & 255) << 24;
            int total = 8 + len + (len & 1);
            if (!id.equals("VP8X")) out.write(w, p, Math.min(total, w.length - p));
            p += total;
        }
        return out.toByteArray();
    }

    private static byte[] assemble(List<byte[]> frames, int W, int H, int ms) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        // VP8X: co hoat anh
        chunk(body, "VP8X", new byte[]{0x02, 0, 0, 0, (byte) (W - 1), (byte) ((W - 1) >> 8), (byte) ((W - 1) >> 16), (byte) (H - 1), (byte) ((H - 1) >> 8), (byte) ((H - 1) >> 16)});
        // ANIM: nen trong suot, lap vo han
        chunk(body, "ANIM", new byte[]{0, 0, 0, 0, 0, 0});
        for (byte[] fr : frames) {
            ByteArrayOutputStream a = new ByteArrayOutputStream();
            u24(a, 0); u24(a, 0); u24(a, W - 1); u24(a, H - 1); u24(a, ms);
            a.write(0x02);   // khong tron, khong xoa: moi khung la anh day du
            a.write(fr, 0, fr.length);
            chunk(body, "ANMF", a.toByteArray());
        }
        byte[] bd = body.toByteArray();
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        ascii(f, "RIFF"); u32(f, bd.length + 4); ascii(f, "WEBP");
        f.write(bd, 0, bd.length);
        return f.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream o, String id, byte[] data) {
        ascii(o, id); u32(o, data.length); o.write(data, 0, data.length);
        if ((data.length & 1) != 0) o.write(0);
    }
    private static void ascii(ByteArrayOutputStream o, String s) { for (int i = 0; i < s.length(); i++) o.write(s.charAt(i)); }
    private static void u24(ByteArrayOutputStream o, int v) { o.write(v & 255); o.write((v >> 8) & 255); o.write((v >> 16) & 255); }
    private static void u32(ByteArrayOutputStream o, int v) { u24(o, v); o.write((v >> 24) & 255); }
}
