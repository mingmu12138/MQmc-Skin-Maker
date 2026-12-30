package com.flint.skinmaker;

import java.util.Random;

/**
 * 皮肤合成：纯 Java，不引用任何 Android 类，方便在桌面上跑同一份代码做校验。
 * 输出 64×64 的 ARGB 像素数组。
 */
public final class SkinGen {

    public static final int N = 64;

    // 部件编号
    public static final int HEAD = 0, HAT = 1, RLEG = 2, RLEGO = 3, BODY = 4, JACKET = 5,
            RARM = 6, RARMO = 7, LLEG = 8, LLEGO = 9, LARM = 10, LARMO = 11;

    // 面编号
    public static final int FRONT = 0, BACK = 1, LEFT = 2, RIGHT = 3, TOP = 4, BOTTOM = 5;

    static final int[][] UV = {
            {0, 0},   // head
            {32, 0},  // hat
            {0, 16},  // rleg
            {0, 32},  // rlego
            {16, 16}, // body
            {16, 32}, // jacket
            {40, 16}, // rarm
            {40, 32}, // rarmo
            {16, 48}, // lleg
            {0, 48},  // llego
            {32, 48}, // larm
            {48, 48}  // larmo
    };

    /** 每个部件的立方体尺寸 w,h,d（overlay 与外层壳同尺寸） */
    static final int[][] BOX = {
            {8, 8, 8}, {8, 8, 8},
            {4, 12, 4}, {4, 12, 4},
            {8, 12, 4}, {8, 12, 4},
            {4, 12, 4}, {4, 12, 4},
            {4, 12, 4}, {4, 12, 4},
            {4, 12, 4}, {4, 12, 4}
    };

    /** overlay 部件对应的本体 */
    static final int[] BASE = {HEAD, HEAD, RLEG, RLEG, BODY, BODY,
            RARM, RARM, LLEG, LLEG, LARM, LARM};

    /** 纤细手臂（Alex）的贴图展开：宽 3、深 4，整条 14 列 */
    public static int[][] facesSlim(int part) {
        int base = BASE[part];
        int h = BOX[base][1], d = BOX[base][2];
        int u0 = UV[part][0], v0 = UV[part][1];
        int w = 3;
        return new int[][]{
                {u0 + d, v0 + d, w, h},              // front
                {u0 + d + w + d, v0 + d, w, h},      // back
                {u0 + d + w, v0 + d, d, h},          // left
                {u0, v0 + d, d, h},                  // right
                {u0 + d, v0, w, d},                  // top
                {u0 + d + w, v0, w, d}               // bottom
        };
    }

    /** 手臂类部件按体型取贴图布局 */
    int[][] armFaces(int part) {
        return slim ? facesSlim(part) : faces(part);
    }

    public static int[][] faces(int part) {
        int base = BASE[part];
        int w = BOX[base][0], h = BOX[base][1], d = BOX[base][2];
        int u0 = UV[part][0], v0 = UV[part][1];
        return new int[][]{
                {u0 + d, v0 + d, w, h},              // front
                {u0 + d + w + d, v0 + d, w, h},      // back
                {u0 + d + w, v0 + d, d, h},          // left
                {u0, v0 + d, d, h},                  // right
                {u0 + d, v0, w, d},                  // top
                {u0 + d + w, v0, w, d}               // bottom
        };
    }

    // ---------------------------------------------------------------- 颜色
    public static float[] toHsv(int c) {
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float v = max, s = (max == 0f) ? 0f : (max - min) / max;
        float h = 0f;
        if (max != min) {
            if (max == r) h = (60f * (((g - b) / (max - min)) + (g < b ? 6f : 0f))) / 360f;
            else if (max == g) h = (60f * (((b - r) / (max - min)) + 2f)) / 360f;
            else h = (60f * (((r - g) / (max - min)) + 4f)) / 360f;
        }
        return new float[]{h, s, v};
    }

    public static int fromHsv(float h, float s, float v, int a) {
        if (v < 0f) v = 0f;
        if (v > 1f) v = 1f;
        if (s < 0f) s = 0f;
        if (s > 1f) s = 1f;
        float hh = h * 6f;
        int i = (int) Math.floor(hh);
        float f = hh - i;
        float p = v * (1f - s), q = v * (1f - s * f), t = v * (1f - s * (1f - f));
        float r, g, b;
        switch (((i % 6) + 6) % 6) {
            case 0: r = v; g = t; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = t; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = t; g = p; b = v; break;
            default: r = v; g = p; b = q; break;
        }
        return (a << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    static int clamp255(float x) {
        int i = (int) Math.round(x * 255f);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }

    /** 按 HSV 明度缩放，比 RGB 直接乘更不容易串色 */
    public static int shade(int c, float k) {
        float[] hsv = toHsv(c);
        float v = hsv[2] * k;
        int a = (c >>> 24) & 255;
        if (hsv[1] <= 0.001f) return fromHsv(0f, 0f, v, a);
        return fromHsv(hsv[0], hsv[1], v, a);
    }

    public static int mix(int a, int b, float t) {
        if (t < 0f) t = 0f;
        if (t > 1f) t = 1f;
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24) & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24) & 255;
        int r = (int) Math.round(ar + (br - ar) * t);
        int g = (int) Math.round(ag + (bg - ag) * t);
        int bl = (int) Math.round(ab + (bb - ab) * t);
        int al = (int) Math.round(aa + (ba - aa) * t);
        return (al << 24) | (r << 16) | (g << 8) | bl;
    }

    public static int rgb(int hex) {
        return 0xFF000000 | hex;
    }

    // ---------------------------------------------------------------- 画布
    final int[] img = new int[N * N];
    final Recipe r;
    final Random rng;
    /** 纤细（Alex）体型：手臂 3 格宽，贴图展开 14 列 */
    boolean slim;

    int skin, hair, top, accent, pants, shoe;

    SkinGen(Recipe recipe) {
        this.r = recipe;
        this.slim = "alex".equals(recipe.model);
        this.rng = new Random(recipe.seed());
        this.skin = recipe.skinTone;
        this.hair = recipe.hairColor;
        this.top = recipe.topColor;
        this.accent = recipe.accent;
        this.pants = recipe.pantsColor;
        this.shoe = recipe.shoeColor;
    }

    void put(int x, int y, int c) {
        if (x >= 0 && x < N && y >= 0 && y < N) img[y * N + x] = c;
    }

    int get(int x, int y) {
        if (x >= 0 && x < N && y >= 0 && y < N) return img[y * N + x];
        return 0;
    }

    void fillRect(int[] rect, int color) {
        fillRect(rect, color, 0.08f, 0.02f);
    }

    void fillRect(int[] rect, int color, float grad) {
        fillRect(rect, color, grad, 0.02f);
    }

    /** grad: 上亮下暗；noise: 像素抖动，用来消掉塑料感 */
    void fillRect(int[] rect, int color, float grad, float noise) {
        int x = rect[0], y = rect[1], w = rect[2], h = rect[3];
        if (w <= 0 || h <= 0) return;
        for (int j = 0; j < h; j++) {
            float t = j / (float) Math.max(1, h - 1);
            float k = 1f + grad * (0.5f - t) * 2f;
            for (int i = 0; i < w; i++) {
                int c = shade(color, k);
                if (noise > 0f) c = shade(c, 1f + (rng.nextFloat() * 2f - 1f) * noise);
                put(x + i, y + j, c);
            }
        }
    }

    void clearRect(int[] rect) {
        int x = rect[0], y = rect[1], w = rect[2], h = rect[3];
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) put(x + i, y + j, 0);
    }

    interface Fn {
        /** 返回 0 表示跳过这一格 */
        int at(int i, int j, int w, int h);
    }

    void fillFn(int[] rect, Fn fn) {
        int x = rect[0], y = rect[1], w = rect[2], h = rect[3];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int c = fn.at(i, j, w, h);
                if (c != 0) put(x + i, y + j, c);
            }
        }
    }

    // ---------------------------------------------------------------- 腿
    void legs() {
        boolean shortPants = "short".equals(r.pantsStyle);
        boolean cargo = "cargo".equals(r.pantsStyle);
        boolean bare = "bare".equals(r.shoeStyle);
        int[] parts = {RLEG, LLEG};
        for (int part : parts) {
            int[][] f = faces(part);
            for (int fi = 0; fi < 6; fi++) fillRect(f[fi], skin, 0.06f, 0.02f);
            int cut = shortPants ? 6 : 10;
            for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1], rc[2], cut}, pants, 0.09f, 0.02f);
            }
            fillRect(f[TOP], pants, 0.12f, 0.02f);
            for (int fi : new int[]{LEFT, RIGHT}) {
                int x = f[fi][0], y = f[fi][1], w = f[fi][2];
                for (int j = 1; j < cut - 1; j++) put(x, y + j, shade(pants, 0.88f));
                if (cargo) fillRect(new int[]{x + 1, y + 3, Math.max(1, w - 2), 3},
                        shade(pants, 0.82f), 0.08f, 0f);
            }
            if (bare) {
                for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                    int[] rc = f[fi];
                    fillRect(new int[]{rc[0], rc[1] + rc[3] - 1, rc[2], 1},
                            shade(skin, 0.86f), 0.08f, 0f);
                }
            } else {
                for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                    int[] rc = f[fi];
                    fillRect(new int[]{rc[0], rc[1] + rc[3] - 2, rc[2], 2}, shoe, 0.05f, 0.02f);
                }
                fillRect(f[BOTTOM], shade(shoe, 0.78f), 0.08f, 0f);
                if ("sneaker".equals(r.shoeStyle)) {
                    int[] rc = f[FRONT];
                    fillRect(new int[]{rc[0], rc[1] + rc[3] - 2, rc[2], 1},
                            shade(shoe, 1.6f), 0.08f, 0f);
                }
            }
            // 两腿接缝处压暗一列，不然并成一根柱子
            for (int fi : new int[]{FRONT, BACK}) {
                int x = f[fi][0], y = f[fi][1], w = f[fi][2], h = f[fi][3];
                int col = x + (part == RLEG ? w - 1 : 0);
                for (int j = 0; j < h; j++) put(col, y + j, shade(get(col, y + j), 0.70f));
            }
        }
    }

    // ---------------------------------------------------------------- 躯干
    void body() {
        int[][] f = faces(BODY);
        for (int fi = 0; fi < 6; fi++) fillRect(f[fi], skin, 0.05f, 0.02f);
        for (int fi = 0; fi < 6; fi++) fillRect(f[fi], top, 0.10f, 0.02f);

        String style = r.topStyle;
        int base = top, acc = accent;

        int fx = f[FRONT][0], fy = f[FRONT][1], fw = f[FRONT][2], fh = f[FRONT][3];
        int a72 = shade(base, 0.72f);
        fillRect(new int[]{fx + 2, fy, 4, 1}, a72, 0.08f, 0f);
        fillRect(new int[]{fx + 3, fy, 2, 1}, skin, 0.08f, 0f);

        if ("tee".equals(style)) {
            fillRect(new int[]{fx + 2, fy + 5, 4, 1}, acc, 0.08f, 0.01f);
            fillRect(new int[]{fx + 6, fy + 8, 1, 1}, acc, 0.08f, 0f);
        } else if ("hoodie".equals(style)) {
            int[] fb = f[BACK];
            fillRect(new int[]{fx, fy + fh - 2, fw, 2}, shade(base, 0.9f), 0.04f, 0.02f);
            fillRect(new int[]{fb[0], fb[1] + fb[3] - 2, fb[2], 2}, shade(base, 0.9f), 0.04f, 0.02f);
            fillFn(f[FRONT], (i, j, ww, hh) -> {
                boolean on = ((j == 6 || j == 9) && i >= 1 && i <= 6)
                        || ((j == 7 || j == 8) && (i == 1 || i == 6));
                return on ? shade(base, 0.82f) : 0;
            });
            fillRect(new int[]{fx + 3, fy + 1, 2, 3}, shade(base, 0.8f), 0.08f, 0f);
        } else if ("shirt".equals(style)) {
            fillRect(new int[]{fx, fy + 1, fw, fh - 1}, shade(acc, 0.94f), 0.06f, 0.02f);
            for (int j = 2; j < fh; j += 2) put(fx + 3, fy + j, shade(acc, 0.72f));
            fillRect(new int[]{fx, fy, 2, 2}, shade(acc, 0.86f), 0.08f, 0f);
            fillRect(new int[]{fx + fw - 2, fy, 2, 2}, shade(acc, 0.86f), 0.08f, 0f);
            fillRect(new int[]{fx + 3, fy, 2, 1}, shade(acc, 0.72f), 0.08f, 0f);
        } else if ("jacket".equals(style)) {
            fillRect(new int[]{fx, fy + 1, fw, fh - 1}, shade(base, 0.96f), 0.08f, 0.02f);
            fillRect(new int[]{fx + 3, fy + 1, 2, fh - 1}, shade(base, 0.78f), 0.08f, 0f);
            fillRect(new int[]{fx + 4, fy + 1, 1, fh - 1}, shade(acc, 0.9f), 0.08f, 0.05f);
            fillRect(new int[]{fx + 1, fy + 1, 2, 2}, shade(acc, 0.92f), 0.08f, 0f);
            fillRect(new int[]{fx + 5, fy + 1, 2, 2}, shade(acc, 0.92f), 0.08f, 0f);
            fillRect(new int[]{fx, fy + fh - 1, fw, 1}, shade(base, 0.8f), 0.08f, 0f);
        } else if ("stripe".equals(style)) {
            fillFn(f[FRONT], (i, j, ww, hh) -> (j / 2 % 2 == 0) ? acc : 0);
            fillFn(f[BACK], (i, j, ww, hh) -> (j / 2 % 2 == 0) ? acc : 0);
        } else if ("plaid".equals(style)) {
            Fn plaid = (i, j, ww, hh) -> {
                if (j % 5 == 0 || i % 3 == 0) return shade(acc, 0.95f);
                if (j % 5 == 2 && i % 3 == 2) return shade(acc, 0.8f);
                return 0;
            };
            fillFn(f[FRONT], plaid);
            fillFn(f[BACK], plaid);
        } else if ("camo".equals(style)) {
            Fn camo = (i, j, ww, hh) -> {
                int n = (i * 7 + j * 13 + (i * j) % 5) % 11;
                if (n < 3) return shade(acc, 0.92f);
                if (n < 5) return shade(base, 0.72f);
                return 0;
            };
            fillFn(f[FRONT], camo);
            fillFn(f[BACK], camo);
        } else if ("space".equals(style)) {
            fillRect(new int[]{fx, fy + 1, fw, fh - 1}, shade(base, 0.62f), 0.14f, 0.03f);
            for (int n = 0; n < 9; n++) {
                int gx = fx + rng.nextInt(fw);
                int gy = fy + 2 + rng.nextInt(Math.max(1, fh - 3));
                put(gx, gy, rng.nextFloat() < 0.5f ? 0xFFFFFFFF : shade(acc, 1.3f));
            }
            for (int i = 0; i < fw; i++) {
                int j = 4 + (int) (2 * Math.sin(i * 0.9));
                if (j >= 2 && j < fh - 1) put(fx + i, fy + j, shade(acc, 0.55f));
            }
        } else if ("mecha".equals(style)) {
            fillRect(new int[]{fx + 1, fy + 2, 6, 6}, shade(base, 0.86f), 0.10f, 0.02f);
            fillRect(new int[]{fx + 1, fy + 2, 6, 1}, shade(acc, 0.75f), 0.08f, 0f);
            fillRect(new int[]{fx + 3, fy + 4, 2, 2}, acc, 0.08f, 0.03f);
            fillRect(new int[]{fx, fy + 9, fw, 1}, shade(acc, 0.55f), 0.08f, 0f);
        }

        fillRect(new int[]{fx, fy + fh - 1, fw, 1}, shade(pants, 0.9f), 0.08f, 0f);

        int[] fb = f[BACK];
        for (int j = 1; j < fb[3] - 1; j++)
            put(fb[0] + fb[2] / 2, fb[1] + j, shade(top, 0.9f));
    }

    // ---------------------------------------------------------------- 手臂
    void arms() {
        boolean longSleeve = !"tee".equals(r.topStyle);
        int cut = longSleeve ? 9 : 4;
        int[] parts = {RARM, LARM};
        for (int part : parts) {
            int[][] f = armFaces(part);
            for (int fi = 0; fi < 6; fi++) fillRect(f[fi], skin, 0.06f, 0.02f);
            for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1], rc[2], cut}, top, 0.09f, 0.02f);
                fillRect(new int[]{rc[0], rc[1] + cut - 1, rc[2], 1}, shade(top, 0.82f), 0.08f, 0f);
            }
            fillRect(f[TOP], top, 0.12f, 0.02f);
            fillRect(f[BOTTOM], shade(skin, 0.88f), 0.08f, 0f);
        }
    }

    // ---------------------------------------------------------------- 头
    void head() {
        int[][] f = faces(HEAD);
        for (int fi = 0; fi < 6; fi++) fillRect(f[fi], skin, 0.05f, 0.02f);
        for (int fi : new int[]{LEFT, RIGHT}) {
            fillRect(new int[]{f[fi][0] + 3, f[fi][1] + 3, 2, 2}, shade(skin, 0.9f), 0.08f, 0.01f);
        }
        fillRect(f[BOTTOM], shade(skin, 0.78f), 0.05f, 0f);
        face(f[FRONT]);
        hair(f);
        faceExtra(f[FRONT]);
        if (!"none".equals(r.hat)) hat();
    }

    void face(int[] rect) {
        int x = rect[0], y = rect[1];
        int pupil = mix(r.eyeColor, 0xFF000000, 0.35f);
        int white = mix(r.eyeColor, 0xFFFFFFFF, 0.72f);
        int brow = "bald".equals(r.hairStyle) ? shade(skin, 0.80f) : shade(hair, 0.92f);
        String style = r.eyeStyle;

        // 眼窝阴影
        for (int i : new int[]{1, 2, 5, 6}) put(x + i, y + 3, shade(skin, 0.88f));

        boolean fresh = r.eyeFresh > 0 && r.eyeFresh <= FreshEyes.SIZE.length;
        if (fresh) {
            // Fresh Moves：眼型 + 眼位整体重排，眼睛正上方留一行眼睑，眨眼动画才不会出双影
            int[] sz = FreshEyes.SIZE[r.eyeFresh - 1];
            FreshEyes.apply(img, x, y, sz[0], sz[1], r.eyeFreshPos,
                    white, pupil, mix(skin, 0xFFFFFFFF, 0.14f), brow, skin, 0xFF000000);
            return;
        }

        if ("sleepy".equals(style)) {
            for (int i : new int[]{1, 2, 5, 6}) put(x + i, y + 4, pupil);
        } else if ("big".equals(style)) {
            for (int i : new int[]{1, 2, 5, 6}) {
                put(x + i, y + 4, (i == 1 || i == 6) ? white : pupil);
                put(x + i, y + 5, (i == 1 || i == 6) ? shade(white, 0.8f) : pupil);
            }
            put(x + 2, y + 4, shade(pupil, 2.0f));
            put(x + 5, y + 4, shade(pupil, 2.0f));
        } else {
            for (int i : new int[]{1, 2, 5, 6}) {
                put(x + i, y + 4, (i == 1 || i == 6) ? white : pupil);
            }
            put(x + 2, y + 4, shade(pupil, 1.7f));
            put(x + 5, y + 4, shade(pupil, 1.7f));
        }

        // 眉毛
        put(x + 1, y + 3, brow);
        put(x + 2, y + 3, brow);
        put(x + 5, y + 3, brow);
        put(x + 6, y + 3, brow);

        // 鼻子只留一点阴影，嘴一小条
        put(x + 3, y + 6, shade(skin, 0.86f));
        put(x + 4, y + 6, shade(skin, 0.86f));
        put(x + 3, y + 7, shade(skin, 0.92f));
        put(x + 4, y + 7, shade(skin, 0.92f));

        // 下半张脸收一点阴影，别看着像一张纸
        for (int i = 1; i <= 6; i++) put(x + i, y + 7, shade(skin, 0.78f));
        put(x + 2, y + 7, shade(skin, 0.70f));
        put(x + 5, y + 7, shade(skin, 0.70f));
        // 嘴
        put(x + 3, y + 7, mix(shade(skin, 0.55f), 0xFF8E3B3B, 0.45f));
        put(x + 4, y + 7, mix(shade(skin, 0.55f), 0xFF8E3B3B, 0.45f));
    }

    void faceExtra(int[] rect) {
        int x = rect[0], y = rect[1];
        String extra = r.faceExtra;

        if ("glasses".equals(extra)) {
            int frame = 0xFF2A2F38;
            for (int i = 1; i <= 6; i++) {
                put(x + i, y + 2, frame);
                put(x + i, y + 5, frame);
            }
            for (int i : new int[]{3, 4}) {
                put(x + i, y + 3, frame);
                put(x + i, y + 4, frame);
            }
            put(x + 0, y + 3, frame);
            put(x + 0, y + 4, frame);
            put(x + 7, y + 3, frame);
            put(x + 7, y + 4, frame);
        } else if ("sunglasses".equals(extra)) {
            int dark = 0xFF15181D;
            for (int i = 1; i <= 6; i++) {
                put(x + i, y + 3, dark);
                put(x + i, y + 4, dark);
            }
            put(x + 2, y + 3, 0xFF4A5563);
            put(x + 5, y + 4, 0xFF4A5563);
        } else if ("mask".equals(extra)) {
            int cloth = 0xFFE4E8EE;
            for (int i = 1; i <= 6; i++) {
                for (int j : new int[]{5, 6, 7}) put(x + i, y + j, j < 7 ? cloth : shade(cloth, 0.92f));
            }
            for (int i = 1; i <= 6; i++) put(x + i, y + 5, shade(cloth, 0.84f));
            put(x + 0, y + 4, shade(cloth, 0.9f));
            put(x + 7, y + 4, shade(cloth, 0.9f));
        } else if ("beard".equals(extra)) {
            int hc = shade(hair, 0.92f);
            for (int i = 1; i <= 6; i++) put(x + i, y + 7, hc);
            for (int i : new int[]{1, 6}) {
                put(x + i, y + 5, hc);
                put(x + i, y + 6, hc);
            }
            put(x + 2, y + 5, shade(hair, 0.82f));
            put(x + 5, y + 5, shade(hair, 0.82f));
        }
    }

    void hair(int[][] f) {
        String style = r.hairStyle;
        if ("bald".equals(style)) return;
        int hc = hair;

        if ("mohawk".equals(style)) {
            int[] rc = f[TOP];
            fillRect(new int[]{rc[0] + 2, rc[1], 3, rc[3]}, hc, 0.12f, 0.02f);
        } else {
            fillRect(f[TOP], hc, 0.12f, 0.02f);
        }

        int frontRows, sideRows, backRows;
        switch (style) {
            case "buzz": frontRows = 1; sideRows = 1; backRows = 2; break;
            case "short": frontRows = 2; sideRows = 2; backRows = 4; break;
            case "bangs": frontRows = 2; sideRows = 2; backRows = 3; break;
            case "middle": frontRows = 2; sideRows = 2; backRows = 3; break;
            case "long": frontRows = 2; sideRows = 3; backRows = 8; break;
            case "ponytail": frontRows = 2; sideRows = 2; backRows = 4; break;
            case "mohawk": frontRows = 2; sideRows = 0; backRows = 2; break;
            case "curly": frontRows = 3; sideRows = 3; backRows = 6; break;
            default: frontRows = 2; sideRows = 2; backRows = 4; break;
        }

        int[] bk = f[BACK];
        fillRect(new int[]{bk[0], bk[1], bk[2], backRows}, hc, 0.06f, 0.02f);

        for (int fi : new int[]{LEFT, RIGHT}) {
            int[] rc = f[fi];
            fillRect(new int[]{rc[0], rc[1], rc[2], sideRows}, hc, 0.06f, 0.02f);
        }

        int[] fr = f[FRONT];
        if (!"mohawk".equals(style) && !"bald".equals(style)) {
            fillRect(new int[]{fr[0], fr[1], 1, Math.min(fr[3], frontRows + 2)}, hc, 0.07f, 0.01f);
            fillRect(new int[]{fr[0] + fr[2] - 1, fr[1], 1, Math.min(fr[3], frontRows + 2)}, hc, 0.07f, 0.01f);
        }
        if ("mohawk".equals(style)) {
            fillRect(new int[]{fr[0] + 3, fr[1], 2, frontRows}, hc, 0.06f, 0.02f);
        } else if ("bangs".equals(style) || "middle".equals(style)) {
            fillRect(new int[]{fr[0], fr[1], fr[2], frontRows}, hc, 0.06f, 0.02f);
            for (int i : new int[]{1, 2, 5, 6})
                fillRect(new int[]{fr[0] + i, fr[1] + frontRows, 1, 1}, hc, 0.08f, 0.02f);
        } else if ("curly".equals(style)) {
            fillRect(new int[]{fr[0], fr[1], fr[2], frontRows}, hc, 0.06f, 0.02f);
            for (int i = 0; i < fr[2]; i++) {
                if (rng.nextFloat() < 0.55f)
                    fillRect(new int[]{fr[0] + i, fr[1] + frontRows, 1, 1}, hc, 0.08f, 0.02f);
            }
        } else {
            fillRect(new int[]{fr[0], fr[1], fr[2], frontRows}, hc, 0.06f, 0.02f);
        }

        for (int n = 0; n < 6; n++) {
            int gx = fr[0] + rng.nextInt(fr[2]);
            int gy = fr[1] + rng.nextInt(Math.max(1, frontRows));
            put(gx, gy, shade(hc, 1.18f));
        }
    }

    void hairOverlay() {
        String style = r.hairStyle;
        if ("bald".equals(style) || "buzz".equals(style) || "short".equals(style)
                || "bangs".equals(style) || "middle".equals(style)) return;
        int[][] f = faces(HAT);
        int hc = hair;
        if ("long".equals(style)) {
            int[] rc = f[BACK];
            fillRect(new int[]{rc[0], rc[1], rc[2], 8}, hc, 0.05f, 0.02f);
            for (int fi : new int[]{LEFT, RIGHT}) {
                int[] s = f[fi];
                fillRect(new int[]{s[0], s[1], s[2], 5}, hc, 0.05f, 0.02f);
            }
            int[] tp = f[TOP];
            fillRect(new int[]{tp[0], tp[1], tp[2], tp[3]}, hc, 0.10f, 0.02f);
        } else if ("ponytail".equals(style)) {
            int[] rc = f[BACK];
            fillRect(new int[]{rc[0] + 2, rc[1], 4, 8}, hc, 0.06f, 0.02f);
            fillRect(new int[]{rc[0] + 3, rc[1] + 6, 2, 2}, shade(hc, 0.86f), 0.08f, 0f);
        } else if ("mohawk".equals(style)) {
            int[] tp = f[TOP];
            fillRect(new int[]{tp[0] + 3, tp[1], 2, tp[3]}, hc, 0.10f, 0.02f);
            int[] rc = f[BACK];
            fillRect(new int[]{rc[0] + 2, rc[1], 4, 8}, hc, 0.05f, 0.02f);
        } else if ("curly".equals(style)) {
            int[] rc = f[BACK];
            fillRect(new int[]{rc[0], rc[1], rc[2], 7}, hc, 0.05f, 0.02f);
            for (int fi : new int[]{LEFT, RIGHT}) {
                int[] s = f[fi];
                fillRect(new int[]{s[0], s[1], s[2], 4}, hc, 0.05f, 0.02f);
            }
        }
    }

    void hat() {
        String kind = r.hat;
        int col = r.hatColor;
        int[][] f = faces(HAT);
        if ("cap".equals(kind)) {
            fillRect(f[TOP], col, 0.12f, 0.02f);
            for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1], rc[2], 2}, col, 0.08f, 0.02f);
            }
            int[] fr = f[FRONT];
            fillRect(new int[]{fr[0], fr[1] + 2, fr[2], 1}, shade(col, 0.7f), 0.08f, 0f);
            fillRect(new int[]{fr[0] + 1, fr[1] + 3, 6, 1}, shade(col, 0.62f), 0.08f, 0f);
        } else if ("hood".equals(kind)) {
            fillRect(f[TOP], shade(col, 0.96f), 0.12f, 0.02f);
            int[] bk = f[BACK];
            fillRect(new int[]{bk[0], bk[1], bk[2], 8}, col, 0.08f, 0.02f);
            for (int fi : new int[]{LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1], rc[2], 5}, col, 0.08f, 0.02f);
            }
            int[] fr = f[FRONT];
            fillRect(new int[]{fr[0], fr[1], fr[2], 2}, col, 0.08f, 0.02f);
            fillRect(new int[]{fr[0] + 1, fr[1] + 1, fr[2] - 2, 1}, shade(col, 0.72f), 0.08f, 0f);
        } else if ("army".equals(kind)) {
            fillRect(f[TOP], shade(col, 0.92f), 0.12f, 0.02f);
            for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1], rc[2], 3}, shade(col, 0.96f), 0.08f, 0.02f);
            }
            int[] fr = f[FRONT];
            fillRect(new int[]{fr[0], fr[1] + 3, fr[2], 1}, shade(col, 0.55f), 0.08f, 0f);
            fillRect(new int[]{fr[0] + 3, fr[1] + 1, 2, 1}, accent, 0.08f, 0f);
        } else if ("headset".equals(kind)) {
            int[] tp = f[TOP];
            fillRect(new int[]{tp[0] + 2, tp[1], 4, tp[3]}, shade(col, 0.86f), 0.1f, 0.02f);
            for (int fi : new int[]{LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0] + 2, rc[1] + 2, Math.max(1, rc[2] - 4), 4}, col, 0.1f, 0.02f);
                fillRect(new int[]{rc[0] + 3, rc[1] + 3, Math.max(1, rc[2] - 6), 2},
                        shade(accent, 0.9f), 0.08f, 0.02f);
            }
        }
    }

    // ---------------------------------------------------------------- 第二层外壳
    void outerLayer() {
        if (!r.outer) return;
        coatOuter();
        sleeveOuter();
        legOuter();
    }

    /** 外套外层：只加肩线、衣摆、开襟和肩甲，胸口图案留给第一层 */
    void coatOuter() {
        String style = r.topStyle;
        boolean coat = "jacket".equals(style) || "hoodie".equals(style)
                || "mecha".equals(style) || "shirt".equals(style);
        if (!coat) return;
        int[][] f = faces(JACKET);
        int[] tp = f[TOP];
        fillRect(new int[]{tp[0], tp[1], tp[2], tp[3]}, shade(top, 1.06f), 0.10f, 0.02f);
        int[] bk = f[BACK];
        fillRect(new int[]{bk[0], bk[1] + bk[3] - 2, bk[2], 2},
                shade(top, 0.9f), 0.06f, 0.02f);
        int[] fr = f[FRONT];
        fillRect(new int[]{fr[0], fr[1] + fr[3] - 2, fr[2], 2},
                shade(top, 0.9f), 0.06f, 0.02f);
        for (int fi : new int[]{LEFT, RIGHT}) {
            int[] rc = f[fi];
            fillRect(new int[]{rc[0], rc[1] + rc[3] - 2, rc[2], 2},
                    shade(top, 0.92f), 0.06f, 0.02f);
        }
        if ("mecha".equals(style)) {
            fillRect(new int[]{fr[0], fr[1] + 1, 2, 4}, shade(accent, 0.85f), 0.08f, 0.02f);
            fillRect(new int[]{fr[0] + 6, fr[1] + 1, 2, 4}, shade(accent, 0.85f), 0.08f, 0.02f);
            fillRect(new int[]{fr[0], fr[1] + 9, fr[2], 1}, accent, 0.08f, 0.02f);
        }
    }

    /** 袖子外层：只加袖口一圈和肩线 */
    void sleeveOuter() {
        boolean longSleeve = !"tee".equals(r.topStyle);
        if (!longSleeve) return;
        int cut = 9;
        for (int part : new int[]{RARMO, LARMO}) {
            int[][] f = armFaces(part);
            for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1] + cut - 3, rc[2], 3},
                        shade(top, 1.04f), 0.08f, 0.02f);
                fillRect(new int[]{rc[0], rc[1] + cut - 3, rc[2], 1},
                        shade(top, 0.86f), 0.06f, 0f);
            }
            int[] tp = f[TOP];
            fillRect(new int[]{tp[0], tp[1], tp[2], tp[3]}, shade(top, 1.06f), 0.10f, 0.02f);
        }
    }

    /** 裤腿外层：裤脚翻边，靴子再加一截靴筒 */
    void legOuter() {
        if ("short".equals(r.pantsStyle)) return;
        boolean boot = "boot".equals(r.shoeStyle);
        boolean cargo = "cargo".equals(r.pantsStyle);
        int rows = boot ? 3 : (cargo ? 2 : 1);
        for (int part : new int[]{RLEGO, LLEGO}) {
            int[][] f = faces(part);
            for (int fi : new int[]{FRONT, BACK, LEFT, RIGHT}) {
                int[] rc = f[fi];
                fillRect(new int[]{rc[0], rc[1] + rc[3] - rows, rc[2], rows},
                        shade(pants, 1.05f), 0.08f, 0.02f);
                if (boot) {
                    fillRect(new int[]{rc[0], rc[1] + rc[3] - 2, rc[2], 2},
                            shade(shoe, 1.06f), 0.08f, 0.02f);
                }
            }
        }
    }

    // ---------------------------------------------------------------- 组装
    public static int[] build(Recipe recipe) {
        if (recipe.handPreset >= 0) {
            int[] art = Art.build(recipe.handPreset);
            if (art != null) {
                int[] out = new int[N * N];
                for (int i = 0; i < out.length; i++)
                    out[i] = art[i] == 0 ? 0 : (0xFF000000 | art[i]);
                return out;
            }
        }
        int[] pixels = new int[N * N];
        SkinGen p = new SkinGen(recipe);
        p.legs();
        p.body();
        p.arms();
        p.outerLayer();
        p.head();
        p.hairOverlay();
        System.arraycopy(p.img, 0, pixels, 0, N * N);
        return pixels;
    }

    /** 左半身留空时，用右半身镜像补齐（不少皮肤站只有右侧画了） */
    public static void fillMissing(int[] px) {
        // 若整张图有大面积透明，则把右半身的对应位置镜像过去
        int transparent = 0;
        for (int i = 0; i < px.length; i++) if (((px[i] >>> 24) & 255) == 0) transparent++;
        if (transparent < px.length / 6) return;
        int[] pairs = {LARM, RARM, LLEG, RLEG};          // 目标, 来源
        for (int i = 0; i < pairs.length; i += 2) {
            int dstPart = pairs[i], srcPart = pairs[i + 1];
            int[][] dst = faces(dstPart);
            int[][] src = faces(srcPart);
            for (int fi = 0; fi < 6; fi++) {
                int[] d = dst[fi], s = src[fi];
                for (int j = 0; j < d[3]; j++)
                    for (int ii = 0; ii < d[2]; ii++) {
                        int v = px[(d[1] + j) * N + d[0] + ii];
                        if (((v >>> 24) & 255) != 0) continue;
                        int sx = s[0] + (s[2] - 1 - ii);
                        if (sx < s[0]) sx = s[0];
                        px[(d[1] + j) * N + d[0] + ii] = px[(s[1] + j) * N + sx];
                    }
            }
        }
    }
}
