package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Pola plastik bantu 8 Ball Pool berbasis diamond system.
 *
 * Dari tiap titik di rel (diamond dan titik setengah-diamond) digambar:
 *  - garis LANGSUNG ke lubang (kipas ke tiap lubang),
 *  - garis CERMIN (bentuk V): arah yang sama dipantulkan di rel itu, jadi tahu
 *    dari mana bola harus datang agar pantulannya masuk ke lubang,
 *  - level 5: lanjutan pantulan kedua dari garis cermin.
 * Garis ke lubang sudut lebih tegas daripada ke lubang tengah. Warna ikut garis utama.
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    // perkiraan jumlah garis tiap level
    private static final int[] LINE_COUNT = {0, 60, 120, 200, 280, 410};
    private static final float[] ALPHA_MUL = {0f, 1.00f, 0.85f, 0.58f, 0.42f, 0.34f};

    private static final int A_CORNER = 95;
    private static final int A_SIDE = 72;
    private static final int A_MIRROR = 52;
    private static final int A_CONT = 30;
    private static final int A_TICK = 160;

    private static final int G_CONT = 0, G_MIRROR = 1, G_SIDE = 2, G_CORNER = 3, G_TICK = 4;

    // Meja kanonik: u = sumbu rel panjang (0..8 diamond), v = sumbu rel pendek (0..4 diamond)
    private static final float TU = 8f, TV = 4f;
    private static final float INF = 1e9f;
    // 4 lubang sudut, lalu 2 lubang tengah rel panjang
    private static final float[][] POCKET = {{0, 0}, {8, 0}, {0, 4}, {8, 4}, {4, 0}, {4, 4}};

    private final Paint[] paints = {
            newPaint(0.9f), newPaint(1.1f), newPaint(1.3f), newPaint(1.5f), newPaint(2.2f)
    };
    private final float[][] arr = {
            new float[560], new float[896], new float[560], new float[560], new float[176]
    };
    private final int[] len = new int[5];

    private int level = 0;
    private int rgb = 0x00FF99;

    private int builtLevel = -1;
    private float cL, cT, cR, cB;

    // parameter pemetaan meja kanonik ke layar
    private boolean land;
    private float bl, bt, bw, bh, tkU, tkV;

    private static Paint newPaint(float stroke) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        return p;
    }

    public StickerRenderer() {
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

    private void applyPaints() {
        float m = ALPHA_MUL[level];
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        paints[G_CORNER].setColor(Color.argb((int) (A_CORNER * m), r, g, b));
        paints[G_SIDE].setColor(Color.argb((int) (A_SIDE * m), r, g, b));
        paints[G_MIRROR].setColor(Color.argb((int) (A_MIRROR * m), r, g, b));
        paints[G_CONT].setColor(Color.argb((int) (A_CONT * m), r, g, b));
        paints[G_TICK].setColor(Color.argb(A_TICK, r, g, b));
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

    // Garis cermin dari titik rel, dan (level 5) lanjutan pantulan keduanya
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

    // Satu titik di rel: tanda diamond, garis langsung ke lubang, dan garis cerminnya
    private void railPoint(float u, float v, boolean onLongRail, boolean half) {
        if (half && level < 3) return;

        float tl = half ? 0.55f : 1f;
        if (onLongRail) {
            float s = v == 0f ? -1f : 1f;
            add(G_TICK, u, v, u, v + s * tkV * tl);
        } else {
            float s = u == 0f ? -1f : 1f;
            add(G_TICK, u, v, u + s * tkU * tl, v);
        }

        boolean wantMirror = level >= (half ? 4 : 2);
        for (int p = 0; p < 6; p++) {
            float pu = POCKET[p][0], pv = POCKET[p][1];
            if (onLongRail ? pv == v : pu == u) continue; // lubang di rel yang sama
            float dx = pu - u, dy = pv - v;
            // titik setengah-diamond lebih tipis (grup MIRROR) supaya tidak menumpuk di lubang
            add(half ? G_MIRROR : (p < 4 ? G_CORNER : G_SIDE), u, v, pu, pv);
            if (!wantMirror) continue;
            if (onLongRail ? Math.abs(dx) < 1e-4f : Math.abs(dy) < 1e-4f) continue;
            mirrorArm(u, v, onLongRail ? -dx : dx, onLongRail ? dy : -dy);
        }
    }

    private void build(float l, float t, float r, float b) {
        for (int i = 0; i < 5; i++) len[i] = 0;
        bl = l; bt = t; bw = r - l; bh = b - t;
        land = bw >= bh;
        float pxU = land ? bw / TU : bh / TU;
        float pxV = land ? bh / TV : bw / TV;
        float tk = Math.max(8f, Math.min(bw, bh) * 0.035f);
        tkU = tk / pxU;
        tkV = tk / pxV;

        // rel panjang (v = 0 dan v = 4): titik tiap setengah diamond, tengah = lubang
        for (int rail = 0; rail < 2; rail++) {
            float v = rail == 0 ? 0f : TV;
            for (int k = 1; k <= 15; k++) {
                if (k == 8) continue;
                railPoint(k * 0.5f, v, true, (k & 1) == 1);
            }
        }
        // rel pendek (u = 0 dan u = 8)
        for (int rail = 0; rail < 2; rail++) {
            float u = rail == 0 ? 0f : TU;
            for (int k = 1; k <= 7; k++) {
                railPoint(u, k * 0.5f, false, (k & 1) == 1);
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
        for (int g = 0; g < 5; g++) {
            if (len[g] > 0) canvas.drawLines(arr[g], 0, len[g], paints[g]);
        }
    }
}