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

    private float lineWidth = 3.5f, ballRadius = 26f, sensitivity = 1.0f;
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
    private final Paint pHandle = new Paint(1);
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
        pGhost.setStyle(Paint.Style.STROKE);
        pHandle.setStyle(Paint.Style.STROKE);
        loadPrefs();
        loadMapping();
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

        // Batas meja nempel persis ke mapping sudut meja
        pTable.setColor(Color.argb(Math.min(255, lineAlpha), 235, 240, 245));
        pTable.setStrokeWidth(2.5f);
        canvas.drawRect(tLeft, tTop, tRight, tBottom, pTable);

        if (!isTableLocked) {
            pMarker.setStyle(Paint.Style.FILL);
            pMarker.setColor(Color.argb(210, 255, 255, 255));
            canvas.drawCircle(tLeft, tTop, 16f, pMarker);
            canvas.drawCircle(tRight, tBottom, 16f, pMarker);
        }

        // Pita bayangan transparan agak tebal + garis tajam mencolok
        pBand.setColor(tc(Math.max(36, lineAlpha / 4)));
        pBand.setStrokeWidth(Math.max(14f, lineWidth * 4.5f));
        pLine.setColor(tc(lineAlpha));
        pLine.setStrokeWidth(Math.max(2f, lineWidth * 0.85f));

        float[][] pks = getPockets();
        if (showPockets) {
            pPocket.setColor(tc(Math.max(65, lineAlpha / 2)));
            pPocket.setStrokeWidth(Math.max(1.5f, lineWidth * 0.55f));
            for (float[] pk : pks) canvas.drawLine(objX, objY, pk[0], pk[1], pPocket);
        }

        float dx = objX - cueX, dy = objY - cueY, len = (float) Math.hypot(dx, dy);
        if (len > 1f) {
            float ux = dx / len, uy = dy / len;
            drawAimSegment(canvas, cueX, cueY, objX, objY);

            // Lingkaran ghost ball di sisi lanjutan arah bidik (mengikuti ukuran lingkaran bola)
            float gx = objX + ux * (ballRadius * 2f);
            float gy = objY + uy * (ballRadius * 2f);
            pGhost.setColor(tc(Math.max(90, lineAlpha / 2)));
            pGhost.setStrokeWidth(Math.max(2f, lineWidth * 0.75f));
            canvas.drawCircle(gx, gy, ballRadius, pGhost);

            // Pantulan (banks) nempel langsung ke batas meja
            float cx = objX, cy = objY, rdx = ux, rdy = uy;
            for (int b = 0; b <= maxBanks; b++) {
                float tMin = Float.MAX_VALUE;
                int w = 0;
                if (rdx < -1e-4f) { float t = (tLeft - cx) / rdx; if (t > 1f && t < tMin) { tMin = t; w = 1; } }
                if (rdx > 1e-4f)  { float t = (tRight - cx) / rdx; if (t > 1f && t < tMin) { tMin = t; w = 2; } }
                if (rdy < -1e-4f) { float t = (tTop - cy) / rdy; if (t > 1f && t < tMin) { tMin = t; w = 3; } }
                if (rdy > 1e-4f)  { float t = (tBottom - cy) / rdy; if (t > 1f && t < tMin) { tMin = t; w = 4; } }
                if (w == 0 || tMin > 5000f) break;

                float hx = cx + rdx * tMin, hy = cy + rdy * tMin;
                drawAimSegment(canvas, cx, cy, hx, hy);

                pMarker.setStyle(Paint.Style.STROKE);
                pMarker.setStrokeWidth(2.5f);
                pMarker.setColor(tc(lineAlpha));
                canvas.drawCircle(hx, hy, 9f, pMarker);

                boolean hitPocket = false;
                for (float[] pk : pks) {
                    if (Math.hypot(hx - pk[0], hy - pk[1]) <= ballRadius * 1.4f) {
                        hitPocket = true;
                        break;
                    }
                }
                if (hitPocket) break;

                cx = hx;
                cy = hy;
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
        pHandle.setColor(Color.argb(170, Color.red(col), Color.green(col), Color.blue(col)));
        pHandle.setStrokeWidth(2.5f);
        c.drawLine(bx, by + ballRadius, bx, hy - 20f, pHandle);
        c.drawCircle(bx, hy, 20f, pHandle);
    }
}