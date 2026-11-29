package vn.hp.bskey;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** Khung chua ban phim: binh thuong (neo day) hoac noi (cua so trong suot toan man, ban phim dat tai fx/fy). */
final class Host extends FrameLayout {
    boolean floating;
    int fx = -1, fy = -1;
    int widthPct = 88;

    Host(Context c) { super(c); setClipChildren(false); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        if (!floating || getChildCount() == 0) { super.onMeasure(wSpec, hSpec); return; }
        int W = MeasureSpec.getSize(wSpec);
        int H = MeasureSpec.getSize(hSpec);
        if (MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED || H == 0) H = getResources().getDisplayMetrics().heightPixels;
        View k = getChildAt(0);
        int kw = W * widthPct / 100;
        k.measure(MeasureSpec.makeMeasureSpec(kw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(H, MeasureSpec.AT_MOST));
        setMeasuredDimension(W, H);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (!floating || getChildCount() == 0) { super.onLayout(changed, l, t, r, b); return; }
        View k = getChildAt(0);
        int W = r - l, H = b - t, kw = k.getMeasuredWidth(), kh = k.getMeasuredHeight();
        if (fx < 0) fx = (W - kw) / 2;
        if (fy < 0) fy = Math.max(0, H - kh - (int) (90 * getResources().getDisplayMetrics().density));
        fx = Math.max(0, Math.min(W - kw, fx));
        fy = Math.max(0, Math.min(H - kh, fy));
        k.layout(fx, fy, fx + kw, fy + kh);
    }
}
