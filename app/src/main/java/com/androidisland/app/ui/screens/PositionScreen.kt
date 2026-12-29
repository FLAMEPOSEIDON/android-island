package com.androidisland.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidisland.app.model.CutoutProfile
import com.androidisland.app.model.IslandSettings
import com.androidisland.app.ui.theme.IslandColors
import com.androidisland.app.util.CutoutHelper
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositionScreen(
    settings: IslandSettings,
    onUpdate: ((IslandSettings) -> IslandSettings) -> Unit,
    onReset: () -> Unit
) {
    val anchorFraction = when (settings.cutoutProfile) {
        CutoutProfile.LEFT -> 0.16f
        CutoutProfile.RIGHT -> 0.84f
        else -> 0.5f
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Cutout Calibration",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (CutoutHelper.isPixel9Family()) {
                            "Pixel 9 centered punch-hole detected"
                        } else {
                            "Adjust to wrap around any Android camera cutout"
                        },
                        color = IslandColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontSize = 12.sp)
                }
            }
        }

        // Miniature top-of-screen alignment preview
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1A2233))
                    .border(2.dp, Color(0xFF2D3748), RoundedCornerShape(24.dp))
            ) {
                // Status bar fake time & battery icons
                Text(
                    text = "9:41",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 18.dp, top = 16.dp)
                )
                Text(
                    text = "5G  100%",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 18.dp, top = 17.dp)
                )

                val align = when {
                    anchorFraction < 0.3f -> Alignment.TopStart
                    anchorFraction > 0.7f -> Alignment.TopEnd
                    else -> Alignment.TopCenter
                }
                val basePadStart = if (anchorFraction < 0.3f) 18.dp else 0.dp
                val basePadEnd = if (anchorFraction > 0.7f) 18.dp else 0.dp

                // Simulated camera lens + pill
                Box(
                    modifier = Modifier
                        .align(align)
                        .padding(top = (10f + settings.offsetYDp * 0.5f).coerceIn(2f, 44f).dp, start = basePadStart, end = basePadEnd)
                        .offset(x = (settings.offsetXDp * 0.5f).dp)
                        .width(settings.idleWidthDp.coerceIn(72f, 180f).dp)
                        .height(settings.idleHeightDp.coerceIn(24f, 44f).dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black)
                        .border(1.dp, IslandColors.BorderSubtle, RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1F2937))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), CircleShape)
                    )
                }

                Text(
                    text = "Live Preview (${settings.cutoutProfile.label})",
                    color = IslandColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }
        }

        item { SectionHeader("Camera Cutout Profile") }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CutoutProfile.entries.forEach { profile ->
                    FilterChip(
                        selected = settings.cutoutProfile == profile,
                        onClick = { onUpdate { it.copy(cutoutProfile = profile) } },
                        label = { Text(profile.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IslandColors.AccentBlue.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        item { SectionHeader("Fine Alignment") }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(IslandColors.SurfaceCard)
                    .border(1.dp, IslandColors.BorderSubtle, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSlider(
                    label = "Horizontal Offset",
                    value = settings.offsetXDp,
                    valueRange = -120f..120f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(offsetXDp = v) } }
                )
                SettingSlider(
                    label = "Vertical Offset",
                    value = settings.offsetYDp,
                    valueRange = -16f..32f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(offsetYDp = v) } }
                )
                SettingSlider(
                    label = "Idle Pill Width",
                    value = settings.idleWidthDp,
                    valueRange = 64f..180f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(idleWidthDp = v) } }
                )
                SettingSlider(
                    label = "Pill Height",
                    value = settings.idleHeightDp,
                    valueRange = 26f..46f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(idleHeightDp = v) } }
                )
                SettingSlider(
                    label = "Camera Cutout Gap",
                    value = settings.cutoutGapDp,
                    valueRange = 16f..80f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(cutoutGapDp = v) } }
                )
                SettingSlider(
                    label = "Expanded Card Width",
                    value = settings.expandedWidthDp,
                    valueRange = 280f..390f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(expandedWidthDp = v) } }
                )
                SettingSlider(
                    label = "Expanded Corner Radius",
                    value = settings.cornerRadiusDp,
                    valueRange = 20f..44f,
                    unit = "dp",
                    onChange = { v -> onUpdate { it.copy(cornerRadiusDp = v) } }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                text = "${value.roundToInt()} $unit",
                color = IslandColors.AccentCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = IslandColors.AccentBlue,
                inactiveTrackColor = Color(0x33FFFFFF)
            )
        )
    }
}
