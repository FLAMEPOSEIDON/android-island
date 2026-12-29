package com.androidisland.app.state

import android.content.Context
import android.os.SystemClock
import com.androidisland.app.data.SettingsRepository
import com.androidisland.app.model.AppFilterMode
import com.androidisland.app.model.IslandAction
import com.androidisland.app.model.IslandDisplayState
import com.androidisland.app.model.IslandEvent
import com.androidisland.app.model.IslandMode
import com.androidisland.app.model.IslandSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object IslandStateManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _settings = MutableStateFlow(IslandSettings())
    val settings: StateFlow<IslandSettings> = _settings.asStateFlow()

    private val _displayState = MutableStateFlow(IslandDisplayState())
    val displayState: StateFlow<IslandDisplayState> = _displayState.asStateFlow()

    private val _accessibilityRunning = MutableStateFlow(false)
    val accessibilityRunning: StateFlow<Boolean> = _accessibilityRunning.asStateFlow()

    private val _notificationListenerRunning = MutableStateFlow(false)
    val notificationListenerRunning: StateFlow<Boolean> = _notificationListenerRunning.asStateFlow()

    private val activeEvents = LinkedHashMap<String, IslandEvent>()
    private val autoDismissJobs = HashMap<String, Job>()

    private var userExpanded: Boolean = false
    private var preferredPrimaryId: String? = null
    private var isLocked: Boolean = false
    private var isLandscape: Boolean = false

    private var initialized = false
    private var settingsJob: Job? = null
    private var autoCollapseJob: Job? = null

    fun init(context: Context, repository: SettingsRepository) {
        if (initialized) return
        initialized = true
        scope.launch {
            repository.migrateSleekDefaultsIfNeeded()
        }
        settingsJob = scope.launch {
            repository.settingsFlow.collect { latest ->
                _settings.value = latest
                pruneDisabledEvents(latest)
                recomputeState()
            }
        }
    }

    fun setAccessibilityRunning(running: Boolean) {
        _accessibilityRunning.value = running
    }

    fun setNotificationListenerRunning(running: Boolean) {
        _notificationListenerRunning.value = running
    }

    fun setDeviceState(locked: Boolean = isLocked, landscape: Boolean = isLandscape) {
        if (isLocked == locked && isLandscape == landscape) return
        isLocked = locked
        isLandscape = landscape
        if (locked || landscape) {
            userExpanded = false
        }
        recomputeState()
    }

    fun isPackageAllowed(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return true
        val current = _settings.value
        return when (current.appFilterMode) {
            AppFilterMode.BLOCKLIST -> packageName !in current.filteredPackages
            AppFilterMode.ALLOWLIST -> current.filteredPackages.isEmpty() || packageName in current.filteredPackages
        }
    }

    fun postEvent(event: IslandEvent) {
        scope.launch {
            val currentSettings = _settings.value
            if (!isEventTypeEnabled(event, currentSettings)) return@launch
            if (!event.id.startsWith("demo_") && !isPackageAllowed(event.packageName)) return@launch

            activeEvents[event.id] = event

            autoDismissJobs.remove(event.id)?.cancel()
            val dismissMs = if (event is IslandEvent.Notification) {
                (currentSettings.notificationDismissSeconds * 1000L).toLong().coerceAtLeast(2000L)
            } else {
                event.autoDismissMs
            }

            if (event.isTransient && dismissMs > 0L) {
                autoDismissJobs[event.id] = scope.launch {
                    delay(dismissMs)
                    if (!userExpanded || _displayState.value.primary?.id != event.id) {
                        activeEvents.remove(event.id)
                        autoDismissJobs.remove(event.id)
                        if (preferredPrimaryId == event.id) preferredPrimaryId = null
                        recomputeState()
                    } else {
                        // Give user a little extra time while reading expanded alert
                        delay(4000L)
                        activeEvents.remove(event.id)
                        autoDismissJobs.remove(event.id)
                        if (preferredPrimaryId == event.id) preferredPrimaryId = null
                        userExpanded = false
                        recomputeState()
                    }
                }
            }

            recomputeState()
        }
    }

    fun removeEvent(id: String) {
        scope.launch {
            autoDismissJobs.remove(id)?.cancel()
            val removed = activeEvents.remove(id)
            if (preferredPrimaryId == id) preferredPrimaryId = null
            if (removed != null && _displayState.value.primary?.id == id && activeEvents.isEmpty()) {
                userExpanded = false
            }
            recomputeState()
        }
    }

    fun removeEventsByPrefix(prefix: String) {
        scope.launch {
            val keys = activeEvents.keys.filter { it.startsWith(prefix) }
            if (keys.isEmpty()) return@launch
            keys.forEach { key ->
                autoDismissJobs.remove(key)?.cancel()
                activeEvents.remove(key)
                if (preferredPrimaryId == key) preferredPrimaryId = null
            }
            if (activeEvents.isEmpty()) {
                userExpanded = false
            }
            recomputeState()
        }
    }

    fun clearDemoEvents() {
        removeEventsByPrefix("demo_")
    }

    fun expand() {
        scope.launch {
            if (_displayState.value.primary == null) return@launch
            userExpanded = true
            scheduleAutoCollapse()
            recomputeState()
        }
    }

    fun collapse() {
        scope.launch {
            autoCollapseJob?.cancel()
            userExpanded = false
            recomputeState()
        }
    }

    fun toggleExpand() {
        if (_displayState.value.mode == IslandMode.EXPANDED) {
            collapse()
        } else {
            expand()
        }
    }

    fun dismissCurrent() {
        scope.launch {
            val current = _displayState.value.primary ?: return@launch
            autoDismissJobs.remove(current.id)?.cancel()
            activeEvents.remove(current.id)
            if (preferredPrimaryId == current.id) preferredPrimaryId = null
            userExpanded = false
            recomputeState()
        }
    }

    fun swapPrimarySecondary() {
        scope.launch {
            val secondary = _displayState.value.secondary ?: return@launch
            preferredPrimaryId = secondary.id
            userExpanded = false
            recomputeState()
        }
    }

    fun swapAndExpandSecondary() {
        scope.launch {
            val secondary = _displayState.value.secondary ?: run {
                expand()
                return@launch
            }
            preferredPrimaryId = secondary.id
            userExpanded = true
            scheduleAutoCollapse()
            recomputeState()
        }
    }

    fun updateDemoFlashlightStrength(level: Int) {
        scope.launch {
            val existing = activeEvents["demo_flashlight"] as? IslandEvent.Flashlight ?: return@launch
            val clamped = level.coerceIn(1, existing.maxStrengthLevel.coerceAtLeast(1))
            activeEvents["demo_flashlight"] = existing.copy(strengthLevel = clamped)
            recomputeState()
        }
    }

    fun updateDemoMediaPlaying(isPlaying: Boolean) {
        scope.launch {
            val existing = activeEvents["demo_media"] as? IslandEvent.Media ?: return@launch
            val now = SystemClock.elapsedRealtime()
            val computedPos = if (existing.isPlaying && existing.positionUpdatedElapsedMs > 0L) {
                (existing.positionMs + ((now - existing.positionUpdatedElapsedMs) * existing.playbackSpeed).toLong())
                    .coerceIn(0L, existing.durationMs.coerceAtLeast(1L))
            } else {
                existing.positionMs
            }
            activeEvents["demo_media"] = existing.copy(
                isPlaying = isPlaying,
                positionMs = computedPos,
                positionUpdatedElapsedMs = now
            )
            recomputeState()
        }
    }

    fun seekDemoMedia(positionMs: Long) {
        scope.launch {
            val existing = activeEvents["demo_media"] as? IslandEvent.Media ?: return@launch
            activeEvents["demo_media"] = existing.copy(
                positionMs = positionMs.coerceIn(0L, existing.durationMs.coerceAtLeast(1L)),
                positionUpdatedElapsedMs = SystemClock.elapsedRealtime()
            )
            recomputeState()
        }
    }

    fun toggleDemoTimerPause() {
        scope.launch {
            val existing = activeEvents["demo_timer"] as? IslandEvent.Timer ?: return@launch
            val now = SystemClock.elapsedRealtime()
            if (existing.isPaused) {
                activeEvents["demo_timer"] = existing.copy(
                    isPaused = false,
                    baseElapsedMs = now + (4L * 60L + 12L) * 1000L,
                    pausedDisplayText = null
                )
            } else {
                val remaining = (existing.baseElapsedMs - now).coerceAtLeast(0L)
                val totalSec = remaining / 1000L
                val min = totalSec / 60L
                val sec = totalSec % 60L
                activeEvents["demo_timer"] = existing.copy(
                    isPaused = true,
                    pausedDisplayText = String.format("%d:%02d", min, sec)
                )
            }
            recomputeState()
        }
    }

    fun triggerDemo(type: String) {
        val nowElapsed = SystemClock.elapsedRealtime()
        when (type) {
            "media" -> postEvent(
                IslandEvent.Media(
                    id = "demo_media",
                    packageName = "com.spotify.music",
                    appLabel = "Spotify",
                    title = "Midnight City",
                    artist = "M83",
                    isPlaying = true,
                    durationMs = 243_000L,
                    positionMs = 74_000L,
                    positionUpdatedElapsedMs = nowElapsed,
                    isDemo = true
                )
            )
            "timer" -> postEvent(
                IslandEvent.Timer(
                    id = "demo_timer",
                    packageName = "com.google.android.deskclock",
                    label = "Coffee Timer",
                    isCountDown = true,
                    baseElapsedMs = nowElapsed + 300_000L,
                    totalDurationMs = 300_000L,
                    actions = listOf(
                        IslandAction(label = "Pause", localActionId = "demo_timer_toggle"),
                        IslandAction(label = "Stop", isDestructive = true, localActionId = "demo_dismiss")
                    )
                )
            )
            "call" -> postEvent(
                IslandEvent.Call(
                    id = "demo_call",
                    packageName = "com.google.android.dialer",
                    callerName = "Alex Rivera",
                    subtitle = "Mobile • Pixel Call",
                    isIncoming = true,
                    isOngoing = false,
                    callStartElapsedMs = nowElapsed,
                    actions = listOf(
                        IslandAction(label = "Decline", isDestructive = true, localActionId = "demo_dismiss"),
                        IslandAction(label = "Answer", isPositive = true, localActionId = "demo_call_answer")
                    )
                )
            )
            "charging" -> postEvent(
                IslandEvent.Charging(
                    id = "demo_charging",
                    level = 84,
                    isCharging = true,
                    isFastCharge = true,
                    sourceLabel = "Fast Charging"
                )
            )
            "bluetooth" -> postEvent(
                IslandEvent.Bluetooth(
                    id = "demo_bluetooth",
                    deviceName = "Pixel Buds Pro 2",
                    batteryPercent = 92,
                    isConnected = true
                )
            )
            "navigation" -> postEvent(
                IslandEvent.Navigation(
                    id = "demo_nav",
                    packageName = "com.google.android.apps.maps",
                    instruction = "Turn right onto Market St",
                    etaText = "12 min",
                    distanceText = "350 m • 11:45 AM",
                    actions = listOf(
                        IslandAction(label = "Exit", isDestructive = true, localActionId = "demo_dismiss")
                    )
                )
            )
            "notification" -> postEvent(
                IslandEvent.Notification(
                    id = "demo_notif",
                    notificationKey = "demo_notif",
                    packageName = "com.google.android.apps.messaging",
                    appLabel = "Messages",
                    title = "Maya",
                    text = "Hey! Are we still meeting at 7 tonight?",
                    actions = listOf(
                        IslandAction(label = "Mark Read", localActionId = "demo_dismiss"),
                        IslandAction(label = "Dismiss", localActionId = "demo_dismiss")
                    ),
                    autoDismissMs = 5500L
                )
            )
            "progress" -> postEvent(
                IslandEvent.Progress(
                    id = "demo_progress",
                    packageName = "com.android.vending",
                    title = "Downloading update",
                    subtitle = "Android Island v1.1",
                    progress = 68,
                    maxProgress = 100
                )
            )
            "ringer" -> postEvent(
                IslandEvent.Ringer(
                    id = "demo_ringer",
                    modeLabel = "Silent",
                    ringerMode = 0
                )
            )
            "flashlight" -> postEvent(
                IslandEvent.Flashlight(
                    id = "demo_flashlight",
                    enabled = true,
                    cameraId = null,
                    strengthLevel = 3,
                    maxStrengthLevel = 5
                )
            )
            "privacy" -> postEvent(
                IslandEvent.Privacy(
                    id = "demo_privacy",
                    cameraActive = true,
                    micActive = true
                )
            )
            "dual" -> {
                triggerDemo("media")
                triggerDemo("timer")
            }
        }
    }

    fun answerDemoCall() {
        scope.launch {
            val existing = activeEvents["demo_call"] as? IslandEvent.Call ?: return@launch
            activeEvents["demo_call"] = existing.copy(
                isIncoming = false,
                isOngoing = true,
                subtitle = "Ongoing call",
                callStartElapsedMs = SystemClock.elapsedRealtime(),
                actions = listOf(
                    IslandAction(label = "End Call", isDestructive = true, localActionId = "demo_dismiss")
                )
            )
            recomputeState()
        }
    }

    private fun scheduleAutoCollapse() {
        autoCollapseJob?.cancel()
        autoCollapseJob = scope.launch {
            delay(15_000L)
            if (userExpanded) {
                userExpanded = false
                recomputeState()
            }
        }
    }

    private fun isEventTypeEnabled(event: IslandEvent, s: IslandSettings): Boolean {
        return when (event) {
            is IslandEvent.Call -> s.enableCalls
            is IslandEvent.Media -> s.enableMedia
            is IslandEvent.Timer -> s.enableTimers
            is IslandEvent.Charging -> s.enableCharging
            is IslandEvent.Bluetooth -> s.enableBluetooth
            is IslandEvent.Ringer -> s.enableRinger
            is IslandEvent.Dnd -> s.enableDnd
            is IslandEvent.Flashlight -> s.enableFlashlight
            is IslandEvent.Navigation -> s.enableNavigation
            is IslandEvent.Progress -> s.enableProgress
            is IslandEvent.Notification -> s.enableNotifications
            is IslandEvent.Privacy -> s.enablePrivacyIndicators
            is IslandEvent.Unlock -> s.enableUnlockAnimation
        }
    }

    private fun pruneDisabledEvents(s: IslandSettings) {
        val toRemove = activeEvents.values
            .filter { event ->
                !isEventTypeEnabled(event, s) ||
                    (event is IslandEvent.Media && !event.isDemo && !event.isPlaying && !s.keepMediaWhenPaused)
            }
            .map { it.id }
        toRemove.forEach { id ->
            autoDismissJobs.remove(id)?.cancel()
            activeEvents.remove(id)
            if (preferredPrimaryId == id) preferredPrimaryId = null
        }
    }

    private fun recomputeState() {
        val currentSettings = _settings.value
        val sorted = activeEvents.values.sortedWith(
            compareByDescending<IslandEvent> { it.priority }
                .thenByDescending { it.timestampMs }
        )

        val preferred = preferredPrimaryId?.let { id ->
            sorted.firstOrNull { it.id == id }
        }
        val top = sorted.firstOrNull()
        val primary: IslandEvent? = when {
            preferred != null && !(preferred is IslandEvent.Privacy && top != null && top !is IslandEvent.Privacy) -> preferred
            else -> top
        }
        if (preferred is IslandEvent.Privacy && top != null && top !is IslandEvent.Privacy) {
            preferredPrimaryId = null
        }

        if (primary == null) {
            preferredPrimaryId = null
            userExpanded = false
        }

        val secondary: IslandEvent? = if (currentSettings.enableDualActivities && primary != null) {
            sorted.firstOrNull {
                it.id != primary.id && !it.isTransient
            } ?: sorted.firstOrNull { it.id != primary.id }
        } else {
            null
        }

        val mode = when {
            primary == null -> IslandMode.IDLE
            userExpanded -> IslandMode.EXPANDED
            secondary != null && !primary.isTransient -> IslandMode.SPLIT
            else -> IslandMode.COMPACT
        }

        _displayState.value = IslandDisplayState(
            mode = mode,
            primary = primary,
            secondary = secondary,
            activeCount = sorted.size,
            isLocked = isLocked,
            isLandscape = isLandscape
        )
    }
}
