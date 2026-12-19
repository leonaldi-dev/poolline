package com.leo.poolline;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {
    private WindowManager wm;
    private LineOverlayView overlayView;
    private LinearLayout controlBar;
    private WindowManager.LayoutParams barParams;
    private TextView btnHide, btnLock, btnTheme, btnSet, btnEye, eyeBubble;
    private WindowManager.LayoutParams eyeParams;

    private boolean isHidden = false;
    private boolean isTableLocked = false;
    private boolean isAllHidden = false;

    private int barStartX, barStartY;
    private float touchStartX, touchStartY;

    private static final int HS = 150;
    private final View[] hv = new View[5];
    private final WindowManager.LayoutParams[] hp = new WindowManager.LayoutParams[5];
    private final float[] sx = new float[5], sy = new float[5];
    private float downX, downY;

    private final BroadcastReceiver reloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (overlayView != null) {
                overlayView.loadPrefs();
                overlayView.invalidate();
                syncHandles();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startMyForeground();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        overlayView = new LineOverlayView(this);
        overlayView.setTableLocked(isTableLocked);

        WindowManager.LayoutParams lineParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        wm.addView(overlayView, lineParams);

        for (int i = 1; i <= 4; i++) addHandle(i);
        syncHandles();

        controlBar = new LinearLayout(this);
        controlBar.setOrientation(LinearLayout.HORIZONTAL);
        controlBar.setBackgroundColor(Color.argb(190, 20, 24, 32));
        controlBar.setPadding(6, 6, 6, 6);

        btnHide = makeBtn("H");
        btnLock = makeBtn("🔓");
        btnTheme = makeBtn("🎨");
        btnSet = makeBtn("⚙");
        btnEye = makeBtn("👁");

        btnHide.setOnClickListener(v -> {
            isHidden = !isHidden;
            btnHide.setText(isHidden ? "S" : "H");
            overlayView.setHidden(isHidden);
            syncControlButtons();
            syncHandles();
        });

        btnLock.setOnClickListener(v -> {
            isTableLocked = !isTableLocked;
            btnLock.setText(isTableLocked ? "🔒" : "🔓");
            overlayView.setTableLocked(isTableLocked);
            syncHandles();
        });

        btnTheme.setOnClickListener(v -> overlayView.cycleTheme());

        btnSet.setOnClickListener(v -> {
            overlayView.saveMapping();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        });

        btnEye.setOnClickListener(v -> setAllHidden(true));

        controlBar.addView(btnHide);
        controlBar.addView(btnLock);
        controlBar.addView(btnTheme);
        controlBar.addView(btnSet);
        controlBar.addView(btnEye);

        barParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        barParams.gravity = Gravity.TOP | Gravity.START;
        barParams.x = 24;
        barParams.y = 40;

        controlBar.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                barStartX = barParams.x;
                barStartY = barParams.y;
                touchStartX = ev.getRawX();
                touchStartY = ev.getRawY();
                return false;
            } else if (ev.getAction() == MotionEvent.ACTION_MOVE) {
                int dx = (int) (ev.getRawX() - touchStartX);
                int dy = (int) (ev.getRawY() - touchStartY);
                if (Math.abs(dx) > 12 || Math.abs(dy) > 12) {
                    barParams.x = barStartX + dx;
                    barParams.y = barStartY + dy;
                    wm.updateViewLayout(controlBar, barParams);
                    return true;
                }
            }
            return false;
        });

        wm.addView(controlBar, barParams);

        eyeBubble = new TextView(this);
        eyeBubble.setText("👁");
        eyeBubble.setTextColor(Color.WHITE);
        eyeBubble.setTextSize(16f);
        eyeBubble.setGravity(Gravity.CENTER);
        eyeBubble.setBackgroundColor(Color.argb(190, 20, 24, 32));
        eyeBubble.setPadding(24, 14, 24, 14);
        eyeBubble.setVisibility(View.GONE);
        eyeBubble.setOnClickListener(v -> setAllHidden(false));

        eyeParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        eyeParams.gravity = Gravity.TOP | Gravity.START;
        eyeParams.x = 24;
        eyeParams.y = 40;
        wm.addView(eyeBubble, eyeParams);

        IntentFilter filter = new IntentFilter(MainActivity.ACTION_RELOAD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(reloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(reloadReceiver, filter);
        }
    }

    private void setAllHidden(boolean hideAll) {
        isAllHidden = hideAll;
        overlayView.setHidden(hideAll || isHidden);
        controlBar.setVisibility(hideAll ? View.GONE : View.VISIBLE);
        eyeBubble.setVisibility(hideAll ? View.VISIBLE : View.GONE);
        syncHandles();
    }

    private void syncControlButtons() {
        int extraVis = isHidden ? View.GONE : View.VISIBLE;
        btnLock.setVisibility(extraVis);
        btnTheme.setVisibility(extraVis);
        btnSet.setVisibility(extraVis);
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
                sx[id] = overlayView.px(id);
                sy[id] = overlayView.py(id);
            } else if (a == MotionEvent.ACTION_MOVE) {
                float s = overlayView.getSens();
                float nx = sx[id] + (ev.getRawX() - downX) * s;
                float ny = sy[id] + (ev.getRawY() - downY) * s;
                overlayView.moveTo(id, nx, ny);
                hp[id].x = (int) (nx - HS / 2f);
                hp[id].y = (int) (ny - HS / 2f);
                try { wm.updateViewLayout(hv[id], hp[id]); } catch (Exception ignored) {}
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
            boolean show = !isAllHidden && !isHidden && (id <= 2 || !isTableLocked);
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

    private TextView makeBtn(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(20, 12, 20, 12);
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
        Notification notification = new Notification.Builder(this, channelId)
                .setContentTitle("Pool Line Overlay Aktif")
                .setContentText("Jarak aman ban aktif, 👁 sembunyikan semua")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .build();
        startForeground(1, notification);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (overlayView != null) overlayView.saveMapping(); } catch (Exception ignored) {}
        try { unregisterReceiver(reloadReceiver); } catch (Exception ignored) {}
        for (View h : hv) if (h != null) try { wm.removeView(h); } catch (Exception ignored) {}
        try { if (overlayView != null && wm != null) wm.removeView(overlayView); } catch (Exception ignored) {}
        try { if (controlBar != null && wm != null) wm.removeView(controlBar); } catch (Exception ignored) {}
        try { if (eyeBubble != null && wm != null) wm.removeView(eyeBubble); } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}