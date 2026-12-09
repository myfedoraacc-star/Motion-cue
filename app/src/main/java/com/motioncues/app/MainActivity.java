package com.motioncues.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Settings screen with a live preview. All UI is built in code (no layout XML). */
public class MainActivity extends Activity {

    private static final int BG = 0xFF101418;
    private static final int CARD = 0xFF1B2128;
    private static final int ACCENT = 0xFF4FC3F7;
    private static final int TEXT = 0xFFECEFF1;
    private static final int SUB = 0xFF90A4AE;

    private SharedPreferences prefs;
    private CueSettings s;
    private float density;
    private Button toggle;
    private TextView status;
    private CueView preview;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;
        prefs = CueSettings.prefs(this);
        s = CueSettings.load(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        setContentView(buildUi());

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private int dp(float v) { return Math.round(v * density); }

    // ---------------------------------------------------------------- UI construction

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(36));
        scroll.addView(root);

        TextView title = text("Motion Cues", 28, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);
        root.addView(text("Animated dots that move with the vehicle, so your eyes see the motion your body feels. Helps reduce car sickness while reading or watching.", 14, SUB), lp(0, dp(6), 0, dp(14)));

        // Status + main toggle
        LinearLayout top = card(root);
        status = text("", 15, TEXT);
        top.addView(status);
        toggle = new Button(this);
        toggle.setAllCaps(false);
        toggle.setTextSize(17);
        toggle.setTextColor(Color.BLACK);
        toggle.setBackground(round(ACCENT, 14));
        toggle.setOnClickListener(v -> onToggle());
        top.addView(toggle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        ((LinearLayout.LayoutParams) toggle.getLayoutParams()).topMargin = dp(10);
        top.addView(text("Tip: add the \"Motion Cues\" tile to Quick Settings to toggle it from the notification shade.", 12, SUB), lp(0, dp(8), 0, 0));

        // Live preview
        LinearLayout pc = card(root);
        pc.addView(header("Preview"));
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(round(0xFF263238, 12));
        frame.setClipToOutline(true);
        TextView fake = text("Sample text you might be reading in the car. Move or tilt your phone, or turn on the demo drive, to see how the dots respond.", 15, 0xFFB0BEC5);
        fake.setPadding(dp(56), dp(24), dp(56), dp(24));
        frame.addView(fake);
        preview = new CueView(this);
        frame.addView(preview, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pc.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));
        Switch demo = sw("Demo drive (simulated accelerate, turn, brake)", false, on -> preview.setDemo(on));
        pc.addView(demo, lp(0, dp(8), 0, 0));

        // Appearance
        LinearLayout ap = card(root);
        ap.addView(header("Appearance"));
        ap.addView(label("Layout"));
        ap.addView(segmented(CueSettings.PATTERN_NAMES, s.pattern, i -> putInt(CueSettings.K_PATTERN, i)));
        ap.addView(label("Shape"));
        ap.addView(segmented(CueSettings.SHAPE_NAMES, s.shape, i -> putInt(CueSettings.K_SHAPE, i)));
        ap.addView(label("Color"));
        ap.addView(colorRow());
        ap.addView(sw("Contrast outline (visible on light and dark screens)", s.outline, on -> putBool(CueSettings.K_OUTLINE, on)));
        ap.addView(slider("Dot size", 4, 28, s.dotSizeDp, " dp", v -> putInt(CueSettings.K_SIZE, v)));
        ap.addView(slider("Opacity", 10, 100, s.opacity, "%", v -> putInt(CueSettings.K_OPACITY, v)));
        ap.addView(slider("Dots per side", 3, 12, s.dotsPerSide, "", v -> putInt(CueSettings.K_DOTS, v)));
        ap.addView(slider("Columns / rows deep", 1, 3, s.columns, "", v -> putInt(CueSettings.K_COLUMNS, v)));
        ap.addView(slider("Distance from edge", 4, 80, s.edgeInsetDp, " dp", v -> putInt(CueSettings.K_INSET, v)));
        ap.addView(text("Over other apps, Android limits overlays to 80% opacity so your taps still go through.", 12, SUB), lp(0, dp(4), 0, 0));

        // Motion
        LinearLayout mo = card(root);
        mo.addView(header("Motion"));
        mo.addView(slider("Sensitivity", 10, 300, s.sensitivity, "%", v -> putInt(CueSettings.K_SENS, v)));
        mo.addView(slider("Maximum movement", 10, 120, s.maxTravelDp, " dp", v -> putInt(CueSettings.K_TRAVEL, v)));
        mo.addView(slider("Smoothness", 0, 100, s.smoothness, "%", v -> putInt(CueSettings.K_SMOOTH, v)));
        mo.addView(sw("Use gyroscope for turns", s.useGyro, on -> putBool(CueSettings.K_GYRO, on)));
        mo.addView(sw("Invert direction", s.invert, on -> putBool(CueSettings.K_INVERT, on)));

        // Visibility
        LinearLayout vi = card(root);
        vi.addView(header("Visibility"));
        vi.addView(sw("Hide dots when the vehicle is steady", s.autoHide, on -> putBool(CueSettings.K_AUTOHIDE, on)));
        vi.addView(slider("Hide after", 1, 15, s.hideDelaySec, " s", v -> putInt(CueSettings.K_HIDE_DELAY, v)));

        // How it works + reset
        LinearLayout hw = card(root);
        hw.addView(header("How it works"));
        hw.addView(text("Car sickness comes from a mismatch: your inner ear feels the car move while your eyes see a still screen. The dots show that motion. They slide down when the car speeds up, up when it brakes, and sideways in turns, the way the scenery outside would.\n\nWorks with the phone held upright, flat, or in landscape. Best results with the phone fairly steady in your hand or on a mount.", 14, SUB));
        Button reset = new Button(this);
        reset.setAllCaps(false);
        reset.setText("Reset to defaults");
        reset.setTextColor(TEXT);
        reset.setBackground(round(0xFF37474F, 12));
        reset.setOnClickListener(v -> { CueSettings.resetDefaults(this); recreate(); });
        hw.addView(reset, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        ((LinearLayout.LayoutParams) reset.getLayoutParams()).topMargin = dp(12);

        return scroll;
    }

    // ---------------------------------------------------------------- actions

    private void onToggle() {
        if (MotionCueService.isRunning()) {
            MotionCueService.stop(this);
        } else if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } else {
            MotionCueService.start(this);
        }
        handler.postDelayed(this::refreshStatus, 300);
        handler.postDelayed(this::refreshStatus, 1000);
    }

    private void refreshStatus() {
        boolean on = MotionCueService.isRunning();
        boolean perm = Settings.canDrawOverlays(this);
        if (on) {
            status.setText("● Motion cues are ON over all apps");
            status.setTextColor(0xFF81C784);
            toggle.setText("Turn off motion cues");
        } else if (!perm) {
            status.setText("Needs permission to show dots over other apps");
            status.setTextColor(0xFFFFB74D);
            toggle.setText("Grant \"Display over other apps\"");
        } else {
            status.setText("Motion cues are off");
            status.setTextColor(SUB);
            toggle.setText("Turn on motion cues");
        }
        if (!preview.engine().hasSensors()) {
            status.setText(status.getText() + "\n(No motion sensors found on this device)");
        }
    }

    private void putInt(String k, int v) { prefs.edit().putInt(k, v).apply(); }
    private void putBool(String k, boolean v) { prefs.edit().putBoolean(k, v).apply(); }

    // ---------------------------------------------------------------- widget helpers

    interface IntCb { void on(int v); }
    interface BoolCb { void on(boolean v); }

    private LinearLayout.LayoutParams lp(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(l, t, r, b);
        return p;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String t, float sp, int color) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setLineSpacing(0, 1.15f);
        return tv;
    }

    private TextView header(String t) {
        TextView tv = text(t, 18, TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private TextView label(String t) {
        TextView tv = text(t, 14, SUB);
        tv.setPadding(0, dp(10), 0, dp(6));
        return tv;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setBackground(round(CARD, 16));
        parent.addView(c, lp(0, 0, 0, dp(14)));
        return c;
    }

    private Switch sw(String t, boolean checked, BoolCb cb) {
        Switch w = new Switch(this);
        w.setText(t);
        w.setTextColor(TEXT);
        w.setTextSize(15);
        w.setChecked(checked);
        w.setPadding(0, dp(8), 0, dp(8));
        w.setOnCheckedChangeListener((b, on) -> cb.on(on));
        return w;
    }

    private View slider(String name, int min, int max, int value, String unit, IntCb cb) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(8), 0, 0);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView n = text(name, 15, TEXT);
        TextView v = text(value + unit, 15, ACCENT);
        v.setGravity(Gravity.END);
        row.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(v);
        col.addView(row);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, value - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                v.setText((p + min) + unit);
                if (fromUser) cb.on(p + min);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        col.addView(sb, lp(0, dp(2), 0, 0));
        return col;
    }

    private View segmented(String[] names, int selected, IntCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(round(0xFF263238, 12));
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        TextView[] items = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = text(names[i], 14, TEXT);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(9), 0, dp(9));
            t.setOnClickListener(v -> {
                for (int j = 0; j < items.length; j++) styleSeg(items[j], j == idx);
                cb.on(idx);
            });
            items[i] = t;
            styleSeg(t, i == selected);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        return row;
    }

    private void styleSeg(TextView t, boolean on) {
        t.setBackground(on ? round(ACCENT, 10) : null);
        t.setTextColor(on ? Color.BLACK : TEXT);
    }

    private View colorRow() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(row);
        View[] chips = new View[CueSettings.COLORS.length];
        for (int i = 0; i < CueSettings.COLORS.length; i++) {
            final int c = CueSettings.COLORS[i];
            View chip = new View(this);
            chip.setContentDescription(CueSettings.COLOR_NAMES[i]);
            chips[i] = chip;
            styleChip(chip, c, c == s.color);
            chip.setOnClickListener(v -> {
                for (int j = 0; j < chips.length; j++) styleChip(chips[j], CueSettings.COLORS[j], chips[j] == v);
                putInt(CueSettings.K_COLOR, c);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(38), dp(38));
            p.setMargins(0, 0, dp(10), 0);
            row.addView(chip, p);
        }
        return hs;
    }

    private void styleChip(View chip, int color, boolean selected) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(selected ? 3 : 1), selected ? ACCENT : 0xFF546E7A);
        chip.setBackground(g);
    }
}
