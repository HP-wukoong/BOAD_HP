package vn.hp.bskey;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

public class SettingsActivity extends Activity {
    private SharedPreferences sp;
    private LinearLayout root;
    private TextView status;
    private float d;
    private static final int BG = 0xFF05060F, TXT = 0xFFF1F4F7, SUB = 0xFF9AA6C0;
    private SkUi.FxLayer layer;
    private SkUi.FxPad fxPad;
    private ScrollView scroll;
    private Typeface lex, tech;
    private int acc;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = Prefs.sp(this);
        if (!sp.contains("fxl")) { Prefs pr = Prefs.load(this); sp.edit().putInt("fxl", pr.fxLetter).putInt("fxf", pr.fxFunc).apply(); }
        d = getResources().getDisplayMetrics().density;
        if (android.os.Build.VERSION.SDK_INT >= 21) { getWindow().setStatusBarColor(0xFF05060F); getWindow().setNavigationBarColor(0xFF05060F); }
        try { lex = Typeface.createFromAsset(getAssets(), "Lexend.ttf"); tech = Typeface.createFromAsset(getAssets(), "Orbitron.ttf"); } catch (Throwable t) { lex = Typeface.DEFAULT; tech = Typeface.DEFAULT_BOLD; }
        build();
    }

    @Override protected void onResume() { super.onResume(); updateStatus(); checkUpdate(false); }

    private TextView updStatus;
    private SkUi.Button updBtn;
    private Updater.Info updInfo;
    private boolean downloading;

    private void checkUpdate(final boolean force) {
        if (updStatus == null) return;
        if (force) updStatus.setText("Đang kiểm tra…");
        Updater.check(this, force, new Updater.Callback() { public void done(Updater.Info i) {
            updInfo = i;
            if (downloading) return;
            if (i == null) { updStatus.setText("✅ Đang dùng bản mới nhất (v" + Updater.currentName(SettingsActivity.this) + ")"); updBtn.setText("Kiểm tra cập nhật"); }
            else {
                updStatus.setText("⬆ Có bản mới v" + i.name + (i.notes.length() > 0 ? "\n" + i.notes : ""));
                updBtn.setText("Tải & cài v" + i.name);
                if (getIntent() != null && getIntent().getBooleanExtra("update", false)) { getIntent().removeExtra("update"); onUpdateClick(); }
            }
        }});
    }

    private void onUpdateClick() {
        if (downloading) return;
        if (updInfo == null) { checkUpdate(true); return; }
        if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            updStatus.setText("Hãy cho phép \"Cài ứng dụng không rõ nguồn\" cho Bàn phím BS Việt, rồi quay lại nhấn Tải & cài.");
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + getPackageName()))); } catch (Throwable ignored) { }
            return;
        }
        downloading = true;
        updBtn.setText("Đang tải…");
        Updater.downloadAndInstall(this, updInfo, new Updater.Progress() {
            public void progress(int pct) { updStatus.setText("Đang tải v" + updInfo.name + (pct >= 0 ? " … " + pct + "%" : " …")); }
            public void finished(String error) {
                downloading = false;
                if (error != null) { updStatus.setText("❌ Tải/cài lỗi: " + error); updBtn.setText("Thử lại"); }
                else { updStatus.setText("Đang cài v" + updInfo.name + " — xác nhận nếu hệ thống hỏi."); updBtn.setText("Tải & cài lại"); }
            }
        });
    }

    private int dp(float v) { return (int) (v * d); }

    private void build() {
        acc = Prefs.ACCENTS[Math.max(0, Math.min(Prefs.ACCENTS.length - 1, sp.getInt("accent", 0)))];
        FrameLayout frame = new FrameLayout(this);
        frame.addView(new SkUi.LiquidBg(this), new FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this);
        scroll = sv;
        sv.setId(0x7f0b0101);   // co id -> giu vi tri cuon khi doi mau nhan (recreate)
        sv.setFitsSystemWindows(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipChildren(false);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(22), dp(16), dp(48));
        root.setClipChildren(false);
        // giu tieu diem o khung goc: o nhap khong tu chiem tieu diem -> trang khong tu cuon/nhay khi doi lua chon
        root.setFocusableInTouchMode(true);
        root.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        sv.addView(root);
        frame.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        layer = new SkUi.FxLayer(this);
        frame.addView(layer, new FrameLayout.LayoutParams(-1, -1));

        // ---- dau trang ----
        TextView logo = new TextView(this);
        logo.setText("BS·VIỆT"); logo.setTextSize(34); logo.setTypeface(tech, Typeface.BOLD); logo.setLetterSpacing(0.08f);
        logo.getPaint().setShader(new LinearGradient(0, 0, dp(260), 0, new int[]{0xFF00E5FF, 0xFFB14BFF, 0xFFFF3DAA}, null, Shader.TileMode.CLAMP));
        logo.setShadowLayer(dp(14), 0, 0, 0x8800E5FF);
        root.addView(logo);
        TextView sub = tv("Bàn phím Việt · English · phong cách Black Shark", 13, SUB, false); root.addView(sub);
        LinearLayout chips = new LinearLayout(this); chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.addView(pill("v" + Updater.currentName(this), 0xFF00E5FF));
        status = pill("…", 0xFF3DFFB0); chips.addView(status);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2); cl.topMargin = dp(8);
        root.addView(chips, cl);

        // ---- cap nhat ----
        LinearLayout up = card("Cập nhật", "⟳");
        updStatus = tv("Đang kiểm tra bản mới…", 14, TXT, false); up.addView(updStatus);
        updBtn = primary("Kiểm tra cập nhật", "pon", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) { onUpdateClick(); } });
        up.addView(updBtn, full(10));
        up.addView(toggle("Tự kiểm tra bản mới (nút ⬆ trên bàn phím)", "autoupdate", true));
        up.addView(tv("Nguồn: " + Updater.REPO_URL, 11, SUB, false));

        // ---- kich hoat ----
        LinearLayout st = card("Kích hoạt", "⚡");
        LinearLayout row = hrow();
        row.addView(secondary("① Bật bàn phím", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
        }}), weight(0));
        row.addView(secondary("② Chọn mặc định", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }}), weight(dp(10)));
        st.addView(row, full(4));

        // ---- go tieng Viet ----
        LinearLayout g = card("Gõ tiếng Việt", "Ă");
        g.addView(toggle("Bật tiếng Việt (tắt = English)", "vi", true));
        g.addView(choice("Kiểu gõ", "method", new String[]{"Telex", "VNI"}, 0));
        g.addView(toggle("Đặt dấu kiểu mới (hoà, khoẻ, thuý)", "modern", true));
        g.addView(toggle("Kiểm tra chính tả — chỉ bỏ dấu khi đúng âm tiết", "spell", true));
        g.addView(tv("Gõ bù: lỡ cách ra rồi lùi con trỏ về sau chữ, gõ tiếp vẫn thêm dấu được (Hue → e → Huê → s → Huế).", 12, SUB, false));
        g.addView(tv("Telex: aa=â aw=ă ee=ê oo=ô ow=ơ uw=ư dd=đ · s sắc f huyền r hỏi x ngã j nặng z xoá dấu\nVNI: 1 sắc 2 huyền 3 hỏi 4 ngã 5 nặng 6 mũ 7 móc 8 trăng 9 đ 0 xoá", 12, SUB, false));

        // ---- goi y ----
        LinearLayout sg = card("Gợi ý & tự sửa", "✦");
        sg.addView(toggle("Hiện gợi ý từ", "suggest", true));
        sg.addView(toggle("Tự sửa lỗi khi nhấn cách (xoá ngay để hoàn tác)", "autocorrect", true));
        sg.addView(toggle("Tự thêm dấu (khong → không)", "addtones", true));
        sg.addView(toggle("Gợi ý từ tiếp theo", "predict", true));
        sg.addView(toggle("Học từ của tôi (lưu trên máy)", "learn", true));
        final TextView learned = tv("Đã học: " + UserDict.get(this).size() + " từ", 12, SUB, false);
        sg.addView(learned);
        sg.addView(secondary("Xoá dữ liệu đã học", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            UserDict.get(SettingsActivity.this).clear(); learned.setText("Đã học: 0 từ");
        }}), wrap(6));

        // ---- nhan dan ----
        LinearLayout sk = card("Emoji · Nhãn dán", "☺");
        final TextView cnt = tv("", 12, SUB, false);
        cnt.setText("Đang có " + StickerStore.list(this).size() + " nhãn dán. Trên bàn phím: nút ☺ mở bảng Emoji / Nhãn dán; nút bảng ghim (riêng) mở lịch sử đã chép (nhấn giữ để ghim hoặc xoá).");
        sk.addView(cnt);
        LinearLayout r2 = hrow();
        r2.addView(secondary("🖼 Thư viện", stickerTap(StickerActivity.ACT_PICK)), weight(0));
        r2.addView(secondary("📋 Bộ nhớ tạm", stickerTap(StickerActivity.ACT_CLIP)), weight(dp(8)));
        sk.addView(r2, full(4));
        SkUi.Button create = primary("Tạo nhãn dán có chữ", "kachi", stickerTap(StickerActivity.ACT_CREATE));
        sk.addView(create, full(10));
        sk.addView(tv("Lấy sticker từ bình luận Facebook/Zalo/Messenger: nhấn giữ ảnh → Sao chép (hoặc Sao chép liên kết ảnh) → 📋; hoặc Chia sẻ ảnh → \"Lưu nhãn dán BS\". GIF/WebP động giữ nguyên chuyển động.", 12, SUB, false));

        // ---- ban phim ----
        LinearLayout k = card("Bàn phím", "⌨");
        k.addView(toggle("Hàng số riêng", "numrow", false));
        k.addView(choice("Chiều cao", "height", new String[]{"Thấp", "Vừa", "Cao"}, 1));
        k.addView(toggle("Bàn phím nổi (nút ⧉ trên bàn phím để bật nhanh)", "floating", false));
        k.addView(secondary("Đặt lại chiều cao & vị trí", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().putInt("hpct", 100).putInt("fx", -1).putInt("fy", -1).apply();
            android.widget.Toast.makeText(SettingsActivity.this, "Đã đặt lại", android.widget.Toast.LENGTH_SHORT).show();
        }}), wrap(6));
        k.addView(toggle("Tự viết hoa đầu câu", "autocap", true));
        k.addView(toggle("Nhấn đúp dấu cách → dấu chấm", "dsp", true));
        k.addView(toggle("Bong bóng phóng to khi nhấn", "preview", false));
        k.addView(tv("Nhấn giữ một biểu tượng trên thanh công cụ rồi kéo để đổi chỗ, hoặc kéo xuống khay để thay bằng công cụ khác.", 12, SUB, false));
        k.addView(tv("🎤 Gõ bằng giọng nói: chạm nút micro trên thanh công cụ, nói liên tục — chữ hiện trực tiếp; đổi Tiếng Việt / English ngay trên bảng. Lần đầu cần cho phép micro.", 12, SUB, false));
        k.addView(tv("Giữ phím chữ để lấy ký tự đặc biệt kiểu Gboard (q→%  a→@  z→* …) hoặc dấu tiếng Việt.", 12, SUB, false));

        // ---- hieu ung ----
        LinearLayout e = card("Hiệu ứng & giao diện", "✺");
        e.addView(choice("Giao diện", "theme", new String[]{"Bộ phím HP (ảnh)", "Black Shark (vẽ)", "Tối đơn giản", "Sáng"}, 0));
        fxPad = new SkUi.FxPad(this, lex);
        e.addView(fxChoice("Hiệu ứng phím chữ", "fxl", 0, true));
        e.addView(fxChoice("Hiệu ứng phím chức năng & space", "fxf", 1, false));
        e.addView(fxPad, full(8));
        e.addView(tv("Phối tuỳ ý, vd: chữ = Sấm sét, space/chức năng = Ma pháp trận.", 12, SUB, false));
        e.addView(choice("Màu nhấn", "accent", Prefs.ACCENT_NAMES, 0));
        e.addView(toggle("Bật hiệu ứng nhấn phím", "glow", true));
        e.addView(toggle("Hiệu ứng mở bàn phím", "intro", true));
        e.addView(introSeconds());
        e.addView(toggle("Dải đèn RGB khi gõ", "rgb", false));
        e.addView(toggle("Âm thanh phím", "sound", true));
        e.addView(toggle("Rung phím", "vib", true));
        e.addView(choice("Độ rung", "vibs", new String[]{"Nhẹ", "Vừa", "Mạnh"}, 1));

        // ---- thu go ----
        LinearLayout tr = card("Thử gõ", "✎");
        EditText et = new EditText(this);
        et.setTextColor(TXT); et.setHintTextColor(SUB); et.setHint("Vieejt Nam → Việt Nam"); et.setTypeface(lex);
        et.setBackground(glass(dp(14), 0x22FFFFFF, 0x10FFFFFF)); et.setPadding(dp(14), dp(12), dp(14), dp(12));
        tr.addView(et, full(4));
        tr.addView(tv("Mẹo: vuốt phím cách để di chuyển con trỏ · vuốt trái ⌫ xoá cả từ · giữ dấu phẩy mở emoji · giữ 🌐 hoặc phím cách để đổi bàn phím.", 12, SUB, false));
        root.addView(tv("Nút & hiệu ứng: Sakuga VFX (MIT) — Justin Finkelman", 11, 0x66FFFFFF, false));
        setContentView(frame);
        root.requestFocus();
    }

    /** cham ra ngoai o nhap -> bo tieu diem + an ban phim (tranh ScrollView keo ve o nhap) */
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            View f = getCurrentFocus();
            if (f instanceof EditText) {
                android.graphics.Rect r = new android.graphics.Rect();
                f.getGlobalVisibleRect(r);
                if (!r.contains((int) ev.getRawX(), (int) ev.getRawY())) {
                    int y = scroll != null ? scroll.getScrollY() : 0;
                    f.clearFocus(); root.requestFocus();
                    if (scroll != null) scroll.scrollTo(0, y);
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    /** chon hieu ung: bam xoay vong (Tat o cuoi) va chay thu ngay tren o mau */
    private View fxChoice(String label, final String key, int def, final boolean letter) {
        LinearLayout r = hrow(); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(6), 0, dp(6));
        r.addView(tv(label, 15, TXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        final int[] cur = {Prefs.clampFx(sp.getInt(key, def))};
        final SkUi.Button b = secondary(Prefs.FX_NAMES[cur[0]] + "  ›", null);
        b.onTap = new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) {
            int pos = 0;
            for (int i = 0; i < Prefs.FX_ORDER.length; i++) if (Prefs.FX_ORDER[i] == cur[0]) pos = i;
            cur[0] = Prefs.FX_ORDER[(pos + 1) % Prefs.FX_ORDER.length];
            sp.edit().putInt(key, cur[0]).commit();
            bb.setText(Prefs.FX_NAMES[cur[0]] + "  ›");
            bb.requestLayout();
            if (fxPad != null) fxPad.demo(letter);
        }};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(b, lp);
        return r;
    }

    private SkUi.Button.OnTap stickerTap(final String action) {
        return new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            try { Intent i = new Intent(SettingsActivity.this, StickerActivity.class); i.setAction(action); startActivity(i); } catch (Throwable ignored) { }
        }};
    }

    private View introSeconds() {
        LinearLayout r = hrow(); r.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = tv("Tốc độ hiệu ứng mở (giây)", 15, TXT, false);
        r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setSingleLine(true); et.setTextColor(TXT); et.setTypeface(tech); et.setTextSize(15); et.setGravity(Gravity.CENTER);
        et.setBackground(glass(dp(12), 0x33FFFFFF, 0x14FFFFFF));
        et.setPadding(dp(8), dp(8), dp(8), dp(8));
        float cur = Prefs.clampSec(sp.getFloat("introsec", 0.005f));
        et.setText(fmt(cur));
        final TextView hint = tv("", 11, SUB, false);
        hint.setText(hintFor(cur));
        et.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) {
                try {
                    float v = Float.parseFloat(e.toString().replace(',', '.').trim());
                    if (v > 0 && v <= 10) { sp.edit().putFloat("introsec", v).apply(); hint.setText(hintFor(v)); et.setTextColor(TXT); }
                    else { hint.setText("Nhập từ 0.001 đến 10 giây"); et.setTextColor(0xFFFF6B8A); }
                } catch (Throwable t) { hint.setText("Số không hợp lệ (vd 0.005 hoặc 1.05)"); et.setTextColor(0xFFFF6B8A); }
            }
        });
        r.addView(et, new LinearLayout.LayoutParams(dp(96), dp(44)));
        TextView s2 = tv(" s", 14, SUB, false); r.addView(s2);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.addView(r, full(6)); box.addView(hint);
        return box;
    }

    private static String fmt(float v) {
        String s = String.format(java.util.Locale.US, "%.3f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) s = s.substring(0, s.length() - 1);
        return s;
    }
    private static String hintFor(float v) {
        return v < 0.05f ? "Gần như mở ngay (mặc định 0.005 s). Nhập 1.05 để xem trọn hiệu ứng nạp năng lượng → mở cửa."
            : v < 0.6f ? "Nhanh" : v <= 1.5f ? "Chuẩn như video gốc (1.05 s)" : "Chậm, xem rõ từng pha";
    }

    private TextView pill(String s, int col) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(11); t.setTextColor(col); t.setTypeface(tech);
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable g = new GradientDrawable(); g.setColor((col & 0x00FFFFFF) | 0x1F000000); g.setStroke(dp(1), (col & 0x00FFFFFF) | 0x88000000); g.setCornerRadius(dp(20));
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(8); t.setLayoutParams(lp);
        return t;
    }

    private GradientDrawable glass(int radius, int top, int bottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        g.setCornerRadius(radius); g.setStroke(dp(1), 0x40FFFFFF);
        return g;
    }

    private LinearLayout.LayoutParams full(int top) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(top); return lp; }
    private LinearLayout.LayoutParams wrap(int top) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(top); return lp; }
    private LinearLayout.LayoutParams weight(int left) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = left; return lp; }
    private LinearLayout hrow() { LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setClipChildren(false); return r; }

    private SkUi.Button primary(String text, String word, SkUi.Button.OnTap tap) {
        SkUi.Button b = new SkUi.Button(this, text, true, lex); b.layer = layer; b.word = word; b.onTap = tap; return b;
    }
    private SkUi.Button secondary(String text, SkUi.Button.OnTap tap) {
        SkUi.Button b = new SkUi.Button(this, text, false, lex); b.layer = layer; b.onTap = tap; return b;
    }

    private void updateStatus() {
        if (status == null) return;
        boolean enabled = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            List<InputMethodInfo> l = imm.getEnabledInputMethodList();
            for (InputMethodInfo i : l) if (i.getPackageName().equals(getPackageName())) enabled = true;
        }
        String cur = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean selected = cur != null && cur.startsWith(getPackageName() + "/");
        status.setText(!enabled ? "⚠ CHƯA BẬT" : selected ? "● ĐANG DÙNG" : "◐ ĐÃ BẬT · CHƯA CHỌN");
        int col = !enabled ? 0xFFFF6B8A : selected ? 0xFF3DFFB0 : 0xFFFFC94A;
        status.setTextColor(col);
        GradientDrawable g = new GradientDrawable(); g.setColor((col & 0x00FFFFFF) | 0x1F000000); g.setStroke(dp(1), (col & 0x00FFFFFF) | 0x88000000); g.setCornerRadius(dp(20));
        status.setBackground(g);
    }

    private TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(lex, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setPadding(0, dp(4), 0, dp(4));
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    /** the kinh mo (glass) voi tieu de + bieu tuong phat sang */
    private LinearLayout card(String title, String icon) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(12), dp(16), dp(16));
        c.setClipChildren(false);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x2AFFFFFF, 0x0EFFFFFF, 0x18FFFFFF});
        bg.setCornerRadius(dp(26)); bg.setStroke(dp(1), 0x3DFFFFFF);
        c.setBackground(bg);
        if (android.os.Build.VERSION.SDK_INT >= 21) c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(16);
        root.addView(c, lp);
        LinearLayout h = hrow(); h.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = new TextView(this); ic.setText(icon); ic.setTextSize(15); ic.setTextColor(0xFF05060F); ic.setGravity(Gravity.CENTER);
        GradientDrawable ib = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF00E5FF, acc}); ib.setCornerRadius(dp(10));
        ic.setBackground(ib);
        if (android.os.Build.VERSION.SDK_INT >= 21) ic.setElevation(dp(4));
        h.addView(ic, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView t = tv(title.toUpperCase(java.util.Locale.ROOT), 14, 0xFFFFFFFF, true); t.setTypeface(tech, Typeface.BOLD); t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2); tl.leftMargin = dp(10);
        h.addView(t, tl);
        c.addView(h);
        View line = new View(this);
        line.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{(acc & 0x00FFFFFF) | 0xAA000000, 0x00FFFFFF}));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, dp(1)); ll.topMargin = dp(10); ll.bottomMargin = dp(4);
        c.addView(line, ll);
        return c;
    }

    private View toggle(String label, final String key, boolean def) {
        LinearLayout r = hrow(); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(6), 0, dp(6));
        TextView t = tv(label, 15, TXT, false);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        final SkUi.Toggle tg = new SkUi.Toggle(this, sp.getBoolean(key, def));
        tg.layer = layer; tg.accent = acc;
        tg.onChange = new SkUi.Toggle.OnChange() { public void change(boolean on) { sp.edit().putBoolean(key, on).apply(); } };
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(tg, lp);
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { tg.flip(); } });
        return r;
    }

    /** Nut sakuga phu xoay vong qua cac lua chon */
    private View choice(final String label, final String key, final String[] items, int def) {
        LinearLayout r = hrow(); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(6), 0, dp(6));
        r.addView(tv(label, 15, TXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        final int[] cur = {Math.max(0, Math.min(items.length - 1, sp.getInt(key, def)))};
        final SkUi.Button b = secondary(items[cur[0]] + "  ›", null);
        b.onTap = new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) {
            cur[0] = (cur[0] + 1) % items.length;
            sp.edit().putInt(key, cur[0]).apply();
            bb.setText(items[cur[0]] + "  ›");
            bb.requestLayout();
            if (key.equals("accent")) bb.postDelayed(new Runnable() { public void run() { recreate(); } }, 350);
        }};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(b, lp);
        return r;
    }
}
