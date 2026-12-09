package com.motioncues.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Display;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Draws the motion cue dots and animates them from the sensor engine. */
public class CueView extends View implements SharedPreferences.OnSharedPreferenceChangeListener {

    private static final float MOTION_THRESHOLD = 0.35f; // m/s^2, for auto-hide

    private final CueEngine engine;
    private CueSettings s;
    private final float density;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<float[]> dots = new ArrayList<>();
    private final float[] norm = new float[2];

    private float offX, offY, velX, velY;
    private float visibility = 1f;
    private long lastFrameMs;
    private long lastMotionMs;
    private float windowAlphaCap = 1f;
    private boolean running;

    public CueView(Context ctx) {
        super(ctx);
        density = ctx.getResources().getDisplayMetrics().density;
        engine = new CueEngine(ctx);
        s = CueSettings.load(ctx);
        engine.setSmoothness(s.smoothness);
        stroke.setStyle(Paint.Style.STROKE);
        lastMotionMs = SystemClock.uptimeMillis();
    }

    public CueEngine engine() { return engine; }

    /**
     * Android blocks touches from passing through overlay windows more opaque than 0.8,
     * so the overlay window is capped there and paint alpha is scaled to compensate.
     */
    public void setWindowAlphaCap(float cap) {
        windowAlphaCap = Math.max(0.1f, Math.min(1f, cap));
        invalidate();
    }

    public void setDemo(boolean on) { engine.setDemo(on); }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        CueSettings.prefs(getContext()).registerOnSharedPreferenceChangeListener(this);
        engine.start();
        running = true;
        lastFrameMs = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        engine.stop();
        CueSettings.prefs(getContext()).unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        s = CueSettings.load(getContext());
        engine.setSmoothness(s.smoothness);
        layoutDots(getWidth(), getHeight());
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        layoutDots(w, h);
    }

    private float dp(float v) { return v * density; }

    private void layoutDots(int w, int h) {
        dots.clear();
        if (w <= 0 || h <= 0) return;
        float size = dp(s.dotSizeDp);
        float inset = dp(s.edgeInsetDp) + size / 2f;
        float gap = size * 2.4f;
        int n = Math.max(2, s.dotsPerSide);
        int cols = Math.max(1, Math.min(3, s.columns));

        switch (s.pattern) {
            case CueSettings.PATTERN_GRID: {
                int rows = n + 2;
                int gc = Math.max(2, Math.round(rows * (float) w / h));
                for (int r = 0; r < rows; r++)
                    for (int c = 0; c < gc; c++)
                        dots.add(new float[]{(c + 0.5f) * w / gc, (r + 0.5f) * h / rows});
                break;
            }
            case CueSettings.PATTERN_CORNERS: {
                int k = cols + 1;
                for (int i = 0; i < k; i++)
                    for (int j = 0; j < k; j++) {
                        if (i + j > k) continue; // triangular cluster pointing inward
                        float x = inset + i * gap, y = inset + j * gap;
                        dots.add(new float[]{x, y});
                        dots.add(new float[]{w - x, y});
                        dots.add(new float[]{x, h - y});
                        dots.add(new float[]{w - x, h - y});
                    }
                break;
            }
            case CueSettings.PATTERN_FRAME:
            case CueSettings.PATTERN_SIDES:
            default: {
                float top = h * 0.12f, bottom = h * 0.88f;
                for (int r = 0; r < n; r++) {
                    float y = top + (bottom - top) * r / (n - 1f);
                    for (int c = 0; c < cols; c++) {
                        float x = inset + c * gap;
                        dots.add(new float[]{x, y});
                        dots.add(new float[]{w - x, y});
                    }
                }
                if (s.pattern == CueSettings.PATTERN_FRAME) {
                    int m = Math.max(2, Math.round(n * (float) w / h));
                    float left = w * 0.25f, right = w * 0.75f;
                    for (int i = 0; i < m; i++) {
                        float x = m == 1 ? w / 2f : left + (right - left) * i / (m - 1f);
                        for (int c = 0; c < cols; c++) {
                            float y = inset + c * gap;
                            dots.add(new float[]{x, y});
                            dots.add(new float[]{x, h - y});
                        }
                    }
                }
                break;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;

        Display d = getDisplay();
        if (d != null) engine.setRotation(d.getRotation());

        // Target offset from motion.
        float gain = s.sensitivity / 100f;
        MotionMath.toOffset(engine.forward(), engine.right(), engine.yaw(), gain,
                s.useGyro, s.invert, norm);
        float travel = dp(s.maxTravelDp);
        float tx = norm[0] * travel, ty = norm[1] * travel;

        // Critically damped spring toward the target: smooth, no overshoot wobble.
        // Spring speed: ~35 rad/s (snappy, ~30 ms) at 0% smoothness, ~12 rad/s at 100%.
        float omega = 35f - 23f * (s.smoothness / 100f);
        // Exact critically damped step: stable at any frame rate, never overshoots.
        float decay = (float) Math.exp(-omega * dt);
        float xx = offX - tx, tmpX = (velX + omega * xx) * dt;
        velX = (velX - omega * tmpX) * decay;
        offX = tx + (xx + tmpX) * decay;
        float yy = offY - ty, tmpY = (velY + omega * yy) * dt;
        velY = (velY - omega * tmpY) * decay;
        offY = ty + (yy + tmpY) * decay;

        // Auto-hide when the vehicle is steady.
        float targetVis = 1f;
        if (s.autoHide && !engine.isDemo()) {
            if (engine.motionLevel() > MOTION_THRESHOLD) lastMotionMs = now;
            targetVis = (now - lastMotionMs) > s.hideDelaySec * 1000L ? 0f : 1f;
        }
        float fadeRate = targetVis > visibility ? 4f : 1.2f; // fade in fast, out slowly
        visibility += Math.signum(targetVis - visibility) * Math.min(Math.abs(targetVis - visibility), fadeRate * dt);

        if (visibility > 0.01f) drawDots(canvas);

        if (running) postInvalidateOnAnimation();
    }

    private void drawDots(Canvas canvas) {
        float size = dp(s.dotSizeDp);
        float r = size / 2f;
        float alpha = Math.min(1f, (s.opacity / 100f) / windowAlphaCap) * visibility;
        int a = Math.round(alpha * 255);

        fill.setColor(s.color);
        fill.setAlpha(a);
        boolean ring = s.shape == CueSettings.SHAPE_RING;
        fill.setStyle(ring ? Paint.Style.STROKE : Paint.Style.FILL);
        fill.setStrokeWidth(Math.max(dp(1.5f), size * 0.22f));

        boolean light = luminance(s.color) > 0.5f;
        stroke.setColor(light ? Color.BLACK : Color.WHITE);
        stroke.setAlpha(Math.round(a * 0.55f));
        stroke.setStrokeWidth(Math.max(dp(1f), size * 0.12f));

        for (float[] p : dots) {
            float x = p[0] + offX, y = p[1] + offY;
            if (s.shape == CueSettings.SHAPE_SQUARE) {
                canvas.drawRect(x - r, y - r, x + r, y + r, fill);
                if (s.outline) canvas.drawRect(x - r, y - r, x + r, y + r, stroke);
            } else {
                float rr = ring ? r - fill.getStrokeWidth() / 2f : r;
                canvas.drawCircle(x, y, rr, fill);
                if (s.outline) canvas.drawCircle(x, y, r + stroke.getStrokeWidth() / 2f, stroke);
            }
        }
    }

    private static float luminance(int c) {
        return (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f;
    }
}
