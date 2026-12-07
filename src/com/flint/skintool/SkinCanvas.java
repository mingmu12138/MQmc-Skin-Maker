package com.flint.skintool;

import com.flint.skinmaker.Skin3D;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.*;

/** 3D 预览面板：拖动旋转、滚轮缩放、双击回正 */
class SkinCanvas extends JPanel {

    private int[] skin;
    private String model = "steve";
    private float yaw = -0.45f, pitch = 0.38f, zoom = 1f;

    private int[] fb = new int[1];
    private BufferedImage img;
    private int lx, ly;
    private boolean drag;
    private Point press;

    SkinCanvas() {
        setBackground(Theme.BG);
        setOpaque(true);
        MouseAdapter a = new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                press = e.getPoint();
                lx = e.getX();
                ly = e.getY();
                drag = true;
            }

            public void mouseReleased(MouseEvent e) {
                drag = false;
            }

            public void mouseDragged(MouseEvent e) {
                if (!drag) return;
                yaw -= (e.getX() - lx) * 0.012f;
                pitch += (e.getY() - ly) * 0.010f;
                pitch = (float) Math.max(-1.2, Math.min(1.2, pitch));
                lx = e.getX();
                ly = e.getY();
                repaint();
            }

            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) resetView();
            }

            public void mouseWheelMoved(MouseWheelEvent e) {
                zoom *= e.getWheelRotation() > 0 ? 0.92f : 1.08f;
                zoom = (float) Math.max(0.45, Math.min(2.6, zoom));
                repaint();
            }
        };
        addMouseListener(a);
        addMouseMotionListener(a);
        addMouseWheelListener(a);
    }

    void setSkin(int[] px, String mdl) {
        this.skin = px;
        if (mdl != null) this.model = mdl;
        repaint();
    }

    void setModel(String m) {
        model = m;
        repaint();
    }

    String getModel() {
        return model;
    }

    void resetView() {
        yaw = -0.45f;
        pitch = 0.38f;
        zoom = 1f;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        int w = getWidth(), h = getHeight();
        if (skin == null || w < 2 || h < 2) return;
        if (fb.length != w * h) fb = new int[w * h];
        Skin3D.render(fb, w, h, yaw, pitch, zoom, skin, model);
        if (img == null || img.getWidth() != w || img.getHeight() != h)
            img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, w, h, fb, 0, w);
        g.drawImage(img, 0, 0, null);
    }
}
