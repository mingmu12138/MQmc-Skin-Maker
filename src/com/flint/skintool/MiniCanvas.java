package com.flint.skintool;

import com.flint.skinmaker.Skin3D;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** 编辑窗口角落的全身小预览 */
class MiniCanvas extends JPanel {

    private static final int RW = 96, RH = 128;
    private final int[] fb = new int[RW * RH];
    private final BufferedImage img = new BufferedImage(RW, RH, BufferedImage.TYPE_INT_ARGB);
    private int[] skin;
    private String model = "steve";

    MiniCanvas() {
        setOpaque(false);
        setPreferredSize(new Dimension(96, 128));
    }

    void setSkin(int[] px, String mdl) {
        skin = px;
        model = mdl;
        repaint();
    }

    void setModel(String m) {
        model = m;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (skin == null) return;
        Graphics2D g = (Graphics2D) g0;
        Skin3D.render(fb, RW, RH, -0.4f, 0.35f, 1f, skin, model);
        img.setRGB(0, 0, RW, RH, fb, 0, RW);
        int w = getWidth(), h = getHeight();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(img, 0, 0, w, h, null);
    }
}
