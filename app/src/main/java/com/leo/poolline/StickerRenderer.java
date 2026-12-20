package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Arrays;

/**
 * StickerRenderer (STK1..STK5):
 *   STK1..STK4 : 1 pantulan merata di semua sisi (atas, bawah, kiri, kanan),
 *                bertahap makin banyak jalur pantulan agar mudah membayangkan
 *                arah bola dari berbagai posisi.
 *   STK5       : garis bola masuk penuh ke 6 lubang dari berbagai titik meja.
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    private static final float TABLE_U = 8f;
    private static final float TABLE_V = 4f;
    private static final float EPS = 0.00001f;

    private static final int GROUPS = 6;
    private static final int G_TICK = 5;

    private static final int[] PALETTE_RAINBOW = {
            0x00E5FF, // cyan
            0xFFEA00, // kuning
            0xFF4081, // magenta
            0x00E676, // hijau
            0x2979FF  // biru
    };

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
        float densityFade = 1.0f;
        if (level == 2) densityFade = 0.86f;
        else if (level == 3) densityFade = 0.72f;
        else if (level == 4) densityFade = 0.56f;
        else if (level == 5) densityFade = 0.76f;

        for (int i = 0; i < GROUPS; i++) {
            int col;
            if (i == G_TICK) {
                col = (colorMode == 4) ? 0x000000 : ((colorMode == 5) ? 0xFFFFFF : ((colorMode == 0) ? rgb : 0xFFFFFF));
            } else if (colorMode == 6) {
                col = PALETTE_RAINBOW[i % PALETTE_RAINBOW.length];
            } else if (colorMode == 1) {
                col = (i % 2 == 0) ? 0xEF4444 : 0x3B82F6;
            } else if (colorMode == 2) {
                col = 0x3B82F6;
            } else if (colorMode == 3) {
                col = 0xEF4444;
            } else if (colorMode == 4) {
                col = 0x000000;
            } else if (colorMode == 5) {
                col = 0xFFFFFF;
            } else {
                col = rgb;
            }

            float aMul = (i == G_TICK) ? 1.0f : (0.95f - (i % 3) * 0.12f) * densityFade;
            float wMul = (i == G_TICK) ? 1.30f : ((i % 2 == 0) ? 1.05f : 0.85f);

            int alpha = Math.max(0, Math.min(255, Math.round(baseAlpha * aMul)));
            paints[i].setColor(Color.argb(alpha, Color.red(col), Color.green(col), Color.blue(col)));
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

    // Menggambar 1 pantulan (garis datang ke titik rel + garis pantulan 1 sisi) dengan warna grup yang sama
    private void addConnectedBounce(int group, float startU, float startV, float hitU, float hitV, float outDu, float outDv) {
        add(group, startU, startV, hitU, hitV);

        float t = Float.POSITIVE_INFINITY;
        if (outDu > EPS) t = Math.min(t, (TABLE_U - hitU) / outDu);
        else if (outDu < -EPS) t = Math.min(t, -hitU / outDu);

        if (outDv > EPS) t = Math.min(t, (TABLE_V - hitV) / outDv);
        else if (outDv < -EPS) t = Math.min(t, -hitV / outDv);

        if (!Float.isFinite(t) || t <= EPS) return;

        float endU = Math.max(0f, Math.min(TABLE_U, hitU + outDu * t));
        float endV = Math.max(0f, Math.min(TABLE_V, hitV + outDv * t));
        add(group, hitU, hitV, endU, endV);
    }

    private void addTicks(boolean half) {
        float step = half ? 0.5f : 1.0f;
        for (float u = step; u < TABLE_U - EPS; u += step) {
            boolean main = !half || Math.abs(u - Math.round(u)) < EPS;
            float f = main ? 1.0f : 0.5f;
            add(G_TICK, u, 0f, u, tickV * f);
            add(G_TICK, u, TABLE_V, u, TABLE_V - tickV * f);
        }
        for (float v = step; v < TABLE_V - EPS; v += step) {
            boolean main = !half || Math.abs(v - Math.round(v)) < EPS;
            float f = main ? 1.0f : 0.5f;
            add(G_TICK, 0f, v, tickU * f, v);
            add(G_TICK, TABLE_U, v, TABLE_U - tickU * f, v);
        }
    }

    // Menambah kipas 1 pantulan yang setara di keempat sisi rel dari titik-titik pada grid langkah `step`
    private void addBalancedOneBankPass(float step, int maxRaysPerSide, float spreadScale, int groupOffset) {
        for (float u = step; u < TABLE_U - EPS; u += step) {
            int gTop = (groupOffset + Math.round(u / step)) % 5;
            int gBot = (groupOffset + Math.round(u / step) + 1) % 5;

            for (int r = 1; r <= maxRaysPerSide; r++) {
                float sx = r * spreadScale;
                float startULeft = Math.max(0f, u - sx * 0.6f);
                float startURight = Math.min(TABLE_U, u + sx * 0.6f);

                // Rel atas (v = 0) -> pantul ke dalam (dy = +TABLE_V)
                addConnectedBounce(gTop, startULeft, TABLE_V * 0.5f, u, 0f, -sx, TABLE_V);
                addConnectedBounce(gTop, startURight, TABLE_V * 0.5f, u, 0f,  sx, TABLE_V);

                // Rel bawah (v = TABLE_V) -> pantul ke dalam (dy = -TABLE_V)
                addConnectedBounce(gBot, startULeft, TABLE_V * 0.5f, u, TABLE_V, -sx, -TABLE_V);
                addConnectedBounce(gBot, startURight, TABLE_V * 0.5f, u, TABLE_V,  sx, -TABLE_V);
            }
        }

        for (float v = step; v < TABLE_V - EPS; v += step) {
            int gLeft = (groupOffset + Math.round(v / step) + 2) % 5;
            int gRight = (groupOffset + Math.round(v / step) + 3) % 5;

            for (int r = 1; r <= maxRaysPerSide; r++) {
                float sy = r * spreadScale * 0.65f;
                float startVTop = Math.max(0f, v - sy * 0.6f);
                float startVBot = Math.min(TABLE_V, v + sy * 0.6f);

                // Rel kiri (u = 0) -> pantul ke dalam (dx = +TABLE_U)
                addConnectedBounce(gLeft, TABLE_U * 0.5f, startVTop, 0f, v, TABLE_U, -sy);
                addConnectedBounce(gLeft, TABLE_U * 0.5f, startVBot, 0f, v, TABLE_U,  sy);

                // Rel kanan (u = TABLE_U) -> pantul ke dalam (dx = -TABLE_U)
                addConnectedBounce(gRight, TABLE_U * 0.5f, startVTop, TABLE_U, v, -TABLE_U, -sy);
                addConnectedBounce(gRight, TABLE_U * 0.5f, startVBot, TABLE_U, v, -TABLE_U,  sy);
            }
        }
    }

    // STK1..STK4: setara 4 sisi, makin tinggi level makin kaya sudut & titik pantulan 1 sisi
    private void buildOneBankProgressive(int lv) {
        addTicks(lv >= 3);

        // STK1: fondasi 1 pantulan yang setara di semua sisi (titik utama step 1.0)
        addBalancedOneBankPass(1.0f, 2, 1.35f, 0);

        // STK2: ditambah variasi sudut lebih lebar & titik tengah
        if (lv >= 2) {
            addBalancedOneBankPass(1.0f, 4, 1.85f, 1);
        }

        // STK3: ditambah titik setengah-diamond (step 0.5)
        if (lv >= 3) {
            addBalancedOneBankPass(0.5f, 2, 1.25f, 2);
        }

        // STK4: diperkaya lagi sudut 1 pantul pada titik setengah-diamond
        if (lv >= 4) {
            addBalancedOneBankPass(0.5f, 4, 1.75f, 3);
        }
    }

    // STK5: garis bola masuk penuh ke 6 lubang dari berbagai titik meja (tidak ada area kosong)
    private void buildPocketEntryFull() {
        addTicks(true);

        for (int i = 1; i < 8; i++) {
            add(3, i, 0f, i, TABLE_V);
        }
        for (int j = 1; j < 4; j++) {
            add(4, 0f, j, TABLE_U, j);
        }

        for (int p = 0; p < POCKETS.length; p++) {
            float pu = POCKETS[p][0];
            float pv = POCKETS[p][1];
            int grp = p % 5;

            for (int k = 0; k <= 16; k++) {
                float u = k * 0.5f;
                if (Math.hypot(u - pu, 0f - pv) > EPS) {
                    add(grp, u, 0f, pu, pv);
                }
                if (Math.hypot(u - pu, TABLE_V - pv) > EPS) {
                    add(grp, u, TABLE_V, pu, pv);
                }
            }
            for (int k = 0; k <= 8; k++) {
                float v = k * 0.5f;
                if (Math.hypot(0f - pu, v - pv) > EPS) {
                    add(grp, 0f, v, pu, pv);
                }
                if (Math.hypot(TABLE_U - pu, v - pv) > EPS) {
                    add(grp, TABLE_U, v, pu, pv);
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
            buildOneBankProgressive(level);
        } else if (level == 5) {
            buildPocketEntryFull();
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