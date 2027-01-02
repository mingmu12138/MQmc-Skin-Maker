package com.flint.skinmaker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;

/** 64×64 像素画板：支持画笔 / 填充 / 橡皮 / 取色，双指缩放平移。 */
public class PixelView extends View {

    public static final int BRUSH = 0, FILL = 1, ERASER = 2, PICK = 3;

    /** 可编辑范围：只改某一块，其余锁住 */
    public static final int SCOPE_ALL = 0, SCOPE_HEAD = 1, SCOPE_BODY = 2,
            SCOPE_ARM = 3, SCOPE_LEG = 4;
    public static final String[] SCOPE_NAMES = {"全部", "头", "上身", "手臂", "腿"};

    /** 12 个 UV 区域，顺序与显示的按钮一致 */
    public static final int[] PART_IDS = {SkinGen.HEAD, SkinGen.HAT, SkinGen.BODY, SkinGen.JACKET,
            SkinGen.RARM, SkinGen.RARMO, SkinGen.LARM, SkinGen.LARMO,
            SkinGen.RLEG, SkinGen.RLEGO, SkinGen.LLEG, SkinGen.LLEGO};
    public static final String[] PART_NAMES = {"头部", "帽/发外层", "上身", "外套外层",
            "右臂", "右袖外层", "左臂", "左袖外层", "右腿", "右裤外层", "左腿", "左裤外层", "空闲格"};

    /** PART_NAMES 里「空闲格」的下标：不参与模型渲染的格子，Fresh Moves 这类资源包的动画眼睛放在这里 */
    public static final int EMPTY_INDEX = 12;

    /** 12 个部件的 6 个面矩形，开机算一次，拖笔时不再反复分配 */
    static final int[][][] PART_FACES = new int[12][][];

    static {
        for (int k = 0; k < PART_IDS.length; k++) PART_FACES[k] = SkinGen.faces(PART_IDS[k]);
    }

    private final int[] px = new int[4096];
    private final Bitmap bmp;
    private final Paint paint = new Paint();
    private final Paint gridPaint = new Paint();
    private final Paint partPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float scale = 8f, ox = 0f, oy = 0f;
    private int tool = BRUSH;
    private int color = 0xFF30281F;
    private int brushAlpha = 255;
    private int focus = -1;
    private int scope = SCOPE_ALL;

    private float lastPx = -1, lastPy = -1;
    private float prevDist = 0f;
    private float prevCx = 0f, prevCy = 0f;
    private boolean strokeStarted = false;

    private final ArrayList<int[]> undoStack = new ArrayList<>();
    private final ArrayList<int[]> redoStack = new ArrayList<>();

    public interface Listener {
        void onPick(int c);

        void onEdited();

        void onHover(String name);
    }

    private Listener listener;

    public PixelView(Context c) {
        super(c);
        bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        paint.setFilterBitmap(false);
        paint.setAntiAlias(false);
        gridPaint.setColor(0x22FFFFFF);
        gridPaint.setStrokeWidth(1f);
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setTool(int t) {
        tool = t;
    }

    public void setBrushAlpha(int a) {
        brushAlpha = a < 0 ? 0 : (a > 255 ? 255 : a);
    }

    public int getBrushAlpha() {
        return brushAlpha;
    }

    /** 某部件六个面在 64×64 图上的外接矩形 */
    public static int[] boundsOf(int part) {
        int[][] f = PART_FACES[indexOf(part)];
        int x0 = 64, y0 = 64, x1 = 0, y1 = 0;
        for (int i = 0; i < 6; i++) {
            x0 = Math.min(x0, f[i][0]);
            y0 = Math.min(y0, f[i][1]);
            x1 = Math.max(x1, f[i][0] + f[i][2]);
            y1 = Math.max(y1, f[i][1] + f[i][3]);
        }
        return new int[]{x0, y0, x1, y1};
    }

    static int indexOf(int part) {
        for (int k = 0; k < PART_IDS.length; k++) if (PART_IDS[k] == part) return k;
        return 0;
    }

    /** 定位到某个部件：放大到该区域并高亮 */
    public void focusPart(int idx) {
        focus = idx;
        int[] b = idx == EMPTY_INDEX ? new int[]{0, 0, 64, 20} : boundsOf(PART_IDS[idx]);
        float bw = b[2] - b[0], bh = b[3] - b[1];
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) {
            invalidate();
            return;
        }
        scale = Math.min(w / (bw + 2f), h / (bh + 2f));
        ox = w / 2f - (b[0] + bw / 2f) * scale;
        oy = h / 2f - (b[1] + bh / 2f) * scale;
        invalidate();
    }

    /** 返回该像素属于 PART_IDS 里的第几项，-1 表示空白 */
    private int partIndexAt(int ix, int iy) {
        for (int k = 0; k < PART_IDS.length; k++) {
            int[][] f = PART_FACES[k];
            for (int i = 0; i < 6; i++) {
                if (ix >= f[i][0] && ix < f[i][0] + f[i][2]
                        && iy >= f[i][1] && iy < f[i][1] + f[i][3]) return k;
            }
        }
        return -1;
    }

    static boolean inScope(int partIdx, int scope) {
        if (partIdx < 0) return false;
        int part = PART_IDS[partIdx];
        switch (scope) {
            case SCOPE_HEAD:
                return part == SkinGen.HEAD || part == SkinGen.HAT;
            case SCOPE_BODY:
                return part == SkinGen.BODY || part == SkinGen.JACKET;
            case SCOPE_ARM:
                return part == SkinGen.RARM || part == SkinGen.RARMO
                        || part == SkinGen.LARM || part == SkinGen.LARMO;
            case SCOPE_LEG:
                return part == SkinGen.RLEG || part == SkinGen.RLEGO
                        || part == SkinGen.LLEG || part == SkinGen.LLEGO;
            default:
                return true;
        }
    }

    public void setScope(int s) {
        scope = s;
        lastPx = -1;
        lastPy = -1;
        invalidate();
    }

    public int getScope() {
        return scope;
    }

    public String getScopeName() {
        return SCOPE_NAMES[scope < 0 || scope >= SCOPE_NAMES.length ? 0 : scope];
    }

    private boolean editable(int x, int y) {
        if (x < 0 || x > 63 || y < 0 || y > 63) return false;
        if (EmptyGrid.is(x, y)) return scope == SCOPE_ALL || scope == SCOPE_HEAD;
        if (scope == SCOPE_ALL) return true;
        return inScope(partIndexAt(x, y), scope);
    }

    /** 当前触摸点属于哪个部件，给顶栏用 */
    private String partAt(float sx, float sy) {
        int ix = (int) Math.floor((sx - ox) / scale);
        int iy = (int) Math.floor((sy - oy) / scale);
        if (ix < 0 || ix > 63 || iy < 0 || iy > 63) return "画布外";
        for (int k = 0; k < PART_IDS.length; k++) {
            int[][] f = PART_FACES[k];
            for (int i = 0; i < 6; i++) {
                if (ix >= f[i][0] && ix < f[i][0] + f[i][2]
                        && iy >= f[i][1] && iy < f[i][1] + f[i][3])
                    return PART_NAMES[k] + " (" + ix + "," + iy + ")";
            }
        }
        if (EmptyGrid.is(ix, iy)) return "空闲格 (" + ix + "," + iy + ")";
        return "空白区 (" + ix + "," + iy + ")";
    }

    public int getColor() {
        return color;
    }

    public void setColor(int c) {
        color = c;
    }

    public void setPixels(int[] src) {
        System.arraycopy(src, 0, px, 0, 4096);
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
    }

    public int[] getPixels() {
        return px;
    }

    /** 把 src 里若干矩形区域中有颜色的像素叠上来（用于跨皮肤叠部件、叠披肩）：来源透明处保留原画 */
    public int pasteRect(int[] src, int[][] rects, int count) {
        int n = 0;
        for (int i = 0; i < count; i++) {
            int[] r = rects[i];
            for (int y = r[1]; y < r[1] + r[3]; y++)
                for (int x = r[0]; x < r[0] + r[2]; x++) {
                    int idx = y * 64 + x;
                    if (((src[idx] >>> 24) & 255) != 0) n++;
                }
        }
        if (n == 0) return 0;
        pushUndo();
        for (int i = 0; i < count; i++) {
            int[] r = rects[i];
            for (int y = r[1]; y < r[1] + r[3]; y++)
                for (int x = r[0]; x < r[0] + r[2]; x++) {
                    int idx = y * 64 + x;
                    if (((src[idx] >>> 24) & 255) != 0) px[idx] = src[idx];
                }
        }
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
        if (listener != null) listener.onEdited();
        return n;
    }

    /** 把若干矩形区域清成透明（脱掉这一块） */
    public void clearRects(int[][] rects, int count) {
        pushUndo();
        for (int i = 0; i < count; i++) {
            int[] r = rects[i];
            for (int y = r[1]; y < r[1] + r[3]; y++)
                for (int x = r[0]; x < r[0] + r[2]; x++)
                    px[y * 64 + x] = 0;
        }
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
        if (listener != null) listener.onEdited();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        fit();
    }

    public void fit() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        scale = Math.min(w, h) / 64f * 0.96f;
        ox = (w - 64 * scale) / 2f;
        oy = (h - 64 * scale) / 2f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF0B0E13);
        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(scale, scale);
        canvas.drawBitmap(bmp, 0, 0, paint);
        if (scale >= 9f) {
            float step = 8f;
            for (int i = 1; i < 64 / step; i++) {
                canvas.drawLine(i * step, 0, i * step, 64, gridPaint);
                canvas.drawLine(0, i * step, 64, i * step, gridPaint);
            }
        }
        drawMask(canvas);
        drawParts(canvas);
        canvas.restore();
    }

    /** 锁定范围外的区域压暗 */
    private void drawMask(Canvas canvas) {
        if (scope == SCOPE_ALL) return;
        partPaint.setStyle(Paint.Style.FILL);
        partPaint.setColor(0xC0080A0E);
        for (int k = 0; k < PART_IDS.length; k++) {
            if (!inScope(k, scope)) {
                int[] b = boundsOf(PART_IDS[k]);
                canvas.drawRect(b[0], b[1], b[2], b[3], partPaint);
            }
        }
    }

    /** 12 个 UV 区域描边：蓝=第一层，橙=第二层 */
    private void drawParts(Canvas canvas) {
        for (int k = 0; k < PART_IDS.length; k++) {
            int[] b = boundsOf(PART_IDS[k]);
            boolean over = (k % 2 == 1);
            boolean sel = (k == focus);
            partPaint.setStyle(Paint.Style.FILL);
            if (sel) {
                partPaint.setColor(over ? 0x22E8A33C : 0x224A9EFF);
                canvas.drawRect(b[0], b[1], b[2], b[3], partPaint);
            }
            partPaint.setStyle(Paint.Style.STROKE);
            partPaint.setStrokeWidth(sel ? 2f / scale : 1f / scale);
            partPaint.setColor(sel ? (over ? 0xFFFFC46B : 0xFF6FB6FF)
                    : (over ? 0x77E8A33C : 0x664A9EFF));
            canvas.drawRect(b[0], b[1], b[2], b[3], partPaint);
        }
        if (focus == EMPTY_INDEX) {
            partPaint.setStyle(Paint.Style.STROKE);
            partPaint.setStrokeWidth(1f / scale);
            partPaint.setColor(0xFFB07CFF);
            for (int[] b : EmptyGrid.BLOCKS)
                canvas.drawRect(b[0], b[1], b[0] + b[2], b[1] + b[3], partPaint);
        }
    }

    private int brushColor() {
        return ((brushAlpha & 0xFF) << 24) | (color & 0xFFFFFF);
    }

    // ---------------- 编辑 ----------------
    private void pushUndo() {
        undoStack.add(copyOf(px));
        if (undoStack.size() > 24) undoStack.remove(0);
        redoStack.clear();
    }

    /** 右臂 / 右袖 / 右腿 / 右裤 复制到左边并水平翻转：手绘只画一边 */
    public void mirrorSides() {
        pushUndo();
        int[] src = px.clone();
        mirrorPair(src, 4, 6);
        mirrorPair(src, 5, 7);
        mirrorPair(src, 8, 10);
        mirrorPair(src, 9, 11);
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
        if (listener != null) listener.onEdited();
    }

    private void mirrorPair(int[] src, int from, int to) {
        int[][] fs = PART_FACES[from], ft = PART_FACES[to];
        int n = Math.min(fs.length, ft.length);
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

    private static int[] copyOf(int[] a) {
        int[] b = new int[a.length];
        System.arraycopy(a, 0, b, 0, a.length);
        return b;
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        redoStack.add(copyOf(px));
        int[] s = undoStack.remove(undoStack.size() - 1);
        System.arraycopy(s, 0, px, 0, 4096);
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
        if (listener != null) listener.onEdited();
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        undoStack.add(copyOf(px));
        int[] s = redoStack.remove(redoStack.size() - 1);
        System.arraycopy(s, 0, px, 0, 4096);
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
        if (listener != null) listener.onEdited();
        return true;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    /** 整张换了图之后清掉撤销记录，免得撤销把旧图又盖回来 */
    public void clearHistory() {
        undoStack.clear();
        redoStack.clear();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    private void put(int x, int y, int c) {
        if (x < 0 || x > 63 || y < 0 || y > 63) return;
        px[y * 64 + x] = c;
    }

    private void applyAt(float sx, float sy) {
        if (listener != null) listener.onHover(partAt(sx, sy));
        int ix = (int) Math.floor((sx - ox) / scale);
        int iy = (int) Math.floor((sy - oy) / scale);
        if (ix < 0 || ix > 63 || iy < 0 || iy > 63) return;
        if (tool != PICK && !editable(ix, iy)) {
            lastPx = -1;
            lastPy = -1;
            if (listener != null) listener.onHover(partAt(sx, sy) + " · 已锁定");
            return;
        }
        if (tool == PICK) {
            int c = px[iy * 64 + ix];
            color = (c | 0xFF000000);
            brushAlpha = (c >>> 24) & 255;
            if (listener != null) listener.onPick(color);
            return;
        }
        if (tool == FILL) {
            flood(ix, iy, tool == ERASER ? 0 : brushColor());
            bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
            invalidate();
            if (listener != null) listener.onEdited();
            return;
        }
        int c = (tool == ERASER) ? 0 : brushColor();
        put(ix, iy, c);
        if (lastPx >= 0) lineTo(lastPx, lastPy, ix, iy, c);
        lastPx = ix;
        lastPy = iy;
        bmp.setPixels(px, 0, 64, 0, 0, 64, 64);
        invalidate();
        if (listener != null) listener.onEdited();
    }

    private void lineTo(float x0, float y0, float x1, float y1, int c) {
        int ix0 = (int) x0, iy0 = (int) y0, ix1 = (int) x1, iy1 = (int) y1;
        int dx = Math.abs(ix1 - ix0), dy = Math.abs(iy1 - iy0);
        int sx = ix0 < ix1 ? 1 : -1, sy = iy0 < iy1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            if (editable(ix0, iy0)) put(ix0, iy0, c);
            if (ix0 == ix1 && iy0 == iy1) break;
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                ix0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                iy0 += sy;
            }
        }
    }

    private void flood(int x, int y, int nc) {
        if (!editable(x, y)) return;
        int old = px[y * 64 + x];
        if (old == nc) return;
        int[] q = new int[4096 * 4];
        int head = 0, tail = 0;
        q[tail++] = y * 64 + x;
        while (head < tail) {
            int idx = q[head++];
            if (px[idx] != old) continue;
            px[idx] = nc;
            int cx = idx % 64, cy = idx / 64;
            if (cx > 0 && editable(cx - 1, cy)) q[tail++] = idx - 1;
            if (cx < 63 && editable(cx + 1, cy)) q[tail++] = idx + 1;
            if (cy > 0 && editable(cx, cy - 1)) q[tail++] = idx - 64;
            if (cy < 63 && editable(cx, cy + 1)) q[tail++] = idx + 64;
        }
    }

    // ---------------- 触摸 ----------------
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                strokeStarted = true;
                pushUndo();
                lastPx = -1;
                lastPy = -1;
                applyAt(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                prevDist = spacing(e);
                prevCx = midX(e);
                prevCy = midY(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() >= 2) {
                    float d = spacing(e);
                    if (prevDist > 1f && d > 1f) {
                        float ns = clamp(scale * d / prevDist, 2f, 48f);
                        float mx = midX(e), my = midY(e);
                        // 以双指中心为锚点缩放
                        float k = ns / scale;
                        ox = mx - (mx - ox) * k + (mx - prevCx);
                        oy = my - (my - oy) * k + (my - prevCy);
                        scale = ns;
                        prevDist = d;
                        prevCx = mx;
                        prevCy = my;
                        invalidate();
                    }
                    if (strokeStarted) {
                        strokeStarted = false;
                    }
                } else if (strokeStarted) {
                    applyAt(e.getX(), e.getY());
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                strokeStarted = false;
                lastPx = -1;
                lastPy = -1;
                prevDist = 0f;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private float spacing(MotionEvent e) {
        if (e.getPointerCount() < 2) return 0f;
        float dx = e.getX(0) - e.getX(1), dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private float midX(MotionEvent e) {
        return e.getPointerCount() < 2 ? e.getX() : (e.getX(0) + e.getX(1)) / 2f;
    }

    private float midY(MotionEvent e) {
        return e.getPointerCount() < 2 ? e.getY() : (e.getY(0) + e.getY(1)) / 2f;
    }

    private float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
