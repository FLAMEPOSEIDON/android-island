# Android Island

A Dynamic Island replica built for **Android 8.0+ (API 26–35)** with first-class tuning for the **Google Pixel 9**.

## Features

- **Morphing Dynamic Island pill** powered by Jetpack Compose spring physics (`Idle`, `Compact`, `Split / Dual`, and `Expanded` states).
- **Dual / Split Activities**: Displays a secondary circular bubble beside the main pill when two live events run simultaneously (e.g., music + timer). Tap the bubble to swap.
- **Media / Now Playing**: Album art, animated equalizer waveform, interactive seek bar with elapsed/remaining time, play/pause/previous/next controls (Spotify, YouTube Music, Apple Music, etc.).
- **Timers, Stopwatches & Alarms**: Live ticking countdown/elapsed chronometer parsed from ongoing clock notifications with quick actions (Pause/Resume/Stop).
- **Incoming & Ongoing Calls**: Caller name, avatar, live call duration, Answer / Decline / Hang-up buttons for Phone, WhatsApp, and other `CallStyle` apps.
- **System Status Alerts**:
  - Charging / battery % / fast-charging / low battery ring
  - Bluetooth device connect/disconnect + battery level when supported
  - Ringer mode (Ring / Vibrate / Silent) & Do Not Disturb changes
  - **Flashlight indicator** with one-tap **Turn Off** button
  - Unlock pulse animation (`ACTION_USER_PRESENT`)
- **Navigation & Live Progress**: Turn-by-turn directions/ETA (Google Maps, Waze, etc.) and live download/transfer progress bars.
- **Notifications**: Compact pill alerts expanding into full notification cards with action buttons, swipe to collapse/dismiss, and per-app filtering.
- **Camera & Mic Privacy Indicators**: Subtle indicators driven by `CameraManager.AvailabilityCallback` and `AudioManager.AudioRecordingCallback`.
- **Universal Cutout Calibration**: Auto-detects punch-hole cutouts via `DisplayCutout` on Android 9+ with a dedicated **Pixel 9** preset, plus Left / Right / Center / Custom profiles and live X/Y/size sliders.
- **Built-in Live Playground**: Simulate every island event type right from the Home tab.

## Building via GitHub Actions

1. Create a new GitHub repository and push this folder to `main`.
2. Open the **Actions** tab — the **Build Android Island APK** workflow runs automatically (and can also be triggered manually via `workflow_dispatch`).
3. Download **`AndroidIsland-debug-apk`** from the workflow run artifacts.
4. Transfer and install `app-debug.apk` on your Pixel 9 (or any Android 8.0+ phone).

## First-Time Setup on Pixel 9 (Android 14 / 15 / 16)

Because this APK is sideloaded, Android protects Accessibility and Notification Access with **Restricted settings**:

1. Install and open **Android Island**.
2. Tap **Enable Accessibility** (it will open Settings; if grayed out, follow step 3).
3. Open **App Info → ⋮ (top right) → Allow restricted settings** and authenticate.
4. Return to Android Island and enable:
   - **Accessibility Service** (draws the pill over the camera cutout)
   - **Notification Access** (reads media, calls, timers, navigation & notifications)
   - **Battery Optimization → Unrestricted** (keeps the island alive)
   - **Bluetooth Nearby Devices** (optional, for earbud name & battery %)
5. Open the **Position** tab and confirm **Auto-Detect** or **Pixel 9 Preset** wraps neatly around your punch-hole camera.

## Known Android Platform Limitations

- True low-power **Always-On Display (AOD)** rendering is restricted to the OS.
- Android does not expose global hooks to replace the system **Face Unlock / Fingerprint** animation or **Hotspot / AirDrop** internals.
- Camera/microphone callbacks notify availability/recording state, though Android does not allow third-party apps to read which foreground app owns the sensor.
