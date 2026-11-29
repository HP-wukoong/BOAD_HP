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
public class BsIME extends InputMethodService implements KeyboardView.Listener, StickerPanel.Listener, VoicePanel.Listener {
    /** ket qua tu VoiceActivity (hop thoai he thong) / da cap quyen micro */
    static volatile String pendingVoice;
    static volatile boolean voiceReady;
    private VoicePanel voice;
    private boolean voiceFirst = true;
    private KeyboardView kv;
    private StickerPanel stickers;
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
            if (key == null || key.equals("fx") || key.equals("fy") || key.equals("hpct") || key.equals("tools") || key.equals("recent")) return;
            p = Prefs.load(BsIME.this);
            eng.method = p.method; eng.modernTone = p.modernTone; eng.checkSpelling = p.spell;
            // thiet lap khong lien quan giao dien: khong ve lai ban phim (tranh giat khi go trong Cai dat)
            if (key.startsWith("sc_") || key.startsWith("clip_") || key.startsWith("v") && !key.equals("vi") && !key.startsWith("vib") || key.equals("introsec") || key.equals("learn")
                || key.equals("suggest") || key.equals("autocorrect") || key.equals("addtones") || key.equals("predict") || key.equals("autoupdate")) { if (kv != null) kv.setPrefsQuiet(p); return; }
            if (kv != null) { kv.setPrefs(p); if (key.equals("floating") || key.equals("height") || key.equals("theme") || key.equals("numrow")) applyLayout(); }
            updateLangLabel(false);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        try { Prefs.sp(this).registerOnSharedPreferenceChangeListener(prefL); } catch (Throwable ignored) { }
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        try { if (cm != null) cm.addPrimaryClipChangedListener(clipL); } catch (Throwable ignored) { }
        p = Prefs.load(this);
        ud = UserDict.get(this);
        Lexicon.loadAsync(this, p.modernTone);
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
                p.heightPct = (int) a; kv.setHeightPct(p.heightPct);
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

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        p = Prefs.load(this);
        eng.method = p.method; eng.modernTone = p.modernTone; eng.checkSpelling = p.spell;
        Lexicon.loadAsync(this, p.modernTone);
        resetWord(); acOrig = null; sugValues.clear(); showingPredictions = false;
        if (kv == null) return;
        kv.setPrefs(p);
        applyLayout();
        kv.setRecent(p.recentEmoji.length() == 0 ? new String[0] : p.recentEmoji.split(" "));
        // restarting = ung dung khoi dong lai o nhap (nhieu app chat/WebView lam vay moi khi chen chu):
        // KHONG dong bang giong noi / nhan dan, neu khong se tat micro ngay khi vua chen chu.
        if (stickerReturnAt != 0 && SystemClock.uptimeMillis() - stickerReturnAt < 120000) openPanel(StickerPanel.TAB_STICKER);
        else if (!restarting) closeStickers();
        stickerReturnAt = 0;
        if (!restarting) closeVoice();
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
        int startMode = KeyboardView.M_LETTERS;
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME) {
            fieldVN = false; fieldCompose = false; fieldSuggest = false; fieldLearn = false; startMode = KeyboardView.M_NUM;
        } else if (cls == InputType.TYPE_CLASS_TEXT) {
            boolean pass = v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
            boolean addr = v == InputType.TYPE_TEXT_VARIATION_URI || v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
            if (pass || addr) { fieldVN = false; fieldAutoCap = false; fieldCompose = false; fieldSuggest = false; }
            if (pass) fieldLearn = false;
            if ((t & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) fieldSuggest = false;
        } else if (cls == 0) { fieldSuggest = false; }
        if (Build.VERSION.SDK_INT >= 26 && (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) fieldLearn = false;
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
        commitWord(false);
        if (ud != null) ud.saveIfDirty();
        if (kv != null) kv.exitToolEdit();
        closeVoice();
        super.onFinishInputView(finishing);
    }

    @Override public void onFinishInput() { resetWord(); super.onFinishInput(); }

    @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce);
        if (word.length() > 0 && (ns != ce || ne != ce)) {
            resetWord();
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.finishComposingText();
            sugValues.clear(); showingPredictions = false;
            updateToolbar();
        }
        if (word.length() == 0) updateShift();
    }

    // ================= tien ich =================
    private boolean vnActive() { return p.vietnamese && fieldVN; }
    private boolean suggestOn() { return p.suggest && fieldSuggest; }
    private UserDict udIf() { return p.learn && fieldLearn ? ud : null; }

    private void resetWord() { word = ""; raw.setLength(0); rawValid = true; noCorrectThisWord = false; }

    /** tu (chu cai) ngay truoc con tro, "" neu dau cau / dau dong */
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
        ic.beginBatchEdit();
        ic.deleteSurroundingText(prev.length(), 0);
        ctxPrev = lastWordBefore(ic);
        ic.setComposingText(prev, 1);
        ic.endBatchEdit();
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

    /** chot tu dang soan; correct = ap dung tu sua (khi nhan cach / dau cau / enter) */
    private void commitWord(boolean correct) {
        if (word.length() == 0) return;
        InputConnection ic = getCurrentInputConnection();
        String fin = word;
        String ac = correct ? autocorrectFor(word) : null;
        if (ac != null) fin = ac;
        if (ic != null) ic.commitText(fin, 1);
        if (ac != null) { acOrig = word; acFixed = fin; acPrev = ctxPrev; } else acOrig = null;
        if (udIf() != null) ud.learn(ctxPrev, fin, 1);
        ctxPrev = fin.toLowerCase(Locale.ROOT);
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

    /** Tinh lai thanh goi y (dang go tu / doan tu tiep theo) */
    private void updateToolbar() {
        if (kv == null) return;
        sugValues.clear();
        List<String> labels = new ArrayList<String>();
        int center = -1;
        Lexicon lex = Lexicon.get();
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
        if (showingPredictions) ctxPrev = lastWordBefore(ic);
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
                if (kv != null) kv.setUpdate(info == null ? null : "v" + info.name);
            }
        });
    }

    // ================= su kien phim =================
    @Override public void onChar(char c) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean letter = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
        boolean vniDigit = p.method == VnEngine.VNI && c >= '0' && c <= '9' && word.length() > 0 && vnActive();
        boolean composeEn = !vnActive() && letter && fieldCompose && suggestOn();
        boolean apostrophe = c == '\'' && word.length() > 0 && !vnActive() && fieldCompose;
        if ((vnActive() && (letter || vniDigit)) || composeEn || apostrophe) {
            if (word.length() == 0) {
                acOrig = null;
                // go bu: con tro dung ngay sau mot tu da chot (vd "Hue" -> lui lai go "e" -> "Huê", "s" -> "Huế")
                if (vnActive() && letter && reattach(ic)) { /* word da duoc nap lai */ }
                else ctxPrev = lastWordBefore(ic);
            }
            if (vnActive()) {
                String n = eng.apply(word, c);
                word = n != null ? n : word + c;
            } else word = word + c;
            if (rawValid) raw.append(c);
            pickedSuggestion = false;
            if (word.length() > 30) commitWord(false); else ic.setComposingText(word, 1);
            updateToolbar();
            return;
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
        InputConnection ic = getCurrentInputConnection();
        switch (code) {
            case KeyboardView.K_DEL: if (ic != null) delete(ic); break;
            case KeyboardView.K_ENTER: if (ic != null) enter(ic); break;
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
    private void openVoice() {
        if (voice == null) return;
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

    @Override public void onStickerClose() { if (stickers != null && stickers.getTab() != StickerPanel.TAB_CLIP) lastPanelTab = stickers.getTab(); closeStickers(); }

    @Override public void onEmoji(String e) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitWord(false);
        ic.commitText(e, 1);
        acOrig = null;
        saveRecent(e);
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
            i.setAction(kind == 0 ? StickerActivity.ACT_CLIP : kind == 1 ? StickerActivity.ACT_PICK : StickerActivity.ACT_CREATE);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            stickerReturnAt = SystemClock.uptimeMillis();
            startActivity(i);
        } catch (Throwable t) { toast("Không mở được: " + t.getMessage()); }
    }

    /** chen nhan dan: commitContent neu o nhap ho tro, neu khong chep vao bo nho tam */
    @Override public void onSticker(java.io.File f) {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        String mime = StickerStore.mime(f.getName());
        android.net.Uri uri = StickerStore.uri(f);
        StickerStore.touch(f);
        commitWord(false);
        if (Build.VERSION.SDK_INT >= 25 && ic != null && ei != null && accepts(ei.contentMimeTypes, mime)) {
            try {
                android.view.inputmethod.InputContentInfo info = new android.view.inputmethod.InputContentInfo(uri, new android.content.ClipDescription("Nhãn dán", new String[]{mime}));
                if (ic.commitContent(info, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)) return;
            } catch (Throwable ignored) { }
        }
        try {
            if (cm != null) { cm.setPrimaryClip(ClipData.newUri(getContentResolver(), "Nhãn dán", uri)); clipChangedAt = 0; }
            toast("Ô nhập này không nhận ảnh trực tiếp — đã chép, nhấn giữ ô chat → Dán");
        } catch (Throwable t) { toast("Không gửi được nhãn dán"); }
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
            if (word.length() == 0) { ic.commitText("", 1); resetWord(); }
            else ic.setComposingText(word, 1);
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
                ic.setComposingText(word, 1);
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
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        acOrig = null;
        if (word.length() > 0) { ic.commitText("", 1); resetWord(); updateToolbar(); return; }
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
                    ic.commitText(v + " ", 1);
                    if (udIf() != null) ud.learn(ctxPrev, v, v.equals(word) ? 2 : 1);
                } else {
                    ic.commitText(v + " ", 1);
                    if (udIf() != null) ud.learn(ctxPrev, v, 1);
                }
                ctxPrev = v.toLowerCase(Locale.ROOT);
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
            case KeyboardView.A_VOICE: openVoice(); break;
            case KeyboardView.A_FLOAT: commitWord(false); onLayoutChange(KeyboardView.L_FLOAT, 0, 0); break;
            case KeyboardView.A_STICKER: if (kv != null) { commitWord(false); openPanel(lastPanelTab); } break;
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
