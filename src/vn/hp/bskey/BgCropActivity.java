package vn.hp.bskey;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Chon anh nen tu thu vien va canh khung cho ban phim.
 * Buoc 1: khung man hinh doc · Buoc 2: khung man hinh ngang. Khung dung ti le that cua ban phim,
 * anh chi phong to/thu nho deu (khong bao gio meo); "Toan anh" giu tron anh, phan trong phu nen mo.
 */
public final class BgCropActivity extends Activity {
    static final String EXTRA_RECROP = "recrop";
    private static final int REQ = 7;
    private float d;
    private Typeface font;
    private Bitmap img;
    private CropView cv;
    private TextView title, next;
    private int step = 0;
    private boolean fromSaved;
    private final float[][] crops = new float[2][];
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        try { font = Typeface.createFromAsset(getAssets(), "Lexend.ttf"); } catch (Throwable t) { font = Typeface.DEFAULT; }
        getWindow().setStatusBarColor(0xFF07090D);
        getWindow().setNavigationBarColor(0xFF07090D);
        buildUi();
        File src = new File(getFilesDir(), "bg_src.jpg");
        if (getIntent().getBooleanExtra(EXTRA_RECROP, false) && src.exists()) {
            img = BitmapFactory.decodeFile(src.getPath());
            if (img != null) { fromSaved = true; startStep(0); return; }
        }
        pick();
    }

    private void pick() {
        Intent p = new Intent(Intent.ACTION_PICK);
        p.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        try { startActivityForResult(p, REQ); return; } catch (Throwable ignored) { }
        Intent o = new Intent(Intent.ACTION_OPEN_DOCUMENT); o.addCategory(Intent.CATEGORY_OPENABLE); o.setType("image/*");
        try { startActivityForResult(o, REQ); } catch (Throwable t) { toast("Không mở được thư viện ảnh"); finish(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ) return;
        final Uri u = data == null ? null : data.getData();
        if (res != RESULT_OK || u == null) { finish(); return; }
        title.setText("Đang mở ảnh…");
        new Thread(new Runnable() { public void run() {
            final Bitmap bm = load(u);
            ui.post(new Runnable() { public void run() {
                if (bm == null) { toast("Không đọc được ảnh này"); finish(); return; }
                img = bm; fromSaved = false; crops[0] = crops[1] = null; startStep(0);
            }});
        }}).start();
    }

    /** doc anh: thu nho toi da 2560px canh dai, xoay theo EXIF */
    private Bitmap load(Uri u) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            InputStream in = getContentResolver().openInputStream(u); BitmapFactory.decodeStream(in, null, o); in.close();
            int longS = Math.max(o.outWidth, o.outHeight), ss = 1;
            while (longS / (ss * 2) >= 2560) ss *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = ss;
            in = getContentResolver().openInputStream(u); Bitmap bm = BitmapFactory.decodeStream(in, null, o2); in.close();
            if (bm == null) return null;
            int rot = 0;
            try {
                in = getContentResolver().openInputStream(u);
                android.media.ExifInterface ex = new android.media.ExifInterface(in); in.close();
                int ori = ex.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
                rot = ori == 6 ? 90 : ori == 3 ? 180 : ori == 8 ? 270 : 0;
            } catch (Throwable ignored) { }
            float lim = 2560f / Math.max(bm.getWidth(), bm.getHeight());
            if (rot != 0 || lim < 1) {
                Matrix m = new Matrix(); if (lim < 1) m.postScale(lim, lim); if (rot != 0) m.postRotate(rot);
                Bitmap r = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
                if (r != bm) bm.recycle();
                bm = r;
            }
            return bm;
        } catch (Throwable t) { return null; }
    }

    // ================= giao dien =================
    private void buildUi() {
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF07090D);
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        title = text("Chọn ảnh nền", 17, 0xFF3DFFB0); title.setPadding(dp(18), dp(18), dp(18), dp(2));
        col.addView(title);
        TextView hint = text("Kéo để di chuyển · chụm 2 ngón để phóng to/thu nhỏ. Ảnh giữ nguyên tỉ lệ, không bị kéo méo.", 12, 0xFF8A93A6);
        hint.setPadding(dp(18), 0, dp(18), dp(6));
        col.addView(hint);
        cv = new CropView(this);
        col.addView(cv, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout r1 = new LinearLayout(this); r1.setPadding(dp(12), dp(6), dp(12), 0);
        r1.addView(btn("◱ Toàn ảnh", false, new View.OnClickListener() { public void onClick(View v) { cv.fit(false); } }), lw(0));
        r1.addView(btn("▣ Phủ kín", false, new View.OnClickListener() { public void onClick(View v) { cv.fit(true); } }), lw(dp(8)));
        r1.addView(btn("🖼 Ảnh khác", false, new View.OnClickListener() { public void onClick(View v) { pick(); } }), lw(dp(8)));
        col.addView(r1);
        LinearLayout r2 = new LinearLayout(this); r2.setPadding(dp(12), dp(8), dp(12), dp(16));
        r2.addView(btn("Huỷ", false, new View.OnClickListener() { public void onClick(View v) { if (step == 1) startStep(0); else finish(); } }), lw(0));
        next = btn("Tiếp ›", true, new View.OnClickListener() { public void onClick(View v) { advance(); } });
        r2.addView(next, lw(dp(8)));
        col.addView(r2);
        setContentView(root);
    }

    private void startStep(int s) {
        step = s;
        SharedPreferences p = Prefs.sp(this);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float longS = Math.max(dm.widthPixels, dm.heightPixels), shortS = Math.min(dm.widthPixels, dm.heightPixels);
        float a = s == 0 ? p.getFloat("kbar_p", Skin.BW / Skin.BH) : p.getFloat("kbar_l", longS / (shortS * 0.52f));
        title.setText(s == 0 ? "① Khung bàn phím — màn hình dọc" : "② Khung bàn phím — màn hình ngang");
        next.setText(s == 0 ? "Tiếp ›" : "✓ Lưu ảnh nền");
        float[] prev = crops[s];
        if (prev == null && fromSaved) prev = Prefs.rect4(p.getString(s == 0 ? "bg_p" : "bg_l", ""));
        cv.set(img, a, prev);
    }

    private void advance() {
        if (img == null) return;
        crops[step] = cv.crop();
        if (step == 0) { startStep(1); return; }
        next.setEnabled(false); title.setText("Đang lưu…");
        final Bitmap bm = img;
        new Thread(new Runnable() { public void run() {
            boolean ok = fromSaved;   // cat lai anh cu: khong nen lai (giu chat luong)
            if (!ok) try {
                File tmp = new File(getFilesDir(), "bg_src.tmp");
                FileOutputStream out = new FileOutputStream(tmp);
                ok = bm.compress(Bitmap.CompressFormat.JPEG, 93, out); out.close();
                ok = ok && tmp.renameTo(new File(getFilesDir(), "bg_src.jpg"));
            } catch (Throwable ignored) { }
            final boolean fok = ok;
            ui.post(new Runnable() { public void run() {
                if (!fok) { toast("Không lưu được ảnh"); next.setEnabled(true); return; }
                Prefs.sp(BgCropActivity.this).edit().putBoolean("bg_on", true)
                    .putString("bg_p", join(crops[0])).putString("bg_l", join(crops[1]))
                    .putLong("bg_ver", System.currentTimeMillis()).apply();
                toast("Đã đặt ảnh nền cho bàn phím ✓");
                setResult(RESULT_OK); finish();
            }});
        }}).start();
    }

    private static String join(float[] c) { return c[0] + "," + c[1] + "," + c[2] + "," + c[3]; }

    private TextView text(String s, int sz, int col) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sz); t.setTextColor(col); t.setTypeface(font); return t; }
    private TextView btn(String s, boolean primary, View.OnClickListener l) {
        TextView t = text(s, 14, primary ? 0xFF06110B : 0xFFDDE6F0);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(8), dp(12), dp(8), dp(12)); t.setSingleLine(true);
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(14));
        if (primary) g.setColor(0xFF3DFFB0); else { g.setColor(0x1AFFFFFF); g.setStroke(dp(1), 0x333DFFB0); }
        t.setBackground(g); t.setOnClickListener(l);
        return t;
    }
    private LinearLayout.LayoutParams lw(int left) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = left; return lp; }
    private int dp(float v) { return (int) (v * d + 0.5f); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ================= khung cat =================
    static final class CropView extends View {
        private Bitmap img, small;
        private float aspect = 1.3f;
        private float sc = 1, tx, ty;   // anh -> man hinh
        private final RectF frame = new RectF();
        private float[] pending;
        private final Paint pb = new Paint(Paint.FILTER_BITMAP_FLAG), pf = new Paint(Paint.ANTI_ALIAS_FLAG), ps = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ScaleGestureDetector sg;
        private float lx, ly; private int pid = -1;
        private final float d;
        /** luoi phim xem truoc (anh nen ban phim); tat khi dung de cat nhan dan */
        boolean grid = true;
        /** goi sau moi lan doi vung cat */
        Runnable onChange;
        private void changed() { if (onChange != null) onChange.run(); }

        CropView(android.content.Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            ps.setStyle(Paint.Style.STROKE);
            sg = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector g) {
                    float f = g.getScaleFactor(), ns = Math.max(minScale(), Math.min(maxScale(), sc * f));
                    f = ns / sc;
                    tx = g.getFocusX() - (g.getFocusX() - tx) * f; ty = g.getFocusY() - (g.getFocusY() - ty) * f;
                    sc = ns; clamp(); invalidate(); changed(); return true;
                }
            });
        }

        void set(Bitmap b, float a, float[] crop) {
            if (b != img) { img = b; small = null; }
            aspect = a; pending = crop;
            if (getWidth() > 0) layoutFrame(); else requestLayout();
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { if (img != null) { if (frame.width() > 0 && pending == null) pending = crop(); layoutFrame(); } }

        private void layoutFrame() {
            float m = 18 * d, W = getWidth() - 2 * m, H = getHeight() - 2 * m;
            float fw = W, fh = fw / aspect;
            if (fh > H) { fh = H; fw = fh * aspect; }
            frame.set((getWidth() - fw) / 2, (getHeight() - fh) / 2, (getWidth() + fw) / 2, (getHeight() + fh) / 2);
            if (pending != null && img != null) {   // khoi phuc vung cat cu
                float iw = img.getWidth(), ih = img.getHeight();
                float cw = (pending[2] - pending[0]) * iw;
                sc = frame.width() / cw;
                tx = frame.left - pending[0] * iw * sc; ty = frame.top - pending[1] * ih * sc;
                float want = frame.height() / sc, have = (pending[3] - pending[1]) * ih;   // ti le khung co the da doi
                ty += (want - have) / 2 * sc;
                pending = null; clamp();
            } else fit(true);
        }

        private float coverScale() { return Math.max(frame.width() / img.getWidth(), frame.height() / img.getHeight()); }
        private float containScale() { return Math.min(frame.width() / img.getWidth(), frame.height() / img.getHeight()); }
        private float minScale() { return containScale(); }
        private float maxScale() { return Math.max(coverScale() * 6, containScale()); }

        void fit(boolean cover) {
            if (img == null || frame.width() <= 0) return;
            sc = cover ? coverScale() : containScale();
            tx = frame.centerX() - img.getWidth() * sc / 2; ty = frame.centerY() - img.getHeight() * sc / 2;
            invalidate(); changed();
        }

        /** anh nho hon khung theo chieu nao thi can giua chieu do; lon hon thi phai phu kin khung */
        private void clamp() {
            float w = img.getWidth() * sc, h = img.getHeight() * sc;
            if (w <= frame.width()) tx = frame.centerX() - w / 2; else tx = Math.min(frame.left, Math.max(frame.right - w, tx));
            if (h <= frame.height()) ty = frame.centerY() - h / 2; else ty = Math.min(frame.top, Math.max(frame.bottom - h, ty));
        }

        /** vung khung tren anh goc, chuan hoa 0..1 (co the vuot ra ngoai khi chon "toan anh") */
        float[] crop() {
            float iw = img.getWidth() * sc, ih = img.getHeight() * sc;
            return new float[]{(frame.left - tx) / iw, (frame.top - ty) / ih, (frame.right - tx) / iw, (frame.bottom - ty) / ih};
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (img == null) return true;
            sg.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: pid = e.getPointerId(0); lx = e.getX(); ly = e.getY(); break;
                case MotionEvent.ACTION_POINTER_UP: case MotionEvent.ACTION_POINTER_DOWN: {
                    int i = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == 0 ? 1 : 0;
                    if (i < e.getPointerCount()) { pid = e.getPointerId(i); lx = e.getX(i); ly = e.getY(i); }
                    break;
                }
                case MotionEvent.ACTION_MOVE: {
                    int i = e.findPointerIndex(pid);
                    if (i < 0) break;
                    if (!sg.isInProgress()) { tx += e.getX(i) - lx; ty += e.getY(i) - ly; clamp(); invalidate(); changed(); }
                    lx = e.getX(i); ly = e.getY(i);
                    break;
                }
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            if (img == null || frame.width() <= 0) return;
            float iw = img.getWidth() * sc, ih = img.getHeight() * sc;
            boolean gap = tx > frame.left + 0.5f || ty > frame.top + 0.5f || tx + iw < frame.right - 0.5f || ty + ih < frame.bottom - 0.5f;
            if (gap) { // xem truoc phan nen mo y nhu tren ban phim
                if (small == null) small = Bitmap.createScaledBitmap(img, Math.max(8, img.getWidth() / 24), Math.max(8, img.getHeight() / 24), true);
                c.save(); c.clipRect(frame);
                float s = Math.max(frame.width() / small.getWidth(), frame.height() / small.getHeight());
                float w = small.getWidth() * s, h = small.getHeight() * s;
                c.drawBitmap(small, null, new RectF(frame.centerX() - w / 2, frame.centerY() - h / 2, frame.centerX() + w / 2, frame.centerY() + h / 2), pb);
                c.drawColor(0x66000000);
                c.restore();
            }
            c.drawBitmap(img, null, new RectF(tx, ty, tx + iw, ty + ih), pb);
            // ngoai khung: toi
            Path out = new Path(); out.setFillType(Path.FillType.EVEN_ODD);
            out.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW); out.addRect(frame, Path.Direction.CW);
            pf.setColor(0xC807090D); c.drawPath(out, pf);
            // luoi phim mo de hinh dung vi tri phim
            if (grid) {
            ps.setStrokeWidth(d); ps.setColor(0x403DFFB0);
            float tb = frame.height() * Skin.TOOLBAR / Skin.BH;
            c.drawLine(frame.left, frame.top + tb, frame.right, frame.top + tb, ps);
            for (int i = 1; i < 4; i++) { float y = frame.top + tb + (frame.height() - tb) * i / 4f; c.drawLine(frame.left, y, frame.right, y, ps); }
            for (int i = 1; i < 10; i++) { float x = frame.left + frame.width() * i / 10f; c.drawLine(x, frame.top + tb, x, frame.top + tb + (frame.height() - tb) / 4f, ps); }
            } else {   // luoi 1/3 khi cat anh
                ps.setStrokeWidth(d); ps.setColor(0x55FFFFFF);
                for (int i = 1; i < 3; i++) { float x = frame.left + frame.width() * i / 3f, y = frame.top + frame.height() * i / 3f; c.drawLine(x, frame.top, x, frame.bottom, ps); c.drawLine(frame.left, y, frame.right, y, ps); }
            }
            ps.setStrokeWidth(2 * d); ps.setColor(0xFF3DFFB0);
            c.drawRoundRect(frame, 6 * d, 6 * d, ps);
        }
    }
}
