package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

public class StickerRenderer {

    private final Paint mainPaint;
    private final Paint subPaint;

    private boolean enabled = false;

    public StickerRenderer() {
        mainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mainPaint.setColor(Color.argb(115, 59, 130, 246));
        mainPaint.setStrokeWidth(1.8f);
        mainPaint.setStyle(Paint.Style.STROKE);

        subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subPaint.setColor(Color.argb(75, 148, 163, 184));
        subPaint.setStrokeWidth(1.2f);
        subPaint.setStyle(Paint.Style.STROKE);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void syncWithPrimaryColor(int primaryColor) {
        int r = Color.red(primaryColor);
        int g = Color.green(primaryColor);
        int b = Color.blue(primaryColor);
        mainPaint.setColor(Color.argb(115, r, g, b));
        subPaint.setColor(Color.argb(65, r, g, b));
    }

    /**
     * Menggambar pola "Sticker" statis yang rapi dan simetris mengikuti kotak putih meja.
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

        boolean isPortrait = h >= w;
        int cols = isPortrait ? 4 : 8;
        int rows = isPortrait ? 8 : 4;

        float[] xs = new float[cols + 1];
        float[] ys = new float[rows + 1];
        for (int i = 0; i <= cols; i++) xs[i] = l + (w * i) / cols;
        for (int j = 0; j <= rows; j++) ys[j] = t + (h * j) / rows;

        float tick = Math.max(8f, Math.min(w, h) * 0.035f);

        // Garis grid teratur + tick mark di tepi kotak putih
        for (int i = 1; i < cols; i++) {
            canvas.drawLine(xs[i], t, xs[i], b, subPaint);
            canvas.drawLine(xs[i], t - tick, xs[i], t, mainPaint);
            canvas.drawLine(xs[i], b, xs[i], b + tick, mainPaint);
        }
        for (int j = 1; j < rows; j++) {
            canvas.drawLine(l, ys[j], r, ys[j], subPaint);
            canvas.drawLine(l - tick, ys[j], l, ys[j], mainPaint);
            canvas.drawLine(r, ys[j], r + tick, ys[j], mainPaint);
        }

        // Garis silang utama & tengah (simetris)
        float midX = (l + r) * 0.5f;
        float midY = (t + b) * 0.5f;
        canvas.drawLine(l, t, r, b, mainPaint);
        canvas.drawLine(r, t, l, b, mainPaint);
        canvas.drawLine(midX, t, midX, b, subPaint);
        canvas.drawLine(l, midY, r, midY, subPaint);

        // Pola pantulan simetris (1-step & 2-step terukur agar tidak menumpuk berantakan)
        for (int i = 0; i <= cols; i++) {
            if (i + 2 <= cols) {
                canvas.drawLine(xs[i], t, xs[i + 2], b, mainPaint);
                canvas.drawLine(xs[i], b, xs[i + 2], t, mainPaint);
            }
        }
        for (int j = 0; j <= rows; j++) {
            if (j + 2 <= rows) {
                canvas.drawLine(l, ys[j], r, ys[j + 2], subPaint);
                canvas.drawLine(r, ys[j], l, ys[j + 2], subPaint);
            }
        }
    }
}