package com.androidisland.app.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.androidisland.app.model.CutoutMetrics
import com.androidisland.app.model.IslandDisplayState
import com.androidisland.app.model.IslandMode
import com.androidisland.app.model.IslandSettings
import com.androidisland.app.state.IslandStateManager
import com.androidisland.app.ui.overlay.IslandOverlayContent
import com.androidisland.app.ui.theme.AndroidIslandTheme
import com.androidisland.app.util.CutoutHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class IslandAccessibilityService :
    AccessibilityService(),
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    private lateinit var windowManager: WindowManager
    private var rootContainer: FrameLayout? = null
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var systemEventMonitor: SystemEventMonitor? = null

    private val cutoutMetricsState = mutableStateOf(CutoutMetrics())
    private var latestInsetsCutout: android.view.DisplayCutout? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(WindowManager::class.java)
        instance = this
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        IslandStateManager.setAccessibilityRunning(true)
        updateOrientationState(resources.configuration)

        systemEventMonitor = SystemEventMonitor(this).also { it.start() }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        attachOverlay()
        observeWindowLayout()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally lightweight: we do not read screen contents.
    }

    override fun onInterrupt() {
        // Nothing to interrupt
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOrientationState(newConfig)
        refreshCutoutMetrics()
        updateWindowLayout(
            IslandStateManager.displayState.value,
            IslandStateManager.settings.value
        )
    }

    override fun onUnbind(intent: Intent?): Boolean {
        detachOverlay()
        systemEventMonitor?.stop()
        systemEventMonitor = null
        IslandStateManager.setAccessibilityRunning(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detachOverlay()
        systemEventMonitor?.stop()
        systemEventMonitor = null
        IslandStateManager.setAccessibilityRunning(false)
        if (instance === this) {
            instance = null
        }
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay() {
        if (rootContainer != null) return

        val container = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.action == MotionEvent.ACTION_OUTSIDE &&
                    IslandStateManager.displayState.value.mode == IslandMode.EXPANDED
                ) {
                    IslandStateManager.collapse()
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
        }

        container.setViewTreeLifecycleOwner(this)
        container.setViewTreeSavedStateRegistryOwner(this)
        container.setViewTreeViewModelStoreOwner(this)

        container.setOnApplyWindowInsetsListener { _, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                latestInsetsCutout = insets.displayCutout
                refreshCutoutMetrics()
                updateWindowLayout(
                    IslandStateManager.displayState.value,
                    IslandStateManager.settings.value
                )
            }
            insets
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@IslandAccessibilityService)
            setViewTreeViewModelStoreOwner(this@IslandAccessibilityService)
            setContent {
                val state by IslandStateManager.displayState.collectAsState()
                val settings by IslandStateManager.settings.collectAsState()
                val metrics by cutoutMetricsState

                AndroidIslandTheme {
                    IslandOverlayContent(
                        state = state,
                        settings = settings,
                        cutoutMetrics = metrics,
                        onPerformHaptic = { performIslandHaptic(settings) },
                        onToggleExpand = { IslandStateManager.toggleExpand() },
                        onCollapse = { IslandStateManager.collapse() },
                        onDismiss = { IslandStateManager.dismissCurrent() },
                        onSwapActivities = { IslandStateManager.swapPrimarySecondary() },
                        onSwapAndExpand = { IslandStateManager.swapAndExpandSecondary() },
                        onTurnOffFlashlight = { cameraId ->
                            systemEventMonitor?.turnOffTorch(cameraId)
                        },
                        onSetTorchStrength = { cameraId, level ->
                            systemEventMonitor?.setTorchStrength(cameraId, level)
                        }
                    )
                }
            }
        }

        container.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val params = WindowManager.LayoutParams(
            dpToPx(200f),
            dpToPx(64f),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            windowManager.addView(container, params)
            rootContainer = container
            composeView = view
            layoutParams = params
            refreshCutoutMetrics()
            updateWindowLayout(
                IslandStateManager.displayState.value,
                IslandStateManager.settings.value
            )
        } catch (_: Exception) {
            rootContainer = null
            composeView = null
            layoutParams = null
        }
    }

    private fun detachOverlay() {
        val container = rootContainer ?: return
        try {
            windowManager.removeView(container)
        } catch (_: Exception) {
        }
        rootContainer = null
        composeView = null
        layoutParams = null
    }

    private fun observeWindowLayout() {
        serviceScope.launch {
            combine(
                IslandStateManager.displayState,
                IslandStateManager.settings
            ) { state, settings ->
                state to settings
            }.collect { (state, settings) ->
                refreshCutoutMetrics()
                updateWindowLayout(state, settings)
            }
        }
    }

    private fun updateWindowLayout(state: IslandDisplayState, settings: IslandSettings) {
        val container = rootContainer ?: return
        val params = layoutParams ?: return

        val shouldHide = !settings.masterEnabled ||
            (state.isLandscape && settings.hideInLandscape) ||
            (state.isLocked && !settings.showOnLockScreen) ||
            (state.mode == IslandMode.IDLE && settings.hideWhenIdle)

        if (shouldHide) {
            container.visibility = View.GONE
            composeView?.visibility = View.GONE
            val newFlags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            if (params.width != 0 || params.height != 0 || params.flags != newFlags) {
                params.width = 0
                params.height = 0
                params.flags = newFlags
                try {
                    windowManager.updateViewLayout(container, params)
                } catch (_: Exception) {
                }
            }
            return
        }

        container.visibility = View.VISIBLE
        composeView?.visibility = View.VISIBLE
        val restoredFlags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()

        val screenWidthPx = getRealScreenWidthPx()
        val metrics = cutoutMetricsState.value
        val effectiveGapDp = maxOf(settings.cutoutGapDp, metrics.cutoutWidthDp + 4f)
        val compactHeightDp = settings.idleHeightDp.coerceAtLeast(30f)
        val cutoutClearanceDp = (metrics.heightDp + 6f).coerceIn(36f, 48f)

        val (targetWidthDp, targetHeightDp) = when (state.mode) {
            IslandMode.IDLE -> (settings.idleWidthDp + 16f) to (settings.idleHeightDp.coerceAtLeast(28f) + 12f)
            IslandMode.COMPACT -> (effectiveGapDp + 148f) to (compactHeightDp + 12f)
            // Symmetric unified dual pill (no dangling side bubble) — equal width both sides of camera
            IslandMode.SPLIT -> (effectiveGapDp + 126f) to (compactHeightDp + 12f)
            IslandMode.EXPANDED -> (settings.expandedWidthDp + 20f).coerceAtMost(screenWidthPx / density() - 4f) to (cutoutClearanceDp + 178f)
        }

        val widthPx = dpToPx(targetWidthDp).coerceAtMost(screenWidthPx)
        val heightPx = dpToPx(targetHeightDp)

        val anchorCenterPx = (screenWidthPx * metrics.centerXRatio).roundToInt() +
            dpToPx(settings.offsetXDp)
        val desiredX = anchorCenterPx - (widthPx / 2)
        val clampedX = desiredX.coerceIn(0, (screenWidthPx - widthPx).coerceAtLeast(0))

        // Vertically center the collapsed pill around the physical camera hole;
        // expanded mode keeps the same top edge and grows smoothly downward.
        val activeTopPillHeightDp = if (state.mode == IslandMode.IDLE) {
            settings.idleHeightDp.coerceAtLeast(28f)
        } else {
            compactHeightDp
        }
        val desiredY = dpToPx(
            metrics.centerYDp - (activeTopPillHeightDp / 2f) + settings.offsetYDp - 4f
        ).coerceAtLeast(0)

        if (params.width != widthPx ||
            params.height != heightPx ||
            params.x != clampedX ||
            params.y != desiredY ||
            params.flags != restoredFlags
        ) {
            params.width = widthPx
            params.height = heightPx
            params.x = clampedX
            params.y = desiredY
            params.flags = restoredFlags
            try {
                windowManager.updateViewLayout(container, params)
            } catch (_: Exception) {
            }
        }
    }

    private fun refreshCutoutMetrics() {
        val currentSettings = IslandStateManager.settings.value
        val displayWidthPx = getRealScreenWidthPx()
        cutoutMetricsState.value = CutoutHelper.resolveCutoutMetrics(
            context = this,
            profile = currentSettings.cutoutProfile,
            displayWidthPx = displayWidthPx,
            displayCutout = latestInsetsCutout
        )
    }

    private fun updateOrientationState(config: Configuration) {
        val isLand = config.orientation == Configuration.ORIENTATION_LANDSCAPE
        IslandStateManager.setDeviceState(landscape = isLand)
    }

    private fun performIslandHaptic(settings: IslandSettings) {
        if (!settings.enableHaptics) return
        rootContainer?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun getRealScreenWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width().coerceAtLeast(1)
        } else {
            resources.displayMetrics.widthPixels.coerceAtLeast(1)
        }
    }

    private fun density(): Float = resources.displayMetrics.density.coerceAtLeast(1f)

    private fun dpToPx(dp: Float): Int = (dp * density()).roundToInt()

    companion object {
        @Volatile
        private var instance: IslandAccessibilityService? = null

        fun isRunning(): Boolean = instance != null
    }
}
