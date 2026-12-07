package com.flint.skintool;

import com.flint.skinmaker.Recipe;
import com.flint.skinmaker.ImageRecipe;
import com.flint.skinmaker.SkinGen;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import java.util.Properties;
import java.util.Random;

/** 主窗口：3D 预览 + 参数生成 + 导出/导入 + 像素编辑入口 */
public class App extends JFrame {

    private Recipe recipe;
    private int[] skin;
    private boolean locked;
    private boolean dirty;

    private SkinCanvas canvas;
    private JPanel paramBox;
    private JLabel status;
    private Ui.Flat bRegen;

    public App() {
        super("MQmc皮肤制作器");
        Theme.applyGlobal();
        recipe = Recipe.defaultRecipe();
        loadState();
        if (skin == null) {
            skin = SkinGen.build(recipe);
            locked = false;
        }
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                saveState();
                dispose();
                System.exit(0);
            }
        });
        setContentPane(buildUi());
        setSize(1080, 760);
        setMinimumSize(new Dimension(860, 620));
        setLocationRelativeTo(null);
        refreshAll();
    }

    // ---------------------------------------------------------------- 布局

    private JComponent buildUi() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);

        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(Theme.BG);
        head.setBorder(new EmptyBorder(10, 14, 6, 14));
        JLabel title = new JLabel("MQmc皮肤制作器");
        title.setForeground(Theme.TEXT);
        title.setFont(Theme.bold(19));
        head.add(title, BorderLayout.WEST);
        JPanel headRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        headRight.setOpaque(false);
        JLabel sub = new JLabel("拖动旋转 · 滚轮缩放 · 双击回正");
        sub.setForeground(Theme.DIM);
        sub.setFont(Theme.ui(11));
        headRight.add(sub);
        Ui.Flat bTut = new Ui.Flat("教程", false);
        bTut.addActionListener(e -> new Tutorial(App.this).setVisible(true));
        headRight.add(bTut);
        head.add(headRight, BorderLayout.EAST);
        root.add(head, BorderLayout.NORTH);

        canvas = new SkinCanvas();
        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(Theme.BG);
        center.setBorder(new EmptyBorder(0, 10, 0, 6));
        center.add(canvas, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        paramBox = new JPanel();
        paramBox.setLayout(new BoxLayout(paramBox, BoxLayout.Y_AXIS));
        paramBox.setBackground(Theme.PANEL);
        paramBox.setBorder(new EmptyBorder(6, 14, 14, 14));

        JScrollPane sp = new JScrollPane(paramBox,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setPreferredSize(new Dimension(332, 0));
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.STROKE));
        sp.setBackground(Theme.PANEL);
        root.add(sp, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Theme.BG);
        bottom.setBorder(new EmptyBorder(6, 12, 8, 12));

        JPanel btns = new JPanel(new GridLayout(1, 6, 8, 0));
        btns.setOpaque(false);

        bRegen = new Ui.Flat("重新生成", true);
        bRegen.addActionListener(e -> {
            rebuild();
            setStatus("已按当前参数重新生成");
        });
        Ui.Flat bRand = new Ui.Flat("随机", false);
        bRand.addActionListener(e -> {
            if (locked) {
                setStatus("参数已锁定 · 先点「重新生成」回到参数模式");
                return;
            }
            randomize();
        });
        Ui.Flat bEdit = new Ui.Flat("像素编辑", false);
        bEdit.addActionListener(e -> openEditor());
        Ui.Flat bSave = new Ui.Flat("导出 PNG", false);
        bSave.addActionListener(e -> exportPng());
        Ui.Flat bLoad = new Ui.Flat("导入皮肤", false);
        bLoad.addActionListener(e -> importPng());
        Ui.Flat bImg = new Ui.Flat("图片生成", false);
        bImg.addActionListener(e -> imageGenerate());

        btns.add(bRegen);
        btns.add(bRand);
        btns.add(bEdit);
        btns.add(bImg);
        btns.add(bSave);
        btns.add(bLoad);
        bottom.add(btns, BorderLayout.CENTER);

        status = new JLabel("参数即改即生效");
        status.setForeground(Theme.DIM);
        status.setFont(Theme.ui(11));
        status.setBorder(new EmptyBorder(6, 2, 0, 0));
        bottom.add(status, BorderLayout.SOUTH);

        root.add(bottom, BorderLayout.SOUTH);
        return root;
    }

    // ---------------------------------------------------------------- 参数面板

    private void refreshAll() {
        canvas.setSkin(skin, recipe.model);
        rebuildParams();
        updateState();
    }

    private void rebuildParams() {
        paramBox.removeAll();

        paramBox.add(Ui.section("体型"));
        JPanel modelRow = new JPanel(new GridLayout(1, 2, 8, 0));
        modelRow.setOpaque(false);
        modelRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        modelRow.setAlignmentX(0f);
        Ui.Flat bc = new Ui.Flat("粗壮  4 格手", recipe.model.equals("steve"));
        Ui.Flat bs = new Ui.Flat("纤细  3 格手", recipe.model.equals("alex"));
        bc.addActionListener(e -> {
            if (locked) return;
            recipe.model = "steve";
            rebuild();
        });
        bs.addActionListener(e -> {
            if (locked) return;
            recipe.model = "alex";
            rebuild();
        });
        modelRow.add(bc);
        modelRow.add(bs);
        paramBox.add(modelRow);

        paramBox.add(Ui.section("外观"));
        paramBox.add(Ui.row("肤色", swatch(recipe.skinTone, c -> {
            recipe.skinTone = c.getRGB();
            onChange();
        })));

        String[] hairN = Recipe.HAIR_STYLES[0], hairV = Recipe.HAIR_STYLES[1];
        String[] eyeN = Recipe.EYE_STYLES[0], eyeV = Recipe.EYE_STYLES[1];
        String[] faceN = Recipe.FACE_EXTRAS[0], faceV = Recipe.FACE_EXTRAS[1];
        String[] topN = Recipe.TOP_STYLES[0], topV = Recipe.TOP_STYLES[1];
        String[] pantsN = Recipe.PANTS_STYLES[0], pantsV = Recipe.PANTS_STYLES[1];
        String[] shoeN = Recipe.SHOE_STYLES[0], shoeV = Recipe.SHOE_STYLES[1];
        String[] hatN = Recipe.HATS[0], hatV = Recipe.HATS[1];

        JPanel hairCy = cycle(hairN, hairV, recipe.hairStyle, v -> {
            recipe.hairStyle = v;
            onChange();
        });
        paramBox.add(Ui.row("发型", hairCy));
        paramBox.add(Ui.row("发色", swatch(recipe.hairColor, c -> {
            recipe.hairColor = c.getRGB();
            onChange();
        })));
        paramBox.add(Ui.row("眼睛", cycle(eyeN, eyeV, recipe.eyeStyle, v -> {
            recipe.eyeStyle = v;
            onChange();
        })));
        paramBox.add(Ui.row("眼色", swatch(recipe.eyeColor, c -> {
            recipe.eyeColor = c.getRGB();
            onChange();
        })));
        paramBox.add(Ui.row("脸饰", cycle(faceN, faceV, recipe.faceExtra, v -> {
            recipe.faceExtra = v;
            onChange();
        })));

        paramBox.add(Ui.section("衣着"));
        paramBox.add(Ui.row("上衣", cycle(topN, topV, recipe.topStyle, v -> {
            recipe.topStyle = v;
            onChange();
        })));
        paramBox.add(Ui.row("主色", swatch(recipe.topColor, c -> {
            recipe.topColor = c.getRGB();
            onChange();
        })));
        paramBox.add(Ui.row("点缀", swatch(recipe.accent, c -> {
            recipe.accent = c.getRGB();
            onChange();
        })));
        paramBox.add(Ui.row("裤子", cycle(pantsN, pantsV, recipe.pantsStyle, v -> {
            recipe.pantsStyle = v;
            onChange();
        })));
        paramBox.add(Ui.row("裤色", swatch(recipe.pantsColor, c -> {
            recipe.pantsColor = c.getRGB();
            onChange();
        })));
        paramBox.add(Ui.row("鞋子", cycle(shoeN, shoeV, recipe.shoeStyle, v -> {
            recipe.shoeStyle = v;
            onChange();
        })));
        paramBox.add(Ui.row("鞋色", swatch(recipe.shoeColor, c -> {
            recipe.shoeColor = c.getRGB();
            onChange();
        })));
        paramBox.add(Ui.row("帽子", cycle(hatN, hatV, recipe.hat, v -> {
            recipe.hat = v;
            onChange();
        })));
        paramBox.add(Ui.row("帽色", swatch(recipe.hatColor, c -> {
            recipe.hatColor = c.getRGB();
            onChange();
        })));

        JCheckBox outer = new JCheckBox("加第二层（外套/袖口/裤脚）", recipe.outer);
        outer.setOpaque(false);
        outer.setForeground(Theme.TEXT);
        outer.setFont(Theme.ui(12));
        outer.setFocusPainted(false);
        outer.addActionListener(e -> {
            if (locked) {
                outer.setSelected(recipe.outer);
                return;
            }
            recipe.outer = outer.isSelected();
            onChange();
        });
        JPanel oWrap = new JPanel(new BorderLayout());
        oWrap.setOpaque(false);
        oWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        oWrap.setAlignmentX(0f);
        oWrap.setBorder(new EmptyBorder(8, 0, 4, 0));
        oWrap.add(outer);
        paramBox.add(oWrap);

        paramBox.add(Ui.section("预设"));
        JPanel presets = new JPanel(new GridLayout(4, 2, 6, 6));
        presets.setOpaque(false);
        presets.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4 * 30 + 18));
        presets.setAlignmentX(0f);
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            String[] names = {"白蓝科技", "暗夜刺客", "森林游侠", "赛博粉",
                    "校园", "沙漠旅人", "侦探", "机甲驾驶员"};
            Ui.Flat b = new Ui.Flat(names[i], false);
            b.addActionListener(e -> {
                if (locked) {
                    setStatus("参数已锁定 · 先点「重新生成」回到参数模式");
                    return;
                }
                recipe.applyPreset(idx);
                rebuild();
            });
            presets.add(b);
        }
        paramBox.add(presets);

        paramBox.add(Box.createVerticalStrut(10));
        JPanel opts = new JPanel(new GridLayout(1, 2, 8, 0));
        opts.setOpaque(false);
        opts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        opts.setAlignmentX(0f);
        Ui.Flat bSaveCfg = new Ui.Flat("保存参数", false);
        bSaveCfg.addActionListener(e -> {
            saveState();
            setStatus("参数已保存到本地");
        });
        Ui.Flat bReset = new Ui.Flat("清空重来", false);
        bReset.addActionListener(e -> {
            int r = JOptionPane.showConfirmDialog(this,
                    "清空当前皮肤和参数，重新开始？", "清空重来",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r != JOptionPane.OK_OPTION) return;
            recipe = Recipe.defaultRecipe();
            locked = false;
            dirty = false;
            skin = SkinGen.build(recipe);
            saveState();
            refreshAll();
        });
        opts.add(bSaveCfg);
        opts.add(bReset);
        paramBox.add(opts);

        paramBox.add(Box.createVerticalStrut(6));
        paramBox.add(Ui.hint("<html>点参数即改即生效；导入的皮肤会锁住参数，<br>点「重新生成」才按参数重做。</html>"));

        setEnabledDeep(paramBox, !locked);
        paramBox.revalidate();
        paramBox.repaint();
    }

    private JComponent swatch(int rgb, java.util.function.Consumer<Color> after) {
        Ui.Swatch sw = new Ui.Swatch(new Color(rgb, true));
        sw.setOnChange(after);
        return sw;
    }

    private JPanel cycle(String[] names, String[] values, String cur,
                         java.util.function.Consumer<String> onChange) {
        Ui.Cycle c = new Ui.Cycle(names, values, cur, onChange);
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        p.setAlignmentX(0f);
        p.add(c);
        return p;
    }

    static void setEnabledDeep(Component c, boolean on) {
        c.setEnabled(on);
        if (c instanceof Container)
            for (Component k : ((Container) c).getComponents()) setEnabledDeep(k, on);
        if (c instanceof JComponent) ((JComponent) c).setEnabled(on);
    }

    // ---------------------------------------------------------------- 行为

    private void onChange() {
        if (locked) {
            dirty = true;
            setStatus("参数变了但画面没变 · 点「重新生成」按参数重做");
        } else {
            rebuild();
        }
    }

    private void rebuild() {
        skin = SkinGen.build(recipe);
        locked = false;
        dirty = false;
        canvas.setSkin(skin, recipe.model);
        rebuildParams();
        updateState();
        saveState();
    }

    private void updateState() {
        if (bRegen != null) {
            bRegen.setSelected(locked);
            bRegen.setText(locked ? "重新生成（已锁）" : "重新生成");
        }
        if (status != null) {
            if (locked) {
                status.setText("画面已锁住参数 · 点「重新生成」按参数重做");
                status.setForeground(Theme.GREEN);
            } else {
                status.setText(dirty ? "有改动还没生效" : "参数即改即生效");
                status.setForeground(Theme.DIM);
            }
        }
    }

    private void setStatus(String s) {
        status.setText(s);
        status.setForeground(Theme.GREEN);
    }

    private void randomize() {
        Random r = new Random();
        recipe.model = r.nextBoolean() ? "steve" : "alex";
        recipe.skinTone = Recipe.SKIN_TONES[r.nextInt(Recipe.SKIN_TONES.length)];
        String[] hair = {"buzz", "short", "bangs", "middle", "long", "ponytail", "mohawk", "curly"};
        recipe.hairStyle = hair[r.nextInt(hair.length)];
        recipe.hairColor = Recipe.HAIR_COLORS[r.nextInt(Recipe.HAIR_COLORS.length)];
        recipe.eyeStyle = Recipe.EYE_STYLES[1][r.nextInt(Recipe.EYE_STYLES[1].length)];
        recipe.eyeColor = Recipe.EYE_COLORS[r.nextInt(Recipe.EYE_COLORS.length)];
        recipe.faceExtra = r.nextInt(3) == 0
                ? Recipe.FACE_EXTRAS[1][1 + r.nextInt(Recipe.FACE_EXTRAS[1].length - 1)] : "none";
        recipe.topStyle = Recipe.TOP_STYLES[1][r.nextInt(Recipe.TOP_STYLES[1].length)];
        recipe.topColor = Recipe.PALETTE[r.nextInt(Recipe.PALETTE.length)];
        recipe.accent = Recipe.PALETTE[r.nextInt(Recipe.PALETTE.length)];
        recipe.pantsStyle = Recipe.PANTS_STYLES[1][r.nextInt(Recipe.PANTS_STYLES[1].length)];
        recipe.pantsColor = Recipe.PALETTE[r.nextInt(Recipe.PALETTE.length)];
        recipe.shoeStyle = Recipe.SHOE_STYLES[1][r.nextInt(Recipe.SHOE_STYLES[1].length)];
        recipe.shoeColor = Recipe.PALETTE[r.nextInt(Recipe.PALETTE.length)];
        recipe.hat = r.nextInt(3) == 0 ? "none" : Recipe.HATS[1][r.nextInt(Recipe.HATS[1].length)];
        recipe.hatColor = Recipe.PALETTE[r.nextInt(Recipe.PALETTE.length)];
        recipe.outer = r.nextBoolean();
        rebuild();
        setStatus("换了一套随机的");
    }

    private void openEditor() {
        PixelDialog d = new PixelDialog(this, skin, recipe.model);
        d.setVisible(true);
        if (d.ok) {
            skin = d.getPixels();
            String m = d.getModel();
            if (m != null && !m.equals(recipe.model) && !locked) recipe.model = m;
            canvas.setModel(m);
            locked = true;
            dirty = false;
            canvas.setSkin(skin, m);
            rebuildParams();
            updateState();
            saveState();
            setStatus("已保存改动 · 参数已锁定");
        }
    }

    /** 选一张图片，按它的纵向配色（发/脸/上衣/裤/鞋）生成一套皮肤 */
    private void imageGenerate() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("选一张图片，按它的配色生成皮肤");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            BufferedImage img = ImageIO.read(fc.getSelectedFile());
            if (img == null) {
                JOptionPane.showMessageDialog(this, "这张图读不出来");
                return;
            }
            int[] px = new int[img.getWidth() * img.getHeight()];
            img.getRGB(0, 0, img.getWidth(), img.getHeight(), px, 0, img.getWidth());
            int n = ImageRecipe.apply(recipe, px, img.getWidth(), img.getHeight());
            if (n < 2) {
                JOptionPane.showMessageDialog(this, "这张图取不到可用的颜色，换一张试试");
                return;
            }
            locked = false;
            dirty = false;
            skin = SkinGen.build(recipe);
            canvas.setSkin(skin, recipe.model);
            rebuildParams();
            updateState();
            saveState();
            setStatus("已按图片配色生成 · 取到 " + n + " 个颜色");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "读取失败：" + ex.getMessage());
        }
    }

    private void exportPng() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("导出 64×64 皮肤");
        fc.setSelectedFile(new File("skin.png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".png"))
            f = new File(f.getParentFile(), f.getName() + ".png");
        try {
            BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, 64, 64, skin, 0, 64);
            ImageIO.write(img, "png", f);
            setStatus("已导出：" + f.getName());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "导出失败：" + e.getMessage());
        }
    }

    private void importPng() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("选择 64×64 的皮肤图");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            BufferedImage img = ImageIO.read(fc.getSelectedFile());
            if (img == null) {
                JOptionPane.showMessageDialog(this, "这张图读不出来");
                return;
            }
            if (img.getWidth() != 64 || img.getHeight() != 64) {
                JOptionPane.showMessageDialog(this,
                        "需要 64×64 的皮肤图，这张是 " + img.getWidth() + "×" + img.getHeight());
                return;
            }
            int[] px = new int[4096];
            img.getRGB(0, 0, 64, 64, px, 0, 64);
            skin = px;
            String m = PixelDialog.detectModel(px);
            recipe.model = m;
            locked = true;
            dirty = false;
            canvas.setSkin(skin, m);
            rebuildParams();
            updateState();
            saveState();
            setStatus("已载入外部皮肤 · 参数已锁住（" + (m.equals("alex") ? "纤细" : "粗壮") + "体型）");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "导入失败：" + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- 存档

    private File stateFile() {
        String home = System.getenv("LOCALAPPDATA");
        File dir = home != null ? new File(home, "MQmcSkinMaker")
                : new File(System.getProperty("user.home"), ".mcskinmaker");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "state.dat");
    }

    private void saveState() {
        try {
            Properties p = new Properties();
            p.setProperty("model", recipe.model);
            p.setProperty("skinTone", Integer.toHexString(recipe.skinTone));
            p.setProperty("hairStyle", recipe.hairStyle);
            p.setProperty("hairColor", Integer.toHexString(recipe.hairColor));
            p.setProperty("eyeStyle", recipe.eyeStyle);
            p.setProperty("eyeColor", Integer.toHexString(recipe.eyeColor));
            p.setProperty("faceExtra", recipe.faceExtra);
            p.setProperty("topStyle", recipe.topStyle);
            p.setProperty("topColor", Integer.toHexString(recipe.topColor));
            p.setProperty("accent", Integer.toHexString(recipe.accent));
            p.setProperty("pantsStyle", recipe.pantsStyle);
            p.setProperty("pantsColor", Integer.toHexString(recipe.pantsColor));
            p.setProperty("shoeStyle", recipe.shoeStyle);
            p.setProperty("shoeColor", Integer.toHexString(recipe.shoeColor));
            p.setProperty("hat", recipe.hat);
            p.setProperty("hatColor", Integer.toHexString(recipe.hatColor));
            p.setProperty("outer", recipe.outer ? "1" : "0");
            p.setProperty("locked", locked ? "1" : "0");
            if (skin != null) {
                BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
                img.setRGB(0, 0, 64, 64, skin, 0, 64);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                ImageIO.write(img, "png", bo);
                p.setProperty("skin", Base64.getEncoder().encodeToString(bo.toByteArray()));
            }
            try (OutputStream o = new FileOutputStream(stateFile())) {
                p.store(o, "MC skin maker");
            }
        } catch (Exception ignored) {
        }
    }

    private void loadState() {
        File f = stateFile();
        if (!f.exists()) return;
        try (InputStream in = new FileInputStream(f)) {
            Properties p = new Properties();
            p.load(in);
            recipe.model = p.getProperty("model", recipe.model);
            recipe.skinTone = (int) Long.parseLong(p.getProperty("skinTone", "e0b189"), 16);
            recipe.hairStyle = p.getProperty("hairStyle", recipe.hairStyle);
            recipe.hairColor = (int) Long.parseLong(p.getProperty("hairColor", "2b2119"), 16);
            recipe.eyeStyle = p.getProperty("eyeStyle", recipe.eyeStyle);
            recipe.eyeColor = (int) Long.parseLong(p.getProperty("eyeColor", "3a63c8"), 16);
            recipe.faceExtra = p.getProperty("faceExtra", recipe.faceExtra);
            recipe.topStyle = p.getProperty("topStyle", recipe.topStyle);
            recipe.topColor = (int) Long.parseLong(p.getProperty("topColor", "e8eef7"), 16);
            recipe.accent = (int) Long.parseLong(p.getProperty("accent", "4a9eff"), 16);
            recipe.pantsStyle = p.getProperty("pantsStyle", recipe.pantsStyle);
            recipe.pantsColor = (int) Long.parseLong(p.getProperty("pantsColor", "232b3a"), 16);
            recipe.shoeStyle = p.getProperty("shoeStyle", recipe.shoeStyle);
            recipe.shoeColor = (int) Long.parseLong(p.getProperty("shoeColor", "14161c"), 16);
            recipe.hat = p.getProperty("hat", recipe.hat);
            recipe.hatColor = (int) Long.parseLong(p.getProperty("hatColor", "2b2119"), 16);
            recipe.outer = "1".equals(p.getProperty("outer", "1"));
            locked = "1".equals(p.getProperty("locked", "0"));
            String b64 = p.getProperty("skin");
            if (b64 != null) {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(
                        Base64.getDecoder().decode(b64)));
                if (img != null && img.getWidth() == 64 && img.getHeight() == 64) {
                    int[] px = new int[4096];
                    img.getRGB(0, 0, 64, 64, px, 0, 64);
                    skin = px;
                }
            }
        } catch (Exception ignored) {
        }
    }
}
