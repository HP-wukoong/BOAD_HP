package vn.hp.bskey;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dich vu ban phim: soan tu (Telex/VNI hoac tieng Anh) bang composing text,
 * goi y + tu sua loi + doan tu tiep theo kieu Gboard, hoc tu nguoi dung, emoji, clipboard, cap nhat.
 */
public class BsIME extends InputMethodService implements KeyboardView.Listener, StickerPanel.Listener, VoicePanel.Listener, OneHandBar.Listener {
    private OneHandBar ohBar;
    /** ket qua tu VoiceActivity (hop thoai he thong) / da cap quyen micro */
    static volatile String pendingVoice;
    static volatile boolean voiceReady;
    private VoicePanel voice;
    private boolean voiceFirst = true;
    private KeyboardView kv;
    private StickerPanel stickers;
    private EchoBar echo;
    private long clipReturnAt;
    private final android.os.Handler echoH = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable echoR = new Runnable() { public void run() { refreshEcho(); } };
    private long stickerReturnAt;
    private Host host;
    private Prefs p = new Prefs();
    private final VnEngine eng = new VnEngine();
    private UserDict ud;

    // tu dang soan
    private String word = "";
    private final StringBuilder raw = new StringBuilder();
    private boolean rawValid = true;
    private boolean noCorrectThisWord;
    private String ctxPrev = "";

    // goi y dang hien: gia tri that tuong ung voi tung o
    private final List<String> sugValues = new ArrayList<String>();
    private boolean showingPredictions;

    // trang thai truong nhap
    private boolean fieldVN = true, fieldAutoCap = true, fieldCompose = true, fieldSuggest = true, fieldLearn = true;
    /** fieldUrl: o dia chi (thanh dia chi Chrome...): van go Viet de tim kiem, nhung tu dang URL giu nguyen
     *  direct: che do tuong thich — khong dung chu gach chan (composing), xoa/chen truc tiep (o TYPE_NULL, app loi) */
    private boolean fieldUrl, fieldNull, direct, wordNoVn;
    private String shown = "";

    // hoan tac tu sua
    private String acOrig, acFixed, acPrev = "";

    private long lastSpaceAt;
    private boolean pickedSuggestion;
    private Vibrator vib;
    private AudioManager am;
    private ClipboardManager cm;
    private long clipChangedAt;
    private boolean offerDismissed;
    private Updater.Info pendingUpdate;
    private final ClipboardManager.OnPrimaryClipChangedListener clipL = new ClipboardManager.OnPrimaryClipChangedListener() {
        public void onPrimaryClipChanged() {
            try { ClipData cd = cm.getPrimaryClip(); if (cd != null && cd.getDescription() != null && "Nhãn dán".equals(String.valueOf(cd.getDescription().getLabel()))) return; } catch (Throwable ignored) { }
            clipChangedAt = SystemClock.uptimeMillis(); offerDismissed = false; captureClip(); refreshClip();
            if (stickers != null && stickers.getVisibility() == View.VISIBLE) stickers.reload();
        }
    };

    /** doi thiet lap trong Cai dat -> ap dung ngay cho ban phim dang mo (cung tien trinh) */
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener prefL = new android.content.SharedPreferences.OnSharedPreferenceChangeListener() {
        public void onSharedPreferenceChanged(android.content.SharedPreferences s, String key) {
            if (key == null || key.equals("fx") || key.equals("fy") || key.equals("hpct") || key.equals("tools") || key.equals("recent") || key.startsWith("kbar_")) return;
            p = Prefs.load(BsIME.this);
            eng.method = p.method; eng.modernTone = p.modernTone; eng.checkSpelling = p.spell;
            // thiet lap khong lien quan giao dien: khong ve lai ban phim (tranh giat khi go trong Cai dat)
            if (key.startsWith("sc_") || key.startsWith("card_") || key.startsWith("clip_") || key.startsWith("v") && !key.equals("vi") && !key.startsWith("vib") || key.equals("introsec") || key.equals("learn") || key.equals("fxsl") || key.equals("fxsf")
                || key.equals("suggest") || key.equals("autocorrect") || key.equals("addtones") || key.equals("predict") || key.equals("autoupdate")) { if (kv != null) kv.setPrefsQuiet(p); return; }
            if (kv != null) { kv.setPrefs(p); if (key.equals("floating") || key.equals("height") || key.equals("theme") || key.equals("numrow") || key.equals("onehand") || key.equals("landfit") || key.equals("echo") || key.startsWith("bg_")) applyLayout(); }
            updateLangLabel(false);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        ErrLog.init(this);
        try { Prefs.sp(this).registerOnSharedPreferenceChangeListener(prefL); } catch (Throwable ignored) { }
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        try { if (cm != null) cm.addPrimaryClipChangedListener(clipL); } catch (Throwable ignored) { }
        p = Prefs.load(this);
        ud = UserDict.get(this);
        Lexicon.loadAsync(this, p.modernTone);
        Stats.ping(this);
        ErrLog.flush(this);
    }

    @Override public void onDestroy() {
        try { Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(prefL); } catch (Throwable ignored) { }
        try { if (cm != null) cm.removePrimaryClipChangedListener(clipL); } catch (Throwable ignored) { }
        if (ud != null) ud.saveIfDirty();
        super.onDestroy();
    }

    @Override public View onCreateInputView() {
        kv = new KeyboardView(this);
        kv.setListener(this);
        p = Prefs.load(this);
        kv.setPrefs(p);
        host = new Host(this);
        host.addView(kv, new android.widget.FrameLayout.LayoutParams(-1, -2));
        stickers = new StickerPanel(this);
        stickers.setListener(this);
        stickers.setVisibility(View.GONE);
        host.addView(stickers, new android.widget.FrameLayout.LayoutParams(-1, -1));
        voice = new VoicePanel(this);
        voice.setListener(this);
        voice.setVisibility(View.GONE);
        host.addView(voice, new android.widget.FrameLayout.LayoutParams(-1, -1));
        ohBar = new OneHandBar(this);
        ohBar.setListener(this);
        ohBar.setVisibility(View.GONE);
        host.addView(ohBar, new android.widget.FrameLayout.LayoutParams(-1, -1));
        host.side = ohBar;
        echo = new EchoBar(this);
        echo.setVisibility(View.GONE);
        host.addView(echo, new android.widget.FrameLayout.LayoutParams(-1, -2));
        host.echo = echo;
        edgeToEdge();
        applyLayout();
        return host;
    }

    /** Ap dung che do neo / noi va chieu cao */
    private void applyLayout() {
        if (kv == null || host == null) return;
        host.floating = p.floating;
        host.fx = p.floatX; host.fy = p.floatY; host.widthPct = p.floatWidthPct;
        kv.setFloating(p.floating);
        kv.setHeightPct(p.heightPct);
        host.oneHand = p.floating ? 0 : p.oneHand;
        if (echo != null) {
            boolean ev = wantEcho(getCurrentInputEditorInfo());
            echo.setVisibility(ev ? View.VISIBLE : View.GONE);
            echo.setAccent(Prefs.ACCENTS[Math.max(0, Math.min(Prefs.ACCENTS.length - 1, p.accent))]);
            if (ev) scheduleEcho();
        }
        syncHostWidth();
        if (ohBar != null) { ohBar.setVisibility(host.oneHand != 0 ? View.VISIBLE : View.GONE); ohBar.setAccent(Prefs.ACCENTS[Math.max(0, Math.min(Prefs.ACCENTS.length - 1, p.accent))]); }
        host.requestLayout();
    }

    /** cua so ban phim tran vien: phu ca vung tai tho/camera khi xoay ngang, thanh dieu huong cung mau ban phim */
    private void edgeToEdge() {
        try {
            android.view.Window w = getWindow() == null ? null : getWindow().getWindow();
            if (w == null) return;
            if (Build.VERSION.SDK_INT >= 28) {
                android.view.WindowManager.LayoutParams lp = w.getAttributes();
                int want = Build.VERSION.SDK_INT >= 30 ? 3 /* ALWAYS */ : 1 /* SHORT_EDGES */;
                if (lp.layoutInDisplayCutoutMode != want) { lp.layoutInDisplayCutoutMode = want; w.setAttributes(lp); }
            }
            int c = p != null && p.theme == 3 ? 0xFFE3E6EA : 0xFF0B0D10;
            if (w.getNavigationBarColor() != c) w.setNavigationBarColor(c);
            if (Build.VERSION.SDK_INT >= 28) w.setNavigationBarDividerColor(c);
            if (Build.VERSION.SDK_INT >= 26) {
                View dv = w.getDecorView(); int f = dv.getSystemUiVisibility();
                f = p != null && p.theme == 3 ? f | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : f & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                dv.setSystemUiVisibility(f);
            }
            if (host != null) host.padColor = c;
            if (!outsideHooked) {   // cham ra ngoai ban phim (cuon / bam vung trong) -> tu an, nhu Gboard
                outsideHooked = true;
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH);
                w.getDecorView().setOnTouchListener(new View.OnTouchListener() { public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getAction() == android.view.MotionEvent.ACTION_OUTSIDE) onOutsideTouch();
                    return false;
                }});
            }
        } catch (Throwable ignored) { }
    }

    // ===== tu an ban phim khi cham ra ngoai =====
    private boolean outsideHooked; private long outsideAt;
    private final Runnable hideR = new Runnable() { public void run() {
        if (outsideAt == 0) return;
        outsideAt = 0;
        if (isInputViewShown() && !(p != null && p.floating)) { autoHidAt = SystemClock.uptimeMillis(); EditorInfo ei = getCurrentInputEditorInfo(); autoHidPkg = ei == null ? null : ei.packageName; requestHideSelf(0); }
    }};
    private long autoHidAt; private String autoHidPkg;
    /** cham ngoai: cho 0,4 giay — neu app bao doi con tro / doi o nhap / gui tin (o bi xoa) thi la thao tac co chu dich -> giu ban phim */
    private void onOutsideTouch() {
        if (!Prefs.sp(this).getBoolean("outside_hide", false)) return;
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei != null && ("," + Prefs.sp(this).getString("outside_block", "") + ",").contains("," + ei.packageName + ",")) return;   // app nay tu bat lai ban phim -> khong tu an
        outsideAt = SystemClock.uptimeMillis();
        echoH.removeCallbacks(hideR); echoH.postDelayed(hideR, 450);
    }
    private void cancelOutsideHide() { if (outsideAt != 0) { outsideAt = 0; echoH.removeCallbacks(hideR); } }

    // cham vao CHINH o nhap (ke ca cho con tro dang dung) -> khong ha ban phim
    @Override public void onUpdateEditorToolType(int toolType) { super.onUpdateEditorToolType(toolType); cancelOutsideHide(); }
    @SuppressWarnings("deprecation")
    @Override public void onViewClicked(boolean focusChanged) { super.onViewClicked(focusChanged); cancelOutsideHide(); }
    @Override public void onUpdateCursorAnchorInfo(android.view.inputmethod.CursorAnchorInfo info) { super.onUpdateCursorAnchorInfo(info); cancelOutsideHide(); }

    // ===== o xem chu dang nhap =====
    /** hien khi: Luon / Tu dong (man ngang hoac game) — game & app toan man hinh thuong khong day khung nhap len */
    private boolean wantEcho(EditorInfo info) {
        if (p.floating || p.echoMode == 2 || info == null || info.inputType == 0) return false;
        if (p.echoMode == 1) return true;
        if (getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) return true;
        return isGame(info.packageName);
    }
    private String gameCachePkg; private boolean gameCacheVal;
    private boolean isGame(String pkg) {
        if (pkg == null) return false;
        if (pkg.equals(gameCachePkg)) return gameCacheVal;
        boolean g = false;
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            g = (ai.flags & android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0 || (Build.VERSION.SDK_INT >= 26 && ai.category == android.content.pm.ApplicationInfo.CATEGORY_GAME);
        } catch (Throwable ignored) { }
        gameCachePkg = pkg; gameCacheVal = g;
        return g;
    }
    private void scheduleEcho() { if (echo != null && echo.getVisibility() == View.VISIBLE) { echoH.removeCallbacks(echoR); echoH.postDelayed(echoR, 35); } }
    private void refreshEcho() {
        if (echo == null || echo.getVisibility() != View.VISIBLE) return;
        InputConnection ic = getCurrentInputConnection();
        CharSequence b = null, a = null;
        try { if (ic != null) { b = ic.getTextBeforeCursor(400, 0); a = ic.getTextAfterCursor(160, 0); } } catch (Throwable ignored) { }
        if (b == null && a == null) b = shown;   // o nhap khong cho doc: hien tu dang go
        EditorInfo ei = getCurrentInputEditorInfo();
        int v = ei == null ? 0 : ei.inputType & InputType.TYPE_MASK_VARIATION, cls = ei == null ? 0 : ei.inputType & InputType.TYPE_MASK_CLASS;
        boolean pw = (cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) || (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        echo.set(b, a, ei == null ? null : ei.hintText, pw);
    }

    /** AKUMA man ngang "giu ti le": thu hep ban phim, hai ben la nen mo cua anh */
    private void syncHostWidth() {
        if (host == null || kv == null) return;
        host.maxKw = host.floating ? 0 : kv.landFitWidth();
        host.setSideBg(host.maxKw > 0 ? kv.skinBoard() : null);
        host.requestLayout();
    }

    @Override public void onComputeInsets(InputMethodService.Insets out) {
        super.onComputeInsets(out);
        if (host == null || kv == null || !p.floating || !host.isShown()) return;
        int[] hl = new int[2], kl = new int[2];
        host.getLocationInWindow(hl); kv.getLocationInWindow(kl);
        int bottom = hl[1] + host.getHeight();
        out.contentTopInsets = bottom;   // ung dung khong bi day len khi ban phim noi
        out.visibleTopInsets = bottom;
        out.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
        out.touchableRegion.set(kl[0], kl[1], kl[0] + kv.getWidth(), kl[1] + kv.getHeight());
    }

    @Override public void onWindowShown() {
        super.onWindowShown();
        if (kv != null) kv.playIntro();
    }

    @Override public void onLayoutChange(int what, float a, float b) {
        if (kv == null) return;
        switch (what) {
            case KeyboardView.L_HEIGHT:
                p.heightPct = (int) a; kv.setHeightPct(p.heightPct); syncHostWidth();
                Prefs.sp(this).edit().putInt("hpct", p.heightPct).apply();
                break;
            case KeyboardView.L_FLOAT:
                p.floating = !p.floating;
                Prefs.sp(this).edit().putBoolean("floating", p.floating).apply();
                applyLayout();
                break;
            case KeyboardView.L_RESET:
                p.heightPct = 100; p.floatX = -1; p.floatY = -1;
                Prefs.sp(this).edit().putInt("hpct", 100).putInt("fx", -1).putInt("fy", -1).apply();
                applyLayout();
                break;
            case KeyboardView.L_DRAG:
                if (host != null && p.floating) {
                    host.fx += (int) a; host.fy += (int) b;
                    host.requestLayout();
                    p.floatX = host.fx; p.floatY = host.fy;
                    Prefs.sp(this).edit().putInt("fx", host.fx).putInt("fy", host.fy).apply();
                }
                break;
            case KeyboardView.L_DONE:
                break;
        }
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    // ===== che do chan doan go =====
    private boolean traceOn; private InputConnection trBase; private Trace.IC trWrap;
    @Override public InputConnection getCurrentInputConnection() {
        InputConnection b = super.getCurrentInputConnection();
        if (!traceOn || b == null) return b;
        if (b != trBase) { trBase = b; trWrap = new Trace.IC(b); }
        return trWrap;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        if (kv != null) { kv.loadTouchModel(); if (kv.isBotEdit()) kv.cancelBotEdit(); kv.setKeyFont(KeyFonts.current(this)); }
        Emoji.use3d = Prefs.sp(this).getBoolean("emoji_3d", true);
        super.onStartInputView(info, restarting);
        cancelOutsideHide();
        // vua tu an ma app bat lai ngay (app dieu khien tu xa, game...) -> ghi nho, khong tu an o app nay nua (chong an/hien lien tuc)
        if (autoHidAt != 0 && SystemClock.uptimeMillis() - autoHidAt < 1500 && info.packageName != null && info.packageName.equals(autoHidPkg)) {
            android.content.SharedPreferences s = Prefs.sp(this); String b = s.getString("outside_block", "");
            if (!("," + b + ",").contains("," + info.packageName + ",")) s.edit().putString("outside_block", b.length() == 0 ? info.packageName : b + "," + info.packageName).apply();
        }
        autoHidAt = 0;
        // theo doi con tro cua o nhap: cham vao o nhap thuong lam app cap nhat vi tri con tro -> biet la cham trong vung nhap
        try { InputConnection icc = super.getCurrentInputConnection(); if (icc != null && Prefs.sp(this).getBoolean("outside_hide", false)) icc.requestCursorUpdates(InputConnection.CURSOR_UPDATE_MONITOR); } catch (Throwable ignored) { }
        traceOn = Trace.on(this);
        if (traceOn) { Trace.app = info.packageName; Trace.add("START " + info.packageName + " restarting=" + restarting + " inputType=0x" + Integer.toHexString(info.inputType) + " imeOpt=0x" + Integer.toHexString(info.imeOptions) + " sel=" + info.initialSelStart + "," + info.initialSelEnd + " word=" + Trace.q(word) + " shown=" + Trace.q(shown)); }
        p = Prefs.load(this);
        eng.method = p.method; eng.modernTone = p.modernTone; eng.checkSpelling = p.spell;
        Lexicon.loadAsync(this, p.modernTone);
        // app khoi dong lai o nhap giua chung (React Native, Flutter lam moi lan doi chu): giu tu dang go neu chu van con nguyen
        String keepW = null, keepShown = shown;
        if (restarting && word.length() > 0) {
            InputConnection icr = getCurrentInputConnection();
            String target = direct ? shown : word;
            CharSequence b = null, a = null;
            try { if (icr != null) { b = icr.getTextBeforeCursor(target.length() + 1, 0); a = icr.getTextAfterCursor(1, 0); } } catch (Throwable ignored) { }
            if (b != null && b.toString().endsWith(target) && (b.length() == target.length() || !VnEngine.isWordChar(b.charAt(0)))
                && (a == null || a.length() == 0 || !VnEngine.isWordChar(a.charAt(0))) && info.initialSelStart == info.initialSelEnd) {
                keepW = word;
                if (!direct && info.initialSelStart >= word.length()) icr.setComposingRegion(info.initialSelStart - word.length(), info.initialSelStart);
            }
        }
        String keepRaw = raw.toString(); boolean keepRV = rawValid, keepNC = noCorrectThisWord, keepNV = wordNoVn;
        resetWord(); acOrig = null; sugValues.clear(); showingPredictions = false;
        if (kv == null) return;
        kv.setPrefs(p);
        edgeToEdge();
        applyLayout();
        scheduleEcho();
        kv.setRecent(p.recentEmoji.length() == 0 ? new String[0] : p.recentEmoji.split(" "));
        // restarting = ung dung khoi dong lai o nhap (nhieu app chat/WebView lam vay moi khi chen chu):
        // KHONG dong bang giong noi / nhan dan, neu khong se tat micro ngay khi vua chen chu.
        if (clipReturnAt != 0 && !getPackageName().equals(info.packageName) && SystemClock.uptimeMillis() - clipReturnAt < 300000) { clipReturnAt = 0; openPanel(StickerPanel.TAB_CLIP); }
        else if (stickerReturnAt != 0 && SystemClock.uptimeMillis() - stickerReturnAt < 120000) openPanel(stickerReturnTab);
        else if (!restarting) closeStickers();
        stickerReturnAt = 0;
        if (!restarting) { closeVoice(); closeTranslate(); }
        else if (voice != null && voice.getVisibility() == View.VISIBLE) {
            // chu tam thoi da bi o nhap chot lai khi khoi dong lai -> xoa de ban chot khong bi lap
            InputConnection ic1 = getCurrentInputConnection();
            if (ic1 != null && voiceShown.length() > 0) {
                CharSequence tb = null;
                try { tb = ic1.getTextBeforeCursor(voiceShown.length(), 0); } catch (Throwable ignored) { }
                if (tb != null && tb.toString().equals(voiceShown)) ic1.deleteSurroundingText(voiceShown.length(), 0);
            }
            voiceShown = ""; voiceFirst = true;
        }
        String pv = pendingVoice; pendingVoice = null;
        if (pv != null) { onVoiceFinal(pv); InputConnection ic0 = getCurrentInputConnection(); if (ic0 != null) ic0.finishComposingText(); }
        if (voiceReady) { voiceReady = false; openVoice(); }
        int t = info.inputType, cls = t & InputType.TYPE_MASK_CLASS, v = t & InputType.TYPE_MASK_VARIATION;
        fieldVN = true; fieldAutoCap = true; fieldCompose = true; fieldSuggest = true; fieldLearn = true;
        // TYPE_NULL that (terminal, game): chi nhan phim. Mot so app (Shopee...) khai bao lop 0 kem co khac nhung van la o van ban day du
        fieldUrl = false; fieldNull = EditPlan.fieldNull(t, info.initialSelStart); shown = ""; wordNoVn = false;
        if (keepW != null) { word = keepW; shown = keepShown; raw.append(keepRaw); rawValid = keepRV; noCorrectThisWord = keepNC; wordNoVn = keepNV; }
        int startMode = KeyboardView.M_LETTERS;
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME) {
            fieldVN = false; fieldCompose = false; fieldSuggest = false; fieldLearn = false; startMode = KeyboardView.M_NUM;
        } else if (cls == InputType.TYPE_CLASS_TEXT) {
            boolean pass = v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
            boolean mail = v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
            fieldUrl = v == InputType.TYPE_TEXT_VARIATION_URI;
            if (pass || mail) { fieldVN = false; fieldAutoCap = false; fieldCompose = false; fieldSuggest = false; }
            // thanh dia chi / o tim kiem dang URI (Chrome, Edge, Firefox...): VAN go tieng Viet duoc
            if (fieldUrl) { fieldAutoCap = false; fieldSuggest = false; }
            if (pass) fieldLearn = false;
            if ((t & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) fieldSuggest = false;
        } else if (cls == 0) { fieldSuggest = false; }
        if (Build.VERSION.SDK_INT >= 26 && (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) fieldLearn = false;
        direct = fieldNull || Prefs.sp(this).getBoolean("compat", false) || compatApp(info.packageName);
        if (!restarting) { desyncs = 0; vLogged = 0; }
        if (keepW != null && direct && keepShown.length() == 0) shown = word;
        if (!restarting || kv.getMode() == KeyboardView.M_EMOJI) kv.setMode(startMode);
        if (!restarting) kv.exitToolEdit();
        kv.setShift(0);
        setupEnter(info);
        updateLangLabel(false);
        refreshClip();
        updateToolbar();
        updateShift();
        checkUpdate();
    }

    @Override public void onFinishInputView(boolean finishing) {
        if (kv != null) { kv.saveTouchModel(); if (kv.isBotEdit()) kv.cancelBotEdit(); }
        if (traceOn) { Trace.add("FINISH direct=" + direct); Trace.upload(this); }
        commitWord(false);
        if (ud != null) ud.saveIfDirty();
        if (kv != null) { kv.exitToolEdit(); kv.resetTouch(); }
        closeVoice();
        closeTranslate();
        super.onFinishInputView(finishing);
    }

    @Override public void onStartInput(EditorInfo attr, boolean restarting) {
        super.onStartInput(attr, restarting);
        // ket qua hop thoai giong noi cua Google: chen ngay ca khi ban phim chua hien lai
        String pv = pendingVoice;
        if (pv != null) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) { pendingVoice = null; ic.commitText(voiceText(pv), 1); }
        }
    }

    @Override public void onFinishInput() { resetWord(); super.onFinishInput(); }

    @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce);
        cancelOutsideHide();
        if (traceOn) Trace.add("SEL old=" + os + "," + oe + " new=" + ns + "," + ne + " comp=" + cs + "," + ce + " word=" + Trace.q(word) + " shown=" + Trace.q(shown) + " sinceEdit=" + (SystemClock.uptimeMillis() - lastEditAt));
        scheduleEcho();
        // che do truc tiep: cap nhat vi tri ngay sau lan sua cua chinh ta la tieng vong (app bao tre) -> bo qua
        if (direct && !fieldNull && word.length() > 0 && ns == ne && ns >= shown.length() && SystemClock.uptimeMillis() - lastEditAt < 500) { if (word.length() == 0) updateShift(); return; }
        if (word.length() > 0 && !wordStillHere(ns, ne, cs, ce)) {
            // app tu sua/bo chu ngay sau lan go cua ta (Flutter, React Native, WebView...) -> lech pha
            if (!direct && ns == ne && SystemClock.uptimeMillis() - lastEditAt < 350) noteDesync();
            resetWord(); shown = "";
            InputConnection ic = getCurrentInputConnection();
            if (ic != null && !direct) ic.finishComposingText();
            sugValues.clear(); showingPredictions = false;
            updateToolbar();
        }
        if (word.length() == 0) updateShift();
    }

    /**
     * Tu dang go con nguyen cho con tro khong?
     * - Chrome/Edge thanh dia chi boi den phan goi y tu dong SAU con tro (ne > ce): van la dang go -> giu nguyen.
     * - Mot so app lam mat vung gach chan (cs = -1) nhung chu van o do -> dat lai vung gach chan.
     */
    private boolean wordStillHere(int ns, int ne, int cs, int ce) {
        InputConnection ic = getCurrentInputConnection();
        if (!direct && cs >= 0 && ns == ce && ne >= ce && ce - cs == word.length()) return true;   // binh thuong
        // doi chieu NOI DUNG thuc te (khong tin vi tri): nhieu app bao vi tri tre/sai nhung chu van dung
        if (ns == ne && ic != null) {
            String target = direct ? shown : word;
            CharSequence b = null, a = null;
            try { b = ic.getTextBeforeCursor(target.length() + 1, 0); a = ic.getTextAfterCursor(1, 0); } catch (Throwable ignored) { }
            if (b != null && target.length() > 0 && b.toString().endsWith(target)
                && (b.length() == target.length() || !VnEngine.isWordChar(b.charAt(0)))
                && (a == null || a.length() == 0 || !VnEngine.isWordChar(a.charAt(0)))) {
                if (!direct && cs < 0 && ns >= word.length()) ic.setComposingRegion(ns - word.length(), ns);
                return true;
            }
        }
        if (direct) {
            if (ns != ne && ns < 0) return false;
            if (ic == null) return false;
            CharSequence b = null;
            try { b = ic.getTextBeforeCursor(shown.length(), 0); } catch (Throwable ignored) { }
            return b != null && b.toString().equals(shown);
        }
        if (cs >= 0 && ns == ce && ne >= ce) return true;
        if (cs < 0 && ic != null && ns >= word.length()) {
            CharSequence b = null;
            try { b = ic.getTextBeforeCursor(word.length(), 0); } catch (Throwable ignored) { }
            if (b != null && b.toString().equals(word)) { ic.setComposingRegion(ns - word.length(), ns); return true; }
        }
        return false;
    }

    /** ung dung biet la xu ly gach chan kem -> tu dung che do tuong thich */
    private static final String[] COMPAT_APPS = {"com.termux", "jackpal.androidterm", "com.server.auditor.ssh.client", "org.connectbot",
        "com.shopee.vn", "com.shopee.id", "com.shopee.ph", "com.shopee.th", "com.shopee.my", "com.shopee.sg"};
    private boolean compatApp(String pkg) {
        if (pkg == null) return false;
        for (String s : Prefs.sp(this).getString("compat_auto", "").split(",")) if (s.equals(pkg)) return true;
        for (String s : COMPAT_APPS) if (s.equals(pkg)) return true;
        String extra = Prefs.sp(this).getString("compat_apps", "");
        for (String s : extra.split("[,\\s]+")) if (s.length() > 0 && s.equals(pkg)) return true;
        return false;
    }

    private long lastEditAt; private int desyncs;
    /** 2 lan lech pha lien tiep trong cung o nhap -> tu chuyen app nay sang che do truc tiep (nho cho lan sau) */
    private void noteDesync() {
        logTyping("desync", null, null);
        if (++desyncs < 2) return;
        direct = true; desyncs = 0;
        try { InputConnection ic = getCurrentInputConnection(); if (ic != null) ic.finishComposingText(); } catch (Throwable ignored) { }
        EditorInfo ei = getCurrentInputEditorInfo();
        String pkg = ei == null ? null : ei.packageName;
        if (pkg == null || pkg.equals(getPackageName())) return;
        android.content.SharedPreferences sp = Prefs.sp(this);
        String cur = sp.getString("compat_auto", "");
        if (!("," + cur + ",").contains("," + pkg + ",")) sp.edit().putString("compat_auto", cur.length() == 0 ? pkg : cur + "," + pkg).apply();
    }

    // ===== tu kiem tra sau moi lan sua chu: chu that trong o nhap co dung nhu bàn phim muon khong =====
    private String vExpect; private int vSeq, vLogged;
    private final Runnable verifyR = new Runnable() { public void run() {
        if (vExpect == null || fieldNull || word.length() == 0) return;
        String want = direct ? shown : word;
        if (!want.equals(vExpect)) return;   // da go them phim -> lan kiem sau se lo
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String act = actualTail(ic, want.length() + 12);
        if (act == null || act.equals(want)) return;
        if (act.length() == 0) {   // o nhap da bi xoa trang (vd vua bam Gui trong app chat) -> khong phai loi, bo tu dang go
            CharSequence all = null;
            try { all = ic.getTextBeforeCursor(1, 0); } catch (Throwable ignored) { }
            if (all != null && all.length() == 0) { resetWord(); shown = ""; updateShift(); return; }
        }
        CharSequence after = null;
        try { after = ic.getTextAfterCursor(1, 0); } catch (Throwable ignored) { }
        if (after != null && after.length() > 0 && VnEngine.isWordChar(after.charAt(0))) return;   // dang sua giua tu
        if (vLogged++ < 3) logTyping("mismatch", want, act);
    }};
    private void verifyLater(String expect) { vExpect = expect; echoH.removeCallbacks(verifyR); echoH.postDelayed(verifyR, direct ? 700 : 250); }

    private void logTyping(String kind, String want, String act) {
        try {
            EditorInfo ei = getCurrentInputEditorInfo();
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("app", ei == null ? "?" : ei.packageName);
            o.put("inputType", ei == null ? 0 : ei.inputType);
            o.put("direct", direct); o.put("method", p == null ? -1 : p.method);
            String msg;
            if (want != null) {
                if (ErrLog.withText(this)) msg = "mong muon '" + want + "' nhung o nhap co '" + act + "' (raw '" + raw + "')";
                else msg = "mong muon " + want.length() + " ky tu, o nhap co " + (act == null ? -1 : act.length()) + " ky tu";
            } else msg = "app bao vi tri/doi chu ngay sau lan go";
            ErrLog.log(this, kind, msg, null, o);
        } catch (Throwable ignored) { }
    }

    /** hien tu dang go: gach chan (composing) hoac xoa-chen truc tiep o che do tuong thich */
    private void show(InputConnection ic) {
        if (ic == null) return;
        lastEditAt = SystemClock.uptimeMillis();
        if (!direct) verifyLater(word);
        if (direct) replaceShown(ic, word); else ic.setComposingText(word, 1);
    }

    /** "rao chan": mot lenh doc dong bo buoc app xu ly xong moi lenh truoc do (tranh lech thu tu o app React Native...) */
    private static void barrier(InputConnection ic) { try { ic.getTextBeforeCursor(1, 0); } catch (Throwable ignored) { } }

    /** cac chu cai lien nhau ngay truoc con tro (chu THAT dang nam trong o nhap); null neu app khong cho doc */
    private String actualTail(InputConnection ic, int max) {
        CharSequence b = null;
        try { b = ic.getTextBeforeCursor(max, 0); } catch (Throwable ignored) { }
        if (b == null) return null;
        int i = b.length();
        while (i > 0 && VnEngine.isWordChar(b.charAt(i - 1))) i--;
        return b.subSequence(i, b.length()).toString();
    }

    /** doi phan chu da chen (shown) thanh nw: chi xoa phan khac nhau roi chen phan moi */
    private void replaceShown(InputConnection ic, String nw) {
        if (!fieldNull && SystemClock.uptimeMillis() - lastEditAt > 600) {
            // chi doi chieu khi nguoi dung da dung tay (app co the doc tre ngay sau lan sua truoc)
            String act = actualTail(ic, Math.max(shown.length(), nw.length()) + 12);
            if (act != null && !act.endsWith(shown)) shown = act.length() <= shown.length() + 12 ? act : shown;
        }
        int p0 = EditPlan.common(shown, nw);
        int del = shown.length() - p0;
        String add = nw.substring(p0);
        ic.beginBatchEdit();
        // vung gach chan con sot (cua app hoac che do cu) lam deleteSurroundingText xoa NHAM chu dung truoc no -> bo truoc
        if (!fieldNull) ic.finishComposingText();
        if (del > 0) {
            // phim Xoa (KeyEvent) di duong khac va bi xu ly TRE so voi commitText (ban ghi chan doan Shopee) -> chi dung cho o TYPE_NULL
            if (fieldNull) for (int i = 0; i < del; i++) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            else {
                ic.deleteSurroundingText(del, 0);
                if (direct) barrier(ic);   // doi app xu ly xong lenh xoa roi moi chen
            }
        }
        if (add.length() > 0) {
            if (fieldNull && add.length() == 1 && add.charAt(0) < 128) sendKeyChar(add.charAt(0));
            else ic.commitText(add, 1);
        }
        ic.endBatchEdit();
        if (direct && !fieldNull) barrier(ic);
        shown = nw;
        lastEditAt = SystemClock.uptimeMillis();
        if (nw.length() > 0) verifyLater(nw);
    }

    /** o dia chi: tu dang go nam trong mot chuoi kieu URL (co . / : @ ...) -> khong bien doi Telex */
    private boolean urlToken(InputConnection ic) {
        CharSequence b = null;
        try { b = ic.getTextBeforeCursor(64, 0); } catch (Throwable ignored) { }
        if (b == null) return false;
        int i = b.length();
        while (i > 0 && !Character.isWhitespace(b.charAt(i - 1))) i--;
        String tok = b.subSequence(i, b.length()).toString();
        return tok.indexOf('.') >= 0 || tok.indexOf('/') >= 0 || tok.indexOf(':') >= 0 || tok.indexOf('@') >= 0 || tok.indexOf('=') >= 0;
    }

    // ================= tien ich =================
    private boolean vnActive() { return p.vietnamese && fieldVN; }
    private boolean suggestOn() { return p.suggest && fieldSuggest; }
    private UserDict udIf() { return p.learn && fieldLearn ? ud : null; }

    private void resetWord() { word = ""; raw.setLength(0); rawValid = true; noCorrectThisWord = false; swipeAlts = null; wordNoVn = false; }

    /** tu (chu cai) ngay truoc con tro, "" neu dau cau / dau dong */
    private String ctxPrev2 = "";

    /** 2 tu truoc con tro (dung lai o dau cau . ! ? xuong dong) -> ngu canh cho mo hinh 3 am tiet */
    private void setCtxFrom(InputConnection ic) {
        ctxPrev = lastWordBefore(ic);
        ctxPrev2 = "";
        if (ctxPrev.length() > 0) {
            CharSequence cs = null;
            try { cs = ic.getTextBeforeCursor(64, 0); } catch (Throwable ignored) { }
            if (cs != null) {
                int i = cs.length();
                while (i > 0 && cs.charAt(i - 1) == ' ') i--;
                while (i > 0 && VnEngine.isWordChar(cs.charAt(i - 1))) i--;   // bo tu cuoi (= ctxPrev)
                int e = i;
                while (i > 0 && cs.charAt(i - 1) == ' ') i--;
                if (i == e - 1 || i == e) {   // chi 1 dau cach giua 2 tu (khong qua dau cau)
                    int e2 = i;
                    while (i > 0 && VnEngine.isWordChar(cs.charAt(i - 1))) i--;
                    if (e2 > i && e2 < e) ctxPrev2 = cs.subSequence(i, e2).toString().toLowerCase(Locale.ROOT);
                }
            }
        }
        Lexicon lx = Lexicon.get(); if (lx != null) lx.prev2 = ctxPrev2;
    }

    private void pushCtx(String w) {
        ctxPrev2 = ctxPrev; ctxPrev = w.toLowerCase(Locale.ROOT);
        Lexicon lx = Lexicon.get(); if (lx != null) lx.prev2 = ctxPrev2;
    }

    private String lastWordBefore(InputConnection ic) {
        CharSequence cs = null;
        try { cs = ic.getTextBeforeCursor(48, 0); } catch (Throwable ignored) { }
        if (cs == null) return "";
        int i = cs.length();
        while (i > 0 && cs.charAt(i - 1) == ' ') i--;
        int e = i;
        while (i > 0 && VnEngine.isWordChar(cs.charAt(i - 1))) i--;
        if (e == i) return "";
        return cs.subSequence(i, e).toString().toLowerCase(Locale.ROOT);
    }

    /** Nap lai tu ngay truoc con tro thanh tu dang soan neu khong co khoang trang chen giua. */
    private boolean reattach(InputConnection ic) {
        CharSequence b, a;
        try { b = ic.getTextBeforeCursor(12, 0); a = ic.getTextAfterCursor(1, 0); } catch (Throwable t) { return false; }
        if (b == null || b.length() == 0) return false;
        if (a != null && a.length() > 0 && VnEngine.isWordChar(a.charAt(0))) return false;   // dang o giua tu
        try { CharSequence sel = ic.getSelectedText(0); if (sel != null && sel.length() > 0) return false; } catch (Throwable ignored) { }
        String prev = VnEngine.reattachWord(b);
        if (prev == null) return false;
        if (direct) {
            shown = prev;
            ctxPrev = ""; ctxPrev2 = "";
        } else {
            ic.beginBatchEdit();
            ic.finishComposingText();   // tranh xoa nham khi app con giu vung gach chan cu
            ic.deleteSurroundingText(prev.length(), 0);
            setCtxFrom(ic);
            ic.setComposingText(prev, 1);
            ic.endBatchEdit();
        }
        word = prev; raw.setLength(0); rawValid = false; noCorrectThisWord = true;
        return true;
    }

    static String applyCase(String template, String cand) {
        if (template.length() == 0 || cand.length() == 0) return cand;
        boolean allUp = template.length() > 1 && template.equals(template.toUpperCase(Locale.ROOT)) && !template.equals(template.toLowerCase(Locale.ROOT));
        if (allUp) return cand.toUpperCase(Locale.ROOT);
        if (Character.isUpperCase(template.charAt(0))) return Character.toUpperCase(cand.charAt(0)) + cand.substring(1);
        return cand;
    }

    private String autocorrectFor(String w) {
        if (!p.autoCorrect || !suggestOn() || noCorrectThisWord || w.length() < 2) return null;
        // khong sua chu viet hoa giua tu (ten rieng, viet tat)
        for (int i = 1; i < w.length(); i++) if (Character.isUpperCase(w.charAt(i))) return null;
        // go tat: ko -> không, dc -> được (uu tien truoc tu dien)
        String sc = Shortcuts.expand(this, w, vnActive());
        if (sc != null && !sc.equals(w)) return sc;
        Lexicon lex = Lexicon.get();
        if (lex == null) return null;
        // go tieng Anh khi dang o che do Viet: "text" bi Telex thanh "tẽt" -> tra lai "text"
        if (vnActive() && rawValid && raw.length() > 1 && "zwfjZWFJ".indexOf(raw.charAt(0)) < 0) {
            String r = raw.toString();
            if (!r.equals(w) && lex.en.containsKey(r.toLowerCase(Locale.ROOT)) && !lex.vi.containsKey(w.toLowerCase(Locale.ROOT))) return r;
        }
        String c = lex.autocorrect(ctxPrev, w, vnActive(), p.addTones && vnActive(), udIf());
        if (c == null) return null;
        c = applyCase(w, c);
        return c.equals(w) ? null : c;
    }

    // ---- go khong dau lien nhieu tu: them dau ca chuoi (Viterbi), tu sau sua lai tu truoc ----
    private final ArrayList<String> runTyped = new ArrayList<String>(), runOut = new ArrayList<String>();
    private String runC2 = "", runC1 = "", runText = "";

    private boolean runPending;
    /** cac tu khong dau "hop le" vua go ngay truoc (minh, ban...) - duoc xet lai khi chuoi khong dau bat dau */
    private final ArrayList<String> prePlain = new ArrayList<String>();
    private String preC2 = "", preC1 = "";
    private void runReset() { runTyped.clear(); runOut.clear(); runText = ""; runPending = false; }

    /** chu viet thuong khong dau, chi chu cai */
    private static boolean plainLetters(String w) {
        for (int i = 0; i < w.length(); i++) { char c = Character.toLowerCase(w.charAt(i)); if (c < 'a' || c > 'z') return false; }
        return true;
    }

    /**
     * Neu dang go khong dau: tra ve cach viet moi cho tu hien tai (co the giong cu) va sua lai cac tu truoc trong chuoi.
     * null = khong ap dung (de bo tu sua thuong lo).
     */
    private String runCommit(InputConnection ic) {
        Lexicon lex = Lexicon.get();
        if (lex == null || lex.lm == null || !vnActive() || !p.addTones || !p.autoCorrect || !suggestOn() || noCorrectThisWord || fieldNull) return null;
        String w = word;
        if (w.length() < 1 || !plainLetters(w)) { runReset(); return null; }
        for (int i = 1; i < w.length(); i++) if (Character.isUpperCase(w.charAt(i))) { runReset(); return null; }
        String lw = w.toLowerCase(Locale.ROOT);
        if (Shortcuts.expand(this, w, true) != null) { runReset(); return null; }
        if (lex.lm.candidates(lw) == null) { runReset(); return null; }   // khong phai am tiet Viet (tu tieng Anh...)
        // chuoi con lien mach? (chu ngay truoc tu dang go dung la chuoi da chot)
        String cur = direct ? shown : word;
        if (!runTyped.isEmpty()) {
            CharSequence b = null;
            try { b = ic.getTextBeforeCursor(runText.length() + cur.length() + 1, 0); } catch (Throwable ignored) { }
            if (b == null || !b.toString().endsWith(runText + cur)) runReset();
        }
        if (runTyped.isEmpty()) {
            // bat dau chuoi: chi khi chu go khong dau "khong phai tu" hoac ban co dau hop ngu canh hon han
            Object[] r = lex.lm.restore(ctxPrev2, ctxPrev, lw);
            if (r == null) return null;
            boolean validPlain = lex.vi.containsKey(lw) || (ud != null && ud.count(lw) >= 2);
            if (validPlain && (Float) r[1] < 3f) return null;
            runC2 = ctxPrev2; runC1 = ctxPrev;
            if (!prePlain.isEmpty()) {   // keo them cac tu khong dau ngay truoc vao chuoi de sua lai
                StringBuilder pt = new StringBuilder();
                for (String x : prePlain) pt.append(x).append(' ');
                CharSequence b = null;
                try { b = ic.getTextBeforeCursor(pt.length() + cur.length() + 1, 0); } catch (Throwable ignored) { }
                if (b != null && b.toString().endsWith(pt + cur)) {
                    runTyped.addAll(prePlain); runOut.addAll(prePlain); runText = pt.toString();
                    runC2 = preC2; runC1 = preC1;
                }
                prePlain.clear();
            }
        }
        while (runTyped.size() >= 5) {   // giu toi da 5 tu de tinh nhanh
            runC2 = runC1; runC1 = runOut.get(0).toLowerCase(Locale.ROOT);
            runText = runText.substring(runOut.get(0).length() + 1);
            runTyped.remove(0); runOut.remove(0);
        }
        int n = runTyped.size();
        String[] typed = new String[n + 1];
        for (int i = 0; i < n; i++) typed[i] = runTyped.get(i).toLowerCase(Locale.ROOT);
        typed[n] = lw;
        String[] out = lex.lm.restoreRun(runC2, runC1, typed, null);
        // sua lai tu truoc neu ket qua moi khac
        StringBuilder nt = new StringBuilder();
        boolean changed = false;
        for (int i = 0; i < n; i++) {
            String o = applyCase(runTyped.get(i), out[i]);
            if (!o.equals(runOut.get(i))) changed = true;
            nt.append(o).append(' ');
        }
        String fin = applyCase(w, out[n]);
        if (changed && n > 0) {
            CharSequence b = null;
            try { b = ic.getTextBeforeCursor(runText.length() + cur.length() + 1, 0); } catch (Throwable ignored) { }
            if (b != null && b.toString().endsWith(runText + cur)) {
                ic.beginBatchEdit();
                if (!direct) ic.finishComposingText();
                ic.deleteSurroundingText(runText.length() + cur.length(), 0);
                ic.commitText(nt.toString() + fin, 1);
                ic.endBatchEdit();
                barrier(ic);
                for (int i = 0; i < n; i++) runOut.set(i, applyCase(runTyped.get(i), out[i]));
                runText = nt.toString();
                shown = "";
                runTyped.add(w); runOut.add(fin); runPending = true;
                return "\u0000" + fin;   // da tu ghi vao o nhap
            }
        }
        runTyped.add(w); runOut.add(fin); runPending = true;
        return fin;
    }

    /** chot tu dang soan; correct = ap dung tu sua (khi nhan cach / dau cau / enter) */
    private void commitWord(boolean correct) {
        if (word.length() == 0) return;
        InputConnection ic = getCurrentInputConnection();
        String fin = word;
        String rc = correct && ic != null ? runCommit(ic) : null;
        if (!correct) runReset();
        String ac;
        boolean written = false;
        if (rc != null) {
            written = rc.startsWith("\u0000");
            fin = written ? rc.substring(1) : rc;
            ac = fin.equals(word) ? null : fin;
        } else {
            ac = correct ? autocorrectFor(word) : null;
            if (ac != null) fin = ac;
        }
        if (ic != null && !written) { if (direct) replaceShown(ic, fin); else ic.commitText(fin, 1); }
        // nho tu khong dau hop le (chua bi doi) de xet lai neu ngay sau do bat dau go khong dau
        Lexicon lx0 = Lexicon.get();
        if (correct && rc == null && fin.equals(word) && plainLetters(word) && lx0 != null && lx0.lm != null && lx0.lm.candidates(word.toLowerCase(Locale.ROOT)) != null) {
            if (prePlain.isEmpty()) { preC2 = ctxPrev2; preC1 = ctxPrev; }
            prePlain.add(word);
            if (prePlain.size() > 3) { String rm = prePlain.remove(0); preC2 = preC1; preC1 = rm.toLowerCase(Locale.ROOT); }
        } else prePlain.clear();
        shown = "";
        if (ac != null) { acOrig = word; acFixed = fin; acPrev = ctxPrev; } else acOrig = null;
        if (udIf() != null) ud.learn(ctxPrev, fin, 1);
        pushCtx(fin);
        resetWord();
    }

    private void setupEnter(EditorInfo info) {
        int a = info.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean multi = (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        boolean noAct = (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
        String l = "↵";
        if (!noAct && !multi) {
            switch (a) {
                case EditorInfo.IME_ACTION_GO: l = "Đi"; break;
                case EditorInfo.IME_ACTION_SEARCH: l = "Tìm"; break;
                case EditorInfo.IME_ACTION_SEND: l = "Gửi"; break;
                case EditorInfo.IME_ACTION_NEXT: l = "Tiếp"; break;
                case EditorInfo.IME_ACTION_DONE: l = "Xong"; break;
                case EditorInfo.IME_ACTION_PREVIOUS: l = "Lùi"; break;
            }
        }
        kv.setEnter(l);
    }

    private void updateLangLabel(boolean flash) {
        if (kv == null) return;
        String l;
        if (!fieldVN) l = "English";
        else if (p.vietnamese) l = p.method == VnEngine.VNI ? "Tiếng Việt · VNI" : "Tiếng Việt · Telex";
        else l = "English";
        kv.setLang(l, flash);
    }

    // ---- goi y emoji / anh dong theo tu vua go ----
    private List<java.io.File> smartGifs;
    private long smartGifsAt;
    private String smartQ, smartE;
    private final android.util.LruCache<String, android.graphics.Bitmap> smartThumbs = new android.util.LruCache<String, android.graphics.Bitmap>(24);
    private final java.util.HashSet<String> smartLoading = new java.util.HashSet<String>();

    private void updateSmart() {
        smartQ = null; smartE = null;
        if (kv == null) return;
        if (trOn || !Prefs.sp(this).getBoolean("smart_sug", true) || !suggestOn()) { kv.setSmart(null, false, null); return; }
        String w = null, prev = null;
        if (word.length() > 0) { w = word; prev = ctxPrev; }
        else if (showingPredictions) w = ctxPrev;
        if (w == null || w.length() < 2) { kv.setSmart(null, false, null); return; }
        SmartIndex sx = SmartIndex.get(this);
        long now = SystemClock.uptimeMillis();
        if (smartGifs == null || now - smartGifsAt > 30000) { smartGifs = StickerStore.listGifs(this); smartGifsAt = now; }
        smartE = sx.suggestEmoji(prev, w);
        smartQ = sx.gifQuery(smartGifs, prev, w);
        android.graphics.Bitmap thumb = null;
        if (smartQ != null) {
            List<java.io.File> hits = sx.search(smartGifs, smartQ);
            if (!hits.isEmpty()) {   // uu tien anh hay dung trong nhom khop
                java.io.File best = hits.get(0); long bc = -1;
                for (java.io.File f : hits) { long c = sx.count(f); if (c > bc) { bc = c; best = f; } }
                thumb = smartThumb(best);
            } else smartQ = null;
        }
        kv.setSmart(smartE, smartQ != null, thumb);
    }

    /** khung dau cua anh dong, thu nho (giai ma o luong nen) */
    private android.graphics.Bitmap smartThumb(final java.io.File f) {
        android.graphics.Bitmap b = smartThumbs.get(f.getName());
        if (b != null || smartLoading.contains(f.getName())) return b;
        smartLoading.add(f.getName());
        new Thread(new Runnable() { public void run() {
            android.graphics.Bitmap r = null;
            try {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
                int s = 1; while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 96) s *= 2;
                o = new android.graphics.BitmapFactory.Options(); o.inSampleSize = s;
                r = android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
            } catch (Throwable ignored) { }
            final android.graphics.Bitmap res = r;
            trH.post(new Runnable() { public void run() {
                smartLoading.remove(f.getName());
                if (res != null) { smartThumbs.put(f.getName(), res); updateSmart(); }
            }});
        }}, "smart-thumb").start();
        return null;
    }

    /** Tinh lai thanh goi y (dang go tu / doan tu tiep theo) */
    private void updateToolbar() {
        if (kv == null) return;
        updateSmart();
        sugValues.clear();
        List<String> labels = new ArrayList<String>();
        int center = -1;
        Lexicon lex = Lexicon.get();
        if (word.length() > 0 && swipeAlts != null) {
            showingPredictions = false;
            if (swipeAlts.size() > 0) { sugValues.add(swipeAlts.get(0)); labels.add(swipeAlts.get(0)); }
            sugValues.add(word); labels.add(word); center = sugValues.size() - 1;
            if (swipeAlts.size() > 1) { sugValues.add(swipeAlts.get(1)); labels.add(swipeAlts.get(1)); }
            kv.setSuggestions(labels, center);
            return;
        }
        if (word.length() > 0) {
            showingPredictions = false;
            if (!suggestOn()) { kv.setSuggestions(null, -1); return; }
            String ac = autocorrectFor(word);
            String target = ac != null ? ac : word;
            List<String> cands = new ArrayList<String>();
            if (lex != null) for (String c : lex.suggest(ctxPrev, word, vnActive(), udIf(), 5)) cands.add(applyCase(word, c));
            String left = null;
            if (ac != null) left = word;
            else if (vnActive() && rawValid && raw.length() > 0 && !raw.toString().equals(word)) left = raw.toString();
            String right = null;
            for (String c : cands) if (!c.equals(target) && !c.equals(left)) { if (left == null) left = c; else if (right == null) right = c; }
            if (left == null && right == null) { sugValues.add(target); labels.add(target); center = 0; }
            else {
                if (left != null) { sugValues.add(left); labels.add(ac != null && left.equals(word) ? "“" + left + "”" : left); }
                sugValues.add(target); labels.add(target); center = sugValues.size() - 1;
                if (right != null) { sugValues.add(right); labels.add(right); }
            }
            kv.setSuggestions(labels, center);
            return;
        }
        if (showingPredictions && lex != null && suggestOn() && p.predictNext) {
            for (String c : lex.predict(ctxPrev, vnActive(), udIf(), 3)) { sugValues.add(c); labels.add(c); }
            if (!sugValues.isEmpty()) { kv.setSuggestions(labels, -1); return; }
        }
        showingPredictions = false;
        kv.setSuggestions(null, -1);
    }

    private void startPredictions(InputConnection ic) {
        showingPredictions = suggestOn() && p.predictNext;
        if (showingPredictions) setCtxFrom(ic);
        updateToolbar();
    }

    private void updateShift() {
        if (kv == null || kv.getShift() == 2 || kv.getMode() != KeyboardView.M_LETTERS) return;
        if (!p.autoCap || !fieldAutoCap || word.length() > 0) { if (kv.getShift() == 1 && word.length() > 0) kv.setShift(0); return; }
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ic == null || ei == null) return;
        int caps = 0;
        try { caps = ic.getCursorCapsMode(ei.inputType); } catch (Throwable ignored) { }
        kv.setShift(caps != 0 ? 1 : 0);
    }

    private void refreshClip() {
        if (kv == null || cm == null) return;
        int img = 0;
        if (!offerDismissed && clipChangedAt != 0 && SystemClock.uptimeMillis() - clipChangedAt < 5 * 60 * 1000) img = imageClipKind();
        kv.setOffer(img == 0 ? null : img == 2 ? "Ảnh động vừa chép · thêm vào nhãn dán?" : "Ảnh vừa chép · thêm vào nhãn dán?");
        if (img != 0) { kv.setClip(null); return; }
        String txt = null;
        try {
            if (clipChangedAt != 0 && SystemClock.uptimeMillis() - clipChangedAt < 5 * 60 * 1000 && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) {
                    CharSequence cs = cd.getItemAt(0).coerceToText(this);
                    if (cs != null && cs.length() > 0) txt = cs.toString().trim();
                }
            }
        } catch (Throwable ignored) { }
        kv.setClip(txt == null || txt.length() == 0 ? null : (txt.length() > 40 ? txt.substring(0, 40) : txt));
    }

    /** 0 = khong phai anh, 1 = anh tinh, 2 = anh dong (GIF/WebP) trong bo nho tam */
    private int imageClipKind() {
        try {
            if (!cm.hasPrimaryClip()) return 0;
            android.content.ClipDescription ds = cm.getPrimaryClipDescription();
            if (ds != null && "Nhãn dán".equals(String.valueOf(ds.getLabel()))) return 0;
            if (ds != null) {
                if (ds.hasMimeType("image/gif") || ds.hasMimeType("image/webp")) return 2;
                if (ds.hasMimeType("image/*")) return 1;
            }
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return 0;
            ClipData.Item it = cd.getItemAt(0);
            if (it.getUri() != null) {
                String t = null;
                try { t = getContentResolver().getType(it.getUri()); } catch (Throwable ignored) { }
                String u = it.getUri().toString().toLowerCase(Locale.ROOT);
                if (t != null && (t.equals("image/gif") || t.equals("image/webp")) || u.contains(".gif") || u.contains(".webp")) return 2;
                if (t != null && t.startsWith("image/")) return 1;
            }
            String txt = it.getText() != null ? it.getText().toString().trim() : null;
            if (txt == null && it.getHtmlText() != null) txt = StickerActivity.imgFromHtml(it.getHtmlText());
            return urlImageKind(txt);
        } catch (Throwable t) { return 0; }
    }

    static int urlImageKind(String s) {
        if (s == null || !StickerActivity.isUrl(s)) return 0;
        String u = s.toLowerCase(Locale.ROOT);
        int q = u.indexOf('?'); String path = q > 0 ? u.substring(0, q) : u;
        if (path.endsWith(".gif") || path.endsWith(".webp") || u.contains("giphy.com/media") || u.contains("media.tenor.com") || u.contains("format=gif")) return 2;
        if (path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") || u.contains("fbcdn.net") && (u.contains(".png") || u.contains(".jpg"))) return 1;
        return 0;
    }

    private String clipText() {
        try {
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) { CharSequence cs = cd.getItemAt(0).coerceToText(this); if (cs != null) return cs.toString(); }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private void checkUpdate() {
        if (!p.autoUpdate) return;
        Updater.check(this, false, new Updater.Callback() {
            public void done(Updater.Info info) {
                pendingUpdate = info;
                if (info != null) Updater.prefetch(BsIME.this, info);   // tai san o nen
                if (kv != null) kv.setUpdate(info == null ? null : "v" + info.name);
            }
        });
    }

    // ================= su kien phim =================
    private final Runnable traceSnap = new Runnable() { public void run() {
        InputConnection b = super_ic();
        CharSequence s = null; try { if (b != null) s = b.getTextBeforeCursor(20, 0); } catch (Throwable ignored) { }
        Trace.add("SNAP o nhap=" + Trace.q(s) + " word=" + Trace.q(word) + " shown=" + Trace.q(shown));
    }};
    private InputConnection super_ic() { return super.getCurrentInputConnection(); }

    @Override public void onChar(char c) {
        if (traceOn) { Trace.add("KEY '" + c + "' word=" + Trace.q(word) + " shown=" + Trace.q(shown) + " direct=" + direct); echoH.removeCallbacks(traceSnap); echoH.postDelayed(traceSnap, 400); }
        scheduleEcho();
        if (trOn) { trChar(c); return; }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean letter = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
        if (word.length() == 0 && letter && fieldUrl) wordNoVn = urlToken(ic);
        boolean vn = vnActive() && !wordNoVn;
        boolean vniDigit = p.method == VnEngine.VNI && c >= '0' && c <= '9' && word.length() > 0 && vn;
        boolean composeEn = !vn && letter && fieldCompose && suggestOn();
        boolean apostrophe = c == '\'' && word.length() > 0 && !vn && fieldCompose;
        if ((vn && (letter || vniDigit)) || composeEn || apostrophe) {
            if (word.length() == 0) {
                acOrig = null;
                // go bu: con tro dung ngay sau mot tu da chot (vd "Hue" -> lui lai go "e" -> "Huê", "s" -> "Huế")
                if (vn && letter && reattach(ic)) { /* word da duoc nap lai */ }
                else setCtxFrom(ic);
            }
            else if (direct && !fieldNull && vn && SystemClock.uptimeMillis() - lastEditAt > 600) {
                // che do truc tiep: dong bo tu dang go voi chu THAT truoc con tro truoc khi ap phim dau
                String act = actualTail(ic, word.length() + 12);
                if (act != null && !act.equals(shown) && act.length() > 0 && act.length() <= 12) { word = act; shown = act; raw.setLength(0); rawValid = false; noCorrectThisWord = true; }
                else if (act != null && act.length() == 0) { resetWord(); shown = ""; setCtxFrom(ic); }
            }
            if (vn) {
                String n = eng.apply(word, c);
                word = n != null ? n : word + c;
            } else word = word + c;
            if (rawValid) raw.append(c);
            swipeAlts = null;
            pickedSuggestion = false;
            if (word.length() > 30) { show(ic); commitWord(false); } else show(ic);
            updateToolbar();
            return;
        }
        // o dia chi: go "google" roi "." -> tra lai chu goc, khong de "gôgle"
        if (fieldUrl && word.length() > 0 && ".:/@?=&#-_".indexOf(c) >= 0 && rawValid && raw.length() > 0 && !word.equals(raw.toString())) {
            word = raw.toString(); show(ic);
        }
        boolean hadWord = word.length() > 0;
        commitWord(c == ' ' || ".,!?;:)".indexOf(c) >= 0);
        if (c == ' ') {
            space(ic);
            startPredictions(ic);
            updateShift();
            return;
        }
        acOrig = null;
        if (pickedSuggestion && ".,!?;:".indexOf(c) >= 0) {
            CharSequence b = ic.getTextBeforeCursor(1, 0);
            if (b != null && b.length() == 1 && b.charAt(0) == ' ') { ic.deleteSurroundingText(1, 0); ic.commitText(c + " ", 1); pickedSuggestion = false; showingPredictions = false; updateToolbar(); updateShift(); return; }
        }
        pickedSuggestion = false;
        ic.commitText(String.valueOf(c), 1);
        showingPredictions = false;
        if (hadWord || !sugValues.isEmpty()) updateToolbar();
        updateShift();
    }

    private void space(InputConnection ic) {
        long now = SystemClock.uptimeMillis();
        if (runPending && !runTyped.isEmpty()) runText = runText + runOut.get(runOut.size() - 1) + " ";   // tu vua chot + dau cach
        else if (!runTyped.isEmpty()) runReset();
        runPending = false;
        if (p.doubleSpace && now - lastSpaceAt < 500 && acOrig == null) {
            CharSequence b = ic.getTextBeforeCursor(2, 0);
            if (b != null && b.length() == 2 && b.charAt(1) == ' ' && Character.isLetterOrDigit(b.charAt(0))) {
                ic.beginBatchEdit();
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                ic.endBatchEdit();
                lastSpaceAt = 0;
                return;
            }
        }
        lastSpaceAt = now;
        pickedSuggestion = false;
        ic.commitText(" ", 1);
    }

    @Override public void onText(String s) {
        scheduleEcho();
        if (trOn) { trFlushWord(); trBuf.append(s); trUpdate(); return; }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitWord(false);
        ic.commitText(s, 1);
        acOrig = null;
        if (kv != null && kv.getMode() == KeyboardView.M_EMOJI) saveRecent(s);
        showingPredictions = false; updateToolbar();
        updateShift();
    }

    private void saveRecent(String e) {
        List<String> l = new ArrayList<String>();
        l.add(e);
        if (p.recentEmoji.length() > 0) for (String x : p.recentEmoji.split(" ")) if (!x.equals(e) && l.size() < 24) l.add(x);
        StringBuilder b = new StringBuilder();
        for (String x : l) { if (b.length() > 0) b.append(' '); b.append(x); }
        p.recentEmoji = b.toString();
        Prefs.sp(this).edit().putString("recent", p.recentEmoji).apply();
        kv.setRecent(l.toArray(new String[0]));
        if (stickers != null) stickers.setRecent(l.toArray(new String[0]));
    }

    @Override public void onSpecial(int code) {
        if (traceOn) Trace.add("SPECIAL " + code + " word=" + Trace.q(word) + " shown=" + Trace.q(shown));
        scheduleEcho();
        InputConnection ic = getCurrentInputConnection();
        switch (code) {
            case KeyboardView.K_DEL: if (trOn) trDelete(); else if (ic != null) delete(ic); break;
            case KeyboardView.K_ENTER: if (trOn) { if (trKind != 0) finishBar(true); else closeTranslate(); } else if (ic != null) enter(ic); break;
            case KeyboardView.K_LANG: toggleLang(); break;
            case KeyboardView.K_PICKER: {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showInputMethodPicker();
                break;
            }
            case KeyboardView.K_SETTINGS: openSettings(false); break;
        }
    }

    private void toggleLang() {
        commitWord(false);
        p.vietnamese = !p.vietnamese;
        Prefs.sp(this).edit().putBoolean("vi", p.vietnamese).apply();
        updateLangLabel(true);
        updateToolbar();
        if (kv != null) kv.invalidate();
    }

    // ================= nhan dan =================
    private int lastPanelTab = StickerPanel.TAB_EMOJI;
    private int stickerReturnTab = StickerPanel.TAB_STICKER;
    private void openStickers() { openPanel(StickerPanel.TAB_STICKER); }

    /** mo bang da nang (Emoji / Nhan dan / Bang ghim) */
    private void openPanel(int tab) {
        if (stickers == null) return;
        closeVoice();
        if (tab == StickerPanel.TAB_CLIP) captureClip(); else lastPanelTab = tab;
        stickers.setAccent(Prefs.ACCENTS[Math.max(0, Math.min(Prefs.ACCENTS.length - 1, p.accent))]);
        stickers.setRecent(p.recentEmoji.length() == 0 ? new String[0] : p.recentEmoji.split(" "));
        stickers.show(tab);
        stickers.setVisibility(View.VISIBLE);
        if (host != null) host.requestLayout();
    }

    private void closeStickers() {
        if (stickers != null && stickers.getVisibility() != View.GONE) { stickers.setVisibility(View.GONE); if (host != null) host.requestLayout(); }
    }

    // ================= giong noi =================
    /** chuyen sang ban phim giong noi cua Google (cach Gboard/AOSP lam), xong tu quay ve BS Viet */
    private boolean switchToVoiceIme() {
        Object[] v = VoiceEngine.voiceIme(this);
        if (v == null) return false;
        try {
            commitWord(false);
            if (Build.VERSION.SDK_INT >= 28) switchInputMethod((String) v[0], (android.view.inputmethod.InputMethodSubtype) v[1]);
            else {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                android.os.IBinder tok = getWindow() != null && getWindow().getWindow() != null ? getWindow().getWindow().getAttributes().token : null;
                imm.setInputMethodAndSubtype(tok, (String) v[0], (android.view.inputmethod.InputMethodSubtype) v[1]);
            }
            return true;
        } catch (Throwable t) { return false; }
    }

    private void openVoice() {
        if (voice == null) return;
        // vmode2: 0 tu dong, 1 Gboard, 2 GBOAD ngoai tuyen
        int vm = Prefs.sp(this).getInt("vmode2", 0);
        boolean googleSvc = VoiceEngine.hasGoogleService(this), pack = Vosk.installed(this);
        if (vm == 1 || (vm == 0 && !googleSvc && !pack && VoiceEngine.gboardState(this) == 2)) {
            if (switchToGboard()) return;
            toast("Chưa bật Gboard — dùng gói giọng nói GBOAD");
        }
        voice.setOfflineOnly(vm == 2);
        commitWord(false);
        closeStickers();
        voiceFirst = true;
        voice.setAccent(Prefs.ACCENTS[Math.max(0, Math.min(Prefs.ACCENTS.length - 1, p.accent))]);
        voice.setLang(vnActive() || p.vietnamese);
        voice.setVisibility(View.VISIBLE);
        if (host != null) host.requestLayout();
        voice.start();
    }

    private void closeVoice() {
        if (voice != null && voice.getVisibility() != View.GONE) {
            voice.stop();
            voice.setVisibility(View.GONE);
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.finishComposingText();
            if (host != null) host.requestLayout();
        }
    }

    /** chuoi them truoc ket qua: khoang trang neu dinh lien chu truoc; viet hoa dau cau */
    private String voiceText(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || t == null || t.length() == 0) return t;
        CharSequence b = null;
        try { b = ic.getTextBeforeCursor(1, 0); } catch (Throwable ignored) { }
        String pre = b != null && b.length() == 1 && !Character.isWhitespace(b.charAt(0)) && "([{\"'“".indexOf(b.charAt(0)) < 0 ? " " : "";
        boolean cap = false;
        try { EditorInfo ei = getCurrentInputEditorInfo(); cap = p.autoCap && fieldAutoCap && ei != null && ic.getCursorCapsMode(ei.inputType) != 0; } catch (Throwable ignored) { }
        if (cap) t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
        return pre + t;
    }

    @Override public void onVoicePartial(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (voiceFirst) { ic.finishComposingText(); voiceFirst = false; partialPrefix = voiceText(t).startsWith(" ") ? " " : ""; }
        voiceShown = partialPrefix + t;
        ic.setComposingText(voiceShown, 1);
    }
    private String partialPrefix = "", voiceShown = "";

    @Override public void onVoiceFinal(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (voiceFirst) { ic.finishComposingText(); }
        else ic.setComposingText("", 1);   // bo phan tam thoi, chen ban chot
        String s = voiceText(t);
        ic.commitText(s, 1);
        voiceFirst = true; partialPrefix = ""; voiceShown = "";
        if (udIf() != null) for (String w : t.toLowerCase(Locale.ROOT).split("\\s+")) if (w.length() > 0) ud.learn(ctxPrev, w, 1);
    }

    @Override public void onVoiceClose() { closeVoice(); updateShift(); }

    @Override public void onVoiceDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.finishComposingText(); voiceFirst = true;
        delete(ic);
    }

    @Override public void onVoiceFallback(String lang) {
        closeVoice();
        if (switchToGboard()) return;
        if (switchToVoiceIme()) return;
        openGoogleVoiceDialog(lang);
    }

    /** Chuyen sang Gboard de dung giong noi cua Gboard; nhan 🌐 / giu phim cach tren Gboard de quay ve */
    private boolean switchToGboard() {
        String id = VoiceEngine.gboardId(this);
        if (id == null) return false;
        try {
            commitWord(false);
            if (Build.VERSION.SDK_INT >= 28) switchInputMethod(id);
            else {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                android.os.IBinder tok = getWindow() != null && getWindow().getWindow() != null ? getWindow().getWindow().getAttributes().token : null;
                imm.setInputMethod(tok, id);
            }
            toast("Bấm 🎤 của Gboard để nói · xong bấm 🌐 (hoặc giữ phím cách) để về GBOAD HP");
            return true;
        } catch (Throwable t) { return false; }
    }

    /** hop thoai "Noi ngay" cua Google (cung bo nhan giong voi Gboard), ket qua chen vao o nhap khi quay lai */
    private void openGoogleVoiceDialog(String lang) {
        try {
            Intent i = new Intent(this, VoiceActivity.class).setAction(VoiceActivity.ACT_RECOGNIZE).putExtra("lang", lang);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            startActivity(i);
        } catch (Throwable t) { toast("Không mở được nhận giọng nói"); }
    }

    @Override public void onVoicePermission() {
        try {
            Intent i = new Intent(this, VoiceActivity.class).setAction(VoiceActivity.ACT_PERM);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            startActivity(i);
        } catch (Throwable t) { toast("Hãy cấp quyền micro trong Cài đặt ứng dụng"); }
    }

    @Override public void onOneHand(int action) {
        p.oneHand = action == 0 ? (p.oneHand == 1 ? 2 : 1) : 0;
        Prefs.sp(this).edit().putInt("onehand", p.oneHand).apply();
        applyLayout();
    }

    // ================= dich nhanh (go o thanh dich -> chu da dich hien thang vao o nhap) =================
    static final String[] TR_CODES = Translator.CODES, TR_NAMES = Translator.NAMES;
    private boolean trOn;
    private final StringBuilder trBuf = new StringBuilder();
    private String trWord = "", trShown = "";
    private int trTarget = 0, trSeq;
    private final android.os.Handler trH = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable trRun = new Runnable() { public void run() { trFetch(); } };

    private void openTranslate() {
        commitWord(false);
        closeStickers(); closeVoice();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.finishComposingText();
        trOn = true; trBuf.setLength(0); trWord = ""; trShown = "";
        trTarget = Prefs.sp(this).getInt("trt", p.vietnamese ? 0 : 1);
        if (kv != null) { kv.setMode(KeyboardView.M_LETTERS); kv.setTranslate("", TR_NAMES[trTarget], ""); }
    }

    // ---- o tim / gan tu khoa (dung lai thanh dich): go tren ban phim, ket qua loc ngay trong bang ----
    /** 0 = dich, 1 = tim (GIF/nhan/emoji), 2 = gan tu khoa cho 1 anh */
    private int trKind;
    private int srTab = StickerPanel.TAB_GIF;
    private java.io.File tagFile;
    private static String srLabel(int t) { return t == StickerPanel.TAB_GIF ? "🔍 GIF ⇆" : t == StickerPanel.TAB_STICKER ? "🔍 Nhãn ⇆" : "🔍 Emoji ⇆"; }

    @Override public void onPanelSearch(int tab) {
        openBar(1, tab == StickerPanel.TAB_CLIP ? StickerPanel.TAB_GIF : tab, null);
    }

    @Override public void onPanelTag(java.io.File f) { openBar(2, lastPanelTab, f); }

    private void openBar(int kind, int tab, java.io.File f) {
        commitWord(false);
        closeStickers(); closeVoice();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.finishComposingText();
        trOn = true; trKind = kind; srTab = tab; tagFile = f;
        trBuf.setLength(0); trWord = ""; trShown = "";
        if (kind == 2 && f != null) trBuf.append(SmartIndex.get(this).userTags(f));
        if (kv != null) {
            kv.setMode(KeyboardView.M_LETTERS);
            kv.setBarMode(kind == 1 ? "Gõ để tìm: ngầu, buồn, ăn, chào…" : "Từ khoá, cách nhau dấu phẩy — Enter để lưu");
        }
        trUpdate();
    }

    /** Enter tren thanh tim / gan tu khoa */
    private void finishBar(boolean apply) {
        int kind = trKind, tab = srTab;
        String q = trSource().trim();
        java.io.File f = tagFile;
        closeTranslate();
        if (kind == 2 && f != null && apply) { SmartIndex.get(this).setUserTags(f, q); toast(q.length() == 0 ? "Đã xoá từ khoá" : "Đã lưu từ khoá"); }
        openPanel(tab);
        if (kind == 1 && apply && q.length() > 0 && stickers != null) stickers.show(tab, q);
    }

    private void closeTranslate() {
        if (!trOn) return;
        trOn = false; trKind = 0; tagFile = null; trH.removeCallbacks(trRun); trSeq++;
        if (kv != null) kv.setBarMode(null);
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.finishComposingText();
        if (kv != null) kv.setTranslate(null, null, null);
        resetWord(); updateToolbar();
    }

    private void trFlushWord() { trBuf.append(trWord); trWord = ""; }

    private void trChar(char c) {
        boolean letter = Character.isLetter(c);
        if (letter) {
            if (p.vietnamese) { String n = eng.apply(trWord, c); trWord = n != null ? n : trWord + c; } else trWord += c;
        } else { trFlushWord(); trBuf.append(c); }
        if (kv != null && kv.getShift() == 1) kv.setShift(0);
        trUpdate();
    }

    private void trSwipe(String w) {
        trFlushWord();
        if (trBuf.length() > 0 && trBuf.charAt(trBuf.length() - 1) != ' ') trBuf.append(' ');
        trWord = w;
        trUpdate();
    }

    private void trDelete() {
        if (trWord.length() > 0) trWord = trWord.substring(0, trWord.length() - 1);
        else if (trBuf.length() > 0) trBuf.setLength(trBuf.length() - 1);
        trUpdate();
    }

    private String trSource() { return (trBuf.toString() + trWord); }

    private void trUpdate() {
        if (trKind != 0) {   // tim / gan tu khoa: dem ket qua ngay, khong goi mang
            String q = trSource().trim(), st = "";
            if (trKind == 1 && q.length() > 0) {
                SmartIndex sx = SmartIndex.get(this);
                int n = srTab == StickerPanel.TAB_EMOJI ? sx.emojis(q).size()
                    : sx.search(srTab == StickerPanel.TAB_GIF ? StickerStore.listGifs(this) : StickerStore.list(this), q).size();
                st = n + " kết quả";
            }
            if (kv != null) kv.setTranslate(trSource(), trKind == 1 ? srLabel(srTab) : "# Từ khoá", st);
            return;
        }
        if (kv != null) kv.setTranslate(trSource(), TR_NAMES[trTarget], trShown.length() > 0 ? "" : null);
        trH.removeCallbacks(trRun);
        if (trSource().trim().length() == 0) { setTrResult(""); return; }
        trH.postDelayed(trRun, 380);
    }

    private void setTrResult(String t) {
        trShown = t;
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.setComposingText(t, 1);
    }

    private void trNextLang() {
        trTarget = (trTarget + 1) % TR_CODES.length;
        Prefs.sp(this).edit().putInt("trt", trTarget).apply();
        if (kv != null) kv.setTranslate(trSource(), TR_NAMES[trTarget], "");
        trH.removeCallbacks(trRun); trH.post(trRun);
    }

    /** Google Dich (giao dien web mien phi, can Internet) */
    private void trFetch() {
        final String src = trSource().trim();
        if (src.length() == 0) return;
        final int seq = ++trSeq;
        final String tl = TR_CODES[trTarget];
        if (kv != null) kv.setTranslate(trSource(), TR_NAMES[trTarget], "…");
        new Thread(new Runnable() { public void run() {
            String out = null, err = null;
            try { out = Translator.fetch(src, tl); }
            catch (Throwable t) { err = t instanceof java.net.UnknownHostException ? "Không có mạng" : "Lỗi dịch"; }
            final String o = out, e = err;
            trH.post(new Runnable() { public void run() {
                if (!trOn || seq != trSeq) return;
                if (o != null) { setTrResult(o); if (kv != null) kv.setTranslate(trSource(), TR_NAMES[trTarget], ""); }
                else if (kv != null) kv.setTranslate(trSource(), TR_NAMES[trTarget], "⚠ " + e);
            }});
        }}, "bskey-translate").start();
    }

    // ================= go vuot =================
    private List<String> swipeAlts;

    @Override public void onGesture(List<float[]> pts, float[][] centers, float keyW) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        Lexicon lex = Lexicon.get();
        if (lex == null) { toast("Đang nạp từ điển…"); return; }
        boolean vi = trOn ? p.vietnamese : vnActive();
        String prev = word.length() > 0 ? word.toLowerCase(Locale.ROOT) : (trOn ? "" : lastWordBefore(ic));
        List<String> c = SwipeDecoder.decode(pts, centers, keyW, vi, prev, lex, udIf(), 5);
        if (c.isEmpty()) return;
        String pick = c.get(0);
        boolean cap = kv != null && kv.getShift() > 0;
        if (kv != null && kv.getShift() == 2) pick = pick.toUpperCase(Locale.ROOT);
        else if (cap) pick = Character.toUpperCase(pick.charAt(0)) + pick.substring(1);
        if (trOn) { trSwipe(pick); return; }
        // tu truoc (dang soan) chot lai; tu moi tu dong cach ra
        commitWord(false);
        CharSequence bc = null;
        try { bc = ic.getTextBeforeCursor(1, 0); } catch (Throwable ignored) { }
        if (bc != null && bc.length() == 1 && (Character.isLetterOrDigit(bc.charAt(0)) || ".,!?;:".indexOf(bc.charAt(0)) >= 0)) ic.commitText(" ", 1);
        setCtxFrom(ic);
        word = pick; raw.setLength(0); rawValid = false; noCorrectThisWord = true; acOrig = null;
        shown = ""; show(ic);
        swipeAlts = new ArrayList<String>();
        for (int i = 1; i < c.size(); i++) {
            String a = c.get(i);
            if (cap) a = Character.toUpperCase(a.charAt(0)) + a.substring(1);
            if (!a.equals(pick)) swipeAlts.add(a);
        }
        pickedSuggestion = false;
        if (kv != null && kv.getShift() == 1) kv.setShift(0);
        updateToolbar();
    }

    @Override public void onStickerClose() { if (stickers != null && stickers.getTab() != StickerPanel.TAB_CLIP) lastPanelTab = stickers.getTab(); closeStickers(); }

    @Override public void onEmoji(String e) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitWord(false);
        ic.commitText(e, 1);
        acOrig = null;
        saveRecent(e);
        SmartIndex.get(this).usedEmoji(e);
        autoClosePanel();
    }

    /** chon xong nhan dan / emoji / ghim -> bang tu thu ve ban phim chu (tat duoc trong Cai dat) */
    private void autoClosePanel() {
        if (p == null || !Prefs.sp(this).getBoolean("panel_autoclose", true)) return;
        echoH.postDelayed(new Runnable() { public void run() { onStickerClose(); } }, 120);
    }

    @Override public void onPanelDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) delete(ic);
    }

    @Override public void onClipPaste(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || t == null) return;
        commitWord(false);
        ic.commitText(t, 1);
        acOrig = null; showingPredictions = false;
        autoClosePanel();
    }

    /** bang ghim: dan roi gui luon. Uu tien hanh dong Gui cua o nhap (ke ca o nhieu dong co nut Gui), khong co thi phim Enter */
    @Override public void onClipSend(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || t == null) return;
        commitWord(false);
        ic.commitText(t, 1);
        acOrig = null; showingPredictions = false;
        EditorInfo ei = getCurrentInputEditorInfo();
        int a = ei == null ? EditorInfo.IME_ACTION_UNSPECIFIED : ei.imeOptions & EditorInfo.IME_MASK_ACTION;
        if (ei != null && ei.actionId != 0 && ei.actionLabel != null) { ic.performEditorAction(ei.actionId); return; }
        if (a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED) { ic.performEditorAction(a); return; }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }

    @Override public void onClipEdit(String t) {
        try {
            Intent i = new Intent(this, ClipEditActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            if (t != null) i.putExtra(ClipEditActivity.EXTRA_TEXT, t);
            clipReturnAt = SystemClock.uptimeMillis();
            startActivity(i);
        } catch (Throwable ignored) { }
    }

    /** dua noi dung bo nho tam hien tai (chu) vao bang ghim */
    private void captureClip() {
        try {
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return;
            if (cd.getDescription() != null && "Nhãn dán".equals(String.valueOf(cd.getDescription().getLabel()))) return;
            ClipData.Item it = cd.getItemAt(0);
            if (it.getUri() != null && it.getText() == null) return;   // anh: khong dua vao bang ghim chu
            CharSequence cs = it.getText() != null ? it.getText() : it.coerceToText(this);
            if (cs != null) ClipStore.get(this).add(cs.toString());
        } catch (Throwable ignored) { }
    }

    @Override public void onStickerImport(int kind) {
        commitWord(false);
        try {
            Intent i = new Intent(this, StickerActivity.class);
            i.setAction(kind == 0 || kind == 4 ? StickerActivity.ACT_CLIP : kind == 1 || kind == 3 ? StickerActivity.ACT_PICK : StickerActivity.ACT_CREATE);
            i.putExtra(StickerActivity.EXTRA_GIF, kind >= 3);
            stickerReturnTab = kind >= 3 ? StickerPanel.TAB_GIF : StickerPanel.TAB_STICKER;
            // KHONG dung NO_HISTORY: man nay mo trinh chon anh roi cho ket qua; NO_HISTORY lam no tu dong
            // ngay khi trinh chon hien -> chon anh xong khong co gi duoc them (loi "chon anh khong them duoc")
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            stickerReturnAt = SystemClock.uptimeMillis();
            startActivity(i);
        } catch (Throwable t) { toast("Không mở được: " + t.getMessage()); }
    }

    @Override public void onStickerEdit(java.io.File f) {
        commitWord(false);
        try {
            Intent i = new Intent(this, StickerActivity.class).setAction(StickerActivity.ACT_EDIT).putExtra(StickerActivity.EXTRA_FILE, f.getName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            stickerReturnAt = SystemClock.uptimeMillis(); stickerReturnTab = StickerPanel.TAB_STICKER;
            startActivity(i);
        } catch (Throwable t) { toast("Không mở được: " + t.getMessage()); }
    }

    /** chen nhan dan: commitContent neu o nhap ho tro, neu khong chep vao bo nho tam */
    @Override public void onSticker(java.io.File f) {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        String mime = StickerStore.mime(f.getName());
        android.net.Uri uri = StickerStore.uri(f);
        SmartIndex.get(this).usedFile(f);   // dem de xep "Hay dung" (khong doi thu tu "Tat ca")
        commitWord(false);
        if (Build.VERSION.SDK_INT >= 25 && ic != null && ei != null && accepts(ei.contentMimeTypes, mime)) {
            try {
                android.view.inputmethod.InputContentInfo info = new android.view.inputmethod.InputContentInfo(uri, new android.content.ClipDescription("Nhãn dán", new String[]{mime}));
                if (ic.commitContent(info, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)) { autoClosePanel(); return; }
            } catch (Throwable ignored) { }
        }
        try {
            if (cm != null) { cm.setPrimaryClip(ClipData.newUri(getContentResolver(), "Nhãn dán", uri)); clipChangedAt = 0; }
            toast("Ô nhập này không nhận ảnh trực tiếp — đã chép, nhấn giữ ô chat → Dán");
        } catch (Throwable t) { toast("Không gửi được nhãn dán"); }
        autoClosePanel();
    }

    static boolean accepts(String[] types, String mime) {
        if (types == null) return false;
        for (String t : types) if (t != null && android.content.ClipDescription.compareMimeTypes(mime, t)) return true;
        return false;
    }

    private void toast(String s) { try { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) { } }

    private void openSettings(boolean update) {
        commitWord(false);
        try {
            Intent i = new Intent(this, SettingsActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (update) i.putExtra("update", true);
            startActivity(i);
        } catch (Throwable ignored) { }
    }

    private void delete(InputConnection ic) {
        if (word.length() > 0) {
            word = word.substring(0, word.length() - 1);
            rawValid = false; raw.setLength(0);
            if (word.length() == 0) { if (direct) replaceShown(ic, ""); else ic.commitText("", 1); shown = ""; resetWord(); }
            else show(ic);
            updateToolbar();
            return;
        }
        pickedSuggestion = false;
        // hoan tac tu sua: xoa ngay sau khi tu dong sua -> tra lai tu goc
        if (acOrig != null && acFixed != null) {
            CharSequence b = ic.getTextBeforeCursor(acFixed.length() + 1, 0);
            String bs = b == null ? "" : b.toString();
            if (bs.equals(acFixed + " ") || bs.equals(acFixed) || bs.endsWith(acFixed)) {
                int n = bs.endsWith(" ") ? acFixed.length() + 1 : acFixed.length();
                ic.deleteSurroundingText(n, 0);
                word = acOrig; raw.setLength(0); rawValid = false; noCorrectThisWord = true;
                shown = ""; show(ic);
                ctxPrev = acPrev;
                if (udIf() != null) { ud.forget(acFixed); ud.learn(acPrev, acOrig, 2); }
                acOrig = null;
                updateToolbar();
                return;
            }
            acOrig = null;
        }
        showingPredictions = false;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) { ic.commitText("", 1); updateToolbar(); return; }
        CharSequence b = ic.getTextBeforeCursor(16, 0);
        if (b == null || b.length() == 0) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); updateToolbar(); return; }
        BreakIterator it = BreakIterator.getCharacterInstance();
        String s = b.toString();
        it.setText(s);
        int end = it.last(), prev = it.previous();
        int n = prev == BreakIterator.DONE ? 1 : end - prev;
        ic.deleteSurroundingText(Math.max(1, n), 0);
        updateToolbar();
        updateShift();
    }

    @Override public void onDeleteWord() {
        if (trOn) { trWord = ""; int i = trBuf.length(); while (i > 0 && trBuf.charAt(i - 1) == ' ') i--; while (i > 0 && trBuf.charAt(i - 1) != ' ') i--; trBuf.setLength(i); trUpdate(); return; }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        acOrig = null;
        if (word.length() > 0) { if (direct) replaceShown(ic, ""); else ic.commitText("", 1); shown = ""; resetWord(); updateToolbar(); return; }
        CharSequence b = ic.getTextBeforeCursor(64, 0);
        if (b == null || b.length() == 0) return;
        int i = b.length();
        while (i > 0 && Character.isWhitespace(b.charAt(i - 1))) i--;
        while (i > 0 && !Character.isWhitespace(b.charAt(i - 1))) i--;
        ic.deleteSurroundingText(b.length() - i, 0);
        showingPredictions = false; updateToolbar();
        updateShift();
    }

    private void enter(InputConnection ic) {
        commitWord(true);
        acOrig = null; showingPredictions = false; updateToolbar();
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei != null) {
            int a = ei.imeOptions & EditorInfo.IME_MASK_ACTION;
            boolean multi = (ei.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
            boolean noAct = (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
            if (multi || noAct) { ic.commitText("\n", 1); updateShift(); return; }
            if (a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED) { ic.performEditorAction(a); return; }
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }

    @Override public void onCursor(int dir) {
        commitWord(false);
        acOrig = null; showingPredictions = false; updateToolbar();
        sendDownUpKeyEvents(dir < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    @Override public void onChip(int action, int index) {
        InputConnection ic = getCurrentInputConnection();
        switch (action) {
            case KeyboardView.A_SUGGEST: {
                if (ic == null || index < 0 || index >= sugValues.size()) return;
                String v = sugValues.get(index);
                if (word.length() == 0 && !showingPredictions) return;
                if (word.length() > 0 && !showingPredictions) {
                    if (direct) { replaceShown(ic, v); shown = ""; ic.commitText(" ", 1); } else ic.commitText(v + " ", 1);
                    if (udIf() != null) ud.learn(ctxPrev, v, v.equals(word) ? 2 : 1);
                } else {
                    ic.commitText(v + " ", 1);
                    if (udIf() != null) ud.learn(ctxPrev, v, 1);
                }
                pushCtx(v);
                resetWord(); acOrig = null; pickedSuggestion = true; lastSpaceAt = 0;
                showingPredictions = suggestOn() && p.predictNext;
                updateToolbar(); updateShift();
                break;
            }
            case KeyboardView.A_LANG: toggleLang(); break;
            case KeyboardView.A_EMOJI: commitWord(false); openPanel(StickerPanel.TAB_EMOJI); break;
            case KeyboardView.A_LEFT: onCursor(-1); break;
            case KeyboardView.A_RIGHT: onCursor(1); break;
            case KeyboardView.A_SETTINGS: openSettings(false); break;
            case KeyboardView.A_UPDATE: openSettings(true); break;
            case KeyboardView.A_HIDE: commitWord(false); requestHideSelf(0); break;
            case KeyboardView.A_OFFER_ADD: offerDismissed = true; if (kv != null) kv.setOffer(null); onStickerImport(0); break;
            case KeyboardView.A_OFFER_NO: offerDismissed = true; clipChangedAt = 0; refreshClip(); break;
            case KeyboardView.A_VOICE: closeTranslate(); openVoice(); break;
            case KeyboardView.A_TRANSLATE: if (trOn) closeTranslate(); else openTranslate(); break;
            case KeyboardView.A_SMART_EMOJI: {
                String e = smartE;
                if (e == null || ic == null) return;
                boolean inWord = word.length() > 0;
                commitWord(false);
                ic.commitText(inWord ? " " + e : e, 1);
                saveRecent(e); SmartIndex.get(this).usedEmoji(e);
                resetWord(); acOrig = null; showingPredictions = false; updateToolbar();
                break;
            }
            case KeyboardView.A_SMART_GIF: {
                String q = smartQ;
                if (q == null) return;
                commitWord(false);
                openPanel(StickerPanel.TAB_GIF);
                if (stickers != null) stickers.show(StickerPanel.TAB_GIF, q);
                break;
            }
            case KeyboardView.A_TR_LANG:
                if (trKind == 1) { srTab = srTab == StickerPanel.TAB_GIF ? StickerPanel.TAB_STICKER : srTab == StickerPanel.TAB_STICKER ? StickerPanel.TAB_EMOJI : StickerPanel.TAB_GIF; trUpdate(); }
                else if (trKind == 0) trNextLang();
                break;
            case KeyboardView.A_TR_CLOSE: if (trKind != 0) finishBar(false); else closeTranslate(); break;
            case KeyboardView.A_ONEHAND: { int v = p.oneHand == 0 ? 2 : 0; p.oneHand = v; Prefs.sp(this).edit().putInt("onehand", v).apply(); applyLayout(); break; }
            case KeyboardView.A_FLOAT: commitWord(false); onLayoutChange(KeyboardView.L_FLOAT, 0, 0); break;
            case KeyboardView.A_STICKER: if (kv != null) { commitWord(false); openPanel(StickerPanel.TAB_GIF); } break;   // mo muc Anh dong truoc
            case KeyboardView.A_ADJUST: if (kv != null) { commitWord(false); kv.setAdjustMode(!kv.isAdjustMode()); } break;
            case KeyboardView.A_CLIP: commitWord(false); openPanel(StickerPanel.TAB_CLIP); break;
            case KeyboardView.A_CLIPCHIP: {
                String c = clipText();
                if (ic != null && c != null && c.length() > 0) { commitWord(false); ic.commitText(c, 1); }
                clipChangedAt = 0; refreshClip();
                break;
            }
        }
    }

    // ================= am thanh & rung =================
    @Override public void onFeedback(int code) {
        try {
            if (p.sound && am != null) {
                int fx = AudioManager.FX_KEYPRESS_STANDARD;
                if (code == KeyboardView.K_SPACE) fx = AudioManager.FX_KEYPRESS_SPACEBAR;
                else if (code == KeyboardView.K_DEL) fx = AudioManager.FX_KEYPRESS_DELETE;
                else if (code == KeyboardView.K_ENTER) fx = AudioManager.FX_KEYPRESS_RETURN;
                am.playSoundEffect(fx, -1);
            }
            if (p.vibrate && vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 29) {
                    VibrationEffect e;
                    if (p.vibStrength == 0) e = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);
                    else if (p.vibStrength == 1) e = VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
                    else e = VibrationEffect.createOneShot(22, 255);
                    vib.vibrate(e);
                } else if (Build.VERSION.SDK_INT >= 26) {
                    vib.vibrate(VibrationEffect.createOneShot(p.vibStrength == 0 ? 8 : p.vibStrength == 1 ? 14 : 24, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vib.vibrate(15);
                }
            }
        } catch (Throwable ignored) { }
    }
}
