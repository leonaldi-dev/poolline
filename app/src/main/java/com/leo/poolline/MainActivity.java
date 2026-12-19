package com.leo.poolline;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(64, 128, 64, 64);

        Button btnStart = new Button(this);
        btnStart.setText("Nyalakan Garis Overlay");
        btnStart.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
                Toast.makeText(this, "Aktifkan izin dulu, lalu klik lagi", Toast.LENGTH_LONG).show();
            } else {
                Intent serviceIntent = new Intent(this, OverlayService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent);
                } else {
                    startService(serviceIntent);
                }
                finish();
            }
        });

        Button btnStop = new Button(this);
        btnStop.setText("Matikan Garis Overlay");
        btnStop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));

        layout.addView(btnStart);
        layout.addView(btnStop);
        setContentView(layout);
    }
}
