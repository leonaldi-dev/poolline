package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Arrays;

/**
 * 5 model stiker/garis bantu 8 Ball Pool (1 pantulan) yang berbeda tiap level:
 *   STK1: Plastik klasik (grid + silang simetris)
 *   STK2: Diamond 1 pantul ringan (cepat dibaca)
 *   STK3: Kisi + V 1 pantul merata
 *   STK4: Rapat 1 pantul (diamond + setengah diamond)
 *   STK5: Pola lengkap warna-warni (beda warna tiap arah pantulan)
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    private static final float TABLE_U = 8f;
    private static final float TABLE_V = 4f;
    private static final float EPS = 0.00001f;

    // 7 grup warna: 0=A(cyan), 1=B(kuning), 2=C(magenta), 3=D(hijau), 4=E(biru), 5=F(putih/utama), 6=TICK
    private static final int GROUPS = 7;
    private static final int G_A = 0, G_B = 1, G_C = 2, G_D = 3, G_E = 4, G_F = 5, G_TICK = 6;

    private static final int[] RAINBOW_COLORS = {
            0x00E5FF, // cyan
            0xFFEA00, // kuning
            0xFF4081, // magenta
            0x00E676, // hijau neon
            0x2979FF, // biru terang
            0xFFFFFF  // putih
    };

    private static final float[][] POCKETS = {
            {0f, 0f}, {4f, 0f}, {8f, 0f},
            {0f, 4f}, {4f, 4f}, {8f, 4f}
    };

    private final Paint[] paints = new Paint[GROUPS];
    private final float[][] lines = new float[GROUPS][];
    private final int[] lengths = new int[GROUPS];

    private int level = 0;
    private int rgb = 0x00FF99;
    private int colorMode = 0; // 0=utama, 1=merah+biru, 2=biru, 3=merah, 4=hitam, 5=putih, 6=warna-warni
    private int baseAlpha = 160;
    private float baseWidth = 1.5f;

    private float left, top, width, height;
    private float tickU, tickV;
    private boolean landscape;
    private int builtLevel = -1;
    private float oldL, oldT, oldR, oldB;

    public StickerRenderer() {
        for (int i = 0; i < GROUPS; i++) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            paints[i] = p;
            lines[i] = new float[256];
        }
        applyPaints();
    }

    public int getLevel() { return level; }

    public void setLevel(int value) {
        level = Math.max(0, Math.min(MAX_LEVEL, value));
        builtLevel = -1;
        applyPaints();
    }

    public void cycleLevel() {
        setLevel((level + 1) % (MAX_LEVEL + 1));
    }

    public boolean isEnabled() { return level > 0; }

    public void setEnabled(boolean enabled) {
        setLevel(enabled ? Math.max(1, level) : 0);
    }

    public void syncWithPrimaryColor(int color) {
        int value = color & 0x00FFFFFF;
        if (value == rgb) return;
        rgb = value;
        applyPaints();
    }

    public void configure(int mode, int widthSteps, int alpha) {
        colorMode = Math.max(0, Math.min(6, mode));
        baseWidth = Math.max(1, Math.min(10, widthSteps)) * 0.5f;
        baseAlpha = Math.max(20, Math.min(255, alpha));
        applyPaints();
    }

    private void applyPaints() {
        boolean forceRainbow = (colorMode == 6) || (colorMode == 0 && level == 5);
        for (int i = 0; i < GROUPS; i++) {
            int color;
            float aMul = (i == G_TICK) ? 1.0f : 0.85f;
            float wMul = (i == G_TICK) ? 1.35f : 1.0f;

            if (forceRainbow) {
                color = (i == G_TICK) ? 0xFFFFFF : RAINBOW_COLORS[i % RAINBOW_COLORS.length];
            } else {
                switch (colorMode) {
                    case 1: // merah + biru (ala plastik)
                        color = (i % 2 == 0) ? 0xEF4444 : 0x3B82F6;
                        break;
                    case 2: color = 0x3B82F6; break;
                    case 3: color = 0xEF4444; break;
                    case 4: color = 0x000000; break;
                    case 5: color = 0xFFFFFF; break;
                    default: color = rgb; break;
                }
            }

            if (level == 4 && i != G_TICK) aMul *= 0.72f;
            if (level == 5 && i != G_TICK) aMul *= 0.78f;

            int alpha = Math.max(0, Math.min(255, Math.round(baseAlpha * aMul)));
            paints[i].setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)));
            paints[i].setStrokeWidth(Math.max(0.8f, baseWidth * wMul));
        }
    }

    private void add(int group, float u1, float v1, float u2, float v2) {
        if (group < 0 || group >= GROUPS) return;
        int n = lengths[group];
        if (n + 4 > lines[group].length) {
            lines[group] = Arrays.copyOf(lines[group], Math.max(lines[group].length * 2, n + 4));
        }
        float[] a = lines[group];
        if (landscape) {
            a[n] = left + u1 / TABLE_U * width;
            a[n + 1] = top + v1 / TABLE_V * height;
            a[n + 2] = left + u2 / TABLE_U * width;
            a[n + 3] = top + v2 / TABLE_V * height;
        } else {
            a[n] = left + v1 / TABLE_V * width;
            a[n + 1] = top + u1 / TABLE_U * height;
            a[n + 2] = left + v2 / TABLE_V * width;
            a[n + 3] = top + u2 / TABLE_U * height;
        }
        lengths[group] = n + 4;
    }

    private void addMirror(int group, float u, float v, float du, float dv) {
        float t = Float.POSITIVE_INFINITY;
        if (du > EPS) t = Math.min(t, (TABLE_U - u) / du);
        else if (du < -EPS) t = Math.min(t, -u / du);
        if (dv > EPS) t = Math.min(t, (TABLE_V - v) / dv);
        else if (dv < -EPS) t = Math.min(t, -v / dv);
        if (!Float.isFinite(t) || t <= EPS) return;

        float endU = Math.max(0f, Math.min(TABLE_U, u + du * t));
        float endV = Math.max(0f, Math.min(TABLE_V, v + dv * t));
        add(group, u, v, endU, endV);
    }

    private void drawTicks(boolean half) {
        float step = half ? 0.5f : 1f;
        for (float u = step; u < TABLE_U - EPS; u += step) {
            boolean isMain = Math.abs(u - Math.round(u)) < EPS;
            float f = isMain ? 1f : 0.5f;
            add(G_TICK, u, 0f, u, tickV * f);
            add(G_TICK, u, TABLE_V, u, TABLE_V - tickV * f);
        }
        for (float v = step; v < TABLE_V - EPS; v += step) {
            boolean isMain = Math.abs(v - Math.round(v)) < EPS;
            float f = isMain ? 1f : 0.5f;
            add(G_TICK, 0f, v, tickU * f, v);
            add(G_TICK, TABLE_U, v, TABLE_U - tickU * f, v);
        }
    }

    // STK1: Plastik klasik (grid lurus + silang simetris antar diamond)
    private void buildClassicPlastic() {
        drawTicks(false);
        for (int i = 1; i < 8; i++) add(G_E, i, 0f, i, TABLE_V);
        for (int j = 1; j < 4; j++) add(G_F, 0f, j, TABLE_U, j);

        // silang simetris step 2 & step 3 ala plastik 8 ball pool
        for (int i = 0; i <= 8; i++) {
            if (i + 2 <= 8) {
                add(G_A, i, 0f, i + 2, TABLE_V);
                add(G_B, i, TABLE_V, i + 2, 0f);
            }
            if (i + 3 <= 8) {
                add(G_C, i, 0f, i + 3, TABLE_V);
                add(G_D, i, TABLE_V, i + 3, 0f);
            }
        }
        for (int j = 1; j < 4; j++) {
            add(G_A, 0f, j, 2f, 0f);
            add(G_A, 0f, j, 2f, TABLE_V);
            add(G_B, TABLE_U, j, TABLE_U - 2f, 0f);
            add(G_B, TABLE_U, j, TABLE_U - 2f, TABLE_V);
        }
    }

    // STK2: Diamond 1 pantul ringan (cepat dibaca)
    private void buildLightBank() {
        drawTicks(false);
        for (int i = 1; i < 8; i++) {
            if (i == 4) continue;
            add(G_A, i, 0f, 0f, TABLE_V);
            add(G_B, i, 0f, TABLE_U, TABLE_V);
            add(G_C, i, TABLE_V, 0f, 0f);
            add(G_D, i, TABLE_V, TABLE_U, 0f);
        }
    }

    // STK3: Kisi + V 1 pantul merata
    private void buildGridV() {
        drawTicks(false);
        for (int i = 1; i < 8; i++) add(G_F, i, 0f, i, TABLE_V);
        for (int j = 1; j < 4; j++) add(G_F, 0f, j, TABLE_U, j);

        for (int i = 1; i < 8; i++) {
            if (i == 4) continue;
            add(G_D, i, 0f, 4f, TABLE_V);
            add(G_E, i, TABLE_V, 4f, 0f);
            addMirror(G_A, i, 0f, -(4f - i), TABLE_V);
            addMirror(G_B, i, TABLE_V, -(4f - i), -TABLE_V);
        }
        for (int j = 1; j < 4; j++) {
            add(G_C, 0f, j, TABLE_U, 0f);
            add(G_C, 0f, j, TABLE_U, TABLE_V);
            add(G_A, TABLE_U, j, 0f, 0f);
            add(G_A, TABLE_U, j, 0f, TABLE_V);
        }
    }

    // STK4 & STK5: Jaring 1 pantul rapat dari diamond & setengah diamond
    private void buildDenseMirror(boolean includeMidSide) {
        drawTicks(true);
        // rel panjang
        for (int rail = 0; rail < 2; rail++) {
            float v = rail == 0 ? 0f : TABLE_V;
            for (int k = 1; k < 16; k++) {
                if (k == 8) continue;
                float u = k * 0.5f;
                for (int p = 0; p < POCKETS.length; p++) {
                    float pu = POCKETS[p][0], pv = POCKETS[p][1];
                    if (Math.abs(pv - v) < EPS) continue;
                    if (!includeMidSide && (p == 1 || p == 4)) continue;
                    float dx = pu - u, dy = pv - v;
                    int grp = p % 6;
                    add(grp, u, v, pu, pv);
                    addMirror(grp, u, v, -dx, dy);
                }
            }
        }
        // rel pendek
        for (int rail = 0; rail < 2; rail++) {
            float u = rail == 0 ? 0f : TABLE_U;
            for (int k = 1; k < 8; k++) {
                float v = k * 0.5f;
                for (int p = 0; p < POCKETS.length; p++) {
                    float pu = POCKETS[p][0], pv = POCKETS[p][1];
                    if (Math.abs(pu - u) < EPS) continue;
                    if (!includeMidSide && (p == 1 || p == 4)) continue;
                    float dx = pu - u, dy = pv - v;
                    int grp = (p + 2) % 6;
                    add(grp, u, v, pu, pv);
                    addMirror(grp, u, v, dx, -dy);
                }
            }
        }
    }

    private void build(float l, float t, float r, float b) {
        for (int i = 0; i < GROUPS; i++) lengths[i] = 0;
        left = l;
        top = t;
        width = r - l;
        height = b - t;
        landscape = width >= height;

        float pxU = landscape ? width / TABLE_U : height / TABLE_U;
        float pxV = landscape ? height / TABLE_V : width / TABLE_V;
        float tick = Math.max(8f, Math.min(width, height) * 0.035f);
        tickU = tick / pxU;
        tickV = tick / pxV;

        switch (level) {
            case 1: buildClassicPlastic(); break;
            case 2: buildLightBank(); break;
            case 3: buildGridV(); break;
            case 4: buildDenseMirror(false); break;
            case 5: buildDenseMirror(true); break;
        }

        builtLevel = level;
        oldL = l; oldT = t; oldR = r; oldB = b;
        applyPaints();
    }

    public void draw(Canvas canvas, RectF box) {
        if (canvas == null || box == null || level <= 0 || box.width() <= 10f || box.height() <= 10f) {
            return;
        }
        if (builtLevel != level || box.left != oldL || box.top != oldT || box.right != oldR || box.bottom != oldB) {
            build(box.left, box.top, box.right, box.bottom);
        }
        for (int i = 0; i < GROUPS; i++) {
            if (lengths[i] > 0) {
                canvas.drawLines(lines[i], 0, lengths[i], paints[i]);
            }
        }
    }
}