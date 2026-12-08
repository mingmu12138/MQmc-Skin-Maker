package com.flint.skinmaker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** HSV 调色盘：上方是饱和度/明度方块，下方是色相条 */
public class ColorPickerView extends View {

    public interface OnColor {
        void onColor(int rgb);
    }

    static final int[] HUE = {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF,
            0xFF0000FF, 0xFFFF00FF, 0xFFFF0000};

    private final Paint solid = new Paint();
    private final Paint whiteFade = new Paint();
    private final Paint blackFade = new Paint();
    private final Paint hueBar = new Paint();
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF svRect = new RectF();
    private final RectF hueRect = new RectF();
    private final float[] hsv = new float[3];

    private float h = 210f, s = 0.5f, v = 0.85f;
    private int mode = 0;
    private OnColor listener;

    public ColorPickerView(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f * getResources().getDisplayMetrics().density);
        ring.setColor(0xFFFFFFFF);
        small.setStyle(Paint.Style.STROKE);
        small.setStrokeWidth(1f * getResources().getDisplayMetrics().density);
        small.setColor(0xFF000000);
    }

    public void setOnColor(OnColor l) {
        listener = l;
    }

    public void setColor(int rgb) {
        Color.colorToHSV(rgb | 0xFF000000, hsv);
        h = hsv[0];
        s = hsv[1];
        v = hsv[2];
        refresh();
    }

    public int getRgb() {
        return Color.HSVToColor(new float[]{h, s, v});
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED
                ? (int) dp(240) : MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onSizeChanged(int w, int hh, int ow, int oh) {
        super.onSizeChanged(w, hh, ow, oh);
        float pad = dp(12);
        float hueH = dp(26);
        float gap = dp(20);
        float avail = w - pad * 2;
        float svH = Math.min(avail, hh - pad * 2 - hueH - gap);
        if (svH < dp(60)) svH = dp(60);
        svRect.set(pad, pad, pad + avail, pad + svH);
        hueRect.set(pad, pad + svH + gap, w - pad, pad + svH + gap + hueH);
        refresh();
    }

    /** 色相变了就重建渐变 */
    private void refresh() {
        if (svRect.width() <= 0 || hueRect.width() <= 0) return;
        solid.setColor(Color.HSVToColor(new float[]{h, 1f, 1f}));
        whiteFade.setShader(new LinearGradient(svRect.left, 0, svRect.right, 0,
                0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        blackFade.setShader(new LinearGradient(0, svRect.top, 0, svRect.bottom,
                0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
        hueBar.setShader(new LinearGradient(hueRect.left, 0, hueRect.right, 0,
                HUE, null, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawRect(svRect, solid);
        c.drawRect(svRect, whiteFade);
        c.drawRect(svRect, blackFade);
        c.drawRect(hueRect, hueBar);

        float cx = svRect.left + s * svRect.width();
        float cy = svRect.bottom - v * svRect.height();
        c.drawCircle(cx, cy, dp(7), ring);
        c.drawCircle(cx, cy, dp(5), small);

        float hx = hueRect.left + (h / 360f) * hueRect.width();
        float midY = (hueRect.top + hueRect.bottom) / 2f;
        c.drawCircle(hx, midY, dp(9), ring);
        c.drawCircle(hx, midY, dp(7), small);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (svRect.contains(e.getX(), e.getY())) mode = 1;
                else if (hueRect.contains(e.getX(), e.getY())) mode = 2;
                else mode = 0;
                if (mode != 0) apply(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode != 0) apply(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mode = 0;
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void apply(float x, float y) {
        if (mode == 1) {
            s = clamp((x - svRect.left) / svRect.width());
            v = 1f - clamp((y - svRect.top) / svRect.height());
        } else if (mode == 2) {
            h = clamp((x - hueRect.left) / hueRect.width()) * 359.9f;
        }
        refresh();
        if (listener != null) listener.onColor(getRgb());
    }

    private float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
