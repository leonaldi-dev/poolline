package com.leo.poolline;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class MainActivity extends AppCompatActivity {
    public static final String PREFS = "pool_prefs";
    public static final String ACTION_RELOAD = "com.leo.poolline.RELOAD";

    private static final int BG = Color.rgb(13, 17, 23);
    private static final int CARD = Color.rgb(22, 27, 36);
    private static final int STROKE = Color.rgb(38, 45, 58);
    private static final int ACCENT = Color.rgb(0, 232, 143);
    private static final int TEXT = Color.rgb(236, 240, 246);
    private static final int MUTED = Color.rgb(134, 144, 160);
    private static final int TRACK = Color.rgb(52, 60, 76);
    private static final int DANGER = Color.rgb(229, 72, 77);

    private static final int[] PRESET_RGB = {
            0x000000, 0xFFFFFF, 0xFF3B30, 0xFF9500, 0xFFE600,
            0x00FF88, 0x00E5FF, 0x2979FF, 0xB964FF, 0xFF40A0
    };

    private SharedPreferences prefs;
    private int curRgb;
    private boolean syncing = false;
    private SeekBar sbH, sbS, sbV;
    private TextView tvH, tvS, tvV;
    private EditText hexInput;
    private GradientDrawable chipBg;
    private final GradientDrawable[] swatchBgs = new GradientDrawable[PRESET_RGB.length];
    private SwitchCompat swAim, swBounce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(32));
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            root.setPadding(dp(16), dp(20) + insets.getSystemWindowInsetTop(), dp(16), dp(32) + insets.getSystemWindowInsetBottom());
            return insets;
        });

        root.addView(text("Pool Line Overlay", 26, TEXT, true));
        TextView sub = text("Garis bidik untuk 8 Ball Pool", 13, MUTED, false);
        sub.setPadding(0, dp(2), 0, dp(4));
        root.addView(sub);

        // ===== tombol utama =====
        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        Button start = makeButton("NYALAKAN", ACCENT, Color.rgb(5, 25, 16));
        Button stop = makeButton("MATIKAN", DANGER, Color.WHITE);
        LinearLayout.LayoutParams lpS = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lpS.setMargins(0, dp(12), dp(6), 0);
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lpT.setMargins(dp(6), dp(12), 0, 0);
        mainRow.addView(start, lpS);
        mainRow.addView(stop, lpT);
        root.addView(mainRow);

        start.setOnClickListener(v -> {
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
        stop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));

        // ===== panduan garis =====
        LinearLayout g1 = card(root, "PANDUAN GARIS");
        swAim = addSwitch(g1, "Garis Bidik (AIM)", "aim_on", true);
        swBounce = addSwitch(g1, "Garis Pantul + Lingkaran Arah", "bounce_on", true);
        addSwitch(g1, "Tampilkan Garis 6 Lubang", "show_pockets", true);
        addSwitch(g1, "Sorot Lubang Terbaik", "best_pocket", true);
        addSwitch(g1, "HUD Sudut Potong dan Kesulitan", "show_hud", true);
        addSwitch(g1, "Tanda Titik Pantul", "show_bounce_marks", false);
        addSlider(g1, "Jumlah Pantulan (Banks)", "max_banks", 0, 4, 2, " rail");

        // ===== garis =====
        LinearLayout g2 = card(root, "GARIS");
        addSlider(g2, "Ketebalan Garis Dalam", "line_width", 1, 15, 4, " px");
        addSlider(g2, "Transparansi Garis Dalam", "line_alpha", 30, 255, 235, "");
        addSlider(g2, "Ketebalan Garis Luar (Glow)", "band_width", 0, 40, 14, " px");
        addSlider(g2, "Transparansi Garis Luar", "band_alpha", 0, 200, 60, "");
        addSwitch(g2, "Outline Garis (Biar Jelas)", "outline_on", true);
        addSlider(g2, "Ketebalan Outline", "outline_w", 1, 8, 2, " px");

        // ===== warna =====
        LinearLayout g3 = card(root, "WARNA GARIS");
        buildColorPicker(g3);

        // ===== bola & lubang =====
        LinearLayout g4 = card(root, "BOLA & LUBANG");
        addSlider(g4, "Ukuran Lingkaran Bola", "ball_radius", 12, 65, 26, " px");
        addSlider(g4, "Lebar Mulut Lubang", "pocket_w", 30, 200, 80, " px");
        addSlider(g4, "Sensitivitas Geser (x0.1)", "sensitivity", 3, 20, 10, "");

        // ===== penggeser =====
        LinearLayout g5 = card(root, "AREA GESER BOLA & MEJA");
        addChoice(g5, "Bentuk Area Geser", "handle_shape", new String[]{"Kotak", "Lingkaran"}, 0);
        addSlider(g5, "Transparansi Area Geser", "handle_alpha", 0, 255, 90, "");
        addSwitch(g5, "Mode Ringan Saat Digeser (glow dan outline sembunyi sementara)", "lite_drag", true);
        addSlider(g5, "Ukuran Area Geser", "handle_size", 50, 220, 100, " px");
        addSwitch(g5, "Batasi Bola di Dalam Kotak Putih", "clamp_balls", true);

        // ===== tombol menu mengambang =====
        LinearLayout g6 = card(root, "TOMBOL MENU MENGAMBANG");
        TextView hint0 = text("Pilih tombol yang tampil di menu overlay. Tombol H selalu tampil.", 12, MUTED, false);
        hint0.setPadding(0, dp(6), 0, 0);
        g6.addView(hint0);
        addSwitch(g6, "Kunci Meja", "btn_lock", true);
        addSwitch(g6, "Warna", "btn_color", true);
        addSwitch(g6, "AIM", "btn_aim", true);
        addSwitch(g6, "LINE (Garis Pantul)", "btn_line", true);
        addSwitch(g6, "STK (Sticker)", "btn_stk", true);
        addSwitch(g6, "Mata (Sembunyikan Semua)", "btn_eye", true);
        addSwitch(g6, "RST (Reset Meja)", "btn_reset", true);

        // ===== sticker =====
        LinearLayout g7 = card(root, "STICKER (PLASTIK BANTU)");
        addChoice(g7, "Warna Sticker", "sticker_color", new String[]{"Ikut warna garis utama", "Merah + Biru (seperti plastik)", "Biru", "Merah", "Hitam", "Putih", "Warna-warni (beda tiap arah)"}, 0);
        addSlider(g7, "Ketebalan Sticker (x0.5 px)", "sticker_width", 1, 10, 3, "");
        addSlider(g7, "Transparansi Sticker", "sticker_alpha", 20, 255, 160, "");
        TextView stkHint = text("Tap tombol STK di menu overlay untuk ganti jumlah garis (STK1 sampai STK4 (1 pantul) dan STK5 (garis bola masuk)).", 12, MUTED, false);
        stkHint.setPadding(0, dp(10), 0, 0);
        g7.addView(stkHint);

        scroll.addView(root);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (swAim != null) swAim.setChecked(prefs.getBoolean("aim_on", true));
        if (swBounce != null) swBounce.setChecked(prefs.getBoolean("bounce_on", true));
        if (sbH != null) {
            curRgb = loadRgb();
            refreshColorUi(true);
        }
    }

    // ===== color picker =====
    private int loadRgb() {
        if (prefs.contains("line_color")) return prefs.getInt("line_color", 0x00FF88) & 0xFFFFFF;
        float[] hsv = {prefs.getInt("color_hue", 150), prefs.getInt("color_sat", 100) / 100f, 1f};
        return Color.HSVToColor(hsv) & 0xFFFFFF;
    }

    private void buildColorPicker(LinearLayout c) {
        curRgb = loadRgb();

        TextView hint = text("Pilih warna jadi, atur Hue/Saturasi/Kecerahan, atau ketik kode #RRGGBB.", 12, MUTED, false);
        hint.setPadding(0, dp(6), 0, 0);
        c.addView(hint);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);

        View chip = new View(this);
        chipBg = roundBg(0xFF000000 | curRgb, dp(10), Color.argb(120, 255, 255, 255));
        chip.setBackground(chipBg);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(56), dp(44));
        cl.setMargins(0, dp(12), dp(12), 0);
        row1.addView(chip, cl);

        hexInput = new EditText(this);
        hexInput.setSingleLine(true);
        hexInput.setTextColor(TEXT);
        hexInput.setHintTextColor(MUTED);
        hexInput.setHint("#RRGGBB");
        hexInput.setTextSize(15f);
        hexInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        hexInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hexInput.setBackground(roundBg(Color.rgb(30, 36, 48), dp(10), STROKE));
        hexInput.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(0, dp(44), 1f);
        hl.setMargins(0, dp(12), dp(8), 0);
        row1.addView(hexInput, hl);

        Button apply = makeButton("OK", ACCENT, Color.rgb(5, 25, 16));
        apply.setMinHeight(0);
        apply.setMinimumHeight(0);
        apply.setOnClickListener(v -> applyHex());
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(64), dp(44));
        al.setMargins(0, dp(12), 0, 0);
        row1.addView(apply, al);
        c.addView(row1);

        int perRow = 5;
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rl.setMargins(0, dp(14), 0, 0);
            for (int k = 0; k < perRow; k++) {
                final int idx = r * perRow + k;
                View sw = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(0xFF000000 | PRESET_RGB[idx]);
                swatchBgs[idx] = g;
                sw.setBackground(g);
                sw.setOnClickListener(v -> setColor(PRESET_RGB[idx], true));
                LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(42), dp(42));
                sl.setMargins(0, 0, dp(14), 0);
                row.addView(sw, sl);
            }
            c.addView(row, rl);
        }

        TextView[] h = new TextView[1];
        TextView[] s = new TextView[1];
        TextView[] vv = new TextView[1];
        sbH = addColorSlider(c, "Warna (Hue)", 360, h);
        sbS = addColorSlider(c, "Saturasi", 100, s);
        sbV = addColorSlider(c, "Kecerahan", 100, vv);
        tvH = h[0];
        tvS = s[0];
        tvV = vv[0];
        refreshColorUi(true);
    }

    private SeekBar addColorSlider(LinearLayout c, String label, int max, TextView[] holder) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setPadding(0, dp(14), 0, 0);
        TextView l = text(label, 14, TEXT, false);
        TextView v = text("", 14, ACCENT, true);
        holder[0] = v;
        head.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(v);
        c.addView(head);

        SeekBar sb = new SeekBar(this);
        tint(sb);
        sb.setMax(max);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncing || !fromUser) return;
                float hh = Math.min(359.9f, (float) sbH.getProgress());
                float sa = sbS.getProgress() / 100f;
                float va = sbV.getProgress() / 100f;
                setColor(Color.HSVToColor(new float[]{hh, sa, va}), false);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        c.addView(sb);
        return sb;
    }

    private void setColor(int rgb, boolean updateSliders) {
        curRgb = rgb & 0xFFFFFF;
        float[] hsv = new float[3];
        Color.colorToHSV(0xFF000000 | curRgb, hsv);
        prefs.edit().putInt("line_color", curRgb)
                .putInt("color_hue", Math.round(hsv[0]))
                .putInt("color_sat", Math.round(hsv[1] * 100f)).apply();
        refreshColorUi(updateSliders);
        notifyOverlay();
    }

    private void refreshColorUi(boolean updateSliders) {
        float[] hsv = new float[3];
        Color.colorToHSV(0xFF000000 | curRgb, hsv);
        if (chipBg != null) chipBg.setColor(0xFF000000 | curRgb);
        if (hexInput != null) hexInput.setText(String.format(java.util.Locale.US, "#%06X", curRgb));
        for (int i = 0; i < swatchBgs.length; i++) {
            if (swatchBgs[i] == null) continue;
            boolean sel = PRESET_RGB[i] == curRgb;
            swatchBgs[i].setStroke(sel ? dp(3) : dp(1), sel ? Color.WHITE : Color.argb(90, 255, 255, 255));
        }
        if (sbH == null) return;
        if (updateSliders) {
            syncing = true;
            sbH.setProgress(Math.round(hsv[0]));
            sbS.setProgress(Math.round(hsv[1] * 100f));
            sbV.setProgress(Math.round(hsv[2] * 100f));
            syncing = false;
        }
        tvH.setText(sbH.getProgress() + "\u00B0");
        tvS.setText(sbS.getProgress() + " %");
        tvV.setText(sbV.getProgress() + " %");
    }

    private void applyHex() {
        String s = hexInput.getText().toString().trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() != 6) {
            Toast.makeText(this, "Kode warna harus 6 digit, contoh #00FF88", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            int v = Integer.parseInt(s, 16);
            setColor(v, true);
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(hexInput.getWindowToken(), 0);
            hexInput.clearFocus();
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Kode warna tidak valid", Toast.LENGTH_SHORT).show();
        }
    }

    // ===== helper tampilan =====
    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private GradientDrawable roundBg(int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private LinearLayout card(LinearLayout parent, String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(roundBg(CARD, dp(16), STROKE));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(12), 0, 0);
        parent.addView(c, lp);
        TextView h = text(title, 12, ACCENT, true);
        h.setLetterSpacing(0.1f);
        c.addView(h);
        return c;
    }

    private Button makeButton(String label, int fill, int textColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(14f);
        b.setTypeface(null, Typeface.BOLD);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        GradientDrawable bg = roundBg(fill, dp(12), 0);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Color.argb(60, 255, 255, 255)), bg, null));
        return b;
    }

    private void tint(SeekBar sb) {
        sb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        sb.setThumbTintList(ColorStateList.valueOf(ACCENT));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(TRACK));
    }

    private void addSlider(LinearLayout p, final String label, final String key, final int min, int max, int def, final String unit) {
        int val = prefs.getInt(key, def);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setPadding(0, dp(14), 0, 0);
        TextView l = text(label, 14, TEXT, false);
        final TextView v = text(val + unit, 14, ACCENT, true);
        head.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(v);
        p.addView(head);

        SeekBar sb = new SeekBar(this);
        tint(sb);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, val - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int nv = progress + min;
                v.setText(nv + unit);
                prefs.edit().putInt(key, nv).apply();
                notifyOverlay();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        p.addView(sb);
    }

    private SwitchCompat addSwitch(LinearLayout p, String label, final String key, boolean def) {
        SwitchCompat sw = new SwitchCompat(this);
        sw.setText(label);
        sw.setTextColor(TEXT);
        sw.setTextSize(15f);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setPadding(0, dp(10), 0, dp(10));
        int[][] st = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(st, new int[]{ACCENT, MUTED}));
        sw.setTrackTintList(new ColorStateList(st, new int[]{Color.argb(110, 0, 232, 143), TRACK}));
        sw.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            notifyOverlay();
        });
        p.addView(sw);
        return sw;
    }

    private void addChoice(LinearLayout p, final String label, final String key, final String[] names, final int def) {
        final Button b = makeButton("", Color.rgb(40, 48, 60), TEXT);
        b.setTypeface(null, Typeface.NORMAL);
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