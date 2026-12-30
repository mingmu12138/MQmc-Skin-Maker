package com.flint.skinmaker;

/**
 * 64×64 皮肤里不参与模型渲染的空闲格。
 *
 * <p>这些格子不属于头 / 躯干 / 手臂 / 腿的任何一个面，模型上不会画出来，但 skin.png 里确实存在。
 * Fresh Moves 这类动画资源包正是把动画眼睛的像素塞进这些格子，再由资源包自己的模型贴到眼睛上。
 *
 * <p>画板要允许在这些格子上落笔，基岩版导出的「透明补实」也要放过它们，否则动画像素会被改掉。
 */
public final class EmptyGrid {

    private EmptyGrid() {
    }

    public static final boolean[] MASK = new boolean[64 * 64];
    public static final int[][] BLOCKS;

    static {
        int[] ids = {SkinGen.HEAD, SkinGen.HAT, SkinGen.BODY, SkinGen.JACKET,
                SkinGen.RARM, SkinGen.RARMO, SkinGen.LARM, SkinGen.LARMO,
                SkinGen.RLEG, SkinGen.RLEGO, SkinGen.LLEG, SkinGen.LLEGO};
        boolean[] used = new boolean[64 * 64];
        for (int p : ids)
            for (int[] f : SkinGen.faces(p))
                for (int y = f[1]; y < f[1] + f[3]; y++)
                    for (int x = f[0]; x < f[0] + f[2]; x++)
                        if (x >= 0 && y >= 0 && x < 64 && y < 64) used[y * 64 + x] = true;

        boolean[] done = new boolean[64 * 64];
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int y = 0; y < 64; y++)
            for (int x = 0; x < 64; x++) {
                int i = y * 64 + x;
                if (used[i] || done[i]) continue;
                int w = 0;
                while (x + w < 64 && !used[y * 64 + x + w] && !done[y * 64 + x + w]) w++;
                int h = 1;
                while (y + h < 64) {
                    boolean okRow = true;
                    for (int k = 0; k < w; k++) {
                        int j = (y + h) * 64 + x + k;
                        if (used[j] || done[j]) { okRow = false; break; }
                    }
                    if (!okRow) break;
                    h++;
                }
                out.add(new int[]{x, y, w, h});
                for (int j = 0; j < h; j++)
                    for (int k = 0; k < w; k++) done[(y + j) * 64 + x + k] = true;
            }
        BLOCKS = out.toArray(new int[0][]);
        for (int[] f : BLOCKS)
            for (int y = f[1]; y < f[1] + f[3]; y++)
                for (int x = f[0]; x < f[0] + f[2]; x++) MASK[y * 64 + x] = true;
    }

    public static boolean is(int x, int y) {
        return x >= 0 && y >= 0 && x < 64 && y < 64 && MASK[y * 64 + x];
    }
}
