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

    static final int RQ_BACKUP = 7101, RQ_RESTORE = 7102, RQ_FONT = 7103;

    // ---- chon font chu tren phim ----
    private LinearLayout fontBox;

    private void buildFonts() {
        fontBox.removeAllViews();
        String cur = sp.getString("key_font", "");
        fontBox.addView(fontRow("Mặc định của giao diện", null, "", cur));
        for (String[] f : KeyFonts.BUILTIN) {
            Typeface t = KeyFonts.load(this, "a:" + f[1]);
            fontBox.addView(fontRow(f[0], t, "a:" + f[1], cur));
        }
        for (java.io.File f : KeyFonts.userFonts(this)) {
            Typeface t = null; try { t = Typeface.createFromFile(f); } catch (Throwable ignored) { }
            fontBox.addView(fontRow(KeyFonts.display(f.getName()) + "  (của bạn)", t, "f:" + f.getName(), cur));
        }
        fontBox.addView(secondary("＋ Thêm font từ máy (.ttf / .otf)", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/octet-stream"});
            try { startActivityForResult(it, RQ_FONT); } catch (Throwable t) { toast("Máy không hỗ trợ chọn file"); }
        }}), full(6));
        fontBox.addView(tv("Font nhập vào chỉ lưu trong máy bạn. Chữ và số luôn được thu phóng cho vừa trong ô phím. Nhấn giữ font của bạn để xoá.", 11, SUB, false));
    }

    private View fontRow(String name, Typeface t, final String val, String cur) {
        final boolean on = val.equals(cur);
        LinearLayout r = hrow();
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(12), dp(10), dp(12), dp(10));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(12)); bg.setColor(on ? 0x2639FF8E : 0x0FFFFFFF); bg.setStroke(dp(1), on ? 0xFF39FF8E : 0x22FFFFFF);
        r.setBackground(bg);
        TextView a = new TextView(this);
        a.setText(name); a.setTextSize(13); a.setTextColor(on ? 0xFF39FF8E : 0xFFE9FCFF);
        if (lex != null) a.setTypeface(lex);
        r.addView(a, weight(0));
        TextView s = new TextView(this);
        s.setText("Aa Ăê Ơư 123"); s.setTextSize(19); s.setTextColor(0xFFFFFFFF); s.setSingleLine(true);
        if (t != null) s.setTypeface(t);
        r.addView(s, new LinearLayout.LayoutParams(-2, -2));
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            sp.edit().putString("key_font", val).apply();
            buildFonts();
            toast(val.length() == 0 ? "Dùng font mặc định" : "Đã đổi font chữ trên phím");
        }});
        if (val.startsWith("f:")) r.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
            java.io.File f = new java.io.File(KeyFonts.dir(SettingsActivity.this), val.substring(2));
            f.delete();
            if (val.equals(sp.getString("key_font", ""))) sp.edit().putString("key_font", "").apply();
            buildFonts(); toast("Đã xoá font");
            return true;
        }});
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(r, full(5));
        return wrap;
    }

    private void importFont(final android.net.Uri u) {
        new Thread(new Runnable() { public void run() {
            String msg; boolean ok = false; String val = null;
            try {
                String name = "font.ttf";
                android.database.Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (c != null) try { if (c.moveToFirst() && c.getString(0) != null) name = c.getString(0); } finally { c.close(); }
                name = name.replaceAll("[^A-Za-z0-9 ._()\\-]", "_");
                String low = name.toLowerCase(java.util.Locale.ROOT);
                if (!low.endsWith(".ttf") && !low.endsWith(".otf")) name = name + ".ttf";
                java.io.InputStream in = getContentResolver().openInputStream(u);
                byte[] b = StickerStore.readAll(in);
                if (b.length < 1000 || b.length > 30 * 1024 * 1024) throw new Exception("File không phải font");
                java.io.File f = new java.io.File(KeyFonts.dir(SettingsActivity.this), name);
                java.io.FileOutputStream o = new java.io.FileOutputStream(f); o.write(b); o.close();
                Typeface t = null; try { t = Typeface.createFromFile(f); } catch (Throwable ignored) { }
                if (t == null || t == Typeface.DEFAULT) { f.delete(); throw new Exception("Không đọc được font này"); }
                String cov = KeyFonts.coverage(t);
                val = "f:" + name; ok = true;
                msg = "Đã thêm font " + KeyFonts.display(name) + (cov != null ? " — lưu ý: " + cov : "");
            } catch (Throwable t) { msg = "Thêm font lỗi: " + t.getMessage(); }
            final String m = msg; final boolean done = ok; final String v = val;
            runOnUiThread(new Runnable() { public void run() {
                if (done) sp.edit().putString("key_font", v).apply();
                buildFonts(); toast(m);
            }});
        }}).start();
    }
    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    @Override protected void onActivityResult(int rq, int rc, final Intent data) {
        super.onActivityResult(rq, rc, data);
        if (rc != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri u = data.getData();
        if (rq == RQ_FONT) { importFont(u); return; }
        if (rq == RQ_BACKUP) {
            new Thread(new Runnable() { public void run() {
                String msg;
                try {
                    UserDict.get(SettingsActivity.this).saveIfDirty();
                    java.io.OutputStream os = getContentResolver().openOutputStream(u, "w");
                    int n; try { n = Backup.export(SettingsActivity.this, os); } finally { os.close(); }
                    msg = "Đã sao lưu (" + n + " tệp)";
                } catch (Throwable t) { msg = "Sao lưu lỗi: " + t.getMessage(); }
                final String m = msg;
                runOnUiThread(new Runnable() { public void run() { toast(m); } });
            }}).start();
        } else if (rq == RQ_RESTORE) {
            new Thread(new Runnable() { public void run() {
                String msg; boolean ok = false;
                try {
                    java.io.InputStream in = getContentResolver().openInputStream(u);
                    int n; try { n = Backup.restore(SettingsActivity.this, in); } finally { in.close(); }
                    msg = "Đã khôi phục (" + n + " tệp). Bàn phím sẽ khởi động lại."; ok = true;
                } catch (Throwable t) { msg = "Khôi phục lỗi: " + t.getMessage(); }
                final String m = msg; final boolean done = ok;
                runOnUiThread(new Runnable() { public void run() {
                    toast(m);
                    if (done) new android.os.Handler().postDelayed(new Runnable() { public void run() {
                        finishAffinity(); android.os.Process.killProcess(android.os.Process.myPid());
                    }}, 1800);
                }});
            }}).start();
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = Prefs.sp(this);
        if (!sp.contains("fxl")) { Prefs pr = Prefs.load(this); sp.edit().putInt("fxl", pr.fxLetter).putInt("fxf", pr.fxFunc).apply(); }
        d = getResources().getDisplayMetrics().density;
        if (android.os.Build.VERSION.SDK_INT >= 21) { getWindow().setStatusBarColor(0xFF05060F); getWindow().setNavigationBarColor(0xFF05060F); }
        try { lex = Typeface.createFromAsset(getAssets(), "Lexend.ttf"); tech = Typeface.createFromAsset(getAssets(), "Orbitron.ttf"); } catch (Throwable t) { lex = Typeface.DEFAULT; tech = Typeface.DEFAULT_BOLD; }
        build();
    }

    @Override protected void onResume() { super.onResume(); updateStatus(); checkUpdate(true); refreshPerms(); refreshVosk(); Stats.ping(this); ErrLog.init(this); ErrLog.flush(this); }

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

        // ===== 1. THIET LAP & QUYEN =====
        LinearLayout st = card("Thiết lập & quyền", "⚡");
        LinearLayout row = hrow();
        row.addView(secondary("① Bật bàn phím", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
        }}), weight(0));
        row.addView(secondary("② Chọn mặc định", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }}), weight(dp(10)));
        st.addView(row, full(4));
        st.addView(tv("Chạm công tắc để cấp quyền; muốn tắt quyền đã cấp, công tắc mở trang quyền của hệ thống.", 12, SUB, false));
        st.addView(permRow("Bàn phím đã bật", "Bật trong Cài đặt › Bàn phím", new Check() { public boolean ok() { return imeEnabled(); } }, new Runnable() { public void run() {
            try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
        }}));
        st.addView(permRow("Là bàn phím mặc định", "Chọn GBOAD HP khi gõ", new Check() { public boolean ok() { return imeSelected(); } }, new Runnable() { public void run() {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE); if (imm != null) imm.showInputMethodPicker();
        }}));
        st.addView(permRow("Micro", "Gõ bằng giọng nói (gói GBOAD)", new Check() { public boolean ok() { return VoicePanel.hasMic(SettingsActivity.this); } }, new Runnable() { public void run() {
            if (!VoicePanel.hasMic(SettingsActivity.this) && android.os.Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 7);
            else openAppDetails(getPackageName());
        }}));
        if (VoiceEngine.hasGoogleService(this)) st.addView(permRow("Micro của ứng dụng nhận giọng Google", "Cần khi dùng dịch vụ Google", new Check() { public boolean ok() { return VoiceEngine.svcHasMic(SettingsActivity.this, firstSvc()); } }, new Runnable() { public void run() {
            VoiceEngine.Svc s = firstSvc(); if (s != null && s.pkg() != null) openAppDetails(s.pkg());
        }}));
        st.addView(permRow("Cài bản cập nhật", "Tự tải & cài phiên bản mới", new Check() { public boolean ok() {
            return android.os.Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls(); } }, new Runnable() { public void run() {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + getPackageName()))); } catch (Throwable t) { openAppDetails(getPackageName()); }
        }}));
        final Check battery = new Check() { public boolean ok() {
            if (android.os.Build.VERSION.SDK_INT < 23) return true;
            android.os.PowerManager pw = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pw != null && pw.isIgnoringBatteryOptimizations(getPackageName()); } };
        st.addView(permRow("Không giới hạn pin", "Giữ bảng ghim & bàn phím không bị hệ thống tắt (vivo/OriginOS)", battery, new Runnable() { public void run() {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 23 && !battery.ok()) startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + getPackageName())));
                else startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Throwable t) { openAppDetails(getPackageName()); }
        }}));

        // ===== 2. GO TIENG VIET =====
        LinearLayout g = card("Gõ tiếng Việt", "Ă");
        g.addView(toggle("Bật tiếng Việt (tắt = English)", "vi", true));
        g.addView(choice("Kiểu gõ", "method", new String[]{"Telex", "VNI"}, 0));
        g.addView(toggle("Đặt dấu kiểu mới (hoà, khoẻ, thuý)", "modern", true));
        g.addView(toggle("Kiểm tra chính tả — chỉ bỏ dấu khi đúng âm tiết", "spell", true));
        g.addView(toggle("Chế độ tương thích (gõ không gạch chân) — bật nếu app nào gõ tiếng Việt bị lỗi", "compat", false));
        g.addView(toggle("Tự ẩn bàn phím khi chạm ra ngoài (thử nghiệm — app nào bật lại bàn phím sẽ tự bỏ qua)", "outside_hide", false));
        g.addView(toggle("Chọn xong nhãn dán / emoji / ghim thì tự thu về bàn phím chữ", "panel_autoclose", true));
        g.addView(toggle("Emoji 3D (bộ Fluent của Microsoft) — tắt để dùng emoji hệ thống", "emoji_3d", true));
        g.addView(toggle("Gợi ý thông minh: hiện emoji & ảnh động hợp với chữ đang gõ trên thanh gợi ý", "smart_sug", true));
        g.addView(toggle("Tự gửi nhật ký lỗi để sửa nhanh (không chứa nội dung bạn gõ)", "errlog", true));
        final TextView trT = tv("", 12, 0xFF3DFFB0, false);
        final Runnable trUpd = new Runnable() { public void run() {
            long left = sp.getLong("trace_until", 0) - System.currentTimeMillis();
            trT.setText(left > 0 ? "🔬 Đang chẩn đoán gõ — còn " + (left / 60000 + 1) + " phút. Gõ thử ở app bị lỗi rồi ẩn bàn phím: bản ghi tự gửi đi." : "🔬 Chẩn đoán gõ: ghi chi tiết từng bước giữa bàn phím và app (gồm chữ bạn gõ) để gửi cho nhà phát triển. Tự tắt sau 15 phút.");
        }};
        trUpd.run();
        g.addView(trT);
        LinearLayout trR = hrow();
        trR.addView(secondary("Bật chẩn đoán 15 phút", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().putLong("trace_until", System.currentTimeMillis() + 15 * 60000L).apply(); trUpd.run();
            android.widget.Toast.makeText(SettingsActivity.this, "Đã bật. Vào app bị lỗi, gõ thử vài từ rồi ẩn bàn phím.", android.widget.Toast.LENGTH_LONG).show();
        }}), weight(0));
        trR.addView(secondary("Tắt", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().remove("trace_until").apply(); trUpd.run();
        }}), weight(dp(8)));
        g.addView(trR, full(4));
        g.addView(toggle("Kèm chữ đang gõ khi phát hiện lỗi gõ (chỉ nên bật trên máy của bạn)", "errlog_text", false));
        String ca = sp.getString("compat_auto", "");
        final TextView caT = tv(ca.length() == 0 ? "Tự học: chưa có app nào cần chế độ tương thích." : "Tự học — app tự chuyển sang tương thích: " + ca.replace(",", ", "), 11, SUB, false);
        g.addView(caT);
        if (ca.length() > 0) g.addView(secondary("Xoá danh sách tự học", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().remove("compat_auto").apply(); caT.setText("Tự học: đã xoá danh sách.");
        }}), full(4));
        g.addView(tv("Gõ bù: lỡ cách ra rồi lùi con trỏ về sau chữ, gõ tiếp vẫn thêm dấu được (Hue → e → Huê → s → Huế).", 12, SUB, false));
        g.addView(tv("Telex: aa=â aw=ă ee=ê oo=ô ow=ơ uw=ư dd=đ · s sắc f huyền r hỏi x ngã j nặng z xoá dấu\nVNI: 1 sắc 2 huyền 3 hỏi 4 ngã 5 nặng 6 mũ 7 móc 8 trăng 9 đ 0 xoá", 12, SUB, false));

        // ===== 3. GOI Y, TU SUA & GO TAT =====
        LinearLayout sg = card("Gợi ý, tự sửa & gõ tắt", "✦");
        sg.addView(toggle("Hiện gợi ý từ", "suggest", true));
        sg.addView(toggle("Tự sửa lỗi khi nhấn cách (xoá ngay để hoàn tác)", "autocorrect", true));
        sg.addView(toggle("Tự thêm dấu theo ngữ cảnh (duoc khong → được không; từ sau tự sửa lại từ trước)", "addtones", true));
        sg.addView(toggle("Gợi ý từ tiếp theo", "predict", true));
        sg.addView(toggle("Học từ của tôi (lưu trên máy)", "learn", true));
        final TextView learned = tv("Đã học: " + UserDict.get(this).size() + " từ", 12, SUB, false);
        sg.addView(learned);
        sg.addView(secondary("Xoá dữ liệu đã học", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            UserDict.get(SettingsActivity.this).clear(); learned.setText("Đã học: 0 từ");
        }}), wrap(6));
        sg.addView(sub("Gõ tắt"));
        sg.addView(toggle("Bật gõ tắt (bung khi nhấn cách, xoá ngay để hoàn tác)", "sc_on", true));
        sg.addView(toggle("Dùng bộ có sẵn: ko→không, dc→được, bn→bạn, ntn→như thế nào…", "sc_builtin", true));
        sg.addView(tv("Gõ tắt của tôi — mỗi dòng: tắt = đầy đủ", 13, TXT, false));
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
        sg.addView(scEt, full(4));

        // ===== 4. BAN PHIM =====
        LinearLayout k = card("Bàn phím", "⌨");
        k.addView(choice("Chiều cao", "height", new String[]{"Thấp", "Vừa", "Cao"}, 1));
        k.addView(toggle("Hàng số riêng", "numrow", false));
        k.addView(toggle("Gõ vuốt (vuốt qua các chữ: k-h-o-n-g → không)", "swipe", true));
        k.addView(toggle("Hiện vệt vuốt phát sáng", "swipetrail", true));
        k.addView(toggle("Vùng chạm thích ứng — tự học chỗ bạn hay bấm lệch để bấm trúng phím hơn", "touch_adapt", true));
        k.addView(tv("Mẹo: giữ yên một phím bất kỳ 3 giây để chỉnh bố cục: kéo vạch ‖ đổi độ rộng phím ở mọi hàng, kéo ⇕ đổi chiều cao từng hàng, kéo phím hàng dưới để đổi chỗ.", 12, SUB, false));
        k.addView(sub("Font chữ trên phím"));
        fontBox = new LinearLayout(this); fontBox.setOrientation(LinearLayout.VERTICAL);
        k.addView(fontBox, full(4));
        buildFonts();
        k.addView(choice("Chế độ một tay", "onehand", new String[]{"Tắt", "Bên trái", "Bên phải"}, 0));
        k.addView(toggle("Bàn phím nổi (nút ⧉ trên thanh công cụ để bật nhanh)", "floating", false));
        k.addView(secondary("Đặt lại chiều cao & vị trí", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().putInt("hpct", 100).putInt("fx", -1).putInt("fy", -1).apply();
            android.widget.Toast.makeText(SettingsActivity.this, "Đã đặt lại", android.widget.Toast.LENGTH_SHORT).show();
        }}), wrap(6));
        k.addView(toggle("Tự viết hoa đầu câu", "autocap", true));
        k.addView(toggle("Nhấn đúp dấu cách → dấu chấm", "dsp", true));
        k.addView(toggle("Bong bóng phóng to khi nhấn", "preview", false));
        k.addView(sub("Mẹo"));
        k.addView(tv("• Thanh công cụ 2 trang: vuốt trái/phải trên thanh. Nhấn giữ icon rồi kéo để đổi chỗ, kéo xuống trang 2, hoặc thả vào ô ?123, #+=, VI/EN.\n• Giữ phím chữ: ký tự đặc biệt kiểu Gboard (q→% a→@ z→*…) và dấu tiếng Việt.\n• Dịch nhanh 文A: gõ tiếng Việt, bản dịch hiện thẳng vào ô chat (cần mạng).\n• Vuốt phím cách để di chuyển con trỏ · vuốt trái ⌫ xoá cả từ.", 12, SUB, false));

        // ===== 5. GIONG NOI =====
        buildVoiceCard();

        // ===== 6. GIAO DIEN & HIEU UNG =====
        LinearLayout e = card("Giao diện & hiệu ứng", "✺");
        e.addView(choice("Giao diện", "theme", new String[]{"AKUMA", "Black Shark (vẽ)", "Tối đơn giản", "Sáng"}, 0));
        e.addView(choice("Ô xem chữ đang nhập (trên bàn phím)", "echo", new String[]{"Tự động (màn ngang, game)", "Luôn hiện", "Tắt"}, 0));
        e.addView(choice("AKUMA khi xoay ngang", "landfit", new String[]{"Kéo giãn đủ ảnh", "Giữ tỉ lệ (căn giữa)"}, 0));
        e.addView(choice("Màu nhấn", "accent", Prefs.ACCENT_NAMES, 0));
        e.addView(sub("Ảnh nền bàn phím"));
        e.addView(tv("Chọn ảnh từ thư viện rồi canh khung cho màn hình dọc và ngang. Ảnh giữ nguyên tỉ lệ, không méo; chọn \"Toàn ảnh\" để không mất chi tiết nào. Áp dụng cho mọi giao diện.", 12, SUB, false));
        LinearLayout bgr = hrow();
        bgr.addView(secondary("🖼 Chọn ảnh", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            startActivity(new Intent(SettingsActivity.this, BgCropActivity.class));
        }}), weight(0));
        bgr.addView(secondary("✂ Canh lại", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            if (!new java.io.File(getFilesDir(), "bg_src.jpg").exists()) { android.widget.Toast.makeText(SettingsActivity.this, "Chưa có ảnh nền", android.widget.Toast.LENGTH_SHORT).show(); return; }
            startActivity(new Intent(SettingsActivity.this, BgCropActivity.class).putExtra(BgCropActivity.EXTRA_RECROP, true));
        }}), weight(dp(8)));
        bgr.addView(secondary("✕ Bỏ", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            sp.edit().putBoolean("bg_on", false).putLong("bg_ver", System.currentTimeMillis()).apply();
            android.widget.Toast.makeText(SettingsActivity.this, "Đã bỏ ảnh nền", android.widget.Toast.LENGTH_SHORT).show();
        }}), weight(dp(8)));
        e.addView(bgr, full(6));
        e.addView(choice("Độ tối ảnh nền", "bg_dimi", new String[]{"0%", "15%", "25%", "40%", "55%"}, 2));
        e.addView(toggle("Bật hiệu ứng nhấn phím", "glow", true));
        fxPad = new SkUi.FxPad(this, lex);
        e.addView(fxChoice("Hiệu ứng phím chữ", "fxl", 0, true));
        e.addView(fxChoice("Hiệu ứng phím chức năng & space", "fxf", 1, false));
        e.addView(fxSize("Kích thước hiệu ứng phím chữ", "fxsl", true), full(4));
        e.addView(fxSize("Kích thước hiệu ứng chức năng & space", "fxsf", false), full(2));
        e.addView(fxPad, full(8));
        e.addView(toggle("Hiệu ứng mở bàn phím", "intro", true));
        e.addView(introSeconds());
        e.addView(toggle("Dải đèn RGB khi gõ", "rgb", false));
        e.addView(sub("Âm thanh & rung"));
        e.addView(toggle("Âm thanh phím", "sound", true));
        e.addView(toggle("Rung phím", "vib", true));
        e.addView(choice("Độ rung", "vibs", new String[]{"Nhẹ", "Vừa", "Mạnh"}, 1));

        // ===== 7. EMOJI, NHAN DAN & BANG GHIM =====
        LinearLayout sk = card("Emoji, nhãn dán & bảng ghim", "☺");
        final TextView cnt = tv("", 12, SUB, false);
        cnt.setText("Đang có " + StickerStore.list(this).size() + " nhãn dán. Trên bàn phím: nút ☺ mở Emoji / Nhãn dán; nút bảng ghim mở lịch sử đã chép (giữ để ghim hoặc xoá).");
        sk.addView(cnt);
        LinearLayout r2 = hrow();
        r2.addView(secondary("🖼 Thư viện", stickerTap(StickerActivity.ACT_PICK)), weight(0));
        r2.addView(secondary("📋 Bộ nhớ tạm", stickerTap(StickerActivity.ACT_CLIP)), weight(dp(8)));
        sk.addView(r2, full(4));
        sk.addView(primary("Tạo nhãn dán có chữ", "kachi", stickerTap(StickerActivity.ACT_CREATE)), full(10));
        sk.addView(tv("Lấy sticker từ bình luận: nhấn giữ ảnh → Sao chép → 📋; hoặc Chia sẻ ảnh → \"Lưu nhãn dán GBOAD HP\". GIF/WebP động giữ nguyên chuyển động.", 12, SUB, false));
        sk.addView(sub("Bảng ghim"));
        sk.addView(toggle("Không lưu mã OTP / PIN (4–8 chữ số)", "clip_otp", true));
        sk.addView(toggle("Tự xoá mục chưa ghim sau 1 giờ", "clip_expire", false));
        sk.addView(sub("Sao lưu & khôi phục"));
        sk.addView(tv("Lưu cài đặt, từ đã học, nhãn dán, ảnh động, bảng ghim và ảnh nền ra 1 file .zip (để chuyển máy hoặc cài lại). Không gồm gói giọng nói.", 12, SUB, false));
        LinearLayout bk = hrow();
        bk.addView(secondary("⤓ Sao lưu", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                .putExtra(Intent.EXTRA_TITLE, "GBOAD_HP_saoluu_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.ROOT).format(new java.util.Date()) + ".zip");
            try { startActivityForResult(it, RQ_BACKUP); } catch (Throwable t) { toast("Máy không hỗ trợ chọn nơi lưu"); }
        }}), weight(0));
        bk.addView(secondary("⤒ Khôi phục", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
            try { startActivityForResult(it, RQ_RESTORE); } catch (Throwable t) { toast("Máy không hỗ trợ chọn file"); }
        }}), weight(dp(8)));
        sk.addView(bk, full(6));

        // ===== 8. CAP NHAT =====
        LinearLayout up = card("Cập nhật", "⟳");
        updStatus = tv("Đang kiểm tra bản mới…", 14, TXT, false); up.addView(updStatus);
        updBtn = primary("Kiểm tra cập nhật", "pon", new SkUi.Button.OnTap() { public void tap(SkUi.Button b) { onUpdateClick(); } });
        up.addView(updBtn, full(10));
        up.addView(toggle("Tự tải & cài bản mới", "autoupdate", true));
        up.addView(tv("Nguồn: " + Updater.REPO_URL, 11, SUB, false));
        // an ky chu so huu; giu lau de vao muc quan ly (can ma PIN)
        TextView own = tv("© 2026 GBOAD HP · Chủ sở hữu: " + Stats.OWNER, 12, 0xFF3DFFB0, false);
        own.setPadding(0, dp(8), 0, dp(2));
        own.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { ownerLogin(); return true; } });
        up.addView(own);

        // ---- thu go ----
        LinearLayout tr = card("Thử gõ", "✎");
        EditText et = new EditText(this);
        et.setTextColor(TXT); et.setHintTextColor(SUB); et.setHint("Vieejt Nam → Việt Nam"); et.setTypeface(lex);
        et.setBackground(glass(dp(14), 0x22FFFFFF, 0x10FFFFFF)); et.setPadding(dp(14), dp(12), dp(14), dp(12));
        tr.addView(et, full(4));
        tr.addView(tv("Mẹo: vuốt phím cách để di chuyển con trỏ · vuốt trái ⌫ xoá cả từ · giữ dấu phẩy mở emoji · giữ 🌐 hoặc phím cách để đổi bàn phím.", 12, SUB, false));
        root.addView(tv("Nút & hiệu ứng: Sakuga VFX (MIT) — Justin Finkelman", 11, 0x66FFFFFF, false));
        root.addView(tv("Emoji 3D: Fluent Emoji © Microsoft (MIT)", 11, 0x66FFFFFF, false));
        root.addView(tv("Font phím: Roboto, Playfair Display, Dancing Script, Pacifico, Lobster, Great Vibes, Pecita — SIL Open Font License", 11, 0x66FFFFFF, false));
        root.addView(tv("Dữ liệu ngôn ngữ: học từ Wikipedia, Wikisource, Wikiquote, Wikivoyage, Wikibooks tiếng Việt — CC BY-SA 4.0", 11, 0x66FFFFFF, false));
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
    /** keo de chinh kich thuoc hieu ung; vua keo vua xem thu tren o test */
    private View fxSize(String label, final String key, final boolean letter) {
        final SkUi.Slider s = new SkUi.Slider(this, label, Prefs.FXS_MIN, Prefs.FXS_MAX, Prefs.clampSize(sp.getInt(key, 100)), lex);
        final long[] last = {0};
        s.cb = new SkUi.Slider.OnChange() { public void change(int v, boolean done) {
            sp.edit().putInt(key, v).apply();
            long now = android.os.SystemClock.uptimeMillis();
            if (fxPad != null && (done || now - last[0] > 280)) { last[0] = now; fxPad.demo(letter); }
        }};
        return s;
    }

    // ===== quan ly cua chu so huu =====
    private void ownerLogin() {
        final android.widget.EditText pin = new android.widget.EditText(this);
        pin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("Mã PIN chủ sở hữu"); pin.setGravity(Gravity.CENTER); pin.setTextSize(20);
        new android.app.AlertDialog.Builder(this, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Quản lý — " + Stats.OWNER).setView(pin)
            .setPositiveButton("Mở", new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) {
                final String v = pin.getText().toString();
                long left = Stats.pinLockLeft(SettingsActivity.this);
                if (left > 0) { toast("Nhập sai nhiều lần — thử lại sau " + (left / 1000 + 1) + " giây"); return; }
                new Thread(new Runnable() { public void run() {
                    final boolean ok = Stats.checkPin(SettingsActivity.this, v);
                    runOnUiThread(new Runnable() { public void run() {
                        if (ok) ownerPanel();
                        else {
                            long l = Stats.pinLockLeft(SettingsActivity.this);
                            toast(l > 0 ? "Sai mã PIN — tạm khoá " + (l / 1000 + 1) + " giây" : "Sai mã PIN");
                        }
                    }});
                }}).start();
            }})
            .setNegativeButton("Huỷ", null).show();
    }

    private void changePin() {
        final android.widget.EditText pin = new android.widget.EditText(this);
        pin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("PIN mới (6–12 số)"); pin.setGravity(Gravity.CENTER); pin.setTextSize(20);
        new android.app.AlertDialog.Builder(this, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Đổi PIN trên máy này").setView(pin)
            .setPositiveButton("Lưu", new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) {
                final String v = pin.getText().toString().trim();
                if (!v.matches("\\d{6,12}")) { toast("PIN cần 6–12 chữ số"); return; }
                new Thread(new Runnable() { public void run() {
                    Stats.setPin(SettingsActivity.this, v);
                    runOnUiThread(new Runnable() { public void run() { toast("Đã đổi PIN"); } });
                }}).start();
            }})
            .setNegativeButton("Huỷ", null).show();
    }

    private void ownerPanel() {
        final android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(this, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("📊 Lượt tải GBOAD HP").setMessage("Đang lấy số liệu…").setPositiveButton("Đóng", null)
            .setNeutralButton("Đổi PIN", new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) { changePin(); } })
            .show();
        Stats.report(this, new Stats.Cb() { public void done(Stats.Report r) {
            StringBuilder s = new StringBuilder();
            s.append("Số máy đã cài (mỗi máy tính 1 lần): ").append(r.devices >= 0 ? String.valueOf(r.devices) : "—").append("\n");
            if (r.error != null) s.append("⚠ ").append(r.error).append("\n");
            s.append("\nLượt tải file APK trên trang Releases GitHub (tính cả tải lại): ").append(r.githubDownloads >= 0 ? String.valueOf(r.githubDownloads) : "—").append("\n");
            s.append("\nMáy này: ").append(r.thisCounted ? "đã được đếm ✓" : "chưa đếm (sẽ tự đếm khi có mạng)");
            s.append("\n\nChủ sở hữu: ").append(Stats.OWNER);
            try { dlg.setMessage(s.toString()); } catch (Throwable ignored) { }
        }});
    }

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
        if (vVosk == null || Vosk.isDownloading()) return;
        int var = Vosk.variant(this);
        boolean ok = Vosk.installed(this, var), other = Vosk.installed(this, 1 - var);
        vVosk.setTextColor(ok ? 0xFF3DFFB0 : 0xFFFFD24A);
        vVosk.setText(ok ? "✓ Đã cài gói " + (var == 1 ? "lớn" : "nhỏ") + " — nhận giọng ngay trên máy, không cần Google, không cần mạng."
            : "Chưa cài gói " + (var == 1 ? "lớn" : "nhỏ") + ". Bấm 1 lần để tải & cài (" + Vosk.SIZES[var] + " MB)." + (other ? " (Đang có gói " + (var == 1 ? "nhỏ" : "lớn") + " — vẫn dùng được.)" : ""));
        vVoskBtn.setText(ok ? "Xoá gói " + (var == 1 ? "lớn" : "nhỏ") : "⬇ Tải & cài gói " + (var == 1 ? "lớn" : "nhỏ") + " (" + Vosk.SIZES[var] + " MB)");
        vVoskBtn.requestLayout();
    }


    private TextView vGb;
    private SkUi.Button vGbBtn;

    private void buildVoiceCard() {
        LinearLayout v = card("Giọng nói", "🎤");
        v.addView(choice("Cách nhận giọng", "vmode2", new String[]{"Tự động", "Gboard (chất lượng cao nhất)", "GBOAD ngoại tuyến (không cần mạng)"}, 0));
        v.addView(tv("Tự động: có dịch vụ Google thì dùng; không có thì dùng gói GBOAD ngoại tuyến; chưa tải gói thì chuyển sang Gboard.", 12, SUB, false));
        // --- Gboard ---
        v.addView(sub("Giọng nói Gboard"));
        vGb = tv("", 13, TXT, false); v.addView(vGb);
        vGbBtn = secondary("Bật Gboard", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) {
            int s = VoiceEngine.gboardState(SettingsActivity.this);
            if (s == 0) openStore(VoiceEngine.PKG_GBOARD);
            else { try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
                android.widget.Toast.makeText(SettingsActivity.this, "Bật \"Gboard\" trong danh sách bàn phím (không cần đặt làm mặc định)", android.widget.Toast.LENGTH_LONG).show(); }
        }});
        v.addView(vGbBtn, wrap(4));
        // --- goi ngoai tuyen ---
        v.addView(sub("Gói giọng nói GBOAD (ngoại tuyến)"));
        v.addView(choice("Loại gói", "vmodel", new String[]{"Nhỏ · " + Vosk.SIZES[0] + " MB (nhanh, nhẹ)", "Lớn · ~" + Vosk.SIZES[1] + " MB (từ vựng lớn hơn)"}, 0));
        vVosk = tv("", 13, TXT, false); v.addView(vVosk);
        vVoskBtn = primary("⬇ Tải & cài", "pon", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) {
            if (Vosk.isDownloading()) return;
            final int var = Vosk.variant(SettingsActivity.this);
            if (Vosk.installed(SettingsActivity.this, var)) { Vosk.uninstall(SettingsActivity.this, var); refreshVosk(); return; }
            vVosk.setTextColor(0xFFFFD24A); vVosk.setText("Bắt đầu tải…");
            Vosk.download(SettingsActivity.this, var, new Vosk.DlProgress() {
                public void progress(int pct, String msg) { vVosk.setText("⬇ " + msg + (pct >= 0 && pct < 100 ? " · " + pct + "%" : "")); }
                public void done(String err) {
                    if (err != null) { vVosk.setTextColor(0xFFFF8A8A); vVosk.setText("✗ Tải lỗi: " + err + " — kiểm tra mạng rồi bấm lại"); }
                    else { refreshVosk(); android.widget.Toast.makeText(SettingsActivity.this, "Đã cài gói giọng nói tiếng Việt ✓", android.widget.Toast.LENGTH_LONG).show(); }
                }
            });
        }});
        v.addView(vVoskBtn, full(8));
        // --- thu ---
        v.addView(primary("🎤 Thử nói ngay", "pon", new SkUi.Button.OnTap() { public void tap(SkUi.Button bb) { voiceTest(); } }), full(12));
        vTest = tv("Thử nhận giọng bằng gói GBOAD (hoặc dịch vụ Google nếu máy có). Giọng nói Gboard thử trực tiếp trên bàn phím.", 13, SUB, false); v.addView(vTest);
        // --- nang cao: chi hien khi may co dich vu Google ---
        if (VoiceEngine.hasGoogleService(this)) {
            v.addView(sub("Dịch vụ Google (nâng cao)"));
            final java.util.List<VoiceEngine.Svc> all = VoiceEngine.all(this);
            final String[] names = new String[all.size() + 1];
            final String[] ids = new String[all.size() + 1];
            names[0] = "Tự động"; ids[0] = VoiceEngine.AUTO;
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
            vPack = tv("", 12, SUB, false); v.addView(vPack);
        }
        refreshVoice();
    }

    private void refreshVoice() {
        refreshVosk();
        if (vGb != null) {
            int s = VoiceEngine.gboardState(this);
            vGb.setTextColor(s == 2 ? 0xFF3DFFB0 : 0xFFFFD24A);
            vGb.setText(s == 2 ? "✓ Gboard đã bật — bấm 🎤 trên GBOAD sẽ chuyển sang Gboard; bấm 🎤 của Gboard để nói, xong bấm 🌐 (hoặc giữ phím cách) để quay về."
                : s == 1 ? "Gboard có trong máy nhưng chưa bật trong danh sách bàn phím." : "Máy chưa có Gboard.");
            vGbBtn.setVisibility(s == 2 ? View.GONE : View.VISIBLE);
            vGbBtn.setText(s == 0 ? "Cài Gboard (Play Store)" : "Bật Gboard");
        }
        if (vPack != null) checkPacks();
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
        final java.util.List<VoiceEngine.Svc> l = new java.util.ArrayList<VoiceEngine.Svc>();
        boolean off = sp.getInt("vmode2", 0) == 2;
        for (VoiceEngine.Svc s0 : VoiceEngine.ordered(this)) if (!off || s0.vosk()) l.add(s0);
        if (l.isEmpty()) { vTest.setTextColor(0xFFFFD24A); vTest.setText("⚠ Chưa có gói giọng nói — bấm \"⬇ Tải & cài\" ở trên (1 lần), rồi thử lại."); return; }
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
    private static final java.util.Set<String> OPEN_DEFAULT = new java.util.HashSet<String>(java.util.Arrays.asList("Thiết lập & quyền", "Gõ tiếng Việt", "Thử gõ"));

    /** the kinh co the thu gon: cham tieu de de mo / dong; tra ve phan than de them noi dung */
    private final java.util.ArrayList<Object[]> cards = new java.util.ArrayList<Object[]>();
    private boolean anyOpen;

    private LinearLayout card(final String title, String icon) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(12), dp(16), dp(12));
        c.setClipChildren(false);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x2AFFFFFF, 0x0EFFFFFF, 0x18FFFFFF});
        bg.setCornerRadius(dp(26)); bg.setStroke(dp(1), 0x3DFFFFFF);
        c.setBackground(bg);
        if (android.os.Build.VERSION.SDK_INT >= 21) c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(14);
        root.addView(c, lp);
        LinearLayout h = hrow(); h.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = new TextView(this); ic.setText(icon); ic.setTextSize(15); ic.setTextColor(0xFF05060F); ic.setGravity(Gravity.CENTER);
        GradientDrawable ib = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF00E5FF, acc}); ib.setCornerRadius(dp(10));
        ic.setBackground(ib);
        if (android.os.Build.VERSION.SDK_INT >= 21) ic.setElevation(dp(4));
        h.addView(ic, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView t = tv(title.toUpperCase(java.util.Locale.ROOT), 14, 0xFFFFFFFF, true); t.setTypeface(tech, Typeface.BOLD); t.setLetterSpacing(0.06f);
        t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE); t.setMarqueeRepeatLimit(-1); t.setSelected(true);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1); tl.leftMargin = dp(10);
        h.addView(t, tl);
        final TextView chev = tv("", 16, 0xCCFFFFFF, true);
        h.addView(chev);
        c.addView(h);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL); body.setClipChildren(false);
        View line = new View(this);
        line.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{(acc & 0x00FFFFFF) | 0xAA000000, 0x00FFFFFF}));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, dp(1)); ll.topMargin = dp(10); ll.bottomMargin = dp(4);
        body.addView(line, ll);
        c.addView(body);
        // chi 1 the mo mot luc (mo the nay -> the khac tu thu lai), nhu Cai dat Gboard
        boolean open = sp.getBoolean("card_" + title, OPEN_DEFAULT.contains(title)) && !anyOpen;
        if (open) anyOpen = true;
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        chev.setText(open ? "▾" : "▸");
        final Object[] me = {title, body, chev, c};
        cards.add(me);
        h.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            boolean o = body.getVisibility() != View.VISIBLE;
            android.content.SharedPreferences.Editor ed = sp.edit();
            if (o) for (Object[] other : cards) if (other != me && ((View) other[1]).getVisibility() == View.VISIBLE) {
                ((View) other[1]).setVisibility(View.GONE); ((TextView) other[2]).setText("▸"); ed.putBoolean("card_" + other[0], false);
            }
            body.setVisibility(o ? View.VISIBLE : View.GONE);
            chev.setText(o ? "▾" : "▸");
            ed.putBoolean("card_" + title, o).apply();
            if (o && scroll != null) { final View cv = (View) me[3]; scroll.post(new Runnable() { public void run() { scroll.smoothScrollTo(0, Math.max(0, cv.getTop() - dp(8))); } }); }
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        }});
        return body;
    }

    /** tieu de nho trong the */
    private TextView sub(String s) {
        TextView t = tv(s.toUpperCase(java.util.Locale.ROOT), 12, (acc & 0x00FFFFFF) | 0xDD000000, true);
        t.setTypeface(tech, Typeface.BOLD); t.setLetterSpacing(0.08f); t.setPadding(0, dp(14), 0, dp(2));
        return t;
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
                if (key.equals("vmodel")) refreshVosk();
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
