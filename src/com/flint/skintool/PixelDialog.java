package com.flint.skintool;

import com.flint.skinmaker.Recipe;
import com.flint.skinmaker.Skin3D;
import com.flint.skinmaker.SkinGen;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** 像素编辑窗口：64×64 逐格画，可只改某一块，可把别人那块叠上来 */
class PixelDialog extends JDialog {

    static final int BRUSH = 0, FILL = 1, ERASER = 2, PICK = 3;
    static final int SCOPE_ALL = 0, SCOPE_HEAD = 1, SCOPE_BODY = 2, SCOPE_ARM = 3, SCOPE_LEG = 4;
    static final String[] SCOPE_NAMES = {"全部", "头", "上身", "手臂", "腿"};
    static final int[] ALPHA_STEPS = {0, 64, 128, 192, 255};
    static final int[] PART_IDS = {SkinGen.HEAD, SkinGen.HAT, SkinGen.BODY, SkinGen.JACKET,
            SkinGen.RARM, SkinGen.RARMO, SkinGen.LARM, SkinGen.LARMO,
            SkinGen.RLEG, SkinGen.RLEGO, SkinGen.LLEG, SkinGen.LLEGO};
    static final String[] PART_NAMES = {"头部", "帽/发外层", "上身", "外套外层",
            "右臂", "右袖外层", "左臂", "左袖外层", "右腿", "右裤外层", "左腿", "左裤外层", "空闲格"};
    /** 12 个部件之外、不进模型渲染的空闲格：资源包（Fresh Moves 等）把动画眼睛的像素放这里 */
    static int[][] EMPTY_BLOCKS = com.flint.skinmaker.EmptyGrid.BLOCKS;
    static final int PARTS = 13;
    static final int EMPTY_PART = 12;

    static final int[][] GROUPS = {{0, 1}, {2, 3, 4, 5, 6, 7}, {8, 9, 10, 11}, {4, 5, 6, 7}};
    static final String[] GROUP_NAMES = {"头", "上衣", "裤子", "胳膊"};
    static final String[] GROUP_NOTES = {"头部 ＋ 头发／帽子", "上衣 ＋ 外套 ＋ 两只袖子",
            "裤子 ＋ 裤脚外层", "光胳膊，不含袖子"};

    private int[] px;
    private final List<int[]> undo = new ArrayList<>();
    private final List<int[]> redo = new ArrayList<>();

    private int tool = BRUSH;
    private int color = 0xFF30281F;
    private int alpha = 255;
    private int scope = SCOPE_ALL;
    private int focus = -1;
    private String model;

    boolean ok;

    private PaintCanvas pc;
    private MiniCanvas mini;
    private JLabel info;
    private JLabel alphaVal;
    private JSlider alphaSlider;
    private JPanel partsBox;
    private Ui.Flat[] toolChips;
    private Ui.Flat[] scopeChips;
    private Ui.Swatch curColor;
    private Ui.Flat bodyBtn;

    /** 嵌在主窗口当主页面用，没有「返回 / 完成」，画一笔就算数 */
    private boolean embed;
    private JComponent panel;
    /** 每次落笔、换色、换身材、导入之后都通知外面一声 */
    Runnable onEdit;

    /** 最近用过的颜色，最多 12 个，新的排前面 */
    private final int[] recent = new int[12];
    private int recentN;
    private JPanel recentRow;

    private final int[][][] faces = new int[PARTS][][];

    PixelDialog(Frame owner, int[] skin, String model) {
        this(owner, skin, model, false);
    }

    /** embed = true 时画板直接嵌在主窗口里当场画，px 与调用方的 skin 是同一个数组 */
    PixelDialog(Frame owner, int[] skin, String model, boolean embed) {
        super(owner, "像素编辑", false);
        this.embed = embed;
        this.px = embed ? skin : skin.clone();
        this.model = model == null ? "steve" : model;
        for (int k = 0; k < PART_IDS.length; k++) faces[k] = facesOf(PART_IDS[k]);
        faces[EMPTY_PART] = EMPTY_BLOCKS;
        panel = build();
        if (!embed) {
            setContentPane(panel);
            setSize(1060, 880);
            setMinimumSize(new Dimension(900, 760));
            setLocationRelativeTo(owner);
            setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
            addWindowListener(new WindowAdapter() {
                public void windowClosing(WindowEvent e) {
                    ok = false;
                    dispose();
                }
            });
        }
    }

    JComponent content() {
        return panel;
    }

    /** 外面换了整张图（重新生成 / 导入），画板跟着换 */
    void reload(int[] src, String m) {
        System.arraycopy(src, 0, px, 0, 4096);
        model = m == null ? detectModel(px) : m;
        for (int k = 0; k < 12; k++) faces[k] = facesOf(PART_IDS[k]);
        if (bodyBtn != null)
            bodyBtn.setText("身材：" + ("alex".equals(model) ? "纤细" : "粗壮"));
        undo.clear();
        redo.clear();
        refreshEdit();
    }

    int[] getPixels() {
        return px;
    }

    String getModel() {
        return model;
    }

    int[][] facesOf(int part) {
        return "alex".equals(model) && isArm(part)
                ? SkinGen.facesSlim(part) : SkinGen.faces(part);
    }

    static boolean isArm(int part) {
        return part == SkinGen.RARM || part == SkinGen.LARM
                || part == SkinGen.RARMO || part == SkinGen.LARMO;
    }

    // ---------------------------------------------------------------- 布局

    private JComponent build() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Theme.BG);
        top.setBorder(new EmptyBorder(8, 12, 4, 12));
        JLabel title = new JLabel(embed ? "画板 · 64 × 64 · 画一笔就算数" : "像素编辑 · 64 × 64");
        title.setForeground(Theme.TEXT);
        title.setFont(Theme.bold(16));
        top.add(title, BorderLayout.WEST);
        JPanel tb = new JPanel(new GridLayout(1, embed ? 1 : 3, 8, 0));
        tb.setOpaque(false);
        Ui.Flat back = new Ui.Flat("返回（不保存）", false);
        back.addActionListener(e -> {
            ok = false;
            dispose();
        });
        Ui.Flat bLoad = new Ui.Flat("导入皮肤", false);
        bLoad.setToolTipText("把一张 64×64 的现成皮肤整张载进画板，直接接着改");
        bLoad.addActionListener(e -> loadSkinFile());
        Ui.Flat done = new Ui.Flat("完成", true);
        done.addActionListener(e -> {
            ok = true;
            dispose();
        });
        if (!embed) tb.add(back);
        tb.add(bLoad);
        if (!embed) tb.add(done);
        top.add(tb, BorderLayout.EAST);
        root.add(top, BorderLayout.NORTH);

        pc = new PaintCanvas();
        mini = new MiniCanvas();
        mini.setSkin(px, model);

        JLayeredPane stage = new JLayeredPane();
        stage.setLayout(null);
        stage.setBackground(Theme.BG);
        stage.setOpaque(true);
        stage.add(pc, JLayeredPane.DEFAULT_LAYER);
        JPanel miniWrap = new JPanel(new BorderLayout());
        miniWrap.setBackground(new Color(0x0B, 0x0E, 0x13));
        miniWrap.setBorder(BorderFactory.createLineBorder(Theme.STROKE));
        miniWrap.add(mini, BorderLayout.CENTER);
        stage.add(miniWrap, JLayeredPane.PALETTE_LAYER);

        stage.addComponentListener(new ComponentAdapter() {
            public void componentResized(ComponentEvent e) {
                int w = stage.getWidth(), h = stage.getHeight();
                pc.setBounds(0, 0, w, h);
                miniWrap.setBounds(w - 106, h - 142, 96, 128);
            }
        });
        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(Theme.BG);
        center.setBorder(new EmptyBorder(0, 10, 0, 10));
        center.add(stage, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        JPanel south = new JPanel();
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        south.setBackground(Theme.PANEL);
        south.setBorder(new EmptyBorder(6, 12, 8, 12));

        info = new JLabel("点一下上色，拖动画线 · 右键取色 · 蓝框第一层，橙框第二层");
        info.setForeground(Theme.DIM);
        info.setFont(Theme.ui(11));
        info.setAlignmentX(0f);
        south.add(info);

        JPanel tools = new JPanel(new GridLayout(1, 4, 6, 0));
        tools.setOpaque(false);
        tools.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        toolChips = new Ui.Flat[4];
        String[] tn = {"画笔", "填充", "橡皮", "取色"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            toolChips[i] = new Ui.Flat(tn[i], i == 0);
            toolChips[i].addActionListener(e -> selectTool(idx));
            tools.add(toolChips[i]);
        }
        JPanel tf = new JPanel(new BorderLayout(6, 0));
        tf.setOpaque(false);
        tf.add(tools, BorderLayout.WEST);
        Ui.Flat palette = new Ui.Flat("调色盘…", false);
        palette.setToolTipText("点开选任意颜色：36 色块，或进调色盘自己拖；选完的色会排进「最近」");
        palette.addActionListener(e -> Ui.pickColor(this, new Color(color, true), c -> useColor(c.getRGB())));
        JPanel paletteBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        paletteBox.setOpaque(false);
        paletteBox.add(palette);
        tf.add(paletteBox, BorderLayout.EAST);
        tf.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        tf.setBorder(new EmptyBorder(4, 0, 4, 0));
        south.add(tf);

        JPanel alphaRow = new JPanel(new BorderLayout(10, 0));
        alphaRow.setOpaque(false);
        alphaRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        alphaRow.setBorder(new EmptyBorder(2, 0, 4, 0));
        JLabel al = Ui.hint("不透明度");
        alphaSlider = new JSlider(0, 4, 4);
        alphaSlider.setOpaque(false);
        alphaSlider.setForeground(Theme.ACCENT);
        alphaVal = Ui.hint("100%");
        alphaVal.setPreferredSize(new Dimension(44, 18));
        alphaSlider.addChangeListener(e -> {
            int v = alphaSlider.getValue();
            alpha = ALPHA_STEPS[v];
            alphaVal.setText((alpha * 100 / 255) + "%");
            if (v == 0 && tool != ERASER) selectTool(ERASER);
            else if (v > 0 && tool == ERASER) selectTool(BRUSH);
        });
        alphaRow.add(al, BorderLayout.WEST);
        alphaRow.add(alphaSlider, BorderLayout.CENTER);
        alphaRow.add(alphaVal, BorderLayout.EAST);
        south.add(alphaRow);

        JPanel scopeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        scopeRow.setOpaque(false);
        scopeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        scopeChips = new Ui.Flat[SCOPE_NAMES.length];
        for (int k = 0; k < SCOPE_NAMES.length; k++) {
            final int idx = k;
            scopeChips[k] = new Ui.Flat(k == 0 ? "全部" : "只改" + SCOPE_NAMES[k], k == 0);
            scopeChips[k].addActionListener(e -> selectScope(idx));
            scopeRow.add(scopeChips[k]);
        }
        Ui.Flat clear = new Ui.Flat("脱掉这块", false);
        clear.addActionListener(e -> clearScope());
        scopeRow.add(clear);
        south.add(scopeRow);

        partsBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        partsBox.setOpaque(false);
        partsBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        south.add(partsBox);

        JPanel colors = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 2));
        colors.setOpaque(false);
        colors.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        for (int c : Recipe.PALETTE) {
            JButton b = new JButton();
            b.setBackground(new Color(c | 0xFF000000, true));
            b.setOpaque(true);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setPreferredSize(new Dimension(24, 24));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> useColor(c));
            colors.add(b);
        }
        south.add(colors);

        recentRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 2));
        recentRow.setOpaque(false);
        recentRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        south.add(recentRow);
        rebuildRecent();

        JPanel acts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        acts.setOpaque(false);
        acts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        Ui.Flat bUndo = new Ui.Flat("撤销", false);
        bUndo.addActionListener(e -> {
            if (undo.isEmpty()) return;
            redo.add(px.clone());
            System.arraycopy(undo.remove(undo.size() - 1), 0, px, 0, 4096);
            refreshEdit();
        });
        Ui.Flat bRedo = new Ui.Flat("重做", false);
        bRedo.addActionListener(e -> {
            if (redo.isEmpty()) return;
            undo.add(px.clone());
            System.arraycopy(redo.remove(redo.size() - 1), 0, px, 0, 4096);
            refreshEdit();
        });
        Ui.Flat bWear = new Ui.Flat("叠加", false);
        bWear.setToolTipText("把另一张皮肤的一块叠上来（换头／换上衣／换裤子／换胳膊），只盖有颜色的像素");
        bWear.addActionListener(e -> swapOutfit());
        Ui.Flat bMirror = new Ui.Flat("镜像右侧", false);
        bMirror.setToolTipText("把右臂 / 右袖 / 右腿 / 右裤复制到左边并水平翻转，双手双脚自动对称");
        bMirror.addActionListener(e -> mirrorSides());
        Ui.Flat b3d = new Ui.Flat("3D 预览", false);
        b3d.addActionListener(e -> open3d());
        Ui.Flat bBody = new Ui.Flat("身材：" + ("alex".equals(model) ? "纤细" : "粗壮"), false);
        bodyBtn = bBody;
        bBody.addActionListener(e -> {
            model = "alex".equals(model) ? "steve" : "alex";
            bBody.setText("身材：" + ("alex".equals(model) ? "纤细" : "粗壮"));
            for (int k = 0; k < 12; k++) faces[k] = facesOf(PART_IDS[k]);
            refreshEdit();
        });
        curColor = new Ui.Swatch(new Color(color, true));
        curColor.setPreferredSize(new Dimension(46, 24));
        curColor.setOnChange(c -> {
            color = c.getRGB() | 0xFF000000;
            pushRecent(color);
        });

        acts.add(bUndo);
        acts.add(bRedo);
        acts.add(bWear);
        acts.add(bMirror);
        acts.add(b3d);
        acts.add(bBody);
        acts.add(curColor);
        south.add(acts);

        root.add(south, BorderLayout.SOUTH);
        rebuildParts();
        return root;
    }

    private void rebuildParts() {
        partsBox.removeAll();
        int[] idxs = partsForScope(scope);
        for (int k : idxs) {
            final int id = k;
            Ui.Flat b = new Ui.Flat(PART_NAMES[k], k == focus);
            b.addActionListener(e -> {
                focus = id;
                rebuildParts();
                if (id == EMPTY_PART)
                    info.setText("空闲格：不参与模型渲染的格子，Fresh Moves 这类资源包的动画眼睛就放在这里");
                pc.repaint();
            });
            partsBox.add(b);
        }
        partsBox.revalidate();
        partsBox.repaint();
    }

    static int[] partsForScope(int scope) {
        switch (scope) {
            case SCOPE_HEAD:
                return new int[]{0, 1, EMPTY_PART};
            case SCOPE_BODY:
                return new int[]{2, 3};
            case SCOPE_ARM:
                return new int[]{4, 5, 6, 7};
            case SCOPE_LEG:
                return new int[]{8, 9, 10, 11};
            default:
                return new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, EMPTY_PART};
        }
    }

    static boolean inScope(int partIdx, int scope) {
        if (partIdx < 0) return scope == SCOPE_ALL;
        switch (scope) {
            case SCOPE_HEAD:
                return partIdx <= 1 || partIdx == EMPTY_PART;
            case SCOPE_BODY:
                return partIdx == 2 || partIdx == 3;
            case SCOPE_ARM:
                return partIdx >= 4 && partIdx <= 7;
            case SCOPE_LEG:
                return partIdx >= 8;
            default:
                return true;
        }
    }

    private void selectTool(int idx) {
        tool = idx;
        for (int i = 0; i < toolChips.length; i++)
            toolChips[i].setSelected(i == idx);
        if (idx == BRUSH && alpha == 0) {
            alpha = 255;
            alphaSlider.setValue(4);
        }
        pc.setCursor(idx == PICK ? new Cursor(Cursor.CROSSHAIR_CURSOR)
                : new Cursor(Cursor.CROSSHAIR_CURSOR));
    }

    private void selectScope(int idx) {
        scope = idx;
        focus = -1;
        for (int i = 0; i < scopeChips.length; i++)
            scopeChips[i].setSelected(i == idx);
        rebuildParts();
        pc.repaint();
        info.setText(idx == SCOPE_ALL
                ? "现在能改整张图 · 点一下上色，拖动画线"
                : "现在只改「" + SCOPE_NAMES[idx] + "」，其余区域锁住");
    }

    private void clearScope() {
        pushUndo();
        int[] idxs = partsForScope(scope);
        for (int k : idxs) {
            for (int[] r : faces[k])
                for (int y = r[1]; y < r[1] + r[3]; y++)
                    for (int x = r[0]; x < r[0] + r[2]; x++)
                        if (x >= 0 && x < 64 && y >= 0 && y < 64) px[y * 64 + x] = 0;
        }
        refreshEdit();
        info.setText("已清空「" + SCOPE_NAMES[scope] + "」，不想要就点撤销");
    }

    void refreshEdit() {
        mini.setSkin(px, model);
        pc.repaint();
        if (onEdit != null) onEdit.run();
    }

    void pushUndo() {
        undo.add(px.clone());
        if (undo.size() > 24) undo.remove(0);
        redo.clear();
    }

    // ---------------------------------------------------------------- 颜色与镜像

    /** 选中一个颜色：顺手记进「最近」，橡皮状态下切回画笔 */
    void useColor(int c) {
        color = c | 0xFF000000;
        if (curColor != null) curColor.setColor(new Color(color, true));
        pushRecent(color);
        if (tool == ERASER) selectTool(BRUSH);
    }

    void pushRecent(int c) {
        int at = -1;
        for (int i = 0; i < recentN; i++) if (recent[i] == c) { at = i; break; }
        if (at == 0) return;
        if (at > 0) {
            System.arraycopy(recent, 0, recent, 1, at);
            recent[0] = c;
        } else {
            int m = Math.min(recentN, 11);
            System.arraycopy(recent, 0, recent, 1, m);
            recent[0] = c;
            if (recentN < 12) recentN++;
        }
        rebuildRecent();
    }

    private void rebuildRecent() {
        if (recentRow == null) return;
        recentRow.removeAll();
        JLabel tag = Ui.hint("最近");
        recentRow.add(tag);
        for (int i = 0; i < recentN; i++) {
            final int c = recent[i];
            JButton b = new JButton();
            b.setBackground(new Color(c, true));
            b.setOpaque(true);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setPreferredSize(new Dimension(22, 22));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> useColor(c));
            recentRow.add(b);
        }
        if (recentN == 0) recentRow.add(Ui.hint("取过的颜色会排在这里 · 自选色走上面「调色盘…」"));
        recentRow.revalidate();
        recentRow.repaint();
    }

    /** 右臂右袖右腿右裤 复制到左边并水平翻转：手绘只画一边 */
    private void mirrorSides() {
        pushUndo();
        mirrorPair(4, 6);
        mirrorPair(5, 7);
        mirrorPair(8, 10);
        mirrorPair(9, 11);
        refreshEdit();
        info.setText("右侧已镜像到左侧 · 不想要就点撤销");
    }

    private void mirrorPair(int from, int to) {
        int[][] fs = faces[from], ft = faces[to];
        int n = Math.min(fs.length, ft.length);
        int[] src = px.clone();
        for (int i = 0; i < n; i++) {
            int[] a = fs[i], b = ft[i];
            int w = Math.min(a[2], b[2]), h = Math.min(a[3], b[3]);
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int sx = a[0] + w - 1 - x, sy = a[1] + y;
                    int dx = b[0] + x, dy = b[1] + y;
                    if (sx < 0 || sx > 63 || sy < 0 || sy > 63) continue;
                    if (dx < 0 || dx > 63 || dy < 0 || dy > 63) continue;
                    px[dy * 64 + dx] = src[sy * 64 + sx];
                }
        }
    }

    // ---------------------------------------------------------------- 换衣服

    /** 把一张现成皮肤整张载进画板，接着改，不用退出画板再去主窗导入 */
    private void loadSkinFile() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("选一张 64×64 的皮肤，整张载进画板");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        BufferedImage img;
        try {
            img = ImageIO.read(fc.getSelectedFile());
        } catch (Exception e) {
            img = null;
        }
        if (img == null) {
            JOptionPane.showMessageDialog(this, "这张图读不出来");
            return;
        }
        if (img.getWidth() != 64 || img.getHeight() != 64) {
            JOptionPane.showMessageDialog(this, "需要 64×64 的皮肤图，这张是 "
                    + img.getWidth() + "×" + img.getHeight());
            return;
        }
        int[] src = new int[4096];
        img.getRGB(0, 0, 64, 64, src, 0, 64);
        undo.clear();
        redo.clear();
        System.arraycopy(src, 0, px, 0, 4096);
        model = detectModel(px);
        for (int k = 0; k < 12; k++) faces[k] = facesOf(PART_IDS[k]);
        if (bodyBtn != null)
            bodyBtn.setText("身材：" + ("alex".equals(model) ? "纤细" : "粗壮"));
        refreshEdit();
        info.setText(embed ? "已载入外部皮肤 · 直接接着画"
                : "已载入外部皮肤 · 点「完成」才生效，点「返回（不保存）」还是原来那张");
    }

    private void swapOutfit() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("选一张 64×64 的皮肤当叠加来源");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        BufferedImage img;
        try {
            img = ImageIO.read(fc.getSelectedFile());
        } catch (Exception e) {
            img = null;
        }
        if (img == null) {
            JOptionPane.showMessageDialog(this, "这张图读不出来：支持 PNG / JPG / WEBP，"
                    + "要是从网盘存的图，先另存成 PNG 再试");
            return;
        }
        if (img.getWidth() != 64 || img.getHeight() != 64) {
            JOptionPane.showMessageDialog(this, "需要 64×64 的皮肤图，这张是 "
                    + img.getWidth() + "×" + img.getHeight());
            return;
        }
        int[] donor = new int[4096];
        img.getRGB(0, 0, 64, 64, donor, 0, 64);

        JPanel box = new JPanel(new BorderLayout(0, 10));
        box.setBackground(Theme.PANEL);
        box.setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel th = new JLabel(new ImageIcon(img.getScaledInstance(96, 96,
                Image.SCALE_FAST)));
        JPanel thWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        thWrap.setOpaque(false);
        thWrap.add(th);
        thWrap.add(new JLabel("   来源皮肤"));
        box.add(thWrap, BorderLayout.NORTH);

        JPanel mid = new JPanel();
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        mid.setOpaque(false);
        mid.add(Ui.hint("只盖来源里有颜色的像素，它透明的地方保留你原来的画"));
        mid.add(Box.createVerticalStrut(6));
        mid.add(Ui.hint("叠哪一块？"));
        ButtonGroup g1 = new ButtonGroup();
        JRadioButton[] rb = new JRadioButton[4];
        for (int i = 0; i < 4; i++) {
            rb[i] = new JRadioButton("叠" + GROUP_NAMES[i] + "  （" + GROUP_NOTES[i] + "）");
            rb[i].setOpaque(false);
            rb[i].setForeground(Theme.TEXT);
            rb[i].setFont(Theme.ui(12));
            rb[i].setFocusPainted(false);
            g1.add(rb[i]);
            mid.add(rb[i]);
        }
        rb[1].setSelected(true);

        mid.add(Box.createVerticalStrut(8));
        mid.add(Ui.hint("第一层还是第二层？"));
        ButtonGroup g2 = new ButtonGroup();
        JRadioButton[] lay = new JRadioButton[3];
        String[] layName = {"两层一起（推荐）", "只要第一层（贴身那层）", "只要第二层（外套／袖口）"};
        for (int i = 0; i < 3; i++) {
            lay[i] = new JRadioButton(layName[i]);
            lay[i].setOpaque(false);
            lay[i].setForeground(Theme.TEXT);
            lay[i].setFont(Theme.ui(12));
            lay[i].setFocusPainted(false);
            g2.add(lay[i]);
            mid.add(lay[i]);
        }
        lay[0].setSelected(true);
        box.add(mid, BorderLayout.CENTER);

        Object[] opts = {"叠上", "取消"};
        int r = JOptionPane.showOptionDialog(this, box, "叠加",
                JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (r != 0) return;

        int group = 0;
        for (int i = 0; i < 4; i++) if (rb[i].isSelected()) group = i;
        int layerMode = 0;
        for (int i = 0; i < 3; i++) if (lay[i].isSelected()) layerMode = i;

        // 先数一下来源在这些部位上有多少有颜色的格子，一处都没有就直接告诉你，不动你的图
        int willWrite = 0;
        for (int k : GROUPS[group]) {
            boolean over = (k % 2 == 1);
            if (layerMode == 1 && over) continue;
            if (layerMode == 2 && !over) continue;
            for (int[] rr : faces[k])
                for (int y = Math.max(0, rr[1]); y < Math.min(64, rr[1] + rr[3]); y++)
                    for (int x = Math.max(0, rr[0]); x < Math.min(64, rr[0] + rr[2]); x++)
                        if (((donor[y * 64 + x] >>> 24) & 255) != 0) willWrite++;
        }
        if (willWrite == 0) {
            info.setText("这块在来源里是空的 · 没动你的图");
            return;
        }

        pushUndo();
        int copied = 0;
        for (int k : GROUPS[group]) {
            boolean over = (k % 2 == 1);
            if (layerMode == 1 && over) continue;
            if (layerMode == 2 && !over) continue;
            int[][] f = faces[k];
            for (int[] rr : f) {
                for (int y = rr[1]; y < rr[1] + rr[3]; y++)
                    for (int x = rr[0]; x < rr[0] + rr[2]; x++)
                        if (x >= 0 && x < 64 && y >= 0 && y < 64) {
                            if (((donor[y * 64 + x] >>> 24) & 255) == 0) continue;
                            px[y * 64 + x] = donor[y * 64 + x];
                            copied++;
                        }
            }
        }
        refreshEdit();
        info.setText("已叠上：" + GROUP_NAMES[group]
                + (layerMode == 0 ? "（两层）" : layerMode == 1 ? "（第一层）" : "（第二层）")
                + " · " + copied + " 格 · 不想要就点撤销");
    }

    // ---------------------------------------------------------------- 3D

    private void open3d() {
        Window w = SwingUtilities.getWindowAncestor(pc);
        if (w == null) w = this;
        JDialog d = new JDialog(w, "3D 预览", Dialog.ModalityType.APPLICATION_MODAL);
        d.getContentPane().setBackground(Theme.BG);
        d.setLayout(new BorderLayout());
        SkinCanvas sc = new SkinCanvas();
        sc.setSkin(px, model);
        d.add(sc, BorderLayout.CENTER);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        bar.setBackground(Theme.PANEL);
        Ui.Flat coarse = new Ui.Flat("粗壮", "steve".equals(model));
        Ui.Flat slim = new Ui.Flat("纤细", "alex".equals(model));
        coarse.addActionListener(e -> {
            model = "steve";
            sc.setModel(model);
            coarse.setSelected(true);
            slim.setSelected(false);
            for (int k = 0; k < 12; k++) faces[k] = facesOf(PART_IDS[k]);
            refreshEdit();
        });
        slim.addActionListener(e -> {
            model = "alex";
            sc.setModel(model);
            coarse.setSelected(false);
            slim.setSelected(true);
            for (int k = 0; k < 12; k++) faces[k] = facesOf(PART_IDS[k]);
            refreshEdit();
        });
        JLabel tip = Ui.hint("拖动旋转 · 滚轮缩放 · 双击回正");
        bar.add(coarse);
        bar.add(slim);
        bar.add(tip);
        d.add(bar, BorderLayout.SOUTH);
        d.setSize(620, 760);
        d.setLocationRelativeTo(w);
        d.setVisible(true);
        mini.setSkin(px, model);
    }

    // ---------------------------------------------------------------- 检测

    static String detectModel(int[] px) {
        int[][] zones = {{54, 16}, {46, 48}, {54, 32}};
        for (int[] z : zones)
            for (int y = z[1]; y < z[1] + 16; y++)
                for (int x = z[0]; x < z[0] + 2; x++)
                    if (((px[y * 64 + x] >>> 24) & 255) != 0) return "steve";
        return "alex";
    }

    // ---------------------------------------------------------------- 画布

    class PaintCanvas extends JPanel {
        private int scale = 10, ox, oy;
        private float lastX = -1, lastY = -1;
        private boolean painting;

        PaintCanvas() {
            setBackground(Theme.BG);
            MouseAdapter a = new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    int ix = toIx(e.getX()), iy = toIy(e.getY());
                    if (ix < 0 || iy < 0) return;
                    if (SwingUtilities.isRightMouseButton(e) || tool == PICK) {
                        int c = px[iy * 64 + ix];
                        if (((c >>> 24) & 255) == 0) {
                            info.setText("这里是透明的");
                            return;
                        }
                        color = c | 0xFF000000;
                        useColor(color);
                        info.setText("取到颜色 #" + String.format("%06X", color & 0xFFFFFF));
                        return;
                    }
                    pushUndo();
                    painting = true;
                    lastX = ix;
                    lastY = iy;
                    apply(ix, iy);
                    pc.repaint();
                    mini.setSkin(px, model);
                }

                public void mouseDragged(MouseEvent e) {
                    if (!painting) return;
                    int ix = toIx(e.getX()), iy = toIy(e.getY());
                    if (ix < 0 || iy < 0) return;
                    if (tool == BRUSH || tool == ERASER) {
                        int x0 = (int) lastX, y0 = (int) lastY, x1 = ix, y1 = iy;
                        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
                        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
                        int err = dx - dy;
                        while (true) {
                            apply(x0, y0);
                            if (x0 == x1 && y0 == y1) break;
                            int e2 = 2 * err;
                            if (e2 > -dy) {
                                err -= dy;
                                x0 += sx;
                            }
                            if (e2 < dx) {
                                err += dx;
                                y0 += sy;
                            }
                        }
                    } else {
                        apply(ix, iy);
                    }
                    lastX = ix;
                    lastY = iy;
                    pc.repaint();
                    mini.setSkin(px, model);
                }

                public void mouseReleased(MouseEvent e) {
                    painting = false;
                }

                public void mouseMoved(MouseEvent e) {
                    int ix = toIx(e.getX()), iy = toIy(e.getY());
                    if (ix < 0 || iy < 0) {
                        info.setText(scope == SCOPE_ALL ? "点一下上色，拖动画线 · 右键取色"
                                : "只改「" + SCOPE_NAMES[scope] + "」");
                        return;
                    }
                    int k = partIndexAt(ix, iy);
                    String name = k < 0 ? "空白（透明）" : PART_NAMES[k] + " (" + ix + "," + iy + ")";
                    if (!inScope(k, scope))
                        name = "这块锁住了 · " + name;
                    else if (scope != SCOPE_ALL)
                        name = "只改" + SCOPE_NAMES[scope] + " · " + name;
                    info.setText(name);
                }
            };
            addMouseListener(a);
            addMouseMotionListener(a);
        }

        int toIx(int sx) {
            int ix = (sx - ox) / scale;
            if (ix < 0 || ix > 63) return -1;
            return ix;
        }

        int toIy(int sy) {
            int iy = (sy - oy) / scale;
            if (iy < 0 || iy > 63) return -1;
            return iy;
        }

        private void apply(int ix, int iy) {
            if (ix < 0 || ix > 63 || iy < 0 || iy > 63) return;
            int k = partIndexAt(ix, iy);
            if (!inScope(k, scope)) return;
            if (tool == ERASER) {
                px[iy * 64 + ix] = 0;
            } else if (tool == FILL) {
                flood(ix, iy);
            } else {
                px[iy * 64 + ix] = (alpha << 24) | (color & 0xFFFFFF);
            }
        }

        private void flood(int sx, int sy) {
            int target = px[sy * 64 + sx];
            int fill = (alpha << 24) | (color & 0xFFFFFF);
            if (target == fill) return;
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{sx, sy});
            boolean[] seen = new boolean[4096];
            seen[sy * 64 + sx] = true;
            while (!q.isEmpty()) {
                int[] p = q.poll();
                int x = p[0], y = p[1];
                if (px[y * 64 + x] != target) continue;
                if (!inScope(partIndexAt(x, y), scope)) continue;
                px[y * 64 + x] = fill;
                int[][] nb = {{x - 1, y}, {x + 1, y}, {x, y - 1}, {x, y + 1}};
                for (int[] n : nb) {
                    if (n[0] < 0 || n[0] > 63 || n[1] < 0 || n[1] > 63) continue;
                    int id = n[1] * 64 + n[0];
                    if (seen[id]) continue;
                    if (px[id] != target) continue;
                    seen[id] = true;
                    q.add(n);
                }
            }
        }

        int partIndexAt(int ix, int iy) {
            for (int k = 0; k < PARTS; k++)
                for (int[] f : faces[k])
                    if (ix >= f[0] && ix < f[0] + f[2] && iy >= f[1] && iy < f[1] + f[3])
                        return k;
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            int w = getWidth(), h = getHeight();
            scale = Math.max(4, Math.min((w - 16) / 64, (h - 16) / 64));
            ox = (w - scale * 64) / 2;
            oy = (h - scale * 64) / 2;

            for (int y = 0; y < 64; y++)
                for (int x = 0; x < 64; x++) {
                    int c = px[y * 64 + x];
                    if (((c >>> 24) & 255) == 0) {
                        g.setColor(((x + y) & 1) == 0
                                ? new Color(0x1A, 0x1F, 0x27) : new Color(0x14, 0x18, 0x1F));
                    } else {
                        g.setColor(new Color(c, true));
                    }
                    g.fillRect(ox + x * scale, oy + y * scale, scale, scale);
                }

            if (scope != SCOPE_ALL) {
                g.setColor(new Color(0x08, 0x0A, 0x0E, 0xC0));
                for (int k = 0; k < PARTS; k++) {
                    if (inScope(k, scope)) continue;
                    if (k == EMPTY_PART) {
                        for (int[] f : faces[k])
                            g.fillRect(ox + f[0] * scale, oy + f[1] * scale,
                                    f[2] * scale, f[3] * scale);
                        continue;
                    }
                    int[] b = bounds(k);
                    g.fillRect(ox + b[0] * scale, oy + b[1] * scale,
                            (b[2] - b[0]) * scale, (b[3] - b[1]) * scale);
                }
            }

            for (int k = 0; k < PARTS; k++) {
                boolean over = (k % 2) == 1;
                boolean sel = k == focus;
                g.setColor(new Color(over ? 0xE8 : 0x4A, over ? 0xA3 : 0x9E, over ? 0x3C : 0xFF,
                        sel ? 0xFF : 0x66));
                g.setStroke(new BasicStroke(sel ? 2f : 1f));
                if (k == EMPTY_PART) {
                    if (!sel) continue;   // 空闲格只在聚焦时画框，平时不干扰
                    g.setColor(new Color(0xC7, 0x6B, 0xFF, 0xFF));
                    for (int[] f : faces[k])
                        g.drawRect(ox + f[0] * scale, oy + f[1] * scale,
                                f[2] * scale, f[3] * scale);
                    g.setColor(new Color(0xC7, 0x6B, 0xFF, 0x30));
                    for (int[] f : faces[k])
                        g.fillRect(ox + f[0] * scale, oy + f[1] * scale,
                                f[2] * scale, f[3] * scale);
                    continue;
                }
                int[] b = bounds(k);
                g.drawRect(ox + b[0] * scale, oy + b[1] * scale,
                        (b[2] - b[0]) * scale, (b[3] - b[1]) * scale);
                if (sel) {
                    g.setColor(new Color(over ? 0xE8 : 0x4A, over ? 0xA3 : 0x9E, over ? 0x3C : 0xFF,
                            0x22));
                    g.fillRect(ox + b[0] * scale, oy + b[1] * scale,
                            (b[2] - b[0]) * scale, (b[3] - b[1]) * scale);
                }
            }
        }

        int[] bounds(int k) {
            int x0 = 64, y0 = 64, x1 = 0, y1 = 0;
            for (int[] f : faces[k]) {
                x0 = Math.min(x0, f[0]);
                y0 = Math.min(y0, f[1]);
                x1 = Math.max(x1, f[0] + f[2]);
                y1 = Math.max(y1, f[1] + f[3]);
            }
            return new int[]{x0, y0, x1, y1};
        }
    }
}
