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
    private android.graphics.PathEffect dashFx;
    private android.graphics.PathEffect dash() { if (dashFx == null) dashFx = new android.graphics.DashPathEffect(new float[]{d * 6, d * 4}, 0); return dashFx; }
    private final RectF trR = new RectF();
    /** RectF dung lai cho lenh ve tuc thoi (khong cap phat moi khung hinh) */
    private RectF tr(float l, float t, float r, float b) { trR.set(l, t, r, b); return trR; }
    interface Listener {
        void onSticker(File f);
        void onStickerClose();
        /** 0 = dan tu bo nho tam, 1 = chon tu thu vien, 2 = tao moi */
        void onStickerImport(int kind);
        /** sua nhan dan da tao (anh tinh) */
        void onStickerEdit(File f);
        void onEmoji(String e);
        void onPanelDelete();
        void onClipPaste(String text);
        /** dan roi gui luon (Enter / hanh dong Gui cua o nhap) */
        void onClipSend(String text);
        /** mo khung soan ghim: text=null -> tao moi */
        void onClipEdit(String text);
        /** mo o tim (go chu tren ban phim) cho muc tab */
        void onPanelSearch(int tab);
        /** gan tu khoa cho anh (go tren ban phim) */
        void onPanelTag(File f);
    }

    static final int TAB_EMOJI = 0, TAB_STICKER = 1, TAB_CLIP = 2, TAB_GIF = 3;
    private static final int H_ABC = 0, H_TAB = 10, H_DEL = 23, H_CLEAR = 24, H_ADD = 25;
    /** o dau luoi: dau cong (them anh dong / tao nhan dan) */
    private static final int PLUS = -10;

    private final float d;
    private Listener listener;
    private int tab = TAB_EMOJI;
    private List<File> items = new ArrayList<File>(), gifs = new ArrayList<File>();
    /** luoi anh dang xem (da loc theo chu de / o tim) */
    private List<File> view = new ArrayList<File>();
    private List<File> grid() { return view; }
    private List<File> all() { return tab == TAB_GIF ? gifs : items; }
    // ---- loc thong minh ----
    static final int F_FREQ = -2, F_ALL = -1;
    private static final int C_SEARCH = -100, C_CLEAR = -101;
    /** bo loc moi muc: F_FREQ / F_ALL / chi so chu de */
    private final int[] filt = {F_ALL, F_ALL, F_ALL, F_ALL};
    private final boolean[] filtSet = new boolean[4];
    /** cau dang tim moi muc (null = khong tim) */
    private final String[] query = new String[4];
    private final float[] chipScroll = new float[4];
    private final List<RectF> cRect = new ArrayList<RectF>();
    private final List<Integer> cId = new ArrayList<Integer>();
    private float chipMax;
    private boolean chipDrag;
    private String[] emojiHits;
    private SmartIndex smart() { return SmartIndex.get(getContext()); }
    /** o dau cong chi hien o "Tat ca" */
    private boolean showPlus() { return query[tab] == null && filt[tab] == F_ALL; }

    private void rebuildView() {
        if (!isGrid(tab)) return;
        List<File> a = all();
        SmartIndex s = smart();
        if (query[tab] != null) view = s.search(a, query[tab]);
        else if (filt[tab] == F_FREQ) view = s.frequent(a);
        else if (filt[tab] >= 0 && filt[tab] < s.topics.size()) view = s.topic(a, s.topics.get(filt[tab]));
        else view = a;
    }

    /** dat cau tim tu ngoai (o tim tren ban phim, goi y khi go chu) */
    void setQuery(int t, String q) {
        query[t] = q == null || q.trim().length() == 0 ? null : q.trim();
        scroll[t] = 0; chipScroll[t] = 0;
        if (t == TAB_EMOJI) emojiHits = query[t] == null ? null : smart().emojis(query[t]).toArray(new String[0]);
    }
    private static boolean isGrid(int t) { return t == TAB_STICKER || t == TAB_GIF; }
    private List<ClipStore.Item> clips = new ArrayList<ClipStore.Item>();
    private String[] recent = new String[0];
    private int emojiCat = 1;
    private final LruCache<String, Object> cache = new LruCache<String, Object>(64) {
        @Override protected void entryRemoved(boolean evicted, String k, Object o, Object n) {
            if (o instanceof Animatable) ((Animatable) o).stop();
            if (o instanceof Drawable && o != n) ((Drawable) o).setCallback(null);
        }
    };
    private final HashSet<String> loading = new HashSet<String>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Handler worker, sworker;
    /** anh tinh (khung dau) cua moi nhan: luon co de hien ngay, luu dia trong cache/thumbs -> lan sau mo tuc thi */
    private final LruCache<String, Bitmap> stat = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final HashSet<String> sLoading = new HashSet<String>();
    private final Paint pF = new Paint(Paint.ANTI_ALIAS_FLAG), pS = new Paint(Paint.ANTI_ALIAS_FLAG), pT = new Paint(Paint.ANTI_ALIAS_FLAG), pB = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint pE = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = 0xFF3DDC84;
    private Typeface font;
    private final float[] scroll = new float[4];
    private float headerH, cell, catH, clipRowH;
    private final int cols = 4, ecols = 8;
    private int delIndex = -1, menuIndex = -1;
    private final List<RectF> hRect = new ArrayList<RectF>();
    private final List<Integer> hId = new ArrayList<Integer>();
    private final RectF sEdit = new RectF(), sDel = new RectF(), sTag = new RectF();
    /** khoa bo nho dem kem thoi diem sua -> anh vua chinh sua hien ngay */
    /** khoa bo dem = ten + thoi diem sua, tinh 1 lan khi nap danh sach (khong goi lastModified moi khung hinh -> do giat) */
    private final java.util.HashMap<String, String> keys = new java.util.HashMap<String, String>();
    private String ckey(File f) { String k = keys.get(f.getName()); if (k == null) { k = f.getName() + "@" + f.lastModified(); keys.put(f.getName(), k); } return k; }
    private final java.util.HashMap<String, Long> loadAt = new java.util.HashMap<String, Long>();
    private boolean editable(File f) { if (tab == TAB_GIF) return false; String e = StickerStore.ext(f.getName()); return e.equals("png") || e.equals("jpg") || e.equals("jpeg") || e.equals("webp"); }
    private final RectF menuPin = new RectF(), menuDel = new RectF(), menuEdit = new RectF();
    private int sendDown = -1;
    private float downX, downY, lastY; private boolean dragging; private int downItem = -1, downBtn = -1;
    private boolean longFired;
    private final Runnable longPress = new Runnable() { public void run() {
        if (downItem < 0 || dragging) return;
        if (isGrid(tab)) { if (downItem < 0) return; delIndex = downItem; }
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
    /** so cot o ghim (kieu Gboard): 2 cot, man rong 3 cot */
    private int ccols() { return getWidth() > 560 * d ? 3 : 2; }
    private float cw() { return (getWidth() - d * 8) / ccols(); }
    /** o cua muc ghim thu i (toa do man hinh) */
    private RectF clipRect(int i) {
        int col = i % ccols(), row = i / ccols();
        float x = d * 4 + col * cw(), y = headerH + d * 4 - scroll[TAB_CLIP] + row * clipRowH;
        return new RectF(x + d * 3, y + d * 3, x + cw() - d * 3, y + clipRowH - d * 3);
    }
    private RectF sendRect(RectF r) { float s = d * 30; return new RectF(r.right - s - d * 5, r.bottom - s - d * 5, r.right - d * 5, r.bottom - d * 5); }

    void show(int t) { show(t, null); }

    /** mo muc t; q != null -> loc ngay theo cau tim */
    void show(int t, String q) {
        tab = t;
        if (t == TAB_EMOJI) emojiCat = recent.length > 0 ? 0 : 1;
        setQuery(t, q);
        reload();
    }

    void reload() {
        items = StickerStore.list(getContext());
        gifs = StickerStore.listGifs(getContext());
        if (isGrid(tab) && !filtSet[tab]) {   // lan dau: co >= 4 anh hay dung thi mo "Hay dung"
            filtSet[tab] = true;
            filt[tab] = smart().frequent(all()).size() >= 4 ? F_FREQ : F_ALL;
        }
        rebuildView();
        keys.clear();
        clips = ClipStore.get(getContext()).ordered();
        delIndex = -1; menuIndex = -1;
        for (int i = 0; i < 4; i++) scroll[i] = Math.max(0, Math.min(maxScroll(i), scroll[i]));
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (worker == null) { HandlerThread t = new HandlerThread("stickers"); t.start(); worker = new Handler(t.getLooper()); }
        if (sworker == null) { HandlerThread t = new HandlerThread("sticker-thumbs"); t.start(); sworker = new Handler(t.getLooper()); }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (worker != null) { worker.getLooper().quitSafely(); worker = null; }
        if (sworker != null) { sworker.getLooper().quitSafely(); sworker = null; }
        sLoading.clear();
        stopAll(); cache.evictAll(); loading.clear(); loadAt.clear();
    }

    @Override protected void onVisibilityChanged(View v, int vis) {
        super.onVisibilityChanged(v, vis);
        if (vis != VISIBLE) stopAll();
    }

    private void stopAll() {
        for (Object o : cache.snapshot().values()) if (o instanceof Animatable) ((Animatable) o).stop();
    }

    private String[] emojis() { if (emojiHits != null) return emojiHits; return emojiCat == 0 ? recent : Emoji.CATS[emojiCat]; }
    private float contentTop(int t) { return headerH + (t == TAB_EMOJI || isGrid(t) ? catH : 0); }

    private float maxScroll(int t) {
        float content;
        if (isGrid(t)) content = t != tab ? 0 : ((view.size() + (showPlus() ? 1 : 0) + cols - 1) / cols) * cell + d * 8;
        else if (t == TAB_EMOJI) content = ((emojis().length + ecols - 1) / ecols) * ((getWidth() - d * 8) / ecols) + d * 8;
        else content = ((clips.size() + ccols() - 1) / ccols()) * clipRowH + d * 8;
        return Math.max(0, content - (getHeight() - contentTop(t)));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        headerH = Math.min(46 * d, h * 0.2f);
        catH = 36 * d;
        clipRowH = 92 * d;
        cell = (w - d * 8) / cols;
    }

    // drawable dong (AnimatedImageDrawable) goi lai de ve khung moi
    private Bitmap hdrBmp;
    private String hdrKey;
    private boolean frameQueued;
    private final Runnable frameR = new Runnable() { public void run() { frameQueued = false; invalidate(); } };
    /** nhieu anh dong cung bao khung moi -> gop thanh 1 lan ve moi nhip man hinh (het giat) */
    @Override public void invalidateDrawable(Drawable who) { if (!frameQueued) { frameQueued = true; postOnAnimation(frameR); } }
    @Override protected boolean verifyDrawable(Drawable who) { return true; }

    /** anh tinh thu nho: bo nho -> dia (cache/thumbs) -> giai ma khung dau */
    private Bitmap still(final File f) {
        final String key = ckey(f);
        Bitmap b = stat.get(key);
        if (b != null || sworker == null || sLoading.contains(key)) return b;
        sLoading.add(key);
        final int sz = Math.max(64, (int) cell);
        final File disk = new File(new File(getContext().getCacheDir(), "thumbs"), key.replaceAll("[^A-Za-z0-9._-]", "_") + ".png");
        sworker.post(new Runnable() { public void run() {
            Bitmap r = null;
            try {
                if (disk.isFile()) r = BitmapFactory.decodeFile(disk.getPath());
                if (r == null) {
                    if (Build.VERSION.SDK_INT >= 28) {
                        r = ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), new ImageDecoder.OnHeaderDecodedListener() {
                            public void onHeaderDecoded(ImageDecoder dec, ImageDecoder.ImageInfo info, ImageDecoder.Source src) {
                                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                                float s = Math.min(1f, (float) sz / Math.max(w, h));
                                dec.setTargetSize(Math.max(1, (int) (w * s)), Math.max(1, (int) (h * s)));
                                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            }
                        });
                    } else {
                        BitmapFactory.Options op = new BitmapFactory.Options(); op.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(f.getPath(), op);
                        int s = 1; while (Math.max(op.outWidth, op.outHeight) / (s * 2) >= sz) s *= 2;
                        op = new BitmapFactory.Options(); op.inSampleSize = s;
                        r = BitmapFactory.decodeFile(f.getPath(), op);
                    }
                    if (r != null) try { disk.getParentFile().mkdirs(); java.io.FileOutputStream o = new java.io.FileOutputStream(disk); r.compress(Bitmap.CompressFormat.PNG, 100, o); o.close(); } catch (Throwable ignored) { }
                }
            } catch (Throwable ignored) { }
            final Bitmap res = r;
            ui.post(new Runnable() { public void run() { sLoading.remove(key); if (res != null) { stat.put(key, res); invalidate(); } } });
        }});
        return null;
    }

    private Object thumb(final File f) {
        final String key = ckey(f);
        Object o = cache.get(key);
        if (o != null || worker == null) return o;
        Long t0 = loadAt.get(key);
        if (loading.contains(key) && t0 != null && android.os.SystemClock.uptimeMillis() - t0 < 4000) return null;   // dang nap (qua 4 giay coi nhu treo -> nap lai)
        loading.add(key); loadAt.put(key, android.os.SystemClock.uptimeMillis());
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
                loading.remove(key); loadAt.remove(key);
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
        // dau bang ve 1 lan vao anh, cac khung sau (anh dong chay) chi dan lai -> do ton CPU, het giat
        String hk = tab + "/" + downBtn + "/" + accent + "/" + W + "/" + (int) headerH + "/" + clips.size();
        if (hdrBmp == null || !hk.equals(hdrKey)) {
            if (hdrBmp == null || hdrBmp.getWidth() != W || hdrBmp.getHeight() != Math.max(1, (int) Math.ceil(headerH))) {
                if (hdrBmp != null) hdrBmp.recycle();
                hdrBmp = Bitmap.createBitmap(Math.max(1, W), Math.max(1, (int) Math.ceil(headerH)), Bitmap.Config.ARGB_8888);
            } else hdrBmp.eraseColor(0);
            drawHeader(new Canvas(hdrBmp), W);
            hdrKey = hk;
        }
        c.drawBitmap(hdrBmp, 0, 0, null);
        c.save();
        c.clipRect(0, headerH, W, H);
        if (tab == TAB_EMOJI) drawEmoji(c, W, H);
        else if (isGrid(tab)) { drawChips(c, W); drawStickers(c, W, H); }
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
            int[] order = {TAB_GIF, TAB_STICKER, TAB_EMOJI};   // anh dong -> nhan dan -> emoji
            for (int i = 0; i < 3; i++) { RectF r = new RectF(x, y0, x + bw, y0 + bh); addH(r, H_TAB + order[i]); x += bw + d * 3; }
        }
        int[] acts = isGrid(tab) ? new int[0] : tab == TAB_EMOJI ? new int[]{H_DEL} : new int[]{H_ADD, H_CLEAR};
        float rx = W - d * 6;
        for (int i = acts.length - 1; i >= 0; i--) { RectF r = new RectF(rx - bw, y0, rx, y0 + bh); addH(r, acts[i]); rx -= bw + gap; }
        for (int i = 0; i < hRect.size(); i++) drawHButton(c, hRect.get(i), hId.get(i));
        if (tab == TAB_CLIP) {
            pT.setTextSize(d * 14); pT.setColor(0xFFE9FCFF); pT.setTypeface(Typeface.create(font, Typeface.BOLD));
            float tl = hRect.get(0).right + d * 6, tr = hRect.get(hRect.size() - 1).left - d * 6;
            c.drawText("BẢNG GHIM · " + clips.size(), (tl + tr) / 2f, headerH / 2 + d * 5, pT);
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
        if (id >= H_TAB && id < H_TAB + 4) { pS.setColor(0xCCFFFFFF); pS.setStrokeWidth(d * 1.6f); if (sel) c.drawLine(r.left + k, r.bottom - d * 1.5f, r.right - k, r.bottom - d * 1.5f, pS); }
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
            case H_TAB + TAB_GIF: {   // chu GIF trong khung
                pT.setTypeface(Typeface.create(font, Typeface.BOLD)); pT.setTextSize(r.height() * 0.30f); pT.setLetterSpacing(0.05f);
                pT.setShader(new android.graphics.LinearGradient(r.left, 0, r.right, 0, CYAN, accent, android.graphics.Shader.TileMode.CLAMP));
                Paint.FontMetrics fm = pT.getFontMetrics();
                c.drawText("GIF", cx, cy - (fm.ascent + fm.descent) / 2, pT);
                pT.setShader(null); pT.setLetterSpacing(0); pT.setTypeface(font);
                return;
            }
            case H_TAB + TAB_STICKER:
                p.moveTo(cx - 3.6f * u, cy - 3.6f * u); p.lineTo(cx + 3.6f * u, cy - 3.6f * u); p.lineTo(cx + 3.6f * u, cy + 1f * u);
                p.lineTo(cx + 1f * u, cy + 3.6f * u); p.lineTo(cx - 3.6f * u, cy + 3.6f * u); p.close();
                p.moveTo(cx + 3.6f * u, cy + 1f * u); p.lineTo(cx + 1f * u, cy + 1f * u); p.lineTo(cx + 1f * u, cy + 3.6f * u);
                neon(c, p, w);
                sparkle(c, cx - 1f * u, cy - 1f * u, u * 1.4f);
                break;
            case H_TAB + TAB_CLIP:
                p.addRoundRect(new RectF(cx - 3.4f * u, cy - 3.6f * u, cx + 3.4f * u, cy + 4f * u), u, u, Path.Direction.CW);
                p.moveTo(cx - 1.6f * u, cy - 3.6f * u); p.lineTo(cx - 1.2f * u, cy - 4.8f * u); p.lineTo(cx + 1.2f * u, cy - 4.8f * u); p.lineTo(cx + 1.6f * u, cy - 3.6f * u);
                { p.moveTo(cx - 1.8f * u, cy - 1f * u); p.lineTo(cx + 1.8f * u, cy - 1f * u); p.moveTo(cx - 1.8f * u, cy + 1f * u); p.lineTo(cx + 1.8f * u, cy + 1f * u); p.moveTo(cx - 1.8f * u, cy + 2.6f * u); p.lineTo(cx + 0.6f * u, cy + 2.6f * u); }
                neon(c, p, w);
                break;
            case H_DEL:
                p.moveTo(cx - 4.4f * u, cy); p.lineTo(cx - 1.8f * u, cy - 3f * u); p.lineTo(cx + 4f * u, cy - 3f * u); p.lineTo(cx + 4f * u, cy + 3f * u); p.lineTo(cx - 1.8f * u, cy + 3f * u); p.close();
                p.moveTo(cx - 0.2f * u, cy - 1.4f * u); p.lineTo(cx + 2.4f * u, cy + 1.4f * u); p.moveTo(cx + 2.4f * u, cy - 1.4f * u); p.lineTo(cx - 0.2f * u, cy + 1.4f * u);
                neon(c, p, w);
                break;
            case H_ADD: // dau cong: tao ghim thu cong
                p.moveTo(cx, cy - 3.6f * u); p.lineTo(cx, cy + 3.6f * u); p.moveTo(cx - 3.6f * u, cy); p.lineTo(cx + 3.6f * u, cy);
                neon(c, p, w * 1.15f);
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
    private final int[] eBudget = {0};
    private final RectF eDst = new RectF();
    private final Paint pBmp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private boolean eMore;
    /** ve emoji 3D; tra false neu khong co anh (se ve bang font he thong) */
    private boolean drawE(Canvas c, String e, float cx, float cy, float sz, int alpha) {
        if (!Emoji.use3d) return false;
        android.graphics.Bitmap b = Emoji.img3d(getContext().getAssets(), e, eBudget);
        if (b == null) {
            if (Emoji.has3dPending(e)) { eMore = true; return true; }   // co anh nhung chua giai ma -> khung sau
            return false;
        }
        eDst.set(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2);
        pBmp.setAlpha(alpha);
        c.drawBitmap(b, null, eDst, pBmp);
        return true;
    }

    private void drawEmoji(Canvas c, int W, int H) {
        eBudget[0] = 24; eMore = false;
        cRect.clear(); cId.clear();
        if (query[TAB_EMOJI] != null) {   // dang tim emoji: hang chip cau tim + bo loc
            chipMax = 0; float y0 = headerH + d * 5, y1 = headerH + catH - d * 5;
            addChip(c, d * 6, y0, y1, "🔍", "“" + query[TAB_EMOJI] + "” · " + emojis().length, C_SEARCH, true, false);
            addChip(c, chipMax + d * 6, y0, y1, null, "✕ Bỏ lọc", C_CLEAR, false, false);
        } else {
            int n = Emoji.TAB_ICONS.length + 1;
            float cw = (W - d * 8) / n;
            for (int i = 0; i < n; i++) {
                RectF r = new RectF(d * 4 + i * cw, headerH + d * 3, d * 4 + (i + 1) * cw, headerH + catH - d * 3);
                if (i == 0) {   // o tim
                    cRect.add(r); cId.add(C_SEARCH);
                    pS.setColor(0xB3E9FCFF); pS.setStrokeWidth(d * 1.8f); pS.setStrokeCap(Paint.Cap.ROUND);
                    float rr = d * 5.5f, cx = r.centerX() - d * 1.5f, cy = r.centerY() - d * 1.5f;
                    c.drawCircle(cx, cy, rr, pS); c.drawLine(cx + rr * 0.72f, cy + rr * 0.72f, cx + rr * 1.6f, cy + rr * 1.6f, pS);
                    pS.setStrokeCap(Paint.Cap.BUTT);
                    continue;
                }
                int k = i - 1;
                if (k == emojiCat) { pF.setColor((accent & 0x00FFFFFF) | 0x33000000); c.drawRoundRect(r, d * 9, d * 9, pF); }
                pE.setTextSize(d * 17); pE.setAlpha(k == emojiCat ? 255 : 150);
                Paint.FontMetrics fm = pE.getFontMetrics();
                if (!drawE(c, Emoji.TAB_ICONS[k], r.centerX(), r.centerY(), d * 20, k == emojiCat ? 255 : 150))
                    c.drawText(Emoji.TAB_ICONS[k], r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, pE);
            }
            pE.setAlpha(255);
        }
        float top = contentTop(TAB_EMOJI);
        c.save(); c.clipRect(0, top, W, H);
        String[] es = emojis();
        if (es.length == 0) empty(c, W, top, H, new String[]{query[TAB_EMOJI] != null ? "Không có emoji khớp “" + query[TAB_EMOJI] + "”" : "Chưa có emoji dùng gần đây"});
        float ec = (W - d * 8) / ecols, y0 = top + d * 4 - scroll[TAB_EMOJI];
        pE.setTextSize(Math.min(ec * 0.62f, d * 28));
        Paint.FontMetrics fm = pE.getFontMetrics();
        for (int i = 0; i < es.length; i++) {
            float x = d * 4 + (i % ecols) * ec, y = y0 + (i / ecols) * ec;
            if (y + ec < top || y > H) continue;
            if (downItem == i) { pF.setColor(0x33FFFFFF); c.drawRoundRect(tr(x + d * 2, y + d * 2, x + ec - d * 2, y + ec - d * 2), d * 10, d * 10, pF); }
            if (!drawE(c, es[i], x + ec / 2, y + ec / 2, Math.min(ec * 0.74f, d * 34), 255))
                c.drawText(es[i], x + ec / 2, y + ec / 2 - (fm.ascent + fm.descent) / 2, pE);
        }
        c.restore();
        if (eMore) postInvalidateOnAnimation();
    }

    // ---- hang chip loc thong minh ----
    private final RectF chipTmp = new RectF();
    private void addChip(Canvas c, float x, float y0, float y1, String icon, String label, int id, boolean sel, boolean accentFill) {
        pT.setTextSize(d * 12.5f);
        float iw = icon != null ? d * 20 : 0, tw = label != null ? pT.measureText(label) : 0;
        float w = d * 12 + iw + (label != null && icon != null ? d * 4 : 0) + tw + d * 12;
        float sx = x - chipScroll[tab];
        RectF r = new RectF(sx, y0, sx + w, y1);
        cRect.add(r); cId.add(id);
        if (r.right >= 0 && r.left <= getWidth()) {
            pF.setColor(accentFill ? accent : sel ? (accent & 0x00FFFFFF) | 0x40000000 : 0x14FFFFFF);
            c.drawRoundRect(r, r.height() / 2, r.height() / 2, pF);
            pS.setStrokeWidth(d); pS.setColor(sel ? accent : 0x26FFFFFF); c.drawRoundRect(r, r.height() / 2, r.height() / 2, pS);
            float cx = r.left + d * 12;
            if (icon != null) {
                if (!drawE(c, icon, cx + iw / 2, r.centerY(), d * 17, 255)) {
                    pE.setTextSize(d * 14); Paint.FontMetrics fm = pE.getFontMetrics();
                    c.drawText(icon, cx + iw / 2, r.centerY() - (fm.ascent + fm.descent) / 2, pE);
                }
                cx += iw + d * 4;
            }
            if (label != null) {
                pT.setColor(accentFill ? 0xFF0B0D11 : sel ? 0xFFFFFFFF : 0xCCE9FCFF);
                pT.setTextAlign(Paint.Align.LEFT);
                Paint.FontMetrics fm = pT.getFontMetrics();
                c.drawText(label, cx, r.centerY() - (fm.ascent + fm.descent) / 2, pT);
                pT.setTextAlign(Paint.Align.CENTER);
            }
        }
        chipMax = Math.max(chipMax, x + w);
    }

    private void drawChips(Canvas c, int W) {
        cRect.clear(); cId.clear(); chipMax = 0;
        eBudget[0] = 16; eMore = false;
        float y0 = headerH + d * 5, y1 = headerH + catH - d * 5, x = d * 6, g = d * 6;
        if (query[tab] != null) {
            addChip(c, x, y0, y1, "🔍", "“" + query[tab] + "” · " + view.size(), C_SEARCH, true, false);
            x = cRect.get(cRect.size() - 1).right + chipScroll[tab] + g;
            addChip(c, x, y0, y1, null, "✕ Bỏ lọc", C_CLEAR, false, false);
        } else {
            addChip(c, x, y0, y1, "🔍", "Tìm", C_SEARCH, false, false); x = chipMax + g;
            if (!smart().frequent(all()).isEmpty()) { addChip(c, x, y0, y1, "⭐", "Hay dùng", F_FREQ, filt[tab] == F_FREQ, false); x = chipMax + g; }
            addChip(c, x, y0, y1, null, "Tất cả", F_ALL, filt[tab] == F_ALL, false); x = chipMax + g;
            List<SmartIndex.Topic> ts = smart().topicsFor(all());
            for (SmartIndex.Topic tp : ts) {
                int idx = smart().topics.indexOf(tp);
                addChip(c, x, y0, y1, tp.icon, tp.label, idx, filt[tab] == idx, false); x = chipMax + g;
            }
        }
        chipMax += d * 6;
        // mo dan 2 dau khi cuon ngang
        if (chipMax > W) {
            float cs = chipScroll[tab];
            if (cs > 1) { pF.setShader(new android.graphics.LinearGradient(0, 0, d * 22, 0, 0xF50B0D11, 0x000B0D11, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(0, headerH, d * 22, headerH + catH, pF); pF.setShader(null); }
            if (cs < chipMax - W - 1) { pF.setShader(new android.graphics.LinearGradient(W - d * 22, 0, W, 0, 0x000B0D11, 0xF50B0D11, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(W - d * 22, headerH, W, headerH + catH, pF); pF.setShader(null); }
        }
        if (eMore) postInvalidateOnAnimation();
    }

    private int chipAt(float x, float y) {
        if (y < headerH || y > headerH + catH) return Integer.MIN_VALUE;
        for (int i = 0; i < cRect.size(); i++) { RectF r = cRect.get(i); if (x >= r.left - d * 3 && x <= r.right + d * 3) return cId.get(i); }
        return Integer.MIN_VALUE;
    }

    // ---- nhan dan ----
    private int animSlots;
    private void drawStickers(Canvas c, int W, int H) {
        animSlots = 0;
        List<File> items = grid();
        float ct = contentTop(tab);
        c.save(); c.clipRect(0, ct, W, H);
        float top = ct + d * 4 - scroll[tab];
        int off = showPlus() ? 1 : 0;
        if (items.isEmpty() && off == 0) {
            empty(c, W, ct, H, query[tab] != null
                ? new String[]{"Không có ảnh nào khớp “" + query[tab] + "”.", "Nhấn giữ một ảnh → 🏷 để gắn từ khoá cho nó."}
                : filt[tab] == F_FREQ ? new String[]{"Chưa có ảnh hay dùng — gửi vài ảnh là có."} : new String[]{"Chưa có ảnh nào trong chủ đề này."});
        }
        // o dau tien: dau cong
        if (off == 1 && top + cell > ct) {
            RectF pr = new RectF(d * 4 + d * 3, top + d * 3, d * 4 + cell - d * 3, top + cell - d * 3);
            pF.setColor(downItem == PLUS ? 0x33FFFFFF : 0x0FFFFFFF); c.drawRoundRect(pr, d * 12, d * 12, pF);
            pS.setColor((accent & 0x00FFFFFF) | 0x88000000); pS.setStrokeWidth(d * 1.4f);
            pS.setPathEffect(dash()); c.drawRoundRect(pr, d * 12, d * 12, pS); pS.setPathEffect(null);
            float pc = Math.min(pr.width(), pr.height()) * 0.16f;
            pS.setColor(accent); pS.setStrokeWidth(d * 3); pS.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(pr.centerX() - pc, pr.centerY() - d * 6, pr.centerX() + pc, pr.centerY() - d * 6, pS);
            c.drawLine(pr.centerX(), pr.centerY() - d * 6 - pc, pr.centerX(), pr.centerY() - d * 6 + pc, pS);
            pS.setStrokeCap(Paint.Cap.BUTT);
            pT.setTextSize(d * 10.5f); pT.setColor(0xCCE9FCFF);
            c.drawText(tab == TAB_GIF ? "Thêm GIF" : "Tạo nhãn", pr.centerX(), pr.centerY() + pc + d * 10, pT);
        }
        for (int i = 0; i < items.size(); i++) {
            int r = (i + off) / cols, col = (i + off) % cols;
            float x = d * 4 + col * cell, y = top + r * cell;
            if (y + cell < ct || y > H) {
                Object o = cache.get(ckey(items.get(i)));
                if (o instanceof Animatable) ((Animatable) o).stop();
                continue;
            }
            RectF cr = new RectF(x + d * 3, y + d * 3, x + cell - d * 3, y + cell - d * 3);
            pF.setColor(downItem == i ? 0x33FFFFFF : 0x14FFFFFF); c.drawRoundRect(cr, d * 12, d * 12, pF);
            String ext = StickerStore.ext(items.get(i).getName());
            boolean maybeAnim = ext.equals("gif") || ext.equals("webp");
            Bitmap st = still(items.get(i));
            Object o = maybeAnim && st != null ? thumb(items.get(i)) : null;   // anh tinh truoc, anh dong nap sau
            if (o == null || "x".equals(o)) o = st;
            RectF in = new RectF(cr.left + d * 5, cr.top + d * 5, cr.right - d * 5, cr.bottom - d * 5);
            if (o instanceof Drawable) {
                Drawable dr = (Drawable) o;
                if (dr instanceof Animatable) {   // toi da 8 anh dong chay cung luc (do giat)
                    if (animSlots < (tab == TAB_GIF ? 12 : 8)) { animSlots++; if (!((Animatable) dr).isRunning()) ((Animatable) dr).start(); }
                    else if (((Animatable) dr).isRunning()) ((Animatable) dr).stop();
                }
                fit(dr.getIntrinsicWidth(), dr.getIntrinsicHeight(), in);
                dr.setBounds((int) in.left, (int) in.top, (int) in.right, (int) in.bottom); dr.draw(c);
            } else if (o instanceof Bitmap) {
                Bitmap b = (Bitmap) o; fit(b.getWidth(), b.getHeight(), in); c.drawBitmap(b, null, in, pB);
            } else if (o == null) {
                pS.setColor(0x33FFFFFF); pS.setStrokeWidth(d * 2); c.drawCircle(cr.centerX(), cr.centerY(), d * 7, pS);
                postInvalidateDelayed(600);   // chi kiem lai cham, khong ve lien tuc
            }
            if (delIndex == i) {   // nhan giu: Gan tu khoa + Sua (anh tinh) + Xoa
                pF.setColor(0xC8000000); c.drawRoundRect(cr, d * 12, d * 12, pF);
                boolean ed = editable(items.get(i));
                int n = ed ? 3 : 2;
                float rr = Math.min(d * 13, cr.width() / (n * 2.6f)), cy = cr.centerY() - d * 4, step = cr.width() / n;
                sTag.set(cr.left + step * 0.5f - rr, cy - rr, cr.left + step * 0.5f + rr, cy + rr);
                if (ed) sEdit.set(cr.left + step * 1.5f - rr, cy - rr, cr.left + step * 1.5f + rr, cy + rr); else sEdit.setEmpty();
                float dx = cr.left + step * (n - 0.5f);
                sDel.set(dx - rr, cy - rr, dx + rr, cy + rr);
                pT.setTextSize(rr * 1.05f); pT.setColor(0xFFFFFFFF);
                pF.setColor(0xFF7A5CFF); c.drawOval(sTag, pF); c.drawText("#", sTag.centerX(), sTag.centerY() + rr * 0.38f, pT);
                if (ed) { pF.setColor(0xFF2A6CFF); c.drawOval(sEdit, pF); c.drawText("✎", sEdit.centerX(), sEdit.centerY() + rr * 0.38f, pT); }
                pF.setColor(0xFFFF3B5C); c.drawOval(sDel, pF); c.drawText("✕", sDel.centerX(), sDel.centerY() + rr * 0.38f, pT);
                pT.setTextSize(d * 8.5f); pT.setColor(0xCCFFFFFF);
                c.drawText("Từ khoá", sTag.centerX(), sTag.bottom + d * 11, pT);
                if (ed) c.drawText("Sửa", sEdit.centerX(), sEdit.bottom + d * 11, pT);
                c.drawText("Xoá", sDel.centerX(), sDel.bottom + d * 11, pT);
            }
        }
        c.restore();
    }

    // ---- bang ghim: luoi o kieu Gboard ----
    private void drawClips(Canvas c, int W, int H) {
        if (clips.isEmpty()) { empty(c, W, headerH, H, new String[]{"Bảng ghim trống.", "Chép (Copy) chữ ở bất kỳ đâu — sẽ hiện ở đây.", "Nút ＋ để tự tạo ghim · nhấn giữ một ô để ghim / sửa / xoá."}); return; }
        pT.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < clips.size(); i++) {
            RectF r = clipRect(i);
            if (r.bottom < headerH || r.top > H) continue;
            ClipStore.Item it = clips.get(i);
            float rad = d * 14;
            pF.setColor(downItem == i ? 0x33FFFFFF : it.pinned ? ((accent & 0x00FFFFFF) | 0x1F000000) : 0x14FFFFFF);
            c.drawRoundRect(r, rad, rad, pF);
            pS.setStrokeWidth(d); pS.setColor(it.pinned ? (accent & 0x00FFFFFF) | 0x99000000 : 0x22FFFFFF); c.drawRoundRect(r, rad, rad, pS);
            // chu: toi da 3 dong, dong cuoi co dau …
            float tx = r.left + d * 11, maxW = r.width() - d * (it.pinned ? 36 : 22);
            pT.setTextSize(d * 13); pT.setColor(0xFFEFF4F8);
            String t = it.text.replace('\t', ' ').trim();
            String[] ls = lines(t, maxW, 3);
            float base = r.top + d * 22;
            for (int q = 0; q < ls.length; q++) { pT.setColor(q == 0 ? 0xFFEFF4F8 : 0xCCEFF4F8); c.drawText(ls[q], tx, base + q * d * 18, pT); }
            if (it.pinned) { pE.setTextSize(d * 12); c.drawText("📌", r.right - d * 14, r.top + d * 19, pE); }
            // nut gui
            RectF s = sendRect(r);
            pF.setColor(sendDown == i ? accent : (accent & 0x00FFFFFF) | 0x33000000); c.drawOval(s, pF);
            pS.setColor(accent); pS.setStrokeWidth(d * 1.2f); c.drawOval(s, pS);
            Path pl = new Path(); float u = s.width() / 10f, ox = s.centerX() - u * 0.3f, oy = s.centerY();
            pl.moveTo(ox - 3.2f * u, oy - 3.2f * u); pl.lineTo(ox + 3.6f * u, oy); pl.lineTo(ox - 3.2f * u, oy + 3.2f * u); pl.lineTo(ox - 1.8f * u, oy); pl.close();
            pF.setColor(sendDown == i ? 0xFF0B0D10 : 0xFFE9FCFF); c.drawPath(pl, pF);
            if (menuIndex == i) {
                pF.setColor(0xF00B0D11); c.drawRoundRect(r, rad, rad, pF);
                float gap = d * 5, bw = (r.width() - gap * 4) / 3, bh = Math.min(d * 40, r.height() - d * 20);
                float y0 = r.centerY() - bh / 2;
                menuPin.set(r.left + gap, y0, r.left + gap + bw, y0 + bh);
                menuEdit.set(menuPin.right + gap, y0, menuPin.right + gap + bw, y0 + bh);
                menuDel.set(menuEdit.right + gap, y0, menuEdit.right + gap + bw, y0 + bh);
                pF.setColor(accent); c.drawRoundRect(menuPin, d * 12, d * 12, pF);
                pF.setColor(0xFF2A6CFF); c.drawRoundRect(menuEdit, d * 12, d * 12, pF);
                pF.setColor(0xFFFF3B5C); c.drawRoundRect(menuDel, d * 12, d * 12, pF);
                pT.setTextAlign(Paint.Align.CENTER); pT.setTextSize(d * 11.5f);
                pT.setColor(0xFF0B0D10); c.drawText(it.pinned ? "Bỏ ghim" : "Ghim", menuPin.centerX(), menuPin.centerY() + d * 4, pT);
                pT.setColor(0xFFFFFFFF); c.drawText("Sửa", menuEdit.centerX(), menuEdit.centerY() + d * 4, pT);
                c.drawText("Xoá", menuDel.centerX(), menuDel.centerY() + d * 4, pT);
                pT.setTextAlign(Paint.Align.LEFT);
            }
        }
        pT.setTextAlign(Paint.Align.CENTER);
    }

    /** ngat dong theo do rong (giu xuong dong goc), toi da n dong, dong cuoi them … neu con */
    private String[] lines(String t, float w, int n) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        String rest = t;
        while (rest.length() > 0 && out.size() < n) {
            int nl = rest.indexOf('\n');
            String seg = nl >= 0 ? rest.substring(0, nl) : rest;
            String l = cut(seg, w);
            if (l.length() == 0) l = seg.length() > 0 ? seg.substring(0, 1) : "";
            out.add(l);
            rest = l.length() < seg.length() ? seg.substring(l.length()).trim() + (nl >= 0 ? rest.substring(nl) : "") : (nl >= 0 ? rest.substring(nl + 1) : "");
        }
        if (rest.trim().length() > 0 && out.size() == n) {
            String last = out.get(n - 1);
            while (last.length() > 0 && pT.measureText(last + "…") > w) last = last.substring(0, last.length() - 1);
            out.set(n - 1, last + "…");
        }
        return out.toArray(new String[0]);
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
        if (isGrid(tab)) {
            List<File> items = grid();
            float ct = contentTop(tab);
            if (y < ct) return -1;
            int col = (int) ((x - d * 4) / cell), r = (int) ((y - ct - d * 4 + scroll[tab]) / cell);
            if (col < 0 || col >= cols || r < 0) return -1;
            int s = r * cols + col, off = showPlus() ? 1 : 0;
            if (off == 1 && s == 0) return PLUS;
            return s - off < items.size() ? s - off : -1;
        }
        int col = (int) ((x - d * 4) / cw()), row = (int) ((y - headerH - d * 4 + scroll[TAB_CLIP]) / clipRowH);
        if (col < 0 || col >= ccols() || row < 0) return -1;
        int i = row * ccols() + col;
        return i < clips.size() ? i : -1;
    }

    /** hang danh muc emoji: chi so danh muc; -1 = khong phai danh muc (o tim/chip xu ly rieng) */
    private int catAt(float x, float y) {
        if (tab != TAB_EMOJI || query[TAB_EMOJI] != null || y < headerH || y > headerH + catH) return -1;
        int n = Emoji.TAB_ICONS.length + 1;
        int i = (int) ((x - d * 4) / ((getWidth() - d * 8) / n));
        return i >= 1 && i < n ? i - 1 : -1;
    }

    // cuon co quan tinh (vuot nhanh troi tiep nhu Gboard)
    private android.view.VelocityTracker vt;
    private final android.widget.OverScroller flinger = new android.widget.OverScroller(getContext());
    private int flingTab = -1;
    private float lastX;
    private int downChip = Integer.MIN_VALUE;

    @Override public void computeScroll() {
        if (flingTab >= 0 && flinger.computeScrollOffset()) {
            scroll[flingTab] = Math.max(0, Math.min(maxScroll(flingTab), flinger.getCurrY()));
            postInvalidateOnAnimation();
        } else flingTab = -1;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        if (vt == null) vt = android.view.VelocityTracker.obtain();
        vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!flinger.isFinished()) flinger.forceFinished(true);
                flingTab = -1;
                downX = x; downY = y; lastY = y; lastX = x; dragging = false; chipDrag = false; longFired = false; downItem = -1;
                downBtn = headerAt(x, y);
                downChip = downBtn < 0 && (tab == TAB_EMOJI || isGrid(tab)) ? chipAt(x, y) : Integer.MIN_VALUE;
                if (downBtn == H_DEL && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onPanelDelete(); postDelayed(repeatDel, 400); }
                else if (downBtn < 0 && catAt(x, y) < 0 && !(y >= headerH && y <= headerH + catH && (tab == TAB_EMOJI || isGrid(tab)))) {
                    if (menuIndex >= 0 && tab == TAB_CLIP) { invalidate(); return true; }
                    downItem = itemAt(x, y);
                    sendDown = tab == TAB_CLIP && downItem >= 0 && sendRect(clipRect(downItem)).contains(x, y) ? downItem : -1;
                    if (downItem >= 0 && sendDown < 0) postDelayed(longPress, 450);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                boolean inChips = downY >= headerH && downY <= headerH + catH && isGrid(tab);
                if (!chipDrag && !dragging && inChips && Math.abs(x - downX) > d * 8) { chipDrag = true; downChip = Integer.MIN_VALUE; }
                if (chipDrag) { chipScroll[tab] = Math.max(0, Math.min(Math.max(0, chipMax - getWidth()), chipScroll[tab] - (x - lastX))); invalidate(); }
                else {
                    if (!dragging && Math.abs(y - downY) > d * 8 && downBtn < 0) { dragging = true; removeCallbacks(longPress); downItem = -1; sendDown = -1; downChip = Integer.MIN_VALUE; }
                    if (dragging) { scroll[tab] = Math.max(0, Math.min(maxScroll(tab), scroll[tab] - (y - lastY))); invalidate(); }
                }
                lastY = y; lastX = x;
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress); removeCallbacks(repeatDel);
                if (dragging && vt != null) {
                    vt.computeCurrentVelocity(1000);
                    float vy = -vt.getYVelocity();
                    if (Math.abs(vy) > d * 300) {
                        flingTab = tab;
                        flinger.fling(0, (int) scroll[tab], 0, (int) vy, 0, 0, 0, (int) maxScroll(tab));
                        postInvalidateOnAnimation();
                    }
                }
                if (!dragging && !chipDrag && !longFired) {
                    if (downChip != Integer.MIN_VALUE && chipAt(x, y) == downChip) chipTap(downChip);
                    else tap(x, y);
                }
                downBtn = -1; downItem = -1; dragging = false; chipDrag = false; sendDown = -1; downChip = Integer.MIN_VALUE;
                if (vt != null) { vt.recycle(); vt = null; }
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress); removeCallbacks(repeatDel); downBtn = -1; downItem = -1; dragging = false; chipDrag = false; sendDown = -1; downChip = Integer.MIN_VALUE;
                if (vt != null) { vt.recycle(); vt = null; }
                invalidate();
                return true;
        }
        return true;
    }

    private void chipTap(int id) {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (id == C_SEARCH) { if (listener != null) listener.onPanelSearch(tab); return; }
        if (id == C_CLEAR) { setQuery(tab, null); rebuildView(); invalidate(); return; }
        if (!isGrid(tab)) return;
        filt[tab] = id; filtSet[tab] = true; scroll[tab] = 0; delIndex = -1;
        rebuildView(); invalidate();
    }

    private void tap(float x, float y) {
        if (downBtn >= 0) {
            if (headerAt(x, y) != downBtn) return;
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (downBtn == H_ABC) { if (listener != null) listener.onStickerClose(); }
            else if (downBtn >= H_TAB && downBtn < H_TAB + 4) show(downBtn - H_TAB);
            else if (downBtn == H_CLEAR) { ClipStore.get(getContext()).clearUnpinned(); reload(); }
            else if (downBtn == H_ADD) { menuIndex = -1; if (listener != null) listener.onClipEdit(null); }
            return;
        }
        int cat = catAt(x, y);
        if (cat >= 0) { emojiCat = cat; scroll[TAB_EMOJI] = 0; performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); return; }
        int it = itemAt(x, y);
        if (tab == TAB_EMOJI) {
            if (it >= 0 && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onEmoji(emojis()[it]); }
        } else if (isGrid(tab)) {
            List<File> items = grid();
            if (delIndex >= 0) {
                if (it == delIndex) {
                    File f = items.get(it);
                    if (sDel.contains(x, y)) { cache.remove(ckey(f)); smart().forget(f); f.delete(); reload(); }
                    else if (sTag.contains(x, y) && listener != null) { delIndex = -1; listener.onPanelTag(f); }
                    else if (!sEdit.isEmpty() && sEdit.contains(x, y) && listener != null) { delIndex = -1; listener.onStickerEdit(f); }
                    else delIndex = -1;
                }
                else delIndex = -1;
            } else if (it == PLUS && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onStickerImport(tab == TAB_GIF ? 3 : 2); }   // GIF: chi nhan anh dong; nhan dan: tao nhan
            else if (it >= 0 && listener != null) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); listener.onSticker(items.get(it)); }
        } else {
            if (menuIndex >= 0) {
                ClipStore.Item ci = menuIndex < clips.size() ? clips.get(menuIndex) : null;
                if (ci != null && menuPin.contains(x, y)) ClipStore.get(getContext()).togglePin(ci);
                else if (ci != null && menuDel.contains(x, y)) ClipStore.get(getContext()).remove(ci);
                else if (ci != null && menuEdit.contains(x, y) && listener != null) { menuIndex = -1; listener.onClipEdit(ci.text); }
                reload();
            } else if (it >= 0 && listener != null) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (sendDown == it && sendRect(clipRect(it)).contains(x, y)) listener.onClipSend(clips.get(it).text);
                else listener.onClipPaste(clips.get(it).text);
            }
        }
    }
}
