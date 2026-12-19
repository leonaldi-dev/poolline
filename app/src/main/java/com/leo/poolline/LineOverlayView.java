package com.leo.poolline;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

public class LineOverlayView extends View {
    private boolean isHidden = false;
    private boolean isTableLocked = false;

    private float lineWidth = 4f, ballRadius = 26f, sensitivity = 1.0f;
    private int lineAlpha = 235, maxBanks = 2, themeIdx = 0;
    private boolean showPockets = true, useHandle = true;
    private float tLeft = 220f, tTop = 260f, tRight = 1900f, tBottom = 920f;
    private float cueX = 620f, cueY = 600f, objX = 1150f, objY = 520f;

    private final float handleOffsetY = 95f;

    private final Paint pTable = new Paint(1);
    private final Paint pBand = new Paint(1);
    private final Paint pLine = new Paint(1);
    private final Paint pPocket = new Paint(1);
    private final Paint pGhost = new Paint(1);
    private final Paint pMarker = new Paint(1);
    private final Paint pHandleFill = new Paint(1);
    private final Paint pHandleBorder = new Paint(1);
    private final SharedPreferences prefs;

    public LineOverlayView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        pTable.setStyle(Paint.Style.STROKE);
        pBand.setStyle(Paint.Style.STROKE);
        pBand.setStrokeCap(Paint.Cap.ROUND);
        pLine.setStyle(Paint.Style.STROKE);
        pLine.setStrokeCap(Paint.Cap.ROUND);
        pPocket.setStyle(Paint.Style.STROKE);
        pPocket.setStrokeCap(Paint.Cap.ROUND);
        pGhost.setStyle(Paint.Style.STROKE);
        pHandleFill.setStyle(Paint.Style.FILL);
        pHandleBorder.setStyle(Paint.Style.STROKE);
        loadPrefs();
        loadMapping();
        clampBallsToTable();
    }

    public void loadPrefs() {
        lineWidth = prefs.getInt("line_width", 4);
        lineAlpha = prefs.getInt("line_alpha", 235);
        ballRadius = prefs.getInt("ball_radius", 26);
        sensitivity = prefs.getInt("sensitivity", 10) / 10f;
        maxBanks = prefs.getInt("max_banks", 2);
        showPockets = prefs.getBoolean("show_pockets", true);
        useHandle = prefs.getBoolean("use_handle", true);
        themeIdx = prefs.getInt("theme_idx", 0) % MainActivity.THEME_COLORS.length;
        clampBallsToTable();
    }

    public void loadMapping() {
        tLeft = prefs.getFloat("map_t_left", 220f);
        tTop = prefs.getFloat("map_t_top", 260f);
        tRight = prefs.getFloat("map_t_right", 1900f);
        tBottom = prefs.getFloat("map_t_bottom", 920f);
        cueX = prefs.getFloat("map_cue_x", 620f);
        cueY = prefs.getFloat("map_cue_y", 600f);
        objX = prefs.getFloat("map_obj_x", 1150f);
        objY = prefs.getFloat("map_obj_y", 520f);
    }

    public void saveMapping() {
        prefs.edit()
                .putFloat("map_t_left", tLeft)
                .putFloat("map_t_top", tTop)
                .putFloat("map_t_right", tRight)
                .putFloat("map_t_bottom", tBottom)
                .putFloat("map_cue_x", cueX)
                .putFloat("map_cue_y", cueY)
                .putFloat("map_obj_x", objX)
                .putFloat("map_obj_y", objY)
                .apply();
    }

    private float clamp(float v, float min, float max) {
        if (max < min) return (min + max) * 0.5f;
        return Math.max(min, Math.min(max, v));
    }

    private void clampBallsToTable() {
        float minX = Math.min(tLeft, tRight) + ballRadius;
        float maxX = Math.max(tLeft, tRight) - ballRadius;
        float minY = Math.min(tTop, tBottom) + ballRadius;
        float maxY = Math.max(tTop, tBottom) - ballRadius;
        cueX = clamp(cueX, minX, maxX);
        cueY = clamp(cueY, minY, maxY);
        objX = clamp(objX, minX, maxX);
        objY = clamp(objY, minY, maxY);
    }

    public float getSens() { return sensitivity; }

    public float px(int id) {
        return id == 1 ? cueX : id == 2 ? objX : id == 3 ? tLeft : tRight;
    }

    public float py(int id) {
        if (id == 1) return cueY + (useHandle ? handleOffsetY : 0);
        if (id == 2) return objY + (useHandle ? handleOffsetY : 0);
        return id == 3 ? tTop : tBottom;
    }

    public void moveTo(int id, float x, float y) {
        float oy = (id <= 2 && useHandle) ? handleOffsetY : 0;
        if (id == 1) { cueX = x; cueY = y - oy; }
        else if (id == 2) { objX = x; objY = y - oy; }
        else if (id == 3) { tLeft = x; tTop = y; }
        else { tRight = x; tBottom = y; }
        clampBallsToTable();
        invalidate();
    }

    public void cycleTheme() {
        themeIdx = (themeIdx + 1) % MainActivity.THEME_COLORS.length;
        prefs.edit().putInt("theme_idx", themeIdx).apply();
        invalidate();
    }

    public void setHidden(boolean h) { isHidden = h; invalidate(); }
    public void setTableLocked(boolean l) { isTableLocked = l; invalidate(); }

    private int tc(int a) {
        int c = MainActivity.THEME_COLORS[themeIdx];
        return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c));
    }

    private float[][] getPockets() {
        float m = (tLeft + tRight) / 2f;
        return new float[][]{{tLeft, tTop}, {m, tTop}, {tRight, tTop}, {tLeft, tBottom}, {m, tBottom}, {tRight, tBottom}};
    }

    private void drawAimSegment(Canvas c, float x1, float y1, float x2, float y2) {
        c.drawLine(x1, y1, x2, y2, pBand);
        c.drawLine(x1, y1, x2, y2, pLine);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (isHidden) return;

        float minX = Math.min(tLeft, tRight);
        float maxX = Math.max(tLeft, tRight);
        float minY = Math.min(tTop, tBottom);
        float maxY = Math.max(tTop, tBottom);

        pTable.setColor(Color.argb(Math.min(255, lineAlpha), 235, 240, 245));
        pTable.setStrokeWidth(2.5f);
        canvas.drawRect(minX, minY, maxX, maxY, pTable);

        if (!isTableLocked) {
            pMarker.setStyle(Paint.Style.FILL);
            pMarker.setColor(Color.argb(210, 255, 255, 255));
            canvas.drawCircle(tLeft, tTop, 16f, pMarker);
            canvas.drawCircle(tRight, tBottom, 16f, pMarker);
        }

        pBand.setColor(tc(Math.max(36, lineAlpha / 4)));
        pBand.setStrokeWidth(Math.max(14f, lineWidth * 4.5f));
        pLine.setColor(tc(lineAlpha));
        pLine.setStrokeWidth(Math.max(2f, lineWidth * 0.85f));

        float[][] pks = getPockets();
        if (showPockets) {
            pPocket.setColor(tc(Math.max(65, lineAlpha / 2)));
            pPocket.setStrokeWidth(Math.max(1.5f, lineWidth * 0.55f));
            // Beri spasi kecil sebelum titik lubang agar mudah dibaca dari berbagai sudut
            float pocketGap = Math.max(18f, ballRadius * 0.85f);
            for (float[] pk : pks) {
                float vx = pk[0] - objX, vy = pk[1] - objY;
                float dist = (float) Math.hypot(vx, vy);
                if (dist > pocketGap + 4f) {
                    float ratio = (dist - pocketGap) / dist;
                    canvas.drawLine(objX, objY, objX + vx * ratio, objY + vy * ratio, pPocket);
                }
            }
        }

        float dx = objX - cueX, dy = objY - cueY, len = (float) Math.hypot(dx, dy);
        if (len > 1f) {
            float ux = dx / len, uy = dy / len;
            drawAimSegment(canvas, cueX, cueY, objX, objY);

            // Ghost ball mengikuti ukuran lingkaran bola
            float gx = clamp(objX + ux * (ballRadius * 2f), minX + ballRadius, maxX - ballRadius);
            float gy = clamp(objY + uy * (ballRadius * 2f), minY + ballRadius, maxY - ballRadius);
            pGhost.setColor(tc(Math.max(95, lineAlpha / 2)));
            pGhost.setStrokeWidth(Math.max(2f, lineWidth * 0.75f));
            canvas.drawCircle(gx, gy, ballRadius, pGhost);

            // Pantulan: titik kontak pada sisi luar bola (mundur ballRadius dari batas meja)
            float cx = objX, cy = objY, rdx = ux, rdy = uy;
            for (int b = 0; b <= maxBanks; b++) {
                float tMin = Float.MAX_VALUE;
                int w = 0;
                float wallL = minX + ballRadius;
                float wallR = maxX - ballRadius;
                float wallT = minY + ballRadius;
                float wallB = maxY - ballRadius;

                if (rdx < -1e-4f) { float t = (wallL - cx) / rdx; if (t > 1f && t < tMin) { tMin = t; w = 1; } }
                if (rdx > 1e-4f)  { float t = (wallR - cx) / rdx; if (t > 1f && t < tMin) { tMin = t; w = 2; } }
                if (rdy < -1e-4f) { float t = (wallT - cy) / rdy; if (t > 1f && t < tMin) { tMin = t; w = 3; } }
                if (rdy > 1e-4f)  { float t = (wallB - cy) / rdy; if (t > 1f && t < tMin) { tMin = t; w = 4; } }
                if (w == 0 || tMin > 5000f) break;

                float hitX = clamp(cx + rdx * tMin, wallL, wallR);
                float hitY = clamp(cy + rdy * tMin, wallT, wallB);
                drawAimSegment(canvas, cx, cy, hitX, hitY);

                pMarker.setStyle(Paint.Style.STROKE);
                pMarker.setStrokeWidth(2.5f);
                pMarker.setColor(tc(lineAlpha));
                canvas.drawCircle(hitX, hitY, Math.max(8f, ballRadius * 0.35f), pMarker);

                boolean hitPocket = false;
                for (float[] pk : pks) {
                    if (Math.hypot(hitX - pk[0], hitY - pk[1]) <= ballRadius * 1.6f) {
                        hitPocket = true;
                        break;
                    }
                }
                if (hitPocket) break;

                cx = hitX;
                cy = hitY;
                if (w == 1 || w == 2) rdx = -rdx;
                else rdy = -rdy;
            }
        }

        pMarker.setStyle(Paint.Style.STROKE);
        pMarker.setStrokeWidth(3.5f);
        pMarker.setColor(Color.argb(lineAlpha, 255, 255, 255));
        canvas.drawCircle(cueX, cueY, ballRadius, pMarker);

        pMarker.setColor(Color.argb(lineAlpha, 255, 70, 70));
        canvas.drawCircle(objX, objY, ballRadius, pMarker);

        if (useHandle) {
            drawH(canvas, cueX, cueY, Color.WHITE);
            drawH(canvas, objX, objY, Color.rgb(255, 70, 70));
        }
    }

    private void drawH(Canvas c, float bx, float by, int col) {
        float hy = by + handleOffsetY;
        int r = Color.red(col), g = Color.green(col), b = Color.blue(col);
        pHandleBorder.setColor(Color.argb(230, r, g, b));
        pHandleBorder.setStrokeWidth(3f);
        pHandleFill.setColor(Color.argb(70, r, g, b));
        c.drawLine(bx, by + ballRadius, bx, hy - 22f, pHandleBorder);
        c.drawCircle(bx, hy, 22f, pHandleFill);
        c.drawCircle(bx, hy, 22f, pHandleBorder);
    }
}