package com.leo.poolline;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class LineOverlayView extends View {
    private boolean isHidden = false;
    private boolean isTableLocked = false;

    private final RectF btnHideRect = new RectF(40, 40, 140, 140);
    private final RectF btnLockRect = new RectF(160, 40, 260, 140);

    private float tableLeft = 300f, tableTop = 250f;
    private float tableRight = 1800f, tableBottom = 950f;

    private float targetX = 1150f, targetY = 500f;

    private float redX = 1220f, redY = 580f;
    private float yellowX = 1100f, yellowY = 250f;

    private int dragMode = 0;
    private final float touchRadius = 65f;

    private final Paint tablePaint = new Paint();
    private final Paint pocketLinePaint = new Paint();
    private final Paint bounceLinePaint = new Paint();
    private final Paint redCirclePaint = new Paint();
    private final Paint yellowCirclePaint = new Paint();
    private final Paint btnBgPaint = new Paint();
    private final Paint btnTextPaint = new Paint();

    public LineOverlayView(Context context) {
        super(context);

        tablePaint.setColor(Color.argb(200, 130, 130, 130));
        tablePaint.setStyle(Paint.Style.STROKE);
        tablePaint.setStrokeWidth(6f);
        tablePaint.setAntiAlias(true);

        pocketLinePaint.setColor(Color.argb(180, 150, 150, 150));
        pocketLinePaint.setStrokeWidth(3.5f);
        pocketLinePaint.setAntiAlias(true);

        bounceLinePaint.setColor(Color.argb(220, 100, 100, 100));
        bounceLinePaint.setStrokeWidth(5f);
        bounceLinePaint.setPathEffect(new DashPathEffect(new float[]{12, 18}, 0));
        bounceLinePaint.setAntiAlias(true);

        redCirclePaint.setColor(Color.argb(120, 255, 80, 80));
        redCirclePaint.setStyle(Paint.Style.FILL);
        redCirclePaint.setAntiAlias(true);

        yellowCirclePaint.setColor(Color.argb(120, 255, 230, 50));
        yellowCirclePaint.setStyle(Paint.Style.FILL);
        yellowCirclePaint.setAntiAlias(true);

        btnBgPaint.setColor(Color.argb(170, 50, 50, 50));
        btnBgPaint.setStyle(Paint.Style.FILL);
        btnBgPaint.setAntiAlias(true);

        btnTextPaint.setColor(Color.WHITE);
        btnTextPaint.setTextSize(38f);
        btnTextPaint.setTextAlign(Paint.Align.CENTER);
        btnTextPaint.setAntiAlias(true);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        drawButton(canvas, btnHideRect, isHidden ? "S" : "H");
        if (!isHidden) {
            drawButton(canvas, btnLockRect, isTableLocked ? "🔒" : "🔓");
        }

        if (isHidden) return;

        canvas.drawRect(tableLeft, tableTop, tableRight, tableBottom, tablePaint);

        if (!isTableLocked) {
            canvas.drawCircle(tableLeft, tableTop, 20f, tablePaint);
            canvas.drawCircle(tableRight, tableBottom, 20f, tablePaint);
        }

        float midX = (tableLeft + tableRight) / 2f;
        canvas.drawLine(targetX, targetY, tableLeft, tableTop, pocketLinePaint);
        canvas.drawLine(targetX, targetY, midX, tableTop, pocketLinePaint);
        canvas.drawLine(targetX, targetY, tableRight, tableTop, pocketLinePaint);
        canvas.drawLine(targetX, targetY, tableLeft, tableBottom, pocketLinePaint);
        canvas.drawLine(targetX, targetY, midX, tableBottom, pocketLinePaint);
        canvas.drawLine(targetX, targetY, tableRight, tableBottom, pocketLinePaint);

        canvas.drawLine(redX, redY, yellowX, yellowY, bounceLinePaint);

        float dx = yellowX - redX;
        float dy = yellowY - redY;
        float reflectDx = dx;
        float reflectDy = -dy;
        float extendFactor = 10f;
        canvas.drawLine(yellowX, yellowY,
                yellowX + reflectDx * extendFactor,
                yellowY + reflectDy * extendFactor,
                bounceLinePaint);

        canvas.drawCircle(redX, redY, 40f, redCirclePaint);
        canvas.drawCircle(yellowX, yellowY, 40f, yellowCirclePaint);
        canvas.drawCircle(targetX, targetY, 18f, tablePaint);
    }

    private void drawButton(Canvas canvas, RectF rect, String label) {
        canvas.drawRoundRect(rect, 16f, 16f, btnBgPaint);
        Paint.FontMetrics fm = btnTextPaint.getFontMetrics();
        float textY = rect.centerY() - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, rect.centerX(), textY, btnTextPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();

        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            if (btnHideRect.contains(x, y)) {
                isHidden = !isHidden;
                invalidate();
                return true;
            }
            if (!isHidden && btnLockRect.contains(x, y)) {
                isTableLocked = !isTableLocked;
                invalidate();
                return true;
            }

            if (isHidden) return false;

            if (!isTableLocked && dist(x, y, tableLeft, tableTop) <= touchRadius) {
                dragMode = 4; return true;
            }
            if (!isTableLocked && dist(x, y, tableRight, tableBottom) <= touchRadius) {
                dragMode = 5; return true;
            }
            if (dist(x, y, targetX, targetY) <= touchRadius) {
                dragMode = 1; return true;
            }
            if (dist(x, y, redX, redY) <= touchRadius) {
                dragMode = 2; return true;
            }
            if (dist(x, y, yellowX, yellowY) <= touchRadius) {
                dragMode = 3; return true;
            }
            return false;
        }

        if (event.getAction() == MotionEvent.ACTION_MOVE) {
            switch (dragMode) {
                case 1: targetX = x; targetY = y; break;
                case 2: redX = x; redY = y; break;
                case 3:
                    yellowX = x;
                    yellowY = (Math.abs(y - tableTop) < Math.abs(y - tableBottom)) ? tableTop : tableBottom;
                    break;
                case 4: tableLeft = x; tableTop = y; break;
                case 5: tableRight = x; tableBottom = y; break;
                default: return false;
            }
            invalidate();
            return true;
        }

        if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            dragMode = 0;
        }
        return false;
    }

    private float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }
}
