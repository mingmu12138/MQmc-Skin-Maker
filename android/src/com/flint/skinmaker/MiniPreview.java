package com.flint.skinmaker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

/** 画板角落的全身小预览：固定低分辨率渲染，最近邻放大，边画边看整体 */
public class MiniPreview extends View {

    private static final int RW = 84, RH = 112;

    private final int[] fb = new int[RW * RH];
    private final Bitmap bmp = Bitmap.createBitmap(RW, RH, Bitmap.Config.ARGB_8888);
    private final Paint paint = new Paint();
    private final Rect dst = new Rect();
    private int[] skin;
    private String model = "steve";

    public MiniPreview(Context c) {
        super(c);
        paint.setFilterBitmap(false);
        paint.setAntiAlias(false);
    }

    public void setSkin(int[] px, String mdl) {
        skin = px;
        model = mdl;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (skin == null || getWidth() <= 0 || getHeight() <= 0) return;
        Skin3D.render(fb, RW, RH, -0.4f, 0.35f, 1f, skin, model);
        bmp.setPixels(fb, 0, RW, 0, 0, RW, RH);
        dst.set(0, 0, getWidth(), getHeight());
        c.drawBitmap(bmp, null, dst, paint);
    }
}
