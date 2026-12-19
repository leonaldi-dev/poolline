package com.leo.poolline;

import android.content.Context;
import android.content.SharedPreferences;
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

    private float lineWidth = 4f, ballRadius = 28f, sensitivity = 1.0f;
    private int lineAlpha = 220, maxBanks = 2, themeIdx = 0;
    private boolean showGhost = true, showHud = true, showPockets = true, showGlow = true, useHandle = true, showAnim = true;
    private float tLeft = 220f, tTop = 260f, tRight = 1900f, tBottom = 920f;
    private float cueX = 620f, cueY = 600f, objX = 1150f, objY = 520f;

    private int dragMode = 0; // 1=cue, 2=obj, 3=TL, 4=BR
    private float lastTouchX = 0f, lastTouchY = 0f, animPhase = 0f;
    private final float handleOffsetY = 95f, grabRadius = 70f;

    private final Paint pTable = new Paint(1), pLine = new Paint(1), pGlow = new Paint(1);
    private final Paint pPocket = new Paint(1), pGhost = new Paint(1), pMarker = new Paint(1);
    private final Paint pHudBg = new Paint(1), pHudText = new Paint(1), pHandle = new Paint(1);
    private final SharedPreferences prefs;

    public LineOverlayView(Context context) {
        super(context);
        prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        pTable.setStyle(Paint.Style.STROKE); pLine.setStyle(Paint.Style.STROKE);
        pGlow.setStyle(Paint.Style.STROKE); pPocket.setStyle(Paint.Style.STROKE);
        pGhost.setStyle(Paint.Style.STROKE); pGhost.setPathEffect(new DashPathEffect(new float[]{8, 8}, 0));
        pHudBg.setColor(Color.argb(190, 15, 20, 28)); pHudText.setColor(Color.WHITE); pHudText.setTextSize(30f);
        pHandle.setStyle(Paint.Style.STROKE);
        loadPrefs();
    }

    public void loadPrefs() {
        lineWidth = prefs.getInt("line_width", 4); lineAlpha = prefs.getInt("line_alpha", 220);
        ballRadius = prefs.getInt("ball_radius", 28); sensitivity = prefs.getInt("sensitivity", 10) / 10f;
        maxBanks = prefs.getInt("max_banks", 2); showGhost = prefs.getBoolean("show_ghost", true);
        showHud = prefs.getBoolean("show_hud", true); showPockets = prefs.getBoolean("show_pockets", true);
        showGlow = prefs.getBoolean("show_glow", true); useHandle = prefs.getBoolean("use_handle", true);
        showAnim = prefs.getBoolean("show_anim", true);
        themeIdx = prefs.getInt("theme_idx", 0) % MainActivity.THEME_COLORS.length;
    }

    public void cycleTheme() {
        themeIdx = (themeIdx + 1) % MainActivity.THEME_COLORS.length;
        prefs.edit().putInt("theme_idx", themeIdx).apply(); invalidate();
    }
    public void setHidden(boolean h) { isHidden = h; invalidate(); }
    public void setTableLocked(boolean l) {
        isTableLocked = l;
        if (dragMode == 3 || dragMode == 4) dragMode = 0;
        invalidate();
    }

    private int tc(int a) { int c = MainActivity.THEME_COLORS[themeIdx]; return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c)); }
    private float[][] getPockets() {
        float m = (tLeft + tRight) / 2f;
        return new float[][]{{tLeft, tTop}, {m, tTop}, {tRight, tTop}, {tLeft, tBottom}, {m, tBottom}, {tRight, tBottom}};
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas); if (isHidden) return;
        pTable.setColor(Color.argb(Math.min(255, lineAlpha), 220, 220, 220)); pTable.setStrokeWidth(3f);
        canvas.drawRect(tLeft, tTop, tRight, tBottom, pTable);
        if (!isTableLocked) {
            pMarker.setStyle(Paint.Style.FILL); pMarker.setColor(Color.argb(180, 255, 255, 255));
            canvas.drawCircle(tLeft, tTop, 16f, pMarker); canvas.drawCircle(tRight, tBottom, 16f, pMarker);
        }
        pLine.setColor(tc(lineAlpha)); pLine.setStrokeWidth(lineWidth);
        pGlow.setColor(tc(Math.max(25, lineAlpha / 4))); pGlow.setStrokeWidth(lineWidth * 3.2f);
        float[][] pks = getPockets();
        if (showPockets) {
            pPocket.setColor(tc(Math.max(40, lineAlpha / 2))); pPocket.setStrokeWidth(Math.max(1.5f, lineWidth * 0.6f));
            for (float[] pk : pks) canvas.drawLine(objX, objY, pk[0], pk[1], pPocket);
        }
        float dx = objX - cueX, dy = objY - cueY, len = (float) Math.hypot(dx, dy);
        if (len > 1f) {
            drawGL(canvas, cueX, cueY, objX, objY);
            float cx = objX, cy = objY, rdx = dx / len, rdy = dy / len;
            boolean pocketed = false; int banksUsed = 0;
            for (int b = 0; b <= maxBanks; b++) {
                float tMin = Float.MAX_VALUE; int w = 0;
                if (rdx < -1e-4f) { float t = (tLeft - cx) / rdx; if (t > 1f && t < tMin) { tMin = t; w = 1; } }
                if (rdx > 1e-4f) { float t = (tRight - cx) / rdx; if (t > 1f && t < tMin) { tMin = t; w = 2; } }
                if (rdy < -1e-4f) { float t = (tTop - cy) / rdy; if (t > 1f && t < tMin) { tMin = t; w = 3; } }
                if (rdy > 1e-4f) { float t = (tBottom - cy) / rdy; if (t > 1f && t < tMin) { tMin = t; w = 4; } }
                if (w == 0 || tMin > 5000f) break;
                float hx = cx + rdx * tMin, hy = cy + rdy * tMin;
                drawGL(canvas, cx, cy, hx, hy);
                if (showAnim) {
                    pMarker.setStyle(Paint.Style.FILL); pMarker.setColor(Color.WHITE);
                    canvas.drawCircle(cx + (hx - cx) * animPhase, cy + (hy - cy) * animPhase, lineWidth * 1.4f, pMarker);
                }
                pMarker.setStyle(Paint.Style.STROKE); pMarker.setStrokeWidth(3f); pMarker.setColor(tc(lineAlpha));
                canvas.drawCircle(hx, hy, 10f, pMarker);
                for (float[] pk : pks) {
                    if (Math.hypot(hx - pk[0], hy - pk[1]) <= ballRadius * 2.2f) {
                        pocketed = true; banksUsed = b; pMarker.setColor(Color.argb(220, 0, 255, 136));
                        canvas.drawCircle(pk[0], pk[1], ballRadius * (1.2f + 0.3f * (float) Math.sin(animPhase * 6.28)), pMarker);
                        break;
                    }
                }
                if (pocketed) break;
                cx = hx; cy = hy; if (w == 1 || w == 2) rdx = -rdx; else rdy = -rdy; banksUsed = b + 1;
            }
            int bp = -1; double bc = 999; float bd = 0, gx = 0, gy = 0;
            if (showGhost) {
                for (int i = 0; i < pks.length; i++) {
                    float vx = pks[i][0] - objX, vy = pks[i][1] - objY, d = (float) Math.hypot(vx, vy);
                    if (d < 1f) continue;
                    float dot = Math.max(-1f, Math.min(1f, (dx / len) * (vx / d) + (dy / len) * (vy / d)));
                    double ang = Math.toDegrees(Math.acos(dot));
                    if (ang <= 80 && ang < bc) { bc = ang; bp = i; bd = d; gx = objX - (vx / d) * ballRadius * 2f; gy = objY - (vy / d) * ballRadius * 2f; }
                }
                if (bp >= 0) { pGhost.setColor(tc(lineAlpha)); pGhost.setStrokeWidth(3f); canvas.drawCircle(gx, gy, ballRadius, pGhost); }
            }
            if (showHud) {
                String cut = bp >= 0 ? String.format(" | Cut %.0f deg -> P%d", bc, bp + 1) : "";
                String diff = "";
                if (bp >= 0) {
                    double s = (bc / 80.0) * 70.0 + (Math.min(bd, 1800f) / 1800.0) * 30.0;
                    diff = " | " + (s < 25 ? "Easy" : s < 50 ? "Medium" : s < 75 ? "Hard" : "Very hard");
                }
                String hud = (isTableLocked ? "Table Locked" : "Table Unlocked") + cut + diff + " | Banks: " + banksUsed + (pocketed ? " pocketed OK" : "");
                float tw = pHudText.measureText(hud), hcx = getWidth() / 2f;
                canvas.drawRoundRect(new RectF(hcx - tw / 2f - 24, 34, hcx + tw / 2f + 24, 92), 18f, 18f, pHudBg);
                canvas.drawText(hud, hcx - tw / 2f, 74, pHudText);
            }
        }
        pMarker.setStyle(Paint.Style.STROKE); pMarker.setStrokeWidth(4f);
        pMarker.setColor(Color.argb(lineAlpha, 255, 255, 255)); canvas.drawCircle(cueX, cueY, ballRadius, pMarker);
        pMarker.setColor(Color.argb(lineAlpha, 255, 90, 90)); canvas.drawCircle(objX, objY, ballRadius, pMarker);
        if (useHandle) { drawH(canvas, cueX, cueY, Color.WHITE); drawH(canvas, objX, objY, Color.rgb(255, 90, 90)); }
        if (showAnim) { animPhase += 0.018f; if (animPhase > 1f) animPhase = 0f; postInvalidateDelayed(33); }
    }

    private void drawGL(Canvas c, float x1, float y1, float x2, float y2) {
        if (showGlow) c.drawLine(x1, y1, x2, y2, pGlow);
        c.drawLine(x1, y1, x2, y2, pLine);
    }
    private void drawH(Canvas c, float bx, float by, int col) {
        float hy = by + handleOffsetY;
        pHandle.setColor(Color.argb(140, Color.red(col), Color.green(col), Color.blue(col)));
        pHandle.setStrokeWidth(2.5f); c.drawLine(bx, by + ballRadius, bx, hy - 22f, pHandle); c.drawCircle(bx, hy, 22f, pHandle);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (isHidden) return false;
        float x = e.getX(), y = e.getY();
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            lastTouchX = x; lastTouchY = y;
            if (!isTableLocked) {
                if (d(x, y, tLeft, tTop) <= grabRadius) { dragMode = 3; return true; }
                if (d(x, y, tRight, tBottom) <= grabRadius) { dragMode = 4; return true; }
            }
            if (d(x, y, cueX, useHandle ? cueY + handleOffsetY : cueY) <= grabRadius || d(x, y, cueX, cueY) <= grabRadius) { dragMode = 1; return true; }
            if (d(x, y, objX, useHandle ? objY + handleOffsetY : objY) <= grabRadius || d(x, y, objX, objY) <= grabRadius) { dragMode = 2; return true; }
            return false;
        }
        if (act == MotionEvent.ACTION_MOVE && dragMode != 0) {
            float dx = (x - lastTouchX) * sensitivity, dy = (y - lastTouchY) * sensitivity;
            lastTouchX = x; lastTouchY = y;
            if (dragMode == 1) { cueX += dx; cueY += dy; }
            else if (dragMode == 2) { objX += dx; objY += dy; }
            else if (!isTableLocked && dragMode == 3) { tLeft += dx; tTop += dy; }
            else if (!isTableLocked && dragMode == 4) { tRight += dx; tBottom += dy; }
            invalidate(); return true;
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            boolean wasDragging = dragMode != 0;
            dragMode = 0;
            return wasDragging;
        }
        return false;
    }
    private float d(float x1, float y1, float x2, float y2) { return (float) Math.hypot(x2 - x1, y2 - y1); }
}