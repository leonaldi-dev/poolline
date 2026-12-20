package com.leo.poolline;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

public class LineHelperRenderer {

    public static final int COLOR_MERAH = 0;
    public static final int COLOR_BIRU = 1;

    private final Paint merahPaint;
    private final Paint biruPaint;
    private final Paint bingkaiPaint;

    private boolean enabled = false;
    private int colorMode = COLOR_MERAH;

    public LineHelperRenderer() {
        merahPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        merahPaint.setColor(Color.argb(140, 239, 68, 68));
        merahPaint.setStrokeWidth(2.2f);
        merahPaint.setStyle(Paint.Style.STROKE);

        biruPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        biruPaint.setColor(Color.argb(140, 59, 130, 246));
        biruPaint.setStrokeWidth(2.2f);
        biruPaint.setStyle(Paint.Style.STROKE);

        bingkaiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bingkaiPaint.setColor(Color.argb(115, 255, 255, 255));
        bingkaiPaint.setStrokeWidth(2.0f);
        bingkaiPaint.setStyle(Paint.Style.STROKE);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setColorMode(int mode) {
        this.colorMode = (mode == COLOR_BIRU) ? COLOR_BIRU : COLOR_MERAH;
    }

    public int getColorMode() {
        return colorMode;
    }

    public void toggleColor() {
        colorMode = (colorMode == COLOR_MERAH) ? COLOR_BIRU : COLOR_MERAH;
    }

    public String getColorLabel() {
        return (colorMode == COLOR_MERAH) ? "Merah" : "Biru";
    }

    public void draw(Canvas canvas, RectF tableRect) {
        if (!enabled || tableRect == null || tableRect.width() <= 0 || tableRect.height() <= 0) {
            return;
        }

        float left = tableRect.left;
        float right = tableRect.right;
        float top = tableRect.top;
        float bottom = tableRect.bottom;
        float w = tableRect.width();
        float h = tableRect.height();
        float midY = top + h * 0.5f;

        Paint mainPaint = (colorMode == COLOR_BIRU) ? biruPaint : merahPaint;
        Paint accentPaint = (colorMode == COLOR_BIRU) ? merahPaint : biruPaint;

        canvas.drawRect(tableRect, bingkaiPaint);

        int longDivs = 8;
        int shortDivs = 4;
        float stepY = h / longDivs;
        float stepX = w / shortDivs;
        float tickLen = 18f;

        for (int i = 1; i < longDivs; i++) {
            float y = top + i * stepY;
            canvas.drawLine(left, y, right, y, mainPaint);
            canvas.drawLine(left - tickLen, y, left, y, accentPaint);
            canvas.drawLine(right, y, right + tickLen, y, accentPaint);
        }

        for (int j = 1; j < shortDivs; j++) {
            float x = left + j * stepX;
            canvas.drawLine(x, top, x, bottom, mainPaint);
            canvas.drawLine(x, top - tickLen, x, top, accentPaint);
            canvas.drawLine(x, bottom, x, bottom + tickLen, accentPaint);
        }

        canvas.drawLine(left, top, right, bottom, mainPaint);
        canvas.drawLine(right, top, left, bottom, mainPaint);

        canvas.drawLine(left, top, right, midY, mainPaint);
        canvas.drawLine(right, top, left, midY, mainPaint);
        canvas.drawLine(left, bottom, right, midY, mainPaint);
        canvas.drawLine(right, bottom, left, midY, mainPaint);

        for (int i = 0; i <= longDivs; i++) {
            float yStart = top + i * stepY;
            if (i + 2 <= longDivs) {
                float yEnd2 = top + (i + 2) * stepY;
                canvas.drawLine(left, yStart, right, yEnd2, mainPaint);
                canvas.drawLine(right, yStart, left, yEnd2, mainPaint);
            }
            if (i + 3 <= longDivs) {
                float yEnd3 = top + (i + 3) * stepY;
                canvas.drawLine(left, yStart, right, yEnd3, accentPaint);
                canvas.drawLine(right, yStart, left, yEnd3, accentPaint);
            }
        }

        for (int j = 1; j < shortDivs; j++) {
            float xShort = left + j * stepX;
            canvas.drawLine(xShort, top, left, top + 2 * stepY, mainPaint);
            canvas.drawLine(xShort, top, right, top + 2 * stepY, mainPaint);
            canvas.drawLine(xShort, bottom, left, bottom - 2 * stepY, mainPaint);
            canvas.drawLine(xShort, bottom, right, bottom - 2 * stepY, mainPaint);
        }
    }
}
