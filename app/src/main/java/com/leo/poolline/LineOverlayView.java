package com.leo.poolline;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

public class LineOverlayView extends View {
    private boolean isHidden = false;
    private boolean showBounceLines = true;
    private boolean showAimLines = true;
    private final StickerRenderer stickerRenderer = new StickerRenderer();
    private boolean isTableLocked = false;
    private final RectF stickerBox = new RectF();
    private final RectF boxRect = new RectF();
    private final RectF hudRect = new RectF();

    private float lineWidth = 4f, bandWidth = 14f, ballRadius = 26f, sensitivity = 1.0f;
    private float pocketW = 80f, outlineW = 2f;
    private int lineAlpha = 235, bandAlpha = 60, maxBanks = 2, hue = 150, sat = 100;
    private int baseColor = Color.GREEN;
    private int outlineRgb = 0x000000;
    private boolean showPockets = true, drawBand = true;
    private boolean outlineOn = true, showBounceMarks = false;
    private boolean clampBalls = true;
    private boolean freeBankObj = false;
    private boolean showHud = true, bestPocket = true, liteDrag = true;
    private boolean dragging = false, liteNow = false;
    private int handleSize = 100, handleAlpha = 90, handleShape = 0;
    private int lastMoveId = -1;
    private float smoothX = 0f, smoothY = 0f;
    private static final float MOVE_SMOOTH = 0.75f;
    private float tLeft = 220f, tTop = 260f, tRight = 1900f, tBottom = 920f;
    private float cueX = 620f, cueY = 600f, objX = 1150f, objY = 520f;

    private final float[] hsv = new float[3];
    private final float[] tAx = new float[6];
    private final float[] tAy = new float[6];
    private final float[] tBx = new float[6];
    private final float[] tBy = new float[6];
    private final float[] pkPx = new float[6];
    private final float[] pkPy = new float[6];
    private final float[] pkDist = new float[6];
    private final float[] pkAng = new float[6];
    private final boolean[] pkOk = new boolean[6];
    private final boolean[] pkValid = new boolean[6];
    private int bestIdx = -1, hudIdx = -1;
    private float cT0, cT1;

    private final Paint pTable = new Paint(1);
    private final Paint pBand = new Paint(1);
    private final Paint pLine = new Paint(1);
    private final Paint pPocket = new Paint(1);
    private final Paint pGhost = new Paint(1);
    private final Paint pMarker = new Paint(1);
    private final Paint pOutline = new Paint(1);
    private final Paint pHandleFill = new Paint(1);
    private final Paint pHandleBorder = new Paint(1);
    private final Paint pHudBg = new Paint(1);
    private final Paint pHudText = new Paint(1);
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
        pOutline.setStyle(Paint.Style.STROKE);
        pOutline.setStrokeCap(Paint.Cap.ROUND);
        pGhost.setStyle(Paint.Style.STROKE);
        pHandleFill.setStyle(Paint.Style.FILL);
        pHandleBorder.setStyle(Paint.Style.STROKE);
        pHudBg.setColor(Color.argb(190, 15, 20, 28));
        pHudText.setColor(Color.WHITE);
        pHudText.setTextSize(28f);
        loadPrefs();
        loadMapping();
    }

    private void applyColor() {
        if (prefs != null && prefs.contains("line_color")) {
            baseColor = 0xFF000000 | (prefs.getInt("line_color", 0x00FF88) & 0xFFFFFF);
        } else {
            hsv[0] = hue;
            hsv[1] = sat / 100f;
            hsv[2] = 1f;
            baseColor = Color.HSVToColor(hsv);
        }
        float lum = (0.299f * Color.red(baseColor) + 0.587f * Color.green(baseColor) + 0.114f * Color.blue(baseColor)) / 255f;
        outlineRgb = lum < 0.35f ? 0xFFFFFF : 0x000000;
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
        outlineOn = prefs.getBoolean("outline_on", true);
        outlineW = prefs.getInt("outline_w", 2);
        showBounceMarks = prefs.getBoolean("show_bounce_marks", false);
        clampBalls = prefs.getBoolean("clamp_balls", true);
        showBounceLines = prefs.getBoolean("bounce_on", true);
        showAimLines = prefs.getBoolean("aim_on", true);
        showHud = prefs.getBoolean("show_hud", true);
        bestPocket = prefs.getBoolean("best_pocket", true);
        liteDrag = prefs.getBoolean("lite_drag", true);
        handleSize = prefs.getInt("handle_size", 100);
        handleAlpha = prefs.getInt("handle_alpha", 90);
        handleShape = prefs.getInt("handle_shape", 0);
        applyClamp();
        hue = prefs.getInt("color_hue", 150);
        sat = prefs.getInt("color_sat", 100);
        stickerRenderer.configure(prefs.getInt("sticker_color", 0), prefs.getInt("sticker_width", 3), prefs.getInt("sticker_alpha", 160));
        applyColor();
    }

    public void loadMapping() {
        tLeft = prefs.getFloat("map_t_left", 220f);
        tTop = prefs.getFloat("map_t_top", 260f);
        tRight = prefs.getFloat("map_t_right", 1900f);
        tBottom = prefs.getFloat("map_t_bottom", 920f);
        cueX = prefs.getFloat("map_cue_x", 620f);
        cueY = prefs.getFloat("map_cue_y", 600f);
        freeBankObj = prefs.getBoolean("free_bank_obj", false);
        objX = prefs.getFloat("map_obj_x", 1150f);
        objY = prefs.getFloat("map_obj_y", 520f);
        applyClamp();
    }

    private SharedPreferences.Editor mapEditor() {
        applyClamp();
        return prefs.edit()
                .putFloat("map_t_left", tLeft)
                .putFloat("map_t_top", tTop)
                .putFloat("map_t_right", tRight)
                .putFloat("map_t_bottom", tBottom)
                .putFloat("map_cue_x", cueX)
                .putFloat("map_cue_y", cueY)
                .putFloat("map_obj_x", objX)
                .putFloat("map_obj_y", objY)
                .putBoolean("table_locked", isTableLocked)
                .putBoolean("free_bank_obj", freeBankObj);
    }

    // simpan ringan (async), dipakai tiap jari dilepas
    public void saveMapping() { mapEditor().apply(); }

    // simpan sinkron, dipakai saat service dimatikan atau aplikasi ditutup
    public void saveMappingNow() { mapEditor().commit(); }

    public float getSens() { return sensitivity; }

    public int getHandleSize() {
        return Math.max(handleSize, Math.round(ballRadius * 2f + 12f));
    }

    public float px(int id) {
        return id == 1 ? cueX : id == 2 ? objX : id == 3 ? tLeft : tRight;
    }

    public float py(int id) {
        return id == 1 ? cueY : id == 2 ? objY : id == 3 ? tTop : tBottom;
    }

    public void moveTo(int id, float x, float y) {
        if (lastMoveId != id) {
            lastMoveId = id;
            smoothX = x;
            smoothY = y;
        } else {
            smoothX += (x - smoothX) * MOVE_SMOOTH;
            smoothY += (y - smoothY) * MOVE_SMOOTH;
        }

        float sx = smoothX;
        float sy = smoothY;

        if (id == 1) {
            cueX = sx;
            cueY = sy;
            applyClamp();
        } else if (id == 2) {
            freeBankObj = true;
            objX = sx;
            objY = sy;
            if (getWidth() > 0 && getHeight() > 0) {
                objX = Math.max(12f, Math.min(getWidth() - 12f, objX));
                objY = Math.max(12f, Math.min(getHeight() - 12f, objY));
            }
        } else if (id == 3) {
            tLeft = sx;
            tTop = sy;
            applyClamp();
        } else {
            tRight = sx;
            tBottom = sy;
            applyClamp();
        }
        invalidate();
    }

    public void setDragging(boolean d) {
        if (dragging != d) {
            dragging = d;
            lastMoveId = -1;
            invalidate();
        }
    }

    public void resetTable(int vw, int vh) {
        if (getWidth() > 0) vw = getWidth();
        if (getHeight() > 0) vh = getHeight();
        if (vw <= 0 || vh <= 0) return;
        tLeft = vw * 0.14f;
        tRight = vw * 0.86f;
        tTop = vh * 0.24f;
        tBottom = vh * 0.84f;
        cueX = tLeft + (tRight - tLeft) * 0.30f;
        cueY = (tTop + tBottom) * 0.5f;
        objX = tLeft + (tRight - tLeft) * 0.60f;
        objY = (tTop + tBottom) * 0.45f;
        freeBankObj = false;
        lastMoveId = -1;
        saveMapping();
        invalidate();
    }

    private void applyClamp() {
        if (!clampBalls) return;
        float mnX = Math.min(tLeft, tRight), mxX = Math.max(tLeft, tRight);
        float mnY = Math.min(tTop, tBottom), mxY = Math.max(tTop, tBottom);
        cueX = Math.max(mnX, Math.min(mxX, cueX));
        cueY = Math.max(mnY, Math.min(mxY, cueY));
        if (!freeBankObj) {
            objX = Math.max(mnX, Math.min(mxX, objX));
            objY = Math.max(mnY, Math.min(mxY, objY));
        }
    }

    public int getBaseColor() { return baseColor; }

    public void cycleTheme() {
        float[] hh = new float[3];
        Color.colorToHSV(baseColor, hh);
        if (hh[1] < 0.15f || hh[2] < 0.3f) { hh[0] = hue; hh[1] = 1f; hh[2] = 1f; }
        hh[0] = (hh[0] + 30f) % 360f;
        hue = Math.round(hh[0]);
        sat = Math.round(hh[1] * 100f);
        prefs.edit().putInt("line_color", Color.HSVToColor(hh) & 0xFFFFFF).putInt("color_hue", hue).putInt("color_sat", sat).apply();
        applyColor();
        invalidate();
    }

    public void setHidden(boolean h) { isHidden = h; invalidate(); }
    public void setBounceLinesEnabled(boolean b) { showBounceLines = b; prefs.edit().putBoolean("bounce_on", b).apply(); invalidate(); }
    public boolean isBounceLinesEnabled() { return showBounceLines; }
    public boolean isShowAimLines() { return showAimLines; }
    public void setShowAimLines(boolean show) { showAimLines = show; prefs.edit().putBoolean("aim_on", show).apply(); invalidate(); }
    public StickerRenderer getStickerRenderer() { return stickerRenderer; }
    public void setTableLocked(boolean l) { isTableLocked = l; lastMoveId = -1; invalidate(); }

    private int tc(int a) {
        if (a < 0) a = 0;
        if (a > 255) a = 255;
        return Color.argb(a, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
    }

    private void drawOutlinedLine(Canvas c, float x1, float y1, float x2, float y2, Paint core, int coreAlpha, float factor) {
        if (outlineOn && outlineW > 0f && !liteNow) {
            pOutline.setStrokeWidth(core.getStrokeWidth() + outlineW * 2f * factor);
            pOutline.setColor(Color.argb(Math.min(220, coreAlpha), (outlineRgb >> 16) & 255, (outlineRgb >> 8) & 255, outlineRgb & 255));
            c.drawLine(x1, y1, x2, y2, pOutline);
        }
        c.drawLine(x1, y1, x2, y2, core);
    }

    private void drawAimSegment(Canvas c, float x1, float y1, float x2, float y2) {
        if (drawBand) c.drawLine(x1, y1, x2, y2, pBand);
        drawOutlinedLine(c, x1, y1, x2, y2, pLine, lineAlpha, 1f);
    }

    private void setTips(int i, float ax, float ay, float bx, float by) {
        tAx[i] = ax; tAy[i] = ay; tBx[i] = bx; tBy[i] = by;
    }

    private boolean clipTest(float p, float q) {
        if (Math.abs(p) < 1e-6f) return q >= 0f;
        float r = q / p;
        if (p < 0f) {
            if (r > cT1) return false;
            if (r > cT0) cT0 = r;
        } else {
            if (r < cT0) return false;
            if (r < cT1) cT1 = r;
        }
        return true;
    }

    // Tiap lubang = celah antara dua ujung bibir. Titik bidik dipilih di celah yang
    // paling lega. Lubang dengan celah terlebar ditandai sebagai "terbaik", dan lubang
    // dengan sudut potong paling kecil dipakai untuk HUD.
    private void computePockets(float minX, float minY, float maxX, float maxY, boolean hasAim, float ux, float uy) {
        float w = Math.min(pocketW, Math.min(maxX - minX, maxY - minY) / 3f);
        float hs = Math.min(pocketW * 0.75f, (maxX - minX) / 4f);
        float mx = (minX + maxX) * 0.5f;

        setTips(0, minX + w, minY, minX, minY + w);
        setTips(1, mx - hs, minY, mx + hs, minY);
        setTips(2, maxX - w, minY, maxX, minY + w);
        setTips(3, minX + w, maxY, minX, maxY - w);
        setTips(4, mx - hs, maxY, mx + hs, maxY);
        setTips(5, maxX - w, maxY, maxX, maxY - w);

        bestIdx = -1;
        hudIdx = -1;
        float bestMargin = -1f;
        float bestAng = 999f;

        for (int i = 0; i < 6; i++) {
            pkValid[i] = false;
            float ax = tAx[i], ay = tAy[i], bx = tBx[i], by = tBy[i];
            float jax = ax - objX, jay = ay - objY;
            float jbx = bx - objX, jby = by - objY;
            float bScore = -1e9f, bM = -1f, bPx = 0f, bPy = 0f;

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
                if (score > bScore) {
                    bScore = score; bM = m; bPx = px; bPy = py;
                }
            }
            if (bM < 0f) continue;

            float vx = bPx - objX, vy = bPy - objY;
            float dd = (float) Math.sqrt(vx * vx + vy * vy);
            pkValid[i] = true;
            pkPx[i] = bPx;
            pkPy[i] = bPy;
            pkDist[i] = dd;
            pkOk[i] = bM >= ballRadius;

            float ang = 180f;
            if (hasAim && dd > 1f) {
                float dot = (ux * vx + uy * vy) / dd;
                if (dot > 1f) dot = 1f;
                else if (dot < -1f) dot = -1f;
                ang = (float) Math.toDegrees(Math.acos(dot));
            }
            pkAng[i] = ang;

            if (pkOk[i] && bM > bestMargin) { bestMargin = bM; bestIdx = i; }
            if (ang <= 80f && ang < bestAng) { bestAng = ang; hudIdx = i; }
        }
    }

    private void drawPockets(Canvas c, float minX, float minY, float maxX, float maxY) {
        int okA = Math.max(70, lineAlpha / 2);
        int badA = Math.max(22, okA / 4);
        float baseW = Math.max(1.5f, lineWidth * 0.55f);
        float dotR = Math.max(3f, lineWidth);
        float e = 0.5f;
        pPocket.setColor(baseColor);

        for (int i = 0; i < 6; i++) {
            if (!pkValid[i]) continue;
            boolean ok = pkOk[i];
            int a = ok ? okA : badA;
            float wd = baseW;
            if (bestPocket && ok) {
                if (i == bestIdx) {
                    a = Math.min(255, Math.max(okA, lineAlpha));
                    wd = baseW * 1.7f;
                } else {
                    a = Math.max(badA, Math.round(okA * 0.5f));
                }
            }
            pPocket.setAlpha(a);
            pPocket.setStrokeWidth(wd);

            float sdx = pkPx[i] - objX, sdy = pkPy[i] - objY;
            cT0 = 0f;
            cT1 = 1f;
            if (clipTest(-sdx, objX - (minX - e)) && clipTest(sdx, (maxX + e) - objX)
                    && clipTest(-sdy, objY - (minY - e)) && clipTest(sdy, (maxY + e) - objY)
                    && cT1 > cT0) {
                float x0 = objX + sdx * cT0, y0 = objY + sdy * cT0;
                float x1 = objX + sdx * cT1, y1 = objY + sdy * cT1;
                drawOutlinedLine(c, x0, y0, x1, y1, pPocket, a, 0.5f);
                if (ok && cT1 > 0.98f) {
                    float cpx = Math.max(minX + dotR, Math.min(maxX - dotR, pkPx[i]));
                    float cpy = Math.max(minY + dotR, Math.min(maxY - dotR, pkPy[i]));
                    pMarker.setStyle(Paint.Style.FILL);
                    pMarker.setColor(tc(a));
                    c.drawCircle(cpx, cpy, dotR, pMarker);
                }
            }
        }
    }

    private void drawHud(Canvas c) {
        String hud;
        if (hudIdx >= 0) {
            float ang = pkAng[hudIdx];
            float s = (ang / 80f) * 70f + (Math.min(pkDist[hudIdx], 1800f) / 1800f) * 30f;
            if (!pkOk[hudIdx]) s += 25f;
            String diff = s < 25f ? "Mudah" : s < 50f ? "Sedang" : s < 75f ? "Sulit" : "Sangat sulit";
            hud = "Potong " + Math.round(ang) + "\u00B0 > L" + (hudIdx + 1) + " | " + diff;
        } else {
            hud = "Tidak mengarah ke lubang";
        }
        float tw = pHudText.measureText(hud);
        float cx = getWidth() / 2f;
        hudRect.set(cx - tw / 2f - 24f, 34f, cx + tw / 2f + 24f, 92f);
        c.drawRoundRect(hudRect, 18f, 18f, pHudBg);
        c.drawText(hud, cx - tw / 2f, 74f, pHudText);
    }

    // kotak/lingkaran di sekeliling bola = area sentuh untuk menggeser
    private void drawBallBox(Canvas c, float bx, float by, int col) {
        if (handleAlpha <= 0) return;
        float half = getHandleSize() * 0.5f;
        int rr = Color.red(col), gg = Color.green(col), bb = Color.blue(col);
        pHandleFill.setColor(Color.argb(handleAlpha * 35 / 100, rr, gg, bb));
        pHandleBorder.setColor(Color.argb(handleAlpha, rr, gg, bb));
        pHandleBorder.setStrokeWidth(2.5f);
        if (handleShape == 1) {
            c.drawCircle(bx, by, half, pHandleFill);
            c.drawCircle(bx, by, half, pHandleBorder);
        } else {
            boxRect.set(bx - half, by - half, bx + half, by + half);
            float rad = Math.min(14f, half * 0.25f);
            c.drawRoundRect(boxRect, rad, rad, pHandleFill);
            c.drawRoundRect(boxRect, rad, rad, pHandleBorder);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (isHidden) return;
        applyClamp();
        liteNow = dragging && liteDrag;

        final float r = ballRadius;
        final float minX = Math.min(tLeft, tRight);
        final float maxX = Math.max(tLeft, tRight);
        final float minY = Math.min(tTop, tBottom);
        final float maxY = Math.max(tTop, tBottom);

        stickerRenderer.syncWithPrimaryColor(baseColor);
        stickerBox.set(minX, minY, maxX, maxY);
        stickerRenderer.draw(canvas, stickerBox);
        if (!showAimLines) return;

        // kotak putih hanya tampil saat meja belum dikunci
        if (!isTableLocked) {
            pTable.setColor(Color.argb(Math.min(255, lineAlpha), 235, 240, 245));
            pTable.setStrokeWidth(2.5f);
            canvas.drawRect(minX, minY, maxX, maxY, pTable);
            pMarker.setStyle(Paint.Style.FILL);
            pMarker.setColor(Color.argb(210, 255, 255, 255));
            canvas.drawCircle(tLeft, tTop, 16f, pMarker);
            canvas.drawCircle(tRight, tBottom, 16f, pMarker);
        }

        drawBand = bandWidth >= 1f && bandAlpha > 0 && !liteNow;
        pBand.setColor(tc(bandAlpha));
        pBand.setStrokeWidth(Math.max(1f, bandWidth));
        pLine.setColor(tc(lineAlpha));
        pLine.setStrokeWidth(Math.max(1f, lineWidth));

        float dx = objX - cueX;
        float dy = objY - cueY;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        boolean hasAim = len > 1f;
        float ux = 0f, uy = 0f;
        if (hasAim) {
            ux = dx / len;
            uy = dy / len;
        }

        computePockets(minX, minY, maxX, maxY, hasAim, ux, uy);
        if (showPockets) drawPockets(canvas, minX, minY, maxX, maxY);

        if (hasAim) {
            drawAimSegment(canvas, cueX, cueY, objX, objY);

            // ghost ball: posisi bola putih saat menyentuh bola target
            float gx = objX - ux * (r * 2f);
            float gy = objY - uy * (r * 2f);
            pGhost.setColor(tc(Math.max(95, lineAlpha / 2)));
            pGhost.setStrokeWidth(Math.max(2f, lineWidth * 0.75f));
            if (showBounceLines) canvas.drawCircle(gx, gy, r, pGhost);

            // pusat bola bergerak di kotak meja yang dipersempit sebesar jari-jari.
            // Ban yang sudah terlewati diabaikan, jadi garis pantul bebas keluar kotak putih.
            float cL = minX + r, cR = maxX - r, cT = minY + r, cB = maxY - r;
            if (cL > cR) { cL = (minX + maxX) / 2f; cR = cL; }
            if (cT > cB) { cT = (minY + maxY) / 2f; cB = cT; }

            float cx = objX, cy = objY, rdx = ux, rdy = uy;
            for (int b = 0; showBounceLines && b <= maxBanks; b++) {
                float tx = Float.MAX_VALUE, ty = Float.MAX_VALUE;
                if (rdx > 1e-5f) {
                    float t = (cR - cx) / rdx;
                    if (t > 0.5f) tx = t; else if (cx >= minX && cx <= maxX) tx = 0f;
                } else if (rdx < -1e-5f) {
                    float t = (cL - cx) / rdx;
                    if (t > 0.5f) tx = t; else if (cx >= minX && cx <= maxX) tx = 0f;
                }
                if (rdy > 1e-5f) {
                    float t = (cB - cy) / rdy;
                    if (t > 0.5f) ty = t; else if (cy >= minY && cy <= maxY) ty = 0f;
                } else if (rdy < -1e-5f) {
                    float t = (cT - cy) / rdy;
                    if (t > 0.5f) ty = t; else if (cy >= minY && cy <= maxY) ty = 0f;
                }

                float t = Math.min(tx, ty);
                boolean hit = t != Float.MAX_VALUE;
                if (!hit) t = 4000f;

                float hx = cx + rdx * t;
                float hy = cy + rdy * t;
                drawAimSegment(canvas, cx, cy, hx, hy);
                if (!hit || b == maxBanks) break;

                boolean hitX = tx <= ty + 0.01f;
                boolean hitY = ty <= tx + 0.01f;

                if (showBounceMarks) {
                    float cpx = hitX ? (rdx > 0 ? maxX : minX) : hx;
                    float cpy = hitY ? (rdy > 0 ? maxY : minY) : hy;
                    pMarker.setStyle(Paint.Style.STROKE);
                    pMarker.setStrokeWidth(2f);
                    pMarker.setColor(tc(Math.max(90, lineAlpha / 2)));
                    canvas.drawCircle(hx, hy, r, pMarker);
                    pMarker.setStyle(Paint.Style.FILL);
                    pMarker.setColor(tc(lineAlpha));
                    canvas.drawCircle(cpx, cpy, Math.max(4f, lineWidth * 1.1f), pMarker);
                }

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

        drawBallBox(canvas, cueX, cueY, Color.WHITE);
        drawBallBox(canvas, objX, objY, Color.rgb(255, 70, 70));

        if (showHud) drawHud(canvas);
    }

    public void clampToViewport(int vw, int vh) {
        if (vw <= 0 || vh <= 0) return;
        float pad = 24f;
        float maxW = Math.max(120f, vw - pad * 2f);
        float maxH = Math.max(120f, vh - pad * 2f);

        float curW = Math.abs(tRight - tLeft);
        float curH = Math.abs(tBottom - tTop);

        if (curW > maxW || curH > maxH) {
            float scale = Math.min(maxW / Math.max(1f, curW), maxH / Math.max(1f, curH));
            float cx = (tLeft + tRight) * 0.5f;
            float cy = (tTop + tBottom) * 0.5f;
            float nw = curW * scale * 0.5f;
            float nh = curH * scale * 0.5f;
            tLeft = cx - nw;
            tRight = cx + nw;
            tTop = cy - nh;
            tBottom = cy + nh;
        }

        float dx = 0f, dy = 0f;
        float mnX = Math.min(tLeft, tRight), mxX = Math.max(tLeft, tRight);
        float mnY = Math.min(tTop, tBottom), mxY = Math.max(tTop, tBottom);
        if (mnX < pad) dx = pad - mnX;
        else if (mxX > vw - pad) dx = (vw - pad) - mxX;
        if (mnY < pad) dy = pad - mnY;
        else if (mxY > vh - pad) dy = (vh - pad) - mxY;

        tLeft += dx; tRight += dx;
        tTop += dy; tBottom += dy;

        cueX = Math.max(pad, Math.min(vw - pad, cueX));
        cueY = Math.max(pad, Math.min(vh - pad, cueY));
        objX = Math.max(pad, Math.min(vw - pad, objX));
        objY = Math.max(pad, Math.min(vh - pad, objY));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            clampToViewport(w, h);
        }
    }
}