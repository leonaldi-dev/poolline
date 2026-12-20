package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

public class StickerRenderer {

    public static final int COLOR_RED = 0;
    public static final int COLOR_BLUE = 1;

    private final Paint redPaint;
    private final Paint bluePaint;
    private final Paint gridSubPaint;

    private boolean enabled = false;
    private int colorMode = COLOR_RED;

    public StickerRenderer() {
        redPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        redPaint.setColor(Color.argb(145, 239, 68, 68));
        redPaint.setStrokeWidth(2.1f);
        redPaint.setStyle(Paint.Style.STROKE);

        bluePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bluePaint.setColor(Color.argb(145, 59, 130, 246));
        bluePaint.setStrokeWidth(2.1f);
        bluePaint.setStyle(Paint.Style.STROKE);

        gridSubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridSubPaint.setColor(Color.argb(95, 226, 232, 240));
        gridSubPaint.setStrokeWidth(1.4f);
        gridSubPaint.setStyle(Paint.Style.STROKE);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggleColor() {
        colorMode = (colorMode == COLOR_RED) ? COLOR_BLUE : COLOR_RED;
    }

    public String getColorLabel() {
        return (colorMode == COLOR_RED) ? "Merah" : "Biru";
    }

    /**
     * Menggambar pola "Sticker" (plastik pantul statis) presisi di dalam kotak putih meja.
     * Otomatis menyesuaikan orientasi (portrait maupun landscape) mengikuti ukuran RectF.
     */
    public void draw(Canvas canvas, RectF box) {
        if (!enabled || box == null || box.width() <= 10f || box.height() <= 10f) {
            return;
        }

        float l = box.left;
        float r = box.right;
        float t = box.top;
        float b = box.bottom;
        float w = box.width();
        float h = box.height();

        Paint primary = (colorMode == COLOR_BLUE) ? bluePaint : redPaint;
        Paint secondary = (colorMode == COLOR_BLUE) ? redPaint : bluePaint;

        boolean isPortrait = h >= w;
        int longDivs = 8;
        int shortDivs = 4;

        // Grid 8 x 4 ala plastik pantul 8 Ball Pool
        float[] lx = new float[ (isPortrait ? shortDivs : longDivs) + 1 ];
        float[] ly = new float[ (isPortrait ? longDivs : shortDivs) + 1 ];

        for (int i = 0; i < lx.length; i++) {
            lx[i] = l + (w * i) / (lx.length - 1);
        }
        for (int j = 0; j < ly.length; j++) {
            ly[j] = t + (h * j) / (ly.length - 1);
        }

        // Garis lurus pembagi segmen + tick penanda tepi kotak
        float tick = Math.max(10f, Math.min(w, h) * 0.04f);
        for (int i = 1; i < lx.length - 1; i++) {
            canvas.drawLine(lx[i], t, lx[i], b, gridSubPaint);
            canvas.drawLine(lx[i], t - tick, lx[i], t, primary);
            canvas.drawLine(lx[i], b, lx[i], b + tick, secondary);
        }
        for (int j = 1; j < ly.length - 1; j++) {
            canvas.drawLine(l, ly[j], r, ly[j], gridSubPaint);
            canvas.drawLine(l - tick, ly[j], l, ly[j], secondary);
            canvas.drawLine(r, ly[j], r + tick, ly[j], primary);
        }

        // Diagonal utama & silang tengah
        float cx = (l + r) * 0.5f;
        float cy = (t + b) * 0.5f;
        canvas.drawLine(l, t, r, b, primary);
        canvas.drawLine(r, t, l, b, secondary);
        canvas.drawLine(l, cy, r, cy, gridSubPaint);
        canvas.drawLine(cx, t, cx, b, gridSubPaint);

        // Sudut-sudut pantulan berlapis (bank & kick shot lines seperti di foto plastik)
        int nX = lx.length - 1;
        int nY = ly.length - 1;

        for (int i = 0; i <= nX; i++) {
            for (int step = 2; step <= 3; step++) {
                if (i + step <= nX) {
                    Paint p = (step == 2) ? primary : secondary;
                    canvas.drawLine(lx[i], t, lx[i + step], b, p);
                    canvas.drawLine(lx[i], b, lx[i + step], t, p);
                }
            }
        }

        for (int j = 0; j <= nY; j++) {
            for (int step = 2; step <= 3; step++) {
                if (j + step <= nY) {
                    Paint p = (step == 2) ? primary : secondary;
                    canvas.drawLine(l, ly[j], r, ly[j + step], p);
                    canvas.drawLine(r, ly[j], l, ly[j + step], p);
                }
            }
        }
    }
}