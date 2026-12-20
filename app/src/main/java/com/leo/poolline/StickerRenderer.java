package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Arrays;

/**
 * Renderer Sticker 8 Ball Pool (STK1..STK5):
 *   STK1..STK4 : bertahap makin banyak jalur 1 pantul (dari sedikit -> rapat)
 *                agar mudah membayangkan sudut pantulan dari berbagai posisi bola.
 *   STK5       : kipas garis menuju tiap lubang dari berbagai posisi/titik di meja
 *                untuk membantu membayangkan jalur bola masuk ke lubang.
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    private static final float TABLE_U = 8f;
    private static final float TABLE_V = 4f;
    private static final float EPS = 0.00001f;

    // 0 = garis utama/pantul, 1 = garis sekunder/lebih halus, 2 = tanda titik (tick) di tepi meja
    private static final int G_PRIMARY = 0;
    private static final int G_SECONDARY = 1;
    private static final int G_TICK = 2;
    private static final int GROUPS = 3;

    // 4 lubang sudut + 2 lubang tengah rel panjang
    private static final float[][] POCKETS = {
            {0f, 0f}, {8f, 0f},
            {0f, 4f}, {8f, 4f},
            {4f, 0f}, {4f, 4f}
    };

    private final Paint[] paints = new Paint[GROUPS];
    private final float[][] lines = new float[GROUPS][];
    private final int[] lengths = new int[GROUPS];

    private int level = 0;
    private int rgb = 0x00FF99;
    private int colorMode = 0;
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
            lines[i] = new float[512];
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
        int c1, c2, cTick;
        switch (colorMode) {
            case 1: // merah + biru
                c1 = 0x3B82F6;
                c2 = 0xEF4444;
                cTick = 0xFFFFFF;
                break;
            case 2:
                c1 = c2 = cTick = 0x3B82F6;
                break;
            case 3:
                c1 = c2 = cTick = 0xEF4444;
                break;
            case 4:
                c1 = c2 = cTick = 0x000000;
                break;
            case 5:
                c1 = c2 = cTick = 0xFFFFFF;
                break;
            case 6:
                c1 = 0x00E676;
                c2 = 0xFFEA00;
                cTick = 0x00E5FF;
                break;
            default:
                c1 = c2 = cTick = rgb;
                break;
        }

        // Semakin banyak garis (STK1 -> STK4), transparansi makin lembut agar tetap enak dilihat
        float densityMul = 1.0f;
        if (level == 2) densityMul = 0.85f;
        else if (level == 3) densityMul = 0.68f;
        else if (level == 4) densityMul = 0.52f;
        else if (level == 5) densityMul = 0.72f;

        setPaint(G_PRIMARY, c1, 0.90f * densityMul, 1.00f);
        setPaint(G_SECONDARY, c2, 0.62f * densityMul, 0.78f);
        setPaint(G_TICK, cTick, 1.00f, 1.30f);
    }

    private void setPaint(int group, int color, float alphaFactor, float widthFactor) {
        int a = Math.max(0, Math.min(255, Math.round(baseAlpha * alphaFactor)));
        paints[group].setColor(Color.argb(a, Color.red(color), Color.green(color), Color.blue(color)));
        paints[group].setStrokeWidth(Math.max(0.8f, baseWidth * widthFactor));
    }

    private void add(int group, float u1, float v1, float u2, float v2) {
        if (group < 0 || group >= GROUPS) return;
        int n = lengths[group];
        if (n + 4 > lines[group].length) {
            lines[group] = Arrays.copyOf(lines[group], Math.max(lines[group].length * 2, n + 4));
        }
        float[] a = lines[group];
        if (landscape) {
            a[n]     = left + u1 / TABLE_U * width;
            a[n + 1] = top + v1 / TABLE_V * height;
            a[n + 2] = left + u2 / TABLE_U * width;
            a[n + 3] = top + v2 / TABLE_V * height;
        } else {
            a[n]     = left + v1 / TABLE_V * width;
            a[n + 1] = top + u1 / TABLE_U * height;
            a[n + 2] = left + v2 / TABLE_V * width;
            a[n + 3] = top + u2 / TABLE_U * height;
        }
        lengths[group] = n + 4;
    }

    // Hitung 1 pantulan (dari titik (u,v) ke arah (du,dv) sampai menyentuh rel lain di dalam meja)
    private void addOneBounce(int group, float u, float v, float du, float dv) {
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

    private void addRailTicks(float step, boolean includeHalfMarks) {
        for (float u = step; u < TABLE_U - EPS; u += step) {
            boolean mainMark = !includeHalfMarks || Math.abs(u - Math.round(u)) < EPS;
            float f = mainMark ? 1.0f : 0.5f;
            add(G_TICK, u, 0f, u, tickV * f);
            add(G_TICK, u, TABLE_V, u, TABLE_V - tickV * f);
        }
        for (float v = step; v < TABLE_V - EPS; v += step) {
            boolean mainMark = !includeHalfMarks || Math.abs(v - Math.round(v)) < EPS;
            float f = mainMark ? 1.0f : 0.5f;
            add(G_TICK, 0f, v, tickU * f, v);
            add(G_TICK, TABLE_U, v, TABLE_U - tickU * f, v);
        }
    }

    // STK1..STK4: khusus 1 pantulan, makin tinggi level makin banyak titik & bayangan arah
    private void buildOneBankLevel(int lv) {
        boolean halfStep = lv >= 3;
        boolean quarterStep = lv >= 4;
        float step = quarterStep ? 0.5f : 1.0f;
        addRailTicks(step, halfStep);

        // Titik-titik pada rel panjang (v = 0 dan v = TABLE_V)
        int longSteps = quarterStep ? 16 : (halfStep ? 16 : 8);
        float longInc = TABLE_U / longSteps;
        for (int rail = 0; rail < 2; rail++) {
            float v = rail == 0 ? 0f : TABLE_V;
            float dirY = (rail == 0) ? 1f : -1f; // pantul ke dalam meja

            for (int i = 1; i < longSteps; i++) {
                float u = i * longInc;
                boolean isMainDiamond = Math.abs(u - Math.round(u)) < EPS;
                boolean isHalfDiamond = !isMainDiamond && Math.abs(u * 2f - Math.round(u * 2f)) < EPS;

                if (lv == 1 && !isMainDiamond) continue;
                if (lv == 2 && !isMainDiamond && !isHalfDiamond) continue;

                int grp = isMainDiamond ? G_PRIMARY : G_SECONDARY;

                // Bayangan sudut pantulan 1 sisi ke kiri & ke kanan
                int fanCount = (lv == 1) ? 2 : (lv == 2 ? 3 : 4);
                for (int f = 1; f <= fanCount; f++) {
                    float spread = f * (lv >= 3 ? 0.85f : 1.15f);
                    addOneBounce(grp, u, v, -spread, dirY * TABLE_V);
                    addOneBounce(grp, u, v,  spread, dirY * TABLE_V);
                }
            }
        }

        // Titik-titik pada rel pendek (u = 0 dan u = TABLE_U)
        int shortSteps = quarterStep ? 8 : (halfStep ? 8 : 4);
        float shortInc = TABLE_V / shortSteps;
        for (int rail = 0; rail < 2; rail++) {
            float u = rail == 0 ? 0f : TABLE_U;
            float dirX = (rail == 0) ? 1f : -1f; // pantul ke dalam meja

            for (int j = 1; j < shortSteps; j++) {
                float v = j * shortInc;
                boolean isMainDiamond = Math.abs(v - Math.round(v)) < EPS;
                boolean isHalfDiamond = !isMainDiamond && Math.abs(v * 2f - Math.round(v * 2f)) < EPS;

                if (lv == 1 && !isMainDiamond) continue;
                if (lv == 2 && !isMainDiamond && !isHalfDiamond) continue;

                int grp = isMainDiamond ? G_PRIMARY : G_SECONDARY;

                int fanCount = (lv == 1) ? 2 : (lv == 2 ? 3 : 4);
                for (int f = 1; f <= fanCount; f++) {
                    float spread = f * (lv >= 3 ? 0.85f : 1.15f);
                    addOneBounce(grp, u, v, dirX * TABLE_U, -spread);
                    addOneBounce(grp, u, v, dirX * TABLE_U,  spread);
                }
            }
        }
    }

    // STK5: Garis bola masuk — tiap lubang dikasih kipas garis dari berbagai titik di meja
    private void buildPocketAimingLines() {
        addRailTicks(1.0f, true);

        // Titik-titik acuan posisi bola di sepanjang rel & grid dalam meja
        for (int p = 0; p < POCKETS.length; p++) {
            float pu = POCKETS[p][0];
            float pv = POCKETS[p][1];
            boolean isCorner = p < 4;
            int grp = isCorner ? G_PRIMARY : G_SECONDARY;

            // Kipas dari titik-titik di rel seberang & rel samping menuju lubang (pu, pv)
            for (int k = 1; k < 16; k++) {
                float u = k * 0.5f;
                if (Math.abs(u - pu) > EPS || Math.abs(0f - pv) > EPS) {
                    add(grp, u, 0f, pu, pv);
                }
                if (Math.abs(u - pu) > EPS || Math.abs(TABLE_V - pv) > EPS) {
                    add(grp, u, TABLE_V, pu, pv);
                }
            }
            for (int k = 1; k < 8; k++) {
                float v = k * 0.5f;
                if (Math.abs(0f - pu) > EPS || Math.abs(v - pv) > EPS) {
                    add(G_SECONDARY, 0f, v, pu, pv);
                }
                if (Math.abs(TABLE_U - pu) > EPS || Math.abs(v - pv) > EPS) {
                    add(G_SECONDARY, TABLE_U, v, pu, pv);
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

        if (level >= 1 && level <= 4) {
            buildOneBankLevel(level);
        } else if (level == 5) {
            buildPocketAimingLines();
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