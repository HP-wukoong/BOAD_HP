package vn.hp.bskey;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Thanh ben cua che do mot tay: doi ben (⇆) va mo rong ve ban phim day du (⤢). */
final class OneHandBar extends View {
    interface Listener { void onOneHand(int action); }   // 0 = doi ben, 1 = thoat
    private final float d;
    private Listener listener;
    private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG), ps = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF a = new RectF(), b = new RectF();
    private int down = -1, accent = 0xFF3CFF8E;

    OneHandBar(Context c) {
        super(c); d = c.getResources().getDisplayMetrics().density;
        ps.setStyle(Paint.Style.STROKE); ps.setStrokeCap(Paint.Cap.ROUND); ps.setStrokeJoin(Paint.Join.ROUND);
    }
    void setListener(Listener l) { listener = l; }
    void setAccent(int c) { accent = c; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        pf.setShader(new LinearGradient(0, 0, 0, H, 0xFF0B0D11, 0xFF101419, Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, pf); pf.setShader(null);
        float s = Math.min(W * 0.7f, 52 * d), cx = W / 2f;
        a.set(cx - s / 2, H * 0.3f - s / 2, cx + s / 2, H * 0.3f + s / 2);
        b.set(cx - s / 2, H * 0.62f - s / 2, cx + s / 2, H * 0.62f + s / 2);
        for (int i = 0; i < 2; i++) {
            RectF r = i == 0 ? a : b;
            pf.setColor(down == i ? (accent & 0x00FFFFFF) | 0x44000000 : 0x1AFFFFFF); c.drawRoundRect(r, s * 0.3f, s * 0.3f, pf);
            ps.setColor((accent & 0x00FFFFFF) | 0x99000000); ps.setStrokeWidth(d); c.drawRoundRect(r, s * 0.3f, s * 0.3f, ps);
            ps.setColor(0xFFE9FCFF); ps.setStrokeWidth(2 * d);
            float u = s / 10f, x = r.centerX(), y = r.centerY();
            if (i == 0) { // ⇆
                c.drawLine(x - 3 * u, y - 1.4f * u, x + 3 * u, y - 1.4f * u, ps); c.drawLine(x + 3 * u, y - 1.4f * u, x + 1.6f * u, y - 2.8f * u, ps);
                c.drawLine(x + 3 * u, y + 1.4f * u, x - 3 * u, y + 1.4f * u, ps); c.drawLine(x - 3 * u, y + 1.4f * u, x - 1.6f * u, y + 2.8f * u, ps);
            } else { // ⤢ mo rong
                c.drawLine(x - 3 * u, y + 3 * u, x + 3 * u, y - 3 * u, ps);
                c.drawLine(x + 3 * u, y - 3 * u, x + 0.6f * u, y - 3 * u, ps); c.drawLine(x + 3 * u, y - 3 * u, x + 3 * u, y - 0.6f * u, ps);
                c.drawLine(x - 3 * u, y + 3 * u, x - 0.6f * u, y + 3 * u, ps); c.drawLine(x - 3 * u, y + 3 * u, x - 3 * u, y + 0.6f * u, ps);
            }
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        int h = a.contains(x, y) ? 0 : b.contains(x, y) ? 1 : -1;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { down = h; if (h >= 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); invalidate(); }
        else if (e.getActionMasked() == MotionEvent.ACTION_UP) { if (h >= 0 && h == down && listener != null) listener.onOneHand(h); down = -1; invalidate(); }
        else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) { down = -1; invalidate(); }
        return true;
    }
}
