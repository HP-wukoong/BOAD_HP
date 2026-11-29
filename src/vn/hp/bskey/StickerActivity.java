package vn.hp.bskey;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Nhap nhan dan: tu Chia se (SEND / SEND_MULTIPLE), bo nho tam (anh hoac link anh tu binh luan),
 * thu vien may; va man tao nhan dan (cat vuong, vien trang, chu).
 */
public class StickerActivity extends Activity {
    static final String ACT_CLIP = "vn.hp.bskey.STICKER_CLIP", ACT_PICK = "vn.hp.bskey.STICKER_PICK", ACT_CREATE = "vn.hp.bskey.STICKER_CREATE";
    private static final int REQ_PICK = 1, REQ_CREATE = 2;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private float d;
    private Typeface font;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        try { font = Typeface.createFromAsset(getAssets(), "Lexend.ttf"); } catch (Throwable t) { font = Typeface.DEFAULT; }
        if (b != null) return;
        Intent it = getIntent();
        String a = it == null ? null : it.getAction();
        if (Intent.ACTION_SEND.equals(a)) {
            Uri u = it.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) importUris(single(u), false);
            else { CharSequence t = it.getCharSequenceExtra(Intent.EXTRA_TEXT); if (t != null && isUrl(t.toString())) importUrl(t.toString().trim()); else done("Không có ảnh để lưu"); }
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(a)) {
            ArrayList<Uri> us = it.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (us == null || us.isEmpty()) done("Không có ảnh để lưu"); else importUris(us, false);
        } else if (ACT_PICK.equals(a) || ACT_CREATE.equals(a)) {
            Intent p = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            p.addCategory(Intent.CATEGORY_OPENABLE);
            p.setType("image/*");
            if (ACT_PICK.equals(a)) p.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            try { startActivityForResult(p, ACT_PICK.equals(a) ? REQ_PICK : REQ_CREATE); } catch (Throwable t) { done("Không mở được thư viện ảnh"); }
        } else {
            // ACT_CLIP: doi cua so co tieu diem moi doc duoc bo nho tam (Android 10+)
            ui.postDelayed(new Runnable() { public void run() { fromClipboard(); } }, 250);
        }
    }

    private static ArrayList<Uri> single(Uri u) { ArrayList<Uri> l = new ArrayList<Uri>(); l.add(u); return l; }

    static boolean isUrl(String s) { s = s.trim(); return (s.startsWith("http://") || s.startsWith("https://")) && !s.contains(" ") && s.length() < 2048; }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (res != RESULT_OK || data == null) { finish(); return; }
        ArrayList<Uri> us = new ArrayList<Uri>();
        if (data.getClipData() != null) for (int i = 0; i < data.getClipData().getItemCount(); i++) us.add(data.getClipData().getItemAt(i).getUri());
        else if (data.getData() != null) us.add(data.getData());
        if (us.isEmpty()) { finish(); return; }
        importUris(us, req == REQ_CREATE);
    }

    private void fromClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData cd = null;
        try { if (cm != null && cm.hasPrimaryClip()) cd = cm.getPrimaryClip(); } catch (Throwable ignored) { }
        if (cd == null || cd.getItemCount() == 0) { done("Bộ nhớ tạm trống — hãy chép ảnh hoặc link ảnh trước"); return; }
        ArrayList<Uri> us = new ArrayList<Uri>();
        String url = null;
        for (int i = 0; i < cd.getItemCount(); i++) {
            ClipData.Item it = cd.getItemAt(i);
            if (it.getUri() != null) us.add(it.getUri());
            else if (it.getText() != null && isUrl(it.getText().toString())) url = it.getText().toString().trim();
            else if (it.getHtmlText() != null) { String u = imgFromHtml(it.getHtmlText()); if (u != null) url = u; }
        }
        if (!us.isEmpty()) importUris(us, false);
        else if (url != null) importUrl(url);
        else done("Bộ nhớ tạm không chứa ảnh hay link ảnh");
    }

    /** lay src cua the <img> dau tien (khi chep binh luan dang HTML) */
    static String imgFromHtml(String h) {
        int i = h.toLowerCase(java.util.Locale.ROOT).indexOf("<img");
        if (i < 0) return null;
        int s = h.indexOf("src=", i);
        if (s < 0) return null;
        s += 4;
        char q = s < h.length() ? h.charAt(s) : ' ';
        int e;
        if (q == '"' || q == '\'') { s++; e = h.indexOf(q, s); } else { e = s; while (e < h.length() && !Character.isWhitespace(h.charAt(e)) && h.charAt(e) != '>') e++; }
        if (e <= s) return null;
        String u = h.substring(s, e).replace("&amp;", "&");
        return isUrl(u) ? u : null;
    }

    private void importUrl(final String url) {
        toast("Đang tải ảnh…");
        new Thread(new Runnable() { public void run() {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(true);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) BSViet");
                int code = c.getResponseCode();
                if (code / 100 != 2) throw new java.io.IOException("Máy chủ trả lỗi " + code);
                final byte[] b = StickerStore.readAll(c.getInputStream());
                c.disconnect();
                ui.post(new Runnable() { public void run() { handleBytes(b, false, true); } });
            } catch (final Throwable t) {
                ui.post(new Runnable() { public void run() { done("Không tải được ảnh: " + msg(t)); } });
            }
        }}).start();
    }

    private void importUris(final List<Uri> us, final boolean create) {
        new Thread(new Runnable() { public void run() {
            final List<byte[]> bs = new ArrayList<byte[]>();
            String err = null;
            for (Uri u : us) {
                try { InputStream in = getContentResolver().openInputStream(u); if (in != null) bs.add(StickerStore.readAll(in)); }
                catch (Throwable t) { err = msg(t); }
            }
            final String e = err;
            ui.post(new Runnable() { public void run() {
                if (bs.isEmpty()) { done("Không đọc được ảnh" + (e != null ? ": " + e : "")); return; }
                if (bs.size() == 1) { handleBytes(bs.get(0), create, true); return; }
                int ok = 0;
                for (byte[] b : bs) if (saveQuick(b) != null) ok++;
                done("Đã lưu " + ok + "/" + bs.size() + " nhãn dán");
            }});
        }}).start();
    }

    /** luu nhanh: anh dong giu nguyen, anh tinh thu nho ve 512 PNG */
    private File saveQuick(byte[] b) {
        try {
            String kind = StickerStore.sniff(b);
            if (kind == null) return null;
            if (StickerStore.animated(b, kind)) return StickerStore.saveRaw(this, b, kind);
            Bitmap bm = StickerStore.decode(b, 1024);
            if (bm == null) return null;
            Bitmap out = StickerStore.compose(bm, false, false, null, font);
            return StickerStore.saveBitmap(this, out);
        } catch (Throwable t) { return null; }
    }

    private void handleBytes(byte[] b, boolean forceCreator, boolean allowCreator) {
        String kind = StickerStore.sniff(b);
        if (kind == null) { done("Không phải ảnh (PNG / JPG / GIF / WebP)"); return; }
        if (StickerStore.animated(b, kind)) {
            try { StickerStore.saveRaw(this, b, kind); done("Đã lưu ảnh động ✓"); } catch (Throwable t) { done("Lỗi lưu: " + msg(t)); }
            return;
        }
        Bitmap bm = StickerStore.decode(b, 1024);
        if (bm == null) { done("Không giải mã được ảnh"); return; }
        if (allowCreator) showCreator(bm); else { saveQuick(b); done("Đã lưu nhãn dán ✓"); }
    }

    // ---------- man tao nhan dan ----------
    private Bitmap src, preview;
    private boolean optSquare = false, optOutline = true;
    private String caption = "";

    private void showCreator(Bitmap bm) {
        src = bm;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(18), px(18), px(18), px(18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF0B1020, 0xFF151034, 0xFF06131A});
        bg.setCornerRadius(px(26));
        root.setBackground(bg);
        TextView t = new TextView(this); t.setText("Tạo nhãn dán"); t.setTextColor(0xFFFFFFFF); t.setTextSize(20); t.setTypeface(font, Typeface.BOLD);
        root.addView(t);
        final ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        GradientDrawable chk = new GradientDrawable(); chk.setColor(0xFF2A2F3A); chk.setCornerRadius(px(18));
        iv.setBackground(chk); iv.setPadding(px(10), px(10), px(10), px(10));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, px(260)); ip.topMargin = px(12);
        root.addView(iv, ip);
        final EditText cap = new EditText(this);
        cap.setHint("Chữ trên nhãn (tuỳ chọn)"); cap.setTextColor(0xFFFFFFFF); cap.setHintTextColor(0x88FFFFFF); cap.setSingleLine(false); cap.setMaxLines(2);
        root.addView(cap);
        final CheckBox sq = box("Cắt vuông", optSquare), ol = box("Viền trắng kiểu sticker", optOutline);
        root.addView(sq); root.addView(ol);
        final Runnable render = new Runnable() { public void run() {
            Bitmap old = preview;
            preview = StickerStore.compose(src, optSquare, optOutline, caption, font);
            iv.setImageBitmap(preview);
            if (old != null && old != preview) old.recycle();
        }};
        cap.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { }
            public void afterTextChanged(Editable e) { caption = e.toString(); ui.removeCallbacks(render); ui.postDelayed(render, 180); }
        });
        CompoundButton.OnCheckedChangeListener cl = new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b2, boolean v) { optSquare = sq.isChecked(); optOutline = ol.isChecked(); render.run(); }
        };
        sq.setOnCheckedChangeListener(cl); ol.setOnCheckedChangeListener(cl);
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.END);
        Button cancel = btn("Huỷ", 0x33FFFFFF), save = btn("Lưu nhãn dán", 0xFF3DDC84);
        save.setTextColor(0xFF07140C);
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            try { if (preview == null) render.run(); StickerStore.saveBitmap(StickerActivity.this, preview); done("Đã lưu nhãn dán ✓"); }
            catch (Throwable e) { toast("Lỗi lưu: " + msg(e)); }
        }});
        row.addView(cancel); row.addView(save);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = px(10);
        root.addView(row, rp);
        setContentView(root);
        render.run();
    }

    private CheckBox box(String s, boolean v) {
        CheckBox c = new CheckBox(this); c.setText(s); c.setTextColor(0xFFDDE3EA); c.setChecked(v); c.setTypeface(font);
        if (Build.VERSION.SDK_INT >= 21) c.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF3DDC84));
        return c;
    }

    private Button btn(String s, int col) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextColor(0xFFFFFFFF); b.setTypeface(font, Typeface.BOLD);
        GradientDrawable g = new GradientDrawable(); g.setColor(col); g.setCornerRadius(px(22)); b.setBackground(g);
        b.setPadding(px(18), 0, px(18), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(44)); lp.leftMargin = px(10); b.setLayoutParams(lp);
        return b;
    }

    private int px(float v) { return (int) (v * d + 0.5f); }
    private static String msg(Throwable t) { return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName(); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private void done(String s) { toast(s); finish(); }
}
