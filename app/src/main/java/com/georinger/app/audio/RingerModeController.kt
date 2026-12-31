package com.georinger.app.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.georinger.app.data.TargetRingerMode

class RingerModeController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun hasDndPermission(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    @Suppress("DEPRECATION")
    fun hasVibrationMotor(): Boolean {
        return runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.hasVibrator() == true
        }.getOrDefault(false)
    }

    fun getCurrentMode(): TargetRingerMode {
        return when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> TargetRingerMode.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> TargetRingerMode.VIBRATE
            else -> TargetRingerMode.RING
        }
    }

    fun applyMode(target: TargetRingerMode, vibrateOnSwitch: Boolean = true): Boolean {
        val effectiveTarget = if (target == TargetRingerMode.VIBRATE && !hasVibrationMotor()) {
            TargetRingerMode.SILENT
        } else {
            target
        }
        val desiredAndroidMode = when (effectiveTarget) {
            TargetRingerMode.RING -> AudioManager.RINGER_MODE_NORMAL
            TargetRingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            TargetRingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
        }

        val currentAndroidMode = audioManager.ringerMode
        if (currentAndroidMode == desiredAndroidMode) {
            return false
        }

        if (!hasDndPermission()) {
            return false
        }

        return runCatching {
            audioManager.ringerMode = desiredAndroidMode
            // Verify the system ringer mode actually transitioned before buzzing
            val verifiedChanged = audioManager.ringerMode == desiredAndroidMode &&
                desiredAndroidMode != currentAndroidMode
            if (verifiedChanged && vibrateOnSwitch && hasVibrationMotor()) {
                playSwitchConfirmationHaptic(respectCooldown = true)
            }
            verifiedChanged
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun playSwitchConfirmationHaptic(respectCooldown: Boolean = false) {
        val now = System.currentTimeMillis()
        if (respectCooldown) {
            synchronized(buzzLock) {
                if (now - lastBuzzMs < MIN_BUZZ_INTERVAL_MS) return
                lastBuzzMs = now
            }
        }

        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (!vibrator.hasVibrator()) return

            // Three crisp, full-strength distinct vibrations
            val timings = longArrayOf(0L, 150L, 120L, 150L, 120L, 170L)
            val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                vibrator.vibrate(effect, attrs)
            }
        }
    }

    companion object {
        private val buzzLock = Any()
        @Volatile
        private var lastBuzzMs: Long = 0L
        private const val MIN_BUZZ_INTERVAL_MS = 3_000L
    }
}
