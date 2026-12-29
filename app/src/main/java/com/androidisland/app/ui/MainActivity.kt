package com.androidisland.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.androidisland.app.IslandApplication
import com.androidisland.app.state.IslandStateManager
import com.androidisland.app.ui.screens.AppsScreen
import com.androidisland.app.ui.screens.FeaturesScreen
import com.androidisland.app.ui.screens.HomeScreen
import com.androidisland.app.ui.screens.PermissionSnapshot
import com.androidisland.app.ui.screens.PositionScreen
import com.androidisland.app.ui.theme.AndroidIslandTheme
import com.androidisland.app.ui.theme.IslandColors
import com.androidisland.app.util.PermissionHelper
import kotlinx.coroutines.launch

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AndroidIslandTheme {
                AndroidIslandApp()
            }
        }
    }
}

@Composable
private fun AndroidIslandApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val repo = remember { IslandApplication.instance.settingsRepository }

    val settings by IslandStateManager.settings.collectAsState()
    val accessibilityRunning by IslandStateManager.accessibilityRunning.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var permissions by remember { mutableStateOf(readPermissions(context)) }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissions = readPermissions(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = readPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val tabs = remember {
        listOf(
            NavTab("Home", Icons.Rounded.Home),
            NavTab("Position", Icons.Rounded.Tune),
            NavTab("Features", Icons.Rounded.AutoAwesome),
            NavTab("Apps", Icons.Rounded.Apps)
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = IslandColors.Background,
        bottomBar = {
            PixelBubbleBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    settings = settings,
                    permissions = permissions,
                    accessibilityRunning = accessibilityRunning,
                    onToggleMaster = { enabled ->
                        scope.launch { repo.update { it.copy(masterEnabled = enabled) } }
                    },
                    onRequestRuntimePermissions = {
                        val toRequest = buildList {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                add(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        if (toRequest.isNotEmpty()) {
                            runtimePermLauncher.launch(toRequest.toTypedArray())
                        }
                    }
                )
                1 -> PositionScreen(
                    settings = settings,
                    onUpdate = { transform -> scope.launch { repo.update(transform) } },
                    onReset = { scope.launch { repo.resetPositionDefaults() } }
                )
                2 -> FeaturesScreen(
                    settings = settings,
                    onUpdate = { transform -> scope.launch { repo.update(transform) } }
                )
                3 -> AppsScreen(
                    settings = settings,
                    onSetFilterMode = { mode ->
                        scope.launch { repo.update { it.copy(appFilterMode = mode) } }
                    },
                    onTogglePackage = { pkg ->
                        scope.launch { repo.togglePackageFilter(pkg) }
                    }
                )
            }
        }
    }
}

@Composable
private fun PixelBubbleBar(
    tabs: List<NavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val barShape = RoundedCornerShape(50)
        Row(
            modifier = Modifier
                .height(60.dp)
                .shadow(16.dp, barShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(barShape)
                .background(Color(0xF0171B24))
                .border(1.dp, Color(0x28FFFFFF), barShape)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val bubbleBg by animateColorAsState(
                    targetValue = if (selected) {
                        IslandColors.AccentBlue.copy(alpha = 0.24f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "bubble_bg"
                )
                val bubbleBorder by animateColorAsState(
                    targetValue = if (selected) {
                        IslandColors.AccentBlue.copy(alpha = 0.42f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "bubble_border"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) Color.White else IslandColors.TextSecondary,
                    label = "bubble_tint"
                )

                val itemShape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(itemShape)
                        .background(bubbleBg)
                        .border(1.dp, bubbleBorder, itemShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(index) }
                        )
                        .padding(horizontal = if (selected) 16.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn() + expandHorizontally(
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = tab.label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun readPermissions(context: android.content.Context): PermissionSnapshot {
    return PermissionSnapshot(
        accessibilityEnabled = PermissionHelper.isAccessibilityEnabled(context),
        notificationEnabled = PermissionHelper.isNotificationListenerEnabled(context),
        batteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(context),
        bluetoothGranted = PermissionHelper.hasBluetoothPermission(context),
        notificationsGranted = PermissionHelper.hasPostNotificationsPermission(context)
    )
}
