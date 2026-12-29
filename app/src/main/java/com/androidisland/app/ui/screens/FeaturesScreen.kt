package com.androidisland.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidisland.app.model.IslandSettings
import com.androidisland.app.ui.theme.IslandColors

@Composable
fun FeaturesScreen(
    settings: IslandSettings,
    onUpdate: ((IslandSettings) -> IslandSettings) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Dynamic Island Features",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Customize which live activities and system alerts appear",
                    color = IslandColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        item { SectionHeader("Live Activities") }
        item {
            CardGroup {
                FeatureToggleRow(
                    icon = Icons.Rounded.MusicNote,
                    accent = IslandColors.AccentCyan,
                    title = "Media & Now Playing",
                    subtitle = "Album art, waveform, seek bar & playback controls",
                    checked = settings.enableMedia,
                    onCheckedChange = { c -> onUpdate { it.copy(enableMedia = c) } }
                )
                HorizontalLine()
                SimpleToggleRow(
                    title = "Keep Media While Paused",
                    subtitle = "Off = hide automatically when Spotify/music pauses",
                    checked = settings.keepMediaWhenPaused,
                    onCheckedChange = { c -> onUpdate { it.copy(keepMediaWhenPaused = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Timer,
                    accent = IslandColors.AccentOrange,
                    title = "Timers, Stopwatches & Alarms",
                    subtitle = "Live countdown clock with pause/stop actions",
                    checked = settings.enableTimers,
                    onCheckedChange = { c -> onUpdate { it.copy(enableTimers = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Call,
                    accent = IslandColors.AccentGreen,
                    title = "Incoming & Ongoing Calls",
                    subtitle = "Caller info, duration timer & answer/decline chips",
                    checked = settings.enableCalls,
                    onCheckedChange = { c -> onUpdate { it.copy(enableCalls = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Navigation,
                    accent = IslandColors.AccentCyan,
                    title = "Turn-by-Turn Navigation",
                    subtitle = "Google Maps & Waze directions and ETA",
                    checked = settings.enableNavigation,
                    onCheckedChange = { c -> onUpdate { it.copy(enableNavigation = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Download,
                    accent = IslandColors.AccentBlue,
                    title = "Downloads & Live Progress",
                    subtitle = "Ongoing downloads, uploads & tracking progress bars",
                    checked = settings.enableProgress,
                    onCheckedChange = { c -> onUpdate { it.copy(enableProgress = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Notifications,
                    accent = IslandColors.AccentBlue,
                    title = "Notifications",
                    subtitle = "Pop notifications from the island with quick actions",
                    checked = settings.enableNotifications,
                    onCheckedChange = { c -> onUpdate { it.copy(enableNotifications = c) } }
                )
            }
        }

        item { SectionHeader("System Alerts") }
        item {
            CardGroup {
                FeatureToggleRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    accent = IslandColors.AccentGreen,
                    title = "Charging & Low Battery",
                    subtitle = "Animated battery ring, source & percentage",
                    checked = settings.enableCharging,
                    onCheckedChange = { c -> onUpdate { it.copy(enableCharging = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Bluetooth,
                    accent = IslandColors.AccentBlue,
                    title = "Bluetooth Devices",
                    subtitle = "Earbuds, watches & speakers connect/battery alerts",
                    checked = settings.enableBluetooth,
                    onCheckedChange = { c -> onUpdate { it.copy(enableBluetooth = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.Vibration,
                    accent = IslandColors.AccentOrange,
                    title = "Ringer & Sound Mode",
                    subtitle = "Ring, Vibrate & Silent switches",
                    checked = settings.enableRinger,
                    onCheckedChange = { c -> onUpdate { it.copy(enableRinger = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    accent = IslandColors.AccentPurple,
                    title = "Do Not Disturb",
                    subtitle = "Alert when Focus / DND toggles",
                    checked = settings.enableDnd,
                    onCheckedChange = { c -> onUpdate { it.copy(enableDnd = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.FlashlightOn,
                    accent = IslandColors.AccentYellow,
                    title = "Flashlight Indicator",
                    subtitle = "Persistent pill with one-tap Turn Off button",
                    checked = settings.enableFlashlight,
                    onCheckedChange = { c -> onUpdate { it.copy(enableFlashlight = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.PrivacyTip,
                    accent = IslandColors.AccentGreen,
                    title = "Camera & Mic Privacy Dots",
                    subtitle = "Green/orange indicators when sensors are active",
                    checked = settings.enablePrivacyIndicators,
                    onCheckedChange = { c -> onUpdate { it.copy(enablePrivacyIndicators = c) } }
                )
                HorizontalLine()
                FeatureToggleRow(
                    icon = Icons.Rounded.LockOpen,
                    accent = IslandColors.AccentGreen,
                    title = "Unlock Animation",
                    subtitle = "Subtle pulse when unlocking your phone",
                    checked = settings.enableUnlockAnimation,
                    onCheckedChange = { c -> onUpdate { it.copy(enableUnlockAnimation = c) } }
                )
            }
        }

        item { SectionHeader("Behavior & Style") }
        item {
            CardGroup {
                FeatureToggleRow(
                    icon = Icons.Rounded.Layers,
                    accent = IslandColors.AccentPurple,
                    title = "Dual / Split Activities",
                    subtitle = "Show a second bubble when two live events run",
                    checked = settings.enableDualActivities,
                    onCheckedChange = { c -> onUpdate { it.copy(enableDualActivities = c) } }
                )
                HorizontalLine()
                SimpleToggleRow(
                    title = "Hide When Idle",
                    subtitle = "Only show the pill when an activity or alert is active",
                    checked = settings.hideWhenIdle,
                    onCheckedChange = { c -> onUpdate { it.copy(hideWhenIdle = c) } }
                )
                HorizontalLine()
                SimpleToggleRow(
                    title = "Hide in Landscape",
                    subtitle = "Keep games and full-screen videos unobstructed",
                    checked = settings.hideInLandscape,
                    onCheckedChange = { c -> onUpdate { it.copy(hideInLandscape = c) } }
                )
                HorizontalLine()
                SimpleToggleRow(
                    title = "Show on Lock Screen",
                    subtitle = "Keep live media and timers visible while locked",
                    checked = settings.showOnLockScreen,
                    onCheckedChange = { c -> onUpdate { it.copy(showOnLockScreen = c) } }
                )
                HorizontalLine()
                SimpleToggleRow(
                    title = "Subtle Capsule Border",
                    subtitle = "Crisp hairline outline for contrast on dark apps",
                    checked = settings.showBorder,
                    onCheckedChange = { c -> onUpdate { it.copy(showBorder = c) } }
                )
                HorizontalLine()
                SimpleToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Gentle tap when expanding, collapsing, or swapping",
                    checked = settings.enableHaptics,
                    onCheckedChange = { c -> onUpdate { it.copy(enableHaptics = c) } }
                )
                HorizontalLine()
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Notification Auto-Dismiss",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = String.format("%.1fs", settings.notificationDismissSeconds),
                            color = IslandColors.AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Slider(
                        value = settings.notificationDismissSeconds,
                        onValueChange = { v -> onUpdate { it.copy(notificationDismissSeconds = v) } },
                        valueRange = 2f..10f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = IslandColors.AccentBlue,
                            inactiveTrackColor = Color(0x33FFFFFF)
                        )
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun CardGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(IslandColors.SurfaceCard)
            .border(1.dp, IslandColors.BorderSubtle, RoundedCornerShape(20.dp))
    ) {
        content()
    }
}

@Composable
private fun FeatureToggleRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else IslandColors.TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = IslandColors.TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = accent.copy(alpha = 0.85f),
                checkedThumbColor = Color.White
            )
        )
    }
}

@Composable
private fun SimpleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = IslandColors.TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = IslandColors.AccentBlue,
                checkedThumbColor = Color.White
            )
        )
    }
}
