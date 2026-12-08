package com.flint.skinmaker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** 3D 预览：每帧把软件渲染结果贴到 Bitmap 上。 */
public class SkinView extends View {

    private int[] skin;
    private String model = "steve";
    private float yaw = -0.45f, pitch = 0.38f, zoom = 1f;

    private int[] fb;
    private Bitmap bitmap;
    private final Paint paint = new Paint();
    private final android.graphics.Rect dst = new android.graphics.Rect();

    private float lastX, lastY, prevDist;

    public SkinView(Context c) {
        super(c);
        paint.setFilterBitmap(false);
        paint.setAntiAlias(false);
    }

    public void setSkin(int[] px, String mdl) {
        this.skin = px;
        this.model = mdl;
        invalidate();
    }

    public void setModel(String mdl) {
        this.model = mdl;
        invalidate();
    }

    public void resetView() {
        yaw = -0.45f;
        pitch = 0.38f;
        zoom = 1f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        // 大屏按 1/2 分辨率渲染再最近邻放大，省一半以上的像素开销
        int rw = w, rh = h;
        while (rw * rh > 700000) {
            rw /= 2;
            rh /= 2;
        }
        if (rw < 1) rw = 1;
        if (rh < 1) rh = 1;
        if (fb == null || fb.length != rw * rh) {
            fb = new int[rw * rh];
            bitmap = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888);
        }
        canvas.drawColor(0xFF10151C);
        if (skin == null) {
            paint.setColor(0xFF8A939E);
            paint.setTextSize(getResources().getDisplayMetrics().density * 12f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("还没有皮肤", w / 2f, h / 2f, paint);
            return;
        }
        Skin3D.render(fb, rw, rh, yaw, pitch, zoom, skin, model);
        bitmap.setPixels(fb, 0, rw, 0, 0, rw, rh);
        if (rw == w && rh == h) {
            canvas.drawBitmap(bitmap, 0, 0, paint);
        } else {
            dst.set(0, 0, w, h);
            canvas.drawBitmap(bitmap, null, dst, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX();
                lastY = e.getY();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                prevDist = spacing(e);
                break;
            case MotionEvent.ACTION_POINTER_UP:
                prevDist = 0f;
                break;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() >= 2) {
                    float d = spacing(e);
                    if (prevDist > 1f && d > 1f) {
                        zoom = clamp(zoom * d / prevDist, 0.55f, 2.6f);
                    }
                    prevDist = d;
                } else {
                    float x = e.getX(), y = e.getY();
                    yaw += (x - lastX) * 0.012f;
                    pitch = clamp(pitch + (y - lastY) * 0.008f, -0.75f, 1.05f);
                    lastX = x;
                    lastY = y;
                }
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    private float spacing(MotionEvent e) {
        if (e.getPointerCount() < 2) return 0f;
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
