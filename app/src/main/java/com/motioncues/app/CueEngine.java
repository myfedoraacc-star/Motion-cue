package com.motioncues.app;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;

/**
 * Reads the motion sensors and keeps a low-pass filtered estimate of the vehicle's
 * forward / sideways acceleration and turn rate.
 */
public final class CueEngine implements SensorEventListener {

    private final SensorManager sm;
    private final Sensor linSensor, gravSensor, accelSensor, gyroSensor;

    private final float[] lin = new float[3];
    private final float[] grav = {0, 9.81f, 0};
    private final float[] gyro = new float[3];
    private final float[] frame = new float[3];

    // Filtered outputs (read from UI thread; sensor callbacks are delivered on main looper too).
    private float fForward, fRight, fYaw;
    private float motionLevel;            // smoothed magnitude, used for auto-hide
    private long lastSampleNs;

    private volatile int rotation;
    private float filterTimeConst = 0.1f; // seconds
    private boolean demo;
    private long demoStartMs;

    public CueEngine(Context ctx) {
        sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        linSensor = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        gravSensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY);
        accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyroSensor = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    }

    public boolean hasSensors() {
        return accelSensor != null || linSensor != null;
    }

    public void start() {
        int rate = SensorManager.SENSOR_DELAY_GAME;
        if (linSensor != null && gravSensor != null) {
            sm.registerListener(this, linSensor, rate);
            sm.registerListener(this, gravSensor, rate);
        } else if (accelSensor != null) {
            sm.registerListener(this, accelSensor, rate);
        }
        if (gyroSensor != null) sm.registerListener(this, gyroSensor, rate);
    }

    public void stop() {
        sm.unregisterListener(this);
    }

    public void setRotation(int r) { rotation = r; }

    /** smoothness 0..100 -> filter time constant 0.02 .. 0.30 s (default 30% ~ 0.1 s) */
    public void setSmoothness(int smoothness) {
        filterTimeConst = 0.02f + 0.28f * (smoothness / 100f);
    }

    public void setDemo(boolean on) {
        demo = on;
        demoStartMs = SystemClock.uptimeMillis();
    }

    public boolean isDemo() { return demo; }

    public float forward() { updateDemo(); return fForward; }
    public float right() { updateDemo(); return fRight; }
    public float yaw() { updateDemo(); return fYaw; }
    public float motionLevel() { updateDemo(); return motionLevel; }

    /** Simulated drive: accelerate, cruise, left turn, brake, right turn. */
    private void updateDemo() {
        if (!demo) return;
        float t = ((SystemClock.uptimeMillis() - demoStartMs) % 16000L) / 1000f;
        float fw = 0, rt = 0, yw = 0;
        if (t < 3) fw = 2.2f * (float) Math.sin(Math.PI * t / 3);              // speed up
        else if (t < 7) { float k = (float) Math.sin(Math.PI * (t - 3) / 4);    // left turn
            rt = -2.0f * k; yw = 0.35f * k; }
        else if (t < 10) fw = -2.6f * (float) Math.sin(Math.PI * (t - 7) / 3);  // brake
        else if (t < 14) { float k = (float) Math.sin(Math.PI * (t - 10) / 4);  // right turn
            rt = 2.0f * k; yw = -0.35f * k; }
        // small road vibration
        fw += 0.15f * (float) Math.sin(t * 23); rt += 0.12f * (float) Math.sin(t * 17);
        fForward = fw; fRight = rt; fYaw = yw;
        motionLevel = (float) Math.sqrt(fw * fw + rt * rt) + Math.abs(yw) * 3;
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        switch (e.sensor.getType()) {
            case Sensor.TYPE_LINEAR_ACCELERATION:
                System.arraycopy(e.values, 0, lin, 0, 3);
                integrate(e.timestamp);
                break;
            case Sensor.TYPE_GRAVITY:
                System.arraycopy(e.values, 0, grav, 0, 3);
                break;
            case Sensor.TYPE_ACCELEROMETER: {
                // Fallback: derive gravity with a slow low-pass filter.
                final float a = 0.9f;
                for (int i = 0; i < 3; i++) {
                    grav[i] = a * grav[i] + (1 - a) * e.values[i];
                    lin[i] = e.values[i] - grav[i];
                }
                integrate(e.timestamp);
                break;
            }
            case Sensor.TYPE_GYROSCOPE:
                System.arraycopy(e.values, 0, gyro, 0, 3);
                break;
        }
    }

    private void integrate(long ts) {
        float dt = lastSampleNs == 0 ? 0.02f : (ts - lastSampleNs) / 1e9f;
        lastSampleNs = ts;
        if (dt <= 0 || dt > 0.5f) dt = 0.02f;
        if (demo) return;
        if (!MotionMath.toVehicleFrame(lin, grav, gyroSensor != null ? gyro : null, rotation, frame)) return;
        float a = dt / (filterTimeConst + dt);
        fForward += a * (frame[0] - fForward);
        fRight += a * (frame[1] - fRight);
        fYaw += a * (frame[2] - fYaw);
        float mag = (float) Math.sqrt(fForward * fForward + fRight * fRight) + Math.abs(fYaw) * 3;
        float am = dt / (0.6f + dt);
        motionLevel += am * (mag - motionLevel);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
