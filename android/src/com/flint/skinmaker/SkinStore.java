package com.flint.skinmaker;

import android.content.Context;
import android.content.SharedPreferences;

/** 皮肤像素与体型落盘：画板页和参数页读写同一份，换页面不丢 */
public final class SkinStore {

    static final String FILE = "mcskin";

    private SkinStore() {
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** 读不出返回 null */
    public static int[] load(Context c) {
        String s = prefs(c).getString("skinBlob", null);
        if (s == null) return null;
        try {
            byte[] b = android.util.Base64.decode(s, android.util.Base64.NO_WRAP);
            if (b.length != 4096 * 4) return null;
            int[] px = new int[4096];
            for (int i = 0; i < 4096; i++)
                px[i] = (b[i * 4] << 24) | ((b[i * 4 + 1] & 255) << 16)
                        | ((b[i * 4 + 2] & 255) << 8) | (b[i * 4 + 3] & 255);
            return px;
        } catch (Exception e) {
            return null;
        }
    }

    public static void save(Context c, int[] px, String model, boolean locked) {
        if (px == null || px.length != 4096) return;
        byte[] b = new byte[4096 * 4];
        for (int i = 0; i < 4096; i++) {
            b[i * 4] = (byte) (px[i] >> 24);
            b[i * 4 + 1] = (byte) (px[i] >> 16);
            b[i * 4 + 2] = (byte) (px[i] >> 8);
            b[i * 4 + 3] = (byte) px[i];
        }
        SharedPreferences.Editor e = prefs(c).edit()
                .putString("skinBlob", android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP))
                .putBoolean("locked", locked);
        if (model != null && model.length() > 0) e.putString("viewModel", model);
        e.apply();
    }

    public static String loadModel(Context c, String def) {
        return prefs(c).getString("viewModel", def);
    }
}
