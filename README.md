# Motion Cues for Android

Animated dots on the edges of your screen that move with the vehicle, like Apple's
"Vehicle Motion Cues". When your eyes see the motion your inner ear feels, car sickness
while reading or watching on your phone is reduced.

## Download

Get **MotionCues.apk** from the [Releases](../../releases) page (built automatically by
GitHub Actions on every push). Android 8.0 or newer.

## How to use

1. Install the APK (allow "Install unknown apps" for your browser/file manager if asked).
2. Open **Motion Cues** and tap **Grant "Display over other apps"**, then enable it.
3. Tap **Turn on motion cues**. The dots now float over every app.
4. Optional: add the **Motion Cues** tile to Quick Settings for one-tap on/off.

## What the dots do

| Vehicle motion | Dots move |
| --- | --- |
| Speeding up | down |
| Braking | up |
| Turning left | right |
| Turning right | left |

Works with the phone upright, tilted, flat on your lap, or in landscape: the app uses the
gravity sensor to work out which way is "forward" relative to the screen.

## Customization

- **Layout**: Sides, Frame (all four edges), Grid, Corners
- **Shape**: Dot, Ring, Square
- **Color**: 9 colors, plus a contrast outline so dots show on light and dark content
- **Dot size, opacity, dots per side, columns, distance from edge**
- **Sensitivity, maximum movement, smoothness**
- **Gyroscope for turns** on/off, **invert direction**
- **Auto-hide** when the vehicle is steady, with adjustable delay
- Live preview with a **simulated demo drive**

Note: over other apps Android caps overlay opacity at 80%, otherwise taps would be blocked.

## Building

The APK is built by `.github/workflows/build-apk.yml`. To build locally you need the
Android SDK (API 34) and Gradle 8.9+: `gradle assembleRelease`.

### Optional: your own signing key

By default the CI signs with a cached debug key. For a permanent release key, add these
repository secrets: `SIGNING_KEYSTORE_BASE64` (base64 of a .jks file),
`SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

## Permissions

- *Display over other apps*: to draw the dots on top of whatever you're using
- *Foreground service / notifications*: keeps the dots running, with a "Turn off" button
- Motion sensors: accelerometer, gravity and gyroscope. No location, no internet access.
