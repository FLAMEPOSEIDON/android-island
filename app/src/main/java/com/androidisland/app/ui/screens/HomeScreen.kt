package com.androidisland.app.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidisland.app.model.IslandSettings
import com.androidisland.app.state.IslandStateManager
import com.androidisland.app.ui.theme.IslandColors
import com.androidisland.app.util.CutoutHelper
import com.androidisland.app.util.PermissionHelper

data class PermissionSnapshot(
    val accessibilityEnabled: Boolean,
    val notificationEnabled: Boolean,
    val batteryUnrestricted: Boolean,
    val bluetoothGranted: Boolean,
    val notificationsGranted: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    settings: IslandSettings,
    permissions: PermissionSnapshot,
    accessibilityRunning: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onRequestRuntimePermissions: () -> Unit
) {
    val context = LocalContext.current
    var showRestrictedTip by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (!permissions.accessibilityEnabled || !permissions.notificationEnabled)
        )
    }

    val allCoreReady = permissions.accessibilityEnabled && permissions.notificationEnabled

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Master switch
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            if (allCoreReady && settings.masterEnabled) {
                                listOf(Color(0xFF0E2949), Color(0xFF0A1728))
                            } else {
                                listOf(Color(0xFF1F1D2B), Color(0xFF13151C))
                            }
                        )
                    )
                    .border(1.dp, IslandColors.BorderSubtle, RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (allCoreReady && settings.masterEnabled) {
                                            IslandColors.AccentGreen.copy(alpha = 0.2f)
                                        } else {
                                            IslandColors.AccentBlue.copy(alpha = 0.2f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (allCoreReady && settings.masterEnabled) {
                                        Icons.Rounded.AutoAwesome
                                    } else {
                                        Icons.Rounded.PhoneAndroid
                                    },
                                    contentDescription = null,
                                    tint = if (allCoreReady && settings.masterEnabled) {
                                        IslandColors.AccentGreen
                                    } else {
                                        IslandColors.AccentBlue
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = when {
                                        !settings.masterEnabled -> "Island Paused"
                                        accessibilityRunning && permissions.notificationEnabled -> "Dynamic Island Active"
                                        permissions.accessibilityEnabled -> "Overlay Running"
                                        else -> "Setup Required"
                                    },
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (CutoutHelper.isPixel9Family()) {
                                        "Optimized for ${Build.MODEL}"
                                    } else {
                                        "Device: ${Build.MANUFACTURER} ${Build.MODEL}"
                                    },
                                    color = IslandColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Switch(
                            checked = settings.masterEnabled,
                            onCheckedChange = onToggleMaster,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = IslandColors.AccentGreen,
                                checkedThumbColor = Color.White
                            )
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = "Overlay",
                            active = permissions.accessibilityEnabled
                        )
                        StatusPill(
                            label = "Live Events",
                            active = permissions.notificationEnabled
                        )
                        StatusPill(
                            label = "Unrestricted",
                            active = permissions.batteryUnrestricted
                        )
                    }
                }
            }
        }

        // Sideload Restricted Settings Help (Android 13-16)
        item {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !allCoreReady) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF231C10))
                        .border(1.dp, IslandColors.AccentOrange.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clickable { showRestrictedTip = !showRestrictedTip }
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = IslandColors.AccentOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Sideloaded APK? Restricted Settings Guide",
                            color = Color(0xFFFFD18A),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AnimatedVisibility(visible = showRestrictedTip) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "On Pixel 9 (Android 14/15/16), if Accessibility or Notification Access is grayed out:\n1. Tap Open App Info below\n2. Tap ⋮ (top right) → Allow restricted settings\n3. Return here and toggle both services on.",
                                color = Color(0xFFE5E7EB),
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                            OutlinedButton(
                                onClick = { PermissionHelper.openAppInfoSettings(context) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = IslandColors.AccentOrange),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text("Open App Info", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Permissions Checklist
        item {
            SectionHeader("Setup Checklist")
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(IslandColors.SurfaceCard)
                    .border(1.dp, IslandColors.BorderSubtle, RoundedCornerShape(20.dp))
            ) {
                PermissionRow(
                    title = "Accessibility Overlay",
                    subtitle = "Draws the pill directly around the camera cutout",
                    granted = permissions.accessibilityEnabled,
                    required = true,
                    onClick = { PermissionHelper.openAccessibilitySettings(context) }
                )
                HorizontalLine()
                PermissionRow(
                    title = "Notification Access",
                    subtitle = "Reads media, timers, calls, maps & notifications",
                    granted = permissions.notificationEnabled,
                    required = true,
                    onClick = { PermissionHelper.openNotificationListenerSettings(context) }
                )
                HorizontalLine()
                PermissionRow(
                    title = "Unrestricted Battery",
                    subtitle = "Prevents Pixel from pausing the island in background",
                    granted = permissions.batteryUnrestricted,
                    required = false,
                    onClick = { PermissionHelper.openBatteryOptimizationSettings(context) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalLine()
                    PermissionRow(
                        title = "Bluetooth & Alerts",
                        subtitle = "Shows earbud name & battery % on connect",
                        granted = permissions.bluetoothGranted && permissions.notificationsGranted,
                        required = false,
                        onClick = onRequestRuntimePermissions
                    )
                }
            }
        }

        // Live Test Playground
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("Live Test Playground")
                OutlinedButton(
                    onClick = { IslandStateManager.clearDemoEvents() },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Clear", fontSize = 12.sp)
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(IslandColors.SurfaceCard)
                    .border(1.dp, IslandColors.BorderSubtle, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (permissions.accessibilityEnabled) {
                        "Tap any chip to preview on your live Dynamic Island pill (tap the pill to expand or swipe to dismiss)."
                    } else {
                        "Enable Accessibility Overlay above first so live previews appear over your camera cutout."
                    },
                    color = IslandColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DemoChip("Media", Icons.Rounded.MusicNote, IslandColors.AccentCyan) {
                        IslandStateManager.triggerDemo("media")
                    }
                    DemoChip("Timer", Icons.Rounded.Timer, IslandColors.AccentOrange) {
                        IslandStateManager.triggerDemo("timer")
                    }
                    DemoChip("Dual Split", Icons.Rounded.Layers, IslandColors.AccentPurple) {
                        IslandStateManager.triggerDemo("dual")
                    }
                    DemoChip("Call", Icons.Rounded.Call, IslandColors.AccentGreen) {
                        IslandStateManager.triggerDemo("call")
                    }
                    DemoChip("Charging", Icons.Rounded.BatteryChargingFull, IslandColors.AccentGreen) {
                        IslandStateManager.triggerDemo("charging")
                    }
                    DemoChip("Bluetooth", Icons.Rounded.Bluetooth, IslandColors.AccentBlue) {
                        IslandStateManager.triggerDemo("bluetooth")
                    }
                    DemoChip("Maps Nav", Icons.Rounded.Navigation, IslandColors.AccentCyan) {
                        IslandStateManager.triggerDemo("navigation")
                    }
                    DemoChip("Download", Icons.Rounded.Download, IslandColors.AccentBlue) {
                        IslandStateManager.triggerDemo("progress")
                    }
                    DemoChip("Notification", Icons.Rounded.Notifications, IslandColors.AccentBlue) {
                        IslandStateManager.triggerDemo("notification")
                    }
                    DemoChip("Silent Mode", Icons.AutoMirrored.Rounded.VolumeOff, IslandColors.AccentRed) {
                        IslandStateManager.triggerDemo("ringer")
                    }
                    DemoChip("Flashlight", Icons.Rounded.FlashlightOn, IslandColors.AccentYellow) {
                        IslandStateManager.triggerDemo("flashlight")
                    }
                    DemoChip("Privacy", Icons.Rounded.PrivacyTip, IslandColors.AccentGreen) {
                        IslandStateManager.triggerDemo("privacy")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatusPill(label: String, active: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (active) IslandColors.AccentGreen.copy(alpha = 0.16f)
                else Color(0x1FFFFFFF)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) IslandColors.AccentGreen else IslandColors.TextSecondary)
        )
        Text(
            text = label,
            color = if (active) IslandColors.AccentGreen else IslandColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    required: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = when {
                granted -> IslandColors.AccentGreen
                required -> IslandColors.AccentOrange
                else -> IslandColors.TextSecondary
            },
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (required && !granted) {
                    Text(
                        text = "Required",
                        color = IslandColors.AccentOrange,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = subtitle,
                color = IslandColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = IslandColors.TextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DemoChip(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        color = IslandColors.TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
fun HorizontalLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0x14FFFFFF))
    )
}
