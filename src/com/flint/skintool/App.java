package com.flint.skintool;

import com.flint.skinmaker.Bedrock;
import com.flint.skinmaker.FreshEyes;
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
    private boolean keepArt;
    private boolean dirty;
    /** 皮肤里有手绘或外部导入的像素，重新生成 / 随机会整个覆盖，动手前先问一句 */
    private boolean handDirty;

    private SkinCanvas canvas;
    private JPanel paramBox;
    private JPanel paramsWrap;
    private JPanel rail;
    private Ui.Flat paramsToggle;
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
        handDirty = locked;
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
        // 主路径是画板：开软件直接进像素编辑，参数面板收在右边
        SwingUtilities.invokeLater(this::openEditor);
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
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.STROKE));
        sp.setBackground(Theme.PANEL);

        paramsWrap = new JPanel(new BorderLayout());
        paramsWrap.setBackground(Theme.PANEL);
        paramsWrap.add(sp, BorderLayout.CENTER);
        paramsWrap.setVisible(false);

        rail = new JPanel(new BorderLayout());
        rail.setBackground(Theme.BG);
        paramsToggle = new Ui.Flat("参数 ▸", false);
        paramsToggle.setToolTipText("展开或收起起稿参数；画板和修改才是主要工作区");
        paramsToggle.addActionListener(e -> toggleParams());
        rail.add(paramsToggle, BorderLayout.NORTH);
        rail.add(paramsWrap, BorderLayout.CENTER);
        rail.setPreferredSize(new Dimension(74, 0));
        root.add(rail, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Theme.BG);
        bottom.setBorder(new EmptyBorder(6, 12, 8, 12));

        JPanel btns = new JPanel(new GridLayout(1, 4, 6, 0));
        btns.setOpaque(false);

        bRegen = null;
        Ui.Flat bEdit = new Ui.Flat("像素编辑", true);
        bEdit.addActionListener(e -> openEditor());
        Ui.Flat bSave = new Ui.Flat("导出 PNG", false);
        bSave.addActionListener(e -> exportPng(false));
        Ui.Flat bBed = new Ui.Flat("基岩版", false);
        bBed.addActionListener(e -> exportPng(true));
        bBed.setToolTipText("国际版基岩：左侧贴图方向翻正、第一层补实，导入时按图里的体型选");
        Ui.Flat bLoad = new Ui.Flat("导入皮肤", false);
        bLoad.addActionListener(e -> importPng());
        btns.add(bEdit);
        btns.add(bSave);
        btns.add(bBed);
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

        paramBox.add(Ui.section("起稿"));
        JPanel genRow = new JPanel(new GridLayout(1, 2, 8, 0));
        genRow.setOpaque(false);
        genRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        genRow.setAlignmentX(0f);
        bRegen = new Ui.Flat(locked ? "重新生成（已锁）" : "重新生成", locked);
        bRegen.addActionListener(e -> {
            if (!confirmOverwrite("重新生成")) return;
            rebuild();
            setStatus("已按当前参数重新生成");
        });
        Ui.Flat bRand = new Ui.Flat("随机", false);
        bRand.addActionListener(e -> {
            if (!confirmOverwrite("随机一套")) return;
            randomize();
        });
        genRow.add(bRegen);
        genRow.add(bRand);
        paramBox.add(genRow);
        paramBox.add(Ui.hint("<html>生成只是起点。参数决定大形，具体像素进「像素编辑」改。</html>"));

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
        String[] freshN = {"不用", "1×1", "1×2", "1×3", "2×1", "2×2", "2×3"};
        String[] freshV = {"0", "1", "2", "3", "4", "5", "6"};
        paramBox.add(Ui.row("Fresh眼", cycle(freshN, freshV, String.valueOf(recipe.eyeFresh), v -> {
            recipe.eyeFresh = Integer.parseInt(v);
            onChange();
        })));
        String[] posN = FreshEyes.POS_NAMES;
        String[] posV = {"0", "1", "2", "3"};
        paramBox.add(Ui.row("眼位", cycle(posN, posV, String.valueOf(recipe.eyeFreshPos), v -> {
            recipe.eyeFreshPos = Integer.parseInt(v);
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
                if (!confirmOverwrite("套用预设")) return;
                recipe.applyPreset(idx);
                keepArt = true;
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
            setStatus("参数变了但画面没变 · 在右侧「参数」里点「重新生成」");
        } else {
            rebuild();
        }
    }

    private void rebuild() {
        if (!keepArt) recipe.handPreset = -1;
        keepArt = false;
        skin = SkinGen.build(recipe);
        locked = false;
        dirty = false;
        handDirty = false;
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
                status.setText("画面已锁住参数 · 到右侧「参数」里点「重新生成」才按参数重做");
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
        recipe.randomize(new Random());
        rebuild();
        setStatus("换了一套随机的");
    }

    /** 皮肤里有手绘或导入的像素时，覆盖前问一句 */
    private boolean confirmOverwrite(String what) {
        if (!handDirty) return true;
        int r = JOptionPane.showConfirmDialog(this,
                "当前皮肤里有手绘或导入的像素，" + what + "会把它们整个覆盖。\n确定要" + what + "吗？",
                what, JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.OK_OPTION) {
            setStatus("已取消 · 手绘内容没动");
            return false;
        }
        return true;
    }

    private void toggleParams() {
        boolean open = paramsWrap.isVisible();
        paramsWrap.setVisible(!open);
        paramsToggle.setSelected(!open);
        paramsToggle.setText(open ? "参数 ▸" : "◂ 参数");
        rail.setPreferredSize(new Dimension(open ? 74 : 332, 0));
        revalidate();
        repaint();
        setStatus(open ? "参数已收起 · 画板才是主战场" : "参数面板已展开 · 改完记得收起来");
    }

    private void openEditor() {
        int[] before = skin.clone();
        PixelDialog d = new PixelDialog(this, skin, recipe.model);
        d.setVisible(true);
        if (d.ok) {
            skin = d.getPixels();
            if (!java.util.Arrays.equals(before, skin)) handDirty = true;
            String m = d.getModel();
            if (m != null && !m.equals(recipe.model) && !locked) recipe.model = m;
            canvas.setModel(m);
            locked = true;
            dirty = false;
            canvas.setSkin(skin, m);
            rebuildParams();
            updateState();
            saveState();
            setStatus(handDirty ? "手绘已保存 · 参数已锁定，重新生成会覆盖，动手前会问你" : "已保存改动 · 参数已锁定");
        }
    }

    /** 导出 64×64 PNG；bedrock 为 true 时走基岩版转换 */
    private void exportPng(boolean bedrock) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(bedrock ? "导出基岩版 64×64 皮肤" : "导出 64×64 皮肤");
        fc.setSelectedFile(new File(bedrock ? "skin_bedrock.png" : "skin.png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".png"))
            f = new File(f.getParentFile(), f.getName() + ".png");
        boolean slim = "alex".equals(recipe.model);
        try {
            int[] out = bedrock ? Bedrock.opaque(Bedrock.convert(skin, slim)) : skin;
            BufferedImage img = new BufferedImage(64, 64,
                    bedrock ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, 64, 64, out, 0, 64);
            ImageIO.write(img, "png", f);
            setStatus(bedrock
                    ? "已导出基岩版：" + f.getName() + " · 导入时选" + (slim ? "纤细" : "粗壮") + "体型"
                    : "已导出：" + f.getName());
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
            handDirty = true;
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
            p.setProperty("eyeFresh", String.valueOf(recipe.eyeFresh));
            p.setProperty("eyeFreshPos", String.valueOf(recipe.eyeFreshPos));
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
            recipe.eyeFresh = Integer.parseInt(p.getProperty("eyeFresh", "0"));
            recipe.eyeFreshPos = Integer.parseInt(p.getProperty("eyeFreshPos", "0"));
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
