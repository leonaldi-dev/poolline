package com.leo.poolline;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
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

    private SharedPreferences prefs;
    private TextView colorPreview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(18, 22, 28));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(24), dp(20), dp(24));

        TextView title = new TextView(this);
        title.setText("Pool Line Overlay");
        title.setTextColor(Color.WHITE);
        title.setTextSize(26f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(20));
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
                moveTaskToBack(true);
            }
        });
        layout.addView(btnStart);

        Button btnStop = new Button(this);
        btnStop.setText("MATIKAN GARIS OVERLAY");
        btnStop.setBackgroundColor(Color.rgb(180, 50, 50));
        btnStop.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lpStop = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpStop.setMargins(0, 16, 0, 16);
        btnStop.setLayoutParams(lpStop);
        btnStop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        layout.addView(btnStop);

        addSection(layout, "GARIS");
        addSlider(layout, "Ketebalan Garis Dalam", "line_width", 1, 15, 4, " px", null);
        addSlider(layout, "Transparansi Garis Dalam", "line_alpha", 30, 255, 235, "", null);
        addSlider(layout, "Ketebalan Garis Luar (Glow)", "band_width", 0, 40, 14, " px", null);
        addSlider(layout, "Transparansi Garis Luar", "band_alpha", 0, 200, 60, "", null);
        addSwitch(layout, "Outline Garis (Biar Jelas)", "outline_on", true);
        addSlider(layout, "Ketebalan Outline", "outline_w", 1, 8, 2, " px", null);

        addSection(layout, "WARNA GARIS");
        addSlider(layout, "Warna (Hue)", "color_hue", 0, 360, 150, "", this::refreshPreview);
        addSlider(layout, "Kepekatan Warna", "color_sat", 0, 100, 100, " %", this::refreshPreview);

        colorPreview = new TextView(this);
        colorPreview.setText("CONTOH WARNA GARIS");
        colorPreview.setTextColor(Color.BLACK);
        colorPreview.setGravity(Gravity.CENTER);
        colorPreview.setPadding(0, 28, 0, 28);
        LinearLayout.LayoutParams lpC = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpC.setMargins(0, 20, 0, 8);
        colorPreview.setLayoutParams(lpC);
        layout.addView(colorPreview);
        refreshPreview();

        addSection(layout, "BOLA & LUBANG");
        addSlider(layout, "Ukuran Lingkaran Bola", "ball_radius", 12, 65, 26, " px", null);
        addSlider(layout, "Lebar Mulut Lubang", "pocket_w", 30, 200, 80, " px", null);
        addSlider(layout, "Sensitivitas Geser (x0.1)", "sensitivity", 3, 20, 10, "", null);
        addSlider(layout, "Jumlah Pantulan (Banks)", "max_banks", 0, 4, 2, " rail", null);

        addSection(layout, "TAMPILAN");
        addSwitch(layout, "Tampilkan Garis 6 Lubang", "show_pockets", true);
        addSwitch(layout, "Bulatan Penggeser (Anti Ketutup Jempol)", "use_handle", true);
        addSlider(layout, "Jarak Bulatan Penggeser", "handle_dist", 50, 160, 100, " px", null);
        addSwitch(layout, "Tanda Titik Pantul", "show_bounce_marks", false);
        addSwitch(layout, "Batasi Bola di Dalam Kotak Putih", "clamp_balls", true);

        addSection(layout, "STICKER (PLASTIK BANTU)");
        addChoice(layout, "Warna Sticker", "sticker_color", new String[]{"Ikut warna garis utama", "Merah + Biru (seperti plastik)", "Biru", "Merah", "Hitam", "Putih", "Warna-warni (beda tiap arah)"}, 0);
        addSlider(layout, "Ketebalan Sticker (x0.5 px)", "sticker_width", 1, 10, 3, "", null);
        addSlider(layout, "Transparansi Sticker", "sticker_alpha", 20, 255, 160, "", null);
        TextView stkHint = new TextView(this);
        stkHint.setText("Tap tombol STK di menu overlay untuk ganti jumlah garis (STK1 sampai STK4 (1 pantul) dan STK5 (garis bola masuk)).");
        stkHint.setTextColor(Color.GRAY);
        stkHint.setPadding(0, dp(8), 0, 0);
        layout.addView(stkHint);

        scroll.addView(layout);
        setContentView(scroll);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void refreshPreview() {
        if (colorPreview == null) return;
        float[] hsv = new float[]{prefs.getInt("color_hue", 150), prefs.getInt("color_sat", 100) / 100f, 1f};
        colorPreview.setBackgroundColor(Color.HSVToColor(hsv));
    }

    private void addSection(LinearLayout p, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.rgb(0, 220, 140));
        tv.setTextSize(13f);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(24), 0, 0);
        p.addView(tv);
    }

    private void addSlider(LinearLayout p, String label, String key, int min, int max, int def, String unit, Runnable after) {
        int val = prefs.getInt(key, def);
        TextView tv = new TextView(this);
        tv.setText(label + ": " + val + unit);
        tv.setTextColor(Color.LTGRAY);
        tv.setPadding(0, dp(14), 0, dp(4));
        p.addView(tv);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, val - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = progress + min;
                tv.setText(label + ": " + v + unit);
                prefs.edit().putInt(key, v).apply();
                if (after != null) after.run();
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
        sw.setPadding(0, dp(12), 0, dp(12));
        sw.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            notifyOverlay();
        });
        p.addView(sw);
    }

    private void addChoice(LinearLayout p, String label, String key, String[] names, int def) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.rgb(40, 48, 60));
        int cur = Math.max(0, Math.min(names.length - 1, prefs.getInt(key, def)));
        b.setText(label + ": " + names[cur]);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(12), 0, dp(4));
        b.setLayoutParams(lp);
        b.setOnClickListener(view -> {
            int now = Math.max(0, Math.min(names.length - 1, prefs.getInt(key, def)));
            int next = (now + 1) % names.length;
            prefs.edit().putInt(key, next).apply();
            b.setText(label + ": " + names[next]);
            notifyOverlay();
        });
        p.addView(b);
    }

    private void notifyOverlay() {
        Intent i = new Intent(ACTION_RELOAD);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }
}