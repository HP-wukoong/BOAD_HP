package vn.hp.bskey;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Soan ghim thu cong (nut + trong bang ghim) hoac sua mot ghim. Luu xong la ghim luon. */
public final class ClipEditActivity extends Activity {
    static final String EXTRA_TEXT = "text";
    private float d;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        Typeface font;
        try { font = Typeface.createFromAsset(getAssets(), "Lexend.ttf"); } catch (Throwable t) { font = Typeface.DEFAULT; }
        final String orig = getIntent().getStringExtra(EXTRA_TEXT);

        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(14));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(0xFF0E1218); bg.setCornerRadius(dp(22)); bg.setStroke(dp(1), 0x553DFFB0);
        box.setBackground(bg);

        TextView title = new TextView(this); title.setText(orig == null ? "＋ Tạo ghim mới" : "✎ Sửa ghim"); title.setTextSize(17);
        title.setTextColor(0xFF3DFFB0); title.setTypeface(font, Typeface.BOLD);
        box.addView(title);

        final EditText ed = new EditText(this);
        ed.setTypeface(font); ed.setTextSize(15); ed.setTextColor(0xFFEFF4F8); ed.setHintTextColor(0x66EFF4F8);
        ed.setHint("Nhập nội dung muốn ghim…");
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ed.setMinLines(3); ed.setMaxLines(8); ed.setGravity(Gravity.TOP | Gravity.START);
        ed.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable eb = new GradientDrawable(); eb.setColor(0x14FFFFFF); eb.setCornerRadius(dp(14)); eb.setStroke(dp(1), 0x333DFFB0);
        ed.setBackground(eb);
        if (orig != null) { ed.setText(orig); ed.setSelection(orig.length()); }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12);
        box.addView(ed, lp);

        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.END);
        TextView cancel = btn("Huỷ", false, font), save = btn("📌 Lưu ghim", true, font);
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            String t = ed.getText().toString();
            if (t.trim().length() == 0) { Toast.makeText(ClipEditActivity.this, "Nội dung trống", Toast.LENGTH_SHORT).show(); return; }
            ClipStore.get(ClipEditActivity.this).putManual(orig, t);
            Toast.makeText(ClipEditActivity.this, "Đã lưu vào bảng ghim", Toast.LENGTH_SHORT).show();
            finish();
        }});
        row.addView(cancel);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2); sp.leftMargin = dp(10);
        row.addView(save, sp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = dp(14);
        box.addView(row, rp);

        setContentView(box);
        getWindow().setLayout((int) Math.min(getResources().getDisplayMetrics().widthPixels * 0.92f, dp(520)), -2);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ed.requestFocus();
    }

    private TextView btn(String s, boolean primary, Typeface f) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(14); t.setTypeface(f, Typeface.BOLD);
        t.setTextColor(primary ? 0xFF06110B : 0xFFDDE6F0); t.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(14));
        if (primary) g.setColor(0xFF3DFFB0); else { g.setColor(0x1AFFFFFF); g.setStroke(dp(1), 0x333DFFB0); }
        t.setBackground(g);
        return t;
    }

    private int dp(float v) { return (int) (v * d + 0.5f); }
}
