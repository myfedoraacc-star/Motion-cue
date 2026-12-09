package com.motioncues.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile: one tap to turn motion cues on or off from the notification shade. */
public class CueTileService extends TileService {

    @Override
    public void onStartListening() {
        update();
    }

    @Override
    public void onClick() {
        if (MotionCueService.isRunning()) {
            MotionCueService.stop(this);
        } else if (Settings.canDrawOverlays(this)) {
            try {
                MotionCueService.start(this);
            } catch (RuntimeException e) {
                openApp(); // background start not allowed on this device: open the app instead
            }
        } else {
            openApp();
        }
        // Service state flips asynchronously; show the expected state right away.
        Tile t = getQsTile();
        if (t != null) {
            t.setState(MotionCueService.isRunning() ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
            t.updateTile();
        }
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(MotionCueService.isRunning() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Motion Cues");
        t.updateTile();
    }

    @SuppressWarnings("deprecation")
    private void openApp() {
        Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE);
            try {
                // startActivityAndCollapse(PendingIntent), API 34; called reflectively so the
                // source also compiles against older SDKs.
                TileService.class.getMethod("startActivityAndCollapse", PendingIntent.class)
                        .invoke(this, pi);
                return;
            } catch (ReflectiveOperationException ignored) {}
        }
        startActivityAndCollapse(i);
    }
}
