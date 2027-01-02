package com.flint.skinmaker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 全屏像素画板：改完点「完成」把 64×64 像素带回主页。 */
public class EditorActivity extends Activity {

    static final int C_BG = 0xFF0F1319;
    static final int C_TEXT = 0xFFD6DCE4;
    static final int C_DIM = 0xFF8A939E;
    static final int C_ACCENT = 0xFF4A9EFF;
    static final int REQ_SRC = 21;
    /** 整张导入一张现成皮肤 */
    static final int REQ_IMPORT = 22;
    /** 参数副页面 */
    static final int REQ_PARAM = 23;
    static final int REQ_PERM = 24;
    boolean pendingBedrock;
    int[] donor;

    /** 换装分组：按“衣服”而不是按 UV 块分，小白只需要认四样东西 */
    static final int[][] GROUPS = {
            {0, 1},                    // 头：头部 + 头发/帽子外层
            {2, 3, 4, 5, 6, 7},        // 上衣：上身躯干 + 外套 + 两只袖子
            {8, 9, 10, 11},            // 裤子：两条腿 + 裤脚外层
            {4, 5, 6, 7}               // 胳膊：光胳膊（不含袖子）
    };
    static final String[] GROUP_NAMES = {"头", "上衣", "裤子", "胳膊"};
    static final String[] GROUP_NOTES = {"头部 ＋ 头发／帽子",
            "上衣 ＋ 外套 ＋ 两只袖子", "裤子 ＋ 裤脚外层", "光胳膊，不含袖子"};
    /** 0 = 两层一起，1 = 只搬第一层，2 = 只搬第二层（比如只穿别人的外套） */
    int layerMode = 0;

    PixelView pv;
    final TextView[] toolBtns = new TextView[4];
    TextView info;
    android.widget.FrameLayout overlay3d;
    MiniPreview mini;
    SkinView sv3;
    String model = "steve";
    TextView cCoarse, cSlim;
    android.widget.SeekBar alphaBar;
    TextView alphaVal;
    static final int[] ALPHA_STEPS = {0, 64, 128, 192, 255};
    final TextView[] scopeChips = new TextView[5];
    final Runnable[] partsFiller = new Runnable[1];
    /** 各范围对应的首个部件下标（0 头 1 帽 2 身 3 外套 4 右臂 … 8 右腿） */
    static final int[] scopeStart = {0, 0, 2, 4, 8};

    /** 最近用过的颜色，最多 12 个，新的排前面 */
    final int[] recent = new int[12];
    int recentN;
    LinearLayout recentRow;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int[] px = getIntent().getIntArrayExtra("skin");
        String m = getIntent().getStringExtra("model");
        if (px == null || px.length != 4096) px = SkinStore.load(this);
        if (m == null || m.length() == 0) m = SkinStore.loadModel(this, "steve");
        if (m != null && m.length() > 0) model = m;
        if (px == null || px.length != 4096) px = SkinGen.build(Recipe.defaultRecipe());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        root.setPadding(dp(10), dp(6), dp(10), dp(8));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(this);
        tv.setText("画板 · 64 × 64");
        tv.setTextSize(15);
        tv.setTextColor(0xFFEAF2FF);
        top.addView(tv, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView bParam = btn("参数");
        bParam.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openParams();
            }
        });
        TextView bImport = btn("导入");
        bImport.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickImport();
            }
        });
        LinearLayout.LayoutParams lpt = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpt.leftMargin = dp(6);
        top.addView(bParam, lpt);
        top.addView(bImport, lpt);
        root.addView(top);

        info = new TextView(this);
        info.setText("点一下上色，拖动画线；蓝框第一层、橙框第二层");
        info.setTextSize(11);
        info.setTextColor(C_DIM);
        info.setPadding(0, dp(4), 0, 0);
        root.addView(info);

        pv = new PixelView(this);
        pv.setPixels(px);
        pv.setListener(new PixelView.Listener() {
            public void onPick(int c) {
                pushRecent(c | 0xFF000000);
                int a = (c >>> 24) & 255;
                int step = 4;
                for (int i = 0; i < ALPHA_STEPS.length; i++)
                    if (Math.abs(ALPHA_STEPS[i] - a) < 32) step = i;
                alphaBar.setProgress(step);
                pv.setBrushAlpha(ALPHA_STEPS[step]);
                alphaVal.setText(labelOf(ALPHA_STEPS[step]));
            }

            public void onEdited() {
                if (mini != null) mini.setSkin(pv.getPixels(), model);
            }

            public void onHover(String name) {
                info.setText(pv.getScope() == PixelView.SCOPE_ALL ? name
                        : ("只改" + pv.getScopeName() + " · " + name));
            }
        });
        android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
        stage.addView(pv, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mini = new MiniPreview(this);
        GradientDrawable mbg = new GradientDrawable();
        mbg.setCornerRadius(dp(8));
        mbg.setColor(0xE60B0E13);
        mbg.setStroke(dp(1), 0xFF2B3038);
        mini.setBackground(mbg);
        mini.setSkin(pv.getPixels(), model);
        android.widget.FrameLayout.LayoutParams mlp = new android.widget.FrameLayout.LayoutParams(
                dp(88), dp(116), Gravity.BOTTOM | Gravity.RIGHT);
        mlp.rightMargin = dp(4);
        mlp.bottomMargin = dp(4);
        stage.addView(mini, mlp);

        root.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout tr = new LinearLayout(this);
        tr.setOrientation(LinearLayout.HORIZONTAL);
        tr.setPadding(0, dp(6), 0, dp(4));
        String[] names = {"画笔", "填充", "橡皮", "取色"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView c = chip(names[i], i == 0);
            toolBtns[i] = c;
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectTool(idx);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(6);
            tr.addView(c, lp);
        }
        root.addView(tr);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout colors = new LinearLayout(this);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setPadding(0, dp(2), 0, dp(2));
        hs.addView(colors);
        for (final int c : Recipe.PALETTE) {
            View sw = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(6));
            bg.setColor(c);
            bg.setStroke(dp(1), 0xFF333A44);
            sw.setBackground(bg);
            sw.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    useColor(c);
                    selectTool(PixelView.BRUSH);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(30));
            lp.rightMargin = dp(5);
            colors.addView(sw, lp);
        }
        TextView more = chip("调色盘", false);
        more.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openPalette();
            }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.rightMargin = dp(6);
        colors.addView(more, lp2);
        root.addView(hs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView hsR = new HorizontalScrollView(this);
        hsR.setHorizontalScrollBarEnabled(false);
        recentRow = new LinearLayout(this);
        recentRow.setOrientation(LinearLayout.HORIZONTAL);
        recentRow.setGravity(Gravity.CENTER_VERTICAL);
        recentRow.setPadding(0, dp(1), 0, dp(2));
        hsR.addView(recentRow);
        root.addView(hsR, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rebuildRecent();

        HorizontalScrollView hs0 = new HorizontalScrollView(this);
        hs0.setHorizontalScrollBarEnabled(false);
        LinearLayout scopes = new LinearLayout(this);
        scopes.setOrientation(LinearLayout.HORIZONTAL);
        scopes.setPadding(0, dp(0), 0, dp(2));
        TextView scopeTag = new TextView(this);
        scopeTag.setText("只改");
        scopeTag.setTextSize(11);
        scopeTag.setTextColor(C_DIM);
        scopeTag.setPadding(0, 0, dp(6), 0);
        scopeTag.setGravity(Gravity.CENTER_VERTICAL);
        scopes.addView(scopeTag);
        for (int k = 0; k < PixelView.SCOPE_NAMES.length; k++) {
            final int sk = k;
            TextView sc = chip(PixelView.SCOPE_NAMES[k], k == 0);
            scopeChips[k] = sc;
            sc.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pv.setScope(sk);
                    for (int i = 0; i < scopeChips.length; i++)
                        scopeChips[i].setBackground(chipBg(i == sk));
                    if (sk != PixelView.SCOPE_ALL) pv.focusPart(scopeStart[sk]);
                    if (partsFiller[0] != null) partsFiller[0].run();
                    info.setText("只改" + PixelView.SCOPE_NAMES[sk]
                            + (sk == PixelView.SCOPE_ALL ? "，全图都能画" : "，下方只列这块的部件"));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(5);
            scopes.addView(sc, lp);
        }
        hs0.addView(scopes);
        root.addView(hs0, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView hs2 = new HorizontalScrollView(this);
        hs2.setHorizontalScrollBarEnabled(false);
        LinearLayout parts = new LinearLayout(this);
        parts.setOrientation(LinearLayout.HORIZONTAL);
        parts.setPadding(0, dp(2), 0, dp(2));
        hs2.addView(parts);
        partsFiller[0] = new Runnable() {
            public void run() {
                parts.removeAllViews();
                int scope = pv.getScope();
                for (int k = 0; k <= PixelView.EMPTY_INDEX; k++) {
                    if (k == PixelView.EMPTY_INDEX) {
                        if (scope != PixelView.SCOPE_ALL && scope != PixelView.SCOPE_HEAD) continue;
                    } else if (!PixelView.inScope(k, scope)) continue;
                    final int idx2 = k;
                    TextView pc = chip(PixelView.PART_NAMES[k], false);
                    pc.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            pv.focusPart(idx2);
                            selectTool(PixelView.BRUSH);
                            info.setText(idx2 == PixelView.EMPTY_INDEX
                                    ? "空闲格：不参与模型渲染的格子，Fresh Moves 这类资源包的动画眼睛就放在这里"
                                    : "已定位：" + PixelView.PART_NAMES[idx2]);
                        }
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = dp(5);
                    parts.addView(pc, lp);
                }
            }
        };
        partsFiller[0].run();
        root.addView(hs2, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout ar = new LinearLayout(this);
        ar.setOrientation(LinearLayout.HORIZONTAL);
        ar.setGravity(Gravity.CENTER_VERTICAL);
        TextView at = new TextView(this);
        at.setText("不透明度");
        at.setTextSize(11);
        at.setTextColor(C_DIM);
        ar.addView(at);
        alphaBar = new android.widget.SeekBar(this);
        alphaBar.setMax(4);
        alphaBar.setProgress(4);
        alphaVal = new TextView(this);
        alphaVal.setText("100%");
        alphaVal.setTextSize(11);
        alphaVal.setTextColor(C_TEXT);
        alphaVal.setPadding(dp(8), 0, 0, 0);
        alphaBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                int a = ALPHA_STEPS[p];
                pv.setBrushAlpha(a);
                alphaVal.setText(labelOf(a));
                if (a == 0) selectTool(PixelView.ERASER);
            }

            public void onStartTrackingTouch(android.widget.SeekBar sb) {
            }

            public void onStopTrackingTouch(android.widget.SeekBar sb) {
            }
        });
        ar.addView(alphaBar, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ar.addView(alphaVal);
        root.addView(ar);

        LinearLayout br = new LinearLayout(this);
        br.setOrientation(LinearLayout.HORIZONTAL);
        br.setPadding(0, dp(4), 0, 0);
        TextView bUndo = btn("撤销");
        bUndo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!pv.undo()) toast("没有可撤销的了");
            }
        });
        TextView bRedo = btn("重做");
        bRedo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!pv.redo()) toast("没有可重做的了");
            }
        });
        TextView bFit = btn("复位");
        bFit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pv.fit();
            }
        });
        TextView b3d = btn("3D");
        b3d.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                show3d(true);
            }
        });
        TextView bPaste = btn("叠加");
        bPaste.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickDonor();
            }
        });
        TextView bMirror = btn("镜像右侧");
        bMirror.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pv.mirrorSides();
                info.setText("右侧已镜像到左侧 · 不想要就点「撤销」");
            }
        });
        TextView bExp = btn("导出");
        bExp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                exportPng(false);
            }
        });
        TextView bBed = btn("基岩版");
        bBed.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                exportPng(true);
            }
        });
        HorizontalScrollView hsB = new HorizontalScrollView(this);
        hsB.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpb.rightMargin = dp(6);
        br.addView(bUndo, lpb);
        br.addView(bRedo, lpb);
        br.addView(bFit, lpb);
        br.addView(b3d, lpb);
        br.addView(bPaste, lpb);
        br.addView(bMirror, lpb);
        br.addView(bExp, lpb);
        br.addView(bBed, lpb);
        hsB.addView(br);
        root.addView(hsB, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
        wrap.addView(root, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay3d = new android.widget.FrameLayout(this);
        overlay3d.setBackgroundColor(0xFF0B0E13);
        sv3 = new SkinView(this);
        overlay3d.addView(sv3, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView tip3 = new TextView(this);
        tip3.setText("拖动旋转 · 双指缩放");
        tip3.setTextSize(11);
        tip3.setTextColor(C_DIM);
        tip3.setPadding(dp(14), dp(12), 0, 0);
        overlay3d.addView(tip3, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT));

        LinearLayout body3 = new LinearLayout(this);
        body3.setOrientation(LinearLayout.HORIZONTAL);
        body3.setGravity(Gravity.CENTER_VERTICAL);
        cCoarse = chip("粗壮", "steve".equals(model));
        cSlim = chip("纤细", "alex".equals(model));
        cCoarse.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setBody("steve");
            }
        });
        cSlim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setBody("alex");
                }
        });
        LinearLayout.LayoutParams b3lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b3lp.rightMargin = dp(6);
        body3.addView(cCoarse, b3lp);
        body3.addView(cSlim, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        android.widget.FrameLayout.LayoutParams b3pos = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        b3pos.topMargin = dp(34);
        b3pos.leftMargin = dp(14);
        overlay3d.addView(body3, b3pos);
        TextView bClose3 = btn("关闭 3D");
        bClose3.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                show3d(false);
            }
        });
        android.widget.FrameLayout.LayoutParams cl =
                new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.RIGHT);
        cl.topMargin = dp(8);
        cl.rightMargin = dp(8);
        overlay3d.addView(bClose3, cl);
        overlay3d.setVisibility(View.GONE);
        wrap.addView(overlay3d, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(wrap);
    }

    String labelOf(int a) {
        return (a * 100 / 255) + "%";
    }

    /** 选一个颜色：顺手记进「最近」 */
    void useColor(int c) {
        pv.setColor(c | 0xFF000000);
        pushRecent(c | 0xFF000000);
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

    void rebuildRecent() {
        if (recentRow == null) return;
        recentRow.removeAllViews();
        TextView tag = new TextView(this);
        tag.setText("最近");
        tag.setTextSize(10);
        tag.setTextColor(C_DIM);
        tag.setPadding(0, 0, dp(6), 0);
        recentRow.addView(tag);
        if (recentN == 0) {
            TextView h = new TextView(this);
            h.setText("取过的颜色会排在这里");
            h.setTextSize(10);
            h.setTextColor(C_DIM);
            recentRow.addView(h);
            return;
        }
        for (int i = 0; i < recentN; i++) {
            final int c = recent[i];
            View sw = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(5));
            bg.setColor(c);
            bg.setStroke(dp(1), 0xFF333A44);
            sw.setBackground(bg);
            sw.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    useColor(c);
                    selectTool(PixelView.BRUSH);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(26), dp(26));
            lp.rightMargin = dp(5);
            recentRow.addView(sw, lp);
        }
    }

    void selectTool(int idx) {
        pv.setTool(idx);        if (idx == PixelView.BRUSH && pv.getBrushAlpha() == 0) {
            pv.setBrushAlpha(ALPHA_STEPS[4]);
            alphaBar.setProgress(4);
            alphaVal.setText(labelOf(ALPHA_STEPS[4]));
        }
        for (int i = 0; i < toolBtns.length; i++) {
            toolBtns[i].setBackground(chipBg(i == idx));
        }
    }

    /** 选一张别的皮肤当来源，挑一块贴进来（等于换件衣服） */
    void pickDonor() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        try {
            startActivityForResult(Intent.createChooser(it, "选一张 64×64 皮肤当来源"), REQ_SRC);
        } catch (Exception e) {
            toast("这台机器上没有可用的图片选择器");
        }
    }

    /** 选一张现成皮肤整张载进画板，接着改，不用退出去回主页导入 */
    void pickImport() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        try {
            startActivityForResult(Intent.createChooser(it, "选一张 64×64 皮肤"), REQ_IMPORT);
        } catch (Exception e) {
            toast("这台机器上没有可用的图片选择器");
        }
    }

    /** 整张换成选中的那张皮肤 */
    void loadImport(Intent data) {
        try {
            java.io.InputStream is = getContentResolver().openInputStream(data.getData());
            Bitmap bmp = BitmapFactory.decodeStream(is);
            is.close();
            if (bmp == null) {
                toast("这张图读不出来");
                return;
            }
            if (bmp.getWidth() != 64 || bmp.getHeight() != 64) {
                toast("需要 64×64 的皮肤图，这张是 "
                        + bmp.getWidth() + "×" + bmp.getHeight());
                return;
            }
            int[] src = new int[4096];
            bmp.getPixels(src, 0, 64, 0, 0, 64, 64);
            pv.setPixels(src);
            pv.clearHistory();
            model = MainActivity.detectModel(src);
            if (mini != null) mini.setSkin(src, model);
            info.setText("已载入外部皮肤 · 直接接着画，画完点「导出」");
        } catch (Exception e) {
            toast("导入失败：" + e.getMessage());
        }
    }

    /** 参数是副页面：跳过去改，回来把新画面带回来 */
    void openParams() {
        Intent it = new Intent(this, MainActivity.class);
        it.putExtra("skin", pv.getPixels());
        it.putExtra("model", model);
        startActivityForResult(it, REQ_PARAM);
    }

    /** 参数页改完回来，整张换成它给的 */
    void restoreFromParams(Intent data) {
        int[] s = data.getIntArrayExtra("skin");
        String m = data.getStringExtra("model");
        if (s != null && s.length == 4096) {
            pv.setPixels(s);
            pv.clearHistory();
        }
        if (m != null && m.length() > 0) model = m;
        if (mini != null) mini.setSkin(pv.getPixels(), model);
        info.setText("参数页已更新画面 · 接着画或点「导出」");
    }

    /** 直接存相册；bedrock 为 true 时走基岩版转换 */
    void exportPng(boolean bedrock) {
        int[] src = pv.getPixels().clone();
        int[] out = bedrock
                ? Bedrock.opaque(Bedrock.convert(src, "alex".equals(model)))
                : src;
        Bitmap bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        bmp.setPixels(out, 0, 64, 0, 0, 64, 64);
        String name = (bedrock ? "mcskin_bedrock_" : "mcskin_")
                + System.currentTimeMillis() + ".png";
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
                cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MCSkin");
                android.net.Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new RuntimeException("相册写入被拒绝");
                java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
                toast((bedrock ? "基岩版已保存 · 导入时选"
                        + ("alex".equals(model) ? "纤细" : "粗壮") + "体型 · "
                        : "已保存到相册 · ") + "Pictures/MCSkin/" + name);
            } else {
                if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    pendingBedrock = bedrock;
                    requestPermissions(new String[]{
                            android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM);
                    toast("给个存储权限才能存到相册");
                    return;
                }
                java.io.File dir = new java.io.File(
                        android.os.Environment.getExternalStoragePublicDirectory(
                                android.os.Environment.DIRECTORY_PICTURES), "MCSkin");
                if (!dir.exists()) dir.mkdirs();
                java.io.File f = new java.io.File(dir, name);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.close();
                toast(bedrock ? "基岩版已保存：" + f.getName()
                        : "已保存 " + f.getAbsolutePath());
            }
        } catch (Exception ex) {
            toast("保存失败：" + ex.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] p, int[] res) {
        super.onRequestPermissionsResult(req, p, res);
        if (req != REQ_PERM) return;
        if (res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED)
            exportPng(pendingBedrock);
        else
            toast("没给权限，存不进相册");
    }

    /** 画板是主页面：退出或切走那一刻就把当前画面存住 */
    @Override
    protected void onPause() {
        super.onPause();
        if (pv != null) SkinStore.save(this, pv.getPixels(), model, true);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PARAM) {
            if (res == RESULT_OK && data != null) restoreFromParams(data);
            return;
        }
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_IMPORT) {
            loadImport(data);
            return;
        }
        if (req != REQ_SRC) return;
        try {
            java.io.InputStream is = getContentResolver().openInputStream(data.getData());
            Bitmap bmp = BitmapFactory.decodeStream(is);
            is.close();
            if (bmp == null) {
                toast("这张图读不出来");
                return;
            }
            if (bmp.getWidth() != 64 || bmp.getHeight() != 64) {
                toast("需要 64×64 的皮肤图，这张是 "
                        + bmp.getWidth() + "×" + bmp.getHeight());
                return;
            }
            int[] src = new int[4096];
            bmp.getPixels(src, 0, 64, 0, 0, 64, 64);
            donor = src;
            showPartChooser();
        } catch (Exception e) {
            toast("读取失败：" + e.getMessage());
        }
    }

    void showPartChooser() {
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(12), dp(14), dp(10));

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView thumb = new ImageView(this);
        Bitmap srcBmp = Bitmap.createBitmap(donor, 64, 64, Bitmap.Config.ARGB_8888);
        thumb.setImageBitmap(Bitmap.createScaledBitmap(srcBmp, 96, 96, false));
        thumb.setBackgroundColor(0xFF1B2029);
        headRow.addView(thumb, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView headTxt = new TextView(this);
        headTxt.setText("这是你要换上的那件\n下面点一下，就把它的那块盖过来");
        headTxt.setTextSize(11);
        headTxt.setTextColor(C_DIM);
        headTxt.setPadding(dp(10), 0, 0, 0);
        headRow.addView(headTxt, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wrap.addView(headRow);

        LinearLayout row = null;
        for (int g = 0; g < GROUPS.length; g++) {
            if (g % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rl.topMargin = dp(8);
                wrap.addView(row, rl);
            }
            final int gg = g;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(10));
            bg.setColor(0xFF20252E);
            bg.setStroke(dp(1), 0xFF3A424E);
            card.setBackground(bg);
            TextView t1 = new TextView(this);
            t1.setText("叠" + GROUP_NAMES[g]);
            t1.setTextSize(16);
            t1.setTextColor(0xFFEAF2FF);
            t1.setGravity(Gravity.CENTER);
            TextView t2 = new TextView(this);
            t2.setText(GROUP_NOTES[g]);
            t2.setTextSize(10);
            t2.setTextColor(C_DIM);
            t2.setGravity(Gravity.CENTER);
            t2.setPadding(0, dp(3), 0, 0);
            card.addView(t1);
            card.addView(t2);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pasteGroup(gg);
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(64), 1f);
            cl.rightMargin = dp(6);
            cl.leftMargin = g % 2 == 0 ? 0 : dp(6);
            row.addView(card, cl);
        }

        TextView modeTip = new TextView(this);
        modeTip.setText("只盖来源里有颜色的像素，它透明的地方保留你原来的画。\n"
                + "皮肤是两层的：第一层是身体和衣服本体，第二层是外套／袖子／裤脚／头发。默认两层一起叠。");
        modeTip.setTextSize(10);
        modeTip.setTextColor(C_DIM);
        modeTip.setPadding(0, dp(10), 0, dp(4));
        wrap.addView(modeTip);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] modeNames = {"两层一起", "只第一层", "只第二层"};
        final TextView[] modeChips = new TextView[3];
        for (int m = 0; m < 3; m++) {
            final int mm = m;
            TextView c = chip(modeNames[m], layerMode == m);
            modeChips[m] = c;
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    layerMode = mm;
                    for (int i = 0; i < modeChips.length; i++)
                        modeChips[i].setBackground(chipBg(i == layerMode));
                }
            });
            LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ml.rightMargin = dp(5);
            modeRow.addView(c, ml);
        }
        wrap.addView(modeRow);

        if (pv.getScope() != PixelView.SCOPE_ALL) {
            TextView clear = chip("脱掉「" + pv.getScopeName() + "」（清空这块）", false);
            clear.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    clearPart(pv.getScope());
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.topMargin = dp(10);
            wrap.addView(clear, cl);
        }

        holder[0] = new AlertDialog.Builder(this)
                .setTitle("叠哪一块")
                .setView(wrap)
                .setNegativeButton("取消", null)
                .create();
        holder[0].show();
    }

    void pasteGroup(int g) {
        if (donor == null) return;
        int n = 0;
        int[][] rects = new int[GROUPS[g].length * 6][];
        for (int idx : GROUPS[g]) {
            int part = PixelView.PART_IDS[idx];
            boolean outer = part == SkinGen.HAT || part == SkinGen.JACKET
                    || part == SkinGen.RARMO || part == SkinGen.LARMO
                    || part == SkinGen.RLEGO || part == SkinGen.LLEGO;
            if (layerMode == 1 && outer) continue;
            if (layerMode == 2 && !outer) continue;
            int[][] f = PixelView.PART_FACES[idx];
            for (int i = 0; i < 6; i++) rects[n++] = f[i];
        }
        if (n == 0) {
            toast("这一层在「" + GROUP_NAMES[g] + "」里没有内容");
            return;
        }
        if (pv.pasteRect(donor, rects, n) == 0) {
            toast("这一块在来源里是空的 · 没动你的图");
            return;
        }
        pv.focusPart(GROUPS[g][0]);
        if (mini != null) mini.setSkin(pv.getPixels(), model);
        info.setText("已叠上：" + GROUP_NAMES[g]
                + (layerMode == 0 ? "（两层）" : layerMode == 1 ? "（第一层）" : "（第二层）")
                + " · 不想要就点「撤销」");
        toast("已叠上：" + GROUP_NAMES[g]);
    }

    /** 清掉某范围内所有部件（含内层外层） */
    void clearPart(int scope) {
        int[][] all = new int[12 * 6][];
        int n = 0;
        for (int k = 0; k < PixelView.PART_IDS.length; k++) {
            if (scope <= 0 || !PixelView.inScope(k, scope)) continue;
            int[][] f = PixelView.PART_FACES[k];
            for (int i = 0; i < 6; i++) all[n++] = f[i];
        }
        int[][] rects = new int[n][];
        for (int i = 0; i < n; i++) rects[i] = all[i];
        pv.clearRects(rects, n);
        if (mini != null) mini.setSkin(pv.getPixels(), model);
        info.setText("已清空，撤销可反悔");
    }

    void setBody(String m) {
        model = m;
        if (cCoarse != null) {
            cCoarse.setBackground(chipBg("steve".equals(m)));
            cCoarse.setTextColor("steve".equals(m) ? 0xFFFFFFFF : C_TEXT);
        }
        if (cSlim != null) {
            cSlim.setBackground(chipBg("alex".equals(m)));
            cSlim.setTextColor("alex".equals(m) ? 0xFFFFFFFF : C_TEXT);
        }
        if (mini != null && pv != null) mini.setSkin(pv.getPixels(), m);
        if (sv3 != null) sv3.setModel(m);
    }

    void show3d(boolean on) {
        if (on) {
            sv3.setSkin(pv.getPixels(), model);
            sv3.resetView();
            overlay3d.setVisibility(View.VISIBLE);
        } else {
            overlay3d.setVisibility(View.GONE);
        }
    }

    @Override
    public void onBackPressed() {
        if (overlay3d != null && overlay3d.getVisibility() == View.VISIBLE) {
            show3d(false);
            return;
        }
        super.onBackPressed();
    }
    void openPalette() {
        final AlertDialog[] holder = new AlertDialog[1];
        ScrollView sv = new ScrollView(this);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout line = null;
        for (int i = 0; i < Recipe.PALETTE.length; i++) {
            if (i % 6 == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                wrap.addView(line);
            }
            final int c = Recipe.PALETTE[i];
            View sw = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(6));
            bg.setColor(c);
            bg.setStroke(dp(1), 0xFF333A44);
            sw.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            sw.setLayoutParams(lp);
            sw.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    useColor(c);
                    selectTool(PixelView.BRUSH);
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            line.addView(sw);
        }
        TextView wheel = chip("自由调色", false);
        wheel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                ColorWheel.show(EditorActivity.this, pv.getColor(), new ColorWheel.OnPick() {
                    public void onPick(int rgb) {
                        useColor(rgb);
                        selectTool(PixelView.BRUSH);
                    }
                });
            }
        });
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(10);
        wrap.addView(wheel, wlp);
        sv.addView(wrap);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("选个颜色")
                .setView(sv)
                .setNegativeButton("取消", null)
                .create();
        holder[0] = dlg;
        dlg.show();
    }

    TextView btn(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(C_TEXT);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(0xFF20252E);
        bg.setStroke(dp(1), 0xFF333A45);
        t.setBackground(bg);
        return t;
    }

    TextView chip(String text, boolean sel) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setTextColor(sel ? 0xFFFFFFFF : C_TEXT);
        t.setBackground(chipBg(sel));
        return t;
    }

    GradientDrawable chipBg(boolean sel) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(13));
        bg.setColor(sel ? 0xFF24405F : 0xFF1B2029);
        bg.setStroke(dp(1), sel ? C_ACCENT : 0xFF2B3038);
        return bg;
    }

    int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
