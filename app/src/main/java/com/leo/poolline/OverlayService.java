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

    private WindowManager wm;
    private SharedPreferences prefs;
    private LineOverlayView overlayView;

    private FrameLayout menuRoot;
    private LinearLayout controlBar;
    private TextView btnHide, btnLock, btnTheme, btnEye, btnSticker, btnLinesToggle, btnAimToggle, bubble;
    private GradientDrawable bubbleBg;
    private WindowManager.LayoutParams menuParams;

    private boolean isTableLocked = false;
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
            if (overlayView != null && overlayView.getWidth() > 0 && overlayView.getHeight() > 0) { overlayView.clampToViewport(overlayView.getWidth(), overlayView.getHeight()); syncHandles(); }
                    try { wm.updateViewLayout(menuRoot, menuParams); } catch (Exception ignored) {}
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (dragging) savePos();
                    else if (onTap != null) onTap.run();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) savePos();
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

        controlBar = new LinearLayout(this);
        controlBar.setOrientation(LinearLayout.HORIZONTAL);
        controlBar.setBackgroundColor(Color.argb(190, 20, 24, 32));
        controlBar.setPadding(dp(4), dp(4), dp(4), dp(4));

        btnHide = makeBtn("H");
        btnLock = makeBtn(isTableLocked ? ICON_LOCK : ICON_UNLOCK);
        btnTheme = makeBtn(ICON_PALETTE);
        btnEye = makeBtn(ICON_EYE);

        btnHide.setOnTouchListener(new DragTouch(() -> setState(ST_COMPACT)));
        btnLock.setOnTouchListener(new DragTouch(() -> {
            isTableLocked = !isTableLocked;
            prefs.edit().putBoolean("table_locked", isTableLocked).apply();
            btnLock.setText(isTableLocked ? ICON_LOCK : ICON_UNLOCK);
            overlayView.setTableLocked(isTableLocked);
            if (overlayView != null) overlayView.saveMapping();
            syncHandles();
        }));
        btnTheme.setOnTouchListener(new DragTouch(() -> { overlayView.cycleTheme(); updateBubbleColor(); }));
        btnEye.setOnTouchListener(new DragTouch(() -> setState(ST_ALL_HIDDEN)));
        controlBar.setOnTouchListener(new DragTouch(null));

        controlBar.addView(btnHide);
        controlBar.addView(btnLock);
        controlBar.addView(btnTheme);
        controlBar.addView(btnEye);

        btnSticker = makeBtn("STK");
        overlayView.getStickerRenderer().setLevel(prefs.getInt("sticker_level", 0));
        updateStickerButton();
        btnSticker.setOnTouchListener(new DragTouch(() -> {
            StickerRenderer sr = overlayView.getStickerRenderer();
            sr.cycleLevel();
            prefs.edit().putInt("sticker_level", sr.getLevel()).apply();
            updateStickerButton();
            overlayView.invalidate();
        }));
        controlBar.addView(btnSticker);
btnLinesToggle = makeBtn("LINE");
        btnLinesToggle.setOnTouchListener(new DragTouch(() -> {
            boolean next = !overlayView.isBounceLinesEnabled();
            overlayView.setBounceLinesEnabled(next);
            btnLinesToggle.setAlpha(next ? 1.0f : 0.45f);
        }));
        btnAimToggle = makeBtn("AIM");
        btnAimToggle.setAlpha(1.0f);
        btnAimToggle.setOnTouchListener(new DragTouch(() -> {
            boolean next = !overlayView.isShowAimLines();
            overlayView.setShowAimLines(next);
            btnAimToggle.setAlpha(next ? 1.0f : 0.45f);
        }));
        controlBar.addView(btnAimToggle);

        controlBar.addView(btnLinesToggle);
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
        menuRoot.addView(controlBar);
        menuRoot.addView(bubble);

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
    }
    private void setState(int s) {
        state = s;
        boolean menu = (s == ST_MENU);
        boolean hideLines = (s == ST_ALL_HIDDEN);
        controlBar.setVisibility(menu ? View.VISIBLE : View.GONE);
        bubble.setVisibility(menu ? View.GONE : View.VISIBLE);
        bubble.setText(hideLines ? ICON_EYE : ICON_MOVE);
        overlayView.setHidden(hideLines);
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
                hp[id].x = (int) (overlayView.px(id) - HS / 2f);
                hp[id].y = (int) (overlayView.py(id) - HS / 2f);
                try {
                    wm.updateViewLayout(hv[id], hp[id]);
                } catch (Exception ignored) {}
            }
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView makeBtn(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(14), dp(10), dp(14), dp(10));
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
        try { if (overlayView != null) overlayView.saveMapping(); } catch (Exception ignored) {}
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (overlayView != null) overlayView.saveMapping(); } catch (Exception ignored) {}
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