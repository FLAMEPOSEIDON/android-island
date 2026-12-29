package com.androidisland.app.service

import android.app.KeyguardManager
import android.app.NotificationManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.androidisland.app.model.IslandEvent
import com.androidisland.app.state.IslandStateManager
import com.androidisland.app.util.PermissionHelper

class SystemEventMonitor(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val keyguardManager =
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    private var registered = false

    private var lastChargingState: Boolean? = null
    private var lastPlugged: Int = -1
    private var lastLowBatteryAlerted: Boolean = false
    private var lastRingerMode: Int? = null
    private var lastDndEnabled: Boolean? = null
    private var torchEnabled: Boolean = false
    private var activeTorchCameraId: String? = null
    private var cameraActive: Boolean = false
    private var micActive: Boolean = false
    private val unavailableCameras = mutableSetOf<String>()

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            intent ?: return
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryChanged(intent)
                Intent.ACTION_BATTERY_LOW -> handleBatteryLow()
                BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(intent, connected = true)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(intent, connected = false)
                ACTION_BT_BATTERY_LEVEL_CHANGED -> handleBluetoothBatteryUpdate(intent)
                AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerModeChanged(intent)
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> handleDndChanged()
                Intent.ACTION_USER_PRESENT -> {
                    IslandStateManager.setDeviceState(locked = false)
                    IslandStateManager.postEvent(IslandEvent.Unlock())
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF -> {
                    updateLockState()
                }
            }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (!isRearFlashCamera(cameraId)) return
            activeTorchCameraId = cameraId
            if (torchEnabled == enabled) return
            torchEnabled = enabled
            if (enabled) {
                val (currentLevel, maxLevel) = readTorchStrength(cameraId)
                IslandStateManager.postEvent(
                    IslandEvent.Flashlight(
                        enabled = true,
                        cameraId = cameraId,
                        strengthLevel = currentLevel,
                        maxStrengthLevel = maxLevel
                    )
                )
            } else {
                IslandStateManager.removeEvent("system_flashlight")
            }
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (!isRearFlashCamera(cameraId)) return
            activeTorchCameraId = cameraId
            if (!torchEnabled) return
            val (_, maxLevel) = readTorchStrength(cameraId)
            IslandStateManager.postEvent(
                IslandEvent.Flashlight(
                    enabled = true,
                    cameraId = cameraId,
                    strengthLevel = newStrengthLevel.coerceIn(1, maxLevel),
                    maxStrengthLevel = maxLevel
                )
            )
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == activeTorchCameraId && torchEnabled) {
                torchEnabled = false
                IslandStateManager.removeEvent("system_flashlight")
            }
        }
    }

    private val cameraAvailabilityCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            unavailableCameras.add(cameraId)
            updatePrivacyState()
        }

        override fun onCameraAvailable(cameraId: String) {
            unavailableCameras.remove(cameraId)
            updatePrivacyState()
        }
    }

    private val audioRecordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            // Filter out loopback/submix/playback-capture sessions (e.g., Pixel Adaptive Sound,
            // Now Playing, Live Caption, or unmuted Reels/video audio HAL streams) and silenced clients.
            val active = configs.orEmpty().any { isRealMicRecording(it) }
            if (micActive != active) {
                micActive = active
                updatePrivacyState()
            }
        }
    }

    private fun isRealMicRecording(config: AudioRecordingConfiguration): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && config.isClientSilenced) {
            return false
        }

        val source = config.clientAudioSource
        // Exclude VOICE_RECOGNITION / HOTWORD / REMOTE_SUBMIX because Pixel ambient features
        // (Now Playing, Adaptive Sound, Assistant hotword) keep those open without active user recording.
        val isMicSource = source == MediaRecorder.AudioSource.MIC ||
            source == MediaRecorder.AudioSource.CAMCORDER ||
            source == MediaRecorder.AudioSource.VOICE_COMMUNICATION ||
            source == MediaRecorder.AudioSource.UNPROCESSED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                source == MediaRecorder.AudioSource.VOICE_PERFORMANCE)
        if (!isMicSource) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val device = config.audioDevice
            if (device != null) {
                val type = device.type
                val isMicDevice = type == AudioDeviceInfo.TYPE_BUILTIN_MIC ||
                    type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        type == AudioDeviceInfo.TYPE_BLE_HEADSET)
                if (!isMicDevice) return false
            }
        }

        return true
    }

    fun start() {
        if (registered) return
        registered = true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(ACTION_BT_BATTERY_LEVEL_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(systemReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(systemReceiver, filter)
        }

        try {
            cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        } catch (_: Exception) {
        }

        try {
            cameraManager?.registerAvailabilityCallback(cameraAvailabilityCallback, mainHandler)
        } catch (_: Exception) {
        }

        try {
            audioManager?.registerAudioRecordingCallback(audioRecordingCallback, mainHandler)
        } catch (_: Exception) {
        }

        lastRingerMode = audioManager?.ringerMode
        lastDndEnabled = isDndActive()
        updateLockState()
    }

    fun stop() {
        if (!registered) return
        registered = false
        try {
            context.unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
        try {
            cameraManager?.unregisterAvailabilityCallback(cameraAvailabilityCallback)
        } catch (_: Exception) {
        }
        try {
            audioManager?.unregisterAudioRecordingCallback(audioRecordingCallback)
        } catch (_: Exception) {
        }
        IslandStateManager.removeEvent("system_flashlight")
        IslandStateManager.removeEvent("system_privacy")
    }

    fun turnOffTorch(cameraId: String? = activeTorchCameraId) {
        val targetId = cameraId ?: activeTorchCameraId ?: findRearFlashCameraId() ?: return
        try {
            cameraManager?.setTorchMode(targetId, false)
        } catch (_: Exception) {
        }
        torchEnabled = false
        IslandStateManager.removeEvent("system_flashlight")
    }

    fun setTorchStrength(cameraId: String?, level: Int) {
        val targetId = cameraId ?: activeTorchCameraId ?: findRearFlashCameraId() ?: return
        if (level <= 0) {
            turnOffTorch(targetId)
            return
        }
        val (_, maxLevel) = readTorchStrength(targetId)
        val clamped = level.coerceIn(1, maxLevel)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxLevel > 1) {
                cameraManager?.turnOnTorchWithStrengthLevel(targetId, clamped)
            } else {
                cameraManager?.setTorchMode(targetId, true)
            }
        } catch (_: Exception) {
        }
        torchEnabled = true
        IslandStateManager.postEvent(
            IslandEvent.Flashlight(
                enabled = true,
                cameraId = targetId,
                strengthLevel = clamped,
                maxStrengthLevel = maxLevel
            )
        )
    }

    private fun readTorchStrength(cameraId: String): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1 to 1
        return try {
            val chars = cameraManager?.getCameraCharacteristics(cameraId)
            val maxLevel = (chars?.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1)
                .coerceAtLeast(1)
            val current = (cameraManager?.getTorchStrengthLevel(cameraId) ?: 1)
                .coerceIn(1, maxLevel)
            current to maxLevel
        } catch (_: Exception) {
            1 to 1
        }
    }

    private fun handleBatteryChanged(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0

        if (lastChargingState == null) {
            lastChargingState = isCharging
            lastPlugged = plugged
            return
        }

        val stateChanged = lastChargingState != isCharging || (isCharging && lastPlugged != plugged)
        lastChargingState = isCharging
        lastPlugged = plugged

        if (isCharging && lastLowBatteryAlerted) {
            lastLowBatteryAlerted = false
        }

        if (!stateChanged) return

        val sourceLabel = when {
            !isCharging -> "Unplugged"
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Charging"
            plugged == BatteryManager.BATTERY_PLUGGED_AC -> "Fast Charging"
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB Charging"
            else -> "Charging"
        }

        IslandStateManager.postEvent(
            IslandEvent.Charging(
                level = percent,
                isCharging = isCharging,
                isFastCharge = isCharging && plugged == BatteryManager.BATTERY_PLUGGED_AC,
                sourceLabel = sourceLabel,
                isLowBattery = !isCharging && percent <= 15
            )
        )
    }

    private fun handleBatteryLow() {
        if (lastLowBatteryAlerted) return
        lastLowBatteryAlerted = true
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val percent = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 15
        IslandStateManager.postEvent(
            IslandEvent.Charging(
                level = percent,
                isCharging = false,
                isFastCharge = false,
                sourceLabel = "Low Battery",
                isLowBattery = true
            )
        )
    }

    private fun handleBluetoothEvent(intent: Intent, connected: Boolean) {
        val device = getBluetoothDevice(intent) ?: return
        val hasPerm = PermissionHelper.hasBluetoothPermission(context)
        val name = if (hasPerm) {
            try {
                device.name
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        } ?: "Bluetooth Device"

        val isAudio = if (hasPerm) {
            try {
                val major = device.bluetoothClass?.majorDeviceClass
                major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                    major == BluetoothClass.Device.Major.WEARABLE
            } catch (_: SecurityException) {
                true
            }
        } else {
            true
        }

        IslandStateManager.postEvent(
            IslandEvent.Bluetooth(
                deviceName = name,
                batteryPercent = null,
                isConnected = connected,
                isAudioDevice = isAudio
            )
        )
    }

    private fun handleBluetoothBatteryUpdate(intent: Intent) {
        val device = getBluetoothDevice(intent) ?: return
        val level = intent.getIntExtra(EXTRA_BT_BATTERY_LEVEL, -1)
        if (level !in 0..100) return
        val name = if (PermissionHelper.hasBluetoothPermission(context)) {
            try {
                device.name
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        } ?: "Bluetooth Audio"

        IslandStateManager.postEvent(
            IslandEvent.Bluetooth(
                deviceName = name,
                batteryPercent = level,
                isConnected = true,
                isAudioDevice = true
            )
        )
    }

    private fun handleRingerModeChanged(intent: Intent) {
        val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
        if (lastRingerMode == null || lastRingerMode == mode) {
            lastRingerMode = mode
            return
        }
        lastRingerMode = mode
        val label = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            else -> "Ring"
        }
        IslandStateManager.postEvent(
            IslandEvent.Ringer(modeLabel = label, ringerMode = mode)
        )
    }

    private fun handleDndChanged() {
        val enabled = isDndActive()
        if (lastDndEnabled == null || lastDndEnabled == enabled) {
            lastDndEnabled = enabled
            return
        }
        lastDndEnabled = enabled
        IslandStateManager.postEvent(IslandEvent.Dnd(enabled = enabled))
    }

    private fun isDndActive(): Boolean {
        val filter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    private fun updateLockState() {
        val locked = keyguardManager?.isKeyguardLocked ?: false
        IslandStateManager.setDeviceState(locked = locked)
    }

    private fun updatePrivacyState() {
        val camNow = unavailableCameras.isNotEmpty() && !torchEnabled
        val micNow = micActive
        cameraActive = camNow
        if (!camNow && !micNow) {
            IslandStateManager.removeEvent("system_privacy")
        } else {
            IslandStateManager.postEvent(
                IslandEvent.Privacy(cameraActive = camNow, micActive = micNow)
            )
        }
    }

    private fun isRearFlashCamera(cameraId: String): Boolean {
        return try {
            val chars = cameraManager?.getCameraCharacteristics(cameraId) ?: return false
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
        } catch (_: Exception) {
            false
        }
    }

    private fun findRearFlashCameraId(): String? {
        return try {
            cameraManager?.cameraIdList?.firstOrNull { isRearFlashCamera(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun getBluetoothDevice(intent: Intent): BluetoothDevice? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val ACTION_BT_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
