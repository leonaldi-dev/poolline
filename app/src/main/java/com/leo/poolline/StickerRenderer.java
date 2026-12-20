package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Pola plastik bantu 8 Ball Pool dengan 5 level kerapatan.
 * Titik acuan: diamond di tepi kotak putih + 6 lubang. Garis berupa kipas ke tiap lubang
 * dan silang antar diamond. Warna ikut garis utama. Level 0 = mati.
 */
public class StickerRenderer {

    public static final int MAX_LEVEL = 5;

    private static final int[] LINE_COUNT = {0, 36, 52, 97, 169, 221};
    private static final float[] ALPHA_MUL = {0f, 1.00f, 0.95f, 0.80f, 0.62f, 0.52f};

    // Diamond: rel panjang 6 titik (tengah kosong = lubang), rel pendek 3 titik
    private static final float[] LONG_F = {1f / 8, 2f / 8, 3f / 8, 5f / 8, 6f / 8, 7f / 8};
    private static final float[] SHORT_F = {1f / 4, 2f / 4, 3f / 4};
    // Titik tambahan di antara diamond (untuk level 5)
    private static final float[] LONG_M = {0.5f / 8, 1.5f / 8, 2.5f / 8, 5.5f / 8, 6.5f / 8, 7.5f / 8};
    private static final float[] SHORT_M = {1f / 8, 3f / 8, 5f / 8, 7f / 8};

    private static final int A_FAN = 95;
    private static final int A_WEAVE = 60;
    private static final int A_DIAG = 42;
    private static final int A_TICK = 150;

    private final Paint fanPaint = newPaint(1.4f);
    private final Paint weavePaint = newPaint(1.1f);
    private final Paint diagPaint = newPaint(1.0f);
    private final Paint tickPaint = newPaint(2.2f);

    private final float[] fan = new float[400];
    private final float[] weave = new float[472];
    private final float[] diag = new float[16];
    private final float[] tick = new float[72];
    private int fanLen, weaveLen, diagLen, tickLen;

    private int level = 0;
    private int rgb = 0x00FF99;

    private int builtLevel = -1;
    private float cL, cT, cR, cB;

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
        fanPaint.setColor(Color.argb((int) (A_FAN * m), r, g, b));
        weavePaint.setColor(Color.argb((int) (A_WEAVE * m), r, g, b));
        diagPaint.setColor(Color.argb((int) (A_DIAG * m), r, g, b));
        tickPaint.setColor(Color.argb(A_TICK, r, g, b));
    }

    private void addFan(float x1, float y1, float x2, float y2) {
        fan[fanLen++] = x1; fan[fanLen++] = y1; fan[fanLen++] = x2; fan[fanLen++] = y2;
    }

    private void addWeave(float x1, float y1, float x2, float y2) {
        weave[weaveLen++] = x1; weave[weaveLen++] = y1; weave[weaveLen++] = x2; weave[weaveLen++] = y2;
    }

    private void addDiag(float x1, float y1, float x2, float y2) {
        diag[diagLen++] = x1; diag[diagLen++] = y1; diag[diagLen++] = x2; diag[diagLen++] = y2;
    }

    private void addTick(float x1, float y1, float x2, float y2) {
        tick[tickLen++] = x1; tick[tickLen++] = y1; tick[tickLen++] = x2; tick[tickLen++] = y2;
    }

    // Kipas dari tiap lubang sudut ke titik di dua rel yang jauh darinya
    private void cornerFans(float l, float t, float r, float b, float[] xf, float[] yf) {
        float w = r - l, h = b - t;
        for (int i = 0; i < 4; i++) {
            float px = (i & 1) == 0 ? l : r;
            float py = (i & 2) == 0 ? t : b;
            float farY = (i & 2) == 0 ? b : t;
            float farX = (i & 1) == 0 ? r : l;
            for (float f : xf) addFan(px, py, l + w * f, farY);
            for (float f : yf) addFan(px, py, farX, t + h * f);
        }
    }

    // Kipas dari dua lubang tengah ke rel panjang di seberangnya
    private void sideFans(float l, float t, float r, float b, boolean longH, float[] xf, float[] yf) {
        float w = r - l, h = b - t;
        float mx = (l + r) * 0.5f, my = (t + b) * 0.5f;
        if (longH) {
            for (float f : xf) {
                float x = l + w * f;
                addFan(mx, t, x, b);
                addFan(mx, b, x, t);
            }
        } else {
            for (float f : yf) {
                float y = t + h * f;
                addFan(l, my, r, y);
                addFan(r, my, l, y);
            }
        }
    }

    private void build(float l, float t, float r, float b) {
        fanLen = 0; weaveLen = 0; diagLen = 0; tickLen = 0;
        float w = r - l, h = b - t;
        float mx = (l + r) * 0.5f, my = (t + b) * 0.5f;
        boolean longH = w >= h;
        float[] fx = longH ? LONG_F : SHORT_F;
        float[] fy = longH ? SHORT_F : LONG_F;
        float[] mfx = longH ? LONG_M : SHORT_M;
        float[] mfy = longH ? SHORT_M : LONG_M;

        // Level 1: kipas lubang sudut
        cornerFans(l, t, r, b, fx, fy);

        // Level 2: kipas lubang tengah + diagonal/tengah
        if (level >= 2) {
            sideFans(l, t, r, b, longH, fx, fy);
            addDiag(l, t, r, b);
            addDiag(r, t, l, b);
            addDiag(mx, t, mx, b);
            addDiag(l, my, r, my);
        }

        // Level 3: silang antar diamond rel seberang
        if (level >= 3) {
            for (float xa : fx) for (float xb : fx) addWeave(l + w * xa, t, l + w * xb, b);
            for (float ya : fy) for (float yb : fy) addWeave(l, t + h * ya, r, t + h * yb);
        }

        // Level 4: diamond ke diamond di rel yang bersebelahan
        if (level >= 4) {
            for (float xf : fx) {
                float x = l + w * xf;
                for (float yf : fy) {
                    float y = t + h * yf;
                    addWeave(x, t, l, y);
                    addWeave(x, t, r, y);
                    addWeave(x, b, l, y);
                    addWeave(x, b, r, y);
                }
            }
        }

        // Level 5: kipas tambahan ke titik di antara diamond
        if (level >= 5) {
            cornerFans(l, t, r, b, mfx, mfy);
            sideFans(l, t, r, b, longH, mfx, mfy);
        }

        // Tanda diamond di luar kotak
        float tk = Math.max(8f, Math.min(w, h) * 0.035f);
        for (float f : fx) {
            float x = l + w * f;
            addTick(x, t - tk, x, t);
            addTick(x, b, x, b + tk);
        }
        for (float f : fy) {
            float y = t + h * f;
            addTick(l - tk, y, l, y);
            addTick(r, y, r + tk, y);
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
        canvas.drawLines(weave, 0, weaveLen, weavePaint);
        canvas.drawLines(fan, 0, fanLen, fanPaint);
        canvas.drawLines(diag, 0, diagLen, diagPaint);
        canvas.drawLines(tick, 0, tickLen, tickPaint);
    }
}