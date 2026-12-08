package com.flint.skinmaker;

/**
 * 纯软件渲染的方块人预览：正交投影 + 平行四边形贴图。
 * 所有面按深度全局排序后再画，避免外壳的背面盖住本体的脸。
 * 不引用 Android 类，桌面端也能跑出图来核对。
 */
public final class Skin3D {

    /** 六个面的方向光系数：front back left right top bottom */
    static final float[] LIGHT = {1.0f, 0.90f, 0.82f, 0.82f, 1.06f, 0.68f};

    static final int MAX_FACES = 72;

    /** 每个本体部件：cx, cy, w, h, d */
    static float[][] boxes(String model) {
        final boolean slim = "alex".equals(model);
        float aw = slim ? 3f : 4f;
        float ax = "alex".equals(model) ? 5.5f : 6f;
        return new float[][]{
                {0f, 24f, 8f, 8f, 8f},        // head
                {0f, 12f, 8f, 12f, 4f},       // body
                {-ax, 12f, aw, 12f, 4f},      // right arm
                {ax, 12f, aw, 12f, 4f},       // left arm
                {-2f, 0f, 4f, 12f, 4f},       // right leg
                {2f, 0f, 4f, 12f, 4f}         // left leg
        };
    }

    static boolean isArm(int part) {
        return part == SkinGen.RARM || part == SkinGen.LARM
                || part == SkinGen.RARMO || part == SkinGen.LARMO;
    }

    static final int[] BASE_PARTS = {SkinGen.HEAD, SkinGen.BODY, SkinGen.RARM, SkinGen.LARM,
            SkinGen.RLEG, SkinGen.LLEG};
    static final int[] OVER_PARTS = {SkinGen.HAT, SkinGen.JACKET, SkinGen.RARMO, SkinGen.LARMO,
            SkinGen.RLEGO, SkinGen.LLEGO};

    public static void render(int[] fb, int W, int H, float yaw, float pitch, float zoom,
                              int[] skin, String model) {
        for (int i = 0; i < fb.length; i++) fb[i] = 0;
        float s = Math.min(W / 26f, H / 38f) * zoom;
        final boolean slim = "alex".equals(model);
        float[][] defs = boxes(model);

        float[][] pos = new float[MAX_FACES][8];   // 四角的屏幕坐标
        int[][] rect = new int[MAX_FACES][4];      // 贴图矩形
        float[] dep = new float[MAX_FACES];        // 深度，越大越远
        int[] faceId = new int[MAX_FACES];
        int cnt = 0;

        for (int i = 0; i < 6; i++) {
            float[] b = defs[i];
            for (int layer = 0; layer < 2; layer++) {
                int part = layer == 0 ? BASE_PARTS[i] : OVER_PARTS[i];
                float pad = layer == 0 ? 0f : 0.45f;
                int[][] faces = slim && isArm(part)
                        ? SkinGen.facesSlim(part) : SkinGen.faces(part);
                float cx = b[0], cy = b[1] - pad / 2f;
                float w = b[2] + pad, h = b[3] + pad, d = b[4] + pad;
                for (int f = 0; f < 6; f++) {
                    float[][] c3 = corners(cx, cy, w, h, d, f);
                    float sum = 0f;
                    for (int k = 0; k < 4; k++) {
                        float[] p = proj(c3[k][0], c3[k][1], c3[k][2], yaw, pitch, s, W, H);
                        pos[cnt][k * 2] = p[0];
                        pos[cnt][k * 2 + 1] = p[1];
                        sum += p[2];
                    }
                    dep[cnt] = sum / 4f;
                    rect[cnt] = faces[f];
                    faceId[cnt] = f;
                    cnt++;
                }
            }
        }

        int[] order = new int[cnt];
        for (int i = 0; i < cnt; i++) order[i] = i;
        for (int i = 0; i < cnt - 1; i++)
            for (int j = 0; j < cnt - 1 - i; j++)
                if (dep[order[j]] < dep[order[j + 1]]) {
                    int t = order[j];
                    order[j] = order[j + 1];
                    order[j + 1] = t;
                }

        for (int i = 0; i < cnt; i++) {
            int k = order[i];
            int[] rc = rect[k];
            float[] p = pos[k];
            drawQuad(fb, W, H, skin, rc[0], rc[1], rc[2], rc[3],
                    p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], LIGHT[faceId[k]]);
        }
    }

    /** 面的四角，顺序统一为：纹理左上、右上、右下、左下 */
    static float[][] corners(float cx, float cy, float w, float h, float d, int face) {
        float hw = w / 2f, hd = d / 2f;
        float x0 = cx - hw, x1 = cx + hw;
        float y0 = cy, y1 = cy + h;
        float z0 = hd, z1 = -hd;
        float[][] q = new float[4][3];
        switch (face) {
            case SkinGen.FRONT:
                q[0] = new float[]{x0, y1, z0};
                q[1] = new float[]{x1, y1, z0};
                q[2] = new float[]{x1, y0, z0};
                q[3] = new float[]{x0, y0, z0};
                break;
            case SkinGen.BACK:
                q[0] = new float[]{x1, y1, z1};
                q[1] = new float[]{x0, y1, z1};
                q[2] = new float[]{x0, y0, z1};
                q[3] = new float[]{x1, y0, z1};
                break;
            case SkinGen.RIGHT: // 贴图条对应模型 -x 侧，u 从后往前
                q[0] = new float[]{x0, y1, z1};
                q[1] = new float[]{x0, y1, z0};
                q[2] = new float[]{x0, y0, z0};
                q[3] = new float[]{x0, y0, z1};
                break;
            case SkinGen.LEFT:  // 贴图条对应模型 +x 侧，u 从前往后
                q[0] = new float[]{x1, y1, z0};
                q[1] = new float[]{x1, y1, z1};
                q[2] = new float[]{x1, y0, z1};
                q[3] = new float[]{x1, y0, z0};
                break;
            case SkinGen.TOP:
                q[0] = new float[]{x0, y1, z0};
                q[1] = new float[]{x1, y1, z0};
                q[2] = new float[]{x1, y1, z1};
                q[3] = new float[]{x0, y1, z1};
                break;
            default:
                q[0] = new float[]{x0, y0, z0};
                q[1] = new float[]{x1, y0, z0};
                q[2] = new float[]{x1, y0, z1};
                q[3] = new float[]{x0, y0, z1};
                break;
        }
        return q;
    }

    static float[] proj(float x, float y, float z, float yaw, float pitch,
                        float s, int W, int H) {
        y -= 16f;
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        float x1 = x * cy + z * sy;
        float z1 = -x * sy + z * cy;
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float y1 = y * cp - z1 * sp;
        float z2 = y * sp + z1 * cp;
        return new float[]{W / 2f + x1 * s, H / 2f - y1 * s, -z2};
    }

    static void drawQuad(int[] fb, int W, int H, int[] skin, int u0, int v0, int tw, int th,
                         float ax, float ay, float bx, float by,
                         float cx2, float cy2, float dx, float dy, float light) {
        float e1x = (bx - ax) / tw, e1y = (by - ay) / tw;
        float e2x = (dx - ax) / th, e2y = (dy - ay) / th;
        float det = e1x * e2y - e1y * e2x;
        if (Math.abs(det) < 1e-6f) return;

        float minx = Math.min(Math.min(ax, bx), Math.min(cx2, dx));
        float maxx = Math.max(Math.max(ax, bx), Math.max(cx2, dx));
        float miny = Math.min(Math.min(ay, by), Math.min(cy2, dy));
        float maxy = Math.max(Math.max(ay, by), Math.max(cy2, dy));

        int ix0 = Math.max(0, (int) Math.floor(minx));
        int ix1 = Math.min(W - 1, (int) Math.ceil(maxx));
        int iy0 = Math.max(0, (int) Math.floor(miny));
        int iy1 = Math.min(H - 1, (int) Math.ceil(maxy));

        for (int py = iy0; py <= iy1; py++) {
            float fy = py + 0.5f;
            for (int px = ix0; px <= ix1; px++) {
                float fx = px + 0.5f;
                float gx = fx - ax, gy = fy - ay;
                float uu = (gx * e2y - gy * e2x) / det;
                float vv = (e1x * gy - e1y * gx) / det;
                if (uu < 0f || uu > tw || vv < 0f || vv > th) continue;

                float cov;
                if (uu > 0.8f && uu < tw - 0.8f && vv > 0.8f && vv < th - 0.8f) {
                    cov = 1f;
                } else {
                    int in = 0;
                    for (int sy2 = 0; sy2 < 2; sy2++) {
                        for (int sx2 = 0; sx2 < 2; sx2++) {
                            float sx = px + 0.25f + sx2 * 0.5f;
                            float sy = py + 0.25f + sy2 * 0.5f;
                            float hx = sx - ax, hy = sy - ay;
                            float tu = (hx * e2y - hy * e2x) / det;
                            float tv = (e1x * hy - e1y * hx) / det;
                            if (tu >= 0f && tu <= tw && tv >= 0f && tv <= th) in++;
                        }
                    }
                    cov = in / 4f;
                }
                if (cov <= 0f) continue;

                int ti = (int) uu;
                if (ti >= tw) ti = tw - 1;
                int tj = (int) vv;
                if (tj >= th) tj = th - 1;
                int tex = skin[(v0 + tj) * 64 + u0 + ti];
                if (((tex >>> 24) & 255) == 0) continue;
                blend(fb, py * W + px, applyLight(tex, light), cov);
            }
        }
    }

    static int applyLight(int c, float k) {
        if (k == 1f) return c;
        if (k > 1f) return SkinGen.mix(c, 0xFFFFFFFF, (k - 1f) * 220f / 255f);
        return SkinGen.mix(c, 0xFF000000, (1f - k) * 215f / 255f);
    }

    static void blend(int[] fb, int idx, int src, float cov) {
        int sa = (int) (((src >>> 24) & 255) * cov);
        if (sa <= 0) return;
        int dst = fb[idx];
        int da = (dst >>> 24) & 255;
        float as = sa / 255f;
        float ad = da / 255f * (1f - as);
        float ao = as + ad;
        if (ao <= 0.0001f) return;
        int r = (int) ((((src >> 16) & 255) * as + ((dst >> 16) & 255) * ad) / ao);
        int g = (int) ((((src >> 8) & 255) * as + ((dst >> 8) & 255) * ad) / ao);
        int b = (int) (((src & 255) * as + (dst & 255) * ad) / ao);
        int a = (int) (ao * 255f);
        fb[idx] = (a << 24) | (r << 16) | (g << 8) | b;
    }
}
