package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Pola plastik bantu 8 Ball Pool berbasis diamond system, 6 level kerapatan.
 *
 * Dari tiap titik di rel (diamond, setengah-diamond, seperempat-diamond) digambar:
 *  - garis LANGSUNG ke lubang (kipas ke tiap lubang),
 *  - garis CERMIN (bentuk V): arah yang sama dipantulkan di rel itu,
 *  - lanjutan pantulan kedua dari garis cermin (level 5 ke atas).
 * Warna, ketebalan, dan transparansi bisa diatur lewat configure().
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 6;

    // perkiraan jumlah garis tiap level
    private static final int[] LINE_COUNT = {0, 60, 120, 200, 280, 410, 880};
    // sedikit meredup di level tinggi, tapi tidak sampai garis tambahan hilang
    private static final float[] LEVEL_MUL = {0f, 1.00f, 1.00f, 0.95f, 0.90f, 0.85f, 0.75f};

    private static final int G_CONT = 0, G_MIRROR = 1, G_FINE = 2, G_SIDE = 3, G_CORNER = 4, G_TICK = 5;
    private static final int GROUPS = 6;
    private static final float[] A_FACTOR = {0.50f, 0.80f, 0.65f, 0.80f, 1.00f, 1.00f};
    private static final float[] W_FACTOR = {0.65f, 0.80f, 0.75f, 0.90f, 1.00f, 1.40f};

    // tingkat titik: 0 = diamond, 1 = setengah, 2 = seperempat
    private static final int[] DIRECT_LV = {1, 3, 6};
    private static final int[] MIRROR_LV = {2, 4, 6};
    private static final float[] TICK_F = {1.00f, 0.55f, 0.30f};

    // Meja kanonik: u = sumbu rel panjang (0..8 diamond), v = sumbu rel pendek (0..4 diamond)
    private static final float TU = 8f, TV = 4f;
    private static final float INF = 1e9f;
    // 4 lubang sudut, lalu 2 lubang tengah rel panjang
    private static final float[][] POCKET = {{0, 0}, {8, 0}, {0, 4}, {8, 4}, {4, 0}, {4, 4}};

    private final Paint[] paints = new Paint[GROUPS];
    private final float[][] arr = {
            new float[1280], new float[1280], new float[1024],
            new float[400], new float[400], new float[400]
    };
    private final int[] len = new int[GROUPS];

    private int level = 0;
    private int rgb = 0x00FF99;
    private int colorMode = 0;      // 0 ikut garis utama, 1 merah+biru, 2 biru, 3 merah, 4 hitam, 5 putih
    private float baseWidth = 1.5f; // px
    private int baseAlpha = 160;    // 0..255

    private int builtLevel = -1;
    private float cL, cT, cR, cB;

    // parameter pemetaan meja kanonik ke layar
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

    /** mati -> 1 -> 2 -> ... -> MAX_LEVEL -> mati */
    public void cycleLevel() {
        setLevel((level + 1) % (MAX_LEVEL + 1));
    }

    public int getLineCount() { return LINE_COUNT[level]; }

    public boolean isEnabled() { return level > 0; }

    public void setEnabled(boolean en) {
        setLevel(en ? (level > 0 ? level : 2) : 0);
    }

    public void syncWithPrimaryColor(int primaryColor) {
        int c = primaryColor & 0x00FFFFFF;
        if (c == rgb) return;
        rgb = c;
        applyPaints();
    }

    /** colorMode 0..5, widthSteps 1..10 (x0.5 px), alpha 20..255 */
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
            int c = (i == G_CONT || i == G_MIRROR) ? mir : dir;
            int a = (i == G_TICK) ? Math.max(120, baseAlpha) : (int) (baseAlpha * A_FACTOR[i] * m);
            a = Math.max(0, Math.min(255, a));
            paints[i].setColor(Color.argb(a, (c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF));
            float w = baseWidth * W_FACTOR[i];
            paints[i].setStrokeWidth(i == G_TICK ? Math.max(2f, w) : Math.max(0.8f, w));
        }
    }

    // Tambah garis (koordinat meja kanonik) ke grup g, langsung dipetakan ke layar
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

    // Panjang parameter sampai sinar (u,v)+t*(du,dv) keluar dari meja
    private static float exitT(float u, float v, float du, float dv) {
        float tu = INF, tv = INF;
        if (du > 1e-6f) tu = (TU - u) / du; else if (du < -1e-6f) tu = -u / du;
        if (dv > 1e-6f) tv = (TV - v) / dv; else if (dv < -1e-6f) tv = -v / dv;
        return Math.min(tu, tv);
    }

    // Garis cermin dari titik rel, dan (level 5+) lanjutan pantulan keduanya
    private void mirrorArm(float u, float v, float mu, float mv) {
        float t1 = exitT(u, v, mu, mv);
        if (t1 >= INF || t1 <= 1e-5f) return;
        float eu = u + mu * t1, ev = v + mv * t1;
        add(G_MIRROR, u, v, eu, ev);
        if (level < 5) return;

        // rel mana yang kena? sudut meja dilewati
        float tu = INF, tv = INF;
        if (mu > 1e-6f) tu = (TU - u) / mu; else if (mu < -1e-6f) tu = -u / mu;
        if (mv > 1e-6f) tv = (TV - v) / mv; else if (mv < -1e-6f) tv = -v / mv;
        if (Math.abs(tu - tv) < 1e-4f) return;

        float nu = mu, nv = mv;
        if (tu < tv) nu = -mu; else nv = -mv;
        float t2 = exitT(eu, ev, nu, nv);
        if (t2 >= INF || t2 <= 1e-5f) return;
        add(G_CONT, eu, ev, eu + nu * t2, ev + nv * t2);
    }

    // Satu titik di rel: tanda, garis langsung ke lubang, dan garis cerminnya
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
            if (onLongRail ? pv == v : pu == u) continue; // lubang di rel yang sama
            float dx = pu - u, dy = pv - v;
            add(tier > 0 ? G_FINE : (p < 4 ? G_CORNER : G_SIDE), u, v, pu, pv);
            if (!wantMirror) continue;
            if (onLongRail ? Math.abs(dx) < 1e-4f : Math.abs(dy) < 1e-4f) continue;
            mirrorArm(u, v, onLongRail ? -dx : dx, onLongRail ? dy : -dy);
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

        // rel panjang (v = 0 dan v = 4): titik tiap seperempat diamond, tengah = lubang
        for (int rail = 0; rail < 2; rail++) {
            float v = rail == 0 ? 0f : TV;
            for (int k = 1; k <= 31; k++) {
                if (k == 16) continue;
                railPoint(k * 0.25f, v, true, tierOf(k));
            }
        }
        // rel pendek (u = 0 dan u = 8)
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