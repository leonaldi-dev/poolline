package com.leo.poolline;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class LineOverlayView extends View {

    public static final int HANDLE_NONE = -1;
    public static final int HANDLE_TABLE_TL = 0;
    public static final int HANDLE_TABLE_TR = 1;
    public static final int HANDLE_TABLE_BR = 2;
    public static final int HANDLE_TABLE_BL = 3;
    public static final int HANDLE_CUE = 4;
    public static final int HANDLE_OBJ = 5;
    public static final int HANDLE_BANK_CUE = 6;
    public static final int HANDLE_TABLE_MOVE = 7;

    private static final float TOUCH_SLOP_PX = 8f;
    private static final float SMOOTH_FACTOR = 0.72f;

    private final SharedPreferences prefs;

    private final Paint aimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint aimGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ballLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ballLineGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bouncePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bounceGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bankRayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bankBouncePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint tableBoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tableFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cornerHandlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cornerHandleStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cueHandlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint objHandlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bankHandlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final StickerRenderer stickerRenderer = new StickerRenderer();

    private final Path cuePath = new Path();
    private final Path objPath = new Path();
    private final Path bankPath = new Path();

    private float tLeft, tTop, tRight, tBottom;
    private float cueX, cueY;
    private float objX, objY;
    private float bankCueX, bankCueY;

    private boolean hasBankCircle = false;
    private boolean showTableMapping = true;
    private boolean showBallMapping = true;
    private boolean isTableLocked = false;
    private boolean isHidden = false;

    private int activeHandle = HANDLE_NONE;
    private boolean dragCommitted = false;
    private float dragStartX = 0f;
    private float dragStartY = 0f;
    private float lastTouchX = 0f;
    private float lastTouchY = 0f;
    private float moveStartLeft, moveStartTop, moveStartRight, moveStartBottom;
    private float moveStartCueX, moveStartCueY, moveStartObjX, moveStartObjY;

    private int primaryColor = Color.rgb(0, 255, 153);
    private int strokeWidthPx = 4;
    private int glowAlpha = 125;
    private int bounceCount = 1;
    private boolean showAimLine = true;
    private boolean showBallLine = true;
    private boolean showBankRay = false;

    private final List<Float> cuePts = new ArrayList<>();
    private final List<Float> objPts = new ArrayList<>();
    private final List<Float> bankPts = new ArrayList<>();

    public LineOverlayView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        prefs = context.getSharedPreferences("pool_prefs", Context.MODE_PRIVATE);
        initPaints();
        loadSettings();
        loadMapping();
    }

    private void initPaints() {
        aimPaint.setStyle(Paint.Style.STROKE);
        aimPaint.setStrokeCap(Paint.Cap.ROUND);
        aimPaint.setStrokeJoin(Paint.Join.ROUND);

        aimGlowPaint.setStyle(Paint.Style.STROKE);
        aimGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        aimGlowPaint.setStrokeJoin(Paint.Join.ROUND);

        ballLinePaint.setStyle(Paint.Style.STROKE);
        ballLinePaint.setStrokeCap(Paint.Cap.ROUND);
        ballLinePaint.setStrokeJoin(Paint.Join.ROUND);

        ballLineGlowPaint.setStyle(Paint.Style.STROKE);
        ballLineGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        ballLineGlowPaint.setStrokeJoin(Paint.Join.ROUND);

        bouncePaint.setStyle(Paint.Style.STROKE);
        bouncePaint.setStrokeCap(Paint.Cap.ROUND);
        bouncePaint.setStrokeJoin(Paint.Join.ROUND);
        bouncePaint.setPathEffect(new DashPathEffect(new float[]{14f, 10f}, 0f));

        bounceGlowPaint.setStyle(Paint.Style.STROKE);
        bounceGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        bounceGlowPaint.setStrokeJoin(Paint.Join.ROUND);
        bounceGlowPaint.setPathEffect(new DashPathEffect(new float[]{14f, 10f}, 0f));

        bankRayPaint.setStyle(Paint.Style.STROKE);
        bankRayPaint.setStrokeCap(Paint.Cap.ROUND);
        bankRayPaint.setStrokeJoin(Paint.Join.ROUND);

        bankBouncePaint.setStyle(Paint.Style.STROKE);
        bankBouncePaint.setStrokeCap(Paint.Cap.ROUND);
        bankBouncePaint.setStrokeJoin(Paint.Join.ROUND);
        bankBouncePaint.setPathEffect(new DashPathEffect(new float[]{12f, 8f}, 0f));

        tableBoxPaint.setStyle(Paint.Style.STROKE);
        tableBoxPaint.setStrokeWidth(3f);
        tableBoxPaint.setColor(Color.argb(230, 255, 255, 255));

        tableFillPaint.setStyle(Paint.Style.FILL);
        tableFillPaint.setColor(Color.argb(14, 0, 255, 153));

        cornerHandlePaint.setStyle(Paint.Style.FILL);
        cornerHandlePaint.setColor(Color.argb(225, 255, 255, 255));

        cornerHandleStroke.setStyle(Paint.Style.STROKE);
        cornerHandleStroke.setStrokeWidth(2.5f);
        cornerHandleStroke.setColor(Color.argb(240, 15, 23, 42));

        cueHandlePaint.setStyle(Paint.Style.FILL);
        cueHandlePaint.setColor(Color.argb(235, 255, 255, 255));

        objHandlePaint.setStyle(Paint.Style.FILL);
        objHandlePaint.setColor(Color.argb(235, 255, 214, 10));

        bankHandlePaint.setStyle(Paint.Style.FILL);
        bankHandlePaint.setColor(Color.argb(235, 56, 189, 248));

        handleRingPaint.setStyle(Paint.Style.STROKE);
        handleRingPaint.setStrokeWidth(2.5f);
        handleRingPaint.setColor(Color.argb(240, 15, 23, 42));

        applyVisualStyles();
    }

    private void applyVisualStyles() {
        int r = Color.red(primaryColor);
        int g = Color.green(primaryColor);
        int b = Color.blue(primaryColor);

        aimPaint.setColor(Color.argb(245, r, g, b));
        aimPaint.setStrokeWidth(strokeWidthPx);

        aimGlowPaint.setColor(Color.argb(glowAlpha, r, g, b));
        aimGlowPaint.setStrokeWidth(strokeWidthPx * 3.2f);

        ballLinePaint.setColor(Color.argb(235, r, g, b));
        ballLinePaint.setStrokeWidth(Math.max(2f, strokeWidthPx * 0.9f));

        ballLineGlowPaint.setColor(Color.argb((int) (glowAlpha * 0.85f), r, g, b));
        ballLineGlowPaint.setStrokeWidth(strokeWidthPx * 2.8f);

        bouncePaint.setColor(Color.argb(210, 255, 255, 255));
        bouncePaint.setStrokeWidth(Math.max(2f, strokeWidthPx * 0.85f));

        bounceGlowPaint.setColor(Color.argb((int) (glowAlpha * 0.65f), r, g, b));
        bounceGlowPaint.setStrokeWidth(strokeWidthPx * 2.4f);

        bankRayPaint.setColor(Color.argb(235, 56, 189, 248));
        bankRayPaint.setStrokeWidth(Math.max(2f, strokeWidthPx * 0.9f));

        bankBouncePaint.setColor(Color.argb(220, 250, 204, 21));
        bankBouncePaint.setStrokeWidth(Math.max(2f, strokeWidthPx * 0.85f));

        tableFillPaint.setColor(Color.argb(14, r, g, b));
        stickerRenderer.syncWithPrimaryColor(primaryColor);
    }

    public void loadSettings() {
        int colorIdx = prefs.getInt("line_color_idx", 0);
        switch (colorIdx) {
            case 1: primaryColor = Color.rgb(0, 229, 255); break;
            case 2: primaryColor = Color.rgb(255, 59, 92); break;
            case 3: primaryColor = Color.rgb(255, 214, 10); break;
            case 4: primaryColor = Color.rgb(255, 255, 255); break;
            case 5: primaryColor = Color.rgb(191, 90, 242); break;
            default: primaryColor = Color.rgb(0, 255, 153); break;
        }

        strokeWidthPx = Math.max(2, Math.min(12, prefs.getInt("line_width", 4)));
        int glowPct = Math.max(0, Math.min(100, prefs.getInt("glow_pct", 50)));
        glowAlpha = (int) (glowPct * 2.5f);
        bounceCount = Math.max(1, Math.min(2, prefs.getInt("bounce_count", 1)));
        showAimLine = prefs.getBoolean("show_aim_line", true);
        showBallLine = prefs.getBoolean("show_ball_line", true);
        showBankRay = prefs.getBoolean("show_bank_ray", false);
        isTableLocked = prefs.getBoolean("table_locked", false);

        int stkLevel = prefs.getInt("sticker_level", 0);
        int stkColorMode = prefs.getInt("sticker_color_mode", 0);
        int stkWidthSteps = prefs.getInt("sticker_width_steps", 3);
        int stkAlpha = prefs.getInt("sticker_alpha", 160);

        stickerRenderer.setLevel(stkLevel);
        stickerRenderer.configure(stkColorMode, stkWidthSteps, stkAlpha);

        applyVisualStyles();
        invalidate();
    }

    public void loadMapping() {
        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;

        float defL = w * 0.14f;
        float defR = w * 0.86f;
        float defT = h * 0.20f;
        float defB = h * 0.80f;

        tLeft = prefs.getFloat("map_t_left", defL);
        tTop = prefs.getFloat("map_t_top", defT);
        tRight = prefs.getFloat("map_t_right", defR);
        tBottom = prefs.getFloat("map_t_bottom", defB);

        cueX = prefs.getFloat("map_cue_x", (tLeft + tRight) * 0.32f);
        cueY = prefs.getFloat("map_cue_y", (tTop + tBottom) * 0.50f);

        objX = prefs.getFloat("map_obj_x", (tLeft + tRight) * 0.68f);
        objY = prefs.getFloat("map_obj_y", (tTop + tBottom) * 0.42f);

        hasBankCircle = prefs.getBoolean("map_has_bank", false);
        bankCueX = prefs.getFloat("map_bank_x", cueX);
        bankCueY = prefs.getFloat("map_bank_y", cueY - 60f);

        clampAllToViewport(w, h);
        clampBallsToTableBox();
        if (!hasBankCircle) {
            bankCueX = Math.max(24f, Math.min(w - 24f, cueX));
            bankCueY = Math.max(24f, Math.min(h - 24f, cueY - 56f));
        }
        invalidate();
    }

    public void saveMapping() {
        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        clampAllToViewport(w, h);
        clampBallsToTableBox();
        prefs.edit()
                .putFloat("map_t_left", tLeft)
                .putFloat("map_t_top", tTop)
                .putFloat("map_t_right", tRight)
                .putFloat("map_t_bottom", tBottom)
                .putFloat("map_cue_x", cueX)
                .putFloat("map_cue_y", cueY)
                .putFloat("map_obj_x", objX)
                .putFloat("map_obj_y", objY)
                .putBoolean("map_has_bank", hasBankCircle)
                .putFloat("map_bank_x", bankCueX)
                .putFloat("map_bank_y", bankCueY)
                .putBoolean("table_locked", isTableLocked)
                .commit();
    }

    public void setTableMappingVisible(boolean visible) {
        this.showTableMapping = visible;
        invalidate();
    }

    public void setBallMappingVisible(boolean visible) {
        this.showBallMapping = visible;
        invalidate();
    }

    public void setTableLocked(boolean locked) {
        this.isTableLocked = locked;
        if (locked) {
            saveMapping();
        }
        invalidate();
    }

    public void setHidden(boolean hidden) {
        this.isHidden = hidden;
        invalidate();
    }

    public int getStickerLevel() {
        return stickerRenderer.getLevel();
    }

    public int cycleStickerLevel() {
        stickerRenderer.cycleLevel();
        prefs.edit().putInt("sticker_level", stickerRenderer.getLevel()).apply();
        invalidate();
        return stickerRenderer.getLevel();
    }

    public void setStickerLevel(int level) {
        stickerRenderer.setLevel(level);
        prefs.edit().putInt("sticker_level", stickerRenderer.getLevel()).apply();
        invalidate();
    }

    public void setBankRayEnabled(boolean enabled) {
        this.showBankRay = enabled;
        if (enabled && !hasBankCircle) {
            float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
            float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
            hasBankCircle = true;
            bankCueX = Math.max(24f, Math.min(w - 24f, cueX));
            bankCueY = Math.max(24f, Math.min(h - 24f, cueY - 64f));
        }
        prefs.edit().putBoolean("show_bank_ray", enabled).apply();
        invalidate();
    }

    public boolean isBankRayEnabled() {
        return showBankRay;
    }

    private void clampAllToViewport(float w, float h) {
        if (w <= 0 || h <= 0) return;
        float minW = 140f;
        float minH = 90f;

        if (tRight - tLeft < minW) {
            float cx = (tLeft + tRight) * 0.5f;
            tLeft = cx - minW * 0.5f;
            tRight = cx + minW * 0.5f;
        }
        if (tBottom - tTop < minH) {
            float cy = (tTop + tBottom) * 0.5f;
            tTop = cy - minH * 0.5f;
            tBottom = cy + minH * 0.5f;
        }

        if (tLeft < 8f) {
            tRight += (8f - tLeft);
            tLeft = 8f;
        }
        if (tRight > w - 8f) {
            tLeft -= (tRight - (w - 8f));
            tRight = w - 8f;
        }
        if (tTop < 8f) {
            tBottom += (8f - tTop);
            tTop = 8f;
        }
        if (tBottom > h - 8f) {
            tTop -= (tBottom - (h - 8f));
            tBottom = h - 8f;
        }

        // Lingkaran pantul boleh keluar dari kotak putih, cukup dijaga tetap di dalam layar
        bankCueX = Math.max(12f, Math.min(w - 12f, bankCueX));
        bankCueY = Math.max(12f, Math.min(h - 12f, bankCueY));
    }

    private void clampBallsToTableBox() {
        float pad = 4f;
        float l = Math.min(tLeft, tRight) + pad;
        float r = Math.max(tLeft, tRight) - pad;
        float t = Math.min(tTop, tBottom) + pad;
        float b = Math.max(tTop, tBottom) - pad;

        if (r > l) {
            cueX = Math.max(l, Math.min(r, cueX));
            objX = Math.max(l, Math.min(r, objX));
        }
        if (b > t) {
            cueY = Math.max(t, Math.min(b, cueY));
            objY = Math.max(t, Math.min(b, objY));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            if (oldw == 0 && oldh == 0) {
                loadMapping();
            } else {
                clampAllToViewport(w, h);
                clampBallsToTableBox();
            }
        }
    }

    public int findHandleAt(float x, float y) {
        if (isHidden) return HANDLE_NONE;

        // Lingkaran pantul selalu boleh digeser (bebas keluar kotak putih) selama showBankRay aktif
        if (showBankRay && hasBankCircle && Math.hypot(x - bankCueX, y - bankCueY) <= 44f) {
            return HANDLE_BANK_CUE;
        }

        if (isTableLocked) return HANDLE_NONE;

        if (showBallMapping) {
            if (Math.hypot(x - cueX, y - cueY) <= 42f) return HANDLE_CUE;
            if (Math.hypot(x - objX, y - objY) <= 42f) return HANDLE_OBJ;
        }

        if (showTableMapping) {
            float hitR = 46f;
            if (Math.hypot(x - tLeft, y - tTop) <= hitR) return HANDLE_TABLE_TL;
            if (Math.hypot(x - tRight, y - tTop) <= hitR) return HANDLE_TABLE_TR;
            if (Math.hypot(x - tRight, y - tBottom) <= hitR) return HANDLE_TABLE_BR;
            if (Math.hypot(x - tLeft, y - tBottom) <= hitR) return HANDLE_TABLE_BL;

            if (x >= tLeft && x <= tRight && y >= tTop && y <= tBottom) {
                return HANDLE_TABLE_MOVE;
            }
        }

        return HANDLE_NONE;
    }

    public boolean beginDragHandle(int handle, float x, float y) {
        if (handle == HANDLE_NONE) return false;
        activeHandle = handle;
        dragCommitted = false;
        dragStartX = x;
        dragStartY = y;
        lastTouchX = x;
        lastTouchY = y;
        moveStartLeft = tLeft;
        moveStartTop = tTop;
        moveStartRight = tRight;
        moveStartBottom = tBottom;
        moveStartCueX = cueX;
        moveStartCueY = cueY;
        moveStartObjX = objX;
        moveStartObjY = objY;
        if (handle == HANDLE_BANK_CUE) {
            hasBankCircle = true;
        }
        return true;
    }

    public void moveActiveHandle(float x, float y) {
        if (activeHandle == HANDLE_NONE) return;

        if (!dragCommitted) {
            if (Math.hypot(x - dragStartX, y - dragStartY) < TOUCH_SLOP_PX) {
                return;
            }
            dragCommitted = true;
        }

        float smoothX = lastTouchX + (x - lastTouchX) * SMOOTH_FACTOR;
        float smoothY = lastTouchY + (y - lastTouchY) * SMOOTH_FACTOR;
        lastTouchX = smoothX;
        lastTouchY = smoothY;

        float dx = smoothX - dragStartX;
        float dy = smoothY - dragStartY;
        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;

        switch (activeHandle) {
            case HANDLE_TABLE_TL:
                tLeft = Math.min(tRight - 140f, Math.max(8f, smoothX));
                tTop = Math.min(tBottom - 90f, Math.max(8f, smoothY));
                clampBallsToTableBox();
                break;
            case HANDLE_TABLE_TR:
                tRight = Math.max(tLeft + 140f, Math.min(w - 8f, smoothX));
                tTop = Math.min(tBottom - 90f, Math.max(8f, smoothY));
                clampBallsToTableBox();
                break;
            case HANDLE_TABLE_BR:
                tRight = Math.max(tLeft + 140f, Math.min(w - 8f, smoothX));
                tBottom = Math.max(tTop + 90f, Math.min(h - 8f, smoothY));
                clampBallsToTableBox();
                break;
            case HANDLE_TABLE_BL:
                tLeft = Math.min(tRight - 140f, Math.max(8f, smoothX));
                tBottom = Math.max(tTop + 90f, Math.min(h - 8f, smoothY));
                clampBallsToTableBox();
                break;
            case HANDLE_TABLE_MOVE: {
                float boxW = moveStartRight - moveStartLeft;
                float boxH = moveStartBottom - moveStartTop;
                float nl = Math.max(8f, Math.min(w - 8f - boxW, moveStartLeft + dx));
                float nt = Math.max(8f, Math.min(h - 8f - boxH, moveStartTop + dy));
                float actualDx = nl - moveStartLeft;
                float actualDy = nt - moveStartTop;
                tLeft = nl;
                tTop = nt;
                tRight = nl + boxW;
                tBottom = nt + boxH;
                cueX = moveStartCueX + actualDx;
                cueY = moveStartCueY + actualDy;
                objX = moveStartObjX + actualDx;
                objY = moveStartObjY + actualDy;
                clampBallsToTableBox();
                break;
            }
            case HANDLE_CUE:
                cueX = smoothX;
                cueY = smoothY;
                clampBallsToTableBox();
                break;
            case HANDLE_OBJ:
                objX = smoothX;
                objY = smoothY;
                clampBallsToTableBox();
                break;
            case HANDLE_BANK_CUE:
                // Sengaja bebas dari clampBallsToTableBox() agar boleh keluar kotak putih
                hasBankCircle = true;
                bankCueX = Math.max(12f, Math.min(w - 12f, smoothX));
                bankCueY = Math.max(12f, Math.min(h - 12f, smoothY));
                break;
        }

        clampAllToViewport(w, h);
        invalidate();
    }

    public void endDragHandle() {
        if (activeHandle != HANDLE_NONE) {
            activeHandle = HANDLE_NONE;
            dragCommitted = false;
            saveMapping();
            invalidate();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isHidden) return false;
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                int h = findHandleAt(x, y);
                if (h != HANDLE_NONE) {
                    return beginDragHandle(h, x, y);
                }
                return false;
            }
            case MotionEvent.ACTION_MOVE:
                if (activeHandle != HANDLE_NONE) {
                    moveActiveHandle(x, y);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (activeHandle != HANDLE_NONE) {
                    endDragHandle();
                    return true;
                }
                return false;
        }
        return false;
    }

    private void computeRayWithBounces(float sx, float sy, float dx, float dy, int bounces, List<Float> outPts) {
        outPts.clear();
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-4f) return;

        float vx = dx / len;
        float vy = dy / len;
        float cx = sx;
        float cy = sy;

        outPts.add(cx);
        outPts.add(cy);

        float l = Math.min(tLeft, tRight);
        float r = Math.max(tLeft, tRight);
        float t = Math.min(tTop, tBottom);
        float b = Math.max(tTop, tBottom);

        for (int step = 0; step <= bounces; step++) {
            float tHit = Float.POSITIVE_INFINITY;
            int hitAxis = 0; // 1 = horizontal (left/right), 2 = vertical (top/bottom)

            if (vx > 1e-5f) {
                float tx = (r - cx) / vx;
                if (tx > 0.5f && tx < tHit) {
                    tHit = tx;
                    hitAxis = 1;
                }
            } else if (vx < -1e-5f) {
                float tx = (l - cx) / vx;
                if (tx > 0.5f && tx < tHit) {
                    tHit = tx;
                    hitAxis = 1;
                }
            }

            if (vy > 1e-5f) {
                float ty = (b - cy) / vy;
                if (ty > 0.5f && ty < tHit) {
                    tHit = ty;
                    hitAxis = 2;
                }
            } else if (vy < -1e-5f) {
                float ty = (t - cy) / vy;
                if (ty > 0.5f && ty < tHit) {
                    tHit = ty;
                    hitAxis = 2;
                }
            }

            if (!Float.isFinite(tHit) || tHit <= 0.5f) {
                outPts.add(cx + vx * 1200f);
                outPts.add(cy + vy * 1200f);
                break;
            }

            cx = cx + vx * tHit;
            cy = cy + vy * tHit;
            outPts.add(cx);
            outPts.add(cy);

            if (step == bounces) break;

            if (hitAxis == 1) {
                vx = -vx;
            } else if (hitAxis == 2) {
                vy = -vy;
            }
        }
    }

    private void drawPolyline(Canvas canvas, Path path, List<Float> pts, Paint mainPaint, Paint glowPaint) {
        if (pts.size() < 4) return;
        path.reset();
        path.moveTo(pts.get(0), pts.get(1));
        for (int i = 2; i + 1 < pts.size(); i += 2) {
            path.lineTo(pts.get(i), pts.get(i + 1));
        }
        if (glowAlpha > 0 && glowPaint != null) {
            canvas.drawPath(path, glowPaint);
        }
        canvas.drawPath(path, mainPaint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (isHidden) return;

        RectF tableRect = new RectF(
                Math.min(tLeft, tRight),
                Math.min(tTop, tBottom),
                Math.max(tLeft, tRight),
                Math.max(tTop, tBottom)
        );

        if (stickerRenderer.isEnabled()) {
            stickerRenderer.draw(canvas, tableRect);
        }

        if (showAimLine && showBallMapping) {
            computeRayWithBounces(cueX, cueY, objX - cueX, objY - cueY, bounceCount, cuePts);
            drawPolyline(canvas, cuePath, cuePts, aimPaint, aimGlowPaint);
        }

        if (showBallLine && showBallMapping) {
            computeRayWithBounces(objX, objY, objX - cueX, objY - cueY, bounceCount, objPts);
            drawPolyline(canvas, objPath, objPts, ballLinePaint, ballLineGlowPaint);
        }

        if (showBankRay && hasBankCircle) {
            computeRayWithBounces(bankCueX, bankCueY, objX - bankCueX, objY - bankCueY, 1, bankPts);
            drawPolyline(canvas, bankPath, bankPts, bankRayPaint, bounceGlowPaint);
        }

        if (!isTableLocked && showTableMapping) {
            canvas.drawRect(tableRect, tableFillPaint);
            canvas.drawRect(tableRect, tableBoxPaint);

            float[][] corners = {
                    {tableRect.left, tableRect.top},
                    {tableRect.right, tableRect.top},
                    {tableRect.right, tableRect.bottom},
                    {tableRect.left, tableRect.bottom}
            };
            for (float[] c : corners) {
                canvas.drawCircle(c[0], c[1], 13f, cornerHandlePaint);
                canvas.drawCircle(c[0], c[1], 13f, cornerHandleStroke);
            }
        }

        if (!isTableLocked && showBallMapping) {
            canvas.drawCircle(cueX, cueY, 15f, cueHandlePaint);
            canvas.drawCircle(cueX, cueY, 15f, handleRingPaint);

            canvas.drawCircle(objX, objY, 15f, objHandlePaint);
            canvas.drawCircle(objX, objY, 15f, handleRingPaint);
        }

        if (showBankRay && hasBankCircle) {
            canvas.drawCircle(bankCueX, bankCueY, 15f, bankHandlePaint);
            canvas.drawCircle(bankCueX, bankCueY, 15f, handleRingPaint);
        }
    }
}