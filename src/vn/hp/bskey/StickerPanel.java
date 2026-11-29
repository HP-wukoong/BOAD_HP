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
final class StickerPanel extends View {
    interface Listener {
        void onSticker(File f);
        void onStickerClose();
        /** 0 = dan tu bo nho tam, 1 = chon tu thu vien, 2 = tao moi */
        void onStickerImport(int kind);
    }

    private final float d;
    private Listener listener;
    private List<File> items = new ArrayList<File>();
    private final LruCache<String, Object> cache = new LruCache<String, Object>(48);
    private final HashSet<String> loading = new HashSet<String>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Handler worker;
    private final Paint pF = new Paint(Paint.ANTI_ALIAS_FLAG), pS = new Paint(Paint.ANTI_ALIAS_FLAG), pT = new Paint(Paint.ANTI_ALIAS_FLAG), pB = new Paint(Paint.FILTER_BITMAP_FLAG);
    private int accent = 0xFF3DDC84;
    private Typeface font;
    private float scroll, headerH, cell;
    private final int cols = 4;
    private int delIndex = -1;
    private final RectF[] btn = {new RectF(), new RectF(), new RectF(), new RectF()};
    private float downX, downY, lastY; private long downT; private boolean dragging; private int downItem = -1, downBtn = -1;
    private final Runnable longPress = new Runnable() { public void run() {
        if (downItem >= 0 && !dragging) { delIndex = downItem; downItem = -1; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate(); }
    }};

    StickerPanel(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        pS.setStyle(Paint.Style.STROKE);
        pT.setTextAlign(Paint.Align.CENTER);
        try { font = Typeface.createFromAsset(c.getAssets(), "Lexend.ttf"); } catch (Throwable t) { font = Typeface.DEFAULT; }
        pT.setTypeface(font);
    }

    void setListener(Listener l) { listener = l; }
    void setAccent(int a) { accent = a; invalidate(); }

    void reload() {
        items = StickerStore.list(getContext());
        delIndex = -1;
        if (scroll > maxScroll()) scroll = maxScroll();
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

    private float maxScroll() {
        int rows = (items.size() + cols - 1) / cols;
        return Math.max(0, rows * cell + d * 8 - (getHeight() - headerH));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        headerH = Math.min(46 * d, h * 0.2f);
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

    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        pF.setColor(0xF50B0D11); c.drawRect(0, 0, W, H, pF);
        // thanh tieu de: ABC | Nhan dan | Dan | +
        float bh = headerH - d * 10, y0 = d * 5;
        btn[0].set(d * 6, y0, d * 6 + 64 * d, y0 + bh);
        btn[3].set(W - d * 6 - 52 * d, y0, W - d * 6, y0 + bh);
        btn[2].set(btn[3].left - d * 8 - 52 * d, y0, btn[3].left - d * 8, y0 + bh);
        btn[1].set(btn[2].left - d * 8 - 52 * d, y0, btn[2].left - d * 8, y0 + bh);
        for (int i = 0; i < 4; i++) drawButton(c, i, downBtn == i);
        pT.setTextSize(d * 13); pT.setColor(0xCCFFFFFF);
        float tx = (btn[0].right + btn[1].left) / 2;
        c.drawText("Nhãn dán · " + items.size(), tx, headerH / 2 + d * 4.5f, pT);
        pF.setColor((accent & 0x00FFFFFF) | 0x66000000); c.drawRect(0, headerH - d, W, headerH, pF);

        c.save();
        c.clipRect(0, headerH, W, H);
        if (items.isEmpty()) {
            pT.setTextSize(d * 12.5f); pT.setColor(0xAAFFFFFF);
            String[] ls = {"Chưa có nhãn dán nào.", "Chép ảnh / GIF / link ảnh từ bình luận → nút Dán (thứ 2)", "Nút ảnh: chọn trong máy · nút lục giác: tạo nhãn có chữ", "Hoặc Chia sẻ ảnh → \"Lưu nhãn dán BS\""};
            float yy = headerH + (H - headerH) / 2 - d * 30;
            for (String l : ls) { c.drawText(l, W / 2f, yy, pT); yy += d * 20; }
        }
        float top = headerH + d * 4 - scroll;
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
        c.restore();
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

    private void drawButton(Canvas c, int i, boolean dn) {
        RectF r = btn[i];
        float k = r.height() * 0.28f;
        Path frame = chamfer(r, k);
        pF.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom, dn ? new int[]{0x6600E5FF, (accent & 0x00FFFFFF) | 0x66000000} : new int[]{0x2600E5FF, 0x0DFFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
        c.drawPath(frame, pF); pF.setShader(null);
        pS.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom, CYAN, accent, android.graphics.Shader.TileMode.CLAMP));
        pS.setStrokeWidth(d * 1.3f); c.drawPath(frame, pS); pS.setShader(null);
        // vach sang goc tren trai + diem nut goc duoi phai
        pS.setColor(0xCCFFFFFF); pS.setStrokeWidth(d * 1.6f);
        c.drawLine(r.left + k, r.top + d * 1.5f, r.left + k + r.width() * 0.22f, r.top + d * 1.5f, pS);
        pF.setColor(accent); c.drawCircle(r.right - k * 0.55f, r.bottom - k * 0.55f, d * 1.4f, pF);
        float cx = r.centerX(), cy = r.centerY(), u = r.height() * 0.085f, w = d * 1.7f;
        Path p = new Path();
        switch (i) {
            case 0: {
                pT.setTypeface(Typeface.create(font, Typeface.BOLD)); pT.setTextSize(d * 13); pT.setLetterSpacing(0.12f);
                pT.setShader(new android.graphics.LinearGradient(r.left, 0, r.right, 0, CYAN, accent, android.graphics.Shader.TileMode.CLAMP));
                Paint.FontMetrics fm = pT.getFontMetrics();
                c.drawText("ABC", cx, cy - (fm.ascent + fm.descent) / 2, pT);
                pT.setShader(null); pT.setLetterSpacing(0); pT.setTypeface(font);
                return;
            }
            case 1: { // dan tu bo nho tam: bang ky so + mui ten nap vao
                p.addRoundRect(new RectF(cx - 3.4f * u, cy - 3.6f * u, cx + 3.4f * u, cy + 4f * u), u, u, Path.Direction.CW);
                p.moveTo(cx - 1.6f * u, cy - 3.6f * u); p.lineTo(cx - 1.2f * u, cy - 4.8f * u); p.lineTo(cx + 1.2f * u, cy - 4.8f * u); p.lineTo(cx + 1.6f * u, cy - 3.6f * u);
                p.moveTo(cx, cy - 1.8f * u); p.lineTo(cx, cy + 1.8f * u);
                p.moveTo(cx - 1.5f * u, cy + 0.4f * u); p.lineTo(cx, cy + 1.9f * u); p.lineTo(cx + 1.5f * u, cy + 0.4f * u);
                neon(c, p, w);
                pF.setColor(CYAN); c.drawCircle(cx - 2.2f * u, cy + 2.9f * u, d * 1.3f, pF); c.drawCircle(cx + 2.2f * u, cy + 2.9f * u, d * 1.3f, pF);
                break;
            }
            case 2: { // thu vien: khung anh + nui + mat troi + tia lap lanh
                p.addRoundRect(new RectF(cx - 4.2f * u, cy - 3.2f * u, cx + 4.2f * u, cy + 3.2f * u), u * 0.8f, u * 0.8f, Path.Direction.CW);
                p.moveTo(cx - 4.2f * u, cy + 2.2f * u); p.lineTo(cx - 1.4f * u, cy - 0.6f * u); p.lineTo(cx + 0.6f * u, cy + 1.2f * u); p.lineTo(cx + 1.8f * u, cy + 0.2f * u); p.lineTo(cx + 4.2f * u, cy + 2.4f * u);
                p.addCircle(cx + 2f * u, cy - 1.5f * u, 0.8f * u, Path.Direction.CW);
                neon(c, p, w);
                sparkle(c, r.right - k * 1.25f, r.top + k * 1.15f, u * 1.3f);
                break;
            }
            case 3: { // tao moi: dau cong trong luc giac + tia lap lanh
                for (int q = 0; q < 6; q++) {
                    double a = Math.PI / 6 + q * Math.PI / 3; float x = cx + (float) Math.cos(a) * 4.4f * u, y = cy + (float) Math.sin(a) * 4.4f * u;
                    if (q == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                p.close();
                p.moveTo(cx, cy - 2f * u); p.lineTo(cx, cy + 2f * u); p.moveTo(cx - 2f * u, cy); p.lineTo(cx + 2f * u, cy);
                neon(c, p, w);
                sparkle(c, r.right - k * 1.2f, r.top + k * 1.1f, u * 1.2f);
                break;
            }
        }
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

    private int itemAt(float x, float y) {
        if (y < headerH) return -1;
        int col = (int) ((x - d * 4) / cell), r = (int) ((y - headerH - d * 4 + scroll) / cell);
        if (col < 0 || col >= cols || r < 0) return -1;
        int i = r * cols + col;
        return i < items.size() ? i : -1;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; lastY = y; downT = e.getEventTime(); dragging = false; downBtn = -1; downItem = -1;
                for (int i = 0; i < 4; i++) if (btn[i].contains(x, y)) downBtn = i;
                if (downBtn < 0) { downItem = itemAt(x, y); if (downItem >= 0) postDelayed(longPress, 450); }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(y - downY) > d * 8) { dragging = true; removeCallbacks(longPress); downItem = -1; }
                if (dragging) { scroll = Math.max(0, Math.min(maxScroll(), scroll - (y - lastY))); invalidate(); }
                lastY = y;
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (!dragging) {
                    if (downBtn >= 0 && btn[downBtn].contains(x, y)) {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        if (listener != null) { if (downBtn == 0) listener.onStickerClose(); else listener.onStickerImport(downBtn - 1); }
                    } else {
                        int it = itemAt(x, y);
                        if (delIndex >= 0) {
                            if (it == delIndex) {
                                File f = items.get(it);
                                cache.remove(f.getName());
                                if (f.delete()) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                                reload();
                            } else delIndex = -1;
                        } else if (it >= 0 && it == downItem && listener != null) {
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                            listener.onSticker(items.get(it));
                        }
                    }
                }
                downBtn = -1; downItem = -1; dragging = false;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress); downBtn = -1; downItem = -1; dragging = false; invalidate();
                return true;
        }
        return true;
    }
}
