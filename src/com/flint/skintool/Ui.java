package com.flint.skintool;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.function.Consumer;

/** 一套极简的自绘控件，避开 Swing 默认皮肤在深色下的丑陋 */
final class Ui {

    private Ui() {
    }

    /** 圆角按钮：选中态高亮，可当 chip 也可当普通按钮 */
    static class Flat extends JButton {
        boolean selected;
        boolean hover;
        int padH = 12, padV = 6;
        Color accent = Theme.ACCENT;

        Flat(String text, boolean selected) {
            super(text);
            this.selected = selected;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(selected ? Color.WHITE : Theme.TEXT);
            setFont(Theme.ui(12));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        public void setSelected(boolean b) {
            if (selected == b) return;
            selected = b;
            setForeground(b ? Color.WHITE : Theme.TEXT);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight(), r = 14;
            if (selected) {
                g.setColor(Theme.SELBG);
                g.fillRoundRect(0, 0, w - 1, h - 1, r, r);
                g.setColor(accent);
                g.drawRoundRect(0, 0, w - 1, h - 1, r, r);
            } else {
                g.setColor(hover ? Theme.CARD.brighter() : Theme.CARD);
                g.fillRoundRect(0, 0, w - 1, h - 1, r, r);
                g.setColor(Theme.STROKE);
                g.drawRoundRect(0, 0, w - 1, h - 1, r, r);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** 点一下切到下一个选项（右键上一个），比下拉框更适合深色皮肤 */
    static class Cycle extends JButton {
        private final String[] names;
        private final String[] values;
        private final Consumer<String> onChange;
        private int idx;
        private boolean hover;

        Cycle(String[] names, String[] values, String cur, Consumer<String> onChange) {
            this.names = names;
            this.values = values;
            this.onChange = onChange;
            for (int i = 0; i < values.length; i++) if (values[i].equals(cur)) idx = i;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setHorizontalAlignment(SwingConstants.LEFT);
            setFont(Theme.ui(12));
            setForeground(Theme.TEXT);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setText(names[idx]);
            setPreferredSize(new Dimension(140, 26));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    if (SwingUtilities.isRightMouseButton(e)) {
                        idx = (idx + values.length - 1) % values.length;
                    } else {
                        idx = (idx + 1) % values.length;
                    }
                    setText(names[idx]);
            setPreferredSize(new Dimension(140, 26));
                    repaint();
                    onChange.accept(values[idx]);
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(hover ? Theme.CARD.brighter() : Theme.CARD);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(Theme.STROKE);
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(Theme.DIM);
            int x = getWidth() - 16, y = getHeight() / 2;
            g.drawLine(x - 4, y - 2, x, y + 2);
            g.drawLine(x, y + 2, x + 4, y - 2);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** 显示一块颜色，点了弹色板 */
    static class Swatch extends JButton {
        private Color color;
        private boolean hover;
        private Consumer<Color> onChange;

        Swatch(Color c) {
            this.color = c;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(52, 26));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    pickColor(Swatch.this, color, c -> {
                        color = c;
                        repaint();
                        if (onChange != null) onChange.accept(c);
                    });
                }
            });
        }

        void setOnChange(Consumer<Color> c) {
            onChange = c;
        }

        void setColor(Color c) {
            color = c;
            repaint();
        }

        Color getColor() {
            return color;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isEnabled() ? color : color.darker());
            g.fillRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
            g.setColor(hover ? Theme.ACCENT : Theme.STROKE);
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
            g.dispose();
        }
    }

    /** 参数行：左边名字，右边控件 */
    static JPanel row(String name, JComponent c) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        JLabel l = new JLabel(name);
        l.setForeground(Theme.DIM);
        l.setFont(Theme.ui(12));
        l.setPreferredSize(new Dimension(46, 24));
        p.add(l, BorderLayout.WEST);
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrap.setOpaque(false);
        wrap.add(c);
        p.add(wrap, BorderLayout.CENTER);
        return p;
    }

    static JLabel section(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.TEXT);
        l.setFont(Theme.bold(13));
        l.setHorizontalAlignment(SwingConstants.LEFT);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(BorderFactory.createEmptyBorder(12, 0, 4, 0));
        l.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        return l;
    }

    static JLabel hint(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.DIM);
        l.setFont(Theme.ui(11));
        l.setHorizontalAlignment(SwingConstants.LEFT);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        return l;
    }

    /** 36 色网格 + 自由调色 */
    static void pickColor(Component owner, Color init, Consumer<Color> after) {
        JPanel grid = new JPanel(new GridLayout(6, 6, 4, 4));
        grid.setBackground(Theme.PANEL);
        final JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(owner),
                "选颜色", Dialog.ModalityType.APPLICATION_MODAL);
        for (int c : com.flint.skinmaker.Recipe.PALETTE) {
            final Color col = new Color(c, true);
            JButton b = new JButton();
            b.setBackground(col);
            b.setOpaque(true);
            b.setBorderPainted(false);
            b.setPreferredSize(new Dimension(34, 34));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> {
                dlg.dispose();
                after.accept(col);
            });
            grid.add(b);
        }

        JButton free = new Flat("自由调色", false);
        free.addActionListener(e -> {
            Color c = JColorChooser.showDialog(dlg, "自由调色", init);
            if (c != null) {
                dlg.dispose();
                after.accept(c);
            }
        });

        JPanel box = new JPanel(new BorderLayout(0, 10));
        box.setBackground(Theme.PANEL);
        box.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        box.add(grid, BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        JLabel cur = new JLabel("当前  #" + hex(init));
        cur.setForeground(Theme.DIM);
        cur.setFont(Theme.ui(11));
        south.add(cur, BorderLayout.WEST);
        south.add(free, BorderLayout.EAST);
        box.add(south, BorderLayout.SOUTH);
        dlg.setContentPane(box);
        dlg.pack();
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }

    static String hex(Color c) {
        return String.format("%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    static JPanel card(LayoutManager lm) {
        JPanel p = new JPanel(lm);
        p.setBackground(Theme.PANEL);
        return p;
    }
}
