package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Arrays;

/**
 * STK baru - 8 Ball Pool.
 * Panduan diamond, jalur langsung, dan satu pantulan.
 *
 * Level 0: mati
 * Level 1: diamond utama
 * Level 2: diamond utama + pantulan
 * Level 3: diamond utama + titik menengah
 * Level 4: diamond utama + titik menengah + pantulan
 * Level 5: seluruh titik dan jalur pantulan
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    private static final float TABLE_U = 8f;
    private static final float TABLE_V = 4f;
    private static final float EPS = 0.00001f;

    private static final int MIRROR = 0;
    private static final int DIRECT = 1;
    private static final int TICK = 2;
    private static final int GROUPS = 3;

    private static final float[][] POCKETS = {
        {0f, 0f}, {4f, 0f}, {8f, 0f},
        {0f, 4f}, {4f, 4f}, {8f, 4f}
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
            lines[i] = new float[256];
        }
        applyPaints();
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int value) {
        level = Math.max(0, Math.min(MAX_LEVEL, value));
        builtLevel = -1;
        applyPaints();
    }

    public void cycleLevel() {
        setLevel((level + 1) % (MAX_LEVEL + 1));
    }

    public boolean isEnabled() {
        return level > 0;
    }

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
        colorMode = Math.max(0, Math.min(5, mode));
        baseWidth = Math.max(1, Math.min(10, widthSteps)) * 0.5f;
        baseAlpha = Math.max(20, Math.min(255, alpha));
        applyPaints();
    }

    private void applyPaints() {
        int directColor;
        int mirrorColor;

        switch (colorMode) {
            case 1:
                directColor = 0x3B82F6;
                mirrorColor = 0xEF4444;
                break;
            case 2:
                directColor = mirrorColor = 0x3B82F6;
                break;
            case 3:
                directColor = mirrorColor = 0xEF4444;
                break;
            case 4:
                directColor = mirrorColor = 0x000000;
                break;
            case 5:
                directColor = mirrorColor = 0xFFFFFF;
                break;
            default:
                directColor = mirrorColor = rgb;
                break;
        }

        setPaint(MIRROR, mirrorColor, 0.72f, 1.0f);
        setPaint(DIRECT, directColor, 0.88f, 0.85f);
        setPaint(TICK, directColor, 1.0f, 1.35f);
    }

    private void setPaint(int group, int color, float alphaFactor,
                          float widthFactor) {
        int alpha = Math.max(0, Math.min(255,
            Math.round(baseAlpha * alphaFactor)));

        paints[group].setColor(Color.argb(
            alpha,
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        ));

        paints[group].setStrokeWidth(
            Math.max(0.8f, baseWidth * widthFactor)
        );
    }

    private void add(int group, float u1, float v1,
                     float u2, float v2) {
        if (group < 0 || group >= GROUPS) return;

        int n = lengths[group];

        if (n + 4 > lines[group].length) {
            lines[group] = Arrays.copyOf(
                lines[group],
                Math.max(lines[group].length * 2, n + 4)
            );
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

    private void addMirror(float u, float v,
                           float du, float dv) {
        float t = Float.POSITIVE_INFINITY;

        if (du > EPS) {
            t = Math.min(t, (TABLE_U - u) / du);
        } else if (du < -EPS) {
            t = Math.min(t, -u / du);
        }

        if (dv > EPS) {
            t = Math.min(t, (TABLE_V - v) / dv);
        } else if (dv < -EPS) {
            t = Math.min(t, -v / dv);
        }

        if (!Float.isFinite(t) || t <= EPS) return;

        float endU = u + du * t;
        float endV = v + dv * t;

        endU = Math.max(0f, Math.min(TABLE_U, endU));
        endV = Math.max(0f, Math.min(TABLE_V, endV));

        add(MIRROR, u, v, endU, endV);
    }

    private boolean directEnabled(int tier) {
        if (tier == 0) return level >= 1;
        if (tier == 1) return level >= 3;
        return level >= 5;
    }

    private boolean mirrorEnabled(int tier) {
        if (tier == 0) return level >= 2;
        if (tier == 1) return level >= 4;
        return level >= 5;
    }

    private static int tierOf(int index) {
        if ((index & 3) == 0) return 0;
        if ((index & 1) == 0) return 1;
        return 2;
    }

    private void drawRailPoint(float u, float v,
                               boolean longRail, int tier) {
        if (!directEnabled(tier)) return;

        float tickFactor = tier == 0 ? 1f :
                           tier == 1 ? 0.55f : 0.30f;

        if (longRail) {
            float sign = v == 0f ? 1f : -1f;
            add(TICK, u, v, u,
                v + sign * tickV * tickFactor);
        } else {
            float sign = u == 0f ? 1f : -1f;
            add(TICK, u, v,
                u + sign * tickU * tickFactor, v);
        }

        boolean mirror = mirrorEnabled(tier);

        for (float[] pocket : POCKETS) {
            float pu = pocket[0];
            float pv = pocket[1];

            if (longRail ? Math.abs(pv - v) < EPS :
                           Math.abs(pu - u) < EPS) {
                continue;
            }

            float dx = pu - u;
            float dy = pv - v;

            add(DIRECT, u, v, pu, pv);

            if (!mirror) continue;

            float du = longRail ? -dx : dx;
            float dv = longRail ? dy : -dy;

            addMirror(u, v, du, dv);
        }
    }

    private void build(float l, float t, float r, float b) {
        for (int i = 0; i < GROUPS; i++) {
            lengths[i] = 0;
        }

        left = l;
        top = t;
        width = r - l;
        height = b - t;

        landscape = width >= height;

        float pxU = landscape ? width / TABLE_U : height / TABLE_U;
        float pxV = landscape ? height / TABLE_V : width / TABLE_V;

        float tick = Math.max(8f,
            Math.min(width, height) * 0.035f);

        tickU = tick / pxU;
        tickV = tick / pxV;

        for (int rail = 0; rail < 2; rail++) {
            float v = rail == 0 ? 0f : TABLE_V;

            for (int k = 1; k < 32; k++) {
                if (k == 16) continue;

                drawRailPoint(
                    k * 0.25f,
                    v,
                    true,
                    tierOf(k)
                );
            }
        }

        for (int rail = 0; rail < 2; rail++) {
            float u = rail == 0 ? 0f : TABLE_U;

            for (int k = 1; k < 16; k++) {
                drawRailPoint(
                    u,
                    k * 0.25f,
                    false,
                    tierOf(k)
                );
            }
        }

        builtLevel = level;
        oldL = l;
        oldT = t;
        oldR = r;
        oldB = b;
    }

    public void draw(Canvas canvas, RectF box) {
        if (canvas == null || box == null ||
            level <= 0 ||
            box.width() <= 10f ||
            box.height() <= 10f) {
            return;
        }

        if (builtLevel != level ||
            box.left != oldL ||
            box.top != oldT ||
            box.right != oldR ||
            box.bottom != oldB) {
            build(box.left, box.top, box.right, box.bottom);
        }

        for (int i = 0; i < GROUPS; i++) {
            if (lengths[i] > 0) {
                canvas.drawLines(
                    lines[i],
                    0,
                    lengths[i],
                    paints[i]
                );
            }
        }
    }
}