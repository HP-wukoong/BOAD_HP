package vn.hp.bskey;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
    private static final int BG = 0xFF0B0D10, CARD = 0xFF161A20, TXT = 0xFFF1F4F7, SUB = 0xFF8C95A3;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = Prefs.sp(this);
        d = getResources().getDisplayMetrics().density;
        if (android.os.Build.VERSION.SDK_INT >= 21) { getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG); }
        build();
    }

    @Override protected void onResume() { super.onResume(); updateStatus(); checkUpdate(false); }

    private TextView updStatus;
    private Button updBtn;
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
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFitsSystemWindows(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(32));
        sv.addView(root);
        int acc = Prefs.ACCENTS[sp.getInt("accent", 0)];

        TextView t = tv("Bàn phím BS Việt", 24, acc, true); root.addView(t);
        root.addView(tv("Phong cách Black Shark · Tiếng Việt & English · v" + Updater.currentName(this), 13, SUB, false));

        LinearLayout up = card("Cập nhật");
        updStatus = tv("Đang kiểm tra bản mới…", 14, TXT, false); up.addView(updStatus);
        updBtn = button("Kiểm tra cập nhật", new View.OnClickListener() { public void onClick(View v) { onUpdateClick(); } });
        up.addView(updBtn);
        up.addView(check("Tự kiểm tra bản mới (hiện nút ⬆ trên bàn phím)", "autoupdate", true));
        up.addView(tv("Nguồn: " + Updater.REPO_URL, 12, SUB, false));

        LinearLayout st = card("Kích hoạt");
        status = tv("", 14, TXT, false); st.addView(status);
        st.addView(button("1. Bật bàn phím trong Cài đặt", new View.OnClickListener() { public void onClick(View v) {
            try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); } catch (Throwable ignored) { }
        }}));
        st.addView(button("2. Chọn làm bàn phím đang dùng", new View.OnClickListener() { public void onClick(View v) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }}));

        LinearLayout g = card("Gõ tiếng Việt");
        g.addView(check("Bật tiếng Việt (tắt = English)", "vi", true));
        g.addView(choice("Kiểu gõ", "method", new String[]{"Telex", "VNI"}, 0));
        g.addView(check("Đặt dấu kiểu mới (hoà, khoẻ, thuý)", "modern", true));
        g.addView(check("Kiểm tra chính tả – chỉ bỏ dấu khi đúng âm tiết (gõ lẫn tiếng Anh dễ hơn)", "spell", true));
        g.addView(tv("Telex: aa=â aw=ă ee=ê oo=ô ow=ơ uw=ư dd=đ · s sắc f huyền r hỏi x ngã j nặng z xoá dấu\nVNI: 1 sắc 2 huyền 3 hỏi 4 ngã 5 nặng 6 mũ 7 móc 8 trăng 9 đ 0 xoá", 12, SUB, false));

        LinearLayout sg = card("Gợi ý & tự sửa (kiểu Gboard)");
        sg.addView(check("Hiện gợi ý từ", "suggest", true));
        sg.addView(check("Tự sửa lỗi chính tả khi nhấn cách (xoá ngay sau đó để hoàn tác)", "autocorrect", true));
        sg.addView(check("Tự thêm dấu cho từ gõ không dấu (khong → không)", "addtones", true));
        sg.addView(check("Gợi ý từ tiếp theo", "predict", true));
        sg.addView(check("Học từ của tôi (lưu trên máy)", "learn", true));
        final TextView learned = tv("Đã học: " + UserDict.get(this).size() + " từ", 12, SUB, false);
        sg.addView(learned);
        sg.addView(button("Xoá dữ liệu đã học", new View.OnClickListener() { public void onClick(View v) {
            UserDict.get(SettingsActivity.this).clear(); learned.setText("Đã học: 0 từ");
        }}));

        LinearLayout k = card("Bàn phím");
        k.addView(check("Hàng số riêng", "numrow", false));
        k.addView(choice("Chiều cao", "height", new String[]{"Thấp", "Vừa", "Cao"}, 1));
        k.addView(check("Bàn phím nổi (kéo thanh trên cùng để di chuyển)", "floating", false));
        k.addView(button("Đặt lại chiều cao & vị trí", new View.OnClickListener() { public void onClick(View v) {
            sp.edit().putInt("hpct", 100).putInt("fx", -1).putInt("fy", -1).apply();
            android.widget.Toast.makeText(SettingsActivity.this, "Đã đặt lại", android.widget.Toast.LENGTH_SHORT).show();
        }}));
        k.addView(tv("Chỉnh nhanh trên bàn phím: chạm biểu tượng ↕ ở thanh công cụ → kéo lên/xuống để đổi chiều cao, chọn Bàn phím nổi / Neo.", 12, SUB, false));
        k.addView(check("Tự viết hoa đầu câu", "autocap", true));
        k.addView(check("Nhấn đúp dấu cách → dấu chấm", "dsp", true));
        k.addView(check("Bong bóng phóng to khi nhấn", "preview", false));

        LinearLayout e = card("Hiệu ứng & giao diện");
        e.addView(choice("Giao diện", "theme", new String[]{"Bộ phím HP (ảnh)", "Black Shark (vẽ)", "Tối đơn giản", "Sáng"}, 0));
        e.addView(choice("Hiệu ứng khi nhấn", "effect", new String[]{"Tia điện + vòng sáng", "Vòng sáng", "Tia điện", "Tắt"}, 0));
        e.addView(choice("Màu nhấn", "accent", Prefs.ACCENT_NAMES, 0));
        e.addView(check("Bật hiệu ứng nhấn phím", "glow", true));
        e.addView(check("Hiệu ứng mở bàn phím (nạp năng lượng → mở cửa)", "intro", true));
        e.addView(check("Dải đèn RGB khi gõ", "rgb", false));
        e.addView(check("Âm thanh phím", "sound", true));
        e.addView(check("Rung phím", "vib", true));
        e.addView(choice("Độ rung", "vibs", new String[]{"Nhẹ", "Vừa", "Mạnh"}, 1));

        LinearLayout tr = card("Thử gõ");
        EditText et = new EditText(this);
        et.setTextColor(TXT); et.setHintTextColor(SUB); et.setHint("Vieejt Nam → Việt Nam");
        tr.addView(et);
        tr.addView(tv("Mẹo: vuốt phím cách để di chuyển con trỏ · vuốt trái phím ⌫ để xoá cả từ · giữ chữ cái để chọn dấu/số · giữ dấu phẩy mở emoji · giữ 🌐 hoặc phím cách để đổi bàn phím · chạm gợi ý thứ 2 trên thanh để lấy lại chữ gốc (vd: \"text\").", 12, SUB, false));
        setContentView(sv);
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
        status.setText((enabled ? "✅ Đã bật trong hệ thống" : "⚠️ Chưa bật trong hệ thống") + "\n" + (selected ? "✅ Đang là bàn phím mặc định" : "⚠️ Chưa chọn làm bàn phím đang dùng"));
    }

    private TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(10), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(CARD); bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x22FFFFFF);
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(14);
        root.addView(c, lp);
        c.addView(tv(title, 16, Prefs.ACCENTS[sp.getInt("accent", 0)], true));
        return c;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextColor(0xFF0B0D10);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(Prefs.ACCENTS[sp.getInt("accent", 0)]); bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46)); lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private CheckBox check(String label, final String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label); c.setTextColor(TXT); c.setTextSize(15);
        c.setChecked(sp.getBoolean(key, def));
        c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean v) { sp.edit().putBoolean(key, v).apply(); }
        });
        return c;
    }

    /** Nut bam xoay vong qua cac lua chon */
    private View choice(final String label, final String key, final String[] items, int def) {
        final Button b = new Button(this);
        b.setAllCaps(false); b.setTextColor(TXT); b.setTextSize(15);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(0xFF232830); bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        final int[] cur = {Math.max(0, Math.min(items.length - 1, sp.getInt(key, def)))};
        b.setText(label + ":  " + items[cur[0]] + "  ›");
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            cur[0] = (cur[0] + 1) % items.length;
            sp.edit().putInt(key, cur[0]).apply();
            b.setText(label + ":  " + items[cur[0]] + "  ›");
            if (key.equals("accent")) recreate();
        }});
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44)); lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }
}
