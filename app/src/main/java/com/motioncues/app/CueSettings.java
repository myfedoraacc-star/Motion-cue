package com.motioncues.app;

import android.content.Context;
import android.content.SharedPreferences;

/** All user-customizable options, stored in SharedPreferences. */
public final class CueSettings {

    public static final String PREFS = "motion_cue_settings";

    public static final int PATTERN_SIDES = 0;
    public static final int PATTERN_FRAME = 1;
    public static final int PATTERN_GRID = 2;
    public static final int PATTERN_CORNERS = 3;

    public static final int SHAPE_CIRCLE = 0;
    public static final int SHAPE_RING = 1;
    public static final int SHAPE_SQUARE = 2;

    public static final String[] PATTERN_NAMES = {"Sides", "Frame", "Grid", "Corners"};
    public static final String[] SHAPE_NAMES = {"Dot", "Ring", "Square"};

    public static final int[] COLORS = {
            0xFFFFFFFF, 0xFF000000, 0xFF9E9E9E, 0xFF42A5F5,
            0xFF66BB6A, 0xFFFFA726, 0xFFEC407A, 0xFFFFEE58, 0xFFAB47BC
    };
    public static final String[] COLOR_NAMES = {
            "White", "Black", "Gray", "Blue", "Green", "Orange", "Pink", "Yellow", "Purple"
    };

    // Keys
    static final String K_PATTERN = "pattern";
    static final String K_SHAPE = "shape";
    static final String K_DOTS = "dots_per_side";
    static final String K_COLUMNS = "columns";
    static final String K_SIZE = "dot_size_dp";
    static final String K_COLOR = "color";
    static final String K_OUTLINE = "outline";
    static final String K_OPACITY = "opacity";
    static final String K_SENS = "sensitivity";
    static final String K_TRAVEL = "max_travel_dp";
    static final String K_SMOOTH = "smoothness";
    static final String K_GYRO = "use_gyro";
    static final String K_INVERT = "invert";
    static final String K_AUTOHIDE = "auto_hide";
    static final String K_HIDE_DELAY = "hide_delay_s";
    static final String K_INSET = "edge_inset_dp";

    public int pattern = PATTERN_SIDES;
    public int shape = SHAPE_CIRCLE;
    public int dotsPerSide = 6;      // 3..12
    public int columns = 2;          // 1..3
    public int dotSizeDp = 10;       // 4..28
    public int color = 0xFFFFFFFF;
    public boolean outline = true;   // contrasting outline, visible on any background
    public int opacity = 70;         // 10..100 %
    public int sensitivity = 100;    // 10..300 %
    public int maxTravelDp = 48;     // 10..120
    public int smoothness = 30;      // 0..100
    public boolean useGyro = true;
    public boolean invert = false;
    public boolean autoHide = false;
    public int hideDelaySec = 3;     // 1..15
    public int edgeInsetDp = 16;     // 4..80

    public static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static CueSettings load(Context c) {
        SharedPreferences p = prefs(c);
        CueSettings s = new CueSettings();
        s.pattern = p.getInt(K_PATTERN, s.pattern);
        s.shape = p.getInt(K_SHAPE, s.shape);
        s.dotsPerSide = p.getInt(K_DOTS, s.dotsPerSide);
        s.columns = p.getInt(K_COLUMNS, s.columns);
        s.dotSizeDp = p.getInt(K_SIZE, s.dotSizeDp);
        s.color = p.getInt(K_COLOR, s.color);
        s.outline = p.getBoolean(K_OUTLINE, s.outline);
        s.opacity = p.getInt(K_OPACITY, s.opacity);
        s.sensitivity = p.getInt(K_SENS, s.sensitivity);
        s.maxTravelDp = p.getInt(K_TRAVEL, s.maxTravelDp);
        s.smoothness = p.getInt(K_SMOOTH, s.smoothness);
        s.useGyro = p.getBoolean(K_GYRO, s.useGyro);
        s.invert = p.getBoolean(K_INVERT, s.invert);
        s.autoHide = p.getBoolean(K_AUTOHIDE, s.autoHide);
        s.hideDelaySec = p.getInt(K_HIDE_DELAY, s.hideDelaySec);
        s.edgeInsetDp = p.getInt(K_INSET, s.edgeInsetDp);
        return s;
    }

    public static void resetDefaults(Context c) {
        prefs(c).edit().clear().apply();
    }
}
