package com.flint.skinmaker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity {

    static final int C_BG = 0xFF0F1319;
    static final int C_TEXT = 0xFFD6DCE4;
    static final int C_DIM = 0xFF8A939E;
    static final int C_ACCENT = 0xFF4A9EFF;
    static final int C_CHIP = 0xFF1B2029;
    static final int C_STROKE = 0xFF2B3038;
    static final int C_SELBG = 0xFF24405F;

    static final int REQ_IMPORT = 11;
    static final int REQ_EDIT = 13;
    static final int REQ_PERM = 12;

    Recipe recipe = new Recipe();
    int[] skin;
    /** true = 画面来自导入或手绘，参数改动不再自动覆盖，必须点「重新生成」 */
    boolean locked = false;
    /** 锁定状态下参数被改过，画面还是旧的 */
    boolean dirty = false;
    TextView barHint;
    FrameLayout panelMask;
    TextView bDraw, bRand;
    SkinView preview;
    /** 预览身材，只影响 3D 渲染，不改皮肤像素 */
    String viewModel = "steve";
    /** 授权回来后按这个继续导出 */
    boolean pendingBedrock;
    TextView bCoarse, bSlim;
    LinearLayout panel;
    final List<Runnable> refreshers = new ArrayList<Runnable>();
    SharedPreferences prefs;

    interface StrVal {
        String get();

        void set(String v);
    }

    interface IntVal {
        int get();

        void set(int v);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("mcskin", MODE_PRIVATE);
        installCrashLog();
        loadRecipe();
        viewModel = prefs.getString("viewModel", recipe.model);
        setContentView(buildUi());
        for (Runnable r : refreshers) r.run();
        // 画板是主页面，参数是副页面：从画板过来时带着当前皮肤
        int[] inPx = getIntent().getIntArrayExtra("skin");
        String inM = getIntent().getStringExtra("model");
        if (inM != null && inM.length() > 0 && !inM.equals(viewModel))
            setViewModel(inM, false);
        boolean restored = false;
        if (inPx != null && inPx.length == 4096) {
            skin = inPx;
            locked = true;
            restored = true;
        } else if (loadSkin() && locked) {
            restored = true;
        }
        if (restored) {
            preview.setSkin(skin, viewModel);
            updateHint();
        } else {
            rebuild();
        }
    }

    // ------------------------------------------------------------ 界面
    View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        root.setPadding(dp(12), dp(6), dp(12), dp(6));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("MQmc皮肤制作器");
        title.setTextSize(16);
        title.setTextColor(0xFFEAF2FF);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView bTut = chip("教程", false);
        bTut.setTextSize(11);
        bTut.setPadding(dp(9), dp(5), dp(9), dp(5));
        bTut.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, TutorialActivity.class));
            }
        });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.rightMargin = dp(6);
        head.addView(bTut, tLp);

        bCoarse = chip("粗壮", viewModel.equals("steve"));
        bSlim = chip("纤细", viewModel.equals("alex"));
        bCoarse.setTextSize(11);
        bSlim.setTextSize(11);
        bCoarse.setPadding(dp(8), dp(5), dp(8), dp(5));
        bSlim.setPadding(dp(8), dp(5), dp(8), dp(5));
        bCoarse.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setViewModel("steve", true);
            }
        });
        bSlim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setViewModel("alex", true);
            }
        });
        LinearLayout.LayoutParams cLp1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp1.rightMargin = dp(4);
        head.addView(bCoarse, cLp1);
        head.addView(bSlim, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        preview = new SkinView(this);
        FrameLayout pvWrap = new FrameLayout(this);
        pvWrap.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(pvWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(0, dp(6), 0, dp(6));

        bDraw = btn("重新生成");
        bDraw.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirmThen(new Runnable() {
                    public void run() {
                        rebuild();
                        toast("已按当前参数重新生成");
                    }
                }, "重新生成");
            }
        });
        bRand = btn("随机");
        bRand.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirmThen(new Runnable() {
                    public void run() {
                        recipe.randomize(new Random());
                        syncAll();
                    }
                }, "随机一套");
            }
        });
        TextView bEdit = btn("回到画板");
        bEdit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                backToBoard();
            }
        });
        TextView bSave = btn("导出");
        bSave.setOnClickListener(new View.OnClickListener() {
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
        TextView bLoad = btn("导入");
        bLoad.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickImage();
            }
        });
        bar.addView(bEdit, lpWeight(1.3f));
        bar.addView(bSave, lpWeight(1f));
        bar.addView(bBed, lpWeight(1f));
        bar.addView(bLoad, lpWeight(1f));
        root.addView(bar);

        barHint = new TextView(this);
        barHint.setTextSize(10);
        barHint.setPadding(0, 0, 0, dp(2));
        root.addView(barHint);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        sv.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout pWrap = new FrameLayout(this);
        pWrap.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        panelMask = new FrameLayout(this);
        panelMask.setBackgroundColor(0xC00B0E13);
        panelMask.setClickable(true);
        panelMask.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toast("参数已锁定 · 到「起稿」里点「重新生成」才会按参数重做");
            }
        });
        LinearLayout mbox = new LinearLayout(this);
        mbox.setOrientation(LinearLayout.VERTICAL);
        mbox.setGravity(Gravity.CENTER);
        TextView mt1 = new TextView(this);
        mt1.setText("参数已锁定");
        mt1.setTextSize(15);
        mt1.setTextColor(0xFFEAF2FF);
        mt1.setGravity(Gravity.CENTER);
        TextView mt2 = new TextView(this);
        mt2.setText("当前是导入或手绘的皮肤\n到「起稿」里点「重新生成」才会按参数重做");
        mt2.setTextSize(11);
        mt2.setTextColor(C_DIM);
        mt2.setGravity(Gravity.CENTER);
        mt2.setPadding(0, dp(6), 0, 0);
        mbox.addView(mt1);
        mbox.addView(mt2);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        mlp.leftMargin = dp(16);
        mlp.rightMargin = dp(16);
        panelMask.addView(mbox, mlp);
        panelMask.setVisibility(View.GONE);
        pWrap.addView(panelMask, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(pWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.25f));

        buildPanel();
        return root;
    }

    void buildPanel() {
        addGenRow();
        addPresetRow();
        addStrRow("体型", Recipe.MODELS, new StrVal() {
            public String get() {
                return recipe.model;
            }

            public void set(String v) {
                recipe.model = v;
            }
        });
        addColorRow("肤色", Recipe.SKIN_TONES, new IntVal() {
            public int get() {
                return recipe.skinTone;
            }

            public void set(int v) {
                recipe.skinTone = v;
            }
        });
        addStrRow("发型", Recipe.HAIR_STYLES, new StrVal() {
            public String get() {
                return recipe.hairStyle;
            }

            public void set(String v) {
                recipe.hairStyle = v;
            }
        });
        addColorRow("发色", Recipe.HAIR_COLORS, new IntVal() {
            public int get() {
                return recipe.hairColor;
            }

            public void set(int v) {
                recipe.hairColor = v;
            }
        });
        addStrRow("眼睛", Recipe.EYE_STYLES, new StrVal() {
            public String get() {
                return recipe.eyeStyle;
            }

            public void set(String v) {
                recipe.eyeStyle = v;
            }
        });
        addColorRow("瞳色", Recipe.EYE_COLORS, new IntVal() {
            public int get() {
                return recipe.eyeColor;
            }

            public void set(int v) {
                recipe.eyeColor = v;
            }
        });
        addStrRow("Fresh眼", FRESH_EYES, new StrVal() {
            public String get() {
                return String.valueOf(recipe.eyeFresh);
            }

            public void set(String v) {
                recipe.eyeFresh = Integer.parseInt(v);
            }
        });
        addStrRow("眼位", FRESH_POS, new StrVal() {
            public String get() {
                return String.valueOf(recipe.eyeFreshPos);
            }

            public void set(String v) {
                recipe.eyeFreshPos = Integer.parseInt(v);
            }
        });
        addStrRow("脸饰", Recipe.FACE_EXTRAS, new StrVal() {
            public String get() {
                return recipe.faceExtra;
            }

            public void set(String v) {
                recipe.faceExtra = v;
            }
        });
        addStrRow("上衣", Recipe.TOP_STYLES, new StrVal() {
            public String get() {
                return recipe.topStyle;
            }

            public void set(String v) {
                recipe.topStyle = v;
            }
        });
        addColorRow("上衣色", Recipe.PALETTE, new IntVal() {
            public int get() {
                return recipe.topColor;
            }

            public void set(int v) {
                recipe.topColor = v;
            }
        });
        addColorRow("点缀色", Recipe.PALETTE, new IntVal() {
            public int get() {
                return recipe.accent;
            }

            public void set(int v) {
                recipe.accent = v;
            }
        });
        addStrRow("裤子", Recipe.PANTS_STYLES, new StrVal() {
            public String get() {
                return recipe.pantsStyle;
            }

            public void set(String v) {
                recipe.pantsStyle = v;
            }
        });
        addColorRow("裤色", Recipe.PALETTE, new IntVal() {
            public int get() {
                return recipe.pantsColor;
            }

            public void set(int v) {
                recipe.pantsColor = v;
            }
        });
        addStrRow("鞋子", Recipe.SHOE_STYLES, new StrVal() {
            public String get() {
                return recipe.shoeStyle;
            }

            public void set(String v) {
                recipe.shoeStyle = v;
            }
        });
        addColorRow("鞋色", Recipe.PALETTE, new IntVal() {
            public int get() {
                return recipe.shoeColor;
            }

            public void set(int v) {
                recipe.shoeColor = v;
            }
        });
        addStrRow("帽子", Recipe.HATS, new StrVal() {
            public String get() {
                return recipe.hat;
            }

            public void set(String v) {
                recipe.hat = v;
            }
        });
        addColorRow("帽色", Recipe.PALETTE, new IntVal() {
            public int get() {
                return recipe.hatColor;
            }

            public void set(int v) {
                recipe.hatColor = v;
            }
        });
        addStrRow("第二层", new String[][]{{"开 · 有外壳", "on"}, {"关 · 只留本体", "off"}},
                new StrVal() {
                    public String get() {
                        return recipe.outer ? "on" : "off";
                    }

                    public void set(String v) {
                        recipe.outer = "on".equals(v);
                    }
                });
    }

    // ------------------------------------------------------------ 行构件
    LinearLayout rowWithLabel(String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12);
        tv.setTextColor(C_DIM);
        tv.setSingleLine(true);
        row.addView(tv, new LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /** 起稿：重新生成 / 随机，放在参数面板最上面 */
    void addGenRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView tag = new TextView(this);
        tag.setText("起稿");
        tag.setTextSize(11);
        tag.setTextColor(C_DIM);
        tag.setPadding(0, 0, dp(8), 0);
        row.addView(tag);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(6);
        row.addView(bDraw, lp);
        row.addView(bRand, lp);
        panel.addView(row);

        TextView hint = new TextView(this);
        hint.setText("生成只是起点，具体像素进「像素编辑」改");
        hint.setTextSize(10);
        hint.setTextColor(C_DIM);
        hint.setPadding(0, 0, 0, dp(4));
        panel.addView(hint);
    }

    /** 皮肤是手绘或导入的，覆盖前先问一句 */
    void confirmThen(final Runnable r, String what) {
        if (!locked) {
            r.run();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(what)
                .setMessage("当前皮肤是手绘或导入的，" + what + "会把整张图覆盖。")
                .setNegativeButton("取消", null)
                .setPositiveButton("继续", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        r.run();
                    }
                })
                .show();
    }

    void addPresetRow() {
        LinearLayout row = rowWithLabel("预设");
        HorizontalScrollView sv = new HorizontalScrollView(this);
        sv.setHorizontalScrollBarEnabled(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        sv.addView(box);
        row.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row);
        for (int i = 0; i < Recipe.PRESET_NAMES.length; i++) {
            final int idx = i;
            TextView c = chip(Recipe.PRESET_NAMES[i], false);
            c.setBackground(chipBg(false, 0xFF23303F));
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    recipe.applyPreset(idx);
                    syncAll();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            box.addView(c, lp);
        }
    }

    /** Fresh Moves 眼型：0 = 不用，1..6 对应 FreshEyes.SIZE */
    static final String[][] FRESH_EYES = {
            {"不用", "0"}, {"1×1", "1"}, {"1×2", "2"}, {"1×3", "3"},
            {"2×1", "4"}, {"2×2", "5"}, {"2×3", "6"}};

    static final String[][] FRESH_POS = {
            {"下", "0"}, {"中下", "1"}, {"中上", "2"}, {"上", "3"}};

    void addStrRow(String label, String[][] table, final StrVal val) {
        LinearLayout row = rowWithLabel(label);
        HorizontalScrollView sv = new HorizontalScrollView(this);
        sv.setHorizontalScrollBarEnabled(false);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        sv.addView(box);
        row.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row);

        final Runnable[] filler = new Runnable[1];
        filler[0] = new Runnable() {
            public void run() {
                box.removeAllViews();
                String cur = val.get();
                for (final String[] t : table) {
                    TextView c = chip(t[0], cur.equals(t[1]));
                    c.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            val.set(t[1]);
                            filler[0].run();
                            onChange();
                        }
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = dp(6);
                    box.addView(c, lp);
                }
            }
        };
        refreshers.add(filler[0]);
        filler[0].run();
    }

    void addColorRow(String label, int[] colors, final IntVal val) {
        LinearLayout row = rowWithLabel(label);
        HorizontalScrollView sv = new HorizontalScrollView(this);
        sv.setHorizontalScrollBarEnabled(false);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        sv.addView(box);
        row.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row);

        final Runnable[] filler = new Runnable[1];
        filler[0] = new Runnable() {
            public void run() {
                box.removeAllViews();
                int cur = val.get();
                for (final int c : colors) {
                    View sw = new View(MainActivity.this);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setCornerRadius(dp(7));
                    bg.setColor(c);
                    bg.setStroke(dp(c == cur ? 2 : 1), c == cur ? 0xFFFFFFFF : 0xFF333A44);
                    sw.setBackground(bg);
                    sw.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            val.set(c);
                            filler[0].run();
                            onChange();
                        }
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(28));
                    lp.rightMargin = dp(5);
                    box.addView(sw, lp);
                }
                TextView more = chip("自定义", false);
                more.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        openPalette(val, filler[0]);
                    }
                });
                LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp2.rightMargin = dp(6);
                box.addView(more, lp2);
            }
        };
        refreshers.add(filler[0]);
        filler[0].run();
    }

    void openPalette(final IntVal val, final Runnable after) {
        final AlertDialog[] holder = new AlertDialog[1];
        ScrollView sv = new ScrollView(this);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(10), dp(14), dp(10));
        int perRow = 6;
        LinearLayout line = null;
        for (int i = 0; i < Recipe.PALETTE.length; i++) {
            if (i % perRow == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                wrap.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            final int c = Recipe.PALETTE[i];
            View sw = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(6));
            bg.setColor(c);
            bg.setStroke(dp(1), 0xFF333A44);
            sw.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            sw.setLayoutParams(lp);
            sw.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    val.set(c);
                    after.run();
                    onChange();
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            line.addView(sw);
        }
        TextView wheel = chip("自由调色", false);
        wheel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                ColorWheel.show(MainActivity.this, val.get(), new ColorWheel.OnPick() {
                    public void onPick(int rgb) {
                        val.set(rgb);
                        after.run();
                        onChange();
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
        t.setPadding(0, dp(9), 0, dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(9));
        bg.setColor(0xFF20252E);
        bg.setStroke(dp(1), 0xFF333A45);
        t.setBackground(bg);
        return t;
    }

    TextView chip(String text, boolean sel) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(11), dp(6), dp(11), dp(6));
        t.setTextColor(sel ? 0xFFFFFFFF : C_TEXT);
        t.setBackground(chipBg(sel, C_CHIP));
        return t;
    }

    GradientDrawable chipBg(boolean sel, int base) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(sel ? C_SELBG : base);
        bg.setStroke(dp(1), sel ? C_ACCENT : C_STROKE);
        return bg;
    }

    LinearLayout.LayoutParams lpWeight(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, w);
        lp.rightMargin = dp(6);
        return lp;
    }

    int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ------------------------------------------------------------ 生成
    void syncAll() {
        for (Runnable r : refreshers) r.run();
        rebuild();
    }

    /** 参数变了：没锁就重画，锁了就只记一笔，等用户点「重新生成」 */
    void onChange() {
        if (locked) {
            dirty = true;
            saveRecipe();
            updateHint();
        } else {
            rebuild();
        }
    }

    void rebuild() {
        skin = SkinGen.build(recipe);
        setViewModel(recipe.model, false);
        preview.setSkin(skin, viewModel);
        locked = false;
        dirty = false;
        saveRecipe();
        saveSkin();
        updateHint();
    }

    /** 切预览身材；notify=true 时给个提示，说明只影响显示 */
    void setViewModel(String m, boolean notify) {
        viewModel = m;
        if (preview != null) preview.setModel(m);
        boolean coarse = "steve".equals(m);
        if (bCoarse != null) {
            bCoarse.setBackground(chipBg(coarse, C_CHIP));
            bCoarse.setTextColor(coarse ? 0xFFFFFFFF : C_TEXT);
        }
        if (bSlim != null) {
            bSlim.setBackground(chipBg(!coarse, C_CHIP));
            bSlim.setTextColor(!coarse ? 0xFFFFFFFF : C_TEXT);
        }
        if (prefs != null) prefs.edit().putString("viewModel", m).apply();
        if (notify) {
            toast(coarse ? "预览：粗壮（4 格手臂）· 只改显示"
                    : "预览：纤细（3 格手臂）· 只改显示");
        }
    }

    /** 手臂贴图第 4 列全透明就是纤细（Alex）皮肤 */
    static String detectModel(int[] px) {
        // 纤细贴图的手臂只用 14 列，多出来的右边缘列在正规皮肤里是空的
        int[][] zones = {{54, 16}, {46, 48}, {54, 32}};
        for (int[] z : zones) {
            for (int y = z[1]; y < z[1] + 16; y++) {
                for (int x = z[0]; x < z[0] + 2; x++) {
                    if (((px[y * 64 + x] >>> 24) & 255) != 0) return "steve";
                }
            }
        }
        return "alex";
    }

    void updateHint() {
        if (panelMask != null) panelMask.setVisibility(locked ? View.VISIBLE : View.GONE);
        if (bDraw != null) bDraw.setBackground(chipBg(locked, C_CHIP));
        if (bRand != null) {
            bRand.setAlpha(1f);
            bRand.setEnabled(true);
        }
        if (barHint == null) return;
        if (!locked) {
            barHint.setText("参数即改即生效");
            barHint.setTextColor(C_DIM);
        } else {
            barHint.setText("画面已锁住参数 · 到「起稿」里点「重新生成」按参数重做");
            barHint.setTextColor(0xFF7FD1C0);
        }
    }

    void randomize() {
        if (locked) {
            toast("参数已锁定 · 先点「重新生成」回到参数模式");
            return;
        }
        recipe.randomize(new Random());
        syncAll();
    }

    // ------------------------------------------------------------ 存取
    void saveRecipe() {
        SharedPreferences.Editor e = prefs.edit();
        e.putString("model", recipe.model);
        e.putInt("skinTone", recipe.skinTone);
        e.putString("hairStyle", recipe.hairStyle);
        e.putInt("hairColor", recipe.hairColor);
        e.putString("eyeStyle", recipe.eyeStyle);
        e.putInt("eyeColor", recipe.eyeColor);
        e.putString("faceExtra", recipe.faceExtra);
        e.putInt("eyeFresh", recipe.eyeFresh);
        e.putInt("eyeFreshPos", recipe.eyeFreshPos);
        e.putString("topStyle", recipe.topStyle);
        e.putInt("topColor", recipe.topColor);
        e.putInt("accent", recipe.accent);
        e.putString("pantsStyle", recipe.pantsStyle);
        e.putInt("pantsColor", recipe.pantsColor);
        e.putString("shoeStyle", recipe.shoeStyle);
        e.putInt("shoeColor", recipe.shoeColor);
        e.putString("hat", recipe.hat);
        e.putInt("hatColor", recipe.hatColor);
        e.putBoolean("outer", recipe.outer);
        e.apply();
    }

    void loadRecipe() {
        Recipe d = new Recipe();
        recipe.model = prefs.getString("model", d.model);
        recipe.skinTone = prefs.getInt("skinTone", d.skinTone);
        recipe.hairStyle = prefs.getString("hairStyle", d.hairStyle);
        recipe.hairColor = prefs.getInt("hairColor", d.hairColor);
        recipe.eyeStyle = prefs.getString("eyeStyle", d.eyeStyle);
        recipe.eyeColor = prefs.getInt("eyeColor", d.eyeColor);
        recipe.faceExtra = prefs.getString("faceExtra", d.faceExtra);
        recipe.eyeFresh = prefs.getInt("eyeFresh", d.eyeFresh);
        recipe.eyeFreshPos = prefs.getInt("eyeFreshPos", d.eyeFreshPos);
        recipe.topStyle = prefs.getString("topStyle", d.topStyle);
        recipe.topColor = prefs.getInt("topColor", d.topColor);
        recipe.accent = prefs.getInt("accent", d.accent);
        recipe.pantsStyle = prefs.getString("pantsStyle", d.pantsStyle);
        recipe.pantsColor = prefs.getInt("pantsColor", d.pantsColor);
        recipe.shoeStyle = prefs.getString("shoeStyle", d.shoeStyle);
        recipe.shoeColor = prefs.getInt("shoeColor", d.shoeColor);
        recipe.hat = prefs.getString("hat", d.hat);
        recipe.hatColor = prefs.getInt("hatColor", d.hatColor);
        recipe.outer = prefs.getBoolean("outer", d.outer);
    }

    /** 当前 64×64 像素存成 Base64，重启后还是这张 */
    void saveSkin() {
        if (skin == null) return;
        byte[] b = new byte[4096 * 4];
        for (int i = 0; i < 4096; i++) {
            int c = skin[i];
            b[i * 4] = (byte) (c >>> 24);
            b[i * 4 + 1] = (byte) (c >>> 16);
            b[i * 4 + 2] = (byte) (c >>> 8);
            b[i * 4 + 3] = (byte) c;
        }
        prefs.edit()
                .putString("skinBlob", android.util.Base64.encodeToString(
                        b, android.util.Base64.NO_WRAP))
                .putBoolean("locked", locked)
                .apply();
    }

    /** 恢复上次画面；失败返回 false，调用方回退到按参数生成 */
    boolean loadSkin() {
        String s = prefs.getString("skinBlob", null);
        if (s == null) return false;
        try {
            byte[] b = android.util.Base64.decode(s, android.util.Base64.NO_WRAP);
            if (b.length != 4096 * 4) return false;
            int[] px = new int[4096];
            for (int i = 0; i < 4096; i++)
                px[i] = (b[i * 4] << 24) | ((b[i * 4 + 1] & 255) << 16)
                        | ((b[i * 4 + 2] & 255) << 8) | (b[i * 4 + 3] & 255);
            skin = px;
            locked = prefs.getBoolean("locked", false);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------ 导出
    /** bedrock 为 true 时导出基岩版：左侧贴图翻正、第一层补实 */
    void exportPng(boolean bedrock) {
        if (skin == null) skin = SkinGen.build(recipe);
        int[] out = bedrock
                ? Bedrock.opaque(Bedrock.convert(skin, "alex".equals(viewModel)))
                : skin;
        Bitmap bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        bmp.setPixels(out, 0, 64, 0, 0, 64, 64);
        String name = (bedrock ? "mcskin_bedrock_" : "mcskin_")
                + System.currentTimeMillis() + ".png";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MCSkin");
                Uri uri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new RuntimeException("相册写入被拒绝");
                OutputStream os = getContentResolver().openOutputStream(uri);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
                toast((bedrock ? "基岩版已保存 · 导入时选" + ("alex".equals(viewModel) ? "纤细" : "粗壮") + "体型 · " : "已保存到相册 · ")
                        + "Pictures/MCSkin/" + name);
            } else {
                if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
                    pendingBedrock = bedrock;
                    requestPermissions(new String[]{
                            android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM);
                    toast("给个存储权限才能存到相册");
                    return;
                }
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), "MCSkin");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, name);
                FileOutputStream fos = new FileOutputStream(f);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.close();
                toast(bedrock ? "基岩版已保存：" + f.getName()
                        : "已保存 " + f.getAbsolutePath());
            }
        } catch (Exception ex) {
            toast("保存失败：" + ex.getMessage());
        }
    }

    void pickImage() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        try {
            startActivityForResult(Intent.createChooser(it, "选一张 64×64 皮肤"), REQ_IMPORT);
        } catch (Exception e) {
            toast("这台机器上没有可用的图片选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_EDIT) {
            if (res == RESULT_OK && data != null) {
                int[] px = data.getIntArrayExtra("skin");
                if (px != null && px.length == 4096) {
                    skin = px;
                    String m = data.getStringExtra("model");
                    if (m != null && m.length() > 0) setViewModel(m, false);
                    preview.setSkin(skin, viewModel);
                    locked = true;
                    dirty = false;
                    saveSkin();
                    updateHint();
                }
            }
            return;
        }
        if (req != REQ_IMPORT || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            InputStream is = getContentResolver().openInputStream(data.getData());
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
            int[] px = new int[4096];
            bmp.getPixels(px, 0, 64, 0, 0, 64, 64);
            skin = px;
            setViewModel(detectModel(px), false);
            preview.setSkin(skin, viewModel);
            locked = true;
            dirty = false;
            saveSkin();
            updateHint();
            toast("已载入外部皮肤 · 参数已锁住，要按参数做新的点「重新生成」");
        } catch (Exception e) {
            toast("导入失败：" + e.getMessage());
        }
    }

    // ------------------------------------------------------------ 画板
    /** 参数只是副页面：把当前皮肤带回画板，接着画或导出 */
    void backToBoard() {
        if (skin == null) skin = SkinGen.build(recipe);
        Intent back = new Intent();
        back.putExtra("skin", skin);
        back.putExtra("model", viewModel);
        setResult(RESULT_OK, back);
        if (!isTaskRoot()) {
            finish();
            return;
        }
        Intent go = new Intent(this, EditorActivity.class);
        go.putExtra("skin", skin);
        go.putExtra("model", viewModel);
        startActivity(go);
        finish();
    }

    @Override
    public void onBackPressed() {
        backToBoard();
    }

    /** 真机上万一崩了，把堆栈写进 files/crash.txt，方便定位 */
    void installCrashLog() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    java.io.StringWriter sw = new java.io.StringWriter();
                    e.printStackTrace(new java.io.PrintWriter(sw));
                    FileOutputStream fos = new FileOutputStream(
                            new File(getFilesDir(), "crash.txt"));
                    fos.write(sw.toString().getBytes("UTF-8"));
                    fos.close();
                } catch (Throwable ignored) {
                }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == REQ_PERM && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
            exportPng(pendingBedrock);
        }
    }
}
