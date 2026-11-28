package com.example.system

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.example.data.prefs.GlobalSettingsState
import com.example.data.prefs.SystemRestoreSnapshot

data class SystemApplyReport(
    val dndApplied: Boolean = false,
    val callsSilenced: Boolean = false,
    val brightnessApplied: Boolean = false,
    val rotationLocked: Boolean = false
)

class SystemSettingsController(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun captureCurrentSnapshot(): SystemRestoreSnapshot {
        val currentFilter = runCatching { notificationManager.currentInterruptionFilter }.getOrDefault(-1)
        val currentRinger = runCatching { audioManager.ringerMode }.getOrDefault(-1)
        val currentBrightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(-1)
        val currentBrightnessMode = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrDefault(-1)
        val currentRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION)
        }.getOrDefault(-1)

        return SystemRestoreSnapshot(
            hasSnapshot = true,
            originalInterruptionFilter = currentFilter,
            originalRingerMode = currentRinger,
            originalBrightness = currentBrightness,
            originalBrightnessMode = currentBrightnessMode,
            originalAutoRotate = currentRotate
        )
    }

    fun applyGamingSettings(settings: GlobalSettingsState): SystemApplyReport {
        var dndApplied = false
        var callsSilenced = false
        var brightnessApplied = false
        var rotationLocked = false

        // 1. Notifications & Calls via Android Notification Policy (DND)
        if (PermissionHelper.hasDndPolicyPermission(context)) {
            runCatching {
                if (settings.blockNotifications || settings.silenceCalls) {
                    val callCategories = when {
                        settings.silenceCalls && settings.allowRepeatCallers ->
                            NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS
                        settings.silenceCalls -> 0
                        else -> NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
                    }
                    val callSenders = if (settings.silenceCalls) {
                        NotificationManager.Policy.PRIORITY_SENDERS_STARRED
                    } else {
                        NotificationManager.Policy.PRIORITY_SENDERS_ANY
                    }

                    val suppressedEffects = if (settings.blockFloatingNotifications) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK or
                                NotificationManager.Policy.SUPPRESSED_EFFECT_STATUS_BAR
                        } else {
                            0
                        }
                    } else {
                        0
                    }

                    val priorityCategories = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        callCategories or NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
                    } else {
                        callCategories
                    }

                    notificationManager.notificationPolicy = NotificationManager.Policy(
                        priorityCategories,
                        callSenders,
                        NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                        suppressedEffects
                    )

                    val targetFilter = if (settings.blockNotifications && settings.silenceCalls) {
                        NotificationManager.INTERRUPTION_FILTER_ALARMS
                    } else {
                        NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    }
                    notificationManager.setInterruptionFilter(targetFilter)
                    dndApplied = settings.blockNotifications
                    callsSilenced = settings.silenceCalls
                }
            }
        }

        // 2. Brightness & Auto-Brightness via WRITE_SETTINGS
        if (PermissionHelper.hasWriteSettingsPermission(context)) {
            runCatching {
                if (settings.disableAutoBrightness || settings.brightnessLockEnabled) {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                }
                if (settings.brightnessLockEnabled) {
                    val value255 = ((settings.lockedBrightnessPercent.coerceIn(5, 100) / 100f) * 255f)
                        .toInt()
                        .coerceIn(12, 255)
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        value255
                    )
                    brightnessApplied = true
                }
            }

            // 3. Rotation Lock
            runCatching {
                if (settings.lockRotation) {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        0
                    )
                    rotationLocked = true
                }
            }
        }

        return SystemApplyReport(
            dndApplied = dndApplied,
            callsSilenced = callsSilenced,
            brightnessApplied = brightnessApplied,
            rotationLocked = rotationLocked
        )
    }

    fun restoreFromSnapshot(snapshot: SystemRestoreSnapshot) {
        if (!snapshot.hasSnapshot) return

        if (PermissionHelper.hasDndPolicyPermission(context) && snapshot.originalInterruptionFilter > 0) {
            val restoredFilter = when (snapshot.originalInterruptionFilter) {
                NotificationManager.INTERRUPTION_FILTER_ALL -> NotificationManager.INTERRUPTION_FILTER_ALL
                NotificationManager.INTERRUPTION_FILTER_PRIORITY -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
                NotificationManager.INTERRUPTION_FILTER_NONE -> NotificationManager.INTERRUPTION_FILTER_NONE
                NotificationManager.INTERRUPTION_FILTER_ALARMS -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                else -> null
            }
            if (restoredFilter != null) {
                runCatching {
                    notificationManager.setInterruptionFilter(restoredFilter)
                }
            }
        }

        if (PermissionHelper.hasWriteSettingsPermission(context)) {
            if (snapshot.originalBrightnessMode >= 0) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        snapshot.originalBrightnessMode
                    )
                }
            }
            if (snapshot.originalBrightness in 0..255) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        snapshot.originalBrightness
                    )
                }
            }
            if (snapshot.originalAutoRotate in 0..1) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        snapshot.originalAutoRotate
                    )
                }
            }
        }
    }

    fun setSystemBrightnessNow(percent: Int): Boolean {
        if (!PermissionHelper.hasWriteSettingsPermission(context)) return false
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val val255 = ((percent.coerceIn(5, 100) / 100f) * 255f).toInt().coerceIn(12, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                val255
            )
            true
        }.getOrDefault(false)
    }

    fun setRotationLockedNow(locked: Boolean): Boolean {
        if (!PermissionHelper.hasWriteSettingsPermission(context)) return false
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (locked) 0 else 1
            )
            true
        }.getOrDefault(false)
    }
}
