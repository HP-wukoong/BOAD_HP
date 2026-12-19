package vn.hp.bskey;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Ban phim ve tay theo phong cach Black Shark:
 * nen co khi (banh rang, vong tron trung tam, khung kim loai, vach canh bao),
 * phim vat goc vien kim loai, chu xanh phat sang, hieu ung tia dien / vong sang khi nhan.
 */
public class KeyboardView extends View {
    private final RectF trR = new RectF();
    /** RectF dung lai cho lenh ve tuc thoi (khong cap phat moi khung hinh) */
    private RectF tr(float l, float t, float r, float b) { trR.set(l, t, r, b); return trR; }

    public interface Listener {
        void onChar(char c);
        void onText(String s);
        void onSpecial(int code);
        void onDeleteWord();
        void onCursor(int dir);
        void onChip(int action, int index);
        void onFeedback(int code);
        /** what: L_HEIGHT (a = % chieu cao), L_FLOAT (bat/tat noi), L_RESET, L_DRAG (a,b = dx,dy), L_DONE */
        void onLayoutChange(int what, float a, float b);
        /** vet go vuot (toa do phim), tam phim a-z, be rong phim */
        void onGesture(java.util.List<float[]> pts, float[][] centers, float keyW);
    }

    public static final int K_TOOL = -30;
    public static final int K_SHIFT = -1, K_SYM = -2, K_ABC = -3, K_ENTER = -4, K_DEL = -5, K_LANG = -6,
        K_EMOJI = -7, K_SYM2 = -8, K_NUM = -9, K_SPACE = 32, K_PICKER = -20, K_SETTINGS = -21;
    public static final int A_SUGGEST = 1, A_LANG = 2, A_CLIP = 3, A_EMOJI = 4, A_LEFT = 5, A_RIGHT = 6,
        A_SETTINGS = 7, A_HIDE = 8, A_CLIPCHIP = 9, A_TOOLS = 10, A_UPDATE = 11, A_ADJUST = 12, A_FLOAT = 13, A_STICKER = 14, A_OFFER_ADD = 15, A_OFFER_NO = 16, A_KNUM = 20, A_KSYM = 21, A_VOICE = 22, A_ONEHAND = 23, A_TRANSLATE = 24, A_TR_LANG = 25, A_TR_CLOSE = 26, A_KLANG = 27, A_SMART_EMOJI = 30, A_SMART_GIF = 31;
    /** tat ca cong cu co the sap xep; 6 cai dau hien tren thanh, phan con lai nam trong khay */
    static final int[] ALL_TOOLS = {A_CLIP, A_STICKER, A_VOICE, A_TRANSLATE, A_FLOAT, A_SETTINGS, A_KNUM, A_KSYM, A_KLANG, A_ADJUST, A_ONEHAND, A_LEFT, A_RIGHT};
    /** vi tri 0-5: thanh cong cu, 6-7: o phim ?123 va #+= o hang duoi, con lai: khay */
    static final int SLOT_KEYS = 6, TRAY_START = 9;   // 6: ?123, 7: #+=, 8: VI/EN
    static final int VISIBLE_TOOLS = 6;
    public static final int L_HEIGHT = 1, L_FLOAT = 2, L_RESET = 3, L_DRAG = 4, L_DONE = 5;
    public static final int M_LETTERS = 0, M_SYM1 = 1, M_SYM2 = 2, M_EMOJI = 3, M_NUM = 4;

    static final class Key {
        String label; int code; String[] alts; String hint, hint2; boolean func; float wu;
        final RectF r = new RectF();
        long downAt, upAt; boolean down; float tx, ty;
        int emojiIndex = -1; int tab = -1; int slot = -1; int tool;
        /** phim hang duoi (chinh duoc); free = tu ve khung (bo cuc da doi, khong dung khung in tren nen) */
        boolean bottom, free; int bidx = -1;
        /** vi tri trong bo cuc tu do: hang chu (0..2, -1 = khong), cot; cum giap: 0 khong, 1 trai, 2 phai */
        int lrow = -1, lcol = -1, cluster;
        Path shape, inner, glowIn; Shader border, fill, borderOn;
        Key(String l, int c, float w) { label = l; code = c; wu = w; }
    }

    static final class Chip { final RectF r = new RectF(); String label; int action; int index; boolean bold; }

    static final class Ptr {
        Key key; float x0, y0, cx; long t0; boolean longFired, cursorMode, delSwipe, toolbar, gesture, paged; Chip chip;
        float sx, sy, moved; boolean pickArm;
        final ArrayList<float[]> trail = new ArrayList<float[]>();
    }

    static final class PressFx { float x, y, kh, sc = 1; long t0; boolean letter; long seed; int kind; }

    private Listener listener;
    private Prefs prefs = new Prefs();
    private final float d;
    private int mode = M_LETTERS;
    private int shift = 0;
    private long lastShiftTap;
    private String enterLabel = "↵";
    private String langLabel = "Tiếng Việt";
    private long langFlashAt;

    private final List<Key> keys = new ArrayList<Key>();
    private final List<Chip> chips = new ArrayList<Chip>();
    private List<String> suggestions;
    private int suggestCenter = -1;
    private boolean toolsForced;
    private String clipPreview, updateLabel;
    private String[] recent = new String[0];
    private int emojiTab = 1, emojiPage = 0, emojiPages = 1;

    private final SparseArray<Ptr> ptrs = new SparseArray<Ptr>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayList<PressFx> fx = new ArrayList<PressFx>();
    private final Random rnd = new Random();

    private String[] altItems; private int altSel; private final RectF altRect = new RectF(); private float altCellW; private Ptr altPtr;
    private Key previewKey;

    private float toolbarH, plateH, keysTop;
    // ban phim noi / chinh chieu cao
    private boolean floating, adjustMode;
    private float floatBarH;
    private int heightPct = 100;
    private final RectF[] adjBtn = {new RectF(), new RectF(), new RectF()};
    private float adjStartY, adjStartKeys = 1; private int adjStartPct; private boolean adjDragging; private int adjPressed = -1;
    private float dragLastX, dragLastY; private boolean barDragging; private long lastBarTap;
    // man mo ban phim
    public static final int INTRO_MS = 1050;
    private long introStart = -1;
    private float labelAlpha = 1f, stripeAlpha = 0f, spaceOffset = 0f;
    private long lastTouch;
    private Bitmap bg;

    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG), pText = new Paint(Paint.ANTI_ALIAS_FLAG),
        pSmall = new Paint(Paint.ANTI_ALIAS_FLAG), pStroke = new Paint(Paint.ANTI_ALIAS_FLAG), pFx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Typeface font, fontBold, fontTech;
    private Fx fxr;
    private FxExtra fxe;
    private Sakuga sakuga;

    // mau
    private int cBg, cKey, cFunc, cText, cHint, cAccent, cPress, cBubble;
    static final int GREEN = 0xFF3CFF8E, GREEN_DIM = 0xFF1E9E5A, AMBER = 0xFFFFB020, CYAN = 0xFF3CF5D2;

    public KeyboardView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        pText.setTextAlign(Paint.Align.CENTER);
        pSmall.setTextAlign(Paint.Align.CENTER);
        pText.setSubpixelText(true); pSmall.setSubpixelText(true); pText.setLinearText(false);
        pStroke.setStyle(Paint.Style.STROKE);
        pFx.setStrokeCap(Paint.Cap.ROUND);
        setHapticFeedbackEnabled(false);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                font = new Typeface.Builder(c.getAssets(), "Comfortaa.ttf").setFontVariationSettings("'wght' 650").build();
                fontBold = new Typeface.Builder(c.getAssets(), "Comfortaa.ttf").setFontVariationSettings("'wght' 700").build();
                fontTech = new Typeface.Builder(c.getAssets(), "Orbitron.ttf").setFontVariationSettings("'wght' 800").build();
            } else { font = Typeface.createFromAsset(c.getAssets(), "Comfortaa.ttf"); fontBold = font; fontTech = Typeface.createFromAsset(c.getAssets(), "Orbitron.ttf"); }
        } catch (Throwable t) { font = Typeface.DEFAULT; fontBold = Typeface.DEFAULT_BOLD; }
        if (font == null) font = Typeface.DEFAULT;
        if (fontBold == null) fontBold = Typeface.DEFAULT_BOLD;
        if (fontTech == null) fontTech = Typeface.DEFAULT_BOLD;
        fxr = new Fx(d);
        FxExtra.assets = c.getAssets();
        fxe = new FxExtra(d, fxr);
        sakuga = new Sakuga(c, d);
        skin = new Skin(c.getAssets());
        skin.preloadAsync();
        try { fontLex = Typeface.createFromAsset(c.getAssets(), "Lexend.ttf"); } catch (Throwable t) { fontLex = fontBold; }
        applyTheme();
    }

    float dp(float v) { return v * d; }
    boolean bs() { return prefs.theme == 0 || prefs.theme == 1; }
    /** bo phim anh AKUMA (doc va ngang) */
    boolean sk() { return prefs.theme == 0 && skin.ok; }
    boolean land() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }
    /** chieu cao bang phim AKUMA khi xoay ngang (px), theo canh ngan man hinh */
    float landBoardH() { android.util.DisplayMetrics dm = getResources().getDisplayMetrics(); return Math.min(dm.widthPixels, dm.heightPixels) * 0.52f * heightPct / 100f; }
    /** che do "giu ti le" o man ngang: be rong toi da de anh khong bi keo (0 = khong gioi han) */
    int landFitWidth() { return sk() && land() && prefs.landFit == 1 && !floating && userBg() == null ? (int) (Skin.BW * landBoardH() / Skin.BH) : 0; }
    Bitmap skinBoard() { return skin.ok ? skin.board() : null; }

    // ===== anh nen tu thu vien =====
    private Bitmap ubg, ubgSmall; private long ubgVer = -1;
    Bitmap userBg() {
        if (!prefs.bgOn) return null;
        if (ubgVer != prefs.bgVer) {
            ubgVer = prefs.bgVer; ubg = null; ubgSmall = null;
            try { ubg = android.graphics.BitmapFactory.decodeFile(new java.io.File(getContext().getFilesDir(), "bg_src.jpg").getPath()); } catch (Throwable t) { ubg = null; }
        }
        return ubg;
    }
    /** ve anh nen nguoi dung: vung da cat khop dung ti le khung, phan thieu (neu chon "toan anh") phu bang ban mo */
    private boolean drawUserBg(Canvas cv, int W, int H) {
        Bitmap b = userBg();
        if (b == null) return false;
        float[] c = Prefs.rect4(land() ? prefs.bgL : prefs.bgP);
        if (c == null) c = Prefs.rect4(land() ? prefs.bgP : prefs.bgL);
        float iw = b.getWidth(), ih = b.getHeight();
        if (c == null) c = new float[]{0, 0, 1, 1};
        // dua vung cat ve dung ti le khung that (mo rong canh thieu, khong bao gio cat mat noi dung da chon)
        float cw = (c[2] - c[0]) * iw, ch = (c[3] - c[1]) * ih, want = (float) W / H;
        float cx = (c[0] + c[2]) / 2 * iw, cy = (c[1] + c[3]) / 2 * ih;
        if (cw / ch < want) cw = ch * want; else ch = cw / want;
        float l = cx - cw / 2, t = cy - ch / 2, s = W / cw;
        tmpR.set(-l * s, -t * s, (iw - l) * s, (ih - t) * s);
        if (tmpR.left > 0.5f || tmpR.top > 0.5f || tmpR.right < W - 0.5f || tmpR.bottom < H - 0.5f) {
            if (ubgSmall == null) { try { ubgSmall = Bitmap.createScaledBitmap(b, Math.max(8, b.getWidth() / 24), Math.max(8, b.getHeight() / 24), true); } catch (Throwable e) { ubgSmall = null; } }
            if (ubgSmall != null) {
                float fs = Math.max(W / (float) ubgSmall.getWidth(), H / (float) ubgSmall.getHeight());
                float fw = ubgSmall.getWidth() * fs, fh = ubgSmall.getHeight() * fs;
                cv.drawBitmap(ubgSmall, null, new RectF((W - fw) / 2, (H - fh) / 2, (W + fw) / 2, (H + fh) / 2), pBmp);
                cv.drawColor(0x66000000);
            } else cv.drawColor(cBg);
        }
        cv.drawBitmap(b, null, tmpR, pBmp);
        if (prefs.bgDim > 0) cv.drawColor(((int) (prefs.bgDim * 2.55f) << 24));
        return true;
    }
    private final Skin skin;
    private float skSx = 1, skSy = 1;
    private Typeface fontLex;
    private final Paint pBmp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpR = new RectF();

    public void setListener(Listener l) { listener = l; }

    /** cap nhat thiet lap khong can dung lai phim */
    public void setPrefsQuiet(Prefs p) { prefs = p; }

    public void setPrefs(Prefs p) {
        prefs = p;
        applyTheme();
        requestLayout();
        rebuild();
    }

    private void applyTheme() {
        cAccent = Prefs.ACCENTS[Math.max(0, Math.min(Prefs.ACCENTS.length - 1, prefs.accent))];
        if (prefs.theme == 3) {
            cBg = 0xFFE3E6EA; cKey = 0xFFFFFFFF; cFunc = 0xFFC7CCD4; cText = 0xFF15181C; cHint = 0xFF6B7280; cPress = 0xFFD9DDE3; cBubble = 0xFFFFFFFF;
        } else if (prefs.theme == 2) {
            cBg = 0xFF0B0D10; cKey = 0xFF1C2027; cFunc = 0xFF2B3039; cText = 0xFFF1F4F7; cHint = 0xFF8C95A3; cPress = 0xFF3A414C; cBubble = 0xFF2E343D;
        } else {
            cBg = 0xFF0C0E11; cKey = 0xFF141821; cFunc = 0xFF141821; cText = cAccent; cHint = 0xFF7E8894; cPress = 0xFF22303A; cBubble = 0xFF161B22;
        }
        bg = null;
        invalidate();
    }

    public void setMode(int m) { mode = m; if (m == M_EMOJI) { emojiTab = recent.length > 0 ? 0 : 1; emojiPage = 0; } rebuild(); }
    public int getMode() { return mode; }
    public void setShift(int s) { if (shift != s) { shift = s; invalidate(); } }
    public int getShift() { return shift; }
    public void setEnter(String label) { enterLabel = label; invalidate(); }
    public void setLang(String label, boolean flash) { langLabel = label; if (flash) langFlashAt = SystemClock.uptimeMillis(); invalidate(); }
    /** center: chi so goi y duoc in dam (mac dinh khi nhan cach) */
    public void setSuggestions(List<String> s, int center) { suggestions = s; suggestCenter = center; toolsForced = false; invalidate(); }
    public void setClip(String c) { clipPreview = c; invalidate(); }
    public void setUpdate(String label) { updateLabel = label; invalidate(); }
    public void setRecent(String[] r) { recent = r == null ? new String[0] : r; }

    public void setFloating(boolean f) { if (floating != f) { floating = f; bg = null; requestLayout(); } }
    public boolean isFloating() { return floating; }
    public void setHeightPct(int p) { p = Math.max(70, Math.min(140, p)); if (heightPct != p) { heightPct = p; bg = null; requestLayout(); } }
    public int getHeightPct() { return heightPct; }
    public void setAdjustMode(boolean a) { adjustMode = a; invalidate(); }
    public boolean isAdjustMode() { return adjustMode; }

    /** Chay hieu ung mo ban phim (giong ban goc: nap nang luong -> mo cua -> phim sang) */
    public void playIntro() {
        if (!bs() || !prefs.intro) { introStart = -1; return; }
        introStart = SystemClock.uptimeMillis();
        fx.clear();
        invalidate();
    }
    public void stopIntro() { if (introStart >= 0) { introStart = -1; labelAlpha = 1; stripeAlpha = 0; spaceOffset = 0; invalidate(); } }
    private float ch() { return getHeight() - floatBarH; }

    // ================= bo cuc =================
    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        float base = prefs.heightLevel == 0 ? 52 : prefs.heightLevel == 2 ? 64 : 58;
        if (land) base *= 0.75f;
        toolbarH = dp(land ? 38 : 46);
        plateH = bs() ? dp(land ? 10 : 16) : dp(2);
        int rows = prefs.numberRow ? 5 : 4;
        floatBarH = floating ? dp(18) : 0;
        base = base * heightPct / 100f;
        BottomLayout bl = curBot(land);
        if (sk() && land()) {   // xoay ngang: chieu cao theo canh ngan man hinh; "keo gian" = rong het, "giu ti le" = Host thu hep
            skSx = w / Skin.BW;
            skSy = landBoardH() / Skin.BH;
            if (prefs.landFit == 1 && userBg() == null) skSy = Math.min(skSy, skSx);
            toolbarH = Skin.TOOLBAR * skSy; plateH = 0;
            setMeasuredDimension(w, (int) (floatBarH + Skin.BH * skSy + botExtra(bl)));
            return;
        }
        if (sk()) {
            skSx = w / Skin.BW;
            float refW = prefs.oneHand != 0 && !floating ? Math.max(w, getResources().getDisplayMetrics().widthPixels) : w;   // mot tay: giu chieu cao
            skSy = refW / Skin.BW * heightPct / 100f;
            toolbarH = Skin.TOOLBAR * skSy; plateH = 0;
            setMeasuredDimension(w, (int) (floatBarH + Skin.BH * skSy + botExtra(bl)));
            return;
        }
        setMeasuredDimension(w, (int) (floatBarH + toolbarH + plateH + dp(base) * rows + dp(8) + dp(base) * (bl.hs - 1f)));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        bg = null; rebuild();
        if (!floating && w > 0 && h - floatBarH > 0) { // nho ti le khung ban phim de man hinh cat anh nen khop dung
            try { Prefs.sp(getContext()).edit().putFloat(land() ? "kbar_l" : "kbar_p", w / (h - floatBarH)).apply(); } catch (Throwable ignored) { }
        }
    }

    // ================= hang phim duoi tuy chinh =================
    /** mep tren khay hang duoi tren anh nen goc (1216x940) */
    static final float BAND_Y = 744f;
    private BottomLayout botP, botL, botWork;
    private boolean botEdit;

    BottomLayout savedBot(boolean land) {
        if (land) { if (botL == null) botL = BottomLayout.decode(Prefs.sp(getContext()).getString("botl_l", null)); return botL; }
        if (botP == null) botP = BottomLayout.decode(Prefs.sp(getContext()).getString("botl_p", null));
        return botP;
    }
    BottomLayout curBot(boolean land) { return botEdit && botWork != null ? botWork : savedBot(land); }
    /** chieu cao them khi keo cao hang duoi (anh nen AKUMA) */
    private float botExtra(BottomLayout bl) {
        float e = (bl.hs - 1f) * 150f;
        if (freeSkin()) for (int r = 0; r < 3; r++) e += (bl.rh[r] - 1f) * 150f;
        return e * skSy;
    }
    /** nen moi khong in khung: moi phim tu mang khung, chinh duoc ca 4 hang */
    private boolean freeSkin() { return sk() && skin.ok && skin.freeBoard(); }
    /** ve anh nen tach doi: phan tren giu nguyen, khay hang duoi tron va keo theo chieu cao moi */
    private boolean freeBand() { return sk() && !skin.freeBoard() && curBot(land()).custom(); }

    // ---- che do chinh hang duoi ----
    private int botDrag = -1, botBound = -1;
    private float botDragDx, botLastX, botLastY, botHs0, botRawY0;
    /** dang keo chieu cao hang nao (0..2 hang chu, 3 hang duoi, -1 khong); dang keo vach hang chu nao */
    private int botHRow = -1, botRowB = -1, botRowBi = -1;
    private final RectF[] hRects = {new RectF(), new RectF(), new RectF(), new RectF()};
    private boolean botHeight;
    private int botBtn = -1;
    private final RectF bDone = new RectF(), bReset = new RectF(), bCancel = new RectF(), bHeight = new RectF();

    private void enterBotEdit() {
        botWork = savedBot(land()).copy();
        botEdit = true; botDrag = -1; botBound = -1; botHeight = false;
        closeAlts(); ptrs.clear();
        if (listener != null) listener.onFeedback(-100);
        rebuild();
    }

    private void exitBotEdit(boolean save) {
        if (!botEdit) return;
        if (save && botWork != null) {
            boolean l = land();
            if (l) botL = botWork; else botP = botWork;
            Prefs.sp(getContext()).edit().putString(l ? "botl_l" : "botl_p", botWork.custom() ? botWork.encode() : "").apply();
        }
        botEdit = false; botWork = null; botDrag = -1; botBound = -1;
        requestLayout(); rebuild();
    }
    public boolean isBotEdit() { return botEdit; }
    public void cancelBotEdit() { exitBotEdit(false); }

    private List<Key> botKeys() {
        List<Key> r = new ArrayList<Key>();
        for (Key kk : keys) if (kk.bottom) r.add(kk);
        return r;
    }

    private boolean botEditTouch(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        List<Key> bk = botKeys();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                botLastX = x; botLastY = y; botBtn = -1; botDrag = -1; botBound = -1; botHeight = false; botDragDx = 0;
                if (bDone.contains(x, y)) { botBtn = 0; break; }
                if (bReset.contains(x, y)) { botBtn = 1; break; }
                if (bCancel.contains(x, y)) { botBtn = 2; break; }
                botHRow = -1; botRowB = -1; botRawY0 = e.getRawY();
                if (freeSkin()) {
                    for (int r = 0; r < 4; r++) if (hRects[r].contains(x, y)) { botHRow = r; botHs0 = r == 3 ? botWork.hs : botWork.rh[r]; if (listener != null) listener.onFeedback(0); break; }
                    if (botHRow >= 0) break;
                    // vach giua 2 phim hang chu
                    for (int i = 0; i < keys.size() && botRowB < 0; i++) {
                        Key a = keys.get(i);
                        if (a.lrow < 0) continue;
                        Key b = null; for (Key o : keys) if (o.lrow == a.lrow && o.lcol == a.lcol + 1) { b = o; break; }
                        if (b == null) continue;
                        float bx = (a.r.right + b.r.left) / 2;
                        if (Math.abs(x - bx) < dp(11) && y > a.r.top && y < a.r.bottom) { botRowB = a.lrow; botRowBi = a.lcol; if (listener != null) listener.onFeedback(0); }
                    }
                    if (botRowB >= 0) break;
                } else if (bHeight.contains(x, y)) { botHeight = true; botHs0 = botWork.hs; if (listener != null) listener.onFeedback(0); break; }
                // vach giua 2 phim -> doi do rong
                for (int i = 0; i + 1 < bk.size(); i++) {
                    float bx = (bk.get(i).r.right + bk.get(i + 1).r.left) / 2;
                    if (Math.abs(x - bx) < dp(13) && y > bk.get(i).r.top - dp(8) && y < bk.get(i).r.bottom + dp(8)) { botBound = bk.get(i).bidx; if (listener != null) listener.onFeedback(0); break; }
                }
                if (botBound >= 0) break;
                for (Key kk : bk) if (x >= kk.r.left && x <= kk.r.right && y >= kk.r.top - dp(8) && y <= kk.r.bottom + dp(8)) { botDrag = kk.bidx; if (listener != null) listener.onFeedback(0); break; }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                float dx = x - botLastX;
                if (botHRow >= 0) {   // toa do man hinh: o phim cao len lam view dich chuyen
                    float base = 150f * skSy;
                    float v = Math.max(BottomLayout.MIN_H, Math.min(BottomLayout.MAX_H, botHs0 + (botRawY0 - e.getRawY()) / Math.max(1, base)));
                    float cur = botHRow == 3 ? botWork.hs : botWork.rh[botHRow];
                    if (Math.abs(v - cur) > 0.004f) { if (botHRow == 3) botWork.hs = v; else botWork.rh[botHRow] = v; requestLayout(); rebuild(); }
                    break;
                }
                if (botRowB >= 0) {
                    if (slotW[botRowB] != null && skSx > 0 && botWork.moveRowBoundary(botRowB, botRowBi, dx / skSx, slotW[botRowB])) { botLastX = x; rebuild(); }
                    break;
                }
                if (botBound >= 0) {
                    float unitPx = unitPx();
                    if (unitPx > 0 && botWork.moveBoundary(botBound, dx / unitPx)) { botLastX = x; rebuild(); }
                } else if (botHeight) {
                    float base = baseBotH();
                    float hs = Math.max(BottomLayout.MIN_H, Math.min(BottomLayout.MAX_H, botHs0 + (botRawY0 - e.getRawY()) / Math.max(1, base)));
                    if (Math.abs(hs - botWork.hs) > 0.004f) { botWork.hs = hs; requestLayout(); rebuild(); }
                } else if (botDrag >= 0) {
                    botDragDx += dx; botLastX = x;
                    Key cur = null; for (Key kk : bk) if (kk.bidx == botDrag) cur = kk;
                    if (cur != null) {
                        float cx = cur.r.centerX() + botDragDx;
                        int i = botDrag;
                        if (i + 1 < bk.size() && cx > bk.get(i + 1).r.centerX()) { botWork.swap(i, i + 1); botDrag = i + 1; rebuild(); botDragDx = cx - centerOf(botDrag); if (listener != null) listener.onFeedback(0); }
                        else if (i > 0 && cx < bk.get(i - 1).r.centerX()) { botWork.swap(i, i - 1); botDrag = i - 1; rebuild(); botDragDx = cx - centerOf(botDrag); if (listener != null) listener.onFeedback(0); }
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                if (botBtn == 0 && bDone.contains(x, y)) { exitBotEdit(true); return true; }
                if (botBtn == 1 && bReset.contains(x, y)) { botWork = new BottomLayout(); requestLayout(); rebuild(); }
                if (botBtn == 2 && bCancel.contains(x, y)) { exitBotEdit(false); return true; }
                botDrag = -1; botBound = -1; botHeight = false; botDragDx = 0; botHRow = -1; botRowB = -1;
                break;
            }
            case MotionEvent.ACTION_CANCEL: botDrag = -1; botBound = -1; botHeight = false; botDragDx = 0; botHRow = -1; botRowB = -1; break;
        }
        invalidate();
        return true;
    }

    private float centerOf(int bidx) { for (Key kk : keys) if (kk.bottom && kk.bidx == bidx) return kk.r.centerX(); return 0; }

    /** so px cua 1 don vi do rong hang duoi */
    private float unitPx() {
        if (sk() && mode == M_LETTERS && (freeBand() || freeSkin())) return (1180 - 36) * skSx / BottomLayout.TOTAL;
        return (getWidth() - 2 * dp(bs() ? 5 : 3)) / 10f;
    }

    /** chieu cao hang duoi luc hs = 1 (px) */
    private float baseBotH() { return sk() ? 150f * skSy : (botKeys().isEmpty() ? dp(50) : botKeys().get(0).r.height() / Math.max(0.5f, botWork.hs)); }

    private void drawBotEdit(Canvas cv, int W, int H) {
        if (freeSkin()) { drawAllEdit(cv, W, H); return; }
        List<Key> bk = botKeys();
        if (bk.isEmpty()) return;
        float rowTop = bk.get(0).r.top;
        for (Key kk : bk) rowTop = Math.min(rowTop, kk.r.top);
        // phu toi phan tren, de lo hang duoi
        pFill.setColor(0xC8000000); cv.drawRect(0, 0, W, rowTop - dp(10), pFill);
        int acc = cAccent;
        // vien dut cho tung phim + vach keo do rong
        pStroke.setStrokeWidth(dp(1.5f)); pStroke.setColor(Fx.alpha(acc, 0.9f));
        pStroke.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(4)}, (SystemClock.uptimeMillis() / 40) % 100));
        for (Key kk : bk) { cv.save(); if (kk.bidx == botDrag) cv.translate(botDragDx, 0); cv.drawRoundRect(kk.r, dp(8), dp(8), pStroke); cv.restore(); }
        pStroke.setPathEffect(null);
        for (int i = 0; i + 1 < bk.size(); i++) {
            float bx = (bk.get(i).r.right + bk.get(i + 1).r.left) / 2, cy = bk.get(i).r.centerY();
            boolean on = botBound == bk.get(i).bidx;
            pFill.setColor(on ? acc : 0xE6FFFFFF);
            cv.drawRoundRect(tr(bx - dp(3), cy - dp(16), bx + dp(3), cy + dp(16)), dp(3), dp(3), pFill);
        }
        // tay nam keo chieu cao (giua mep tren hang)
        float hx = W / 2f;
        bHeight.set(hx - dp(46), rowTop - dp(24), hx + dp(46), rowTop + dp(4));
        pFill.setColor(botHeight ? acc : 0xE6FFFFFF);
        cv.drawRoundRect(tr(hx - dp(26), rowTop - dp(14), hx + dp(26), rowTop - dp(8)), dp(3), dp(3), pFill);
        centerText(cv, "⇕  " + Math.round(botWork.hs * 100) + "%", hx, rowTop - dp(24), dp(10.5f), fontBold, 0xFFFFFFFF, false);
        // tieu de + nut
        float cy = (keysTop + rowTop) / 2 - dp(18);
        centerText(cv, "CHỈNH HÀNG PHÍM DƯỚI", W / 2f, cy - dp(26), dp(15), fontBold, acc, false);
        centerText(cv, "Kéo phím để đổi chỗ · kéo vạch ‖ để đổi độ rộng", W / 2f, cy - dp(6), dp(10.5f), fontLex, 0xCCFFFFFF, false);
        centerText(cv, "Kéo ⇕ ở mép trên để đổi chiều cao cả hàng", W / 2f, cy + dp(8), dp(10.5f), fontLex, 0xCCFFFFFF, false);
        float bw = Math.min(dp(104), (W - dp(40)) / 3f), bh2 = dp(34), gy = cy + dp(22);
        bCancel.set(W / 2f - bw * 1.5f - dp(8), gy, W / 2f - bw * 0.5f - dp(8), gy + bh2);
        bReset.set(W / 2f - bw * 0.5f, gy, W / 2f + bw * 0.5f, gy + bh2);
        bDone.set(W / 2f + bw * 0.5f + dp(8), gy, W / 2f + bw * 1.5f + dp(8), gy + bh2);
        pFill.setColor(0x33FFFFFF); cv.drawRoundRect(bCancel, bh2 / 2, bh2 / 2, pFill); cv.drawRoundRect(bReset, bh2 / 2, bh2 / 2, pFill);
        pFill.setColor(acc); cv.drawRoundRect(bDone, bh2 / 2, bh2 / 2, pFill);
        centerText(cv, "Huỷ", bCancel.centerX(), bCancel.centerY(), dp(13), fontBold, 0xFFFFFFFF, false);
        centerText(cv, "↺ Mặc định", bReset.centerX(), bReset.centerY(), dp(13), fontBold, 0xFFFFFFFF, false);
        centerText(cv, "✓ Xong", bDone.centerX(), bDone.centerY(), dp(13), fontBold, 0xFF0B0D10, false);
    }

    /** che do chinh ca ban phim (nen moi): vach keo moi hang, tay nam chieu cao moi hang, nut o thanh cong cu */
    private void drawAllEdit(Canvas cv, int W, int H) {
        int acc = cAccent;
        // vien dut quanh moi phim
        pStroke.setStrokeWidth(dp(1.3f)); pStroke.setColor(Fx.alpha(acc, 0.75f));
        pStroke.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, (SystemClock.uptimeMillis() / 40) % 100));
        for (Key kk : keys) if (kk.free) { cv.save(); if (kk.bottom && kk.bidx == botDrag) cv.translate(botDragDx, 0); cv.drawRoundRect(kk.r, dp(6), dp(6), pStroke); cv.restore(); }
        pStroke.setPathEffect(null);
        // vach keo do rong (hang chu + hang duoi)
        for (Key a : keys) {
            Key b = null;
            if (a.lrow >= 0) { for (Key o : keys) if (o.lrow == a.lrow && o.lcol == a.lcol + 1) { b = o; break; } }
            else if (a.bottom) { for (Key o : keys) if (o.bottom && o.bidx == a.bidx + 1) { b = o; break; } }
            if (b == null) continue;
            float bx = (a.r.right + b.r.left) / 2, cy = (a.r.centerY() + b.r.centerY()) / 2;
            boolean on = (a.lrow >= 0 && botRowB == a.lrow && botRowBi == a.lcol) || (a.bottom && botBound == a.bidx);
            pFill.setColor(on ? acc : 0xD9E9FCFF);
            float hh = Math.min(dp(14), a.r.height() * 0.22f);
            cv.drawRoundRect(tr(bx - dp(2.2f), cy - hh, bx + dp(2.2f), cy + hh), dp(2), dp(2), pFill);
        }
        // tay nam chieu cao: giua mep tren moi hang
        float[] tops = new float[4]; float[] pct = new float[4];
        java.util.Arrays.fill(tops, Float.MAX_VALUE);
        for (Key kk : keys) {
            int r = kk.lrow >= 0 ? kk.lrow : kk.bottom ? 3 : -1;
            if (r >= 0) tops[r] = Math.min(tops[r], kk.r.top);
        }
        for (int r = 0; r < 4; r++) {
            if (tops[r] == Float.MAX_VALUE) { hRects[r].setEmpty(); continue; }
            pct[r] = r == 3 ? botWork.hs : botWork.rh[r];
            float hx = W / 2f + (r % 2 == 0 ? -W * 0.18f : W * 0.18f), ty = tops[r] - dp(9);
            hRects[r].set(hx - dp(34), ty - dp(12), hx + dp(34), ty + dp(12));
            pFill.setColor(botHRow == r ? acc : 0xE60B0D11); cv.drawRoundRect(hRects[r], dp(12), dp(12), pFill);
            pStroke.setStrokeWidth(dp(1)); pStroke.setColor(acc); cv.drawRoundRect(hRects[r], dp(12), dp(12), pStroke);
            centerText(cv, "⇕ " + Math.round(pct[r] * 100) + "%", hRects[r].centerX(), hRects[r].centerY(), dp(10.5f), fontBold, botHRow == r ? 0xFF0B0D10 : 0xFFFFFFFF, false);
        }
        // thanh tieu de + nut tren vung cong cu
        float tb = Math.max(toolbarH, dp(46));
        pFill.setColor(0xF00B0D11); cv.drawRect(0, 0, W, tb, pFill);
        centerText(cv, "CHỈNH BỐ CỤC PHÍM", dp(16) + dp(70), tb * 0.34f, dp(12.5f), fontBold, acc, false);
        centerText(cv, "kéo vạch ‖ · kéo ⇕ · kéo phím hàng dưới", dp(16) + dp(70), tb * 0.70f, dp(9), fontLex, 0xB3FFFFFF, false);
        float bw = dp(70), bh2 = dp(30), gy = (tb - bh2) / 2, xr = W - dp(8);
        bDone.set(xr - bw, gy, xr, gy + bh2);
        bReset.set(bDone.left - dp(6) - bw, gy, bDone.left - dp(6), gy + bh2);
        bCancel.set(bReset.left - dp(6) - bw * 0.8f, gy, bReset.left - dp(6), gy + bh2);
        pFill.setColor(0x33FFFFFF); cv.drawRoundRect(bCancel, bh2 / 2, bh2 / 2, pFill); cv.drawRoundRect(bReset, bh2 / 2, bh2 / 2, pFill);
        pFill.setColor(acc); cv.drawRoundRect(bDone, bh2 / 2, bh2 / 2, pFill);
        centerText(cv, "Huỷ", bCancel.centerX(), bCancel.centerY(), dp(12), fontBold, 0xFFFFFFFF, false);
        centerText(cv, "↺ Gốc", bReset.centerX(), bReset.centerY(), dp(12), fontBold, 0xFFFFFFFF, false);
        centerText(cv, "✓ Xong", bDone.centerX(), bDone.centerY(), dp(12), fontBold, 0xFF0B0D10, false);
    }

    private Key k(String l, int c, float w) { return new Key(l, c, w); }
    private Key f(String l, int c, float w) { Key x = new Key(l, c, w); x.func = true; return x; }

    // ky tu dac biet nhan giu kieu Gboard
    static final String[] SYM_R1 = {"%", "\\", "|", "=", "[", "]", "<", ">", "{", "}"};
    static final String[] SYM_R2 = {"@", "#", "đ", "_", "&", "-", "+", "(", ")"};
    static final String[] SYM_R3 = {"*", "\"", "'", ":", ";", "!", "?"};

    private Key symKey(char c, String sy) {
        Key kk = k(String.valueOf(c), c, 1);
        kk.hint = sy;
        String a = acc(c);
        if (a == null) a = sy;
        else if (!(" " + a + " ").contains(" " + sy + " ")) a = sy + " " + a;
        else { a = (" " + a + " ").replace(" " + sy + " ", " ").trim(); a = a.length() == 0 ? sy : sy + " " + a; }
        kk.alts = a.split(" ");
        return kk;
    }

    private static String acc(char c) {
        switch (c) {
            case 'a': return "á à ả ã ạ ă â";
            case 'e': return "é è ẻ ẽ ẹ ê";
            case 'i': return "í ì ỉ ĩ ị";
            case 'o': return "ó ò ỏ õ ọ ô ơ";
            case 'u': return "ú ù ủ ũ ụ ư";
            case 'y': return "ý ỳ ỷ ỹ ỵ";
            case 'd': return "đ";
            case 'c': return "ç";
            case 'n': return "ñ";
            case 's': return "ß $";
        }
        return null;
    }

    private List<Key> row(String chars, String[] alts) {
        List<Key> r = new ArrayList<Key>();
        for (int i = 0; i < chars.length(); i++) {
            Key kk = k(String.valueOf(chars.charAt(i)), chars.charAt(i), 1);
            if (alts != null && i < alts.length && alts[i] != null) kk.alts = alts[i].split(" ");
            r.add(kk);
        }
        return r;
    }

    void rebuild() {
        keys.clear();
        int W = getWidth(), H = (int) ch();
        if (W == 0 || H <= 0) return;
        keysTop = toolbarH + plateH;
        float avail = H - keysTop - dp(6);
        final boolean skinLetters = sk() && mode == M_LETTERS;
        final boolean nr = prefs.numberRow && !skinLetters;
        int rows = nr ? 5 : 4;
        if (mode == M_EMOJI) { buildEmoji(W, avail, rows); return; }
        List<List<Key>> rs = new ArrayList<List<Key>>();
        String[] digAlt = {"¹ ½ ⅓", "² ⅔", "³ ¾", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹", "⁰ ° ∅"};
        if (mode == M_LETTERS) {
            if (nr) rs.add(row("1234567890", digAlt));
            String top = "qwertyuiop", dig = "1234567890";
            List<Key> r1 = new ArrayList<Key>();
            for (int i = 0; i < 10; i++) {
                char c = top.charAt(i);
                Key kk = k(String.valueOf(c), c, 1);
                String sy = SYM_R1[i], a = acc(c);
                a = a == null ? sy : sy + " " + a;
                if (!nr) { kk.hint = String.valueOf(dig.charAt(i)); kk.hint2 = sy; a = kk.hint + " " + a; }
                else kk.hint = sy;
                kk.alts = a.split(" ");
                r1.add(kk);
            }
            rs.add(r1);
            List<Key> r2 = new ArrayList<Key>();
            for (int i = 0; i < 9; i++) { char c = "asdfghjkl".charAt(i); r2.add(symKey(c, SYM_R2[i])); }
            rs.add(r2);
            List<Key> r3 = new ArrayList<Key>();
            r3.add(f("shift", K_SHIFT, 1.5f));
            for (int i = 0; i < 7; i++) { char c = "zxcvbnm".charAt(i); r3.add(symKey(c, SYM_R3[i])); }
            r3.add(f("del", K_DEL, 1.5f));
            rs.add(r3);
            List<Key> b = new ArrayList<Key>();
            int[] to = toolOrder();
            BottomLayout bl = curBot(land());
            for (int i = 0; i < bl.ids.length; i++) {
                String id = bl.ids[i]; float wu = bl.w[i];
                Key kk;
                if (id.equals("s0")) kk = slotKey(SLOT_KEYS, to[SLOT_KEYS], wu);
                else if (id.equals("s1")) kk = slotKey(SLOT_KEYS + 1, to[SLOT_KEYS + 1], wu);
                else if (id.equals("s2")) kk = slotKey(SLOT_KEYS + 2, to[SLOT_KEYS + 2], wu);
                else if (id.equals("comma")) { kk = f(",", ',', wu); kk.alts = new String[]{"😊", "⚙", ";", "'", "\""}; }
                else if (id.equals("dot")) { kk = f(".", '.', wu); kk.alts = new String[]{"?", "!", ",", ";", ":", "…", "-", "/", "@"}; }
                else if (id.equals("space")) kk = f("space", K_SPACE, wu);
                else kk = f("enter", K_ENTER, wu);
                kk.bottom = true; kk.bidx = i;
                b.add(kk);
            }
            rs.add(b);
        } else if (mode == M_SYM1 || mode == M_SYM2) {
            if (nr) rs.add(row("1234567890", digAlt));
            if (mode == M_SYM1) {
                if (!nr) rs.add(row("1234567890", digAlt));
                rs.add(row("@#₫_&-+()/", new String[]{null, "№", "$ € £ ¥ ¢", null, null, "– — ·", "±", "[ {", "] }", "\\"}));
                List<Key> r = new ArrayList<Key>();
                r.add(f("=\\<", K_SYM2, 1.5f));
                String cs = "*\"':;!?"; String[] al = {"★ †", "“ ” „ « »", "‘ ’ ‚ ‹ ›", null, null, "¡", "¿"};
                for (int i = 0; i < cs.length(); i++) { Key kk = k(String.valueOf(cs.charAt(i)), cs.charAt(i), 1); if (al[i] != null) kk.alts = al[i].split(" "); r.add(kk); }
                r.add(f("del", K_DEL, 1.5f));
                rs.add(r);
            } else {
                if (!nr) rs.add(row("~`|•√π÷×¶∆", null));
                rs.add(row("£€$¥^°={}\\", null));
                List<Key> r = new ArrayList<Key>();
                r.add(f("#+=", K_SYM, 1.5f));
                for (char c : "%✓[]<>…".toCharArray()) r.add(k(String.valueOf(c), c, 1));
                r.add(f("del", K_DEL, 1.5f));
                rs.add(r);
            }
            List<Key> b = new ArrayList<Key>();
            b.add(f("ABC", K_ABC, 1.2f));
            b.add(f("?123", K_NUM, 1.1f));
            b.add(f(",", ',', 0.95f));
            b.add(f("space", K_SPACE, 3.5f));
            b.add(f(".", '.', 0.95f));
            b.add(f("emoji", K_EMOJI, 1.1f));
            b.add(f("enter", K_ENTER, 1.2f));
            rs.add(b);
        } else if (mode == M_NUM) {
            // ban phim so kieu Black Shark: cot ky hieu trai, so 3x3 o giua, chuc nang ben phai
            String[] left = {"+", "-", "/"};
            String[][] dg = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}};
            int[] rc = {K_DEL, K_SPACE, K_ENTER};
            String[] ra = {"* = %", "– _", "\\ |"};
            for (int i = 0; i < 3; i++) {
                List<Key> r = new ArrayList<Key>();
                Key lk = f(left[i], left[i].charAt(0), 1.6f); lk.alts = ra[i].split(" "); r.add(lk);
                for (String s : dg[i]) r.add(k(s, s.charAt(0), 2.2f));
                r.add(f(rc[i] == K_DEL ? "del" : rc[i] == K_SPACE ? "space" : "enter", rc[i], 1.8f));
                rs.add(r);
            }
            List<Key> r = new ArrayList<Key>();
            r.add(f("ABC", K_ABC, 1.6f));
            r.add(f("#+=", K_SYM, 2.2f));
            Key z = k("0", '0', 2.2f); z.alts = new String[]{"00", "000"}; r.add(z);
            Key dt = k(".", '.', 2.2f); dt.alts = new String[]{",", ":", "("}; r.add(dt);
            Key at = f("@", '@', 1.8f); at.alts = new String[]{"#", "(", ")", "₫"}; r.add(at);
            rs.add(r);
        }
        // hang duoi cao/thap theo bo cuc nguoi dung (chi trang chu cai)
        float bhs = mode == M_LETTERS ? curBot(land()).hs : 1f;
        float rh = avail / (rs.size() - 1 + bhs);
        float side = dp(bs() ? 5 : 3), gapX = dp(bs() ? 3.2f : 3), gapY = dp(bs() ? 5 : 4.5f);
        float unit = (W - 2 * side) / 10f;
        for (int ri = 0; ri < rs.size(); ri++) {
            List<Key> rw = rs.get(ri);
            float tw = 0; for (Key kk : rw) tw += kk.wu;
            float x = side + (10 - tw) * unit / 2f;
            float y = keysTop + ri * rh;
            float rhh = ri == rs.size() - 1 ? rh * bhs : rh;
            for (Key kk : rw) {
                float w = kk.wu * unit;
                kk.r.set(x + gapX, y + gapY, x + w - gapX, y + rhh - gapY);
                x += w;
                prepareShape(kk);
                keys.add(kk);
            }
        }
        boolean freeAll = skinLetters && freeSkin() && rs.size() >= 4;
        boolean freeBot = skinLetters && !freeAll && curBot(land()).custom();
        if (skinLetters && !freeAll) for (Key kk : keys) {
            if (freeBot && kk.bottom) continue;
            String n = skinName(kk);
            if (n != null) Skin.box(n, skSx, skSy, 0, kk.r);
        }
        if (freeAll) layoutFree(rs, H);
        if (freeBot) {   // bo cuc da doi: tu xep hang duoi tren khay tron, moi phim mang khung rieng
            float x0 = 36 * skSx, x1 = 1180 * skSx, u = (x1 - x0) / BottomLayout.TOTAL, g = 4 * skSx;
            float top = BAND_Y * skSy + 4 * skSy, bot = H - 42 * skSy;
            float x = x0;
            for (Key kk : keys) if (kk.bottom) {
                float w = kk.wu * u;
                kk.r.set(x + g, top, x + w - g, bot);
                kk.free = true;
                x += w;
            }
        }
        invalidate();
    }

    // ================= bo cuc tu do (nen moi): ca 4 hang co gian, moi phim mang khung =================
    static final String[][] ROW_KEYS = {
        {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
        {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
        {"shift", "z", "x", "c", "v", "b", "n", "m", "xoa"}};
    static final float[] ROW_TOP = {186, 374, 562}, ROW_GAP = {38, 38, 36};
    private final float[][] slotW = new float[3][];   // do rong o mac dinh (don vi anh nen) - dung khi keo vach

    private void layoutFree(List<List<Key>> rs, float H) {
        BottomLayout bl = curBot(land());
        int base = rs.size() - 4;
        float y = ROW_TOP[0];
        float[] r0 = new float[4];
        for (int r = 0; r < 3; r++) {
            List<Key> row = rs.get(base + r);
            String[] names = ROW_KEYS[r];
            int n = Math.min(names.length, row.size());
            float[][] bx = new float[n][];
            for (int i = 0; i < n; i++) bx[i] = Skin.boxOf(names[i]);
            // o mac dinh: chia doi khoang giua 2 phim
            float[] sl = new float[n + 1];
            sl[0] = bx[0][0] - 10; sl[n] = bx[n - 1][0] + bx[n - 1][2] + 10;
            for (int i = 1; i < n; i++) sl[i] = (bx[i - 1][0] + bx[i - 1][2] + bx[i][0]) / 2f;
            float[] sw = new float[n];
            float tot = 0, def = sl[n] - sl[0];
            for (int i = 0; i < n; i++) { sw[i] = sl[i + 1] - sl[i]; tot += sw[i] * bl.rs[r][Math.min(i, bl.rs[r].length - 1)]; }
            slotW[r] = sw;
            float k = def / tot, x = sl[0];
            float rh = 150f * bl.rh[r];
            for (int i = 0; i < n; i++) {
                Key kk = row.get(i);
                float w = sw[i] * bl.rs[r][Math.min(i, bl.rs[r].length - 1)] * k;
                float inL = bx[i][0] - sl[i], inR = sl[i + 1] - (bx[i][0] + bx[i][2]);
                float scl = w / sw[i];
                float l = x + inL * Math.min(1f, scl), rr = x + w - inR * Math.min(1f, scl);
                // shift / xoa thap hon o chu mot chut (130/150), canh duoi
                float t = y + (bx[i][1] - ROW_TOP[r]) * bl.rh[r], b = t + bx[i][3] * bl.rh[r];
                kk.r.set(l * skSx, t * skSy, rr * skSx, b * skSy);
                kk.free = true; kk.lrow = r; kk.lcol = i; kk.cluster = 0;
                x += w;
            }
            y += rh + ROW_GAP[r];
        }
        // hang duoi
        float x0 = 36, x1 = 1180, u = (x1 - x0) / BottomLayout.TOTAL, g = 4;
        float top = y, bot = top + 150f * bl.hs;
        float x = x0;
        List<Key> brow = rs.get(base + 3);
        for (Key kk : brow) {
            float w = kk.wu * u;
            kk.r.set((x + g) * skSx, top * skSy, (x + w - g) * skSx, bot * skSy);
            kk.free = true; kk.cluster = 0;
            x += w;
        }
        // cum giap 2 ben: Shift + cac phim duoi lien ke (khong phai phay/space/cham); tuong tu Xoa ben phai
        List<Key> r2 = rs.get(base + 2);
        if (!r2.isEmpty()) {
            r2.get(0).cluster = 1; r2.get(r2.size() - 1).cluster = 2;
            for (int i = 0; i < Math.min(2, brow.size()); i++) { if (sideKey(brow.get(i))) brow.get(i).cluster = 1; else break; }
            for (int i = brow.size() - 1; i >= Math.max(0, brow.size() - 2); i--) { if (sideKey(brow.get(i)) && brow.get(i).cluster == 0) brow.get(i).cluster = 2; else break; }
        }
    }

    private static boolean sideKey(Key kk) { return kk.code != K_SPACE && kk.code != ',' && kk.code != '.'; }

    /** ve anh vuong (khung nut don) giu ti le, can giua o */
    private void fitSq(Canvas cv, String name, RectF r) {
        Bitmap b = skin.get(name);
        if (b == null) return;
        float s = Math.min(r.width(), r.height()) * 1.12f / Math.max(b.getWidth(), b.getHeight());
        float w = b.getWidth() * s, h = b.getHeight() * s;
        cv.drawBitmap(b, null, tr(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2), pBmp);
    }

    /**
     * Cat anh theo luoi (cac cot/hang so le duoc keo gian, cot/hang chan giu nguyen chi tiet) roi ghep vao
     * cac moc dich tuong ung. sx/sy: moc tren anh goc, dx/dy: moc tren man hinh (cung so luong).
     */
    private final Rect gsSrc = new Rect();
    private void gridSlice(Canvas cv, Bitmap b, int[] sx, int[] sy, float[] dx, float[] dy) {
        for (int i = 0; i + 1 < sy.length; i++) for (int j = 0; j + 1 < sx.length; j++) {
            if (sx[j + 1] <= sx[j] || sy[i + 1] <= sy[i] || dx[j + 1] - dx[j] < 0.5f || dy[i + 1] - dy[i] < 0.5f) continue;
            gsSrc.set(sx[j], sy[i], sx[j + 1], sy[i + 1]);
            // noi 0.6px de khong lo khe giua cac manh
            cv.drawBitmap(b, gsSrc, tr(dx[j] - 0.3f, dy[i] - 0.3f, dx[j + 1] + 0.3f, dy[i + 1] + 0.3f), pBmp);
        }
    }

    /**
     * Tam giap chu L do chu so huu thiet ke (cl_left / cl_right, 313x365): moc trên anh goc
     * - canh tay (Shift) rong 170, bac thang o y=190; vien trai 34, vien phai 23; hang: vien tren 50, khoi bac 140..235, chan 262..365.
     */
    private boolean drawClusterSprite(Canvas cv, RectF a, RectF b, boolean left) {
        Bitmap bm = skin.get(left ? "cl_left.webp" : "cl_right.webp");
        if (bm == null || b.isEmpty()) return false;
        float BWd = bm.getWidth(), BHt = bm.getHeight();
        float stepY = a.bottom;   // = b.top (da can o tren)
        if (left) {
            float d0 = a.left, armW = a.right - d0, totW = b.right - d0;
            if (totW < armW + 20 * skSx) return false;
            float s = Math.min(Math.min((stepY - a.top) / 190f, (b.bottom - stepY) / 175f), Math.min(armW / 170f, totW / BWd));
            if (s <= 0) return false;
            int[] sx = {0, 34, 125, 265, (int) BWd - 23, (int) BWd};
            float[] dx = {d0, d0 + 34 * s, a.right - 45 * s, a.right + 95 * s, b.right - 23 * s, b.right};
            if (dx[2] < dx[1]) dx[2] = dx[1];
            if (dx[4] < dx[3]) dx[3] = dx[4];
            int[] sy = {0, 50, 140, 235, 262, (int) BHt};
            float[] dy = {a.top, a.top + 50 * s, stepY - 50 * s, stepY + 45 * s, b.bottom - (BHt - 262) * s, b.bottom};
            if (dy[2] < dy[1]) dy[2] = dy[1];
            if (dy[4] < dy[3]) dy[3] = dy[4];
            gridSlice(cv, bm, sx, sy, dx, dy);
        } else {
            float d5 = a.right, armW = d5 - a.left, totW = d5 - b.left;
            if (totW < armW + 20 * skSx) return false;
            float s = Math.min(Math.min((stepY - a.top) / 190f, (b.bottom - stepY) / 175f), Math.min(armW / 170f, totW / BWd));
            if (s <= 0) return false;
            int W0 = (int) BWd;
            int[] sx = {0, 23, W0 - 265, W0 - 125, W0 - 34, W0};
            float[] dx = {b.left, b.left + 23 * s, a.left - 95 * s, a.left + 45 * s, d5 - 34 * s, d5};
            if (dx[2] < dx[1]) dx[1] = dx[2];
            if (dx[4] < dx[3]) dx[4] = dx[3];
            int[] sy = {0, 50, 140, 235, 262, (int) BHt};
            float[] dy = {a.top, a.top + 50 * s, stepY - 50 * s, stepY + 45 * s, b.bottom - (BHt - 262) * s, b.bottom};
            if (dy[2] < dy[1]) dy[2] = dy[1];
            if (dy[4] < dy[3]) dy[3] = dy[4];
            gridSlice(cv, bm, sx, sy, dx, dy);
        }
        return true;
    }

    // ---- ve tam giap kim loai bao quanh 1 cum (Shift + phim duoi) ----
    private final Path clPath = new Path();
    private final RectF clA = new RectF(), clB = new RectF();
    private Paint clPaint;

    private void drawClusters(Canvas cv) {
        for (int side = 1; side <= 2; side++) {
            clA.setEmpty(); clB.setEmpty();
            for (Key kk : keys) {
                if (kk.cluster != side) continue;
                if (kk.bottom) { if (clB.isEmpty()) clB.set(kk.r); else clB.union(kk.r); }
                else clA.set(kk.r);
            }
            if (clA.isEmpty() && clB.isEmpty()) continue;
            float pad = 7 * skSx, c = 16 * skSx;
            RectF a = new RectF(clA), b = new RectF(clB);
            a.inset(-pad, -pad); if (!b.isEmpty()) b.inset(-pad, -pad);
            clPath.reset();
            if (b.isEmpty()) chamfer(clPath, a, c);
            else {
                // hinh chu L / chu nhat: canh ngoai thang hang voi mep man hinh
                float outer = side == 1 ? Math.min(a.left, b.left) : Math.max(a.right, b.right);
                if (side == 1) { a.left = outer; b.left = outer; } else { a.right = outer; b.right = outer; }
                float midTop = a.bottom, midBot = b.top;
                if (midBot > midTop) { float m = (midTop + midBot) / 2; a.bottom = m; b.top = m; }
                if (drawClusterSprite(cv, a, b, side == 1)) continue;   // anh tam giap thiet ke san
                lshape(clPath, a, b, c, side == 1);
            }
            metal(cv, clPath);
        }
    }

    private static void chamfer(Path p, RectF r, float c) {
        p.moveTo(r.left + c, r.top); p.lineTo(r.right - c, r.top); p.lineTo(r.right, r.top + c);
        p.lineTo(r.right, r.bottom - c); p.lineTo(r.right - c, r.bottom); p.lineTo(r.left + c, r.bottom);
        p.lineTo(r.left, r.bottom - c); p.lineTo(r.left, r.top + c); p.close();
    }

    /** khoi ghep: a (Shift, phia tren) + b (cac phim duoi), canh ngoai chung */
    private static void lshape(Path p, RectF a, RectF b, float c, boolean left) {
        if (left) {
            p.moveTo(a.left + c, a.top); p.lineTo(a.right - c, a.top); p.lineTo(a.right, a.top + c);
            if (b.right > a.right + 1) { p.lineTo(a.right, b.top - c * 0.6f); p.lineTo(a.right + c * 0.6f, b.top); p.lineTo(b.right - c, b.top); p.lineTo(b.right, b.top + c); }
            else if (b.right < a.right - 1) { p.lineTo(a.right, a.bottom); p.lineTo(b.right + c * 0.6f, a.bottom); p.lineTo(b.right, a.bottom + c * 0.6f); }
            p.lineTo(Math.max(a.right, b.right) > b.right ? b.right : b.right, b.bottom - c); p.lineTo(b.right - c, b.bottom);
            p.lineTo(b.left + c, b.bottom); p.lineTo(b.left, b.bottom - c); p.lineTo(a.left, a.top + c); p.close();
        } else {
            p.moveTo(a.right - c, a.top); p.lineTo(a.left + c, a.top); p.lineTo(a.left, a.top + c);
            if (b.left < a.left - 1) { p.lineTo(a.left, b.top - c * 0.6f); p.lineTo(a.left - c * 0.6f, b.top); p.lineTo(b.left + c, b.top); p.lineTo(b.left, b.top + c); }
            else if (b.left > a.left + 1) { p.lineTo(a.left, a.bottom); p.lineTo(b.left - c * 0.6f, a.bottom); p.lineTo(b.left, a.bottom + c * 0.6f); }
            p.lineTo(b.left, b.bottom - c); p.lineTo(b.left + c, b.bottom);
            p.lineTo(b.right - c, b.bottom); p.lineTo(b.right, b.bottom - c); p.lineTo(a.right, a.top + c); p.close();
        }
    }

    /** vien kim loai nhieu lop (toi - xam sang - vach sang trong) + long toi mo */
    private void metal(Canvas cv, Path p) {
        if (clPaint == null) { clPaint = new Paint(Paint.ANTI_ALIAS_FLAG); clPaint.setStrokeJoin(Paint.Join.MITER); }
        Paint q = clPaint;
        q.setShader(null); q.setStyle(Paint.Style.FILL); q.setColor(0xC40E1013); cv.drawPath(p, q);
        RectF bb = new RectF(); p.computeBounds(bb, true);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeWidth(9 * skSx); q.setColor(0xFF07080A); cv.drawPath(p, q);
        q.setStrokeWidth(6 * skSx);
        q.setShader(new LinearGradient(bb.left, bb.top, bb.right, bb.bottom,
            new int[]{0xFFD9DEE3, 0xFF7C848C, 0xFFB9C0C6, 0xFF5E656C, 0xFFC9CED3}, null, Shader.TileMode.CLAMP));
        cv.drawPath(p, q);
        q.setShader(null);
        q.setStrokeWidth(1.6f * skSx); q.setColor(0x99FFFFFF); cv.drawPath(p, q);
        // vach vang trang tri o canh ngoai
        q.setStyle(Paint.Style.FILL); q.setColor(0xCCF2B705);
        float h = 22 * skSy, w = 4 * skSx;
        for (int i = 0; i < 3; i++) {
            float yy = bb.top + bb.height() * 0.32f + i * 7 * skSy;
            if (bb.left < getWidth() / 2f) cv.drawRect(bb.left + 9 * skSx, yy, bb.left + 9 * skSx + w, yy + 4 * skSy, q);
            else cv.drawRect(bb.right - 9 * skSx - w, yy, bb.right - 9 * skSx, yy + 4 * skSy, q);
        }
    }

    /** phim o vi tri ?123 / #+= co the doi thanh cong cu bat ky */
    private Key slotKey(int slot, int item, float w) {
        Key k = item == A_KNUM ? f("?123", K_NUM, w) : item == A_KSYM ? f("#+=", K_SYM, w) : item == A_KLANG ? f("lang", K_LANG, w) : f("", K_TOOL, w);
        k.slot = slot; k.tool = item;
        return k;
    }

    static String skinName(Key kk) {
        if (kk.slot == SLOT_KEYS) return "so_123";
        if (kk.slot == SLOT_KEYS + 1) return "ky_hieu";
        if (kk.slot == SLOT_KEYS + 2) return "doi_ngon_ngu";
        switch (kk.code) {
            case K_SHIFT: return "shift";
            case K_DEL: return "xoa";
            case K_NUM: return "so_123";
            case K_SYM: return "ky_hieu";
            case ',': return "dau_phay";
            case K_SPACE: return "space";
            case '.': return "dau_cham";
            case K_LANG: return "doi_ngon_ngu";
            case K_ENTER: return "enter";
        }
        if (kk.code >= 'a' && kk.code <= 'z') return String.valueOf((char) kk.code);
        return null;
    }

    private String[] emojiList() { return emojiTab == 0 ? recent : Emoji.CATS[emojiTab]; }

    private void buildEmoji(int W, float avail, int rows) {
        float rh = avail / rows, side = dp(4), gap = dp(3);
        int gridRows = rows - 1, cols = 8;
        String[] list = emojiList();
        int per = gridRows * cols;
        emojiPages = Math.max(1, (list.length + per - 1) / per);
        if (emojiPage >= emojiPages) emojiPage = emojiPages - 1;
        float cw = (W - 2 * side) / cols;
        for (int i = 0; i < per; i++) {
            int idx = emojiPage * per + i;
            if (idx >= list.length) break;
            Key kk = k(list[idx], 0, 1); kk.emojiIndex = idx;
            float x = side + (i % cols) * cw, y = keysTop + (i / cols) * rh;
            kk.r.set(x + gap, y + gap, x + cw - gap, y + rh - gap);
            keys.add(kk);
        }
        float y = keysTop + gridRows * rh;
        float unit = (W - 2 * side) / 12f;
        Key abc = f("ABC", K_ABC, 1.5f);
        abc.r.set(side + gap, y + gap, side + 1.5f * unit - gap, y + rh - gap); prepareShape(abc); keys.add(abc);
        float x = side + 1.5f * unit;
        float tw = 9f * unit / Emoji.TAB_ICONS.length;
        for (int t = 0; t < Emoji.TAB_ICONS.length; t++) {
            Key tk = k(Emoji.TAB_ICONS[t], 0, 1); tk.tab = t; tk.func = true;
            tk.r.set(x + dp(1), y + gap, x + tw - dp(1), y + rh - gap); keys.add(tk); x += tw;
        }
        Key del = f("del", K_DEL, 1.5f);
        del.r.set(x + gap, y + gap, W - side - gap, y + rh - gap); prepareShape(del); keys.add(del);
        invalidate();
    }

    /** Hinh phim vat goc + gradient kim loai (tinh truoc de ve nhanh) */
    private void prepareShape(Key kk) {
        if (!bs()) return;
        RectF r = kk.r;
        float cut = Math.min(r.width(), r.height()) * 0.16f;
        kk.shape = chamfer(r, cut);
        float b = dp(2.2f);
        kk.inner = chamfer(new RectF(r.left + b, r.top + b, r.right - b, r.bottom - b), cut * 0.8f);
        kk.border = new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFFB9C1CA, 0xFF6A727C, 0xFF353B43, 0xFF575F69}, new float[]{0, 0.35f, 0.8f, 1}, Shader.TileMode.CLAMP);
        kk.borderOn = new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFFB8FFD8, GREEN, 0xFF0F6B3A}, null, Shader.TileMode.CLAMP);
        kk.fill = new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFF1D222C, 0xFF12151C, 0xFF0B0D12}, null, Shader.TileMode.CLAMP);
    }

    static Path chamfer(RectF r, float c) {
        Path p = new Path();
        p.moveTo(r.left + c, r.top);
        p.lineTo(r.right - c * 0.4f, r.top);
        p.lineTo(r.right, r.top + c * 0.4f);
        p.lineTo(r.right, r.bottom - c);
        p.lineTo(r.right - c, r.bottom);
        p.lineTo(r.left + c * 0.4f, r.bottom);
        p.lineTo(r.left, r.bottom - c * 0.4f);
        p.lineTo(r.left, r.top + c);
        p.close();
        return p;
    }

    // ================= nen Black Shark =================
    private Bitmap makeBg(int W, int H) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, H, new int[]{0xFF15181D, 0xFF0E1014, 0xFF0A0B0E}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        float kh = H - keysTop;
        // banh rang mo phia tren
        c.save(); c.clipRect(0, 0, W, keysTop + dp(10));
        gear(c, W * 0.2f, toolbarH * 0.55f, toolbarH * 1.05f, 0xFF1B1F25);
        gear(c, W * 0.42f, toolbarH * 0.2f, toolbarH * 0.6f, 0xFF181C21);
        gear(c, W * 0.8f, toolbarH * 0.6f, toolbarH * 0.95f, 0xFF1B1F25);
        c.restore();
        // vong tron trung tam phia sau phim
        float cx = W / 2f, cy = keysTop + kh * 0.5f, R = Math.min(W * 0.3f, kh * 0.46f);
        p.setShader(new RadialGradient(cx, cy, R * 1.1f, new int[]{0xFF191D23, 0xFF111317, 0x000E1014}, new float[]{0, 0.8f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.1f, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(9)); p.setColor(0xFF20242B); c.drawCircle(cx, cy, R, p);
        p.setStrokeWidth(dp(2)); p.setColor(0xFF3B424B); c.drawCircle(cx, cy, R * 0.86f, p);
        p.setStrokeWidth(dp(3)); p.setColor(0xFF262B32); p.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(5)}, 0));
        c.drawCircle(cx, cy, R * 0.72f, p); p.setPathEffect(null);
        p.setStrokeWidth(dp(2)); p.setColor(GREEN); p.setAlpha(45); c.drawCircle(cx, cy, R * 0.58f, p); p.setAlpha(255);
        for (int i = 0; i < 4; i++) { // vach xanh quanh tam
            double a = Math.PI / 4 + i * Math.PI / 2;
            float r1 = R * 0.38f, r2 = R * 0.48f;
            p.setColor(GREEN_DIM); p.setStrokeWidth(dp(3)); p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1, cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        // tam khung kim loai hai ben
        p.setStyle(Paint.Style.FILL);
        float unit = (W - dp(10)) / 10f, rowH = kh / (prefs.numberRow ? 5 : 4);
        float y3 = keysTop + rowH * (prefs.numberRow ? 3 : 2);
        for (int side = 0; side < 2; side++) {
            Path pn = new Path();
            float x0 = side == 0 ? 0 : W, sx = side == 0 ? 1 : -1;
            pn.moveTo(x0, y3 - dp(6));
            pn.lineTo(x0 + sx * unit * 1.25f, y3 - dp(6));
            pn.lineTo(x0 + sx * unit * 1.75f, y3 + dp(10));
            pn.lineTo(x0 + sx * unit * 1.75f, H);
            pn.lineTo(x0, H);
            pn.close();
            p.setColor(0xFF1A1E24); c.drawPath(pn, p);
            // van ngut trang (camo)
            c.save(); c.clipPath(pn);
            Random r = new Random(7 + side);
            for (int i = 0; i < 9; i++) {
                p.setColor(r.nextBoolean() ? 0xFF232932 : 0xFF151920);
                float bx = x0 + sx * r.nextFloat() * unit * 1.8f, by = y3 + r.nextFloat() * (H - y3);
                c.drawOval(tr(bx - dp(14), by - dp(8), bx + dp(18), by + dp(10)), p);
            }
            c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.5f)); p.setColor(0xFF4A525C); c.drawPath(pn, p); p.setStyle(Paint.Style.FILL);
            // thanh kim loai doc sat mep
            p.setShader(new LinearGradient(0, keysTop, 0, H, new int[]{0xFF8E969F, 0xFF4B525B, 0xFF6C747E}, null, Shader.TileMode.CLAMP));
            float bx = side == 0 ? 0 : W - dp(4);
            c.drawRect(bx, keysTop - dp(4), bx + dp(4), H, p); p.setShader(null);
            p.setColor(0xFFD0342C);
            for (int i = 0; i < 3; i++) c.drawRect(side == 0 ? dp(5) : W - dp(9), y3 + dp(24) + i * rowH * 0.6f, side == 0 ? dp(9) : W - dp(5), y3 + dp(30) + i * rowH * 0.6f, p);
        }
        // tem do canh bao
        p.setColor(0xFFC8102E);
        RectF tag = new RectF(unit * 1.2f, keysTop + rowH * 0.96f, unit * 1.2f + dp(26), keysTop + rowH * 0.96f + dp(10));
        c.drawRect(tag, p);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(Color.WHITE); tp.setTextSize(dp(6)); tp.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText("! WARN", tag.left + dp(2), tag.bottom - dp(2.5f), tp);
        // vien tren + den trang thai
        p.setShader(new LinearGradient(0, 0, W, 0, new int[]{0xFF5B636D, 0xFF9AA2AB, 0xFF5B636D}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, dp(2), p); p.setShader(null);
        p.setColor(GREEN); c.drawRoundRect(tr(W * 0.14f, dp(1), W * 0.21f, dp(5)), dp(2), dp(2), p);
        p.setColor(AMBER); c.drawRoundRect(tr(W * 0.215f, dp(1), W * 0.24f, dp(5)), dp(2), dp(2), p);
        hazard(c, new RectF(W * 0.77f, dp(1), W * 0.86f, dp(5)));
        // bang ten BLACK SHARK
        float pw = W * 0.44f, py0 = toolbarH - dp(3), py1 = keysTop + dp(2);
        p.setColor(0xFF2A3038); p.setStrokeWidth(dp(1.5f));
        c.drawRect(dp(6), (py0 + py1) / 2 - dp(1), W - dp(6), (py0 + py1) / 2 + dp(1), p);
        Path plate = new Path();
        plate.moveTo(W / 2f - pw / 2, py0); plate.lineTo(W / 2f + pw / 2, py0);
        plate.lineTo(W / 2f + pw / 2 - dp(10), py1); plate.lineTo(W / 2f - pw / 2 + dp(10), py1); plate.close();
        p.setColor(0xFF1C2027); c.drawPath(plate, p);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFF59616B); p.setStrokeWidth(dp(1.2f)); c.drawPath(plate, p); p.setStyle(Paint.Style.FILL);
        tp.setColor(0xFFC9D0D8); tp.setTextSize(dp(10.5f)); tp.setTypeface(fontBold); tp.setTextAlign(Paint.Align.CENTER);
        if (Build.VERSION.SDK_INT >= 21) tp.setLetterSpacing(0.18f);
        tp.setTypeface(fontTech); c.drawText("BS · VIET", W / 2f, (py0 + py1) / 2 + dp(3.8f), tp);
        tp.setLetterSpacing(0); tp.setTextSize(dp(6)); tp.setColor(0xFF6E7781); tp.setTypeface(Typeface.DEFAULT); tp.setTextAlign(Paint.Align.LEFT);
        c.drawText("SYSTEM READY", W * 0.75f, (py0 + py1) / 2 + dp(2), tp);
        hazard(c, new RectF(W * 0.88f, (py0 + py1) / 2 - dp(3), W * 0.96f, (py0 + py1) / 2 + dp(3)));
        hazard(c, new RectF(W * 0.04f, (py0 + py1) / 2 - dp(3), W * 0.12f, (py0 + py1) / 2 + dp(3)));
        // chu ky thuat mo
        tp.setTextSize(dp(7)); tp.setColor(0xFF3C434C);
        c.drawText("TITAN-X  03", dp(8), H - dp(3), tp);
        return b;
    }

    private void gear(Canvas c, float cx, float cy, float r, int col) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(4));
        c.drawCircle(cx, cy, r * 0.78f, p);
        p.setStrokeWidth(dp(2)); c.drawCircle(cx, cy, r * 0.42f, p);
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 14; i++) {
            c.save(); c.rotate(i * 360f / 14, cx, cy);
            c.drawRect(cx - r * 0.07f, cy - r, cx + r * 0.07f, cy - r * 0.8f, p);
            c.restore();
        }
    }

    private void hazard(Canvas c, RectF r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.save(); c.clipRect(r);
        p.setColor(0xFF111111); c.drawRect(r, p);
        p.setColor(0xFFE8B923); p.setStrokeWidth(r.height() * 0.6f);
        for (float x = r.left - r.height(); x < r.right + r.height(); x += r.height() * 1.4f) c.drawLine(x, r.bottom, x + r.height(), r.top, p);
        c.restore();
    }

    // ================= ve =================
    @Override protected void onDraw(Canvas cv) {
        long now = SystemClock.uptimeMillis();
        boolean anim = false;
        int W = getWidth(), H = (int) ch();
        if (floating) { // thanh keo + bo goc
            pFill.setColor(0xF0101317);
            cv.drawRoundRect(tr(0, 0, W, getHeight()), dp(14), dp(14), pFill);
            pFill.setColor(barDragging ? cAccent : 0xFF6A727C);
            cv.drawRoundRect(tr(W / 2f - dp(22), floatBarH / 2 - dp(2.5f), W / 2f + dp(22), floatBarH / 2 + dp(2.5f)), dp(3), dp(3), pFill);
            cv.save();
            cv.clipPath(roundPath(new RectF(0, floatBarH, W, getHeight()), dp(12)));
            cv.translate(0, floatBarH);
        }
        // tien trinh man mo
        long it = introStart >= 0 ? (long) ((now - introStart) * (INTRO_MS / 1000f) / prefs.introSec) : -1;
        if (it >= INTRO_MS) { introStart = -1; it = -1; }
        if (it >= 0) {
            anim = true;
            labelAlpha = it < 820 ? 0f : Math.min(1, (it - 820) / 130f);
            stripeAlpha = it < 680 ? 1f : (it < 820 ? 1f : Math.max(0, 1 - (it - 820) / 130f));
            spaceOffset = it < 820 ? dp(46) : dp(46) * (1 - Fx.ease((it - 820) / 130f));
        } else { labelAlpha = 1; stripeAlpha = 0; spaceOffset = 0; }
        boolean ub = drawUserBg(cv, W, H);
        if (sk()) {
            Bitmap b = ub ? null : skin.board();
            tmpR.set(0, 0, W, H);
            Bitmap pl = b != null && freeBand() ? skin.get("bot_plain.webp") : null;
            if (pl != null) {   // nen tach doi: tren giu nguyen, khay duoi tron (3 manh doc, giu ray chan)
                float by = BAND_Y * skSy;
                cv.drawBitmap(b, new Rect(0, 0, b.getWidth(), (int) BAND_Y), tr(0, 0, W, by), pBmp);
                int pw = pl.getWidth(), off = (int) (BAND_Y - 720);   // bot_plain bat dau tu y=720
                int top = off + 8, bot = pl.getHeight() - 40;
                float th = 8 * skSy, bh = 40 * skSy;
                cv.drawBitmap(pl, new Rect(0, off, pw, top), tr(0, by, W, by + th), pBmp);
                cv.drawBitmap(pl, new Rect(0, top, pw, bot), tr(0, by + th, W, H - bh), pBmp);
                cv.drawBitmap(pl, new Rect(0, bot, pw, pl.getHeight()), tr(0, H - bh, W, H), pBmp);
            } else if (b != null) cv.drawBitmap(b, null, tmpR, pBmp); else if (!ub) cv.drawColor(cBg);
            if (mode == M_LETTERS && freeSkin()) drawClusters(cv);
            if (mode != M_LETTERS && !ub) { // trang so / ky hieu / emoji: phu tam toi len vung phim
                pFill.setColor(0xF20C0E12);
                cv.drawRoundRect(tr(dp(5), keysTop - dp(2), W - dp(5), H - dp(3)), dp(10), dp(10), pFill);
            }
        } else if (ub) {
        } else if (bs()) {
            if (bg == null || bg.getWidth() != W || bg.getHeight() != H) { try { bg = makeBg(W, H); } catch (Throwable t) { bg = null; } }
            if (bg != null) cv.drawBitmap(bg, 0, 0, null); else cv.drawColor(cBg);
        } else cv.drawColor(cBg);
        boolean rgbAnim = prefs.rgb && drawRgb(cv, W, now);
        if (it < 0 || it >= 680) drawToolbar(cv, W);
        for (Key kk : keys) {
            float t = kk.down ? 1f : Math.max(0f, 1f - (now - kk.upAt) / 220f);
            if (t > 0 && !kk.down) anim = true;
            boolean sp = kk.code == K_SPACE && spaceOffset > 0;
            if (sp) { cv.save(); cv.translate(0, spaceOffset); }
            boolean wig = botEdit && kk.bottom;
            if (wig) {   // che do chinh: phim lac nhe nhu man hinh chinh iPhone; phim dang keo di theo ngon tay
                cv.save();
                if (kk.bidx == botDrag) cv.translate(botDragDx, 0);
                cv.rotate((float) Math.sin(now / 95.0 + kk.bidx * 1.7) * 1.1f, kk.r.centerX(), kk.r.centerY());
                anim = true;
            }
            if (sk()) drawKeySkin(cv, kk, t, now); else if (bs()) drawKeyBS(cv, kk, t, now); else drawKeySimple(cv, kk, t);
            if (stripeAlpha > 0 && bs() && kk.emojiIndex < 0 && kk.tab < 0) drawStripes(cv, kk);
            if (wig) cv.restore();
            if (sp) cv.restore();
        }
        anim |= drawFx(cv, now);
        anim |= drawTrail(cv, now);
        drawPreview(cv);
        drawAlts(cv);
        if (it >= 0 && it < 840) { if (sk()) drawIntroSkin(cv, W, H, it); else drawIntroCover(cv, W, H, it); }
        if (adjustMode) drawAdjust(cv, W, H);
        if (botEdit) drawBotEdit(cv, W, H);
        if (toolEdit) drawToolEdit(cv, W, H);
        if (floating) cv.restore();
        if (now - langFlashAt < 1200) anim = true;
        // hieu ung dang chay: ve theo khung hinh; chi con vien RGB: 30 hinh/giay (tiet kiem pin, giam nong may)
        if (anim) postInvalidateOnAnimation(); else if (rgbAnim && isShown()) postInvalidateDelayed(33);
    }

    static Path roundPath(RectF r, float rad) { Path p = new Path(); p.addRoundRect(r, rad, rad, Path.Direction.CW); return p; }

    /** vach vang den tren phim khi chua "cap dien" */
    private void drawStripes(Canvas cv, Key kk) {
        pStroke.setStrokeWidth(dp(1.6f));
        pStroke.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(3)}, 0));
        pStroke.setColor(Fx.alpha(0xFFE8B923, stripeAlpha * 0.85f));
        float y1 = kk.r.top + kk.r.height() * 0.62f, y2 = y1 + dp(3.5f);
        cv.drawLine(kk.r.left + dp(5), y1, kk.r.right - dp(5), y1, pStroke);
        pStroke.setColor(Fx.alpha(0xFF15181C, stripeAlpha));
        cv.drawLine(kk.r.left + dp(5), y2, kk.r.right - dp(5), y2, pStroke);
        pStroke.setPathEffect(null);
    }

    // ================= man mo ban phim =================
    private void drawIntroCover(Canvas cv, int W, int H, long t) {
        float kt = keysTop, cx = W / 2f, cy = kt + (H - kt) * 0.47f, R = Math.min(W * 0.2f, (H - kt) * 0.32f);
        float open = t < 680 ? 0 : Fx.ease((t - 680) / 140f);
        for (int side = 0; side < 2; side++) {
            cv.save();
            cv.translate((side == 0 ? -1 : 1) * open * W * 0.56f, 0);
            cv.clipRect(side == 0 ? 0 : W / 2f, 0, side == 0 ? W / 2f : W, H);
            // nen nap che
            if (bg != null) cv.drawBitmap(bg, 0, 0, null);
            pFill.setColor(0xB80C0E11); cv.drawRect(0, 0, W, H, pFill);
            hazardLabel(cv, W / 2f, toolbarH + dp(4), "HOLD DOWN");
            hazardLabel(cv, W / 2f, H - dp(12), "WARNING");
            if (t < 160) { fan(cv, W * 0.12f, H * 0.8f, dp(24), t * 2.2f); fan(cv, W * 0.88f, H * 0.8f, dp(24), -t * 2.2f); }
            float na = t < 120 ? 0 : Math.min(1, (t - 120) / 100f);
            if (na > 0) {
                int sc = cv.saveLayerAlpha(0, 0, W, H, (int) (255 * na));
                float s = 0.96f + 0.04f * na;
                cv.scale(s, s, cx, cy);
                navyPanel(cv, new RectF(W * 0.07f, kt - dp(8), W * 0.93f, H - dp(16)));
                cv.restoreToCount(sc);
            }
            coreDisc(cv, cx, cy, R, t);
            if (t >= 560) {
                float a = Math.min(1, (t - 560) / 80f);
                for (int k = 0; k < 2; k++) {
                    float dy = k == 0 ? -R * 0.28f : R * 0.18f;
                    fxr.heatBar(cv, cx - R * 1.05f, cx - R * 1.9f, cy + dy, R * 0.22f, a);
                    fxr.heatBar(cv, cx + R * 1.05f, cx + R * 1.9f, cy + dy, R * 0.22f, a);
                }
            }
            cv.restore();
        }
        // khung ngoac xanh luc mo cua
        if (t >= 680 && t < 840) {
            float a = 1 - (t - 680) / 160f, s = R * (1.25f + 0.25f * (t - 680) / 160f);
            Path b = new Path();
            for (int i = 0; i < 4; i++) {
                float sx = (i % 2 == 0) ? -1 : 1, sy = (i < 2) ? -1 : 1;
                b.moveTo(cx + sx * s, cy + sy * s * 0.35f); b.lineTo(cx + sx * s, cy + sy * s * 0.75f); b.lineTo(cx + sx * s * 0.6f, cy + sy * s * 1.0f);
            }
            fxr.glowStroke(cv, b, Fx.GREEN_RING, 3.5f * d, a, 8 * d, 0xFFD8FFE8);
        }
        // hoi nuoc phut ra hai ben
        if (t >= 120 && t < 620) {
            float f = (t - 120) / 500f;
            for (int side = 0; side < 2; side++) for (int i = 0; i < 5; i++) {
                Random r = new Random(side * 10 + i);
                float prog = Math.min(1, f * 1.6f - i * 0.08f);
                if (prog <= 0) continue;
                float x = (side == 0 ? 0 : W) + (side == 0 ? 1 : -1) * (W * 0.05f + W * 0.12f * prog);
                float y = cy + (r.nextFloat() * 28 - 14) * d - prog * 8 * d;
                float rad = (8 + 22 * prog) * d * (0.7f + 0.5f * r.nextFloat());
                float a = 0.55f * (1 - prog) * (f < 0.85f ? 1 : (1 - f) / 0.15f);
                fxr.steamPuff(cv, x, y, rad, a);
            }
        }
    }

    private void hazardLabel(Canvas c, float cx, float cy, String text) {
        float w = dp(96), h = dp(11);
        RectF r = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        hazard(c, new RectF(r.left, r.top, r.left + dp(24), r.bottom));
        hazard(c, new RectF(r.right - dp(24), r.top, r.right, r.bottom));
        pFill.setColor(0xFF15181C); c.drawRect(r.left + dp(24), r.top, r.right - dp(24), r.bottom, pFill);
        pStroke.setStrokeWidth(dp(1)); pStroke.setColor(0xFF8E969F); c.drawRect(r, pStroke);
        pSmall.setTypeface(fontTech); pSmall.setTextSize(dp(6.5f)); pSmall.setColor(0xFFE6EAEE);
        c.drawText(text, cx, cy + dp(2.3f), pSmall);
    }

    private void fan(Canvas c, float cx, float cy, float r, float ang) {
        pFill.setColor(0xFF0D0F12); c.drawCircle(cx, cy, r, pFill);
        pStroke.setStrokeWidth(dp(2)); pStroke.setColor(0xFF5A626C); c.drawCircle(cx, cy, r, pStroke);
        pFill.setColor(0xFF2E343C);
        for (int i = 0; i < 6; i++) {
            c.save(); c.rotate(ang + i * 60, cx, cy);
            Path p = new Path(); p.moveTo(cx, cy); p.quadTo(cx + r * 0.6f, cy - r * 0.5f, cx + r * 0.85f, cy - r * 0.1f); p.quadTo(cx + r * 0.4f, cy + r * 0.05f, cx, cy);
            c.drawPath(p, pFill); c.restore();
        }
        pFill.setColor(0xFF5A626C); c.drawCircle(cx, cy, r * 0.18f, pFill);
    }

    private Path octa(float cx, float cy, float r) {
        Path p = new Path();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close(); return p;
    }

    private void navyPanel(Canvas c, RectF r) {
        Path pth = chamfer(r, r.height() * 0.08f);
        pFill.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFF323C52, 0xFF253045, Shader.TileMode.CLAMP));
        c.drawPath(pth, pFill); pFill.setShader(null);
        c.save(); c.clipPath(pth);
        Random rnd = new Random(5);
        for (int i = 0; i < 16; i++) {
            float x = r.left + rnd.nextFloat() * r.width(), y = r.top + rnd.nextFloat() * r.height();
            pFill.setColor(i % 2 == 1 ? 0xFF2A3346 : 0xFF384360);
            c.drawOval(tr(x - dp(30), y - dp(12), x + dp(36), y + dp(14)), pFill);
        }
        c.restore();
        pStroke.setStrokeWidth(dp(3));
        pStroke.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFF8E969F, 0xFF3F464F, Shader.TileMode.CLAMP));
        c.drawPath(pth, pStroke); pStroke.setShader(null);
        float w = r.width(), h = r.height();
        pFill.setColor(0xFFE8B923);
        c.drawRect(r.left + w * 0.08f, r.top + h * 0.1f, r.left + w * 0.18f, r.top + h * 0.1f + dp(2), pFill);
        c.drawRect(r.right - w * 0.18f, r.top + h * 0.1f, r.right - w * 0.08f, r.top + h * 0.1f + dp(2), pFill);
        Paint tp = pSmall; tp.setTypeface(fontTech); tp.setTextAlign(Paint.Align.LEFT);
        tp.setTextSize(dp(13)); tp.setColor(0xFF9AA3AD); c.drawText("CORE-V", r.left + w * 0.07f, r.top + h * 0.27f, tp);
        RectF tag = new RectF(r.left + w * 0.07f, r.top + h * 0.31f, r.left + w * 0.27f, r.top + h * 0.39f);
        pFill.setColor(0xFFC8102E); c.drawRect(tag, pFill);
        pStroke.setStrokeWidth(dp(1)); pStroke.setColor(0xFFFFFFFF); c.drawRect(tag, pStroke);
        tp.setTextAlign(Paint.Align.CENTER); tp.setTextSize(dp(7.5f)); tp.setColor(0xFFFFFFFF);
        c.drawText("SYSTEM BOOT", tag.centerX(), tag.bottom - tag.height() * 0.28f, tp);
        tp.setTextAlign(Paint.Align.RIGHT); tp.setTextSize(dp(28)); tp.setColor(0xFFC9D0D8);
        c.drawText("03", r.right - w * 0.07f, r.bottom - h * 0.22f, tp);
        tp.setTextSize(dp(7)); tp.setColor(0xFF9AA3AD);
        c.drawText("POWER CORE", r.right - w * 0.07f, r.bottom - h * 0.13f, tp);
        tp.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 2; i++) {
            float xx = i == 0 ? r.left + w * 0.2f : r.right - w * 0.2f, cy = r.centerY();
            pFill.setColor(0xFF1A1F29); c.drawCircle(xx, cy, dp(9), pFill);
            pStroke.setStrokeWidth(dp(2)); pStroke.setColor(0xFF7A828C); c.drawCircle(xx, cy, dp(9), pStroke);
            pFill.setColor(0xFF4A525C); c.drawCircle(xx, cy, dp(4), pFill);
        }
        pFill.setColor(0xFF0E1014);
        for (int k = 0; k < 4; k++) c.drawRect(r.left + w * 0.1f + k * dp(5), r.bottom - h * 0.25f, r.left + w * 0.1f + k * dp(5) + dp(2.5f), r.bottom - h * 0.18f, pFill);
    }

    private void coreDisc(Canvas c, float cx, float cy, float R, long t) {
        pFill.setShader(new RadialGradient(cx, cy, R * 1.25f, new int[]{0xFF2A2F37, 0xFF2A2F37, 0xFF15181D}, new float[]{0, 0.75f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.25f, pFill); pFill.setShader(null);
        pStroke.setStrokeWidth(R * 0.12f);
        pStroke.setShader(new LinearGradient(cx, cy - R * 1.2f, cx, cy + R * 1.2f, new int[]{0xFFC9D0D8, 0xFF5A626C, 0xFF8E969F}, null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.13f, pStroke); pStroke.setShader(null);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            float x = cx + (float) Math.cos(a) * R * 1.2f, y = cy + (float) Math.sin(a) * R * 1.2f;
            Path o = octa(x, y, R * 0.17f);
            pFill.setColor(0xFF2B3037); c.drawPath(o, pFill);
            pStroke.setStrokeWidth(dp(1.5f)); pStroke.setColor(0xFF6A727C); c.drawPath(o, pStroke);
        }
        pFill.setColor(0xFF0E1014); c.drawCircle(cx, cy, R * 0.98f, pFill);
        pStroke.setStrokeWidth(dp(1.2f)); pStroke.setColor(0xFF2A3038);
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36;
            c.drawLine(cx + (float) Math.cos(a) * R * 0.9f, cy + (float) Math.sin(a) * R * 0.9f, cx + (float) Math.cos(a) * R * 0.97f, cy + (float) Math.sin(a) * R * 0.97f, pStroke);
        }
        if (t < 120) { // bieu tuong loi chua sang
            pFill.setColor(0xFF1C2026); c.drawPath(octa(cx, cy, R * 0.55f), pFill);
            float u = R * 0.28f;
            Path b = new Path();
            b.moveTo(cx + u * 0.2f, cy - u * 1.1f); b.lineTo(cx - u * 0.55f, cy + u * 0.1f); b.lineTo(cx - u * 0.02f, cy + u * 0.1f);
            b.lineTo(cx - u * 0.25f, cy + u * 1.1f); b.lineTo(cx + u * 0.6f, cy - u * 0.15f); b.lineTo(cx + u * 0.05f, cy - u * 0.15f); b.close();
            pFill.setShader(new LinearGradient(cx, cy - u, cx, cy + u, 0xFF8E969F, 0xFF3A4048, Shader.TileMode.CLAMP));
            c.drawPath(b, pFill); pFill.setShader(null);
            return;
        }
        int col; float a;
        if (t < 420) { col = Fx.AMBER; a = Math.min(1, (t - 120) / 100f); }
        else { col = Fx.lerp(Fx.AMBER, Fx.GREEN_RING, (t - 420) / 140f); a = 1; }
        float amp = t < 380 ? 0 : Math.min(2.6f, (t - 380) / 60f) * d;
        float ringR = R * 0.66f;
        fxr.energyRing(c, cx, cy, ringR, col, a, amp, t);
        pStroke.setStrokeWidth(dp(2.4f)); pStroke.setStrokeCap(Paint.Cap.ROUND); pStroke.setColor(Fx.alpha(Fx.GREEN_RING, 0.9f * a));
        for (int i = 0; i < 4; i++) {
            double an = Math.PI / 4 + i * Math.PI / 2;
            c.drawLine(cx + (float) Math.cos(an) * ringR * 0.35f, cy + (float) Math.sin(an) * ringR * 0.35f, cx + (float) Math.cos(an) * ringR * 0.5f, cy + (float) Math.sin(an) * ringR * 0.5f, pStroke);
        }
        pStroke.setStrokeCap(Paint.Cap.BUTT);
    }

    // ================= bo phim anh HP =================
    private RectF sbox(String n) { RectF r = new RectF(); Skin.box(n, skSx, skSy, 0, r); return r; }

    private void bmp(Canvas cv, String path, RectF dst, int alpha) {
        Bitmap b = skin.get(path);
        if (b == null) return;
        pBmp.setAlpha(alpha); cv.drawBitmap(b, null, dst, pBmp); pBmp.setAlpha(255);
    }

    /** ve anh co giu tam phan trai/phai (cho phim rong) */
    private void slice3(Canvas cv, Bitmap b, RectF r, int alpha) {
        if (b == null) return;
        pBmp.setAlpha(alpha);
        int bw = b.getWidth(), bh = b.getHeight(), e = bw * 30 / 96;
        float ed = e * (r.height() / bh);
        if (r.width() < ed * 2.2f) { cv.drawBitmap(b, null, r, pBmp); pBmp.setAlpha(255); return; }
        cv.drawBitmap(b, new Rect(0, 0, e, bh), new RectF(r.left, r.top, r.left + ed, r.bottom), pBmp);
        cv.drawBitmap(b, new Rect(e, 0, bw - e, bh), new RectF(r.left + ed, r.top, r.right - ed, r.bottom), pBmp);
        cv.drawBitmap(b, new Rect(bw - e, 0, bw, bh), new RectF(r.right - ed, r.top, r.right, r.bottom), pBmp);
        pBmp.setAlpha(255);
    }

    /** ve anh co gian 9 manh: 4 goc giu ti le (cung ti le canh ngan), canh va long keo gian */
    private void slice9(Canvas cv, Bitmap b, RectF r, int L, int T, int R, int B) {
        if (b == null) return;
        int bw = b.getWidth(), bh = b.getHeight();
        float s = Math.min(r.width() / bw, r.height() / bh);
        s = Math.min(s * 1.0f, Math.min(r.width() / (L + R + 2f), r.height() / (T + B + 2f)));
        float l = L * s, t = T * s, rr = R * s, bb = B * s;
        int[] sx = {0, L, bw - R, bw}, sy = {0, T, bh - B, bh};
        float[] dx = {r.left, r.left + l, r.right - rr, r.right}, dy = {r.top, r.top + t, r.bottom - bb, r.bottom};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            if (sx[j + 1] <= sx[j] || sy[i + 1] <= sy[i] || dx[j + 1] <= dx[j] || dy[i + 1] <= dy[i]) continue;
            s9src.set(sx[j], sy[i], sx[j + 1], sy[i + 1]);
            cv.drawBitmap(b, s9src, tr(dx[j], dy[i], dx[j + 1], dy[i + 1]), pBmp);
        }
    }
    private final Rect s9src = new Rect();

    // ================= font chu tren phim do nguoi dung chon =================
    private Typeface keyFont;
    public void setKeyFont(Typeface tf) { keyFont = tf; fitCache.clear(); invalidate(); }
    private final Rect fitB = new Rect();
    private final java.util.HashMap<String, float[]> fitCache = new java.util.HashMap<String, float[]>();

    /**
     * Ve 1-2 ky tu bang font tuy chon, do dung khung net that cua chu (getTextBounds) roi thu phong cho vua
     * ~58% ngang / ~46% doc cua phim va can giua theo net chu (font viet tay co duoi dai van nam gon trong o).
     */
    private void fitChar(Canvas cv, String l, RectF r, Typeface tf, int color, int glowC) {
        pText.setTypeface(tf);
        float[] m = fitCache.get(l);
        if (m == null) {
            pText.setTextSize(100f);
            pText.getTextBounds(l, 0, l.length(), fitB);
            m = new float[]{Math.max(1, fitB.width()), Math.max(1, fitB.height()), fitB.left, fitB.top, pText.measureText(l)};
            fitCache.put(l, m);
        }
        float sz = 100f * Math.min(r.width() * 0.58f / m[0], r.height() * 0.46f / m[1]);
        sz = Math.min(sz, 100f * r.height() * 0.62f / Math.max(m[1], 60f));   // khong de chu nho (dau cham) phong qua to
        float k = sz / 100f;
        pText.setTextSize(sz);
        pText.setTextAlign(Paint.Align.LEFT);
        pText.setColor(color);
        if (glowC != 0) pText.setShadowLayer(Math.max(1f, sz * 0.09f), 0, 0, glowC);
        float x = r.centerX() - (m[2] + m[0] / 2f) * k, y = r.centerY() + r.height() * 0.04f - (m[3] + m[1] / 2f) * k;
        cv.drawText(l, x, y, pText);
        pText.clearShadowLayer();
        pText.setTextAlign(Paint.Align.CENTER);
    }

    private PorterDuffColorFilter yellow;

    /** ve bieu tuong anh giu ti le, toi da fw x fh phan cua o phim, can giua */
    private boolean iconFit(Canvas cv, String name, RectF r, float fw, float fh, int alpha) {
        Bitmap b = skin.get(name);
        if (b == null) return false;
        float sc = Math.min(r.width() * fw / b.getWidth(), r.height() * fh / b.getHeight());
        float w = b.getWidth() * sc, h = b.getHeight() * sc;
        bmp(cv, name, new RectF(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2), alpha);
        return true;
    }

    private void drawKeySkin(Canvas cv, Key kk, float t, long now) {
        if (kk.emojiIndex >= 0 || kk.tab >= 0) { drawKeyBS(cv, kk, t, now); return; }
        boolean letters = mode == M_LETTERS, board = letters && sk() && userBg() == null && !kk.free;
        int la = (int) (255 * labelAlpha);
        RectF r = kk.r;
        // 1. mat phim (doc: phim ve san tren anh nen; ngang: mat phim 3 manh co gian)
        String orig = null;
        if (board) {
            switch (kk.code) {
                case K_SHIFT: orig = shift > 0 && skin.get("o_shift_up.webp") != null ? "o_shift_up.webp" : "o_shift.webp"; break;
                case K_DEL: orig = "o_xoa.webp"; break;
                case ',': orig = "o_dau_phay.webp"; break;
                case '.': orig = "o_dau_cham.webp"; break;
                case K_SPACE: orig = "o_space.webp"; break;
                case K_ENTER: if (enterLabel.equals("↵")) orig = "o_enter.webp"; break;
            }
            if (orig != null) bmp(cv, orig, r, 255);
            if (t > 0 && !kk.func) bmp(cv, "key_p.webp", r, (int) (255 * t));
        } else if (kk.free) {
            // moi phim mang khung rieng (co gian 9 manh). Cum Shift/Xoa + phim duoi nam tren tam giap chung (ve truoc)
            if (kk.code == K_SPACE) slice9(cv, skin.get("f_space.webp"), r, 78, 44, 78, 44);
            else if (kk.code >= 'a' && kk.code <= 'z') slice9(cv, skin.get(t > 0.05f ? "f_key_p.webp" : "f_key.webp"), r, 12, 22, 12, 22);
            else if ((kk.code == ',' || kk.code == '.') && skin.get(kk.code == ',' ? "f_comma.webp" : "f_dot.webp") != null)
                slice9(cv, skin.get(kk.code == ',' ? "f_comma.webp" : "f_dot.webp"), r, 24, 58, 24, 56);   // khung "THE LEFT" / "THE RIGHT"
            else if (kk.cluster == 0) slice9(cv, skin.get("f_small.webp"), r, 14, 28, 30, 30);
        } else {
            slice3(cv, skin.get(t > 0.05f && !kk.func ? "key_p.webp" : "key.webp"), r, 255);
        }
        if (t > 0 && kk.func) { pFill.setColor(Fx.alpha(cAccent, 0.22f * t)); cv.drawRoundRect(r, dp(6), dp(6), pFill); }
        if (orig != null) {
            if (kk.code == K_SPACE) { pSmall.setTypeface(fontLex); pSmall.setTextSize(dp(7.5f)); pSmall.setColor(Fx.alpha(now - langFlashAt < 1200 ? cAccent : cHint, labelAlpha)); cv.drawText(langLabel, r.centerX(), r.top + r.height() * 0.2f, pSmall); }
            if (kk.code == K_SHIFT && shift > 0) {
                pFill.setColor(shift == 2 ? 0xFFFFD23C : cAccent);
                pFill.setShadowLayer(dp(4), 0, 0, pFill.getColor());
                cv.drawRoundRect(tr(r.centerX() - dp(9), r.bottom - dp(9), r.centerX() + dp(9), r.bottom - dp(6.5f)), dp(1.5f), dp(1.5f), pFill);
                pFill.clearShadowLayer();
            }
            return;
        }
        // 2. nhan
        if (!board && kk.code == K_SHIFT) { drawLabel(cv, kk, now); return; }
        String lab = null;
        if (kk.code == K_TOOL) { drawIcon(cv, kk.tool, r.centerX(), r.centerY(), Math.min(r.width(), r.height()) * 0.5f, GREEN); return; }
        switch (kk.code) {
            case K_LANG: lab = prefs.vietnamese ? "l_VI.webp" : "l_EN.webp"; break;
            case K_NUM: lab = "l_123.webp"; break;
            case K_SYM: lab = "l_ky_hieu.webp"; break;
            case K_ABC: lab = "l_ABC.webp"; break;
            case K_SPACE: { // bieu tuong [ SPACE ] cua bo AKUMA thay cho chu "Tieng Viet"
                if (iconFit(cv, "l_space_ic.webp", r, 0.72f, 0.40f, la)) {
                    if (letters) { pSmall.setTypeface(fontLex); pSmall.setTextSize(dp(7.5f)); pSmall.setColor(Fx.alpha(now - langFlashAt < 1200 ? cAccent : cHint, labelAlpha)); cv.drawText(langLabel, r.centerX(), r.top + r.height() * 0.22f, pSmall); }
                    return;
                }
                lab = prefs.vietnamese ? "l_space_vi.webp" : "l_space_en.webp"; break;
            }
            case K_ENTER:
                if (kk.free && enterLabel.equals("↵") && iconFit(cv, "i_enter.webp", r, 0.8f, 0.62f, la)) return;
                lab = enterLabel.equals("Gửi") ? "l_gui.webp" : enterLabel.equals("Tìm") ? "l_tim.webp" : enterLabel.equals("Đi") ? "l_di.webp"
                    : enterLabel.equals("Tiếp") ? "l_tiep.webp" : enterLabel.equals("Xong") ? "l_xong.webp" : null;
                if (lab == null) { drawLabel(cv, kk, now); return; }
                break;
            case K_DEL: if (!board) { if (!iconFit(cv, "l_xoa.webp", r, 0.62f, 0.42f, la)) drawLabel(cv, kk, now); return; } break;
            case K_EMOJI: case K_SYM2: drawLabel(cv, kk, now); return;
        }
        if (lab != null) {
            Bitmap b = skin.get(lab);
            if (b != null) { // nhan 140x150 / 300x150: giu ti le, can giua
                float sc = Math.min(r.width() / b.getWidth(), r.height() / b.getHeight()) * 1.05f;
                float w = b.getWidth() * sc, h = b.getHeight() * sc;
                bmp(cv, lab, new RectF(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2), la);
                return;
            }
        }
        String l = kk.label;
        if (letters && kk.code > 0 && Character.isLetter((char) kk.code) && shift > 0) l = l.toUpperCase();
        if (keyFont != null && !kk.func && l.length() <= 2) {   // font nguoi dung chon: chu vua khit trong o
            boolean dn0 = kk.down;
            fitChar(cv, l, r, keyFont, Fx.alpha(dn0 ? 0xFFFFD23C : 0xFF7DF09E, labelAlpha), Fx.alpha(dn0 ? 0xFFFFB020 : 0xFF2FD873, 0.55f * labelAlpha));
            if (kk.hint != null) { pSmall.setTypeface(fontLex); pSmall.setTextSize(dp(8.5f)); pSmall.setColor(Fx.alpha(cHint, labelAlpha)); cv.drawText(kk.hint, r.right - dp(8), r.top + dp(12), pSmall);
                if (kk.hint2 != null) cv.drawText(kk.hint2, r.left + dp(8), r.top + dp(12), pSmall); }
            return;
        }
        // man doc: giu bo chu anh AKUMA goc (nhu 2.7.4)
        Bitmap g = land() ? null : skin.glyph(l);
        if (g != null) {
            float sc = Math.min(r.width() / g.getWidth(), r.height() / g.getHeight());
            float w = g.getWidth() * sc, h = g.getHeight() * sc;
            RectF dst = new RectF(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2);
            if (kk.down && !kk.func) { if (yellow == null) yellow = new PorterDuffColorFilter(0xFFFFD23C, PorterDuff.Mode.SRC_IN); pBmp.setColorFilter(yellow); }
            pBmp.setAlpha(la); cv.drawBitmap(g, null, dst, pBmp); pBmp.setAlpha(255); pBmp.setColorFilter(null);
            if (kk.hint != null) { pSmall.setTypeface(fontLex); pSmall.setTextSize(dp(8.5f)); pSmall.setColor(Fx.alpha(cHint, labelAlpha)); cv.drawText(kk.hint, r.right - dp(8), r.top + dp(12), pSmall);
                if (kk.hint2 != null) cv.drawText(kk.hint2, r.left + dp(8), r.top + dp(12), pSmall); }
            return;
        }
        // man ngang (hoac thieu anh chu): font vector Lexend, net o moi ti le
        float gsc = Math.min(r.width() / 96f, r.height() / 150f);
        boolean dn = kk.down && !kk.func;
        pText.setTypeface(fontLex); pText.setTextSize((l.length() > 1 ? 60 : 84) * gsc);
        pText.setColor(Fx.alpha(dn ? 0xFFFFD23C : 0xFF7DF09E, labelAlpha));
        pText.setShadowLayer(Math.max(1f, 7 * gsc), 0, 0, Fx.alpha(dn ? 0xFFFFB020 : 0xFF2FD873, 0.55f * labelAlpha));
        cv.drawText(l, r.centerX(), r.centerY() + 26 * gsc, pText);
        pText.clearShadowLayer();
        if (kk.hint != null) {
            // nam trong long phim (tranh vien kim loai): o long = o phim tru vien ~13px anh goc moi phia
            RectF in = sk() ? new RectF(r.left + 13 * skSx, r.top + 13 * skSy, r.right - 13 * skSx, r.bottom - 13 * skSy) : r;
            float hs = Math.min(dp(9), in.height() * 0.24f), pad = Math.max(dp(2), hs * 0.35f);
            pSmall.setTypeface(fontLex); pSmall.setTextSize(hs); pSmall.setColor(Fx.alpha(cHint, labelAlpha));
            float hw = pSmall.measureText(kk.hint) / 2, by = in.top + pad + hs * 0.78f;
            cv.drawText(kk.hint, in.right - pad - hw, by, pSmall);
            if (kk.hint2 != null) cv.drawText(kk.hint2, in.left + pad + pSmall.measureText(kk.hint2) / 2, by, pSmall);
        }
    }

    private void drawToolbarSkin(Canvas cv, int W) {
        chips.clear();
        if (trSrc != null) { pFill.setColor(0xF00B0D10); cv.drawRect(0, 0, W, toolbarH, pFill); drawTranslateBar(cv, dp(6), W - dp(6), dp(6), toolbarH - dp(6), GREEN); return; }
        Chip lang = new Chip(); lang.action = A_LANG; lang.r.set(sbox("top_logo")); chips.add(lang);
        if (freeSkin() && userBg() == null) { fitSq(cv, "tb_left.webp", lang.r); fitSq(cv, "tb_right.webp", sbox("top_an")); }
        if (!prefs.vietnamese && userBg() == null && !freeSkin()) {   // EN: nua vong vang doi xung (lat ngang) so voi VI
            Bitmap ring = skin.get("lang_en_ring.webp");
            if (ring != null) cv.drawBitmap(ring, null, new RectF(75 * skSx, 44 * skSy, 151 * skSx, 120 * skSy), pBmp);
        }
        centerText(cv, prefs.vietnamese ? "VI" : "EN", lang.r.centerX(), lang.r.centerY(), lang.r.height() * 0.3f, fontLex, GREEN, true);
        boolean showSug = suggestions != null && !suggestions.isEmpty() && !toolsForced;
        Chip right = new Chip(); right.action = showSug ? A_TOOLS : A_HIDE; right.r.set(sbox("top_an")); chips.add(right);
        float rcx = right.r.centerX(), rcy = right.r.centerY();
        if (showSug) {
            pStroke.setColor(GREEN); pStroke.setStrokeWidth(dp(2.4f)); pStroke.setStrokeCap(Paint.Cap.ROUND); glow(pStroke, true);
            cv.drawLine(rcx - dp(3), rcy - dp(6), rcx + dp(3), rcy, pStroke); cv.drawLine(rcx + dp(3), rcy, rcx - dp(3), rcy + dp(6), pStroke);
            pStroke.clearShadowLayer(); pStroke.setStrokeCap(Paint.Cap.BUTT);
        } else {
            Bitmap b = skin.get("top_an.webp");
            if (b != null) { float ss = Math.min(skSx, skSy), w = b.getWidth() * ss, h = b.getHeight() * ss; bmp(cv, "top_an.webp", new RectF(rcx - w / 2, rcy - h / 2, rcx + w / 2, rcy + h / 2), 255); }
        }
        float x0 = lang.r.right + dp(6), x1 = right.r.left - dp(6), top = lang.r.top, bot = lang.r.bottom;
        if (showSug) {
            x1 = drawSmart(cv, x1, top, bot, GREEN);
            int n = Math.min(3, suggestions.size());
            float cw = (x1 - x0) / n;
            for (int i = 0; i < n; i++) {
                Chip c = new Chip(); c.r.set(x0 + i * cw, top, x0 + (i + 1) * cw, bot);
                c.label = suggestions.get(i); c.action = A_SUGGEST; c.index = i; c.bold = i == suggestCenter; chips.add(c);
                pText.setTextSize(dp(c.bold ? 18 : 16.5f)); pText.setTypeface(fontLex);
                pText.setColor(c.bold ? GREEN : 0xFFB6F5CF); glow(pText, c.bold);
                String str = ellipsize(c.label, c.r.width() - dp(8));
                Paint.FontMetrics fm = pText.getFontMetrics();
                cv.drawText(str, c.r.centerX(), c.r.centerY() - (fm.ascent + fm.descent) / 2, pText);
                pText.clearShadowLayer();
                if (i > 0) { pFill.setColor(0x5539FF8E); cv.drawRect(c.r.left, top + dp(12), c.r.left + dp(1), bot - dp(12), pFill); }
            }
            return;
        }
        RectF s1 = sbox("top_1"), s4 = sbox("top_4");
        float L = s1.left - dp(6), Rr = s4.right + dp(6), slot = (Rr - L) / 6f, ic = Math.min(s1.width(), s1.height()) * 0.74f;
        if (offerLabel != null && !toolEdit) { drawOffer(cv, L, Rr, top, bot, GREEN); return; }
        boolean clip = clipPreview != null && updateLabel == null && !toolEdit;
        int[] acts = visibleTools(clip);
        int start = 0;
        float bandL = L - dp(4), bandW = Rr - L;
        boolean settled = stepPage(), page1 = !toolEdit && (pageX > 0.001f || toolPage == 1);
        int chip0 = chips.size();
        toolsShown = true; toolBandL = bandL; toolBandR = Rr + dp(4);
        cv.save(); cv.clipRect(bandL, 0, Rr + dp(4), toolbarH);
        cv.save(); cv.translate(-pageX * bandW, 0);
        if (clip) {
            Chip c = new Chip(); c.action = A_CLIPCHIP; c.label = clipPreview; c.r.set(L, s1.top + dp(4), L + slot * 2, s1.bottom - dp(4)); chips.add(c);
            pStroke.setStrokeWidth(dp(1.2f)); pStroke.setColor(GREEN); pStroke.setAlpha(170); cv.drawRoundRect(c.r, dp(6), dp(6), pStroke); pStroke.setAlpha(255);
            pText.setTextSize(dp(12)); pText.setTypeface(fontLex); pText.setColor(0xFFB6F5CF);
            if (SkUi.marquee(cv, "📋 " + c.label.replace('\n', ' '), pText, c.r.left + dp(8), c.r.right - dp(8), c.r.centerY() + dp(4), d, true)) postInvalidateDelayed(16);
            start = 2;
        }
        for (int i = 0; i < acts.length && start + i < 6; i++) {
            int a = acts[i];
            float cx = L + slot * (start + i + 0.5f);
            Chip c = new Chip(); c.action = a; c.r.set(L + slot * (start + i), top, L + slot * (start + i + 1), bot); chips.add(c);
            drawTool(cv, a, cx, s1.centerY(), a == A_UPDATE ? ic * 1.1f : ic, GREEN);
        }
        cv.restore();
        if (!(toolPage == 0 && settled)) while (chips.size() > chip0) chips.remove(chips.size() - 1);
        if (page1) {
            int[] t2 = trayTools();
            cv.save(); cv.translate((1 - pageX) * bandW, 0);
            for (int i = 0; i < t2.length && i < 6; i++) {
                float cx = L + slot * (i + 0.5f);
                if (toolPage == 1 && settled) { Chip c = new Chip(); c.action = t2[i]; c.r.set(L + slot * i, top, L + slot * (i + 1), bot); chips.add(c); }
                drawTool(cv, t2[i], cx, s1.centerY(), ic, GREEN);
            }
            cv.restore();
        }
        cv.restore();
        drawPageDots(cv, (L + Rr) / 2f, bot + dp(1), GREEN);
    }

    private void drawIntroSkin(Canvas cv, int W, int H, long t) {
        Bitmap im = skin.intro();
        if (im == null) { drawIntroCover(cv, W, H, t); return; }
        float asp = skSy > 0 ? skSx / skSy : 1;   // man ngang keo gian: anh mo cung ti le nhu nen
        float sw = im.getWidth(), sh = Math.min(im.getHeight(), sw * H / W * asp);
        float sTop = Math.max(0, Math.min(im.getHeight() - sh, Skin.RING_Y - sh * 0.52f));
        Rect src = new Rect(0, (int) sTop, (int) sw, (int) (sTop + sh));
        float s = W / sw, sy = H / sh;
        float cx = Skin.RING_X * s, cy = (Skin.RING_Y - sTop) * sy, R = Skin.RING_R * Math.min(s, sy), seam = Skin.SEAM_X * s;
        float open = t < 680 ? 0 : Fx.ease((t - 680) / 140f);
        int BLUE = 0xFF2EA8FF, BCORE = 0xFFDDF4FF;
        for (int side = 0; side < 2; side++) {
            cv.save();
            cv.translate((side == 0 ? -1 : 1) * open * W * 0.56f, 0);
            cv.clipRect(side == 0 ? 0 : seam, 0, side == 0 ? seam : W, H);
            tmpR.set(0, 0, W, H);
            cv.drawBitmap(im, src, tmpR, pBmp);
            float dark = t < 150 ? 0.6f : Math.max(0, 0.6f * (1 - (t - 150) / 250f));
            if (dark > 0) { pFill.setColor(Fx.alpha(0xFF05070A, dark)); cv.drawRect(0, 0, W, H, pFill); }
            float off = t < 150 ? 1 : Math.max(0, 1 - (t - 150) / 200f);
            if (off > 0) { // vong con tat
                pFill.setShader(new RadialGradient(cx, cy, R * 1.35f, new int[]{Fx.alpha(0xFF0A0D12, off), Fx.alpha(0xFF0A0D12, off), Fx.alpha(0xFF0A0D12, 0)}, new float[]{0, 0.75f, 1}, Shader.TileMode.CLAMP));
                cv.drawCircle(cx, cy, R * 1.35f, pFill); pFill.setShader(null);
            }
            if (t >= 150) {
                float a = Math.min(1, (t - 150) / 150f);
                float amp = (t < 400 ? 1.5f : 3.2f) * d;
                float pulse = 1 + 0.03f * (float) Math.sin(t / 40.0);
                fxr.energyRing(cv, cx, cy, R * pulse, BLUE, a, amp, t);
            }
            cv.restore();
        }
        // hoi nuoc o hai voi
        if (t >= 150 && t < 700) {
            float f = (t - 150) / 550f;
            float[][] vents = {{450, 235, -1}, {890, 235, 1}};
            for (float[] v : vents) for (int i = 0; i < 5; i++) {
                Random r = new Random((int) v[0] + i);
                float prog = Math.min(1, f * 1.5f - i * 0.1f);
                if (prog <= 0) continue;
                float x = v[0] * s + v[2] * prog * 40 * d + (r.nextFloat() * 12 - 6) * d, y = (v[1] - sTop) * sy - prog * 28 * d;
                float rad = (6 + 18 * prog) * d * (0.7f + 0.5f * r.nextFloat());
                fxr.steamPuff(cv, x, y, rad, 0.6f * (1 - prog));
            }
        }
        // loe xanh luc cua mo
        if (t >= 680 && t < 840) {
            float a = 1 - (t - 680) / 160f;
            pFill.setShader(new android.graphics.LinearGradient(seam - dp(30), 0, seam + dp(30), 0, new int[]{0x002EA8FF, Fx.alpha(BLUE, 0.8f * a), 0x002EA8FF}, null, Shader.TileMode.CLAMP));
            cv.drawRect(seam - dp(30), 0, seam + dp(30), H, pFill); pFill.setShader(null);
        }
    }

    // ================= che do chinh kich thuoc / noi =================
    private void drawAdjust(Canvas cv, int W, int H) {
        pFill.setColor(0xD00A0C0F); cv.drawRect(0, 0, W, H, pFill);
        float cx = W / 2f, cy = H * 0.36f;
        pStroke.setColor(cAccent); pStroke.setStrokeWidth(dp(3)); pStroke.setStrokeCap(Paint.Cap.ROUND); glow(pStroke, true);
        cv.drawLine(cx, cy - dp(30), cx, cy + dp(30), pStroke);
        cv.drawLine(cx - dp(12), cy - dp(18), cx, cy - dp(30), pStroke); cv.drawLine(cx + dp(12), cy - dp(18), cx, cy - dp(30), pStroke);
        cv.drawLine(cx - dp(12), cy + dp(18), cx, cy + dp(30), pStroke); cv.drawLine(cx + dp(12), cy + dp(18), cx, cy + dp(30), pStroke);
        pStroke.clearShadowLayer(); pStroke.setStrokeCap(Paint.Cap.BUTT);
        pText.setTypeface(font); pText.setTextSize(dp(14)); pText.setColor(0xFFE6EAEE);
        cv.drawText("Kéo lên / xuống để đổi chiều cao · " + heightPct + "%", cx, cy + dp(56), pText);
        if (floating) { pText.setTextSize(dp(12)); pText.setColor(cHint); cv.drawText("Giữ thanh trên cùng để di chuyển bàn phím nổi", cx, cy + dp(76), pText); }
        String[] labels = {floating ? "Neo bàn phím" : "Bàn phím nổi", "Mặc định", "Xong"};
        float bw = (W - dp(40)) / 3f, by = H - dp(54);
        for (int i = 0; i < 3; i++) {
            RectF r = adjBtn[i];
            r.set(dp(10) + i * (bw + dp(10)), by, dp(10) + i * (bw + dp(10)) + bw, by + dp(42));
            pFill.setColor(i == 2 ? cAccent : (adjPressed == i ? 0xFF3A414C : 0xFF262B33));
            cv.drawRoundRect(r, dp(10), dp(10), pFill);
            pText.setTypeface(fontBold); pText.setTextSize(dp(14)); pText.setColor(i == 2 ? 0xFF0B0D10 : 0xFFE6EAEE);
            cv.drawText(labels[i], r.centerX(), r.centerY() + dp(5), pText);
        }
    }

    private boolean adjustTouch(MotionEvent e) {
        float x = e.getX(), y = e.getY() - floatBarH;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                adjPressed = -1;
                for (int i = 0; i < 3; i++) if (adjBtn[i].contains(x, y)) adjPressed = i;
                adjStartY = e.getRawY(); adjStartPct = heightPct; adjDragging = false; adjStartKeys = ch() - keysTop;
                break;
            case MotionEvent.ACTION_MOVE:
                if (adjPressed < 0) {
                    float dy = e.getRawY() - adjStartY;
                    if (Math.abs(dy) > dp(6)) adjDragging = true;
                    if (adjDragging) {
                        int pct = Math.round(adjStartPct * (adjStartKeys - dy) / adjStartKeys);
                        pct = Math.max(70, Math.min(140, pct));
                        if (pct != heightPct && listener != null) listener.onLayoutChange(L_HEIGHT, pct, 0);
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
                if (adjPressed >= 0 && adjBtn[adjPressed].contains(x, y) && listener != null) {
                    if (adjPressed == 0) listener.onLayoutChange(L_FLOAT, 0, 0);
                    else if (adjPressed == 1) listener.onLayoutChange(L_RESET, 0, 0);
                    else { adjustMode = false; listener.onLayoutChange(L_DONE, 0, 0); }
                }
                adjPressed = -1; adjDragging = false;
                break;
        }
        invalidate();
        return true;
    }

    private boolean drawRgb(Canvas cv, int W, long now) {
        boolean live = now - lastTouch < 2500;
        float phase = (now % 3000) / 3000f;
        int[] cols = new int[7];
        for (int i = 0; i < 7; i++) cols[i] = Color.HSVToColor(new float[]{((phase + i / 6f) % 1f) * 360f, 0.85f, 1f});
        pFill.setShader(new LinearGradient(0, 0, W, 0, cols, null, Shader.TileMode.CLAMP));
        pFill.setAlpha(live ? 255 : 0);
        if (live) cv.drawRect(0, ch() - dp(2.5f), W, ch(), pFill);
        pFill.setShader(null); pFill.setAlpha(255);
        return live;
    }

    private void glow(Paint p, boolean on) {
        if (on && bs()) p.setShadowLayer(dp(6), 0, 0, (cAccent & 0x00FFFFFF) | 0xCC000000); else p.clearShadowLayer();
    }

    private void drawKeyBS(Canvas cv, Key kk, float t, long now) {
        if (kk.emojiIndex >= 0) {
            if (t > 0) { pFill.setColor(cPress); pFill.setAlpha((int) (220 * t)); cv.drawRoundRect(kk.r, dp(8), dp(8), pFill); pFill.setAlpha(255); }
            drawEmojiLabel(cv, kk); return;
        }
        if (kk.tab >= 0) {
            if (kk.tab == emojiTab) { pStroke.setStrokeWidth(dp(1.5f)); pStroke.setColor(cAccent); cv.drawRoundRect(kk.r, dp(6), dp(6), pStroke); }
            drawEmojiLabel(cv, kk); return;
        }
        if (kk.shape == null) prepareShape(kk);
        boolean space = kk.code == K_SPACE;
        boolean lock = kk.code == K_SHIFT && shift == 2;
        // vien kim loai
        pFill.setShader(t > 0.05f || lock ? kk.borderOn : kk.border);
        pFill.setAlpha(255);
        cv.drawPath(kk.shape, pFill);
        pFill.setShader(kk.fill);
        cv.drawPath(kk.inner, pFill);
        pFill.setShader(null);
        if (t > 0) {
            boolean letterKey = !kk.func && kk.code > 0;
            if (letterKey) { // mat phim chuyen xanh + vien sang ben trong (nhu video)
                pFill.setColor(0xFF0E5A3A); pFill.setAlpha((int) (215 * t)); cv.drawPath(kk.inner, pFill); pFill.setAlpha(255);
                if (kk.glowIn == null) { float ins = dp(5.2f); kk.glowIn = chamfer(new RectF(kk.r.left + ins, kk.r.top + ins, kk.r.right - ins, kk.r.bottom - ins), Math.min(kk.r.width(), kk.r.height()) * 0.1f); }
                pStroke.setStrokeWidth(dp(1.6f)); pStroke.setColor(cAccent); pStroke.setAlpha((int) (255 * t));
                pStroke.setShadowLayer(dp(3), 0, 0, cAccent); cv.drawPath(kk.glowIn, pStroke); pStroke.clearShadowLayer(); pStroke.setAlpha(255);
            } else { pFill.setColor(cAccent); pFill.setAlpha((int) (60 * t)); cv.drawPath(kk.inner, pFill); pFill.setAlpha(255); }
        }
        // vach sang phia tren ben trong
        pStroke.setStrokeWidth(dp(1)); pStroke.setColor(0x33FFFFFF);
        cv.drawLine(kk.r.left + dp(8), kk.r.top + dp(3.5f), kk.r.right - dp(8), kk.r.top + dp(3.5f), pStroke);
        if (space) { // tam trang tri phim cach: tam giac vang o goc
            pFill.setColor(AMBER);
            float s = dp(4);
            tri(cv, kk.r.left + dp(6), kk.r.top + dp(6), s, false);
            tri(cv, kk.r.right - dp(6), kk.r.top + dp(6), s, true);
            tri(cv, kk.r.left + dp(6), kk.r.bottom - dp(6), s, false);
            tri(cv, kk.r.right - dp(6), kk.r.bottom - dp(6), s, true);
        }
        drawLabel(cv, kk, now);
    }

    private void tri(Canvas cv, float x, float y, float s, boolean right) {
        Path p = new Path();
        if (right) { p.moveTo(x, y - s / 2); p.lineTo(x, y + s / 2); p.lineTo(x - s, y); }
        else { p.moveTo(x, y - s / 2); p.lineTo(x, y + s / 2); p.lineTo(x + s, y); }
        p.close(); cv.drawPath(p, pFill);
    }

    private void drawKeySimple(Canvas cv, Key kk, float t) {
        float rad = dp(7);
        if (kk.emojiIndex >= 0) {
            if (t > 0) { pFill.setColor(cPress); pFill.setAlpha((int) (200 * t)); cv.drawRoundRect(kk.r, rad, rad, pFill); pFill.setAlpha(255); }
            drawEmojiLabel(cv, kk); return;
        }
        boolean enter = kk.code == K_ENTER;
        int base = enter ? cAccent : (kk.func ? cFunc : cKey);
        if (kk.tab >= 0) base = kk.tab == emojiTab ? cPress : cBg;
        if (kk.code == K_SHIFT && shift > 0) base = shift == 2 ? cAccent : cPress;
        pFill.setColor(KeyboardView.blend(base, enter ? 0xFFFFFFFF : cPress, t * (enter ? 0.35f : 0.9f)));
        cv.drawRoundRect(kk.r, rad, rad, pFill);
        if (prefs.glow && t > 0) { pStroke.setStrokeWidth(dp(1.6f)); pStroke.setColor(cAccent); pStroke.setAlpha((int) (230 * t)); cv.drawRoundRect(kk.r, rad, rad, pStroke); pStroke.setAlpha(255); }
        if (kk.tab >= 0) { drawEmojiLabel(cv, kk); return; }
        drawLabel(cv, kk, SystemClock.uptimeMillis());
    }

    private void drawEmojiLabel(Canvas cv, Key kk) {
        pText.setTypeface(Typeface.DEFAULT); pText.clearShadowLayer(); pText.setColor(Color.WHITE);
        pText.setTextSize(kk.tab >= 0 ? dp(18) : dp(26));
        Paint.FontMetrics fm = pText.getFontMetrics();
        cv.drawText(kk.label, kk.r.centerX(), kk.r.centerY() - (fm.ascent + fm.descent) / 2, pText);
    }

    private int ink() { return bs() ? cAccent : cText; }

    private void centerText(Canvas cv, String s, float cx, float cy, float size, Typeface tf, int color, boolean glowOn) {
        pText.setTypeface(tf); pText.setTextSize(size); pText.setColor(color); glow(pText, glowOn);
        Paint.FontMetrics fm = pText.getFontMetrics();
        cv.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2, pText);
        pText.clearShadowLayer();
    }

    private void drawLabel(Canvas cv, Key kk, long now) {
        float cx = kk.r.centerX(), cy = kk.r.centerY();
        int ink = ink();
        float s = Math.min(kk.r.height(), dp(56));
        pStroke.clearShadowLayer();
        if (kk.code == K_TOOL) { drawIcon(cv, kk.tool, cx, cy, Math.min(kk.r.width(), kk.r.height()) * 0.52f, ink); return; }
        switch (kk.code) {
            case K_SHIFT: {
                float b = s * 0.42f;
                RectF r = new RectF(cx - b / 2, cy - b / 2, cx + b / 2, cy + b / 2);
                pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2)); glow(pStroke, true);
                if (shift > 0) {   // chu hoa: khung ngoac + chu A cach dieu
                    float bb = b * 1.15f, rr = bb * 0.22f, gp = bb * 0.2f, x0 = cx - bb / 2, y0 = cy - bb / 2, x1 = cx + bb / 2, y1 = cy + bb / 2;
                    Path fr = new Path();
                    fr.moveTo(x0, cy - gp); fr.lineTo(x0, y0 + rr); fr.quadTo(x0, y0, x0 + rr, y0); fr.lineTo(x1 - rr, y0); fr.quadTo(x1, y0, x1, y0 + rr); fr.lineTo(x1, cy - gp);
                    fr.moveTo(x0, cy + gp); fr.lineTo(x0, y1 - rr); fr.quadTo(x0, y1, x0 + rr, y1); fr.lineTo(x1 - rr, y1); fr.quadTo(x1, y1, x1, y1 - rr); fr.lineTo(x1, cy + gp);
                    fr.moveTo(cx - 0.2f * bb, cy + 0.22f * bb); fr.lineTo(cx + 0.04f * bb, cy - 0.22f * bb); fr.lineTo(cx + 0.12f * bb, cy + 0.22f * bb); fr.lineTo(cx + 0.2f * bb, cy + 0.22f * bb);
                    fr.moveTo(cx - 0.24f * bb, cy + 0.05f * bb); fr.lineTo(cx + 0.09f * bb, cy + 0.05f * bb);
                    pStroke.setStrokeCap(Paint.Cap.ROUND); pStroke.setStrokeJoin(Paint.Join.ROUND);
                    pStroke.setColor(shift == 2 ? 0xFFFFD23C : ink); glow(pStroke, true);
                    cv.drawPath(fr, pStroke);
                    pStroke.clearShadowLayer();
                    if (shift == 2) { pFill.setColor(0xFFFFD23C); cv.drawCircle(cx, y1 + dp(5), dp(2), pFill); }
                    return;
                }
                cv.drawRoundRect(r, dp(4), dp(4), pStroke);
                pStroke.clearShadowLayer();
                centerText(cv, "a", cx, cy, b * 0.78f, fontBold, ink, false);
                if (shift == 1) { pFill.setColor(ink); cv.drawCircle(cx, r.bottom + dp(5), dp(2), pFill); }
                return;
            }
            case K_DEL: {
                float w = s * 0.5f, hh = s * 0.32f;
                Path p = new Path();
                p.moveTo(cx - w / 2, cy); p.lineTo(cx - w / 2 + hh / 2, cy - hh / 2); p.lineTo(cx + w / 2, cy - hh / 2);
                p.lineTo(cx + w / 2, cy + hh / 2); p.lineTo(cx - w / 2 + hh / 2, cy + hh / 2); p.close();
                pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2)); pStroke.setStrokeJoin(Paint.Join.ROUND); glow(pStroke, true);
                cv.drawPath(p, pStroke);
                float xc = cx + w * 0.1f, xs = hh * 0.22f;
                cv.drawLine(xc - xs, cy - xs, xc + xs, cy + xs, pStroke); cv.drawLine(xc - xs, cy + xs, xc + xs, cy - xs, pStroke);
                pStroke.clearShadowLayer();
                return;
            }
            case K_ENTER: {
                if (!enterLabel.equals("↵")) { centerText(cv, enterLabel, cx, cy, enterLabel.length() > 3 ? dp(13) : dp(16), fontBold, ink, true); return; }
                float w = s * 0.42f, hh = s * 0.24f;
                Path p = new Path();
                p.moveTo(cx + w / 2, cy - hh); p.lineTo(cx + w / 2, cy); p.lineTo(cx - w / 2, cy);
                p.moveTo(cx - w / 2 + hh * 0.7f, cy - hh * 0.7f); p.lineTo(cx - w / 2, cy); p.lineTo(cx - w / 2 + hh * 0.7f, cy + hh * 0.7f);
                pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2.6f)); pStroke.setStrokeCap(Paint.Cap.ROUND); pStroke.setStrokeJoin(Paint.Join.ROUND); glow(pStroke, true);
                cv.drawPath(p, pStroke); pStroke.clearShadowLayer(); pStroke.setStrokeCap(Paint.Cap.BUTT);
                return;
            }
            case K_SPACE: {
                boolean flash = now - langFlashAt < 1200;
                if (bs()) {
                    float ch = s * 0.16f, gap = kk.r.width() * 0.3f;
                    pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2.6f)); pStroke.setStrokeCap(Paint.Cap.ROUND); glow(pStroke, true);
                    cv.drawLine(cx - gap, cy, cx - gap + ch, cy - ch, pStroke); cv.drawLine(cx - gap, cy, cx - gap + ch, cy + ch, pStroke);
                    cv.drawLine(cx + gap, cy, cx + gap - ch, cy - ch, pStroke); cv.drawLine(cx + gap, cy, cx + gap - ch, cy + ch, pStroke);
                    pStroke.clearShadowLayer(); pStroke.setStrokeCap(Paint.Cap.BUTT);
                    centerText(cv, "SPACE", cx, cy + dp(1), dp(10), fontTech, ink, true);
                    pSmall.setTypeface(font); pSmall.setTextSize(dp(7.5f)); pSmall.setColor(flash ? ink : cHint);
                    cv.drawText(langLabel, cx, kk.r.top + dp(10), pSmall);
                } else {
                    centerText(cv, langLabel, cx, cy, dp(13), flash ? fontBold : font, flash ? cAccent : cHint, false);
                }
                return;
            }
            case K_LANG: {
                float b = s * 0.46f;
                RectF r = new RectF(cx - b / 2, cy - b / 2, cx + b / 2, cy + b / 2);
                pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2)); glow(pStroke, true);
                cv.drawRoundRect(r, dp(5), dp(5), pStroke); pStroke.clearShadowLayer();
                centerText(cv, prefs.vietnamese ? "VI" : "EN", cx, cy, b * 0.42f, fontBold, ink, false);
                return;
            }
            case K_EMOJI: {
                float r = s * 0.2f;
                pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2)); glow(pStroke, true);
                cv.drawCircle(cx, cy, r, pStroke);
                cv.drawArc(tr(cx - r * 0.55f, cy - r * 0.35f, cx + r * 0.55f, cy + r * 0.55f), 20, 140, false, pStroke);
                pStroke.clearShadowLayer();
                pFill.setColor(ink); cv.drawCircle(cx - r * 0.35f, cy - r * 0.25f, dp(1.6f), pFill); cv.drawCircle(cx + r * 0.35f, cy - r * 0.25f, dp(1.6f), pFill);
                return;
            }
        }
        if (bs() && (kk.code == ',' || kk.code == '.') && kk.func) {
            if (kk.code == '.') { pFill.setColor(AMBER); pFill.setShadowLayer(dp(6), 0, 0, 0xCCFFB020); cv.drawCircle(cx, cy, dp(3.2f), pFill); pFill.clearShadowLayer(); }
            else centerText(cv, ",", cx, cy - dp(3), dp(24), fontBold, AMBER, false);
            return;
        }
        String l = kk.label;
        if ((mode == M_LETTERS) && kk.code > 0 && Character.isLetter((char) kk.code) && shift > 0) l = l.toUpperCase();
        float ts = kk.func && l.length() > 1 ? dp(14) : (mode == M_NUM && !kk.func ? dp(26) : dp(23));
        int lc = (bs() && kk.down && !kk.func) ? 0xFFFFD23C : ink;
        if (labelAlpha < 1f) lc = Fx.alpha(lc, labelAlpha);
        if (keyFont != null && !kk.func && l.length() <= 2) fitChar(cv, l, kk.r, keyFont, lc, labelAlpha > 0.6f ? Fx.alpha(lc, 0.45f) : 0);
        else centerText(cv, l, cx, cy, ts, kk.func && l.length() > 1 ? fontTech : (kk.func ? fontBold : font), lc, labelAlpha > 0.6f);
        if (kk.hint != null) {
            pSmall.setTypeface(font); pSmall.setTextSize(dp(9)); pSmall.setColor(cHint);
            cv.drawText(kk.hint, kk.r.right - dp(8), kk.r.top + dp(12), pSmall);
            if (kk.hint2 != null) cv.drawText(kk.hint2, kk.r.left + dp(8), kk.r.top + dp(12), pSmall);
        }
    }

    // ---------- thanh cong cu / goi y ----------
    private void octagon(Canvas cv, RectF r, boolean active) {
        Path p = chamfer(r, r.width() * 0.3f);
        Path o = new Path();
        float c = r.width() * 0.29f;
        o.moveTo(r.left + c, r.top); o.lineTo(r.right - c, r.top); o.lineTo(r.right, r.top + c); o.lineTo(r.right, r.bottom - c);
        o.lineTo(r.right - c, r.bottom); o.lineTo(r.left + c, r.bottom); o.lineTo(r.left, r.bottom - c); o.lineTo(r.left, r.top + c); o.close();
        pFill.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0xFF9DA5AF, 0xFF3D434B}, null, Shader.TileMode.CLAMP));
        cv.drawPath(o, pFill); pFill.setShader(null);
        RectF in = new RectF(r.left + dp(2.5f), r.top + dp(2.5f), r.right - dp(2.5f), r.bottom - dp(2.5f));
        Path i = new Path(); float ci = in.width() * 0.29f;
        i.moveTo(in.left + ci, in.top); i.lineTo(in.right - ci, in.top); i.lineTo(in.right, in.top + ci); i.lineTo(in.right, in.bottom - ci);
        i.lineTo(in.right - ci, in.bottom); i.lineTo(in.left + ci, in.bottom); i.lineTo(in.left, in.bottom - ci); i.lineTo(in.left, in.top + ci); i.close();
        pFill.setColor(active ? 0xFF16251E : 0xFF14171D); cv.drawPath(i, pFill);
    }

    private void drawToolbar(Canvas cv, int W) {
        toolsShown = false;
        if (sk() && mode != M_EMOJI) { drawToolbarSkin(cv, W); return; }
        chips.clear();
        float top = dp(4), bot = toolbarH - dp(3), oh = bot - top;
        int ink = ink();
        if (trSrc != null) { drawTranslateBar(cv, dp(5), W - dp(5), top, bot, bs() ? GREEN : cAccent); return; }
        if (mode == M_EMOJI) {
            pText.setTextSize(dp(13)); pText.setColor(cHint); pText.setTypeface(font);
            String name = emojiTab == 0 ? "Gần đây" : "Biểu cảm";
            cv.drawText(name + (emojiPages > 1 ? "  ·  " + (emojiPage + 1) + "/" + emojiPages + "  (vuốt ngang để sang trang)" : ""), W / 2f, toolbarH / 2f + dp(5), pText);
            return;
        }
        // logo trai: doi ngon ngu
        Chip lang = new Chip(); lang.action = A_LANG; lang.r.set(dp(5), top, dp(5) + oh, bot); chips.add(lang);
        if (bs()) octagon(cv, lang.r, true);
        else { pFill.setColor(prefs.vietnamese ? cAccent : cFunc); cv.drawRoundRect(lang.r, oh / 2, oh / 2, pFill); }
        float lcx = lang.r.centerX(), lcy = lang.r.centerY(), lr = oh * 0.3f;
        if (bs()) {
            pStroke.setStrokeWidth(dp(2.2f)); pStroke.setColor(ink); glow(pStroke, true);
            cv.drawArc(tr(lcx - lr, lcy - lr, lcx + lr, lcy + lr), -60, 290, false, pStroke);
            pStroke.clearShadowLayer(); pStroke.setColor(AMBER); cv.drawArc(tr(lcx - lr, lcy - lr, lcx + lr, lcy + lr), 235, 45, false, pStroke);
        }
        centerText(cv, prefs.vietnamese ? "VI" : "EN", lcx, lcy, oh * 0.3f, fontBold, bs() ? ink : (prefs.vietnamese ? 0xFF0B0D10 : cText), false);

        boolean showSug = suggestions != null && !suggestions.isEmpty() && !toolsForced;
        Chip right = new Chip(); right.action = showSug ? A_TOOLS : A_HIDE; right.r.set(W - dp(5) - oh, top, W - dp(5), bot); chips.add(right);
        if (bs()) octagon(cv, right.r, false);
        float rcx = right.r.centerX(), rcy = right.r.centerY();
        if (showSug) {
            pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2.4f)); pStroke.setStrokeCap(Paint.Cap.ROUND); glow(pStroke, true);
            cv.drawLine(rcx - dp(3), rcy - dp(6), rcx + dp(3), rcy, pStroke); cv.drawLine(rcx + dp(3), rcy, rcx - dp(3), rcy + dp(6), pStroke);
            pStroke.clearShadowLayer(); pStroke.setStrokeCap(Paint.Cap.BUTT);
        } else {
            Path tr = new Path(); float ts = oh * 0.22f;
            tr.moveTo(rcx - ts, rcy - ts * 0.6f); tr.lineTo(rcx + ts, rcy - ts * 0.6f); tr.lineTo(rcx, rcy + ts * 0.8f); tr.close();
            pStroke.setColor(ink); pStroke.setStrokeWidth(dp(2.2f)); pStroke.setStrokeJoin(Paint.Join.ROUND); glow(pStroke, true);
            cv.drawPath(tr, pStroke); pStroke.clearShadowLayer();
        }
        float x0 = lang.r.right + dp(6), x1 = right.r.left - dp(6);
        if (showSug) {
            x1 = drawSmart(cv, x1, top, bot, ink);
            int n = Math.min(3, suggestions.size());
            float cw = (x1 - x0) / n;
            for (int i = 0; i < n; i++) {
                Chip c = new Chip(); c.r.set(x0 + i * cw, top, x0 + (i + 1) * cw, bot);
                c.label = suggestions.get(i); c.action = A_SUGGEST; c.index = i; c.bold = i == suggestCenter; chips.add(c);
                pText.setTextSize(dp(c.bold ? 18 : 17)); pText.setTypeface(c.bold ? fontBold : font);
                pText.setColor(bs() ? (c.bold ? GREEN : 0xFFB6F5CF) : (c.bold ? cAccent : cText));
                glow(pText, c.bold);
                String s = ellipsize(c.label, c.r.width() - dp(8));
                Paint.FontMetrics fm = pText.getFontMetrics();
                cv.drawText(s, c.r.centerX(), c.r.centerY() - (fm.ascent + fm.descent) / 2, pText);
                pText.clearShadowLayer();
                if (i > 0) { pFill.setColor(cHint); pFill.setAlpha(90); cv.drawRect(c.r.left, top + dp(10), c.r.left + dp(1), bot - dp(10), pFill); pFill.setAlpha(255); }
            }
            return;
        }
        // cac bieu tuong cong cu
        if (offerLabel != null && !toolEdit) { drawOffer(cv, x0, x1, top, bot, ink); return; }
        boolean clip = clipPreview != null && updateLabel == null && !toolEdit;
        int[] acts = visibleTools(clip);
        float avail = x1 - x0;
        float bandL = x0, bandW = x1 - x0, xs = x0;
        boolean settled = stepPage(), page1 = !toolEdit && (pageX > 0.001f || toolPage == 1);
        int chip0 = chips.size();
        toolsShown = true; toolBandL = x0; toolBandR = x1;
        cv.save(); cv.clipRect(x0, 0, x1, toolbarH);
        cv.save(); cv.translate(-pageX * bandW, 0);
        if (clip) {
            Chip c = new Chip(); c.action = A_CLIPCHIP; c.label = clipPreview;
            c.r.set(x0, top + dp(5), x0 + avail * 0.42f, bot - dp(5)); chips.add(c);
            pStroke.setStrokeWidth(dp(1.2f)); pStroke.setColor(ink); pStroke.setAlpha(170);
            cv.drawRoundRect(c.r, dp(6), dp(6), pStroke); pStroke.setAlpha(255);
            pText.setTextSize(dp(12)); pText.setTypeface(font); pText.setColor(bs() ? 0xFFB6F5CF : cText);
            if (SkUi.marquee(cv, "📋 " + c.label.replace('\n', ' '), pText, c.r.left + dp(8), c.r.right - dp(8), c.r.centerY() + dp(4), d, true)) postInvalidateDelayed(16);
            x0 = c.r.right + dp(4); avail = x1 - x0;
        }
        float iw = avail / acts.length;
        for (int i = 0; i < acts.length; i++) {
            Chip c = new Chip(); c.action = acts[i]; c.r.set(x0 + i * iw, top, x0 + (i + 1) * iw, bot); chips.add(c);
            drawTool(cv, acts[i], c.r.centerX(), c.r.centerY(), Math.min(oh * 0.62f, iw * 0.78f), ink);
        }
        cv.restore();
        if (!(toolPage == 0 && settled)) while (chips.size() > chip0) chips.remove(chips.size() - 1);
        if (page1) {
            int[] t2 = trayTools();
            float w2 = bandW / Math.max(VISIBLE_TOOLS, t2.length);
            cv.save(); cv.translate((1 - pageX) * bandW, 0);
            for (int i = 0; i < t2.length; i++) {
                float cx = xs + w2 * (i + 0.5f);
                if (toolPage == 1 && settled) { Chip c = new Chip(); c.action = t2[i]; c.r.set(xs + w2 * i, top, xs + w2 * (i + 1), bot); chips.add(c); }
                drawTool(cv, t2[i], cx, (top + bot) / 2f, Math.min(oh * 0.62f, w2 * 0.78f), ink);
            }
            cv.restore();
        }
        cv.restore();
        drawPageDots(cv, (x0 + x1) / 2f, bot + dp(1), ink);
    }

    // ================= thanh dich nhanh =================
    private String trSrc, trLang, trStatus;
    /** src null = tat che do dich */
    // ---- goi y thong minh tren thanh goi y: emoji + anh dong hop voi tu vua go ----
    private String smartEmoji;
    private Bitmap smartGif;
    private boolean smartHasGif;
    public void setSmart(String emoji, boolean hasGif, Bitmap gif) {
        if (eq(emoji, smartEmoji) && hasGif == smartHasGif && gif == smartGif) return;
        smartEmoji = emoji; smartHasGif = hasGif; smartGif = gif; invalidate();
    }
    private static boolean eq(Object a, Object b) { return a == null ? b == null : a.equals(b); }
    private final RectF smartR = new RectF();
    private final Path smartClip = new Path();

    /** ve cac o goi y thong minh tu phai sang trai, tra ve mep phai moi cho cac goi y chu */
    private float drawSmart(Canvas cv, float x1, float top, float bot, int ink) {
        float h = bot - top, s = Math.min(h, dp(40)), cy = (top + bot) / 2;
        if (smartHasGif) {
            float l = x1 - s;
            Chip c = new Chip(); c.action = A_SMART_GIF; c.r.set(l, top, x1, bot); chips.add(c);
            smartR.set(l + dp(2), cy - s / 2 + dp(2), x1 - dp(2), cy + s / 2 - dp(2));
            float rr = dp(8);
            if (smartGif != null) {
                cv.save(); smartClip.reset(); smartClip.addRoundRect(smartR, rr, rr, Path.Direction.CW); cv.clipPath(smartClip);
                float bw = smartGif.getWidth(), bh = smartGif.getHeight(), sc = Math.max(smartR.width() / bw, smartR.height() / bh);
                float dw = bw * sc, dh = bh * sc;
                cv.drawBitmap(smartGif, null, tr(smartR.centerX() - dw / 2, smartR.centerY() - dh / 2, smartR.centerX() + dw / 2, smartR.centerY() + dh / 2), pBmp);
                cv.restore();
            } else { pFill.setColor(0x22FFFFFF); cv.drawRoundRect(smartR, rr, rr, pFill); }
            pStroke.setColor(Fx.alpha(ink, 0.85f)); pStroke.setStrokeWidth(dp(1.3f)); cv.drawRoundRect(smartR, rr, rr, pStroke);
            x1 = l - dp(4);
        }
        if (smartEmoji != null) {
            float l = x1 - s;
            Chip c = new Chip(); c.action = A_SMART_EMOJI; c.r.set(l, top, x1, bot); chips.add(c);
            Bitmap b = Emoji.img3d(getContext().getAssets(), smartEmoji, null);
            float es = s * 0.72f;
            if (b != null) cv.drawBitmap(b, null, tr(l + s / 2 - es / 2, cy - es / 2, l + s / 2 + es / 2, cy + es / 2), pBmp);
            else { pText.setTextSize(es * 0.8f); Paint.FontMetrics fm = pText.getFontMetrics(); pText.setColor(0xFFFFFFFF); cv.drawText(smartEmoji, l + s / 2, cy - (fm.ascent + fm.descent) / 2, pText); }
            x1 = l - dp(4);
        }
        if (smartEmoji != null || smartHasGif) { pFill.setColor(Fx.alpha(ink, 0.35f)); cv.drawRect(x1, top + dp(10), x1 + dp(1), bot - dp(10), pFill); x1 -= dp(4); }
        return x1;
    }

    /** thanh tim/gan tu khoa dung chung khung voi thanh dich: nhan tu do + chu goi y */
    private String trHint;
    public void setBarMode(String hint) { trHint = hint; }

    public void setTranslate(String src, String lang, String status) { trSrc = src; trLang = lang; if (status != null) trStatus = status; invalidate(); }

    private void drawTranslateBar(Canvas cv, float x0, float x1, float top, float bot, int ink) {
        float h = bot - top, rr = h / 2;
        Chip lang = new Chip(); lang.action = A_TR_LANG; lang.r.set(x0, top, x0 + Math.max(dp(86), h * 2.1f), bot); chips.add(lang);
        Chip close = new Chip(); close.action = A_TR_CLOSE; close.r.set(x1 - h, top, x1, bot); chips.add(close);
        pFill.setShader(new LinearGradient(lang.r.left, 0, lang.r.right, 0, 0xFF00E5FF, ink, Shader.TileMode.CLAMP));
        cv.drawRoundRect(lang.r, rr, rr, pFill); pFill.setShader(null);
        centerText(cv, trHint != null ? (trLang == null ? "" : trLang) : "→ " + (trLang == null ? "" : trLang) + " ⇆", lang.r.centerX(), lang.r.centerY(), dp(12.5f), fontBold, 0xFF06121A, false);
        RectF box = new RectF(lang.r.right + dp(6), top, close.r.left - dp(6), bot);
        pFill.setColor(0x22FFFFFF); cv.drawRoundRect(box, rr, rr, pFill);
        pStroke.setColor(Fx.alpha(ink, 0.7f)); pStroke.setStrokeWidth(dp(1.2f)); cv.drawRoundRect(box, rr, rr, pStroke);
        pText.setTypeface(fontLex); pText.setTextSize(dp(14)); pText.setTextAlign(Paint.Align.LEFT);
        String t = trSrc == null ? "" : trSrc;
        boolean empty = t.length() == 0;
        float maxW = box.width() - dp(24) - (trStatus != null && trStatus.length() > 0 ? pText.measureText(trStatus) * 0.8f + dp(6) : 0);
        String shown = t;
        while (shown.length() > 1 && pText.measureText(shown) > maxW) shown = shown.substring(1);
        if (!shown.equals(t)) shown = "…" + shown.substring(Math.min(1, shown.length()));
        Paint.FontMetrics fm = pText.getFontMetrics();
        float ty = box.centerY() - (fm.ascent + fm.descent) / 2;
        pText.setColor(empty ? 0x88FFFFFF : 0xFFF2FBFF);
        cv.drawText(empty ? (trHint != null ? trHint : "Gõ để dịch (tự nhận ngôn ngữ)…") : shown, box.left + dp(12), ty, pText);
        if (!empty && (SystemClock.uptimeMillis() / 500) % 2 == 0) {
            float cx = box.left + dp(12) + pText.measureText(shown) + dp(1);
            pStroke.setColor(ink); pStroke.setStrokeWidth(dp(1.6f)); cv.drawLine(cx, box.centerY() - dp(9), cx, box.centerY() + dp(9), pStroke);
        }
        postInvalidateDelayed(500);
        if (trStatus != null && trStatus.length() > 0) {
            pText.setTextSize(dp(11)); pText.setTextAlign(Paint.Align.RIGHT); pText.setColor(trStatus.startsWith("⚠") ? 0xFFFF8A8A : 0xAAFFFFFF);
            cv.drawText(trStatus, box.right - dp(10), ty, pText);
        }
        pText.setTextAlign(Paint.Align.CENTER);
        centerText(cv, "✕", close.r.centerX(), close.r.centerY(), dp(15), fontBold, 0xDDFFFFFF, false);
    }

    // ================= go vuot =================
    private Ptr gesturePtr;
    private ArrayList<float[]> fadeTrail;
    private long trailFade;
    private final Path trailPath = new Path();

    private boolean swipeKey(Key k) {
        return prefs.swipe && mode == M_LETTERS && !k.func && k.code >= 'a' && k.code <= 'z' && !toolEdit && !adjustMode;
    }

    private void addTrail(Ptr p, float x, float y) {
        float[] l = p.trail.get(p.trail.size() - 1);
        if (Math.abs(l[0] - x) + Math.abs(l[1] - y) > dp(2)) { p.trail.add(new float[]{x, y}); invalidate(); }
    }

    float[][] keyCenters() {
        float[][] c = new float[26][];
        for (Key k : keys) if (k.code >= 'a' && k.code <= 'z' && !k.func) c[k.code - 'a'] = new float[]{k.r.centerX(), k.r.centerY()};
        return c;
    }

    private float avgKeyW() {
        float s = 0; int n = 0;
        for (Key k : keys) if (k.code >= 'a' && k.code <= 'z' && !k.func) { s += k.r.width(); n++; }
        return n == 0 ? dp(32) : s / n * 1.08f;
    }

    /** ve vet vuot phat sang, nhon dan ve phia duoi */
    private boolean drawTrail(Canvas cv, long now) {
        List<float[]> t; float a;
        if (gesturePtr != null && ptrs.indexOfValue(gesturePtr) < 0) gesturePtr = null;   // ngon tay da mat ma khong nhan UP
        if (gesturePtr != null) { t = gesturePtr.trail; a = 1; }
        else if (fadeTrail != null && now - trailFade < 260) { t = fadeTrail; a = 1 - (now - trailFade) / 260f; }
        else { fadeTrail = null; return false; }
        if (!prefs.swipeTrail || t.size() < 2) return true;
        int n = t.size(), start = Math.max(0, n - 60);
        int col = sk() || bs() ? 0xFF3CFF8E : cAccent;
        pFx.setStyle(Paint.Style.STROKE); pFx.setStrokeCap(Paint.Cap.ROUND); pFx.setStrokeJoin(Paint.Join.ROUND);
        for (int i = start + 1; i < n; i++) {
            float u = (i - start) / (float) (n - start);
            float[] p0 = t.get(i - 1), p1 = t.get(i);
            pFx.setStrokeWidth(dp(1.5f) + dp(6.5f) * u);
            pFx.setColor(Fx.alpha(col, a * (0.15f + 0.45f * u)));
            cv.drawLine(p0[0], p0[1], p1[0], p1[1], pFx);
        }
        for (int i = start + 1; i < n; i++) {
            float u = (i - start) / (float) (n - start);
            float[] p0 = t.get(i - 1), p1 = t.get(i);
            pFx.setStrokeWidth(dp(0.8f) + dp(2.2f) * u);
            pFx.setColor(Fx.alpha(0xFFFFFFFF, a * u * 0.9f));
            cv.drawLine(p0[0], p0[1], p1[0], p1[1], pFx);
        }
        pFx.setStyle(Paint.Style.FILL);
        return true;
    }

    // ================= sap xep cong cu (nhan giu & keo) =================
    private boolean toolEdit, toolDragging;
    private int dragAct;
    private float dragX, dragY;
    private final List<Chip> tray = new ArrayList<Chip>();
    private final RectF toolDone = new RectF(), toolReset = new RectF();
    private String offerLabel;

    /** loi moi them anh vua chep vao nhan dan (null = an) */
    public void setOffer(String label) { offerLabel = label; invalidate(); }

    static boolean isTool(int a) { for (int t : ALL_TOOLS) if (t == a) return true; return false; }

    int[] toolOrder() {
        int[] r = new int[ALL_TOOLS.length];
        String[] ps = prefs.tools == null ? new String[0] : prefs.tools.split(",");
        int n = 0;
        try {
            int[] raw = new int[ps.length]; int m = 0;
            for (String q : ps) { if (q.trim().length() == 0) continue; raw[m++] = Integer.parseInt(q.trim()); }
            // ban cu co nut Emoji rieng (nay gop vao nhan dan): lay muc cuoi danh sach dien vao cho trong de cac o khac khong bi lech
            int ei = indexOf(raw, m, A_EMOJI);
            if (ei >= 0) { raw[ei] = raw[m - 1]; m--; if (ei == m) { /* chinh la muc cuoi */ } }
            for (int k2 = 0; k2 < m; k2++) { int a = raw[k2]; if (isTool(a) && indexOf(r, n, a) < 0 && n < r.length) r[n++] = a; }
        } catch (Throwable t) { n = 0; }
        // ban cu (v1.5) chua co o ?123 / #+=: chen vao dung cho 6, 7 de khong mat phim so
        for (int k = 0; k < 3; k++) {
            int a = k == 0 ? A_KNUM : k == 1 ? A_KSYM : A_KLANG;
            if (n > 0 && indexOf(r, n, a) < 0) { int at = Math.min(SLOT_KEYS + k, n); System.arraycopy(r, at, r, at + 1, n - at); r[at] = a; n++; }
        }
        // cong cu Giong noi (moi): dat len thanh o vi tri 3, day muc cuoi thanh xuong khay
        if (n > 0 && indexOf(r, n, A_VOICE) < 0) {
            int last = Math.min(SLOT_KEYS - 1, n - 1);
            int moved = r[last];
            for (int q = last; q > 2; q--) r[q] = r[q - 1];
            r[Math.min(2, last)] = A_VOICE;
            if (last < n) { r[n++] = moved; }
        }
        for (int a : ALL_TOOLS) if (indexOf(r, n, a) < 0) r[n++] = a;   // cong cu moi / chuoi hong -> bo sung cuoi
        return r;
    }
    private static int indexOf(int[] a, int n, int v) { for (int i = 0; i < n; i++) if (a[i] == v) return i; return -1; }

    private int[] visibleTools(boolean clip) {
        int[] o = toolOrder();
        List<Integer> v = new ArrayList<Integer>();
        for (int i = 0; i < VISIBLE_TOOLS; i++) if (!(clip && o[i] == A_CLIP)) v.add(o[i]);
        if (clip) while (v.size() > VISIBLE_TOOLS - 2) v.remove(v.size() - 1);
        if (updateLabel != null && !toolEdit) { v.add(0, A_UPDATE); v.remove(v.size() - 1); }
        int[] r = new int[v.size()];
        for (int i = 0; i < r.length; i++) r[i] = v.get(i);
        return r;
    }

    private void saveOrder(int[] o) {
        StringBuilder b = new StringBuilder();
        for (int a : o) { if (b.length() > 0) b.append(','); b.append(a); }
        prefs.tools = b.toString();
        try { Prefs.sp(getContext()).edit().putString("tools", prefs.tools).apply(); } catch (Throwable ignored) { }
    }

    /** doi cho hai cong cu (tren thanh <-> thanh, thanh <-> khay) */
    private void swapTools(int a, int b) {
        if (a == b || !isTool(a) || !isTool(b)) return;
        int[] o = toolOrder();
        int i = indexOf(o, o.length, a), j = indexOf(o, o.length, b);
        if (i < 0 || j < 0) return;
        o[i] = b; o[j] = a;
        saveOrder(o);
    }

    // ---- thanh cong cu nhieu trang (vuot trai / phai) ----
    private int toolPage;
    private float pageX;
    private boolean toolsShown;
    private float toolBandL, toolBandR;

    int[] trayTools() {
        int[] o = toolOrder();
        int[] r = new int[Math.max(0, o.length - TRAY_START)];
        System.arraycopy(o, TRAY_START, r, 0, r.length);
        return r;
    }

    /** truot muot ve trang dang chon; true khi da dung yen */
    private boolean stepPage() {
        if (toolEdit) { toolPage = 0; pageX = 0; return true; }
        float target = toolPage;
        if (Math.abs(pageX - target) < 0.01f) { pageX = target; return true; }
        pageX += (target - pageX) * 0.28f;
        postInvalidateOnAnimation();
        return false;
    }

    private void drawPageDots(Canvas cv, float cx, float y, int col) {
        if (trayTools().length == 0 || toolEdit) return;
        for (int i = 0; i < 2; i++) {
            float x = cx + (i - 0.5f) * dp(9);
            float act = 1 - Math.abs(pageX - i);
            pFill.setColor(Fx.alpha(col, 0.3f + 0.7f * act));
            cv.drawCircle(x, y, dp(1.6f + 0.9f * act), pFill);
        }
    }

    private void runTool(int a) {
        if (a == A_KNUM) { setMode(M_NUM); return; }
        if (a == A_KSYM) { setMode(M_SYM1); return; }
        if (a == A_KLANG) { if (listener != null) listener.onSpecial(K_LANG); return; }
        if (listener != null) listener.onChip(a, 0);
    }

    /** vi tri x dang hien cua bieu tuong (truot muot khi doi cho) */
    private final android.util.SparseArray<float[]> animX = new android.util.SparseArray<float[]>();
    private float ax(int a, float target) {
        float[] v = animX.get(a);
        if (v == null || !toolEdit) { animX.put(a, new float[]{target}); return target; }
        float nx = v[0] + (target - v[0]) * 0.32f;
        if (Math.abs(target - nx) < 0.6f) nx = target; else postInvalidateOnAnimation();
        v[0] = nx;
        return nx;
    }

    /** dang keo tren thanh: tu dong doi cho ngay khi luot qua */
    private void liveReorder(float x, float y) {
        if (y > toolbarH + dp(6)) return;
        int[] o = toolOrder();
        int pi = indexOf(o, o.length, dragAct);
        if (pi < 0 || pi >= SLOT_KEYS) return;   // chi doi song trong thanh; tu khay/phim duoi thi doi khi tha
        Chip t = null;
        for (Chip c : chips) if (isTool(c.action) && x >= c.r.left && x < c.r.right) t = c;
        if (t == null || t.action == dragAct) return;
        int ti = indexOf(o, o.length, t.action);
        if (ti < 0 || ti >= SLOT_KEYS) return;
        int v = o[pi];
        if (pi < ti) for (int i = pi; i < ti; i++) o[i] = o[i + 1]; else for (int i = pi; i > ti; i--) o[i] = o[i - 1];
        o[ti] = v;
        saveOrder(o);
        if (listener != null) listener.onFeedback(0);
        invalidate();
    }

    /** xoa trang thai cham dang do (vet vuot, phim dang nhan) khi ban phim an di */
    public void resetTouch() {
        for (int i = 0; i < ptrs.size(); i++) { Ptr p = ptrs.valueAt(i); if (p.key != null) unpress(p.key); }
        ptrs.clear(); closeAlts();
        gesturePtr = null; fadeTrail = null;
        invalidate();
    }

    public void exitToolEdit() { if (toolEdit) { toolEdit = false; toolDragging = false; rebuild(); } }

    private final class ToolLong implements Runnable {
        final Ptr p; ToolLong(Ptr p) { this.p = p; }
        public void run() {
            if (p.chip == null || ptrs.indexOfValue(p) < 0) return;
            if (mode != M_LETTERS) setMode(M_LETTERS);
            toolEdit = true; toolDragging = true; dragAct = p.chip.action;
            dragX = p.chip.r.centerX(); dragY = p.chip.r.centerY();
            ptrs.clear();
            if (listener != null) listener.onFeedback(2);
            invalidate();
        }
    }

    private void drawTool(Canvas cv, int a, float cx, float cy, float s, int ink) {
        if (toolEdit && toolDragging && a == dragAct) {   // cho trong dang cho tha
            pStroke.setColor(Fx.alpha(ink, 0.45f)); pStroke.setStrokeWidth(dp(1.4f));
            pStroke.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(4), dp(3)}, 0));
            cv.drawRoundRect(tr(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2), dp(6), dp(6), pStroke);
            pStroke.setPathEffect(null);
            return;
        }
        if (toolEdit) { // rung nhe bao hieu dang sua
            cx = ax(a, cx);
            float w = (float) Math.sin(SystemClock.uptimeMillis() / 55.0 + cx) * 4f;
            cv.save(); cv.rotate(w, cx, cy);
            drawIcon(cv, a, cx, cy, s, ink);
            cv.restore();
            postInvalidateOnAnimation();
            return;
        }
        drawIcon(cv, a, cx, cy, s, a == A_FLOAT && prefs.floating ? (sk() ? 0xFFFFD23C : cAccent) : ink);
    }

    private float slotRowTop(int H) {
        float t = H;
        for (Key k : keys) if (k.slot >= 0) t = Math.min(t, k.r.top);
        return t;
    }

    private void drawToolEdit(Canvas cv, int W, int H) {
        int ink = sk() || bs() ? GREEN : cAccent;
        float top = toolbarH + dp(2), bottom = slotRowTop(H) - dp(4);
        pFill.setColor(0xEB0A0C10); cv.drawRect(0, top, W, bottom, pFill);
        pStroke.setColor(Fx.alpha(ink, 0.6f)); pStroke.setStrokeWidth(dp(1)); cv.drawLine(0, top, W, top, pStroke);
        float avail = bottom - top;
        pText.setTypeface(fontLex); pText.setTextSize(dp(12.5f)); pText.setColor(0xFFE6ECF2);
        cv.drawText("Giữ & kéo để đổi chỗ · thả vào trang 2 hoặc ô ?123 / #+= / VI-EN", W / 2f, top + dp(20), pText);
        // khay
        int[] o = toolOrder();
        tray.clear();
        int n = o.length - TRAY_START;
        float sz = Math.max(dp(34), Math.min(dp(50), avail - dp(96))), gap = dp(14), tw = n * sz + (n - 1) * gap, tx = (W - tw) / 2f, ty = top + dp(32);
        for (int i = 0; i < n; i++) {
            Chip c = new Chip(); c.action = o[TRAY_START + i]; c.r.set(tx + i * (sz + gap), ty, tx + i * (sz + gap) + sz, ty + sz); tray.add(c);
            boolean hover = toolDragging && c.r.contains(dragX, dragY);
            pFill.setColor(hover ? Fx.alpha(ink, 0.25f) : 0x22FFFFFF); cv.drawRoundRect(c.r, dp(14), dp(14), pFill);
            pStroke.setColor(Fx.alpha(ink, hover ? 1f : 0.5f)); pStroke.setStrokeWidth(dp(1.2f)); cv.drawRoundRect(c.r, dp(14), dp(14), pStroke);
            drawTool(cv, c.action, c.r.centerX(), c.r.centerY(), sz * 0.6f, ink);
        }
        pText.setTextSize(dp(10.5f)); pText.setColor(0x99FFFFFF);
        pText.setTextAlign(Paint.Align.RIGHT); cv.drawText("TRANG 2", tx - dp(10), ty + sz / 2 + dp(4), pText); pText.setTextAlign(Paint.Align.CENTER);
        // nut Mac dinh / Xong
        float bw = dp(112), bh = dp(34), by = Math.min(bottom - bh - dp(8), ty + sz + dp(12));
        toolReset.set(W / 2f - bw - dp(8), by, W / 2f - dp(8), by + bh);
        toolDone.set(W / 2f + dp(8), by, W / 2f + bw + dp(8), by + bh);
        pFill.setColor(0x26FFFFFF); cv.drawRoundRect(toolReset, bh / 2, bh / 2, pFill);
        pFill.setColor(ink); cv.drawRoundRect(toolDone, bh / 2, bh / 2, pFill);
        centerText(cv, "Mặc định", toolReset.centerX(), toolReset.centerY(), dp(13), fontLex, 0xFFFFFFFF, false);
        centerText(cv, "Xong", toolDone.centerX(), toolDone.centerY(), dp(13), fontBold, 0xFF0B0D10, false);
        // o phim ?123 / #+= co the thay: khung net dut nhap nhay
        pStroke.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(5), dp(4)}, (SystemClock.uptimeMillis() / 30) % 18));
        for (Key k : keys) if (k.slot >= 0) {
            boolean hover = toolDragging && k.r.contains(dragX, dragY);
            if (toolDragging && o[k.slot] == dragAct) { pFill.setColor(0xF00A0C10); cv.drawRoundRect(k.r, dp(8), dp(8), pFill); }
            else if (hover) { pFill.setColor(Fx.alpha(ink, 0.3f)); cv.drawRoundRect(k.r, dp(8), dp(8), pFill); }
            pStroke.setColor(Fx.alpha(ink, hover ? 1 : 0.8f)); pStroke.setStrokeWidth(dp(1.6f));
            cv.drawRoundRect(tr(k.r.left - dp(2), k.r.top - dp(2), k.r.right + dp(2), k.r.bottom + dp(2)), dp(9), dp(9), pStroke);
        }
        pStroke.setPathEffect(null);
        postInvalidateOnAnimation();
        if (toolDragging) {
            float s2 = dp(46);
            pFill.setColor(Fx.alpha(ink, 0.22f)); cv.drawCircle(dragX, dragY, s2 * 0.75f, pFill);
            drawIcon(cv, dragAct, dragX, dragY, s2, ink);
        }
    }

    private Chip toolTarget(float x, float y) {
        if (y < toolbarH + dp(10)) {
            Chip best = null; float bd = Float.MAX_VALUE;
            for (Chip c : chips) if (isTool(c.action)) { float dd = Math.abs(c.r.centerX() - x); if (dd < bd && dd < c.r.width()) { bd = dd; best = c; } }
            return best;
        }
        for (Chip c : tray) if (new RectF(c.r.left - dp(10), c.r.top - dp(10), c.r.right + dp(10), c.r.bottom + dp(10)).contains(x, y)) return c;
        int[] o = toolOrder();
        for (Key k : keys) if (k.slot >= 0 && k.r.contains(x, y)) { Chip c = new Chip(); c.action = o[k.slot]; c.r.set(k.r); return c; }
        return null;
    }

    private boolean toolEditTouch(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                if (toolDone.contains(x, y)) { exitToolEdit(); if (listener != null) listener.onFeedback(0); return true; }
                if (toolReset.contains(x, y)) { saveOrder(ALL_TOOLS.clone()); if (listener != null) listener.onFeedback(0); invalidate(); return true; }
                Chip c = toolTarget(x, y);
                if (c != null) {
                    toolDragging = true; dragAct = c.action; dragX = x; dragY = y;
                    if (listener != null) listener.onFeedback(0);
                } else if (y < toolbarH && x > W0() * 0.85f) exitToolEdit();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (toolDragging) { dragX = x; dragY = y; liveReorder(x, y); invalidate(); }
                return true;
            case MotionEvent.ACTION_UP: {
                if (toolDragging) {
                    Chip t = toolTarget(x, y);
                    if (t != null && t.action != dragAct) { swapTools(dragAct, t.action); if (listener != null) listener.onFeedback(2); }
                }
                toolDragging = false; rebuild();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: toolDragging = false; invalidate(); return true;
        }
        return true;
    }
    private int W0() { return getWidth(); }

    /** thanh moi: "Anh dong vua chep - them vao nhan dan?" [Them] [x] */
    private void drawOffer(Canvas cv, float x0, float x1, float top, float bot, int ink) {
        float h = bot - top, pad = dp(4);
        RectF bar = new RectF(x0, top + pad, x1, bot - pad);
        float rr = bar.height() / 2;
        pFill.setShader(new LinearGradient(bar.left, 0, bar.right, 0, new int[]{0x3300E5FF, Fx.alpha(ink, 0.25f)}, null, Shader.TileMode.CLAMP));
        cv.drawRoundRect(bar, rr, rr, pFill); pFill.setShader(null);
        pStroke.setColor(Fx.alpha(ink, 0.8f)); pStroke.setStrokeWidth(dp(1.2f)); cv.drawRoundRect(bar, rr, rr, pStroke);
        float bw = Math.min(dp(64), bar.width() * 0.22f), cw = bar.height();
        Chip no = new Chip(); no.action = A_OFFER_NO; no.r.set(bar.right - cw, bar.top, bar.right, bar.bottom); chips.add(no);
        Chip add = new Chip(); add.action = A_OFFER_ADD; add.r.set(no.r.left - bw - dp(4), bar.top + dp(3), no.r.left - dp(4), bar.bottom - dp(3)); chips.add(add);
        pFill.setColor(ink); cv.drawRoundRect(add.r, add.r.height() / 2, add.r.height() / 2, pFill);
        centerText(cv, "＋ Thêm", add.r.centerX(), add.r.centerY(), dp(12.5f), fontBold, 0xFF0B0D10, false);
        centerText(cv, "✕", no.r.centerX(), no.r.centerY(), dp(14), fontBold, 0xCCFFFFFF, false);
        // bieu tuong anh + chu
        float icx = bar.left + rr, icy = bar.centerY();
        drawIcon(cv, A_STICKER, icx + dp(2), icy, bar.height() * 0.62f, ink);
        pText.setTypeface(fontLex); pText.setTextSize(dp(12)); pText.setColor(0xFFE8F6FF);
        float tl = icx + rr * 0.9f, tr = add.r.left - dp(6);
        Paint.FontMetrics fm = pText.getFontMetrics();
        if (SkUi.marquee(cv, offerLabel, pText, tl, tr, icy - (fm.ascent + fm.descent) / 2, d, false)) postInvalidateDelayed(16);
        Chip whole = new Chip(); whole.action = A_OFFER_ADD; whole.r.set(bar.left, bar.top, add.r.left, bar.bottom); chips.add(whole);
    }

    private void drawIcon(Canvas cv, int act, float cx, float cy, float s, int ink) {
        RectF box = new RectF(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2);
        pStroke.setColor(ink); pStroke.setStrokeWidth(dp(1.8f)); pStroke.setStrokeJoin(Paint.Join.ROUND); pStroke.setStrokeCap(Paint.Cap.ROUND);
        glow(pStroke, true);
        if (act == A_KNUM || act == A_KSYM || act == A_KLANG) {
            pStroke.clearShadowLayer();
            String t = act == A_KNUM ? "?123" : act == A_KSYM ? "#+=" : (prefs.vietnamese ? "VI" : "EN");
            centerText(cv, t, cx, cy, s * (act == A_KNUM ? 0.34f : 0.42f), fontTech, ink, true);
            return;
        }
        float u = s / 8f;   // bo khung bao ngoai: chi con bieu tuong, phong to cho can
        switch (act) {
            case A_CLIP:
                cv.drawRect(cx - 2.6f * u, cy - 2.4f * u, cx + 2.6f * u, cy + 3.2f * u, pStroke);
                cv.drawLine(cx - 1.2f * u, cy - 3.2f * u, cx + 1.2f * u, cy - 3.2f * u, pStroke);
                cv.drawLine(cx - 1.4f * u, cy, cx + 1.4f * u, cy, pStroke); cv.drawLine(cx - 1.4f * u, cy + 1.6f * u, cx + 1.4f * u, cy + 1.6f * u, pStroke);
                break;
            case A_EMOJI:
                cv.drawCircle(cx, cy, 3f * u, pStroke);
                cv.drawArc(tr(cx - 1.7f * u, cy - 0.8f * u, cx + 1.7f * u, cy + 1.9f * u), 20, 140, false, pStroke);
                cv.drawPoint(cx - 1.1f * u, cy - 1f * u, pStroke); cv.drawPoint(cx + 1.1f * u, cy - 1f * u, pStroke);
                break;
            case A_LEFT:
                cv.drawLine(cx + 1f * u, cy - 2.4f * u, cx - 1.4f * u, cy, pStroke); cv.drawLine(cx - 1.4f * u, cy, cx + 1f * u, cy + 2.4f * u, pStroke);
                break;
            case A_RIGHT:
                cv.drawLine(cx - 1f * u, cy - 2.4f * u, cx + 1.4f * u, cy, pStroke); cv.drawLine(cx + 1.4f * u, cy, cx - 1f * u, cy + 2.4f * u, pStroke);
                break;
            case A_SETTINGS:
                cv.drawCircle(cx, cy, 1.4f * u, pStroke);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    cv.drawLine(cx + (float) Math.cos(a) * 2.2f * u, cy + (float) Math.sin(a) * 2.2f * u, cx + (float) Math.cos(a) * 3.1f * u, cy + (float) Math.sin(a) * 3.1f * u, pStroke);
                }
                break;
            case A_FLOAT: // hai cua so chong nhau
                cv.drawRoundRect(tr(cx - 3f * u, cy - 1f * u, cx + 1.2f * u, cy + 2.8f * u), u * 0.6f, u * 0.6f, pStroke);
                cv.drawRoundRect(tr(cx - 1.2f * u, cy - 2.8f * u, cx + 3f * u, cy + 0.6f * u), u * 0.6f, u * 0.6f, pStroke);
                cv.drawLine(cx - 0.6f * u, cy - 1.9f * u, cx + 2.4f * u, cy - 1.9f * u, pStroke);
                break;
            case A_STICKER: { // nhan dan goc gap + mat cuoi
                Path pa = new Path();
                pa.moveTo(cx - 3f * u, cy - 3f * u); pa.lineTo(cx + 3f * u, cy - 3f * u); pa.lineTo(cx + 3f * u, cy + 0.8f * u);
                pa.lineTo(cx + 0.8f * u, cy + 3f * u); pa.lineTo(cx - 3f * u, cy + 3f * u); pa.close();
                cv.drawPath(pa, pStroke);
                cv.drawLine(cx + 3f * u, cy + 0.8f * u, cx + 0.8f * u, cy + 0.8f * u, pStroke); cv.drawLine(cx + 0.8f * u, cy + 0.8f * u, cx + 0.8f * u, cy + 3f * u, pStroke);
                cv.drawPoint(cx - 1.3f * u, cy - 1f * u, pStroke); cv.drawPoint(cx + 0.9f * u, cy - 1f * u, pStroke);
                cv.drawArc(tr(cx - 1.8f * u, cy - 0.8f * u, cx + 0.6f * u, cy + 1.4f * u), 30, 120, false, pStroke);
                break;
            }
            case A_TRANSLATE: { // "A" va "文" chong cheo
                pStroke.clearShadowLayer();
                centerText(cv, "文", cx - 1.2f * u, cy - 0.9f * u, s * 0.42f, fontBold, ink, true);
                centerText(cv, "A", cx + 1.8f * u, cy + 1.6f * u, s * 0.38f, fontTech, ink, true);
                break;
            }
            case A_ONEHAND: { // dien thoai + mui ten sang ben
                cv.drawRoundRect(tr(cx - 1.2f * u, cy - 3.6f * u, cx + 2.8f * u, cy + 3.6f * u), 0.8f * u, 0.8f * u, pStroke);
                cv.drawLine(cx + 0.2f * u, cy + 1.6f * u, cx + 2.8f * u, cy + 1.6f * u, pStroke);
                cv.drawLine(cx - 3.6f * u, cy, cx - 1.8f * u, cy, pStroke);
                cv.drawLine(cx - 3.6f * u, cy, cx - 2.6f * u, cy - 1f * u, pStroke); cv.drawLine(cx - 3.6f * u, cy, cx - 2.6f * u, cy + 1f * u, pStroke);
                break;
            }
            case A_VOICE: { // micro: than vien chu nhat bo goc, khe sang, gia do chu U, chan de
                cv.drawRoundRect(tr(cx - 1.5f * u, cy - 4.2f * u, cx + 1.5f * u, cy + 1.2f * u), 0.7f * u, 0.7f * u, pStroke);
                cv.drawLine(cx + 0.4f * u, cy - 0.6f * u, cx + 0.4f * u, cy + 0.2f * u, pStroke);
                cv.drawLine(cx - 2.8f * u, cy - 0.8f * u, cx - 2.8f * u, cy + 2.6f * u, pStroke);
                cv.drawLine(cx - 2.8f * u, cy + 2.6f * u, cx + 2.8f * u, cy + 2.6f * u, pStroke);
                cv.drawLine(cx + 2.8f * u, cy + 2.6f * u, cx + 2.8f * u, cy - 0.8f * u, pStroke);
                cv.drawLine(cx - 2.8f * u, cy + 4f * u, cx + 2.8f * u, cy + 4f * u, pStroke);
                break;
            }
            case A_ADJUST:
                cv.drawLine(cx, cy - 3f * u, cx, cy + 3f * u, pStroke);
                cv.drawLine(cx - 1.4f * u, cy - 1.6f * u, cx, cy - 3f * u, pStroke); cv.drawLine(cx + 1.4f * u, cy - 1.6f * u, cx, cy - 3f * u, pStroke);
                cv.drawLine(cx - 1.4f * u, cy + 1.6f * u, cx, cy + 3f * u, pStroke); cv.drawLine(cx + 1.4f * u, cy + 1.6f * u, cx, cy + 3f * u, pStroke);
                break;
            case A_UPDATE: {
                pStroke.clearShadowLayer();
                pFill.setColor(AMBER); cv.drawRoundRect(tr(cx - s * 0.75f, cy - s * 0.38f, cx + s * 0.75f, cy + s * 0.38f), dp(6), dp(6), pFill);
                centerText(cv, "⬆ " + updateLabel, cx, cy, dp(10), fontBold, 0xFF0B0D10, false);
                break;
            }
        }
        pStroke.clearShadowLayer(); pStroke.setStrokeCap(Paint.Cap.BUTT);
    }

    private String ellipsize(String s, float w) {
        s = s.replace('\n', ' ');
        if (pText.measureText(s) <= w) return s;
        while (s.length() > 1 && pText.measureText(s + "…") > w) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    // ---------- hieu ung nhan ----------
    private void addFx(Key kk, float x, float y) {
        if (!prefs.glow) return;
        boolean letter = !kk.func && kk.emojiIndex < 0 && kk.code > 0 && Character.isLetter((char) kk.code);
        int fxi = letter ? prefs.fxLetter : prefs.fxFunc;   // 0 tia dien, 1 vong sang, 2-6 sam set..glitch, 7 sakuga, 8 tat
        if (fxi == Prefs.FX_OFF) return;
        PressFx e = new PressFx(); e.t0 = SystemClock.uptimeMillis(); e.seed = rnd.nextLong();
        e.letter = fxi == 0;
        e.kind = Prefs.fxKind(fxi);
        e.x = kk.r.centerX(); e.y = kk.r.centerY();
        e.sc = (letter ? prefs.fxSizeL : prefs.fxSizeF) / 100f;
        if (fxi == 7) { sakuga.keyHit(e.x, e.y, Math.min(kk.r.height(), dp(64)) * e.sc); if (kk.code == K_SPACE || kk.code == K_ENTER) sakuga.word(kk.code == K_ENTER ? "don" : "pon", e.x, e.y - kk.r.height(), 60, -0.14f, 0.8f, Sakuga.FILL, Sakuga.INK); invalidate(); return; }
        e.kh = Math.min(kk.r.height(), dp(64));
        if (kk.code == K_SPACE) e.kh = kk.r.height() * 1.05f;
        if (fx.size() > 6) fx.remove(0);
        fx.add(e);
    }

    private boolean drawFx(Canvas cv, long now) {
        boolean any = false;
        for (int i = fx.size() - 1; i >= 0; i--) {
            PressFx e = fx.get(i);
            boolean sc = e.sc != 1;
            if (sc) { cv.save(); cv.scale(e.sc, e.sc, e.x, e.y); }   // keo chinh kich thuoc hieu ung: phong deu quanh phim
            boolean live = e.kind >= 4 ? fxe.draw(cv, e.kind, e.x, e.y, e.kh, now - e.t0, e.seed) : fxr.press(cv, e.x, e.y, e.kh, now - e.t0, e.letter, e.seed);
            if (sc) cv.restore();
            if (!live) fx.remove(i); else any = true;
        }
        if (sakuga.draw(cv)) any = true;
        return any;
    }

    private void drawPreview(Canvas cv) {
        Key kk = previewKey;
        if (kk == null || !prefs.preview || altItems != null || !kk.down) return;
        float w = kk.r.width() * 1.3f, hgt = dp(58);
        float left = Math.max(dp(2), Math.min(getWidth() - w - dp(2), kk.r.centerX() - w / 2));
        float top = Math.max(0, kk.r.top - hgt - dp(4));
        RectF b = new RectF(left, top, left + w, top + hgt);
        if (bs()) {
            Path p = chamfer(b, dp(8));
            pFill.setColor(0xFF6A727C); cv.drawPath(p, pFill);
            pFill.setColor(cBubble); cv.drawPath(chamfer(new RectF(b.left + dp(2), b.top + dp(2), b.right - dp(2), b.bottom - dp(2)), dp(7)), pFill);
        } else {
            pFill.setColor(cBubble); cv.drawRoundRect(b, dp(10), dp(10), pFill);
            pStroke.setStrokeWidth(dp(1.5f)); pStroke.setColor(cAccent); cv.drawRoundRect(b, dp(10), dp(10), pStroke);
        }
        String l = kk.label;
        if (mode == M_LETTERS && kk.code > 0 && Character.isLetter((char) kk.code) && shift > 0) l = l.toUpperCase();
        centerText(cv, l, b.centerX(), b.centerY(), dp(30), font, ink(), true);
    }

    private void drawAlts(Canvas cv) {
        if (altItems == null) return;
        if (bs()) {
            pFill.setColor(0xFF6A727C); cv.drawPath(chamfer(altRect, dp(8)), pFill);
            pFill.setColor(cBubble); cv.drawPath(chamfer(new RectF(altRect.left + dp(2), altRect.top + dp(2), altRect.right - dp(2), altRect.bottom - dp(2)), dp(7)), pFill);
        } else {
            pFill.setColor(cBubble); cv.drawRoundRect(altRect, dp(10), dp(10), pFill);
            pStroke.setStrokeWidth(dp(1.5f)); pStroke.setColor(cAccent); cv.drawRoundRect(altRect, dp(10), dp(10), pStroke);
        }
        for (int i = 0; i < altItems.length; i++) {
            RectF c = new RectF(altRect.left + i * altCellW, altRect.top, altRect.left + (i + 1) * altCellW, altRect.bottom);
            if (i == altSel) { pFill.setColor(cAccent); cv.drawRoundRect(tr(c.left + dp(4), c.top + dp(4), c.right - dp(4), c.bottom - dp(4)), dp(6), dp(6), pFill); }
            String s = altItems[i];
            if (shift > 0 && mode == M_LETTERS) s = s.toUpperCase();
            boolean emoji = s.length() > 0 && Character.isSurrogate(s.charAt(0)) || s.equals("⚙");
            centerText(cv, s, c.centerX(), c.centerY(), dp(22), emoji ? Typeface.DEFAULT : font, i == altSel ? 0xFF0B0D10 : (bs() ? cAccent : cText), false);
        }
    }

    static int blend(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    // ================= cham =================
    private Key keyAt(float x, float y) {
        Key best = null; float bd = Float.MAX_VALUE;
        for (Key kk : keys) {
            if (kk.r.contains(x, y)) return kk;
            float dx = Math.max(0, Math.max(kk.r.left - x, x - kk.r.right)), dy = Math.max(0, Math.max(kk.r.top - y, y - kk.r.bottom));
            float dd = dx * dx + dy * dy;
            if (dd < bd) { bd = dd; best = kk; }
        }
        return bd < dp(12) * dp(12) ? best : null;
    }

    private Chip chipAt(float x, float y) {
        for (Chip c : chips) if (x >= c.r.left && x <= c.r.right && y <= toolbarH + dp(4)) return c;
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (introStart >= 0) { if (act == MotionEvent.ACTION_DOWN) stopIntro(); return true; }
        if (floating && (barDragging || (act == MotionEvent.ACTION_DOWN && e.getY() < floatBarH))) {
            if (act == MotionEvent.ACTION_DOWN) {
                long now = SystemClock.uptimeMillis();
                if (now - lastBarTap < 300 && listener != null) { lastBarTap = 0; listener.onLayoutChange(L_FLOAT, 0, 0); return true; }
                lastBarTap = now; barDragging = true; dragLastX = e.getRawX(); dragLastY = e.getRawY(); invalidate();
            } else if (act == MotionEvent.ACTION_MOVE) {
                float dx = e.getRawX() - dragLastX, dy = e.getRawY() - dragLastY;
                dragLastX = e.getRawX(); dragLastY = e.getRawY();
                if (listener != null) listener.onLayoutChange(L_DRAG, dx, dy);
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { barDragging = false; invalidate(); }
            return true;
        }
        if (adjustMode) return adjustTouch(e);
        if (floatBarH > 0) e.offsetLocation(0, -floatBarH);
        if (toolEdit) return toolEditTouch(e);
        if (botEdit) return botEditTouch(e);
        int idx = e.getActionIndex();
        lastTouch = SystemClock.uptimeMillis();
        switch (act) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (act == MotionEvent.ACTION_POINTER_DOWN && altItems == null) {
                    for (int i = ptrs.size() - 1; i >= 0; i--) {
                        Ptr o = ptrs.valueAt(i);
                        if (o.key != null && !o.cursorMode && !o.longFired && o.key.code != K_DEL && o.key.code != K_SHIFT) { release(o, o.cx); ptrs.removeAt(i); }
                    }
                }
                down(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) move(e.getPointerId(i), e.getX(i), e.getY(i));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int id = e.getPointerId(idx);
                Ptr p = ptrs.get(id);
                if (p != null) { release(p, e.getX(idx)); ptrs.remove(id); }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                // vi du: vuot vao mep man hinh (cu chi Quay lai cua he thong) -> he thong huy cham
                for (int i = 0; i < ptrs.size(); i++) { Ptr p = ptrs.valueAt(i); if (p.key != null) unpress(p.key); }
                ptrs.clear(); closeAlts();
                gesturePtr = null; fadeTrail = null;
                break;
        }
        invalidate();
        return true;
    }

    private void down(int id, float x, float y) {
        Ptr p = new Ptr(); p.x0 = x; p.y0 = y; p.cx = x; p.t0 = SystemClock.uptimeMillis(); p.sx = x; p.sy = y;
        ptrs.put(id, p);
        if (y < toolbarH && mode != M_EMOJI) {
            p.toolbar = true; p.chip = chipAt(x, y);
            if (p.chip != null && listener != null) listener.onFeedback(0);
            if (p.chip != null && isTool(p.chip.action)) h.postDelayed(new ToolLong(p), 450);
            return;
        }
        Key kk = keyAt(x, y);
        if (kk == null) return;
        kk = adaptKey(kk, x, y);
        if (kk.code == K_DEL) tm.deleted(SystemClock.uptimeMillis());
        press(p, kk, x, y);
        if (swipeKey(kk)) p.trail.add(new float[]{x, y});
        if (kk.code == K_DEL) {
            if (listener != null) listener.onSpecial(K_DEL);
            h.postDelayed(new Repeat(p), 400);
        } else {
            h.postDelayed(new LongPress(p, kk), kk.code == K_SPACE ? 500 : 330);
        }
        if ((kk.bottom || (kk.free && freeSkin())) && mode == M_LETTERS && !floating) h.postDelayed(new BotHold(p, kk), 3000);
    }

    /** giu yen 1 phim hang duoi 3 giay -> vao che do chinh hang duoi */
    private final class BotHold implements Runnable {
        final Ptr p; final Key kk;
        BotHold(Ptr p, Key kk) { this.p = p; this.kk = kk; }
        public void run() {
            if (ptrs.indexOfValue(p) < 0 || p.key != kk || p.cursorMode || p.gesture || p.moved > dp(14)) return;
            if (altItems != null && altPtr == p) { if (altSel != 0) return; closeAlts(); }
            unpress(kk); p.key = null; p.longFired = true; p.pickArm = false;
            enterBotEdit();
        }
    }

    private void press(Ptr p, Key kk, float x, float y) {
        p.key = kk; kk.down = true; kk.downAt = SystemClock.uptimeMillis(); kk.tx = x; kk.ty = y;
        if (!kk.func && kk.code != K_SPACE && kk.emojiIndex < 0) previewKey = kk;
        addFx(kk, x, y);
        if (listener != null) listener.onFeedback(kk.code);
    }

    private void unpress(Key kk) { if (kk == null) return; kk.down = false; kk.upAt = SystemClock.uptimeMillis(); if (previewKey == kk) previewKey = null; }

    private final class Repeat implements Runnable {
        final Ptr p; int n;
        Repeat(Ptr p) { this.p = p; }
        public void run() {
            if (ptrs.indexOfValue(p) < 0 || p.delSwipe || p.key == null || p.key.code != K_DEL) return;
            if (listener != null) listener.onSpecial(K_DEL);
            n++;
            h.postDelayed(this, n > 20 ? 30 : 60);
        }
    }

    private final class LongPress implements Runnable {
        final Ptr p; final Key kk;
        LongPress(Ptr p, Key kk) { this.p = p; this.kk = kk; }
        public void run() {
            if (ptrs.indexOfValue(p) < 0 || p.key != kk || p.cursorMode) return;
            if (kk.code == K_SHIFT) { shift = 2; p.longFired = true; invalidate(); return; }
            // giu space: chon ban phim khi tha tay (giu tiep toi 3 giay = chinh hang duoi)
            if (kk.code == K_SPACE && kk.bottom && mode == M_LETTERS) { p.longFired = true; p.pickArm = true; if (listener != null) listener.onFeedback(-100); return; }
            if (kk.code == K_SPACE || kk.code == K_LANG) { p.longFired = true; unpress(kk); if (listener != null) listener.onSpecial(K_PICKER); return; }
            if (kk.alts != null && kk.alts.length > 0) { p.longFired = true; openAlts(p, kk); }
        }
    }

    private void openAlts(Ptr p, Key kk) {
        altItems = kk.alts; altSel = 0; altPtr = p;
        altCellW = Math.max(Math.min(kk.r.width(), dp(44)), dp(36));
        float w = altCellW * altItems.length, hgt = dp(54);
        float left = kk.r.centerX() - altCellW / 2;
        if (left + w > getWidth() - dp(2)) left = getWidth() - dp(2) - w;
        if (left < dp(2)) left = dp(2);
        float top = Math.max(0, kk.r.top - hgt - dp(4));
        altRect.set(left, top, left + w, top + hgt);
        if (listener != null) listener.onFeedback(-100);
        invalidate();
    }

    private void closeAlts() { altItems = null; altPtr = null; }

    private void move(int id, float x, float y) {
        Ptr p = ptrs.get(id);
        if (p == null) return;
        if (p.toolbar) {
            float dx = x - p.x0;
            if (!toolEdit && toolsShown && !p.paged && p.x0 >= toolBandL && p.x0 <= toolBandR && Math.abs(dx) > dp(32) && Math.abs(dx) > Math.abs(y - p.y0) * 1.4f && trayTools().length > 0) {
                int np = dx < 0 ? 1 : 0;
                p.paged = true; p.chip = null;
                if (np != toolPage) { toolPage = np; if (listener != null) listener.onFeedback(0); invalidate(); }
                return;
            }
            if (p.chip != null && Math.hypot(x - p.x0, y - p.y0) > dp(16)) p.chip = null;
            return;
        }
        p.cx = x;
        p.moved = Math.max(p.moved, (float) Math.hypot(x - p.sx, y - p.sy));
        if (altItems != null && altPtr == p) {
            int s = (int) Math.floor((x - altRect.left) / altCellW);
            s = Math.max(0, Math.min(altItems.length - 1, s));
            if (s != altSel) { altSel = s; invalidate(); }
            return;
        }
        Key kk = p.key;
        // ---- go vuot: bat dau khi keo du xa tu mot phim chu ----
        if (p.gesture) { addTrail(p, x, y); return; }
        if (kk != null && swipeKey(kk) && !p.longFired && !p.trail.isEmpty()) {
            p.trail.add(new float[]{x, y});
            if (Math.hypot(x - p.x0, y - p.y0) > Math.max(kk.r.width() * 0.85f, dp(24)) && gesturePtr == null) {
                p.gesture = true; p.longFired = true; unpress(kk); p.key = null; gesturePtr = p;
                trailFade = 0; invalidate();
                return;
            }
        }
        if (mode == M_EMOJI && kk != null && kk.emojiIndex >= 0) return;
        if (kk != null && kk.code == K_SPACE) {
            float dx = x - p.x0;
            if (!p.cursorMode && Math.abs(dx) > dp(14)) { p.cursorMode = true; p.x0 = x; p.pickArm = false; }
            if (p.cursorMode) {
                float step = dp(9);
                while (x - p.x0 > step) { p.x0 += step; if (listener != null) listener.onCursor(1); }
                while (p.x0 - x > step) { p.x0 -= step; if (listener != null) listener.onCursor(-1); }
            }
            return;
        }
        if (kk != null && kk.code == K_DEL) { if (x - p.x0 < -dp(40)) p.delSwipe = true; return; }
        if (p.longFired) return;
        Key nk = keyAt(x, y);
        if (nk != kk && nk != null && nk.code != K_DEL && nk.code != K_SPACE && nk.emojiIndex < 0 && nk.tab < 0) {
            unpress(kk); press(p, nk, x, y);
            h.postDelayed(new LongPress(p, nk), 330);
        }
    }

    private void release(Ptr p, float upX) {
        if (p.toolbar) {
            Chip c = p.chip;
            if (c != null && listener != null) {
                if (c.action == A_TOOLS) { toolsForced = true; invalidate(); }
                else if (c.action == A_KNUM || c.action == A_KSYM || c.action == A_KLANG) runTool(c.action);
                else listener.onChip(c.action, c.index);
            }
            return;
        }
        if (p.gesture) {
            gesturePtr = null;
            fadeTrail = new ArrayList<float[]>(p.trail); trailFade = SystemClock.uptimeMillis();
            if (listener != null && p.trail.size() > 2) listener.onGesture(new ArrayList<float[]>(p.trail), keyCenters(), avgKeyW());
            invalidate();
            return;
        }
        Key kk = p.key;
        if (kk == null) return;
        unpress(kk);
        if (p.pickArm) { if (listener != null) listener.onSpecial(K_PICKER); return; }
        if (altItems != null && altPtr == p) {
            String s = altItems[altSel];
            closeAlts();
            if (kk.code == ',' && s.equals("😊")) { if (listener != null) listener.onChip(A_EMOJI, 0); return; }
            if (kk.code == ',' && s.equals("⚙")) { if (listener != null) listener.onSpecial(K_SETTINGS); return; }
            if (listener != null) {
                if (s.length() == 1) listener.onChar(shift > 0 && mode == M_LETTERS ? Character.toUpperCase(s.charAt(0)) : s.charAt(0));
                else listener.onText(shift > 0 && mode == M_LETTERS ? s.toUpperCase() : s);
            }
            afterCharShift();
            return;
        }
        if (p.longFired || p.cursorMode) return;
        if (kk.code == K_DEL) { if (p.delSwipe && listener != null) listener.onDeleteWord(); return; }
        if (mode == M_EMOJI && kk.emojiIndex >= 0) {
            float dx = upX - p.x0;
            if (Math.abs(dx) > dp(50)) { emojiPage = (emojiPage + (dx < 0 ? 1 : emojiPages - 1)) % emojiPages; rebuild(); return; }
            if (listener != null) listener.onText(kk.label);
            return;
        }
        if (kk.tab >= 0) { emojiTab = kk.tab; emojiPage = 0; rebuild(); return; }
        if (mode == M_LETTERS && TouchModel.idx(kk.code) >= 0 && kk.r.width() > 0) {   // hoc do lech cham
            long now = SystemClock.uptimeMillis();
            tm.tap(kk.code, (kk.tx - kk.r.centerX()) / kk.r.width(), (kk.ty - kk.r.centerY()) / kk.r.height(), now);
            if (tm.needSave()) try { tm.save(Prefs.sp(getContext())); } catch (Throwable ignored) { }
        }
        fire(kk);
    }

    // ================= vung cham thich ung =================
    final TouchModel tm = new TouchModel();
    private boolean tmLoaded;

    /** goi moi lan hien ban phim: doc cai dat + du lieu da hoc */
    public void loadTouchModel() {
        try {
            android.content.SharedPreferences sp = Prefs.sp(getContext());
            tm.enabled = sp.getBoolean("touch_adapt", true);
            if (!tmLoaded) { tm.decode(sp.getString("touch_model", null)); tmLoaded = true; }
        } catch (Throwable ignored) { }
    }

    public void saveTouchModel() { try { tm.commitIfDue(SystemClock.uptimeMillis(), true); tm.save(Prefs.sp(getContext())); } catch (Throwable ignored) { } }

    public void resetTouchModel() { tm.reset(); saveTouchModel(); }

    /** chon phim chu theo "tam that" da hoc (thay vi o vuong cung): phim gan nhat theo khoang cach chuan hoa */
    private Key adaptKey(Key kk, float x, float y) {
        if (!tm.enabled || mode != M_LETTERS || TouchModel.idx(kk.code) < 0 || adjustMode || botEdit) return kk;
        Key best = kk; float bs = score(kk, x, y);
        for (Key o : keys) {
            if (o == kk || TouchModel.idx(o.code) < 0) continue;
            if (Math.abs(o.r.centerX() - x) > o.r.width() * 1.6f || Math.abs(o.r.centerY() - y) > o.r.height() * 1.4f) continue;
            float s = score(o, x, y);
            if (s < bs * 0.85f) { bs = s; best = o; }   // co do tre de khong nhay qua lai o ranh gioi
        }
        return best;
    }

    private float score(Key o, float x, float y) {
        float w = o.r.width(), h = o.r.height();
        float cx = o.r.centerX() + tm.offX(o.code) * w, cy = o.r.centerY() + tm.offY(o.code) * h;
        float dx = (x - cx) / (w * 0.5f), dy = (y - cy) / (h * 0.5f);
        return dx * dx + dy * dy * 0.8f;
    }

    private void fire(Key kk) {
        long now = SystemClock.uptimeMillis();
        switch (kk.code) {
            case K_SHIFT:
                if (shift == 2) shift = 0;
                else if (shift == 1 && now - lastShiftTap < 350) shift = 2;
                else shift = shift == 1 ? 0 : 1;
                lastShiftTap = now; invalidate(); return;
            case K_SYM: setMode(M_SYM1); return;
            case K_SYM2: setMode(M_SYM2); return;
            case K_NUM: setMode(M_NUM); return;
            case K_ABC: setMode(M_LETTERS); return;
            case K_EMOJI: if (listener != null) listener.onChip(A_EMOJI, 0); return;
            case K_LANG: case K_ENTER: if (listener != null) listener.onSpecial(kk.code); return;
            case K_TOOL: runTool(kk.tool); return;
            case K_SPACE: if (listener != null) listener.onChar(' '); return;
        }
        if (kk.code > 0 && listener != null) {
            char c = (char) kk.code;
            if (mode == M_LETTERS && shift > 0) c = Character.toUpperCase(c);
            listener.onChar(c);
            afterCharShift();
        }
    }

    private void afterCharShift() { if (shift == 1) { shift = 0; invalidate(); } }

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); h.removeCallbacksAndMessages(null); }
}
