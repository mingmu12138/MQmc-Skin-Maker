package com.flint.skinmaker;

/**
 * 基岩版（手机 / 国际版）导出。
 *
 * <p>Java 版渲染左臂、左腿时会把贴图水平翻一次，基岩版不翻，所以同一张皮肤在基岩里
 * 左半身的花纹方向是反的。这里把左侧四块贴图翻回正常方向。
 *
 * <p>另外基岩版把第一层里的透明像素画成破洞，导出前补成紧邻的实色。
 */
public final class Bedrock {

    private Bedrock() {
    }

    /**
     * @param src 64×64 皮肤（Java 版布局）
     * @param slim true 表示纤细（3 格手臂）皮肤，手臂贴图展开 14 列
     * @return 可直接给基岩版用的 64×64 皮肤
     */
    public static int[] convert(int[] src, boolean slim) {
        int[] px = src.clone();
        int armW = slim ? 14 : 16;
        flip(px, 32, 48, armW, 16);   // 左臂
        flip(px, 48, 48, armW, 16);   // 左袖
        flip(px, 16, 48, 16, 16);     // 左腿
        flip(px, 0, 48, 16, 16);      // 左裤
        solidify(px);
        return px;
    }

    /** 在矩形范围内水平镜像 */
    static void flip(int[] px, int x0, int y0, int w, int h) {
        for (int y = y0; y < y0 + h; y++) {
            for (int i = 0; i < w / 2; i++) {
                int a = y * 64 + x0 + i;
                int b = y * 64 + x0 + w - 1 - i;
                int t = px[a];
                px[a] = px[b];
                px[b] = t;
            }
        }
    }

    /** 头 / 躯干 / 手臂 / 腿 六个区的矩形 */
    private static final int[][] BOXES = {
            {0, 0, 32, 16},    // 头
            {16, 16, 24, 16},  // 躯干
            {40, 16, 16, 16},  // 右臂
            {0, 16, 16, 16},   // 右腿
            {32, 48, 16, 16},  // 左臂
            {16, 48, 16, 16}   // 左腿
    };

    /** 第一层里的透明像素换成半径内最近的实色，最多补 3 轮 */
    static void solidify(int[] px) {
        for (int pass = 0; pass < 3; pass++) {
            boolean changed = false;
            for (int[] b : BOXES) {
                for (int y = b[1]; y < b[1] + b[3]; y++) {
                    for (int x = b[0]; x < b[0] + b[2]; x++) {
                        int i = y * 64 + x;
                        if (EmptyGrid.MASK[i]) continue;
                        if ((px[i] >>> 24) != 0) continue;
                        int c = nearest(px, b, x, y);
                        if (c != 0) {
                            px[i] = c | 0xFF000000;
                            changed = true;
                        }
                    }
                }
            }
            if (!changed) break;
        }
    }

    /** 同一矩形内向外找最近的不透明像素，返回 0 表示没找到 */
    static int nearest(int[] px, int[] b, int x, int y) {
        for (int r = 1; r <= 8; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dy) != r) continue;
                    int nx = x + dx, ny = y + dy;
                    if (nx < b[0] || nx >= b[0] + b[2] || ny < b[1] || ny >= b[1] + b[3]) continue;
                    int c = px[ny * 64 + nx];
                    if ((c >>> 24) != 0) return c;
                }
            }
        }
        return 0;
    }

    /** 48×48 以外的地方（比如外层）保持原样，这里只做整体兜底：整张图没有半透明 */
    public static int[] opaque(int[] src) {
        int[] px = src.clone();
        for (int i = 0; i < px.length; i++) {
            if (EmptyGrid.MASK[i]) continue;   // 空闲格里的动画像素保持原样
            int a = px[i] >>> 24;
            if (a != 0 && a != 255) px[i] = (px[i] & 0xFFFFFF) | 0xFF000000;
        }
        return px;
    }
}