package com.androidisland.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
            NavigationBar(
                containerColor = IslandColors.SurfaceCard,
                contentColor = Color.White
            ) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = IslandColors.AccentBlue,
                            selectedTextColor = IslandColors.AccentBlue,
                            indicatorColor = IslandColors.AccentBlue.copy(alpha = 0.16f),
                            unselectedIconColor = IslandColors.TextSecondary,
                            unselectedTextColor = IslandColors.TextSecondary
                        )
                    )
                }
            }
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

private fun readPermissions(context: android.content.Context): PermissionSnapshot {
    return PermissionSnapshot(
        accessibilityEnabled = PermissionHelper.isAccessibilityEnabled(context),
        notificationEnabled = PermissionHelper.isNotificationListenerEnabled(context),
        batteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(context),
        bluetoothGranted = PermissionHelper.hasBluetoothPermission(context),
        notificationsGranted = PermissionHelper.hasPostNotificationsPermission(context)
    )
}
