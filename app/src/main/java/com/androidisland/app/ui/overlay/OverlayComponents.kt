package com.androidisland.app.ui.overlay

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidisland.app.model.IslandAction
import com.androidisland.app.model.IslandEvent
import com.androidisland.app.ui.theme.IslandColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnimatedWaveform(
    isPlaying: Boolean,
    color: Color = IslandColors.AccentCyan,
    barCount: Int = 4,
    barWidth: Dp = 2.5.dp,
    maxHeight: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val fractions = List(barCount) { index ->
        val duration = 380 + index * 110
        val minVal = 0.25f
        val maxVal = if (index % 2 == 0) 0.95f else 0.72f
        val anim by transition.animateFloat(
            initialValue = minVal,
            targetValue = if (isPlaying) maxVal else 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_$index"
        )
        anim
    }

    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        fractions.forEach { heightFraction ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight(heightFraction.coerceIn(0.22f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
fun CircularProgressRing(
    progress: Float,
    color: Color,
    trackColor: Color = Color(0x33FFFFFF),
    size: Dp = 22.dp,
    strokeWidth: Dp = 2.5.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = (progress.coerceIn(0f, 1f) * 360f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun LiveChronometerText(
    baseElapsedMs: Long,
    isCountDown: Boolean,
    isPaused: Boolean,
    pausedText: String? = null,
    color: Color = IslandColors.AccentOrange,
    fontSize: TextUnit = 12.sp,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(baseElapsedMs, isPaused) {
        if (!isPaused) {
            while (true) {
                nowElapsed = SystemClock.elapsedRealtime()
                delay(250L)
            }
        }
    }

    val display = if (isPaused && !pausedText.isNullOrBlank()) {
        pausedText
    } else {
        val deltaMs = if (isCountDown) {
            max(0L, baseElapsedMs - nowElapsed)
        } else {
            max(0L, nowElapsed - baseElapsedMs)
        }
        formatDuration(deltaMs)
    }

    Text(
        text = display,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = FontFamily.Monospace,
        maxLines = 1
    )
}

@Composable
fun BitmapAvatar(
    bitmap: Bitmap?,
    size: Dp,
    cornerRadius: Dp = 8.dp,
    fallback: @Composable () -> Unit
) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1F2937), Color(0xFF111827))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            fallback()
        }
    }
}

@Composable
fun EventBadgeIcon(
    event: IslandEvent,
    size: Dp = 22.dp
) {
    when (event) {
        is IslandEvent.Media -> BitmapAvatar(
            bitmap = event.albumArt,
            size = size,
            cornerRadius = 6.dp
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = IslandColors.AccentCyan,
                modifier = Modifier.size(size * 0.65f)
            )
        }
        is IslandEvent.Call -> BitmapAvatar(
            bitmap = event.avatar,
            size = size,
            cornerRadius = size / 2
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IslandColors.AccentGreen.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = IslandColors.AccentGreen,
                    modifier = Modifier.size(size * 0.62f)
                )
            }
        }
        is IslandEvent.Timer -> Icon(
            imageVector = Icons.Rounded.Timer,
            contentDescription = null,
            tint = IslandColors.AccentOrange,
            modifier = Modifier.size(size * 0.85f)
        )
        is IslandEvent.Charging -> Icon(
            imageVector = when {
                event.isLowBattery -> Icons.Rounded.BatteryAlert
                event.isCharging -> Icons.Rounded.BatteryChargingFull
                else -> Icons.Rounded.BatteryStd
            },
            contentDescription = null,
            tint = when {
                event.isLowBattery -> IslandColors.AccentRed
                event.isCharging -> IslandColors.AccentGreen
                else -> Color.White
            },
            modifier = Modifier.size(size * 0.9f)
        )
        is IslandEvent.Bluetooth -> Icon(
            imageVector = if (event.isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
            contentDescription = null,
            tint = if (event.isConnected) IslandColors.AccentBlue else IslandColors.TextSecondary,
            modifier = Modifier.size(size * 0.85f)
        )
        is IslandEvent.Ringer -> Icon(
            imageVector = when (event.ringerMode) {
                0 -> Icons.AutoMirrored.Rounded.VolumeOff
                1 -> Icons.Rounded.Vibration
                else -> Icons.AutoMirrored.Rounded.VolumeUp
            },
            contentDescription = null,
            tint = if (event.ringerMode == 0) IslandColors.AccentRed else IslandColors.AccentOrange,
            modifier = Modifier.size(size * 0.82f)
        )
        is IslandEvent.Dnd -> Icon(
            imageVector = Icons.Rounded.DoNotDisturbOn,
            contentDescription = null,
            tint = if (event.enabled) IslandColors.AccentPurple else IslandColors.TextSecondary,
            modifier = Modifier.size(size * 0.82f)
        )
        is IslandEvent.Flashlight -> Icon(
            imageVector = Icons.Rounded.FlashlightOn,
            contentDescription = null,
            tint = IslandColors.AccentYellow,
            modifier = Modifier.size(size * 0.82f)
        )
        is IslandEvent.Navigation -> BitmapAvatar(
            bitmap = event.maneuverIcon ?: event.appIcon,
            size = size,
            cornerRadius = 6.dp
        ) {
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = null,
                tint = IslandColors.AccentCyan,
                modifier = Modifier.size(size * 0.7f)
            )
        }
        is IslandEvent.Progress -> Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = null,
            tint = IslandColors.AccentBlue,
            modifier = Modifier.size(size * 0.85f)
        )
        is IslandEvent.Notification -> BitmapAvatar(
            bitmap = event.largeIcon ?: event.appIcon,
            size = size,
            cornerRadius = size / 2
        ) {
            Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = IslandColors.AccentBlue,
                modifier = Modifier.size(size * 0.7f)
            )
        }
        is IslandEvent.Privacy -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (event.cameraActive) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(IslandColors.AccentGreen)
                )
            }
            if (event.micActive) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(IslandColors.AccentOrange)
                )
            }
        }
        is IslandEvent.Unlock -> Icon(
            imageVector = Icons.Rounded.LockOpen,
            contentDescription = null,
            tint = IslandColors.AccentGreen,
            modifier = Modifier.size(size * 0.82f)
        )
    }
}

@Composable
fun IslandActionChip(
    action: IslandAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        action.isDestructive -> IslandColors.AccentRed.copy(alpha = 0.22f)
        action.isPositive -> IslandColors.AccentGreen.copy(alpha = 0.24f)
        else -> Color(0x28FFFFFF)
    }
    val textColor = when {
        action.isDestructive -> Color(0xFFFF6961)
        action.isPositive -> Color(0xFF4ADE80)
        else -> Color.White
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = action.label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun PixelWavySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    isAnimated: Boolean = true,
    interactive: Boolean = true,
    activeColor: Color = IslandColors.AccentCyan,
    inactiveColor: Color = Color(0x33FFFFFF),
    thumbColor: Color = Color.White,
    showThumb: Boolean = true,
    waveAmplitudeDp: Dp = 3.dp,
    wavelengthDp: Dp = 22.dp,
    strokeWidthDp: Dp = 3.dp,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val ampScale by animateFloatAsState(
        targetValue = if (isAnimated) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "wave_amp"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "wavy_track")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val currentSteps by rememberUpdatedState(steps)

    fun mapOffsetToValue(offsetX: Float, widthPx: Float): Float {
        val rawFrac = (offsetX / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val snappedFrac = if (currentSteps > 0) {
            val segments = currentSteps + 1
            (rawFrac * segments).roundToInt().toFloat() / segments.toFloat()
        } else {
            rawFrac
        }
        return currentRange.start + snappedFrac * (currentRange.endInclusive - currentRange.start)
    }

    val gestureModifier = if (interactive) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    currentOnChange(mapOffsetToValue(offset.x, size.width.toFloat()))
                    currentOnFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { currentOnFinished() },
                    onDragCancel = { currentOnFinished() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        currentOnChange(mapOffsetToValue(change.position.x, size.width.toFloat()))
                    }
                )
            }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .then(gestureModifier)
    ) {
        val strokePx = strokeWidthDp.toPx()
        val thumbW = 4.dp.toPx()
        val thumbH = 14.dp.toPx()
        val padX = if (showThumb) thumbW / 2f + 1.dp.toPx() else strokePx / 2f
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val centerY = size.height / 2f
        val activeEndX = padX + usableW * fraction

        // Straight subtle inactive track on the right
        if (activeEndX < size.width - padX) {
            val gap = if (showThumb) 5.dp.toPx() else 0f
            val inactiveStart = (activeEndX + gap).coerceAtMost(size.width - padX)
            drawLine(
                color = inactiveColor,
                start = Offset(inactiveStart, centerY),
                end = Offset(size.width - padX, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Animated Pixel squiggly wave active track on the left
        if (activeEndX > padX) {
            val ampPx = waveAmplitudeDp.toPx() * ampScale
            val waveLenPx = wavelengthDp.toPx().coerceAtLeast(8f)
            val stepPx = 2.dp.toPx().coerceAtLeast(2f)
            val path = Path()
            var x = padX
            var first = true
            while (x <= activeEndX) {
                val distFromEnd = (activeEndX - x).coerceAtLeast(0f)
                val edgeTaper = (distFromEnd / 10.dp.toPx()).coerceIn(0f, 1f)
                val y = centerY + sin(((x - padX) / waveLenPx) * (2f * PI).toFloat() - phase) * ampPx * edgeTaper
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += stepPx
            }
            path.lineTo(activeEndX, centerY)
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        // Iconic Pixel vertical pill thumb
        if (showThumb) {
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(activeEndX - thumbW / 2f, centerY - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
