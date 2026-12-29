package com.androidisland.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.androidisland.app.model.AppFilterMode
import com.androidisland.app.model.CutoutProfile
import com.androidisland.app.model.IslandSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.islandDataStore: DataStore<Preferences> by preferencesDataStore(name = "island_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val CUTOUT_PROFILE = stringPreferencesKey("cutout_profile")
        val OFFSET_X_DP = floatPreferencesKey("offset_x_dp")
        val OFFSET_Y_DP = floatPreferencesKey("offset_y_dp")
        val IDLE_WIDTH_DP = floatPreferencesKey("idle_width_dp")
        val IDLE_HEIGHT_DP = floatPreferencesKey("idle_height_dp")
        val CUTOUT_GAP_DP = floatPreferencesKey("cutout_gap_dp")
        val EXPANDED_WIDTH_DP = floatPreferencesKey("expanded_width_dp")
        val CORNER_RADIUS_DP = floatPreferencesKey("corner_radius_dp")
        val SHOW_BORDER = booleanPreferencesKey("show_border")
        val HIDE_WHEN_IDLE = booleanPreferencesKey("hide_when_idle")
        val HIDE_IN_LANDSCAPE = booleanPreferencesKey("hide_in_landscape")
        val SHOW_ON_LOCK_SCREEN = booleanPreferencesKey("show_on_lock_screen")
        val ENABLE_HAPTICS = booleanPreferencesKey("enable_haptics")
        val ENABLE_DUAL_ACTIVITIES = booleanPreferencesKey("enable_dual_activities")
        val KEEP_MEDIA_WHEN_PAUSED = booleanPreferencesKey("keep_media_when_paused")
        val NOTIFICATION_DISMISS_SEC = floatPreferencesKey("notification_dismiss_sec")
        val LAYOUT_V3_APPLIED = booleanPreferencesKey("layout_v3_applied")

        val ENABLE_MEDIA = booleanPreferencesKey("enable_media")
        val ENABLE_TIMERS = booleanPreferencesKey("enable_timers")
        val ENABLE_CALLS = booleanPreferencesKey("enable_calls")
        val ENABLE_CHARGING = booleanPreferencesKey("enable_charging")
        val ENABLE_BLUETOOTH = booleanPreferencesKey("enable_bluetooth")
        val ENABLE_RINGER = booleanPreferencesKey("enable_ringer")
        val ENABLE_DND = booleanPreferencesKey("enable_dnd")
        val ENABLE_FLASHLIGHT = booleanPreferencesKey("enable_flashlight")
        val ENABLE_NAVIGATION = booleanPreferencesKey("enable_navigation")
        val ENABLE_PROGRESS = booleanPreferencesKey("enable_progress")
        val ENABLE_NOTIFICATIONS = booleanPreferencesKey("enable_notifications")
        val ENABLE_PRIVACY = booleanPreferencesKey("enable_privacy")
        val ENABLE_UNLOCK = booleanPreferencesKey("enable_unlock")

        val APP_FILTER_MODE = stringPreferencesKey("app_filter_mode")
        val FILTERED_PACKAGES = stringSetPreferencesKey("filtered_packages")
    }

    val settingsFlow: Flow<IslandSettings> = context.islandDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val profile = prefs[Keys.CUTOUT_PROFILE]?.let { name ->
                CutoutProfile.entries.firstOrNull { it.name == name }
            } ?: CutoutProfile.AUTO

            val filterMode = prefs[Keys.APP_FILTER_MODE]?.let { name ->
                AppFilterMode.entries.firstOrNull { it.name == name }
            } ?: AppFilterMode.BLOCKLIST

            IslandSettings(
                masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
                cutoutProfile = profile,
                offsetXDp = prefs[Keys.OFFSET_X_DP] ?: 0f,
                offsetYDp = prefs[Keys.OFFSET_Y_DP] ?: 0f,
                idleWidthDp = prefs[Keys.IDLE_WIDTH_DP] ?: 92f,
                idleHeightDp = prefs[Keys.IDLE_HEIGHT_DP] ?: 34f,
                cutoutGapDp = prefs[Keys.CUTOUT_GAP_DP] ?: 34f,
                expandedWidthDp = prefs[Keys.EXPANDED_WIDTH_DP] ?: 336f,
                cornerRadiusDp = prefs[Keys.CORNER_RADIUS_DP] ?: 28f,
                showBorder = prefs[Keys.SHOW_BORDER] ?: true,
                hideWhenIdle = prefs[Keys.HIDE_WHEN_IDLE] ?: true,
                hideInLandscape = prefs[Keys.HIDE_IN_LANDSCAPE] ?: true,
                showOnLockScreen = prefs[Keys.SHOW_ON_LOCK_SCREEN] ?: true,
                enableHaptics = prefs[Keys.ENABLE_HAPTICS] ?: true,
                enableDualActivities = prefs[Keys.ENABLE_DUAL_ACTIVITIES] ?: true,
                keepMediaWhenPaused = prefs[Keys.KEEP_MEDIA_WHEN_PAUSED] ?: false,
                notificationDismissSeconds = prefs[Keys.NOTIFICATION_DISMISS_SEC] ?: 4.5f,

                enableMedia = prefs[Keys.ENABLE_MEDIA] ?: true,
                enableTimers = prefs[Keys.ENABLE_TIMERS] ?: true,
                enableCalls = prefs[Keys.ENABLE_CALLS] ?: true,
                enableCharging = prefs[Keys.ENABLE_CHARGING] ?: true,
                enableBluetooth = prefs[Keys.ENABLE_BLUETOOTH] ?: true,
                enableRinger = prefs[Keys.ENABLE_RINGER] ?: true,
                enableDnd = prefs[Keys.ENABLE_DND] ?: true,
                enableFlashlight = prefs[Keys.ENABLE_FLASHLIGHT] ?: true,
                enableNavigation = prefs[Keys.ENABLE_NAVIGATION] ?: true,
                enableProgress = prefs[Keys.ENABLE_PROGRESS] ?: true,
                enableNotifications = prefs[Keys.ENABLE_NOTIFICATIONS] ?: true,
                enablePrivacyIndicators = prefs[Keys.ENABLE_PRIVACY] ?: false,
                enableUnlockAnimation = prefs[Keys.ENABLE_UNLOCK] ?: true,

                appFilterMode = filterMode,
                filteredPackages = prefs[Keys.FILTERED_PACKAGES] ?: emptySet()
            )
        }

    suspend fun update(transform: (IslandSettings) -> IslandSettings) {
        context.islandDataStore.edit { prefs ->
            val current = readSnapshot(prefs)
            val next = transform(current)
            prefs[Keys.MASTER_ENABLED] = next.masterEnabled
            prefs[Keys.CUTOUT_PROFILE] = next.cutoutProfile.name
            prefs[Keys.OFFSET_X_DP] = next.offsetXDp
            prefs[Keys.OFFSET_Y_DP] = next.offsetYDp
            prefs[Keys.IDLE_WIDTH_DP] = next.idleWidthDp
            prefs[Keys.IDLE_HEIGHT_DP] = next.idleHeightDp
            prefs[Keys.CUTOUT_GAP_DP] = next.cutoutGapDp
            prefs[Keys.EXPANDED_WIDTH_DP] = next.expandedWidthDp
            prefs[Keys.CORNER_RADIUS_DP] = next.cornerRadiusDp
            prefs[Keys.SHOW_BORDER] = next.showBorder
            prefs[Keys.HIDE_WHEN_IDLE] = next.hideWhenIdle
            prefs[Keys.HIDE_IN_LANDSCAPE] = next.hideInLandscape
            prefs[Keys.SHOW_ON_LOCK_SCREEN] = next.showOnLockScreen
            prefs[Keys.ENABLE_HAPTICS] = next.enableHaptics
            prefs[Keys.ENABLE_DUAL_ACTIVITIES] = next.enableDualActivities
            prefs[Keys.KEEP_MEDIA_WHEN_PAUSED] = next.keepMediaWhenPaused
            prefs[Keys.NOTIFICATION_DISMISS_SEC] = next.notificationDismissSeconds

            prefs[Keys.ENABLE_MEDIA] = next.enableMedia
            prefs[Keys.ENABLE_TIMERS] = next.enableTimers
            prefs[Keys.ENABLE_CALLS] = next.enableCalls
            prefs[Keys.ENABLE_CHARGING] = next.enableCharging
            prefs[Keys.ENABLE_BLUETOOTH] = next.enableBluetooth
            prefs[Keys.ENABLE_RINGER] = next.enableRinger
            prefs[Keys.ENABLE_DND] = next.enableDnd
            prefs[Keys.ENABLE_FLASHLIGHT] = next.enableFlashlight
            prefs[Keys.ENABLE_NAVIGATION] = next.enableNavigation
            prefs[Keys.ENABLE_PROGRESS] = next.enableProgress
            prefs[Keys.ENABLE_NOTIFICATIONS] = next.enableNotifications
            prefs[Keys.ENABLE_PRIVACY] = next.enablePrivacyIndicators
            prefs[Keys.ENABLE_UNLOCK] = next.enableUnlockAnimation

            prefs[Keys.APP_FILTER_MODE] = next.appFilterMode.name
            prefs[Keys.FILTERED_PACKAGES] = next.filteredPackages
        }
    }

    suspend fun togglePackageFilter(packageName: String) {
        update { current ->
            val updated = current.filteredPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            current.copy(filteredPackages = updated)
        }
    }

    suspend fun migrateSleekDefaultsIfNeeded() {
        context.islandDataStore.edit { prefs ->
            if (prefs[Keys.LAYOUT_V3_APPLIED] == true) return@edit
            prefs[Keys.LAYOUT_V3_APPLIED] = true
            // Apply exact Pixel 9 calibrated sizing from user testing (islandsize.png)
            prefs[Keys.OFFSET_X_DP] = 0f
            prefs[Keys.OFFSET_Y_DP] = 0f
            prefs[Keys.IDLE_WIDTH_DP] = 92f
            prefs[Keys.IDLE_HEIGHT_DP] = 34f
            prefs[Keys.CUTOUT_GAP_DP] = 34f
            prefs[Keys.EXPANDED_WIDTH_DP] = 336f
            prefs[Keys.CORNER_RADIUS_DP] = 28f
            // Disable ambient privacy dots by default to avoid Tensor/Pixel false mic indicators
            prefs[Keys.ENABLE_PRIVACY] = false
            // Hide completely when idle unless the user opts to keep an idle pill visible
            prefs[Keys.HIDE_WHEN_IDLE] = true
        }
    }

    suspend fun resetPositionDefaults() {
        update { current ->
            current.copy(
                cutoutProfile = CutoutProfile.PIXEL_9,
                offsetXDp = 0f,
                offsetYDp = 0f,
                idleWidthDp = 92f,
                idleHeightDp = 34f,
                cutoutGapDp = 34f,
                expandedWidthDp = 336f,
                cornerRadiusDp = 28f
            )
        }
    }

    private fun readSnapshot(prefs: Preferences): IslandSettings {
        val profile = prefs[Keys.CUTOUT_PROFILE]?.let { name ->
            CutoutProfile.entries.firstOrNull { it.name == name }
        } ?: CutoutProfile.AUTO
        val filterMode = prefs[Keys.APP_FILTER_MODE]?.let { name ->
            AppFilterMode.entries.firstOrNull { it.name == name }
        } ?: AppFilterMode.BLOCKLIST

        return IslandSettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            cutoutProfile = profile,
            offsetXDp = prefs[Keys.OFFSET_X_DP] ?: 0f,
            offsetYDp = prefs[Keys.OFFSET_Y_DP] ?: 0f,
            idleWidthDp = prefs[Keys.IDLE_WIDTH_DP] ?: 92f,
            idleHeightDp = prefs[Keys.IDLE_HEIGHT_DP] ?: 34f,
            cutoutGapDp = prefs[Keys.CUTOUT_GAP_DP] ?: 34f,
            expandedWidthDp = prefs[Keys.EXPANDED_WIDTH_DP] ?: 336f,
            cornerRadiusDp = prefs[Keys.CORNER_RADIUS_DP] ?: 28f,
            showBorder = prefs[Keys.SHOW_BORDER] ?: true,
            hideWhenIdle = prefs[Keys.HIDE_WHEN_IDLE] ?: true,
            hideInLandscape = prefs[Keys.HIDE_IN_LANDSCAPE] ?: true,
            showOnLockScreen = prefs[Keys.SHOW_ON_LOCK_SCREEN] ?: true,
            enableHaptics = prefs[Keys.ENABLE_HAPTICS] ?: true,
            enableDualActivities = prefs[Keys.ENABLE_DUAL_ACTIVITIES] ?: true,
            keepMediaWhenPaused = prefs[Keys.KEEP_MEDIA_WHEN_PAUSED] ?: false,
            notificationDismissSeconds = prefs[Keys.NOTIFICATION_DISMISS_SEC] ?: 4.5f,
            enableMedia = prefs[Keys.ENABLE_MEDIA] ?: true,
            enableTimers = prefs[Keys.ENABLE_TIMERS] ?: true,
            enableCalls = prefs[Keys.ENABLE_CALLS] ?: true,
            enableCharging = prefs[Keys.ENABLE_CHARGING] ?: true,
            enableBluetooth = prefs[Keys.ENABLE_BLUETOOTH] ?: true,
            enableRinger = prefs[Keys.ENABLE_RINGER] ?: true,
            enableDnd = prefs[Keys.ENABLE_DND] ?: true,
            enableFlashlight = prefs[Keys.ENABLE_FLASHLIGHT] ?: true,
            enableNavigation = prefs[Keys.ENABLE_NAVIGATION] ?: true,
            enableProgress = prefs[Keys.ENABLE_PROGRESS] ?: true,
            enableNotifications = prefs[Keys.ENABLE_NOTIFICATIONS] ?: true,
            enablePrivacyIndicators = prefs[Keys.ENABLE_PRIVACY] ?: false,
            enableUnlockAnimation = prefs[Keys.ENABLE_UNLOCK] ?: true,
            appFilterMode = filterMode,
            filteredPackages = prefs[Keys.FILTERED_PACKAGES] ?: emptySet()
        )
    }
}
