package com.flint.skinmaker;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * 只渲染头部的 3D 图标：本体头 + 外层 hat，正交投影，透明底。
 * 用法：java com.flint.skinmaker.HeadIcon <皮肤.png> <输出.png> <尺寸> <yaw度> <pitch度>
 */
public final class HeadIcon {

    public static void main(String[] args) throws Exception {
        String in = args[0];
        String out = args[1];
        int size = args.length > 2 ? Integer.parseInt(args[2]) : 1024;
        float yaw = (float) Math.toRadians(args.length > 3 ? Double.parseDouble(args[3]) : 15);
        float pitch = (float) Math.toRadians(args.length > 4 ? Double.parseDouble(args[4]) : 12);

        BufferedImage src = ImageIO.read(new File(in));
        int[] skin = new int[64 * 64];
        for (int y = 0; y < 64 && y < src.getHeight(); y++)
            for (int x = 0; x < 64 && x < src.getWidth(); x++)
                skin[y * 64 + x] = src.getRGB(x, y);

        BufferedImage img = render(skin, size, size, yaw, pitch);
        ImageIO.write(img, "png", new File(out));
        System.out.println("OK " + out + " " + img.getWidth() + "x" + img.getHeight());
    }

    /** 只画头（8x8x8）与帽子外层（+0.45），屏幕尺寸按头部包围盒自适应 */
    public static BufferedImage render(int[] skin, int W, int H, float yaw, float pitch) {
        int[] fb = new int[W * H];

        float[][] defs = {
                {0f, 24f, 8f, 8f, 8f},
                {0f, 24f - 0.225f, 8.45f, 8.45f, 8.45f}
        };
        int[] parts = {SkinGen.HEAD, SkinGen.HAT};

        float[][] pos = new float[12][8];
        int[][] rect = new int[12][4];
        float[] dep = new float[12];
        int[] faceId = new int[12];
        int cnt = 0;

        // 头心世界坐标 y = 28，缩放让头部刚好占满 88%
        float s = Math.min(W, H) / 14.5f;
        float cyWorld = 28f;

        for (int i = 0; i < 2; i++) {
            float[] b = defs[i];
            int[][] faces = SkinGen.faces(parts[i]);
            float cx = b[0], cy = b[1], w = b[2], h = b[3], d = b[4];
            for (int f = 0; f < 6; f++) {
                float[][] c3 = Skin3D.corners(cx, cy, w, h, d, f);
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    float[] p = proj(c3[k][0], c3[k][1], c3[k][2], yaw, pitch, s, W, H, cyWorld);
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
            Skin3D.drawQuad(fb, W, H, skin, rc[0], rc[1], rc[2], rc[3],
                    p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], Skin3D.LIGHT[faceId[k]]);
        }

        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, W, H, fb, 0, W);
        return img;
    }

    static float[] proj(float x, float y, float z, float yaw, float pitch,
                        float s, int W, int H, float cyWorld) {
        y -= cyWorld;
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        float x1 = x * cy + z * sy;
        float z1 = -x * sy + z * cy;
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float y1 = y * cp - z1 * sp;
        float z2 = y * sp + z1 * cp;
        return new float[]{W / 2f + x1 * s, H / 2f - y1 * s, -z2};
    }
}
