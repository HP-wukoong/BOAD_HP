package vn.hp.bskey;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.LruCache;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Bang nhan dan / anh dong hien de len ban phim. */
/** Bang da nang tren ban phim: Emoji · Nhan dan / anh dong · Bang ghim (lich su bo nho tam). */
final class StickerPanel extends View {
    interface Listener {
        void onSticker(File f);
        void onStickerClose();
        /** 0 = dan tu bo nho tam, 1 = chon tu thu vien, 2 = tao moi */
        void onStickerImport(int kind);
        void onEmoji(String e);
        void onPanelDelete();
        void onClipPaste(String text);
    }

    static final int TAB_EMOJI = 0, TAB_STICKER = 1, TAB_CLIP = 2;
    private static final int H_ABC = 0, H_TAB = 10, H_PASTE = 20, H_GALLERY = 21, H_CREATE = 22, H_DEL = 23, H_CLEAR = 24;

    private final float d;
    private Listener listener;
    private int tab = TAB_EMOJI;
    private List<File> items = new ArrayList<File>();
    private List<ClipStore.Item> clips = new ArrayList<ClipStore.Item>();
    private String[] recent = new String[0];
    private int emojiCat = 1;
    private final LruCache<String, Object> cache = new LruCache<String, Object>(48);
    private final HashSet<String> loading = new HashSet<String>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Handler worker;
    private final Paint pF = new Paint(Paint.ANTI_ALIAS_FLAG), pS = new Paint(Paint.ANTI_ALIAS_FLAG), pT = new Paint(Paint.ANTI_ALIAS_FLAG), pB = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint pE = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = 0xFF3DDC84;
    private Typeface font;
    private final float[] scroll = new float[3];
    private float headerH, cell, catH, clipRowH;
    private final int cols = 4, ecols = 8;
    private int delIndex = -1, menuIndex = -1;
    private final List<RectF> hRect = new ArrayList<RectF>();
    private final List<Integer> hId = new ArrayList<Integer>();
    private final RectF menuPin = new RectF(), menuDel = new RectF();
    private float downX, downY, lastY; private boolean dragging; private int downItem = -1, downBtn = -1;
    private boolean longFired;
    private final Runnable longPress = new Runnable() { public void run() {
        if (downItem < 0 || dragging) return;
        if (tab == TAB_STICKER) { delIndex = downItem; }
        else if (tab == TAB_CLIP) { menuIndex = downItem; }
        else return;
        longFired = true; downItem = -1;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate();
    }};
    private final Runnable repeatDel = new Runnable() { public void run() {
        if (downBtn == H_DEL && listener != null) { listener.onPanelDelete(); postDelayed(this, 60); }
    }};

    StickerPanel(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        pS.setStyle(Paint.Style.STROKE);
        pT.setTextAlign(Paint.Align.CENTER);
        pE.setTextAlign(Paint.Align.CENTER);
        try { font = Typeface.createFromAsset(c.getAssets(), "Lexend.ttf"); } catch (Throwable t) { font = Typeface.DEFAULT; }
        pT.setTypeface(font);
    }

    void setListener(Listener l) { listener = l; }
    void setAccent(int a) { accent = a; invalidate(); }
    void setRecent(String[] r) { recent = r == null ? new String[0] : r; if (tab == TAB_EMOJI) invalidate(); }
    int getTab() { return tab; }

    void show(int t) {
        tab = t;
        if (t == TAB_EMOJI) emojiCat = recent.length > 0 ? 0 : 1;
        reload();
    }

    void reload() {
        items = StickerStore.list(getContext());
        clips = ClipStore.get(getContext()).ordered();
        delIndex = -1; menuIndex = -1;
        for (int i = 0; i < 3; i++) scroll[i] = Math.max(0, Math.min(maxScroll(i), scroll[i]));
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (worker == null) { HandlerThread t = new HandlerThread("stickers"); t.start(); worker = new Handler(t.getLooper()); }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (worker != null) { worker.getLooper().quitSafely(); worker = null; }
        stopAll(); cache.evictAll(); loading.clear();
    }

    @Override protected void onVisibilityChanged(View v, int vis) {
        super.onVisibilityChanged(v, vis);
        if (vis != VISIBLE) stopAll();
    }

    private void stopAll() {
        for (Object o : cache.snapshot().values()) if (o instanceof Animatable) ((Animatable) o).stop();
    }

    private String[] emojis() { return emojiCat == 0 ? recent : Emoji.CATS[emojiCat]; }
    private float contentTop(int t) { return headerH + (t == TAB_EMOJI ? catH : 0); }

    private float maxScroll(int t) {
        float content;
        if (t == TAB_STICKER) content = ((items.size() + cols - 1) / cols) * cell + d * 8;
        else if (t == TAB_EMOJI) content = ((emojis().length + ecols - 1) / ecols) * ((getWidth() - d * 8) / ecols) + d * 8;
        else content = clips.size() * clipRowH + d * 8;
        return Math.max(0, content - (getHeight() - contentTop(t)));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        headerH = Math.min(46 * d, h * 0.2f);
        catH = 36 * d;
        clipRowH = 56 * d;
        cell = (w - d * 8) / cols;
    }

    // drawable dong (AnimatedImageDrawable) goi lai de ve khung moi
    @Override public void invalidateDrawable(Drawable who) { invalidate(); }
    @Override protected boolean verifyDrawable(Drawable who) { return true; }

    private Object thumb(final File f) {
        final String key = f.getName();
        Object o = cache.get(key);
        if (o != null || loading.contains(key) || worker == null) return o;
        loading.add(key);
        final int sz = (int) cell;
        worker.post(new Runnable() { public void run() {
            Object r = null;
            try {
                if (Build.VERSION.SDK_INT >= 28) {
                    Drawable dr = ImageDecoder.decodeDrawable(ImageDecoder.createSource(f), new ImageDecoder.OnHeaderDecodedListener() {
                        public void onHeaderDecoded(ImageDecoder dec, ImageDecoder.ImageInfo info, ImageDecoder.Source src) {
                            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                            float s = Math.min(1f, (float) sz / Math.max(w, h));
                            dec.setTargetSize(Math.max(1, (int) (w * s)), Math.max(1, (int) (h * s)));
                        }
                    });
                    r = dr;
                } else {
                    BitmapFactory.Options op = new BitmapFactory.Options(); op.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(f.getPath(), op);
                    int s = 1; while (Math.max(op.outWidth, op.outHeight) / (s * 2) >= sz) s *= 2;
                    op = new BitmapFactory.Options(); op.inSampleSize = s;
                    r = BitmapFactory.decodeFile(f.getPath(), op);
                }
            } catch (Throwable ignored) { }
            final Object res = r == null ? "x" : r;
            ui.post(new Runnable() { public void run() {
                loading.remove(key);
                cache.put(key, res);
                if (res instanceof Drawable) { ((Drawable) res).setCallback(StickerPanel.this); if (res instanceof Animatable && isShown()) ((Animatable) res).start(); }
                invalidate();
            }});
        }});
        return null;
    }

    // ================= ve =================
    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        pF.setColor(0xF50B0D11); c.drawRect(0, 0, W, H, pF);
        drawHeader(c, W);
        c.save();
        c.clipRect(0, headerH, W, H);
        if (tab == TAB_EMOJI) drawEmoji(c, W, H);
        else if (tab == TAB_STICKER) drawStickers(c, W, H);
        else drawClips(c, W, H);
        c.restore();
    }

    private void addH(RectF r, int id) { hRect.add(r); hId.add(id); }

    private void drawHeader(Canvas c, int W) {
        hRect.clear(); hId.clear();
        float bh = headerH - d * 10, y0 = d * 5, bw = 44 * d, gap = 6 * d;
        RectF abc = new RectF(d * 6, y0, d * 6 + 56 * d, y0 + bh); addH(abc, H_ABC);
        float x = abc.right + gap * 1.5f;
        if (tab != TAB_CLIP) {   // bang ghim de rieng: chi Emoji + Nhan dan moi co the chuyen qua lai
            for (int i = 0; i < 2; i++) { RectF r = new RectF(x, y0, x + bw, y0 + bh); addH(r, H_TAB + i); x += bw + d * 3; }
        }
        int[] acts = tab == TAB_STICKER ? new int[]{H_PASTE, H_GALLERY, H_CREATE} : tab == TAB_EMOJI ? new int[]{H_DEL} : new int[]{H_CLEAR};
        float rx = W - d * 6;
        for (int i = acts.length - 1; i >= 0; i--) { RectF r = new RectF(rx - bw, y0, rx, y0 + bh); addH(r, acts[i]); rx -= bw + gap; }
        for (int i = 0; i < hRect.size(); i++) drawHButton(c, hRect.get(i), hId.get(i));
        if (tab == TAB_CLIP) {
            pT.setTextSize(d * 14); pT.setColor(0xFFE9FCFF); pT.setTypeface(Typeface.create(font, Typeface.BOLD));
            c.drawText("BẢNG GHIM · " + clips.size(), W / 2f, headerH / 2 + d * 5, pT);
            pT.setTypeface(font);
        }
        pF.setColor((accent & 0x00FFFFFF) | 0x66000000); c.drawRect(0, headerH - d, W, headerH, pF);
    }

    private void drawHButton(Canvas c, RectF r, int id) {
        boolean dn = downBtn == id, sel = id == H_TAB + tab;
        float k = r.height() * 0.28f;
        Path frame = chamfer(r, k);
        int[] fill = sel ? new int[]{0x5500E5FF, (accent & 0x00FFFFFF) | 0x55000000} : dn ? new int[]{0x6600E5FF, (accent & 0x00FFFFFF) | 0x66000000} : new int[]{0x2600E5FF, 0x0DFFFFFF};
        pF.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom, fill, null, android.graphics.Shader.TileMode.CLAMP));
        c.drawPath(frame, pF); pF.setShader(null);
        pS.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom, CYAN, accent, android.graphics.Shader.TileMode.CLAMP));
        pS.setStrokeWidth(d * (sel ? 1.8f : 1.2f)); c.drawPath(frame, pS); pS.setShader(null);
        if (id >= H_TAB && id < H_TAB + 3) { pS.setColor(0xCCFFFFFF); pS.setStrokeWidth(d * 1.6f); if (sel) c.drawLine(r.left + k, r.bottom - d * 1.5f, r.right - k, r.bottom - d * 1.5f, pS); }
        float cx = r.centerX(), cy = r.centerY(), u = r.height() * 0.085f, w = d * 1.7f;
        Path p = new Path();
        switch (id) {
            case H_ABC: {
                pT.setTypeface(Typeface.create(font, Typeface.BOLD)); pT.setTextSize(d * 13); pT.setLetterSpacing(0.12f);
                pT.setShader(new android.graphics.LinearGradient(r.left, 0, r.right, 0, CYAN, accent, android.graphics.Shader.TileMode.CLAMP));
                Paint.FontMetrics fm = pT.getFontMetrics();
                c.drawText("ABC", cx, cy - (fm.ascent + fm.descent) / 2, pT);
                pT.setShader(null); pT.setLetterSpacing(0); pT.setTypeface(font);
                return;
            }
            case H_TAB + TAB_EMOJI:
                p.addCircle(cx, cy, 3.8f * u, Path.Direction.CW);
                p.addArc(new RectF(cx - 2.2f * u, cy - 1f * u, cx + 2.2f * u, cy + 2.4f * u), 20, 140);
                neon(c, p, w);
                pF.setColor(0xFFE9FCFF); c.drawCircle(cx - 1.3f * u, cy - 1.2f * u, w * 0.8f, pF); c.drawCircle(cx + 1.3f * u, cy - 1.2f * u, w * 0.8f, pF);
                break;
            case H_TAB + TAB_STICKER:
                p.moveTo(cx - 3.6f * u, cy - 3.6f * u); p.lineTo(cx + 3.6f * u, cy - 3.6f * u); p.lineTo(cx + 3.6f * u, cy + 1f * u);
                p.lineTo(cx + 1f * u, cy + 3.6f * u); p.lineTo(cx - 3.6f * u, cy + 3.6f * u); p.close();
                p.moveTo(cx + 3.6f * u, cy + 1f * u); p.lineTo(cx + 1f * u, cy + 1f * u); p.lineTo(cx + 1f * u, cy + 3.6f * u);
                neon(c, p, w);
                sparkle(c, cx - 1f * u, cy - 1f * u, u * 1.4f);
                break;
            case H_TAB + TAB_CLIP: case H_PASTE:
                p.addRoundRect(new RectF(cx - 3.4f * u, cy - 3.6f * u, cx + 3.4f * u, cy + 4f * u), u, u, Path.Direction.CW);
                p.moveTo(cx - 1.6f * u, cy - 3.6f * u); p.lineTo(cx - 1.2f * u, cy - 4.8f * u); p.lineTo(cx + 1.2f * u, cy - 4.8f * u); p.lineTo(cx + 1.6f * u, cy - 3.6f * u);
                if (id == H_PASTE) { p.moveTo(cx, cy - 1.8f * u); p.lineTo(cx, cy + 1.8f * u); p.moveTo(cx - 1.5f * u, cy + 0.4f * u); p.lineTo(cx, cy + 1.9f * u); p.lineTo(cx + 1.5f * u, cy + 0.4f * u); }
                else { p.moveTo(cx - 1.8f * u, cy - 1f * u); p.lineTo(cx + 1.8f * u, cy - 1f * u); p.moveTo(cx - 1.8f * u, cy + 1f * u); p.lineTo(cx + 1.8f * u, cy + 1f * u); p.moveTo(cx - 1.8f * u, cy + 2.6f * u); p.lineTo(cx + 0.6f * u, cy + 2.6f * u); }
                neon(c, p, w);
                break;
            case H_GALLERY:
                p.addRoundRect(new RectF(cx - 4.2f * u, cy - 3.2f * u, cx + 4.2f * u, cy + 3.2f * u), u * 0.8f, u * 0.8f, Path.Direction.CW);
                p.moveTo(cx - 4.2f * u, cy + 2.2f * u); p.lineTo(cx - 1.4f * u, cy - 0.6f * u); p.lineTo(cx + 0.6f * u, cy + 1.2f * u); p.lineTo(cx + 1.8f * u, cy + 0.2f * u); p.lineTo(cx + 4.2f * u, cy + 2.4f * u);
                p.addCircle(cx + 2f * u, cy - 1.5f * u, 0.8f * u, Path.Direction.CW);
                neon(c, p, w);
                break;
            case H_CREATE:
                for (int q = 0; q < 6; q++) {
                    double a = Math.PI / 6 + q * Math.PI / 3; float x = cx + (float) Math.cos(a) * 4.4f * u, y = cy + (float) Math.sin(a) * 4.4f * u;
                    if (q == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                p.close();
                p.moveTo(cx, cy - 2f * u); p.lineTo(cx, cy + 2f * u); p.moveTo(cx - 2f * u, cy); p.lineTo(cx + 2f * u, cy);
                neon(c, p, w);
                break;
            case H_DEL:
                p.moveTo(cx - 4.4f * u, cy); p.lineTo(cx - 1.8f * u, cy - 3f * u); p.lineTo(cx + 4f * u, cy - 3f * u); p.lineTo(cx + 4f * u, cy + 3f * u); p.lineTo(cx - 1.8f * u, cy + 3f * u); p.close();
                p.moveTo(cx - 0.2f * u, cy - 1.4f * u); p.lineTo(cx + 2.4f * u, cy + 1.4f * u); p.moveTo(cx + 2.4f * u, cy - 1.4f * u); p.lineTo(cx - 0.2f * u, cy + 1.4f * u);
                neon(c, p, w);
                break;
            case H_CLEAR: // thung rac
                p.moveTo(cx - 3.6f * u, cy - 2.6f * u); p.lineTo(cx + 3.6f * u, cy - 2.6f * u);
                p.moveTo(cx - 1.2f * u, cy - 2.6f * u); p.lineTo(cx - 1f * u, cy - 3.8f * u); p.lineTo(cx + 1f * u, cy - 3.8f * u); p.lineTo(cx + 1.2f * u, cy - 2.6f * u);
                p.moveTo(cx - 2.8f * u, cy - 2.6f * u); p.lineTo(cx - 2.2f * u, cy + 3.8f * u); p.lineTo(cx + 2.2f * u, cy + 3.8f * u); p.lineTo(cx + 2.8f * u, cy - 2.6f * u);
                p.moveTo(cx - 0.8f * u, cy - 0.8f * u); p.lineTo(cx - 0.7f * u, cy + 2.2f * u); p.moveTo(cx + 0.8f * u, cy - 0.8f * u); p.lineTo(cx + 0.7f * u, cy + 2.2f * u);
                neon(c, p, w);
                break;
        }
    }

    private void empty(Canvas c, int W, float top, float H, String[] ls) {
        pT.setTextSize(d * 12.5f); pT.setColor(0xAAFFFFFF);
        float yy = top + (H - top) / 2 - ls.length * d * 10 + d * 10;
        boolean run = false;
        for (String l : ls) { run |= SkUi.marquee(c, l, pT, d * 12, W - d * 12, yy, d, true); yy += d * 20; }
        if (run) postInvalidateDelayed(16);
    }

    // ---- emoji ----
    private void drawEmoji(Canvas c, int W, int H) {
        int n = Emoji.TAB_ICONS.length;
        float cw = (W - d * 8) / n;
        for (int i = 0; i < n; i++) {
            RectF r = new RectF(d * 4 + i * cw, headerH + d * 3, d * 4 + (i + 1) * cw, headerH + catH - d * 3);
            if (i == emojiCat) { pF.setColor((accent & 0x00FFFFFF) | 0x33000000); c.drawRoundRect(r, d * 9, d * 9, pF); }
            pE.setTextSize(d * 17); pE.setAlpha(i == emojiCat ? 255 : 150);
            Paint.FontMetrics fm = pE.getFontMetrics();
            c.drawText(Emoji.TAB_ICONS[i], r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, pE);
        }
        pE.setAlpha(255);
        float top = contentTop(TAB_EMOJI);
        c.save(); c.clipRect(0, top, W, H);
        String[] es = emojis();
        if (es.length == 0) empty(c, W, top, H, new String[]{"Chưa có emoji dùng gần đây"});
        float ec = (W - d * 8) / ecols, y0 = top + d * 4 - scroll[TAB_EMOJI];
        pE.setTextSize(Math.min(ec * 0.62f, d * 28));
        Paint.FontMetrics fm = pE.getFontMetrics();
        for (int i = 0; i < es.length; i++) {
            float x = d * 4 + (i % ecols) * ec, y = y0 + (i / ecols) * ec;
            if (y + ec < top || y > H) continue;
            if (downItem == i) { pF.setColor(0x33FFFFFF); c.drawRoundRect(new RectF(x + d * 2, y + d * 2, x + ec - d * 2, y + ec - d * 2), d * 10, d * 10, pF); }
            c.drawText(es[i], x + ec / 2, y + ec / 2 - (fm.ascent + fm.descent) / 2, pE);
        }
        c.restore();
    }

    // ---- nhan dan ----
    private void drawStickers(Canvas c, int W, int H) {
        if (items.isEmpty()) empty(c, W, headerH, H, new String[]{"Chưa có nhãn dán nào.", "Chép ảnh / GIF / link ảnh từ bình luận → nút Dán", "Nút ảnh: chọn trong máy · nút lục giác: tạo nhãn có chữ", "Hoặc Chia sẻ ảnh → \"Lưu nhãn dán GBOAD HP\""});
        float top = headerH + d * 4 - scroll[TAB_STICKER];
        for (int i = 0; i < items.size(); i++) {
            int r = i / cols, col = i % cols;
            float x = d * 4 + col * cell, y = top + r * cell;
            if (y + cell < headerH || y > H) {
                Object o = cache.get(items.get(i).getName());
                if (o instanceof Animatable) ((Animatable) o).stop();
                continue;
            }
            RectF cr = new RectF(x + d * 3, y + d * 3, x + cell - d * 3, y + cell - d * 3);
            pF.setColor(downItem == i ? 0x33FFFFFF : 0x14FFFFFF); c.drawRoundRect(cr, d * 12, d * 12, pF);
            Object o = thumb(items.get(i));
            RectF in = new RectF(cr.left + d * 5, cr.top + d * 5, cr.right - d * 5, cr.bottom - d * 5);
            if (o instanceof Drawable) {
                Drawable dr = (Drawable) o;
                if (dr instanceof Animatable && !((Animatable) dr).isRunning()) ((Animatable) dr).start();
                fit(dr.getIntrinsicWidth(), dr.getIntrinsicHeight(), in);
                dr.setBounds((int) in.left, (int) in.top, (int) in.right, (int) in.bottom); dr.draw(c);
            } else if (o instanceof Bitmap) {
                Bitmap b = (Bitmap) o; fit(b.getWidth(), b.getHeight(), in); c.drawBitmap(b, null, in, pB);
            } else if (o == null) {
                pS.setColor(0x44FFFFFF); pS.setStrokeWidth(d * 2); c.drawArc(new RectF(cr.centerX() - d * 8, cr.centerY() - d * 8, cr.centerX() + d * 8, cr.centerY() + d * 8), (System.currentTimeMillis() / 3) % 360, 270, false, pS);
                postInvalidateDelayed(50);
            }
            String e = StickerStore.ext(items.get(i).getName());
            if (!e.equals("png")) {
                pT.setTextSize(d * 8.5f); float bw = d * 26;
                RectF badge = new RectF(cr.right - bw - d * 4, cr.bottom - d * 15, cr.right - d * 4, cr.bottom - d * 4);
                pF.setColor(0xCC000000); c.drawRoundRect(badge, d * 5, d * 5, pF);
                pT.setColor(accent); c.drawText(e.equals("gif") ? "GIF" : "WEBP", badge.centerX(), badge.bottom - d * 3.2f, pT);
            }
            if (delIndex == i) {
                pF.setColor(0x99000000); c.drawRoundRect(cr, d * 12, d * 12, pF);
                pF.setColor(0xFFFF3B5C); c.drawCircle(cr.centerX(), cr.centerY(), d * 16, pF);
                pT.setTextSize(d * 18); pT.setColor(0xFFFFFFFF); c.drawText("✕", cr.centerX(), cr.centerY() + d * 6.5f, pT);
            }
        }
    }

    // ---- bang ghim ----
    private void drawClips(Canvas c, int W, int H) {
        if (clips.isEmpty()) { empty(c, W, headerH, H, new String[]{"Bảng ghim trống.", "Chép (Copy) chữ ở bất kỳ đâu — sẽ hiện ở đây để dán lại.", "Nhấn giữ một mục để ghim 📌 hoặc xoá."}); return; }
        float y = headerH + d * 4 - scroll[TAB_CLIP];
        pT.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < clips.size(); i++, y += clipRowH) {
            if (y + clipRowH < headerH || y > H) continue;
            ClipStore.Item it = clips.get(i);
            RectF r = new RectF(d * 6, y + d * 3, W - d * 6, y + clipRowH - d * 3);
            pF.setColor(downItem == i ? 0x33FFFFFF : it.pinned ? ((accent & 0x00FFFFFF) | 0x1F000000) : 0x14FFFFFF);
            c.drawRoundRect(r, d * 12, d * 12, pF);
            if (it.pinned) { pS.setColor((accent & 0x00FFFFFF) | 0x99000000); pS.setStrokeWidth(d); c.drawRoundRect(r, d * 12, d * 12, pS); }
            float tx = r.left + d * 12, maxW = r.width() - d * (it.pinned ? 44 : 24);
            pT.setTextSize(d * 13.5f); pT.setColor(0xFFEFF4F8);
            String t = it.text.replace('\n', ' ').replace('\t', ' ').trim();
            String l1 = cut(t, maxW), rest = t.substring(Math.min(t.length(), l1.length())).trim();
            String l2 = rest.length() > 0 ? cut(rest, maxW) : null;
            if (l2 != null && l2.length() < rest.length()) l2 = cut(rest, maxW - pT.measureText("…")) + "…";
            float base = l2 == null ? r.centerY() + d * 5 : r.centerY() - d * 2;
            c.drawText(l1, tx, base, pT);
            if (l2 != null) { pT.setColor(0xAAEFF4F8); c.drawText(l2, tx, base + d * 17, pT); }
            if (it.pinned) { pE.setTextSize(d * 14); c.drawText("📌", r.right - d * 18, r.top + d * 20, pE); }
            if (menuIndex == i) {
                pF.setColor(0xE60B0D11); c.drawRoundRect(r, d * 12, d * 12, pF);
                float bw = Math.min(d * 130, r.width() * 0.42f), bh = r.height() - d * 12;
                menuPin.set(r.centerX() - bw - d * 6, r.centerY() - bh / 2, r.centerX() - d * 6, r.centerY() + bh / 2);
                menuDel.set(r.centerX() + d * 6, r.centerY() - bh / 2, r.centerX() + bw + d * 6, r.centerY() + bh / 2);
                pF.setColor(accent); c.drawRoundRect(menuPin, bh / 2, bh / 2, pF);
                pF.setColor(0xFFFF3B5C); c.drawRoundRect(menuDel, bh / 2, bh / 2, pF);
                pT.setTextAlign(Paint.Align.CENTER); pT.setTextSize(d * 13);
                pT.setColor(0xFF0B0D10); c.drawText(it.pinned ? "Bỏ ghim" : "📌 Ghim", menuPin.centerX(), menuPin.centerY() + d * 4.5f, pT);
                pT.setColor(0xFFFFFFFF); c.drawText("Xoá", menuDel.centerX(), menuDel.centerY() + d * 4.5f, pT);
                pT.setTextAlign(Paint.Align.LEFT);
            }
        }
        pT.setTextAlign(Paint.Align.CENTER);
    }

    private String cut(String t, float w) {
        int n = pT.breakText(t, true, w, null);
        if (n >= t.length()) return t;
        int sp = t.lastIndexOf(' ', n);
        return t.substring(0, sp > n / 2 ? sp : Math.max(1, n));
    }

    // ---------- nut tieu de kieu tuong lai: khung vat goc, vien neon gradient, bieu tuong net phat sang ----------
    private static final int CYAN = 0xFF00E5FF;
    private final Paint pG = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Path chamfer(RectF r, float k) {
        Path p = new Path();
        p.moveTo(r.left + k, r.top); p.lineTo(r.right - k, r.top); p.lineTo(r.right, r.top + k); p.lineTo(r.right, r.bottom - k);
        p.lineTo(r.right - k, r.bottom); p.lineTo(r.left + k, r.bottom); p.lineTo(r.left, r.bottom - k); p.lineTo(r.left, r.top + k); p.close();
        return p;
    }

    private void neon(Canvas c, Path p, float w) {
        pG.setStyle(Paint.Style.STROKE); pG.setStrokeCap(Paint.Cap.ROUND); pG.setStrokeJoin(Paint.Join.ROUND);
        pG.setStrokeWidth(w * 3.2f); pG.setColor(0x4000E5FF);
        if (Build.VERSION.SDK_INT >= 28) pG.setMaskFilter(new android.graphics.BlurMaskFilter(w * 2.2f, android.graphics.BlurMaskFilter.Blur.NORMAL));
        c.drawPath(p, pG); pG.setMaskFilter(null);
        pG.setStrokeWidth(w); pG.setColor(0xFFE9FCFF); c.drawPath(p, pG);
    }

    private void sparkle(Canvas c, float x, float y, float s) {
        Path p = new Path(); float q = s * 0.18f;
        p.moveTo(x, y - s); p.quadTo(x + q, y - q, x + s, y); p.quadTo(x + q, y + q, x, y + s); p.quadTo(x - q, y + q, x - s, y); p.quadTo(x - q, y - q, x, y - s);
        pF.setColor(accent); c.drawPath(p, pF);
    }

    private static void fit(float w, float h, RectF box) {
        if (w <= 0 || h <= 0) return;
        float s = Math.min(box.width() / w, box.height() / h), cx = box.centerX(), cy = box.centerY();
        box.set(cx - w * s / 2, cy - h * s / 2, cx + w * s / 2, cy + h * s / 2);
    }

    // ================= cham =================
    private int headerAt(float x, float y) {
        if (y > headerH) return -1;
        for (int i = 0; i < hRect.size(); i++) { RectF r = hRect.get(i); if (x >= r.left - d * 3 && x <= r.right + d * 3) return hId.get(i); }
        return -1;
    }

    private int itemAt(float x, float y) {
        int W = getWidth();
        if (tab == TAB_EMOJI) {
            float top = contentTop(TAB_EMOJI);
            if (y < top) return -1;
            float ec = (W - d * 8) / ecols;
            int col = (int) ((x - d * 4) / ec), r = (int) ((y - top - d * 4 + scroll[TAB_EMOJI]) / ec);
            if (col < 0 || col >= ecols || r < 0) return -1;
            int i = r * ecols + col; return i < emojis().length ? i : -1;
        }
        if (y < headerH) return -1;
        if (tab == TAB_STICKER) {
            int col = (int) ((x - d * 4) / cell), r = (int) ((y - headerH - d * 4 + scroll[TAB_STICKER]) / cell);
            if (col < 0 || col >= cols || r < 0) return -1;
            int i = r * cols + col; return i < items.size() ? i : -1;
        }
        int i = (int) ((y - headerH - d * 4 + scroll[TAB_CLIP]) / clipRowH);
        return i >= 0 && i < clips.size() ? i : -1;
    }

    private int catAt(float x, float y) {
        if (tab != TAB_EMOJI || y < headerH || y > headerH + catH) return -1;
        int n = Emoji.TAB_ICONS.length;
        int i = (int) ((x - d * 4) / ((getWidth() - d * 8) / n));
        return i >= 0 && i < n ? i : -1;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; lastY = y; dragging = false; longFired = false; downItem = -1;
                downBtn = headerAt(x, y);
                if (downBtn == H_DEL && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onPanelDelete(); postDelayed(repeatDel, 400); }
                else if (downBtn < 0 && catAt(x, y) < 0) {
                    if (menuIndex >= 0 && tab == TAB_CLIP) { invalidate(); return true; }
                    downItem = itemAt(x, y);
                    if (downItem >= 0) postDelayed(longPress, 450);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(y - downY) > d * 8 && downBtn < 0) { dragging = true; removeCallbacks(longPress); downItem = -1; }
                if (dragging) { scroll[tab] = Math.max(0, Math.min(maxScroll(tab), scroll[tab] - (y - lastY))); invalidate(); }
                lastY = y;
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress); removeCallbacks(repeatDel);
                if (!dragging && !longFired) tap(x, y);
                downBtn = -1; downItem = -1; dragging = false;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress); removeCallbacks(repeatDel); downBtn = -1; downItem = -1; dragging = false; invalidate();
                return true;
        }
        return true;
    }

    private void tap(float x, float y) {
        if (downBtn >= 0) {
            if (headerAt(x, y) != downBtn) return;
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (downBtn == H_ABC) { if (listener != null) listener.onStickerClose(); }
            else if (downBtn >= H_TAB && downBtn < H_TAB + 3) show(downBtn - H_TAB);
            else if (downBtn == H_PASTE) { if (listener != null) listener.onStickerImport(0); }
            else if (downBtn == H_GALLERY) { if (listener != null) listener.onStickerImport(1); }
            else if (downBtn == H_CREATE) { if (listener != null) listener.onStickerImport(2); }
            else if (downBtn == H_CLEAR) { ClipStore.get(getContext()).clearUnpinned(); reload(); }
            return;
        }
        int cat = catAt(x, y);
        if (cat >= 0) { emojiCat = cat; scroll[TAB_EMOJI] = 0; performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); return; }
        int it = itemAt(x, y);
        if (tab == TAB_EMOJI) {
            if (it >= 0 && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onEmoji(emojis()[it]); }
        } else if (tab == TAB_STICKER) {
            if (delIndex >= 0) {
                if (it == delIndex) { File f = items.get(it); cache.remove(f.getName()); f.delete(); reload(); }
                else delIndex = -1;
            } else if (it >= 0 && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onSticker(items.get(it)); }
        } else {
            if (menuIndex >= 0) {
                ClipStore.Item ci = menuIndex < clips.size() ? clips.get(menuIndex) : null;
                if (ci != null && menuPin.contains(x, y)) ClipStore.get(getContext()).togglePin(ci);
                else if (ci != null && menuDel.contains(x, y)) ClipStore.get(getContext()).remove(ci);
                reload();
            } else if (it >= 0 && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onClipPaste(clips.get(it).text); }
        }
    }
}
