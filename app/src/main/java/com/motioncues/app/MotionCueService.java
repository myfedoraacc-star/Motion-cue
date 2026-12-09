package com.motioncues.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.view.WindowManager;

/** Foreground service that draws the motion cue dots on top of every app. */
public class MotionCueService extends Service {

    public static final String ACTION_STOP = "com.motioncues.app.STOP";
    private static final String CHANNEL = "motion_cues";
    private static final int NOTIF_ID = 1;
    /** ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE (API 34). */
    private static final int FGS_TYPE_SPECIAL_USE = 0x40000000;
    /** Max overlay opacity that still lets touches pass through (Android 12+). */
    private static final float MAX_PASSTHROUGH_ALPHA = 0.8f;

    private static volatile boolean running;

    private WindowManager wm;
    private CueView view;

    public static boolean isRunning() { return running; }

    public static void start(Context c) {
        Intent i = new Intent(c, MotionCueService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, MotionCueService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        goForeground();
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (view == null) addOverlay();
        running = true;
        refreshTile();
        return START_STICKY;
    }

    private void goForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Motion cues",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shown while motion cues are on");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), piFlags);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, MotionCueService.class).setAction(ACTION_STOP), piFlags);

        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle("Motion cues are on")
                .setContentText("Dots move with the vehicle to ease motion sickness")
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Turn off", stop).build())
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, FGS_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    private void addOverlay() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        view = new CueView(this);
        view.setWindowAlphaCap(MAX_PASSTHROUGH_ALPHA);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.alpha = MAX_PASSTHROUGH_ALPHA;
        lp.setTitle("MotionCues");
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            wm.addView(view, lp);
        } catch (RuntimeException e) {
            view = null;
            stopSelf();
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        if (view != null && wm != null) {
            try { wm.removeView(view); } catch (RuntimeException ignored) {}
        }
        view = null;
        refreshTile();
        super.onDestroy();
    }

    private void refreshTile() {
        try {
            TileService.requestListeningState(this, new ComponentName(this, CueTileService.class));
        } catch (RuntimeException ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
