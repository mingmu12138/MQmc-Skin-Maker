package com.flint.skinmaker;

/** 一套皮肤的全部参数。颜色一律 ARGB int。 */
public class Recipe {
    public String model = "steve";
    public int skinTone = 0xFFE8B98F;
    public String hairStyle = "short";
    public int hairColor = 0xFF241C1A;
    public String eyeStyle = "normal";
    public int eyeColor = 0xFF2F4A6B;
    public String faceExtra = "none";
    public String topStyle = "tee";
    public int topColor = 0xFF3A6EA5;
    public int accent = 0xFFE8EAED;
    public String pantsStyle = "long";
    public int pantsColor = 0xFF2E3B4E;
    public String shoeStyle = "sneaker";
    public int shoeColor = 0xFF1B1F26;
    public String hat = "none";
    public int hatColor = 0xFFC9CED6;
    /** 是否生成第二层外壳（外套 / 袖子 / 裤脚 / 头发 / 帽子） */
    public boolean outer = true;
    /** ≥0 时直接用 Art 里的手绘贴图，不走参数生成 */
    public int handPreset = -1;
    /** Fresh Moves 眼型：0=不用（走 eyeStyle），1..6 对应 FreshEyes.SIZE 的 1×1…2×3 */
    public int eyeFresh = 0;
    /** Fresh Moves 眼位：0 下 / 1 中下 / 2 中上 / 3 上 */
    public int eyeFreshPos = 0;

    public Recipe copy() {
        Recipe r = new Recipe();
        r.model = model;
        r.skinTone = skinTone;
        r.hairStyle = hairStyle;
        r.hairColor = hairColor;
        r.eyeStyle = eyeStyle;
        r.eyeColor = eyeColor;
        r.faceExtra = faceExtra;
        r.topStyle = topStyle;
        r.topColor = topColor;
        r.accent = accent;
        r.pantsStyle = pantsStyle;
        r.pantsColor = pantsColor;
        r.shoeStyle = shoeStyle;
        r.shoeColor = shoeColor;
        r.hat = hat;
        r.hatColor = hatColor;
        r.outer = outer;
        r.handPreset = handPreset;
        r.eyeFresh = eyeFresh;
        r.eyeFreshPos = eyeFreshPos;
        return r;
    }

    /** 独一无二的种子：同一套参数永远生成同一张皮肤。 */
    public long seed() {
        String s = model + "|" + skinTone + "|" + hairStyle + "|" + hairColor + "|"
                + eyeStyle + "|" + eyeColor + "|" + faceExtra + "|" + topStyle + "|"
                + topColor + "|" + accent + "|" + pantsStyle + "|" + pantsColor + "|"
                + shoeStyle + "|" + shoeColor + "|" + hat + "|" + hatColor
                + "|" + (outer ? "1" : "0") + "|" + eyeFresh + "|" + eyeFreshPos;
        long h = 1125899906842597L;
        for (int i = 0; i < s.length(); i++) h = 31 * h + s.charAt(i);
        return h;
    }

    // ---------------- 选项表 ----------------
    public static final String[][] MODELS = {
            {"经典 · 粗手臂", "steve"}, {"纤细 · 细手臂", "alex"}};

    public static final String[][] HAIR_STYLES = {
            {"光头", "bald"}, {"寸头", "buzz"}, {"短发", "short"}, {"刘海", "bangs"},
            {"中分", "middle"}, {"长发", "long"}, {"马尾", "ponytail"},
            {"莫西干", "mohawk"}, {"卷发", "curly"}};

    public static final String[][] EYE_STYLES = {
            {"普通", "normal"}, {"眯眼", "sleepy"}, {"圆眼", "big"}};

    public static final String[][] FACE_EXTRAS = {
            {"无", "none"}, {"眼镜", "glasses"}, {"墨镜", "sunglasses"},
            {"口罩", "mask"}, {"胡须", "beard"}};

    public static final String[][] TOP_STYLES = {
            {"T恤", "tee"}, {"卫衣", "hoodie"}, {"衬衫", "shirt"}, {"夹克", "jacket"},
            {"条纹", "stripe"}, {"格子", "plaid"}, {"迷彩", "camo"},
            {"星空", "space"}, {"机甲", "mecha"}};

    public static final String[][] PANTS_STYLES = {
            {"长裤", "long"}, {"短裤", "short"}, {"工装裤", "cargo"}};

    public static final String[][] SHOE_STYLES = {
            {"运动鞋", "sneaker"}, {"靴子", "boot"}, {"光脚", "bare"}};

    public static final String[][] HATS = {
            {"无", "none"}, {"棒球帽", "cap"}, {"兜帽", "hood"},
            {"军帽", "army"}, {"耳机", "headset"}};

    // ---------------- 色板 ----------------
    public static final int[] SKIN_TONES = {
            0xFFF2D6BD, 0xFFE8B98F, 0xFFD2A079, 0xFFB5804F, 0xFF8A5A36, 0xFF5E3B24};

    public static final int[] HAIR_COLORS = {
            0xFF241C1A, 0xFF4A3227, 0xFF7A4E2D, 0xFFC79A4E, 0xFF8E3B2A,
            0xFFC9CED6, 0xFF2E5A8A, 0xFF5B3E7A, 0xFFC97A9B};

    public static final int[] EYE_COLORS = {
            0xFF2F4A6B, 0xFF1D1F24, 0xFF5A3A22, 0xFF3E6B4A,
            0xFF9A6B2E, 0xFF8E2F2F, 0xFF5FA8C7};

    /** 通用色板：上衣 / 点缀 / 裤子 / 鞋 / 帽子都用它 */
    public static final int[] PALETTE = {
            0xFFE8EAED, 0xFFC9CED6, 0xFF8A939E, 0xFF4A5563, 0xFF2B3033, 0xFF15181D,
            0xFFFFFFFF, 0xFFF2D6BD, 0xFFE8B98F, 0xFFC9A46B, 0xFF8A6A3E, 0xFF5E3B24,
            0xFF8E3B2A, 0xFFC0523F, 0xFFE8A33C, 0xFFE8EEF6, 0xFF4A5A32, 0xFF2E3A20,
            0xFF3E6B4A, 0xFF7FD1C0, 0xFF2F7BC4, 0xFF3A6EA5, 0xFF2E5A8A, 0xFF4A9EFF,
            0xFFC97A9B, 0xFFE0509B, 0xFF5B3E7A, 0xFF6E4A8A, 0xFF1A1030, 0xFF201830,
            0xFF7A6242, 0xFF3A4230, 0xFF2A2F38, 0xFF1E242C, 0xFFB85C5C, 0xFF111318};

    // ---------------- 预设 ----------------
    public static final String[] PRESET_NAMES = {
            "白蓝科技", "暗夜刺客", "森林游侠", "赛博粉",
            "校园", "沙漠旅人", "侦探", "机甲驾驶员"};

    public static Recipe defaultRecipe() {
        return new Recipe();
    }

    public void applyPreset(int idx) {
        handPreset = idx;
        switch (idx) {
            case 0: // 白蓝科技
                topStyle = "mecha"; topColor = 0xFFE8EEF6; accent = 0xFF2F7BC4;
                pantsColor = 0xFF25303E; hairColor = 0xFF1E2A38; hairStyle = "short";
                skinTone = 0xFFE8B98F; shoeColor = 0xFF1B222C; hat = "none";
                faceExtra = "none";
                break;
            case 1: // 暗夜刺客
                topStyle = "jacket"; topColor = 0xFF1E2128; accent = 0xFF8E3B2A;
                pantsColor = 0xFF161A20; hairColor = 0xFF241C1A; hairStyle = "ponytail";
                skinTone = 0xFFD2A079; shoeColor = 0xFF111318; hat = "none";
                break;
            case 2: // 森林游侠
                topStyle = "camo"; topColor = 0xFF4A5A32; accent = 0xFF2E3A20;
                pantsColor = 0xFF3A4230; hairColor = 0xFF4A3227; hairStyle = "short";
                skinTone = 0xFFE8B98F; shoeColor = 0xFF2A2A24;
                hat = "hood"; hatColor = 0xFF3E4A28;
                break;
            case 3: // 赛博粉
                topStyle = "space"; topColor = 0xFF1A1030; accent = 0xFFE0509B;
                pantsColor = 0xFF201830; hairColor = 0xFFC97A9B; hairStyle = "mohawk";
                skinTone = 0xFFF2D6BD; shoeColor = 0xFF151018; hat = "none";
                break;
            case 4: // 校园
                topStyle = "shirt"; topColor = 0xFFF2F4F7; accent = 0xFF3A6EA5;
                pantsColor = 0xFF2E3B4E; hairColor = 0xFF241C1A; hairStyle = "short";
                skinTone = 0xFFE8B98F; shoeColor = 0xFFE8EAED; hat = "none";
                break;
            case 5: // 沙漠旅人
                topStyle = "tee"; topColor = 0xFFC9A46B; accent = 0xFF8A6A3E;
                pantsColor = 0xFF7A6242; hairColor = 0xFF4A3227; hairStyle = "buzz";
                skinTone = 0xFFB5804F; shoeColor = 0xFF4A3B2A; hat = "cap";
                hatColor = 0xFFC9A46B;
                break;
            case 6: // 侦探
                topStyle = "jacket"; topColor = 0xFF3A3F4A; accent = 0xFFC8CDD6;
                pantsColor = 0xFF2A2F38; hairColor = 0xFF4A3227; hairStyle = "middle";
                skinTone = 0xFFE8B98F; shoeColor = 0xFF1B1F26; hat = "army";
                hatColor = 0xFF3A3F4A;
                break;
            case 7: // 机甲驾驶员
                topStyle = "mecha"; topColor = 0xFF2B333F; accent = 0xFFE8A33C;
                pantsColor = 0xFF1E242C; hairColor = 0xFF1E2A38; hairStyle = "buzz";
                skinTone = 0xFFD2A079; shoeColor = 0xFF151A21; hat = "headset";
                hatColor = 0xFF2B333F;
                break;
            default:
                break;
        }
    }


    // ---------------- 随机 ----------------

    /** 成套的配色：先定一个主色，其余颜色都由它推出来，不会出现互相对撞的搭配 */
    public void randomize(java.util.Random r) {
        model = r.nextInt(4) == 0 ? "alex" : "steve";
        skinTone = SKIN_TONES[r.nextInt(3)];

        // 发型：莫西干只偶尔出现
        int hs = r.nextInt(100);
        hairStyle = hs < 10 ? "mohawk" : HAIR_STYLES[1 + r.nextInt(HAIR_STYLES.length - 1)][1];
        boolean fantasyHair = r.nextInt(100) < 18;
        hairColor = fantasyHair ? HAIR_FANCY[r.nextInt(HAIR_FANCY.length)]
                : HAIR_NATURAL[r.nextInt(HAIR_NATURAL.length)];

        eyeColor = EYE_COLORS[r.nextInt(EYE_COLORS.length)];
        eyeStyle = EYE_STYLES[r.nextInt(EYE_STYLES.length)][1];
        faceExtra = r.nextInt(100) < 22 ? FACE_EXTRAS[1 + r.nextInt(FACE_EXTRAS.length - 1)][1] : "none";

        // 服装套装：上衣 / 裤子 / 鞋从同一套里出，风格不打架
        String[] outfit = OUTFITS[r.nextInt(OUTFITS.length)];
        topStyle = outfit[0];
        pantsStyle = outfit[1];
        shoeStyle = outfit[2];

        if (r.nextInt(100) < 26) {
            // 素色系：白 / 灰 / 黑打底，点缀色跳出来
            int[] neutrals = {0xFFF2F4F7, 0xFFE4E7EC, 0xFFC8CDD6, 0xFF9AA3AE, 0xFF2B3038, 0xFF1A1F26};
            topColor = neutrals[r.nextInt(neutrals.length)];
            pantsColor = darken(r, topColor, 0.35f + r.nextFloat() * 0.3f);
            shoeColor = luma(topColor) > 0.6f ? 0xFF1B1F26 : 0xFFE8EAED;
            accent = hsl(r.nextInt(360), 0.65f, 0.48f);
        } else {
            int h = r.nextInt(360);
            float s = 0.22f + r.nextFloat() * 0.3f;
            topColor = hsl(h, s, 0.58f + r.nextFloat() * 0.24f);
            accent = r.nextBoolean()
                    ? hsl(h, 0.7f, 0.42f)
                    : hsl((h + 165 + r.nextInt(40)) % 360, 0.62f, 0.45f);
            pantsColor = hsl(h, 0.18f + r.nextFloat() * 0.14f, 0.20f + r.nextFloat() * 0.14f);
            shoeColor = hsl(h, 0.10f, 0.14f + r.nextFloat() * 0.12f);
        }

        int hp = r.nextInt(100);
        hat = hp < 45 ? "none" : HATS[1 + r.nextInt(HATS.length - 1)][1];
        hatColor = r.nextBoolean() ? topColor : accent;
        outer = r.nextInt(100) < 55;
    }

    // ---------------- 颜色工具 ----------------

    static int hsl(int h, float s, float v) {
        return 0xFF000000 | SkinGen.fromHsv(h / 360f, s, v, 255) & 0xFFFFFF;
    }

    static float luma(int c) {
        return (((c >> 16) & 255) * 3 + ((c >> 8) & 255) * 6 + (c & 255)) / 2550f;
    }

    static int darken(java.util.Random r, int c, float k) {
        float[] hsv = SkinGen.toHsv(c);
        return hsl((int) (hsv[0] * 360), hsv[1] * 0.7f, Math.max(0.10f, hsv[2] * k));
    }

    /** 自然的发色 */
    public static final int[] HAIR_NATURAL = {
            0xFF241C1A, 0xFF2E2420, 0xFF4A3227, 0xFF63422E, 0xFF8A6440,
            0xFFC79A4E, 0xFFA87B4A, 0xFF7A2E22, 0xFF5A5A5F, 0xFFC9CED6};

    /** 偶尔来一点彩发 */
    public static final int[] HAIR_FANCY = {
            0xFF2E5A8A, 0xFF5B3E7A, 0xFFC97A9B, 0xFF7FD1C0, 0xFFC9C9CF, 0xFFB85C5C};

    /** 上衣 / 裤子 / 鞋 一起选的套装，避免 T 恤配西裤那种别扭组合 */
    public static final String[][] OUTFITS = {
            {"tee", "long", "sneaker"},
            {"tee", "short", "sneaker"},
            {"hoodie", "long", "sneaker"},
            {"shirt", "long", "sneaker"},
            {"jacket", "long", "boot"},
            {"stripe", "long", "sneaker"},
            {"plaid", "long", "sneaker"},
            {"camo", "cargo", "boot"},
            {"space", "long", "sneaker"},
            {"mecha", "long", "boot"},
    };

    // ---------------- 工具 ----------------
    public static int indexOf(String[][] table, String id) {
        for (int i = 0; i < table.length; i++) if (table[i][1].equals(id)) return i;
        return 0;
    }

    public static String[] labels(String[][] table) {
        String[] out = new String[table.length];
        for (int i = 0; i < table.length; i++) out[i] = table[i][0];
        return out;
    }
}
