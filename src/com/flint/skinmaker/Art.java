package com.flint.skinmaker;

/**
 * 手绘预设：按公式化画法把 64×64 贴图的六个面一次性铺满，不走参数生成。
 * 公式见 README「画法公式」一节：受光/背光/接缝三档、部位阴影清单、
 * 高光只打头顶胸口发梢、二层皮肤只留关键凸起、眼睛四层色块。
 * 纯 Java，两端共用。
 */
public final class Art {

    private static final int N = 64;

    /** 六面受光系数：正面 / 背面 / 侧面 / 顶面 / 底面 */
    static final float K_FRONT = 1.00f, K_BACK = 0.84f, K_SIDE = 0.78f, K_TOP = 1.10f, K_BOTTOM = 0.70f;

    private Art() {
    }

    static final class Cfg {
        int skin, hair, hair2, shirt, shirt2, pants, shoe, accent, eye;
        int hairRows;
        int[] bang;
        /** Fresh Moves 眼型，0 表示沿用固定五官；否则按教程摆眼睛并补眼睑行 */
        int eyeW, eyeH, eyePos;
    }

    static Cfg cfg(int skin, int hair, int hair2, int shirt, int shirt2, int pants, int shoe,
                   int accent, int eye, int hairRows, int... bang) {
        Cfg c = new Cfg();
        c.skin = skin; c.hair = hair; c.hair2 = hair2;
        c.shirt = shirt; c.shirt2 = shirt2; c.pants = pants; c.shoe = shoe;
        c.accent = accent; c.eye = eye; c.hairRows = hairRows; c.bang = bang;
        return c;
    }

    static final Cfg[] PRESETS = {
            cfg(0xF0C8A6, 0x1E2632, 0x2E3A4C, 0xE8EEF6, 0xD2DCE8, 0x2A3342, 0x1A2028, 0x2F7BC4, 0x3A6EA5, 3, 1, 2, 6),
            cfg(0xD8A780, 0x1A1512, 0x2A211C, 0x1E2128, 0x2A2E37, 0x14171C, 0x0E1014, 0x8E3B2A, 0x8E3B2A, 3, 0, 3, 4, 7),
            cfg(0xE8BC93, 0x4A3227, 0x5E4030, 0x4A5A32, 0x3A4826, 0x38402E, 0x2A2A24, 0x2E3A20, 0x5A7A42, 3, 2, 5),
            cfg(0xF4D8C0, 0xC97A9B, 0xE89BB4, 0x1A1030, 0x241640, 0x201830, 0x140F1C, 0xE0509B, 0xE0509B, 3, 1, 6),
            cfg(0xE8BC93, 0x241C1A, 0x3A2A24, 0xF4F6F9, 0xE2E6EC, 0x2E3B4E, 0xE8EAED, 0x3A6EA5, 0x3A6EA5, 3, 0, 1, 6, 7),
            cfg(0xC08A58, 0x5A4030, 0x6E5038, 0xC9A46B, 0xB08A56, 0x7A6242, 0x4A3B2A, 0x8A6A3E, 0x6B4A2A, 2, 2, 5),
            cfg(0xE8BC93, 0x3A2C24, 0x4A3A30, 0x3A3F4A, 0x464C58, 0x2A2F38, 0x1B1F26, 0xC8CDD6, 0x5A6B80, 3, 1, 4),
            cfg(0xD2A079, 0x1E2A38, 0x2C3C50, 0x2B333F, 0x3A4553, 0x1E242C, 0x151A21, 0xE8A33C, 0x4A9EFF, 2, 3, 4)
    };

    public static int count() {
        return PRESETS.length;
    }

    public static int[] build(int idx) {
        if (idx < 0 || idx >= PRESETS.length) return null;
        int[] px = new int[N * N];
        draw(px, PRESETS[idx]);
        return px;
    }

    // ------------------------------------------------------------ 颜色

    static int sh(int c, float k) {
        int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
        return (cap(r) << 16) | (cap(g) << 8) | cap(b);
    }

    static int cap(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return (cap((int) (ar + (br - ar) * t)) << 16) | (cap((int) (ag + (bg - ag) * t)) << 8)
                | cap((int) (ab + (bb - ab) * t));
    }

    /** 亮部：往白提 13% */
    static int lit(int c) {
        return mix(c, 0xFFFFFF, 0.13f);
    }

    /** 暗部：压 18% */
    static int dark(int c) {
        return sh(c, 0.82f);
    }

    /** 接缝：压 30% */
    static int seam(int c) {
        return sh(c, 0.70f);
    }

    // ------------------------------------------------------------ 面

    static final class F {
        final int[] px;
        final int u, v, w, h;

        F(int[] px, int u, int v, int w, int h) {
            this.px = px; this.u = u; this.v = v; this.w = w; this.h = h;
        }

        void put(int i, int j, int c) {
            if (i < 0 || i >= w || j < 0 || j >= h) return;
            int x = u + i, y = v + j;
            if (x < 0 || x >= N || y < 0 || y >= N) return;
            px[y * N + x] = c & 0xFFFFFF;
        }

        void fill(int c) {
            for (int j = 0; j < h; j++)
                for (int i = 0; i < w; i++) put(i, j, c);
        }

        void shade(int c, float k) {
            fill(sh(c, k));
        }

        void row(int j, int c) {
            for (int i = 0; i < w; i++) put(i, j, c);
        }

        void col(int i, int c) {
            for (int j = 0; j < h; j++) put(i, j, c);
        }
    }

    static F face(int[] px, int part, int f) {
        int[] r = SkinGen.faces(part)[f];
        return new F(px, r[0], r[1], r[2], r[3]);
    }

    private static void draw(int[] px, Cfg c) {
        head(px, c);
        body(px, c);
        arm(px, c, SkinGen.RARM);
        arm(px, c, SkinGen.LARM);
        leg(px, c, SkinGen.RLEG);
        leg(px, c, SkinGen.LLEG);
    }

    // ------------------------------------------------------------ 头

    private static void head(int[] px, Cfg c) {


        F front = face(px, SkinGen.HEAD, SkinGen.FRONT);
        F back = face(px, SkinGen.HEAD, SkinGen.BACK);
        F left = face(px, SkinGen.HEAD, SkinGen.LEFT);
        F right = face(px, SkinGen.HEAD, SkinGen.RIGHT);
        F top = face(px, SkinGen.HEAD, SkinGen.TOP);
        F bottom = face(px, SkinGen.HEAD, SkinGen.BOTTOM);

        front.fill(c.skin);
        back.shade(c.hair, K_BACK);
        left.shade(c.hair, K_SIDE);
        right.shade(c.hair, K_SIDE);
        top.shade(c.hair, K_TOP);
        bottom.shade(c.skin, K_BOTTOM);

        // 头顶：边缘接缝 + 中间受光块
        for (int j = 0; j < top.h; j++)
            for (int i = 0; i < top.w; i++)
                if (i == 0 || j == 0 || i == top.w - 1 || j == top.h - 1)
                    top.put(i, j, sh(c.hair, K_TOP * 0.78f));
        for (int j = 2; j < top.h - 1; j++)
            for (int i = 2; i < top.w - 1; i++)
                top.put(i, j, lit(sh(c.hair, K_TOP * 0.92f)));

        // 后脑：发层分界 + 中线
        back.row(back.h - 3, dark(c.hair));
        back.row(back.h - 2, sh(c.hair2, K_BACK));
        back.col(back.w / 2, seam(c.hair));

        // 侧面：发层 4 行 + 鬓角 1 行，往下露耳侧肤色
        for (F s : new F[]{left, right}) {
            for (int j = 0; j < 4 && j < s.h; j++)
                s.row(j, j == 3 ? dark(c.hair) : sh(c.hair, K_SIDE));
            if (4 < s.h) s.row(4, sh(c.hair2, K_SIDE));
            for (int j = 5; j < s.h; j++)
                s.row(j, sh(c.skin, j == 5 ? K_SIDE : K_SIDE * 0.86f));
            s.col(0, dark(sh(c.hair, K_SIDE)));
        }

        // 正面头发：发层固定网格 —— 顶部 2 行 + 刘海 1 行 + 两侧鬓角 1 列
        for (int j = 0; j < 2; j++) {
            front.row(j, c.hair);
            if (j == 0) for (int i = 2; i <= 5; i++) front.put(i, j, lit(c.hair));
        }
        front.row(2, c.hair);
        for (int i : c.bang) if (i >= 0 && i < front.w) front.put(i, 1, c.hair2);
        for (int j = 0; j <= 4; j++) {
            front.put(0, j, c.hair);
            front.put(front.w - 1, j, c.hair);
        }
        front.put(0, 4, dark(c.hair));
        front.put(front.w - 1, 4, dark(c.hair));

        // 发缕：两条竖线把头发分区，发根一行压深（先围一圈，再压底部）
        front.put(2, 0, dark(c.hair)); front.put(2, 1, dark(c.hair));
        front.put(5, 0, dark(c.hair)); front.put(5, 1, dark(c.hair));
        for (int i = 1; i <= 6; i++) front.put(i, 2, sh(c.hair, 0.86f));

        // 第二层：只铺头发形状做外壳，四周拐角一起包住，脸和其余像素留空
        F oh = face(px, SkinGen.HAT, SkinGen.FRONT);
        F ohb = face(px, SkinGen.HAT, SkinGen.BACK);
        F ohl = face(px, SkinGen.HAT, SkinGen.LEFT);
        F ohr = face(px, SkinGen.HAT, SkinGen.RIGHT);
        F oht = face(px, SkinGen.HAT, SkinGen.TOP);

        for (int j = 0; j < 4; j++) {
            oh.row(j, c.hair);
            ohb.row(j, sh(c.hair, K_BACK));
            ohl.row(j, sh(c.hair, K_SIDE));
            ohr.row(j, sh(c.hair, K_SIDE));
        }
        for (int i : new int[]{0, 1, 2, 5, 6, 7}) oh.put(i, 4, sh(c.hair, 0.94f));
        for (int i = 0; i < 8; i++) ohb.put(i, 4, sh(c.hair, K_BACK * 0.9f));
        oht.fill(sh(c.hair, K_TOP));
        for (int j = 0; j < oht.h; j++)
            for (int i = 0; i < oht.w; i++)
                if (i == 0 || j == 0 || i == oht.w - 1 || j == oht.h - 1)
                    oht.put(i, j, sh(c.hair, K_TOP * 0.76f));

        // 五官固定坐标：额 3、眉 4、眼线 5、眼 6、嘴 7
        int brow = mix(sh(c.hair, 0.86f), c.skin, 0.55f);
        int deep = sh(c.eye, 0.70f);

        if (c.eyeW > 0) {
            // Fresh Moves：眼睛位置改由眼型 + 眼位决定，眼睛正上方留一行眼睑
            FreshEyes.apply(px, front.u, front.v, c.eyeW, c.eyeH, c.eyePos,
                    0xFFFFFF, c.eye, mix(c.skin, 0xFFFFFF, 0.14f), brow, c.skin, 0);
        } else {
            front.put(1, 4, brow); front.put(2, 4, brow);
            front.put(5, 4, brow); front.put(6, 4, brow);

            front.put(1, 5, 0xFFFFFF); front.put(2, 5, c.eye);
            front.put(5, 5, c.eye); front.put(6, 5, 0xFFFFFF);

            front.put(3, 6, dark(c.skin)); front.put(4, 6, dark(c.skin));

            front.put(1, 7, mix(c.skin, 0xE08A7A, 0.32f));
            front.put(6, 7, mix(c.skin, 0xE08A7A, 0.32f));
            front.put(3, 7, mix(sh(c.skin, 0.88f), 0xB05A55, 0.5f));
            front.put(4, 7, mix(sh(c.skin, 0.88f), 0xB05A55, 0.5f));
            front.put(0, 7, dark(c.skin)); front.put(7, 7, dark(c.skin));
        }
    }

    // ------------------------------------------------------------ 躯干

    private static void body(int[] px, Cfg c) {
        F front = face(px, SkinGen.BODY, SkinGen.FRONT);
        F back = face(px, SkinGen.BODY, SkinGen.BACK);
        F left = face(px, SkinGen.BODY, SkinGen.LEFT);
        F right = face(px, SkinGen.BODY, SkinGen.RIGHT);
        F top = face(px, SkinGen.BODY, SkinGen.TOP);
        F bottom = face(px, SkinGen.BODY, SkinGen.BOTTOM);

        front.fill(c.shirt);
        back.shade(c.shirt, K_BACK);
        left.shade(c.shirt, K_SIDE);
        right.shade(c.shirt, K_SIDE);
        top.shade(c.shirt, K_TOP);
        bottom.shade(c.pants, K_BOTTOM);

        // 领口：先留出脖子的位置，再画领子和白花边
        front.put(3, 0, c.skin); front.put(4, 0, c.skin);
        front.put(2, 0, sh(c.skin, 0.90f)); front.put(5, 0, sh(c.skin, 0.90f));
        for (int i = 0; i < front.w; i++)
            if (i != 3 && i != 4) front.put(i, 0, mix(c.shirt, c.accent, 0.55f));
        front.row(1, mix(c.shirt, 0xFFFFFF, 0.26f));
        front.row(2, dark(c.shirt));

        // 腰线放在从下往上第 3 格，下摆盖住裤腰，腿才不显短
        front.row(9, c.accent);
        front.row(10, sh(c.shirt, 0.94f));
        front.row(11, seam(c.shirt));

        // 门襟：从开口往上拉，下深上浅，和发缝同一个画法
        for (int j = 2; j < 9; j++) {
            float t = (j - 2) / 7f;
            front.put(3, j, mix(seam(c.shirt), sh(c.shirt, 0.90f), t));
            front.put(4, j, mix(c.shirt, lit(c.shirt), 1f - t));
        }

        // 阴影只留在上衣框里：两侧深、中间受光，不往上越到领口
        for (int j = 3; j < 9; j++) {
            front.put(0, j, dark(c.shirt));
            front.put(7, j, dark(sh(c.shirt, 0.90f)));
            front.put(1, j, lit(c.shirt));
            front.put(2, j, j < 6 ? lit(c.shirt) : c.shirt);
        }

        // 蝴蝶结
        front.put(3, 3, c.accent); front.put(4, 3, c.accent);
        front.put(3, 4, dark(c.accent)); front.put(4, 4, dark(c.accent));

        // 背面单独画：中线两格最深，肩胛一条
        back.row(3, dark(c.shirt));
        back.col(3, seam(c.shirt));
        back.col(4, seam(c.shirt));

        // 侧面与顶部：脖子一圈压深
        for (F s : new F[]{left, right}) {
            s.col(0, dark(c.shirt));
            s.col(s.w - 1, dark(c.shirt));
            s.row(0, dark(sh(c.shirt, K_SIDE)));
        }
        for (int j = 0; j < 2; j++)
            for (int i = 2; i < top.w - 2; i++) top.put(i, j, dark(sh(c.shirt, K_TOP)));

        // 第二层：只做下摆一圈，让衣摆立起来
        F jf = face(px, SkinGen.JACKET, SkinGen.FRONT);
        F jb = face(px, SkinGen.JACKET, SkinGen.BACK);
        F jl = face(px, SkinGen.JACKET, SkinGen.LEFT);
        F jr = face(px, SkinGen.JACKET, SkinGen.RIGHT);
        for (int j = 10; j < 12; j++) {
            jf.row(j, j == 11 ? seam(c.shirt) : sh(c.shirt, 0.94f));
            jb.row(j, sh(c.shirt, K_BACK));
            jl.row(j, sh(c.shirt, K_SIDE));
            jr.row(j, sh(c.shirt, K_SIDE));
        }
    }

    // ------------------------------------------------------------ 手臂

    private static void arm(int[] px, Cfg c, int part) {
        boolean right = part == SkinGen.RARM;
        F front = face(px, part, SkinGen.FRONT);
        F back = face(px, part, SkinGen.BACK);
        F left = face(px, part, SkinGen.LEFT);
        F rightF = face(px, part, SkinGen.RIGHT);
        F top = face(px, part, SkinGen.TOP);
        F bottom = face(px, part, SkinGen.BOTTOM);

        front.fill(c.shirt);
        back.shade(c.shirt, K_BACK);
        left.shade(c.shirt, K_SIDE);
        rightF.shade(c.shirt, K_SIDE);
        top.shade(c.shirt, K_TOP);
        bottom.shade(c.skin, K_BOTTOM);

        int w = front.w;
        int inner = right ? 0 : w - 1;
        int outer = right ? w - 1 : 0;

        // 袖子：内臂最深 -> 肘部 -> 外臂受光，中间留两条竖褶
        for (int j = 0; j < 8; j++) {
            front.put(inner, j, seam(c.shirt));
            front.put(outer, j, j < 5 ? lit(c.shirt) : c.shirt);
            if (w > 2) front.put(inner == 0 ? 1 : w - 2, j, j < 6 ? dark(c.shirt) : seam(c.shirt));
        }
        front.row(6, seam(c.shirt));
        front.row(7, c.accent);

        // 手：腕部压暗，手背受光，内侧阴影
        front.row(8, right ? c.accent : dark(c.skin));
        for (int j = 9; j < front.h; j++) {
            front.row(j, c.skin);
            front.put(inner, j, dark(c.skin));
        }
        front.put(1, front.h - 1, dark(c.skin));
        if (w > 2) front.put(w - 2, front.h - 1, dark(c.skin));

        // 背面与侧面：只做压暗，不放细节
        back.row(7, sh(c.accent, K_BACK));
        back.row(8, sh(c.skin, K_BACK));
        for (F s : new F[]{left, rightF}) {
            s.col(0, dark(c.shirt));
            s.col(s.w - 1, dark(c.shirt));
        }

        // 第二层：袖口一圈，让袖口有厚度
        int ov = right ? SkinGen.RARMO : SkinGen.LARMO;
        for (F s : new F[]{face(px, ov, SkinGen.FRONT), face(px, ov, SkinGen.BACK),
                face(px, ov, SkinGen.LEFT), face(px, ov, SkinGen.RIGHT)}) {
            s.row(7, c.accent);
        }
    }

    // ------------------------------------------------------------ 腿

    private static void leg(int[] px, Cfg c, int part) {
        boolean right = part == SkinGen.RLEG;
        F front = face(px, part, SkinGen.FRONT);
        F back = face(px, part, SkinGen.BACK);
        F left = face(px, part, SkinGen.LEFT);
        F rightF = face(px, part, SkinGen.RIGHT);
        F top = face(px, part, SkinGen.TOP);
        F bottom = face(px, part, SkinGen.BOTTOM);

        front.fill(c.pants);
        back.shade(c.pants, K_BACK);
        left.shade(c.pants, K_SIDE);
        rightF.shade(c.pants, K_SIDE);
        top.shade(c.pants, K_TOP);
        bottom.shade(c.shoe, K_BOTTOM);

        int w = front.w;
        int inner = right ? w - 1 : 0;

        // 两条腿底色调开一点，左右完全一样会显死板
        if (!right) {
            for (int j = 0; j < 9; j++)
                for (int i = 0; i < w; i++) front.put(i, j, mix(c.pants, 0xFFFFFF, 0.05f));
        }

        // 褶皱：第二列 + 最边一列，从下往上由深到浅
        for (int j = 0; j < 9; j++) {
            float t = j / 8f;
            int deep = mix(seam(c.pants), dark(c.pants), t);
            front.put(1, j, deep);
            front.put(w - 1, j, mix(sh(c.pants, 0.90f), sh(c.pants, 0.99f), t));
        }
        // 膝盖压深
        for (int j = 4; j <= 6; j++) front.put(1, j, seam(c.pants));
        // 裤中线
        for (int j = 0; j < 9; j++) front.put(inner, j, seam(c.pants));

        // 长短不一的丝袜：左腿到大腿中，右腿只到膝
        F sockLeg = front;
        int sockTop = right ? 4 : 3;
        for (int j = sockTop; j < 9; j++)
            for (int i = 0; i < w; i++)
                sockLeg.put(i, j, mix(c.pants, 0xFFFFFF, 0.16f));
        for (int j = sockTop; j < 9; j++) sockLeg.put(inner, j, seam(c.pants));

        // 腿环：只加在右腿，打破对称
        if (right) {
            front.row(2, c.accent);
            front.row(3, dark(c.accent));
        }

        // 裤脚 + 鞋 + 鞋底
        front.row(8, dark(c.pants));
        for (int j = 9; j < front.h; j++) front.row(j, c.shoe);
        front.row(front.h - 1, seam(c.shoe));
        front.put(0, 9, lit(c.shoe)); front.put(1, 9, lit(c.shoe));

        back.row(9, sh(c.shoe, K_BACK));
        for (F s : new F[]{left, rightF}) {
            s.col(0, dark(c.pants));
            s.col(s.w - 1, dark(c.pants));
            s.row(9, sh(c.shoe, K_SIDE));
            s.row(s.h - 1, seam(c.shoe));
        }
    }
}
