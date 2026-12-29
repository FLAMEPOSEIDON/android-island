package com.androidisland.app.model

import android.app.PendingIntent
import android.graphics.Bitmap

enum class IslandMode {
    IDLE,
    COMPACT,
    SPLIT,
    EXPANDED
}

enum class CutoutProfile(val label: String) {
    AUTO("Auto-Detect"),
    PIXEL_9("Pixel 9 Preset"),
    CENTER("Center Hole"),
    LEFT("Left Hole"),
    RIGHT("Right Hole"),
    CUSTOM("Custom")
}

enum class AppFilterMode(val label: String) {
    BLOCKLIST("Block selected"),
    ALLOWLIST("Allow only selected")
}

data class IslandAction(
    val label: String,
    val pendingIntent: PendingIntent? = null,
    val isDestructive: Boolean = false,
    val isPositive: Boolean = false,
    val localActionId: String? = null
)

sealed class IslandEvent {
    abstract val id: String
    abstract val packageName: String?
    abstract val priority: Int
    abstract val contentIntent: PendingIntent?
    abstract val isTransient: Boolean
    abstract val autoDismissMs: Long
    abstract val timestampMs: Long

    data class Call(
        override val id: String,
        override val packageName: String?,
        val callerName: String,
        val subtitle: String = "Call",
        val avatar: Bitmap? = null,
        val isIncoming: Boolean = false,
        val isOngoing: Boolean = true,
        val callStartElapsedMs: Long = 0L,
        val actions: List<IslandAction> = emptyList(),
        override val contentIntent: PendingIntent? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val priority: Int = 100
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }

    data class Charging(
        override val id: String = "system_charging",
        val level: Int,
        val isCharging: Boolean,
        val isFastCharge: Boolean = false,
        val sourceLabel: String = "Charging",
        val isLowBattery: Boolean = false,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 90
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = true
        override val autoDismissMs: Long = 3500L
    }

    data class Bluetooth(
        override val id: String = "system_bluetooth",
        val deviceName: String,
        val batteryPercent: Int? = null,
        val isConnected: Boolean = true,
        val isAudioDevice: Boolean = true,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 88
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = true
        override val autoDismissMs: Long = 3500L
    }

    data class Ringer(
        override val id: String = "system_ringer",
        val modeLabel: String,
        val ringerMode: Int,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 86
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = true
        override val autoDismissMs: Long = 2200L
    }

    data class Dnd(
        override val id: String = "system_dnd",
        val enabled: Boolean,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 85
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = true
        override val autoDismissMs: Long = 2400L
    }

    data class Unlock(
        override val id: String = "system_unlock",
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 82
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = true
        override val autoDismissMs: Long = 1600L
    }

    data class Notification(
        override val id: String,
        val notificationKey: String,
        override val packageName: String?,
        val appLabel: String,
        val title: String,
        val text: String,
        val appIcon: Bitmap? = null,
        val largeIcon: Bitmap? = null,
        val actions: List<IslandAction> = emptyList(),
        override val contentIntent: PendingIntent? = null,
        override val autoDismissMs: Long = 4500L,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val priority: Int = 80
        override val isTransient: Boolean = true
    }

    data class Timer(
        override val id: String,
        override val packageName: String?,
        val label: String,
        val isCountDown: Boolean,
        val baseElapsedMs: Long,
        val totalDurationMs: Long = 0L,
        val isPaused: Boolean = false,
        val pausedDisplayText: String? = null,
        val actions: List<IslandAction> = emptyList(),
        override val contentIntent: PendingIntent? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val priority: Int = 72
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }

    data class Navigation(
        override val id: String,
        override val packageName: String?,
        val instruction: String,
        val etaText: String,
        val distanceText: String = "",
        val appIcon: Bitmap? = null,
        val maneuverIcon: Bitmap? = null,
        val actions: List<IslandAction> = emptyList(),
        override val contentIntent: PendingIntent? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val priority: Int = 68
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }

    data class Media(
        override val id: String = "active_media",
        override val packageName: String?,
        val appLabel: String = "Media",
        val title: String,
        val artist: String,
        val albumArt: Bitmap? = null,
        val isPlaying: Boolean,
        val durationMs: Long = 0L,
        val positionMs: Long = 0L,
        val positionUpdatedElapsedMs: Long = 0L,
        val playbackSpeed: Float = 1f,
        val isDemo: Boolean = false,
        override val contentIntent: PendingIntent? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val priority: Int = 60
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }

    data class Progress(
        override val id: String,
        override val packageName: String?,
        val title: String,
        val subtitle: String = "",
        val progress: Int,
        val maxProgress: Int,
        val isIndeterminate: Boolean = false,
        override val contentIntent: PendingIntent? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val priority: Int = 55
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }

    data class Flashlight(
        override val id: String = "system_flashlight",
        val enabled: Boolean,
        val cameraId: String? = null,
        val strengthLevel: Int = 1,
        val maxStrengthLevel: Int = 1,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 50
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }

    data class Privacy(
        override val id: String = "system_privacy",
        val cameraActive: Boolean,
        val micActive: Boolean,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val packageName: String? = null
        override val priority: Int = 40
        override val contentIntent: PendingIntent? = null
        override val isTransient: Boolean = false
        override val autoDismissMs: Long = 0L
    }
}

data class IslandDisplayState(
    val mode: IslandMode = IslandMode.IDLE,
    val primary: IslandEvent? = null,
    val secondary: IslandEvent? = null,
    val activeCount: Int = 0,
    val isLocked: Boolean = false,
    val isLandscape: Boolean = false
)

data class CutoutMetrics(
    val centerXRatio: Float = 0.5f,
    val topDp: Float = 15f,
    val heightDp: Float = 34f,
    val cutoutWidthDp: Float = 30f,
    val centerYDp: Float = 32f,
    val detected: Boolean = false,
    val sourceLabel: String = "Default Center"
)

data class IslandSettings(
    val masterEnabled: Boolean = true,
    val cutoutProfile: CutoutProfile = CutoutProfile.AUTO,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val idleWidthDp: Float = 92f,
    val idleHeightDp: Float = 34f,
    val cutoutGapDp: Float = 34f,
    val expandedWidthDp: Float = 336f,
    val cornerRadiusDp: Float = 28f,
    val showBorder: Boolean = true,
    val hideWhenIdle: Boolean = true,
    val hideInLandscape: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val enableHaptics: Boolean = true,
    val enableDualActivities: Boolean = true,
    val keepMediaWhenPaused: Boolean = false,
    val notificationDismissSeconds: Float = 4.5f,

    // Feature toggles
    val enableMedia: Boolean = true,
    val enableTimers: Boolean = true,
    val enableCalls: Boolean = true,
    val enableCharging: Boolean = true,
    val enableBluetooth: Boolean = true,
    val enableRinger: Boolean = true,
    val enableDnd: Boolean = true,
    val enableFlashlight: Boolean = true,
    val enableNavigation: Boolean = true,
    val enableProgress: Boolean = true,
    val enableNotifications: Boolean = true,
    val enablePrivacyIndicators: Boolean = false,
    val enableUnlockAnimation: Boolean = true,

    // Per-app filtering
    val appFilterMode: AppFilterMode = AppFilterMode.BLOCKLIST,
    val filteredPackages: Set<String> = emptySet()
)
