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

    @Override protected void onResume() { super.onResume(); updateStatus(); checkUpdate(true); refreshPerms(); refreshVosk(); }

    private TextView updStatus;
    private SkUi.Button updBtn;
    private Updater.Info updInfo;
    private boolean downloading, autoTried;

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
                boolean ask = getIntent() != null && getIntent().getBooleanExtra("update", false);
                if (ask) getIntent().removeExtra("update");
                // tu tai & cai khi mo Cai dat (neu da cho phep cai ung dung)
                boolean auto = !autoTried && sp.getBoolean("autoupdate", true)
                    && (android.os.Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls());
                if (ask || auto) { autoTried = true; onUpdateClick(); }
            }
        }});
    }

    private void onUpdateClick() {
        if (downloading) return;
        if (updInfo == null) { checkUpdate(true); return; }
        if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            updStatus.setText("Hãy cho phép \"Cài ứng dụng không rõ nguồn\" cho GBOAD HP, rồi quay lại nhấn Tải & cài.");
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
        logo.setText("GBOAD HP"); logo.setTextSize(34); logo.setTypeface(tech, Typeface.BOLD); logo.setLetterSpacing(0.08f);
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

        // ---- cap quyen ----
        LinearLayout pm = card("Cấp quyền", "🔑");
        pm.addView(tv("Bật các quyền để mọi tính năng chạy tốt. Chạm công tắc để cấp; muốn tắt quyền đã cấp, công tắc sẽ mở trang quyền của hệ thống.", 12, SUB, false));
        pm.addView(permRow("Micro", "Gõ bằng giọng nói", new Check() { public boolean ok() { return VoicePanel.hasMic(SettingsActivity.this); } }, new Runnable() { public void run() {
            if (!VoicePanel.hasMic(SettingsActivity.this) && android.os.Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 7);
            else openAppDetails(getPackageName());
        }}));
        pm.addView(permRow("Micro của ứng dụng nhận giọng", "Google / Speech Services cũng cần quyền micro", new Check() { public boolean ok() { return VoiceEngine.svcHasMic(SettingsActivity.this, firstSvc()); } }, new Runnable() { public void run() {
            VoiceEngine.Svc s = firstSvc(); if (s != null && s.pkg() != null) openAppDetails(s.pkg());
        }}));
        pm.addView(permRow("Cài bản cập nhật", "Tự tải & cài phiên bản mới", new Check() { public boolean ok() {
            return android.os.Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls(); } }, new Runnable() { public void run() {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + getPackageName()))); } catch (Throwable t) { openAppDetails(getPackageName()); }
        }}));
        pm.addView(permRow("Không giới hạn pin", "Giữ bảng ghim & bàn phím không bị hệ thống tắt (vivo/OriginOS)", new Check() { public boolean ok() {
            if (android.os.Build.VERSION.SDK_INT < 23) return true;
            android.os.PowerManager pw = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pw != null && pw.isIgnoringBatteryOptimizations(getPackageName()); } }, new Runnable() { public void run() {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 23 && !perms.get(3).ok()) startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + getPackageName())));
                else startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Throwable t) { openAppDetails(getPackageName()); }
        }}));
        pm.addView(permRow("Bàn phím đã bật", "Bật trong Cài đặt › Bàn phím", new Check() { public boolean ok() { return imeEnabled(); } }, new Runnable() { public void run() {
            try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
        }}));
        pm.addView(permRow("Là bàn phím mặc định", "Chọn GBOAD HP khi gõ", new Check() { public boolean ok() { return imeSelected(); } }, new Runnable() { public void run() {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE); if (imm != null) imm.showInputMethodPicker();
        }}));

        // ---- giong noi ----
        buildVoiceCard();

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

        // ---- go tat ----
        LinearLayout sc = card("Gõ tắt", "⚡");
        sc.addView(toggle("Bật gõ tắt (bung khi nhấn cách, xoá ngay để hoàn tác)", "sc_on", true));
        sc.addView(toggle("Dùng bộ có sẵn: ko→không, dc→được, bn→bạn, ntn→như thế nào…", "sc_builtin", true));
        sc.addView(tv("Gõ tắt của tôi — mỗi dòng: tắt = đầy đủ", 13, TXT, false));
        final EditText scEt = new EditText(this);
        scEt.setText(sp.getString("sc_user", "")); scEt.setHint("vd:\nbsv = GBOAD HP\nđcv = địa chỉ của tôi…");
        scEt.setTextColor(TXT); scEt.setHintTextColor(SUB); scEt.setTypeface(lex); scEt.setMinLines(3); scEt.setGravity(Gravity.TOP);
        scEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        scEt.setBackground(glass(dp(14), 0x22FFFFFF, 0x10FFFFFF)); scEt.setPadding(dp(14), dp(10), dp(14), dp(10));
        scEt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a1, int b1, int c1) { }
            public void onTextChanged(CharSequence s, int a1, int b1, int c1) { }
            public void afterTextChanged(Editable e) { sp.edit().putString("sc_user", e.toString()).apply(); }
        });
        sc.addView(scEt, full(4));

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
        sk.addView(tv("Lấy sticker từ bình luận Facebook/Zalo/Messenger: nhấn giữ ảnh → Sao chép (hoặc Sao chép liên kết ảnh) → 📋; hoặc Chia sẻ ảnh → \"Lưu nhãn dán GBOAD HP\". GIF/WebP động giữ nguyên chuyển động.", 12, SUB, false));

        // ---- ban phim ----
        LinearLayout k = card("Bàn phím", "⌨");
        k.addView(toggle("Gõ vuốt (vuốt qua các chữ: k-h-o-n-g → không)", "swipe", true));
        k.addView(toggle("Hiện vệt vuốt phát sáng", "swipetrail", true));
        k.addView(choice("Chế độ một tay", "onehand", new String[]{"Tắt", "Bên trái", "Bên phải"}, 0));
        k.addView(tv("Dịch nhanh: nút 文A trên thanh công cụ (hoặc kéo từ khay) → gõ tiếng Việt, chữ đã dịch hiện thẳng vào ô chat; chạm \"→ Anh ⇆\" để đổi ngôn ngữ đích, Enter/✕ để xong. Cần Internet.", 12, SUB, false));
        k.addView(toggle("Hàng số riêng", "numrow", false));
        k.addView(choice("Chiều cao", "height", new String[]{"Thấp", "Vừa", "Cao"}, 1));
        k.addView(toggle("Bàn phím nổi (nút ⧉ trên bàn phím để bật nhanh)", "floating", false));
        k.addView(secondary("Đặt lại chiều cao & vị trí", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().putInt("hpct", 100).putInt("fx", -1).putInt("fy", -1).apply();
            android.widget.Toast.makeText(SettingsActivity.this, "Đã đặt lại", android.widget.Toast.LENGTH_SHORT).show();
        }}), wrap(6));
        k.addView(toggle("Bảng ghim: không lưu mã OTP / PIN (4–8 chữ số)", "clip_otp", true));
        k.addView(toggle("Bảng ghim: tự xoá mục chưa ghim sau 1 giờ", "clip_expire", false));
        k.addView(toggle("Tự viết hoa đầu câu", "autocap", true));
        k.addView(toggle("Chế độ tương thích (gõ không gạch chân) — bật nếu app nào gõ tiếng Việt bị lỗi", "compat", false));
        k.addView(toggle("Nhấn đúp dấu cách → dấu chấm", "dsp", true));
        k.addView(toggle("Bong bóng phóng to khi nhấn", "preview", false));
        k.addView(tv("Thanh công cụ có 2 trang: vuốt trái/phải trên thanh để chuyển. Nhấn giữ một biểu tượng rồi kéo để đổi chỗ, kéo xuống trang 2, hoặc thả vào ô ?123, #+=, VI/EN ở hàng dưới để gán công cụ.", 12, SUB, false));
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
        final SkUi.Button b = secondary(Prefs.FX_NAMES[cur[0]] + "  ▾", null);
        final String lab = label;
        b.onTap = new SkUi.Button.OnTap() { public void tap(final SkUi.Button bb) {
            final String[] names = new String[Prefs.FX_ORDER.length];
            int pos = 0;
            for (int i = 0; i < names.length; i++) { names[i] = Prefs.FX_NAMES[Prefs.FX_ORDER[i]]; if (Prefs.FX_ORDER[i] == cur[0]) pos = i; }
            pickList(lab, names, pos, new OnPick() { public void pick(int i) {
                cur[0] = Prefs.FX_ORDER[i];
                sp.edit().putInt(key, cur[0]).commit();
                bb.setText(Prefs.FX_NAMES[cur[0]] + "  ▾");
                bb.requestLayout();
                if (fxPad != null) fxPad.demo(letter);
            }});
        }};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(b, lp);
        return r;
    }

    // ================= cap quyen =================
    interface Check { boolean ok(); }
    private final java.util.List<Check> perms = new java.util.ArrayList<Check>();
    private final java.util.List<SkUi.Toggle> permToggles = new java.util.ArrayList<SkUi.Toggle>();

    private View permRow(String label, String desc, final Check chk, final Runnable act) {
        LinearLayout r = hrow(); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(6), 0, dp(6));
        LinearLayout tx = new LinearLayout(this); tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(tv(label, 15, TXT, false));
        TextView dsc = tv(desc, 11, SUB, false); dsc.setPadding(0, 0, 0, 0); tx.addView(dsc);
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));
        boolean ok = false; try { ok = chk.ok(); } catch (Throwable ignored) { }
        final SkUi.Toggle tg = new SkUi.Toggle(this, ok);
        tg.layer = layer; tg.accent = acc;
        tg.onChange = new SkUi.Toggle.OnChange() { public void change(boolean on) {
            act.run();
            tg.postDelayed(new Runnable() { public void run() { refreshPerms(); } }, 700);
        }};
        perms.add(chk); permToggles.add(tg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(tg, lp);
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { tg.flip(); } });
        return r;
    }

    private void refreshPerms() {
        for (int i = 0; i < perms.size(); i++) { boolean ok = false; try { ok = perms.get(i).ok(); } catch (Throwable ignored) { } permToggles.get(i).set(ok); }
        refreshVoice();
    }

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) { refreshPerms(); if (pendingTest && VoicePanel.hasMic(this)) { pendingTest = false; voiceTest(); } }

    private void openAppDetails(String pkg) {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + pkg))); } catch (Throwable ignored) { }
    }

    private boolean imeEnabled() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return false;
        for (InputMethodInfo i : imm.getEnabledInputMethodList()) if (i.getPackageName().equals(getPackageName())) return true;
        return false;
    }
    private boolean imeSelected() {
        String cur = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return cur != null && cur.startsWith(getPackageName() + "/");
    }

    private VoiceEngine.Svc firstSvc() { java.util.List<VoiceEngine.Svc> l = VoiceEngine.ordered(this); for (VoiceEngine.Svc s : l) if (!s.onDevice) return s; return l.isEmpty() ? null : l.get(0); }

    // ================= giong noi: dich vu, goi ngon ngu, thu =================
    private TextView vStatus, vPack, vTest, vIme;
    private boolean pendingTest;
    private android.speech.SpeechRecognizer testSr, checkSr;

    private TextView vVosk;
    private SkUi.Button vVoskBtn;

    private void refreshVosk() {
        if (vVosk == null) return;
        boolean ok = Vosk.installed(this);
        if (Vosk.isDownloading()) return;
        vVosk.setTextColor(ok ? 0xFF3DFFB0 : 0xFFFFD24A);
        vVosk.setText(ok ? "✓ Đã cài gói giọng nói tiếng Việt ngoại tuyến — micro chạy được không cần Google, không cần mạng."
            : "Gói giọng nói tiếng Việt của GBOAD HP: nhận giọng ngay trên máy, KHÔNG cần Google, không cần mạng. Bấm 1 lần để tải & cài (" + Vosk.SIZE_MB + " MB).");
        vVoskBtn.setText(ok ? "Xoá gói tiếng Việt" : "⬇ Tải & cài gói tiếng Việt (" + Vosk.SIZE_MB + " MB)");
        vVoskBtn.requestLayout();
    }

    private void buildVoiceCard() {
        LinearLayout v = card("Giọng nói", "🎤");
        vVosk = tv("", 13, TXT, false); v.addView(vVosk);
        vVoskBtn = primary("⬇ Tải & cài gói tiếng Việt", "pon", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) {
            if (Vosk.isDownloading()) return;
            if (Vosk.installed(SettingsActivity.this)) { Vosk.uninstall(SettingsActivity.this); refreshVosk(); refreshVoice(); return; }
            vVosk.setTextColor(0xFFFFD24A); vVosk.setText("Bắt đầu tải…");
            Vosk.download(SettingsActivity.this, new Vosk.DlProgress() {
                public void progress(int pct, String msg) { vVosk.setText("⬇ " + msg + (pct >= 0 && pct < 100 ? " · " + pct + "%" : "")); }
                public void done(String err) {
                    if (err != null) { vVosk.setTextColor(0xFFFF8A8A); vVosk.setText("✗ Tải lỗi: " + err + " — kiểm tra mạng rồi bấm lại"); }
                    else { refreshVosk(); refreshVoice(); android.widget.Toast.makeText(SettingsActivity.this, "Đã cài gói giọng nói tiếng Việt ✓", android.widget.Toast.LENGTH_LONG).show(); }
                }
            });
        }});
        v.addView(vVoskBtn, full(8));
        refreshVosk();
        final java.util.List<VoiceEngine.Svc> all = VoiceEngine.all(this);
        final String[] names = new String[all.size() + 1];
        final String[] ids = new String[all.size() + 1];
        names[0] = "Tự động (khuyên dùng)"; ids[0] = VoiceEngine.AUTO;
        for (int i = 0; i < all.size(); i++) { names[i + 1] = all.get(i).label; ids[i + 1] = all.get(i).id; }
        int cur = 0; String sel = sp.getString("vsvc", "");
        for (int i = 0; i < ids.length; i++) if (ids[i].equals(sel)) cur = i;
        LinearLayout r = hrow(); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(6), 0, dp(6));
        r.addView(tv("Dịch vụ nhận giọng", 15, TXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        final int[] ci = {cur};
        final SkUi.Button b = secondary(names[cur] + "  ▾", null);
        b.onTap = new SkUi.Button.OnTap() { public void tap(final SkUi.Button bb) {
            pickList("Dịch vụ nhận giọng", names, ci[0], new OnPick() { public void pick(int i) {
                ci[0] = i; sp.edit().putString("vsvc", ids[ci[0]]).apply();
                bb.setText(names[ci[0]] + "  ▾"); bb.requestLayout(); refreshPerms();
            }});
        }};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(b, lp);
        v.addView(r);
        v.addView(choice("Cách nhận giọng", "vmode", new String[]{"Tự động (GBOAD HP → Google)", "Google (như Gboard)", "Chỉ bảng GBOAD HP"}, 0));
        vIme = tv("", 12, SUB, false); v.addView(vIme);
        v.addView(secondary("Bật \"Nhập liệu bằng giọng nói của Google\"", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) {
            try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
            android.widget.Toast.makeText(SettingsActivity.this, "Bật \"Nhập liệu bằng giọng nói của Google\" (Google voice typing) trong danh sách bàn phím", android.widget.Toast.LENGTH_LONG).show();
        }}), wrap(4));
        v.addView(toggle("Ưu tiên nhận dạng ngoại tuyến (cần gói ngôn ngữ đã tải)", "voffline", false));
        vStatus = tv("", 12, SUB, false); v.addView(vStatus);
        vPack = tv("", 13, TXT, false); v.addView(vPack);
        LinearLayout r2 = hrow();
        r2.addView(secondary("⬇ Gói tiếng Việt", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) { downloadPack("vi-VN"); } }), weight(0));
        r2.addView(secondary("⬇ Gói English", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) { downloadPack("en-US"); } }), weight(dp(8)));
        v.addView(r2, full(6));
        LinearLayout r3 = hrow();
        r3.addView(secondary("Cài đặt giọng nói", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) { openVoiceSettings(); } }), weight(0));
        r3.addView(secondary("Cài dịch vụ Google", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) { openStore(VoiceEngine.PKG_SPEECH); } }), weight(dp(8)));
        v.addView(r3, full(6));
        v.addView(primary("🎤 Thử nói ngay", "pon", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) { voiceTest(); } }), full(10));
        vTest = tv("Chạm \"Thử nói ngay\" để kiểm tra micro + dịch vụ + gói ngôn ngữ.", 13, SUB, false); v.addView(vTest);
        refreshVoice();
    }

    private void refreshVoice() {
        if (vStatus == null) return;
        java.util.List<VoiceEngine.Svc> l = VoiceEngine.ordered(this);
        StringBuilder s = new StringBuilder();
        if (l.isEmpty()) s.append("⚠ Không tìm thấy dịch vụ nhận giọng nào. Hãy cài \"Speech Recognition & Synthesis\" (Google) hoặc ứng dụng Google.");
        else {
            VoiceEngine.Svc f = l.get(0);
            s.append("Đang dùng: ").append(f.label);
            if (!f.onDevice) s.append(VoiceEngine.svcHasMic(this, f) ? " · micro ✓" : " · ⚠ chưa có quyền micro (bật ở mục Cấp quyền)");
            s.append(" · ").append(l.size()).append(" dịch vụ khả dụng");
        }
        if (!VoicePanel.hasMic(this)) s.append("\n⚠ Bàn phím chưa có quyền micro.");
        vStatus.setText(s.toString());
        if (vIme != null) {
            String en = VoiceEngine.voiceImeLabel(this, true), any = VoiceEngine.voiceImeLabel(this, false);
            vIme.setText(en != null ? "✓ Google voice typing: \"" + en + "\" đã bật — bàn phím sẽ chuyển sang khi cần, nói xong tự quay về GBOAD HP."
                : any != null ? "⚠ Có \"" + any + "\" nhưng chưa bật. Bấm nút dưới, bật nó trong danh sách bàn phím (không cần đặt làm mặc định)."
                : "⚠ Máy chưa có Google voice typing. Cài/cập nhật ứng dụng Google hoặc Gboard rồi bật nó.");
        }
        checkPacks();
    }

    /** Android 13+: hoi dich vu xem goi vi/en da cai chua */
    private void checkPacks() {
        if (vPack == null) return;
        if (android.os.Build.VERSION.SDK_INT < 33) { vPack.setText("Gói ngôn ngữ: Android dưới 13 không cho kiểm tra — dùng \"Cài đặt giọng nói\" để tải gói ngoại tuyến."); return; }
        final java.util.List<VoiceEngine.Svc> l = VoiceEngine.ordered(this);
        if (l.isEmpty()) { vPack.setText(""); return; }
        try {
            if (checkSr != null) { checkSr.destroy(); checkSr = null; }
            checkSr = VoiceEngine.create(this, l.get(0));
            vPack.setText("Đang kiểm tra gói ngôn ngữ…");
            checkSr.checkRecognitionSupport(VoiceEngine.intent(this, "vi-VN", false), getMainExecutor(), new android.speech.RecognitionSupportCallback() {
                public void onSupportResult(android.speech.RecognitionSupport rs) { vPack.setText("Tiếng Việt: " + packState(rs, "vi") + "\nEnglish: " + packState(rs, "en")); releaseCheck(); }
                public void onError(int e) { releaseCheck(); vPack.setText("Gói ngôn ngữ: dịch vụ không cho kiểm tra (" + VoiceEngine.errText(e) + "). Tiếng Việt trực tuyến vẫn dùng được khi có mạng."); }
            });
        } catch (Throwable t) { vPack.setText("Gói ngôn ngữ: không kiểm tra được trên dịch vụ này."); }
    }

    /** tra ket noi dich vu ngay (giu lai se lam ban phim bao "Dich vu dang ban") */
    private void releaseCheck() { if (checkSr != null) { try { checkSr.destroy(); } catch (Throwable ignored) { } checkSr = null; } }

    @Override protected void onPause() {
        super.onPause();
        releaseCheck();
        if (testSr != null) { try { testSr.destroy(); } catch (Throwable ignored) { } testSr = null; }
    }

    private static boolean has(java.util.List<String> l, String p) { if (l == null) return false; for (String s : l) if (s != null && s.toLowerCase(java.util.Locale.ROOT).startsWith(p)) return true; return false; }

    private static String packState(android.speech.RecognitionSupport rs, String p) {
        String on = has(rs.getOnlineLanguages(), p) ? "trực tuyến ✓" : "trực tuyến —";
        String off = has(rs.getInstalledOnDeviceLanguages(), p) ? "ngoại tuyến ✓ đã cài"
            : has(rs.getPendingOnDeviceLanguages(), p) ? "ngoại tuyến ⏳ đang tải"
            : has(rs.getSupportedOnDeviceLanguages(), p) ? "ngoại tuyến ⬇ có thể tải" : "ngoại tuyến ✗ không hỗ trợ";
        return on + " · " + off;
    }

    private void downloadPack(String lang) {
        // mo thang trang "Nhan dang giong noi ngoai tuyen" cua Google (giong Gboard), roi moi thu API he thong
        if (VoiceEngine.openOfflinePacks(this)) {
            android.widget.Toast.makeText(this, "Gboard: Nhập liệu bằng giọng nói → Nhận dạng giọng nói ngoại tuyến (nếu có) → " + (lang.startsWith("vi") ? "Tiếng Việt" : "English (US)") + " → Tải xuống", android.widget.Toast.LENGTH_LONG).show();
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                try {
                    java.util.List<VoiceEngine.Svc> l = VoiceEngine.ordered(this);
                    if (!l.isEmpty()) { final android.speech.SpeechRecognizer s = VoiceEngine.create(this, l.get(0)); s.triggerModelDownload(VoiceEngine.intent(this, lang, false)); vPack.postDelayed(new Runnable() { public void run() { try { s.destroy(); } catch (Throwable ignored) { } } }, 5000); }
                } catch (Throwable ignored) { }
            }
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            java.util.List<VoiceEngine.Svc> l = VoiceEngine.ordered(this);
            if (!l.isEmpty()) {
                try {
                    android.speech.SpeechRecognizer s = VoiceEngine.create(this, l.get(0));
                    s.triggerModelDownload(VoiceEngine.intent(this, lang, false));
                    android.widget.Toast.makeText(this, "Đã yêu cầu tải gói " + lang + " — theo dõi thông báo tải của hệ thống", android.widget.Toast.LENGTH_LONG).show();
                    final android.speech.SpeechRecognizer fs = s;
                    vPack.postDelayed(new Runnable() { public void run() { try { fs.destroy(); } catch (Throwable ignored) { } checkPacks(); } }, 4000);
                    return;
                } catch (Throwable ignored) { }
            }
        }
        openVoiceSettings();
        android.widget.Toast.makeText(this, "Chọn Nhận dạng giọng nói ngoại tuyến → tải Tiếng Việt", android.widget.Toast.LENGTH_LONG).show();
    }

    private void openVoiceSettings() {
        String[] acts = {"com.google.android.googlequicksearchbox.action.OFFLINE_SPEECH_SETTINGS", "android.settings.VOICE_INPUT_SETTINGS", Settings.ACTION_INPUT_METHOD_SETTINGS};
        for (String a2 : acts) {
            try { startActivity(new Intent(a2)); return; } catch (Throwable ignored) { }
        }
        openAppDetails(VoiceEngine.PKG_SPEECH);
    }

    private void openStore(String pkg) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=" + pkg))); }
        catch (Throwable t) { try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=" + pkg))); } catch (Throwable ignored) { } }
    }

    /** thu nhan giong ngay trong Cai dat, bao ro loi + dich vu */
    private void voiceTest() {
        if (!VoicePanel.hasMic(this)) {
            pendingTest = true;
            if (android.os.Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 7);
            return;
        }
        final java.util.List<VoiceEngine.Svc> l = VoiceEngine.ordered(this);
        if (l.isEmpty()) { vTest.setText("⚠ Không có dịch vụ nhận giọng. Bấm \"Cài dịch vụ Google\"."); return; }
        final int[] idx = {0};
        final Runnable[] go = new Runnable[1];
        go[0] = new Runnable() { public void run() {
            if (testSr != null) { try { testSr.destroy(); } catch (Throwable ignored) { } testSr = null; }
            final VoiceEngine.Svc s = l.get(idx[0]);
            vTest.setText("🎤 [" + s.label + "] Mời nói tiếng Việt…"); vTest.setTextColor(0xFFFFD24A);
            if (s.vosk()) {
                final Vosk vk = new Vosk();
                vk.start(SettingsActivity.this, new Vosk.Listener() {
                    public void ready() { vTest.setText("🎤 [" + s.label + "] Đang nghe… hãy nói (tự dừng sau 8 giây)"); vTest.postDelayed(new Runnable() { public void run() { vk.stop(); } }, 8000); }
                    public void partial(String t) { vTest.setText("🎤 " + t); }
                    public void fin(String t) { vTest.setTextColor(0xFF3DFFB0); vTest.setText("✓ [" + s.label + "] \"" + t + "\" — giọng nói hoạt động tốt!"); vk.stop(); }
                    public void level(float v2) { }
                    public void error(String e) { vTest.setTextColor(0xFFFF8A8A); vTest.setText("✗ Gói ngoại tuyến lỗi: " + e); }
                });
                return;
            }
            try {
                testSr = VoiceEngine.create(SettingsActivity.this, s);
                testSr.setRecognitionListener(new android.speech.RecognitionListener() {
                    public void onReadyForSpeech(Bundle b) { vTest.setText("🎤 [" + s.label + "] Đang nghe… hãy nói"); }
                    public void onBeginningOfSpeech() { }
                    public void onRmsChanged(float v2) { }
                    public void onBufferReceived(byte[] b) { }
                    public void onEndOfSpeech() { vTest.setText("⏳ Đang chuyển thành chữ…"); }
                    public void onError(int e) {
                        if (VoiceEngine.failover(e) && idx[0] + 1 < l.size()) { idx[0]++; vTest.postDelayed(go[0], 300); return; }
                        vTest.setTextColor(0xFFFF8A8A);
                        vTest.setText("✗ " + VoiceEngine.errText(e) + " [" + s.label + ", mã " + e + "]" + (e == 9 ? "\n→ Bật \"Micro của ứng dụng nhận giọng\" ở mục Cấp quyền." : e == 2 || e == 1 ? "\n→ Kiểm tra mạng hoặc tải gói ngoại tuyến." : e == 12 || e == 13 ? "\n→ Tải gói tiếng Việt ở trên." : ""));
                    }
                    public void onResults(Bundle b) {
                        java.util.ArrayList<String> r = b == null ? null : b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                        vTest.setTextColor(0xFF3DFFB0);
                        vTest.setText(r != null && !r.isEmpty() ? "✓ [" + s.label + "] \"" + r.get(0) + "\" — giọng nói hoạt động tốt!" : "✓ Không nghe thấy gì, thử lại");
                        vTest.post(new Runnable() { public void run() { if (testSr != null) { try { testSr.destroy(); } catch (Throwable ignored) { } testSr = null; } } });
                    }
                    public void onPartialResults(Bundle b) {
                        java.util.ArrayList<String> r = b == null ? null : b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                        if (r != null && !r.isEmpty()) vTest.setText("🎤 " + r.get(0));
                    }
                    public void onEvent(int t, Bundle b) { }
                });
                testSr.startListening(VoiceEngine.intent(SettingsActivity.this, "vi-VN", true));
            } catch (Throwable t) {
                if (idx[0] + 1 < l.size()) { idx[0]++; go[0].run(); return; }
                vTest.setTextColor(0xFFFF8A8A); vTest.setText("✗ Không mở được dịch vụ: " + t.getClass().getSimpleName());
            }
        }};
        go[0].run();
    }

    @Override protected void onDestroy() {
        if (testSr != null) try { testSr.destroy(); } catch (Throwable ignored) { }
        if (checkSr != null) try { checkSr.destroy(); } catch (Throwable ignored) { }
        super.onDestroy();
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
        b.setText(items[cur[0]] + "  ▾");
        b.onTap = new SkUi.Button.OnTap() { public void tap(final SkUi.Button bb) {
            pickList(label, items, cur[0], new OnPick() { public void pick(int i) {
                cur[0] = i;
                sp.edit().putInt(key, cur[0]).apply();
                bb.setText(items[cur[0]] + "  ▾");
                bb.requestLayout();
                if (key.equals("accent")) bb.postDelayed(new Runnable() { public void run() { recreate(); } }, 350);
            }});
        }};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(10);
        r.addView(b, lp);
        return r;
    }

    // ================= danh sach chon (so xuong) =================
    interface OnPick { void pick(int i); }

    private void pickList(String title, final String[] items, int cur, final OnPick cb) {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(14), dp(6), dp(10));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xF2121634, 0xF20B0E1A, 0xF2101A22});
        bg.setCornerRadius(dp(24)); bg.setStroke(dp(1), 0x5500E5FF);
        box.setBackground(bg);
        TextView t = tv(title.toUpperCase(java.util.Locale.ROOT), 14, 0xFFFFFFFF, true); t.setTypeface(tech, Typeface.BOLD); t.setPadding(dp(16), 0, dp(16), dp(8));
        box.addView(t);
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            LinearLayout row = hrow(); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(13), dp(16), dp(13));
            TextView l = tv(items[i], 15, i == cur ? acc : TXT, i == cur);
            row.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
            TextView mk = tv(i == cur ? "●" : "○", 15, i == cur ? acc : 0x66FFFFFF, false);
            row.addView(mk);
            if (i == cur) { GradientDrawable sel = new GradientDrawable(); sel.setColor((acc & 0x00FFFFFF) | 0x1F000000); sel.setCornerRadius(dp(14)); row.setBackground(sel); }
            row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                dlg.dismiss(); cb.pick(idx);
            }});
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        ScrollView sv = new ScrollView(this); sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        dlg.setContentView(box);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.86f), -2);
            w.setDimAmount(0.55f);
        }
        dlg.show();
    }
}
