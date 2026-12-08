package com.flint.skinmaker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 自由调色弹窗：HSV 调色盘 + 实时十六进制码 + 当前色块预览 */
public final class ColorWheel {

    public interface OnPick {
        void onPick(int rgb);
    }

    private ColorWheel() {
    }

    public static void show(final Activity act, int init, final OnPick pick) {
        final ColorPickerView cp = new ColorPickerView(act);
        cp.setColor(init);

        final TextView hex = new TextView(act);
        hex.setTextSize(13);
        hex.setText(hexOf(cp.getRgb()));

        final ViewGroup swatch = new LinearLayout(act);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(6 * act.getResources().getDisplayMetrics().density);
        bg.setColor(cp.getRgb());
        bg.setStroke(1, 0xFF333A44);
        swatch.setBackground(bg);

        final LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.addView(swatch, new LinearLayout.LayoutParams(
                (int) (28 * act.getResources().getDisplayMetrics().density),
                (int) (28 * act.getResources().getDisplayMetrics().density)));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hl.leftMargin = (int) (10 * act.getResources().getDisplayMetrics().density);
        row.addView(hex, hl);

        cp.setOnColor(new ColorPickerView.OnColor() {
            public void onColor(int rgb) {
                hex.setText(hexOf(rgb));
                GradientDrawable bg2 = new GradientDrawable();
                bg2.setCornerRadius(6 * act.getResources().getDisplayMetrics().density);
                bg2.setColor(rgb);
                bg2.setStroke(1, 0xFF333A44);
                swatch.setBackground(bg2);
            }
        });

        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (14 * act.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad / 2);
        float hpx = 250 * act.getResources().getDisplayMetrics().density;
        box.addView(cp, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) hpx));
        box.addView(row);

        new AlertDialog.Builder(act)
                .setTitle("调色盘")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("用这个", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        pick.onPick(cp.getRgb());
                    }
                })
                .show();
    }

    static String hexOf(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }
}
