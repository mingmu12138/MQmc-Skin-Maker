package com.flint.skintool;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** 使用教程窗口：分节卡片，可滚动 */
public final class Tutorial extends JDialog {

    private static final String[][] SECTIONS = {
            {"1", "打开就是画板",
                    "画板是主页面：打开软件直接对着 64×64 的像素图，点一下上色、拖动画线。\n"
                    + "画一笔就算数，没有「完成 / 取消」那一步；顶栏「导入皮肤」可以把现成皮肤整张载进来改。\n"
                    + "参数是副页面：右侧一条「参数 ▸」，点它才展开起稿参数，改完再点一下收起。"},
            {"2", "起稿参数怎么用",
                    "「重新生成」按当前参数重画，「随机」把参数整体打乱找灵感，两都在参数面板最上面。\n"
                    + "皮肤里有手绘或导入的像素时，这两下都会先把整张图覆盖，点之前会问一句。\n"
                    + "8 套预设（白蓝科技、暗夜刺客、森林游侠、赛博粉、校园、沙漠旅人、侦探、机甲驾驶员）一键套用。\n"
                    + "「加第二层」开关控制外套、袖口、裤脚、肩甲这些外层要不要一起生成。"},
            {"3", "3D 预览的操作",
                    "画板底部「3D 预览」打开：鼠标拖动旋转，滚轮缩放，双击回正。\n"
                    + "默认镜头是游戏里的略俯视角度，看到的比例和进游戏一致。\n"
                    + "第二层按 0.45 向外扩，就是游戏里衣服厚边的厚度。"},
            {"4", "画板怎么画",
                    "工具：画笔、填充、橡皮、取色，可撤销重做。\n"
                    + "13 个区域：12 个 UV 部件常驻描边（蓝线第一层、橙线第二层），加一块「空闲格」；点下面部件名直接放大到那一块。\n"
                    + "「空闲格」是头部区域里不参与模型渲染的 8×8 空格（17 小块），Fresh Moves 这类资源包的动画眼睛就画在里面。点「空闲格」按钮会用紫框把它们标出来，直接在上面画即可。\n"
                    + "「镜像右侧」把右臂 / 右袖 / 右腿 / 右裤复制到左边并水平翻转，手绘只画一边就够，双手双脚自动对称。\n"
                    + "调色板下面一行是「最近」用过的颜色，点一下就换回去。\n"
                    + "不透明度五档：0 / 25 / 50 / 75 / 100%，半透明笔落在第二层才能出透明效果。"},
            {"5", "只改一块、叠加",
                    "画板上的范围锁定：全部 / 头 / 上身 / 手臂 / 腿。选中后只有该范围能落笔，其余区域压暗拦掉。\n"
                    + "「叠加」把另一张皮肤的一块盖上来：叠头 / 叠上衣 / 叠裤子 / 叠胳膊，并可选两层一起、只第一层、只第二层。\n"
                    + "只盖来源里有颜色的像素，它透明的地方保留你原来的画，所以那些只画了披肩或只画了外套的图可以直接叠。\n"
                    + "贴错了点「撤销」；选过范围时还能把那块直接脱掉。"},
            {"6", "导入与锁定",
                    "点「导入皮肤」（主窗底部或画板顶栏都有）选一张 64×64 PNG，整张载进画板接着改。\n"
                    + "导入后参数面板锁住，防止手一滑把画好的覆盖掉；真要重做就去参数里点「重新生成」。\n"
                    + "「清空重来」把皮肤和参数一起复位。"},
            {"7", "导出与放进游戏",
                    "画板下面的「导出 PNG（Java 版）」存 64×64 带 alpha 的图，给 Java 版用；画完当场就能导，不用切页面。\n"
                    + "Java 版服务器：改名成 正版用户名.png，放进服务器根目录。\n"
                    + "皮肤站：上传这张图，用同一个正版 ID 登录即可。\n"
                    + "「基岩版」另存一份给手机端和国际版：左臂、左腿、左袖、左裤四块贴图翻正（Java 会镜像、基岩不会），第一层透明像素补实，存成无 alpha 的图。\n"
                    + "基岩版导入：更衣室 → 经典皮肤 → 导入，按状态栏提示选粗壮或纤细，选错会出斜向破洞。"},
            {"8", "常见问题",
                    "只支持 64×64，导入 64×32 老皮肤会提示尺寸不符。\n"
                    + "半透明像素在旧版本客户端会显示成实色，这是游戏本身限制，导出不做强制二值化。\n"
                    + "手臂、脖子看着错位，先在体型里切「粗壮 / 纤细」对照，多半是选错体型。\n"
                    + "生成器不画披风（cape）。"}
    };

    public Tutorial(JFrame owner) {
        super(owner, "使用教程", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(new EmptyBorder(16, 18, 12, 18));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("使用教程");
        title.setForeground(Theme.TEXT);
        title.setFont(Theme.bold(18));
        head.add(title, BorderLayout.WEST);
        JLabel tag = new JLabel("桌面版");
        tag.setForeground(Theme.DIM);
        tag.setFont(Theme.ui(11));
        head.add(tag, BorderLayout.EAST);
        root.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBackground(Theme.BG);
        list.setBorder(new EmptyBorder(12, 0, 6, 0));
        for (String[] s : SECTIONS) list.add(card(s[0], s[1], s[2]));

        JScrollPane sp = new JScrollPane(list,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Theme.BG);
        sp.setBackground(Theme.BG);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        root.add(sp, BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        foot.setOpaque(false);
        foot.setBorder(new EmptyBorder(8, 0, 0, 0));
        JLabel lic = new JLabel("PolyForm Noncommercial 1.0.0 · 禁止商业使用");
        lic.setForeground(Theme.DIM);
        lic.setFont(Theme.ui(10));
        foot.add(lic);
        foot.add(Box.createHorizontalStrut(14));
        Ui.Flat close = new Ui.Flat("知道了", true);
        close.addActionListener(e -> dispose());
        foot.add(close);
        root.add(foot, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(740, 680);
        setLocationRelativeTo(owner);
    }

    private JComponent card(String no, String title, String body) {
        Rounded box = new Rounded();
        box.setLayout(new BorderLayout(0, 6));
        box.setBorder(new EmptyBorder(12, 15, 13, 15));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4000));

        JLabel t = new JLabel(no + " · " + title);
        t.setForeground(Theme.ACCENT);
        t.setFont(Theme.bold(14));
        box.add(t, BorderLayout.NORTH);

        JLabel txt = new JLabel(wrap(body, 640));
        txt.setForeground(Theme.TEXT);
        txt.setFont(Theme.ui(12));
        txt.setVerticalAlignment(SwingConstants.TOP);
        box.add(txt, BorderLayout.CENTER);

        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.setBorder(new EmptyBorder(0, 0, 10, 0));
        holder.add(box, BorderLayout.CENTER);
        holder.setAlignmentX(Component.LEFT_ALIGNMENT);
        holder.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4000));
        return holder;
    }

    /** 按像素宽度手工折行，JLabel 的 HTML 只会硬换，这里直接算好 */
    private static String wrap(String body, int maxPx) {
        FontMetrics fm = new JLabel().getFontMetrics(Theme.ui(12));
        StringBuilder out = new StringBuilder("<html><body>");
        for (String para : body.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (char c : para.toCharArray()) {
                if (fm.stringWidth(line.toString() + c) > maxPx) {
                    out.append(line).append("<br>");
                    line.setLength(0);
                }
                line.append(c);
            }
            out.append(line).append("<br>");
        }
        out.append("</body></html>");
        return out.toString();
    }

    private static final class Rounded extends JPanel {
        Rounded() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.CARD);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(Theme.STROKE);
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.dispose();
        }
    }
}
