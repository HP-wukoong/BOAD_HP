package vn.hp.bskey;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** Khung chua ban phim: binh thuong (neo day) hoac noi (cua so trong suot toan man, ban phim dat tai fx/fy). */
final class Host extends FrameLayout {
    boolean floating;
    int fx = -1, fy = -1;
    int widthPct = 88;
    /** che do mot tay: 0 tat, 1 ban phim ben trai, 2 ben phai; side = thanh nut o phan con lai */
    int oneHand; int ohPct = 80; View side;
    /** AKUMA man ngang kieu "giu ti le": rong toi da cua ban phim (0 = khong gioi han); hai ben ve nen mo */
    int maxKw = 0; android.graphics.Bitmap sideBg; int sideDim = 0x99000000;
    private android.graphics.Bitmap sideSmall;
    private final android.graphics.Paint sp = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);

    Host(Context c) { super(c); setClipChildren(false); setWillNotDraw(false); }

    @Override protected void onDraw(android.graphics.Canvas cv) {
        if (floating || getChildCount() == 0) return;
        View k = getChildAt(0);
        if (k.getWidth() >= getWidth() || sideBg == null) return;
        // nen mo: anh thu nho roi phong to lai (mo nhanh, khong ton CPU)
        if (sideSmall == null) { try { int w = Math.max(8, sideBg.getWidth() / 24), h = Math.max(8, sideBg.getHeight() / 24); sideSmall = android.graphics.Bitmap.createScaledBitmap(sideBg, w, h, true); } catch (Throwable t) { return; } }
        float W = getWidth(), H = getHeight();
        float s = Math.max(W / sideSmall.getWidth(), H / sideSmall.getHeight());
        float bw = sideSmall.getWidth() * s, bh = sideSmall.getHeight() * s;
        cv.drawBitmap(sideSmall, null, new android.graphics.RectF((W - bw) / 2, (H - bh) / 2, (W + bw) / 2, (H + bh) / 2), sp);
        cv.drawColor(sideDim);
    }
    void setSideBg(android.graphics.Bitmap b) { if (b != sideBg) { sideBg = b; sideSmall = null; invalidate(); } }

    /** lop phu (bang nhan dan) luon trung kich thuoc voi ban phim */
    private void measureOverlay() {
        View k = getChildAt(0);
        for (int i = 1; i < getChildCount(); i++) {
            View o = getChildAt(i);
            if (o.getVisibility() == GONE || o == side) continue;
            o.measure(MeasureSpec.makeMeasureSpec(k.getMeasuredWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(k.getMeasuredHeight(), MeasureSpec.EXACTLY));
        }
    }
    private void layoutOverlay() {
        View k = getChildAt(0);
        for (int i = 1; i < getChildCount(); i++) {
            View o = getChildAt(i);
            if (o.getVisibility() == GONE || o == side) continue;
            o.layout(k.getLeft(), k.getTop(), k.getRight(), k.getBottom());
        }
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        if (getChildCount() == 0) { super.onMeasure(wSpec, hSpec); return; }
        if (!floating) {
            View k = getChildAt(0);
            int W = MeasureSpec.getSize(wSpec);
            int kw = oneHand != 0 ? W * ohPct / 100 : W;
            if (maxKw > 0) kw = Math.min(kw, maxKw);
            k.measure(MeasureSpec.makeMeasureSpec(kw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(hSpec), MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED ? MeasureSpec.UNSPECIFIED : MeasureSpec.AT_MOST));
            measureOverlay();
            if (side != null && side.getVisibility() != GONE) side.measure(MeasureSpec.makeMeasureSpec(W - kw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(k.getMeasuredHeight(), MeasureSpec.EXACTLY));
            setMeasuredDimension(W, k.getMeasuredHeight());
            return;
        }
        int W = MeasureSpec.getSize(wSpec);
        int H = MeasureSpec.getSize(hSpec);
        if (MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED || H == 0) H = getResources().getDisplayMetrics().heightPixels;
        View k = getChildAt(0);
        int kw = W * widthPct / 100;
        k.measure(MeasureSpec.makeMeasureSpec(kw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(H, MeasureSpec.AT_MOST));
        measureOverlay();
        setMeasuredDimension(W, H);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (getChildCount() == 0) return;
        if (!floating) {
            View k = getChildAt(0);
            int W = r - l, kw = k.getMeasuredWidth(), kh = k.getMeasuredHeight();
            int kx = oneHand == 2 ? W - kw : oneHand == 1 ? 0 : (W - kw) / 2;
            k.layout(kx, 0, kx + kw, kh);
            if (side != null && side.getVisibility() != GONE) { int sx = oneHand == 2 ? 0 : kw; side.layout(sx, 0, sx + side.getMeasuredWidth(), kh); }
            invalidate();
            layoutOverlay();
            return;
        }
        View k = getChildAt(0);
        int W = r - l, H = b - t, kw = k.getMeasuredWidth(), kh = k.getMeasuredHeight();
        if (fx < 0) fx = (W - kw) / 2;
        if (fy < 0) fy = Math.max(0, H - kh - (int) (90 * getResources().getDisplayMetrics().density));
        fx = Math.max(0, Math.min(W - kw, fx));
        fy = Math.max(0, Math.min(H - kh, fy));
        k.layout(fx, fy, fx + kw, fy + kh);
        layoutOverlay();
    }
}
