package com.androidisland.app.service

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.androidisland.app.model.IslandAction
import com.androidisland.app.model.IslandEvent
import com.androidisland.app.state.IslandStateManager

class IslandNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaController: MediaController? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pausedMediaRemovalRunnable: Runnable? = null
    private val trackedTimers = mutableSetOf<String>()
    private val trackedCalls = mutableSetOf<String>()
    private val trackedNav = mutableSetOf<String>()
    private val trackedProgress = mutableSetOf<String>()

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateActiveMediaController(controllers)
        }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentMedia()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentMedia()
        }

        override fun onSessionDestroyed() {
            detachMediaController()
            IslandStateManager.removeEvent("active_media")
            refreshActiveMediaSessions()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        IslandStateManager.setNotificationListenerRunning(true)
        setupMediaSessionTracking()
        scanActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        IslandStateManager.setNotificationListenerRunning(false)
        teardownMediaSessionTracking()
        if (instance === this) {
            instance = null
        }
    }

    override fun onDestroy() {
        teardownMediaSessionTracking()
        IslandStateManager.setNotificationListenerRunning(false)
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        processNotification(sbn, isInitialScan = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        val key = sbn.key
        if (trackedCalls.remove(key)) {
            IslandStateManager.removeEvent("call_$key")
        }
        if (trackedTimers.remove(key)) {
            IslandStateManager.removeEvent("timer_$key")
        }
        if (trackedNav.remove(key)) {
            IslandStateManager.removeEvent("nav_$key")
        }
        if (trackedProgress.remove(key)) {
            IslandStateManager.removeEvent("prog_$key")
        }
        IslandStateManager.removeEvent("notif_$key")
    }

    private fun setupMediaSessionTracking() {
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        mediaSessionManager = manager
        val component = ComponentName(this, IslandNotificationListener::class.java)
        try {
            manager.addOnActiveSessionsChangedListener(activeSessionsListener, component)
            val controllers = manager.getActiveSessions(component)
            updateActiveMediaController(controllers)
        } catch (_: SecurityException) {
            // Permission may not yet be granted
        }
    }

    private fun teardownMediaSessionTracking() {
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        } catch (_: Exception) {
        }
        detachMediaController()
        mediaSessionManager = null
    }

    private fun refreshActiveMediaSessions() {
        val manager = mediaSessionManager ?: return
        val component = ComponentName(this, IslandNotificationListener::class.java)
        try {
            updateActiveMediaController(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
        }
    }

    private fun updateActiveMediaController(controllers: List<MediaController>?) {
        val valid = controllers.orEmpty().filter { it.packageName != packageName }
        val keepPaused = IslandStateManager.settings.value.keepMediaWhenPaused
        val chosen = valid.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: valid.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_BUFFERING
        } ?: if (keepPaused) {
            valid.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        } else {
            null
        }

        if (chosen == null) {
            cancelPausedMediaRemoval()
            detachMediaController()
            IslandStateManager.removeEvent("active_media")
            return
        }

        if (activeMediaController?.sessionToken != chosen.sessionToken) {
            detachMediaController()
            activeMediaController = chosen
            try {
                chosen.registerCallback(mediaCallback)
            } catch (_: Exception) {
            }
        }
        publishCurrentMedia()
    }

    private fun cancelPausedMediaRemoval() {
        pausedMediaRemovalRunnable?.let { mainHandler.removeCallbacks(it) }
        pausedMediaRemovalRunnable = null
    }

    private fun detachMediaController() {
        cancelPausedMediaRemoval()
        try {
            activeMediaController?.unregisterCallback(mediaCallback)
        } catch (_: Exception) {
        }
        activeMediaController = null
    }

    private fun publishCurrentMedia() {
        val controller = activeMediaController ?: return
        val metadata = controller.metadata
        val playbackState = controller.playbackState
        val stateCode = playbackState?.state ?: PlaybackState.STATE_NONE
        val keepPaused = IslandStateManager.settings.value.keepMediaWhenPaused

        if (stateCode == PlaybackState.STATE_NONE ||
            stateCode == PlaybackState.STATE_STOPPED ||
            stateCode == PlaybackState.STATE_ERROR
        ) {
            cancelPausedMediaRemoval()
            IslandStateManager.removeEvent("active_media")
            return
        }

        val isPlaying = stateCode == PlaybackState.STATE_PLAYING ||
            stateCode == PlaybackState.STATE_BUFFERING

        if (!isPlaying && !keepPaused) {
            val isViewingExpanded =
                IslandStateManager.displayState.value.mode == com.androidisland.app.model.IslandMode.EXPANDED &&
                    IslandStateManager.displayState.value.primary?.id == "active_media"
            if (isViewingExpanded) {
                cancelPausedMediaRemoval()
                val runnable = Runnable {
                    pausedMediaRemovalRunnable = null
                    IslandStateManager.removeEvent("active_media")
                }
                pausedMediaRemovalRunnable = runnable
                mainHandler.postDelayed(runnable, 2000L)
            } else {
                cancelPausedMediaRemoval()
                IslandStateManager.removeEvent("active_media")
                return
            }
        } else {
            cancelPausedMediaRemoval()
        }

        val meta = metadata ?: return
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""

        val art = (meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON))
            ?.let { scaleBitmap(it, 160) }

        val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val position = (playbackState?.position ?: 0L).coerceAtLeast(0L)
        val updatedAt = playbackState?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()
        val speed = (playbackState?.playbackSpeed ?: 1f).let { if (it <= 0f) 1f else it }

        IslandStateManager.postEvent(
            IslandEvent.Media(
                id = "active_media",
                packageName = controller.packageName,
                appLabel = getAppLabel(controller.packageName),
                title = title,
                artist = artist,
                albumArt = art,
                isPlaying = isPlaying,
                durationMs = duration,
                positionMs = position,
                positionUpdatedElapsedMs = updatedAt,
                playbackSpeed = speed,
                isDemo = false,
                contentIntent = controller.sessionActivity
            )
        )
    }

    private fun scanActiveNotifications() {
        val current = try {
            activeNotifications
        } catch (_: Exception) {
            null
        } ?: return
        for (sbn in current) {
            if (sbn.packageName != packageName) {
                processNotification(sbn, isInitialScan = true)
            }
        }
    }

    private fun processNotification(sbn: StatusBarNotification, isInitialScan: Boolean) {
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: Bundle.EMPTY
        val key = sbn.key
        val pkg = sbn.packageName

        if (!IslandStateManager.isPackageAllowed(pkg)) return

        // Skip group summary headers
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // Media session token fallback for players that don't surface in getActiveSessions
        val mediaToken = getMediaSessionToken(extras)
        if (mediaToken != null) {
            if (activeMediaController == null) {
                try {
                    val controller = MediaController(this, mediaToken)
                    val state = controller.playbackState?.state
                    val keepPaused = IslandStateManager.settings.value.keepMediaWhenPaused
                    if (state == PlaybackState.STATE_PLAYING ||
                        state == PlaybackState.STATE_BUFFERING ||
                        (keepPaused && state == PlaybackState.STATE_PAUSED)
                    ) {
                        updateActiveMediaController(listOf(controller))
                    }
                } catch (_: Exception) {
                }
            }
            return
        }

        // 1. Calls (Phone, WhatsApp, Telegram, Meet, etc.)
        if (isCallNotification(notification, extras)) {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: getAppLabel(pkg)
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: "Call"
            val isIncoming = text.contains("incoming", ignoreCase = true) ||
                notification.fullScreenIntent != null
            val avatar = extractLargeIcon(notification)
            val startElapsed = if (notification.`when` > 0L) {
                SystemClock.elapsedRealtime() + (notification.`when` - System.currentTimeMillis())
            } else {
                SystemClock.elapsedRealtime()
            }
            trackedCalls.add(key)
            IslandStateManager.postEvent(
                IslandEvent.Call(
                    id = "call_$key",
                    packageName = pkg,
                    callerName = title,
                    subtitle = text,
                    avatar = avatar,
                    isIncoming = isIncoming,
                    isOngoing = !isIncoming,
                    callStartElapsedMs = startElapsed,
                    actions = extractActions(notification),
                    contentIntent = notification.contentIntent
                )
            )
            return
        }

        // 2. Timers, Stopwatches, Alarms
        if (isTimerNotification(pkg, notification, extras)) {
            val isCountDown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
            } else {
                false
            }
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
            val label = when {
                !title.isNullOrBlank() && title.length <= 28 -> title
                !subText.isNullOrBlank() -> subText
                isCountDown -> "Timer"
                else -> "Stopwatch"
            }
            val baseElapsed = if (notification.`when` > 0L) {
                SystemClock.elapsedRealtime() + (notification.`when` - System.currentTimeMillis())
            } else {
                SystemClock.elapsedRealtime()
            }
            val paused = !text.isNullOrBlank() && text.contains("pause", ignoreCase = true)
            trackedTimers.add(key)
            IslandStateManager.postEvent(
                IslandEvent.Timer(
                    id = "timer_$key",
                    packageName = pkg,
                    label = label,
                    isCountDown = isCountDown,
                    baseElapsedMs = baseElapsed,
                    totalDurationMs = 0L,
                    isPaused = paused,
                    pausedDisplayText = if (paused && !title.isNullOrBlank()) title else null,
                    actions = extractActions(notification),
                    contentIntent = notification.contentIntent
                )
            )
            return
        }

        // 3. Navigation (Google Maps, Waze, etc.)
        if (isNavigationNotification(pkg, notification)) {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
            if (title.isBlank() && text.isBlank()) return
            trackedNav.add(key)
            IslandStateManager.postEvent(
                IslandEvent.Navigation(
                    id = "nav_$key",
                    packageName = pkg,
                    instruction = title.ifBlank { text },
                    etaText = subText.ifBlank { text },
                    distanceText = if (subText.isNotBlank()) text else "",
                    appIcon = extractAppIconBitmap(pkg),
                    contentIntent = notification.contentIntent
                )
            )
            return
        }

        // 4. Ongoing progress / downloads / live delivery tracking
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressVal = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (sbn.isOngoing && (progressMax > 0 || indeterminate)) {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: getAppLabel(pkg)
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            trackedProgress.add(key)
            IslandStateManager.postEvent(
                IslandEvent.Progress(
                    id = "prog_$key",
                    packageName = pkg,
                    title = title,
                    subtitle = text,
                    progress = progressVal,
                    maxProgress = progressMax.coerceAtLeast(1),
                    isIndeterminate = indeterminate,
                    contentIntent = notification.contentIntent
                )
            )
            return
        }

        // Skip transient notifications during initial connect scan or silent ongoing noise
        if (isInitialScan) return
        if (sbn.isOngoing) return
        if (pkg == "android" || pkg == "com.android.systemui") return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = bigText ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        IslandStateManager.postEvent(
            IslandEvent.Notification(
                id = "notif_$key",
                notificationKey = key,
                packageName = pkg,
                appLabel = getAppLabel(pkg),
                title = title.ifBlank { getAppLabel(pkg) },
                text = text,
                appIcon = extractAppIconBitmap(pkg),
                largeIcon = extractLargeIcon(notification),
                actions = extractActions(notification),
                contentIntent = notification.contentIntent
            )
        )
    }

    private fun isCallNotification(notification: Notification, extras: Bundle): Boolean {
        if (notification.category == Notification.CATEGORY_CALL) return true
        val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        return template.contains("CallStyle", ignoreCase = true)
    }

    private fun isTimerNotification(
        pkg: String,
        notification: Notification,
        extras: Bundle
    ): Boolean {
        val showChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val isClockPkg = pkg.contains("deskclock", ignoreCase = true) ||
            pkg.contains("clock", ignoreCase = true) ||
            pkg.contains("timer", ignoreCase = true)
        if (showChronometer && (isClockPkg || notification.category != Notification.CATEGORY_CALL)) {
            return isClockPkg || extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        }
        return notification.category == Notification.CATEGORY_ALARM && isClockPkg
    }

    private fun isNavigationNotification(pkg: String, notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_NAVIGATION) return true
        return pkg == "com.google.android.apps.maps" || pkg == "com.waze"
    }

    private fun getMediaSessionToken(extras: Bundle): MediaSession.Token? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractActions(notification: Notification): List<IslandAction> {
        val raw = notification.actions ?: return emptyList()
        return raw.take(3).mapNotNull { action ->
            val label = action.title?.toString()?.trim().orEmpty()
            if (label.isEmpty()) return@mapNotNull null
            val lower = label.lowercase()
            val isPositive = lower.contains("answer") || lower.contains("accept")
            val isDestructive = lower.contains("decline") ||
                lower.contains("hang") ||
                lower.contains("end") ||
                lower.contains("stop") ||
                lower.contains("delete") ||
                lower.contains("cancel")
            IslandAction(
                label = label,
                pendingIntent = action.actionIntent,
                isDestructive = isDestructive,
                isPositive = isPositive
            )
        }
    }

    private fun extractLargeIcon(notification: Notification): Bitmap? {
        return try {
            val icon: Icon? = notification.getLargeIcon()
            if (icon != null) {
                val drawable = icon.loadDrawable(this) ?: return null
                drawableToBitmap(drawable, 128)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractAppIconBitmap(pkg: String): Bitmap? {
        return try {
            val drawable = packageManager.getApplicationIcon(pkg)
            drawableToBitmap(drawable, 96)
        } catch (_: Exception) {
            null
        }
    }

    private fun getAppLabel(pkg: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun drawableToBitmap(drawable: Drawable, maxSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return scaleBitmap(drawable.bitmap, maxSize)
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSize) ?: maxSize
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSize) ?: maxSize
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun scaleBitmap(source: Bitmap, maxSize: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSize && h <= maxSize) return source
        val ratio = minOf(maxSize.toFloat() / w, maxSize.toFloat() / h)
        return Bitmap.createScaledBitmap(
            source,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    companion object {
        @Volatile
        private var instance: IslandNotificationListener? = null

        fun mediaPlayPause() {
            val controller = instance?.activeMediaController ?: return
            val state = controller.playbackState?.state
            try {
                if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
            } catch (_: Exception) {
            }
        }

        fun mediaSkipNext() {
            try {
                instance?.activeMediaController?.transportControls?.skipToNext()
            } catch (_: Exception) {
            }
        }

        fun mediaSkipPrevious() {
            try {
                instance?.activeMediaController?.transportControls?.skipToPrevious()
            } catch (_: Exception) {
            }
        }

        fun mediaSeekTo(positionMs: Long) {
            try {
                instance?.activeMediaController?.transportControls?.seekTo(positionMs)
            } catch (_: Exception) {
            }
        }

        fun sendPendingIntent(pendingIntent: PendingIntent?) {
            pendingIntent ?: return
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val options = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        )
                        .toBundle()
                    pendingIntent.send(options)
                } else {
                    pendingIntent.send()
                }
            } catch (_: Exception) {
                try {
                    pendingIntent.send()
                } catch (_: Exception) {
                }
            }
        }
    }
}
