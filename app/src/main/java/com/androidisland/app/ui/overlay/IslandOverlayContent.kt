package com.androidisland.app.ui.overlay

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidisland.app.model.CutoutMetrics
import com.androidisland.app.model.IslandAction
import com.androidisland.app.model.IslandDisplayState
import com.androidisland.app.model.IslandEvent
import com.androidisland.app.model.IslandMode
import com.androidisland.app.model.IslandSettings
import com.androidisland.app.service.IslandNotificationListener
import com.androidisland.app.state.IslandStateManager
import com.androidisland.app.ui.theme.IslandColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IslandOverlayContent(
    state: IslandDisplayState,
    settings: IslandSettings,
    cutoutMetrics: CutoutMetrics,
    onPerformHaptic: () -> Unit,
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
    onSwapActivities: () -> Unit,
    onSwapAndExpand: () -> Unit,
    onTurnOffFlashlight: (String?) -> Unit,
    onSetTorchStrength: (String?, Int) -> Unit
) {
    val shouldHide = !settings.masterEnabled ||
        (state.isLandscape && settings.hideInLandscape) ||
        (state.isLocked && !settings.showOnLockScreen) ||
        (state.mode == IslandMode.IDLE && settings.hideWhenIdle)
    if (shouldHide) return

    // Guarantee equal horizontal extension on both sides of the camera hole
    val effectiveGapDp = maxOf(settings.cutoutGapDp, cutoutMetrics.cutoutWidthDp + 4f)
    val compactHeightDp = settings.idleHeightDp.coerceAtLeast(30f)
    val cutoutClearanceDp = (cutoutMetrics.heightDp + 6f).coerceIn(36f, 48f)
    val secondary = state.secondary

    val pillWidth by animateDpAsState(
        targetValue = when (state.mode) {
            IslandMode.IDLE -> settings.idleWidthDp.dp
            IslandMode.COMPACT -> when (state.primary) {
                is IslandEvent.Media -> (effectiveGapDp + 76f).dp
                is IslandEvent.Timer -> (effectiveGapDp + 102f).dp
                is IslandEvent.Call -> (effectiveGapDp + 100f).dp
                is IslandEvent.Charging -> (effectiveGapDp + 98f).dp
                is IslandEvent.Bluetooth -> (effectiveGapDp + 88f).dp
                is IslandEvent.Navigation -> (effectiveGapDp + 106f).dp
                is IslandEvent.Notification -> (effectiveGapDp + 128f).dp
                is IslandEvent.Privacy -> (effectiveGapDp + 88f).dp
                is IslandEvent.Unlock -> (effectiveGapDp + 92f).dp
                else -> (effectiveGapDp + 90f).dp
            }
            // Unified symmetric dual pill: exact same length left and right of the camera hole
            IslandMode.SPLIT -> (effectiveGapDp + 106f).dp
            IslandMode.EXPANDED -> settings.expandedWidthDp.dp
        },
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pill_width"
    )

    val pillHeight by animateDpAsState(
        targetValue = when (state.mode) {
            IslandMode.IDLE -> settings.idleHeightDp.coerceAtLeast(28f).dp
            IslandMode.COMPACT, IslandMode.SPLIT -> compactHeightDp.dp
            IslandMode.EXPANDED -> {
                val baseContent = when (state.primary) {
                    is IslandEvent.Media -> 136f
                    is IslandEvent.Call -> 98f
                    is IslandEvent.Notification -> 94f
                    is IslandEvent.Timer -> 92f
                    is IslandEvent.Navigation -> 104f
                    is IslandEvent.Progress -> 76f
                    is IslandEvent.Charging,
                    is IslandEvent.Bluetooth -> 74f
                    is IslandEvent.Flashlight -> 108f
                    else -> 62f
                }
                val switchBarExtra = if (secondary != null) 22f else 0f
                (cutoutClearanceDp + baseContent + switchBarExtra).dp
            }
        },
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pill_height"
    )

    val cornerRadius by animateDpAsState(
        targetValue = when (state.mode) {
            IslandMode.EXPANDED -> settings.cornerRadiusDp.dp
            else -> 50.dp
        },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "pill_corner"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (settings.showBorder) IslandColors.BorderSubtle else Color.Transparent

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(pillHeight)
                .then(
                    if (state.mode == IslandMode.EXPANDED) {
                        Modifier.shadow(16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(IslandColors.PureBlack)
                .border(width = 1.dp, color = borderColor, shape = shape)
                .pointerInput(state.mode) {
                    var dragAccum = 0f
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragAccum < -32f && state.mode == IslandMode.EXPANDED) {
                                onPerformHaptic()
                                onCollapse()
                            } else if (dragAccum > 32f && state.mode != IslandMode.EXPANDED && state.primary != null) {
                                onPerformHaptic()
                                onToggleExpand()
                            }
                            dragAccum = 0f
                        },
                        onVerticalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                        }
                    )
                }
                .pointerInput(state.primary?.id, state.mode) {
                    var horizAccum = 0f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (horizAccum > 56f || horizAccum < -56f) {
                                if (state.mode == IslandMode.SPLIT) {
                                    onPerformHaptic()
                                    onSwapActivities()
                                } else if (state.primary?.isTransient == true) {
                                    onPerformHaptic()
                                    onDismiss()
                                }
                            }
                            horizAccum = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            horizAccum += dragAmount
                        }
                    )
                }
                .combinedClickable(
                    onClick = {
                        if (state.primary != null) {
                            onPerformHaptic()
                            onToggleExpand()
                        }
                    },
                    onLongClick = {
                        if (state.primary != null) {
                            onPerformHaptic()
                            val intent = state.primary.contentIntent
                            if (intent != null && state.mode == IslandMode.EXPANDED) {
                                IslandNotificationListener.sendPendingIntent(intent)
                                onCollapse()
                            } else {
                                onToggleExpand()
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = Triple(state.mode, "${state.primary?.id}_${state.secondary?.id}", state.primary),
                contentKey = { (mode, ids, _) -> "${mode.name}_$ids" },
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.95f)) togetherWith
                        (fadeOut() + scaleOut(targetScale = 0.95f))
                },
                label = "island_content"
            ) { (mode, _, event) ->
                if (mode == IslandMode.IDLE || event == null) {
                    Spacer(modifier = Modifier.fillMaxSize())
                } else if (mode == IslandMode.EXPANDED) {
                    ExpandedEventContent(
                        event = event,
                        secondary = secondary,
                        cutoutClearanceDp = cutoutClearanceDp,
                        onCollapse = onCollapse,
                        onDismiss = onDismiss,
                        onSwapActivities = onSwapActivities,
                        onTurnOffFlashlight = onTurnOffFlashlight,
                        onSetTorchStrength = onSetTorchStrength,
                        onPerformHaptic = onPerformHaptic
                    )
                } else if (mode == IslandMode.SPLIT && secondary != null) {
                    SplitDualEventContent(
                        primary = event,
                        secondary = secondary,
                        cutoutGapDp = effectiveGapDp,
                        onPrimaryClick = {
                            onPerformHaptic()
                            onToggleExpand()
                        },
                        onSecondaryClick = {
                            onPerformHaptic()
                            onSwapAndExpand()
                        }
                    )
                } else {
                    CompactEventContent(
                        event = event,
                        cutoutGapDp = effectiveGapDp
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitDualEventContent(
    primary: IslandEvent,
    secondary: IslandEvent,
    cutoutGapDp: Float,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit
) {
    // Perfectly symmetric wings extending the exact same length from both sides of the camera hole
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onPrimaryClick),
            contentAlignment = Alignment.CenterStart
        ) {
            EventBadgeIcon(event = primary, size = 20.dp)
        }

        Spacer(modifier = Modifier.width(cutoutGapDp.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onSecondaryClick),
            contentAlignment = Alignment.CenterEnd
        ) {
            EventBadgeIcon(event = secondary, size = 20.dp)
        }
    }
}

@Composable
private fun CompactEventContent(
    event: IslandEvent,
    cutoutGapDp: Float
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left wing: icon/badge only so text never slides under the punch-hole camera
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            EventBadgeIcon(event = event, size = 19.dp)
        }

        // Strict protected camera-cutout gap
        Spacer(modifier = Modifier.width(cutoutGapDp.dp))

        // Right wing: concise live readout
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd
        ) {
            when (event) {
                is IslandEvent.Media -> AnimatedWaveform(
                    isPlaying = event.isPlaying,
                    color = IslandColors.AccentCyan,
                    barCount = 4,
                    barWidth = 2.dp,
                    maxHeight = 13.dp
                )
                is IslandEvent.Timer -> LiveChronometerText(
                    baseElapsedMs = event.baseElapsedMs,
                    isCountDown = event.isCountDown,
                    isPaused = event.isPaused,
                    pausedText = event.pausedDisplayText,
                    color = IslandColors.AccentOrange,
                    fontSize = 11.sp
                )
                is IslandEvent.Call -> if (event.isIncoming) {
                    Text(
                        text = "Call",
                        color = IslandColors.AccentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                } else {
                    LiveChronometerText(
                        baseElapsedMs = event.callStartElapsedMs,
                        isCountDown = false,
                        isPaused = false,
                        color = IslandColors.AccentGreen,
                        fontSize = 11.sp
                    )
                }
                is IslandEvent.Charging -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "${event.level}%",
                        color = if (event.isLowBattery) IslandColors.AccentRed else IslandColors.AccentGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    CircularProgressRing(
                        progress = event.level / 100f,
                        color = if (event.isLowBattery) IslandColors.AccentRed else IslandColors.AccentGreen,
                        size = 15.dp,
                        strokeWidth = 2.dp
                    )
                }
                is IslandEvent.Bluetooth -> Text(
                    text = event.batteryPercent?.let { "$it%" } ?: if (event.isConnected) "On" else "Off",
                    color = if (event.isConnected) IslandColors.AccentBlue else IslandColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                is IslandEvent.Ringer -> Text(
                    text = event.modeLabel,
                    color = if (event.ringerMode == 0) IslandColors.AccentRed else IslandColors.AccentOrange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                is IslandEvent.Dnd -> Text(
                    text = if (event.enabled) "DND" else "Off",
                    color = if (event.enabled) IslandColors.AccentPurple else IslandColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                is IslandEvent.Flashlight -> Text(
                    text = "ON",
                    color = IslandColors.AccentYellow,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                is IslandEvent.Navigation -> Text(
                    text = event.etaText.ifBlank { event.distanceText },
                    color = IslandColors.AccentCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                is IslandEvent.Progress -> {
                    val pct = if (event.isIndeterminate) 0.5f else (event.progress.toFloat() / event.maxProgress.coerceAtLeast(1))
                    CircularProgressRing(
                        progress = pct,
                        color = IslandColors.AccentBlue,
                        size = 16.dp,
                        strokeWidth = 2.dp
                    )
                }
                is IslandEvent.Notification -> Text(
                    text = event.title.ifBlank { event.appLabel },
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                is IslandEvent.Privacy -> Text(
                    text = when {
                        event.cameraActive && event.micActive -> "C/M"
                        event.cameraActive -> "Cam"
                        else -> "Mic"
                    },
                    color = if (event.cameraActive) IslandColors.AccentGreen else IslandColors.AccentOrange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                is IslandEvent.Unlock -> Text(
                    text = "Open",
                    color = IslandColors.AccentGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ExpandedEventContent(
    event: IslandEvent,
    secondary: IslandEvent?,
    cutoutClearanceDp: Float,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
    onSwapActivities: () -> Unit,
    onTurnOffFlashlight: (String?) -> Unit,
    onSetTorchStrength: (String?, Int) -> Unit,
    onPerformHaptic: () -> Unit
) {
    val handleAction: (IslandAction) -> Unit = { action ->
        onPerformHaptic()
        when (action.localActionId) {
            "demo_dismiss" -> IslandStateManager.removeEvent(event.id)
            "demo_timer_toggle" -> IslandStateManager.toggleDemoTimerPause()
            "demo_call_answer" -> IslandStateManager.answerDemoCall()
            else -> {
                IslandNotificationListener.sendPendingIntent(action.pendingIntent)
                onCollapse()
            }
        }
    }

    // Reserve clean black top band for the physical camera punch-hole so NOTHING is ever occluded
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = cutoutClearanceDp.dp,
                bottom = 12.dp
            ),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (secondary != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x1FFFFFFF))
                        .clickable {
                            onPerformHaptic()
                            onSwapActivities()
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    EventBadgeIcon(event = secondary, size = 12.dp)
                    Text(
                        text = shortEventLabel(secondary),
                        color = IslandColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (event) {
            is IslandEvent.Media -> ExpandedMediaCard(
                event = event,
                onPerformHaptic = onPerformHaptic,
                onOpenApp = {
                    IslandNotificationListener.sendPendingIntent(event.contentIntent)
                    onCollapse()
                }
            )
            is IslandEvent.Timer -> ExpandedTimerCard(event, handleAction)
            is IslandEvent.Call -> ExpandedCallCard(event, handleAction)
            is IslandEvent.Charging -> ExpandedChargingCard(event)
            is IslandEvent.Bluetooth -> ExpandedBluetoothCard(event)
            is IslandEvent.Ringer -> ExpandedSimpleStatusCard(
                icon = {
                    Icon(
                        imageVector = when (event.ringerMode) {
                            0 -> Icons.AutoMirrored.Rounded.VolumeOff
                            1 -> Icons.Rounded.Vibration
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = null,
                        tint = if (event.ringerMode == 0) IslandColors.AccentRed else IslandColors.AccentOrange,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = "Sound Mode",
                subtitle = event.modeLabel,
                accent = if (event.ringerMode == 0) IslandColors.AccentRed else IslandColors.AccentOrange
            )
            is IslandEvent.Dnd -> ExpandedSimpleStatusCard(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.DoNotDisturbOn,
                        contentDescription = null,
                        tint = if (event.enabled) IslandColors.AccentPurple else IslandColors.TextSecondary,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = "Do Not Disturb",
                subtitle = if (event.enabled) "Enabled" else "Turned Off",
                accent = IslandColors.AccentPurple
            )
            is IslandEvent.Flashlight -> ExpandedFlashlightCard(
                event = event,
                onPerformHaptic = onPerformHaptic,
                onTurnOff = {
                    if (event.id.startsWith("demo_")) {
                        onDismiss()
                    } else {
                        onTurnOffFlashlight(event.cameraId)
                    }
                },
                onSetStrength = { level ->
                    if (event.id.startsWith("demo_")) {
                        IslandStateManager.updateDemoFlashlightStrength(level)
                    } else {
                        onSetTorchStrength(event.cameraId, level)
                    }
                }
            )
            is IslandEvent.Navigation -> ExpandedNavigationCard(event, handleAction, onCollapse)
            is IslandEvent.Progress -> ExpandedProgressCard(event)
            is IslandEvent.Notification -> ExpandedNotificationCard(event, handleAction, onCollapse)
            is IslandEvent.Privacy -> ExpandedSimpleStatusCard(
                icon = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (event.cameraActive) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = IslandColors.AccentGreen,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        if (event.micActive) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = IslandColors.AccentOrange,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                },
                title = "Privacy Indicator",
                subtitle = when {
                    event.cameraActive && event.micActive -> "Camera & Microphone in use"
                    event.cameraActive -> "Camera in use"
                    else -> "Microphone in use"
                },
                accent = if (event.cameraActive) IslandColors.AccentGreen else IslandColors.AccentOrange
            )
            is IslandEvent.Unlock -> ExpandedSimpleStatusCard(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = IslandColors.AccentGreen,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = "Unlocked",
                subtitle = "Welcome back",
                accent = IslandColors.AccentGreen
            )
            }
        }
    }
}

@Composable
private fun ExpandedMediaCard(
    event: IslandEvent.Media,
    onPerformHaptic: () -> Unit,
    onOpenApp: () -> Unit
) {
    var currentPos by remember(event.id, event.positionMs, event.isPlaying, event.positionUpdatedElapsedMs) {
        mutableLongStateOf(event.positionMs)
    }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(event.id, event.isPlaying, event.positionMs, event.positionUpdatedElapsedMs, isDragging) {
        if (event.isPlaying && !isDragging) {
            while (true) {
                val elapsed = (SystemClock.elapsedRealtime() - event.positionUpdatedElapsedMs).coerceAtLeast(0L)
                val computed = event.positionMs + (elapsed * event.playbackSpeed).toLong()
                currentPos = if (event.durationMs > 0L) computed.coerceIn(0L, event.durationMs) else computed
                delay(500L)
            }
        }
    }

    val safeDuration = event.durationMs.coerceAtLeast(1L)
    val sliderValue = if (isDragging) dragFraction else (currentPos.toFloat() / safeDuration).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BitmapAvatar(bitmap = event.albumArt, size = 42.dp, cornerRadius = 10.dp) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = IslandColors.AccentCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.artist.ifBlank { event.appLabel },
                    color = IslandColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedWaveform(
                isPlaying = event.isPlaying,
                color = IslandColors.AccentCyan,
                barCount = 4,
                maxHeight = 16.dp
            )
        }

        Column {
            Slider(
                value = sliderValue,
                onValueChange = { value ->
                    isDragging = true
                    dragFraction = value
                },
                onValueChangeFinished = {
                    val targetMs = (dragFraction * safeDuration).toLong()
                    currentPos = targetMs
                    isDragging = false
                    if (event.isDemo) {
                        IslandStateManager.seekDemoMedia(targetMs)
                    } else {
                        IslandNotificationListener.mediaSeekTo(targetMs)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = IslandColors.AccentCyan,
                    inactiveTrackColor = Color(0x33FFFFFF)
                ),
                modifier = Modifier.height(22.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(if (isDragging) (dragFraction * safeDuration).toLong() else currentPos),
                    color = IslandColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (event.durationMs > 0L) formatDuration(event.durationMs) else "--:--",
                    color = IslandColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onPerformHaptic()
                    if (event.isDemo) {
                        IslandStateManager.seekDemoMedia(0L)
                    } else {
                        IslandNotificationListener.mediaSkipPrevious()
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF))
                    .clickable {
                        onPerformHaptic()
                        if (event.isDemo) {
                            IslandStateManager.updateDemoMediaPlaying(!event.isPlaying)
                        } else {
                            IslandNotificationListener.mediaPlayPause()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (event.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (event.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            IconButton(
                onClick = {
                    onPerformHaptic()
                    if (event.isDemo) {
                        IslandStateManager.seekDemoMedia((currentPos + 15_000L).coerceAtMost(safeDuration))
                    } else {
                        IslandNotificationListener.mediaSkipNext()
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpandedTimerCard(
    event: IslandEvent.Timer,
    onAction: (IslandAction) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(IslandColors.AccentOrange.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = IslandColors.AccentOrange,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = event.label,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (event.isCountDown) "Countdown" else "Stopwatch",
                        color = IslandColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            LiveChronometerText(
                baseElapsedMs = event.baseElapsedMs,
                isCountDown = event.isCountDown,
                isPaused = event.isPaused,
                pausedText = event.pausedDisplayText,
                color = IslandColors.AccentOrange,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (event.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                event.actions.forEach { action ->
                    IslandActionChip(
                        action = action,
                        onClick = { onAction(action) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedCallCard(
    event: IslandEvent.Call,
    onAction: (IslandAction) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                BitmapAvatar(bitmap = event.avatar, size = 46.dp, cornerRadius = 23.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(IslandColors.AccentGreen.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = IslandColors.AccentGreen,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = event.callerName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = event.subtitle,
                        color = IslandColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
            if (!event.isIncoming) {
                LiveChronometerText(
                    baseElapsedMs = event.callStartElapsedMs,
                    isCountDown = false,
                    isPaused = false,
                    color = IslandColors.AccentGreen,
                    fontSize = 15.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
        ) {
            if (event.actions.isNotEmpty()) {
                event.actions.forEach { action ->
                    IslandActionChip(
                        action = action,
                        onClick = { onAction(action) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedChargingCard(event: IslandEvent.Charging) {
    val accent = when {
        event.isLowBattery -> IslandColors.AccentRed
        event.isCharging -> IslandColors.AccentGreen
        else -> Color.White
    }
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (event.isLowBattery) Icons.Rounded.BatteryAlert else Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
            Column {
                Text(
                    text = event.sourceLabel,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (event.isFastCharge) "Adaptive fast power" else "Battery status",
                    color = IslandColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
        Box(contentAlignment = Alignment.Center) {
            CircularProgressRing(
                progress = event.level / 100f,
                color = accent,
                size = 54.dp,
                strokeWidth = 4.5.dp
            )
            Text(
                text = "${event.level}%",
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ExpandedBluetoothCard(event: IslandEvent.Bluetooth) {
    val accent = if (event.isConnected) IslandColors.AccentBlue else IslandColors.TextSecondary
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BluetoothConnected,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column {
                Text(
                    text = event.deviceName,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (event.isConnected) "Connected" else "Disconnected",
                    color = accent,
                    fontSize = 12.sp
                )
            }
        }
        event.batteryPercent?.let { pct ->
            Box(contentAlignment = Alignment.Center) {
                CircularProgressRing(
                    progress = pct / 100f,
                    color = if (pct <= 20) IslandColors.AccentRed else IslandColors.AccentGreen,
                    size = 48.dp,
                    strokeWidth = 4.dp
                )
                Text(
                    text = "$pct%",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ExpandedFlashlightCard(
    event: IslandEvent.Flashlight,
    onPerformHaptic: () -> Unit,
    onTurnOff: () -> Unit,
    onSetStrength: (Int) -> Unit
) {
    val maxLevel = event.maxStrengthLevel.coerceAtLeast(1)
    val supportsBrightness = maxLevel > 1
    var sliderLevel by remember(event.strengthLevel, maxLevel) {
        mutableFloatStateOf(event.strengthLevel.coerceIn(1, maxLevel).toFloat())
    }
    val pct = ((sliderLevel / maxLevel.toFloat()) * 100f).toInt().coerceIn(0, 100)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(IslandColors.AccentYellow.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlashlightOn,
                        contentDescription = null,
                        tint = IslandColors.AccentYellow,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Flashlight",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (supportsBrightness) "Brightness $pct%" else "Torch is on",
                        color = IslandColors.AccentYellow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(IslandColors.AccentYellow.copy(alpha = 0.22f))
                    .clickable {
                        onPerformHaptic()
                        onTurnOff()
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlashlightOff,
                        contentDescription = null,
                        tint = IslandColors.AccentYellow,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Off",
                        color = IslandColors.AccentYellow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (supportsBrightness) {
            Slider(
                value = sliderLevel,
                onValueChange = { value ->
                    val rounded = value.toInt().coerceIn(1, maxLevel)
                    if (rounded != sliderLevel.toInt()) {
                        onPerformHaptic()
                        onSetStrength(rounded)
                    }
                    sliderLevel = value
                },
                onValueChangeFinished = {
                    val target = kotlin.math.round(sliderLevel).toInt().coerceIn(1, maxLevel)
                    sliderLevel = target.toFloat()
                    onSetStrength(target)
                },
                valueRange = 1f..maxLevel.toFloat(),
                steps = (maxLevel - 2).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = IslandColors.AccentYellow,
                    inactiveTrackColor = Color(0x33FFFFFF)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
        } else {
            Text(
                text = "Variable torch brightness isn't supported on this device",
                color = IslandColors.TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun ExpandedNavigationCard(
    event: IslandEvent.Navigation,
    onAction: (IslandAction) -> Unit,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    IslandNotificationListener.sendPendingIntent(event.contentIntent)
                    onCollapse()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BitmapAvatar(
                bitmap = event.maneuverIcon ?: event.appIcon,
                size = 44.dp,
                cornerRadius = 12.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(IslandColors.AccentCyan.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        tint = IslandColors.AccentCyan,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.instruction,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.distanceText.isNotBlank()) {
                    Text(
                        text = event.distanceText,
                        color = IslandColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (event.etaText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(IslandColors.AccentCyan.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = event.etaText,
                        color = IslandColors.AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        if (event.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                event.actions.take(2).forEach { action ->
                    IslandActionChip(
                        action = action,
                        onClick = { onAction(action) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedProgressCard(event: IslandEvent.Progress) {
    val fraction = (event.progress.toFloat() / event.maxProgress.coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.subtitle.isNotBlank()) {
                    Text(
                        text = event.subtitle,
                        color = IslandColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!event.isIndeterminate) {
                Text(
                    text = "${(fraction * 100).toInt()}%",
                    color = IslandColors.AccentBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (event.isIndeterminate) {
            LinearProgressIndicator(
                color = IslandColors.AccentBlue,
                trackColor = Color(0x33FFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        } else {
            LinearProgressIndicator(
                progress = { fraction },
                color = IslandColors.AccentBlue,
                trackColor = Color(0x33FFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun ExpandedNotificationCard(
    event: IslandEvent.Notification,
    onAction: (IslandAction) -> Unit,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    IslandNotificationListener.sendPendingIntent(event.contentIntent)
                    onCollapse()
                },
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EventBadgeIcon(event = event, size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = event.appLabel,
                        color = IslandColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                if (event.text.isNotBlank()) {
                    Text(
                        text = event.text,
                        color = Color(0xFFD1D5DB),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Collapse",
                tint = IslandColors.TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onCollapse)
            )
        }

        if (event.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                event.actions.take(2).forEach { action ->
                    IslandActionChip(
                        action = action,
                        onClick = { onAction(action) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedSimpleStatusCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Column {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun shortEventLabel(event: IslandEvent): String = when (event) {
    is IslandEvent.Media -> event.appLabel.ifBlank { "Music" }.take(12)
    is IslandEvent.Timer -> event.label.take(12)
    is IslandEvent.Call -> event.callerName.take(12)
    is IslandEvent.Charging -> "${event.level}%"
    is IslandEvent.Bluetooth -> event.deviceName.take(12)
    is IslandEvent.Ringer -> event.modeLabel
    is IslandEvent.Dnd -> if (event.enabled) "DND" else "Off"
    is IslandEvent.Flashlight -> "Torch"
    is IslandEvent.Navigation -> event.etaText.ifBlank { "Maps" }.take(10)
    is IslandEvent.Progress -> event.title.take(12)
    is IslandEvent.Notification -> event.appLabel.take(12)
    is IslandEvent.Privacy -> "Privacy"
    is IslandEvent.Unlock -> "Unlocked"
}
