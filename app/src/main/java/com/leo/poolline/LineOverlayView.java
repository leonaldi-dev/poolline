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

    private float lineWidth = 4f, bandWidth = 14f, ballRadius = 26f, sensitivity = 1.0f, pocketW = 80f;
    private int lineAlpha = 235, bandAlpha = 60, maxBanks = 2, hue = 150, sat = 100;
    private int baseColor = Color.GREEN;
    private boolean showPockets = true, useHandle = true, drawBand = true;
    private float tLeft = 220f, tTop = 260f, tRight = 1900f, tBottom = 920f;
    private float cueX = 620f, cueY = 600f, objX = 1150f, objY = 520f;

    private final float handleOffsetY = 95f;

    private final float[] hsv = new float[3];
    private final float[] tAx = new float[6];
    private final float[] tAy = new float[6];
    private final float[] tBx = new float[6];
    private final float[] tBy = new float[6];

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
    }

    private void applyColor() {
        hsv[0] = hue;
        hsv[1] = sat / 100f;
        hsv[2] = 1f;
        baseColor = Color.HSVToColor(hsv);
    }

    public void loadPrefs() {
        lineWidth = prefs.getInt("line_width", 4);
        bandWidth = prefs.getInt("band_width", 14);
        lineAlpha = prefs.getInt("line_alpha", 235);
        bandAlpha = prefs.getInt("band_alpha", 60);
        ballRadius = prefs.getInt("ball_radius", 26);
        sensitivity = prefs.getInt("sensitivity", 10) / 10f;
        maxBanks = prefs.getInt("max_banks", 2);
        pocketW = prefs.getInt("pocket_w", 80);
        showPockets = prefs.getBoolean("show_pockets", true);
        useHandle = prefs.getBoolean("use_handle", true);
        hue = prefs.getInt("color_hue", 150);
        sat = prefs.getInt("color_sat", 100);
        applyColor();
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
        hue = (hue + 30) % 361;
        prefs.edit().putInt("color_hue", hue).apply();
        applyColor();
        invalidate();
    }

    public void setHidden(boolean h) { isHidden = h; invalidate(); }
    public void setTableLocked(boolean l) { isTableLocked = l; invalidate(); }

    private int tc(int a) {
        if (a < 0) a = 0;
        if (a > 255) a = 255;
        return Color.argb(a, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
    }

    private void drawAimSegment(Canvas c, float x1, float y1, float x2, float y2) {
        if (drawBand) c.drawLine(x1, y1, x2, y2, pBand);
        c.drawLine(x1, y1, x2, y2, pLine);
    }

    private void setTips(int i, float ax, float ay, float bx, float by) {
        tAx[i] = ax; tAy[i] = ay; tBx[i] = bx; tBy[i] = by;
    }

    // Tiap lubang = celah antara dua ujung bibir. Titik bidik dipilih di celah
    // yang paling lega dari kedua ujung bibir (selalu di dalam kotak meja).
    private void drawPocketLines(Canvas c, float minX, float minY, float maxX, float maxY) {
        float r = ballRadius;
        float w = Math.min(pocketW, Math.min(maxX - minX, maxY - minY) / 3f);
        float hs = Math.min(pocketW * 0.75f, (maxX - minX) / 4f);
        float mx = (minX + maxX) * 0.5f;

        setTips(0, minX + w, minY, minX, minY + w);
        setTips(1, mx - hs, minY, mx + hs, minY);
        setTips(2, maxX - w, minY, maxX, minY + w);
        setTips(3, minX + w, maxY, minX, maxY - w);
        setTips(4, mx - hs, maxY, mx + hs, maxY);
        setTips(5, maxX - w, maxY, maxX, maxY - w);

        int okA = Math.max(70, lineAlpha / 2);
        int badA = Math.max(22, okA / 4);
        pPocket.setColor(baseColor);
        pPocket.setStrokeWidth(Math.max(1.5f, lineWidth * 0.55f));
        float dotR = Math.max(3f, lineWidth);

        for (int i = 0; i < 6; i++) {
            float ax = tAx[i], ay = tAy[i], bx = tBx[i], by = tBy[i];
            float jax = ax - objX, jay = ay - objY;
            float jbx = bx - objX, jby = by - objY;
            float bestScore = -1e9f, bestM = -1f, bestPx = 0f, bestPy = 0f;

            for (int k = 0; k <= 10; k++) {
                float s = k / 10f;
                float px = ax + (bx - ax) * s;
                float py = ay + (by - ay) * s;
                float vx = px - objX, vy = py - objY;
                float dd = (float) Math.sqrt(vx * vx + vy * vy);
                if (dd < 1f) continue;
                float d1 = Math.abs(vx * jay - vy * jax) / dd;
                float d2 = Math.abs(vx * jby - vy * jbx) / dd;
                float m = Math.min(d1, d2);
                float score = m - Math.abs(s - 0.5f) * 2f;
                if (score > bestScore) {
                    bestScore = score; bestM = m; bestPx = px; bestPy = py;
                }
            }
            if (bestM < 0f) continue;

            boolean ok = bestM >= r;
            pPocket.setAlpha(ok ? okA : badA);
            c.drawLine(objX, objY, bestPx, bestPy, pPocket);
            if (ok) {
                pMarker.setStyle(Paint.Style.FILL);
                pMarker.setColor(tc(okA));
                c.drawCircle(bestPx, bestPy, dotR, pMarker);
            }
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (isHidden) return;

        final float r = ballRadius;
        final float minX = Math.min(tLeft, tRight);
        final float maxX = Math.max(tLeft, tRight);
        final float minY = Math.min(tTop, tBottom);
        final float maxY = Math.max(tTop, tBottom);

        pTable.setColor(Color.argb(Math.min(255, lineAlpha), 235, 240, 245));
        pTable.setStrokeWidth(2.5f);
        canvas.drawRect(minX, minY, maxX, maxY, pTable);

        if (!isTableLocked) {
            pMarker.setStyle(Paint.Style.FILL);
            pMarker.setColor(Color.argb(210, 255, 255, 255));
            canvas.drawCircle(tLeft, tTop, 16f, pMarker);
            canvas.drawCircle(tRight, tBottom, 16f, pMarker);
        }

        drawBand = bandWidth >= 1f && bandAlpha > 0;
        pBand.setColor(tc(bandAlpha));
        pBand.setStrokeWidth(Math.max(1f, bandWidth));
        pLine.setColor(tc(lineAlpha));
        pLine.setStrokeWidth(Math.max(1f, lineWidth));

        if (showPockets) drawPocketLines(canvas, minX, minY, maxX, maxY);

        float dx = objX - cueX;
        float dy = objY - cueY;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len > 1f) {
            float ux = dx / len;
            float uy = dy / len;

            drawAimSegment(canvas, cueX, cueY, objX, objY);

            // ghost ball: posisi bola putih saat menyentuh bola target
            float gx = objX - ux * (r * 2f);
            float gy = objY - uy * (r * 2f);
            pGhost.setColor(tc(Math.max(95, lineAlpha / 2)));
            pGhost.setStrokeWidth(Math.max(2f, lineWidth * 0.75f));
            canvas.drawCircle(gx, gy, r, pGhost);

            // pusat bola bergerak di kotak meja yang dipersempit sebesar jari-jari
            float cL = minX + r, cR = maxX - r, cT = minY + r, cB = maxY - r;
            if (cL > cR) { cL = (minX + maxX) / 2f; cR = cL; }
            if (cT > cB) { cT = (minY + maxY) / 2f; cB = cT; }

            float cx = objX, cy = objY, rdx = ux, rdy = uy;
            for (int b = 0; b <= maxBanks; b++) {
                float tx = Float.MAX_VALUE, ty = Float.MAX_VALUE;
                if (rdx > 1e-5f) tx = (cR - cx) / rdx;
                else if (rdx < -1e-5f) tx = (cL - cx) / rdx;
                if (rdy > 1e-5f) ty = (cB - cy) / rdy;
                else if (rdy < -1e-5f) ty = (cT - cy) / rdy;

                float t = Math.min(tx, ty);
                if (t == Float.MAX_VALUE || t > 8000f) break;
                if (t < 0f) t = 0f;

                float hx = cx + rdx * t;
                float hy = cy + rdy * t;
                drawAimSegment(canvas, cx, cy, hx, hy);
                if (b == maxBanks) break;

                boolean hitX = tx <= ty + 0.01f;
                boolean hitY = ty <= tx + 0.01f;

                float cpx = hitX ? (rdx > 0 ? maxX : minX) : hx;
                float cpy = hitY ? (rdy > 0 ? maxY : minY) : hy;

                pMarker.setStyle(Paint.Style.STROKE);
                pMarker.setStrokeWidth(2f);
                pMarker.setColor(tc(Math.max(90, lineAlpha / 2)));
                canvas.drawCircle(hx, hy, r, pMarker);
                pMarker.setStyle(Paint.Style.FILL);
                pMarker.setColor(tc(lineAlpha));
                canvas.drawCircle(cpx, cpy, Math.max(4f, lineWidth * 1.1f), pMarker);

                if (hitX) rdx = -rdx;
                if (hitY) rdy = -rdy;
                cx = hx;
                cy = hy;
            }
        }

        pMarker.setStyle(Paint.Style.STROKE);
        pMarker.setStrokeWidth(3.5f);
        pMarker.setColor(Color.argb(lineAlpha, 255, 255, 255));
        canvas.drawCircle(cueX, cueY, r, pMarker);

        pMarker.setColor(Color.argb(lineAlpha, 255, 70, 70));
        canvas.drawCircle(objX, objY, r, pMarker);

        if (useHandle) {
            drawH(canvas, cueX, cueY, Color.WHITE);
            drawH(canvas, objX, objY, Color.rgb(255, 70, 70));
        }
    }

    private void drawH(Canvas c, float bx, float by, int col) {
        float hy = by + handleOffsetY;
        int rr = Color.red(col), gg = Color.green(col), bb = Color.blue(col);
        pHandleBorder.setColor(Color.argb(230, rr, gg, bb));
        pHandleBorder.setStrokeWidth(3f);
        pHandleFill.setColor(Color.argb(70, rr, gg, bb));
        c.drawLine(bx, by + ballRadius, bx, hy - 22f, pHandleBorder);
        c.drawCircle(bx, hy, 22f, pHandleFill);
        c.drawCircle(bx, hy, 22f, pHandleBorder);
    }
}