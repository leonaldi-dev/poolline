package com.leo.poolline;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {
    private static final int ST_MENU = 0;
    private static final int ST_COMPACT = 1;
    private static final int ST_ALL_HIDDEN = 2;
    private static final int HS = 150;
    private static final float JITTER_DEADZONE = 1.5f;

    private static final String ICON_LOCK = "\uD83D\uDD12";
    private static final String ICON_UNLOCK = "\uD83D\uDD13";
    private static final String ICON_PALETTE = "\uD83C\uDFA8";
    private static final String ICON_EYE = "\uD83D\uDC41";
    private static final String ICON_MOVE = "\u2194";
    private static final String ICON_CYCLE = "\u21BB";

    private WindowManager wm;
    private SharedPreferences prefs;
    private LineOverlayView overlayView;

    private FrameLayout menuRoot;
    private LinearLayout controlBar;
    private TextView btnHide, btnLock, btnTheme, btnEye, btnSticker, btnLinesToggle, btnAimToggle, bubble;
    private GradientDrawable bubbleBg;
    private LinearLayout menuBox, colorRow;
    private TextView btnReset;
    private long resetArmedUntil = 0L;
    private WindowManager.LayoutParams menuParams;

    private boolean isTableLocked = false;
    private boolean colorRowOpen = false;
    private int state = ST_MENU;
    private int slop;

    private final View[] hv = new View[5];
    private final WindowManager.LayoutParams[] hp = new WindowManager.LayoutParams[5];
    private final float[] sx = new float[5], sy = new float[5];
    private final float[] lastX = new float[5], lastY = new float[5];
    private float downX, downY;

    private final BroadcastReceiver reloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (overlayView != null) {
                overlayView.loadPrefs();
                applyMenuPrefs();
                overlayView.invalidate();
                updateBubbleColor();
                syncHandles();
            }
        }
    };

    private class DragTouch implements View.OnTouchListener {
        private final Runnable onTap;
        private float downRawX, downRawY;
        private int startX, startY;
        private boolean dragging;
        private long lastMenuUpd;

        DragTouch(Runnable onTap) { this.onTap = onTap; }

        @Override
        public boolean onTouch(View v, MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = ev.getRawX();
                    downRawY = ev.getRawY();
                    startX = menuParams.x;
                    startY = menuParams.y;
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getRawX() - downRawX;
                    float dy = ev.getRawY() - downRawY;
                    if (!dragging && Math.abs(dx) < slop && Math.abs(dy) < slop) return true;
                    dragging = true;
                    menuParams.x = startX + (int) dx;
                    menuParams.y = startY + (int) dy;
                    clampPos();
                    long nowT = ev.getEventTime();
                    if (nowT - lastMenuUpd >= 12L) {
                        lastMenuUpd = nowT;
                        try { wm.updateViewLayout(menuRoot, menuParams); } catch (Exception ignored) {}
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (dragging) { try { wm.updateViewLayout(menuRoot, menuParams); } catch (Exception ignored) {} savePos(); }
                    else if (onTap != null) onTap.run();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) { try { wm.updateViewLayout(menuRoot, menuParams); } catch (Exception ignored) {} savePos(); }
                    return true;
                default:
                    return true;
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startMyForeground();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        slop = (int) (ViewConfiguration.get(this).getScaledTouchSlop() * 1.5f);
        isTableLocked = prefs.getBoolean("table_locked", false);

        overlayView = new LineOverlayView(this);
        overlayView.setTableLocked(isTableLocked);

        WindowManager.LayoutParams lineParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
        );
        lineParams.alpha = 0.8f;
        wm.addView(overlayView, lineParams);

        for (int i = 1; i <= 4; i++) addHandle(i);

        colorRow = new LinearLayout(this);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        colorRow.setPadding(dp(2), dp(4), dp(2), dp(2));
        colorRow.setVisibility(View.GONE);
        int[] swatches = {0x000000, 0xFFFFFF, 0xFF3B30, 0xFF9500, 0xFFE600, 0x00FF88, 0x00E5FF, 0x2979FF, 0xB964FF, 0xFF40A0};
        for (int rgbSw : swatches) {
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(26), dp(26));
            sl.setMargins(dp(2), 0, dp(2), 0);
            colorRow.addView(makeSwatch(rgbSw), sl);
        }
        TextView cyc = new TextView(this);
        cyc.setText(ICON_CYCLE);
        cyc.setTextColor(Color.WHITE);
        cyc.setTextSize(14f);
        cyc.setGravity(Gravity.CENTER);
        GradientDrawable cg = new GradientDrawable();
        cg.setShape(GradientDrawable.OVAL);
        cg.setColor(Color.argb(255, 55, 62, 76));
        cg.setStroke(dp(2), Color.argb(230, 255, 255, 255));
        cyc.setBackground(cg);
        cyc.setOnTouchListener(new DragTouch(() -> { overlayView.cycleTheme(); updateBubbleColor(); }));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(26), dp(26));
        cl.setMargins(dp(2), 0, dp(2), 0);
        colorRow.addView(cyc, cl);

        controlBar = new LinearLayout(this);
        controlBar.setOrientation(LinearLayout.HORIZONTAL);
        controlBar.setGravity(Gravity.CENTER_VERTICAL);

        btnHide = makeBtn("H");
        btnLock = makeBtn(isTableLocked ? ICON_LOCK : ICON_UNLOCK);
        btnTheme = makeBtn(ICON_PALETTE);
        btnAimToggle = makeBtn("AIM");
        btnLinesToggle = makeBtn("LINE");
        btnSticker = makeBtn("STK");
        btnEye = makeBtn(ICON_EYE);
        btnReset = makeBtn("RST");

        overlayView.getStickerRenderer().setLevel(prefs.getInt("sticker_level", 0));

        btnHide.setOnTouchListener(new DragTouch(() -> setState(ST_COMPACT)));
        btnLock.setOnTouchListener(new DragTouch(() -> {
            isTableLocked = !isTableLocked;
            prefs.edit().putBoolean("table_locked", isTableLocked).apply();
            overlayView.setTableLocked(isTableLocked);
            overlayView.saveMapping();
            syncHandles();
            updateToggleStates();
        }));
        btnTheme.setOnTouchListener(new DragTouch(() -> {
            colorRowOpen = !colorRowOpen;
            colorRow.setVisibility(colorRowOpen ? View.VISIBLE : View.GONE);
            updateToggleStates();
            refitMenu();
        }));
        btnAimToggle.setOnTouchListener(new DragTouch(() -> {
            overlayView.setShowAimLines(!overlayView.isShowAimLines());
            updateToggleStates();
        }));
        btnLinesToggle.setOnTouchListener(new DragTouch(() -> {
            overlayView.setBounceLinesEnabled(!overlayView.isBounceLinesEnabled());
            updateToggleStates();
        }));
        btnSticker.setOnTouchListener(new DragTouch(() -> {
            StickerRenderer sr = overlayView.getStickerRenderer();
            sr.cycleLevel();
            prefs.edit().putInt("sticker_level", sr.getLevel()).apply();
            overlayView.invalidate();
            updateToggleStates();
        }));
        btnEye.setOnTouchListener(new DragTouch(() -> setState(ST_ALL_HIDDEN)));
        btnReset.setOnTouchListener(new DragTouch(() -> {
            long nowR = SystemClock.uptimeMillis();
            if (nowR < resetArmedUntil) {
                resetArmedUntil = 0L;
                btnReset.setText("RST");
                isTableLocked = false;
                prefs.edit().putBoolean("table_locked", false).apply();
                overlayView.setTableLocked(false);
                overlayView.resetTable(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
                syncHandles();
                updateToggleStates();
            } else {
                resetArmedUntil = nowR + 2500L;
                btnReset.setText("OK?");
                btnReset.postDelayed(() -> { if (SystemClock.uptimeMillis() >= resetArmedUntil) btnReset.setText("RST"); }, 2600L);
            }
        }));

        addBar(controlBar, btnHide);
        addBar(controlBar, btnLock);
        addBar(controlBar, btnReset);
        addBar(controlBar, btnTheme);
        addBar(controlBar, btnAimToggle);
        addBar(controlBar, btnLinesToggle);
        addBar(controlBar, btnSticker);
        addBar(controlBar, btnEye);

        menuBox = new LinearLayout(this);
        menuBox.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(Color.argb(215, 16, 20, 28));
        boxBg.setCornerRadius(dp(14));
        boxBg.setStroke(dp(1), Color.argb(70, 255, 255, 255));
        menuBox.setBackground(boxBg);
        menuBox.setPadding(dp(4), dp(4), dp(4), dp(4));
        menuBox.setOnTouchListener(new DragTouch(null));
        menuBox.addView(controlBar);
        menuBox.addView(colorRow);

        bubbleBg = new GradientDrawable();
        bubbleBg.setShape(GradientDrawable.OVAL);
        bubbleBg.setStroke(dp(2), Color.argb(220, 255, 255, 255));

        bubble = new TextView(this);
        bubble.setText(ICON_MOVE);
        bubble.setTextColor(Color.WHITE);
        bubble.setTextSize(13f);
        bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(bubbleBg);
        bubble.setPadding(0, 0, 0, 0);
        bubble.setLayoutParams(new FrameLayout.LayoutParams(dp(36), dp(36)));
        bubble.setVisibility(View.GONE);
        bubble.setOnTouchListener(new DragTouch(() -> setState(ST_MENU)));
        updateBubbleColor();

        menuRoot = new FrameLayout(this);
        menuRoot.addView(menuBox);
        menuRoot.addView(bubble);
        applyMenuPrefs();

        menuParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        menuParams.gravity = Gravity.TOP | Gravity.START;
        menuParams.x = prefs.getInt("bar_x", 24);
        menuParams.y = prefs.getInt("bar_y", 40);
        wm.addView(menuRoot, menuParams);

        setState(ST_MENU);

        IntentFilter filter = new IntentFilter(MainActivity.ACTION_RELOAD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(reloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(reloadReceiver, filter);
        }
    }

    private void updateStickerButton() {
        if (btnSticker == null || overlayView == null) return;
        int lv = overlayView.getStickerRenderer().getLevel();
        btnSticker.setText(lv > 0 ? "STK" + lv : "STK");
        btnSticker.setAlpha(lv > 0 ? 1.0f : 0.45f);
    }

    private void updateBubbleColor() {
        if (bubbleBg == null || overlayView == null) return;
        int c = overlayView.getBaseColor();
        bubbleBg.setColor(Color.argb(220, Color.red(c), Color.green(c), Color.blue(c)));
        if (bubble != null) bubble.setTextColor((Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) > 150000 ? Color.BLACK : Color.WHITE);
    }
    private void setState(int s) {
        state = s;
        boolean menu = (s == ST_MENU);
        boolean hideLines = (s == ST_ALL_HIDDEN);
        menuBox.setVisibility(menu ? View.VISIBLE : View.GONE);
        bubble.setVisibility(menu ? View.GONE : View.VISIBLE);
        bubble.setText(hideLines ? ICON_EYE : ICON_MOVE);
        overlayView.setHidden(hideLines);
        overlayView.saveMapping();
        syncHandles();
        menuRoot.post(() -> {
            clampPos();
            if (overlayView != null && overlayView.getWidth() > 0 && overlayView.getHeight() > 0) { overlayView.clampToViewport(overlayView.getWidth(), overlayView.getHeight()); syncHandles(); }
            try { wm.updateViewLayout(menuRoot, menuParams); } catch (Exception ignored) {}
        });
    }

    private void clampPos() {
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int w = menuRoot.getWidth();
        int h = menuRoot.getHeight();
        menuParams.x = Math.max(0, Math.min(menuParams.x, Math.max(0, sw - w)));
        menuParams.y = Math.max(0, Math.min(menuParams.y, Math.max(0, sh - h)));
    }

    private void savePos() {
        prefs.edit().putInt("bar_x", menuParams.x).putInt("bar_y", menuParams.y).apply();
    }

    private void addHandle(final int id) {
        View v = new View(this);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                HS, HS,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        p.gravity = Gravity.TOP | Gravity.START;
        hv[id] = v;
        hp[id] = p;

        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                downX = ev.getRawX();
                downY = ev.getRawY();
                lastX[id] = downX;
                lastY[id] = downY;
                overlayView.setDragging(true);
                sx[id] = overlayView.px(id);
                sy[id] = overlayView.py(id);
            } else if (a == MotionEvent.ACTION_MOVE) {
                float rx = ev.getRawX();
                float ry = ev.getRawY();
                if (Math.hypot(rx - lastX[id], ry - lastY[id]) < JITTER_DEADZONE) {
                    return true;
                }
                lastX[id] = rx;
                lastY[id] = ry;
                float s = overlayView.getSens();
                float nx = sx[id] + (rx - downX) * s;
                float ny = sy[id] + (ry - downY) * s;
                overlayView.moveTo(id, nx, ny);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                overlayView.setDragging(false);
                syncHandles();
                overlayView.saveMapping();
            }
            return true;
        });
        wm.addView(v, p);
    }

    private void syncHandles() {
        for (int id = 1; id <= 4; id++) {
            if (hv[id] == null) continue;
            boolean show = state != ST_ALL_HIDDEN && (id <= 2 || !isTableLocked);
            hv[id].setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                int hsz = id <= 2 ? overlayView.getHandleSize() : HS;
                hp[id].width = hsz;
                hp[id].height = hsz;
                hp[id].x = (int) (overlayView.px(id) - hsz / 2f);
                hp[id].y = (int) (overlayView.py(id) - hsz / 2f);
                try {
                    wm.updateViewLayout(hv[id], hp[id]);
                } catch (Exception ignored) {}
            }
        }
    }

    private void setNeutral(TextView b) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        g.setColor(Color.argb(150, 55, 62, 76));
        b.setBackground(g);
        b.setAlpha(1f);
    }

    private void setToggle(TextView b, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        if (on) {
            g.setColor(Color.argb(235, 0, 170, 110));
            g.setStroke(dp(1), Color.argb(255, 120, 255, 200));
        } else {
            g.setColor(Color.argb(150, 55, 62, 76));
        }
        b.setBackground(g);
        b.setAlpha(on ? 1f : 0.6f);
    }

    private void addBar(LinearLayout bar, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(1), dp(2), dp(1));
        bar.addView(v, lp);
    }

    private void refitMenu() {
        if (menuRoot == null) return;
        menuRoot.post(() -> {
            clampPos();
            try { wm.updateViewLayout(menuRoot, menuParams); } catch (Exception ignored) {}
        });
    }

    private void updateToggleStates() {
        if (overlayView == null || btnLock == null || btnSticker == null) return;
        btnLock.setText(isTableLocked ? ICON_LOCK : ICON_UNLOCK);
        setToggle(btnLock, isTableLocked);
        setToggle(btnTheme, colorRowOpen);
        setToggle(btnAimToggle, overlayView.isShowAimLines());
        setToggle(btnLinesToggle, overlayView.isBounceLinesEnabled());
        int lv = overlayView.getStickerRenderer().getLevel();
        btnSticker.setText(lv > 0 ? "STK" + lv : "STK");
        setToggle(btnSticker, lv > 0);
    }

    private void applyMenuPrefs() {
        if (btnLock == null || colorRow == null) return;
        btnLock.setVisibility(prefs.getBoolean("btn_lock", true) ? View.VISIBLE : View.GONE);
        boolean colorOn = prefs.getBoolean("btn_color", true);
        btnTheme.setVisibility(colorOn ? View.VISIBLE : View.GONE);
        if (!colorOn && colorRowOpen) {
            colorRowOpen = false;
            colorRow.setVisibility(View.GONE);
        }
        btnEye.setVisibility(prefs.getBoolean("btn_eye", true) ? View.VISIBLE : View.GONE);
        btnReset.setVisibility(prefs.getBoolean("btn_reset", true) ? View.VISIBLE : View.GONE);
        btnSticker.setVisibility(prefs.getBoolean("btn_stk", true) ? View.VISIBLE : View.GONE);
        btnAimToggle.setVisibility(prefs.getBoolean("btn_aim", true) ? View.VISIBLE : View.GONE);
        btnLinesToggle.setVisibility(prefs.getBoolean("btn_line", true) ? View.VISIBLE : View.GONE);
        updateToggleStates();
        refitMenu();
    }

    private void setLineColor(int rgb) {
        float[] hh = new float[3];
        Color.colorToHSV(0xFF000000 | rgb, hh);
        prefs.edit().putInt("line_color", rgb & 0xFFFFFF)
                .putInt("color_hue", Math.round(hh[0]))
                .putInt("color_sat", Math.round(hh[1] * 100f)).apply();
        overlayView.loadPrefs();
                applyMenuPrefs();
        overlayView.invalidate();
        updateBubbleColor();
    }

    private TextView makeSwatch(final int rgb) {
        TextView tv = new TextView(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFF000000 | rgb);
        g.setStroke(dp(2), Color.argb(230, 255, 255, 255));
        tv.setBackground(g);
        tv.setOnTouchListener(new DragTouch(() -> setLineColor(rgb)));
        return tv;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView makeBtn(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13f);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setMinWidth(dp(42));
        tv.setMinHeight(dp(40));
        tv.setPadding(dp(4), dp(2), dp(4), dp(2));
        setNeutral(tv);
        return tv;
    }

    private void startMyForeground() {
        String channelId = "overlay_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId, "Overlay Service", NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, channelId) : new Notification.Builder(this);
        Notification notification = builder
                .setContentTitle("Pool Line Overlay Aktif")
                .setContentText("H = lipat menu, geser tombol mana pun untuk memindahkan menu")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .build();
        startForeground(1, notification);
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        try { if (overlayView != null) overlayView.saveMappingNow(); } catch (Exception ignored) {}
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (overlayView != null) overlayView.saveMappingNow(); } catch (Exception ignored) {}
        try { unregisterReceiver(reloadReceiver); } catch (Exception ignored) {}
        for (View h : hv) if (h != null) try { wm.removeView(h); } catch (Exception ignored) {}
        try { if (overlayView != null && wm != null) wm.removeView(overlayView); } catch (Exception ignored) {}
        try { if (menuRoot != null && wm != null) wm.removeView(menuRoot); } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}