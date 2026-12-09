package com.motioncues.app;

/**
 * Pure math, no Android dependencies, so it can be unit tested on a desktop JVM.
 *
 * Converts a device-frame acceleration into "vehicle-frame" components relative to
 * what the user sees on screen:
 *   forward = horizontal acceleration in the direction the top of the screen points
 *   right   = horizontal acceleration toward the right edge of the screen
 *   yaw     = rotation rate about the vertical axis (positive = turning left / CCW from above)
 *
 * It works whether the phone is held upright, tilted, flat on a lap, or in landscape.
 */
public final class MotionMath {

    private MotionMath() {}

    /** Screen rotation as reported by Display.getRotation(): 0, 1 (90), 2 (180), 3 (270). */
    public static float[] screenUpAxis(int rotation) {
        switch (rotation & 3) {
            case 1: return new float[]{1, 0, 0};   // device turned CCW: its right edge is now on top
            case 2: return new float[]{0, -1, 0};
            case 3: return new float[]{-1, 0, 0};  // device turned CW: its left edge is now on top
            default: return new float[]{0, 1, 0};
        }
    }

    /**
     * @param lin      linear acceleration in device coordinates (gravity removed), m/s^2
     * @param grav     gravity vector in device coordinates (points "up", as Android reports it)
     * @param gyro     angular velocity in device coordinates, rad/s (may be null)
     * @param rotation display rotation 0..3
     * @param out      out[0]=forward, out[1]=right, out[2]=yaw
     * @return false if gravity is unusable (e.g. free fall)
     */
    public static boolean toVehicleFrame(float[] lin, float[] grav, float[] gyro, int rotation, float[] out) {
        float gn = len(grav);
        if (gn < 1f) { out[0] = out[1] = out[2] = 0; return false; }
        float ux = grav[0] / gn, uy = grav[1] / gn, uz = grav[2] / gn; // unit "up"

        // Horizontal component of acceleration.
        float d = lin[0] * ux + lin[1] * uy + lin[2] * uz;
        float hx = lin[0] - d * ux, hy = lin[1] - d * uy, hz = lin[2] - d * uz;

        // Reference "forward": screen-up minus screen-normal, projected on the horizontal plane.
        // Upright phone -> forward is into the screen; flat phone -> forward is screen-top.
        float[] su = screenUpAxis(rotation);
        float fx = su[0], fy = su[1], fz = su[2] - 1f;
        float fd = fx * ux + fy * uy + fz * uz;
        fx -= fd * ux; fy -= fd * uy; fz -= fd * uz;
        float fl = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (fl < 1e-3f) {
            // Degenerate orientation: fall back to the plain screen-up axis.
            fx = su[0]; fy = su[1]; fz = su[2];
            fd = fx * ux + fy * uy + fz * uz;
            fx -= fd * ux; fy -= fd * uy; fz -= fd * uz;
            fl = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
            if (fl < 1e-3f) { out[0] = out[1] = out[2] = 0; return false; }
        }
        fx /= fl; fy /= fl; fz /= fl;

        // right = forward x up
        float rx = fy * uz - fz * uy;
        float ry = fz * ux - fx * uz;
        float rz = fx * uy - fy * ux;

        out[0] = hx * fx + hy * fy + hz * fz;
        out[1] = hx * rx + hy * ry + hz * rz;
        out[2] = gyro == null ? 0f : (gyro[0] * ux + gyro[1] * uy + gyro[2] * uz);
        return true;
    }

    /**
     * Maps vehicle-frame motion to a normalized dot offset in screen space (-1..1 each axis,
     * +x = right, +y = down). Dots move opposite to the acceleration you feel the car make,
     * mirroring how the scenery outside appears to move:
     *  - speeding up  -> dots slide down (toward you)
     *  - braking      -> dots slide up
     *  - turning left -> dots slide right
     */
    public static void toOffset(float forward, float right, float yaw, float gain,
                                boolean useGyro, boolean invert, float[] out) {
        final float accelRef = 3.0f;  // m/s^2 that produces ~full travel at 100% sensitivity
        final float yawRef = 0.6f;    // rad/s that produces ~full travel at 100% sensitivity
        float x = -right / accelRef;
        if (useGyro) x += yaw / yawRef;
        float y = forward / accelRef;
        x *= gain; y *= gain;
        if (invert) { x = -x; y = -y; }
        out[0] = softClamp(x);
        out[1] = softClamp(y);
    }

    /** Smoothly saturating clamp into (-1, 1) so big bumps never throw dots off screen. */
    public static float softClamp(float v) {
        return (float) Math.tanh(v);
    }

    static float len(float[] v) {
        return (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
    }
}
