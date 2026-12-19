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
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {
    private WindowManager wm;
    private LineOverlayView overlayView;
    private LinearLayout controlBar;
    private WindowManager.LayoutParams barParams;
    private TextView btnHide, btnLock, btnTheme, btnSet, btnClose;

    private boolean isHidden = false;
    private boolean isTableLocked = false;

    private int barStartX, barStartY;
    private float touchStartX, touchStartY;

    private final BroadcastReceiver reloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (overlayView != null) {
                overlayView.loadPrefs();
                overlayView.invalidate();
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
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        wm.addView(overlayView, lineParams);

        controlBar = new LinearLayout(this);
        controlBar.setOrientation(LinearLayout.HORIZONTAL);
        controlBar.setBackgroundColor(Color.argb(190, 20, 24, 32));
        controlBar.setPadding(6, 6, 6, 6);

        btnHide = makeBtn("H");
        btnLock = makeBtn("🔓");
        btnTheme = makeBtn("🎨");
        btnSet = makeBtn("⚙");
        btnClose = makeBtn("✕");

        btnHide.setOnClickListener(v -> {
            isHidden = !isHidden;
            btnHide.setText(isHidden ? "S" : "H");
            overlayView.setHidden(isHidden);
        });

        btnLock.setOnClickListener(v -> {
            isTableLocked = !isTableLocked;
            btnLock.setText(isTableLocked ? "🔒" : "🔓");
            overlayView.setTableLocked(isTableLocked);
        });

        btnTheme.setOnClickListener(v -> overlayView.cycleTheme());

        btnSet.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        });

        btnClose.setOnClickListener(v -> stopSelf());

        controlBar.addView(btnHide);
        controlBar.addView(btnLock);
        controlBar.addView(btnTheme);
        controlBar.addView(btnSet);
        controlBar.addView(btnClose);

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

        IntentFilter filter = new IntentFilter(MainActivity.ACTION_RELOAD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(reloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(reloadReceiver, filter);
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
                .setContentText("🔒 = kunci ukuran meja, garis & bola tetap bisa digeser")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .build();
        startForeground(1, notification);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { unregisterReceiver(reloadReceiver); } catch (Exception ignored) {}
        try { if (overlayView != null && wm != null) wm.removeView(overlayView); } catch (Exception ignored) {}
        try { if (controlBar != null && wm != null) wm.removeView(controlBar); } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}