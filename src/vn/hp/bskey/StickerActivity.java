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
    static final String ACT_CLIP = "vn.hp.bskey.STICKER_CLIP", ACT_PICK = "vn.hp.bskey.STICKER_PICK", ACT_CREATE = "vn.hp.bskey.STICKER_CREATE", ACT_EDIT = "vn.hp.bskey.STICKER_EDIT";
    static final String EXTRA_FILE = "file";
    /** luu vao muc Anh dong thay vi Nhan dan */
    static final String EXTRA_GIF = "gif";
    /** dang sua nhan dan co san: luu se thay the file nay */
    private File editFile;
    private static final int REQ_PICK = 1, REQ_CREATE = 2;
    /** man nay dang them vao muc Anh dong (khong phai Nhan dan) */
    private boolean gif;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private float d;
    private Typeface font;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        gif = getIntent() != null && getIntent().getBooleanExtra(EXTRA_GIF, false);
        StickerStore.toGif = gif;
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
        } else if (ACT_EDIT.equals(a)) {
            String n = it.getStringExtra(EXTRA_FILE);
            File f = n != null && StickerStore.validName(n) ? new File(StickerStore.dir(this), n) : null;
            Bitmap bm = null;
            try { if (f != null && f.isFile()) { byte[] by = StickerStore.readAll(new java.io.FileInputStream(f)); String kd = StickerStore.sniff(by); if (kd != null && !StickerStore.animated(by, kd)) bm = StickerStore.decode(by, 1024); } } catch (Throwable ignored) { }
            if (bm == null) { done("Nhãn dán này không chỉnh sửa được (ảnh động hoặc đã bị xoá)"); return; }
            editFile = f; optOutline = false;   // nhan cu da co vien san
            showCreator(bm);
        } else if (ACT_PICK.equals(a) || ACT_CREATE.equals(a)) {
            Intent p = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            p.addCategory(Intent.CATEGORY_OPENABLE);
            p.setType("image/*");
            if (StickerStore.toGif) { p.setType("*/*"); p.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/gif", "image/webp", "video/*"}); }   // muc Anh dong: GIF / WebP dong / video (MOV, MP4)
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
        StickerStore.toGif = gif;   // khoi phuc che do (co the da bi man khac doi trong luc chon anh)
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
            final List<String> names = new ArrayList<String>();
            String err = null;
            for (Uri u : us) {
                try {
                    if (StickerStore.toGif && VideoToWebp.isVideo(StickerActivity.this, u)) {   // video -> anh dong WebP ngay tren may
                        ui.post(new Runnable() { public void run() { toast("Đang chuyển video thành ảnh động…"); } });
                        bs.add(VideoToWebp.convert(StickerActivity.this, u, null)); names.add(displayName(u));
                        continue;
                    }
                    InputStream in = getContentResolver().openInputStream(u); if (in != null) { bs.add(StickerStore.readAll(in)); names.add(displayName(u)); }
                }
                catch (Throwable t) { err = msg(t); }
            }
            final String e = err;
            ui.post(new Runnable() { public void run() {
                if (bs.isEmpty()) { done("Không đọc được ảnh" + (e != null ? ": " + e : "")); return; }
                if (bs.size() == 1) { lastName = names.isEmpty() ? null : names.get(0); handleBytes(bs.get(0), create, true); return; }
                int ok = 0;
                for (int i = 0; i < bs.size(); i++) { File f = saveQuick(bs.get(i)); if (f != null) { ok++; autoTag(f, i < names.size() ? names.get(i) : null); } }
                done(StickerStore.toGif ? "Đã thêm " + ok + "/" + bs.size() + " ảnh động" + (ok < bs.size() ? " (bỏ qua ảnh tĩnh)" : "") : "Đã lưu " + ok + "/" + bs.size() + " nhãn dán");
            }});
        }}).start();
    }

    private String lastName;

    private String displayName(Uri u) {
        try {
            android.database.Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null) try { if (c.moveToFirst()) return c.getString(0); } finally { c.close(); }
        } catch (Throwable ignored) { }
        return u.getLastPathSegment();
    }

    private void autoTag(File f, String name) {
        String t = SmartIndex.guessTags(name);
        if (t != null) SmartIndex.get(this).addUserTags(f, t);
    }

    /** luu nhanh: anh dong giu nguyen, anh tinh thu nho ve 512 PNG */
    private File saveQuick(byte[] b) {
        try {
            String kind = StickerStore.sniff(b);
            if (kind == null) return null;
            if (StickerStore.animated(b, kind)) return StickerStore.saveRaw(this, b, kind);
            if (StickerStore.toGif) return null;   // muc Anh dong chi nhan anh dong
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
            try { File f = StickerStore.saveRaw(this, b, kind); autoTag(f, lastName); lastName = null; done("Đã lưu ảnh động ✓"); } catch (Throwable t) { done("Lỗi lưu: " + msg(t)); }
            return;
        }
        if (StickerStore.toGif) { done("Mục Ảnh động chỉ nhận ảnh động (GIF / WebP động)"); return; }
        Bitmap bm = StickerStore.decode(b, 1024);
        if (bm == null) { done("Không giải mã được ảnh"); return; }
        if (allowCreator) showCreator(bm); else { saveQuick(b); done("Đã lưu nhãn dán ✓"); }
    }

    // ---------- man tao nhan dan ----------
    private Bitmap src, preview;
    private boolean optSquare = false, optOutline = true;
    private String caption = "";

    private float cropAspect = 0;   // 0 = theo anh goc

    /** cat theo vung nguoi dung chon (co the vuot ra ngoai anh -> phan do trong suot) */
    private static Bitmap cropOut(Bitmap s, float[] c) {
        if (c == null) return s;
        float iw = s.getWidth(), ih = s.getHeight();
        float cw = (c[2] - c[0]) * iw, ch = (c[3] - c[1]) * ih;
        if (cw < 4 || ch < 4) return s;
        float k = Math.min(1f, 1024f / Math.max(cw, ch));
        Bitmap o = Bitmap.createBitmap(Math.max(1, Math.round(cw * k)), Math.max(1, Math.round(ch * k)), Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(o);
        cv.drawBitmap(s, null, new android.graphics.RectF(-c[0] * iw * k, -c[1] * ih * k, (iw - c[0] * iw) * k, (ih - c[1] * ih) * k), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        return o;
    }

    private void showCreator(Bitmap bm) {
        src = bm;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(18), px(18), px(18), px(18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF0B1020, 0xFF151034, 0xFF06131A});
        bg.setCornerRadius(px(26));
        root.setBackground(bg);
        TextView t = new TextView(this); t.setText(editFile != null ? "Sửa nhãn dán" : "Tạo nhãn dán"); t.setTextColor(0xFFFFFFFF); t.setTextSize(20); t.setTypeface(font, Typeface.BOLD);
        root.addView(t);
        TextView hint = new TextView(this); hint.setText("Kéo ảnh để chọn vùng · chụm 2 ngón để phóng to/thu nhỏ"); hint.setTextColor(0x99FFFFFF); hint.setTextSize(12); hint.setTypeface(font);
        root.addView(hint);
        // khung cat: keo / chum ngon de chon vung
        final BgCropActivity.CropView crop = new BgCropActivity.CropView(this);
        crop.grid = false;
        GradientDrawable chk = new GradientDrawable(); chk.setColor(0xFF1A1F29); chk.setCornerRadius(px(18));
        crop.setBackground(chk);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, px(250)); ip.topMargin = px(8);
        root.addView(crop, ip);
        // ti le khung
        LinearLayout ar = new LinearLayout(this); ar.setGravity(Gravity.CENTER_VERTICAL);
        final String[] an = {"Gốc", "1:1", "4:3", "3:4", "16:9"};
        final float[] av = {0, 1f, 4f / 3, 3f / 4, 16f / 9};
        final TextView[] chips = new TextView[an.length];
        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(-1, -2); arp.topMargin = px(8);
        root.addView(ar, arp);
        // xem truoc ket qua + tuy chon
        LinearLayout mid = new LinearLayout(this); mid.setGravity(Gravity.CENTER_VERTICAL);
        final ImageView iv = new ImageView(this);
        GradientDrawable pv = new GradientDrawable(); pv.setColor(0xFF2A2F3A); pv.setCornerRadius(px(14));
        iv.setBackground(pv); iv.setPadding(px(6), px(6), px(6), px(6)); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mid.addView(iv, new LinearLayout.LayoutParams(px(92), px(92)));
        LinearLayout opts = new LinearLayout(this); opts.setOrientation(LinearLayout.VERTICAL); opts.setPadding(px(12), 0, 0, 0);
        final EditText cap = new EditText(this);
        cap.setHint("Chữ trên nhãn (tuỳ chọn)"); cap.setTextColor(0xFFFFFFFF); cap.setHintTextColor(0x88FFFFFF); cap.setSingleLine(false); cap.setMaxLines(2); cap.setTypeface(font);
        opts.addView(cap);
        final CheckBox ol = box("Viền trắng kiểu sticker", optOutline);
        opts.addView(ol);
        mid.addView(opts, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2); mp.topMargin = px(8);
        root.addView(mid, mp);
        final Runnable render = new Runnable() { public void run() {
            Bitmap old = preview;
            Bitmap cut = cropOut(src, crop.crop());
            preview = StickerStore.compose(cut, false, optOutline, caption, font);
            if (cut != src && cut != preview) cut.recycle();
            iv.setImageBitmap(preview);
            if (old != null && old != preview) old.recycle();
        }};
        crop.onChange = new Runnable() { public void run() { ui.removeCallbacks(render); ui.postDelayed(render, 220); } };
        for (int q = 0; q < an.length; q++) {
            final int qi = q;
            TextView ch = new TextView(this); ch.setText(an[q]); ch.setTextSize(13); ch.setTypeface(font, Typeface.BOLD); ch.setGravity(Gravity.CENTER);
            ch.setPadding(px(4), px(7), px(4), px(7));
            ch.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                cropAspect = av[qi];
                for (int z = 0; z < chips.length; z++) styleChip(chips[z], z == qi);
                crop.set(src, cropAspect > 0 ? cropAspect : (float) src.getWidth() / src.getHeight(), null);
                ui.removeCallbacks(render); ui.postDelayed(render, 60);
            }});
            chips[q] = ch; styleChip(ch, av[q] == cropAspect);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1); if (q > 0) cp.leftMargin = px(6);
            ar.addView(ch, cp);
        }
        crop.set(src, cropAspect > 0 ? cropAspect : (float) src.getWidth() / src.getHeight(), null);
        cap.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { }
            public void afterTextChanged(Editable e) { caption = e.toString(); ui.removeCallbacks(render); ui.postDelayed(render, 180); }
        });
        ol.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b2, boolean v) { optOutline = v; render.run(); }
        });
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.END);
        Button cancel = btn("Huỷ", 0x33FFFFFF), save = btn(editFile != null ? "Lưu thay đổi" : "Lưu nhãn dán", 0xFF3DDC84);
        save.setTextColor(0xFF07140C);
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            try {
                ui.removeCallbacks(render); render.run();
                File nf = StickerStore.saveBitmap(StickerActivity.this, preview);
                SmartIndex sx = SmartIndex.get(StickerActivity.this);
                if (editFile != null) {   // thay the: giu vi tri (thoi gian), tu khoa cua nhan cu
                    long t0 = editFile.lastModified();
                    String old = sx.userTags(editFile);
                    sx.forget(editFile);
                    if (old.length() > 0) sx.setUserTags(nf, old);
                    editFile.delete(); nf.setLastModified(Math.max(t0, 1000));
                    done("Đã cập nhật nhãn dán ✓");
                } else done("Đã lưu nhãn dán ✓");
                if (caption != null && caption.trim().length() > 0) sx.addUserTags(nf, caption.trim().replace('\n', ' '));   // chu tren nhan -> tu khoa de tim
            }
            catch (Throwable e) { toast("Lỗi lưu: " + msg(e)); }
        }});
        row.addView(cancel);
        if (editFile != null) {   // giu ban cu, luu them ban moi
            Button copy = btn("Lưu bản mới", 0x332A6CFF);
            copy.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                try { ui.removeCallbacks(render); render.run(); File nf = StickerStore.saveBitmap(StickerActivity.this, preview); if (caption != null && caption.trim().length() > 0) SmartIndex.get(StickerActivity.this).addUserTags(nf, caption.trim().replace('\n', ' ')); done("Đã lưu thêm nhãn dán mới ✓"); }
                catch (Throwable e) { toast("Lỗi lưu: " + msg(e)); }
            }});
            row.addView(copy);
        }
        row.addView(save);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = px(10);
        root.addView(row, rp);
        setContentView(root);
        ui.postDelayed(render, 120);
    }

    private void styleChip(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(px(12));
        if (on) g.setColor(0xFF3DDC84); else { g.setColor(0x1AFFFFFF); g.setStroke(px(1), 0x333DDC84); }
        t.setBackground(g); t.setTextColor(on ? 0xFF07140C : 0xFFDDE3EA);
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

    @Override protected void onDestroy() { super.onDestroy(); }
}
