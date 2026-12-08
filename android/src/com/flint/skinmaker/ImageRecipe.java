package com.flint.skinmaker;

import java.util.HashMap;
import java.util.Map;

/**
 * 从一张图片取配色，套到皮肤配方上。纯 Java，不依赖 android.* 或 awt。
 *
 * 做法：先在图片中轴找到人物的上下界（照片多半居中，两侧是背景），
 * 再在人物范围内按发 / 脸 / 上衣 / 裤 / 鞋分带取代表色，最后做一次曝光补偿，
 * 让逆光、夜景这类偏暗的图不至于生成一身灰。
 */
public final class ImageRecipe {

    private ImageRecipe() {
    }

    /** 中轴取样带的左右边界（按图片宽度的比例） */
    private static final float CX0 = 0.30f, CX1 = 0.70f;
    /** 极边参考带宽度，用它的颜色当背景 */
    private static final float EDGE = 0.08f;

    private static final String[] NAMES = {"hair", "face", "top", "pants", "shoe"};
    private static final float[] B0 = {0f, 0.13f, 0.30f, 0.62f, 0.88f};
    private static final float[] B1 = {0.13f, 0.30f, 0.62f, 0.88f, 1f};

    /**
     * @return 取到的颜色数量，0 表示这张图没法用
     */
    /** 给 ImageSkin 用：人物在图上占的上下行范围，找不到返回 null */
    public static int[] span(int[] px, int w, int h) {
        return personSpan(px, w, h);
    }

    public static int apply(Recipe r, int[] px, int w, int h) {
        if (px == null || w <= 0 || h <= 0 || px.length < w * h) return 0;

        int top = 0, bot = h;
        int[] span = personSpan(px, w, h);
        if (span != null) {
            top = span[0];
            bot = span[1];
        }

        int[] color = new int[5];
        int got = 0;
        for (int i = 0; i < 5; i++) {
            color[i] = bandColor(px, w, h, top, bot, B0[i], B1[i], NAMES[i]);
            if (color[i] != 0) got++;
        }
        if (got < 2) return 0;

        // 曝光补偿：参考的是整张图的亮度中位数，而不是取到的颜色。
        // 偏暗的图（夜景、逆光）提亮，偏亮的压一点；已经够亮的颜色不动，免得皮肤过曝。
        float med = medianLuma(px, w, h, top, bot);
        float gain = 1f;
        if (med < 0.45f) gain = Math.min(1.8f, 0.62f / Math.max(0.10f, med));
        else if (med > 0.85f) gain = 0.95f;

        // 头发太浅就压暗，不然生成的皮肤看着没有头发
        if (color[0] != 0 && luma(color[0]) > 0.42f) color[0] = darken(color[0], 0.62f);
        // 上衣和肤色太接近，皮肤会看成没穿衣服，往上衣的浅色方向推一把
        if (color[1] != 0 && color[2] != 0 && luma(color[2]) > 0.25f
                && close(color[1], color[2], 130) && Math.abs(luma(color[1]) - luma(color[2])) < 0.13f) {
            color[2] = whiten(color[2], 0.45f);
        }
        // 肤色被提亮到发白就压回来一点
        if (color[1] != 0 && luma(color[1]) > 0.80f) color[1] = darken(color[1], 0.86f);
        // 脸不像皮肤就用一个通用肤色兜底
        if (color[1] != 0 && !isSkin(color[1])) color[1] = 0xE8BC98;

        if (color[0] != 0) {
            int h1 = lift(color[0], gain);
            r.hairColor = opaque(h1);
            r.hatColor = opaque(h1);
        }
        if (color[1] != 0) r.skinTone = opaque(lift(color[1], gain));
        if (color[2] != 0) {
            int top2 = lift(color[2], gain);
            r.topColor = opaque(top2);
            r.accent = opaque(accentOf(px, w, h, top, bot, top2));
        }
        if (color[3] != 0) r.pantsColor = opaque(lift(color[3], gain));
        if (color[4] != 0) r.shoeColor = opaque(lift(color[4], gain));
        else if (color[3] != 0) r.shoeColor = shade(lift(color[3], gain), 0.55f);
        return got;
    }

    /** 临时调试：打印人物范围和每带的主色候选 */
    public static void debug(int[] px, int w, int h) {
        int[] span = personSpan(px, w, h);
        System.out.println("span=" + (span == null ? "null" : span[0] + "-" + span[1]));
        int cx0 = (int) (w * 0.34f), cx1 = (int) (w * 0.66f);
        int ex = Math.max(2, (int) (w * 0.05f));
        for (int y = 0; y < h; y += h / 40) {
            long sc = 0, sc2 = 0, n = 0, sl = 0, nl = 0, sr = 0, nr = 0;
            for (int x = cx0; x < cx1; x += 2) { int l = luma10(px[y * w + x]); sc += l; sc2 += l * l; n++; }
            for (int x = 0; x < ex; x += 2) { sl += luma10(px[y * w + x]); nl++; }
            for (int x = w - ex; x < w; x += 2) { sr += luma10(px[y * w + x]); nr++; }
            double mean = sc / (double) n;
            double std = Math.sqrt(Math.max(0, sc2 / (double) n - mean * mean));
            double ml = sl / (double) Math.max(1, nl), mr = sr / (double) Math.max(1, nr);
            double diff = Math.min(Math.abs(mean - ml), Math.abs(mean - mr));
            System.out.printf("y=%d mean=%.0f std=%.1f diff=%.0f flag=%b%n", y, mean, std, diff, diff > 22 || std > 34);
        }
    }

    // ------------------------------------------------------------ 人物上下界

    /**
     * 中轴那一竖条的颜色与两侧背景差得越多，说明这一行是人。
     * 取最长的一段当人物，返回 {top, bottom}，认不出来返回 null。
     */
    private static int[] personSpan(int[] px, int w, int h) {
        int cx0 = (int) (w * 0.34f), cx1 = (int) (w * 0.66f);
        int ex = Math.max(2, (int) (w * 0.05f));
        int rows = h / 2 + 1;
        boolean[] flag = new boolean[rows];

        for (int i = 0; i < rows; i++) {
            int y = Math.min(h - 1, i * 2);
            long sumC = 0, sumC2 = 0, nC = 0;
            long sumL = 0, nL = 0, sumR = 0, nR = 0;
            for (int x = cx0; x < cx1; x += 2) {
                int v = px[y * w + x];
                int l = luma10(v);
                sumC += l;
                sumC2 += l * l;
                nC++;
            }
            for (int x = 0; x < ex; x += 2) {
                sumL += luma10(px[y * w + x]);
                nL++;
            }
            for (int x = w - ex; x < w; x += 2) {
                sumR += luma10(px[y * w + x]);
                nR++;
            }
            if (nC == 0) continue;
            double mean = sumC / (double) nC;
            double var = sumC2 / (double) nC - mean * mean;
            double std = var > 0 ? Math.sqrt(var) : 0;
            double ml = sumL / (double) Math.max(1, nL);
            double mr = sumR / (double) Math.max(1, nR);
            double diff = Math.min(Math.abs(mean - ml), Math.abs(mean - mr));
            flag[i] = diff > 22 || std > 34;
        }

        // 把所有成段的"有主体"行合起来：人物在画面里是唯一的大块，路人只是碎片
        int minY = -1, maxY = -1, start = -1, gap = 0;
        int tolerant = Math.max(6, h / 40);
        for (int i = 0; i < rows; i++) {
            if (flag[i]) {
                if (start < 0) start = i;
                gap = 0;
            } else if (start >= 0) {
                gap += 2;
                if (gap > tolerant) {
                    int end = i * 2 - gap;
                    if ((end - start * 2) > h / 20) {
                        if (minY < 0) minY = start * 2;
                        maxY = end;
                    }
                    start = -1;
                    gap = 0;
                }
            }
        }
        if (start >= 0) {
            int end = h;
            if (minY < 0) minY = start * 2;
            maxY = end;
        }
        if (minY < 0 || maxY <= minY) return null;

        int a = minY;
        int b = Math.min(h, maxY + (int) (h * 0.05f));
        if (b - a < h / 4) return null;   // 认出来的范围太小，当没认出
        return new int[]{a, b};
    }

    // ------------------------------------------------------------ 分带取色

    private static int bandColor(int[] px, int w, int h, int top, int bot,
                                 float f0, float f1, String name) {
        int span = bot - top;
        int ya = Math.min(h - 1, top + (int) (span * f0));
        int yb = Math.max(ya + 1, Math.min(h, top + (int) (span * f1)));
        int xa = (int) (w * CX0), xb = (int) (w * CX1);
        int ex = Math.max(2, (int) (w * EDGE));

        // 每行极边的颜色当背景参考
        int[] refR = new int[yb - ya];
        int[] refG = new int[yb - ya];
        int[] refB = new int[yb - ya];
        for (int y = ya; y < yb; y++) {
            int sr = 0, sg = 0, sb = 0, n = 0;
            for (int x = 0; x < ex; x += 2) {
                int v = px[y * w + x];
                sr += (v >> 16) & 0xFF;
                sg += (v >> 8) & 0xFF;
                sb += v & 0xFF;
                n++;
            }
            for (int x = w - ex; x < w; x += 2) {
                int v = px[y * w + x];
                sr += (v >> 16) & 0xFF;
                sg += (v >> 8) & 0xFF;
                sb += v & 0xFF;
                n++;
            }
            refR[y - ya] = sr / n;
            refG[y - ya] = sg / n;
            refB[y - ya] = sb / n;
        }

        Map<Integer, int[]> tally = new HashMap<Integer, int[]>();
        Map<Integer, int[]> tallyAll = new HashMap<Integer, int[]>();
        int total = 0, kept = 0;
        long l1 = 0, l2 = 0;   // 亮度统计，用来分亮面 / 暗面

        for (int y = ya; y < yb; y += 3) {
            int ri = y - ya;
            for (int x = xa; x < xb; x += 4) {
                int v = px[y * w + x];
                if ((v >>> 24) < 128) continue;
                int cr = (v >> 16) & 0xFF, cg = (v >> 8) & 0xFF, cb = v & 0xFF;
                add(tallyAll, cr, cg, cb);
                int d = Math.abs(cr - refR[ri]) + Math.abs(cg - refG[ri]) + Math.abs(cb - refB[ri]);
                if (d > 90) {
                    add(tally, cr, cg, cb);
                    int lm = (cr * 3 + cg * 6 + cb) / 10;
                    l1 += lm;
                    l2 += lm * lm;
                    kept++;
                }
                total++;
            }
        }
        if (kept * 4 < total) {          // 背景和人物太像，放弃排除
            tally = tallyAll;
            l1 = 0;
            l2 = 0;
            kept = total;
            for (int[] e : tallyAll.values()) {
                // 亮度用第一种口径重算一次
                int rgb = (e[1] / e[0]) << 16 | (e[2] / e[0]) << 8 | (e[3] / e[0]);
                int lm = luma10(0xFF000000 | rgb);
                l1 += lm * e[0];
                l2 += (long) lm * lm * e[0];
            }
        }
        if (kept < 40) return 0;

        double mean = l1 / (double) kept;
        double std = Math.sqrt(Math.max(0, l2 / (double) kept - mean * mean));

        // 平涂的图（插画、立绘）一个颜色占大头，直接用它；照片有明暗层次，下面再按亮暗分
        int flat = pick(tally, -1, -1, 1e9);
        int flatN = 0;
        for (int[] e : tally.values()) {
            if (e[0] > flatN) flatN = e[0];
        }
        if (flatN * 3 >= kept) return flat;

        if ("hair".equals(name)) {
            // 头发是画面里最暗的那块，所以往下找，不是往上找
            int dark = pick(tally, -1, mean - Math.max(14, std * 0.45), 1e9);
            if (dark != 0 && luma(dark) < 0.55f) return dark;
            return pick(tally, -1, -1, 1e9);
        }
        if ("face".equals(name)) {
            int skin = pick(tally, mean - Math.max(30, std * 0.8), -1, 1e9, true);
            if (skin != 0) return skin;
        }
        int light = pick(tally, mean + Math.max(6, std * 0.2), -1, 1e9);
        if (light != 0) return light;
        return pick(tally, -1, -1, 1e9);
    }

    /** 上衣上另找一个显眼的颜色当点缀（比如深色蝴蝶结） */
    private static int accentOf(int[] px, int w, int h, int top, int bot, int topColor) {
        int span = bot - top;
        int ya = top + (int) (span * 0.30f), yb = top + (int) (span * 0.62f);
        int xa = (int) (w * CX0), xb = (int) (w * CX1);
        Map<Integer, int[]> tally = new HashMap<Integer, int[]>();
        for (int y = ya; y < yb; y += 3) {
            for (int x = xa; x < xb; x += 4) {
                int v = px[y * w + x];
                if ((v >>> 24) < 128) continue;
                int cr = (v >> 16) & 0xFF, cg = (v >> 8) & 0xFF, cb = v & 0xFF;
                int d = Math.abs(cr - ((topColor >> 16) & 0xFF))
                        + Math.abs(cg - ((topColor >> 8) & 0xFF))
                        + Math.abs(cb - (topColor & 0xFF));
                if (d > 90) add(tally, cr, cg, cb);
            }
        }
        // 辅色取“成块的暗色”，黑蝴蝶结、腰带这类才选得出来
        int best = 0;
        int bestL = 999;
        int total = 0;
        for (int[] e : tally.values()) total += e[0];
        for (Map.Entry<Integer, int[]> en : tally.entrySet()) {
            int[] e = en.getValue();
            if (e[0] < Math.max(40, total / 40)) continue;
            int rgb = (e[1] / e[0] << 16) | (e[2] / e[0] << 8) | (e[3] / e[0]);
            int l = (int) (luma(rgb) * 255);
            if (l < bestL && l < (int) (luma(topColor) * 255) - 45) {
                bestL = l;
                best = rgb;
            }
        }
        return best != 0 ? best : shade(topColor, 0.62f);
    }

    /** 某一带里比基准更亮的成块颜色（白靴、浅色鞋） */
    private static int brightCluster(int[] px, int w, int h, int top, int bot,
                                     float f0, float f1, int base) {
        int span = bot - top;
        int ya = top + (int) (span * f0), yb = top + (int) (span * f1);
        int xa = (int) (w * CX0), xb = (int) (w * CX1);
        Map<Integer, int[]> tally = new HashMap<Integer, int[]>();
        int n = 0;
        for (int y = ya; y < yb; y += 2) {
            for (int x = xa; x < xb; x += 3) {
                int v = px[y * w + x];
                if ((v >>> 24) < 128) continue;
                add(tally, (v >> 16) & 0xFF, (v >> 8) & 0xFF, v & 0xFF);
                n++;
            }
        }
        if (n == 0) return 0;
        int best = 0;
        int bestL = (int) (luma(base) * 255) + 20;
        for (int[] e : tally.values()) {
            if (e[0] < n / 25) continue;
            int rgb = (e[1] / e[0] << 16) | (e[2] / e[0] << 8) | (e[3] / e[0]);
            int l = (int) (luma(rgb) * 255);
            if (l > bestL) {
                bestL = l;
                best = rgb;
            }
        }
        return best;
    }

    // ------------------------------------------------------------ 工具

    private static void add(Map<Integer, int[]> tally, int r, int g, int b) {
        int key = (r >> 4) << 8 | (g >> 4) << 4 | (b >> 4);
        int[] e = tally.get(key);
        if (e == null) {
            e = new int[4];
            tally.put(key, e);
        }
        e[0]++;
        e[1] += r;
        e[2] += g;
        e[3] += b;
    }

    /**
     * 在统计表里找出现最多的颜色，只保留亮度在 [lo, hi] 之间的；skinOnly 时只认肤色。
     */
    private static int pick(Map<Integer, int[]> tally, double lo, double hi, double unused) {
        return pick(tally, lo, hi, unused, false);
    }

    private static int pick(Map<Integer, int[]> tally, double lo, double hi, double unused, boolean skinOnly) {
        int best = 0, bestN = 0;
        int fallback = 0, fallbackN = 0;
        for (int[] e : tally.values()) {
            int n = e[0];
            int rgb = (e[1] / n) << 16 | (e[2] / n) << 8 | (e[3] / n);
            int lm = luma10(0xFF000000 | rgb);
            if (n > fallbackN) {
                fallbackN = n;
                fallback = rgb;
            }
            if (lo >= 0 && lm < lo) continue;
            if (hi >= 0 && lm > hi) continue;
            if (skinOnly && !isSkin(rgb)) continue;
            if (n > bestN) {
                bestN = n;
                best = rgb;
            }
        }
        if (best != 0) return best;
        return skinOnly ? 0 : fallback;
    }

    private static int luma10(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (r * 3 + g * 6 + b) / 10;
    }

    private static float luma(int rgb) {
        return luma10(0xFF000000 | rgb) / 255f;
    }

    /** 像不像肤色：红多于蓝、亮度中上、不过分饱和 */
    private static boolean isSkin(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
        if (mx < 150 || mn < 100) return false;
        if (r <= b) return false;
        int sat = mx == 0 ? 0 : (mx - mn) * 100 / mx;
        return (r - b) >= 8 && (r - b) <= 70 && sat < 36;
    }

    /** 只把暗色往上托，已经够亮的颜色原地不动，避免皮肤和浅色衣服过曝 */
    private static int lift(int rgb, float gain) {
        if (gain <= 1f) return gain(rgb, gain);
        float l = luma(rgb);
        float t = Math.max(0f, 1f - l / 0.95f);
        return gain(rgb, 1f + (gain - 1f) * t);
    }

    /** 抽样估计人物区域的亮度中位数（0~1），背景亮的地方不参与 */
    private static float medianLuma(int[] px, int w, int h, int top, int bot) {
        int step = Math.max(1, (int) Math.sqrt((w * h) / 40000.0));
        int cap = (int) ((CX1 - CX0) * w / step + 2) * ((bot - top) / step + 2);
        int[] buf = new int[cap];
        int n = 0;
        int xa = (int) (w * CX0), xb = (int) (w * CX1);
        for (int y = top; y < bot; y += step) {
            for (int x = xa; x < xb; x += step) {
                int v = px[y * w + x];
                if ((v >>> 24) < 128) continue;
                buf[n++] = luma10(v);
            }
        }
        if (n == 0) return 0.6f;
        int[] arr = new int[n];
        System.arraycopy(buf, 0, arr, 0, n);
        java.util.Arrays.sort(arr);
        return arr[n / 2] / 255f;
    }

    private static boolean close(int a, int b, int d) {
        return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255))
                + Math.abs((a & 255) - (b & 255)) < d;
    }

    /** 往白里掺一点，保留原来的色相 */
    private static int whiten(int rgb, float k) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        return (clamp255(r + (255 - r) * k) << 16) | (clamp255(g + (255 - g) * k) << 8) | clamp255(b + (255 - b) * k);
    }

    private static int darken(int rgb, float k) {
        return gain(rgb, Math.min(1f, k));
    }

    private static int clamp255(float v) {
        return v < 0 ? 0 : (v > 255 ? 255 : (int) v);
    }

    private static int gain(int rgb, float k) {
        int r = (int) Math.min(255, ((rgb >> 16) & 0xFF) * k);
        int g = (int) Math.min(255, ((rgb >> 8) & 0xFF) * k);
        int b = (int) Math.min(255, (rgb & 0xFF) * k);
        return r << 16 | g << 8 | b;
    }

    private static int shade(int rgb, float k) {
        return gain(rgb, k);
    }

    /** 配方里的颜色必须带不透明 alpha，否则生成器会当成透明 */
    private static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }
}
