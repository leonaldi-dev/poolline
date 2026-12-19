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

    // batas sudut masuk lubang (cos 62 derajat untuk sudut meja, cos 48 derajat untuk lubang tengah)
    private static final float COS_CORNER = 0.4695f;
    private static final float COS_SIDE = 0.6691f;

    private final float[] pkX = new float[6];
    private final float[] pkY = new float[6];
    private final float[] pkAx = new float[6];
    private final float[] pkAy = new float[6];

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

    private void setPk(int i, float x, float y, float ax, float ay) {
        pkX[i] = x; pkY[i] = y; pkAx[i] = ax; pkAy[i] = ay;
    }

    private void drawAimSegment(Canvas c, float x1, float y1, float x2, float y2) {
        c.drawLine(x1, y1, x2, y2, pBand);
        c.drawLine(x1, y1, x2, y2, pLine);
    }

    private void drawPocketLines(Canvas c, float minX, float minY, float maxX, float maxY) {
        float r = ballRadius;
        float inC = r * 0.7f;
        float inS = r * 0.35f;
        float mx = (minX + maxX) / 2f;
        setPk(0, minX + inC, minY + inC, -0.7071f, -0.7071f);
        setPk(1, mx, minY + inS, 0f, -1f);
        setPk(2, maxX - inC, minY + inC, 0.7071f, -0.7071f);
        setPk(3, minX + inC, maxY - inC, -0.7071f, 0.7071f);
        setPk(4, mx, maxY - inS, 0f, 1f);
        setPk(5, maxX - inC, maxY - inC, 0.7071f, 0.7071f);

        int base = tc(Math.max(65, lineAlpha / 2));
        int okA = Color.alpha(base);
        int badA = Math.max(18, okA / 4);
        pPocket.setColor(base);
        pPocket.setStrokeWidth(Math.max(1.5f, lineWidth * 0.55f));
        float dotR = Math.max(3f, lineWidth * 0.9f);

        for (int i = 0; i < 6; i++) {
            float vx = pkX[i] - objX;
            float vy = pkY[i] - objY;
            float d = (float) Math.sqrt(vx * vx + vy * vy);
            if (d < 2f) continue;
            float cosA = (vx * pkAx[i] + vy * pkAy[i]) / d;
            boolean ok = cosA >= ((i == 1 || i == 4) ? COS_SIDE : COS_CORNER);
            pPocket.setAlpha(ok ? okA : badA);
            c.drawLine(objX, objY, pkX[i], pkY[i], pPocket);
            if (ok) {
                pMarker.setStyle(Paint.Style.FILL);
                pMarker.setColor(base);
                c.drawCircle(pkX[i], pkY[i], dotR, pMarker);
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

        pBand.setColor(tc(Math.max(36, lineAlpha / 4)));
        pBand.setStrokeWidth(Math.max(14f, lineWidth * 4.5f));
        pLine.setColor(tc(lineAlpha));
        pLine.setStrokeWidth(Math.max(2f, lineWidth * 0.85f));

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

            // area gerak pusat bola = kotak meja dipersempit sebesar jari-jari bola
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

                // titik kontak di garis ban (sisi luar bola)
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