package com.leo.poolline;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    public static final String PREFS = "pool_prefs";
    public static final String ACTION_RELOAD = "com.leo.poolline.RELOAD";
    public static final String[] THEME_NAMES = {
            "Neon Green", "Cyber Cyan", "Hot Pink", "Solar Gold",
            "Ghost White", "Sunset Orange", "Electric Purple"
    };
    public static final int[] THEME_COLORS = {
            Color.rgb(0, 255, 136), Color.rgb(0, 229, 255), Color.rgb(255, 64, 160),
            Color.rgb(255, 214, 0), Color.rgb(245, 245, 245), Color.rgb(255, 110, 40),
            Color.rgb(185, 100, 255)
    };

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(18, 22, 28));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 80, 48, 80);

        TextView title = new TextView(this);
        title.setText("Pool Line Overlay Pro");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22f);
        title.setPadding(0, 0, 0, 24);
        layout.addView(title);

        Button btnStart = new Button(this);
        btnStart.setText("NYALAKAN GARIS OVERLAY");
        btnStart.setBackgroundColor(Color.rgb(0, 180, 100));
        btnStart.setTextColor(Color.WHITE);
        btnStart.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivity(i);
                Toast.makeText(this, "Aktifkan izin dulu, lalu klik lagi", Toast.LENGTH_LONG).show();
            } else {
                Intent si = new Intent(this, OverlayService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(si);
                else startService(si);
                Toast.makeText(this, "Klik ikon gembok untuk mengunci & menyentuh game", Toast.LENGTH_SHORT).show();
                moveTaskToBack(true);
            }
        });
        layout.addView(btnStart);

        Button btnStop = new Button(this);
        btnStop.setText("MATIKAN GARIS OVERLAY");
        btnStop.setBackgroundColor(Color.rgb(180, 50, 50));
        btnStop.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lpStop = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpStop.setMargins(0, 16, 0, 32);
        btnStop.setLayoutParams(lpStop);
        btnStop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        layout.addView(btnStop);

        addSlider(layout, "Ketebalan Garis", "line_width", 1, 15, 4, "px");
        addSlider(layout, "Transparansi Garis", "line_alpha", 30, 255, 220, "");
        addSlider(layout, "Ukuran Lingkaran Bola", "ball_radius", 12, 65, 28, "px");
        addSlider(layout, "Sensitivitas Geser (x0.1)", "sensitivity", 2, 20, 10, "");
        addSlider(layout, "Jumlah Pantulan (Banks)", "max_banks", 0, 4, 2, " rail");

        addSwitch(layout, "Tampilkan Ghost Ball + Cut Angle", "show_ghost", true);
        addSwitch(layout, "Tampilkan Shot HUD", "show_hud", true);
        addSwitch(layout, "Tampilkan Garis 6 Lubang", "show_pockets", true);
        addSwitch(layout, "Efek Bayangan / Glow Garis", "show_glow", true);
        addSwitch(layout, "Bulatan Penggeser (Anti Ketutup Jempol)", "use_handle", true);
        addSwitch(layout, "Animasi Light Pulse", "show_anim", true);

        Button btnTheme = new Button(this);
        int cur = prefs.getInt("theme_idx", 0) % THEME_NAMES.length;
        btnTheme.setText("Tema Warna: " + THEME_NAMES[cur]);
        btnTheme.setBackgroundColor(THEME_COLORS[cur]);
        btnTheme.setTextColor(Color.BLACK);
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpT.setMargins(0, 24, 0, 16);
        btnTheme.setLayoutParams(lpT);
        btnTheme.setOnClickListener(v -> {
            int next = (prefs.getInt("theme_idx", 0) + 1) % THEME_NAMES.length;
            prefs.edit().putInt("theme_idx", next).apply();
            btnTheme.setText("Tema Warna: " + THEME_NAMES[next]);
            btnTheme.setBackgroundColor(THEME_COLORS[next]);
            notifyOverlay();
        });
        layout.addView(btnTheme);

        scroll.addView(layout);
        setContentView(scroll);
    }

    private void addSlider(LinearLayout p, String label, String key, int min, int max, int def, String unit) {
        int val = prefs.getInt(key, def);
        TextView tv = new TextView(this);
        tv.setText(label + ": " + val + unit);
        tv.setTextColor(Color.LTGRAY);
        tv.setPadding(0, 20, 0, 4);
        p.addView(tv);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, val - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = progress + min;
                tv.setText(label + ": " + v + unit);
                prefs.edit().putInt(key, v).apply();
                notifyOverlay();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        p.addView(sb);
    }

    private void addSwitch(LinearLayout p, String label, String key, boolean def) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Color.WHITE);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setPadding(0, 16, 0, 16);
        sw.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            notifyOverlay();
        });
        p.addView(sw);
    }

    private void notifyOverlay() {
        Intent i = new Intent(ACTION_RELOAD);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }
}