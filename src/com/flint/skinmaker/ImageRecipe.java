package com.flint.skinmaker;

import java.util.HashMap;
import java.util.Map;

/** 从一张图片里取配色，直接套到皮肤配方上。纯 Java，不依赖 android.* 或 awt。 */
public final class ImageRecipe {

    private ImageRecipe() {
    }

    /** 采样网格上限，图再大也只统计这么多点 */
    private static final int GRID = 160;

    /**
     * 按纵向条带取色：发顶、脸、上衣、裤子、鞋各取一个主色。
     * 背景（四边主色）会被排除，避免取到白墙或绿幕。
     *
     * @return 取到的颜色数量，0 表示这张图没法用
     */
    public static int apply(Recipe r, int[] px, int w, int h) {
        if (px == null || w <= 0 || h <= 0 || px.length < w * h) return 0;
        int bg = edgeColor(px, w, h);

        int hair = band(px, w, h, 0.00f, 0.18f, bg, false)[0];
        int face = band(px, w, h, 0.18f, 0.34f, bg, true)[0];
        int[] topPair = band(px, w, h, 0.34f, 0.60f, bg, false);
        int top = topPair[0];
        int pants = band(px, w, h, 0.60f, 0.88f, bg, false)[0];
        int shoe = band(px, w, h, 0.90f, 1.00f, bg, false)[0];

        int got = 0;
        if (hair != 0) {
            r.hairColor = opaque(hair);
            r.hatColor = opaque(hair);
            got++;
        }
        if (face != 0) {
            r.skinTone = opaque(face);
            got++;
        }
        if (top != 0) {
            r.topColor = opaque(top);
            got++;
        }
        if (pants != 0) {
            r.pantsColor = opaque(pants);
            got++;
        }
        if (shoe != 0) {
            r.shoeColor = opaque(shoe);
            got++;
        } else if (pants != 0) {
            r.shoeColor = shade(pants, 0.42f);
        }
        if (top != 0) {
            int acc = topPair[1];
            if (acc == 0 || (face != 0 && near(acc, face, 36))) acc = shade(top, 1.3f);
            r.accent = opaque(acc);
        }
        return got;
    }

    // ---------------------------------------------------------------- 取色

    /** 某条纵向带里出现最多的颜色；preferSkin 时优先挑像肤色的那一簇 */
    private static int[] band(int[] px, int w, int h, float y0, float y1, int bg, boolean preferSkin) {
        int ya = clamp((int) (h * y0), 0, h - 1);
        int yb = clamp((int) (h * y1), ya + 1, h);
        int stepX = Math.max(1, w / GRID);
        int stepY = Math.max(1, (yb - ya) / GRID);

        int best = 0, bestScore = 0, second = 0, secondScore = 0;
        int skinBest = 0, skinScore = 0;
        Map<Integer, int[]> tally = new HashMap<Integer, int[]>();

        for (int y = ya; y < yb; y += stepY) {
            for (int x = 0; x < w; x += stepX) {
                int c = px[y * w + x];
                if ((c >>> 24) < 128) continue;          // 透明像素跳过
                int rgb = c & 0xFFFFFF;
                if (near(rgb, bg, 34)) continue;         // 背景色跳过
                int key = ((rgb >> 4) & 0xF) << 8 | ((rgb >> 12) & 0xF) << 4 | ((rgb >> 20) & 0xF);
                int[] e = tally.get(key);
                if (e == null) {
                    e = new int[4];
                    tally.put(key, e);
                }
                e[0]++;
                e[1] += (rgb >> 16) & 0xFF;
                e[2] += (rgb >> 8) & 0xFF;
                e[3] += rgb & 0xFF;
            }
        }
        for (int[] e : tally.values()) {
            int n = e[0];
            int rgb = (e[1] / n) << 16 | (e[2] / n) << 8 | (e[3] / n);
            if (n > bestScore) {
                secondScore = bestScore;
                second = best;
                bestScore = n;
                best = rgb;
            } else if (n > secondScore) {
                secondScore = n;
                second = rgb;
            }
            if (preferSkin && isSkin(rgb) && n > skinScore) {
                skinScore = n;
                skinBest = rgb;
            }
        }
        if (skinBest != 0) return new int[]{skinBest, 0};
        return new int[]{best, second};
    }

    /** 外框一圈最常见的颜色，当背景；顶部整条头发也不会把它带偏 */
    private static int edgeColor(int[] px, int w, int h) {
        int[] xs = new int[2 * w + 2 * h];
        int[] ys = new int[2 * w + 2 * h];
        int n = 0;
        for (int x = 0; x < w; x++) {
            xs[n] = x;
            ys[n++] = 0;
            xs[n] = x;
            ys[n++] = h - 1;
        }
        for (int y = 0; y < h; y++) {
            xs[n] = 0;
            ys[n++] = y;
            xs[n] = w - 1;
            ys[n++] = y;
        }
        java.util.Map<Integer, int[]> tally = new HashMap<Integer, int[]>();
        int bestKey = 0, bestCount = 0;
        for (int i = 0; i < n; i++) {
            int c = px[ys[i] * w + xs[i]];
            int rgb = c & 0xFFFFFF;
            int key = ((rgb >> 4) & 0xF) << 8 | ((rgb >> 12) & 0xF) << 4 | ((rgb >> 20) & 0xF);
            int[] e = tally.get(key);
            if (e == null) {
                e = new int[4];
                tally.put(key, e);
            }
            e[0]++;
            e[1] += (rgb >> 16) & 0xFF;
            e[2] += (rgb >> 8) & 0xFF;
            e[3] += rgb & 0xFF;
            if (e[0] > bestCount) {
                bestCount = e[0];
                bestKey = key;
            }
        }
        int[] e = tally.get(bestKey);
        return (e[1] / e[0]) << 16 | (e[2] / e[0]) << 8 | (e[3] / e[0]);
    }

    // ---------------------------------------------------------------- 工具

    private static boolean near(int a, int b, int tol) {
        return Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)) < tol
                && Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF)) < tol
                && Math.abs((a & 0xFF) - (b & 0xFF)) < tol;
    }

    /** 像不像肤色：红多于蓝、亮度中上、不过分饱和 */
    private static boolean isSkin(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max < 70 || min > 235) return false;
        if (r <= b) return false;
        if (max - min > 130) return false;
        return (r - b) >= 8 && (r - b) <= 110;
    }

    /** 亮度缩放，<1 变暗，>1 变亮 */
    private static int shade(int rgb, float k) {
        int r = (int) Math.min(255, ((rgb >> 16) & 0xFF) * k);
        int g = (int) Math.min(255, ((rgb >> 8) & 0xFF) * k);
        int b = (int) Math.min(255, (rgb & 0xFF) * k);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** 配方里的颜色必须带不透明 alpha，否则生成器会当成透明 */
    private static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
