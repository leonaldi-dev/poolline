package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Pola "plastik bantu" 8 Ball Pool khusus 1 pantulan (diamond system).
 * Level 0 = mati, 1..5 = makin rapat (hanya garis langsung + cermin V 1 pantul).
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    private static final float[] LEVEL_MUL = {0f, 1.00f, 0.92f, 0.80f, 0.68f, 0.56f};
    private static final int G_MIRROR = 0, G_FINE = 1, G_SIDE = 2, G_CORNER = 3, G_TICK = 4;
    private static final int GROUPS = 5;

    private static final float[] A_FACTOR = {0.78f, 0.62f, 0.78f, 1.00f, 1.00f};
    private static final float[] W_FACTOR = {0.82f, 0.75f, 0.90f, 1.00f, 1.40f};

    // tingkat titik: 0 = diamond penuh, 1 = setengah, 2 = seperempat
    private static final int[] DIRECT_LV = {1, 3, 5};
    private static final int[] MIRROR_LV = {2, 4, 5};
    private static final float[] TICK_F = {1.00f, 0.55f, 0.30f};

    private static final float TU = 8f, TV = 4f;
    private static final float INF = 1e9f;
    private static final float[][] POCKET = {{0, 0}, {8, 0}, {0, 4}, {8, 4}, {4, 0}, {4, 4}};

    private final Paint[] paints = new Paint[GROUPS];
    private final float[][] arr = {
            new float[1280], new float[1024], new float[400], new float[400], new float[400]
    };
    private final int[] len = new int[GROUPS];

    private int level = 0;
    private int rgb = 0x00FF99;
    private int colorMode = 0;      // 0 ikut warna utama
    private float baseWidth = 1.5f;
    private int baseAlpha = 160;

    private int builtLevel = -1;
    private float cL, cT, cR, cB;
    private boolean land;
    private float bl, bt, bw, bh, tkU, tkV;

    public StickerRenderer() {
        for (int i = 0; i < GROUPS; i++) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            paints[i] = p;
        }
        applyPaints();
    }

    public int getLevel() { return level; }

    public void setLevel(int lv) {
        level = Math.max(0, Math.min(MAX_LEVEL, lv));
        builtLevel = -1;
        applyPaints();
    }

    public void cycleLevel() {
        setLevel((level + 1) % (MAX_LEVEL + 1));
    }

    public boolean isEnabled() { return level > 0; }

    public void setEnabled(boolean en) {
        setLevel(en ? (level > 0 ? level : 1) : 0);
    }

    public void syncWithPrimaryColor(int primaryColor) {
        int c = primaryColor & 0x00FFFFFF;
        if (c == rgb) return;
        rgb = c;
        applyPaints();
    }

    public void configure(int colorMode, int widthSteps, int alpha) {
        this.colorMode = Math.max(0, Math.min(5, colorMode));
        this.baseWidth = Math.max(1, Math.min(10, widthSteps)) * 0.5f;
        this.baseAlpha = Math.max(20, Math.min(255, alpha));
        applyPaints();
    }

    private void applyPaints() {
        float m = LEVEL_MUL[level];
        int dir, mir;
        switch (colorMode) {
            case 1: dir = 0x3B82F6; mir = 0xEF4444; break;
            case 2: dir = 0x3B82F6; mir = 0x3B82F6; break;
            case 3: dir = 0xEF4444; mir = 0xEF4444; break;
            case 4: dir = 0x000000; mir = 0x000000; break;
            case 5: dir = 0xFFFFFF; mir = 0xFFFFFF; break;
            default: dir = rgb; mir = rgb; break;
        }
        for (int i = 0; i < GROUPS; i++) {
            int c = (i == G_MIRROR) ? mir : dir;
            int a = (i == G_TICK) ? Math.max(120, baseAlpha) : (int) (baseAlpha * A_FACTOR[i] * m);
            a = Math.max(0, Math.min(255, a));
            paints[i].setColor(Color.argb(a, (c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF));
            float w = baseWidth * W_FACTOR[i];
            paints[i].setStrokeWidth(i == G_TICK ? Math.max(2f, w) : Math.max(0.8f, w));
        }
    }

    private void add(int g, float u1, float v1, float u2, float v2) {
        float[] a = arr[g];
        int n = len[g];
        if (n + 4 > a.length) return;
        if (land) {
            a[n] = bl + u1 / TU * bw;
            a[n + 1] = bt + v1 / TV * bh;
            a[n + 2] = bl + u2 / TU * bw;
            a[n + 3] = bt + v2 / TV * bh;
        } else {
            a[n] = bl + v1 / TV * bw;
            a[n + 1] = bt + u1 / TU * bh;
            a[n + 2] = bl + v2 / TV * bw;
            a[n + 3] = bt + u2 / TU * bh;
        }
        len[g] = n + 4;
    }

    private static float exitT(float u, float v, float du, float dv) {
        float tu = INF, tv = INF;
        if (du > 1e-6f) tu = (TU - u) / du; else if (du < -1e-6f) tu = -u / du;
        if (dv > 1e-6f) tv = (TV - v) / dv; else if (dv < -1e-6f) tv = -v / dv;
        return Math.min(tu, tv);
    }

    // Hanya 1 pantulan (garis cermin V menuju lubang)
    private void mirrorArm1Bounce(float u, float v, float mu, float mv) {
        float t1 = exitT(u, v, mu, mv);
        if (t1 >= INF || t1 <= 1e-5f) return;
        add(G_MIRROR, u, v, u + mu * t1, v + mv * t1);
    }

    private void railPoint(float u, float v, boolean onLongRail, int tier) {
        if (level < DIRECT_LV[tier]) return;

        float tl = TICK_F[tier];
        if (onLongRail) {
            float s = v == 0f ? -1f : 1f;
            add(G_TICK, u, v, u, v + s * tkV * tl);
        } else {
            float s = u == 0f ? -1f : 1f;
            add(G_TICK, u, v, u + s * tkU * tl, v);
        }

        boolean wantMirror = level >= MIRROR_LV[tier];
        for (int p = 0; p < 6; p++) {
            float pu = POCKET[p][0], pv = POCKET[p][1];
            if (onLongRail ? pv == v : pu == u) continue;
            float dx = pu - u, dy = pv - v;
            add(tier > 0 ? G_FINE : (p < 4 ? G_CORNER : G_SIDE), u, v, pu, pv);
            if (!wantMirror) continue;
            if (onLongRail ? Math.abs(dx) < 1e-4f : Math.abs(dy) < 1e-4f) continue;
            mirrorArm1Bounce(u, v, onLongRail ? -dx : dx, onLongRail ? dy : -dy);
        }
    }

    private static int tierOf(int k) {
        return (k & 3) == 0 ? 0 : ((k & 1) == 0 ? 1 : 2);
    }

    private void build(float l, float t, float r, float b) {
        for (int i = 0; i < GROUPS; i++) len[i] = 0;
        bl = l; bt = t; bw = r - l; bh = b - t;
        land = bw >= bh;
        float pxU = land ? bw / TU : bh / TU;
        float pxV = land ? bh / TV : bw / TV;
        float tk = Math.max(8f, Math.min(bw, bh) * 0.035f);
        tkU = tk / pxU;
        tkV = tk / pxV;

        for (int rail = 0; rail < 2; rail++) {
            float v = rail == 0 ? 0f : TV;
            for (int k = 1; k <= 31; k++) {
                if (k == 16) continue;
                railPoint(k * 0.25f, v, true, tierOf(k));
            }
        }
        for (int rail = 0; rail < 2; rail++) {
            float u = rail == 0 ? 0f : TU;
            for (int k = 1; k <= 15; k++) {
                railPoint(u, k * 0.25f, false, tierOf(k));
            }
        }

        builtLevel = level;
        cL = l; cT = t; cR = r; cB = b;
    }

    public void draw(Canvas canvas, RectF box) {
        if (level <= 0 || box == null || box.width() <= 10f || box.height() <= 10f) {
            return;
        }
        if (builtLevel != level || box.left != cL || box.top != cT
                || box.right != cR || box.bottom != cB) {
            build(box.left, box.top, box.right, box.bottom);
        }
        for (int g = 0; g < GROUPS; g++) {
            if (len[g] > 0) canvas.drawLines(arr[g], 0, len[g], paints[g]);
        }
    }
}