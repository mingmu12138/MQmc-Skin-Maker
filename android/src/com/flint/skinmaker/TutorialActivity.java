package com.flint.skinmaker;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 使用教程：分节卡片，全部代码生成，不额外占资源文件 */
public class TutorialActivity extends Activity {

    static final int C_BG = 0xFF0F1319;
    static final int C_TEXT = 0xFFD6DCE4;
    static final int C_DIM = 0xFF8A939E;
    static final int C_ACCENT = 0xFF4A9EFF;
    static final int C_CARD = 0xFF1B2029;
    static final int C_STROKE = 0xFF2B3038;

    private static final String[][] SECTIONS = {
            {"1", "打开就是画板",
                    "画板是主页面：进来直接是一张 64×64 的像素图，点一下上色、拖动画线。\n"
                    + "「导入」把现成的皮肤整张载进来接着改；「导出」「基岩版」在底部，画完当场存相册。\n"
                    + "参数是副页面：右上角「参数」，改体型、发型、上衣这些，改完回画板接着画。"},
            {"2", "参数副页面怎么用",
                    "每改一项立刻重画。8 套预设（白蓝科技、暗夜刺客、森林游侠、赛博粉、校园、沙漠旅人、侦探、机甲驾驶员）一键套用。\n"
                    + "「随机」把参数整体打乱，用来找灵感；不满意就再点一次。\n"
                    + "「加第二层」开关控制外套、袖口、裤脚、肩甲这些外层要不要一起生成。\n"
                    + "改完点「回到画板」或直接按返回，新画面就带回画板。"},
            {"3", "3D 预览的手势",
                    "单指拖动旋转，双指捏合缩放。\n"
                    + "默认镜头是游戏里的略俯视角度，看到的比例和进游戏一致。\n"
                    + "第二层按 0.45 向外扩，就是游戏里衣服厚边的厚度。"},
            {"4", "画板怎么画",
                    "工具：画笔、填充、橡皮、取色，可撤销重做；「镜像右侧」画一只手就能对称。\n"
                    + "双指缩放平移，画面右下角嵌着全身缩略预览，落一笔就刷新。\n"
                    + "12 个 UV 区域常驻描边：蓝线是第一层，橙线是第二层；点下面部件名直接放大到那一块。\n"
                    + "不透明度五档：0 / 25 / 50 / 75 / 100%，半透明笔落在第二层才能出透明效果。"},
            {"5", "只改一块，不动全身",
                    "画板上方一行「只改」：全部 / 头 / 上身 / 手臂 / 腿。\n"
                    + "选中后只有该范围能落笔，其余区域压暗锁住，下面的部件按钮也只剩这一块的。\n"
                    + "切回「全部」恢复 12 个部件、全图解锁。"},
            {"6", "换衣服",
                    "画板底部「换衣服」→ 相册选另一张 64×64 皮肤 → 弹窗四个大按钮：换头 / 换上衣 / 换裤子 / 换胳膊。\n"
                    + "下面三个层级开关：两层一起（默认）、只第一层、只第二层。\n"
                    + "选过「只改」范围时，底部会多一个「脱掉」，把那块清空。贴错了点「撤销」。"},
            {"7", "导入、导出与锁定",
                    "「导出」把 64×64 PNG 存进相册 Pictures/MCSkin/，可直接传皮肤站或放进服务器目录。\n"
                    + "「基岩版」另存一份给手机端和国际版：左侧四肢贴图翻正、第一层补实，导入时按提示选粗壮或纤细。\n"
                    + "「导入」选一张现有皮肤整张载进画板，接着改；参数面板不会自动覆盖手绘内容。\n"
                    + "想按参数重做，去「参数」页点顶部「重新生成」，它按当前参数重做并解锁。"},
            {"8", "放进游戏",
                    "Java 版服务器：把图改名成 正版用户名.png，放进服务器根目录。\n"
                    + "皮肤站：上传这张 64×64 PNG，用同一个正版 ID 登录即可。\n"
                    + "单机或整合包：把图放进 .minecraft 对应皮肤目录，或用皮肤站下载的皮肤。"},
            {"9", "常见问题",
                    "只支持 64×64，导入 64×32 老皮肤会提示尺寸不符。\n"
                    + "半透明像素在旧版本客户端会显示成实色，这是游戏本身限制，导出不做强制二值化。\n"
                    + "手臂、脖子看着错位，先在顶部切「粗壮 / 纤细」对照，多半是体型选错。\n"
                    + "生成器不画披风（cape）。"}
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        root.setPadding(dp(12), dp(6), dp(12), dp(8));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = new TextView(this);
        back.setText("‹ 返回");
        back.setTextSize(12);
        back.setTextColor(C_DIM);
        back.setPadding(dp(2), dp(6), dp(10), dp(6));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        head.addView(back);

        TextView title = new TextView(this);
        title.setText("使用教程");
        title.setTextSize(18);
        title.setTextColor(C_TEXT);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tag = new TextView(this);
        tag.setText("手机版");
        tag.setTextSize(10);
        tag.setTextColor(C_DIM);
        head.addView(tag);

        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(4), 0, dp(8));

        for (String[] s : SECTIONS) list.addView(card(s[0], s[1], s[2]));

        TextView foot = new TextView(this);
        foot.setText("作者：布鲁托是小馋猫　·　许可证：PolyForm Noncommercial 1.0.0，禁止商业使用");
        foot.setTextSize(10);
        foot.setTextColor(C_DIM);
        foot.setPadding(dp(4), dp(10), dp(4), dp(16));
        list.addView(foot);

        sv.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View card(String no, String title, String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_CARD);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), C_STROKE);
        box.setBackground(bg);
        box.setPadding(dp(12), dp(11), dp(12), dp(12));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.HORIZONTAL);
        t.setGravity(Gravity.CENTER_VERTICAL);

        TextView num = new TextView(this);
        num.setText(no);
        num.setTextSize(11);
        num.setTextColor(0xFFFFFFFF);
        num.setGravity(Gravity.CENTER);
        GradientDrawable nb = new GradientDrawable();
        nb.setColor(C_ACCENT);
        nb.setCornerRadius(dp(9));
        num.setBackground(nb);
        num.setPadding(0, dp(2), 0, dp(2));
        t.addView(num, new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView name = new TextView(this);
        name.setText(title);
        name.setTextSize(14);
        name.setTextColor(0xFFEAF2FF);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setPadding(dp(8), 0, 0, 0);
        t.addView(name);
        box.addView(t);

        TextView txt = new TextView(this);
        txt.setText(body);
        txt.setTextSize(12);
        txt.setTextColor(C_TEXT);
        txt.setLineSpacing(dp(3), 1.0f);
        txt.setPadding(0, dp(7), 0, 0);
        box.addView(txt);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        box.setLayoutParams(lp);
        return box;
    }
}
