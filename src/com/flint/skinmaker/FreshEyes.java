package com.flint.skinmaker;

/**
 * Fresh Moves 兼容的眼睛画法：按 IthanMendoza/Fresh-Moves wiki 的格位摆眼睛，
 * 并把眼睛正上方一行填成眼睑色（眨眼动画靠这一行盖住眼睛，否则会出现 eye duplication）。
 * 坐标一律是脸的 8×8 面内坐标，落在 64×64 的 x=8..15 / y=8..15。
 * 纯 Java，两端共用；颜色入参按纯 RGB 处理，写出时再补 mask（Art 走 0，SkinGen 走 0xFF000000）。
 */
public final class FreshEyes {

    private FreshEyes() {
    }

    /** 教程里的六种眼睛尺寸：宽 × 高 */
    public static final int[][] SIZE = {{1, 1}, {1, 2}, {1, 3}, {2, 1}, {2, 2}, {2, 3}};

    public static final String[] TYPE_NAMES = {"1×1", "1×2", "1×3", "2×1", "2×2", "2×3"};

    /** 四档眼位：眼睛底行。下 6 / 中下 5 / 中上 4 / 上 3 */
    public static final String[] POS_NAMES = {"下", "中下", "中上", "上"};

    private static final int[] POS_BOTTOM = {6, 5, 4, 3};

    /** 头发占住脸的第 0–2 行，眼睑行最早只能落在第 3 行 */
    private static final int LID_MIN_ROW = 3;

    public static int typeIndex(int w, int h) {
        for (int k = 0; k < SIZE.length; k++)
            if (SIZE[k][0] == w && SIZE[k][1] == h) return k;
        return 3;
    }

    /** 眼睛顶行：由眼位和高度推出来，再压进可用范围 */
    public static int topRow(int eyeH, int pos) {
        int p = pos < 0 ? 0 : (pos > 3 ? 3 : pos);
        int r = POS_BOTTOM[p] - eyeH + 1;
        if (r - 1 < LID_MIN_ROW) r = LID_MIN_ROW + 1;
        if (r + eyeH - 1 > 7) r = 8 - eyeH;
        return r;
    }

    /**
     * 在脸的 8×8 面里画一对眼睛。
     *
     * @param px        64×64 像素数组
     * @param u,v       脸正面左上角
     * @param eyeW,eyeH 单只眼宽高
     * @param pos       眼位 0–3
     * @param white     眼白
     * @param pupil     瞳色
     * @param lid       眼睑色（眼睛正上方那一行）
     * @param brow      眉色
     * @param skin      肤色
     * @param mask      写出的 alpha 掩码，Art 用 0，SkinGen 用 0xFF000000
     */
    public static void apply(int[] px, int u, int v, int eyeW, int eyeH, int pos,
                             int white, int pupil, int lid, int brow, int skin, int mask) {
        if (eyeW < 1 || eyeW > 3 || eyeH < 1 || eyeH > 3) return;
        int r = topRow(eyeH, pos);

        // 眼睑：眼睛正上方一行，宽度与眼睛一致。这一行是眨眼动画的遮罩，必须实色
        for (int i = 0; i < eyeW; i++) {
            put(px, u, v, 1 + i, r - 1, lid, mask);
            put(px, u, v, 7 - eyeW + i, r - 1, lid, mask);
        }

        // 左右眼：外侧列眼白、内侧列瞳孔，和教程 2×2 的排法一致；单列眼整格是瞳
        for (int j = 0; j < eyeH; j++) {
            int row = r + j;
            boolean lastRow = j == eyeH - 1;
            for (int i = 0; i < eyeW; i++) {
                boolean inner = eyeW == 1 || i == eyeW - 1;
                int c;
                if (eyeW == 1) c = pupil;
                else c = inner ? pupil : white;
                if (eyeW > 1 && j == 0 && !inner) c = Art.lit(white);
                if (eyeW > 1 && lastRow && inner) c = Art.sh(pupil, 0.94f);
                put(px, u, v, 1 + i, row, c, mask);
                put(px, u, v, 7 - eyeW + i, row, c, mask);
            }
        }

        // 眉毛让到眼睑上面一行，压不下就不画（头发已经盖到第 2 行）
        int browRow = r - 2;
        if (browRow >= LID_MIN_ROW) {
            put(px, u, v, 1, browRow, brow, mask);
            put(px, u, v, 2, browRow, brow, mask);
            put(px, u, v, 5, browRow, brow, mask);
            put(px, u, v, 6, browRow, brow, mask);
        }

        // 鼻子：眼睛下面一行，还有空就放
        int noseRow = r + eyeH;
        if (noseRow <= 6) {
            put(px, u, v, 3, noseRow, Art.dark(skin), mask);
            put(px, u, v, 4, noseRow, Art.dark(skin), mask);
        }

        // 嘴固定留在最后一行，两侧腮红不压嘴角
        put(px, u, v, 3, 7, Art.mix(Art.sh(skin, 0.88f), 0xB05A55, 0.5f), mask);
        put(px, u, v, 4, 7, Art.mix(Art.sh(skin, 0.88f), 0xB05A55, 0.5f), mask);
        put(px, u, v, 1, 7, Art.mix(skin, 0xE08A7A, 0.32f), mask);
        put(px, u, v, 6, 7, Art.mix(skin, 0xE08A7A, 0.32f), mask);
    }

    /** 只补眼睑行，给已有皮肤用 */
    public static void lidRow(int[] px, int u, int v, int eyeW, int eyeH, int pos, int lid, int mask) {
        int r = topRow(eyeH, pos);
        for (int i = 0; i < eyeW; i++) {
            put(px, u, v, 1 + i, r - 1, lid, mask);
            put(px, u, v, 7 - eyeW + i, r - 1, lid, mask);
        }
    }

    private static void put(int[] px, int u, int v, int i, int j, int c, int mask) {
        if (i < 0 || i > 7 || j < 0 || j > 7) return;
        int x = u + i, y = v + j;
        if (x < 0 || x >= 64 || y < 0 || y >= 64) return;
        px[y * 64 + x] = (c & 0xFFFFFF) | mask;
    }
}
